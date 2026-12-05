package org.hechura.app

import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.hechura.app.data.AnalyticsQueue
import org.hechura.app.data.AnalyticsTracker
import org.hechura.app.data.TrackOnce
import org.hechura.app.domain.AnalyticsContext
import org.hechura.app.domain.AnalyticsDelivery
import org.hechura.app.domain.AnalyticsEventName
import org.hechura.app.domain.AnalyticsSessionType
import org.hechura.app.domain.PARTICIPANT_CODE
import org.hechura.app.domain.analyticsDelivery
import org.hechura.app.domain.analyticsErrorReason
import org.hechura.app.data.HechuraException
import org.hechura.app.domain.analyticsOccurredAt
import org.hechura.app.domain.MerchantLinkKind
import org.hechura.app.domain.analyticsRetryDelayMs
import org.hechura.app.domain.buildAnalyticsEvent
import org.hechura.app.domain.merchantLinkProps
import org.hechura.app.json.HechuraJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsTest {
    @Test
    fun eventEncodesSnakeCaseWithAndroidPlatform() {
        val event = buildAnalyticsEvent(
            context = AnalyticsContext("a-install", "0.1.0", "1", AnalyticsSessionType.INTERNAL),
            name = AnalyticsEventName.SESSION_STARTED,
            eventId = "evt-1",
            occurredAtMillis = 1_700_000_000_000L,
            sessionId = "session-1",
        )
        val json = HechuraJson.encodeToString(org.hechura.app.domain.AnalyticsEvent.serializer(), event)
        assertTrue(json.contains(""""event_id":"evt-1""""))
        assertTrue(json.contains(""""schema_version":1"""))
        assertTrue(json.contains(""""name":"session_started""""))
        assertTrue(json.contains(""""platform":"android""""))
        assertTrue(json.contains(""""session_id":"session-1""""))
        assertTrue(json.contains(""""session_type":"internal""""))
        assertTrue(json.contains(""""occurred_at":"2023-11-14T22:13:20.000Z""""))
        assertFalse(json.contains("step"))
        assertFalse(json.contains("props"))
    }

    @Test
    fun merchantLinkOpenedEncodesTheLinkKind() {
        val event = buildAnalyticsEvent(
            context = AnalyticsContext("a-install", "0.1.0", "1", AnalyticsSessionType.INTERNAL),
            name = AnalyticsEventName.MERCHANT_LINK_OPENED,
            eventId = "evt-link",
            occurredAtMillis = 1_700_000_000_000L,
            sessionId = "session-1",
            props = merchantLinkProps("p_1", MerchantLinkKind.DIRECT_STORE),
        )
        val json = HechuraJson.encodeToString(org.hechura.app.domain.AnalyticsEvent.serializer(), event)
        assertTrue(json.contains(""""name":"merchant_link_opened""""))
        assertTrue(json.contains(""""link_kind":"direct_store""""))
        assertTrue(json.contains(""""product_id":"p_1""""))
        assertFalse(json.contains("https://"))
    }

    @Test
    fun trackSendsMerchantLinkPropsThroughTheQueue() = runTest {
        val dir = File(System.getProperty("java.io.tmpdir"), "analytics-${System.nanoTime()}").apply { mkdirs() }
        val queue = AnalyticsQueue(File(dir, "queue.json"))
        var posted = emptyList<org.hechura.app.domain.AnalyticsEvent>()
        val tracker = tracker(this, queue, mutableListOf()) { events ->
            posted = events
            200
        }
        tracker.track(
            AnalyticsEventName.MERCHANT_LINK_OPENED,
            sessionId = "s",
            props = merchantLinkProps("p_9", MerchantLinkKind.GOOGLE),
        )
        advanceUntilIdle()
        assertEquals("google", posted.single().props?.get("link_kind"))
        assertEquals("p_9", posted.single().props?.get("product_id"))
        assertEquals(0, queue.size())
    }

    @Test
    fun occurredAtAlwaysCarriesMillis() {
        assertEquals("2023-11-14T22:13:20.000Z", analyticsOccurredAt(1_700_000_000_000L))
    }

    @Test
    fun participantCodeRejectsSpacesAndLongValues() {
        assertTrue(PARTICIPANT_CODE.matches("a-11111111-1111-1111-1111-111111111111"))
        assertFalse(PARTICIPANT_CODE.matches("has space"))
        assertFalse(PARTICIPANT_CODE.matches("x".repeat(41)))
        val event = buildAnalyticsEvent(
            context = AnalyticsContext("not a code", "0.1.0", "1", AnalyticsSessionType.PARTICIPANT),
            name = AnalyticsEventName.LOOK_VIEWED,
            eventId = "evt",
            occurredAtMillis = 0L,
        )
        assertNull(event.participantId)
    }

    @Test
    fun deliveryKeeps200Drops400And413AndRetriesTheRest() {
        assertEquals(AnalyticsDelivery.STORED, analyticsDelivery(200))
        assertEquals(AnalyticsDelivery.REJECTED, analyticsDelivery(400))
        assertEquals(AnalyticsDelivery.REJECTED, analyticsDelivery(413))
        assertEquals(AnalyticsDelivery.RETRY, analyticsDelivery(429))
        assertEquals(AnalyticsDelivery.RETRY, analyticsDelivery(500))
        assertEquals(AnalyticsDelivery.RETRY, analyticsDelivery(-1))
        assertEquals(listOf(2_000L, 5_000L, 15_000L, 60_000L, 300_000L), (0..4).map { analyticsRetryDelayMs(it) })
    }

    @Test
    fun queueDropsTheOldestPastOneThousand() {
        val file = tempFile("queue.json")
        val queue = AnalyticsQueue(file, maxEvents = 1000)
        repeat(1001) { index ->
            queue.add(sample(index.toString()))
        }
        assertEquals(1000, queue.size())
        assertEquals("1", queue.peek(1).single().eventId)
        assertEquals("1000", queue.peek(1000).last().eventId)
    }

    @Test
    fun trackOnceClaimsAKeyOnlyTheFirstTime() {
        val once = TrackOnce(tempFile("once.txt"))
        assertTrue(once.claim("looks:session"))
        assertFalse(once.claim("looks:session"))
        assertTrue(once.claim("looks:other"))
    }

    @Test
    fun aRejectedBatchLeavesTheQueueAndARetryWaitsThenStores() = runTest {
        val dir = File(System.getProperty("java.io.tmpdir"), "analytics-${System.nanoTime()}").apply { mkdirs() }
        val queue = AnalyticsQueue(File(dir, "queue.json"))
        val delays = mutableListOf<Long>()
        var calls = 0
        val tracker = tracker(this, queue, delays) {
            calls++
            when (calls) {
                1 -> 500
                else -> 200
            }
        }
        tracker.track(AnalyticsEventName.SESSION_STARTED, sessionId = "s")
        advanceUntilIdle()
        assertEquals(listOf(2_000L), delays)
        assertEquals(0, queue.size())
        assertEquals(2, calls)

        calls = 0
        val rejecting = tracker(this, queue, delays) { 400 }
        rejecting.track(AnalyticsEventName.LOOK_SELECTED, sessionId = "s")
        advanceUntilIdle()
        assertEquals(0, queue.size())
    }

    private fun tracker(
        scope: TestScope,
        queue: AnalyticsQueue,
        delays: MutableList<Long>,
        post: suspend (List<org.hechura.app.domain.AnalyticsEvent>) -> Int,
    ) = AnalyticsTracker(
        queue = queue,
        once = TrackOnce(File(queueFileSibling(queue), "once.txt")),
        scope = scope,
        context = { AnalyticsContext("a-install", "0.1.0", "1", AnalyticsSessionType.INTERNAL) },
        post = post,
        sleep = { delays.add(it) },
        newEventId = { "evt-${delays.size}-${queue.size()}" },
        now = { 1_700_000_000_000L },
    )

    private fun sample(id: String) = buildAnalyticsEvent(
        context = AnalyticsContext("a-install", "0.1.0", "1", AnalyticsSessionType.INTERNAL),
        name = AnalyticsEventName.SESSION_STARTED,
        eventId = id,
        occurredAtMillis = 0L,
    )

    private fun tempFile(name: String): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "analytics-${System.nanoTime()}")
        dir.mkdirs()
        return File(dir, name)
    }

    private fun queueFileSibling(queue: AnalyticsQueue): File = System.getProperty("java.io.tmpdir").let { File(it) }

    @Test
    fun uploadErrorsGetAReasonTheServerAccepts() {
        val code = Regex("^[a-z0-9_]{1,48}$")
        val cases = mapOf(
            HechuraException.Server(503, "") to "server_error_503",
            HechuraException.Server(504, "") to "server_timeout",
            HechuraException.Server(429, "") to "rate_limited",
            HechuraException.Server(413, "") to "request_rejected_413",
            HechuraException.Network(java.net.SocketTimeoutException()) to "timeout",
            HechuraException.Network(java.net.UnknownHostException()) to "network",
            HechuraException.Decoding(IllegalStateException()) to "invalid_response",
            HechuraException.Encoding() to "client_error",
            IllegalStateException() to "unknown",
        )
        for ((error, reason) in cases) {
            assertEquals(reason, analyticsErrorReason(error))
            assertTrue(code.matches(analyticsErrorReason(error)))
        }
    }

    @Test
    fun errorReasonIsEncoded() {
        val event = buildAnalyticsEvent(
            context = AnalyticsContext("a-install", "0.1.0", "1", AnalyticsSessionType.INTERNAL),
            name = AnalyticsEventName.STEP_COMPLETED,
            eventId = "evt-2",
            occurredAtMillis = 1_700_000_000_000L,
            errorReason = "timeout",
        )
        val json = HechuraJson.encodeToString(org.hechura.app.domain.AnalyticsEvent.serializer(), event)
        assertTrue(json.contains(""""error_reason":"timeout""""))
    }
}

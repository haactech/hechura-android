package org.hechura.app.data

import java.io.File
import kotlinx.serialization.builtins.ListSerializer
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hechura.app.domain.AnalyticsContext
import org.hechura.app.domain.AnalyticsDelivery
import org.hechura.app.domain.AnalyticsEvent
import org.hechura.app.domain.AnalyticsEventName
import org.hechura.app.domain.AnalyticsResult
import org.hechura.app.domain.AnalyticsStep
import org.hechura.app.domain.analyticsDelivery
import org.hechura.app.domain.analyticsRetryDelayMs
import org.hechura.app.domain.buildAnalyticsEvent
import org.hechura.app.json.HechuraJson

private const val BATCH_SIZE = 50
private const val MAX_ATTEMPTS = 5

/**
 * Disk queue for `POST /events`. A full queue drops the oldest event.
 * `trackOnce` remembers the key on disk so a retry of the same flow does not
 * double-count. Delivery never throws into the UI.
 */
class AnalyticsTracker(
    private val queue: AnalyticsQueue,
    private val once: TrackOnce,
    private val scope: CoroutineScope,
    private val context: () -> AnalyticsContext,
    private val post: suspend (List<AnalyticsEvent>) -> Int,
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    private val newEventId: () -> String = { UUID.randomUUID().toString() },
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    private val drainMutex = Mutex()

    fun track(
        name: AnalyticsEventName,
        flowId: String? = null,
        sessionId: String? = null,
        generationId: String? = null,
        step: AnalyticsStep? = null,
        result: AnalyticsResult? = null,
        durationMs: Long? = null,
        errorReason: String? = null,
        props: Map<String, String>? = null,
    ) {
        queue.add(
            buildAnalyticsEvent(
                context = context(),
                name = name,
                eventId = newEventId(),
                occurredAtMillis = now(),
                flowId = flowId,
                sessionId = sessionId,
                generationId = generationId,
                step = step,
                result = result,
                durationMs = durationMs,
                errorReason = errorReason,
                props = props,
            ),
        )
        scope.launch { drain() }
    }

    fun trackOnce(key: String, block: () -> Unit) {
        if (once.claim(key)) block()
    }

    private suspend fun drain() {
        drainMutex.withLock {
            var attempt = 0
            while (true) {
                val batch = queue.peek(BATCH_SIZE)
                if (batch.isEmpty()) return
                val status = runCatching { post(batch) }.getOrDefault(-1)
                when (analyticsDelivery(status)) {
                    AnalyticsDelivery.STORED, AnalyticsDelivery.REJECTED -> {
                        queue.remove(batch.map { it.eventId }.toSet())
                        attempt = 0
                    }
                    AnalyticsDelivery.RETRY -> {
                        if (attempt >= MAX_ATTEMPTS) return
                        sleep(analyticsRetryDelayMs(attempt))
                        attempt++
                    }
                }
            }
        }
    }
}

class AnalyticsQueue(
    private val file: File,
    private val maxEvents: Int = 1000,
) {
    private val lock = Any()

    fun add(event: AnalyticsEvent) = synchronized(lock) {
        write(read() + event)
    }

    fun peek(limit: Int): List<AnalyticsEvent> = synchronized(lock) {
        read().take(limit)
    }

    fun remove(ids: Set<String>) = synchronized(lock) {
        if (ids.isEmpty()) return
        write(read().filterNot { it.eventId in ids })
    }

    fun size(): Int = synchronized(lock) { read().size }

    private fun read(): List<AnalyticsEvent> {
        if (!file.exists() || file.length() == 0L) return emptyList()
        return runCatching {
            HechuraJson.decodeFromString<List<AnalyticsEvent>>(file.readText())
        }.getOrDefault(emptyList())
    }

    private fun write(events: List<AnalyticsEvent>) {
        val kept = if (events.size <= maxEvents) events else events.takeLast(maxEvents)
        file.parentFile?.mkdirs()
        file.writeText(HechuraJson.encodeToString(ListSerializer(AnalyticsEvent.serializer()), kept))
    }
}

class TrackOnce(private val file: File) {
    private val lock = Any()

    fun claim(key: String): Boolean = synchronized(lock) {
        val known = read()
        if (key in known) return false
        file.parentFile?.mkdirs()
        file.writeText((known + key).joinToString("\n"))
        true
    }

    private fun read(): Set<String> {
        if (!file.exists()) return emptySet()
        return file.readText().lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
}

class InstallIdStore(private val file: File) {
    fun get(): String {
        val existing = if (file.exists()) file.readText().trim() else ""
        if (existing.startsWith("a-") && existing.length <= 40) return existing
        val created = "a-${UUID.randomUUID()}"
        file.parentFile?.mkdirs()
        file.writeText(created)
        return created
    }
}

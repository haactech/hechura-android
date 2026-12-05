package org.hechura.app.domain

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Closed list of event names the server accepts. */
@Serializable
enum class AnalyticsEventName {
    @SerialName("session_started") SESSION_STARTED,
    @SerialName("step_started") STEP_STARTED,
    @SerialName("step_completed") STEP_COMPLETED,
    @SerialName("look_viewed") LOOK_VIEWED,
    @SerialName("look_selected") LOOK_SELECTED,
    @SerialName("product_viewed") PRODUCT_VIEWED,
    @SerialName("merchant_link_opened") MERCHANT_LINK_OPENED,
    @SerialName("store_directions_opened") STORE_DIRECTIONS_OPENED,
    @SerialName("purchase_marked") PURCHASE_MARKED,
}

@Serializable
enum class AnalyticsStep {
    @SerialName("onboarding") ONBOARDING,
    @SerialName("photo_consent") PHOTO_CONSENT,
    @SerialName("camera_permission") CAMERA_PERMISSION,
    @SerialName("photo_capture") PHOTO_CAPTURE,
    @SerialName("photo_review") PHOTO_REVIEW,
    @SerialName("photo_upload") PHOTO_UPLOAD,
    @SerialName("location_consent") LOCATION_CONSENT,
    @SerialName("agent_response") AGENT_RESPONSE,
    @SerialName("question") QUESTION,
    @SerialName("style_direction") STYLE_DIRECTION,
    @SerialName("recommendation") RECOMMENDATION,
    @SerialName("looks_wait") LOOKS_WAIT,
}

@Serializable
enum class AnalyticsResult {
    @SerialName("completed") COMPLETED,
    @SerialName("skipped") SKIPPED,
    @SerialName("granted") GRANTED,
    @SerialName("denied") DENIED,
    @SerialName("confirmed") CONFIRMED,
    @SerialName("retaken") RETAKEN,
    @SerialName("success") SUCCESS,
    @SerialName("error") ERROR,
    @SerialName("cancelled") CANCELLED,
    @SerialName("allowed") ALLOWED,
    @SerialName("answered") ANSWERED,
    @SerialName("selected") SELECTED,
    @SerialName("none") NONE,
    @SerialName("closed") CLOSED,
    @SerialName("ready") READY,
    @SerialName("failed") FAILED,
}

@Serializable
enum class AnalyticsSessionType {
    @SerialName("internal") INTERNAL,
    @SerialName("demo") DEMO,
    @SerialName("participant") PARTICIPANT,
}

enum class AnalyticsDelivery { STORED, REJECTED, RETRY }

/** 200 is stored. 400 and 413 drop the batch. Anything else stays queued. */
fun analyticsDelivery(status: Int): AnalyticsDelivery = when (status) {
    200 -> AnalyticsDelivery.STORED
    400, 413 -> AnalyticsDelivery.REJECTED
    else -> AnalyticsDelivery.RETRY
}

private val retryDelaysMs = longArrayOf(2_000, 5_000, 15_000, 60_000, 300_000)

fun analyticsRetryDelayMs(attempt: Int): Long =
    retryDelaysMs.getOrElse(attempt.coerceAtLeast(0)) { retryDelaysMs.last() }

/** Server participant codes. Anything else is omitted rather than sent. */
val PARTICIPANT_CODE = Regex("^[A-Za-z0-9_-]{1,40}$")

private val occurredAtFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

fun analyticsOccurredAt(epochMillis: Long): String =
    occurredAtFormat.format(Instant.ofEpochMilli(epochMillis))

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class AnalyticsEvent(
    val eventId: String,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) val schemaVersion: Int = 1,
    val name: AnalyticsEventName,
    val occurredAt: String,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) val platform: String = "android",
    val participantId: String? = null,
    val flowId: String? = null,
    val sessionId: String? = null,
    val generationId: String? = null,
    val appVersion: String? = null,
    val appBuild: String? = null,
    val sessionType: AnalyticsSessionType? = null,
    val step: AnalyticsStep? = null,
    val result: AnalyticsResult? = null,
    val durationMs: Long? = null,
    val errorReason: String? = null,
    val props: Map<String, String>? = null,
)

@Serializable
data class AnalyticsBatch(val events: List<AnalyticsEvent>)

data class AnalyticsContext(
    val installId: String,
    val appVersion: String,
    val appBuild: String,
    val sessionType: AnalyticsSessionType,
)

fun buildAnalyticsEvent(
    context: AnalyticsContext,
    name: AnalyticsEventName,
    eventId: String,
    occurredAtMillis: Long,
    flowId: String? = null,
    sessionId: String? = null,
    generationId: String? = null,
    step: AnalyticsStep? = null,
    result: AnalyticsResult? = null,
    durationMs: Long? = null,
    errorReason: String? = null,
    props: Map<String, String>? = null,
): AnalyticsEvent = AnalyticsEvent(
    eventId = eventId,
    name = name,
    occurredAt = analyticsOccurredAt(occurredAtMillis),
    participantId = context.installId.takeIf { PARTICIPANT_CODE.matches(it) },
    flowId = flowId,
    sessionId = sessionId,
    generationId = generationId,
    appVersion = context.appVersion,
    appBuild = context.appBuild,
    sessionType = context.sessionType,
    step = step,
    result = result,
    durationMs = durationMs,
    errorReason = errorReason,
    props = props?.takeIf { it.isNotEmpty() },
)

/**
 * Names a failed request in the words the server accepts for error_reason,
 * the same as the iOS app. The HTTP status goes into the reason because
 * Android events carry no props.
 */
fun analyticsErrorReason(error: Throwable): String = when (error) {
    is kotlinx.coroutines.CancellationException -> "cancelled"
    is org.hechura.app.data.HechuraException.Server -> when (error.status) {
        408, 504 -> "server_timeout"
        429 -> "rate_limited"
        in 500..599 -> "server_error_${error.status}"
        else -> "request_rejected_${error.status}"
    }
    is org.hechura.app.data.HechuraException.Network ->
        if (error.cause is java.net.SocketTimeoutException) "timeout" else "network"
    is org.hechura.app.data.HechuraException.Decoding -> "invalid_response"
    is org.hechura.app.data.HechuraException.Encoding -> "client_error"
    else -> "unknown"
}

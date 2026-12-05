package org.hechura.app.domain

/** How long the last photo stays on the phone. The camera screen says this number. */
const val LAST_PHOTO_RETENTION_DAYS = 7

const val LAST_PHOTO_RETENTION_MS = LAST_PHOTO_RETENTION_DAYS * 24L * 60L * 60L * 1000L

fun lastPhotoExpired(
    savedAtMs: Long,
    nowMs: Long,
    retentionMs: Long = LAST_PHOTO_RETENTION_MS,
): Boolean = nowMs - savedAtMs >= retentionMs

fun shouldOfferLastPhoto(savedAtMs: Long?, nowMs: Long): Boolean =
    savedAtMs != null && !lastPhotoExpired(savedAtMs, nowMs)

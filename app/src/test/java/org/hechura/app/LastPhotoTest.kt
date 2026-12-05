package org.hechura.app

import java.io.File
import org.hechura.app.data.LastPhotoStore
import org.hechura.app.domain.LAST_PHOTO_RETENTION_DAYS
import org.hechura.app.domain.LAST_PHOTO_RETENTION_MS
import org.hechura.app.domain.lastPhotoExpired
import org.hechura.app.domain.shouldOfferLastPhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LastPhotoTest {
    @Test
    fun thePhotoIsOfferedForSevenDaysAndThenDeleted() {
        val savedAt = 1_000L
        assertFalse(lastPhotoExpired(savedAt, savedAt + LAST_PHOTO_RETENTION_MS - 1))
        assertTrue(lastPhotoExpired(savedAt, savedAt + LAST_PHOTO_RETENTION_MS))
        assertEquals(7, LAST_PHOTO_RETENTION_DAYS)
        assertTrue(shouldOfferLastPhoto(savedAt, savedAt + 1_000))
        assertFalse(shouldOfferLastPhoto(null, savedAt))
        assertFalse(shouldOfferLastPhoto(savedAt, savedAt + LAST_PHOTO_RETENTION_MS))
    }

    @Test
    fun theStoreReturnsTheJpegUntilTheWindowEnds() {
        val dir = kotlin.io.path.createTempDirectory("last-photo").toFile()
        var now = 10_000L
        val store = LastPhotoStore(dir, retentionMs = 1_000L, clock = { now })
        assertFalse(store.available())
        store.save(byteArrayOf(1, 2, 3))
        assertTrue(store.available())
        assertTrue(store.load()!!.contentEquals(byteArrayOf(1, 2, 3)))

        now = 10_999L
        assertTrue(store.available())

        now = 11_000L
        assertFalse(store.available())
        assertNull(store.load())
        assertFalse(File(dir, "last_photo.jpg").exists())
    }
}

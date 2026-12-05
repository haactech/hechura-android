package org.hechura.app.data

import java.io.File
import org.hechura.app.domain.lastPhotoExpired

/**
 * The JPEG of the last photo the person chose to use, kept only on this phone.
 * [clock] is milliseconds. After the retention window the files are deleted.
 */
class LastPhotoStore(
    private val directory: File,
    private val retentionMs: Long,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val photo = File(directory, "last_photo.jpg")
    private val savedAtFile = File(directory, "last_photo_saved_at.txt")

    fun save(jpeg: ByteArray) {
        directory.mkdirs()
        photo.writeBytes(jpeg)
        savedAtFile.writeText(clock().toString())
    }

    fun savedAtMs(): Long? = savedAtFile.takeIf { it.isFile }?.readText()?.trim()?.toLongOrNull()

    fun available(): Boolean {
        val savedAt = savedAtMs() ?: return false
        if (lastPhotoExpired(savedAt, clock(), retentionMs) || !photo.isFile || photo.length() == 0L) {
            clear()
            return false
        }
        return true
    }

    /** The JPEG, or null when there is none or it is past the retention window. */
    fun load(): ByteArray? {
        if (!available()) return null
        return photo.readBytes()
    }

    fun clear() {
        photo.delete()
        savedAtFile.delete()
    }
}

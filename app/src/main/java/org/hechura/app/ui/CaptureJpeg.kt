package org.hechura.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import java.io.File
import kotlin.math.max
import org.hechura.app.domain.ExifOrientation
import org.hechura.app.domain.prepareCaptureImage

/**
 * Reads a CameraX JPEG, applies its EXIF orientation, then shrinks the
 * upright photo. Decoding alone leaves the sensor buffer on its side.
 */
fun decodeCaptureJpeg(file: File, maxEdge: Int = 2000): Bitmap? {
    val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return null
    val orientation = readExifOrientation(file)
    val upright = if (
        orientation == ExifOrientation.UNDEFINED ||
        orientation == ExifOrientation.NORMAL
    ) {
        decoded
    } else {
        val pixels = IntArray(decoded.width * decoded.height)
        decoded.getPixels(pixels, 0, decoded.width, 0, 0, decoded.width, decoded.height)
        val prepared = prepareCaptureImage(
            width = decoded.width,
            height = decoded.height,
            pixels = pixels,
            orientation = orientation,
            maxEdge = Int.MAX_VALUE,
        )
        val bitmap = Bitmap.createBitmap(prepared.width, prepared.height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(prepared.pixels, 0, prepared.width, 0, 0, prepared.width, prepared.height)
        if (!decoded.isRecycled) decoded.recycle()
        bitmap
    }
    return downscaleCapture(upright, maxEdge)
}

internal fun readExifOrientation(file: File): Int =
    runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

internal fun downscaleCapture(bitmap: Bitmap, maxEdge: Int = 2000): Bitmap {
    val edge = max(bitmap.width, bitmap.height)
    if (edge <= maxEdge) return bitmap
    val scale = maxEdge.toFloat() / edge
    val scaled = Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * scale).toInt().coerceAtLeast(1),
        (bitmap.height * scale).toInt().coerceAtLeast(1),
        true,
    )
    if (scaled != bitmap && !bitmap.isRecycled) bitmap.recycle()
    return scaled
}

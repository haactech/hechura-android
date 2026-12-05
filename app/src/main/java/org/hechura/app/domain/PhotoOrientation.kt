package org.hechura.app.domain

/**
 * TIFF/EXIF orientation (tag 274). CameraX writes this when it saves a JPEG.
 * [android.graphics.BitmapFactory] does not read it, so a portrait capture
 * stays in sensor landscape until [uprightImage] runs.
 *
 * The transforms match Android's [android.graphics.Matrix] for the same tag:
 * 90 and 270 are clockwise, and transpose/transverse flip horizontally after
 * that rotation (the same order Glide and the platform galleries use).
 */
object ExifOrientation {
    const val UNDEFINED = 0
    const val NORMAL = 1
    const val FLIP_HORIZONTAL = 2
    const val ROTATE_180 = 3
    const val FLIP_VERTICAL = 4
    const val TRANSPOSE = 5
    const val ROTATE_90 = 6
    const val TRANSVERSE = 7
    const val ROTATE_270 = 8
}

data class OrientedImage(
    val width: Int,
    val height: Int,
    val pixels: IntArray,
)

fun orientedSize(width: Int, height: Int, orientation: Int): Pair<Int, Int> =
    when (orientation) {
        ExifOrientation.ROTATE_90,
        ExifOrientation.ROTATE_270,
        ExifOrientation.TRANSPOSE,
        ExifOrientation.TRANSVERSE,
        -> height to width
        else -> width to height
    }

/** Row-major ARGB pixels, rotated and mirrored so tag 274 displays upright. */
fun uprightImage(width: Int, height: Int, pixels: IntArray, orientation: Int): OrientedImage {
    require(width > 0 && height > 0 && pixels.size == width * height) {
        "pixel buffer ${pixels.size} does not match ${width}x$height"
    }
    return when (orientation) {
        ExifOrientation.FLIP_HORIZONTAL -> flipHorizontal(width, height, pixels)
        ExifOrientation.ROTATE_180 -> rotate180(width, height, pixels)
        ExifOrientation.FLIP_VERTICAL -> flipVertical(width, height, pixels)
        ExifOrientation.ROTATE_90 -> rotate90CW(width, height, pixels)
        ExifOrientation.ROTATE_270 -> rotate270CW(width, height, pixels)
        ExifOrientation.TRANSPOSE -> {
            val turned = rotate90CW(width, height, pixels)
            flipHorizontal(turned.width, turned.height, turned.pixels)
        }
        ExifOrientation.TRANSVERSE -> {
            val turned = rotate270CW(width, height, pixels)
            flipHorizontal(turned.width, turned.height, turned.pixels)
        }
        else -> OrientedImage(width, height, pixels)
    }
}

/** Rotate first, then shrink the upright photo so the long edge is at most [maxEdge]. */
fun prepareCaptureImage(
    width: Int,
    height: Int,
    pixels: IntArray,
    orientation: Int,
    maxEdge: Int = 2000,
): OrientedImage = downscaleImage(uprightImage(width, height, pixels, orientation), maxEdge)

fun downscaleImage(image: OrientedImage, maxEdge: Int): OrientedImage {
    val edge = maxOf(image.width, image.height)
    if (maxEdge <= 0 || edge <= maxEdge) return image
    val scale = maxEdge.toFloat() / edge
    val nw = (image.width * scale).toInt().coerceAtLeast(1)
    val nh = (image.height * scale).toInt().coerceAtLeast(1)
    val out = IntArray(nw * nh)
    for (y in 0 until nh) {
        val sy = (y.toLong() * image.height / nh).toInt().coerceIn(0, image.height - 1)
        for (x in 0 until nw) {
            val sx = (x.toLong() * image.width / nw).toInt().coerceIn(0, image.width - 1)
            out[y * nw + x] = image.pixels[sy * image.width + sx]
        }
    }
    return OrientedImage(nw, nh, out)
}

private fun rotate90CW(width: Int, height: Int, pixels: IntArray): OrientedImage {
    val nw = height
    val nh = width
    val out = IntArray(nw * nh)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val dx = height - 1 - y
            val dy = x
            out[dy * nw + dx] = pixels[y * width + x]
        }
    }
    return OrientedImage(nw, nh, out)
}

private fun rotate270CW(width: Int, height: Int, pixels: IntArray): OrientedImage {
    val nw = height
    val nh = width
    val out = IntArray(nw * nh)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val dx = y
            val dy = width - 1 - x
            out[dy * nw + dx] = pixels[y * width + x]
        }
    }
    return OrientedImage(nw, nh, out)
}

private fun rotate180(width: Int, height: Int, pixels: IntArray): OrientedImage {
    val out = IntArray(pixels.size)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val dx = width - 1 - x
            val dy = height - 1 - y
            out[dy * width + dx] = pixels[y * width + x]
        }
    }
    return OrientedImage(width, height, out)
}

private fun flipHorizontal(width: Int, height: Int, pixels: IntArray): OrientedImage {
    val out = IntArray(pixels.size)
    for (y in 0 until height) {
        for (x in 0 until width) {
            out[y * width + (width - 1 - x)] = pixels[y * width + x]
        }
    }
    return OrientedImage(width, height, out)
}

private fun flipVertical(width: Int, height: Int, pixels: IntArray): OrientedImage {
    val out = IntArray(pixels.size)
    for (y in 0 until height) {
        for (x in 0 until width) {
            out[(height - 1 - y) * width + x] = pixels[y * width + x]
        }
    }
    return OrientedImage(width, height, out)
}

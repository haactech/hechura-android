package org.hechura.app

import org.hechura.app.domain.ExifOrientation
import org.hechura.app.domain.orientedSize
import org.hechura.app.domain.prepareCaptureImage
import org.hechura.app.domain.uprightImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PhotoOrientationTest {
    @Test
    fun aNormalTagLeavesTheBufferAlone() {
        val pixels = intArrayOf(1, 2, 3, 4)
        val upright = uprightImage(2, 2, pixels, ExifOrientation.NORMAL)
        assertSame(pixels, upright.pixels)
        assertEquals(2, upright.width)
        assertEquals(2, upright.height)
        assertEquals(1080 to 1920, orientedSize(1080, 1920, ExifOrientation.UNDEFINED))
    }

    @Test
    fun sensorLandscapeWithRotate90StandsTheBodyUp() {
        // CameraX's usual portrait capture: a landscape buffer whose left edge
        // is the top of the phone, tagged ORIENTATION_ROTATE_90 (6).
        val head = 0xFFFF0000.toInt()
        val feet = 0xFF00AA44.toInt()
        val width = 6
        val height = 2
        val pixels = IntArray(width * height)
        pixels[0 * width + 0] = head
        pixels[1 * width + (width - 1)] = feet

        val upright = uprightImage(width, height, pixels, ExifOrientation.ROTATE_90)
        assertEquals(height to width, upright.width to upright.height)
        assertEquals(head, upright.pixels[0 * upright.width + (upright.width - 1)])
        assertEquals(feet, upright.pixels[(upright.height - 1) * upright.width + 0])
        assertEquals(1080 to 1920, orientedSize(1920, 1080, ExifOrientation.ROTATE_90))
    }

    @Test
    fun rotate270And180MatchAClockwiseMatrix() {
        val source = intArrayOf(
            1, 2,
            3, 4,
        )
        val turned = uprightImage(2, 2, source, ExifOrientation.ROTATE_270)
        assertEquals(intArrayOf(2, 4, 1, 3).toList(), turned.pixels.toList())

        val flipped = uprightImage(2, 2, source, ExifOrientation.ROTATE_180)
        assertEquals(intArrayOf(4, 3, 2, 1).toList(), flipped.pixels.toList())
    }

    @Test
    fun mirrorsMatchTheExifTag() {
        val source = intArrayOf(
            1, 2, 3,
            4, 5, 6,
        )
        val horizontal = uprightImage(3, 2, source, ExifOrientation.FLIP_HORIZONTAL)
        assertEquals(intArrayOf(3, 2, 1, 6, 5, 4).toList(), horizontal.pixels.toList())
        val vertical = uprightImage(3, 2, source, ExifOrientation.FLIP_VERTICAL)
        assertEquals(intArrayOf(4, 5, 6, 1, 2, 3).toList(), vertical.pixels.toList())
    }

    @Test
    fun transposeFlipsAfterTheQuarterTurn() {
        val source = intArrayOf(
            1, 2,
            3, 4,
        )
        // Rotate 90 clockwise, then mirror horizontally:
        // 1 2    3 1    1 3
        // 3 4 -> 4 2 -> 2 4
        val transposed = uprightImage(2, 2, source, ExifOrientation.TRANSPOSE)
        assertEquals(intArrayOf(1, 3, 2, 4).toList(), transposed.pixels.toList())
        val transverse = uprightImage(2, 2, source, ExifOrientation.TRANSVERSE)
        // Rotate 270 clockwise, then mirror horizontally:
        // 1 2    2 4    4 2
        // 3 4 -> 1 3 -> 3 1
        assertEquals(intArrayOf(4, 2, 3, 1).toList(), transverse.pixels.toList())
    }

    @Test
    fun theLongEdgeIsReducedOnlyAfterThePhotoIsUpright() {
        val width = 8
        val height = 2
        val head = 7
        val pixels = IntArray(width * height)
        pixels[(height - 1) * width] = head
        val prepared = prepareCaptureImage(width, height, pixels, ExifOrientation.ROTATE_90, maxEdge = 4)
        // 8x2 rotated is 2x8, then the long edge 8 shrinks to 4 -> 1x4.
        // The marker sits on the stored left edge, which is the top after the turn.
        assertEquals(1, prepared.width)
        assertEquals(4, prepared.height)
        assertEquals(head, prepared.pixels[0])
    }

    @Test
    fun anUnknownTagDoesNotRotate() {
        val pixels = intArrayOf(9, 8, 7, 6)
        val upright = uprightImage(2, 2, pixels, orientation = 99)
        assertSame(pixels, upright.pixels)
    }
}

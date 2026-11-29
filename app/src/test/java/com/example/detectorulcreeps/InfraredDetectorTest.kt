package com.example.detectorulcreeps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InfraredDetectorTest {
    private val width = 160
    private val height = 120
    private val detector = InfraredDetector()

    private fun frame(background: Int, bright: (x: Int, y: Int) -> Boolean): LumaFrame {
        val data = ByteArray(width * height)
        for (y in 0 until height) for (x in 0 until width) data[y * width + x] = (if (bright(x, y)) 255 else background).toByte()
        return LumaFrame(width, height, width, data)
    }

    private fun disk(cx: Int, cy: Int, r: Int) = { x: Int, y: Int -> (x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r }

    /** Planuri de culoare neutre (128), cu o regiune colorată în jurul punctului. */
    private fun chroma(u: Int, v: Int, around: Pair<Int, Int>? = null): ChromaPlanes {
        val cw = width / 2
        val ch = height / 2
        val uu = ByteArray(cw * ch) { 128.toByte() }
        val vv = ByteArray(cw * ch) { 128.toByte() }
        if (around != null) {
            for (y in 0 until ch) for (x in 0 until cw) {
                if ((x - around.first / 2) * (x - around.first / 2) + (y - around.second / 2) * (y - around.second / 2) <= 25) {
                    uu[y * cw + x] = u.toByte()
                    vv[y * cw + x] = v.toByte()
                }
            }
        }
        return ChromaPlanes(uu, vv, width, height, rowStride = cw, pixelStride = 1)
    }

    @Test
    fun `un punct violet intr-o incapere intunecata este detectat cu scor intreg`() {
        val result = detector.detect(frame(10, disk(80, 60, 3)), chroma(160, 140, 80 to 60))
        assertFalse(result.tooBright)
        assertEquals(1, result.detection.blobs.size)
        assertTrue(result.detection.score > 0.8f)
    }

    @Test
    fun `un punct alb este detectat, dar cu scor mai mic decat unul violet`() {
        val violet = detector.detect(frame(10, disk(80, 60, 3)), chroma(160, 140, 80 to 60)).detection.score
        val white = detector.detect(frame(10, disk(80, 60, 3)), chroma(128, 128)).detection.score
        assertTrue(white > 0f)
        assertTrue(white < violet)
        assertEquals(violet * 0.7f, white, 0.01f)
    }

    @Test
    fun `fara planuri de culoare punctul este tratat ca alb`() {
        val withoutChroma = detector.detect(frame(10, disk(80, 60, 3)), null).detection.score
        val white = detector.detect(frame(10, disk(80, 60, 3)), chroma(128, 128)).detection.score
        assertEquals(white, withoutChroma, 0.001f)
    }

    @Test
    fun `intr-o incapere luminoasa testul nu are sens`() {
        val result = detector.detect(frame(150, disk(80, 60, 4)), null)
        assertTrue(result.tooBright)
        assertTrue(result.detection.blobs.isEmpty())
        assertEquals(0f, result.detection.score, 0f)
    }

    @Test
    fun `o incapere intunecata fara puncte nu da detectie`() {
        val result = detector.detect(frame(10) { _, _ -> false }, chroma(128, 128))
        assertFalse(result.tooBright)
        assertTrue(result.detection.blobs.isEmpty())
    }

    @Test
    fun `o zona luminoasa mare nu este un LED`() {
        val result = detector.detect(frame(10) { x, y -> x in 40..110 && y in 30..90 }, chroma(160, 140, 75 to 60))
        assertTrue(result.detection.blobs.isEmpty())
    }

    @Test
    fun `modurile se parcurg in ordine, iar infrarosul se omite fara camera frontala`() {
        assertEquals(ScanMode.SINGLE, ScanMode.DIFFERENCE.next(true))
        assertEquals(ScanMode.INFRARED, ScanMode.SINGLE.next(true))
        assertEquals(ScanMode.DIFFERENCE, ScanMode.INFRARED.next(true))
        assertEquals(ScanMode.DIFFERENCE, ScanMode.SINGLE.next(false))
    }

    @Test
    fun `procesorul optic pastreaza starea de lumina prea mare`() {
        val state = OpticProcessor().process(OpticDetection(0f, emptyList()), tooBright = true)
        assertTrue(state.tooBright)
        assertFalse(OpticProcessor().process(OpticDetection(0f, emptyList())).tooBright)
    }
}

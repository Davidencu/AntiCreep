package com.example.detectorulcreeps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LensPatchTest {
    private val width = 160
    private val height = 120

    private fun frame(value: (x: Int, y: Int) -> Int): LumaFrame {
        val data = ByteArray(width * height)
        for (y in 0 until height) for (x in 0 until width) data[y * width + x] = value(x, y).toByte()
        return LumaFrame(width, height, width, data)
    }

    private fun blobAt(cx: Int, cy: Int, size: Int = 7, score: Float = 1f) =
        Blob(cx / width.toFloat(), cy / height.toFloat(), size / width.toFloat(), size / height.toFloat(), score)

    @Test
    fun `decupajul are marimea ceruta si valori intre 0 si 255`() {
        val patch = cropPatch(frame { x, _ -> x }, blobAt(80, 60))
        assertEquals(PATCH_SIZE * PATCH_SIZE, patch.size)
        assertTrue(patch.all { it in 0..255 })
    }

    @Test
    fun `punctul luminos ajunge in centrul decupajului, iar imprejurimile raman intunecate`() {
        val f = frame { x, y -> if ((x - 80) * (x - 80) + (y - 60) * (y - 60) <= 9) 255 else 20 }
        val patch = cropPatch(f, blobAt(80, 60))
        val c = PATCH_SIZE / 2
        assertEquals(255, patch[c * PATCH_SIZE + c])
        assertEquals(20, patch[0])
        assertEquals(20, patch[PATCH_SIZE * PATCH_SIZE - 1])
    }

    @Test
    fun `la marginea imaginii decupajul repeta ultimul pixel, fara erori`() {
        val patch = cropPatch(frame { x, _ -> if (x == 0) 200 else 10 }, blobAt(0, 0))
        assertEquals(200, patch[0])
        assertEquals(PATCH_SIZE * PATCH_SIZE, patch.size)
    }

    @Test
    fun `decupajul acopera de patru ori marimea punctului, dar cel putin 24 de pixeli`() {
        // un punct de 2 pixeli: decupajul are 24 de pixeli, deci un pixel de imagine ocupă mai mulți pixeli de decupaj
        val f = frame { x, _ -> x }
        val small = cropPatch(f, blobAt(80, 60, size = 2))
        val span = small[PATCH_SIZE - 1] - small[0]
        assertTrue("span=$span", span in 20..26)
    }

    @Test
    fun `fara retea neuronala punctele raman neschimbate`() {
        val blobs = listOf(blobAt(80, 60, score = 0.8f))
        assertEquals(blobs, combineWithModel(blobs, emptyList()))
    }

    @Test
    fun `reteaua respinge un punct pe care il crede altceva si mediaza scorul la celelalte`() {
        val blobs = listOf(blobAt(20, 20, score = 0.8f), blobAt(100, 60, score = 0.6f))
        val combined = combineWithModel(blobs, listOf(0.05f, 0.9f))
        assertEquals(1, combined.size)
        assertEquals((0.6f + 0.9f) / 2f, combined.single().score, 0.001f)
    }

    @Test
    fun `numele fisierului incepe cu sesiunea`() {
        assertEquals("abc_1700000000000_2.png", datasetFileName("abc", 1_700_000_000_000L, 2))
    }
}

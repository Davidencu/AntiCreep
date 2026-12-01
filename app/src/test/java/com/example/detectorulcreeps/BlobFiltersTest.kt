package com.example.detectorulcreeps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlobFiltersTest {
    private val width = 160
    private val height = 120
    private val detector = FrameDifferenceDetector()

    private fun frame(value: (x: Int, y: Int) -> Int): LumaFrame {
        val data = ByteArray(width * height)
        for (y in 0 until height) for (x in 0 until width) data[y * width + x] = value(x, y).toByte()
        return LumaFrame(width, height, width, data)
    }

    private fun inDisk(x: Int, y: Int, cx: Int, cy: Int, r: Int) = (x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r

    private fun blobAt(cx: Int, cy: Int, size: Int = 7, score: Float = 1f) =
        Blob(cx / width.toFloat(), cy / height.toFloat(), size / width.toFloat(), size / height.toFloat(), score)

    // --- contrast local și sursă de lumină ---

    @Test
    fun `un punct pe fond intunecat este izolat`() {
        val f = frame { x, y -> if (inDisk(x, y, 80, 60, 3)) 255 else 30 }
        assertTrue(ringMean(f, blobAt(80, 60)) <= 40)
        assertTrue(isIsolated(f, blobAt(80, 60)))
    }

    @Test
    fun `un punct pe fond luminos nu este izolat`() {
        val f = frame { x, y -> if (inDisk(x, y, 80, 60, 3)) 255 else 210 }
        assertFalse(isIsolated(f, blobAt(80, 60)))
    }

    @Test
    fun `un punct deja luminos fara bliț este o sursa de lumina`() {
        val off = frame { x, y -> if (inDisk(x, y, 80, 60, 3)) 190 else 20 }
        assertFalse(isNotLightSource(off, blobAt(80, 60)))
        val dark = frame { _, _ -> 20 }
        assertTrue(isNotLightSource(dark, blobAt(80, 60)))
    }

    // --- diferența dintre cadre ---

    @Test
    fun `un bec luminos si fara bliț este respins chiar daca blitul il face putin mai luminos`() {
        // expunerea automată îl face mai luminos în cadrul cu bliț: diferența (255 - 170 = 85) trece de prag
        val off = frame { x, y -> if (inDisk(x, y, 80, 60, 3)) 170 else 20 }
        val on = frame { x, y -> if (inDisk(x, y, 80, 60, 3)) 255 else 25 }
        val d = detector.detect(off, on)!!
        assertTrue(d.blobs.isEmpty())
        assertEquals(0f, d.score, 0f)
    }

    @Test
    fun `o sclipire pe un fond luminos, de pe corpul unei camere, este respinsa`() {
        val off = frame { x, y -> if (inDisk(x, y, 80, 60, 3)) 130 else 200 }
        val on = frame { x, y -> if (inDisk(x, y, 80, 60, 3)) 255 else 210 }
        assertTrue(detector.detect(off, on)!!.blobs.isEmpty())
    }

    @Test
    fun `o lentila pe sticla intunecata ramane detectata`() {
        val off = frame { _, _ -> 20 }
        val on = frame { x, y -> if (inDisk(x, y, 80, 60, 3)) 255 else 35 }
        val d = detector.detect(off, on)!!
        assertEquals(1, d.blobs.size)
        assertTrue(d.score > 0.8f)
    }

    // --- unirea chenarelor ---

    @Test
    fun `punctele apropiate se unesc intr-unul singur, cel cu scorul cel mai bun`() {
        val merged = mergeBlobs(listOf(blobAt(80, 60, score = 0.5f), blobAt(84, 62, score = 0.9f), blobAt(77, 58, score = 0.7f)))
        assertEquals(1, merged.size)
        assertEquals(0.9f, merged.single().score, 0f)
    }

    @Test
    fun `punctele departate raman separate, cel mult trei`() {
        val blobs = listOf(blobAt(20, 20, score = 0.9f), blobAt(80, 60, score = 0.8f), blobAt(140, 100, score = 0.7f), blobAt(20, 100, score = 0.6f))
        val merged = mergeBlobs(blobs)
        assertEquals(3, merged.size)
        assertEquals(listOf(0.9f, 0.8f, 0.7f), merged.map { it.score })
    }

    @Test
    fun `unirea nu ascunde aglomeratia din scor`() {
        val cluster = (0 until 5).map { blobAt(80 + it, 60 + it, score = 0.9f) }
        val detection = detectionOf(cluster, display = mergeBlobs(cluster))
        assertEquals(1, detection.blobs.size)
        assertEquals(5, detection.candidates)
        assertEquals(0.9f / (1f + 0.25f * 4), detection.score, 0.001f)
    }

    // --- persistența ---

    @Test
    fun `un punct care apare o singura data nu este confirmat`() {
        val tracker = BlobTracker()
        assertTrue(tracker.update(listOf(blobAt(80, 60))).isEmpty())
        assertTrue(tracker.update(emptyList()).isEmpty())
        assertTrue(tracker.update(listOf(blobAt(80, 60))).isEmpty())
    }

    @Test
    fun `un punct care ramane in acelasi loc este confirmat la a treia aparitie`() {
        val tracker = BlobTracker()
        assertTrue(tracker.update(listOf(blobAt(80, 60))).isEmpty())
        assertTrue(tracker.update(listOf(blobAt(80, 60))).isEmpty())
        assertEquals(1, tracker.update(listOf(blobAt(80, 60))).size)
    }

    @Test
    fun `un punct care se misca incet ramane confirmat`() {
        val tracker = BlobTracker()
        var last = emptyList<Blob>()
        for (i in 0 until 5) last = tracker.update(listOf(blobAt(80 + i * 3, 60)))
        assertEquals(1, last.size)
    }

    @Test
    fun `un punct care sare de la un loc la altul nu este confirmat`() {
        // de la un cadru la altul apare mult în altă parte (25 de pixeli, peste toleranță), deci nu rămâne niciodată în același loc
        val tracker = BlobTracker()
        var out = emptyList<Blob>()
        for (i in 0 until 6) out = tracker.update(listOf(blobAt(10 + i * 25, 60)))
        assertTrue(out.isEmpty())
    }

    @Test
    fun `resetarea sterge istoricul`() {
        val tracker = BlobTracker()
        repeat(3) { tracker.update(listOf(blobAt(80, 60))) }
        tracker.reset()
        assertTrue(tracker.update(listOf(blobAt(80, 60))).isEmpty())
    }

    // --- detecția după confirmare ---

    @Test
    fun `fara punct confirmat scorul este zero`() {
        val raw = OpticDetection(0.9f, listOf(blobAt(80, 60)), candidates = 1)
        val d = confirmedDetection(raw, emptyList())
        assertEquals(0f, d.score, 0f)
        assertTrue(d.blobs.isEmpty())
    }

    @Test
    fun `scorul dupa confirmare pastreaza penalizarea pentru aglomeratie`() {
        val raw = OpticDetection(0.3f, listOf(blobAt(80, 60, score = 0.9f)), candidates = 5)
        val d = confirmedDetection(raw, raw.blobs)
        assertEquals(0.9f / 2f, d.score, 0.001f)
    }

    @Test
    fun `un singur candidat confirmat nu este penalizat`() {
        val raw = OpticDetection(0.9f, listOf(blobAt(80, 60, score = 0.9f)), candidates = 1)
        assertEquals(0.9f, confirmedDetection(raw, raw.blobs).score, 0.001f)
    }
}

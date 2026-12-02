package com.example.detectorulcreeps

import androidx.annotation.StringRes

/** Modurile scanării optice: diferența dintre cadre (implicit), un singur cadru sau infraroșu cu camera frontală. */
enum class ScanMode(@StringRes val labelRes: Int) {
    DIFFERENCE(R.string.mode_difference),
    SINGLE(R.string.mode_single),
    INFRARED(R.string.mode_infrared);

    /** Următorul mod; infraroșul se omite dacă telefonul nu are cameră frontală. */
    fun next(hasFrontCamera: Boolean): ScanMode = when (this) {
        DIFFERENCE -> SINGLE
        SINGLE -> if (hasFrontCamera) INFRARED else DIFFERENCE
        INFRARED -> DIFFERENCE
    }
}

/**
 * Planurile de culoare (U și V, la jumătate de rezoluție) ale unui cadru YUV_420_888.
 * [width] și [height] sunt dimensiunile imaginii întregi; coordonatele cerute sunt tot în pixeli ai imaginii întregi.
 */
class ChromaPlanes(
    val u: ByteArray,
    val v: ByteArray,
    val width: Int,
    val height: Int,
    val rowStride: Int,
    val pixelStride: Int,
) {
    private fun index(x: Int, y: Int): Int =
        (y.coerceIn(0, height - 1) / 2) * rowStride + (x.coerceIn(0, width - 1) / 2) * pixelStride

    fun uAt(x: Int, y: Int): Int = u[index(x, y)].toInt() and 0xFF
    fun vAt(x: Int, y: Int): Int = v[index(x, y)].toInt() and 0xFF
}

/** Rezultatul unui cadru în modul infraroșu. [tooBright]: încăperea este prea luminată pentru test. */
data class InfraredDetection(val detection: OpticDetection, val tooBright: Boolean, val meanLuma: Int)

/**
 * Detector de emisie în infraroșu (F7). Camerele cu vedere nocturnă au LED-uri infraroșii pe care ochiul nu le vede,
 * dar camera frontală a unor telefoane (fără filtru IR) le arată ca puncte mici, foarte luminoase, albe sau violet,
 * într-o încăpere întunecată.
 *
 * Pași: dacă imaginea nu este întunecată, testul nu are sens ([InfraredDetection.tooBright]). Altfel se caută puncte mici,
 * rotunde și foarte luminoase, ca la retroreflexie, dar pe un singur cadru și cu prag mai mic. Un punct cu nuanță violet
 * (albastru peste normal) păstrează scorul întreg; unul alb primește 0,7, pentru că un LED saturat poate părea alb.
 */
class InfraredDetector(
    private val darkMeanLimit: Int = 60,
    threshold: Int = 200,
    private val violetMargin: Int = 8,
    private val whiteFactor: Float = 0.7f,
) {
    private val blobs = RetroreflectionDetector(threshold = threshold, step = 1, minCells = 4, maxAreaFraction = 0.002f)

    fun detect(luma: LumaFrame, chroma: ChromaPlanes?): InfraredDetection {
        val mean = meanLuma(luma)
        if (mean > darkMeanLimit) return InfraredDetection(OpticDetection(0f, emptyList()), tooBright = true, meanLuma = mean)

        val found = blobs.detect(luma).blobs
        val scored = found.map { blob ->
            val violet = chroma != null && isViolet(blob, chroma)
            blob.copy(score = blob.score * if (violet) 1f else whiteFactor)
        }
        return InfraredDetection(detectionOf(scored), tooBright = false, meanLuma = mean)
    }

    /** Luminanța medie, din fiecare al 4-lea pixel pe fiecare axă. */
    private fun meanLuma(frame: LumaFrame): Int {
        var sum = 0L
        var count = 0
        for (y in 0 until frame.height step 4) for (x in 0 until frame.width step 4) {
            sum += frame.at(x, y)
            count++
        }
        return if (count == 0) 0 else (sum / count).toInt()
    }

    /** Culoarea medie a punctului: mai albastru decât neutru (U peste 128 + margine) și nu verzui (V cel puțin 128). */
    private fun isViolet(blob: Blob, chroma: ChromaPlanes): Boolean {
        val cx = blob.centerX * chroma.width
        val cy = blob.centerY * chroma.height
        val halfW = (blob.width * chroma.width / 2f).coerceAtLeast(1f)
        val halfH = (blob.height * chroma.height / 2f).coerceAtLeast(1f)
        var u = 0
        var v = 0
        var n = 0
        for (dy in -2..2) for (dx in -2..2) {
            val x = (cx + dx * halfW / 2f).toInt()
            val y = (cy + dy * halfH / 2f).toInt()
            u += chroma.uAt(x, y)
            v += chroma.vAt(x, y)
            n++
        }
        return u / n >= 128 + violetMargin && v / n >= 128
    }
}

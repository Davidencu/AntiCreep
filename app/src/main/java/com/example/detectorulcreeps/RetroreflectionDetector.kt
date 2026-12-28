package com.example.detectorulcreeps

import kotlin.math.max
import kotlin.math.min

/** Un cadru de luminanță (planul Y al imaginii), cu valori 0..255. */
class LumaFrame(val width: Int, val height: Int, val rowStride: Int, val data: ByteArray) {
    fun at(x: Int, y: Int): Int = data[y * rowStride + x].toInt() and 0xFF
}

/** Un punct luminos candidat; coordonatele sunt normalizate în [0, 1]. */
data class Blob(
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val score: Float,
)

/** Rotește punctul cu [degrees] (0, 90, 180, 270, în sens orar), ca să fie pe imaginea afișată vertical. */
fun Blob.rotated(degrees: Int): Blob = when (((degrees % 360) + 360) % 360) {
    90 -> copy(centerX = 1f - centerY, centerY = centerX, width = height, height = width)
    180 -> copy(centerX = 1f - centerX, centerY = 1f - centerY)
    270 -> copy(centerX = centerY, centerY = 1f - centerX, width = height, height = width)
    else -> this
}

/** [candidates]: câte puncte erau înainte de unire; penalizarea pentru aglomerație se calculează din el. */
data class OpticDetection(val score: Float, val blobs: List<Blob>, val candidates: Int = blobs.size)

/**
 * Detector clasic de retroreflexie: cu blițul aprins, lentila unei camere reflectă lumina înapoi
 * și apare ca un punct foarte luminos, mic și rotund.
 *
 * Pași: prag pe luminanță, componente conexe, apoi se păstrează doar punctele de mărime potrivită,
 * cu formă aproape pătrată și umplere apropiată de a unui cerc (~0,785, mai mică pe puncte mici, discretizate). Obiectele mari sau alungite
 * (becuri, ferestre, reflexii pe margini) sunt respinse.
 */
class RetroreflectionDetector(
    private val threshold: Int = 240,
    private val step: Int = 2,
    private val minCells: Int = 4,
    private val maxAreaFraction: Float = 0.01f,
    private val maxAspect: Float = 1.7f,
    private val minFill: Float = 0.5f,
) {
    fun detect(frame: LumaFrame): OpticDetection {
        val gw = frame.width / step
        val gh = frame.height / step
        if (gw == 0 || gh == 0) return OpticDetection(0f, emptyList())

        val bright = BooleanArray(gw * gh)
        for (gy in 0 until gh) for (gx in 0 until gw) {
            bright[gy * gw + gx] = frame.at(gx * step, gy * step) >= threshold
        }

        val visited = BooleanArray(gw * gh)
        val stack = IntArray(gw * gh)
        val maxCells = (maxAreaFraction * gw * gh).toInt()
        val blobs = mutableListOf<Blob>()

        for (start in bright.indices) {
            if (!bright[start] || visited[start]) continue
            var sp = 0
            stack[sp++] = start
            visited[start] = true
            var count = 0
            var minX = gw; var maxX = 0; var minY = gh; var maxY = 0
            while (sp > 0) {
                val idx = stack[--sp]
                val x = idx % gw
                val y = idx / gw
                count++
                minX = min(minX, x); maxX = max(maxX, x)
                minY = min(minY, y); maxY = max(maxY, y)
                if (x > 0) sp = push(idx - 1, bright, visited, stack, sp)
                if (x < gw - 1) sp = push(idx + 1, bright, visited, stack, sp)
                if (y > 0) sp = push(idx - gw, bright, visited, stack, sp)
                if (y < gh - 1) sp = push(idx + gw, bright, visited, stack, sp)
            }
            if (count < minCells || count > maxCells) continue
            val bw = maxX - minX + 1
            val bh = maxY - minY + 1
            val aspect = max(bw, bh).toFloat() / min(bw, bh)
            val fill = count.toFloat() / (bw * bh)
            if (aspect > maxAspect || fill < minFill) continue
            val roundness = min(1f, fill / CIRCLE_FILL)
            blobs += Blob(
                centerX = (minX + bw / 2f) / gw,
                centerY = (minY + bh / 2f) / gh,
                width = bw.toFloat() / gw,
                height = bh.toFloat() / gh,
                score = roundness,
            )
        }

        return detectionOf(blobs)
    }

    private fun push(idx: Int, bright: BooleanArray, visited: BooleanArray, stack: IntArray, sp: Int): Int {
        if (!bright[idx] || visited[idx]) return sp
        visited[idx] = true
        stack[sp] = idx
        return sp + 1
    }

    private companion object {
        const val CIRCLE_FILL = 0.65f
    }
}

/** Scorul unei liste de puncte: cel mai rotund punct, penalizat când sunt multe (mai probabil reflexii). */
fun detectionOf(blobs: List<Blob>, display: List<Blob> = blobs): OpticDetection {
    if (blobs.isEmpty()) return OpticDetection(0f, emptyList())
    val best = blobs.maxOf { it.score }
    return OpticDetection(best / (1f + 0.25f * (blobs.size - 1)), display, blobs.size)
}

/**
 * Diferența dintre cadrul cu blițul aprins și cel cu blițul stins: max(0, aprins - stins), pixel cu pixel.
 * Întoarce null dacă cele două cadre nu au aceeași mărime.
 */
fun differenceFrame(off: LumaFrame, on: LumaFrame): LumaFrame? {
    if (off.width != on.width || off.height != on.height) return null
    val out = ByteArray(on.width * on.height)
    for (y in 0 until on.height) {
        val row = y * on.width
        for (x in 0 until on.width) {
            val d = on.at(x, y) - off.at(x, y)
            if (d > 0) out[row + x] = d.toByte()
        }
    }
    return LumaFrame(on.width, on.height, on.width, out)
}

/**
 * Retroreflexie prin diferența dintre cadre (F6): o lentilă apare doar când blițul este aprins,
 * în timp ce becurile, ferestrele și ecranele sunt la fel de luminoase în ambele cadre și dispar din diferență.
 * Pe diferență se aplică același filtru de mărime și formă; se păstrează doar punctele care sunt
 * și foarte luminoase în cadrul cu blițul aprins.
 */
class FrameDifferenceDetector(
    diffThreshold: Int = 80,
    private val minOnBrightness: Int = 200,
    /** Un punct deja mai luminos decât atât în cadrul cu blițul stins este o sursă de lumină (bec, LED), nu o lentilă. */
    private val maxOffBrightness: Int = 150,
    /** Cât trebuie să iasă punctul în evidență față de împrejurimi în cadrul cu blițul aprins. */
    private val minContrast: Int = 80,
    step: Int = 2,
    minCells: Int = 4,
    maxAreaFraction: Float = 0.01f,
    maxAspect: Float = 1.7f,
    minFill: Float = 0.5f,
    /** Dacă > 0, diferența se păstrează doar unde cadrul cu bliț e cel puțin atât de luminos (nucleul saturat). 0 = comportamentul vechi. */
    private val coreBrightness: Int = 0,
) {
    private val detector = RetroreflectionDetector(
        threshold = diffThreshold,
        step = step,
        minCells = minCells,
        maxAreaFraction = maxAreaFraction,
        maxAspect = maxAspect,
        minFill = minFill,
    )

    fun detect(off: LumaFrame, on: LumaFrame): OpticDetection? {
        var diff = differenceFrame(off, on) ?: return null
        // Rama lucioasă luminată de bliț se unește altfel cu lentila într-o regiune prea mare; nucleul saturat le desparte.
        if (coreBrightness > 0) diff = keepSaturatedCore(diff, on, coreBrightness)
        val kept = detector.detect(diff).blobs.filter { blob ->
            val x = (blob.centerX * on.width).toInt().coerceIn(0, on.width - 1)
            val y = (blob.centerY * on.height).toInt().coerceIn(0, on.height - 1)
            on.at(x, y) >= minOnBrightness && isNotLightSource(off, blob, maxOffBrightness) && isIsolated(on, blob, minContrast)
        }
        // Punctele apropiate se unesc într-un singur chenar, dar scorul ține cont de câte erau.
        return detectionOf(kept, display = mergeBlobs(kept))
    }
}

private fun keepSaturatedCore(diff: LumaFrame, on: LumaFrame, core: Int): LumaFrame {
    val out = ByteArray(diff.width * diff.height)
    for (y in 0 until diff.height) for (x in 0 until diff.width) {
        if (on.at(x, y) >= core) out[y * diff.width + x] = diff.at(x, y).toByte()
    }
    return LumaFrame(diff.width, diff.height, diff.width, out)
}

/** Starea modulului optic: scorul curent, netezit, și cel mai mare scor din scanare. */
data class OpticState(
    val score: Float,
    val filteredScore: Float,
    val peakScore: Float,
    val blobCount: Int,
    /** Punctele din cadrul curent, în coordonatele imaginii afișate vertical. */
    val blobs: List<Blob> = emptyList(),
    /** Raportul lățime / înălțime al imaginii afișate. */
    val frameAspect: Float = 0.75f,
    /** Câte cadre (sau perechi de cadre) au fost analizate de la începutul scanării. */
    val frames: Int = 0,
    /** Doar în modul infraroșu: încăperea este prea luminată pentru test. */
    val tooBright: Boolean = false,
)

/** Sub atâtea cadre analizate, scanarea optică este prea scurtă ca să conteze. */
const val MIN_OPTIC_FRAMES = 10

class OpticProcessor(private val alpha: Float = 0.3f) {
    private var filtered = 0f
    private var peak = 0f
    private var frames = 0

    fun reset() {
        filtered = 0f
        peak = 0f
        frames = 0
    }

    fun process(detection: OpticDetection, frameAspect: Float = 0.75f, tooBright: Boolean = false): OpticState {
        filtered += alpha * (detection.score - filtered)
        peak = max(peak, filtered)
        frames++
        return OpticState(detection.score, filtered, peak, detection.blobs.size, detection.blobs, frameAspect, frames, tooBright)
    }
}

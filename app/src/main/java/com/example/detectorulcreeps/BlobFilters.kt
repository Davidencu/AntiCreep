package com.example.detectorulcreeps

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/*
 * Filtre care scad alarmele false ale scanării optice:
 *  - o sursă de lumină (bec, LED, ecran) este deja luminoasă fără bliț: se respinge după cadrul cu blițul stins;
 *  - sticla unei lentile este întunecată în jurul sclipirii, în timp ce pe o suprafață metalică sau albă lucioasă
 *    sclipirea stă pe un fond luminos: se respinge după contrastul local;
 *  - punctele apropiate se unesc într-un singur chenar (o cameră are un corp lucios cu multe sclipiri);
 *  - o lentilă rămâne în același loc de la un cadru la altul, o sclipire întâmplătoare nu: se confirmă doar punctele persistente.
 */

private fun peak(frame: LumaFrame, blob: Blob): Int {
    val cx = (blob.centerX * frame.width).toInt()
    val cy = (blob.centerY * frame.height).toInt()
    var best = 0
    for (dy in -1..1) for (dx in -1..1) {
        best = max(best, frame.at((cx + dx).coerceIn(0, frame.width - 1), (cy + dy).coerceIn(0, frame.height - 1)))
    }
    return best
}

/** Luminanța în centrul punctului (cea mai mare din 3x3, ca un punct foarte mic să nu fie ratat). */
fun brightnessAt(frame: LumaFrame, blob: Blob): Int = peak(frame, blob)

/** Luminanța medie pe două cercuri în jurul punctului (raza de 1,5 și de 2,5 ori dimensiunea lui), câte 16 puncte pe cerc. */
fun ringMean(frame: LumaFrame, blob: Blob): Int {
    val size = max(blob.width * frame.width, blob.height * frame.height).coerceAtLeast(3f)
    val cx = blob.centerX * frame.width
    val cy = blob.centerY * frame.height
    var sum = 0
    var count = 0
    for (radius in floatArrayOf(size * 1.5f, size * 2.5f)) {
        for (i in 0 until 16) {
            val angle = 2.0 * PI * i / 16
            val x = (cx + radius * cos(angle)).toInt()
            val y = (cy + radius * sin(angle)).toInt()
            if (x in 0 until frame.width && y in 0 until frame.height) {
                sum += frame.at(x, y)
                count++
            }
        }
    }
    return if (count == 0) 0 else sum / count
}

/** Punctul iese mult în evidență față de împrejurimi (diferența dintre vârf și media din jur este cel puțin [minContrast]). */
fun isIsolated(frame: LumaFrame, blob: Blob, minContrast: Int = 80): Boolean =
    peak(frame, blob) - ringMean(frame, blob) >= minContrast

/** Punctul nu este o sursă de lumină: în cadrul cu blițul stins nu era deja mai luminos decât [maxOff]. */
fun isNotLightSource(off: LumaFrame, blob: Blob, maxOff: Int = 150): Boolean = brightnessAt(off, blob) <= maxOff

/**
 * Unește punctele apropiate: păstrează cel mai bun punct din fiecare grup, cel mult [maxCount] în total.
 * Două puncte sunt în același grup dacă distanța dintre centre este sub 0,08 din imagine sau sub de două ori dimensiunea lor.
 */
fun mergeBlobs(blobs: List<Blob>, maxCount: Int = 3): List<Blob> {
    val kept = mutableListOf<Blob>()
    for (blob in blobs.sortedByDescending { it.score }) {
        val tooClose = kept.any { k ->
            val limit = max(0.08f, 2f * max(max(blob.width, blob.height), max(k.width, k.height)))
            hypot(blob.centerX - k.centerX, blob.centerY - k.centerY) < limit
        }
        if (!tooClose) kept += blob
        if (kept.size == maxCount) break
    }
    return kept
}

/**
 * Confirmă punctele care apar în același loc în cel puțin [minHits] cadre din ultimele [window] (cel curent inclus).
 * [tolerance] este mișcarea permisă între cadre, în fracțiuni din imagine, ca telefonul să poată fi mișcat încet.
 */
class BlobTracker(
    private val window: Int = 6,
    private val minHits: Int = 3,
    private val tolerance: Float = 0.08f,
) {
    private val history = ArrayDeque<List<Blob>>()

    fun reset() = history.clear()

    fun update(blobs: List<Blob>): List<Blob> {
        val confirmed = blobs.filter { blob ->
            1 + history.count { past -> past.any { hypot(it.centerX - blob.centerX, it.centerY - blob.centerY) <= tolerance } } >= minHits
        }
        history.addLast(blobs)
        while (history.size > window - 1) history.removeFirst()
        return confirmed
    }
}

/**
 * Detecția după confirmare: scorul vine din cel mai bun punct confirmat, cu aceeași penalizare pentru aglomerație
 * ca înainte (multe puncte luminoase într-o scenă sunt mai probabil reflexii decât o lentilă), calculată din numărul
 * de candidați de dinaintea unirii. Fără punct confirmat, scorul este 0.
 */
fun confirmedDetection(raw: OpticDetection, confirmed: List<Blob>): OpticDetection {
    if (confirmed.isEmpty()) return OpticDetection(0f, emptyList(), raw.candidates)
    val best = confirmed.maxOf { it.score }
    val penalty = 1f + 0.25f * (raw.candidates - 1).coerceAtLeast(0)
    return OpticDetection(best / penalty, confirmed, raw.candidates)
}

package com.example.detectorulcreeps

import kotlin.math.max
import kotlin.math.min

/** Latura decupajului dat rețelei neuronale, în pixeli. Scriptul de antrenare folosește aceeași valoare. */
const val PATCH_SIZE = 64

/** Sub această probabilitate de „lentilă”, rețeaua neuronală respinge candidatul. */
const val MIN_LENS_PROBABILITY = 0.15f

/**
 * Decupaj pătrat din jurul punctului, redus la [size] × [size] pixeli, cu valori de luminanță 0..255.
 * Latura decupajului din imagine este de 4 ori dimensiunea punctului (cel puțin 24 de pixeli), ca rețeaua să vadă
 * și împrejurimile: sticla întunecată a unei lentile, corpul camerei sau suprafața lucioasă din jurul unei sclipiri.
 * La marginea imaginii se repetă ultimul pixel.
 */
fun cropPatch(frame: LumaFrame, blob: Blob, size: Int = PATCH_SIZE): IntArray {
    val blobSize = max(blob.width * frame.width, blob.height * frame.height)
    val side = (blobSize * 4f).coerceIn(24f, min(frame.width, frame.height).toFloat())
    val left = blob.centerX * frame.width - side / 2f
    val top = blob.centerY * frame.height - side / 2f
    val out = IntArray(size * size)
    for (y in 0 until size) {
        val sy = (top + (y + 0.5f) * side / size).toInt().coerceIn(0, frame.height - 1)
        for (x in 0 until size) {
            val sx = (left + (x + 0.5f) * side / size).toInt().coerceIn(0, frame.width - 1)
            out[y * size + x] = frame.at(sx, sy)
        }
    }
    return out
}

/**
 * Combină scorul clasic al fiecărui punct cu probabilitatea dată de rețeaua neuronală: un punct pe care rețeaua îl crede
 * aproape sigur „altceva” (sub [MIN_LENS_PROBABILITY]) se respinge, iar la celelalte scorul devine media dintre cele două.
 * Fără rețea (lista de probabilități goală) punctele rămân neschimbate.
 */
fun combineWithModel(blobs: List<Blob>, probabilities: List<Float>): List<Blob> {
    if (probabilities.isEmpty()) return blobs
    require(probabilities.size == blobs.size) { "câte o probabilitate pentru fiecare punct" }
    return blobs.zip(probabilities)
        .filter { (_, p) -> p >= MIN_LENS_PROBABILITY }
        .map { (blob, p) -> blob.copy(score = (blob.score + p.coerceIn(0f, 1f)) / 2f) }
}

/** Numele fișierului unui decupaj salvat: sesiunea vine prima, ca scriptul de antrenare să împartă datele pe sesiuni. */
fun datasetFileName(session: String, millis: Long, index: Int): String = "${session}_${millis}_$index.png"

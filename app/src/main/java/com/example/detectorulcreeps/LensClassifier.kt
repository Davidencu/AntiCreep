package com.example.detectorulcreeps

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * Rețeaua neuronală pentru lentile (F15): un MobileNetV3-small adaptat prin transfer learning, exportat în TensorFlow Lite
 * (vezi `ml/train_lens_classifier.py`). Primește un decupaj de [PATCH_SIZE] × [PATCH_SIZE] din jurul unui punct și întoarce
 * probabilitatea ca punctul să fie o lentilă. Modelul stă în `assets/lens_classifier.tflite`; dacă lipsește,
 * [load] întoarce null, iar aplicația folosește doar detectorul clasic.
 */
class LensClassifier private constructor(private val interpreter: Interpreter) : AutoCloseable {
    private val input = ByteBuffer.allocateDirect(4 * PATCH_SIZE * PATCH_SIZE).order(ByteOrder.nativeOrder())
    private val output = Array(1) { FloatArray(1) }

    /** Probabilitatea „lentilă”, în [0, 1]. Decupajul are valori de luminanță 0..255, ca la antrenare. */
    @Synchronized
    fun probability(patch: IntArray): Float {
        input.rewind()
        for (v in patch) input.putFloat(v.toFloat())
        input.rewind()
        interpreter.run(input, output)
        return output[0][0].coerceIn(0f, 1f)
    }

    override fun close() = interpreter.close()

    companion object {
        const val ASSET = "lens_classifier.tflite"
        private const val TAG = "LensClassifier"

        /** Încarcă modelul din assets; null dacă nu există sau nu are forma așteptată (intrare 1×64×64×1, ieșire 1×1). */
        fun load(context: Context): LensClassifier? = try {
            val model = context.assets.openFd(ASSET).use { fd ->
                FileInputStream(fd.fileDescriptor).channel.use { channel ->
                    channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
                }
            }
            val interpreter = Interpreter(model, Interpreter.Options().setNumThreads(2))
            val inShape = interpreter.getInputTensor(0).shape()
            val outShape = interpreter.getOutputTensor(0).shape()
            if (inShape.contentEquals(intArrayOf(1, PATCH_SIZE, PATCH_SIZE, 1)) && outShape.contentEquals(intArrayOf(1, 1))) {
                LensClassifier(interpreter)
            } else {
                Log.w(TAG, "Model cu formă neașteptată: intrare ${inShape.contentToString()}, ieșire ${outShape.contentToString()}")
                interpreter.close()
                null
            }
        } catch (e: java.io.FileNotFoundException) {
            null // încă nu există un model antrenat
        } catch (e: Exception) {
            Log.w(TAG, "Modelul nu a putut fi încărcat", e)
            null
        }

        /** Spune doar dacă modelul există, fără să-l încarce (pentru ecranul Setări). */
        fun isAvailable(context: Context): Boolean = runCatching { context.assets.open(ASSET).close() }.isSuccess
    }
}

/**
 * Salvează decupajele candidaților pentru antrenarea rețelei: `files/dataset/lens/` și `files/dataset/other/`
 * din folderul aplicației de pe telefon (Android/data/com.example.detectorulcreeps/files/dataset).
 */
class DatasetCollector(context: Context) {
    val root: File = File(context.getExternalFilesDir(null) ?: context.filesDir, "dataset")

    /** O sesiune pe deschiderea ecranului optic: scriptul de antrenare ține fiecare sesiune într-un singur set. */
    val session: String = java.lang.Long.toString(System.currentTimeMillis(), 36)

    fun count(label: String): Int = File(root, label).listFiles { f -> f.extension == "png" }?.size ?: 0

    /** Scrie decupajele ca PNG în tonuri de gri și întoarce câte s-au salvat. */
    fun save(label: String, patches: List<IntArray>): Int {
        val dir = File(root, label).apply { mkdirs() }
        val millis = System.currentTimeMillis()
        var saved = 0
        patches.forEachIndexed { i, patch ->
            val bitmap = Bitmap.createBitmap(PATCH_SIZE, PATCH_SIZE, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(IntArray(patch.size) { 0xFF shl 24 or (patch[it] shl 16) or (patch[it] shl 8) or patch[it] }, 0, PATCH_SIZE, 0, 0, PATCH_SIZE, PATCH_SIZE)
            File(dir, datasetFileName(session, millis, i)).outputStream().use { out ->
                if (bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) saved++
            }
            bitmap.recycle()
        }
        return saved
    }

    companion object {
        const val LENS = "lens"
        const val OTHER = "other"
    }
}

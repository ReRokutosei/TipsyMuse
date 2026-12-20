package com.frameshift.wallpaper.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Lightweight on-device salient object detector backed by U2Netp (4.4 MB ONNX).
 * Returns a normalized [0f..1f] mask resized to the requested thumbnail dimensions.
 */
object OnnxSubjectDetector {
    private const val TAG = "OnnxSubjectDetector"
    private const val MODEL_ASSET_PATH = "models/u2netp.onnx"
    private const val INPUT_SIZE = 320

    private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    private val lock = Any()
    @Volatile private var env: OrtEnvironment? = null
    @Volatile private var session: OrtSession? = null
    @Volatile private var loadFailed = false

    private fun ensureSession(context: Context): Pair<OrtEnvironment, OrtSession>? {
        if (loadFailed) return null
        session?.let { s -> env?.let { e -> return e to s } }
        return synchronized(lock) {
            if (loadFailed) return@synchronized null
            session?.let { s -> env?.let { e -> return@synchronized e to s } }
            runCatching {
                val modelBytes = context.assets.open(MODEL_ASSET_PATH).use { it.readBytes() }
                val e = OrtEnvironment.getEnvironment()
                val opts = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(2)
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
                }
                val s = e.createSession(modelBytes, opts)
                env = e
                session = s
                e to s
            }.onFailure { t ->
                loadFailed = true
                Log.w(TAG, "Failed to initialize U2Netp ONNX session", t)
            }.getOrNull()
        }
    }

    /**
     * Predicts foreground saliency map for [source], resampled to [outW] x [outH] in [0f..1f].
     * Returns null if disabled, unavailable, or inference fails.
     */
    fun detectMask(
        context: Context,
        source: Bitmap,
        outW: Int,
        outH: Int,
    ): FloatArray? {
        val (ortEnv, ortSession) = ensureSession(context.applicationContext) ?: return null
        return runCatching {
            val scaled = Bitmap.createScaledBitmap(source, INPUT_SIZE, INPUT_SIZE, true)
            val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
            try {
                scaled.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
            } finally {
                if (scaled !== source) scaled.recycle()
            }

            // Find max channel value just like rembg preprocess (divides by max if > 0)
            var maxVal = 1f
            for (c in pixels) {
                val m = max(Color.red(c), max(Color.green(c), Color.blue(c))).toFloat()
                if (m > maxVal) maxVal = m
            }

            val planeSize = INPUT_SIZE * INPUT_SIZE
            val inputData = FloatArray(3 * planeSize)
            for (i in 0 until planeSize) {
                val c = pixels[i]
                val r = Color.red(c) / maxVal
                val g = Color.green(c) / maxVal
                val b = Color.blue(c) / maxVal
                inputData[i] = (r - MEAN[0]) / STD[0]
                inputData[planeSize + i] = (g - MEAN[1]) / STD[1]
                inputData[planeSize * 2 + i] = (b - MEAN[2]) / STD[2]
            }

            val inputName = ortSession.inputNames.first()
            val outputName = ortSession.outputNames.first()
            val tensorShape = longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong())

            val rawMask = OnnxTensor.createTensor(ortEnv, FloatBuffer.wrap(inputData), tensorShape).use { tensor ->
                ortSession.run(mapOf(inputName to tensor)).use { results ->
                    val outTensor = results.get(outputName).get() as OnnxTensor
                    val buf = outTensor.floatBuffer
                    val arr = FloatArray(buf.remaining())
                    buf.get(arr)
                    arr
                }
            }

            if (rawMask.size < planeSize) return@runCatching null

            var minV = Float.POSITIVE_INFINITY
            var maxV = Float.NEGATIVE_INFINITY
            for (i in 0 until planeSize) {
                val v = rawMask[i]
                if (v < minV) minV = v
                if (v > maxV) maxV = v
            }
            val span = (maxV - minV).coerceAtLeast(1e-5f)

            val resized = FloatArray(outW * outH)
            for (y in 0 until outH) {
                val sy = min(INPUT_SIZE - 1, ((y + 0.5f) * INPUT_SIZE / outH).roundToInt().coerceAtLeast(0))
                val rowOff = sy * INPUT_SIZE
                val dstOff = y * outW
                for (x in 0 until outW) {
                    val sx = min(INPUT_SIZE - 1, ((x + 0.5f) * INPUT_SIZE / outW).roundToInt().coerceAtLeast(0))
                    resized[dstOff + x] = ((rawMask[rowOff + sx] - minV) / span).coerceIn(0f, 1f)
                }
            }
            resized
        }.onFailure { t ->
            Log.w(TAG, "U2Netp inference failed, falling back to heuristic", t)
        }.getOrNull()
    }
}

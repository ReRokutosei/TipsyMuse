package com.frameshift.wallpaper.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.frameshift.wallpaper.model.FitMode
import com.frameshift.wallpaper.model.ImportFitPolicy
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class FramingAnalysis(
    val recommendedMode: FitMode,
    val cropOffsetX: Float,
    val cropOffsetY: Float,
    val keptAreaRatio: Float,
    val keptEnergyRatio: Float,
    val reason: String,
)

/**
 * Seam for future local ONNX saliency/anime-face detectors (e.g., U2Netp / YOLO-anime-face).
 * Returning a normalized [w * h] float importance map replaces the default gradient/saturation map.
 */
fun interface SubjectImportanceProvider {
    fun importanceMap(thumb: Bitmap): FloatArray?
}

object SmartFramingEngine {
    private val defaultProvider = SubjectImportanceProvider { thumb ->
        computeHeuristicSaliency(thumb)
    }

    fun analyze(
        thumb: Bitmap,
        targetRatio: Float,
        policy: ImportFitPolicy,
        provider: SubjectImportanceProvider = defaultProvider,
    ): FramingAnalysis {
        val w = thumb.width
        val h = thumb.height
        val srcRatio = w.toFloat() / h.toFloat()
        val map = provider.importanceMap(thumb) ?: computeHeuristicSaliency(thumb)

        val totalEnergy = map.sum().coerceAtLeast(1e-5f)

        var bestOffsetX = 0f
        var bestOffsetY = 0f
        val keptAreaRatio: Float
        val keptEnergyRatio: Float

        if (srcRatio > targetRatio) {
            // Source is wider than phone screen: slide horizontal crop window
            val cropW = (h * targetRatio).roundToInt().coerceIn(1, w)
            keptAreaRatio = cropW.toFloat() / w.toFloat()
            val colEnergy = FloatArray(w)
            for (x in 0 until w) {
                var sum = 0f
                for (y in 0 until h) sum += map[y * w + x]
                colEnergy[x] = sum
            }
            var windowSum = 0f
            for (x in 0 until cropW) windowSum += colEnergy[x]
            var bestSum = windowSum
            var bestLeft = 0
            val maxLeft = w - cropW
            for (left in 1..maxLeft) {
                windowSum += colEnergy[left + cropW - 1] - colEnergy[left - 1]
                // Slight tie-breaker favoring center framing
                val centerBias = 1f - 0.06f * abs((left.toFloat() / max(1, maxLeft)) - 0.5f) * 2f
                val scored = windowSum * centerBias
                if (scored > bestSum) {
                    bestSum = scored
                    bestLeft = left
                }
            }
            var rawBest = 0f
            for (x in bestLeft until bestLeft + cropW) rawBest += colEnergy[x]
            keptEnergyRatio = (rawBest / totalEnergy).coerceIn(0f, 1f)
            bestOffsetX = if (maxLeft > 0) {
                ((bestLeft.toFloat() / maxLeft) * 2f - 1f).coerceIn(-1f, 1f)
            } else 0f
        } else {
            // Source is taller than phone screen: slide vertical crop window
            val cropH = (w / targetRatio).roundToInt().coerceIn(1, h)
            keptAreaRatio = cropH.toFloat() / h.toFloat()
            val rowEnergy = FloatArray(h)
            for (y in 0 until h) {
                var sum = 0f
                val offset = y * w
                for (x in 0 until w) sum += map[offset + x]
                rowEnergy[y] = sum
            }
            var windowSum = 0f
            for (y in 0 until cropH) windowSum += rowEnergy[y]
            var bestSum = windowSum
            var bestTop = 0
            val maxTop = h - cropH
            for (top in 1..maxTop) {
                windowSum += rowEnergy[top + cropH - 1] - rowEnergy[top - 1]
                // Slight preference for upper-middle framing (keeps heads/faces out of bottom dock)
                val normTop = top.toFloat() / max(1, maxTop)
                val upperBias = 1f - 0.08f * abs(normTop - 0.35f)
                val scored = windowSum * upperBias
                if (scored > bestSum) {
                    bestSum = scored
                    bestTop = top
                }
            }
            var rawBest = 0f
            for (y in bestTop until bestTop + cropH) rawBest += rowEnergy[y]
            keptEnergyRatio = (rawBest / totalEnergy).coerceIn(0f, 1f)
            bestOffsetY = if (maxTop > 0) {
                ((bestTop.toFloat() / maxTop) * 2f - 1f).coerceIn(-1f, 1f)
            } else 0f
        }

        val areaPct = (keptAreaRatio * 100f).roundToInt()
        val energyPct = (keptEnergyRatio * 100f).roundToInt()

        val (mode, reason) = when (policy) {
            ImportFitPolicy.FORCE_PAD -> FitMode.PAD to "已按默认策略留边（裁切保留面积 ${areaPct}%）"
            ImportFitPolicy.FORCE_CROP -> FitMode.SMART_CROP to "已按默认策略智能裁切（主体保留 ${energyPct}%）"
            ImportFitPolicy.AUTO -> when {
                srcRatio >= 0.92f -> FitMode.PAD to "偏宽/方图（裁切仅剩 ${areaPct}%），建议缩放留边"
                keptAreaRatio < 0.63f -> FitMode.PAD to "比例差距较大（裁切保留面积 ${areaPct}%），建议留边"
                keptEnergyRatio < 0.72f -> FitMode.PAD to "边缘细节较多（裁切主体保留 ${energyPct}%），建议留边"
                else -> FitMode.SMART_CROP to "适合直接裁切（面积 ${areaPct}% / 主体 ${energyPct}%）"
            }
        }

        return FramingAnalysis(
            recommendedMode = mode,
            cropOffsetX = bestOffsetX,
            cropOffsetY = bestOffsetY,
            keptAreaRatio = keptAreaRatio,
            keptEnergyRatio = keptEnergyRatio,
            reason = reason,
        )
    }

    private fun computeHeuristicSaliency(thumb: Bitmap): FloatArray {
        val w = thumb.width
        val h = thumb.height
        val pixels = IntArray(w * h)
        thumb.getPixels(pixels, 0, w, 0, 0, w, h)

        val luma = FloatArray(w * h)
        val sat = FloatArray(w * h)
        val hsv = FloatArray(3)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = Color.red(c) / 255f
            val g = Color.green(c) / 255f
            val b = Color.blue(c) / 255f
            luma[i] = 0.299f * r + 0.587f * g + 0.114f * b
            Color.colorToHSV(c, hsv)
            sat[i] = hsv[1]
        }

        val out = FloatArray(w * h)
        for (y in 1 until h - 1) {
            val ny = (y.toFloat() / h) - 0.42f // upper-middle portrait prior
            for (x in 1 until w - 1) {
                val nx = (x.toFloat() / w) - 0.5f
                val idx = y * w + x
                val gx = -luma[(y - 1) * w + (x - 1)] + luma[(y - 1) * w + (x + 1)] -
                    2f * luma[y * w + (x - 1)] + 2f * luma[y * w + (x + 1)] -
                    luma[(y + 1) * w + (x - 1)] + luma[(y + 1) * w + (x + 1)]
                val gy = -luma[(y - 1) * w + (x - 1)] - 2f * luma[(y - 1) * w + x] -
                    luma[(y - 1) * w + (x + 1)] + luma[(y + 1) * w + (x - 1)] +
                    2f * luma[(y + 1) * w + x] + luma[(y + 1) * w + (x + 1)]
                val edge = sqrt(gx * gx + gy * gy)
                val centerPrior = (1f - min(1f, sqrt(nx * nx * 2.2f + ny * ny * 1.8f))) * 0.45f + 0.55f
                out[idx] = (edge * 0.72f + sat[idx] * 0.28f) * centerPrior
            }
        }
        return out
    }
}

package com.frameshift.wallpaper.engine

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ExtractedColors(
    val rawTop: Int,
    val rawBottom: Int,
    val rawSolid: Int,
)

object ColorExtractor {
    fun extract(thumb: Bitmap): ExtractedColors {
        val w = thumb.width
        val h = thumb.height
        val pixels = IntArray(w * h)
        thumb.getPixels(pixels, 0, w, 0, 0, w, h)

        val bandH = max(2, (h * 0.12f).roundToInt())
        val sideW = max(2, (w * 0.08f).roundToInt())

        val topSamples = ArrayList<Int>(w * bandH)
        val bottomSamples = ArrayList<Int>(w * bandH)
        val borderSamples = ArrayList<Int>((w * bandH * 2) + (h * sideW * 2))

        for (y in 0 until h) {
            val isTop = y < bandH
            val isBottom = y >= h - bandH
            val rowOffset = y * w
            for (x in 0 until w) {
                val c = pixels[rowOffset + x]
                if (Color.alpha(c) < 200) continue
                val isSide = x < sideW || x >= w - sideW
                if (isTop) {
                    topSamples.add(c)
                    borderSamples.add(c)
                } else if (isBottom) {
                    bottomSamples.add(c)
                    borderSamples.add(c)
                } else if (isSide) {
                    borderSamples.add(c)
                }
            }
        }

        val rawTop = dominantColor(topSamples, fallback = Color.rgb(48, 56, 68))
        val rawBottom = dominantColor(bottomSamples, fallback = rawTop)
        val rawSolid = dominantColor(borderSamples, fallback = blendRgb(rawTop, rawBottom, 0.5f))

        return ExtractedColors(rawTop = rawTop, rawBottom = rawBottom, rawSolid = rawSolid)
    }

    /**
     * Softly mutes a raw sampled color so the backdrop supports rather than competes with the art.
     */
    fun mute(argb: Int, desaturateAmount: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(argb, hsv)
        val t = desaturateAmount.coerceIn(0f, 0.85f)
        // Scale saturation down and cap extreme neon tones softly
        val cappedSat = min(hsv[1] * (1f - t * 0.85f), 0.42f - t * 0.20f).coerceIn(0f, 1f)
        // Gently pull pure blinding white or pitch black slightly inward for calmer wallpaper tone
        val valAdjusted = when {
            hsv[2] > 0.94f -> 0.90f - (0.04f * t)
            hsv[2] < 0.08f -> 0.08f + (0.04f * t)
            else -> hsv[2]
        }
        return Color.HSVToColor(255, floatArrayOf(hsv[0], cappedSat, valAdjusted))
    }

    fun resolveGradientPair(rawTop: Int, rawBottom: Int, desaturateAmount: Float): Pair<Int, Int> {
        val top = mute(rawTop, desaturateAmount)
        val bottom = mute(rawBottom, desaturateAmount)
        // If top & bottom are almost identical, add a whisper of luminance separation so it breathes
        if (colorDistance(top, bottom) < 12f) {
            val hsv = FloatArray(3)
            Color.colorToHSV(top, hsv)
            val topHsv = hsv.copyOf().also { it[2] = (it[2] * 0.94f).coerceIn(0.06f, 0.92f) }
            val botHsv = hsv.copyOf().also { it[2] = (it[2] * 1.06f).coerceIn(0.08f, 0.94f) }
            return Color.HSVToColor(topHsv) to Color.HSVToColor(botHsv)
        }
        return top to bottom
    }

    private fun dominantColor(samples: List<Int>, fallback: Int): Int {
        if (samples.isEmpty()) return fallback
        // Coarse 4-bit-per-channel RGB buckets (fast, robust to small high-contrast accessories)
        val counts = HashMap<Int, Int>()
        val sumR = HashMap<Int, Long>()
        val sumG = HashMap<Int, Long>()
        val sumB = HashMap<Int, Long>()

        for (c in samples) {
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            counts[key] = (counts[key] ?: 0) + 1
            sumR[key] = (sumR[key] ?: 0L) + r
            sumG[key] = (sumG[key] ?: 0L) + g
            sumB[key] = (sumB[key] ?: 0L) + b
        }

        val bestKey = counts.maxByOrNull { it.value }?.key ?: return fallback
        val count = counts[bestKey]!!.toFloat()
        val avgR = (sumR[bestKey]!! / count).roundToInt().coerceIn(0, 255)
        val avgG = (sumG[bestKey]!! / count).roundToInt().coerceIn(0, 255)
        val avgB = (sumB[bestKey]!! / count).roundToInt().coerceIn(0, 255)
        return Color.rgb(avgR, avgG, avgB)
    }

    private fun colorDistance(a: Int, b: Int): Float {
        val dr = (Color.red(a) - Color.red(b)).toFloat()
        val dg = (Color.green(a) - Color.green(b)).toFloat()
        val db = (Color.blue(a) - Color.blue(b)).toFloat()
        return sqrt(dr * dr + dg * dg + db * db)
    }

    private fun blendRgb(a: Int, b: Int, ratio: Float): Int {
        val r = (Color.red(a) * (1f - ratio) + Color.red(b) * ratio).roundToInt()
        val g = (Color.green(a) * (1f - ratio) + Color.green(b) * ratio).roundToInt()
        val bl = (Color.blue(a) * (1f - ratio) + Color.blue(b) * ratio).roundToInt()
        return Color.rgb(r, g, bl)
    }
}

package com.frameshift.wallpaper.engine

import android.graphics.Bitmap
import android.graphics.Color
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
    /**
     * Extracts dominant top, bottom, and full-border colors.
     * When [subjectMask] (same width*height as [thumb], 0..1 foreground confidence) is provided,
     * foreground pixels are down-weighted/excluded so character hair or clothes don't tint the backdrop.
     */
    fun extract(thumb: Bitmap, subjectMask: FloatArray? = null): ExtractedColors {
        val w = thumb.width
        val h = thumb.height
        val pixels = IntArray(w * h)
        thumb.getPixels(pixels, 0, w, 0, 0, w, h)
        val hasMask = subjectMask != null && subjectMask.size == pixels.size

        val bandH = max(2, (h * 0.14f).roundToInt())
        val sideW = max(2, (w * 0.10f).roundToInt())

        val topBg = ArrayList<Int>()
        val topAll = ArrayList<Int>()
        val bottomBg = ArrayList<Int>()
        val bottomAll = ArrayList<Int>()
        val borderBg = ArrayList<Int>()
        val borderAll = ArrayList<Int>()

        for (y in 0 until h) {
            val isTop = y < bandH
            val isBottom = y >= h - bandH
            val rowOffset = y * w
            for (x in 0 until w) {
                val idx = rowOffset + x
                val c = pixels[idx]
                if (Color.alpha(c) < 200) continue
                val isSide = x < sideW || x >= w - sideW
                val isBg = !hasMask || subjectMask[idx] < 0.35f

                if (isTop) {
                    topAll.add(c)
                    borderAll.add(c)
                    if (isBg) {
                        topBg.add(c)
                        borderBg.add(c)
                    }
                } else if (isBottom) {
                    bottomAll.add(c)
                    borderAll.add(c)
                    if (isBg) {
                        bottomBg.add(c)
                        borderBg.add(c)
                    }
                } else if (isSide) {
                    borderAll.add(c)
                    if (isBg) borderBg.add(c)
                }
            }
        }

        val topSource = if (topBg.size >= topAll.size / 6 && topBg.size >= 24) topBg else topAll
        val bottomSource = if (bottomBg.size >= bottomAll.size / 6 && bottomBg.size >= 24) bottomBg else bottomAll
        val borderSource = if (borderBg.size >= borderAll.size / 6 && borderBg.size >= 40) borderBg else borderAll

        val rawTop = dominantColor(topSource, fallback = Color.rgb(48, 56, 68))
        val rawBottom = dominantColor(bottomSource, fallback = rawTop)
        val rawSolid = dominantColor(borderSource, fallback = blendRgb(rawTop, rawBottom, 0.5f))

        return ExtractedColors(rawTop = rawTop, rawBottom = rawBottom, rawSolid = rawSolid)
    }

    fun mute(argb: Int, desaturateAmount: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(argb, hsv)
        val t = desaturateAmount.coerceIn(0f, 0.85f)
        val cappedSat = min(hsv[1] * (1f - t * 0.85f), 0.42f - t * 0.20f).coerceIn(0f, 1f)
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

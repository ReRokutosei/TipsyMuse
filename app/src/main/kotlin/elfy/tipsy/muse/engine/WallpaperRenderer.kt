package elfy.tipsy.muse.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.view.WindowManager
import androidx.exifinterface.media.ExifInterface
import elfy.tipsy.muse.model.BackdropStyle
import elfy.tipsy.muse.model.FitMode
import elfy.tipsy.muse.model.WallRecipe
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object WallpaperRenderer {
    fun targetScreenSize(context: Context): Point {
        val wm = context.getSystemService(WindowManager::class.java)
        val bounds = wm.maximumWindowMetrics.bounds
        return Point(
            min(bounds.width(), bounds.height()),
            max(bounds.width(), bounds.height()),
        )
    }

    fun decodeThumbnail(path: String, maxEdge: Int = 200): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val origMax = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (origMax / sample > maxEdge * 2) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(path, opts)
            ?: error("Decode failed: ${File(path).name}")
        val rotated = applyExifRotation(path, decoded)
        if (rotated !== decoded) decoded.recycle()
        val scale = maxEdge.toFloat() / max(rotated.width, rotated.height).coerceAtLeast(1)
        if (scale >= 1f) return rotated
        val scaled = Bitmap.createScaledBitmap(
            rotated,
            max(1, (rotated.width * scale).roundToInt()),
            max(1, (rotated.height * scale).roundToInt()),
            true,
        )
        if (scaled !== rotated) rotated.recycle()
        return scaled
    }

    fun decodeForCanvas(path: String, outW: Int, outH: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val origW = bounds.outWidth.coerceAtLeast(1)
        val origH = bounds.outHeight.coerceAtLeast(1)
        val maxTarget = max(outW, outH).coerceAtLeast(1)
        val origMin = min(origW, origH)
        val maxPixels = max(16_000_000L, maxTarget.toLong() * maxTarget.toLong() * 2L)
        var sample = 1
        while (origMin / (sample * 2) >= maxTarget) sample *= 2
        while ((origW / sample).toLong() * (origH / sample).toLong() > maxPixels && sample < 1024) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(path, opts)
            ?: error("Decode failed: ${File(path).name}")
        val rotated = applyExifRotation(path, decoded)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    fun rotateClockwise(bitmap: Bitmap, degrees: Int): Bitmap {
        val normalized = ((degrees % 360) + 360) % 360
        if (normalized == 0) return bitmap
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun render(
        source: Bitmap,
        recipe: WallRecipe,
        outW: Int,
        outH: Int,
    ): Bitmap {
        val working = rotateClockwise(source, recipe.rotationDegrees)
        try {
            return renderOriented(working, recipe, outW, outH)
        } finally {
            if (working !== source) working.recycle()
        }
    }

    private fun renderOriented(
        source: Bitmap,
        recipe: WallRecipe,
        outW: Int,
        outH: Int,
    ): Bitmap {
        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)

        when (recipe.backdropStyle) {
            BackdropStyle.VERTICAL_GRADIENT -> drawVerticalGradient(canvas, recipe, outW, outH)
            BackdropStyle.SOLID -> drawSolid(canvas, recipe, outW, outH)
            BackdropStyle.BLUR_SCRIM -> drawBlurredBackdrop(canvas, source, recipe, outW, outH)
        }

        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (recipe.fitMode == FitMode.SMART_CROP) {
            val scale = max(outW / srcW, outH / srcH)
            val drawnW = srcW * scale
            val drawnH = srcH * scale
            val maxShiftX = max(0f, drawnW - outW)
            val maxShiftY = max(0f, drawnH - outH)
            val left = -maxShiftX * ((recipe.cropOffsetX.coerceIn(-1f, 1f) + 1f) * 0.5f)
            val top = -maxShiftY * ((recipe.cropOffsetY.coerceIn(-1f, 1f) + 1f) * 0.5f)
            val dst = RectF(left, top, left + drawnW, top + drawnH)
            canvas.drawBitmap(source, null, dst, paint)
        } else {
            val scaleFactor = recipe.contentScale.coerceIn(0.55f, 1f)
            val maxBoxW = outW * scaleFactor
            val maxBoxH = outH * scaleFactor
            val fitScale = min(maxBoxW / srcW, maxBoxH / srcH)
            val drawW = srcW * fitScale
            val drawH = srcH * fitScale
            val left = (outW - drawW) * 0.5f
            val freeY = max(0f, outH - drawH)
            val top = freeY * ((recipe.padOffsetY.coerceIn(-1f, 1f) + 1f) * 0.5f)
            val dst = RectF(left, top, left + drawW, top + drawH)
            val cornerPx = if (recipe.roundedCorners) {
                min(drawW, drawH) * recipe.cornerRadius.coerceIn(0f, 0.25f)
            } else {
                0f
            }

            if (recipe.seamSoften) {
                val shadowRadius = max(4f, outW * 0.022f)
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(68, 0, 0, 0)
                    setShadowLayer(shadowRadius, 0f, shadowRadius * 0.25f, Color.argb(85, 0, 0, 0))
                }
                if (cornerPx > 0.5f) {
                    canvas.drawRoundRect(dst, cornerPx, cornerPx, shadowPaint)
                } else {
                    canvas.drawRect(dst, shadowPaint)
                }
            }

            if (cornerPx > 0.5f) {
                val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                val matrix = Matrix()
                matrix.setRectToRect(RectF(0f, 0f, srcW, srcH), dst, Matrix.ScaleToFit.FILL)
                shader.setLocalMatrix(matrix)
                val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    this.shader = shader
                }
                canvas.drawRoundRect(dst, cornerPx, cornerPx, imgPaint)
            } else {
                canvas.drawBitmap(source, null, dst, paint)
            }

            if (recipe.seamSoften) {
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(1f, outW / 900f)
                    color = Color.argb(38, 255, 255, 255)
                }
                if (cornerPx > 0.5f) {
                    canvas.drawRoundRect(dst, cornerPx, cornerPx, borderPaint)
                } else {
                    canvas.drawRect(dst, borderPaint)
                }
            }
        }

        return result
    }

    fun renderAndSaveFull(
        context: Context,
        recipe: WallRecipe,
        outFile: File,
    ): File {
        val screen = targetScreenSize(context)
        val source = decodeForCanvas(recipe.originalPath, screen.x, screen.y)
        val rendered = try {
            render(source, recipe, screen.x, screen.y)
        } finally {
            source.recycle()
        }
        outFile.parentFile?.mkdirs()
        val tmp = File(outFile.parentFile, "${outFile.name}.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                if (!rendered.compress(Bitmap.CompressFormat.JPEG, 96, out)) {
                    throw IOException("Failed to compress bitmap to ${tmp.name}")
                }
                out.flush()
                out.fd.sync()
            }
            if (!tmp.renameTo(outFile)) {
                throw IOException("Failed to rename ${tmp.name} to ${outFile.name}")
            }
        } finally {
            rendered.recycle()
            if (tmp.exists()) tmp.delete()
        }
        return outFile
    }

    private fun drawVerticalGradient(canvas: Canvas, recipe: WallRecipe, outW: Int, outH: Int) {
        val (top, bottom) = ColorExtractor.resolveGradientPair(
            recipe.topColorArgb,
            recipe.bottomColorArgb,
            recipe.desaturateAmount,
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, outH.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), paint)
        addSubtleVignette(canvas, outW, outH, alpha = 28)
    }

    private fun drawSolid(canvas: Canvas, recipe: WallRecipe, outW: Int, outH: Int) {
        val color = ColorExtractor.mute(recipe.solidColorArgb, recipe.desaturateAmount)
        canvas.drawColor(color)
        addSubtleVignette(canvas, outW, outH, alpha = 18)
    }

    private fun drawBlurredBackdrop(
        canvas: Canvas,
        source: Bitmap,
        recipe: WallRecipe,
        outW: Int,
        outH: Int,
    ) {
        // Work on a tiny proxy bitmap for instant & ultra-smooth bokeh blur
        val proxyH = 192
        val proxyW = max(96, (proxyH * (outW.toFloat() / outH)).roundToInt())
        val proxy = Bitmap.createBitmap(proxyW, proxyH, Bitmap.Config.ARGB_8888)
        val pCanvas = Canvas(proxy)
        val scale = max(proxyW.toFloat() / source.width, proxyH.toFloat() / source.height)
        val dw = source.width * scale
        val dh = source.height * scale
        val dx = (proxyW - dw) * 0.5f
        val dy = (proxyH - dh) * 0.5f
        pCanvas.drawBitmap(source, null, RectF(dx, dy, dx + dw, dy + dh), Paint(Paint.FILTER_BITMAP_FLAG))

        val radius = (6 + recipe.blurRadius.coerceIn(0f, 1f) * 20).roundToInt()
        val blurred = fastStackBlur(proxy, radius)
        proxy.recycle()

        canvas.drawBitmap(
            blurred,
            Rect(0, 0, blurred.width, blurred.height),
            RectF(0f, 0f, outW.toFloat(), outH.toFloat()),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG),
        )
        blurred.recycle()

        val scrimColor = ColorExtractor.mute(recipe.solidColorArgb, (recipe.desaturateAmount + 0.15f).coerceAtMost(0.8f))
        val scrimAlpha = (recipe.scrimAlpha.coerceIn(0.08f, 0.72f) * 255).roundToInt()
        canvas.drawColor(Color.argb(scrimAlpha, Color.red(scrimColor), Color.green(scrimColor), Color.blue(scrimColor)))
        addSubtleVignette(canvas, outW, outH, alpha = 42)
    }

    private fun addSubtleVignette(canvas: Canvas, outW: Int, outH: Int, alpha: Int) {
        val cx = outW * 0.5f
        val cy = outH * 0.5f
        val r = max(outW, outH) * 0.72f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r,
                intArrayOf(Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0)),
                floatArrayOf(0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), paint)
    }

    private fun applyExifRotation(path: String, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun fastStackBlur(sentBitmap: Bitmap, radius: Int): Bitmap {
        val bitmap = sentBitmap.copy(Bitmap.Config.ARGB_8888, true)
        if (radius < 1) return bitmap

        val w = bitmap.width
        val h = bitmap.height
        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = radius + radius + 1
        val r = IntArray(wh)
        val g = IntArray(wh)
        val b = IntArray(wh)
        val vmin = IntArray(max(w, h))
        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        for (i in dv.indices) dv[i] = i / divsum

        val stack = Array(div) { IntArray(3) }
        val r1 = radius + 1
        var yw = 0
        var yi = 0

        for (y in 0 until h) {
            var rinsum = 0; var ginsum = 0; var binsum = 0
            var routsum = 0; var goutsum = 0; var boutsum = 0
            var rsum = 0; var gsum = 0; var bsum = 0
            for (i in -radius..radius) {
                val p = pix[yi + min(wm, max(i, 0))]
                val sir = stack[i + radius]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                val rbs = r1 - abs(i)
                rsum += sir[0] * rbs; gsum += sir[1] * rbs; bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
            }
            var stackpointer = radius
            for (x in 0 until w) {
                r[yi] = dv[rsum]; g[yi] = dv[gsum]; b[yi] = dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                val stackstart = stackpointer - radius + div
                var sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (y == 0) vmin[x] = min(x + radius + 1, wm)
                val p = pix[yw + vmin[x]]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]
                routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                rinsum -= sir[0]; ginsum -= sir[1]; binsum -= sir[2]
                yi++
            }
            yw += w
        }

        for (x in 0 until w) {
            var rinsum = 0; var ginsum = 0; var binsum = 0
            var routsum = 0; var goutsum = 0; var boutsum = 0
            var rsum = 0; var gsum = 0; var bsum = 0
            var yp = -radius * w
            for (i in -radius..radius) {
                yi = max(0, yp) + x
                val sir = stack[i + radius]
                sir[0] = r[yi]; sir[1] = g[yi]; sir[2] = b[yi]
                val rbs = r1 - abs(i)
                rsum += r[yi] * rbs; gsum += g[yi] * rbs; bsum += b[yi] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
                if (i < hm) yp += w
            }
            yi = x
            var stackpointer = radius
            for (y in 0 until h) {
                pix[yi] = (0xff000000.toInt()) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                val stackstart = stackpointer - radius + div
                var sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (x == 0) vmin[y] = min(y + r1, hm) * w
                val p = x + vmin[y]
                sir[0] = r[p]; sir[1] = g[p]; sir[2] = b[p]
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]
                routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                rinsum -= sir[0]; ginsum -= sir[1]; binsum -= sir[2]
                yi += w
            }
        }
        bitmap.setPixels(pix, 0, w, 0, 0, w, h)
        return bitmap
    }
}

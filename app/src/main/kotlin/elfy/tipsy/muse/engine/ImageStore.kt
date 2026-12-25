package elfy.tipsy.muse.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import elfy.tipsy.muse.model.AppSettings
import elfy.tipsy.muse.model.WallRecipe
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object ImageStore {
    fun originalsDir(context: Context): File = File(context.filesDir, "originals").apply { mkdirs() }
    fun renderedDir(context: Context): File = File(context.filesDir, "rendered").apply { mkdirs() }

    fun analyzeWithOptionalFaceDetection(
        context: Context,
        originalPath: String,
        targetRatio: Float,
        settings: AppSettings,
    ): Pair<ExtractedColors, FramingAnalysis> {
        val detectBitmap = WallpaperRenderer.decodeThumbnail(originalPath, maxEdge = 320)
        val thumb = if (max(detectBitmap.width, detectBitmap.height) > 180) {
            val scale = 180f / max(detectBitmap.width, detectBitmap.height).toFloat()
            Bitmap.createScaledBitmap(
                detectBitmap,
                max(1, (detectBitmap.width * scale).roundToInt()),
                max(1, (detectBitmap.height * scale).roundToInt()),
                true,
            )
        } else {
            detectBitmap
        }
        return try {
            val faceMask = if (settings.useAnimeFaceDetection) {
                val faces = AnimeFaceDetector.detectFaces(context, detectBitmap)
                AnimeFaceDetector.buildImportanceMap(faces, thumb.width, thumb.height)
            } else {
                null
            }
            val colors = ColorExtractor.extract(thumb, subjectMask = faceMask)
            val framing = SmartFramingEngine.analyze(
                context = context,
                thumb = thumb,
                targetRatio = targetRatio,
                policy = settings.defaultFitPolicy,
                faceMask = faceMask,
            )
            colors to framing
        } finally {
            if (thumb !== detectBitmap) thumb.recycle()
            detectBitmap.recycle()
        }
    }

    fun importAndAnalyze(
        context: Context,
        uri: Uri,
        settings: AppSettings,
    ): WallRecipe {
        val id = UUID.randomUUID().toString()
        val displayName = queryDisplayName(context, uri) ?: "wallpaper_${id.take(6)}"
        val ext = resolveExtension(context, uri, displayName)
        val originalFile = File(originalsDir(context), "$id.$ext")

        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(originalFile).use { output -> input.copyTo(output) }
        } ?: error("Cannot read image")

        val screen = WallpaperRenderer.targetScreenSize(context)
        val targetRatio = screen.x.toFloat() / screen.y.toFloat()

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(originalFile.absolutePath, bounds)
        val rot = WallpaperRenderer.decodeThumbnail(originalFile.absolutePath, maxEdge = 32)
        val swapped = (bounds.outWidth > bounds.outHeight) != (rot.width > rot.height)
        val srcW = if (swapped) bounds.outHeight else bounds.outWidth
        val srcH = if (swapped) bounds.outWidth else bounds.outHeight
        rot.recycle()

        val (colors, framing) = analyzeWithOptionalFaceDetection(
            context = context,
            originalPath = originalFile.absolutePath,
            targetRatio = targetRatio,
            settings = settings,
        )

        val renderedFile = File(renderedDir(context), "$id.jpg")
        val recipe = WallRecipe(
            id = id,
            originalPath = originalFile.absolutePath,
            renderedPath = renderedFile.absolutePath,
            displayName = displayName,
            srcWidth = srcW,
            srcHeight = srcH,
            fitMode = framing.recommendedMode,
            backdropStyle = settings.defaultBackdropStyle,
            contentScale = 0.92f,
            cropOffsetX = framing.cropOffsetX,
            cropOffsetY = framing.cropOffsetY,
            autoCropOffsetX = framing.cropOffsetX,
            autoCropOffsetY = framing.cropOffsetY,
            padOffsetY = 0.06f,
            topColorArgb = colors.rawTop,
            bottomColorArgb = colors.rawBottom,
            solidColorArgb = colors.rawSolid,
            desaturateAmount = settings.defaultDesaturate,
            seamSoften = settings.defaultSeamSoften,
            enabled = true,
            autoReason = framing.reason,
            usedFaceDetector = framing.usedFaceDetector,
        )

        WallpaperRenderer.renderAndSaveFull(context, recipe, renderedFile)
        return recipe
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun resolveExtension(context: Context, uri: Uri, name: String): String {
        val fromName = name.substringAfterLast('.', "").lowercase()
        if (fromName in setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")) return fromName
        val mime = context.contentResolver.getType(uri).orEmpty()
        return when {
            "png" in mime -> "png"
            "webp" in mime -> "webp"
            else -> "jpg"
        }
    }
}

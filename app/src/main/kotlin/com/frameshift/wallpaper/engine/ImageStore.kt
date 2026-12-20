package com.frameshift.wallpaper.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.frameshift.wallpaper.model.AppSettings
import com.frameshift.wallpaper.model.WallRecipe
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageStore {
    fun originalsDir(context: Context): File = File(context.filesDir, "originals").apply { mkdirs() }
    fun renderedDir(context: Context): File = File(context.filesDir, "rendered").apply { mkdirs() }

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
        } ?: error("无法读取所选图片")

        val screen = WallpaperRenderer.targetScreenSize(context)
        val targetRatio = screen.x.toFloat() / screen.y.toFloat()

        val thumb = WallpaperRenderer.decodeThumbnail(originalFile.absolutePath, maxEdge = 180)
        val srcW: Int
        val srcH: Int
        val colors: ExtractedColors
        val framing: FramingAnalysis
        try {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(originalFile.absolutePath, bounds)
            val rot = WallpaperRenderer.decodeThumbnail(originalFile.absolutePath, maxEdge = 32)
            val swapped = (bounds.outWidth > bounds.outHeight) != (rot.width > rot.height)
            srcW = if (swapped) bounds.outHeight else bounds.outWidth
            srcH = if (swapped) bounds.outWidth else bounds.outHeight
            rot.recycle()

            colors = ColorExtractor.extract(thumb)
            framing = SmartFramingEngine.analyze(thumb, targetRatio, settings.defaultFitPolicy)
        } finally {
            thumb.recycle()
        }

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
            padOffsetY = 0.06f,
            topColorArgb = colors.rawTop,
            bottomColorArgb = colors.rawBottom,
            solidColorArgb = colors.rawSolid,
            desaturateAmount = settings.defaultDesaturate,
            seamSoften = settings.defaultSeamSoften,
            enabled = true,
            autoReason = framing.reason,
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

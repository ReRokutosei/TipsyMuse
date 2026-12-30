package elfy.tipsy.muse.engine

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import elfy.tipsy.muse.model.AppSettings
import elfy.tipsy.muse.model.WallRecipe
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class UnsupportedImageException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)
class DuplicateImageException(message: String) : IllegalArgumentException(message)

object ImageStore {
    val STATIC_IMAGE_MIME_TYPES: Set<String> = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/heic",
        "image/heif",
        "image/avif",
        "image/bmp",
        "image/x-ms-bmp",
    )

    private val STATIC_IMAGE_EXTENSIONS: Set<String> = setOf(
        "jpg",
        "jpeg",
        "png",
        "webp",
        "heic",
        "heif",
        "avif",
        "bmp",
    )

    const val LANDSCAPE_ROTATE_RATIO_THRESHOLD = 1.4f
    const val MAX_PICKER_SELECTION = 9999
    const val LARGE_IMPORT_WARNING_THRESHOLD = 50

    fun resolveAutoRotationDegrees(srcW: Int, srcH: Int, settings: AppSettings): Int {
        if (!settings.autoRotateLandscape || srcW <= 0 || srcH <= 0) return 0
        return if (srcW.toFloat() / srcH.toFloat() >= LANDSCAPE_ROTATE_RATIO_THRESHOLD) 90 else 0
    }

    fun recommendedParallelism(context: Context): Int {
        val cpuLimit = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
        val am = context.getSystemService(ActivityManager::class.java)
        val memClassMb = am?.memoryClass ?: 256
        val memLimit = when {
            memClassMb < 192 -> 1
            memClassMb < 384 -> 2
            else -> 4
        }
        return minOf(cpuLimit, memLimit)
    }

    fun originalsDir(context: Context, baseDir: File = context.filesDir): File =
        File(baseDir, "originals").apply { mkdirs() }

    fun renderedDir(context: Context, baseDir: File = context.filesDir): File =
        File(baseDir, "rendered").apply { mkdirs() }

    fun analyzeWithOptionalFaceDetection(
        context: Context,
        originalPath: String,
        targetRatio: Float,
        settings: AppSettings,
        rotationDegrees: Int = 0,
    ): Pair<ExtractedColors, FramingAnalysis> {
        val rawBitmap = WallpaperRenderer.decodeThumbnail(originalPath, maxEdge = 320)
        val detectBitmap = WallpaperRenderer.rotateClockwise(rawBitmap, rotationDegrees)
        if (detectBitmap !== rawBitmap) rawBitmap.recycle()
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

    internal fun copyAndSha256(input: InputStream, output: OutputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
            output.write(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun importAndAnalyze(
        context: Context,
        uri: Uri,
        settings: AppSettings,
        baseDir: File = context.filesDir,
        shouldAcceptHash: ((String) -> Boolean)? = null,
    ): WallRecipe {
        val mime = context.contentResolver.getType(uri)?.lowercase()?.trim().orEmpty()
        if (mime.isNotEmpty() && mime !in STATIC_IMAGE_MIME_TYPES) {
            throw UnsupportedImageException("Unsupported mime type: $mime")
        }

        val id = UUID.randomUUID().toString()
        val displayName = queryDisplayName(context, uri) ?: "wallpaper_${id.take(6)}"
        val ext = resolveStaticExtension(displayName, mime)
            ?: throw UnsupportedImageException("Unsupported image format: $displayName ($mime)")

        return importFromStream(
            context = context,
            id = id,
            displayName = displayName,
            ext = ext,
            settings = settings,
            baseDir = baseDir,
            shouldAcceptHash = shouldAcceptHash,
        ) { originalFile ->
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(originalFile).use { output -> copyAndSha256(input, output) }
            } ?: error("Cannot read image")
        }
    }

    fun importFromStream(
        context: Context,
        id: String,
        displayName: String,
        ext: String,
        settings: AppSettings,
        baseDir: File = context.filesDir,
        shouldAcceptHash: ((String) -> Boolean)? = null,
        writeOriginal: (File) -> String?,
    ): WallRecipe {
        val originalFile = File(originalsDir(context, baseDir), "$id.$ext")
        val contentHash = try {
            writeOriginal(originalFile)
        } catch (t: Throwable) {
            originalFile.delete()
            throw t
        }

        if (isAnimatedOrUnsupportedHeader(originalFile)) {
            originalFile.delete()
            throw UnsupportedImageException("Animated or unsupported image header: $displayName")
        }

        val screen = WallpaperRenderer.targetScreenSize(context)
        val targetRatio = screen.x.toFloat() / screen.y.toFloat()

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(originalFile.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            originalFile.delete()
            throw UnsupportedImageException("Unreadable image bounds: $displayName")
        }

        if (contentHash != null && shouldAcceptHash != null && !shouldAcceptHash(contentHash)) {
            originalFile.delete()
            throw DuplicateImageException("Duplicate image: $displayName")
        }
        val renderedFile = File(renderedDir(context, baseDir), "$id.jpg")
        try {
            val rot = try {
                WallpaperRenderer.decodeThumbnail(originalFile.absolutePath, maxEdge = 32)
            } catch (e: Exception) {
                throw UnsupportedImageException("Failed to decode image: $displayName", e)
            }
            val swapped = try {
                (bounds.outWidth > bounds.outHeight) != (rot.width > rot.height)
            } finally {
                rot.recycle()
            }
            val srcW = if (swapped) bounds.outHeight else bounds.outWidth
            val srcH = if (swapped) bounds.outWidth else bounds.outHeight
            val rotationDegrees = resolveAutoRotationDegrees(srcW, srcH, settings)

            val (colors, framing) = analyzeWithOptionalFaceDetection(
                context = context,
                originalPath = originalFile.absolutePath,
                targetRatio = targetRatio,
                settings = settings,
                rotationDegrees = rotationDegrees,
            )

            val recipe = WallRecipe(
                id = id,
                originalPath = originalFile.absolutePath,
                renderedPath = renderedFile.absolutePath,
                displayName = displayName,
                srcWidth = srcW,
                srcHeight = srcH,
                fitMode = framing.recommendedMode,
                backdropStyle = settings.defaultBackdropStyle,
                contentScale = 1.0f,
                cropOffsetX = framing.cropOffsetX,
                cropOffsetY = framing.cropOffsetY,
                autoCropOffsetX = framing.cropOffsetX,
                autoCropOffsetY = framing.cropOffsetY,
                padOffsetY = 0.06f,
                roundedCorners = settings.defaultRoundedCorners,
                cornerRadius = settings.defaultCornerRadius,
                rotationDegrees = rotationDegrees,
                topColorArgb = colors.rawTop,
                bottomColorArgb = colors.rawBottom,
                solidColorArgb = colors.rawSolid,
                desaturateAmount = settings.defaultDesaturate,
                seamSoften = settings.defaultSeamSoften,
                enabled = true,
                usedFaceDetector = framing.usedFaceDetector,
                contentHash = contentHash,
            )

            WallpaperRenderer.renderAndSaveFull(context, recipe, renderedFile)
            return recipe
        } catch (t: Throwable) {
            originalFile.delete()
            renderedFile.delete()
            throw t
        }
    }

    private fun isAnimatedOrUnsupportedHeader(file: File): Boolean {
        val header = ByteArray(64)
        val read = try {
            FileInputStream(file).use { it.read(header) }
        } catch (_: Exception) {
            return true
        }
        if (read < 12) return true

        // Reject GIF87a / GIF89a even if renamed or missing MIME metadata.
        if (header[0] == 'G'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() &&
            header[3] == '8'.code.toByte() &&
            (header[4] == '7'.code.toByte() || header[4] == '9'.code.toByte()) &&
            header[5] == 'a'.code.toByte()
        ) {
            return true
        }

        // Reject animated WebP (RIFF....WEBPVP8X with animation flag bit 0x02 at byte 20).
        if (read >= 21 &&
            matchesAscii(header, 0, "RIFF") &&
            matchesAscii(header, 8, "WEBP") &&
            matchesAscii(header, 12, "VP8X") &&
            (header[20].toInt() and 0x02) != 0
        ) {
            return true
        }

        // Reject animated AVIF / HEIF image sequences (ftyp major/compatible brand 'avis' or 'msf1').
        if (read >= 16 && matchesAscii(header, 4, "ftyp")) {
            val boxLen = ((header[0].toInt() and 0xFF) shl 24) or
                ((header[1].toInt() and 0xFF) shl 16) or
                ((header[2].toInt() and 0xFF) shl 8) or
                (header[3].toInt() and 0xFF)
            val end = minOf(read, boxLen.coerceAtLeast(16))
            var offset = 8
            while (offset + 4 <= end) {
                if (matchesAscii(header, offset, "avis") || matchesAscii(header, offset, "msf1")) {
                    return true
                }
                offset += 4
                // Skip minor_version field right after major_brand.
                if (offset == 12) offset = 16
            }
        }

        return false
    }

    private fun matchesAscii(bytes: ByteArray, offset: Int, token: String): Boolean {
        if (offset + token.length > bytes.size) return false
        for (i in token.indices) {
            if (bytes[offset + i] != token[i].code.toByte()) return false
        }
        return true
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun resolveStaticExtension(name: String, mime: String): String? {
        val fromName = name.substringAfterLast('.', "").lowercase()
        if (fromName in STATIC_IMAGE_EXTENSIONS) return fromName
        return when (mime) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/heic" -> "heic"
            "image/heif" -> "heif"
            "image/avif" -> "avif"
            "image/bmp", "image/x-ms-bmp" -> "bmp"
            else -> null
        }
    }
}

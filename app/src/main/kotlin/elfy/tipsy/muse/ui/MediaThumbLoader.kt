package elfy.tipsy.muse.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.CancellationSignal
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Lightweight zero-dependency MediaStore thumbnail & preview loader using Android's
 * ContentResolver.loadThumbnail() and ImageDecoder backed by an in-memory LruCache.
 */
object MediaThumbLoader {
    private const val MAX_CACHE_KB = 48 * 1024 // 48 MiB
    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    private val loadDispatcher = Dispatchers.IO.limitedParallelism(4)

    fun quantizeSizePx(rawPx: Int): Int {
        return when {
            rawPx <= 160 -> 160
            rawPx <= 256 -> 256
            rawPx <= 384 -> 384
            rawPx <= 512 -> 512
            else -> 640
        }
    }

    fun getCached(key: String): Bitmap? = cache.get(key)

    suspend fun load(
        context: Context,
        uriString: String,
        sizePx: Int,
        cacheKey: String,
        signal: CancellationSignal
    ): Bitmap? {
        cache.get(cacheKey)?.let { return it }
        return withContext(loadDispatcher) {
            cache.get(cacheKey)?.let { return@withContext it }
            runCatching {
                val uri: Uri = uriString.toUri()
                val bmp = context.contentResolver.loadThumbnail(
                    uri,
                    Size(sizePx, sizePx),
                    signal
                )
                cache.put(cacheKey, bmp)
                bmp
            }.getOrNull()
        }
    }

    suspend fun loadPreview(
        context: Context,
        uriString: String,
        maxEdge: Int = 1600
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uriString.toUri())
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val longest = max(info.size.width, info.size.height).coerceAtLeast(1)
                if (longest > maxEdge) {
                    val scale = maxEdge.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }.getOrNull()
    }

    fun clear() {
        cache.evictAll()
    }
}

@Composable
internal fun rememberMediaThumbnail(
    uriString: String,
    timestamp: Long,
    sizePx: Int
): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    val quantized = remember(sizePx) { MediaThumbLoader.quantizeSizePx(sizePx) }
    val cacheKey = remember(uriString, timestamp, quantized) {
        "${uriString}_${timestamp}_$quantized"
    }

    var bitmap by remember(cacheKey) {
        mutableStateOf(MediaThumbLoader.getCached(cacheKey)?.asImageBitmap())
    }

    DisposableEffect(cacheKey) {
        if (bitmap != null || uriString.isEmpty()) {
            return@DisposableEffect onDispose {}
        }
        val signal = CancellationSignal()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val job: Job = scope.launch {
            val loaded = MediaThumbLoader.load(context, uriString, quantized, cacheKey, signal)
            if (loaded != null) {
                bitmap = loaded.asImageBitmap()
            }
        }
        onDispose {
            signal.cancel()
            job.cancel()
        }
    }

    return bitmap
}

@Composable
internal fun rememberPreviewBitmap(
    uriString: String,
    maxEdge: Int = 1600
): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    var bitmap by remember(uriString, maxEdge) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(uriString, maxEdge) {
        if (uriString.isEmpty()) return@LaunchedEffect
        bitmap = MediaThumbLoader.loadPreview(context, uriString, maxEdge)?.asImageBitmap()
    }

    return bitmap
}

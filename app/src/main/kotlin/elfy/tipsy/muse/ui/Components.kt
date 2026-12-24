package elfy.tipsy.muse.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import elfy.tipsy.muse.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

private object FileBitmapCache {
    private const val MAX_CACHE_KB = 32 * 1024 // 32 MiB
    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }
    val dispatcher = Dispatchers.IO.limitedParallelism(4)

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, bitmap)
    }
}

@Composable
fun rememberFileBitmap(path: String, version: Int, maxEdge: Int = 520): ImageBitmap? {
    val cacheKey = remember(path, version, maxEdge) { "$path:$version:$maxEdge" }
    var bitmap by remember(cacheKey) {
        mutableStateOf(FileBitmapCache.get(cacheKey)?.asImageBitmap())
    }
    LaunchedEffect(cacheKey) {
        if (bitmap != null) return@LaunchedEffect
        bitmap = withContext(FileBitmapCache.dispatcher) {
            FileBitmapCache.get(cacheKey)?.let { return@withContext it.asImageBitmap() }
            val file = File(path)
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val origMax = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (origMax / (sample * 2) >= maxEdge) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeFile(path, opts) ?: return@withContext null
            FileBitmapCache.put(cacheKey, decoded)
            decoded.asImageBitmap()
        }
    }
    return bitmap
}

@Composable
fun <T> SegmentedChoiceRow(
    items: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (isSelected) MiuixTheme.colorScheme.primary
                        else Color.Transparent,
                    )
                    .clickable { onSelect(item) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(item),
                    fontSize = 13.sp,
                    maxLines = 1,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) MiuixTheme.colorScheme.onPrimary
                    else MiuixTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

fun formatTimeShort(context: Context, timestamp: Long): String {
    if (timestamp <= 0L) return context.getString(R.string.rotation_none)
    return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestamp))
}

fun formatCountdown(
    context: Context,
    nextAt: Long,
    nowMs: Long = System.currentTimeMillis(),
): String {
    if (nextAt <= 0L) return context.getString(R.string.rotation_none)
    val diffSec = ((nextAt - nowMs) / 1000L).coerceAtLeast(0L)
    val h = diffSec / 3600L
    val m = (diffSec % 3600L) / 60L
    val s = diffSec % 60L
    return when {
        h > 0 -> context.getString(R.string.countdown_hm, h, m)
        m > 0 -> context.getString(R.string.countdown_ms, m, s)
        else -> context.getString(R.string.countdown_s, s)
    }
}

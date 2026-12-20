package com.frameshift.wallpaper.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frameshift.wallpaper.engine.WallpaperRenderer
import com.frameshift.wallpaper.model.BackdropStyle
import com.frameshift.wallpaper.model.FitMode
import com.frameshift.wallpaper.model.RotationTarget
import com.frameshift.wallpaper.model.WallRecipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import androidx.compose.foundation.layout.size
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    initialRecipe: WallRecipe,
    phoneAspect: Float,
    saving: Boolean,
    statusMessage: String?,
    onBack: () -> Unit,
    onSave: (WallRecipe) -> Unit,
    onApplyNow: (WallRecipe, RotationTarget) -> Unit,
    onExport: (WallRecipe) -> Unit,
    onDelete: (WallRecipe) -> Unit,
) {
    var draft by remember(initialRecipe.id) { mutableStateOf(initialRecipe) }
    var showClockOverlay by remember { mutableStateOf(true) }
    var sourceThumb by remember(initialRecipe.id) { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember(initialRecipe.id) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(initialRecipe.originalPath) {
        sourceThumb = withContext(Dispatchers.IO) {
            WallpaperRenderer.decodeThumbnail(initialRecipe.originalPath, maxEdge = 640)
        }
    }
    DisposableEffect(initialRecipe.id) {
        onDispose {
            sourceThumb?.recycle()
            sourceThumb = null
        }
    }

    LaunchedEffect(draft, sourceThumb) {
        val src = sourceThumb ?: return@LaunchedEffect
        val rendered = withContext(Dispatchers.Default) {
            val outH = 720
            val outW = (outH * phoneAspect).roundToInt().coerceAtLeast(180)
            WallpaperRenderer.render(src, draft, outW, outH)
        }
        previewBitmap = rendered.asImageBitmap()
    }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = "适配预览",
                subtitle = draft.displayName,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = "返回",
                            modifier = Modifier.size(24.dp),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onDelete(draft) }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                            contentDescription = "删除",
                            modifier = Modifier.size(24.dp),
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(196.dp)
                            .aspectRatio(phoneAspect)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(draft.solidColorArgb)),
                    ) {
                        previewBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = "preview",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (showClockOverlay) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 42.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "12月20日 星期日",
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                                Text(
                                    text = "21:40",
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.Light,
                                    color = Color.White.copy(alpha = 0.92f),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (draft.autoReason.isNotBlank()) {
                        Text(
                            text = draft.autoReason,
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (statusMessage != null) {
                        Text(
                            text = statusMessage,
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
            }

            item { SmallTitle("适配模式与背景") }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SegmentedChoiceRow(
                            items = FitMode.entries,
                            selected = draft.fitMode,
                            label = { it.label },
                            onSelect = { draft = draft.copy(fitMode = it) },
                        )
                        SegmentedChoiceRow(
                            items = BackdropStyle.entries,
                            selected = draft.backdropStyle,
                            label = { it.label },
                            onSelect = { draft = draft.copy(backdropStyle = it) },
                        )

                        if (draft.fitMode == FitMode.PAD) {
                            SliderRow(
                                title = "内容缩放",
                                valueText = "${(draft.contentScale * 100).roundToInt()}%",
                                value = draft.contentScale,
                                valueRange = 0.60f..1.00f,
                                onValueChange = { draft = draft.copy(contentScale = it) },
                            )
                            SliderRow(
                                title = "垂直位置",
                                valueText = "${(draft.padOffsetY * 100).roundToInt()}",
                                value = draft.padOffsetY,
                                valueRange = -1f..1f,
                                onValueChange = { draft = draft.copy(padOffsetY = it) },
                            )
                        } else {
                            SliderRow(
                                title = "左右裁切偏移",
                                valueText = "${(draft.cropOffsetX * 100).roundToInt()}",
                                value = draft.cropOffsetX,
                                valueRange = -1f..1f,
                                onValueChange = { draft = draft.copy(cropOffsetX = it) },
                            )
                            SliderRow(
                                title = "上下裁切偏移",
                                valueText = "${(draft.cropOffsetY * 100).roundToInt()}",
                                value = draft.cropOffsetY,
                                valueRange = -1f..1f,
                                onValueChange = { draft = draft.copy(cropOffsetY = it) },
                            )
                        }

                        if (draft.backdropStyle == BackdropStyle.BLUR_SCRIM) {
                            SliderRow(
                                title = "背景模糊度",
                                valueText = "${(draft.blurRadius * 100).roundToInt()}%",
                                value = draft.blurRadius,
                                valueRange = 0.1f..1f,
                                onValueChange = { draft = draft.copy(blurRadius = it) },
                            )
                            SliderRow(
                                title = "柔光蒙版浓度",
                                valueText = "${(draft.scrimAlpha * 100).roundToInt()}%",
                                value = draft.scrimAlpha,
                                valueRange = 0.08f..0.72f,
                                onValueChange = { draft = draft.copy(scrimAlpha = it) },
                            )
                        }

                        SliderRow(
                            title = "背景降饱和（越低越素雅）",
                            valueText = "${(draft.desaturateAmount * 100).roundToInt()}%",
                            value = draft.desaturateAmount,
                            valueRange = 0f..0.80f,
                            onValueChange = { draft = draft.copy(desaturateAmount = it) },
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        SwitchPreference(
                            checked = draft.seamSoften,
                            onCheckedChange = { draft = draft.copy(seamSoften = it) },
                            title = "接缝柔化",
                            summary = "留边时加极轻阴影与细边框，避免硬贴纸感",
                        )
                        SwitchPreference(
                            checked = showClockOverlay,
                            onCheckedChange = { showClockOverlay = it },
                            title = "显示锁屏时间参考",
                            summary = "方便避开角色头部与视线",
                        )
                        SwitchPreference(
                            checked = draft.enabled,
                            onCheckedChange = { draft = draft.copy(enabled = it) },
                            title = "加入自动轮换队列",
                            summary = "关闭后保留配置但轮换时跳过",
                        )
                    }
                }
            }

            item { SmallTitle("保存与应用") }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            text = if (saving) "正在渲染全尺寸成品…" else "保存并重新渲染全尺寸",
                            enabled = !saving,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = { onSave(draft) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RotationTarget.entries.forEach { target ->
                                TextButton(
                                    text = "设${target.label.replace("+", "/")}",
                                    enabled = !saving,
                                    onClick = { onApplyNow(draft, target) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        TextButton(
                            text = "导出单张到相册 Pictures/FrameShift",
                            enabled = !saving,
                            onClick = { onExport(draft) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = title, fontSize = 13.sp)
            Text(
                text = valueText,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Slider(
            value = value,
            valueRange = valueRange,
            onValueChange = onValueChange,
        )
    }
}

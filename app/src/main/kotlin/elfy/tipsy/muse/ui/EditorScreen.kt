package elfy.tipsy.muse.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import elfy.tipsy.muse.R
import elfy.tipsy.muse.engine.WallpaperRenderer
import elfy.tipsy.muse.model.BackdropStyle
import elfy.tipsy.muse.model.FitMode
import elfy.tipsy.muse.model.RotationTarget
import elfy.tipsy.muse.model.WallRecipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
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
    rotationEnabled: Boolean,
    saving: Boolean,
    statusMessage: String?,
    onBack: () -> Unit,
    onSave: (WallRecipe) -> Unit,
    onApplyNow: (WallRecipe, RotationTarget) -> Unit,
    onDelete: (WallRecipe) -> Unit,
) {
    BackHandler(onBack = onBack)

    var draft by remember(initialRecipe.id) { mutableStateOf(initialRecipe) }
    val hasChanges by remember(draft, initialRecipe) {
        derivedStateOf { draft.hasEditableChangesComparedTo(initialRecipe) }
    }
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
        // Slight debounce keeps slider dragging smooth
        delay(24)
        val rendered = withContext(Dispatchers.Default) {
            val outH = 720
            val outW = (outH * phoneAspect).roundToInt().coerceAtLeast(180)
            WallpaperRenderer.render(src, draft, outW, outH)
        }
        previewBitmap = rendered.asImageBitmap()
    }

    val backdrop = rememberLayerBackdrop()
    val listState = rememberLazyListState()
    val isScrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val compactSubtitle = remember(draft.displayName) { ellipsizeMiddle(draft.displayName, 20) }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = stringResource(R.string.editor_title),
                subtitle = compactSubtitle,
                expandable = false,
                progressiveBlur = true,
                backdrop = backdrop,
                isContentScrolled = isScrolled,
                navigationIcon = {
                    GlassIconButton(onClick = onBack) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = stringResource(R.string.action_back),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                },
                actions = {
                    GlassIconButton(onClick = { onDelete(draft) }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                            contentDescription = stringResource(R.string.action_delete),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(MiuixTheme.colorScheme.surface)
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
                                contentDescription = null,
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
                                    text = stringResource(R.string.editor_clock_date),
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                                Text(
                                    text = stringResource(R.string.editor_clock_time),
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
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (statusMessage != null) {
                        Text(
                            text = statusMessage,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
            }

            item { SmallTitle(stringResource(R.string.editor_section_apply)) }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            text = stringResource(if (saving) R.string.editor_saving else R.string.editor_save),
                            enabled = !saving && hasChanges,
                            cornerRadius = PillCornerRadius,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = { onSave(draft) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AnimatedVisibility(
                            visible = !rotationEnabled,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                RotationTarget.entries.forEach { target ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(
                                                if (saving) Color.Transparent
                                                else MiuixTheme.colorScheme.surfaceContainerHighest,
                                            )
                                            .clickable(enabled = !saving) { onApplyNow(draft, target) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(target.labelRes),
                                            style = MiuixTheme.textStyles.body2,
                                            maxLines = 1,
                                            color = if (saving) {
                                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                                            } else {
                                                MiuixTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { SmallTitle(stringResource(R.string.editor_section_layout)) }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SegmentedChoiceRow(
                            items = FitMode.entries,
                            selected = draft.fitMode,
                            label = { stringResource(it.labelRes) },
                            onSelect = { draft = draft.copy(fitMode = it) },
                        )

                        if (draft.fitMode == FitMode.PAD) {
                            SegmentedChoiceRow(
                                items = BackdropStyle.entries,
                                selected = draft.backdropStyle,
                                label = { stringResource(it.labelRes) },
                                onSelect = { draft = draft.copy(backdropStyle = it) },
                            )
                            SliderRow(
                                title = stringResource(R.string.editor_scale),
                                valueText = "${(draft.contentScale * 100).roundToInt()}%",
                                value = draft.contentScale,
                                valueRange = 0.60f..1.00f,
                                onValueChange = { draft = draft.copy(contentScale = it) },
                            )
                            SliderRow(
                                title = stringResource(R.string.editor_offset_y),
                                valueText = "${(draft.padOffsetY * 100).roundToInt()}",
                                value = draft.padOffsetY,
                                valueRange = -1f..1f,
                                onValueChange = { draft = draft.copy(padOffsetY = it) },
                            )
                            if (draft.backdropStyle == BackdropStyle.BLUR_SCRIM) {
                                SliderRow(
                                    title = stringResource(R.string.editor_blur),
                                    valueText = "${(draft.blurRadius * 100).roundToInt()}%",
                                    value = draft.blurRadius,
                                    valueRange = 0.1f..1f,
                                    onValueChange = { draft = draft.copy(blurRadius = it) },
                                )
                                SliderRow(
                                    title = stringResource(R.string.editor_scrim),
                                    valueText = "${(draft.scrimAlpha * 100).roundToInt()}%",
                                    value = draft.scrimAlpha,
                                    valueRange = 0.08f..0.72f,
                                    onValueChange = { draft = draft.copy(scrimAlpha = it) },
                                )
                            }
                            SliderRow(
                                title = stringResource(R.string.editor_desaturate),
                                valueText = "${(draft.desaturateAmount * 100).roundToInt()}%",
                                value = draft.desaturateAmount,
                                valueRange = 0f..0.80f,
                                onValueChange = { draft = draft.copy(desaturateAmount = it) },
                            )
                        } else {
                            SliderRow(
                                title = stringResource(R.string.editor_crop_x),
                                valueText = "${(draft.cropOffsetX * 100).roundToInt()}",
                                value = draft.cropOffsetX,
                                valueRange = -1f..1f,
                                onValueChange = { draft = draft.copy(cropOffsetX = it) },
                            )
                            SliderRow(
                                title = stringResource(R.string.editor_crop_y),
                                valueText = "${(draft.cropOffsetY * 100).roundToInt()}",
                                value = draft.cropOffsetY,
                                valueRange = -1f..1f,
                                onValueChange = { draft = draft.copy(cropOffsetY = it) },
                            )
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        if (draft.fitMode == FitMode.PAD) {
                            SwitchPreference(
                                checked = draft.seamSoften,
                                onCheckedChange = { draft = draft.copy(seamSoften = it) },
                                title = stringResource(R.string.editor_seam_soften),
                            )
                        }
                        SwitchPreference(
                            checked = showClockOverlay,
                            onCheckedChange = { showClockOverlay = it },
                            title = stringResource(R.string.editor_clock_overlay),
                        )
                        SwitchPreference(
                            checked = draft.enabled,
                            onCheckedChange = { draft = draft.copy(enabled = it) },
                            title = stringResource(R.string.editor_in_rotation),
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
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = valueText,
                style = MiuixTheme.textStyles.footnote1,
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

private fun WallRecipe.hasEditableChangesComparedTo(other: WallRecipe): Boolean =
    fitMode != other.fitMode ||
        backdropStyle != other.backdropStyle ||
        contentScale != other.contentScale ||
        cropOffsetX != other.cropOffsetX ||
        cropOffsetY != other.cropOffsetY ||
        padOffsetY != other.padOffsetY ||
        desaturateAmount != other.desaturateAmount ||
        blurRadius != other.blurRadius ||
        scrimAlpha != other.scrimAlpha ||
        seamSoften != other.seamSoften ||
        enabled != other.enabled

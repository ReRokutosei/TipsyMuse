package elfy.tipsy.muse.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import elfy.tipsy.muse.BuildConfig
import elfy.tipsy.muse.R
import elfy.tipsy.muse.engine.SmartFramingEngine
import elfy.tipsy.muse.engine.WallpaperRenderer
import elfy.tipsy.muse.model.BackdropStyle
import elfy.tipsy.muse.model.FitMode
import elfy.tipsy.muse.model.ImportFitPolicy
import elfy.tipsy.muse.model.RotationTarget
import elfy.tipsy.muse.model.WallRecipe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val CENTER_SNAP_THRESHOLD = 0.035f
private const val CENTER_SNAP_RELEASE = 0.055f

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
    val latestDraft by rememberUpdatedState(draft)
    val hasChanges by remember(draft, initialRecipe) {
        derivedStateOf { draft.hasEditableChangesComparedTo(initialRecipe) }
    }
    var showClockOverlay by remember { mutableStateOf(true) }
    var baseThumb by remember(initialRecipe.id) { mutableStateOf<Bitmap?>(null) }
    var sourceThumb by remember(initialRecipe.id) { mutableStateOf<Bitmap?>(null) }
    var sourceImageBitmap by remember(initialRecipe.id) { mutableStateOf<ImageBitmap?>(null) }
    var previewBitmap by remember(initialRecipe.id) { mutableStateOf<ImageBitmap?>(null) }
    var previewBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var isDragging by remember { mutableStateOf(false) }
    var snappedX by remember { mutableStateOf(false) }
    var snappedY by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var loadError by remember(initialRecipe.id) { mutableStateOf<String?>(null) }
    val loadFailedText = stringResource(R.string.editor_load_failed)
    LaunchedEffect(initialRecipe.originalPath) {
        loadError = null
        try {
            val decoded = withContext(Dispatchers.IO) {
                WallpaperRenderer.decodeThumbnail(initialRecipe.originalPath, maxEdge = 640)
            }
            baseThumb = decoded
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            if (BuildConfig.DEBUG) {
                Log.w("TipsyMuse", "Failed to load editor thumbnail: ${initialRecipe.originalPath}", t)
            }
            loadError = loadFailedText
        }
    }
    DisposableEffect(initialRecipe.id) {
        onDispose {
            baseThumb = null
            sourceThumb = null
            sourceImageBitmap = null
            previewBitmap = null
        }
    }
    LaunchedEffect(baseThumb, draft.rotationDegrees) {
        val base = baseThumb ?: return@LaunchedEffect
        val oriented = withContext(Dispatchers.Default) {
            WallpaperRenderer.rotateClockwise(base, draft.rotationDegrees)
        }
        sourceThumb = oriented
        sourceImageBitmap = oriented.asImageBitmap()
    }

    // Only PAD mode needs off-thread backdrop/shadow rendering; SMART_CROP renders directly via Canvas.
    LaunchedEffect(
        draft.fitMode,
        draft.backdropStyle,
        draft.contentScale,
        draft.padOffsetY,
        draft.roundedCorners,
        draft.cornerRadius,
        draft.blurRadius,
        draft.scrimAlpha,
        draft.desaturateAmount,
        draft.seamSoften,
        draft.topColorArgb,
        draft.bottomColorArgb,
        draft.solidColorArgb,
        baseThumb,
        draft.rotationDegrees,
        isDragging,
    ) {
        if (draft.fitMode != FitMode.PAD) return@LaunchedEffect
        val src = baseThumb ?: return@LaunchedEffect
        if (!isDragging) delay(20)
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
                            .background(Color(draft.solidColorArgb))
                            .onSizeChanged { previewBoxSize = it }
                            .pointerInput(sourceThumb) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        val cur = latestDraft
                                        if (cur.fitMode == FitMode.SMART_CROP) {
                                            val resetX = cur.autoCropOffsetX
                                            val resetY = cur.autoCropOffsetY
                                            if (abs(cur.cropOffsetX - resetX) > 0.0001f ||
                                                abs(cur.cropOffsetY - resetY) > 0.0001f ||
                                                cur.manualCrop
                                            ) {
                                                draft = cur.copy(
                                                    cropOffsetX = resetX,
                                                    cropOffsetY = resetY,
                                                    manualCrop = false,
                                                )
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        } else {
                                            if (cur.padOffsetY != 0f) {
                                                draft = cur.copy(padOffsetY = 0f)
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    },
                                )
                            }
                            .pointerInput(sourceThumb, previewBoxSize) {
                                val src = sourceThumb ?: return@pointerInput
                                val boxW = previewBoxSize.width.toFloat()
                                val boxH = previewBoxSize.height.toFloat()
                                if (boxW <= 0f || boxH <= 0f) return@pointerInput
                                val srcW = src.width.toFloat()
                                val srcH = src.height.toFloat()

                                detectDragGestures(
                                    onDragStart = {
                                        isDragging = true
                                        val cur = latestDraft
                                        snappedX = abs(cur.cropOffsetX) < 0.001f
                                        snappedY = if (cur.fitMode == FitMode.SMART_CROP) {
                                            abs(cur.cropOffsetY) < 0.001f
                                        } else {
                                            abs(cur.padOffsetY) < 0.001f
                                        }
                                    },
                                    onDragEnd = { isDragging = false },
                                    onDragCancel = { isDragging = false },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val cur = latestDraft
                                        if (cur.fitMode == FitMode.SMART_CROP) {
                                            val scale = max(boxW / srcW, boxH / srcH)
                                            val maxShiftX = max(0f, srcW * scale - boxW)
                                            val maxShiftY = max(0f, srcH * scale - boxH)
                                            if (maxShiftX <= 0.5f && maxShiftY <= 0.5f) return@detectDragGestures

                                            var nextX = cur.cropOffsetX
                                            var nextY = cur.cropOffsetY
                                            var moved = false

                                            if (maxShiftX > 0.5f) {
                                                val rawX = (cur.cropOffsetX - dragAmount.x * 2f / maxShiftX).coerceIn(-1f, 1f)
                                                nextX = when {
                                                    !snappedX && abs(rawX) < CENTER_SNAP_THRESHOLD -> {
                                                        snappedX = true
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        0f
                                                    }
                                                    snappedX && abs(rawX) > CENTER_SNAP_RELEASE -> {
                                                        snappedX = false
                                                        rawX
                                                    }
                                                    snappedX -> 0f
                                                    else -> rawX
                                                }
                                                if (abs(nextX - cur.cropOffsetX) > 0.0001f) moved = true
                                            } else if (maxShiftY > 0.5f) {
                                                val rawY = (cur.cropOffsetY - dragAmount.y * 2f / maxShiftY).coerceIn(-1f, 1f)
                                                nextY = when {
                                                    !snappedY && abs(rawY) < CENTER_SNAP_THRESHOLD -> {
                                                        snappedY = true
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        0f
                                                    }
                                                    snappedY && abs(rawY) > CENTER_SNAP_RELEASE -> {
                                                        snappedY = false
                                                        rawY
                                                    }
                                                    snappedY -> 0f
                                                    else -> rawY
                                                }
                                                if (abs(nextY - cur.cropOffsetY) > 0.0001f) moved = true
                                            }

                                            if (moved) {
                                                draft = cur.copy(
                                                    cropOffsetX = nextX,
                                                    cropOffsetY = nextY,
                                                    manualCrop = true,
                                                )
                                            }
                                        } else {
                                            val scaleFactor = cur.contentScale.coerceIn(0.55f, 1f)
                                            val fitScale = min((boxW * scaleFactor) / srcW, (boxH * scaleFactor) / srcH)
                                            val freeY = max(0f, boxH - srcH * fitScale)
                                            if (freeY <= 0.5f) return@detectDragGestures

                                            val rawY = (cur.padOffsetY + dragAmount.y * 2f / freeY).coerceIn(-1f, 1f)
                                            val nextY = when {
                                                !snappedY && abs(rawY) < CENTER_SNAP_THRESHOLD -> {
                                                    snappedY = true
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    0f
                                                }
                                                snappedY && abs(rawY) > CENTER_SNAP_RELEASE -> {
                                                    snappedY = false
                                                    rawY
                                                }
                                                snappedY -> 0f
                                                else -> rawY
                                            }
                                            if (abs(nextY - cur.padOffsetY) > 0.0001f) {
                                                draft = cur.copy(padOffsetY = nextY)
                                            }
                                        }
                                    },
                                )
                            },
                    ) {
                        if (draft.fitMode == FitMode.SMART_CROP) {
                            sourceImageBitmap?.let { bmp ->
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val srcW = bmp.width.toFloat()
                                    val srcH = bmp.height.toFloat()
                                    val outW = size.width
                                    val outH = size.height
                                    val scale = max(outW / srcW, outH / srcH)
                                    val drawnW = srcW * scale
                                    val drawnH = srcH * scale
                                    val maxShiftX = max(0f, drawnW - outW)
                                    val maxShiftY = max(0f, drawnH - outH)
                                    val left = -maxShiftX * ((draft.cropOffsetX.coerceIn(-1f, 1f) + 1f) * 0.5f)
                                    val top = -maxShiftY * ((draft.cropOffsetY.coerceIn(-1f, 1f) + 1f) * 0.5f)
                                    drawImage(
                                        image = bmp,
                                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                        dstSize = IntSize(drawnW.roundToInt(), drawnH.roundToInt()),
                                    )
                                }
                            }
                        } else {
                            previewBitmap?.let { bmp ->
                                Image(
                                    bitmap = bmp,
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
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
                    val effectiveStatus = statusMessage ?: loadError
                    if (effectiveStatus != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = effectiveStatus,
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
                        ActionTextButton(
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
                            label = { mode ->
                                if (mode == FitMode.SMART_CROP && draft.manualCrop) {
                                    stringResource(R.string.fit_mode_crop_manual)
                                } else {
                                    stringResource(mode.labelRes)
                                }
                            },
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
                            AnimatedVisibility(
                                visible = draft.roundedCorners,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                SliderRow(
                                    title = stringResource(R.string.editor_corner_radius),
                                    valueText = "${(draft.cornerRadius * 100).roundToInt()}%",
                                    value = draft.cornerRadius,
                                    valueRange = 0.02f..0.20f,
                                    onValueChange = { draft = draft.copy(cornerRadius = it) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        SwitchPreference(
                            checked = draft.rotationDegrees == 90,
                            onCheckedChange = { rotated ->
                                val nextDeg = if (rotated) 90 else 0
                                draft = draft.copy(
                                    rotationDegrees = nextDeg,
                                    cropOffsetX = 0f,
                                    cropOffsetY = 0f,
                                    autoCropOffsetX = 0f,
                                    autoCropOffsetY = 0f,
                                    manualCrop = false,
                                )
                                val base = baseThumb
                                if (base != null) {
                                    scope.launch {
                                        val framing = withContext(Dispatchers.Default) {
                                            val oriented = WallpaperRenderer.rotateClockwise(base, nextDeg)
                                            val analysis = try {
                                                val scale = 180f / max(oriented.width, oriented.height).coerceAtLeast(1)
                                                val small = if (scale < 1f) {
                                                    Bitmap.createScaledBitmap(
                                                        oriented,
                                                        max(1, (oriented.width * scale).roundToInt()),
                                                        max(1, (oriented.height * scale).roundToInt()),
                                                        true,
                                                    )
                                                } else oriented
                                                try {
                                                    SmartFramingEngine.analyze(
                                                        thumb = small,
                                                        targetRatio = phoneAspect,
                                                        policy = ImportFitPolicy.FORCE_CROP,
                                                    )
                                                } finally {
                                                    if (small !== oriented) small.recycle()
                                                }
                                            } finally {
                                                if (oriented !== base) oriented.recycle()
                                            }
                                            analysis
                                        }
                                        val cur = latestDraft
                                        if (cur.rotationDegrees == nextDeg && !cur.manualCrop) {
                                            draft = cur.copy(
                                                cropOffsetX = framing.cropOffsetX,
                                                cropOffsetY = framing.cropOffsetY,
                                                autoCropOffsetX = framing.cropOffsetX,
                                                autoCropOffsetY = framing.cropOffsetY,
                                            )
                                        }
                                    }
                                }
                            },
                            title = stringResource(R.string.editor_rotate_90),
                        )
                        if (draft.fitMode == FitMode.PAD) {
                            SwitchPreference(
                                checked = draft.roundedCorners,
                                onCheckedChange = { draft = draft.copy(roundedCorners = it) },
                                title = stringResource(R.string.editor_rounded_corners),
                            )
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
        ValueSliderWithSteps(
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
        roundedCorners != other.roundedCorners ||
        cornerRadius != other.cornerRadius ||
        rotationDegrees != other.rotationDegrees ||
        manualCrop != other.manualCrop ||
        desaturateAmount != other.desaturateAmount ||
        blurRadius != other.blurRadius ||
        scrimAlpha != other.scrimAlpha ||
        seamSoften != other.seamSoften ||
        enabled != other.enabled

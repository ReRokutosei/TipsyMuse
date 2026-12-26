package elfy.tipsy.muse.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import elfy.tipsy.muse.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextButtonColors
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassPopupVisuals
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore2
import top.yukonga.miuix.kmp.icon.symbol.Help
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Fixed grayscale palette matching MarchOfTime's Monochrome theme hierarchy.
 *
 * Ensures crisp black/white selection states (`primary`) and clear elevation
 * separation across `surface`, `surfaceContainer`, `surfaceContainerHigh`, and
 * `surfaceContainerHighest` in both light and dark modes.
 */
fun applyMonochromeColors(
    base: Colors,
    isDark: Boolean,
): Colors {
    val background = if (isDark) Color(0xFF09090B) else Color(0xFFF4F4F5)
    val surface = background
    val surfaceVariant = if (isDark) Color(0xFF141417) else Color(0xFFE4E4E7)
    val surfaceContainer = if (isDark) Color(0xFF18181B) else Color(0xFFFFFFFF)
    val surfaceContainerHigh = if (isDark) Color(0xFF242428) else Color(0xFFF0F0F2)
    val surfaceContainerHighest = if (isDark) Color(0xFF2E2E33) else Color(0xFFE4E4E7)

    val onSurface = if (isDark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val onSurfaceVariant = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val disabledForeground = if (isDark) Color(0xFF52525B) else Color(0xFFA1A1AA)

    val primary = if (isDark) Color(0xFFD4D4D8) else Color(0xFF18181B)
    val onPrimary = if (isDark) Color(0xFF141416) else Color(0xFFFFFFFF)
    val primaryVariant = if (isDark) Color(0xFFC4C4C9) else Color(0xFF27272A)
    val primaryContainer = if (isDark) Color(0xFF3F3F46) else Color(0xFF18181B)
    val onPrimaryContainer = if (isDark) Color(0xFFF4F4F5) else Color(0xFFFFFFFF)

    val secondary = if (isDark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val onSecondary = if (isDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
    val secondaryContainer = if (isDark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val onSecondaryContainer = if (isDark) Color(0xFFE4E4E7) else Color(0xFF18181B)
    val secondaryContainerVariant = if (isDark) Color(0xFF3F3F46) else Color(0xFFD4D4D8)
    val onSecondaryContainerVariant = if (isDark) Color(0xFFF4F4F5) else Color(0xFF18181B)

    val disabledPrimary = opaqueCompositeOver(primary.copy(alpha = 0.38f), surface)
    val disabledOnPrimary = opaqueCompositeOver(onPrimary.copy(alpha = 0.38f), disabledPrimary)
    val disabledOnPrimaryButton = opaqueCompositeOver(onPrimary.copy(alpha = 0.6f), disabledPrimary)
    val disabledSecondary = if (isDark) Color(0xFF1E1E22) else Color(0xFFEAEAEF)
    val disabledSecondaryVariant = if (isDark) Color(0xFF16161A) else Color(0xFFF1F1F4)
    val sliderBackground = opaqueCompositeOver(primary.copy(alpha = 0.2f), surface)

    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryVariant = primaryVariant,
        onPrimaryVariant = onPrimary,
        disabledPrimary = disabledPrimary,
        disabledOnPrimary = disabledOnPrimary,
        disabledPrimaryButton = disabledPrimary,
        disabledOnPrimaryButton = disabledOnPrimaryButton,
        disabledPrimarySlider = disabledPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryVariant = surfaceContainerHigh,
        onSecondaryVariant = onSurface,
        disabledSecondary = disabledSecondary,
        disabledOnSecondary = disabledForeground,
        disabledSecondaryVariant = disabledSecondaryVariant,
        disabledOnSecondaryVariant = disabledForeground,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        secondaryContainerVariant = secondaryContainerVariant,
        onSecondaryContainerVariant = onSecondaryContainerVariant,
        tertiaryContainer = secondaryContainer,
        onTertiaryContainer = onSecondaryContainer,
        tertiaryContainerVariant = secondaryContainerVariant,
        background = background,
        onBackground = onSurface,
        onBackgroundVariant = primary,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceSecondary = onSurface.copy(alpha = 0.80f),
        onSurfaceVariantSummary = onSurface.copy(alpha = 0.62f),
        onSurfaceVariantActions = onSurface.copy(alpha = 0.48f),
        disabledOnSurface = disabledForeground,
        surfaceContainer = surfaceContainer,
        onSurfaceContainer = onSurface,
        onSurfaceContainerVariant = onSurfaceVariant,
        surfaceContainerHigh = surfaceContainerHigh,
        onSurfaceContainerHigh = onSurfaceVariant,
        surfaceContainerHighest = surfaceContainerHighest,
        onSurfaceContainerHighest = onSurface,
        outline = if (isDark) Color(0xFF3F3F46) else Color(0xFFD4D4D8),
        dividerLine = if (isDark) Color(0xFF27272A) else Color(0xFFE4E4E7),
        windowDimming = Color.Black.copy(alpha = if (isDark) 0.60f else 0.30f),
        sliderKeyPoint = primary,
        sliderKeyPointForeground = onSurfaceVariant,
        sliderBackground = sliderBackground,
    )
}

private fun opaqueCompositeOver(fg: Color, bg: Color): Color {
    val fa = fg.alpha
    val ba = bg.alpha
    val outA = fa + ba * (1f - fa)
    if (outA == 0f) return Color.Black
    val r = (fg.red * fa + bg.red * ba * (1f - fa)) / outA
    val g = (fg.green * fa + bg.green * ba * (1f - fa)) / outA
    val b = (fg.blue * fa + bg.blue * ba * (1f - fa)) / outA
    return Color(r, g, b, 1f)
}

/** Full-capsule corner radius used for pill buttons across the app. */
val PillCornerRadius = 999.dp

/**
 * Full-capsule [TextButton] with a press-bounce animation applied outside miuix's
 * `squircleSurface`, so the entire pill (background + label) shrinks and rebounds cleanly
 * even on quick taps.
 */
@Composable
fun ActionTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: TextButtonColors = ButtonDefaults.textButtonColors(),
    insideMargin: PaddingValues = ButtonDefaults.InsideMargin,
    textStyle: TextStyle? = null,
    cornerRadius: Dp = PillCornerRadius,
    sinkAmount: Float = 0.91f,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = remember { Animatable(1f) }
    var buttonWidthPx by remember { mutableStateOf(0) }
    var buttonHeightPx by remember { mutableStateOf(0) }

    LaunchedEffect(interactionSource, sinkAmount) {
        var animJob: Job? = null
        var pressDownAtMs = 0L
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressDownAtMs = SystemClock.uptimeMillis()
                    animJob?.cancel()
                    animJob = launch {
                        scale.animateTo(
                            targetValue = sinkAmount,
                            animationSpec = tween(durationMillis = 70, easing = FastOutSlowInEasing),
                        )
                    }
                }
                is PressInteraction.Release -> {
                    val prevJob = animJob
                    val elapsed = SystemClock.uptimeMillis() - pressDownAtMs
                    animJob = launch {
                        if (elapsed < 75L) prevJob?.join()
                        scale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.56f, stiffness = 520f),
                        )
                    }
                }
                is PressInteraction.Cancel -> {
                    animJob?.cancel()
                    animJob = launch {
                        scale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 600f),
                        )
                    }
                }
            }
        }
    }

    val density = LocalDensity.current
    val maxSidePx = maxOf(buttonWidthPx, buttonHeightPx)
    val refPx = with(density) { 220.dp.toPx() }
    val strength = if (maxSidePx <= 0) 1f else (2f / (1f + maxOf(1f, maxSidePx / refPx))).coerceAtLeast(0.75f)

    Box(
        modifier = modifier
            .onSizeChanged {
                buttonWidthPx = it.width
                buttonHeightPx = it.height
            }
            .graphicsLayer {
                val s = 1f + (scale.value - 1f) * strength
                scaleX = s
                scaleY = s
            },
        propagateMinConstraints = true,
    ) {
        TextButton(
            text = text,
            onClick = onClick,
            enabled = enabled,
            cornerRadius = cornerRadius,
            colors = colors,
            insideMargin = insideMargin,
            textStyle = textStyle,
            interactionSource = interactionSource,
            indication = LocalIndication.current,
        )
    }
}

@Composable
internal fun ValueSliderWithSteps(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    step: Float = 0.01f,
) {
    val haptic = LocalHapticFeedback.current
    val canDecrease = value > valueRange.start + step * 0.5f
    val canIncrease = value < valueRange.endInclusive - step * 0.5f

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Slider(
            value = value,
            valueRange = valueRange,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
        )
        SliderStepButton(
            symbol = MiuixIcons.Symbol.ChevronBackward,
            contentDescription = stringResource(R.string.action_decrease),
            enabled = canDecrease,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val next = ((value / step).roundToInt() - 1) * step
                onValueChange(next.coerceIn(valueRange.start, valueRange.endInclusive))
            },
        )
        SliderStepButton(
            symbol = MiuixIcons.Symbol.ChevronForward,
            contentDescription = stringResource(R.string.action_increase),
            enabled = canIncrease,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val next = ((value / step).roundToInt() + 1) * step
                onValueChange(next.coerceIn(valueRange.start, valueRange.endInclusive))
            },
        )
    }
}

@Composable
private fun SliderStepButton(
    symbol: VariableSymbol,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(SliderDefaults.MinHeight)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.secondaryVariant)
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol, weight = SymbolWeights.Demibold),
            contentDescription = contentDescription,
            tint = MiuixTheme.colorScheme.onSecondaryVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
internal fun WeightedGlassDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    backdrop: Backdrop?,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    summary: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    sizing: GlassPopupSizing = GlassPopupSizing(),
    visuals: GlassPopupVisuals = GlassPopupDefaults.visuals(),
) {
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf<Rect?>(null) }
    val actualEnabled = enabled && items.isNotEmpty()
    val hapticFeedback = LocalHapticFeedback.current
    val actionColor = if (actualEnabled) {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    } else {
        MiuixTheme.colorScheme.disabledOnSecondaryVariant
    }

    LaunchedEffect(expanded) {
        if (!expanded && mounted.value) {
            delay(320)
            if (!expanded) mounted.value = false
        }
    }
    LaunchedEffect(actualEnabled) {
        if (!actualEnabled) expanded = false
    }

    BasicComponent(
        modifier = modifier,
        title = title,
        summary = summary,
        startAction = startAction,
        endActions = {
            Row(
                modifier = Modifier.onGloballyPositioned { coords ->
                    anchorBounds = coords.boundsInWindow()
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val value = items.getOrNull(selectedIndex)
                if (!value.isNullOrEmpty()) {
                    Text(
                        text = value,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .weight(1f, fill = false),
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = actionColor,
                        textAlign = TextAlign.End,
                    )
                }
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ExpandMore2, weight = SymbolWeights.Demibold),
                    contentDescription = null,
                    tint = actionColor,
                    modifier = Modifier.size(16.dp),
                )
            }
        },
        insideMargin = insideMargin,
        onClick = {
            val next = !expanded
            expanded = next
            if (next) {
                mounted.value = true
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
            }
        },
        role = Role.DropdownList,
        holdDownState = mounted.value,
        enabled = actualEnabled,
    )

    if (!mounted.value) return

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = true,
    ) {
        val bounds = anchorBounds
        val show = expanded && actualEnabled
        if (show && bounds == null) return@PopupLayout
        Box(modifier = Modifier.fillMaxSize()) {
            GlassDropdownPopup(
                show = show,
                onDismissRequest = { expanded = false },
                anchorBounds = bounds ?: Rect.Zero,
                backdrop = backdrop,
                sizing = sizing,
                visuals = visuals,
            ) {
                items.forEachIndexed { index, item ->
                    GlassPopupItem(
                        text = item,
                        selected = selectedIndex == index,
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                            expanded = false
                            onSelectedIndexChange(index)
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsHelpButton(
    title: String,
    summary: String,
    onShowHelp: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    symbol: VariableSymbol = MiuixIcons.Symbol.Help,
) {
    IconButton(
        onClick = { onShowHelp(title, summary) },
        modifier = modifier.size(28.dp),
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = title,
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun InfoOverlayDialog(
    title: String,
    summary: String,
    onDismiss: () -> Unit,
    backdrop: Backdrop?,
    show: Boolean = true,
    onDismissFinished: (() -> Unit)? = null,
    buttonText: String = stringResource(R.string.action_ok),
    summaryAlign: TextAlign = TextAlign.Start,
) {
    GlassDialog(
        show = show,
        backdrop = backdrop,
        title = title,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
        content = {
            Column {
                if (summary.isNotEmpty()) {
                    Text(
                        text = summary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        textAlign = summaryAlign,
                    )
                }
                Row {
                    GlassDialogButton(
                        onClick = onDismiss,
                        cornerRadius = PillCornerRadius,
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                    ) {
                        Text(text = buttonText, style = MiuixTheme.textStyles.button)
                    }
                }
            }
        },
    )
}

@Composable
internal fun ConfirmOverlayDialog(
    title: String,
    summary: String,
    confirmText: String,
    cancelText: String = stringResource(R.string.action_cancel),
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    backdrop: Backdrop?,
    show: Boolean = true,
    onDismissFinished: (() -> Unit)? = null,
) {
    GlassDialog(
        show = show,
        backdrop = backdrop,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
        content = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassDialogButton(
                    onClick = onDismiss,
                    cornerRadius = PillCornerRadius,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = cancelText, style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = onConfirm,
                    cornerRadius = PillCornerRadius,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(text = confirmText, style = MiuixTheme.textStyles.button)
                }
            }
        },
    )
}

/**
 * Harmonized 4-tier typographic scale (19 / 15 / 13 / 11 sp) tuned for elevated
 * system font scales and heavy font weights.
 */
fun tipsyMuseTextStyles(): TextStyles {
    val base = defaultTextStyles()
    return base.copy(
        title3 = base.title3.copy(fontSize = 19.sp),
        subtitle = base.subtitle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        main = base.main.copy(fontSize = 15.sp),
        paragraph = base.paragraph.copy(fontSize = 15.sp),
        headline1 = base.headline1.copy(fontSize = 15.sp),
        headline2 = base.headline2.copy(fontSize = 15.sp),
        body1 = base.body1.copy(fontSize = 15.sp),
        button = base.button.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
        body2 = base.body2.copy(fontSize = 13.sp),
        footnote1 = base.footnote1.copy(fontSize = 13.sp),
        footnote2 = base.footnote2.copy(fontSize = 11.sp),
    )
}

fun ellipsizeMiddle(text: String, maxChars: Int = 24): String {
    if (text.length <= maxChars || maxChars < 10) return text
    val head = (maxChars - 1) * 5 / 9
    val tail = maxChars - 1 - head
    return "${text.take(head)}…${text.takeLast(tail)}"
}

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
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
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
                    style = MiuixTheme.textStyles.body2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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

fun formatNextTime(context: Context, nextAt: Long): String {
    if (nextAt <= 0L) return context.getString(R.string.rotation_none)
    val nowCal = Calendar.getInstance()
    val nextCal = Calendar.getInstance().apply { timeInMillis = nextAt }
    val sameDay = nowCal.get(Calendar.YEAR) == nextCal.get(Calendar.YEAR) &&
        nowCal.get(Calendar.DAY_OF_YEAR) == nextCal.get(Calendar.DAY_OF_YEAR)
    val pattern = if (sameDay) "HH:mm" else "MM/dd HH:mm"
    return SimpleDateFormat(pattern, Locale.US).format(Date(nextAt))
}

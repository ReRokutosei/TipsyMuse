package elfy.tipsy.muse.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.t8rin.embeddedpicker.domain.model.Media
import com.t8rin.embeddedpicker.domain.model.MediaDisplayOptions
import com.t8rin.embeddedpicker.domain.model.MediaGroup
import com.t8rin.embeddedpicker.domain.model.MediaGroupKey
import com.t8rin.embeddedpicker.domain.model.MediaGrouping
import com.t8rin.embeddedpicker.domain.model.MediaGroupingField
import com.t8rin.embeddedpicker.domain.model.MediaOrder
import com.t8rin.embeddedpicker.domain.model.MediaOrderField
import com.t8rin.embeddedpicker.domain.model.OrderType
import elfy.tipsy.muse.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val ColumnOptions = listOf(0, 2, 3, 4, 5, 6)

@Composable
internal fun MiuixGridColumnSheet(
    show: Boolean,
    backdrop: Backdrop?,
    currentColumns: Int,
    onSelectColumns: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = stringResource(R.string.picker_grid_columns),
        onDismissRequest = onDismiss
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ColumnOptions.forEach { option ->
                val selected = currentColumns == option
                val label = if (option == 0) {
                    stringResource(R.string.picker_columns_auto)
                } else {
                    stringResource(R.string.picker_columns_count, option)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(
                            if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else MiuixTheme.colorScheme.surfaceContainerHigh
                        )
                        .clickable {
                            onSelectColumns(option)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface
                    )
                    if (selected) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MiuixSortAndGroupSheet(
    show: Boolean,
    backdrop: Backdrop?,
    displayOptions: MediaDisplayOptions,
    onOrderChange: (MediaOrder) -> Unit,
    onGroupingChange: (MediaGrouping) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }

    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = stringResource(R.string.picker_sort_and_group),
        onDismissRequest = onDismiss
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SegmentedChoiceRow(
                items = listOf(0, 1),
                selected = activeTab,
                label = { idx ->
                    stringResource(if (idx == 0) R.string.picker_sort_by else R.string.picker_group_by)
                },
                onSelect = { activeTab = it }
            )

            if (activeTab == 0) {
                val order = displayOptions.order
                val sortFields = listOf(
                    MediaOrderField.DATE_MODIFIED to R.string.picker_order_modified,
                    MediaOrderField.DATE_TAKEN to R.string.picker_order_taken,
                    MediaOrderField.SIZE to R.string.picker_order_size,
                    MediaOrderField.LABEL to R.string.picker_order_label,
                    MediaOrderField.EXTENSION to R.string.picker_order_ext
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sortFields.forEach { (field, labelRes) ->
                        MiuixOptionChip(
                            label = stringResource(labelRes),
                            selected = order.field == field,
                            onClick = { onOrderChange(order.copy(field = field)) }
                        )
                    }
                }
                SegmentedChoiceRow(
                    items = listOf(OrderType.DESC, OrderType.ASC),
                    selected = order.orderType,
                    label = { type ->
                        stringResource(
                            if (type == OrderType.DESC) R.string.picker_order_desc else R.string.picker_order_asc
                        )
                    },
                    onSelect = { onOrderChange(order.copy(orderType = it)) }
                )
            } else {
                val grouping = displayOptions.grouping
                val groupFields = listOf(
                    MediaGroupingField.DAY to R.string.picker_group_day,
                    MediaGroupingField.MONTH to R.string.picker_group_month,
                    MediaGroupingField.YEAR to R.string.picker_group_year,
                    MediaGroupingField.MIME_TYPE to R.string.picker_group_mime,
                    MediaGroupingField.EXTENSION to R.string.picker_group_ext,
                    MediaGroupingField.ALL to R.string.picker_group_all
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groupFields.forEach { (field, labelRes) ->
                        MiuixOptionChip(
                            label = stringResource(labelRes),
                            selected = grouping.field == field,
                            onClick = { onGroupingChange(grouping.copy(field = field)) }
                        )
                    }
                }
                if (grouping.field != MediaGroupingField.ALL) {
                    SegmentedChoiceRow(
                        items = listOf(OrderType.DESC, OrderType.ASC),
                        selected = grouping.orderType,
                        label = { type ->
                            stringResource(
                                if (type == OrderType.DESC) R.string.picker_order_desc else R.string.picker_order_asc
                            )
                        },
                        onSelect = { onGroupingChange(grouping.copy(orderType = it)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MiuixTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(160)
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
        animationSpec = tween(160)
    )
    val borderColor = if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.45f) else Color.Transparent

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fgColor
        )
    }
}

internal fun Modifier.pinchToZoomGrid(
    currentColumns: Int,
    onColumnCountChange: (Int) -> Unit
): Modifier = composed {
    val latestColumns by rememberUpdatedState(currentColumns)
    val latestOnChange by rememberUpdatedState(onColumnCountChange)
    val haptics = LocalHapticFeedback.current

    pointerInput(Unit) {
        awaitPointerEventScope {
            var accumulatedZoom = 1f
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.count { it.pressed } >= 2) {
                    val zoom = event.calculateZoom()
                    if (zoom != 1f) {
                        accumulatedZoom *= zoom
                        if (accumulatedZoom > 1.24f) {
                            val next = (latestColumns - 1).coerceAtLeast(1)
                            if (next != latestColumns) {
                                latestOnChange(next)
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            accumulatedZoom = 1f
                        } else if (accumulatedZoom < 0.80f) {
                            val next = (latestColumns + 1).coerceAtMost(6)
                            if (next != latestColumns) {
                                latestOnChange(next)
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            accumulatedZoom = 1f
                        }
                        event.changes.forEach { it.consume() }
                    }
                } else {
                    accumulatedZoom = 1f
                }
            }
        }
    }
}

internal fun Modifier.dragSelectGrid(
    gridState: LazyGridState,
    mediaById: Map<Long, Media>,
    selectedIds: Set<Long>,
    onToggleSelect: (Media) -> Unit
): Modifier = composed {
    val latestMediaById by rememberUpdatedState(mediaById)
    val latestSelectedIds by rememberUpdatedState(selectedIds)
    val latestOnToggle by rememberUpdatedState(onToggleSelect)
    val haptics = LocalHapticFeedback.current

    pointerInput(gridState) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startChange = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                change.consume()
            } ?: return@awaitEachGesture

            val hitStart = findMediaIdAt(gridState, startChange.position)
            val targetSelectState = !(hitStart != null && hitStart in latestSelectedIds)
            val visited = HashSet<Long>()

            fun applyHit(mediaId: Long?) {
                if (mediaId == null || !visited.add(mediaId)) return
                val media = latestMediaById[mediaId] ?: return
                if ((mediaId in latestSelectedIds) != targetSelectState) {
                    latestOnToggle(media)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }

            applyHit(findMediaIdAt(gridState, down.position))
            applyHit(hitStart)

            val pointerId = startChange.id
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.count { it.pressed } >= 2) break
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!change.pressed) break
                change.consume()
                applyHit(findMediaIdAt(gridState, change.position))
            }
        }
    }
}

private fun findMediaIdAt(gridState: LazyGridState, position: Offset): Long? {
    val pxX = position.x.roundToInt()
    val pxY = position.y.roundToInt()
    val item = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
        info.key is Long &&
            pxX >= info.offset.x &&
            pxX <= info.offset.x + info.size.width &&
            pxY >= info.offset.y &&
            pxY <= info.offset.y + info.size.height
    }
    return item?.key as? Long
}

@Composable
internal fun BoxScope.MiuixFastScroller(
    state: LazyGridState,
    groups: List<MediaGroup>,
    bottomPadding: Dp,
    formatLabel: @Composable (MediaGroupKey) -> String
) {
    val density = LocalDensity.current
    val thumbHeight = 52.dp
    val thumbHeightPx = with(density) { thumbHeight.toPx() }
    val thumbTouchWidth = 24.dp

    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var targetItemIndex by remember { mutableIntStateOf(-1) }
    var isVisible by remember { mutableStateOf(false) }
    var labelHeightPx by remember { mutableIntStateOf(0) }

    val totalItems by remember(state) { derivedStateOf { state.layoutInfo.totalItemsCount } }
    val visibleItemsCount by remember(state) { derivedStateOf { state.layoutInfo.visibleItemsInfo.size } }
    val canScroll by remember(state) { derivedStateOf { state.canScrollForward || state.canScrollBackward } }
    val scrollFraction by remember(state) {
        derivedStateOf {
            val total = state.layoutInfo.totalItemsCount
            val visible = state.layoutInfo.visibleItemsInfo.size
            val maxIndex = (total - visible).coerceAtLeast(1)
            (state.firstVisibleItemIndex.toFloat() / maxIndex.toFloat()).coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(state) {
        var lastRequestedIndex = -1
        snapshotFlow { targetItemIndex to isDragging }
            .collect { (index, dragging) ->
                if (index < 0 && dragging) {
                    state.stopScroll()
                } else if (index >= 0 && index != lastRequestedIndex) {
                    state.requestScrollToItem(index)
                    lastRequestedIndex = index
                }
                if (!dragging) lastRequestedIndex = -1
            }
    }

    LaunchedEffect(state.isScrollInProgress, isDragging) {
        if (state.isScrollInProgress || isDragging) {
            isVisible = true
        } else {
            delay(900L)
            isVisible = false
        }
    }

    val showThumb = canScroll && (isVisible || isDragging)
    val thumbAlpha by animateFloatAsState(
        targetValue = if (showThumb) 1f else 0f,
        animationSpec = tween(160)
    )
    val activeFraction = if (isDragging) dragFraction else scrollFraction
    val usableTrack = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)
    val thumbOffsetY = (activeFraction * usableTrack).roundToInt()

    val currentUsableTrack by rememberUpdatedState(usableTrack)
    val currentActiveFraction by rememberUpdatedState(activeFraction)
    val currentTotalItems by rememberUpdatedState(totalItems)
    val currentVisibleItems by rememberUpdatedState(visibleItemsCount)

    val dragModifier = Modifier.pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            val gestureUsableTrack = currentUsableTrack
            if (gestureUsableTrack <= 0f) return@awaitEachGesture
            down.consume()

            val lastItemIndex = (currentTotalItems - 1).coerceAtLeast(0)
            val maxStartIndex = (currentTotalItems - currentVisibleItems).coerceAtLeast(0)
            val startFraction = currentActiveFraction.coerceIn(0f, 1f)
            var position = startFraction * gestureUsableTrack

            fun scrollToPosition() {
                val target = position.coerceIn(0f, gestureUsableTrack)
                val fraction = target / gestureUsableTrack
                dragFraction = fraction
                targetItemIndex = if (fraction >= 1f) {
                    lastItemIndex
                } else {
                    (fraction * maxStartIndex).roundToInt().coerceAtMost(lastItemIndex)
                }
            }

            try {
                targetItemIndex = -1
                dragFraction = startFraction
                isDragging = true
                drag(down.id) { change ->
                    position += change.positionChange().y
                    scrollToPosition()
                    change.consume()
                }
            } finally {
                isDragging = false
            }
        }
    }

    val itemIndexToKey = remember(groups) {
        buildList<MediaGroupKey> {
            groups.forEach { group ->
                if (group.key != MediaGroupKey.All) add(group.key)
                repeat(group.items.size) { add(group.key) }
            }
        }
    }
    val activeKey by remember(itemIndexToKey, state, activeFraction, isDragging) {
        derivedStateOf {
            if (itemIndexToKey.isEmpty()) {
                null
            } else if (isDragging) {
                val idx = (activeFraction * itemIndexToKey.lastIndex).roundToInt()
                    .coerceIn(0, itemIndexToKey.lastIndex)
                itemIndexToKey[idx]
            } else {
                val idx = state.firstVisibleItemIndex.coerceIn(0, itemIndexToKey.lastIndex)
                itemIndexToKey[idx]
            }
        }
    }

    if (!canScroll && !isDragging) return

    AnimatedVisibility(
        visible = isDragging && activeKey != null && activeKey != MediaGroupKey.All,
        enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.9f, transformOrigin = TransformOrigin(1f, 0.5f)),
        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.9f, transformOrigin = TransformOrigin(1f, 0.5f)),
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(end = 28.dp, top = 8.dp)
            .offset {
                val centerY = thumbOffsetY + thumbHeightPx / 2f
                IntOffset(0, (centerY - labelHeightPx / 2f).roundToInt().coerceAtLeast(0))
            }
            .onSizeChanged { labelHeightPx = it.height }
    ) {
        val key = activeKey
        if (key != null) {
            Text(
                text = formatLabel(key),
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSecondaryVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.secondaryVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }

    // Track only measures height; drag handling attaches strictly to the visible thumb.
    Box(
        modifier = Modifier
            .align(AbsoluteAlignment.TopRight)
            .fillMaxHeight()
            .padding(top = 8.dp, bottom = bottomPadding)
            .width(thumbTouchWidth)
            .onSizeChanged { trackHeightPx = it.height.toFloat() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(thumbHeight)
                .offset { IntOffset(0, thumbOffsetY) }
                .then(if (showThumb) dragModifier else Modifier)
        ) {
            Box(
                modifier = Modifier
                    .align(AbsoluteAlignment.CenterRight)
                    .padding(end = 4.dp)
                    .width(if (isDragging) 6.dp else 4.dp)
                    .fillMaxHeight()
                    .graphicsLayer { this.alpha = thumbAlpha }
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = if (isDragging) 0.95f else 0.72f))
            )
        }
    }
}

@Composable
internal fun MiuixImagePagerOverlay(
    mediaList: List<Media>,
    initialIndex: Int,
    selectedMedia: List<Media>,
    onToggleSelect: (Media) -> Unit,
    onDismiss: () -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, (mediaList.size - 1).coerceAtLeast(0)),
        pageCount = { mediaList.size }
    )
    var currentPageZoomed by remember { mutableStateOf(false) }
    var dismissDragOffsetY by remember { mutableFloatStateOf(0f) }

    val bgAlpha = (1f - (abs(dismissDragOffsetY) / 900f)).coerceIn(0.35f, 1f)
    val selectionMap = remember(selectedMedia) {
        buildMap(selectedMedia.size) {
            selectedMedia.forEachIndexed { idx, media -> put(media.id, idx) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = bgAlpha))
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !currentPageZoomed && dismissDragOffsetY == 0f,
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, dismissDragOffsetY.roundToInt()) }
                    .then(
                        if (!currentPageZoomed) {
                            Modifier.pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (abs(dismissDragOffsetY) > 220f) {
                                            onDismiss()
                                        } else {
                                            dismissDragOffsetY = 0f
                                        }
                                    },
                                    onDragCancel = { dismissDragOffsetY = 0f },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        dismissDragOffsetY += dragAmount
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
            ) { page ->
                val media = mediaList[page]
                MiuixZoomablePage(
                    media = media,
                    isActivePage = pagerState.currentPage == page,
                    onZoomChanged = { zoomed ->
                        if (pagerState.currentPage == page) {
                            currentPageZoomed = zoomed
                        }
                    }
                )
            }

            val currentMedia = mediaList.getOrNull(pagerState.currentPage)
            if (currentMedia != null) {
                val selectionIdx = selectionMap[currentMedia.id] ?: -1
                val isSelected = selectionIdx >= 0

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.65f),
                                1f to Color.Transparent
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = stringResource(R.string.picker_preview_close),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Text(
                        text = "${pagerState.currentPage + 1} / ${mediaList.size}",
                        color = Color.White,
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = FontWeight.SemiBold
                    )

                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MiuixTheme.colorScheme.primary
                                else Color.Black.copy(alpha = 0.35f)
                            )
                            .border(
                                1.5.dp,
                                if (isSelected) MiuixTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                                CircleShape
                            )
                            .clickable { onToggleSelect(currentMedia) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected && selectedMedia.size > 1) {
                            Text(
                                text = (selectionIdx + 1).toString(),
                                color = MiuixTheme.colorScheme.onPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else if (isSelected) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.72f)
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = currentMedia.displayName,
                            color = Color.White,
                            style = MiuixTheme.textStyles.body2,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildList {
                            if (currentMedia.fileExtension.isNotEmpty()) {
                                add(currentMedia.fileExtension.uppercase(Locale.ROOT))
                            }
                            if (currentMedia.size > 0L) add(currentMedia.humanFileSize)
                            if (currentMedia.width > 0 && currentMedia.height > 0) {
                                add("${currentMedia.width}×${currentMedia.height}")
                            }
                        }
                        if (meta.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = meta.joinToString("  "),
                                color = Color.White.copy(alpha = 0.8f),
                                style = MiuixTheme.textStyles.footnote2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val pillBg by animateColorAsState(
                        targetValue = if (isSelected) MiuixTheme.colorScheme.primary else Color.White.copy(alpha = 0.2f),
                        animationSpec = tween(160)
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(pillBg)
                            .clickable { onToggleSelect(currentMedia) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isSelected) R.string.picker_preview_selected else R.string.picker_preview_select
                            ),
                            color = if (isSelected) MiuixTheme.colorScheme.onPrimary else Color.White,
                            style = MiuixTheme.textStyles.body2,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixZoomablePage(
    media: Media,
    isActivePage: Boolean,
    onZoomChanged: (Boolean) -> Unit
) {
    val preview = rememberPreviewBitmap(media.uri)
    var scale by remember(media.id) { mutableFloatStateOf(1f) }
    var offset by remember(media.id) { mutableStateOf(Offset.Zero) }

    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    LaunchedEffect(isActivePage) {
        if (!isActivePage && scale != 1f) {
            scale = 1f
            offset = Offset.Zero
            currentOnZoomChanged(false)
        }
    }

    val transformableState = rememberTransformableState { _, zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 4f)
        scale = newScale
        offset = if (newScale > 1.02f) offset + panChange else Offset.Zero
        onZoomChanged(newScale > 1.02f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(media.id) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChanged(false)
                        } else {
                            scale = 2.5f
                            onZoomChanged(true)
                        }
                    }
                )
            }
            .transformable(
                state = transformableState,
                canPan = { scale > 1.02f }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (preview != null) {
            Image(
                bitmap = preview,
                contentDescription = media.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
        } else {
            CircularProgressIndicator()
        }
    }
}

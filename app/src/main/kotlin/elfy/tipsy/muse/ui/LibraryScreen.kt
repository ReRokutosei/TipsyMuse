package elfy.tipsy.muse.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import elfy.tipsy.muse.R
import elfy.tipsy.muse.model.FitMode
import elfy.tipsy.muse.model.LibraryLayoutMode
import elfy.tipsy.muse.model.WallRecipe
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LibraryScreen(
    walls: List<WallRecipe>,
    currentWallIds: Set<String>,
    layoutMode: LibraryLayoutMode,
    selectedIds: Set<String>,
    selectionMode: Boolean,
    phoneAspect: Float,
    importingText: String?,
    topPadding: PaddingValues,
    initialCarouselWallId: String? = null,
    initialCarouselPage: Int = 0,
    locateRequest: Pair<String, Int>? = null,
    onLocateHandled: (Int) -> Unit = {},
    onCarouselPositionChanged: (String?, Int) -> Unit = { _, _ -> },
    onScrolledChanged: (Boolean) -> Unit = {},
    onImportClick: () -> Unit,
    onOpenEditor: (WallRecipe) -> Unit,
    onToggleSelect: (String) -> Unit,
    onStartSelect: (String) -> Unit,
    onToggleEnabled: (WallRecipe) -> Unit,
) {
    if (walls.isEmpty()) {
        LaunchedEffect(Unit) { onScrolledChanged(false) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
                .padding(
                    top = topPadding.calculateTopPadding() + 8.dp,
                    bottom = topPadding.calculateBottomPadding() + 92.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!selectionMode) {
                LibraryHeaderCard(
                    walls = walls,
                    importingText = importingText,
                    onImportClick = onImportClick,
                )
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.library_empty_title),
                        style = MiuixTheme.textStyles.headline1,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.library_empty_hint),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        return
    }

    AnimatedContent(
        targetState = layoutMode,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
        label = "LibraryLayoutTransition",
    ) { mode ->
        when (mode) {
            LibraryLayoutMode.WATERFALL -> {
                WaterfallLibraryGrid(
                    walls = walls,
                    currentWallIds = currentWallIds,
                    selectedIds = selectedIds,
                    selectionMode = selectionMode,
                    importingText = importingText,
                    topPadding = topPadding,
                    locateRequest = locateRequest,
                    onLocateHandled = onLocateHandled,
                    onScrolledChanged = onScrolledChanged,
                    onImportClick = onImportClick,
                    onOpenEditor = onOpenEditor,
                    onToggleSelect = onToggleSelect,
                    onStartSelect = onStartSelect,
                    onToggleEnabled = onToggleEnabled,
                )
            }

            LibraryLayoutMode.CAROUSEL -> {
                LaunchedEffect(Unit) { onScrolledChanged(false) }
                CarouselLibraryDeck(
                    walls = walls,
                    currentWallIds = currentWallIds,
                    selectedIds = selectedIds,
                    selectionMode = selectionMode,
                    phoneAspect = phoneAspect,
                    importingText = importingText,
                    topPadding = topPadding,
                    initialWallId = initialCarouselWallId,
                    initialPage = initialCarouselPage,
                    locateRequest = locateRequest,
                    onLocateHandled = onLocateHandled,
                    onPositionChanged = onCarouselPositionChanged,
                    onImportClick = onImportClick,
                    onOpenEditor = onOpenEditor,
                    onToggleSelect = onToggleSelect,
                    onStartSelect = onStartSelect,
                    onToggleEnabled = onToggleEnabled,
                )
            }
        }
    }
}

@Composable
private fun LibraryHeaderCard(
    walls: List<WallRecipe>,
    importingText: String?,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = importingText ?: stringResource(
                    R.string.library_count,
                    walls.count { it.enabled },
                    walls.size,
                ),
                style = MiuixTheme.textStyles.headline1,
                fontWeight = FontWeight.Medium,
            )
            ActionTextButton(
                text = stringResource(
                    if (importingText != null) R.string.library_stop else R.string.library_import,
                ),
                cornerRadius = PillCornerRadius,
                colors = if (importingText != null) {
                    ButtonDefaults.textButtonColors()
                } else {
                    ButtonDefaults.textButtonColorsPrimary()
                },
                onClick = onImportClick,
            )
        }
    }
}

@Composable
private fun WaterfallLibraryGrid(
    walls: List<WallRecipe>,
    currentWallIds: Set<String>,
    selectedIds: Set<String>,
    selectionMode: Boolean,
    importingText: String?,
    topPadding: PaddingValues,
    locateRequest: Pair<String, Int>?,
    onLocateHandled: (Int) -> Unit,
    onScrolledChanged: (Boolean) -> Unit,
    onImportClick: () -> Unit,
    onOpenEditor: (WallRecipe) -> Unit,
    onToggleSelect: (String) -> Unit,
    onStartSelect: (String) -> Unit,
    onToggleEnabled: (WallRecipe) -> Unit,
) {
    val gridState = rememberLazyStaggeredGridState()
    val isScrolled by remember(gridState) { derivedStateOf { gridState.canScrollBackward } }
    var activePulse by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val pulseProgress = remember { Animatable(0f) }

    LaunchedEffect(isScrolled) { onScrolledChanged(isScrolled) }
    LaunchedEffect(locateRequest, walls, selectionMode) {
        val (targetId, token) = locateRequest ?: return@LaunchedEffect
        val wallIdx = walls.indexOfFirst { it.id == targetId }
        if (wallIdx >= 0) {
            val scrollIdx = if (selectionMode) wallIdx else wallIdx + 1
            gridState.animateScrollToItem(scrollIdx)
            activePulse = targetId to token
        }
        onLocateHandled(token)
    }
    LaunchedEffect(activePulse) {
        if (activePulse == null) return@LaunchedEffect
        pulseProgress.snapTo(0f)
        pulseProgress.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
        pulseProgress.snapTo(0f)
        activePulse = null
    }

    LazyVerticalStaggeredGrid(
        state = gridState,
        columns = StaggeredGridCells.Fixed(3),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        contentPadding = PaddingValues(
            top = topPadding.calculateTopPadding() + 8.dp,
            bottom = topPadding.calculateBottomPadding() + 92.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalItemSpacing = 8.dp,
    ) {
        if (!selectionMode) {
            item(span = StaggeredGridItemSpan.FullLine, key = "header") {
                LibraryHeaderCard(
                    walls = walls,
                    importingText = importingText,
                    onImportClick = onImportClick,
                )
            }
        }

        items(walls, key = { it.id }) { wall ->
            val isSelected = wall.id in selectedIds
            val isPulsing = activePulse?.first == wall.id
            val progress = if (isPulsing) pulseProgress.value else 0f
            WaterfallWallTile(
                wall = wall,
                isCurrent = wall.id in currentWallIds,
                selectionMode = selectionMode,
                isSelected = isSelected,
                locateProgress = progress,
                onClick = {
                    if (selectionMode) onToggleSelect(wall.id) else onOpenEditor(wall)
                },
                onLongClick = { onStartSelect(wall.id) },
                onToggleEnabled = { onToggleEnabled(wall) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WaterfallWallTile(
    wall: WallRecipe,
    isCurrent: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    locateProgress: Float = 0f,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleEnabled: () -> Unit,
) {
    // Use original image aspect ratio for an authentic staggered waterfall look.
    val aspect = if (wall.srcWidth > 0 && wall.srcHeight > 0) {
        (wall.srcWidth.toFloat() / wall.srcHeight.toFloat()).coerceIn(0.48f, 1.8f)
    } else {
        0.75f
    }
    val thumb = rememberFileBitmap(wall.originalPath, version = 0, maxEdge = 460)
    val cornerRadius = 12.dp
    val shape = RoundedCornerShape(cornerRadius)
    val liftAmount = if (locateProgress > 0f) sin(locateProgress * PI).toFloat().coerceIn(0f, 1f) else 0f
    val liftScale = 1f + 0.055f * liftAmount
    val borderMod = if (isSelected) {
        Modifier.border(2.5.dp, MiuixTheme.colorScheme.primary, shape)
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .zIndex(if (liftAmount > 0f) 1f else 0f)
            .graphicsLayer {
                scaleX = liftScale
                scaleY = liftScale
                shadowElevation = (18.dp * liftAmount).toPx()
                this.shape = shape
                clip = true
                ambientShadowColor = Color.Black.copy(alpha = 0.28f)
                spotShadowColor = Color.Black.copy(alpha = 0.34f)
            }
            .then(borderMod)
            .background(Color(wall.solidColorArgb))
            .alpha(if (wall.enabled || selectionMode) 1f else 0.45f)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb,
                contentDescription = wall.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Compact fit-mode badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(5.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.48f))
                .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
            Text(
                text = stringResource(
                    if (wall.fitMode == FitMode.PAD) R.string.badge_pad else R.string.badge_crop,
                ),
                fontSize = 9.sp,
                color = Color.White,
            )
        }

        // Top-right selection circle or quick enable dot
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MiuixTheme.colorScheme.primary
                        else Color.Black.copy(alpha = 0.40f),
                    )
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable { onToggleEnabled() }
                    .padding(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (wall.enabled) Color(0xFF34C759)
                            else Color.White.copy(alpha = 0.45f),
                        ),
                )
            }
        }

        if (!isSelected && locateProgress > 0f) {
            LocateShimmerOverlay(progress = locateProgress)
        }

        if (isCurrent && !selectionMode) {
            val badgeBg = lerpColor(
                MiuixTheme.colorScheme.primary.copy(alpha = 0.90f),
                MiuixTheme.colorScheme.onPrimary.copy(alpha = 0.96f),
                liftAmount,
            )
            val badgeFg = lerpColor(
                MiuixTheme.colorScheme.onPrimary,
                MiuixTheme.colorScheme.primary,
                liftAmount,
            )
            val badgeScale = 1f + 0.16f * liftAmount
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .fillMaxWidth(0.5f)
                    .graphicsLayer {
                        scaleX = badgeScale
                        scaleY = badgeScale
                    }
                    .clip(CircleShape)
                    .background(badgeBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.badge_current),
                    fontSize = 9.sp,
                    color = badgeFg,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun LocateShimmerOverlay(
    progress: Float,
) {
    val envelope = sin(progress * PI).toFloat().coerceIn(0f, 1f)
    val sweepCenter = lerp(-0.35f, 1.35f, progress)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        (sweepCenter - 0.30f).coerceIn(0f, 1f) to Color.Transparent,
                        sweepCenter.coerceIn(0f, 1f) to Color.White.copy(alpha = 0.34f * envelope),
                        (sweepCenter + 0.30f).coerceIn(0f, 1f) to Color.Transparent,
                        1f to Color.Transparent,
                    ),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                ),
            ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CarouselLibraryDeck(
    walls: List<WallRecipe>,
    currentWallIds: Set<String>,
    selectedIds: Set<String>,
    selectionMode: Boolean,
    phoneAspect: Float,
    importingText: String?,
    topPadding: PaddingValues,
    initialWallId: String?,
    initialPage: Int,
    locateRequest: Pair<String, Int>?,
    onLocateHandled: (Int) -> Unit,
    onPositionChanged: (String?, Int) -> Unit,
    onImportClick: () -> Unit,
    onOpenEditor: (WallRecipe) -> Unit,
    onToggleSelect: (String) -> Unit,
    onStartSelect: (String) -> Unit,
    onToggleEnabled: (WallRecipe) -> Unit,
) {
    val resolvedInitialPage = remember {
        val byId = if (initialWallId != null) walls.indexOfFirst { it.id == initialWallId } else -1
        val raw = if (byId >= 0) byId else initialPage
        raw.coerceIn(0, (walls.size - 1).coerceAtLeast(0))
    }
    val pagerState = rememberPagerState(
        initialPage = resolvedInitialPage,
        pageCount = { walls.size },
    )
    var activePulse by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val pulseProgress = remember { Animatable(0f) }

    LaunchedEffect(pagerState, walls) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val clamped = page.coerceIn(0, (walls.size - 1).coerceAtLeast(0))
            onPositionChanged(walls.getOrNull(clamped)?.id, clamped)
        }
    }
    LaunchedEffect(locateRequest, walls) {
        val (targetId, token) = locateRequest ?: return@LaunchedEffect
        val targetIdx = walls.indexOfFirst { it.id == targetId }
        if (targetIdx >= 0) {
            pagerState.animateScrollToPage(targetIdx)
            activePulse = targetId to token
        }
        onLocateHandled(token)
    }
    LaunchedEffect(activePulse) {
        if (activePulse == null) return@LaunchedEffect
        pulseProgress.snapTo(0f)
        pulseProgress.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
        pulseProgress.snapTo(0f)
        activePulse = null
    }
    val activeWall = walls.getOrNull(pagerState.currentPage.coerceIn(0, walls.lastIndex))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = topPadding.calculateTopPadding() + 8.dp,
                bottom = topPadding.calculateBottomPadding() + 84.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!selectionMode) {
            LibraryHeaderCard(
                walls = walls,
                importingText = importingText,
                onImportClick = onImportClick,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }

        // Horizontal stacked card deck sized from height first so rounded corners & badges never clip.
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 56.dp),
            pageSpacing = (-36).dp,
            beyondViewportPageCount = 2,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 8.dp),
        ) { page ->
            val wall = walls[page]
            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val absOffset = abs(pageOffset).coerceIn(0f, 2f)
            val scale = lerp(0.84f, 1f, 1f - absOffset.coerceIn(0f, 1f))
            val alpha = lerp(0.68f, 1f, 1f - absOffset.coerceIn(0f, 1f))
            val rotation = (-pageOffset * 3.5f).coerceIn(-6f, 6f)
            val translateX = -pageOffset * 18f
            val isSelected = wall.id in selectedIds
            val isCurrent = wall.id in currentWallIds
            val isPulsing = activePulse?.first == wall.id
            val locateProgress = if (isPulsing) pulseProgress.value else 0f
            val liftAmount = if (locateProgress > 0f) sin(locateProgress * PI).toFloat().coerceIn(0f, 1f) else 0f
            val effectiveScale = scale * (1f + 0.03f * liftAmount)

            val thumb = rememberFileBitmap(wall.renderedPath, wall.renderVersion, maxEdge = 960)
            val cornerRadius = 14.dp
            val shape = RoundedCornerShape(cornerRadius)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f - absOffset)
                    .graphicsLayer {
                        scaleX = effectiveScale
                        scaleY = effectiveScale
                        translationX = translateX
                        this.alpha = alpha
                        rotationZ = rotation
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight(0.92f)
                        .aspectRatio(phoneAspect, matchHeightConstraintsFirst = true)
                        .graphicsLayer {
                            shadowElevation = (20.dp * liftAmount).toPx()
                            this.shape = shape
                            clip = true
                            ambientShadowColor = Color.Black.copy(alpha = 0.28f)
                            spotShadowColor = Color.Black.copy(alpha = 0.34f)
                        }
                        .then(
                            if (isSelected) {
                                Modifier.border(2.5.dp, MiuixTheme.colorScheme.primary, shape)
                            } else {
                                Modifier.border(
                                    1.2.dp,
                                    MiuixTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                                    shape,
                                )
                            },
                        )
                        .background(Color(wall.solidColorArgb))
                        .combinedClickable(
                            onClick = {
                                if (selectionMode) onToggleSelect(wall.id) else onOpenEditor(wall)
                            },
                            onLongClick = { onStartSelect(wall.id) },
                        ),
                ) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb,
                            contentDescription = wall.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (wall.enabled || selectionMode) 1f else 0.45f),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.48f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (wall.fitMode == FitMode.PAD) R.string.badge_pad else R.string.badge_crop,
                            ),
                            style = MiuixTheme.textStyles.footnote2,
                            color = Color.White,
                        )
                    }

                    if (selectionMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MiuixTheme.colorScheme.primary
                                    else Color.Black.copy(alpha = 0.40f),
                                )
                                .border(1.5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }

                    if (!isSelected && locateProgress > 0f) {
                        LocateShimmerOverlay(progress = locateProgress)
                    }

                    if (isCurrent && !selectionMode) {
                        val badgeBg = lerpColor(
                            MiuixTheme.colorScheme.primary.copy(alpha = 0.90f),
                            MiuixTheme.colorScheme.onPrimary.copy(alpha = 0.96f),
                            liftAmount,
                        )
                        val badgeFg = lerpColor(
                            MiuixTheme.colorScheme.onPrimary,
                            MiuixTheme.colorScheme.primary,
                            liftAmount,
                        )
                        val badgeScale = 1f + 0.14f * liftAmount
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp)
                                .fillMaxWidth(0.38f)
                                .graphicsLayer {
                                    scaleX = badgeScale
                                    scaleY = badgeScale
                                }
                                .clip(CircleShape)
                                .background(badgeBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.badge_current),
                                style = MiuixTheme.textStyles.footnote2,
                                color = badgeFg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        if (activeWall != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = activeWall.displayName,
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${activeWall.srcWidth}×${activeWall.srcHeight}  ${pagerState.currentPage + 1}/${walls.size}",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (activeWall.enabled) Color(0xFF34C759).copy(alpha = 0.16f)
                                else MiuixTheme.colorScheme.surfaceContainerHigh,
                            )
                            .clickable { onToggleEnabled(activeWall) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (activeWall.enabled) Color(0xFF34C759)
                                    else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.5f),
                                ),
                        )
                        Text(
                            text = stringResource(
                                if (activeWall.enabled) R.string.library_enabled else R.string.library_paused,
                            ),
                            style = MiuixTheme.textStyles.footnote2,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

package elfy.tipsy.muse.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.t8rin.embeddedpicker.data.AndroidMediaRetriever
import com.t8rin.embeddedpicker.domain.model.Album
import com.t8rin.embeddedpicker.domain.model.AllowedMedia
import com.t8rin.embeddedpicker.domain.model.Media
import com.t8rin.embeddedpicker.domain.model.MediaDisplayOptions
import com.t8rin.embeddedpicker.domain.model.MediaGroup
import com.t8rin.embeddedpicker.domain.model.MediaGroupKey
import com.t8rin.embeddedpicker.domain.model.MediaGroupingUtils
import com.t8rin.embeddedpicker.permissions.MediaAccessLevel
import com.t8rin.embeddedpicker.permissions.MediaAccessPermissions
import elfy.tipsy.muse.R
import elfy.tipsy.muse.engine.ImageStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.PageDown
import top.yukonga.miuix.kmp.icon.symbol.PageUp
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.floor

private val GridGap = 1.dp
private val AdaptiveMinCell = 100.dp

@Composable
fun EmbeddedMediaPickerScreen(
    maxSelection: Int = 50,
    onConfirm: (List<Uri>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val retriever = remember { AndroidMediaRetriever(context.applicationContext) }

    var accessLevel by remember { mutableStateOf(MediaAccessPermissions.accessLevel(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        accessLevel = MediaAccessPermissions.accessLevel(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        accessLevel = MediaAccessPermissions.accessLevel(context)
    }

    var albums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var mediaList by remember { mutableStateOf<List<Media>>(emptyList()) }
    var groupedMedia by remember { mutableStateOf<List<MediaGroup>>(emptyList()) }
    var selectedMedia by remember { mutableStateOf<List<Media>>(emptyList()) }
    var selectedAlbumId by rememberSaveable { mutableLongStateOf(Album.ALL_ID) }
    var isLoading by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var displayOptions by remember { mutableStateOf(MediaDisplayOptions()) }
    var columnCount by rememberSaveable { mutableIntStateOf(0) } // 0 = adaptive min 100.dp
    var showColumnSheet by remember { mutableStateOf(false) }
    var showSortGroupSheet by remember { mutableStateOf(false) }
    var previewMedia by remember { mutableStateOf<Media?>(null) }

    var isSearching by rememberSaveable { mutableStateOf(false) }
    val searchState = rememberTextFieldState()
    var searchKeyword by rememberSaveable { mutableStateOf("") }
    var refreshTick by remember { mutableIntStateOf(0) }
    var mediaJob by remember { mutableStateOf<Job?>(null) }

    val maxReachedMsg = stringResource(R.string.picker_max_reached, maxSelection)
    val gridState = rememberLazyGridState()
    val backdrop = rememberLayerBackdrop()
    val isGridScrolled by remember(gridState) { derivedStateOf { gridState.canScrollBackward } }
    val flatMedia = remember(groupedMedia) { groupedMedia.flatMap { it.items } }

    LaunchedEffect(searchState) {
        snapshotFlow { searchState.text.toString() }.collectLatest { text ->
            searchKeyword = text
        }
    }

    LaunchedEffect(accessLevel.isGranted) {
        if (!accessLevel.isGranted) {
            permissionLauncher.launch(MediaAccessPermissions.permissionsForRequest())
        }
    }

    LaunchedEffect(accessLevel.isGranted, retriever) {
        if (!accessLevel.isGranted) return@LaunchedEffect
        retriever.observeMediaChanges().collect {
            refreshTick++
        }
    }

    LaunchedEffect(accessLevel.isGranted, refreshTick) {
        if (!accessLevel.isGranted) return@LaunchedEffect
        try {
            val allowed = AllowedMedia.Photos(mimeTypes = ImageStore.STATIC_IMAGE_MIME_TYPES)
            retriever.getAlbums(allowed).collect { loaded ->
                albums = loaded
                if (selectedAlbumId != Album.ALL_ID && loaded.none { it.id == selectedAlbumId }) {
                    selectedAlbumId = Album.ALL_ID
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep existing album chips visible on transient query errors.
        }
    }

    LaunchedEffect(accessLevel.isGranted, selectedAlbumId, refreshTick) {
        if (!accessLevel.isGranted) return@LaunchedEffect
        mediaJob?.cancel()
        mediaJob = scope.launch {
            if (mediaList.isEmpty()) isLoading = true else isRefreshing = true
            loadError = null
            try {
                val allowed = AllowedMedia.Photos(mimeTypes = ImageStore.STATIC_IMAGE_MIME_TYPES)
                retriever.getMedia(selectedAlbumId, allowed).collect { loaded ->
                    mediaList = loaded
                    isLoading = false
                    isRefreshing = false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                isLoading = false
                isRefreshing = false
                loadError = e.message
            }
        }
    }

    LaunchedEffect(mediaList, searchKeyword, displayOptions) {
        groupedMedia = withContext(Dispatchers.Default) {
            MediaGroupingUtils.filterSortAndGroup(
                media = mediaList,
                searchKeyword = searchKeyword,
                displayOptions = displayOptions
            )
        }
    }

    BackHandler(enabled = true) {
        when {
            previewMedia != null -> previewMedia = null
            showSortGroupSheet -> showSortGroupSheet = false
            showColumnSheet -> showColumnSheet = false
            isSearching -> {
                searchState.clearText()
                searchKeyword = ""
                isSearching = false
            }
            selectedMedia.isNotEmpty() -> {
                selectedMedia = emptyList()
            }
            else -> onDismiss()
        }
    }

    val toggleMedia: (Media) -> Unit = { media ->
        val exists = selectedMedia.any { it.id == media.id }
        selectedMedia = when {
            exists -> selectedMedia.filterNot { it.id == media.id }
            selectedMedia.size >= maxSelection -> {
                Toast.makeText(context, maxReachedMsg, Toast.LENGTH_SHORT).show()
                selectedMedia
            }
            else -> selectedMedia + media
        }
    }

    val toggleGroup: (List<Media>) -> Unit = { items ->
        val currentIds = selectedMedia.asSequence().map { it.id }.toHashSet()
        val allSelected = items.isNotEmpty() && items.all { it.id in currentIds }
        selectedMedia = if (allSelected) {
            val removeIds = items.asSequence().map { it.id }.toHashSet()
            selectedMedia.filterNot { it.id in removeIds }
        } else {
            val remaining = items.filter { it.id !in currentIds }
            val slots = (maxSelection - selectedMedia.size).coerceAtLeast(0)
            if (slots < remaining.size) {
                Toast.makeText(context, maxReachedMsg, Toast.LENGTH_SHORT).show()
            }
            selectedMedia + remaining.take(slots)
        }
    }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = stringResource(R.string.picker_title),
                expandable = false,
                progressiveBlur = true,
                backdrop = backdrop,
                isContentScrolled = isGridScrolled,
                navigationIcon = {
                    GlassIconButton(onClick = onDismiss) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = stringResource(R.string.action_back),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                actions = {
                    if (accessLevel.isGranted) {
                        GlassIconButton(onClick = { showColumnSheet = true }) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.GridView),
                                contentDescription = stringResource(R.string.picker_grid_columns),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (!accessLevel.isGranted) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .background(MiuixTheme.colorScheme.surface)
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.picker_no_permission),
                    style = MiuixTheme.textStyles.headline1,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                ActionTextButton(
                    text = stringResource(R.string.picker_grant),
                    cornerRadius = PillCornerRadius,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = { permissionLauncher.launch(MediaAccessPermissions.permissionsForRequest()) }
                )
            }
            return@Scaffold
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .background(MiuixTheme.colorScheme.surface)
                    .padding(top = padding.calculateTopPadding())
            ) {
                AnimatedVisibility(
                    visible = albums.size > 1,
                    enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(200)) + fadeOut(tween(160))
                ) {
                    MiuixAlbumRow(
                        albums = albums,
                        selectedAlbumId = selectedAlbumId,
                        onSelectAlbum = { id -> selectedAlbumId = id }
                    )
                }

                AnimatedVisibility(
                    visible = accessLevel == MediaAccessLevel.PARTIAL,
                    enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MiuixTheme.colorScheme.secondaryVariant.copy(alpha = 0.85f))
                            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.picker_partial_banner),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSecondaryVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        ActionTextButton(
                            text = stringResource(R.string.picker_add_more),
                            cornerRadius = PillCornerRadius,
                            textStyle = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                            onClick = { permissionLauncher.launch(MediaAccessPermissions.permissionsForRequest()) }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isRefreshing,
                    enter = expandVertically(tween(160)) + fadeIn(tween(160)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(160))
                ) {
                    LinearProgressIndicator(
                        progress = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MiuixTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when {
                        isLoading && mediaList.isEmpty() -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }

                        searchKeyword.isBlank() && mediaList.isEmpty() && !isRefreshing -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = loadError ?: stringResource(R.string.picker_empty),
                                    style = MiuixTheme.textStyles.body1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                                Spacer(Modifier.height(12.dp))
                                ActionTextButton(
                                    text = stringResource(R.string.picker_retry),
                                    cornerRadius = PillCornerRadius,
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                    onClick = { refreshTick++ }
                                )
                            }
                        }

                        searchKeyword.isNotBlank() && groupedMedia.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .imePadding(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.picker_search_empty),
                                    style = MiuixTheme.textStyles.body1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                            }
                        }

                        else -> {
                            MiuixMediaGrid(
                                groups = groupedMedia,
                                flatMedia = flatMedia,
                                selectedMedia = selectedMedia,
                                columnCount = columnCount,
                                gridState = gridState,
                                bottomPadding = padding.calculateBottomPadding() + 96.dp,
                                onColumnCountChange = { columnCount = it },
                                onMediaClick = toggleMedia,
                                onMediaLongClick = { previewMedia = it },
                                onToggleGroup = toggleGroup
                            )

                            MiuixFastScroller(
                                state = gridState,
                                groups = groupedMedia,
                                bottomPadding = padding.calculateBottomPadding() + 96.dp,
                                formatLabel = { key -> formatGroupLabel(key) }
                            )
                        }
                    }
                }
            }

            // Floating glass controls live outside layerBackdrop to avoid self-sampling.
            androidx.compose.animation.AnimatedVisibility(
                visible = selectedMedia.isNotEmpty() && !isSearching,
                enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.9f, animationSpec = tween(200)),
                exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.9f, animationSpec = tween(160)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 16.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassIconButton(
                        onClick = { selectedMedia = emptyList() },
                        backdrop = backdrop,
                        size = 42.dp
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                            contentDescription = stringResource(R.string.picker_clear),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.primary)
                                .clickable {
                                    onConfirm(selectedMedia.map { it.uri.toUri() })
                                }
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.picker_pick),
                                color = MiuixTheme.colorScheme.onPrimary,
                                style = MiuixTheme.textStyles.button,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.error)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = selectedMedia.size.toString(),
                                color = Color.White,
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = TextUnit.Unspecified,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Bottom-left glass Search + Sort/Group pill (expands cleanly without overlapping Pick)
            AnimatedContent(
                targetState = isSearching,
                contentAlignment = Alignment.BottomStart,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) { searching ->
                if (searching) {
                    TextField(
                        state = searchState,
                        label = stringResource(R.string.picker_search),
                        useLabelAsPlaceholder = true,
                        cornerRadius = 24.dp,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        leadingIcon = {
                            IconButton(onClick = {
                                searchState.clearText()
                                searchKeyword = ""
                                isSearching = false
                            }) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                                    contentDescription = stringResource(R.string.action_cancel),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        trailingIcon = if (searchKeyword.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchState.clearText() }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                        contentDescription = stringResource(R.string.picker_clear),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    GlassFloatingToolbar(
                        backdrop = backdrop,
                        cornerRadius = 23.dp,
                        outSidePadding = PaddingValues(0.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 42.dp, height = 42.dp)
                                    .clip(CircleShape)
                                    .clickable { isSearching = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                                    contentDescription = stringResource(R.string.picker_search),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 42.dp, height = 42.dp)
                                    .clip(CircleShape)
                                    .clickable { showSortGroupSheet = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Filter),
                                    contentDescription = stringResource(R.string.picker_sort_and_group),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // GlassBottomSheet must live inside Scaffold so it binds to MiuixPopupHost.
        MiuixGridColumnSheet(
            show = showColumnSheet,
            backdrop = backdrop,
            currentColumns = columnCount,
            onSelectColumns = { columnCount = it },
            onDismiss = { showColumnSheet = false }
        )

        MiuixSortAndGroupSheet(
            show = showSortGroupSheet,
            backdrop = backdrop,
            displayOptions = displayOptions,
            onOrderChange = { displayOptions = displayOptions.copy(order = it) },
            onGroupingChange = { displayOptions = displayOptions.copy(grouping = it) },
            onDismiss = { showSortGroupSheet = false }
        )
    }

    val currentPreview = previewMedia
    if (currentPreview != null && flatMedia.isNotEmpty()) {
        val initialIndex = remember(currentPreview, flatMedia) {
            flatMedia.indexOfFirst { it.id == currentPreview.id }.coerceAtLeast(0)
        }
        MiuixImagePagerOverlay(
            mediaList = flatMedia,
            initialIndex = initialIndex,
            selectedMedia = selectedMedia,
            onToggleSelect = toggleMedia,
            onDismiss = { previewMedia = null }
        )
    }
}

@Composable
private fun MiuixAlbumRow(
    albums: List<Album>,
    selectedAlbumId: Long,
    onSelectAlbum: (Long) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val displayAlbums = remember(albums) {
        if (albums.any { it.id == Album.ALL_ID }) {
            albums
        } else {
            listOf(
                Album(
                    id = Album.ALL_ID,
                    label = "",
                    uri = "",
                    pathToThumbnail = "",
                    relativePath = "",
                    timestamp = 0L,
                    count = 0L
                )
            ) + albums
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surfaceContainer),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LazyRow(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(displayAlbums, key = { it.id }) { album ->
                MiuixAlbumChip(
                    album = album,
                    isSelected = album.id == selectedAlbumId,
                    expanded = expanded,
                    onClick = {
                        val next = if (album.id == selectedAlbumId && album.id != Album.ALL_ID) {
                            Album.ALL_ID
                        } else {
                            album.id
                        }
                        onSelectAlbum(next)
                    }
                )
            }
        }
        IconButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.padding(end = 4.dp)
        ) {
            AnimatedContent(
                targetState = expanded,
                transitionSpec = {
                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.85f)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.85f))
                }
            ) { isExpanded ->
                Icon(
                    painter = rememberSymbolPainter(
                        if (isExpanded) MiuixIcons.Symbol.PageUp else MiuixIcons.Symbol.PageDown
                    ),
                    contentDescription = stringResource(
                        if (isExpanded) R.string.picker_collapse_albums else R.string.picker_expand_albums
                    ),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MiuixAlbumChip(
    album: Album,
    isSelected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    var titleWidthPx by remember { mutableIntStateOf(0) }
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) {
            MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MiuixTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(180)
    )
    val fgColor by animateColorAsState(
        targetValue = if (isSelected) {
            MiuixTheme.colorScheme.primary
        } else {
            MiuixTheme.colorScheme.onSurface
        },
        animationSpec = tween(180)
    )

    val isAll = album.id == Album.ALL_ID
    val title = if (isAll) stringResource(R.string.picker_all) else album.label
    val thumbWidth = with(density) { titleWidthPx.toDp() }.coerceAtLeast(100.dp)
    val thumbPx = remember(thumbWidth, density) {
        with(density) { thumbWidth.roundToPx() }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .animateContentSize(tween(240), alignment = Alignment.Center)
            .then(if (isAll && expanded) Modifier.height(144.dp) else Modifier)
            .padding(horizontal = 12.dp, vertical = if (expanded) 10.dp else 7.dp)
    ) {
        Text(
            text = title,
            color = fgColor,
            style = MiuixTheme.textStyles.body2,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.onSizeChanged { titleWidthPx = it.width }
        )

        AnimatedVisibility(
            visible = expanded && !isAll && album.uri.isNotEmpty(),
            enter = fadeIn(tween(200)) + expandVertically(tween(240)),
            exit = fadeOut(tween(160)) + shrinkVertically(tween(200))
        ) {
            val cover = rememberMediaThumbnail(album.uri, album.timestamp, thumbPx)
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .height(100.dp)
                    .width(thumbWidth)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (cover != null) {
                    Image(
                        bitmap = cover,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.56f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = album.count.toString(),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixMediaGrid(
    groups: List<MediaGroup>,
    flatMedia: List<Media>,
    selectedMedia: List<Media>,
    columnCount: Int,
    gridState: LazyGridState,
    bottomPadding: Dp,
    onColumnCountChange: (Int) -> Unit,
    onMediaClick: (Media) -> Unit,
    onMediaLongClick: (Media) -> Unit,
    onToggleGroup: (List<Media>) -> Unit
) {
    val selectionMap = remember(selectedMedia) {
        buildMap(selectedMedia.size) {
            selectedMedia.forEachIndexed { idx, media -> put(media.id, idx) }
        }
    }
    val selectedIds = remember(selectionMap) { selectionMap.keys }
    val mediaById = remember(flatMedia) { flatMedia.associateBy { it.id } }
    val showNumber = selectedMedia.size > 1

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val resolvedColumns = remember(maxWidth, columnCount) {
            if (columnCount <= 0) {
                floor((maxWidth + GridGap) / (AdaptiveMinCell + GridGap))
                    .toInt()
                    .coerceIn(2, 6)
            } else {
                columnCount.coerceIn(1, 6)
            }
        }
        val cellSize = remember(maxWidth, resolvedColumns) {
            ((maxWidth - GridGap * (resolvedColumns - 1)) / resolvedColumns).coerceAtLeast(1.dp)
        }
        val thumbSizePx = remember(cellSize, density) {
            with(density) { (cellSize * 1.3f).roundToPx() }
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(resolvedColumns),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
            verticalArrangement = Arrangement.spacedBy(GridGap),
            contentPadding = PaddingValues(bottom = bottomPadding),
            modifier = Modifier
                .fillMaxSize()
                .pinchToZoomGrid(
                    currentColumns = resolvedColumns,
                    onColumnCountChange = onColumnCountChange
                )
                .dragSelectGrid(
                    gridState = gridState,
                    mediaById = mediaById,
                    selectedIds = selectedIds,
                    onToggleSelect = onMediaClick
                )
        ) {
            groups.forEach { group ->
                if (group.key != MediaGroupKey.All) {
                    item(
                        key = "header_${group.key.hashCode()}",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "header"
                    ) {
                        val label = formatGroupLabel(group.key)
                        val allSelected = group.items.isNotEmpty() && group.items.all { it.id in selectionMap }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MiuixTheme.textStyles.body2,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { onToggleGroup(group.items) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { onToggleGroup(group.items) },
                                contentAlignment = Alignment.Center
                            ) {
                                MiuixCheckCircle(
                                    isChecked = allSelected,
                                    selectionIndex = -1,
                                    size = 22.dp,
                                    darkBorderOnUnchecked = true
                                )
                            }
                        }
                    }
                }

                items(
                    items = group.items,
                    key = { it.id },
                    contentType = { "media" }
                ) { media ->
                    val index = selectionMap[media.id] ?: -1
                    MiuixMediaCell(
                        media = media,
                        cellSize = cellSize,
                        thumbSizePx = thumbSizePx,
                        isSelected = index >= 0,
                        selectionIndex = if (showNumber) index else -1,
                        onClick = { onMediaClick(media) },
                        onLongClick = { onMediaLongClick(media) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MiuixMediaCell(
    media: Media,
    cellSize: Dp,
    thumbSizePx: Int,
    isSelected: Boolean,
    selectionIndex: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val thumb = rememberMediaThumbnail(media.uri, media.dateModified, thumbSizePx)
    val maxInset = minOf(10.dp, cellSize / 8f)
    val inset by animateDpAsState(if (isSelected) maxInset else 0.dp, tween(150))
    val corner by animateDpAsState(if (isSelected) 12.dp else 4.dp, tween(150))
    val borderWidth by animateDpAsState(if (isSelected) 2.dp else 0.dp, tween(150))
    val badgeScale by animateFloatAsState(if (isSelected) 0.55f else 1f, tween(150))
    val shadow = remember {
        Shadow(color = Color.Black.copy(alpha = 0.72f), offset = Offset(0f, 1.5f), blurRadius = 6f)
    }
    val shape = RoundedCornerShape(corner)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .combinedClickable(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb,
                contentDescription = media.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inset)
                    .clip(shape)
                    .then(
                        if (borderWidth > 0.dp) {
                            Modifier.border(borderWidth, MiuixTheme.colorScheme.primary, shape)
                        } else {
                            Modifier
                        }
                    )
            )
        }

        // Top-left selection circle (empty / checkmark for single / centered number for >1)
        MiuixCheckCircle(
            isChecked = isSelected,
            selectionIndex = selectionIndex,
            size = 24.dp,
            darkBorderOnUnchecked = false,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp)
        )

        if (cellSize >= 56.dp) {
            val ext = remember(media.displayName, media.mimeType) {
                media.fileExtension.uppercase(Locale.ROOT)
            }
            if (ext.isNotEmpty()) {
                Text(
                    text = ext,
                    color = Color.White,
                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, shadow = shadow),
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp + inset * 0.4f, end = 5.dp + inset * 0.4f)
                        .graphicsLayer {
                            scaleX = badgeScale
                            scaleY = badgeScale
                            transformOrigin = TransformOrigin(1f, 0f)
                        }
                )
            }

            if (media.size > 0L) {
                Text(
                    text = media.humanFileSize,
                    color = Color.White,
                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, shadow = shadow),
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 4.dp + inset * 0.4f, start = 5.dp + inset * 0.4f)
                        .graphicsLayer {
                            scaleX = badgeScale
                            scaleY = badgeScale
                            transformOrigin = TransformOrigin(0f, 1f)
                        }
                )
            }
        }
    }
}

@Composable
private fun MiuixCheckCircle(
    isChecked: Boolean,
    selectionIndex: Int,
    size: Dp,
    darkBorderOnUnchecked: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val bgColor = when {
        isChecked -> MiuixTheme.colorScheme.primary
        darkBorderOnUnchecked -> Color.Transparent
        else -> Color.Black.copy(alpha = 0.22f)
    }
    val borderColor = when {
        isChecked -> MiuixTheme.colorScheme.primary
        darkBorderOnUnchecked -> MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f)
        else -> Color.White.copy(alpha = 0.85f)
    }
    Box(
        modifier = modifier
            .size(size)
            .padding(2.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.5.dp, borderColor, CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (isChecked && selectionIndex >= 0) {
            val number = selectionIndex + 1
            Text(
                text = number.toString(),
                color = MiuixTheme.colorScheme.onPrimary,
                style = TextStyle(
                    fontSize = if (number >= 10) 10.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = TextUnit.Unspecified,
                    textAlign = TextAlign.Center,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1
            )
        } else if (isChecked) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onPrimary,
                modifier = Modifier.size(size * 0.58f)
            )
        }
    }
}

@Composable
private fun formatGroupLabel(key: MediaGroupKey): String {
    val locale = LocalLocale.current.platformLocale
    return when (key) {
        MediaGroupKey.Today -> stringResource(R.string.picker_today)
        MediaGroupKey.Yesterday -> stringResource(R.string.picker_yesterday)
        is MediaGroupKey.RecentWeekday -> key.dayOfWeek.getDisplayName(JavaTextStyle.FULL, locale)
        is MediaGroupKey.Date -> {
            val pattern = if (key.date.year == LocalDate.now().year) {
                if (locale.language == Locale.CHINESE.language) "M月d日 EEEE" else "EEE, d MMMM"
            } else {
                if (locale.language == Locale.CHINESE.language) "yyyy年M月d日 EEEE" else "EEE, d MMMM yyyy"
            }
            key.date.format(DateTimeFormatter.ofPattern(pattern, locale))
        }
        is MediaGroupKey.Month -> {
            val ym = YearMonth.of(key.year, key.month)
            val pattern = if (locale.language == Locale.CHINESE.language) "yyyy年M月" else "MMMM yyyy"
            ym.format(DateTimeFormatter.ofPattern(pattern, locale))
        }
        is MediaGroupKey.Year -> key.year.toString()
        is MediaGroupKey.MimeType -> key.mimeType.uppercase(Locale.ROOT)
        is MediaGroupKey.Extension -> key.extension.uppercase(Locale.ROOT)
        MediaGroupKey.All -> stringResource(R.string.picker_all)
    }
}

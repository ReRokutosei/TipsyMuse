package elfy.tipsy.muse

import android.Manifest
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import elfy.tipsy.muse.data.WallRepository
import elfy.tipsy.muse.engine.ImageStore
import elfy.tipsy.muse.engine.UnsupportedImageException
import elfy.tipsy.muse.engine.WallpaperRenderer
import elfy.tipsy.muse.model.LibraryLayoutMode
import elfy.tipsy.muse.model.PickerMode
import elfy.tipsy.muse.model.RotationTarget
import elfy.tipsy.muse.rotation.RotationEngine
import elfy.tipsy.muse.rotation.RotationScheduler
import elfy.tipsy.muse.ui.EditorScreen
import elfy.tipsy.muse.ui.EmbeddedMediaPickerScreen
import elfy.tipsy.muse.ui.InfoOverlayDialog
import elfy.tipsy.muse.ui.LauncherIconRotator
import elfy.tipsy.muse.ui.LibraryScreen
import elfy.tipsy.muse.ui.RotationScreen
import elfy.tipsy.muse.ui.SettingsScreen
import elfy.tipsy.muse.ui.applyMonochromeColors
import elfy.tipsy.muse.ui.tipsyMuseTextStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.MagicClone
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Slideshow
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import java.io.File

private enum class MainTab(@StringRes val labelRes: Int, val symbol: VariableSymbol) {
    LIBRARY(R.string.tab_library, MiuixIcons.Symbol.Image),
    ROTATION(R.string.tab_rotation, MiuixIcons.Symbol.MagicClone),
}

class MainActivity : ComponentActivity() {
    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)

        setContent {
            val isDark = isSystemInDarkTheme()
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
            val themeController = remember(isDark) {
                ThemeController(
                    colorSchemeMode = ColorSchemeMode.MonetSystem,
                    keyColor = Color(0xFF808080),
                    paletteStyle = ThemePaletteStyle.Monochrome,
                    isDark = isDark,
                )
            }
            val textStyles = remember { tipsyMuseTextStyles() }
            MiuixTheme(
                controller = themeController,
                textStyles = textStyles,
            ) {
                val baseColors = themeController.currentColors()
                val adaptedColors = remember(baseColors.surface, baseColors.background, isDark) {
                    applyMonochromeColors(base = baseColors, isDark = isDark)
                }
                MiuixTheme(
                    colors = adaptedColors,
                    textStyles = textStyles,
                ) {
                    TipsyMuseRoot()
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            LauncherIconRotator.rotateDailyIfNeeded(this)
        }
    }
}

@Composable
private fun TipsyMuseRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { WallRepository.get(context) }
    val walls by repo.walls.collectAsState()
    val settings by repo.settings.collectAsState()
    val logs by repo.logs.collectAsState()
    val screen = remember { WallpaperRenderer.targetScreenSize(context) }
    val phoneAspect = remember(screen) { screen.x.toFloat() / screen.y.toFloat() }

    var activeTab by rememberSaveable { mutableStateOf(MainTab.LIBRARY) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAboutIcons by remember { mutableStateOf(false) }
    var carouselWallId by rememberSaveable { mutableStateOf<String?>(null) }
    var carouselPage by rememberSaveable { mutableIntStateOf(0) }
    var editingWallId by remember { mutableStateOf<String?>(null) }
    var showEmbeddedPicker by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var selectionMode by remember { mutableStateOf(false) }
    var importingText by remember { mutableStateOf<String?>(null) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var editorSaving by remember { mutableStateOf(false) }
    var editorStatus by remember { mutableStateOf<String?>(null) }

    val importUris: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val currentSettings = repo.settings.value
                var skippedCount = 0
                uris.forEachIndexed { idx, uri ->
                    importingText = context.getString(R.string.library_importing, idx + 1, uris.size)
                    withContext(Dispatchers.IO) {
                        try {
                            val recipe = ImageStore.importAndAnalyze(context, uri, currentSettings)
                            repo.addWall(recipe)
                            repo.log("Imported ${recipe.displayName} mode=${recipe.fitMode.name} face=${recipe.usedFaceDetector}")
                        } catch (e: UnsupportedImageException) {
                            skippedCount++
                            repo.log("Skipped unsupported: ${e.message}")
                        } catch (e: Exception) {
                            repo.log("Import failed: ${e.javaClass.simpleName}: ${e.message}")
                        }
                    }
                }
                importingText = null
                if (skippedCount > 0) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.library_import_skipped, skippedCount),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50),
    ) { uris -> importUris(uris) }

    if (showEmbeddedPicker) {
        EmbeddedMediaPickerScreen(
            maxSelection = 50,
            onConfirm = { uris ->
                showEmbeddedPicker = false
                importUris(uris)
            },
            onDismiss = { showEmbeddedPicker = false }
        )
        return
    }

    val editingWall = walls.firstOrNull { it.id == editingWallId }
    if (editingWall != null) {
        EditorScreen(
            initialRecipe = editingWall,
            phoneAspect = phoneAspect,
            rotationEnabled = settings.rotationEnabled,
            saving = editorSaving,
            statusMessage = editorStatus,
            onBack = {
                editingWallId = null
                editorStatus = null
            },
            onSave = { updated ->
                scope.launch {
                    editorSaving = true
                    editorStatus = context.getString(R.string.editor_saving)
                    withContext(Dispatchers.IO) {
                        val latest = repo.walls.value.firstOrNull { it.id == updated.id }
                        val bumped = updated.copy(
                            lastShownAt = latest?.lastShownAt ?: updated.lastShownAt,
                            renderVersion = (latest?.renderVersion ?: updated.renderVersion) + 1,
                        )
                        WallpaperRenderer.renderAndSaveFull(context, bumped, File(bumped.renderedPath))
                        repo.updateWall(bumped)
                        repo.log("Saved ${bumped.displayName}")
                    }
                    editorSaving = false
                    editorStatus = context.getString(R.string.editor_saved)
                }
            },
            onApplyNow = { updated, target ->
                scope.launch {
                    editorSaving = true
                    val targetLabel = context.getString(target.labelRes)
                    editorStatus = context.getString(R.string.editor_saving)
                    val ok = withContext(Dispatchers.IO) {
                        val latest = repo.walls.value.firstOrNull { it.id == updated.id }
                        val bumped = updated.copy(
                            lastShownAt = latest?.lastShownAt ?: updated.lastShownAt,
                            renderVersion = (latest?.renderVersion ?: updated.renderVersion) + 1,
                        )
                        WallpaperRenderer.renderAndSaveFull(context, bumped, File(bumped.renderedPath))
                        repo.updateWall(bumped)
                        RotationEngine.applyRecipe(context, bumped, target, "editor")
                    }
                    editorSaving = false
                    editorStatus = if (ok) {
                        context.getString(R.string.editor_applied, targetLabel)
                    } else {
                        context.getString(R.string.editor_apply_failed)
                    }
                }
            },
            onDelete = { recipe ->
                repo.deleteWall(recipe.id)
                repo.log("Deleted ${recipe.displayName}")
                editingWallId = null
                editorStatus = null
            },
        )
        return
    }

    if (showSettings) {
        SettingsScreen(
            settings = settings,
            logs = logs,
            busyText = busyText,
            onBack = { showSettings = false },
            onUpdateDefaults = { transform -> repo.updateSettings(transform) },
            onReprocessAll = {
                scope.launch {
                    val currentSettings = repo.settings.value
                    val snapshot = repo.walls.value
                    snapshot.forEachIndexed { idx, wall ->
                        busyText = context.getString(R.string.settings_reprocessing, idx + 1, snapshot.size)
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val (colors, framing) = ImageStore.analyzeWithOptionalFaceDetection(
                                    context = context,
                                    originalPath = wall.originalPath,
                                    targetRatio = phoneAspect,
                                    settings = currentSettings,
                                )
                                val updated = wall.copy(
                                    fitMode = framing.recommendedMode,
                                    backdropStyle = currentSettings.defaultBackdropStyle,
                                    cropOffsetX = framing.cropOffsetX,
                                    cropOffsetY = framing.cropOffsetY,
                                    autoCropOffsetX = framing.cropOffsetX,
                                    autoCropOffsetY = framing.cropOffsetY,
                                    topColorArgb = colors.rawTop,
                                    bottomColorArgb = colors.rawBottom,
                                    solidColorArgb = colors.rawSolid,
                                    desaturateAmount = currentSettings.defaultDesaturate,
                                    seamSoften = currentSettings.defaultSeamSoften,
                                    autoReason = framing.reason,
                                    manualCrop = false,
                                    usedFaceDetector = framing.usedFaceDetector,
                                    renderVersion = wall.renderVersion + 1,
                                )
                                WallpaperRenderer.renderAndSaveFull(context, updated, File(updated.renderedPath))
                                repo.updateWall(updated)
                            }.onFailure { e ->
                                repo.log("Reprocess failed ${wall.displayName}: ${e.message}")
                            }
                        }
                    }
                    busyText = null
                    repo.log("Reprocessed ${snapshot.size} items")
                }
            },
            onClearLogs = { repo.clearLogs() },
        )
        return
    }

    // Intercept system back gesture to exit multi-select mode cleanly
    BackHandler(enabled = selectionMode) {
        selectionMode = false
        selectedIds = emptySet()
    }

    val isSelectingLibrary = activeTab == MainTab.LIBRARY && selectionMode
    val backdrop = rememberLayerBackdrop()
    var isLibraryScrolled by remember { mutableStateOf(false) }
    var isRotationScrolled by remember { mutableStateOf(false) }
    val isContentScrolled = when (activeTab) {
        MainTab.LIBRARY -> settings.libraryLayoutMode == LibraryLayoutMode.WATERFALL && isLibraryScrolled
        MainTab.ROTATION -> isRotationScrolled
    }

    val navItems = MainTab.entries.map { tab ->
        val label = stringResource(tab.labelRes)
        remember(tab, label) {
            GlassNavigationItem(
                icon = tab.symbol.toImageVector(),
                label = label,
            )
        }
    }

    Scaffold(
        topBar = {
            if (isSelectingLibrary) {
                GlassTopAppBar(
                    title = stringResource(R.string.selected_count, selectedIds.size),
                    expandable = false,
                    progressiveBlur = true,
                    backdrop = backdrop,
                    isContentScrolled = isContentScrolled,
                    navigationIcon = {
                        GlassIconButton(onClick = {
                            selectionMode = false
                            selectedIds = emptySet()
                        }) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                                contentDescription = stringResource(R.string.action_cancel),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    },
                    actions = {
                        GlassIconButton(onClick = {
                            selectedIds = if (selectedIds.size == walls.size && walls.isNotEmpty()) {
                                emptySet()
                            } else {
                                walls.map { it.id }.toSet()
                            }
                        }) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.SelectAll),
                                contentDescription = stringResource(R.string.action_select_all),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        val canDelete = selectedIds.isNotEmpty()
                        GlassIconButton(
                            onClick = {
                                if (!canDelete) return@GlassIconButton
                                val ids = selectedIds
                                repo.deleteWalls(ids)
                                repo.log("Deleted ${ids.size} items")
                                selectedIds = emptySet()
                                selectionMode = false
                            },
                            modifier = Modifier.alpha(if (canDelete) 1f else 0.45f),
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                contentDescription = stringResource(R.string.action_delete),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    },
                )
            } else {
                GlassTopAppBar(
                    title = stringResource(
                        when (activeTab) {
                            MainTab.LIBRARY -> R.string.tab_library
                            MainTab.ROTATION -> R.string.tab_rotation
                        },
                    ),
                    expandable = false,
                    progressiveBlur = true,
                    backdrop = backdrop,
                    isContentScrolled = isContentScrolled,
                    actions = {
                        if (activeTab == MainTab.LIBRARY) {
                            GlassIconButton(
                                onClick = { showAboutIcons = true },
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Info),
                                    contentDescription = stringResource(R.string.app_icon_about_title),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            val nextMode = if (settings.libraryLayoutMode == LibraryLayoutMode.WATERFALL) {
                                LibraryLayoutMode.CAROUSEL
                            } else {
                                LibraryLayoutMode.WATERFALL
                            }
                            GlassIconButton(
                                onClick = {
                                    repo.updateSettings { it.copy(libraryLayoutMode = nextMode) }
                                },
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(
                                        if (settings.libraryLayoutMode == LibraryLayoutMode.WATERFALL) {
                                            MiuixIcons.Symbol.Slideshow
                                        } else {
                                            MiuixIcons.Symbol.GridView
                                        },
                                    ),
                                    contentDescription = stringResource(R.string.library_layout_switch),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            GlassIconButton(
                                onClick = { showSettings = true },
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.AppSettings),
                                    contentDescription = stringResource(R.string.tab_settings),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    },
                )
            }
        },
        floatingActionButton = {},
        bottomBar = {
            if (!isSelectingLibrary) {
                GlassNavigationBar(
                    items = navItems,
                    selectedIndex = activeTab.ordinal,
                    onSelect = { idx ->
                        val tab = MainTab.entries[idx]
                        activeTab = tab
                        if (tab != MainTab.LIBRARY) {
                            selectionMode = false
                            selectedIds = emptySet()
                        }
                    },
                    backdrop = backdrop,
                    modifier = Modifier.padding(horizontal = 48.dp),
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(MiuixTheme.colorScheme.surface),
        ) {
            when (activeTab) {
                MainTab.LIBRARY -> LibraryScreen(
                    walls = walls,
                    currentWallIds = remember(
                        settings.target,
                        settings.separateTargets,
                        settings.lastWallId,
                        settings.lastSystemWallId,
                        settings.lastLockWallId,
                    ) {
                        if (settings.target == RotationTarget.BOTH && settings.separateTargets) {
                            setOfNotNull(
                                settings.lastSystemWallId ?: settings.lastWallId,
                                settings.lastLockWallId ?: settings.lastWallId,
                            )
                        } else {
                            setOfNotNull(
                                when (settings.target) {
                                    RotationTarget.SYSTEM -> settings.lastSystemWallId ?: settings.lastWallId
                                    RotationTarget.LOCK -> settings.lastLockWallId ?: settings.lastWallId
                                    RotationTarget.BOTH -> settings.lastWallId
                                },
                            )
                        }
                    },
                    layoutMode = settings.libraryLayoutMode,
                    selectedIds = selectedIds,
                    selectionMode = selectionMode,
                    phoneAspect = phoneAspect,
                    importingText = importingText,
                    topPadding = padding,
                    initialCarouselWallId = carouselWallId,
                    initialCarouselPage = carouselPage,
                    onCarouselPositionChanged = { wallId, page ->
                        carouselWallId = wallId
                        carouselPage = page
                    },
                    onScrolledChanged = { isLibraryScrolled = it },
                    onImportClick = {
                        if (settings.pickerMode == PickerMode.EMBEDDED) {
                            showEmbeddedPicker = true
                        } else {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    },
                    onOpenEditor = { wall ->
                        val idx = walls.indexOfFirst { it.id == wall.id }
                        if (idx >= 0) {
                            carouselWallId = wall.id
                            carouselPage = idx
                        }
                        editorStatus = null
                        editingWallId = wall.id
                    },
                    onToggleSelect = { id ->
                        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                    },
                    onStartSelect = { id ->
                        selectionMode = true
                        selectedIds = selectedIds + id
                    },
                    onToggleEnabled = { wall ->
                        repo.updateWall(wall.copy(enabled = !wall.enabled))
                    },
                )

                MainTab.ROTATION -> RotationScreen(
                    settings = settings,
                    walls = walls,
                    topPadding = padding,
                    onScrolledChanged = { isRotationScrolled = it },
                    onToggleRotation = { enabled ->
                        repo.updateSettings { it.copy(rotationEnabled = enabled) }
                        RotationScheduler.sync(context)
                        repo.log("Rotation enabled=$enabled")
                    },
                    onToggleShuffle = { shuffle ->
                        repo.updateSettings { it.copy(shuffle = shuffle) }
                    },
                    onSelectTarget = { target ->
                        repo.updateSettings { it.copy(target = target) }
                        repo.log("Target -> ${target.name}")
                    },
                    onToggleSeparateTargets = { separate ->
                        repo.updateSettings { it.copy(separateTargets = separate) }
                        repo.log("Separate targets=$separate")
                    },
                    onSelectInterval = { interval ->
                        repo.updateSettings { it.copy(interval = interval) }
                        RotationScheduler.sync(context)
                        repo.log("Interval -> ${interval.name}")
                    },
                    onRotateNow = { forward ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                RotationEngine.rotateStep(context, "manual", forward = forward)
                            }
                        }
                    },
                )
            }
        }
        InfoOverlayDialog(
            title = stringResource(R.string.app_icon_about_title),
            summary = stringResource(R.string.app_icon_about_body),
            backdrop = backdrop,
            show = showAboutIcons,
            onDismiss = { showAboutIcons = false },
        )
    }
}

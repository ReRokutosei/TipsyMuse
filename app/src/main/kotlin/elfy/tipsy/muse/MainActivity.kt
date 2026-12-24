package elfy.tipsy.muse

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import elfy.tipsy.muse.data.WallRepository
import elfy.tipsy.muse.engine.ImageStore
import elfy.tipsy.muse.engine.WallpaperRenderer
import elfy.tipsy.muse.rotation.RotationEngine
import elfy.tipsy.muse.rotation.RotationScheduler
import android.net.Uri
import elfy.tipsy.muse.model.LibraryLayoutMode
import elfy.tipsy.muse.model.PickerMode
import elfy.tipsy.muse.ui.EditorScreen
import elfy.tipsy.muse.ui.EmbeddedMediaPickerScreen
import elfy.tipsy.muse.ui.LibraryScreen
import elfy.tipsy.muse.ui.RotationScreen
import elfy.tipsy.muse.ui.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.LockScreen
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Slideshow
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import java.io.File

private enum class MainTab(@StringRes val labelRes: Int, val symbol: VariableSymbol) {
    LIBRARY(R.string.tab_library, MiuixIcons.Symbol.Image),
    ROTATION(R.string.tab_rotation, MiuixIcons.Symbol.LockScreen),
    SETTINGS(R.string.tab_settings, MiuixIcons.Symbol.AppSettings),
}

class MainActivity : ComponentActivity() {
    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)

        setContent {
            val controller = remember { ThemeController(ColorSchemeMode.System) }
            MiuixTheme(controller = controller) {
                TipsyMuseRoot()
            }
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

    var activeTab by remember { mutableStateOf(MainTab.LIBRARY) }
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
                uris.forEachIndexed { idx, uri ->
                    importingText = context.getString(R.string.library_importing, idx + 1, uris.size)
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val recipe = ImageStore.importAndAnalyze(context, uri, currentSettings)
                            repo.addWall(recipe)
                            repo.log("Imported ${recipe.displayName} mode=${recipe.fitMode.name} onnx=${recipe.usedOnnxMask}")
                        }.onFailure { e ->
                            repo.log("Import failed: ${e.javaClass.simpleName}: ${e.message}")
                        }
                    }
                }
                importingText = null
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

    // Intercept system back gesture to exit multi-select mode cleanly
    BackHandler(enabled = selectionMode) {
        selectionMode = false
        selectedIds = emptySet()
    }

    val isSelectingLibrary = activeTab == MainTab.LIBRARY && selectionMode

    Scaffold(
        topBar = {
            if (isSelectingLibrary) {
                SmallTopAppBar(
                    title = stringResource(R.string.selected_count, selectedIds.size),
                    navigationIcon = {
                        IconButton(onClick = {
                            selectionMode = false
                            selectedIds = emptySet()
                        }) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                                contentDescription = stringResource(R.string.action_cancel),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            selectedIds = if (selectedIds.size == walls.size && walls.isNotEmpty()) {
                                emptySet()
                            } else {
                                walls.map { it.id }.toSet()
                            }
                        }) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.SelectAll),
                                contentDescription = stringResource(R.string.action_select_all),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(
                            enabled = selectedIds.isNotEmpty(),
                            onClick = {
                                val ids = selectedIds
                                repo.deleteWalls(ids)
                                repo.log("Deleted ${ids.size} items")
                                selectedIds = emptySet()
                                selectionMode = false
                            },
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                contentDescription = stringResource(R.string.action_delete),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                )
            } else {
                SmallTopAppBar(
                    title = stringResource(
                        when (activeTab) {
                            MainTab.LIBRARY -> R.string.tab_library
                            MainTab.ROTATION -> R.string.tab_rotation
                            MainTab.SETTINGS -> R.string.tab_settings
                        },
                    ),
                    actions = {
                        if (activeTab == MainTab.LIBRARY) {
                            val nextMode = if (settings.libraryLayoutMode == LibraryLayoutMode.WATERFALL) {
                                LibraryLayoutMode.CAROUSEL
                            } else {
                                LibraryLayoutMode.WATERFALL
                            }
                            IconButton(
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
                                    modifier = Modifier.size(22.dp),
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
                FloatingNavigationBar(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val tint = if (selected) MiuixTheme.colorScheme.primary
                            else MiuixTheme.colorScheme.onSurfaceVariantActions
                            Column(
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            activeTab = tab
                                            if (tab != MainTab.LIBRARY) {
                                                selectionMode = false
                                                selectedIds = emptySet()
                                            }
                                        },
                                    )
                                    .padding(horizontal = 18.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(tab.symbol),
                                    contentDescription = stringResource(tab.labelRes),
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = stringResource(tab.labelRes),
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = tint,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            when (activeTab) {
                MainTab.LIBRARY -> LibraryScreen(
                    walls = walls,
                    lastWallId = settings.lastWallId,
                    layoutMode = settings.libraryLayoutMode,
                    selectedIds = selectedIds,
                    selectionMode = selectionMode,
                    phoneAspect = phoneAspect,
                    importingText = importingText,
                    topPadding = padding,
                    onImportClick = {
                        if (settings.pickerMode == PickerMode.EMBEDDED) {
                            showEmbeddedPicker = true
                        } else {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    },
                    onOpenEditor = { wall ->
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

                MainTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    logs = logs,
                    busyText = busyText,
                    topPadding = padding,
                    onUpdateDefaults = { transform -> repo.updateSettings(transform) },
                    onReprocessAll = {
                        scope.launch {
                            val currentSettings = repo.settings.value
                            val snapshot = repo.walls.value
                            snapshot.forEachIndexed { idx, wall ->
                                busyText = context.getString(R.string.settings_reprocessing, idx + 1, snapshot.size)
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val (colors, framing) = ImageStore.analyzeWithOptionalOnnx(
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
                                            topColorArgb = colors.rawTop,
                                            bottomColorArgb = colors.rawBottom,
                                            solidColorArgb = colors.rawSolid,
                                            desaturateAmount = currentSettings.defaultDesaturate,
                                            seamSoften = currentSettings.defaultSeamSoften,
                                            autoReason = framing.reason,
                                            usedOnnxMask = framing.usedOnnxMask,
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
            }
        }
    }
}

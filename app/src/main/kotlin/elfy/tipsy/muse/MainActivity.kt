package elfy.tipsy.muse

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import elfy.tipsy.muse.demo.DemoMode
import elfy.tipsy.muse.demo.DemoRequest
import elfy.tipsy.muse.demo.DemoScene
import elfy.tipsy.muse.engine.DuplicateImageException
import elfy.tipsy.muse.engine.ImageStore
import elfy.tipsy.muse.engine.UnsupportedImageException
import elfy.tipsy.muse.engine.WallpaperRenderer
import elfy.tipsy.muse.model.LibraryLayoutMode
import elfy.tipsy.muse.model.PickerMode
import elfy.tipsy.muse.model.RotationTarget
import elfy.tipsy.muse.model.WallRecipe
import elfy.tipsy.muse.rotation.RotationEngine
import elfy.tipsy.muse.rotation.RotationScheduler
import elfy.tipsy.muse.ui.ConfirmOverlayDialog
import elfy.tipsy.muse.ui.EditorScreen
import elfy.tipsy.muse.ui.EmbeddedMediaPickerScreen
import elfy.tipsy.muse.ui.InfoOverlayDialog
import elfy.tipsy.muse.ui.LauncherIconRotator
import elfy.tipsy.muse.ui.LibraryScreen
import elfy.tipsy.muse.ui.RotationScreen
import elfy.tipsy.muse.ui.SettingsScreen
import elfy.tipsy.muse.ui.applyMonochromeColors
import elfy.tipsy.muse.ui.tipsyMuseTextStyles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AntiTracking
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.icon.symbol.Close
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
    private var demoRequest by mutableStateOf<DemoRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        demoRequest = DemoMode.parseRequest(intent)
        if (demoRequest == null) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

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
                    val activeDemo = demoRequest
                    key(activeDemo) {
                        TipsyMuseRoot(demoRequest = activeDemo)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        demoRequest = DemoMode.parseRequest(intent)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && demoRequest == null) {
            LauncherIconRotator.rotateDailyIfNeeded(this)
        }
    }
}

@Composable
private fun TipsyMuseRoot(demoRequest: DemoRequest?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDemo = demoRequest != null
    val repo = remember(demoRequest) {
        if (demoRequest != null) {
            WallRepository.createIsolated(context, DemoMode.resolveBaseDir(context))
        } else {
            WallRepository.get(context)
        }
    }
    val walls by repo.walls.collectAsState()
    val settings by repo.settings.collectAsState()
    val logs by repo.logs.collectAsState()
    val screen = remember { WallpaperRenderer.targetScreenSize(context) }
    val phoneAspect = remember(screen) { screen.x.toFloat() / screen.y.toFloat() }

    var activeTab by rememberSaveable {
        mutableStateOf(
            if (demoRequest?.scene == DemoScene.ROTATION) MainTab.ROTATION else MainTab.LIBRARY,
        )
    }
    var showSettings by rememberSaveable {
        mutableStateOf(demoRequest?.scene == DemoScene.SETTINGS)
    }
    var showAboutIcons by remember { mutableStateOf(false) }
    var carouselWallId by rememberSaveable { mutableStateOf<String?>(null) }
    var carouselPage by rememberSaveable { mutableIntStateOf(0) }
    var locateCycleIndex by remember { mutableIntStateOf(0) }
    var locateToken by remember { mutableIntStateOf(0) }
    var locateRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var editingWallId by remember { mutableStateOf<String?>(null) }
    var demoEditorOpened by rememberSaveable { mutableStateOf(false) }
    var showEmbeddedPicker by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var selectionMode by remember { mutableStateOf(false) }
    var importingText by remember { mutableStateOf<String?>(null) }
    var importJob by remember { mutableStateOf<Job?>(null) }
    var pendingImportUris by remember { mutableStateOf<List<Uri>?>(null) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var reprocessJob by remember { mutableStateOf<Job?>(null) }
    var savingWallIds by remember { mutableStateOf(emptySet<String>()) }
    var editorStatus by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(demoRequest) {
        if (demoRequest != null) {
            DemoMode.seedIfNeeded(
                context = context,
                repo = repo,
                scene = demoRequest.scene,
                onProgress = { done, total ->
                    importingText = context.getString(R.string.library_importing, done, total)
                },
            )
            importingText = null
            if (demoRequest.scene == DemoScene.EDITOR && !demoEditorOpened) {
                demoEditorOpened = true
                editingWallId = repo.walls.value.firstOrNull()?.id
            }
        }
    }

    val startImport: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            importJob?.cancel()
            val total = uris.size
            val doneCount = AtomicInteger(0)
            val duplicateCount = AtomicInteger(0)
            val skippedCount = AtomicInteger(0)
            val failedCount = AtomicInteger(0)
            val seenHashes = repo.walls.value.mapNotNullTo(HashSet()) { it.contentHash }
            importingText = context.getString(R.string.library_importing, 0, total)
            importJob = scope.launch {
                val currentSettings = repo.settings.value
                val semaphore = Semaphore(ImageStore.recommendedParallelism(context))
                val flushMutex = Mutex()
                val pendingBatch = ArrayList<WallRecipe>(8)

                suspend fun flushPending(force: Boolean = false) {
                    val toWrite = flushMutex.withLock {
                        if (pendingBatch.isEmpty()) return@withLock emptyList()
                        if (!force && pendingBatch.size < 6) return@withLock emptyList()
                        pendingBatch.toList().also { pendingBatch.clear() }
                    }
                    if (toWrite.isNotEmpty()) {
                        repo.addWalls(toWrite)
                    }
                }

                try {
                    coroutineScope {
                        uris.map { uri ->
                            async(Dispatchers.IO) {
                                semaphore.withPermit {
                                    ensureActive()
                                    var finishedItem = false
                                    try {
                                        val recipe = ImageStore.importAndAnalyze(
                                            context = context,
                                            uri = uri,
                                            settings = currentSettings,
                                            baseDir = repo.baseDir,
                                            shouldAcceptHash = { hash ->
                                                synchronized(seenHashes) { seenHashes.add(hash) }
                                            },
                                        )
                                        flushMutex.withLock { pendingBatch.add(recipe) }
                                        flushPending(force = false)
                                        repo.log("Imported ${recipe.displayName} mode=${recipe.fitMode.name} rot=${recipe.rotationDegrees} face=${recipe.usedFaceDetector}")
                                        finishedItem = true
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: DuplicateImageException) {
                                        duplicateCount.incrementAndGet()
                                        repo.log("Skipped duplicate: ${e.message}")
                                        finishedItem = true
                                    } catch (e: UnsupportedImageException) {
                                        skippedCount.incrementAndGet()
                                        repo.log("Skipped unsupported: ${e.message}")
                                        finishedItem = true
                                    } catch (e: OutOfMemoryError) {
                                        failedCount.incrementAndGet()
                                        repo.log("Import OOM: ${e.message}")
                                        finishedItem = true
                                    } catch (e: Exception) {
                                        failedCount.incrementAndGet()
                                        repo.log("Import failed: ${e.javaClass.simpleName}: ${e.message}")
                                        finishedItem = true
                                    }
                                    if (finishedItem) {
                                        val finished = doneCount.incrementAndGet()
                                        if (isActive) {
                                            withContext(Dispatchers.Main) {
                                                if (isActive) {
                                                    importingText = context.getString(R.string.library_importing, finished, total)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }.awaitAll()
                    }
                } catch (_: CancellationException) {
                    withContext(NonCancellable) {
                        flushPending(force = true)
                    }
                    importingText = null
                    importJob = null
                    Toast.makeText(
                        context,
                        context.getString(R.string.batch_stopped, doneCount.get(), total),
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@launch
                }

                flushPending(force = true)
                importingText = null
                importJob = null
                val duplicates = duplicateCount.get()
                val skipped = skippedCount.get()
                val failed = failedCount.get()
                val notices = buildList {
                    if (duplicates > 0) add(
                        context.resources.getQuantityString(R.plurals.library_import_duplicates, duplicates, duplicates),
                    )
                    if (skipped > 0) add(context.getString(R.string.library_import_skipped, skipped))
                    if (failed > 0) add(context.getString(R.string.library_import_failed, failed))
                }
                if (notices.isNotEmpty()) {
                    Toast.makeText(
                        context,
                        notices.joinToString("\n"),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    val requestImportUris: (List<Uri>) -> Unit = { uris ->
        when {
            uris.isEmpty() -> Unit
            uris.size > ImageStore.LARGE_IMPORT_WARNING_THRESHOLD -> pendingImportUris = uris
            else -> startImport(uris)
        }
    }

    val maxSystemPickItems = remember {
        ImageStore.MAX_PICKER_SELECTION.coerceAtMost(MediaStore.getPickImagesMaxLimit().coerceAtLeast(1))
    }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = maxSystemPickItems),
    ) { uris -> requestImportUris(uris) }

    if (showEmbeddedPicker) {
        EmbeddedMediaPickerScreen(
            maxSelection = ImageStore.MAX_PICKER_SELECTION,
            onConfirm = { uris ->
                showEmbeddedPicker = false
                requestImportUris(uris)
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
            saving = editingWall.id in savingWallIds,
            statusMessage = editorStatus?.takeIf { it.first == editingWall.id }?.second,
            onBack = {
                editingWallId = null
                editorStatus = null
            },
            onSave = { updated ->
                val wallId = updated.id
                scope.launch {
                    savingWallIds = savingWallIds + wallId
                    if (editingWallId == wallId) {
                        editorStatus = wallId to context.getString(R.string.editor_saving)
                    }
                    val ok = try {
                        withContext(Dispatchers.IO) {
                            val latest = repo.walls.value.firstOrNull { it.id == wallId }
                            val bumped = updated.copy(
                                lastShownAt = latest?.lastShownAt ?: updated.lastShownAt,
                                renderVersion = (latest?.renderVersion ?: updated.renderVersion) + 1,
                            )
                            WallpaperRenderer.renderAndSaveFull(context, bumped, File(bumped.renderedPath))
                            repo.updateWall(bumped)
                            repo.log("Saved ${bumped.displayName}")
                        }
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        if (BuildConfig.DEBUG) {
                            Log.w("TipsyMuse", "Save failed: ${updated.displayName}", t)
                        }
                        repo.log("Save failed ${updated.displayName}: ${t.javaClass.simpleName}: ${t.message}")
                        false
                    } finally {
                        savingWallIds = savingWallIds - wallId
                    }
                    if (editingWallId == wallId) {
                        editorStatus = wallId to context.getString(
                            if (ok) R.string.editor_saved else R.string.editor_save_failed,
                        )
                    }
                }
            },
            onApplyNow = { updated, target ->
                val wallId = updated.id
                scope.launch {
                    savingWallIds = savingWallIds + wallId
                    val targetLabel = context.getString(target.labelRes)
                    if (editingWallId == wallId) {
                        editorStatus = wallId to context.getString(R.string.editor_saving)
                    }
                    val ok = try {
                        withContext(Dispatchers.IO) {
                            val latest = repo.walls.value.firstOrNull { it.id == wallId }
                            val bumped = updated.copy(
                                lastShownAt = latest?.lastShownAt ?: updated.lastShownAt,
                                renderVersion = (latest?.renderVersion ?: updated.renderVersion) + 1,
                            )
                            WallpaperRenderer.renderAndSaveFull(context, bumped, File(bumped.renderedPath))
                            repo.updateWall(bumped)
                            RotationEngine.applyRecipe(
                                context = context,
                                recipe = bumped,
                                target = target,
                                source = "editor",
                                repo = repo,
                                applySystemWallpaper = !isDemo,
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        if (BuildConfig.DEBUG) {
                            Log.w("TipsyMuse", "Apply failed: ${updated.displayName}", t)
                        }
                        repo.log("Apply failed [editor -> ${target.name}] ${updated.displayName}: ${t.javaClass.simpleName}: ${t.message}")
                        false
                    } finally {
                        savingWallIds = savingWallIds - wallId
                    }
                    if (editingWallId == wallId) {
                        editorStatus = wallId to if (ok) {
                            context.getString(R.string.editor_applied, targetLabel)
                        } else {
                            context.getString(R.string.editor_apply_failed)
                        }
                    }
                }
            },
            onDelete = { recipe ->
                repo.deleteWall(recipe.id)
                repo.log("Deleted ${recipe.displayName}")
                savingWallIds = savingWallIds - recipe.id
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
                reprocessJob?.cancel()
                val currentSettings = repo.settings.value
                val snapshot = repo.walls.value
                val total = snapshot.size
                if (total == 0) return@SettingsScreen
                val doneCount = AtomicInteger(0)
                val failedCount = AtomicInteger(0)
                busyText = context.getString(R.string.settings_reprocessing, 0, total)
                reprocessJob = scope.launch {
                    val semaphore = Semaphore(ImageStore.recommendedParallelism(context))
                    val flushMutex = Mutex()
                    val pendingBatch = ArrayList<WallRecipe>(8)

                    suspend fun flushPending(force: Boolean = false) {
                        val toWrite = flushMutex.withLock {
                            if (pendingBatch.isEmpty()) return@withLock emptyList()
                            if (!force && pendingBatch.size < 6) return@withLock emptyList()
                            pendingBatch.toList().also { pendingBatch.clear() }
                        }
                        if (toWrite.isNotEmpty()) {
                            repo.updateWalls(toWrite)
                        }
                    }

                    try {
                        coroutineScope {
                            snapshot.map { wall ->
                                async(Dispatchers.IO) {
                                    semaphore.withPermit {
                                        ensureActive()
                                        var finishedItem = false
                                        try {
                                            val rotationDegrees = ImageStore.resolveAutoRotationDegrees(
                                                wall.srcWidth,
                                                wall.srcHeight,
                                                currentSettings,
                                            )
                                            val (colors, framing) = ImageStore.analyzeWithOptionalFaceDetection(
                                                context = context,
                                                originalPath = wall.originalPath,
                                                targetRatio = phoneAspect,
                                                settings = currentSettings,
                                                rotationDegrees = rotationDegrees,
                                            )
                                            val updated = wall.copy(
                                                fitMode = framing.recommendedMode,
                                                backdropStyle = currentSettings.defaultBackdropStyle,
                                                contentScale = 1.0f,
                                                cropOffsetX = framing.cropOffsetX,
                                                cropOffsetY = framing.cropOffsetY,
                                                autoCropOffsetX = framing.cropOffsetX,
                                                autoCropOffsetY = framing.cropOffsetY,
                                                roundedCorners = currentSettings.defaultRoundedCorners,
                                                cornerRadius = currentSettings.defaultCornerRadius,
                                                rotationDegrees = rotationDegrees,
                                                topColorArgb = colors.rawTop,
                                                bottomColorArgb = colors.rawBottom,
                                                solidColorArgb = colors.rawSolid,
                                                desaturateAmount = currentSettings.defaultDesaturate,
                                                seamSoften = currentSettings.defaultSeamSoften,
                                                manualCrop = false,
                                                usedFaceDetector = framing.usedFaceDetector,
                                                renderVersion = wall.renderVersion + 1,
                                            )
                                            WallpaperRenderer.renderAndSaveFull(context, updated, File(updated.renderedPath))
                                            flushMutex.withLock { pendingBatch.add(updated) }
                                            flushPending(force = false)
                                            finishedItem = true
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: OutOfMemoryError) {
                                            failedCount.incrementAndGet()
                                            repo.log("Reprocess OOM ${wall.displayName}: ${e.message}")
                                            finishedItem = true
                                        } catch (e: Exception) {
                                            failedCount.incrementAndGet()
                                            repo.log("Reprocess failed ${wall.displayName}: ${e.message}")
                                            finishedItem = true
                                        }
                                        if (finishedItem) {
                                            val finished = doneCount.incrementAndGet()
                                            if (isActive) {
                                                withContext(Dispatchers.Main) {
                                                    if (isActive) {
                                                        busyText = context.getString(R.string.settings_reprocessing, finished, total)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }.awaitAll()
                        }
                    } catch (_: CancellationException) {
                        withContext(NonCancellable) {
                            flushPending(force = true)
                        }
                        busyText = null
                        reprocessJob = null
                        Toast.makeText(
                            context,
                            context.getString(R.string.batch_stopped, doneCount.get(), total),
                            Toast.LENGTH_SHORT,
                        ).show()
                        return@launch
                    }

                    flushPending(force = true)
                    busyText = null
                    reprocessJob = null
                    repo.log("Reprocessed $total items (failed=${failedCount.get()})")
                    if (failedCount.get() > 0) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.library_import_failed, failedCount.get()),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onStopReprocess = { reprocessJob?.cancel() },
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
    val locateTargets: List<Pair<String, Int?>> = remember(
        walls,
        settings.target,
        settings.separateTargets,
        settings.lastWallId,
        settings.lastSystemWallId,
        settings.lastLockWallId,
    ) {
        val wallIds = walls.mapTo(HashSet()) { it.id }
        if (settings.target == RotationTarget.BOTH && settings.separateTargets) {
            val sysId = (settings.lastSystemWallId ?: settings.lastWallId)?.takeIf { it in wallIds }
            val lockId = (settings.lastLockWallId ?: settings.lastWallId)?.takeIf { it in wallIds }
            buildList<Pair<String, Int?>> {
                if (sysId != null) add(sysId to R.string.target_system)
                if (lockId != null && lockId != sysId) add(lockId to R.string.target_lock)
            }
        } else {
            val id = when (settings.target) {
                RotationTarget.SYSTEM -> settings.lastSystemWallId ?: settings.lastWallId
                RotationTarget.LOCK -> settings.lastLockWallId ?: settings.lastWallId
                RotationTarget.BOTH -> settings.lastWallId
            }?.takeIf { it in wallIds }
            if (id != null) listOf<Pair<String, Int?>>(id to null) else emptyList()
        }
    }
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
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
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
                    navigationIcon = {
                        if (activeTab == MainTab.LIBRARY && locateTargets.isNotEmpty()) {
                            GlassIconButton(
                                onClick = {
                                    val idx = locateCycleIndex % locateTargets.size
                                    val (targetId, labelRes) = locateTargets[idx]
                                    locateCycleIndex = (idx + 1) % locateTargets.size
                                    locateToken += 1
                                    locateRequest = targetId to locateToken
                                    if (locateTargets.size > 1 && labelRes != null) {
                                        Toast.makeText(
                                            context,
                                            context.getString(labelRes),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.AntiTracking),
                                    contentDescription = stringResource(R.string.library_locate_current),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    },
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
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.SettingsFill),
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
                    locateRequest = locateRequest,
                    onLocateHandled = { token ->
                        if (locateRequest?.second == token) {
                            locateRequest = null
                        }
                    },
                    onCarouselPositionChanged = { wallId, page ->
                        carouselWallId = wallId
                        carouselPage = page
                    },
                    onScrolledChanged = { isLibraryScrolled = it },
                    onImportClick = {
                        if (importingText != null) {
                            importJob?.cancel()
                        } else if (settings.pickerMode == PickerMode.EMBEDDED) {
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
                        if (!isDemo) RotationScheduler.sync(context)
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
                        if (!isDemo) RotationScheduler.sync(context, forceReschedule = true)
                        repo.log("Interval -> ${interval.name}")
                    },
                    onRotateNow = { forward ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                RotationEngine.rotateStep(
                                    context = context,
                                    source = "manual",
                                    forward = forward,
                                    repo = repo,
                                    applySystemWallpaper = !isDemo,
                                )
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
        val pendingCount = pendingImportUris?.size ?: 0
        ConfirmOverlayDialog(
            show = pendingImportUris != null,
            title = stringResource(R.string.import_large_warning_title),
            summary = stringResource(R.string.import_large_warning_body, pendingCount),
            confirmText = stringResource(R.string.import_large_warning_confirm),
            backdrop = backdrop,
            onConfirm = {
                val uris = pendingImportUris.orEmpty()
                pendingImportUris = null
                startImport(uris)
            },
            onDismiss = { pendingImportUris = null },
        )
    }
}

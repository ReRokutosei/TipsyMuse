package com.frameshift.wallpaper

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frameshift.wallpaper.data.WallRepository
import com.frameshift.wallpaper.engine.ImageStore
import com.frameshift.wallpaper.engine.SmartFramingEngine
import com.frameshift.wallpaper.engine.WallpaperRenderer
import com.frameshift.wallpaper.model.WallRecipe
import com.frameshift.wallpaper.rotation.RotationEngine
import com.frameshift.wallpaper.rotation.RotationScheduler
import com.frameshift.wallpaper.ui.EditorScreen
import com.frameshift.wallpaper.ui.LibraryScreen
import com.frameshift.wallpaper.ui.RotationScreen
import com.frameshift.wallpaper.ui.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.LockScreen
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import java.io.File

private enum class MainTab(val label: String, val symbol: VariableSymbol) {
    LIBRARY("图库", MiuixIcons.Symbol.Image),
    ROTATION("轮换", MiuixIcons.Symbol.LockScreen),
    SETTINGS("设置", MiuixIcons.Symbol.AppSettings),
}

class MainActivity : ComponentActivity() {
    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val controller = remember { ThemeController(ColorSchemeMode.System) }
            MiuixTheme(controller = controller) {
                FrameShiftRoot()
            }
        }
    }
}

@Composable
private fun FrameShiftRoot() {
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
    var importingText by remember { mutableStateOf<String?>(null) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var editorSaving by remember { mutableStateOf(false) }
    var editorStatus by remember { mutableStateOf<String?>(null) }

    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val currentSettings = repo.settings.value
            uris.forEachIndexed { idx, uri ->
                importingText = "正在智能适配 ${idx + 1} / ${uris.size}…"
                withContext(Dispatchers.IO) {
                    runCatching {
                        val recipe = ImageStore.importAndAnalyze(context, uri, currentSettings)
                        repo.addWall(recipe)
                        repo.log("已导入并适配: ${recipe.displayName} (${recipe.fitMode.label})")
                    }.onFailure { e ->
                        repo.log("导入失败: ${e.javaClass.simpleName}: ${e.message}")
                    }
                }
            }
            importingText = null
        }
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
                    editorStatus = "正在渲染 ${screen.x}×${screen.y}…"
                    withContext(Dispatchers.IO) {
                        val bumped = updated.copy(renderVersion = updated.renderVersion + 1)
                        WallpaperRenderer.renderAndSaveFull(context, bumped, File(bumped.renderedPath))
                        repo.updateWall(bumped)
                        repo.log("已保存调整: ${bumped.displayName} (${bumped.fitMode.label} / ${bumped.backdropStyle.label})")
                    }
                    editorSaving = false
                    editorStatus = "已保存并生成全尺寸成品"
                }
            },
            onApplyNow = { updated, target ->
                scope.launch {
                    editorSaving = true
                    editorStatus = "正在应用到${target.label}…"
                    val ok = withContext(Dispatchers.IO) {
                        val bumped = updated.copy(renderVersion = updated.renderVersion + 1)
                        WallpaperRenderer.renderAndSaveFull(context, bumped, File(bumped.renderedPath))
                        repo.updateWall(bumped)
                        RotationEngine.applyRecipe(context, bumped, target, "editor")
                    }
                    editorSaving = false
                    editorStatus = if (ok) "已设为${target.label}" else "设置失败，请查看运行日志"
                }
            },
            onExport = { recipe ->
                scope.launch {
                    editorSaving = true
                    val msg = withContext(Dispatchers.IO) {
                        runCatching {
                            val name = WallpaperRenderer.exportToGallery(context, recipe)
                            "已导出: Pictures/FrameShift/$name"
                        }.getOrElse { "导出失败: ${it.message}" }
                    }
                    editorSaving = false
                    editorStatus = msg
                    repo.log(msg)
                }
            },
            onDelete = { recipe ->
                repo.deleteWall(recipe.id)
                repo.log("已删除: ${recipe.displayName}")
                editingWallId = null
                editorStatus = null
            },
        )
        return
    }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = "FrameShift",
                subtitle = when (activeTab) {
                    MainTab.LIBRARY -> "壁纸智能适配 · ${screen.x}×${screen.y}"
                    MainTab.ROTATION -> "自动轮换 · ${settings.target.label}"
                    MainTab.SETTINGS -> "默认规则与导出"
                },
            )
        },
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val tint = if (selected) MiuixTheme.colorScheme.primary
                    else MiuixTheme.colorScheme.onSurfaceVariantActions
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { activeTab = tab },
                            )
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(tab.symbol),
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = tint,
                        )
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
                    phoneAspect = phoneAspect,
                    importingText = importingText,
                    topPadding = padding,
                    onImportClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onOpenEditor = { wall ->
                        editorStatus = null
                        editingWallId = wall.id
                    },
                    onToggleEnabled = { wall ->
                        repo.updateWall(wall.copy(enabled = !wall.enabled))
                    },
                )

                MainTab.ROTATION -> RotationScreen(
                    settings = settings,
                    walls = walls,
                    screenW = screen.x,
                    screenH = screen.y,
                    topPadding = padding,
                    onToggleRotation = { enabled ->
                        repo.updateSettings { it.copy(rotationEnabled = enabled) }
                        RotationScheduler.sync(context)
                        repo.log(if (enabled) "已开启自动轮换" else "已暂停自动轮换")
                    },
                    onToggleShuffle = { shuffle ->
                        repo.updateSettings { it.copy(shuffle = shuffle) }
                    },
                    onSelectTarget = { target ->
                        repo.updateSettings { it.copy(target = target) }
                        repo.log("轮换目标切换为: ${target.label}")
                    },
                    onSelectInterval = { interval ->
                        repo.updateSettings { it.copy(interval = interval) }
                        RotationScheduler.sync(context)
                        repo.log("轮换频率切换为: ${interval.label}")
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
                                busyText = "正在重排 ${idx + 1} / ${snapshot.size}…"
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val thumb = WallpaperRenderer.decodeThumbnail(wall.originalPath, maxEdge = 180)
                                        val framing = try {
                                            SmartFramingEngine.analyze(thumb, phoneAspect, currentSettings.defaultFitPolicy)
                                        } finally {
                                            thumb.recycle()
                                        }
                                        val updated = wall.copy(
                                            fitMode = framing.recommendedMode,
                                            backdropStyle = currentSettings.defaultBackdropStyle,
                                            cropOffsetX = framing.cropOffsetX,
                                            cropOffsetY = framing.cropOffsetY,
                                            desaturateAmount = currentSettings.defaultDesaturate,
                                            seamSoften = currentSettings.defaultSeamSoften,
                                            autoReason = framing.reason,
                                            renderVersion = wall.renderVersion + 1,
                                        )
                                        WallpaperRenderer.renderAndSaveFull(context, updated, File(updated.renderedPath))
                                        repo.updateWall(updated)
                                    }.onFailure { e ->
                                        repo.log("重排失败 ${wall.displayName}: ${e.message}")
                                    }
                                }
                            }
                            busyText = null
                            repo.log("已完成 ${snapshot.size} 张图片重新渲染")
                        }
                    },
                    onExportAll = {
                        scope.launch {
                            val snapshot = repo.walls.value
                            var okCount = 0
                            snapshot.forEachIndexed { idx, wall ->
                                busyText = "正在导出 ${idx + 1} / ${snapshot.size}…"
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        WallpaperRenderer.exportToGallery(context, wall)
                                    }.isSuccess
                                }
                                if (ok) okCount++
                            }
                            busyText = null
                            repo.log("批量导出完成: $okCount / ${snapshot.size} 张 -> Pictures/FrameShift")
                        }
                    },
                    onClearLogs = { repo.clearLogs() },
                )
            }
        }
    }
}

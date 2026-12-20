package com.frameshift.wallpaper.model

import android.app.WallpaperManager
import kotlinx.serialization.Serializable

@Serializable
enum class FitMode(val label: String) {
    SMART_CROP("智能裁切"),
    PAD("缩放留边"),
}

@Serializable
enum class ImportFitPolicy(val label: String) {
    AUTO("自动判断"),
    FORCE_PAD("强制留边"),
    FORCE_CROP("强制裁切"),
}

@Serializable
enum class BackdropStyle(val label: String) {
    VERTICAL_GRADIENT("双色渐变"),
    SOLID("低饱和纯色"),
    BLUR_SCRIM("柔焦蒙版"),
}

@Serializable
enum class RotationTarget(val label: String, val flag: Int) {
    BOTH("桌面+锁屏", WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
    LOCK("仅锁屏", WallpaperManager.FLAG_LOCK),
    SYSTEM("仅桌面", WallpaperManager.FLAG_SYSTEM),
}

@Serializable
enum class RotationInterval(val label: String, val intervalMs: Long) {
    MIN_5("5 分钟", 5 * 60_000L),
    MIN_15("15 分钟", 15 * 60_000L),
    MIN_30("30 分钟", 30 * 60_000L),
    HOUR_1("1 小时", 60 * 60_000L),
    HOUR_3("3 小时", 3 * 60 * 60_000L),
    DAY_1("每天", 24 * 60 * 60_000L),
    SCREEN_OFF("每次熄屏", 0L),
    UNLOCK("每次解锁", 0L),
    ;

    val isTimed: Boolean get() = intervalMs > 0L
}

@Serializable
data class WallRecipe(
    val id: String,
    val originalPath: String,
    val renderedPath: String,
    val displayName: String,
    val srcWidth: Int,
    val srcHeight: Int,
    val fitMode: FitMode,
    val backdropStyle: BackdropStyle = BackdropStyle.VERTICAL_GRADIENT,
    /** Inner scale factor in PAD mode (0.60..1.00). 0.92 gives gallery breathing room. */
    val contentScale: Float = 0.92f,
    /** Normalized pan offset in SMART_CROP mode (-1..1). */
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    /** Normalized vertical position offset in PAD mode (-1..1). 0 = centered. */
    val padOffsetY: Float = 0.06f,
    val topColorArgb: Int,
    val bottomColorArgb: Int,
    val solidColorArgb: Int,
    /** 0.0 = raw sampled hue, 0.25 = softly muted (default). */
    val desaturateAmount: Float = 0.25f,
    val blurRadius: Float = 0.72f,
    val scrimAlpha: Float = 0.28f,
    val seamSoften: Boolean = true,
    val enabled: Boolean = true,
    val autoReason: String = "",
    val addedAt: Long = System.currentTimeMillis(),
    val lastShownAt: Long = 0L,
    val renderVersion: Int = 1,
)

@Serializable
data class AppSettings(
    val rotationEnabled: Boolean = false,
    val interval: RotationInterval = RotationInterval.MIN_15,
    val target: RotationTarget = RotationTarget.BOTH,
    val shuffle: Boolean = false,
    val lastWallId: String? = null,
    val lastRotatedAt: Long = 0L,
    val nextRotationAt: Long = 0L,
    val defaultFitPolicy: ImportFitPolicy = ImportFitPolicy.AUTO,
    val defaultBackdropStyle: BackdropStyle = BackdropStyle.VERTICAL_GRADIENT,
    val defaultDesaturate: Float = 0.25f,
    val defaultSeamSoften: Boolean = true,
)

package elfy.tipsy.muse.model

import android.app.WallpaperManager
import androidx.annotation.StringRes
import elfy.tipsy.muse.R
import kotlinx.serialization.Serializable

@Serializable
enum class PickerMode(@StringRes val labelRes: Int) {
    SYSTEM(R.string.picker_mode_system),
    EMBEDDED(R.string.picker_mode_embedded),
}

@Serializable
enum class LibraryLayoutMode(@StringRes val labelRes: Int) {
    WATERFALL(R.string.library_layout_waterfall),
    CAROUSEL(R.string.library_layout_carousel),
}

@Serializable
enum class FitMode(@StringRes val labelRes: Int) {
    SMART_CROP(R.string.fit_mode_crop),
    PAD(R.string.fit_mode_pad),
}

@Serializable
enum class ImportFitPolicy(@StringRes val labelRes: Int) {
    AUTO(R.string.policy_auto),
    FORCE_PAD(R.string.policy_pad),
    FORCE_CROP(R.string.policy_crop),
}

@Serializable
enum class BackdropStyle(@StringRes val labelRes: Int) {
    VERTICAL_GRADIENT(R.string.backdrop_gradient),
    SOLID(R.string.backdrop_solid),
    BLUR_SCRIM(R.string.backdrop_blur),
}

@Serializable
enum class RotationTarget(@StringRes val labelRes: Int, val flag: Int) {
    BOTH(R.string.target_both, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
    LOCK(R.string.target_lock, WallpaperManager.FLAG_LOCK),
    SYSTEM(R.string.target_system, WallpaperManager.FLAG_SYSTEM),
}

@Serializable
enum class RotationInterval(@StringRes val labelRes: Int, val intervalMs: Long) {
    MIN_5(R.string.interval_5m, 5 * 60_000L),
    MIN_15(R.string.interval_15m, 15 * 60_000L),
    MIN_30(R.string.interval_30m, 30 * 60_000L),
    HOUR_1(R.string.interval_1h, 60 * 60_000L),
    HOUR_3(R.string.interval_3h, 3 * 60 * 60_000L),
    DAY_1(R.string.interval_1d, 24 * 60 * 60_000L),
    SCREEN_OFF(R.string.interval_screen_off, 0L),
    UNLOCK(R.string.interval_unlock, 0L),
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
    val contentScale: Float = 1.0f,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    val autoCropOffsetX: Float = cropOffsetX,
    val autoCropOffsetY: Float = cropOffsetY,
    val padOffsetY: Float = 0.06f,
    val roundedCorners: Boolean = true,
    val cornerRadius: Float = 0.06f,
    val rotationDegrees: Int = 0,
    val topColorArgb: Int,
    val bottomColorArgb: Int,
    val solidColorArgb: Int,
    val desaturateAmount: Float = 0.25f,
    val blurRadius: Float = 0.72f,
    val scrimAlpha: Float = 0.28f,
    val seamSoften: Boolean = true,
    val enabled: Boolean = true,
    val manualCrop: Boolean = false,
    val usedFaceDetector: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val lastShownAt: Long = 0L,
    val renderVersion: Int = 1,
    val contentHash: String? = null,
)

@Serializable
data class AppSettings(
    val rotationEnabled: Boolean = false,
    val interval: RotationInterval = RotationInterval.MIN_15,
    val target: RotationTarget = RotationTarget.BOTH,
    val separateTargets: Boolean = false,
    val shuffle: Boolean = false,
    val lastWallId: String? = null,
    val lastSystemWallId: String? = null,
    val lastLockWallId: String? = null,
    val lastRotatedAt: Long = 0L,
    val nextRotationAt: Long = 0L,
    val defaultFitPolicy: ImportFitPolicy = ImportFitPolicy.AUTO,
    val defaultBackdropStyle: BackdropStyle = BackdropStyle.VERTICAL_GRADIENT,
    val defaultDesaturate: Float = 0.25f,
    val defaultSeamSoften: Boolean = true,
    val defaultRoundedCorners: Boolean = true,
    val defaultCornerRadius: Float = 0.06f,
    val autoRotateLandscape: Boolean = false,
    val useAnimeFaceDetection: Boolean = true,
    val pickerMode: PickerMode = PickerMode.SYSTEM,
    val libraryLayoutMode: LibraryLayoutMode = LibraryLayoutMode.WATERFALL,
)

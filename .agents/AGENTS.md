# TipsyMuse Agent Guide

Lightweight personal Android wallpaper adapter and rotation app for Xiaomi HyperOS 4.0+ (Android 17 / SDK 37).

## Environment & Build

- **Project root**: `/home/vanitas/repo/TipsyMuse`
- **Package / Application ID**: `elfy.tipsy.muse`
- **SDK**: `compileSdk = 37.2`, `minSdk = 34`, `targetSdk = 37`, `abiFilters = ["arm64-v8a"]` (`versionName = "0.3.0"`, `versionCode = 4`)
- **UI**: Maven Central `top.yukonga.miuix.kmp:*:0.9.5-rc06` (`miuix-ui`, `miuix-preference`, `miuix-glass`, `miuix-icons-symbol`); fixed grayscale Monochrome palette (`applyMonochromeColors`, aligned with MarchOfTime) following system dark mode (no UI toggle), liquid glass bars/sheets (`GlassTopAppBar`, `GlassNavigationBar`, `GlassFloatingToolbar`, `GlassBottomSheet`), full-capsule buttons (`PillCornerRadius`), and harmonized 4-tier typography (`tipsyMuseTextStyles`: 19 / 15 / 13 / 11 sp)
- **Media picker core**: Vendored module `:t8rin:embedded-picker-core` (`t8rin/embedded-picker-core/`, Apache-2.0, derived from ImageToolbox/Chimera; zero M3/AppCompat/Coil)
- **Gradle**: `9.9.4`, AGP `9.5.3`, Kotlin `2.5.0`, JVM toolchain `25` (bytecode target `21`)
- **Build command**:
  ```bash
  ./gradlew :app:assembleDebug --offline
  ```
- **Install command** (requires awake/unlocked device on HyperOS USB install):
  ```bash
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```
- **Device baseline verified**: Xiaomi 17 (`25113PN0EC`), `1220×2656`, density `520`, HyperOS `OS4.0.8.0.XPCCNXM`.

## Architecture

- `model/Models.kt`: Serializable `WallRecipe`, `AppSettings`, and enum types mapped to `@StringRes`.
- `engine/AnimeFaceDetector.kt`: Bundled MIT-licensed `assets/models/lbpcascade_animeface.xml` (242 KB), pure Kotlin OpenCV LBP cascade detector with zero native runtime. Runs only during import/reprocess (zero overhead during rotation) and generates smooth head/shoulder importance maps; falls back to heuristic saliency when no face is detected.
- `engine/ColorExtractor.kt`: Quantized hue-bin dominant color extraction over top/bottom/side edge strips. Accepts optional face/subject mask to ignore foreground pixels, then mutes saturation for subtle, non-distracting backdrops.
- `engine/SmartFramingEngine.kt`: Slides an exact phone-aspect window across the blended saliency map (anime face importance + edge gradient) to decide `SMART_CROP` vs `PAD` and optimal crop offset.
- `engine/WallpaperRenderer.kt`: EXIF-aware decoder + full-resolution renderer (`VERTICAL_GRADIENT`, `SOLID`, `BLUR_SCRIM` via fast stack blur + vignette + optional seam softening). Outputs exact `WindowManager.maximumWindowMetrics.bounds` JPEG (`quality=96`).
- `engine/ImageStore.kt`: Validates static image allowlist (`jpg/jpeg/png/webp/heic/heif/avif/bmp`) and rejects GIF / animated WebP / animated AVIF-HEIF headers; copies originals read-only into `filesDir/originals/`, runs optional anime face detection, stores `autoCropOffsetX/Y`, and renders finished wallpapers to `filesDir/rendered/`.
- `data/WallRepository.kt`: Atomic JSON persistence (`library.json`, `settings.json`) and debug-only file/memory event logs (`BuildConfig.DEBUG`).
- `ui/LauncherIconRotator.kt`: Daily random launcher icon rotation (no UI toggle) across 8 `<activity-alias>` palettes on `MainActivity.onStop()`, keeping `LauncherOriginAbyss` on the first day and enabling the next alias before disabling the previous one (`DONT_KILL_APP`, `SharedPreferences("launcher_icon")`).
- `rotation/RotationEngine.kt`: Direct `WallpaperManager.setBitmap(..., null, false, flag)` supporting `BOTH`, `LOCK`, and `SYSTEM`, plus optional `separateTargets` independent home/lock draws (`lastSystemWallId` / `lastLockWallId`, 150ms apply guard, 1-step initial phase offset when sequential pointers start equal). Uses `AlarmManager.setExactAndAllowWhileIdle` (when allowed) + periodic `JobScheduler` fallback + `BootReceiver` + optional `ScreenEventService` (`specialUse`) for `SCREEN_OFF` / `UNLOCK`.

## Conventions & Guardrails

- **Icons**: All Compose UI icons must use `MiuixIcons.Symbol.*` via `rememberSymbolPainter` (`MiuixIcons.Symbol.Ok` for checkmarks, never `AuthenticityCheck`; Rotation tab uses `MiuixIcons.Symbol.MagicClone`). Notification `smallIcon` uses the monochrome Herrscher vector `R.drawable.ic_stat_tipsymuse` (`22dp` inside `24dp` viewport). Launcher icons use 8 Adaptive Icon variants (`mipmap-anydpi/ic_launcher_*.xml`, XML gradient `drawable/ic_launcher_bg_*.xml`, `432px` `drawable-nodpi/ic_launcher_fg_*.png` fitted to a `54dp` bounding circle inside `108dp`, shared vector `drawable/ic_launcher_monochrome.xml`), defaulting to `origin_abyss` (`LauncherOriginAbyss`) and rotating daily in `LauncherIconRotator`.
- **Editor**: Preview image intercepts drag gestures directly (`SMART_CROP` draws via `Canvas` with automatic axis lock, persists `manualCrop`, double-tap resets to `autoCropOffsetX/Y`; `PAD` drags vertical offset and double-tap centers to `0`; center snap gives haptic feedback). No overlay drag hint text.
- **Release signing**: Local `keystore/release.jks` + `keystore.properties` (both gitignored) with `enableV3Signing = true`, R8 shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`, `app/proguard-rules.pro`, `-dontobfuscate`). Build with `./gradlew :app:assembleRelease --offline` (ARM64-only, ~4.0 MB).
- **i18n & Copy**: All user-facing strings live in `res/values/strings.xml` (English) and `res/values-zh-rCN/strings.xml` (Simplified Chinese). Keep copy concise; avoid middle dot `·` and redundant parenthetical explanations.
- **Navigation**: `GlassNavigationBar` (2 tabs: Library / Rotation) and `GlassTopAppBar` (`miuix-glass` + `layerBackdrop`) for top-level tabs; `SettingsScreen` is a secondary screen opened from Library top bar; `BackHandler` required for secondary views (`EditorScreen`, `SettingsScreen`) and Library multi-select mode.
- **Library & Pickers**: Supports waterfall (3-column) and horizontal carousel deck layouts (preserving carousel position across Editor navigation). Pickers switch in Settings (`PickerMode.SYSTEM` default via Android Photo Picker; `PickerMode.EMBEDDED` optional `miuix` UI over `:embedded-picker-core` with zero-dependency `MediaThumbLoader`).
- **Debug logs**: Logging and the Settings log viewer must remain gated behind `BuildConfig.DEBUG`.
- **Licensing & CI**: Source code is Apache-2.0 (`LICENSE`, `NOTICE`, including vendored `:t8rin:embedded-picker-core` under Apache-2.0 and `lbpcascade_animeface.xml` under MIT). Launcher/notification icon assets are excluded from Apache-2.0 under the *Honkai Impact 3rd* Fanwork Guideline V3.0 (`ASSETS_LICENSE.md`; keep `© 米哈游版权所有` legal notice in `app_icon_about_body`). CI workflows live in `.github/workflows/` (`verify.yml` and `release.yml`, JDK 25).
- **HyperOS 4.0 findings**: Unlike Xiaomi Carousel (`CropWallpaperTask` caps custom wallpapers at `HEIGHT=1920`, observed as `mCropHint=881x1918`), `WallpaperManager.setBitmap` preserves full `1220×2656` and supports independent `FLAG_LOCK` changes even while screen-off and locked.

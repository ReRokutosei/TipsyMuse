# Tipsy Muse (微醺缪斯)

A lightweight personal Android wallpaper adapter and rotation app with native `miuix` UI (`minSdk = 34`, `targetSdk = 37`).

## Why

On Xiaomi HyperOS, the built-in Wallpaper Carousel center-crops local images aggressively and downscales custom wallpapers to 1920px height (`881×1918` on a `1220×2656` display). Tipsy Muse uses standard `WallpaperManager.setBitmap` with dynamic `WindowManager.maximumWindowMetrics.bounds` rendering for full-resolution output, anime-face-aware framing, muted backdrops, and independent home/lock rotation.

## Features

- **Anime Face Detection & Smart Framing**: Bundled MIT-licensed `lbpcascade_animeface.xml` (242 KB) with a pure Kotlin OpenCV LBP cascade detector (zero native runtime). Runs locally during import and re-adaptation only; prioritizes detected faces, hair, and shoulders and falls back to edge/saturation heuristics when no face is found.
- **Subtle Backdrops**:
  - **Gradient** (default): Muted vertical two-color gradient sampled from top/bottom edges with dithering and faint vignette.
  - **Solid**: Muted border dominant color.
  - **Blur**: Stack-blurred proxy backdrop with soft scrim.
- **Monochrome Theme & Liquid Glass UI**: Automatic light/dark Monochrome palette following system mode (no UI toggle), `miuix-glass` top/bottom bars, dropdowns, dialogs, and bottom sheets, full-capsule pill buttons, and a 4-tier typographic scale tuned for larger system font sizes.
- **Library Layouts & Multi-Select**: 2-tab layout (**Library** / **Rotation**) with **Settings** as a secondary screen. Switch between a 3-column staggered waterfall grid and a horizontal carousel deck (preserves position across Editor navigation). Long-press to enter multi-select mode.
- **Switchable Static-Only Photo Picker**:
  - Accepts static image formats only (`jpg / jpeg`, `png`, `webp`, `heic / heif`, `avif`, `bmp`), rejecting GIFs, animated WebP, and animated AVIF/HEIF sequences at import with a skipped-count toast.
  - Defaults to Android's zero-permission System Photo Picker; optionally switch in Settings to the built-in `miuix` picker backed by `:t8rin:embedded-picker-core` (SQL MIME filtering, album chips, file size & format badges, sort/group sheet, pinch-to-zoom, drag-select, fast scroller, fullscreen preview pager, 50-item cap).
- **Direct-Drag Preview Editor**: Phone-aspect live preview with toggleable lockscreen clock guide. Drag the preview directly to adjust crop (axis-locked automatically, persists `Manual crop` label on save) or pad vertical offset; center snap with haptic feedback, double-tap to reset crop back to the stored auto-framing anchor (`autoCropOffsetX/Y`) or pad back to center.
- **Full-Resolution Rotation**: Recipe-based linkage (`originals/` read-only, `rendered/` exact device resolution). Supports Home+Lock (synced or independent `separateTargets` draws with per-target pointers and 1-step sequential initial offset), Lock only, or Home only via a stepped interval slider (`5 min / 15 min / 30 min / 1 h / 3 h / 1 d / Screen off / Unlock`), absolute next-run time, shuffle, and side-by-side exact-alarm / battery shortcuts.
- **Daily Rotating Launcher Icons**: 8 Adaptive Icon palettes (`54dp` safe-zone foreground, XML linear gradients, shared monochrome vector) and matching monochrome notification vector. Defaults to **Origin Abyss** on the first day and rotates daily at random on backgrounding (no UI toggle).
- **Bilingual UI & Debug Logs**: English (`values/strings.xml`) and Simplified Chinese (`values-zh-rCN/strings.xml`). Event logs and viewer are gated behind `BuildConfig.DEBUG`.

## Build

Requires Android SDK 37.2 and JDK 25. Dependencies resolve from Maven Central (`top.yukonga.miuix.kmp:*:0.9.5-rc06`). `:t8rin:embedded-picker-core` is vendored in-repo under Apache-2.0.

```bash
# Debug (ARM64-only, logs enabled)
./gradlew :app:assembleDebug --offline

# Release (ARM64-only, R8 shrunk ~4.0 MB, APK Signature Scheme v3, requires gitignored keystore.properties)
./gradlew :app:assembleRelease --offline
adb install -r app/build/outputs/apk/release/app-release.apk
```

## Debug Demo Mode

Debug builds include an isolated demo mode backed by `cacheDir/demo_mode/` (it never modifies `filesDir/library.json` or `filesDir/settings.json`). Assets are processed through the real `ImageStore` / `SmartFramingEngine` / `WallpaperRenderer` pipeline once and cached across launches.

```bash
# Default scene: waterfall library
adb shell am start -n elfy.tipsy.muse/.MainActivity --ez demo true

# Open a specific scene: library | carousel | rotation | editor | settings
adb shell am start -n elfy.tipsy.muse/.MainActivity --ez demo true --es demo_scene carousel
```

> `.LauncherOriginAbyss` can also be used on day 1 before daily launcher icon rotation switches aliases; `.MainActivity` is always enabled and exported.

> Demo images under `app/src/debug/assets/demo/` (excluded from release APKs and the Apache-2.0 license) are official *Honkai Impact 3rd* wallpapers — Captains can obtain the originals in the MiYouShe app (`工具箱 → 游戏壁纸`). © 米哈游版权所有。《崩坏3》素材的权利归米哈游所有，其他内容的相关权利、利益均归各自所有者享有。

## Screenshots

### 中文

<div align="center">
  <img src="images/zh_library.webp" alt="图库（瀑布流）" width="24%">
  <img src="images/zh_carousel.webp" alt="图库（轮播）" width="24%">
  <img src="images/zh_editor.webp" alt="适配预览编辑器" width="24%">
  <img src="images/zh_rotation.webp" alt="轮换设置" width="24%">
</div>

### English

<div align="center">
  <img src="images/en_library.webp" alt="Library (Waterfall)" width="24%">
  <img src="images/en_carousel.webp" alt="Library (Carousel)" width="24%">
  <img src="images/en_editor.webp" alt="Preview Editor" width="24%">
  <img src="images/en_rotation.webp" alt="Rotation Settings" width="24%">
</div>

## License

- Source code: [Apache License 2.0](../LICENSE) (see also [NOTICE](../NOTICE) for `:t8rin:embedded-picker-core` and `lbpcascade_animeface.xml`).
- Launcher and notification icon assets: **excluded** from the Apache-2.0 License. This is a personal, non-commercial project not affiliated with miHoYo / HoYoverse.
  > © 米哈游版权所有。《崩坏3》素材的权利归米哈游所有，其他内容的相关权利、利益均归各自所有者享有。
  See [ASSETS_LICENSE.md](../ASSETS_LICENSE.md) for full details and restrictions.

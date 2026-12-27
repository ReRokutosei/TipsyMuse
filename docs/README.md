<div align="center">

# Tipsy Muse

A lightweight personal Android wallpaper adapter and rotation app with native `miuix` UI.

<p>
  <img alt="Release" src="https://img.shields.io/github/v/release/ReRokutosei/TipsyMuse?style=for-the-badge" />
  <img alt="License" src="https://img.shields.io/badge/License-Apache%202.0-238636?style=for-the-badge&logo=apache&logoColor=white" />
  <img alt="Android 14+" src="https://img.shields.io/badge/Android-14%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" />
</p>

<p><strong>English | <a href="README_CN.md">简体中文</a></strong></p>

</div>

## Why

On Xiaomi HyperOS, the built-in Wallpaper Carousel center-crops local images aggressively and downscales custom wallpapers to 1920px height (`881×1918` on a `1220×2656` display). Tipsy Muse uses standard `WallpaperManager.setBitmap` with dynamic `WindowManager.maximumWindowMetrics.bounds` rendering for full-resolution output, anime-face-aware framing, muted backdrops, and independent home/lock rotation.

## Screenshots

<div align="center">
  <img src="images/en_library.webp" alt="Library (Waterfall)" width="24%">
  <img src="images/en_carousel.webp" alt="Library (Carousel)" width="24%">
  <img src="images/en_editor.webp" alt="Preview Editor" width="24%">
  <img src="images/en_rotation.webp" alt="Rotation Settings" width="24%">
</div>

## Features

- **Anime Face Detection & Smart Framing**: Bundled MIT-licensed `lbpcascade_animeface.xml` (242 KB) with a pure Kotlin OpenCV LBP cascade detector (zero native runtime). Runs locally during import and re-adaptation only; prioritizes detected faces, hair, and shoulders and falls back to edge/saturation heuristics when no face is found.
- **Subtle Backdrops**:
  - **Gradient** (default): Muted vertical two-color gradient sampled from top/bottom edges with dithering and faint vignette.
  - **Solid**: Muted border dominant color.
  - **Blur**: Stack-blurred proxy backdrop with soft scrim.
- **Monochrome Theme & Liquid Glass UI**: Automatic light/dark Monochrome palette following system mode, `miuix-glass` top/bottom bars, dropdowns, dialogs, and bottom sheets, full-capsule pill buttons, and a 4-tier typographic scale tuned for larger system font sizes.
- **Library Layouts & Multi-Select**: 2-tab layout (**Library** / **Rotation**) with **Settings** as a secondary screen. Switch between a 3-column staggered waterfall grid and a horizontal carousel deck. Long-press to enter multi-select mode.
- **Switchable Static-Only Photo Picker**: Accepts static formats only (`jpg / jpeg`, `png`, `webp`, `heic / heif`, `avif`, `bmp`). Defaults to Android's zero-permission System Photo Picker, with an optional built-in `miuix` picker backed by `:t8rin:embedded-picker-core`.
- **Direct-Drag Preview Editor**: Phone-aspect live preview with toggleable lockscreen clock guide. Drag to adjust crop or pad vertical offset; center snap with haptic feedback, double-tap to reset.
- **Full-Resolution Rotation**: Recipe-based linkage (`originals/` read-only, `rendered/` exact device resolution). Supports Home+Lock (synced or independent draws), Lock only, or Home only across stepped intervals (`5 min / 15 min / 30 min / 1 h / 3 h / 1 d / Screen off / Unlock`).
- **Daily Rotating Launcher Icons**: 8 Adaptive Icon palettes rotating daily on backgrounding (defaults to **Origin Abyss** on day one).
- **Bilingual UI & Debug Logs**: English and Simplified Chinese. Event logs and viewer stay gated behind `BuildConfig.DEBUG`.

## Debug Demo Mode

Debug builds include an isolated Demo Mode (`app/src/debug/`, excluded from release APKs) that processes sample wallpapers into `cacheDir/demo_mode/` without touching your real library or settings:

```bash
adb shell am start -n elfy.tipsy.muse/.MainActivity --ez demo true --es demo_scene library
# Scenes: library | carousel | rotation | editor | settings
```

Demo images under `app/src/debug/assets/demo/` (excluded from release APKs and the Apache-2.0 license) are official *Honkai Impact 3rd* wallpapers — Captains can obtain the originals in the MiYouShe app (`工具箱 → 游戏壁纸`).

## Build

Requires Android SDK 37.2 and JDK 25. Dependencies resolve from Maven Central (`top.yukonga.miuix.kmp:*:0.9.5-rc06`). `:t8rin:embedded-picker-core` is vendored in-repo under Apache-2.0.

```bash
# Debug (ARM64-only, logs enabled)
./gradlew :app:assembleDebug

# Release (ARM64-only, R8 shrinking with -dontobfuscate, requires gitignored keystore.properties)
./gradlew :app:assembleRelease
```

## License

- Source code: [Apache License 2.0](../LICENSE) (see also [NOTICE](../NOTICE) for `:t8rin:embedded-picker-core` and `lbpcascade_animeface.xml`).
- Launcher/notification icons and debug demo wallpapers: **excluded** from the Apache-2.0 license. This is a personal, non-commercial project not affiliated with miHoYo / HoYoverse.
  > © miHoYo. All rights reserved. All rights to *Honkai Impact 3rd* materials belong to miHoYo, and all other rights and interests belong to their respective owners.
  See [ASSETS_LICENSE.md](../ASSETS_LICENSE.md) for full details and restrictions.

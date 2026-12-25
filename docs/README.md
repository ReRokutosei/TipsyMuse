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

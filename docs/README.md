# Tipsy Muse (微醺缪斯)

A lightweight personal Android wallpaper adapter and rotation app designed for HyperOS 4.0+ (Android 17) with native `miuix` UI.

## Why

Xiaomi's built-in Wallpaper Carousel center-crops local images aggressively and downscales custom wallpapers to 1920px height (`881×1918` on a `1220×2656` display). Tipsy Muse replaces that pipeline with full-resolution rendering, subject-aware framing, subtle muted backdrops, and independent desktop/lockscreen rotation.

## Features

- **Smart Framing (ONNX + Heuristic)**: Uses bundled `u2netp.onnx` (4.4 MB, via ONNX Runtime) to detect salient subjects on-device during import. Automatically recommends **Smart Crop** or **Pad**, and masks foreground pixels out when sampling backdrop colors.
- **Subtle Backdrops**:
  - **Gradient** (default): Muted vertical two-color gradient sampled from top/bottom edges with dithering and faint vignette.
  - **Solid**: Muted border dominant color.
  - **Blur**: Stack-blurred proxy backdrop with soft scrim.
- **Monochrome Theme & Liquid Glass UI**: Automatic light/dark Monochrome palette (aligned with MarchOfTime, no manual toggle), `miuix-glass` top/bottom bars, floating toolbar, and bottom sheets, full-capsule pill buttons, and a 4-tier typographic scale tuned for larger system font sizes.
- **Library Layouts & Multi-Select**: Switch between a 3-column staggered waterfall grid and a stacked horizontal carousel deck (remembers position when returning from the editor). Long-press any item to enter multi-select mode with top bar Cancel, Select All, and Delete actions.
- **Switchable Photo Picker**: Defaults to Android's zero-permission System Photo Picker; optionally switch in Settings to the built-in `miuix` picker backed by `:embedded-picker-core` (album chips, file size & format badges, centered selection numbers, sort/group sheet, pinch-to-zoom, drag-select, fast scroller, fullscreen preview pager, 50-item cap, zero extra dependencies).
- **Preview Editor**: Phone-aspect live preview with toggleable lockscreen clock guide, crop/scale/offset sliders, backdrop muting, and soft shadow.
- **Full-Resolution Rotation**: Recipe-based linkage (`originals/` read-only, `rendered/` exact device resolution). Supports Home+Lock (synced or independent `separateTargets` draws with per-target pointers and an automatic 1-step sequential initial offset), Lock only, or Home only via a stepped interval slider (`5 min / 15 min / 30 min / 1 h / 3 h / 1 d / Screen off / Unlock`), plus shuffle and side-by-side exact-alarm / battery shortcuts.
- **Bilingual UI**: English (`values/strings.xml`) and Simplified Chinese (`values-zh-rCN/strings.xml`).
- **Debug-only Logs**: Event log storage and viewer are enabled only in debug builds.

## Build

Requires Android SDK 37.2, JDK 25, and sibling `../miuix`. (`t8rin/embedded-picker-core` is vendored in-repo under Apache-2.0.)

```bash
# Debug (ARM64-only, logs enabled)
./gradlew :app:assembleDebug --offline

# Release (ARM64-only, APK Signature Scheme v3, requires gitignored keystore.properties)
./gradlew :app:assembleRelease --offline
adb install -r app/build/outputs/apk/release/app-release.apk
```

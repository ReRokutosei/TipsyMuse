# FrameShift

A lightweight personal Android wallpaper adapter and rotation app designed for HyperOS 4.0+ (Android 17) with native `miuix` UI.

## Why

Xiaomi's built-in Wallpaper Carousel center-crops local images aggressively and downscales custom wallpapers to 1920px height (`881×1918` on a `1220×2656` display). FrameShift replaces that pipeline with full-resolution rendering, subject-aware framing, subtle muted backdrops, and independent desktop/lockscreen rotation.

## Features

- **Smart Framing (ONNX + Heuristic)**: Uses bundled `u2netp.onnx` (4.4 MB, via ONNX Runtime) to detect salient subjects on-device during import. Automatically recommends **Smart Crop** or **Pad**, and masks foreground pixels out when sampling backdrop colors.
- **Subtle Backdrops**:
  - **Gradient** (default): Muted vertical two-color gradient sampled from top/bottom edges with dithering and faint vignette.
  - **Solid**: Muted border dominant color.
  - **Blur**: Stack-blurred proxy backdrop with soft scrim.
- **Preview Editor**: Phone-aspect live preview with toggleable lockscreen clock guide, crop/scale/offset sliders, backdrop muting, and soft shadow. Edge back gesture returns to Library.
- **Library Multi-Select**: Long-press any item to enter multi-select mode with top bar Cancel, Select All, and Delete actions.
- **Full-Resolution Rotation**: Recipe-based linkage (`originals/` read-only, `rendered/` exact device resolution). Supports Home+Lock, Lock only, or Home only at `5 min / 15 min / 30 min / 1 h / 3 h / 1 d / Screen off / Unlock` intervals, plus shuffle and gallery export (`Pictures/FrameShift/`).
- **Bilingual UI**: English (`values/strings.xml`) and Simplified Chinese (`values-zh-rCN/strings.xml`).
- **Debug-only Logs**: Event log storage and viewer are enabled only in debug builds.

## Build

Requires Android SDK 37.2, JDK 25, and the sibling `../miuix` checkout.

```bash
# Debug (ARM64-only, logs enabled)
./gradlew :app:assembleDebug --offline

# Release (ARM64-only, APK Signature Scheme v3, requires gitignored keystore.properties)
./gradlew :app:assembleRelease --offline
adb install -r app/build/outputs/apk/release/app-release.apk
```

## Notes

- For reliable long-interval background rotation on HyperOS, set battery saver to **Unrestricted** and allow **Autostart** in system app info.
- Launcher icon adapted from a free icon (`star_1826485.png` from www.magnific.com) with Android adaptive safe-zone padding.
- `u2netp.onnx` sourced from `danielgatis/rembg` release `v0.0.0`.

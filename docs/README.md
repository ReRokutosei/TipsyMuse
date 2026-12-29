<div align="center">

<img src="../app/src/main/res/drawable-nodpi/ic_launcher_fg_ego_pearl.png" alt="logo" width="150">

Lightweight Android wallpaper adapter and full-resolution rotation app built with native Miuix.

<p>
  <img alt="Release" src="https://img.shields.io/github/v/release/ReRokutosei/TipsyMuse?style=for-the-badge" />
  <img alt="License" src="https://img.shields.io/badge/License-Apache%202.0-238636?style=for-the-badge&logo=apache&logoColor=white" />
  <img alt="Android 14+" src="https://img.shields.io/badge/Android-14%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" />
</p>

<p><strong>English | <a href="README_CN.md">简体中文</a></strong></p>

</div>

## Overview

Because ~~the notoriously frustrating~~ Xiaomi Wallpaper Carousel aggressively center-crops local images and downscales custom wallpapers to 1920px height, Tipsy Muse was born.

Tipsy Muse pairs anime-face-aware framing with muted backdrops, supports independent home and lock screen queues, and renders wallpapers at your screen's native resolution.

## UI Preview

<div align="center">
  <img src="images/en_library.webp" alt="Library waterfall" width="24%">
  <img src="images/en_carousel.webp" alt="Library carousel" width="24%">
  <img src="images/en_editor.webp" alt="Preview editor" width="24%">
  <img src="images/en_rotation.webp" alt="Rotation settings" width="24%">
</div>

## Features

- **Smart Framing**: Built-in local pure Kotlin anime face detector that prioritizes faces, hair, and shoulders, falling back to edge and saturation heuristics when no face is found.
- **Backdrop Fill**: Offers gradient, solid, and blur fill modes. The default vertical gradient samples top and bottom edges with reduced saturation; solid extracts a muted border tone; blur softens the background with StackBlur.
- **Theme and Color**: Automatically follows system light and dark mode with Miuix liquid glass surfaces and a monochrome palette.
- **Library**: Switch between waterfall and carousel views, with long-press multi-select.
- **Picker**: Accepts static image formats only. Defaults to the zero-permission system picker, with an optional built-in picker in Settings.
- **Direct-Drag Preview**: Phone-aspect live preview with a toggleable lockscreen clock guide. Drag vertically to adjust crop or padding offset with center haptic snap, and double-tap to reset.
- **Rotation**: Keeps originals read-only, supporting synced or independent home and lock screen draws, lock-only or home-only rotation, and timed, screen-off, or unlock triggers.

## Building from Source

Building requires JDK 25, Android SDK 37.2, and Gradle Wrapper.

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Release builds enable R8 code and resource shrinking with `-dontobfuscate`, reading signing credentials from a gitignored `keystore.properties`.

## License and Attributions

- **Source Code**: Licensed under [Apache License 2.0](../LICENSE). See [NOTICE](../NOTICE) for `embedded-picker-core` and `lbpcascade_animeface.xml`.
- **Dependencies**: [Miuix](https://github.com/compose-miuix-ui/miuix), Kotlin, `kotlinx.coroutines`, `kotlinx.serialization`, and AndroidX / Jetpack Compose, all under Apache License 2.0.
- **Icons and Sample Wallpapers**: Launcher icons, notification icons, and debug sample wallpapers are excluded from the Apache 2.0 license. Sample wallpapers are official *Honkai Impact 3rd* wallpapers available in the MiYouShe app under Toolbox and Game Wallpapers, kept strictly under the debug directory. This is a personal non-commercial project unaffiliated with miHoYo or HoYoverse. See [ASSETS_LICENSE.md](../ASSETS_LICENSE.md) for details.
  > © miHoYo. All rights reserved. All rights to *Honkai Impact 3rd* materials belong to miHoYo, and all other rights and interests belong to their respective owners.

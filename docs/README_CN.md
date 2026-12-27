<div align="center">

# 微醺缪斯

轻量级 Android 壁纸智能适配与全分辨率轮换工具，基于原生 `miuix` 界面构建。

<p>
  <img alt="Release" src="https://img.shields.io/github/v/release/ReRokutosei/TipsyMuse?style=for-the-badge" />
  <img alt="License" src="https://img.shields.io/badge/License-Apache%202.0-238636?style=for-the-badge&logo=apache&logoColor=white" />
  <img alt="Android 14+" src="https://img.shields.io/badge/Android-14%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" />
</p>

<p><strong><a href="README.md">English</a> | 简体中文</strong></p>

</div>

## 为什么做这个

在小米 HyperOS 上，系统壁纸轮播会对本地图片进行较激进的居中裁切，并将自定义壁纸压低至 1920px 高度（在 `1220×2656` 屏幕上仅 `881×1918`）。微醺缪斯直接使用标准 `WallpaperManager.setBitmap` 与动态 `WindowManager.maximumWindowMetrics.bounds` 输出全分辨率壁纸，同时提供动漫人脸优先构图、克制的低饱和背景填充以及桌面/锁屏独立轮换。

## 界面预览

<div align="center">
  <img src="images/zh_library.webp" alt="图库（瀑布流）" width="24%">
  <img src="images/zh_carousel.webp" alt="图库（轮播）" width="24%">
  <img src="images/zh_editor.webp" alt="适配预览编辑器" width="24%">
  <img src="images/zh_rotation.webp" alt="轮换设置" width="24%">
</div>

## 主要功能

- **动漫人脸检测与智能构图**：内置 MIT 协议的 `lbpcascade_animeface.xml`（242 KB）纯 Kotlin LBP 检测器，零原生库依赖。仅在导入和重新适配时本地运行；优先保留人脸、头发与肩部，未识别到时回退至边缘/饱和度启发式算法。
- **克制的背景填充**：
  - **渐变**（默认）：采样上下边缘并降低饱和度生成双色纵向渐变，带抖动防断层与柔和暗角。
  - **纯色**：低饱和边框主色调。
  - **模糊**：StackBlur 代理模糊背景与柔化遮罩。
- **黑白灰 Monochrome 主题与液态玻璃界面**：自动跟随系统深浅色，采用 `miuix-glass` 顶栏/底栏、菜单与弹窗，全胶囊按钮与适配大字体的 4 级字号体系。
- **双视图图库与多选管理**：**图库 / 轮换**双标签布局，支持三列瀑布流与横向轮播卡片切换；长按进入多选。
- **可切换的静态图选择器**：仅接收静态格式（`jpg / jpeg`、`png`、`webp`、`heic / heif`、`avif`、`bmp`）。默认使用零权限系统 Photo Picker，可在设置中切换为基于 `:t8rin:embedded-picker-core` 的内置 `miuix` 选择器。
- **直拖预览编辑器**：手机比例实时预览与可开关的锁屏时钟参考线；直接拖拽调整裁切或留边纵向偏移，居中吸附震动反馈，双击还原。
- **全分辨率独立轮换**：原图只读保存、渲染图精确匹配屏幕分辨率。支持桌面与锁屏同步或独立抽取、仅锁屏、仅桌面，以及多档间隔（`5 分钟 / 15 分钟 / 30 分钟 / 1 小时 / 3 小时 / 1 天 / 熄屏时 / 解锁时`）。
- **每日随机轮换启动器图标**：8 套 Adaptive Icon 配色，首日默认 **Origin Abyss**，之后按日自动轮换。
- **中英文双语与调试日志**：日志与查看器仅在 `BuildConfig.DEBUG` 下启用。

## 调试演示模式

Debug 构建内置完全隔离的演示模式（位于 `app/src/debug/`，不进入 Release 包），演示数据存储在 `cacheDir/demo_mode/`，不会改动你的真实壁纸库或设置：

```bash
adb shell am start -n elfy.tipsy.muse/.MainActivity --ez demo true --es demo_scene library
# 可选场景：library | carousel | rotation | editor | settings
```

演示模式与截图所用示例图（位于 `app/src/debug/assets/demo/`，不包含在 Release 包与 Apache-2.0 许可内）取自米游社官方公开壁纸《崩坏3》（舰长可在米游社 App 内前往【工具箱】-【游戏壁纸】获取原图）。

## 构建

需要 Android SDK 37.2 与 JDK 25，依赖均从 Maven Central 解析（`top.yukonga.miuix.kmp:*:0.9.5-rc06`）。`:t8rin:embedded-picker-core` 以 Apache-2.0 随仓库内置。

```bash
# Debug（仅 ARM64，开启调试日志）
./gradlew :app:assembleDebug

# Release（仅 ARM64，R8 压缩且保留 -dontobfuscate，需配置被忽略的 keystore.properties）
./gradlew :app:assembleRelease
```

## 许可证

- 源代码：**Apache License 2.0**（另见 [NOTICE](../NOTICE) 中关于 `:t8rin:embedded-picker-core` 与 `lbpcascade_animeface.xml` 的说明）。
- 启动器/通知图标及调试示例壁纸：**不包含**在 Apache-2.0 开源许可范围内。本项目为个人非商业项目，与米哈游（miHoYo / HoYoverse）无任何官方关联。
  > © 米哈游版权所有。《崩坏3》素材的权利归米哈游所有，其他内容的相关权利、利益均归各自所有者享有。
  详见 [ASSETS_LICENSE.md](../ASSETS_LICENSE.md)。

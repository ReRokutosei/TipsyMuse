<div align="center">

<img src="../app/src/main/res/drawable-nodpi/ic_launcher_fg_ego_pearl.png" alt="logo" width="200">

轻量级 Android 壁纸适配和全分辨率轮换工具，基于原生 Miuix 界面构建。

<p>
  <img alt="Release" src="https://img.shields.io/github/v/release/ReRokutosei/TipsyMuse?style=for-the-badge" />
  <img alt="License" src="https://img.shields.io/badge/License-Apache%202.0-238636?style=for-the-badge&logo=apache&logoColor=white" />
  <img alt="Android 14+" src="https://img.shields.io/badge/Android-14%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" />
</p>

<p><strong><a href="README.md">English</a> | 简体中文</strong></p>

</div>

## 概述

因为~~超级难用的~~小米画报的壁纸轮播会对本地图片进行激进的居中裁切，并将自定义壁纸压缩至 1920px 高度，因此才有了「微醺缪斯」。

「微醺缪斯」结合动漫人脸优先构图、低饱和背景填充，支持桌面锁屏独立队列轮换，并直接按当前屏幕实际分辨率输出壁纸。

## 界面预览

<div align="center">
  <img src="images/zh_library.webp" alt="图库瀑布流" width="24%">
  <img src="images/zh_carousel.webp" alt="图库轮播" width="24%">
  <img src="images/zh_editor.webp" alt="适配预览编辑器" width="24%">
  <img src="images/zh_rotation.webp" alt="轮换设置" width="24%">
</div>

## 功能

- **智能构图**：内置本地运行的纯 Kotlin 实现的动漫人脸检测器，构图优先保留人脸、头发和肩部，未检测到人脸时自动回退至边缘和饱和度启发式算法。
- **背景填充**：提供渐变、纯色和模糊三种留边填充模式。默认渐变采样上下边缘并降低饱和度；纯色提取边框主色调；模糊采用 StackBlur 柔化背景。
- **主题颜色**：自动跟随系统深浅色，miuix 液态玻璃材质，黑白灰颜色方案。
- **图库**：支持瀑布流和轮播卡片两种视图切换，长按进入多选模式。
- **选择器**：仅接收常见静态图片格式。默认使用零权限系统选择器，也可在设置中切换为内置图片选择器。
- **直拖预览**：按手机屏幕比例实时预览，可开启锁屏时钟参考；直接上下拖拽调整裁切或留边偏移，居中时触发震动吸附，双击还原。
- **轮换**：原图只读保存，支持桌面和锁屏同步或独立抽取、仅锁屏、仅桌面，支持按分钟、小时、天以及熄屏或解锁触发切换。

## 从源码构建

构建需要 JDK 25、Android SDK 37.2、Gradle Wrapper。

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Release 构建启用 R8 代码和资源压缩并保留 `-dontobfuscate`，本地签名读取未跟踪的 `keystore.properties`。

## 许可证和版权声明

- **源代码**：采用 [Apache License 2.0](../LICENSE) 开源，另见 [NOTICE](../NOTICE) 中关于 `embedded-picker-core` 和 `lbpcascade_animeface.xml` 的说明。
- **依赖**：[Miuix](https://github.com/compose-miuix-ui/miuix)、Kotlin、`kotlinx.coroutines`、`kotlinx.serialization` 和 AndroidX / Jetpack Compose，均采用 Apache License 2.0。
- **图标、示例壁纸**：启动器图标、通知图标和截图示例壁纸均不包含在 Apache 2.0 许可范围内。示例壁纸取自《崩坏3rd》官方公开壁纸，可前往米游社 App「工具箱」中的「游戏壁纸」获取原图，仅存放于调试目录。本项目为个人非商业项目，与米哈游无任何官方关联，详见 [ASSETS_LICENSE.md](../ASSETS_LICENSE.md)。
  > © 米哈游版权所有。《崩坏3rd》素材的权利归米哈游所有，其他内容的相关权利、利益均归各自所有者享有。

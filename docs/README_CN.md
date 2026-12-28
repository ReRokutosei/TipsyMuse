<div align="center">

# 微醺缪斯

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

在小米 HyperOS 上，系统壁纸轮播会对本地图片进行激进的居中裁切，并将自定义壁纸压缩至 1920px 高度。微醺缪斯直接按当前屏幕实际分辨率输出壁纸，结合动漫人脸优先构图、低饱和背景填充和桌面锁屏独立轮换，保证构图完整且画面清晰。

## 界面预览

<div align="center">
  <img src="images/zh_library.webp" alt="图库瀑布流" width="24%">
  <img src="images/zh_carousel.webp" alt="图库轮播" width="24%">
  <img src="images/zh_editor.webp" alt="适配预览编辑器" width="24%">
  <img src="images/zh_rotation.webp" alt="轮换设置" width="24%">
</div>

## 功能

- **动漫人脸检测、智能构图**：内置纯 Kotlin 实现的动漫人脸检测器，零原生库依赖，仅在导入和重新适配时本地运行。构图优先保留人脸、头发和肩部，未检测到人脸时自动回退至边缘和饱和度启发式算法。
- **克制的背景填充**：提供渐变、纯色和模糊三种留边填充模式。默认渐变采样上下边缘并降低饱和度，附带防断层抖动和柔和暗角；纯色提取边框主色调；模糊采用 StackBlur 柔化背景。
- **Monochrome 主题、液态玻璃界面**：自动跟随系统深浅色，顶栏、底栏、菜单和弹窗均采用液态玻璃材质，搭配胶囊按钮和大字体友好的排版层级。
- **双视图图库、多选管理**：支持三列瀑布流和横向轮播卡片两种视图切换，长按进入多选模式。
- **可切换的静态图选择器**：仅接收常见静态图片格式。默认使用零权限系统 Photo Picker，也可在设置中切换为内置的 Miuix 选择器。
- **直拖预览编辑器**：按手机屏幕比例实时预览，可开启锁屏时钟参考线；直接上下拖拽调整裁切或留边偏移，居中时触发震动吸附，双击还原。
- **全分辨率独立轮换**：原图只读保存，渲染图精确匹配屏幕分辨率。支持桌面和锁屏同步或独立抽取、仅锁屏、仅桌面，支持按分钟、小时、天以及熄屏或解锁触发切换。
- **每日轮换启动器图标**：内置 8 套 Adaptive Icon 配色，首日默认 Origin Abyss，之后按日自动轮换。
- **中英文双语**：内置简体中文和英文界面，调试日志和查看器仅在 Debug 构建中开启。

## 从源码构建

构建需要 JDK 25、Android SDK 37.2、Gradle Wrapper，Miuix 依赖从 Maven Central 解析。

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Release 构建启用 R8 代码和资源压缩并保留 `-dontobfuscate`，本地签名读取未跟踪的 `keystore.properties`。

## 许可证和版权声明

- **源代码**：采用 [Apache License 2.0](../LICENSE) 开源，另见 [NOTICE](../NOTICE) 中关于 `embedded-picker-core` 和 `lbpcascade_animeface.xml` 的说明。
- **图标、示例壁纸**：启动器图标、通知图标和截图示例壁纸均不包含在 Apache 2.0 许可范围内。示例壁纸取自《崩坏3》官方公开壁纸，可前往米游社 App「工具箱」中的「游戏壁纸」获取原图，仅存放于调试目录，不进入正式安装包。本项目为个人非商业项目，与米哈游无任何官方关联，详见 [ASSETS_LICENSE.md](../ASSETS_LICENSE.md)。
  > © 米哈游版权所有。《崩坏3》素材的权利归米哈游所有，其他内容的相关权利、利益均归各自所有者享有。

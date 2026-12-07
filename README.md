# 小纸条（Xiaozhitiao）

一个原生 Android 便签生图 App：在手机上写一段文字，自由调整字号、行距、对齐、字体色和背景色，一键把纸条渲染成高清 PNG 图片并保存到相册。

零第三方依赖，全部使用 Android 系统原生控件与系统自带字体，不打包任何 ttf 字体文件。

## 授权说明（可自由商用）

本项目以 **CC0 1.0 公共领域放弃** 发布。任何人可自由复制、修改、分发、商用、销售本作品，无需署名、无需回报、无需单独授权，法律允许范围内无任何限制。详见 [LICENSE](LICENSE)。

## 功能

所有格式按钮均作用于全部文本，无需先选中文字；编辑区初始为空白，无占位提示。

**第一行工具栏（从左到右）**

| 按钮 | 功能 |
|---|---|
| 底 | 选择整张纸条背景色（8 色预设色板，非模态弹出，不压暗屏幕，便于边看边选） |
| 字 | 选择全部文字颜色（8 色预设色板，全局生效） |
| 大 | 全局字体放大 +2sp（范围 12–64sp，可反复放大、缩小、回到原大小） |
| 小 | 全局字体缩小 −2sp |
| 粗 | 加粗切换：按下加粗、弹起恢复正常（作用于全部文本） |

**第二行工具栏（从左到右）**

| 按钮 | 功能 |
|---|---|
| 左 | 全局左对齐 |
| 中 | 全局居中对齐 |
| 宽 | 行距增大（原生 setLineSpacing 倍率，1.0–2.4，可叠加、可回落） |
| 窄 | 行距减小 |
| 清 | 清屏：清空全部文字并复位格式状态（底色、字色选择保留） |
| 存 | 把纸条离屏渲染成 PNG 保存到相册 |

其他特性：

- **一键生图**：把编辑区离屏测量后直接 draw 成位图，预览与导出完全一致；生成前自动隐藏光标、收起文本选择，避免光标和选中框被画进图片。
- **保存相册**：Android 10+ 通过 MediaStore 免权限写入 `Pictures/小纸条`；Android 9 及以下申请存储权限后写入公共 Pictures 目录并触发媒体扫描。
- 按钮文字统一 18sp、普通字重；「底」为莫兰迪绿 `#7A9B86`，「字」为莫兰迪蓝 `#7E96B8`，内容水平垂直居中。

## 下载安装

直接在 [Releases](https://github.com/exchange818/xiaozhitiao/releases) 页面下载最新附件（拼音文件名，内容即「小纸条.apk」），手机允许安装未知来源应用后覆盖安装即可。

> 当前为 Debug 签名版本，仅供个人体验。GitHub Release 附件文件名不支持中文，故附件为拼音名，内容即「小纸条.apk」。

## 技术规格

| 项目 | 值 |
|---|---|
| 语言 | Kotlin |
| 架构 | 单 Activity，零第三方依赖 |
| 包名 | `com.xiaozhitiao.app` |
| minSdk | 24（Android 7.0） |
| targetSdk | 33（Android 13） |
| compileSdk | 33 |
| AGP / Kotlin | 7.4.2 / 1.8.20 |
| Gradle | 已附带 Wrapper |

## 本地构建

需要 JDK 17 与 Android SDK（`ANDROID_HOME` 或 `local.properties` 指向 SDK）。仓库已附带 Gradle Wrapper，无需本机安装 Gradle：

```bash
# 在工程根目录
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

Windows 下使用 `gradlew.bat assembleDebug`。

## 目录结构

```
xiaozhitiao-repo/
├── gradlew / gradlew.bat
├── gradle/wrapper/
│   ├── gradle-wrapper.jar
│   └── gradle-wrapper.properties
├── build.gradle
├── settings.gradle
├── gradle.properties
└── app/
    ├── build.gradle
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/xiaozhitiao/app/MainActivity.kt
        └── res/layout/activity_main.xml
```

## License

CC0 1.0 Universal（公共领域放弃），可自由商用。

# 小纸条（Xiaozhitiao）

一个原生 Android 便签生图 App：在手机上写一段文字，自由调整字号、行距、对齐、字体、背景色和字体色，一键把纸条渲染成高清 PNG 图片并保存到相册。

零第三方依赖，全部使用 Android 系统原生控件与系统自带字体，不打包任何 ttf 字体文件。

## 授权说明（可自由商用）

本项目以 **CC0 1.0 公共领域放弃** 发布。任何人可自由复制、修改、分发、商用、销售本作品，无需署名、无需回报、无需单独授权，法律允许范围内无任何限制。详见 [LICENSE](LICENSE)。

## 功能

- **文字编辑**：在纸条卡片上直接输入文字。
- **字号调节**：字减 / 字加，12–64sp 无级微调。
- **行距调节**：行减 / 行加，1.0–2.4 倍行距。
- **对齐方式**：左对齐 / 居中 / 右对齐。
- **背景色板**：8 种预设底色，整行等宽均分。
- **字体色板**：8 种预设字色，整行等宽均分。
- **字体切换**：默认、粗体、斜体、粗斜体、无衬线、衬线、等宽，共 7 种系统字体。
- **一键生图**：把编辑区离屏渲染成 PNG，预览与导出完全一致；生成前自动隐藏光标、收起文本选择，避免光标和选中框被画进图片。
- **清屏**：一键清空全部内容。
- **保存相册**：Android 10+ 通过 MediaStore 免权限写入 `Pictures/小纸条`；Android 9 及以下申请存储权限后写入公共 Pictures 目录。

## 下载安装

直接在 [Releases](https://github.com/exchange818/xiaozhitiao/releases) 页面下载最新附件（`xiaozhitiao-v1.0.apk`，即「小纸条.apk」），手机允许安装未知来源应用后覆盖安装即可。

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
| 版本 | 1.0（versionCode 1） |
| Gradle | 8.7（已附带 Wrapper） |

## 本地构建

需要 JDK 11+ 与 Android SDK（`ANDROID_HOME` 或 `local.properties` 指向 SDK）。仓库已附带 Gradle Wrapper，无需本机安装 Gradle：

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
        └── res/
            ├── layout/activity_main.xml
            └── values/strings.xml
```

## License

CC0 1.0 Universal（公共领域放弃），可自由商用。

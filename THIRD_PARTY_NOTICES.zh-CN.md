# 第三方组件与许可

[English](THIRD_PARTY_NOTICES.md) | [简体中文](THIRD_PARTY_NOTICES.zh-CN.md)

**TelegramBoost** 使用或依赖以下第三方组件。各组件的版权归其各自作者所有，并按其许可条款使用。本文件不改变各组件的原始许可。

| 组件 | 作者 / 版权方 | 许可 | 项目地址 |
| --- | --- | --- | --- |
| Miuix（`miuix-ui`、`miuix-preference`） | compose-miuix-ui contributors | Apache-2.0 | https://github.com/miuix-kotlin-multiplatform/miuix |
| Xposed API 82（`app/libs/api-82.jar`） | rovo89 及 XposedBridge 贡献者 | Apache-2.0 | https://github.com/rovo89/XposedBridge |
| AndroidX / Jetpack Compose / Activity / Lifecycle | Google LLC 及 Android Open Source Project 贡献者 | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| Kotlin 标准库 / Gradle 插件 | JetBrains s.r.o. | Apache-2.0 | https://kotlinlang.org/ |
| Gradle Wrapper | Gradle, Inc. | Apache-2.0 | https://gradle.org/ |
| LSPosed（运行时环境，不随本仓库 APK 分发） | LSPosed contributors | GPL-3.0 | https://github.com/LSPosed/LSPosed |
| Telegram Android（分析样本，不随本仓库分发） | Telegram FZ-LLC | 专有软件 | https://telegram.org/ |

说明：

- Apache-2.0 许可全文见 [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt)。
- 本仓库不包含 Telegram 的源代码、资源文件或官方 APK；分析用的 `Telegram - v13.4.6.apk` 由使用者自行提供，并在 `.gitignore` 中排除。
- LSPosed 仅作为模块运行环境被提及，其代码不随本仓库 APK 分发。
- `app/libs/api-82.jar` 仅作为 `compileOnly` 编译依赖使用，运行时由 Xposed 框架提供实现。

如果你认为本项目中的任何内容侵犯了你的权利，请通过仓库维护者提供的联系方式联系处理。

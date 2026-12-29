# Third-Party Notices

[English](THIRD_PARTY_NOTICES.md) | [简体中文](THIRD_PARTY_NOTICES.zh-CN.md)

**TelegramBoost** uses or depends on the following third-party components. Copyright in each component belongs to its respective authors, and each component is used under its own license. This file does not modify the original licenses.

| Component | Author / Copyright holder | License | Project |
| --- | --- | --- | --- |
| Miuix (`miuix-ui`, `miuix-preference`) | compose-miuix-ui contributors | Apache-2.0 | https://github.com/miuix-kotlin-multiplatform/miuix |
| Xposed API 82 (`app/libs/api-82.jar`) | rovo89 and XposedBridge contributors | Apache-2.0 | https://github.com/rovo89/XposedBridge |
| AndroidX / Jetpack Compose / Activity / Lifecycle | Google LLC and Android Open Source Project contributors | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| Kotlin standard library / Gradle plugins | JetBrains s.r.o. | Apache-2.0 | https://kotlinlang.org/ |
| Gradle Wrapper | Gradle, Inc. | Apache-2.0 | https://gradle.org/ |
| LSPosed (runtime environment, not bundled in this repository's APK) | LSPosed contributors | GPL-3.0 | https://github.com/LSPosed/LSPosed |
| Telegram Android (analysis sample, not distributed here) | Telegram FZ-LLC | Proprietary | https://telegram.org/ |

Notes:

- The full Apache-2.0 license text is at [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt).
- This repository does not contain Telegram source code, resource files, or the official APK. The `Telegram - v13.4.6.apk` sample used for analysis is supplied by the user and excluded via `.gitignore`.
- LSPosed is only referenced as the module runtime environment; its code is not bundled in this repository's APK.
- `app/libs/api-82.jar` is used only as a `compileOnly` build dependency; the implementation is provided at runtime by the Xposed framework.

If you believe any content in this project infringes your rights, please contact the repository maintainer.

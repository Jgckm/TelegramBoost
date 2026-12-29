# TelegramBoost

[English](README.md) | [简体中文](README.zh-CN.md)

![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)
![Platform: Android](https://img.shields.io/badge/Platform-Android-3DDC84.svg)
![Telegram: 13.4.6 (74211)](https://img.shields.io/badge/Telegram-13.4.6%20(74211)-26A5E4.svg)

**TelegramBoost** 是面向 **Telegram Android 13.4.6（versionCode 74211）** 的 LSPosed / Xposed 模块。它解除 Telegram 客户端自身的下载限速，并通过 Miuix 界面（Compose Multiplatform，HyperOS 风格）提供 **三挡** 可调的速度挡位。

> **范围说明：** TelegramBoost 只修改 Telegram 客户端自身的连接池、字节预算和并发请求上限，不修改 Telegram APK，也不改变服务端按账号类型施加的限速策略。

## 界面

Android 16（API 36）x86_64 模拟器实测截图：

| 语言 | 第 1 挡（默认） | 第 3 挡（切换后） |
| --- | --- | --- |
| English | <img src="docs/ui-tier1.png" width="300" alt="Miuix 界面：Tier 1（English）" /> | <img src="docs/ui-tier3.png" width="300" alt="Miuix 界面：Tier 3（English）" /> |
| 简体中文 | <img src="docs/ui-zh-CN-tier1.png" width="300" alt="Miuix 界面：第 1 挡（中文）" /> | <img src="docs/ui-zh-CN-tier3.png" width="300" alt="Miuix 界面：第 3 挡（中文）" /> |

## 功能

- **三挡速度**：Balanced、Fast、Extreme，运行时切换。
- **解除客户端限速**：把免费下载路径从 2 连接 / 2 MiB 提升到 8 连接，并按挡位提供 16–64 MiB 并发窗口。
- **Miuix 设置界面**：挡位选择 + 当前参数实时预览。
- **界面国际化（i18n）**：通过 Android 字符串资源（`values/` 默认英文 + `values-zh-rCN/` 简体中文）与 `android:localeConfig` 实现，界面跟随系统或应用级语言设置。
- **LSPosed `XSharedPreferences` 传输**：无导出 `ContentProvider`、不依赖世界可读文件，也不受 Android 11+ 跨应用包可见性限制。
- **版本与布局守卫**：校验混淆类字段布局以及 Telegram 的 `versionName` + `versionCode`；不匹配时保持被动。
- **非侵入**：不写入 Telegram 数据目录；关闭模块作用域或卸载模块即可回滚。

## 三挡参数

| 挡位 | 大文件分片 | 连接池 | 并发请求上限 | 大文件并发窗口 | 调度方式 |
| --- | --- | --- | --- | --- | --- |
| Tier 1 · Balanced（默认） | 512 KB | 8 | 32 | 16 MiB | 计数调度（32 请求） |
| Tier 2 · Fast | 512 KB | 8 | 64 | 32 MiB | 计数调度（64 请求，关闭字节预算标记） |
| Tier 3 · Extreme | 1 MB | 8 | 64 | 64 MiB | 计数调度（64 请求，关闭字节预算标记） |

- **已知大小的小文件**（Telegram 走 32 KB 分片路径）统一使用会员级 **16 MiB 字节预算 + 512 请求窗口**，免费账号同样生效。
- **大小未知 / 非字节预算的普通下载**保留 8 连接，并使用挡位对应的 32 / 64 请求上限。
- **挡位读取**：通过 LSPosed 的 `XSharedPreferences` 读取；模块声明 `xposedminversion=93`（> 92），LSPosed 通过 prefs service 把模块 SharedPreferences 暴露给受 Hook 进程。Hook 侧缓存 400 ms。修改后对**新的下载任务**立即生效；正在进行的任务可能需要暂停后继续。
- **回滚**：无需清理 Telegram 数据；关闭模块作用域、强制停止 Telegram 或卸载模块即可。

## 原理

TelegramBoost 基于对 `Telegram - v13.4.6.apk`（SHA-256 `7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca`）的 REA/JADX 分析。该样本是 Android App Bundle 的 base split（清单声明 `requiredSplitTypes=base__abi,base__density`），包含完整 `classes*.dex`，但不含 ABI/density split 与 `.so`，因此不能单独安装；仅凭 DEX 即可定位 Java 层逻辑。

### Hook 目标

| 目标 | 动作 |
| --- | --- |
| `ConnectionsManager.init(...)` | 在调用前把 `args[14]`（`userPremium`）改为 `true`，让原生下载调度器使用 Premium 预算/计数上限；Java 层会员判断保持不变。 |
| `j74.r()`（after） | 对普通下载写入挡位对应的 `n`（`downloadChunkSizeBig`）、`q`（`maxCdnParts`）和 `o` / `p`（`maxDownloadRequests` / `maxDownloadRequestsBig`）。story、stream、强制小分片、预加载视频和带 `preload_prefix_size` 的视频保持原路径。连接池宽度 `g` 不在这里修改，因为构造函数阶段特殊操作标记尚未赋值。 |
| `j74.q()`（after） | 过滤特殊操作后，对普通下载（包括大小未知和非字节预算文件）设置 `g=8`。若 `f`（`useDownloadByteBudget`）为真：小分片路径（`j0 < 512 KiB`）保持 `f=true` 并设置 `k0 = 16 MiB / j0`；大文件路径设置 `f=false` 并将 `k0` 设为挡位的 32/64 请求上限。 |
| 版本/布局守卫 | 用 `XposedHelpers.findField` 校验字段布局，用 `PackageInfo` 校验版本（`13.4.6` / `74211`）；不匹配时只记录日志并保持被动。 |

反编译中该类显示为 `defpackage.j74`，但 DEX 实际类名是默认包下的 **`j74`**（描述符 `Lj74;`）。完整 REA 证据与版本重定位步骤见 [docs/ANALYSIS.zh-CN.md](docs/ANALYSIS.zh-CN.md)（英文版：[docs/ANALYSIS.md](docs/ANALYSIS.md)）。

### 设置传输

模块挡位在 Telegram 进程内通过 `XSharedPreferences("dev.jgckm.telegramboost", "boost_settings")` 读取。早期版本使用的导出 `ContentProvider` 已移除：Android 11+ 包可见性会阻止 Telegram 解析该 Provider（见 Codex 审查记录）。

## 环境要求

- 已安装 **LSPosed** 的 Android 设备，以及 **Telegram Android 13.4.6（versionCode 74211）**（`org.telegram.messenger`）。
- 构建环境：JDK 21、Android SDK **Platform 37.0** 与 **Build-Tools 37.0.0**；Gradle 9.9.4 由 wrapper 提供。

## 安装

预构建 APK：[dist/TelegramBoost-v1.0.0.apk](dist/TelegramBoost-v1.0.0.apk)  
SHA-256：`1898ead054160cb8210a91c871a1a3c9f863bd8ba393084d80fecdf7c4704bb3`

1. 安装 `dist/TelegramBoost-v1.0.0.apk`（或自行构建 debug APK：`./gradlew :app:assembleDebug`）。
2. 打开 **LSPosed Manager → 模块**，启用 **TelegramBoost**，并在作用域中勾选 **Telegram**（`org.telegram.messenger`）。
3. 强制停止并重新打开 Telegram；首次启用作用域后建议重启一次。
4. 打开 **TelegramBoost**，选择 Tier 1 / 2 / 3。
5. 在 Telegram 下载一个大于 10 MB 的文件并观察速度。切换挡位后对新的下载任务生效；正在进行的任务需暂停再继续才会采用新参数。

日志验证：

```bash
adb logcat -c
adb logcat | grep -E 'TG Boost|Xposed|LSPosed'
```

预期启动日志：

```text
[TG Boost] installed: nativeScheduler=true fileLoadOperation=true
[TG Boost] native download scheduler marked as premium
```

如果出现 `version mismatch` 或 `unsupported Telegram build`，说明 Telegram 不是 13.4.6（74211），或混淆布局已变化。

## 构建

本次构建使用的环境：

| 组件 | 版本 |
| --- | --- |
| JDK | 21（Temurin） |
| Gradle | 9.9.4（wrapper） |
| Android Gradle Plugin | 9.5.3（内置 Kotlin 2.5.0） |
| Compose 编译器插件 | 2.5.0 |
| compileSdk / targetSdk / minSdk | 37（minor 0）/ 36 / 26 |
| Miuix | 0.9.4 |
| activity-compose | 1.13.1 |
| Android SDK | Build-Tools 37.0.0、Platform android-37.0 |

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleRelease   # app/build/outputs/apk/release/app-release.apk
./gradlew :app:assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
```

当前 `release` 使用 Android 调试密钥签名，便于直接安装测试；公开分发前请把 `app/build.gradle.kts` 中的 `signingConfig` 换成你自己的签名配置。工程刻意未启用 R8，避免 Compose / Miuix 运行期缺类。

## 验证

目标布局校验：

```bash
python3 tools/verify_targets.py [path/to/Telegram.apk] [--module module.apk]
```

不传参数时默认使用 `./Telegram - v13.4.6.apk` 和 `app/build/outputs/apk/release/app-release.apk`。脚本校验目标 SHA-256、`j74` 字段类型（含 `q`）、`q()`/`r()` 描述符、`ConnectionsManager.init` 描述符、模块 `xposed_init` 与 DEX 中的 Hook 常量；样本 APK 缺失时会给出明确错误。

已执行验证：

- `:app:assembleDebug`、`:app:assembleRelease`、`:app:lintDebug` 均成功；`dist` 中的 APK 与构建产物一致。
- release 清单包含 `xposedmodule`、`xposeddescription`、`xposedminversion`、`xposedscope`；`assets/xposed_init` 指向 `dev.jgckm.telegramboost.SpeedBoostModule`；不存在导出的 `ContentProvider`。
- `apksigner verify` 通过（v2 签名，Android Debug 证书）。
- REA 确认 `j74.q()`/`j74.r()` 为 `()V`；`ConnectionsManager.init` 为 `(III` + 9 个 `String` + `IJZZ)V`；DEX 字段类型为 `f:Z, g:B, k0:I, j0:I, j:Z, r0:Z, e:Z, y:Z, n:I, o:B, p:B, q:I, J:I`。
- Android 16（API 36）x86_64 模拟器：APK 安装成功、`MainActivity` 冷启动成功、英文 Miuix 界面正常渲染；执行 `adb shell cmd locale set-app-locales dev.jgckm.telegramboost --user 0 --locales zh-CN` 后全部文案切换为简体中文；选择 Tier 3 后参数更新并写入 `shared_prefs/boost_settings.xml` 的 `<int name="tier" value="2" />`；安装/卸载临时假 Telegram 包并返回前台时，状态卡在 `ON_RESUME` 正确刷新。
- 提供的 Telegram APK 是缺少 ABI/density split 的 base split，安装报 `INSTALL_FAILED_MISSING_SPLIT`，因此未能在模拟器上完成 LSPosed 进程内运行验证。

尚未验证：

- 真机 LSPosed 运行日志与完整 Telegram 13.4.6（74211）环境下的实际下载速度对比。
- 服务端 / 账号限速和真实网络环境的影响。
- `XSharedPreferences` 在真机 LSPosed 环境中的端到端读取（已按 LSPosed 源码的 `newModule` 分支核对路径）。

三轮 Codex 审查记录：[round 1](docs/codex-review-round1.txt)、[round 2](docs/codex-review-round2.txt)、[round 3](docs/codex-review-round3.txt)：共 8 条有效意见已修复，1 条关于分片判断反转的意见经 DEX 反汇编确认属于误报。

## 工程结构

```text
.
├── app/
│   ├── build.gradle.kts
│   ├── libs/api-82.jar                 # compileOnly: Xposed API 82
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/xposed_init
│       ├── java/dev/jgckm/telegramboost/
│       │   ├── MainActivity.kt         # Miuix Compose 入口
│       │   ├── ui/BoostApp.kt          # 三挡设置界面
│       │   ├── BoostTiers.kt           # 挡位定义
│       │   ├── BoostPrefs.kt           # SharedPreferences 存储
│       │   ├── RemoteSettings.kt       # Hook 侧 XSharedPreferences 缓存
│       │   ├── TelegramSupport.kt      # 包名/版本校验
│       │   ├── SpeedBoostModule.kt     # xposed_init 入口
│       │   └── TelegramHook.kt         # 目标类/方法 Hook
│       └── res/                        # 主题、图标、xposedscope、i18n 字符串（en / zh-rCN）
├── docs/
│   ├── ANALYSIS.md                     # REA 分析（英文）
│   ├── ANALYSIS.zh-CN.md               # REA 分析（中文）
│   ├── codex-review-round*.txt         # Codex 审查输出
│   └── ui-*.png                        # Miuix 界面截图（en / zh-CN）
├── tools/verify_targets.py             # 目标 DEX 布局与模块 APK 校验
├── dist/TelegramBoost-v1.0.0.apk       # 已构建的 release APK
├── LICENSE                             # GPL-3.0-or-later
├── DISCLAIMER.md / DISCLAIMER.zh-CN.md
├── THIRD_PARTY_NOTICES.md / THIRD_PARTY_NOTICES.zh-CN.md
├── licenses/Apache-2.0.txt
├── README.md / README.zh-CN.md
├── build.gradle.kts, settings.gradle.kts, gradle.properties
├── gradlew, gradle/wrapper/
└── Telegram - v13.4.6.apk              # 分析样本（不进入 Git，由使用者提供）
```

## 版本控制

- 默认分支：`main`；当前发布标签：`v1.0.0`。
- 跟踪：源码、Gradle wrapper、`app/libs/api-82.jar`、文档、校验脚本、`dist/TelegramBoost-v1.0.0.apk` 及其 `.sha256`。
- 忽略：`build/`、`app/build/`、`.gradle/`、`.kotlin/`、`local.properties`、`.rea/` 和用户提供的 `Telegram - v13.4.6.apk` 样本。
- 由于样本 APK 不在仓库中，新 clone 后运行 `tools/verify_targets.py` 请传入样本路径。

## 开源协议与免责声明

- 本项目以 **GNU General Public License v3.0 or later** 开源，全文见 [LICENSE](LICENSE)。
- 使用前请阅读 [DISCLAIMER.zh-CN.md](DISCLAIMER.zh-CN.md)（英文：[DISCLAIMER.md](DISCLAIMER.md)）。
- 第三方组件与许可：[THIRD_PARTY_NOTICES.zh-CN.md](THIRD_PARTY_NOTICES.zh-CN.md)（英文：[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)）；Apache-2.0 全文见 [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt)。
- TelegramBoost 与 Telegram、LSPosed、小米 / HyperOS、Miuix 均无隶属、合作或官方认可关系。

## 注意事项

- Tier 2 / 3 使用 64 个并发下载请求，内存与电量开销高于默认挡位；遇到 `FLOOD_WAIT`、下载失败或明显发热时先降到 Tier 1。
- Hook 固定于 `13.4.6 (74211)` 的混淆类名；Telegram 升级后需用 REA 重新分析并更新映射（见 [docs/ANALYSIS.zh-CN.md](docs/ANALYSIS.zh-CN.md)）。
- 服务端限速（免费账号 / 网络出口 / 文件所在 DC）不是客户端 Hook 能改变的；本模块只移除客户端自身的 2 连接 / 2 MiB 上限。

## 致谢

- [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix)：Compose UI 库。
- [LSPosed](https://github.com/LSPosed/LSPosed)：模块运行环境。
- [REA](https://github.com/morluto/rea)：分析所用的逆向工程工具。
- [XposedBridge](https://github.com/rovo89/XposedBridge)：Xposed API。

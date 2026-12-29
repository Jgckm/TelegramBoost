<h1 align="center">TelegramBoost</h1>

<p align="center"><strong>Telegram Android 13.4.6 客户端下载加速模块</strong></p>

<p align="center">
  <a href="LICENSE"><img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPLv3-blue?style=flat-square"></a>
  <a href="https://github.com/Jgckm/TelegramBoost/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Jgckm/TelegramBoost?style=flat-square&amp;color=orange"></a>
  <img alt="Telegram 13.4.6" src="https://img.shields.io/badge/Telegram-13.4.6-26A5E4?style=flat-square&amp;logo=telegram&amp;logoColor=white">
  <img alt="Android 12L+" src="https://img.shields.io/badge/Android-12L%2B-3DDC84?style=flat-square&amp;logo=android&amp;logoColor=white">
  <img alt="LSPosed module" src="https://img.shields.io/badge/LSPosed-module-FF6B6B?style=flat-square">
  <img alt="Status: real-device verified" src="https://img.shields.io/badge/Status-real--device%20verified-success?style=flat-square">
  <a href="https://github.com/Jgckm/TelegramBoost/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/Jgckm/TelegramBoost/actions/workflows/ci.yml/badge.svg"></a>
</p>

<p align="center">
  <a href="README.md">English</a> · <strong>简体中文</strong>
</p>

<p align="center">
  <a href="#功能">功能</a> ·
  <a href="#界面">界面</a> ·
  <a href="#三挡参数">三挡参数</a> ·
  <a href="#安装">安装</a> ·
  <a href="#原理">原理</a> ·
  <a href="#构建">构建</a> ·
  <a href="#验证">验证</a>
</p>

**TelegramBoost** 是面向 **Telegram Android 13.4.6**（Play 构建 74211 与官网构建 74219）的 LSPosed / Xposed 模块。它解除 Telegram 客户端自身的下载限速，并通过基于 Compose Multiplatform 的 Miuix 界面提供 **三挡** 可调的速度挡位。

> [!IMPORTANT]
> **范围说明：** TelegramBoost 只修改 Telegram 客户端自身的连接池、字节预算和并发请求上限，不修改 Telegram APK，也不改变服务端按账号类型施加的限速策略。

## 功能

- **三挡速度** — Tier 1 · Balanced、Tier 2 · Fast、Tier 3 · Extreme，运行时切换，界面实时预览当前参数。
- **解除客户端限速** — 把免费下载路径从 2 连接 / 2 MiB 提升到 8 连接，并按挡位提供 16–64 MiB 并发窗口。
- **Miuix 设置界面** — Compose Multiplatform 实现的 HyperOS 风格界面，参考 SukiSU-Ultra 的 Miuix 首页排版：状态卡、统计卡、首页内置三挡切换、信息卡，以及首页/更多两个底部分页；更新与关于合并在“更多”页。
- **界面国际化（i18n）** — 通过 Android 字符串资源与 `android:localeConfig` 支持英文（默认）和简体中文，跟随系统或应用级语言设置。
- **应用内检查更新** — 通过 HTTPS 读取 Release 的 `update.json`，比较 `versionCode`，有新版本时提供 APK 下载入口；自动检查开关会在启动和回到前台时检查，最多每 6 小时一次，已发现的新版本在重启后仍会保留显示。
- **LSPosed 作用域状态** — 应用会探测运行中的 Telegram 进程是否回传模块心跳；从未收到心跳时首页显示“未确认”，确认过后会记住授权状态，Telegram 被冻结或停止也不会误报错误。
- **LSPosed `XSharedPreferences` 传输** — 无导出 `ContentProvider`、不依赖世界可读文件，也不受 Android 11+ 跨应用包可见性限制。
- **运行时布局守卫** — 校验混淆后的 `FileLoadOperation` 字段/方法，支持 Play（`j74`）与官网（`l74`）两个 13.4.6 构建；不再硬锁 `versionName`/`versionCode`，未匹配到已知布局时保持被动。
- **可回滚** — 不写入 Telegram 数据目录；关闭模块作用域或卸载模块即可恢复。

## 界面

<p align="center">
  <img src="docs/ui-tier1.png" width="320" alt="Miuix 界面：Tier 1 · Balanced" />
  <br>
  <sub>默认界面 · Tier 1 · Balanced · 英文 · Android 16（API 36）模拟器</sub>
</p>

## 三挡参数

| 挡位 | 大文件分片 | 连接池 | 并发请求上限 | 大文件并发窗口 | 调度方式 |
| --- | --- | --- | --- | --- | --- |
| **Tier 1 · Balanced**（第 1 挡，默认） | 512 KB | 8 | 32 | 16 MiB | 计数调度（32 请求） |
| **Tier 2 · Fast**（第 2 挡） | 512 KB | 8 | 64 | 32 MiB | 计数调度（64 请求，关闭字节预算标记） |
| **Tier 3 · Extreme**（第 3 挡） | 1 MB | 8 | 64 | 64 MiB | 计数调度（64 请求，关闭字节预算标记） |

> [!NOTE]
> **小文件：** 已知大小、走 Telegram 32 KB 分片路径的文件统一使用会员级 **16 MiB 字节预算 + 512 请求窗口**，免费账号同样生效。大小未知和非字节预算的普通下载保留 8 连接，并使用挡位对应的 32 / 64 请求上限。

- **挡位读取**：通过 LSPosed `XSharedPreferences` 读取（模块 `xposedminversion=93`，走 LSPosed prefs service）。Hook 侧缓存 400 ms；修改对**新的下载任务**立即生效，正在进行的任务可能需要暂停后继续。
- **回滚**：无需清理 Telegram 数据；关闭模块作用域、强制停止 Telegram 或卸载模块即可。

## 安装

从 [GitHub Releases](https://github.com/Jgckm/TelegramBoost/releases/latest) 下载最新的签名 APK。

**环境要求**

- Android 12L 或更高版本（Telegram 13.4.6 的 `minSdk` 为 32）。
- [LSPosed](https://github.com/LSPosed/LSPosed)（或兼容的 Xposed 框架）。
- 已安装 **Telegram Android 13.4.6** — Play 构建（`org.telegram.messenger`，74211）或官网构建（`org.telegram.messenger.web`，74219）。其他 Telegram 版本未经测试；仅在找到预期布局时安装 Hook。

**步骤**

1. 安装从 Releases 下载的 APK，或自行构建 debug APK：`./gradlew :app:assembleDebug`。
2. 打开 **LSPosed Manager → 模块**，启用 **TelegramBoost**，并在作用域中勾选 **Telegram**（`org.telegram.messenger` 或 `org.telegram.messenger.web`）。
3. 强制停止并重新打开 Telegram；首次启用作用域后建议重启一次。
4. 打开 **TelegramBoost**，选择 **Tier 1 / Tier 2 / Tier 3**。
5. 在 Telegram 下载一个大于 10 MB 的文件。切换挡位对新的下载任务生效；正在进行的任务需暂停再继续才会采用新参数。

<details>
<summary><b>通过 logcat 验证 Hook</b></summary>

```bash
adb logcat -c
adb logcat | grep -E 'TG Boost|Xposed|LSPosed'
```

预期启动日志：

```text
[TG Boost] installed for org.telegram.messenger: fileLoadOperation=j74 nativeScheduler=true
[TG Boost] native download scheduler marked as premium
```

官网构建会记录 `org.telegram.messenger.web` 与 `fileLoadOperation=l74`。如果出现 `unsupported Telegram layout ...`，说明没有匹配到已知 `FileLoadOperation` 候选类，混淆布局可能已变化，需要重新定位。

</details>

## 原理

TelegramBoost 基于对 `Telegram - v13.4.6.apk`（Play 构建，SHA-256 `7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca`）和官网构建（`org.telegram.messenger.web`，74219，SHA-256 `aea96bd8cbd9149009215cace1f98665e52b7d46967ca2e1a29e57967a241520`）的 REA/JADX 分析。Play 样本是 Android App Bundle 的 base split，包含完整的 `classes*.dex`，但不含 ABI/density split 与 `.so`；仅凭 DEX 即可定位 Java 层逻辑。

反编译中该类显示为 `defpackage.j74`，但 Play 构建中 DEX 实际类名是默认包下的 **`j74`**（描述符 `Lj74;`），官网构建中则是 **`l74`**（描述符 `Ll74;`）；两个类的字段与方法布局一致。完整证据与版本重定位步骤见 [docs/ANALYSIS.zh-CN.md](docs/ANALYSIS.zh-CN.md)。

<details>
<summary><b>Hook 目标（Telegram 13.4.6）</b></summary>

| 目标 | 动作 |
| --- | --- |
| `ConnectionsManager.init(...)` | 在调用前把 `args[14]`（`userPremium`）改为 `true`，让原生下载调度器使用 Premium 预算/计数上限；Java 层会员判断保持不变。 |
| `j74.r()` / `l74.r()`（after） | 对普通下载写入挡位对应的 `n`（`downloadChunkSizeBig`）、`q`（`maxCdnParts`）和 `o` / `p`（`maxDownloadRequests` / `maxDownloadRequestsBig`）。story、stream、强制小分片、预加载视频和带 `preload_prefix_size` 的视频保持原路径。连接池宽度 `g` 不在这里修改，因为构造函数阶段特殊操作标记尚未赋值。 |
| `j74.q()` / `l74.q()`（after） | 过滤特殊操作后，对普通下载（包括大小未知和非字节预算文件）设置 `g=8`。若 `f`（`useDownloadByteBudget`）为真：小分片路径（`j0 < 512 KiB`）保持 `f=true` 并设置 `k0 = 16 MiB / j0`；大文件路径设置 `f=false` 并将 `k0` 设为挡位的 32/64 请求上限。 |
| 运行时布局守卫 | 依次尝试已知候选类（`j74`、`l74`），用 `XposedHelpers.findField` / `findMethodExactIfExists` 校验字段类型与 `q()`/`r()` 描述符；不匹配时只记录日志并保持被动，不再硬锁 versionName/versionCode。 |

</details>

**设置传输：** 模块挡位在 Telegram 进程内通过 `XSharedPreferences("com.jgckm.telegramboost", "boost_settings")` 读取。早期版本使用的导出 `ContentProvider` 已移除：Android 11+ 包可见性会阻止 Telegram 解析该 Provider。

## 检查更新

应用内的 **检查更新** 卡片会从以下地址读取最新 Release 元数据：

```text
https://github.com/Jgckm/TelegramBoost/releases/latest/download/update.json
```

它会与已安装应用的 `versionCode` 比较；发现新版本时显示更新说明并可打开 `apkUrl`。发布时递增版本号、提交并推送 `v*` 标签；Release 工作流会在 CI 中构建并签名 APK、校验签名、从构建出的 APK 生成 `update.json`，然后发布附带 APK、`.sha256` 与 `update.json` 的 GitHub Release。

仓库根目录的 [update.json](update.json) 作为 1.2.1 及更早版本的 v1.3.0 包名迁移桥接清单保留；1.2.2 及以后版本读取 Release 资产，因此后续发版不再需要修改仓库文件。

## CI

GitHub Actions 包含两个工作流：

- [`.github/workflows/ci.yml`](.github/workflows/ci.yml) — 在推送到 `main`、Pull Request 和手动触发时运行：安装 Android SDK 37，执行 `:app:lintDebug`，构建 debug 与未签名 release APK，并校验模块 APK 元数据。
- [`.github/workflows/release.yml`](.github/workflows/release.yml) — 在推送 `v*` 标签（或通过 `workflow_dispatch` 指定标签）时运行：检出该标签，使用仓库 Secrets 构建并签名 release APK，校验签名不是 Android Debug 证书，生成 `update.json`，然后发布附带 APK、`.sha256` 与 `update.json` 的 GitHub Release。

Release 签名使用仓库 Actions Secrets（`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`）；本地构建使用 `keystore.properties`。

## 构建

| 工具 | 版本 |
| --- | --- |
| JDK | 21（Temurin） |
| Gradle | 9.9.4（wrapper） |
| Android Gradle Plugin | 9.5.3（内置 Kotlin 2.5.0） |
| Compose 编译器插件 | 2.5.0 |
| compileSdk / targetSdk / minSdk | 37（minor 0）/ 36 / 26 |
| Miuix | 0.9.4 |
| activity-compose | 1.13.1 |
| Android SDK | Build-Tools 37.0.0、Platform `android-37.0` |

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk

./gradlew :app:assembleRelease   # app/build/outputs/apk/release/app-release.apk
./gradlew :app:assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
```

> [!NOTE]
> 存在 `keystore.properties` 时，`release` 使用其中的密钥签名；否则 `assembleRelease` 产出未签名 APK。debug 构建仍使用 Android 调试密钥。工程刻意未启用 R8，避免 Compose / Miuix 运行期缺类。

## 签名

Release 构建使用仓库根目录下 `keystore.properties` 中配置的密钥签名（该文件已被 git 忽略；模板：[keystore.properties.example](keystore.properties.example)）：

```properties
storeFile=/absolute/path/to/telegramboost-release.jks
storePassword=...
keyAlias=telegramboost
keyPassword=...
```

`app/build.gradle.kts` 在该文件存在时启用 v2/v3 签名。keystore 与密码不会存入本仓库；请妥善备份，丢失密钥后未来版本将无法作为更新安装。

CI 发布需要在仓库 Actions Secrets 中配置同一套签名材料：

- `KEYSTORE_BASE64` — `base64 -w0 ~/.android/keystores/telegramboost-release.jks`
- `KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD` — 来自 `keystore.properties`

Release 工作流会在 runner 上写入临时 `keystore.properties`，构建 `app-release.apk`，拒绝 Android Debug 证书，并将 APK 与 `.sha256` 上传到 GitHub Release。

> [!IMPORTANT]
> v1.2.1 从 Android Debug 密钥切换为 release 密钥。Android 不允许跨签名密钥覆盖安装，因此安装 v1.2.1 前请先卸载之前用 debug 密钥签名的 TelegramBoost（挡位设置会恢复默认）。当前签名证书 SHA-256：`beb5b56177724da23775b2272efcd174fdd9901a25d9fa6207099e1b88358f52`。

> [!IMPORTANT]
> **包名变更（v1.3.0）：** 应用 ID 从 `dev.jgckm.telegramboost` 改为 `com.jgckm.telegramboost`。Android 会将其视为新应用：请先卸载旧版 TelegramBoost，安装新 APK，并在 LSPosed 中重新为 Telegram 启用模块。挡位设置会恢复默认。

## 验证

| 检查项 | 结果 |
| --- | --- |
| 构建与 lint | ✅ `assembleDebug`、`assembleRelease`、`lintDebug` |
| 目标布局 | ✅ `python3 tools/verify_targets.py` → `PASS`（Play 与官网构建） |
| APK 元数据 | ✅ Xposed 元数据、`xposed_init`、release 密钥 v2/v3 签名 |
| 模拟器（Android 16） | ✅ 英文 / 中文界面、检查更新、挡位切换、SharedPreferences 写入、返回前台刷新 |
| 真机 LSPosed | ✅ 已真机验证可正常使用 |

```bash
python3 tools/verify_targets.py [path/to/Telegram.apk] [--module module.apk]
```

不传参数时默认使用 `./Telegram - v13.4.6.apk` 和 `app/build/outputs/apk/release/app-release.apk`。脚本通过 SHA-256 识别 Play 或官网构建，并校验对应的 `j74`/`l74` 字段类型（含 `q`）、`q()`/`r()` 描述符、`ConnectionsManager.init` 描述符、模块 `xposed_init` 与 DEX 中的 Hook 常量。

<details>
<summary><b>详细验证记录</b></summary>

- REA 确认 Play 的 `j74.q()`/`j74.r()` 与官网的 `l74.q()`/`l74.r()` 均为 `()V`；`ConnectionsManager.init` 为 `(III` + 9 个 `String` + `IJZZ)V`；DEX 字段类型为 `f:Z, g:B, k0:I, j0:I, j:Z, r0:Z, e:Z, y:Z, n:I, o:B, p:B, q:I, J:I`；`tools/verify_targets.py` 对两个构建均通过。
- 签名：`apksigner verify` 通过 v2/v3 方案；签名者为 release 证书（`CN=TelegramBoost, OU=Open Source, O=TelegramBoost, C=CN`，SHA-256 `beb5b561...`），不是 Android Debug 证书。
- 模拟器：APK 安装成功、`MainActivity` 启动、英文 Miuix 界面正常渲染；执行 `adb shell cmd locale set-app-locales com.jgckm.telegramboost --user 0 --locales zh-CN` 后全部文案切换为简体中文；检查更新可读取 `update.json` 并显示预期状态；选择 Tier 3 写入 `shared_prefs/boost_settings.xml` 的 `<int name="tier" value="2" />`；安装/卸载临时假 Telegram 包并返回前台时状态卡在 `ON_RESUME` 正确刷新。
- 提供的 Telegram APK 是缺少 ABI/density split 的 base split，安装报 `INSTALL_FAILED_MISSING_SPLIT`，因此未能在模拟器上完成 LSPosed 进程内运行验证。
- 真机验证：已在安装 Telegram 13.4.6 Play 构建（74211）与 LSPosed 的真实设备上确认可正常使用（维护者反馈）；未记录量化测速数据与完整 logcat。
- 仍未直接验证：服务端 / 账号限速与真实网络环境的影响。
- Codex 审查记录：[round 1](docs/codex-review-round1.txt)、[round 2](docs/codex-review-round2.txt)、[round 3](docs/codex-review-round3.txt)。三轮共 8 条有效意见已修复，1 条关于分片判断反转的意见经 DEX 反汇编确认属于误报。

</details>

## 文档

| 文档 | English | 简体中文 |
| --- | --- | --- |
| README | [README.md](README.md) | [README.zh-CN.md](README.zh-CN.md) |
| REA 分析 | [docs/ANALYSIS.md](docs/ANALYSIS.md) | [docs/ANALYSIS.zh-CN.md](docs/ANALYSIS.zh-CN.md) |
| 免责声明 | [DISCLAIMER.md](DISCLAIMER.md) | [DISCLAIMER.zh-CN.md](DISCLAIMER.zh-CN.md) |
| 第三方组件许可 | [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) | [THIRD_PARTY_NOTICES.zh-CN.md](THIRD_PARTY_NOTICES.zh-CN.md) |
| 开源协议 | [LICENSE](LICENSE)（GPL-3.0-or-later） | [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt) |

## 版本控制

- 默认分支：`main`；当前发布标签：`v1.4.0`。
- 版本号规则：每次发布递增 `versionCode`（v1.0.0 为 1，v1.1.0 为 2，v1.2.0 为 3，v1.2.1 为 4，v1.2.2 为 5，v1.3.0 为 6，v1.4.0 为 7），`versionName` 采用语义化版本。
- 跟踪：源码、Gradle wrapper、`app/libs/api-82.jar`、文档、校验脚本、`update.json`、`keystore.properties.example`。
- 忽略：`build/`、`app/build/`、`dist/`、`.gradle/`、`.kotlin/`、`local.properties`、`.rea/`、`keystore.properties`、`*.jks`、`*.keystore`、`*.p12` 和用户提供的 `Telegram - v13.4.6.apk` 样本。
- Release APK 通过 GitHub Releases 分发，不再提交到仓库；`dist/` 已加入 `.gitignore`。

<details>
<summary><b>工程结构</b></summary>

```text
.
├── .github/workflows/
│   ├── ci.yml                          # 构建与 lint CI（不发布）
│   └── release.yml                     # 构建、签名并发布 GitHub Release
├── app/
│   ├── build.gradle.kts
│   ├── libs/api-82.jar                 # compileOnly: Xposed API 82
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/xposed_init
│       ├── java/com/jgckm/telegramboost/
│       │   ├── MainActivity.kt         # Miuix Compose 入口
│       │   ├── ui/BoostApp.kt          # 三挡设置界面（i18n 字符串资源）
│       │   ├── BoostTiers.kt           # 挡位定义（字符串资源 ID）
│       │   ├── BoostPrefs.kt           # SharedPreferences 存储
│       │   ├── RemoteSettings.kt       # Hook 侧 XSharedPreferences 缓存
│       │   ├── UpdateChecker.kt        # 应用内 GitHub 检查更新（update.json）
│       │   ├── TelegramSupport.kt      # Telegram 包名列表 / 版本展示
│       │   ├── SpeedBoostModule.kt     # xposed_init 入口
│       │   └── TelegramHook.kt         # 目标类/方法 Hook
│       └── res/                        # 主题、图标、xposedscope、字符串（en / zh-rCN）
├── docs/
│   ├── ANALYSIS.md / ANALYSIS.zh-CN.md
│   ├── codex-review-round*.txt
│   └── ui-tier1.png                    # Miuix 界面截图（英文）
├── tools/verify_targets.py             # 目标 DEX 布局与模块 APK 校验
├── update.json                         # 兼容 <= 1.2.1 的旧更新清单（新版本读取 Release 资产）
├── LICENSE                             # GPL-3.0-or-later
├── keystore.properties.example         # release 签名模板（真实文件已被 git 忽略）
├── DISCLAIMER.md / DISCLAIMER.zh-CN.md
├── THIRD_PARTY_NOTICES.md / THIRD_PARTY_NOTICES.zh-CN.md
├── licenses/Apache-2.0.txt
├── README.md / README.zh-CN.md
├── build.gradle.kts, settings.gradle.kts, gradle.properties
├── gradlew, gradle/wrapper/
└── Telegram - v13.4.6.apk              # 分析样本（不进入 Git，由使用者提供）
```

</details>

## 开源协议与免责声明

- 本项目以 **GNU General Public License v3.0 or later** 开源，全文见 [LICENSE](LICENSE)。
- 使用前请阅读 [DISCLAIMER.zh-CN.md](DISCLAIMER.zh-CN.md)（英文：[DISCLAIMER.md](DISCLAIMER.md)）。
- 第三方组件与许可：[THIRD_PARTY_NOTICES.zh-CN.md](THIRD_PARTY_NOTICES.zh-CN.md)（英文：[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)）；Apache-2.0 全文见 [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt)。
- TelegramBoost 与 Telegram、LSPosed、小米 / HyperOS、Miuix 均无隶属、合作或官方认可关系。

## 注意事项

> [!WARNING]
> Tier 2 / 3 使用 64 个并发下载请求，内存与电量开销高于 Tier 1。遇到 `FLOOD_WAIT`、下载失败或明显发热时，请先降到 Tier 1。

- Hook 支持 Telegram 13.4.6 Play（`j74`）与官网（`l74`）构建；其他 Telegram 版本未经测试，升级后需用 REA 重新分析并在需要时更新候选映射（见 [docs/ANALYSIS.zh-CN.md](docs/ANALYSIS.zh-CN.md)）。
- 服务端限速（免费账号 / 网络出口 / 文件所在 DC）不是客户端 Hook 能改变的；本模块只移除客户端自身的 2 连接 / 2 MiB 上限。

## 致谢

- [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix) — Compose UI 库。
- [LSPosed](https://github.com/LSPosed/LSPosed) — 模块运行环境。
- [REA](https://github.com/morluto/rea) — 分析所用的逆向工程工具。
- [XposedBridge](https://github.com/rovo89/XposedBridge) — Xposed API。

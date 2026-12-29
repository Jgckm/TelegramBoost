# TG 下载加速（Telegram Boost）

面向 **Telegram Android v13.4.6（versionCode 74211）** 的 LSPosed / Xposed 模块。用 REA 分析 APK 后定位客户端下载限速点，提供 **三挡** 可调的下载加速；模块界面使用 [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix)（Compose Multiplatform，HyperOS 风格）。

> 模块只解除 **Telegram 客户端自身** 的连接池、字节预算和并发请求限制，不修改 Telegram APK，也不改变服务端按账号类型（免费 / Premium）施加的限速策略。

## 界面

Android 16（API 36）x86_64 模拟器实测截图：

| 第 1 挡（默认） | 第 3 挡（切换后） |
| --- | --- |
| <img src="docs/ui-tier1.png" width="300" alt="Miuix 界面：第 1 挡" /> | <img src="docs/ui-tier3.png" width="300" alt="Miuix 界面：第 3 挡" /> |

## 三挡参数

| 挡位 | 大文件分片 | 下载连接池 | 并发请求上限 | 大文件并发窗口 | 调度方式 |
| --- | --- | --- | --- | --- | --- |
| 第 1 挡 · 均衡（默认） | 512 KB | 8 | 32 | 16 MiB | 计数调度（32 请求） |
| 第 2 挡 · 高速 | 512 KB | 8 | 64 | 32 MiB | 计数调度（64 请求，关闭字节预算标记） |
| 第 3 挡 · 极速 | 1 MB | 8 | 64 | 64 MiB | 计数调度（64 请求，关闭字节预算标记） |

- 已知大小的小文件（Telegram 自己走 32 KB 分片路径）统一使用 **16 MiB 字节预算 + 512 个请求窗口**，即免费账号也按 Premium 级预算执行；大小未知的文件不启用字节预算，按挡位使用计数调度（32 / 64 请求）。
- 设置通过 LSPosed 的 `XSharedPreferences` 读取：模块的 `xposedminversion=93`（> 92），LSPosed 会把模块 SharedPreferences 通过 prefs service 暴露给受 Hook 进程，不依赖世界可读文件，也不受 Android 11+ 跨应用包可见性限制。Hook 侧有 400 ms 缓存。切换挡位后，**新的下载任务**立刻采用新参数；正在进行的任务可能需要暂停后继续。
- 修改不会写入 Telegram 的数据目录；关闭模块作用域或卸载模块即可回滚。

## 原理与 REA 分析结论

目标样本：`Telegram - v13.4.6.apk`，SHA-256 `7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca`，包名 `org.telegram.messenger`，versionName `13.4.6`，versionCode `74211`。该 APK 是 Android App Bundle 的 base split（清单声明 `requiredSplitTypes=base__abi,base__density`，不含 ABI/density split 与 `.so`），所以不能单独安装；但它包含完整的 `classes*.dex`，足以定位 Java 层逻辑。

### 1. 混淆后的 `FileLoadOperation`

REA/JADX 反编译中类显示为 `defpackage.j74`，但 **DEX 实际类名是默认包下的 `j74`**（描述符 `Lj74;`，`defpackage.` 只是 JADX 为默认包 Java 源码生成的显示包名）。模块必须使用 `"j74"` 作为 `Class.forName` 名字。

位于 `classes.dex` 的 `j74` 类包含以下与上游 `FileLoadOperation` 对应的成员：

| 混淆名 | 上游语义 | 类型 |
| --- | --- | --- |
| `n` | `downloadChunkSizeBig` | `int` |
| `o` / `p` | `maxDownloadRequests` / `maxDownloadRequestsBig` | `byte` |
| `q` | `maxCdnParts` | `int` |
| `j0` | `currentDownloadChunkSize` | `int` |
| `f` | `useDownloadByteBudget` | `boolean` |
| `g` | `downloadConnectionsCount` | `byte` |
| `k0` | `currentMaxDownloadRequests` | `int` |
| `j` / `r0` / `e` / `y` | `isStory` / `isStream` / `forceSmallChunk` / `isPreloadVideoOperation` | `boolean` |
| `J` | `preloadPrefixSize` | `int` |

### 2. 下载预算与请求调度

- `j74.r()` 对应上游 `updateParams()`：按配置选择 512 KB 或 128 KB 的 `downloadChunkSizeBig`，设置默认请求数 4 或 8，并据此计算 `q`。
- `j74.q()` 对应上游 `updateDownloadByteBudget()`：

```java
// rea inspect-android-method ... defpackage.j74 q
boolean z = ...;
this.f = z;                       // useDownloadByteBudget
if (z) {
    boolean premium = a6c.h(this.R).p();   // UserConfig.isPremium()
    this.g = premium ? 8 : 2;              // downloadConnectionsCount
    this.k0 = ((premium ? 16 : 2) << 20) / this.j0;
}
```

  免费账号原本是 **2 连接 / 2 MiB 字节预算**；Premium 是 **8 连接 / 16 MiB**。`a6c.h(account).p()` 经确认返回 `TLRPC.User.premium`。

- `j74.p(int)` 对应上游 `startDownloadRequest(int)`：连接池索引为 `((requestsCount & (g - 1)) << 16) | 2`；当 `f=true` 时给请求加 `262144`（`RequestFlagDownloadByteBudget`）标记，文件小于 20 KiB 时再加 `131072`（`RequestFlagSmallDownload`）。
- `org.telegram.tgnet.ConnectionsManager` 在该版本仍保留类名；`ConnectionsManager.DownloadConnectionsCount = 8`，`native_sendRequest` 会把字节预算标记与 `limit`（downloadSize）传给原生层。`ConnectionsManager.init(...)` 的第 15 个参数（`args[14]`）是 `userPremium`，最终传给 `native_init`，原生层据此使用 2 MiB / 16 MiB 预算和 32 / 64 的计数上限。

### 3. 模块的 Hook 方式

1. Hook `ConnectionsManager.init(...)`：在进入方法前把 `args[14]`（`userPremium`）改为 `true`，让原生下载调度器按 Premium 预算工作。该标志在原生层只影响下载预算/计数上限；Java 层的会员判断仍保持原样。
2. Hook `j74.r()`（after）：对普通下载按挡位写入 `n`（分片大小）、`q`（`maxCdnParts`）以及 `o` / `p`（非字节预算路径的默认请求数）。story / stream / 强制小分片 / 预加载视频 / 带 `preload_prefix_size` 的视频保持 Telegram 自己的路径。连接池宽度 `g` 不在 `r()` 里修改（构造函数阶段特殊标记尚未赋值），统一放到 `q()`。
3. Hook `j74.q()`（after）：q() 只在常规文件下载路径调用；先过滤特殊操作并把 `g` 设为 8（Premium 连接池宽度），再判断 `f`：
   - 大小未知 / 非字节预算的普通文件：保留 `g=8`，使用 `r()` 设置的 32 / 64 请求上限；
   - `f=true` 且小分片路径（`j0 < 512 KiB`）：保持 `f=true`，把 `k0` 设为 `16 MiB / j0`（Premium 字节预算）；
   - `f=true` 且大文件路径：把 `f=false`（不再带字节预算标记，改为原生计数调度），把 `k0` 设为挡位对应的 32 / 64。
4. 通过 `XposedHelpers.findField` 校验字段布局、再用 `PackageInfo` 校验 `13.4.6 / 74211`；版本或布局不匹配时只记日志，不修改 Telegram 行为。

### 4. REA 证据

完整分析命令与 Evidence ID 见 [docs/ANALYSIS.md](docs/ANALYSIS.md)。关键 Evidence：

- 包信息：`inspect_android_package` → `ev_9dd13da07b2465818952757eb93f19ca8deca1c123ebec41604e70a56051691d`
- 类清单：`inspect_android_class defpackage.j74` → `ev_c9bab7807d7ef73591992a03d17fb7e1ebe69443b94c609348b85a9e5b697b63`
- `q()`：`inspect_android_method defpackage.j74 q` → `ev_7865d031e67f341077c029083c5fc00c7279a05859911362f7346a7e0ba36b54`
- `r()`：`inspect_android_method defpackage.j74 r` → `ev_0ac8873234e0490e32df4ea110ed7d66cffb3f8452569706ac4dd1eb97b34010`
- `init(...)`：`inspect_android_method org.telegram.tgnet.ConnectionsManager init` → `ev_fc1b119f947ce6af6d362c2a981454428b803287630eaf3473d2f69f456af770`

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
│       │   ├── BoostTiers.kt           # 挡位参数定义
│       │   ├── BoostPrefs.kt           # SharedPreferences 读写
│       │   ├── RemoteSettings.kt       # Hook 侧 XSharedPreferences 缓存读取
│       │   ├── TelegramSupport.kt      # Telegram 包名/版本校验
│       │   ├── SpeedBoostModule.kt     # xposed_init 入口
│       │   └── TelegramHook.kt         # 目标类/方法 Hook
│       └── res/                        # 主题、图标、xposedscope
├── docs/ANALYSIS.md
├── tools/verify_targets.py             # 目标 DEX 布局与模块 APK 校验脚本
├── dist/TelegramBoost-v1.0.0.apk       # 已构建的 release APK
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradle/wrapper/
└── Telegram - v13.4.6.apk             # 分析样本
```

## 构建

环境（本次构建实际使用）：

- JDK 21（Temurin）
- Gradle 9.9.4（wrapper 已生成）
- Android Gradle Plugin 9.5.3（内置 Kotlin 2.5.0）
- Compose 编译器插件 2.5.0
- `compileSdk` 37（minor 0），`targetSdk` 36，`minSdk` 26
- Miuix `0.9.4`、`androidx.activity:activity-compose:1.13.1`
- Android SDK Build-Tools 37.0.0、Platform `android-37.0`

```bash
# 需要 JDK 21，并让 Gradle 找到 Android SDK
export JAVA_HOME=~/path/to/jdk-21
export ANDROID_HOME=~/path/to/android-sdk
./gradlew :app:assembleRelease
# 输出：app/build/outputs/apk/release/app-release.apk
./gradlew :app:assembleDebug
# 输出：app/build/outputs/apk/debug/app-debug.apk
```

当前 `release` 构建使用 Android 调试密钥签名，方便直接安装测试；公开分发前请把 `app/build.gradle.kts` 里的 `signingConfig` 换成你自己的签名配置。工程没有启用 R8，避免 Compose / Miuix 运行期缺类。

## 版本控制

- 仓库默认分支为 `main`，当前发布标记为 `v1.0.0`。
- 仓库跟踪源码、Gradle wrapper、`app/libs/api-82.jar`、文档、校验脚本以及 `dist/TelegramBoost-v1.0.0.apk`（含 `.sha256`）。
- `.gitignore` 排除 `build/`、`app/build/`、`.gradle/`、`.kotlin/`、`local.properties`、`.rea/` 和用户提供的 `Telegram - v13.4.6.apk` 样本。因此在新 clone 中运行 `tools/verify_targets.py` 时，请传入样本 APK 路径，例如：

```bash
python3 tools/verify_targets.py /path/to/"Telegram - v13.4.6.apk"
```

## 开源协议与免责声明

- 本项目以 **GNU General Public License v3.0 or later** 开源，全文见 [LICENSE](LICENSE)。
- 使用前请阅读 [DISCLAIMER.md](DISCLAIMER.md)；其中说明了项目性质、无担保、责任限制及合规义务。
- 第三方组件许可见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)，Apache-2.0 全文见 [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt)。
- 本项目与 Telegram、LSPosed、小米 / HyperOS、Miuix 均无隶属、合作或官方认可关系。

## 安装与验证

预构建 APK：[dist/TelegramBoost-v1.0.0.apk](dist/TelegramBoost-v1.0.0.apk)（SHA-256 `9ae0acbb712952fea6e63ac52ce0d1d0365c2669903f2fbc8e91ad9a0373a952`）。

1. 安装 `dist/TelegramBoost-v1.0.0.apk`（或 `app/build/outputs/apk/debug/app-debug.apk`）。
2. 打开 LSPosed Manager → 模块 → 启用「TG 下载加速」→ 作用域勾选 **Telegram**（`org.telegram.messenger`）。
3. 强行停止并重新打开 Telegram（首次启用作用域后建议重启一次）。
4. 打开模块应用，选择第 1 / 2 / 3 挡。
5. 用 Telegram 下载一个大于 10 MB 的文件，观察速度；修改挡位后对新的下载任务生效。

验证日志：

```bash
adb logcat -c
adb logcat | grep -E 'TG Boost|Xposed|LSPosed'
```

预期首屏/启动日志包含：

```text
[TG Boost] installed: nativeScheduler=true fileLoadOperation=true
[TG Boost] native download scheduler marked as premium
```

如果看到 `version mismatch` 或 `unsupported Telegram build`，说明 Telegram 不是 13.4.6（74211）或混淆布局已变化。

### 静态验证（已执行）

- `:app:assembleDebug`、`:app:assembleRelease` 均构建成功。
- `python3 tools/verify_targets.py [Telegram APK] [--module module.apk]` 输出 `PASS`：目标 SHA-256、`j74` 字段类型、`q()`/`r()` 描述符、`ConnectionsManager.init` 描述符、模块 `xposed_init` 与 DEX 常量均匹配；不传参数时使用默认路径，样本 APK 缺失时会给出明确错误。
- release APK 清单包含 `xposedmodule` / `xposeddescription` / `xposedminversion` / `xposedscope`，`assets/xposed_init` 指向 `dev.jgckm.telegramboost.SpeedBoostModule`，不包含导出的 `ContentProvider`。
- `apksigner verify` 通过（v2 签名，Android Debug 证书）。
- REA 确认 `j74` 的 `q()`、`r()` 均为 `()V`；`ConnectionsManager.init` 为 `(III` + 9 个 `String` + `IJZZ)V`；DEX 字段类型 `f:Z, g:B, k0:I, j0:I, j:Z, r0:Z, e:Z, y:Z, n:I, o:B, p:B, q:I, J:I` 与 Hook 代码一致。

### 模拟器验证（已执行）

- 环境：Android 16（API 36）`google_apis` x86_64 AVD，无窗口模式。
- `adb install -r dist/TelegramBoost-v1.0.0.apk` 成功；`MainActivity` 冷启动成功，Miuix 界面正常渲染（见上方截图）。
- 点击「第 3 挡 · 极速」后，界面参数同步为 `1024 KB / 64 / 64 MiB`；`adb root` 后读取 `shared_prefs/boost_settings.xml` 确认 `<int name="tier" value="2" />`。
- 尝试安装提供的 Telegram base split：`INSTALL_FAILED_MISSING_SPLIT`，符合其缺少 ABI/density split 的清单声明，因此无法在模拟器上做 Telegram 进程内的 LSPosed 运行期验证。

### Codex 审查与修复（已执行）

用本机 `codex-cli 0.180.0` 在临时 Git 副本上执行 `codex review --uncommitted`，两轮共 7 条意见，均已修复并重新验证：

第一轮：
1. **P1 设置通道被 Android 11+ 包可见性阻断**：在模拟器用无 `<queries>` 的调用方复现 `Unknown authority`；改用 LSPosed `XSharedPreferences`（模块 `xposedminversion=93 > 92`，由 LSPosed prefs service 提供读取路径），并移除导出的 `ContentProvider`。
2. **P2 构造函数阶段误改特殊下载路径连接池**：`j74` 构造函数中 `j/r0/J/y` 尚未赋值，`r()` Hook 若写 `g=8` 会影响 story/stream/preload；已移除 `r()` 中的 `g` 写入，仅在 `q()` 确认是普通下载时设置 `g=8`。
3. **P3 界面版本判断与 Hook 不一致**：抽出 `TelegramSupport` 统一校验 `versionName + versionCode`，状态卡同时显示版本码。

第二轮：
4. **P2 未知大小/非字节预算普通下载仍只有 2 连接**：`q()` Hook 在检查 `f` 之前对非特殊操作设置 `g=8`，覆盖这些普通下载路径。
5. **P2 审查副本缺少 APK 产物导致文档链接/校验脚本失败**：实际工作区包含样本与 `dist`；校验脚本支持传入目标/模块 APK 路径并对缺失给出明确错误；样本 APK 由使用者提供，`dist` APK 为构建产物。
6. **P3 界面状态不会在返回时刷新**：改为 `LifecycleEventEffect(ON_RESUME)` 重新读取 Telegram 包状态。
7. **P3 校验脚本未检查 `q` 字段**：`J74_FIELDS` 增加 `q: I`。

第三轮：
8. **P1 “大文件/小文件分片判断反了”**：经 `j74.o()` 的 DEX 反汇编复核（`b0` 与 `0xA00000` 比较，`v7=1`、`v8=0`），`b0 >= 10 MiB` 时 `v0=1`、`j0=n`（大分片），与 JADX 及上游源码一致，该意见不成立，未改动 Hook。
9. **P3 校验脚本的 `j74` 子串匹配不唯一**：改为匹配 DEX 字符串表编码 `\x03j74\x00`（只在模块 `classes2.dex` 命中，避免被无关 Compose 符号误报）。

原始审查输出：[round 1](docs/codex-review-round1.txt)、[round 2](docs/codex-review-round2.txt)、[round 3](docs/codex-review-round3.txt)。

### 尚未执行

- 没有连接真机，未做 Telegram 实际下载速度对比与 LSPosed 运行期日志验证；请在已安装完整 Telegram 13.4.6（74211）的设备上验证。
- 服务端/账号限速和实际网络环境对速度的影响未在本机测量。
- `XSharedPreferences` 的 LSPosed prefs service 读取路径已按 LSPosed 源码（`newModule` 分支）核对，但尚未在真机 LSPosed 环境做端到端运行验证。

## 注意事项

- 第 2 / 3 挡使用 64 个并发下载请求，内存与电量开销高于默认挡位；遇到 `FLOOD_WAIT`、下载失败或发热明显时先降到第 1 挡。
- 本模块以 `13.4.6 (74211)` 的混淆类名为准；Telegram 升级后需要重新用 REA 分析 `j74` 等映射（分析步骤见 [docs/ANALYSIS.md](docs/ANALYSIS.md)）。
- 服务端限速（免费账号 / 网络出口 / 文件所在 DC）不是客户端 Hook 能改变的；本模块的目标是让客户端不再在 2 连接 / 2 MiB 处自我限制。

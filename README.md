<h1 align="center">TelegramBoost</h1>

<p align="center"><strong>Client-side download acceleration for Telegram Android 13.4.6</strong></p>

<p align="center">
  <a href="LICENSE"><img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPLv3-blue?style=flat-square"></a>
  <a href="dist/TelegramBoost-v1.1.0.apk"><img alt="Version: 1.1.0" src="https://img.shields.io/badge/Version-1.1.0-orange?style=flat-square"></a>
  <img alt="Telegram 13.4.6 (74211)" src="https://img.shields.io/badge/Telegram-13.4.6%20(74211)-26A5E4?style=flat-square&amp;logo=telegram&amp;logoColor=white">
  <img alt="Android 12L+" src="https://img.shields.io/badge/Android-12L%2B-3DDC84?style=flat-square&amp;logo=android&amp;logoColor=white">
  <img alt="LSPosed module" src="https://img.shields.io/badge/LSPosed-module-FF6B6B?style=flat-square">
</p>

<p align="center">
  <strong>English</strong> · <a href="README.zh-CN.md">简体中文</a>
</p>

<p align="center">
  <a href="#features">Features</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#speed-tiers">Speed Tiers</a> ·
  <a href="#installation">Installation</a> ·
  <a href="#how-it-works">How It Works</a> ·
  <a href="#build">Build</a> ·
  <a href="#verification">Verification</a>
</p>

**TelegramBoost** is an LSPosed/Xposed module for **Telegram Android 13.4.6 (versionCode 74211)**. It removes Telegram's client-side download throttling and exposes **three runtime-selectable speed tiers** through a Miuix UI built with Compose Multiplatform.

> [!IMPORTANT]
> **Scope:** TelegramBoost only changes Telegram's client-side connection pool, byte budget, and in-flight request limits. It does not modify the Telegram APK and does not change server-side account throttling.

## Features

- **Three speed tiers** — Balanced, Fast, and Extreme, selectable at runtime with a live parameter preview.
- **Client-side limit removal** — raises the free download path from 2 connections / 2 MiB to 8 connections with 16–64 MiB windows.
- **Miuix settings UI** — HyperOS-style interface built with Compose Multiplatform.
- **Localized UI** — English (default) and Simplified Chinese via Android string resources and `android:localeConfig`; follows the system or per-app language.
- **LSPosed `XSharedPreferences` transport** — no exported `ContentProvider`, no world-readable files, and no Android 11+ package-visibility dependency.
- **Strict target guard** — verifies the obfuscated class layout and the exact Telegram `versionName` + `versionCode`; stays passive on mismatch.
- **Reversible** — does not write to Telegram's data directory; disable the scope or uninstall the module to roll back.

## Screenshots

Captured on an Android 16 (API 36) x86_64 emulator:

| Locale | Tier 1 (default) | Tier 3 (after switching) |
| --- | --- | --- |
| English | <img src="docs/ui-tier1.png" width="300" alt="Miuix UI: Tier 1 (English)" /> | <img src="docs/ui-tier3.png" width="300" alt="Miuix UI: Tier 3 (English)" /> |
| 简体中文 | <img src="docs/ui-zh-CN-tier1.png" width="300" alt="Miuix UI: 第 1 挡（中文）" /> | <img src="docs/ui-zh-CN-tier3.png" width="300" alt="Miuix UI: 第 3 挡（中文）" /> |

## Speed Tiers

| Tier | Large-file chunk | Connections | Max requests | Large-file window | Scheduler |
| --- | --- | --- | --- | --- | --- |
| **Tier 1 · Balanced** (default) | 512 KB | 8 | 32 | 16 MiB | Count-based (32 requests) |
| **Tier 2 · Fast** | 512 KB | 8 | 64 | 32 MiB | Count-based (64 requests, byte-budget flag off) |
| **Tier 3 · Extreme** | 1 MB | 8 | 64 | 64 MiB | Count-based (64 requests, byte-budget flag off) |

> [!NOTE]
> **Small files:** Known-size files on Telegram's 32 KB chunk path use the Premium **16 MiB byte budget + 512-request window**, even on a free account. Unknown-size and non-byte-budget regular downloads keep 8 connections and use the tier's 32/64 request limit.

- **Settings** are read through LSPosed `XSharedPreferences` (`xposedminversion=93` → LSPosed prefs service). The hook caches the value for 400 ms; changes apply to **new download tasks** immediately, while active tasks may need to be paused and resumed.
- **Rollback** requires no cleanup inside Telegram: disable the module scope, force stop Telegram, or uninstall the module.

## Installation

> [!TIP]
> **Download:** [TelegramBoost-v1.1.0.apk](dist/TelegramBoost-v1.1.0.apk)  
> **SHA-256:** `7ef718602891b71aa711ca2b8c43ced5789b72d0ebce9d6dfeaffae84db96c73`

**Requirements**

- Android 12L or newer (Telegram 13.4.6 has `minSdk 32`).
- [LSPosed](https://github.com/LSPosed/LSPosed) (or a compatible Xposed framework).
- **Telegram Android 13.4.6 (versionCode 74211)** installed as `org.telegram.messenger`.

**Steps**

1. Install `dist/TelegramBoost-v1.1.0.apk`, or build a debug APK with `./gradlew :app:assembleDebug`.
2. Open **LSPosed Manager → Modules**, enable **TelegramBoost**, and check **Telegram** (`org.telegram.messenger`) in its scope.
3. Force stop Telegram and reopen it. A reboot is recommended after enabling the scope for the first time.
4. Open **TelegramBoost** and select **Tier 1**, **Tier 2**, or **Tier 3**.
5. Download a file larger than 10 MB in Telegram. Tier changes apply to new tasks; pause and resume active downloads to apply new parameters.

<details>
<summary><b>Verify the hook in logcat</b></summary>

```bash
adb logcat -c
adb logcat | grep -E 'TG Boost|Xposed|LSPosed'
```

Expected startup logs:

```text
[TG Boost] installed: nativeScheduler=true fileLoadOperation=true
[TG Boost] native download scheduler marked as premium
```

`version mismatch` or `unsupported Telegram build` means the installed Telegram is not 13.4.6 (74211), or the obfuscated layout has changed.

</details>

## How It Works

TelegramBoost was built from a REA/JADX analysis of `Telegram - v13.4.6.apk` (SHA-256 `7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca`). The sample is an Android App Bundle base split with complete `classes*.dex` files but no ABI/density splits or `.so` libraries; the DEX is enough to locate the Java layer.

The obfuscated class appears as `defpackage.j74` in JADX, but its actual DEX name is the default-package class **`j74`** (descriptor `Lj74;`). Full evidence and a retargeting guide are in [docs/ANALYSIS.md](docs/ANALYSIS.md).

<details>
<summary><b>Hook targets (Telegram 13.4.6)</b></summary>

| Target | Action |
| --- | --- |
| `ConnectionsManager.init(...)` | Set `args[14]` (`userPremium`) to `true` before the call, so the native scheduler uses the Premium download budget/count limits. Java-side premium checks remain untouched. |
| `j74.r()` (after) | Write tier-specific `n` (`downloadChunkSizeBig`), `q` (`maxCdnParts`), and `o`/`p` (`maxDownloadRequests` / `maxDownloadRequestsBig`) for regular downloads. Story, stream, forced-small-chunk, preload-video, and `preload_prefix_size` paths are left alone. The connection-pool width `g` is not changed here because special-operation flags are not yet assigned in the constructor. |
| `j74.q()` (after) | Filter special operations, then set `g=8` for regular downloads (including unknown-size and non-byte-budget files). When `f` (`useDownloadByteBudget`) is true: for small chunks (`j0 < 512 KiB`), keep `f=true` and set `k0 = 16 MiB / j0`; for large files, set `f=false` and `k0` to the tier's 32/64 request limit. |
| Version/layout guard | Verify the field layout with `XposedHelpers.findField` and the package with `PackageInfo` (`13.4.6` / `74211`). On mismatch, only log and stay passive. |

</details>

**Settings transport:** the tier is read inside the Telegram process with `XSharedPreferences("dev.jgckm.telegramboost", "boost_settings")`. The early-build `ContentProvider` was removed after Android 11+ package visibility was found to block provider resolution from Telegram.

## Build

| Tool | Version |
| --- | --- |
| JDK | 21 (Temurin) |
| Gradle | 9.9.4 (wrapper) |
| Android Gradle Plugin | 9.5.3 (built-in Kotlin 2.5.0) |
| Compose compiler plugin | 2.5.0 |
| compileSdk / targetSdk / minSdk | 37 (minor 0) / 36 / 26 |
| Miuix | 0.9.4 |
| activity-compose | 1.13.1 |
| Android SDK | Build-Tools 37.0.0, Platform `android-37.0` |

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk

./gradlew :app:assembleRelease   # app/build/outputs/apk/release/app-release.apk
./gradlew :app:assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
```

> [!NOTE]
> The current `release` build is signed with the Android debug key for easy testing. Replace `signingConfig` in `app/build.gradle.kts` with your own signing configuration before public distribution. R8/minification is intentionally disabled to avoid Compose/Miuix runtime class-removal issues.

## Verification

| Check | Result |
| --- | --- |
| Build & lint | ✅ `assembleDebug`, `assembleRelease`, `lintDebug` |
| Target layout | ✅ `python3 tools/verify_targets.py` → `PASS` |
| APK metadata | ✅ Xposed metadata, `xposed_init`, v2 signature |
| Emulator (Android 16) | ✅ English / zh-CN UI, tier switch, prefs write, resume refresh |
| Physical-device LSPosed | ⚠️ Not yet verified |

```bash
python3 tools/verify_targets.py [path/to/Telegram.apk] [--module module.apk]
```

Without arguments the script uses `./Telegram - v13.4.6.apk` and `app/build/outputs/apk/release/app-release.apk`. It validates the target SHA-256, the `j74` field types (including `q`), the `q()`/`r()` descriptors, the `ConnectionsManager.init` descriptor, the module `xposed_init`, and the hook constants in the module DEX.

<details>
<summary><b>Detailed verification notes</b></summary>

- REA confirms `j74.q()`/`j74.r()` are `()V`; `ConnectionsManager.init` is `(III` + 9 `String` + `IJZZ)V`; DEX field types are `f:Z, g:B, k0:I, j0:I, j:Z, r0:Z, e:Z, y:Z, n:I, o:B, p:B, q:I, J:I`.
- Emulator: APK installs, `MainActivity` launches, and the English Miuix UI renders. `adb shell cmd locale set-app-locales dev.jgckm.telegramboost --user 0 --locales zh-CN` switches every string to Simplified Chinese. Selecting Tier 3 writes `<int name="tier" value="2" />` to `shared_prefs/boost_settings.xml`. Installing/removing a fake Telegram package and returning to the app refreshes the status card on resume.
- The provided Telegram APK is a base split without ABI/density splits; installing it fails with `INSTALL_FAILED_MISSING_SPLIT`, so LSPosed in-process runtime verification could not be performed in the emulator.
- Not yet verified: physical-device LSPosed runtime logs and real download-speed comparison; server-side/account throttling; end-to-end `XSharedPreferences` reads in a live LSPosed environment (the path was checked against LSPosed source).
- Codex review transcripts: [round 1](docs/codex-review-round1.txt), [round 2](docs/codex-review-round2.txt), [round 3](docs/codex-review-round3.txt). Across three rounds, 8 findings were fixed and 1 finding (chunk-size branch inversion) was verified as a false positive via DEX disassembly.

</details>

## Documentation

| Document | English | 简体中文 |
| --- | --- | --- |
| README | [README.md](README.md) | [README.zh-CN.md](README.zh-CN.md) |
| REA analysis | [docs/ANALYSIS.md](docs/ANALYSIS.md) | [docs/ANALYSIS.zh-CN.md](docs/ANALYSIS.zh-CN.md) |
| Disclaimer | [DISCLAIMER.md](DISCLAIMER.md) | [DISCLAIMER.zh-CN.md](DISCLAIMER.zh-CN.md) |
| Third-party notices | [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) | [THIRD_PARTY_NOTICES.zh-CN.md](THIRD_PARTY_NOTICES.zh-CN.md) |
| License | [LICENSE](LICENSE) (GPL-3.0-or-later) | [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt) |

## Version Control

- Default branch: `main`; current release tag: `v1.1.0`.
- Versioning: `versionCode` increases monotonically on every release (`1` for v1.0.0, `2` for v1.1.0); `versionName` follows Semantic Versioning.
- Tracked: source, Gradle wrapper, `app/libs/api-82.jar`, documentation, verification script, `dist/TelegramBoost-v1.1.0.apk` and its `.sha256`.
- Ignored: `build/`, `app/build/`, `.gradle/`, `.kotlin/`, `local.properties`, `.rea/`, and the user-supplied `Telegram - v13.4.6.apk` sample.

<details>
<summary><b>Project structure</b></summary>

```text
.
├── app/
│   ├── build.gradle.kts
│   ├── libs/api-82.jar                 # compileOnly: Xposed API 82
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/xposed_init
│       ├── java/dev/jgckm/telegramboost/
│       │   ├── MainActivity.kt         # Miuix Compose entry
│       │   ├── ui/BoostApp.kt          # Three-tier settings UI (i18n resources)
│       │   ├── BoostTiers.kt           # Tier definitions (string resource IDs)
│       │   ├── BoostPrefs.kt           # SharedPreferences storage
│       │   ├── RemoteSettings.kt       # Hook-side XSharedPreferences cache
│       │   ├── TelegramSupport.kt      # Package/version validation
│       │   ├── SpeedBoostModule.kt     # xposed_init entry
│       │   └── TelegramHook.kt         # Target class/method hooks
│       └── res/                        # Theme, icon, xposedscope, strings (en / zh-rCN)
├── docs/
│   ├── ANALYSIS.md / ANALYSIS.zh-CN.md
│   ├── codex-review-round*.txt
│   └── ui-*.png                        # Miuix UI screenshots (en / zh-CN)
├── tools/verify_targets.py             # Target DEX layout + module APK check
├── dist/TelegramBoost-v1.1.0.apk       # Built release APK
├── LICENSE                             # GPL-3.0-or-later
├── DISCLAIMER.md / DISCLAIMER.zh-CN.md
├── THIRD_PARTY_NOTICES.md / THIRD_PARTY_NOTICES.zh-CN.md
├── licenses/Apache-2.0.txt
├── README.md / README.zh-CN.md
├── build.gradle.kts, settings.gradle.kts, gradle.properties
├── gradlew, gradle/wrapper/
└── Telegram - v13.4.6.apk              # Sample (not tracked; user-supplied)
```

</details>

## License and Disclaimer

- Licensed under the **GNU General Public License v3.0 or later** — see [LICENSE](LICENSE).
- Read [DISCLAIMER.md](DISCLAIMER.md) before use.
- Third-party components and licenses: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md); Apache-2.0 text: [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt).
- TelegramBoost is **not affiliated with, endorsed by, or sponsored by** Telegram, LSPosed, Xiaomi/HyperOS, or Miuix.

## Notes and Limitations

> [!WARNING]
> Tiers 2 and 3 use 64 concurrent download requests; memory and battery usage are higher than Tier 1. Drop to Tier 1 if you see `FLOOD_WAIT`, failed downloads, or excessive heat.

- The hooks are pinned to the `13.4.6 (74211)` obfuscated names. After a Telegram update, re-analyze the target with REA and update the mapping (see [docs/ANALYSIS.md](docs/ANALYSIS.md)).
- Server-side throttling (free account, network egress, source datacenter) cannot be changed by a client Hook; the module removes the client's self-imposed 2-connection / 2 MiB cap.

## Acknowledgements

- [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix) — Compose UI library.
- [LSPosed](https://github.com/LSPosed/LSPosed) — module runtime.
- [REA](https://github.com/morluto/rea) — reverse-engineering tooling used during analysis.
- [XposedBridge](https://github.com/rovo89/XposedBridge) — Xposed API.

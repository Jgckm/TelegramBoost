<h1 align="center">TelegramBoost</h1>

<p align="center"><strong>Client-side download acceleration for Telegram Android 13.4.6</strong></p>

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

**TelegramBoost** is an LSPosed/Xposed module for **Telegram Android 13.4.6** (Play build 74211 and website build 74219). It removes Telegram's client-side download throttling and exposes **three runtime-selectable speed tiers** through a Miuix UI built with Compose Multiplatform.

> [!IMPORTANT]
> **Scope:** TelegramBoost only changes Telegram's client-side connection pool, byte budget, and in-flight request limits. It does not modify the Telegram APK and does not change server-side account throttling.

## Features

- **Three speed tiers** — Balanced, Fast, and Extreme, selectable at runtime with a live parameter preview.
- **Client-side limit removal** — raises the free download path from 2 connections / 2 MiB to 8 connections with 16–64 MiB windows.
- **Miuix settings UI** — HyperOS-style interface built with Compose Multiplatform, following SukiSU-Ultra's Miuix home layout: status card, stat tiles, inline three-tier selector, info card, and Home/More bottom-navigation tabs; updates and About share the More page.
- **Localized UI** — English (default) and Simplified Chinese via Android string resources and `android:localeConfig`; follows the system or per-app language.
- **In-app update check** — checks the release `update.json` over HTTPS, compares `versionCode`, and offers the new APK download; the auto-check toggle runs on launch/resume at most once every 6 hours, and a discovered update stays visible across restarts.
- **LSPosed scope status** — probes the running Telegram process for a module heartbeat; the home card shows `Not confirmed` until a heartbeat is seen, then remembers the authorization so a frozen or stopped Telegram does not turn into a false error.
- **LSPosed `XSharedPreferences` transport** — no exported `ContentProvider`, no world-readable files, and no Android 11+ package-visibility dependency.
- **Runtime layout guard** — validates the obfuscated `FileLoadOperation` fields/methods and supports both Play (`j74`) and website (`l74`) 13.4.6 builds. There is no hard `versionName`/`versionCode` lock; if no known layout matches, hooks stay inactive.
- **Reversible** — does not write to Telegram's data directory; disable the scope or uninstall the module to roll back.

## Screenshots

<p align="center">
  <img src="docs/ui-tier1.png" width="320" alt="Miuix UI: Tier 1 · Balanced" />
  <br>
  <sub>Default UI · Tier 1 · Balanced · English · Android 16 (API 36) emulator</sub>
</p>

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

Download the latest signed APK from [GitHub Releases](https://github.com/Jgckm/TelegramBoost/releases/latest).

**Requirements**

- Android 12L or newer (Telegram 13.4.6 has `minSdk 32`).
- [LSPosed](https://github.com/LSPosed/LSPosed) (or a compatible Xposed framework).
- **Telegram Android 13.4.6** — Play build (`org.telegram.messenger`, 74211) or website build (`org.telegram.messenger.web`, 74219). Other Telegram versions are untested; hooks are installed only when the expected layout is found.

**Steps**

1. Install the APK downloaded from Releases, or build a debug APK with `./gradlew :app:assembleDebug`.
2. Open **LSPosed Manager → Modules**, enable **TelegramBoost**, and check **Telegram** (`org.telegram.messenger` or `org.telegram.messenger.web`) in its scope.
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
[TG Boost] installed for org.telegram.messenger: fileLoadOperation=j74 nativeScheduler=true
[TG Boost] native download scheduler marked as premium
```

The website build logs `org.telegram.messenger.web` and `fileLoadOperation=l74`. `unsupported Telegram layout ...` means no known `FileLoadOperation` candidate matched; the obfuscated layout has likely changed and needs retargeting.

</details>

## How It Works

TelegramBoost was built from a REA/JADX analysis of `Telegram - v13.4.6.apk` (Play build, SHA-256 `7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca`) and the official website build (`org.telegram.messenger.web`, 74219, SHA-256 `aea96bd8cbd9149009215cace1f98665e52b7d46967ca2e1a29e57967a241520`). The Play sample is an Android App Bundle base split with complete `classes*.dex` files but no ABI/density splits or `.so` libraries; the DEX is enough to locate the Java layer.

The obfuscated class appears as `defpackage.j74` in JADX, but its actual DEX name is the default-package class **`j74`** (descriptor `Lj74;`) in the Play build; the website build uses **`l74`** (descriptor `Ll74;`). Both classes share the same field and method layout. Full evidence and a retargeting guide are in [docs/ANALYSIS.md](docs/ANALYSIS.md).

<details>
<summary><b>Hook targets (Telegram 13.4.6)</b></summary>

| Target | Action |
| --- | --- |
| `ConnectionsManager.init(...)` | Set `args[14]` (`userPremium`) to `true` before the call, so the native scheduler uses the Premium download budget/count limits. Java-side premium checks remain untouched. |
| `j74.r()` / `l74.r()` (after) | Write tier-specific `n` (`downloadChunkSizeBig`), `q` (`maxCdnParts`), and `o`/`p` (`maxDownloadRequests` / `maxDownloadRequestsBig`) for regular downloads. Story, stream, forced-small-chunk, preload-video, and `preload_prefix_size` paths are left alone. The connection-pool width `g` is not changed here because special-operation flags are not yet assigned in the constructor. |
| `j74.q()` / `l74.q()` (after) | Filter special operations, then set `g=8` for regular downloads (including unknown-size and non-byte-budget files). When `f` (`useDownloadByteBudget`) is true: for small chunks (`j0 < 512 KiB`), keep `f=true` and set `k0 = 16 MiB / j0`; for large files, set `f=false` and `k0` to the tier's 32/64 request limit. |
| Runtime layout guard | Try the known class candidates (`j74`, `l74`), verify field types and `q()`/`r()` descriptors with `XposedHelpers.findField` / `findMethodExactIfExists`. On mismatch, only log and stay passive; there is no hard versionName/versionCode check. |

</details>

**Settings transport:** the tier is read inside the Telegram process with `XSharedPreferences("com.jgckm.telegramboost", "boost_settings")`. The early-build `ContentProvider` was removed after Android 11+ package visibility was found to block provider resolution from Telegram.

## Update Checking

The **Check for updates** card fetches the latest release metadata from:

```text
https://github.com/Jgckm/TelegramBoost/releases/latest/download/update.json
```

It compares `versionCode` with the installed app and, when a newer version exists, shows the release notes and opens `apkUrl`. Release builds are prepared by bumping the app version, committing, and pushing a `v*` tag. The Release workflow builds and signs the APK in CI, verifies the signature, generates `update.json` from the built APK, and publishes a GitHub Release with the APK, `.sha256`, and `update.json` attached.

The repository-root [update.json](update.json) is kept as the v1.3.0 package-rename bridge for app versions 1.2.1 and older; versions 1.2.2 and newer read the Release asset, so future releases do not require editing the repository file.

## CI

GitHub Actions has two workflows:

- [`.github/workflows/ci.yml`](.github/workflows/ci.yml) — runs on pushes to `main`, pull requests, and manual dispatches. It installs Android SDK 37, runs `:app:lintDebug`, builds debug and unsigned release APKs, and verifies the module APK metadata.
- [`.github/workflows/release.yml`](.github/workflows/release.yml) — runs on `v*` tag pushes (or `workflow_dispatch` with a tag). It checks out the tag, builds and signs the release APK with repository secrets, verifies the non-debug certificate, generates `update.json`, and publishes a GitHub Release with the APK, `.sha256`, and `update.json` assets.

Release signing uses repository Actions secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`); local builds use `keystore.properties`.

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
> `release` uses the keystore from `keystore.properties` when present; without it, `assembleRelease` produces an unsigned APK. Debug builds still use the Android debug key. R8/minification is intentionally disabled to avoid Compose/Miuix runtime class-removal issues.

## Signing

Release builds are signed with the key configured in `keystore.properties` at the repository root (gitignored; template: [keystore.properties.example](keystore.properties.example)):

```properties
storeFile=/absolute/path/to/telegramboost-release.jks
storePassword=...
keyAlias=telegramboost
keyPassword=...
```

`app/build.gradle.kts` enables v2/v3 signing when this file exists. The keystore and passwords are never stored in this repository. Keep a secure backup: if the key is lost, future versions cannot be installed as updates.

For CI releases, add the same signing material as repository Actions secrets:

- `KEYSTORE_BASE64` — `base64 -w0 ~/.android/keystores/telegramboost-release.jks`
- `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` — values from `keystore.properties`

The Release workflow writes a temporary `keystore.properties` on the runner, builds `app-release.apk`, rejects the Android Debug certificate, and uploads the APK plus `.sha256` to the GitHub Release.

> [!IMPORTANT]
> v1.2.1 switches from the Android Debug key to a release key. Android refuses to update an app across signing keys, so uninstall any previous debug-signed TelegramBoost before installing v1.2.1 (the tier preference resets to default). Current signer certificate SHA-256: `beb5b56177724da23775b2272efcd174fdd9901a25d9fa6207099e1b88358f52`.

> [!IMPORTANT]
> **Package rename (v1.3.0):** the application ID changed from `dev.jgckm.telegramboost` to `com.jgckm.telegramboost`. Android treats it as a new app: uninstall the old TelegramBoost, install the new APK, and re-enable the module for Telegram in LSPosed. The tier preference resets to default.

## Verification

| Check | Result |
| --- | --- |
| Build & lint | ✅ `assembleDebug`, `assembleRelease`, `lintDebug` |
| Target layout | ✅ `python3 tools/verify_targets.py` → `PASS` (Play and website builds) |
| APK metadata | ✅ Xposed metadata, `xposed_init`, release-key v2/v3 signature |
| Emulator (Android 16) | ✅ English / zh-CN UI, update check, tier switch, prefs write, resume refresh |
| Physical-device LSPosed | ✅ Verified working on a real device |

```bash
python3 tools/verify_targets.py [path/to/Telegram.apk] [--module module.apk]
```

Without arguments the script uses `./Telegram - v13.4.6.apk` and `app/build/outputs/apk/release/app-release.apk`. It identifies the Play or website build by SHA-256 and validates the corresponding `j74`/`l74` field types (including `q`), the `q()`/`r()` descriptors, the `ConnectionsManager.init` descriptor, the module `xposed_init`, and the hook constants in the module DEX.

<details>
<summary><b>Detailed verification notes</b></summary>

- REA confirms `j74.q()`/`j74.r()` (Play) and `l74.q()`/`l74.r()` (website) are `()V`; `ConnectionsManager.init` is `(III` + 9 `String` + `IJZZ)V`; DEX field types are `f:Z, g:B, k0:I, j0:I, j:Z, r0:Z, e:Z, y:Z, n:I, o:B, p:B, q:I, J:I`. `tools/verify_targets.py` passes for both builds.
- Signing: `apksigner verify` passes with v2/v3 schemes; the signer is a release certificate (`CN=TelegramBoost, OU=Open Source, O=TelegramBoost, C=CN`, SHA-256 `beb5b561...`), not the Android Debug certificate.
- Emulator: APK installs, `MainActivity` launches, and the English Miuix UI renders. `adb shell cmd locale set-app-locales com.jgckm.telegramboost --user 0 --locales zh-CN` switches every string to Simplified Chinese. The update check fetches `update.json` and reports the expected status. Selecting Tier 3 writes `<int name="tier" value="2" />` to `shared_prefs/boost_settings.xml`. Installing/removing a fake Telegram package and returning to the app refreshes the status card on resume.
- The provided Telegram APK is a base split without ABI/density splits; installing it fails with `INSTALL_FAILED_MISSING_SPLIT`, so LSPosed in-process runtime verification could not be performed in the emulator.
- Real-device verification: confirmed working on a physical device with the Telegram 13.4.6 Play build (74211) and LSPosed (maintainer report). Quantitative speed benchmarks and saved logcat were not recorded.
- Still outside direct verification: server-side/account throttling and real network effects.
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

- Default branch: `main`; current release tag: `v1.4.0`.
- Versioning: `versionCode` increases monotonically on every release (`1` for v1.0.0, `2` for v1.1.0, `3` for v1.2.0, `4` for v1.2.1, `5` for v1.2.2, `6` for v1.3.0, `7` for v1.4.0); `versionName` follows Semantic Versioning.
- Tracked: source, Gradle wrapper, `app/libs/api-82.jar`, documentation, verification script, `update.json`, `keystore.properties.example`.
- Ignored: `build/`, `app/build/`, `dist/`, `.gradle/`, `.kotlin/`, `local.properties`, `.rea/`, `keystore.properties`, `*.jks`, `*.keystore`, `*.p12`, and the user-supplied `Telegram - v13.4.6.apk` sample.
- Release APKs are attached to GitHub Releases instead of being committed; `dist/` is gitignored.

<details>
<summary><b>Project structure</b></summary>

```text
.
├── .github/workflows/
│   ├── ci.yml                          # Build & lint CI (no publishing)
│   └── release.yml                     # Build, sign & publish GitHub Release
├── app/
│   ├── build.gradle.kts
│   ├── libs/api-82.jar                 # compileOnly: Xposed API 82
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/xposed_init
│       ├── java/com/jgckm/telegramboost/
│       │   ├── MainActivity.kt         # Miuix Compose entry
│       │   ├── ui/BoostApp.kt          # Three-tier settings UI (i18n resources)
│       │   ├── BoostTiers.kt           # Tier definitions (string resource IDs)
│       │   ├── BoostPrefs.kt           # SharedPreferences storage
│       │   ├── RemoteSettings.kt       # Hook-side XSharedPreferences cache
│       │   ├── UpdateChecker.kt        # In-app GitHub update check (update.json)
│       │   ├── TelegramSupport.kt      # Telegram package list / version display
│       │   ├── SpeedBoostModule.kt     # xposed_init entry
│       │   └── TelegramHook.kt         # Target class/method hooks
│       └── res/                        # Theme, icon, xposedscope, strings (en / zh-rCN)
├── docs/
│   ├── ANALYSIS.md / ANALYSIS.zh-CN.md
│   ├── codex-review-round*.txt
│   └── ui-tier1.png                    # Miuix UI screenshot (English)
├── tools/verify_targets.py             # Target DEX layout + module APK check
├── update.json                         # Legacy update manifest for <= 1.2.1 (new clients read Release asset)
├── LICENSE                             # GPL-3.0-or-later
├── keystore.properties.example         # Release signing template (real file is gitignored)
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

- The hooks support the Telegram 13.4.6 Play (`j74`) and website (`l74`) builds. Other Telegram versions are untested; after an update, re-analyze the target with REA and update the candidate mapping if needed (see [docs/ANALYSIS.md](docs/ANALYSIS.md)).
- Server-side throttling (free account, network egress, source datacenter) cannot be changed by a client Hook; the module removes the client's self-imposed 2-connection / 2 MiB cap.

## Acknowledgements

- [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix) — Compose UI library.
- [LSPosed](https://github.com/LSPosed/LSPosed) — module runtime.
- [REA](https://github.com/morluto/rea) — reverse-engineering tooling used during analysis.
- [XposedBridge](https://github.com/rovo89/XposedBridge) — Xposed API.

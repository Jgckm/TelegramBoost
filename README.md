# TelegramBoost

[English](README.md) | [简体中文](README.zh-CN.md)

![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)
![Platform: Android](https://img.shields.io/badge/Platform-Android-3DDC84.svg)
![Telegram: 13.4.6 (74211)](https://img.shields.io/badge/Telegram-13.4.6%20(74211)-26A5E4.svg)

**TelegramBoost** is an LSPosed/Xposed module for **Telegram Android 13.4.6 (versionCode 74211)**. It removes Telegram's client-side download throttling and exposes **three adjustable speed tiers** through a Miuix UI (Compose Multiplatform, HyperOS-style).

> **Scope:** TelegramBoost only changes Telegram's client-side connection pool, byte budget, and in-flight request limits. It does not modify the Telegram APK and does not change server-side account throttling.

## Screenshots

Captured on an Android 16 (API 36) x86_64 emulator:

| Locale | Tier 1 (default) | Tier 3 (after switching) |
| --- | --- | --- |
| English | <img src="docs/ui-tier1.png" width="300" alt="Miuix UI: Tier 1 (English)" /> | <img src="docs/ui-tier3.png" width="300" alt="Miuix UI: Tier 3 (English)" /> |
| 简体中文 | <img src="docs/ui-zh-CN-tier1.png" width="300" alt="Miuix UI: Tier 1 (Chinese)" /> | <img src="docs/ui-zh-CN-tier3.png" width="300" alt="Miuix UI: Tier 3 (Chinese)" /> |

## Features

- **Three speed tiers** — Balanced, Fast, and Extreme, selectable at runtime.
- **Client-side limit removal** — raises the free download path from 2 connections / 2 MiB to 8 connections with 16–64 MiB windows, depending on tier.
- **Miuix settings UI** — tier selector plus a live preview of the active parameters.
- **Localized UI** — English (default) and Simplified Chinese through Android string resources (`values/` and `values-zh-rCN/`) with `android:localeConfig`, so the UI follows the system or per-app language.
- **LSPosed `XSharedPreferences` transport** — no exported `ContentProvider`, no world-readable files, and no Android 11+ package-visibility dependency.
- **Version and layout guard** — checks the obfuscated class layout and the exact Telegram `versionName` + `versionCode`; stays passive on mismatch.
- **Non-invasive** — does not write to Telegram's data directory; disable the scope or uninstall the module to roll back.

## Speed Tiers

| Tier | Large-file chunk | Connection pool | Max concurrent requests | Large-file window | Scheduler |
| --- | --- | --- | --- | --- | --- |
| Tier 1 · Balanced (default) | 512 KB | 8 | 32 | 16 MiB | Count-based (32 requests) |
| Tier 2 · Fast | 512 KB | 8 | 64 | 32 MiB | Count-based (64 requests, byte-budget flag off) |
| Tier 3 · Extreme | 1 MB | 8 | 64 | 64 MiB | Count-based (64 requests, byte-budget flag off) |

- **Known-size small files** (Telegram's 32 KB chunk path) always use the Premium **16 MiB byte budget + 512-request window**, even on a free account.
- **Unknown-size and non-byte-budget regular downloads** keep the 8-connection pool and use the tier's 32/64 request limit.
- **Settings** are read through LSPosed's `XSharedPreferences`. Because the module declares `xposedminversion=93` (> 92), LSPosed serves the module preferences via its prefs service. The hook caches the value for 400 ms. Changes apply to **new download tasks** immediately; active tasks may need to be paused and resumed.
- **Rollback** requires no cleanup inside Telegram: disable the module scope, force stop Telegram, or uninstall the module.

## How It Works

TelegramBoost was developed from a REA/JADX analysis of `Telegram - v13.4.6.apk` (SHA-256 `7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca`). The sample is an Android App Bundle base split (`requiredSplitTypes=base__abi,base__density`) with complete `classes*.dex` files but no ABI/density splits or `.so` libraries, so it cannot be installed standalone; the DEX is sufficient to locate the Java layer.

### Hook Targets

| Target | Action |
| --- | --- |
| `ConnectionsManager.init(...)` | Set `args[14]` (`userPremium`) to `true` before the call. The native scheduler then uses the Premium download budget/count limits. Java-side premium checks remain untouched. |
| `j74.r()` (after) | Write tier-specific `n` (`downloadChunkSizeBig`), `q` (`maxCdnParts`), and `o`/`p` (`maxDownloadRequests` / `maxDownloadRequestsBig`) for regular downloads. Story, stream, forced-small-chunk, preload-video, and `preload_prefix_size` paths are left alone. The connection-pool width `g` is not changed here because special-operation flags are not assigned yet in the constructor. |
| `j74.q()` (after) | Filter special operations, then set `g=8` for regular downloads (including unknown-size and non-byte-budget files). If `f` (`useDownloadByteBudget`) is true: for small chunks (`j0 < 512 KiB`), keep `f=true` and set `k0 = 16 MiB / j0`; for large files, set `f=false` and `k0` to the tier's 32/64 request limit. |
| Version/layout guard | Verify the field layout via `XposedHelpers.findField` and the package via `PackageInfo` (`13.4.6` / `74211`). On mismatch, only log and stay passive. |

The obfuscated class appears as `defpackage.j74` in JADX, but its actual DEX name is the default-package class **`j74`** (descriptor `Lj74;`). See [docs/ANALYSIS.md](docs/ANALYSIS.md) for the full REA evidence trail and version-retargeting guide.

### Settings Transport

The module preference (tier) is read inside the Telegram process via `XSharedPreferences("dev.jgckm.telegramboost", "boost_settings")`. The exported `ContentProvider` used in early builds was removed after Android 11+ package visibility was found to block provider resolution from Telegram (see the Codex review notes in this README).

## Requirements

- An Android device with **LSPosed** and **Telegram Android 13.4.6 (versionCode 74211)** installed (`org.telegram.messenger`).
- For building: JDK 21, Android SDK **Platform 37.0** and **Build-Tools 37.0.0**; Gradle 9.9.4 is provided by the wrapper.

## Installation

Prebuilt APK: [dist/TelegramBoost-v1.0.0.apk](dist/TelegramBoost-v1.0.0.apk)  
SHA-256: `1898ead054160cb8210a91c871a1a3c9f863bd8ba393084d80fecdf7c4704bb3`

1. Install `dist/TelegramBoost-v1.0.0.apk` (or build the debug APK with `./gradlew :app:assembleDebug`).
2. Open **LSPosed Manager → Modules**, enable **TelegramBoost**, and select **Telegram** (`org.telegram.messenger`) in its scope.
3. Force stop Telegram and reopen it. A full reboot is recommended after enabling the scope for the first time.
4. Open **TelegramBoost** and choose Tier 1, 2, or 3.
5. Download a file larger than 10 MB in Telegram and observe the speed. Tier changes apply to new download tasks; pause/resume an active task to pick up new parameters.

Check the logs:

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

## Build

Environment used for the current build:

| Component | Version |
| --- | --- |
| JDK | 21 (Temurin) |
| Gradle | 9.9.4 (wrapper) |
| Android Gradle Plugin | 9.5.3 (built-in Kotlin 2.5.0) |
| Compose compiler plugin | 2.5.0 |
| compileSdk / targetSdk / minSdk | 37 (minor 0) / 36 / 26 |
| Miuix | 0.9.4 |
| activity-compose | 1.13.1 |
| Android SDK | Build-Tools 37.0.0, Platform android-37.0 |

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleRelease   # app/build/outputs/apk/release/app-release.apk
./gradlew :app:assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
```

The current `release` build is signed with the Android debug key for easy testing. Replace `signingConfig` in `app/build.gradle.kts` with your own signing configuration before public distribution. R8/minification is intentionally disabled to avoid Compose/Miuix runtime class-removal issues.

## Verification

Target-layout check:

```bash
python3 tools/verify_targets.py [path/to/Telegram.apk] [--module module.apk]
```

Without arguments it uses `./Telegram - v13.4.6.apk` and `app/build/outputs/apk/release/app-release.apk`. The script validates the target SHA-256, the `j74` field types (including `q`), the `q()`/`r()` descriptors, the `ConnectionsManager.init` descriptor, the module `xposed_init`, and the hook constants in the module DEX. It exits with a clear error when the sample APK is missing.

Performed checks:

- `:app:assembleDebug`, `:app:assembleRelease`, and `:app:lintDebug` succeed; the `dist` APK matches the build output.
- The release manifest contains `xposedmodule`, `xposeddescription`, `xposedminversion`, and `xposedscope`; `assets/xposed_init` points to `dev.jgckm.telegramboost.SpeedBoostModule`; no exported `ContentProvider` is present.
- `apksigner verify` passes (v2 signature, Android Debug certificate).
- REA confirms `j74.q()`/`j74.r()` are `()V`; `ConnectionsManager.init` is `(III` + 9 `String` + `IJZZ)V`; DEX field types are `f:Z, g:B, k0:I, j0:I, j:Z, r0:Z, e:Z, y:Z, n:I, o:B, p:B, q:I, J:I`.
- Android 16 (API 36) x86_64 emulator: APK installs, `MainActivity` launches, and the English Miuix UI renders. `adb shell cmd locale set-app-locales dev.jgckm.telegramboost --user 0 --locales zh-CN` switches every string to Simplified Chinese. Selecting Tier 3 updates the parameters and writes `<int name="tier" value="2" />` to `shared_prefs/boost_settings.xml`. Installing/removing a fake Telegram package and returning to the app refreshes the status card on resume.
- The provided Telegram APK is a base split without ABI/density splits; installing it fails with `INSTALL_FAILED_MISSING_SPLIT`, so LSPosed in-process runtime verification could not be performed in the emulator.

Not yet verified:

- Physical-device LSPosed runtime logs and real download-speed comparison on a complete Telegram 13.4.6 (74211) install.
- Server-side/account throttling and real network effects.
- End-to-end `XSharedPreferences` prefs-service reads in a live LSPosed environment (the path was checked against LSPosed source, in the `newModule` branch).

Codex review transcripts: [round 1](docs/codex-review-round1.txt), [round 2](docs/codex-review-round2.txt), [round 3](docs/codex-review-round3.txt). Across the three rounds, 8 findings were fixed and 1 finding (chunk-size branch inversion) was verified as a false positive via DEX disassembly.

## Project Structure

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
│       │   ├── ui/BoostApp.kt          # Three-tier settings UI
│       │   ├── BoostTiers.kt           # Tier definitions
│       │   ├── BoostPrefs.kt           # SharedPreferences storage
│       │   ├── RemoteSettings.kt       # Hook-side XSharedPreferences cache
│       │   ├── TelegramSupport.kt      # Package/version validation
│       │   ├── SpeedBoostModule.kt     # xposed_init entry
│       │   └── TelegramHook.kt         # Target class/method hooks
│       └── res/                        # Theme, icon, xposedscope, i18n strings (en / zh-rCN)
├── docs/
│   ├── ANALYSIS.md                     # REA analysis (English)
│   ├── ANALYSIS.zh-CN.md               # REA analysis (Chinese)
│   ├── codex-review-round*.txt         # Codex review transcripts
│   └── ui-*.png                        # Miuix UI screenshots (en / zh-CN)
├── tools/verify_targets.py             # Target DEX layout + module APK check
├── dist/TelegramBoost-v1.0.0.apk       # Built release APK
├── LICENSE                             # GPL-3.0-or-later
├── DISCLAIMER.md / DISCLAIMER.zh-CN.md
├── THIRD_PARTY_NOTICES.md / THIRD_PARTY_NOTICES.zh-CN.md
├── licenses/Apache-2.0.txt
├── README.md / README.zh-CN.md
├── build.gradle.kts, settings.gradle.kts, gradle.properties
├── gradlew, gradle/wrapper/
└── Telegram - v13.4.6.apk              # Sample (not tracked; user-supplied)
```

## Version Control

- Default branch: `main`; current release tag: `v1.0.0`.
- Tracked: source, Gradle wrapper, `app/libs/api-82.jar`, documentation, verification script, `dist/TelegramBoost-v1.0.0.apk` and its `.sha256`.
- Ignored: `build/`, `app/build/`, `.gradle/`, `.kotlin/`, `local.properties`, `.rea/`, and the user-supplied `Telegram - v13.4.6.apk` sample.
- Because the sample APK is not tracked, pass its path to `tools/verify_targets.py` in a fresh clone.

## License and Disclaimer

- Licensed under the **GNU General Public License v3.0 or later** — see [LICENSE](LICENSE).
- Read [DISCLAIMER.md](DISCLAIMER.md) before use.
- Third-party components and licenses: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md); Apache-2.0 text: [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt).
- TelegramBoost is **not affiliated with, endorsed by, or sponsored by** Telegram, LSPosed, Xiaomi/HyperOS, or Miuix.

## Notes and Limitations

- Tiers 2 and 3 use 64 concurrent download requests; memory and battery usage are higher than Tier 1. Drop to Tier 1 if you see `FLOOD_WAIT`, failed downloads, or excessive heat.
- The hooks are pinned to the `13.4.6 (74211)` obfuscated names. After a Telegram update, re-analyze the target with REA and update the mapping (see [docs/ANALYSIS.md](docs/ANALYSIS.md)).
- Server-side throttling (free account, network egress, source datacenter) cannot be changed by a client Hook; the module removes the client's self-imposed 2-connection / 2 MiB cap.

## Acknowledgements

- [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix) for the Compose UI library.
- [LSPosed](https://github.com/LSPosed/LSPosed) for the module runtime.
- [REA](https://github.com/morluto/rea) for the reverse-engineering tooling used during analysis.
- [XposedBridge](https://github.com/rovo89/XposedBridge) for the Xposed API.

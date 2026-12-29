# Telegram v13.4.6 Download Throttling Analysis

[English](ANALYSIS.md) | [简体中文](ANALYSIS.zh-CN.md)

This document records how REA (JADX provider) was used to locate Telegram's client-side download throttling, the conclusions, and the Evidence IDs. It is also a guide for retargeting a future Telegram version.

## Sample

| Item | Value |
| --- | --- |
| File | `Telegram - v13.4.6.apk` |
| SHA-256 | `7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca` |
| Package | `org.telegram.messenger` |
| versionName / versionCode | `13.4.6` / `74211` |
| minSdk / targetSdk | 32 / 36 |
| Form | Android App Bundle base split (`requiredSplitTypes=base__abi,base__density`); complete DEX files, no ABI/density splits or `.so` |

### Supported Builds

Both official Telegram 13.4.6 builds keep the same `FileLoadOperation` field and method layout, but R8 renames the class differently:

| Build | Package | versionCode | `FileLoadOperation` class | Sample SHA-256 |
| --- | --- | --- | --- | --- |
| Play | `org.telegram.messenger` | 74211 | `j74` (`Lj74;`) | `7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca` |
| Website | `org.telegram.messenger.web` | 74219 | `l74` (`Ll74;`) | `aea96bd8cbd9149009215cace1f98665e52b7d46967ca2e1a29e57967a241520` |

The website APK is the official download at `https://telegram.org/dl/android/apk`; it is a full APK with native libraries, while the Play sample above is a base split. In the website build, `j74` exists but is an unrelated two-field class; `TL_upload_getFile` is referenced by `l74` instead. `TelegramHook.kt` tries both class candidates and validates the field/method layout at runtime, so there is no hard `versionName`/`versionCode` lock.

## Reproduction Environment

```bash
export JAVA_HOME=~/.local/opt/jdk-21
export PATH="$JAVA_HOME/bin:$PATH"
export REA_JADX_MCP_JAR=~/.local/opt/rea/jadx-headless-mcp-0.8.0-all.jar

rea inspect-android-package "Telegram - v13.4.6.apk" --detail summary \
  --evidence_output .rea/pkg-summary.json --json
rea search-android-classes "Telegram - v13.4.6.apk" "TL_upload_getFile" --json
rea inspect-android-class "Telegram - v13.4.6.apk" defpackage.j74 --detail summary \
  --evidence_output .rea/j74-class.json --json
rea inspect-android-method "Telegram - v13.4.6.apk" defpackage.j74 q --detail summary \
  --evidence_output .rea/j74-q.json --json
rea inspect-android-method "Telegram - v13.4.6.apk" defpackage.j74 r --detail summary \
  --evidence_output .rea/j74-r.json --json
rea inspect-android-method "Telegram - v13.4.6.apk" org.telegram.tgnet.ConnectionsManager init \
  --detail summary --evidence_output .rea/init-summary.json --json
```

In addition, JADX CLI was used for a full decompile (`jadx -d .rea/jadx-src --no-res --show-bad-code ...`; 266 methods failed but the target class was unaffected) and `apktool d -s` to decode resources. These were used to cross-locate code by strings and call sites.

## Locating Process

1. The class names are obfuscated; directly searching for `FileLoadOperation` / `FileLoader` returned no results. The upstream source shows that regular file downloads use `TLRPC.TL_upload_getFile` for `upload.getFile`.
2. In the DEX, this TL class has constructor `-1101843010` (`0xbe5335be`). Searching for `TL_upload_getFile` in the decompiled sources hit only `org/telegram/tgnet/TLRPC.java`, `ConnectionsManager.java`, and `defpackage/j74.java`.
3. `defpackage/j74.java` (actual DEX name `j74`, default package) contains the `downloadChunkSizeBig` field, the `updateParams()` logic, `TL_upload_getCdnFile` / `TL_upload_getWebFile` branches, chunked file writes, and delegate callbacks. This confirms it is `FileLoadOperation`.
4. Searching for the 512 KB constant and the 2 MiB / 16 MiB constants located `r()` (`updateParams`) and `q()` (`updateDownloadByteBudget`).

## Key Code (JADX Excerpts)

### `j74.r()` → `updateParams()`

```java
public final void r() {
    int i;
    int i2 = 131072;
    if ((this.J > 0 || x87.s1(this.R).n4.c3.f) && !this.e) {
        i = TLObject.FLAG_19;
        this.n = TLObject.FLAG_19;   // 524288 = 512 KiB
        this.o = (byte) 8;
        this.p = (byte) 8;
    } else {
        this.n = 131072;             // 128 KiB
        this.o = (byte) 4;
        this.p = (byte) 4;
        i = 131072;
    }
    ...
    this.q = (int) (2097152000 / ((long) i2)); // maxCdnParts
}
```

Mapping: `n=downloadChunkSizeBig`, `o=maxDownloadRequests`, `p=maxDownloadRequestsBig`, `q=maxCdnParts`.

### `j74.q()` → `updateDownloadByteBudget()`

```java
public final void q() {
    boolean z = !x87.s1(this.R).n4.F0.f && this.b0 > 0 && this.h0 == null
        && !this.n0 && !this.y && this.J == 0;
    this.f = z;                              // useDownloadByteBudget
    if (z) {
        boolean zP = a6c.h(this.R).p();      // UserConfig.isPremium()
        this.g = zP ? (byte) 8 : (byte) 2;   // downloadConnectionsCount
        this.k0 = ((zP ? 16 : 2) << 20) / this.j0; // currentMaxDownloadRequests
    }
}
```

`a6c.h(R).p()` decompiles to:

```java
public final boolean p() {
    TLRPC.User user = this.c;
    if (user == null) return false;
    return user.premium;
}
```

### `j74.p(int)` → `startDownloadRequest(int)`

```java
// Connection-pool width g is a power of two; pick a connection by request count.
i6 = ((r0.l0 & (r0.g - 1)) << 16) | 2;

if (r0.f) {                 // useDownloadByteBudget
    i12 = 262144 | i7;      // RequestFlagDownloadByteBudget
    if (j8 < 20480) i7 |= 393216; // also RequestFlagSmallDownload(131072)
    else i7 = i12;
}
```

In `ConnectionsManager.java`:

```java
public static final int DownloadConnectionsCount = 8;
public static final int RequestFlagSmallDownload = 131072;
public static final int RequestFlagDownloadByteBudget = 262144;
// native_sendRequest(..., downloadSize)
if ((i & 262144) == 0 || (i3 & 65535) != 2) i5 = 0;
else if (tLObject instanceof TLRPC.TL_upload_getFile)
    i5 = ((TLRPC.TL_upload_getFile) tLObject).limit;
```

`ConnectionsManager.init(...)` signature (REA): `(III` + 9 `String` + `IJZZ)V`. The 15th parameter, `boolean z`, is `userPremium`; the tail of the method calls `native_init(..., z, z2, ...)` and passes it to the native `tgnet` layer. In upstream C++, `currentUserPremium` controls `DownloadRequestBudget` (2 MiB free / 16 MiB Premium) and the count limits (32 free / 64 Premium, per DC).

## Upstream Source Cross-Check

The following files from `DrKLO/Telegram` master were also fetched for semantic cross-checking. The actual hooks only depend on the APK's obfuscated class names and fields:

- `TMessagesProj/src/main/java/org/telegram/messenger/FileLoadOperation.java`
- `TMessagesProj/src/main/java/org/telegram/tgnet/ConnectionsManager.java`
- `TMessagesProj/jni/tgnet/ConnectionsManager.cpp`, `DownloadRequestBudget.h`, `Defines.h`

Key constants:

- `FileLoadOperation.updateDownloadByteBudget()`: `downloadConnectionsCount = premium ? 8 : 2; byteBudget = (premium ? 16 : 2) * 1024 * 1024;`
- C++ `Defines.h`: `DOWNLOAD_CONNECTIONS_COUNT 8`, `MAX_DOWNLOAD_REQUESTS 16 * 2`, `MAX_DOWNLOAD_REQUESTS_PREMIUM 32 * 2`
- C++ `DownloadRequestBudget`: `limit = (premium ? 16u : 2u) * 1024 * 1024`

The APK is a base split without `.so` files, so the native-layer conclusions come from the Java interface in the same version and the corresponding upstream source. They are inferred rather than directly observed inside this APK.

## Evidence IDs

| Operation | Evidence (summary / view) | Complete result |
| --- | --- | --- |
| `inspect_android_package` summary | `ev_417fdc7b067a038017050af7dc8173fddd1dec145ba45baf1de7487ad59f90f8` | `ev_9dd13da07b2465818952757eb93f19ca8deca1c123ebec41604e70a56051691d` |
| `inspect_android_class defpackage.j74` | `ev_5060cb61a74cc0126ffda11c49204cac35f83ff51e8900933cdd3f58dc2abb0d` | `ev_c9bab7807d7ef73591992a03d17fb7e1ebe69443b94c609348b85a9e5b697b63` |
| `inspect_android_method defpackage.j74 q` | `ev_114350a8e9fbff84dea20d65cc38f0b63113dd48ddb4de5dc9ec07e0513cdb3d` | `ev_7865d031e67f341077c029083c5fc00c7279a05859911362f7346a7e0ba36b54` |
| `inspect_android_method defpackage.j74 r` | `ev_3e0ce6afa2ed8cc3c92d753c8f080e53395b0a87a188422b6734e0d08d770202` | `ev_0ac8873234e0490e32df4ea110ed7d66cffb3f8452569706ac4dd1eb97b34010` |
| `inspect_android_method ConnectionsManager init` | `ev_af6ca5e5d9549e8e27eb8d061b718968d0d297591713cde04802564f24e053f6` | `ev_fc1b119f947ce6af6d362c2a981454428b803287630eaf3473d2f69f456af770` |

The local `.rea/` directory retains the full Evidence bundles (`pkg-summary.json`, `j74-class.json`, `j74-q.json`, `j74-r-summary.json`, `init-summary.json`), the JADX decompile tree, and the apktool output.

## Retargeting Notes

1. Use `rea search-android-classes` / grep for `TL_upload_getFile` to find the new `upload.getFile` request construction site and locate the new `FileLoadOperation` equivalent.
2. Find the two branches of `UserConfig.isPremium()` (previously `a6c.h(account).p()`): `2 / 2 << 20` and `8 / 16 << 20`. That identifies `updateDownloadByteBudget`.
3. Typical fields: `useDownloadByteBudget` (boolean), `downloadConnectionsCount` (byte), `currentMaxDownloadRequests` (int), `currentDownloadChunkSize` (int), `downloadChunkSizeBig` (int), `maxDownloadRequests/Big` (byte).
4. Update the class-name candidate list and field/method names in `app/src/main/java/dev/jgckm/telegramboost/TelegramHook.kt`, confirm the signatures with `rea inspect-android-method`, then rebuild. The runtime check is layout-based; an unknown layout stays passive.
5. If `ConnectionsManager.init` still has `userPremium` at the same position, keep forcing the native scheduler to use the Premium budget. If the signature changes, `findMethodExactIfExists` returns null and the hook degrades automatically (no hook installed).

## Known Boundaries

- The base split has no `.so`, so the hook runtime cannot be installed/verified standalone on a device or emulator. Static target signature checks and APK validation were completed.
- The hook candidates are currently `j74` (Play 13.4.6) and `l74` (website 13.4.6). Other Telegram versions are untested; obfuscation usually changes between releases, so a new version may stay passive until a new candidate is added.
- The native `DownloadRequestBudget` conclusion comes from upstream C++ source and the Java interface correspondence. If the real device's 13.4.6 native library differs, the hooks still remove the Java-layer limit through the Java fields (in the worst case, small files on Tier 1 fall back to the original free budget).
- Server-side per-account / per-DC throttling is outside what a client Hook can change.

# Telegram v13.4.6 下载限速分析记录

[English](ANALYSIS.md) | [简体中文](ANALYSIS.zh-CN.md)

本文记录用 REA（JADX provider）定位 Telegram 客户端下载限速的步骤、结论与证据，供后续版本重定位参考。

## 样本

| 项 | 值 |
| --- | --- |
| 文件 | `Telegram - v13.4.6.apk` |
| SHA-256 | `7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca` |
| 包名 | `org.telegram.messenger` |
| versionName / versionCode | `13.4.6` / `74211` |
| minSdk / targetSdk | 32 / 36 |
| 形态 | Android App Bundle base split（`requiredSplitTypes=base__abi,base__density`），dexs 完整，无 ABI/density split 与 `.so` |

### 支持的构建

两个官方 Telegram 13.4.6 构建的 `FileLoadOperation` 字段/方法布局相同，但 R8 对类名的混淆不同：

| 构建 | 包名 | versionCode | `FileLoadOperation` 类 | 样本 SHA-256 |
| --- | --- | --- | --- | --- |
| Play | `org.telegram.messenger` | 74211 | `j74`（`Lj74;`） | `7c2e315dd71ca44bd17e32badb36fd21ae3d14d8e531c6c9e716b74e257dcdca` |
| 官网 | `org.telegram.messenger.web` | 74219 | `l74`（`Ll74;`） | `aea96bd8cbd9149009215cace1f98665e52b7d46967ca2e1a29e57967a241520` |

官网 APK 来自 `https://telegram.org/dl/android/apk`，是包含原生库的完整 APK；上面的 Play 样本是 base split。官网构建中 `j74` 是一个无关的两字段类，`TL_upload_getFile` 的引用位于 `l74`。`TelegramHook.kt` 会依次尝试两个候选类并在运行时校验字段/方法布局，因此不再硬锁 `versionName`/`versionCode`。

## 复现环境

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

另外用 JADX CLI 全量反编译（`jadx -d .rea/jadx-src --no-res --show-bad-code ...`，266 个方法反编译失败但不影响目标类）和 `apktool d -s` 解码资源，用于按字符串/调用点交叉定位。

## 定位过程

1. 类名已混淆，直接搜 `FileLoadOperation` / `FileLoader` 无结果。上游源码显示普通文件下载使用 `TLRPC.TL_upload_getFile` 发起 `upload.getFile`。
2. 在 DEX 中该 TL 类的 constructor 为 `-1101843010`（`0xbe5335be`），反编译源码里搜索 `TL_upload_getFile` 只命中 `org/telegram/tgnet/TLRPC.java`、`ConnectionsManager.java` 与 `defpackage/j74.java`。
3. `defpackage/j74.java`（实际 DEX 类名 `j74`，默认包）包含 `downloadChunkSizeBig` 对应字段、`updateParams()` 对应逻辑、`TL_upload_getCdnFile` / `TL_upload_getWebFile` 分支、文件分片写入与 delegate 回调，确认它就是 `FileLoadOperation`。
4. 搜索 512 KB 常量与 2 MiB / 16 MiB 常量，定位 `updateParams` 的 `r()` 与 `updateDownloadByteBudget` 的 `q()`。

## 关键代码（JADX 输出节选）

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

对应关系：`n=downloadChunkSizeBig`、`o=maxDownloadRequests`、`p=maxDownloadRequestsBig`、`q=maxCdnParts`。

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

`a6c.h(R).p()` 反编译为：

```java
public final boolean p() {
    TLRPC.User user = this.c;
    if (user == null) return false;
    return user.premium;
}
```

### `j74.p(int)` → `startDownloadRequest(int)`

```java
// 连接池宽度 g 是 2 的幂，按请求计数取模选择连接
i6 = ((r0.l0 & (r0.g - 1)) << 16) | 2;

if (r0.f) {                 // useDownloadByteBudget
    i12 = 262144 | i7;      // RequestFlagDownloadByteBudget
    if (j8 < 20480) i7 |= 393216; // 再加 RequestFlagSmallDownload(131072)
    else i7 = i12;
}
```

`ConnectionsManager.java` 里：

```java
public static final int DownloadConnectionsCount = 8;
public static final int RequestFlagSmallDownload = 131072;
public static final int RequestFlagDownloadByteBudget = 262144;
// native_sendRequest(..., downloadSize)
if ((i & 262144) == 0 || (i3 & 65535) != 2) i5 = 0;
else if (tLObject instanceof TLRPC.TL_upload_getFile)
    i5 = ((TLRPC.TL_upload_getFile) tLObject).limit;
```

`ConnectionsManager.init(...)` 的签名（REA）：`(III` + 9 个 `String` + `IJZZ)V`，第 15 个参数 `boolean z` 是 `userPremium`，方法尾部的 `native_init(..., z, z2, ...)` 将其传给原生 `tgnet`。上游 C++ 中 `currentUserPremium` 影响 `DownloadRequestBudget`（免费 2 MiB / Premium 16 MiB）与计数上限（免费 32 / Premium 64，按 DC）。

## 与上游源码的对应（用于语义核对）

本次同时拉取了 `DrKLO/Telegram` master 的以下文件作语义对照（实际 Hook 仅依赖 APK 的混淆类名与字段）：

- `TMessagesProj/src/main/java/org/telegram/messenger/FileLoadOperation.java`
- `TMessagesProj/src/main/java/org/telegram/tgnet/ConnectionsManager.java`
- `TMessagesProj/jni/tgnet/ConnectionsManager.cpp`、`DownloadRequestBudget.h`、`Defines.h`

关键常量：

- `FileLoadOperation.updateDownloadByteBudget()`：`downloadConnectionsCount = premium ? 8 : 2; byteBudget = (premium ? 16 : 2) * 1024 * 1024;`
- C++ `Defines.h`：`DOWNLOAD_CONNECTIONS_COUNT 8`、`MAX_DOWNLOAD_REQUESTS 16 * 2`、`MAX_DOWNLOAD_REQUESTS_PREMIUM 32 * 2`
- C++ `DownloadRequestBudget`：`limit = (premium ? 16u : 2u) * 1024 * 1024`

（这一版本的 APK 提供的是 base split，没有 `.so`；原生层结论来自同版本 Java 接口与上游源码对应关系，属于推断而非在该 APK 内直接观察。）

## Evidence ID

| 操作 | Evidence（summary / view） | 完整结果 |
| --- | --- | --- |
| `inspect_android_package` 摘要 | `ev_417fdc7b067a038017050af7dc8173fddd1dec145ba45baf1de7487ad59f90f8` | `ev_9dd13da07b2465818952757eb93f19ca8deca1c123ebec41604e70a56051691d` |
| `inspect_android_class defpackage.j74` | `ev_5060cb61a74cc0126ffda11c49204cac35f83ff51e8900933cdd3f58dc2abb0d` | `ev_c9bab7807d7ef73591992a03d17fb7e1ebe69443b94c609348b85a9e5b697b63` |
| `inspect_android_method defpackage.j74 q` | `ev_114350a8e9fbff84dea20d65cc38f0b63113dd48ddb4de5dc9ec07e0513cdb3d` | `ev_7865d031e67f341077c029083c5fc00c7279a05859911362f7346a7e0ba36b54` |
| `inspect_android_method defpackage.j74 r` | `ev_3e0ce6afa2ed8cc3c92d753c8f080e53395b0a87a188422b6734e0d08d770202` | `ev_0ac8873234e0490e32df4ea110ed7d66cffb3f8452569706ac4dd1eb97b34010` |
| `inspect_android_method ConnectionsManager init` | `ev_af6ca5e5d9549e8e27eb8d061b718968d0d297591713cde04802564f24e053f6` | `ev_fc1b119f947ce6af6d362c2a981454428b803287630eaf3473d2f69f456af770` |

本地保留了 `.rea/` 下的完整 Evidence 包（`pkg-summary.json`、`j74-class.json`、`j74-q.json`、`j74-r-summary.json`、`init-summary.json`）、jadx 反编译目录和 apktool 解码结果。

## 版本适配提示

1. 先用 `rea search-android-classes` / `grep TL_upload_getFile` 找 `upload.getFile` 请求构造点，定位新的 `FileLoadOperation` 等价类。
2. 找 `UserConfig.isPremium()`（原 `a6c.h(account).p()`）的两个分支：`2 / 2 << 20` 与 `8 / 16 << 20`，即可定位 `updateDownloadByteBudget`。
3. 对应字段通常为：`useDownloadByteBudget`（boolean）、`downloadConnectionsCount`（byte）、`currentMaxDownloadRequests`（int）、`currentDownloadChunkSize`（int）、`downloadChunkSizeBig`（int）、`maxDownloadRequests/Big`（byte）。
4. 改 `app/src/main/java/dev/jgckm/telegramboost/TelegramHook.kt` 的候选类列表与字段/方法名后，用 `rea inspect-android-method` 确认签名，再重新构建。运行时校验基于布局；未知布局会保持被动。
5. `ConnectionsManager.init` 的 `userPremium` 仍在原位时，可继续强制原生调度器使用 Premium 预算；若签名变化，用 `findMethodExactIfExists` 校验失败即自动降级（不装 Hook）。

## 已知边界

- 该 base split 没有 `.so`，无法单独在设备/模拟器安装验证 Hook 运行期；模块的静态目标签名检查与 APK 校验已完成。
- 当前 Hook 候选类为 `j74`（Play 13.4.6）与 `l74`（官网 13.4.6）。其他 Telegram 版本未经测试；混淆通常会在版本间变化，因此新版本在加入新候选类之前可能保持被动。
- 原生 `DownloadRequestBudget` 结论来自上游 C++ 源码与 Java 接口对应；如果实际设备上的 13.4.6 原生库与上游不同，Hook 仍会通过 Java 字段解除 Java 层限制（最坏情况 Tier 1 的小文件退化为原免费预算）。
- 服务端对账号/DC 的限速不在客户端 Hook 能改变的范围。

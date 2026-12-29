# 免责声明 / Disclaimer

最后更新：2026-12-29

## 中文

### 1. 项目性质

**TelegramBoost（TG 下载加速）** 是一个个人开源研究项目，用于学习 Android 逆向、LSPosed/Xposed 模块开发和网络传输行为。本项目采用 GPL-3.0-or-later 许可。

本项目与 Telegram、Telegram FZ-LLC、Telegram Messenger Inc.、LSPosed、小米 / HyperOS、Miuix 及其关联方**没有任何隶属、合作、赞助或官方认可关系**。 “Telegram”名称、商标、客户端、服务及用户内容归其各自权利人所有。

### 2. 使用目的与合规义务

本项目仅供学习、研究和在**自己拥有或获授权控制的设备**上调试使用。使用者应自行确认其行为符合所在地区的法律法规、Telegram 服务条款、应用商店政策及设备厂商政策。

作者不授权也不鼓励将本项目用于：

- 未经授权的设备、账号或网络；
- 商业性分发、转售或虚假宣传；
- 攻击、入侵、绕过服务端访问控制或其它违法用途；
- 侵害他人权益、隐私或知识产权。

因使用、修改或分发本项目产生的一切合规与法律风险，由使用者自行承担。

### 3. 无担保

本项目按 **“现状”（AS IS）** 提供，不附带任何明示或默示的担保，包括但不限于适销性、特定用途适用性、不侵权、无错误、持续可用或安全性担保。

具体而言，作者不保证：

- 下载速度一定提升；实际速度受账号类型、Telegram 服务端策略、网络出口、地区和运营商影响；
- 与所有 Telegram 版本、Android 版本、ROM、LSPosed/Xposed 版本兼容；
- 在 Telegram 升级后仍然可用（混淆类名、字段或原生逻辑可能变化）；
- 不会触发 `FLOOD_WAIT`、下载失败、账号限制、发热、额外耗电或数据异常。

### 4. 责任限制

在适用法律允许的最大范围内，作者、贡献者和维护者不对因使用或无法使用本项目而产生的任何直接、间接、附带、特殊、惩罚性或后果性损害承担责任，包括但不限于账号限制或封禁、数据丢失、设备损坏、利润损失、业务中断或第三方索赔。使用本项目的风险由使用者自行承担。

### 5. 数据与隐私

模块本身不收集、上传、出售或共享个人数据；挡位设置仅保存在模块的本地 `SharedPreferences` 中。Telegram 客户端自身的数据处理行为适用 Telegram 的隐私政策，与本项目无关。

### 6. 二进制与分发

本项目以 **GNU General Public License v3.0 or later** 发布，全文见 [LICENSE](LICENSE)。分发 APK、修改版或衍生作品时，必须遵守 GPLv3 关于源代码提供、版权及许可声明保留等义务。

请仅从可信来源获取 APK，并核对 SHA-256；不要从不可信渠道安装修改版。

### 7. 第三方组件

本项目使用或依赖的第三方组件归其各自作者所有，并按各自许可使用，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。其中 Apache-2.0 许可全文见 [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt)。

### 8. 其他

本免责声明不构成法律意见。若任何条款被认定为无效或不可执行，其余条款仍应有效。如本免责声明与适用法律冲突，以适用法律为准。

## English (Summary)

**TelegramBoost** is a personal open-source research project for learning Android reverse engineering, LSPosed/Xposed module development, and network transfer behavior. It is licensed under the GNU General Public License v3.0 or later (see [LICENSE](LICENSE)).

This project is **not affiliated with, endorsed by, or sponsored by** Telegram, Telegram FZ-LLC, Telegram Messenger Inc., LSPosed, Xiaomi/HyperOS, Miuix, or their affiliates. “Telegram” and related names, trademarks, clients, services, and user content belong to their respective owners.

The software is provided **“AS IS”**, without warranty of any kind, express or implied. Use it only on devices you own or are authorized to control, and ensure your use complies with applicable laws, Telegram's Terms of Service, app store policies, and device vendor policies. The authors do not guarantee any speed improvement, compatibility, stability, or account safety. To the maximum extent permitted by law, the authors and contributors are not liable for any direct, indirect, incidental, special, punitive, or consequential damages, including account restrictions or bans, data loss, device damage, or third-party claims.

The module itself does not collect or upload personal data; the selected tier is stored locally in the module's `SharedPreferences`. The Telegram client's own data processing is governed by Telegram's privacy policy.

When distributing APK builds or modified versions, you must comply with GPLv3, including providing the corresponding source code and preserving copyright and license notices. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for third-party components.

This disclaimer is not legal advice. If any provision is held invalid or unenforceable, the remaining provisions remain in effect.

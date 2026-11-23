# Nekobox-Next

[![API](https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat)](https://developer.android.com/about/versions/nougat)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-orange.svg)](https://www.gnu.org/licenses/gpl-3.0)

基于 [NekoBox for Android](https://github.com/MatsuriDayo/NekoBoxForAndroid) 的三内核 Android 代理客户端，支持 Android 7.0 及以上，采用 Liquid Glass 液体玻璃与弹性果冻动效界面设计。

- sing-box v1.14.4 提供 VPN TUN、DNS、路由和原生协议出站。[上游版本](https://github.com/SagerNet/sing-box/releases/tag/v1.14.4)
- Xray-core v26.11.9 提供 XHTTP、mKCP、VLESS 加密及 Xray 格式出站。[上游版本](https://github.com/XTLS/Xray-core/releases/tag/v26.11.9)
- Mihomo (Clash.Meta) v1.19.34 提供 TrustTunnel、Sudoku、ShadowQUIC、MASQUE、Snell 及原生 Mieru 出站。[上游版本](https://github.com/MetaCubeX/mihomo/releases/tag/v1.19.34)
- Yacd-meta 已更新至最新 `gh-pages`（v0.8.0 / 2026-11-22）。

Xray 专用传输自动使用 Xray。VLESS、VMess、Trojan、Shadowsocks、SOCKS 和 Hysteria 2 链接也可在查询参数中加上 `core=xray` 来选择 Xray。

## 协议设置

- **TUIC v5** 的编辑页支持 UDP 转发模式、0-RTT、心跳、数据包大小、路径 MTU 探测、TLS 公钥指纹和 TCP/UDP 选择。支持 URI、Clash/Mihomo YAML 和常用 sing-box 出站 JSON 的节点导入。
- **Hysteria 2** 支持多端口 URI、跳端口间隔、Salamander、Gecko、ECH 和 BBR 模式。原生出站支持分享链接导入、导出和手动填写叶证书指纹 `pinSHA256`。常规 TLS 证书校验仍按原有设置执行，SPKI 公钥指纹可单独配置。
- **WireGuard** 的编辑页支持 AllowedIPs、预共享密钥、保活间隔和本地监听端口。支持 wg-quick 配置和 Clash/Mihomo 节点。
- **Xray** 的手动添加页可编辑 VLESS、VMess 和 Trojan 的 XHTTP、mKCP、WebSocket、gRPC、HTTPUpgrade、TLS 和 REALITY 设置。Mihomo 的 VLESS XHTTP 节点可以直接导入并编辑。
- **Mihomo (Meta) 新协议** 支持 **TrustTunnel**（HTTP/2 & HTTP/3 QUIC）、**Sudoku**（含短链接与 HTTP 伪装）、**ShadowQUIC**、**MASQUE**（Cloudflare WARP / HTTP/3）和 **Snell**（v1–v6）的分享链接导入、Clash/Mihomo YAML 导入、手动编辑、保存、重新分享与原生内核直连。
- **Mieru** 已通过内置 Mihomo 内核原生支持（免外置插件），并支持 `mieru://` 分享链接导入导出和 Clash/Mihomo YAML 导入。

## 构建 / Build

构建工具为 Go 1.27.4、JDK 17、Android SDK 35、Build Tools 35.0.1 和 NDK r28b。设置 `ANDROID_HOME`，如有需要可通过 `ANDROID_NDK_HOME` 指定 NDK。

```sh
./run lib core
./run init action gradle
./gradlew :app:assembleOssDebug
```

原生库默认构建 arm64-v8a、armeabi-v7a、x86_64 和 x86。可在构建原生库时设置 `ANDROID_CORE_TARGET=android/arm64` 来单独编译 arm64。

## 上游下载 / Upstream Downloads

[![GitHub All Releases](https://img.shields.io/github/downloads/Matsuridayo/NekoBoxForAndroid/total?label=downloads-total&logo=github&style=flat-square)](https://github.com/Matsuridayo/NekoBoxForAndroid/releases)

[GitHub Releases 下载](https://github.com/Matsuridayo/NekoBoxForAndroid/releases)

**Google Play 版本自 2024 年 5 月起已被第三方控制，为非开源版本，请不要下载。**

**The Google Play version has been controlled by a third party since May 2024 and is a non-open
source version. Please do not download it.**

## 更新日志 & Telegram 发布频道 / Changelog & Telegram Channel

https://t.me/Matsuridayo

## 项目主页 & 文档 / Homepage & Documents

https://matsuridayo.github.io

## 支持的代理协议 / Supported Proxy Protocols

* SOCKS (4/4a/5)
* HTTP(S)
* SSH
* Shadowsocks AEAD / 2022
* VMess
* Trojan
* VLESS
* AnyTLS
* ShadowTLS
* TUIC
* Hysteria 1/2
* WireGuard
* Trojan-Go (trojan-go-plugin)
* NaïveProxy (HTTPS / QUIC)
* Snell（v1–v6，内置 Mihomo）
* Mieru（内置 Mihomo，免插件）
* TrustTunnel（HTTP/2 & QUIC）
* Sudoku
* ShadowQUIC
* MASQUE（HTTP/3）

请到[这里](https://matsuridayo.github.io/nb4a-plugin/)下载插件以获得完整的代理支持.

Please visit [here](https://matsuridayo.github.io/nb4a-plugin/) to download plugins for full proxy
supports.

## 支持的订阅格式 / Supported Subscription Format

* 一些广泛使用的格式 (如 Shadowsocks, ClashMeta 和 v2rayN)
* sing-box 出站和 WireGuard endpoint
* Xray 出站 JSON

仅支持解析出站，即节点。分流规则等信息会被忽略。

* Some widely used formats (like Shadowsocks, ClashMeta and v2rayN)
* sing-box outbounds and WireGuard endpoints
* Xray outbound JSON

Only resolving outbound, i.e. nodes, is supported. Information such as diversion rules are ignored.

## 捐助 / Donate

<details>

如果这个项目对您有帮助, 可以通过捐赠的方式帮助我们维持这个项目.

捐赠满等额 50 USD 可以在「[捐赠榜](https://mtrdnt.pages.dev/donation_list)」显示头像, 如果您未被添加到这里,
欢迎联系我们补充.

Donations of 50 USD or more can display your avatar on
the [Donation List](https://mtrdnt.pages.dev/donation_list). If you are not added here, please
contact us to add it.

USDT TRC20

`TRhnA7SXE5Sap5gSG3ijxRmdYFiD4KRhPs`

XMR

`49bwESYQjoRL3xmvTcjZKHEKaiGywjLYVQJMUv79bXonGiyDCs8AzE3KiGW2ytTybBCpWJUvov8SjZZEGg66a4e59GXa6k5`

</details>

## Credits

Core

- [SagerNet/sing-box](https://github.com/SagerNet/sing-box)
- [XTLS/Xray-core](https://github.com/XTLS/Xray-core)
- [XTLS/libXray](https://github.com/XTLS/libXray) share-link conversion
- [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo)

Android GUI:

- [shadowsocks/shadowsocks-android](https://github.com/shadowsocks/shadowsocks-android)
- [SagerNet/SagerNet](https://github.com/SagerNet/SagerNet)

Web Dashboard:

- [Yacd-meta](https://github.com/MetaCubeX/Yacd-meta)

# Nekobox-Next

[![API](https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat)](https://developer.android.com/about/versions/nougat)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-orange.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![GitHub Releases](https://img.shields.io/github/v/release/shixiaoheia/Nekobox-Next?label=Release&style=flat)](https://github.com/shixiaoheia/Nekobox-Next/releases)

**Nekobox-Next** 是基于原版 [NekoBox for Android](https://github.com/MatsuriDayo/NekoBoxForAndroid) 深度演进的**三内核 Android 代理客户端**（支持 Android 7.0+ / API 24–35）。本项目在保留原版轻量高效与旧配置向下兼容的基础上，集成了最新稳定版 **sing-box + Xray-core + Mihomo (Clash.Meta)** 三核架构、全新 **MetaCubeXD** 面板、近乎全覆盖的主流与前沿代理协议，并打造了 **Apple Liquid Glass 3.0 液态玻璃视觉与弹性果冻交互系统**。

> **下载地址**：前往本仓库 [GitHub Releases](https://github.com/shixiaoheia/Nekobox-Next/releases) 下载对应设备架构的 APK（推荐绝大多数现代安卓手机选择 `arm64-v8a`）。

---

## 本项目一共改动了什么 & 各有什么作用

### 1. 三内核最新稳定版融合与向下兼容
| 组件 | 当前版本 | 作用说明 |
|---|---|---|
| **sing-box** | `v1.14.4` ([上游](https://github.com/SagerNet/sing-box/releases/tag/v1.14.4)) | 负责 VPN TUN 接管、分流路由、FakeDNS / DNS 路由与各类原生高性能协议出站；内置增强版 `boxconfig.Normalize` **新老版本全兼容引擎**，自动无缝迁移 sing-box 1.8–1.13 历史配置与节点（DNS `strategy`/地址过滤/旧 `type: "legacy"`、`geosite`/`geoip`、`dns` 出站、`direct` 覆写、旧入站字段与出站 `domain_strategy`），同时原样放行 sing-box 1.14+ 现代配置。 |
| **Xray-core** | `v26.11.9` ([上游](https://github.com/XTLS/Xray-core/releases/tag/v26.11.9)) | 通过 `xraybridge` 原生承接 **XHTTP、mKCP、VLESS Encryption、FinalMask、REALITY ML-DSA-65** 等 Xray 专属传输与加密能力；VLESS / VMess / Trojan / SS / SOCKS / Hysteria 2 亦可通过链接参数 `core=xray` 按需指定 Xray 执行。 |
| **Mihomo (Clash.Meta)** | `v1.19.34` ([上游](https://github.com/MetaCubeX/mihomo/releases/tag/v1.19.34)) | 通过 `mihomobridge` 原生承接 **AmneziaWG、ShadowsocksR、TrustTunnel、Sudoku、ShadowQUIC、MASQUE、Snell、原生 Mieru** 以及 Clash 生态扩展协议，无需安装额外外置插件。 |
| **MetaCubeXD Web 面板** | `v1.276.0` ([上游](https://github.com/MetaCubeX/metacubexd/releases/tag/v1.276.0)) | 取代旧版 Yacd，提供更现代、适配手机端触控的实时连接监控、分流观测与节点切换面板；升级时自动清理旧缓存目录。 |

### 2. 全面协议补齐与参数增强
为了让用户导入市面绝大部分订阅和分享链接都能「即导即用、可编辑、可重新分享」，本项目补齐并强化了以下协议支持：

- **AmneziaWG（Mihomo 原生）**：支持 Clash YAML `amnezia-wg-option`、标准 `.conf` 文件导入（完整识别 `Jc`/`Jmin`/`Jmax`/`S1`–`S4`/`H1`–`H4`/`I1`–`I5`/`J1`–`J3`/`Itime`）、`amneziawg://` / `awg://` 分享链接互转与表单原地编辑（保留未暴露的高级字段）；普通 WireGuard 仍走 sing-box 原生端点，互不干扰。
- **ShadowsocksR (`ssr://`)（Mihomo 原生）**：支持标准 Base64URL 分享链接导入导出（兼容 IPv6 地址）、手动表单编辑与 Clash 订阅导入，方便兼容老机场与历史节点。
- **TrustTunnel / Sudoku / ShadowQUIC / MASQUE / Snell（Mihomo 原生）**：均支持分享链接导入、Clash/Mihomo YAML 订阅导入、独立表单手动编辑、保存校验、重新分享与原生直连。
- **Mieru（Mihomo 原生免插件）**：直接由内置 Mihomo 核心驱动，不再依赖第三方外置插件，支持 `mieru://` / `mierus://` 分享链接与 Clash YAML 导入。
- **Hysteria 2 完整增强**：支持多端口跳变、Salamander / Gecko 混淆、ECH、BBR 模式，完整保留并验证叶证书指纹 **`pinSHA256`** 的分享链接导入、手动输入编辑、重新分享与真实 TLS 握手校验。
- **TUIC v5 & WireGuard & Xray 增强**：TUIC v5 支持 UDP 转发模式、0-RTT、心跳、路径 MTU 探测与 SPKI 指纹；WireGuard 支持 `AllowedIPs`、预共享密钥、保活间隔、保留字节与本地监听端口；Xray 支持 VLESS/VMess/Trojan 的 XHTTP、mKCP、REALITY 完整可视化编辑。
- **Clash 扩展协议**：补齐 `ssh`、`tailscale`、`zerotier`、`easytier`、`openvpn`、`gost-relay` 等 Clash/Mihomo 节点导入与内核放行。

### 3. Liquid Glass 3.0 液态玻璃界面、交互动效与全新图标
针对原版界面生硬、浅色模式无框、顶部双色割裂与部分页面风格不统一的问题，进行了全栈视觉与动效重构：

- **无边界沉浸式顶栏与三层双倒角液态玻璃框**：移除沉重的纯色大额头，采用透明状态栏/导航栏 + 悬浮磨砂胶囊顶栏与底部状态栏；所有卡片采用「外层玻璃描边 + 内层白色高光倒角 + 顶部流光折射」三层结构，浅色与深色模式下均有清晰立体的边框轮廓。
- **点击居中果冻弹出与弹性交互**：所有弹窗从用户实际点击坐标径向弹性展开，伴随对角玻璃扫光与内容错峰上浮；点击卡片、按钮、标签页与开关具备 3D 微倾、触点柔光与体积守恒果冻回弹。
- **全量左侧玻璃图标徽章 + 独立弹簧动效**：为设置页 40+ 项全部补齐语义图标，彻底消除左侧空白缺口；每个左侧图标自动包裹为苹果风磨砂方圆玻璃徽章，点击、切换开关或滚动入场时图标独立触发 Q 弹压缩与微摇摆动效。
- **独立二级滚动菜单与半高胶囊滚动条**：菜单一级层保持紧凑克制，仅二级子菜单（如手动添加协议列表、排序、分享等）独立启用弹性滚动、渐变边缘与顶部返回栏；列表滚动条高度与宽度减半，越界回弹更柔和克制。
- **全新重绘桌面图标与通知栏状态图标**：
  - 桌面图标致敬原版纸箱猫娘形象，重绘为 Apple 液态玻璃风格（半透明琥珀玻璃盒 + 冰蓝流光底色），完整覆盖 `mdpi`–`xxxhdpi` 全部密度。
  - 状态栏与快捷磁贴通知图标（`ic_service_active`）重绘为 24dp 极简锐利单色「盒中猫」轮廓，开启代理后状态栏清晰美观。
- **全页面统一美化与去冗余**：重构「关于」页、「选择应用 / 分应用代理」（改用液态玻璃胶囊搜索栏与实时已选数量提示）、「备份与恢复」、「STUN 测速」、「规则集管理」与「日志查看器」，并移除原版推广链接、第三方文档横幅及无关外链。

### 4. 新增面向日常体验的实用设置项
在「设置」中新增了**「界面与动效」**分类与实用工具项（所有开关均实时联动底层逻辑）：

- **液态果冻动效强度**（关闭 / 柔和 / 标准 / 灵动 Q 弹）：按个人偏好实时调节弹性幅度，关闭后即刻切换为极速无动画模式。
- **弹窗背景毛玻璃模糊**（Android 12+）：动态控制弹窗后方实时高斯模糊效果，兼顾美感与低功耗需求。
- **主题环境流光底色**：自由切换柔和主题色光晕底色或极简纯净磨砂底色。
- **列表弹性滚动动效** & **灵动触感微震反馈**：可独立开关列表果冻滚动与轻触微震。
- **批量测速并发线程数快捷选择**（`1 / 3 / 5 / 8 / 12 / 16`）：一键调整节点批量测速并发度，与测速 URL 弹窗内设置双向同步。
- **MetaCubeXD 面板地址**：开启 Clash API 后可直接自定义本地或远程面板地址（留空自动还原默认 `http://127.0.0.1:9090/ui`）。

### 5. 全兼容模式、默认开启 IPv6、Meta 智能分流与怀旧界面
- **新老版本全兼容引擎（v1.5.0）**：彻底修复 sing-box v1.14 现代 DNS 模式（`query_type`）与旧版 DNS 规则 `strategy` 冲突导致域名节点/分流规则启动报错的问题；自动无感迁移旧版 sing-box 1.8–1.13 自定义配置中的 `geosite`/`geoip` 规则、旧版 DNS 服务器与地址过滤规则、`dns` 出站、`direct` 目标覆写、旧入站字段及出站 `domain_strategy`，同时原生兼容 sing-box 1.14 现代写法；同步修复 VLESS 历史 `flow="none"` / `-udp443`、VMess `chacha20-ietf-poly1305`、Clash 多行 HTTP Host、原始 Base64 ECH 配置与 IPv6 WireGuard/Hysteria 端点导入兼容。
- **默认开启 IPv6（可按需关闭）**：新安装默认启用 `IPv6（启用）` 双栈路由与 IPv6 FakeDNS（`fc00::/18`），服务器域名解析自动跟随 IPv6 策略；如需关闭、优先 IPv6 或仅使用 IPv6，可随时在「设置 → 路由设置 → IPv6」中自行切换。
- **默认 Meta 核心自动分流 + 本地 DNS 分流**：新安装默认启用「Meta 自动分流」（内置 [MetaCubeX 官方 MRS 规则](https://github.com/MetaCubeX/meta-rules-dat/tree/13c258bce343dfc81d5600e535a59588386ef4b9)），通过新增的 `mihomo-dns` 传输层让局域网与中国大陆域名走本地 `dns-direct`（确保国内直连命中本地最优 CDN），海外域名走远端 DNS / FakeDNS；未命中域名列表但解析为中国大陆 IP 的流量仍会回落匹配 `GEOIP,cn` 直连。连接 VPN 后每 24 小时通过当前节点增量检查规则版本，版本未变化时自动记录检查时间戳并避免重复触发 GitHub API 限流。
- **分应用代理与 Meta 分流**。在「设置 → 路由设置 → 分应用代理 · VPN 应用范围」选择「全部应用」「仅选中」或「绕过选中」。新安装默认让全部应用进入 VPN，升级会保留原有名单和方向。「仅选中」和「绕过选中」分别保存名单，可手动勾选或自动选择应用。进入 VPN 的流量先匹配自定义规则，再由已开启的 Meta 按目的地址分流。绕过 VPN 的应用直接使用系统网络。
- **1:1 还原原版 NekoBox 怀旧界面**：在「设置 → 界面与动效 → 怀旧界面」可一键切换回原版 NekoBox 的实色顶栏、同色主标签栏、纯白/深灰实色卡片、底部深色状态栏白字与经典 Material 控件与弹窗，完整兼容浅色/深色/纯黑及黄色等所有主题色。
- **内核更新检查 & 性能优化**：支持在「设置 → 内核更新」对照 sing-box / Xray / Mihomo 已安装版本、上游最新版本与本仓库正式版（代理连接时自动经本地代理拉取并支持直连回退）；流量统计采用批量二进制 `QueryTrafficStats` 接口降低 JNI 开销，Xray 内核仅在首个需要它的连接发起时按需懒加载。

### 6. 稳定性与关键 Bug 修复
- **关于页检查更新优化**：修复仓库仅有预发布版本时点击「检查正式版更新」弹出原始 `HTTP 404` JSON 错误的问题，改为友好提示并支持一键跳转检查预览版更新；修复预览版版本号比对逻辑。
- **资源解压与安全加固**：修复 `libcore` 的 `Unzip` 在压缩包不含显式目录项时解压失败及 Zip-Slip 风险，补齐 `Unxz` 文件句柄释放，升级面板自动清理旧版 `Yacd-*` 目录。
- **界面与交互 Bug 修复**：修复 Android 12+ 配置页及其他列表在上下滑动触底/触顶后因自定义 `EdgeEffect` 拉伸距离未归零导致后续点击节点失灵的严重问题（新旧界面均彻底修复）；修复怀旧界面顶部 `SearchView` 搜索图标及输入文字发黑的问题（统一跟随 `?actionBarTheme` 并自动适配白字/黑字主题对比度）；同时修复怀旧模式下 13 个页面卡片背景透明、主标签栏和底部状态栏配色偏离原版、设置页列表果冻滚动丢失、路由规则跨行拖拽错乱、`MTUPreference` 空输入崩溃、STUN 测速异常遮罩不消失等问题。

---

## 支持的代理协议与订阅格式

- **代理协议**：`SOCKS (4/4a/5)`、`HTTP(S)`、`Shadowsocks (AEAD / 2022)`、`ShadowsocksR (ssr://)`、`VMess`、`VLESS (含 XHTTP / REALITY / Encryption)`、`Trojan`、`Trojan-Go`、`AnyTLS`、`ShadowTLS`、`TUIC v5`、`Hysteria 1/2 (含 pinSHA256)`、`WireGuard`、`AmneziaWG`、`SSH`、`NaïveProxy`、`Snell (v1–v6)`、`Mieru (原生免插件)`、`TrustTunnel (H2 / QUIC)`、`Sudoku`、`ShadowQUIC`、`MASQUE (HTTP/3)`，以及 Clash YAML 扩展的 `Tailscale`、`ZeroTier`、`EasyTier`、`OpenVPN`、`GOST Relay`。
- **订阅与导入格式**：标准分享链接（含 Base64 订阅）、Clash / Mihomo YAML、sing-box 出站 JSON、Xray 出站 JSON、WireGuard / AmneziaWG `.conf` 配置文件。

---

## 构建说明 / Build

### GitHub 发布构建

GitHub 发布变体使用历史安装包名 `moe.nb4a.debug`、固定证书和关闭调试的构建类型（支持从旧版直接覆盖升级）。版本号来自 `nb4a.properties`。构建时通过 `NEKOBOX_SIGNING_STORE`、`NEKOBOX_SIGNING_STORE_PASSWORD`、`NEKOBOX_SIGNING_KEY_ALIAS`、`NEKOBOX_SIGNING_KEY_PASSWORD` 指定签名文件与凭据，再运行 `:app:assembleOssDistribution`。GitHub Actions 读取 `APK_SIGNING_STORE_BASE64` 和对应的三个签名凭据 secrets。

发布脚本 `buildScript/verify_github_apks.py` 自动核验四个 ABI、签名、包名、非调试标记与递增的 `versionCode`，并生成包含 APK SHA-256 的 `release-manifest.json`。

构建环境：Go 1.27.4、JDK 17、Android SDK 35、Build Tools 35.0.1、NDK r28b。配置好 `ANDROID_HOME` 与 `ANDROID_NDK_HOME` 后：

```sh
# 1. 编译四架构 Go 内核库 (app/libs/libcore.aar)
cd libcore && ./build.sh && cd ..

# 2. 运行 Android 单元测试
./gradlew :app:testOssDebugUnitTest

# 3. 打包四架构调试 APK (arm64-v8a / armeabi-v7a / x86_64 / x86)
./gradlew :app:assembleOssDebug
```

编译单架构核心时可设置环境变量 `ANDROID_CORE_TARGET=android/arm64`。

---

## 致谢 / Acknowledgements & Credits

本项目基于众多优秀的开源项目二次开发与整合，在此向所有原作者及开源社区贡献者致以最诚挚的感谢！没有他们的杰出基础工作，就没有 Nekobox-Next：

- **原版项目与原作者**：
  - 特别感谢 **[MatsuriDayo / NekoBoxForAndroid](https://github.com/MatsuriDayo/NekoBoxForAndroid)** 原作者及全体维护者 —— 本项目在原版 NekoBox for Android 的架构与代码基线上持续演进，全新液态玻璃桌面图标亦致敬并重绘自原版经典的纸箱猫娘形象。
- **Android 客户端基础框架**：
  - [SagerNet / SagerNet](https://github.com/SagerNet/SagerNet)
  - [shadowsocks / shadowsocks-android](https://github.com/shadowsocks/shadowsocks-android)
- **代理核心引擎**：
  - [SagerNet / sing-box](https://github.com/SagerNet/sing-box)
  - [XTLS / Xray-core](https://github.com/XTLS/Xray-core) & [XTLS / libXray](https://github.com/XTLS/libXray)
  - [MetaCubeX / mihomo](https://github.com/MetaCubeX/mihomo)
- **Web 管理面板**：
  - [MetaCubeX / metacubexd](https://github.com/MetaCubeX/metacubexd)（以及早期内置的 [MetaCubeX / Yacd-meta](https://github.com/MetaCubeX/Yacd-meta)）

本项目继续遵循 **GNU General Public License v3.0 (GPL-3.0)** 开源协议。

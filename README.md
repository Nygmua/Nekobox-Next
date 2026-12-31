# 🐱 Nekobox-Next

> **纯自用,随缘更新，本人啥也不懂，靠 Vibe Coding 同步最新上游代码。**

> [!IMPORTANT]
> **这是 [Nygmua/Nekobox-Next](https://github.com/Nygmua/Nekobox-Next) 独立维护的 Fork。** 下载与应用内更新已切换至本仓库，不再依赖旧维护者的发布地址。
> 保留包名 `shixiaoheia.nekobox.next`，但正式签名已更换：**不能直接覆盖旧维护者签名的安装包**，请先备份配置、卸载旧版，再安装本 Fork 并导入。
> 下方历史版本记录中的旧证书和覆盖升级承诺仅适用于原发布渠道。新签名及 CI 配置见 [发布维护说明](docs/RELEASING.md)。

<p align="center">
  <strong>简体中文</strong> |
  <a href="README.zh-TW.md">繁體中文</a> |
  <a href="README.en.md">English</a> |
  <a href="README.ru.md">Русский</a> |
  <a href="README.fa.md">فارسی</a>
</p>

[![API](https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat)](https://developer.android.com/about/versions/nougat)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-orange.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![GitHub Releases](https://img.shields.io/github/v/release/Nygmua/Nekobox-Next?label=Release&style=flat)](https://github.com/Nygmua/Nekobox-Next/releases)

> [!NOTE]
> **上游历史迁移通知（v1.6.0，不适用于当前 Fork）**
> 旧发布渠道曾从 `moe.nb4a.debug` 迁移至 `shixiaoheia.nekobox.next`。旧证书与覆盖更新说明见下方历史 Changelog；当前 Fork 使用新的签名，迁移请遵循本文顶部说明及 [发布维护说明](docs/RELEASING.md)。

**Nekobox-Next** 是基于原版 [NekoBox for Android](https://github.com/MatsuriDayo/NekoBoxForAndroid) 深度演进的**三内核 Android 代理客户端**（支持 Android 7.0+ / API 24–35）。项目在保持原版轻量高效的基础上，整合固定版本的 **sing-box + Xray-core + Mihomo (Clash.Meta)** 三核架构与 **MetaCubeXD** 面板，提供 **🔄 旧版配置迁移**、**🌐 默认开启 IPv6（可按需关闭）**、**🧭 Meta 智能分流 + 独立分应用代理**，并支持 **✨ Liquid Glass 3.0 液态玻璃界面** 与 **🎨 1:1 原版怀旧界面** 自由切换。

> **`v1.6.0` 更新**：正式切换独立专属包名 **`shixiaoheia.nekobox.next`** 与全新正式发布签名证书（与原版正式版/测试版 100% 共存、修复桌面长按快捷方式），并新增**轻量启动自动静默检查更新**（每 24 小时前台静默检查一次、零后台轮询耗电、支持「忽略此版本」与设置开关）。

## 📦 下载与安装

- 🔗 **官方下载**：前往右侧 [GitHub Releases](https://github.com/Nygmua/Nekobox-Next/releases) 或直达 [最新版本 (Latest)](https://github.com/Nygmua/Nekobox-Next/releases/latest) 下载 APK。
- 📱 **架构选择**：
  - `arm64-v8a`：绝大多数现代安卓手机（⭐ **推荐**）
  - `armeabi-v7a`：较老的 32 位 ARM 设备
  - `x86_64` / `x86`：安卓模拟器、WSA 或 x86 平板
- ⬆️ **升级与签名**：从旧维护者版本迁移须先备份、卸载、安装后恢复。只有同包名、同签名且版本号递增的后续正式版才能覆盖更新。

---

## 📝 最近版本更新（Changelog）

### 🚀 `v2.0.0`

- **协议与内核更新**：Mihomo 固定至 Alpha `c37e1a33471f`（`v1.19.37-0.20261230162119-c37e1a33471f`），接入 **Tsubasa v2 Streams** 的分享链接、Clash YAML/JSON 导入与基础参数编辑。服务端须启用 `tsubasa-tun -streams`；arm64 APK 构建、安装与基础 URL Test 已通过；完整 VPN/UDP、切网及其他 ABI 尚未完成验证，详见 [适配记录](docs/CORE-UPGRADE.md)。
- **订阅兼容**：参考 Sub-Store 的 Clash 节点保留字段方式，补充单节点 JSON 和 `proxies` JSON 订阅导入，不引入 Sub-Store 服务端或复制其实现。
- **Android 配置适配**：跟随上游 Sudoku 配置变更，将编辑页填充选项改为 `padding-rate`，补充 v2 服务端公钥；高级配置保留原字段，v2 不降级导出为旧式分享链接。
- 本 Fork 版本升级至 `2.0.0`，下载与应用内更新源迁移至 `Nygmua/Nekobox-Next`。
- 使用新的私有正式签名；旧签名版本需先备份、卸载，再安装并导入，不支持直接覆盖升级。
- 新增推送 / PR 自动测试与调试 APK 构建，正式签名构建和发布保留手动触发。

### 🚀 `v1.6.0`（上游历史版本）

- 🏷️ **独立正式包名与专属正式发布签名证书（一次性彻底规范化）**：
  - 正式发布包名切换为 **`shixiaoheia.nekobox.next`**（彻底移除历史 `.debug` 后缀，关闭调试标记），本地调试版使用 `shixiaoheia.nekobox.next.debug`，与原版正式版及测试版均 100% 共存零冲突；
  - 启用全新 27 年有效期 RSA-4096 专属正式发布签名证书（`CN=Nekobox-Next, OU=Release, O=shixiaoheia, C=CN`，指纹 `ef071e82f27cc7ed1aa47dd3b3708ef5af5cb7bd917af88ef0a5d2c3d2719def`），正式告别默认 `debug.keystore`；
  - 修复正式版与调试版全部 4 项桌面长按快捷方式（`shortcuts.xml`）的 `targetPackage` 指向；更新 `verify_github_apks.py` 校验逻辑，严格核验 4 架构 ABI、新正式包名与新正式签名。
- 🔔 **新增启动时轻量静默自动检查更新（零后台耗电）**：
  - 在 **「设置 → 通用设置」** 新增默认开启的 **「自动检查更新」** 开关（完整适配 Liquid Glass 3.0 液态玻璃、1:1 怀旧双界面及 5 国语言）；
  - 仅在主界面进入前台约 2 秒后异步检查稳定版更新，两次请求严格间隔 **24 小时以上**（失败亦计入冷却且全程静默不打扰）；离开前台立即取消在途请求，**绝不新增任何后台轮询、定时闹钟或常驻服务**；
  - 发现新版本时直接复用内置更新控制器（实时进度条 + SHA-256 校验 + 权限引导 + 一键安装），并在自动弹窗提供 **「忽略此版本」**（不影响手动检查更新）；开关与忽略版本随设置备份，检查冷却时间戳仅保存在本机。

### 🚀 `v1.5.5`

- 🔋 **全链路无感省电调度架构 & 侧边栏新增「省电开关」（不限核、保千兆/两千兆满速）**：
  - 在左侧抽屉菜单 **「路由」下方、「设置」上方** 新增 **「省电开关」** 独立一级页面（完整适配 Liquid Glass 3.0 液态玻璃与 1:1 怀旧双界面），顶部展示总开关与实时状态胶囊，下方清晰分区管理 **4 项可控开关（默认全开）** 与 **4 项底层无感引擎优化**；
  - **4 项默认开启的省电核心开关**：
    1. **内核级省电协议栈（`Mixed` 默认）**：TCP 走 Linux 内核栈、UDP/QUIC 走 gVisor，既大幅降低高流量 CPU 拷贝与发热，又比纯用户态 `gVisor` 更易跑满千兆/两千兆宽带（支持一键切回 `gVisor`）；
    2. **按需进程识别（智能 `find_process`）**：仅在强制代理应用、包名、UID 或进程规则需要时查询系统进程归属，大幅削减 `ConnectivityManager` 跨进程 Binder 开销（关闭即可在 Meta 诊断显示全部连接应用名）；
    3. **息屏暂停流量轮询**：锁屏且主界面不在前台时彻底挂起每秒统计协程（将每小时 3600 次空转唤醒降至 0 次），亮屏或返回应用毫秒级补刷累计流量；
    4. **深度待机核心休眠（Android Doze）**：系统进入 Doze 深度休眠时自动调用 `box.sleep()` 暂停内核后台定时器，退出或亮屏瞬间 `box.wake()` 无缝恢复且不断连；
  - **4 项始终生效的底层无感优化**：保持系统全核调度不封顶 1000M/2000M 极限测速 + 移动端 Go 内存软上限/GC 调优 + 消除启动双倍 `.mrs` 规则编译；Go 侧 256 槽并发 `UID → 包名` 缓存；Meta 有界热点域名 O(1) 匹配缓存；通知栏文案去重与前台增量流量推送；
  - **📊 理论省电表现（零体验妥协）**：
    - 息屏待机 / 夜间常驻挂机：应用自身唤醒与待机耗电理论降低约 **50%–75%**；
    - 亮屏日常上网与高清视频流：代理进程及系统代劳 CPU 耗电理论降低约 **25%–40%**，机身温升更低；
    - 全天常驻 VPN 综合整机续航：理论多省出约 **5%–12%** 电量（若在「分应用代理」将纯国内高清视频 App 设为绕过直连跳过 TUN，整机还能进一步省电）。
- 🌍 **5 国语言全量地道适配 & 默认跟随系统语言**：
  - 完整补齐并润色 **简体中文、繁體中文、English、Русский、فارسی（波斯语，完整 RTL 布局）** 全部 730+ 词条与全部设置/协议/分流/动效数组，按各地区真实网络与系统惯用语本地化，告别生硬机翻；
  - **默认自动跟随系统语言**，并在 **「设置 → 通用设置 → 语言」** 新增应用内语言切换（原生联动 Android 13+ 单应用语言设置，同时兼容 Android 7–12 持久化与 `:bg` 服务进程通知文案同步）。

### 🚀 `v1.5.4`

- 🧭 **Meta 智能分流全面升级（双规则源 + 双模式 + 广告拦截 + 一键更新）**：
  - 默认内置规则源 **`MetaCubeX/meta-rules-dat`** 从 4 套扩展为 **17 套完整 `.mrs` 规则集**（新增 `apple-cn`、`microsoft@cn`、`google-cn`、`steam@cn`、`category-games@cn`、`category-bank-cn` 优先直连修正，并补全 `category-ai-!cn`、`gfw`、`geoip/private`、`geoip/telegram`、`geoip/google`、`geoip/netflix` 及可选 `category-ads-all` 广告拦截）；
  - 新增可选第二规则源 **`DustinWin/ruleset_geodata`**（15 套精校 `.mrs` 规则，离线自动回退内置 MetaCubeX），新增 **绕过大陆 / GFW 精简模式** 切换、**屏蔽常见广告域名**（默认关闭）与 **「立即更新分流规则」** 按钮（透传 Android 14+ Conscrypt APEX 证书池）；
  - 修复 `mihomo-dns` FakeDNS 对未收录国内域名的 `GEOIP,cn` 盲区，增加并发探测去重与纯 IPv4 国内域名防 FakeIPv6 劫持保护。
- 📱 **重构「分应用代理」三态自由控制（保留「路由」#1 最高优先级）**：
  - 取消原版全部应用模式下的列表锁定，所有应用随时可直接点击右侧彩色标签一键循环切换 **「默认分流 / 绕过直连 / 强制代理」**，或点击整行弹窗自由选择；
  - 新增 **「只看已自定义」** 筛选胶囊与三态实时计数，扩充「一键国产直连」名单至 480+ 主流国产应用；
  - 明确三层优先级：**侧边栏「路由」自定义规则（#1，完整保留可指定任意节点） > 分应用「强制代理」（#2，跳过国内直连强制走当前节点） > Meta 智能分流（#3）**。
- 📂 **配置页新增「全部」分组 & 默认分组支持自由编辑**：
  - 配置页首位新增 **「全部」** 视图，导入单个节点后直接呈现于「全部」下，不再出现突兀且无法编辑的「未分组」标签；新建自定义分组或订阅后自然展示「全部 | 各分组」，且侧边栏「分组」页点击默认分组即可重命名与编辑排序/前置落地代理。
- ⚡ **修复 HTTP 握手延迟 & URL Test 延迟偏高**：
  - 参考旧版 NekoBox `UrlTestStandard_RTT` 算法，采用 `httptrace` 测量真实单程 **1-RTT**（`GotFirstResponseByte - WroteHeaders`），并通过 HTTP/1.1 keep-alive 预热剥离冷握手（TCP/TLS/协议认证/远端建连）开销，连接成功底部栏 HTTP 测速与批量 URL Test 均恢复真实节点延迟。
- ✨ **液态玻璃五档视觉与动效强度条（升级默认轻度，拒绝卡顿）**：
  - 「液态果冻动效强度」「弹窗背景毛玻璃模糊」「主题环境流光底色」「列表弹性滚动动效」全部升级为 **关闭 + 1~5 档可视化五档强度条**，毛玻璃与流光支持点击强度条**实时预览**；
  - 升级到 `v1.5.4` 后自动迁移：**果冻动效、环境流光、列表弹性滚动默认切至 1 档「轻度」**（跳过高开销的逐项入场弹簧、触控径向光斑与 3D 倾斜），**弹窗毛玻璃保持 3 档「当前默认强度」**，尊重用户此前手动关闭项；
  - 同步消除主界面 3 层环境流光 GPU 过绘、延迟分配光斑 Drawable、优化节点与路由列表滑动渲染、修复多处异步生命周期与列表多线程竞态及 SOCKS5 句柄泄漏，并精简重复更新客户端代码。

### 🚀 `v1.5.3`

- 新装默认让全部应用进入 VPN，并在首次连接时启用 Meta 自动分流。侧边栏「分应用代理」页显示上游来源、规则版本、下载更新时间和最近检查时间。启用 Meta 的 VPN 连接会自动检查上游规则。
- 应用列表按当前范围标明「进入 VPN」或「绕过 VPN」。切换到名单模式即可手动勾选。Meta 分流诊断显示最近由 Meta 处理的连接，包含可识别的应用、命中规则、直连或代理结果。
- 修复完整自定义配置的 URL Test，保留 DNS 规则引用的规则集。兼容的旧 DNS 配置保留逐条规则的解析策略。混用现代 DNS 规则时，无法等价迁移的策略会记入日志。
- 应用内安装使用发布清单或 GitHub 发布资产提供的 SHA-256。缺少可用校验值或两处校验值冲突时，提供发布页入口。

### 🚀 `v1.5.2`
- ⚡ **URL Test 修复**：
  - **消除 `sing-box 1.14` `cache.db` 独占文件锁死锁**：新增独立 `NewSingBoxTestInstance` 测速构造器，测速实例彻底关闭 `PlatformLogWriter` 与 `CacheFile`，修复 VPN 运行中（`:bg` 进程持有 `bbolt` 文件锁）或并发批量测速时所有测速实例因抢锁失败而把正常节点全部标为「不可使用」的问题；
  - **补全 Android 14+ Conscrypt APEX 根证书池**：为 `UrlTest` 透传 `sing-box` Android `CertificateStore`（并让 `libcore` 扫描 `/apex/com.android.conscrypt/cacerts`），修复 Android 14/15/16 设备使用 `https://` 测速目标时因证书链校验失败导致全部节点不可用的问题；
  - **修复并发 Mihomo 测速 DNS 竞态 & L3 隧道目标解析**：将 `mihomobridge` 全局 `DNSRouter` 改为并发安全栈避免并发关闭误清空；为测速配置补全经由代理的远端 DNS（并保留服务器域名强制直连防回环），修复 WireGuard / AmneziaWG / MASQUE 等 L3 节点测速因本地 DNS 污染或漫游直连 DNS 不可达而失败的问题。
- 📥 **修复订阅更新 HTTP 客户端与 DoH 链接误导入提示**：
  - 重构 `libcore/http.go` 直连竞速引擎：在 ECH 与 HTTP/3 之外补齐标准 HTTPS 直连通道、正确透传 15s 超时上下文、释放失败的 `http3.Transport` 避免 UDP 句柄泄漏，并去重相同 HTTP 状态报错；
  - 自动裁剪订阅链接首尾空白；识别并拦截误从剪贴板导入的 `/dns-query` DoH 地址，当订阅链接指向 DoH 服务器时（如原报 `HTTP 400 Bad Request: no 'dns' query parameter found`）给出清晰友好的中文指引。
- 📲 **新增应用内无痛一键更新与安装（双界面适配）**：
  - 在「关于 → 检查更新（正式版 / 预览版）」与「设置 → 内核更新」中接入内置更新器：自动匹配设备 ABI 架构、优先走代理并在失败时自动回退直连、实时显示下载进度与取消按钮、下载完成后自动校验 `release-manifest.json` 的 **SHA-256** 与包名合法性，再通过 `FileProvider` 直接拉起系统安装器完成原地覆盖升级；
  - 首次使用时若未开启「允许安装未知应用」，将一键引导至系统对应开关并在返回后**自动继续安装**；应用启动时自动清理历史安装包缓存，不占用多余空间；完整适配 **Liquid Glass 3.0** 与 **怀旧界面** 及简繁中文 / 英文。

### 🚀 `v1.5.1`
- ⚡ **重构 URL Test 测速**：
  - 重构 `libcore` 测速引擎为单次轻量 HTTP/1.1 探针（消除原双重冷握手超时、HTTPS/HTTP2 延迟溢出及重定向异常），并将活跃连接测速超时提升至 5s；
  - 用 Go 原生 `net.UnixConn.ReadMsgUnix` 重写跨进程 `protect_path` 保护通道（超时提升至 2s），根治 VPN 连接状态下并发批量测速时的 `EAGAIN` 竞态丢包；
  - 自定义完整 JSON 配置测速时自动剥离 `inbounds` / `clash_api` 避免冲突，同时修复测速成功未清理旧错误与异常中断卡死测速状态的问题。
- 🛡️ **完整支持 MASQUE 协议（HTTP/3、HTTP/2、L4 Proxy）**：
  - `mihomobridge` 自动兼容 **SEC1 / PKCS#8 / PEM / URL-safe Base64** 各类 ECDSA 密钥格式，自动补全默认隧道本地地址（`172.16.0.2/32`），避免手动建节点报 `missing local address`；
  - 完整支持 `masque://` 分享链接（含 `h3` / `h2` / `h3-l4proxy`、BBR、CWND）、Cloudflare WARP / **`usque` `config.json`**、sing-box MASQUE JSON、Clash YAML 及 Xray MASQUE 导入、可视化编辑与导出。
- 📱 **侧边栏新增「分应用代理」独立一级页面（双界面适配）**：
  - 将原设置中的「分应用代理 · VPN 应用范围」「Meta 自动分流」「Meta 分流诊断」完整迁移至侧边栏 **「分组」与「路由」之间** 的独立入口，减少翻找层级；
  - 完整同步 **Liquid Glass 3.0 液态玻璃** 与 **老版怀旧界面** 两套 UI 风格；
  - 新增 **`ip.net.coffee`** 一键路由与出口 IP 检测入口，以及清晰的官方分流使用说明。

### 🔄 `v1.5.0`
- 🔄 **旧版 sing-box 配置迁移**：修复 sing-box v1.14 现代 DNS 模式（`query_type`）与旧版 DNS 规则 `strategy` 冲突，导致域名节点或自定义分流规则启动报 `Legacy 'strategy' DNS rule action option is deprecated` 的致命问题；大幅增强 `boxconfig.Normalize`，迁移常见的 sing-box **1.8–1.13** 历史配置，并支持 **1.14+** 现代配置（含旧版 DNS `strategy`、旧版 DNS 地址过滤、`type: "legacy"` / `dhcp://`、内联 `geosite`/`geoip`/`source_geoip`、已移除的 `dns` 出站、`direct` 目标覆写、旧入站字段及出站 `domain_strategy`）。
- 🧩 **协议与节点导入兼容加固**：修复 VLESS 历史 `flow="none"` / `-udp443`、VMess `chacha20-ietf-poly1305`、Clash 多行 HTTP `Host`、原始 Base64 ECH 配置自动封装，以及 WireGuard `.conf` / Hysteria JSON 的 IPv6 `[...]` 服务器地址导入问题。
- 🌐 **默认开启 IPv6（支持随时关闭）**：新安装默认启用「IPv6：启用」双栈路由与 IPv6 FakeDNS（`fc00::/18`），服务器域名解析与 FakeDNS 范围均随 IPv6 模式自动联动；用户可随时在「设置 → 路由设置 → IPv6」自由切换为禁用 / 启用 / 优先 / 仅使用。
- 🎨 **怀旧界面细节修复**：修复怀旧界面顶部 `SearchView` 搜索放大镜图标及搜索文字在粉色/亮色顶栏上发黑的问题，统一跟随 `?actionBarTheme` 并适配所有主题对比度。

### 🔀 `v1.4.9`
- 📱 **分应用代理范围独立保存**：重构为 `VpnAppRouting`（「全部应用 / 仅选中 / 绕过选中」独立保存名单），老版本升级自动保留原有勾选名单与代理方向，并进一步对齐 Meta 分流与 DNS 规则。

### 🐛 `v1.4.8`
- 👆 **修复列表滑动后无法点击节点**：彻底修复 Android 12+ 配置页及其他列表在上下滑动触顶/触底后，因自定义 `EdgeEffect` 拉伸距离未归零导致后续点击节点无响应的问题（液态玻璃与怀旧界面均已修复）。

### 🎯 `v1.4.7`
- 🧭 **Meta 本地 DNS 分流与怀旧界面 1:1 还原**：新增 `mihomo-dns` 分流传输层与 `GEOIP,cn` 兜底，恢复可自由编辑的分应用代理，1:1 还原原版 NekoBox 怀旧界面配色与卡片布局，并优化内核更新检查的代理自适应能力。

---

## 🛠️ 本项目一共改动了什么 & 各有什么作用

### 1. ⚡ 三内核融合与旧版配置迁移
| 组件 | 当前版本 | 作用说明 |
|---|---|---|
| 🧱 **sing-box** | `v1.14.4` ([上游](https://github.com/SagerNet/sing-box/releases/tag/v1.14.4)) | 负责 VPN TUN 接管、分流路由、FakeDNS / DNS 路由与原生高性能协议出站；内置增强版 `boxconfig.Normalize`，可迁移常见的 sing-box 1.8–1.13 历史配置与节点，并支持 sing-box 1.14+ 现代配置。 |
| 🚄 **Xray-core** | `v26.11.9` ([上游](https://github.com/XTLS/Xray-core/releases/tag/v26.11.9)) | 通过 `xraybridge` 原生承接 **XHTTP、mKCP、VLESS Encryption、FinalMask、REALITY ML-DSA-65** 等 Xray 专属传输与加密能力；VLESS / VMess / Trojan / SS / SOCKS / Hysteria 2 亦可通过链接参数 `core=xray` 按需指定 Xray 执行。 |
| 🦊 **Mihomo (Clash.Meta)** | `v1.19.34` ([上游](https://github.com/MetaCubeX/mihomo/releases/tag/v1.19.34)) | 通过 `mihomobridge` 原生承接 **AmneziaWG、ShadowsocksR、TrustTunnel、Sudoku、ShadowQUIC、MASQUE、Snell、原生 Mieru**、Meta 智能分流与 Clash 生态扩展协议，无需安装额外外置插件。 |
| 📊 **MetaCubeXD Web 面板** | `v1.276.0` ([上游](https://github.com/MetaCubeX/metacubexd/releases/tag/v1.276.0)) | 取代旧版 Yacd，提供更现代、适配手机端触控的实时连接监控、分流观测与节点切换面板；升级时自动清理旧缓存目录。 |

### 2. 🔐 全面协议补齐与参数增强
为了让市面绝大部分订阅、配置文件和分享链接都能「即导即用、可编辑、可重新分享」，本项目补齐并强化了以下协议支持：

- 🛡️ **AmneziaWG（Mihomo 原生）**：支持 Clash YAML `amnezia-wg-option`、标准 `.conf` 文件导入（完整识别 `Jc`/`Jmin`/`Jmax`/`S1`–`S4`/`H1`–`H4`/`I1`–`I5`/`J1`–`J3`/`Itime`）、`amneziawg://` / `awg://` 分享链接互转与表单原地编辑（保留未暴露的高级字段）；普通 WireGuard 仍走 sing-box 原生端点，互不干扰。
- ✈️ **ShadowsocksR (`ssr://`)（Mihomo 原生）**：支持标准 Base64URL 分享链接导入导出（兼容 IPv6 地址）、手动表单编辑与 Clash 订阅导入，方便兼容老机场与历史节点。
- 🚀 **TrustTunnel / Sudoku / ShadowQUIC / MASQUE / Snell（Mihomo 原生）**：均支持分享链接导入、Clash/Mihomo YAML 订阅导入、独立表单手动编辑、保存校验、重新分享与原生直连；其中 **MASQUE** 额外完整支持 `h3` / `h2` / `h3-l4proxy` 模式、PEM/PKCS#8/SEC1 密钥自动识别、`usque` `config.json` 与 sing-box MASQUE JSON 导入。
- 📦 **Mieru（Mihomo 原生免插件）**：直接由内置 Mihomo 核心驱动，不再依赖第三方外置插件，支持 `mieru://` / `mierus://` 分享链接与 Clash YAML 导入。
- 🏎️ **Hysteria 2 完整增强**：支持多端口跳变、Salamander / Gecko 混淆、ECH、BBR 模式，完整保留并验证叶证书指纹 **`pinSHA256`** 的分享链接导入、手动输入编辑、重新分享与真实 TLS 握手校验。
- 🔧 **TUIC v5 & WireGuard & Xray 增强**：TUIC v5 支持 UDP 转发模式、0-RTT、心跳、路径 MTU 探测与 SPKI 指纹；WireGuard 支持 `AllowedIPs`、预共享密钥、保活间隔、保留字节、本地监听端口与 IPv6 端点；Xray 支持 VLESS/VMess/Trojan 的 XHTTP、mKCP、REALITY 完整可视化编辑。
- 🔗 **Clash 扩展协议**：补齐 `ssh`、`tailscale`、`zerotier`、`easytier`、`openvpn`、`gost-relay` 等 Clash/Mihomo 节点导入与内核放行。

### 3. 🌐 默认 IPv6、Meta 智能分流与可编辑分应用代理
- 🌐 **默认开启 IPv6（可随时在设置中关闭）**：新安装默认启用 `IPv6（启用）` 双栈路由与 IPv6 FakeDNS（`fc00::/18`），服务器解析策略自动跟随 IPv6 模式；关闭 IPv6 时 FakeDNS 自动关闭 `inet6_range` 避免返回无效 FakeIPv6。可在「设置 → 路由设置 → IPv6」随时切换 **禁用 / 启用 / 优先 / 仅使用**。
- 🧭 **默认 Meta 核心自动分流 + 本地 DNS 分流**：新安装默认启用「Meta 自动分流」，内置 17 套完整的 [MetaCubeX 官方 MRS 规则](https://github.com/MetaCubeX/meta-rules-dat) 并支持随时切换 [DustinWin 精校规则](https://github.com/DustinWin/ruleset_geodata)（15 套在线规则），支持绕过大陆 / GFW 精简双模式、可选广告拦截与手动一键刷新；通过 `mihomo-dns` 传输层让局域网与中国大陆域名走本地 `dns-direct`，海外域名走远端 DNS / FakeDNS，并对未收录国内域名增加 `GEOIP,cn` 探测与纯 IPv4 域名防 FakeIPv6 劫持保护。连接 VPN 并启用 Meta 时，通常每 24 小时自动检查上游更新。
- 📱 **三态分应用代理与诊断**：新安装默认让全部应用进入 VPN 由 Meta 分流，升级时保留现有设置。进入侧边栏「分应用代理」后，所有应用随时可直接点击切换 **「默认分流 / 绕过直连 / 强制代理」**，严格保持 **「路由」自定义规则（#1） > 分应用「强制代理」（#2） > Meta 自动分流（#3）** 的优先级。在「Meta 分流诊断」可查看由 Meta 处理的近期连接与命中规则。
- 🔄 **内核更新检查 & 性能优化**：支持在「设置 → 内核更新」对照 sing-box / Xray / Mihomo 已安装版本、上游最新版本与本仓库正式版（连接代理时自动经代理拉取并支持直连回退）；流量统计采用批量二进制 `QueryTrafficStats` 降低 JNI 开销，Xray 内核仅在首次需要时按需懒加载。

### 4. ✨ 双界面体系（Liquid Glass 3.0 液态玻璃 & 1:1 怀旧界面）
- 🫧 **Liquid Glass 3.0 液态玻璃与弹性交互**：
  - 无边界沉浸式透明状态栏/导航栏 + 悬浮磨砂胶囊顶栏与底部状态栏，三层双倒角液态玻璃卡片在浅色/深色模式下均有清晰立体轮廓。
  - 点击居中径向果冻弹出弹窗、卡片/按钮/标签页 3D 微倾与触点柔光、设置页全量 40+ 左侧方圆玻璃图标徽章与独立弹簧动效、二级子菜单独立滚动。
  - 🐱 全新重绘液态玻璃风格桌面图标（致敬原版纸箱猫娘形象）与 24dp 极简锐利单色通知栏「盒中猫」图标（`ic_service_active`）。
- 🕰️ **1:1 还原原版 NekoBox 怀旧界面**：在「设置 → 界面与动效 → 怀旧界面」一键切回原版实色顶栏、同色主标签栏、纯白/深灰实色卡片、底部深色状态栏白字与经典 Material 控件/弹窗，完整适配浅色、深色、纯黑及黄色等全部 21 套主题色。
- ⚙️ **丰富的界面与日常实用设置**：
  - **界面与动效**：液态果冻动效强度、Android 12+ 弹窗背景毛玻璃模糊（支持实时预览）、主题环境流光底色（支持实时预览）、列表弹性滚动动效全部支持 **关闭 + 1~5 档可视化五档强度条**（默认轻度流畅，毛玻璃保持 3 档默认强度），另支持灵动触感微震反馈。
  - **效率工具**：批量测速并发线程数快捷选择（`1 / 3 / 5 / 8 / 12 / 16`）、自定义 MetaCubeXD 面板地址、移除原版推广与无关外链。

### 5. 🛡️ 稳定性与关键 Bug 修复
- ✅ **节点兼容与 DNS 稳定性**：解决 sing-box 1.14 现代 DNS 模式与旧规则 `strategy` / 旧地址过滤冲突崩溃；新增真实 `box.New()` 端到端单元测试覆盖新老配置与多协议场景。
- 👆 **交互与界面修复**：修复 Android 12+ 列表上下滑动触边后点击节点无响应；修复怀旧界面顶部 `SearchView` 搜索图标及输入文字发黑；修复怀旧模式卡片透明、配色偏离、路由规则拖拽错乱、`MTUPreference` 空输入崩溃与 STUN 测速异常遮罩不消失等问题。
- 🔒 **应用内更新与资源安全**：支持应用内一键检查、下载、SHA-256 校验并原地覆盖安装正式版/预览版更新（保留浏览器打开回退）；修复 `libcore` 解压 Zip-Slip 风险与文件句柄释放，启动自动清理旧安装包缓存与旧版 `Yacd-*` 目录。

---

## 📋 支持的代理协议与订阅格式

- 🛰️ **代理协议**：`SOCKS (4/4a/5)`、`HTTP(S)`、`Shadowsocks (AEAD / 2022)`、`ShadowsocksR (ssr://)`、`VMess`、`VLESS (含 XHTTP / REALITY / Encryption)`、`Trojan`、`Trojan-Go`、`AnyTLS`、`ShadowTLS`、`TUIC v5`、`Hysteria 1/2 (含 pinSHA256)`、`WireGuard`、`AmneziaWG`、`SSH`、`NaïveProxy`、`Snell (v1–v6)`、`Mieru (原生免插件)`、`TrustTunnel (H2 / QUIC)`、`Sudoku`、`ShadowQUIC`、`MASQUE (H3 / H2 / H3-L4Proxy / usque)`，以及 Clash YAML 扩展的 `Tailscale`、`ZeroTier`、`EasyTier`、`OpenVPN`、`GOST Relay`。
- 📥 **订阅与导入格式**：标准分享链接（含 Base64 订阅与 `masque://`）、Clash / Mihomo YAML、sing-box 出站 JSON（含 1.8–1.14 新老格式）、Xray 出站 JSON、Cloudflare WARP / `usque` `config.json`、WireGuard / AmneziaWG `.conf` 配置文件。

---

## 🏗️ 构建说明 / Build

### GitHub 发布构建

GitHub 发布变体使用独立正式包名 `shixiaoheia.nekobox.next`、固定专属正式发布证书和关闭调试的构建类型（`v1.6.0` 及后续版本支持直接原地覆盖升级）。版本号来自 `nb4a.properties`。构建时通过 `NEKOBOX_SIGNING_STORE`、`NEKOBOX_SIGNING_STORE_PASSWORD`、`NEKOBOX_SIGNING_KEY_ALIAS`、`NEKOBOX_SIGNING_KEY_PASSWORD` 指定签名文件与凭据，再运行 `:app:assembleOssDistribution`。GitHub Actions 读取 `APK_SIGNING_STORE_BASE64` 和对应的三个签名凭据 secrets。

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

## 🙏 致谢 / Acknowledgements & Credits

本项目基于众多优秀的开源项目二次开发与整合，在此向所有原作者及开源社区贡献者致以最诚挚的感谢！没有他们的杰出基础工作，就没有 Nekobox-Next 💖：

- ⭐ **原版项目与原作者**：
  - 特别感谢 **[MatsuriDayo / NekoBoxForAndroid](https://github.com/MatsuriDayo/NekoBoxForAndroid)** 原作者及全体维护者 —— 本项目在原版 NekoBox for Android 的架构与代码基线上持续演进，全新液态玻璃桌面图标亦致敬并重绘自原版经典的纸箱猫娘形象。
- 📱 **Android 客户端基础框架**：
  - [SagerNet / SagerNet](https://github.com/SagerNet/SagerNet)
  - [shadowsocks / shadowsocks-android](https://github.com/shadowsocks/shadowsocks-android)
- ⚙️ **代理核心引擎**：
  - [SagerNet / sing-box](https://github.com/SagerNet/sing-box)
  - [XTLS / Xray-core](https://github.com/XTLS/Xray-core) & [XTLS / libXray](https://github.com/XTLS/libXray)
  - [MetaCubeX / mihomo](https://github.com/MetaCubeX/mihomo)
- 🖥️ **Web 管理面板与规则集**：
  - [MetaCubeX / metacubexd](https://github.com/MetaCubeX/metacubexd)（以及早期内置的 [MetaCubeX / Yacd-meta](https://github.com/MetaCubeX/Yacd-meta)）
  - [MetaCubeX / meta-rules-dat](https://github.com/MetaCubeX/meta-rules-dat) & [DustinWin / ruleset_geodata](https://github.com/DustinWin/ruleset_geodata)

📜 本项目继续遵循 **GNU General Public License v3.0 (GPL-3.0)** 开源协议。

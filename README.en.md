# 🐱 Nekobox-Next

<p align="center">
  <a href="README.md">简体中文</a> |
  <a href="README.zh-TW.md">繁體中文</a> |
  <strong>English</strong> |
  <a href="README.ru.md">Русский</a> |
  <a href="README.fa.md">فارسی</a>
</p>

[![API](https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat)](https://developer.android.com/about/versions/nougat)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-orange.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![GitHub Releases](https://img.shields.io/github/v/release/shixiaoheia/Nekobox-Next?label=Release&style=flat)](https://github.com/shixiaoheia/Nekobox-Next/releases)

> [!IMPORTANT]
> **📣 Important Notice — Independent Package ID & Dedicated Release Signing Key Starting in `v1.6.0`**
> - Starting with **`v1.6.0`**, Nekobox-Next adopts its own independent release package ID (**`shixiaoheia.nekobox.next`**) and a dedicated official release signing certificate (SHA-256: `ef071e82f27cc7ed1aa47dd3b3708ef5af5cb7bd917af88ef0a5d2c3d2719def`), retiring the legacy `moe.nb4a.debug` ID and debug keystore for **100% side-by-side coexistence** with both upstream release and debug builds.
> - **Impact on Existing Users (`v1.5.5` and earlier)**: Because the package ID and signing key have changed, older `moe.nb4a.debug` builds **cannot upgrade in place** (tapping "Download & Install" inside an older version will safely reject the package mismatch). Both apps can be installed side by side, so none of your profiles or settings will be lost.
> - **3-Step Migration for Existing Users**: ① Export a backup in your old version (**Tools → Backup**) → ② Download and install **`v1.6.0`** manually from [Latest Release](https://github.com/shixiaoheia/Nekobox-Next/releases/latest) → ③ Import the backup into `v1.6.0`, verify everything works, and uninstall the old app.
> - **Seamless Updates Going Forward**: Once on `v1.6.0`, all future releases (`v1.6.1+`) support **1-tap in-app download, SHA-256 verification, and direct in-place upgrades**, plus automatic silent update checks on launch!

**Nekobox-Next** is a **tri-core Android proxy client** (Android 7.0+ / API 24–35) deeply evolved from [NekoBox for Android](https://github.com/MatsuriDayo/NekoBoxForAndroid). While staying lightweight and fast, it integrates the latest stable **sing-box + Xray-core + Mihomo (Clash.Meta)** engines with the **MetaCubeXD** dashboard, offering **🔄 legacy sing-box config migration**, **🌐 IPv6 enabled by default (toggleable)**, **🧭 Meta smart routing + 3-state Per-App Proxy**, and instant switching between **✨ Liquid Glass 3.0** and a **🎨 1:1 Classic UI**.

> **`v1.6.0` Highlights**: Migrates to the dedicated release package ID **`shixiaoheia.nekobox.next`** with a new official release signing key (100% side-by-side coexistence with upstream + fixed launcher shortcuts), and adds **lightweight silent startup update checks** (foreground-only, 24-hour cooldown, zero background polling, "Ignore this version", and toggleable in Settings).

## 📦 Download & Installation

- 🔗 **Official Releases**: Download APKs from [GitHub Releases](https://github.com/shixiaoheia/Nekobox-Next/releases) or go directly to the [Latest Release](https://github.com/shixiaoheia/Nekobox-Next/releases/latest).
- 📱 **Choose Your ABI**:
  - `arm64-v8a`: Almost all modern Android phones (⭐ **Recommended**)
  - `armeabi-v7a`: Older 32-bit ARM devices
  - `x86_64` / `x86`: Android emulators, WSA, or x86 tablets
- ⬆️ **Independent Package ID & Built-In Updater**: Starting with **`v1.6.0`**, official builds use the independent package ID **`shixiaoheia.nekobox.next`** and a dedicated release signing certificate (non-debuggable), coexisting cleanly with upstream NekoBox builds. **All releases from `v1.6.0` onward support automatic silent checks, in-app ABI matching, download progress, mandatory SHA-256 verification, and 1-tap in-place upgrades** (users upgrading from `v1.5.5` or earlier should follow the 3-step backup migration notice at the top).

---

## 📝 Changelog

### 🚀 `v1.6.0` (Latest Stable)

- 🏷️ **Independent Release Package ID & Dedicated Release Signing Certificate**:
  - Switched the official distribution package ID to **`shixiaoheia.nekobox.next`** (non-debuggable, no `.debug` suffix), while debug builds use `shixiaoheia.nekobox.next.debug`, enabling zero-conflict coexistence with both upstream release and debug APKs.
  - Issued a dedicated 27-year RSA-4096 release signing certificate (`CN=Nekobox-Next, OU=Release, O=shixiaoheia, C=CN`, SHA-256 `ef071e82f27cc7ed1aa47dd3b3708ef5af5cb7bd917af88ef0a5d2c3d2719def`), retiring the legacy `debug.keystore`.
  - Fixed all 4 launcher shortcuts (`shortcuts.xml`) for both release and debug builds and updated `verify_github_apks.py` for strict 4-ABI release identity validation.
- 🔔 **Lightweight Silent Startup Update Checks (Zero Background Battery Drain)**:
  - Added an **Automatically check for updates** toggle under **Settings → General** (enabled by default; styled for both Liquid Glass 3.0 & Classic UI across all 5 languages).
  - Runs asynchronously ~2 seconds after the main screen enters the foreground at most once every **24 hours** (failed attempts also respect the cooldown silently); cancels in-flight HTTP requests immediately on leaving the foreground with **no background services, alarms, or periodic polling**.
  - Reuses the built-in update controller (live progress, SHA-256 verification, unknown-sources resume, 1-tap installer) and adds an **Ignore this version** option on automatic prompts while keeping manual checks unaffected.

### 🚀 `v1.5.5`

- 🔋 **Zero-Compromise Power-Saving Engine & New "Power Saver" Drawer Page (Uncapped Multi-Gigabit Speed)**:
  - Added a dedicated **Power Saver** page in the navigation drawer right between **Route** and **Settings** (styled for both Liquid Glass 3.0 & Classic UI), featuring a master toggle, live efficiency status pill, **4 default-on controllable switches**, and an overview of the **4 always-on built-in engine optimizations**.
  - **4 Default-On Controllable Switches**:
    1. **Kernel-Assisted TUN Stack (`Mixed` Default)**: Routes TCP through the Linux kernel and UDP/QUIC through gVisor for drastically lower CPU overhead & heat while sustaining full 1–2 Gbps+ speeds (toggleable back to `gVisor` anytime).
    2. **On-Demand Process Lookup (`find_process`)**: Resolves app UIDs only when force-proxy, package, UID, or process rules require it, eliminating redundant `ConnectivityManager` Binder IPCs (turn off to display app names for every connection in Meta diagnostics).
    3. **Pause Traffic Polling on Screen Off**: Completely suspends the 1-second traffic loop while the screen is off and the app is hidden (cutting 3,600 idle CPU wakeups/hour down to 0) and refreshes totals immediately when returning.
    4. **Deep Idle Core Sleep (Android Doze)**: Wires `box.sleep()` / `box.wake()` to Android Doze transitions to pause internal core timers during deep standby and wake instantaneously without dropping the VPN.
  - **4 Always-On Built-In Engine Optimizations**: Uncapped full-core Go scheduling + tuned mobile Go memory limit/GC + single-pass `.mrs` rule loading (eliminating double compilation on startup); 256-slot Go-side `UID → package` memory cache; bounded O(1) hot-domain match cache in Meta routing; notification text deduplication & delta-only foreground traffic pushes.
  - **📊 Theoretical Power Savings (Zero Feature or Speed Compromise)**:
    - **Screen-Off Standby / Overnight VPN**: **~50%–75%** lower app standby wakeups & background power draw;
    - **Active Daily Browsing & Streaming**: **~25%–40%** lower proxy & system IPC CPU power with noticeably lower device heat;
    - **Full-Day Device Battery**: **~5%–12%** longer overall daily battery life on always-on VPN usage.
- 🌍 **Full 5-Language Idiomatic Localization (Default: Follow System)**:
  - Completed and culturally localized all 730+ strings & preference arrays across **简体中文, 繁體中文, English, Русский, and فارسی (Persian with full RTL layout)**.
  - Defaults automatically to **Follow System**, with a new **Settings → General → Language** switcher (native Android 13+ per-app locale sync plus Android 7–12 persistence and `:bg` service notification localization).

### 🚀 `v1.5.4`

- 🧭 **Major Meta Smart Routing Upgrade (Dual Sources + Dual Modes + Ad Blocking + 1-Tap Refresh)**:
  - Expanded bundled **`MetaCubeX/meta-rules-dat`** from 4 sets to **17 full `.mrs` rule sets** (priority CN direct overrides for `apple-cn`, `microsoft@cn`, `google-cn`, `steam@cn`, `category-games@cn`, `category-bank-cn`, plus `category-ai-!cn`, `gfw`, `geoip/private`, `geoip/telegram`, `geoip/google`, `geoip/netflix`, and optional `category-ads-all`).
  - Added optional **`DustinWin/ruleset_geodata`** rule source (15 curated `.mrs` sets, automatically falling back to bundled MetaCubeX when offline), **Bypass Mainland China / GFW List** routing modes, optional **Block common ads** toggle (OFF by default), and **Update rules now** button with Android 14+ Conscrypt APEX CA pool support.
  - Fixed FakeDNS `GEOIP,cn` blindspot in `mihomo-dns` with deduplicated concurrent probing and protection against FakeIPv6 hijacking IPv4-only direct domains.
- 📱 **3-State Per-App Proxy (Keeping Custom Routing Rules at #1 Priority)**:
  - Removed list lock in default mode: tap any app's right-side badge to cycle **Auto / Bypass / Force Proxy**, or tap the row to choose directly.
  - Added **Customized only** filter chip, live 3-state counters, and expanded the one-tap China direct list to 480+ mainstream apps.
  - Strict 3-tier priority: **Custom rules in Routing (#1, fully preserved with per-node targets) > Per-App Force Proxy (#2, bypasses Meta direct rules) > Meta Auto Routing (#3)**.
- 📂 **New "All" Group Tab & Editable Default Group**:
  - Added a virtual **All** tab at position 0 in Configurations so newly imported standalone nodes appear cleanly under **All** instead of a locked "Ungrouped" tab; custom groups & subscriptions follow naturally, and tapping the default group in **Groups** now lets you rename and edit it freely.
- ⚡ **Fixed High HTTP Handshake & URL Test Latency**:
  - Aligned `libcore/internal/urltest` with classic NekoBox's `UrlTestStandard_RTT` using `httptrace` (`GotFirstResponseByte - WroteHeaders`) and HTTP/1.1 keep-alive warm-up so cold proxy/TLS handshakes are excluded — restoring true 1-RTT latency on both bottom-bar HTTP checks and batch URL Tests.
- ✨ **5-Level Liquid Glass Intensity Bars & Performance Tuning**:
  - Upgraded **Liquid jelly motion**, **Backdrop glass blur (Android 12+, live preview)**, **Ambient glass glow (live preview)**, and **Elastic list scroll** to interactive **Off + Levels 1–5** visual bar pickers.
  - One-time `v1.5.4` migration defaults jelly, ambient glow, and elastic scroll to **Level 1 (Light)** for butter-smooth zero-lag rendering while keeping backdrop blur at **Level 3 (Standard)**, preserving any explicit Off settings.
  - Eliminated 3x ambient canvas GPU overdraw in `MainActivity`, lazily allocated touch-glow drawables, optimized profile/route list recycling, fixed async lifecycle & threading races, closed a SOCKS5 handshake socket leak, and deduplicated update networking code.

### 🚀 `v1.5.3`
- Enabled all-apps VPN + Meta auto routing by default on fresh installs, added per-app VPN status labels and Meta recent routing diagnostics, preserved DNS rule sets during full-config URL Tests, kept scoped legacy DNS migration strategies, and enforced SHA-256 verification for in-app updates.

### 🚀 `v1.5.2`
- ⚡ **URL Test Fixes**: Eliminated `sing-box 1.14` `cache.db` exclusive lock contention (`NewSingBoxTestInstance`), added Android 14+ Conscrypt APEX CA pool scanning, and fixed concurrent Mihomo DNS router races & L3 tunnel probes.
- 📥 **Subscription HTTP Client & DoH Guard**: Rebuilt `libcore/http.go` direct racing engine with proper timeouts/cleanup and clear error messages for mistakenly imported `/dns-query` DoH URLs.
- 📲 **Built-In In-App Updater**: Automatic ABI detection, proxy-first with direct fallback download, SHA-256 verification, and seamless `FileProvider` install flow.

### 🚀 `v1.5.1`
- Rewrote `urltest` and cross-process `protect_path` socket handling; added full **MASQUE** support (`h3` / `h2` / `h3-l4proxy` / `usque` config); promoted **Per-App Proxy** to a dedicated top-level navigation item with `ip.net.coffee` routing check.

### 🔄 `v1.5.0` & Earlier
- Added comprehensive `sing-box 1.8–1.13` to `1.14+` config normalization, enabled dual-stack IPv6 by default, fixed Android 12+ overscroll click lockup, and introduced the 1:1 Classic UI mode alongside Liquid Glass 3.0.

---

## 🛠️ Core Architecture & Features

### 1. ⚡ Tri-Core Engine & Legacy Config Migration
| Component | Version | Role |
|---|---|---|
| 🧱 **sing-box** | `v1.14.4` ([upstream](https://github.com/SagerNet/sing-box/releases/tag/v1.14.4)) | VPN TUN handling, routing, FakeDNS / DNS routing, high-performance native outbounds, plus enhanced `boxconfig.Normalize` for `1.8–1.13` to `1.14+` compatibility. |
| 🚄 **Xray-core** | `v26.11.9` ([upstream](https://github.com/XTLS/Xray-core/releases/tag/v26.11.9)) | Native `xraybridge` support for **XHTTP, mKCP, VLESS Encryption, FinalMask, REALITY ML-DSA-65**, and on-demand `core=xray` routing. |
| 🦊 **Mihomo (Clash.Meta)** | `v1.19.34` ([upstream](https://github.com/MetaCubeX/mihomo/releases/tag/v1.19.34)) | Native `mihomobridge` support for **AmneziaWG, ShadowsocksR, TrustTunnel, Sudoku, ShadowQUIC, MASQUE, Snell, built-in Mieru**, Meta smart routing, and Clash protocols without external plugins. |
| 📊 **MetaCubeXD Dashboard** | `v1.276.0` ([upstream](https://github.com/MetaCubeX/metacubexd/releases/tag/v1.276.0)) | Modern mobile-friendly Web UI for real-time connections, traffic monitoring, and outbound switching. |

### 2. 🔐 Supported Protocols & Import Formats
- 🛰️ **Protocols**: `SOCKS (4/4a/5)`, `HTTP(S)`, `Shadowsocks (AEAD / 2022)`, `ShadowsocksR (ssr://)`, `VMess`, `VLESS (XHTTP / REALITY / Encryption)`, `Trojan`, `Trojan-Go`, `AnyTLS`, `ShadowTLS`, `TUIC v5`, `Hysteria 1/2 (with pinSHA256)`, `WireGuard`, `AmneziaWG`, `SSH`, `NaïveProxy`, `Snell (v1–v6)`, `Mieru (built-in)`, `TrustTunnel (H2 / QUIC)`, `Sudoku`, `ShadowQUIC`, `MASQUE (H3 / H2 / H3-L4Proxy / usque)`, plus Clash YAML `Tailscale`, `ZeroTier`, `EasyTier`, `OpenVPN`, `GOST Relay`.
- 📥 **Import Formats**: Standard share URIs (including Base64 subscriptions & `masque://`), Clash / Mihomo YAML, sing-box outbound JSON (`1.8–1.14`), Xray outbound JSON, Cloudflare WARP / `usque` `config.json`, WireGuard / AmneziaWG `.conf`.

### 3. ✨ Dual UI System (Liquid Glass 3.0 & 1:1 Classic UI)
- 🫧 **Liquid Glass 3.0**: Edge-to-edge translucent bars, triple-bevel frosted glass cards, 40+ squircle glass preference icon badges, and 5-level customizable intensity bars (jelly motion, backdrop blur, ambient glow, elastic scroll).
- 🕰️ **1:1 Classic UI**: Instant switch in **Settings → Interface & Motion → Classic appearance** restoring the classic NekoBox solid headers, cards, and Material controls across all 21 color themes and Light/Dark/AMOLED modes.

---

## 🏗️ Build Instructions

Toolchain: Go 1.27.4, JDK 17, Android SDK 35, Build Tools 35.0.1, NDK r28b. With `ANDROID_HOME` and `ANDROID_NDK_HOME` configured:

```sh
# 1. Build 4-ABI Go core library (app/libs/libcore.aar)
cd libcore && ./build.sh && cd ..

# 2. Run Android unit tests
./gradlew :app:testOssDebugUnitTest

# 3. Assemble 4-ABI debug APKs (arm64-v8a / armeabi-v7a / x86_64 / x86)
./gradlew :app:assembleOssDebug
```

For signed GitHub distribution builds, set `NEKOBOX_SIGNING_STORE`, `NEKOBOX_SIGNING_STORE_PASSWORD`, `NEKOBOX_SIGNING_KEY_ALIAS`, and `NEKOBOX_SIGNING_KEY_PASSWORD`, run `./gradlew :app:assembleOssDistribution`, and verify/generate `release-manifest.json` using `buildScript/verify_github_apks.py`.

---

## 🙏 Acknowledgements & Credits

Nekobox-Next builds upon the outstanding work of the open-source community 💖:

- ⭐ **Original Project**: [MatsuriDayo / NekoBoxForAndroid](https://github.com/MatsuriDayo/NekoBoxForAndroid)
- 📱 **Android Base**: [SagerNet / SagerNet](https://github.com/SagerNet/SagerNet), [shadowsocks / shadowsocks-android](https://github.com/shadowsocks/shadowsocks-android)
- ⚙️ **Proxy Cores**: [SagerNet / sing-box](https://github.com/SagerNet/sing-box), [XTLS / Xray-core](https://github.com/XTLS/Xray-core) & [XTLS / libXray](https://github.com/XTLS/libXray), [MetaCubeX / mihomo](https://github.com/MetaCubeX/mihomo)
- 🖥️ **Dashboard & Rule Sets**: [MetaCubeX / metacubexd](https://github.com/MetaCubeX/metacubexd), [MetaCubeX / meta-rules-dat](https://github.com/MetaCubeX/meta-rules-dat), [DustinWin / ruleset_geodata](https://github.com/DustinWin/ruleset_geodata)

📜 Licensed under the **GNU General Public License v3.0 (GPL-3.0)**.

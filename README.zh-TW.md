# 🐱 Nekobox-Next

> [!IMPORTANT]
> This is the independently maintained [Nygmua/Nekobox-Next](https://github.com/Nygmua/Nekobox-Next) fork. Downloads and in-app updates now use this repository.
> The package ID remains `shixiaoheia.nekobox.next`, but the release signing key has changed. **Back up your settings, uninstall the old maintainer's build, then install this fork and restore your backup.** In-place updates from old signed builds are not supported.
> Older signing fingerprints and upgrade promises below are historical upstream notes, not guarantees for this fork. Mihomo uses a pinned Alpha commit; arm64 builds and basic node tests passed, but full VPN/UDP, network switching and other ABIs are not yet fully verified. See [validation status](docs/CORE-UPGRADE.md) and [release setup](docs/RELEASING.md).

<p align="center">
  <a href="README.md">简体中文</a> |
  <strong>繁體中文</strong> |
  <a href="README.en.md">English</a> |
  <a href="README.ru.md">Русский</a> |
  <a href="README.fa.md">فارسی</a>
</p>

[![API](https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat)](https://developer.android.com/about/versions/nougat)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-orange.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![GitHub Releases](https://img.shields.io/github/v/release/Nygmua/Nekobox-Next?label=Release&style=flat)](https://github.com/Nygmua/Nekobox-Next/releases)

> [!NOTE]
> **Historical upstream migration (v1.6.0), not current fork installation instructions.**
> The old channel migrated from `moe.nb4a.debug` to `shixiaoheia.nekobox.next`. Its signing key and upgrade promises do not apply to this fork. Follow the notice at the top and [release setup](docs/RELEASING.md).

**Nekobox-Next** 是基於原版 [NekoBox for Android](https://github.com/MatsuriDayo/NekoBoxForAndroid) 深度演進的**三核心 Android 代理用戶端**（支援 Android 7.0+ / API 24–35）。專案在維持原版輕量高效的基礎上，整合固定版本的 **sing-box + Xray-core + Mihomo (Clash.Meta)** 三核架構與 **MetaCubeXD** 面板，提供 **🔄 舊版設定遷移**、**🌐 預設開啟 IPv6（可依需求關閉）**、**🧭 Meta 智慧分流 + 獨立分應用代理**，並支援 **✨ Liquid Glass 3.0 液態玻璃介面** 與 **🎨 1:1 原版懷舊介面** 自由切換。

> **`v1.6.0` 更新**：正式切換獨立專屬套件名稱 **`shixiaoheia.nekobox.next`** 與全新正式發佈簽章憑證（與原版正式版/測試版 100% 共存、修復桌面長按捷徑），並新增**輕量啟動自動靜默檢查更新**（每 24 小時前景檢查一次、零背景輪詢耗電、支援「略過此版本」與設定開關）。

## 📦 下載與安裝

- 🔗 **官方下載**：前往右側 [GitHub Releases](https://github.com/Nygmua/Nekobox-Next/releases) 或直達 [最新版本 (Latest)](https://github.com/Nygmua/Nekobox-Next/releases/latest) 下載 APK。
- 📱 **架構選擇**：
  - `arm64-v8a`：絕大多數現代 Android 手機（⭐ **推薦**）
  - `armeabi-v7a`：較舊的 32 位元 ARM 裝置
  - `x86_64` / `x86`：Android 模擬器、WSA 或 x86 平板
- ⬆️ **Fork upgrades**: Back up and uninstall old-maintainer builds before installing this fork. In-place updates require the same package ID and signing key, and a higher version code. See [release setup](docs/RELEASING.md).

---

## 📝 近期版本更新（Changelog）

### 🚀 `v1.6.0`（最新正式版）

- 🏷️ **獨立正式套件名稱與專屬正式發佈簽章憑證**：
  - 正式發佈套件名稱切換為 **`shixiaoheia.nekobox.next`**（移除歷史 `.debug` 後綴且關閉除錯標記），本機除錯版使用 `shixiaoheia.nekobox.next.debug`，與原版正式版/測試版完全共存零衝突；
  - 啟用全新 27 年效期 RSA-4096 專屬正式簽章憑證（`CN=Nekobox-Next, OU=Release, O=shixiaoheia, C=CN`，指紋 `ef071e82f27cc7ed1aa47dd3b3708ef5af5cb7bd917af88ef0a5d2c3d2719def`），告別預設 `debug.keystore`；
  - 修復正式版與除錯版全部 4 項桌面長按捷徑（`shortcuts.xml`）的套件指向，並同步更新 `verify_github_apks.py` 發佈驗證腳本。
- 🔔 **新增啟動時輕量靜默自動檢查更新（零背景耗電）**：
  - 於 **「設定 → 一般設定」** 新增預設開啟的 **「自動檢查更新」** 開關（完整支援 Liquid Glass 3.0、1:1 懷舊雙風格與五國語言）；
  - 僅於主畫面進入前景約 2 秒後非同步檢查穩定版更新，兩次請求嚴格間隔 **24 小時以上**（失敗亦計入冷卻且全程靜默）；離開前景即時取消網路請求，**不新增任何背景輪詢、定時鬧鐘或常駐服務**；
  - 發現新版時直接複用內建更新控制器（下載進度、SHA-256 驗證、權限引導與一鍵安裝），並提供 **「略過此版本」** 選項（不影響手動檢查更新）。

### 🚀 `v1.5.5`

- 🔋 **全鏈路無感省電排程架構 & 側邊欄新增「省電開關」（全核心滿速不封頂）**：
  - 於左側抽屜選單 **「路由」下方、「設定」上方** 新增 **「省電開關」** 獨立頁面（完整支援 Liquid Glass 3.0 液態玻璃與 1:1 懷舊雙風格），提供總開關、即時狀態膠囊，並集中管理 **4 項預設開啟的可控開關** 與 **4 項底層無感最佳化引擎**；
  - **4 項預設開啟的省電開關**：
    1. **核心級省電協定堆疊（預設 `Mixed`）**：TCP 由 Linux 核心處理、UDP/QUIC 由 gVisor 處理，高流量大幅降低 CPU 複製與發熱，同時兼顧 1000M/2000M 高速網路（可隨時切回 `gVisor`）；
    2. **按需行程識別（智慧 `find_process`）**：僅在強制代理、套件名稱、UID 或行程規則需要時查詢歸屬，大幅減少系統 Binder 跨行程呼叫（關閉可在 Meta 診斷顯示全部應用名稱）；
    3. **關閉螢幕暫停流量輪詢**：螢幕關閉且主畫面不在前景時徹底掛起每秒輪詢（每小時 3,600 次空轉喚醒歸零），亮屏或切回應用立即補刷累計流量；
    4. **深度待機核心休眠（Android Doze）**：裝置進入 Doze 時自動呼叫 `box.sleep()` 暫停背景計時器，喚醒時立即 `box.wake()` 恢復且不斷線；
  - **4 項始終生效的底層無感最佳化**：維持全核心排程不限速 + 行動端 Go 記憶體上限/GC 調校 + 消除啟動雙倍 `.mrs` 規則編譯；Go 端 256 槽 `UID → 套件名稱` 記憶體快取；Meta 熱點網域 O(1) 比對快取；通知文案去重與前景增量流量推送；
  - **📊 理論省電表現（零體驗妥協）**：
    - 待機 / 夜間常駐掛機：應用自身喚醒與待機耗電理論降低約 **50%–75%**；
    - 亮屏日常瀏覽與高畫質串流：代理行程與系統代勞 CPU 耗電理論降低約 **25%–40%**，機身更涼爽；
    - 全天常駐 VPN 整機續航：理論可多省出約 **5%–12%** 電力。
- 🌍 **五國語言全量在地化 & 預設跟隨系統語言**：
  - 完整補齊並依各地慣用語潤飾 **简体中文、繁體中文、English、Русский、فارسی（波斯語，完整 RTL 介面）** 全部 730+ 詞條與協定/分流/動效陣列；
  - **預設自動跟隨系統語言**，並於 **「設定 → 一般設定 → 語言」** 新增應用內語言切換（與 Android 13+ 單一應用語言同步，並相容 Android 7–12 與 `:bg` 背景服務通知同步）。

### 🚀 `v1.5.4`

- 🧭 **Meta 智慧分流全面升級（雙規則來源 + 雙模式 + 廣告攔截 + 一鍵更新）**：
  - 預設內建規則來源 **`MetaCubeX/meta-rules-dat`** 從 4 套擴充為 **17 套完整 `.mrs` 規則集**（新增 `apple-cn`、`microsoft@cn`、`google-cn`、`steam@cn`、`category-games@cn`、`category-bank-cn` 優先直連修正，並補齊 `category-ai-!cn`、`gfw`、`geoip/private`、`geoip/telegram`、`geoip/google`、`geoip/netflix` 與可選 `category-ads-all` 廣告攔截）；
  - 新增可選第二規則來源 **`DustinWin/ruleset_geodata`**（15 套精校 `.mrs` 規則，離線自動回退內建 MetaCubeX），新增 **繞過大陸 / GFW 精簡模式** 切換、**封鎖常見廣告網域**（預設關閉）與 **「立即更新分流規則」** 按鈕（透傳 Android 14+ Conscrypt APEX 憑證池）；
  - 修復 `mihomo-dns` FakeDNS 對未收錄國內網域的 `GEOIP,cn` 盲區，加入並發探測去重與純 IPv4 國內網域防 FakeIPv6 劫持保護。
- 📱 **重構「分應用代理」三態自由控制（保留「路由」#1 最高優先順序）**：
  - 取消原版全部應用模式下的清單鎖定，所有應用程式隨時可直接點擊右側彩色標籤一鍵循環切換 **「預設分流 / 繞過直連 / 強制代理」**，或點擊整列彈窗自由選擇；
  - 新增 **「僅看已自訂」** 篩選膠囊與三態即時統計，擴充「一鍵國產直連」名單至 480+ 主流應用程式；
  - 明確三層優先順序：**側邊欄「路由」自訂規則（#1，完整保留可指定任意節點） > 分應用「強制代理」（#2，跳過國內直連強制走目前節點） > Meta 智慧分流（#3）**。
- 📂 **設定頁新增「全部」分頁 & 預設群組支援自由編輯**：
  - 設定頁首位新增 **「全部」** 檢視，匯入單一節點後直接顯示於「全部」下方，不再出現突兀且無法編輯的「未分組」分頁；新增自訂群組或訂閱後自然呈現「全部 | 各群組」，且側邊欄「群組」頁點擊預設群組即可重新命名並編輯排序、選擇器與前置/落地代理。
- ⚡ **修復 HTTP 握手延遲 & URL Test 延遲偏高**：
  - 參考舊版 NekoBox `UrlTestStandard_RTT` 演算法，透過 `httptrace` 量測真實單程 **1-RTT**（`GotFirstResponseByte - WroteHeaders`），並藉由 HTTP/1.1 keep-alive 預熱剝離冷握手（TCP/TLS/協定認證/遠端建連）開銷，底部狀態列連線測速與批次 URL Test 皆恢復真實節點延遲。
- ✨ **液態玻璃五檔視覺與動效強度條（升級預設輕度，拒絕卡頓）**：
  - 「液態果凍動效強度」「彈窗背景毛玻璃模糊」「主題環境流光底色」「清單彈性捲動動效」全面升級為 **關閉 + 1~5 檔視覺化五檔強度條**，毛玻璃與流光支援點擊強度條**即時預覽**；
  - 升級至 `v1.5.4` 後自動遷移：**果凍動效、環境流光、清單彈性捲動預設切至 1 檔「輕度」**（跳過高負擔的逐項入場彈簧、觸控徑向光斑與 3D 傾斜），**彈窗毛玻璃維持 3 檔「目前預設強度」**，並尊重使用者先前手動關閉的項目；
  - 同步消除主畫面 3 層環境流光 GPU 過度繪製、延遲配置光斑 Drawable、最佳化節點與路由清單捲動渲染，並修復多處非同步生命週期、清單多執行緒競態與 SOCKS5 控制碼洩漏，精簡重複更新用戶端程式碼。

### 🚀 `v1.5.3`
- 新安裝預設讓全部應用程式進入 VPN，並在首次連線時啟用 Meta 自動分流；側邊欄「分應用代理」顯示上游來源、規則版本、更新時間與最近檢查時間，並新增 Meta 分流診斷。
- 修復完整自訂設定的 URL Test 規則集保留、相容舊 DNS 逐條規則策略遷移，以及強制應用內更新 SHA-256 驗證。

### 🚀 `v1.5.2`
- ⚡ **URL Test 修復**：消除 `sing-box 1.14` `cache.db` 獨佔檔案鎖死結；補齊 Android 14+ Conscrypt APEX 根憑證池；修復並發 Mihomo 測速 DNS 競態與 L3 通道目標解析。
- 📥 **訂閱 HTTP 用戶端與 DoH 誤匯入提示**：重構 `libcore/http.go` 直連競速引擎並提示誤匯入的 `/dns-query` DoH 網址。
- 📲 **應用內無痛一鍵更新與安裝**：自動比對 ABI、驗證 SHA-256 與套件合法性並直接呼叫系統安裝程式（雙介面完整適配）。

### 🚀 `v1.5.1`
- 重構 URL Test 測速與跨程序 `protect_path` 通道；完整支援 **MASQUE** 協定（HTTP/3、HTTP/2、L4 Proxy、`usque`）；側邊欄新增獨立一級「分應用代理」頁面與 `ip.net.coffee` 檢測入口。

### 🔄 `v1.5.0` 及更早版本
- 支援 `sing-box 1.8–1.13` 舊設定自動遷移至 `1.14+`、預設開啟雙棧 IPv6、修復 Android 12+ 捲動後點擊無回應與 1:1 還原原版 NekoBox 懷舊介面。

---

## 🛠️ 本專案的核心特色與架構

### 1. ⚡ 三核心融合與舊版設定遷移
| 元件 | 目前版本 | 說明 |
|---|---|---|
| 🧱 **sing-box** | `v1.14.4` ([上游](https://github.com/SagerNet/sing-box/releases/tag/v1.14.4)) | 負責 VPN TUN 接管、分流路由、FakeDNS / DNS 路由與原生高效能協定出站；內建增強版 `boxconfig.Normalize`，可遷移常見 `1.8–1.13` 舊設定並原生支援 `1.14+`。 |
| 🚄 **Xray-core** | `v26.11.9` ([上游](https://github.com/XTLS/Xray-core/releases/tag/v26.11.9)) | 透過 `xraybridge` 原生支援 **XHTTP、mKCP、VLESS Encryption、FinalMask、REALITY ML-DSA-65** 等 Xray 專屬能力，亦可透過 `core=xray` 指定執行。 |
| 🦊 **Mihomo (Clash.Meta)** | `v1.19.34` ([上游](https://github.com/MetaCubeX/mihomo/releases/tag/v1.19.34)) | 透過 `mihomobridge` 原生承接 **AmneziaWG、ShadowsocksR、TrustTunnel、Sudoku、ShadowQUIC、MASQUE、Snell、原生 Mieru**、Meta 智慧分流與 Clash 擴充協定，無需外置外掛。 |
| 📊 **MetaCubeXD Web 面板** | `v1.276.0` ([上游](https://github.com/MetaCubeX/metacubexd/releases/tag/v1.276.0)) | 取代舊版 Yacd，提供更現代、適合手機觸控的即時連線監控、分流觀測與節點切換面板。 |

### 2. 🔐 全面協定與訂閱格式支援
- 🛰️ **代理協定**：`SOCKS (4/4a/5)`、`HTTP(S)`、`Shadowsocks (AEAD / 2022)`、`ShadowsocksR (ssr://)`、`VMess`、`VLESS (含 XHTTP / REALITY / Encryption)`、`Trojan`、`Trojan-Go`、`AnyTLS`、`ShadowTLS`、`TUIC v5`、`Hysteria 1/2 (含 pinSHA256)`、`WireGuard`、`AmneziaWG`、`SSH`、`NaïveProxy`、`Snell (v1–v6)`、`Mieru (原生免外掛)`、`TrustTunnel (H2 / QUIC)`、`Sudoku`、`ShadowQUIC`、`MASQUE (H3 / H2 / H3-L4Proxy / usque)`，以及 Clash YAML 擴充的 `Tailscale`、`ZeroTier`、`EasyTier`、`OpenVPN`、`GOST Relay`。
- 📥 **訂閱與匯入格式**：標準分享連結（含 Base64 訂閱與 `masque://`）、Clash / Mihomo YAML、sing-box 出站 JSON（含 1.8–1.14 新舊格式）、Xray 出站 JSON、Cloudflare WARP / `usque` `config.json`、WireGuard / AmneziaWG `.conf` 設定檔。

### 3. ✨ 雙介面體系（Liquid Glass 3.0 液態玻璃 & 1:1 懷舊介面）
- 🫧 **Liquid Glass 3.0**：無邊界沉浸透明狀態列/導覽列、三層雙倒角玻璃卡片、全量 40+ 設定頁方圓玻璃圖示徽章與五檔視覺/動效強度條（果凍動效、毛玻璃模糊、主題流光、彈性捲動皆可獨立微調或關閉）。
- 🕰️ **1:1 懷舊介面**：一鍵還原原版 NekoBox 實色頂欄、經典卡片配色與 Material 元件，完整支援全部 21 套主題色與深淺/純黑模式。

---

## 🏗️ 建置說明（Build）

建置環境：Go 1.27.4、JDK 17、Android SDK 35、Build Tools 35.0.1、NDK r28b。設定好 `ANDROID_HOME` 與 `ANDROID_NDK_HOME` 後：

```sh
# 1. 編譯四架構 Go 核心函式庫 (app/libs/libcore.aar)
cd libcore && ./build.sh && cd ..

# 2. 執行 Android 單元測試
./gradlew :app:testOssDebugUnitTest

# 3. 打包四架構 APK (arm64-v8a / armeabi-v7a / x86_64 / x86)
./gradlew :app:assembleOssDebug
```

若要發佈正式簽章套件，透過 `NEKOBOX_SIGNING_STORE`、`NEKOBOX_SIGNING_STORE_PASSWORD`、`NEKOBOX_SIGNING_KEY_ALIAS`、`NEKOBOX_SIGNING_KEY_PASSWORD` 傳入憑證後執行 `:app:assembleOssDistribution`，並以 `buildScript/verify_github_apks.py` 驗證並產生 `release-manifest.json`。

---

## 🙏 致謝（Acknowledgements & Credits）

本專案基於眾多優秀開源專案二次開發與整合，謹向所有原作者與社群貢獻者致以誠摯感謝 💖：

- ⭐ **原版專案**：[MatsuriDayo / NekoBoxForAndroid](https://github.com/MatsuriDayo/NekoBoxForAndroid)
- 📱 **Android 基礎架構**：[SagerNet / SagerNet](https://github.com/SagerNet/SagerNet)、[shadowsocks / shadowsocks-android](https://github.com/shadowsocks/shadowsocks-android)
- ⚙️ **代理核心引擎**：[SagerNet / sing-box](https://github.com/SagerNet/sing-box)、[XTLS / Xray-core](https://github.com/XTLS/Xray-core) & [XTLS / libXray](https://github.com/XTLS/libXray)、[MetaCubeX / mihomo](https://github.com/MetaCubeX/mihomo)
- 🖥️ **面板與規則集**：[MetaCubeX / metacubexd](https://github.com/MetaCubeX/metacubexd)、[MetaCubeX / meta-rules-dat](https://github.com/MetaCubeX/meta-rules-dat)、[DustinWin / ruleset_geodata](https://github.com/DustinWin/ruleset_geodata)

📜 本專案持續遵循 **GNU General Public License v3.0 (GPL-3.0)** 開源授權條款。

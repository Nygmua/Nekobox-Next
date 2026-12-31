# 🐱 Nekobox-Next

> [!IMPORTANT]
> This is the independently maintained [Nygmua/Nekobox-Next](https://github.com/Nygmua/Nekobox-Next) fork. Downloads and in-app updates now use this repository.
> The package ID remains `shixiaoheia.nekobox.next`, but the release signing key has changed. **Back up your settings, uninstall the old maintainer's build, then install this fork and restore your backup.** In-place updates from old signed builds are not supported.
> Older signing fingerprints and upgrade promises below are historical upstream notes, not guarantees for this fork. Mihomo uses a pinned Alpha commit; arm64 builds and basic node tests passed, but full VPN/UDP, network switching and other ABIs are not yet fully verified. See [validation status](docs/CORE-UPGRADE.md) and [release setup](docs/RELEASING.md).

<p align="center">
  <a href="README.md">简体中文</a> |
  <a href="README.zh-TW.md">繁體中文</a> |
  <a href="README.en.md">English</a> |
  <strong>Русский</strong> |
  <a href="README.fa.md">فارسی</a>
</p>

[![API](https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat)](https://developer.android.com/about/versions/nougat)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-orange.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![GitHub Releases](https://img.shields.io/github/v/release/Nygmua/Nekobox-Next?label=Release&style=flat)](https://github.com/Nygmua/Nekobox-Next/releases)

> [!NOTE]
> **Historical upstream migration (v1.6.0), not current fork installation instructions.**
> The old channel migrated from `moe.nb4a.debug` to `shixiaoheia.nekobox.next`. Its signing key and upgrade promises do not apply to this fork. Follow the notice at the top and [release setup](docs/RELEASING.md).

**Nekobox-Next** — это **трёхъядерный прокси-клиент для Android** (Android 7.0+ / API 24–35), являющийся глубоким развитием оригинального [NekoBox for Android](https://github.com/MatsuriDayo/NekoBoxForAndroid). Сохраняя лёгкость и скорость оригинала, проект объединяет закреплённые версии ядер **sing-box + Xray-core + Mihomo (Clash.Meta)** и веб-панель **MetaCubeXD**, поддерживает **🔄 миграцию старых конфигураций sing-box**, **🌐 IPv6 по умолчанию (с возможностью отключения)**, **🧭 умную маршрутизацию Meta + 3-режимное разделение по приложениям**, а также мгновенное переключение между **✨ Liquid Glass 3.0** и **🎨 классическим интерфейсом 1:1**.

> **Обновление `v1.6.0`**: переход на независимый официальный ID пакета **`shixiaoheia.nekobox.next`** и собственный релизный сертификат (100% параллельная установка с оригиналом + исправлены ярлыки лаунчера), а также добавлена **лёгкая тихая автопроверка обновлений при запуске** (только на переднем плане, не чаще раза в 24 часа, без фонового расхода батареи, с кнопкой «Пропустить эту версию»).

## 📦 Скачивание и установка

- 🔗 **Официальные сборки**: скачивайте APK на странице [GitHub Releases](https://github.com/Nygmua/Nekobox-Next/releases) или сразу в [последнем релизе (Latest)](https://github.com/Nygmua/Nekobox-Next/releases/latest).
- 📱 **Выбор архитектуры (ABI)**:
  - `arm64-v8a`: подавляющее большинство современных Android-смартфонов (⭐ **Рекомендуется**)
  - `armeabi-v7a`: старые 32-битные устройства ARM
  - `x86_64` / `x86`: эмуляторы Android, WSA и планшеты x86
- ⬆️ **Fork upgrades**: Back up and uninstall old-maintainer builds before installing this fork. In-place updates require the same package ID and signing key, and a higher version code. See [release setup](docs/RELEASING.md).

---

## 📝 История изменений (Changelog)

### 🚀 `v1.6.0` (Последняя стабильная версия)

- 🏷️ **Независимый ID пакета и собственный релизный сертификат подписи**:
  - Официальный ID пакета изменён на **`shixiaoheia.nekobox.next`** (без суффикса `.debug` и debug-флага); отладочные сборки используют `shixiaoheia.nekobox.next.debug`, что исключает любые конфликты с оригиналом.
  - Выпущен собственный 27-летний релизный сертификат RSA-4096 (`CN=Nekobox-Next, OU=Release, O=shixiaoheia, C=CN`, SHA-256: `ef071e82f27cc7ed1aa47dd3b3708ef5af5cb7bd917af88ef0a5d2c3d2719def`) вместо старого `debug.keystore`.
  - Исправлены все 4 ярлыка быстрого запуска (`shortcuts.xml`) для релизных и debug-сборок и обновлён скрипт проверки `verify_github_apks.py`.
- 🔔 **Лёгкая тихая автопроверка обновлений при открытии (без расхода батареи в фоне)**:
  - В разделе **«Настройки → Общие»** добавлен переключатель **«Автоматически проверять обновления»** (включён по умолчанию, адаптирован под Liquid Glass 3.0, классический интерфейс и все 5 языков).
  - Выполняется асинхронно через ~2 секунды после перехода главного экрана на передний план не чаще **одного раза в 24 часа** (неудачные попытки тоже учитываются в паузе и проходят бесшумно); при сворачивании запрос сразу отменяется, **никаких фоновых служб, будильников и периодического опроса**.
  - Использует встроенный контроллер обновлений (прогресс загрузки, проверка SHA-256, вызов установщика) и добавляет кнопку **«Пропустить эту версию»** без влияния на ручную проверку.

### 🚀 `v1.5.5`

- 🔋 **Архитектура энергосбережения без потерь и раздел «Энергосбережение» в боковом меню (без урезания 1–2 Гбит/с скорости)**:
  - В боковом меню между **«Маршруты»** и **«Настройки»** добавлен отдельный раздел **«Энергосбережение»** (адаптирован под Liquid Glass 3.0 и классический интерфейс) с общим переключателем, индикатором статуса, **4 управляемыми параметрами (вкл. по умолчанию)** и обзором **4 постоянно активных оптимизаций ядра**.
  - **4 переключателя энергосбережения (включены по умолчанию)**:
    1. **Стек TUN с ядерным TCP (`Mixed` по умолчанию)**: TCP обрабатывается ядром Linux, UDP/QUIC — через gVisor, снижая нагрузку на ЦП и нагрев при полной гигабитной скорости (можно вернуть `gVisor` в один клик).
    2. **Определение процессов по требованию (`find_process`)**: обращается к системному `ConnectivityManager` только при наличии правил по пакетам/UID или принудительного прокси (отключите, чтобы видеть имена приложений для всех подключений в диагностике Meta).
    3. **Пауза опроса трафика при выключенном экране**: полностью приостанавливает ежесекундный цикл статистики в фоне при погашенном экране (вместо 3600 пустых пробуждений в час — 0) и мгновенно обновляет итоги при возврате.
    4. **Сон ядра в режиме Doze**: связывает `box.sleep()` / `box.wake()` с режимом глубокого сна Android Doze, приостанавливая фоновые таймеры ядра без разрыва VPN.
  - **4 постоянно активные оптимизации ядра**: все ядра ЦП остаются доступны для 1–2 Гбит/с пиков + настройка лимита памяти/GC Go + устранение двойной компиляции `.mrs` при запуске; 256-слотовый кэш `UID → пакет` на стороне Go; ограниченный O(1)-кэш частых доменов Meta; дедупликация текста уведомлений и отправка только изменившихся счётчиков трафика.
  - **📊 Теоретическая экономия заряда (без потери скорости и функций)**:
    - **Ожидание с выключенным экраном / ночью**: снижение фоновых пробуждений и расхода приложения примерно на **50%–75%**;
    - **Активный веб-сёрфинг и видео**: снижение нагрузки ЦП прокси и системного IPC примерно на **25%–40%**, заметно меньше нагрев;
    - **Итоговая автономность смартфона за день**: дополнительно **~5%–12%** заряда при постоянно включённом VPN.
- 🌍 **Полная 5-язычная локализация и «Системный язык» по умолчанию**:
  - Полностью переведены и адаптированы под локальную терминологию все 730+ строк и списков для **简体中文, 繁體中文, English, Русский и فارسی (с полноценным RTL)**.
  - По умолчанию приложение автоматически **следует языку системы**, а в **«Настройки → Общие → Язык»** добавлен встроенный выбор языка (синхронизация с настройками языков Android 13+ и локализация сервиса `:bg` на Android 7–12).

### 🚀 `v1.5.4`

- 🧭 **Крупное обновление умной маршрутизации Meta (2 источника + 2 режима + блокировка рекламы + ручное обновление)**:
  - Встроенные правила **`MetaCubeX/meta-rules-dat`** расширены с 4 до **17 полных наборов `.mrs`** (приоритетный прямой маршрут для `apple-cn`, `microsoft@cn`, `google-cn`, `steam@cn`, `category-games@cn`, `category-bank-cn`, а также `category-ai-!cn`, `gfw`, `geoip/private`, `geoip/telegram`, `geoip/google`, `geoip/netflix` и опциональный `category-ads-all`).
  - Добавлен второй источник правил **`DustinWin/ruleset_geodata`** (15 отборных наборов `.mrs` с автооткатом на встроенный MetaCubeX при отсутствии сети), режимы **«Обход Китая / Список GFW»**, переключатель **блокировки рекламы** (выкл. по умолчанию) и кнопка **«Обновить правила сейчас»** (с поддержкой корневых сертификатов Conscrypt APEX на Android 14+).
  - Устранена слепая зона FakeDNS (`GEOIP,cn`) в `mihomo-dns`, добавлена дедупликация параллельных DNS-проверок и защита от подмены FakeIPv6 для доменов, доступных только по IPv4.
- 📱 **Трёхрежимный «Прокси по приложениям» (пользовательская «Маршрутизация» остаётся приоритетом №1)**:
  - Снята блокировка списка в стандартном режиме: нажмите на цветной бейдж справа, чтобы переключить приложение между **«Авто / В обход / Всегда прокси»**, либо нажмите на строку для выбора в меню.
  - Добавлен фильтр **«Только изменённые»**, счётчик по 3 состояниям и расширенный список прямых приложений (480+).
  - Строгий приоритет уровней: **Пользовательские правила в «Маршрутизации» (#1, с привязкой к любому узлу) > «Всегда прокси» для приложения (#2) > Автомаршрутизация Meta (#3)**.
- 📂 **Вкладка «Все» и редактирование группы по умолчанию**:
  - На первом месте экрана конфигураций появилась вкладка **«Все»**: одиночные импортированные узлы сразу отображаются там без неудобной нередактируемой вкладки «Без группы». В разделе «Группы» группу по умолчанию теперь можно переименовывать и настраивать.
- ⚡ **Исправлен завышенный пинг HTTP и URL Test**:
  - Алгоритм в `libcore/internal/urltest` приведён к классическому `UrlTestStandard_RTT` из оригинального NekoBox: с помощью `httptrace` измеряется чистый **1-RTT** (`GotFirstResponseByte - WroteHeaders`) с прогревом HTTP/1.1 keep-alive без учёта холодного TCP/TLS-рукопожатия.
- ✨ **5-уровневые шкалы Liquid Glass и оптимизация плавности**:
  - **Интенсивность «жидкого желе»**, **размытие фона диалогов (Android 12+, живой предпросмотр)**, **фоновое свечение темы (живой предпросмотр)** и **упругая прокрутка списков** переведены на визуальные **5-уровневые шкалы (+ Выкл.)**.
  - При обновлении до `v1.5.4` анимации желе, свечение и прокрутка автоматически переключаются на **уровень 1 (Лёгкий)** для максимальной плавности без лагов, а размытие окон остаётся на **уровне 3 (Стандарт)**; ранее отключённые опции сохраняются выключенными.
  - Устранена тройная перерисовка фонового градиента в `MainActivity`, внедрено ленивое выделение эффектов касания, ускорена прокрутка списков серверов и правил, исправлены гонки потоков, утечка сокета SOCKS5 и дублирование сетевого кода обновлений.

### 🚀 `v1.5.3`
- Автомаршрутизация Meta и охват всех приложений включены по умолчанию при чистой установке; добавлены статусы приложений VPN, журнал диагностики Meta, сохранение `rule_set` при URL Test полных конфигов и обязательная проверка SHA-256 при обновлении в приложении.

### 🚀 `v1.5.2`
- ⚡ **Исправления URL Test**: устранена блокировка файла `cache.db` в `sing-box 1.14`, добавлены корневые сертификаты Android 14+ Conscrypt APEX, исправлены параллельные тесты Mihomo и L3-туннелей (WireGuard / AmneziaWG / MASQUE).
- 📥 **Надёжное обновление подписок** и предупреждение при случайном импорте DoH-ссылок (`/dns-query`).
- 📲 **Встроенное обновление приложения** с проверкой SHA-256 и установкой через `FileProvider`.

### 🚀 `v1.5.1` и ранее
- Полная поддержка **MASQUE** (`h3` / `h2` / `h3-l4proxy` / `usque`), выделенный раздел «Прокси по приложениям» с проверкой `ip.net.coffee`, миграция конфигов `sing-box 1.8–1.13 → 1.14+`, IPv6 по умолчанию, исправление кликов после прокрутки на Android 12+ и 1:1 классический интерфейс.

---

## 🛠️ Архитектура и возможности

### 1. ⚡ Трёхъядерная архитектура
| Компонент | Версия | Назначение |
|---|---|---|
| 🧱 **sing-box** | `v1.14.4` ([релиз](https://github.com/SagerNet/sing-box/releases/tag/v1.14.4)) | VPN TUN, маршрутизация, FakeDNS / DNS-правила, нативные быстрые протоколы и авто-миграция конфигов `1.8–1.13` → `1.14+`. |
| 🚄 **Xray-core** | `v26.11.9` ([релиз](https://github.com/XTLS/Xray-core/releases/tag/v26.11.9)) | Нативная поддержка **XHTTP, mKCP, VLESS Encryption, FinalMask, REALITY ML-DSA-65** и выбор `core=xray` по параметру ссылки. |
| 🦊 **Mihomo (Clash.Meta)** | `v1.19.34` ([релиз](https://github.com/MetaCubeX/mihomo/releases/tag/v1.19.34)) | Встроенная поддержка **AmneziaWG, ShadowsocksR, TrustTunnel, Sudoku, ShadowQUIC, MASQUE, Snell, Mieru**, умной маршрутизации Meta и протоколов Clash без внешних плагинов. |
| 📊 **MetaCubeXD** | `v1.276.0` ([релиз](https://github.com/MetaCubeX/metacubexd/releases/tag/v1.276.0)) | Современная веб-панель мониторинга соединений, трафика и переключения узлов. |

### 2. 🔐 Поддерживаемые протоколы и форматы
- 🛰️ **Протоколы**: `SOCKS (4/4a/5)`, `HTTP(S)`, `Shadowsocks (AEAD / 2022)`, `ShadowsocksR (ssr://)`, `VMess`, `VLESS (XHTTP / REALITY / Encryption)`, `Trojan`, `Trojan-Go`, `AnyTLS`, `ShadowTLS`, `TUIC v5`, `Hysteria 1/2 (pinSHA256)`, `WireGuard`, `AmneziaWG`, `SSH`, `NaïveProxy`, `Snell (v1–v6)`, `Mieru`, `TrustTunnel (H2 / QUIC)`, `Sudoku`, `ShadowQUIC`, `MASQUE (H3 / H2 / H3-L4Proxy / usque)`, а также Clash YAML (`Tailscale`, `ZeroTier`, `EasyTier`, `OpenVPN`, `GOST Relay`).
- 📥 **Форматы импорта**: стандартные URI-ссылки (включая Base64-подписки и `masque://`), Clash / Mihomo YAML, sing-box JSON (`1.8–1.14`), Xray JSON, Cloudflare WARP / `usque` `config.json`, WireGuard / AmneziaWG `.conf`.

### 3. ✨ Два стиля интерфейса (Liquid Glass 3.0 и Классический 1:1)
- 🫧 **Liquid Glass 3.0**: полупрозрачные стеклянные панели и карточки, более 40 иконок-бейджей в настройках и 5-уровневая настройка анимаций, размытия, свечения и прокрутки.
- 🕰️ **Классический интерфейс 1:1**: переключение в один клик в разделе **Настройки → Интерфейс и анимации → Классический вид** с поддержкой всех 21 цветовых тем, тёмного и AMOLED-режимов.

---

## 🏗️ Сборка из исходного кода

Инструменты: Go 1.27.4, JDK 17, Android SDK 35, Build Tools 35.0.1, NDK r28b. После настройки `ANDROID_HOME` и `ANDROID_NDK_HOME`:

```sh
# 1. Сборка 4-ABI библиотеки ядер Go (app/libs/libcore.aar)
cd libcore && ./build.sh && cd ..

# 2. Запуск модульных тестов Android
./gradlew :app:testOssDebugUnitTest

# 3. Сборка debug APK для 4 архитектур (arm64-v8a / armeabi-v7a / x86_64 / x86)
./gradlew :app:assembleOssDebug
```

Для подписанной релизной сборки укажите `NEKOBOX_SIGNING_STORE`, `NEKOBOX_SIGNING_STORE_PASSWORD`, `NEKOBOX_SIGNING_KEY_ALIAS`, `NEKOBOX_SIGNING_KEY_PASSWORD`, запустите `./gradlew :app:assembleOssDistribution` и выполните проверку через `buildScript/verify_github_apks.py`.

---

## 🙏 Благодарности (Acknowledgements & Credits)

Проект создан на основе выдающихся открытых проектов сообщества 💖:

- ⭐ **Оригинальный проект**: [MatsuriDayo / NekoBoxForAndroid](https://github.com/MatsuriDayo/NekoBoxForAndroid)
- 📱 **База Android**: [SagerNet / SagerNet](https://github.com/SagerNet/SagerNet), [shadowsocks / shadowsocks-android](https://github.com/shadowsocks/shadowsocks-android)
- ⚙️ **Ядра прокси**: [SagerNet / sing-box](https://github.com/SagerNet/sing-box), [XTLS / Xray-core](https://github.com/XTLS/Xray-core) и [XTLS / libXray](https://github.com/XTLS/libXray), [MetaCubeX / mihomo](https://github.com/MetaCubeX/mihomo)
- 🖥️ **Веб-панель и базы правил**: [MetaCubeX / metacubexd](https://github.com/MetaCubeX/metacubexd), [MetaCubeX / meta-rules-dat](https://github.com/MetaCubeX/meta-rules-dat), [DustinWin / ruleset_geodata](https://github.com/DustinWin/ruleset_geodata)

📜 Распространяется по лицензии **GNU General Public License v3.0 (GPL-3.0)**.

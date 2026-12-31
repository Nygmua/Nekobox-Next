<div dir="rtl">

# 🐱 Nekobox-Next

> [!IMPORTANT]
> This is the independently maintained [Nygmua/Nekobox-Next](https://github.com/Nygmua/Nekobox-Next) fork. Downloads and in-app updates now use this repository.
> The package ID remains `shixiaoheia.nekobox.next`, but the release signing key has changed. **Back up your settings, uninstall the old maintainer's build, then install this fork and restore your backup.** In-place updates from old signed builds are not supported.
> Older signing fingerprints and upgrade promises below are historical upstream notes, not guarantees for this fork. Mihomo uses a pinned Alpha commit; arm64 builds and basic node tests passed, but full VPN/UDP, network switching and other ABIs are not yet fully verified. See [validation status](docs/CORE-UPGRADE.md) and [release setup](docs/RELEASING.md).

<p align="center" dir="ltr">
  <a href="README.md">简体中文</a> |
  <a href="README.zh-TW.md">繁體中文</a> |
  <a href="README.en.md">English</a> |
  <a href="README.ru.md">Русский</a> |
  <strong>فارسی</strong>
</p>

<p align="center" dir="ltr">
  <a href="https://developer.android.com/about/versions/nougat"><img src="https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat" alt="API"></a>
  <a href="https://www.gnu.org/licenses/gpl-3.0"><img src="https://img.shields.io/badge/license-GPL--3.0-orange.svg" alt="License: GPL-3.0"></a>
  <a href="https://github.com/Nygmua/Nekobox-Next/releases"><img src="https://img.shields.io/github/v/release/Nygmua/Nekobox-Next?label=Release&style=flat" alt="GitHub Releases"></a>
</p>

> [!NOTE]
> **Historical upstream migration (v1.6.0), not current fork installation instructions.**
> The old channel migrated from `moe.nb4a.debug` to `shixiaoheia.nekobox.next`. Its signing key and upgrade promises do not apply to this fork. Follow the notice at the top and [release setup](docs/RELEASING.md).

**Nekobox-Next** یک **کلاینت پروکسی سه‌هسته‌ای برای اندروید** (اندروید 7.0 به بالا / API 24–35) است که بر پایه پروژه اصلی [NekoBox for Android](https://github.com/MatsuriDayo/NekoBoxForAndroid) به‌صورت عمیق توسعه و ارتقا یافته است. این برنامه ضمن حفظ سبکی و سرعت نسخه اصلی، نسخه‌های ثابت سه هسته **sing-box + Xray-core + Mihomo (Clash.Meta)** و داشبورد وب **MetaCubeXD** را یکپارچه کرده و امکاناتی مانند **🔄 مهاجرت خودکار کانفیگ‌های قدیمی sing-box**، **🌐 فعال‌سازی پیش‌فرض IPv6 (قابل غیرفعال‌سازی)**، **🧭 مسیریابی هوشمند Meta + پروکسی سه‌حالته برای هر برنامه** و جابه‌جایی آنی بین **✨ رابط شیشه‌ای Liquid Glass 3.0** و **🎨 رابط کلاسیک ۱:۱** را ارائه می‌دهد.

> **به‌روزرسانی `v1.6.0`**: مهاجرت به شناسه بسته رسمی مستقل **`shixiaoheia.nekobox.next`** و گواهی امضای رسمی اختصاصی (نصب هم‌زمان بدون تداخل در کنار نسخه اصلی + رفع مشکل میانبرهای لانچر)، همراه با افزودن **بررسی خودکار و سبک به‌روزرسانی هنگام باز کردن برنامه** (فقط در پیش‌زمینه، حداکثر هر ۲۴ ساعت یک‌بار، بدون مصرف باتری در پس‌زمینه و با گزینه «نادیده گرفتن این نسخه»).

## 📦 دانلود و نصب

- 🔗 **دانلود رسمی**: فایل APK را از بخش [GitHub Releases](https://github.com/Nygmua/Nekobox-Next/releases) یا مستقیماً از [آخرین نسخه (Latest)](https://github.com/Nygmua/Nekobox-Next/releases/latest) دریافت کنید.
- 📱 **انتخاب معماری دستگاه (ABI)**:
  - `arm64-v8a`: مناسب تقریباً تمام گوشی‌های اندرویدی جدید (⭐ **پیشنهادی**)
  - `armeabi-v7a`: گوشی‌های قدیمی‌تر ۳۲ بیتی ARM
  - `x86_64` / `x86`: شبیه‌سازهای اندروید، WSA یا تبلت‌های x86
- ⬆️ **Fork upgrades**: Back up and uninstall old-maintainer builds before installing this fork. In-place updates require the same package ID and signing key, and a higher version code. See [release setup](docs/RELEASING.md).

---

## 📝 تغییرات نسخه‌های اخیر (Changelog)

### 🚀 `v1.6.0` (آخرین نسخه پایدار)

- 🏷️ **شناسه بسته رسمی مستقل و گواهی امضای اختصاصی**:
  - تغییر شناسه بسته نسخه رسمی به **`shixiaoheia.nekobox.next`** (بدون پسوند `.debug` و غیرقابل اشکال‌زدایی) و اختصاص `shixiaoheia.nekobox.next.debug` برای نسخه‌های آزمایشی جهت هم‌زیستی کامل بدون تداخل با نسخه‌های اصلی؛
  - صدور گواهی امضای رسمی اختصاصی RSA-4096 با اعتبار ۲۷ ساله (`CN=Nekobox-Next, OU=Release, O=shixiaoheia, C=CN` با اثر انگشت `ef071e82f27cc7ed1aa47dd3b3708ef5af5cb7bd917af88ef0a5d2c3d2719def`) و کنار گذاشتن `debug.keystore` قدیمی؛
  - اصلاح هر ۴ میانبر لانچر (`shortcuts.xml`) برای نسخه‌های رسمی و آزمایشی و به‌روزرسانی اسکریپت اعتبارسنجی `verify_github_apks.py`.
- 🔔 **بررسی خودکار و بی‌صدای به‌روزرسانی هنگام اجرا (بدون مصرف باتری پس‌زمینه)**:
  - افزودن کلید پیش‌فرض فعال **«بررسی خودکار به‌روزرسانی‌ها»** در مسیر **«تنظیمات ← عمومی»** (هماهنگ با Liquid Glass 3.0، ظاهر کلاسیک و هر ۵ زبان)؛
  - تنها ۲ ثانیه پس از باز شدن صفحه اصلی در پیش‌زمینه و حداکثر **یک‌بار در هر ۲۴ ساعت** نسخه پایدار جدید را بررسی می‌کند (خطاهای شبکه نیز بدون مزاحمت در بازه انتظار لحاظ می‌شوند) و هنگام خروج از پیش‌زمینه درخواست فوراً لغو می‌شود — **بدون هیچ سرویس پس‌زمینه، زنگ هشدار یا چرخه تکرار**؛
  - استفاده مجدد از کنترلر نصب درون‌برنامه‌ای (نوار پیشرفت، بررسی SHA-256، هدایت مجوز نصب و نصب یک‌لمسی) همراه با دکمه **«نادیده گرفتن این نسخه»** بدون تأثیر بر بررسی دستی.

### 🚀 `v1.5.5`

- 🔋 **معماری بهینه‌سازی باتری بدون افت سرعت و بخش جدید «ذخیره انرژی» در منوی کناری (حفظ کامل سرعت ۱ تا ۲ گیگابیت)**:
  - افزودن صفحه مستقل **«ذخیره انرژی»** در منوی کناری بین **«مسیریابی»** و **«تنظیمات»** (کاملاً هماهنگ با Liquid Glass 3.0 و ظاهر کلاسیک) شامل کلید اصلی، نشانگر زنده وضعیت، **۴ کلید قابل کنترل (به‌طور پیش‌فرض فعال)** و نمایش **۴ بهینه‌سازی همیشه فعال هسته**.
  - **۴ کلید پیش‌فرض فعال برای صرفه‌جویی در باتری**:
    1. **پشته TUN بهینه با هسته سیستم (پیش‌فرض `Mixed`)**: ترافیک TCP در هسته لینوکس و UDP/QUIC در gVisor پردازش می‌شود که ضمن کاهش چشمگیر مصرف CPU و داغ شدن گوشی، حداکثر سرعت گیگابیتی را حفظ می‌کند (امکان بازگشت آنی به `gVisor`).
    2. **تشخیص هوشمند برنامه متصل (`find_process`)**: تنها زمانی که قانون بسته/UID یا پروکسی اجباری فعال باشد به سیستم استعلام می‌زند و تماس‌های بین‌فرآیندی را به‌شدت کاهش می‌دهد (با خاموش کردن، نام همه برنامه‌ها در عیب‌یابی Meta نمایش داده می‌شود).
    3. **توقف سنجش ترافیک هنگام خاموشی صفحه**: در زمان خاموش بودن صفحه و پس‌زمینه، حلقه ثانیه‌ای آمار را کاملاً متوقف می‌کند (حذف ۳۶۰۰ بیدارباش بی‌مورد در ساعت) و هنگام بازگشت فوراً آمار کل را به‌روز می‌کند.
    4. **خواب عمیق هسته در حالت Doze**: اتصال `box.sleep()` و `box.wake()` به چرخه خواب عمیق اندروید برای توقف زمان‌سنج‌های داخلی هسته و بیداری آنی بدون قطع شدن VPN.
  - **۴ بهینه‌سازی همیشه فعال در لایه هسته**: آزاد ماندن تمام هسته‌های CPU برای تست‌های ۱ و ۲ گیگابیتی + تنظیم سقف حافظه و GC در Go + حذف کامپایل دوباره قوانین `.mrs` هنگام شروع؛ حافظه نهان ۲۵۶بخشی `UID → بسته` در Go؛ حافظه نهان O(1) برای دامنه‌های پرتکرار Meta؛ حذف بازترسیم تکراری اعلان و ارسال فقط تغییرات ترافیک به رابط کاربری.
  - **📊 صرفه‌جویی نظری باتری (بدون هیچ افت سرعت یا قابلیت)**:
    - **حالت آماده به‌کار (صفحه خاموش / شبانه)**: کاهش حدود **۵۰٪ تا ۷۵٪** در بیدارباش‌ها و مصرف پس‌زمینه برنامه؛
    - **استفاده فعال روزانه (وب‌گردی و استریم ویدیو)**: کاهش حدود **۲۵٪ تا ۴۰٪** مصرف CPU پروکسی و داغی کمتر دستگاه؛
    - **عمر باتری کل گوشی در طول روز**: حدود **۵٪ تا ۱۲٪** شارژدهی بیشتر هنگام روشن بودن مداوم VPN.
- 🌍 **بومی‌سازی کامل ۵ زبانه با پیش‌فرض «مطابق با سیستم»**:
  - تکمیل و ویرایش بومی بیش از ۷۳۰ رشته و فهرست برای **چینی ساده، چینی سنتی، انگلیسی، روسی و فارسی (با پشتیبانی کامل از چیدمان راست‌به‌چپ RTL)**.
  - زبان برنامه به‌صورت پیش‌فرض **مطابق با زبان سیستم** است و در مسیر **«تنظیمات ← عمومی ← زبان برنامه»** می‌توانید آن را مستقیماً تغییر دهید (هماهنگ با تنظیمات زبان هر برنامه در اندروید ۱۳ به بالا و پشتیبانی از سرویس پس‌زمینه در اندروید ۷ تا ۱۲).

### 🚀 `v1.5.4`

- 🧭 **ارتقای جامع مسیریابی هوشمند Meta (دو منبع قوانین + دو حالت + مسدودسازی تبلیغات + به‌روزرسانی دستی)**:
  - قوانین داخلی **`MetaCubeX/meta-rules-dat`** از ۴ مجموعه به **۱۷ مجموعه کامل `.mrs`** گسترش یافت (شامل قوانین اتصال مستقیم اولویت‌دار، `category-ai-!cn`، `gfw`، `geoip/private`، `geoip/telegram`، `geoip/google`، `geoip/netflix` و گزینه اختیاری مسدودسازی تبلیغات `category-ads-all`).
  - افزودن منبع قوانین دوم **`DustinWin/ruleset_geodata`** (۱۵ مجموعه آنلاین با بازگشت خودکار به قوانین داخلی هنگام قطعی اینترنت)، انتخاب بین دو حالت مسیریابی، کلید **مسدودسازی دامنه‌های تبلیغاتی** (پیش‌فرض خاموش) و دکمه **«به‌روزرسانی فوری قوانین»** با پشتیبانی از گواهی‌های Conscrypt APEX در اندروید ۱۴ به بالا.
  - رفع نقطه کور FakeDNS در `mihomo-dns`، حذف درخواست‌های تکراری هم‌زمان DNS و جلوگیری از ربوده‌شدن دامنه‌های مستقیمِ صرفاً IPv4 توسط FakeIPv6.
- 📱 **بازطراحی «پروکسی هر برنامه» با کنترل سه‌حالته (حفظ اولویت اول برای قوانین مسیریابی دستی)**:
  - حذف قفل لیست برنامه‌ها: کافی است روی برچسب رنگی هر برنامه بزنید تا بین **«خودکار / عبور مستقیم (Bypass) / پروکسی اجباری»** جابه‌جا شوید یا با لمس ردیف، حالت دلخواه را انتخاب کنید.
  - افزودن فیلتر **«فقط سفارشی‌شده‌ها»** و شمارنده زنده سه‌حالته.
  - ترتیب اولویت شفاف و ثابت: **قوانین سفارشی بخش «مسیریابی» (#1 با قابلیت تعیین سرور اختصاصی) > «پروکسی اجباری» برنامه (#2) > مسیریابی هوشمند Meta (#3)**.
- 📂 **افزودن تب «همه» (All) و امکان ویرایش گروه پیش‌فرض**:
  - تب **«همه»** در ابتدای صفحه پیکربندی اضافه شد تا سرورهای واردشده به‌جای نمایش در تب غیرقابل‌ویرایش «بدون گروه»، به‌صورت مرتب نمایش داده شوند؛ همچنین در بخش «گروه‌ها» می‌توانید گروه پیش‌فرض را تغییر نام دهید و ویرایش کنید.
- ⚡ **رفع مشکل پینگ بالای HTTP و URL Test**:
  - الگوریتم `libcore/internal/urltest` مطابق `UrlTestStandard_RTT` در نسخه کلاسیک NekoBox بازنویسی شد و با استفاده از `httptrace` و گرم‌کردن اتصال HTTP/1.1 keep-alive، تأخیر واقعی **1-RTT** (`GotFirstResponseByte - WroteHeaders`) را بدون احتساب دست‌دادن اولیه TCP/TLS اندازه‌گیری می‌کند.
- ✨ **نوارهای شدت ۵مرحله‌ای Liquid Glass و بهینه‌سازی روانی برنامه**:
  - تنظیمات **شدت انیمیشن ژله‌ای**، **تاری شیشه‌ای پس‌زمینه پنجره‌ها (اندروید ۱۲+ با پیش‌نمایش زنده)**، **درخشش محیطی تم (با پیش‌نمایش زنده)** و **اسکرول کشسان لیست‌ها** به انتخابگر تصویری **خاموش + ۵ سطح شدت** ارتقا یافتند.
  - هنگام ارتقا به `v1.5.4`، انیمیشن ژله‌ای، درخشش محیطی و اسکرول کشسان به‌طور خودکار روی **سطح ۱ (سبک)** تنظیم می‌شوند تا هیچ‌گونه افت فریم یا لگ ایجاد نشود و تاری شیشه‌ای روی **سطح ۳ (استاندارد فعلی)** باقی می‌ماند (تنظیماتی که قبلاً خاموش کرده باشید همچنان خاموش می‌مانند).
  - حذف رسم تکراری سه‌لایه پس‌زمینه در `MainActivity`، تخصیص تنبل (Lazy) جلوه‌های لمس، بهبود شدید سرعت اسکرول لیست سرورها و قوانین، رفع چند خطای هم‌زمانی و نشت سوکت SOCKS5، و ساده‌سازی کد بخش به‌روزرسانی.

### 🚀 `v1.5.3`
- نمایش وضعیت VPN برای هر برنامه و بخش عیب‌یابی اتصالات اخیر Meta، حفظ `rule_set`های DNS در تست سرعت کانفیگ‌های کامل سفارشی، مهاجرت دقیق قوانین DNS قدیمی و الزام بررسی SHA-256 برای نصب درون‌برنامه‌ای.

### 🚀 `v1.5.2`
- ⚡ رفع تداخل قفل `cache.db` در `sing-box 1.14` هنگام تست سرعت، افزودن مخزن گواهی‌های Conscrypt APEX اندروید ۱۴+ و رفع خطاهای تست هم‌زمان تونل‌های L3 (مانند WireGuard / AmneziaWG / MASQUE).
- 📥 بازنویسی کلاینت HTTP اشتراک‌ها و تشخیص اشتباه واردکردن لینک DoH (`/dns-query`) به‌جای لینک اشتراک.
- 📲 افزودن سیستم به‌روزرسانی و نصب مستقیم درون‌برنامه‌ای با تأیید SHA-256.

### 🚀 `v1.5.1` و نسخه‌های قبلی
- پشتیبانی کامل از پروتکل **MASQUE** (`h3` / `h2` / `h3-l4proxy` / `usque`)، انتقال «پروکسی هر برنامه» به منوی اصلی کنار تست IP، مهاجرت خودکار کانفیگ‌های `sing-box 1.8–1.13` به `1.14+`، فعال‌سازی پیش‌فرض IPv6 و ارائه رابط کلاسیک ۱:۱.

---

## 🛠️ معماری سه‌هسته‌ای و امکانات کلیدی

### 1. ⚡ موتور سه‌هسته‌ای
| بخش | نسخه فعلی | نقش و کاربرد |
|---|---|---|
| 🧱 **sing-box** | `v1.14.4` ([منبع](https://github.com/SagerNet/sing-box/releases/tag/v1.14.4)) | مدیریت TUN وی‌پی‌ان، مسیریابی، FakeDNS / DNS و پروتکل‌های پرسرعت بومی همراه با مبدل `boxconfig.Normalize` برای سازگاری کانفیگ‌های قدیمی `1.8–1.13` با `1.14+`. |
| 🚄 **Xray-core** | `v26.11.9` ([منبع](https://github.com/XTLS/Xray-core/releases/tag/v26.11.9)) | پشتیبانی بومی از **XHTTP، mKCP، VLESS Encryption، FinalMask و REALITY ML-DSA-65** از طریق `xraybridge` و امکان انتخاب هسته Xray با پارامتر `core=xray`. |
| 🦊 **Mihomo (Clash.Meta)** | `v1.19.34` ([منبع](https://github.com/MetaCubeX/mihomo/releases/tag/v1.19.34)) | اجرای بومی **AmneziaWG، ShadowsocksR، TrustTunnel، Sudoku، ShadowQUIC، MASQUE، Snell، Mieru داخلی** و مسیریابی هوشمند Meta بدون نیاز به پلاگین جداگانه. |
| 📊 **پنل وب MetaCubeXD** | `v1.276.0` ([منبع](https://github.com/MetaCubeX/metacubexd/releases/tag/v1.276.0)) | داشبورد مدرن و سازگار با موبایل برای مشاهده زنده اتصالات، مصرف ترافیک و تعویض سرورها. |

### 2. 🔐 پروتکل‌ها و فرمت‌های پشتیبانی‌شده
- 🛰️ **پروتکل‌ها**: `SOCKS (4/4a/5)`، `HTTP(S)`، `Shadowsocks (AEAD / 2022)`، `ShadowsocksR (ssr://)`، `VMess`، `VLESS (XHTTP / REALITY / Encryption)`، `Trojan`، `Trojan-Go`، `AnyTLS`، `ShadowTLS`، `TUIC v5`، `Hysteria 1/2 (pinSHA256)`، `WireGuard`، `AmneziaWG`، `SSH`، `NaïveProxy`، `Snell (v1–v6)`، `Mieru`، `TrustTunnel (H2 / QUIC)`، `Sudoku`، `ShadowQUIC`، `MASQUE (H3 / H2 / H3-L4Proxy / usque)` و پروتکل‌های Clash YAML شامل `Tailscale`، `ZeroTier`، `EasyTier`، `OpenVPN` و `GOST Relay`.
- 📥 **فرمت‌های ورودی**: لینک‌های استاندارد اشتراک (Base64 و `masque://`)، Clash / Mihomo YAML، کانفیگ JSON هسته sing-box (`1.8–1.14`)، کانفیگ JSON هسته Xray، فایل `config.json` مربوط به Cloudflare WARP / `usque` و فایل‌های `.conf` برای WireGuard / AmneziaWG.

### 3. ✨ دو رابط کاربری (Liquid Glass 3.0 و کلاسیک ۱:۱)
- 🫧 **Liquid Glass 3.0**: طراحی شیشه‌ای تمام‌صفحه، کارت‌های نیمه‌شفاف و نوارهای ۵مرحله‌ای تنظیم شدت انیمیشن، تاری پس‌زمینه، درخشش محیطی و اسکرول کشسان.
- 🕰️ **رابط کلاسیک ۱:۱**: بازگشت فوری به ظاهر کلاسیک NekoBox از مسیر **تنظیمات ← رابط و انیمیشن ← ظاهر کلاسیک** با پشتیبانی کامل از ۲۱ تم رنگی و حالت‌های روشن، تاریک و AMOLED.

---

## 🏗️ راهنمای ساخت از سورس (Build)

ابزارهای مورد نیاز: Go 1.27.4، JDK 17، Android SDK 35، Build Tools 35.0.1 و NDK r28b. پس از تنظیم `ANDROID_HOME` و `ANDROID_NDK_HOME`:

</div>

```sh
# 1. Build 4-ABI Go core library (app/libs/libcore.aar)
cd libcore && ./build.sh && cd ..

# 2. Run Android unit tests
./gradlew :app:testOssDebugUnitTest

# 3. Assemble 4-ABI debug APKs (arm64-v8a / armeabi-v7a / x86_64 / x86)
./gradlew :app:assembleOssDebug
```

<div dir="rtl">

برای ساخت نسخه انتشار امضاشده، متغیرهای `NEKOBOX_SIGNING_STORE`، `NEKOBOX_SIGNING_STORE_PASSWORD`، `NEKOBOX_SIGNING_KEY_ALIAS` و `NEKOBOX_SIGNING_KEY_PASSWORD` را تنظیم کرده، دستور `:app:assembleOssDistribution` را اجرا کنید و با اسکریپت `buildScript/verify_github_apks.py` فایل `release-manifest.json` را تولید و بررسی نمایید.

---

## 🙏 قدردانی (Acknowledgements & Credits)

پروژه Nekobox-Next بر پایه تلاش ارزشمند توسعه‌دهندگان متن‌باز ساخته شده است 💖:

- ⭐ **پروژه اصلی**: [MatsuriDayo / NekoBoxForAndroid](https://github.com/MatsuriDayo/NekoBoxForAndroid)
- 📱 **بستر اندروید**: [SagerNet / SagerNet](https://github.com/SagerNet/SagerNet) و [shadowsocks / shadowsocks-android](https://github.com/shadowsocks/shadowsocks-android)
- ⚙️ **هسته‌های پروکسی**: [SagerNet / sing-box](https://github.com/SagerNet/sing-box)، [XTLS / Xray-core](https://github.com/XTLS/Xray-core) و [XTLS / libXray](https://github.com/XTLS/libXray)، [MetaCubeX / mihomo](https://github.com/MetaCubeX/mihomo)
- 🖥️ **داشبورد و مجموعه قوانین**: [MetaCubeX / metacubexd](https://github.com/MetaCubeX/metacubexd)، [MetaCubeX / meta-rules-dat](https://github.com/MetaCubeX/meta-rules-dat) و [DustinWin / ruleset_geodata](https://github.com/DustinWin/ruleset_geodata)

📜 منتشرشده تحت مجوز متن‌باز **GNU General Public License v3.0 (GPL-3.0)**.

</div>

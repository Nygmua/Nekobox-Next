<div dir="rtl">

# 🐱 Nekobox-Next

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
  <a href="https://github.com/shixiaoheia/Nekobox-Next/releases"><img src="https://img.shields.io/github/v/release/shixiaoheia/Nekobox-Next?label=Release&style=flat" alt="GitHub Releases"></a>
</p>

**Nekobox-Next** یک **کلاینت پروکسی سه‌هسته‌ای برای اندروید** (اندروید 7.0 به بالا / API 24–35) است که بر پایه پروژه اصلی [NekoBox for Android](https://github.com/MatsuriDayo/NekoBoxForAndroid) به‌صورت عمیق توسعه و ارتقا یافته است. این برنامه ضمن حفظ سبکی و سرعت نسخه اصلی، آخرین نسخه‌های پایدار سه هسته **sing-box + Xray-core + Mihomo (Clash.Meta)** و داشبورد وب **MetaCubeXD** را یکپارچه کرده و امکاناتی مانند **🔄 مهاجرت خودکار کانفیگ‌های قدیمی sing-box**، **🌐 فعال‌سازی پیش‌فرض IPv6 (قابل غیرفعال‌سازی)**، **🧭 مسیریابی هوشمند Meta + پروکسی سه‌حالته برای هر برنامه** و جابه‌جایی آنی بین **✨ رابط شیشه‌ای Liquid Glass 3.0** و **🎨 رابط کلاسیک ۱:۱** را ارائه می‌دهد.

> **به‌روزرسانی `v1.5.4`**: ارتقای کامل قوانین Meta به ۱۷ مجموعه کامل `.mrs` با قابلیت انتخاب منبع قوانین (MetaCubeX / DustinWin)، بازطراحی «پروکسی هر برنامه» با کنترل سه‌حالته همیشه‌فعال، افزودن تب **«همه» (All)** و امکان ویرایش گروه پیش‌فرض، رفع مشکل تأخیر غیرواقعی تست HTTP / URL Test با الگوریتم دقیق 1-RTT، و افزودن نوارهای شدت ۵مرحله‌ای برای جلوه‌های Liquid Glass (در حالت ارتقا به‌طور پیش‌فرض روی حالت سبک و روان تنظیم می‌شود و تاری شیشه‌ای روی شدت استاندارد باقی می‌ماند).

## 📦 دانلود و نصب

- 🔗 **دانلود رسمی**: فایل APK را از بخش [GitHub Releases](https://github.com/shixiaoheia/Nekobox-Next/releases) یا مستقیماً از [آخرین نسخه (Latest)](https://github.com/shixiaoheia/Nekobox-Next/releases/latest) دریافت کنید.
- 📱 **انتخاب معماری دستگاه (ABI)**:
  - `arm64-v8a`: مناسب تقریباً تمام گوشی‌های اندرویدی جدید (⭐ **پیشنهادی**)
  - `armeabi-v7a`: گوشی‌های قدیمی‌تر ۳۲ بیتی ARM
  - `x86_64` / `x86`: شبیه‌سازهای اندروید، WSA یا تبلت‌های x86
- ⬆️ **ارتقای مستقیم و به‌روزرسانی درون‌برنامه‌ای**: نسخه‌های رسمی با شناسه بسته ثابت (`moe.nb4a.debug`) و امضای یکسان (بدون حالت Debug) منتشر می‌شوند؛ بنابراین می‌توانید بدون حذف نسخه قبلی (`v1.4.x` و بالاتر) مستقیماً نصب کنید و تمام سرورها و تنظیمات حفظ می‌شوند. **از نسخه `v1.5.2` به بعد، برنامه به‌صورت خودکار معماری دستگاه را تشخیص می‌دهد، فایل APK را دانلود کرده، هش SHA-256 را بررسی می‌کند و نصب را با یک لمس آغاز می‌نماید.**

---

## 📝 تغییرات نسخه‌های اخیر (Changelog)

### 🚀 `v1.5.4` (آخرین نسخه پایدار)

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

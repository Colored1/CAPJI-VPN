---
title: CAPJI VPN — Privacy Policy / سياسة الخصوصية
permalink: /privacy/
---

# CAPJI VPN — Privacy Policy

**Effective date:** 2026-12-07 · **App:** CAPJI VPN (`com.capji.vpn`) · **Developer:** CAPJI (Creative • Media • Technology)

## Summary

- No account, no sign-up, no email, no phone number.
- No analytics, no advertising, no tracking SDKs, no crash-reporting services.
- We do not collect, log, store, share or sell your browsing activity, DNS requests or IP address. We operate no servers that receive your traffic.
- Everything the app remembers stays on your device.

## What the app does

CAPJI VPN uses Android's `VpnService` to encrypt your device's traffic and send it to the server you choose. The free servers come from the public **VPNGate** academic project (University of Tsukuba, Japan). They are run by volunteers around the world — **not by us**.

Because of that, please understand:

- The volunteer operator of a VPNGate relay can technically see the traffic that leaves that relay, and VPNGate describes its own logging practices on vpngate.net. Do not use a free public relay for banking or other highly sensitive activity.
- CAPJI VPN cannot control or guarantee how a third-party relay handles data.

## Data the app handles

| Data | Why | Where it goes |
|---|---|---|
| Public VPN server list (host, IP, country, speed, OpenVPN configuration) | To show countries and connect | Downloaded from the project mirror (raw.githubusercontent.com / cdn.jsdelivr.net), from vpngate.net, or from a feed URL you enter in Settings; saved on your device so the list works offline. A starter list is also bundled in the app |
| Your public IP address and country | To show the "IP changed" verification card | The app requests `ipwho.is`, `ipapi.co`, `api.ipify.org` or `icanhazip.com`. Host names are resolved with DNS-over-HTTPS (Cloudflare `1.1.1.1`, Google `dns.google`, Quad9), which see the names of the servers the app contacts, not your traffic. These services see the IP address the request comes from — your real IP when disconnected, the relay's IP when connected. We do not receive or store it |
| Settings: language, kill switch, auto-reconnect, last selected country | To remember your choices | Stored locally (private app storage) |
| Split-tunneling choices (package names of apps you selected) | To bypass or include apps | Stored locally. The list of installed launcher apps is read on-device only and never leaves it |
| Profiles you import (`.ovpn` / WireGuard `.conf`), including a username/password if you type one | To connect to your own server | Stored locally. Never uploaded |
| Connection speed and session counters | To show live telemetry | Kept in memory only; not saved |

## Permissions

- **VPN (BIND_VPN_SERVICE / system consent dialog):** required to create the encrypted tunnel. Android asks for your approval.
- **Internet / network state:** to download the server list and connect.
- **Foreground service (special use — VPN):** keeps the connection alive and shows a persistent notification with live speeds and a *Disconnect* button.
- **Notifications (Android 13+):** to show that notification.
- **Launcher app query:** only to list your apps for split tunneling. The app does not request the `QUERY_ALL_PACKAGES` permission.

## Third-party components

- **ics-openvpn** (GPL-2.0) — OpenVPN engine.
- **wireguard-android** (Apache-2.0) — WireGuard tunnel.
- **VPNGate** — public relay list.
- **GitHub (raw.githubusercontent.com) / jsDelivr** — mirror of the public relay list.
- **ipwho.is / ipapi.co / ipify / icanhazip** — public-IP lookup (see above).
- **Cloudflare / Google / Quad9** — DNS-over-HTTPS.

## Children

The app is not directed to children under 13 and does not knowingly collect any data from anyone.

## Your control

Disconnect at any time from the app or from the notification. Clear the app's storage (Android Settings → Apps → CAPJI VPN → Storage) to remove every local setting and imported profile. Uninstalling removes everything.

## Changes

If this policy changes, the new version will be published at this address with a new effective date.

## Contact

Open an issue at <https://github.com/Colored1/CAPJI-VPN/issues>.

---

# سياسة الخصوصية — CAPJI VPN

**تاريخ السريان:** 2026-12-07 · **التطبيق:** CAPJI VPN · **المطوّر:** كابجي (إبداع • إعلام • تقنية)

## الخلاصة

- لا حسابات ولا تسجيل ولا بريد إلكتروني ولا رقم هاتف.
- لا تحليلات ولا إعلانات ولا حزم تتبّع ولا خدمات تقارير أعطال.
- لا نجمع ولا نسجّل ولا نخزّن ولا نشارك ولا نبيع نشاط التصفح أو طلبات DNS أو عنوان IP الخاص بك. ولا نشغّل أي سيرفر يستقبل بياناتك.
- كل ما يتذكّره التطبيق يبقى على جهازك فقط.

## ماذا يفعل التطبيق

يستخدم CAPJI VPN خدمة `VpnService` في أندرويد لتشفير حركة بيانات جهازك وتوجيهها إلى السيرفر الذي تختاره. السيرفرات المجانية تأتي من مشروع **VPNGate** الأكاديمي (جامعة تسوكوبا، اليابان) ويشغّلها متطوعون حول العالم — **وليس نحن**.

لذلك يُرجى الانتباه إلى:

- مشغّل سيرفر VPNGate المتطوع قد يستطيع تقنياً رؤية البيانات الخارجة من سيرفره، ويشرح VPNGate سياسته في vpngate.net. لا تستخدم السيرفرات العامة المجانية في الأعمال البنكية أو الأنشطة شديدة الحساسية.
- لا يستطيع CAPJI VPN التحكم في كيفية تعامل سيرفر طرف ثالث مع البيانات.

## البيانات التي يتعامل معها التطبيق

| البيانات | السبب | أين تذهب |
|---|---|---|
| قائمة السيرفرات العامة (الاسم، IP، الدولة، السرعة، إعدادات OpenVPN) | لعرض الدول والاتصال | تُحمَّل من مرآة المشروع (raw.githubusercontent.com / cdn.jsdelivr.net) أو من vpngate.net أو من رابط تدخله في الإعدادات، وتُحفظ على جهازك لتعمل دون إنترنت. كما تتضمن النسخة قائمة بداية مدمجة |
| عنوان IP العام والدولة | لعرض بطاقة التحقق من تغيّر IP | يطلب التطبيق إحدى الخدمات `ipwho.is` أو `ipapi.co` أو `api.ipify.org` أو `icanhazip.com`. تُحلّ أسماء الخوادم عبر DNS-over-HTTPS (Cloudflare وGoogle وQuad9) وهي ترى أسماء الخوادم التي يتصل بها التطبيق لا حركة بياناتك. هذه الخدمات ترى عنوان IP الذي يخرج منه الطلب: عنوانك الحقيقي عند عدم الاتصال، وعنوان السيرفر عند الاتصال. نحن لا نستلمه ولا نخزّنه |
| الإعدادات: اللغة، قاطع الاتصال، إعادة الاتصال، آخر دولة | لتذكّر اختياراتك | تُحفظ محلياً في مساحة التطبيق الخاصة |
| اختيارات تقسيم التطبيقات (أسماء حزم التطبيقات) | لاستثناء تطبيقات أو حصر الـVPN عليها | تُحفظ محلياً. قائمة التطبيقات المثبّتة تُقرأ على الجهاز فقط ولا تغادره |
| الملفات التي تستوردها (‎.ovpn / WireGuard ‎.conf) وما تكتبه من اسم مستخدم وكلمة مرور | للاتصال بسيرفرك الخاص | تُحفظ محلياً ولا تُرفع أبداً |
| سرعة الاتصال وعدّادات الجلسة | لعرض القياس الحي | في الذاكرة فقط ولا تُحفظ |

## الأذونات

- **VPN (نافذة موافقة النظام):** لازمة لإنشاء النفق المشفّر، ويطلب أندرويد موافقتك.
- **الإنترنت وحالة الشبكة:** لتنزيل قائمة السيرفرات والاتصال.
- **خدمة في المقدمة (استخدام خاص — VPN):** لإبقاء الاتصال حياً وعرض إشعار دائم بالسرعة وزر «قطع الاتصال».
- **الإشعارات (أندرويد 13+):** لعرض ذلك الإشعار.
- **الاستعلام عن تطبيقات المشغّل:** فقط لعرض تطبيقاتك في تقسيم التطبيقات. لا يطلب التطبيق إذن `QUERY_ALL_PACKAGES`.

## مكوّنات الأطراف الثالثة

- **ics-openvpn** (GPL-2.0) — محرك OpenVPN.
- **wireguard-android** (Apache-2.0) — نفق WireGuard.
- **VPNGate** — قائمة السيرفرات العامة.
- **GitHub / jsDelivr** — مرآة قائمة السيرفرات العامة.
- **ipwho.is / ipapi.co / ipify / icanhazip** — معرفة IP العام (انظر أعلاه).
- **Cloudflare / Google / Quad9** — DNS-over-HTTPS.

## الأطفال

التطبيق غير موجّه للأطفال دون 13 عاماً ولا يجمع عمداً أي بيانات من أي شخص.

## تحكّمك

اقطع الاتصال في أي وقت من التطبيق أو من الإشعار. امسح بيانات التطبيق (إعدادات أندرويد ← التطبيقات ← CAPJI VPN ← التخزين) لإزالة كل الإعدادات والملفات المستوردة. حذف التطبيق يزيل كل شيء.

## التغييرات

إذا تغيّرت هذه السياسة فستُنشر النسخة الجديدة في هذا العنوان مع تاريخ سريان جديد.

## التواصل

افتح بلاغاً على <https://github.com/Colored1/CAPJI-VPN/issues>.

# CAPJI VPN — كابجي في بي إن

Free Android VPN app (Kotlin · Jetpack Compose · Material 3), Arabic (RTL) + English.
تطبيق VPN مجاني لأندرويد بواجهة عربية وإنجليزية، من **CAPJI** — إبداع • إعلام • تقنية.

> Package: `com.capji.vpn` · minSdk 24 · targetSdk 36 · ABIs: `arm64-v8a`, `armeabi-v7a`

## Features / المزايا

- Live country directory from VPNGate (`https://www.vpngate.net/api/iphone/`) — CSV parsed, Base64 `.ovpn` decoded, grouped by country, with an on-disk cache.
  دليل دول حي من VPNGate مع بحث بالعربية والإنجليزية.
- **Fastest country (auto)** and automatic **failover** to the next relay of the same country (8 s no-reply timeout).
  أسرع دولة تلقائياً، وانتقال تلقائي للسيرفر التالي عند الفشل.
- Real OpenVPN engine ([ics-openvpn](https://github.com/schwabe/ics-openvpn)) through Android `VpnService`; WireGuard via [wireguard-android](https://git.zx2c4.com/wireguard-android).
- Import your own `.ovpn` / WireGuard `.conf`.
- Live public-IP + country card after connecting (`ipwho.is`, fallback `ipapi.co`).
- Live telemetry: download / upload speed, session data, timer.
- **Split tunneling** (bypass selected apps, or VPN only for selected apps), **kill switch**, **auto-reconnect**.
- Google Play ready: bilingual prominent disclosure before the VPN consent dialog, foreground notification with a one-tap *Disconnect*, [privacy policy](PRIVACY_POLICY.md).

## Build / البناء

The repository does **not** vendor the engine. `scripts/fetch-engine.sh` checks out a pinned commit of ics-openvpn (with its submodules) into `third_party/ics-openvpn`.

```bash
./scripts/fetch-engine.sh                       # once
sudo apt-get install -y swig                    # needed by the engine's JNI wrapper
./gradlew testDebugUnitTest assembleDebug       # tests + debug APK
```

Requirements: JDK 21, Android SDK (platform 37). Gradle downloads the NDK and CMake automatically.

### GitHub Actions

`.github/workflows/android.yml` runs on every push: it fetches the engine, runs `testDebugUnitTest` and `assembleDebug`, and uploads the artifact **`CAPJI-VPN-debug-apk`** (Actions → latest run → Artifacts).
كل دفعة (push) تشغّل الاختبارات وتبني APK قابلاً للتنزيل من صفحة Actions.

## Tests

- Pure-Kotlin unit tests: VPNGate CSV parsing, Base64 `.ovpn` decoding, Arabic/English search, country grouping, ISO → flag mapping, failover queue, split-tunnel package filtering, profile import, repository cache.
- Robolectric Compose UI tests: dashboard (English + Arabic/RTL), animated power-button states, country selector, split-tunneling list, settings and dialogs.

## Google Play notes

- The foreground service uses `foregroundServiceType="specialUse"` (subtype `vpn`); declare it in Play Console → App content → Foreground service permissions.
- No `QUERY_ALL_PACKAGES`: installed apps are listed through a `<queries>` launcher intent.
- Publish `PRIVACY_POLICY.md` with GitHub Pages (Settings → Pages → Deploy from branch `main` / root); it is served at `/privacy/`.
- Public VPNGate relays are volunteer-run; say so in the store listing and do not claim "no logs" for them.

## License

GPL-2.0 — see [LICENSE](LICENSE). The OpenVPN engine (ics-openvpn) is GPL-2.0, so the combined work is distributed under the same license. WireGuard components are Apache-2.0.

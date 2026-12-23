# Shri Anveshaka | श्री अन्वेषक | श्री अन्वेषकः

**Privacy-Hardened, Extension-Capable Android & Tablet Web Browser (Mozilla GeckoView) + Offline-First Trilingual Web Companion & Developer Toolkit PWA**

[![Repository](https://img.shields.io/badge/Repository-Shriradhakrishnasharnam--Informatics-1E1B4B?style=for-the-badge)](https://github.com/Shriradhakrishnasharnam-Informatics/shri-anveshaka)
[![Platform](https://img.shields.io/badge/Platform-Android_14%2B_%26_Web_PWA-2E7D32?style=for-the-badge)](#project-structure)
[![Engine](https://img.shields.io/badge/Engine-Mozilla_GeckoView-D84315?style=for-the-badge)](#part-a--native-android--tablet-browser-android)
[![License: GNU AGPLv3](https://img.shields.io/badge/License-GNU_AGPLv3-D84315?style=for-the-badge)](./LICENSE)
[![Languages](https://img.shields.io/badge/UI-हिन्दी_%7C_English_%7C_संस्कृतम्-6A1B9A?style=for-the-badge)](#trilingual-interface)

---

## Executive Overview

**Shri Anveshaka** is an open-source, privacy-hardened browser and developer toolkit developed under **Shriradhakrishnasharnam Informatics**. Engineered for users, researchers, and web developers on Android phones, 12-inch tablets, and the open web, Shri Anveshaka eliminates commercial telemetry, advertising networks, login walls, and unnecessary background services.

- **Native Android & Tablet App (`/android`):** Built in Kotlin + Jetpack Compose on **Mozilla GeckoView** with full WebExtension support, built-in on-device DevTools, strict tracking protection, and one-tap nuclear session purge.
- **Web Companion & Developer Toolkit PWA (`/docs`):** Zero-dependency, offline-first trilingual Progressive Web App hosted on GitHub Pages at <https://shriradhakrishnasharnam-informatics.github.io/shri-anveshaka/>.

---

## Project Structure

```text
shri-anveshaka/
├── android/                         # Native Kotlin + Jetpack Compose + GeckoView browser
│   ├── app/src/main/assets/
│   │   └── devtools_bridge/         # Built-in offline WebExtension for on-device DevTools
│   └── app/src/main/res/            # Adaptive "श्री" icon & values / values-hi / values-sa
├── docs/                            # Zero-dependency trilingual Web Companion & Toolkit PWA
├── .github/workflows/
│   └── android-build.yml            # GitHub Actions APK compilation + SHA-256 checksums
├── LICENSE                          # Verbatim GNU Affero General Public License v3.0
├── NOTICE.md                        # 5-part legal, dual-licensing, trademark & CLA notice
└── NOTICE                           # Plain-text legal notice mirror
```

---

## Part A — Native Android & Tablet Browser (`/android`)

### Adaptive Phone & 12-Inch Tablet Ergonomics
- **Tablets / Landscape (`sw600dp+`):** Desktop-style horizontal top **Tab Strip**, full top navigation toolbar, and side-drawer **DevTools** panel.
- **Phones:** Thumb-friendly bottom address bar, tab grid drawer, and bottom split-screen **DevTools** panel.
- **Smart Omnibox:** URL navigation + privacy search engines (DuckDuckGo, Startpage, Wikipedia, or Custom `%s` template), Back/Forward, Reload/Stop, Find-in-Page, **Desktop Mode** toggle (per-tab and global default), Reader Mode, Grayscale high-contrast mode, and Page Zoom controls.

### WebExtension Manager & Compatibility Bridge
- Powered by GeckoView's `WebExtensionController` to install, enable, disable, inspect permissions, and uninstall `.xpi` extensions (including uBlock Origin, NoScript, Dark Reader, and custom Manifest V2/V3 packages).
- Includes a built-in **Extension Compatibility & Sideload Guide** and a local `.xpi` / `manifest.json` **Permission Auditor** that inspects sensitive permissions before installation.

### Full On-Device Developer Tools + Remote Debugging
- **Elements / DOM Inspector:** Tap-to-inspect element picker, live DOM tree, and computed CSS editor.
- **JavaScript Console:** Live `log`/`info`/`warn`/`error` capture and interactive JS REPL execution in page context.
- **Network Monitor:** Captures Fetch & XHR requests with method, status code, duration, headers, and response previews.
- **Application & Storage Inspector:** Inspect/edit Cookies, `localStorage`, `sessionStorage`, and list IndexedDB databases.
- **Page Source & Responsive Viewport Tester:** HTML source preview, viewport presets, and custom User-Agent override.
- **Native Remote Debugging Toggle:** Enables `GeckoRuntimeSettings.remoteDebuggingEnabled(true)` for attaching desktop Firefox DevTools over USB/Wi-Fi.

### Privacy Hardening & One-Tap Session Purge
- **Enhanced Tracking Protection (Strict)** by default via `ContentBlocking.Settings`.
- **HTTPS-Only Mode**, **DNS-over-HTTPS (DoH)** selector (Off / Cloudflare / Quad9 / NextDNS), and **WebRTC / third-party cookie hardening**.
- **Zero External Telemetry:** Safe Browsing remote lookups and console leaks disabled.
- **Granular Per-Site Permissions:** Explicit prompts via `GeckoSession.PermissionDelegate` for Camera, Microphone, Geolocation, Notifications, Clipboard, and Autoplay.
- **1-Tap Nuclear Session Purge:** Closes all open tabs and wipes cookies, cache, session history, DOM storage, and IndexedDB cleanly via `StorageController.clearData()`.
- **Local Bookmarks, Downloads & Offline Archival:** JSON Export/Import backup, built-in download history, and offline HTML page saving.

### Automated APK Builds (GitHub Actions)
- [`.github/workflows/android-build.yml`](./.github/workflows/android-build.yml) builds the debug APK on `ubuntu-latest` with JDK 17 (`./gradlew assembleDebug`), verifies the APK, computes `SHA256SUMS.txt`, uploads downloadable artifacts, and publishes them automatically to GitHub Releases on version tags (`v*`).

---

## Part B — Web Companion & Developer Toolkit PWA (`/docs`)

- **Portal & Release Hub:** Links to GitHub Releases APK downloads, GitHub Actions runs, and a private **client-side SHA-256 APK Checksum Verifier** (Web Crypto API).
- **Live HTML / CSS / JS Playground & Console:** Split-pane editor with sandboxed `iframe` preview, captured console output, and IndexedDB snippet storage with 1-tap JSON Export/Import.
- **WebExtension `manifest.json` Validator:** Paste or upload any Chrome, Edge, or Firefox `manifest.json` to validate MV2/MV3 syntax, audit sensitive permissions, and check GeckoView compatibility flags.
- **Developer Utilities Suite:** URL Parser/Encoder/Decoder, Base64 & JWT Decoder, Live Regex Tester, HTTP Status & Security Headers Reference, and Browser Privacy/Fingerprint Self-Check.
- **Offline-First:** Uses relative `./` paths, `manifest.json`, versioned `sw.js`, Light / Dark / Grayscale high-contrast modes, and `Noto Serif Devanagari` / `Noto Sans Devanagari` typography.

---

## Trilingual Interface

Every visible label, menu item, permission dialog, DevTools tab, and status indicator supports instant switching across three languages:

- **हिन्दी (Hindi):** `श्री अन्वेषक`
- **English:** `Shri Anveshaka`
- **संस्कृतम् (Classical Sanskrit):** `श्री अन्वेषकः`

---

## Building From Source

### Prerequisites
- JDK 17 or newer
- Android SDK (API 34/35)
- Git

### Android Build Steps

```bash
git clone https://github.com/Shriradhakrishnasharnam-Informatics/shri-anveshaka.git
cd shri-anveshaka/android
./gradlew assembleDebug
```

### Local Preview of Web Companion PWA (`/docs`)

```bash
cd shri-anveshaka/docs
python3 -m http.server 8080
```

---

## Legal, Licensing & Contributions

- **License:** [GNU Affero General Public License v3.0 (GNU AGPLv3)](./LICENSE) with Commercial Dual-Licensing and Section 7(e) Trademark Reservation.
- **Legal & Trademark Notice:** [`NOTICE.md`](./NOTICE.md)
- **Contributor License Agreement:** [`CLA.md` in `Shriradhakrishnasharnam-Informatics/.github`](https://github.com/Shriradhakrishnasharnam-Informatics/.github)

---

### Attribution

- **English:** A Shriradhakrishnasharnam Informatics Initiative
- **हिन्दी:** श्रीराधाकृष्णशरणम् इन्फॉर्मेटिक्स का एक उपक्रम
- **संस्कृतम्:** श्रीराधाकृष्णशरणम् इन्फॉर्मेटिक्स इत्यस्य उपक्रमः
- **Source Code (GNU AGPLv3):** <https://github.com/Shriradhakrishnasharnam-Informatics/shri-anveshaka>
- **Official Portal:** <https://shriradhakrishnasharnam-informatics.github.io/>

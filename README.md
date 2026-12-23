# Shri Anveshaka | श्री अन्वेषक | श्री अन्वेषकः

**Privacy-Hardened Chromium Desktop-Android Browser with Native Chrome DevTools, Chrome Web Store & Microsoft Edge Add-ons (`.crx` / `.zip` / unpacked), Automated Upstream Security Updates & Offline Trilingual Developer Toolkit PWA**

[![Engine: Chromium Desktop-Android](https://img.shields.io/badge/Engine-Chromium_Desktop--Android-1E1B4B?style=for-the-badge)](#architecture-overview)
[![Extensions: Chrome + Edge](https://img.shields.io/badge/Extensions-Chrome_%2B_Edge_(.crx)-2E7D32?style=for-the-badge)](#dual-store-extension-guide)
[![DevTools: Native Chrome DevTools](https://img.shields.io/badge/DevTools-Native_Chrome_DevTools-0D47A1?style=for-the-badge)](#architecture-overview)
[![Auto-Updates: Upstream Chromium + Obtainium](https://img.shields.io/badge/Auto--Updates-Upstream_Chromium_%2B_Obtainium-B45309?style=for-the-badge)](#automated-chromium-update-pipeline)
[![License: GNU AGPLv3](https://img.shields.io/badge/License-GNU_AGPLv3-D84315?style=for-the-badge)](./LICENSE)
[![UI: हिन्दी | English | संस्कृतम्](https://img.shields.io/badge/UI-हिन्दी_%7C_English_%7C_संस्कृतम्-6A1B9A?style=for-the-badge)](#trilingual-interface)

---

## Architecture Overview

**Shri Anveshaka** builds directly on upstream **Chromium Desktop-Android (`is_desktop_android = true`)** — without committing Chromium's multi-gigabyte source tree to Git. All patches, GN build arguments, icons, and CI automation live cleanly in this repository, compiling on free GitHub Actions `ubuntu-24.04` runners (zero local PC required).

```text
shri-anveshaka/
├── chromium/
│   ├── chromium.pin                     # Pinned Android Stable version (159.0.8154.112)
│   ├── args.gn                          # is_desktop_android, extensions, zero telemetry
│   ├── apply.sh                         # Modular patch applier + icon & string installer
│   ├── ci/
│   │   ├── check-upstream.sh            # ChromiumDash watcher + Gitiles dry-run validator
│   │   └── stage.sh                     # Resumable multi-stage compile, zstd pack & sign
│   └── patches/
│       ├── 01-branding-trilingual.patch # App name (en/hi/sa) & package ID
│       ├── 02-native-devtools-ux.patch  # Tablet split-screen & phone tab DevTools UX
│       ├── 03-dual-store-extensions.patch # Chrome Web Store + Edge Add-ons (.crx) bridge
│       ├── 04-privacy-tablet-ergonomics.patch # Privacy defaults, tab strip & Session Purge
│       └── 05-github-update-checker.patch # Opt-in zero-telemetry release checker
├── assets/icons/                        # Saffron-vermilion Devanagari "श्री" vector icons
├── .github/workflows/
│   ├── chromium-android-build.yml       # Resumable multi-stage APK build & release
│   └── auto-update-chromium.yml         # Daily upstream watcher & auto-PR/auto-build
├── docs/                                # Trilingual Web Companion PWA + Obtainium JSON
├── LICENSE                              # Verbatim GNU AGPLv3
├── NOTICE.md                            # 5-part legal, Chromium BSD-3-Clause & CLA notice
└── NOTICE                               # Plain-text notice mirror
```

### Key Capabilities
- **Native Full Chrome DevTools:** Bundles the genuine desktop Chrome DevTools frontend (Elements, Console, Sources, Network, Performance, Memory, Application, Security, Lighthouse, Recorder, `chrome://inspect`). On **12-inch tablets (`sw600dp+`)**, opens as a resizable side/bottom split-screen pane with pop-out-to-tab; on **smartphones**, opens in a dedicated tab linked to the inspected page.
- **Zero-Telemetry Privacy Hardening:** `google_api_key = ""`, `use_official_google_api_keys = false`, `enable_reporting = false`, `safe_browsing_mode = 0`, HTTPS-First, Do Not Track, third-party cookie blocking, and a 1-tap **Session Purge**.
- **Trilingual Web Companion & Toolkit PWA (`/docs`):** Live GitHub Releases status, **Obtainium** auto-update button, client-side **SHA-256 APK Verifier**, Live HTML/CSS/JS Playground (IndexedDB + JSON backup), Cross-Store `manifest.json` Validator, **Chrome/Edge ID → Direct `.crx` URL Resolver**, and Dev Utilities — hosted at <https://shriradhakrishnasharnam-informatics.github.io/shri-anveshaka/>.

---

## Dual-Store Extension Guide

1. **Chrome Web Store & Microsoft Edge Add-ons:** Patch `03-dual-store-extensions.patch` applies a desktop User-Agent selectively on `chromewebstore.google.com` and `microsoftedge.microsoft.com/addons` so install buttons stay visible on Android phones and tablets.
2. **Direct `.crx` / `.zip` / Unpacked Sideloading:** Open `chrome://extensions` to install signed `.crx` packages from either store, local `.zip` archives, or unpacked extension directories without off-store disable blocks.
3. **32-Character ID → Direct `.crx` URL:** Paste any store URL or 32-character ID (`[a-p]{32}`) inside the Extensions UI or in the offline [Web Companion PWA](https://shriradhakrishnasharnam-informatics.github.io/shri-anveshaka/) to resolve direct signed `.crx` URLs from:
   - Chrome Web Store: `https://clients2.google.com/service/update2/crx`
   - Microsoft Edge Add-ons: `https://edge.microsoft.com/extensionwebstorebase/v1/crx`

---

## Automated Chromium Update Pipeline

- **Daily Watcher ([`auto-update-chromium.yml`](./.github/workflows/auto-update-chromium.yml)):** Runs daily at `02:30 UTC` via `chromium/ci/check-upstream.sh`, querying ChromiumDash for the latest Android Stable version and running a fast Gitiles `patch --dry-run` health check on only the files touched by `chromium/patches/*.patch`.
  - **Minor point-release + clean patch dry-run:** Automatically commits the bumped `chromium/chromium.pin` and triggers `chromium-android-build.yml` via `workflow_call`.
  - **Major milestone or patch conflict:** Opens/updates a Pull Request on `auto-update/chromium-<NEW_VERSION>` labeled `chromium-update` with the full patch dry-run report.
- **Resumable Multi-Stage Build ([`chromium-android-build.yml`](./.github/workflows/chromium-android-build.yml)):** Reclaims ~65–75 GB on `ubuntu-24.04`, shallow-fetches Chromium at `chromium/chromium.pin`, compiles `chrome_public_apk` with `autoninja` under a ~4h45m budget, checkpoints `out/Release` with split `zstd` chunks, auto-dispatches the next stage, signs the final APK, generates `SHA256SUMS.txt`, and publishes a GitHub Release tagged `v<CHROMIUM_VERSION>`.
- **Background Auto-Updates on Android (Obtainium):** Install directly via [Add Shri Anveshaka to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Shriradhakrishnasharnam-Informatics/shri-anveshaka) or import [`docs/obtainium-shri-anveshaka.json`](./docs/obtainium-shri-anveshaka.json).

---

## Release Signing Secrets (GitHub Actions)

Configure these four permanent repository secrets under **Settings → Secrets and variables → Actions** so every release APK is signed with the same cryptographic identity:

| Secret | Description |
| :--- | :--- |
| `KEYSTORE_B64` | Base64-encoded release `.jks` / `.keystore` file (`base64 -w0 release.keystore`) |
| `KEYSTORE_PASSWORD` | Password protecting the release keystore |
| `KEY_ALIAS` | Alias name of the signing key inside the keystore |
| `KEY_PASSWORD` | Password for the signing key alias |

> **Why keep one permanent keystore?** Android refuses to upgrade an installed app unless the new APK shares the **exact same signing certificate**. Using one permanent keystore lets every upstream Chromium security update install cleanly over existing user tabs, bookmarks, extensions, and local settings with zero data loss. (If secrets are unset, CI logs a warning and falls back to a temporary debug keystore.)

---

## Trilingual Interface

- **हिन्दी (Hindi):** `श्री अन्वेषक`
- **English:** `Shri Anveshaka`
- **संस्कृतम् (Classical Sanskrit):** `श्री अन्वेषकः`

---

## Legal, Upstream Attribution & Contributions

- **License:** [GNU Affero General Public License v3.0 (GNU AGPLv3)](./LICENSE) with Commercial Dual-Licensing and Section 7(e) Trademark Reservation.
- **Upstream Chromium Attribution:** Upstream Chromium source fetched at build time is **Copyright The Chromium Authors** under the **BSD-3-Clause License** (compatible with distributing Shri Anveshaka under GNU AGPLv3).
- **Legal & Trademark Notice:** [`NOTICE.md`](./NOTICE.md)
- **Contributor License Agreement:** [`CLA.md`](https://github.com/Shriradhakrishnasharnam-Informatics/.github/blob/main/CLA.md)

---

### Attribution

- **English:** A Shriradhakrishnasharnam Informatics Initiative
- **हिन्दी:** श्रीराधाकृष्णशरणम् इन्फॉर्मेटिक्स का एक उपक्रम
- **संस्कृतम्:** श्रीराधाकृष्णशरणम् इन्फॉर्मेटिक्स इत्यस्य उपक्रमः
- **Source Code (GNU AGPLv3):** <https://github.com/Shriradhakrishnasharnam-Informatics/shri-anveshaka>
- **Official Portal:** <https://shriradhakrishnasharnam-informatics.github.io/>

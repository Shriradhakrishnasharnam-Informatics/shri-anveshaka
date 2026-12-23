# Shri Anveshaka | श्री अन्वेषकः

**Privacy-Hardened, Extension-Capable Android Web Browser Built on Mozilla GeckoView**

[![Repository](https://img.shields.io/badge/Repository-Shriradhakrishnasharnam--Informatics-1E1B4B?style=for-the-badge)](https://github.com/Shriradhakrishnasharnam-Informatics/shri-anveshaka)
[![Platform](https://img.shields.io/badge/Platform-Android_(API_34%2B)-2E7D32?style=for-the-badge)](#technical-stack)
[![Engine](https://img.shields.io/badge/Engine-Mozilla_GeckoView-D84315?style=for-the-badge)](#architectural-design)
[![License: MIT](https://img.shields.io/badge/License-MIT-B45309?style=for-the-badge)](./LICENSE)
[![Languages](https://img.shields.io/badge/UI-हिन्दी_%7C_English_%7C_संस्कृतम्-6A1B9A?style=for-the-badge)](#trilingual-interface)

---

## Executive Overview

**Shri Anveshaka** is an open-source, privacy-first Android web browser developed under **Shriradhakrishnasharnam Informatics**. Engineered for users, researchers, and developers who require desktop-grade web standards on Android smartphones and tablets, Shri Anveshaka eliminates commercial telemetry, advertising networks, and unnecessary background services.

Rather than maintaining an unpatchable dual-engine bundle, Shri Anveshaka standardizes on **Mozilla GeckoView**—delivering modern web rendering, WebExtension compatibility, and streamlined security maintenance within a disciplined, auditable codebase.

---

## Architectural Design

* **Single-Engine Security Model:** Built exclusively on Mozilla GeckoView to maintain a lean APK footprint, timely upstream security updates, and native WebExtension API support.
* **Strict Session Isolation:** Supports ephemeral browsing sessions with single-action clearing of cookies, cache, IndexedDB, and site storage upon exit.
* **Zero Background Overhead:** No telemetry pipelines, no crash-reporting beacons, no promotional home-screen feeds, and minimal Android runtime permissions.
* **Tablet and Desktop Ergonomics:** Designed for full-screen productivity on both mobile phones and large-screen Android tablets, featuring responsive tab management and desktop-mode rendering defaults.

---

## Core Capabilities

| Capability | Description |
| :--- | :--- |
| **Tracker and Script Defense** | Built-in content blocking defaults with support for privacy-focused WebExtensions (such as uBlock Origin and script-control add-ons). |
| **Granular Permission Controls** | Explicit, per-site governance over location, camera, microphone, clipboard, and background data access. |
| **One-Tap Session Purge** | Instant clearing of active tabs, browsing history, cookies, and local storage for clean-room web sessions. |
| **Devanagari Typography Support** | Optimized rendering for Unicode Devanagari scripts (`Noto Sans Devanagari` and `Noto Serif Devanagari`) alongside high-contrast Light, Dark, and Grayscale-compatible UI themes. |
| **Offline Reading and Archival** | Local page saving and bookmark portability via standard JSON export and import. |

---

## Trilingual Interface

All application menus, settings, permission prompts, and status indicators are natively localized across three languages with instant switching:

* **हिन्दी (Hindi):** `श्री अन्वेषक`
* **English:** `Shri Anveshaka`
* **संस्कृतम् (Classical Sanskrit):** `श्री अन्वेषकः`

---

## Technical Stack

* **Language:** Kotlin
* **Rendering Engine:** Mozilla GeckoView (Android Components)
* **Build System:** Gradle (Kotlin DSL)
* **Target SDK:** Android 14+ (API Level 34 and above)
* **CI/CD:** Automated APK compilation and verification via GitHub Actions

---

## Development Roadmap

1. **Phase 1 — Core Browser Shell:** Kotlin application wrapper integrating GeckoView, multi-tab management, custom address bar, desktop-site toggle, and one-tap session data clearing.
2. **Phase 2 — Extension and Privacy Engine:** WebExtension installation workflow, strict tracking-protection presets, and per-origin permission management.
3. **Phase 3 — Trilingual Localization and Accessibility:** Complete Hindi, English, and Classical Sanskrit string resources, tablet-optimized tab strip, and grayscale-legible high-contrast themes.
4. **Phase 4 — Reproducible Releases:** Signed APK artifacts distributed automatically through GitHub Releases with SHA-256 checksums.

---

## Building From Source

### Prerequisites

* JDK 17 or newer
* Android SDK (API 34+) and Android Gradle Plugin
* Git

### Build Steps

```bash
git clone [https://github.com/Shriradhakrishnasharnam-Informatics/shri-anveshaka.git](https://github.com/Shriradhakrishnasharnam-Informatics/shri-anveshaka.git)
cd shri-anveshaka
./gradlew assembleDebug

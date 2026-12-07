# FocusFlow — Offline Digital Wellbeing & Productivity APK

**FocusFlow** is a 100% offline, account-free Android application built with Kotlin, Jetpack Compose, Material 3, Room Database, DataStore, and WorkManager, featuring an ultra-minimal Regain-inspired 4-tab dark aurora interface.

---

## 1. Generated APK Deliverables & Signing Identity

- **Signed Release APK**: `FocusApp_Offline_Release.apk` (also at `app/build/outputs/apk/release/app-release.apk` and `.build-outputs/FocusApp_Offline_Release.apk`, ~14 MB)
- **Debug APK**: `.build-outputs/app-debug.apk` (and `app/build/outputs/apk/debug/app-debug.apk`, ~20 MB)
- **Release Signing Keystore**: `my-upload-key.jks` (alias `upload`, RSA 2048-bit, verified via `apksigner` SHA-256 `c4105b22665f9c99c5a4bad4b232a0a52795ed79019226d54e2c7aa70f468886`)
- **Application ID**: `com.aistudio.focusflow.k7m2x9`

---

## 2. Installation Instructions

1. Export the project or download `FocusApp_Offline_Release.apk` from the workspace / AI Studio APK generator.
2. Transfer `FocusApp_Offline_Release.apk` to your Android device (Android 7.0 / API 24 or higher).
3. Tap the APK file in your device's file manager and allow **Install unknown apps** if prompted.
4. Launch **FocusFlow** from your home screen—no login, registration, subscription, or payment is required.

---

## 3. Navigation & Minimal Dark Aurora Design

- **4 Minimal Primary Tabs**: **Home**, **Focus**, **Block**, and **Insights**, styled on an obsidian dark aurora palette (`#080B10` canvas, frosted slate cards with `1dp` hairline borders, `#4ADE9B` emerald accents; Light mode toggleable in Settings).
- **Focused Secondary Routes**: **Offline AI Coach**, **Goals & Settings**, and **YouTube Study Mode** are tucked cleanly into header actions to keep the main workspace calm and uncluttered.

---

## 4. Permission Setup Guide

FocusFlow explains each Android system permission before routing you to Settings:

1. **Usage Access (`PACKAGE_USAGE_STATS`)**: Reads real daily, weekly, and monthly screen time and enforces per-app daily usage limits. Open **Home** or **Insights** -> tap **Grant Usage Access** -> toggle **FocusFlow** on.
2. **Accessibility Service (`BlockerAccessibilityService`)**: Detects foreground app launches, **YouTube Shorts**, and **Instagram Reels** feeds in real time (`GLOBAL_ACTION_BACK` + mindful reminder screen). Open **Block** -> **Enable Service** -> enable **FocusFlow App Blocker**.
3. **Notification Access (`FocusNotificationListenerService`)** *(Optional)*: Enables app-wise notification counts, categorization, and automatic snoozing during Focus Mode. Open **Block -> Web & Alerts** -> **Grant Notification Access**.
4. **Local VPN (`LocalDnsVpnService`)** *(Optional)*: Filters blocked domains (`youtube.com`, `reddit.com`, custom domains) on-device via local DNS without external servers. Open **Block -> Web & Alerts** -> toggle **Website Blocker**.
5. **Notifications (`POST_NOTIFICATIONS`)** *(Android 13+, Optional)*: Shows the persistent Focus Timer controls and 80% daily limit warning alerts.

---

## 5. Feature Implementation Report

- **Screen-Time Tracking**: Real `UsageStatsManager.queryEvents()` tracking synced into Room `usage_snapshots` for Daily, 7-Day Weekly, and 30-Day Monthly charts, 24-hour peak distraction heatmap, launch counts, category splits, and inline Quick-Limit bottom sheets.
- **Short-Form Feed Shields (YouTube Shorts & Instagram Reels)**: Dedicated Accessibility view-ID scanner (`ShortFormFeedDetector`) that automatically exits Shorts and Reels while keeping long-form YouTube search, videos, and Instagram DMs/posts accessible.
- **YouTube Study Mode**: Built-in distraction-free WebView with editable whitelisted educational channels, lecture search bar, `/shorts` URL blocking, and injected CSS hiding comments, reels shelves, and unrelated recommendations.
- **Focus Studio, Stopwatch & Subject Tags**: Drift-free foreground `FocusTimerService` (`SystemClock.elapsedRealtime()`) supporting **Pomodoro** (`1x`–`6x` rounds + long break), **Stopwatch** (count-up focus tracking), **Deep Study**, **Custom**, subject tags (`Deep Focus`, `Coding`, `Math`, `Reading`, `Exam Prep`, `Writing`), Allowed Apps during Focus, and procedural DSP offline **Ambient Soundscapes** (`Brown Noise`, `Gentle Rain`, `Forest Breeze`).
- **App Blocking, Schedules & Mindful Friction**: Launchable app discovery, Block/Unblock switches, temporary timed locks (`30m`/`1h`/`2h`), recurring schedules with overnight support, Strict Mode (cooldown or SHA-256 PIN), and configurable Mindful Launch Friction (`Breathing Pause`, `Intention Typing`, or `Mental Math`) with a 5-minute grace pass.
- **Home Screen Widget**: `FocusGlanceWidgetProvider` displaying live daily screen time, streak badge, active countdown or stopwatch timer status, and one-tap deep link to Focus Studio.
- **Website Blocker & Notification Manager**: Local DNS `VpnService` with Blocklist & Allowlist, plus `NotificationListenerService` statistics, categorization, and Focus snoozing.
- **Offline AI Coach, Streaks & Backup**: Deterministic `OfflineAiCoachEngine`, local challenges/rewards, companion growth stages, Android Sharesheet summaries, and local SAF JSON Backup/Restore.

---

## 6. Known Limitations

- **Cloud & Social Features Excluded**: Login, subscriptions, payment gateways, cloud sync, and online multiplayer leaderboards are excluded by design; challenges and backups run 100% locally.
- **No Reference APK Provided**: Built independently from Regain's core UX and productivity feature set because no reference APK binary was attached in the workspace.
- **Verification**: Compiled cleanly, signed via `apksigner verify`, and validated with 21/21 unit + Robolectric + Compose UI tests (`gradle :app:testDebugUnitTest`).

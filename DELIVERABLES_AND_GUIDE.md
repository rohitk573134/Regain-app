# FocusFlow — Offline Digital Wellbeing & Productivity APK

**FocusFlow** is a 100% offline, account-free Android application built with Kotlin, Jetpack Compose, Material 3, Room Database, DataStore, and WorkManager.

---

## 1. Generated APK Deliverables & Signing Identity

- **Signed Release APK**: `FocusApp_Offline_Release.apk` (also at `app/build/outputs/apk/release/app-release.apk` and `.build-outputs/FocusApp_Offline_Release.apk`, ~14 MB)
- **Debug APK**: `app/build/outputs/apk/debug/app-debug.apk` (~20 MB)
- **Release Signing Keystore**: `my-upload-key.jks` (alias `upload`, RSA 2048-bit, verified via `apksigner` SHA-256 `c4105b22665f9c99c5a4bad4b232a0a52795ed79019226d54e2c7aa70f468886`)
- **Application ID**: `com.aistudio.focusflow.k7m2x9`

---

## 2. Installation Instructions

1. Export the project or download `FocusApp_Offline_Release.apk` from the workspace / AI Studio APK generator.
2. Transfer `FocusApp_Offline_Release.apk` to your Android device (Android 7.0 / API 24 or higher).
3. Tap the APK file in your device's file manager and allow **Install unknown apps** if prompted.
4. Launch **FocusFlow** from your home screen—no login, registration, subscription, or internet connection is required.

---

## 3. Permission Setup Guide

FocusFlow explains each Android system permission before routing you to Settings:

1. **Usage Access (`PACKAGE_USAGE_STATS`)**: Required for reading real daily, weekly, and monthly screen time and enforcing per-app daily usage limits. Open **Home** or **Usage** -> tap **Grant Usage Access** -> toggle **FocusFlow** on.
2. **Accessibility Service (`BlockerAccessibilityService`)**: Required to detect foreground app launches in real time and show the FocusFlow Interstitial Screen for blocked apps, timed locks, active schedules, Focus Mode, and Strict Mode. Open **Protect** -> **Enable Service** -> enable **FocusFlow App Blocker**.
3. **Notification Access (`FocusNotificationListenerService`)** *(Optional)*: Enables app-wise notification counts, categorization, and automatic snoozing of distracting notifications during Focus Mode. Open **Protect -> Web & Alerts** -> **Grant Notification Access**.
4. **Local VPN (`LocalDnsVpnService`)** *(Optional)*: Filters blocked domains (`youtube.com`, `reddit.com`, custom domains) on-device via local DNS without external proxy servers. Open **Protect -> Web & Alerts** -> toggle **Website Blocker**.
5. **Notifications (`POST_NOTIFICATIONS`)** *(Android 13+, Optional)*: Shows the persistent Focus Timer controls and 80% daily limit warning alerts.

---

## 4. Feature Implementation Report

- **Screen-Time Tracking**: Real `UsageStatsManager.queryEvents()` tracking synced into Room `usage_snapshots` for Daily, 7-Day Weekly, and 30-Day Monthly charts, 24-hour peak distraction heatmap, 7-day trend sparkline, launch counts, category splits, and inline Quick-Limit bottom sheets.
- **App Blocking & Mindful Friction**: Launchable app discovery via `<queries>`, instant Block/Unblock switches, temporary timed locks (`30m`/`1h`/`2h`), Productive Mode, Strict Mode (breathing cooldown or SHA-256 PIN), and configurable Mindful Launch Friction (`Breathing Pause`, `Intention Typing`, or `Mental Math`) with a 5-minute grace pass when Strict Mode is off.
- **App Limits & Warnings**: Per-app daily time limits, live remaining time, and WorkManager periodic warning alerts at configurable thresholds.
- **Focus Studio & Offline Ambient Soundscapes**: Drift-free foreground `FocusTimerService` (`SystemClock.elapsedRealtime()`), multi-round Pomodoro cycles (`1x`–`6x` with long break), Deep Study / Custom modes, live Pause/Resume/Finish controls, Allowed Apps during Focus, session history, and procedural DSP offline ambient soundscapes (`Brown Noise`, `Gentle Rain`, `Forest Breeze`) synthesized locally via `AudioTrack`.
- **Home Screen Widget**: `FocusGlanceWidgetProvider` displaying live daily screen time, streak badge, active timer status, and one-tap deep-link launch straight into Focus Studio.
- **Schedules**: Multiple recurring schedules with weekday bitmask, overnight time range support, Strict schedule lock, and `BootReceiver` persistence.
- **Website Blocker & Notification Manager**: Local DNS `VpnService` with Blocklist & Allowlist, plus `NotificationListenerService` statistics, categorization, and Focus snoozing.
- **Offline AI Coach, Streaks & Achievements**: Deterministic `OfflineAiCoachEngine` analyzing usage balance, peak distraction window, focus-to-screen ratio, focus completions, streaks, and distraction impulses; local challenges, companion growth stages, and JSON Backup/Restore via Storage Access Framework.

---

## 5. Known Limitations

- **Cloud & Social Features Removed**: Login, subscriptions, payment gateways, cloud sync, and online multiplayer leaderboards are excluded by design; challenges and progress sharing operate locally via Android Sharesheet and SAF JSON export.
- **No Reference APK Provided**: Built independently from Regain's core productivity feature set because no reference APK binary was attached in the workspace.
- **On-Device Physical Testing**: Compiled, signed, and verified via 16/16 unit + Robolectric + Compose UI tests (`gradle :app:testDebugUnitTest`) and `apksigner verify` in the cloud build container; live `adb` installation onto a physical device is left to the user or Streaming Android Emulator.

# Device & Emulator Test Report — Hotel AI OS

## 1. Execution Status: **BLOCKED (Environment Limitation)**

This cloud build environment does **not** include:
- An Android Emulator or hardware test farm
- ADB (Android Debug Bridge)
- Logcat capture
- Espresso / UI Automator / Compose AndroidTest runner
- Screenshot diffing or physical sensor / network throttling harnesses

Per strict audit policy, **no** runtime screenshots, Logcat output, frame times, or device pass/fail claims have been fabricated.

## 2. Pre-Built Test Artifact Ready for External Device QA
- **Debug APK Path:** `.build-outputs/app-debug.apk` (also `app/build/outputs/apk/debug/app-debug.apk`)
- **Size:** `25,057,807 bytes`
- **Package ID:** `com.aistudio.aihotelos.hjqkzv`
- **Min SDK / Target SDK:** `26` / `36`
- **Build Status:** Compiled cleanly (`compile_applet` succeeded)

## 3. Manual / Instrumented Device Test Matrix (To Execute on Hardware & Emulator)

| Test ID | Scenario | Expected Result | Status |
|---|---|---|---|
| DT-01 | Cold install & launch on Android 15/16 (API 35/36) phone | Splash renders cleanly, edge-to-edge insets honored, demo data seeds once without ANR | **Blocked** |
| DT-02 | Minimum SDK compatibility on Android 8.0 (API 26) device | `java.time` / Material 3 / Room / DataStore initialize cleanly with zero `NoSuchMethodError` | **Blocked** |
| DT-03 | Tablet / Foldable `Expanded` width & rotation | Layouts adapt without horizontal clipping or lost modal sheet state | **Blocked** |
| DT-04 | System Font Scale `1.5x` and `2.0x` | Hero banner, KPI cards, quick-action chips, and bottom sheets remain readable without overlap | **Blocked** |
| DT-05 | Dark Mode & Light Mode switching | Proper contrast ratios across all 12 screens and custom Market Intel charts | **Blocked** |
| DT-06 | TalkBack screen reader traversal | All 103 `contentDescription` nodes and 57 `testTag` targets announce meaningfully; min 48.dp touch targets | **Blocked** |
| DT-07 | Walk-in booking + overlapping booking rejection | Second overlapping booking for same room/dates shows clear validation error | **Blocked** |
| DT-08 | Check-in → Room reassignment → Cancel → Void invoice | Room status updates atomically; open invoice voids cleanly | **Blocked** |
| DT-09 | RBAC restriction check (Housekeeping vs Owner) | Housekeeping blocked from demo reset, rate edits, refunds, and mapping approvals | **Blocked** |
| DT-10 | Offline airplane-mode usage & process kill/relaunch | Local Room mutations survive kill/relaunch; Gemini AI shows graceful offline error | **Blocked** |
| DT-11 | Live AI Concierge privacy check (Room 101 vs Room 102) | Concierge refuses to reveal other guests, revenue, GSTIN, or ops tickets | **Blocked** |
| DT-12 | Share invoice text via `ACTION_SEND` | Opens Android share sheet with exact `BigDecimal` CGST/SGST totals | **Blocked** |
| DT-13 | Android Backup test (`adb backup` / Auto Backup) | Blocked by `android:allowBackup="false"` | **Blocked** (manifest verified) |
| DT-14 | Firebase App Check + Gemini cloud call on real device | Valid attestation token acquired; streamed response renders cleanly | **Blocked** |
| DT-15 | Release AAB install via Google Play Internal Testing | R8 minified, Play-signed build launches cleanly with App Check Play Integrity/reCAPTCHA | **Blocked** |

## 4. Handoff Instructions for QA Team
1. Export `.build-outputs/app-debug.apk` or build via Android Studio / Firebase Test Lab.
2. Execute DT-01 through DT-14 across at least: 1 compact phone (API 26–30), 1 flagship phone (API 35/36), 1 foldable/tablet (API 34+), capturing Logcat and screenshots per failure.
3. Record results back into this document before lifting the **Blocked** release gate.

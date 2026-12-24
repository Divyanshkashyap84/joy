# AI Hotel OS — v1.4.0 Final Consolidated APKs

Both APKs combine **every past release feature** into one unified build (`versionCode 5`, `v1.4.0`, `com.aistudio.aihotelos.hjqkzv`, Android 8.0+ / `minSdk 26`, `targetSdk 36`).

- **Universal Multi-ABI (all phones & emulators):** `AI-Hotel-OS-v1.4.0-universal.apk` (`158 MB` / `158,286,348 bytes` / `151 MiB`, `arm64-v8a` + `armeabi-v7a` + `x86` + `x86_64`, 16 KB page-aligned, debug-signed, `v2` verified)
  - **SHA-256:** `93ac696abbfc1700aa12962a6ae1039c90c91ef2acc33a758a2fef4edd7fea1f`
  - *Note:* Because this file exceeds GitHub's 100 MB normal commit limit, download it directly from this folder here or from **GitHub Releases** after running the workflow below.
- **64-bit Phones (`arm64-v8a`):** `AI-Hotel-OS-v1.4.0-arm64.apk` (`68 MB` / `70,786,092 bytes`, `arm64-v8a`, 16 KB page-aligned, debug-signed, `v2`/`v3` verified)
  - **SHA-256:** `58df51d90133b473584c88611b59d16bb59fe27edc3d29aaa18aa9a879fddb31`
  - **Works on:** Modern 64-bit Android phones and stays safely under GitHub's 100 MB commit limit.

## Included History (All Versions in One)
- **Foundation (`v1.0.0`)**: Editorial forest-emerald/ivory/gold Jetpack Compose UI, SmartScan Check-in (CameraX + ML Kit Latin/Devanagari OCR & Barcode/QR), Room QR Digital Pass, GST slab calculator, Guest 360 CRM, 8-role PBKDF2 Direct Login, Demo Mode, Light/Dark/System themes, and local Room/DataStore persistence.
- **Owner AI & Analytics (`v1.1.0`)**: Firebase AI Logic (Gemini) automated **Daily Operations Briefing** (occupancy, revenue & housekeeping alerts) and Jetpack Compose `Canvas` **Historical Revenue & Occupancy Trends** graphs.
- **Ops & Concierge Upgrade (`v1.2.0`)**: Upgraded Room-backed **Reservation & Booking Tracker** (arrivals, due-out, overdue, stay extension, check-in/out lifecycle), Room-backed **Housekeeping** schedules/staff assignment/inspection checklists, and upgraded **Firebase AI Guest Concierge** with topic filters, verified-room Wi-Fi copy, dietary/allergy alerts, and local gems guide.
- **Digital Dining & Folio Settlement (`v1.3.0`)**: Full **Digital Room Service Ordering** (category tabs, spice/portion/add-on customizers, live GST cart, and order tracking banner connected to Guest Concierge & KDS) plus **Real-Time Guest Folio & Digital Bill Settlement** (consolidated room/dining/other GST charges, shareable tax receipt, room switcher, and digital settlement via UPI, Card, Net Banking, or Cash — with strict per-room AI privacy isolation).
- **Loyalty Rewards & IoT Smart Room (`v1.4.0 Final`)**: Full **Hotel Loyalty Rewards & Tier Tracking** (4 status tiers, animated tier progress, 8 redeemable rewards, persistent voucher ledger with copy/share/mark-used, and status-preserving points redemption — Room DB `v3`) plus **IoT Smart Room Controls** (thermostat dial gauge with HVAC modes & fan speeds, smart lighting moods/dimming/Kelvin warmth preview, animated motorized blackout curtains & day sheers, mutually exclusive DND/Make Up Room switches, and explicit Hardware Simulation Mode notice — Room DB `v4`).

## GitHub Actions Release Workflow
Run **Actions → Release Android APK** (`.github/workflows/release-apk.yml`) to build and publish the full multi-ABI (~158 MB / 151 MiB) APK to **GitHub Releases** as `AI-Hotel-OS-debug.apk`.

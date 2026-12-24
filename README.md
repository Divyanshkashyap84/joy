# AI Hotel OS (Android)

Native Kotlin & Jetpack Compose rewrite of **AI Hotel OS** (`DSCYBERS/hoteljoy-ai`), preserving the luxury forest-emerald, warm ivory, and antique gold editorial design along with core PMS, SmartScan Check-in, guest concierge, operations, revenue intelligence, and Gemini AI workflows.

## 📲 Download Android APK (One-Click)

[![Download APK](https://img.shields.io/badge/Download_APK-v1.4.0_Final_(68_MB)-1F6E57?style=for-the-badge&logo=android&logoColor=white)](./releases/AI-Hotel-OS-v1.4.0-arm64.apk)

**[⬇️ Direct Download: `AI-Hotel-OS-v1.4.0-arm64.apk`](./releases/AI-Hotel-OS-v1.4.0-arm64.apk)**

| Field | Universal (`158 MB`) | 64-bit Phones (`68 MB`) |
| --- | --- | --- |
| **Version** | `v1.4.0` Final Consolidated (`versionCode 5`) | `v1.4.0` Final Consolidated (`versionCode 5`) |
| **File** | [`releases/AI-Hotel-OS-v1.4.0-universal.apk`](./releases/AI-Hotel-OS-v1.4.0-universal.apk) | [`releases/AI-Hotel-OS-v1.4.0-arm64.apk`](./releases/AI-Hotel-OS-v1.4.0-arm64.apk) |
| **Architecture** | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` (16 KB page-aligned) | `arm64-v8a` (standard 64-bit Android phones, 16 KB page-aligned) |
| **Size** | `158 MB` (`158,286,348 bytes` / `151 MiB`, debug-signed `v2`) | `68 MB` (`70,786,092 bytes`, debug-signed `v2`/`v3`) |
| **Android Requirement** | Android 8.0+ (`minSdk 26`, `targetSdk 36`) | Android 8.0+ (`minSdk 26`, `targetSdk 36`) |
| **SHA-256** | `93ac696abbfc1700aa12962a6ae1039c90c91ef2acc33a758a2fef4edd7fea1f` | `58df51d90133b473584c88611b59d16bb59fe27edc3d29aaa18aa9a879fddb31` |

### Install on Android in 3 Steps
1. Tap the **Download APK** button or link above (on GitHub, tap **View raw / Download** on the opened file page).
2. Open `AI-Hotel-OS-v1.4.0-arm64.apk` (or `AI-Hotel-OS-v1.4.0-universal.apk`) from your notifications or **Files / Downloads** app.
3. If prompted, allow **Install unknown apps** for your browser/file manager, then tap **Install**.

> **GitHub Note:** `AI-Hotel-OS-v1.4.0-universal.apk` (`158 MB`) is included locally in `releases/`, and exceeds GitHub's 100 MB normal commit limit—use **Actions → Release Android APK** (`.github/workflows/release-apk.yml`) to publish it to **GitHub Releases** as `AI-Hotel-OS-debug.apk`. See [`releases/README.md`](./releases/README.md) for checksums and details.

## Key Features

- **SmartScan Guest Check-in**: One-tap document scanner with ISO ID-1 framing crop, parallel ML Kit Latin + Devanagari OCR and Barcode/QR scanning, adaptive high-contrast Pass 2 fallback, cross-validation strip, field-level confidence pills, inline review checkboxes, postal PIN fallback, and check-in gating.
- **Executive Dashboard, Daily AI Briefing & Analytics Graphs**: Pull-to-refresh dashboard with a guided 4-step **Daily Flow** stepper, **Daily Executive Briefing** powered by Firebase AI Logic (Gemini) summarizing occupancy, revenue, and housekeeping alerts, interactive Jetpack Compose `Canvas` historical **Revenue & Occupancy Trends** graphs, live occupancy %, collected vs. open folio revenue, city demand events, and recent audit activity.
- **AI Manager, Guest Concierge & Digital Room Service (Firebase AI Logic)**: Streaming multi-turn Gemini chat grounded in live local property data, switchable between staff **AI Manager** and **Guest Concierge** modes. Concierge mode includes topic filters (**Amenities**, **Local Gems**, **Room Service**, **Stay & Care**), dietary/allergy personalization, an interactive guide sheet, verified-room Wi-Fi reveal/copy, quick housekeeping requests, contextual follow-up actions, **Digital Room Service Ordering** (category tabs, spice/portion/add-on customizers, live 5% GST cart, active order tracking banner), and direct **View Bill**, **Rewards**, and **Smart Room** access.
- **Front Desk, Reservations, GST Billing & Guest Folio**: Room-backed reservation and booking tracker with priority sorting, arrival/due-out/overdue counts, stay extension, check-in/check-out/no-show lifecycle tracking, automatic Indian hospitality GST slab calculation (0% ≤ ₹1,000, 12% ₹1,001–₹7,500, 18% > ₹7,500), Guest 360 CRM directory, Invoices ledger, and a **Real-Time Guest Folio & Digital Settlement** screen consolidating room, restaurant, and service charges with shareable tax receipts and digital settlement via UPI, Card, Net Banking, or Cash.
- **Hotel Loyalty Rewards & Tier Tracking**: Persistent Room-backed loyalty program (`loyalty_vouchers`) accessible from Guest Concierge and Desk → Guests & CRM, featuring 4 status tiers (`Silver`, `Gold`, `Platinum`, `Royal`), animated tier progress, 8 curated redeemable rewards, voucher issuance/copy/share/mark-used ledger, and points redemption that never demotes a guest's earned status tier.
- **IoT Smart Room Controls (Hardware Simulation Mode)**: Room-backed in-room control suite (`smart_room_controls`) accessible from Guest Concierge and Rooms & Care → Rooms & QR, with a `Canvas` semicircular thermostat dial gauge, HVAC modes and fan speeds, live Kelvin warmth lighting mood grid and dimming sliders, animated blackout curtains and day sheers, and mutually exclusive DND / Make Up Room toggles — clearly marked as **Hardware Simulation Mode** when no physical hub is attached.
- **Rooms, Smart QR & Housekeeping Operations**: Floor-filtered room board with **Room QR Digital Pass** sheet, Room-backed **Housekeeping** schedules (`Schedule` / `Room Status` / `Staff` views), shift and staff assignment, itemized inspection checklists with supervisor sign-off, and Maintenance ticket queue.
- **Enterprise Suite Hub** (grouped into `01 · Guests`, `02 · Growth`, `03 · Setup`):
  - **In-Room Dining & KDS**: Curated dining menu, quick room-charge ordering, and Kitchen Display Queue (`New` → `Preparing` → `Ready` → `Served`).
  - **Market Intel & Revenue**: Tracked city demand events, AI pricing recommendations (Approve applies new nightly BAR across matching rooms), and interactive Event-to-Revenue simulator.
  - **Property & Wi-Fi Settings**: Editable hotel identity, guest Wi-Fi SSID/password, timings, GSTIN, and curated nearby attractions.
  - **8-Role Access Control & Appearance**: Local PBKDF2-HMAC-SHA256 **Direct Login** across all 8 staff roles (`super_admin` to `maintenance`) with first-run password setup, lockout protection, admin password reset, session locking, Audit Trail, View-Only Demo Mode, and Light / Dark / System themes.

## Architecture & Tech Stack

- **UI**: Kotlin, Jetpack Compose, Material 3 (adaptive `NavigationBar` on phones / `NavigationRail` on tablets, 90Hz/120Hz highest-refresh-rate selection), Playfair Display + Plus Jakarta Sans bundled locally
- **Scanning & OCR**: CameraX, ML Kit Text Recognition (Latin & Devanagari), ML Kit Barcode/QR Scanning
- **Persistence**: Room (SQLite + KSP) for offline-first property data, DataStore Preferences for role/auth/guide/theme settings
- **AI**: Firebase AI Logic (`Firebase.ai`) + Firebase App Check (no API keys required)
- **Min SDK / Target SDK**: 26 / 36

## Limitations & Omitted Integrations

- External cloud backend connectors (Supabase, Neon PostgreSQL, Cloudflare R2/Turnstile, live OTA XML connectors for Booking.com/Expedia/Agoda, real payment gateways, Clerk cloud auth, and multi-tenant SaaS provisioning) are replaced with local Room/DataStore persistence and pre-seeded Horizon Grand Heritage Hotel data.
- Role-based Direct Login is verified locally on-device using salted `PBKDF2WithHmacSHA256` (no hardcoded passwords and no external auth server required); the Clerk Sign In tab displays local status guidance.

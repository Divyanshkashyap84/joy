# UI / UX & Accessibility Audit — Hotel AI OS

## 1. Scope & Runtime Limitation
- **Static & Code-Level Audit:** Completed across theme tokens, navigation components, key screens, and interactive controls.
- **Visual / Emulator / TalkBack / Rotation / Multi-Window Testing:** **Blocked** — no Android Emulator, ADB, physical device, or screenshot runner is available in this container.

## 2. Design System & Component Review
- **Material 3 Compliance:** Uses centralized `Theme.kt`, `Color.kt`, and `Type.kt` with Material 3 components (`Surface`, `Card`, `Scaffold`, `OutlinedButton`, modal bottom sheets, status pills).
- **Dead Click Handlers:** Static check found **zero** `onClick = {}` empty placeholder handlers across `app/src/main/java/`.
- **Honest Data Representation (Remediated):**
  - `DashboardScreen.kt` previously displayed a hardcoded 14-point multiplier revenue trend curve and a static `"+14.2% pace"` badge. Replaced with real `invoices` aggregation grouped by `createdDate`. When fewer than 2 distinct billing dates exist, an honest empty-state explanation is shown instead of fabricated trend lines.
  - `RoomsSheets.kt` previously fell back to a hardcoded `"HGH-Stay-2026!"` Wi-Fi password when missing; now displays `"Not configured"`.
  - `DeterministicQrCode` (`HotelComponents.kt` / `RoomsSheets.kt`) is now explicitly labeled `"Preview pattern only (not ISO scannable)"` so staff never mistake it for a real guest-scannable QR code.
- **Honest Sandbox Diagnostics:** `ChannelManagerEngine` state transitions emit `0` ms RTT honestly rather than synthetic `(350..680).random()` latencies. Note: initial sandbox fixture records inside `ChannelManagerModels.kt:496–513` still display static seed latencies (tracked as P2 cleanup).

## 3. Accessibility & Semantics Metrics (Verified)
- **`Modifier.testTag(...)` annotations:** 57 occurrences across `app/src/main/java/`
- **`contentDescription` annotations:** 103 occurrences across `app/src/main/java/`
- **Touch target remediation:** Added `heightIn(min = 48.dp)` to `QuickActionChip` in `DashboardScreen.kt`.
- **Large font scaling:** Editorial property hero banner in `DashboardScreen.kt:167` uses `heightIn(min = 198.dp)` instead of fixed height to reduce clipping risk under large `fontScale`.
- **Directional icons warning:** Gradle compiler flagged 3 uses of deprecated `Icons.Rounded.TrendingUp` (`DashboardScreen.kt:366`, `MarketIntelScreen.kt:608,683`). Should migrate to `Icons.AutoMirrored.Rounded.TrendingUp` for proper RTL mirroring.

## 4. Screen-by-Screen Audit Status

| Screen / Component | Lines | Audit Finding | Runtime Status |
|---|---:|---|---|
| `DashboardScreen.kt` | 676 | Real invoice aggregation chart, 48.dp quick action chips, honest empty state | **Blocked** (device render) |
| `DeskScreen.kt` / `DeskSheets.kt` | 753 / 719 | Full front-desk UI; deprecated `menuAnchor()` calls (`DeskSheets.kt:126,169`) | **Blocked** (device render) |
| `RoomsOpsScreen.kt` / `RoomsSheets.kt` | 536 / 398 | Wi-Fi fallback removed, QR preview labeled; deprecated `menuAnchor()` (`RoomsSheets.kt:271,347`) | **Blocked** (device render) |
| `AiManagerScreen.kt` | 518 | Clear manager/concierge chat separation; no voice mic button (since voice is unimplemented) | **Blocked** (device render) |
| `ChannelManagerScreen.kt` / `ChannelManagerTabs.kt` | 959 / 635 | Transparent sync status tabs; `ChannelReadinessTab.kt` displays sandbox status | **Blocked** (device render) |
| `MarketIntelScreen.kt` / `MarketIntelCharts.kt` | 1,235 / 483 | Rich Canvas charts; file exceeds 500 LOC maintainability threshold; seeded market data | **Blocked** (device render) |
| `SuiteMoreScreen.kt` / `SuiteSubViews.kt` | 419 / 857 | Finance, guest CRM, dining, audit, staff role switcher | **Blocked** (device render) |

## 5. UX Defects & Recommendations
- **P2:** Migrate 3 `Icons.Rounded.TrendingUp` usages to `Icons.AutoMirrored.Rounded.TrendingUp`.
- **P2:** Migrate 4 deprecated `Modifier.menuAnchor()` usages to `MenuAnchorType` overload.
- **P2:** Replace `DeterministicQrCode` with an ISO/IEC 18004 QR generator (e.g., ZXing) once real guest portal URLs exist.
- **P2:** Add `testTag` coverage consistently across secondary bottom-sheet form inputs and confirmation dialogs before Espresso automation.
- **Blocked:** Perform full TalkBack focus-order walk, 200% fontScale verification, color-contrast measurement (light & dark themes), landscape/foldable `Expanded` layout verification, and gesture/edge-to-edge inset verification on physical devices.

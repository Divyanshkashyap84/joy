# Regression & Automated Unit Test Report — Hotel AI OS

## 1. Execution Summary
- **Command:** `./gradlew :app:testDebugUnitTest`
- **Result:** `BUILD SUCCESSFUL in 28s`
- **Total Tests Executed:** **23**
- **Passed:** **23**
- **Failed:** **0**
- **Errors:** **0**
- **Skipped:** **0**
- **Timestamp:** `2026-12-23T09:03:52Z`
- **XML Evidence Files:**
  - `app/build/test-results/testDebugUnitTest/TEST-com.aistudio.aihotelos.ChannelManagerEngineTest.xml` (10 tests, `0.352s`)
  - `app/build/test-results/testDebugUnitTest/TEST-com.aistudio.aihotelos.HotelAuditVerificationTest.xml` (13 tests, `0.089s`)

## 2. Detailed Test Results

### Suite A: `ChannelManagerEngineTest` (10 / 10 PASSED — `0.352s`)
| Test Case | Time | Status |
|---|---:|---|
| `reservation lifecycle publishes versioned ARI event to outbox` | `0.237s` | PASS |
| `high throughput replay test processes 500 events with zero duplicates` | `0.025s` | PASS |
| `overbooking protection calculates sellable rooms and enforces emergency stop sell` | `0.001s` | PASS |
| `self healing recovers transient failures and escalates auth and mapping conflicts` | `0.008s` | PASS |
| `rate calendar bulk update records history and undo restores exact prior rate` | `0.016s` | PASS |
| `discount stacking detector flags multiple stackable active offers on same channel` | `0.002s` | PASS |
| `monotonic version guard rejects stale out of order update` | `0.008s` | PASS |
| `idempotency guard prevents duplicate replay events` | `0.038s` | PASS |
| `indian hospitality GST slabs and CGST SGST split are exact` | `0.003s` | PASS |
| `resolving mapping conflict restores blocked connector` | `0.002s` | PASS |

### Suite B: `HotelAuditVerificationTest` (13 / 13 PASSED — `0.089s`)
| Test Case | Time | Status |
|---|---:|---|
| `sandbox sync healing pause resume and auth refresh report zero fake network latency` | `0.004s` | PASS |
| `inventory protection never returns negative sellable count under large buffer` | `0.001s` | PASS |
| `sandbox sync and self-healing emit UUID idempotency keys with zero collisions` | `0.025s` | PASS |
| `bigdecimal dining GST splits odd-paise tax accurately without losing a paisa` | `0.002s` | PASS |
| `loyalty tiers and next thresholds follow exact point brackets` | `0.000s` | PASS |
| `staff role hierarchy enforces least-privilege rank order` | `0.000s` | PASS |
| `bulk rate updates clamp floor and generate distinct idempotency keys` | `0.013s` | PASS |
| `channel commercials clamp within safe operational bounds` | `0.001s` | PASS |
| `bigdecimal hospitality GST preserves exact paise invariants across slab boundaries` | `0.001s` | PASS |
| `rate calendar undo returns null safely when history is empty` | `0.035s` | PASS |
| `dead letter event retry stays blocked until connector auth or mapping is resolved` | `0.002s` | PASS |
| `ISO date validation and nights calculation handle valid and invalid inputs` | `0.001s` | PASS |
| `negative monetary inputs clamp safely to zero` | `0.001s` | PASS |

## 3. Regression Defect Caught & Fixed During Verification
- **Defect:** `DashboardScreen.kt:144–155` failed to compile under Kotlin 2.x because `.takeLast(14)` was invoked directly on `SortedMap.entries` (`MutableSet`) instead of a `List`.
- **Fix:** Added `.toList()` before `.takeLast(14)`. Subsequent `./gradlew :app:testDebugUnitTest` and `compile_applet` both succeeded cleanly.
- **Defect:** `ChannelManagerController.kt:142` and `:157` still emitted hardcoded `latencyMs = 460` and `410` on channel resume and auth refresh.
- **Fix:** Replaced both with `latencyMs = 0`, verified by `sandbox sync healing pause resume and auth refresh report zero fake network latency`.

## 4. Untested Areas (Test Coverage Gaps)
- **Robolectric / SQLite DAO Tests (`Missing`):** Repository transactions (`createReservation` overlap rejection, invoice voiding, room reassignment reconciliation, `AuditDao` `IGNORE` conflict behavior) are code-audited and compiled, but not yet exercised against an in-memory Robolectric SQLite database.
- **UI / Compose Automated Tests (`Missing` / `Blocked`):** No Espresso/ComposeTestRule tests executed in this emulator-free container.
- **OTA Contract & Network Tests (`Blocked`):** No live partner endpoints or backend server exist yet.
- **Security Penetration / Live AI Prompt-Injection Tests (`Blocked`):** Require running staging environment with Firebase Auth/App Check.

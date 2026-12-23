# Document Test Matrix — Hotel AI OS SmartScan Check-in

**Date:** 2026-12-23  
**JVM Test Suite Status:** 67/67 passed (`./gradlew :app:testDebugUnitTest`).  
**Physical Camera Capture Tests:** Pending real Android device (no emulator/ADB in build container).

## 1. Document Type Coverage
| Document Type | Classifier | Field Extraction | Checksum / Cross-Check | Back Side | Masking Rule | JVM Test Status | Real-Device Camera Status |
|---|---|---|---|---|---|---|---|
| Aadhaar Card | Keyword + Hindi + masked regex | Name, DOB/YOB, Gender, Address, PIN, QR hints | Verhoeff checksum + QR ↔ OCR suffix + dual-pass | Yes | Always `XXXX-XXXX-1234` (first 8 digits discarded) | **Verified** | Pending device |
| Indian Passport | TD3 MRZ (`P<IND`) / keyword | Name, DOB, Expiry, Gender, Nationality, Passport No. | ICAO 9303 7-3-1 MRZ + MRZ ↔ visual surname + expiry | No | `XXXXX1234` (last 4 only) | **Verified** | Pending device |
| International Passport | TD3 MRZ / keyword | Name, DOB, Expiry, Gender, Nationality, Passport No. | ICAO 9303 7-3-1 MRZ + MRZ ↔ visual surname + expiry | No | `XXXXX1234` (last 4 only) | **Verified** | Pending device |
| Driving Licence | Keyword / DL regex | Name, DOB, Expiry, Address, PIN, DL No. | Expiry check + front/back + dual-pass | Yes | Last 4 chars only | **Verified** | Pending device |
| Voter ID (EPIC) | Keyword / EPIC regex | Name, DOB/YOB, Gender, Address, PIN, EPIC No. | Front/back + dual-pass | Yes | Last 4 chars only | **Verified** | Pending device |
| PAN Card | Keyword + strict `AAAAA9999A` recovery | Name, DOB, PAN (with ambiguity normalization) | Normalization forces `requiresReview = true` | No | `XXXXXX123F` (last 4 only) | **Verified** | Pending device |
| Visa Document | Keyword (`VISA` + `ENTRY`/`PERMIT`/`VALID`) | Name, DOB, Expiry, ID token | Expiry check + dual-pass | No | Last 4 chars only | **Verified** | Pending device |
| Other Government ID | Fallback | Generic name, DOB, ID token, Address, PIN | Manual review warning always shown | Yes | Last 4 chars only | **Verified** | Pending device |

## 2. Adversarial & Edge-Case Matrix
| Scenario | Expected Behavior | Verified By |
|---|---|---|
| Digit ambiguity in PAN (`A8CDE12O4F`) | Repaired to `ABCDE1204F`, flagged in `correctedFieldKeys`, `requiresReview = true` | `SmartScanAccuracyEngineTest` |
| Digit ambiguity in 6-digit PIN (`S6OO38`) | Repaired to `560038`, flagged in `correctedFieldKeys`, `requiresReview = true` | `SmartScanAccuracyEngineTest` |
| Name mismatch across passes (`Karnal` vs `Komal`) | Legal name preserved verbatim from Pass 1, **never silently mutated**, `Dual-Pass OCR Agreement = false`, review required | `SmartScanAccuracyEngineTest` |
| Newline immediately after `Name:` (`DOB:` on next line) | Regex stops at end-of-line; `"Dob"` NOT appended to legal name | `SmartScanAccuracyEngineTest` (bug found & fixed) |
| QR ↔ OCR suffix mismatch (`9999` vs `1111`) | Conflict surfaced in Cross-Validation Strip (`passed = false`) | `SmartScanAccuracyEngineTest` |
| Expired passport / ID | `isExpired = true`, warning emitted, `Document Validity` check `false` | `SmartScanAccuracyEngineTest` |
| Future DOB (`2030-01-01`) | `DOB Sanity` check `false`, `FieldConfidence.LOW` | `SmartScanAccuracyEngineTest` |
| Underage guest (`< 18`) | Accompanying adult warning emitted | `SmartScanAccuracyEngineTest` |
| Unreadable / empty frame | `REQUEST_RECAPTURE` route skips wasted Pass 2 OCR | `SmartScanAccuracyEngineTest` |
| Glare / low light / blur preview frames | `evaluateLuminanceGrid` blocks auto-capture until 4 clean frames | `SmartScanIdParserTest` |

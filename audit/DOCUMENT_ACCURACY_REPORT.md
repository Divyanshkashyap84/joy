# Document Accuracy Report — Hotel AI OS SmartScan Check-in

**Date:** 2026-12-23  
**Package:** `com.aistudio.aihotelos.hjqkzv`  
**Build & Test Verification:** `./gradlew :app:testDebugUnitTest :app:compileReleaseKotlin` — **BUILD SUCCESSFUL** (67/67 JVM unit tests passing, 0 compiler errors, 0 warnings).

## 1. Executive Honesty Statement
- **No fabricated accuracy claims:** This environment has **no Android Emulator, no ADB, and no physical camera hardware**. End-to-end field accuracy percentages (e.g., 99% / 99.9%) over real-world photographed ID cards **cannot be claimed as achieved** until a labeled real-device benchmark dataset is executed.
- **What IS verified:** All pure-Kotlin parsing, masking, character-class disambiguation, adaptive routing, checksum validation, cross-validation, calibrated scoring, and review-gating logic has been verified via **18 JVM unit tests** (`SmartScanIdParserTest` + `SmartScanAccuracyEngineTest`) and full Debug + Release Kotlin compilation.

## 2. Multi-Stage Accuracy Architecture (Implemented)
| Stage | Implementation | Status |
|---|---|---|
| 1. Frame Quality Gate | `SmartScanIdParser.evaluateLuminanceGrid` — Y-plane luminance, glare ratio (>14%), Laplacian sharpness blur (<180), 4 consecutive stable frames required for auto-capture (`SmartScanCameraView.kt`). | Implemented (JVM logic verified; camera tuning pending device test) |
| 2. Card-Region Preprocessing | `SmartScanImageProcessor.cropToCardRegion` — central ISO ID-1 framing crop; `createEnhancedContrastCopy` — high-contrast grayscale RAM copy (`1.45f` contrast, `-24f` black shift). | Implemented (RAM-only) |
| 3. Multi-Script OCR + QR | `SmartScanOcrEngine` — ML Kit Latin (`16.0.1`) + Devanagari/Hindi (`16.0.1`) merged with deduplication, running in parallel with ML Kit Barcode Scanning (`17.3.0`, QR / PDF417 / Aztec). | Implemented & Compiled |
| 4. Adaptive Dual-Pass Routing | `SmartScanAccuracyEngine.decideNextRoute` — `PROCEED` (high-confidence MRZ/Verhoeff skips Pass 2), `RUN_SECONDARY_OCR` (triggers enhanced contrast Pass 2), `REQUEST_RECAPTURE` (unreadable frame). | Verified (JVM unit test) |
| 5. Document Classification | `Aadhaar`, `Indian Passport`, `International Passport`, `Driving Licence`, `Voter ID (EPIC)`, `PAN Card`, `Visa`, `Other Gov ID`. | Verified (JVM unit tests) |
| 6. Structured Zone Disambiguation | `repairDigitsOnly` / `repairLettersOnly` for `O/0`, `I/L/1`, `S/5`, `B/8`, `Z/2`, `G/6`, `D/0`, `Q/O` **strictly inside structured codes (PAN, 6-digit Indian PIN)**. Legal names are **never silently mutated**. | Verified (JVM unit tests) |
| 7. Independent Cross-Validation | ICAO 9303 7-3-1 MRZ check digits, MRZ ↔ visual surname check, Aadhaar Verhoeff checksum, dual-pass OCR agreement, QR ↔ OCR ID suffix match, front/back coverage, expiry, future-DOB, and under-18 checks. | Verified (JVM unit tests) |
| 8. Field-Level Confidence & Gate | Calibrated heuristic scoring (0–99, never LLM-invented) with **95% Auto-Accept Gate** (`ScannedGuestDraft.AUTO_ACCEPT_THRESHOLD_PCT`). Check-in button stays locked until every flagged field (`requiresReview == true`) is explicitly checked **Reviewed** or edited. | Verified (UI gating & unit tests) |

## 3. Real Bug Caught & Fixed During Verification
- **`SmartScanIdParser.extractLikelyName` newline bleed:** The original regex `[:\s]+([A-Za-z][A-Za-z\s.]{2,40})` matched `\n` and appended `" Dob"` from the subsequent line onto extracted guest names (caught by `SmartScanAccuracyEngineTest.evaluateMultiPass_dualPassDisagreementPenalizesAndNeverSilentlyMutatesLegalName`). Fixed by restricting whitespace matching to horizontal `[ \t]`.

## 4. Known Accuracy Limitations (Pending Physical-Device Validation)
1. **Perspective warp / homography:** `SmartScanImageProcessor` currently performs a central ISO ID-1 crop and contrast enhancement; full 4-corner perspective dewarp requires native OpenCV/ML corner detection (not bundled to avoid APK bloat).
2. **Regional scripts:** Latin (English/MRZ) and Devanagari (Hindi) are bundled offline; Gujarati and other Indic scripts are **not bundled** in this build.
3. **Format check ≠ government verification:** Verhoeff, MRZ check digits, and QR parsing validate structural consistency only — they do not authenticate documents against UIDAI, DigiLocker, or Passport Seva.

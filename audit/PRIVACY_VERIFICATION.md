# Privacy Verification — Hotel AI OS SmartScan Check-in

**Date:** 2026-12-23  
**Scope:** Static source verification of `SmartScanModels.kt`, `SmartScanImageProcessor.kt`, `SmartScanOcrEngine.kt`, `SmartScanIdParser.kt`, `SmartScanAccuracyEngine.kt`, `SmartScanCameraView.kt`, `SmartScanCheckInSheet.kt`, and `AndroidManifest.xml`.

## 1. Data Minimization & UIDAI Controls
| Control | Implementation | Verification |
|---|---|---|
| Aadhaar optionality | Passport, Driving Licence, Voter ID, PAN, Visa, and Other Gov ID are all accepted equally in the scanner & verification UI. | Verified in code (`IdDocumentType`, `SmartScanCheckInSheet.kt`) |
| Full Aadhaar never stored | `SmartScanIdParser.parseAadhaar` discards the first 8 digits immediately and outputs `XXXX-XXXX-1234`. `SmartScanAccuracyEngine.extractHintsFromQr` extracts only `takeLast(4)` from `uid="..."`. `SmartScanCheckInSheet` re-masks any manually typed 12-digit Aadhaar. | Verified via code & `extractHintsFromQr_neverRetainsFullTwelveDigitAadhaar` unit test |
| No unmasked ID images on disk | `SmartScanImageProcessor` operates strictly on in-memory `Bitmap` instances. `SmartScanOcrEngine` recycles derived `rotated`, `cropped`, and `enhanced` bitmaps inside `finally`. `SmartScanCheckInSheet` recycles the captured `bitmap` inside `finally`. | Verified via code inspection |
| Zero cloud upload of guest IDs | All OCR (`ML Kit Latin`, `ML Kit Devanagari`), Barcode/QR (`ML Kit Barcode`), parsing, checksums, and cross-validation run 100% locally on device. Neither `Firebase.ai` nor any HTTP client is called from SmartScan. | Verified via code inspection |
| Zero guest PII in logs | `SmartScanOcrEngine` logs only exception class names (`err.javaClass.simpleName`). `SmartScanCameraView` logs only `exception.imageCaptureError` integer codes. Raw OCR text and QR payloads are never logged. | Verified via code inspection |
| Zero broad storage permissions | Photo fallback uses the zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`). No `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES` declared. `CAMERA` is requested strictly at runtime when SmartScan opens. | Verified in `AndroidManifest.xml` & `SmartScanCameraView.kt` |

## 2. Human-in-the-Loop & Honest Claims
- Check-in cannot be completed until the receptionist ticks the explicit privacy notice/consent checkbox **AND** reviews or edits every field scoring below the **95% Auto-Accept Gate**.
- Legal names are never silently autocorrected or overwritten.
- UI privacy notice clearly states that OCR/QR/checksum checks verify **format consistency only**, not government identity authentication.

## 3. Compliance Notes Requiring Legal/Deployment Review
- Hotels operating in India should confirm property-level retention schedules (DPDP Act 2023 / local police Form C obligations for foreign nationals) and ensure physical device encryption/lockscreen policies are enabled at the front desk.

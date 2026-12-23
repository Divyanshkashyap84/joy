# OCR Model Benchmark — Hotel AI OS SmartScan Check-in

**Date:** 2026-12-23  
**Environment Constraint:** No Android device or emulator available in this build container. Hardware inference latency (ms/frame), peak RAM delta, and real-image CER/WER scores are **NOT measured** and are marked **Pending Real-Device Test**.

## 1. Bundled vs. Unbundled On-Device Engines
| Engine / Artifact | Version | Bundled in APK? | Offline? | Role | Notes |
|---|---|---|---|---|---|
| `com.google.mlkit:text-recognition` (Latin) | `16.0.1` | **Yes** | **Yes** | Primary English, numeric, MRZ OCR | Runs locally; zero cloud upload |
| `com.google.mlkit:text-recognition-devanagari` | `16.0.1` | **Yes** | **Yes** | Hindi printed text merge | Unique Devanagari lines appended after Latin |
| `com.google.mlkit:barcode-scanning` | `17.3.0` | **Yes** | **Yes** | QR / PDF417 / Aztec extraction | Parallel scan on full rotated frame for cross-validation |
| `androidx.camera:camera-*` (core, camera2, lifecycle, view) | `1.4.2` | **Yes** | **Yes** | Live preview, luminance/blur/glare analysis, capture | `STRATEGY_KEEP_ONLY_LATEST` prevents queue buildup |
| `com.google.ai.edge.litertlm:litertlm-android` | `0.21.0` | Runtime only (no weights) | Yes (with user-imported `.litertlm`) | Optional Gemma 3 270M ops chat | Not used on raw ID images (privacy isolation) |
| Tesseract Gujarati `.traineddata` | — | **No** | — | Future regional script candidate | Intentionally excluded to avoid APK bloat before real-device CER/latency benchmarking |
| PaddleOCR Mobile | — | **No** | — | Future fallback candidate | Intentionally excluded pending APK size, native `.so` compatibility, and real-device benchmarking |

## 2. Recommended Real-Device Benchmark Protocol
Execute on at least three Android tiers (low-end 4 GB RAM, mid-range 6–8 GB RAM, flagship) across synthetic/consented test cards (never unconsented guest PII):
1. **Metrics to capture per document class:**
   - Pass 1 latency (`ms`) vs. Dual-Pass latency (`ms`)
   - Exact-match rate on MRZ lines, Aadhaar masked suffix, PAN, DL, EPIC, DOB, 6-digit PIN
   - Character Error Rate (CER) on printed Latin and Devanagari legal names
   - False Auto-Accept Rate (fields scoring `>= 95%` that contain any character error) — target `< 0.5%`
   - QR detection rate across printed paper vs. laminated smart cards under glare
2. **Comparison Status:**
   - **ML Kit Dual-Pass + QR vs. ML Kit Single-Pass:** Pipeline implemented and selectable automatically via `SmartScanAccuracyEngine.decideNextRoute`. Quantitative lift is **pending real-device measurement**.
   - **Gujarati Tesseract / PaddleOCR:** Deferred until baseline ML Kit real-device metrics show regional-script error gaps justifying added APK footprint.

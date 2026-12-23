# AI Execution & Voice Assistant Audit — Hotel AI OS

## 1. Architecture Overview
- **Cloud AI Integration:** `Firebase.ai` (Gemini) via `app/src/main/java/com/aistudio/aihotelos/data/AiService.kt` (704 lines).
- **Attestation:** Firebase App Check configured in `AppCheckHelper.kt` with `recaptcha_site_key` present in `app/src/main/res/values/firebase_applet_config.xml:3`.
- **No Raw API Key Exposure:** Uses `Firebase.ai` rather than hardcoded/direct `GEMINI_API_KEY` REST calls.
- **Voice Interface:** **Missing** — static scan verified zero references to `SpeechRecognizer`, `TextToSpeech`, or `RECORD_AUDIO`.

## 2. Two Operational Personas Audited

| Mode | Context Builder | Privacy & Guardrails | Verification Status |
|---|---|---|---|
| **AI Manager / Ops Assistant** | Full property operational snapshot from `HotelRepository` | Anti-hallucination prompt instruction added; proposed ops mutations route through `confirmAndExecuteOpsPreview()` guarded by `guardWrite(allowedRoles, ...)` in `HotelViewModel.kt` | **Partial / Blocked** (live cloud Gemini inference not runnable offline in build container) |
| **Guest Concierge Mode** | `buildConciergeContextSnapshot(conciergeRoomNumber)` (**Remediated**) | Strictly restricted to public property info, menu, attractions, and selected room's own guest/Wi-Fi details; explicit prompt guard forbids disclosing other guests/revenue/ops | **Partial** (code-audited; live prompt-injection red-teaming **Blocked**) |

## 3. Risks & Verification Gaps
1. **Live Gemini Network & Prompt-Injection Red-Teaming (`Blocked`):** Because no live emulator/device session with Firebase App Check attestation runs in this build container, end-to-end streaming responses, token latency, quota handling, and adversarial prompt-injection resistance could not be executed dynamically.
2. **Release App Check Hardening (`Broken` config risk):** `app/build.gradle.kts:83` currently compiles `firebase-appcheck-debug` into all build types (`implementation` instead of `debugImplementation`). Must be fixed before release so production App Check attestation cannot be bypassed.
3. **Client-Side Action Execution:** AI-suggested operations execute against local Room tables after explicit human preview confirmation + RBAC check (`guardWrite`). Once a cloud backend exists, every action proposal must be re-validated and authorized **server-side** with immutable actor attribution.
4. **Voice Commands (`Missing`):** No microphone input, multilingual speech-to-text, wake/push-to-talk UX, or spoken TTS response exists. Adding voice later requires `RECORD_AUDIO` manifest declaration, runtime permission flow via `ActivityResultContracts.RequestPermission`, graceful denial handling, and privacy disclosure.
5. **Multilingual Verification (`Partial`):** Prompts can respond to multilingual text through Gemini, but app UI strings remain primarily English without localized `values-*` string resources.
6. **File Modularity (`P2`):** `AiService.kt` is 704 lines — split prompt templates, structured output parsing, and Gemini client invocation into separate files for unit-testing parsers on JVM.

## 4. Recommended AI Readiness Actions
- [ ] Add JVM unit tests for all structured JSON/command parsers extracted from `AiService.kt`.
- [ ] Switch `firebase-appcheck-debug` to `debugImplementation` and verify Play Integrity / reCAPTCHA attestation on real devices.
- [ ] Execute adversarial prompt-injection tests against both Manager and Concierge modes in staging.
- [ ] Build voice input/output only if explicitly prioritized with runtime `RECORD_AUDIO` permission handling.
- [ ] Move action execution validation behind server-side authorization & idempotency keys.

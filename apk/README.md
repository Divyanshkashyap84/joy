# AI Hotel OS v1.4.0 — Rename-to-APK Folder

Both files below are **byte-for-byte signed, verified Android APKs** saved with a `.zip` extension so they can be downloaded cleanly anywhere.

> **Important:** Do **NOT** unzip or extract these files. Simply **rename** the file extension from `.zip` to `.apk` and install on Android.

## Files Included

| File | Rename To | Size | Architecture | SHA-256 |
| --- | --- | --- | --- | --- |
| `AI-Hotel-OS-v1.4.0-universal.zip` | `AI-Hotel-OS-v1.4.0-universal.apk` | `158 MB` (`158,286,348 bytes` / `151 MiB`) | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` | `93ac696abbfc1700aa12962a6ae1039c90c91ef2acc33a758a2fef4edd7fea1f` |
| `AI-Hotel-OS-v1.4.0-arm64.zip` | `AI-Hotel-OS-v1.4.0-arm64.apk` | `68 MB` (`70,786,092 bytes`) | `arm64-v8a` (modern 64-bit phones) | `58df51d90133b473584c88611b59d16bb59fe27edc3d29aaa18aa9a879fddb31` |

- **Package:** `com.aistudio.aihotelos.hjqkzv`
- **Version:** `1.4.0` (`versionCode 5`)
- **Android Requirement:** Android 8.0+ (`minSdk 26`, `targetSdk 36`)
- **Verification:** 16 KB page-aligned and signed (`apksigner verify` passed directly on both files)

## How to Convert to APK in 1 Step
1. Download the file you need (`universal` for all phones/emulators, or `arm64` for modern 64-bit phones).
2. Rename the end of the filename from **`.zip`** to **`.apk`**.
3. Tap the renamed `.apk` file on your Android phone (allow **Install unknown apps** if prompted) and tap **Install**.

> **GitHub Push Note:** The `158 MB` universal file exceeds GitHub's 100 MB normal commit limit. Download it directly from this folder here, or use **Actions → Release Android APK** (`.github/workflows/release-apk.yml`) to publish it to **GitHub Releases**.

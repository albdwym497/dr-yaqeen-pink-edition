# DR. YAQEEN — EXTREME QA REPORT (`v3.0.0 Pink 3D Extreme Study Companion`)

- **App Name:** Dr. Yaqeen — د. يقين
- **Package ID:** `com.dryaqeen.app`
- **Version:** `3.0.0 Pink 3D Extreme Study Companion` (`versionCode = 5`)
- **SDK Compatibility:** `minSdk = 30` (Android 11) · `targetSdk = 36` (Android 16) · `compileSdk = 36`
- **Release APK:** `DrYaqeen_Pink3D_StudyCompanion.apk` (`61,359,884` bytes · ~58.5 MB)
- **Release APK SHA-256:** `12f2e7d6dbb50c581f3a0fa498faa3eefc6b8372600e0306b136a7d86f58b694`
- **Debug APK:** `app-debug.apk` (`140,127,966` bytes · ~133.6 MB) — compiled cleanly
- **Signing Certificate (Release, unchanged from v1.0.0 / v1.1.0 / v2.0.0 for in-place updates):**
  - Scheme: APK Signature Scheme **v2** (`true`, 1 signer, RSA 2048-bit)
  - DN: `CN=Dr. Yaqeen Pink Edition, OU=Medical Education, O=Dr. Yaqeen, L=Tripoli, C=LY`
  - SHA-1: `F7:A5:F5:FC:B7:3C:79:B1:D1:98:A4:AD:47:9C:0B:32:FE:D5:D3:2C`
  - SHA-256: `A7:A2:CA:2E:29:05:8A:17:C5:F3:19:3B:26:85:D2:91:F8:F3:57:36:77:DC:AB:5F:8B:E6:0B:32:8E:3F:BA:01`

---

## 1. Root-Cause Audit & Repair of Gemini API

| Root Cause Identified in v2.0.0 | Fix Applied in v3.0.0 | Evidence / Status |
|---|---|---|
| `AppModules.kt` used `encodeDefaults = false`, silently dropping `responseMimeType = "application/json"` on structured JSON calls | Set `encodeDefaults = true` + `explicitNulls = false` (`@OptIn(ExperimentalSerializationApi::class)`) so `responseMimeType` is serialized **only** when non-null | **PASS** — Verified by `GeminiDiagnosticsTest.jsonSerializer_encodesResponseMimeTypeWhenJson_andOmitsWhenNull` |
| `testConnection()` sent `maxOutputTokens = 32` to `gemini-2.5-flash`; internal thinking tokens starved all output tokens (`MAX_TOKENS` / empty `parts`) | Raised diagnostic ping limit to `512` tokens and filtered out internal `thought == true` parts | **PASS** — Verified by `GeminiDiagnosticsTest.diagnoseConnection_filtersThoughtParts_andUses512MaxTokens` |
| `executeWithRetry()` discarded `response.errorBody()?.string()` | Added `GeminiErrorEnvelope` parser (`parseErrorBody`) classifying 10 distinct HTTP/Google API error conditions in Arabic without logging the API key | **PASS** — Verified by `GeminiDiagnosticsTest.parseErrorBody_distinguishesAllMajorGoogleApiErrors` |
| `SettingsScreen` tested only the saved Keystore key, ignoring an unsaved key typed into the input field | Added `diagnoseConnection(overrideKey: String?)` and wired **`TEST GEMINI CONNECTION`** button to pass `keyInput` directly when non-empty | **PASS** — Compiled & wired in `SettingsScreen.kt` |
| Model names with accidental `models/` prefix produced HTTP 404; R8 had no explicit keep rule for `core.network` DTOs | Added `normalizeModelName()`, preset model chips, and `-keep class com.dryaqeen.app.core.network.** { *; }` in `app/proguard-rules.pro` | **PASS** — Verified by unit test + R8 release build succeeded |
| Live HTTPS call to Google Gemini API with user's personal API key | No user API key is stored in the VM or APK (security requirement) | **BLOCKED / NOT TESTED** — Must be tested on device using **`TEST GEMINI CONNECTION`** in **Gemini Connection Center** |

---

## 2. Feature & Architecture Verification Matrix

| Area / Feature | Status | Details & Evidence |
|---|---|---|
| **Gradle Clean Build (Debug + Signed Release + R8 + `lintVitalRelease`)** | **PASS** | `assembleDebug` and `assembleRelease` exited `0`; `BUILD SUCCESSFUL in 4m 4s` |
| **JVM Unit Tests (11 suites)** | **PASS** | **49 / 49 tests passed, 0 failures, 0 errors, 0 skipped** (`ConflictResolverTest`: 5, `CoreEnginesTest`: 6, `DocumentTypeSnifferTest`: 5, `FsrsEngineTest`: 5, `GeminiClientParsingTest`: 3, `GeminiDiagnosticsTest`: 4, `MedicalCalculatorsTest`: 7, `StudyCompanionTest`: 4, `StudyPlannerEngineTest`: 3, `WelcomeAndAdhkarTest`: 4, `ZadYaqeenCatalogTest`: 3) |
| **APK Alignment, ZIP Integrity & v2 Signature** | **PASS** | `zipalign -c 4`: OK · `unzip -tq`: No errors · `apksigner verify`: Verifies (v2 `true`, same RSA cert as v2.0.0) |
| **Manifest Audit (No `MANAGE_EXTERNAL_STORAGE`, Boot/Action Receivers)** | **PASS** | Verified via `aapt2 dump badging` & `dump xmltree`: `ReminderActionReceiver` (`exported=false`) and `ReminderBootReceiver` (`BOOT_COMPLETED`, `TIMEZONE_CHANGED`, `TIME_SET`) present |
| **Room Schema Migration `v1 → v2 → v3 → v4`** | **PASS** (SQLite sim) | Python `sqlite3` applied all 38 DDL statements from `DrYaqeenDatabase.kt` onto `1.json` and matched `4.json` **35/35 tables, 0 mismatches** (`study_reminders`, `sync_log` added). Physical device Room upgrade: **NOT TESTED** |
| **Real Interactive 3D & Motion** | **PASS** (code/build) / **NOT TESTED** (device FPS) | Built real-time Compose parametric 3D engine (`Interactive3DModels.kt`): rotating z-sorted **DNA Double Helix**, physiological **lub-dub Beating Heart** (drag-to-orbit + tap burst), 32-node **Brain neural network**, live ticking **3D Study Clock**, **`Flip3DCard`**, **`Progress3DRing`**, `SensorManager` accelerometer parallax, and **`LectureCelebration3DOverlay`** (particles + rotating trophy + optional `ToneGenerator` chime with `.release()`). *Engineering note:* Chosen over Filament/SceneView to prevent excessive native binary bloat and OOM risk alongside PDFBox + AndroidX Ink |
| **Smart Immersive Reader** | **PASS** (code/build) / **NOT TESTED** (device) | Added 6 study modes (`READING`, `ANNOTATION`, `FOCUS`, `AI_LEARNING`, `REVISION`, `PRESENTATION`), thin progress bar, return-position banner (*«أهلين بعودتك يا دكتورة...»* + *«كمّلي من هنا»*), 10-action Understanding & Recall sheet (incl. offline Cloze Deletion via `SmartStudyRecall`), compare-two-terms dialog, and 3D celebration overlay when marking lecture completed |
| **Yaqeen Medical Learning Engine (12 tools studio)** | **PASS** (code/build) / **NOT TESTED** (device) | `YaqeenMedicalEngineScreen.kt`: Anatomy Explorer (live 3D Heart/Brain/DNA), Drug Learning Cards (`Flip3DCard`), offline Daily Recall + Cloze, real Weak Topics Tracker (Room `LectureProgress`), plus 8 Gemini-powered medical tutor tools with educational disclaimer |
| **«شن بندرس اليوم يا أميرة؟» + «نصيحة دكتورة المستقبل»** | **PASS** (unit tests + build) | `WhatShouldIStudyEngine` & `MedicalTipsCatalog` (4 categories, 20 tips) verified by `StudyCompanionTest` and wired into `DashboardScreen.kt` |
| **Smart Study Reminders & Quiet Hours** | **PASS** (build + manifest + unit test) / **NOT TESTED** (device delivery) | `SmartNotificationHelper.isWithinQuietHours` (23:00–06:00) verified; `ReminderActionReceiver` (Snooze +10m / Complete) and `ReminderBootReceiver` registered in compiled manifest; real alarm/notification delivery and post-reboot re-scheduling require a physical Android device |
| **«طمأنينة القلب · زاد يقين» Religious Sourcing Audit** | **PASS** (unit tests) | Verified Quranic verses (`طه: 25–28`, `آل عمران: 8`, etc.), Muslim 2722, explicit scholarly grading disclosure on Tirmidhi 3599, and explicit labeling of general study/exam duas as non-hadith (`ZadYaqeenCatalogTest`: 3/3 passed) |
| **Secret Scan (Repo + APK Build Config)** | **PASS** | `git diff` scan returned zero hardcoded API keys, keystore passwords, or private keys |
| **My Cloud (`عالم يقين السحابي`) — Firebase Auth / Firestore / Storage** | **BLOCKED** | `app/google-services.json` is not present and `google-cloud-agy-remote-beta` is not connected in this environment. UI remains strictly honest (`NOT_CONFIGURED` / `BLOCKED`) with **no fake Google Sign-In or fake synced badges**. Multi-device zero-data-loss test is **BLOCKED** until Firebase project is connected |
| **Device / Emulator Runtime, Active Stylus, Palm Rejection, Camera/File Manager Intent & Reboot Tests** | **NOT TESTED** | No Android emulator or physical device is available in this remote Linux VM (`adb devices` empty) |
| **Direct HTTPS APK Hosting & Byte-for-Byte Verification** | *Verified after push (see final message)* | Published on `apk-release` branch of `albdwym497/dr-yaqeen-pink-edition` |

---

## 3. Update & Installation on Android Phone (No Laptop Required)

1. Tap the direct HTTPS download link for **`DrYaqeen_Pink3D_StudyCompanion.apk`** from the conversation or release card.
2. When downloaded, open it with Android's Package Installer.
3. Because this APK is signed with the **exact same RSA key** (`A7:A2:CA:2E...`) as `v1.0.0`, `v1.1.0`, and `v2.0.0`, Android updates the app **in place** while keeping all existing lectures, drawings, notes, recordings, flashcards, schedules, and settings intact (and safely migrates Room `v1/v2/v3 → v4`).
4. To test **Gemini AI**, open **الإعدادات → Gemini Connection Center**, enter a **Google AI Studio Gemini API Key** (NOT a Firebase API Key), choose a model (`gemini-2.5-flash` recommended), and press **`TEST GEMINI CONNECTION`**.
5. To activate **My Cloud** real cross-device sync in a future build, connect Google Cloud or provide `app/google-services.json` with SHA-1/SHA-256 registered above and deploy `firebase/firestore.rules` + `firebase/storage.rules`.

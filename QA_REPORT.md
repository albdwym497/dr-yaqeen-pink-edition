# تقرير ضمان الجودة الفعلي — Dr. Yaqeen (`QA_REPORT.md`)

- **الإصدار:** `3.1.0 Final Professional Delivery` (`versionCode = 6`)
- **الحزمة:** `com.dryaqeen.app` · `minSdk = 30` (Android 11) · `targetSdk = 36` (Android 16)
- **ملف Release APK الموقّع:** `app/build/outputs/apk/release/app-release.apk` (ومنشور باسم **`DrYaqeen_Final_v3.1.apk`**)
- **حجم Release APK:** `61,441,796` بايت (~58.6 MB)
- **SHA-256 (Release):** `7275cfa193075bdc7f2dec25704edd07ec9bf207124c95a6d269931bd6529143`
- **حجم Debug APK:** `140,439,254` بايت (~133.9 MB) — `app/build/outputs/apk/debug/app-debug.apk`
- **شهادة التوقيع (نفس المفتاح الثابت لكل الإصدارات للتحديث المباشر دون حذف البيانات):**
  - Scheme: APK Signature Scheme **v2** (`true`, 1 signer, RSA 2048-bit)
  - SHA-1: `F7:A5:F5:FC:B7:3C:79:B1:D1:98:A4:AD:47:9C:0B:32:FE:D5:D3:2C`
  - SHA-256: `A7:A2:CA:2E:29:05:8A:17:C5:F3:19:3B:26:85:D2:91:F8:F3:57:36:77:DC:AB:5F:8B:E6:0B:32:8E:3F:BA:01`

---

## 1. الاختبارات التي نُفّذت فعلياً (`PASS`)

| البند | الحالة | الدليل الفعلي |
|---|---|---|
| ترجمة Kotlin + Debug APK + Release APK + R8 + `lintVitalRelease` | **PASS** | `assembleDebug` و`assembleRelease` نجحا بالكامل (`BUILD SUCCESSFUL in 6m 4s`, exit `0`) |
| اختبارات الوحدة (12 ملف اختبار) | **PASS** | **`57 / 57` ناجح، `0` فشل، `0` أخطاء، `0` تخطي**: `AIProviderDiscoveryTest` (8)، `ConflictResolverTest` (5)، `CoreEnginesTest` (6)، `DocumentTypeSnifferTest` (5)، `FsrsEngineTest` (5)، `GeminiClientParsingTest` (3)، `GeminiDiagnosticsTest` (4)، `MedicalCalculatorsTest` (7)، `StudyCompanionTest` (4)، `StudyPlannerEngineTest` (3)، `WelcomeAndAdhkarTest` (4)، `ZadYaqeenCatalogTest` (3) |
| إصلاح HTTP 404 واكتشاف النماذج الديناميكي | **PASS** (unit tests) | `AIProviderDiscoveryTest` أثبت: منع تكرار `models/`، تصفية `generateContent`، ترتيب النماذج الأحدث تلقائياً، إصلاح `404` على `gemini-2.5-flash` بالانتقال لنموذج متاح (`gemini-3.5-flash-lite`)، **منع تبديل النموذج مطلقاً عند `401`**، التبديل `v1beta → v1` عند `404` فقط، تصنيف `400/401/403/404/408/429/500/503`، وعزل مزوّدَي Firebase وVertex AI |
| سلامة قاعدة البيانات Room `v1 → v2 → v3 → v4` | **PASS** (SQLite sim) | المخطط بقي `v4` دون أي تغيير مدمر (`35/35` جدولاً verified في SQLite simulation بـ `0` فروقات؛ إعدادات AI الجديدة محفوظة في DataStore) |
| سلامة حزمة APK والمحاذاة والتوقيع | **PASS** | `zipalign -c 4`: `ZIPALIGN_OK` · `unzip -tq`: No errors · `apksigner`: Verifies v2 `true` |
| فحص الصلاحيات وعدم وجود أسرار | **PASS** | `aapt2 dump badging`: لا يوجد `MANAGE_EXTERNAL_STORAGE`، والمستقبلات `ReminderActionReceiver` و`ReminderBootReceiver` مسجلة · فحص `git diff`: `CLEAN_NO_SECRETS` |
| فحص خلو الكود من `TODO` / `FIXME` / `NotImplementedError` | **PASS** | `rg` أعاد `0` نتائج داخل `app/src/main/` |
| التحقق من الملفات الخمسة المطلوبة | **PASS** | `APP_GUIDE_YAQEEN.md` · `GEMINI_DIAGNOSTICS.md` · `QA_REPORT.md` · `RELEASE_NOTES.md` · `README.md` |

---

## 2. البنود المحجوبة أو غير المختبرة بصراحة (`BLOCKED` / `NOT TESTED`)

| البند | الحالة | السبب الدقيق والمتطلب الخارجي |
|---|---|---|
| استدعاء HTTPS حي لـ Gemini بمفتاح حقيقي | **BLOCKED / NOT TESTED** | لا يُخزّن أي مفتاح API داخل بيئة البناء أو APK حمايةً للأمان. يجب اختباره من الهاتف: **الإعدادات ← AI Connection Center ← اكتشاف النماذج المتاحة ← اختبار الاتصال الآن** |
| المزامنة السحابية الحقيقية (`My Cloud` / Firebase Auth / Firestore / Storage) | **BLOCKED** | لا يوجد `app/google-services.json` ولا ربط مع `google-cloud-agy-remote-beta`؛ لذلك تعرض الشاشة الحالة بصدق دون أي حساب أو مزامنة وهمية |
| مزوّد Firebase AI Logic وVertex AI الحيان | **BLOCKED** | يحتاج الأول `google-services.json` + تبعية `firebase-ai` + App Check؛ ويحتاج الثاني معرّف مشروع ومنطقة وخادماً وسيطاً OAuth2 |
| تشغيل التطبيق الفعلي على جهاز/محاكي Android | **NOT TESTED** | بيئة البناء السحابية Linux لا تحتوي على جهاز فعلي أو محاكي Android (`adb devices` فارغ) |
| استيراد PDF/DOCX/PPTX فعلي من مدير ملفات هاتف، Open With، القلم النشط، Palm Rejection، التسجيل الصوتي، تسليم الإشعارات، وإعادة تشغيل الهاتف | **NOT TESTED** | تتطلب جهاز Android فعلياً (اختبارات الـ sniffer و`SmartNotificationHelper` و`WhatShouldIStudyEngine` نُفّذت عبر JVM فقط) |

---

## 3. التحديث والتثبيت على هاتف الدكتورة يقين

1. حمّلي **`DrYaqeen_Final_v3.1.apk`** مباشرة من رابط HTTPS في صفحة الإصدار أو بطاقة التنزيل.
2. افتحي الملف عبر مثبت Android (`Package Installer`). وبفضل التوقيع بنفس الشهادة (`A7:A2:CA:2E...`) سيُحدّث التطبيق فوق النسخة السابقة مع الحفاظ على جميع المحاضرات والملاحظات والتسجيلات والتقدم.
3. بعد الفتح، جرّبي زر **«دليلكِ إلى Dr. Yaqeen»** من الرئيسية للاطلاع على الرسالة الشخصية وخطوات البداية.
4. لتفعيل **Yaqeen AI**، افتحي **الإعدادات ← AI Connection Center**، أدخلي مفتاح **Google AI Studio**، اضغطي **«اكتشاف النماذج المتاحة»** ثم **«اختبار الاتصال الآن»**.

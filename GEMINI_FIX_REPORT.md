# GEMINI_FIX_REPORT — Dr. Yaqeen v3.2.0 (Build 7)

## 1. ملخص الإصلاح
تم تنفيذ إصلاح وتوحيد نهائي لمحرك الاتصال بـ **Gemini Developer API** في مشروع **Dr. Yaqeen — د. يقين** للقضاء على خطأ `HTTP 404 Model Not Found` المرتبط بالنموذج المتوقف `gemini-2.5-flash`، مع الحفاظ الكامل على:
- الهوية البصرية الوردية وجميع الميزات السابقة.
- معرّف التطبيق `applicationId = "com.dryaqeen.app"` دون تغيير.
- مفتاح التوقيع الثابت (`Keystore`) واسم `Alias` دون تغيير، بحيث يقبل الهاتف التثبيت **كتحديث مباشر فوق النسخة `v3.1.0 (Build 6)`** دون مسح قاعدة بيانات `Room` أو الملاحظات أو الملفات أو مفتاح API المحفوظ في `Android Keystore`.
- عدم استخدام `fallbackToDestructiveMigration` (بقي مخطط `Room v4` آمناً دون تغيير مدمر).

---

## 2. تأكيد إزالة `gemini-2.5-flash` من الشيفرة الإنتاجية
تم فحص جميع ملفات `app/src/main/` و`gradle/` و`app/build.gradle.kts` باستخدام البحث النصي (`rg`):
- **صفر مراجع تشغيلية لـ `gemini-2.5-flash`**.
- الوجود الوحيد للبادئات القديمة (`"gemini-2.5"`, `"gemini-2.0"`, `"gemini-1.5"`, `"gemini-1.0"`) هو داخل قائمة الكشف عن النماذج القديمة `LEGACY_MODEL_PREFIXES` في `GeminiConfig.kt` **فقط** لترحيل الإعدادات المخزنة مسبقاً تلقائياً عند تشغيل التطبيق.
- في `GeminiMockWebServerTest.kt` يُستخدم `"gemini-2.5-flash"` كمدخل اختباري للتحقق من نجاح الترحيل التلقائي إلى `gemini-3.5-flash`.

---

## 3. مزوّد الاتصال، المسار، وإصدار API المعتمد
- **المزوّد المعتمد حصراً في مركز الاتصال:** `Gemini Developer API` المباشر.
- **المسار الرسمي:** `https://generativelanguage.googleapis.com/v1beta`
- **آلية المصادقة:** ترويسة HTTP فقط باسم `x-goog-api-key` بعد إزالة أي مسافات أو أسطر فارغة عبر `GeminiConfig.sanitizeApiKey(...)`. لا يُوضع المفتاح أبداً في رابط URL ولا يُطبع في `Logcat` (لا يوجد أي `HttpLoggingInterceptor` في `NetworkModule`).
- **بناء الروابط المركزي:** عبر `GeminiConfig.normalizeModelId(...)` لمنع تكرار البادئة `/v1beta/models/models/...` أو إرفاق `:generateContent` مزدوجة قبل التخزين وقبل كل طلب شبكة.
- **المهلات (Timeouts):** اتصال `20s`، قراءة `60s`، كتابة `45s`، مع احترام إلغاء `CancellationException`.

---

## 4. النموذج الأساسي والاحتياطي وآلية فحص النماذج الحية
- **النموذج الأساسي الافتراضي:** `gemini-3.5-flash`
- **النموذج الاحتياطي الافتراضي:** `gemini-3.5-flash-lite`
- **اكتشاف النماذج الحية:** عبر `GET /v1beta/models?pageSize=100` (مع دعم `nextPageToken`) والتصفية الصارمة للنماذج التي تحتوي `supportedGenerationMethods` على `"generateContent"` فقط (مع استبعاد نماذج التضمين والصور والفيديو والصوت).
- **الاختيار الذكي:** إذا وُجد `gemini-3.5-flash` / `gemini-3.5-flash-lite` في القائمة الحية يتم اعتمادهما؛ وإذا غاب أحدهما أو عاد بإصدار مختلف، يختار `SmartModelSelector.resolvePrimaryAndFallback(...)` أحدث نموذج `Flash` مستقر يدعم `generateContent` مع دعم التبديل اليدوي من `Gemini Connection Center`.
- **الترحيل التلقائي عند التشغيل:** يقرأ `DrYaqeenApp` و`UserPreferencesDataStore` القيمة المخزنة في كل من `DataStore` و`Room (user_settings)` ويستبدل أي قيمة قديمة أو فارغة أو مشوّهة بـ `gemini-3.5-flash` دون المساس ببقية الإعدادات أو مفتاح API في `Android Keystore`.
- **سياسة النموذج الاحتياطي:**
  - انتقال تلقائي **مرة واحدة فقط** إلى النموذج الاحتياطي عند HTTP **`404`** أو **`429`** أو **`503`** بشرط **التحقق المسبق من وجود النموذج الاحتياطي في القائمة الحية**.
  - **إيقاف الانتقال فوراً** عند HTTP **`401`** أو **`403`** أو **`400`** أو **انقطاع الإنترنت**، وإرجاع رسالة الخطأ العربية والتفاصيل التقنية الأصلية ورمز HTTP مباشرة.

---

## 5. توحيد جميع ميزات الذكاء الاصطناعي على المحرك المركزي
- **شرح النص الطبي وPoint to Explain:** عربي واضح مع إبقاء المصطلحات الطبية الإنجليزية كما هي عبر `GeminiClient.explainSelection(...)`.
- **تحليل الصور:** إنشاء `ImagePayloadEncoder.kt` لتقليص الأبعاد (`max 1280px`) وضغط الصورة `JPEG (78%)` قبل ترميز `Base64.NO_WRAP` لمنع `OOM` أو تجاوز حجم الطلب.
- **تلخيص ملفات PDF:** إنشاء `PdfTextChunker.kt` لتقسيم النص المستخرج الطويل إلى أجزاء آمنة ضمن حدود التوكنز ثم دمجها عبر `GeminiClient.summarizePdfText(...)` وربطه في `ReaderViewModel`.
- **أسئلة MCQ والبطاقات التعليمية Flashcards:** إضافة `GeminiFlashcardListPayload` و`FLASHCARD_GENERATOR_SYSTEM` و`GeminiClient.generateFlashcards(...)` وربطه بزر **«توليد بـ Gemini»** في `FlashcardsScreen.kt`، مع استخراج JSON مرن وإزالة علامات Markdown (`extractJsonObject` / `stripCodeFences`).
- **المخططات الطبية:** تنقية كل كود SVG عبر `SvgSanitizer.sanitize(...)` قبل العرض.
- **Gemini Connection Center (`SettingsScreen.kt`):** يعرض حالة المفتاح (`موجود` / `مفقود`) دون إظهار قيمته، المزوّد `Gemini Developer API v1beta`، النموذج الأساسي والاحتياطي، زر تحديث النماذج الحية، اختيار يدوي، **5 حالات اتصال دقيقة** (`لا يوجد مفتاح`، `مفتاح محفوظ لم يختبر`، `جاري الاختبار`، `متصل وموثق` مع توقيت آخر اختبار ناجح، `فشل الاتصال`)، وزر اختبار يرسل الطلب الحقيقي: `اشرح وظيفة Mitochondria في الخلية البشرية.` ويعرض رمز HTTP وزمن الاستجابة والنموذج المجيب ومقتطف الرد أو تفاصيل الخطأ الكاملة.

---

## 6. قائمة الملفات الجديدة والمعدّلة
### ملفات جديدة
- `app/src/main/java/com/dryaqeen/app/core/ai/GeminiConfig.kt`
- `app/src/main/java/com/dryaqeen/app/core/ai/ImagePayloadEncoder.kt`
- `app/src/main/java/com/dryaqeen/app/core/ai/PdfTextChunker.kt`
- `app/src/test/java/com/dryaqeen/app/GeminiMockWebServerTest.kt`
- `GEMINI_FIX_REPORT.md`

### ملفات معدّلة
- `app/build.gradle.kts` (رفع `versionCode = 7`, `versionName = "3.2.0 Gemini 3.5 Fix"`)
- `app/src/main/java/com/dryaqeen/app/DrYaqeenApp.kt`
- `app/src/main/java/com/dryaqeen/app/core/ai/AIProvider.kt`
- `app/src/main/java/com/dryaqeen/app/core/ai/GeminiClient.kt`
- `app/src/main/java/com/dryaqeen/app/core/ai/MedicalSystemPrompt.kt`
- `app/src/main/java/com/dryaqeen/app/core/database/Daos.kt`
- `app/src/main/java/com/dryaqeen/app/core/database/Entities.kt`
- `app/src/main/java/com/dryaqeen/app/core/di/AppModules.kt`
- `app/src/main/java/com/dryaqeen/app/core/network/GeminiDtos.kt`
- `app/src/main/java/com/dryaqeen/app/core/security/SecureApiKeyStore.kt`
- `app/src/main/java/com/dryaqeen/app/data/local/UserPreferencesDataStore.kt`
- `app/src/main/java/com/dryaqeen/app/data/repository/RepositoryImpls.kt`
- `app/src/main/java/com/dryaqeen/app/domain/model/Models.kt`
- `app/src/main/java/com/dryaqeen/app/domain/repository/Repositories.kt`
- `app/src/main/java/com/dryaqeen/app/presentation/flashcards/FlashcardsScreen.kt`
- `app/src/main/java/com/dryaqeen/app/presentation/guide/YaqeenGuideScreen.kt`
- `app/src/main/java/com/dryaqeen/app/presentation/reader/ReaderViewModel.kt`
- `app/src/main/java/com/dryaqeen/app/presentation/settings/SettingsScreen.kt`
- `app/src/test/java/com/dryaqeen/app/AIProviderDiscoveryTest.kt`
- `app/src/test/java/com/dryaqeen/app/GeminiDiagnosticsTest.kt`

---

## 7. نتائج الاختبارات المؤتمتة وحالة الاختبار الحي
- **إجمالي الاختبارات:** **67 اختباراً ناجحاً** (`0` فشل، `0` أخطاء، `0` متخطّى) عبر 13 حزمة اختبار:
  - `AIProviderDiscoveryTest`: 8/8
  - `ConflictResolverTest`: 5/5
  - `CoreEnginesTest`: 6/6
  - `DocumentTypeSnifferTest`: 5/5
  - `FsrsEngineTest`: 5/5
  - `GeminiClientParsingTest`: 3/3
  - `GeminiDiagnosticsTest`: 4/4
  - `GeminiMockWebServerTest`: 10/10 (تغطي توحيد الروابط ومنع `models/models/`، ترويسة `x-goog-api-key` وتنظيف الفراغات، الترحيل التلقائي، تصفية `generateContent`، التحويل الاحتياطي مرة واحدة عند `404`/`429`/`503` فقط عند وجود الاحتياطي في القائمة الحية، عدم التحويل عند غياب الاحتياطي، الإيقاف الفوري عند `401`/`403`/`400` وانقطاع TCP، تحليل JSON المرن لـ MCQ وFlashcards، منطق `ImagePayloadEncoder` و`PdfTextChunker`).
  - `MedicalCalculatorsTest`: 7/7
  - `StudyCompanionTest`: 4/4
  - `StudyPlannerEngineTest`: 3/3
  - `WelcomeAndAdhkarTest`: 4/4
  - `ZadYaqeenCatalogTest`: 3/3
- **حالة الاختبار الحي بمفتاح Google حقيقي:** **لم يُنفّذ داخل بيئة البناء** لأن المتغير البيئي `GEMINI_API_KEY` غير مضبوط (`UNSET`). لم يتم تزييف أي نتيجة، والتطبيق جاهز للفحص الحي عبر زر **«اختبار الاتصال»** في شاشة `Gemini Connection Center` على الهاتف مباشرة.

---

## 8. تفاصيل بناء APK والتوقيع والتحقق
- **أوامر البناء المنفذة بالترتيب:**
  1. `./gradlew clean --no-daemon` (نجح تجميع الإنتاج الكامل، وتوقف `kspDebugUnitTestKotlin` أولاً بسبب HTTP 429 من Maven Central عند جلب `mockwebserver`).
  2. `./gradlew testDebugUnitTest --no-daemon --offline` -> **67/67 ناجحة**.
  3. `./gradlew assembleDebug --no-daemon --offline` -> **نجح** (`140,488,398` بايت).
  4. `./gradlew assembleRelease --no-daemon --offline` -> **نجح** (`61,458,172` بايت).
- **النسخة النهائية الموقعة (`Release`):**
  - الاسم المنشور: `DrYaqeen_GeminiFix_v3.2.apk`
  - المسار المحلي: `app/build/outputs/apk/release/app-release.apk`
  - الحجم: `61,458,172` بايت (~58.61 MiB)
  - SHA-256 للملف: `4e40c6b5ed625bc7e4ac915b281204d966bf620977408e05bb75c8bf8d1fcb1a`
  - `applicationId`: `com.dryaqeen.app` | `versionCode`: `7` | `versionName`: `3.2.0 Gemini 3.5 Fix`
  - `minSdk`: `30` | `targetSdk`: `36` | `compileSdk`: `36`
  - سلامة الحزمة: `unzip -tq` ✅ | `zipalign -c 4` ✅ | `APK Signature Scheme v2` ✅
  - شهادة التوقيع (**مطابقة تماماً لنسخة v3.1.0 للتحديث فوقها دون فقدان البيانات**):
    - DN: `CN=Dr. Yaqeen Pink Edition, OU=Medical Education, O=Dr. Yaqeen, L=Tripoli, C=LY`
    - SHA-1: `F7:A5:F5:FC:B7:3C:79:B1:D1:98:A4:AD:47:9C:0B:32:FE:D5:D3:2C`
    - SHA-256: `A7:A2:CA:2E:29:05:8A:17:C5:F3:19:3B:26:85:D2:91:F8:F3:57:36:77:DC:AB:5F:8B:E6:0B:32:8E:3F:BA:01`
- **النسخة التجريبية (`Debug`):**
  - المسار: `app/build/outputs/apk/debug/app-debug.apk` (`140,488,398` بايت، `unzip -tq` ✅، توقيع Debug v2 ✅).

---

## 9. القيود التقنية المتبقية بكل أمانة
1. **Maven Central HTTP 429:** أرجع `repo.maven.apache.org` رمز `HTTP 429 Too Many Requests` عند تنزيل حزمة `com.squareup.okhttp3:mockwebserver:4.12.0` في هذه البيئة. ولضمان عدم تعطّل الاختبارات تم تشغيل اختبارات طبقة HTTP الفعلية عبر خادم TCP/HTTP محلي مدمج على `127.0.0.1` يختبر عميل `OkHttpClient` و`Retrofit` الحقيقيين (نفس المسارات والترويسات والأكواد والانقطاع الشبكي).
2. **الاختبار الحي على الهاتف:** لا تتوفر بيئة جهاز Android فعلي أو مفتاح `GEMINI_API_KEY` في VM البناء؛ لذا يجب التحقق النهائي على هاتفك بالضغط على **«تحديث قائمة النماذج الحية»** ثم **«اختبار الاتصال»** بعد التثبيت.
3. **إصلاحات التحذيرات غير المعطّلة:** توجد تحذيرات ترقية واجهات غير مؤثرة (`hiltViewModel` import package / `TabRow` / `AutoMirrored` icons) لم تُعدّل للحفاظ على أقل تغيير ممكن خارج نطاق مهمة Gemini.

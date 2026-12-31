# د. يقين — Dr. Yaqeen

تطبيق تعليمي طبي متكامل للأجهزة اللوحية بنظام Android (`API 30–36`) مبني بلغة **Kotlin** و**Jetpack Compose** وفق معمارية **Clean Architecture + MVVM**.

## المزايا والوحدات الرئيسية

1. **Universal Document Engine** (`core/document/`):
   - استيراد عبر Storage Access Framework: `PDF`، `DOCX`، `PPTX`، `TXT`، `PNG/JPG/JPEG`.
   - تحويل محلي كامل لملفات `DOCX` و`PPTX` عبر `ZipFile` + `XmlPullParser` دون أي خدمة سحابية.
   - قراءة PDF عبر `PdfRenderer` + استخراج النص للبحث دون إنترنت عبر `pdfbox-android`.
   - الوضع الليلي الطبي الذكي (`SmartDarkFilter`) ووضع الورق الدافئ (`Warm Paper`) مع حماية ألوان الصور الطبية (`Histology`, `Anatomy`, `X-ray`).
   - بحث محلي شامل دون إنترنت داخل المستندات المفهرسة والملخصات.

2. **Professional Stylus Workspace** (`core/ink/` + `presentation/reader/`):
   - مبني على **AndroidX Ink 1.0.0** المستقر (`InProgressStrokes` + `CanvasStrokeRenderer` + `pendingStrokes` خالي من الوميض) مع `input-motionprediction`.
   - 8 أدوات: قلم حبر، قلم جاف، قلم تحديد (`BlendMode.Multiply`)، قلم رصاص، مؤشر ليزر مؤقت، ممحاة (`Stroke` + `Segment` جزئية)، تحديد حر (`Lasso`)، ومؤشر (`Pointer`).
   - سياسة إدخال قابلة للتخصيص ورفض راحة اليد، والتراجع/الإعادة (50 خطوة)، والتعرف الهندسي على الأشكال (خط/سهم/دائرة/مستطيل/مثلث).
   - هامش جانبي قابل للتمدد (`Expandable Side Margin`) بخلفية بيضاء/مسطّرة/منقّطة وطبقات حبر وتثبيت مستقلة.
   - **Audio Synced Notes**: تسجيل محلي M4A/AAC مع إيقاف/استئناف وربط كل ضربة قلم بطابعها الزمني.

3. **AI Point to Explain** (`core/ai/`):
   - تحديد بالنقر/Lasso + OCR محلي مدمج (ML Kit Latin دون إنترنت) + بوابة موافقة صريحة (`AiConsentDialog`) قبل إرسال أي بيانات.
   - نافذة عائمة قابلة للسحب وتغيير الحجم (`FloatingExplanationPanel`) تعرض: الشرح العربي الطبي، الربط السريري، رسم SVG منقّح (`SvgSanitizer` + `SvgCanvasRenderer` دون WebView)، مع 4 أزرار فعلية (إدراج بالصفحة، تثبيت بالهامش، حفظ بالملخصات، إغلاق).

4. **Medical Intelligence Tools**:
   - قاموس طبي دون إنترنت مع 25 مصطلحاً موثّقاً + تفكيك لغوي (`Prefix/Root/Suffix`) مع شارة ثقة تميّز الموثّق من الاستدلالي.
   - بطاقات تعليمية بخوارزمية **FSRS-5** + نظام **Image Occlusion**.
   - مولّد أسئلة سريرية بأسلوب USMLE مرتبط بنص المحاضرة.
   - صانع وسائل الحفظ (`Mnemonics`) دون إنترنت أو عبر Gemini مع الحفاظ على جميع العناصر.
   - مرجع مخبري سريع دون إنترنت (CBC, Electrolytes, ABG, LFT, RFT, Coagulation, Vitals) + 7 حاسبات طبية مع الصيغ والوحدات والقيود.

---

## إعداد مفتاح Gemini API والأمان

- **طريقة الحصول على المفتاح:** من Google AI Studio عبر حسابك (`API Keys`).
- **الإدخال داخل التطبيق:** من صفحة **الإعدادات والأمان ← إعدادات Google Gemini API**.
- **التخزين الآمن:** يُشفَّر المفتاح محلياً باستخدام **Android Keystore (`AES/GCM/NoPadding`, 256-bit)** وتُخزَّن فقط قيمة `IV + Ciphertext` في Preferences DataStore المستبعد من النسخ السحابي (`backup_rules.xml` و`data_extraction_rules.xml`).
- **النقل الآمن:** يُرسل المفتاح في ترويسة `x-goog-api-key` فقط، ولا يظهر أبداً في عنوان URL أو Logcat أو Room أو APK.
- **الإنتاج العام:** يُوصى باختيار وضع **Backend Proxy (HTTPS)** لإخفاء المفتاح خلف خادم وسيط يملك المصادقة وتحديد الحصص.

## القيود التقنية الموثّقة

1. **OCR العربي المحلي:** نماذج ML Kit v2 الرسمية لا تتضمن اللغة العربية؛ لذلك تُستخرج النصوص العربية من ملفات PDF/DOCX/PPTX الأصلية مباشرة دون إنترنت، ويُستخدم ML Kit للإنجليزية، بينما تُرسل القصاصات العربية الممسوحة ضوئياً إلى Gemini Multimodal بعد موافقتك.
2. **تحويل DOCX/PPTX:** التحويل المحلي يحافظ على النصوص والعناوين والألوان والجداول والأشكال والصور الأساسية؛ قد تختلف بعض عناصر Microsoft Office المتقدمة (مثل SmartArt والرسوم ثلاثية الأبعاد).

## أوامر البناء والاختبار والتوقيع

```bash
./gradlew clean
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

لتوقيع نسخة Release محلياً دون حفظ الأسرار داخل المشروع:

1. أنشئي Keystore خاصاً بكِ:
   ```bash
   keytool -genkey -v -keystore dr-yaqeen-release.jks -alias dryaqeen -keyalg RSA -keysize 2048 -validity 10000
   ```
2. صدّري متغيرات البيئة (أو أنشئي `keystore.properties` المستبعد بـ`.gitignore`):
   ```bash
   export KEYSTORE_PATH=/path/to/dr-yaqeen-release.jks
   export KEYSTORE_PASSWORD=...
   export KEY_ALIAS=dryaqeen
   export KEY_PASSWORD=...
   ./gradlew assembleRelease
   ```
3. مسار APK الناتج:
   `app/build/outputs/apk/release/app-release.apk` (أو `app-release-unsigned.apk` في حال عدم توفير مفتاح توقيع).

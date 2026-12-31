# Dr. Yaqeen — د. يقين (`README.md`)

تطبيق Android تعليمي طبي متكامل بهوية وردية ثلاثية الأبعاد (`Pink 3D`) مصمم خصيصاً لطالبة الطب البشري **د. يقين**.

## المعمارية والتقنيات
- **اللغة والواجهة:** Kotlin · Jetpack Compose · Material 3 · RTL Arabic / LTR Medical Terms
- **المعمارية:** Clean Architecture + MVVM · Hilt DI · Navigation Compose · StateFlow / Coroutines
- **التخزين المحلي (Offline-First):** Room (`v4`, 35 جدولاً مع ترحيلات غير مدمرة `v1→v2→v3→v4`) · Jetpack DataStore
- **المستندات والكتابة بالقلم:** PDFBox + PdfRenderer · AndroidX Ink 1.0.0 · ML Kit Latin OCR · `PdfDocument` export
- **الذكاء الاصطناعي:** طبقة مزوّدين موحدة (`AIProvider`: Gemini Developer API باكتشاف نماذج ديناميكي، Backend Proxy HTTPS، وأدابترات جاهزة لـ Firebase AI Logic وVertex AI) مع تشفير المفتاح عبر Android Keystore (AES-256-GCM)
- **المهام والتنبيهات:** WorkManager · `ReminderActionReceiver` · `ReminderBootReceiver` · ساعات هدوء ليلية (`23:00–06:00`)

## متطلبات التشغيل والبناء
- **JDK:** OpenJDK 17 أو 21
- **Android SDK:** `compileSdk = 36`, `minSdk = 30`, `targetSdk = 36`
- **Gradle:** Wrapper 8.13 (مضمن داخل المشروع)

```bash
# تشغيل اختبارات الوحدة
./gradlew testDebugUnitTest --no-daemon

# بناء Debug APK
./gradlew assembleDebug --no-daemon

# بناء Release APK موقّعة (يتطلب متغيرات التوقيع البيئية بدون تضمين أسرار داخل المستودع)
KEYSTORE_PATH=... KEYSTORE_PASSWORD=... KEY_ALIAS=... KEY_PASSWORD=... \
  ./gradlew assembleRelease --no-daemon
```

## الوثائق المرفقة
- [APP_GUIDE_YAQEEN.md](APP_GUIDE_YAQEEN.md) — دليل الدكتورة يقين الكامل داخل وخارج التطبيق.
- [GEMINI_DIAGNOSTICS.md](GEMINI_DIAGNOSTICS.md) — تشخيص مشكلة 404 وآلية اكتشاف النماذج الديناميكية ومزوّدي AI.
- [QA_REPORT.md](QA_REPORT.md) — نتائج الاختبارات الفعلية الصادقة (`PASS` / `BLOCKED` / `NOT TESTED`).
- [RELEASE_NOTES.md](RELEASE_NOTES.md) — ملاحظات الإصدار النهائي `v3.1.0 (Build 6)`.

## الملاحظات الأمنية
- لا يتضمن المستودع أو APK أي مفاتيح API أو كلمات مرور أو Keystore.
- المزامنة السحابية (`My Cloud`) تتطلب إضافة `app/google-services.json` ونشر `firebase/firestore.rules` و`firebase/storage.rules`.

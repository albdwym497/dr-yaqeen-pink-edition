package com.dryaqeen.app.data.local

import com.dryaqeen.app.domain.model.LabItem
import com.dryaqeen.app.domain.model.LabPanel

/**
 * Offline Medical Quick Reference covering CBC, Electrolytes, ABG, LFT, RFT,
 * Coagulation Profile, and Common Vital Signs.
 * Always displays clinical disclaimer noting lab/age/sex/unit variability.
 */
object MedicalReferenceData {

    private const val GENERAL_DISCLAIMER =
        "تنبيه طبي: تختلف القيم المرجعية باختلاف المختبر والعمر والجنس والحمل والوحدات المستخدمة. هذه البيانات مرجع تعليمي سريع وليست بديلاً عن مرجع المختبر المعتمد أو التقييم الطبي السريري."

    val panels: List<LabPanel> = listOf(
        LabPanel(
            id = "cbc",
            titleEn = "CBC (Complete Blood Count)",
            titleAr = "تعداد الدم الكامل",
            disclaimer = GENERAL_DISCLAIMER,
            items = listOf(
                LabItem("WBC", "كريات الدم البيضاء", "4.0 – 11.0", "×10⁹/L", "ترتفع في العدوى والالتهاب واللوكيميا، وتنخفض في بعض الفيروسات وتثبيط النقي."),
                LabItem("RBC (Male)", "كريات الدم الحمراء (ذكور)", "4.5 – 5.9", "×10¹²/L", "تقييم فقر الدم أو كثرة الحمر."),
                LabItem("RBC (Female)", "كريات الدم الحمراء (إناث)", "4.0 – 5.2", "×10¹²/L", "تقييم فقر الدم أو كثرة الحمر."),
                LabItem("Hemoglobin (Male)", "الهيموغلوبين (ذكور)", "13.5 – 17.5", "g/dL", "المؤشر الأساسي لفقر الدم."),
                LabItem("Hemoglobin (Female)", "الهيموغلوبين (إناث)", "12.0 – 15.5", "g/dL", "تختلف العتبة في الحمل (عادةً < 11.0)."),
                LabItem("Hematocrit (Male)", "الهيماتوكريت (ذكور)", "41 – 53", "%", "نسبة حجم الكريات الحمراء من الدم الكلي."),
                LabItem("Hematocrit (Female)", "الهيماتوكريت (إناث)", "36 – 46", "%", "يتأثر بالجفاف وزيادة حجم البلازما."),
                LabItem("MCV", "متوسط حجم الكرية", "80 – 100", "fL", "<80 Microcytic (نقص حديد/ثلاسيميا)، >100 Macrocytic (B12/فوليت)."),
                LabItem("Platelets", "الصفائح الدموية", "150 – 450", "×10⁹/L", "خطر النزف التلقائي يزداد بشدة عند < 20 ×10⁹/L."),
            ),
        ),
        LabPanel(
            id = "electrolytes",
            titleEn = "Electrolytes",
            titleAr = "الشوارد (الإلكتروليتات)",
            disclaimer = GENERAL_DISCLAIMER,
            items = listOf(
                LabItem("Sodium (Na⁺)", "الصوديوم", "135 – 145", "mEq/L", "يحدد الأسمولية خارج الخلوية؛ التصحيح السريع يحمل خطر ODS."),
                LabItem("Potassium (K⁺)", "البوتاسيوم", "3.5 – 5.0", "mEq/L", "اضطرابه يؤثر مباشرة في تخطيط القلب ECG وخطر اللانظميات."),
                LabItem("Chloride (Cl⁻)", "الكلوريد", "98 – 107", "mEq/L", "ضروري لحساب الفجوة الأنيونية Anion Gap."),
                LabItem("Bicarbonate (HCO₃⁻)", "البيكربونات", "22 – 26", "mEq/L", "المؤشر الاستقلابي للتوازن الحمضي القاعدي."),
                LabItem("Calcium (Total)", "الكالسيوم الكلي", "8.5 – 10.5", "mg/dL", "يصحَّح مع الألبومين (معادلة Payne)."),
                LabItem("Ionized Calcium", "الكالسيوم المتأين", "1.12 – 1.32", "mmol/L", "الشكل الفعّال فسيولوجياً والأدق في الحالات الحرجة."),
                LabItem("Magnesium (Mg²⁺)", "المغنيسيوم", "1.7 – 2.2", "mg/dL", "نقصه قد يسبب نقص بوتاسيوم وكالسيوم معندين وTorsades."),
                LabItem("Phosphate (PO₄³⁻)", "الفوسفات", "2.5 – 4.5", "mg/dL", "مهم في Refeeding syndrome وقصور الكلى."),
            ),
        ),
        LabPanel(
            id = "abg",
            titleEn = "ABG (Arterial Blood Gas)",
            titleAr = "غازات الدم الشرياني",
            disclaimer = GENERAL_DISCLAIMER,
            items = listOf(
                LabItem("pH", "الأس الهيدروجيني", "7.35 – 7.45", "—", "<7.35 Acidemia، >7.45 Alkalemia."),
                LabItem("PaCO₂", "ضغط CO₂ الشرياني", "35 – 45", "mmHg", "المكوّن التنفسي (ينقص بفرط التهوية، يرتفع بنقصها)."),
                LabItem("PaO₂", "ضغط O₂ الشرياني", "80 – 100", "mmHg", "على هواء الغرفة FiO₂ 21%، ويتناقص طبيعياً مع العمر."),
                LabItem("HCO₃⁻", "البيكربونات الشريانية", "22 – 26", "mEq/L", "المكوّن الاستقلابي."),
                LabItem("SaO₂", "تشبّع الأكسجين", "95 – 100", "%", "منحنى تفارق الهيموغلوبين غير خطي."),
                LabItem("Lactate", "اللاكتات", "0.5 – 2.0", "mmol/L", "مؤشر نقص التروية النسيجية أو الإنتان."),
            ),
        ),
        LabPanel(
            id = "lft",
            titleEn = "LFT (Liver Function Tests)",
            titleAr = "وظائف الكبد",
            disclaimer = GENERAL_DISCLAIMER,
            items = listOf(
                LabItem("ALT (SGPT)", "ناقل أمين الألانين", "7 – 56", "U/L", "أكثر نوعية للأذية الخلوية الكبدية."),
                LabItem("AST (SGOT)", "ناقل أمين الأسبارتات", "10 – 40", "U/L", "نسبة AST:ALT > 2 قد توحي بالتهاب كبد كحولي."),
                LabItem("ALP", "الفوسفاتاز القلوية", "44 – 147", "U/L", "ترتفع في الركود الصفراوي وأمراض العظام والحمل."),
                LabItem("GGT", "غاما غلوتاميل ترانسفيراز", "9 – 48", "U/L", "تؤكد المنشأ الكبدي/الصفراوي لارتفاع ALP."),
                LabItem("Total Bilirubin", "البيليروبين الكلي", "0.1 – 1.2", "mg/dL", "اليرقان السريري يظهر غالباً فوق 2.5 mg/dL."),
                LabItem("Direct Bilirubin", "البيليروبين المباشر", "0.0 – 0.3", "mg/dL", "يرتفع في الانسداد الصفراوي أو أذية الكبد."),
                LabItem("Albumin", "الألبومين", "3.5 – 5.0", "g/dL", "يعكس الوظيفة التصنيعية الكبدية المزمنة والتغذية."),
            ),
        ),
        LabPanel(
            id = "rft",
            titleEn = "RFT (Renal Function Tests)",
            titleAr = "وظائف الكلى",
            disclaimer = GENERAL_DISCLAIMER,
            items = listOf(
                LabItem("Creatinine (Male)", "الكرياتينين (ذكور)", "0.7 – 1.3", "mg/dL", "يتأثر بالكتلة العضلية؛ يُستكمل بـ eGFR."),
                LabItem("Creatinine (Female)", "الكرياتينين (إناث)", "0.6 – 1.1", "mg/dL", "ارتفاع حاد ≥ 0.3 mg/dL خلال 48 ساعة يشير لـ AKI."),
                LabItem("BUN", "نيتروجين يوريا الدم", "7 – 20", "mg/dL", "نسبة BUN/Cr > 20 توحي بـ Prerenal azotemia أو نزف هضمي علوي."),
                LabItem("Uric Acid", "حمض البول", "3.5 – 7.2", "mg/dL", "مرتبط بالنقرس وTumor Lysis Syndrome."),
                LabItem("eGFR", "معدل الترشيح الكبيبي", "≥ 90", "mL/min/1.73m²", "يُقيَّم بالاقتران مع نسبة ألبومين/كرياتينين في البول."),
            ),
        ),
        LabPanel(
            id = "coag",
            titleEn = "Coagulation Profile",
            titleAr = "تخثر الدم",
            disclaimer = GENERAL_DISCLAIMER,
            items = listOf(
                LabItem("PT", "زمن البروثرومبين", "11 – 13.5", "seconds", "يقيّم المسار الخارجي والمشترك (الوارفارين، نقص فيتامين K، الكبد)."),
                LabItem("INR", "النسبة المعيارية الدولية", "0.8 – 1.1", "—", "الهدف العلاجي بالوارفارين غالباً 2.0–3.0 حسب الاستطباب."),
                LabItem("aPTT", "زمن الثرومبوبلاستين الجزئي", "25 – 35", "seconds", "يقيّم المسار الداخلي والمشترك (الهيبارين غير المجزأ، الهيموفيليا)."),
                LabItem("Fibrinogen", "الفيبرينوجين", "200 – 400", "mg/dL", "ينخفض في DIC وارتفاع الاستهلاك."),
                LabItem("D-dimer", "دي-دايمر", "< 0.5", "μg/mL FEU", "حساس لكن غير نوعي للخثار DVT/PE."),
            ),
        ),
        LabPanel(
            id = "vitals",
            titleEn = "Common Vital Signs (Adult)",
            titleAr = "العلامات الحيوية الشائعة للبالغين",
            disclaimer = GENERAL_DISCLAIMER,
            items = listOf(
                LabItem("Blood Pressure", "ضغط الدم", "< 120 / < 80 (مثالي)", "mmHg", "تختلف الأهداف العلاجية حسب العمر والأمراض المرافقة."),
                LabItem("Heart Rate", "معدل النبض", "60 – 100", "bpm", "قد يكون 50–60 طبيعياً لدى الرياضيين."),
                LabItem("Respiratory Rate", "معدل التنفس", "12 – 20", "breaths/min", "ارتفاعه علامة مبكرة مهمة في الإنتان أو القصور القلبي."),
                LabItem("Temperature", "درجة الحرارة", "36.1 – 37.2", "°C", "الحمى عادةً ≥ 38.0°C (حسب موضع القياس)."),
                LabItem("SpO₂", "تشبّع الأكسجين الطرفي", "95 – 100", "%", "في بعض مرضى COPD يكون الهدف 88–92%."),
            ),
        ),
    )
}

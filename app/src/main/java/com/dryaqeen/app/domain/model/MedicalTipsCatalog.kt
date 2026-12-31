package com.dryaqeen.app.domain.model

enum class TipCategory(val labelAr: String) {
    UNDERSTANDING("الفهم العميق"),
    MEMORY("الحفظ الذكي"),
    SUBJECT("نصائح مواد الطب"),
    HEALTH("صحة الطالبة"),
}

data class MedicalStudyTip(
    val id: String,
    val category: TipCategory,
    val titleAr: String,
    val bodyAr: String,
)

/**
 * «نصيحة دكتورة المستقبل» — Curated daily medical-study tips across understanding,
 * active-recall memory, subject-specific strategies, and sustainable student wellbeing.
 */
object MedicalTipsCatalog {

    val tips: List<MedicalStudyTip> = listOf(
        // Understanding
        MedicalStudyTip("u1", TipCategory.UNDERSTANDING, "افهمي قبل أن تحفظي", "اسألي دائماً: لماذا يحدث هذا؟ وكيف يحدث؟ الفهم يختصر نصف وقت الحفظ."),
        MedicalStudyTip("u2", TipCategory.UNDERSTANDING, "اربطي الشكل بالوظيفة", "اربطي دائماً Anatomy بالـ Physiological Function لفهم الصورة الكاملة."),
        MedicalStudyTip("u3", TipCategory.UNDERSTANDING, "من الطبيعي إلى المرضي", "اربطي Pathology بالتغيرات الطبيعية في الجسم لتتذكري الأعراض منطقياً."),
        MedicalStudyTip("u4", TipCategory.UNDERSTANDING, "الآلية قبل الاسم", "افهمي Mechanism of Action لكل دواء قبل حفظ أسمائه أو آثاره الجانبية."),
        MedicalStudyTip("u5", TipCategory.UNDERSTANDING, "الخرائط الذهنية", "استخدمي الرسومات والمسارات للمعلومات المعقدة والمتداخلة."),
        MedicalStudyTip("u6", TipCategory.UNDERSTANDING, "المقارنة الذكية", "قارني بين الأمراض المتشابهة في جدول فروقات لتثبيت التشخيص التفريقي."),
        // Memory
        MedicalStudyTip("m1", TipCategory.MEMORY, "Active Recall", "استخدمي الاسترجاع النشط بدلاً من إعادة القراءة الصامتة فقط."),
        MedicalStudyTip("m2", TipCategory.MEMORY, "المراجعة المتباعدة", "راجعي المعلومات على فترات متباعدة عبر خوارزمية FSRS في البطاقات."),
        MedicalStudyTip("m3", TipCategory.MEMORY, "بطاقات الصور", "استخدمي Image Occlusion في صور Anatomy وHistology لاختبار التسميات."),
        MedicalStudyTip("m4", TipCategory.MEMORY, "تعلّمي بالشرح", "حاولي شرح المعلومة بصوتك دون النظر إلى الكتاب لاكتشاف الفجوات فوراً."),
        // Subject-specific
        MedicalStudyTip("s1", TipCategory.SUBJECT, "Anatomy", "ابدئي بالموقع والاتجاه والعلاقات التشريحية، ثم الوظيفة والإمداد العصبي والدموي."),
        MedicalStudyTip("s2", TipCategory.SUBJECT, "Physiology", "افهمي آلية عمل الجهاز ثم اربطيها بالرسوم والمنحنيات والمعادلات."),
        MedicalStudyTip("s3", TipCategory.SUBJECT, "Histology", "ركّزي على شكل الخلايا والأنسجة والسمات المميزة لكل شريحة مجهرية."),
        MedicalStudyTip("s4", TipCategory.SUBJECT, "Biochemistry", "ارسمي المسارات الحيوية وتعلمي وظيفة كل خطوة والعوامل المنظمة لها."),
        MedicalStudyTip("s5", TipCategory.SUBJECT, "Pathology", "اربطي Cause وPathogenesis وMorphology وClinical Features معاً."),
        MedicalStudyTip("s6", TipCategory.SUBJECT, "Pharmacology", "أنشئي بطاقة لكل دواء تشمل: Mechanism وIndications وAdverse Effects وContraindications."),
        // Health
        MedicalStudyTip("h1", TipCategory.HEALTH, "الاستراحة ذكاء", "خذي فترات راحة منتظمة؛ الدماغ يثبّت المعلومات في فترات التوقف والهدوء."),
        MedicalStudyTip("h2", TipCategory.HEALTH, "النوم يحفظ الذاكرة", "اهتمي بالنوم الكافي؛ قلة النوم تُضعف الاسترجاع أكثر من نقص ساعات المذاكرة."),
        MedicalStudyTip("h3", TipCategory.HEALTH, "اشربي الماء وابتعدي عن المشتتات", "حافظي على ترطيب جسمك وأبعدي الهاتف أثناء جلسات Pomodoro."),
        MedicalStudyTip("h4", TipCategory.HEALTH, "وقت احتياطي", "لا تؤجلي المراجعة إلى ليلة الامتحان، واتركي دائماً هامشاً للمحاضرات الصعبة."),
    )

    fun tipOfTheDay(epochDay: Long): MedicalStudyTip =
        tips[kotlin.math.abs(epochDay.toInt()) % tips.size]
}

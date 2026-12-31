package com.dryaqeen.app.domain.model

enum class DhikrSection(val labelAr: String) {
    MORNING("أذكار الصباح"),
    EVENING("أذكار المساء"),
    SEEKING_KNOWLEDGE("دعاء طلب العلم"),
    BEFORE_STUDY("دعاء قبل المذاكرة"),
    BEFORE_EXAM("أذكار قبل الامتحان"),
    ANXIETY("دعاء عند القلق"),
    AFTER_STUDY("بعد الدراسة"),
}

data class ZadYaqeenItem(
    val id: String,
    val section: DhikrSection,
    val category: DhikrCategory,
    val arabicText: String,
    val sourceCitation: String,
    val authenticityNote: String,
    val repeatCount: Int = 1,
)

/**
 * Carefully verified catalog for «زاد يقين».
 * Strictly separates Quranic verses, authenticated Prophetic narrations (with citation & grading),
 * and clearly labeled general duas — never fabricating hadiths or claiming a specific Prophetic
 * exam dua exists.
 */
object ZadYaqeenCatalog {

    const val EXAM_NOTICE_AR =
        "تنبيه شرعي: لا يثبت حديث نبوي مخصوص للامتحان بعينه، وإنما يُشرع الدعاء بالتيسير والانشراح والتوكل."

    val items: List<ZadYaqeenItem> = listOf(
        // === أذكار الصباح ===
        ZadYaqeenItem(
            id = "m_1",
            section = DhikrSection.MORNING,
            category = DhikrCategory.QURAN,
            arabicText = "﴿اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ ۚ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ…﴾ (آية الكرسي)",
            sourceCitation = "سورة البقرة: 255",
            authenticityNote = "آية قرآنية ثابتة في أذكار الصباح والمساء (رواه النسائي في السنن الكبرى، وصححه الألباني في صحيح الترغيب 658).",
        ),
        ZadYaqeenItem(
            id = "m_2",
            section = DhikrSection.MORNING,
            category = DhikrCategory.SUNNAH,
            arabicText = "«اللَّهُمَّ إِنِّي أَسْأَلُكَ عِلْمًا نَافِعًا، وَرِزْقًا طَيِّبًا، وَعَمَلًا مُتَقَبَّلًا»",
            sourceCitation = "سنن ابن ماجه (925) ومسند أحمد",
            authenticityNote = "حديث صحيح (صححه الألباني في صحيح ابن ماجه) — يُقال بعد السلام من صلاة الفجر.",
        ),
        ZadYaqeenItem(
            id = "m_3",
            section = DhikrSection.MORNING,
            category = DhikrCategory.QURAN,
            arabicText = "﴿حَسْبِيَ اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ ۖ عَلَيْهِ تَوَكَّلْتُ ۖ وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ﴾",
            sourceCitation = "سورة التوبة: 129 · سنن أبي داود (5081)",
            authenticityNote = "آية قرآنية قطعية الثبوت، ورد تكرارها 7 مرات صباحاً ومساءً (وفي إسناد الحديث خلاف بين المرفوع والموقوف).",
            repeatCount = 7,
        ),

        // === أذكار المساء ===
        ZadYaqeenItem(
            id = "e_1",
            section = DhikrSection.EVENING,
            category = DhikrCategory.SUNNAH,
            arabicText = "«أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ»",
            sourceCitation = "صحيح مسلم (2723)",
            authenticityNote = "حديث صحيح — من أذكار المساء الثابتة.",
        ),
        ZadYaqeenItem(
            id = "e_2",
            section = DhikrSection.EVENING,
            category = DhikrCategory.SUNNAH,
            arabicText = "«سُبْحَانَ اللَّهِ وَبِحَمْدِهِ»",
            sourceCitation = "صحيح البخاري (6405) وصحيح مسلم (2691)",
            authenticityNote = "متفق عليه — يُسنّ تكراره 100 مرة.",
            repeatCount = 100,
        ),

        // === دعاء طلب العلم ===
        ZadYaqeenItem(
            id = "k_1",
            section = DhikrSection.SEEKING_KNOWLEDGE,
            category = DhikrCategory.QURAN,
            arabicText = "﴿وَقُل رَّبِّ زِدْنِي عِلْمًا﴾",
            sourceCitation = "سورة طه: 114",
            authenticityNote = "آية قرآنية كريمة — في طلب العلم.",
        ),
        ZadYaqeenItem(
            id = "k_2",
            section = DhikrSection.SEEKING_KNOWLEDGE,
            category = DhikrCategory.QURAN,
            arabicText = "﴿يَرْفَعِ اللَّهُ الَّذِينَ آمَنُوا مِنكُمْ وَالَّذِينَ أُوتُوا الْعِلْمَ دَرَجَاتٍ﴾",
            sourceCitation = "سورة المجادلة: 11",
            authenticityNote = "آية قرآنية كريمة — فضل العلم وأهله.",
        ),
        ZadYaqeenItem(
            id = "k_3",
            section = DhikrSection.SEEKING_KNOWLEDGE,
            category = DhikrCategory.SUNNAH,
            arabicText = "«اللَّهُمَّ انْفَعْنِي بِمَا عَلَّمْتَنِي، وَعَلِّمْنِي مَا يَنْفَعُنِي، وَزِدْنِي عِلْمًا»",
            sourceCitation = "سنن الترمذي (3599) وسنن ابن ماجه (251)",
            authenticityNote = "حديث صحيح (صححه الألباني في صحيح الترمذي).",
        ),

        // === دعاء قبل المذاكرة ===
        ZadYaqeenItem(
            id = "bs_1",
            section = DhikrSection.BEFORE_STUDY,
            category = DhikrCategory.QURAN,
            arabicText = "﴿رَبِّ اشْرَحْ لِي صَدْرِي ۝ وَيَسِّرْ لِي أَمْرِي﴾",
            sourceCitation = "سورة طه: 25–26",
            authenticityNote = "آية قرآنية كريمة — انشراح الصدر وتيسير الأمر.",
        ),
        ZadYaqeenItem(
            id = "bs_2",
            section = DhikrSection.BEFORE_STUDY,
            category = DhikrCategory.DUA,
            arabicText = "اللهم ارزقني الفهم والتوفيق والبركة في الوقت، وعلّمني ما ينفعني.",
            sourceCitation = "دعاء عام",
            authenticityNote = "تنبيه: دعاء عام جائز المعنى، وليس حديثاً نبوياً مرفوعاً.",
        ),

        // === أذكار قبل الامتحان ===
        ZadYaqeenItem(
            id = "ex_1",
            section = DhikrSection.BEFORE_EXAM,
            category = DhikrCategory.SUNNAH,
            arabicText = "«اللَّهُمَّ لَا سَهْلَ إِلَّا مَا جَعَلْتَهُ سَهْلًا، وَأَنْتَ تَجْعَلُ الْحَزْنَ إِذَا شِئْتَ سَهْلًا»",
            sourceCitation = "صحيح ابن حبان (974) وعمل اليوم والليلة لابن السني (351)",
            authenticityNote = "صحيح (السلسلة الصحيحة: 2886) — $EXAM_NOTICE_AR",
        ),
        ZadYaqeenItem(
            id = "ex_2",
            section = DhikrSection.BEFORE_EXAM,
            category = DhikrCategory.QURAN,
            arabicText = "﴿وَمَن يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ﴾",
            sourceCitation = "سورة الطلاق: 3",
            authenticityNote = "آية قرآنية كريمة — التوكل على الله قبل كل أمر مهم.",
        ),

        // === دعاء عند القلق ===
        ZadYaqeenItem(
            id = "an_1",
            section = DhikrSection.ANXIETY,
            category = DhikrCategory.QURAN,
            arabicText = "﴿فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا﴾",
            sourceCitation = "سورة الشرح: 5–6",
            authenticityNote = "آية قرآنية كريمة — الطمأنينة والسكينة والأمل.",
        ),
        ZadYaqeenItem(
            id = "an_2",
            section = DhikrSection.ANXIETY,
            category = DhikrCategory.SUNNAH,
            arabicText = "«حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ»",
            sourceCitation = "سورة آل عمران: 173 · صحيح البخاري (4563)",
            authenticityNote = "آية كريمة ودعاء مأثور ثابت في صحيح البخاري.",
        ),
        ZadYaqeenItem(
            id = "an_3",
            section = DhikrSection.ANXIETY,
            category = DhikrCategory.SUNNAH,
            arabicText = "«اللَّهُمَّ إِنِّي أَعُوذُ بِكَ مِنَ الْهَمِّ وَالْحَزَنِ، وَالْعَجْزِ وَالْكَسَلِ»",
            sourceCitation = "صحيح البخاري (6369)",
            authenticityNote = "حديث صحيح — يُقال لتفريج الهم والقلق.",
        ),

        // === أذكار بعد الانتهاء من الدراسة ===
        ZadYaqeenItem(
            id = "as_1",
            section = DhikrSection.AFTER_STUDY,
            category = DhikrCategory.SUNNAH,
            arabicText = "«الْحَمْدُ لِلَّهِ الَّذِي بِنِعْمَتِهِ تَتِمُّ الصَّالِحَاتُ»",
            sourceCitation = "سنن ابن ماجه (3803)",
            authenticityNote = "حديث صحيح (صححه الألباني في صحيح ابن ماجه) — يُقال عند تمام نعمة أو إنجاز.",
        ),
        ZadYaqeenItem(
            id = "as_2",
            section = DhikrSection.AFTER_STUDY,
            category = DhikrCategory.DUA,
            arabicText = "اللهم إني أستودعك ما قرأت وما حفظت وما تعلمت، فردّه إليّ عند حاجتي إليه، إنك على كل شيء قدير.",
            sourceCitation = "دعاء عام مأثور عن بعض طلاب العلم",
            authenticityNote = "تنبيه: دعاء عام جائز المعنى، وليس حديثاً مرفوعاً ثابتاً عن النبي ﷺ.",
        ),
    )

    fun itemsInSection(section: DhikrSection): List<ZadYaqeenItem> =
        items.filter { it.section == section }
}

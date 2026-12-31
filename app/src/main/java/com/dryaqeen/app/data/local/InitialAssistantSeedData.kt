package com.dryaqeen.app.data.local

import com.dryaqeen.app.core.database.AchievementEntity
import com.dryaqeen.app.core.database.AdhkarEntity
import com.dryaqeen.app.core.database.WelcomeMessageEntity
import com.dryaqeen.app.domain.model.DhikrCategory
import com.dryaqeen.app.domain.model.MessageSlot

/**
 * Verified Islamic texts (strictly sourced Quranic verses, authenticated Prophetic duas/adhkar,
 * and clearly labeled general dua — NEVER mixing motivational lines with religious texts),
 * plus Dr. Yaqeen's personalized Welcome & Encouragement messages and Achievements catalog.
 */
object InitialAssistantSeedData {

    fun defaultAdhkar(): List<AdhkarEntity> = listOf(
        // === القرآن الكريم ===
        AdhkarEntity(
            category = DhikrCategory.QURAN.name,
            arabicText = "﴿وَقُل رَّبِّ زِدْنِي عِلْمًا﴾",
            sourceCitation = "سورة طه: 114",
            authenticityNote = "آية قرآنية كريمة — طلب العلم",
            repeatCount = 1,
        ),
        AdhkarEntity(
            category = DhikrCategory.QURAN.name,
            arabicText = "﴿رَبِّ اشْرَحْ لِي صَدْرِي ۝ وَيَسِّرْ لِي أَمْرِي﴾",
            sourceCitation = "سورة طه: 25–26",
            authenticityNote = "آية قرآنية كريمة — انشراح الصدر والتيسير",
            repeatCount = 1,
        ),
        AdhkarEntity(
            category = DhikrCategory.QURAN.name,
            arabicText = "﴿وَمَن يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ﴾",
            sourceCitation = "سورة الطلاق: 3",
            authenticityNote = "آية قرآنية كريمة — التوكل على الله",
            repeatCount = 1,
        ),
        AdhkarEntity(
            category = DhikrCategory.QURAN.name,
            arabicText = "﴿فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا﴾",
            sourceCitation = "سورة الشرح: 5–6",
            authenticityNote = "آية قرآنية كريمة — الطمأنينة والأمل",
            repeatCount = 1,
        ),
        AdhkarEntity(
            category = DhikrCategory.QURAN.name,
            arabicText = "﴿يَرْفَعِ اللَّهُ الَّذِينَ آمَنُوا مِنكُمْ وَالَّذِينَ أُوتُوا الْعِلْمَ دَرَجَاتٍ﴾",
            sourceCitation = "سورة المجادلة: 11",
            authenticityNote = "آية قرآنية كريمة — فضل العلم وأهله",
            repeatCount = 1,
        ),
        // === أدعية وأذكار من السنة النبوية ===
        AdhkarEntity(
            category = DhikrCategory.SUNNAH.name,
            arabicText = "«اللَّهُمَّ إِنِّي أَسْأَلُكَ عِلْمًا نَافِعًا، وَرِزْقًا طَيِّبًا، وَعَمَلًا مُتَقَبَّلًا»",
            sourceCitation = "سنن ابن ماجه (925) ومسند أحمد",
            authenticityNote = "حديث صحيح (صححه الألباني في صحيح ابن ماجه) — يُقال بعد السلام من صلاة الفجر.",
            repeatCount = 1,
        ),
        AdhkarEntity(
            category = DhikrCategory.SUNNAH.name,
            arabicText = "«اللَّهُمَّ لَا سَهْلَ إِلَّا مَا جَعَلْتَهُ سَهْلًا، وَأَنْتَ تَجْعَلُ الْحَزْنَ إِذَا شِئْتَ سَهْلًا»",
            sourceCitation = "صحيح ابن حبان (974) وعمل اليوم والليلة لابن السني (351)",
            authenticityNote = "صحيح (صححه ابن حبان والألباني في السلسلة الصحيحة: 2886).",
            repeatCount = 1,
        ),
        AdhkarEntity(
            category = DhikrCategory.SUNNAH.name,
            arabicText = "«اللَّهُمَّ انْفَعْنِي بِمَا عَلَّمْتَنِي، وَعَلِّمْنِي مَا يَنْفَعُنِي، وَزِدْنِي عِلْمًا»",
            sourceCitation = "سنن الترمذي (3599) وسنن ابن ماجه (251)",
            authenticityNote = "حديث صحيح (صححه الألباني في صحيح الترمذي).",
            repeatCount = 1,
        ),
        AdhkarEntity(
            category = DhikrCategory.SUNNAH.name,
            arabicText = "«سُبْحَانَ اللَّهِ وَبِحَمْدِهِ»",
            sourceCitation = "صحيح البخاري (6405) وصحيح مسلم (2691)",
            authenticityNote = "متفق عليه — يُسنّ تكراره 100 مرة.",
            repeatCount = 100,
        ),
        AdhkarEntity(
            category = DhikrCategory.SUNNAH.name,
            arabicText = "«حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ عَلَيْهِ تَوَكَّلْتُ وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ»",
            sourceCitation = "سورة التوبة: 129 · سنن أبي داود (5081)",
            authenticityNote = "آية كريمة وردت 7 مرات في أذكار الصباح والمساء (في إسناد الحديث خلاف بين الموقوف والمرفوع؛ النص القرآني قطعي الثبوت).",
            repeatCount = 7,
        ),
        // === دعاء عام (موسوم بوضوح — ليس حديثاً) ===
        AdhkarEntity(
            category = DhikrCategory.DUA.name,
            arabicText = "اللهم إني أستودعك ما قرأت وما حفظت وما تعلمت، فردّه إليّ عند حاجتي إليه، إنك على كل شيء قدير.",
            sourceCitation = "دعاء عام مأثور عن بعض طلاب العلم",
            authenticityNote = "تنبيه: دعاء عام جائز المعنى، وليس حديثاً مرفوعاً ثابتاً عن النبي ﷺ.",
            repeatCount = 1,
        ),
    )

    fun defaultWelcomeMessages(): List<WelcomeMessageEntity> = listOf(
        WelcomeMessageEntity(slot = MessageSlot.MORNING.name, text = "أهلين بيك يا أميرة، يوم جديد وفرصة جديدة تقربي فيها من حلمك."),
        WelcomeMessageEntity(slot = MessageSlot.MORNING.name, text = "صباح الورد يا دكتورة المستقبل، خطوة صغيرة اليوم تصنع فرقاً كبيراً غداً."),
        WelcomeMessageEntity(slot = MessageSlot.MORNING.name, text = "ابدئي يومك بهدوء وثقة، أنتِ قادرة على الوصول بإذن الله."),
        WelcomeMessageEntity(slot = MessageSlot.AFTERNOON.name, text = "يا يقين، تذكري أن كل صفحة تقرئينها اليوم تقربك من اللحظة اللي تسمعي فيها لقب دكتورة."),
        WelcomeMessageEntity(slot = MessageSlot.AFTERNOON.name, text = "أهلين بدكتورتنا الجميلة، فخورة بكل خطوة تخطيها في طريق العلم."),
        WelcomeMessageEntity(slot = MessageSlot.AFTERNOON.name, text = "لا تستعجلي النتائج، المهم ألا تتوقفي عن التقدم."),
        WelcomeMessageEntity(slot = MessageSlot.EVENING.name, text = "تعب اليوم هو إنجاز الغد، واسم دكتورة يقين يستاهل كل هذا الاجتهاد."),
        WelcomeMessageEntity(slot = MessageSlot.EVENING.name, text = "مساء الهدوء يا يقين، راجعي إنجازك اليوم وافخري بكل صفحة أنهيتها."),
        WelcomeMessageEntity(slot = MessageSlot.BEDTIME.name, text = "وقت الراحة الآن يا دكتورتنا؛ النوم الجيد يثبّت المعلومات في ذاكرتك ويمنحك طاقة الغد."),
        WelcomeMessageEntity(slot = MessageSlot.BEDTIME.name, text = "لا ترهقي نفسك الليلة يا يقين، غداً يوم أجمل لإكمال رحلتك بإذن الله."),
        WelcomeMessageEntity(slot = MessageSlot.LECTURE_COMPLETED.name, text = "أحسنتِ يا دكتورة المستقبل، محاضرة أخرى أصبحت وراءك."),
        WelcomeMessageEntity(slot = MessageSlot.SUBJECT_COMPLETED.name, text = "إنجاز جميل يا يقين، خطوة جديدة نحو حلمك الكبير."),
        WelcomeMessageEntity(slot = MessageSlot.ON_SCHEDULE.name, text = "رائعة يا أميرة، التزامك اليوم هو استثمار في مستقبلك."),
        WelcomeMessageEntity(slot = MessageSlot.BEHIND_SCHEDULE.name, text = "لا بأس يا يقين، لا تجعلي يوماً غير مثالي يفسد رحلتك، ابدئي من جديد."),
    )

    fun defaultAchievements(): List<AchievementEntity> = listOf(
        AchievementEntity(key = "first_lecture", titleAr = "بداية الرحلة", descriptionAr = "إكمال أول محاضرة طبية في د. يقين."),
        AchievementEntity(key = "five_lectures", titleAr = "همّة عالية", descriptionAr = "إكمال 5 محاضرات طبية بنجاح."),
        AchievementEntity(key = "first_note", titleAr = "قلم الدكتورة", descriptionAr = "كتابة أول ملاحظة مستقلة داخل مادة."),
        AchievementEntity(key = "first_focus", titleAr = "تركيز هادئ", descriptionAr = "إتمام أول جلسة Pomodoro بنجاح."),
        AchievementEntity(key = "hour_study", titleAr = "ساعة من الإتقان", descriptionAr = "إكمال 60 دقيقة من الدراسة المركّزة."),
        AchievementEntity(key = "ten_tasks", titleAr = "التزام رائع", descriptionAr = "إنجاز 10 مهام من الجدول الدراسي."),
    )
}

package com.dryaqeen.app.domain.model

/**
 * Pure Kotlin medical morphology analyzer.
 * Strictly separates verified dictionary lookups from heuristic prefix/root/suffix breakdowns
 * so it never invents deceptive etymologies.
 */
object MorphologyAnalyzer {

    private data class Morpheme(val text: String, val meaningAr: String)

    private val prefixes = listOf(
        Morpheme("hyper", "فرط / زيادة"),
        Morpheme("hypo", "نقص / انخفاض"),
        Morpheme("brady", "بطء"),
        Morpheme("tachy", "تسرّع"),
        Morpheme("peri", "حول / محيط بـ"),
        Morpheme("endo", "داخل"),
        Morpheme("epi", "فوق / على"),
        Morpheme("sub", "تحت"),
        Morpheme("dys", "اضطراب / صعوبة"),
        Morpheme("poly", "متعدد"),
        Morpheme("oligo", "قليل"),
        Morpheme("macro", "كبير"),
        Morpheme("micro", "صغير / مجهري"),
        Morpheme("anti", "ضد / مضاد"),
        Morpheme("auto", "ذاتي"),
        Morpheme("neo", "جديد"),
        Morpheme("pan", "شامل / كل"),
        Morpheme("hemo", "دم"),
        Morpheme("haemo", "دم"),
        Morpheme("an", "دون / غياب"),
        Morpheme("a", "دون / لا"),
    ).sortedByDescending { it.text.length }

    private val suffixes = listOf(
        Morpheme("megaly", "تضخّم"),
        Morpheme("scopy", "تنظير"),
        Morpheme("ectomy", "استئصال"),
        Morpheme("otomy", "شق / فتح"),
        Morpheme("ostomy", "تفميم / فتحة دائمة"),
        Morpheme("plasty", "ترميم / تصنيع"),
        Morpheme("pathy", "اعتلال / مرض"),
        Morpheme("penia", "نقص خلايا"),
        Morpheme("cytosis", "زيادة خلايا"),
        Morpheme("plasia", "نمو / تنسّج"),
        Morpheme("trophy", "تغذية / نمو"),
        Morpheme("lysis", "انحلال / تكسّر"),
        Morpheme("stasis", "توقف / ركود"),
        Morpheme("rrhage", "نزف"),
        Morpheme("emia", "في الدم"),
        Morpheme("uria", "في البول"),
        Morpheme("itis", "التهاب"),
        Morpheme("osis", "حالة مرضية / زيادة"),
        Morpheme("oma", "ورم"),
        Morpheme("algia", "ألم"),
        Morpheme("pnea", "تنفس"),
        Morpheme("gram", "رسم / تسجيل"),
    ).sortedByDescending { it.text.length }

    private val roots = listOf(
        Morpheme("cardio", "القلب"),
        Morpheme("cardi", "القلب"),
        Morpheme("myocard", "عضلة القلب"),
        Morpheme("pericard", "التامور"),
        Morpheme("endocard", "الشغاف"),
        Morpheme("hepato", "الكبد"),
        Morpheme("hepat", "الكبد"),
        Morpheme("nephro", "الكلية"),
        Morpheme("nephr", "الكلية"),
        Morpheme("pneumon", "الرئة"),
        Morpheme("pneumo", "الرئة / الهواء"),
        Morpheme("neuro", "الأعصاب"),
        Morpheme("neur", "الأعصاب"),
        Morpheme("gastro", "المعدة"),
        Morpheme("gastr", "المعدة"),
        Morpheme("entero", "الأمعاء"),
        Morpheme("enter", "الأمعاء"),
        Morpheme("hemat", "الدم"),
        Morpheme("hem", "الدم"),
        Morpheme("thrombo", "خثرة"),
        Morpheme("thromb", "خثرة"),
        Morpheme("leuko", "خلايا بيضاء"),
        Morpheme("erythro", "خلايا حمراء"),
        Morpheme("gluco", "غلوكوز / سكر"),
        Morpheme("glyc", "سكر"),
        Morpheme("kal", "بوتاسيوم"),
        Morpheme("natr", "صوديوم"),
        Morpheme("calc", "كالسيوم"),
        Morpheme("osteo", "عظم"),
        Morpheme("oste", "عظم"),
        Morpheme("arthr", "مفصل"),
        Morpheme("myo", "عضلة"),
        Morpheme("my", "عضلة"),
        Morpheme("dermat", "الجلد"),
        Morpheme("derm", "الجلد"),
        Morpheme("enceph", "الدماغ"),
        Morpheme("mening", "السحايا"),
        Morpheme("angio", "وعاء دموي"),
        Morpheme("vaso", "وعاء دموي"),
        Morpheme("arter", "شريان"),
        Morpheme("ven", "وريد"),
        Morpheme("splen", "الطحال"),
        Morpheme("thyro", "الغدة الدرقية"),
        Morpheme("thyr", "الغدة الدرقية"),
        Morpheme("adren", "الغدة الكظرية"),
        Morpheme("lymph", "اللمف"),
        Morpheme("immun", "المناعة"),
        Morpheme("bacter", "البكتيريا"),
        Morpheme("vir", "الفيروسات"),
    ).sortedByDescending { it.text.length }

    /**
     * Attempts heuristic breakdown only for Latin single-word terms.
     * Returns [MorphologyConfidence.HEURISTIC] if a root and at least one affix match,
     * otherwise [MorphologyConfidence.UNKNOWN] with an empty parts list to avoid fabricated splits.
     */
    fun analyzeHeuristic(term: String): Pair<List<MorphologyPart>, MorphologyConfidence> {
        val clean = term.trim().lowercase()
        if (clean.length < 5 || !clean.all { it in 'a'..'z' }) {
            return emptyList<MorphologyPart>() to MorphologyConfidence.UNKNOWN
        }

        val parts = mutableListOf<MorphologyPart>()
        var remainder = clean
        var matchedPrefix: Morpheme? = null
        var matchedSuffix: Morpheme? = null

        for (p in prefixes) {
            if (remainder.startsWith(p.text) && remainder.length - p.text.length >= 4) {
                // Avoid wrongly stripping single-letter "a" when not clearly medical (e.g., "artery")
                if (p.text == "a" && !remainder.startsWith("anemia") && !remainder.startsWith("apnea") &&
                    !remainder.startsWith("asystole") && !remainder.startsWith("atony")
                ) {
                    continue
                }
                matchedPrefix = p
                remainder = remainder.removePrefix(p.text)
                break
            }
        }

        for (s in suffixes) {
            if (remainder.endsWith(s.text) && remainder.length - s.text.length >= 3) {
                matchedSuffix = s
                remainder = remainder.removeSuffix(s.text)
                break
            }
        }

        val matchedRoot = roots.firstOrNull { root ->
            remainder == root.text || remainder.startsWith(root.text) || root.text.startsWith(remainder) && remainder.length >= 4
        }

        if (matchedRoot == null && (matchedPrefix == null || matchedSuffix == null)) {
            return emptyList<MorphologyPart>() to MorphologyConfidence.UNKNOWN
        }

        matchedPrefix?.let {
            parts += MorphologyPart(it.text + "-", "Prefix", it.meaningAr)
        }
        if (matchedRoot != null) {
            parts += MorphologyPart(remainder, "Root", matchedRoot.meaningAr)
        } else if (remainder.isNotBlank()) {
            parts += MorphologyPart(remainder, "Root", "جذر يحتاج تحققاً قاموسياً")
        }
        matchedSuffix?.let {
            parts += MorphologyPart("-" + it.text, "Suffix", it.meaningAr)
        }

        val confidence = if (matchedRoot != null && (matchedPrefix != null || matchedSuffix != null)) {
            MorphologyConfidence.HEURISTIC
        } else {
            MorphologyConfidence.UNKNOWN
        }
        return if (confidence == MorphologyConfidence.UNKNOWN) {
            emptyList<MorphologyPart>() to MorphologyConfidence.UNKNOWN
        } else {
            parts to confidence
        }
    }
}

package com.dryaqeen.app.data.local

import com.dryaqeen.app.core.database.MedicalDictionaryEntity
import com.dryaqeen.app.core.database.SubjectEntity
import com.dryaqeen.app.domain.model.MorphologyConfidence
import com.dryaqeen.app.domain.model.MorphologyPart
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PartDto(val text: String, val role: String, val meaningAr: String)

/**
 * Default editable medical subjects and verified offline medical dictionary entries
 * seeded into Room on first launch.
 */
object InitialSeedData {
    private val json = Json { encodeDefaults = true }

    fun defaultSubjects(yearId: Long): List<SubjectEntity> = listOf(
        SubjectEntity(yearId = yearId, nameEn = "Anatomy", nameAr = "التشريح", colorHex = 0xFFD96B98L, iconName = "accessibility_new", isDefault = true),
        SubjectEntity(yearId = yearId, nameEn = "Physiology", nameAr = "علم وظائف الأعضاء", colorHex = 0xFFC84F82L, iconName = "monitor_heart", isDefault = true),
        SubjectEntity(yearId = yearId, nameEn = "Histology", nameAr = "علم الأنسجة", colorHex = 0xFFB06D99L, iconName = "biotech", isDefault = true),
        SubjectEntity(yearId = yearId, nameEn = "Biochemistry", nameAr = "الكيمياء الحيوية", colorHex = 0xFFD9A1AEL, iconName = "science", isDefault = true),
        SubjectEntity(yearId = yearId, nameEn = "Pathology", nameAr = "علم الأمراض", colorHex = 0xFFB53D62L, iconName = "coronavirus", isDefault = true),
        SubjectEntity(yearId = yearId, nameEn = "Pharmacology", nameAr = "علم الأدوية", colorHex = 0xFF9E5A82L, iconName = "medication", isDefault = true),
        SubjectEntity(yearId = yearId, nameEn = "Microbiology", nameAr = "علم الأحياء الدقيقة", colorHex = 0xFFEFA6C2L, iconName = "bug_report", isDefault = true),
        SubjectEntity(yearId = yearId, nameEn = "Immunology", nameAr = "علم المناعة", colorHex = 0xFF8C5D73L, iconName = "shield", isDefault = true),
        SubjectEntity(yearId = yearId, nameEn = "Internal Medicine", nameAr = "الطب الباطني", colorHex = 0xFFC2648EL, iconName = "stethoscope", isDefault = true),
        SubjectEntity(yearId = yearId, nameEn = "Surgery", nameAr = "الجراحة", colorHex = 0xFF9B7788L, iconName = "local_hospital", isDefault = true),
    )

    private fun entry(
        term: String,
        translationAr: String,
        pronunciation: String,
        definitionAr: String,
        parts: List<MorphologyPart>,
        similar: List<String>,
        confidence: MorphologyConfidence = MorphologyConfidence.VERIFIED,
        category: String = "General",
    ): MedicalDictionaryEntity = MedicalDictionaryEntity(
        termKey = term.lowercase().trim(),
        displayTerm = term,
        translationAr = translationAr,
        pronunciation = pronunciation,
        definitionAr = definitionAr,
        partsJson = json.encodeToString(parts.map { PartDto(it.text, it.role, it.meaningAr) }),
        similarTermsJson = json.encodeToString(similar),
        confidence = confidence.name,
        category = category,
    )

    fun initialDictionary(): List<MedicalDictionaryEntity> = listOf(
        entry(
            term = "Pericarditis",
            translationAr = "التهاب التامور",
            pronunciation = "/ˌpɛr.ɪ.kɑːrˈdaɪ.tɪs/",
            definitionAr = "التهاب الغشاء الليفي المصلي المحيط بالقلب (Pericardium)، يتظاهر عادةً بألم صدري جنبي يتحسن بالانحناء للأمام وارتفاع مقعر منتشر لقطعة ST.",
            parts = listOf(
                MorphologyPart("peri-", "Prefix", "حول / محيط بـ"),
                MorphologyPart("cardi", "Root", "القلب"),
                MorphologyPart("-itis", "Suffix", "التهاب"),
            ),
            similar = listOf("Myocarditis", "Endocarditis", "Pericardium"),
            category = "Cardiology",
        ),
        entry(
            term = "Myocarditis",
            translationAr = "التهاب عضلة القلب",
            pronunciation = "/ˌmaɪ.oʊ.kɑːrˈdaɪ.tɪs/",
            definitionAr = "عملية التهابية تصيب عضلة القلب (Myocardium)، غالباً بسبب عدوى فيروسية أو مناعة ذاتية.",
            parts = listOf(
                MorphologyPart("myo-", "Prefix", "عضلة"),
                MorphologyPart("cardi", "Root", "القلب"),
                MorphologyPart("-itis", "Suffix", "التهاب"),
            ),
            similar = listOf("Myopathy", "Pericarditis", "Endocarditis"),
            category = "Cardiology",
        ),
        entry(
            term = "Endocarditis",
            translationAr = "التهاب الشغاف",
            pronunciation = "/ˌɛn.doʊ.kɑːrˈdaɪ.tɪs/",
            definitionAr = "التهاب البطانة الداخلية للقلب وصماماته، وغالباً ما يكون خمجياً (Infective Endocarditis) مصحوباً بنباتات صمامية Vegetations.",
            parts = listOf(
                MorphologyPart("endo-", "Prefix", "داخل"),
                MorphologyPart("cardi", "Root", "القلب"),
                MorphologyPart("-itis", "Suffix", "التهاب"),
            ),
            similar = listOf("Pericarditis", "Endocardium", "Myocarditis"),
            category = "Cardiology",
        ),
        entry(
            term = "Hypertrophy",
            translationAr = "تضخّم (زيادة حجم الخلايا)",
            pronunciation = "/haɪˈpɜːr.trə.fi/",
            definitionAr = "زيادة حجم النسيج أو العضو نتيجة زيادة حجم الخلايا المفردة وليس عددها، كما في تضخم البطين الأيسر الناتج عن فرط الضغط.",
            parts = listOf(
                MorphologyPart("hyper-", "Prefix", "فرط / زيادة"),
                MorphologyPart("-trophy", "Suffix", "تغذية / نمو"),
            ),
            similar = listOf("Hyperplasia", "Atrophy", "Dysplasia"),
            category = "Pathology",
        ),
        entry(
            term = "Hyperplasia",
            translationAr = "فرط التنسّج (زيادة عدد الخلايا)",
            pronunciation = "/ˌhaɪ.pərˈpleɪ.ʒə/",
            definitionAr = "زيادة في عدد الخلايا داخل عضو أو نسيج قادر على الانقسام، مما يؤدي إلى زيادة حجمه.",
            parts = listOf(
                MorphologyPart("hyper-", "Prefix", "فرط / زيادة"),
                MorphologyPart("-plasia", "Suffix", "نمو / تكوّن خلوي"),
            ),
            similar = listOf("Hypertrophy", "Metaplasia", "Dysplasia"),
            category = "Pathology",
        ),
        entry(
            term = "Dysplasia",
            translationAr = "خلل التنسّج",
            pronunciation = "/dɪsˈpleɪ.ʒə/",
            definitionAr = "تغيّر غير منتظم في حجم وشكل وترتيب الخلايا الظهارية، يُعدّ آفة قبل سرطانية قابلة للتراجع في مراحلها المبكرة عند زوال المحفز.",
            parts = listOf(
                MorphologyPart("dys-", "Prefix", "اضطراب / شذوذ"),
                MorphologyPart("-plasia", "Suffix", "نمو / تنسّج"),
            ),
            similar = listOf("Metaplasia", "Neoplasia", "Hyperplasia"),
            category = "Pathology",
        ),
        entry(
            term = "Bradycardia",
            translationAr = "بطء القلب",
            pronunciation = "/ˌbræd.ɪˈkɑːr.di.ə/",
            definitionAr = "انخفاض معدل ضربات القلب عن 60 نبضة في الدقيقة لدى البالغين وقت الراحة.",
            parts = listOf(
                MorphologyPart("brady-", "Prefix", "بطء"),
                MorphologyPart("cardi", "Root", "القلب"),
                MorphologyPart("-ia", "Suffix", "حالة"),
            ),
            similar = listOf("Tachycardia", "Bradypnea", "Arrhythmia"),
            category = "Cardiology",
        ),
        entry(
            term = "Tachycardia",
            translationAr = "تسرّع القلب",
            pronunciation = "/ˌtæk.ɪˈkɑːr.di.ə/",
            definitionAr = "ارتفاع معدل ضربات القلب عن 100 نبضة في الدقيقة لدى البالغين.",
            parts = listOf(
                MorphologyPart("tachy-", "Prefix", "تسرّع"),
                MorphologyPart("cardi", "Root", "القلب"),
                MorphologyPart("-ia", "Suffix", "حالة"),
            ),
            similar = listOf("Bradycardia", "Tachypnea", "Palpitation"),
            category = "Cardiology",
        ),
        entry(
            term = "Hepatomegaly",
            translationAr = "تضخّم الكبد",
            pronunciation = "/ˌhɛp.ə.toʊˈmɛɡ.ə.li/",
            definitionAr = "زيادة حجم الكبد عن الحد الطبيعي، ويُشاهد في الاحتقان القلبي، التهاب الكبد، التشمع المبكر، أو الأمراض الارتشاحية.",
            parts = listOf(
                MorphologyPart("hepato-", "Root", "الكبد"),
                MorphologyPart("-megaly", "Suffix", "تضخّم"),
            ),
            similar = listOf("Splenomegaly", "Hepatitis", "Hepatotoxicity"),
            category = "Gastroenterology",
        ),
        entry(
            term = "Nephrolithiasis",
            translationAr = "تحصّي الكلية (حصى الكلى)",
            pronunciation = "/ˌnɛf.roʊ.lɪˈθaɪ.ə.sɪs/",
            definitionAr = "تكوّن حصيات بلورية داخل الكلية، أشهرها أوكسالات الكالسيوم.",
            parts = listOf(
                MorphologyPart("nephro-", "Root", "الكلية"),
                MorphologyPart("lith", "Root", "حصاة / حجر"),
                MorphologyPart("-iasis", "Suffix", "حالة مرضية"),
            ),
            similar = listOf("Cholelithiasis", "Nephritis", "Hydronephrosis"),
            category = "Nephrology",
        ),
        entry(
            term = "Hypokalemia",
            translationAr = "نقص بوتاسيوم الدم",
            pronunciation = "/ˌhaɪ.poʊ.kəˈliː.mi.ə/",
            definitionAr = "انخفاض تركيز بوتاسيوم المصل عن 3.5 mEq/L، يظهر على ECG بتسطح موجة T وظهور موجة U.",
            parts = listOf(
                MorphologyPart("hypo-", "Prefix", "نقص"),
                MorphologyPart("kal", "Root", "بوتاسيوم (من اللاتينية Kalium)"),
                MorphologyPart("-emia", "Suffix", "في الدم"),
            ),
            similar = listOf("Hyperkalemia", "Hyponatremia", "Hypocalcemia"),
            category = "Electrolytes",
        ),
        entry(
            term = "Hyperkalemia",
            translationAr = "فرط بوتاسيوم الدم",
            pronunciation = "/ˌhaɪ.pər.kəˈliː.mi.ə/",
            definitionAr = "ارتفاع تركيز بوتاسيوم المصل فوق 5.0 mEq/L، قد يؤدي إلى موجات T مؤنفة ثم اتساع QRS ورجفان بطيني.",
            parts = listOf(
                MorphologyPart("hyper-", "Prefix", "فرط / زيادة"),
                MorphologyPart("kal", "Root", "بوتاسيوم"),
                MorphologyPart("-emia", "Suffix", "في الدم"),
            ),
            similar = listOf("Hypokalemia", "Hypernatremia", "Acidemia"),
            category = "Electrolytes",
        ),
        entry(
            term = "Thrombocytopenia",
            translationAr = "نقص الصفيحات الدموية",
            pronunciation = "/ˌθrɒm.boʊˌsaɪ.təˈpiː.ni.ə/",
            definitionAr = "انخفاض عدد الصفائح الدموية عن 150×10⁹/L، يتظاهر غالباً بنزف مخاطي أو نمشات Petechiae.",
            parts = listOf(
                MorphologyPart("thrombo-", "Prefix", "خثرة"),
                MorphologyPart("cyto", "Root", "خلية"),
                MorphologyPart("-penia", "Suffix", "نقص / قلة"),
            ),
            similar = listOf("Leukopenia", "Pancytopenia", "Thrombocytosis"),
            category = "Hematology",
        ),
        entry(
            term = "Pancytopenia",
            translationAr = "نقص الكريات الشامل",
            pronunciation = "/ˌpæn.saɪ.təˈpiː.ni.ə/",
            definitionAr = "انخفاض متزامن في سلاسل الدم الثلاث: كريات حمراء وبيضاء وصفائح دموية.",
            parts = listOf(
                MorphologyPart("pan-", "Prefix", "كل / شامل"),
                MorphologyPart("cyto", "Root", "خلية"),
                MorphologyPart("-penia", "Suffix", "نقص"),
            ),
            similar = listOf("Thrombocytopenia", "Neutropenia", "Aplastic Anemia"),
            category = "Hematology",
        ),
        entry(
            term = "Hemolysis",
            translationAr = "انحلال الدم",
            pronunciation = "/hɪˈmɒl.ɪ.sɪs/",
            definitionAr = "تكسّر مبكر لكريات الدم الحمراء داخل الأوعية أو خارجها، يرفع LDH والبيليروبين غير المباشر ويخفض الهابتوغلوبين.",
            parts = listOf(
                MorphologyPart("hemo-", "Prefix", "دم"),
                MorphologyPart("-lysis", "Suffix", "انحلال / تكسّر"),
            ),
            similar = listOf("Hemostasis", "Hematopoiesis", "Hemorrhage"),
            category = "Hematology",
        ),
        entry(
            term = "Pneumothorax",
            translationAr = "استرواح الصدر",
            pronunciation = "/ˌnjuː.moʊˈθɔːr.æks/",
            definitionAr = "تجمع هواء داخل الجوف الجنبي يؤدي إلى انخماص الرئة جزئياً أو كلياً.",
            parts = listOf(
                MorphologyPart("pneumo-", "Root", "هواء / رئة"),
                MorphologyPart("thorax", "Root", "الصدر"),
            ),
            similar = listOf("Hemothorax", "Hydrothorax", "Pleural Effusion"),
            category = "Pulmonology",
        ),
        entry(
            term = "Cholecystectomy",
            translationAr = "استئصال المرارة",
            pronunciation = "/ˌkoʊ.lɪ.sɪsˈtɛk.tə.mi/",
            definitionAr = "إجراء جراحي لإزالة المرارة، وغالباً ما يُنفّذ بالمنظار في التهاب المرارة الحصوي.",
            parts = listOf(
                MorphologyPart("chole-", "Prefix", "صفراء"),
                MorphologyPart("cyst", "Root", "كيس / مثانة"),
                MorphologyPart("-ectomy", "Suffix", "استئصال جراحي"),
            ),
            similar = listOf("Cholelithiasis", "Cholecystitis", "Appendectomy"),
            category = "Surgery",
        ),
        entry(
            term = "Osteomyelitis",
            translationAr = "التهاب العظم والنقي",
            pronunciation = "/ˌɒs.ti.oʊˌmaɪ.əˈlaɪ.tɪs/",
            definitionAr = "عدوى التهابية تصيب العظم ونقيه، غالباً ببكتيريا Staphylococcus aureus.",
            parts = listOf(
                MorphologyPart("osteo-", "Root", "عظم"),
                MorphologyPart("myel", "Root", "نقي العظم / نخاع"),
                MorphologyPart("-itis", "Suffix", "التهاب"),
            ),
            similar = listOf("Osteoarthritis", "Osteomalacia", "Osteoporosis"),
            category = "Orthopedics",
        ),
        entry(
            term = "Polyuria",
            translationAr = "بوال (غزارة البول)",
            pronunciation = "/ˌpɒl.iˈjʊə.ri.ə/",
            definitionAr = "زيادة حجم البول المطروح فوق 3 لترات يومياً لدى البالغين، كما في داء السكري أو السكري الكاذب.",
            parts = listOf(
                MorphologyPart("poly-", "Prefix", "متعدد / كثير"),
                MorphologyPart("-uria", "Suffix", "في البول"),
            ),
            similar = listOf("Oliguria", "Anuria", "Polydipsia"),
            category = "Nephrology",
        ),
        entry(
            term = "Anaphylaxis",
            translationAr = "التأق (صدمة تحسسية شديدة)",
            pronunciation = "/ˌæn.ə.fɪˈlæk.sɪs/",
            definitionAr = "تفاعل فرط تحسس جهازي حاد ومهدد للحياة من النمط الأول (IgE-mediated) يتطلب إعطاء الإبينفرين العضلي فوراً.",
            parts = listOf(
                MorphologyPart("ana-", "Prefix", "ضد / معكوس"),
                MorphologyPart("phylaxis", "Root", "حماية"),
            ),
            similar = listOf("Atopy", "Urticaria", "Angioedema"),
            category = "Immunology",
        ),
        entry(
            term = "Ischemia",
            translationAr = "نقص التروية (إقفار)",
            pronunciation = "/ɪˈskiː.mi.ə/",
            definitionAr = "نقص إمداد الدم والأكسجين إلى نسيج أو عضو مقارنة باحتياجاته الاستقلابية.",
            parts = listOf(
                MorphologyPart("isch-", "Prefix", "حبس / تقييد"),
                MorphologyPart("-emia", "Suffix", "دم"),
            ),
            similar = listOf("Infarction", "Hypoxia", "Thrombosis"),
            category = "Pathology",
        ),
        entry(
            term = "Metaplasia",
            translationAr = "التحوّل النسيجي (الحؤول)",
            pronunciation = "/ˌmɛt.əˈpleɪ.ʒə/",
            definitionAr = "استبدال عكوس لنوع خلوي بالغ بآخر أكثر قدرة على تحمل الضغط المزمن، مثل مريء باريت (Barrett esophagus).",
            parts = listOf(
                MorphologyPart("meta-", "Prefix", "تحوّل / تغيّر"),
                MorphologyPart("-plasia", "Suffix", "نمو / تنسّج"),
            ),
            similar = listOf("Dysplasia", "Hyperplasia", "Neoplasia"),
            category = "Pathology",
        ),
        entry(
            term = "Pharmacokinetics",
            translationAr = "الحرائك الدوائية",
            pronunciation = "/ˌfɑːr.mə.koʊ.kɪˈnɛt.ɪks/",
            definitionAr = "ما يفعله الجسم بالدواء (ADME): الامتصاص، التوزع، الاستقلاب، والإطراح.",
            parts = listOf(
                MorphologyPart("pharmaco-", "Root", "دواء"),
                MorphologyPart("-kinetics", "Root", "حركة"),
            ),
            similar = listOf("Pharmacodynamics", "Bioavailability", "Clearance"),
            category = "Pharmacology",
        ),
        entry(
            term = "Glomerulonephritis",
            translationAr = "التهاب كبيبات الكلى",
            pronunciation = "/ɡloʊˌmɛr.jʊ.loʊ.nəˈfraɪ.tɪs/",
            definitionAr = "التهاب الكبيبات الكلوية يتظاهر بمتلازمة التهابية (بيلة دموية، أسطوانات RBC، وذمة خفيفة، وفرط ضغط).",
            parts = listOf(
                MorphologyPart("glomerulo-", "Root", "كبيبة الكلية"),
                MorphologyPart("nephr", "Root", "الكلية"),
                MorphologyPart("-itis", "Suffix", "التهاب"),
            ),
            similar = listOf("Pyelonephritis", "Nephrotic Syndrome", "Nephritis"),
            category = "Nephrology",
        ),
        entry(
            term = "Subarachnoid",
            translationAr = "تحت العنكبوتية",
            pronunciation = "/ˌsʌb.əˈræk.nɔɪd/",
            definitionAr = "الحيز الواقع بين الغشاء العنكبوتي والأم الحنون ويحتوي السائل الدماغي الشوكي CSF.",
            parts = listOf(
                MorphologyPart("sub-", "Prefix", "تحت"),
                MorphologyPart("arachnoid", "Root", "العنكبوتية"),
            ),
            similar = listOf("Subdural", "Epidural", "Meningitis"),
            category = "Anatomy",
        ),
    )
}

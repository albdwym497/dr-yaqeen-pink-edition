package com.dryaqeen.app.domain.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class CalculatorResult(
    val calculatorNameAr: String,
    val formula: String,
    val valueText: String,
    val unit: String,
    val interpretationAr: String,
    val explanationAr: String,
    val limitationsAr: String,
)

/**
 * Pure Kotlin clinical equations for medical quick reference.
 * Every result exposes its formula, units, brief explanation, and clinical limitations.
 */
object MedicalCalculators {

    fun calculateBmi(weightKg: Double, heightCm: Double): CalculatorResult? {
        if (weightKg <= 0 || heightCm <= 0) return null
        val heightM = heightCm / 100.0
        val bmi = weightKg / (heightM * heightM)
        val category = when {
            bmi < 18.5 -> "نقص وزن (Underweight)"
            bmi < 25.0 -> "وزن طبيعي (Normal)"
            bmi < 30.0 -> "زيادة وزن (Overweight)"
            bmi < 35.0 -> "سمنة درجة أولى (Class I)"
            bmi < 40.0 -> "سمنة درجة ثانية (Class II)"
            else -> "سمنة درجة ثالثة (Class III)"
        }
        return CalculatorResult(
            calculatorNameAr = "مؤشر كتلة الجسم (BMI)",
            formula = "BMI = Weight (kg) / [Height (m)]²",
            valueText = "%.1f".format(bmi),
            unit = "kg/m²",
            interpretationAr = category,
            explanationAr = "مؤشر تقريبي للكتلة الجسدية مقارنة بالطول للبالغين.",
            limitationsAr = "لا يميّز بين الكتلة العضلية والدهون، وتختلف العتبات لدى الأطفال والحوامل والرياضيين وبعض المجموعات العرقية. ليس بديلاً عن التقييم السريري.",
        )
    }

    fun calculateCreatinineClearance(
        ageYears: Double,
        weightKg: Double,
        serumCreatinineMgDl: Double,
        isFemale: Boolean,
    ): CalculatorResult? {
        if (ageYears <= 0 || weightKg <= 0 || serumCreatinineMgDl <= 0) return null
        val base = ((140.0 - ageYears) * weightKg) / (72.0 * serumCreatinineMgDl)
        val crCl = if (isFemale) base * 0.85 else base
        val interpretation = when {
            crCl >= 90 -> "تصفية طبيعية أو مرتفعة"
            crCl >= 60 -> "انخفاض طفيف"
            crCl >= 30 -> "انخفاض متوسط — راجعي تعديل جرعات الأدوية"
            crCl >= 15 -> "انخفاض شديد"
            else -> "فشل كلوي نهائي محتمل"
        }
        return CalculatorResult(
            calculatorNameAr = "تصفية الكرياتينين (Cockcroft-Gault)",
            formula = "CrCl = [(140 - Age) × Weight (kg)] / [72 × SCr (mg/dL)] × (0.85 if female)",
            valueText = "%.1f".format(crCl),
            unit = "mL/min",
            interpretationAr = interpretation,
            explanationAr = "يُستخدم لتقدير تصفية الكرياتينين وغالباً في جداول تعديل جرعات الأدوية.",
            limitationsAr = "يفترض ثبات وظيفة الكلى؛ غير دقيق في القصور الكلوي الحاد (AKI)، السمنة المفرطة (قد يتطلب وزناً مثالياً/معدّلاً)، نقص الكتلة العضلية الشديد، أو الأطفال.",
        )
    }

    /**
     * 2021 CKD-EPI Creatinine equation (race-free).
     */
    fun calculateEgfrCkdEpi2021(
        ageYears: Double,
        serumCreatinineMgDl: Double,
        isFemale: Boolean,
    ): CalculatorResult? {
        if (ageYears < 18 || serumCreatinineMgDl <= 0) return null
        val kappa = if (isFemale) 0.7 else 0.9
        val alpha = if (isFemale) -0.241 else -0.302
        val sexMultiplier = if (isFemale) 1.012 else 1.0
        val ratio = serumCreatinineMgDl / kappa
        val egfr = 142.0 *
            min(ratio, 1.0).pow(alpha) *
            max(ratio, 1.0).pow(-1.200) *
            0.9938.pow(ageYears) *
            sexMultiplier
        val stage = when {
            egfr >= 90 -> "G1: طبيعي أو مرتفع (مع ضرورة التحقق من علامات أذى كلوي)"
            egfr >= 60 -> "G2: انخفاض طفيف"
            egfr >= 45 -> "G3a: انخفاض طفيف إلى متوسط"
            egfr >= 30 -> "G3b: انخفاض متوسط إلى شديد"
            egfr >= 15 -> "G4: انخفاض شديد"
            else -> "G5: فشل كلوي"
        }
        return CalculatorResult(
            calculatorNameAr = "معدل الترشيح الكبيبي (eGFR CKD-EPI 2021)",
            formula = "142 × min(SCr/κ,1)^α × max(SCr/κ,1)^(-1.200) × 0.9938^Age × (1.012 if female)",
            valueText = "%.1f".format(egfr),
            unit = "mL/min/1.73m²",
            interpretationAr = stage,
            explanationAr = "معادلة CKD-EPI لعام 2021 (دون معامل عرق) لتقييم وظيفة الكلى المزمنة لدى البالغين.",
            limitationsAr = "للبالغين ≥ 18 سنة وفي حالة استقرار الكرياتينين فقط. يتأثر بالكتلة العضلية، البتر، الحمل، وتناول الكرياتين. يُرجع إلى المختبر المعتمد والطبيب المعالج.",
        )
    }

    fun calculateCorrectedCalcium(
        measuredCalciumMgDl: Double,
        albuminGDl: Double,
    ): CalculatorResult? {
        if (measuredCalciumMgDl <= 0 || albuminGDl <= 0) return null
        val corrected = measuredCalciumMgDl + 0.8 * (4.0 - albuminGDl)
        val status = when {
            corrected < 8.5 -> "نقص كالسيوم محتمل (Hypocalcemia)"
            corrected <= 10.5 -> "ضمن النطاق المرجعي الشائع (8.5–10.5 mg/dL)"
            else -> "فرط كالسيوم محتمل (Hypercalcemia)"
        }
        return CalculatorResult(
            calculatorNameAr = "الكالسيوم المصحح (Payne)",
            formula = "Corrected Ca = Measured Ca (mg/dL) + 0.8 × (4.0 - Albumin g/dL)",
            valueText = "%.2f".format(corrected),
            unit = "mg/dL",
            interpretationAr = status,
            explanationAr = "يعوّض عن انخفاض الألبومين الذي يحمل نحو 40% من الكالسيوم المصلي.",
            limitationsAr = "المعيار الأدق هو قياس الكالسيوم المتأين (Ionized Calcium)، خاصة لدى مرضى العناية المركزة أو اضطراب pH الشديد.",
        )
    }

    fun calculateAnionGap(
        sodiumMeqL: Double,
        chlorideMeqL: Double,
        bicarbonateMeqL: Double,
        albuminGDl: Double? = null,
    ): CalculatorResult? {
        if (sodiumMeqL <= 0 || chlorideMeqL < 0 || bicarbonateMeqL < 0) return null
        val ag = sodiumMeqL - (chlorideMeqL + bicarbonateMeqL)
        val correctedAg = albuminGDl?.takeIf { it > 0 }?.let { ag + 2.5 * (4.0 - it) }
        val effective = correctedAg ?: ag
        val status = when {
            effective > 12.0 -> "فجوة أنيونية مرتفعة (High Anion Gap)"
            effective < 6.0 -> "فجوة أنيونية منخفضة (تحققي من نقص الألبومين أو الخطأ المخبري)"
            else -> "ضمن النطاق الشائع (8–12 mEq/L)"
        }
        val valueText = if (correctedAg != null) {
            "%.1f (مصحّح: %.1f)".format(ag, correctedAg)
        } else {
            "%.1f".format(ag)
        }
        return CalculatorResult(
            calculatorNameAr = "الفجوة الأنيونية (Anion Gap)",
            formula = "AG = Na⁺ - (Cl⁻ + HCO₃⁻)  |  Corrected = AG + 2.5 × (4.0 - Albumin)",
            valueText = valueText,
            unit = "mEq/L",
            interpretationAr = status,
            explanationAr = "تساعد في تفريق أسباب الحماض الاستقلابي (مثل MUDPILES/GOLDMARK).",
            limitationsAr = "تختلف القيمة المرجعية حسب جهاز المختبر (بعض المختبرات تعتمد 3–11). أدخلي الألبومين إن توفر لتجنب الفجوة الأنيونية الطبيعية الكاذبة.",
        )
    }

    fun calculateSerumOsmolarity(
        sodiumMeqL: Double,
        glucoseMgDl: Double,
        bunMgDl: Double,
    ): CalculatorResult? {
        if (sodiumMeqL <= 0 || glucoseMgDl < 0 || bunMgDl < 0) return null
        val osm = 2.0 * sodiumMeqL + (glucoseMgDl / 18.0) + (bunMgDl / 2.8)
        val status = when {
            osm < 275.0 -> "نقص أسمولية المصل (Hypo-osmolar)"
            osm <= 295.0 -> "ضمن النطاق الشائع (275–295 mOsm/kg)"
            else -> "فرط أسمولية المصل (Hyper-osmolar)"
        }
        return CalculatorResult(
            calculatorNameAr = "أسمولية المصل المحسوبة",
            formula = "Osm = 2×Na⁺ + Glucose(mg/dL)/18 + BUN(mg/dL)/2.8",
            valueText = "%.1f".format(osm),
            unit = "mOsm/kg",
            interpretationAr = status,
            explanationAr = "تقدير للأسمولية المصلية لمقارنتها بالأسمولية المقاسة وحساب Osmolar Gap.",
            limitationsAr = "لا يشمل المواد الأسمولية الخارجية (مثل الميثانول أو الإيثيلين غليكول أو الإيثانول أو المانيتول). استخدمي الوحدات المذكورة بدقة.",
        )
    }

    fun interpretAbg(
        ph: Double,
        paco2MmHg: Double,
        hco3MeqL: Double,
    ): CalculatorResult? {
        if (ph !in 6.5..8.0 || paco2MmHg <= 0 || hco3MeqL <= 0) return null
        val interpretation = buildString {
            when {
                ph < 7.35 -> {
                    append("حماض (Acidemia: pH < 7.35) — ")
                    when {
                        paco2MmHg > 45.0 && hco3MeqL < 22.0 -> append("اضطراب مختلط: حماض تنفسي واستقلابي معاً")
                        paco2MmHg > 45.0 -> append("حماض تنفسي أولي (Respiratory Acidosis)")
                        hco3MeqL < 22.0 -> {
                            val expectedPaco2 = (1.5 * hco3MeqL) + 8.0
                            val comp = when {
                                abs(paco2MmHg - expectedPaco2) <= 2.0 -> "مع معاوضة تنفسية متوقعة (Winter's)"
                                paco2MmHg > expectedPaco2 + 2.0 -> "مع حماض تنفسي مضاف"
                                else -> "مع قلاء تنفسي مضاف"
                            }
                            append("حماض استقلابي أولي (Metabolic Acidosis) $comp [PaCO₂ المتوقع: ${"%.1f".format(expectedPaco2)}±2 mmHg]")
                        }
                        else -> append("حماض خفيف يتطلب ربطاً سريرياً وقياس Anion Gap")
                    }
                }
                ph > 7.45 -> {
                    append("قلاء (Alkalemia: pH > 7.45) — ")
                    when {
                        paco2MmHg < 35.0 && hco3MeqL > 26.0 -> append("اضطراب مختلط: قلاء تنفسي واستقلابي معاً")
                        paco2MmHg < 35.0 -> append("قلاء تنفسي أولي (Respiratory Alkalosis)")
                        hco3MeqL > 26.0 -> {
                            val expectedPaco2 = 0.7 * (hco3MeqL - 24.0) + 40.0
                            val comp = when {
                                abs(paco2MmHg - expectedPaco2) <= 5.0 -> "مع معاوضة تنفسية مناسبة"
                                paco2MmHg > expectedPaco2 + 5.0 -> "مع حماض تنفسي مضاف"
                                else -> "مع قلاء تنفسي مضاف"
                            }
                            append("قلاء استقلابي أولي (Metabolic Alkalosis) $comp [PaCO₂ المتوقع: ${"%.1f".format(expectedPaco2)}±5 mmHg]")
                        }
                        else -> append("قلاء خفيف يتطلب ربطاً سريرياً")
                    }
                }
                else -> {
                    when {
                        paco2MmHg > 45.0 && hco3MeqL > 26.0 ->
                            append("pH ضمن الطبيعي لكن مع قيم شاذة: قد يكون تعويضاً مزمنًا أو اضطراباً مختلطاً (Acid-Base Mixed Disorder).")
                        paco2MmHg < 35.0 && hco3MeqL < 22.0 ->
                            append("pH ضمن الطبيعي مع انخفاض PaCO₂ وHCO₃⁻: اضطراب مختلط محتمل أو معاوضة كاملة.")
                        else -> append("غازات الدم ضمن النطاق الطبيعي الشائع (pH 7.35–7.45, PaCO₂ 35–45, HCO₃⁻ 22–26).")
                    }
                }
            }
        }
        return CalculatorResult(
            calculatorNameAr = "تفسير غازات الدم الشرياني (ABG)",
            formula = "Winter's (Met. Acidosis): PaCO₂ = 1.5×HCO₃⁻ + 8 ± 2",
            valueText = "pH ${"%.2f".format(ph)} | PaCO₂ ${"%.1f".format(paco2MmHg)} | HCO₃⁻ ${"%.1f".format(hco3MeqL)}",
            unit = "mmHg / mEq/L",
            interpretationAr = interpretation,
            explanationAr = "تحليل خطوة بخطوة للحماض/القلاء والاضطراب الأولي والمعاوضة.",
            limitationsAr = "أداة تعليمية فقط: لا تغني عن حساب Anion Gap وDelta Gap والتقييم السريري الكامل ومعايرة غازات الدم الوريدية مقابل الشريانية.",
        )
    }
}

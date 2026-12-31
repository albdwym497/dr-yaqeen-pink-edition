package com.dryaqeen.app

import com.dryaqeen.app.domain.model.MedicalCalculators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicalCalculatorsTest {

    @Test
    fun bmi_normalRangeAndInvalidInput() {
        val res = MedicalCalculators.calculateBmi(weightKg = 68.0, heightCm = 170.0)
        assertNotNull(res)
        assertEquals("23.5", res!!.valueText)
        assertTrue(res.interpretationAr.contains("طبيعي"))
        assertNull(MedicalCalculators.calculateBmi(0.0, 170.0))
    }

    @Test
    fun creatinineClearance_appliesFemaleMultiplier() {
        val male = MedicalCalculators.calculateCreatinineClearance(50.0, 72.0, 1.0, isFemale = false)!!
        val female = MedicalCalculators.calculateCreatinineClearance(50.0, 72.0, 1.0, isFemale = true)!!
        assertEquals("90.0", male.valueText)
        assertEquals("76.5", female.valueText)
    }

    @Test
    fun egfr_rejectsMinorsAndComputesAdult() {
        assertNull(MedicalCalculators.calculateEgfrCkdEpi2021(16.0, 0.9, true))
        val adult = MedicalCalculators.calculateEgfrCkdEpi2021(40.0, 0.8, isFemale = true)!!
        val numeric = adult.valueText.toDouble()
        assertTrue(numeric in 85.0..115.0)
    }

    @Test
    fun correctedCalcium_payneFormula() {
        val res = MedicalCalculators.calculateCorrectedCalcium(measuredCalciumMgDl = 7.6, albuminGDl = 2.0)!!
        // 7.6 + 0.8 * (4.0 - 2.0) = 9.2
        assertEquals("9.20", res.valueText)
    }

    @Test
    fun anionGap_withAndWithoutAlbuminCorrection() {
        val res = MedicalCalculators.calculateAnionGap(140.0, 100.0, 16.0, albuminGDl = 2.0)!!
        // AG = 24.0, Corrected = 24 + 2.5*(4-2) = 29.0
        assertTrue(res.valueText.contains("24.0"))
        assertTrue(res.valueText.contains("29.0"))
        assertTrue(res.interpretationAr.contains("مرتفعة"))
    }

    @Test
    fun serumOsmolarity_expectedValue() {
        val res = MedicalCalculators.calculateSerumOsmolarity(sodiumMeqL = 140.0, glucoseMgDl = 180.0, bunMgDl = 28.0)!!
        // 280 + 10 + 10 = 300.0
        assertEquals("300.0", res.valueText)
    }

    @Test
    fun abg_metabolicAcidosisWintersCompensation() {
        // HCO3 = 12 => expected PaCO2 = 1.5*12 + 8 = 26 +/- 2
        val res = MedicalCalculators.interpretAbg(ph = 7.26, paco2MmHg = 26.0, hco3MeqL = 12.0)!!
        assertTrue(res.interpretationAr.contains("حماض استقلابي"))
        assertTrue(res.interpretationAr.contains("معاوضة تنفسية متوقعة"))
    }
}

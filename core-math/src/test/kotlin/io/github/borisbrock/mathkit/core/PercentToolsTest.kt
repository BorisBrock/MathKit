package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PercentToolsTest {

    private fun de(block: () -> ToolResult?) = I18n.with(Language.DE, block)!!

    @Test
    fun anyTwoOfBasePartAndRateGiveTheThird() {
        assertEquals("12", PercentTools.percent("80", "", "15")!!.answers[0].second)
        assertEquals("80", PercentTools.percent("", "12", "15 %")!!.answers[0].second)
        assertEquals("15 %", PercentTools.percent("80", "12", "")!!.answers[0].second)
    }

    @Test
    fun percentStepsUseTheGermanFormulas() {
        val r = de { PercentTools.percent("80", "", "15") }
        assertEquals("Prozentwert W" to "12", r.answers[0])
        assertEquals("15 % = 0,15", r.steps[0].math)
        assertEquals("W = 80 · 0,15 = 12", r.steps[1].math)
        val g = de { PercentTools.percent("", "12", "15") }
        assertEquals("G = 12 : 0,15 = 80", g.steps[1].math)
    }

    @Test
    fun needsTwoValuesAndOneEmptyField() {
        assertNull(PercentTools.percent("80", "", ""))
        assertFailsWith<MathError> { PercentTools.percent("80", "12", "15") }
        assertFailsWith<MathError> { PercentTools.percent("0", "12", "") }
        assertFailsWith<MathError> { PercentTools.percent("abc", "12", "") }
    }

    @Test
    fun decimalCommasAreRead() {
        assertEquals("1,5", de { PercentTools.percent("10", "", "15") }.answers[0].second)
        assertEquals("19,5", de { PercentTools.percent("130", "", "15") }.answers[0].second)
        assertEquals("2", de { PercentTools.percent("12,5", "", "16") }.answers[0].second)
    }

    @Test
    fun increaseAndDecreaseWithGrowthFactor() {
        val vat = de { PercentTools.change("100", "19", "") }
        assertEquals("Neuer Wert" to "119", vat.answers[0])
        assertEquals("q = 1 + 0,19 = 1,19", vat.steps[0].math)
        val sale = de { PercentTools.change("80", "-25", "") }
        assertEquals("60", sale.answers[0].second)
        assertEquals("q = 1 − 0,25 = 0,75", sale.steps[0].math)
        assertTrue(sale.steps[1].explanation.startsWith("Verminderter"))
        // Price before VAT
        assertEquals("100", PercentTools.change("", "19", "119")!!.answers[0].second)
        // How much was taken off?
        val off = de { PercentTools.change("80", "", "60") }
        assertEquals("Senkung" to "−25 %", off.answers[0])
    }

    @Test
    fun ruleOfThreeProportional() {
        val r = de { PercentTools.ruleOfThree("3", "4,5", "5", inverse = false) }
        assertEquals("7,5", r.answers[0].second)
        assertEquals("1 → 4,5 : 3 = 1,5", r.steps[1].math)
        assertEquals("5 → 1,5 · 5 = 7,5", r.steps[2].math)
    }

    @Test
    fun ruleOfThreeInverse() {
        // 4 workers need 6 days; 3 workers need 8 days.
        val r = de { PercentTools.ruleOfThree("4", "6", "3", inverse = true) }
        assertEquals("8", r.answers[0].second)
        assertEquals("1 → 6 · 4 = 24", r.steps[1].math)
        assertEquals("3 → 24 : 3 = 8", r.steps[2].math)
    }

    @Test
    fun ruleOfThreeMarksRoundedResults() {
        val r = PercentTools.ruleOfThree("3", "1", "1", inverse = false)!!
        assertTrue(r.steps[1].math.contains("≈"))
        assertNull(PercentTools.ruleOfThree("3", "", "1", inverse = false))
        assertFailsWith<MathError> { PercentTools.ruleOfThree("0", "1", "1", inverse = false) }
    }
}

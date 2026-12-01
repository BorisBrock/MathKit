package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InterestToolsTest {

    private fun <T> de(block: () -> T) = I18n.with(Language.DE, block)

    @Test
    fun moneyIsGroupedInBothLanguages() {
        assertEquals("1,234.56", InterestTools.money(1234.555))
        assertEquals("1.234.567,00", de { InterestTools.money(1234567.0) })
        assertEquals("0,50", de { InterestTools.money(0.5) })
        assertEquals("−12.00", InterestTools.money(-12.0))
    }

    @Test
    fun simpleInterestForAYearAndForDays() {
        val year = de { InterestTools.simple("2000", "3", "", "") }!!
        assertEquals("Zinsen Z" to "60,00", year.answers[0])
        assertEquals("2.060,00", year.answers[1].second)
        // 90 days at 4 % on 1200: 1200 · 0.04 · 90/360 = 12
        assertEquals("12.00", InterestTools.simple("1200", "4", "", "90")!!.answers[0].second)
        assertEquals("2,000.00", InterestTools.simple("", "3", "60", "")!!.answers[0].second)
        assertEquals("3 %", InterestTools.simple("2000", "", "60", "")!!.answers[0].second)
        assertNull(InterestTools.simple("2000", "", "", ""))
    }

    @Test
    fun compoundInterestSolvesEachUnknown() {
        val kn = de { InterestTools.compound("1000", "5", "10", "") }!!
        assertEquals("1.628,89", kn.answers[0].second)
        assertEquals("K₁₀ = 1.000,00 · 1,05^10 = 1.628,89", kn.steps[2].math)
        assertEquals(10, kn.table!!.rows.size)
        assertEquals(listOf("10", "77,57", "1.628,89"), kn.table!!.rows.last())
        assertEquals("1,000.00", InterestTools.compound("", "5", "10", "1628.894627")!!.answers[0].second)
        assertEquals("5 %", InterestTools.compound("1000", "", "10", "1628.894627")!!.answers[0].second)
        // Doubling at 5 % takes 14.2 years, so 15 full years.
        val n = de { InterestTools.compound("1000", "5", "", "2000") }!!
        assertEquals("14,2067 Jahre", n.answers[0].second)
        assertEquals("Erreicht nach 15 vollen Jahren", n.answers[1].second)
    }

    @Test
    fun compoundNeedsThreeValues() {
        assertNull(InterestTools.compound("1000", "5", "", ""))
        assertFailsWith<MathError> { InterestTools.compound("1000", "5", "10", "2000") }
        assertFailsWith<MathError> { InterestTools.compound("1000", "0", "", "2000") }
    }

    @Test
    fun savingsPlanPaysInAtTheStartOfEachYear() {
        // 1000 at the start of each year for 2 years at 10 %: (1000·1.1 + 1000)·1.1 = 2310
        val r = InterestTools.savings("", "1000", "10", "2")!!
        assertEquals("2,310.00", r.answers[0].second)
        assertEquals("2,000.00", r.answers[1].second)
        assertEquals("310.00", r.answers[2].second)
        assertEquals(listOf("2", "1,000.00", "210.00", "2,310.00"), r.table!!.rows[1])
        assertEquals("3,000.00", InterestTools.savings("1000", "1000", "0", "2")!!.answers[0].second)
        assertFailsWith<MathError> { InterestTools.savings("", "1000", "10", "2.5") }
    }

    @Test
    fun annuityLoanWithRepaymentPlan() {
        val r = de { InterestTools.loan("10000", "5", "5", "") }!!
        assertEquals("Annuität A pro Jahr" to "2.309,75", r.answers[0])
        val plan = r.table!!.rows
        assertEquals(5, plan.size)
        assertEquals(listOf("1", "10.000,00", "500,00", "1.809,75", "2.309,75"), plan[0])
        assertEquals("1.548,74", r.answers[1].second)
    }

    @Test
    fun loanYearsFromTheAnnuity() {
        val r = InterestTools.loan("10000", "5", "", "2309.75")!!
        assertTrue(r.answers[0].second.startsWith("5 "))
        val longer = InterestTools.loan("10000", "5", "", "1000")!!
        assertNotNull(longer.table)
        assertEquals(15, longer.table!!.rows.size)
        assertFailsWith<MathError> { InterestTools.loan("10000", "5", "", "500") }
        assertFailsWith<MathError> { InterestTools.loan("10000", "5", "5", "2000") }
    }
}

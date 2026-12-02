package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BinomialTest {

    private fun <T> de(block: () -> T) = I18n.with(Language.DE, block)
    private fun answer(n: String, p: String, q: BinomialQuery, k: String, b: String = "") =
        Binomial.compute(n, p, q, k, b)!!.tool.answers[0].second

    @Test
    fun matchesTheTables() {
        // B(10; 0.3)
        assertEquals("0.2668", answer("10", "0.3", BinomialQuery.EQUAL, "3"))
        assertEquals("0.6496", answer("10", "0.3", BinomialQuery.AT_MOST, "3"))
        assertEquals("0.3504", answer("10", "0.3", BinomialQuery.MORE, "3"))
        assertEquals("0.6172", answer("10", "0.3", BinomialQuery.AT_LEAST, "3"))
        assertEquals("0.3828", answer("10", "0.3", BinomialQuery.LESS, "3"))
        assertEquals("0.7004", answer("10", "0.3", BinomialQuery.BETWEEN, "2", "4"))
        // Large n stays accurate: B(1000; 0.5), P(X ≤ 500) ≈ 0.5126
        assertEquals("0.5126", answer("1000", "0.5", BinomialQuery.AT_MOST, "500"))
    }

    @Test
    fun readsFractionsPercentagesAndDecimalCommas() {
        assertEquals("0,4019", de { answer("6", "1/6", BinomialQuery.EQUAL, "1") })
        assertEquals("0.2668", answer("10", "30 %", BinomialQuery.EQUAL, "3"))
        assertEquals("0,2668", de { answer("10", "0,3", BinomialQuery.EQUAL, "3") })
    }

    @Test
    fun germanStepsUseBernoulliAndTheComplement() {
        val r = de { Binomial.compute("10", "0,3", BinomialQuery.AT_LEAST, "3", "")!! }
        assertEquals("X ~ B(10; 0,3)", r.tool.steps[0].math)
        assertEquals("P(X ≥ 3) = 1 − P(X ≤ 2) = 1 − 0,3828 ≈ 0,6172", r.tool.steps[1].math)
        assertEquals("μ = 10 · 0,3 = 3", r.tool.steps[2].math)
        assertEquals(3..10, r.selected)
        val eq = de { Binomial.compute("10", "0,3", BinomialQuery.EQUAL, "3", "")!! }
        assertTrue(eq.tool.steps[1].math.startsWith("P(X = 3) = (10 über 3) · 0,3^3 · 0,7^7 = 120 · 0,027"))
    }

    @Test
    fun tableSkipsTheTailsThatRoundToZero() {
        val r = Binomial.compute("100", "0.5", BinomialQuery.AT_MOST, "50", "")!!
        val rows = r.tool.table!!.rows
        assertTrue(rows.size < 60)
        assertEquals(listOf("50", "0.0796", "0.5398"), rows.first { it[0] == "50" })
        assertEquals(r.visible.first, rows.first()[0].toInt())
    }

    @Test
    fun edgeCasesAndErrors() {
        assertEquals("1.0000", answer("5", "0", BinomialQuery.EQUAL, "0"))
        assertEquals("0.0000", answer("5", "0.5", BinomialQuery.EQUAL, "7"))
        assertEquals("1.0000", answer("5", "0.5", BinomialQuery.AT_MOST, "9"))
        assertNull(Binomial.compute("10", "", BinomialQuery.EQUAL, "3", ""))
        assertNull(Binomial.compute("10", "0.3", BinomialQuery.BETWEEN, "3", ""))
        assertFailsWith<MathError> { Binomial.compute("10", "1.5", BinomialQuery.EQUAL, "3", "") }
        assertFailsWith<MathError> { Binomial.compute("2.5", "0.5", BinomialQuery.EQUAL, "1", "") }
        assertFailsWith<MathError> { Binomial.compute("10", "0.5", BinomialQuery.BETWEEN, "5", "2") }
    }
}

package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class VariablesTest {

    private val vars = mapOf("a" to Value.Exact(Rational.of(3, 4)), "r" to Value.of(2))

    @Test
    fun `stored variables work in calculations, equations and graphs`() {
        val calc = SmartCalculator(variables = vars)
        assertEquals("3/2", (calc.analyze("2a") as CalcResult.Ok).analysis.answer)
        assertEquals("≈ 12.5663706144", (calc.analyze("pi r^2") as CalcResult.Ok).analysis.answer)
        assertEquals("x = 3/2", (calc.analyze("r x = 3") as CalcResult.Ok).analysis.answer)
        assertEquals(1.5, PlotFunction.parse("a x", vars)(2.0))
    }

    @Test
    fun `unknown letters ask to be stored first`() {
        val r = SmartCalculator().analyze("2b")
        assertIs<CalcResult.Error>(r)
        assertTrue(r.message.contains("store a value in b"))
    }

    @Test
    fun `x y z and e cannot be stored`() {
        assertTrue(Variables.isStorable("a"))
        for (n in listOf("x", "y", "z", "e", "ans")) assertTrue(!Variables.isStorable(n), n)
    }

    @Test
    fun `values survive encoding`() {
        for (v in listOf(Value.Exact(Rational.of(-7, 3)), Value.Approx(0.1), Value.of(42))) {
            assertEquals(v, Variables.decode(Variables.encode(v)))
        }
        assertEquals(null, Variables.decode("junk"))
    }
}

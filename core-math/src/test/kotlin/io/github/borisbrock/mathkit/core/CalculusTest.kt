package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CalculusTest {

    private fun d(s: String) = Simplifier.pretty(Derivative.of(Parser.parseExpression(s)))
    private fun anti(s: String) = Integral.antiderivative(Parser.parseExpression(s))?.let { Simplifier.pretty(it) }

    @Test
    fun polynomialDerivatives() {
        assertEquals("3x^2 − 4x + 1", d("x^3 - 2x^2 + x - 7"))
        assertEquals("0", d("5"))
        assertEquals("2x + 2", d("(x + 1)^2"))
    }

    @Test
    fun ruleDerivatives() {
        assertEquals("cos(x)", d("sin(x)"))
        assertEquals("−sin(x)", d("cos x"))
        assertEquals("2x × cos(x^2)", d("sin(x^2)"))
        assertEquals("1/x", d("ln(x)"))
        assertEquals("exp(x)", d("exp(x)"))
        assertEquals("e^x", d("e^x"))
        assertTrue(d("x sin(x)").contains("sin(x)"))
        assertEquals("2^x × ln(2)", d("2^x"))
    }

    @Test
    fun derivativeStepsNameTheRules() {
        val steps = Derivative.steps(Parser.parseExpression("x^3 + sin(2x)"))
        assertTrue(steps.any { it.explanation.startsWith("Power rule") }, steps.toString())
        assertTrue(steps.any { it.explanation.startsWith("Chain rule") }, steps.toString())
        val de = I18n.with(Language.DE) { Derivative.steps(Parser.parseExpression("x sin(x)")) }
        assertTrue(de.any { it.explanation.startsWith("Produktregel") }, de.toString())
    }

    @Test
    fun antiderivatives() {
        assertEquals("(1/3)x^3 − x", anti("x^2 - 1"))
        assertEquals("−cos(x)", anti("sin(x)"))
        assertEquals("1/2 × sin(2x)", anti("cos(2x)"))
        assertTrue(anti("1/x")!!.contains("ln"))
        assertEquals(null, anti("sin(x^2)"))
    }

    @Test
    fun definiteIntegrals() {
        assertEquals("8/3", CalculusTools.integral("x^2", "0", "2").answers[0].second)
        assertEquals("2", CalculusTools.integral("sin(x)", "0", "pi").answers[0].second.removePrefix("≈ "))
        val gauss = CalculusTools.integral("exp(-x^2)", "-3", "3").answers[0].second
        assertTrue(gauss.startsWith("≈ 1.7724"), gauss)
        assertFailsWith<MathError> { CalculusTools.integral("1/x", "-1", "1") }
    }

    @Test
    fun limits() {
        fun lim(f: String, t: String) = CalculusTools.limit(f, t).answers[0].second
        assertEquals("4", lim("(x^2 - 4)/(x - 2)", "2"))
        assertEquals("2", lim("(2x^2 + 1)/(x^2 - 3)", "∞"))
        assertEquals("0", lim("1/x", "inf"))
        assertEquals("1", lim("sin(x)/x", "0"))
        assertEquals("Does not exist", lim("1/x", "0"))
        assertEquals("∞", lim("1/x^2", "0"))
        val steps = CalculusTools.limit("(x^2 - 1)/(x - 1)", "1").steps
        assertTrue(steps.any { it.explanation.contains("0/0") })
    }
}

class CalculusLensTest {
    @Test
    fun functionsOfferDerivativeAndIntegral() {
        val calc = SmartCalculator()
        val a = (calc.analyze("x sin(x)") as CalcResult.Ok).analysis
        assertEquals(listOf(LensId.GRAPH, LensId.DERIVATIVE, LensId.INTEGRAL), a.lenses)
        val d = calc.lens(a, LensId.DERIVATIVE) as LensContent.Steps
        assertEquals("f′(x) = sin(x) + x × cos(x)", d.steps.last().math)
        assertEquals(ToolId.DERIVATIVE, LensId.DERIVATIVE.relatedTool(a.kind))
        val noRule = calc.lens((calc.analyze("sin(x^2)") as CalcResult.Ok).analysis, LensId.INTEGRAL)
        assertTrue(noRule is LensContent.Facts)
    }
}

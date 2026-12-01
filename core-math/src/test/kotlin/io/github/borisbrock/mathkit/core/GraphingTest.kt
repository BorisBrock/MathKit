package io.github.borisbrock.mathkit.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GraphingTest {

    private val vp = Viewport(-10.0, 10.0, -10.0, 10.0)

    @Test
    fun `parses functions with or without a y prefix`() {
        assertEquals(4.0, PlotFunction.parse("x^2")(2.0))
        assertEquals(4.0, PlotFunction.parse("y = x^2")(2.0))
        assertEquals(4.0, PlotFunction.parse("f(x) = x^2")(2.0))
        assertEquals(15.0, PlotFunction.parse("3ans", mapOf("ans" to Value.of(5)))(0.0))
        assertFailsWith<MathError> { PlotFunction.parse("t^2") }
        assertFailsWith<MathError> { PlotFunction.parse("ans + x") }
    }

    @Test
    fun `uses radians and real odd roots`() {
        assertTrue(abs(PlotFunction.parse("sin(x)")(Math.PI / 2) - 1.0) < 1e-12)
        assertEquals(-2.0, PlotFunction.parse("x^(1/3)")(-8.0), 1e-12)
        assertTrue(PlotFunction.parse("sqrt(x)")(-1.0).isNaN())
    }

    @Test
    fun `a smooth function is one connected curve`() {
        val segments = Plotter.sample(PlotFunction.parse("x^2 - 4x + 3")::invoke, vp, 500)
        assertEquals(1, segments.size)
        val s = segments[0]
        assertEquals(-10.0, s[0], 1e-9)
        assertEquals(10.0, s[s.size - 2], 1e-9)
    }

    @Test
    fun `curves break at asymptotes`() {
        assertEquals(2, Plotter.sample(PlotFunction.parse("1/x")::invoke, vp, 500).size)
        // tan has asymptotes at ±π/2, ±3π/2, ±5π/2 inside [−10, 10]: 6 asymptotes, 7 branches.
        assertEquals(7, Plotter.sample(PlotFunction.parse("tan(x)")::invoke, vp, 500).size)
    }

    @Test
    fun `undefined regions leave gaps`() {
        val segments = Plotter.sample(PlotFunction.parse("sqrt(x)")::invoke, vp, 500)
        assertEquals(1, segments.size)
        assertTrue(segments[0][0] >= 0.0)
        assertTrue(segments[0][0] < 0.05, "curve should start close to 0, was ${segments[0][0]}")
    }

    @Test
    fun `nice tick steps`() {
        assertEquals(2.0, Ticks.step(20.0, 10))
        assertEquals(5.0, Ticks.step(40.0, 8))
        assertEquals(0.1, Ticks.step(1.0, 10), 1e-12)
        assertEquals(listOf(-4.0, -2.0, 0.0, 2.0, 4.0), Ticks.values(-5.0, 5.0, 2.0))
        assertEquals("0.3", Ticks.label(0.30000000000000004, 0.1))
        assertEquals("−2", Ticks.label(-2.0, 1.0))
        assertEquals("0", Ticks.label(1e-17, 0.1))
    }

    @Test
    fun `smart input offers graph lenses`() {
        val calc = SmartCalculator()
        val f = (calc.analyze("sin(x) * x") as CalcResult.Ok).analysis
        assertEquals(InputKind.FUNCTION, f.kind)
        assertEquals("y = sin(x) × x", f.answer)
        assertEquals(listOf(LensId.GRAPH, LensId.DERIVATIVE, LensId.INTEGRAL), f.lenses)
        assertEquals(null, calc.preview("x^2"))
        val eq = (calc.analyze("2x + 3 = 11") as CalcResult.Ok).analysis
        assertEquals(listOf("2x + 3", "11"), calc.graphFunctions(eq).map { it.text })
    }
}

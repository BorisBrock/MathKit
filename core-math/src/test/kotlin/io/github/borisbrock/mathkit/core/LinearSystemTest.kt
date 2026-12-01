package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class LinearSystemTest {

    private val calc = SmartCalculator()

    private fun ok(input: String) = (calc.analyze(input) as CalcResult.Ok).analysis
    private fun steps(a: Analysis) = (calc.lens(a, LensId.SOLVE_STEPS) as LensContent.Steps).steps

    @Test
    fun `two equations in x and y`() {
        val a = ok("x + y = 5; x − y = 1")
        assertEquals(InputKind.SYSTEM, a.kind)
        assertEquals("x = 3, y = 2", a.answer)
        assertEquals(listOf(LensId.SOLVE_STEPS, LensId.GRAPH, LensId.CHECK), a.lenses)
        assertEquals(
            listOf(
                Step("Start with the system", "x + y = 5\nx − y = 1"),
                Step("Subtract equation 1 from equation 2 to eliminate x", "x + y = 5\n−2y = −4"),
                Step("Add 1/2 × equation 2 to equation 1 to eliminate y", "x = 3\n−2y = −4"),
                Step("Divide equation 2 by −2", "x = 3\ny = 2"),
                Step("Solution", "x = 3, y = 2"),
            ),
            steps(a),
        )
    }

    @Test
    fun `fractions stay exact and line breaks separate equations`() {
        assertEquals("x = 1/2, y = 1/3", ok("2x + 3y = 2\n4x - 3y = 1").answer)
    }

    @Test
    fun `three unknowns`() {
        assertEquals("x = 1, y = 2, z = 3", ok("x + y + z = 6; 2x - y + z = 3; x + 2y - z = 2").answer)
    }

    @Test
    fun `no solution and infinitely many`() {
        assertEquals("No solution", ok("x + y = 1; x + y = 2").answer)
        assertEquals("Infinitely many solutions", ok("x + y = 1; 2x + 2y = 2").answer)
    }

    @Test
    fun `check inserts the solution into every equation`() {
        val a = ok("2x + y = 7; x - y = 2")
        assertEquals("x = 3, y = 1", a.answer)
        val rows = (calc.lens(a, LensId.CHECK) as LensContent.Facts).rows
        assertEquals("Equation 1" to "7 = 7 ✓", rows[1])
        assertEquals("Equation 2" to "2 = 2 ✓", rows[2])
    }

    @Test
    fun `graph shows each equation as a line`() {
        val a = ok("x + y = 5; x − y = 1")
        val lines = calc.graphFunctions(a)
        assertEquals(listOf("−x + 5", "x − 1"), lines.map { it.text })
        assertEquals(2.0, lines[0](3.0))
        assertEquals(2.0, lines[1](3.0))
    }

    @Test
    fun `stored variables are constants, not unknowns`() {
        val c = SmartCalculator(variables = mapOf("a" to Value.of(2)))
        assertEquals("x = 2, y = 1", (c.analyze("a x + y = 5; x - y = 1") as CalcResult.Ok).analysis.answer)
    }

    @Test
    fun `helpful errors`() {
        val y = calc.analyze("2y = 4")
        assertIs<CalcResult.Error>(y)
        assertTrue(y.message.contains("system"))
        val nonLinear = calc.analyze("x y = 2; x + y = 3")
        assertIs<CalcResult.Error>(nonLinear)
        assertTrue(nonLinear.message.contains("linear"))
        assertIs<CalcResult.Error>(calc.analyze("x + y = 2; 5"))
    }
}

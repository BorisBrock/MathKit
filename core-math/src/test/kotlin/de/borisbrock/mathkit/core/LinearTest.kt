package de.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class LinearTest {

    private val calc = SmartCalculator()

    private fun ok(input: String) = (calc.analyze(input) as CalcResult.Ok).analysis

    @Test
    fun `solves a simple linear equation with steps`() {
        val a = ok("2x + 3 = 11")
        assertEquals(InputKind.EQUATION, a.kind)
        assertEquals("x = 4", a.answer)
        assertEquals(listOf(LensId.SOLVE_STEPS, LensId.GRAPH_BOTH, LensId.CHECK), a.lenses)
        val steps = (calc.lens(a, LensId.SOLVE_STEPS) as LensContent.Steps).steps
        assertEquals(
            listOf(
                Step("Start with the equation", "2x + 3 = 11"),
                Step("Subtract 3 from both sides", "2x = 8"),
                Step("Divide both sides by 2", "x = 4"),
            ),
            steps,
        )
    }

    @Test
    fun `collects x terms from both sides`() {
        val a = ok("5x - 7 = 2x + 8")
        assertEquals("x = 5", a.answer)
        val steps = (calc.lens(a, LensId.SOLVE_STEPS) as LensContent.Steps).steps.map { it.math }
        assertEquals(listOf("5x − 7 = 2x + 8", "3x − 7 = 8", "3x = 15", "x = 5"), steps)
    }

    @Test
    fun `simplifies brackets first`() {
        val a = ok("3(x - 2) = x + 4")
        assertEquals("x = 5", a.answer)
        val steps = (calc.lens(a, LensId.SOLVE_STEPS) as LensContent.Steps).steps
        assertEquals("Simplify both sides", steps[1].explanation)
        assertEquals("3x − 6 = x + 4", steps[1].math)
    }

    @Test
    fun `fractional solutions stay exact`() {
        val a = ok("3x = 2")
        assertEquals("x = 2/3", a.answer)
        assertEquals("x = ≈ 0.666666666667", a.alternateAnswer)
    }

    @Test
    fun `negative coefficient`() {
        assertEquals("x = −3", ok("-x = 3").answer)
        assertEquals("x = 2", ok("x/2 + 1 = 2").answer)
        assertEquals("x = 10", ok("x + 10% x = 11").answer)
    }

    @Test
    fun `no solution and every solution`() {
        assertEquals("No solution", ok("x + 1 = x + 2").answer)
        assertEquals("Every x is a solution", ok("2(x + 1) = 2x + 2").answer)
    }

    @Test
    fun `check lens substitutes the solution`() {
        val a = ok("2x + 3 = 11")
        val facts = (calc.lens(a, LensId.CHECK) as LensContent.Facts).rows.toMap()
        assertEquals("11", facts["Left side"])
        assertEquals("11", facts["Right side"])
        assertEquals("Both sides are equal ✓", facts["Result"])
    }

    @Test
    fun `equations without an exact solver can still be graphed`() {
        // Periodic equations have infinitely many solutions and no solver yet.
        val a = ok("2^x = 4 + sin(x)")
        assertEquals("No exact solver yet", a.answer)
        assertEquals(listOf(LensId.GRAPH_BOTH), a.lenses)
        val fs = calc.graphFunctions(a)
        assertEquals(listOf("2^x", "4 + sin(x)"), fs.map { it.text })
        assertEquals(8.0, fs[0](3.0))
    }

    @Test
    fun `linear expressions are simplified and can find their root`() {
        val a = ok("2(x + 3) - x")
        assertEquals(InputKind.EXPRESSION_IN_X, a.kind)
        assertEquals("x + 6", a.answer)
        assertEquals(listOf(LensId.GRAPH, LensId.FIND_ROOT), a.lenses)
        val steps = (calc.lens(a, LensId.FIND_ROOT) as LensContent.Steps).steps
        assertEquals("x = −6", steps.last().math)
    }

    @Test
    fun `equations without x are checked`() {
        assertEquals("True", ok("2 + 2 = 4").answer)
        assertEquals("False", ok("2 + 2 = 5").answer)
    }
}

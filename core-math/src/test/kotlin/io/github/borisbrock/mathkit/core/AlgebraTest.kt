package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AlgebraTest {

    private fun expr(s: String) = Parser.parseExpression(s)
    private fun eq(s: String): ParsedInput.Equation = Parser.parse(s) as ParsedInput.Equation
    private fun solve(s: String) = eq(s).let { Algebra.solve(it.left, it.right) }

    @Test
    fun polynomialArithmetic() {
        val p = Poly.ofDescending(1, -3, 2)
        assertEquals("x^2 − 3x + 2", p.format())
        val (q, r) = p.divRem(Poly.ofDescending(1, -1))
        assertEquals("x − 2", q.format())
        assertTrue(r.isZero)
        assertEquals("2x − 3", p.derivative().format())
        assertEquals("(1/2)x^2 − x", Algebra.requirePolynomial(expr("x^2/2 - x")).format())
    }

    @Test
    fun expandWithSteps() {
        val (p, steps) = Algebra.expand(expr("(x + 1)^2"))
        assertEquals("x^2 + 2x + 1", p.format())
        assertEquals("(a + b)^2 = a^2 + 2ab + b^2", steps[1].math)
        assertEquals("x^3 − 1", Algebra.expand(expr("(x - 1)(x^2 + x + 1)")).first.format())
        val (_, s2) = Algebra.expand(expr("2(x + 3) - x(x - 1)"))
        assertEquals("2x + 6 − (x^2 − x)", s2[1].math)
        assertEquals("−x^2 + 3x + 6", s2.last().math)
    }

    @Test
    fun factoring() {
        fun f(s: String) = Algebra.factor(expr(s)).first.format()
        assertEquals("(x − 1)(x − 2)", f("x^2 - 3x + 2"))
        assertEquals("2(x − 1)(x + 1)", f("2x^2 - 2"))
        assertEquals("x(x − 5)", f("x^2 - 5x"))
        assertEquals("(x + 1)^2", f("x^2 + 2x + 1"))
        assertEquals("x^2 + 1", f("x^2 + 1"))
        assertEquals("(2x − 1)(x + 3)", f("2x^2 + 5x - 3"))
        assertEquals("x^2(x − 2)", f("x^3 - 2x^2"))
        assertEquals("(x − 1)(x^2 + x + 1)", f("x^3 - 1"))
        assertEquals("(1/2)(x − 2)(x + 2)", f("x^2/2 - 2"))
        assertEquals("−(x − 3)(x + 3)", f("9 - x^2"))
    }

    @Test
    fun quadraticEquations() {
        assertEquals("x₁ = 1, x₂ = 3", solve("x^2 - 4x + 3 = 0").answer())
        assertEquals("x₁ = 1 − √2, x₂ = 1 + √2", solve("x^2 - 2x - 1 = 0").answer())
        assertEquals("x₁ = (−1 − √5)/2, x₂ = (−1 + √5)/2", solve("x^2 + x - 1 = 0").answer())
        assertEquals("x = 2", solve("x^2 - 4x + 4 = 0").answer())
        assertEquals("No real solution", solve("x^2 + 1 = 0").answer())
        assertEquals("x₁ = −√2, x₂ = √2", solve("x^2 = 2").answer())
        assertEquals("x₁ = −3, x₂ = 3", solve("2x^2 = 18").answer())
        assertEquals("x₁ = 0, x₂ = 5", solve("x^2 = 5x").answer())
    }

    @Test
    fun quadraticStepsShowTheDiscriminant() {
        val steps = solve("x^2 - 4x + 3 = 0").steps
        assertTrue(steps.any { it.math == "D = (−4)^2 − 4 × 1 × 3 = 4" }, steps.toString())
        val de = I18n.with(Language.DE) { solve("x^2 - 4x + 3 = 0").steps }
        assertTrue(de.any { it.explanation == "pq-Formel mit p = −4, q = 3" }, de.toString())
        assertTrue(de.any { it.math == "D = (p/2)^2 − q = (−2)^2 − 3 = 1" }, de.toString())
    }

    @Test
    fun germanStepsUseThePqFormula() {
        val de = I18n.with(Language.DE) { solve("2x^2 + 3x - 1 = 0") }
        val en = solve("2x^2 + 3x - 1 = 0")
        assertEquals("Durch 2 teilen, um die Normalform zu erhalten", de.steps[1].explanation, de.steps.toString())
        assertEquals("x^2 + (3/2)x − 1/2 = 0", de.steps[1].math)
        assertTrue(de.steps.any { it.math == "D = (p/2)^2 − q = (3/4)^2 − (−1/2) = 17/16" }, de.steps.toString())
        assertTrue(de.steps.any { it.math == "x = −3/4 ± √(17/16)" }, de.steps.toString())
        assertEquals(en.roots.map { it.text }, de.roots.map { it.text })
        assertEquals("x₁ = (−3 − √17)/4; x₂ = (−3 + √17)/4", I18n.with(Language.DE) { de.answer() })
    }

    @Test
    fun cubicAndHigher() {
        assertEquals("x₁ = 1, x₂ = 2, x₃ = 3", solve("x^3 - 6x^2 + 11x - 6 = 0").answer())
        assertEquals("x = 2", solve("x^3 = 8").answer())
        assertEquals("x₁ = −2, x₂ = 0, x₃ = 2", solve("x^3 = 4x").answer())
        val r = solve("x^3 - x - 1 = 0").roots
        assertEquals(1, r.size)
        assertEquals(1.324717957244746, r[0].approx, 1e-9)
        assertEquals("x₁ = −√2, x₂ = −1, x₃ = 1, x₄ = √2", solve("x^4 - 3x^2 + 2 = 0").answer())
    }

    @Test
    fun numericRoots() {
        val roots = PolyRoots.realRoots(Poly.ofDescending(1, 0, -2))
        assertEquals(2, roots.size)
        assertEquals(Math.sqrt(2.0), roots[1], 1e-12)
        assertEquals(listOf(1.0), PolyRoots.realRoots(Poly.ofDescending(1, -2, 1)).map { Math.round(it * 1e6) / 1e6 })
    }

    @Test
    fun quadraticTool() {
        val r = Algebra.quadraticTool("1", "-4", "3")
        assertEquals("x₁ = 1, x₂ = 3", r.answers[0].second)
        assertEquals("S(2 | −1)", r.answers[1].second)
        assertEquals("y = (x − 2)^2 − 1", r.answers[2].second)
        assertEquals("y = (x − 1)(x − 3)", r.answers[3].second)
        assertEquals("y = 2(x + 1/2)^2 − 1/2", Algebra.quadraticTool("2", "2", "0").answers[2].second)
    }
}

class AlgebraInCalculatorTest {

    private fun ok(input: String): Analysis = (SmartCalculator().analyze(input) as CalcResult.Ok).analysis

    @Test
    fun quadraticEquationsAreSolvedInTheCalculator() {
        val a = ok("x^2 - 5x + 6 = 0")
        assertEquals("x₁ = 2, x₂ = 3", a.answer)
        assertEquals(listOf(LensId.SOLVE_STEPS, LensId.GRAPH_BOTH), a.lenses)
        assertEquals(ToolId.EQUATION_SOLVER, LensId.SOLVE_STEPS.relatedTool(a.kind))
        val single = ok("x^3 = 27")
        assertEquals("x = 3", single.answer)
        assertEquals(Value.of(3), single.value)
        assertEquals("≈ −1.41421356237, ≈ 1.41421356237", ok("x^2 = 2").alternateAnswer)
    }

    @Test
    fun polynomialsOfferExpandOrFactor() {
        assertEquals(listOf(LensId.GRAPH, LensId.FACTOR, LensId.ANALYZE), ok("x^2 - 4").lenses)
        assertEquals(listOf(LensId.GRAPH, LensId.EXPAND, LensId.ANALYZE), ok("(x + 2)(x - 2)").lenses)
        val calc = SmartCalculator()
        val a = ok("x^2 - 4")
        val steps = calc.lens(a, LensId.FACTOR) as LensContent.Steps
        assertEquals("(x − 2)(x + 2)", steps.steps.last().math)
        val roots = calc.lens(a, LensId.FIND_ROOT) as LensContent.Steps
        assertTrue(roots.steps.last().math.contains("x₂ = 2"), roots.steps.toString())
        val analysis = calc.lens(a, LensId.ANALYZE) as LensContent.Facts
        assertEquals("Minimum" to "(0 | −4)", analysis.rows[3])
        assertEquals("x^2 - 4 = 0", calc.toolInput(a, LensId.FIND_ROOT))
    }

    @Test
    fun exponentsDoNotSwallowFractions() {
        assertEquals("(1/2)x^2", Algebra.requirePolynomial(Parser.parseExpression("x^2/2")).format())
        assertEquals("9", ok("27^(2/3)").answer)
    }

    @Test
    fun equationTool() {
        assertEquals("x₁ = −2, x₂ = 2", AlgebraTools.solveEquation("x^2 = 4").answers[0].second)
        assertEquals("x = 2", AlgebraTools.solveEquation("2x + 1 = 5").answers[0].second)
        assertEquals("x = 1, y = 2", AlgebraTools.solveEquation("x + y = 3; x - y = -1").answers[0].second)
        assertEquals("x₁ = 1, x₂ = 2", AlgebraTools.solveEquation("x^2 - 3x + 2").answers[0].second)
        assertEquals("(x + 1)^2", AlgebraTools.factor("x^2 + 2x + 1").answers[0].second)
        assertEquals("x^2 + 2x + 1", AlgebraTools.expand("(x+1)^2").answers[0].second)
    }
}

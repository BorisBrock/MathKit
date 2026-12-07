package de.borisbrock.mathkit.core

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EquationSolverTest {

    private val calc = SmartCalculator()

    private fun ok(input: String, c: SmartCalculator = calc): Analysis {
        val r = c.analyze(input)
        assertTrue(r is CalcResult.Ok, "Expected success for '$input' but got $r")
        return r.analysis
    }

    private fun steps(input: String, c: SmartCalculator = calc): List<Step> =
        (c.lens(ok(input, c), LensId.SOLVE_STEPS) as LensContent.Steps).steps

    private fun solve(input: String, unit: AngleUnit = AngleUnit.DEGREES): SolvedEquationInX? {
        val eq = Parser.parse(input) as ParsedInput.Equation
        return EquationSolver.solve(eq.left, eq.right, Evaluator(unit))
    }

    private fun assertClose(expected: Double, actual: Double) =
        assertTrue(abs(expected - actual) <= 1e-9 * maxOf(1.0, abs(expected)), "$expected vs $actual")

    // ---- Answers ------------------------------------------------------------------------------

    @ParameterizedTest(name = "{0}  →  {1}")
    @CsvSource(
        delimiter = '|',
        value = [
            // Square and cube roots
            "sqrt(x) = 5 | x = 25",
            "√x = 4 | x = 16",
            "sqrt(x) = 0 | x = 0",
            "sqrt(x) = 1/2 | x = 1/4",
            "2sqrt(x) + 1 = 7 | x = 9",
            "sqrt(x) - 3 = 0 | x = 9",
            "5 = sqrt(x) | x = 25",
            "sqrt(2x - 1) = 3 | x = 5",
            "sqrt(x + 1) = x - 1 | x = 3",
            "x - 1 = sqrt(x + 1) | x = 3",
            "sqrt(x) = x | x₁ = 0, x₂ = 1",
            "sqrt(x) + 1 = x | x = (3 + √5)/2",
            "sqrt(2x - 1) = sqrt(x + 3) | x = 4",
            "sqrt(x^2 + 9) = 5 | x₁ = −4, x₂ = 4",
            "cbrt(x) = 2 | x = 8",
            "cbrt(x) = -2 | x = −8",
            "cbrt(x - 1) = 3 | x = 28",
            "x^0.5 = 3 | x = 9",
            "x^(1/2) = 3 | x = 9",
            "x^(1/3) = -2 | x = −8",
            "x^(2/3) = 4 | x₁ = −8, x₂ = 8",
            // Absolute values
            "abs(x) = 5 | x₁ = −5, x₂ = 5",
            "abs(2x - 1) = 3 | x₁ = −1, x₂ = 2",
            "abs(x) = 0 | x = 0",
            "abs(x + 3) = 0 | x = −3",
            "3abs(x) - 2 = 7 | x₁ = −3, x₂ = 3",
            "-abs(x) = -4 | x₁ = −4, x₂ = 4",
            "abs(x)/2 = 1 | x₁ = −2, x₂ = 2",
            "abs(x - 2) = 2x | x = 2/3",
            "abs(x) = abs(x - 4) | x = 2",
            "abs(2x) = abs(x + 3) | x₁ = −1, x₂ = 3",
            "abs(x^2 - 5) = 4 | x₁ = −3, x₂ = −1, x₃ = 1, x₄ = 3",
            // Logarithms
            "ln(x) = 0 | x = 1",
            "ln(x) = 2 | x = e^2",
            "log(x) = 3 | x = 1000",
            "log(x) = -2 | x = 1/100",
            "log(x - 1) = 2 | x = 101",
            "2ln(x) = 0 | x = 1",
            "ln(x^2) = 0 | x₁ = −1, x₂ = 1",
            "ln(x) = ln(2x - 3) | x = 3",
            "log(x) = log(5) | x = 5",
            // Exponentials
            "2^x = 8 | x = 3",
            "2^x = 1 | x = 0",
            "2^x = 1/8 | x = −3",
            "10^x = 1000 | x = 3",
            "2^(x + 1) = 16 | x = 3",
            "4^x = 8 | x = 3/2",
            "3^(2x) = 1/9 | x = −1",
            "5 × 2^x = 40 | x = 3",
            "2^x = 2^(3x - 4) | x = 2",
            "e^x = 5 | x = ln(5)",
            "exp(x) = 5 | x = ln(5)",
            "e^x = 1 | x = 0",
            "10^x = 5 | x = log(5)",
            "2^x = 5 | x = ln(5)/ln(2)",
            // Powers and reciprocals
            "x^2 = pi | x₁ = −√(π), x₂ = √(π)",
            "x^2 + sqrt(2) = 3 | x₁ = −√(3 − √(2)), x₂ = √(3 − √(2))",
            "(x + 1)^2 = pi | x₁ = −√(π) − 1, x₂ = √(π) − 1",
            "x^3 = pi | x = cbrt(π)",
            "x^(-1) = 4 | x = 1/4",
            "x^(-2) = 4 | x₁ = −1/2, x₂ = 1/2",
            "1/x = 4 | x = 1/4",
            "2/x + 1 = 3 | x = 1",
            "6/(x + 1) = 2 | x = 2",
            // Other functions
            "asin(x) = 30 | x = 1/2",
            "acos(x) = 60 | x = 1/2",
            "atan(x) = 45 | x = 1",
            "x! = 120 | x = 5",
            "x! = 1 | x₁ = 0, x₂ = 1",
            "(x - 2)! = 6 | x = 5",
            "50% x = 3 | x = 6",
            "x% = 5 | x = 500",
        ],
    )
    fun `solves equations exactly`(input: String, expected: String) {
        val a = ok(input)
        assertEquals(InputKind.EQUATION, a.kind)
        assertEquals(expected, a.answer)
        assertTrue(LensId.SOLVE_STEPS in a.lenses)
        assertTrue(LensId.GRAPH_BOTH in a.lenses)
    }

    @ParameterizedTest(name = "{0} has no real solution")
    @CsvSource(
        "sqrt(x) = -5",
        "sqrt(x + 1) = -1",
        "sqrt(x - 5) = 1 - x",
        "x^(1/2) = -3",
        "abs(x) = -1",
        "abs(x) + 4 = 1",
        "e^x = -1",
        "e^x = 0",
        "2^x = -8",
        "x^2 = -pi",
        "x^(-1) = 0",
        "1/x = 0",
        "asin(x) = 100",
        "x! = 7",
        "x! = 0",
    )
    fun `recognises equations without a solution`(input: String) {
        val a = ok(input)
        assertEquals("No real solution", a.answer)
        assertEquals(listOf(LensId.SOLVE_STEPS, LensId.GRAPH_BOTH), a.lenses)
        assertTrue(steps(input).size >= 2)
    }

    // ---- Steps --------------------------------------------------------------------------------

    @Test
    fun `square root equation has steps and a check`() {
        val a = ok("sqrt(x) = 5")
        assertEquals("x = 25", a.answer)
        assertNull(a.alternateAnswer)
        assertEquals(listOf(LensId.SOLVE_STEPS, LensId.GRAPH_BOTH, LensId.CHECK), a.lenses)
        assertEquals(
            listOf(
                Step("Start with the equation", "√(x) = 5"),
                Step("Square both sides", "x = 25"),
                Step("Check x = 25 in the original equation: it fits", "√(25) = 5  ⇒  5 = 5 ✓"),
            ),
            steps("sqrt(x) = 5"),
        )
    }

    @Test
    fun `isolates the root before squaring`() {
        assertEquals(
            listOf("2√(x) + 1 = 7", "2√(x) = 6", "√(x) = 3", "x = 9", "2√(9) + 1 = 7  ⇒  7 = 7 ✓"),
            steps("2sqrt(x) + 1 = 7").map { it.math },
        )
        val s = steps("sqrt(x) + 1 = x")
        assertEquals(Step("Bring the other terms to the right side", "√(x) = x − 1"), s[1])
        assertEquals(Step("Square both sides", "x = (x − 1)^2"), s[2])
    }

    @Test
    fun `squaring both sides can add false solutions which the check removes`() {
        val s = steps("sqrt(x + 1) = x - 1")
        assertEquals(Step("Square both sides", "x + 1 = (x − 1)^2"), s[1])
        assertTrue(s.any { it.math == "x₁ = 0, x₂ = 3" }, "Both candidates are found first: $s")
        assertEquals(
            Step("Check x = 0 in the original equation: not a solution", "√(0 + 1) = 0 − 1  ⇒  1 ≠ −1 ✗"),
            s[s.size - 2],
        )
        assertEquals(
            Step("Check x = 3 in the original equation: it fits", "√(3 + 1) = 3 − 1  ⇒  2 = 2 ✓"),
            s.last(),
        )
    }

    @Test
    fun `absolute value splits into two cases`() {
        assertEquals(
            listOf(
                Step("Start with the equation", "abs(2x − 1) = 3"),
                Step("Remove the absolute value: there are two cases", "2x − 1 = 3  or  2x − 1 = −3"),
                Step("Case 1", "2x − 1 = 3"),
                Step("Add 1 to both sides", "2x = 4"),
                Step("Divide both sides by 2", "x = 2"),
                Step("Case 2", "2x − 1 = −3"),
                Step("Add 1 to both sides", "2x = −2"),
                Step("Divide both sides by 2", "x = −1"),
                Step("Solutions", "x₁ = −1, x₂ = 2"),
            ),
            steps("abs(2x - 1) = 3"),
        )
    }

    @Test
    fun `absolute value with x on both sides checks both cases`() {
        val s = steps("abs(x - 2) = 2x")
        assertTrue(s.contains(Step("Check x = −2 in the original equation: not a solution", "abs(−2 − 2) = 2 × (−2)  ⇒  4 ≠ −4 ✗")), "$s")
        assertTrue(s.last().explanation.endsWith("it fits"))
    }

    @Test
    fun `negative absolute value has no solution with a reason`() {
        assertEquals(
            Step("An absolute value is never negative, so there is no solution", "abs(x) = −1"),
            steps("abs(x) = -1").last(),
        )
        assertEquals(
            Step("A square root is never negative, so there is no solution", "√(x) = −5"),
            steps("sqrt(x) = -5").last(),
        )
    }

    @Test
    fun `logarithm and exponential steps`() {
        assertEquals(listOf("ln(x) = 2", "x = e^2"), steps("ln(x) = 2").map { it.math })
        assertEquals(listOf("log(x − 1) = 2", "x − 1 = 100", "x = 101"), steps("log(x - 1) = 2").map { it.math })
        assertEquals(
            listOf(
                Step("Start with the equation", "2^(x + 1) = 16"),
                Step("Write 16 as a power of 2", "2^(x + 1) = 2^4"),
                Step("Compare the exponents", "x + 1 = 4"),
                Step("Subtract 1 from both sides", "x = 3"),
            ),
            steps("2^(x + 1) = 16"),
        )
        assertEquals(Step("Take ln of both sides", "x = ln(5)"), steps("e^x = 5").last())
        assertEquals(Step("Take ln of both sides, then divide by ln(2)", "x = ln(5) ÷ ln(2)"), steps("2^x = 5").last())
    }

    @Test
    fun `solutions that are not rational come with decimals`() {
        val a = ok("ln(x) = 2")
        assertEquals("x = e^2", a.answer)
        assertEquals("x ≈ 7.38905609893", a.alternateAnswer)
        assertEquals("≈ −1.77245385091, ≈ 1.77245385091", ok("x^2 = pi").alternateAnswer)
        assertEquals("x ≈ 1.5", ok("4^x = 8").alternateAnswer)
    }

    @Test
    fun `check lens works for exact and approximate solutions`() {
        val exact = calc.lens(ok("sqrt(x) = 5"), LensId.CHECK) as LensContent.Facts
        assertEquals("Both sides are equal ✓", exact.rows.toMap()["Result"])
        assertEquals("x = 25", exact.rows.toMap()["Insert"])
        val approx = calc.lens(ok("e^x = 5"), LensId.CHECK) as LensContent.Facts
        assertEquals("Both sides are equal ✓", approx.rows.toMap()["Result"])
    }

    @Test
    fun `uses stored variables`() {
        val c = SmartCalculator(variables = mapOf("a" to Value.of(4)))
        assertEquals("x = 16", ok("sqrt(x) = a", c).answer)
        assertEquals("x₁ = −4, x₂ = 4", ok("abs(x) = a", c).answer)
        assertEquals("x = 25", ok("sqrt(x) = ans", SmartCalculator(ans = Value.of(5))).answer)
    }

    @Test
    fun `preview shows the solution while typing`() {
        assertEquals("x = 25", calc.preview("sqrt(x) = 5"))
        assertEquals("x₁ = −5, x₂ = 5", calc.preview("abs(x) = 5"))
    }

    // ---- Numeric search -----------------------------------------------------------------------

    @Test
    fun `mixed equations are solved numerically`() {
        val a = ok("2^x = 4 - x")
        assertEquals("x ≈ 1.38616698007", a.answer)
        assertNull(a.alternateAnswer)
        assertEquals(listOf(LensId.SOLVE_STEPS, LensId.GRAPH_BOTH, LensId.CHECK), a.lenses)
        val s = steps("2^x = 4 - x")
        assertTrue(s[1].explanation.contains("numerically"), "$s")
        assertEquals(Step("Solution", "x ≈ 1.38616698007"), s.last())
        val check = calc.lens(a, LensId.CHECK) as LensContent.Facts
        assertEquals("Both sides are equal ✓", check.rows.toMap()["Result"])
    }

    @Test
    fun `numeric solutions that are whole numbers are shown exactly`() {
        assertEquals("x₁ ≈ −0.766664695962, x₂ = 2, x₃ = 4", ok("2^x = x^2").answer)
        assertEquals("x = 2", ok("x^x = 4").answer)
        assertEquals("x = 4", ok("sqrt(x) + sqrt(x + 5) = 5").answer)
    }

    @Test
    fun `numeric search reports when it finds nothing`() {
        val s = assertNotNull(solve("e^x + x^2 = -1"))
        assertTrue(s.numeric)
        assertTrue(s.roots.isEmpty())
        assertEquals("No solution found", s.answer())
        assertEquals("No solution found in this range", s.steps.last().explanation)
    }

    @Test
    fun `numeric roots are accurate`() {
        val s = assertNotNull(solve("x + e^x = 2"))
        assertTrue(s.numeric)
        val x = s.roots.single().approx
        assertClose(2.0, x + Math.exp(x))
    }

    @Test
    fun `periodic equations are not solved yet`() {
        assertNull(solve("sin(x) = 0.5"))
        assertNull(solve("cos(2x) = x"))
        val a = ok("sin(x) = 0.5")
        assertEquals("No exact solver yet", a.answer)
        assertEquals(listOf(LensId.GRAPH_BOTH), a.lenses)
        assertFailsWith<MathError> { AlgebraTools.solveEquation("tan(x) = 1") }
    }

    @Test
    fun `infinitely many solutions in one case fall back`() {
        // |x| = x holds for every x ≥ 0, which the answer cannot show yet.
        assertEquals("No exact solver yet", ok("abs(x) = x").answer)
    }

    // ---- Direct use ---------------------------------------------------------------------------

    @Test
    fun `exact results carry their values`() {
        val s = assertNotNull(solve("sqrt(x) = 5"))
        assertFalse(s.numeric)
        assertEquals(listOf(RealRoot("25", 25.0, Rational.of(25))), s.roots)
        val e = assertNotNull(solve("e^x = 5")).roots.single()
        assertEquals("ln(5)", e.text)
        assertNull(e.exact)
        assertClose(Math.log(5.0), e.approx)
    }

    @Test
    fun `roots are sorted and without duplicates`() {
        val s = assertNotNull(solve("abs(x^2 - 5) = 4"))
        assertEquals(listOf(-3.0, -1.0, 1.0, 3.0), s.roots.map { it.approx })
    }

    @Test
    fun `inverse trig respects the angle unit`() {
        val deg = assertNotNull(solve("asin(x) = 90"))
        assertEquals("1", deg.roots.single().text)
        val rad = assertNotNull(solve("atan(x) = 0", AngleUnit.RADIANS))
        assertEquals("0", rad.roots.single().text)
        // In radians, 2 is outside the range of asin, so sin(2) is no solution.
        assertTrue(assertNotNull(solve("asin(x) = 2", AngleUnit.RADIANS)).roots.isEmpty())
    }

    // ---- Equation solver tool -----------------------------------------------------------------

    @Test
    fun `equation solver tool solves the new kinds`() {
        val root = AlgebraTools.solveEquation("sqrt(x) = 5")
        assertEquals("Solution" to "x = 25", root.answers[0])
        assertEquals("25", root.calculatorText)
        assertEquals("√(x) = 5", root.steps.first().math)

        val abs = AlgebraTools.solveEquation("abs(x) = 5")
        assertEquals("Solutions" to "x₁ = −5, x₂ = 5", abs.answers[0])
        assertNull(abs.calculatorText)

        val ln = AlgebraTools.solveEquation("ln(x) = 2")
        assertEquals("x = e^2", ln.answers[0].second)
        assertEquals("Decimal" to "≈ 7.38905609893", ln.answers[1])

        val numeric = AlgebraTools.solveEquation("2^x = 4 - x")
        assertEquals(listOf("Solution" to "x ≈ 1.38616698007"), numeric.answers)

        // A plain expression is read as "expression = 0".
        assertEquals("x = 4", AlgebraTools.solveEquation("sqrt(x) - 2").answers[0].second)
    }

    // ---- German -------------------------------------------------------------------------------

    @Test
    fun `steps and answers in German`() {
        I18n.with(Language.DE) {
            assertEquals(
                listOf(
                    Step("Ausgangsgleichung", "√(x) = 5"),
                    Step("Beide Seiten quadrieren", "x = 25"),
                    Step("Probe mit x = 25 in der Ausgangsgleichung: passt", "√(25) = 5  ⇒  5 = 5 ✓"),
                ),
                steps("sqrt(x) = 5"),
            )
            val abs = steps("abs(x) = 5")
            assertEquals(Step("Betrag auflösen: es gibt zwei Fälle", "x = 5  oder  x = −5"), abs[1])
            assertEquals(Step("Fall 1", "x = 5"), abs[2])
            assertEquals("x₁ = −5; x₂ = 5", ok("abs(x) = 5").answer)
            assertEquals("Keine reelle Lösung", ok("abs(x) = -1").answer)
            assertEquals("x ≈ 7,38905609893", ok("ln(x) = 2").alternateAnswer)
            assertEquals("x ≈ 1,38616698007", ok("2^x = 4 - x").answer)
            assertTrue(steps("2^x = 4 - x")[1].explanation.startsWith("Für diese Gleichung gibt es kein exaktes Verfahren"))
            assertEquals("Noch kein exakter Löser", ok("sin(x) = 0.5").answer)
        }
    }

    // ---- Related fixes ------------------------------------------------------------------------

    @Test
    fun `approximate solutions read x ≈ instead of x = ≈`() {
        assertEquals("x ≈ −0.754877666247", ok("x^5 + x + 1 = 0").answer)
        assertNull(ok("x^5 + x + 1 = 0").alternateAnswer)
        assertEquals("x ≈ 0.636619772368", ok("pi x = 2").answer)
        assertEquals("x = 2", ok("x/2 = 1").answer)
    }

    @Test
    fun `negative right operands are printed in brackets`() {
        assertEquals("2 × (−3)", Printer.print(Parser.parseExpression("2 * -3")))
        assertEquals("1 − (−2)", Printer.print(Parser.parseExpression("1 - (-2)")))
        assertEquals("−2 + 3", Printer.print(Parser.parseExpression("-2 + 3")))
    }
}

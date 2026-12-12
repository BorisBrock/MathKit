package de.borisbrock.mathkit.core

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CalculatorTest {

    private fun ok(input: String, unit: AngleUnit = AngleUnit.DEGREES, ans: Value? = null): Analysis {
        val r = SmartCalculator(unit, ans).analyze(input)
        assertIs<CalcResult.Ok>(r, "Expected success for '$input' but got $r")
        return r.analysis
    }

    private fun error(input: String): String {
        val r = SmartCalculator().analyze(input)
        assertIs<CalcResult.Error>(r, "Expected an error for '$input'")
        return r.message
    }

    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource(
        delimiter = '|',
        value = [
            "1 + 2 | 3",
            "2 + 3 × 4 | 14",
            "(2 + 3) × 4 | 20",
            "10 − 4 − 3 | 3",
            "2^3^2 | 512",
            "-2^2 | −4",
            "(-2)^2 | 4",
            "2^-1 | 1/2",
            "3/4 + 1/6 | 11/12",
            "1/3 + 1/3 + 1/3 | 1",
            "6 ÷ 4 | 3/2",
            "1 ÷ 3/4 | 4/3",
            "2/3 × 9/4 | 3/2",
            "2(3 + 4) | 14",
            "(1 + 2)(3 + 4) | 21",
            "5! | 120",
            "20! | 2432902008176640000",
            "sqrt(16) | 4",
            "√(9/4) | 3/2",
            "8^(1/3) | 2",
            "(-8)^(1/3) | −2",
            "27^(2/3) | 9",
            "50% | 1/2",
            "200 × 15% | 30",
            "log(1000) | 3",
            "log(0.01) | −2",
            "ln(1) | 0",
            "abs(-7) | 7",
            "2 × (3 + 4 | 14",
            "4² | 16",
            "1/0 | ERR",
            "0^0 | 1",
            "12345678901234567890 × 98765432109876543210 | 1219326311370217952237463801111263526900",
        ],
    )
    fun `exact arithmetic`(input: String, expected: String) {
        val r = SmartCalculator().analyze(input)
        if (expected == "ERR") {
            assertIs<CalcResult.Error>(r)
        } else {
            assertIs<CalcResult.Ok>(r, "for $input: $r")
            assertEquals(expected, r.analysis.answer, "for $input")
        }
    }

    @Test
    fun `decimal input stays exact and is shown as a decimal`() {
        val a = ok("0.1 + 0.2")
        assertEquals("0.3", a.answer)
        assertEquals("3/10", a.alternateAnswer)
        assertEquals(listOf(LensId.FRACTION), a.lenses)
    }

    @Test
    fun `repeating decimals are marked as rounded`() {
        val a = ok("1/3")
        assertEquals("1/3", a.answer)
        assertEquals("≈ 0.333333333333", a.alternateAnswer)
        val b = ok("1/4")
        assertEquals("0.25", b.alternateAnswer)
    }

    @Test
    fun `decimal setting shows decimals first and keeps the exact form one tap away`() {
        val calc = SmartCalculator(preferDecimal = true)
        val half = (calc.analyze("1/2") as CalcResult.Ok).analysis
        assertEquals("0.5", half.answer)
        assertEquals("1/2", half.alternateAnswer)
        assertEquals(listOf(LensId.STEPS, LensId.FRACTION), half.lenses)
        val third = (calc.analyze("1/3") as CalcResult.Ok).analysis
        assertEquals("≈ 0.333333333333", third.answer)
        assertEquals("1/3", third.alternateAnswer)
        assertEquals("0.5", calc.preview("1/2"))
        // Whole numbers have no decimal form to switch to.
        val whole = (calc.analyze("6/3") as CalcResult.Ok).analysis
        assertEquals("2", whole.answer)
        assertEquals(null, whole.alternateAnswer)
    }

    @Test
    fun `decimal setting applies to equations and systems`() {
        val calc = SmartCalculator(preferDecimal = true)
        val linear = (calc.analyze("3x = 2") as CalcResult.Ok).analysis
        assertEquals("x ≈ 0.666666666667", linear.answer)
        assertEquals("x = 2/3", linear.alternateAnswer)
        val quadratic = (calc.analyze("x^2 = 2") as CalcResult.Ok).analysis
        assertTrue(quadratic.answer.contains("≈ 1.41421356237"), quadratic.answer)
        assertTrue(quadratic.alternateAnswer!!.contains("√2"), quadratic.alternateAnswer)
        val system = (calc.analyze("x + y = 1; x - y = 0") as CalcResult.Ok).analysis
        assertEquals("x = 0.5, y = 0.5", system.answer)
        assertEquals("x = 1/2, y = 1/2", system.alternateAnswer)
    }

    @Test
    fun `trig at well-known angles is exact in degrees`() {
        assertEquals("1/2", ok("sin(30)").answer)
        assertEquals("0", ok("cos(90)").answer)
        assertEquals("1", ok("tan(45)").answer)
        assertEquals("0", ok("sin(180)").answer)
        assertEquals("30", ok("asin(0.5)").answer)
        assertTrue(error("tan(90)").contains("tan"))
    }

    @Test
    fun `trig in radians`() {
        assertEquals("0", ok("sin(pi)", AngleUnit.RADIANS).answer)
        assertEquals("≈ −1", ok("cos(π)", AngleUnit.RADIANS).answer)
        assertEquals("≈ 1.41421356237", ok("sqrt(2)").answer)
    }

    @Test
    fun `implicit multiplication and function shorthand`() {
        assertEquals("≈ 6.28318530718", ok("2pi").answer)
        assertEquals("1/2", ok("sin 30").answer)
        assertEquals("≈ 1.41421356237", ok("√2").answer)
    }

    @Test
    fun `ans refers to the previous answer`() {
        assertEquals("15", ok("ans × 3", ans = Value.of(5)).answer)
        assertTrue(error("ans + 1").contains("previous answer"))
    }

    @Test
    fun `large and small results use scientific notation`() {
        assertEquals("1 × 10^70", ok("10^70").answer)
        assertEquals("≈ 1.23456789012 × 10^12", ok("1234567890123.4").answer)
        assertEquals("1.23 × 10^−7", ok("0.000000123").answer)
    }

    @Test
    fun `integers get number lenses`() {
        val a = ok("360")
        assertEquals(InputKind.INTEGER, a.kind)
        assertEquals(listOf(LensId.PRIME_FACTORS, LensId.BASES, LensId.DIVISORS), a.lenses)
        val calc = SmartCalculator()
        val factors = calc.lens(a, LensId.PRIME_FACTORS) as LensContent.Facts
        assertEquals("2^3 × 3^2 × 5", factors.rows[0].second)
        val bases = calc.lens(a, LensId.BASES) as LensContent.Facts
        assertEquals("Binary" to "1 0110 1000", bases.rows[0])
        assertEquals("Hexadecimal" to "168", bases.rows[2])
        val divisors = calc.lens(a, LensId.DIVISORS) as LensContent.Facts
        assertEquals("24", divisors.rows[0].second)
    }

    @Test
    fun `primes are recognised`() {
        val a = ok("97")
        val f = SmartCalculator().lens(a, LensId.PRIME_FACTORS) as LensContent.Facts
        assertEquals("97 is a prime number", f.rows[1].second)
    }

    @Test
    fun `fractions get steps decimal and mixed number lenses`() {
        val a = ok("3/4 + 1/2")
        assertEquals(InputKind.FRACTION, a.kind)
        assertEquals("5/4", a.answer)
        assertEquals(listOf(LensId.STEPS, LensId.DECIMAL, LensId.MIXED), a.lenses)
        val mixed = SmartCalculator().lens(a, LensId.MIXED) as LensContent.Facts
        assertEquals("1 1/4", mixed.rows[0].second)
    }

    @Test
    fun `unknown variables are reported`() {
        assertTrue(error("2b + 1").contains("Unknown variable b"))
    }

    @Test
    fun `preview stays quiet for incomplete input`() {
        val calc = SmartCalculator()
        assertEquals(null, calc.preview("2 +"))
        assertEquals(null, calc.preview("42"))
        assertEquals("5", calc.preview("2 + 3"))
        assertEquals("x = 4", calc.preview("2x + 3 = 11"))
    }
}

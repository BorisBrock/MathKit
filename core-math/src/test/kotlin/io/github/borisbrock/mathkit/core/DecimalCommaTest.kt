package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals

class DecimalCommaTest {

    private fun analyze(input: String) = (SmartCalculator().analyze(input) as CalcResult.Ok).analysis

    @Test
    fun germanResultsUseADecimalComma() {
        assertEquals("0.5", I18n.with(Language.EN) { analyze("1/2").alternateAnswer })
        assertEquals("0,5", I18n.with(Language.DE) { analyze("1/2").alternateAnswer })
        assertEquals("2,5 × 10^−7", I18n.with(Language.DE) { NumberFormat.decimal(2.5e-7) })
        assertEquals("1609,344", I18n.with(Language.DE) { NumberFormat.decimal(Value.Exact(Rational.parseDecimal("1609.344"))) })
        assertEquals("3,16228", I18n.with(Language.DE) { geo(Math.sqrt(10.0)) })
    }

    @Test
    fun theParserReadsADecimalComma() {
        assertEquals("1.75", I18n.with(Language.EN) { analyze("1,5 + 0,25").alternateAnswer ?: analyze("1,5 + 0,25").answer })
        assertEquals("x = 0.8", I18n.with(Language.EN) { analyze("2,5x = 2").alternateAnswer })
    }

    @Test
    fun germanListsUseASemicolon() {
        val a = I18n.with(Language.DE) { analyze("x^2 = 2,25") }
        assertEquals("x₁ = −3/2; x₂ = 3/2", a.answer)
    }

    @Test
    fun typedDecimalsAreShownWithAComma() {
        assertEquals("0,5x", I18n.with(Language.DE) { Printer.print(Parser.parseExpression("0.5x")) })
    }
}

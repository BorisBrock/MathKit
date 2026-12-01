package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals

class I18nTest {

    private fun error(input: String) = (SmartCalculator().analyze(input) as CalcResult.Error).message

    @Test
    fun errorsFollowTheLanguage() {
        assertEquals("Division by zero", I18n.with(Language.EN) { error("1/0") })
        assertEquals("Division durch null", I18n.with(Language.DE) { error("1/0") })
    }

    @Test
    fun stepsFollowTheLanguage() {
        val a = (SmartCalculator().analyze("2x + 3 = 7") as CalcResult.Ok).analysis
        val steps = I18n.with(Language.DE) { SmartCalculator().lens(a, LensId.SOLVE_STEPS) as LensContent.Steps }
        assertEquals("Ausgangsgleichung", steps.steps.first().explanation)
        assertEquals("Auf beiden Seiten 3 subtrahieren", steps.steps[1].explanation)
    }

    @Test
    fun answersFollowTheLanguage() {
        val a = I18n.with(Language.DE) { (SmartCalculator().analyze("x = x + 1") as CalcResult.Ok).analysis }
        assertEquals("Keine Lösung", a.answer)
    }

    @Test
    fun languageIsRestoredAfterUse() {
        I18n.with(Language.DE) { }
        assertEquals(Language.EN, I18n.language)
    }
}

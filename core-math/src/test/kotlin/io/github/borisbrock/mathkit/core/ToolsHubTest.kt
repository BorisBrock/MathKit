package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ToolsHubTest {

    private val entries = listOf(
        SearchEntry("gcd", listOf("GCD and LCM", "ggT und kgV"), listOf("greatest common divisor", "größter gemeinsamer Teiler", "kürzen")),
        SearchEntry("primes", listOf("Prime factors", "Primfaktoren"), listOf("factorise", "zerlegen")),
        SearchEntry("quad", listOf("Quadratic equations", "Quadratische Gleichungen"), listOf("pq-Formel", "abc formula", "Mitternachtsformel")),
    )

    private fun search(q: String) = ToolSearch.search(entries, q)

    @Test
    fun synonymsInBothLanguagesFindTheTool() {
        assertEquals("gcd", search("ggT").first())
        assertEquals("gcd", search("GCD").first())
        assertEquals("gcd", search("größter gemeinsamer").first())
    }

    @Test
    fun umlautsCanBeTypedWithoutTheKeys() {
        assertEquals(listOf("gcd"), search("kuerzen"))
        assertEquals(listOf("gcd"), search("kurzen"))
        assertEquals(listOf("gcd"), search("groesster"))
    }

    @Test
    fun wordBeginningsAndTyposMatch() {
        assertEquals("quad", search("quad").first())
        assertEquals("quad", search("pq").first())
        assertEquals("quad", search("mitternachtsformle").first())
        assertEquals("primes", search("prmie").first())
    }

    @Test
    fun emptyQueryListsEverythingAndNonsenseNothing() {
        assertEquals(3, search("  ").size)
        assertTrue(search("zzzz").isEmpty())
    }

    @Test
    fun gcdAndLcmWithEuclidSteps() {
        val r = NumberTools.gcdLcm("12, 18")
        assertEquals(listOf("GCD" to "6", "LCM" to "36"), r.answers)
        assertEquals("18 = 1 × 12 + 6", r.steps[0].math)
        assertEquals("12 = 2 × 6 + 0", r.steps[1].math)
    }

    @Test
    fun gcdOfSeveralNumbersInGerman() {
        val r = I18n.with(Language.DE) { NumberTools.gcdLcm("12 18 30") }
        assertEquals(listOf("ggT" to "6", "kgV" to "180"), r.answers)
    }

    @Test
    fun gcdWithZero() {
        assertEquals("5", NumberTools.gcdLcm("0, 5").answers[0].second)
        assertEquals("0", NumberTools.gcdLcm("0, 5").answers[1].second)
    }

    @Test
    fun primeFactorsWithSteps() {
        val r = NumberTools.primeFactors("360")
        assertEquals("2^3 × 3^2 × 5", r.answers[0].second)
        assertEquals("360 ÷ 2 = 180", r.steps[0].math)
        assertEquals("24", r.answers.last().second)
        assertEquals("97 is a prime number", NumberTools.primeFactors("97").answers[1].second)
    }

    @Test
    fun badInputExplainsItself() {
        assertFailsWith<MathError> { NumberTools.gcdLcm("12") }
        assertFailsWith<MathError> { NumberTools.gcdLcm("1.5, 3") }
        assertFailsWith<MathError> { NumberTools.primeFactors("1") }
    }
}

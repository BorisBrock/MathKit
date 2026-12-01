package io.github.borisbrock.mathkit.core

import java.math.BigInteger
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RationalTest {

    @Test
    fun `normalises sign and lowest terms`() {
        assertEquals(Rational.of(1, 2), Rational.of(-2, -4))
        assertEquals("−3/4", NumberFormat.fraction(Rational.of(3, -4)))
    }

    @Test
    fun `arithmetic matches doubles on random inputs`() {
        val rnd = Random(42)
        repeat(2_000) {
            val a = Rational.of(rnd.nextLong(-1000, 1000), rnd.nextLong(1, 1000))
            val b = Rational.of(rnd.nextLong(-1000, 1000), rnd.nextLong(1, 1000))
            assertClose(a.toDouble() + b.toDouble(), (a + b).toDouble())
            assertClose(a.toDouble() - b.toDouble(), (a - b).toDouble())
            assertClose(a.toDouble() * b.toDouble(), (a * b).toDouble())
            if (!b.isZero) assertClose(a.toDouble() / b.toDouble(), (a / b).toDouble())
            // (a + b) - b == a, exactly
            assertEquals(a, a + b - b)
        }
    }

    @Test
    fun `parses decimals exactly`() {
        assertEquals(Rational.of(1, 10), Rational.parseDecimal("0.1"))
        assertEquals(Rational.of(1, 2), Rational.parseDecimal(".5"))
        assertEquals(Rational.of(123), Rational.parseDecimal("123"))
    }

    @Test
    fun `integer square roots`() {
        for (n in listOf(0L, 1L, 2L, 15L, 16L, 17L, 1_000_000L, 999_999_999_999L)) {
            val s = Value.isqrt(BigInteger.valueOf(n)).toLong()
            assertTrue(s * s <= n && (s + 1) * (s + 1) > n, "isqrt($n) = $s")
        }
    }

    private fun assertClose(expected: Double, actual: Double) {
        assertTrue(Math.abs(expected - actual) <= 1e-9 * maxOf(1.0, Math.abs(expected)), "$expected vs $actual")
    }
}

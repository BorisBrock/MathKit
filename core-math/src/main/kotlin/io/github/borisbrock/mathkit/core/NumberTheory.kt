package io.github.borisbrock.mathkit.core

import java.math.BigInteger

object NumberTheory {

    private const val TRIAL_LIMIT = 1_000_000L
    const val MAX_DIVISOR_INPUT = 1_000_000_000_000L

    /**
     * Prime factorisation as (prime, exponent) pairs, smallest prime first.
     * Returns null when the number is too large to factor quickly.
     */
    fun primeFactors(n: BigInteger): List<Pair<BigInteger, Int>>? {
        var m = n.abs()
        if (m < BigInteger.valueOf(2)) return emptyList()
        val out = mutableListOf<Pair<BigInteger, Int>>()
        var p = 2L
        while (p <= TRIAL_LIMIT) {
            val bp = BigInteger.valueOf(p)
            if (bp * bp > m) break
            var k = 0
            while ((m % bp).signum() == 0) {
                m /= bp; k++
            }
            if (k > 0) out += bp to k
            p += if (p == 2L) 1 else 2
        }
        if (m > BigInteger.ONE) {
            val sqrtBound = BigInteger.valueOf(TRIAL_LIMIT).pow(2)
            if (m > sqrtBound && !m.isProbablePrime(40)) return null
            out += m to 1
        }
        return out
    }

    fun formatFactors(factors: List<Pair<BigInteger, Int>>): String =
        factors.joinToString(" × ") { (p, k) -> if (k == 1) "$p" else "$p^$k" }

    /** All positive divisors of n, or null when n is too large. */
    fun divisors(n: BigInteger): List<BigInteger>? {
        val m = n.abs()
        if (m.signum() == 0 || m > BigInteger.valueOf(MAX_DIVISOR_INPUT)) return null
        val factors = primeFactors(m) ?: return null
        var divs = listOf(BigInteger.ONE)
        for ((p, k) in factors) {
            divs = divs.flatMap { d -> (0..k).map { e -> d * p.pow(e) } }
        }
        return divs.sorted()
    }

    /** Binary, octal and hexadecimal forms, with a sign for negatives. */
    fun bases(n: BigInteger): List<Pair<String, String>> {
        val sign = if (n.signum() < 0) "−" else ""
        val m = n.abs()
        return listOf(
            tr("Binary", "Binär") to sign + m.toString(2).chunkedFromRight(4),
            tr("Octal", "Oktal") to sign + m.toString(8),
            tr("Hexadecimal", "Hexadezimal") to sign + m.toString(16).uppercase(),
        )
    }

    private fun String.chunkedFromRight(size: Int): String =
        reversed().chunked(size).joinToString(" ").reversed()
}

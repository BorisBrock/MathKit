package io.github.borisbrock.mathkit.core

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/** Which probability is asked for: P(X = k), P(X ≤ k), ... or P(a ≤ X ≤ b). */
enum class BinomialQuery(val symbol: String) {
    EQUAL("="), AT_MOST("≤"), LESS("<"), AT_LEAST("≥"), MORE(">"), BETWEEN("a ≤ X ≤ b");

    val needsTwo: Boolean get() = this == BETWEEN
}

/** A computed binomial probability, with the distribution for the bar chart. */
data class BinomialResult(
    val tool: ToolResult,
    /** P(X = k) for every k from 0 to n. */
    val pmf: DoubleArray,
    /** The values of k that make up the asked probability (empty if none). */
    val selected: IntRange,
    /** The k values worth showing in a chart or table (the rest round to 0). */
    val visible: IntRange,
)

/**
 * Binomial distribution B(n; p) the way it is taught for the Abitur:
 * Bernoulli formula, cumulative probabilities, the complement for "at
 * least", expected value and standard deviation, and the cumulative table.
 */
object Binomial {

    const val MAX_N = 10_000
    private const val MAX_TABLE_ROWS = 200

    /** P(X = k) for k = 0..n, computed with logarithms so large n do not overflow. */
    fun pmf(n: Int, p: Double): DoubleArray {
        val out = DoubleArray(n + 1)
        if (p <= 0.0) { out[0] = 1.0; return out }
        if (p >= 1.0) { out[n] = 1.0; return out }
        val lnFact = DoubleArray(n + 1)
        for (i in 1..n) lnFact[i] = lnFact[i - 1] + ln(i.toDouble())
        val lp = ln(p)
        val lq = ln(1 - p)
        for (k in 0..n) out[k] = exp(lnFact[n] - lnFact[k] - lnFact[n - k] + k * lp + (n - k) * lq)
        return out
    }

    /** P(X ≤ k); 0 for k < 0 and 1 for k ≥ n. */
    fun cdf(pmf: DoubleArray, k: Int): Double {
        if (k < 0) return 0.0
        var s = 0.0
        for (i in 0..minOf(k, pmf.size - 1)) s += pmf[i]
        return s.coerceAtMost(1.0)
    }

    /** Probabilities with four decimals, as in the tables: "0,2668". */
    fun prob(d: Double): String = localizeDecimals(BigDecimal(d.coerceIn(0.0, 1.0)).setScale(4, RoundingMode.HALF_EVEN).toPlainString())

    private fun percent(d: Double) = localizeDecimals(BigDecimal(d.coerceIn(0.0, 1.0) * 100).setScale(2, RoundingMode.HALF_EVEN).toPlainString()) + " %"

    private fun readN(text: String): Int? {
        val v = ToolNumbers.read(text, "n") ?: return null
        val d = v.toDouble()
        if (d != Math.floor(d) || d < 1) throw MathError(tr("n must be a whole number from 1", "n muss eine ganze Zahl ab 1 sein"))
        if (d > MAX_N) throw MathError(tr("n up to $MAX_N", "n höchstens $MAX_N"))
        return d.toInt()
    }

    /** p as a fraction, a decimal or a percentage ("1/6", "0,3", "30 %"). */
    private fun readP(text: String): Double? {
        val v = ToolNumbers.read(text, "p") ?: return null
        var d = v.toDouble()
        if (text.trim().endsWith("%")) d /= 100
        if (d < 0 || d > 1) throw MathError(tr("p is a probability between 0 and 1", "p ist eine Wahrscheinlichkeit zwischen 0 und 1"))
        return d
    }

    private fun readK(text: String, name: String): Int? {
        val v = ToolNumbers.read(text, name) ?: return null
        val d = v.toDouble()
        if (d != Math.floor(d)) throw MathError(tr("$name must be a whole number", "$name muss eine ganze Zahl sein"))
        return d.toInt()
    }

    fun compute(nText: String, pText: String, query: BinomialQuery, kText: String, k2Text: String): BinomialResult? {
        val n = readN(nText) ?: return null
        val p = readP(pText) ?: return null
        val k = readK(kText, if (query.needsTwo) "a" else "k") ?: return null
        val b = if (query.needsTwo) readK(k2Text, "b") ?: return null else k
        if (query.needsTwo && b < k) throw MathError(tr("a must not be greater than b", "a darf nicht größer als b sein"))

        val f = pmf(n, p)
        val pText2 = geo(p)
        val sep = tr(", ", "; ")
        val steps = mutableListOf(
            Step(tr("Binomial distribution with n = $n and p = $pText2", "Binomialverteilung mit n = $n und p = $pText2"), "X ~ B($n$sep$pText2)"),
        )
        fun le(x: Int) = "P(X ≤ $x)"
        val label: String
        val value: Double
        val selected: IntRange
        when (query) {
            BinomialQuery.EQUAL -> {
                label = "P(X = $k)"
                value = if (k in 0..n) f[k] else 0.0
                selected = k..k
                if (k in 0..n) {
                    val c = choose(n, k)
                    steps += Step(
                        tr("Bernoulli formula: P(X = k) = C(n, k) · p^k · (1 − p)^(n − k)", "Bernoulli-Formel: P(X = k) = (n über k) · p^k · (1 − p)^(n − k)"),
                        "$label = ${tr("C($n, $k)", "($n über $k)")} · $pText2^$k · ${geo(1 - p)}^${n - k} = $c · ${small(Math.pow(p, k.toDouble()))} · ${small(Math.pow(1 - p, (n - k).toDouble()))} ≈ ${prob(value)}",
                    )
                }
            }
            BinomialQuery.AT_MOST -> {
                label = le(k); value = cdf(f, k); selected = 0..k
                steps += cumulativeStep(label, k, value)
            }
            BinomialQuery.LESS -> {
                label = "P(X < $k)"; value = cdf(f, k - 1); selected = 0..(k - 1)
                steps += Step(tr("Less than $k means at most ${k - 1}", "Weniger als $k heißt höchstens ${k - 1}"), "$label = ${le(k - 1)}")
                steps += cumulativeStep(le(k - 1), k - 1, value)
            }
            BinomialQuery.AT_LEAST -> {
                label = "P(X ≥ $k)"; val below = cdf(f, k - 1); value = 1 - below; selected = k..n
                steps += Step(
                    tr("Complement: at least $k is 1 minus at most ${k - 1}", "Gegenereignis: mindestens $k ist 1 minus höchstens ${k - 1}"),
                    "$label = 1 − ${le(k - 1)} = 1 − ${prob(below)} ≈ ${prob(value)}",
                )
            }
            BinomialQuery.MORE -> {
                label = "P(X > $k)"; val below = cdf(f, k); value = 1 - below; selected = (k + 1)..n
                steps += Step(
                    tr("Complement: more than $k is 1 minus at most $k", "Gegenereignis: mehr als $k ist 1 minus höchstens $k"),
                    "$label = 1 − ${le(k)} = 1 − ${prob(below)} ≈ ${prob(value)}",
                )
            }
            BinomialQuery.BETWEEN -> {
                label = "P($k ≤ X ≤ $b)"; val upper = cdf(f, b); val lower = cdf(f, k - 1); value = upper - lower; selected = k..b
                steps += Step(
                    tr("Difference of two cumulative probabilities", "Differenz zweier kumulierter Wahrscheinlichkeiten"),
                    "$label = ${le(b)} − ${le(k - 1)} = ${prob(upper)} − ${prob(lower)} ≈ ${prob(value)}",
                )
            }
        }
        val mu = n * p
        val sigma = sqrt(n * p * (1 - p))
        steps += Step(tr("Expected value μ = n · p", "Erwartungswert: μ = n · p"), "μ = $n · $pText2 = ${geo(mu)}")
        steps += Step(tr("Standard deviation σ = √(n · p · (1 − p))", "Standardabweichung: σ = √(n · p · (1 − p))"), "σ = √($n · $pText2 · ${geo(1 - p)}) ≈ ${geo(sigma)}")

        val visible = visibleRange(f)
        val rows = visible.take(MAX_TABLE_ROWS).map { i -> listOf(i.toString(), prob(f[i]), prob(cdf(f, i))) }
        val table = ToolTable(
            tr("Distribution table", "Verteilungstabelle"),
            listOf("k", "P(X = k)", "P(X ≤ k)"),
            rows,
        )
        val answers = listOf(
            label to prob(value),
            tr("In percent", "In Prozent") to "≈ ${percent(value)}",
            tr("Expected value and standard deviation", "Erwartungswert und Standardabweichung") to "μ = ${geo(mu)}${sep}σ ≈ ${geo(sigma)}",
        )
        val clipped = selected.first.coerceAtLeast(0)..selected.last.coerceAtMost(n)
        return BinomialResult(ToolResult(answers, steps, prob(value).replace(',', '.'), table), f, clipped, visible)
    }

    private fun cumulativeStep(label: String, k: Int, value: Double): Step {
        val math = if (k < 0) "$label = 0" else if (k <= 3) {
            "$label = " + (0..k).joinToString(" + ") { "P(X = $it)" } + " ≈ ${prob(value)}"
        } else {
            "$label = P(X = 0) + … + P(X = $k) ≈ ${prob(value)}"
        }
        return Step(tr("Cumulative probability: add up from 0 to $k", "Kumulierte Wahrscheinlichkeit: von 0 bis $k aufsummieren"), math)
    }

    /** The k whose probability shows in four decimals, so the table and chart skip the long tails of zeros. */
    private fun visibleRange(f: DoubleArray): IntRange {
        val shown = f.indices.filter { f[it] >= 0.00005 }
        if (shown.isEmpty()) return 0..0
        return shown.first()..shown.last()
    }

    /** Short form for factors that can be tiny: 6 significant digits, powers of ten below 0.0001. */
    private fun small(d: Double): String {
        if (d == 0.0 || d >= 1e-4) return geo(d)
        val e = Math.floor(Math.log10(d)).toInt()
        return "${geo(d / Math.pow(10.0, e.toDouble()))} × 10^${e.toString().replace('-', '−')}"
    }

    private fun choose(n: Int, k: Int): String {
        var c = BigInteger.ONE
        val kk = minOf(k, n - k)
        for (i in 1..kk) c = c * BigInteger.valueOf((n - kk + i).toLong()) / BigInteger.valueOf(i.toLong())
        val s = c.toString()
        return if (s.length <= 15) s else geo(c.toDouble())
    }
}

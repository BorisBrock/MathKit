package io.github.borisbrock.mathkit.core

import java.math.BigInteger

/**
 * A computed number. Results stay [Exact] for as long as the arithmetic allows
 * (so 0.1 + 0.2 is exactly 3/10), and fall back to [Approx] for irrational
 * operations such as sin or ln.
 */
sealed interface Value {
    fun toDouble(): Double

    data class Exact(val r: Rational) : Value {
        override fun toDouble() = r.toDouble()
    }

    data class Approx(val d: Double) : Value {
        override fun toDouble() = d
    }

    val isZero: Boolean
        get() = when (this) {
            is Exact -> r.isZero
            is Approx -> d == 0.0
        }

    operator fun plus(o: Value): Value =
        if (this is Exact && o is Exact) Exact(r + o.r) else approx(toDouble() + o.toDouble())

    operator fun minus(o: Value): Value =
        if (this is Exact && o is Exact) Exact(r - o.r) else approx(toDouble() - o.toDouble())

    operator fun times(o: Value): Value =
        if (this is Exact && o is Exact) Exact(r * o.r) else approx(toDouble() * o.toDouble())

    operator fun div(o: Value): Value {
        if (o.isZero) throw MathError(divisionByZero())
        return if (this is Exact && o is Exact) Exact(r / o.r) else approx(toDouble() / o.toDouble())
    }

    operator fun unaryMinus(): Value = when (this) {
        is Exact -> Exact(-r)
        is Approx -> Approx(-d)
    }

    fun pow(o: Value): Value {
        if (this is Exact && o is Exact) exactPow(r, o.r)?.let { return Exact(it) }
        if (isZero && o.toDouble() < 0) throw MathError(divisionByZero())
        return approx(Math.pow(toDouble(), o.toDouble()))
    }

    companion object {
        fun of(n: Long) = Exact(Rational.of(n))

        /** Wraps a double, turning NaN and infinity into user-facing errors. */
        fun approx(d: Double): Value {
            if (d.isNaN()) throw MathError(tr("Not defined for this input", "Für diese Eingabe nicht definiert"))
            if (d.isInfinite()) throw MathError(tr("Result is too large", "Das Ergebnis ist zu groß"))
            return Approx(if (d == -0.0) 0.0 else d)
        }

        private const val MAX_EXACT_EXPONENT = 4096

        /** Exact power where possible: integer exponents, and roots of perfect powers. */
        internal fun exactPow(base: Rational, exp: Rational): Rational? {
            if (exp.isInteger) {
                val e = exp.num
                if (e.abs() > BigInteger.valueOf(MAX_EXACT_EXPONENT.toLong())) return null
                if (base.isZero && e.signum() < 0) throw MathError(divisionByZero())
                return base.pow(e.toInt())
            }
            if (exp.den > BigInteger.valueOf(64) || exp.num.abs() > BigInteger.valueOf(MAX_EXACT_EXPONENT.toLong())) return null
            val q = exp.den.toInt()
            val root = exactRoot(base, q) ?: return null
            return root.pow(exp.num.toInt())
        }

        /** The exact q-th root of [r], or null when it is not rational (or not real). */
        internal fun exactRoot(r: Rational, q: Int): Rational? {
            if (r.signum < 0) {
                if (q % 2 == 0) return null
                return exactRoot(-r, q)?.let { -it }
            }
            val n = intRoot(r.num, q) ?: return null
            val d = intRoot(r.den, q) ?: return null
            return Rational.of(n, d)
        }

        /** Integer square root (floor). BigInteger.sqrt() needs Android API 33, so this is portable. */
        internal fun isqrt(n: BigInteger): BigInteger {
            if (n.signum() == 0) return n
            var x = BigInteger.ONE.shiftLeft((n.bitLength() + 1) / 2)
            while (true) {
                val y = (x + n / x).shiftRight(1)
                if (y >= x) return x
                x = y
            }
        }

        private fun intRoot(n: BigInteger, q: Int): BigInteger? {
            if (n.signum() == 0) return n
            if (q == 2) {
                val s = isqrt(n)
                return if (s * s == n) s else null
            }
            // Round a double estimate, then verify exactly. Huge roots fall back to approximation.
            if (n.bitLength() > 1000) return null
            val rough = Math.pow(n.toDouble(), 1.0 / q)
            if (rough > 1e15) return null
            val estimate = Math.round(rough)
            for (candidate in (estimate - 1)..(estimate + 1)) {
                if (candidate < 0) continue
                val c = BigInteger.valueOf(candidate)
                if (c.pow(q) == n) return c
            }
            return null
        }
    }
}

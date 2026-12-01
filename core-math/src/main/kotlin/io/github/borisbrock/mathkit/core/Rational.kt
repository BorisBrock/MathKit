package io.github.borisbrock.mathkit.core

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext

/**
 * An exact rational number with arbitrary precision. Always stored in lowest
 * terms with a positive denominator, so structural equality is value equality.
 */
class Rational private constructor(val num: BigInteger, val den: BigInteger) : Comparable<Rational> {

    val isInteger: Boolean get() = den == BigInteger.ONE
    val isZero: Boolean get() = num.signum() == 0
    val signum: Int get() = num.signum()

    operator fun plus(o: Rational) = of(num * o.den + o.num * den, den * o.den)
    operator fun minus(o: Rational) = of(num * o.den - o.num * den, den * o.den)
    operator fun times(o: Rational) = of(num * o.num, den * o.den)
    operator fun div(o: Rational): Rational {
        if (o.isZero) throw MathError("Division by zero")
        return of(num * o.den, den * o.num)
    }
    operator fun unaryMinus() = Rational(num.negate(), den)

    fun abs() = if (signum < 0) -this else this
    fun reciprocal() = ONE / this

    /** Integer power. Negative exponents use the reciprocal. */
    fun pow(exp: Int): Rational {
        if (exp == 0) return ONE
        if (exp < 0) return reciprocal().pow(-exp)
        return of(num.pow(exp), den.pow(exp))
    }

    fun toDouble(): Double =
        if (num.bitLength() < 53 && den.bitLength() < 53) num.toDouble() / den.toDouble()
        else BigDecimal(num).divide(BigDecimal(den), MathContext.DECIMAL64).toDouble()

    fun toBigDecimal(mc: MathContext): BigDecimal = BigDecimal(num).divide(BigDecimal(den), mc)

    /** True when the decimal expansion ends (the denominator only has the prime factors 2 and 5). */
    val hasTerminatingDecimal: Boolean
        get() {
            var d = den
            while (!d.testBit(0)) d = d.shiftRight(1)
            while ((d % FIVE).signum() == 0) d /= FIVE
            return d == BigInteger.ONE
        }

    override fun compareTo(other: Rational): Int = (num * other.den).compareTo(other.num * den)
    override fun equals(other: Any?) = other is Rational && num == other.num && den == other.den
    override fun hashCode() = 31 * num.hashCode() + den.hashCode()
    override fun toString() = if (isInteger) num.toString() else "$num/$den"

    companion object {
        private val FIVE: BigInteger = BigInteger.valueOf(5)
        val ZERO = Rational(BigInteger.ZERO, BigInteger.ONE)
        val ONE = Rational(BigInteger.ONE, BigInteger.ONE)

        fun of(n: BigInteger, d: BigInteger = BigInteger.ONE): Rational {
            if (d.signum() == 0) throw MathError("Division by zero")
            val g = n.gcd(d)
            var nn = n / g
            var dd = d / g
            if (dd.signum() < 0) {
                nn = nn.negate(); dd = dd.negate()
            }
            return Rational(nn, dd)
        }

        fun of(n: Long, d: Long = 1): Rational = of(BigInteger.valueOf(n), BigInteger.valueOf(d))

        /** Parses a plain decimal literal such as "12", "0.25" or ".5" exactly. */
        fun parseDecimal(text: String): Rational {
            val bd = BigDecimal(if (text.startsWith(".")) "0$text" else text)
            return if (bd.scale() <= 0) of(bd.toBigIntegerExact())
            else of(bd.unscaledValue(), BigInteger.TEN.pow(bd.scale()))
        }
    }
}

/** A user-facing math error. The message is shown on the result card. */
class MathError(message: String) : Exception(message)

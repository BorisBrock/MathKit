package io.github.borisbrock.mathkit.core

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/**
 * Formats numbers for display. Uses plain ASCII digits and a unicode minus sign,
 * and a decimal comma in German (see [localizeDecimals]).
 */
object NumberFormat {

    const val SIGNIFICANT_DIGITS = 12
    private const val MAX_PLAIN_INTEGER_DIGITS = 60

    /** Digits shown in decimal results, set from the app's settings (4 to 12). */
    @Volatile
    var significantDigits: Int = SIGNIFICANT_DIGITS
        set(value) {
            field = value.coerceIn(4, SIGNIFICANT_DIGITS)
        }

    private val MC: MathContext get() = MathContext(significantDigits, RoundingMode.HALF_EVEN)

    /** Exact form for exact values ("7/12", "42"), decimal form otherwise. */
    fun exact(v: Value): String = when (v) {
        is Value.Exact -> fraction(v.r)
        is Value.Approx -> decimal(v.d)
    }

    fun fraction(r: Rational): String {
        if (r.isInteger) return integer(r.num)
        return minus(r.signum < 0) + r.num.abs() + "/" + r.den
    }

    fun integer(n: BigInteger): String {
        val digits = n.abs().toString()
        if (digits.length > MAX_PLAIN_INTEGER_DIGITS) return decimal(BigDecimal(n))
        return minus(n.signum() < 0) + digits
    }

    /** "1 1/4" for 5/4. Only meaningful for non-integers with |r| > 1. */
    fun mixed(r: Rational): String {
        val whole = r.num.abs() / r.den
        val rest = r.num.abs() % r.den
        if (whole.signum() == 0 || rest.signum() == 0) return fraction(r)
        return minus(r.signum < 0) + whole + " " + rest + "/" + r.den
    }

    /** Decimal form of any value, rounded to [significantDigits]. */
    fun decimal(v: Value): String = when (v) {
        is Value.Exact -> if (v.r.isInteger) integer(v.r.num) else decimal(v.r.toBigDecimal(MC))
        is Value.Approx -> decimal(v.d)
    }

    fun decimal(d: Double): String {
        if (d == 0.0) return "0"
        return decimal(BigDecimal(d))
    }

    private fun decimal(bd: BigDecimal): String {
        val rounded = bd.round(MC).stripTrailingZeros()
        if (rounded.signum() == 0) return "0"
        val exponent = rounded.precision() - rounded.scale() - 1
        if (exponent in -6 until SIGNIFICANT_DIGITS) {
            return localizeDecimals(rounded.toPlainString().replace("-", "−"))
        }
        val mantissa = rounded.movePointLeft(exponent).stripTrailingZeros().toPlainString().replace("-", "−")
        return localizeDecimals("$mantissa × 10^${exponent.toString().replace("-", "−")}")
    }

    /** True when the decimal form shown by [decimal] is not the full value. */
    fun isDecimalRounded(v: Value): Boolean = when (v) {
        is Value.Exact -> !v.r.hasTerminatingDecimal ||
            v.r.toBigDecimal(MathContext.UNLIMITED.takeIf { v.r.hasTerminatingDecimal } ?: MC).precision() > significantDigits
        is Value.Approx -> v.d != 0.0
    }

    private fun minus(negative: Boolean) = if (negative) "−" else ""
}

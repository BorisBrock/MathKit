package de.borisbrock.mathkit.core

import java.math.BigInteger
import kotlin.math.abs

enum class AngleUnit { DEGREES, RADIANS }

/**
 * Evaluates an [Expr] to a [Value]. Arithmetic stays exact where it can;
 * functions such as sin or ln produce approximations.
 *
 * @param variables values for named variables, for example `ans` or `x`.
 */
class Evaluator(
    private val angleUnit: AngleUnit = AngleUnit.DEGREES,
    private val variables: Map<String, Value> = emptyMap(),
) {

    /** The same evaluator with one more variable, for example x = 25 when checking a solution. */
    fun with(name: String, value: Value) = Evaluator(angleUnit, variables + (name to value))

    fun eval(e: Expr): Value = when (e) {
        is Expr.Num -> Value.Exact(e.value)
        is Expr.Const -> Value.Approx(if (e.name == "pi") Math.PI else Math.E)
        is Expr.Var -> variables[e.name] ?: throw MathError(
            if (e.name == "ans") tr("No previous answer yet", "Noch kein vorheriges Ergebnis") else tr("Unknown variable ${e.name}", "Unbekannte Variable ${e.name}")
        )
        is Expr.Neg -> -eval(e.arg)
        is Expr.Bin -> {
            val l = eval(e.left)
            val r = eval(e.right)
            when (e.op) {
                Op.ADD -> l + r
                Op.SUB -> l - r
                Op.MUL -> l * r
                Op.DIV -> l / r
                Op.POW -> power(l, r)
            }
        }
        is Expr.Call -> call(e.fn, eval(e.arg))
        is Expr.Factorial -> factorial(eval(e.arg))
        is Expr.Percent -> eval(e.arg) / Value.of(100)
    }

    private fun power(base: Value, exp: Value): Value {
        if (base.toDouble() < 0 && exp is Value.Approx) {
            throw MathError(tr("Powers of negative numbers need an exact exponent", "Potenzen negativer Zahlen brauchen einen exakten Exponenten"))
        }
        if (base is Value.Exact && exp is Value.Exact && base.r.signum < 0 && !exp.r.isInteger && exp.r.den.testBit(0).not()) {
            throw MathError(tr("Even roots of negative numbers are not real", "Gerade Wurzeln negativer Zahlen sind nicht reell"))
        }
        return base.pow(exp)
    }

    private fun call(fn: Fn, x: Value): Value = when (fn) {
        Fn.SIN -> trig(x) { Math.sin(it) }
        Fn.COS -> trig(x) { Math.cos(it) }
        Fn.TAN -> {
            if (angleUnit == AngleUnit.DEGREES && x is Value.Exact && isOddMultipleOf90(x.r)) {
                throw MathError(tr("tan is not defined here", "tan ist hier nicht definiert"))
            }
            trig(x) { Math.tan(it) }
        }
        Fn.ASIN -> inverseTrig(x) { Math.asin(it) }
        Fn.ACOS -> inverseTrig(x) { Math.acos(it) }
        Fn.ATAN -> inverseTrig(x) { Math.atan(it) }
        Fn.SQRT -> {
            if (x.toDouble() < 0) throw MathError(tr("Square roots of negative numbers are not real", "Wurzeln negativer Zahlen sind nicht reell"))
            if (x is Value.Exact) Value.exactRoot(x.r, 2)?.let { Value.Exact(it) } ?: Value.approx(Math.sqrt(x.d()))
            else Value.approx(Math.sqrt(x.d()))
        }
        Fn.CBRT -> if (x is Value.Exact) Value.exactRoot(x.r, 3)?.let { Value.Exact(it) } ?: Value.approx(Math.cbrt(x.d()))
        else Value.approx(Math.cbrt(x.d()))
        Fn.LN -> {
            positiveOnly(x, "ln")
            if (x is Value.Exact && x.r == Rational.ONE) Value.of(0) else Value.approx(Math.log(x.d()))
        }
        Fn.LOG -> {
            positiveOnly(x, "log")
            exactLog10(x) ?: Value.approx(Math.log10(x.d()))
        }
        Fn.EXP -> if (x.isZero) Value.of(1) else Value.approx(Math.exp(x.d()))
        Fn.ABS -> if (x.toDouble() < 0) -x else x
    }

    private fun Value.d() = toDouble()

    private fun positiveOnly(x: Value, name: String) {
        if (x.toDouble() <= 0) throw MathError(tr("$name is only defined for positive numbers", "$name ist nur für positive Zahlen definiert"))
    }

    private fun exactLog10(x: Value): Value? {
        if (x !is Value.Exact) return null
        val r = x.r
        val (n, sign) = if (r.isInteger) r.num to 1 else if (r.num == BigInteger.ONE) r.den to -1 else return null
        val s = n.toString()
        if (s[0] != '1' || s.drop(1).any { it != '0' }) return null
        return Value.of(sign * (s.length - 1).toLong())
    }

    /** Applies a trig function, giving exact results at the well-known angles in degree mode. */
    private fun trig(x: Value, f: (Double) -> Double): Value {
        if (angleUnit == AngleUnit.DEGREES && x is Value.Exact) {
            exactTrig(x.r, f)?.let { return it }
        }
        val radians = if (angleUnit == AngleUnit.DEGREES) Math.toRadians(x.toDouble()) else x.toDouble()
        return Value.approx(snap(f(radians)))
    }

    private fun inverseTrig(x: Value, f: (Double) -> Double): Value {
        val r = f(x.toDouble())
        if (r.isNaN()) throw MathError(tr("Input must be between −1 and 1", "Die Eingabe muss zwischen −1 und 1 liegen"))
        val out = if (angleUnit == AngleUnit.DEGREES) Math.toDegrees(r) else r
        // asin(0.5) in degrees should read exactly 30.
        val rounded = Math.rint(out)
        return if (angleUnit == AngleUnit.DEGREES && abs(out - rounded) < 1e-9) Value.of(rounded.toLong())
        else Value.approx(snap(out))
    }

    private fun isOddMultipleOf90(deg: Rational): Boolean {
        val q = deg / Rational.of(90)
        return q.isInteger && q.num.testBit(0)
    }

    private fun exactTrig(deg: Rational, f: (Double) -> Double): Value? {
        val q = deg / Rational.of(30)
        val q45 = deg / Rational.of(45)
        if (!q.isInteger && !q45.isInteger) return null
        val d = snap(f(Math.toRadians(deg.toDouble())))
        // Values at multiples of 30° and 45° that are rational: 0, ±1/2, ±1.
        for (candidate in listOf(0L to 1L, 1L to 2L, -1L to 2L, 1L to 1L, -1L to 1L)) {
            val r = Rational.of(candidate.first, candidate.second)
            if (abs(r.toDouble() - d) < 1e-12) return Value.Exact(r)
        }
        return null
    }

    private fun snap(d: Double): Double = if (abs(d) < 1e-14) 0.0 else d

    private fun factorial(x: Value): Value {
        if (x !is Value.Exact || !x.r.isInteger || x.r.signum < 0) {
            throw MathError(tr("Factorial needs a whole number ≥ 0", "Die Fakultät braucht eine ganze Zahl ≥ 0"))
        }
        if (x.r.num > BigInteger.valueOf(MAX_FACTORIAL)) throw MathError(tr("Number is too large for factorial", "Die Zahl ist zu groß für die Fakultät"))
        var acc = BigInteger.ONE
        for (i in 2..x.r.num.toInt()) acc *= BigInteger.valueOf(i.toLong())
        return Value.Exact(Rational.of(acc))
    }

    companion object {
        const val MAX_FACTORIAL = 3000L
    }
}

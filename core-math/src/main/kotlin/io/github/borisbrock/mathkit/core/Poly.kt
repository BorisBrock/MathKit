package io.github.borisbrock.mathkit.core

import java.math.BigInteger
import kotlin.math.abs
import kotlin.math.max

class NotPolynomialException : Exception()

/**
 * A polynomial in one variable with exact rational coefficients.
 * [c] holds the coefficient of x^i at index i, without trailing zeros.
 */
class Poly private constructor(val c: List<Rational>) {

    val degree: Int get() = c.size - 1
    val isZero: Boolean get() = c.isEmpty()
    val lead: Rational get() = c.lastOrNull() ?: Rational.ZERO
    operator fun get(i: Int): Rational = c.getOrElse(i) { Rational.ZERO }

    operator fun plus(o: Poly) = of((0..max(degree, o.degree)).map { this[it] + o[it] })
    operator fun minus(o: Poly) = of((0..max(degree, o.degree)).map { this[it] - o[it] })
    operator fun unaryMinus() = of(c.map { -it })
    fun scale(k: Rational) = of(c.map { it * k })

    operator fun times(o: Poly): Poly {
        if (isZero || o.isZero) return ZERO
        val out = MutableList(degree + o.degree + 1) { Rational.ZERO }
        for (i in c.indices) for (j in o.c.indices) out[i + j] = out[i + j] + c[i] * o.c[j]
        return of(out)
    }

    fun pow(n: Int): Poly {
        var result = ONE
        repeat(n) { result *= this }
        return result
    }

    /** Polynomial long division: this = q × d + r. */
    fun divRem(d: Poly): Pair<Poly, Poly> {
        if (d.isZero) throw MathError(divisionByZero())
        var r = this
        val q = MutableList(max(0, degree - d.degree + 1)) { Rational.ZERO }
        while (!r.isZero && r.degree >= d.degree) {
            val k = r.lead / d.lead
            val shift = r.degree - d.degree
            q[shift] = k
            r -= monomial(k, shift) * d
        }
        return of(q) to r
    }

    fun eval(x: Rational): Rational {
        var acc = Rational.ZERO
        for (i in c.indices.reversed()) acc = acc * x + c[i]
        return acc
    }

    fun eval(x: Double): Double {
        var acc = 0.0
        for (i in c.indices.reversed()) acc = acc * x + c[i].toDouble()
        return acc
    }

    fun derivative(): Poly = of((1..degree).map { c[it] * Rational.of(it.toLong()) })

    /** Standard form, highest power first: "x^3 − 2x + 1/2". */
    fun format(variable: String = "x"): String {
        if (isZero) return "0"
        val sb = StringBuilder()
        for (i in c.indices.reversed()) {
            val k = c[i]
            if (k.isZero) continue
            val negative = k.signum < 0
            val mag = k.abs()
            if (sb.isEmpty()) {
                if (negative) sb.append("−")
            } else {
                sb.append(if (negative) " − " else " + ")
            }
            val power = when (i) {
                0 -> ""
                1 -> variable
                else -> "$variable^$i"
            }
            when {
                i == 0 -> sb.append(NumberFormat.fraction(mag))
                mag == Rational.ONE -> sb.append(power)
                mag.isInteger -> sb.append(NumberFormat.fraction(mag)).append(power)
                else -> sb.append("(").append(NumberFormat.fraction(mag)).append(")").append(power)
            }
        }
        return sb.toString()
    }

    override fun equals(other: Any?) = other is Poly && c == other.c
    override fun hashCode() = c.hashCode()
    override fun toString() = format()

    companion object {
        const val MAX_DEGREE = 60

        val ZERO = Poly(emptyList())
        val ONE = constant(Rational.ONE)
        val X = Poly(listOf(Rational.ZERO, Rational.ONE))

        fun of(coeffs: List<Rational>): Poly {
            var n = coeffs.size
            while (n > 0 && coeffs[n - 1].isZero) n--
            if (n - 1 > MAX_DEGREE) throw MathError(tr("The degree is too high", "Der Grad ist zu hoch"))
            return Poly(coeffs.subList(0, n).toList())
        }

        fun constant(r: Rational) = of(listOf(r))
        fun monomial(k: Rational, power: Int) = of(List(power) { Rational.ZERO } + k)

        /** Coefficients from the highest power down, as written: ofDescending(1, −3, 2) is x^2 − 3x + 2. */
        fun ofDescending(vararg k: Long) = of(k.reversed().map { Rational.of(it) })
    }
}

/** Turns an expression into a [Poly], or throws [NotPolynomialException]. */
class Polynomializer(private val evaluator: Evaluator, private val variable: String = "x") {

    fun convert(e: Expr): Poly {
        if (!e.uses(variable)) {
            return when (val v = evaluator.eval(e)) {
                is Value.Exact -> Poly.constant(v.r)
                is Value.Approx -> throw NotPolynomialException()
            }
        }
        return when (e) {
            is Expr.Var -> Poly.X
            is Expr.Neg -> -convert(e.arg)
            is Expr.Bin -> when (e.op) {
                Op.ADD -> convert(e.left) + convert(e.right)
                Op.SUB -> convert(e.left) - convert(e.right)
                Op.MUL -> convert(e.left) * convert(e.right)
                Op.DIV -> {
                    if (e.right.uses(variable)) throw NotPolynomialException()
                    val d = evaluator.eval(e.right) as? Value.Exact ?: throw NotPolynomialException()
                    if (d.isZero) throw MathError(divisionByZero())
                    convert(e.left).scale(d.r.reciprocal())
                }
                Op.POW -> {
                    if (e.right.uses(variable)) throw NotPolynomialException()
                    val n = evaluator.eval(e.right) as? Value.Exact ?: throw NotPolynomialException()
                    if (!n.r.isInteger || n.r.signum < 0) throw NotPolynomialException()
                    if (n.r.num > BigInteger.valueOf(Poly.MAX_DEGREE.toLong())) throw MathError(tr("The degree is too high", "Der Grad ist zu hoch"))
                    convert(e.left).pow(n.r.num.toInt())
                }
            }
            is Expr.Percent -> convert(e.arg).scale(Rational.of(1, 100))
            else -> throw NotPolynomialException()
        }
    }
}

/** A product of factors: constant × f1^k1 × f2^k2 …, each factor with integer coefficients. */
data class Factorization(val constant: Rational, val factors: List<Pair<Poly, Int>>) {

    fun format(variable: String = "x"): String {
        if (factors.isEmpty()) return NumberFormat.fraction(constant)
        val single = factors.size == 1 && factors[0].second == 1
        val body = factors.joinToString("") { (f, k) ->
            val text = f.format(variable)
            // A lone factor needs no brackets: 2x, or x^2 + 1 on its own.
            val bare = (single && constant == Rational.ONE) || isMonomial(f)
            val base = if (bare) text else "($text)"
            if (k == 1) base else if (isMonomial(f) && f.degree == 1 && f.lead == Rational.ONE) "$variable^$k" else "$base^$k"
        }
        return when (constant) {
            Rational.ONE -> body
            -Rational.ONE -> "−" + body
            else -> {
                val k = NumberFormat.fraction(constant)
                if (constant.isInteger) k + body else "($k)$body"
            }
        }
    }

    private fun isMonomial(f: Poly) = f.c.count { !it.isZero } == 1
}

/** Factoring over the rational numbers, explained step by step. */
object PolyFactor {

    private val DIVISOR_LIMIT = BigInteger.valueOf(NumberTheory.MAX_DIVISOR_INPUT)

    data class Result(val factorization: Factorization, val steps: List<Step>, val irreducibleRest: Poly?)

    fun factor(p: Poly): Result {
        if (p.isZero) return Result(Factorization(Rational.ZERO, emptyList()), emptyList(), null)
        val steps = mutableListOf<Step>()
        val (content, primitive) = primitivePart(p)
        val factors = mutableListOf<Pair<Poly, Int>>()
        fun current(rest: Poly?) = Factorization(
            content,
            factors + listOfNotNull(rest?.takeIf { it.degree > 0 }?.let { it to 1 }),
        ).format()

        var q = primitive
        if (content != Rational.ONE && q.degree > 0) {
            steps += Step(tr("Factor out the common factor ${NumberFormat.fraction(content)}", "Den gemeinsamen Faktor ${NumberFormat.fraction(content)} ausklammern"), current(q))
        }
        // Powers of x.
        val k = q.c.indexOfFirst { !it.isZero }
        if (k > 0 && q.degree > k) {
            q = Poly.of(q.c.drop(k))
            factors += Poly.X to k
            val xk = if (k == 1) "x" else "x^$k"
            steps += Step(tr("Factor out $xk", "$xk ausklammern"), current(q))
        } else if (k > 0) {
            factors += Poly.X to k
            q = Poly.ONE
        }
        // Rational roots s/t give the factors (t·x − s).
        var lastRest: Poly? = null
        while (q.degree >= 2) {
            val root = rationalRoot(q) ?: break
            val linear = Poly.of(listOf(-Rational.of(root.num), Rational.of(root.den)))
            var mult = 0
            while (true) {
                val (quot, rem) = q.divRem(linear)
                if (!rem.isZero) break
                q = quot
                mult++
            }
            // Dividing a primitive integer polynomial by a primitive factor keeps integer coefficients (Gauss).
            q = primitivePart(q).second
            factors += linear to mult
            steps += Step(
                tr(
                    "x = ${NumberFormat.fraction(root)} makes it 0, so (${linear.format()}) is a factor. Divide by it",
                    "x = ${NumberFormat.fraction(root)} ergibt 0, also ist (${linear.format()}) ein Faktor. Dadurch teilen",
                ),
                current(q),
            )
        }
        if (q.degree == 1) {
            factors += q to 1
            q = Poly.ONE
        } else if (q.degree >= 2) {
            lastRest = q
            val note = if (q.degree == 2) {
                val d = q[1] * q[1] - Rational.of(4) * q[2] * q[0]
                if (d.signum < 0) tr("${q.format()} has no real roots, so it cannot be factored further", "${q.format()} hat keine reellen Nullstellen und lässt sich nicht weiter zerlegen")
                else tr("${q.format()} has no rational roots, so it stays as it is", "${q.format()} hat keine rationalen Nullstellen und bleibt so stehen")
            } else {
                tr("${q.format()} has no rational roots", "${q.format()} hat keine rationalen Nullstellen")
            }
            steps += Step(note, "")
        }
        val all = mergeFactors(factors + listOfNotNull(lastRest?.let { it to 1 }))
        return Result(Factorization(content, all), steps.filter { it.math.isNotEmpty() || it.explanation.isNotEmpty() }, lastRest)
    }

    private fun mergeFactors(list: List<Pair<Poly, Int>>): List<Pair<Poly, Int>> {
        val out = LinkedHashMap<Poly, Int>()
        for ((f, k) in list) out[f] = (out[f] ?: 0) + k
        return out.entries.map { it.key to it.value }
    }

    /** p = content × primitive, where primitive has coprime integer coefficients and a positive leading one. */
    fun primitivePart(p: Poly): Pair<Rational, Poly> {
        if (p.isZero) return Rational.ONE to p
        var lcm = BigInteger.ONE
        for (r in p.c) lcm = lcm / lcm.gcd(r.den) * r.den
        val ints = p.c.map { (it * Rational.of(lcm)).num }
        var g = BigInteger.ZERO
        for (n in ints) g = g.gcd(n)
        if (ints.last().signum() < 0) g = g.negate()
        val content = Rational.of(g, lcm)
        return content to Poly.of(ints.map { Rational.of(it / g) })
    }

    /** A rational root of an integer polynomial, found by trying ±(divisor of a0)/(divisor of an). */
    fun rationalRoot(q: Poly): Rational? {
        if (q[0].isZero) return Rational.ZERO
        val a0 = q[0].num.abs()
        val an = q.lead.num.abs()
        if (a0 > DIVISOR_LIMIT || an > DIVISOR_LIMIT) return null
        val ps = NumberTheory.divisors(a0) ?: return null
        val qs = NumberTheory.divisors(an) ?: return null
        val candidates = ps.flatMap { s -> qs.map { t -> Rational.of(s, t) } }.distinct().sortedBy { it }
        for (r in candidates) {
            for (cand in listOf(r, -r)) if (q.eval(cand).isZero) return cand
        }
        return null
    }
}

/** Numeric real roots of a polynomial: critical points split the line into monotonic pieces. */
object PolyRoots {

    fun realRoots(p: Poly): List<Double> {
        if (p.degree <= 0) return emptyList()
        if (p.degree == 1) return listOf(-p[0].toDouble() / p[1].toDouble())
        val bound = 1 + p.c.dropLast(1).maxOf { abs(it.toDouble() / p.lead.toDouble()) }
        val critical = realRoots(p.derivative()).filter { it > -bound && it < bound }
        val points = listOf(-bound) + critical + listOf(bound)
        val roots = mutableListOf<Double>()
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            val fa = p.eval(a)
            val fb = p.eval(b)
            when {
                abs(fa) < 1e-12 -> roots += a
                fa * fb < 0 -> roots += bisect(p, a, b)
            }
        }
        if (abs(p.eval(bound)) < 1e-12) roots += bound
        // Double roots touch the axis at a critical point; merge near-duplicates.
        return roots.sorted().fold(mutableListOf()) { acc, r ->
            if (acc.isEmpty() || abs(acc.last() - r) > 1e-9 * max(1.0, abs(r))) acc += r
            acc
        }
    }

    private fun bisect(p: Poly, a0: Double, b0: Double): Double {
        var a = a0
        var b = b0
        var fa = p.eval(a)
        repeat(200) {
            val m = (a + b) / 2
            val fm = p.eval(m)
            if (fm == 0.0 || m == a || m == b) return m
            if (fa * fm < 0) b = m else {
                a = m; fa = fm
            }
        }
        return (a + b) / 2
    }
}

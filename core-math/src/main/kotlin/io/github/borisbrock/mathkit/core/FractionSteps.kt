package io.github.borisbrock.mathkit.core

import java.math.BigInteger

/**
 * Step-by-step explanations for fraction arithmetic such as `3/4 + 1/6`.
 *
 * It works on whole-number fractions joined by + − × ÷ and parentheses. Each
 * round reduces the leftmost innermost operation and shows the whole
 * expression again, so the student can follow every line.
 */
object FractionSteps {

    private const val MAX_OPERATIONS = 12

    /** True when [e] is fraction arithmetic that [explain] can walk through. */
    fun canExplain(e: Expr): Boolean {
        if (!supported(e)) return false
        val ops = countOps(e)
        return hasDivision(e) && ops in 1..MAX_OPERATIONS
    }

    fun explain(e: Expr): List<Step> {
        require(canExplain(e))
        val steps = mutableListOf(Step(tr("Start with", "Ausgangsterm"), Printer.print(e)))
        var cur = e
        while (true) {
            val reduced = reduceOnce(cur) ?: break
            for ((why, next) in reduced) steps += Step(why, Printer.print(next))
            cur = reduced.last().second
        }
        // A single fraction that is not in lowest terms.
        val (n, d) = parts(cur)
        val g = n.gcd(d)
        if (g > BigInteger.ONE && d != BigInteger.ONE) {
            steps += Step(tr("Cancel by $g", "Mit $g kürzen"), Printer.print(frac(n / g, d / g)))
        }
        return steps
    }

    // A fraction as written, without reducing it: (numerator, denominator).
    private fun parts(e: Expr): Pair<BigInteger, BigInteger> = when (e) {
        is Expr.Num -> e.value.num to BigInteger.ONE
        is Expr.Neg -> parts(e.arg).let { (n, d) -> n.negate() to d }
        is Expr.Bin -> {
            val (n, _) = parts(e.left)
            val (d, _) = parts(e.right)
            if (d.signum() < 0) n.negate() to d.negate() else n to d
        }
        else -> error("not an atom")
    }

    private fun isInt(e: Expr): Boolean = e is Expr.Num || (e is Expr.Neg && isInt(e.arg))

    private fun isAtom(e: Expr): Boolean = when (e) {
        is Expr.Num -> true
        is Expr.Neg -> isAtom(e.arg)
        is Expr.Bin -> e.op == Op.DIV && isInt(e.left) && isInt(e.right)
        else -> false
    }

    private fun supported(e: Expr): Boolean = when (e) {
        is Expr.Num -> e.value.isInteger && !e.text.contains('.')
        is Expr.Neg -> supported(e.arg)
        is Expr.Bin -> e.op != Op.POW && supported(e.left) && supported(e.right)
        else -> false
    }

    private fun hasDivision(e: Expr): Boolean = when (e) {
        is Expr.Bin -> e.op == Op.DIV || hasDivision(e.left) || hasDivision(e.right)
        is Expr.Neg -> hasDivision(e.arg)
        else -> false
    }

    private fun countOps(e: Expr): Int = when (e) {
        is Expr.Bin -> 1 + countOps(e.left) + countOps(e.right)
        is Expr.Neg -> countOps(e.arg)
        else -> 0
    }

    /** Builds n/d as written (not reduced), or a whole number when d is 1. */
    private fun frac(n: BigInteger, d: BigInteger): Expr {
        val core: Expr = if (d == BigInteger.ONE) Expr.Num(Rational.of(n.abs()))
        else Expr.Bin(Op.DIV, Expr.Num(Rational.of(n.abs())), Expr.Num(Rational.of(d)))
        return if (n.signum() < 0) Expr.Neg(core) else core
    }

    private fun reduceOnce(e: Expr): List<Pair<String, Expr>>? {
        if (isAtom(e)) return null
        return when (e) {
            is Expr.Neg -> reduceOnce(e.arg)?.map { (why, x) -> why to Expr.Neg(x) }
            is Expr.Bin -> {
                reduceOnce(e.left)?.let { list -> return list.map { (why, x) -> why to e.copy(left = x) } }
                reduceOnce(e.right)?.let { list -> return list.map { (why, x) -> why to e.copy(right = x) } }
                combine(e)
            }
            else -> null
        }
    }

    /** Both sides of [e] are plain fractions: explain this one operation. */
    private fun combine(e: Expr.Bin): List<Pair<String, Expr>> {
        val (a, b) = parts(e.left)
        val (c, d) = parts(e.right)
        val out = mutableListOf<Pair<String, Expr>>()
        when (e.op) {
            Op.ADD, Op.SUB -> {
                val adding = e.op == Op.ADD
                if (b == BigInteger.ONE && d == BigInteger.ONE) {
                    val n = if (e.op == Op.ADD) a + c else a - c
                    out += (if (adding) tr("Add the whole numbers", "Die ganzen Zahlen addieren") else tr("Subtract the whole numbers", "Die ganzen Zahlen subtrahieren")) to frac(n, BigInteger.ONE)
                    return out
                }
                val lcd = b / b.gcd(d) * d
                val a2 = a * (lcd / b)
                val c2 = c * (lcd / d)
                if (b != d) {
                    out += tr("Rewrite both fractions with the common denominator $lcd", "Beide Brüche auf den Hauptnenner $lcd erweitern") to
                        Expr.Bin(e.op, frac(a2, lcd), frac(c2, lcd))
                }
                val n = if (e.op == Op.ADD) a2 + c2 else a2 - c2
                out += (if (adding) tr("Add the numerators and keep the denominator", "Zähler addieren, Nenner beibehalten") else tr("Subtract the numerators and keep the denominator", "Zähler subtrahieren, Nenner beibehalten")) to frac(n, lcd)
                cancel(n, lcd)?.let { out += it }
            }
            Op.MUL -> multiply(a, b, c, d, out)
            Op.DIV -> {
                if (c.signum() == 0) throw MathError(divisionByZero())
                val (rn, rd) = if (c.signum() < 0) d.negate() to c.negate() else d to c
                out += tr("Dividing is multiplying by the reciprocal", "Dividieren heißt mit dem Kehrwert multiplizieren") to
                    Expr.Bin(Op.MUL, frac(a, b), frac(rn, rd))
                multiply(a, b, rn, rd, out)
            }
            Op.POW -> error("unsupported")
        }
        return out
    }

    private fun multiply(a: BigInteger, b: BigInteger, c: BigInteger, d: BigInteger, out: MutableList<Pair<String, Expr>>) {
        val n = a * c
        val den = b * d
        val why = if (b == BigInteger.ONE && d == BigInteger.ONE) tr("Multiply", "Multiplizieren")
        else tr("Multiply the numerators and the denominators", "Zähler mal Zähler, Nenner mal Nenner")
        out += why to frac(n, den)
        cancel(n, den)?.let { out += it }
    }

    private fun cancel(n: BigInteger, d: BigInteger): Pair<String, Expr>? {
        if (d == BigInteger.ONE) return null
        val g = n.gcd(d)
        if (g == BigInteger.ONE) return null
        if (n.signum() == 0) return tr("The numerator is 0, so the result is 0", "Der Zähler ist 0, also ist das Ergebnis 0") to frac(BigInteger.ZERO, BigInteger.ONE)
        return tr("Cancel by $g", "Mit $g kürzen") to frac(n / g, d / g)
    }
}

package de.borisbrock.mathkit.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

/** The solutions of an equation in x that is neither linear nor polynomial, and how they were found. */
data class SolvedEquationInX(
    val roots: List<RealRoot>,
    val steps: List<Step>,
    /** True when no exact method applied and the solutions were searched numerically. */
    val numeric: Boolean = false,
) {
    /** "x = 25", "x₁ = −5, x₂ = 5", "x ≈ 1.386", "No real solution" or "No solution found". */
    fun answer(): String =
        if (numeric && roots.isEmpty()) tr("No solution found", "Keine Lösung gefunden")
        else SolvedPolynomial(PolySolution.Roots(roots), steps).answer()
}

/**
 * Solves equations in x that the linear and polynomial solvers cannot handle,
 * with steps the way they are taught at school:
 *
 * - isolate the part that contains x: `2√(x) + 1 = 7` becomes `√(x) = 3`,
 * - undo the outer function: square a root, split an absolute value into two
 *   cases, take the logarithm of a power or exponentiate a logarithm,
 * - solve what is left with the linear or polynomial solver,
 * - insert every candidate into the original equation and drop those that do
 *   not fit (squaring both sides can add false solutions).
 *
 * When no exact method applies, the solutions are searched numerically between
 * [SEARCH_MIN] and [SEARCH_MAX]. Periodic equations such as `sin(x) = 0.5` have
 * infinitely many solutions and are not solved yet: [solve] returns null.
 */
object EquationSolver {

    const val SEARCH_MIN = -1000.0
    const val SEARCH_MAX = 1000.0

    /** More roots than this from the numeric search means the equation is not a good fit for it. */
    internal const val MAX_NUMERIC_ROOTS = 8

    fun solve(left: Expr, right: Expr, evaluator: Evaluator): SolvedEquationInX? = Session(evaluator).solve(left, right)
}

private const val X = "x"
private const val MAX_DEPTH = 12
private const val MAX_CANDIDATES = 32

/** Thrown inside a [Session] when no exact method applies. */
private class CannotSolve : Exception() {
    override fun fillInStackTrace(): Throwable = this
}

/** A possible solution: its text ("25", "ln(5)"), its value, and the expression for inserting it. */
private class Candidate(val text: String, val value: Value, val expr: Expr)

private class Session(private val ev: Evaluator) {

    private val steps = mutableListOf<Step>()

    /** Set when a step may add false solutions (squaring, cases with x on both sides), so every candidate is checked visibly. */
    private var needsCheck = false

    fun solve(left: Expr, right: Expr): SolvedEquationInX? {
        val start = Step(tr("Start with the equation", "Ausgangsgleichung"), eq(left, right))
        steps += start
        val candidates = try {
            exact(left, right, 0)
        } catch (e: CannotSolve) {
            null
        } catch (e: MathError) {
            null
        } catch (e: ArithmeticException) {
            null
        }
        if (candidates != null) return SolvedEquationInX(check(left, right, candidates), steps.toList())
        steps.clear()
        steps += start
        return numeric(left, right)
    }

    // ---- Exact solving ------------------------------------------------------------------------

    private fun exact(lIn: Expr, rIn: Expr, depth: Int): List<Candidate> {
        if (depth > MAX_DEPTH) throw CannotSolve()
        var l = lIn
        var r = rIn
        if (!l.uses(X) && r.uses(X)) {
            l = rIn
            r = lIn
        }
        if (!l.uses(X)) {
            val equal = try {
                valuesEqual(ev.eval(l), ev.eval(r))
            } catch (e: MathError) {
                false
            }
            // "Every x" inside one case would need a condition such as x ≥ 0, which the answer cannot show yet.
            if (equal) throw CannotSolve()
            steps += Step(tr("This is never true, so there is no solution", "Das ist nie wahr, also gibt es keine Lösung"), eq(l, r))
            return emptyList()
        }
        if (l is Expr.Var && !r.uses(X)) return constantRoot(r)
        polynomial(l, r)?.let { return it }
        if (!r.uses(X)) return peel(l, r, depth)
        sameFunction(l, r, depth)?.let { return it }
        val (term, rest, moved) = isolateTerm(l, r) ?: throw CannotSolve()
        if (moved) steps += Step(tr("Bring the other terms to the right side", "Die übrigen Terme auf die rechte Seite bringen"), eq(term, rest))
        return peel(term, rest, depth)
    }

    /** x = r with r free of x. */
    private fun constantRoot(r: Expr): List<Candidate> {
        val v = try {
            ev.eval(r)
        } catch (e: MathError) {
            steps += Step(tr("The right side is not defined, so there is no solution", "Die rechte Seite ist nicht definiert, also gibt es keine Lösung"), "")
            return emptyList()
        }
        val text = if (v is Value.Exact) NumberFormat.fraction(v.r) else Printer.printWithSlash(r)
        return listOf(Candidate(text, v, r))
    }

    /** Both sides polynomials with exact coefficients: the linear or polynomial solver, with its steps. */
    private fun polynomial(l: Expr, r: Expr): List<Candidate>? {
        val conv = Polynomializer(ev)
        val p = try {
            conv.convert(l) - conv.convert(r)
        } catch (e: NotPolynomialException) {
            return null
        }
        if (p.isZero) throw CannotSolve()
        if (p.degree <= 1) {
            try {
                val s = LinearSolver.solve(l, r, ev)
                steps += s.steps.drop(1)
                return when (val sol = s.solution) {
                    is LinearSolution.Unique -> listOf(Candidate(NumberFormat.exact(sol.x), sol.x, numberOrValue(sol.x)))
                    LinearSolution.None -> emptyList()
                    LinearSolution.All -> throw CannotSolve()
                }
            } catch (e: NotLinearException) {
                // For example x^2 − x^2 + x: fall through to the polynomial solver.
            }
        }
        val s = Algebra.solve(l, r, ev)
        steps += s.steps.drop(1)
        if (s.solution is PolySolution.All) throw CannotSolve()
        return s.roots.map { root ->
            val v = root.exact?.let { Value.Exact(it) } ?: Value.Approx(root.approx)
            val expr = if (root.exact == null && !root.text.startsWith("≈")) Parser.parseExpression(root.text) else numberOrValue(v)
            Candidate(root.text, v, expr)
        }
    }

    /** Undoes the outermost operation of [l], which contains x. Every constant part moves to the right side. */
    private fun peel(l: Expr, r: Expr, depth: Int): List<Candidate> = when (l) {
        is Expr.Neg -> next(l.arg, normalize(Expr.Neg(r)), tr("Multiply both sides by −1", "Beide Seiten mit −1 multiplizieren"), depth)
        is Expr.Percent -> next(l.arg, normalize(Expr.Bin(Op.MUL, r, number(100))), tr("Multiply both sides by 100", "Beide Seiten mit 100 multiplizieren"), depth)
        is Expr.Bin -> binary(l, r, depth)
        is Expr.Call -> call(l, r, depth)
        is Expr.Factorial -> factorial(l, r, depth)
        else -> throw CannotSolve()
    }

    private fun binary(l: Expr.Bin, r: Expr, depth: Int): List<Candidate> {
        val a = l.left
        val b = l.right
        val aX = a.uses(X)
        val bX = b.uses(X)
        return when (l.op) {
            Op.ADD -> when {
                !aX -> next(b, normalize(Expr.Bin(Op.SUB, r, a)), subtractText(a), depth)
                !bX -> next(a, normalize(Expr.Bin(Op.SUB, r, b)), subtractText(b), depth)
                else -> throw CannotSolve()
            }
            Op.SUB -> when {
                !bX -> next(a, normalize(Expr.Bin(Op.ADD, r, b)), addText(b), depth)
                !aX -> next(b, normalize(Expr.Bin(Op.SUB, a, r)), tr("Solve for ${Printer.print(b)}", "Nach ${Printer.print(b)} umstellen"), depth)
                else -> throw CannotSolve()
            }
            Op.MUL -> when {
                !aX -> divideBy(b, r, a, depth)
                !bX -> divideBy(a, r, b, depth)
                else -> throw CannotSolve()
            }
            Op.DIV -> when {
                !bX -> {
                    if (ev.eval(b).isZero) throw MathError(divisionByZero())
                    next(a, normalize(Expr.Bin(Op.MUL, r, b)), tr("Multiply both sides by ${Printer.print(b)}", "Beide Seiten mit ${Printer.print(b)} multiplizieren"), depth)
                }
                !aX && !r.uses(X) -> {
                    // c / g = r, so g = c / r.
                    if (ev.eval(r).isZero) {
                        if (ev.eval(a).isZero) throw CannotSolve()
                        steps += Step(tr("A fraction with a numerator other than 0 is never 0, so there is no solution", "Ein Bruch mit einem Zähler ungleich 0 ist nie 0, also gibt es keine Lösung"), eq(l, r))
                        emptyList()
                    } else {
                        next(b, tidy(Expr.Bin(Op.DIV, a, r)), tr("Take the reciprocal of both sides", "Auf beiden Seiten den Kehrwert bilden"), depth)
                    }
                }
                else -> throw CannotSolve()
            }
            Op.POW -> power(l, r, depth)
        }
    }

    /** k·g = r with k free of x. */
    private fun divideBy(g: Expr, r: Expr, k: Expr, depth: Int): List<Candidate> {
        if (ev.eval(k).isZero) throw CannotSolve()
        val text = if (ev.eval(k) == Value.of(-1)) tr("Multiply both sides by −1", "Beide Seiten mit −1 multiplizieren")
        else tr("Divide both sides by ${Printer.print(k)}", "Beide Seiten durch ${Printer.print(k)} teilen")
        return next(g, normalize(Expr.Bin(Op.DIV, r, k)), text, depth)
    }

    private fun power(l: Expr.Bin, r: Expr, depth: Int): List<Candidate> {
        val base = l.left
        val exp = l.right
        if (base.uses(X) && exp.uses(X)) throw CannotSolve()
        if (exp.uses(X)) return exponential(base, exp, r, depth)
        val n = (ev.eval(exp) as? Value.Exact)?.r ?: throw CannotSolve()
        if (n.num.abs() > 64.toBigInteger() || n.den > 64.toBigInteger()) throw CannotSolve()
        if (!n.isInteger) {
            // g^(p/q) = r: raise both sides to the power q.
            val p = n.num.toInt()
            val q = n.den.toInt()
            if (!r.uses(X) && q % 2 == 0 && ev.eval(r).toDouble() < 0) {
                steps += Step(tr("An even root is never negative, so there is no real solution", "Eine gerade Wurzel ist nie negativ, also gibt es keine reelle Lösung"), eq(l, r))
                return emptyList()
            }
            needsCheck = true
            val left = if (p == 1) base else Expr.Bin(Op.POW, base, number(p.toLong()))
            return next(left, tidy(Expr.Bin(Op.POW, r, number(q.toLong()))), tr("Raise both sides to the power $q", "Beide Seiten hoch $q nehmen"), depth)
        }
        val m = n.num.toInt()
        return when {
            m == 0 -> throw CannotSolve()
            m == 1 -> exact(base, r, depth + 1)
            m < 0 -> {
                if (r.uses(X)) throw CannotSolve()
                if (ev.eval(r).isZero) {
                    steps += Step(tr("A power with a negative exponent is never 0, so there is no solution", "Eine Potenz mit negativem Exponenten ist nie 0, also gibt es keine Lösung"), eq(l, r))
                    emptyList()
                } else {
                    val left = if (m == -1) base else Expr.Bin(Op.POW, base, number(-m.toLong()))
                    next(left, tidy(Expr.Bin(Op.DIV, number(1), r)), tr("Take the reciprocal of both sides", "Auf beiden Seiten den Kehrwert bilden"), depth)
                }
            }
            else -> evenOrOddRoot(base, m, l, r, depth)
        }
    }

    /** g^m = r with a whole m ≥ 2 and r free of x. */
    private fun evenOrOddRoot(base: Expr, m: Int, l: Expr, r: Expr, depth: Int): List<Candidate> {
        if (r.uses(X)) throw CannotSolve()
        val root = when (m) {
            2 -> Expr.Call(Fn.SQRT, r)
            3 -> Expr.Call(Fn.CBRT, r)
            else -> Expr.Bin(Op.POW, r, Expr.Bin(Op.DIV, number(1), number(m.toLong())))
        }
        val rootText = tr("Take the root of both sides", "Auf beiden Seiten die Wurzel ziehen")
        if (m % 2 == 1) return next(base, tidy(root), rootText, depth)
        val v = ev.eval(r)
        if (v.toDouble() < 0) {
            steps += Step(tr("An even power is never negative, so there is no real solution", "Eine gerade Potenz ist nie negativ, also gibt es keine reelle Lösung"), eq(l, r))
            return emptyList()
        }
        if (v.isZero) return next(base, number(0), rootText, depth)
        val s = tidy(root)
        steps += Step(tr("Take the root: there are two cases", "Wurzel ziehen: es gibt zwei Fälle"), Printer.print(base) + " = ±" + Printer.print(s))
        return cases(base, listOf(s, tidy(Expr.Neg(s))), depth)
    }

    /** b^g = r with b free of x. */
    private fun exponential(base: Expr, g: Expr, r: Expr, depth: Int): List<Candidate> {
        if (r.uses(X)) throw CannotSolve()
        val b = ev.eval(base)
        if (b.toDouble() <= 0 || b == Value.of(1)) throw CannotSolve()
        val l = Expr.Bin(Op.POW, base, g)
        val v = ev.eval(r)
        if (v.toDouble() <= 0) {
            steps += Step(tr("A power of a positive number is always positive, so there is no solution", "Eine Potenz einer positiven Zahl ist immer positiv, also gibt es keine Lösung"), eq(l, r))
            return emptyList()
        }
        if (b is Value.Exact && v is Value.Exact) {
            exactLog(b.r, v.r)?.let { k ->
                steps += Step(tr("Write ${Printer.print(r)} as a power of ${Printer.print(base)}", "${Printer.print(r)} als Potenz von ${Printer.print(base)} schreiben"), eq(l, Expr.Bin(Op.POW, base, number(k))))
                return next(g, number(k), tr("Compare the exponents", "Exponenten vergleichen"), depth)
            }
        }
        val isE = base is Expr.Const && base.name == "e"
        val log = when {
            isE -> Expr.Call(Fn.LN, r)
            b == Value.of(10) -> Expr.Call(Fn.LOG, r)
            else -> Expr.Bin(Op.DIV, Expr.Call(Fn.LN, r), Expr.Call(Fn.LN, base))
        }
        val text = when {
            isE -> tr("Take ln of both sides", "Auf beiden Seiten ln anwenden")
            b == Value.of(10) -> tr("Take log of both sides", "Auf beiden Seiten log anwenden")
            else -> tr("Take ln of both sides, then divide by ln(${Printer.print(base)})", "Auf beiden Seiten ln anwenden, dann durch ln(${Printer.print(base)}) teilen")
        }
        return next(g, tidy(log), text, depth)
    }

    private fun call(l: Expr.Call, r: Expr, depth: Int): List<Candidate> {
        val a = l.arg
        val rConst = !r.uses(X)
        // log(x) = log(5): compare the insides instead of computing 10^log(5).
        if (r is Expr.Call) sameFunction(l, r, depth)?.let { return it }
        return when (l.fn) {
            Fn.SQRT -> {
                if (rConst && ev.eval(r).toDouble() < 0) {
                    steps += Step(tr("A square root is never negative, so there is no solution", "Eine Wurzel ist nie negativ, also gibt es keine Lösung"), eq(l, r))
                    return emptyList()
                }
                // Squaring can add false solutions; checking each one is part of solving a root equation.
                needsCheck = true
                next(a, tidy(Expr.Bin(Op.POW, r, number(2))), tr("Square both sides", "Beide Seiten quadrieren"), depth)
            }
            Fn.CBRT -> next(a, tidy(Expr.Bin(Op.POW, r, number(3))), tr("Cube both sides", "Beide Seiten hoch 3 nehmen"), depth)
            Fn.ABS -> {
                if (rConst) {
                    val v = ev.eval(r)
                    if (v.toDouble() < 0) {
                        steps += Step(tr("An absolute value is never negative, so there is no solution", "Ein Betrag ist nie negativ, also gibt es keine Lösung"), eq(l, r))
                        return emptyList()
                    }
                    if (v.isZero) return next(a, number(0), tr("Only 0 has the absolute value 0", "Nur 0 hat den Betrag 0"), depth)
                } else {
                    needsCheck = true
                }
                val minus = normalize(Expr.Neg(r))
                steps += Step(
                    tr("Remove the absolute value: there are two cases", "Betrag auflösen: es gibt zwei Fälle"),
                    eq(a, r) + tr("  or  ", "  oder  ") + eq(a, minus),
                )
                cases(a, listOf(r, minus), depth)
            }
            Fn.LN -> {
                if (!rConst) throw CannotSolve()
                val power = if (ev.eval(r).isZero) number(1) else Expr.Bin(Op.POW, Expr.Const("e"), r)
                next(a, tidy(power), tr("Apply e^… to both sides", "Auf beiden Seiten e^… anwenden"), depth)
            }
            Fn.LOG -> {
                if (!rConst) throw CannotSolve()
                next(a, tidy(Expr.Bin(Op.POW, number(10), r)), tr("Apply 10^… to both sides", "Auf beiden Seiten 10^… anwenden"), depth)
            }
            Fn.EXP -> exponential(Expr.Const("e"), a, r, depth)
            Fn.ASIN, Fn.ACOS, Fn.ATAN -> {
                if (!rConst) throw CannotSolve()
                // asin only returns angles from −90° to 90°: the check removes values outside its range.
                needsCheck = true
                val (fn, name) = when (l.fn) {
                    Fn.ASIN -> Fn.SIN to "sin"
                    Fn.ACOS -> Fn.COS to "cos"
                    else -> Fn.TAN to "tan"
                }
                next(a, tidy(Expr.Call(fn, r)), tr("Apply $name to both sides", "Auf beiden Seiten $name anwenden"), depth)
            }
            Fn.SIN, Fn.COS, Fn.TAN -> throw CannotSolve()
        }
    }

    /** g! = r: the whole numbers whose factorial is r. */
    private fun factorial(l: Expr.Factorial, r: Expr, depth: Int): List<Candidate> {
        if (r.uses(X)) throw CannotSolve()
        val v = ev.eval(r)
        val target = (v as? Value.Exact)?.r?.takeIf { it.isInteger && it.signum > 0 }?.num
        val matches = mutableListOf<Long>()
        if (target != null) {
            var f = java.math.BigInteger.ONE
            var n = 0L
            while (f <= target && n <= Evaluator.MAX_FACTORIAL) {
                if (f == target) matches += n
                n++
                f *= n.toBigInteger()
            }
        }
        if (matches.isEmpty()) {
            steps += Step(tr("No whole number has this factorial, so there is no solution", "Keine ganze Zahl hat diese Fakultät, also gibt es keine Lösung"), eq(l, r))
            return emptyList()
        }
        val text = tr("Find the numbers whose factorial is ${Printer.print(r)}", "Die Zahlen suchen, deren Fakultät ${Printer.print(r)} ist")
        steps += Step(text, matches.joinToString(tr("  or  ", "  oder  ")) { "$it! = ${Printer.print(r)}" })
        if (matches.size == 1) return exact(l.arg, number(matches[0]), depth + 1)
        return cases(l.arg, matches.map { number(it) }, depth)
    }

    /** f(a) = f(b) for the same one-to-one function f: then a = b. Equal absolute values give two cases. */
    private fun sameFunction(l: Expr, r: Expr, depth: Int): List<Candidate>? {
        if (l is Expr.Call && r is Expr.Call && l.fn == r.fn) {
            return when (l.fn) {
                Fn.ABS -> {
                    val minus = normalize(Expr.Neg(r.arg))
                    steps += Step(
                        tr("Equal absolute values: there are two cases", "Gleiche Beträge: es gibt zwei Fälle"),
                        eq(l.arg, r.arg) + tr("  or  ", "  oder  ") + eq(l.arg, minus),
                    )
                    cases(l.arg, listOf(r.arg, minus), depth)
                }
                Fn.SQRT, Fn.CBRT, Fn.LN, Fn.LOG, Fn.EXP -> {
                    // √a = √b needs a, b ≥ 0 and ln a = ln b needs a, b > 0: the check removes the rest.
                    needsCheck = needsCheck || l.fn != Fn.CBRT && l.fn != Fn.EXP
                    next(l.arg, r.arg, tr("Both sides apply ${l.fn.id}, so the insides are equal", "Beide Seiten wenden ${l.fn.id} an, also sind die Argumente gleich"), depth)
                }
                else -> null
            }
        }
        if (l is Expr.Bin && r is Expr.Bin && l.op == Op.POW && r.op == Op.POW && !l.left.uses(X) && !r.left.uses(X)) {
            val b = ev.eval(l.left)
            if (b.toDouble() > 0 && b != Value.of(1) && valuesEqual(b, ev.eval(r.left))) {
                return next(l.right, r.right, tr("Same base on both sides: compare the exponents", "Gleiche Basis auf beiden Seiten: Exponenten vergleichen"), depth)
            }
        }
        return null
    }

    /**
     * Brings the one term that is not polynomial to the left and everything else to the right:
     * √(x + 1) + 1 = x becomes √(x + 1) = x − 1. Null when there is not exactly one such term.
     */
    private fun isolateTerm(l: Expr, r: Expr): Triple<Expr, Expr, Boolean>? {
        val terms = signedTerms(l, false) + signedTerms(r, true)
        val odd = terms.indices.filter { i -> terms[i].second.uses(X) && !isPolynomial(terms[i].second) }
        if (odd.size != 1) return null
        val (negT, t) = terms[odd[0]]
        if (signedTerms(l, false).size == 1 && !negT && l === t) return Triple(l, r, false)
        val rest = terms.filterIndexed { i, _ -> i != odd[0] }.map { (neg, e) -> (neg == negT) to e }
        return Triple(t, normalize(sum(rest)), true)
    }

    private fun cases(left: Expr, rights: List<Expr>, depth: Int): List<Candidate> {
        val out = mutableListOf<Candidate>()
        rights.forEachIndexed { i, right ->
            steps += Step(tr("Case ${i + 1}", "Fall ${i + 1}"), eq(left, right))
            out += exact(left, right, depth + 1)
            if (out.size > MAX_CANDIDATES) throw CannotSolve()
        }
        return out
    }

    private fun next(l: Expr, r: Expr, explanation: String, depth: Int): List<Candidate> {
        steps += Step(explanation, eq(l, r))
        return exact(l, r, depth + 1)
    }

    // ---- Checking -----------------------------------------------------------------------------

    /** Inserts each candidate into the original equation and keeps those that fit. */
    private fun check(left: Expr, right: Expr, candidates: List<Candidate>): List<RealRoot> {
        val unique = candidates.sortedBy { it.value.toDouble() }.fold(mutableListOf<Candidate>()) { acc, c ->
            if (acc.none { close(it.value.toDouble(), c.value.toDouble()) }) acc += c
            acc
        }
        val roots = mutableListOf<RealRoot>()
        for (c in unique) {
            val sides = try {
                val withX = ev.with(X, c.value)
                withX.eval(left) to withX.eval(right)
            } catch (e: MathError) {
                null
            } catch (e: ArithmeticException) {
                null
            }
            val ok = sides != null && valuesEqual(sides.first, sides.second)
            if (ok) roots += RealRoot(c.text, c.value.toDouble(), (c.value as? Value.Exact)?.r)
            if (needsCheck || !ok) steps += checkStep(left, right, c, sides, ok)
        }
        if (unique.isNotEmpty() && roots.isEmpty()) {
            steps += Step(tr("No candidate fits, so there is no solution", "Kein Kandidat passt, also gibt es keine Lösung"), noRealSolution())
        } else if (roots.size > 1) {
            val summary = Step(tr("Solutions", "Lösungen"), SolvedPolynomial(PolySolution.Roots(roots), emptyList()).answer())
            if (steps.last() != summary) steps += summary
        }
        return roots
    }

    private fun checkStep(left: Expr, right: Expr, c: Candidate, sides: Pair<Value, Value>?, ok: Boolean): Step {
        val name = if (c.text.startsWith("≈")) "x ${c.text}" else "x = ${c.text}"
        val explanation = if (ok) tr("Check $name in the original equation: it fits", "Probe mit $name in der Ausgangsgleichung: passt")
        else tr("Check $name in the original equation: not a solution", "Probe mit $name in der Ausgangsgleichung: keine Lösung")
        val inserted = Printer.print(left.substitute(c.expr)) + " = " + Printer.print(right.substitute(c.expr))
        val result = when {
            sides == null -> tr("not defined", "nicht definiert") + " ✗"
            ok -> show(sides.first) + " = " + show(sides.second) + " ✓"
            else -> show(sides.first) + " ≠ " + show(sides.second) + " ✗"
        }
        return Step(explanation, "$inserted  ⇒  $result")
    }

    // ---- Numeric search -----------------------------------------------------------------------

    private fun numeric(left: Expr, right: Expr): SolvedEquationInX? {
        // sin(x) = 0.5 has infinitely many solutions; a list from a search range would be misleading.
        if (left.hasPeriodicInX() || right.hasPeriodicInX()) return null
        val f = { x: Double ->
            try {
                val withX = ev.with(X, Value.Approx(x))
                withX.eval(left).toDouble() - withX.eval(right).toDouble()
            } catch (e: MathError) {
                Double.NaN
            } catch (e: ArithmeticException) {
                Double.NaN
            }
        }
        // A fine grid near 0, where most school examples have their solutions, and a coarser one further out.
        val found = (
            CurveAnalysis.roots(f, EquationSolver.SEARCH_MIN, -10.0) +
                CurveAnalysis.roots(f, -10.0, 10.0) +
                CurveAnalysis.roots(f, 10.0, EquationSolver.SEARCH_MAX)
            ).sorted().fold(mutableListOf<Double>()) { acc, x ->
                if (acc.none { close(it, x) }) acc += x
                acc
            }
        if (found.size > EquationSolver.MAX_NUMERIC_ROOTS) return null
        val roots = found.map { x -> snap(left, right, x) ?: RealRoot("≈ " + NumberFormat.decimal(x), x) }
        steps += Step(
            tr(
                "There is no exact method for this equation. Search for solutions numerically between −1000 and 1000",
                "Für diese Gleichung gibt es kein exaktes Verfahren. Lösungen numerisch zwischen −1000 und 1000 suchen",
            ),
            "",
        )
        val solved = SolvedEquationInX(roots, steps.toList(), numeric = true)
        steps += if (roots.isEmpty()) Step(tr("No solution found in this range", "In diesem Bereich keine Lösung gefunden"), "")
        else Step(if (roots.size == 1) tr("Solution", "Lösung") else tr("Solutions", "Lösungen"), solved.answer())
        return solved.copy(steps = steps.toList())
    }

    /** A numeric root that is really a whole number, such as 2 for 2^x = x^2, written exactly. */
    private fun snap(left: Expr, right: Expr, x: Double): RealRoot? {
        val whole = Math.rint(x)
        if (abs(x - whole) > 1e-6) return null
        val v = Value.Exact(Rational.of(whole.roundToLong()))
        return try {
            val withX = ev.with(X, v)
            if (valuesEqual(withX.eval(left), withX.eval(right))) RealRoot(NumberFormat.fraction(v.r), whole, v.r) else null
        } catch (e: MathError) {
            null
        }
    }

    // ---- Expressions --------------------------------------------------------------------------

    private fun eq(l: Expr, r: Expr) = Printer.print(l) + " = " + Printer.print(r)

    private fun isPolynomial(e: Expr): Boolean = try {
        Algebra.polynomial(e, ev) != null
    } catch (ex: MathError) {
        false
    }

    /**
     * Folds parts without x into a number where that is exact: 5^2 becomes 25, but √(π) stays.
     * Approximate whole numbers such as tan(0) in radians become that number too.
     */
    private fun tidy(e: Expr): Expr {
        if (e.uses(X)) return e
        val v = try {
            ev.eval(e)
        } catch (ex: MathError) {
            return e
        }
        return when (v) {
            is Value.Exact -> number(v.r)
            is Value.Approx -> {
                val whole = Math.rint(v.d)
                if (abs(whole) < 1e15 && abs(v.d - whole) <= 1e-12 * max(1.0, abs(whole))) number(Rational.of(whole.roundToLong())) else e
            }
        }
    }

    /** Like [tidy], and writes polynomials in standard form: (x − 1)/2 becomes (1/2)x − 1/2. */
    private fun normalize(e: Expr): Expr {
        if (!e.uses(X)) return tidy(e)
        val p = try {
            Algebra.polynomial(e, ev)
        } catch (ex: MathError) {
            null
        } ?: return e
        return Parser.parseExpression(p.format())
    }

    private fun subtractText(c: Expr): String {
        val v = ev.eval(c)
        return if (v.toDouble() < 0) tr("Add ${Printer.print(tidy(Expr.Neg(c)))} to both sides", "Auf beiden Seiten ${Printer.print(tidy(Expr.Neg(c)))} addieren")
        else tr("Subtract ${Printer.print(c)} from both sides", "Auf beiden Seiten ${Printer.print(c)} subtrahieren")
    }

    private fun addText(c: Expr): String {
        val v = ev.eval(c)
        return if (v.toDouble() < 0) tr("Subtract ${Printer.print(tidy(Expr.Neg(c)))} from both sides", "Auf beiden Seiten ${Printer.print(tidy(Expr.Neg(c)))} subtrahieren")
        else tr("Add ${Printer.print(c)} to both sides", "Auf beiden Seiten ${Printer.print(c)} addieren")
    }

    private fun show(v: Value): String = (if (NumberFormat.isDecimalRounded(v)) "≈ " else "") + NumberFormat.decimal(v)

    private fun numberOrValue(v: Value): Expr = when (v) {
        is Value.Exact -> number(v.r)
        // A long decimal such as 0.7548776662466927 would only clutter the check.
        is Value.Approx -> {
            val text = v.d.toBigDecimal().round(java.math.MathContext(6)).abs().stripTrailingZeros().toPlainString()
            val num = Expr.Num(Rational.parseDecimal(text), text)
            if (v.d < 0) Expr.Neg(num) else num
        }
    }

    private fun valuesEqual(l: Value, r: Value): Boolean =
        if (l is Value.Exact && r is Value.Exact) l == r
        else abs(l.toDouble() - r.toDouble()) <= 1e-9 * max(1.0, max(abs(l.toDouble()), abs(r.toDouble())))

    private fun close(a: Double, b: Double) = abs(a - b) <= 1e-9 * max(1.0, abs(a))
}

/** An exact number as an expression: −3 as −(3), 1/2 as a fraction, so the printer shows it the usual way. */
private fun number(r: Rational): Expr = when {
    r.signum < 0 -> Expr.Neg(number(-r))
    r.isInteger -> Expr.Num(r, r.num.toString())
    else -> Expr.Bin(Op.DIV, Expr.Num(Rational.of(r.num), r.num.toString()), Expr.Num(Rational.of(r.den), r.den.toString()))
}

private fun number(n: Long): Expr = number(Rational.of(n))

/** The exact k with b^k = r, for example 3/2 for 4^k = 8, or null when there is none with a small denominator. */
private fun exactLog(b: Rational, r: Rational): Rational? {
    val k = Math.log(r.toDouble()) / Math.log(b.toDouble())
    if (!k.isFinite()) return null
    for (q in 1..12) {
        val p = Math.rint(k * q)
        if (abs(k * q - p) > 1e-9 * max(1.0, abs(k * q)) || abs(p) > 4096) continue
        val candidate = Rational.of(p.roundToLong(), q.toLong())
        if (Value.exactPow(b, candidate) == r) return candidate
    }
    return null
}

/** The terms of a sum with their signs: a − (b + c) gives +a, −b, −c. */
private fun signedTerms(e: Expr, negative: Boolean): List<Pair<Boolean, Expr>> = when {
    e is Expr.Bin && e.op == Op.ADD -> signedTerms(e.left, negative) + signedTerms(e.right, negative)
    e is Expr.Bin && e.op == Op.SUB -> signedTerms(e.left, negative) + signedTerms(e.right, !negative)
    e is Expr.Neg -> signedTerms(e.arg, !negative)
    else -> listOf(negative to e)
}

/** The sum of signed terms as one expression. */
private fun sum(terms: List<Pair<Boolean, Expr>>): Expr {
    if (terms.isEmpty()) return number(0)
    var acc: Expr = terms[0].let { (neg, e) -> if (neg) Expr.Neg(e) else e }
    for ((neg, e) in terms.drop(1)) acc = Expr.Bin(if (neg) Op.SUB else Op.ADD, acc, e)
    return acc
}

/** The expression with x replaced by [value]. A product such as 2x is written 2 × 25 then, not 225. */
private fun Expr.substitute(value: Expr): Expr = when (this) {
    is Expr.Var -> if (name == X) value else this
    is Expr.Num, is Expr.Const -> this
    is Expr.Neg -> Expr.Neg(arg.substitute(value))
    is Expr.Bin -> {
        val r = right.substitute(value)
        // 2√(x) stays 2√(9), but 2x must not become 29.
        val keep = implicit && Printer.print(r).first().let { !it.isDigit() && it != '−' }
        Expr.Bin(op, left.substitute(value), r, implicit = keep)
    }
    is Expr.Call -> Expr.Call(fn, arg.substitute(value))
    is Expr.Factorial -> Expr.Factorial(arg.substitute(value))
    is Expr.Percent -> Expr.Percent(arg.substitute(value))
}

private fun Expr.hasPeriodicInX(): Boolean = when (this) {
    is Expr.Num, is Expr.Const, is Expr.Var -> false
    is Expr.Neg -> arg.hasPeriodicInX()
    is Expr.Bin -> left.hasPeriodicInX() || right.hasPeriodicInX()
    is Expr.Call -> (fn in setOf(Fn.SIN, Fn.COS, Fn.TAN) && arg.uses(X)) || arg.hasPeriodicInX()
    is Expr.Factorial -> arg.hasPeriodicInX()
    is Expr.Percent -> arg.hasPeriodicInX()
}

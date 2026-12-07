package de.borisbrock.mathkit.core

import java.math.BigInteger
import kotlin.math.abs

/** One real solution: its exact text where possible ("1 + √2"), and its value. */
data class RealRoot(val text: String, val approx: Double, val exact: Rational? = null)

sealed interface PolySolution {
    data class Roots(val roots: List<RealRoot>) : PolySolution
    data object All : PolySolution
}

data class SolvedPolynomial(val solution: PolySolution, val steps: List<Step>) {
    val roots: List<RealRoot> get() = (solution as? PolySolution.Roots)?.roots ?: emptyList()

    /** "x = 2", "x₁ = 1, x₂ = 3", "No real solution" or "Every x is a solution". */
    fun answer(): String = when (val s = solution) {
        PolySolution.All -> tr("Every x is a solution", "Jedes x ist eine Lösung")
        is PolySolution.Roots -> when (s.roots.size) {
            0 -> noRealSolution()
            1 -> named("x", s.roots[0].text)
            else -> s.roots.mapIndexed { i, r -> named("x${subscript(i + 1)}", r.text) }.joinToString(listSeparator())
        }
    }
}

/** "x = 2", or "x ≈ 1.38" for a root whose text is already approximate (so not "x = ≈ 1.38"). */
private fun named(name: String, text: String) = if (text.startsWith("≈")) "$name $text" else "$name = $text"

internal fun noRealSolution() = tr("No real solution", "Keine reelle Lösung")

private fun subscript(n: Int) = n.toString().map { '₀' + (it - '0') }.joinToString("")

/** Expanding, factoring and solving polynomials, each with steps. */
object Algebra {

    /** The polynomial of an expression, or null when it is not one. */
    fun polynomial(e: Expr, evaluator: Evaluator = Evaluator()): Poly? = try {
        Polynomializer(evaluator).convert(e)
    } catch (ex: NotPolynomialException) {
        null
    }

    fun requirePolynomial(e: Expr, evaluator: Evaluator = Evaluator()): Poly = polynomial(e, evaluator)
        ?: throw MathError(
            tr(
                "Only polynomials in x so far, for example (x + 1)^2 or 2x^3 − x",
                "Bisher nur Polynome in x, zum Beispiel (x + 1)^2 oder 2x^3 − x",
            )
        )

    // ---- Expand -------------------------------------------------------------------------------

    fun expand(e: Expr, evaluator: Evaluator = Evaluator()): Pair<Poly, List<Step>> {
        val p = requirePolynomial(e, evaluator)
        val steps = mutableListOf<Step>()
        val original = Printer.print(e)
        steps += Step(tr("Start with", "Ausgangsterm"), original)
        // Multiply out each term on its own first, then collect like terms.
        val terms = signedTerms(e)
        if (terms.size > 1) {
            val expandedTerms = terms.joinToString(" ") { (negative, t) ->
                val text = Polynomializer(evaluator).convert(t).format()
                val wrapped = if (negative && text.contains(' ')) "($text)" else text
                (if (negative) "− " else "+ ") + wrapped
            }.removePrefix("+ ").let { if (it.startsWith("− ")) "−" + it.removePrefix("− ") else it }
            if (expandedTerms != original && expandedTerms != p.format()) {
                steps += Step(tr("Multiply out each term", "Jeden Summanden ausmultiplizieren"), expandedTerms)
            }
        } else if (p.format() != original) {
            powerHint(e)?.let { steps += it }
        }
        if (p.format() != original) {
            steps += Step(tr("Collect like terms", "Gleichartige Terme zusammenfassen"), p.format())
        } else {
            steps += Step(tr("This is already expanded", "Das ist schon ausmultipliziert"), p.format())
        }
        return p to steps
    }

    /** For a square of a sum, name the binomial formula students know. */
    private fun powerHint(e: Expr): Step? {
        val b = e as? Expr.Bin ?: return null
        if (b.op != Op.POW) return null
        val n = (b.right as? Expr.Num)?.value ?: return null
        val inner = b.left as? Expr.Bin ?: return null
        if (n != Rational.of(2) || (inner.op != Op.ADD && inner.op != Op.SUB)) return null
        val formula = if (inner.op == Op.ADD) "(a + b)^2 = a^2 + 2ab + b^2" else "(a − b)^2 = a^2 − 2ab + b^2"
        return Step(tr("Use the binomial formula", "Binomische Formel anwenden"), formula)
    }

    private fun signedTerms(e: Expr, negative: Boolean = false): List<Pair<Boolean, Expr>> = when {
        e is Expr.Bin && e.op == Op.ADD -> signedTerms(e.left, negative) + signedTerms(e.right, negative)
        e is Expr.Bin && e.op == Op.SUB -> signedTerms(e.left, negative) + signedTerms(e.right, !negative)
        else -> listOf(negative to e)
    }

    // ---- Factor -------------------------------------------------------------------------------

    fun factor(e: Expr, evaluator: Evaluator = Evaluator()): Pair<Factorization, List<Step>> {
        val p = requirePolynomial(e, evaluator)
        val steps = mutableListOf<Step>()
        val original = Printer.print(e)
        steps += Step(tr("Start with", "Ausgangsterm"), original)
        if (p.format() != original) steps += Step(tr("Write it in standard form", "In Normalform schreiben"), p.format())
        val r = PolyFactor.factor(p)
        steps += r.steps
        val text = r.factorization.format()
        if (r.factorization.factors.size <= 1 && r.factorization.factors.all { it.second == 1 } && r.factorization.constant == Rational.ONE) {
            if (r.steps.isEmpty()) steps += Step(tr("It cannot be factored over the rational numbers", "Es lässt sich über den rationalen Zahlen nicht zerlegen"), text)
        } else {
            steps += Step(tr("Factored form", "Faktorisierte Form"), text)
        }
        return r.factorization to steps
    }

    // ---- Solve --------------------------------------------------------------------------------

    /** Solves left = right where both sides are polynomials in x. */
    fun solve(left: Expr, right: Expr, evaluator: Evaluator = Evaluator()): SolvedPolynomial {
        val conv = Polynomializer(evaluator)
        val p = try {
            conv.convert(left) - conv.convert(right)
        } catch (ex: NotPolynomialException) {
            throw MathError(tr("Only polynomial equations so far", "Bisher nur Polynomgleichungen"))
        }
        val steps = mutableListOf<Step>()
        val original = Printer.print(left) + " = " + Printer.print(right)
        steps += Step(tr("Start with the equation", "Ausgangsgleichung"), original)
        val standard = p.format() + " = 0"
        if (standard != original) steps += Step(tr("Bring everything to one side", "Alles auf eine Seite bringen"), standard)
        return solvePoly(p, steps)
    }

    fun solvePoly(p: Poly, steps: MutableList<Step>): SolvedPolynomial {
        if (p.isZero) {
            steps += Step(tr("Both sides are always equal, so every x is a solution", "Beide Seiten sind immer gleich, also ist jedes x eine Lösung"), "0 = 0")
            return SolvedPolynomial(PolySolution.All, steps)
        }
        if (p.degree == 0) {
            steps += Step(tr("This is never true, so there is no solution", "Das ist nie wahr, also gibt es keine Lösung"), p.format() + " = 0")
            return SolvedPolynomial(PolySolution.Roots(emptyList()), steps)
        }
        val (content, q) = PolyFactor.primitivePart(p)
        if (content != Rational.ONE) {
            val k = NumberFormat.fraction(content)
            val text = if (content == -Rational.ONE) tr("Multiply both sides by −1", "Beide Seiten mit −1 multiplizieren")
            else tr("Divide both sides by $k", "Beide Seiten durch $k teilen")
            steps += Step(text, q.format() + " = 0")
        }
        val roots = when {
            q.degree == 1 -> {
                val r = -q[0] / q[1]
                steps += Step(tr("Solve for x", "Nach x auflösen"), "x = " + NumberFormat.fraction(r))
                listOf(rationalRoot(r))
            }
            q.degree == 2 && !q[0].isZero -> quadratic(q, steps)
            else -> byFactoring(q, steps)
        }
        val sorted = roots.sortedBy { it.approx }.fold(mutableListOf<RealRoot>()) { acc, r ->
            if (acc.none { abs(it.approx - r.approx) < 1e-9 * maxOf(1.0, abs(r.approx)) }) acc += r
            acc
        }
        val answer = SolvedPolynomial(PolySolution.Roots(sorted), steps)
        if (sorted.size > 1 || q.degree > 2) steps += Step(tr("Solutions", "Lösungen"), answer.answer())
        return answer
    }

    private fun byFactoring(q: Poly, steps: MutableList<Step>): List<RealRoot> {
        val f = PolyFactor.factor(q)
        steps += Step(tr("Factor the left side", "Die linke Seite faktorisieren"), f.factorization.format() + " = 0")
        if (f.factorization.factors.size > 1 || f.factorization.factors.any { it.second > 1 }) {
            steps += Step(tr("A product is 0 when one of its factors is 0", "Ein Produkt ist 0, wenn einer der Faktoren 0 ist"), "")
        }
        val roots = mutableListOf<RealRoot>()
        for ((factor, mult) in f.factorization.factors) {
            when {
                factor.degree == 1 -> {
                    val r = -factor[0] / factor[1]
                    val twice = if (mult > 1) tr(" (a $mult-fold solution)", " (eine ${mult}-fache Lösung)") else ""
                    steps += Step(tr("${factor.format()} = 0 gives", "${factor.format()} = 0 ergibt") + twice, "x = " + NumberFormat.fraction(r))
                    roots += rationalRoot(r)
                }
                factor.degree == 2 -> {
                    steps += Step(tr("Solve ${factor.format()} = 0", "${factor.format()} = 0 lösen"), "")
                    roots += quadratic(factor, steps)
                }
                else -> {
                    val numeric = PolyRoots.realRoots(factor)
                    steps += Step(
                        tr(
                            "${factor.format()} = 0 has no exact solution formula here, so solve it numerically",
                            "Für ${factor.format()} = 0 gibt es hier keine exakte Formel, also numerisch lösen",
                        ),
                        if (numeric.isEmpty()) noRealSolution() else numeric.joinToString(listSeparator()) { "x ≈ " + NumberFormat.decimal(it) },
                    )
                    roots += numeric.map { RealRoot("≈ " + NumberFormat.decimal(it), it) }
                }
            }
        }
        return roots
    }

    /** a·x² + b·x + c = 0 with integer coefficients and a > 0. */
    private fun quadratic(q: Poly, steps: MutableList<Step>): List<RealRoot> {
        val a = q[2].num
        val b = q[1].num
        val c = q[0].num
        if (b.signum() == 0) {
            // a·x² + c = 0: solve for x² and take the root.
            val r = Rational.of(-c, a)
            steps += Step(tr("Solve for x^2", "Nach x^2 auflösen"), "x^2 = " + NumberFormat.fraction(r))
            if (r.signum < 0) {
                steps += Step(tr("A square is never negative, so there is no real solution", "Ein Quadrat ist nie negativ, also gibt es keine reelle Lösung"), "")
                return emptyList()
            }
            val (k, m) = splitSquare(r.num * r.den)
            val plus = surd(BigInteger.ZERO, k, m, r.den, positive = true)
            steps += Step(tr("Take the square root: there are two solutions", "Wurzel ziehen: es gibt zwei Lösungen"), "x = ±" + plus.text.removePrefix("+"))
            return listOf(surd(BigInteger.ZERO, k, m, r.den, positive = false), plus)
        }
        if (I18n.language == Language.DE) pqSteps(a, b, c, steps)?.let { return it }
        steps += Step(
            tr("Use the quadratic formula with a = $a, b = ${n(b)}, c = ${n(c)}", "abc-Formel (Mitternachtsformel) mit a = $a, b = ${n(b)}, c = ${n(c)}"),
            "x = (−b ± √(b^2 − 4ac)) / (2a)",
        )
        val d = b * b - BigInteger.valueOf(4) * a * c
        steps += Step(
            tr("Compute the discriminant", "Die Diskriminante berechnen"),
            "D = ${p(b)}^2 − 4 × $a × ${p(c)} = ${n(d)}",
        )
        val twoA = a * BigInteger.TWO
        return when (d.signum()) {
            -1 -> {
                steps += Step(tr("D is negative, so there is no real solution", "D ist negativ, also gibt es keine reelle Lösung"), "")
                emptyList()
            }
            0 -> {
                val r = Rational.of(-b, twoA)
                steps += Step(tr("D = 0, so there is exactly one solution", "D = 0, also gibt es genau eine Lösung"), "x = −b / (2a) = " + NumberFormat.fraction(r))
                listOf(rationalRoot(r))
            }
            else -> {
                val (k, m) = splitSquare(d)
                val sqrtText = if (m == BigInteger.ONE) n(k) else (if (k == BigInteger.ONE) "" else n(k)) + "√$m"
                steps += Step(
                    tr("D is positive, so there are two solutions", "D ist positiv, also gibt es zwei Lösungen"),
                    "x = (${n(-b)} ± $sqrtText) / $twoA",
                )
                listOf(surd(-b, k, m, twoA, positive = false), surd(-b, k, m, twoA, positive = true))
            }
        }
    }

    /**
     * The pq-formula, as German schools teach it: bring the equation into
     * normal form x² + px + q = 0, then x = −p/2 ± √((p/2)² − q).
     * The roots are the same as with the abc-formula.
     */
    private fun pqSteps(a: BigInteger, b: BigInteger, c: BigInteger, steps: MutableList<Step>): List<RealRoot> {
        val p = Rational.of(b, a)
        val q = Rational.of(c, a)
        if (a != BigInteger.ONE) {
            steps += Step("Durch $a teilen, um die Normalform zu erhalten", Poly.of(listOf(q, p, Rational.ONE)).format() + " = 0")
        }
        steps += Step("pq-Formel mit p = ${fr(p)}, q = ${fr(q)}", "x = −p/2 ± √((p/2)^2 − q)")
        val half = p / Rational.of(2)
        val d = half * half - q
        steps += Step(
            "Die Diskriminante berechnen",
            "D = (p/2)^2 − q = ${pr(half)}^2 − ${pr(q)} = ${fr(d)}",
        )
        val twoA = a * BigInteger.TWO
        return when (d.signum) {
            -1 -> {
                steps += Step("D ist negativ, also gibt es keine reelle Lösung", "")
                emptyList()
            }
            0 -> {
                steps += Step("D = 0, also gibt es genau eine Lösung", "x = −p/2 = " + fr(-half))
                listOf(rationalRoot(-half))
            }
            else -> {
                steps += Step("D ist positiv, also gibt es zwei Lösungen", "x = ${fr(-half)} ± √(${fr(d)})")
                val (k, m) = splitSquare(b * b - BigInteger.valueOf(4) * a * c)
                listOf(surd(-b, k, m, twoA, positive = false), surd(-b, k, m, twoA, positive = true))
            }
        }
    }

    private fun fr(r: Rational) = NumberFormat.fraction(r)

    /** Negative numbers and fractions in brackets when inserted into a formula: (−3/2)^2. */
    private fun pr(r: Rational) = if (r.signum < 0 || !r.isInteger) "(${fr(r)})" else fr(r)

    /** (B ± K√M) / A as a root, reduced and written like "1 + √2" or "(3 − √5)/2". */
    private fun surd(bIn: BigInteger, kIn: BigInteger, m: BigInteger, aIn: BigInteger, positive: Boolean): RealRoot {
        if (m == BigInteger.ONE) {
            val r = Rational.of(if (positive) bIn + kIn else bIn - kIn, aIn)
            return rationalRoot(r)
        }
        val g = bIn.gcd(kIn).gcd(aIn)
        val b = bIn / g
        val k = kIn / g
        val a = aIn / g
        val root = (if (k == BigInteger.ONE) "" else k.toString()) + "√$m"
        val numerator = when {
            b.signum() == 0 -> (if (positive) "" else "−") + root
            else -> n(b) + (if (positive) " + " else " − ") + root
        }
        val text = when {
            a == BigInteger.ONE -> numerator
            b.signum() == 0 -> "$numerator/$a"
            else -> "($numerator)/$a"
        }
        val value = (b.toDouble() + (if (positive) 1 else -1) * k.toDouble() * Math.sqrt(m.toDouble())) / a.toDouble()
        return RealRoot(text, value)
    }

    /** n = k² × m with m square-free (for n up to about 10^12; larger m stay as they are). */
    internal fun splitSquare(n: BigInteger): Pair<BigInteger, BigInteger> {
        val factors = NumberTheory.primeFactors(n) ?: return BigInteger.ONE to n
        var k = BigInteger.ONE
        var m = BigInteger.ONE
        for ((p, e) in factors) {
            k *= p.pow(e / 2)
            if (e % 2 == 1) m *= p
        }
        return k to m
    }

    private fun rationalRoot(r: Rational) = RealRoot(NumberFormat.fraction(r), r.toDouble(), r)

    private fun n(v: BigInteger) = NumberFormat.integer(v)

    /** Negative numbers in brackets when inserted into a formula: (−3)^2. */
    private fun p(v: BigInteger) = if (v.signum() < 0) "(${n(v)})" else n(v)

    // ---- Quadratic tool -----------------------------------------------------------------------

    /** Everything about a·x² + b·x + c: solutions, vertex and the forms of the parabola. */
    fun quadraticTool(aText: String, bText: String, cText: String): ToolResult {
        val a = parseNumber(aText, "a")
        val b = parseNumber(bText, "b")
        val c = parseNumber(cText, "c")
        if (a.isZero) throw MathError(tr("a must not be 0, otherwise the equation is linear", "a darf nicht 0 sein, sonst ist die Gleichung linear"))
        val p = Poly.of(listOf(c, b, a))
        val steps = mutableListOf(Step(tr("Start with the equation", "Ausgangsgleichung"), p.format() + " = 0"))
        val solved = solvePoly(p, steps)
        val xs = -b / (Rational.of(2) * a)
        val ys = p.eval(xs)
        val vertexForm = buildString {
            append(if (a == Rational.ONE) "" else if (a == -Rational.ONE) "−" else LinearForm.coefficient(Value.Exact(a)))
            append("(x")
            append(if (xs.signum <= 0) " + " + NumberFormat.fraction(-xs) else " − " + NumberFormat.fraction(xs))
            append(")^2")
            if (!ys.isZero) append(if (ys.signum < 0) " − " + NumberFormat.fraction(-ys) else " + " + NumberFormat.fraction(ys))
        }.replace("(x + 0)", "x")
        val answers = buildList {
            add(tr("Solutions", "Lösungen") to solved.answer())
            add(tr("Vertex", "Scheitelpunkt") to "S(${NumberFormat.fraction(xs)} | ${NumberFormat.fraction(ys)})")
            add(tr("Vertex form", "Scheitelpunktform") to "y = $vertexForm")
            val f = PolyFactor.factor(p).factorization
            if (solved.roots.isNotEmpty() && solved.roots.all { it.exact != null }) add(tr("Factored form", "Faktorisierte Form") to "y = " + f.format())
        }
        return ToolResult(answers, steps)
    }

    private fun parseNumber(text: String, name: String): Rational {
        if (text.isBlank()) return if (name == "a") Rational.ONE else Rational.ZERO
        val v = try {
            Evaluator().eval(Parser.parseExpression(text.replace(',', '.')))
        } catch (e: MathError) {
            throw MathError("$name: ${e.message}")
        }
        return (v as? Value.Exact)?.r ?: throw MathError(
            tr("$name must be an exact number, for example 2 or 1/3", "$name muss eine exakte Zahl sein, zum Beispiel 2 oder 1/3")
        )
    }
}

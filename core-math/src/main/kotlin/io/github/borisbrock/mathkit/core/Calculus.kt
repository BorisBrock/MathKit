package io.github.borisbrock.mathkit.core

import kotlin.math.abs

/** Small helpers to build expression trees. Negative numbers become Neg(Num), which prints well. */
internal object E {
    fun num(r: Rational): Expr = when {
        r.signum < 0 -> Expr.Neg(num(-r))
        r.isInteger -> Expr.Num(r, r.num.toString())
        else -> Expr.Bin(Op.DIV, Expr.Num(Rational.of(r.num)), Expr.Num(Rational.of(r.den)))
    }

    fun num(n: Long) = num(Rational.of(n))
    val ZERO = num(0)
    val ONE = num(1)
    val X = Expr.Var("x")

    fun add(a: Expr, b: Expr) = Expr.Bin(Op.ADD, a, b)
    fun sub(a: Expr, b: Expr) = Expr.Bin(Op.SUB, a, b)
    fun mul(a: Expr, b: Expr) = Expr.Bin(Op.MUL, a, b)
    fun div(a: Expr, b: Expr) = Expr.Bin(Op.DIV, a, b)
    fun pow(a: Expr, b: Expr) = Expr.Bin(Op.POW, a, b)
    fun call(fn: Fn, a: Expr) = Expr.Call(fn, a)
    fun neg(a: Expr) = Expr.Neg(a)
}

/** The exact value of an expression without x, or null. */
internal fun Expr.exactValue(): Rational? = try {
    if (uses("x")) null else (Evaluator(AngleUnit.RADIANS).eval(this) as? Value.Exact)?.r
} catch (e: MathError) {
    null
} catch (e: ArithmeticException) {
    null
}

/** Rule-based tidying of expression trees, so derivatives read the way they are written by hand. */
object Simplifier {

    fun simplify(e: Expr): Expr {
        var cur = e
        // A few passes settle nested rules such as 2 × (3 × x).
        repeat(4) {
            val next = step(cur)
            if (next == cur) return cur
            cur = next
        }
        return cur
    }

    private fun isNum(e: Expr, v: Long) = e.exactValue() == Rational.of(v) && e !is Expr.Var

    private fun step(e: Expr): Expr {
        val s = when (e) {
            is Expr.Neg -> E.neg(step(e.arg))
            is Expr.Bin -> Expr.Bin(e.op, step(e.left), step(e.right))
            is Expr.Call -> Expr.Call(e.fn, step(e.arg))
            else -> e
        }
        // Fold anything without x that has an exact value.
        if (s !is Expr.Num && !s.uses("x")) {
            val v = s.exactValue()
            if (v != null && s.isNumeric()) return E.num(v)
        }
        return when (s) {
            is Expr.Neg -> when (val a = s.arg) {
                is Expr.Neg -> a.arg
                else -> if (isNum(a, 0)) E.ZERO else s
            }
            is Expr.Call -> when {
                s.fn == Fn.LN && s.arg == Expr.Const("e") -> E.ONE
                else -> s
            }
            is Expr.Bin -> bin(s)
            else -> s
        }
    }

    private fun isPoly(e: Expr) = e.uses("x") && Algebra.polynomial(e, Evaluator(AngleUnit.RADIANS)) != null

    /** True when every leaf is a number (constants such as π stay symbolic). */
    private fun Expr.isNumeric(): Boolean = when (this) {
        is Expr.Num -> true
        is Expr.Const, is Expr.Var -> false
        is Expr.Neg -> arg.isNumeric()
        is Expr.Bin -> left.isNumeric() && right.isNumeric()
        is Expr.Call -> false
        is Expr.Factorial -> arg.isNumeric()
        is Expr.Percent -> arg.isNumeric()
    }

    private fun bin(b: Expr.Bin): Expr {
        val l = b.left
        val r = b.right
        return when (b.op) {
            Op.ADD -> when {
                isNum(l, 0) -> r
                isNum(r, 0) -> l
                r is Expr.Neg -> E.sub(l, r.arg)
                l is Expr.Neg && r !is Expr.Neg -> E.sub(r, l.arg)
                else -> b
            }
            Op.SUB -> when {
                isNum(r, 0) -> l
                isNum(l, 0) -> E.neg(r)
                l == r -> E.ZERO
                r is Expr.Neg -> E.add(l, r.arg)
                else -> b
            }
            Op.MUL -> when {
                isNum(l, 0) || isNum(r, 0) -> E.ZERO
                isNum(l, 1) -> r
                isNum(r, 1) -> l
                isNum(l, -1) -> E.neg(r)
                isNum(r, -1) -> E.neg(l)
                l is Expr.Neg -> E.neg(E.mul(l.arg, r))
                r is Expr.Neg -> E.neg(E.mul(l, r.arg))
                // Numbers go in front: x × 3 → 3x.
                r.isNumeric() && !l.isNumeric() -> E.mul(r, l)
                // 2 × (3 × x) → 6x
                l.isNumeric() && r is Expr.Bin && r.op == Op.MUL && r.left.isNumeric() ->
                    E.mul(E.num(l.exactValue()!! * r.left.exactValue()!!), r.right)
                // Polynomial factors go in front too: cos(x^2) × 2x → 2x × cos(x^2).
                isPoly(r) && !isPoly(l) -> E.mul(r, l)
                else -> b
            }
            Op.DIV -> when {
                isNum(r, 1) -> l
                isNum(l, 0) -> E.ZERO
                l == r -> E.ONE
                l is Expr.Neg -> E.neg(E.div(l.arg, r))
                // (a × f) / c → (a/c) × f, and f / c → (1/c) × f
                r.isNumeric() && l is Expr.Bin && l.op == Op.MUL && l.left.isNumeric() ->
                    E.mul(E.num(l.left.exactValue()!! / r.exactValue()!!), l.right)
                r.isNumeric() && !l.isNumeric() && r.exactValue() != null -> E.mul(E.num(r.exactValue()!!.reciprocal()), l)
                else -> b
            }
            Op.POW -> when {
                isNum(r, 1) -> l
                isNum(r, 0) -> E.ONE
                else -> b
            }
        }
    }

    /** Readable text: polynomials in standard form, everything else tidied. */
    fun pretty(e: Expr): String {
        val s = simplify(e)
        Algebra.polynomial(s, Evaluator(AngleUnit.RADIANS))?.let { return it.format() }
        return Printer.printWithSlash(s)
    }
}

/** Differentiation with the rules taught at school, explained step by step. */
object Derivative {

    fun of(e: Expr): Expr = Simplifier.simplify(d(e))

    private fun d(e: Expr): Expr {
        if (!e.uses("x")) return E.ZERO
        return when (e) {
            is Expr.Var -> E.ONE
            is Expr.Neg -> E.neg(d(e.arg))
            is Expr.Percent -> E.div(d(e.arg), E.num(100))
            is Expr.Bin -> when (e.op) {
                Op.ADD -> E.add(d(e.left), d(e.right))
                Op.SUB -> E.sub(d(e.left), d(e.right))
                Op.MUL -> when {
                    !e.left.uses("x") -> E.mul(e.left, d(e.right))
                    !e.right.uses("x") -> E.mul(e.right, d(e.left))
                    else -> E.add(E.mul(d(e.left), e.right), E.mul(e.left, d(e.right)))
                }
                Op.DIV -> when {
                    !e.right.uses("x") -> E.div(d(e.left), e.right)
                    else -> E.div(
                        E.sub(E.mul(d(e.left), e.right), E.mul(e.left, d(e.right))),
                        E.pow(e.right, E.num(2)),
                    )
                }
                Op.POW -> when {
                    !e.right.uses("x") -> {
                        val n = e.right
                        val nMinus1 = n.exactValue()?.let { E.num(it - Rational.ONE) } ?: E.sub(n, E.ONE)
                        chain(E.mul(n, E.pow(e.left, nMinus1)), e.left)
                    }
                    !e.left.uses("x") -> chain(E.mul(e, E.call(Fn.LN, e.left)), e.right)
                    else -> {
                        // f^g = e^(g ln f): f^g × (g' ln f + g f' / f)
                        val f = e.left
                        val g = e.right
                        E.mul(e, E.add(E.mul(d(g), E.call(Fn.LN, f)), E.div(E.mul(g, d(f)), f)))
                    }
                }
            }
            is Expr.Call -> {
                val u = e.arg
                val outer: Expr = when (e.fn) {
                    Fn.SIN -> E.call(Fn.COS, u)
                    Fn.COS -> E.neg(E.call(Fn.SIN, u))
                    Fn.TAN -> E.div(E.ONE, E.pow(E.call(Fn.COS, u), E.num(2)))
                    Fn.ASIN -> E.div(E.ONE, E.call(Fn.SQRT, E.sub(E.ONE, E.pow(u, E.num(2)))))
                    Fn.ACOS -> E.neg(E.div(E.ONE, E.call(Fn.SQRT, E.sub(E.ONE, E.pow(u, E.num(2))))))
                    Fn.ATAN -> E.div(E.ONE, E.add(E.ONE, E.pow(u, E.num(2))))
                    Fn.SQRT -> E.div(E.ONE, E.mul(E.num(2), E.call(Fn.SQRT, u)))
                    Fn.CBRT -> E.div(E.ONE, E.mul(E.num(3), E.pow(E.call(Fn.CBRT, u), E.num(2))))
                    Fn.LN -> E.div(E.ONE, u)
                    Fn.LOG -> E.div(E.ONE, E.mul(u, E.call(Fn.LN, E.num(10))))
                    Fn.EXP -> e
                    Fn.ABS -> E.div(u, E.call(Fn.ABS, u))
                }
                chain(outer, u)
            }
            is Expr.Factorial -> throw MathError(tr("The factorial has no derivative", "Die Fakultät hat keine Ableitung"))
            else -> E.ZERO
        }
    }

    /** outer'(u) × u', leaving out "× 1" when u is just x. */
    private fun chain(outer: Expr, u: Expr): Expr = if (u == E.X) outer else E.mul(outer, d(u))

    fun steps(e: Expr): List<Step> {
        val steps = mutableListOf<Step>()
        steps += Step(tr("Differentiate", "Ableiten"), "f(x) = " + Simplifier.pretty(e))
        val terms = termsOf(e)
        if (terms.size > 1) {
            steps += Step(tr("Sum rule: differentiate each term on its own", "Summenregel: jeden Summanden einzeln ableiten"), "")
            for ((negative, t) in terms) steps += termStep(t, negative)
        } else {
            steps += termStep(e, false, detailed = true)
        }
        steps += Step(tr("Simplify", "Vereinfachen"), "f′(x) = " + Simplifier.pretty(of(e)))
        return steps
    }

    private fun termsOf(e: Expr, negative: Boolean = false): List<Pair<Boolean, Expr>> = when {
        e is Expr.Bin && e.op == Op.ADD -> termsOf(e.left, negative) + termsOf(e.right, negative)
        e is Expr.Bin && e.op == Op.SUB -> termsOf(e.left, negative) + termsOf(e.right, !negative)
        e is Expr.Neg -> termsOf(e.arg, !negative)
        else -> listOf(negative to e)
    }

    private fun termStep(t: Expr, negative: Boolean, detailed: Boolean = false): Step {
        val term = Simplifier.pretty(t)
        val result = Simplifier.pretty(of(t))
        val sign = if (negative) "−" else ""
        val math = "$sign($term)′ = $sign" + if (negative && result.contains(' ')) "($result)" else result
        val rule = ruleFor(t)
        if (!detailed) return Step(rule, math)
        return when {
            t is Expr.Bin && t.op == Op.MUL && t.left.uses("x") && t.right.uses("x") -> Step(
                rule,
                "u = ${Simplifier.pretty(t.left)}, v = ${Simplifier.pretty(t.right)}\n" +
                    "u′ = ${Simplifier.pretty(of(t.left))}, v′ = ${Simplifier.pretty(of(t.right))}\n" + math,
            )
            t is Expr.Bin && t.op == Op.DIV && t.right.uses("x") -> Step(
                rule,
                "u = ${Simplifier.pretty(t.left)}, v = ${Simplifier.pretty(t.right)}\n" +
                    "u′ = ${Simplifier.pretty(of(t.left))}, v′ = ${Simplifier.pretty(of(t.right))}\n" + math,
            )
            else -> Step(rule, math)
        }
    }

    private fun ruleFor(t: Expr): String {
        val inner = innerOf(t)
        if (inner != null && inner != E.X && inner.uses("x")) {
            return tr("Chain rule: outer derivative × inner derivative", "Kettenregel: äußere Ableitung × innere Ableitung")
        }
        return when {
            !t.uses("x") -> tr("A constant has derivative 0", "Eine Konstante hat die Ableitung 0")
            t is Expr.Bin && t.op == Op.MUL && t.left.uses("x") && t.right.uses("x") -> tr("Product rule: (uv)′ = u′v + uv′", "Produktregel: (uv)′ = u′v + uv′")
            t is Expr.Bin && t.op == Op.DIV && t.right.uses("x") -> tr("Quotient rule: (u/v)′ = (u′v − uv′) / v²", "Quotientenregel: (u/v)′ = (u′v − uv′) / v²")
            t is Expr.Bin && (t.op == Op.MUL || t.op == Op.DIV) -> {
                val f = if (t.left.uses("x")) t.left else t.right
                val r = ruleFor(f)
                tr("Factor rule: the constant stays. ", "Faktorregel: der konstante Faktor bleibt. ") + r
            }
            t is Expr.Bin && t.op == Op.POW && t.left == E.X -> tr("Power rule: (xⁿ)′ = n·xⁿ⁻¹", "Potenzregel: (xⁿ)′ = n·xⁿ⁻¹")
            t is Expr.Bin && t.op == Op.POW && !t.left.uses("x") -> tr("Exponential function: (aˣ)′ = aˣ · ln a", "Exponentialfunktion: (aˣ)′ = aˣ · ln a")
            t == E.X -> tr("(x)′ = 1", "(x)′ = 1")
            t is Expr.Call -> tr("Derivative of ${t.fn.id}", "Ableitung von ${t.fn.id}")
            else -> tr("Derivative", "Ableitung")
        }
    }

    /** The inner function of a chain, for example x^2 in sin(x^2). */
    private fun innerOf(t: Expr): Expr? = when {
        t is Expr.Call -> t.arg
        t is Expr.Bin && t.op == Op.POW && !t.right.uses("x") -> t.left
        t is Expr.Bin && t.op == Op.POW && !t.left.uses("x") -> t.right.takeIf { it != E.X }
        else -> null
    }
}

/** Antiderivatives for the functions met at school, and numeric integration for the rest. */
object Integral {

    /** An antiderivative, or null when there is no rule for this expression. */
    fun antiderivative(e: Expr): Expr? = integrate(e)?.let { Simplifier.simplify(it) }

    private fun integrate(e: Expr): Expr? {
        if (!e.uses("x")) return E.mul(e, E.X)
        Algebra.polynomial(e, Evaluator(AngleUnit.RADIANS))?.let { p -> return polyIntegral(p) }
        return when (e) {
            is Expr.Neg -> integrate(e.arg)?.let { E.neg(it) }
            is Expr.Bin -> when (e.op) {
                Op.ADD -> integrate(e.left)?.let { l -> integrate(e.right)?.let { r -> E.add(l, r) } }
                Op.SUB -> integrate(e.left)?.let { l -> integrate(e.right)?.let { r -> E.sub(l, r) } }
                Op.MUL -> when {
                    !e.left.uses("x") -> integrate(e.right)?.let { E.mul(e.left, it) }
                    !e.right.uses("x") -> integrate(e.left)?.let { E.mul(e.right, it) }
                    else -> null
                }
                Op.DIV -> when {
                    !e.right.uses("x") -> integrate(e.left)?.let { E.div(it, e.right) }
                    !e.left.uses("x") -> linear(e.right)?.let { (a, _) ->
                        // c / (ax + b) → (c/a) ln|ax + b|
                        E.mul(E.div(e.left, E.num(a)), E.call(Fn.LN, E.call(Fn.ABS, e.right)))
                    } ?: powerOfLinear(e.right)?.let { (base, n) ->
                        // c / (ax + b)^n = c × (ax + b)^(−n)
                        integrate(E.mul(e.left, E.pow(base, E.num(-n))))
                    }
                    else -> null
                }
                Op.POW -> when {
                    !e.right.uses("x") -> {
                        val n = e.right.exactValue() ?: return null
                        val (a, _) = linear(e.left) ?: return null
                        if (n == -Rational.ONE) E.div(E.call(Fn.LN, E.call(Fn.ABS, e.left)), E.num(a))
                        else E.div(E.pow(e.left, E.num(n + Rational.ONE)), E.num(a * (n + Rational.ONE)))
                    }
                    !e.left.uses("x") -> {
                        val (a, _) = linear(e.right) ?: return null
                        // e^(ax+b) / a, and b^(ax+c) / (a ln b)
                        if (e.left == Expr.Const("e")) E.div(e, E.num(a))
                        else E.div(e, E.mul(E.num(a), E.call(Fn.LN, e.left)))
                    }
                    else -> null
                }
            }
            is Expr.Call -> {
                val u = e.arg
                val (a, _) = linear(u) ?: return null
                val ka = E.num(a)
                when (e.fn) {
                    Fn.SIN -> E.neg(E.div(E.call(Fn.COS, u), ka))
                    Fn.COS -> E.div(E.call(Fn.SIN, u), ka)
                    Fn.EXP -> E.div(e, ka)
                    Fn.SQRT -> E.div(E.mul(E.num(Rational.of(2, 3)), E.pow(u, E.num(Rational.of(3, 2)))), ka)
                    else -> null
                }
            }
            is Expr.Var -> E.div(E.pow(E.X, E.num(2)), E.num(2))
            else -> null
        }
    }

    private fun polyIntegral(p: Poly): Expr {
        val q = Poly.of(listOf(Rational.ZERO) + p.c.mapIndexed { i, k -> k / Rational.of(i + 1L) })
        return Parser.parseExpression(q.format())
    }

    /** a and b when e is a·x + b with exact a ≠ 0. */
    private fun linear(e: Expr): Pair<Rational, Rational>? = try {
        val f = Linearizer(Evaluator(AngleUnit.RADIANS)).linearize(e)
        val a = (f.a as? Value.Exact)?.r
        val b = (f.b as? Value.Exact)?.r
        if (a == null || b == null || a.isZero) null else a to b
    } catch (ex: NotLinearException) {
        null
    } catch (ex: MathError) {
        null
    }

    private fun powerOfLinear(e: Expr): Pair<Expr, Rational>? {
        if (e !is Expr.Bin || e.op != Op.POW) return null
        val n = e.right.exactValue() ?: return null
        linear(e.left) ?: return null
        return e.left to n
    }

    fun steps(e: Expr, f: Expr): List<Step> {
        val steps = mutableListOf<Step>()
        steps += Step(tr("Integrate", "Integrieren"), "∫ " + Simplifier.pretty(e) + " dx")
        val terms = sumTerms(e)
        if (terms.size > 1) {
            steps += Step(tr("Integrate each term on its own", "Jeden Summanden einzeln integrieren"), "")
            for ((negative, t) in terms) {
                val ft = antiderivative(t) ?: continue
                val sign = if (negative) "−" else ""
                steps += Step(ruleFor(t), "$sign∫ ${Simplifier.pretty(t)} dx = $sign" + Simplifier.pretty(ft).let { if (negative && it.contains(' ')) "($it)" else it })
            }
        } else {
            steps += Step(ruleFor(e), "∫ ${Simplifier.pretty(e)} dx = ${Simplifier.pretty(f)}")
        }
        steps += Step(tr("Add the constant of integration", "Die Integrationskonstante addieren"), "F(x) = ${Simplifier.pretty(f)} + C")
        return steps
    }

    private fun sumTerms(e: Expr, negative: Boolean = false): List<Pair<Boolean, Expr>> = when {
        e is Expr.Bin && e.op == Op.ADD -> sumTerms(e.left, negative) + sumTerms(e.right, negative)
        e is Expr.Bin && e.op == Op.SUB -> sumTerms(e.left, negative) + sumTerms(e.right, !negative)
        else -> listOf(negative to e)
    }

    private fun ruleFor(t: Expr): String = when {
        !t.uses("x") -> tr("A constant c integrates to c·x", "Eine Konstante c wird zu c·x")
        Algebra.polynomial(t, Evaluator(AngleUnit.RADIANS)) != null -> tr("Power rule: ∫xⁿ dx = xⁿ⁺¹/(n + 1)", "Potenzregel: ∫xⁿ dx = xⁿ⁺¹/(n + 1)")
        t is Expr.Bin && t.op == Op.DIV && !t.left.uses("x") -> tr("∫ 1/x dx = ln|x|", "∫ 1/x dx = ln|x|")
        t is Expr.Call && t.arg != E.X -> tr("Linear substitution: divide by the inner derivative", "Lineare Substitution: durch die innere Ableitung teilen")
        t is Expr.Call -> tr("Antiderivative of ${t.fn.id}", "Stammfunktion von ${t.fn.id}")
        else -> tr("Basic antiderivative", "Grundintegral")
    }

    /** Adaptive Simpson rule. Throws when the function is not defined somewhere on [a, b]. */
    fun numeric(f: (Double) -> Double, a: Double, b: Double): Double {
        if (a == b) return 0.0
        if (a > b) return -numeric(f, b, a)
        val fa = f(a)
        val fb = f(b)
        val m = (a + b) / 2
        val fm = f(m)
        checkFinite(fa, a); checkFinite(fb, b); checkFinite(fm, m)
        val whole = (b - a) / 6 * (fa + 4 * fm + fb)
        return simpson(f, a, b, fa, fm, fb, whole, 1e-10 * maxOf(1.0, abs(whole)), 40)
    }

    private fun simpson(f: (Double) -> Double, a: Double, b: Double, fa: Double, fm: Double, fb: Double, whole: Double, eps: Double, depth: Int): Double {
        val m = (a + b) / 2
        val lm = (a + m) / 2
        val rm = (m + b) / 2
        val flm = f(lm)
        val frm = f(rm)
        checkFinite(flm, lm); checkFinite(frm, rm)
        val left = (m - a) / 6 * (fa + 4 * flm + fm)
        val right = (b - m) / 6 * (fm + 4 * frm + fb)
        val delta = left + right - whole
        if (depth <= 0) {
            if (abs(delta) > 1e-3 * maxOf(1.0, abs(whole))) throw MathError(diverges())
            return left + right + delta / 15
        }
        if (abs(delta) <= 15 * eps) return left + right + delta / 15
        return simpson(f, a, m, fa, flm, fm, left, eps / 2, depth - 1) + simpson(f, m, b, fm, frm, fb, right, eps / 2, depth - 1)
    }

    private fun checkFinite(y: Double, x: Double) {
        if (!y.isFinite()) {
            throw MathError(
                tr(
                    "The function is not defined at x = ${geo(x)}, so this integral cannot be computed",
                    "Die Funktion ist bei x = ${geo(x)} nicht definiert, also lässt sich dieses Integral nicht berechnen",
                )
            )
        }
    }

    private fun diverges() = tr("This integral does not converge", "Dieses Integral konvergiert nicht")
}

/** Limits: exact for rational functions (cancel and insert), numeric otherwise. */
object Limit {

    /** Where x goes: a number, or ±∞. */
    sealed interface Target {
        data class At(val x: Rational?, val approx: Double, val text: String) : Target
        data class Infinity(val positive: Boolean) : Target
    }

    fun parseTarget(text: String): Target {
        val t = text.trim().lowercase().replace(" ", "")
        return when (t) {
            "∞", "+∞", "inf", "+inf", "infinity", "unendlich" -> Target.Infinity(true)
            "-∞", "−∞", "-inf", "−inf", "-infinity", "−infinity", "-unendlich", "−unendlich" -> Target.Infinity(false)
            else -> {
                if (t.isEmpty()) throw MathError(tr("Enter where x goes, for example 0 or ∞", "Angeben, wogegen x geht, zum Beispiel 0 oder ∞"))
                val v = Evaluator(AngleUnit.RADIANS).eval(Parser.parseExpression(t.replace(',', '.')))
                Target.At((v as? Value.Exact)?.r, v.toDouble(), NumberFormat.exact(v))
            }
        }
    }

    data class Result(val text: String, val steps: List<Step>)

    fun compute(e: Expr, target: Target): Result {
        val steps = mutableListOf<Step>()
        val targetText = when (target) {
            is Target.At -> target.text
            is Target.Infinity -> if (target.positive) "∞" else "−∞"
        }
        steps += Step(tr("Find the limit", "Den Grenzwert bestimmen"), "lim x→$targetText  ${Simplifier.pretty(e)}")
        rational(e)?.let { (num, den) -> exactRational(num, den, target, steps)?.let { return Result(it, steps) } }
        return numericLimit(e, target, steps)
    }

    private fun rational(e: Expr): Pair<Poly, Poly>? {
        val ev = Evaluator(AngleUnit.RADIANS)
        Algebra.polynomial(e, ev)?.let { return it to Poly.ONE }
        if (e is Expr.Bin && e.op == Op.DIV) {
            val n = Algebra.polynomial(e.left, ev) ?: return null
            val d = Algebra.polynomial(e.right, ev) ?: return null
            if (d.isZero) return null
            return n to d
        }
        return null
    }

    private fun exactRational(n0: Poly, d0: Poly, target: Target, steps: MutableList<Step>): String? {
        var n = n0
        var d = d0
        when (target) {
            is Target.Infinity -> {
                val sign = if (target.positive) 1 else -1
                val dn = n.degree
                val dd = d.degree
                if (n.isZero) return "0"
                steps += Step(
                    tr("Compare the highest powers: degree $dn above, degree $dd below", "Höchste Potenzen vergleichen: Grad $dn oben, Grad $dd unten"),
                    "",
                )
                return when {
                    dn < dd -> "0".also { steps += Step(tr("The denominator grows faster, so the limit is 0", "Der Nenner wächst schneller, also ist der Grenzwert 0"), "→ 0") }
                    dn == dd -> NumberFormat.fraction(n.lead / d.lead).also {
                        steps += Step(tr("Same degree: the limit is the ratio of the leading coefficients", "Gleicher Grad: der Grenzwert ist der Quotient der Leitkoeffizienten"), "→ ${NumberFormat.fraction(n.lead)} / ${NumberFormat.fraction(d.lead)} = $it")
                    }
                    else -> {
                        val s = n.lead.signum * d.lead.signum * (if ((dn - dd) % 2 == 1) sign else 1)
                        (if (s > 0) "∞" else "−∞").also {
                            steps += Step(tr("The numerator grows faster, so there is no finite limit", "Der Zähler wächst schneller, also gibt es keinen endlichen Grenzwert"), "→ $it")
                        }
                    }
                }
            }
            is Target.At -> {
                val a = target.x ?: return null
                val nd = d.eval(a)
                if (!nd.isZero) {
                    val v = n.eval(a) / nd
                    steps += Step(tr("The function is defined there: insert x = ${target.text}", "Die Funktion ist dort definiert: x = ${target.text} einsetzen"), "→ " + NumberFormat.fraction(v))
                    return NumberFormat.fraction(v)
                }
                if (!n.eval(a).isZero) return null // a pole: the numeric part tells the sides apart
                steps += Step(tr("Inserting x = ${target.text} gives 0/0", "Einsetzen von x = ${target.text} ergibt 0/0"), "")
                val factor = Poly.of(listOf(-a, Rational.ONE))
                while (n.eval(a).isZero && d.eval(a).isZero && !d.isZero) {
                    n = n.divRem(factor).first
                    d = d.divRem(factor).first
                }
                val simplified = if (d == Poly.ONE) n.format() else "(${n.format()}) / (${d.format()})"
                steps += Step(tr("Factor and cancel (${factor.format()})", "Faktorisieren und (${factor.format()}) kürzen"), simplified)
                val dv = d.eval(a)
                if (dv.isZero) return null
                val v = n.eval(a) / dv
                steps += Step(tr("Now insert x = ${target.text}", "Jetzt x = ${target.text} einsetzen"), "→ " + NumberFormat.fraction(v))
                return NumberFormat.fraction(v)
            }
        }
    }

    private fun numericLimit(e: Expr, target: Target, steps: MutableList<Step>): Result {
        val f = PlotFunction.of(e)
        fun side(points: List<Double>): Double? {
            val ys = points.map { f(it) }
            val last = ys.takeLast(3)
            if (last.any { it.isNaN() }) return null
            if (last.all { it.isInfinite() } || last.all { abs(it) > 1e12 }) return if (last.last() > 0) Double.POSITIVE_INFINITY else Double.NEGATIVE_INFINITY
            val (y1, y2, y3) = last
            if (abs(y3) > 1e8 && abs(y3) > 10 * abs(y2) && abs(y2) > 3 * abs(y1)) return if (y3 > 0) Double.POSITIVE_INFINITY else Double.NEGATIVE_INFINITY
            val tol = 1e-6 * maxOf(1.0, abs(y3))
            return if (abs(y3 - y2) <= tol && abs(y2 - y1) <= 10 * tol) y3 else null
        }
        val value: Double? = when (target) {
            is Target.Infinity -> {
                val s = if (target.positive) 1.0 else -1.0
                side((4..14).map { s * Math.pow(10.0, it.toDouble()) })
            }
            is Target.At -> {
                val a = target.approx
                val direct = f(a)
                val hs = (3..9).map { Math.pow(10.0, -it.toDouble()) }
                val left = side(hs.map { a - it })
                val right = side(hs.map { a + it })
                when {
                    left != null && right != null && sameLimit(left, right) -> right
                    left != null && right != null -> {
                        steps += Step(
                            tr("The limits from the left and right differ", "Links- und rechtsseitiger Grenzwert sind verschieden"),
                            "x → ${target.text}⁻: ${text(left)},   x → ${target.text}⁺: ${text(right)}",
                        )
                        return Result(tr("Does not exist", "Existiert nicht"), steps)
                    }
                    direct.isFinite() -> direct
                    else -> left ?: right
                }
            }
        }
        if (value == null) {
            steps += Step(tr("The values do not settle on one number", "Die Werte nähern sich keiner Zahl an"), "")
            return Result(tr("Does not exist", "Existiert nicht"), steps)
        }
        steps += Step(
            tr("Approach the point from both sides with ever closer values of x", "Sich der Stelle von beiden Seiten mit immer näheren x-Werten nähern"),
            "→ " + text(value),
        )
        return Result(text(value), steps)
    }

    private fun sameLimit(a: Double, b: Double) = if (a.isInfinite() || b.isInfinite()) a == b else abs(a - b) <= 1e-5 * maxOf(1.0, abs(a))

    private fun text(v: Double): String = when {
        v == Double.POSITIVE_INFINITY -> "∞"
        v == Double.NEGATIVE_INFINITY -> "−∞"
        else -> {
            val r = Math.rint(v)
            if (abs(v - r) < 1e-7) NumberFormat.decimal(r) else "≈ " + geo(v)
        }
    }
}

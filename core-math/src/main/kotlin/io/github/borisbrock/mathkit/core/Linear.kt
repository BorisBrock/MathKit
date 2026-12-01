package io.github.borisbrock.mathkit.core

/** a·x + b, with exact or approximate coefficients. */
data class LinearForm(val a: Value, val b: Value) {
    val hasX: Boolean get() = !a.isZero

    operator fun plus(o: LinearForm) = LinearForm(a + o.a, b + o.b)
    operator fun minus(o: LinearForm) = LinearForm(a - o.a, b - o.b)
    operator fun unaryMinus() = LinearForm(-a, -b)
    fun scale(k: Value) = LinearForm(a * k, b * k)

    /** Readable form such as "2x + 3", "−x", "4" or "0". */
    fun format(variable: String = "x"): String {
        val parts = mutableListOf<String>()
        if (!a.isZero) parts += coefficient(a) + variable
        if (!b.isZero || parts.isEmpty()) {
            val text = NumberFormat.exact(b)
            parts += if (parts.isEmpty()) text
            else if (text.startsWith("−")) "− " + text.removePrefix("−") else "+ $text"
        }
        return parts.joinToString(" ")
    }

    companion object {
        fun constant(v: Value) = LinearForm(Value.of(0), v)
        val X = LinearForm(Value.of(1), Value.of(0))

        fun coefficient(a: Value): String {
            val t = NumberFormat.exact(a)
            return when {
                t == "1" -> ""
                t == "−1" -> "−"
                a is Value.Exact && !a.r.isInteger -> "($t)"
                else -> t
            }
        }
    }
}

class NotLinearException : Exception()

/** Converts an expression into a·x + b, or throws [NotLinearException] when x appears non-linearly. */
class Linearizer(private val evaluator: Evaluator, private val variable: String = "x") {

    fun linearize(e: Expr): LinearForm {
        if (!e.uses(variable)) return LinearForm.constant(evaluator.eval(e))
        return when (e) {
            is Expr.Var -> LinearForm.X
            is Expr.Neg -> -linearize(e.arg)
            is Expr.Bin -> when (e.op) {
                Op.ADD -> linearize(e.left) + linearize(e.right)
                Op.SUB -> linearize(e.left) - linearize(e.right)
                Op.MUL -> {
                    val l = linearize(e.left)
                    val r = linearize(e.right)
                    when {
                        !l.hasX -> r.scale(l.b)
                        !r.hasX -> l.scale(r.b)
                        else -> throw NotLinearException()
                    }
                }
                Op.DIV -> {
                    if (e.right.uses(variable)) throw NotLinearException()
                    val d = evaluator.eval(e.right)
                    if (d.isZero) throw MathError(divisionByZero())
                    linearize(e.left).scale(Value.of(1) / d)
                }
                Op.POW -> {
                    if (e.right.uses(variable)) throw NotLinearException()
                    when (evaluator.eval(e.right)) {
                        Value.of(1) -> linearize(e.left)
                        Value.of(0) -> LinearForm.constant(Value.of(1))
                        else -> throw NotLinearException()
                    }
                }
            }
            is Expr.Percent -> linearize(e.arg).scale(Value.Exact(Rational.of(1, 100)))
            else -> throw NotLinearException()
        }
    }
}

/** One line of a worked solution: what was done, and the result. */
data class Step(val explanation: String, val math: String)

sealed interface LinearSolution {
    data class Unique(val x: Value) : LinearSolution
    data object None : LinearSolution
    data object All : LinearSolution
}

data class SolvedEquation(val solution: LinearSolution, val steps: List<Step>)

/** Solves a linear equation in x and explains each step the way a teacher would. */
object LinearSolver {

    fun solve(left: Expr, right: Expr, evaluator: Evaluator): SolvedEquation {
        val lin = Linearizer(evaluator)
        val l = lin.linearize(left)
        val r = lin.linearize(right)
        val steps = mutableListOf<Step>()
        val original = Printer.print(left) + " = " + Printer.print(right)
        steps += Step(tr("Start with the equation", "Ausgangsgleichung"), original)

        var cur = l to r
        fun show() = cur.first.format() + " = " + cur.second.format()

        if (show() != original) steps += Step(tr("Simplify both sides", "Beide Seiten vereinfachen"), show())

        // 1. Collect the x terms on the left.
        if (r.hasX) {
            val t = r.a
            cur = (cur.first - LinearForm(t, Value.of(0))) to (cur.second - LinearForm(t, Value.of(0)))
            steps += Step(moveText(t, isX = true), show())
        }
        // 2. Collect the constants on the right.
        if (!cur.first.b.isZero) {
            val c = cur.first.b
            cur = (cur.first - LinearForm.constant(c)) to (cur.second - LinearForm.constant(c))
            steps += Step(moveText(c, isX = false), show())
        }
        val a = cur.first.a
        val b = cur.second.b
        if (a.isZero) {
            return if (b.isZero) {
                steps += Step(tr("Both sides are always equal, so every x is a solution", "Beide Seiten sind immer gleich, also ist jedes x eine Lösung"), "0 = 0")
                SolvedEquation(LinearSolution.All, steps)
            } else {
                steps += Step(tr("This is never true, so there is no solution", "Das ist nie wahr, also gibt es keine Lösung"), "0 = " + NumberFormat.exact(b))
                SolvedEquation(LinearSolution.None, steps)
            }
        }
        // 3. Divide by the coefficient of x.
        val x = b / a
        if (a != Value.of(1)) {
            val text = if (a == Value.of(-1)) tr("Multiply both sides by −1", "Beide Seiten mit −1 multiplizieren")
            else tr("Divide both sides by ${NumberFormat.exact(a)}", "Beide Seiten durch ${NumberFormat.exact(a)} teilen")
            steps += Step(text, "x = " + NumberFormat.exact(x))
        }
        return SolvedEquation(LinearSolution.Unique(x), steps)
    }

    private fun moveText(v: Value, isX: Boolean): String {
        val negative = v.toDouble() < 0
        val magnitude = if (negative) -v else v
        val term = if (isX) LinearForm.coefficient(magnitude) + "x" else NumberFormat.exact(magnitude)
        return if (negative) tr("Add $term to both sides", "Auf beiden Seiten $term addieren") else tr("Subtract $term from both sides", "Auf beiden Seiten $term subtrahieren")
    }
}

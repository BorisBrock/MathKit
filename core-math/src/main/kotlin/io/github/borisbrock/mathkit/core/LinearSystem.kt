package io.github.borisbrock.mathkit.core

/** One linear equation in several unknowns: Σ coefficients[v]·v = rhs. */
data class LinearRow(val coefficients: Map<String, Value>, val rhs: Value) {

    fun coefficient(v: String): Value = coefficients[v] ?: ZERO

    operator fun minus(o: LinearRow): LinearRow {
        val names = coefficients.keys + o.coefficients.keys
        return LinearRow(names.associateWith { coefficient(it) - o.coefficient(it) }, rhs - o.rhs)
    }

    fun scale(k: Value) = LinearRow(coefficients.mapValues { it.value * k }, rhs * k)

    /** "2x + 3y = 7", "y = 2", "0 = 5". */
    fun format(unknowns: List<String>): String {
        val parts = mutableListOf<String>()
        for (v in unknowns) {
            val c = coefficient(v)
            if (c.isZero) continue
            val negative = c.toDouble() < 0
            val term = LinearForm.coefficient(if (negative) -c else c) + v
            parts += when {
                parts.isEmpty() -> (if (negative) "−" else "") + term
                negative -> "− $term"
                else -> "+ $term"
            }
        }
        val left = if (parts.isEmpty()) "0" else parts.joinToString(" ")
        return left + " = " + NumberFormat.exact(rhs)
    }

    companion object {
        val ZERO: Value = Value.of(0)
    }
}

class SystemNotLinearException : Exception()

/** a·x + b·y + c·z + d for any set of unknowns. */
private class MultiLinear(val coefficients: Map<String, Value>, val constant: Value) {
    val isConstant get() = coefficients.values.all { it.isZero }

    operator fun plus(o: MultiLinear) = combine(o) { a, b -> a + b }
    operator fun minus(o: MultiLinear) = combine(o) { a, b -> a - b }
    fun scale(k: Value) = MultiLinear(coefficients.mapValues { it.value * k }, constant * k)

    private fun combine(o: MultiLinear, f: (Value, Value) -> Value): MultiLinear {
        val names = coefficients.keys + o.coefficients.keys
        val zero = Value.of(0)
        return MultiLinear(
            names.associateWith { f(coefficients[it] ?: zero, o.coefficients[it] ?: zero) },
            f(constant, o.constant),
        )
    }
}

private class MultiLinearizer(private val evaluator: Evaluator, private val unknowns: Set<String>) {

    fun linearize(e: Expr): MultiLinear {
        if (e.variables().none { it in unknowns }) return MultiLinear(emptyMap(), evaluator.eval(e))
        return when (e) {
            is Expr.Var -> MultiLinear(mapOf(e.name to Value.of(1)), Value.of(0))
            is Expr.Neg -> linearize(e.arg).scale(Value.of(-1))
            is Expr.Bin -> when (e.op) {
                Op.ADD -> linearize(e.left) + linearize(e.right)
                Op.SUB -> linearize(e.left) - linearize(e.right)
                Op.MUL -> {
                    val l = linearize(e.left)
                    val r = linearize(e.right)
                    when {
                        l.isConstant -> r.scale(l.constant)
                        r.isConstant -> l.scale(r.constant)
                        else -> throw SystemNotLinearException()
                    }
                }
                Op.DIV -> {
                    val d = linearize(e.right)
                    if (!d.isConstant) throw SystemNotLinearException()
                    if (d.constant.isZero) throw MathError(divisionByZero())
                    linearize(e.left).scale(Value.of(1) / d.constant)
                }
                Op.POW -> {
                    if (e.right.variables().any { it in unknowns }) throw SystemNotLinearException()
                    when (evaluator.eval(e.right)) {
                        Value.of(1) -> linearize(e.left)
                        Value.of(0) -> MultiLinear(emptyMap(), Value.of(1))
                        else -> throw SystemNotLinearException()
                    }
                }
            }
            is Expr.Percent -> linearize(e.arg).scale(Value.Exact(Rational.of(1, 100)))
            else -> throw SystemNotLinearException()
        }
    }
}

sealed interface SystemSolution {
    data class Unique(val values: Map<String, Value>) : SystemSolution
    data object None : SystemSolution
    data object Infinite : SystemSolution
}

data class SolvedSystem(val unknowns: List<String>, val rows: List<LinearRow>, val solution: SystemSolution, val steps: List<Step>)

/**
 * Solves systems of linear equations in x, y and z by elimination, and
 * explains every step the way it is taught: subtract a multiple of one
 * equation from another, divide to get a coefficient of 1, substitute back.
 */
object LinearSystemSolver {

    val UNKNOWNS = listOf("x", "y", "z")

    fun solve(equations: List<ParsedInput.Equation>, evaluator: Evaluator): SolvedSystem {
        val used = UNKNOWNS.filter { v -> equations.any { it.left.uses(v) || it.right.uses(v) } }
        if (used.isEmpty()) throw MathError(tr("A system needs unknowns: use x, y and z", "Ein Gleichungssystem braucht Unbekannte: x, y und z"))
        val lin = MultiLinearizer(evaluator, used.toSet())
        var rows = equations.map { eq ->
            val d = lin.linearize(eq.left) - lin.linearize(eq.right)
            LinearRow(d.coefficients, -d.constant)
        }
        val steps = mutableListOf<Step>()
        fun show() = rows.joinToString("\n") { it.format(used) }

        val original = equations.joinToString("\n") { Printer.print(it.left) + " = " + Printer.print(it.right) }
        steps += Step(tr("Start with the system", "Ausgangssystem"), original)
        if (show() != original) steps += Step(tr("Write each equation with the unknowns on the left", "Jede Gleichung mit den Unbekannten links schreiben"), show())

        var pivotRow = 0
        val pivotOf = mutableMapOf<String, Int>()
        for (v in used) {
            if (pivotRow >= rows.size) break
            // Prefer an equation where v has coefficient ±1: fewer fractions for the student.
            val candidates = (pivotRow until rows.size).filter { !rows[it].coefficient(v).isZero }
            if (candidates.isEmpty()) continue
            val best = candidates.firstOrNull { rows[it].coefficient(v).let { c -> c == Value.of(1) || c == Value.of(-1) } }
                ?: candidates.first()
            if (best != pivotRow) {
                rows = rows.toMutableList().also { val t = it[best]; it[best] = it[pivotRow]; it[pivotRow] = t }
                steps += Step(tr("Swap equations ${pivotRow + 1} and ${best + 1}", "Gleichungen ${pivotRow + 1} und ${best + 1} tauschen"), show())
            }
            // Eliminate v from every other equation.
            for (i in rows.indices) {
                if (i == pivotRow) continue
                val c = rows[i].coefficient(v)
                if (c.isZero) continue
                val k = c / rows[pivotRow].coefficient(v)
                rows = rows.toMutableList().also { it[i] = it[i] - it[pivotRow].scale(k) }
                steps += Step(eliminateText(k, pivotRow, i, v), show())
            }
            // Make the coefficient of v equal to 1.
            val a = rows[pivotRow].coefficient(v)
            if (a != Value.of(1)) {
                rows = rows.toMutableList().also { it[pivotRow] = it[pivotRow].scale(Value.of(1) / a) }
                val text = if (a == Value.of(-1)) tr("Multiply equation ${pivotRow + 1} by −1", "Gleichung ${pivotRow + 1} mit −1 multiplizieren")
                else tr("Divide equation ${pivotRow + 1} by ${NumberFormat.exact(a)}", "Gleichung ${pivotRow + 1} durch ${NumberFormat.exact(a)} teilen")
                steps += Step(text, show())
            }
            pivotOf[v] = pivotRow
            pivotRow++
        }

        val inconsistent = rows.any { r -> used.all { r.coefficient(it).isZero } && !r.rhs.isZero }
        val solution = when {
            inconsistent -> {
                steps += Step(tr("One equation says 0 equals a non-zero number, so there is no solution", "Eine Gleichung sagt 0 = Zahl ungleich 0, also gibt es keine Lösung"), show())
                SystemSolution.None
            }
            pivotOf.size < used.size -> {
                val free = used.filterNot { it in pivotOf }
                steps += Step(
                    tr(
                        "Not every unknown is fixed (${free.joinToString(", ")} can be chosen freely), so there are infinitely many solutions",
                        "Nicht jede Unbekannte ist festgelegt (${free.joinToString(", ")} frei wählbar), also gibt es unendlich viele Lösungen",
                    ),
                    show(),
                )
                SystemSolution.Infinite
            }
            else -> {
                val values = used.associateWith { v -> rows[pivotOf.getValue(v)].rhs }
                steps += Step(tr("Solution", "Lösung"), values.entries.joinToString(listSeparator()) { "${it.key} = ${NumberFormat.exact(it.value)}" })
                SystemSolution.Unique(values)
            }
        }
        return SolvedSystem(used, rows, solution, steps)
    }

    private fun eliminateText(k: Value, from: Int, into: Int, v: String): String {
        val negative = k.toDouble() < 0
        val magnitude = if (negative) -k else k
        val times = if (magnitude == Value.of(1)) "" else NumberFormat.exact(magnitude) + " × "
        return if (negative) tr(
            "Add ${times}equation ${from + 1} to equation ${into + 1} to eliminate $v",
            "${times}Gleichung ${from + 1} zu Gleichung ${into + 1} addieren, um $v zu eliminieren",
        ) else tr(
            "Subtract ${times}equation ${from + 1} from equation ${into + 1} to eliminate $v",
            "${times}Gleichung ${from + 1} von Gleichung ${into + 1} subtrahieren, um $v zu eliminieren",
        )
    }

    /**
     * For a system in x and y, each equation as a line y = m·x + q, so the
     * graph shows where the lines meet. Equations without y (vertical lines) are skipped.
     */
    fun lines(equations: List<ParsedInput.Equation>, evaluator: Evaluator): List<Pair<String, Expr>> {
        val lin = MultiLinearizer(evaluator, setOf("x", "y"))
        return equations.mapNotNull { eq ->
            val d = try {
                lin.linearize(eq.left) - lin.linearize(eq.right)
            } catch (e: SystemNotLinearException) {
                return@mapNotNull null
            }
            val zero = Value.of(0)
            val b = d.coefficients["y"] ?: zero
            if (b.isZero) return@mapNotNull null
            // a·x + b·y + c = 0  →  y = (−a/b)·x + (−c/b)
            val m = -(d.coefficients["x"] ?: zero) / b
            val q = -d.constant / b
            val form = LinearForm(m, q)
            form.format() to lineExpr(m, q)
        }
    }

    private fun lineExpr(m: Value, q: Value): Expr {
        fun num(v: Value): Expr = when (v) {
            is Value.Exact -> {
                val core: Expr = Expr.Num(v.r.abs())
                if (v.r.signum < 0) Expr.Neg(core) else core
            }
            is Value.Approx -> if (v.d < 0) Expr.Neg(Expr.Num(Rational.parseDecimal((-v.d).toBigDecimal().toPlainString())))
            else Expr.Num(Rational.parseDecimal(v.d.toBigDecimal().toPlainString()))
        }
        return Expr.Bin(Op.ADD, Expr.Bin(Op.MUL, num(m), Expr.Var("x")), num(q))
    }
}

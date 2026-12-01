package io.github.borisbrock.mathkit.core

/** The algebra tools of the Tools tab. Each takes the typed text and returns a [ToolResult]. */
object AlgebraTools {

    /** Solves an equation in x (linear or polynomial), or a linear system in x, y and z. */
    fun solveEquation(input: String): ToolResult {
        val parsed = when (val p = Parser.parse(input)) {
            // A plain expression is read as "expression = 0".
            is ParsedInput.Expression -> ParsedInput.Equation(p.expr, Expr.Num(Rational.ZERO))
            else -> p
        }
        val ev = Evaluator()
        return when (parsed) {
            is ParsedInput.System -> {
                val solved = try {
                    LinearSystemSolver.solve(parsed.equations, ev)
                } catch (e: SystemNotLinearException) {
                    throw MathError(tr("Only linear systems can be solved so far", "Bisher lassen sich nur lineare Systeme lösen"))
                }
                val answer = when (val s = solved.solution) {
                    is SystemSolution.Unique -> s.values.entries.joinToString(listSeparator()) { "${it.key} = ${NumberFormat.exact(it.value)}" }
                    SystemSolution.None -> noSolution()
                    SystemSolution.Infinite -> tr("Infinitely many solutions", "Unendlich viele Lösungen")
                }
                ToolResult(listOf(tr("Solution", "Lösung") to answer), solved.steps)
            }
            is ParsedInput.Equation -> {
                val unknown = (parsed.left.variables() + parsed.right.variables() - "x").firstOrNull()
                if (unknown != null) throw MathError(tr("Use x as the unknown (or x, y, z in a system)", "x als Unbekannte verwenden (oder x, y, z in einem System)"))
                try {
                    val s = LinearSolver.solve(parsed.left, parsed.right, ev)
                    val answer = when (val sol = s.solution) {
                        is LinearSolution.Unique -> "x = " + NumberFormat.exact(sol.x)
                        LinearSolution.None -> noSolution()
                        LinearSolution.All -> tr("Every x is a solution", "Jedes x ist eine Lösung")
                    }
                    val value = (s.solution as? LinearSolution.Unique)?.x?.let { NumberFormat.exact(it).replace('−', '-') }
                    ToolResult(listOf(tr("Solution", "Lösung") to answer), s.steps, calculatorText = value)
                } catch (e: NotLinearException) {
                    val s = Algebra.solve(parsed.left, parsed.right, ev)
                    val single = s.roots.singleOrNull()?.exact?.let { NumberFormat.fraction(it).replace('−', '-') }
                    val label = if (s.roots.size > 1) tr("Solutions", "Lösungen") else tr("Solution", "Lösung")
                    val answers = buildList {
                        add(label to s.answer())
                        if (s.roots.any { it.exact == null }) {
                            add(tr("Decimal", "Dezimal") to s.roots.joinToString(listSeparator()) { "≈ " + NumberFormat.decimal(it.approx) })
                        }
                    }
                    ToolResult(answers, s.steps, calculatorText = single)
                }
            }
            is ParsedInput.Expression -> error("handled above")
        }
    }

    fun expand(input: String): ToolResult {
        val (p, steps) = Algebra.expand(Parser.parseExpression(input))
        return ToolResult(listOf(tr("Expanded", "Ausmultipliziert") to p.format()), steps, calculatorText = p.format())
    }

    fun factor(input: String): ToolResult {
        val (f, steps) = Algebra.factor(Parser.parseExpression(input))
        val text = f.format()
        return ToolResult(listOf(tr("Factored", "Faktorisiert") to text), steps, calculatorText = text)
    }
}

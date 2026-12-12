package de.borisbrock.mathkit.core

import java.math.BigInteger

/** What the smart input recognised. */
enum class InputKind {
    INTEGER,
    FRACTION,
    NUMBER,
    EQUATION,
    SYSTEM,
    EXPRESSION_IN_X,
    FUNCTION,
}

/**
 * A "lens": one of the next steps offered under a result. Lenses that
 * [opensGraph] are handled by the app (they open the Graph tab); the others
 * show their content under the result, see [SmartCalculator.lens]. A lens
 * with a [relatedTool] also offers to continue in that tool, see
 * [SmartCalculator.toolInput].
 */
enum class LensId(val opensGraph: Boolean = false) {
    STEPS,
    SOLVE_STEPS,
    GRAPH(opensGraph = true),
    GRAPH_BOTH(opensGraph = true),
    CHECK,
    FIND_ROOT,
    DECIMAL,
    FRACTION,
    MIXED,
    PRIME_FACTORS,
    BASES,
    DIVISORS,
    EXPAND,
    FACTOR,
    DERIVATIVE,
    INTEGRAL,
    ANALYZE;

    /** The tool that continues this lens with more detail, if there is one. */
    fun relatedTool(kind: InputKind): ToolId? = when (this) {
        PRIME_FACTORS -> ToolId.PRIME_FACTORS
        SOLVE_STEPS -> ToolId.EQUATION_SOLVER.takeIf { kind == InputKind.EQUATION }
        FIND_ROOT -> ToolId.EQUATION_SOLVER
        EXPAND -> ToolId.EXPAND
        FACTOR -> ToolId.FACTOR
        DERIVATIVE -> ToolId.DERIVATIVE
        INTEGRAL -> ToolId.INTEGRAL
        ANALYZE -> ToolId.CURVE_ANALYSIS
        else -> null
    }
}

sealed interface LensContent {
    data class Steps(val steps: List<Step>) : LensContent
    data class Facts(val rows: List<Pair<String, String>>) : LensContent
}

/** A successful analysis of one input. */
class Analysis internal constructor(
    val input: String,
    val kind: InputKind,
    /** The main answer as shown in large type, for example "7/12" or "x = 4". */
    val answer: String,
    /** The other form of the answer that a tap on the result switches to, if any. */
    val alternateAnswer: String?,
    /** The numeric value that becomes `ans`, if this result has one. */
    val value: Value?,
    /** At most [SmartCalculator.MAX_LENSES] lenses, the most useful first. */
    val lenses: List<LensId>,
    internal val parsed: ParsedInput,
    internal val evaluator: Evaluator,
)

sealed interface CalcResult {
    data class Ok(val analysis: Analysis) : CalcResult
    data class Error(val message: String) : CalcResult
}

/**
 * The brain behind the single smart input: parses what the user typed,
 * recognises what it is, computes the answer, and picks the lenses that fit.
 */
class SmartCalculator(
    private val angleUnit: AngleUnit = AngleUnit.DEGREES,
    private val ans: Value? = null,
    /** Stored variables, see [Variables]. */
    private val variables: Map<String, Value> = emptyMap(),
    /**
     * Show results as decimals first ("0.5" for 1/2). The exact form stays one
     * tap away as [Analysis.alternateAnswer].
     */
    private val preferDecimal: Boolean = false,
) {

    private val known: Map<String, Value> = buildMap {
        putAll(variables)
        ans?.let { put("ans", it) }
    }

    private val evaluator = Evaluator(angleUnit, known)

    fun analyze(input: String): CalcResult = try {
        CalcResult.Ok(analyzeOrThrow(input.trim()))
    } catch (e: MathError) {
        CalcResult.Error(e.message ?: cannotCalculate())
    } catch (e: ArithmeticException) {
        CalcResult.Error(cannotCalculate())
    } catch (e: StackOverflowError) {
        CalcResult.Error(tr("Input is nested too deeply", "Die Eingabe ist zu tief verschachtelt"))
    }

    /** A quiet live result while typing: the answer, or null when the input is not complete yet. */
    fun preview(input: String): String? {
        if (input.isBlank()) return null
        val result = analyze(input) as? CalcResult.Ok ?: return null
        val a = result.analysis
        // Do not echo a plain number or a function back as its own preview.
        if (a.kind == InputKind.INTEGER && a.answer == input.trim()) return null
        if (a.kind == InputKind.FUNCTION) return null
        return a.answer
    }

    private fun analyzeOrThrow(input: String): Analysis {
        val parsed = Parser.parse(input)
        val vars = when (parsed) {
            is ParsedInput.Expression -> parsed.expr.variables()
            is ParsedInput.Equation -> parsed.left.variables() + parsed.right.variables()
            is ParsedInput.System -> parsed.equations.flatMap { it.left.variables() + it.right.variables() }.toSet()
        }
        val unknowns = if (parsed is ParsedInput.System) LinearSystemSolver.UNKNOWNS else listOf("x")
        (vars - unknowns.toSet() - "ans" - variables.keys).firstOrNull()?.let {
            if (it == "y" || it == "z") {
                throw MathError(
                    tr(
                        "Use y and z in a system of equations, separated by ;  for example x + y = 5; x − y = 1",
                        "y und z gibt es in Gleichungssystemen, getrennt durch ;  zum Beispiel x + y = 5; x − y = 1",
                    )
                )
            }
            throw MathError(
                tr(
                    "Unknown variable $it. Use x for equations, or store a value in $it first.",
                    "Unbekannte Variable $it. Für Gleichungen x verwenden, oder zuerst einen Wert in $it speichern.",
                )
            )
        }
        return when (parsed) {
            is ParsedInput.Equation -> equation(input, parsed)
            is ParsedInput.System -> system(input, parsed)
            is ParsedInput.Expression ->
                if ("x" in vars) expressionInX(input, parsed) else number(input, parsed)
        }
    }

    private fun number(input: String, parsed: ParsedInput.Expression): Analysis {
        val v = evaluator.eval(parsed.expr)
        val canSteps = FractionSteps.canExplain(parsed.expr)
        val typedDecimals = input.contains('.')
        return when {
            v is Value.Exact && v.r.isInteger -> {
                val lenses = buildList {
                    if (canSteps) add(LensId.STEPS)
                    if (v.r.num.abs() >= BigInteger.valueOf(2) && NumberTheory.primeFactors(v.r.num) != null) {
                        add(LensId.PRIME_FACTORS)
                    }
                    add(LensId.BASES)
                    if (NumberTheory.divisors(v.r.num) != null) add(LensId.DIVISORS)
                }
                Analysis(input, InputKind.INTEGER, NumberFormat.exact(v), null, v, lenses.take(MAX_LENSES), parsed, evaluator)
            }
            v is Value.Exact -> {
                val exact = NumberFormat.fraction(v.r)
                val decimal = decimalText(v)
                val big = v.r.abs() > Rational.ONE
                // Typing decimals, or the decimal setting, shows the result as a decimal first.
                if (typedDecimals || preferDecimal) {
                    val lenses = listOfNotNull(LensId.STEPS.takeIf { canSteps && !typedDecimals }, LensId.FRACTION, LensId.MIXED.takeIf { big })
                    Analysis(input, InputKind.NUMBER, decimal, exact, v, lenses.take(MAX_LENSES), parsed, evaluator)
                } else {
                    val lenses = listOfNotNull(LensId.STEPS.takeIf { canSteps }, LensId.DECIMAL, LensId.MIXED.takeIf { big })
                    Analysis(input, InputKind.FRACTION, exact, decimal, v, lenses.take(MAX_LENSES), parsed, evaluator)
                }
            }
            else -> Analysis(input, InputKind.NUMBER, decimalText(v), null, v, emptyList(), parsed, evaluator)
        }
    }

    private fun equation(input: String, parsed: ParsedInput.Equation): Analysis {
        if (!parsed.left.uses("x") && !parsed.right.uses("x")) {
            val l = evaluator.eval(parsed.left)
            val r = evaluator.eval(parsed.right)
            val equal = valuesEqual(l, r)
            val text = if (equal) tr("True", "Wahr") else tr("False", "Falsch")
            return Analysis(input, InputKind.EQUATION, text, null, null, emptyList(), parsed, evaluator)
        }
        val solved = try {
            LinearSolver.solve(parsed.left, parsed.right, evaluator)
        } catch (e: NotLinearException) {
            return polynomialEquation(input, parsed)
        }
        return when (val s = solved.solution) {
            is LinearSolution.Unique -> {
                val lenses = listOf(LensId.SOLVE_STEPS, LensId.GRAPH_BOTH, LensId.CHECK)
                // An approximate value reads "x ≈ 0.636619772368", not "x = ≈ …".
                val decimalForm = "x " + decimalText(s.x).let { if (it.startsWith("≈")) it else "= $it" }
                val alt = if (s.x is Value.Exact && !s.x.r.isInteger) decimalForm else null
                val answer = if (s.x is Value.Approx) decimalForm else "x = " + NumberFormat.exact(s.x)
                equationAnalysis(input, answer, alt, s.x, lenses, parsed)
            }
            LinearSolution.None ->
                Analysis(input, InputKind.EQUATION, noSolution(), null, null, listOf(LensId.SOLVE_STEPS, LensId.GRAPH_BOTH), parsed, evaluator)
            LinearSolution.All ->
                Analysis(input, InputKind.EQUATION, tr("Every x is a solution", "Jedes x ist eine Lösung"), null, null, listOf(LensId.SOLVE_STEPS, LensId.GRAPH_BOTH), parsed, evaluator)
        }
    }

    private fun polynomialEquation(input: String, parsed: ParsedInput.Equation): Analysis {
        val isPolynomial = Algebra.polynomial(parsed.left, evaluator) != null && Algebra.polynomial(parsed.right, evaluator) != null
        if (!isPolynomial) return generalEquation(input, parsed)
        val solved = Algebra.solve(parsed.left, parsed.right, evaluator)
        val roots = solved.roots
        val single = roots.singleOrNull()?.exact?.let { Value.Exact(it) }
        val lenses = listOfNotNull(LensId.SOLVE_STEPS, LensId.GRAPH_BOTH, LensId.CHECK.takeIf { single != null })
        val answer = solved.answer()
        return equationAnalysis(input, answer, decimalRoots(roots)?.takeIf { it != answer }, single, lenses, parsed)
    }

    /** Roots, absolute values, logarithms, powers of x and more, see [EquationSolver]. */
    private fun generalEquation(input: String, parsed: ParsedInput.Equation): Analysis {
        val solved = EquationSolver.solve(parsed.left, parsed.right, evaluator)
            // No solver for this yet (for example sin(x) = 0.5), but the graph shows where both sides meet.
            ?: return Analysis(input, InputKind.EQUATION, tr("No exact solver yet", "Noch kein exakter Löser"), null, null, listOf(LensId.GRAPH_BOTH), parsed, evaluator)
        val roots = solved.roots
        val single = roots.singleOrNull()?.let { r -> r.exact?.let { Value.Exact(it) } ?: Value.Approx(r.approx) }
        val lenses = listOfNotNull(LensId.SOLVE_STEPS, LensId.GRAPH_BOTH, LensId.CHECK.takeIf { single != null })
        val answer = solved.answer()
        val decimals = if (solved.numeric) null else decimalRoots(roots)?.takeIf { it != answer }
        return equationAnalysis(input, answer, decimals, single, lenses, parsed)
    }

    /** An equation's answer, with exact and decimal form swapped when [preferDecimal] is set. */
    private fun equationAnalysis(input: String, exact: String, decimal: String?, value: Value?, lenses: List<LensId>, parsed: ParsedInput): Analysis =
        if (preferDecimal && decimal != null) Analysis(input, InputKind.EQUATION, decimal, exact, value, lenses, parsed, evaluator)
        else Analysis(input, InputKind.EQUATION, exact, decimal, value, lenses, parsed, evaluator)

    /** "x ≈ 1.41" or "≈ −1.41, ≈ 1.41" when a root is not a whole number, else null. */
    private fun decimalRoots(roots: List<RealRoot>): String? {
        if (roots.none { it.exact == null || !it.exact.isInteger }) return null
        return roots.joinToString(listSeparator()) { "≈ " + NumberFormat.decimal(it.approx) }.let { if (roots.size == 1) "x $it" else it }
    }

    private fun expressionInX(input: String, parsed: ParsedInput.Expression): Analysis {
        val form = try {
            Linearizer(evaluator).linearize(parsed.expr)
        } catch (e: NotLinearException) {
            // Anything else in x is a function to graph. Polynomials can also be expanded or factored.
            val text = "y = " + Printer.print(parsed.expr)
            val poly = Algebra.polynomial(parsed.expr, evaluator)
            val lenses = if (poly == null) listOf(LensId.GRAPH, LensId.DERIVATIVE, LensId.INTEGRAL) else {
                val expanded = poly.format() == Printer.print(parsed.expr)
                // Roots are part of the analysis, together with extrema and inflection points.
                listOf(LensId.GRAPH, if (expanded) LensId.FACTOR else LensId.EXPAND, LensId.ANALYZE)
            }
            return Analysis(input, InputKind.FUNCTION, text, null, null, lenses, parsed, evaluator)
        }
        val lenses = if (form.hasX) listOf(LensId.GRAPH, LensId.FIND_ROOT) else listOf(LensId.GRAPH)
        return Analysis(input, InputKind.EXPRESSION_IN_X, form.format(), null, null, lenses, parsed, evaluator)
    }

    private fun system(input: String, parsed: ParsedInput.System): Analysis {
        val solved = solveSystem(parsed)
        val answer = when (val s = solved.solution) {
            is SystemSolution.Unique -> s.values.entries.joinToString(listSeparator()) { "${it.key} = ${NumberFormat.exact(it.value)}" }
            SystemSolution.None -> noSolution()
            SystemSolution.Infinite -> tr("Infinitely many solutions", "Unendlich viele Lösungen")
        }
        // "x = 0.5, y ≈ 0.333333333333" when a value is not a whole number.
        val decimals = (solved.solution as? SystemSolution.Unique)?.values
            ?.takeIf { values -> values.values.any { it !is Value.Exact || !it.r.isInteger } }
            ?.entries?.joinToString(listSeparator()) { (name, v) ->
                decimalText(v).let { if (it.startsWith("≈")) "$name $it" else "$name = $it" }
            }
        val canGraph = solved.unknowns == listOf("x", "y") &&
            LinearSystemSolver.lines(parsed.equations, evaluator).isNotEmpty()
        val lenses = listOfNotNull(
            LensId.SOLVE_STEPS,
            LensId.GRAPH.takeIf { canGraph },
            LensId.CHECK.takeIf { solved.solution is SystemSolution.Unique },
        )
        return if (preferDecimal && decimals != null) Analysis(input, InputKind.SYSTEM, decimals, answer, null, lenses, parsed, evaluator)
        else Analysis(input, InputKind.SYSTEM, answer, decimals, null, lenses, parsed, evaluator)
    }

    private fun solveSystem(parsed: ParsedInput.System): SolvedSystem = try {
        LinearSystemSolver.solve(parsed.equations, evaluator)
    } catch (e: SystemNotLinearException) {
        throw MathError(
            tr(
                "Only linear systems can be solved so far: no products or powers of x, y and z.",
                "Bisher lassen sich nur lineare Systeme lösen: keine Produkte oder Potenzen von x, y und z.",
            )
        )
    }

    /** The functions a graph lens plots: the expression itself, or both sides of an equation. */
    fun graphFunctions(analysis: Analysis): List<PlotFunction> = when (val p = analysis.parsed) {
        is ParsedInput.Expression -> listOf(PlotFunction.of(p.expr, known))
        is ParsedInput.Equation -> listOf(PlotFunction.of(p.left, known), PlotFunction.of(p.right, known))
        is ParsedInput.System -> LinearSystemSolver.lines(p.equations, analysis.evaluator).map { (text, expr) ->
            PlotFunction.of(expr, known, text)
        }
    }

    /** What the tool a lens links to starts with, see [LensId.relatedTool]. */
    fun toolInput(analysis: Analysis, lens: LensId): String = when (lens) {
        LensId.PRIME_FACTORS -> analysis.value?.let { NumberFormat.exact(it).replace('−', '-') } ?: analysis.input
        LensId.FIND_ROOT -> analysis.input + " = 0"
        else -> analysis.input
    }

    /** Computes what a lens shows. Lenses are computed lazily, only when tapped. */
    fun lens(analysis: Analysis, id: LensId): LensContent = try {
        lensOrThrow(analysis, id)
    } catch (e: MathError) {
        LensContent.Facts(listOf("" to (e.message ?: tr("Not available", "Nicht verfügbar"))))
    }

    private fun lensOrThrow(a: Analysis, id: LensId): LensContent {
        val ev = a.evaluator
        val v = a.value
        return when (id) {
            LensId.GRAPH, LensId.GRAPH_BOTH ->
                LensContent.Facts(listOf("" to tr("Opens on the Graph tab", "Öffnet sich im Tab Graph")))
            LensId.STEPS -> LensContent.Steps(FractionSteps.explain((a.parsed as ParsedInput.Expression).expr))
            LensId.SOLVE_STEPS -> when (val p = a.parsed) {
                is ParsedInput.System -> LensContent.Steps(solveSystem(p).steps)
                else -> {
                    val eq = p as ParsedInput.Equation
                    LensContent.Steps(solveSteps(eq.left, eq.right, ev))
                }
            }
            LensId.FIND_ROOT -> {
                val expr = (a.parsed as ParsedInput.Expression).expr
                LensContent.Steps(solveSteps(expr, Expr.Num(Rational.ZERO), ev))
            }
            LensId.EXPAND -> LensContent.Steps(Algebra.expand((a.parsed as ParsedInput.Expression).expr, ev).second)
            LensId.FACTOR -> LensContent.Steps(Algebra.factor((a.parsed as ParsedInput.Expression).expr, ev).second)
            LensId.ANALYZE -> LensContent.Facts(CurveAnalysis.discuss(Printer.print((a.parsed as ParsedInput.Expression).expr)).answers)
            LensId.DERIVATIVE -> LensContent.Steps(Derivative.steps((a.parsed as ParsedInput.Expression).expr))
            LensId.INTEGRAL -> {
                val e = (a.parsed as ParsedInput.Expression).expr
                val f = Integral.antiderivative(e) ?: throw MathError(
                    tr("No antiderivative rule for this yet. The Integral tool computes areas numerically.", "Dafür gibt es noch keine Stammfunktions-Regel. Das Werkzeug Integral berechnet Flächen numerisch.")
                )
                LensContent.Steps(Integral.steps(e, f))
            }
            LensId.CHECK -> if (a.parsed is ParsedInput.System) checkSystem(a.parsed) else {
                val eq = a.parsed as ParsedInput.Equation
                val x = requireNotNull(v)
                val withX = Evaluator(angleUnit, known + ("x" to x))
                val l = withX.eval(eq.left)
                val r = withX.eval(eq.right)
                val ok = valuesEqual(l, r)
                LensContent.Facts(
                    listOf(
                        tr("Insert", "Einsetzen") to "x = " + NumberFormat.exact(x),
                        tr("Left side", "Linke Seite") to NumberFormat.exact(l),
                        tr("Right side", "Rechte Seite") to NumberFormat.exact(r),
                        tr("Result", "Ergebnis") to if (ok) tr("Both sides are equal ✓", "Beide Seiten sind gleich ✓") else tr("The sides differ", "Die Seiten unterscheiden sich"),
                    )
                )
            }
            LensId.DECIMAL -> LensContent.Facts(listOf(tr("Decimal", "Dezimal") to decimalText(requireNotNull(v))))
            LensId.FRACTION -> LensContent.Facts(listOf(tr("Fraction", "Bruch") to NumberFormat.exact(requireNotNull(v))))
            LensId.MIXED -> LensContent.Facts(listOf(tr("Mixed number", "Gemischte Zahl") to NumberFormat.mixed((v as Value.Exact).r)))
            LensId.PRIME_FACTORS -> {
                val n = (v as Value.Exact).r.num
                val factors = NumberTheory.primeFactors(n) ?: throw MathError(tr("Too large to factor quickly", "Zu groß, um schnell zu zerlegen"))
                val text = NumberTheory.formatFactors(factors)
                val isPrime = factors.size == 1 && factors[0].second == 1
                val sign = if (n.signum() < 0) "−1 × " else ""
                LensContent.Facts(
                    listOf(tr("Prime factors", "Primfaktoren") to sign + text) +
                        if (isPrime && n.signum() > 0) listOf("" to tr("$n is a prime number", "$n ist eine Primzahl")) else emptyList()
                )
            }
            LensId.BASES -> LensContent.Facts(NumberTheory.bases((v as Value.Exact).r.num))
            LensId.DIVISORS -> {
                val divs = NumberTheory.divisors((v as Value.Exact).r.num) ?: throw MathError(tr("Too large to list divisors", "Zu groß, um alle Teiler aufzulisten"))
                val shown = if (divs.size > MAX_DIVISORS_SHOWN) divs.take(MAX_DIVISORS_SHOWN).joinToString(", ") + ", …"
                else divs.joinToString(", ")
                LensContent.Facts(listOf(tr("Count", "Anzahl") to divs.size.toString(), tr("Divisors", "Teiler") to shown))
            }
        }
    }

    /** Linear equations get the classic steps, polynomial ones the algebra steps, all others those of [EquationSolver]. */
    private fun solveSteps(left: Expr, right: Expr, ev: Evaluator): List<Step> = try {
        LinearSolver.solve(left, right, ev).steps
    } catch (e: NotLinearException) {
        if (Algebra.polynomial(left, ev) != null && Algebra.polynomial(right, ev) != null) Algebra.solve(left, right, ev).steps
        else EquationSolver.solve(left, right, ev)?.steps ?: throw MathError(tr("No exact solver yet", "Noch kein exakter Löser"))
    }

    private fun checkSystem(p: ParsedInput.System): LensContent {
        val s = solveSystem(p).solution as SystemSolution.Unique
        val withValues = Evaluator(angleUnit, known + s.values)
        val rows = p.equations.mapIndexed { i, eq ->
            val l = withValues.eval(eq.left)
            val r = withValues.eval(eq.right)
            val mark = if (valuesEqual(l, r)) "✓" else "✗"
            tr("Equation ${i + 1}", "Gleichung ${i + 1}") to "${NumberFormat.exact(l)} = ${NumberFormat.exact(r)} $mark"
        }
        return LensContent.Facts(listOf(tr("Insert", "Einsetzen") to s.values.entries.joinToString(listSeparator()) { "${it.key} = ${NumberFormat.exact(it.value)}" }) + rows)
    }

    private fun decimalText(v: Value): String =
        (if (NumberFormat.isDecimalRounded(v)) "≈ " else "") + NumberFormat.decimal(v)

    private fun valuesEqual(l: Value, r: Value): Boolean =
        if (l is Value.Exact && r is Value.Exact) l == r
        else Math.abs(l.toDouble() - r.toDouble()) <= 1e-9 * maxOf(1.0, Math.abs(l.toDouble()), Math.abs(r.toDouble()))

    companion object {
        const val MAX_LENSES = 3
        private const val MAX_DIVISORS_SHOWN = 60
    }
}

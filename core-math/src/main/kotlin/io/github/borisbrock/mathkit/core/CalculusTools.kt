package io.github.borisbrock.mathkit.core

/** The calculus tools of the Tools tab. Calculus always works in radians. */
object CalculusTools {

    private val PREFIX = Regex("""^\s*(y|f\s*\(\s*x\s*\))\s*=""", RegexOption.IGNORE_CASE)

    /** Reads "x^2 sin(x)", "y = …" or "f(x) = …" as a function of x. */
    fun parseFunction(input: String): Expr {
        val body = PREFIX.find(input)?.let { input.substring(it.range.last + 1) } ?: input
        val e = Parser.parseExpression(body)
        (e.variables() - "x").firstOrNull()?.let {
            throw MathError(tr("Unknown variable $it. Use x.", "Unbekannte Variable $it. x verwenden."))
        }
        return e
    }

    fun derivative(input: String): ToolResult {
        val f = parseFunction(input)
        val d1 = Derivative.of(f)
        val d2 = Derivative.of(d1)
        val first = Simplifier.pretty(d1)
        return ToolResult(
            listOf(
                "f′(x)" to first,
                "f″(x)" to Simplifier.pretty(d2),
            ),
            Derivative.steps(f),
            calculatorText = first,
        )
    }

    fun integral(input: String, from: String, to: String): ToolResult {
        val f = parseFunction(input)
        val anti = Integral.antiderivative(f)
        val answers = mutableListOf<Pair<String, String>>()
        val steps = mutableListOf<Step>()
        if (anti != null) {
            answers += "F(x)" to Simplifier.pretty(anti) + " + C"
            steps += Integral.steps(f, anti)
        }
        val hasBounds = from.isNotBlank() || to.isNotBlank()
        if (hasBounds) {
            if (from.isBlank() || to.isBlank()) throw MathError(tr("Enter both bounds, or neither", "Beide Grenzen angeben, oder keine"))
            val a = bound(from)
            val b = bound(to)
            val plot = PlotFunction.of(f)
            // Sampling first catches poles such as 1/x on [−1, 1], where F(b) − F(a) would be wrong.
            val n = 400
            for (i in 0..n) {
                val x = a.toDouble() + (b.toDouble() - a.toDouble()) * i / n
                if (!plot(x).isFinite()) {
                    throw MathError(
                        tr(
                            "The function is not defined at x = ${geo(x)}, so this integral cannot be computed",
                            "Die Funktion ist bei x = ${geo(x)} nicht definiert, also lässt sich dieses Integral nicht berechnen",
                        )
                    )
                }
            }
            val exact = anti?.let { exactDefinite(it, a, b) }
            val value = exact ?: Value.approx(Integral.numeric(plot::invoke, a.toDouble(), b.toDouble()))
            val text = if (exact != null) NumberFormat.exact(exact) else "≈ " + NumberFormat.decimal(value)
            val boundsText = "${NumberFormat.exact(a)} … ${NumberFormat.exact(b)}"
            answers.add(0, tr("Integral from $boundsText", "Integral von $boundsText") to text)
            if (exact != null) {
                steps += Step(
                    tr("Insert the bounds: F(b) − F(a)", "Grenzen einsetzen: F(b) − F(a)"),
                    "F(${NumberFormat.exact(b)}) − F(${NumberFormat.exact(a)}) = " + text,
                )
            } else {
                steps += Step(tr("Computed numerically (Simpson's rule)", "Numerisch berechnet (Simpsonregel)"), text)
            }
            if (exact is Value.Exact && !exact.r.isInteger || exact is Value.Approx) {
                answers.add(1, tr("Decimal", "Dezimal") to NumberFormat.decimal(value))
            }
        } else if (anti == null) {
            throw MathError(
                tr(
                    "No antiderivative rule for this yet. Enter bounds to compute the area numerically.",
                    "Dafür gibt es noch keine Stammfunktions-Regel. Mit Grenzen wird die Fläche numerisch berechnet.",
                )
            )
        }
        val calc = answers.first().second.takeIf { hasBounds }?.removePrefix("≈ ")
        return ToolResult(answers, steps, calculatorText = calc)
    }

    private fun bound(text: String): Value {
        val v = Evaluator(AngleUnit.RADIANS).eval(Parser.parseExpression(text.replace(',', '.')))
        return v
    }

    private fun exactDefinite(anti: Expr, a: Value, b: Value): Value? = try {
        val ev = { x: Value -> Evaluator(AngleUnit.RADIANS, mapOf("x" to x)).eval(anti) }
        ev(b) - ev(a)
    } catch (e: MathError) {
        null
    }

    fun limit(input: String, target: String): ToolResult {
        val f = parseFunction(input)
        val r = Limit.compute(f, Limit.parseTarget(target))
        return ToolResult(listOf(tr("Limit", "Grenzwert") to r.text), r.steps, calculatorText = r.text.takeIf { !it.startsWith("≈") && it.none { c -> c.isLetter() || c == '∞' } })
    }
}

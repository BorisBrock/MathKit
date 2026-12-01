package io.github.borisbrock.mathkit.core

import kotlin.math.abs
import kotlin.math.max

enum class PointKind { ROOT, Y_INTERCEPT, MAXIMUM, MINIMUM, INFLECTION, INTERSECTION }

/** A special point of a graph. The texts are exact where possible: "1 + √2", "−1/4". */
data class CurvePoint(val kind: PointKind, val x: Double, val y: Double, val xText: String, val yText: String) {
    val coordinates: String get() = "($xText | $yText)"
}

/**
 * Roots, extrema, inflection points and intersections. Polynomials are
 * analysed exactly; everything else numerically within a range of x.
 */
object CurveAnalysis {

    private const val SAMPLES = 800

    fun points(f: PlotFunction, xMin: Double, xMax: Double): List<CurvePoint> {
        val exact = if (f.isPureX) Algebra.polynomial(f.expr, Evaluator(AngleUnit.RADIANS)) else null
        val all = if (exact != null && exact.degree >= 1) polynomialPoints(exact) else numericPoints(f, xMin, xMax)
        return all.filter { it.x >= xMin && it.x <= xMax }
    }

    // ---- Polynomials, exactly ---------------------------------------------------------------

    private fun polynomialPoints(p: Poly): List<CurvePoint> {
        val out = mutableListOf<CurvePoint>()
        fun yOf(r: RealRoot): Pair<Double, String> = r.exact?.let { p.eval(it).let { y -> y.toDouble() to NumberFormat.fraction(y) } }
            ?: p.eval(r.approx).let { it to approxText(it) }

        for (r in Algebra.solvePoly(p, mutableListOf()).roots) out += CurvePoint(PointKind.ROOT, r.approx, 0.0, r.text, "0")
        val y0 = p[0]
        out += CurvePoint(PointKind.Y_INTERCEPT, 0.0, y0.toDouble(), "0", NumberFormat.fraction(y0))

        val d1 = p.derivative()
        val d2 = d1.derivative()
        if (d1.degree >= 1) {
            for (r in Algebra.solvePoly(d1, mutableListOf()).roots) {
                val kind = extremumKind(d1, d2, r) ?: continue
                val (y, yText) = yOf(r)
                out += CurvePoint(kind, r.approx, y, r.text, yText)
            }
        }
        if (d2.degree >= 1) {
            for (r in Algebra.solvePoly(d2, mutableListOf()).roots) {
                if (!changesSign(d2::eval, r.approx)) continue
                val (y, yText) = yOf(r)
                out += CurvePoint(PointKind.INFLECTION, r.approx, y, r.text, yText)
            }
        }
        return out
    }

    private fun extremumKind(d1: Poly, d2: Poly, r: RealRoot): PointKind? {
        val curvature = r.exact?.let { d2.eval(it).signum } ?: signOf(d2.eval(r.approx))
        return when {
            curvature < 0 -> PointKind.MAXIMUM
            curvature > 0 -> PointKind.MINIMUM
            // f″ = 0: an extremum only if f′ changes sign there.
            else -> {
                val h = 1e-4 * max(1.0, abs(r.approx))
                val left = d1.eval(r.approx - h)
                val right = d1.eval(r.approx + h)
                when {
                    left > 0 && right < 0 -> PointKind.MAXIMUM
                    left < 0 && right > 0 -> PointKind.MINIMUM
                    else -> null
                }
            }
        }
    }

    private fun signOf(d: Double) = if (abs(d) < 1e-12) 0 else if (d > 0) 1 else -1

    private fun changesSign(f: (Double) -> Double, x: Double): Boolean {
        val h = 1e-4 * max(1.0, abs(x))
        return f(x - h) * f(x + h) < 0
    }

    // ---- Everything else, numerically -------------------------------------------------------

    private fun numericPoints(f: PlotFunction, xMin: Double, xMax: Double): List<CurvePoint> {
        val out = mutableListOf<CurvePoint>()
        for (x in roots(f::invoke, xMin, xMax)) out += CurvePoint(PointKind.ROOT, x, 0.0, approxText(x), "0")
        val y0 = f(0.0)
        if (y0.isFinite()) out += CurvePoint(PointKind.Y_INTERCEPT, 0.0, y0, "0", approxText(y0))
        val d1 = try {
            f.derived(Derivative.of(f.expr))
        } catch (e: MathError) {
            return out
        }
        for (x in roots(d1::invoke, xMin, xMax)) {
            val y = f(x)
            if (!y.isFinite()) continue
            val h = 1e-5 * max(1.0, abs(x))
            val left = d1(x - h)
            val right = d1(x + h)
            val kind = when {
                left > 0 && right < 0 -> PointKind.MAXIMUM
                left < 0 && right > 0 -> PointKind.MINIMUM
                else -> continue
            }
            out += CurvePoint(kind, x, y, approxText(x), approxText(y))
        }
        val d2 = try {
            d1.derived(Derivative.of(d1.expr))
        } catch (e: MathError) {
            return out
        }
        for (x in roots(d2::invoke, xMin, xMax)) {
            val y = f(x)
            if (y.isFinite() && changesSign(d2::invoke, x)) out += CurvePoint(PointKind.INFLECTION, x, y, approxText(x), approxText(y))
        }
        return out
    }

    /** Where both functions meet: the roots of f − g. Exact when both are polynomials. */
    fun intersections(f: PlotFunction, g: PlotFunction, xMin: Double, xMax: Double): List<CurvePoint> {
        val ev = Evaluator(AngleUnit.RADIANS)
        val pf = if (f.isPureX) Algebra.polynomial(f.expr, ev) else null
        val pg = if (g.isPureX) Algebra.polynomial(g.expr, ev) else null
        if (pf != null && pg != null) {
            val diff = pf - pg
            if (diff.degree < 1) return emptyList()
            return Algebra.solvePoly(diff, mutableListOf()).roots.filter { it.approx in xMin..xMax }.map { r ->
                val (y, text) = r.exact?.let { pf.eval(it).let { y -> y.toDouble() to NumberFormat.fraction(y) } }
                    ?: pf.eval(r.approx).let { it to approxText(it) }
                CurvePoint(PointKind.INTERSECTION, r.approx, y, r.text, text)
            }
        }
        return roots({ x -> f(x) - g(x) }, xMin, xMax).mapNotNull { x ->
            val y = f(x)
            if (y.isFinite()) CurvePoint(PointKind.INTERSECTION, x, y, approxText(x), approxText(y)) else null
        }
    }

    /** Sign changes on a fine grid, refined by bisection. Jumps (poles) are not roots. */
    internal fun roots(f: (Double) -> Double, a: Double, b: Double): List<Double> {
        val out = mutableListOf<Double>()
        val dx = (b - a) / SAMPLES
        var px = a
        var py = f(a)
        if (py == 0.0) out += a
        for (i in 1..SAMPLES) {
            val x = a + i * dx
            val y = f(x)
            if (y == 0.0) {
                out += x
            } else if (py.isFinite() && y.isFinite() && py != 0.0 && (py < 0) != (y < 0)) {
                val root = bisect(f, px, x, py)
                // A real root makes |f| small; a pole such as tan(x) at π/2 does not.
                if (abs(f(root)) < 1e-6 * max(1.0, max(abs(py), abs(y)))) out += root
            }
            px = x
            py = y
        }
        return out.distinctBy { Math.round(it * 1e9) }
    }

    private fun bisect(f: (Double) -> Double, a0: Double, b0: Double, fa0: Double): Double {
        var a = a0
        var b = b0
        var fa = fa0
        repeat(100) {
            val m = (a + b) / 2
            if (m == a || m == b) return m
            val fm = f(m)
            if (fm == 0.0) return m
            if ((fa < 0) != (fm < 0)) b = m else {
                a = m; fa = fm
            }
        }
        return (a + b) / 2
    }

    /** Short text for a numeric value, without "≈" for whole numbers that came out exactly. */
    private fun approxText(v: Double): String {
        val r = Math.rint(v)
        if (abs(v - r) < 1e-9) return NumberFormat.decimal(if (r == -0.0) 0.0 else r)
        return "≈ " + geo(v)
    }

    // ---- Curve discussion (Kurvendiskussion) ------------------------------------------------

    fun kindName(k: PointKind): String = when (k) {
        PointKind.ROOT -> tr("Root", "Nullstelle")
        PointKind.MAXIMUM -> tr("Maximum", "Hochpunkt")
        PointKind.MINIMUM -> tr("Minimum", "Tiefpunkt")
        PointKind.INFLECTION -> tr("Inflection point", "Wendepunkt")
        PointKind.Y_INTERCEPT -> tr("y-intercept", "y-Achsenabschnitt")
        PointKind.INTERSECTION -> tr("Intersection", "Schnittpunkt")
    }

    /** The full analysis of a function, as taught: roots, extrema, inflection points, symmetry. */
    fun discuss(input: String, xMin: Double = -10.0, xMax: Double = 10.0): ToolResult {
        val expr = CalculusTools.parseFunction(input)
        val f = PlotFunction.of(expr)
        val poly = Algebra.polynomial(expr, Evaluator(AngleUnit.RADIANS))
        val steps = mutableListOf<Step>()
        steps += Step(tr("Analyse the function", "Die Funktion untersuchen"), "f(x) = " + Simplifier.pretty(expr))
        val d1 = Derivative.of(expr)
        val d2 = Derivative.of(d1)
        steps += Step(tr("Derivatives", "Ableitungen"), "f′(x) = ${Simplifier.pretty(d1)}\nf″(x) = ${Simplifier.pretty(d2)}")
        val points = if (poly != null && poly.degree >= 1) {
            steps += Step(tr("Roots: solve f(x) = 0", "Nullstellen: f(x) = 0 lösen"), Algebra.solvePoly(poly, mutableListOf()).answer())
            steps += Step(tr("Extrema: solve f′(x) = 0 and check the sign of f″", "Extrema: f′(x) = 0 lösen und das Vorzeichen von f″ prüfen"), if (poly.degree >= 2) Algebra.solvePoly(poly.derivative(), mutableListOf()).answer() else noRealSolution())
            if (poly.degree >= 3) steps += Step(tr("Inflection points: solve f″(x) = 0", "Wendepunkte: f″(x) = 0 lösen"), Algebra.solvePoly(poly.derivative().derivative(), mutableListOf()).answer())
            symmetry(poly)?.let { steps += it }
            steps += endBehaviour(poly)
            polynomialPoints(poly)
        } else {
            steps += Step(
                tr("Not a polynomial: points are found numerically for x from ${geo(xMin)} to ${geo(xMax)}", "Kein Polynom: Punkte werden numerisch für x von ${geo(xMin)} bis ${geo(xMax)} gesucht"),
                "",
            )
            numericPoints(f, xMin, xMax)
        }
        val answers = PointKind.entries.filter { it != PointKind.INTERSECTION }.map { kind ->
            val ps = points.filter { it.kind == kind }.sortedBy { it.x }
            val text = when {
                ps.isEmpty() -> tr("none", "keine")
                kind == PointKind.ROOT -> ps.joinToString(listSeparator()) { "x = " + it.xText }
                else -> ps.joinToString(listSeparator()) { it.coordinates }
            }
            kindName(kind) to text
        }
        return ToolResult(answers, steps)
    }

    private fun symmetry(p: Poly): Step? {
        val powers = p.c.indices.filter { !p.c[it].isZero }
        return when {
            powers.all { it % 2 == 0 } -> Step(tr("Only even powers of x: symmetric about the y-axis", "Nur gerade Potenzen von x: achsensymmetrisch zur y-Achse"), "f(−x) = f(x)")
            powers.all { it % 2 == 1 } -> Step(tr("Only odd powers of x: symmetric about the origin", "Nur ungerade Potenzen von x: punktsymmetrisch zum Ursprung"), "f(−x) = −f(x)")
            else -> null
        }
    }

    private fun endBehaviour(p: Poly): Step {
        val up = p.lead.signum > 0
        val evenDegree = p.degree % 2 == 0
        val right = if (up) "∞" else "−∞"
        val left = if (evenDegree == up) "∞" else "−∞"
        return Step(
            tr("Behaviour for large |x|: the highest power decides", "Verhalten für große |x|: die höchste Potenz entscheidet"),
            "x → −∞: f(x) → $left\nx → ∞: f(x) → $right",
        )
    }
}

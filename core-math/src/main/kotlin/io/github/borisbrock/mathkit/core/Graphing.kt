package io.github.borisbrock.mathkit.core

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * A function of x compiled for fast plotting. Uses doubles only and returns
 * NaN where the function is undefined, so the plotter can leave gaps.
 * Graphs always use radians.
 */
class PlotFunction private constructor(
    val expr: Expr,
    private val constants: Map<String, Double>,
    displayText: String?,
) {

    /** The function as text, for example "x^2 − 4x + 3". */
    val text: String = displayText ?: Printer.print(expr)

    operator fun invoke(x: Double): Double = eval(expr, x)

    /** Another function with the same stored constants, for example this function's derivative. */
    fun derived(e: Expr, text: String? = null) = PlotFunction(e, constants, text)

    /** True when the function uses nothing but x and numbers, so exact methods apply. */
    val isPureX: Boolean get() = (expr.variables() - "x").isEmpty()

    private fun eval(e: Expr, x: Double): Double = when (e) {
        is Expr.Num -> e.value.toDouble()
        is Expr.Const -> if (e.name == "pi") Math.PI else Math.E
        is Expr.Var -> if (e.name == "x") x else constants[e.name] ?: Double.NaN
        is Expr.Neg -> -eval(e.arg, x)
        is Expr.Bin -> {
            val l = eval(e.left, x)
            val r = eval(e.right, x)
            when (e.op) {
                Op.ADD -> l + r
                Op.SUB -> l - r
                Op.MUL -> l * r
                Op.DIV -> l / r
                Op.POW -> power(l, r, e.right)
            }
        }
        is Expr.Call -> call(e.fn, eval(e.arg, x))
        is Expr.Factorial -> factorial(eval(e.arg, x))
        is Expr.Percent -> eval(e.arg, x) / 100.0
    }

    private fun power(base: Double, exp: Double, expExpr: Expr): Double {
        if (base >= 0 || exp == floor(exp)) return base.pow(exp)
        // Odd roots of negative numbers are real: (−8)^(1/3) = −2.
        val q = (expExpr as? Expr.Bin)?.takeIf { it.op == Op.DIV }?.let { it.right as? Expr.Num }?.value
        if (q != null && q.isInteger && q.num.testBit(0)) {
            val p = (expExpr as Expr.Bin).left
            val pv = (p as? Expr.Num)?.value
            if (pv != null && pv.isInteger) {
                val magnitude = abs(base).pow(exp)
                return if (pv.num.testBit(0)) -magnitude else magnitude
            }
        }
        return Double.NaN
    }

    private fun call(fn: Fn, v: Double): Double = when (fn) {
        Fn.SIN -> Math.sin(v)
        Fn.COS -> Math.cos(v)
        Fn.TAN -> Math.tan(v)
        Fn.ASIN -> Math.asin(v)
        Fn.ACOS -> Math.acos(v)
        Fn.ATAN -> Math.atan(v)
        Fn.SQRT -> Math.sqrt(v)
        Fn.CBRT -> Math.cbrt(v)
        Fn.LN -> Math.log(v)
        Fn.LOG -> Math.log10(v)
        Fn.EXP -> Math.exp(v)
        Fn.ABS -> abs(v)
    }

    private fun factorial(v: Double): Double {
        if (v < 0 || v != floor(v) || v > 170) return Double.NaN
        var acc = 1.0
        for (i in 2..v.toInt()) acc *= i
        return acc
    }

    companion object {
        /**
         * Parses a function for the Graph tab. Accepts "x^2", "y = x^2" and "f(x) = x^2".
         * @param known values for `ans` and stored variables, usable as constants.
         */
        fun parse(input: String, known: Map<String, Value> = emptyMap()): PlotFunction {
            val trimmed = input.trim()
            val body = PREFIX.find(trimmed)?.let { trimmed.substring(it.range.last + 1) } ?: trimmed
            val expr = Parser.parseExpression(body)
            val unknown = expr.variables() - "x" - known.keys
            if ("ans" in unknown) throw MathError(tr("No previous answer yet", "Noch kein vorheriges Ergebnis"))
            if (unknown.isNotEmpty()) throw MathError(tr("Unknown variable ${unknown.first()}. Graphs use x.", "Unbekannte Variable ${unknown.first()}. Graphen verwenden x."))
            return of(expr, known)
        }

        fun of(expr: Expr, known: Map<String, Value> = emptyMap(), text: String? = null) =
            PlotFunction(expr, known.mapValues { it.value.toDouble() }, text)

        private val PREFIX = Regex("""^(y|f\s*\(\s*x\s*\))\s*=""", RegexOption.IGNORE_CASE)
    }
}

/** The visible area of the graph, in math units. */
data class Viewport(val xMin: Double, val xMax: Double, val yMin: Double, val yMax: Double) {
    val width get() = xMax - xMin
    val height get() = yMax - yMin

    companion object {
        /** A square-ish default window around the origin for a canvas of the given aspect ratio. */
        fun standard(widthPx: Float, heightPx: Float, halfWidth: Double = 10.0): Viewport {
            val halfHeight = halfWidth * heightPx / widthPx
            return Viewport(-halfWidth, halfWidth, -halfHeight, halfHeight)
        }
    }
}

object Plotter {

    private const val MAX_DEPTH = 10

    /**
     * Samples [f] across the viewport. Returns connected polylines, each a flat
     * array of x, y pairs. The curve breaks where the function is undefined or
     * jumps (asymptotes such as tan(x) or 1/x), and is refined where it is steep.
     */
    fun sample(f: (Double) -> Double, vp: Viewport, widthPx: Int): List<DoubleArray> {
        val n = widthPx.coerceIn(16, 4000)
        val dx = vp.width / n
        // Changes in y below this are invisible, so no refinement is needed.
        val yTolerance = vp.height / 400.0
        val bigJump = vp.height * 2.0

        val segments = mutableListOf<DoubleArray>()
        val current = ArrayList<Double>()

        fun flush() {
            if (current.size >= 4) segments += current.toDoubleArray()
            current.clear()
        }

        fun add(x: Double, y: Double) {
            current += x
            current += y
        }

        fun refine(x0: Double, y0: Double, x1: Double, y1: Double, depth: Int) {
            // Both ends are finite here.
            val dy = abs(y1 - y0)
            if (dy <= yTolerance * 8 || depth >= MAX_DEPTH) {
                if (depth >= MAX_DEPTH && dy > bigJump) {
                    flush() // a jump that does not shrink: a discontinuity
                }
                add(x1, y1)
                return
            }
            val xm = (x0 + x1) / 2
            val ym = f(xm)
            if (!ym.isFinite()) {
                flush()
                add(x1, y1)
                return
            }
            // Smooth enough: the midpoint lies close to the straight line.
            if (abs(ym - (y0 + y1) / 2) <= yTolerance && dy <= vp.height) {
                add(x1, y1)
                return
            }
            refine(x0, y0, xm, ym, depth + 1)
            refine(xm, ym, x1, y1, depth + 1)
        }

        var px = vp.xMin
        var py = f(px)
        if (py.isFinite()) add(px, py)
        for (i in 1..n) {
            val x = vp.xMin + i * dx
            val y = f(x)
            when {
                !y.isFinite() -> flush()
                !py.isFinite() -> {
                    flush()
                    add(x, y)
                }
                else -> refine(px, py, x, y, 0)
            }
            px = x
            py = y
        }
        flush()
        return segments
    }
}

/** Evenly spaced, "nice" axis tick values (multiples of 1, 2 or 5 × 10^k). */
object Ticks {

    fun step(range: Double, targetCount: Int): Double {
        val raw = range / max(1, targetCount)
        val magnitude = 10.0.pow(floor(log10(raw)))
        val normalized = raw / magnitude
        val nice = when {
            normalized < 1.5 -> 1.0
            normalized < 3.5 -> 2.0
            normalized < 7.5 -> 5.0
            else -> 10.0
        }
        return nice * magnitude
    }

    fun values(min: Double, max: Double, step: Double): List<Double> {
        val first = ceil(min / step)
        val last = floor(max / step)
        if (last - first > 1000) return emptyList()
        return (first.toLong()..last.toLong()).map { it * step }
    }

    /** A short label for a tick, without floating point noise: 0.30000000000000004 → "0.3". */
    fun label(value: Double, step: Double): String {
        if (abs(value) < step / 1e6) return "0"
        val decimals = max(0, -floor(log10(step)).toInt())
        val text = if (abs(value) >= 1e6 || abs(value) < 1e-4) {
            String.format(java.util.Locale.ROOT, "%.1e", value)
        } else {
            String.format(java.util.Locale.ROOT, "%.${decimals}f", value)
        }
        return localizeDecimals(text.replace("-", "−"))
    }
}

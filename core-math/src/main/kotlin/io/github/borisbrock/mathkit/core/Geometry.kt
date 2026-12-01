package io.github.borisbrock.mathkit.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A solved figure: every value that could be worked out from the given ones,
 * with the steps. [error] explains why the given values do not fit together.
 */
data class FigureSolution(
    val values: Map<String, Double>,
    val steps: List<Step>,
    val error: String? = null,
    /** Extra information, for example a second possible triangle. */
    val note: String? = null,
) {
    val isComplete: Boolean get() = error == null && values.isNotEmpty()
}

/** Short decimal form for lengths and angles: 6 significant digits, no trailing zeros. */
fun geo(d: Double): String {
    if (d == 0.0 || !d.isFinite()) return NumberFormat.decimal(d)
    val bd = BigDecimal(d).round(MathContext(6, RoundingMode.HALF_EVEN)).stripTrailingZeros()
    return localizeDecimals((if (bd.scale() < 0) bd.setScale(0) else bd).toPlainString().replace("-", "−"))
}

private fun deg(rad: Double) = rad * 180 / PI
private fun rad(deg: Double) = deg * PI / 180

/**
 * Solves a triangle from any three values with at least one side
 * (SSS, SAS, ASA, AAS and SSA). Sides are a, b, c; the angles α, β, γ lie
 * opposite them and are keyed "alpha", "beta" and "gamma", in degrees.
 */
object TriangleSolver {

    val sides = listOf("a", "b", "c")
    val angles = listOf("alpha", "beta", "gamma")
    private val angleOf = mapOf("a" to "alpha", "b" to "beta", "c" to "gamma")
    private val sideOf = angleOf.entries.associate { it.value to it.key }
    private val symbol = mapOf("alpha" to "α", "beta" to "β", "gamma" to "γ", "a" to "a", "b" to "b", "c" to "c")

    fun solve(given: Map<String, Double>): FigureSolution {
        for ((k, v) in given) {
            if (!v.isFinite() || v <= 0) return fail(tr("${symbol[k]} must be greater than 0", "${symbol[k]} muss größer als 0 sein"))
            if (k in angles && v >= 180) return fail(tr("An angle in a triangle is less than 180°", "Ein Winkel im Dreieck ist kleiner als 180°"))
        }
        val s = given.filterKeys { it in sides }.toMutableMap()
        val a = given.filterKeys { it in angles }.toMutableMap()
        if (s.size + a.size < 3) return FigureSolution(emptyMap(), emptyList())
        if (s.isEmpty()) return fail(tr("Three angles fix the shape but not the size: give at least one side", "Drei Winkel legen die Form fest, aber nicht die Größe: mindestens eine Seite angeben"))
        if (s.size + a.size > 3) return fail(tr("Give exactly three values", "Genau drei Werte angeben"))
        val steps = mutableListOf<Step>()
        val right = a["gamma"]?.let { abs(it - 90) < 1e-12 } == true
        var note: String? = null

        fun thirdAngle() {
            val missing = angles.first { it !in a }
            val sum = a.values.sum()
            if (sum >= 180 - 1e-9) throw GeometryError(tr("The angles add up to 180° or more", "Die Winkel ergeben zusammen 180° oder mehr"))
            a[missing] = 180 - sum
            val known = angles.filter { it != missing }
            steps += Step(
                tr("The angles of a triangle add up to 180°", "Die Winkelsumme im Dreieck ist 180°"),
                "${symbol[missing]} = 180° − ${geo(a[known[0]]!!)}° − ${geo(a[known[1]]!!)}° = ${geo(a[missing]!!)}°",
            )
        }

        fun sidesBySines() {
            // Any side with its opposite angle gives the ratio of the law of sines.
            val (ks, vs) = s.entries.first { angleOf[it.key] in a }.toPair()
            val ratio = vs / sin(rad(a[angleOf[ks]]!!))
            for (side in sides.filter { it !in s }) {
                val ang = angleOf[side]!!
                s[side] = ratio * sin(rad(a[ang]!!))
                steps += Step(
                    tr("Law of sines", "Sinussatz"),
                    "$side = $ks × sin ${symbol[ang]} / sin ${symbol[angleOf[ks]]} = ${geo(s[side]!!)}",
                )
            }
        }

        fun angleByCosines(ang: String) {
            val opp = sideOf[ang]!!
            val (p, q) = sides.filter { it != opp }
            val cosv = (s[p]!! * s[p]!! + s[q]!! * s[q]!! - s[opp]!! * s[opp]!!) / (2 * s[p]!! * s[q]!!)
            a[ang] = deg(acos(cosv.coerceIn(-1.0, 1.0)))
            steps += Step(
                tr("Law of cosines", "Kosinussatz"),
                "cos ${symbol[ang]} = ($p² + $q² − $opp²) / (2$p$q) ⇒ ${symbol[ang]} = ${geo(a[ang]!!)}°",
            )
        }

        // In a right triangle (γ = 90°) the angles come from the sine, the way it is taught.
        fun rightAngles() {
            a["alpha"] = deg(asin((s["a"]!! / s["c"]!!).coerceIn(-1.0, 1.0)))
            steps += Step(
                tr("In a right triangle: sin α = a / c", "Im rechtwinkligen Dreieck: sin α = a / c"),
                "α = ${geo(a["alpha"]!!)}°",
            )
            thirdAngle()
        }

        try {
            when {
                // ASA and AAS: the third angle, then the law of sines.
                a.size == 2 -> {
                    thirdAngle()
                    sidesBySines()
                }
                // SSS
                s.size == 3 -> {
                    val (x, y, z) = sides.map { s[it]!! }.sorted()
                    if (x + y <= z * (1 + 1e-12)) {
                        throw GeometryError(tr("These sides do not form a triangle: the two shorter ones must be longer than the third together", "Diese Seiten ergeben kein Dreieck: die zwei kürzeren müssen zusammen länger sein als die dritte"))
                    }
                    angleByCosines("alpha")
                    angleByCosines("beta")
                    thirdAngle()
                }
                // Two sides and one angle.
                else -> {
                    val (ang, value) = a.entries.first().toPair()
                    val opp = sideOf[ang]!!
                    if (opp !in s) {
                        // SAS: the angle lies between the two sides.
                        val (p, q) = sides.filter { it != opp }
                        val third = sqrt(s[p]!! * s[p]!! + s[q]!! * s[q]!! - 2 * s[p]!! * s[q]!! * cos(rad(value)))
                        s[opp] = third
                        steps += if (right) Step(
                            tr("Pythagoras: c² = a² + b²", "Satz des Pythagoras: c² = a² + b²"),
                            "c = √(${geo(s["a"]!!)}² + ${geo(s["b"]!!)}²) = ${geo(third)}",
                        ) else Step(
                            tr("Law of cosines", "Kosinussatz"),
                            "$opp² = $p² + $q² − 2$p$q × cos ${symbol[ang]} ⇒ $opp = ${geo(third)}",
                        )
                        if (right) rightAngles() else {
                            angleByCosines(angleOf[p]!!)
                            thirdAngle()
                        }
                    } else {
                        // SSA: the law of sines, which can allow two triangles.
                        val other = s.keys.first { it != opp }
                        val otherAngle = angleOf[other]!!
                        if (right && opp == "c") {
                            val leg = sides.first { it != "c" && it !in s }
                            val v = s["c"]!! * s["c"]!! - s[other]!! * s[other]!!
                            if (v <= 0) throw GeometryError(tr("The hypotenuse c must be the longest side", "Die Hypotenuse c muss die längste Seite sein"))
                            s[leg] = sqrt(v)
                            steps += Step(
                                tr("Pythagoras: c² = a² + b²", "Satz des Pythagoras: c² = a² + b²"),
                                "$leg = √(${geo(s["c"]!!)}² − ${geo(s[other]!!)}²) = ${geo(s[leg]!!)}",
                            )
                            rightAngles()
                        } else {
                            val sinv = s[other]!! * sin(rad(value)) / s[opp]!!
                            if (sinv > 1 + 1e-12) throw GeometryError(tr("No triangle has these values: side $opp is too short", "Mit diesen Werten gibt es kein Dreieck: die Seite $opp ist zu kurz"))
                            val first = deg(asin(sinv.coerceAtMost(1.0)))
                            a[otherAngle] = first
                            steps += Step(
                                tr("Law of sines", "Sinussatz"),
                                "sin ${symbol[otherAngle]} = $other × sin ${symbol[ang]} / $opp ⇒ ${symbol[otherAngle]} = ${geo(first)}°",
                            )
                            val second = 180 - first
                            if (s[other]!! > s[opp]!! * (1 + 1e-12) && second + value < 180 - 1e-9 && abs(second - first) > 1e-9) {
                                note = tr(
                                    "A second triangle also fits: ${symbol[otherAngle]} = ${geo(second)}°",
                                    "Auch ein zweites Dreieck passt: ${symbol[otherAngle]} = ${geo(second)}°",
                                )
                            }
                            thirdAngle()
                            sidesBySines()
                        }
                    }
                }
            }
        } catch (e: GeometryError) {
            return fail(e.message ?: "")
        }

        val sa = s["a"]!!
        val sb = s["b"]!!
        val sc = s["c"]!!
        val area = 0.5 * sa * sb * sin(rad(a["gamma"]!!))
        val perimeter = sa + sb + sc
        steps += Step(tr("Area", "Fläche"), "A = ½ × a × b × sin γ = ${geo(area)}")
        steps += Step(tr("Perimeter", "Umfang"), "${perimeterSymbol()} = a + b + c = ${geo(perimeter)}")
        val values = s + a + mapOf("area" to area, "perimeter" to perimeter)
        return FigureSolution(values, steps, note = note)
    }

    private fun fail(message: String) = FigureSolution(emptyMap(), emptyList(), error = message)

    private class GeometryError(message: String) : Exception(message)
}

fun perimeterSymbol() = tr("P", "U")
fun circumferenceSymbol() = tr("C", "U")

/** A circle from any one of r, d, circumference or area. */
object CircleSolver {

    val keys = listOf("r", "d", "circumference", "area")

    fun solve(given: Map<String, Double>): FigureSolution {
        val (k, v) = given.entries.firstOrNull()?.toPair() ?: return FigureSolution(emptyMap(), emptyList())
        if (!v.isFinite() || v <= 0) return FigureSolution(emptyMap(), emptyList(), tr("The value must be greater than 0", "Der Wert muss größer als 0 sein"))
        val steps = mutableListOf<Step>()
        val c = circumferenceSymbol()
        val r = when (k) {
            "r" -> v
            "d" -> (v / 2).also { steps += Step(tr("The radius is half the diameter", "Der Radius ist der halbe Durchmesser"), "r = d / 2 = ${geo(it)}") }
            "circumference" -> (v / (2 * PI)).also { steps += Step(tr("Solve $c = 2πr for r", "$c = 2πr nach r auflösen"), "r = $c / (2π) = ${geo(it)}") }
            else -> sqrt(v / PI).also { steps += Step(tr("Solve A = πr² for r", "A = πr² nach r auflösen"), "r = √(A / π) = ${geo(it)}") }
        }
        val values = mapOf("r" to r, "d" to 2 * r, "circumference" to 2 * PI * r, "area" to PI * r * r)
        if (k != "d") steps += Step(tr("Diameter", "Durchmesser"), "d = 2r = ${geo(values["d"]!!)}")
        if (k != "circumference") steps += Step(tr("Circumference", "Umfang"), "$c = 2πr = ${geo(values["circumference"]!!)}")
        if (k != "area") steps += Step(tr("Area", "Fläche"), "A = πr² = ${geo(values["area"]!!)}")
        return FigureSolution(values, steps)
    }
}

/** A rectangle from any two of its sides a and b, diagonal d, area and perimeter. */
object RectangleSolver {

    val keys = listOf("a", "b", "d", "area", "perimeter")

    fun solve(given: Map<String, Double>): FigureSolution {
        for (v in given.values) {
            if (!v.isFinite() || v <= 0) return FigureSolution(emptyMap(), emptyList(), tr("Values must be greater than 0", "Die Werte müssen größer als 0 sein"))
        }
        if (given.size < 2) return FigureSolution(emptyMap(), emptyList())
        if (given.size > 2) return FigureSolution(emptyMap(), emptyList(), tr("Give exactly two values", "Genau zwei Werte angeben"))
        val p = perimeterSymbol()
        val steps = mutableListOf<Step>()
        val bad = FigureSolution(emptyMap(), emptyList(), tr("No rectangle has these values", "Kein Rechteck hat diese Werte"))
        var a = given["a"]
        var b = given["b"]
        // One side known: the other follows from the second value.
        fun other(side: Double, name: String): Double? {
            val o = if (name == "a") "b" else "a"
            return when {
                given.containsKey("d") -> {
                    val d = given["d"]!!
                    if (d <= side) return null
                    sqrt(d * d - side * side).also { steps += Step(tr("Pythagoras with the diagonal", "Pythagoras mit der Diagonale"), "$o = √(d² − $name²) = ${geo(it)}") }
                }
                given.containsKey("area") -> (given["area"]!! / side).also { steps += Step(tr("Area = a × b", "Fläche = a × b"), "$o = A / $name = ${geo(it)}") }
                given.containsKey("perimeter") -> {
                    val x = given["perimeter"]!! / 2 - side
                    if (x <= 0) return null
                    x.also { steps += Step(tr("$p = 2(a + b)", "$p = 2(a + b)"), "$o = $p / 2 − $name = ${geo(it)}") }
                }
                else -> null
            }
        }
        when {
            a != null && b != null -> Unit
            a != null -> b = other(a, "a") ?: return bad
            b != null -> a = other(b, "b") ?: return bad
            else -> {
                // Two of d, area and perimeter: a and b are the roots of t² − (a + b)t + ab = 0.
                val d = given["d"]
                val area = given["area"]
                val per = given["perimeter"]
                val sum = per?.let { it / 2 } ?: sqrt(d!! * d + 2 * area!!)
                val product = area ?: ((sum * sum - d!! * d) / 2)
                val disc = sum * sum - 4 * product
                if (product <= 0 || disc < -1e-12) return bad
                a = (sum + sqrt(disc.coerceAtLeast(0.0))) / 2
                b = (sum - sqrt(disc.coerceAtLeast(0.0))) / 2
                steps += Step(
                    tr("a + b = ${geo(sum)} and a × b = ${geo(product)}, so a and b solve t² − ${geo(sum)}t + ${geo(product)} = 0", "a + b = ${geo(sum)} und a × b = ${geo(product)}, also lösen a und b die Gleichung t² − ${geo(sum)}t + ${geo(product)} = 0"),
                    "a = ${geo(a)}, b = ${geo(b)}",
                )
            }
        }
        val sa = a!!
        val sb = b!!
        val values = mapOf("a" to sa, "b" to sb, "d" to sqrt(sa * sa + sb * sb), "area" to sa * sb, "perimeter" to 2 * (sa + sb))
        if ("d" !in given) steps += Step(tr("Diagonal (Pythagoras)", "Diagonale (Pythagoras)"), "d = √(a² + b²) = ${geo(values["d"]!!)}")
        if ("area" !in given) steps += Step(tr("Area", "Fläche"), "A = a × b = ${geo(values["area"]!!)}")
        if ("perimeter" !in given) steps += Step(tr("Perimeter", "Umfang"), "$p = 2(a + b) = ${geo(values["perimeter"]!!)}")
        return FigureSolution(values, steps)
    }
}

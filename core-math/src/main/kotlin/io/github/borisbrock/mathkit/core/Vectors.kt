package io.github.borisbrock.mathkit.core

import java.math.BigInteger
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.sqrt

/** A vector or point in space, with exact coordinates. */
data class V3(val x: Rational, val y: Rational, val z: Rational) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Rational) = V3(x * k, y * k, z * k)
    operator fun unaryMinus() = V3(-x, -y, -z)
    infix fun dot(o: V3): Rational = x * o.x + y * o.y + z * o.z
    infix fun cross(o: V3) = V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val isZero: Boolean get() = x.isZero && y.isZero && z.isZero
    val coords: List<Rational> get() = listOf(x, y, z)
    fun lengthSquared(): Rational = this dot this
    fun isParallelTo(o: V3) = (this cross o).isZero

    companion object {
        val ZERO = V3(Rational.ZERO, Rational.ZERO, Rational.ZERO)
        fun of(x: Long, y: Long, z: Long) = V3(Rational.of(x), Rational.of(y), Rational.of(z))
    }
}

/** A point, a line x = A + t·u, or a plane n·x = d (also kept as A + r·u + s·v). */
sealed interface SpaceObject {
    data class Point(val p: V3) : SpaceObject
    data class Line(val a: V3, val u: V3) : SpaceObject
    data class Plane(val n: V3, val d: Rational, val a: V3, val u: V3, val v: V3, val fromCoordinates: Boolean) : SpaceObject
}

/**
 * Analytic geometry in 3D (Abitur): points, lines and planes typed in the
 * usual school notation, their forms, axis intercepts, and for two objects
 * their relative position, intersection, distance and angle.
 */
object Vectors {

    // ---------- Reading ----------

    private val paramLetters = "rstkλμ"

    fun parse(input: String): SpaceObject {
        var s = input.trim()
            .replace('−', '-').replace('–', '-')
            .replace('·', '*').replace('⋅', '*').replace('×', '*')
            .replace("x⃗", "x").replace("⃗", "")
            .replace("₁", "1").replace("₂", "2").replace("₃", "3")
            .replace("x_1", "x1").replace("x_2", "x2").replace("x_3", "x3")
            .replace('[', '(').replace(']', ')')
        // A name in front: "g:", "E :", "P".
        s = s.replace(Regex("^[A-Za-z][A-Za-z0-9']*\\s*:\\s*"), "")
        // "x = (1|2|3) + t(...)", but not the plane "x = 3".
        val vectorEquation = Regex("^(x|X|OX)\\s*=\\s*")
        if (vectorEquation.containsMatchIn(s) && s.contains('(')) s = s.replace(vectorEquation, "")
        s = s.replace(Regex("^[A-Z]\\s*(?=\\()"), "")
        if (s.isBlank()) throw MathError(enterObject())
        return when {
            s.contains('=') -> coordinateForm(s)
            s.contains('(') -> vectorForm(s)
            else -> SpaceObject.Point(components(s))
        }
    }

    private fun enterObject() = tr(
        "Enter a point (1|2|3), a line (1|2|3) + t(1|0|1) or a plane 2x + y − z = 4",
        "Punkt (1|2|3), Gerade (1|2|3) + t(1|0|1) oder Ebene 2x₁ + x₂ − x₃ = 4 eingeben",
    )

    private fun number(text: String): Rational {
        val t = text.trim()
        val v = try {
            Units.parseAmount(t)
        } catch (e: MathError) {
            throw MathError(tr("'$t' is not a number", "„$t“ ist keine Zahl"))
        }
        return (v as? Value.Exact)?.r
            ?: throw MathError(tr("Use whole numbers, fractions or decimals", "Ganze Zahlen, Brüche oder Dezimalzahlen verwenden"))
    }

    /** "1|2|3", "1; 2; 3", "1, 2, 3" or "1 2 3". */
    private fun components(inner: String): V3 {
        val t = inner.trim()
        val parts = when {
            t.contains('|') -> t.split('|')
            t.contains(';') -> t.split(';')
            t.count { it == ',' } == 2 -> t.split(',')
            else -> t.split(Regex("\\s+"))
        }.map { it.trim() }
        if (parts.size != 3 || parts.any { it.isEmpty() }) {
            throw MathError(tr("A vector has three coordinates, for example (1|2|3)", "Ein Vektor hat drei Koordinaten, zum Beispiel (1|2|3)"))
        }
        return V3(number(parts[0]), number(parts[1]), number(parts[2]))
    }

    /** Splits at + and − outside brackets, keeping the sign with each term. */
    private fun terms(s: String): List<Pair<Boolean, String>> {
        val out = mutableListOf<Pair<Boolean, String>>()
        var depth = 0
        var negative = false
        val cur = StringBuilder()
        for (c in s) {
            when {
                c == '(' -> { depth++; cur.append(c) }
                c == ')' -> { depth--; cur.append(c) }
                depth == 0 && (c == '+' || c == '-') && cur.isNotBlank() && !cur.trimEnd().endsWith('*') -> {
                    out += negative to cur.toString().trim()
                    cur.clear()
                    negative = c == '-'
                }
                depth == 0 && (c == '+' || c == '-') && cur.isBlank() -> if (c == '-') negative = !negative
                else -> cur.append(c)
            }
        }
        if (cur.isNotBlank()) out += negative to cur.toString().trim()
        return out
    }

    private val vectorTerm = Regex("^(?:([0-9.,/]+|[$paramLetters])\\s*\\*?\\s*)?\\((.*)\\)\\s*(?:\\*?\\s*([$paramLetters]))?$")

    private fun vectorForm(s: String): SpaceObject {
        var base = V3.ZERO
        var hasBase = false
        val directions = linkedMapOf<Char, V3>()
        for ((negative, term) in terms(s)) {
            val m = vectorTerm.matchEntire(term) ?: throw MathError(enterObject())
            val prefix = m.groupValues[1]
            val suffix = m.groupValues[3]
            var v = components(m.groupValues[2])
            if (negative) v = -v
            val param = (prefix.takeIf { it.length == 1 && it[0] in paramLetters } ?: suffix.takeIf { it.isNotEmpty() })?.get(0)
            if (prefix.isNotEmpty() && param != prefix.getOrNull(0)) v = v * number(prefix)
            if (param == null) {
                base += v; hasBase = true
            } else {
                directions[param] = (directions[param] ?: V3.ZERO) + v
            }
        }
        if (!hasBase && directions.isEmpty()) throw MathError(enterObject())
        val dirs = directions.values.toList()
        return when (dirs.size) {
            0 -> SpaceObject.Point(base)
            1 -> {
                if (dirs[0].isZero) throw MathError(tr("The direction vector cannot be zero", "Der Richtungsvektor darf nicht der Nullvektor sein"))
                SpaceObject.Line(base, dirs[0])
            }
            2 -> {
                val n = dirs[0] cross dirs[1]
                if (n.isZero) throw MathError(tr("The two direction vectors are parallel, so this is not a plane", "Die Spannvektoren sind parallel, das ist keine Ebene"))
                val np = primitive(n)
                SpaceObject.Plane(np, np dot base, base, dirs[0], dirs[1], fromCoordinates = false)
            }
            else -> throw MathError(tr("Use at most two parameters", "Höchstens zwei Parameter verwenden"))
        }
    }

    /** "2x + y − z = 4" or "2x1 + x2 − x3 = 4". */
    private fun coordinateForm(s: String): SpaceObject {
        val sides = s.split('=')
        if (sides.size != 2) throw MathError(enterObject())
        val t = sides.map { it.replace("x1", "x").replace("x2", "y").replace("x3", "z") }
        val (l, lc) = linear(t[0])
        val (r, rc) = linear(t[1])
        val n = l - r
        val d = rc - lc
        if (n.isZero) throw MathError(tr("A plane needs at least one of x, y and z", "Eine Ebene braucht mindestens eine der Variablen x₁, x₂, x₃"))
        val a = when {
            !n.x.isZero -> V3(d / n.x, Rational.ZERO, Rational.ZERO)
            !n.y.isZero -> V3(Rational.ZERO, d / n.y, Rational.ZERO)
            else -> V3(Rational.ZERO, Rational.ZERO, d / n.z)
        }
        val (u, v) = spanning(n)
        return SpaceObject.Plane(n, d, a, u, v, fromCoordinates = true)
    }

    private val linearTerm = Regex("^([0-9.,]+(?:/[0-9.,]+)?)?\\*?([xyz])?$")

    private fun linear(side: String): Pair<V3, Rational> {
        var x = Rational.ZERO
        var y = Rational.ZERO
        var z = Rational.ZERO
        var c = Rational.ZERO
        val clean = side.replace(" ", "")
        if (clean.isEmpty()) throw MathError(enterObject())
        for ((negative, term) in terms(clean)) {
            val m = linearTerm.matchEntire(term) ?: throw MathError(enterObject())
            val coef = m.groupValues[1].takeIf { it.isNotEmpty() }?.let { frac ->
                frac.split('/').map { Rational.parseDecimal(it.replace(',', '.')) }.reduce { a, b -> a / b }
            } ?: Rational.ONE
            if (m.groupValues[1].isEmpty() && m.groupValues[2].isEmpty()) throw MathError(enterObject())
            val k = if (negative) -coef else coef
            when (m.groupValues[2]) {
                "x" -> x += k
                "y" -> y += k
                "z" -> z += k
                else -> c += k
            }
        }
        return V3(x, y, z) to c
    }

    /** Two direction vectors perpendicular to [n]. */
    private fun spanning(n: V3): Pair<V3, V3> {
        val zero = Rational.ZERO
        val (u, v) = when {
            !n.x.isZero -> V3(-n.y, n.x, zero) to V3(-n.z, zero, n.x)
            !n.y.isZero -> V3(n.y, -n.x, zero) to V3(zero, -n.z, n.y)
            else -> V3(n.z, zero, -n.x) to V3(zero, n.z, -n.y)
        }
        return primitive(u) to primitive(v)
    }

    /** The shortest whole-number vector in the same direction: (1/2, 1, 3/2) becomes (1, 2, 3). */
    fun primitive(v: V3): V3 {
        if (v.isZero) return v
        val lcm = v.coords.fold(BigInteger.ONE) { acc, r -> acc / acc.gcd(r.den) * r.den }
        val ints = v.coords.map { (it * Rational.of(lcm)).num }
        val g = ints.fold(BigInteger.ZERO) { acc, n -> acc.gcd(n) }
        return V3(Rational.of(ints[0], g), Rational.of(ints[1], g), Rational.of(ints[2], g))
    }

    // ---------- Writing ----------

    private fun f(r: Rational) = NumberFormat.fraction(r)

    fun vec(v: V3): String = "(" + v.coords.joinToString(tr(", ", " | ")) { f(it) } + ")"

    private fun point(name: String, v: V3) = name + vec(v)

    private fun varNames() = if (I18n.language == Language.DE) listOf("x₁", "x₂", "x₃") else listOf("x", "y", "z")

    fun coordinateText(n: V3, d: Rational): String {
        val sb = StringBuilder()
        n.coords.zip(varNames()).forEach { (c, name) ->
            if (c.isZero) return@forEach
            val abs = c.abs()
            val coef = if (abs == Rational.ONE) "" else f(abs)
            if (sb.isEmpty()) sb.append(if (c.signum < 0) "−" else "") else sb.append(if (c.signum < 0) " − " else " + ")
            sb.append(coef).append(name)
        }
        return "$sb = ${f(d)}"
    }

    private fun lineText(name: String, l: SpaceObject.Line, param: String) = "$name: x = ${vec(l.a)} + $param · ${vec(l.u)}"

    private fun planeParamText(name: String, p: SpaceObject.Plane) = "$name: x = ${vec(p.a)} + r · ${vec(p.u)} + s · ${vec(p.v)}"

    private fun normalText(name: String, p: SpaceObject.Plane) = "$name: (x − ${vec(p.a)}) · ${vec(p.n)} = 0"

    /** √r exactly, simplified ("3√2/7"), and as a decimal. */
    fun sqrtText(r: Rational): String {
        if (r.isZero) return "0"
        val (k, m) = squareFree(r.num * r.den)
        val coef = Rational.of(k, r.den)
        val exact = when {
            m == BigInteger.ONE -> f(coef)
            coef == Rational.ONE -> "√$m"
            coef.isInteger -> "${coef.num}√$m"
            coef.num == BigInteger.ONE -> "√$m/${coef.den}"
            else -> "${coef.num}√$m/${coef.den}"
        }
        return if (m == BigInteger.ONE) exact else "$exact ≈ ${geo(sqrt(r.toDouble()))}"
    }

    private fun sqrtDouble(r: Rational) = sqrt(r.toDouble())

    /** n = k² · m with m square-free (small factors only for huge numbers). */
    private fun squareFree(n0: BigInteger): Pair<BigInteger, BigInteger> {
        var n = n0
        var k = BigInteger.ONE
        var m = BigInteger.ONE
        var i = BigInteger.TWO
        var tries = 0
        while (i * i <= n && tries < 100_000) {
            var e = 0
            while ((n % i).signum() == 0) { n /= i; e++ }
            k *= i.pow(e / 2)
            if (e % 2 == 1) m *= i
            i += BigInteger.ONE
            tries++
        }
        m *= n
        return k to m
    }

    private fun lengthStep(name: String, v: V3): Step {
        val sq = v.coords.joinToString(" + ") { c -> if (c.signum < 0 || !c.isInteger) "(${f(c)})²" else "${f(c)}²" }
        return Step(
            tr("Length: square root of the sum of squares", "Betrag: Wurzel aus der Summe der Quadrate"),
            "$name = √($sq) = ${sqrtText(v.lengthSquared())}",
        )
    }

    private fun degrees(rad: Double) = geo(Math.toDegrees(rad)) + "°"

    private fun clamp(d: Double) = d.coerceIn(-1.0, 1.0)

    // ---------- One object ----------

    fun analyze(first: String, second: String): ToolResult? {
        val a = first.takeIf { it.isNotBlank() }?.let { parse(it) }
        val b = second.takeIf { it.isNotBlank() }?.let { parse(it) }
        return when {
            a != null && b != null -> two(a, b)
            a != null -> one(a)
            b != null -> one(b)
            else -> null
        }
    }

    private fun one(o: SpaceObject): ToolResult = when (o) {
        is SpaceObject.Point -> ToolResult(
            listOf(
                tr("Point / vector", "Punkt / Vektor") to point("P", o.p),
                tr("Length", "Betrag") to "|p| = ${sqrtText(o.p.lengthSquared())}",
            ),
            listOf(lengthStep("|p|", o.p)),
        )
        is SpaceObject.Line -> {
            val steps = mutableListOf<Step>()
            val answers = mutableListOf(tr("Line", "Gerade") to lineText("g", o, "t"))
            val planes = if (I18n.language == Language.DE) listOf("x₂x₃", "x₁x₃", "x₁x₂") else listOf("yz", "xz", "xy")
            for (i in 0..2) {
                val ui = o.u.coords[i]
                if (ui.isZero) continue
                val t = -o.a.coords[i] / ui
                val s = o.a + o.u * t
                val label = tr("Crosses the ${planes[i]}-plane", "Spurpunkt mit der ${planes[i]}-Ebene")
                answers += label to point("S", s)
                steps += Step(
                    tr("${varNames()[i]} = 0 for the ${planes[i]}-plane", "${planes[i]}-Ebene: ${varNames()[i]} = 0 setzen"),
                    "${f(o.a.coords[i])} + t · ${paren(ui)} = 0  ⇒  t = ${f(t)}  ⇒  S${vec(s)}",
                )
            }
            ToolResult(answers, steps)
        }
        is SpaceObject.Plane -> {
            val steps = mutableListOf<Step>()
            if (o.fromCoordinates) {
                steps += Step(tr("Read off the normal vector", "Normalenvektor ablesen"), "n = ${vec(o.n)}")
                steps += Step(tr("A point on the plane", "Ein Punkt der Ebene (Stützpunkt)"), point("A", o.a))
                steps += Step(
                    tr("Two direction vectors perpendicular to n (dot product 0)", "Zwei Spannvektoren senkrecht zu n (Skalarprodukt 0)"),
                    "u = ${vec(o.u)},  v = ${vec(o.v)}",
                )
            } else {
                steps += Step(
                    tr("Normal vector with the cross product", "Normalenvektor mit dem Kreuzprodukt"),
                    "${vec(o.u)} × ${vec(o.v)} = ${vec(o.u cross o.v)}" + if (o.u cross o.v != o.n) "  →  n = ${vec(o.n)}" else "",
                )
                steps += Step(tr("Insert the point A to get d", "Stützpunkt A einsetzen, um d zu bestimmen"), "d = n · A = ${f(o.d)}")
            }
            val answers = mutableListOf<Pair<String, String>>()
            val coord = tr("Coordinate form", "Koordinatenform") to "E: " + coordinateText(o.n, o.d)
            val param = tr("Parametric form", "Parameterform") to planeParamText("E", o)
            if (o.fromCoordinates) { answers += param; answers += coord } else { answers += coord; answers += param }
            answers += tr("Normal form", "Normalenform") to normalText("E", o)
            for (i in 0..2) {
                val ni = o.n.coords[i]
                if (ni.isZero) continue
                val p = V3.ZERO.coords.toMutableList().also { it[i] = o.d / ni }
                answers += tr("Crosses the ${varNames()[i]}-axis", "Spurpunkt mit der ${varNames()[i]}-Achse") to point("S${i + 1}", V3(p[0], p[1], p[2]))
            }
            ToolResult(answers, steps)
        }
    }

    private fun paren(r: Rational) = if (r.signum < 0) "(${f(r)})" else f(r)

    // ---------- Two objects ----------

    private fun rank(o: SpaceObject) = when (o) {
        is SpaceObject.Point -> 0
        is SpaceObject.Line -> 1
        is SpaceObject.Plane -> 2
    }

    private fun two(a0: SpaceObject, b0: SpaceObject): ToolResult {
        val (a, b) = if (rank(a0) <= rank(b0)) a0 to b0 else b0 to a0
        return when (a) {
            is SpaceObject.Point -> when (b) {
                is SpaceObject.Point -> pointPoint(a.p, b.p)
                is SpaceObject.Line -> pointLine(a.p, b)
                is SpaceObject.Plane -> pointPlane(a.p, b)
            }
            is SpaceObject.Line -> when (b) {
                is SpaceObject.Line -> lineLine(a, b)
                is SpaceObject.Plane -> linePlane(a, b)
                is SpaceObject.Point -> error("sorted")
            }
            is SpaceObject.Plane -> planePlane(a, b as SpaceObject.Plane)
        }
    }

    private fun distanceAnswer(d2: Rational) = tr("Distance", "Abstand") to "d = ${sqrtText(d2)}"

    private fun decimal(d: Double) = NumberFormat.decimal(d).replace('−', '-').replace(',', '.')

    private fun pointPoint(p: V3, q: V3): ToolResult {
        val pq = q - p
        val mid = (p + q) * Rational.of(1, 2)
        val steps = mutableListOf(
            Step(tr("Connecting vector: end minus start", "Verbindungsvektor: Ende minus Anfang"), "PQ = ${vec(q)} − ${vec(p)} = ${vec(pq)}"),
            lengthStep("|PQ|", pq),
            Step(tr("Midpoint: average of the coordinates", "Mittelpunkt: Mittelwert der Koordinaten"), point("M", mid)),
        )
        val answers = mutableListOf(
            distanceAnswer(pq.lengthSquared()),
            tr("Connecting vector", "Verbindungsvektor") to "PQ = ${vec(pq)}",
            tr("Midpoint", "Mittelpunkt") to point("M", mid),
            tr("Dot product", "Skalarprodukt") to "p · q = ${f(p dot q)}",
            tr("Cross product", "Kreuzprodukt") to "p × q = ${vec(p cross q)}",
        )
        steps += Step(tr("Dot product: multiply and add the coordinates", "Skalarprodukt: Koordinaten multiplizieren und addieren"), "${vec(p)} · ${vec(q)} = ${f(p dot q)}")
        if (!p.isZero && !q.isZero) {
            val c = (p dot q).toDouble() / (sqrtDouble(p.lengthSquared()) * sqrtDouble(q.lengthSquared()))
            val angle = acos(clamp(c))
            answers += tr("Angle between the vectors", "Winkel zwischen den Vektoren") to "≈ ${degrees(angle)}"
            steps += Step(
                tr("Angle: cos α = (p · q)/(|p| · |q|)", "Winkel: cos α = (p · q)/(|p| · |q|)"),
                "cos α = ${f(p dot q)}/(${sqrtText(p.lengthSquared()).substringBefore(" ≈")} · ${sqrtText(q.lengthSquared()).substringBefore(" ≈")})  ⇒  α ≈ ${degrees(angle)}",
            )
            if ((p dot q).isZero) answers += "" to tr("The vectors are perpendicular", "Die Vektoren sind orthogonal")
        }
        return ToolResult(answers, steps, decimal(sqrtDouble(pq.lengthSquared())))
    }

    private fun pointLine(p: V3, g: SpaceObject.Line): ToolResult {
        val ap = p - g.a
        val t = (ap dot g.u) / g.u.lengthSquared()
        val foot = g.a + g.u * t
        val steps = mutableListOf(
            Step(tr("Point test: is P − A a multiple of u?", "Punktprobe: Ist P − A ein Vielfaches von u?"), "${vec(p)} − ${vec(g.a)} = ${vec(ap)}"),
        )
        if (ap.isParallelTo(g.u)) {
            steps += Step(tr("Yes, so P lies on g", "Ja, also liegt P auf g"), "t = ${f(t)}")
            return ToolResult(
                listOf(tr("Position", "Lage") to tr("P lies on g", "P liegt auf g"), tr("Parameter", "Parameter") to "t = ${f(t)}"),
                steps,
            )
        }
        steps += Step(tr("No, so P is not on g", "Nein, also liegt P nicht auf g"), "")
        steps += Step(
            tr("Foot of the perpendicular F = A + t·u with (F − P) · u = 0", "Lotfußpunkt F = A + t·u mit (F − P) · u = 0"),
            "t = ((P − A) · u)/(u · u) = ${f(ap dot g.u)}/${f(g.u.lengthSquared())} = ${f(t)}  ⇒  F${vec(foot)}",
        )
        val pf = foot - p
        steps += lengthStep("d = |PF|", pf)
        return ToolResult(
            listOf(
                distanceAnswer(pf.lengthSquared()),
                tr("Position", "Lage") to tr("P does not lie on g", "P liegt nicht auf g"),
                tr("Foot of the perpendicular", "Lotfußpunkt") to point("F", foot),
            ),
            steps,
            decimal(sqrtDouble(pf.lengthSquared())),
        )
    }

    /** Signed value n·P − d and the Hesse normal form distance. */
    private fun pointPlane(p: V3, e: SpaceObject.Plane): ToolResult {
        val value = (e.n dot p) - e.d
        val steps = mutableListOf(
            Step(tr("Insert P into the coordinate form", "P in die Koordinatenform einsetzen"), "${f(e.n dot p)} ${if (value.isZero) "=" else "≠"} ${f(e.d)}"),
        )
        if (value.isZero) {
            return ToolResult(listOf(tr("Position", "Lage") to tr("P lies in E", "P liegt in E")), steps)
        }
        val n2 = e.n.lengthSquared()
        val d2 = value * value / n2
        steps += Step(
            tr("Distance with the Hesse normal form: d = |n · P − d|/|n|", "Abstand mit der Hesseschen Normalform: d = |n · P − d|/|n|"),
            "d = |${f(e.n dot p)} − ${paren(e.d)}|/${sqrtText(n2).substringBefore(" ≈")} = ${sqrtText(d2)}",
        )
        val foot = p - e.n * (value / n2)
        steps += Step(tr("Foot of the perpendicular: from P along n", "Lotfußpunkt: von P aus entlang n"), point("F", foot))
        return ToolResult(
            listOf(
                distanceAnswer(d2),
                tr("Position", "Lage") to tr("P does not lie in E", "P liegt nicht in E"),
                tr("Foot of the perpendicular", "Lotfußpunkt") to point("F", foot),
            ),
            steps,
            decimal(sqrtDouble(d2)),
        )
    }

    private fun lineLine(g: SpaceObject.Line, h: SpaceObject.Line): ToolResult {
        val steps = mutableListOf<Step>()
        val ab = h.a - g.a
        val parallel = g.u.isParallelTo(h.u)
        steps += Step(
            tr("Are the direction vectors multiples of each other?", "Sind die Richtungsvektoren Vielfache voneinander?"),
            "${vec(g.u)}, ${vec(h.u)}: " + if (parallel) tr("yes", "ja") else tr("no", "nein"),
        )
        if (parallel) {
            if (ab.isParallelTo(g.u)) {
                steps += Step(tr("The point of h lies on g", "Der Stützpunkt von h liegt auf g"), "")
                return ToolResult(listOf(tr("Position", "Lage") to tr("g and h are identical", "g und h sind identisch")), steps)
            }
            val t = (ab dot g.u) / g.u.lengthSquared()
            val foot = g.a + g.u * t
            val d2 = (foot - h.a).lengthSquared()
            steps += Step(tr("The point of h is not on g, so they are parallel", "Der Stützpunkt von h liegt nicht auf g, also sind sie parallel"), "")
            steps += Step(tr("Distance = distance of B from g", "Abstand = Abstand des Punktes B von g"), "F${vec(foot)},  d = ${sqrtText(d2)}")
            return ToolResult(listOf(tr("Position", "Lage") to tr("g and h are parallel", "g und h sind parallel"), distanceAnswer(d2)), steps, decimal(sqrtDouble(d2)))
        }
        val n = g.u cross h.u
        val triple = ab dot n
        val angle = Math.toDegrees(acos(clamp(kotlin.math.abs((g.u dot h.u).toDouble()) / (sqrtDouble(g.u.lengthSquared()) * sqrtDouble(h.u.lengthSquared())))))
        val angleAnswer = tr("Angle", "Schnittwinkel") to "≈ ${geo(angle)}°"
        if (!triple.isZero) {
            val np = primitive(n)
            val d2 = (ab dot np) * (ab dot np) / np.lengthSquared()
            steps += Step(
                tr("Equate the lines: no solution", "Gleichsetzen: das Gleichungssystem hat keine Lösung"),
                "${vec(g.a)} + s · ${vec(g.u)} = ${vec(h.a)} + t · ${vec(h.u)}",
            )
            steps += Step(tr("Common normal vector", "Gemeinsamer Normalenvektor"), "n = ${vec(g.u)} × ${vec(h.u)} → ${vec(np)}")
            steps += Step(
                tr("Distance: d = |(B − A) · n|/|n|", "Abstand: d = |(B − A) · n|/|n|"),
                "d = |${vec(ab)} · ${vec(np)}|/${sqrtText(np.lengthSquared()).substringBefore(" ≈")} = ${sqrtText(d2)}",
            )
            return ToolResult(
                listOf(tr("Position", "Lage") to tr("g and h are skew", "g und h sind windschief"), distanceAnswer(d2)),
                steps,
                decimal(sqrtDouble(d2)),
            )
        }
        val s = ((ab cross h.u) dot n) / n.lengthSquared()
        val t = ((ab cross g.u) dot n) / n.lengthSquared()
        val point = g.a + g.u * s
        steps += Step(
            tr("Equate the lines and solve for s and t", "Gleichsetzen und nach s und t lösen"),
            "${vec(g.a)} + s · ${vec(g.u)} = ${vec(h.a)} + t · ${vec(h.u)}  ⇒  s = ${f(s)}, t = ${f(t)}",
        )
        steps += Step(tr("Insert s into g", "s in g einsetzen"), point("S", point))
        steps += Step(tr("Angle: cos α = |u · v|/(|u| · |v|)", "Schnittwinkel: cos α = |u · v|/(|u| · |v|)"), "α ≈ ${geo(angle)}°")
        return ToolResult(
            listOf(
                tr("Intersection point", "Schnittpunkt") to point("S", point),
                tr("Position", "Lage") to tr("g and h intersect", "g und h schneiden sich"),
                angleAnswer,
            ),
            steps,
        )
    }

    private fun linePlane(g: SpaceObject.Line, e: SpaceObject.Plane): ToolResult {
        val nu = e.n dot g.u
        val na = e.n dot g.a
        val steps = mutableListOf(
            Step(
                tr("Insert g into the coordinate form of E", "g in die Koordinatenform von E einsetzen"),
                "${coordinateText(e.n, e.d)}  ⇒  ${f(na)} + ${paren(nu)} · t = ${f(e.d)}",
            ),
        )
        if (nu.isZero) {
            if (na == e.d) {
                steps += Step(tr("True for every t", "Wahr für jedes t"), "")
                return ToolResult(listOf(tr("Position", "Lage") to tr("g lies in E", "g liegt in E")), steps)
            }
            val d2 = (na - e.d) * (na - e.d) / e.n.lengthSquared()
            steps += Step(tr("No t solves this, so g is parallel to E", "Kein t erfüllt das, also ist g parallel zu E"), "")
            steps += Step(tr("Distance of a point of g from E", "Abstand eines Punktes von g zu E"), "d = ${sqrtText(d2)}")
            return ToolResult(listOf(tr("Position", "Lage") to tr("g is parallel to E", "g ist parallel zu E"), distanceAnswer(d2)), steps, decimal(sqrtDouble(d2)))
        }
        val t = (e.d - na) / nu
        val s = g.a + g.u * t
        steps += Step(tr("Solve for t", "Nach t auflösen"), "t = ${f(t)}")
        steps += Step(tr("Insert t into g", "t in g einsetzen"), point("S", s))
        val sinA = kotlin.math.abs(nu.toDouble()) / (sqrtDouble(e.n.lengthSquared()) * sqrtDouble(g.u.lengthSquared()))
        val angle = asin(clamp(sinA))
        steps += Step(tr("Angle: sin α = |n · u|/(|n| · |u|)", "Schnittwinkel: sin α = |n · u|/(|n| · |u|)"), "α ≈ ${degrees(angle)}")
        return ToolResult(
            listOf(
                tr("Intersection point", "Schnittpunkt") to point("S", s),
                tr("Position", "Lage") to tr("g intersects E", "g schneidet E"),
                tr("Angle", "Schnittwinkel") to "≈ ${degrees(angle)}",
            ),
            steps,
        )
    }

    private fun planePlane(e: SpaceObject.Plane, other: SpaceObject.Plane): ToolResult {
        val steps = mutableListOf<Step>()
        val dir = e.n cross other.n
        if (dir.isZero) {
            // Parallel normals: same plane when a point of F lies in E.
            val value = (e.n dot other.a) - e.d
            steps += Step(tr("The normal vectors are multiples of each other", "Die Normalenvektoren sind Vielfache voneinander"), "${vec(e.n)}, ${vec(other.n)}")
            if (value.isZero) {
                return ToolResult(listOf(tr("Position", "Lage") to tr("E and F are identical", "E und F sind identisch")), steps)
            }
            val d2 = value * value / e.n.lengthSquared()
            steps += Step(tr("Distance of a point of F from E", "Abstand eines Punktes von F zu E"), "d = ${sqrtText(d2)}")
            return ToolResult(listOf(tr("Position", "Lage") to tr("E and F are parallel", "E und F sind parallel"), distanceAnswer(d2)), steps, decimal(sqrtDouble(d2)))
        }
        val u = primitive(dir)
        // A point on both planes: set the coordinate where u is not zero to 0 and solve the 2×2 system.
        val i = (0..2).first { !u.coords[it].isZero }
        val (j, k) = (0..2).filter { it != i }
        val a1 = e.n.coords[j]; val b1 = e.n.coords[k]; val c1 = e.d
        val a2 = other.n.coords[j]; val b2 = other.n.coords[k]; val c2 = other.d
        val det = a1 * b2 - a2 * b1
        val pj = (c1 * b2 - c2 * b1) / det
        val pk = (a1 * c2 - a2 * c1) / det
        val coords = MutableList(3) { Rational.ZERO }
        coords[j] = pj; coords[k] = pk
        val p = V3(coords[0], coords[1], coords[2])
        val line = SpaceObject.Line(p, u)
        steps += Step(tr("Direction of the line: cross product of the normals", "Richtung der Schnittgeraden: Kreuzprodukt der Normalenvektoren"), "${vec(e.n)} × ${vec(other.n)} = ${vec(dir)}" + if (u != dir) "  →  ${vec(u)}" else "")
        steps += Step(
            tr("A point on both planes: set ${varNames()[i]} = 0 and solve", "Gemeinsamer Punkt: ${varNames()[i]} = 0 setzen und das Gleichungssystem lösen"),
            "${coordinateText(e.n, e.d)};  ${coordinateText(other.n, other.d)}  ⇒  ${point("P", p)}",
        )
        val c = kotlin.math.abs((e.n dot other.n).toDouble()) / (sqrtDouble(e.n.lengthSquared()) * sqrtDouble(other.n.lengthSquared()))
        val angle = acos(clamp(c))
        steps += Step(tr("Angle: cos α = |n₁ · n₂|/(|n₁| · |n₂|)", "Schnittwinkel: cos α = |n₁ · n₂|/(|n₁| · |n₂|)"), "α ≈ ${degrees(angle)}")
        return ToolResult(
            listOf(
                tr("Line of intersection", "Schnittgerade") to lineText("s", line, "t"),
                tr("Position", "Lage") to tr("E and F intersect", "E und F schneiden sich"),
                tr("Angle", "Schnittwinkel") to "≈ ${degrees(angle)}",
            ),
            steps,
        )
    }
}

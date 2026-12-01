package io.github.borisbrock.mathkit.core

/** Reads the small number fields of form-like tools (percent, interest, binomial). */
object ToolNumbers {

    /**
     * The value typed in a field, or null when it is empty. A trailing "%"
     * or "€" is ignored, so "15 %" in a percent field reads as 15.
     */
    fun read(text: String, name: String): Value? {
        val t = text.trim().removeSuffix("%").removeSuffix("€").trim()
        if (t.isEmpty()) return null
        return try {
            Units.parseAmount(t)
        } catch (e: MathError) {
            throw MathError(tr("$name: not a number", "$name: keine Zahl"))
        } catch (e: ArithmeticException) {
            throw MathError(tr("$name: not a number", "$name: keine Zahl"))
        }
    }

    /** "12" or "0.333333333333" (with a comma in German). */
    fun show(v: Value): String = NumberFormat.decimal(v)

    /** "=" for an exact decimal, "≈" when [v] is shown rounded. */
    fun eq(v: Value): String = if (NumberFormat.isDecimalRounded(v)) "≈" else "="

    /** A value as calculator input. */
    fun typeable(v: Value): String = NumberFormat.decimal(v).replace('−', '-').replace(',', '.')

    internal fun positive(v: Value, name: String) {
        if (v.toDouble() <= 0) throw MathError(tr("$name must be greater than 0", "$name muss größer als 0 sein"))
    }

    internal fun nonZero(v: Value, name: String) {
        if (v.isZero) throw MathError(tr("$name cannot be 0", "$name darf nicht 0 sein"))
    }
}

/**
 * Percentages the German school way: base value G (Grundwert), percentage
 * W (Prozentwert) and rate p % (Prozentsatz); increases and decreases with
 * the growth factor q; and the rule of three (Dreisatz).
 */
object PercentTools {

    private val HUNDRED = Value.of(100)
    private val ONE = Value.of(1)

    private fun times() = "·"
    private fun divide() = tr("÷", ":")

    /** Give two of base, part and rate (in percent); the third is worked out. */
    fun percent(base: String, part: String, rate: String): ToolResult? {
        val g = ToolNumbers.read(base, "G")
        val w = ToolNumbers.read(part, "W")
        val p = ToolNumbers.read(rate, "p")
        val given = listOfNotNull(g, w, p).size
        if (given < 2) return null
        if (given == 3) throw MathError(tr("Leave the value you are looking for empty", "Das gesuchte Feld leer lassen"))
        val steps = mutableListOf<Step>()
        val show = ToolNumbers::show
        return when {
            w == null -> {
                val pd = p!! / HUNDRED
                val result = g!! * pd
                steps += rateAsDecimal(p, pd)
                steps += Step(
                    tr("Part = base × rate", "Prozentwert: W = G · p %"),
                    "W = ${show(g)} ${times()} ${show(pd)} ${ToolNumbers.eq(result)} ${show(result)}",
                )
                ToolResult(listOf(tr("Part W", "Prozentwert W") to show(result)), steps, ToolNumbers.typeable(result))
            }
            g == null -> {
                val pd = p!! / HUNDRED
                ToolNumbers.nonZero(pd, "p")
                val result = w / pd
                steps += rateAsDecimal(p, pd)
                steps += Step(
                    tr("Base = part ÷ rate", "Grundwert: G = W : p %"),
                    "G = ${show(w)} ${divide()} ${show(pd)} ${ToolNumbers.eq(result)} ${show(result)}",
                )
                ToolResult(listOf(tr("Base G", "Grundwert G") to show(result)), steps, ToolNumbers.typeable(result))
            }
            else -> {
                ToolNumbers.nonZero(g, "G")
                val pd = w!! / g
                val result = pd * HUNDRED
                steps += Step(
                    tr("Rate = part ÷ base", "Prozentsatz: p % = W : G"),
                    "p % = ${show(w)} ${divide()} ${show(g)} ${ToolNumbers.eq(pd)} ${show(pd)}",
                )
                steps += Step(tr("As a percentage: × 100", "In Prozent: mal 100"), "${show(pd)} = ${show(result)} %")
                ToolResult(listOf(tr("Rate p", "Prozentsatz p") to "${show(result)} %"), steps, ToolNumbers.typeable(result))
            }
        }
    }

    private fun rateAsDecimal(p: Value, pd: Value) =
        Step(tr("Write the rate as a decimal", "Prozentsatz als Dezimalzahl"), "${ToolNumbers.show(p)} % = ${ToolNumbers.show(pd)}")

    /**
     * Increase or decrease by a percentage. [change] is in percent, negative
     * for a decrease ("−20" for 20 % off). Give two of the three values.
     */
    fun change(base: String, change: String, result: String): ToolResult? {
        val g = ToolNumbers.read(base, "G")
        val p = ToolNumbers.read(change, "p")
        val n = ToolNumbers.read(result, tr("New value", "Neuer Wert"))
        val given = listOfNotNull(g, p, n).size
        if (given < 2) return null
        if (given == 3) throw MathError(tr("Leave the value you are looking for empty", "Das gesuchte Feld leer lassen"))
        val show = ToolNumbers::show
        val steps = mutableListOf<Step>()
        fun factorStep(pv: Value, q: Value) {
            val pd = pv / HUNDRED
            val sign = if (pd.toDouble() < 0) "−" else "+"
            steps += Step(
                tr("Growth factor q = 1 + p %", "Wachstumsfaktor: q = 1 + p %"),
                "q = 1 $sign ${show(if (pd.toDouble() < 0) -pd else pd)} = ${show(q)}",
            )
        }
        return when {
            n == null -> {
                val q = ONE + p!! / HUNDRED
                factorStep(p, q)
                val value = g!! * q
                steps += Step(
                    if (p.toDouble() >= 0) tr("New value = base × q", "Vermehrter Grundwert: G⁺ = G · q")
                    else tr("New value = base × q", "Verminderter Grundwert: G⁻ = G · q"),
                    "${show(g)} ${times()} ${show(q)} ${ToolNumbers.eq(value)} ${show(value)}",
                )
                val diff = value - g
                ToolResult(
                    listOf(
                        tr("New value", "Neuer Wert") to show(value),
                        tr("Difference", "Unterschied") to signed(diff),
                    ),
                    steps,
                    ToolNumbers.typeable(value),
                )
            }
            g == null -> {
                val q = ONE + p!! / HUNDRED
                ToolNumbers.nonZero(q, "q")
                factorStep(p, q)
                val value = n / q
                steps += Step(
                    tr("Original value = new value ÷ q", "Grundwert: G = neuer Wert : q"),
                    "G = ${show(n)} ${divide()} ${show(q)} ${ToolNumbers.eq(value)} ${show(value)}",
                )
                ToolResult(listOf(tr("Original value G", "Grundwert G") to show(value)), steps, ToolNumbers.typeable(value))
            }
            else -> {
                ToolNumbers.nonZero(g, "G")
                val q = n!! / g
                val pv = (q - ONE) * HUNDRED
                steps += Step(
                    tr("Growth factor q = new value ÷ base", "Wachstumsfaktor: q = neuer Wert : G"),
                    "q = ${show(n)} ${divide()} ${show(g)} ${ToolNumbers.eq(q)} ${show(q)}",
                )
                steps += Step(
                    tr("Change in percent: (q − 1) × 100", "Änderung in Prozent: (q − 1) · 100"),
                    "(${show(q)} − 1) ${times()} 100 ${ToolNumbers.eq(pv)} ${signed(pv)} %",
                )
                val label = when {
                    pv.toDouble() > 0 -> tr("Increase", "Erhöhung")
                    pv.toDouble() < 0 -> tr("Decrease", "Senkung")
                    else -> tr("Change", "Änderung")
                }
                ToolResult(listOf(label to "${signed(pv)} %"), steps, ToolNumbers.typeable(pv))
            }
        }
    }

    private fun signed(v: Value): String = if (v.toDouble() > 0) "+" + ToolNumbers.show(v) else ToolNumbers.show(v)

    /**
     * Rule of three (Dreisatz): [a1] belongs to [b1]; what belongs to [a2]?
     * Proportional: twice as much of one, twice as much of the other.
     * Inverse: twice as many workers, half the days.
     */
    fun ruleOfThree(a1: String, b1: String, a2: String, inverse: Boolean): ToolResult? {
        val x1 = ToolNumbers.read(a1, tr("First amount", "Erste Größe")) ?: return null
        val y1 = ToolNumbers.read(b1, tr("Its value", "Zugehöriger Wert")) ?: return null
        val x2 = ToolNumbers.read(a2, tr("New amount", "Neue Größe")) ?: return null
        ToolNumbers.nonZero(x1, tr("First amount", "Erste Größe"))
        ToolNumbers.nonZero(x2, tr("New amount", "Neue Größe"))
        val show = ToolNumbers::show
        val one = Value.of(1)
        val steps = mutableListOf(Step(tr("Given", "Gegeben"), "${show(x1)} → ${show(y1)}"))
        val y2: Value
        if (!inverse) {
            val unit = y1 / x1
            y2 = unit * x2
            if (x1 != one) {
                steps += Step(
                    tr("Down to 1: divide both sides by ${show(x1)}", "Auf 1 schließen: beide Seiten durch ${show(x1)} teilen"),
                    "1 → ${show(y1)} ${divide()} ${show(x1)} ${ToolNumbers.eq(unit)} ${show(unit)}",
                )
            }
            if (x2 != one) {
                steps += Step(
                    tr("Up to ${show(x2)}: multiply both sides by ${show(x2)}", "Auf ${show(x2)} schließen: beide Seiten mal ${show(x2)}"),
                    "${show(x2)} → ${show(unit)} ${times()} ${show(x2)} ${ToolNumbers.eq(y2)} ${show(y2)}",
                )
            }
            steps += Step(tr("Proportional: the ratio stays the same", "Proportional: der Quotient bleibt gleich"), "${show(y1)} ${divide()} ${show(x1)} = ${show(y2)} ${divide()} ${show(x2)}")
        } else {
            val product = y1 * x1
            y2 = product / x2
            if (x1 != one) {
                steps += Step(
                    tr(
                        "Down to 1: divide the first by ${show(x1)}, so multiply the second by ${show(x1)}",
                        "Auf 1 schließen: links durch ${show(x1)} teilen, also rechts mal ${show(x1)}",
                    ),
                    "1 → ${show(y1)} ${times()} ${show(x1)} ${ToolNumbers.eq(product)} ${show(product)}",
                )
            }
            if (x2 != one) {
                steps += Step(
                    tr(
                        "Up to ${show(x2)}: multiply the first by ${show(x2)}, so divide the second by ${show(x2)}",
                        "Auf ${show(x2)} schließen: links mal ${show(x2)}, also rechts durch ${show(x2)}",
                    ),
                    "${show(x2)} → ${show(product)} ${divide()} ${show(x2)} ${ToolNumbers.eq(y2)} ${show(y2)}",
                )
            }
            steps += Step(tr("Inversely proportional: the product stays the same", "Antiproportional: das Produkt bleibt gleich"), "${show(x1)} ${times()} ${show(y1)} = ${show(x2)} ${times()} ${show(y2)}")
        }
        return ToolResult(listOf("${show(x2)} →" to show(y2)), steps, ToolNumbers.typeable(y2))
    }
}

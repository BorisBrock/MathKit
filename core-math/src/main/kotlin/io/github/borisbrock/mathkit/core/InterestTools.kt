package io.github.borisbrock.mathkit.core

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow

/**
 * Interest the German school way: Zinsen with the 360-day year,
 * Zinseszins with the growth factor q = 1 + p/100, a savings plan
 * (Sparplan) and an annuity loan (Annuitätendarlehen) with a repayment plan.
 */
object InterestTools {

    private const val MAX_YEARS = 100

    /** Money with two decimals and grouped thousands: "1.234,56" in German, "1,234.56" in English. */
    fun money(d: Double): String {
        val bd = BigDecimal(if (abs(d) < 0.005) 0.0 else d).setScale(2, RoundingMode.HALF_EVEN)
        val plain = bd.abs().toPlainString()
        val whole = plain.substringBefore('.')
        val cents = plain.substringAfter('.')
        val group = tr(",", ".")
        val grouped = whole.reversed().chunked(3).joinToString(group).reversed()
        return (if (bd.signum() < 0) "−" else "") + grouped + tr(".", ",") + cents
    }

    /** Rates, factors and years: up to 6 significant digits. */
    private fun num(d: Double) = geo(d)

    private fun read(text: String, name: String): Double? = ToolNumbers.read(text, name)?.toDouble()

    private fun needOneEmpty(given: Int, fields: Int) {
        if (given == fields) throw MathError(tr("Leave the value you are looking for empty", "Das gesuchte Feld leer lassen"))
    }

    private fun positive(d: Double, name: String) {
        if (!(d > 0)) throw MathError(tr("$name must be greater than 0", "$name muss größer als 0 sein"))
    }

    /**
     * Simple interest Z = K · p/100 · t/360. [days] may be empty for one
     * whole year. Give two of capital, rate and interest.
     */
    fun simple(capital: String, rate: String, interest: String, days: String): ToolResult? {
        val k = read(capital, "K")
        val p = read(rate, "p")
        val z = read(interest, "Z")
        val t = read(days, "t") ?: 360.0
        positive(t, "t")
        val given = listOfNotNull(k, p, z).size
        if (given < 2) return null
        needOneEmpty(given, 3)
        val year = t == 360.0
        val formula = if (year) tr("Interest for one year: Z = K · p/100", "Jahreszinsen: Z = K · p/100")
        else tr("Interest for t days (360-day year): Z = K · p/100 · t/360", "Tageszinsen: Z = K · p/100 · t/360")
        val tPart = if (year) "" else " · ${num(t)}/360"
        val steps = mutableListOf(Step(formula, ""))
        val answers: List<Pair<String, String>>
        val calc: String
        when {
            z == null -> {
                val r = k!! * p!! / 100 * t / 360
                steps += Step(tr("Insert the values", "Werte einsetzen"), "Z = ${money(k)} · ${num(p)}/100$tPart = ${money(r)}")
                answers = listOf(tr("Interest Z", "Zinsen Z") to money(r), tr("Capital with interest", "Kapital mit Zinsen") to money(k + r))
                calc = plain(r)
            }
            k == null -> {
                positive(p!!, "p")
                val r = z * 100 * 360 / (p * t)
                steps += Step(
                    tr("Solve for the capital", "Nach dem Kapital umstellen"),
                    if (year) "K = Z · 100/p = ${money(z)} · 100/${num(p)} = ${money(r)}"
                    else "K = (Z · 100 · 360)/(p · t) = (${money(z)} · 100 · 360)/(${num(p)} · ${num(t)}) = ${money(r)}",
                )
                answers = listOf(tr("Capital K", "Kapital K") to money(r))
                calc = plain(r)
            }
            else -> {
                positive(k, "K")
                val r = z!! * 100 * 360 / (k * t)
                steps += Step(
                    tr("Solve for the rate", "Nach dem Zinssatz umstellen"),
                    if (year) "p = Z · 100/K = ${money(z)} · 100/${money(k)} = ${num(r)}"
                    else "p = (Z · 100 · 360)/(K · t) = (${money(z)} · 100 · 360)/(${money(k)} · ${num(t)}) = ${num(r)}",
                )
                answers = listOf(tr("Interest rate p", "Zinssatz p") to "${num(r)} %")
                calc = num(r).replace(',', '.').replace('−', '-')
            }
        }
        return ToolResult(answers, steps, calc)
    }

    private fun plain(d: Double) = BigDecimal(d).setScale(2, RoundingMode.HALF_EVEN).stripTrailingZeros().toPlainString()

    private fun qStep(p: Double, q: Double) =
        Step(tr("Growth factor q = 1 + p/100", "Zinsfaktor: q = 1 + p/100"), "q = 1 + ${num(p)}/100 = ${num(q)}")

    /** Compound interest Kₙ = K₀ · qⁿ. Give three of K₀, p, n and Kₙ. */
    fun compound(start: String, rate: String, years: String, end: String): ToolResult? {
        val k0 = read(start, "K₀")
        val p = read(rate, "p")
        val n = read(years, "n")
        val kn = read(end, "Kₙ")
        val given = listOfNotNull(k0, p, n, kn).size
        if (given < 3) return null
        needOneEmpty(given, 4)
        val steps = mutableListOf(Step(tr("Compound interest formula", "Zinseszinsformel"), "Kₙ = K₀ · qⁿ"))
        val answers = mutableListOf<Pair<String, String>>()
        var calc: String
        var table: ToolTable? = null
        when {
            kn == null -> {
                val q = 1 + p!! / 100
                steps += qStep(p, q)
                val r = k0!! * q.pow(n!!)
                steps += Step(tr("Insert the values", "Werte einsetzen"), "K${sub(n)} = ${money(k0)} · ${num(q)}^${num(n)} = ${money(r)}")
                answers += tr("Final capital Kₙ", "Endkapital Kₙ") to money(r)
                answers += tr("Interest earned", "Zinsen insgesamt") to money(r - k0)
                calc = plain(r)
                table = growthTable(k0, q, n)
            }
            k0 == null -> {
                val q = 1 + p!! / 100
                positive(q, "q")
                steps += qStep(p, q)
                val r = kn / q.pow(n!!)
                steps += Step(tr("Solve for K₀: divide by qⁿ", "Nach K₀ umstellen: durch qⁿ teilen"), "K₀ = ${money(kn)} : ${num(q)}^${num(n)} = ${money(r)}")
                answers += tr("Starting capital K₀", "Anfangskapital K₀") to money(r)
                calc = plain(r)
                table = growthTable(r, q, n)
            }
            p == null -> {
                positive(k0, "K₀"); positive(kn, "Kₙ"); positive(n!!, "n")
                val q = (kn / k0).pow(1 / n)
                val r = (q - 1) * 100
                steps += Step(
                    tr("Solve for q: take the n-th root", "Nach q umstellen: n-te Wurzel ziehen"),
                    "q = (${money(kn)} : ${money(k0)})^(1/${num(n)}) = ${num(q)}",
                )
                steps += Step(tr("Interest rate p = (q − 1) · 100", "Zinssatz: p = (q − 1) · 100"), "p = (${num(q)} − 1) · 100 = ${num(r)}")
                answers += tr("Interest rate p", "Zinssatz p") to "${num(r)} %"
                calc = num(r).replace(',', '.').replace('−', '-')
            }
            else -> {
                positive(k0, "K₀"); positive(kn, "Kₙ")
                val q = 1 + p / 100
                steps += qStep(p, q)
                if (q <= 0 || q == 1.0) throw MathError(tr("With this rate the capital never changes", "Mit diesem Zinssatz ändert sich das Kapital nie"))
                val r = ln(kn / k0) / ln(q)
                if (r < 0) throw MathError(tr("The capital never reaches this value", "Das Kapital erreicht diesen Wert nie"))
                steps += Step(
                    tr("Solve for n with the logarithm", "Mit dem Logarithmus nach n umstellen"),
                    "qⁿ = ${money(kn)} : ${money(k0)}  ⇒  n = ln(${num(kn / k0)}) : ln(${num(q)}) = ${num(r)}",
                )
                answers += tr("Years n", "Laufzeit n") to "${num(r)} " + tr("years", "Jahre")
                val whole = ceil(r - 1e-9).toInt()
                if (abs(r - whole) > 1e-9) {
                    answers += "" to tr("Reached after $whole full years", "Erreicht nach $whole vollen Jahren")
                }
                calc = num(r).replace(',', '.').replace('−', '-')
            }
        }
        return ToolResult(answers, steps, calc, table)
    }

    /** Kₙ written with the number of years: "K₁₀". */
    private fun sub(n: Double): String {
        if (n != Math.floor(n) || n > 9999) return "ₙ"
        return n.toInt().toString().map { "₀₁₂₃₄₅₆₇₈₉"[it - '0'] }.joinToString("")
    }

    private fun yearHeader() = tr("Year", "Jahr")

    private fun growthTable(k0: Double, q: Double, n: Double): ToolTable? {
        if (n != Math.floor(n) || n < 1 || n > MAX_YEARS) return null
        var k = k0
        val rows = (1..n.toInt()).map { year ->
            val interest = k * (q - 1)
            k += interest
            listOf(year.toString(), money(interest), money(k))
        }
        return ToolTable(tr("Year by year", "Jahr für Jahr"), listOf(yearHeader(), tr("Interest", "Zinsen"), tr("Capital", "Kapital")), rows)
    }

    /**
     * Savings plan: [deposit] is paid in at the start of every year, on top of
     * an optional [start] capital. Kₙ = K₀ · qⁿ + R · q · (qⁿ − 1)/(q − 1).
     */
    fun savings(start: String, deposit: String, rate: String, years: String): ToolResult? {
        val k0 = read(start, "K₀") ?: 0.0
        val r = read(deposit, "R") ?: return null
        val p = read(rate, "p") ?: return null
        val n = read(years, "n") ?: return null
        val years0 = wholeYears(n)
        val q = 1 + p / 100
        val steps = mutableListOf<Step>()
        steps += Step(
            tr("Savings plan, paid in at the start of each year", "Sparplan mit Einzahlung am Jahresanfang"),
            "Kₙ = K₀ · qⁿ + R · q · (qⁿ − 1)/(q − 1)",
        )
        steps += qStep(p, q)
        val end = if (q == 1.0) {
            k0 + r * years0
        } else {
            k0 * q.pow(years0) + r * q * (q.pow(years0) - 1) / (q - 1)
        }
        if (q != 1.0) {
            steps += Step(
                tr("Insert the values", "Werte einsetzen"),
                "K${sub(n)} = ${money(k0)} · ${num(q)}^$years0 + ${money(r)} · ${num(q)} · (${num(q)}^$years0 − 1)/(${num(q)} − 1) = ${money(end)}",
            )
        }
        val paid = k0 + r * years0
        var k = k0
        val rows = (1..years0).map { year ->
            k += r
            val interest = k * (q - 1)
            k += interest
            listOf(year.toString(), money(r), money(interest), money(k))
        }
        val table = ToolTable(
            tr("Savings plan", "Sparplan"),
            listOf(yearHeader(), tr("Deposit", "Einzahlung"), tr("Interest", "Zinsen"), tr("Balance", "Guthaben")),
            rows,
        )
        return ToolResult(
            listOf(
                tr("Final balance", "Endguthaben") to money(end),
                tr("Paid in", "Eingezahlt") to money(paid),
                tr("Interest earned", "Zinsen insgesamt") to money(end - paid),
            ),
            steps,
            plain(end),
            table,
        )
    }

    private fun wholeYears(n: Double): Int {
        if (n != Math.floor(n) || n < 1) throw MathError(tr("Years: a whole number from 1", "Jahre: eine ganze Zahl ab 1"))
        if (n > MAX_YEARS) throw MathError(tr("Up to $MAX_YEARS years", "Höchstens $MAX_YEARS Jahre"))
        return n.toInt()
    }

    /**
     * Annuity loan: the same yearly payment A covers interest and repayment.
     * Give the years to get A, or A to get the years.
     */
    fun loan(amount: String, rate: String, years: String, annuity: String): ToolResult? {
        val s = read(amount, "S") ?: return null
        val p = read(rate, "p") ?: return null
        val n = read(years, "n")
        val aGiven = read(annuity, "A")
        if (n == null && aGiven == null) return null
        if (n != null && aGiven != null) throw MathError(tr("Give either the years or the annuity", "Entweder die Laufzeit oder die Annuität angeben"))
        positive(s, "S")
        if (p < 0) throw MathError(tr("The rate cannot be negative", "Der Zinssatz darf nicht negativ sein"))
        val q = 1 + p / 100
        val steps = mutableListOf(qStep(p, q))
        val a: Double
        val answers = mutableListOf<Pair<String, String>>()
        if (n != null) {
            val years0 = wholeYears(n)
            a = if (q == 1.0) s / years0 else s * q.pow(years0) * (q - 1) / (q.pow(years0) - 1)
            steps += Step(tr("Annuity formula", "Annuitätenformel"), "A = S · qⁿ · (q − 1)/(qⁿ − 1)")
            if (q != 1.0) {
                steps += Step(
                    tr("Insert the values", "Werte einsetzen"),
                    "A = ${money(s)} · ${num(q)}^$years0 · (${num(q)} − 1)/(${num(q)}^$years0 − 1) = ${money(a)}",
                )
            }
            answers += tr("Annuity A per year", "Annuität A pro Jahr") to money(a)
        } else {
            a = aGiven!!
            positive(a, "A")
            if (a <= s * (q - 1) + 1e-9) {
                throw MathError(
                    tr(
                        "The annuity must be more than the first year's interest of ${money(s * (q - 1))}",
                        "Die Annuität muss größer als die Zinsen im ersten Jahr (${money(s * (q - 1))}) sein",
                    ),
                )
            }
            val exact = if (q == 1.0) s / a else -ln(1 - s * (q - 1) / a) / ln(q)
            if (exact > MAX_YEARS) throw MathError(tr("Takes more than $MAX_YEARS years", "Dauert mehr als $MAX_YEARS Jahre"))
            steps += Step(
                tr("Solve the annuity formula for n with the logarithm", "Annuitätenformel mit dem Logarithmus nach n umstellen"),
                "n = −ln(1 − S · (q − 1)/A) : ln(q) = ${num(exact)}",
            )
            answers += tr("Years n", "Laufzeit n") to "${num(exact)} " + tr("years", "Jahre")
        }
        // Repayment plan; the last payment may be smaller.
        var rest = s
        var totalInterest = 0.0
        val rows = mutableListOf<List<String>>()
        var year = 0
        while (rest > 0.005 && year < MAX_YEARS) {
            year++
            val interest = rest * (q - 1)
            val pay = minOf(a, rest + interest)
            val repay = pay - interest
            rows += listOf(year.toString(), money(rest), money(interest), money(repay), money(pay))
            totalInterest += interest
            rest -= repay
        }
        answers += tr("Interest in total", "Zinsen insgesamt") to money(totalInterest)
        answers += tr("Paid in total", "Gezahlt insgesamt") to money(s + totalInterest)
        val table = ToolTable(
            tr("Repayment plan", "Tilgungsplan"),
            listOf(yearHeader(), tr("Debt", "Restschuld"), tr("Interest", "Zinsen"), tr("Repayment", "Tilgung"), tr("Annuity", "Annuität")),
            rows,
        )
        return ToolResult(answers, steps, plain(a), table)
    }
}

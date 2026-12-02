package io.github.borisbrock.mathkit.core

import java.math.BigInteger

/** Result of a tool: the answer rows, and the worked steps behind them. */
data class ToolResult(
    /** Label and value, the most important first. */
    val answers: List<Pair<String, String>>,
    val steps: List<Step> = emptyList(),
    /** What "To calculator" types into the calculator, or null when the answer is not a value. */
    val calculatorText: String? = null,
    /** A plan or value table shown under the result, for example a repayment plan. */
    val table: ToolTable? = null,
)

/** A small table: a title, column headers and rows of already formatted cells. */
data class ToolTable(val title: String, val headers: List<String>, val rows: List<List<String>>)

/** Greatest common divisor, least common multiple and prime factorisation, with steps. */
object NumberTools {

    private const val MAX_NUMBERS = 10
    private const val MAX_DIGITS = 40

    /** Reads whole numbers separated by commas, semicolons or spaces: "12, 18 30". */
    fun parseIntegers(input: String): List<BigInteger> {
        val parts = input.split(',', ';', ' ', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) throw MathError(tr("Enter whole numbers, for example 12, 18", "Ganze Zahlen eingeben, zum Beispiel 12, 18"))
        if (parts.size > MAX_NUMBERS) throw MathError(tr("Up to $MAX_NUMBERS numbers", "Höchstens $MAX_NUMBERS Zahlen"))
        return parts.map { p ->
            val clean = p.replace('−', '-')
            if (!clean.matches(Regex("-?\\d+"))) throw MathError(tr("'$p' is not a whole number", "„$p“ ist keine ganze Zahl"))
            if (clean.trimStart('-').length > MAX_DIGITS) throw MathError(tr("Numbers up to $MAX_DIGITS digits", "Zahlen mit höchstens $MAX_DIGITS Stellen"))
            BigInteger(clean)
        }
    }

    fun gcdLcm(input: String): ToolResult {
        val numbers = parseIntegers(input).map { it.abs() }
        if (numbers.size < 2) throw MathError(tr("Enter at least two numbers", "Mindestens zwei Zahlen eingeben"))
        if (numbers.all { it.signum() == 0 }) throw MathError(tr("Not all numbers can be 0", "Nicht alle Zahlen dürfen 0 sein"))
        val steps = mutableListOf<Step>()
        val many = numbers.size > 2

        var gcd = numbers[0]
        for (k in 1 until numbers.size) {
            val b = numbers[k]
            if (many) steps += Step(tr("Greatest common divisor of $gcd and $b", "ggT von $gcd und $b"), "")
            gcd = euclid(gcd, b, steps)
        }
        steps += Step(tr("The last divisor that leaves no remainder is the GCD", "Der letzte Teiler ohne Rest ist der ggT"), "${gcdName()} = $gcd")

        var lcm = numbers[0]
        for (k in 1 until numbers.size) {
            val b = numbers[k]
            val g = lcm.gcd(b)
            val next = if (g.signum() == 0) BigInteger.ZERO else lcm / g * b
            steps += Step(
                tr("Least common multiple: a × b ÷ gcd(a, b)", "Kleinstes gemeinsames Vielfaches: a × b ÷ ggT(a, b)"),
                "${lcmName()}($lcm, $b) = $lcm × $b ÷ $g = $next",
            )
            lcm = next
        }
        return ToolResult(
            listOf(gcdName() to gcd.toString(), lcmName() to lcm.toString()),
            steps.filter { it.math.isNotEmpty() || many },
            calculatorText = gcd.toString(),
        )
    }

    /** Euclid's algorithm, one division with remainder per step. */
    private fun euclid(a0: BigInteger, b0: BigInteger, steps: MutableList<Step>): BigInteger {
        var a = a0.max(b0)
        var b = a0.min(b0)
        if (b.signum() == 0) return a
        val explain = tr("Divide with remainder", "Division mit Rest")
        while (b.signum() != 0) {
            val q = a / b
            val r = a % b
            steps += Step(explain, "$a = $q × $b + $r")
            a = b
            b = r
        }
        return a
    }

    fun primeFactors(input: String): ToolResult {
        val numbers = parseIntegers(input)
        if (numbers.size != 1) throw MathError(tr("Enter one whole number", "Eine ganze Zahl eingeben"))
        val n = numbers[0]
        if (n.abs() < BigInteger.TWO) throw MathError(tr("Enter a number of at least 2", "Eine Zahl ab 2 eingeben"))
        val factors = NumberTheory.primeFactors(n) ?: throw MathError(tr("Too large to factor quickly", "Zu groß, um schnell zu zerlegen"))
        val steps = mutableListOf<Step>()
        var m = n.abs()
        for ((p, k) in factors) {
            repeat(k) {
                val next = m / p
                if (next > BigInteger.ONE || m != p) {
                    steps += Step(tr("Divide by the prime $p", "Durch die Primzahl $p teilen"), "$m ÷ $p = $next")
                }
                m = next
            }
        }
        val sign = if (n.signum() < 0) "−1 × " else ""
        val isPrime = factors.size == 1 && factors[0].second == 1
        val answers = buildList {
            add(tr("Prime factors", "Primfaktoren") to sign + NumberTheory.formatFactors(factors))
            if (isPrime) add("" to tr("${n.abs()} is a prime number", "${n.abs()} ist eine Primzahl"))
            NumberTheory.divisors(n)?.let { add(tr("Number of divisors", "Anzahl der Teiler") to it.size.toString()) }
        }
        if (steps.isNotEmpty()) steps += Step(tr("Collect the primes", "Primzahlen zusammenfassen"), sign + NumberTheory.formatFactors(factors))
        return ToolResult(answers, steps, calculatorText = n.toString())
    }

    private fun gcdName() = tr("GCD", "ggT")
    private fun lcmName() = tr("LCM", "kgV")
}

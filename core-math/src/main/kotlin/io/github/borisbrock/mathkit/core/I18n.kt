package io.github.borisbrock.mathkit.core

/** The languages MathKit speaks. */
enum class Language { EN, DE }

/**
 * Language for texts the math core produces: error messages, step
 * explanations and lens facts. The app sets it from the device language
 * when it starts and whenever the language changes.
 *
 * Texts are written as [tr] pairs right where they are used, so a change to
 * the English text is never made without seeing its German translation.
 */
object I18n {
    @Volatile
    var language: Language = Language.EN

    /** Runs [block] with [lang] active, for tests. */
    fun <T> with(lang: Language, block: () -> T): T {
        val before = language
        language = lang
        try {
            return block()
        } finally {
            language = before
        }
    }
}

/** Picks the English or German text for the current [I18n.language]. */
fun tr(en: String, de: String): String = if (I18n.language == Language.DE) de else en

/** Separates values in a list: "x₁ = 0.5, x₂ = 2" in English, "x₁ = 0,5; x₂ = 2" in German. */
fun listSeparator(): String = tr(", ", "; ")

private val decimalPoint = Regex("(?<=\\d)\\.(?=\\d)")

/** Shows decimal points as commas in German: "0.5" becomes "0,5". */
fun localizeDecimals(text: String): String =
    if (I18n.language == Language.DE && text.contains('.')) decimalPoint.replace(text, ",") else text

internal fun divisionByZero() = tr("Division by zero", "Division durch null")
internal fun cannotCalculate() = tr("Cannot calculate this", "Das lässt sich nicht berechnen")
internal fun noSolution() = tr("No solution", "Keine Lösung")

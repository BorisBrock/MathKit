package io.github.borisbrock.mathkit.core

/** Every tool in the Tools tab. The app holds their names and icons. */
enum class ToolId {
    EQUATION_SOLVER,
    QUADRATIC,
    EXPAND,
    FACTOR,
    TRIANGLE,
    RIGHT_TRIANGLE,
    CIRCLE,
    RECTANGLE,
    DERIVATIVE,
    INTEGRAL,
    LIMIT,
    UNIT_CONVERTER,
    CURVE_ANALYSIS,
    GCD_LCM,
    PRIME_FACTORS,
    PERCENT,
    RULE_OF_THREE,
    INTEREST,
    VECTORS,
    BINOMIAL,
}

/**
 * One searchable tool. [names] and [keywords] should hold the texts of every
 * language, so "ggT" finds the same tool as "GCD" whatever the phone's language.
 */
data class SearchEntry<T>(val id: T, val names: List<String>, val keywords: List<String>)

/**
 * Forgiving search for the Tools tab: ignores case, umlauts ("kurzen" and
 * "kuerzen" find "Kürzen"), accepts word beginnings ("quad" finds
 * "quadratic") and one typo in longer words.
 */
object ToolSearch {

    fun <T> search(entries: List<SearchEntry<T>>, query: String): List<T> {
        val tokens = words(query)
        if (tokens.isEmpty()) return entries.map { it.id }
        return entries
            .mapIndexedNotNull { i, e -> score(e, tokens)?.let { Triple(e.id, it, i) } }
            .sortedWith(compareByDescending<Triple<T, Int, Int>> { it.second }.thenBy { it.third })
            .map { it.first }
    }

    private fun <T> score(entry: SearchEntry<T>, tokens: List<String>): Int? {
        val nameWords = entry.names.flatMap { words(it) }
        val keyWords = entry.keywords.flatMap { words(it) }
        var total = 0
        for (t in tokens) {
            val best = maxOf(match(t, nameWords) * 2, match(t, keyWords))
            if (best == 0) return null
            total += best
        }
        return total
    }

    /** 4 for the whole word, 3 for its beginning, 2 inside it, 1 for one typo, 0 for no match. */
    private fun match(token: String, words: List<String>): Int = words.maxOfOrNull { w ->
        when {
            w == token -> 4
            w.startsWith(token) -> 3
            token.length >= 3 && w.contains(token) -> 2
            token.length >= 4 && withinOneEdit(token, w.take(token.length + 1)) -> 1
            token.length >= 4 && withinOneEdit(token, w) -> 1
            else -> 0
        }
    } ?: 0

    internal fun words(text: String): List<String> = normalize(text).split(' ').filter { it.isNotEmpty() }

    internal fun normalize(text: String): String {
        val sb = StringBuilder()
        for (c in text.lowercase()) {
            when (c) {
                'ä' -> sb.append('a')
                'ö' -> sb.append('o')
                'ü' -> sb.append('u')
                'ß' -> sb.append("ss")
                else -> sb.append(if (c.isLetterOrDigit()) c else ' ')
            }
        }
        // "ae", "oe" and "ue" are how umlauts are typed without the keys.
        return sb.toString().replace("ae", "a").replace("oe", "o").replace("ue", "u")
    }

    /** One letter added, removed, changed, or two neighbours swapped ("prmie" for "prime"). */
    private fun withinOneEdit(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        if (a.length == b.length) {
            val diff = a.indices.filter { a[it] != b[it] }
            if (diff.size == 2 && diff[1] == diff[0] + 1 && a[diff[0]] == b[diff[1]] && a[diff[1]] == b[diff[0]]) return true
        }
        var i = 0
        var j = 0
        var edits = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                i++; j++
                continue
            }
            if (++edits > 1) return false
            when {
                a.length > b.length -> i++
                a.length < b.length -> j++
                else -> { i++; j++ }
            }
        }
        return edits + (a.length - i) + (b.length - j) <= 1
    }
}

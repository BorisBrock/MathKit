package io.github.borisbrock.mathkit.ui.tools

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.core.SearchEntry
import io.github.borisbrock.mathkit.core.ToolId
import java.util.Locale

/** Groups on the Tools tab, in the order they are listed. */
enum class ToolCategory(@StringRes val title: Int, val icon: ImageVector) {
    ALGEBRA(R.string.category_algebra, Icons.Outlined.Functions),
    PERCENT(R.string.category_percent, Icons.Outlined.Percent),
    GEOMETRY(R.string.category_geometry, Icons.Outlined.Category),
    VECTORS(R.string.category_vectors, Icons.Outlined.ViewInAr),
    CALCULUS(R.string.category_calculus, Icons.AutoMirrored.Outlined.ShowChart),
    PROBABILITY(R.string.category_probability, Icons.Outlined.Casino),
    NUMBERS(R.string.category_numbers, Icons.Outlined.Numbers),
    UNITS(R.string.category_units, Icons.Outlined.Straighten),
    GRAPHS(R.string.category_graphs, Icons.Outlined.Timeline),
}

/**
 * How a tool appears in the hub. [keywords] is a comma-separated string
 * resource of synonyms, so a search for "ggT" or "GCD" finds the same tool.
 */
data class ToolInfo(
    val id: ToolId,
    val category: ToolCategory,
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
    @StringRes val keywords: Int,
)

object ToolCatalog {

    val tools: List<ToolInfo> = listOf(
        ToolInfo(ToolId.EQUATION_SOLVER, ToolCategory.ALGEBRA, R.string.tool_equation_title, R.string.tool_equation_subtitle, R.string.tool_equation_keywords),
        ToolInfo(ToolId.QUADRATIC, ToolCategory.ALGEBRA, R.string.tool_quadratic_title, R.string.tool_quadratic_subtitle, R.string.tool_quadratic_keywords),
        ToolInfo(ToolId.EXPAND, ToolCategory.ALGEBRA, R.string.tool_expand_title, R.string.tool_expand_subtitle, R.string.tool_expand_keywords),
        ToolInfo(ToolId.FACTOR, ToolCategory.ALGEBRA, R.string.tool_factor_title, R.string.tool_factor_subtitle, R.string.tool_factor_keywords),
        ToolInfo(ToolId.TRIANGLE, ToolCategory.GEOMETRY, R.string.tool_triangle_title, R.string.tool_triangle_subtitle, R.string.tool_triangle_keywords),
        ToolInfo(ToolId.RIGHT_TRIANGLE, ToolCategory.GEOMETRY, R.string.tool_right_triangle_title, R.string.tool_right_triangle_subtitle, R.string.tool_right_triangle_keywords),
        ToolInfo(ToolId.CIRCLE, ToolCategory.GEOMETRY, R.string.tool_circle_title, R.string.tool_circle_subtitle, R.string.tool_circle_keywords),
        ToolInfo(ToolId.RECTANGLE, ToolCategory.GEOMETRY, R.string.tool_rectangle_title, R.string.tool_rectangle_subtitle, R.string.tool_rectangle_keywords),
        ToolInfo(ToolId.DERIVATIVE, ToolCategory.CALCULUS, R.string.tool_derivative_title, R.string.tool_derivative_subtitle, R.string.tool_derivative_keywords),
        ToolInfo(ToolId.INTEGRAL, ToolCategory.CALCULUS, R.string.tool_integral_title, R.string.tool_integral_subtitle, R.string.tool_integral_keywords),
        ToolInfo(ToolId.LIMIT, ToolCategory.CALCULUS, R.string.tool_limit_title, R.string.tool_limit_subtitle, R.string.tool_limit_keywords),
        ToolInfo(ToolId.CURVE_ANALYSIS, ToolCategory.GRAPHS, R.string.tool_curve_title, R.string.tool_curve_subtitle, R.string.tool_curve_keywords),
        ToolInfo(ToolId.UNIT_CONVERTER, ToolCategory.UNITS, R.string.tool_units_title, R.string.tool_units_subtitle, R.string.tool_units_keywords),
        ToolInfo(ToolId.GCD_LCM, ToolCategory.NUMBERS, R.string.tool_gcd_title, R.string.tool_gcd_subtitle, R.string.tool_gcd_keywords),
        ToolInfo(ToolId.PRIME_FACTORS, ToolCategory.NUMBERS, R.string.tool_primes_title, R.string.tool_primes_subtitle, R.string.tool_primes_keywords),
        ToolInfo(ToolId.PERCENT, ToolCategory.PERCENT, R.string.tool_percent_title, R.string.tool_percent_subtitle, R.string.tool_percent_keywords),
        ToolInfo(ToolId.RULE_OF_THREE, ToolCategory.PERCENT, R.string.tool_rule3_title, R.string.tool_rule3_subtitle, R.string.tool_rule3_keywords),
        ToolInfo(ToolId.INTEREST, ToolCategory.PERCENT, R.string.tool_interest_title, R.string.tool_interest_subtitle, R.string.tool_interest_keywords),
        ToolInfo(ToolId.VECTORS, ToolCategory.VECTORS, R.string.tool_vectors_title, R.string.tool_vectors_subtitle, R.string.tool_vectors_keywords),
        ToolInfo(ToolId.BINOMIAL, ToolCategory.PROBABILITY, R.string.tool_binomial_title, R.string.tool_binomial_subtitle, R.string.tool_binomial_keywords),
    )

    fun info(id: ToolId): ToolInfo = tools.first { it.id == id }

    /**
     * Search entries with the names and keywords of every app language, so a
     * German phone still finds "GCD" and an English one finds "ggT".
     */
    fun searchEntries(context: Context): List<SearchEntry<ToolId>> {
        val languages = listOf(context) + SEARCH_LOCALES.map { localized(context, it) }
        return tools.map { t ->
            SearchEntry(
                t.id,
                names = languages.map { it.getString(t.title) }.distinct(),
                keywords = languages.flatMap {
                    it.getString(t.keywords).split(',') + it.getString(t.subtitle) + it.getString(t.category.title)
                }.distinct(),
            )
        }
    }

    private val SEARCH_LOCALES = listOf(Locale.ENGLISH, Locale.GERMAN)

    private fun localized(context: Context, locale: Locale): Context {
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}

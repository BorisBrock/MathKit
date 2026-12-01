package io.github.borisbrock.mathkit.ui

import androidx.annotation.StringRes
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.core.InputKind
import io.github.borisbrock.mathkit.core.LensId

/** Display names for what the math core recognised and offers. */
@get:StringRes
val InputKind.labelRes: Int
    get() = when (this) {
        InputKind.INTEGER -> R.string.kind_integer
        InputKind.FRACTION -> R.string.kind_fraction
        InputKind.NUMBER -> R.string.kind_number
        InputKind.EQUATION -> R.string.kind_equation
        InputKind.SYSTEM -> R.string.kind_system
        InputKind.EXPRESSION_IN_X -> R.string.kind_expression
        InputKind.FUNCTION -> R.string.kind_function
    }

@get:StringRes
val LensId.labelRes: Int
    get() = when (this) {
        LensId.STEPS -> R.string.lens_steps
        LensId.SOLVE_STEPS -> R.string.lens_solve_steps
        LensId.GRAPH -> R.string.lens_graph
        LensId.GRAPH_BOTH -> R.string.lens_graph_both
        LensId.CHECK -> R.string.lens_check
        LensId.FIND_ROOT -> R.string.lens_find_root
        LensId.DECIMAL -> R.string.lens_decimal
        LensId.FRACTION -> R.string.lens_fraction
        LensId.MIXED -> R.string.lens_mixed
        LensId.PRIME_FACTORS -> R.string.lens_prime_factors
        LensId.BASES -> R.string.lens_bases
        LensId.DIVISORS -> R.string.lens_divisors
        LensId.EXPAND -> R.string.lens_expand
        LensId.FACTOR -> R.string.lens_factor
        LensId.DERIVATIVE -> R.string.lens_derivative
        LensId.INTEGRAL -> R.string.lens_integral
        LensId.ANALYZE -> R.string.lens_analyze
    }

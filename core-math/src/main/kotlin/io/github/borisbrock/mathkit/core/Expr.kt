package io.github.borisbrock.mathkit.core

/** Expression tree produced by [Parser]. */
sealed interface Expr {
    /** A number literal, kept exact. [text] is how the user wrote it. */
    data class Num(val value: Rational, val text: String = value.toString()) : Expr

    /** A named constant such as pi or e. */
    data class Const(val name: String) : Expr

    /** A variable: x, or a stored value such as ans. */
    data class Var(val name: String) : Expr

    data class Neg(val arg: Expr) : Expr

    data class Bin(val op: Op, val left: Expr, val right: Expr, val implicit: Boolean = false) : Expr

    data class Call(val fn: Fn, val arg: Expr) : Expr

    data class Factorial(val arg: Expr) : Expr

    data class Percent(val arg: Expr) : Expr
}

enum class Op(val symbol: String, val precedence: Int) {
    ADD("+", 1), SUB("−", 1), MUL("×", 2), DIV("/", 2), POW("^", 4)
}

enum class Fn(val id: String) {
    SIN("sin"), COS("cos"), TAN("tan"),
    ASIN("asin"), ACOS("acos"), ATAN("atan"),
    SQRT("sqrt"), CBRT("cbrt"), LN("ln"), LOG("log"), EXP("exp"), ABS("abs");

    companion object {
        private val byId = entries.associateBy { it.id } + mapOf(
            "arcsin" to ASIN, "arccos" to ACOS, "arctan" to ATAN, "lg" to LOG,
        )

        fun byName(name: String): Fn? = byId[name]
        val names: Set<String> get() = byId.keys
    }
}

/** What the user typed: a plain expression, or an equation with two sides. */
sealed interface ParsedInput {
    data class Expression(val expr: Expr) : ParsedInput
    data class Equation(val left: Expr, val right: Expr) : ParsedInput
    data class System(val equations: List<Equation>) : ParsedInput
}

/** The set of variable names an expression uses. */
fun Expr.variables(): Set<String> = when (this) {
    is Expr.Num, is Expr.Const -> emptySet()
    is Expr.Var -> setOf(name)
    is Expr.Neg -> arg.variables()
    is Expr.Bin -> left.variables() + right.variables()
    is Expr.Call -> arg.variables()
    is Expr.Factorial -> arg.variables()
    is Expr.Percent -> arg.variables()
}

fun Expr.uses(name: String): Boolean = name in variables()

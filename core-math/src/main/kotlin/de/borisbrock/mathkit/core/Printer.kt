package de.borisbrock.mathkit.core

/** Renders an [Expr] back to readable text with as few parentheses as possible. */
object Printer {

    fun print(e: Expr): String = ExprPrinter(slash = false).print(e, 0)

    /** Like [print], but every division is written with a fraction bar: (x + 1)/(x − 1). For results. */
    fun printWithSlash(e: Expr): String = ExprPrinter(slash = true).print(e, 0)
}

private class ExprPrinter(private val slash: Boolean) {

    fun print(e: Expr, parentPrecedence: Int): String = when (e) {
        is Expr.Num -> localizeDecimals(e.text)
        is Expr.Const -> if (e.name == "pi") "π" else e.name
        is Expr.Var -> e.name
        is Expr.Neg -> wrap("−" + print(e.arg, 3), 3 < parentPrecedence)
        is Expr.Call -> e.fn.display() + "(" + print(e.arg, 0) + ")"
        is Expr.Factorial -> print(e.arg, 5) + "!"
        is Expr.Percent -> print(e.arg, 5) + "%"
        is Expr.Bin -> {
            // A whole-number fraction binds like a single number.
            val p = if (e.op == Op.DIV && isFraction(e)) 3 else e.op.precedence
            val text = when (e.op) {
                // Right side of - and / needs parentheses at equal precedence: a − (b − c).
                Op.ADD, Op.SUB -> print(e.left, p) + " ${e.op.symbol} " + right(e, p + 1)
                // Whole-number fractions print as "3/4", other divisions as "a ÷ b".
                Op.DIV -> if (isFraction(e)) print(e.left, 0) + "/" + print(e.right, 0)
                else if (slash) print(e.left, p) + "/" + right(e, p + 1)
                else print(e.left, p) + " ÷ " + right(e, p + 1)
                Op.MUL ->
                    if (e.implicit || isCoefficientTimesVariable(e)) print(e.left, p) + right(e, p + 1)
                    else print(e.left, p) + " × " + right(e, p + 1)
                // Power is right associative.
                Op.POW -> print(e.left, p + 1) + "^" + print(e.right, p)
            }
            wrap(text, p < parentPrecedence)
        }
    }

    /** The right operand, with a negative number in brackets: 2 × (−3), not 2 × −3. */
    private fun right(e: Expr.Bin, precedence: Int) =
        if (e.right is Expr.Neg) "(" + print(e.right, 0) + ")" else print(e.right, precedence)

    private fun isFraction(e: Expr.Bin) = e.left is Expr.Num && e.right is Expr.Num

    private fun isCoefficientTimesVariable(e: Expr.Bin) =
        e.left is Expr.Num && (e.right is Expr.Var || e.right is Expr.Const)

    private fun wrap(s: String, needed: Boolean) = if (needed) "($s)" else s

    private fun Fn.display() = when (this) {
        Fn.SQRT -> "√"
        Fn.ASIN -> "sin⁻¹"
        Fn.ACOS -> "cos⁻¹"
        Fn.ATAN -> "tan⁻¹"
        else -> id
    }
}

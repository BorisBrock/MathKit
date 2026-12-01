package io.github.borisbrock.mathkit.core

/**
 * Turns calculator input into an [Expr] tree.
 *
 * It is forgiving the way a calculator should be: implicit multiplication
 * (`2x`, `3(1+2)`, `2pi`), unicode operators (`×`, `÷`, `−`, `√`, `π`, `²`),
 * function calls without parentheses (`sin 30`), and missing closing
 * parentheses at the end of the input are all accepted.
 */
object Parser {

    /**
     * Parses one input. Several equations separated by `;` or line breaks
     * form a [ParsedInput.System], for example `x + y = 5; x − y = 1`.
     */
    fun parse(input: String): ParsedInput {
        val parts = input.split(';', '\n').filter { it.isNotBlank() }
        if (parts.size <= 1) return parseSingle(parts.firstOrNull() ?: "")
        val equations = parts.mapIndexed { i, part ->
            parseSingle(part) as? ParsedInput.Equation
                ?: throw MathError(tr("Part ${i + 1} is not an equation. Separate equations with ;", "Teil ${i + 1} ist keine Gleichung. Gleichungen mit ; trennen"))
        }
        return ParsedInput.System(equations)
    }

    private fun parseSingle(input: String): ParsedInput {
        val tokens = Lexer(input).tokenize()
        if (tokens.size == 1) throw MathError(tr("Empty input", "Leere Eingabe"))
        val p = TokenParser(tokens)
        val left = p.expression()
        val result = if (p.peek().type == T.EQUALS) {
            p.next()
            if (p.peek().type == T.END) throw MathError(tr("Missing right side of the equation", "Die rechte Seite der Gleichung fehlt"))
            val right = p.expression()
            ParsedInput.Equation(left, right)
        } else {
            ParsedInput.Expression(left)
        }
        val rest = p.peek()
        if (rest.type == T.EQUALS) throw MathError(tr("Only one = sign is allowed", "Nur ein =-Zeichen ist erlaubt"))
        if (rest.type == T.RPAREN) throw MathError(tr("Unmatched )", "Überzählige )"))
        if (rest.type != T.END) throw MathError(tr("Unexpected '${rest.text}'", "Unerwartetes '${rest.text}'"))
        return result
    }

    fun parseExpression(input: String): Expr = when (val p = parse(input)) {
        is ParsedInput.Expression -> p.expr
        is ParsedInput.Equation, is ParsedInput.System -> throw MathError(tr("Expected an expression, not an equation", "Erwartet wird ein Term, keine Gleichung"))
    }
}

internal enum class T { NUMBER, NAME, PLUS, MINUS, TIMES, DIVIDE, POWER, LPAREN, RPAREN, BANG, PERCENT, EQUALS, END }

internal data class Token(val type: T, val text: String)

internal class Lexer(private val s: String) {
    private val names = (Fn.names + listOf("ans", "pi")).sortedByDescending { it.length }

    private fun isDecimalComma(i: Int) = i > 0 && s[i - 1].isDigit() && i + 1 < s.length && s[i + 1].isDigit()

    fun tokenize(): List<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || (c == '.' && i + 1 < s.length && s[i + 1].isDigit()) -> {
                    val start = i
                    var seenDot = false
                    while (i < s.length && (s[i].isDigit() || (s[i] == '.' && !seenDot) || (s[i] == ',' && !seenDot && isDecimalComma(i)))) {
                        if (s[i] == '.' || s[i] == ',') seenDot = true
                        i++
                    }
                    // A comma between digits is a German decimal comma: "0,5" is 0.5.
                    var text = s.substring(start, i).replace(',', '.')
                    if (text.endsWith(".")) text = text.dropLast(1)
                    out += Token(T.NUMBER, text)
                }
                c == '.' -> throw MathError(tr("Misplaced decimal point", "Dezimalpunkt an falscher Stelle"))
                c.isLetter() && c != 'π' -> {
                    val match = names.firstOrNull { s.startsWith(it, i, ignoreCase = true) }
                    if (match != null) {
                        out += Token(T.NAME, match.lowercase())
                        i += match.length
                    } else {
                        out += Token(T.NAME, c.lowercase())
                        i++
                    }
                }
                c == '²' || c == '³' -> {
                    out += Token(T.POWER, "^")
                    out += Token(T.NUMBER, if (c == '²') "2" else "3")
                    i++
                }
                else -> {
                    out += when (c) {
                        '+' -> Token(T.PLUS, "+")
                        '-', '−', '–' -> Token(T.MINUS, "-")
                        '*', '×', '·', '⋅' -> Token(T.TIMES, "*")
                        '/' -> Token(T.DIVIDE, "/") // fraction bar
                        '÷', ':' -> Token(T.DIVIDE, "÷")
                        '^' -> Token(T.POWER, "^")
                        '(', '[' -> Token(T.LPAREN, "(")
                        ')', ']' -> Token(T.RPAREN, ")")
                        '!' -> Token(T.BANG, "!")
                        '%' -> Token(T.PERCENT, "%")
                        '=' -> Token(T.EQUALS, "=")
                        'π' -> Token(T.NAME, "pi")
                        '√' -> Token(T.NAME, "sqrt")
                        '∛' -> Token(T.NAME, "cbrt")
                        else -> throw MathError(tr("Unknown symbol '$c'", "Unbekanntes Zeichen '$c'"))
                    }
                    i++
                }
            }
        }
        out += Token(T.END, "")
        return out
    }
}

private class TokenParser(private val tokens: List<Token>) {
    private var pos = 0
    private var inExponent = 0

    fun peek() = tokens[pos]
    fun next() = tokens[pos++]

    // expression := term (('+' | '-') term)*
    fun expression(): Expr {
        var left = term()
        while (true) {
            left = when (peek().type) {
                T.PLUS -> { next(); Expr.Bin(Op.ADD, left, term()) }
                T.MINUS -> { next(); Expr.Bin(Op.SUB, left, term()) }
                else -> return left
            }
        }
    }

    // term := unary (('*' | '/') unary | <implicit> power)*
    private fun term(): Expr {
        var left = unary()
        while (true) {
            left = when (peek().type) {
                T.TIMES -> { next(); Expr.Bin(Op.MUL, left, unary()) }
                T.DIVIDE -> { next(); Expr.Bin(Op.DIV, left, unary()) }
                T.NUMBER, T.NAME, T.LPAREN -> Expr.Bin(Op.MUL, left, power(), implicit = true)
                else -> return left
            }
        }
    }

    // unary := ('-' | '+') unary | power
    private fun unary(): Expr = when (peek().type) {
        T.MINUS -> { next(); Expr.Neg(unary()) }
        T.PLUS -> { next(); unary() }
        else -> power()
    }

    // power := postfix ('^' unary)?   (right associative, so 2^3^2 = 2^9)
    private fun power(): Expr {
        val base = postfix()
        if (peek().type == T.POWER) {
            next()
            if (peek().type == T.END) throw MathError(tr("Missing exponent", "Der Exponent fehlt"))
            // In an exponent the fraction bar does not bind tighter: x^2/2 is (x^2)/2, not x^(2/2).
            inExponent++
            try {
                return Expr.Bin(Op.POW, base, unary())
            } finally {
                inExponent--
            }
        }
        return base
    }

    private fun postfix(): Expr {
        var e = primary()
        while (true) {
            e = when (peek().type) {
                T.BANG -> { next(); Expr.Factorial(e) }
                T.PERCENT -> { next(); Expr.Percent(e) }
                else -> return e
            }
        }
    }

    private fun primary(): Expr {
        val t = next()
        return when (t.type) {
            T.NUMBER -> fractionOrNumber(t)
            T.LPAREN -> parenthesized()
            T.NAME -> name(t.text)
            T.END -> throw MathError(tr("Incomplete input", "Unvollständige Eingabe"))
            T.RPAREN -> throw MathError(tr("Empty parentheses", "Leere Klammern"))
            else -> throw MathError(tr("Unexpected '${t.text}'", "Unerwartetes '${t.text}'"))
        }
    }

    /**
     * A fraction typed with the fraction bar, such as `3/4`, binds tighter than
     * other operators, as it would when written on paper: `1 ÷ 3/4` is
     * `1 ÷ (3/4)` and `2/3 × 9/4` multiplies two fractions.
     */
    private fun fractionOrNumber(t: Token): Expr {
        val num = Expr.Num(Rational.parseDecimal(t.text), t.text)
        val bar = at(0)
        val den = at(1)
        if (inExponent == 0 && bar.type == T.DIVIDE && bar.text == "/" && den.type == T.NUMBER && isInteger(t) && isInteger(den)) {
            val after = at(2).type
            if (after != T.POWER && after != T.BANG && after != T.PERCENT) {
                pos += 2
                return Expr.Bin(Op.DIV, num, Expr.Num(Rational.parseDecimal(den.text), den.text))
            }
        }
        return num
    }

    private fun at(offset: Int) = tokens.getOrElse(pos + offset) { tokens.last() }

    private fun isInteger(t: Token) = !t.text.contains('.')

    private fun parenthesized(): Expr {
        if (peek().type == T.RPAREN) throw MathError(tr("Empty parentheses", "Leere Klammern"))
        // Inside brackets the usual rules apply again, also within an exponent.
        val outer = inExponent
        inExponent = 0
        val inner = try {
            expression()
        } finally {
            inExponent = outer
        }
        when (peek().type) {
            T.RPAREN -> next()
            T.END -> Unit // forgive missing closing parentheses at the end
            else -> throw MathError(tr("Missing )", "Es fehlt eine )"))
        }
        return inner
    }

    private fun name(n: String): Expr {
        Fn.byName(n)?.let { fn ->
            val arg = if (peek().type == T.LPAREN) {
                next(); parenthesized()
            } else {
                if (peek().type == T.END) throw MathError(tr("$n needs an argument", "$n braucht ein Argument"))
                power()
            }
            return Expr.Call(fn, arg)
        }
        return when (n) {
            "pi", "e" -> Expr.Const(n)
            else -> Expr.Var(n)
        }
    }
}

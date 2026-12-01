package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ParserTest {

    private fun round(s: String) = Printer.print(Parser.parseExpression(s))

    @Test
    fun `prints with minimal parentheses`() {
        assertEquals("1 + 2 × 3", round("1+2*3"))
        assertEquals("(1 + 2) × 3", round("(1+2)*3"))
        assertEquals("1 − (2 − 3)", round("1-(2-3)"))
        assertEquals("2x", round("2x"))
        assertEquals("2^3^2", round("2^3^2"))
        assertEquals("(2^3)^2", round("(2^3)^2"))
        assertEquals("sin(x)", round("sin x"))
    }

    @Test
    fun `reads unicode operators`() {
        assertEquals(round("2*3:4-1"), round("2×3÷4−1"))
        assertEquals("1 ÷ 3/4", round("1 ÷ 3/4"))
        assertEquals("√(2)", round("√2"))
        assertEquals("π", round("π"))
    }

    @Test
    fun `reports helpful errors`() {
        assertEquals("Unmatched )", assertFailsWith<MathError> { Parser.parse("1+2)") }.message)
        assertEquals("Incomplete input", assertFailsWith<MathError> { Parser.parse("1+") }.message)
        assertEquals("Only one = sign is allowed", assertFailsWith<MathError> { Parser.parse("x=1=2") }.message)
        assertFailsWith<MathError> { Parser.parse("2 $ 3") }
    }
}

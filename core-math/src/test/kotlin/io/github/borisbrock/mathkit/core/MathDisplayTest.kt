package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MathDisplayTest {

    /** A compact form of the tree: {a/b} fraction, a^{b} power, √{a} root, [a] drawn brackets. */
    private fun show(n: MathNode): String = when (n) {
        is MathNode.Text -> n.text
        is MathNode.Row -> n.items.joinToString("") { show(it) }
        is MathNode.Fraction -> "{" + show(n.numerator) + "/" + show(n.denominator) + "}"
        is MathNode.Power -> show(n.base) + "^{" + show(n.exponent) + "}"
        is MathNode.Root -> "√{" + show(n.radicand) + "}"
        is MathNode.Brackets -> "[" + show(n.content) + "]"
    }

    private fun tree(s: String) = show(MathDisplay.parse(s))

    @Test
    fun fractions() {
        assertEquals("x = {1/2}", tree("x = 1/2"))
        assertEquals("{17/16}", tree("17/16"))
        assertEquals("{1/2}x", tree("1/2x"))
        assertEquals("x^{2} + {3/2}x − {1/2} = 0", tree("x^2 + (3/2)x − 1/2 = 0"))
        assertEquals("{−3 − √{17}/4}", tree("(−3 − √17)/4"))
        assertEquals("x = −{b/2a}", tree("x = −b / (2a)"))
        assertEquals("{x^{3}/3} + C", tree("x^3/3 + C"))
        assertEquals("{sin[x]/2}", tree("sin(x)/2"))
        assertEquals("3 {1/4}", tree("3 1/4"))
    }

    @Test
    fun powersAndRoots() {
        assertEquals("e^{x}", tree("e^x"))
        assertEquals("e^{2x}", tree("e^(2x)"))
        assertEquals("x^{−1}", tree("x^(−1)"))
        assertEquals("2,5 × 10^{−7}", tree("2,5 × 10^−7"))
        assertEquals("[−4]^{2}", tree("(−4)^2"))
        assertEquals("x = −{3/4} ± √{{17/16}}", tree("x = −3/4 ± √(17/16)"))
        assertEquals("x = ±√{2}", tree("x = ±√2"))
    }

    @Test
    fun plainTextStaysAsItIs() {
        assertEquals("x₁ = 0,5; x₂ = 2", tree("x₁ = 0,5; x₂ = 2"))
        assertEquals("[1,5 | 2]", tree("(1,5 | 2)"))
        assertEquals("Keine Lösung", tree("Keine Lösung"))
        assertEquals("(x", tree("(x"))
        assertTrue(!MathDisplay.needsLayout("x = 4"))
        assertTrue(MathDisplay.needsLayout("x = 1/2"))
    }

    private val layout = MathLayout(10f) { text, size -> text.length * size * 0.5f }

    @Test
    fun fractionsStackAroundTheBar() {
        val box = layout.layout(MathDisplay.parse("1/2"))
        val glyphs = box.items.filterIsInstance<MathDraw.Glyphs>()
        val one = glyphs.first { it.text == "1" }
        val two = glyphs.first { it.text == "2" }
        assertTrue(one.baseline < 0 && two.baseline > one.baseline, box.toString())
        assertTrue(box.ascent > 7.5f && box.descent > 2.5f, box.toString())
        assertEquals(1, box.items.count { it is MathDraw.Stroke })
    }

    @Test
    fun exponentsAreRaisedAndSmaller() {
        val box = layout.layout(MathDisplay.parse("x^2"))
        val two = box.items.filterIsInstance<MathDraw.Glyphs>().first { it.text == "2" }
        assertTrue(two.baseline < 0 && two.size < 10f, box.toString())
    }

    @Test
    fun longFormulasWrapAtSpaces() {
        val text = "D = (p/2)^2 − q = (3/4)^2 − (−1/2) = 17/16"
        val one = layout.layout(MathDisplay.parse(text))
        val wrapped = layout.layout(MathDisplay.parse(text), maxWidth = one.width / 2)
        assertTrue(wrapped.width <= one.width / 2 + 1f, "${wrapped.width} vs ${one.width}")
        assertTrue(wrapped.height > one.height * 1.5f)
        fun texts(b: MathBox) = b.items.filterIsInstance<MathDraw.Glyphs>().map { it.text }.filter { it.isNotBlank() }
        assertEquals(texts(one), texts(wrapped))
    }
}

package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FractionStepsTest {

    private fun steps(input: String) = FractionSteps.explain(Parser.parseExpression(input))

    @Test
    fun `adding with different denominators`() {
        assertEquals(
            listOf(
                Step("Start with", "3/4 + 1/6"),
                Step("Rewrite both fractions with the common denominator 12", "9/12 + 2/12"),
                Step("Add the numerators and keep the denominator", "11/12"),
            ),
            steps("3/4 + 1/6"),
        )
    }

    @Test
    fun `result is cancelled`() {
        val s = steps("1/6 + 1/3")
        assertEquals("1/6 + 2/6", s[1].math)
        assertEquals("3/6", s[2].math)
        assertEquals(Step("Cancel by 3", "1/2"), s[3])
    }

    @Test
    fun `multiplication and division`() {
        assertEquals(listOf("2/3 × 9/4", "18/12", "3/2"), steps("2/3 × 9/4").map { it.math })
        val div = steps("1/2 ÷ 3/4")
        assertEquals(Step("Dividing is multiplying by the reciprocal", "1/2 × 4/3"), div[1])
        assertEquals("2/3", div.last().math)
    }

    @Test
    fun `several operations are reduced one at a time`() {
        val s = steps("1/2 + 1/3 × 3/4")
        assertEquals("1/2 + 3/12", s[1].math)
        assertEquals("1/2 + 1/4", s[2].math)
        assertEquals("3/4", s.last().math)
    }

    @Test
    fun `cancels a single unreduced fraction`() {
        assertEquals(Step("Cancel by 2", "3/4"), steps("6/8").last())
    }

    @Test
    fun `only plain fraction arithmetic is explained`() {
        assertTrue(FractionSteps.canExplain(Parser.parseExpression("1/2 - 1/3")))
        assertFalse(FractionSteps.canExplain(Parser.parseExpression("1 + 2")))
        assertFalse(FractionSteps.canExplain(Parser.parseExpression("0.5/2")))
        assertFalse(FractionSteps.canExplain(Parser.parseExpression("sqrt(1/4)")))
    }
}

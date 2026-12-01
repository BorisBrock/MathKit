package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VectorsTest {

    private fun <T> de(block: () -> T) = I18n.with(Language.DE, block)
    private fun r(n: Long, d: Long = 1) = Rational.of(n, d)

    @Test
    fun readsPointsInEveryNotation() {
        val p = SpaceObject.Point(V3.of(1, 2, -3))
        assertEquals(p, Vectors.parse("(1|2|-3)"))
        assertEquals(p, Vectors.parse("P(1|2|−3)"))
        assertEquals(p, Vectors.parse("(1, 2, -3)"))
        assertEquals(p, Vectors.parse("(1; 2; -3)"))
        assertEquals(p, Vectors.parse("1 2 -3"))
        assertEquals(SpaceObject.Point(V3(r(1, 2), r(0), r(3, 2))), Vectors.parse("(0,5|0|3/2)"))
    }

    @Test
    fun readsLinesAndParametricPlanes() {
        val g = Vectors.parse("g: x = (1|2|3) + t·(1|0|−1)")
        assertEquals(SpaceObject.Line(V3.of(1, 2, 3), V3.of(1, 0, -1)), g)
        assertEquals(g, Vectors.parse("(1|2|3) + t(1|0|-1)"))
        assertEquals(g, Vectors.parse("(1|2|3) - t(-1|0|1)"))
        assertEquals(g, Vectors.parse("(1,2,3)+(1,0,-1)t"))
        val e = Vectors.parse("E: x = (1|0|0) + r(1|1|0) + s(0|1|1)")
        assertIs<SpaceObject.Plane>(e)
        assertEquals(V3.of(1, -1, 1), e.n)
        assertEquals(r(1), e.d)
    }

    @Test
    fun readsCoordinateFormsInBothNotations() {
        val e = Vectors.parse("2x + y − z = 4")
        assertIs<SpaceObject.Plane>(e)
        assertEquals(V3.of(2, 1, -1), e.n)
        assertEquals(r(4), e.d)
        assertEquals(e, Vectors.parse("E: 2x₁ + x₂ − x₃ = 4"))
        assertEquals(e, Vectors.parse("2x1 + x2 - x3 - 4 = 0"))
        val x3 = Vectors.parse("x = 3")
        assertIs<SpaceObject.Plane>(x3)
        assertEquals(V3.of(1, 0, 0), x3.n)
    }

    @Test
    fun rejectsWhatIsNotAnObject() {
        assertFailsWith<MathError> { Vectors.parse("(1|2)") }
        assertFailsWith<MathError> { Vectors.parse("(1|2|3) + t(0|0|0)") }
        assertFailsWith<MathError> { Vectors.parse("(0|0|0) + r(1|1|0) + s(2|2|0)") }
        assertFailsWith<MathError> { Vectors.parse("x^2 + y = 1") }
        assertNull(Vectors.analyze("", " "))
    }

    @Test
    fun simplifiesSquareRoots() {
        assertEquals("3", Vectors.sqrtText(r(9)))
        assertEquals("3√2 ≈ 4.24264", Vectors.sqrtText(r(18)))
        assertEquals("√6/3 ≈ 0.816497", Vectors.sqrtText(r(2, 3)))
        assertEquals("2√2/3 ≈ 0.942809", Vectors.sqrtText(r(8, 9)))
    }

    @Test
    fun planeFormsAndAxisIntercepts() {
        val res = de { Vectors.analyze("x = (1|0|0) + r(1|1|0) + s(0|1|1)", "") }!!
        assertEquals("Koordinatenform" to "E: x₁ − x₂ + x₃ = 1", res.answers[0])
        assertTrue(res.answers.any { it.second == "S1(1 | 0 | 0)" })
        val back = de { Vectors.analyze("2x1 + x2 - x3 = 4", "") }!!
        assertEquals("Parameterform", back.answers[0].first)
        assertEquals("E: x = (2 | 0 | 0) + r · (−1 | 2 | 0) + s · (1 | 0 | 2)", back.answers[0].second)
    }

    @Test
    fun twoPoints() {
        val res = Vectors.analyze("(1|2|3)", "(3|4|4)")!!
        assertEquals("d = 3", res.answers[0].second)
        assertEquals("M(2, 3, 7/2)", res.answers[2].second)
        assertEquals("p · q = 23", res.answers[3].second)
    }

    @Test
    fun pointAndLine() {
        val on = de { Vectors.analyze("(3|2|1)", "(1|2|3) + t(1|0|-1)") }!!
        assertEquals("P liegt auf g", on.answers[0].second)
        val off = Vectors.analyze("(0|0|0)", "(1|0|0) + t(0|1|0)")!!
        assertEquals("d = 1", off.answers[0].second)
        assertEquals("F(1, 0, 0)", off.answers[2].second)
    }

    @Test
    fun pointAndPlaneWithHesseNormalForm() {
        val res = Vectors.analyze("(1|1|1)", "2x + y + 2z = 14")!!
        // |2 + 1 + 2 − 14| / 3 = 3
        assertEquals("d = 3", res.answers[0].second)
        assertEquals("F(3, 2, 3)", res.answers[2].second)
        val inside = de { Vectors.analyze("2x + y + 2z = 5", "(1|1|1)") }!!
        assertEquals("P liegt in E", inside.answers[0].second)
    }

    @Test
    fun allFourPositionsOfTwoLines() {
        val cut = de { Vectors.analyze("(0|0|0) + t(1|0|0)", "(2|-1|0) + t(0|1|0)") }!!
        assertEquals("S(2 | 0 | 0)", cut.answers[0].second)
        assertEquals("≈ 90°", cut.answers[2].second)
        val skew = de { Vectors.analyze("(0|0|0) + t(1|0|0)", "(0|0|2) + t(0|1|0)") }!!
        assertEquals("g und h sind windschief", skew.answers[0].second)
        assertEquals("d = 2", skew.answers[1].second)
        val par = de { Vectors.analyze("(0|0|0) + t(1|0|0)", "(0|3|4) + t(2|0|0)") }!!
        assertEquals("g und h sind parallel", par.answers[0].second)
        assertEquals("d = 5", par.answers[1].second)
        val same = de { Vectors.analyze("(0|0|0) + t(1|1|0)", "(2|2|0) + t(-1|-1|0)") }!!
        assertEquals("g und h sind identisch", same.answers[0].second)
    }

    @Test
    fun lineAndPlane() {
        val cut = Vectors.analyze("x + y + z = 6", "(0|0|0) + t(1|1|1)")!!
        assertEquals("S(2, 2, 2)", cut.answers[0].second)
        assertEquals("≈ 90°", cut.answers[2].second)
        val par = de { Vectors.analyze("(0|0|1) + t(1|0|0)", "z = 4") }!!
        assertEquals("g ist parallel zu E", par.answers[0].second)
        assertEquals("d = 3", par.answers[1].second)
        val inside = de { Vectors.analyze("(0|0|4) + t(1|1|0)", "z = 4") }!!
        assertEquals("g liegt in E", inside.answers[0].second)
    }

    @Test
    fun twoPlanes() {
        val cut = de { Vectors.analyze("z = 0", "x = 1") }!!
        assertEquals("s: x = (1 | 0 | 0) + t · (0 | 1 | 0)", cut.answers[0].second)
        assertEquals("≈ 90°", cut.answers[2].second)
        val par = Vectors.analyze("x + y + z = 1", "2x + 2y + 2z = 8")!!
        assertEquals("E and F are parallel", par.answers[0].second)
        assertEquals("d = √3 ≈ 1.73205", par.answers[1].second)
        val same = Vectors.analyze("x + y + z = 1", "2x + 2y + 2z = 2")!!
        assertEquals("E and F are identical", same.answers[0].second)
    }
}

package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CurveAnalysisTest {

    private fun pts(f: String, a: Double = -10.0, b: Double = 10.0) = CurveAnalysis.points(PlotFunction.parse(f), a, b)
    private fun of(list: List<CurvePoint>, k: PointKind) = list.filter { it.kind == k }.sortedBy { it.x }

    @Test
    fun cubicExactly() {
        val p = pts("x^3 - 3x")
        assertEquals(listOf("−√3", "0", "√3"), of(p, PointKind.ROOT).map { it.xText })
        assertEquals("(−1 | 2)", of(p, PointKind.MAXIMUM).single().coordinates)
        assertEquals("(1 | −2)", of(p, PointKind.MINIMUM).single().coordinates)
        assertEquals("(0 | 0)", of(p, PointKind.INFLECTION).single().coordinates)
    }

    @Test
    fun parabolaAndSaddle() {
        val p = pts("x^2 - 4x + 3")
        assertEquals("(2 | −1)", of(p, PointKind.MINIMUM).single().coordinates)
        assertTrue(of(p, PointKind.INFLECTION).isEmpty())
        // x^3 has a flat point at 0 but no extremum.
        assertTrue(of(pts("x^3"), PointKind.MAXIMUM).isEmpty())
        assertTrue(of(pts("x^3"), PointKind.MINIMUM).isEmpty())
        assertEquals(1, of(pts("x^4"), PointKind.MINIMUM).size)
    }

    @Test
    fun numericFunctions() {
        val p = pts("sin(x)", -4.0, 4.0)
        val roots = of(p, PointKind.ROOT).map { it.x }
        assertEquals(3, roots.size)
        assertEquals(Math.PI, roots[2], 1e-9)
        assertEquals(Math.PI / 2, of(p, PointKind.MAXIMUM).single().x, 1e-7)
        // tan has poles, not roots, at ±π/2.
        assertEquals(1, of(pts("tan(x)", -2.0, 2.0), PointKind.ROOT).size)
    }

    @Test
    fun intersections() {
        val s = CurveAnalysis.intersections(PlotFunction.parse("x^2"), PlotFunction.parse("x + 2"), -10.0, 10.0)
        assertEquals(listOf("(−1 | 1)", "(2 | 4)"), s.map { it.coordinates })
        val n = CurveAnalysis.intersections(PlotFunction.parse("cos(x)"), PlotFunction.parse("x"), -10.0, 10.0)
        assertEquals(0.739085133, n.single().x, 1e-8)
    }

    @Test
    fun discussion() {
        val r = I18n.with(Language.DE) { CurveAnalysis.discuss("x^3 - 3x") }
        assertEquals("Hochpunkt" to "(−1 | 2)", r.answers[2])
        assertTrue(r.steps.any { it.explanation.startsWith("Nur ungerade Potenzen") })
    }
}

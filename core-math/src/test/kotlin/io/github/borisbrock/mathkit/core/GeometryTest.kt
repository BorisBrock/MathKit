package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeometryTest {

    private fun tri(vararg p: Pair<String, Double>) = TriangleSolver.solve(mapOf(*p))
    private fun close(expected: Double, actual: Double?) = assertEquals(expected, actual!!, 1e-9)

    @Test
    fun sss() {
        val t = tri("a" to 3.0, "b" to 4.0, "c" to 5.0)
        close(90.0, t.values["gamma"])
        close(6.0, t.values["area"])
        close(12.0, t.values["perimeter"])
        assertTrue(t.steps.any { it.explanation == "Law of cosines" })
    }

    @Test
    fun rightTriangleUsesPythagoras() {
        val t = tri("a" to 3.0, "b" to 4.0, "gamma" to 90.0)
        close(5.0, t.values["c"])
        assertEquals("c = √(3² + 4²) = 5", t.steps[0].math)
        close(36.8698976458, t.values["alpha"].let { Math.round(it!! * 1e10) / 1e10 })
        val legs = tri("c" to 5.0, "a" to 3.0, "gamma" to 90.0)
        close(4.0, legs.values["b"])
        val de = I18n.with(Language.DE) { tri("a" to 3.0, "b" to 4.0, "gamma" to 90.0) }
        assertEquals("Satz des Pythagoras: c² = a² + b²", de.steps[0].explanation)
    }

    @Test
    fun asaAndSas() {
        val asa = tri("alpha" to 60.0, "beta" to 60.0, "c" to 2.0)
        close(2.0, asa.values["a"])
        close(60.0, asa.values["gamma"])
        val sas = tri("b" to 2.0, "c" to 2.0, "alpha" to 60.0)
        close(2.0, sas.values["a"])
    }

    @Test
    fun ssaCanHaveTwoTriangles() {
        val t = tri("a" to 3.0, "b" to 4.0, "alpha" to 30.0)
        assertTrue(t.isComplete)
        assertNotNull(t.note)
        val one = tri("a" to 5.0, "b" to 4.0, "alpha" to 30.0)
        assertNull(one.note)
        assertNotNull(tri("a" to 1.0, "b" to 4.0, "alpha" to 30.0).error)
    }

    @Test
    fun invalidInputExplainsItself() {
        assertNotNull(tri("a" to 1.0, "b" to 2.0, "c" to 5.0).error)
        assertNotNull(tri("alpha" to 60.0, "beta" to 60.0, "gamma" to 60.0).error)
        assertNotNull(tri("alpha" to 100.0, "beta" to 90.0, "c" to 1.0).error)
        assertTrue(tri("a" to 3.0, "b" to 4.0).values.isEmpty())
    }

    @Test
    fun circle() {
        val c = CircleSolver.solve(mapOf("area" to Math.PI * 4))
        close(2.0, c.values["r"])
        close(4 * Math.PI, c.values["circumference"])
        assertEquals("U = 2πr = 12,5664", I18n.with(Language.DE) { CircleSolver.solve(mapOf("r" to 2.0)).steps[1].math })
    }

    @Test
    fun rectangle() {
        close(4.0, RectangleSolver.solve(mapOf("a" to 3.0, "d" to 5.0)).values["b"])
        val r = RectangleSolver.solve(mapOf("area" to 12.0, "perimeter" to 14.0))
        close(4.0, r.values["a"])
        close(3.0, r.values["b"])
        val dA = RectangleSolver.solve(mapOf("d" to 5.0, "area" to 12.0))
        close(4.0, dA.values["a"])
        assertNotNull(RectangleSolver.solve(mapOf("a" to 6.0, "d" to 5.0)).error)
    }

    @Test
    fun shortNumbers() {
        assertEquals("5", geo(5.0000000001))
        assertEquals("36.8699", geo(36.86989764584402))
        assertEquals("12000", geo(12000.0))
    }
}

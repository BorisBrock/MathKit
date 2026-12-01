package io.github.borisbrock.mathkit.core

import kotlin.test.Test
import kotlin.test.assertEquals

class UnitsTest {

    private fun conv(v: String, c: UnitCategory, from: String, to: String) =
        Units.format(Units.convert(Units.parseAmount(v), Units.unit(c, from), Units.unit(c, to)))

    @Test
    fun exactFactors() {
        assertEquals("1609.344", conv("1", UnitCategory.LENGTH, "mi", "m"))
        assertEquals("2.54", conv("1", UnitCategory.LENGTH, "in", "cm"))
        assertEquals("≈ 0.621371192237", conv("1", UnitCategory.LENGTH, "km", "mi"))
        assertEquals("27.7777777778".let { "≈ $it" }, conv("100", UnitCategory.SPEED, "kmh", "mps"))
        assertEquals("2.5", conv("2,5", UnitCategory.MASS, "kg", "kg"))
        assertEquals("2500", conv("2,5", UnitCategory.MASS, "kg", "g"))
    }

    @Test
    fun temperatureHasOffsets() {
        assertEquals("212", conv("100", UnitCategory.TEMPERATURE, "c", "f"))
        assertEquals("−40", conv("-40", UnitCategory.TEMPERATURE, "f", "c"))
        assertEquals("273.15", conv("0", UnitCategory.TEMPERATURE, "c", "k"))
        assertEquals("37", conv("98.6", UnitCategory.TEMPERATURE, "f", "c"))
    }

    @Test
    fun otherCategories() {
        assertEquals("1013.25", conv("1", UnitCategory.PRESSURE, "atm", "hpa"))
        assertEquals("1024", conv("1", UnitCategory.DATA, "mib", "kib"))
        assertEquals("≈ 57.2957795131", conv("1", UnitCategory.ANGLE, "rad", "deg"))
        assertEquals("3600", conv("1", UnitCategory.ENERGY, "kwh", "kj"))
        assertEquals("Länge", I18n.with(Language.DE) { UnitCategory.LENGTH.title })
    }
}

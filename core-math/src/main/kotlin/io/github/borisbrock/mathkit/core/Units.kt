package io.github.borisbrock.mathkit.core

/** A unit of measurement: value in the base unit = value × [factor] + [offset]. */
data class MeasureUnit(
    val id: String,
    private val symbolEn: String,
    val factor: Value,
    val offset: Rational = Rational.ZERO,
    private val en: String,
    private val de: String,
    private val symbolDe: String = symbolEn,
) {
    val name: String get() = tr(en, de)
    val symbol: String get() = tr(symbolEn, symbolDe)
}

enum class UnitCategory(private val en: String, private val de: String) {
    LENGTH("Length", "Länge"),
    AREA("Area", "Fläche"),
    VOLUME("Volume", "Volumen"),
    MASS("Mass", "Masse"),
    TIME("Time", "Zeit"),
    SPEED("Speed", "Geschwindigkeit"),
    TEMPERATURE("Temperature", "Temperatur"),
    ANGLE("Angle", "Winkel"),
    PRESSURE("Pressure", "Druck"),
    ENERGY("Energy", "Energie"),
    DATA("Data", "Daten"),
    ;

    val title: String get() = tr(en, de)
}

/**
 * Units with exact conversion factors wherever the definition is exact
 * (an inch is exactly 0.0254 m), so 1 mile = 1609.344 m with no rounding.
 */
object Units {

    private fun r(text: String) = Value.Exact(Rational.parseDecimal(text))
    private fun q(n: Long, d: Long) = Value.Exact(Rational.of(n, d))
    private fun u(id: String, symbol: String, factor: Value, en: String, de: String = en, offset: Rational = Rational.ZERO, symbolDe: String = symbol) =
        MeasureUnit(id, symbol, factor, offset, en, de, symbolDe)

    val all: Map<UnitCategory, List<MeasureUnit>> = mapOf(
        UnitCategory.LENGTH to listOf(
            u("mm", "mm", r("0.001"), "Millimetre", "Millimeter"),
            u("cm", "cm", r("0.01"), "Centimetre", "Zentimeter"),
            u("dm", "dm", r("0.1"), "Decimetre", "Dezimeter"),
            u("m", "m", r("1"), "Metre", "Meter"),
            u("km", "km", r("1000"), "Kilometre", "Kilometer"),
            u("in", "in", r("0.0254"), "Inch", "Zoll"),
            u("ft", "ft", r("0.3048"), "Foot", "Fuß"),
            u("yd", "yd", r("0.9144"), "Yard"),
            u("mi", "mi", r("1609.344"), "Mile", "Meile"),
            u("nmi", "nmi", r("1852"), "Nautical mile", "Seemeile", symbolDe = "sm"),
        ),
        UnitCategory.AREA to listOf(
            u("mm2", "mm²", r("0.000001"), "Square millimetre", "Quadratmillimeter"),
            u("cm2", "cm²", r("0.0001"), "Square centimetre", "Quadratzentimeter"),
            u("dm2", "dm²", r("0.01"), "Square decimetre", "Quadratdezimeter"),
            u("m2", "m²", r("1"), "Square metre", "Quadratmeter"),
            u("a", "a", r("100"), "Are", "Ar"),
            u("ha", "ha", r("10000"), "Hectare", "Hektar"),
            u("km2", "km²", r("1000000"), "Square kilometre", "Quadratkilometer"),
            u("in2", "in²", r("0.00064516"), "Square inch", "Quadratzoll"),
            u("ft2", "ft²", r("0.09290304"), "Square foot", "Quadratfuß"),
            u("acre", "ac", r("4046.8564224"), "Acre", "Acre"),
        ),
        UnitCategory.VOLUME to listOf(
            u("ml", "mL", r("0.000001"), "Millilitre", "Milliliter"),
            u("cl", "cL", r("0.00001"), "Centilitre", "Zentiliter"),
            u("l", "L", r("0.001"), "Litre", "Liter"),
            u("cm3", "cm³", r("0.000001"), "Cubic centimetre", "Kubikzentimeter"),
            u("dm3", "dm³", r("0.001"), "Cubic decimetre", "Kubikdezimeter"),
            u("m3", "m³", r("1"), "Cubic metre", "Kubikmeter"),
            u("usgal", "gal (US)", r("0.003785411784"), "US gallon", "US-Gallone"),
            u("ukgal", "gal (UK)", r("0.00454609"), "Imperial gallon", "Britische Gallone"),
            u("floz", "fl oz (US)", r("0.0000295735295625"), "US fluid ounce", "US-Flüssigunze"),
        ),
        UnitCategory.MASS to listOf(
            u("mg", "mg", r("0.000001"), "Milligram", "Milligramm"),
            u("g", "g", r("0.001"), "Gram", "Gramm"),
            u("kg", "kg", r("1"), "Kilogram", "Kilogramm"),
            u("t", "t", r("1000"), "Tonne", "Tonne"),
            u("oz", "oz", r("0.028349523125"), "Ounce", "Unze"),
            u("lb", "lb", r("0.45359237"), "Pound", "Pfund (US)"),
            u("st", "st", r("6.35029318"), "Stone"),
        ),
        UnitCategory.TIME to listOf(
            u("ms", "ms", r("0.001"), "Millisecond", "Millisekunde"),
            u("s", "s", r("1"), "Second", "Sekunde"),
            u("min", "min", r("60"), "Minute"),
            u("h", "h", r("3600"), "Hour", "Stunde"),
            u("d", "d", r("86400"), "Day", "Tag"),
            u("wk", "wk", r("604800"), "Week", "Woche", symbolDe = "Wo."),
            u("yr", "yr", r("31536000"), "Year (365 days)", "Jahr (365 Tage)", symbolDe = "J."),
        ),
        UnitCategory.SPEED to listOf(
            u("mps", "m/s", r("1"), "Metres per second", "Meter pro Sekunde"),
            u("kmh", "km/h", q(5, 18), "Kilometres per hour", "Kilometer pro Stunde"),
            u("mph", "mph", r("0.44704"), "Miles per hour", "Meilen pro Stunde"),
            u("kn", "kn", q(1852, 3600), "Knot", "Knoten"),
            u("fps", "ft/s", r("0.3048"), "Feet per second", "Fuß pro Sekunde"),
        ),
        UnitCategory.TEMPERATURE to listOf(
            u("c", "°C", r("1"), "Degrees Celsius", "Grad Celsius", offset = Rational.parseDecimal("273.15")),
            u("f", "°F", q(5, 9), "Degrees Fahrenheit", "Grad Fahrenheit", offset = Rational.parseDecimal("459.67") * Rational.of(5, 9)),
            u("k", "K", r("1"), "Kelvin"),
        ),
        UnitCategory.ANGLE to listOf(
            u("deg", "°", r("1"), "Degree", "Grad"),
            u("rad", "rad", Value.Approx(180 / Math.PI), "Radian", "Radiant (Bogenmaß)"),
            u("gon", "gon", r("0.9"), "Gradian", "Gon"),
            u("arcmin", "′", q(1, 60), "Arcminute", "Winkelminute"),
            u("arcsec", "″", q(1, 3600), "Arcsecond", "Winkelsekunde"),
            u("turn", "turn", r("360"), "Full turn", "Umdrehung", symbolDe = "U"),
        ),
        UnitCategory.PRESSURE to listOf(
            u("pa", "Pa", r("1"), "Pascal"),
            u("hpa", "hPa", r("100"), "Hectopascal", "Hektopascal"),
            u("kpa", "kPa", r("1000"), "Kilopascal"),
            u("mbar", "mbar", r("100"), "Millibar"),
            u("bar", "bar", r("100000"), "Bar"),
            u("atm", "atm", r("101325"), "Standard atmosphere", "Physikalische Atmosphäre"),
            u("mmhg", "mmHg", q(101325, 760), "Millimetre of mercury", "Millimeter Quecksilbersäule"),
            u("psi", "psi", Value.Exact(Rational.parseDecimal("4.4482216152605") / Rational.parseDecimal("0.00064516")), "Pound per square inch", "Pfund pro Quadratzoll"),
        ),
        UnitCategory.ENERGY to listOf(
            u("j", "J", r("1"), "Joule"),
            u("kj", "kJ", r("1000"), "Kilojoule"),
            u("cal", "cal", r("4.184"), "Calorie", "Kalorie"),
            u("kcal", "kcal", r("4184"), "Kilocalorie", "Kilokalorie"),
            u("wh", "Wh", r("3600"), "Watt hour", "Wattstunde"),
            u("kwh", "kWh", r("3600000"), "Kilowatt hour", "Kilowattstunde"),
            u("ev", "eV", r("0.0000000000000000001602176634"), "Electronvolt", "Elektronenvolt"),
        ),
        UnitCategory.DATA to listOf(
            u("bit", "bit", q(1, 8), "Bit"),
            u("byte", "B", r("1"), "Byte"),
            u("kb", "kB", r("1000"), "Kilobyte"),
            u("mb", "MB", r("1000000"), "Megabyte"),
            u("gb", "GB", r("1000000000"), "Gigabyte"),
            u("tb", "TB", r("1000000000000"), "Terabyte"),
            u("kib", "KiB", r("1024"), "Kibibyte"),
            u("mib", "MiB", r("1048576"), "Mebibyte"),
            u("gib", "GiB", r("1073741824"), "Gibibyte"),
        ),
    )

    fun unit(category: UnitCategory, id: String): MeasureUnit = all.getValue(category).first { it.id == id }

    /** Converts [v] from one unit to another of the same category. Exact when the factors are. */
    fun convert(v: Value, from: MeasureUnit, to: MeasureUnit): Value {
        if (from == to) return v
        val base = v * from.factor + Value.Exact(from.offset)
        return (base - Value.Exact(to.offset)) / to.factor
    }

    /** Reads a typed amount: "2.5", "2,5", "1/3" or "3 × 4". */
    fun parseAmount(text: String): Value {
        val t = text.trim()
        if (t.isEmpty()) throw MathError(tr("Enter a value", "Einen Wert eingeben"))
        // A single comma is a German decimal comma.
        val normalized = if (t.count { it == ',' } == 1 && !t.contains('.')) t.replace(',', '.') else t
        return Evaluator(AngleUnit.RADIANS).eval(Parser.parseExpression(normalized))
    }

    /** "1609.344", or "≈ 0.621371192237" when the decimal is rounded. */
    fun format(v: Value): String = (if (NumberFormat.isDecimalRounded(v)) "≈ " else "") + NumberFormat.decimal(v)
}

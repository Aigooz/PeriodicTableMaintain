package io.github.periodictable.maintain.data

import java.util.Locale

enum class ElementSortField(
    val displayName: String,
    val shortName: String,
) {
    ATOMIC_NUMBER("原子序数", "序号"),
    ATOMIC_MASS("相对原子质量", "原子量"),
    PROTONS("质子数", "质子"),
    ELECTRONS("电子数", "电子"),
    NEUTRONS("中子数（代表性核素）", "中子"),
    ATOMIC_RADIUS("原子半径", "原子半径"),
    COVALENT_RADIUS("共价半径", "共价半径"),
    ELECTRONEGATIVITY("电负性", "电负性"),
    LIQUID_DENSITY("液态密度", "液态密度"),
    DENSITY("密度", "密度"),
    BRINELL_HARDNESS("布氏硬度", "布氏硬度"),
    MOHs_HARDNESS("莫氏硬度", "莫氏硬度"),
    FIRST_IONIZATION("第一电离能", "电离能"),
    MELTING_POINT("熔点", "熔点"),
    BOILING_POINT("沸点", "沸点"),
    NEUTRON_CROSS_SECTION("中子截面", "中子截面"),
}

/**
 * Sorts the entire element collection while keeping missing scientific values
 * at the end for both ascending and descending requests.
 */
fun sortElements(
    elements: List<Element>,
    properties: Map<Int, ElementProperties>,
    extendedProperties: Map<Int, ElementExtendedProperties>,
    field: ElementSortField,
    ascending: Boolean,
): List<Element> {
    val comparator = Comparator<Element> { left, right ->
        val leftValue = elementSortValue(left, properties[left.atomicNumber], extendedProperties[left.atomicNumber], field)
        val rightValue = elementSortValue(right, properties[right.atomicNumber], extendedProperties[right.atomicNumber], field)
        when {
            leftValue == null && rightValue == null ->
                left.atomicNumber.compareTo(right.atomicNumber)
            leftValue == null -> 1
            rightValue == null -> -1
            leftValue == rightValue -> left.atomicNumber.compareTo(right.atomicNumber)
            ascending -> leftValue.compareTo(rightValue)
            else -> rightValue.compareTo(leftValue)
        }
    }
    return elements.sortedWith(comparator)
}

internal fun elementSortValue(
    element: Element,
    properties: ElementProperties?,
    extended: ElementExtendedProperties?,
    field: ElementSortField,
): Double? {
    val value: Double? = when (field) {
        ElementSortField.ATOMIC_NUMBER -> element.atomicNumber.toDouble()
        ElementSortField.ATOMIC_MASS -> representativeAtomicMass(element.atomicMass)
        ElementSortField.PROTONS,
        ElementSortField.ELECTRONS,
        -> element.atomicNumber.toDouble()
        ElementSortField.NEUTRONS -> representativeNeutronSortValue(element)
        ElementSortField.ATOMIC_RADIUS -> properties?.atomicRadiusPm?.toDouble()
        ElementSortField.COVALENT_RADIUS -> properties?.covalentRadiusPm?.toDouble()
        ElementSortField.ELECTRONEGATIVITY -> numericValue(element.electronegativity)
        ElementSortField.LIQUID_DENSITY -> numericValue(extended?.liquidDensity)
        ElementSortField.DENSITY -> numericValue(element.density)
        ElementSortField.BRINELL_HARDNESS -> extended?.brinellHardnessMpa
        ElementSortField.MOHs_HARDNESS -> extended?.mohsHardness
        ElementSortField.FIRST_IONIZATION -> properties?.firstIonizationEv
        ElementSortField.MELTING_POINT -> temperatureKelvin(element.meltingPoint)
        ElementSortField.BOILING_POINT -> temperatureKelvin(element.boilingPoint)
        ElementSortField.NEUTRON_CROSS_SECTION -> extended?.neutronCrossSectionBarns
    }
    return value?.takeIf { it.isFinite() }
}

private fun representativeNeutronSortValue(element: Element): Double? {
    if (representativeAtomicMass(element.atomicMass) == null) return null
    val massNumber = REPRESENTATIVE_NUCLIDE_MASS_NUMBERS[element.atomicNumber] ?: return null
    return (massNumber - element.atomicNumber)
        .takeIf { it >= 0 }
        ?.toDouble()
}

internal fun representativeAtomicMass(value: String): Double? {
    val interval = INTERVAL_ATOMIC_MASS.matchEntire(value) ?: run {
        val standard = STANDARD_ATOMIC_MASS.matchEntire(value) ?: return null
        return standard.groupValues[1].toFiniteDoubleOrNull()
            ?.takeIf { it in 0.5..400.0 }
    }
    val first = interval.groupValues[1].toFiniteDoubleOrNull() ?: return null
    val second = interval.groupValues[2].toFiniteDoubleOrNull() ?: return null
    if (first !in 0.5..400.0 || second !in first..400.0) return null
    return ((first + second) / 2.0).takeIf { it.isFinite() }
}

internal fun numericValue(raw: String?): Double? {
    val normalized = raw?.trim().orEmpty().replace(',', '.')
    if (normalized.isBlank()) return null
    return NUMERIC_QUANTITY.matchEntire(normalized)
        ?.groupValues
        ?.getOrNull(1)
        ?.toFiniteDoubleOrNull()
}

internal fun temperatureKelvin(raw: String?): Double? {
    val value = raw?.trim().orEmpty()
    if (value.isBlank()) return null
    val kelvin = KELVIN.matchEntire(value)
        ?.groupValues
        ?.getOrNull(1)
        ?.toFiniteDoubleOrNull()
    if (kelvin != null) return kelvin
    val celsius = CELSIUS.matchEntire(value)
        ?.groupValues
        ?.getOrNull(1)
        ?.toFiniteDoubleOrNull()
    if (celsius != null) return celsius + 273.15
    return null
}

private const val NUMBER_PATTERN = """[-+]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][-+]?\d+)?"""

private val INTERVAL_ATOMIC_MASS = Regex(
    """^\s*\[\s*($NUMBER_PATTERN)\s*,\s*($NUMBER_PATTERN)\s*]\s*$""",
)
private val STANDARD_ATOMIC_MASS = Regex(
    """^\s*($NUMBER_PATTERN)(?:\s*\(\d+\))?\s*$""",
)
private val NUMERIC_QUANTITY = Regex(
    """^\s*($NUMBER_PATTERN)(?:\s*(?:g/cm(?:³|3|\^3)|kg/m(?:³|3|\^3)|Pauling))?\s*$""",
    RegexOption.IGNORE_CASE,
)
private val KELVIN = Regex("""^\s*($NUMBER_PATTERN)\s*K\s*$""", RegexOption.IGNORE_CASE)
private val CELSIUS = Regex(
    """^\s*($NUMBER_PATTERN)\s*(?:°\s*C|Celsius)\s*$""",
    RegexOption.IGNORE_CASE,
)

// NIST Atomic Weights and Isotopic Compositions: naturally occurring elements
// use the mass number with the greatest reported isotopic composition.
// Elements without a natural composition use the conventional representative
// isotope already defined by the app's molar-mass data contract.
private val REPRESENTATIVE_NUCLIDE_MASS_NUMBERS = mapOf(
    1 to 1, 2 to 4, 3 to 7, 4 to 9, 5 to 11, 6 to 12, 7 to 14, 8 to 16,
    9 to 19, 10 to 20, 11 to 23, 12 to 24, 13 to 27, 14 to 28, 15 to 31,
    16 to 32, 17 to 35, 18 to 40, 19 to 39, 20 to 40, 21 to 45, 22 to 48,
    23 to 51, 24 to 52, 25 to 55, 26 to 56, 27 to 59, 28 to 58, 29 to 63,
    30 to 64, 31 to 69, 32 to 74, 33 to 75, 34 to 80, 35 to 79, 36 to 84,
    37 to 85, 38 to 88, 39 to 89, 40 to 90, 41 to 93, 42 to 98, 43 to 98,
    44 to 102, 45 to 103, 46 to 106, 47 to 107, 48 to 114, 49 to 115,
    50 to 120, 51 to 121, 52 to 130, 53 to 127, 54 to 132, 55 to 133,
    56 to 138, 57 to 139, 58 to 140, 59 to 141, 60 to 142, 61 to 145,
    62 to 152, 63 to 153, 64 to 158, 65 to 159, 66 to 164, 67 to 165,
    68 to 166, 69 to 169, 70 to 174, 71 to 175, 72 to 180, 73 to 181,
    74 to 184, 75 to 187, 76 to 192, 77 to 193, 78 to 195, 79 to 197,
    80 to 202, 81 to 205, 82 to 208, 83 to 209, 84 to 209, 85 to 210,
    86 to 222, 87 to 223, 88 to 226, 89 to 227, 90 to 232, 91 to 231,
    92 to 238, 93 to 237, 94 to 244, 95 to 243, 96 to 247, 97 to 247,
    98 to 251, 99 to 252, 100 to 257, 101 to 258, 102 to 259, 103 to 266,
    104 to 267, 105 to 268, 106 to 269, 107 to 270, 108 to 269, 109 to 278,
    110 to 281, 111 to 282, 112 to 285, 113 to 286, 114 to 289, 115 to 290,
    116 to 293, 117 to 294, 118 to 294,
)

private fun String.toFiniteDoubleOrNull(): Double? =
    toDoubleOrNull()?.takeIf { it.isFinite() }

fun ElementSortField.subtitleFor(element: Element, properties: ElementProperties?, extended: ElementExtendedProperties?): String {
    val value = elementSortValue(element, properties, extended, this)
    if (value == null) return "—"
    val formatted = if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(Locale.ROOT, "%.3f", value).trimEnd('0').trimEnd('.')
    }
    return when (this) {
        ElementSortField.ATOMIC_MASS -> formatted
        ElementSortField.ATOMIC_RADIUS,
        ElementSortField.COVALENT_RADIUS,
        -> "$formatted pm"
        ElementSortField.BRINELL_HARDNESS -> "$formatted MPa"
        ElementSortField.MOHs_HARDNESS -> formatted
        ElementSortField.FIRST_IONIZATION -> "$formatted eV"
        ElementSortField.MELTING_POINT,
        ElementSortField.BOILING_POINT,
        -> "$formatted K"
        ElementSortField.NEUTRON_CROSS_SECTION -> "$formatted b"
        ElementSortField.LIQUID_DENSITY -> {
            val cubicCentimetreValue = value / 1000.0
            val display = if (cubicCentimetreValue == cubicCentimetreValue.toLong().toDouble()) {
                cubicCentimetreValue.toLong().toString()
            } else {
                String.format(Locale.ROOT, "%.4f", cubicCentimetreValue).trimEnd('0').trimEnd('.')
            }
            "$display g/cm³（由 kg/m³ 换算）"
        }
        ElementSortField.DENSITY -> "$formatted g/cm³"
        else -> formatted
    }
}

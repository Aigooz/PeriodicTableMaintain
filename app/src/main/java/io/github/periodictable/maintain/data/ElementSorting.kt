package io.github.periodictable.maintain.data

import java.util.Locale
import kotlin.math.roundToInt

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
): Double? = when (field) {
    ElementSortField.ATOMIC_NUMBER -> element.atomicNumber.toDouble()
    ElementSortField.ATOMIC_MASS -> representativeAtomicMass(element.atomicMass)
    ElementSortField.PROTONS,
    ElementSortField.ELECTRONS,
    -> element.atomicNumber.toDouble()
    ElementSortField.NEUTRONS -> representativeAtomicMass(element.atomicMass)
        ?.let { (it.roundToInt() - element.atomicNumber).toDouble().takeIf { neutrons -> neutrons >= 0.0 } }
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

internal fun representativeAtomicMass(value: String): Double? {
    val numbers = NUMBER.findAll(value)
        .mapNotNull { it.value.toDoubleOrNull() }
        .filter { it in 0.5..400.0 }
        .toList()
    if (numbers.isEmpty()) return null
    return if (value.trimStart().startsWith("[") && numbers.size >= 2) {
        (numbers[0] + numbers[1]) / 2.0
    } else {
        numbers.first()
    }
}

internal fun numericValue(raw: String?): Double? {
    val normalized = raw?.trim().orEmpty().replace(',', '.')
    if (normalized.isBlank()) return null
    return NUMBER.find(normalized)?.value?.toDoubleOrNull()
}

internal fun temperatureKelvin(raw: String?): Double? {
    val value = raw?.trim().orEmpty()
    if (value.isBlank()) return null
    val kelvin = KELVIN.find(value)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    if (kelvin != null) return kelvin
    val celsius = CELSIUS.find(value)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    if (celsius != null) return celsius + 273.15
    return null
}

private val NUMBER = Regex("""[-+]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][-+]?\d+)?""")
private val KELVIN = Regex("""([-+]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][-+]?\d+)?)\s*K""", RegexOption.IGNORE_CASE)
private val CELSIUS = Regex("""([-+]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][-+]?\d+)?)\s*(?:°\s*C|Celsius)""", RegexOption.IGNORE_CASE)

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

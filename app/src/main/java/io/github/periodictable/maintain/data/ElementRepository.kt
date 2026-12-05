package io.github.periodictable.maintain.data

import android.content.Context

class ElementRepository(private val context: Context) {
    val elements: List<Element> by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val json = context.assets.open("elements_base.json").bufferedReader().use { it.readText() }
        ElementJsonParser.parse(json)
    }

    val isotopeData: IsotopeParseResult by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val json = context.assets.open("isotopes_clean.json").bufferedReader().use { it.readText() }
        ElementJsonParser.parseIsotopes(json, elements)
    }

    val isotopes: Map<Int, List<Isotope>>
        get() = isotopeData.byElement

    val elementProperties: ElementPropertyData by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val json = context.assets.open("elements_properties.json").bufferedReader().use { it.readText() }
        ElementPropertiesParser.parse(json)
    }

    val elementExtendedProperties: ElementExtendedPropertyData by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val json = context.assets
            .open("elements_extended_properties.json")
            .bufferedReader()
            .use { it.readText() }
        ElementExtendedPropertiesParser.parse(json)
    }

    val compoundReferences: CompoundReferenceData by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val json = context.assets
            .open("compound_references.json")
            .bufferedReader()
            .use { it.readText() }
        CompoundReferenceParser.parse(json)
    }

    val chemistryReferences: ChemistryReferenceData by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val json = context.assets
            .open("chemistry_reference.json")
            .bufferedReader()
            .use { it.readText() }
        ChemistryReferenceParser.parse(json)
    }

    val molecularDipoles: MolecularDipoleData by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val json = context.assets
            .open("molecular_dipoles.json")
            .bufferedReader()
            .use { it.readText() }
        MolecularDipoleParser.parse(json)
    }

    fun byNumber(number: Int): Element? = elements.firstOrNull { it.atomicNumber == number }

    fun search(query: String, category: ElementCategory?): List<Element> {
        val normalized = query.trim().lowercase()
        return elements.filter { element ->
            (category == null || element.category == category) &&
                (normalized.isEmpty() ||
                    element.atomicNumber.toString() == normalized ||
                    element.symbol.lowercase().contains(normalized) ||
                    element.nameZh.contains(normalized) ||
                    element.nameEn.lowercase().contains(normalized))
        }
    }
}

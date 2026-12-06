package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.ElementExtendedProperties
import io.github.periodictable.maintain.data.ElementProperties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ElementBrowseScreensTest {
    private val hydrogen = element(
        number = 1,
        symbol = "H",
        nameZh = "氢",
        nameEn = "Hydrogen",
        mass = "1.008",
        density = "0.00008988",
    )
    private val carbon = element(
        number = 6,
        symbol = "C",
        nameZh = "碳",
        nameEn = "Carbon",
        mass = "12.011",
        density = "2.267",
    )
    private val properties = mapOf(
        1 to ElementProperties(
            atomicNumber = 1,
            latinName = "Hydrogenium",
            casNumber = "1333-74-0",
            electronAffinityEv = 0.754,
        ),
        6 to ElementProperties(
            atomicNumber = 6,
            casNumber = "7440-44-0",
            electricalConductivity = "1.0e5 S/m",
        ),
    )
    private val extended = mapOf(
        1 to ElementExtendedProperties(
            atomicNumber = 1,
            symbol = "H",
            name = "Hydrogen",
            alternativeNames = listOf("氢气"),
        ),
    )
    private val elements = listOf(hydrogen, carbon)

    @Test
    fun nameSearchMatchesChineseEnglishAndAliases() {
        assertEquals(
            listOf(1),
            search("氢", ElementSearchField.NAME).map { it.atomicNumber },
        )
        assertEquals(
            listOf(1),
            search("Hydrogen", ElementSearchField.NAME).map { it.atomicNumber },
        )
        assertEquals(
            listOf(1),
            search("氢气", ElementSearchField.NAME).map { it.atomicNumber },
        )
    }

    @Test
    fun numericAndPropertySearchUseTheirSpecificFields() {
        assertEquals(
            listOf(6),
            search("6", ElementSearchField.ATOMIC_NUMBER).map { it.atomicNumber },
        )
        assertEquals(
            listOf(1),
            search("1333-74-0", ElementSearchField.CAS).map { it.atomicNumber },
        )
        assertEquals(
            listOf(6),
            search("1.0e5", ElementSearchField.CONDUCTIVITY).map { it.atomicNumber },
        )
    }

    @Test
    fun allFieldsSearchIncludesPropertyDataWithoutCrossFieldLeaks() {
        assertEquals(
            listOf(1),
            search("1333-74-0", ElementSearchField.ALL).map { it.atomicNumber },
        )
        assertTrue(search("1333-74-0", ElementSearchField.DENSITY).isEmpty())
    }

    @Test
    fun blankQueryReturnsTheSelectedCategory() {
        val nonmetals = filterElementsForSearch(
            elements = elements,
            properties = properties,
            extendedProperties = extended,
            query = "",
            field = ElementSearchField.ALL,
            category = ElementCategory.REACTIVE_NONMETAL,
        )
        assertEquals(listOf(1, 6), nonmetals.map { it.atomicNumber })
    }

    private fun search(query: String, field: ElementSearchField): List<Element> =
        filterElementsForSearch(
            elements = elements,
            properties = properties,
            extendedProperties = extended,
            query = query,
            field = field,
        )

    private fun element(
        number: Int,
        symbol: String,
        nameZh: String,
        nameEn: String,
        mass: String,
        density: String,
    ) = Element(
        atomicNumber = number,
        symbol = symbol,
        nameZh = nameZh,
        nameEn = nameEn,
        atomicMass = mass,
        category = ElementCategory.REACTIVE_NONMETAL,
        period = if (number <= 2) 1 else 2,
        group = if (number == 1) 1 else 14,
        block = if (number == 1) "s" else "p",
        electronConfiguration = if (number == 1) "1s1" else "1s2 2s2 2p2",
        description = "",
        density = density,
    )
}

package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.ElementExtendedProperties
import io.github.periodictable.maintain.data.ElementProperties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ElementPropertySearchTest {
    @Test
    fun nameSymbolAndNumberAreFieldAware() {
        val hydrogen = hydrogen()

        assertTrue(matches(hydrogen, "氢", PeriodicTableSearchField.NAME))
        assertTrue(matches(hydrogen, "hydr", PeriodicTableSearchField.NAME))
        assertTrue(matches(hydrogen, "h", PeriodicTableSearchField.SYMBOL))
        assertTrue(matches(hydrogen, "1", PeriodicTableSearchField.ATOMIC_NUMBER))
        assertTrue(matches(hydrogen, "氢", PeriodicTableSearchField.ALL))
    }

    @Test
    fun atomicNumberDoesNotUseFalseWholeNumberContainsMatching() {
        assertFalse(
            matches(
                element(11, "Na", "钠"),
                "1",
                PeriodicTableSearchField.ATOMIC_NUMBER,
            ),
        )
        assertTrue(
            matches(
                element(11, "Na", "钠"),
                "11",
                PeriodicTableSearchField.ATOMIC_NUMBER,
            ),
        )
    }

    @Test
    fun atomicMassDensityAndElectronegativityTolerateDecimalCommas() {
        val hydrogen = hydrogen()

        assertTrue(matches(hydrogen, "1.008", PeriodicTableSearchField.ATOMIC_MASS))
        assertTrue(matches(hydrogen, "1，008", PeriodicTableSearchField.ATOMIC_MASS))
        assertTrue(matches(hydrogen, "0,00008988", PeriodicTableSearchField.DENSITY))
        assertFalse(matches(hydrogen, "3", PeriodicTableSearchField.DENSITY))
        assertTrue(matches(hydrogen, "2,20", PeriodicTableSearchField.ELECTRONEGATIVITY))
    }

    @Test
    fun radiiUsePassedPropertyMaps() {
        val hydrogen = hydrogen()
        val properties = ElementProperties(
            atomicNumber = 1,
            atomicRadiusPm = 25,
            covalentRadiusPm = 31,
        )

        assertTrue(
            elementMatchesSearch(
                element = hydrogen,
                query = "25",
                field = PeriodicTableSearchField.ATOMIC_RADIUS,
                properties = properties,
            ),
        )
        assertTrue(
            elementMatchesSearch(
                element = hydrogen,
                query = "31",
                field = PeriodicTableSearchField.COVALENT_RADIUS,
                properties = properties,
            ),
        )
        assertFalse(
            elementMatchesSearch(
                element = hydrogen,
                query = "25",
                field = PeriodicTableSearchField.COVALENT_RADIUS,
                properties = properties,
            ),
        )
    }

    @Test
    fun extendedPropertiesProvideAlternativeNamesAndLiquidDensity() {
        val hydrogen = hydrogen()
        val extended = ElementExtendedProperties(
            atomicNumber = 1,
            symbol = "H",
            name = "Hydrogen",
            alternativeNames = listOf("Protium"),
            liquidDensity = "70.8 kg/m³",
        )

        assertTrue(
            elementMatchesSearch(
                element = hydrogen,
                query = "protium",
                field = PeriodicTableSearchField.NAME,
                extended = extended,
            ),
        )
        assertTrue(
            elementMatchesSearch(
                element = hydrogen,
                query = "70,8",
                field = PeriodicTableSearchField.DENSITY,
                extended = extended,
            ),
        )
    }

    @Test
    fun electronSearchSupportsCountAndShellPrefix() {
        val sodium = element(
            number = 11,
            symbol = "Na",
            nameZh = "钠",
            electronConfiguration = "[Ne] 3s1",
        )

        assertTrue(matches(sodium, "11", PeriodicTableSearchField.ELECTRONS))
        assertTrue(matches(sodium, "2,8,1", PeriodicTableSearchField.ELECTRONS))
        assertTrue(matches(sodium, "2，8，1", PeriodicTableSearchField.ELECTRONS))
        assertTrue(matches(sodium, "2,8", PeriodicTableSearchField.ELECTRONS))
        assertFalse(matches(sodium, "10", PeriodicTableSearchField.ELECTRONS))
    }

    @Test
    fun localizedCategoryPeriodGroupAndDiscoveryYearAreSearchable() {
        val hydrogen = hydrogen()

        assertTrue(matches(hydrogen, "非金属", PeriodicTableSearchField.CATEGORY))
        assertTrue(matches(hydrogen, "第1", PeriodicTableSearchField.PERIOD_GROUP))
        assertTrue(matches(hydrogen, "1766", PeriodicTableSearchField.DISCOVERY_YEAR))
    }

    @Test
    fun categoryFilterRemainsIndependentFromQuery() {
        val hydrogen = hydrogen()
        val helium = element(
            number = 2,
            symbol = "He",
            nameZh = "氦",
            category = ElementCategory.NOBLE_GAS,
        )

        val results = filterElementsForSearch(
            elements = listOf(hydrogen, helium),
            query = "",
            field = PeriodicTableSearchField.ALL,
            selectedCategory = ElementCategory.NOBLE_GAS,
            properties = emptyMap(),
            extendedProperties = emptyMap(),
        )

        assertEquals(listOf(2), results.map { it.atomicNumber })
    }

    private fun matches(
        element: Element,
        query: String,
        field: PeriodicTableSearchField,
    ): Boolean = elementMatchesSearch(
        element = element,
        query = query,
        field = field,
    )

    private fun hydrogen(): Element = element(
        number = 1,
        symbol = "H",
        nameZh = "氢",
        atomicMass = "1.008",
        density = "0.00008988 g/cm³",
        electronegativity = "2.20",
        electronConfiguration = "1s1",
        discoveryYear = "1766",
    )

    private fun element(
        number: Int,
        symbol: String,
        nameZh: String,
        atomicMass: String = number.toString(),
        category: ElementCategory = ElementCategory.REACTIVE_NONMETAL,
        density: String = "",
        electronegativity: String = "",
        electronConfiguration: String = "1s1",
        discoveryYear: String = "",
    ): Element = Element(
        atomicNumber = number,
        symbol = symbol,
        nameZh = nameZh,
        nameEn = when (number) {
            1 -> "Hydrogen"
            2 -> "Helium"
            11 -> "Sodium"
            else -> "Element $number"
        },
        atomicMass = atomicMass,
        category = category,
        period = 1,
        group = 1,
        block = "s",
        electronConfiguration = electronConfiguration,
        description = "",
        discoveryYear = discoveryYear,
        density = density,
        electronegativity = electronegativity,
    )
}

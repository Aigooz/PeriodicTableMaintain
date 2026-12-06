package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElementSortingTest {
    @Test
    fun representativeAtomicMassUsesIntervalMidpointAndAcceptsUncertainty() {
        assertEquals(35.4515, representativeAtomicMass("[35.446, 35.457]") ?: 0.0, 0.0001)
        assertEquals(55.845, representativeAtomicMass("55.845(2)") ?: 0.0, 0.0001)
        assertNull(representativeAtomicMass("not 35.45"))
        assertNull(representativeAtomicMass("[35.457, 35.446]"))
        assertNull(representativeAtomicMass(""))
    }

    @Test
    fun representativeNeutronsUseNuclideMassNumberAndKeepBlankSafety() {
        val chlorine = element(
            number = 17,
            mass = "[35.446, 35.457]",
            symbol = "Cl",
        )
        assertEquals(
            18.0,
            elementSortValue(chlorine, null, null, ElementSortField.NEUTRONS)
        )

        // Nickel's dominant nuclide is Ni-58, while its standard atomic weight rounds to 59.
        val nickel = element(number = 28, mass = "58.6934(4)", symbol = "Ni")
        assertEquals(
            30.0,
            elementSortValue(nickel, null, null, ElementSortField.NEUTRONS)
        )

        assertEquals(
            0.0,
            elementSortValue(
                element(number = 1, mass = "[1.00784, 1.00811]", symbol = "H"),
                null,
                null,
                ElementSortField.NEUTRONS,
            ),
        )
        assertNull(elementSortValue(blankChlorine(), null, null, ElementSortField.NEUTRONS))
        assertNull(
            elementSortValue(
                blankChlorine().copy(atomicMass = "not 35.45"),
                null,
                null,
                ElementSortField.NEUTRONS,
            ),
        )
    }

    @Test
    fun everyAvailableSortFieldProducesFiniteValues() {
        val iron = element(
            number = 26,
            mass = "55.845(2)",
            electronegativity = "1.83",
            symbol = "Fe",
            density = "7.874 g/cm³",
            meltingPoint = "1811 K",
            boilingPoint = "3134 K",
        )
        val properties = ElementProperties(
            atomicNumber = 26,
            atomicRadiusPm = 140,
            covalentRadiusPm = 132,
            firstIonizationEv = 7.9024,
        )
        val extended = elementExtended(
            atomicNumber = 26,
            symbol = "Fe",
            liquidDensity = "6980 kg/m^3",
            brinellHardnessMpa = 490.0,
            mohsHardness = 4.0,
            neutronCrossSectionBarns = 14.0,
        )

        ElementSortField.entries.forEach { field ->
            val value = elementSortValue(iron, properties, extended, field)
            assertNotNull("$field should be available", value)
            assertTrue("$field should be finite", value!!.isFinite())
        }
    }

    @Test
    fun missingValuesRemainNullForEveryPropertySortField() {
        val missing = element(
            number = 6,
            mass = "",
            electronegativity = "",
            symbol = "C",
            density = "",
            meltingPoint = "",
            boilingPoint = "",
        )
        val properties = ElementProperties(atomicNumber = 6)
        val extended = elementExtended(6, "C")
        val intrinsicFields = setOf(
            ElementSortField.ATOMIC_NUMBER,
            ElementSortField.PROTONS,
            ElementSortField.ELECTRONS,
        )

        ElementSortField.entries.forEach { field ->
            val value = elementSortValue(missing, properties, extended, field)
            if (field in intrinsicFields) {
                assertNotNull("$field should remain available", value)
                assertTrue("$field should be finite", value!!.isFinite())
            } else {
                assertNull("$field should stay missing", value)
            }
        }
    }

    @Test
    fun propertySortsUseTypedOrStrictWholeStringValues() {
        val sample = element(
            number = 26,
            mass = "55.845(2)",
            electronegativity = "1.83",
            symbol = "Fe",
            density = "7.874 g/cm³",
            meltingPoint = "1811 K",
            boilingPoint = "3134 K",
        )
        val properties = ElementProperties(
            atomicNumber = 26,
            atomicRadiusPm = 140,
            covalentRadiusPm = 132,
            firstIonizationEv = 7.9024,
        )
        val extended = elementExtended(
            atomicNumber = 26,
            symbol = "Fe",
            liquidDensity = "6980 kg/m^3",
            brinellHardnessMpa = 490.0,
            mohsHardness = 4.0,
            neutronCrossSectionBarns = 14.0,
        )

        assertEquals(
            140.0,
            elementSortValue(sample, properties, extended, ElementSortField.ATOMIC_RADIUS)
        )
        assertEquals(
            132.0,
            elementSortValue(sample, properties, extended, ElementSortField.COVALENT_RADIUS)
        )
        assertEquals(
            6980.0,
            elementSortValue(sample, properties, extended, ElementSortField.LIQUID_DENSITY)
        )
        assertEquals(
            7.874,
            elementSortValue(sample, properties, extended, ElementSortField.DENSITY)
        )
        assertEquals(
            273.15 + 25.0,
            temperatureKelvin("25 °C") ?: 0.0,
            0.0001,
        )

        val junk = sample.copy(
            electronegativity = "about 1.83",
            density = "density 7.874 g/cm³",
            meltingPoint = "about 1811 K",
        )
        val junkExtended = extended.copy(liquidDensity = "density 6980 kg/m^3")
        assertNull(elementSortValue(junk, properties, junkExtended, ElementSortField.ELECTRONEGATIVITY))
        assertNull(elementSortValue(junk, properties, junkExtended, ElementSortField.DENSITY))
        assertNull(elementSortValue(junk, properties, junkExtended, ElementSortField.MELTING_POINT))
        assertNull(elementSortValue(junk, properties, junkExtended, ElementSortField.LIQUID_DENSITY))
        assertNull(numericValue("1e999 kg/m^3"))
    }

    @Test
    fun formattedSortValuesCarryOnlyTheCorrectUnits() {
        val sample = element(26, "55.845", "1.83", symbol = "Fe")
        val extended = elementExtended(
            atomicNumber = 26,
            symbol = "Fe",
            liquidDensity = "6980 kg/m^3",
            brinellHardnessMpa = 490.0,
            mohsHardness = 4.0,
        )
        assertEquals(
            "4",
            ElementSortField.MOHs_HARDNESS.subtitleFor(sample, null, extended),
        )
        assertEquals(
            "490 MPa",
            ElementSortField.BRINELL_HARDNESS.subtitleFor(sample, null, extended),
        )
        assertEquals(
            "6.98 g/cm³（由 kg/m³ 换算）",
            ElementSortField.LIQUID_DENSITY.subtitleFor(sample, null, extended),
        )
    }

    @Test
    fun nonFiniteScientificValuesAreTreatedAsMissing() {
        val sample = element(
            number = 26,
            mass = "55.845(2)",
            electronegativity = "2.2 Pauling",
            symbol = "Fe",
            density = "7.874 g/cm³",
            meltingPoint = "1e999 K",
            boilingPoint = "-Infinity K",
        )
        val properties = ElementProperties(
            atomicNumber = 26,
            firstIonizationEv = Double.NaN,
        )
        val extended = elementExtended(
            atomicNumber = 26,
            symbol = "Fe",
            liquidDensity = "1e999 kg/m^3",
            brinellHardnessMpa = Double.POSITIVE_INFINITY,
            mohsHardness = Double.NaN,
            neutronCrossSectionBarns = Double.NEGATIVE_INFINITY,
        )

        assertNull(elementSortValue(sample, properties, extended, ElementSortField.MELTING_POINT))
        assertNull(elementSortValue(sample, properties, extended, ElementSortField.BOILING_POINT))
        assertNull(elementSortValue(sample, properties, extended, ElementSortField.FIRST_IONIZATION))
        assertNull(elementSortValue(sample, properties, extended, ElementSortField.LIQUID_DENSITY))
        assertNull(elementSortValue(sample, properties, extended, ElementSortField.BRINELL_HARDNESS))
        assertNull(elementSortValue(sample, properties, extended, ElementSortField.MOHs_HARDNESS))
        assertNull(
            elementSortValue(sample, properties, extended, ElementSortField.NEUTRON_CROSS_SECTION)
        )
        assertNull(temperatureKelvin("1e999 K"))
        assertEquals(
            2.2,
            elementSortValue(sample, properties, extended, ElementSortField.ELECTRONEGATIVITY)
                ?: 0.0,
            0.0001,
        )
    }

    @Test
    fun sortingIsDeterministicAndKeepsMissingValuesAtTheEnd() {
        val elements = listOf(
            element(1, "1.008", "2.20", symbol = "H"),
            element(2, "", "", symbol = "He"),
            element(3, "22.99", "0.98", symbol = "Li"),
        )
        val properties = mapOf(
            1 to ElementProperties(
                atomicNumber = 1,
                atomicRadiusPm = 25,
                covalentRadiusPm = 31,
                firstIonizationEv = 13.598,
            ),
            3 to ElementProperties(
                atomicNumber = 3,
                atomicRadiusPm = 145,
                covalentRadiusPm = 128,
                firstIonizationEv = 5.392,
            ),
        )
        val extended = mapOf(
            1 to elementExtended(
                atomicNumber = 1,
                symbol = "H",
                liquidDensity = "70.8 kg/m^3",
                brinellHardnessMpa = 1.0,
                mohsHardness = 1.0,
                neutronCrossSectionBarns = 0.332,
            ),
            3 to elementExtended(
                atomicNumber = 3,
                symbol = "Li",
                liquidDensity = "512 kg/m^3",
                brinellHardnessMpa = 5.0,
                mohsHardness = 0.6,
                neutronCrossSectionBarns = 71.0,
            ),
        )
        val intrinsicFields = setOf(
            ElementSortField.ATOMIC_NUMBER,
            ElementSortField.PROTONS,
            ElementSortField.ELECTRONS,
        )
        val fieldElements = elements.map { element ->
            when (element.atomicNumber) {
                1 -> element.copy(
                    density = "0.00008988 g/cm³",
                    meltingPoint = "14.01 K",
                    boilingPoint = "20.28 K",
                )
                3 -> element.copy(
                    density = "0.534 g/cm³",
                    meltingPoint = "453.65 K",
                    boilingPoint = "1615 K",
                )
                else -> element
            }
        }

        ElementSortField.entries.filterNot { it in intrinsicFields }.forEach { field ->
            val firstAscending = sortElements(fieldElements, properties, extended, field, true)
            val secondAscending = sortElements(fieldElements, properties, extended, field, true)
            val expectedAscending = when (field) {
                ElementSortField.ATOMIC_MASS,
                ElementSortField.NEUTRONS,
                ElementSortField.ATOMIC_RADIUS,
                ElementSortField.COVALENT_RADIUS,
                ElementSortField.LIQUID_DENSITY,
                ElementSortField.DENSITY,
                ElementSortField.BRINELL_HARDNESS,
                ElementSortField.MELTING_POINT,
                ElementSortField.BOILING_POINT,
                ElementSortField.NEUTRON_CROSS_SECTION,
                -> listOf(1, 3, 2)
                ElementSortField.ELECTRONEGATIVITY,
                ElementSortField.MOHs_HARDNESS,
                ElementSortField.FIRST_IONIZATION,
                -> listOf(3, 1, 2)
                else -> error("Unexpected field: $field")
            }
            assertEquals("$field ascending", expectedAscending, firstAscending.map { it.atomicNumber })
            assertEquals("$field repeat", firstAscending, secondAscending)

            val descending = sortElements(fieldElements, properties, extended, field, false)
            assertEquals("$field missing at end", 2, descending.last().atomicNumber)
            assertFalse("$field should retain finite values", descending.first().atomicNumber == 2)
        }

        val equalValues = listOf(
            element(3, "1.008", "0.98", symbol = "Li"),
            element(1, "1.008", "2.20", symbol = "H"),
        )
        assertEquals(
            listOf(1, 3),
            sortElements(
                equalValues,
                emptyMap(),
                emptyMap(),
                ElementSortField.ATOMIC_MASS,
                true,
            ).map { it.atomicNumber },
        )
    }

    private fun blankChlorine() = element(number = 17, mass = "", symbol = "Cl")

    private fun element(
        number: Int,
        mass: String,
        electronegativity: String = "",
        symbol: String = elementSymbol(number),
        density: String = "",
        meltingPoint: String = "",
        boilingPoint: String = "",
    ) = Element(
        atomicNumber = number,
        symbol = symbol,
        nameZh = "测试",
        nameEn = "Test",
        atomicMass = mass,
        category = ElementCategory.REACTIVE_NONMETAL,
        period = 1,
        group = 1,
        block = "s",
        electronConfiguration = "1s1",
        description = "",
        density = density,
        meltingPoint = meltingPoint,
        boilingPoint = boilingPoint,
        electronegativity = electronegativity,
    )

    private fun elementExtended(
        atomicNumber: Int,
        symbol: String,
        liquidDensity: String = "",
        brinellHardnessMpa: Double? = null,
        mohsHardness: Double? = null,
        neutronCrossSectionBarns: Double? = null,
    ) = ElementExtendedProperties(
        atomicNumber = atomicNumber,
        symbol = symbol,
        name = "Test",
        liquidDensity = liquidDensity,
        brinellHardnessMpa = brinellHardnessMpa,
        mohsHardness = mohsHardness,
        neutronCrossSectionBarns = neutronCrossSectionBarns,
    )

    private companion object {
        fun elementSymbol(number: Int): String = when (number) {
            1 -> "H"
            2 -> "He"
            3 -> "Li"
            6 -> "C"
            17 -> "Cl"
            26 -> "Fe"
            28 -> "Ni"
            else -> "X"
        }
    }
}

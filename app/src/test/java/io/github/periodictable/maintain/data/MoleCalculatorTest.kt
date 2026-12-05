package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoleCalculatorTest {
    @Test
    fun massToMolesAndParticles() {
        val result = MoleCalculator.molesFromMass(18.015, 18.015).getOrThrow()
        assertEquals(1.0, result.moles, 1e-8)
        assertEquals(MoleCalculator.AVOGADRO, result.particles, 1e15)
    }

    @Test
    fun dilutionCalculatesFinalVolume() {
        val result = MoleCalculator.dilution(
            initialMolarity = 2.0,
            initialVolumeLiters = 0.05,
            finalMolarity = 0.1,
        ).getOrThrow()
        assertEquals(1.0, result.finalVolumeLiters ?: 0.0, 1e-9)
        assertEquals(0.1, result.initialMoles, 1e-9)
    }

    @Test
    fun idealGasCanSolveMoles() {
        val result = MoleCalculator.idealGas(
            pressureKpa = 101.325,
            volumeLiters = 24.465,
            temperatureKelvin = 298.15,
        ).getOrThrow()
        assertEquals(1.0, result.moles, 0.001)
    }

    @Test
    fun invalidTemperatureIsRejected() {
        assertTrue(MoleCalculator.idealGas(
            pressureKpa = 100.0,
            volumeLiters = 1.0,
            temperatureKelvin = 0.0,
        ).isFailure)
    }

    @Test
    fun inputParsingAcceptsChineseAndAsciiDecimalCommas() {
        assertEquals(12.5, MoleCalculator.parseInput("12,5") ?: 0.0, 1e-12)
        assertEquals(12.5, MoleCalculator.parseInput(" 12，5 ") ?: 0.0, 1e-12)
        assertEquals(0.001, MoleCalculator.parseInput("1e-3") ?: 0.0, 1e-15)
        assertEquals(null, MoleCalculator.parseInput(""))
        assertNull(MoleCalculator.parseInput("abc"))
    }

    @Test
    fun invalidAndZeroInputsReturnActionableErrors() {
        val massFailure = MoleCalculator.massFromMoles(1.0, 0.0).exceptionOrNull()
        assertEquals("摩尔质量必须大于 0", massFailure?.message)

        val phFailure = MoleCalculator.phFromConcentration(0.0).exceptionOrNull()
        assertTrue(phFailure?.message?.contains("氢离子浓度") == true)
        assertTrue(MoleCalculator.phFromConcentration(1.0e-15).isFailure)

        val gasFailure = MoleCalculator.idealGas(
            pressureKpa = 0.0,
            volumeLiters = 1.0,
            temperatureKelvin = 298.15,
        ).exceptionOrNull()
        assertTrue(gasFailure?.message?.contains("压强必须大于 0") == true)

        assertTrue(MoleCalculator.dilution(
            initialMolarity = 0.0,
            initialVolumeLiters = 0.05,
            finalMolarity = 0.0,
        ).isFailure)
        assertTrue(MoleCalculator.dilution(
            initialMolarity = 2.0,
            initialVolumeLiters = 0.05,
            finalMolarity = 0.0,
            finalVolumeLiters = 0.0,
        ).isFailure)
    }

    @Test
    fun emptyAndIncompleteInputsDoNotThrow() {
        assertNull(MoleCalculator.parseInput(""))
        assertNull(MoleCalculator.parseInput("   "))
        assertTrue(MoleCalculator.dilution().isFailure)
        assertTrue(MoleCalculator.idealGas().isFailure)
    }

    @Test
    fun particlesAndMolesConvertBothWays() {
        val particles = MoleCalculator.particlesFromMoles(2.0).getOrThrow()
        assertEquals(2.0 * MoleCalculator.AVOGADRO, particles, 1e15)
        assertEquals(2.0, MoleCalculator.molesFromParticles(particles).getOrThrow(), 1e-12)
    }

    @Test
    fun phAndHydrogenIonConcentrationConvertBothWays() {
        val concentration = MoleCalculator.concentrationFromPh(3.0).getOrThrow()
        assertEquals(0.001, concentration, 1e-15)
        assertEquals(3.0, MoleCalculator.phFromConcentration(concentration).getOrThrow(), 1e-12)
    }

    @Test
    fun solutionSupportsMolesAndVolume() {
        val result = MoleCalculator.solution(moles = 0.5, volumeLiters = 2.0).getOrThrow()
        assertEquals(0.25, result.molarity ?: 0.0, 1e-12)
        assertEquals(2.0, result.volumeLiters ?: 0.0, 1e-12)
    }

    @Test
    fun solutionSupportsConcentrationAndVolume() {
        val result = MoleCalculator.solution(
            concentration = 0.1,
            volumeLiters = 0.25,
        ).getOrThrow()
        assertEquals(0.025, result.moles, 1e-12)
        assertEquals(0.1, result.molarity ?: 0.0, 1e-12)
    }

    @Test
    fun solutionAllowsZeroConcentrationWhenItIsNotADivisor() {
        val result = MoleCalculator.solution(
            concentration = 0.0,
            volumeLiters = 2.0,
        ).getOrThrow()
        assertEquals(0.0, result.moles, 1e-12)
        assertEquals(0.0, result.molarity ?: Double.NaN, 1e-12)

        assertTrue(
            MoleCalculator.solution(
                concentration = 0.0,
                moles = 1.0,
            ).isFailure,
        )
    }

    @Test
    fun solutionSupportsMassMolarMassAndVolume() {
        val result = MoleCalculator.solution(
            mass = 18.015,
            molarMass = 18.015,
            volumeLiters = 1.0,
        ).getOrThrow()
        assertEquals(1.0, result.moles, 1e-12)
        assertEquals(1.0, result.molarity ?: 0.0, 1e-12)
    }

    @Test
    fun solutionSupportsMassMolarMassAndConcentration() {
        val result = MoleCalculator.solution(
            mass = 18.015,
            molarMass = 18.015,
            concentration = 0.5,
        ).getOrThrow()
        assertEquals(1.0, result.moles, 1e-12)
        assertEquals(2.0, result.volumeLiters ?: 0.0, 1e-12)
    }

    @Test
    fun solutionRequiresEnoughIndependentInputs() {
        val failure = MoleCalculator.solution(moles = 1.0).exceptionOrNull()
        assertNotNull(failure)
        assertTrue(failure?.message?.contains("浓度") == true)
    }

    @Test
    fun dilutionSupportsEverySingleUnknown() {
        data class Inputs(val c1: Double?, val v1: Double?, val c2: Double?, val v2: Double?)

        val cases = listOf(
            Inputs(null, 0.05, 0.1, 1.0),
            Inputs(2.0, null, 0.1, 1.0),
            Inputs(2.0, 0.05, null, 1.0),
            Inputs(2.0, 0.05, 0.1, null),
        )
        cases.forEach { values ->
            val result = MoleCalculator.dilution(
                initialMolarity = values.c1,
                initialVolumeLiters = values.v1,
                finalMolarity = values.c2,
                finalVolumeLiters = values.v2,
            ).getOrThrow()
            assertEquals(2.0, result.initialMolarity ?: 0.0, 1e-9)
            assertEquals(0.05, result.initialVolumeLiters ?: 0.0, 1e-9)
            assertEquals(0.1, result.finalMolarity ?: 0.0, 1e-9)
            assertEquals(1.0, result.finalVolumeLiters ?: 0.0, 1e-9)
        }
    }

    @Test
    fun idealGasSupportsEverySingleUnknown() {
        val expectedP = 101.325
        val expectedV = 24.465
        val expectedN = 1.0
        val expectedT = 298.15

        val missingP = MoleCalculator.idealGas(
            volumeLiters = expectedV,
            temperatureKelvin = expectedT,
            moles = 1.0,
        ).getOrThrow()
        assertEquals(expectedP, missingP.pressureKpa, 0.01)

        val missingV = MoleCalculator.idealGas(
            pressureKpa = expectedP,
            temperatureKelvin = expectedT,
            moles = 1.0,
        ).getOrThrow()
        assertEquals(expectedV, missingV.volumeLiters, 0.001)

        val missingN = MoleCalculator.idealGas(
            pressureKpa = expectedP,
            volumeLiters = expectedV,
            temperatureKelvin = expectedT,
        ).getOrThrow()
        assertEquals(expectedN, missingN.moles, 0.001)

        val missingT = MoleCalculator.idealGas(
            pressureKpa = expectedP,
            volumeLiters = expectedV,
            moles = 1.0,
        ).getOrThrow()
        assertEquals(expectedT, missingT.temperatureKelvin, 0.1)
    }

    @Test
    fun dilutionAllowsZeroConcentrationWhenItIsNotADivisor() {
        val result = MoleCalculator.dilution(
            initialMolarity = 0.0,
            initialVolumeLiters = 0.5,
            finalVolumeLiters = 2.0,
        ).getOrThrow()
        assertEquals(0.0, result.initialMoles, 1e-12)
        assertEquals(0.0, result.finalMolarity ?: Double.NaN, 1e-12)
    }

    @Test
    fun ppmConvertsMilligramsPerGramToPartsPerMillion() {
        assertEquals(250.0, MoleCalculator.ppm(5.0, 20.0).getOrThrow(), 1e-12)
        assertEquals(1.0, MoleCalculator.ppm(1.0, 1000.0).getOrThrow(), 1e-12)
        assertTrue(MoleCalculator.ppm(1001.0, 1.0).isFailure)
    }

    @Test
    fun massPercentRejectsSoluteMassAboveSolutionMass() {
        assertTrue(MoleCalculator.massPercent(101.0, 100.0).isFailure)
        assertEquals(25.0, MoleCalculator.massPercent(25.0, 100.0).getOrThrow(), 1e-12)
    }

    @Test
    fun concentrationAndMassFractionConvertBothWays() {
        val molarity = MoleCalculator.molarityFromMassFraction(
            massFractionPercent = 0.9,
            densityGramsPerMilliliter = 1.0,
            molarMass = 18.015,
        ).getOrThrow()
        assertEquals(0.4996, molarity, 0.0001)

        val massFraction = MoleCalculator.massFractionFromMolarity(
            molarity = molarity,
            molarMass = 18.015,
            densityGramsPerMilliliter = 1.0,
        ).getOrThrow()
        assertEquals(0.9, massFraction, 1e-9)
    }

    @Test
    fun concentrationConversionRejectsInvalidDensityAndMassFraction() {
        assertTrue(
            MoleCalculator.molarityFromMassFraction(
                massFractionPercent = 20.0,
                densityGramsPerMilliliter = 0.0,
                molarMass = 58.44,
            ).isFailure,
        )
        assertTrue(
            MoleCalculator.molarityFromMassFraction(
                massFractionPercent = 101.0,
                densityGramsPerMilliliter = 1.0,
                molarMass = 58.44,
            ).isFailure,
        )
    }

    @Test
    fun verySmallAndVeryLargeValuesUseScientificNotation() {
        assertEquals("1.000e-14", MoleCalculator.significant(1.0e-14))
        assertEquals("1.234e+09", MoleCalculator.significant(1.234e9))
        assertEquals("0.001234", MoleCalculator.significant(0.001234))
        assertEquals("0", MoleCalculator.significant(0.0))
    }
}

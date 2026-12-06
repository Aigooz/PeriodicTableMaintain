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
        assertEquals(1500.0, MoleCalculator.parseInput("1,5e3") ?: 0.0, 1e-12)
        assertEquals(0.001, MoleCalculator.parseInput("0，001") ?: 0.0, 1e-15)
        assertEquals(0.001, MoleCalculator.parseInput("1e-3") ?: 0.0, 1e-15)
        assertEquals(null, MoleCalculator.parseInput(""))
        assertNull(MoleCalculator.parseInput("abc"))
    }

    @Test
    fun inputParsingRejectsNonFiniteAndAmbiguousGroupedValues() {
        assertNull(MoleCalculator.parseInput("1e309"))
        assertNull(MoleCalculator.parseInput("-1e309"))
        assertNull(MoleCalculator.parseInput("Infinity"))
        assertNull(MoleCalculator.parseInput("NaN"))
        assertNull(MoleCalculator.parseInput("1,000"))
        assertNull(MoleCalculator.parseInput("1，000"))
        assertNull(MoleCalculator.parseInput("1,2,3"))
        assertNull(MoleCalculator.parseInput("1.2,3"))
    }

    @Test
    fun allNumericCalculationEntryPointsRejectNonFiniteInputs() {
        val calls: List<Pair<String, (Double) -> Result<*>>> = listOf(
            "molesFromMass 质量" to { value -> MoleCalculator.molesFromMass(value, 1.0) },
            "molesFromMass 摩尔质量" to { value -> MoleCalculator.molesFromMass(1.0, value) },
            "massFromMoles 物质的量" to { value -> MoleCalculator.massFromMoles(value, 1.0) },
            "massFromMoles 摩尔质量" to { value -> MoleCalculator.massFromMoles(1.0, value) },
            "particlesFromMoles" to MoleCalculator::particlesFromMoles,
            "molesFromParticles" to MoleCalculator::molesFromParticles,
            "solution 质量" to { value -> MoleCalculator.solution(mass = value, molarMass = 1.0) },
            "solution 物质的量" to { value -> MoleCalculator.solution(moles = value, volumeLiters = 1.0) },
            "solution 摩尔质量" to { value -> MoleCalculator.solution(mass = 1.0, molarMass = value) },
            "solution 体积" to { value -> MoleCalculator.solution(moles = 1.0, volumeLiters = value) },
            "solution 浓度" to { value ->
                MoleCalculator.solution(concentration = value, volumeLiters = 1.0)
            },
            "solution 摩尔浓度" to { value ->
                MoleCalculator.solution(molarity = value, volumeLiters = 1.0)
            },
            "dilution 初始浓度" to { value ->
                MoleCalculator.dilution(
                    initialMolarity = value,
                    initialVolumeLiters = 1.0,
                    finalMolarity = 1.0,
                )
            },
            "dilution 初始体积" to { value ->
                MoleCalculator.dilution(
                    initialMolarity = 1.0,
                    initialVolumeLiters = value,
                    finalMolarity = 1.0,
                )
            },
            "dilution 目标浓度" to { value ->
                MoleCalculator.dilution(
                    initialMolarity = 1.0,
                    initialVolumeLiters = 1.0,
                    finalMolarity = value,
                )
            },
            "dilution 目标体积" to { value ->
                MoleCalculator.dilution(
                    initialMolarity = 1.0,
                    initialVolumeLiters = 1.0,
                    finalVolumeLiters = value,
                )
            },
            "idealGas 压强" to { value ->
                MoleCalculator.idealGas(
                    pressureKpa = value,
                    volumeLiters = 1.0,
                    temperatureKelvin = 1.0,
                )
            },
            "idealGas 体积" to { value ->
                MoleCalculator.idealGas(
                    pressureKpa = 1.0,
                    volumeLiters = value,
                    temperatureKelvin = 1.0,
                )
            },
            "idealGas 温度" to { value ->
                MoleCalculator.idealGas(
                    pressureKpa = 1.0,
                    volumeLiters = 1.0,
                    temperatureKelvin = value,
                )
            },
            "idealGas 物质的量" to { value ->
                MoleCalculator.idealGas(
                    pressureKpa = 1.0,
                    volumeLiters = 1.0,
                    temperatureKelvin = 1.0,
                    moles = value,
                )
            },
            "idealGasPressure" to { value ->
                MoleCalculator.idealGasPressure(1.0, 1.0, value)
            },
            "idealGasVolume" to { value ->
                MoleCalculator.idealGasVolume(1.0, 1.0, value)
            },
            "idealGasMoles" to { value ->
                MoleCalculator.idealGasMoles(1.0, 1.0, value)
            },
            "idealGasTemperature" to { value ->
                MoleCalculator.idealGasTemperature(1.0, 1.0, value)
            },
            "phFromConcentration" to MoleCalculator::phFromConcentration,
            "concentrationFromPh" to MoleCalculator::concentrationFromPh,
            "percentYield 实际产量" to { value -> MoleCalculator.percentYield(value, 1.0) },
            "percentYield 理论产量" to { value -> MoleCalculator.percentYield(1.0, value) },
            "limitingReagent 物质的量" to { value ->
                MoleCalculator.limitingReagent(listOf("A" to value), listOf(1.0))
            },
            "limitingReagent 化学计量数" to { value ->
                MoleCalculator.limitingReagent(listOf("A" to 1.0), listOf(value))
            },
            "limitingReagent 四参数 A 物质的量" to { value ->
                MoleCalculator.limitingReagent(value, 1.0, 1.0, 1.0)
            },
            "limitingReagent 四参数 A 系数" to { value ->
                MoleCalculator.limitingReagent(1.0, value, 1.0, 1.0)
            },
            "limitingReagent 四参数 B 物质的量" to { value ->
                MoleCalculator.limitingReagent(1.0, 1.0, value, 1.0)
            },
            "limitingReagent 四参数 B 系数" to { value ->
                MoleCalculator.limitingReagent(1.0, 1.0, 1.0, value)
            },
            "massPercent 溶质质量" to { value -> MoleCalculator.massPercent(value, 1.0) },
            "massPercent 溶液质量" to { value -> MoleCalculator.massPercent(1.0, value) },
            "ppm 溶质质量" to { value -> MoleCalculator.ppm(value, 1.0) },
            "ppm 溶液质量" to { value -> MoleCalculator.ppm(1.0, value) },
            "massFractionFromMolarity 浓度" to { value ->
                MoleCalculator.massFractionFromMolarity(value, 1.0, 1.0)
            },
            "massFractionFromMolarity 摩尔质量" to { value ->
                MoleCalculator.massFractionFromMolarity(1.0, value, 1.0)
            },
            "massFractionFromMolarity 密度" to { value ->
                MoleCalculator.massFractionFromMolarity(1.0, 1.0, value)
            },
            "molarityFromMassFraction 质量分数" to { value ->
                MoleCalculator.molarityFromMassFraction(value, 1.0, 1.0)
            },
            "molarityFromMassFraction 密度" to { value ->
                MoleCalculator.molarityFromMassFraction(1.0, value, 1.0)
            },
            "molarityFromMassFraction 摩尔质量" to { value ->
                MoleCalculator.molarityFromMassFraction(1.0, 1.0, value)
            },
        )
        val nonFiniteValues = listOf(
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
        )

        nonFiniteValues.forEach { nonFinite ->
            calls.forEach { (label, call) ->
                val result = call(nonFinite)
                assertTrue("$label 应拒绝 $nonFinite", result.isFailure)
                assertTrue(
                    "$label 应报告非有限数值，实际为 ${result.exceptionOrNull()?.message}",
                    result.exceptionOrNull()?.message.orEmpty().contains("有限数值"),
                )
            }
        }
    }

    @Test
    fun verySmallAndVeryLargeFiniteValuesRemainUsable() {
        val parsedMaximum = MoleCalculator.parseInput(Double.MAX_VALUE.toString())
        val parsedMinimum = MoleCalculator.parseInput(Double.MIN_VALUE.toString())

        assertEquals(Double.MAX_VALUE, parsedMaximum ?: 0.0, 0.0)
        assertEquals(Double.MIN_VALUE, parsedMinimum ?: 0.0, 0.0)
        assertEquals(1.0e308, MoleCalculator.parseInput("1e308") ?: 0.0, 0.0)
        assertEquals(
            1.0,
            MoleCalculator.molesFromMass(1.0e300, 1.0e300).getOrThrow().moles,
            1e-12,
        )
        assertEquals(
            1.0,
            MoleCalculator.massFromMoles(1.0e-12, 1.0e12).getOrThrow().mass,
            1e-12,
        )
    }

    @Test
    fun finiteInputsThatOverflowDerivedResultsReturnFailure() {
        val failures = listOf(
            MoleCalculator.particlesFromMoles(Double.MAX_VALUE),
            MoleCalculator.molesFromMass(Double.MAX_VALUE, Double.MIN_VALUE),
            MoleCalculator.massFromMoles(Double.MAX_VALUE, Double.MAX_VALUE),
            MoleCalculator.percentYield(Double.MAX_VALUE, Double.MIN_VALUE),
            MoleCalculator.molarityFromMassFraction(
                massFractionPercent = 100.0,
                densityGramsPerMilliliter = Double.MAX_VALUE,
                molarMass = Double.MIN_VALUE,
            ),
        )

        failures.forEach { result ->
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("有限数值"))
        }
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
    fun solutionRejectsContradictoryConcentrationMolesAndVolume() {
        val failure = MoleCalculator.solution(
            concentration = 1.0,
            moles = 2.0,
            volumeLiters = 1.0,
        ).exceptionOrNull()

        assertNotNull(failure)
        assertTrue(failure?.message?.contains("已知量相互矛盾") == true)
        assertTrue(failure?.message?.contains("浓度×体积") == true)
        assertTrue(failure?.message?.contains("请删除或修正") == true)
    }

    @Test
    fun solutionRejectsContradictionBetweenMassAndConcentrationVolume() {
        val failure = MoleCalculator.solution(
            mass = 36.03,
            molarMass = 18.015,
            concentration = 1.0,
            volumeLiters = 1.0,
        ).exceptionOrNull()

        assertNotNull(failure)
        assertTrue(failure?.message?.contains("已知量相互矛盾") == true)
        assertTrue(failure?.message?.contains("质量÷摩尔质量") == true)
    }

    @Test
    fun solutionAcceptsSmallDifferencesFromRoundedExerciseValues() {
        val result = MoleCalculator.solution(
            mass = 18.0,
            molarMass = 18.015,
            concentration = 1.0,
            volumeLiters = 1.0,
        ).getOrThrow()

        assertEquals(1.0, result.volumeLiters ?: 0.0, 1e-12)
        assertEquals(1.0, result.molarity ?: 0.0, 1e-12)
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
    fun dilutionRejectsOverdeterminedContradictoryOrRedundantInputs() {
        val contradictory = MoleCalculator.dilution(
            initialMolarity = 2.0,
            initialVolumeLiters = 0.05,
            finalMolarity = 0.2,
            finalVolumeLiters = 1.0,
        ).exceptionOrNull()
        val redundant = MoleCalculator.dilution(
            initialMolarity = 2.0,
            initialVolumeLiters = 0.05,
            finalMolarity = 0.1,
            finalVolumeLiters = 1.0,
        ).exceptionOrNull()

        assertTrue(contradictory?.message?.contains("已知量相互矛盾") == true)
        assertTrue(redundant?.message?.contains("过定") == true)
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
    fun limitingReagentUsesTheSmallestStoichiometricRatio() {
        val result = MoleCalculator.limitingReagent(
            amounts = listOf("H2" to 3.0, "O2" to 2.0),
            stoichiometricCoefficients = listOf(2.0, 1.0),
        ).getOrThrow()

        assertEquals("H2", result.limitingReagent)
        assertEquals(1.5, result.extent, 1e-12)
        assertEquals(1.5, result.ratios.getValue("H2"), 1e-12)
        assertEquals(2.0, result.ratios.getValue("O2"), 1e-12)
    }

    @Test
    fun percentYieldReportsMeasuredYieldWithoutHidingOverHundredResults() {
        assertEquals(80.0, MoleCalculator.percentYield(8.0, 10.0).getOrThrow(), 1e-12)
        assertEquals(110.0, MoleCalculator.percentYield(11.0, 10.0).getOrThrow(), 1e-12)
    }

    @Test
    fun verySmallAndVeryLargeValuesUseScientificNotation() {
        assertEquals("1.000e-14", MoleCalculator.significant(1.0e-14))
        assertEquals("1.234e+09", MoleCalculator.significant(1.234e9))
        assertEquals("0.001234", MoleCalculator.significant(0.001234))
        assertEquals("0", MoleCalculator.significant(0.0))
    }
}

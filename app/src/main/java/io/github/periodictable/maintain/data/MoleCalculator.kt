package io.github.periodictable.maintain.data

import kotlin.math.abs
import kotlin.math.pow

/**
 * A compact mole calculator for the relationships most often needed in
 * general-chemistry exercises. All inputs use SI-compatible base units.
 */
object MoleCalculator {
    const val AVOGADRO = 6.02214076e23
    const val GAS_CONSTANT = 8.314462618

    fun parseInput(value: String): Double? = value
        .trim()
        .replace('，', '.')
        .replace(',', '.')
        .toDoubleOrNull()

    fun molesFromMass(massGrams: Double, molarMass: Double): Result<MoleAmountResult> = runCatching {
        require(massGrams >= 0.0) { "质量不能为负数" }
        require(molarMass > 0.0) { "摩尔质量必须大于 0" }
        val moles = massGrams / molarMass
        MoleAmountResult(
            moles = moles,
            particles = moles * AVOGADRO,
            mass = massGrams,
            molarMass = molarMass,
        )
    }

    fun massFromMoles(moles: Double, molarMass: Double): Result<MoleAmountResult> = runCatching {
        require(moles >= 0.0) { "物质的量不能为负数" }
        require(molarMass > 0.0) { "摩尔质量必须大于 0" }
        MoleAmountResult(
            moles = moles,
            particles = moles * AVOGADRO,
            mass = moles * molarMass,
            molarMass = molarMass,
        )
    }

    fun particlesFromMoles(moles: Double): Result<Double> = runCatching {
        require(moles >= 0.0) { "物质的量不能为负数" }
        moles * AVOGADRO
    }

    fun molesFromParticles(particles: Double): Result<Double> = runCatching {
        require(particles >= 0.0) { "粒子数不能为负数" }
        particles / AVOGADRO
    }

    fun solution(
        concentration: Double? = null,
        mass: Double? = null,
        moles: Double? = null,
        molarMass: Double? = null,
        volumeLiters: Double? = null,
        molarity: Double? = null,
    ): Result<SolutionResult> = runCatching {
        if (molarity != null && concentration != null) {
            throw IllegalArgumentException("物质的量浓度参数重复")
        }
        require(volumeLiters == null || volumeLiters > 0.0) { "溶液体积必须大于 0" }
        require(molarity == null || molarity >= 0.0) { "摩尔浓度不能为负数" }
        require(concentration == null || concentration >= 0.0) { "物质的量浓度不能为负数" }
        require(mass == null || mass >= 0.0) { "质量不能为负数" }
        require(molarMass == null || molarMass > 0.0) { "摩尔质量必须大于 0" }
        require(moles == null || moles >= 0.0) { "物质的量不能为负数" }
        var knownConcentration = concentration ?: molarity
        var knownVolume = volumeLiters
        var amount = moles
        require(mass == null || molarMass != null) { "由质量求物质的量时需要同时填写摩尔质量" }
        if (amount == null && mass != null && molarMass != null) {
            amount = mass / molarMass
        }
        if (knownConcentration == null && knownVolume == null) {
            throw IllegalArgumentException("请提供质量与摩尔质量，或浓度、物质的量、体积中的两个已知量")
        }
        if (amount == null && knownConcentration != null && knownVolume != null) {
            amount = knownConcentration * knownVolume
        }
        if (knownConcentration == null && knownVolume != null && amount != null) {
            require(knownVolume > 0.0) { "体积必须大于 0" }
            knownConcentration = amount / knownVolume
        }
        if (knownVolume == null && knownConcentration != null && amount != null) {
            require(knownConcentration > 0.0) { "物质的量浓度必须大于 0" }
            knownVolume = amount / knownConcentration
        }
        require(knownVolume == null || knownVolume > 0.0) { "溶液体积必须大于 0" }
        require(knownConcentration == null || knownConcentration >= 0.0) {
            "物质的量浓度不能为负数"
        }
        val finalAmount = amount
            ?: throw IllegalArgumentException("请提供质量与摩尔质量，或浓度、物质的量、体积中的两个已知量")
        require(finalAmount >= 0.0) { "物质的量不能为负数" }
        SolutionResult(
            moles = finalAmount,
            mass = mass ?: molarMass?.times(finalAmount),
            volumeLiters = knownVolume,
            molarity = knownConcentration,
            solventMassKg = null,
        )
    }

    fun solutionFromConcentrationAndVolume(
        concentration: Double,
        volumeLiters: Double,
    ): Result<SolutionResult> = solution(
        concentration = concentration,
        volumeLiters = volumeLiters,
    )

    fun dilution(
        initialMolarity: Double? = null,
        initialVolumeLiters: Double? = null,
        finalMolarity: Double? = null,
        finalVolumeLiters: Double? = null,
    ): Result<DilutionResult> = runCatching {
        val values = listOf(initialMolarity, initialVolumeLiters, finalMolarity, finalVolumeLiters)
        require(values.count { it != null } == 3) {
            "请填写三个已知量，并只留空一个未知量"
        }
        require(initialMolarity == null || initialMolarity >= 0.0) { "初始浓度不能为负数" }
        require(initialVolumeLiters == null || initialVolumeLiters > 0.0) { "初始体积必须大于 0" }
        require(finalMolarity == null || finalMolarity >= 0.0) { "目标浓度不能为负数" }
        require(finalVolumeLiters == null || finalVolumeLiters > 0.0) { "目标体积必须大于 0" }
        val initialMoles = when {
            initialMolarity != null && initialVolumeLiters != null ->
                initialMolarity * initialVolumeLiters
            finalMolarity != null && finalVolumeLiters != null ->
                finalMolarity * finalVolumeLiters
            else -> throw IllegalArgumentException("至少需要一对完整的浓度与体积")
        }
        val resolvedInitialMolarity = initialMolarity ?: run {
            val volume = initialVolumeLiters ?: throw IllegalArgumentException("缺少初始体积")
            require(volume > 0.0) { "初始体积必须大于 0" }
            initialMoles / volume
        }
        val resolvedInitialVolume = initialVolumeLiters ?: run {
            val concentration = initialMolarity ?: throw IllegalArgumentException("缺少初始浓度")
            require(concentration > 0.0) { "初始浓度必须大于 0" }
            initialMoles / concentration
        }
        val resolvedFinalMolarity = finalMolarity ?: run {
            val volume = finalVolumeLiters ?: throw IllegalArgumentException("缺少目标体积")
            require(volume > 0.0) { "目标体积必须大于 0" }
            initialMoles / volume
        }
        val resolvedFinalVolume = finalVolumeLiters ?: run {
            val concentration = finalMolarity ?: throw IllegalArgumentException("缺少目标浓度")
            require(concentration > 0.0) { "目标浓度必须大于 0" }
            initialMoles / concentration
        }
        require(resolvedInitialMolarity >= 0.0) { "初始浓度不能为负数" }
        require(resolvedInitialVolume > 0.0) { "初始体积必须大于 0" }
        require(resolvedFinalMolarity >= 0.0) { "目标浓度不能为负数" }
        require(resolvedFinalVolume > 0.0) { "目标体积必须大于 0" }
        DilutionResult(
            initialMoles = initialMoles,
            initialMolarity = resolvedInitialMolarity,
            initialVolumeLiters = resolvedInitialVolume,
            finalMolarity = resolvedFinalMolarity,
            finalVolumeLiters = resolvedFinalVolume,
        )
    }

    fun idealGas(
        pressureKpa: Double? = null,
        volumeLiters: Double? = null,
        temperatureKelvin: Double? = null,
        moles: Double? = null,
    ): Result<IdealGasResult> = runCatching {
        val values = listOf(pressureKpa, volumeLiters, temperatureKelvin, moles)
        require(values.count { it != null } >= 3) { "理想气体计算至少需要三个已知量" }
        val missingCount = values.count { it == null }
        require(missingCount == 1) { "请只留一个未知量" }
        if (moles == null) require(pressureKpa != null && pressureKpa > 0.0) {
            "由 p、V、T 求 n 时，压强必须大于 0"
        }
        if (moles == null) require(volumeLiters != null && volumeLiters > 0.0) {
            "由 p、V、T 求 n 时，体积必须大于 0"
        }
        if (volumeLiters == null) require(pressureKpa != null && pressureKpa > 0.0) {
            "由 p、T、n 求 V 时，压强必须大于 0"
        }
        if (pressureKpa == null) require(volumeLiters != null && volumeLiters > 0.0) {
            "由 V、T、n 求 p 时，体积必须大于 0"
        }
        if (temperatureKelvin == null) require(moles != null && moles > 0.0) {
            "由 p、V、n 求 T 时，物质的量必须大于 0"
        }
        require(temperatureKelvin == null || temperatureKelvin > 0.0) {
            "温度必须使用开尔文且大于 0"
        }
        require(pressureKpa == null || pressureKpa > 0.0) { "压强必须大于 0" }
        require(volumeLiters == null || volumeLiters > 0.0) { "体积必须大于 0" }
        require(moles == null || moles > 0.0) { "物质的量必须大于 0" }
        val pressurePa = pressureKpa?.times(1000.0)
        val resolvedMoles = moles ?: run {
            val p = pressurePa ?: throw IllegalArgumentException("缺少压力")
            val v = volumeLiters?.div(1000.0) ?: throw IllegalArgumentException("缺少体积")
            val t = temperatureKelvin ?: throw IllegalArgumentException("缺少温度")
            p * v / (GAS_CONSTANT * t)
        }
        val resolvedPressureKpa = pressureKpa ?: run {
            val v = volumeLiters ?: throw IllegalArgumentException("缺少体积")
            val t = temperatureKelvin ?: throw IllegalArgumentException("缺少温度")
            resolvedMoles * GAS_CONSTANT * t / (v / 1000.0) / 1000.0
        }
        val resolvedVolumeLiters = volumeLiters ?: run {
            val p = pressurePa ?: throw IllegalArgumentException("缺少压力")
            val t = temperatureKelvin ?: throw IllegalArgumentException("缺少温度")
            resolvedMoles * GAS_CONSTANT * t / p * 1000.0
        }
        val resolvedTemperature = temperatureKelvin ?: run {
            val p = pressurePa ?: throw IllegalArgumentException("缺少压力")
            val v = volumeLiters?.div(1000.0) ?: throw IllegalArgumentException("缺少体积")
            require(resolvedMoles > 0.0) { "物质的量必须大于 0，不能由零反推温度" }
            p * v / (resolvedMoles * GAS_CONSTANT)
        }
        IdealGasResult(
            pressureKpa = resolvedPressureKpa,
            volumeLiters = resolvedVolumeLiters,
            temperatureKelvin = resolvedTemperature,
            moles = resolvedMoles,
        )
    }

    fun idealGasPressure(
        volumeLiters: Double,
        temperatureKelvin: Double,
        moles: Double,
    ): Result<IdealGasResult> = idealGas(
        volumeLiters = volumeLiters,
        temperatureKelvin = temperatureKelvin,
        moles = moles,
    )

    fun idealGasVolume(
        pressureKpa: Double,
        temperatureKelvin: Double,
        moles: Double,
    ): Result<IdealGasResult> = idealGas(
        pressureKpa = pressureKpa,
        temperatureKelvin = temperatureKelvin,
        moles = moles,
    )

    fun idealGasMoles(
        pressureKpa: Double,
        volumeLiters: Double,
        temperatureKelvin: Double,
    ): Result<IdealGasResult> = idealGas(
        pressureKpa = pressureKpa,
        volumeLiters = volumeLiters,
        temperatureKelvin = temperatureKelvin,
    )

    fun idealGasTemperature(
        pressureKpa: Double,
        volumeLiters: Double,
        moles: Double,
    ): Result<IdealGasResult> = idealGas(
        pressureKpa = pressureKpa,
        volumeLiters = volumeLiters,
        moles = moles,
    )

    fun phFromConcentration(concentration: Double): Result<Double> = runCatching {
        require(concentration in 1.0e-14..1.0e7) {
            "水溶液氢离子浓度应在 1.0×10⁻¹⁴–1.0×10⁷ mol/L 范围内"
        }
        -kotlin.math.log10(concentration)
    }

    fun concentrationFromPh(ph: Double): Result<Double> = runCatching {
        require(ph in -7.0..14.0) {
            "pH 应在 -7–14 范围内；水溶液常用范围通常为 0–14"
        }
        10.0.pow(-ph)
    }

    fun percentYield(actual: Double, theoretical: Double): Result<Double> = runCatching {
        require(theoretical > 0.0) { "理论产量必须大于 0" }
        require(actual >= 0.0) { "实际产量不能为负数" }
        actual / theoretical * 100.0
    }

    fun limitingReagent(
        amounts: List<Pair<String, Double>>,
        stoichiometricCoefficients: List<Double>,
    ): Result<LimitingReagentResult> = runCatching {
        require(amounts.size == stoichiometricCoefficients.size && amounts.isNotEmpty()) {
            "反应物数量与化学计量数必须一一对应"
        }
        require(stoichiometricCoefficients.all { it > 0.0 }) { "化学计量数必须大于 0" }
        val ratios = amounts.mapIndexed { index, (name, amount) ->
            require(amount >= 0.0) { "$name 的量不能为负数" }
            name to amount / stoichiometricCoefficients[index]
        }
        val limiting = ratios.minBy { it.second }
        LimitingReagentResult(
            limitingReagent = limiting.first,
            extent = limiting.second,
            ratios = ratios.toMap(),
        )
    }

    fun limitingReagent(
        molesA: Double,
        coefficientA: Double,
        molesB: Double,
        coefficientB: Double,
    ): Result<LimitingReagentResult> = limitingReagent(
        amounts = listOf("A" to molesA, "B" to molesB),
        stoichiometricCoefficients = listOf(coefficientA, coefficientB),
    )

    fun massPercent(soluteGrams: Double, solutionGrams: Double): Result<Double> = runCatching {
        require(solutionGrams > 0.0) { "溶液总质量必须大于 0" }
        require(soluteGrams >= 0.0) { "溶质质量不能为负数" }
        require(soluteGrams <= solutionGrams) { "溶质质量不能大于溶液总质量" }
        soluteGrams / solutionGrams * 100.0
    }

    fun ppm(massMilligrams: Double, solutionGrams: Double): Result<Double> = runCatching {
        require(solutionGrams > 0.0) { "溶液质量必须大于 0" }
        require(massMilligrams >= 0.0) { "溶质质量不能为负数" }
        require(massMilligrams <= solutionGrams * 1000.0) {
            "溶质质量不能大于溶液总质量（1 g = 1000 mg）"
        }
        massMilligrams / solutionGrams * 1000.0
    }

    fun massFractionFromMolarity(
        molarity: Double,
        molarMass: Double,
        densityGramsPerMilliliter: Double,
    ): Result<Double> = runCatching {
        require(molarity >= 0.0) { "物质的量浓度不能为负数" }
        require(molarMass > 0.0) { "摩尔质量必须大于 0" }
        require(densityGramsPerMilliliter > 0.0) { "溶液密度必须大于 0" }
        molarity * molarMass / (densityGramsPerMilliliter * 10.0)
    }

    fun molarityFromMassFraction(
        massFractionPercent: Double,
        densityGramsPerMilliliter: Double,
        molarMass: Double,
    ): Result<Double> = runCatching {
        require(massFractionPercent in 0.0..100.0) { "质量分数应在 0–100% 范围内" }
        require(densityGramsPerMilliliter > 0.0) { "溶液密度必须大于 0" }
        require(molarMass > 0.0) { "摩尔质量必须大于 0" }
        densityGramsPerMilliliter * 10.0 * massFractionPercent / molarMass
    }

    fun significant(value: Double, digits: Int = 4): String {
        if (!value.isFinite()) return "—"
        if (value == 0.0) return "0"
        val absolute = abs(value)
        val exponent = kotlin.math.floor(kotlin.math.log10(absolute)).toInt()
        if (exponent <= -5 || exponent >= 7) {
            val scientificDigits = digits.coerceIn(1, 12) - 1
            return "%.${scientificDigits}e".format(java.util.Locale.ROOT, value)
        }
        val magnitude = exponent
        val decimals = (digits - magnitude - 1).coerceIn(0, 12)
        return "%.${decimals}f".format(java.util.Locale.ROOT, value)
    }
}

data class MoleAmountResult(
    val moles: Double,
    val particles: Double,
    val mass: Double,
    val molarMass: Double,
)

data class SolutionResult(
    val moles: Double,
    val mass: Double?,
    val volumeLiters: Double?,
    val molarity: Double?,
    val solventMassKg: Double?,
)

data class DilutionResult(
    val initialMoles: Double,
    val initialMolarity: Double? = null,
    val initialVolumeLiters: Double? = null,
    val finalMolarity: Double? = null,
    val finalVolumeLiters: Double? = null,
)

data class IdealGasResult(
    val pressureKpa: Double,
    val volumeLiters: Double,
    val temperatureKelvin: Double,
    val moles: Double,
)

data class LimitingReagentResult(
    val limitingReagent: String,
    val extent: Double,
    val ratios: Map<String, Double>,
)

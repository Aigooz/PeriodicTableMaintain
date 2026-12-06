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

    fun parseInput(value: String): Double? {
        val trimmed = value.trim()
        if (trimmed.isEmpty() || AMBIGUOUS_GROUPED_NUMBER.matches(trimmed)) return null

        val commaIndex = trimmed.indexOfFirst { it == ',' || it == '，' }
        val normalized = if (commaIndex >= 0) {
            if (trimmed.count { it == ',' || it == '，' } != 1 ||
                trimmed.contains('.') || trimmed.contains('．')
            ) {
                return null
            }
            val left = trimmed.substring(0, commaIndex).trim()
            val right = trimmed.substring(commaIndex + 1).trim()
            if (left.isEmpty() || right.isEmpty() ||
                left.any(Char::isWhitespace) || right.any(Char::isWhitespace)
            ) {
                return null
            }
            "$left.$right"
        } else {
            trimmed.replace('．', '.')
        }

        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun molesFromMass(massGrams: Double, molarMass: Double): Result<MoleAmountResult> = runCatching {
        requireFinite("质量", massGrams)
        requireFinite("摩尔质量", molarMass)
        require(massGrams >= 0.0) { "质量不能为负数" }
        require(molarMass > 0.0) { "摩尔质量必须大于 0" }
        val moles = massGrams / molarMass
        val particles = moles * AVOGADRO
        requireFinite("物质的量计算结果", moles)
        requireFinite("粒子数计算结果", particles)
        MoleAmountResult(
            moles = moles,
            particles = particles,
            mass = massGrams,
            molarMass = molarMass,
        )
    }

    fun massFromMoles(moles: Double, molarMass: Double): Result<MoleAmountResult> = runCatching {
        requireFinite("物质的量", moles)
        requireFinite("摩尔质量", molarMass)
        require(moles >= 0.0) { "物质的量不能为负数" }
        require(molarMass > 0.0) { "摩尔质量必须大于 0" }
        val mass = moles * molarMass
        val particles = moles * AVOGADRO
        requireFinite("质量计算结果", mass)
        requireFinite("粒子数计算结果", particles)
        MoleAmountResult(
            moles = moles,
            particles = particles,
            mass = mass,
            molarMass = molarMass,
        )
    }

    fun particlesFromMoles(moles: Double): Result<Double> = runCatching {
        requireFinite("物质的量", moles)
        require(moles >= 0.0) { "物质的量不能为负数" }
        val particles = moles * AVOGADRO
        requireFinite("粒子数计算结果", particles)
        particles
    }

    fun molesFromParticles(particles: Double): Result<Double> = runCatching {
        requireFinite("粒子数", particles)
        require(particles >= 0.0) { "粒子数不能为负数" }
        val moles = particles / AVOGADRO
        requireFinite("物质的量计算结果", moles)
        moles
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
        requireFinite("溶液体积", volumeLiters)
        requireFinite("摩尔浓度", molarity)
        requireFinite("物质的量浓度", concentration)
        requireFinite("质量", mass)
        requireFinite("摩尔质量", molarMass)
        requireFinite("物质的量", moles)
        require(volumeLiters == null || volumeLiters > 0.0) { "溶液体积必须大于 0" }
        require(molarity == null || molarity >= 0.0) { "摩尔浓度不能为负数" }
        require(concentration == null || concentration >= 0.0) { "物质的量浓度不能为负数" }
        require(mass == null || mass >= 0.0) { "质量不能为负数" }
        require(molarMass == null || molarMass > 0.0) { "摩尔质量必须大于 0" }
        require(moles == null || moles >= 0.0) { "物质的量不能为负数" }
        require(mass == null || molarMass != null) { "由质量求物质的量时需要同时填写摩尔质量" }
        val knownConcentration = concentration ?: molarity
        val amountSources = buildList {
            moles?.let { add("物质的量 n" to it) }
            if (mass != null && molarMass != null) {
                add("质量÷摩尔质量 m/M" to mass / molarMass)
            }
            if (knownConcentration != null && volumeLiters != null) {
                add("浓度×体积 cV" to knownConcentration * volumeLiters)
            }
        }
        amountSources.forEach { (label, amount) ->
            requireFinite("$label 计算结果", amount)
        }
        require(amountSources.isNotEmpty()) {
            "请提供质量与摩尔质量，或浓度、物质的量、体积中的两个已知量"
        }
        requireConsistentAmounts(amountSources)

        var resolvedVolume = volumeLiters
        var resolvedConcentration = knownConcentration
        val amount = amountSources.first().second
        if (resolvedConcentration == null) {
            val volume = resolvedVolume
                ?: throw IllegalArgumentException("请提供质量与摩尔质量，或浓度、物质的量、体积中的两个已知量")
            require(volume > 0.0) { "体积必须大于 0" }
            resolvedConcentration = amount / volume
            requireFinite("物质的量浓度计算结果", resolvedConcentration)
        }
        if (resolvedVolume == null) {
            val concentrationValue = resolvedConcentration
                ?: throw IllegalArgumentException("缺少可计算溶液体积的浓度")
            require(concentrationValue > 0.0) { "物质的量浓度必须大于 0" }
            resolvedVolume = amount / concentrationValue
            requireFinite("溶液体积计算结果", resolvedVolume)
        }
        require(resolvedVolume > 0.0) { "溶液体积必须大于 0" }
        require(resolvedConcentration >= 0.0) {
            "物质的量浓度不能为负数"
        }
        val resolvedMass = mass ?: molarMass?.times(amount)
        resolvedMass?.let { requireFinite("质量计算结果", it) }
        SolutionResult(
            moles = amount,
            mass = resolvedMass,
            volumeLiters = resolvedVolume,
            molarity = resolvedConcentration,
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
        requireFinite("初始浓度", initialMolarity)
        requireFinite("初始体积", initialVolumeLiters)
        requireFinite("目标浓度", finalMolarity)
        requireFinite("目标体积", finalVolumeLiters)
        if (values.all { it != null }) {
            val initialProduct = initialMolarity!! * initialVolumeLiters!!
            val finalProduct = finalMolarity!! * finalVolumeLiters!!
            requireFinite("初始浓度×体积计算结果", initialProduct)
            requireFinite("目标浓度×体积计算结果", finalProduct)
            requireValuesConsistent(
                "初始浓度×体积 C₁V₁" to initialProduct,
                "目标浓度×体积 C₂V₂" to finalProduct,
            )
            throw IllegalArgumentException(
                "稀释条件已过定；请只保留三个已知量并留空一个未知量",
            )
        }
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
        requireFinite("初始物质的量计算结果", initialMoles)
        val resolvedInitialMolarity = initialMolarity ?: run {
            val volume = initialVolumeLiters ?: throw IllegalArgumentException("缺少初始体积")
            require(volume > 0.0) { "初始体积必须大于 0" }
            (initialMoles / volume).also {
                requireFinite("初始浓度计算结果", it)
            }
        }
        val resolvedInitialVolume = initialVolumeLiters ?: run {
            val concentration = initialMolarity ?: throw IllegalArgumentException("缺少初始浓度")
            require(concentration > 0.0) { "初始浓度必须大于 0" }
            (initialMoles / concentration).also {
                requireFinite("初始体积计算结果", it)
            }
        }
        val resolvedFinalMolarity = finalMolarity ?: run {
            val volume = finalVolumeLiters ?: throw IllegalArgumentException("缺少目标体积")
            require(volume > 0.0) { "目标体积必须大于 0" }
            (initialMoles / volume).also {
                requireFinite("目标浓度计算结果", it)
            }
        }
        val resolvedFinalVolume = finalVolumeLiters ?: run {
            val concentration = finalMolarity ?: throw IllegalArgumentException("缺少目标浓度")
            require(concentration > 0.0) { "目标浓度必须大于 0" }
            (initialMoles / concentration).also {
                requireFinite("目标体积计算结果", it)
            }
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
        requireFinite("压强", pressureKpa)
        requireFinite("体积", volumeLiters)
        requireFinite("温度", temperatureKelvin)
        requireFinite("物质的量", moles)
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
        pressurePa?.let { requireFinite("压强换算结果", it) }
        val resolvedMoles = moles ?: run {
            val p = pressurePa ?: throw IllegalArgumentException("缺少压力")
            val v = volumeLiters?.div(1000.0) ?: throw IllegalArgumentException("缺少体积")
            val t = temperatureKelvin ?: throw IllegalArgumentException("缺少温度")
            (p * v / (GAS_CONSTANT * t)).also {
                requireFinite("物质的量计算结果", it)
            }
        }
        val resolvedPressureKpa = pressureKpa ?: run {
            val v = volumeLiters ?: throw IllegalArgumentException("缺少体积")
            val t = temperatureKelvin ?: throw IllegalArgumentException("缺少温度")
            (resolvedMoles * GAS_CONSTANT * t / (v / 1000.0) / 1000.0).also {
                requireFinite("压强计算结果", it)
            }
        }
        val resolvedVolumeLiters = volumeLiters ?: run {
            val p = pressurePa ?: throw IllegalArgumentException("缺少压力")
            val t = temperatureKelvin ?: throw IllegalArgumentException("缺少温度")
            (resolvedMoles * GAS_CONSTANT * t / p * 1000.0).also {
                requireFinite("体积计算结果", it)
            }
        }
        val resolvedTemperature = temperatureKelvin ?: run {
            val p = pressurePa ?: throw IllegalArgumentException("缺少压力")
            val v = volumeLiters?.div(1000.0) ?: throw IllegalArgumentException("缺少体积")
            require(resolvedMoles > 0.0) { "物质的量必须大于 0，不能由零反推温度" }
            (p * v / (resolvedMoles * GAS_CONSTANT)).also {
                requireFinite("温度计算结果", it)
            }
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
        requireFinite("氢离子浓度", concentration)
        require(concentration in 1.0e-14..1.0e7) {
            "水溶液氢离子浓度应在 1.0×10⁻¹⁴–1.0×10⁷ mol/L 范围内"
        }
        (-kotlin.math.log10(concentration)).also {
            requireFinite("pH 计算结果", it)
        }
    }

    fun concentrationFromPh(ph: Double): Result<Double> = runCatching {
        requireFinite("pH", ph)
        require(ph in -7.0..14.0) {
            "pH 应在 -7–14 范围内；水溶液常用范围通常为 0–14"
        }
        (10.0.pow(-ph)).also {
            requireFinite("氢离子浓度计算结果", it)
        }
    }

    fun percentYield(actual: Double, theoretical: Double): Result<Double> = runCatching {
        requireFinite("实际产量", actual)
        requireFinite("理论产量", theoretical)
        require(theoretical > 0.0) { "理论产量必须大于 0" }
        require(actual >= 0.0) { "实际产量不能为负数" }
        (actual / theoretical * 100.0).also {
            requireFinite("产率计算结果", it)
        }
    }

    fun limitingReagent(
        amounts: List<Pair<String, Double>>,
        stoichiometricCoefficients: List<Double>,
    ): Result<LimitingReagentResult> = runCatching {
        require(amounts.size == stoichiometricCoefficients.size && amounts.isNotEmpty()) {
            "反应物数量与化学计量数必须一一对应"
        }
        stoichiometricCoefficients.forEachIndexed { index, coefficient ->
            requireFinite("第 ${index + 1} 个化学计量数", coefficient)
        }
        amounts.forEachIndexed { _, (name, amount) ->
            requireFinite("$name 的量", amount)
        }
        require(stoichiometricCoefficients.all { it > 0.0 }) { "化学计量数必须大于 0" }
        val ratios = amounts.mapIndexed { index, (name, amount) ->
            require(amount >= 0.0) { "$name 的量不能为负数" }
            val ratio = amount / stoichiometricCoefficients[index]
            requireFinite("$name 的化学计量比计算结果", ratio)
            name to ratio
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
        requireFinite("溶质质量", soluteGrams)
        requireFinite("溶液总质量", solutionGrams)
        require(solutionGrams > 0.0) { "溶液总质量必须大于 0" }
        require(soluteGrams >= 0.0) { "溶质质量不能为负数" }
        require(soluteGrams <= solutionGrams) { "溶质质量不能大于溶液总质量" }
        (soluteGrams / solutionGrams * 100.0).also {
            requireFinite("质量分数计算结果", it)
        }
    }

    fun ppm(massMilligrams: Double, solutionGrams: Double): Result<Double> = runCatching {
        requireFinite("溶质质量", massMilligrams)
        requireFinite("溶液质量", solutionGrams)
        require(solutionGrams > 0.0) { "溶液质量必须大于 0" }
        require(massMilligrams >= 0.0) { "溶质质量不能为负数" }
        require(massMilligrams <= solutionGrams * 1000.0) {
            "溶质质量不能大于溶液总质量（1 g = 1000 mg）"
        }
        (massMilligrams / solutionGrams * 1000.0).also {
            requireFinite("ppm 计算结果", it)
        }
    }

    fun massFractionFromMolarity(
        molarity: Double,
        molarMass: Double,
        densityGramsPerMilliliter: Double,
    ): Result<Double> = runCatching {
        requireFinite("物质的量浓度", molarity)
        requireFinite("摩尔质量", molarMass)
        requireFinite("溶液密度", densityGramsPerMilliliter)
        require(molarity >= 0.0) { "物质的量浓度不能为负数" }
        require(molarMass > 0.0) { "摩尔质量必须大于 0" }
        require(densityGramsPerMilliliter > 0.0) { "溶液密度必须大于 0" }
        (molarity * molarMass / (densityGramsPerMilliliter * 10.0)).also {
            requireFinite("质量分数计算结果", it)
        }
    }

    fun molarityFromMassFraction(
        massFractionPercent: Double,
        densityGramsPerMilliliter: Double,
        molarMass: Double,
    ): Result<Double> = runCatching {
        requireFinite("质量分数", massFractionPercent)
        requireFinite("溶液密度", densityGramsPerMilliliter)
        requireFinite("摩尔质量", molarMass)
        require(massFractionPercent in 0.0..100.0) { "质量分数应在 0–100% 范围内" }
        require(densityGramsPerMilliliter > 0.0) { "溶液密度必须大于 0" }
        require(molarMass > 0.0) { "摩尔质量必须大于 0" }
        (densityGramsPerMilliliter * 10.0 * massFractionPercent / molarMass).also {
            requireFinite("物质的量浓度计算结果", it)
        }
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

    private fun requireFinite(label: String, value: Double?) {
        require(value == null || value.isFinite()) { "${label}必须是有限数值" }
    }

    private fun requireConsistentAmounts(sources: List<Pair<String, Double>>) {
        val reference = sources.first()
        sources.drop(1).forEach { candidate ->
            if (!valuesAreConsistent(reference.second, candidate.second)) {
                throw IllegalArgumentException(
                    "已知量相互矛盾：${reference.first}=${significant(reference.second)} mol，" +
                        "${candidate.first}=${significant(candidate.second)} mol；请删除或修正不一致的输入",
                )
            }
        }
    }

    private fun requireValuesConsistent(vararg sources: Pair<String, Double>) {
        val reference = sources.first()
        sources.drop(1).forEach { candidate ->
            if (!valuesAreConsistent(reference.second, candidate.second)) {
                throw IllegalArgumentException(
                    "已知量相互矛盾：${reference.first}=${significant(reference.second)}，" +
                        "${candidate.first}=${significant(candidate.second)}；请删除或修正不一致的输入",
                )
            }
        }
    }

    private fun valuesAreConsistent(first: Double, second: Double): Boolean {
        val scale = maxOf(abs(first), abs(second), 1.0e-12)
        return abs(first - second) <= scale * RELATIVE_CONSISTENCY_TOLERANCE
    }

    private const val RELATIVE_CONSISTENCY_TOLERANCE = 0.005
    private val AMBIGUOUS_GROUPED_NUMBER = Regex(
        """^[+-]?[1-9]\d{0,2}(?:[,\uFF0C]\d{3})+(?:[eE][+-]?\d+)?$""",
    )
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

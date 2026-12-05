package io.github.periodictable.maintain.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.data.MolarMassCalculator
import io.github.periodictable.maintain.data.MolarMassResult
import io.github.periodictable.maintain.data.DilutionResult
import io.github.periodictable.maintain.data.IdealGasResult
import io.github.periodictable.maintain.data.LimitingReagentResult
import io.github.periodictable.maintain.data.MoleAmountResult
import io.github.periodictable.maintain.data.MoleCalculator
import io.github.periodictable.maintain.data.SolutionResult
import java.util.Locale

private enum class CalculatorMode(
    val label: String,
    val subtitle: String,
) {
    MASS_MOLE("质量 ⇄ 物质的量", "M、m、n"),
    PARTICLES("粒子数", "n 与 N"),
    SOLUTION("溶液浓度", "物质的量浓度"),
    DILUTION("稀释", "C₁V₁ = C₂V₂"),
    GAS("理想气体", "pV = nRT"),
    PH("pH", "氢离子浓度"),
    YIELD("产率", "实际 / 理论"),
    LIMITING("限制试剂", "反应计量"),
    MASS_PERCENT("质量分数", "溶质 / 溶液"),
    PPM("ppm", "mg / kg"),
    CONCENTRATION_CONVERSION("浓度换算", "c、w、ρ、M"),
}

private const val INVALID_NUMBER_MESSAGE =
    "数值格式无效；请使用小数点、逗号或科学计数法（如 6.02e23）"

private fun <T> invalidNumberInput(vararg values: String): Result<T>? =
    if (values.any { it.isNotBlank() && MoleCalculator.parseInput(it) == null }) {
        Result.failure(IllegalArgumentException(INVALID_NUMBER_MESSAGE))
    } else {
        null
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnhancedMoleCalculatorScreen(
    formula: String,
    result: MolarMassResult?,
    error: String?,
    onFormulaChange: (String) -> Unit,
    onCalculate: () -> Unit,
    onBack: () -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(CalculatorMode.MASS_MOLE) }
    var formulaMass by rememberSaveable { mutableStateOf("") }
    var formulaMassManuallyEdited by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(result?.mass) {
        val value = result?.mass
        if (!formulaMassManuallyEdited && value != null && value.isFinite() && value > 0.0) {
            val current = MoleCalculator.parseInput(formulaMass)
            if (current == null || kotlin.math.abs(current - value) > 1e-9) {
                formulaMass = value.toString()
            }
        }
    }
    val focusManager = LocalFocusManager.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Calculate, contentDescription = null)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "化学计量计算台",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "质量、粒子、溶液、气体与反应计量",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = onBack) { Text("返回") }
            }
        }
        item {
            FormulaPanel(
                formula = formula,
                result = result,
                error = error,
                onFormulaChange = onFormulaChange,
                onCalculate = onCalculate,
                focusManager = focusManager,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("计算模式", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    CalculatorMode.entries.forEach { option ->
                        FilterChip(
                            selected = mode == option,
                            onClick = { mode = option },
                            label = { Text(option.label) },
                        )
                    }
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        mode.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        mode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    CalculatorModePanel(
                        mode = mode,
                        primaryMass = result?.mass,
                        formulaMass = formulaMass,
                        onFormulaMassChange = {
                            formulaMass = it
                            formulaMassManuallyEdited = true
                        },
                        onUseFormulaMass = result?.mass?.takeIf { it.isFinite() && it > 0.0 }?.let {
                            {
                                formulaMass = it.toString()
                                formulaMassManuallyEdited = false
                            }
                        },
                    )
                }
            }
        }
        item {
            Text(
                "计算仅使用输入值与标准原子量近似值。涉及温度时默认使用开尔文；浓度默认 mol/L。结果保留有限位有效数字，不替代实验测量。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FormulaPanel(
    formula: String,
    result: MolarMassResult?,
    error: String?,
    onFormulaChange: (String) -> Unit,
    onCalculate: () -> Unit,
    focusManager: androidx.compose.ui.focus.FocusManager,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("摩尔质量基础", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = formula,
                onValueChange = { onFormulaChange(MolarMassCalculator.normalizeForInput(it)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = error != null,
                label = { Text("化学式") },
                placeholder = { Text("例如 CuSO4·5H2O") },
                supportingText = error?.let { message -> { Text(message) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        onCalculate()
                        focusManager.clearFocus()
                    },
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onCalculate) { Text("计算摩尔质量") }
                result?.let {
                    Text(
                        if (it.hasMassRange) {
                            "%.4f–%.4f g/mol".format(Locale.ROOT, it.massMin, it.massMax)
                        } else {
                            "%.4f g/mol".format(Locale.ROOT, it.mass)
                        },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CalculatorModePanel(
    mode: CalculatorMode,
    primaryMass: Double?,
    formulaMass: String,
    onFormulaMassChange: (String) -> Unit,
    onUseFormulaMass: (() -> Unit)?,
) {
    when (mode) {
        CalculatorMode.MASS_MOLE -> MassMolePanel(
            mass = primaryMass,
            formulaMass = formulaMass,
            onFormulaMassChange = onFormulaMassChange,
            onUseFormulaMass = onUseFormulaMass,
        )
        CalculatorMode.PARTICLES -> ParticlesPanel()
        CalculatorMode.SOLUTION -> SolutionPanel()
        CalculatorMode.DILUTION -> DilutionPanel()
        CalculatorMode.GAS -> IdealGasPanel()
        CalculatorMode.PH -> PhPanel()
        CalculatorMode.YIELD -> YieldPanel()
        CalculatorMode.LIMITING -> LimitingPanel()
        CalculatorMode.MASS_PERCENT -> MassPercentPanel()
        CalculatorMode.PPM -> PpmPanel()
        CalculatorMode.CONCENTRATION_CONVERSION -> ConcentrationConversionPanel()
    }
}

@Composable
private fun MassMolePanel(
    mass: Double?,
    formulaMass: String,
    onFormulaMassChange: (String) -> Unit,
    onUseFormulaMass: (() -> Unit)?,
) {
    var grams by rememberSaveable { mutableStateOf("") }
    var moles by rememberSaveable { mutableStateOf("") }
    val outputResult: Result<MoleAmountResult>? = remember(formulaMass, grams, moles) {
        val invalidInput = invalidNumberInput<MoleAmountResult>(formulaMass, grams, moles)
        val mm = MoleCalculator.parseInput(formulaMass)
        val m = MoleCalculator.parseInput(grams)
        val n = MoleCalculator.parseInput(moles)
        if (invalidInput != null) {
            invalidInput
        } else if (grams.isNotBlank() && moles.isNotBlank()) {
            Result.failure(IllegalArgumentException("质量与物质的量只填写一项，另一项自动求解"))
        } else if (mm != null && m == null && n != null) {
            MoleCalculator.massFromMoles(n, mm)
        } else if (mm != null && m != null && n == null) {
            MoleCalculator.molesFromMass(m, mm)
        } else {
            null
        }
    }
    Text(
        if (mass != null) {
            "上方化学式的摩尔质量已带入；填写质量或物质的量之一。"
        } else {
            "先在上方输入化学式计算摩尔质量；也可直接填写 M。"
        },
        style = MaterialTheme.typography.bodySmall,
    )
    if (onUseFormulaMass != null) {
        OutlinedButton(onClick = onUseFormulaMass) {
            Text("带入计算式摩尔质量")
        }
    }
    NumberField("相对分子质量 M", formulaMass, onFormulaMassChange, "g/mol")
    NumberField("质量 m", grams, { grams = it }, "g")
    NumberField("物质的量 n", moles, { moles = it }, "mol")
    outputResult?.getOrNull()?.let {
        ResultLine("物质的量 n", "${MoleCalculator.significant(it.moles)} mol")
        ResultLine("质量 m", "${MoleCalculator.significant(it.mass)} g")
        ResultLine("粒子数 N", "${MoleCalculator.significant(it.particles)}")
    }
    CalculationError(outputResult)
}

@Composable
private fun ParticlesPanel() {
    var moles by rememberSaveable { mutableStateOf("") }
    var particles by rememberSaveable { mutableStateOf("") }
    val invalidInput = remember(moles, particles) {
        invalidNumberInput<Double>(moles, particles)
    }
    val molesResult = remember(moles, invalidInput) {
        if (invalidInput == null) {
            MoleCalculator.parseInput(moles)?.let(MoleCalculator::particlesFromMoles)
        } else {
            null
        }
    }
    NumberField("物质的量 n", moles, { moles = it }, "mol")
    NumberField("粒子数 N", particles, { particles = it }, "")
    molesResult?.getOrNull()?.let {
        ResultLine("粒子数 N", MoleCalculator.significant(it))
    }
    val particlesResult = remember(particles, invalidInput) {
        if (invalidInput == null) {
            MoleCalculator.parseInput(particles)?.let(MoleCalculator::molesFromParticles)
        } else {
            null
        }
    }
    particlesResult?.getOrNull()?.let {
        ResultLine("物质的量 n", "${MoleCalculator.significant(it)} mol")
    }
    CalculationError(invalidInput ?: molesResult ?: particlesResult)
    Text(
        "只填写 n 或 N 中任意一项即可换算；两项都填写时分别显示对应换算结果。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SolutionPanel() {
    var moles by rememberSaveable { mutableStateOf("") }
    var volume by rememberSaveable { mutableStateOf("") }
    var concentration by rememberSaveable { mutableStateOf("") }
    var mass by rememberSaveable { mutableStateOf("") }
    var molarMass by rememberSaveable { mutableStateOf("") }
    val result: Result<SolutionResult>? = remember(moles, volume, concentration, mass, molarMass) {
        val invalidInput =
            invalidNumberInput<SolutionResult>(moles, volume, concentration, mass, molarMass)
        if (invalidInput != null) return@remember invalidInput
        if (listOf(moles, volume, concentration, mass, molarMass).all { it.isBlank() }) {
            return@remember null
        }
        val n = MoleCalculator.parseInput(moles)
        val v = MoleCalculator.parseInput(volume)
        val c = MoleCalculator.parseInput(concentration)
        val m = MoleCalculator.parseInput(mass)
        val mm = MoleCalculator.parseInput(molarMass)
        MoleCalculator.solution(
            concentration = c,
            mass = m,
            moles = n,
            molarMass = mm,
            volumeLiters = v,
        )
    }
    Text(
        "填写 c、n、V 中任意两项；也可用 m 与 M 求 n，再提供 c 或 V。",
        style = MaterialTheme.typography.bodySmall,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        NumberField("物质的量浓度 c", concentration, { concentration = it }, "mol/L", Modifier.weight(1f))
        NumberField("物质的量 n", moles, { moles = it }, "mol", Modifier.weight(1f))
        NumberField("溶液体积 V", volume, { volume = it }, "L", Modifier.weight(1f))
        NumberField("质量 m", mass, { mass = it }, "g", Modifier.weight(1f))
        NumberField("摩尔质量 M", molarMass, { molarMass = it }, "g/mol", Modifier.weight(1f))
    }
    result?.getOrNull()?.let { calculation ->
        ResultLine("溶质物质的量 n", "${MoleCalculator.significant(calculation.moles)} mol")
        calculation.mass?.let {
            ResultLine("质量 m", "${MoleCalculator.significant(it)} g")
        }
        calculation.molarity?.let { value ->
            ResultLine("物质的量浓度 c", "${MoleCalculator.significant(value)} mol/L")
        }
        calculation.volumeLiters?.let { value ->
            ResultLine("溶液体积 V", "${MoleCalculator.significant(value)} L")
        }
    }
    CalculationError(result)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DilutionPanel() {
    var c1 by rememberSaveable { mutableStateOf("") }
    var v1 by rememberSaveable { mutableStateOf("") }
    var c2 by rememberSaveable { mutableStateOf("") }
    var v2 by rememberSaveable { mutableStateOf("") }
    val result: Result<DilutionResult>? = remember(c1, v1, c2, v2) {
        val values = listOf(c1, v1, c2, v2).map(MoleCalculator::parseInput)
        val filled = listOf(c1, v1, c2, v2).count { it.isNotBlank() }
        val invalidInput = invalidNumberInput<DilutionResult>(c1, v1, c2, v2)
        if (filled == 0) {
            null
        } else if (invalidInput != null) {
            invalidInput
        } else if (filled != 3) {
            null
        } else {
            MoleCalculator.dilution(
                initialMolarity = values[0],
                initialVolumeLiters = values[1],
                finalMolarity = values[2],
                finalVolumeLiters = values[3],
            )
        }
    }
    val completionTip = remember(c1, v1, c2, v2) {
        val filled = listOf(c1, v1, c2, v2).count { it.isNotBlank() }
        if (filled == 0) {
            null
        } else if (filled == 1) {
            "再填写两个已知量即可计算。"
        } else if (filled == 2) {
            "再填写一个已知量，系统会自动求解另一项。"
        } else if (filled == 3) {
            null
        } else {
            "请清空一个未知量，只保留另外三个已知量。"
        }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        NumberField("C₁", c1, { c1 = it }, "mol/L", Modifier.weight(1f))
        NumberField("V₁", v1, { v1 = it }, "L", Modifier.weight(1f))
        NumberField("C₂", c2, { c2 = it }, "mol/L", Modifier.weight(1f))
        NumberField("V₂", v2, { v2 = it }, "L", Modifier.weight(1f))
    }
    result?.getOrNull()?.let {
        it.initialMolarity?.let { value ->
            ResultLine("C₁", "${MoleCalculator.significant(value)} mol/L")
        }
        it.initialVolumeLiters?.let { value ->
            ResultLine("V₁", "${MoleCalculator.significant(value)} L")
        }
        it.finalMolarity?.let { value ->
            ResultLine("C₂", "${MoleCalculator.significant(value)} mol/L")
        }
        it.finalVolumeLiters?.let { value ->
            ResultLine("V₂", "${MoleCalculator.significant(value)} L")
        }
    }
    CalculationError(result)
    completionTip?.let {
        Text(
            it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdealGasPanel() {
    var p by rememberSaveable { mutableStateOf("") }
    var v by rememberSaveable { mutableStateOf("") }
    var n by rememberSaveable { mutableStateOf("") }
    var t by rememberSaveable { mutableStateOf("298.15") }
    val result: Result<IdealGasResult>? = remember(p, v, n, t) {
        val raw = listOf(p, v, n, t)
        val invalidInput = invalidNumberInput<IdealGasResult>(p, v, n, t)
        val values = raw.map { value ->
            value.takeIf { it.isNotBlank() }?.let(MoleCalculator::parseInput)
        }
        if (invalidInput != null) {
            invalidInput
        } else if (raw.count { it.isNotBlank() } < 3) {
            null
        } else {
            MoleCalculator.idealGas(
                pressureKpa = values[0],
                volumeLiters = values[1],
                moles = values[2],
                temperatureKelvin = values[3],
            )
        }
    }
    Text(
        "留空一个未知量；p 用 kPa，V 用 L，T 用 K。R = 8.314462618 J/(mol·K)。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        NumberField("p", p, { p = it }, "kPa", Modifier.weight(1f))
        NumberField("V", v, { v = it }, "L", Modifier.weight(1f))
        NumberField("n", n, { n = it }, "mol", Modifier.weight(1f))
        NumberField("T", t, { t = it }, "K", Modifier.weight(1f))
    }
    result?.getOrNull()?.let {
        when {
            p.isBlank() -> ResultLine("p", "${MoleCalculator.significant(it.pressureKpa)} kPa")
            v.isBlank() -> ResultLine("V", "${MoleCalculator.significant(it.volumeLiters)} L")
            n.isBlank() -> ResultLine("n", "${MoleCalculator.significant(it.moles)} mol")
            else -> ResultLine("T", "${MoleCalculator.significant(it.temperatureKelvin)} K")
        }
    }
    CalculationError(result)
}

@Composable
private fun PhPanel() {
    var concentration by rememberSaveable { mutableStateOf("") }
    var phInput by rememberSaveable { mutableStateOf("") }
    val phResult = remember(concentration) {
        val value = MoleCalculator.parseInput(concentration)
        when {
            concentration.isBlank() -> null
            value == null -> Result.failure(IllegalArgumentException("请输入有效的氢离子浓度"))
            else -> MoleCalculator.phFromConcentration(value)
        }
    }
    NumberField("[H⁺]", concentration, { concentration = it }, "mol/L")
    phResult?.getOrNull()?.let { ResultLine("pH", MoleCalculator.significant(it)) }
    NumberField("pH", phInput, { phInput = it }, "")
    val concentrationResult = remember(phInput) {
        val value = MoleCalculator.parseInput(phInput)
        when {
            phInput.isBlank() -> null
            value == null -> Result.failure(IllegalArgumentException("请输入有效的 pH 数值"))
            else -> MoleCalculator.concentrationFromPh(value)
        }
    }
    concentrationResult?.getOrNull()?.let {
        ResultLine("[H⁺]", "${MoleCalculator.significant(it)} mol/L")
    }
    CalculationError(phResult?.takeIf { concentration.isNotBlank() })
    CalculationError(concentrationResult?.takeIf { phInput.isNotBlank() })
}

@Composable
private fun YieldPanel() {
    var actual by rememberSaveable { mutableStateOf("") }
    var theoretical by rememberSaveable { mutableStateOf("") }
    val result: Result<Double>? = remember(actual, theoretical) {
        val invalidInput = invalidNumberInput<Double>(actual, theoretical)
        val a = MoleCalculator.parseInput(actual)
        val t = MoleCalculator.parseInput(theoretical)
        if (invalidInput != null) {
            invalidInput
        } else {
            if (a != null && t != null) MoleCalculator.percentYield(a, t) else null
        }
    }
    NumberField("实际产量", actual, { actual = it }, "g")
    NumberField("理论产量", theoretical, { theoretical = it }, "g")
    result?.getOrNull()?.let { ResultLine("产率", "${MoleCalculator.significant(it)}%") }
    CalculationError(result)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimitingPanel() {
    var aMoles by rememberSaveable { mutableStateOf("") }
    var aCoefficient by rememberSaveable { mutableStateOf("1") }
    var bMoles by rememberSaveable { mutableStateOf("") }
    var bCoefficient by rememberSaveable { mutableStateOf("1") }
    val result: Result<LimitingReagentResult>? =
        remember(aMoles, aCoefficient, bMoles, bCoefficient) {
        val invalidInput =
            invalidNumberInput<LimitingReagentResult>(
                aMoles,
                aCoefficient,
                bMoles,
                bCoefficient,
            )
        val am = MoleCalculator.parseInput(aMoles)
        val ac = MoleCalculator.parseInput(aCoefficient)
        val bm = MoleCalculator.parseInput(bMoles)
        val bc = MoleCalculator.parseInput(bCoefficient)
        if (invalidInput != null) {
            invalidInput
        } else if (am != null && ac != null && bm != null && bc != null) {
            MoleCalculator.limitingReagent(am, ac, bm, bc)
        } else {
            null
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        NumberField("反应物 A / mol", aMoles, { aMoles = it }, "mol", Modifier.weight(1f))
        NumberField("A 系数", aCoefficient, { aCoefficient = it }, "", Modifier.weight(1f))
        NumberField("反应物 B / mol", bMoles, { bMoles = it }, "mol", Modifier.weight(1f))
        NumberField("B 系数", bCoefficient, { bCoefficient = it }, "", Modifier.weight(1f))
    }
    result?.getOrNull()?.let {
        ResultLine("限制试剂", it.limitingReagent)
        ResultLine("反应进度 ξ", "${MoleCalculator.significant(it.extent)} mol")
    }
    CalculationError(result)
}

@Composable
private fun MassPercentPanel() {
    var solute by rememberSaveable { mutableStateOf("") }
    var solution by rememberSaveable { mutableStateOf("") }
    val percent: Result<Double>? = remember(solute, solution) {
        val invalidInput = invalidNumberInput<Double>(solute, solution)
        val s = MoleCalculator.parseInput(solute)
        val total = MoleCalculator.parseInput(solution)
        if (invalidInput != null) {
            invalidInput
        } else {
            if (s != null && total != null) MoleCalculator.massPercent(s, total) else null
        }
    }
    NumberField("溶质质量", solute, { solute = it }, "g")
    NumberField("溶液总质量", solution, { solution = it }, "g")
    percent?.getOrNull()?.let { ResultLine("质量分数", "${MoleCalculator.significant(it)}%") }
    CalculationError(percent)
}

@Composable
private fun PpmPanel() {
    var mg by rememberSaveable { mutableStateOf("") }
    var grams by rememberSaveable { mutableStateOf("") }
    val ppm: Result<Double>? = remember(mg, grams) {
        val invalidInput = invalidNumberInput<Double>(mg, grams)
        val mass = MoleCalculator.parseInput(mg)
        val total = MoleCalculator.parseInput(grams)
        if (invalidInput != null) {
            invalidInput
        } else {
            if (mass != null && total != null) MoleCalculator.ppm(mass, total) else null
        }
    }
    NumberField("溶质质量", mg, { mg = it }, "mg")
    NumberField("溶液质量", grams, { grams = it }, "g")
    ppm?.getOrNull()?.let { ResultLine("质量分数 ppm", MoleCalculator.significant(it)) }
    CalculationError(ppm)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConcentrationConversionPanel() {
    var concentration by rememberSaveable { mutableStateOf("") }
    var massFraction by rememberSaveable { mutableStateOf("") }
    var density by rememberSaveable { mutableStateOf("1.0") }
    var molarMass by rememberSaveable { mutableStateOf("") }
    val result: Result<Double>? = remember(concentration, massFraction, density, molarMass) {
        val invalidInput =
            invalidNumberInput<Double>(concentration, massFraction, density, molarMass)
        if (invalidInput != null) {
            invalidInput
        } else {
            val c = MoleCalculator.parseInput(concentration)
            val w = MoleCalculator.parseInput(massFraction)
            val rho = MoleCalculator.parseInput(density)
            val mm = MoleCalculator.parseInput(molarMass)
            when {
                c == null && w != null && rho != null && mm != null ->
                    MoleCalculator.molarityFromMassFraction(w, rho, mm)
                c != null && w == null && rho != null && mm != null ->
                    MoleCalculator.massFractionFromMolarity(c, mm, rho)
                else -> null
            }
        }
    }
    Text(
        "c = ρ × w × 10 / M；ρ 用 g/mL，w 用 %，c 用 mol/L。只填写一侧结果，另一侧留空。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        NumberField("物质的量浓度 c", concentration, { concentration = it }, "mol/L", Modifier.weight(1f))
        NumberField("质量分数 w", massFraction, { massFraction = it }, "%", Modifier.weight(1f))
        NumberField("溶液密度 ρ", density, { density = it }, "g/mL", Modifier.weight(1f))
        NumberField("溶质摩尔质量 M", molarMass, { molarMass = it }, "g/mol", Modifier.weight(1f))
    }
    result?.getOrNull()?.let { value ->
        if (concentration.isBlank()) {
            ResultLine("物质的量浓度 c", "${MoleCalculator.significant(value)} mol/L")
        } else {
            ResultLine("质量分数 w", "${MoleCalculator.significant(value)} %")
        }
    }
    CalculationError(result)
}

@Composable
private fun CalculationError(result: Result<*>?) {
    val message = result?.exceptionOrNull()?.message?.takeIf { it.isNotBlank() } ?: return
    Text(
        message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NumberField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    unit: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            if (raw.all { it.isDigit() || it in ".,+-eE" }) onChange(raw)
        },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        suffix = if (unit.isBlank()) null else ({ Text(unit) }),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next,
        ),
    )
}

@Composable
private fun ResultLine(label: String, value: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(7.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.64f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

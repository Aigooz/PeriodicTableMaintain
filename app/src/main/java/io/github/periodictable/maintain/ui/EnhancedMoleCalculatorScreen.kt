package io.github.periodictable.maintain.ui

import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.MolarMassCalculator
import io.github.periodictable.maintain.data.MolarMassResult
import io.github.periodictable.maintain.data.DilutionResult
import io.github.periodictable.maintain.data.IdealGasResult
import io.github.periodictable.maintain.data.LimitingReagentResult
import io.github.periodictable.maintain.data.MoleAmountResult
import io.github.periodictable.maintain.data.MoleCalculator
import io.github.periodictable.maintain.data.SolutionResult
import io.github.periodictable.maintain.data.representativeAtomicMass
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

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
    "数值格式无效；支持整数、小数、全角数字与科学计数法（如 6.02e23）"
private const val INVALID_FIELD_MESSAGE =
    "格式无效；可粘贴小数、全角数字或科学计数法"

internal data class ElementMassShare(
    val symbol: String,
    val atomCount: Double,
    val massPercent: Double?,
)

internal fun normalizeCalculatorNumericInput(raw: String): String {
    val mapped = buildString(raw.length) {
        raw.forEach { character ->
            when (character) {
                in '０'..'９' -> append('0' + (character - '０'))
                '，', '、' -> append(',')
                '．', '。' -> append('.')
                '＋' -> append('+')
                '－', '−', '—' -> append('-')
                'ｅ' -> append('e')
                'Ｅ' -> append('E')
                '\u00A0', '\u202F', '\u2007' -> append(' ')
                else -> append(character)
            }
        }
    }.trim()
    if (mapped.isEmpty()) return mapped

    val compact = mapped
        .replace(Regex("(?<=\\d)[\\s'’]+(?=\\d)"), "")
        .replace(Regex("^([+-])\\s+"), "$1")
        .replace(Regex("([eE])\\s*([+-])\\s*"), "$1$2")
    val exponentStart = compact.indexOfFirst { it == 'e' || it == 'E' }
    val mantissa = if (exponentStart >= 0) compact.substring(0, exponentStart) else compact
    val exponent = if (exponentStart >= 0) compact.substring(exponentStart) else ""
    return normalizeMantissaSeparators(mantissa) + exponent
}

private fun normalizeMantissaSeparators(mantissa: String): String {
    val commaIndexes = mantissa.indices.filter { mantissa[it] == ',' }
    val dotIndexes = mantissa.indices.filter { mantissa[it] == '.' }
    if (commaIndexes.isEmpty() && dotIndexes.isEmpty()) return mantissa

    if (commaIndexes.isNotEmpty() && dotIndexes.isNotEmpty()) {
        val decimalIndex = maxOf(commaIndexes.last(), dotIndexes.last())
        val integerPart = mantissa.substring(0, decimalIndex).replace(",", "").replace(".", "")
        val fractionalPart = mantissa.substring(decimalIndex + 1)
        return "$integerPart.$fractionalPart"
    }

    val separator = if (commaIndexes.isNotEmpty()) ',' else '.'
    val indexes = if (commaIndexes.isNotEmpty()) commaIndexes else dotIndexes
    if (indexes.size == 1) {
        return if (separator == ',' && !isThousandsGrouped(mantissa, separator)) {
            mantissa.replace(',', '.')
        } else if (isThousandsGrouped(mantissa, separator)) {
            mantissa.replace(separator.toString(), "")
        } else {
            mantissa
        }
    }
    return if (isThousandsGrouped(mantissa, separator)) {
        mantissa.replace(separator.toString(), "")
    } else {
        mantissa
    }
}

private fun isThousandsGrouped(value: String, separator: Char): Boolean {
    val unsigned = value.removePrefix("+").removePrefix("-")
    val groups = unsigned.split(separator)
    return groups.size >= 2 &&
        groups.first().length in 1..3 &&
        groups.first() != "0" &&
        groups.all { it.isNotEmpty() && it.all(Char::isDigit) } &&
        groups.drop(1).all { it.length == 3 }
}

internal fun parseCalculatorNumber(raw: String): Double? =
    normalizeCalculatorNumericInput(raw).toDoubleOrNull()?.takeIf { it.isFinite() }

internal fun formulaMassForResult(result: MolarMassResult?): String =
    result?.mass
        ?.takeIf { it.isFinite() && it > 0.0 }
        ?.toString()
        .orEmpty()

internal fun formulaMassContextKey(formula: String, result: MolarMassResult?): String =
    result?.let {
        "result:${it.formula}:${it.massMin}:${it.massMax}"
    } ?: if (formula.isBlank()) {
        "empty"
    } else {
        "draft:${formula.trim()}"
    }

internal fun decodeCalculatorPanelResetVersions(value: String): Map<String, Int> =
    value.split(';')
        .mapNotNull { item ->
            val parts = item.split('=', limit = 2)
            val mode = parts.getOrNull(0)?.trim().orEmpty()
            val version = parts.getOrNull(1)?.trim()?.toIntOrNull()
            if (parts.size == 2 && mode.isNotEmpty() && version != null && version >= 0) {
                mode to version
            } else {
                null
            }
        }
        .toMap()

internal fun incrementCalculatorPanelResetVersion(value: String, mode: String): String {
    require(mode.isNotBlank()) { "计算模式标识不能为空" }
    val versions = decodeCalculatorPanelResetVersions(value).toMutableMap()
    versions[mode] = (versions[mode] ?: 0) + 1
    return versions.toSortedMap()
        .entries
        .joinToString(";") { (savedMode, version) -> "$savedMode=$version" }
}

internal fun calculateElementalComposition(
    atoms: Map<String, Double>,
    atomicWeights: Map<String, Double>,
    totalMass: Double? = null,
): List<ElementMassShare> {
    val contributions = atoms.mapValues { (symbol, count) ->
        atomicWeights[symbol]?.takeIf { it > 0.0 }?.times(count)
    }
    val denominator = totalMass?.takeIf { it.isFinite() && it > 0.0 }
        ?: contributions.values.filterNotNull().sum().takeIf { it > 0.0 }
    return atoms.map { (symbol, count) ->
        val contribution = contributions[symbol]
        val massPercent = if (denominator != null && contribution != null) {
            contribution / denominator * 100.0
        } else {
            null
        }
        ElementMassShare(
            symbol = symbol,
            atomCount = count,
            massPercent = massPercent?.takeIf { it.isFinite() },
        )
    }.sortedWith(
        compareByDescending<ElementMassShare> { it.massPercent ?: Double.NEGATIVE_INFINITY }
            .thenByDescending { it.atomCount }
            .thenBy { it.symbol },
    )
}

internal fun molarMassDisplayText(result: MolarMassResult): String =
    if (result.hasMassRange) {
        "%.4f–%.4f g/mol".format(Locale.ROOT, result.massMin, result.massMax)
    } else {
        "%.4f g/mol".format(Locale.ROOT, result.mass)
    }

private fun molarMassClipboardText(result: MolarMassResult): String =
    if (result.hasMassRange) {
        "%.4f–%.4f g/mol（平均 %.4f g/mol）".format(
            Locale.ROOT,
            result.massMin,
            result.massMax,
            result.mass,
        )
    } else {
        molarMassDisplayText(result)
    }

private fun formatCompositionCount(count: Double): String =
    if (abs(count - kotlin.math.round(count)) < 1e-9) {
        kotlin.math.round(count).toLong().toString()
    } else {
        "%.4f".format(Locale.ROOT, count).trimEnd('0').trimEnd('.')
    }

private fun <T> invalidNumberInput(vararg values: String): Result<T>? =
    if (values.any { it.isNotBlank() && parseCalculatorNumber(it) == null }) {
        Result.failure(IllegalArgumentException(INVALID_NUMBER_MESSAGE))
    } else {
        null
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnhancedMoleCalculatorScreen(
    elements: List<Element> = emptyList(),
    formula: String,
    result: MolarMassResult?,
    error: String?,
    onFormulaChange: (String) -> Unit,
    onCalculate: () -> Unit,
    onBack: () -> Unit,
) {
    var mode by rememberSaveable(key = CALCULATOR_MODE_SAVE_KEY) {
        mutableStateOf(CalculatorMode.MASS_MOLE)
    }
    var formulaMass by rememberSaveable(key = CALCULATOR_FORMULA_MASS_SAVE_KEY) {
        mutableStateOf("")
    }
    var formulaMassManuallyEdited by rememberSaveable(
        key = CALCULATOR_FORMULA_MASS_MANUAL_SAVE_KEY,
    ) {
        mutableStateOf(false)
    }
    var formulaMassNotice by rememberSaveable(key = CALCULATOR_FORMULA_MASS_NOTICE_SAVE_KEY) {
        mutableStateOf<String?>(null)
    }
    var formulaMassContext by rememberSaveable(key = CALCULATOR_FORMULA_MASS_CONTEXT_SAVE_KEY) {
        mutableStateOf<String?>(null)
    }
    var panelResetVersionsValue by rememberSaveable(
        key = CALCULATOR_PANEL_GENERATION_SAVE_KEY,
    ) {
        mutableStateOf("")
    }
    val saveableStateHolder = rememberSaveableStateHolder()
    val currentFormulaMassContextKey = formulaMassContextKey(formula, result)
    val panelResetVersions = remember(panelResetVersionsValue) {
        decodeCalculatorPanelResetVersions(panelResetVersionsValue)
    }
    val currentPanelVersion = panelResetVersions[mode.name] ?: 0
    val currentPanelKey = "calculator_mode_${mode.name}_$currentPanelVersion"
    LaunchedEffect(currentFormulaMassContextKey) {
        val previousContext = formulaMassContext
        val previousValue = formulaMass
        val previousWasManual = formulaMassManuallyEdited
        val derivedValue = formulaMassForResult(result)

        if (previousContext != null && previousContext != currentFormulaMassContextKey) {
            formulaMass = derivedValue
            formulaMassManuallyEdited = false
            formulaMassNotice = when {
                previousWasManual && previousValue.isNotBlank() && derivedValue.isNotBlank() ->
                    "化学式已更新，旧的自定义 M 已替换为当前计算值。"
                previousWasManual && previousValue.isNotBlank() ->
                    "化学式已变更或尚未重新计算，旧的自定义 M 已清除。"
                previousValue.isNotBlank() && derivedValue.isBlank() ->
                    "化学式已变更，旧摩尔质量已清除；请重新计算。"
                derivedValue.isNotBlank() && previousValue != derivedValue ->
                    "已带入当前化学式的新摩尔质量。"
                else -> null
            }
        } else if (!formulaMassManuallyEdited && derivedValue.isNotBlank()) {
            val current = parseCalculatorNumber(formulaMass)
            val derived = parseCalculatorNumber(derivedValue)
            if (current == null || derived == null || abs(current - derived) > 1e-9) {
                formulaMass = derivedValue
            }
        }
        formulaMassContext = currentFormulaMassContextKey
    }

    val atomicWeights = remember(elements, result?.representativeIsotopeMassNumbers) {
        buildMap {
            elements.forEach { element ->
                representativeAtomicMass(element.atomicMass)?.let { mass ->
                    put(element.symbol, mass)
                }
            }
            result?.representativeIsotopeMassNumbers.orEmpty().forEach { (symbol, massNumber) ->
                if (symbol !in this) put(symbol, massNumber.toDouble())
            }
        }
    }
    val composition = remember(result, atomicWeights) {
        result?.let {
            calculateElementalComposition(
                atoms = it.atoms,
                atomicWeights = atomicWeights,
                totalMass = it.mass,
            )
        }.orEmpty()
    }
    val focusManager = LocalFocusManager.current

    fun resetCurrentMode() {
        saveableStateHolder.removeState(currentPanelKey)
        panelResetVersionsValue = incrementCalculatorPanelResetVersion(
            panelResetVersionsValue,
            mode.name,
        )
        if (formulaMassManuallyEdited) {
            formulaMass = formulaMassForResult(result)
            formulaMassManuallyEdited = false
        }
        formulaMassNotice = "已重置“${mode.label}”的输入，保留上方化学式与计算结果。"
        focusManager.clearFocus()
    }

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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "质量、粒子、溶液、气体与反应计量",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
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
                composition = composition,
                weightsPending = false,
            )
        }
        formulaMassNotice?.let { notice ->
            item {
                Text(
                    notice,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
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
                            onClick = {
                                mode = option
                                focusManager.clearFocus()
                            },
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
                    modifier = Modifier
                        .padding(14.dp)
                        .animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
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
                        }
                        OutlinedButton(onClick = ::resetCurrentMode) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.size(5.dp))
                            Text("重置本模式")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    saveableStateHolder.SaveableStateProvider(currentPanelKey) {
                        CalculatorModePanel(
                            mode = mode,
                            primaryMass = result?.mass,
                            formulaMass = formulaMass,
                            formulaMassIsManual = formulaMassManuallyEdited,
                            onFormulaMassChange = {
                                formulaMass = it
                                formulaMassManuallyEdited = true
                                formulaMassNotice = null
                            },
                            onUseFormulaMass = result?.mass
                                ?.takeIf { it.isFinite() && it > 0.0 }
                                ?.let {
                                    {
                                        formulaMass = it.toString()
                                        formulaMassManuallyEdited = false
                                        formulaMassNotice = "已恢复为当前化学式的计算值。"
                                    }
                                },
                        )
                    }
                }
            }
        }
        item {
            Text(
                "计算使用输入值与标准原子量；缺少标准原子量的元素会明确标注为代表性核素估算。" +
                    "涉及温度时默认使用开尔文，浓度默认 mol/L。结果保留有限位有效数字，不替代实验测量。",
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
    composition: List<ElementMassShare>,
    weightsPending: Boolean,
) {
    val clipboardManager = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }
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
                supportingText = error?.let { message ->
                    {
                        Text(
                            message,
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                            },
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        onCalculate()
                        focusManager.clearFocus()
                    },
                ),
            )
            Button(onClick = onCalculate) { Text("计算摩尔质量") }
            result?.let { calculated ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "总摩尔质量",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            molarMassDisplayText(calculated),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    IconButton(
                        onClick = {
                            clipboardManager.setText(
                                AnnotatedString(molarMassClipboardText(calculated)),
                            )
                            copied = true
                        },
                    ) {
                        Icon(
                            imageVector = if (copied) {
                                Icons.Default.Check
                            } else {
                                Icons.Default.ContentCopy
                            },
                            contentDescription = if (copied) {
                                "摩尔质量已复制"
                            } else {
                                "复制总摩尔质量"
                            },
                        )
                    }
                }
                if (calculated.hasMassRange) {
                    Text(
                        "区间由各元素独立原子量范围相加；质量占比按代表性原子量估算。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (calculated.isApproximateMass) {
                    Text(
                        "部分元素没有 CIAAW 标准原子量，已使用代表性核素质量数估算：" +
                            calculated.representativeIsotopeMassNumbers.entries.joinToString("、") {
                                "${it.key}-${it.value}"
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "元素组成",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "原子数 · 质量占比",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                composition.forEach { share ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            share.symbol,
                            modifier = Modifier.weight(0.22f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "${formatCompositionCount(share.atomCount)} 个原子",
                            modifier = Modifier.weight(0.48f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            share.massPercent?.let {
                                "%.2f%%".format(Locale.ROOT, it)
                            } ?: if (weightsPending) "载入中" else "占比 —",
                            modifier = Modifier.weight(0.30f),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End,
                        )
                    }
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
    formulaMassIsManual: Boolean,
    onFormulaMassChange: (String) -> Unit,
    onUseFormulaMass: (() -> Unit)?,
) {
    when (mode) {
        CalculatorMode.MASS_MOLE -> MassMolePanel(
            mass = primaryMass,
            formulaMass = formulaMass,
            formulaMassIsManual = formulaMassIsManual,
            onFormulaMassChange = onFormulaMassChange,
            onUseFormulaMass = onUseFormulaMass,
        )
        CalculatorMode.PARTICLES -> ParticlesPanel()
        CalculatorMode.SOLUTION -> SolutionPanel(
            formulaMass = formulaMass,
            calculatedMass = primaryMass,
            formulaMassIsManual = formulaMassIsManual,
            onFormulaMassChange = onFormulaMassChange,
            onUseFormulaMass = onUseFormulaMass,
        )
        CalculatorMode.DILUTION -> DilutionPanel()
        CalculatorMode.GAS -> IdealGasPanel()
        CalculatorMode.PH -> PhPanel()
        CalculatorMode.YIELD -> YieldPanel()
        CalculatorMode.LIMITING -> LimitingPanel()
        CalculatorMode.MASS_PERCENT -> MassPercentPanel()
        CalculatorMode.PPM -> PpmPanel()
        CalculatorMode.CONCENTRATION_CONVERSION -> ConcentrationConversionPanel(
            formulaMass = formulaMass,
            calculatedMass = primaryMass,
            formulaMassIsManual = formulaMassIsManual,
            onFormulaMassChange = onFormulaMassChange,
            onUseFormulaMass = onUseFormulaMass,
        )
    }
}

@Composable
private fun MassMolePanel(
    mass: Double?,
    formulaMass: String,
    formulaMassIsManual: Boolean,
    onFormulaMassChange: (String) -> Unit,
    onUseFormulaMass: (() -> Unit)?,
) {
    var grams by rememberSaveable(key = CALCULATOR_MASS_MOLE_MASS_SAVE_KEY) {
        mutableStateOf("")
    }
    var moles by rememberSaveable(key = CALCULATOR_MASS_MOLE_MOLES_SAVE_KEY) {
        mutableStateOf("")
    }
    val outputResult: Result<MoleAmountResult>? = remember(formulaMass, grams, moles) {
        val invalidInput = invalidNumberInput<MoleAmountResult>(formulaMass, grams, moles)
        val mm = parseCalculatorNumber(formulaMass)
        val m = parseCalculatorNumber(grams)
        val n = parseCalculatorNumber(moles)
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
    FormulaMassAssist(
        formulaMass = formulaMass,
        calculatedMass = mass,
        isManual = formulaMassIsManual,
        onUseFormulaMass = onUseFormulaMass,
    )
    NumberField("摩尔质量 M", formulaMass, onFormulaMassChange, "g/mol")
    NumberField("质量 m", grams, { grams = it }, "g")
    NumberField("物质的量 n", moles, { moles = it }, "mol")
    Text(
        "n = m / M，N = n × Nₐ；m 与 n 只填写一项，另一项和粒子数会自动求解。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (grams.isBlank() && moles.isBlank()) {
        ModeHint("填写质量或物质的量后开始计算。")
    }
    outputResult?.getOrNull()?.let {
        ResultLine("物质的量 n", "${MoleCalculator.significant(it.moles)} mol")
        ResultLine("质量 m", "${MoleCalculator.significant(it.mass)} g")
        ResultLine("粒子数 N", "${MoleCalculator.significant(it.particles)}")
    }
    CalculationError(outputResult)
}

@Composable
private fun FormulaMassAssist(
    formulaMass: String,
    calculatedMass: Double?,
    isManual: Boolean,
    onUseFormulaMass: (() -> Unit)?,
) {
    val usableCalculatedMass = calculatedMass?.takeIf { it.isFinite() && it > 0.0 }
    val message = when {
        isManual && formulaMass.isNotBlank() ->
            "当前 M 是自定义值；化学式或计算结果变化时会自动清除，避免沿用旧值。"
        usableCalculatedMass != null ->
            "M 已由上方化学式带入；也可在此手动覆盖。"
        formulaMass.isBlank() ->
            "可先在上方计算化学式，M 会自动带入此模式。"
        else -> "当前 M 可手动填写；上方化学式尚未提供可用的计算值。"
    }
    Text(
        message,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (
        isManual &&
        usableCalculatedMass != null &&
        onUseFormulaMass != null
    ) {
        OutlinedButton(onClick = onUseFormulaMass) {
            Text("恢复为计算值")
        }
    }
}

@Composable
private fun ParticlesPanel() {
    var moles by rememberSaveable(key = CALCULATOR_PARTICLES_MOLES_SAVE_KEY) {
        mutableStateOf("")
    }
    var particles by rememberSaveable(key = CALCULATOR_PARTICLES_COUNT_SAVE_KEY) {
        mutableStateOf("")
    }
    val invalidInput = remember(moles, particles) {
        invalidNumberInput<Double>(moles, particles)
    }
    val molesResult = remember(moles, invalidInput) {
        if (invalidInput == null) {
            parseCalculatorNumber(moles)?.let(MoleCalculator::particlesFromMoles)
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
            parseCalculatorNumber(particles)?.let(MoleCalculator::molesFromParticles)
        } else {
            null
        }
    }
    particlesResult?.getOrNull()?.let {
        ResultLine("物质的量 n", "${MoleCalculator.significant(it)} mol")
    }
    CalculationError(invalidInput ?: molesResult ?: particlesResult)
    ModeHint("N = n × Nₐ。只填写 n 或 N 中任意一项即可换算；两项都填写时分别显示结果。")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SolutionPanel(
    formulaMass: String,
    calculatedMass: Double?,
    formulaMassIsManual: Boolean,
    onFormulaMassChange: (String) -> Unit,
    onUseFormulaMass: (() -> Unit)?,
) {
    var moles by rememberSaveable(key = CALCULATOR_SOLUTION_MOLES_SAVE_KEY) {
        mutableStateOf("")
    }
    var volume by rememberSaveable(key = CALCULATOR_SOLUTION_VOLUME_SAVE_KEY) {
        mutableStateOf("")
    }
    var concentration by rememberSaveable(key = CALCULATOR_SOLUTION_CONCENTRATION_SAVE_KEY) {
        mutableStateOf("")
    }
    var mass by rememberSaveable(key = CALCULATOR_SOLUTION_MASS_SAVE_KEY) {
        mutableStateOf("")
    }
    val result: Result<SolutionResult>? = remember(moles, volume, concentration, mass, formulaMass) {
        val invalidInput =
            invalidNumberInput<SolutionResult>(moles, volume, concentration, mass, formulaMass)
        if (invalidInput != null) return@remember invalidInput
        if (listOf(moles, volume, concentration, mass).all { it.isBlank() }) {
            return@remember null
        }
        val n = parseCalculatorNumber(moles)
        val v = parseCalculatorNumber(volume)
        val c = parseCalculatorNumber(concentration)
        val m = parseCalculatorNumber(mass)
        val mm = parseCalculatorNumber(formulaMass)
        MoleCalculator.solution(
            concentration = c,
            mass = m,
            moles = n,
            molarMass = mm,
            volumeLiters = v,
        )
    }
    FormulaMassAssist(
        formulaMass = formulaMass,
        calculatedMass = calculatedMass,
        isManual = formulaMassIsManual,
        onUseFormulaMass = onUseFormulaMass,
    )
    Text(
        "c = n / V。填写 c、n、V 中任意两项；也可用 m 与 M 求 n，再提供 c 或 V。",
        style = MaterialTheme.typography.bodySmall,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NumberField("浓度 c", concentration, { concentration = it }, "mol/L", Modifier.weight(1f))
        NumberField("物质的量 n", moles, { moles = it }, "mol", Modifier.weight(1f))
        NumberField("溶液体积 V", volume, { volume = it }, "L", Modifier.weight(1f))
        NumberField("质量 m", mass, { mass = it }, "g", Modifier.weight(1f))
        NumberField("摩尔质量 M", formulaMass, onFormulaMassChange, "g/mol", Modifier.weight(1f))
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
    if (listOf(moles, volume, concentration, mass).all { it.isBlank() }) {
        ModeHint("填写 c、n、V 中的两个，或填写 m 与 M 后再补一个体积/浓度条件。")
    }
    CalculationError(result)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DilutionPanel() {
    var c1 by rememberSaveable(key = CALCULATOR_DILUTION_C1_SAVE_KEY) {
        mutableStateOf("")
    }
    var v1 by rememberSaveable(key = CALCULATOR_DILUTION_V1_SAVE_KEY) {
        mutableStateOf("")
    }
    var c2 by rememberSaveable(key = CALCULATOR_DILUTION_C2_SAVE_KEY) {
        mutableStateOf("")
    }
    var v2 by rememberSaveable(key = CALCULATOR_DILUTION_V2_SAVE_KEY) {
        mutableStateOf("")
    }
    val result: Result<DilutionResult>? = remember(c1, v1, c2, v2) {
        val values = listOf(c1, v1, c2, v2).map(::parseCalculatorNumber)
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
    ModeHint("稀释前后溶质量不变：C₁V₁ = C₂V₂。只留空一个未知量。")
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
    var p by rememberSaveable(key = CALCULATOR_GAS_PRESSURE_SAVE_KEY) {
        mutableStateOf("")
    }
    var v by rememberSaveable(key = CALCULATOR_GAS_VOLUME_SAVE_KEY) {
        mutableStateOf("")
    }
    var n by rememberSaveable(key = CALCULATOR_GAS_MOLES_SAVE_KEY) {
        mutableStateOf("")
    }
    var t by rememberSaveable(key = CALCULATOR_GAS_TEMPERATURE_SAVE_KEY) {
        mutableStateOf("298.15")
    }
    val result: Result<IdealGasResult>? = remember(p, v, n, t) {
        val raw = listOf(p, v, n, t)
        val invalidInput = invalidNumberInput<IdealGasResult>(p, v, n, t)
        val values = raw.map { value ->
            value.takeIf { it.isNotBlank() }?.let(::parseCalculatorNumber)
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
    var concentration by rememberSaveable(key = CALCULATOR_PH_CONCENTRATION_SAVE_KEY) {
        mutableStateOf("")
    }
    var phInput by rememberSaveable(key = CALCULATOR_PH_VALUE_SAVE_KEY) {
        mutableStateOf("")
    }
    val phResult = remember(concentration) {
        val value = parseCalculatorNumber(concentration)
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
        val value = parseCalculatorNumber(phInput)
        when {
            phInput.isBlank() -> null
            value == null -> Result.failure(IllegalArgumentException("请输入有效的 pH 数值"))
            else -> MoleCalculator.concentrationFromPh(value)
        }
    }
    concentrationResult?.getOrNull()?.let {
        ResultLine("[H⁺]", "${MoleCalculator.significant(it)} mol/L")
    }
    ModeHint("pH = -log₁₀[H⁺]；也可由 pH 反求氢离子浓度。两项可独立换算。")
    CalculationError(phResult?.takeIf { concentration.isNotBlank() })
    CalculationError(concentrationResult?.takeIf { phInput.isNotBlank() })
}

@Composable
private fun YieldPanel() {
    var actual by rememberSaveable(key = CALCULATOR_YIELD_ACTUAL_SAVE_KEY) {
        mutableStateOf("")
    }
    var theoretical by rememberSaveable(key = CALCULATOR_YIELD_THEORETICAL_SAVE_KEY) {
        mutableStateOf("")
    }
    val result: Result<Double>? = remember(actual, theoretical) {
        val invalidInput = invalidNumberInput<Double>(actual, theoretical)
        val a = parseCalculatorNumber(actual)
        val t = parseCalculatorNumber(theoretical)
        if (invalidInput != null) {
            invalidInput
        } else {
            if (a != null && t != null) MoleCalculator.percentYield(a, t) else null
        }
    }
    NumberField("实际产量", actual, { actual = it }, "g")
    NumberField("理论产量", theoretical, { theoretical = it }, "g")
    result?.getOrNull()?.let { ResultLine("产率", "${MoleCalculator.significant(it)}%") }
    if (actual.isBlank() || theoretical.isBlank()) {
        ModeHint("产率 = 实际产量 ÷ 理论产量 × 100%；两项均需填写。")
    }
    CalculationError(result)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimitingPanel() {
    var aMoles by rememberSaveable(key = CALCULATOR_LIMITING_A_MOLES_SAVE_KEY) {
        mutableStateOf("")
    }
    var aCoefficient by rememberSaveable(key = CALCULATOR_LIMITING_A_COEFFICIENT_SAVE_KEY) {
        mutableStateOf("1")
    }
    var bMoles by rememberSaveable(key = CALCULATOR_LIMITING_B_MOLES_SAVE_KEY) {
        mutableStateOf("")
    }
    var bCoefficient by rememberSaveable(key = CALCULATOR_LIMITING_B_COEFFICIENT_SAVE_KEY) {
        mutableStateOf("1")
    }
    val result: Result<LimitingReagentResult>? =
        remember(aMoles, aCoefficient, bMoles, bCoefficient) {
        val invalidInput =
            invalidNumberInput<LimitingReagentResult>(
                aMoles,
                aCoefficient,
                bMoles,
                bCoefficient,
            )
        val am = parseCalculatorNumber(aMoles)
        val ac = parseCalculatorNumber(aCoefficient)
        val bm = parseCalculatorNumber(bMoles)
        val bc = parseCalculatorNumber(bCoefficient)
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
    ModeHint("比较 n(A)/a 与 n(B)/b，较小者决定限制试剂和反应进度 ξ。")
    result?.getOrNull()?.let {
        ResultLine("限制试剂", it.limitingReagent)
        ResultLine("反应进度 ξ", "${MoleCalculator.significant(it.extent)} mol")
    }
    CalculationError(result)
}

@Composable
private fun MassPercentPanel() {
    var solute by rememberSaveable(key = CALCULATOR_MASS_PERCENT_SOLUTE_SAVE_KEY) {
        mutableStateOf("")
    }
    var solution by rememberSaveable(key = CALCULATOR_MASS_PERCENT_SOLUTION_SAVE_KEY) {
        mutableStateOf("")
    }
    val percent: Result<Double>? = remember(solute, solution) {
        val invalidInput = invalidNumberInput<Double>(solute, solution)
        val s = parseCalculatorNumber(solute)
        val total = parseCalculatorNumber(solution)
        if (invalidInput != null) {
            invalidInput
        } else {
            if (s != null && total != null) MoleCalculator.massPercent(s, total) else null
        }
    }
    NumberField("溶质质量", solute, { solute = it }, "g")
    NumberField("溶液总质量", solution, { solution = it }, "g")
    percent?.getOrNull()?.let { ResultLine("质量分数", "${MoleCalculator.significant(it)}%") }
    if (solute.isBlank() || solution.isBlank()) {
        ModeHint("质量分数 = 溶质质量 ÷ 溶液总质量 × 100%。")
    }
    CalculationError(percent)
}

@Composable
private fun PpmPanel() {
    var mg by rememberSaveable(key = CALCULATOR_PPM_MILLIGRAMS_SAVE_KEY) {
        mutableStateOf("")
    }
    var grams by rememberSaveable(key = CALCULATOR_PPM_SOLUTION_GRAMS_SAVE_KEY) {
        mutableStateOf("")
    }
    val ppm: Result<Double>? = remember(mg, grams) {
        val invalidInput = invalidNumberInput<Double>(mg, grams)
        val mass = parseCalculatorNumber(mg)
        val total = parseCalculatorNumber(grams)
        if (invalidInput != null) {
            invalidInput
        } else {
            if (mass != null && total != null) MoleCalculator.ppm(mass, total) else null
        }
    }
    NumberField("溶质质量", mg, { mg = it }, "mg")
    NumberField("溶液质量", grams, { grams = it }, "g")
    ppm?.getOrNull()?.let { ResultLine("质量分数 ppm", MoleCalculator.significant(it)) }
    if (mg.isBlank() || grams.isBlank()) {
        ModeHint("ppm = 溶质质量(mg) ÷ 溶液质量(kg)；输入溶液质量时自动按 1 g = 0.001 kg 换算。")
    }
    CalculationError(ppm)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConcentrationConversionPanel(
    formulaMass: String,
    calculatedMass: Double?,
    formulaMassIsManual: Boolean,
    onFormulaMassChange: (String) -> Unit,
    onUseFormulaMass: (() -> Unit)?,
) {
    var concentration by rememberSaveable(
        key = CALCULATOR_CONVERSION_CONCENTRATION_SAVE_KEY,
    ) {
        mutableStateOf("")
    }
    var massFraction by rememberSaveable(key = CALCULATOR_CONVERSION_FRACTION_SAVE_KEY) {
        mutableStateOf("")
    }
    var density by rememberSaveable(key = CALCULATOR_CONVERSION_DENSITY_SAVE_KEY) {
        mutableStateOf("1.0")
    }
    val result: Result<Double>? = remember(concentration, massFraction, density, formulaMass) {
        val invalidInput =
            invalidNumberInput<Double>(concentration, massFraction, density, formulaMass)
        if (invalidInput != null) {
            invalidInput
        } else {
            val c = parseCalculatorNumber(concentration)
            val w = parseCalculatorNumber(massFraction)
            val rho = parseCalculatorNumber(density)
            val mm = parseCalculatorNumber(formulaMass)
            when {
                c != null && w != null ->
                    Result.failure<Double>(
                        IllegalArgumentException(
                            "浓度 c 与质量分数 w 只填写一项，另一项留空作为未知量",
                        ),
                    )
                c == null && w != null && rho != null && mm != null ->
                    MoleCalculator.molarityFromMassFraction(w, rho, mm)
                c != null && w == null && rho != null && mm != null ->
                    MoleCalculator.massFractionFromMolarity(c, mm, rho)
                else -> null
            }
        }
    }
    FormulaMassAssist(
        formulaMass = formulaMass,
        calculatedMass = calculatedMass,
        isManual = formulaMassIsManual,
        onUseFormulaMass = onUseFormulaMass,
    )
    Text(
        "c = ρ × w × 10 / M；ρ 用 g/mL，w 用 %，c 用 mol/L。只填写一侧结果，另一侧留空。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NumberField("浓度 c", concentration, { concentration = it }, "mol/L", Modifier.weight(1f))
        NumberField("质量分数 w", massFraction, { massFraction = it }, "%", Modifier.weight(1f))
        NumberField("溶液密度 ρ", density, { density = it }, "g/mL", Modifier.weight(1f))
        NumberField("摩尔质量 M", formulaMass, onFormulaMassChange, "g/mol", Modifier.weight(1f))
    }
    result?.getOrNull()?.let { value ->
        if (concentration.isBlank()) {
            ResultLine("物质的量浓度 c", "${MoleCalculator.significant(value)} mol/L")
        } else {
            ResultLine("质量分数 w", "${MoleCalculator.significant(value)} %")
        }
    }
    if (concentration.isBlank() && massFraction.isBlank()) {
        ModeHint("在 c 与 w 中只填写一个已知量并留空另一个；ρ 与 M 必须可用。")
    }
    CalculationError(result)
}

@Composable
private fun ModeHint(message: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            Icons.Default.Info,
            contentDescription = null,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(15.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            message,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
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
    val invalid = value.isNotBlank() && parseCalculatorNumber(value) == null
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        isError = invalid,
        label = { Text(label) },
        suffix = if (unit.isBlank()) null else ({ Text(unit) }),
        supportingText = if (invalid) {
            {
                Text(
                    INVALID_FIELD_MESSAGE,
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                    },
                )
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next,
        ),
    )
}

@Composable
private fun ResultLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                modifier = Modifier.weight(0.46f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                value,
                modifier = Modifier.weight(0.54f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
            )
        }
    }
}

private const val CALCULATOR_MODE_SAVE_KEY = "calculator_mode_v1"
private const val CALCULATOR_FORMULA_MASS_SAVE_KEY = "calculator_formula_mass_v1"
private const val CALCULATOR_FORMULA_MASS_MANUAL_SAVE_KEY =
    "calculator_formula_mass_manual_v1"
private const val CALCULATOR_FORMULA_MASS_NOTICE_SAVE_KEY =
    "calculator_formula_mass_notice_v1"
private const val CALCULATOR_FORMULA_MASS_CONTEXT_SAVE_KEY =
    "calculator_formula_mass_context_v1"
private const val CALCULATOR_PANEL_GENERATION_SAVE_KEY = "calculator_panel_generation_v1"
private const val CALCULATOR_MASS_MOLE_MASS_SAVE_KEY = "calculator_mass_mole_mass_v1"
private const val CALCULATOR_MASS_MOLE_MOLES_SAVE_KEY = "calculator_mass_mole_moles_v1"
private const val CALCULATOR_PARTICLES_MOLES_SAVE_KEY = "calculator_particles_moles_v1"
private const val CALCULATOR_PARTICLES_COUNT_SAVE_KEY = "calculator_particles_count_v1"
private const val CALCULATOR_SOLUTION_MOLES_SAVE_KEY = "calculator_solution_moles_v1"
private const val CALCULATOR_SOLUTION_VOLUME_SAVE_KEY = "calculator_solution_volume_v1"
private const val CALCULATOR_SOLUTION_CONCENTRATION_SAVE_KEY =
    "calculator_solution_concentration_v1"
private const val CALCULATOR_SOLUTION_MASS_SAVE_KEY = "calculator_solution_mass_v1"
private const val CALCULATOR_DILUTION_C1_SAVE_KEY = "calculator_dilution_c1_v1"
private const val CALCULATOR_DILUTION_V1_SAVE_KEY = "calculator_dilution_v1_v1"
private const val CALCULATOR_DILUTION_C2_SAVE_KEY = "calculator_dilution_c2_v1"
private const val CALCULATOR_DILUTION_V2_SAVE_KEY = "calculator_dilution_v2_v1"
private const val CALCULATOR_GAS_PRESSURE_SAVE_KEY = "calculator_gas_pressure_v1"
private const val CALCULATOR_GAS_VOLUME_SAVE_KEY = "calculator_gas_volume_v1"
private const val CALCULATOR_GAS_MOLES_SAVE_KEY = "calculator_gas_moles_v1"
private const val CALCULATOR_GAS_TEMPERATURE_SAVE_KEY = "calculator_gas_temperature_v1"
private const val CALCULATOR_PH_CONCENTRATION_SAVE_KEY = "calculator_ph_concentration_v1"
private const val CALCULATOR_PH_VALUE_SAVE_KEY = "calculator_ph_value_v1"
private const val CALCULATOR_YIELD_ACTUAL_SAVE_KEY = "calculator_yield_actual_v1"
private const val CALCULATOR_YIELD_THEORETICAL_SAVE_KEY = "calculator_yield_theoretical_v1"
private const val CALCULATOR_LIMITING_A_MOLES_SAVE_KEY = "calculator_limiting_a_moles_v1"
private const val CALCULATOR_LIMITING_A_COEFFICIENT_SAVE_KEY =
    "calculator_limiting_a_coefficient_v1"
private const val CALCULATOR_LIMITING_B_MOLES_SAVE_KEY = "calculator_limiting_b_moles_v1"
private const val CALCULATOR_LIMITING_B_COEFFICIENT_SAVE_KEY =
    "calculator_limiting_b_coefficient_v1"
private const val CALCULATOR_MASS_PERCENT_SOLUTE_SAVE_KEY =
    "calculator_mass_percent_solute_v1"
private const val CALCULATOR_MASS_PERCENT_SOLUTION_SAVE_KEY =
    "calculator_mass_percent_solution_v1"
private const val CALCULATOR_PPM_MILLIGRAMS_SAVE_KEY = "calculator_ppm_milligrams_v1"
private const val CALCULATOR_PPM_SOLUTION_GRAMS_SAVE_KEY =
    "calculator_ppm_solution_grams_v1"
private const val CALCULATOR_CONVERSION_CONCENTRATION_SAVE_KEY =
    "calculator_conversion_concentration_v1"
private const val CALCULATOR_CONVERSION_FRACTION_SAVE_KEY =
    "calculator_conversion_fraction_v1"
private const val CALCULATOR_CONVERSION_DENSITY_SAVE_KEY =
    "calculator_conversion_density_v1"

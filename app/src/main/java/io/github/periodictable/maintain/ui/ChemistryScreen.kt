package io.github.periodictable.maintain.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.data.CompoundKind
import io.github.periodictable.maintain.data.CompoundReference
import io.github.periodictable.maintain.data.CompoundReferenceSearch
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.MolarMassCalculator
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChemistryScreen(
    compounds: List<CompoundReference>,
    elements: List<Element>,
    dataWarning: String?,
    onCalculateFormula: (String) -> Unit,
    onOpenCalculator: () -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var kindName by rememberSaveable { mutableStateOf<String?>(null) }
    val kind = kindName?.let { value ->
        CompoundKind.entries.firstOrNull { it.name == value }
    }
    val results = remember(compounds, query, kind) {
        CompoundReferenceSearch.filter(compounds, query, kind)
    }
    val focusManager = LocalFocusManager.current
    val largeText = usesLargeTextLayout(LocalDensity.current.fontScale)
    val headerColor = Color(0xFF073F3B)
    val headerContentColor = Color(0xFFF5FFFC)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        item(key = "chemistry-header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerColor)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!largeText) {
                        Icon(
                            Icons.Default.Science,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = Color(0xFFFFC857),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "化学物质与化学式",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = headerContentColor,
                            maxLines = if (largeText) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${compounds.size} 种常用有机与无机物质 · 离线索引",
                            style = MaterialTheme.typography.labelMedium,
                            color = headerContentColor.copy(alpha = 0.74f),
                        )
                    }
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(44.dp)
                            .background(headerContentColor.copy(alpha = 0.10f), RoundedCornerShape(8.dp)),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回周期表",
                            tint = headerContentColor,
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    placeholder = {
                        Text(
                            "搜索 H2O、乙醇、NaCl 或 C2H5OH",
                            color = headerContentColor.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = headerContentColor.copy(alpha = 0.80f),
                        )
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "清除化学式搜索",
                                    tint = headerContentColor.copy(alpha = 0.80f),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { focusManager.clearFocus() },
                    ),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = headerContentColor,
                        unfocusedTextColor = headerContentColor,
                        cursorColor = Color(0xFFFFC857),
                        focusedContainerColor = headerContentColor.copy(alpha = 0.12f),
                        unfocusedContainerColor = headerContentColor.copy(alpha = 0.10f),
                        focusedBorderColor = headerContentColor.copy(alpha = 0.82f),
                        unfocusedBorderColor = headerContentColor.copy(alpha = 0.34f),
                        focusedPlaceholderColor = headerContentColor.copy(alpha = 0.62f),
                        unfocusedPlaceholderColor = headerContentColor.copy(alpha = 0.62f),
                    ),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("H2O", "NaCl", "C2H5OH", "CH3COOH")) { formula ->
                        OutlinedButton(
                            onClick = {
                                query = formula
                                focusManager.clearFocus()
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, headerContentColor.copy(alpha = 0.34f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = headerContentColor,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                CompoundReferenceSearch.displayFormula(formula),
                                maxLines = 1,
                            )
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onOpenCalculator,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, headerContentColor.copy(alpha = 0.34f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = headerContentColor,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text("摩尔质量计算")
                        }
                    }
                }
            }
        }
        item(key = "chemistry-filters") {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    FilterChip(
                        selected = kind == null,
                        onClick = { kindName = null },
                        label = { Text("全部 ${compounds.size}") },
                        modifier = Modifier.heightIn(min = 34.dp),
                        colors = chemistryFilterColors(null),
                    )
                }
                items(CompoundKind.entries) { candidate ->
                    val count = compounds.count { it.kind == candidate }
                    FilterChip(
                        selected = kind == candidate,
                        onClick = {
                            kindName = if (kind == candidate) null else candidate.name
                        },
                        label = { Text("${candidate.displayName} $count") },
                        modifier = Modifier.heightIn(min = 34.dp),
                        colors = chemistryFilterColors(candidate),
                    )
                }
            }
        }
        if (dataWarning != null) {
            item(key = "chemistry-warning") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null)
                        Text(
                            dataWarning,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        item(key = "chemistry-context") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (query.isBlank()) {
                        "${results.size} 种化学物质"
                    } else {
                        "找到 ${results.size} 个结果"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (largeText) {
                    Text(
                        "有机物 · 无机物",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (results.isEmpty()) {
            item(key = "chemistry-empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Default.Science,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("没有找到匹配的化学物质", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "可以尝试元素符号、缩写、中文名称或英文名称。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(results, key = { it.id }) { compound ->
                CompoundCard(
                    compound = compound,
                    elements = elements,
                    onCalculateFormula = onCalculateFormula,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp),
                )
            }
        }
        item(key = "chemistry-note") {
            Text(
                "化学式表示组成，但同一分子式可能对应不同异构体。内容和安全提示用于学习检索，正式实验、医疗或工业使用应以权威资料为准。",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun chemistryFilterColors(kind: CompoundKind?) =
    FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surface,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = kind?.let { kindColor(it).copy(alpha = 0.18f) }
            ?: MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onSurface,
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompoundCard(
    compound: CompoundReference,
    elements: List<Element>,
    onCalculateFormula: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val molarMass = remember(compound.formula, elements) {
        MolarMassCalculator.calculate(compound.formula, elements).getOrNull()
    }
    val accent = kindColor(compound.kind)
    val formulaText = CompoundReferenceSearch.displayFormula(compound.formula)
    OutlinedCard(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.15f),
                    contentColor = accent,
                ) {
                    Text(
                        formulaText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        compound.nameZh,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        compound.nameEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        compound.kind.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (
                compound.molecularFormula.isNotBlank() &&
                compound.molecularFormula.lowercase(Locale.ROOT) !=
                compound.formula.lowercase(Locale.ROOT)
            ) {
                Text(
                    "分子式 ${CompoundReferenceSearch.displayFormula(compound.molecularFormula)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                compound.tags.forEach { tag ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Text(
                            tag,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            Text(compound.summary)
            Text(
                compound.phase,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("常见用途：${compound.commonUse}")
            if (compound.safetyNote.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        compound.safetyNote,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    molarMass?.let { "约 %.2f g/mol".format(Locale.ROOT, it.mass) }
                        ?: "摩尔质量待计算",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { onCalculateFormula(compound.formula) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text("计算摩尔质量")
                }
            }
        }
    }
}

private fun kindColor(kind: CompoundKind): Color = when (kind) {
    CompoundKind.INORGANIC -> Color(0xFF2F73CC)
    CompoundKind.ORGANIC -> Color(0xFF24885A)
}

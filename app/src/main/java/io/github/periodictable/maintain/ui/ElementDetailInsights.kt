@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package io.github.periodictable.maintain.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.data.CompoundKind
import io.github.periodictable.maintain.data.CompoundReference
import io.github.periodictable.maintain.data.CompoundReferenceSearch
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementExtendedProperties
import io.github.periodictable.maintain.data.ElementProperties
import io.github.periodictable.maintain.data.MolarMassCalculator

internal data class ElementInsight(
    val position: String,
    val shellSummary: String,
    val valenceSummary: String,
    val phaseSummary: String,
    val structureSummary: String,
    val abundanceSummary: String,
)

internal fun buildElementInsight(
    element: Element,
    properties: ElementProperties?,
    extended: ElementExtendedProperties?,
): ElementInsight {
    val shellSummary = element.electronShells
        .mapIndexed { index, count ->
            "${('K'.code + index).toChar()}:$count"
        }
        .joinToString(" · ")
    val structure = listOfNotNull(
        properties?.crystalSystem
            ?.takeIf { it.isNotBlank() }
            ?.let(::crystalSystemZh),
        properties?.structureType
            ?.takeIf { it.isNotBlank() }
            ?.let(::structureTypeZh),
    ).distinct().joinToString(" · ")
    val valenceSummary = listOfNotNull(
        extended?.valenceElectrons?.let { "价电子 $it" },
        properties?.oxidationStates
            ?.takeIf { it.isNotBlank() }
            ?.let { "常见氧化态 $it" },
    ).joinToString(" · ").ifBlank { "价电子与常见氧化态暂无可靠数据" }
    return ElementInsight(
        position = "${element.period} 周期 · ${element.groupDisplay} · ${element.blockDisplay}",
        shellSummary = shellSummary,
        valenceSummary = valenceSummary,
        phaseSummary = element.standardStateZh,
        structureSummary = structure.ifBlank { "暂无可靠晶体结构数据" },
        abundanceSummary = listOfNotNull(
            extended?.crustAbundance
                ?.takeIf { value -> value.isNotBlank() }
                ?.let { "地壳 ${abundanceZh(it)}" },
            extended?.oceanAbundance
                ?.takeIf { value -> value.isNotBlank() }
                ?.let { "海洋 ${abundanceZh(it)}" },
            extended?.humanAbundance
                ?.takeIf { value -> value.isNotBlank() }
                ?.let { "人体 ${abundanceZh(it)}" },
        ).take(3).joinToString(" · ").ifBlank { "暂无可靠丰度数据" },
    )
}

internal fun relatedCompoundsFor(
    element: Element,
    compounds: List<CompoundReference>,
    elements: List<Element>,
): List<CompoundReference> = compounds.mapNotNull { compound ->
    val atoms = MolarMassCalculator.calculate(compound.formula, elements).getOrNull()?.atoms
    compound.takeIf { atoms?.get(element.symbol) != null }
}.sortedWith(
    compareBy<CompoundReference> { it.kind.ordinal }
        .thenBy { it.nameZh },
)

@Composable
internal fun ElementInsightSection(
    element: Element,
    allElements: List<Element>,
    properties: ElementProperties?,
    extended: ElementExtendedProperties?,
) {
    val insight = buildElementInsight(element, properties, extended)
    DetailSection(
        index = DetailSectionKey.INSIGHT.index,
        title = "化学画像",
        subtitle = "把位置、电子结构、相态与丰度放在同一张速读面板",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Science,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InsightBadge("元素分类", element.category.displayName, element.category.color)
            InsightBadge("周期", "${element.period}", MaterialTheme.colorScheme.onSurfaceVariant)
            InsightBadge("区块", element.blockDisplay, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MiniPeriodicLocator(element, allElements)
        InsightRow("周期表位置", insight.position)
        InsightRow("电子层", insight.shellSummary)
        InsightRow("电子结构", insight.valenceSummary)
        InsightRow("标准相态", insight.phaseSummary)
        InsightRow("结构", insight.structureSummary)
        InsightRow("自然分布", insight.abundanceSummary)
    }
}

@Composable
private fun InsightBadge(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier
            .background(accent.copy(alpha = 0.10f), RoundedCornerShape(7.dp))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(7.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(accent, androidx.compose.foundation.shape.CircleShape),
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
            Text(
                value,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InsightRow(label: String, value: String) {
    val stacked = usesLargeTextLayout(LocalDensity.current.fontScale) || value.length > 28
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                label,
                modifier = Modifier.weight(0.31f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                value,
                modifier = Modifier.weight(0.69f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun MiniPeriodicLocator(element: Element, allElements: List<Element>) {
    val accent = element.category.color
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .background(
                MaterialTheme.colorScheme.surfaceContainerLow,
                RoundedCornerShape(8.dp),
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                RoundedCornerShape(8.dp),
            )
            .padding(8.dp),
    ) {
        val neutralCell = MaterialTheme.colorScheme.outlineVariant
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val cellWidth = size.width / 18f
            val cellHeight = size.height / 9f
            val cellWidthPx = cellWidth * 0.82f
            val cellHeightPx = cellHeight * 0.72f
            allElements.forEach { candidate ->
                val isSelected = candidate.atomicNumber == element.atomicNumber
                val color = if (isSelected) accent else candidate.category.color
                val left = (candidate.gridColumn - 1) * cellWidth + (cellWidth - cellWidthPx) / 2f
                val top = (candidate.gridRow - 1) * cellHeight + (cellHeight - cellHeightPx) / 2f
                drawRoundRect(
                    color = color.copy(alpha = if (isSelected) 0.92f else 0.24f),
                    topLeft = Offset(left, top),
                    size = Size(cellWidthPx, cellHeightPx),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
                if (isSelected) {
                    drawRoundRect(
                        color = neutralCell,
                        topLeft = Offset(left, top),
                        size = Size(cellWidthPx, cellHeightPx),
                        cornerRadius = CornerRadius(1.5.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(
                        color = accent.copy(alpha = 0.22f),
                        radius = 8.dp.toPx(),
                        center = Offset(left + cellWidthPx / 2f, top + cellHeightPx / 2f),
                    )
                }
            }
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(2.dp),
            shape = RoundedCornerShape(6.dp),
            color = accent.copy(alpha = 0.14f),
            contentColor = accent,
        ) {
            Text(
                "${element.symbol} · 周期 ${element.period} · ${element.groupDisplay}",
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun RelatedCompoundsSection(
    element: Element,
    compounds: List<CompoundReference>,
    elements: List<Element>,
    onCalculateFormula: (String) -> Unit,
) {
    val related = relatedCompoundsFor(element, compounds, elements)
    DetailSection(
        index = DetailSectionKey.COMPOUNDS.index,
        title = "相关化合物",
        subtitle = "从本地 72 项化学物质索引中按元素组成匹配",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Science,
    ) {
        if (related.isEmpty()) {
            Text(
                "当前离线索引中没有包含 ${element.symbol} 的已验证化学式。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@DetailSection
        }
        Text(
            "找到 ${related.size} 项。点击化学式可直接进入摩尔质量计算。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        related.take(8).forEach { compound ->
            RelatedCompoundRow(compound, onCalculateFormula)
        }
        if (related.size > 8) {
            Text(
                "其余 ${related.size - 8} 项可在“化学”页继续搜索。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RelatedCompoundRow(
    compound: CompoundReference,
    onCalculateFormula: (String) -> Unit,
) {
    val accent = when (compound.kind) {
        CompoundKind.INORGANIC -> MaterialTheme.colorScheme.onSurface
        CompoundKind.ORGANIC -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            CompoundReferenceSearch.displayFormula(compound.formula),
            modifier = Modifier.weight(0.3f),
            color = accent,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Column(modifier = Modifier.weight(0.7f)) {
            Text(
                compound.nameZh,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                compound.kind.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = { onCalculateFormula(compound.formula) }) {
            Text("计算")
        }
    }
}

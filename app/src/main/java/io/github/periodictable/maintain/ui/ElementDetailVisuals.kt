package io.github.periodictable.maintain.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
internal fun ElementSampleImage(
    image: ElementImage?,
    element: Element,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    overlayAccent: Color? = null,
) {
    val context = LocalContext.current
    val assetPath = image?.assetPath.orEmpty()
    var bitmap by remember(assetPath) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(assetPath) {
        bitmap = withContext(Dispatchers.IO) {
            assetPath.takeIf { it.isNotBlank() }?.let { path ->
                runCatching {
                    context.assets.open(path).use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = "${element.nameZh}元素样品或结构图像",
            modifier = modifier,
            contentScale = contentScale,
        )
    } else {
        ProceduralElementBackdrop(element, modifier, overlayAccent)
    }
}

@Composable
private fun ProceduralElementBackdrop(
    element: Element,
    modifier: Modifier,
    overlayAccent: Color?,
) {
    val accent = overlayAccent ?: element.category.color
    Canvas(
        modifier = modifier.background(
            Brush.linearGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF18222B),
                    0.42f to accent.copy(alpha = 0.72f),
                    1f to Color(0xFF090C11),
                ),
            ),
        ),
    ) {
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    0.42f to accent.copy(alpha = 0.22f),
                    0.72f to Color.White.copy(alpha = 0.08f),
                    1f to Color.Transparent,
                ),
                start = Offset(0f, size.height * 0.18f),
                end = Offset(size.width, size.height * 0.82f),
            ),
        )
        repeat(7) { index ->
            val y = size.height * (0.12f + index * 0.135f)
            drawLine(
                color = if (index % 2 == 0) {
                    accent.copy(alpha = 0.16f + index * 0.012f)
                } else {
                    Color.White.copy(alpha = 0.045f)
                },
                start = Offset(-size.width * 0.18f, y),
                end = Offset(size.width * 1.16f, y - size.height * 0.28f),
                strokeWidth = (8f + index * 2.5f).dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        repeat(24) { index ->
            val x = size.width * (0.08f + (index * 0.173f) % 0.9f)
            val y = size.height * (0.08f + (index * 0.117f) % 0.84f)
            drawCircle(
                color = Color.White.copy(alpha = 0.12f + (index % 4) * 0.035f),
                radius = (0.45f + index % 3 * 0.28f).dp.toPx(),
                center = Offset(x, y),
            )
        }
    }
}

internal enum class ElectronVisualizationKind {
    SUBSHELL_OCCUPANCY,
}

internal data class ElectronVisualizationSemantics(
    val kind: ElectronVisualizationKind,
    val description: String,
)

internal fun electronVisualizationSemantics(): ElectronVisualizationSemantics =
    ElectronVisualizationSemantics(
        kind = ElectronVisualizationKind.SUBSHELL_OCCUPANCY,
        description = "电子亚层占据矩阵；只编码主量子层、亚层容量与自旋槽位，" +
            "不绘制或暗示电子沿经典轨道运动。",
    )

internal enum class ElectronOccupancyIssue {
    INVALID_ATOMIC_NUMBER,
    SHELL_TOTAL_MISMATCH,
    SUBSHELL_TOTAL_MISMATCH,
    SHELL_CAPACITY_EXCEEDED,
    SUBSHELL_CAPACITY_EXCEEDED,
}

internal data class ElectronOccupancyAudit(
    val atomicNumber: Int,
    val shellElectronCount: Int,
    val subshellElectronCount: Int,
    val issues: List<ElectronOccupancyIssue>,
) {
    val isConsistent: Boolean
        get() = issues.isEmpty()
}

internal fun auditElectronOccupancy(
    atomicNumber: Int,
    shells: List<Int>,
    subshells: List<OrbitalSubshell>,
): ElectronOccupancyAudit {
    val shellElectronCount = shells.sumOf { it }
    val subshellElectronCount = subshells.sumOf { it.occupancy }
    val issues = buildList {
        if (atomicNumber !in 1..118) {
            add(ElectronOccupancyIssue.INVALID_ATOMIC_NUMBER)
        }
        if (shells.isNotEmpty() && shellElectronCount != atomicNumber) {
            add(ElectronOccupancyIssue.SHELL_TOTAL_MISMATCH)
        }
        if (subshells.isNotEmpty() && subshellElectronCount != atomicNumber) {
            add(ElectronOccupancyIssue.SUBSHELL_TOTAL_MISMATCH)
        }
        if (shells.withIndex().any { (index, occupancy) ->
                occupancy < 0 || occupancy > principalShellCapacity(index + 1)
            }
        ) {
            add(ElectronOccupancyIssue.SHELL_CAPACITY_EXCEEDED)
        }
        if (subshells.any { it.occupancy !in 0..it.capacity }) {
            add(ElectronOccupancyIssue.SUBSHELL_CAPACITY_EXCEEDED)
        }
    }
    return ElectronOccupancyAudit(
        atomicNumber = atomicNumber,
        shellElectronCount = shellElectronCount,
        subshellElectronCount = subshellElectronCount,
        issues = issues,
    )
}

internal data class ShellOccupancyRow(
    val principalQuantumNumber: Int,
    val label: String,
    val subshells: List<OrbitalSubshell>,
    val electronCount: Int,
    val capacity: Int,
    val reportedShellElectronCount: Int?,
)

internal fun electronShellOccupancyRows(
    shells: List<Int>,
    subshells: List<OrbitalSubshell>,
): List<ShellOccupancyRow> {
    val maxPrincipal = maxOf(
        shells.size,
        subshells.maxOfOrNull { it.principalQuantumNumber } ?: 0,
    )
    if (maxPrincipal <= 0) return emptyList()
    val grouped = subshells.groupBy { it.principalQuantumNumber }
    return (1..maxPrincipal).map { principal ->
        val rowSubshells = grouped[principal].orEmpty()
        ShellOccupancyRow(
            principalQuantumNumber = principal,
            label = principalShellLabel(principal),
            subshells = rowSubshells,
            electronCount = rowSubshells.sumOf { it.occupancy },
            capacity = principalShellCapacity(principal),
            reportedShellElectronCount = shells.getOrNull(principal - 1),
        )
    }
}

@Composable
internal fun ElectronShellDiagram(
    shells: List<Int>,
    atomicNumber: Int,
    neutronCount: Int?,
    accent: Color,
    modifier: Modifier = Modifier,
    electronConfiguration: String = "",
) {
    val configuration = remember(electronConfiguration, shells, atomicNumber) {
        resolveOrbitalConfiguration(electronConfiguration, shells, atomicNumber)
    }
    val orbitalConfiguration = configuration.subshells
    val shellRows = remember(shells, orbitalConfiguration) {
        electronShellOccupancyRows(shells, orbitalConfiguration)
    }
    val audit = remember(shells, orbitalConfiguration, atomicNumber) {
        auditElectronOccupancy(atomicNumber, shells, orbitalConfiguration)
    }
    val totalElectrons = audit.subshellElectronCount
    val isFallback = configuration.source != OrbitalConfigurationSource.CONFIGURATION
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val fallbackText = when (configuration.source) {
        OrbitalConfigurationSource.ELECTRON_SHELLS ->
            "电子排布配置缺失或不一致；当前按各主壳层电子数生成回退估计。"
        OrbitalConfigurationSource.AUFBAU ->
            "电子排布配置缺失或不一致，且主壳层数据无法校验；当前为按原子序数生成的 Aufbau 回退估计。"
        OrbitalConfigurationSource.UNAVAILABLE -> "没有可用于生成亚层占据的电子数据。"
        OrbitalConfigurationSource.CONFIGURATION -> ""
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = buildString {
                    append("电子亚层占据表，质子数 $atomicNumber，电子数 $totalElectrons。")
                    append("图示不绘制经典轨道或电子运动轨迹。")
                    if (neutronCount != null) append("中子数约 $neutronCount。")
                    if (isFallback) append("当前包含回退估计。")
                    if (!audit.isConsistent) append("电子总数一致性校验未通过。")
                    orbitalConfiguration.forEach { subshell ->
                        append(
                            "${subshell.label} 占据 ${subshell.occupancy}/${subshell.capacity}，" +
                                "${orbitalSpinText(subshell.occupancy, subshell.capacity)}；",
                        )
                    }
                }
            },
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "电子占据矩阵",
                    color = accent,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "行：K-Q 主层；列：s / p / d / f；数值为占据数 / 容量",
                    color = onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Z $atomicNumber · $totalElectrons e",
                    color = accent,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (audit.isConsistent) "总数校验通过" else "总数校验异常",
                    color = if (audit.isConsistent) {
                        Color(0xFF63D6A1)
                    } else {
                        Color(0xFFE9A23B)
                    },
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        if (shellRows.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                shellRows.forEach { row ->
                    val shellColor = electronShellColor(row.principalQuantumNumber - 1, accent)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = row.label,
                            color = shellColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = row.electronCount.toString(),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(
                                    shellColor.copy(alpha = 0.16f),
                                    RoundedCornerShape(2.dp),
                                ),
                        ) {
                            val fill = (row.electronCount.toFloat() / row.capacity)
                                .coerceIn(0f, 1f)
                            if (fill > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fill)
                                        .height(4.dp)
                                        .background(shellColor, RoundedCornerShape(2.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (isFallback || !audit.isConsistent) {
            val validationText = buildString {
                if (isFallback) append(fallbackText)
                if (!audit.isConsistent) {
                    if (isNotEmpty()) append(" ")
                    append(
                        "校验：主壳层合计 ${audit.shellElectronCount}，亚层合计 " +
                            "${audit.subshellElectronCount}，质子数 ${audit.atomicNumber}。",
                    )
                    audit.issues.forEach { issue ->
                        append(" ${electronOccupancyIssueLabel(issue)}。")
                    }
                }
            }
            Text(
                text = validationText,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Color(0xFFE9A23B).copy(alpha = 0.12f),
                        RoundedCornerShape(5.dp),
                    )
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                color = Color(0xFFB87412),
                style = MaterialTheme.typography.labelSmall,
            )
        }
        if (shellRows.isEmpty()) {
            Text(
                text = "没有可核对的壳层或亚层占据数据。",
                color = onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accent.copy(alpha = 0.07f), RoundedCornerShape(5.dp))
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "壳层",
                    modifier = Modifier.width(48.dp),
                    color = onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
                ORBITAL_LETTERS.forEach { orbital ->
                    Text(
                        text = orbital.toString(),
                        modifier = Modifier.weight(1f),
                        color = onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            shellRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.width(48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = row.label,
                            color = electronShellColor(row.principalQuantumNumber - 1, accent),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${row.electronCount} e",
                            color = onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        )
                    }
                    ORBITAL_LETTERS.forEach { orbital ->
                        OrbitalOccupancyCell(
                            subshell = row.subshells.firstOrNull { it.orbital == orbital },
                            principal = row.principalQuantumNumber,
                            orbital = orbital,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        Text(
            text = if (configuration.source == OrbitalConfigurationSource.CONFIGURATION) {
                "依据 ${electronConfiguration.trim()}；箭头只表示同一亚层内各轨道槽位的 Hund 自旋排布，" +
                    "不表示空间轨道形状或电子运行轨迹。"
            } else {
                "当前显示回退估计，不作为权威电子排布；未绘制经典轨道或电子运动轨迹。"
            },
            color = onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

private fun electronOccupancyIssueLabel(issue: ElectronOccupancyIssue): String = when (issue) {
    ElectronOccupancyIssue.INVALID_ATOMIC_NUMBER -> "原子序数超出 1-118"
    ElectronOccupancyIssue.SHELL_TOTAL_MISMATCH -> "主壳层电子合计不等于质子数"
    ElectronOccupancyIssue.SUBSHELL_TOTAL_MISMATCH -> "亚层电子合计不等于质子数"
    ElectronOccupancyIssue.SHELL_CAPACITY_EXCEEDED -> "主壳层电子数超过该层容量"
    ElectronOccupancyIssue.SUBSHELL_CAPACITY_EXCEEDED -> "亚层占据数超过容量"
}

@Composable
private fun OrbitalOccupancyCell(
    subshell: OrbitalSubshell?,
    principal: Int,
    orbital: Char,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val background = if (subshell == null) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.48f)
    } else {
        accent.copy(alpha = 0.10f)
    }
    Box(
        modifier = modifier
            .padding(horizontal = 2.dp)
            .height(54.dp)
            .background(background, RoundedCornerShape(4.dp))
            .border(
                width = 1.dp,
                color = if (subshell == null) {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
                } else {
                    accent.copy(alpha = 0.24f)
                },
                shape = RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 3.dp, vertical = 4.dp)
            .semantics {
                contentDescription = if (subshell == null) {
                    "${principal}$orbital 亚层无占据电子"
                } else {
                    "${subshell.label} 亚层，${subshell.occupancy} 个电子，容量 " +
                        "${subshell.capacity}，自旋槽位 " +
                        orbitalSpinText(subshell.occupancy, subshell.capacity)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$principal$orbital",
                color = if (subshell == null) onSurfaceVariant.copy(alpha = 0.52f) else onSurface,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (subshell == null) {
                Text(
                    text = "—",
                    color = onSurfaceVariant.copy(alpha = 0.46f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            } else {
                Text(
                    text = "${subshell.occupancy}/${subshell.capacity}",
                    color = accent,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = orbitalSpinText(subshell.occupancy, subshell.capacity),
                    color = onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                    maxLines = 1,
                )
            }
        }
    }
}

internal data class OrbitalSubshell(
    val principalQuantumNumber: Int,
    val orbital: Char,
    val occupancy: Int,
    val capacity: Int,
) {
    val label: String
        get() = "$principalQuantumNumber${orbital.lowercaseChar()}"
}

internal enum class OrbitalConfigurationIssue {
    INVALID_ATOMIC_NUMBER,
    MISSING_CONFIGURATION,
    UNKNOWN_NOBLE_GAS_CORE,
    MALFORMED_CONFIGURATION,
    DUPLICATE_SUBSHELL,
    OVER_CAPACITY,
    ELECTRON_COUNT_MISMATCH,
}

internal enum class OrbitalConfigurationSource {
    CONFIGURATION,
    ELECTRON_SHELLS,
    AUFBAU,
    UNAVAILABLE,
}

internal data class OrbitalConfigurationParseResult(
    val subshells: List<OrbitalSubshell>,
    val expectedElectronCount: Int,
    val parsedElectronCount: Int,
    val issue: OrbitalConfigurationIssue?,
) {
    val isValid: Boolean
        get() = issue == null
}

internal data class OrbitalConfigurationResolution(
    val subshells: List<OrbitalSubshell>,
    val source: OrbitalConfigurationSource,
    val expectedElectronCount: Int,
    val parsedElectronCount: Int,
    val issue: OrbitalConfigurationIssue?,
)

internal fun parseOrbitalConfiguration(
    configuration: String,
    atomicNumber: Int,
): OrbitalConfigurationParseResult {
    if (atomicNumber !in 1..118) {
        return OrbitalConfigurationParseResult(
            subshells = emptyList(),
            expectedElectronCount = atomicNumber,
            parsedElectronCount = 0,
            issue = OrbitalConfigurationIssue.INVALID_ATOMIC_NUMBER,
        )
    }
    val compact = configuration.substringBefore('(').trim()
    if (compact.isBlank()) {
        return OrbitalConfigurationParseResult(
            subshells = emptyList(),
            expectedElectronCount = atomicNumber,
            parsedElectronCount = 0,
            issue = OrbitalConfigurationIssue.MISSING_CONFIGURATION,
        )
    }
    val expanded = expandNobleGasCore(compact)
        ?: return OrbitalConfigurationParseResult(
            subshells = emptyList(),
            expectedElectronCount = atomicNumber,
            parsedElectronCount = 0,
            issue = OrbitalConfigurationIssue.UNKNOWN_NOBLE_GAS_CORE,
        )
    val tokens = expanded.trim().split(WHITESPACE).filter { it.isNotBlank() }
    if (tokens.isEmpty()) {
        return OrbitalConfigurationParseResult(
            subshells = emptyList(),
            expectedElectronCount = atomicNumber,
            parsedElectronCount = 0,
            issue = OrbitalConfigurationIssue.MALFORMED_CONFIGURATION,
        )
    }
    val merged = linkedMapOf<Pair<Int, Char>, OrbitalSubshell>()
    tokens.forEach { token ->
        val match = ORBITAL_TOKEN.matchEntire(token)
        if (match == null) {
            return OrbitalConfigurationParseResult(
                subshells = sortedSubshells(merged.values),
                expectedElectronCount = atomicNumber,
                parsedElectronCount = merged.values.sumOf { it.occupancy },
                issue = OrbitalConfigurationIssue.MALFORMED_CONFIGURATION,
            )
        }
        val principal = match.groupValues[1].toIntOrNull()
        if (principal == null) {
            return OrbitalConfigurationParseResult(
                subshells = sortedSubshells(merged.values),
                expectedElectronCount = atomicNumber,
                parsedElectronCount = merged.values.sumOf { it.occupancy },
                issue = OrbitalConfigurationIssue.MALFORMED_CONFIGURATION,
            )
        }
        val orbital = match.groupValues[2].lowercase().first()
        val capacity = orbitalCapacity(orbital)
        val electrons = match.groupValues[3].toIntOrNull()
        if (capacity <= 0 || electrons == null || electrons <= 0) {
            return OrbitalConfigurationParseResult(
                subshells = sortedSubshells(merged.values),
                expectedElectronCount = atomicNumber,
                parsedElectronCount = merged.values.sumOf { it.occupancy },
                issue = OrbitalConfigurationIssue.MALFORMED_CONFIGURATION,
            )
        }
        if (electrons > capacity) {
            return OrbitalConfigurationParseResult(
                subshells = sortedSubshells(merged.values),
                expectedElectronCount = atomicNumber,
                parsedElectronCount = merged.values.sumOf { it.occupancy },
                issue = OrbitalConfigurationIssue.OVER_CAPACITY,
            )
        }
        val key = principal to orbital
        if (merged.containsKey(key)) {
            return OrbitalConfigurationParseResult(
                subshells = sortedSubshells(merged.values),
                expectedElectronCount = atomicNumber,
                parsedElectronCount = merged.values.sumOf { it.occupancy },
                issue = OrbitalConfigurationIssue.DUPLICATE_SUBSHELL,
            )
        }
        merged[key] = OrbitalSubshell(
            principalQuantumNumber = principal,
            orbital = orbital,
            occupancy = electrons,
            capacity = capacity,
        )
    }
    val subshells = sortedSubshells(merged.values)
    val parsedElectronCount = subshells.sumOf { it.occupancy }
    return OrbitalConfigurationParseResult(
        subshells = subshells,
        expectedElectronCount = atomicNumber,
        parsedElectronCount = parsedElectronCount,
        issue = if (parsedElectronCount == atomicNumber) {
            null
        } else {
            OrbitalConfigurationIssue.ELECTRON_COUNT_MISMATCH
        },
    )
}

internal fun resolveOrbitalConfiguration(
    configuration: String,
    shells: List<Int>,
    atomicNumber: Int,
): OrbitalConfigurationResolution {
    val parsed = parseOrbitalConfiguration(configuration, atomicNumber)
    if (parsed.isValid) {
        return OrbitalConfigurationResolution(
            subshells = parsed.subshells,
            source = OrbitalConfigurationSource.CONFIGURATION,
            expectedElectronCount = parsed.expectedElectronCount,
            parsedElectronCount = parsed.parsedElectronCount,
            issue = null,
        )
    }
    val canUseShells = canInferOrbitalConfigurationFromShells(shells, atomicNumber)
    val fallback = inferOrbitalConfiguration(shells, atomicNumber)
    val source = when {
        fallback.isEmpty() -> OrbitalConfigurationSource.UNAVAILABLE
        canUseShells -> OrbitalConfigurationSource.ELECTRON_SHELLS
        else -> OrbitalConfigurationSource.AUFBAU
    }
    return OrbitalConfigurationResolution(
        subshells = fallback,
        source = source,
        expectedElectronCount = parsed.expectedElectronCount,
        parsedElectronCount = parsed.parsedElectronCount,
        issue = parsed.issue,
    )
}

internal fun canInferOrbitalConfigurationFromShells(
    shells: List<Int>,
    atomicNumber: Int,
): Boolean {
    if (atomicNumber !in 1..118 || shells.isEmpty() || shells.size > 7) return false
    if (shells.any { it < 0 } || shells.sumOf { it } != atomicNumber) return false
    return shells.withIndex().all { (index, electronCount) ->
        electronCount <= principalShellCapacity(index + 1)
    }
}

internal fun inferOrbitalConfiguration(
    shells: List<Int>,
    atomicNumber: Int,
): List<OrbitalSubshell> {
    if (canInferOrbitalConfigurationFromShells(shells, atomicNumber)) {
        return buildList {
            shells.forEachIndexed { shellIndex, rawElectronCount ->
                var remaining = rawElectronCount.coerceAtLeast(0)
                val principal = shellIndex + 1
                ORBITAL_LETTERS.forEach { orbital ->
                    if (remaining <= 0) return@forEach
                    val capacity = orbitalCapacity(orbital)
                    val occupancy = minOf(remaining, capacity)
                    add(
                        OrbitalSubshell(
                            principalQuantumNumber = principal,
                            orbital = orbital,
                            occupancy = occupancy,
                            capacity = capacity,
                        ),
                    )
                    remaining -= occupancy
                }
            }
        }.let(::sortedSubshells)
    }
    var remaining = atomicNumber.coerceAtLeast(0)
    val result = mutableListOf<OrbitalSubshell>()
    for (label in AUFBAU_SUBSHELL_LABELS) {
        if (remaining <= 0) break
        val principal = label.first().digitToInt()
        val orbital = label.last().lowercaseChar()
        val capacity = orbitalCapacity(orbital)
        val occupancy = minOf(remaining, capacity)
        if (occupancy > 0) {
            result += OrbitalSubshell(
                principalQuantumNumber = principal,
                orbital = orbital,
                occupancy = occupancy,
                capacity = capacity,
            )
        }
        remaining -= occupancy
    }
    return sortedSubshells(result)
}

internal fun orbitalCapacity(orbital: Char): Int = when (orbital.lowercaseChar()) {
    's' -> 2
    'p' -> 6
    'd' -> 10
    'f' -> 14
    'g' -> 18
    else -> 0
}

internal fun orbitalSlotOccupancies(occupancy: Int, capacity: Int): List<Int> {
    val orbitalCount = capacity.coerceAtLeast(0) / 2
    if (orbitalCount == 0) return emptyList()
    val electrons = occupancy.coerceIn(0, capacity)
    val singlyOccupied = minOf(electrons, orbitalCount)
    val paired = electrons - singlyOccupied
    return List(orbitalCount) { index ->
        when {
            index < paired -> 2
            index < singlyOccupied -> 1
            else -> 0
        }
    }
}

internal fun orbitalSpinText(occupancy: Int, capacity: Int): String =
    orbitalSlotOccupancies(occupancy, capacity)
        .joinToString(separator = "") { slot ->
            when (slot) {
                2 -> "↑↓"
                1 -> "↑"
                else -> "·"
            }
        }

private fun sortedSubshells(subshells: Collection<OrbitalSubshell>): List<OrbitalSubshell> =
    subshells.sortedWith(
        compareBy<OrbitalSubshell> { it.principalQuantumNumber }
            .thenBy { orbitalOrder(it.orbital) },
    )

private fun principalShellCapacity(principal: Int): Int = when (principal) {
    1 -> 2
    2 -> 8
    3 -> 18
    else -> 32
}

private fun expandNobleGasCore(configuration: String): String? {
    if (!configuration.startsWith('[')) return configuration
    val closeIndex = configuration.indexOf(']')
    if (closeIndex <= 1) return null
    val coreSymbol = configuration.substring(1, closeIndex)
    val core = NOBLE_GAS_ORBITAL_CONFIGURATIONS.entries
        .firstOrNull { (symbol, _) -> symbol.equals(coreSymbol, ignoreCase = true) }
        ?.value
        ?: return null
    val remainder = configuration.substring(closeIndex + 1).trim()
    return "$core $remainder".trim()
}

private fun principalShellLabel(principal: Int): String = when (principal) {
    1 -> "K"
    2 -> "L"
    3 -> "M"
    4 -> "N"
    5 -> "O"
    6 -> "P"
    7 -> "Q"
    else -> principal.toString()
}

private fun orbitalOrder(orbital: Char): Int = when (orbital.lowercaseChar()) {
    's' -> 0
    'p' -> 1
    'd' -> 2
    'f' -> 3
    'g' -> 4
    else -> 5
}

private val ORBITAL_TOKEN = Regex("""([1-9])([spdfg])(\d{1,2})""", RegexOption.IGNORE_CASE)
private val WHITESPACE = Regex("""\s+""")
private val ORBITAL_LETTERS = listOf('s', 'p', 'd', 'f')
private val AUFBAU_SUBSHELL_LABELS = listOf(
    "1s", "2s", "2p", "3s", "3p", "4s", "3d", "4p",
    "5s", "4d", "5p", "6s", "4f", "5d", "6p",
    "7s", "5f", "6d", "7p",
)
private val NOBLE_GAS_ORBITAL_CONFIGURATIONS = mapOf(
    "He" to "1s2",
    "Ne" to "1s2 2s2 2p6",
    "Ar" to "1s2 2s2 2p6 3s2 3p6",
    "Kr" to "1s2 2s2 2p6 3s2 3p6 4s2 3d10 4p6",
    "Xe" to "1s2 2s2 2p6 3s2 3p6 4s2 3d10 4p6 5s2 4d10 5p6",
    "Rn" to "1s2 2s2 2p6 3s2 3p6 4s2 3d10 4p6 5s2 4d10 5p6 " +
        "6s2 4f14 5d10 6p6",
)

/**
 * A single-hue opacity ladder. Shells are distinguished by depth, not by hue,
 * which keeps the electron diagram monochrome like the rest of the detail page.
 */
internal fun electronShellColor(index: Int, base: Color): Color {
    val alpha = ELECTRON_SHELL_ALPHA[Math.floorMod(index, ELECTRON_SHELL_ALPHA.size)]
    return base.copy(alpha = alpha)
}

private val ELECTRON_SHELL_ALPHA = listOf(
    1f, 0.90f, 0.78f, 0.66f, 0.56f, 0.48f, 0.42f,
)

@Composable
internal fun PhaseVisual(
    standardState: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val phase = phaseKind(standardState)
    Box(
        modifier = modifier
            .size(84.dp)
            .background(
                color = accent.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp),
            )
            .semantics {
                contentDescription = "${translateChemistryText(standardState)}相态示意"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(12.dp)) {
            val drawWidth = size.width
            val drawHeight = size.height
            val positions = when (phase) {
                PhaseKind.GAS -> listOf(
                    Offset(size.width * 0.2f, size.height * 0.25f),
                    Offset(size.width * 0.7f, size.height * 0.2f),
                    Offset(size.width * 0.45f, size.height * 0.55f),
                    Offset(size.width * 0.82f, size.height * 0.72f),
                    Offset(size.width * 0.22f, size.height * 0.82f),
                )
                PhaseKind.LIQUID -> listOf(
                    Offset(size.width * 0.27f, size.height * 0.38f),
                    Offset(size.width * 0.65f, size.height * 0.34f),
                    Offset(size.width * 0.46f, size.height * 0.58f),
                    Offset(size.width * 0.75f, size.height * 0.68f),
                    Offset(size.width * 0.3f, size.height * 0.76f),
                )
                PhaseKind.SOLID -> buildList {
                    repeat(3) { row ->
                        repeat(3) { column ->
                            add(
                                Offset(
                                    drawWidth * (0.22f + column * 0.28f),
                                    drawHeight * (0.22f + row * 0.28f),
                                ),
                            )
                        }
                    }
                }
                PhaseKind.UNKNOWN -> emptyList()
            }
            if (phase == PhaseKind.SOLID) {
                positions.forEachIndexed { index, point ->
                    val column = index % 3
                    val row = index / 3
                    if (column < 2) {
                        drawLine(
                            color = accent.copy(alpha = 0.42f),
                            start = point,
                            end = positions[index + 1],
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                    if (row < 2) {
                        drawLine(
                            color = accent.copy(alpha = 0.42f),
                            start = point,
                            end = positions[index + 3],
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                }
            }
            positions.forEachIndexed { index, point ->
                drawCircle(
                    color = accent.copy(alpha = if (phase == PhaseKind.UNKNOWN) 0.35f else 0.95f),
                    radius = if (phase == PhaseKind.GAS) 2.4.dp.toPx() else 3.dp.toPx(),
                    center = point,
                )
            }
        }
    }
}

internal enum class CrystalProjectionMode {
    ATOMIC_MOTIF,
    AXIS_ONLY,
    UNSUPPORTED,
}

internal fun crystalProjectionMode(
    kind: CrystalKind,
    motif: LatticeMotif,
): CrystalProjectionMode = when {
    kind == CrystalKind.UNKNOWN || motif == LatticeMotif.GENERIC ->
        CrystalProjectionMode.UNSUPPORTED
    motif == LatticeMotif.CUBIC_LATTICE ||
        motif == LatticeMotif.GENERIC_TETRAGONAL ||
        motif == LatticeMotif.GENERIC_ORTHORHOMBIC ||
        motif == LatticeMotif.GENERIC_TRIGONAL ||
        motif == LatticeMotif.GENERIC_MONOCLINIC ||
        motif == LatticeMotif.GENERIC_TRICLINIC ||
        motif == LatticeMotif.HEXAGONAL_LATTICE ->
        CrystalProjectionMode.AXIS_ONLY
    else -> CrystalProjectionMode.ATOMIC_MOTIF
}

@Composable
internal fun CrystalCellDiagram(
    crystalSystem: String,
    structureType: String = "",
    accent: Color,
    standardState: String = "",
    modifier: Modifier = Modifier,
) {
    val declaredKind = crystalKind(crystalSystem)
    val structureMotif = latticeMotif(structureType)
    val kind = if (declaredKind == CrystalKind.UNKNOWN) {
        crystalKindForMotif(structureMotif)
    } else {
        declaredKind
    }
    val motif = preferredLatticeMotif(kind, structureType)
    val projectionMode = crystalProjectionMode(kind, motif)
    val drawable = projectionMode != CrystalProjectionMode.UNSUPPORTED
    val nonSolidStandardState = phaseKind(standardState) == PhaseKind.GAS ||
        phaseKind(standardState) == PhaseKind.LIQUID
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val structureLabel = latticeMotifLabel(motif)
    val systemLabel = crystalSystemLabel(kind)
    val referencePhase = structureType.contains("reference phase", ignoreCase = true) ||
        structureType.contains("allotrope-dependent", ignoreCase = true) ||
        nonSolidStandardState
    val glow = 0.20f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp, max = 320.dp)
            .background(
                brush = Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                ),
                shape = RoundedCornerShape(8.dp),
            )
            .border(1.dp, accent.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
            .semantics {
                contentDescription = when {
                    !drawable -> "暂无可用晶系或结构原型，未绘制虚构晶胞"
                    referencePhase ->
                        "${systemLabel}${structureLabel}，参考相，不代表唯一标准状态结构"
                    projectionMode == CrystalProjectionMode.AXIS_ONLY ->
                        "${systemLabel}${structureLabel}，仅显示晶胞轴与顶点，不补绘原子位置"
                    else -> "${systemLabel}${structureLabel}，理想化原子原型示意"
                }
            },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = 0.09f),
                            Color.Transparent,
                            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.18f),
                        ),
                    ),
                ),
        )
        Canvas(
            Modifier
                .fillMaxSize()
                .padding(start = 18.dp, top = 78.dp, end = 18.dp, bottom = 52.dp),
        ) {
            if (!drawable) {
                return@Canvas
            }
            if (motif == LatticeMotif.HEXAGONAL_CLOSE_PACKED) {
                drawHexagonalClosePackedCell(accent, onSurface, glow)
                return@Canvas
            }
            if (motif == LatticeMotif.HEXAGONAL_LATTICE) {
                drawHexagonalLatticeCell(accent)
                return@Canvas
            }
            if (motif == LatticeMotif.GRAPHITE) {
                drawGraphiteCell(accent, onSurface, glow)
                return@Canvas
            }
            if (motif == LatticeMotif.GENERIC_TRIGONAL) {
                drawHexagonalLatticeCell(accent)
                return@Canvas
            }
            if (motif in GENERIC_PARALLELEPIPED_MOTIFS) {
                drawGenericCell(motif, accent)
                return@Canvas
            }
            if (motif == LatticeMotif.RHOMBOHEDRAL) {
                drawRhombohedralCell(accent, onSurface, glow, drawAtoms = true)
                return@Canvas
            }
            val atomRadius = 4.2.dp.toPx()
            val projectedCell = projectedCellGeometry(
                motif = motif,
                canvasWidth = size.width,
                canvasHeight = size.height,
                padding = 12.dp.toPx() + atomRadius,
            )
            if (projectedCell.vertices.size != 8) return@Canvas
            val points = projectedCell.vertices
            val a = points[0]
            val b = points[1]
            val c = points[2]
            val d = points[3]
            val e = points[4]
            val f = points[5]
            val g = points[6]
            val h = points[7]
            val front = Path().apply {
                moveTo(a.x, a.y)
                lineTo(b.x, b.y)
                lineTo(f.x, f.y)
                lineTo(e.x, e.y)
                close()
            }
            val top = Path().apply {
                moveTo(a.x, a.y)
                lineTo(b.x, b.y)
                lineTo(d.x, d.y)
                lineTo(c.x, c.y)
                close()
            }
            drawPath(front, accent.copy(alpha = 0.045f))
            drawPath(top, accent.copy(alpha = 0.085f))
            CRYSTAL_CELL_EDGES.forEach { (startIndex, endIndex) ->
                drawLine(
                    color = accent.copy(alpha = 0.78f),
                    start = points[startIndex],
                    end = points[endIndex],
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            if (projectionMode == CrystalProjectionMode.AXIS_ONLY) {
                return@Canvas
            }

            val sites = cubicLatticeSites(motif)
            if (motif == LatticeMotif.DIAMOND) {
                val projected = sites.map { site ->
                    projectedCell.pointAt(site.x, site.y, site.z)
                }
                diamondTetrahedralBondIndices(sites).forEach { (startIndex, endIndex) ->
                    drawLine(
                        color = accent.copy(alpha = 0.34f),
                        start = projected[startIndex],
                        end = projected[endIndex],
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            sites
                .mapIndexed { index, site ->
                    val point = projectedCell.pointAt(site.x, site.y, site.z)
                    index to (site to point)
                }
                .sortedBy { (_, pair) -> pair.second.y }
                .forEach { (_, pair) ->
                    val (site, point) = pair
                    val radius = when (site.role) {
                        LatticeSiteRole.CORNER -> 3.6.dp.toPx()
                        LatticeSiteRole.FACE -> 4.dp.toPx()
                        LatticeSiteRole.INTERIOR -> atomRadius
                    }
                    drawCellAtom(
                        center = point,
                        fill = accent,
                        outline = onSurface,
                        radius = radius,
                        glow = glow * 0.72f,
                        glowColor = accent,
                        dashedOutline = motif == LatticeMotif.DIAMOND &&
                            site.role == LatticeSiteRole.INTERIOR,
                    )
                }
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = structureLabel,
                    color = if (drawable) accent else onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (drawable) {
                    Text(
                        text = systemLabel,
                        color = onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        text = when (projectionMode) {
                            CrystalProjectionMode.ATOMIC_MOTIF -> "原子原型 · 理想化投影"
                            CrystalProjectionMode.AXIS_ONLY -> "仅轴 / 顶点 · 未补绘原子"
                            CrystalProjectionMode.UNSUPPORTED -> ""
                        },
                        color = if (projectionMode == CrystalProjectionMode.AXIS_ONLY) {
                            Color(0xFFE9A23B)
                        } else {
                            accent
                        },
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            if (drawable) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = crystalAxisLegend(kind, motif),
                        color = onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.End,
                    )
                    Text(
                        text = when {
                            referencePhase && nonSolidStandardState ->
                                "低温参考相 · 非标准态"
                            referencePhase -> "参考相 · 理想化示意"
                            else -> translateChemistryText(standardState)
                        },
                        color = if (referencePhase) {
                            Color(0xFFE9A23B)
                        } else {
                            onSurfaceVariant
                        },
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
        if (drawable) {
            LatticeLegend(motif, accent)
            Text(
                text = latticeCaption(motif),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                color = onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
            )
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHighest
                            .copy(alpha = 0.72f),
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "暂无可用晶系或结构原型\n未绘制虚构晶胞",
                    color = onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.LatticeLegend(
    motif: LatticeMotif,
    accent: Color,
) {
    val labels = when (motif) {
        LatticeMotif.SIMPLE_CUBIC -> listOf("角点" to accent)
        LatticeMotif.BODY_CENTERED -> listOf(
            "角点" to accent,
            "体心" to accent.copy(alpha = 0.58f),
        )
        LatticeMotif.BODY_CENTERED_TETRAGONAL -> listOf(
            "角点" to accent,
            "体心" to accent.copy(alpha = 0.58f),
        )
        LatticeMotif.FACE_CENTERED -> listOf(
            "角点" to accent,
            "面心" to accent.copy(alpha = 0.58f),
        )
        LatticeMotif.RHOMBOHEDRAL -> listOf("晶胞顶点" to accent)
        LatticeMotif.DIAMOND -> listOf(
            "晶胞原子" to accent,
            "四面体键" to accent.copy(alpha = 0.48f),
        )
        LatticeMotif.HEXAGONAL_CLOSE_PACKED -> listOf(
            "密堆积原子" to accent,
        )
        LatticeMotif.GRAPHITE -> listOf(
            "上层" to accent,
            "下层" to accent.copy(alpha = 0.42f),
        )
        LatticeMotif.GENERIC,
        LatticeMotif.CUBIC_LATTICE,
        LatticeMotif.GENERIC_TETRAGONAL,
        LatticeMotif.GENERIC_ORTHORHOMBIC,
        LatticeMotif.GENERIC_TRIGONAL,
        LatticeMotif.GENERIC_MONOCLINIC,
        LatticeMotif.GENERIC_TRICLINIC,
        LatticeMotif.HEXAGONAL_LATTICE,
        -> emptyList()
    }
    if (labels.isEmpty()) return
    Row(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 12.dp, bottom = 30.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        labels.forEach { (label, color) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(color, androidx.compose.foundation.shape.CircleShape),
                )
                Text(
                    text = label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

internal fun crystalAxisLegend(kind: CrystalKind, motif: LatticeMotif): String = when {
    motif == LatticeMotif.RHOMBOHEDRAL -> "a = b = c · α = β = γ ≠ 90°"
    motif == LatticeMotif.HEXAGONAL_CLOSE_PACKED ||
        motif == LatticeMotif.HEXAGONAL_LATTICE ||
        motif == LatticeMotif.GRAPHITE -> "a = b ≠ c · γ = 120°"
    kind == CrystalKind.CUBIC -> "a = b = c · α = β = γ = 90°"
    kind == CrystalKind.TETRAGONAL -> "a = b ≠ c · α = β = γ = 90°"
    kind == CrystalKind.HEXAGONAL -> "a = b ≠ c · γ = 120°"
    kind == CrystalKind.ORTHORHOMBIC -> "a, b, c · α = β = γ = 90°"
    kind == CrystalKind.TRIGONAL -> "a = b ≠ c · α = β = 90°，γ = 120°"
    kind == CrystalKind.MONOCLINIC -> "a, b, c；α = γ = 90°，β ≠ 90°"
    kind == CrystalKind.TRICLINIC -> "a, b, c；α ≠ β ≠ γ ≠ 90°"
    else -> "轴系待定"
}

private fun DrawScope.drawHexagonalLatticeCell(accent: Color) {
    val center = Offset(size.width * 0.5f, size.height * 0.43f)
    val radiusX = size.width * 0.29f
    val radiusY = size.height * 0.24f
    val vertices = (0 until 6).map { index ->
        val angle = Math.PI / 3.0 * index - Math.PI / 2.0
        Offset(
            center.x + cos(angle).toFloat() * radiusX,
            center.y + sin(angle).toFloat() * radiusY,
        )
    }
    val dash = PathEffect.dashPathEffect(
        floatArrayOf(4.dp.toPx(), 3.dp.toPx()),
    )
    vertices.indices.forEach { index ->
        drawLine(
            color = accent.copy(alpha = 0.78f),
            start = vertices[index],
            end = vertices[(index + 1) % vertices.size],
            strokeWidth = 1.35.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    drawCircle(
        color = accent.copy(alpha = 0.30f),
        radius = radiusX * 0.46f,
        center = center,
        style = Stroke(
            width = 1.dp.toPx(),
            pathEffect = dash,
        ),
    )
    val axisEndX = center + Offset(radiusX * 0.88f, 0f)
    val axisEndA = center + Offset(
        cos(Math.toRadians(-150.0)).toFloat() * radiusX * 0.88f,
        sin(Math.toRadians(-150.0)).toFloat() * radiusY * 0.88f,
    )
    listOf(axisEndX, axisEndA).forEach { endpoint ->
        drawLine(
            color = accent.copy(alpha = 0.46f),
            start = center,
            end = endpoint,
            strokeWidth = 1.dp.toPx(),
            pathEffect = dash,
        )
    }
    val cAxisTop = center + Offset(0f, -size.height * 0.34f)
    val cAxisBottom = center + Offset(0f, size.height * 0.34f)
    drawLine(
        color = Color(0xFFF0B44C).copy(alpha = 0.72f),
        start = cAxisTop,
        end = cAxisBottom,
        strokeWidth = 1.1.dp.toPx(),
        pathEffect = dash,
    )
    listOf(cAxisTop, cAxisBottom).forEach { endpoint ->
        drawCircle(
            color = Color(0xFFF0B44C).copy(alpha = 0.95f),
            radius = 2.2.dp.toPx(),
            center = endpoint,
        )
    }
}

internal data class HexagonalClosePackedGeometry(
    val top: List<Offset>,
    val bottom: List<Offset>,
    val topCenter: Offset,
    val bottomCenter: Offset,
    val middleAtoms: List<Offset>,
) {
    val atomCenters: List<Offset>
        get() = top + bottom + middleAtoms + listOf(topCenter, bottomCenter)
}

internal fun hexagonalClosePackedCellGeometry(
    canvasWidth: Float,
    canvasHeight: Float,
    padding: Float,
): HexagonalClosePackedGeometry {
    val top = (0 until 6).map { index ->
        val angle = Math.PI / 3.0 * index - Math.PI / 2.0
        Offset(
            x = cos(angle).toFloat(),
            y = sin(angle).toFloat() * 0.38f,
        )
    }
    val verticalHeight = 1.58f
    val bottom = top.map { point -> point + Offset(0f, verticalHeight) }
    val topCenter = Offset.Zero
    val bottomCenter = Offset(0f, verticalHeight)
    val middleAtoms = listOf(
        Offset(-0.43f, verticalHeight * 0.5f + 0.04f),
        Offset(0.43f, verticalHeight * 0.5f + 0.04f),
        Offset(0f, verticalHeight * 0.5f - 0.24f),
    )
    val rawAtoms = top + bottom + middleAtoms + listOf(topCenter, bottomCenter)
    val fit = fitProjectedPoints(
        points = rawAtoms,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        padding = padding,
    )
    return HexagonalClosePackedGeometry(
        top = top.map(fit::map),
        bottom = bottom.map(fit::map),
        topCenter = fit.map(topCenter),
        bottomCenter = fit.map(bottomCenter),
        middleAtoms = middleAtoms.map(fit::map),
    )
}

private fun DrawScope.drawHexagonalClosePackedCell(
    accent: Color,
    onSurface: Color,
    glow: Float,
) {
    val atomRadius = 4.2.dp.toPx()
    val geometry = hexagonalClosePackedCellGeometry(
        canvasWidth = size.width,
        canvasHeight = size.height,
        padding = 12.dp.toPx() + atomRadius,
    )
    val top = geometry.top
    val bottom = geometry.bottom
    val edges = buildList {
        top.indices.forEach { index ->
            add(top[index] to top[(index + 1) % top.size])
            add(bottom[index] to bottom[(index + 1) % bottom.size])
            add(top[index] to bottom[index])
        }
    }
    edges.forEach { (start, end) ->
        drawLine(
            color = accent.copy(alpha = 0.8f),
            start = start,
            end = end,
            strokeWidth = 1.3.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    geometry.atomCenters.forEach { point ->
        drawCellAtom(point, accent, onSurface, atomRadius, glow * 0.72f, accent)
    }
}

private fun DrawScope.drawGraphiteCell(accent: Color, onSurface: Color, glow: Float) {
    val radiusX = 1f
    val radiusY = 0.84f
    val rawLower = honeycombLayerGeometry(
        center = Offset.Zero,
        radiusX = radiusX,
        radiusY = radiusY,
    )
    val rawUpper = honeycombLayerGeometry(
        center = graphiteAbLayerOffset(radiusX, radiusY),
        radiusX = radiusX,
        radiusY = radiusY,
    )
    val fitted = fitGraphiteLayers(
        lower = rawLower,
        upper = rawUpper,
        canvasWidth = size.width,
        canvasHeight = size.height,
        padding = 12.dp.toPx() + 3.dp.toPx(),
    )
    drawGraphiteLayer(
        geometry = fitted.lower,
        accent = accent.copy(alpha = 0.38f),
        onSurface = onSurface,
        glow = glow * 0.45f,
        dashed = true,
    )
    drawGraphiteLayer(
        geometry = fitted.upper,
        accent = accent,
        onSurface = onSurface,
        glow = glow * 0.72f,
        dashed = false,
    )
    val layerDash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))
    val guideX = size.width * 0.9f
    listOf(-1f, 1f).forEach { direction ->
        drawLine(
            color = accent.copy(alpha = 0.22f),
            start = Offset(guideX + direction * 4.dp.toPx(), size.height * 0.36f),
            end = Offset(guideX + direction * 4.dp.toPx(), size.height * 0.64f),
            strokeWidth = 0.8.dp.toPx(),
            pathEffect = layerDash,
        )
    }
}

private fun DrawScope.drawGraphiteLayer(
    geometry: HoneycombGeometry,
    accent: Color,
    onSurface: Color,
    glow: Float,
    dashed: Boolean,
) {
    val bondEffect = if (dashed) {
        PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
    } else {
        null
    }
    geometry.bonds.forEach { (start, end) ->
        drawLine(
            color = accent.copy(alpha = if (dashed) 0.52f else 0.72f),
            start = start,
            end = end,
            strokeWidth = if (dashed) 0.9.dp.toPx() else 1.15.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = bondEffect,
        )
    }
    geometry.atomCenters.forEach { point ->
        drawCellAtom(
            center = point,
            fill = accent,
            outline = onSurface.copy(alpha = if (dashed) 0.48f else 0.9f),
            radius = if (dashed) 2.25.dp.toPx() else 2.75.dp.toPx(),
            glow = glow,
            glowColor = accent,
        )
    }
}

internal data class ProjectedPointFit(
    val points: List<Offset>,
    val scale: Float,
    val translation: Offset,
) {
    fun map(point: Offset): Offset = Offset(
        x = point.x * scale + translation.x,
        y = point.y * scale + translation.y,
    )
}

internal fun fitProjectedPoints(
    points: List<Offset>,
    canvasWidth: Float,
    canvasHeight: Float,
    padding: Float,
): ProjectedPointFit {
    if (points.isEmpty()) {
        return ProjectedPointFit(emptyList(), scale = 1f, translation = Offset.Zero)
    }
    val safeWidth = canvasWidth.coerceAtLeast(1f)
    val safeHeight = canvasHeight.coerceAtLeast(1f)
    val maxPadding = minOf(safeWidth, safeHeight) * 0.45f
    val safePadding = padding.coerceIn(0f, maxPadding)
    val availableWidth = (safeWidth - safePadding * 2f).coerceAtLeast(1f)
    val availableHeight = (safeHeight - safePadding * 2f).coerceAtLeast(1f)
    val minX = points.minOf { it.x }
    val maxX = points.maxOf { it.x }
    val minY = points.minOf { it.y }
    val maxY = points.maxOf { it.y }
    val spanX = maxX - minX
    val spanY = maxY - minY
    val scaleX = if (spanX > 0.001f) availableWidth / spanX else Float.POSITIVE_INFINITY
    val scaleY = if (spanY > 0.001f) availableHeight / spanY else Float.POSITIVE_INFINITY
    val uniformScale = minOf(scaleX, scaleY).takeIf { it.isFinite() } ?: 1f
    val sourceCenter = Offset(
        x = (minX + maxX) * 0.5f,
        y = (minY + maxY) * 0.5f,
    )
    val targetCenter = Offset(safeWidth * 0.5f, safeHeight * 0.5f)
    val translation = targetCenter - sourceCenter * uniformScale
    return ProjectedPointFit(
        points = points.map { point -> point * uniformScale + translation },
        scale = uniformScale,
        translation = translation,
    )
}

internal data class ProjectedCellGeometry(
    val vertices: List<Offset>,
    val origin: Offset,
    val scale: Float,
) {
    fun pointAt(x: Float, y: Float, z: Float): Offset {
        if (vertices.size != 8) return origin
        val originPoint = vertices[4]
        val xAxis = vertices[5] - originPoint
        val yAxis = vertices[0] - originPoint
        val zAxis = vertices[6] - originPoint
        return Offset(
            x = originPoint.x + xAxis.x * x + yAxis.x * y + zAxis.x * z,
            y = originPoint.y + xAxis.y * x + yAxis.y * y + zAxis.y * z,
        )
    }
}

internal fun projectedCellGeometry(
    motif: LatticeMotif,
    canvasWidth: Float,
    canvasHeight: Float,
    padding: Float,
): ProjectedCellGeometry {
    val safeWidth = canvasWidth.coerceAtLeast(1f)
    val safeHeight = canvasHeight.coerceAtLeast(1f)
    val basis = when (motif) {
        LatticeMotif.CUBIC_LATTICE,
        LatticeMotif.SIMPLE_CUBIC,
        LatticeMotif.BODY_CENTERED,
        LatticeMotif.FACE_CENTERED,
        LatticeMotif.DIAMOND,
        -> CellBasis(
            xAxis = Offset(safeWidth * 0.38f, 0f),
            yAxis = Offset(0f, -safeHeight * 0.62f),
            zAxis = Offset(safeWidth * 0.26f, -safeHeight * 0.18f),
        )
        LatticeMotif.BODY_CENTERED_TETRAGONAL -> CellBasis(
            xAxis = Offset(safeWidth * 0.36f, 0f),
            yAxis = Offset(0f, -safeHeight * 0.72f),
            zAxis = Offset(safeWidth * 0.26f, -safeHeight * 0.18f),
        )
        LatticeMotif.GENERIC_TETRAGONAL -> CellBasis(
            xAxis = Offset(safeWidth * 0.36f, 0f),
            yAxis = Offset(0f, -safeHeight * 0.64f),
            zAxis = Offset(safeWidth * 0.26f, -safeHeight * 0.18f),
        )
        LatticeMotif.GENERIC_ORTHORHOMBIC -> CellBasis(
            xAxis = Offset(safeWidth * 0.44f, 0f),
            yAxis = Offset(0f, -safeHeight * 0.60f),
            zAxis = Offset(safeWidth * 0.20f, -safeHeight * 0.19f),
        )
        LatticeMotif.GENERIC_MONOCLINIC -> CellBasis(
            xAxis = Offset(safeWidth * 0.42f, 0f),
            yAxis = Offset(safeWidth * 0.20f, -safeHeight * 0.62f),
            zAxis = Offset(safeWidth * 0.24f, -safeHeight * 0.18f),
        )
        LatticeMotif.GENERIC_TRICLINIC -> CellBasis(
            xAxis = Offset(safeWidth * 0.42f, safeHeight * 0.05f),
            yAxis = Offset(safeWidth * 0.24f, -safeHeight * 0.60f),
            zAxis = Offset(safeWidth * 0.25f, -safeHeight * 0.22f),
        )
        LatticeMotif.RHOMBOHEDRAL -> {
            val axisLength = minOf(safeWidth, safeHeight) * 0.54f
            val axisAngles = listOf(
                Math.toRadians(-68.0),
                Math.toRadians(-102.0),
                Math.toRadians(-154.0),
            )
            CellBasis(
                xAxis = Offset(
                    cos(axisAngles[0]).toFloat() * axisLength,
                    sin(axisAngles[0]).toFloat() * axisLength,
                ),
                yAxis = Offset(
                    cos(axisAngles[1]).toFloat() * axisLength,
                    sin(axisAngles[1]).toFloat() * axisLength,
                ),
                zAxis = Offset(
                    cos(axisAngles[2]).toFloat() * axisLength,
                    sin(axisAngles[2]).toFloat() * axisLength,
                ),
            )
        }
        else -> return ProjectedCellGeometry(emptyList(), Offset.Zero, 1f)
    }
    fun point(x: Float, y: Float, z: Float): Offset = Offset(
        x = basis.xAxis.x * x + basis.yAxis.x * y + basis.zAxis.x * z,
        y = basis.xAxis.y * x + basis.yAxis.y * y + basis.zAxis.y * z,
    )
    val rawVertices = listOf(
        point(0f, 1f, 0f),
        point(1f, 1f, 0f),
        point(0f, 1f, 1f),
        point(1f, 1f, 1f),
        point(0f, 0f, 0f),
        point(1f, 0f, 0f),
        point(0f, 0f, 1f),
        point(1f, 0f, 1f),
    )
    val fit = fitProjectedPoints(rawVertices, safeWidth, safeHeight, padding)
    return ProjectedCellGeometry(
        vertices = fit.points,
        origin = fit.map(Offset.Zero),
        scale = fit.scale,
    )
}

private data class CellBasis(
    val xAxis: Offset,
    val yAxis: Offset,
    val zAxis: Offset,
)

private val GENERIC_PARALLELEPIPED_MOTIFS = setOf(
    LatticeMotif.GENERIC_TETRAGONAL,
    LatticeMotif.GENERIC_ORTHORHOMBIC,
    LatticeMotif.GENERIC_MONOCLINIC,
    LatticeMotif.GENERIC_TRICLINIC,
)

private val CRYSTAL_CELL_EDGES = listOf(
    0 to 1, 0 to 2, 0 to 4,
    1 to 3, 1 to 5,
    2 to 3, 2 to 6,
    3 to 7,
    4 to 5, 4 to 6,
    5 to 7, 6 to 7,
)

private fun DrawScope.drawProjectedCellEdges(
    vertices: List<Offset>,
    accent: Color,
) {
    CRYSTAL_CELL_EDGES.forEach { (start, end) ->
        drawLine(
            color = accent.copy(alpha = 0.76f),
            start = vertices[start],
            end = vertices[end],
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawRhombohedralCell(
    accent: Color,
    onSurface: Color,
    glow: Float,
    drawAtoms: Boolean,
) {
    val geometry = projectedCellGeometry(
        motif = LatticeMotif.RHOMBOHEDRAL,
        canvasWidth = size.width,
        canvasHeight = size.height,
        padding = 12.dp.toPx() + 4.2.dp.toPx(),
    )
    if (geometry.vertices.size != 8) return
    drawProjectedCellEdges(geometry.vertices, accent)
    if (drawAtoms) {
        val cornerFill = Color(0xFFA8B8C8)
        geometry.vertices.forEach { vertex ->
            drawCellAtom(vertex, cornerFill, onSurface, 4.2.dp.toPx(), glow, accent)
        }
    }
    val arcRadius = minOf(
        18.dp.toPx(),
        geometry.origin.x,
        geometry.origin.y,
    ).coerceAtLeast(3.dp.toPx())
    drawArc(
        color = accent.copy(alpha = 0.55f),
        startAngle = -154f,
        sweepAngle = 52f,
        useCenter = false,
        topLeft = Offset(
            geometry.origin.x - arcRadius,
            geometry.origin.y - arcRadius,
        ),
        size = Size(arcRadius * 2f, arcRadius * 2f),
        style = Stroke(
            width = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
        ),
    )
}

private fun DrawScope.drawGenericCell(
    motif: LatticeMotif,
    accent: Color,
) {
    val geometry = projectedCellGeometry(
        motif = motif,
        canvasWidth = size.width,
        canvasHeight = size.height,
        padding = 12.dp.toPx(),
    )
    if (geometry.vertices.size != 8) return
    drawProjectedCellEdges(geometry.vertices, accent)
}

internal data class HoneycombGeometry(
    val bonds: List<Pair<Offset, Offset>>,
    val atomCenters: List<Offset>,
)

internal data class GraphiteLayersGeometry(
    val lower: HoneycombGeometry,
    val upper: HoneycombGeometry,
)

internal fun fitGraphiteLayers(
    lower: HoneycombGeometry,
    upper: HoneycombGeometry,
    canvasWidth: Float,
    canvasHeight: Float,
    padding: Float,
): GraphiteLayersGeometry {
    val allPoints = lower.atomCenters + upper.atomCenters
    if (allPoints.isEmpty()) {
        return GraphiteLayersGeometry(lower, upper)
    }
    val fit = fitProjectedPoints(
        points = allPoints,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        padding = padding,
    )
    fun transform(geometry: HoneycombGeometry): HoneycombGeometry = HoneycombGeometry(
        bonds = geometry.bonds.map { (start, end) -> fit.map(start) to fit.map(end) },
        atomCenters = geometry.atomCenters.map(fit::map),
    )
    return GraphiteLayersGeometry(
        lower = transform(lower),
        upper = transform(upper),
    )
}

internal fun graphiteAbLayerOffset(radiusX: Float, radiusY: Float): Offset =
    Offset(
        x = radiusX * sqrt(3f) / 2f,
        y = radiusY / 2f,
    )

/**
 * Builds four edge-sharing hexagons in two staggered rows. Bonds are deduplicated,
 * so shared edges are never painted twice.
 */
internal fun honeycombLayerGeometry(
    center: Offset,
    radiusX: Float,
    radiusY: Float,
): HoneycombGeometry {
    val horizontalStep = sqrt(3f) * radiusX
    val cellCenters = buildList {
        for (row in 0..1) {
            for (column in 0..1) {
                add(
                    Offset(
                        x = center.x + (column + row * 0.5f) * horizontalStep,
                        y = center.y + row * radiusY * 1.5f,
                    ),
                )
            }
        }
    }.let { rawCenters ->
        val averageX = rawCenters.sumOf { it.x.toDouble() }.toFloat() / rawCenters.size
        val averageY = rawCenters.sumOf { it.y.toDouble() }.toFloat() / rawCenters.size
        rawCenters.map { point -> point + Offset(center.x - averageX, center.y - averageY) }
    }
    val bonds = mutableListOf<Pair<Offset, Offset>>()
    val seenBonds = mutableSetOf<String>()
    cellCenters.forEach { cellCenter ->
        val vertices = (0 until 6).map { index ->
            val angle = Math.toRadians(30.0 + index * 60.0)
            Offset(
                x = cellCenter.x + cos(angle).toFloat() * radiusX,
                y = cellCenter.y + sin(angle).toFloat() * radiusY,
            )
        }
        vertices.indices.forEach { index ->
            val start = vertices[index]
            val end = vertices[(index + 1) % vertices.size]
            val startKey = "${start.x.roundToInt()}:${start.y.roundToInt()}"
            val endKey = "${end.x.roundToInt()}:${end.y.roundToInt()}"
            val bondKey = if (startKey < endKey) "$startKey|$endKey" else "$endKey|$startKey"
            if (seenBonds.add(bondKey)) bonds += start to end
        }
    }
    val atoms = bonds
        .flatMap { (start, end) -> listOf(start, end) }
        .distinctBy { point -> point.x.roundToInt() to point.y.roundToInt() }
    return HoneycombGeometry(bonds = bonds, atomCenters = atoms)
}

private fun DrawScope.drawCellAtom(
    center: Offset,
    fill: Color,
    outline: Color,
    radius: Float,
    glow: Float,
    glowColor: Color,
    dashedOutline: Boolean = false,
) {
    drawCircle(
        color = glowColor.copy(alpha = glow * 0.38f),
        radius = radius * 2.2f,
        center = center,
    )
    drawCircle(color = fill, radius = radius, center = center)
    drawCircle(
        color = outline.copy(alpha = 0.95f),
        radius = radius,
        center = center,
        style = Stroke(
            width = 1.3.dp.toPx(),
            pathEffect = if (dashedOutline) {
                PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 2.dp.toPx()))
            } else {
                null
            },
        ),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.52f),
        radius = radius * 0.3f,
        center = center - Offset(radius * 0.3f, radius * 0.3f),
    )
}

internal fun preferredLatticeMotif(
    kind: CrystalKind,
    structureType: String,
): LatticeMotif {
    val parsed = if (structureType.isBlank()) {
        LatticeMotif.GENERIC
    } else {
        latticeMotif(structureType)
    }
    if (parsed != LatticeMotif.GENERIC && latticeMotifCompatible(kind, parsed)) {
        return parsed
    }
    return when (kind) {
        CrystalKind.CUBIC -> LatticeMotif.CUBIC_LATTICE
        CrystalKind.HEXAGONAL -> LatticeMotif.HEXAGONAL_LATTICE
        CrystalKind.TETRAGONAL -> LatticeMotif.GENERIC_TETRAGONAL
        CrystalKind.ORTHORHOMBIC -> LatticeMotif.GENERIC_ORTHORHOMBIC
        CrystalKind.TRIGONAL -> LatticeMotif.GENERIC_TRIGONAL
        CrystalKind.MONOCLINIC -> LatticeMotif.GENERIC_MONOCLINIC
        CrystalKind.TRICLINIC -> LatticeMotif.GENERIC_TRICLINIC
        CrystalKind.UNKNOWN -> LatticeMotif.GENERIC
    }
}

internal fun latticeMotifCompatible(kind: CrystalKind, motif: LatticeMotif): Boolean =
    when (motif) {
        LatticeMotif.CUBIC_LATTICE -> kind == CrystalKind.CUBIC
        LatticeMotif.GENERIC_TETRAGONAL -> kind == CrystalKind.TETRAGONAL
        LatticeMotif.GENERIC_ORTHORHOMBIC -> kind == CrystalKind.ORTHORHOMBIC
        LatticeMotif.GENERIC_TRIGONAL -> kind == CrystalKind.TRIGONAL
        LatticeMotif.GENERIC_MONOCLINIC -> kind == CrystalKind.MONOCLINIC
        LatticeMotif.GENERIC_TRICLINIC -> kind == CrystalKind.TRICLINIC
        LatticeMotif.HEXAGONAL_LATTICE -> kind == CrystalKind.HEXAGONAL
        LatticeMotif.HEXAGONAL_CLOSE_PACKED ->
            kind == CrystalKind.HEXAGONAL || kind == CrystalKind.TRIGONAL
        LatticeMotif.GRAPHITE -> kind == CrystalKind.HEXAGONAL
        LatticeMotif.SIMPLE_CUBIC,
        LatticeMotif.FACE_CENTERED,
        LatticeMotif.DIAMOND,
        -> kind == CrystalKind.CUBIC
        LatticeMotif.BODY_CENTERED -> kind == CrystalKind.CUBIC
        LatticeMotif.BODY_CENTERED_TETRAGONAL -> kind == CrystalKind.TETRAGONAL
        LatticeMotif.RHOMBOHEDRAL -> kind == CrystalKind.TRIGONAL
        LatticeMotif.GENERIC -> false
    }

internal fun crystalKindForMotif(motif: LatticeMotif): CrystalKind = when (motif) {
    LatticeMotif.CUBIC_LATTICE,
    LatticeMotif.SIMPLE_CUBIC,
    LatticeMotif.BODY_CENTERED,
    LatticeMotif.FACE_CENTERED,
    LatticeMotif.DIAMOND,
    -> CrystalKind.CUBIC
    LatticeMotif.GENERIC_TETRAGONAL,
    LatticeMotif.BODY_CENTERED_TETRAGONAL,
    -> CrystalKind.TETRAGONAL
    LatticeMotif.GENERIC_ORTHORHOMBIC -> CrystalKind.ORTHORHOMBIC
    LatticeMotif.GENERIC_TRIGONAL,
    LatticeMotif.RHOMBOHEDRAL,
    -> CrystalKind.TRIGONAL
    LatticeMotif.GENERIC_MONOCLINIC -> CrystalKind.MONOCLINIC
    LatticeMotif.GENERIC_TRICLINIC -> CrystalKind.TRICLINIC
    LatticeMotif.HEXAGONAL_LATTICE,
    LatticeMotif.HEXAGONAL_CLOSE_PACKED,
    LatticeMotif.GRAPHITE,
    -> CrystalKind.HEXAGONAL
    LatticeMotif.GENERIC -> CrystalKind.UNKNOWN
}

private fun crystalSystemLabel(kind: CrystalKind): String = when (kind) {
    CrystalKind.CUBIC -> "立方晶系"
    CrystalKind.HEXAGONAL -> "六方晶系"
    CrystalKind.TETRAGONAL -> "四方晶系"
    CrystalKind.ORTHORHOMBIC -> "正交晶系"
    CrystalKind.TRIGONAL -> "三方晶系"
    CrystalKind.MONOCLINIC -> "单斜晶系"
    CrystalKind.TRICLINIC -> "三斜晶系"
    CrystalKind.UNKNOWN -> "数据未指定"
}

private fun latticeCaption(motif: LatticeMotif): String = when (motif) {
    LatticeMotif.CUBIC_LATTICE -> "仅显示立方晶胞轴与 8 个顶点，未补绘原子基元"
    LatticeMotif.GENERIC_TETRAGONAL -> "仅显示四方晶胞轴与顶点，未补绘原子基元"
    LatticeMotif.GENERIC_ORTHORHOMBIC -> "仅显示正交晶胞轴与顶点，未补绘原子基元"
    LatticeMotif.GENERIC_TRIGONAL -> "仅显示三方 / 六方晶胞轴，未补绘原子基元"
    LatticeMotif.GENERIC_MONOCLINIC -> "仅显示单斜晶胞轴与顶点，未补绘原子基元"
    LatticeMotif.GENERIC_TRICLINIC -> "仅显示三斜晶胞轴与顶点，未补绘原子基元"
    LatticeMotif.HEXAGONAL_LATTICE -> "仅显示六方棱柱轴与顶点，未补绘原子基元"
    LatticeMotif.SIMPLE_CUBIC -> "8 个角格点 · 折算 1 个原子/胞"
    LatticeMotif.BODY_CENTERED -> "8 角 + 1 体心 · 折算 2 个原子/胞"
    LatticeMotif.FACE_CENTERED -> "8 角 + 6 面心 · 折算 4 个原子/胞"
    LatticeMotif.DIAMOND -> "金刚石立方 · 折算 8 个原子/胞"
    LatticeMotif.BODY_CENTERED_TETRAGONAL -> "体心四方（BCT）示意 · 非真实原子坐标"
        LatticeMotif.RHOMBOHEDRAL -> "菱方晶胞原型 · 显示 8 个顶点，不绘制内部原子"
        LatticeMotif.HEXAGONAL_CLOSE_PACKED -> "HCP 原子原型 · ABAB 堆垛示意，不表示完整晶胞坐标"
    LatticeMotif.GRAPHITE -> "2H 石墨 · 两层错位蜂窝 · 非真实坐标"
    LatticeMotif.GENERIC -> "通用晶胞示意"
}

private fun DrawScope.drawLatticeAtom(
    center: Offset,
    accent: Color,
    onSurface: Color,
    radius: Float,
    outlined: Boolean = false,
    glowAlpha: Float = 0.22f,
) {
    drawCircle(
        color = accent.copy(alpha = if (outlined) glowAlpha * 0.45f else glowAlpha),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = if (outlined) accent.copy(alpha = 0.9f) else onSurface,
        radius = radius,
        center = center,
        style = Stroke(width = 1.2.dp.toPx()),
    )
    drawCircle(
        color = accent,
        radius = (radius * 0.34f).coerceAtLeast(1f),
        center = center,
    )
}

private fun averagePoints(points: List<Offset>): Offset = Offset(
    x = points.sumOf { it.x.toDouble() }.toFloat() / points.size,
    y = points.sumOf { it.y.toDouble() }.toFloat() / points.size,
)

private fun faceCenters(points: List<Offset>): List<Offset> {
    if (points.size != 8) return emptyList()
    val faces = listOf(
        intArrayOf(0, 1, 4, 5),
        intArrayOf(1, 3, 5, 7),
        intArrayOf(2, 3, 6, 7),
        intArrayOf(0, 2, 4, 6),
        intArrayOf(0, 1, 2, 3),
        intArrayOf(4, 5, 6, 7),
    )
    return faces.map { indexes -> averagePoints(indexes.map(points::get)) }
}

internal const val DETAIL_VISIBLE_SPECTRUM_MIN_NM = 380.0
internal const val DETAIL_VISIBLE_SPECTRUM_MAX_NM = 780.0

internal fun visibleSpectrumFraction(wavelengthNm: Double): Float =
    ((wavelengthNm - DETAIL_VISIBLE_SPECTRUM_MIN_NM) /
        (DETAIL_VISIBLE_SPECTRUM_MAX_NM - DETAIL_VISIBLE_SPECTRUM_MIN_NM))
        .coerceIn(0.0, 1.0)
        .toFloat()

internal fun visibleSpectrumLines(linesNm: List<Double>): List<Double> =
    linesNm.filter { wavelength ->
        wavelength.isFinite() &&
            wavelength in DETAIL_VISIBLE_SPECTRUM_MIN_NM..DETAIL_VISIBLE_SPECTRUM_MAX_NM
    }

@Composable
internal fun EmissionSpectrum(
    linesNm: List<Double>,
    modifier: Modifier = Modifier,
) {
    val visibleLines = remember(linesNm) { visibleSpectrumLines(linesNm) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .background(Color(0xFF07090D), RoundedCornerShape(8.dp))
            .semantics {
                contentDescription = if (visibleLines.isEmpty()) {
                    "暂无元素谱线数据"
                } else {
                    "发射光谱，可见光 380 至 780 纳米，共 ${visibleLines.size} 条谱线；" +
                        "仅编码波长位置，未编码强度"
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 17.dp)) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFF6A1B9A),
                        Color(0xFF283593),
                        Color(0xFF00ACC1),
                        Color(0xFF43A047),
                        Color(0xFFFDD835),
                        Color(0xFFFB8C00),
                        Color(0xFFE53935),
                    ),
                ),
                cornerRadius = CornerRadius(5.dp.toPx()),
            )
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.72f),
                cornerRadius = CornerRadius(5.dp.toPx()),
            )
            if (visibleLines.isNotEmpty()) {
                visibleLines.forEach { wavelength ->
                    val x = size.width * visibleSpectrumFraction(wavelength)
                    drawLine(
                        color = spectrumColor(wavelength),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Square,
                    )
                }
            } else {
                repeat(18) { index ->
                    val x = size.width * (index + 0.5f) / 18f
                    drawLine(
                        color = Color.White.copy(alpha = 0.07f),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }
            listOf(400.0, 450.0, 500.0, 550.0, 600.0, 650.0, 700.0, 750.0).forEach { wavelength ->
                val x = size.width * visibleSpectrumFraction(wavelength)
                drawLine(
                    color = Color.White.copy(alpha = 0.14f),
                    start = Offset(x, size.height * 0.84f),
                    end = Offset(x, size.height),
                    strokeWidth = 0.8.dp.toPx(),
                )
            }
        }
        if (visibleLines.isEmpty()) {
            Text(
                text = "暂无本地谱线数据",
                modifier = Modifier.align(Alignment.Center),
                color = Color.White.copy(alpha = 0.76f),
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf(380, 500, 600, 700, 780).forEach { wavelength ->
                Text(
                    text = if (wavelength == 380 || wavelength == 780) {
                        "$wavelength nm"
                    } else {
                        wavelength.toString()
                    },
                    color = Color.White.copy(alpha = 0.62f),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                )
            }
        }
    }
}

private fun spectrumColor(wavelength: Double): Color = when {
    wavelength < 430.0 -> Color(0xFF8E5BFF)
    wavelength < 485.0 -> Color(0xFF3874FF)
    wavelength < 540.0 -> Color(0xFF35D6B2)
    wavelength < 580.0 -> Color(0xFFDFF25C)
    wavelength < 610.0 -> Color(0xFFFFB22E)
    wavelength < 675.0 -> Color(0xFFFF5544)
    else -> Color(0xFFD51A3A)
}

internal enum class PhaseKind {
    GAS,
    LIQUID,
    SOLID,
    UNKNOWN,
}

internal fun phaseKind(standardState: String): PhaseKind = when {
    standardState.contains("gas", ignoreCase = true) -> PhaseKind.GAS
    standardState.contains("liquid", ignoreCase = true) -> PhaseKind.LIQUID
    standardState.contains("solid", ignoreCase = true) -> PhaseKind.SOLID
    else -> PhaseKind.UNKNOWN
}

internal enum class CrystalKind {
    CUBIC,
    HEXAGONAL,
    TETRAGONAL,
    ORTHORHOMBIC,
    TRIGONAL,
    MONOCLINIC,
    TRICLINIC,
    UNKNOWN,
}

internal enum class LatticeMotif {
    GENERIC,
    CUBIC_LATTICE,
    GENERIC_TETRAGONAL,
    GENERIC_ORTHORHOMBIC,
    GENERIC_TRIGONAL,
    GENERIC_MONOCLINIC,
    GENERIC_TRICLINIC,
    HEXAGONAL_LATTICE,
    SIMPLE_CUBIC,
    BODY_CENTERED,
    FACE_CENTERED,
    DIAMOND,
    BODY_CENTERED_TETRAGONAL,
    RHOMBOHEDRAL,
    HEXAGONAL_CLOSE_PACKED,
    GRAPHITE,
}

internal enum class LatticeSiteRole {
    CORNER,
    FACE,
    INTERIOR,
}

internal data class LatticeSite(
    val x: Float,
    val y: Float,
    val z: Float,
    val role: LatticeSiteRole,
)

internal fun cubicLatticeSites(motif: LatticeMotif): List<LatticeSite> {
    val corners = buildList {
        for (x in listOf(0f, 1f)) {
            for (y in listOf(0f, 1f)) {
                for (z in listOf(0f, 1f)) {
                    add(LatticeSite(x, y, z, LatticeSiteRole.CORNER))
                }
            }
        }
    }
    val faceCenters = listOf(
        LatticeSite(0.5f, 0.5f, 0f, LatticeSiteRole.FACE),
        LatticeSite(0.5f, 0.5f, 1f, LatticeSiteRole.FACE),
        LatticeSite(0f, 0.5f, 0.5f, LatticeSiteRole.FACE),
        LatticeSite(1f, 0.5f, 0.5f, LatticeSiteRole.FACE),
        LatticeSite(0.5f, 1f, 0.5f, LatticeSiteRole.FACE),
        LatticeSite(0.5f, 0f, 0.5f, LatticeSiteRole.FACE),
    )
    val bodyCenter = LatticeSite(0.5f, 0.5f, 0.5f, LatticeSiteRole.INTERIOR)
    val diamondBasis = listOf(
        LatticeSite(0.25f, 0.25f, 0.25f, LatticeSiteRole.INTERIOR),
        LatticeSite(0.25f, 0.75f, 0.75f, LatticeSiteRole.INTERIOR),
        LatticeSite(0.75f, 0.25f, 0.75f, LatticeSiteRole.INTERIOR),
        LatticeSite(0.75f, 0.75f, 0.25f, LatticeSiteRole.INTERIOR),
    )
    return when (motif) {
        LatticeMotif.SIMPLE_CUBIC -> corners
        LatticeMotif.BODY_CENTERED,
        LatticeMotif.BODY_CENTERED_TETRAGONAL,
        -> corners + bodyCenter
        LatticeMotif.FACE_CENTERED -> corners + faceCenters
        LatticeMotif.DIAMOND -> corners + faceCenters + diamondBasis
        LatticeMotif.GENERIC,
        LatticeMotif.CUBIC_LATTICE,
        LatticeMotif.GENERIC_TETRAGONAL,
        LatticeMotif.GENERIC_ORTHORHOMBIC,
        LatticeMotif.GENERIC_TRIGONAL,
        LatticeMotif.GENERIC_MONOCLINIC,
        LatticeMotif.GENERIC_TRICLINIC,
        LatticeMotif.HEXAGONAL_LATTICE,
        LatticeMotif.RHOMBOHEDRAL,
        LatticeMotif.HEXAGONAL_CLOSE_PACKED,
        LatticeMotif.GRAPHITE,
        -> emptyList()
    }
}

internal fun diamondTetrahedralBondIndices(sites: List<LatticeSite>): List<Pair<Int, Int>> {
    if (sites.size < 5) return emptyList()
    return sites.indices
        .filter { index -> sites[index].role == LatticeSiteRole.INTERIOR }
        .flatMap { interiorIndex ->
            val source = sites[interiorIndex]
            sites.indices
                .asSequence()
                .filter { index -> index != interiorIndex }
                .sortedBy { index ->
                    val candidate = sites[index]
                    val dx = source.x - candidate.x
                    val dy = source.y - candidate.y
                    val dz = source.z - candidate.z
                    dx * dx + dy * dy + dz * dz
                }
                .take(4)
                .map { neighborIndex -> interiorIndex to neighborIndex }
                .toList()
        }
        .distinctBy { (start, end) -> if (start < end) "$start:$end" else "$end:$start" }
}

internal fun latticeMotif(value: String): LatticeMotif {
    val normalized = value.lowercase()
    return when {
        normalized.contains("hexagonal lattice") &&
            !normalized.contains("close") &&
            !normalized.contains("hcp") -> LatticeMotif.HEXAGONAL_LATTICE
        normalized.contains("diamond") -> LatticeMotif.DIAMOND
        normalized.contains("graphite") -> LatticeMotif.GRAPHITE
        normalized.contains("body-centered tetragonal") ||
            normalized.contains("body centred tetragonal") ||
            normalized.contains("bct") -> LatticeMotif.BODY_CENTERED_TETRAGONAL
        normalized.contains("rhombohedral") -> LatticeMotif.RHOMBOHEDRAL
        !normalized.contains("does not specify hcp") &&
            (normalized.contains("hexagonal close") || normalized.contains("hcp")) ->
            LatticeMotif.HEXAGONAL_CLOSE_PACKED
        normalized.contains("body-centered") || normalized.contains("bcc") ->
            LatticeMotif.BODY_CENTERED
        normalized.contains("face-centered") || normalized.contains("fcc") ->
            LatticeMotif.FACE_CENTERED
        normalized.contains("simple cubic") || SIMPLE_CUBIC_SYMBOL.containsMatchIn(normalized) ->
            LatticeMotif.SIMPLE_CUBIC
        else -> LatticeMotif.GENERIC
    }
}

private val SIMPLE_CUBIC_SYMBOL = Regex("""(?:^|\W)sc(?:$|\W)""")

internal fun latticeMotifLabel(motif: LatticeMotif): String = when (motif) {
    LatticeMotif.GENERIC -> "数据未指定"
    LatticeMotif.CUBIC_LATTICE -> "立方晶系 · 轴 / 顶点示意"
    LatticeMotif.GENERIC_TETRAGONAL -> "四方晶系 · 轴 / 顶点示意"
    LatticeMotif.GENERIC_ORTHORHOMBIC -> "正交晶系 · 轴 / 顶点示意"
    LatticeMotif.GENERIC_TRIGONAL -> "三方晶系 · 轴 / 顶点示意"
    LatticeMotif.GENERIC_MONOCLINIC -> "单斜晶系 · 轴 / 顶点示意"
    LatticeMotif.GENERIC_TRICLINIC -> "三斜晶系 · 轴 / 顶点示意"
    LatticeMotif.HEXAGONAL_LATTICE -> "六方晶系 · 轴 / 顶点示意"
    LatticeMotif.SIMPLE_CUBIC -> "简单立方（SC）"
    LatticeMotif.BODY_CENTERED -> "体心立方（BCC）"
    LatticeMotif.FACE_CENTERED -> "面心立方（FCC）"
    LatticeMotif.DIAMOND -> "金刚石立方"
    LatticeMotif.BODY_CENTERED_TETRAGONAL -> "体心四方（BCT）"
    LatticeMotif.RHOMBOHEDRAL -> "菱方晶胞（α 角示意）"
    LatticeMotif.HEXAGONAL_CLOSE_PACKED -> "六方最密堆积（HCP）"
    LatticeMotif.GRAPHITE -> "石墨层状"
}

internal fun crystalKind(value: String): CrystalKind {
    val normalized = value.lowercase()
    return when {
        normalized.isBlank() -> CrystalKind.UNKNOWN
        normalized.contains("cubic") || normalized.contains("立方") -> CrystalKind.CUBIC
        normalized.contains("hexagonal") || normalized.contains("六方") -> CrystalKind.HEXAGONAL
        normalized.contains("tetragonal") || normalized.contains("四方") -> CrystalKind.TETRAGONAL
        normalized.contains("orthorhombic") || normalized.contains("正交") ->
            CrystalKind.ORTHORHOMBIC
        normalized.contains("trigonal") || normalized.contains("rhombohedral") ||
            normalized.contains("三方") || normalized.contains("菱方") -> CrystalKind.TRIGONAL
        normalized.contains("monoclinic") || normalized.contains("单斜") ->
            CrystalKind.MONOCLINIC
        normalized.contains("triclinic") || normalized.contains("三斜") ->
            CrystalKind.TRICLINIC
        else -> CrystalKind.UNKNOWN
    }
}

package io.github.periodictable.maintain.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun ElementSampleImage(
    image: ElementImage?,
    element: Element,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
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
        ProceduralElementBackdrop(element, modifier)
    }
}

@Composable
private fun ProceduralElementBackdrop(element: Element, modifier: Modifier) {
    val accent = element.category.color
    Canvas(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = 0.88f),
                    Color(0xFF101820),
                ),
            ),
        ),
    ) {
        val center = Offset(size.width * 0.68f, size.height * 0.52f)
        val base = size.minDimension
        repeat(5) { index ->
            drawCircle(
                color = Color.White.copy(alpha = 0.12f + index * 0.025f),
                radius = base * (0.15f + index * 0.095f),
                center = center,
                style = Stroke(width = size.minDimension * 0.006f),
            )
        }
        repeat(14) { index ->
            val angle = index * 0.91f
            val radius = base * (0.21f + (index % 5) * 0.08f)
            drawCircle(
                color = Color.White.copy(alpha = 0.5f),
                radius = base * 0.008f,
                center = center + Offset(cos(angle) * radius, sin(angle) * radius * 0.64f),
            )
        }
    }
}

@Composable
internal fun ElectronShellDiagram(
    shells: List<Int>,
    atomicNumber: Int,
    neutronCount: Int?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val electronColors = remember {
        listOf(
            Color(0xFFFF6B6B),
            Color(0xFFFFB84D),
            Color(0xFFFFE66D),
            Color(0xFF80ED99),
            Color(0xFF57CC99),
            Color(0xFF4CC9F0),
            Color(0xFFB69CFF),
        )
    }
    val density = LocalDensity.current
    val mediumText = MaterialTheme.typography.labelMedium
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.65f)
            .semantics {
                contentDescription =
                    buildString {
                        append("电子层图，质子数 $atomicNumber")
                        if (neutronCount != null) append("，中子数约 $neutronCount")
                        append("，电子层 ")
                        append(shells.joinToString("、"))
                    }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.52f)
            val maxRadius = (size.minDimension * 0.43f).coerceAtLeast(1f)
            val ringCount = shells.size.coerceAtLeast(1)
            val innerRadius = 30.dp.toPx().coerceAtMost(maxRadius * 0.55f)
            val step = if (ringCount == 1) {
                0f
            } else {
                (maxRadius - innerRadius) / (ringCount - 1)
            }
            for ((index, count) in shells.withIndex()) {
                val radius = if (ringCount == 1) {
                    maxRadius * 0.88f
                } else {
                    innerRadius + step * index
                }
                val ringColor = electronColors[index % electronColors.size]
                drawCircle(
                    color = ringColor.copy(alpha = 0.45f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = size.minDimension * 0.007f),
                )
                val dots = count.coerceAtMost(32)
                val dotRadius = (size.minDimension * 0.0085f)
                    .coerceIn(density.run { 2.dp.toPx() }, density.run { 4.dp.toPx() })
                repeat(dots) { electronIndex ->
                    val angle = -Math.PI / 2 +
                        (Math.PI * 2 * electronIndex / dots) +
                        index * 0.17
                    drawCircle(
                        color = ringColor,
                        radius = dotRadius,
                        center = center + Offset(
                            x = cos(angle).toFloat() * radius,
                            y = sin(angle).toFloat() * radius * 0.76f,
                        ),
                    )
                }
            }
            drawCircle(
                color = accent.copy(alpha = 0.18f),
                radius = 27.dp.toPx(),
                center = center,
            )
            drawCircle(
                color = accent,
                radius = 22.dp.toPx(),
                center = center,
            )
        }
        Text(
            atomicNumber.toString(),
            color = Color.White,
            style = mediumText,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun PhaseVisual(
    standardState: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val phase = phaseKind(standardState)
    Box(
        modifier = modifier
            .size(72.dp)
            .background(
                color = accent.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp),
            )
            .semantics { contentDescription = "${standardState}相态示意" },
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
                PhaseKind.UNKNOWN -> listOf(
                    Offset(size.width * 0.5f, size.height * 0.5f),
                )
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
        if (phase == PhaseKind.UNKNOWN) {
            Text(
                "?",
                color = accent,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
internal fun CrystalCellDiagram(
    crystalSystem: String,
    structureType: String = "",
    accent: Color,
    standardState: String = "",
    modifier: Modifier = Modifier,
) {
    val kind = crystalKind(crystalSystem)
    val motif = latticeMotif(structureType)
    val nonSolidStandardState = standardState.equals("Gas", ignoreCase = true) ||
        standardState.equals("Liquid", ignoreCase = true) ||
        standardState.startsWith("Expected to be a Gas", ignoreCase = true) ||
        standardState.startsWith("Expected to be a Liquid", ignoreCase = true)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val label = when (kind) {
        CrystalKind.CUBIC -> "立方"
        CrystalKind.HEXAGONAL -> "六方"
        CrystalKind.TETRAGONAL -> "四方"
        CrystalKind.ORTHORHOMBIC -> "正交"
        CrystalKind.TRIGONAL -> "三方"
        CrystalKind.MONOCLINIC -> "单斜"
        CrystalKind.TRICLINIC -> "三斜"
        CrystalKind.UNKNOWN -> "待定"
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.65f)
            .background(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(8.dp),
            )
            .semantics {
                contentDescription = if (crystalSystem.isBlank() && structureType.isBlank()) {
                    "晶体结构数据待补充"
                } else {
                    listOf(crystalSystem, structureType)
                        .filter { it.isNotBlank() }
                        .joinToString("，") + "晶胞结构示意"
                }
            },
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .padding(start = 18.dp, top = 42.dp, end = 18.dp, bottom = 18.dp),
        ) {
            if (kind == CrystalKind.UNKNOWN) {
                return@Canvas
            }
            if (kind == CrystalKind.HEXAGONAL) {
                if (motif == LatticeMotif.GRAPHITE) {
                    drawGraphiteCell(accent, onSurface)
                } else {
                    drawHexagonalCell(accent, onSurface, motif)
                }
                return@Canvas
            }
            val top = Offset(size.width * 0.25f, size.height * 0.18f)
            val bottom = Offset(size.width * 0.25f, size.height * 0.82f)
            val depth = Offset(
                size.width * when (kind) {
                    CrystalKind.MONOCLINIC -> 0.52f
                    CrystalKind.TRICLINIC -> 0.62f
                    else -> 0.42f
                },
                -size.height * when (kind) {
                    CrystalKind.TRICLINIC -> 0.12f
                    CrystalKind.MONOCLINIC -> 0.06f
                    else -> 0.2f
                },
            )
            val width = size.width * when (kind) {
                CrystalKind.HEXAGONAL, CrystalKind.TETRAGONAL -> 0.34f
                CrystalKind.ORTHORHOMBIC -> 0.42f
                else -> 0.36f
            }
            val height = size.height * when (kind) {
                CrystalKind.HEXAGONAL -> 0.44f
                CrystalKind.TETRAGONAL -> 0.52f
                else -> 0.62f
            }
            val a = Offset(top.x, top.y)
            val b = Offset(a.x + width, a.y)
            val c = Offset(a.x + depth.x, a.y + depth.y)
            val d = Offset(b.x + depth.x, b.y + depth.y)
            val e = Offset(bottom.x, bottom.y)
            val f = Offset(e.x + width, e.y)
            val g = Offset(e.x + depth.x, e.y + depth.y)
            val h = Offset(f.x + depth.x, f.y + depth.y)
            val points = listOf(a, b, c, d, e, f, g, h)
            val edges = listOf(
                a to b, a to c, a to e,
                b to d, b to f,
                c to d, c to g,
                d to h,
                e to f, e to g,
                f to h,
                g to h,
            )
            edges.forEach { (start, end) ->
                drawLine(
                    color = accent.copy(alpha = 0.84f),
                    start = start,
                    end = end,
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            points.forEach { point ->
                drawLatticeAtom(point, accent, onSurface, 4.5.dp.toPx())
            }
            when (motif) {
                LatticeMotif.BODY_CENTERED -> {
                    val center = averagePoints(points)
                    drawLatticeAtom(center, accent, onSurface, 6.dp.toPx())
                }
                LatticeMotif.FACE_CENTERED -> {
                    faceCenters(points).forEach { center ->
                        drawLatticeAtom(center, accent, onSurface, 5.dp.toPx())
                    }
                }
                LatticeMotif.DIAMOND -> {
                    faceCenters(points).forEach { center ->
                        drawLatticeAtom(center, accent, onSurface, 4.dp.toPx())
                    }
                    val center = averagePoints(points)
                    val dx = (b.x - a.x) * 0.22f
                    val dy = (e.y - a.y) * 0.18f
                    listOf(
                        center + Offset(-dx, -dy),
                        center + Offset(dx, -dy),
                        center + Offset(-dx, dy),
                        center + Offset(dx, dy),
                    ).forEach { point ->
                        drawLatticeAtom(
                            point,
                            accent,
                            onSurface,
                            3.5.dp.toPx(),
                            outlined = true,
                        )
                    }
                }
                LatticeMotif.GENERIC,
                LatticeMotif.SIMPLE_CUBIC,
                LatticeMotif.HEXAGONAL_CLOSE_PACKED,
                LatticeMotif.GRAPHITE,
                -> Unit
            }
            if (kind == CrystalKind.HEXAGONAL) {
                val mid = Offset(
                    (a.x + b.x + c.x + d.x) / 4f,
                    (a.y + b.y + c.y + d.y) / 4f,
                )
                drawLine(
                    color = accent.copy(alpha = 0.45f),
                    start = mid,
                    end = Offset(mid.x, mid.y + height * 0.48f),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CrystalAxisLabel("a")
            CrystalAxisLabel("b")
            CrystalAxisLabel("c")
        }
        Text(
            text = when {
                nonSolidStandardState -> "标准状态非固态"
                kind == CrystalKind.UNKNOWN -> "暂无晶系数据"
                else -> "晶体结构"
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            color = accent,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = if (kind == CrystalKind.UNKNOWN) "不绘制推测晶胞" else label,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
            color = accent,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (kind != CrystalKind.UNKNOWN && structureType.isNotBlank()) {
            Text(
                text = latticeMotifLabel(motif),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

private fun DrawScope.drawHexagonalCell(
    accent: Color,
    onSurface: Color,
    motif: LatticeMotif,
) {
    val center = Offset(size.width * 0.5f, size.height * 0.37f)
    val radiusX = size.width * 0.22f
    val radiusY = size.height * 0.09f
    val verticalHeight = size.height * 0.34f
    val top = (0 until 6).map { index ->
        val angle = Math.PI / 3.0 * index - Math.PI / 2.0
        Offset(
            center.x + cos(angle).toFloat() * radiusX,
            center.y + sin(angle).toFloat() * radiusY,
        )
    }
    val bottom = top.map { point -> point + Offset(0f, verticalHeight) }
    val edges = buildList {
        top.indices.forEach { index ->
            add(top[index] to top[(index + 1) % top.size])
            add(bottom[index] to bottom[(index + 1) % bottom.size])
            add(top[index] to bottom[index])
        }
    }
    edges.forEach { (start, end) ->
        drawLine(
            color = accent.copy(alpha = 0.84f),
            start = start,
            end = end,
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    (top + bottom).forEach { point ->
        drawLatticeAtom(point, accent, onSurface, 4.5.dp.toPx())
    }
    if (motif == LatticeMotif.HEXAGONAL_CLOSE_PACKED) {
        val middleY = center.y + verticalHeight * 0.5f
        listOf(
            Offset(center.x - radiusX * 0.55f, middleY),
            Offset(center.x, middleY - radiusY * 0.18f),
            Offset(center.x + radiusX * 0.55f, middleY),
        ).forEach { point ->
            drawLatticeAtom(point, accent, onSurface, 5.dp.toPx())
        }
    }
}

private fun DrawScope.drawGraphiteCell(accent: Color, onSurface: Color) {
    val radiusX = size.width * 0.055f
    val radiusY = size.height * 0.045f
    val layerCenters = listOf(
        Offset(size.width * 0.48f, size.height * 0.34f),
        Offset(size.width * 0.52f, size.height * 0.67f),
    )
    layerCenters.forEachIndexed { layerIndex, center ->
        val cellCenters = honeycombCenters(center, radiusX, radiusY)
        cellCenters.forEach { cellCenter ->
            val vertices = hexagonVertices(cellCenter, radiusX, radiusY)
            vertices.indices.forEach { index ->
                drawLine(
                    color = accent.copy(alpha = 0.66f),
                    start = vertices[index],
                    end = vertices[(index + 1) % vertices.size],
                    strokeWidth = 1.1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        hexagonVertices(center, radiusX, radiusY).forEach { vertex ->
            drawLatticeAtom(vertex, accent, onSurface, 2.8.dp.toPx())
        }
        if (layerIndex == 1) {
            listOf(-0.9f, 0f, 0.9f).forEach { xOffset ->
                drawLine(
                    color = accent.copy(alpha = 0.2f),
                    start = center + Offset(radiusX * xOffset, -size.height * 0.2f),
                    end = center + Offset(radiusX * xOffset, -radiusY * 1.75f),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }
    }
}

private fun honeycombCenters(center: Offset, radiusX: Float, radiusY: Float): List<Offset> {
    val rowStep = radiusY * 1.7320508f
    val columnStep = radiusX * 1.5f
    return listOf(
        center,
        center + Offset(-columnStep, 0f),
        center + Offset(columnStep, 0f),
        center + Offset(-columnStep * 0.5f, -rowStep),
        center + Offset(columnStep * 0.5f, -rowStep),
        center + Offset(-columnStep * 0.5f, rowStep),
        center + Offset(columnStep * 0.5f, rowStep),
    )
}

private fun hexagonVertices(center: Offset, radiusX: Float, radiusY: Float): List<Offset> =
    (0 until 6).map { index ->
        val angle = Math.PI / 3.0 * index
        Offset(
            x = center.x + cos(angle).toFloat() * radiusX,
            y = center.y + sin(angle).toFloat() * radiusY,
        )
    }

private fun DrawScope.drawLatticeAtom(
    center: Offset,
    accent: Color,
    onSurface: Color,
    radius: Float,
    outlined: Boolean = false,
) {
    drawCircle(
        color = accent.copy(alpha = if (outlined) 0.10f else 0.22f),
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

@Composable
private fun CrystalAxisLabel(label: String) {
    Text(
        text = label,
        modifier = Modifier
            .background(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                shape = RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 5.dp, vertical = 2.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelSmall,
    )
}

@Composable
internal fun EmissionSpectrum(
    linesNm: List<Double>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .background(Color(0xFF07090D), RoundedCornerShape(8.dp))
            .semantics {
                contentDescription = if (linesNm.isEmpty()) {
                    "暂无元素谱线数据"
                } else {
                    "发射光谱，共 ${linesNm.size} 条谱线"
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
            if (linesNm.isNotEmpty()) {
                linesNm.forEach { wavelength ->
                    val normalized = ((wavelength - 380.0) / (750.0 - 380.0))
                        .coerceIn(0.0, 1.0)
                    val x = size.width * normalized.toFloat()
                    drawLine(
                        color = spectrumColor(wavelength),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.7.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = spectrumColor(wavelength).copy(alpha = 0.18f),
                        start = Offset(x - 2.dp.toPx(), 0f),
                        end = Offset(x + 2.dp.toPx(), size.height),
                        strokeWidth = 4.dp.toPx(),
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
        }
        if (linesNm.isEmpty()) {
            Text(
                text = "暂无本地谱线数据",
                modifier = Modifier.align(Alignment.Center),
                color = Color.White.copy(alpha = 0.76f),
                style = MaterialTheme.typography.labelSmall,
            )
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

internal fun phaseKind(standardState: String): PhaseKind = when (standardState.lowercase()) {
    "gas" -> PhaseKind.GAS
    "liquid" -> PhaseKind.LIQUID
    "solid" -> PhaseKind.SOLID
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
    SIMPLE_CUBIC,
    BODY_CENTERED,
    FACE_CENTERED,
    DIAMOND,
    HEXAGONAL_CLOSE_PACKED,
    GRAPHITE,
}

internal fun latticeMotif(value: String): LatticeMotif {
    val normalized = value.lowercase()
    return when {
        normalized.contains("diamond") -> LatticeMotif.DIAMOND
        normalized.contains("graphite") -> LatticeMotif.GRAPHITE
        !normalized.contains("does not specify hcp") &&
            (normalized.contains("hexagonal close") || normalized.contains("hcp")) ->
            LatticeMotif.HEXAGONAL_CLOSE_PACKED
        normalized.contains("body-centered") || normalized.contains("bcc") ->
            LatticeMotif.BODY_CENTERED
        normalized.contains("face-centered") || normalized.contains("fcc") ->
            LatticeMotif.FACE_CENTERED
        normalized.contains("simple cubic") || normalized.contains("sc") ->
            LatticeMotif.SIMPLE_CUBIC
        else -> LatticeMotif.GENERIC
    }
}

private fun latticeMotifLabel(motif: LatticeMotif): String = when (motif) {
    LatticeMotif.GENERIC -> "结构示意"
    LatticeMotif.SIMPLE_CUBIC -> "简单立方"
    LatticeMotif.BODY_CENTERED -> "体心立方"
    LatticeMotif.FACE_CENTERED -> "面心立方"
    LatticeMotif.DIAMOND -> "金刚石型"
    LatticeMotif.HEXAGONAL_CLOSE_PACKED -> "六方密堆积"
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

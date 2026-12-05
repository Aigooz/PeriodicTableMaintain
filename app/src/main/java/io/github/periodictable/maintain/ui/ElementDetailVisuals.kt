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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
        val center = Offset(size.width * 0.70f, size.height * 0.47f)
        val base = size.minDimension
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.34f),
                    Color.Transparent,
                ),
                center = center,
                radius = base * 0.62f,
            ),
            radius = base * 0.62f,
            center = center,
        )
        repeat(4) { index ->
            val radius = base * (0.18f + index * 0.105f)
            val orbitScale = 0.92f - index * 0.09f
            drawCircle(
                color = Color.White.copy(alpha = 0.11f + index * 0.018f),
                radius = radius,
                center = center,
                style = Stroke(width = 1.1.dp.toPx()),
            )
            drawOval(
                color = accent.copy(alpha = 0.22f + index * 0.025f),
                topLeft = Offset(center.x - radius, center.y - radius * 0.42f),
                size = Size(radius * 2f, radius * 0.84f * orbitScale),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        repeat(16) { index ->
            val angle = index * 0.91f
            val radius = base * (0.18f + (index % 5) * 0.085f)
            val point = center + Offset(
                cos(angle) * radius,
                sin(angle) * radius * 0.45f,
            )
            drawCircle(
                color = accent.copy(alpha = 0.16f),
                radius = 5.5.dp.toPx(),
                center = point,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.74f),
                radius = 1.35.dp.toPx(),
                center = point,
            )
        }
        drawCircle(
            color = accent.copy(alpha = 0.95f),
            radius = minOf(size.minDimension * 0.03f, 18.dp.toPx()),
            center = center,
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
) {
    val density = LocalDensity.current
    val mediumText = MaterialTheme.typography.labelMedium
    val shellLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val orbitSurface = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(if (shells.size >= 5) 1.2f else 1.5f)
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
            val center = Offset(size.width * 0.5f, size.height * 0.51f)
            val maxRadius = minOf(size.width * 0.43f, size.height * 0.42f)
                .coerceAtLeast(1f)
            val ringCount = shells.size.coerceAtLeast(1)
            val innerRadius = minOf(42.dp.toPx(), maxRadius * 0.34f)
            val nucleusRadius = minOf(18.dp.toPx(), innerRadius * 0.42f)
            val nucleusGlowRadius = nucleusRadius * 1.75f

            // The nucleus is deliberately painted first. Orbits and electrons then remain
            // visible even for hydrogen, where the K shell is closest to the centre.
            drawCircle(
                color = accent.copy(alpha = 0.10f),
                radius = nucleusGlowRadius,
                center = center,
            )
            drawCircle(
                color = accent.copy(alpha = 0.16f),
                radius = nucleusGlowRadius * 0.78f,
                center = center,
            )
            drawCircle(
                color = accent,
                radius = nucleusRadius,
                center = center,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.Transparent,
                    ),
                    center = center - Offset(nucleusRadius * 0.28f, nucleusRadius * 0.28f),
                    radius = nucleusRadius,
                ),
                radius = nucleusRadius,
                center = center,
            )

            for ((index, count) in shells.withIndex()) {
                val radius = electronOrbitRadius(
                    shellIndex = index,
                    shellCount = ringCount,
                    innerRadius = innerRadius,
                    outerRadius = maxRadius,
                )
                val ringColor = electronShellColor(index)
                val trackWidth = maxOf(1.dp.toPx(), size.minDimension * 0.005f)
                drawCircle(
                    color = ringColor.copy(alpha = 0.09f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = trackWidth * 4.2f),
                )
                drawCircle(
                    color = ringColor.copy(alpha = 0.74f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = trackWidth),
                )
                val dots = count.coerceAtLeast(0)
                val dotRadius = (size.minDimension * 0.0085f)
                    .coerceIn(density.run { 2.dp.toPx() }, density.run { 4.dp.toPx() })
                repeat(dots) { electronIndex ->
                    val angleDegrees =
                        -90.0 +
                            electronIndex * 360.0 / dots +
                            index * 11.0
                    val electronPoint = orbitPoint(
                        center = center,
                        radius = radius,
                        angleRadians = Math.toRadians(angleDegrees),
                    )
                    drawCircle(
                        color = ringColor.copy(alpha = 0.18f),
                        radius = dotRadius * 2.4f,
                        center = electronPoint,
                    )
                    drawCircle(
                        color = ringColor,
                        radius = dotRadius,
                        center = electronPoint,
                    )
                    drawCircle(
                        color = orbitSurface.copy(alpha = 0.9f),
                        radius = dotRadius * 0.4f,
                        center = electronPoint,
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 14.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = "原子核 · Z=$atomicNumber",
                color = shellLabelColor,
                style = MaterialTheme.typography.labelSmall,
            )
            if (neutronCount != null) {
                Text(
                    text = "中子约 $neutronCount",
                    color = shellLabelColor.copy(alpha = 0.76f),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Text(
            atomicNumber.toString(),
            color = Color.White,
            style = mediumText,
            fontWeight = FontWeight.Bold,
        )
    }
}

internal fun electronOrbitRadius(
    shellIndex: Int,
    shellCount: Int,
    innerRadius: Float,
    outerRadius: Float,
): Float {
    if (shellCount <= 1) return outerRadius * 0.82f
    val safeIndex = shellIndex.coerceIn(0, shellCount - 1)
    return innerRadius + (outerRadius - innerRadius) * safeIndex / (shellCount - 1)
}

internal fun electronShellColor(index: Int): Color = ELECTRON_SHELL_COLORS[
    Math.floorMod(index, ELECTRON_SHELL_COLORS.size)
]

private val ELECTRON_SHELL_COLORS = listOf(
    Color(0xFFFF6B6B),
    Color(0xFFFFB84D),
    Color(0xFFFFE66D),
    Color(0xFF80ED99),
    Color(0xFF57CC99),
    Color(0xFF4CC9F0),
    Color(0xFFB69CFF),
)

internal fun orbitPoint(center: Offset, radius: Float, angleRadians: Double): Offset =
    Offset(
        x = center.x + cos(angleRadians).toFloat() * radius,
        y = center.y + sin(angleRadians).toFloat() * radius,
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

@Composable
internal fun CrystalCellDiagram(
    crystalSystem: String,
    structureType: String = "",
    accent: Color,
    standardState: String = "",
    modifier: Modifier = Modifier,
) {
    val kind = crystalKind(crystalSystem)
    val motif = preferredLatticeMotif(kind, structureType)
    val drawable = kind != CrystalKind.UNKNOWN && motif != LatticeMotif.GENERIC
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
            .aspectRatio(1.65f)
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
                    !drawable -> "晶胞结构数据未指定"
                    referencePhase ->
                        "${systemLabel}${structureLabel}晶胞示意，参考相，不代表唯一标准状态结构"
                    else -> "${systemLabel}${structureLabel}晶胞示意"
                }
            },
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .padding(start = 18.dp, top = 58.dp, end = 18.dp, bottom = 44.dp),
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
            if (motif == LatticeMotif.RHOMBOHEDRAL) {
                drawRhombohedralCell(accent, onSurface, glow, drawAtoms = true)
                return@Canvas
            }
            if (motif == LatticeMotif.GENERIC_TRIGONAL) {
                drawRhombohedralCell(accent, onSurface, glow, drawAtoms = false)
                return@Canvas
            }
            if (motif == LatticeMotif.GENERIC_TETRAGONAL) {
                drawGenericCell(
                    accent = accent,
                    xRatio = 0.34f,
                    yRatio = 0.60f,
                    zRatio = 0.25f,
                    skewRatio = 0.00f,
                )
                return@Canvas
            }
            if (motif == LatticeMotif.GENERIC_ORTHORHOMBIC) {
                drawGenericCell(
                    accent = accent,
                    xRatio = 0.44f,
                    yRatio = 0.56f,
                    zRatio = 0.20f,
                    skewRatio = 0.00f,
                )
                return@Canvas
            }
            if (motif == LatticeMotif.GENERIC_MONOCLINIC) {
                drawGenericCell(
                    accent = accent,
                    xRatio = 0.40f,
                    yRatio = 0.56f,
                    zRatio = 0.25f,
                    skewRatio = 0.18f,
                )
                return@Canvas
            }
            if (motif == LatticeMotif.GENERIC_TRICLINIC) {
                drawGenericCell(
                    accent = accent,
                    xRatio = 0.39f,
                    yRatio = 0.56f,
                    zRatio = 0.25f,
                    skewRatio = 0.24f,
                )
                return@Canvas
            }
            val origin = Offset(size.width * 0.12f, size.height * 0.78f)
            val xAxis = Offset(size.width * 0.38f, 0f)
            val yAxis = Offset(
                0f,
                when (motif) {
                    LatticeMotif.BODY_CENTERED_TETRAGONAL -> -size.height * 0.62f
                    else -> -size.height * 0.52f
                },
            )
            val zAxis = Offset(size.width * 0.26f, -size.height * 0.18f)
            val heightScale = when (motif) {
                LatticeMotif.BODY_CENTERED_TETRAGONAL -> 1.12f
                else -> 1f
            }
            fun cubePoint(x: Float, y: Float, z: Float): Offset = Offset(
                origin.x + xAxis.x * x + yAxis.x * y + zAxis.x * z,
                origin.y + xAxis.y * x + yAxis.y * y + zAxis.y * z,
            ).let { point ->
                if (motif == LatticeMotif.BODY_CENTERED_TETRAGONAL) {
                    Offset(
                        point.x,
                        origin.y + (point.y - origin.y) * heightScale,
                    )
                } else {
                    point
                }
            }

            val a = cubePoint(0f, 1f, 0f)
            val b = cubePoint(1f, 1f, 0f)
            val c = cubePoint(0f, 1f, 1f)
            val d = cubePoint(1f, 1f, 1f)
            val e = cubePoint(0f, 0f, 0f)
            val f = cubePoint(1f, 0f, 0f)
            val g = cubePoint(0f, 0f, 1f)
            val h = cubePoint(1f, 0f, 1f)
            val points = listOf(a, b, c, d, e, f, g, h)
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
                    color = accent.copy(alpha = 0.78f),
                    start = start,
                    end = end,
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            if (motif == LatticeMotif.CUBIC_LATTICE) {
                return@Canvas
            }

            val sites = cubicLatticeSites(motif)
            if (motif == LatticeMotif.DIAMOND) {
                val projected = sites.map { site -> cubePoint(site.x, site.y, site.z) }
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
                    val point = cubePoint(site.x, site.y, site.z)
                    index to (site to point)
                }
                .sortedBy { (_, pair) -> pair.second.y }
                .forEach { (_, pair) ->
                    val (site, point) = pair
                    val radius = when (site.role) {
                        LatticeSiteRole.CORNER -> 3.6.dp.toPx()
                        LatticeSiteRole.FACE -> 4.dp.toPx()
                        LatticeSiteRole.INTERIOR -> 4.2.dp.toPx()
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
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            when {
                !drawable -> Unit
                kind == CrystalKind.CUBIC -> {
                    CrystalAxisLabel("a")
                    CrystalAxisLabel("b")
                    CrystalAxisLabel("c")
                }
                kind == CrystalKind.TETRAGONAL -> {
                    CrystalAxisLabel("a")
                    CrystalAxisLabel("a")
                    CrystalAxisLabel("c")
                }
                kind == CrystalKind.HEXAGONAL -> {
                    CrystalAxisLabel("a₁")
                    CrystalAxisLabel("a₂")
                    CrystalAxisLabel("c")
                    CrystalAxisLabel("γ = 120°")
                }
                kind == CrystalKind.TRIGONAL -> {
                    CrystalAxisLabel("a")
                    CrystalAxisLabel("α = β = γ")
                }
                kind == CrystalKind.ORTHORHOMBIC -> {
                    CrystalAxisLabel("a")
                    CrystalAxisLabel("b")
                    CrystalAxisLabel("c")
                }
                kind == CrystalKind.MONOCLINIC ||
                    kind == CrystalKind.TRICLINIC -> {
                    CrystalAxisLabel("a")
                    CrystalAxisLabel("b")
                    CrystalAxisLabel("c")
                    CrystalAxisLabel("α/β/γ")
                }
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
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
            }
        }
        if (referencePhase) {
            Text(
                text = when {
                    nonSolidStandardState -> "低温参考相 · 非标准态"
                    else -> "参考相 · 理想化示意"
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 36.dp, end = 10.dp)
                    .background(
                        color = Color(0xFFE9A23B).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(4.dp),
                    )
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                color = onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        } else if (drawable) {
            Text(
                text = translateChemistryText(standardState),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 36.dp, end = 10.dp),
                color = onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        if (drawable) {
            LatticeLegend(motif, accent)
            Text(
                text = latticeCaption(motif),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                color = onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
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
                    text = "暂无可用晶系数据",
                    color = onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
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
        LatticeMotif.SIMPLE_CUBIC,
        LatticeMotif.BODY_CENTERED,
        LatticeMotif.BODY_CENTERED_TETRAGONAL,
        LatticeMotif.FACE_CENTERED,
        LatticeMotif.RHOMBOHEDRAL,
        -> listOf("晶胞格点" to accent)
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

private fun DrawScope.drawHexagonalClosePackedCell(
    accent: Color,
    onSurface: Color,
    glow: Float,
) {
    val center = Offset(size.width * 0.5f, size.height * 0.34f)
    val radiusX = size.width * 0.3f
    val radiusY = size.height * 0.105f
    val verticalHeight = size.height * 0.44f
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
            color = accent.copy(alpha = 0.8f),
            start = start,
            end = end,
            strokeWidth = 1.3.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    val topCenter = Offset(center.x, center.y)
    val bottomCenter = Offset(center.x, center.y + verticalHeight)
    (top + bottom + listOf(topCenter, bottomCenter)).forEach { point ->
        drawCellAtom(point, accent, onSurface, 4.2.dp.toPx(), glow * 0.72f, accent)
    }
    val middleY = center.y + verticalHeight * 0.5f
    listOf(
        Offset(center.x - radiusX * 0.42f, middleY + radiusY * 0.08f),
        Offset(center.x + radiusX * 0.42f, middleY + radiusY * 0.08f),
        Offset(center.x, middleY - radiusY * 0.7f),
    ).forEach { point ->
        drawCellAtom(point, accent, onSurface, 4.2.dp.toPx(), glow * 0.72f, accent)
    }
}

private fun DrawScope.drawGraphiteCell(accent: Color, onSurface: Color, glow: Float) {
    val radiusX = size.width * 0.045f
    val radiusY = size.height * 0.055f
    val lower = honeycombLayerGeometry(
        center = Offset(size.width * 0.47f, size.height * 0.72f),
        radiusX = radiusX,
        radiusY = radiusY,
    )
    val upper = honeycombLayerGeometry(
        center = Offset(size.width * 0.47f, size.height * 0.28f) +
            graphiteAbLayerOffset(radiusX, radiusY),
        radiusX = radiusX,
        radiusY = radiusY,
    )
    drawGraphiteLayer(
        geometry = lower,
        accent = accent.copy(alpha = 0.38f),
        onSurface = onSurface,
        glow = glow * 0.45f,
        dashed = true,
    )
    drawGraphiteLayer(
        geometry = upper,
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

private fun DrawScope.drawRhombohedralCell(
    accent: Color,
    onSurface: Color,
    glow: Float,
    drawAtoms: Boolean,
) {
    val origin = Offset(size.width * 0.50f, size.height * 0.82f)
    val axisLength = size.height * 0.56f
    val axisAngles = listOf(
        Math.toRadians(-68.0),
        Math.toRadians(-102.0),
        Math.toRadians(-154.0),
    )
    fun vertex(index: Int): Offset {
        val angle = axisAngles[index]
        return Offset(
            origin.x + cos(angle).toFloat() * axisLength,
            origin.y + sin(angle).toFloat() * axisLength,
        )
    }
    fun point(a: Float, b: Float, c: Float): Offset {
        val axisA = vertex(0) - origin
        val axisB = vertex(1) - origin
        val axisC = vertex(2) - origin
        return origin + axisA * a + axisB * b + axisC * c
    }
    val vertices = listOf(
        point(0f, 0f, 0f),
        point(1f, 0f, 0f),
        point(0f, 1f, 0f),
        point(0f, 0f, 1f),
        point(1f, 1f, 0f),
        point(1f, 0f, 1f),
        point(0f, 1f, 1f),
        point(1f, 1f, 1f),
    )
    val edges = listOf(
        0 to 1, 0 to 2, 0 to 3,
        1 to 4, 1 to 5,
        2 to 4, 2 to 6,
        3 to 5, 3 to 6,
        4 to 7, 5 to 7, 6 to 7,
    )
    edges.forEach { (start, end) ->
        drawLine(
            color = accent.copy(alpha = 0.76f),
            start = vertices[start],
            end = vertices[end],
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    if (drawAtoms) {
        val cornerFill = Color(0xFFA8B8C8)
        vertices.forEach { vertex ->
            drawCellAtom(vertex, cornerFill, onSurface, 4.2.dp.toPx(), glow, accent)
        }
    }
    val alphaArcCenter = origin
    drawArc(
        color = accent.copy(alpha = 0.55f),
        startAngle = -154f,
        sweepAngle = 52f,
        useCenter = false,
        topLeft = Offset(
            alphaArcCenter.x - 24.dp.toPx(),
            alphaArcCenter.y - 24.dp.toPx(),
        ),
        size = Size(48.dp.toPx(), 48.dp.toPx()),
        style = Stroke(
            width = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
        ),
    )
}

private fun DrawScope.drawGenericCell(
    accent: Color,
    xRatio: Float,
    yRatio: Float,
    zRatio: Float,
    skewRatio: Float,
) {
    val origin = Offset(size.width * 0.18f, size.height * 0.79f)
    val xAxis = Offset(size.width * xRatio, 0f)
    val yAxis = Offset(size.width * skewRatio, -size.height * yRatio)
    val zAxis = Offset(size.width * zRatio, -size.height * 0.18f)
    fun point(x: Float, y: Float, z: Float): Offset = Offset(
        origin.x + xAxis.x * x + yAxis.x * y + zAxis.x * z,
        origin.y + xAxis.y * x + yAxis.y * y + zAxis.y * z,
    )
    val points = listOf(
        point(0f, 1f, 0f),
        point(1f, 1f, 0f),
        point(0f, 1f, 1f),
        point(1f, 1f, 1f),
        point(0f, 0f, 0f),
        point(1f, 0f, 0f),
        point(0f, 0f, 1f),
        point(1f, 0f, 1f),
    )
    listOf(
        0 to 1, 0 to 2, 0 to 4,
        1 to 3, 1 to 5,
        2 to 3, 2 to 6,
        3 to 7,
        4 to 5, 4 to 6,
        5 to 7, 6 to 7,
    ).forEach { (start, end) ->
        drawLine(
            color = accent.copy(alpha = 0.76f),
            start = points[start],
            end = points[end],
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

internal data class HoneycombGeometry(
    val bonds: List<Pair<Offset, Offset>>,
    val atomCenters: List<Offset>,
)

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
    LatticeMotif.CUBIC_LATTICE -> "立方晶胞轴示意 · 非原子坐标"
    LatticeMotif.GENERIC_TETRAGONAL -> "四方晶胞轴示意 · 非原子坐标"
    LatticeMotif.GENERIC_ORTHORHOMBIC -> "正交晶胞轴示意 · 非原子坐标"
    LatticeMotif.GENERIC_TRIGONAL -> "三方晶胞轴示意 · 非原子坐标"
    LatticeMotif.GENERIC_MONOCLINIC -> "单斜晶胞轴示意 · 非原子坐标"
    LatticeMotif.GENERIC_TRICLINIC -> "三斜晶胞轴示意 · 非原子坐标"
    LatticeMotif.HEXAGONAL_LATTICE -> "六方棱柱轴示意 · 非原子坐标"
    LatticeMotif.SIMPLE_CUBIC -> "8 个角格点 · 折算 1 个原子/胞"
    LatticeMotif.BODY_CENTERED -> "8 角 + 1 体心 · 折算 2 个原子/胞"
    LatticeMotif.FACE_CENTERED -> "8 角 + 6 面心 · 折算 4 个原子/胞"
    LatticeMotif.DIAMOND -> "金刚石立方 · 折算 8 个原子/胞"
    LatticeMotif.BODY_CENTERED_TETRAGONAL -> "体心四方（BCT）"
    LatticeMotif.RHOMBOHEDRAL -> "菱方晶胞 · 8 个顶点 · 折算 1 个原子/胞"
    LatticeMotif.HEXAGONAL_CLOSE_PACKED -> "HCP 晶胞 · ABAB 堆垛 · 折算 6 个原子/胞"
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
    LatticeMotif.CUBIC_LATTICE -> "立方晶系 · 理想化晶胞"
    LatticeMotif.GENERIC_TETRAGONAL -> "四方晶系 · 理想化晶胞"
    LatticeMotif.GENERIC_ORTHORHOMBIC -> "正交晶系 · 理想化晶胞"
    LatticeMotif.GENERIC_TRIGONAL -> "三方晶系 · 理想化晶胞"
    LatticeMotif.GENERIC_MONOCLINIC -> "单斜晶系 · 理想化晶胞"
    LatticeMotif.GENERIC_TRICLINIC -> "三斜晶系 · 理想化晶胞"
    LatticeMotif.HEXAGONAL_LATTICE -> "六方晶系 · 理想化晶胞"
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

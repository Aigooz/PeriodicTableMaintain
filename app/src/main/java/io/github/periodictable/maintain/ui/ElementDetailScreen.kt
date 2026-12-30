@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package io.github.periodictable.maintain.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.periodictable.maintain.data.CompoundReference
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementExtendedProperties
import io.github.periodictable.maintain.data.ElementImage
import io.github.periodictable.maintain.data.ElementImageRepository
import io.github.periodictable.maintain.data.ElementProperties
import io.github.periodictable.maintain.data.ElementPropertySource
import io.github.periodictable.maintain.data.Isotope
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class DetailSectionKey(
    val index: String,
    val title: String,
) {
    ELECTRON("01", "电子结构"),
    INSIGHT("02", "化学画像"),
    COMPOUNDS("03", "相关化合物"),
    OVERVIEW("04", "元素概览"),
    PROPERTIES("05", "基础物性"),
    THERMODYNAMICS("06", "热学与相态"),
    ATOMIC("07", "原子性质"),
    CRYSTAL("08", "晶体与晶格"),
    SPECTRUM("09", "发射光谱"),
    ELECTROMAGNETIC("10", "电磁性质"),
    MATERIAL("11", "材料性质"),
    REACTIVITY("12", "反应性"),
    NUCLEAR("13", "核与安全"),
    ISOTOPES("14", "同位素"),
    PREVALENCE("15", "环境丰度"),
    NOTES("16", "我的笔记"),
    SOURCES("17", "数据来源"),
}

internal val DETAIL_SECTION_ORDER: List<DetailSectionKey> = DetailSectionKey.entries

internal data class DetailNavigatorTarget(
    val key: DetailSectionKey,
    val itemIndex: Int,
)

internal fun detailSectionStartIndices(
    hasPredictionNotice: Boolean,
): Map<DetailSectionKey, Int> {
    val firstSectionIndex = if (hasPredictionNotice) 3 else 2
    return DETAIL_SECTION_ORDER.withIndex().associate { (offset, key) ->
        key to firstSectionIndex + offset
    }
}

internal fun detailNavigatorTargets(
    hasPredictionNotice: Boolean,
): List<DetailNavigatorTarget> {
    val starts = detailSectionStartIndices(hasPredictionNotice)
    val visibleKeys = listOf(
        DetailSectionKey.ELECTRON,
        DetailSectionKey.OVERVIEW,
        DetailSectionKey.PROPERTIES,
        DetailSectionKey.CRYSTAL,
        DetailSectionKey.SPECTRUM,
        DetailSectionKey.ISOTOPES,
        DetailSectionKey.SOURCES,
    )
    return visibleKeys.map { key ->
        DetailNavigatorTarget(key = key, itemIndex = starts.getValue(key))
    }
}

internal fun detailHeroContentTopPaddingDp(statusBarInsetDp: Float): Float =
    statusBarInsetDp + 76f

internal fun detailNavigationSafeBottomPaddingDp(navigationInsetDp: Float): Float =
    navigationInsetDp + 36f

@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
@Composable
fun ElementDetailScreen(
    element: Element,
    isotopes: List<Isotope>,
    properties: ElementProperties?,
    propertySources: Map<String, ElementPropertySource> = emptyMap(),
    extendedProperties: ElementExtendedProperties? = null,
    isFavorite: Boolean,
    relatedCompounds: List<CompoundReference> = emptyList(),
    allElements: List<Element> = emptyList(),
    note: String,
    noteLoading: Boolean = false,
    noteError: String? = null,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEditNote: () -> Unit,
    onRetryNoteLoad: () -> Unit = {},
    onCompare: () -> Unit,
    onCalculateFormula: (String) -> Unit = {},
    backLabel: String = "返回周期表",
) {
    val context = LocalContext.current
    val largeText = usesLargeTextLayout(LocalDensity.current.fontScale)
    val image: ElementImage? = remember(element.atomicNumber) {
        ElementImageRepository.load(context).byElement[element.atomicNumber]
    }
    val neutronCount = representativeNeutronCount(element.atomicMass, element.atomicNumber)
    val predictionFlags = buildList {
        addAll(properties?.predictionFlags.orEmpty())
        addAll(extendedProperties?.predictionFlags.orEmpty())
    }.distinct()
    var showImageViewer by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val navigatorTargets = remember(predictionFlags.isNotEmpty()) {
        detailNavigatorTargets(hasPredictionNotice = predictionFlags.isNotEmpty())
    }
    val density = LocalDensity.current
    val topBarClearancePx = with(density) { 72.dp.roundToPx() }
    val heroBodyHeight = if (largeText) {
        372.dp + ((density.fontScale - LARGE_TEXT_FONT_SCALE) * 150f)
            .coerceIn(0f, 180f)
            .dp
    } else {
        316.dp
    }
    val heroCollapseOffsetPx = with(density) {
        (heroBodyHeight - 64.dp).toPx()
    }
    val chromeProgress by remember(listState, heroCollapseOffsetPx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / heroCollapseOffsetPx)
                    .coerceIn(0f, 1f)
            }
        }
    }
    val topBarColor = Color(0xFF0D1116).copy(alpha = 0.42f + 0.54f * chromeProgress)
    val topBarScrimAlpha = 0.28f - 0.18f * chromeProgress
    val view = LocalView.current
    val composeStatusBarInsetPx = with(density) {
        WindowInsets.statusBars.getTop(this)
    }
    val platformStatusBarInsetPx = androidx.core.view.ViewCompat.getRootWindowInsets(view)
        ?.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        ?.top
        ?: 0
    val statusBarInsetPx = maxOf(composeStatusBarInsetPx, platformStatusBarInsetPx)
    val statusBarInset = with(density) { statusBarInsetPx.toDp() }
    val navigationBottom = with(density) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }
    val restoreLightStatusIcons = MaterialTheme.colorScheme.background.luminance() > 0.5f
    DisposableEffect(view, restoreLightStatusIcons) {
        val window = (view.context as? android.app.Activity)?.window
        if (window != null) {
            window.statusBarColor = Color.Transparent.toArgb()
            androidx.core.view.WindowCompat.getInsetsController(window, view)
                .isAppearanceLightStatusBars = false
            onDispose {
                androidx.core.view.WindowCompat.getInsetsController(window, view)
                    .isAppearanceLightStatusBars = restoreLightStatusIcons
            }
        } else {
            onDispose { }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize(),
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { padding ->
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(
                    bottom = detailNavigationSafeBottomPaddingDp(navigationBottom.value).dp,
                ),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                item {
                    ElementHero(
                        element = element,
                        image = image,
                        neutronCount = neutronCount,
                        onViewImage = if (image?.hasSampleImage == true) {
                            { showImageViewer = true }
                        } else {
                            null
                        },
                        statusBarInset = statusBarInset,
                        bodyHeight = heroBodyHeight,
                    )
                }
                if (predictionFlags.isNotEmpty()) {
                    item {
                        PredictionNotice(
                            predictionFlags,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
                item {
                    DetailSectionNavigator(
                        targets = navigatorTargets,
                        onNavigate = { target ->
                            coroutineScope.launch {
                                listState.animateScrollToItem(
                                    index = target.itemIndex,
                                    scrollOffset = -topBarClearancePx,
                                )
                            }
                        },
                    )
                }
                item {
                    ElectronSection(element, neutronCount)
                }
                item {
                    ElementInsightSection(
                        element = element,
                        allElements = allElements,
                        properties = properties,
                        extended = extendedProperties,
                    )
                }
                item {
                    RelatedCompoundsSection(
                        element = element,
                        compounds = relatedCompounds,
                        elements = allElements,
                        onCalculateFormula = onCalculateFormula,
                    )
                }
                item {
                    OverviewSection(element, properties, extendedProperties)
                }
                item {
                    PropertiesSection(element, extendedProperties)
                }
                item {
                    ThermodynamicSection(element, properties, extendedProperties)
                }
                item {
                    AtomicSection(element, properties, extendedProperties)
                }
                item {
                    CrystalSection(element, properties, neutronCount)
                }
                item {
                    SpectrumSection(element, properties, extendedProperties)
                }
                item {
                    ElectromagneticSection(properties, extendedProperties)
                }
                item {
                    MaterialPropertiesSection(extendedProperties)
                }
                item {
                    ReactivitySection(element, properties, extendedProperties)
                }
                item {
                    NuclearAndSafetySection(element, extendedProperties)
                }
                item {
                    IsotopeSection(isotopes)
                }
                item {
                    PrevalenceSection(extendedProperties)
                }
                item {
                    NotesSection(
                        element = element,
                        note = note,
                        loading = noteLoading,
                        error = noteError,
                        onEdit = onEditNote,
                        onRetry = onRetryNoteLoad,
                    )
                }
                item {
                    SourceSection(
                        element = element,
                        properties = properties,
                        propertySources = propertySources,
                        extendedProperties = extendedProperties,
                        image = image,
                    )
                }
                item {
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(onClick = onCompare) {
                            Icon(
                                Icons.AutoMirrored.Filled.CompareArrows,
                                contentDescription = null,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("加入对比")
                        }
                        OutlinedButton(onClick = onBack) {
                            Text(backLabel)
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(statusBarInset + 78.dp)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Black.copy(alpha = topBarScrimAlpha + 0.16f),
                            0.52f to Color.Black.copy(alpha = topBarScrimAlpha),
                            1f to Color.Transparent,
                        ),
                    ),
                ),
        )
        TopAppBar(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.18f * chromeProgress)),
            windowInsets = WindowInsets(0, statusBarInsetPx, 0, 0),
            title = {
                if (largeText) {
                    Text(
                        "${element.nameZh} · ${element.symbol}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Column {
                        Text(
                            "元素详情",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            "${element.nameZh} · ${element.symbol}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = Color.White,
                    )
                }
            },
            actions = {
                IconButton(onClick = onCompare) {
                    Icon(
                        Icons.AutoMirrored.Filled.CompareArrows,
                        contentDescription = "将${element.nameZh}加入对比",
                        tint = Color.White,
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavorite) {
                            "取消收藏 ${element.nameZh}"
                        } else {
                            "收藏 ${element.nameZh}"
                        },
                        tint = Color.White,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = topBarColor,
                scrolledContainerColor = topBarColor,
                titleContentColor = Color.White,
                navigationIconContentColor = Color.White,
                actionIconContentColor = Color.White,
            ),
        )
        if (showImageViewer && image?.hasSampleImage == true) {
            ElementImageDialog(
                element = element,
                image = image,
                onDismiss = { showImageViewer = false },
            )
        }
    }
}

@Composable
private fun PredictionNotice(
    predictionFlags: List<String>,
    modifier: Modifier = Modifier,
) {
    val labels = predictionFlags
        .distinct()
        .map(::predictionFieldLabel)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Color(0xFFD79A3A).copy(alpha = 0.07f),
                RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            Icons.Default.Info,
            contentDescription = null,
            tint = Color(0xFFE5AC4D),
            modifier = Modifier.size(19.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "含预测值",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "${labels.joinToString("、")}来自理论预测或上游预测记录，并非全部经过实验测定。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DetailSectionNavigator(
    targets: List<DetailNavigatorTarget>,
    onNavigate: (DetailNavigatorTarget) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = AppVisualTokens.PageGutter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "详情章节",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "快速跳转",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = AppVisualTokens.PageGutter),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(targets, key = { it.key.name }) { target ->
                Surface(
                    onClick = { onNavigate(target) },
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            detailNavigatorIcon(target.key),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            target.key.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            target.key.index,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private fun detailNavigatorIcon(key: DetailSectionKey): ImageVector = when (key) {
    DetailSectionKey.ELECTRON -> Icons.Outlined.Science
    DetailSectionKey.OVERVIEW -> Icons.Outlined.Info
    DetailSectionKey.PROPERTIES -> Icons.Outlined.Thermostat
    DetailSectionKey.CRYSTAL -> Icons.Outlined.GridView
    DetailSectionKey.SPECTRUM -> Icons.Outlined.Waves
    DetailSectionKey.ISOTOPES -> Icons.Outlined.BubbleChart
    DetailSectionKey.SOURCES -> Icons.Outlined.Link
    else -> Icons.Outlined.Info
}

internal fun predictionFieldLabel(flag: String): String = when (flag) {
    "standardState" -> "标准状态"
    "oxidationStates" -> "氧化态"
    "crystalSystem" -> "晶系"
    "crystalStructure" -> "晶体结构"
    "latticeParameterPm" -> "晶格参数"
    "atomicRadiusPm" -> "原子半径"
    "firstIonizationEv" -> "第一电离能"
    "electronAffinityEv" -> "电子亲和能"
    "thermalConductivity" -> "热导率"
    "molarHeatCapacity" -> "摩尔热容"
    "groundStateMagneticMomentBm" -> "基态原子磁矩"
    else -> flag
}

@Composable
private fun ElementImageDialog(
    element: Element,
    image: ElementImage,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050708)),
        ) {
            ElementSampleImage(
                image = image,
                element = element,
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 72.dp),
                contentScale = ContentScale.Fit,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.94f)),
                        ),
                    ),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(50)),
            ) {
                Icon(Icons.Default.Close, contentDescription = "关闭原图", tint = Color.White)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    "${element.nameZh} · ${element.symbol}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    imageTitleZh(image.title),
                    color = Color.White.copy(alpha = 0.84f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${imageAttributionZh(image.attribution)} · ${imageLicenseZh(image.license)}",
                    color = Color.White.copy(alpha = 0.62f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ElementHero(
    element: Element,
    image: ElementImage?,
    neutronCount: Int?,
    onViewImage: (() -> Unit)?,
    statusBarInset: Dp,
    bodyHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val largeText = usesLargeTextLayout(density.fontScale)
    val heroHeight = bodyHeight + statusBarInset
    val accent = element.category.color
    val openImage = onViewImage

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .clip(RoundedCornerShape(0.dp))
            .background(Color(0xFF1A1D22))
            .pointerInput(openImage) {
                if (openImage != null) {
                    detectTapGestures(onTap = { openImage() })
                }
            }
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "${element.nameZh}，原子序数 ${element.atomicNumber}，" +
                    "相对原子质量 ${element.atomicMassDisplay}，${element.category.displayName}"
            },
    ) {
        ElementSampleImage(
            image = image,
            element = element,
            modifier = Modifier.matchParentSize(),
            overlayAccent = accent,
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Black.copy(alpha = 0.46f),
                            0.28f to Color.Black.copy(alpha = 0.08f),
                            0.58f to Color.Black.copy(alpha = 0.36f),
                            1f to Color.Black.copy(alpha = 0.96f),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 20.dp,
                    top = detailHeroContentTopPaddingDp(statusBarInset.value).dp,
                    end = 20.dp,
                    bottom = 18.dp,
                ),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (element.isRadioactive) HeroTag("放射性")
                    if (element.isSynthetic) HeroTag("人工合成")
                    if (image?.hasSampleImage != true) HeroTag("示意图")
                }
                if (openImage != null) {
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = openImage,
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.Black.copy(alpha = 0.44f), RoundedCornerShape(6.dp)),
                    ) {
                        Icon(
                            Icons.Default.Fullscreen,
                            contentDescription = "查看${element.nameZh}原图",
                            tint = Color.White,
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (largeText) {
                    Text(
                        element.symbol,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = NunitoSymbol),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        element.nameZh,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        "${element.nameEn} · Z=${element.atomicNumber}",
                        color = Color.White.copy(alpha = 0.76f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            element.symbol,
                            color = Color.White,
                            style = MaterialTheme.typography.displayLarge.copy(fontFamily = NunitoSymbol),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 8.dp),
                        ) {
                            Text(
                                element.nameZh,
                                color = Color.White,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics { heading() },
                            )
                            Text(
                                "${element.nameEn} · Z=${element.atomicNumber}",
                                color = Color.White.copy(alpha = 0.76f),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (largeText) {
                    HeroAtomicMass(element)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        HeroCategoryBadge(element)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeroAtomicMass(element, Modifier.weight(1f))
                        HeroCategoryBadge(element, Modifier.padding(start = 10.dp))
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.dp)
                .background(accent),
        )
    }
}

@Composable
private fun HeroAtomicMass(
    element: Element,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            "相对原子质量",
            color = Color.White.copy(alpha = 0.66f),
            style = MaterialTheme.typography.labelSmall,
        )
        Text(
            "${element.atomicMassDisplay} u",
            color = Color.White,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
        )
        Text(
            "电子层  ${element.electronShells.joinToString(" · ")}",
            color = Color.White.copy(alpha = 0.78f),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HeroCategoryBadge(
    element: Element,
    modifier: Modifier = Modifier,
) {
    val background = element.category.color
    val contentColor = if (background.luminance() > 0.55f) {
        Color(0xFF111417)
    } else {
        Color.White
    }
    Surface(
        modifier = modifier,
        color = background,
        contentColor = contentColor,
        shape = RoundedCornerShape(6.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                "元素分类",
                color = contentColor.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelSmall,
            )
            Text(
                element.category.displayName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HeroTag(text: String) {
    Surface(
        color = Color.Black.copy(alpha = 0.42f),
        contentColor = Color.White,
        shape = RoundedCornerShape(6.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun HeroMetric(label: String, value: String) {
    Surface(
        color = Color.White.copy(alpha = 0.12f),
        contentColor = Color.White,
        shape = RoundedCornerShape(6.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                label,
                color = Color.White.copy(alpha = 0.66f),
                style = MaterialTheme.typography.labelSmall,
            )
            Text(
                value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ElectronSection(element: Element, neutronCount: Int?) {
    val accent = MaterialTheme.colorScheme.primary
    DetailSection(
        index = DetailSectionKey.ELECTRON.index,
        title = "电子层结构",
        subtitle = "按主层与 s/p/d/f 亚层展示电子占据，不代表空间轨道形状",
        accent = accent,
        icon = Icons.Default.Science,
    ) {
        ElectronShellDiagram(
            shells = element.electronShells,
            atomicNumber = element.atomicNumber,
            electronConfiguration = element.electronConfiguration,
            neutronCount = neutronCount,
            accent = accent,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shellNames.forEachIndexed { index, shellName ->
                val count = element.electronShells.getOrNull(index) ?: return@forEachIndexed
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(accent, androidx.compose.foundation.shape.CircleShape),
                        )
                        Text(
                            "$shellName 层  $count",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CountTile("电子", element.atomicNumber.toString(), accent, Modifier.weight(1f))
            CountTile("质子", element.atomicNumber.toString(), accent, Modifier.weight(1f))
            CountTile(
                "中子",
                neutronCount?.toString() ?: "—",
                accent,
                Modifier.weight(1f),
            )
        }
        Text(
            "中子数按常用原子量取整估算；精确值取决于具体核素。",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
        if (element.electronConfigurationQualifier != null) {
            NoteLine("电子排布为${element.electronConfigurationQualifier}值，详见数据来源说明。")
        }
    }
}

@Composable
private fun CountTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(accent.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value,
            color = accent,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun OverviewSection(
    element: Element,
    properties: ElementProperties?,
    extendedProperties: ElementExtendedProperties?,
) {
    DetailSection(
        index = DetailSectionKey.OVERVIEW.index,
        title = "元素概览",
        subtitle = "名称、发现信息与标准状态",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Info,
    ) {
        val alternativeNames = extendedProperties?.alternativeNames.orEmpty()
        PropertyList(
            rows = listOf(
                "中文名" to element.nameZh,
                "其他名称" to alternativeNames.joinToString(" · ", transform = ::alternativeNameZh),
                "拉丁名" to extendedProperties?.latinName.orEmpty()
                    .ifBlank { properties?.latinName.orEmpty() },
                "发现年份" to element.discoveryYear,
                "发现者" to discovererZh(
                    extendedProperties?.discoverer.orEmpty()
                        .ifBlank { properties?.discoveredBy.orEmpty() },
                ),
                "CAS 号" to extendedProperties?.casNumber.orEmpty()
                    .ifBlank { properties?.casNumber.orEmpty() },
                "外观" to appearanceZh(
                    extendedProperties?.appearance.orEmpty()
                        .ifBlank { properties?.appearance.orEmpty() },
                ),
                "颜色" to colorZh(
                    extendedProperties?.color.orEmpty()
                        .ifBlank { properties?.color.orEmpty() },
                ),
                "标准状态" to element.standardStateZh,
                "元素分类" to element.category.displayName,
                "周期 / 族" to "${element.period} 周期 · ${element.groupDisplay}",
                "区块" to element.blockDisplay,
            ),
        )
        if (element.nameZhNote.isNotBlank()) {
            NoteLine(element.nameZhNote)
        }
        if (element.description.isNotBlank()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Text(
                element.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PropertiesSection(
    element: Element,
    extendedProperties: ElementExtendedProperties?,
) {
    DetailSection(
        index = DetailSectionKey.PROPERTIES.index,
        title = "基础物性",
        subtitle = "温度同时换算为摄氏与华氏温标",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Thermostat,
    ) {
        PropertyList(
            rows = listOf(
                "原子序数" to element.atomicNumber.toString(),
                "相对原子质量" to element.atomicMassDisplay,
                "密度" to element.density,
                "液态密度" to liquidDensityZh(extendedProperties?.liquidDensity.orEmpty()),
                "气体分子形态" to gasPhaseZh(extendedProperties?.gasPhase.orEmpty()),
                "熔点" to temperatureWithCelsius(element.meltingPoint),
                "沸点" to temperatureWithCelsius(element.boilingPoint),
            ),
        )
        if (element.atomicMassReferenceYear != null) {
            NoteLine("相对原子质量参考年份：${element.atomicMassReferenceYear}。")
        }
        if (element.atomicMassNote.isNotBlank()) {
            NoteLine(element.atomicMassNote)
        }
    }
}

@Composable
private fun ThermodynamicSection(
    element: Element,
    properties: ElementProperties?,
    extendedProperties: ElementExtendedProperties?,
) {
    DetailSection(
        index = DetailSectionKey.THERMODYNAMICS.index,
        title = "热力学与相态",
        subtitle = "标准状态及热学性质",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Waves,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PhaseVisual(
                standardState = element.standardState,
                accent = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    element.standardStateZh,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "标准状态（通常按 298.15 K、100 kPa）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PropertyList(
            rows = listOf(
                "熔化热" to properties?.fusionHeat.orEmpty(),
                "汽化热" to properties?.vaporizationHeat.orEmpty(),
                "比热容" to properties?.specificHeat.orEmpty(),
                "摩尔热容" to properties?.molarHeatCapacity.orEmpty(),
                "热膨胀系数" to properties?.thermalExpansion.orEmpty(),
                "热导率" to thermalConductivityZh(
                    properties?.thermalConductivity.orEmpty(),
                ),
                "临界温度" to kelvinWithCelsius(extendedProperties?.criticalTemperature),
                "临界压力" to pressureText(extendedProperties?.criticalPressure),
            ),
        )
        NoteLine("液态密度仅在来源明确给出时显示，不代表标准状态下的密度。")
    }
}

@Composable
private fun AtomicSection(
    element: Element,
    properties: ElementProperties?,
    extendedProperties: ElementExtendedProperties?,
) {
    DetailSection(
        index = DetailSectionKey.ATOMIC.index,
        title = "原子与化学性质",
        subtitle = "电子排布、氧化态与原子尺度",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Science,
    ) {
        PropertyList(
            rows = listOf(
                "电子排布" to element.electronConfiguration,
                "价电子数" to extendedProperties?.valenceElectrons?.toString().orEmpty(),
                "第一电离能" to properties?.firstIonizationEv?.let { "${formatDecimal(it)} eV" }.orEmpty(),
                "电子亲和能" to properties?.electronAffinityEv?.let { "${formatDecimal(it)} eV" }.orEmpty(),
                "原子半径" to radiusText(
                    properties?.atomicRadiusPm,
                    atomicRadiusTypeZh(properties?.atomicRadiusType.orEmpty()),
                ),
                "计算半径" to properties?.calculatedRadiusPm?.let { "$it pm" }.orEmpty(),
                "共价半径" to properties?.covalentRadiusPm?.let { "$it pm" }.orEmpty(),
                "范德华半径" to properties?.vanDerWaalsRadiusPm?.let { "$it pm" }.orEmpty(),
            ),
        )
    }
}

@Composable
private fun CrystalSection(element: Element, properties: ElementProperties?, neutronCount: Int?) {
    DetailSection(
        index = DetailSectionKey.CRYSTAL.index,
        title = "晶体与晶格",
        subtitle = "晶系、空间群与晶胞示意",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.GridView,
    ) {
        CrystalCellDiagram(
            crystalSystem = properties?.crystalSystem.orEmpty(),
            structureType = properties?.structureType.orEmpty(),
            standardState = element.standardState,
            accent = MaterialTheme.colorScheme.primary,
        )
        val phase = phaseKind(element.standardState)
        val nonSolidReference = phase == PhaseKind.GAS || phase == PhaseKind.LIQUID
        if (nonSolidReference && properties?.crystalSystem?.isNotBlank() == true) {
            NoteLine(
                "该元素在标准状态下为${element.standardStateZh}；下方晶格为来源明确给出的" +
                    "低温参考结构，不代表常温标准状态。",
            )
        }
        PropertyList(
            rows = listOf(
                "晶系" to crystalSystemZh(properties?.crystalSystem.orEmpty()),
                "结构类型" to structureTypeZh(properties?.structureType.orEmpty()),
                "空间群" to spaceGroupZh(properties?.spaceGroup.orEmpty()),
                "空间群编号" to properties?.spaceGroupNumber?.toString().orEmpty(),
                "晶格参数" to properties?.latticeParameters.orEmpty(),
                "轴比" to properties?.axisRatio.orEmpty(),
                "德拜温度" to properties?.debyeTemperature.orEmpty(),
            ),
        )
        if (properties?.structureNote?.isNotBlank() == true) {
            Text(
                text = structureNoteZh(properties.structureNote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "图示只使用本地晶系与结构原型字段；轴示意不补绘原子，原子原型也" +
                "不表示真实坐标、键长或晶胞尺寸。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (neutronCount != null && element.atomicNumber <= 20) {
            NoteLine("当前核素质量数近似为 ${element.atomicNumber + neutronCount}。")
        }
    }
}

@Composable
private fun SpectrumSection(
    element: Element,
    properties: ElementProperties?,
    extendedProperties: ElementExtendedProperties?,
) {
    val lines = extendedProperties?.emissionLinesNm
        ?.takeIf { it.isNotEmpty() }
        ?: properties?.emissionLinesNm.orEmpty()
    val visibleLines = visibleSpectrumLines(lines)
    val hiddenLineCount = lines.size - visibleLines.size
    val source = extendedProperties?.emissionSpectrumSource
        .orEmpty()
        .ifBlank { properties?.spectrumSource.orEmpty() }
    val note = extendedProperties?.emissionSpectrumNote.orEmpty()
    DetailSection(
        index = DetailSectionKey.SPECTRUM.index,
        title = "发射光谱",
        subtitle = "按本地谱线数据绘制的可见光区参考",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Science,
    ) {
        EmissionSpectrum(linesNm = lines)
        if (visibleLines.isEmpty()) {
            NoteLine(
                "本地数据尚未收录 ${element.nameZh} 的可追溯谱线，因此不绘制虚构谱线；" +
                    "上方彩色带仅为可见光顺序参考。",
            )
        } else {
            Text(
                visibleLines.joinToString(" · ") { "${formatDecimal(it)} nm" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (source.isNotBlank()) {
                NoteLine("谱线来源：${spectrumSourceZh(source)}")
            }
            if (note.isNotBlank()) {
                NoteLine(spectrumNoteZh(note))
            }
        }
        if (hiddenLineCount > 0) {
            NoteLine("另有 $hiddenLineCount 条本地谱线位于 380-780 nm 可见光区之外，未在图中绘制。")
        }
    }
}

@Composable
private fun ElectromagneticSection(
    properties: ElementProperties?,
    extendedProperties: ElementExtendedProperties?,
) {
    DetailSection(
        index = DetailSectionKey.ELECTROMAGNETIC.index,
        title = "电磁性质",
        subtitle = "磁性、导电性与超导信息",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Waves,
    ) {
        PropertyList(
            rows = listOf(
                "磁性类型" to magneticOrderingZh(
                    extendedProperties?.magneticOrdering.orEmpty()
                        .ifBlank { properties?.magneticOrdering.orEmpty() },
                ),
                "基态原子磁矩" to properties?.groundStateMagneticMomentBm
                    ?.let { "${formatDecimal(it)} μB" }
                    .orEmpty(),
                "体积磁化率" to magneticSusceptibilityZh(
                    extendedProperties?.magneticSusceptibilityVolume.orEmpty(),
                ),
                "质量磁化率" to magneticSusceptibilityZh(
                    extendedProperties?.magneticSusceptibilityMass.orEmpty(),
                ),
                "摩尔磁化率" to magneticSusceptibilityZh(
                    extendedProperties?.magneticSusceptibilityMolar.orEmpty(),
                ),
                "居里点" to kelvinWithCelsius(extendedProperties?.curiePoint),
                "奈尔点" to kelvinWithCelsius(extendedProperties?.neelPoint),
                "导电类型" to electricalTypeZh(
                    extendedProperties?.electricalType.orEmpty()
                        .ifBlank { properties?.electricalType.orEmpty() },
                ),
                "电导率" to extendedProperties?.electricalConductivity
                    ?.let { "${formatDecimal(it)} S/m" }
                    .orEmpty()
                    .ifBlank { properties?.electricalConductivity.orEmpty() },
                "电阻率" to extendedProperties?.resistivity
                    ?.let { "${formatDecimal(it)} Ω·m" }
                    .orEmpty()
                    .ifBlank { properties?.resistivity.orEmpty() },
                "超导点" to extendedProperties?.superconductingPoint
                    ?.let(::kelvinWithCelsius)
                    .orEmpty()
                    .ifBlank { properties?.superconductingPoint.orEmpty() },
            ),
        )
        NoteLine("基态原子磁矩描述单个原子的磁矩，不等同于材料的长程磁有序或铁磁性。")
    }
}

@Composable
private fun MaterialPropertiesSection(extendedProperties: ElementExtendedProperties?) {
    DetailSection(
        index = DetailSectionKey.MATERIAL.index,
        title = "材料与力学性质",
        subtitle = "硬度、弹性与工程参考值",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Science,
    ) {
        PropertyList(
            rows = listOf(
                "莫氏硬度" to extendedProperties?.mohsHardness
                    ?.let(::formatDecimal)
                    .orEmpty(),
                "布氏硬度" to extendedProperties?.brinellHardnessMpa
                    ?.let { "${formatDecimal(it)} MPa" }
                    .orEmpty(),
                "维氏硬度" to extendedProperties?.vickersHardnessMpa
                    ?.let { "${formatDecimal(it)} MPa" }
                    .orEmpty(),
                "体积模量" to extendedProperties?.bulkModulusGpa
                    ?.let { "${formatDecimal(it)} GPa" }
                    .orEmpty(),
                "杨氏模量" to extendedProperties?.youngModulusGpa
                    ?.let { "${formatDecimal(it)} GPa" }
                    .orEmpty(),
                "剪切模量" to extendedProperties?.shearModulusGpa
                    ?.let { "${formatDecimal(it)} GPa" }
                    .orEmpty(),
                "泊松比" to extendedProperties?.poissonRatio
                    ?.let(::formatDecimal)
                    .orEmpty(),
                "声速" to extendedProperties?.speedOfSoundMs
                    ?.let { "${formatDecimal(it)} m/s" }
                    .orEmpty(),
                "摩尔体积" to extendedProperties?.molarVolume.orEmpty(),
                "折射率" to extendedProperties?.refractiveIndex
                    ?.let(::formatDecimal)
                    .orEmpty(),
                "参考价格" to costZh(extendedProperties?.costPer100g.orEmpty())
                    .ifBlank {
                        extendedProperties?.pricePerKgUsd
                            ?.let { "${formatDecimal(it)} 美元/kg" }
                            .orEmpty()
                    },
            ),
        )
        NoteLine("硬度与模量受纯度、温度、晶体取向和样品形态影响，不能替代工程材料手册。")
    }
}

@Composable
private fun ReactivitySection(
    element: Element,
    properties: ElementProperties?,
    extendedProperties: ElementExtendedProperties?,
) {
    DetailSection(
        index = DetailSectionKey.REACTIVITY.index,
        title = "电化学与反应性",
        subtitle = "氧化态、离子电荷与电极电位",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Science,
    ) {
        PropertyList(
            rows = listOf(
                "电负性" to element.electronegativity.withScale(element.electronegativityScale),
                "离子电荷" to properties?.ionCharge.orEmpty(),
                "标准电极电势" to properties?.standardElectrodePotential.orEmpty(),
            ),
        )
        Text(
            "常见氧化态",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val states = properties?.oxidationStates
            ?.split(',', '，', ';', '；')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        if (states.isEmpty()) {
            MissingLine("暂无可靠氧化态数据")
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                states.forEach { state ->
                    val color = when {
                        state.startsWith("+") -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(21.dp))
                            .background(color.copy(alpha = 0.11f), RoundedCornerShape(21.dp))
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            state,
                            color = color,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        NoteLine("标准电极电势和离子电荷只反映来源中明确列出的常见条件，不代表全部溶液、温度和配合物环境。")
    }
}

@Composable
private fun NuclearAndSafetySection(
    element: Element,
    extendedProperties: ElementExtendedProperties?,
) {
    DetailSection(
        index = DetailSectionKey.NUCLEAR.index,
        title = "核性质与安全信息",
        subtitle = "半衰期、燃烧危害与 NFPA 标识",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.LocalFireDepartment,
    ) {
        PropertyList(
            rows = listOf(
                "放射性" to when {
                    extendedProperties == null && !element.isRadioactive -> "否"
                    extendedProperties == null -> "是"
                    extendedProperties.radioactive -> "是"
                    else -> "否"
                },
                "代表性半衰期" to halfLifeZh(extendedProperties?.halfLife.orEmpty()),
                "中子截面" to extendedProperties?.neutronCrossSectionBarns
                    ?.let { "${formatDecimal(it)} ${neutronCrossSectionUnitZh()}" }
                    .orEmpty(),
                "自燃点" to kelvinWithCelsius(extendedProperties?.autoignitionPoint),
                "闪点" to kelvinWithCelsius(extendedProperties?.flashPoint),
                "DOT 危害分类" to extendedProperties?.dotHazardClass.orEmpty(),
                "PubChem CID" to extendedProperties?.pubchemCid?.toString().orEmpty(),
                "RTECS" to extendedProperties?.rtecs.orEmpty(),
            ),
        )
        Text(
            "NFPA 704",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (extendedProperties == null ||
            listOf(
                extendedProperties.nfpaHealth,
                extendedProperties.nfpaFlammability,
                extendedProperties.nfpaInstability,
                extendedProperties.nfpaSpecial,
            ).all { it == null }
        ) {
            MissingLine("NFPA 等级暂无可靠数据")
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NfpaTile(
                    label = "健康",
                    value = extendedProperties?.nfpaHealth?.toString(),
                    color = Color(0xFF2F6FB3),
                    modifier = Modifier.weight(1f),
                )
                NfpaTile(
                    label = "燃烧",
                    value = extendedProperties?.nfpaFlammability?.toString(),
                    color = Color(0xFFC34040),
                    modifier = Modifier.weight(1f),
                )
                NfpaTile(
                    label = "反应",
                    value = extendedProperties?.nfpaInstability?.toString(),
                    color = Color(0xFFE0A526),
                    modifier = Modifier.weight(1f),
                )
                NfpaTile(
                    label = "特殊",
                    value = extendedProperties?.nfpaSpecial,
                    color = Color(0xFF5E6D82),
                    modifier = Modifier.weight(1f),
                )
            }
            NoteLine("特殊危害栏中的空白表示来源未给出 W、OX、SA 等代码。")
        }
        NoteLine("半衰期按来源给出的代表性同位素显示；不同核素的半衰期可能相差极大。")
    }
}

@Composable
private fun NfpaTile(
    label: String,
    value: String?,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.09f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value ?: "—",
            color = color,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun PrevalenceSection(extendedProperties: ElementExtendedProperties?) {
    DetailSection(
        index = DetailSectionKey.PREVALENCE.index,
        title = "环境丰度",
        subtitle = "宇宙、太阳、地壳、海洋、陨石与人体中的含量",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Public,
    ) {
        PropertyList(
            rows = listOf(
                "宇宙" to abundanceZh(extendedProperties?.universeAbundance.orEmpty()),
                "太阳" to abundanceZh(extendedProperties?.solarAbundance.orEmpty()),
                "地壳" to abundanceZh(extendedProperties?.crustAbundance.orEmpty()),
                "海洋" to abundanceZh(extendedProperties?.oceanAbundance.orEmpty()),
                "陨石" to abundanceZh(extendedProperties?.meteoriteAbundance.orEmpty()),
                "人体" to abundanceZh(extendedProperties?.humanAbundance.orEmpty()),
            ),
        )
        NoteLine("丰度单位以来源字段为准；零值表示上游记录为零或低于其报告精度。")
    }
}

@Composable
private fun NotesSection(
    element: Element,
    note: String,
    loading: Boolean,
    error: String?,
    onEdit: () -> Unit,
    onRetry: () -> Unit,
) {
    DetailSection(
        index = DetailSectionKey.NOTES.index,
        title = "我的笔记",
        subtitle = "仅保存在当前设备",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Edit,
    ) {
        when {
            loading -> Text("正在读取本机笔记…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            error != null -> Text(
                error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            note.isBlank() -> Text(
                "还没有关于${element.nameZh}的笔记。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> Text(note, style = MaterialTheme.typography.bodyLarge)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (error != null) {
                OutlinedButton(onClick = onRetry) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("重试读取")
                }
            }
            Button(onClick = onEdit, enabled = !loading) {
                Icon(Icons.Default.Edit, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        error != null -> "查看笔记"
                        note.isBlank() -> "添加笔记"
                        else -> "编辑笔记"
                    },
                )
            }
        }
    }
}

@Composable
private fun IsotopeSection(isotopes: List<Isotope>) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    DetailSection(
        index = DetailSectionKey.ISOTOPES.index,
        title = "同位素",
        subtitle = "已清洗、可追溯的核素记录",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Science,
    ) {
        if (isotopes.isEmpty()) {
            MissingLine("暂无可用同位素记录")
            return@DetailSection
        }
        Text(
            "共 ${isotopes.size} 条。质量与半衰期空缺显示为“—”，不会用推测值补全。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val displayed = if (showAll) isotopes else isotopes.take(12)
        Column(modifier = Modifier.fillMaxWidth()) {
            IsotopeHeader()
            displayed.forEachIndexed { index, isotope ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                }
                IsotopeRow(isotope)
            }
        }
        if (isotopes.size > 12) {
            TextButton(onClick = { showAll = !showAll }) {
                Text(
                    if (showAll) {
                        "收起，仅显示前 12 条"
                    } else {
                        "显示全部 ${isotopes.size} 条"
                    },
                )
            }
        }
    }
}

@Composable
private fun IsotopeHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "核素",
            modifier = Modifier.weight(1.2f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text("质量", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        Text("半衰期", modifier = Modifier.weight(1.25f), style = MaterialTheme.typography.labelMedium)
        Text("自旋", modifier = Modifier.weight(0.65f), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun IsotopeRow(isotope: Isotope) {
    val period = isotopePeriodLabel(isotope)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp)
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "核素 ${isotope.nucleid}，质量 ${isotope.mass?.toString() ?: "缺失"}，" +
                    "半衰期 $period，自旋 ${isotope.spin.ifBlank { "缺失" }}"
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            isotope.nucleid,
            modifier = Modifier.weight(1.2f),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            isotope.mass?.let(::formatDecimal) ?: "—",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(period, modifier = Modifier.weight(1.25f), style = MaterialTheme.typography.bodySmall)
        Text(
            isotope.spin.ifBlank { "—" },
            modifier = Modifier.weight(0.65f),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun SourceSection(
    element: Element,
    properties: ElementProperties?,
    propertySources: Map<String, ElementPropertySource>,
    extendedProperties: ElementExtendedProperties?,
    image: ElementImage?,
) {
    var showImageAttribution by rememberSaveable { mutableStateOf(false) }
    DetailSection(
        index = DetailSectionKey.SOURCES.index,
        title = "数据与图片署名",
        subtitle = "离线数据边界与来源",
        accent = MaterialTheme.colorScheme.primary,
        icon = Icons.Default.Info,
    ) {
        Text(
            "基础数据：${propertySourceNameZh(element.source)}",
            style = MaterialTheme.typography.bodySmall,
        )
        if (!properties?.sourceIds.isNullOrEmpty()) {
            Text(
                "补充数据：${properties!!.sourceIds.joinToString(" · ") { sourceId ->
                    propertySourceNameZh(
                        id = sourceId,
                        fallbackTitle = propertySources[sourceId]?.title.orEmpty(),
                    )
                }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!extendedProperties?.sourceIds.isNullOrEmpty()) {
            Text(
                "材料、核与丰度数据：${extendedProperties.sourceIds.joinToString(" · ") { sourceId ->
                    propertySourceNameZh(sourceId)
                }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (image?.hasSampleImage == true) {
            Text("元素图像：${imageTitleZh(image.title)}", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { showImageAttribution = !showImageAttribution }) {
                Text(if (showImageAttribution) "收起图片署名" else "查看图片署名与许可")
            }
            if (showImageAttribution) {
                Text(
                    "${imageAttributionZh(image.attribution)}\n${image.sourceUrl}\n" +
                        "许可：${imageLicenseZh(image.license)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (image != null) {
            Text("样品照片：暂无公开样品照片。", style = MaterialTheme.typography.bodySmall)
            Text(
                "图像署名记录：${imageAttributionZh(image.attribution)}\n${image.sourceUrl}\n" +
                    "许可：${imageLicenseZh(image.license)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        NoteLine(
            "核心元素与参考资料、收藏、笔记和草稿均可离线使用；联网仅用于你主动触发的" +
                "版本检查、更新下载，以及打开外部链接。",
        )
    }
}

@Composable
internal fun DetailSection(
    index: String,
    title: String,
    subtitle: String,
    accent: Color,
    icon: ImageVector,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .revealOnEntry(travelPx = 10f)
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0f to accent.copy(alpha = 0.16f),
                            0.46f to accent.copy(alpha = 0.045f),
                            1f to Color.Transparent,
                        ),
                    ),
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    index,
                    modifier = Modifier.width(24.dp),
                    color = accent,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.Bold,
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(accent.copy(alpha = 0.14f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        HorizontalDivider(
            color = accent.copy(alpha = 0.42f),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
        )
    }
}

@Composable
private fun PropertyList(rows: List<Pair<String, String>>) {
    val stacked = usesLargeTextLayout(LocalDensity.current.fontScale)
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        rows.forEachIndexed { index, (label, value) ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 9.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                )
            }
            PropertyRow(label, value, stacked)
        }
    }
}

@Composable
private fun PropertyRow(label: String, value: String, stacked: Boolean) {
    val displayValue = value.ifBlank { "暂无可靠数据" }
    val missing = value.isBlank()
    val useStacked = stacked || value.length > 22
    if (useStacked) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                displayValue,
                style = MaterialTheme.typography.bodyLarge,
                color = if (missing) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                label,
                modifier = Modifier.weight(0.38f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                displayValue,
                modifier = Modifier.weight(0.62f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.End,
                fontWeight = if (missing) FontWeight.Normal else FontWeight.Medium,
                color = if (missing) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun NoteLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun MissingLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun radiusText(value: Int?, type: String): String = when {
    value == null -> ""
    type.isBlank() -> "$value pm"
    else -> "$value pm · $type"
}

private fun String.withScale(scale: String): String = when {
    isBlank() -> ""
    scale.isBlank() -> this
    else -> "$this · ${electronegativityScaleZh(scale)}"
}

internal fun representativeNeutronCount(atomicMass: String, atomicNumber: Int): Int? {
    val numbers = Regex("""\d+(?:\.\d+)?""")
        .findAll(atomicMass)
        .mapNotNull { it.value.toDoubleOrNull() }
        .filter { it in 0.5..400.0 }
        .toList()
    if (numbers.isEmpty()) return null
    val representativeMass = if (atomicMass.trimStart().startsWith("[") && numbers.size >= 2) {
        (numbers[0] + numbers[1]) / 2.0
    } else {
        numbers.first()
    }
    return (representativeMass.roundToInt() - atomicNumber).takeIf { it >= 0 }
}

internal fun kelvinWithCelsius(kelvin: Double?): String =
    kelvin?.let { temperatureWithCelsius("${formatDecimal(it)} K") }.orEmpty()

internal fun pressureText(pascals: Double?): String = when {
    pascals == null -> ""
    abs(pascals) >= 1_000_000.0 -> "${formatDecimal(pascals / 1_000_000.0)} MPa"
    abs(pascals) >= 1_000.0 -> "${formatDecimal(pascals / 1_000.0)} kPa"
    else -> "${formatDecimal(pascals)} Pa"
}

internal fun temperatureWithCelsius(value: String): String {
    val kelvin = Regex("""(-?\d+(?:\.\d+)?)\s*K""")
        .find(value)
        ?.groupValues
        ?.getOrNull(1)
        ?.toDoubleOrNull()
        ?: return value
    val celsius = kelvin - 273.15
    val fahrenheit = kelvin * 9.0 / 5.0 - 459.67
    return "${formatTemperature(kelvin)} K · ${formatTemperature(celsius)} °C · " +
        "${formatTemperature(fahrenheit)} °F"
}

internal fun gasPhaseZh(value: String): String = when (value.trim().lowercase()) {
    "" -> ""
    "diatomic" -> "双原子分子"
    "monoatomic" -> "单原子"
    else -> value
}

internal fun thermalConductivityZh(value: String): String =
    value.replace(
        "(source scalar; graphite is strongly anisotropic)",
        "（来源标量值；石墨具有显著各向异性）",
    )

internal fun halfLifeZh(value: String): String {
    if (value.isBlank()) return value
    val units = listOf(
        "milliseconds" to "毫秒",
        "seconds" to "秒",
        "minutes" to "分钟",
        "hours" to "小时",
        "days" to "天",
        "years" to "年",
    )
    var translated = value
    units.forEach { (source, target) ->
        translated = translated.replace(source, target, ignoreCase = true)
    }
    return translated
}

internal fun abundanceZh(value: String): String = value
    .replace(Regex("""\s*(%)\s+by\s+mass""", RegexOption.IGNORE_CASE), "（质量分数）$1")
    .replace(Regex("""\s*(%)\s+by\s+volume""", RegexOption.IGNORE_CASE), "（体积分数）$1")
    .replace(Regex("""\s*(%)\s+by\s+atoms""", RegexOption.IGNORE_CASE), "（原子分数）$1")

internal fun magneticSusceptibilityZh(value: String): String = value
    .replace(
        Regex("""\s*\(dimensionless SI volume susceptibility\)""", RegexOption.IGNORE_CASE),
        "（无量纲，SI 体积磁化率）",
    )

private fun formatTemperature(value: Double): String =
    BigDecimal.valueOf(value)
        .setScale(2, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()

internal fun formatDecimal(value: Double): String {
    if (!value.isFinite()) return "—"
    if (abs(value) >= 1e7 || (abs(value) in 0.0..1e-5 && value != 0.0)) {
        return java.lang.Double.toString(value)
    }
    return BigDecimal.valueOf(value)
        .setScale(if (abs(value - value.roundToInt()) < 1e-9) 0 else 4, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
}

private fun isotopePeriodLabel(isotope: Isotope): String =
    when {
        isotope.stable -> "稳定"
        isotope.period != null -> {
            val number = formatIsotopePeriodValue(isotope.period)
            val displayNumber = "${isotope.periodQualifier.orEmpty()}$number"
            if (isotope.periodUnitLabel.isBlank()) displayNumber
            else "$displayNumber ${isotope.periodUnitLabel}"
        }
        else -> "—"
    }

internal fun formatIsotopePeriodValue(value: Double): String =
    when {
        value == 0.0 -> "0"
        abs(value) < 1e-6 || abs(value) >= 1e12 ->
            java.lang.Double.toString(value)
        else -> BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

internal const val LARGE_TEXT_FONT_SCALE = 1.3f

internal fun usesLargeTextLayout(fontScale: Float): Boolean =
    fontScale > LARGE_TEXT_FONT_SCALE

private val shellNames = listOf("K", "L", "M", "N", "O", "P", "Q")

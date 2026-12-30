package io.github.periodictable.maintain.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.ElementExtendedProperties
import io.github.periodictable.maintain.data.ElementProperties
import io.github.periodictable.maintain.data.ElementSortField
import io.github.periodictable.maintain.data.sortElements
import io.github.periodictable.maintain.data.subtitleFor
import kotlin.math.roundToInt

private val LocalPeriodicTableTextMeasurer =
    staticCompositionLocalOf<TextMeasurer?> { null }

/**
 * A self-contained periodic table renderer.
 *
 * The caller owns the preference lifecycle. Passing [initialPreferences] is
 * sufficient for a standalone caller; pass the newly emitted value to
 * [PeriodicTablePreferences.toStorageString] to persist it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvancedPeriodicTable(
    elements: List<Element>,
    onElementClick: (Element) -> Unit,
    modifier: Modifier = Modifier,
    initialPreferences: PeriodicTablePreferences = PeriodicTablePreferences(),
    showControls: Boolean = true,
    onPreferencesChange: (PeriodicTablePreferences) -> Unit = {},
    metricValue: (Element, ElementCellMetric) -> String? = ::defaultMetricValue,
    elementProperties: Map<Int, ElementProperties> = emptyMap(),
    elementExtendedProperties: Map<Int, ElementExtendedProperties> = emptyMap(),
) {
    var form by rememberSaveable {
        mutableStateOf(initialPreferences.normalized().form)
    }
    var cellMetric by rememberSaveable {
        mutableStateOf(initialPreferences.normalized().cellMetric)
    }
    var lanthanidesExpanded by rememberSaveable {
        mutableStateOf(initialPreferences.normalized().lanthanidesExpanded)
    }
    var actinidesExpanded by rememberSaveable {
        mutableStateOf(initialPreferences.normalized().actinidesExpanded)
    }
    var zoom by rememberSaveable {
        mutableFloatStateOf(initialPreferences.normalized().zoom)
    }
    var sortField by rememberSaveable {
        mutableStateOf(initialPreferences.normalized().sortField)
    }
    var sortAscending by rememberSaveable {
        mutableStateOf(initialPreferences.normalized().sortAscending)
    }
    androidx.compose.runtime.LaunchedEffect(
        initialPreferences.form,
        initialPreferences.cellMetric,
        initialPreferences.lanthanidesExpanded,
        initialPreferences.actinidesExpanded,
        initialPreferences.sortField,
        initialPreferences.sortAscending,
        initialPreferences.zoom,
    ) {
        val incoming = initialPreferences.normalized()
        if (form != incoming.form) form = incoming.form
        if (cellMetric != incoming.cellMetric) cellMetric = incoming.cellMetric
        if (lanthanidesExpanded != incoming.lanthanidesExpanded) {
            lanthanidesExpanded = incoming.lanthanidesExpanded
        }
        if (actinidesExpanded != incoming.actinidesExpanded) {
            actinidesExpanded = incoming.actinidesExpanded
        }
        if (sortField != incoming.sortField) sortField = incoming.sortField
        if (sortAscending != incoming.sortAscending) sortAscending = incoming.sortAscending
        if (zoom != incoming.zoom) zoom = incoming.zoom
    }
    val resetTokens = remember { mutableStateMapOf<PeriodicTableForm, Int>() }
    val preferences = PeriodicTablePreferences(
        form = form,
        cellMetric = cellMetric,
        lanthanidesExpanded = lanthanidesExpanded,
        actinidesExpanded = actinidesExpanded,
        sortField = sortField,
        sortAscending = sortAscending,
        zoom = zoom,
    ).normalized()
    val renderState = remember(
        elements,
        form,
        sortField,
        sortAscending,
        elementProperties,
        elementExtendedProperties,
    ) {
        periodicTableRenderState(
            elements = elements,
            form = form,
            sortField = sortField,
            sortAscending = sortAscending,
            properties = elementProperties,
            extendedProperties = elementExtendedProperties,
        )
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            onPreferencesChange(
                PeriodicTablePreferences(
                    form = form,
                    cellMetric = cellMetric,
                    lanthanidesExpanded = lanthanidesExpanded,
                    actinidesExpanded = actinidesExpanded,
                    sortField = sortField,
                    sortAscending = sortAscending,
                    zoom = zoom,
                ).normalized(),
            )
        }
    }

    fun setZoom(value: Float) {
        val next = normalizedPeriodicTableZoom(value)
        zoom = next
    }

    fun persistZoom(value: Float) {
        val next = normalizedPeriodicTableZoom(value)
        zoom = next
        onPreferencesChange(preferences.copy(zoom = next).normalized())
    }


    val tableTextMeasurer = rememberTextMeasurer(cacheSize = 2048)
    CompositionLocalProvider(LocalPeriodicTableTextMeasurer provides tableTextMeasurer) {
        Surface(
            modifier = modifier,
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(0.dp),
        ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (showControls) {
                AdvancedPeriodicTableControls(
                    form = form,
                    metric = cellMetric,
                    zoom = zoom,
                    lanthanidesExpanded = lanthanidesExpanded,
                    actinidesExpanded = actinidesExpanded,
                    onFormChange = { next ->
                        form = next
                        onPreferencesChange(preferences.copy(form = next))
                    },
                    onMetricChange = { next ->
                        cellMetric = next
                        onPreferencesChange(preferences.copy(cellMetric = next))
                    },
                    onReset = {
                        setZoom(PeriodicTablePreferences.DEFAULT_ZOOM)
                        resetTokens[form] = (resetTokens[form] ?: 0) + 1
                    },
                    onToggleLanthanides = {
                        lanthanidesExpanded = !lanthanidesExpanded
                        onPreferencesChange(
                            preferences.copy(
                                lanthanidesExpanded = lanthanidesExpanded,
                            ),
                        )
                    },
                    onToggleActinides = {
                        actinidesExpanded = !actinidesExpanded
                        onPreferencesChange(
                            preferences.copy(
                                actinidesExpanded = actinidesExpanded,
                            ),
                        )
                    },
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
            ) {
                val rankedOrder =
                    renderState.contentMode == PeriodicTableContentMode.RANKED_ORDER
                if (!rankedOrder && form == PeriodicTableForm.IUPAC) {
                    // The default 18-group table pins its group header and
                    // period rail; pinch-zoom scales the cells themselves
                    // instead of transforming the whole canvas, so the guide
                    // bars no longer drift or scale away.
                    IupacTableLayout(
                        elements = renderState.elements,
                        metric = cellMetric,
                        onElementClick = onElementClick,
                        lanthanidesExpanded = lanthanidesExpanded,
                        actinidesExpanded = actinidesExpanded,
                        onToggleLanthanides = {
                            lanthanidesExpanded = !lanthanidesExpanded
                            onPreferencesChange(
                                preferences.copy(lanthanidesExpanded = lanthanidesExpanded),
                            )
                        },
                        onToggleActinides = {
                            actinidesExpanded = !actinidesExpanded
                            onPreferencesChange(
                                preferences.copy(actinidesExpanded = actinidesExpanded),
                            )
                        },
                        metricValue = metricValue,
                        zoom = zoom,
                        resetToken = resetTokens[form] ?: 0,
                        onZoomSettled = ::persistZoom,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    ZoomableTableCanvas(
                        form = form,
                        resetToken = resetTokens[form] ?: 0,
                        zoom = zoom,
                        onZoomSettled = ::persistZoom,
                        modifier = Modifier.fillMaxSize(),
                    ) { availableWidth, availableHeight ->
                        if (rankedOrder) {
                            RankedPeriodicTableLayout(
                                elements = renderState.elements,
                                form = form,
                                sortField = sortField,
                                sortAscending = sortAscending,
                                metric = cellMetric,
                                metricValue = metricValue,
                                properties = elementProperties,
                                extendedProperties = elementExtendedProperties,
                                onElementClick = onElementClick,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            when (form) {
                                PeriodicTableForm.SHORT -> ShortFormTableLayout(
                                    elements = renderState.elements,
                                    metric = cellMetric,
                                    onElementClick = onElementClick,
                                    lanthanidesExpanded = lanthanidesExpanded,
                                    actinidesExpanded = actinidesExpanded,
                                    onToggleLanthanides = {
                                        lanthanidesExpanded = !lanthanidesExpanded
                                        onPreferencesChange(
                                            preferences.copy(
                                                lanthanidesExpanded = lanthanidesExpanded,
                                            ),
                                        )
                                    },
                                    onToggleActinides = {
                                        actinidesExpanded = !actinidesExpanded
                                        onPreferencesChange(
                                            preferences.copy(
                                                actinidesExpanded = actinidesExpanded,
                                            ),
                                        )
                                    },
                                    availableWidth = availableWidth,
                                    availableHeight = availableHeight,
                                    metricValue = metricValue,
                                )

                                PeriodicTableForm.GROUPED -> GroupedPeriodicTableLayout(
                                    elements = renderState.elements,
                                    metric = cellMetric,
                                    onElementClick = onElementClick,
                                    lanthanidesExpanded = lanthanidesExpanded,
                                    actinidesExpanded = actinidesExpanded,
                                    onToggleLanthanides = {
                                        lanthanidesExpanded = !lanthanidesExpanded
                                        onPreferencesChange(
                                            preferences.copy(
                                                lanthanidesExpanded = lanthanidesExpanded,
                                            ),
                                        )
                                    },
                                    onToggleActinides = {
                                        actinidesExpanded = !actinidesExpanded
                                        onPreferencesChange(
                                            preferences.copy(
                                                actinidesExpanded = actinidesExpanded,
                                            ),
                                        )
                                    },
                                    availableWidth = availableWidth,
                                    availableHeight = availableHeight,
                                    metricValue = metricValue,
                                )

                                PeriodicTableForm.IUPAC, PeriodicTableForm.LIST -> Unit
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

internal enum class PeriodicTableContentMode {
    POSITIONED_GRID,
    RANKED_ORDER,
}

internal data class PeriodicTableRenderState(
    val form: PeriodicTableForm,
    val contentMode: PeriodicTableContentMode,
    val elements: List<Element>,
    val sortField: ElementSortField?,
)

/**
 * Grid coordinates are only truthful for atomic-number order. Any scientific
 * sort therefore renders an explicit ranked sequence instead of relabelling a
 * position-preserving grid as sorted.
 */
internal fun periodicTableRenderState(
    elements: List<Element>,
    form: PeriodicTableForm,
    sortField: ElementSortField?,
    sortAscending: Boolean,
    properties: Map<Int, ElementProperties>,
    extendedProperties: Map<Int, ElementExtendedProperties>,
): PeriodicTableRenderState {
    val distinctElements = elements
        .filter { it.atomicNumber in 1..118 }
        .distinctBy { it.atomicNumber }
    val orderedElements = if (sortField == null) {
        distinctElements.sortedBy { it.atomicNumber }
    } else {
        sortElements(
            elements = distinctElements,
            properties = properties,
            extendedProperties = extendedProperties,
            field = sortField,
            ascending = sortAscending,
        )
    }
    return PeriodicTableRenderState(
        form = form,
        contentMode = if (sortField != null || form == PeriodicTableForm.LIST) {
            PeriodicTableContentMode.RANKED_ORDER
        } else {
            PeriodicTableContentMode.POSITIONED_GRID
        },
        elements = orderedElements,
        sortField = sortField,
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun AdvancedPeriodicTableControls(
    form: PeriodicTableForm,
    metric: ElementCellMetric,
    zoom: Float,
    lanthanidesExpanded: Boolean,
    actinidesExpanded: Boolean,
    onFormChange: (PeriodicTableForm) -> Unit,
    onMetricChange: (ElementCellMetric) -> Unit,
    onReset: () -> Unit,
    onToggleLanthanides: () -> Unit,
    onToggleActinides: () -> Unit,
) {
    var showMetrics by rememberSaveable { mutableStateOf(false) }
    val selectedContainer = MaterialTheme.colorScheme.primaryContainer
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "周期表视图",
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "捏合缩放 · ${(zoom * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = "布局",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                PeriodicTableForm.entries.forEach { option ->
                    Surface(
                        onClick = { onFormChange(option) },
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                contentDescription = "切换到${option.displayName}"
                            },
                        color = if (form == option) {
                            selectedContainer
                        } else {
                            androidx.compose.ui.graphics.Color.Transparent
                        },
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = option.controlLabel,
                            modifier = Modifier.padding(vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (form == option) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                            color = if (form == option) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilterChip(
                selected = showMetrics,
                onClick = { showMetrics = !showMetrics },
                label = {
                    Text(
                        if (showMetrics) "收起属性" else "显示属性",
                        maxLines = 1,
                    )
                },
            )
            FilterChip(
                selected = lanthanidesExpanded,
                onClick = onToggleLanthanides,
                label = {
                    Text(
                        if (lanthanidesExpanded) "镧系展开" else "镧系折叠",
                        maxLines = 1,
                    )
                },
            )
            FilterChip(
                selected = actinidesExpanded,
                onClick = onToggleActinides,
                label = {
                    Text(
                        if (actinidesExpanded) "锕系展开" else "锕系折叠",
                        maxLines = 1,
                    )
                },
            )
            TextButton(
                onClick = onReset,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 8.dp,
                    vertical = 0.dp,
                ),
            ) {
                Icon(
                    Icons.Default.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("复位")
            }
        }
        if (showMetrics) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ElementCellMetric.entries.forEach { option ->
                    FilterChip(
                        selected = metric == option,
                        onClick = { onMetricChange(option) },
                        label = { Text(option.displayName, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = selectedContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
internal fun ZoomableTableCanvas(
    form: PeriodicTableForm,
    resetToken: Int,
    zoom: Float,
    onZoomSettled: (Float) -> Unit,
    modifier: Modifier,
    content: @Composable (
        availableWidth: Dp,
        availableHeight: Dp,
    ) -> Unit,
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val safeWidth = if (maxWidth.value.isFinite()) maxWidth else 1200.dp
        val safeHeight = if (maxHeight.value.isFinite()) maxHeight else 800.dp
        val horizontalPadding = 3.dp
        val verticalPadding = 3.dp

        var scale by remember(form) {
            mutableFloatStateOf(
                zoom.coerceIn(
                    PeriodicTablePreferences.MIN_ZOOM,
                    PeriodicTablePreferences.MAX_ZOOM,
                ),
            )
        }
        var translationX by remember(form) { mutableFloatStateOf(0f) }
        var translationY by remember(form) { mutableFloatStateOf(0f) }

        fun clampTranslation() {
            val viewportWidth = with(density) { safeWidth.toPx() }
            val viewportHeight = with(density) { safeHeight.toPx() }
            val maxX = (viewportWidth * (scale - 1f) / 2f).coerceAtLeast(0f)
            val maxY = (viewportHeight * (scale - 1f) / 2f).coerceAtLeast(0f)
            translationX = translationX.coerceIn(-maxX, maxX)
            translationY = translationY.coerceIn(-maxY, maxY)
        }

        androidx.compose.runtime.LaunchedEffect(resetToken) {
            if (resetToken == 0) {
                scale = zoom.coerceIn(
                    PeriodicTablePreferences.MIN_ZOOM,
                    PeriodicTablePreferences.MAX_ZOOM,
                )
                translationX = 0f
                translationY = 0f
            } else {
                scale = PeriodicTablePreferences.DEFAULT_ZOOM
                translationX = 0f
                translationY = 0f
                onZoomSettled(PeriodicTablePreferences.DEFAULT_ZOOM)
            }
        }
        androidx.compose.runtime.LaunchedEffect(zoom) {
            val incoming = zoom.coerceIn(
                PeriodicTablePreferences.MIN_ZOOM,
                PeriodicTablePreferences.MAX_ZOOM,
            )
            if (kotlin.math.abs(scale - incoming) > 0.001f) {
                scale = incoming
                translationX = 0f
                translationY = 0f
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .semantics {
                    contentDescription = "可缩放的周期表"
                }
                .pointerInput(form, safeWidth, safeHeight) {
                    awaitEachGesture {
                        awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        var zooming = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) zooming = true
                            if (zooming) {
                                if (pressed.size < 2) break
                                val gestureZoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                if (gestureZoom != 1f ||
                                    pan.x != 0f ||
                                    pan.y != 0f
                                ) {
                                    val previousScale = scale
                                    val nextScale = (scale * gestureZoom).coerceIn(
                                        PeriodicTablePreferences.MIN_ZOOM,
                                        PeriodicTablePreferences.MAX_ZOOM,
                                    )
                                    val ratio = if (previousScale == 0f) {
                                        1f
                                    } else {
                                        nextScale / previousScale
                                    }
                                    scale = nextScale
                                    translationX = (translationX + pan.x) * ratio
                                    translationY = (translationY + pan.y) * ratio
                                    clampTranslation()
                                    event.changes.forEach { it.consume() }
                                }
                            }
                            if (event.changes.none { it.pressed }) break
                        }
                        if (zooming) {
                            onZoomSettled(scale)
                        }
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = translationX
                        translationY = translationY
                    }
                    .padding(
                        horizontal = horizontalPadding,
                        vertical = verticalPadding,
                    ),
            ) {
                content(
                    safeWidth - horizontalPadding * 2,
                    safeHeight - verticalPadding * 2,
                )
            }
        }

        val zoomPercent = (scale * 100).roundToInt()
        val atDefaultZoom = kotlin.math.abs(
            scale - PeriodicTablePreferences.DEFAULT_ZOOM,
        ) < 0.01f
        // The reset affordance only appears once the user has actually zoomed,
        // so the default view stays clean instead of floating in empty space.
        if (!atDefaultZoom) {
            Surface(
                onClick = {
                    scale = PeriodicTablePreferences.DEFAULT_ZOOM
                    translationX = 0f
                    translationY = 0f
                    onZoomSettled(PeriodicTablePreferences.DEFAULT_ZOOM)
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(7.dp)
                    .semantics {
                        contentDescription = "复位周期表缩放，当前 $zoomPercent%"
                        stateDescription = "双指捏合缩放，轻点此提示复位"
                    },
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.80f),
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = RoundedCornerShape(6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Default.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "复位 · $zoomPercent%",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun IupacTableLayout(
    elements: List<Element>,
    metric: ElementCellMetric,
    onElementClick: (Element) -> Unit,
    lanthanidesExpanded: Boolean,
    actinidesExpanded: Boolean,
    onToggleLanthanides: () -> Unit,
    onToggleActinides: () -> Unit,
    metricValue: (Element, ElementCellMetric) -> String?,
    zoom: Float,
    resetToken: Int,
    onZoomSettled: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val byNumber = remember(elements) { elements.associateBy { it.atomicNumber } }
    val baseRows = remember(elements) {
        arrayOfNulls<Element>(18 * 7).also { rows ->
            elements.filter { it.atomicNumber !in 57..71 && it.atomicNumber !in 89..103 }
                .filter { it.period in 1..7 }
                .forEach { element ->
                    val column = iupacGroupForAtomicNumber(element.atomicNumber)
                        ?: return@forEach
                    if (column !in 1..18) return@forEach
                    val row = element.period - 1
                    if (row in 0 until 7) {
                        rows[row * 18 + column - 1] = element
                    }
                }
            }
        }

    var scale by remember {
        mutableFloatStateOf(
            zoom.coerceIn(
                PeriodicTablePreferences.MIN_ZOOM,
                PeriodicTablePreferences.MAX_ZOOM,
            ),
        )
    }
    androidx.compose.runtime.LaunchedEffect(zoom) {
        val incoming = zoom.coerceIn(
            PeriodicTablePreferences.MIN_ZOOM,
            PeriodicTablePreferences.MAX_ZOOM,
        )
        if (kotlin.math.abs(scale - incoming) > 0.001f) scale = incoming
    }
    androidx.compose.runtime.LaunchedEffect(resetToken) {
        if (resetToken != 0) {
            scale = PeriodicTablePreferences.DEFAULT_ZOOM
            onZoomSettled(PeriodicTablePreferences.DEFAULT_ZOOM)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewportWidth = if (maxWidth.value.isFinite()) maxWidth else 360.dp
        val railWidth = 26.dp
        val headerHeight = 30.dp
        val headerGap = 4.dp
        val horizontalGap = 3.dp
        val verticalGap = 3.dp

        // At scale 1.0 about five groups fill the width. Pinch-zoom changes the
        // cell size (crisp re-layout) instead of transforming the whole canvas,
        // so the pinned header and period rail never move or scale away.
        val baseCellWidth = ((viewportWidth - railWidth - 8.dp) / 5.2f)
            .coerceIn(52.dp, 92.dp)
        val cellWidth = (baseCellWidth * scale).coerceIn(30.dp, 340.dp)
        val rowHeight = (cellWidth * 1.24f).coerceIn(42.dp, 430.dp)
        val tableWidth = cellWidth * 18 + horizontalGap * 17

        val horizontalScroll = rememberScrollState()
        val verticalScroll = rememberScrollState()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .semantics { contentDescription = "可缩放的周期表" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        var zooming = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) zooming = true
                            if (zooming) {
                                if (pressed.size < 2) break
                                val gestureZoom = event.calculateZoom()
                                if (gestureZoom != 1f) {
                                    scale = (scale * gestureZoom).coerceIn(
                                        PeriodicTablePreferences.MIN_ZOOM,
                                        PeriodicTablePreferences.MAX_ZOOM,
                                    )
                                    event.changes.forEach { it.consume() }
                                }
                            }
                            if (event.changes.none { it.pressed }) break
                        }
                        if (zooming) onZoomSettled(scale)
                    }
                },
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Pinned group-number header: follows horizontal scroll only.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(headerHeight),
                ) {
                    Spacer(Modifier.width(railWidth))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clipToBounds()
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHighest
                                    .copy(alpha = 0.5f),
                                RoundedCornerShape(8.dp),
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .offset { IntOffset(-horizontalScroll.value, 0) }
                                .height(headerHeight),
                            horizontalArrangement = Arrangement.spacedBy(horizontalGap),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (group in 1..18) {
                                Box(
                                    modifier = Modifier
                                        .width(cellWidth)
                                        .fillMaxHeight(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = group.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                            .copy(alpha = 0.86f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(headerGap))
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // Pinned period rail: follows vertical scroll only.
                    Box(
                        modifier = Modifier
                            .width(railWidth)
                            .fillMaxHeight()
                            .clipToBounds(),
                    ) {
                        Column(
                            modifier = Modifier.offset { IntOffset(0, -verticalScroll.value) },
                        ) {
                            for (period in 1..7) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(rowHeight),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = period.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                            .copy(alpha = 0.7f),
                                    )
                                }
                                if (period < 7) Spacer(Modifier.height(verticalGap))
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clipToBounds(),
                    ) {
                        Column(modifier = Modifier.verticalScroll(verticalScroll)) {
                            Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
                                Column(modifier = Modifier.width(tableWidth)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(verticalGap)) {
                                        for (row in 0 until 7) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(horizontalGap),
                                            ) {
                                                for (column in 0 until 18) {
                                                    val index = row * 18 + column
                                                    val element = baseRows[index]
                                                    if (element == null) {
                                                        if (column == 2 && row in 5..6) {
                                                            val isLanthanide = row == 5
                                                            val seriesRange = if (isLanthanide) 57..71 else 89..103
                                                            val seriesTitle = if (isLanthanide) "镧系" else "锕系"
                                                            val expanded = if (isLanthanide) {
                                                                lanthanidesExpanded
                                                            } else {
                                                                actinidesExpanded
                                                            }
                                                            SeriesPlaceholderCell(
                                                                title = seriesTitle,
                                                                range = seriesRange,
                                                                expanded = expanded,
                                                                tint = if (isLanthanide) {
                                                                    ElementCategory.LANTHANIDE.color
                                                                } else {
                                                                    ElementCategory.ACTINIDE.color
                                                                },
                                                                onClick = if (isLanthanide) {
                                                                    onToggleLanthanides
                                                                } else {
                                                                    onToggleActinides
                                                                },
                                                                modifier = Modifier.size(cellWidth, rowHeight),
                                                            )
                                                        } else {
                                                            Spacer(Modifier.size(cellWidth, rowHeight))
                                                        }
                                                    } else {
                                                        PeriodicElementCell(
                                                            element = element,
                                                            metric = metric,
                                                            metricValue = metricValue,
                                                            onClick = { onElementClick(element) },
                                                            modifier = Modifier.size(cellWidth, rowHeight),
                                                            highlighted = false,
                                                            compact = true,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        FBlockRow(
                                            title = "镧系",
                                            range = 57..71,
                                            gapColumns = 2,
                                            expanded = lanthanidesExpanded,
                                            onToggle = onToggleLanthanides,
                                            elementsByNumber = byNumber,
                                            metric = metric,
                                            metricValue = metricValue,
                                            onElementClick = onElementClick,
                                            cellWidth = cellWidth,
                                            cellHeight = rowHeight,
                                            horizontalGap = horizontalGap,
                                            tableWidth = tableWidth,
                                        )
                                        FBlockRow(
                                            title = "锕系",
                                            range = 89..103,
                                            gapColumns = 2,
                                            expanded = actinidesExpanded,
                                            onToggle = onToggleActinides,
                                            elementsByNumber = byNumber,
                                            metric = metric,
                                            metricValue = metricValue,
                                            onElementClick = onElementClick,
                                            cellWidth = cellWidth,
                                            cellHeight = rowHeight,
                                            horizontalGap = horizontalGap,
                                            tableWidth = tableWidth,
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }
            }

            val zoomPercent = (scale * 100).roundToInt()
            val atDefaultZoom = kotlin.math.abs(
                scale - PeriodicTablePreferences.DEFAULT_ZOOM,
            ) < 0.01f
            if (!atDefaultZoom) {
                Surface(
                    onClick = {
                        scale = PeriodicTablePreferences.DEFAULT_ZOOM
                        onZoomSettled(PeriodicTablePreferences.DEFAULT_ZOOM)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                        .semantics {
                            contentDescription = "复位周期表缩放，当前 $zoomPercent%"
                            stateDescription = "双指捏合缩放，轻点此提示复位"
                        },
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.80f),
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Default.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "复位 · $zoomPercent%",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryLegend(modifier: Modifier = Modifier) {
    val categories = ElementCategory.entries
        .filter { it != ElementCategory.UNKNOWN }
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        categories.forEach { category ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(category.color)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                            RoundedCornerShape(2.dp),
                        ),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = category.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

internal fun compactTableRowHeight(cellWidth: Dp): Dp =
    (cellWidth * 0.7f).coerceIn(24.dp, 54.dp)

@Composable
private fun TableViewportScrollRail(
    scrollState: ScrollState,
    viewportWidth: Dp,
    contentWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val viewport = viewportWidth.value.coerceAtLeast(1f)
    val content = contentWidth.value.coerceAtLeast(viewport)
    val maxScroll = (content - viewport).coerceAtLeast(0f)
    val fraction = (viewport / content).coerceIn(0.18f, 1f)
    val progress = if (maxScroll > 0f) {
        (scrollState.value.coerceIn(0, scrollState.maxValue).toFloat() /
            scrollState.maxValue.coerceAtLeast(1)).coerceIn(0f, 1f)
    } else {
        0f
    }
    val rail = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
    val thumb = MaterialTheme.colorScheme.primary.copy(alpha = 0.54f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "周期表横向位置 ${(progress * 100).roundToInt()}%"
            },
    ) {
        if (maxScroll <= 0f) return@Canvas
        val inset = 14.dp.toPx()
        val railHeight = 2.dp.toPx()
        val startX = inset
        val endX = size.width - inset
        val railWidth = (endX - startX).coerceAtLeast(1f)
        val thumbWidth = (railWidth * fraction).coerceAtLeast(28.dp.toPx())
            .coerceAtMost(railWidth)
        val thumbX = startX + (railWidth - thumbWidth) * progress
        val centerY = size.height / 2f
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, rail, rail, Color.Transparent),
                startX = startX,
                endX = endX,
            ),
            topLeft = Offset(startX, centerY - railHeight / 2f),
            size = Size(railWidth, railHeight),
        )
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, thumb, thumb, Color.Transparent),
                startX = thumbX,
                endX = thumbX + thumbWidth,
            ),
            topLeft = Offset(thumbX, centerY - 1.dp.toPx()),
            size = Size(thumbWidth, 2.dp.toPx()),
        )
    }
}

@Composable
private fun GroupHeaderRow(
    cellWidth: Dp,
    height: Dp,
    horizontalGap: Dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)),
        horizontalArrangement = Arrangement.spacedBy(horizontalGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(18) { index ->
            Text(
                text = (index + 1).toString(),
                modifier = Modifier
                    .width(cellWidth)
                    .height(height),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.86f),
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FBlockRow(
    title: String,
    range: IntRange,
    gapColumns: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    elementsByNumber: Map<Int, Element>,
    metric: ElementCellMetric,
    metricValue: (Element, ElementCellMetric) -> String?,
    onElementClick: (Element) -> Unit,
    cellWidth: Dp,
    cellHeight: Dp,
    horizontalGap: Dp,
    tableWidth: Dp,
) {
    Column(modifier = Modifier.width(tableWidth)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .background(MaterialTheme.colorScheme.surfaceDim.copy(alpha = 0.78f))
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = if (expanded) "折叠$title" else "展开$title",
                    onClick = onToggle,
                )
                .semantics {
                    contentDescription = if (expanded) "折叠$title" else "展开$title"
                    stateDescription = if (expanded) "已展开" else "已折叠"
                }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "$title ${range.first}–${range.last}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.width(3.dp))
            Icon(
                imageVector = if (expanded) {
                    Icons.Default.ExpandLess
                } else {
                    Icons.Default.ExpandMore
                },
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(cellHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(horizontalGap),
        ) {
            repeat(gapColumns) {
                Spacer(Modifier.width(cellWidth))
            }
            if (expanded) {
                range.forEach { number ->
                    val element = elementsByNumber[number]
                    if (element == null) {
                        Spacer(Modifier.size(cellWidth, cellHeight))
                    } else {
                        PeriodicElementCell(
                            element = element,
                            metric = metric,
                            metricValue = metricValue,
                            onClick = { onElementClick(element) },
                            modifier = Modifier.size(cellWidth, cellHeight),
                            highlighted = false,
                            compact = true,
                        )
                    }
                }
            } else {
                CollapsedSeriesCell(
                    title = title,
                    range = range,
                    modifier = Modifier.size(
                        cellWidth * range.count() + horizontalGap * (range.count() - 1),
                        cellHeight,
                    ),
                    onClick = onToggle,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CollapsedSeriesCell(
    title: String,
    range: IntRange,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(0.dp))
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "展开$title",
                onClick = onClick,
            ),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.18f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(0.dp),
        border = androidx.compose.foundation.BorderStroke(
            0.25.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                "$title ${range.first}–${range.last}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Spacer(Modifier.width(3.dp))
            Icon(
                Icons.Default.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(11.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SeriesPlaceholderCell(
    title: String,
    range: IntRange,
    expanded: Boolean,
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier,
) {
    val chevron = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .combinedClickable(
                role = Role.Button,
                onClickLabel = if (expanded) "折叠$title" else "展开$title",
                onClick = onClick,
            )
            .semantics {
                contentDescription = "${title}${range.first}至${range.last}"
                stateDescription = if (expanded) "已展开" else "已折叠"
            },
        color = Color.Transparent,
        contentColor = tint,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "${range.first}–${range.last}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                    maxLines = 1,
                )
                Icon(
                    imageVector = chevron,
                    contentDescription = null,
                    modifier = Modifier.size(9.dp),
                    tint = tint.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortFormTableLayout(
    elements: List<Element>,
    metric: ElementCellMetric,
    onElementClick: (Element) -> Unit,
    lanthanidesExpanded: Boolean,
    actinidesExpanded: Boolean,
    onToggleLanthanides: () -> Unit,
    onToggleActinides: () -> Unit,
    availableWidth: Dp,
    availableHeight: Dp,
    metricValue: (Element, ElementCellMetric) -> String?,
) {
    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()
    val byNumber = remember(elements) { elements.associateBy { it.atomicNumber } }
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    val cellWidth = compactShortCellWidth(
        availableWidth = availableWidth,
        fontScale = fontScale,
    ).coerceAtLeast((42f * fontScale).dp)
    val cellHeight = maxOf(
        compactTableRowHeight(cellWidth),
        (52f + (fontScale - 1f) * 8f).dp,
    )
    val columnLabelWidth = (cellWidth * 0.62f).coerceIn(20.dp, 34.dp)
    val horizontalGap = 2.dp
    val verticalGap = 2.dp
    val tableWidth = columnLabelWidth +
        cellWidth * SHORT_FORM_COLUMNS +
        horizontalGap * SHORT_FORM_COLUMNS

    Column(
        modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(horizontalScroll)
            .verticalScroll(verticalScroll)
            .width(tableWidth)
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(verticalGap),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(horizontalGap),
        ) {
            ShortPeriodLabel("周期", columnLabelWidth)
            for (column in 1..SHORT_FORM_COLUMNS) {
                Text(
                    text = column.toString(),
                    modifier = Modifier.width(cellWidth),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        for (row in shortsFormRows) {
            ShortFormGridRow(
                row = row,
                byNumber = byNumber,
                metric = metric,
                metricValue = metricValue,
                onElementClick = onElementClick,
                lanthanidesExpanded = lanthanidesExpanded,
                actinidesExpanded = actinidesExpanded,
                onToggleLanthanides = onToggleLanthanides,
                onToggleActinides = onToggleActinides,
                columnLabelWidth = columnLabelWidth,
                cellWidth = cellWidth,
                cellHeight = cellHeight,
                horizontalGap = horizontalGap,
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 5.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )

        for (row in shortFormSeriesRows.take(if (lanthanidesExpanded) 2 else 0)) {
            ShortFormGridRow(
                row = row.copy(periodLabel = "镧"),
                byNumber = byNumber,
                metric = metric,
                metricValue = metricValue,
                onElementClick = onElementClick,
                lanthanidesExpanded = lanthanidesExpanded,
                actinidesExpanded = actinidesExpanded,
                onToggleLanthanides = onToggleLanthanides,
                onToggleActinides = onToggleActinides,
                columnLabelWidth = columnLabelWidth,
                cellWidth = cellWidth,
                cellHeight = cellHeight,
                horizontalGap = horizontalGap,
            )
        }
        for (row in shortFormSeriesRows.drop(2).take(if (actinidesExpanded) 2 else 0)) {
            ShortFormGridRow(
                row = row.copy(periodLabel = "锕"),
                byNumber = byNumber,
                metric = metric,
                metricValue = metricValue,
                onElementClick = onElementClick,
                lanthanidesExpanded = lanthanidesExpanded,
                actinidesExpanded = actinidesExpanded,
                onToggleLanthanides = onToggleLanthanides,
                onToggleActinides = onToggleActinides,
                columnLabelWidth = columnLabelWidth,
                cellWidth = cellWidth,
                cellHeight = cellHeight,
                horizontalGap = horizontalGap,
            )
        }
    }
}

@Composable
private fun ShortFormGridRow(
    row: ShortFormRow,
    byNumber: Map<Int, Element>,
    metric: ElementCellMetric,
    metricValue: (Element, ElementCellMetric) -> String?,
    onElementClick: (Element) -> Unit,
    lanthanidesExpanded: Boolean,
    actinidesExpanded: Boolean,
    onToggleLanthanides: () -> Unit,
    onToggleActinides: () -> Unit,
    columnLabelWidth: Dp,
    cellWidth: Dp,
    cellHeight: Dp,
    horizontalGap: Dp,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(horizontalGap),
    ) {
        ShortPeriodLabel(
            text = row.periodLabel,
            width = columnLabelWidth,
            emphasized = row.periodLabel in setOf("f", "镧", "锕"),
        )
        row.cells.forEach { cell ->
            when (cell) {
                is ShortFormCell.ElementCell -> {
                    val element = byNumber[cell.atomicNumber]
                    if (element == null) {
                        Spacer(Modifier.size(cellWidth, cellHeight))
                    } else {
                        PeriodicElementCell(
                            element = element,
                            metric = metric,
                            metricValue = metricValue,
                            onClick = { onElementClick(element) },
                            modifier = Modifier.size(cellWidth, cellHeight),
                            highlighted = false,
                            compact = true,
                        )
                    }
                }

                is ShortFormCell.SeriesEntry -> {
                    val isLanthanide = cell.range == SHORT_FORM_LANTHANIDE_RANGE
                    ShortFormSeriesEntry(
                        title = cell.title,
                        range = cell.range,
                        expanded = if (isLanthanide) {
                            lanthanidesExpanded
                        } else {
                            actinidesExpanded
                        },
                        onClick = if (isLanthanide) {
                            onToggleLanthanides
                        } else {
                            onToggleActinides
                        },
                        modifier = Modifier.size(cellWidth, cellHeight),
                    )
                }

                ShortFormCell.Empty -> Spacer(Modifier.size(cellWidth, cellHeight))
            }
        }
    }
}

internal fun compactShortCellWidth(
    availableWidth: Dp,
    fontScale: Float = 1f,
): Dp =
    (availableWidth.value / (SHORT_FORM_COLUMNS + 1.35f))
        .coerceAtLeast(20f * fontScale.coerceIn(1f, 1.6f))
        .coerceAtMost(64f * fontScale.coerceIn(1f, 1.6f))
        .dp

@Composable
private fun ShortPeriodLabel(
    text: String,
    width: Dp,
    emphasized: Boolean = false,
) {
    Text(
        text = text,
        modifier = Modifier
            .width(width)
            .then(
                if (emphasized) {
                    Modifier
                        .background(
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            RoundedCornerShape(4.dp),
                        )
                        .padding(vertical = 2.dp)
                } else {
                    Modifier
                },
            ),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortFormSeriesEntry(
    title: String,
    range: IntRange,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .combinedClickable(
                role = Role.Button,
                onClickLabel = if (expanded) "折叠$title" else "展开$title",
                onClick = onClick,
            )
            .semantics {
                contentDescription = "${title}${range.first}至${range.last}"
                stateDescription = if (expanded) "已展开" else "已折叠"
            },
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.76f),
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(5.dp),
        border = androidx.compose.foundation.BorderStroke(
            0.75.dp,
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                ),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                if (expanded) "−" else "+",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 10.sp,
                ),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = "${range.first}–${range.last}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 5.sp,
                    lineHeight = 5.5.sp,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GroupedPeriodicTableLayout(
    elements: List<Element>,
    metric: ElementCellMetric,
    onElementClick: (Element) -> Unit,
    lanthanidesExpanded: Boolean,
    actinidesExpanded: Boolean,
    onToggleLanthanides: () -> Unit,
    onToggleActinides: () -> Unit,
    availableWidth: Dp,
    availableHeight: Dp,
    metricValue: (Element, ElementCellMetric) -> String?,
) {
    val mainElements = remember(elements) {
        elements.filter { it.atomicNumber !in 57..71 && it.atomicNumber !in 89..103 }
    }
    val lanthanides = remember(elements) {
        elements.filter { it.atomicNumber in 57..71 }
    }
    val actinides = remember(elements) {
        elements.filter { it.atomicNumber in 89..103 }
    }
    val scroll = rememberScrollState()
    val byColumn = remember(mainElements) {
        mainElements.groupBy { iupacGroupForAtomicNumber(it.atomicNumber) ?: 0 }
    }
    val columnCount = 18
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    val minimumCellWidth = (38f + (fontScale - 1f) * 12f).dp
    val cellWidth = (
        availableWidth.value / columnCount - 6f
    ).coerceIn(minimumCellWidth.value, 60f + (fontScale - 1f) * 8f).dp
    val cellHeight = (cellWidth * 1.14f).coerceIn(
        52.dp + ((fontScale - 1f) * 5f).dp,
        62.dp + ((fontScale - 1f) * 8f).dp,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.width(cellWidth * columnCount + 6.dp * (columnCount - 1)),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            GroupedHeaderRow(cellWidth)
            for (period in 1..7) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (group in 1..18) {
                        val element = byColumn[group]
                            ?.firstOrNull { it.period == period }
                        if (element == null) {
                            if (group == 3 && period == 6) {
                                SeriesPlaceholderCell(
                                    title = "镧系",
                                    range = 57..71,
                                    expanded = lanthanidesExpanded,
                                    onClick = onToggleLanthanides,
                                    tint = ElementCategory.LANTHANIDE.color,
                                    modifier = Modifier.size(cellWidth, cellHeight),
                                )
                            } else if (group == 3 && period == 7) {
                                SeriesPlaceholderCell(
                                    title = "锕系",
                                    range = 89..103,
                                    expanded = actinidesExpanded,
                                    onClick = onToggleActinides,
                                    tint = ElementCategory.ACTINIDE.color,
                                    modifier = Modifier.size(cellWidth, cellHeight),
                                )
                            } else {
                                Spacer(modifier = Modifier.size(cellWidth, cellHeight))
                            }
                        } else {
                            PeriodicElementCell(
                                element = element,
                                metric = metric,
                                metricValue = metricValue,
                                onClick = { onElementClick(element) },
                                modifier = Modifier.size(cellWidth, cellHeight),
                                highlighted = false,
                                compact = true,
                            )
                        }
                    }
                }
            }
        }
        if (lanthanidesExpanded) {
            SeriesGroupedBlock(
                title = "镧系 · 57–71",
                items = lanthanides,
                metric = metric,
                metricValue = metricValue,
                onElementClick = onElementClick,
                cellWidth = cellWidth,
                cellHeight = cellHeight,
            )
        }
        if (actinidesExpanded) {
            SeriesGroupedBlock(
                title = "锕系 · 89–103",
                items = actinides,
                metric = metric,
                metricValue = metricValue,
                onElementClick = onElementClick,
                cellWidth = cellWidth,
                cellHeight = cellHeight,
            )
        }
    }
}

@Composable
private fun GroupedHeaderRow(cellWidth: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(18) { index ->
            Text(
                text = (index + 1).toString(),
                modifier = Modifier.width(cellWidth),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SeriesGroupedBlock(
    title: String,
    items: List<Element>,
    metric: ElementCellMetric,
    metricValue: (Element, ElementCellMetric) -> String?,
    onElementClick: (Element) -> Unit,
    cellWidth: Dp,
    cellHeight: Dp,
) {
    Column(
        modifier = Modifier.padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                title,
                modifier = Modifier
                    .width(cellWidth * 2 + 6.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            items.forEach { element ->
                PeriodicElementCell(
                    element = element,
                    metric = metric,
                    metricValue = metricValue,
                    onClick = { onElementClick(element) },
                    modifier = Modifier.size(cellWidth, cellHeight),
                    highlighted = true,
                    compact = true,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RankedPeriodicTableLayout(
    elements: List<Element>,
    form: PeriodicTableForm,
    sortField: ElementSortField?,
    sortAscending: Boolean,
    metric: ElementCellMetric,
    metricValue: (Element, ElementCellMetric) -> String?,
    properties: Map<Int, ElementProperties>,
    extendedProperties: Map<Int, ElementExtendedProperties>,
    onElementClick: (Element) -> Unit,
    modifier: Modifier,
) {
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    LazyColumn(
        modifier = modifier,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 8.dp,
            top = 4.dp,
            end = 8.dp,
            bottom = 8.dp,
        ),
    ) {
        item(key = "ranked-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (sortField == null) "原子序数列表" else "属性排序结果",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Text(
                        text = "${form.displayName} · ${elements.size} 个元素",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (sortField == null) {
                        "1–118"
                    } else {
                        "${sortField.shortName} · ${if (sortAscending) "升序" else "降序"}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.64f),
            )
        }
        itemsIndexed(
            items = elements,
            key = { _, element -> element.atomicNumber },
        ) { index, element ->
            val accent = if (element.category == ElementCategory.UNKNOWN) {
                MaterialTheme.colorScheme.outline
            } else {
                element.category.color
            }
            val sortValue = sortField?.subtitleFor(
                element = element,
                properties = properties[element.atomicNumber],
                extended = extendedProperties[element.atomicNumber],
            )
            val metricText = metricValue(element, metric)
                ?.trim()
                ?.takeIf { it.isNotEmpty() && it != "—" }
            val secondary = buildList {
                add(element.category.shortLabel)
                if (metric != ElementCellMetric.NONE && metricText != null) {
                    add("${metric.shortName} $metricText")
                } else {
                    add(element.atomicMassDisplay)
                }
            }.joinToString(" · ")
            val rank = index + 1
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = "打开${element.nameZh}详情",
                        onClick = { onElementClick(element) },
                    )
                    .semantics(mergeDescendants = true) {
                        contentDescription =
                            "第 $rank 位，${element.atomicNumber}，${element.nameZh}，${element.symbol}"
                        stateDescription = buildString {
                            append(if (sortField == null) "原子序数" else sortField.displayName)
                            append(" ")
                            append(if (sortAscending) "升序" else "降序")
                            sortValue?.let {
                                append("，$it")
                            }
                        }
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 5.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "#$rank",
                        modifier = Modifier.width(34.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 42.dp, height = 38.dp)
                            .background(
                                accent.copy(alpha = if (darkSurface) 0.18f else 0.10f),
                                RoundedCornerShape(5.dp),
                            )
                            .border(
                                width = 0.75.dp,
                                color = accent.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(5.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = element.symbol,
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = NunitoSymbol),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${element.atomicNumber} · ${element.nameZh}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = secondary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = sortValue ?: element.atomicMassDisplay,
                        modifier = Modifier.widthIn(max = 112.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider(
                    thickness = 1.dp,
                    color = accent.copy(alpha = 0.52f),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PeriodicElementCell(
    element: Element,
    metric: ElementCellMetric,
    metricValue: (Element, ElementCellMetric) -> String?,
    onClick: () -> Unit,
    modifier: Modifier,
    highlighted: Boolean,
    compact: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val categoryColor = if (element.category == ElementCategory.UNKNOWN) {
        colors.outline
    } else {
        element.category.color
    }
    // Reference style: a large, left-aligned symbol with the localised name
    // underneath and a thin category-coloured underline at the foot of the
    // cell, drawn straight onto the canvas rather than as a solid tile.
    val symbolColor = colors.onSurface
    val secondaryColor = colors.onSurfaceVariant
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.75f)
    val subtitle = metricValue(element, metric)
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it != "—" }
    val textMeasurer = requireNotNull(LocalPeriodicTableTextMeasurer.current)
    val symbolBase = MaterialTheme.typography.headlineSmall.copy(
        fontFamily = NunitoSymbol,
        fontWeight = FontWeight.SemiBold,
        color = symbolColor,
    )
    val nameBase = MaterialTheme.typography.labelSmall.copy(color = secondaryColor)
    val numberBase = MaterialTheme.typography.labelSmall.copy(
        color = secondaryColor.copy(alpha = 0.85f),
    )
    val subtitleBase = MaterialTheme.typography.labelSmall.copy(
        color = secondaryColor.copy(alpha = 0.7f),
    )
    val padFraction = if (compact) 0.08f else 0.06f
    Canvas(
        modifier = modifier
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "打开${element.nameZh}详情",
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "${element.atomicNumber}，${element.nameZh}，${element.symbol}"
                stateDescription = subtitle?.let { "${metric.displayName} $it" }
                    ?: "${metric.displayName} 暂无数据"
                customActions = listOf(
                    CustomAccessibilityAction("打开${element.nameZh}详情") {
                        onClick()
                        true
                    },
                )
            }
            .drawWithCache {
                fun widthSp(fraction: Float) =
                    (size.width * fraction / density / fontScale).sp
                val symbolStyle = symbolBase.copy(
                    fontSize = widthSp(0.37f),
                    lineHeight = widthSp(0.42f),
                )
                val nameStyle = nameBase.copy(
                    fontSize = widthSp(0.165f),
                    lineHeight = widthSp(0.20f),
                )
                val numberStyle = numberBase.copy(
                    fontSize = widthSp(0.145f),
                    lineHeight = widthSp(0.16f),
                )
                val subtitleStyle = subtitleBase.copy(
                    fontSize = widthSp(0.12f),
                    lineHeight = widthSp(0.13f),
                )
                fun measured(
                    text: String,
                    style: androidx.compose.ui.text.TextStyle,
                    maxWidth: Int,
                ) = textMeasurer.measure(
                    text = text,
                    style = style,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxWidth.coerceAtLeast(1)),
                )
                val pad = size.width * padFraction
                val contentWidth = (size.width - pad * 2f).roundToInt().coerceAtLeast(1)
                val numberLayout = measured(
                    element.atomicNumber.toString(),
                    numberStyle,
                    (size.width * 0.42f).roundToInt(),
                )
                val symbolLayout = measured(element.symbol, symbolStyle, contentWidth)
                val nameLayout = measured(element.nameZh, nameStyle, contentWidth)
                val subtitleLayout = subtitle?.let {
                    measured(it, subtitleStyle, (size.width * 0.55f).roundToInt())
                }
                val topPad = size.height * 0.055f
                val underlineHeight = (size.height * 0.028f).coerceIn(2f, 4.dp.toPx())
                val symbolTop = size.height * 0.30f
                val nameTop = symbolTop + symbolLayout.size.height + size.height * 0.015f
                val underlineY = size.height - underlineHeight - size.height * 0.07f
                onDrawBehind {
                    if (highlighted) {
                        drawRoundRect(
                            color = symbolColor.copy(alpha = 0.10f),
                            size = Size(size.width, size.height),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }
                    drawText(numberLayout, topLeft = Offset(pad, topPad))
                    subtitleLayout?.let { layout ->
                        drawText(
                            layout,
                            topLeft = Offset(size.width - pad - layout.size.width, topPad),
                        )
                    }
                    drawText(symbolLayout, topLeft = Offset(pad, symbolTop))
                    drawText(nameLayout, topLeft = Offset(pad, nameTop))
                    drawRoundRect(
                        color = categoryColor,
                        topLeft = Offset(pad, underlineY),
                        size = Size(size.width - pad * 2f, underlineHeight),
                        cornerRadius = CornerRadius(underlineHeight / 2f, underlineHeight / 2f),
                    )
                }
            },
    ) {}
}

private fun chunkCellsHeight(metric: ElementCellMetric): Dp =
    if (metric == ElementCellMetric.ATOMIC_MASS) 48.dp else 52.dp

/**
 * Default subtitle provider for the shared Element model. Atomic radius is
 * intentionally unavailable here; inject it through [AdvancedPeriodicTable]'s
 * [metricValue] callback when extended property data is loaded.
 */
fun defaultMetricValue(
    element: Element,
    metric: ElementCellMetric,
): String? = when (metric) {
    ElementCellMetric.ATOMIC_MASS -> element.atomicMassDisplay
    ElementCellMetric.ELECTRON_SHELLS -> element.electronShells
        .takeIf { it.isNotEmpty() }
        ?.joinToString("·")
    ElementCellMetric.ELECTRONEGATIVITY -> cleanMetricText(element.electronegativity)
    ElementCellMetric.DENSITY -> cleanMetricText(element.density)
    ElementCellMetric.MELTING_POINT -> cleanMetricText(element.meltingPoint)
    ElementCellMetric.BOILING_POINT -> cleanMetricText(element.boilingPoint)
    ElementCellMetric.ATOMIC_RADIUS -> null
    ElementCellMetric.COVALENT_RADIUS -> null
    ElementCellMetric.FIRST_IONIZATION -> null
    ElementCellMetric.NONE -> null
}

private fun cleanMetricText(value: String): String? {
    val cleaned = value.trim()
    if (cleaned.isBlank()) return null
    val firstLine = cleaned.lineSequence().firstOrNull().orEmpty()
    return firstLine
        .replace(Regex("""\s+"""), " ")
        .take(18)
        .takeIf { it.isNotBlank() }
}

internal fun shortAtomicNumber(period: Int, group: Int): Int? =
    shortFormRowOrNull(period)
        ?.cells
        ?.getOrNull(group - 1)
        ?.let { cell -> (cell as? ShortFormCell.ElementCell)?.atomicNumber }

/**
 * Resolves the 18-column IUPAC group directly from the atomic number.
 * Data files have historically mixed old short-form group numbers (3-8) with
 * IUPAC group numbers (13-18) in period 3, so grid placement must not depend
 * on the stored field alone.
 */
internal fun iupacGroupForAtomicNumber(atomicNumber: Int): Int? = when (atomicNumber) {
    1 -> 1
    2 -> 18
    in 3..4 -> atomicNumber - 2
    in 5..10 -> atomicNumber + 8
    in 11..12 -> atomicNumber - 10
    in 13..18 -> atomicNumber
    in 19..36 -> atomicNumber - 18
    in 37..54 -> atomicNumber - 36
    in 55..56 -> atomicNumber - 54
    in 57..71 -> null
    in 72..86 -> atomicNumber - 68
    in 87..88 -> atomicNumber - 86
    in 89..103 -> null
    in 104..118 -> atomicNumber - 100
    else -> null
}

internal const val SHORT_FORM_COLUMNS = 10

internal val SHORT_FORM_LANTHANIDE_RANGE = 57..71
internal val SHORT_FORM_ACTINIDE_RANGE = 89..103

internal sealed interface ShortFormCell {
    data class ElementCell(val atomicNumber: Int) : ShortFormCell
    data class SeriesEntry(
        val title: String,
        val range: IntRange,
    ) : ShortFormCell

    data object Empty : ShortFormCell
}

internal data class ShortFormRow(
    val periodLabel: String,
    val cells: List<ShortFormCell>,
) {
    init {
        require(cells.size == SHORT_FORM_COLUMNS)
    }
}

private fun shortFormRowOrNull(period: Int): ShortFormRow? =
    shortsFormRows.firstOrNull { it.periodLabel == period.toString() }

internal fun shortFormRow(period: Int): ShortFormRow =
    shortFormRowOrNull(period) ?: error("Unknown short-form period $period")

/**
 * Compact historical short form expressed as an explicit 10-column grid.
 * Rows 8 and 10 hold lanthanide and actinide entry cells. The f rows below
 * the main table are shown only while the corresponding series is expanded.
 */
internal val shortsFormRows: List<ShortFormRow> = listOf(
    ShortFormRow(
        "1",
        listOf(
            ShortFormCell.ElementCell(1),
            ShortFormCell.Empty,
            ShortFormCell.Empty,
            ShortFormCell.Empty,
            ShortFormCell.Empty,
            ShortFormCell.Empty,
            ShortFormCell.Empty,
            ShortFormCell.Empty,
            ShortFormCell.Empty,
            ShortFormCell.ElementCell(2),
        ),
    ),
    ShortFormRow("2", (3..10).map { ShortFormCell.ElementCell(it) } + List(2) { ShortFormCell.Empty }),
    ShortFormRow("3", (11..18).map { ShortFormCell.ElementCell(it) } + List(2) { ShortFormCell.Empty }),
    ShortFormRow(
        "4",
        (19..28).map { ShortFormCell.ElementCell(it) },
    ),
    ShortFormRow(
        "5",
        (29..36).map { ShortFormCell.ElementCell(it) } + List(2) { ShortFormCell.Empty },
    ),
    ShortFormRow(
        "6",
        (37..46).map { ShortFormCell.ElementCell(it) },
    ),
    ShortFormRow(
        "7",
        (47..54).map { ShortFormCell.ElementCell(it) } + List(2) { ShortFormCell.Empty },
    ),
    ShortFormRow(
        "8",
        listOf(
            ShortFormCell.ElementCell(55),
            ShortFormCell.ElementCell(56),
            ShortFormCell.SeriesEntry("镧系", SHORT_FORM_LANTHANIDE_RANGE),
        ) + (72..78).map { ShortFormCell.ElementCell(it) },
    ),
    ShortFormRow(
        "9",
        (79..86).map { ShortFormCell.ElementCell(it) } + List(2) { ShortFormCell.Empty },
    ),
    ShortFormRow(
        "10",
        listOf(
            ShortFormCell.ElementCell(87),
            ShortFormCell.ElementCell(88),
            ShortFormCell.SeriesEntry("锕系", SHORT_FORM_ACTINIDE_RANGE),
        ) + (104..110).map { ShortFormCell.ElementCell(it) },
    ),
    ShortFormRow(
        "11",
        (111..118).map { ShortFormCell.ElementCell(it) } + List(2) { ShortFormCell.Empty },
    ),
)

internal val shortFormSeriesRows: List<ShortFormRow> = listOf(
    ShortFormRow(
        "f",
        listOf(ShortFormCell.Empty) +
            (57..64).map { ShortFormCell.ElementCell(it) } +
            List(1) { ShortFormCell.Empty },
    ),
    ShortFormRow(
        "f",
        listOf(ShortFormCell.Empty) +
            (65..71).map { ShortFormCell.ElementCell(it) } +
            List(2) { ShortFormCell.Empty },
    ),
    ShortFormRow(
        "f",
        listOf(ShortFormCell.Empty) +
            (89..96).map { ShortFormCell.ElementCell(it) } +
            List(1) { ShortFormCell.Empty },
    ),
    ShortFormRow(
        "f",
        listOf(ShortFormCell.Empty) +
            (97..103).map { ShortFormCell.ElementCell(it) } +
            List(2) { ShortFormCell.Empty },
    ),
)

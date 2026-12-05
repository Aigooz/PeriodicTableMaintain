package io.github.periodictable.maintain.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.ElementSortField
import io.github.periodictable.maintain.data.ElementProperties
import io.github.periodictable.maintain.data.ElementExtendedProperties
import io.github.periodictable.maintain.data.sortElements
import io.github.periodictable.maintain.data.subtitleFor
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider

@Composable
fun PeriodicTableScreen(
    elements: List<Element>,
    query: String,
    selectedCategory: ElementCategory?,
    favorites: Set<Int>,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (ElementCategory?) -> Unit,
    onElementClick: (Element) -> Unit,
    onToggleFavorite: (Element) -> Unit,
    dataWarning: String? = null,
    preferGrid: Boolean = true,
    onViewModeChange: (Boolean) -> Unit = {},
    tableForm: PeriodicTableForm = PeriodicTableForm.IUPAC,
    cellMetric: ElementCellMetric = ElementCellMetric.NONE,
    sortField: ElementSortField? = null,
    sortAscending: Boolean = true,
    lanthanidesExpanded: Boolean = true,
    actinidesExpanded: Boolean = true,
    tableZoom: Float = PeriodicTablePreferences.DEFAULT_ZOOM,
    elementProperties: Map<Int, ElementProperties> = emptyMap(),
    elementExtendedProperties: Map<Int, ElementExtendedProperties> = emptyMap(),
    onPreferencesChange: (PeriodicTablePreferences) -> Unit = {},
    onSortFieldChange: (ElementSortField?) -> Unit = {},
    onSortDirectionChange: (Boolean) -> Unit = {},
    onOpenIsotopes: () -> Unit = {},
    onOpenReferenceTables: () -> Unit = {},
    onOpenReactions: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    gridScrollState: ScrollState = rememberScrollState(),
) {
    val configuration = LocalConfiguration.current
    val compact = configuration.screenWidthDp < 600
    val fontScale = LocalDensity.current.fontScale
    val largeText = usesLargeTextLayout(fontScale)
    val focusManager = LocalFocusManager.current
    var controlsCollapsed by rememberSaveable { mutableStateOf(true) }
    var sortExpanded by rememberSaveable { mutableStateOf(false) }
    var metricMenuExpanded by rememberSaveable { mutableStateOf(false) }
    val cellWidth = when {
        fontScale > 1.5f -> 60.dp
        fontScale > 1.15f -> 56.dp
        else -> 54.dp
    }
    val cellHeight = when {
        fontScale > 1.5f -> 96.dp
        fontScale > 1.15f -> 72.dp
        else -> 54.dp
    }
    val showGrid = query.isBlank() && selectedCategory == null &&
        (!compact || preferGrid)
    val darkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val canSwitchView = compact && query.isBlank() && selectedCategory == null
    val headerColor = if (darkSurface) Color(0xFF103330) else Color(0xFF073F3B)
    val headerContentColor = Color(0xFFF5FFFC)
    val categoryTint = if (darkSurface) 0.28f else 0.24f
    val orderedElements = remember(
        elements,
        elementProperties,
        elementExtendedProperties,
        sortField,
        sortAscending,
    ) {
        if (sortField == null) {
            elements
        } else {
            sortElements(
                elements = elements,
                properties = elementProperties,
                extendedProperties = elementExtendedProperties,
                field = sortField,
                ascending = sortAscending,
            )
        }
    }
    val filteredElements = remember(orderedElements, query, selectedCategory) {
        val normalized = query.trim()
        orderedElements.filter { element ->
            (selectedCategory == null || element.category == selectedCategory) &&
                (
                    normalized.isBlank() ||
                        element.atomicNumber.toString() == normalized ||
                        element.symbol.contains(normalized, ignoreCase = true) ||
                        element.nameZh.contains(normalized, ignoreCase = true) ||
                        element.nameEn.contains(normalized, ignoreCase = true)
                    )
        }
    }
    val metricResolver: (Element, ElementCellMetric) -> String? = remember(
        elementProperties,
        elementExtendedProperties,
    ) {
        { element, metric ->
            defaultMetricValue(element, metric)
                ?: periodicMetricValue(
                    element = element,
                    metric = metric,
                    properties = elementProperties[element.atomicNumber],
                    extended = elementExtendedProperties[element.atomicNumber],
                )
        }
    }
    val formLayout = tableForm
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item(key = "header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerColor),
            ) {
                PeriodicHeaderBackdrop(Modifier.matchParentSize())
                Column(
                    modifier = Modifier.padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 8.dp,
                    ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "元素周期表",
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = headerContentColor,
                                maxLines = 1,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AccentDot(Color(0xFFFFC857))
                                Text(
                                    text = "1–118 · 离线数据",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = headerContentColor.copy(alpha = 0.72f),
                                )
                            }
                        }
                        if (canSwitchView) {
                            if (showGrid && !largeText) {
                                IconButton(
                                    onClick = { onViewModeChange(false) },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(headerContentColor.copy(alpha = 0.10f)),
                                ) {
                                    Icon(
                                        Icons.Default.ViewAgenda,
                                        contentDescription = "切换到列表",
                                        tint = headerContentColor,
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                            } else {
                                IconButton(
                                    onClick = { onViewModeChange(true) },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(headerContentColor.copy(alpha = 0.10f)),
                                ) {
                                    Icon(
                                        Icons.Default.GridView,
                                        contentDescription = "切换到周期表",
                                        tint = headerContentColor,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        placeholder = {
                            Text(
                                "搜索名称、符号或序号",
                                color = headerContentColor.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = headerContentColor.copy(alpha = 0.78f),
                            )
                        },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "清除搜索",
                                        modifier = Modifier.size(18.dp),
                                        tint = headerContentColor.copy(alpha = 0.78f),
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
                            focusedPlaceholderColor = headerContentColor.copy(alpha = 0.64f),
                            unfocusedPlaceholderColor = headerContentColor.copy(alpha = 0.64f),
                        ),
                    )
                }
            }
        }
        item(key = "categories") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CategoryQuickFilter(
                    label = "全部",
                    selected = selectedCategory == null,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = { onCategoryChange(null) },
                    modifier = Modifier.width(62.dp),
                )
                ElementCategory.entries
                    .filter { it != ElementCategory.UNKNOWN }
                    .forEach { category ->
                    CategoryQuickFilter(
                        label = category.shortLabel,
                        selected = selectedCategory == category,
                        color = category.color,
                        onClick = { onCategoryChange(category) },
                        modifier = Modifier.width(62.dp),
                    )
                }
            }
        }
        item(key = "tool-shortcuts") {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = onOpenIsotopes,
                        label = { Text("同位素") },
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = onOpenReferenceTables,
                        label = { Text("实用图表") },
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = onOpenReactions,
                        label = { Text("反应与词典") },
                    )
                }
                item {
                    FilterChip(
                        selected = sortField != null,
                        onClick = { sortExpanded = true },
                        label = {
                            Text(
                                sortField?.shortName?.let { "排序：$it" } ?: "元素排序",
                            )
                        },
                    )
                    DropdownMenu(
                        expanded = sortExpanded,
                        onDismissRequest = { sortExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("恢复原子序数顺序") },
                            onClick = {
                                onSortFieldChange(null)
                                sortExpanded = false
                            },
                        )
                        ElementSortField.entries.forEach { field ->
                            DropdownMenuItem(
                                text = { Text(field.displayName) },
                                onClick = {
                                    onSortFieldChange(field)
                                    sortExpanded = false
                                },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (sortAscending) "方向：从低到高" else "方向：从高到低",
                                )
                            },
                            onClick = { onSortDirectionChange(!sortAscending) },
                        )
                    }
                }
            }
        }
        if (dataWarning != null) {
            item(key = "data-warning") {
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        dataWarning,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
        item(key = "result-spacing") {
            Spacer(Modifier.height(4.dp))
        }
        when {
            filteredElements.isEmpty() -> item(key = "empty") {
                EmptyState(
                    query = query,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
            }

            showGrid && filteredElements.size == 118 -> item(key = "periodic-grid") {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "周期表",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TextButton(onClick = { controlsCollapsed = !controlsCollapsed }) {
                            Icon(
                                if (controlsCollapsed) {
                                    Icons.Default.GridView
                                } else {
                                    Icons.Default.Tune
                                },
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (controlsCollapsed) "布局" else "收起")
                        }
                        TextButton(onClick = { sortExpanded = true }) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(sortField?.shortName ?: "排序", maxLines = 1)
                            DropdownMenu(
                                expanded = sortExpanded,
                                onDismissRequest = { sortExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("恢复原子序数顺序") },
                                    onClick = {
                                        onSortFieldChange(null)
                                        sortExpanded = false
                                    },
                                )
                                ElementSortField.entries.forEach { field ->
                                    DropdownMenuItem(
                                        text = { Text(field.displayName) },
                                        onClick = {
                                            onSortFieldChange(field)
                                            sortExpanded = false
                                        },
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (sortAscending) {
                                                "方向：从低到高"
                                            } else {
                                                "方向：从高到低"
                                            },
                                        )
                                    },
                                    onClick = { onSortDirectionChange(!sortAscending) },
                                )
                            }
                        }
                        IconButton(
                            onClick = { metricMenuExpanded = true },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = "切换元素显示属性",
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = metricMenuExpanded,
                            onDismissRequest = { metricMenuExpanded = false },
                        ) {
                            ElementCellMetric.entries.forEach { metric ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (cellMetric == metric) {
                                                "✓ ${metric.displayName}"
                                            } else {
                                                metric.displayName
                                            },
                                        )
                                    },
                                    onClick = {
                                        onPreferencesChange(
                                            PeriodicTablePreferences(
                                                form = tableForm,
                                                cellMetric = metric,
                                                lanthanidesExpanded = lanthanidesExpanded,
                                                actinidesExpanded = actinidesExpanded,
                                                sortField = sortField,
                                                sortAscending = sortAscending,
                                                zoom = tableZoom,
                                            ),
                                        )
                                        metricMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    AdvancedPeriodicTable(
                        elements = filteredElements,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(
                                min = if (formLayout == PeriodicTableForm.LIST) {
                                    (filteredElements.size.coerceAtLeast(1) * 88)
                                        .coerceIn(320, 720)
                                        .dp
                                } else {
                                    if (controlsCollapsed) {
                                        500.dp
                                    } else {
                                        620.dp
                                    }
                                },
                            )
                            .padding(horizontal = 4.dp),
                        initialPreferences = PeriodicTablePreferences(
                            form = tableForm,
                            cellMetric = cellMetric,
                            lanthanidesExpanded = lanthanidesExpanded,
                            actinidesExpanded = actinidesExpanded,
                            sortField = sortField,
                            sortAscending = sortAscending,
                            zoom = tableZoom,
                        ),
                        showControls = !controlsCollapsed,
                        onPreferencesChange = onPreferencesChange,
                        onElementClick = onElementClick,
                        metricValue = metricResolver,
                    )
                }
            }

            else -> {
                items(
                    filteredElements,
                    key = { element -> element.atomicNumber },
                ) { element ->
                    val index = filteredElements.indexOf(element)
                    val activeSort = sortField.takeIf {
                        query.isBlank() && selectedCategory == null
                    }
                    ElementCard(
                        element = element,
                        favorite = element.atomicNumber in favorites,
                        darkSurface = darkSurface,
                        sortField = activeSort,
                        rank = (index + 1).takeIf { activeSort != null },
                        sortValue = activeSort?.subtitleFor(
                            element = element,
                            properties = elementProperties[element.atomicNumber],
                            extended = elementExtendedProperties[element.atomicNumber],
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 8.dp),
                        onClick = { onElementClick(element) },
                        onFavorite = { onToggleFavorite(element) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ListSymbolBadge(symbol: String, color: Color, darkSurface: Boolean) {
    val fontScale = LocalDensity.current.fontScale
    val badgeSize = (44f * maxOf(1f, fontScale.coerceAtMost(2f))).dp
    Box(
        modifier = Modifier
            .size(badgeSize)
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = if (darkSurface) 0.20f else 0.12f))
            .border(
                1.dp,
                color.copy(alpha = if (darkSurface) 0.86f else 0.72f),
                RoundedCornerShape(6.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
@Composable
private fun EmptyState(query: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.heightIn(min = 180.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("没有匹配元素", style = MaterialTheme.typography.titleMedium)
            Text(
                if (query.isBlank()) "请选择其他分类" else "请尝试更短的名称、符号或原子序数",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PeriodicGrid(
    elements: List<Element>,
    favorites: Set<Int>,
    cellWidth: androidx.compose.ui.unit.Dp,
    cellHeight: androidx.compose.ui.unit.Dp,
    fitToWidth: Boolean,
    darkSurface: Boolean,
    scrollState: ScrollState,
    onElementClick: (Element) -> Unit,
    onFavorite: (Element) -> Unit,
) {
    val gap = if (fitToWidth) 1.dp else 3.dp
    val gridRows = remember(elements) { elements.groupBy { it.gridRow } }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        val sidePadding = if (fitToWidth) 2.dp else 12.dp
        val rowLabelWidth = if (fitToWidth) 12.dp else 22.dp
        val fittedCellWidth = (
            (availableWidth - sidePadding * 2 - rowLabelWidth - gap * 17) / 18
            ).coerceAtLeast(12.dp)
        val effectiveCellWidth = if (fitToWidth) fittedCellWidth else cellWidth
        val effectiveCellHeight = if (fitToWidth) 30.dp else cellHeight
        val tableWidth = sidePadding * 2 + rowLabelWidth +
            effectiveCellWidth * 18 + gap * 17
        val dense = isDenseTableLayout(
            fontScale = LocalDensity.current.fontScale,
            usesFitToWidth = fitToWidth,
        )
        Box(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .width(if (fitToWidth) availableWidth else tableWidth)
                    .then(
                        if (fitToWidth) {
                            Modifier
                        } else {
                            Modifier.horizontalScroll(scrollState)
                        },
                    )
                    .padding(horizontal = sidePadding)
                    .padding(bottom = if (fitToWidth) 0.dp else 10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    Spacer(Modifier.width(rowLabelWidth))
                    for (column in 1..18) {
                        Text(
                            text = column.toString(),
                            modifier = Modifier.width(effectiveCellWidth),
                            style = if (dense) {
                                MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 7.sp,
                                    lineHeight = 8.sp,
                                )
                            } else {
                                MaterialTheme.typography.labelSmall
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                for (row in 1..9) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = row.toString(),
                            modifier = Modifier
                                .width(rowLabelWidth)
                                .height(effectiveCellHeight),
                            style = if (dense) {
                                MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp)
                            } else {
                                MaterialTheme.typography.labelSmall
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            for (column in 1..18) {
                                val element = gridRows[row]?.firstOrNull { it.gridColumn == column }
                                if (element == null) {
                                    Spacer(
                                        Modifier.size(
                                            width = effectiveCellWidth,
                                            height = effectiveCellHeight,
                                        ),
                                    )
                                } else {
                                    ElementCell(
                                        element = element,
                                        favorite = element.atomicNumber in favorites,
                                        cellWidth = effectiveCellWidth,
                                        cellHeight = effectiveCellHeight,
                                        dense = dense,
                                        darkSurface = darkSurface,
                                        onClick = { onElementClick(element) },
                                        onFavorite = { onFavorite(element) },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(if (fitToWidth) 2.dp else 3.dp))
                }
                Text(
                    "第 8 行：57–71 镧系 · 第 9 行：89–103 锕系",
                    style = if (dense) {
                        MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp)
                    } else {
                        MaterialTheme.typography.labelSmall
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = rowLabelWidth, top = 6.dp),
                )
            }
            if (!fitToWidth) {
                HorizontalScrollIndicator(
                    scrollState = scrollState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ElementCell(
    element: Element,
    favorite: Boolean,
    cellWidth: androidx.compose.ui.unit.Dp,
    cellHeight: androidx.compose.ui.unit.Dp,
    dense: Boolean,
    darkSurface: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
) {
    val compactAtLargeText = LocalDensity.current.fontScale > 1.5f
    val interactionSource = remember { MutableInteractionSource() }
    val accent = if (element.category == ElementCategory.UNKNOWN) {
        MaterialTheme.colorScheme.outline
    } else {
        element.category.color
    }
    val container = if (darkSurface) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        accent.copy(alpha = 0.075f)
    }
    Box(
        modifier = Modifier
            .size(width = cellWidth, height = cellHeight)
            .pressScale(interactionSource)
            .clip(RoundedCornerShape(if (dense) 3.dp else 6.dp))
            .background(container)
            .border(
                if (dense) 0.5.dp else 1.dp,
                accent.copy(alpha = if (darkSurface) 0.68f else 0.42f),
                RoundedCornerShape(if (dense) 3.dp else 6.dp),
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = "打开${element.nameZh}详情",
                onLongClickLabel = if (favorite) "取消收藏${element.nameZh}" else "收藏${element.nameZh}",
                onClick = onClick,
                onLongClick = onFavorite,
            )
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "${element.atomicNumber}，${element.nameZh}，${element.symbol}"
                stateDescription = if (favorite) "已收藏" else "未收藏"
                customActions = listOf(
                    CustomAccessibilityAction(
                        label = if (favorite) {
                            "取消收藏${element.nameZh}"
                        } else {
                            "收藏${element.nameZh}"
                        },
                    ) {
                        onFavorite()
                        true
                    },
                )
            }
            .padding(if (dense) 1.dp else 3.dp),
    ) {
        Text(
            text = element.atomicNumber.toString(),
            style = if (dense) {
                MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp, lineHeight = 6.sp)
            } else {
                MaterialTheme.typography.labelSmall
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.TopStart),
            maxLines = 1,
        )
        // Favoriting is a long-press or a TalkBack custom action on the cell.
        // Show a marker only when it communicates an active favorite.
        if (favorite && !dense) {
            Icon(
                Icons.Default.Star,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(12.dp),
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
        Text(
            text = element.symbol,
            style = if (dense) {
                MaterialTheme.typography.labelMedium.copy(
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                )
            } else {
                MaterialTheme.typography.titleSmall
            },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = if (dense) 0.dp else (-1).dp),
            maxLines = 1,
        )
        if (!dense && !compactAtLargeText) {
            Text(
                text = element.nameZh,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp),
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(if (dense) 2.dp else 3.dp)
                .background(accent),
        )
    }
}

internal fun isDenseTableLayout(fontScale: Float, usesFitToWidth: Boolean): Boolean =
    usesFitToWidth && fontScale <= 1.3f

@Composable
private fun CategoryQuickFilter(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 32.dp)
            .semantics { contentDescription = "筛选：$label" },
        color = if (selected) {
            color.copy(alpha = 0.20f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(
            1.dp,
            if (selected) {
                color.copy(alpha = 0.78f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            },
        ),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ElementCard(
    element: Element,
    favorite: Boolean,
    darkSurface: Boolean,
    onClick: (Element) -> Unit,
    onFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    sortField: ElementSortField? = null,
    rank: Int? = null,
    sortValue: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        modifier = modifier
            .pressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                onClick(element)
            },
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ListSymbolBadge(
                symbol = element.symbol,
                color = element.category.color,
                darkSurface = darkSurface,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (rank != null) {
                        "#$rank · ${element.atomicNumber} ${element.nameZh}"
                    } else {
                        "${element.atomicNumber} · ${element.nameZh}"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (sortField != null) {
                        "${sortField.shortName} $sortValue · " +
                            element.atomicMassDisplay
                    } else {
                        element.atomicMassDisplay
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (favorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (favorite) {
                        "取消收藏 ${element.nameZh}"
                    } else {
                        "收藏 ${element.nameZh}"
                    },
                    tint = if (favorite) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

private fun periodicMetricValue(
    element: Element,
    metric: ElementCellMetric,
    properties: ElementProperties?,
    extended: ElementExtendedProperties?,
): String? = when (metric) {
    ElementCellMetric.ATOMIC_RADIUS -> properties?.atomicRadiusPm?.let { "$it pm" }
    ElementCellMetric.COVALENT_RADIUS -> properties?.covalentRadiusPm?.let { "$it pm" }
    ElementCellMetric.FIRST_IONIZATION -> properties?.firstIonizationEv
        ?.let { "${formatTableMetric(it)} eV" }
    ElementCellMetric.DENSITY -> element.density.takeIf(String::isNotBlank)
        ?: liquidDensityZh(extended?.liquidDensity.orEmpty()).takeIf(String::isNotBlank)
    else -> null
}

private fun formatTableMetric(value: Double): String =
    String.format(java.util.Locale.ROOT, "%.3f", value).trimEnd('0').trimEnd('.')

@Composable
private fun HorizontalScrollIndicator(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val maxValue = scrollState.maxValue
    val progress = if (maxValue > 0) {
        (scrollState.value.toFloat() / maxValue).coerceIn(0f, 1f)
    } else {
        0f
    }
    BoxWithConstraints(
        modifier = modifier
            .width(86.dp)
            .height(4.dp),
    ) {
        val thumbWidth = 26.dp
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        )
        Box(
            Modifier
                .width(thumbWidth)
                .height(4.dp)
                .offset(x = (maxWidth - thumbWidth) * progress)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)),
        )
    }
}


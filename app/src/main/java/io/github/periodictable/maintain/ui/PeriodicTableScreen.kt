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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.SolidColor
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
import java.math.BigDecimal
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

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
    val focusManager = LocalFocusManager.current
    var toolsMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var searchPanelOpen by rememberSaveable { mutableStateOf(query.isNotBlank()) }
    val searchExpanded = searchPanelOpen || query.isNotBlank()
    var searchField by rememberSaveable("periodic_table_search_field") {
        mutableStateOf(PeriodicTableSearchField.ALL)
    }
    var searchFieldMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var picker by rememberSaveable { mutableStateOf(TablePicker.NONE) }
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
    val headerColor = MaterialTheme.colorScheme.background
    val headerContentColor = MaterialTheme.colorScheme.onBackground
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
    val filteredElements = remember(
        orderedElements,
        query,
        selectedCategory,
        searchField,
        elementProperties,
        elementExtendedProperties,
    ) {
        filterElementsForSearch(
            elements = orderedElements,
            query = query,
            field = searchField,
            selectedCategory = selectedCategory,
            properties = elementProperties,
            extendedProperties = elementExtendedProperties,
        )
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
    val searchPanelHeight = if (searchExpanded) 50.dp else 0.dp
    val warningHeight = if (dataWarning == null) 0.dp else 54.dp
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val tableHeight = (
            maxHeight -
                AppVisualTokens.HeaderHeight -
                searchPanelHeight -
                warningHeight -
                16.dp
            ).coerceAtLeast(1.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerColor)
                    .padding(horizontal = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppVisualTokens.HeaderHeight),
                ) {
                    PeriodicHeaderBackdrop(
                        modifier = Modifier.fillMaxSize(),
                        accent = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { onViewModeChange(!showGrid) },
                            enabled = canSwitchView,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                if (showGrid) {
                                    Icons.AutoMirrored.Filled.ViewList
                                } else {
                                    Icons.Default.GridView
                                },
                                contentDescription = if (showGrid) "切换到列表" else "切换到周期表",
                                tint = if (canSwitchView) headerContentColor else
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                            )
                        }
                        Spacer(Modifier.width(48.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "元素周期表",
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 22.sp,
                                    lineHeight = 26.sp,
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = headerContentColor,
                                maxLines = 1,
                            )
                            Text(
                                "1–118 元素 · 离线数据",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (query.isNotBlank()) {
                                        searchPanelOpen = false
                                        focusManager.clearFocus()
                                        searchFieldMenuExpanded = false
                                        onQueryChange("")
                                    } else {
                                        searchPanelOpen = !searchPanelOpen
                                    }
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    if (searchExpanded) {
                                        Icons.Default.Close
                                    } else {
                                        Icons.Default.Search
                                    },
                                    contentDescription = if (searchExpanded) "收起搜索" else "搜索元素",
                                    tint = headerContentColor,
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { toolsMenuExpanded = true },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = "更多化学工具",
                                        tint = headerContentColor,
                                    )
                                }
                                DropdownMenu(
                                    expanded = toolsMenuExpanded,
                                    onDismissRequest = { toolsMenuExpanded = false },
                                ) {
                                DropdownMenuItem(
                                    text = {
                                        Text("元素分类 · ${selectedCategory?.displayName ?: "全部"}")
                                    },
                                    onClick = {
                                        picker = TablePicker.CATEGORY
                                        toolsMenuExpanded = false
                                    },
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text("排序 · ${sortField?.displayName ?: "原子序数"} · ${if (sortAscending) "升序" else "降序"}")
                                    },
                                    onClick = {
                                        picker = TablePicker.SORT
                                        toolsMenuExpanded = false
                                    },
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("单元格数据 · ${cellMetric.displayName}") },
                                    onClick = {
                                        picker = TablePicker.METRIC
                                        toolsMenuExpanded = false
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("周期表形式 · ${tableForm.displayName}") },
                                    onClick = {
                                        picker = TablePicker.FORM
                                        toolsMenuExpanded = false
                                    },
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("同位素搜索") },
                                    onClick = { toolsMenuExpanded = false; onOpenIsotopes() },
                                )
                                DropdownMenuItem(
                                    text = { Text("实用图表") },
                                    onClick = { toolsMenuExpanded = false; onOpenReferenceTables() },
                                )
                                DropdownMenuItem(
                                    text = { Text("反应与术语词典") },
                                    onClick = { toolsMenuExpanded = false; onOpenReactions() },
                                )
                                DropdownMenuItem(
                                    text = { Text("设置") },
                                    onClick = { toolsMenuExpanded = false; onOpenSettings() },
                                )
                                }
                            }
                        }
                    }
                }
                    if (searchExpanded) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            shape = RoundedCornerShape(AppVisualTokens.PanelRadius),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { focusManager.clearFocus() },
                                ),
                                decorationBox = { innerTextField ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Default.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (query.isEmpty()) {
                                                Text(
                                                    searchField.searchHint,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            innerTextField()
                                        }
                                        if (query.isNotEmpty()) {
                                            IconButton(
                                                onClick = { onQueryChange("") },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "清除搜索",
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Box {
                                            Surface(
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    searchFieldMenuExpanded = true
                                                },
                                                modifier = Modifier
                                                    .width(if (compact) 78.dp else 90.dp)
                                                    .height(32.dp)
                                                    .semantics {
                                                        contentDescription =
                                                            "搜索字段：${searchField.displayName}"
                                                    },
                                                shape = RoundedCornerShape(6.dp),
                                                color =
                                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = searchField.displayName,
                                                        modifier = Modifier.weight(1f),
                                                        style =
                                                            MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Icon(
                                                        Icons.Default.ArrowDropDown,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                        tint =
                                                            MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = searchFieldMenuExpanded,
                                                onDismissRequest = {
                                                    searchFieldMenuExpanded = false
                                                },
                                            ) {
                                                PeriodicTableSearchField.entries.forEach { option ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Column {
                                                                Text(option.displayName)
                                                                Text(
                                                                    option.searchHint,
                                                                    style =
                                                                        MaterialTheme.typography.labelSmall,
                                                                    color =
                                                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                                                )
                                                            }
                                                        },
                                                        trailingIcon = {
                                                            if (option == searchField) {
                                                                Icon(
                                                                    Icons.Default.Check,
                                                                    contentDescription = null,
                                                                )
                                                            }
                                                        },
                                                        onClick = {
                                                            searchField = option
                                                            searchFieldMenuExpanded = false
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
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
        if (
            filteredElements.isNotEmpty() &&
            (query.isNotBlank() || selectedCategory != null)
        ) {
            item(key = "result-count") {
                Text(
                    text = "${filteredElements.size} 个元素",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        when {
            filteredElements.isEmpty() -> item(key = "empty") {
                EmptyState(
                    query = query,
                    searchField = searchField,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
            }

            showGrid && filteredElements.size == 118 -> item(key = "periodic-grid") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(tableHeight),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    AdvancedPeriodicTable(
                        elements = filteredElements,
                        modifier = Modifier.fillMaxSize(),
                        initialPreferences = PeriodicTablePreferences(
                            form = tableForm,
                            cellMetric = cellMetric,
                            lanthanidesExpanded = lanthanidesExpanded,
                            actinidesExpanded = actinidesExpanded,
                            sortField = sortField,
                            sortAscending = sortAscending,
                            zoom = tableZoom,
                        ),
                        showControls = false,
                        onPreferencesChange = onPreferencesChange,
                        onElementClick = onElementClick,
                        metricValue = metricResolver,
                        elementProperties = elementProperties,
                        elementExtendedProperties = elementExtendedProperties,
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
        if (picker != TablePicker.NONE) {
            val categories = ElementCategory.entries.filter { it != ElementCategory.UNKNOWN }
            val sortFields = ElementSortField.entries.filter {
                it != ElementSortField.ATOMIC_NUMBER
            }
            val options: List<Pair<String, Boolean>> = when (picker) {
                TablePicker.CATEGORY -> listOf("全部" to (selectedCategory == null)) +
                    categories.map { it.displayName to (it == selectedCategory) }
                TablePicker.SORT -> listOf("原子序数" to (sortField == null)) +
                    sortFields.map { it.displayName to (it == sortField) }
                TablePicker.METRIC -> ElementCellMetric.entries.map {
                    it.displayName to (it == cellMetric)
                }
                TablePicker.FORM -> PeriodicTableForm.entries.map {
                    it.displayName to (it == tableForm)
                }
                TablePicker.NONE -> emptyList()
            }
            AlertDialog(
                onDismissRequest = { picker = TablePicker.NONE },
                title = {
                    Text(
                        when (picker) {
                            TablePicker.CATEGORY -> "元素分类"
                            TablePicker.SORT -> "排序方式"
                            TablePicker.METRIC -> "单元格数据"
                            TablePicker.FORM -> "周期表形式"
                            TablePicker.NONE -> ""
                        },
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 440.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        options.forEachIndexed { index, (label, selected) ->
                            if (picker == TablePicker.CATEGORY && index == 1) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 5.dp))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        when (picker) {
                                            TablePicker.CATEGORY -> onCategoryChange(
                                                if (index == 0) null else categories[index - 1],
                                            )
                                            TablePicker.SORT -> onSortFieldChange(
                                                if (index == 0) null else sortFields[index - 1],
                                            )
                                            TablePicker.METRIC -> {
                                                val metric = ElementCellMetric.entries[index]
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
                                            }
                                            TablePicker.FORM -> {
                                                val form = PeriodicTableForm.entries[index]
                                                onPreferencesChange(
                                                    PeriodicTablePreferences(
                                                        form = form,
                                                        cellMetric = cellMetric,
                                                        lanthanidesExpanded = lanthanidesExpanded,
                                                        actinidesExpanded = actinidesExpanded,
                                                        sortField = sortField,
                                                        sortAscending = sortAscending,
                                                        zoom = tableZoom,
                                                    ),
                                                )
                                            }
                                            TablePicker.NONE -> Unit
                                        }
                                        picker = TablePicker.NONE
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = selected, onClick = null)
                                Text(label, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (picker == TablePicker.SORT) {
                            TextButton(onClick = { onSortDirectionChange(!sortAscending) }) {
                                Text(if (sortAscending) "升序" else "降序")
                            }
                        }
                        TextButton(onClick = { picker = TablePicker.NONE }) { Text("完成") }
                    }
                },
            )
        }
    }
}

internal enum class PeriodicTableSearchField(
    val displayName: String,
    val searchHint: String,
) {
    ALL("全部", "搜索名称、符号或属性"),
    NAME("名称", "搜索中文名或英文名"),
    SYMBOL("符号", "搜索元素符号"),
    ATOMIC_NUMBER("序号", "搜索原子序数"),
    ATOMIC_MASS("原子量", "搜索相对原子质量"),
    CATEGORY("分类", "搜索元素分类"),
    PERIOD_GROUP("周期/族", "搜索周期、族或第 17 族"),
    DENSITY("密度", "搜索密度，如 7.874"),
    ELECTRONEGATIVITY("电负性", "搜索电负性，如 2,20"),
    ATOMIC_RADIUS("原子半径", "搜索原子半径，单位 pm"),
    COVALENT_RADIUS("共价半径", "搜索共价半径，单位 pm"),
    ELECTRONS("电子", "搜索电子数或 2,8,1"),
    DISCOVERY_YEAR("年份", "搜索发现年份或“古代”"),
}

internal fun filterElementsForSearch(
    elements: List<Element>,
    query: String,
    field: PeriodicTableSearchField,
    selectedCategory: ElementCategory?,
    properties: Map<Int, ElementProperties>,
    extendedProperties: Map<Int, ElementExtendedProperties>,
): List<Element> = elements.filter { element ->
    (selectedCategory == null || element.category == selectedCategory) &&
        elementMatchesSearch(
            element = element,
            query = query,
            field = field,
            properties = properties[element.atomicNumber],
            extended = extendedProperties[element.atomicNumber],
        )
}

internal fun elementMatchesSearch(
    element: Element,
    query: String,
    field: PeriodicTableSearchField,
    properties: ElementProperties? = null,
    extended: ElementExtendedProperties? = null,
): Boolean {
    val normalizedQuery = normalizeSearchText(query)
    if (normalizedQuery.isBlank()) return true
    return when (field) {
        PeriodicTableSearchField.ALL ->
            matchesName(element, normalizedQuery, extended) ||
                matchesSymbol(element, normalizedQuery) ||
                matchesAtomicNumber(element, normalizedQuery) ||
                matchesAtomicMass(element, normalizedQuery) ||
                matchesCategory(element, normalizedQuery) ||
                matchesPeriodGroup(element, normalizedQuery) ||
                matchesDensity(element, normalizedQuery, extended) ||
                matchesElectronegativity(element, normalizedQuery) ||
                matchesRadius(properties?.atomicRadiusPm, normalizedQuery) ||
                matchesRadius(properties?.covalentRadiusPm, normalizedQuery) ||
                matchesElectrons(element, normalizedQuery) ||
                matchesDiscoveryYear(element, normalizedQuery)
        PeriodicTableSearchField.NAME -> matchesName(element, normalizedQuery, extended)
        PeriodicTableSearchField.SYMBOL -> matchesSymbol(element, normalizedQuery)
        PeriodicTableSearchField.ATOMIC_NUMBER -> matchesAtomicNumber(element, normalizedQuery)
        PeriodicTableSearchField.ATOMIC_MASS -> matchesAtomicMass(element, normalizedQuery)
        PeriodicTableSearchField.CATEGORY -> matchesCategory(element, normalizedQuery)
        PeriodicTableSearchField.PERIOD_GROUP -> matchesPeriodGroup(element, normalizedQuery)
        PeriodicTableSearchField.DENSITY -> matchesDensity(element, normalizedQuery, extended)
        PeriodicTableSearchField.ELECTRONEGATIVITY ->
            matchesElectronegativity(element, normalizedQuery)
        PeriodicTableSearchField.ATOMIC_RADIUS ->
            matchesRadius(properties?.atomicRadiusPm, normalizedQuery)
        PeriodicTableSearchField.COVALENT_RADIUS ->
            matchesRadius(properties?.covalentRadiusPm, normalizedQuery)
        PeriodicTableSearchField.ELECTRONS -> matchesElectrons(element, normalizedQuery)
        PeriodicTableSearchField.DISCOVERY_YEAR ->
            matchesDiscoveryYear(element, normalizedQuery)
    }
}

private fun matchesName(
    element: Element,
    normalizedQuery: String,
    extended: ElementExtendedProperties?,
): Boolean = buildList {
    add(element.nameZh)
    add(element.nameEn)
    addAll(extended?.alternativeNames.orEmpty())
}.any { normalizeSearchText(it).contains(normalizedQuery) }

private fun matchesSymbol(element: Element, normalizedQuery: String): Boolean =
    normalizeSearchText(element.symbol).contains(normalizedQuery)

private fun matchesAtomicNumber(element: Element, normalizedQuery: String): Boolean =
    parseWholeSearchNumber(normalizedQuery) == element.atomicNumber

private fun matchesAtomicMass(element: Element, normalizedQuery: String): Boolean {
    val queryNumber = parseSearchNumber(normalizedQuery)
    if (queryNumber == null) {
        return normalizeSearchText(element.atomicMassDisplay).contains(normalizedQuery)
    }
    return numbersIn(element.atomicMass).any { numberMatchesQuery(it, queryNumber) } ||
        element.atomicMassRange.any { numberMatchesQuery(it, queryNumber) }
}

private fun matchesCategory(element: Element, normalizedQuery: String): Boolean {
    val category = element.category
    return normalizeSearchText(category.displayName).contains(normalizedQuery) ||
        normalizeSearchText(category.name.replace('_', ' ')).contains(normalizedQuery)
}

private fun matchesPeriodGroup(element: Element, normalizedQuery: String): Boolean {
    val queryNumber = parseWholeSearchNumber(normalizedQuery)
    if (queryNumber != null) {
        return queryNumber == element.period || queryNumber == element.group
    }
    val compactQuery = normalizedQuery.replace(" ", "")
    val values = buildList {
        add("${element.period}周期")
        add("第${element.period}周期")
        element.group?.let { group ->
            add("${group}族")
            add("第${group}族")
        }
    }
    return values.any { normalizeSearchText(it).replace(" ", "").contains(compactQuery) }
}

private fun matchesDensity(
    element: Element,
    normalizedQuery: String,
    extended: ElementExtendedProperties?,
): Boolean {
    val queryNumber = parseSearchNumber(normalizedQuery)
    if (queryNumber == null) {
        return normalizeSearchText(element.density).contains(normalizedQuery) ||
            normalizeSearchText(extended?.liquidDensity.orEmpty()).contains(normalizedQuery)
    }
    return numbersIn(element.density).any { numberMatchesQuery(it, queryNumber) } ||
        numbersIn(extended?.liquidDensity.orEmpty())
            .any { numberMatchesQuery(it, queryNumber) }
}

private fun matchesElectronegativity(
    element: Element,
    normalizedQuery: String,
): Boolean {
    val queryNumber = parseSearchNumber(normalizedQuery)
    if (queryNumber == null) {
        return normalizeSearchText(element.electronegativity).contains(normalizedQuery)
    }
    return numbersIn(element.electronegativity)
        .any { numberMatchesQuery(it, queryNumber) }
}

private fun matchesRadius(radiusPm: Int?, normalizedQuery: String): Boolean {
    if (radiusPm == null) return false
    val queryNumber = parseWholeSearchNumber(normalizedQuery) ?: return false
    return radiusPm == queryNumber
}

private fun matchesElectrons(element: Element, normalizedQuery: String): Boolean {
    val compactQuery = normalizedQuery.replace(" ", "")
    val shellQueryParts = ELECTRON_SHELL_NUMBER.findAll(compactQuery)
        .mapNotNull { it.value.toIntOrNull() }
        .toList()
    if (
        shellQueryParts.size >= 2 &&
        compactQuery.all { character ->
            character.isDigit() || character == ',' || character == '.'
        }
    ) {
        val shells = element.electronShells.joinToString(",")
        val queryShells = shellQueryParts.joinToString(",")
        return shells == queryShells || shells.startsWith("$queryShells,")
    }
    val electronCount = parseWholeSearchNumber(normalizedQuery)
    if (electronCount != null) return electronCount == element.atomicNumber
    return normalizeSearchText(element.electronConfiguration)
        .replace(" ", "")
        .contains(compactQuery)
}

private fun matchesDiscoveryYear(element: Element, normalizedQuery: String): Boolean {
    val year = parseWholeSearchNumber(normalizedQuery)
    if (year == null) {
        return normalizeSearchText(element.discoveryYear).contains(normalizedQuery)
    }
    return numbersIn(element.discoveryYear)
        .any { number -> number % 1.0 == 0.0 && number.toInt() == year }
}

private data class SearchNumber(
    val value: Double,
    val text: String,
    val decimalPlaces: Int,
    val hasDecimalPoint: Boolean,
)

private fun parseSearchNumber(raw: String): SearchNumber? {
    val token = normalizeSearchText(raw)
        .replace('，', '.')
        .replace(',', '.')
        .replace('。', '.')
        .replace('−', '-')
        .replace(" ", "")
    if (!NUMBER_PATTERN.matches(token)) return null
    val value = token.toDoubleOrNull()?.takeIf(Double::isFinite) ?: return null
    val mantissa = token.substringBefore('e').substringBefore('E')
    val decimalIndex = mantissa.indexOf('.')
    return SearchNumber(
        value = value,
        text = token,
        decimalPlaces = if (decimalIndex >= 0) {
            mantissa.substring(decimalIndex + 1).count(Char::isDigit)
        } else {
            0
        },
        hasDecimalPoint = decimalIndex >= 0,
    )
}

private fun parseWholeSearchNumber(raw: String): Int? {
    val number = parseSearchNumber(raw) ?: return null
    if (number.value % 1.0 != 0.0 || abs(number.value) > Int.MAX_VALUE) return null
    return number.value.toInt()
}

private fun numberMatchesQuery(value: Double, query: SearchNumber): Boolean {
    val tolerance = if (query.decimalPlaces == 0) {
        0.5
    } else {
        0.5 / Math.pow(10.0, query.decimalPlaces.toDouble()) + 1e-9
    }
    if (abs(value - query.value) <= tolerance) return true
    return query.hasDecimalPoint &&
        plainNumber(value).startsWith(query.text)
}

private fun numbersIn(raw: String): List<Double> =
    NUMBER_PATTERN.findAll(raw)
        .mapNotNull { it.value.toDoubleOrNull()?.takeIf(Double::isFinite) }
        .toList()

private fun plainNumber(value: Double): String =
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

private fun normalizeSearchText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFKC)
        .trim()
        .lowercase(Locale.ROOT)
        .replace(WHITESPACE, " ")

private val NUMBER_PATTERN =
    Regex("""[-+]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][-+]?\d+)?""")
private val ELECTRON_SHELL_NUMBER = Regex("""\d+""")
private val WHITESPACE = Regex("""\s+""")

private enum class TablePicker {
    NONE,
    CATEGORY,
    SORT,
    METRIC,
    FORM,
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
private fun EmptyState(
    query: String,
    searchField: PeriodicTableSearchField,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.heightIn(min = 180.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "0 个结果",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("没有匹配元素", style = MaterialTheme.typography.titleMedium)
            Text(
                if (query.isBlank()) {
                    "请选择其他分类"
                } else {
                    "${searchField.displayName}：请尝试更短的关键词或切换搜索字段"
                },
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
    val accent = if (element.category == ElementCategory.UNKNOWN) {
        MaterialTheme.colorScheme.outline
    } else {
        element.category.color
    }
    Column(
        modifier = modifier
            .pressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                onClick(element)
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ListSymbolBadge(
                symbol = element.symbol,
                color = accent,
                darkSurface = darkSurface,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (rank != null) {
                        "#$rank · ${element.atomicNumber} ${element.nameZh}"
                    } else {
                        "${element.atomicNumber} · ${element.nameZh}"
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onFavorite,
                modifier = Modifier.size(40.dp),
            ) {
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
        HorizontalDivider(
            thickness = 1.dp,
            color = accent.copy(alpha = 0.52f),
        )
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


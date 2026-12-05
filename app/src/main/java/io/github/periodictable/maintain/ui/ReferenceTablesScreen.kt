package io.github.periodictable.maintain.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * A small, storage-neutral data model for injected reference tables.
 * The app can map assets, a database query, or a network response into this
 * shape without changing the browser UI.
 */
data class ReferenceCatalog(
    val categories: List<ReferenceCategory>,
    val tables: List<ReferenceTable>,
    val lastUpdatedLabel: String = "示例目录 · 数据可注入",
    val solubilityMatrix: SolubilityUiMatrix? = null,
)

data class ReferenceCategory(
    val id: String,
    val title: String,
    val description: String,
    val accent: Color,
)

data class ReferenceTable(
    val id: String,
    val categoryId: String,
    val title: String,
    val description: String,
    val columns: List<ReferenceColumn>,
    val rows: List<ReferenceRow>,
    val tags: List<String> = emptyList(),
    val sourceLabel: String = "",
) {
    val searchableText: String
        get() = buildString {
            append(title)
            append(' ')
            append(description)
            tags.forEach { append(' ').append(it) }
            rows.forEach { row ->
                append(' ').append(row.header)
                row.cells.forEach { append(' ').append(it) }
                if (row.detail.isNotBlank()) append(' ').append(row.detail)
            }
        }
}

data class ReferenceColumn(
    val key: String,
    val title: String,
    val width: Float = 1.2f,
    val numeric: Boolean = false,
)

data class ReferenceRow(
    val id: String,
    val header: String,
    val cells: List<String>,
    val detail: String = "",
)

/**
 * Maps a compact row payload onto the visible columns. Some generated tables store the
 * label in [ReferenceRow.header] and only the remaining values in [ReferenceRow.cells];
 * padding the row first prevents every value from appearing under the wrong heading.
 */
internal fun referenceDisplayCells(
    columns: List<ReferenceColumn>,
    row: ReferenceRow,
): List<String> {
    if (columns.isEmpty()) return emptyList()
    return when {
        row.cells.size == columns.size -> row.cells
        row.cells.size == columns.size - 1 && row.header.isNotBlank() ->
            listOf(row.header) + row.cells
        else -> row.cells
    }
}

data class SolubilityUiMatrix(
    val cations: List<String>,
    val anions: List<String>,
    val marks: Map<Pair<String, String>, String>,
    val notes: Map<Pair<String, String>, String> = emptyMap(),
)

enum class ReferenceSort(
    val displayName: String,
) {
    DEFAULT("目录顺序"),
    TITLE("名称 A–Z"),
    CATEGORY("按分类"),
    ROWS_DESC("行数由多到少"),
}

/**
 * Interactive browser for reference-table tools. This component only consumes
 * [catalog]; assets, databases, and refresh work belong to the host.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReferenceTablesScreen(
    catalog: ReferenceCatalog,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
    initialCategoryId: String? = null,
    initialSort: ReferenceSort = ReferenceSort.DEFAULT,
    onBack: () -> Unit = {},
    onTableLaunch: (ReferenceTable) -> Unit = {},
) {
    val categoriesById = remember(catalog.categories) {
        catalog.categories.associateBy { it.id }
    }
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var selectedCategoryId by rememberSaveable {
        mutableStateOf(initialCategoryId)
    }
    var sort by rememberSaveable { mutableStateOf(initialSort) }
    var tableLaunchMode by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(true) }
    var expandedTableId by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val normalizedQuery = query.trim().lowercase()

    val filtered = remember(
        catalog.tables,
        selectedCategoryId,
        normalizedQuery,
        sort,
    ) {
        catalog.tables
            .asSequence()
            .filter { table ->
                selectedCategoryId == null || table.categoryId == selectedCategoryId
            }
            .filter { table ->
                normalizedQuery.isEmpty() ||
                    table.searchableText.lowercase().contains(normalizedQuery)
            }
            .let { sequence ->
                when (sort) {
                    ReferenceSort.DEFAULT -> sequence
                    ReferenceSort.TITLE -> sequence.sortedBy { it.title.lowercase() }
                    ReferenceSort.CATEGORY -> sequence.sortedWith(
                        compareBy(
                            { table ->
                                catalog.categories.indexOfFirst {
                                    it.id == table.categoryId
                                }.takeIf { it >= 0 } ?: Int.MAX_VALUE
                            },
                            { it.title.lowercase() },
                        ),
                    )
                    ReferenceSort.ROWS_DESC -> sequence.sortedByDescending { it.rows.size }
                }
            }
            .toList()
    }
    val activeFilters = query.isNotBlank() || selectedCategoryId != null
    val categoryColors = remember(catalog.categories) {
        catalog.categories.associate { it.id to it.accent }
    }
    fun clearFilters() {
        query = ""
        selectedCategoryId = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.TableChart,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = "化学参考工具",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = catalog.lastUpdatedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                "${filtered.size}/${catalog.tables.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "工具",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回元素周期表",
                        )
                    }
                }
                ReferenceSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    onSearch = { focusManager.clearFocus() },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReferenceActionButton(
                        selected = showFilters,
                        onClick = { showFilters = !showFilters },
                        label = if (showFilters) "收起分类" else "分类筛选",
                        icon = {
                            Icon(
                                if (activeFilters) {
                                    Icons.Default.FilterAlt
                                } else {
                                    Icons.Default.FilterAltOff
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                    ReferenceSortMenu(
                        sort = sort,
                        onSortChange = { sort = it },
                    )
                    Spacer(Modifier.weight(1f))
                    ReferenceActionButton(
                        selected = !tableLaunchMode,
                        onClick = { tableLaunchMode = !tableLaunchMode },
                        label = if (tableLaunchMode) "工具卡" else "横向表",
                        icon = {
                        Icon(
                            Icons.Default.TableChart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        },
                    )
                }
                AnimatedVisibility(visible = showFilters) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ReferenceCategoryChip(
                            label = "全部",
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                        )
                        catalog.categories.forEach { category ->
                            ReferenceCategoryChip(
                                label = category.title,
                                selected = selectedCategoryId == category.id,
                                accent = category.accent,
                                onClick = {
                                    selectedCategoryId = if (
                                        selectedCategoryId == category.id
                                    ) {
                                        null
                                    } else {
                                        category.id
                                    }
                                },
                            )
                        }
                        if (activeFilters) {
                            ReferenceClearAction(onClick = ::clearFilters)
                        }
                    }
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
            )
        }

        if (filtered.isEmpty()) {
            ReferenceEmptyState(
                hasCatalog = catalog.tables.isNotEmpty(),
                hasFilters = activeFilters,
                onClearFilters = ::clearFilters,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "catalog-summary") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            if (activeFilters) "筛选结果" else "全部工具",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "${filtered.sumOf { it.rows.size }} 行参考数据",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(
                    items = filtered,
                    key = { it.id },
                ) { table ->
                    val category = categoriesById[table.categoryId]
                    val accent = categoryColors[table.categoryId]
                        ?: MaterialTheme.colorScheme.tertiary
                    val expanded = expandedTableId == table.id
                    ReferenceToolCard(
                        table = table,
                        category = category,
                        accent = accent,
                        expanded = expanded,
                        compactTable = tableLaunchMode,
                        solubilityMatrix = if (table.id == "solubility-matrix") {
                            catalog.solubilityMatrix
                        } else {
                            null
                        },
                        onToggleExpanded = {
                            expandedTableId = if (expanded) null else table.id
                        },
                        onLaunch = {
                            expandedTableId = table.id
                            tableLaunchMode = true
                            onTableLaunch(table)
                        },
                    )
                }
                item(key = "reference-footnote") {
                    Text(
                        text = "表头指示单位；数值列采用等宽对齐。横向表可滑动查看后续列。",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReferenceSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
                shape,
            )
            .semantics {
                contentDescription = "搜索分类、表名、列或内容"
            },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                ) {
                    if (query.isEmpty()) {
                        Text(
                            "搜索分类、表名、列或内容 · 例：离子 / 溶度积 / pKa",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotBlank()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Default.Clear,
                            contentDescription = "清除参考工具搜索",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun ReferenceActionButton(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            )
            .border(
                1.dp,
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.46f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f)
                },
                RoundedCornerShape(4.dp),
            )
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        icon()
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ReferenceCategoryChip(
    label: String,
    selected: Boolean,
    accent: Color? = null,
    onClick: () -> Unit,
) {
    val markerColor = accent ?: MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f)
                },
            )
            .border(
                1.dp,
                if (selected) {
                    markerColor.copy(alpha = 0.64f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)
                },
                RoundedCornerShape(4.dp),
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(markerColor, CircleShape),
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ReferenceClearAction(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.height(32.dp),
        contentPadding = PaddingValues(horizontal = 6.dp),
    ) {
        Text(
            "清除全部",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReferenceSortMenu(
    sort: ReferenceSort,
    onSortChange: (ReferenceSort) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
                    RoundedCornerShape(4.dp),
                )
                .clickable(role = Role.Button) { expanded = true }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Sort,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                sort.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Icon(
                Icons.Default.ArrowDownward,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            ReferenceSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option.displayName,
                            fontWeight = if (sort == option) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                        )
                    },
                    leadingIcon = if (sort == option) {
                        {
                            Text(
                                "✓",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        onSortChange(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ReferenceToolCard(
    table: ReferenceTable,
    category: ReferenceCategory?,
    accent: Color,
    expanded: Boolean,
    compactTable: Boolean,
    solubilityMatrix: SolubilityUiMatrix? = null,
    onToggleExpanded: () -> Unit,
    onLaunch: () -> Unit,
) {
    val previewRows = if (compactTable) table.rows.take(4) else table.rows.take(3)
    val panelShape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(panelShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.88f),
                panelShape,
            )
            .drawBehind {
                drawRect(
                    color = accent.copy(alpha = 0.88f),
                    topLeft = Offset.Zero,
                    size = size.copy(width = 2.dp.toPx()),
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 13.dp, end = 5.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(
                imageVector = Icons.Default.TableChart,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = accent,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    table.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${category?.title ?: "未分类"} · ${table.rows.size} 行 · " +
                        "${table.columns.size} 列",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onToggleExpanded,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = if (expanded) {
                        Icons.Default.ExpandLess
                    } else {
                        Icons.Default.ExpandMore
                    },
                    contentDescription = if (expanded) "收起${table.title}" else "展开${table.title}",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
        )
        Column(
            modifier = Modifier.padding(start = 13.dp, end = 11.dp, top = 9.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (table.description.isNotBlank()) {
                Text(
                    table.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (table.tags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    table.tags.take(if (expanded) Int.MAX_VALUE else 4).forEach { tag ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .background(
                                        accent.copy(alpha = 0.68f),
                                        CircleShape,
                                    ),
                            )
                            Text(
                                tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            ReferenceSpecializedView(
                table = table,
                accent = accent,
                previewRows = previewRows,
                compact = true,
                compactColoredRows = true,
            )
            if (expanded) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
                )
                Text(
                    if (referenceHasSpecialView(table.id)) "交互视图" else "完整数据表",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (table.id == "solubility-matrix" && solubilityMatrix != null) {
                    SolubilityMatrixView(solubilityMatrix)
                } else {
                    ReferenceSpecializedView(
                        table = table,
                        accent = accent,
                        compactColoredRows = true,
                    )
                }
                if (table.sourceLabel.isNotBlank()) {
                    Text(
                        "来源：${table.sourceLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 1.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onToggleExpanded,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                ) {
                    Text(
                        if (expanded) "收起详情" else "查看详情",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onLaunch,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                ) {
                    Text(
                        if (expanded) "显示全部行" else "打开工具",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

internal data class ElectronShellRowData(
    val elementLabel: String,
    val atomicNumber: Int?,
    val shells: List<Int>,
    val orbitalConfiguration: String,
    val block: String,
)

internal data class SpectrumRowData(
    val elementLabel: String,
    val wavelengthsNm: List<Double>,
    val source: String,
)

internal data class IndicatorRowData(
    val name: String,
    val phMin: Double,
    val phMax: Double,
    val acidColor: String,
    val baseColor: String,
    val note: String,
)

internal data class PotentialRowData(
    val rank: String,
    val halfReaction: String,
    val potentialV: Double,
    val note: String,
)

private val referenceNumberPattern = Regex(
    """[-+]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][-+]?\d+)?""",
)

private val referencePositiveIntegerPattern = Regex("""\d+""")

internal fun parseReferenceNumber(text: String): Double? =
    referenceNumberPattern.find(text)?.value?.toDoubleOrNull()

internal fun parseElectronShellReferenceRow(
    columns: List<ReferenceColumn>,
    row: ReferenceRow,
): ElectronShellRowData {
    val cells = referenceDisplayCells(columns, row)
    val elementLabel = cells.getOrNull(0).orEmpty().ifBlank { row.header }
    val atomicNumber = referencePositiveIntegerPattern.find(elementLabel)?.value?.toIntOrNull()
    val shells = referencePositiveIntegerPattern
        .findAll(cells.getOrNull(1).orEmpty())
        .mapNotNull { it.value.toIntOrNull() }
        .toList()
    return ElectronShellRowData(
        elementLabel = elementLabel,
        atomicNumber = atomicNumber,
        shells = shells,
        orbitalConfiguration = cells.getOrNull(2).orEmpty(),
        block = cells.getOrNull(3).orEmpty(),
    )
}

internal fun parseSpectrumReferenceRow(
    columns: List<ReferenceColumn>,
    row: ReferenceRow,
): SpectrumRowData {
    val cells = referenceDisplayCells(columns, row)
    return SpectrumRowData(
        elementLabel = cells.getOrNull(0).orEmpty().ifBlank { row.header },
        wavelengthsNm = referenceNumberPattern
            .findAll(cells.getOrNull(1).orEmpty())
            .mapNotNull { it.value.toDoubleOrNull() }
            .filter { it > 0.0 }
            .toList(),
        source = cells.getOrNull(2).orEmpty(),
    )
}

internal fun parseIndicatorReferenceRow(
    columns: List<ReferenceColumn>,
    row: ReferenceRow,
): IndicatorRowData {
    val cells = referenceDisplayCells(columns, row)
    val rangeNumbers = referenceNumberPattern
        .findAll(cells.getOrNull(1).orEmpty())
        .mapNotNull { it.value.toDoubleOrNull() }
        .toList()
    return IndicatorRowData(
        name = cells.getOrNull(0).orEmpty().ifBlank { row.header },
        phMin = rangeNumbers.getOrNull(0) ?: 0.0,
        phMax = rangeNumbers.getOrNull(1) ?: 14.0,
        acidColor = cells.getOrNull(2).orEmpty(),
        baseColor = cells.getOrNull(3).orEmpty(),
        note = row.detail,
    )
}

internal fun parsePotentialReferenceRow(
    columns: List<ReferenceColumn>,
    row: ReferenceRow,
): PotentialRowData? {
    val cells = referenceDisplayCells(columns, row)
    val potentialIndex = columns.indexOfFirst { it.key == "potential" }
        .takeIf { it >= 0 }
        ?: cells.lastIndex
    val potential = cells.getOrNull(potentialIndex)
        ?.let(::parseReferenceNumber)
        ?: return null
    val reactionIndex = columns.indexOfFirst {
        it.key == "half" || it.key == "reaction"
    }.takeIf { it >= 0 }
        ?: (potentialIndex - 1).coerceAtLeast(0)
    val rankIndex = columns.indexOfFirst { it.key == "rank" }
    return PotentialRowData(
        rank = rankIndex.takeIf { it >= 0 }
            ?.let(cells::getOrNull)
            .orEmpty(),
        halfReaction = cells.getOrNull(reactionIndex).orEmpty(),
        potentialV = potential,
        note = row.detail,
    )
}

private fun referenceHasSpecialView(tableId: String): Boolean = tableId in setOf(
    "electron-configuration",
    "emission-spectrum",
    "indicators",
    "electrode-potential",
    "activity-series",
    "electronegativity",
    "density-overview",
    "ionization",
    "neutron-cross-section",
)

@Composable
private fun ReferenceRowSelector(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                },
            )
            .border(
                1.dp,
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.46f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)
                },
                RoundedCornerShape(4.dp),
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
    )
}

@Composable
private fun ReferenceSpecializedView(
    table: ReferenceTable,
    accent: Color,
    previewRows: List<ReferenceRow>? = null,
    compact: Boolean = false,
    compactColoredRows: Boolean = false,
) {
    val rows = previewRows ?: table.rows
    when (table.id) {
        "electron-configuration" -> ElectronConfigurationView(
            table = table,
            accent = accent,
            compact = compact,
        )
        "emission-spectrum" -> EmissionSpectrumView(
            table = table,
            accent = accent,
            compact = compact,
        )
        "indicators" -> IndicatorSeriesView(
            table = table,
            accent = accent,
            compact = compact,
        )
        "electrode-potential",
        "activity-series",
        -> PotentialSeriesView(
            table = table,
            accent = accent,
            compact = compact,
        )
        "electronegativity",
        "density-overview",
        "ionization",
        "neutron-cross-section",
        -> MetricRankingView(
            table = table,
            accent = accent,
            compact = compact,
        )
        else -> if (compact) {
            ReferencePreviewTable(
                table = table,
                accent = accent,
                rows = rows,
                compactColoredRows = compactColoredRows,
            )
        } else {
            ReferenceFullTable(table = table, accent = accent)
        }
    }
}

@Composable
private fun ReferencePreviewTable(
    table: ReferenceTable,
    accent: Color,
    rows: List<ReferenceRow>,
    compactColoredRows: Boolean = false,
) {
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.46f),
                RoundedCornerShape(3.dp),
            ),
    ) {
        ReferenceTableHeader(
            columns = table.columns,
            accent = accent,
            compactColoredRows = compactColoredRows,
        )
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.66f),
                )
            }
            ReferenceTableRow(
                columns = table.columns,
                row = row,
                accent = accent,
            )
        }
        if (rows.isEmpty()) {
            Text(
                "此工具表暂无示例行",
                modifier = Modifier.padding(9.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val shellLayerLabels = listOf("K", "L", "M", "N", "O", "P", "Q")
private val shellLayerCapacities = listOf(2, 8, 18, 32, 32, 18, 8)
private val shellLayerColors = listOf(
    Color(0xFF46B7A5),
    Color(0xFF3B9FD8),
    Color(0xFF6A78D1),
    Color(0xFF9A68C7),
    Color(0xFFCA6D9D),
    Color(0xFFE3786D),
    Color(0xFFD9A441),
)
private val spectrumSelectorAccent = Color(0xFFF0A45E)

@Composable
private fun ElectronConfigurationView(
    table: ReferenceTable,
    accent: Color,
    compact: Boolean,
) {
    val rows = remember(table.rows, table.columns) {
        table.rows
            .map { row -> parseElectronShellReferenceRow(table.columns, row) }
            .filter { it.shells.isNotEmpty() }
    }
    if (rows.isEmpty()) {
        ReferencePreviewTable(table, accent, table.rows.take(3))
        return
    }
    val selectableRows = if (compact) rows.take(10) else rows
    var selectedIndex by rememberSaveable(table.id, compact) { mutableIntStateOf(0) }
    val safeIndex = selectedIndex.coerceIn(0, selectableRows.lastIndex)
    val selected = selectableRows[safeIndex]
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.50f),
                RoundedCornerShape(7.dp),
            )
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = accent.copy(alpha = 0.17f),
            ) {
                Text(
                    shortElementLabel(selected.elementLabel),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    selected.elementLabel,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${selected.shells.sum()} 个电子 · ${selected.shells.size} 个电子层",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected.block.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = shellLayerColors[selected.block.first().code % shellLayerColors.size]
                        .copy(alpha = 0.16f),
                ) {
                    Text(
                        selected.block,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        ElectronShellBars(
            shells = selected.shells,
            accent = accent,
            compact = compact,
        )
        if (selected.orbitalConfiguration.isNotBlank()) {
            Text(
                "轨道组态  ${selected.orbitalConfiguration}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            itemsIndexed(
                items = selectableRows,
                key = { _, row -> row.elementLabel },
            ) { index, row ->
                ReferenceRowSelector(
                    label = shortElementLabel(row.elementLabel),
                    selected = index == safeIndex,
                    onClick = { selectedIndex = index },
                )
            }
        }
        if (!compact) {
            Text(
                "已收录 ${rows.size} 种元素；K–Q 柱状图仅展示壳层计数，轨道组态按能级顺序列出。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ElectronShellBars(
    shells: List<Int>,
    accent: Color,
    compact: Boolean,
) {
    val trackHeight = if (compact) 42.dp else 76.dp
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        shellLayerLabels.forEachIndexed { index, layer ->
            val count = shells.getOrNull(index)
            val capacity = shellLayerCapacities[index]
            val fraction = if (count == null) {
                0f
            } else {
                (count.toFloat() / capacity).coerceIn(0.08f, 1f)
            }
            val tint = shellLayerColors[index]
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = if (count == null) {
                            "$layer 层无电子"
                        } else {
                            "$layer 层 $count 个电子，相对容量 $capacity"
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    count?.toString() ?: "·",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (count != null) FontWeight.Bold else FontWeight.Normal,
                    color = if (count != null) tint else MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(trackHeight)
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.64f),
                            RoundedCornerShape(4.dp),
                        ),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (count != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((trackHeight * fraction).coerceAtLeast(3.dp))
                                .background(tint.copy(alpha = 0.82f), RoundedCornerShape(4.dp)),
                        )
                    }
                }
                Text(
                    layer,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (count != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (count != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
                    },
                )
            }
        }
    }
}

private fun shortElementLabel(elementLabel: String): String {
    val numbered = Regex("""^\s*\d+\s+(\S+)""").find(elementLabel)
    if (numbered != null) return numbered.groupValues[1]
    return elementLabel.substringBefore(" · ").substringBefore(" ").ifBlank { elementLabel }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmissionSpectrumView(
    table: ReferenceTable,
    accent: Color,
    compact: Boolean,
) {
    val rows = remember(table.rows, table.columns) {
        table.rows
            .map { row -> parseSpectrumReferenceRow(table.columns, row) }
            .filter { it.wavelengthsNm.isNotEmpty() }
    }
    if (rows.isEmpty()) {
        ReferencePreviewTable(table, accent, table.rows.take(3))
        return
    }
    val selectableRows = if (compact) rows.take(10) else rows
    var selectedIndex by rememberSaveable(table.id, compact) { mutableIntStateOf(0) }
    val safeIndex = selectedIndex.coerceIn(0, selectableRows.lastIndex)
    val selected = selectableRows[safeIndex]
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0D1118), RoundedCornerShape(8.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = spectrumSelectorAccent.copy(alpha = 0.18f),
                border = androidx.compose.foundation.BorderStroke(
                    0.7.dp,
                    spectrumSelectorAccent.copy(alpha = 0.54f),
                ),
            ) {
                Text(
                    shortElementLabel(selected.elementLabel),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = spectrumSelectorAccent,
                )
            }
            Text(
                selected.elementLabel,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${selected.wavelengthsNm.size} 条谱线",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.58f),
            )
        }
        EmissionSpectrum(linesNm = selected.wavelengthsNm)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            selected.wavelengthsNm.forEach { wavelength ->
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = spectrumColorForReference(wavelength).copy(alpha = 0.18f),
                    border = androidx.compose.foundation.BorderStroke(
                        0.7.dp,
                        spectrumColorForReference(wavelength).copy(alpha = 0.52f),
                    ),
                ) {
                    Text(
                        "%.1f nm".format(java.util.Locale.ROOT, wavelength),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.86f),
                    )
                }
            }
        }
        if (selected.source.isNotBlank()) {
            Text(
                "谱线来源：${selected.source}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.56f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            itemsIndexed(
                items = selectableRows,
                key = { _, row -> row.elementLabel },
            ) { index, row ->
                ReferenceRowSelector(
                    label = shortElementLabel(row.elementLabel),
                    selected = index == safeIndex,
                    onClick = { selectedIndex = index },
                )
            }
        }
    }
}

private fun spectrumColorForReference(wavelength: Double): Color = when {
    wavelength < 430.0 -> Color(0xFF9B7BFF)
    wavelength < 485.0 -> Color(0xFF5E8DFF)
    wavelength < 540.0 -> Color(0xFF47D5B3)
    wavelength < 580.0 -> Color(0xFFE5EE70)
    wavelength < 610.0 -> Color(0xFFFFB34E)
    wavelength < 675.0 -> Color(0xFFFF6A5C)
    else -> Color(0xFFE94B67)
}

@Composable
private fun IndicatorSeriesView(
    table: ReferenceTable,
    accent: Color,
    compact: Boolean,
) {
    val rows = remember(table.rows, table.columns) {
        table.rows.map { row -> parseIndicatorReferenceRow(table.columns, row) }
    }
    val visibleRows = if (compact) rows.take(4) else rows
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.44f),
                RoundedCornerShape(4.dp),
            )
            .padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        visibleRows.forEach { indicator ->
            IndicatorCard(indicator = indicator, accent = accent)
        }
        if (!compact) {
            Text(
                "pH 色带用于定位变色区间；颜色块是名称示意，精确色度受浓度与观察条件影响。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun IndicatorCard(
    indicator: IndicatorRowData,
    accent: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.34f),
                RoundedCornerShape(3.dp),
            )
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                indicator.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = accent.copy(alpha = 0.15f),
            ) {
                Text(
                    "pH %.1f–%.1f".format(
                        java.util.Locale.ROOT,
                        indicator.phMin,
                        indicator.phMax,
                    ),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
        }
        IndicatorPhScale(
            phMin = indicator.phMin,
            phMax = indicator.phMax,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IndicatorColorSample(
                label = "酸式",
                colorText = indicator.acidColor,
                modifier = Modifier.weight(1f),
            )
            IndicatorColorSample(
                label = "碱式",
                colorText = indicator.baseColor,
                modifier = Modifier.weight(1f),
            )
        }
        if (indicator.note.isNotBlank()) {
            Text(
                translateChemistryNote(indicator.note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IndicatorPhScale(phMin: Double, phMax: Double) {
    val start = floor(phMin).toInt().coerceIn(0, 14)
    val end = ceil(phMax).toInt().coerceIn(start, 14)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(13.dp)
                .semantics {
                    contentDescription = "pH 变色区间 %.1f 至 %.1f".format(
                        java.util.Locale.ROOT,
                        phMin,
                        phMax,
                    )
                },
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            repeat(15) { index ->
                val selected = index in start..end
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (selected) 13.dp else 7.dp)
                        .background(
                            phBandColor(index).copy(alpha = if (selected) 0.95f else 0.24f),
                            RoundedCornerShape(2.dp),
                        )
                        .align(Alignment.CenterVertically),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("0", "7", "14").forEachIndexed { index, label ->
                Text(
                    label,
                    modifier = when (index) {
                        0 -> Modifier.weight(1f)
                        1 -> Modifier.weight(1f)
                        else -> Modifier.weight(1f)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = when (index) {
                        0 -> TextAlign.Start
                        1 -> TextAlign.Center
                        else -> TextAlign.End
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

private fun phBandColor(index: Int): Color = when (index) {
    0, 1 -> Color(0xFFD73A49)
    2, 3 -> Color(0xFFE66B37)
    4 -> Color(0xFFE8B843)
    5, 6 -> Color(0xFFA9C84D)
    7 -> Color(0xFF4EAF74)
    8, 9 -> Color(0xFF36A7A8)
    10, 11 -> Color(0xFF3D86C6)
    12, 13 -> Color(0xFF5E68BA)
    else -> Color(0xFF8060A8)
}

@Composable
private fun IndicatorColorSample(
    label: String,
    colorText: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            indicatorColors(colorText).take(2).forEach { color ->
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .background(color, RoundedCornerShape(3.dp)),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                colorText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun indicatorColors(text: String): List<Color> {
    val colors = buildList {
        if (text.contains("无色")) add(Color(0xFFDFE6EC))
        if (text.contains("粉")) add(Color(0xFFE97AA8))
        if (text.contains("红")) add(Color(0xFFD83A47))
        if (text.contains("橙")) add(Color(0xFFE98A30))
        if (text.contains("黄")) add(Color(0xFFE3C94A))
        if (text.contains("绿")) add(Color(0xFF52A66B))
        if (text.contains("蓝")) add(Color(0xFF397FC2))
        if (text.contains("紫")) add(Color(0xFF7650A8))
        if (text.contains("棕")) add(Color(0xFF8B6246))
    }.distinct()
    return colors.ifEmpty { listOf(Color(0xFF7B8794)) }
}

@Composable
private fun PotentialSeriesView(
    table: ReferenceTable,
    accent: Color,
    compact: Boolean,
) {
    val rows = remember(table.rows, table.columns) {
        table.rows.mapNotNull { row -> parsePotentialReferenceRow(table.columns, row) }
    }
    var visibleCount by rememberSaveable(table.id, compact) {
        mutableIntStateOf(if (compact) 5 else 16)
    }
    val visibleRows = if (compact) rows.take(5) else rows.take(visibleCount)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.44f),
                RoundedCornerShape(4.dp),
            )
            .padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "还原电位标尺",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "−3 V",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 5.dp)
                    .width(34.dp)
                    .height(4.dp)
                    .background(
                        Color(0xFFCC5C58).copy(alpha = 0.32f),
                        RoundedCornerShape(2.dp),
                    ),
            )
            Text(
                "+3 V",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        visibleRows.forEach { row ->
            PotentialRow(row = row, accent = accent)
        }
        if (!compact && visibleRows.size < rows.size) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "已显示 ${visibleRows.size}/${rows.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { visibleCount = (visibleCount + 16).coerceAtMost(rows.size) }) {
                    Text("显示更多")
                }
            }
        }
    }
}

@Composable
private fun PotentialRow(
    row: PotentialRowData,
    accent: Color,
) {
    val tint = if (row.potentialV >= 0.0) accent else Color(0xFFCC5C58)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.44f),
                RoundedCornerShape(5.dp),
            )
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (row.rank.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = tint.copy(alpha = 0.15f),
                ) {
                    Text(
                        row.rank,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                translateChemistryText(row.halfReaction),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                shape = RoundedCornerShape(3.dp),
                color = tint.copy(alpha = 0.16f),
            ) {
                Text(
                    "%.4f V".format(java.util.Locale.ROOT, row.potentialV),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = tint,
                )
            }
        }
        PotentialAxis(valueV = row.potentialV, tint = tint)
        if (row.note.isNotBlank()) {
            Text(
                translateChemistryNote(row.note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PotentialAxis(valueV: Double, tint: Color) {
    val normalized = ((valueV + 3.0) / 6.0).coerceIn(0.0, 1.0).toFloat()
    val zeroLineColor = MaterialTheme.colorScheme.outline
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .semantics {
                contentDescription = "标准还原电位 %.4f 伏".format(
                    java.util.Locale.ROOT,
                    valueV,
                )
            },
    ) {
        val y = size.height / 2f
        val horizontalPadding = 4.dp.toPx()
        val start = horizontalPadding
        val center = size.width / 2f
        val end = size.width - horizontalPadding
        drawLine(
            color = Color(0xFFCC5C58).copy(alpha = 0.26f),
            start = Offset(start, y),
            end = Offset(center, y),
            strokeWidth = 5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFF3DA58F).copy(alpha = 0.26f),
            start = Offset(center, y),
            end = Offset(end, y),
            strokeWidth = 5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = zeroLineColor.copy(alpha = 0.48f),
            start = Offset(center, 1.dp.toPx()),
            end = Offset(center, size.height - 1.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
        val pointX = start + (end - start) * normalized
        drawCircle(
            color = tint.copy(alpha = 0.18f),
            radius = 6.dp.toPx(),
            center = Offset(pointX, y),
        )
        drawCircle(
            color = tint,
            radius = 3.4.dp.toPx(),
            center = Offset(pointX, y),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.82f),
            radius = 1.2.dp.toPx(),
            center = Offset(pointX, y),
        )
    }
}

@Composable
private fun MetricRankingView(
    table: ReferenceTable,
    accent: Color,
    compact: Boolean,
) {
    val metricColumnIndex = table.columns.indexOfFirst { it.numeric }.takeIf { it >= 0 }
        ?: return
    val parsed = remember(table.rows, table.columns, metricColumnIndex) {
        table.rows.mapNotNull { row ->
            val cells = referenceDisplayCells(table.columns, row)
            val value = cells.getOrNull(metricColumnIndex)?.let(::parseReferenceNumber)
                ?: return@mapNotNull null
            MetricRankRow(
                label = cells.getOrNull(0).orEmpty().ifBlank { row.header },
                value = value,
                valueText = cells.getOrNull(metricColumnIndex).orEmpty(),
                secondary = cells.filterIndexed { index, _ ->
                    index != 0 && index != metricColumnIndex
                }.joinToString(" · "),
            )
        }
    }
    var visibleCount by rememberSaveable(table.id, compact) {
        mutableIntStateOf(if (compact) 5 else 16)
    }
    val visibleRows = if (compact) parsed.take(5) else parsed.take(visibleCount)
    val maxValue = parsed.maxOfOrNull { abs(it.value) }?.takeIf { it > 0.0 } ?: 1.0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.44f),
                RoundedCornerShape(4.dp),
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        visibleRows.forEachIndexed { index, row ->
            val fraction = (abs(row.value) / maxValue)
                .toFloat()
                .coerceIn(0.025f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        row.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (row.secondary.isNotBlank()) {
                        Text(
                            row.secondary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        row.valueText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            RoundedCornerShape(3.dp),
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(5.dp)
                            .background(accent.copy(alpha = 0.76f), RoundedCornerShape(3.dp)),
                    )
                }
            }
        }
        if (!compact && visibleRows.size < parsed.size) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "已显示 ${visibleRows.size}/${parsed.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { visibleCount = (visibleCount + 24).coerceAtMost(parsed.size) }) {
                    Text("显示更多")
                }
            }
        }
    }
}

private data class MetricRankRow(
    val label: String,
    val value: Double,
    val valueText: String,
    val secondary: String,
)

internal fun sortReferenceRows(
    columns: List<ReferenceColumn>,
    rows: List<ReferenceRow>,
    columnIndex: Int,
    ascending: Boolean,
): List<ReferenceRow> {
    val column = columns.getOrNull(columnIndex) ?: return rows
    return rows.sortedWith { leftRow, rightRow ->
        val left = referenceDisplayCells(columns, leftRow).getOrNull(columnIndex).orEmpty()
        val right = referenceDisplayCells(columns, rightRow).getOrNull(columnIndex).orEmpty()
        val result = if (column.numeric) {
            val leftNumber = parseReferenceNumber(left)
            val rightNumber = parseReferenceNumber(right)
            when {
                leftNumber != null && rightNumber != null -> leftNumber.compareTo(rightNumber)
                leftNumber == null && rightNumber == null ->
                    left.compareTo(right, ignoreCase = true)
                leftNumber == null -> 1
                else -> -1
            }
        } else {
            left.compareTo(right, ignoreCase = true)
        }
        if (ascending) result else -result
    }
}

@Composable
private fun ReferenceFullTable(
    table: ReferenceTable,
    accent: Color,
) {
    val scroll = rememberScrollState()
    var sortColumnIndex by rememberSaveable(table.id) { mutableStateOf<Int?>(null) }
    var sortAscending by rememberSaveable(table.id) { mutableStateOf(true) }
    val displayedRows = remember(table.rows, sortColumnIndex, sortAscending) {
        sortColumnIndex?.let { index ->
            sortReferenceRows(
                columns = table.columns,
                rows = table.rows,
                columnIndex = index,
                ascending = sortAscending,
            )
        } ?: table.rows
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.38f),
                RoundedCornerShape(3.dp),
            ),
    ) {
        ReferenceTableHeader(
            columns = table.columns,
            accent = accent,
            headerHeight = 34.dp,
            sortColumnIndex = sortColumnIndex,
            sortAscending = sortAscending,
            compactColoredRows = true,
            onSortColumn = { index ->
                if (sortColumnIndex == index) {
                    sortAscending = !sortAscending
                } else {
                    sortColumnIndex = index
                    sortAscending = true
                }
            },
        )
        displayedRows.forEachIndexed { index, row ->
            if (index > 0) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.66f),
                )
            }
            ReferenceTableRow(table.columns, row, accent)
        }
    }
}

@Composable
private fun SolubilityMatrixView(matrix: SolubilityUiMatrix) {
    val horizontal = rememberScrollState()
    val vertical = rememberScrollState()
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.56f),
                RoundedCornerShape(7.dp),
            )
            .padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.horizontalScroll(horizontal),
        ) {
            MatrixCell(
                text = "阳离子 \\ 阴离子",
                width = 88.dp,
                background = MaterialTheme.colorScheme.surfaceContainerHighest,
                isHeader = true,
            )
            matrix.anions.forEach { anion ->
                MatrixCell(
                    text = anion,
                    width = 53.dp,
                    background = MaterialTheme.colorScheme.surfaceContainerHighest,
                    isHeader = true,
                )
            }
        }
        Column(
            modifier = Modifier
                .heightIn(max = 430.dp)
                .verticalScroll(vertical),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            matrix.cations.forEach { cation ->
                Row(
                    modifier = Modifier.horizontalScroll(horizontal),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    MatrixCell(
                        text = cation,
                        width = 88.dp,
                        background = MaterialTheme.colorScheme.surfaceContainerHighest,
                        isHeader = true,
                    )
                    matrix.anions.forEach { anion ->
                        val mark = matrix.marks[cation to anion].orEmpty()
                        val tint = when (mark) {
                            "P" -> Color(0xFF2E8B74)
                            "S" -> Color(0xFFD3922F)
                            "I" -> Color(0xFFC45D58)
                            else -> MaterialTheme.colorScheme.outline
                        }
                        MatrixCell(
                            text = mark.ifBlank { "—" },
                            width = 53.dp,
                            background = tint.copy(alpha = if (darkSurface) 0.28f else 0.14f),
                            textColor = tint,
                            description = matrix.notes[cation to anion].orEmpty(),
                        )
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MatrixLegendDot("P", "可溶", Color(0xFF2E8B74))
            MatrixLegendDot("S", "微溶", Color(0xFFD3922F))
            MatrixLegendDot("I", "难溶", Color(0xFFC45D58))
            MatrixLegendDot("—", "无可靠数据", MaterialTheme.colorScheme.outline)
        }
        Text(
            "横向滑动查看全部阴离子；颜色仅表示溶解性分类，具体条件以数据说明为准。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MatrixCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    background: Color,
    isHeader: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    description: String = "",
) {
    Box(
        modifier = Modifier
            .size(width = width, height = 30.dp)
            .background(background, RoundedCornerShape(3.dp))
            .then(
                if (description.isBlank()) {
                    Modifier
                } else {
                    Modifier.semantics { contentDescription = description }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MatrixLegendDot(label: String, text: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color, CircleShape),
        )
        Text("$label $text", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ReferenceTableHeader(
    columns: List<ReferenceColumn>,
    accent: Color,
    headerHeight: androidx.compose.ui.unit.Dp = 29.dp,
    sortColumnIndex: Int? = null,
    sortAscending: Boolean = true,
    onSortColumn: ((Int) -> Unit)? = null,
    compactColoredRows: Boolean = false,
) {
    Row(
        modifier = Modifier
            .height(headerHeight)
            .background(
                if (compactColoredRows) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.76f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
                },
            )
            .drawBehind {
                drawLine(
                    color = accent.copy(alpha = 0.72f),
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        columns.forEachIndexed { index, column ->
            Row(
                modifier = Modifier
                    .width(referenceColumnWidth(column))
                    .clickable(
                        enabled = onSortColumn != null,
                        onClick = { onSortColumn?.invoke(index) },
                    )
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    column.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = if (column.numeric) TextAlign.End else TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (sortColumnIndex == index) {
                    Icon(
                        imageVector = if (sortAscending) {
                            Icons.Default.ArrowUpward
                        } else {
                            Icons.Default.ArrowDownward
                        },
                        contentDescription = null,
                        modifier = Modifier.size(11.dp),
                        tint = accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReferenceTableRow(
    columns: List<ReferenceColumn>,
    row: ReferenceRow,
    accent: Color,
) {
    val displayCells = referenceDisplayCells(columns, row).mapIndexed { index, value ->
        if (columns.getOrNull(index)?.key in PHASE_COLUMN_KEYS) {
            phaseZh(value)
        } else {
            translateChemistryText(value)
        }
    }
    val displayDetail = translateChemistryNote(row.detail)
    Row(
        modifier = Modifier.heightIn(min = 30.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        columns.forEachIndexed { index, column ->
            Text(
                text = displayCells.getOrNull(index) ?: "—",
                modifier = Modifier
                    .width(referenceColumnWidth(column))
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                style = if (column.numeric) {
                    MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                    )
                } else {
                    MaterialTheme.typography.bodySmall
                },
                fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                color = if (column.numeric) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textAlign = if (column.numeric) TextAlign.End else TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (displayDetail.isNotBlank()) {
        Text(
            displayDetail,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 7.dp, end = 7.dp, bottom = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val PHASE_COLUMN_KEYS = setOf("phase", "state", "physical_state")

private fun referenceColumnWidth(column: ReferenceColumn): androidx.compose.ui.unit.Dp =
    (92 * column.width).coerceIn(70f, 180f).dp

@Composable
private fun ReferenceEmptyState(
    hasCatalog: Boolean,
    hasFilters: Boolean,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Surface(
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hasCatalog) {
                            Icons.Default.FilterAltOff
                        } else {
                            Icons.Default.TableChart
                        },
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                if (hasCatalog) "没有匹配的参考工具" else "暂无可注入的参考目录",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                if (hasCatalog) {
                    "尝试更换关键词、分类，或清除筛选条件。"
                } else {
                    "使用 ReferenceCatalog 注入分类、列定义和数据行即可开始。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (hasFilters) {
                TextButton(onClick = onClearFilters) {
                    Icon(
                        Icons.Default.FilterAltOff,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("清除筛选")
                }
            }
        }
    }
}

/**
 * Example catalog used only to preview the complete browser experience.
 * Production callers can pass their own injected catalog instead.
 */
fun sampleReferenceCatalog(): ReferenceCatalog {
    val ions = ReferenceCategory(
        id = "ions",
        title = "离子",
        description = "常见离子及其电荷、配位与溶液特征",
        accent = Color(0xFF1F7A67),
    )
    val solubility = ReferenceCategory(
        id = "solubility",
        title = "溶解性",
        description = "常见盐类在水中的溶解倾向",
        accent = Color(0xFFB65E1F),
    )
    val organic = ReferenceCategory(
        id = "organic",
        title = "有机性质",
        description = "官能团酸碱性、极性与典型反应",
        accent = Color(0xFF3E66B2),
    )
    val constants = ReferenceCategory(
        id = "constants",
        title = "常数",
        description = "平衡、热力学与电化学常用量",
        accent = Color(0xFF7A4E9B),
    )
    val ionsTable = ReferenceTable(
        id = "common-ions",
        categoryId = ions.id,
        title = "常见离子速查",
        description = "按阳离子、阴离子和电荷检索，展开可查看完整表。",
        columns = listOf(
            ReferenceColumn("name", "离子", 1.2f),
            ReferenceColumn("formula", "式子", 0.8f),
            ReferenceColumn("charge", "电荷", 0.65f, numeric = true),
            ReferenceColumn("note", "备注", 2.1f),
        ),
        rows = listOf(
            ReferenceRow("na", "钠离子", listOf("Na⁺", "+1", "强电解质"), "常见于盐与碱金属化合物。"),
            ReferenceRow("mg", "镁离子", listOf("Mg²⁺", "+2", "形成难溶氢氧化物"), "与 EDTA 形成稳定配合物。"),
            ReferenceRow("cl", "氯离子", listOf("Cl⁻", "−1", "多数盐可溶"), "AgCl、PbCl₂ 等为常见例外。"),
            ReferenceRow("so4", "硫酸根", listOf("SO₄²⁻", "−2", "配位能力较弱"), "BaSO₄ 在分析化学中常作沉淀。"),
            ReferenceRow("fe3", "铁(III)", listOf("Fe³⁺", "+3", "酸性水溶液"), "颜色与水解程度受 pH 影响。"),
            ReferenceRow("nh4", "铵根", listOf("NH₄⁺", "+1", "弱酸"), "与强碱共热可释放氨。"),
            ReferenceRow("co3", "碳酸根", listOf("CO₃²⁻", "−2", "弱碱"), "与酸反应释放 CO₂。"),
        ),
        tags = listOf("无机", "离子", "水溶液"),
        sourceLabel = "示例目录（非权威数值表）",
    )
    val solubilityTable = ReferenceTable(
        id = "solubility-rules",
        categoryId = solubility.id,
        title = "溶解性规则",
        description = "先判断组别，再看例外；适合快速筛查沉淀问题。",
        columns = listOf(
            ReferenceColumn("family", "盐类", 1.15f),
            ReferenceColumn("general", "一般规律", 1.15f),
            ReferenceColumn("exceptions", "常见例外", 2.25f),
        ),
        rows = listOf(
            ReferenceRow("nitrate", "硝酸盐", listOf("可溶", "AgNO₃ 可溶")),
            ReferenceRow("chloride", "氯化物", listOf("可溶", "AgCl、PbCl₂、Hg₂Cl₂")),
            ReferenceRow("sulfate", "硫酸盐", listOf("可溶", "BaSO₄、PbSO₄、CaSO₄")),
            ReferenceRow("carbonate", "碳酸盐", listOf("多难溶", "Na⁺、K⁺、NH₄⁺ 盐可溶")),
            ReferenceRow("hydroxide", "氢氧化物", listOf("多难溶", "碱金属与 Ba(OH)₂ 可溶")),
            ReferenceRow("sulfide", "硫化物", listOf("多难溶", "碱金属与铵盐可溶")),
        ),
        tags = listOf("沉淀", "规则", "水溶液"),
    )
    val organicTable = ReferenceTable(
        id = "organic-pka",
        categoryId = organic.id,
        title = "官能团酸碱性与极性",
        description = "官能团的定性趋势，用于比较而非替代实验测定。",
        columns = listOf(
            ReferenceColumn("group", "官能团", 1.2f),
            ReferenceColumn("acid", "酸碱性", 0.95f),
            ReferenceColumn("polar", "极性", 0.75f),
            ReferenceColumn("reaction", "典型反应", 1.8f),
        ),
        rows = listOf(
            ReferenceRow("oh", "醇 —OH", listOf("极弱酸", "较强", "脱水、酯化")),
            ReferenceRow("cooh", "羧基 —COOH", listOf("弱酸", "强", "酯化、中和")),
            ReferenceRow("nh2", "胺 —NH₂", listOf("弱碱", "较强", "酰化、成盐")),
            ReferenceRow("cho", "醛 —CHO", listOf("中性", "较强", "氧化、加成")),
            ReferenceRow("ester", "酯 —COOR", listOf("近中性", "中等", "水解、皂化")),
        ),
        tags = listOf("有机", "官能团", "性质"),
    )
    val constantsTable = ReferenceTable(
        id = "water-constants",
        categoryId = constants.id,
        title = "水与平衡常数",
        description = "常用温度、浓度与平衡计算参量。",
        columns = listOf(
            ReferenceColumn("quantity", "物理量", 1.2f),
            ReferenceColumn("value", "数值", 0.85f, numeric = true),
            ReferenceColumn("condition", "条件", 1.4f),
        ),
        rows = listOf(
            ReferenceRow("kw", "水的离子积 Kw", listOf("1.0×10⁻¹⁴", "25 °C")),
            ReferenceRow("kw40", "水的离子积 Kw", listOf("2.9×10⁻¹⁴", "40 °C")),
            ReferenceRow("density", "液态水密度", listOf("0.997", "25 °C，g·cm⁻³")),
            ReferenceRow("heat", "水的比热容", listOf("4.18", "25 °C，J·g⁻¹·K⁻¹")),
            ReferenceRow("ph", "中性 pH", listOf("7.00", "25 °C")),
            ReferenceRow("agcl", "AgCl Ksp", listOf("1.8×10⁻¹⁰", "25 °C")),
        ),
        tags = listOf("水", "平衡", "常数"),
        sourceLabel = "示例目录（数值仅作框架演示）",
    )
    return ReferenceCatalog(
        categories = listOf(ions, solubility, organic, constants),
        tables = listOf(ionsTable, solubilityTable, organicTable, constantsTable),
    )
}

package io.github.periodictable.maintain.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.ElementExtendedProperties
import io.github.periodictable.maintain.data.ElementProperties
import io.github.periodictable.maintain.data.ElementSortField
import io.github.periodictable.maintain.data.sortElements
import io.github.periodictable.maintain.data.subtitleFor
import java.util.Locale

enum class ElementSearchField(
    val displayName: String,
    val hint: String,
) {
    ALL("全部字段", "名称、符号、序号或物性"),
    NAME("名称与别名", "中文名、英文名或拉丁名"),
    SYMBOL("元素符号", "例如 Fe"),
    ATOMIC_NUMBER("原子序数", "例如 26"),
    DISCOVERY_YEAR("发现年份", "例如 1766"),
    ATOMIC_MASS("相对原子质量", "例如 55.845"),
    DENSITY("密度", "例如 7.874"),
    CONDUCTIVITY("电导率", "例如 1.0e7"),
    CAS("CAS 登记号", "例如 7440-50-8"),
    ELECTRONEGATIVITY("电负性", "例如 1.83"),
    RADIUS("原子与共价半径", "例如 132"),
    ELECTRON_COUNT("电子层排布", "例如 2, 8, 14"),
}

internal data class SearchableElement(
    val element: Element,
    val properties: ElementProperties? = null,
    val extended: ElementExtendedProperties? = null,
)

internal fun filterElementsForSearch(
    elements: List<Element>,
    properties: Map<Int, ElementProperties>,
    extendedProperties: Map<Int, ElementExtendedProperties>,
    query: String,
    field: ElementSearchField,
    category: ElementCategory? = null,
): List<Element> {
    val needle = query.trim()
    return elements.filter { element ->
        if (category != null && element.category != category) return@filter false
        if (needle.isBlank()) return@filter true
        val searchable = SearchableElement(
            element = element,
            properties = properties[element.atomicNumber],
            extended = extendedProperties[element.atomicNumber],
        )
        elementSearchText(searchable, field).containsNormalized(needle)
    }
}

internal fun elementSearchText(searchable: SearchableElement, field: ElementSearchField): String {
    val element = searchable.element
    val properties = searchable.properties
    val extended = searchable.extended
    return when (field) {
        ElementSearchField.ALL -> listOf(
            element.atomicNumber.toString(),
            element.symbol,
            element.nameZh,
            element.nameEn,
            properties?.latinName.orEmpty(),
            extended?.latinName.orEmpty(),
            extended?.alternativeNames.orEmpty().joinToString(" "),
            element.atomicMass,
            element.discoveryYear,
            element.density,
            element.electronegativity,
            element.electronShells.joinToString(" "),
            properties?.casNumber.orEmpty(),
            extended?.casNumber.orEmpty(),
            properties?.electricalConductivity.orEmpty(),
            extended?.electricalConductivity?.toString().orEmpty(),
            elementSearchRadiusText(searchable),
        ).joinToString(" ")

        ElementSearchField.NAME -> listOf(
            element.nameZh,
            element.nameEn,
            properties?.latinName.orEmpty(),
            extended?.latinName.orEmpty(),
            extended?.alternativeNames.orEmpty().joinToString(" "),
        ).joinToString(" ")

        ElementSearchField.SYMBOL -> element.symbol
        ElementSearchField.ATOMIC_NUMBER -> element.atomicNumber.toString()
        ElementSearchField.DISCOVERY_YEAR -> element.discoveryYear
        ElementSearchField.ATOMIC_MASS -> element.atomicMass
        ElementSearchField.DENSITY -> element.density
        ElementSearchField.CONDUCTIVITY -> listOf(
            properties?.electricalConductivity.orEmpty(),
            extended?.electricalConductivity?.toString().orEmpty(),
        ).joinToString(" ")

        ElementSearchField.CAS -> listOf(
            properties?.casNumber.orEmpty(),
            extended?.casNumber.orEmpty(),
        ).joinToString(" ")

        ElementSearchField.ELECTRONEGATIVITY -> element.electronegativity
        ElementSearchField.RADIUS -> elementSearchRadiusText(searchable)
        ElementSearchField.ELECTRON_COUNT -> buildString {
            append(element.electronShells.joinToString(", "))
            append(' ')
            append(element.electronConfiguration)
        }
    }
}

internal fun elementSearchPreview(searchable: SearchableElement, field: ElementSearchField): String {
    val element = searchable.element
    val value = when (field) {
        ElementSearchField.ALL -> "${element.category.displayName} · ${element.atomicMassDisplay}"
        ElementSearchField.NAME -> element.category.displayName
        ElementSearchField.SYMBOL -> element.nameEn
        ElementSearchField.ATOMIC_NUMBER -> "${element.period} 周期 · ${element.groupDisplay}"
        ElementSearchField.DISCOVERY_YEAR ->
            if (element.discoveryYear.isBlank()) "发现年份暂无数据" else "${element.discoveryYear} 年"

        ElementSearchField.ATOMIC_MASS -> element.atomicMassDisplay
        ElementSearchField.DENSITY ->
            element.density.ifBlank { "密度暂无可靠数据" }

        ElementSearchField.CONDUCTIVITY -> listOfNotNull(
            searchable.properties?.electricalConductivity?.takeIf(String::isNotBlank),
            searchable.extended?.electricalConductivity?.let { "$it S/m" },
        ).joinToString(" · ").ifBlank { "电导率暂无可靠数据" }

        ElementSearchField.CAS -> listOfNotNull(
            searchable.properties?.casNumber?.takeIf(String::isNotBlank),
            searchable.extended?.casNumber?.takeIf(String::isNotBlank),
        ).firstOrNull().orEmpty().ifBlank { "CAS 暂无数据" }

        ElementSearchField.ELECTRONEGATIVITY ->
            element.electronegativity.ifBlank { "电负性暂无数据" }

        ElementSearchField.RADIUS ->
            elementSearchRadiusText(searchable).ifBlank { "半径暂无数据" }

        ElementSearchField.ELECTRON_COUNT ->
            element.electronShells.joinToString(", ").ifBlank { "电子层暂无数据" }
    }
    return value
}

private fun elementSearchRadiusText(searchable: SearchableElement): String {
    val properties = searchable.properties
    return listOfNotNull(
        properties?.atomicRadiusPm?.let { "$it pm 原子半径" },
        properties?.covalentRadiusPm?.let { "$it pm 共价半径" },
        properties?.calculatedRadiusPm?.let { "$it pm 计算半径" },
        properties?.vanDerWaalsRadiusPm?.let { "$it pm 范德华半径" },
    ).joinToString(" ")
}

private fun String.containsNormalized(needle: String): Boolean =
    normalizeSearchText(this).contains(normalizeSearchText(needle))

private fun normalizeSearchText(value: String): String =
    value.trim()
        .lowercase(Locale.ROOT)
        .replace('，', ',')
        .replace('−', '-')
        .replace(Regex("\\s+"), " ")

@Composable
fun ElementSearchScreen(
    elements: List<Element>,
    properties: Map<Int, ElementProperties>,
    extendedProperties: Map<Int, ElementExtendedProperties>,
    query: String,
    field: ElementSearchField,
    selectedCategory: ElementCategory?,
    favorites: Set<Int>,
    onQueryChange: (String) -> Unit,
    onFieldChange: (ElementSearchField) -> Unit,
    onCategoryChange: (ElementCategory?) -> Unit,
    onElementClick: (Element) -> Unit,
    onElementLongClick: (Element) -> Unit,
    onToggleFavorite: (Element) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var fieldMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var categoryMenuExpanded by rememberSaveable { mutableStateOf(false) }
    val results = remember(
        elements,
        properties,
        extendedProperties,
        query,
        field,
        selectedCategory,
    ) {
        filterElementsForSearch(
            elements = elements,
            properties = properties,
            extendedProperties = extendedProperties,
            query = query,
            field = field,
            category = selectedCategory,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BrowseHeader(
            title = "元素搜索",
            subtitle = "${results.size} 项结果 · ${field.displayName}",
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppVisualTokens.PageGutter),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(field.displayName) },
                placeholder = { Text(field.hint) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "清除搜索")
                        }
                    }
                },
                supportingText = {
                    Text("支持名称、别名以及已收录的数值字段")
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { focusManager.clearFocus() },
                ),
                shape = RoundedCornerShape(AppVisualTokens.PanelRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    BrowseFilterButton(
                        label = "检索范围",
                        value = field.displayName,
                        expanded = fieldMenuExpanded,
                        onClick = { fieldMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DropdownMenu(
                        expanded = fieldMenuExpanded,
                        onDismissRequest = { fieldMenuExpanded = false },
                    ) {
                        ElementSearchField.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.displayName) },
                                onClick = {
                                    onFieldChange(option)
                                    fieldMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    BrowseFilterButton(
                        label = "元素分类",
                        value = selectedCategory?.displayName ?: "全部分类",
                        expanded = categoryMenuExpanded,
                        onClick = { categoryMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("全部分类") },
                            onClick = {
                                onCategoryChange(null)
                                categoryMenuExpanded = false
                            },
                        )
                        ElementCategory.entries
                            .filterNot { it == ElementCategory.UNKNOWN }
                            .forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.displayName) },
                                    onClick = {
                                        onCategoryChange(option)
                                        categoryMenuExpanded = false
                                    },
                                )
                            }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (results.isEmpty()) {
            BrowseEmptyState(
                title = "没有匹配的元素",
                message = "尝试缩短关键词或切换到“全部字段”。",
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = AppVisualTokens.PageGutter,
                    end = AppVisualTokens.PageGutter,
                    top = 4.dp,
                    bottom = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(results, key = { it.atomicNumber }) { element ->
                    val searchable = SearchableElement(
                        element = element,
                        properties = properties[element.atomicNumber],
                        extended = extendedProperties[element.atomicNumber],
                    )
                    ElementBrowseRow(
                        element = element,
                        preview = elementSearchPreview(searchable, field),
                        favorite = element.atomicNumber in favorites,
                        onClick = { onElementClick(element) },
                        onLongClick = { onElementLongClick(element) },
                        onToggleFavorite = { onToggleFavorite(element) },
                    )
                }
            }
        }
    }
}

@Composable
fun ElementListScreen(
    elements: List<Element>,
    properties: Map<Int, ElementProperties>,
    extendedProperties: Map<Int, ElementExtendedProperties>,
    sortField: ElementSortField?,
    sortAscending: Boolean,
    favorites: Set<Int>,
    onSortFieldChange: (ElementSortField?) -> Unit,
    onSortDirectionChange: (Boolean) -> Unit,
    onElementClick: (Element) -> Unit,
    onElementLongClick: (Element) -> Unit,
    onToggleFavorite: (Element) -> Unit,
) {
    var sortMenuExpanded by rememberSaveable { mutableStateOf(false) }
    val effectiveField = sortField ?: ElementSortField.ATOMIC_NUMBER
    val ordered = remember(
        elements,
        properties,
        extendedProperties,
        sortField,
        sortAscending,
    ) {
        if (sortField == null) {
            elements
        } else {
            sortElements(
                elements = elements,
                properties = properties,
                extendedProperties = extendedProperties,
                field = sortField,
                ascending = sortAscending,
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BrowseHeader(
            title = "元素列表",
            subtitle = "${ordered.size} 种元素 · ${effectiveField.displayName}" +
                if (sortAscending) "升序" else "降序",
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppVisualTokens.PageGutter),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                BrowseFilterButton(
                    label = "排序字段",
                    value = effectiveField.displayName,
                    expanded = sortMenuExpanded,
                    onClick = { sortMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                ) {
                    ElementSortField.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.displayName) },
                            onClick = {
                                onSortFieldChange(
                                    option.takeUnless { it == ElementSortField.ATOMIC_NUMBER },
                                )
                                sortMenuExpanded = false
                            },
                        )
                    }
                }
            }
            IconButton(
                onClick = { onSortDirectionChange(!sortAscending) },
                modifier = Modifier
                    .size(48.dp)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(AppVisualTokens.PanelRadius),
                    )
                    .semantics {
                        contentDescription = "切换排序方向"
                        stateDescription = if (sortAscending) "升序" else "降序"
                    },
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Sort,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppVisualTokens.PageGutter,
                end = AppVisualTokens.PageGutter,
                top = 4.dp,
                bottom = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(ordered, key = { it.atomicNumber }) { element ->
                val preview = effectiveField.subtitleFor(
                    element = element,
                    properties = properties[element.atomicNumber],
                    extended = extendedProperties[element.atomicNumber],
                )
                ElementBrowseRow(
                    element = element,
                    preview = preview,
                    favorite = element.atomicNumber in favorites,
                    onClick = { onElementClick(element) },
                    onLongClick = { onElementLongClick(element) },
                    onToggleFavorite = { onToggleFavorite(element) },
                )
            }
        }
    }
}

@Composable
private fun BrowseHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppVisualTokens.HeaderHeight)
            .padding(horizontal = AppVisualTokens.PageGutter),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BrowseFilterButton(
    label: String,
    value: String,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics {
                role = Role.Button
                contentDescription = "$label：$value"
                stateDescription = if (expanded) "已展开" else "已收起"
            },
        onClick = onClick,
        shape = RoundedCornerShape(AppVisualTokens.PanelRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    value,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ElementBrowseRow(
    element: Element,
    preview: String,
    favorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val accent = element.category.color
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics {
                contentDescription = "${element.atomicNumber} ${element.symbol}，${element.nameZh}"
            },
        shape = RoundedCornerShape(AppVisualTokens.PanelRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 72.dp)
                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(
                        color = accent.copy(alpha = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
                            0.16f
                        } else {
                            0.1f
                        }),
                        shape = RoundedCornerShape(6.dp),
                    )
                    .border(
                        width = 1.dp,
                        color = accent.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(6.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    element.symbol,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        element.nameZh,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "#${element.atomicNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }
                Text(
                    element.nameEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (favorite) "取消收藏" else "收藏",
                    tint = if (favorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun BrowseEmptyState(title: String, message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(AppVisualTokens.PageGutter),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(AppVisualTokens.PanelRadius),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    message,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}


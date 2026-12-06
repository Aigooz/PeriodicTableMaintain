package io.github.periodictable.maintain.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.Isotope
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

enum class IsotopeStabilityFilter(
    val displayName: String,
) {
    ALL("全部"),
    STABLE("稳定"),
    UNSTABLE("不稳定"),
}

/**
 * Standalone isotope browser. Data is injected as the existing parser output,
 * so this screen does not read assets and can be hosted independently.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IsotopeSearchScreen(
    elements: List<Element>,
    isotopesByElement: Map<Int, List<Isotope>>,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
    initialMassNumber: String = "",
    initialStabilityFilter: IsotopeStabilityFilter = IsotopeStabilityFilter.ALL,
    dataLoadError: String? = null,
    onBack: () -> Unit = {},
    onIsotopeClick: (Isotope, Element) -> Unit = { _, _ -> },
) {
    var query by rememberSaveable(key = ISOTOPE_QUERY_SAVE_KEY) {
        mutableStateOf(initialQuery)
    }
    var massNumberQuery by rememberSaveable(key = ISOTOPE_MASS_SAVE_KEY) {
        mutableStateOf(initialMassNumber.filterDigits())
    }
    var stabilityFilterName by rememberSaveable(key = ISOTOPE_STABILITY_SAVE_KEY) {
        mutableStateOf(initialStabilityFilter.name)
    }
    var categoryFilterName by rememberSaveable(key = ISOTOPE_CATEGORY_SAVE_KEY) {
        mutableStateOf<String?>(null)
    }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val stabilityFilter = IsotopeStabilityFilter.entries
        .firstOrNull { it.name == stabilityFilterName }
        ?: IsotopeStabilityFilter.ALL
    val categoryFilter = categoryFilterName?.let { savedName ->
        ElementCategory.entries.firstOrNull { it.name == savedName }
    }

    val elementByNumber = remember(elements) {
        elements.associateBy { it.atomicNumber }
    }
    val allIsotopes = remember(isotopesByElement) {
        isotopesByElement
            .toSortedMap()
            .values
            .asSequence()
            .flatten()
            .distinctBy { it.elementNumber to it.nucleid }
            .toList()
    }
    val rawQuery = query
    val rawMassNumber = massNumberQuery
    val normalizedQuery = normalizeIsotopeSearchText(rawQuery)
    val normalizedMassNumber = normalizeIsotopeMassNumber(rawMassNumber)
    val filtered = remember(
        allIsotopes,
        elementByNumber,
        rawQuery,
        normalizedQuery,
        rawMassNumber,
        normalizedMassNumber,
        stabilityFilter,
        categoryFilter,
    ) {
        filterIsotopeSearchResults(
            isotopes = allIsotopes,
            elementByNumber = elementByNumber,
            query = rawQuery,
            massNumberQuery = normalizedMassNumber,
            stabilityFilter = stabilityFilter,
            categoryFilter = categoryFilter,
        )
    }
    val hasActiveFilters = query.isNotBlank() ||
        massNumberQuery.isNotBlank() ||
        stabilityFilter != IsotopeStabilityFilter.ALL ||
        categoryFilter != null

    fun clearFilters() {
        query = ""
        massNumberQuery = ""
        stabilityFilterName = IsotopeStabilityFilter.ALL.name
        categoryFilterName = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(38.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Science,
                                contentDescription = null,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "同位素搜索",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = "按核素、元素、质量数或稳定性筛选",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            Text(
                                "${filtered.size}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "结果",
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

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("元素名 / 符号 / 核素") },
                    placeholder = { Text("例如 氢 2、H-2、hydrogen-2、H2") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = if (query.isNotBlank()) {
                        {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "清除核素搜索",
                                    modifier = Modifier.size(19.dp),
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
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = massNumberQuery,
                        onValueChange = { value ->
                            massNumberQuery = value.filterDigits().take(3)
                        },
                        modifier = Modifier.width(150.dp),
                        singleLine = true,
                        label = { Text("质量数（可选）") },
                        placeholder = { Text("例如 14") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = { focusManager.clearFocus() },
                        ),
                        shape = RoundedCornerShape(8.dp),
                    )
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box {
                            FilterChip(
                                selected = categoryFilter != null,
                                onClick = { categoryMenuExpanded = true },
                                label = {
                                    Text(categoryFilter?.displayName ?: "全部类别")
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Category,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor =
                                        MaterialTheme.colorScheme.tertiaryContainer,
                                ),
                            )
                            DropdownMenu(
                                expanded = categoryMenuExpanded,
                                onDismissRequest = { categoryMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("全部类别") },
                                    onClick = {
                                        categoryFilterName = null
                                        categoryMenuExpanded = false
                                    },
                                )
                                ElementCategory.entries.forEach { category ->
                                    DropdownMenuItem(
                                        text = { Text(category.displayName) },
                                        onClick = {
                                            categoryFilterName = category.name
                                            categoryMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        IsotopeStabilityFilter.entries.forEach { option ->
                            FilterChip(
                                selected = stabilityFilter == option,
                                onClick = { stabilityFilterName = option.name },
                                label = { Text(option.displayName) },
                                leadingIcon = {
                                    if (option == IsotopeStabilityFilter.ALL) {
                                        Icon(
                                            Icons.Default.FilterAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(
                                                    if (option == IsotopeStabilityFilter.STABLE) {
                                                        ColorStable
                                                    } else {
                                                        ColorUnstable
                                                    },
                                                    CircleShape,
                                                ),
                                        )
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor =
                                        MaterialTheme.colorScheme.secondaryContainer,
                                ),
                            )
                        }
                        if (hasActiveFilters) {
                            TextButton(onClick = ::clearFilters) {
                                Icon(
                                    Icons.Default.FilterAltOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text("清除")
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            IsotopeEmptyState(
                hasData = allIsotopes.isNotEmpty(),
                hasFilters = hasActiveFilters,
                loadError = dataLoadError,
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
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                item(key = "summary") {
                    IsotopeResultSummary(
                        count = filtered.size,
                        stableCount = filtered.count { it.stable },
                    )
                }
                items(
                    items = filtered,
                    key = { "${it.elementNumber}:${it.nucleid}" },
                ) { isotope ->
                    val element = elementByNumber[isotope.elementNumber]
                    IsotopeResultCard(
                        isotope = isotope,
                        element = element,
                        onClick = if (element != null) {
                            { onIsotopeClick(isotope, element) }
                        } else {
                            {}
                        },
                    )
                }
                item(key = "footnote") {
                    Text(
                        text = "质量与半衰期取自现有清洗数据；缺失值显示为“—”，不作推断补全。",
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
private fun IsotopeResultSummary(
    count: Int,
    stableCount: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "共 $count 条",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "稳定 $stableCount",
            style = MaterialTheme.typography.labelSmall,
            color = ColorStable,
        )
        Text(
            "不稳定 ${count - stableCount}",
            style = MaterialTheme.typography.labelSmall,
            color = ColorUnstable,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IsotopeResultCard(
    isotope: Isotope,
    element: Element?,
    onClick: () -> Unit,
) {
    val nucleidLabel = "${isotope.symbol}-${isotope.nucleid}"
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "核素 $nucleidLabel，${element?.nameZh.orEmpty()}，质量 " +
                        isotopeMassLabel(isotope) +
                        "，半衰期 ${isotopeHalfLifeLabel(isotope)}，自旋 " +
                        isotope.spin.ifBlank { "缺失" }
            },
        shape = RoundedCornerShape(8.dp),
        tonalElevation = 0.5.dp,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.width(78.dp)) {
                    Text(
                        nucleidLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "质子数 ${isotope.elementNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        element?.nameZh ?: "元素信息缺失",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        element?.category?.displayName ?: "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                StabilityBadge(isotope.stable)
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                IsotopeFact("质量 / u", isotopeMassLabel(isotope))
                IsotopeFact("半衰期", isotopeHalfLifeLabel(isotope))
                IsotopeFact("自旋", isotope.spin.ifBlank { "—" })
            }
        }
    }
}

@Composable
private fun IsotopeFact(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StabilityBadge(stable: Boolean) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = if (stable) {
            ColorStable.copy(alpha = 0.14f)
        } else {
            ColorUnstable.copy(alpha = 0.14f)
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (stable) ColorStable else ColorUnstable, CircleShape),
            )
            Text(
                text = if (stable) "稳定" else "不稳定",
                style = MaterialTheme.typography.labelSmall,
                color = if (stable) ColorStable else ColorUnstable,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun IsotopeEmptyState(
    hasData: Boolean,
    hasFilters: Boolean,
    loadError: String?,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val copy = isotopeEmptyCopy(
        hasData = hasData,
        hasFilters = hasFilters,
        loadError = loadError,
    )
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
                        imageVector = if (hasData) {
                            Icons.Default.FilterAltOff
                        } else {
                            Icons.Default.Science
                        },
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = copy.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = copy.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(0.86f),
            )
            if (hasFilters) {
                TextButton(onClick = onClearFilters) {
                    Icon(
                        Icons.Default.Clear,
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

private val ColorStable = androidx.compose.ui.graphics.Color(0xFF23865B)
private val ColorUnstable = androidx.compose.ui.graphics.Color(0xFFC35A28)
private const val MAX_ATOMIC_NUMBER = 118
private const val MIN_NAME_PREFIX_LENGTH = 2
private const val ISOTOPE_QUERY_SAVE_KEY = "isotope_search_query_v1"
private const val ISOTOPE_MASS_SAVE_KEY = "isotope_search_mass_v1"
private const val ISOTOPE_STABILITY_SAVE_KEY = "isotope_search_stability_v1"
private const val ISOTOPE_CATEGORY_SAVE_KEY = "isotope_search_category_v1"
private val NUCLIDE_PATTERN = Regex("\\d+[a-z]?")
private val IsotopeZeroWidthPattern = Regex("[\\u200B-\\u200D\\u2060\\uFEFF]")
private val IsotopeDashPattern =
    Regex("[-\\u2010-\\u2015\\u2043\\u2212\\u2E3A\\u2E3B\\uFE58\\uFE63\\uFF0D]")
private val IsotopeWhitespacePattern =
    Regex("[\\s\\u00A0\\u1680\\u2000-\\u200A\\u202F\\u205F\\u3000]+")

private fun isotopeMassNumber(isotope: Isotope): Int? =
    isotope.nucleid.takeWhile(Char::isDigit).toIntOrNull()

internal fun isotopeMatchesQuery(
    isotope: Isotope,
    element: Element?,
    query: String,
): Boolean {
    if (isBlankIsotopeSearch(query)) return true
    val normalized = normalizeIsotopeSearchText(query)
    if (normalized.isEmpty()) return false

    // Bare numbers in the periodic-table range select an element; larger numbers select a nuclide.
    val atomicNumberSelector = normalized.toIntOrNull()
    if (atomicNumberSelector != null && atomicNumberSelector in 1..MAX_ATOMIC_NUMBER) {
        return isotope.elementNumber == atomicNumberSelector ||
            element?.atomicNumber == atomicNumberSelector
    }

    val nucleid = normalizeIsotopeSearchText(isotope.nucleid)
    if (normalized.matches(NUCLIDE_PATTERN) && normalized == nucleid) {
        return true
    }

    val compactQuery = normalized.replace(" ", "")
    if (compactQuery.isEmpty()) return false

    val elementAliases = isotopeElementAliases(isotope, element)
    elementAliases.forEach { alias ->
        if (matchesCompleteNuclideNotation(normalized, compactQuery, alias.value, nucleid)) {
            return true
        }
    }
    elementAliases.forEach { alias ->
        if (normalized == alias.value) {
            return true
        }
        if (alias.allowsPrefix &&
            normalized.length >= MIN_NAME_PREFIX_LENGTH &&
            alias.value.startsWith(normalized)
        ) {
            return true
        }
    }
    return false
}

internal fun isotopeMatchesSearch(
    isotope: Isotope,
    element: Element?,
    query: String,
    massNumberQuery: String = "",
): Boolean {
    val normalizedMassNumber = normalizeIsotopeMassNumber(massNumberQuery)
    if (normalizedMassNumber.isNotEmpty() &&
        !isotopeMatchesMassNumber(isotope, normalizedMassNumber)
    ) {
        return false
    }
    return isotopeMatchesQuery(isotope, element, query)
}

internal data class IsotopeEmptyCopy(
    val title: String,
    val message: String,
)

internal fun isotopeEmptyCopy(
    hasData: Boolean,
    hasFilters: Boolean,
    loadError: String? = null,
): IsotopeEmptyCopy {
    val normalizedLoadError = loadError?.trim()?.takeIf(String::isNotEmpty)
    return when {
        !hasData && normalizedLoadError != null -> IsotopeEmptyCopy(
            title = "同位素数据加载失败",
            message = "未能读取同位素数据：$normalizedLoadError。请稍后重试。",
        )

        !hasData -> IsotopeEmptyCopy(
            title = "暂无可搜索的同位素",
            message = "当前数据源没有可用的同位素记录。",
        )

        hasFilters -> IsotopeEmptyCopy(
            title = "没有匹配的核素",
            message = "可输入“氢 2”“H-2”“hydrogen-2”或“H2”；" +
                "只输入元素名可查看该元素的全部核素。",
        )

        else -> IsotopeEmptyCopy(
            title = "暂无可显示的核素",
            message = "数据中没有可显示的核素记录。",
        )
    }
}

internal fun isotopeMatchesStabilityFilter(
    isotope: Isotope,
    filter: IsotopeStabilityFilter,
): Boolean = when (filter) {
    IsotopeStabilityFilter.ALL -> true
    IsotopeStabilityFilter.STABLE -> isotope.stable
    IsotopeStabilityFilter.UNSTABLE -> !isotope.stable
}

internal fun filterIsotopeSearchResults(
    isotopes: List<Isotope>,
    elementByNumber: Map<Int, Element>,
    query: String,
    massNumberQuery: String,
    stabilityFilter: IsotopeStabilityFilter,
    categoryFilter: ElementCategory?,
): List<Isotope> {
    val normalizedMassNumber = normalizeIsotopeMassNumber(massNumberQuery)
    return isotopes
        .asSequence()
        .filter { isotopeMatchesStabilityFilter(it, stabilityFilter) }
        .filter { isotope ->
            categoryFilter == null ||
                elementByNumber[isotope.elementNumber]?.category == categoryFilter
        }
        .filter { isotope ->
            isotopeMatchesSearch(
                isotope = isotope,
                element = elementByNumber[isotope.elementNumber],
                query = query,
                massNumberQuery = normalizedMassNumber,
            )
        }
        .sortedWith(
            compareBy<Isotope>(
                { it.elementNumber },
                { isotopeMassNumber(it) ?: Int.MAX_VALUE },
                { it.nucleid },
            ),
        )
        .toList()
}

private data class IsotopeElementAlias(
    val value: String,
    val allowsPrefix: Boolean,
)

private fun isotopeElementAliases(
    isotope: Isotope,
    element: Element?,
): List<IsotopeElementAlias> = buildList {
    add(IsotopeElementAlias(normalizeIsotopeSearchText(isotope.symbol), false))
    if (element != null) {
        add(IsotopeElementAlias(normalizeIsotopeSearchText(element.symbol), false))
        add(IsotopeElementAlias(normalizeIsotopeSearchText(element.nameZh), true))
        add(IsotopeElementAlias(normalizeIsotopeSearchText(element.nameEn), true))
        add(IsotopeElementAlias(element.atomicNumber.toString(), false))
    }
}.filter { it.value.isNotEmpty() }
    .distinctBy { it.value to it.allowsPrefix }

private fun matchesCompleteNuclideNotation(
    normalizedQuery: String,
    compactQuery: String,
    alias: String,
    nucleid: String,
): Boolean {
    val compactAlias = alias.replace(" ", "")
    val compactNucleid = nucleid.replace(" ", "")
    if (compactQuery == compactAlias + compactNucleid ||
        compactQuery == compactNucleid + compactAlias
    ) {
        return true
    }
    return normalizedQuery == "$alias $nucleid" ||
        normalizedQuery == "$nucleid $alias"
}

private fun isotopeMatchesMassNumber(
    isotope: Isotope,
    normalizedMassNumber: String,
): Boolean {
    val massNumber = normalizedMassNumber.toIntOrNull()
    if (massNumber != null) {
        return isotopeMassNumber(isotope) == massNumber
    }
    return normalizeIsotopeSearchText(isotope.nucleid) == normalizedMassNumber
}

private fun normalizeIsotopeMassNumber(value: String): String =
    normalizeIsotopeSearchText(value).replace(" ", "")

private fun isBlankIsotopeSearch(value: String): Boolean =
    Normalizer.normalize(value, Normalizer.Form.NFKC)
        .replace(IsotopeZeroWidthPattern, "")
        .replace(IsotopeWhitespacePattern, "")
        .isEmpty()

private fun normalizeIsotopeSearchText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFKC)
        .replace(IsotopeZeroWidthPattern, "")
        .replace(IsotopeDashPattern, " ")
        .replace(IsotopeWhitespacePattern, " ")
        .trim()
        .lowercase(Locale.ROOT)

private fun isotopeMassLabel(isotope: Isotope): String =
    isotope.mass?.let(::formatIsotopeDecimal) ?: "—"

private fun isotopeHalfLifeLabel(isotope: Isotope): String = when {
    isotope.stable -> "稳定"
    isotope.period == null -> "—"
    isotope.periodUnit == "unknown" -> "未知"
    else -> buildString {
        append(isotope.periodQualifier.orEmpty())
        append(formatIsotopeDecimal(isotope.period ?: return@buildString))
        if (isotope.periodUnitLabel.isNotBlank()) {
            append(' ')
            append(isotope.periodUnitLabel)
        }
    }
}

private fun formatIsotopeDecimal(value: Double): String {
    if (!value.isFinite()) return "—"
    if (value == 0.0) return "0"
    if (abs(value) < 1e-6 || abs(value) >= 1e12) return value.toString()
    return BigDecimal.valueOf(value)
        .setScale(if (abs(value - value.toLong()) < 1e-9) 0 else 6, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
}

private fun String.filterDigits(): String = filter(Char::isDigit)

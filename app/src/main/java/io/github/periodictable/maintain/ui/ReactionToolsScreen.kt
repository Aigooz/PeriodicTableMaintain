package io.github.periodictable.maintain.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.data.BalancedEquation
import io.github.periodictable.maintain.data.ChemistryReferenceData
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.EquationBalancer
import io.github.periodictable.maintain.data.GlossaryEntry
import io.github.periodictable.maintain.data.MolarMassCalculator
import io.github.periodictable.maintain.data.MolarMassResult
import io.github.periodictable.maintain.data.ParsedSpecies
import io.github.periodictable.maintain.data.ReactionCategory
import io.github.periodictable.maintain.data.ReactionEntry
import io.github.periodictable.maintain.data.ReactionSearch
import io.github.periodictable.maintain.data.ReactionSearchMode
import java.util.Locale
import kotlin.math.abs

private enum class ReactionToolMode(val label: String) {
    REACTIONS("反应库"),
    BALANCER("方程配平"),
    GLOSSARY("术语词典"),
}

@Composable
fun ReactionToolsScreen(
    data: ChemistryReferenceData,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    elements: List<Element> = emptyList(),
    dataLoadError: String? = null,
) {
    val context = LocalContext.current.applicationContext
    val favoriteRepository = remember(context) {
        ReactionFavoriteRepository(SharedPreferencesReactionFavoriteStorage(context))
    }
    var mode by rememberSaveable(key = REACTION_MODE_SAVE_KEY) {
        mutableStateOf(ReactionToolMode.REACTIONS)
    }
    var favoriteIds by rememberSaveable(key = REACTION_FAVORITES_SAVE_KEY) {
        mutableStateOf(favoriteRepository.load())
    }
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(38.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Δ", fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "反应与术语",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "${data.reactions.size} 条反应 · ${data.glossary.size} 条术语",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onBack) { Text("返回") }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReactionToolMode.entries.forEach { option ->
                        FilterChip(
                            selected = mode == option,
                            onClick = {
                                mode = option
                                focusManager.clearFocus()
                            },
                            label = { Text(option.label) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        when (mode) {
            ReactionToolMode.REACTIONS -> ReactionLibrary(
                reactions = data.reactions,
                elements = elements,
                favoriteIds = favoriteIds.toSet(),
                onToggleFavorite = { id ->
                    favoriteIds = favoriteRepository.toggle(id, favoriteIds)
                },
                focusManager = focusManager,
                dataLoadError = dataLoadError,
            )
            ReactionToolMode.BALANCER -> EquationBalancerTool(focusManager)
            ReactionToolMode.GLOSSARY -> GlossaryBrowser(
                entries = data.glossary,
                loadError = dataLoadError,
            )
        }
    }
}

@Composable
private fun ReactionLibrary(
    reactions: List<ReactionEntry>,
    elements: List<Element>,
    favoriteIds: Set<String>,
    onToggleFavorite: (String) -> Unit,
    focusManager: FocusManager,
    dataLoadError: String?,
) {
    var query by rememberSaveable(key = REACTION_QUERY_SAVE_KEY) {
        mutableStateOf("")
    }
    var categoryName by rememberSaveable(key = REACTION_CATEGORY_SAVE_KEY) {
        mutableStateOf<String?>(null)
    }
    var searchModeName by rememberSaveable(key = REACTION_SEARCH_MODE_SAVE_KEY) {
        mutableStateOf(ReactionSearchMode.WHOLE.name)
    }
    var favoritesOnly by rememberSaveable(key = REACTION_FAVORITES_ONLY_SAVE_KEY) {
        mutableStateOf(false)
    }
    val category = categoryName?.let { savedName ->
        ReactionCategory.entries.firstOrNull { it.name == savedName }
    }
    val searchMode = ReactionSearchMode.entries
        .firstOrNull { it.name == searchModeName }
        ?: ReactionSearchMode.WHOLE
    val filtered = remember(
        reactions,
        query,
        searchMode,
        category,
        favoritesOnly,
        favoriteIds,
    ) {
        reactionSearchResults(
            reactions = reactions,
            query = query,
            searchMode = searchMode,
            category = category,
            favoriteIds = favoriteIds,
            favoritesOnly = favoritesOnly,
        )
    }
    val emptyCopy = reactionEmptyCopy(
        hasEntries = reactions.isNotEmpty(),
        query = query,
        searchMode = searchMode,
        categoryLabel = category?.displayName,
        favoritesOnly = favoritesOnly,
        loadError = dataLoadError,
    )

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            singleLine = true,
            label = { Text("检索方程式或选定侧物质") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(
                        onClick = {
                            query = ""
                            focusManager.clearFocus()
                        },
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = "清除搜索")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { focusManager.clearFocus() },
            ),
        )
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "检索范围",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ReactionSearchMode.entries.forEach { option ->
                    FilterChip(
                        selected = searchMode == option,
                        onClick = {
                            searchModeName = option.name
                            focusManager.clearFocus()
                        },
                        label = { Text(option.displayName) },
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                stateDescription = if (searchMode == option) "已选择" else "未选择"
                            },
                    )
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            label = { Text("收藏 ${favoriteIds.size}") },
                            leadingIcon = {
                                Icon(
                                    if (favoritesOnly) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = null,
                                )
                            },
                            modifier = Modifier.semantics {
                                stateDescription = if (favoritesOnly) "仅显示收藏" else "显示全部"
                            },
                        )
                    }
                    item {
                        FilterChip(
                            selected = category == null,
                            onClick = { categoryName = null },
                            label = { Text("全部 (${reactions.size})") },
                        )
                    }
                    items(ReactionCategory.entries) { option ->
                        FilterChip(
                            selected = category == option,
                            onClick = { categoryName = option.name },
                            label = { Text(option.displayName) },
                        )
                    }
                }
            }
            item {
                Text(
                    "当前显示 ${filtered.size} 条 · ${searchMode.displayName}" +
                        if (favoritesOnly) " · 仅收藏" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (reactions.isNotEmpty() && elements.isEmpty()) {
                item {
                    Text(
                        "摩尔质量暂不可用：反应页尚未获得元素原子量数据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (filtered.isEmpty()) {
                item {
                    ReactionEmptyState(emptyCopy)
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    ReactionCard(
                        entry = entry,
                        elements = elements,
                        favorite = entry.id in favoriteIds,
                        onToggleFavorite = { onToggleFavorite(entry.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReactionCard(
    entry: ReactionEntry,
    elements: List<Element>,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
) {
    val balanceResult = remember(entry.equation) {
        EquationBalancer.balance(entry.equation)
    }
    val balanceError = reactionEquationError(balanceResult)
    val speciesMasses = remember(balanceResult, elements) {
        balanceResult.getOrNull()
            ?.let { reactionSpeciesMassRows(it, elements) }
            .orEmpty()
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            0.8.dp,
            entry.category.color.copy(alpha = 0.34f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(entry.category.color, CircleShape),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    entry.category.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = entry.category.color,
                )
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.semantics {
                        stateDescription = if (favorite) "已收藏" else "未收藏"
                    },
                ) {
                    Icon(
                        if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (favorite) {
                            "取消收藏${entry.title}"
                        } else {
                            "收藏${entry.title}"
                        },
                        tint = if (favorite) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "方程式",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                entry.equation,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            if (balanceError != null) {
                Text(
                    "方程解析失败：$balanceError",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (speciesMasses.isNotEmpty()) {
                ReactionSpeciesMassBlock(speciesMasses)
            }
            if (entry.conditions.isNotBlank()) Text("条件：${entry.conditions}", style = MaterialTheme.typography.bodySmall)
            if (entry.note.isNotBlank()) {
                Text(
                    entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ReactionSpeciesMassBlock(rows: List<ReactionSpeciesMassRow>) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            "平衡后计量",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        ReactionSpeciesSide.entries.forEach { side ->
            val sideRows = rows.filter { it.side == side }
            if (sideRows.isNotEmpty()) {
                Text(
                    side.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                sideRows.forEachIndexed { index, row ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            row.species.display(row.coefficient),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            reactionSpeciesMassText(row),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (row.molarMass == null) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReactionEmptyState(copy: ReactionEmptyCopy) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(copy.title, style = MaterialTheme.typography.titleSmall)
        Text(
            copy.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal enum class ReactionSpeciesSide(val displayName: String) {
    REACTANT("反应物"),
    PRODUCT("生成物"),
}

internal data class ReactionSpeciesMassRow(
    val side: ReactionSpeciesSide,
    val coefficient: Int,
    val species: ParsedSpecies,
    val molarMass: MolarMassResult?,
    val error: String?,
) {
    val coefficientMassMin: Double
        get() = (molarMass?.massMin ?: 0.0) * coefficient

    val coefficientMassMax: Double
        get() = (molarMass?.massMax ?: 0.0) * coefficient
}

internal data class ReactionEmptyCopy(
    val title: String,
    val message: String,
)

internal fun reactionEquationError(balanceResult: Result<BalancedEquation>): String? {
    val failure = balanceResult.exceptionOrNull() ?: return null
    return failure.message?.takeIf { it.isNotBlank() }
        ?: "无法确定方程中的物质或系数"
}

internal fun reactionSearchResults(
    reactions: List<ReactionEntry>,
    query: String,
    searchMode: ReactionSearchMode,
    category: ReactionCategory?,
    favoriteIds: Set<String>,
    favoritesOnly: Boolean,
): List<ReactionEntry> {
    val searched = ReactionSearch.search(
        entries = reactions,
        query = query,
        mode = searchMode,
        category = category,
    )
    return if (favoritesOnly) {
        searched.filter { it.id in favoriteIds }
    } else {
        searched
    }
}

internal fun reactionEmptyCopy(
    hasEntries: Boolean,
    query: String,
    searchMode: ReactionSearchMode,
    categoryLabel: String?,
    favoritesOnly: Boolean,
    loadError: String? = null,
): ReactionEmptyCopy {
    val normalizedLoadError = loadError?.trim()?.takeIf(String::isNotEmpty)
    if (!hasEntries) {
        if (normalizedLoadError != null) {
            return ReactionEmptyCopy(
                title = "反应数据加载失败",
                message = "未能读取反应数据：$normalizedLoadError。请稍后重试。",
            )
        }
        return ReactionEmptyCopy(
            title = "反应库暂无记录",
            message = "当前数据源没有可用的反应记录。",
        )
    }

    val trimmedQuery = query.trim()
    val categoryPrefix = categoryLabel?.let { "“$it”分类的" } ?: ""
    return when {
        favoritesOnly && trimmedQuery.isEmpty() -> ReactionEmptyCopy(
            title = "没有匹配的收藏",
            message = "在${categoryPrefix}“${searchMode.displayName}”检索中尚未收藏反应。",
        )

        favoritesOnly -> ReactionEmptyCopy(
            title = "收藏中没有匹配项",
            message = "在“${searchMode.displayName}”中，已收藏反应没有匹配“$trimmedQuery”。",
        )

        trimmedQuery.isNotEmpty() -> ReactionEmptyCopy(
            title = "没有匹配的反应",
            message = "在${categoryPrefix}“${searchMode.displayName}”中未找到“$trimmedQuery”。",
        )

        else -> ReactionEmptyCopy(
            title = "当前范围暂无反应",
            message = "请更换分类或切换检索范围。",
        )
    }
}

internal fun reactionSpeciesMassRows(
    equation: BalancedEquation,
    elements: List<Element>,
): List<ReactionSpeciesMassRow> {
    if (elements.isEmpty()) return emptyList()

    val reactants = equation.reactants.zip(equation.reactantCoefficients).map { (species, coefficient) ->
        reactionSpeciesMassRow(ReactionSpeciesSide.REACTANT, species, coefficient, elements)
    }
    val products = equation.products.zip(equation.productCoefficients).map { (species, coefficient) ->
        reactionSpeciesMassRow(ReactionSpeciesSide.PRODUCT, species, coefficient, elements)
    }
    return reactants + products
}

private fun reactionSpeciesMassRow(
    side: ReactionSpeciesSide,
    species: ParsedSpecies,
    coefficient: Int,
    elements: List<Element>,
): ReactionSpeciesMassRow {
    if (species.isElectron) {
        return ReactionSpeciesMassRow(
            side = side,
            coefficient = coefficient,
            species = species,
            molarMass = null,
            error = "电子不计算摩尔质量",
        )
    }
    val result = MolarMassCalculator.calculate(species.formula, elements)
    return ReactionSpeciesMassRow(
        side = side,
        coefficient = coefficient,
        species = species,
        molarMass = result.getOrNull(),
        error = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
            ?: result.exceptionOrNull()?.let { "化学式无法用于摩尔质量计算" },
    )
}

internal fun reactionSpeciesMassText(row: ReactionSpeciesMassRow): String {
    val mass = row.molarMass
        ?: return "摩尔质量不可用：${row.error ?: "缺少可靠原子量"}"
    val base = formatReactionMassRange(mass.massMin, mass.massMax)
    val coefficientMass = formatReactionMassRange(
        row.coefficientMassMin,
        row.coefficientMassMax,
    )
    val approximate = if (mass.isApproximateMass) "（约）" else ""
    return if (row.coefficient == 1) {
        "$approximate M = $base g/mol"
    } else {
        "$approximate M = $base g/mol · 按系数计 ${row.coefficient} × M = $coefficientMass g/mol"
    }
}

private fun formatReactionMassRange(min: Double, max: Double): String {
    val minimum = String.format(Locale.ROOT, "%.3f", min)
    return if (abs(max - min) > 1e-9) {
        "$minimum–${String.format(Locale.ROOT, "%.3f", max)}"
    } else {
        minimum
    }
}

private val ReactionCategory.color
    get() = when (this) {
        ReactionCategory.SYNTHESIS -> androidx.compose.ui.graphics.Color(0xFF16715B)
        ReactionCategory.DECOMPOSITION -> androidx.compose.ui.graphics.Color(0xFF9A4A42)
        ReactionCategory.SINGLE_DISPLACEMENT -> androidx.compose.ui.graphics.Color(0xFF42629B)
        ReactionCategory.DOUBLE_DISPLACEMENT -> androidx.compose.ui.graphics.Color(0xFF7A4E9B)
        ReactionCategory.COMBUSTION -> androidx.compose.ui.graphics.Color(0xFFB65E1F)
        ReactionCategory.ACID_BASE -> androidx.compose.ui.graphics.Color(0xFF317681)
        ReactionCategory.REDOX -> androidx.compose.ui.graphics.Color(0xFF9B5B1D)
        ReactionCategory.ADDITION -> androidx.compose.ui.graphics.Color(0xFF40629C)
        ReactionCategory.SUBSTITUTION -> androidx.compose.ui.graphics.Color(0xFF6F518E)
        ReactionCategory.ELIMINATION -> androidx.compose.ui.graphics.Color(0xFF8C4E72)
        ReactionCategory.ESTERIFICATION -> androidx.compose.ui.graphics.Color(0xFF8A5A28)
        ReactionCategory.HYDROLYSIS -> androidx.compose.ui.graphics.Color(0xFF317475)
        ReactionCategory.POLYMERIZATION -> androidx.compose.ui.graphics.Color(0xFF53639D)
        ReactionCategory.PRECIPITATION -> androidx.compose.ui.graphics.Color(0xFF4F7183)
    }

@Composable
private fun EquationBalancerTool(focusManager: FocusManager) {
    var input by rememberSaveable(key = REACTION_BALANCER_INPUT_SAVE_KEY) {
        mutableStateOf("Fe + O2 -> Fe2O3")
    }
    var output by rememberSaveable(key = REACTION_BALANCER_OUTPUT_SAVE_KEY) {
        mutableStateOf<String?>(null)
    }
    var error by rememberSaveable(key = REACTION_BALANCER_ERROR_SAVE_KEY) {
        mutableStateOf<String?>(null)
    }

    fun balance() {
        val result = EquationBalancer.balance(input)
        result.onSuccess {
            output = EquationBalancer.formatEquation(it)
            error = null
        }.onFailure {
            output = null
            error = it.message ?: "无法配平该方程"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.46f),
            ) {
                Column(
                    modifier = Modifier.padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text("通用方程配平", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "输入反应物与生成物，支持括号、水合物、离子电荷和常见箭头。只输出数学上满足守恒的合法解。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    output = null
                    error = null
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                label = { Text("化学方程式") },
                placeholder = { Text("例如 Fe + O2 -> Fe2O3") },
                isError = error != null,
                supportingText = error?.let { message -> { Text(message) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        balance()
                        focusManager.clearFocus()
                    },
                ),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        balance()
                        focusManager.clearFocus()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("配平")
                }
                OutlinedButton(
                    onClick = {
                        input = ""
                        output = null
                        error = null
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("清空")
                }
            }
        }
        if (output != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("已配平", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(output!!, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "系数已约至最小正整数。配平器不会推断未给出的产物、条件或反应机理。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item {
            Text(
                "示例：C3H8 + O2 -> CO2 + H2O、Cu + 2Fe^3+ -> Cu^2+ + 2Fe^2+",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GlossaryBrowser(
    entries: List<GlossaryEntry>,
    loadError: String?,
) {
    var query by rememberSaveable(key = REACTION_GLOSSARY_QUERY_SAVE_KEY) {
        mutableStateOf("")
    }
    val normalizedLoadError = loadError?.trim()?.takeIf(String::isNotEmpty)
    val normalized = query.trim().lowercase()
    val filtered = remember(entries, normalized) {
        entries.filter {
            normalized.isEmpty() ||
                it.termZh.lowercase().contains(normalized) ||
                it.termEn.lowercase().contains(normalized) ||
                it.definition.lowercase().contains(normalized)
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            singleLine = true,
            label = { Text("检索术语、英文或定义") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "清除搜索")
                    }
                }
            },
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                if (entries.isEmpty() && normalizedLoadError != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            "术语数据加载失败：$normalizedLoadError。请稍后重试。",
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                } else {
                    Text(
                        if (entries.isEmpty()) {
                            "术语数据为空，未提供可检索条目。"
                        } else {
                            "${filtered.size} 条术语，按中英文名称和定义即时全文检索。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(filtered, key = { it.termEn }) { term ->
                GlossaryCard(term)
            }
        }
    }
}

@Composable
private fun GlossaryCard(term: GlossaryEntry) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(9.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                term.domain.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                "${term.termZh} · ${term.termEn}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(term.definition, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

internal interface ReactionFavoriteStorage {
    fun readFavoriteIds(): Set<String>
    fun writeFavoriteIds(ids: Set<String>)
}

internal class ReactionFavoriteRepository(
    private val storage: ReactionFavoriteStorage,
) {
    fun load(): List<String> =
        storage.readFavoriteIds()
            .asSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
            .sorted()
            .toList()

    fun toggle(id: String, currentIds: Collection<String>): List<String> {
        val normalizedId = id.trim()
        require(normalizedId.isNotEmpty()) { "反应标识不能为空" }
        val updated = currentIds
            .asSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .toMutableSet()
            .apply {
                if (!remove(normalizedId)) add(normalizedId)
            }
        storage.writeFavoriteIds(updated)
        return updated.sorted()
    }
}

private class SharedPreferencesReactionFavoriteStorage(
    context: Context,
) : ReactionFavoriteStorage {
    private val preferences: SharedPreferences = context.getSharedPreferences(
        REACTION_PREFERENCES_FILE,
        Context.MODE_PRIVATE,
    )

    override fun readFavoriteIds(): Set<String> =
        preferences.getStringSet(REACTION_FAVORITES_PREFERENCE_KEY, emptySet())
            .orEmpty()
            .toSet()

    override fun writeFavoriteIds(ids: Set<String>) {
        preferences.edit()
            .putStringSet(REACTION_FAVORITES_PREFERENCE_KEY, ids.toSet())
            .apply()
    }
}

private const val REACTION_PREFERENCES_FILE = "reaction_tools"
private const val REACTION_FAVORITES_PREFERENCE_KEY = "favorite_reaction_ids"
private const val REACTION_MODE_SAVE_KEY = "reaction_tools_mode_v1"
private const val REACTION_FAVORITES_SAVE_KEY = "reaction_tools_favorites_v1"
private const val REACTION_QUERY_SAVE_KEY = "reaction_library_query_v1"
private const val REACTION_CATEGORY_SAVE_KEY = "reaction_library_category_v1"
private const val REACTION_SEARCH_MODE_SAVE_KEY = "reaction_library_search_mode_v1"
private const val REACTION_FAVORITES_ONLY_SAVE_KEY = "reaction_library_favorites_only_v1"
private const val REACTION_BALANCER_INPUT_SAVE_KEY = "reaction_balancer_input_v1"
private const val REACTION_BALANCER_OUTPUT_SAVE_KEY = "reaction_balancer_output_v1"
private const val REACTION_BALANCER_ERROR_SAVE_KEY = "reaction_balancer_error_v1"
private const val REACTION_GLOSSARY_QUERY_SAVE_KEY = "reaction_glossary_query_v1"

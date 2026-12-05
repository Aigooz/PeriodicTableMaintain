package io.github.periodictable.maintain.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.data.ChemistryReferenceData
import io.github.periodictable.maintain.data.EquationBalancer
import io.github.periodictable.maintain.data.GlossaryEntry
import io.github.periodictable.maintain.data.ReactionCategory
import io.github.periodictable.maintain.data.ReactionEntry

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
) {
    var mode by rememberSaveable { mutableStateOf(ReactionToolMode.REACTIONS) }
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
            ReactionToolMode.REACTIONS -> ReactionLibrary(data.reactions)
            ReactionToolMode.BALANCER -> EquationBalancerTool(focusManager)
            ReactionToolMode.GLOSSARY -> GlossaryBrowser(data.glossary)
        }
    }
}

@Composable
private fun ReactionLibrary(reactions: List<ReactionEntry>) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<ReactionCategory?>(null) }
    val normalized = query.trim().lowercase()
    val filtered = remember(reactions, normalized, category) {
        reactions
            .filter { category == null || it.category == category }
            .filter {
                normalized.isEmpty() ||
                    it.title.lowercase().contains(normalized) ||
                    it.equation.lowercase().contains(normalized) ||
                    it.conditions.lowercase().contains(normalized) ||
                    it.note.lowercase().contains(normalized)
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
            label = { Text("检索反应、方程式或条件") },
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
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        FilterChip(
                            selected = category == null,
                            onClick = { category = null },
                            label = { Text("全部 (${reactions.size})") },
                        )
                    }
                    items(ReactionCategory.entries) { option ->
                        FilterChip(
                            selected = category == option,
                            onClick = { category = option },
                            label = { Text(option.displayName) },
                        )
                    }
                }
            }
            item {
                Text(
                    "当前显示 ${filtered.size} 条。分类库为可追溯的常用样本；任意合法方程式请用配平器。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(filtered, key = { it.id }) { entry ->
                ReactionCard(entry)
            }
        }
    }
}

@Composable
private fun ReactionCard(entry: ReactionEntry) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(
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
            }
            Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.64f),
            ) {
                Text(
                    entry.equation,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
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
    var input by rememberSaveable { mutableStateOf("Fe + O2 -> Fe2O3") }
    var output by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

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
private fun GlossaryBrowser(entries: List<GlossaryEntry>) {
    var query by rememberSaveable { mutableStateOf("") }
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
                Text(
                    "${filtered.size} 条术语，按中英文名称和定义即时全文检索。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

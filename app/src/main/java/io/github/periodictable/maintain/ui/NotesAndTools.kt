package io.github.periodictable.maintain.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.BuildConfig
import io.github.periodictable.maintain.data.ChemicalGlossary
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.SavedNote
import io.github.periodictable.maintain.data.MolarMassResult
import io.github.periodictable.maintain.data.MolarMassCalculator
import io.github.periodictable.maintain.data.UserDataLimits
import io.github.periodictable.maintain.update.UpdatePhase
import io.github.periodictable.maintain.update.UpdateUiState
import io.github.periodictable.maintain.update.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
@Composable
fun NoteEditorScreen(
    element: Element,
    text: String,
    saving: Boolean,
    error: String?,
    errorIsLoadFailure: Boolean = false,
    loading: Boolean = false,
    loadFailed: Boolean = false,
    hadContent: Boolean = false,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    onRetryLoad: () -> Unit = {},
) {
    var confirmDelete by rememberSaveable(key = NOTE_CONFIRM_DELETE_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    Scaffold(
        modifier = Modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "${element.nameZh} · 笔记",
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !saving) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "笔记只保存在本机数据库，不会写入日志或上传。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    enabled = !saving && !loading && !loadFailed,
                    isError = error != null && !errorIsLoadFailure,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp)
                        .semantics {
                            val message = error
                            if (message != null && !errorIsLoadFailure) {
                                this.error(message)
                            }
                        },
                    label = { Text("内容") },
                    placeholder = {
                        Text(
                            when {
                                loading -> "正在读取本机笔记…"
                                loadFailed -> "读取失败，重试后才能编辑"
                                else -> "例如：记忆要点、实验现象…"
                            },
                        )
                    },
                    supportingText = {
                        Text(
                            when {
                                text.length > UserDataLimits.MAX_NOTE_LENGTH ->
                                    "${text.length} 个 UTF-16 单元；旧笔记保留完整，删减到 " +
                                        "${UserDataLimits.MAX_NOTE_LENGTH} 以内后才可保存"
                                text.length == UserDataLimits.MAX_NOTE_LENGTH ->
                                    "已达到 ${UserDataLimits.MAX_NOTE_LENGTH} 字符上限"
                                else -> "${text.length} / ${UserDataLimits.MAX_NOTE_LENGTH}"
                            },
                        )
                    },
                    shape = RoundedCornerShape(8.dp),
                )
            }
            if (loadFailed) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "为避免覆盖原有笔记，读取成功前不会启用保存。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        OutlinedButton(
                            onClick = onRetryLoad,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Text("重试读取")
                        }
                    }
                }
            }
            if (loading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            "正在读取本机笔记，请稍候…",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onSave,
                        enabled = text.isNotBlank() &&
                            text.length <= UserDataLimits.MAX_NOTE_LENGTH &&
                            !saving &&
                            !loading &&
                            !loadFailed,
                    ) {
                        Text(if (saving) "保存中…" else "保存")
                    }
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        enabled = (text.isNotBlank() || hadContent) && !saving && !loading && !loadFailed,
                    ) {
                        Text("清空")
                    }
                }
            }
            if (error != null) {
                item {
                    if (errorIsLoadFailure) {
                        Text(
                            error,
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            error,
                            modifier = Modifier.semantics {
                                error(error)
                                liveRegion = LiveRegionMode.Polite
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("清空这条笔记？") },
            text = { Text("清空后不能撤销，只会删除本机保存的这条笔记。") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text("清空笔记")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmDelete = false }) {
                    Text("取消")
                }
            },
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CompareScreen(
    selected: List<Element>,
    allElements: List<Element>,
    onAdd: (Element) -> Unit,
    onRemove: (Element) -> Unit,
    onBack: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "元素对比",
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedButton(onClick = onBack) { Text("完成") }
            }
        }
        item {
            Text(
                "最多同时比较 4 个元素。分类、原子量、电子排布等字段来自同一离线数据集。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Card(shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("已选择 ${selected.size}/4", fontWeight = FontWeight.SemiBold)
                    selected.forEach { element ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${element.atomicNumber} · ${element.nameZh} (${element.symbol})",
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = { onRemove(element) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 12.dp,
                                    vertical = 8.dp,
                                ),
                            ) {
                                Text("移除")
                            }
                        }
                    }
                }
            }
        }
        if (selected.size >= 2) {
            item {
                Card(shape = RoundedCornerShape(8.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("对比维度", fontWeight = FontWeight.SemiBold)
                        CompareRow("原子序数", selected.map { it.atomicNumber.toString() })
                        CompareRow("相对原子质量", selected.map { it.atomicMass })
                        CompareRow("周期 / 族", selected.map { "${it.period}/${it.group ?: "—"}" })
                        CompareRow("电子排布", selected.map { it.electronConfiguration })
                        CompareRow("分类", selected.map { it.category.displayName })
                    }
                }
            }
        } else {
            item {
                Text("至少选择两个元素后才能看到对比结果。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { Text("可选元素", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        items(allElements.filter { it !in selected }, key = { it.atomicNumber }) { element ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${element.atomicNumber} · ${element.symbol} · ${element.nameZh}",
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = { onAdd(element) },
                        enabled = selected.size < 4,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 12.dp,
                            vertical = 8.dp,
                        ),
                    ) {
                        Text("加入")
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareRow(label: String, values: List<String>) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(modifier = Modifier.weight(1.5f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            values.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AboutPrivacyScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    tableForm: PeriodicTableForm = PeriodicTableForm.IUPAC,
    onTableFormChange: (PeriodicTableForm) -> Unit = {},
    cellMetric: ElementCellMetric = ElementCellMetric.NONE,
    onCellMetricChange: (ElementCellMetric) -> Unit = {},
    tableZoom: Float = PeriodicTablePreferences.DEFAULT_ZOOM,
    onTableZoomChange: (Float) -> Unit = {},
    lanthanidesExpanded: Boolean = true,
    actinidesExpanded: Boolean = true,
    onLanthanidesExpandedChange: (Boolean) -> Unit = {},
    onActinidesExpandedChange: (Boolean) -> Unit = {},
    onOpenIsotopes: () -> Unit = {},
    onOpenReferenceTables: () -> Unit = {},
    onOpenReactions: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    updateState: UpdateUiState = UpdateUiState(),
    onCheckForUpdate: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onCancelUpdateDownload: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onOpenGitHub: () -> Unit = {},
    recovering: Boolean = false,
    onExportData: () -> Unit = {},
    onImportData: () -> Unit = {},
    onRecover: () -> Unit = {},
    onBack: () -> Unit,
) {
    var confirmRecovery by rememberSaveable(key = SETTINGS_CONFIRM_RECOVERY_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var showPrivacy by rememberSaveable(key = SETTINGS_SHOW_PRIVACY_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var showDocuments by rememberSaveable(key = SETTINGS_SHOW_DOCUMENTS_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var confirmImport by rememberSaveable(key = SETTINGS_CONFIRM_IMPORT_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var metricMenuExpanded by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var tableSettingsExpanded by rememberSaveable(key = SETTINGS_TABLE_EXPANDED_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var toolsExpanded by rememberSaveable(key = SETTINGS_TOOLS_EXPANDED_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var showGlossary by rememberSaveable(key = SETTINGS_SHOW_GLOSSARY_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var displayedTableZoom by rememberSaveable(key = SETTINGS_TABLE_ZOOM_SAVE_KEY) {
        mutableFloatStateOf(
            tableZoom.coerceIn(
                PeriodicTablePreferences.MIN_ZOOM,
                PeriodicTablePreferences.MAX_ZOOM,
            ),
        )
    }
    LaunchedEffect(tableZoom) {
        displayedTableZoom = tableZoom.coerceIn(
            PeriodicTablePreferences.MIN_ZOOM,
            PeriodicTablePreferences.MAX_ZOOM,
        )
    }
    if (showGlossary) {
        ChemicalGlossaryScreen(onBack = { showGlossary = false })
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        SettingsTopBar(onBack = onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                horizontal = AppVisualTokens.PageGutter,
                vertical = 10.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                SettingsSectionCard(
                    title = "周期表",
                    subtitle = "${tableForm.displayName} · ${cellMetric.displayName}",
                    accent = MaterialTheme.colorScheme.primary,
                    expanded = tableSettingsExpanded,
                    onExpandedChange = { tableSettingsExpanded = it },
                ) {
                    SettingsFieldLabel("表格形式")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        PeriodicTableForm.entries.forEachIndexed { index, option ->
                            if (index > 0) {
                                Box(
                                    Modifier
                                        .width(1.dp)
                                        .height(28.dp)
                                        .align(Alignment.CenterVertically)
                                        .background(
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        ),
                                )
                            }
                            TableFormChoice(
                                option = option,
                                selected = tableForm == option,
                                onClick = { onTableFormChange(option) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    SettingsDivider()
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { metricMenuExpanded = true }
                                .semantics {
                                    stateDescription = "当前显示${cellMetric.displayName}"
                                }
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text("元素格数据", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    cellMetric.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = "选择元素格显示内容",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = metricMenuExpanded,
                            onDismissRequest = { metricMenuExpanded = false },
                        ) {
                            ElementCellMetric.entries.forEach { option ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(option.displayName) },
                                    onClick = {
                                        onCellMetricChange(option)
                                        metricMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    SettingsDivider()
                    SettingsSliderRow(
                        title = "表格缩放",
                        supporting = "调整周期表的默认显示比例",
                        value = displayedTableZoom,
                        valueRange = PeriodicTablePreferences.MIN_ZOOM..
                            PeriodicTablePreferences.MAX_ZOOM,
                        steps = 5,
                        valueLabel = "${(displayedTableZoom * 100).toInt()}%",
                        onValueChange = { value ->
                            displayedTableZoom = value
                            onTableZoomChange(value)
                        },
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "镧系分组",
                        supporting = "57–71 号元素",
                        checked = lanthanidesExpanded,
                        onCheckedChange = onLanthanidesExpandedChange,
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "锕系分组",
                        supporting = "89–103 号元素",
                        checked = actinidesExpanded,
                        onCheckedChange = onActinidesExpandedChange,
                    )
                }
            }
            item {
                SettingsSectionCard(
                    title = "化学工具",
                    subtitle = "同位素 · 图表 · 反应 · 计算",
                    accent = MaterialTheme.colorScheme.secondary,
                    expanded = toolsExpanded,
                    onExpandedChange = { toolsExpanded = it },
                ) {
                    SettingsToolTile("同位素搜索", Icons.Default.Science, onOpenIsotopes)
                    SettingsDivider()
                    SettingsToolTile("实用图表", Icons.Default.TableChart, onOpenReferenceTables)
                    SettingsDivider()
                    SettingsToolTile(
                        "化学反应",
                        Icons.AutoMirrored.Filled.MenuBook,
                        onOpenReactions,
                    )
                    SettingsDivider()
                    SettingsToolTile(
                        "化学术语词典",
                        Icons.Default.Search,
                        onClick = { showGlossary = true },
                    )
                    SettingsDivider()
                    SettingsToolTile("摩尔计算", Icons.Default.Calculate, onOpenCalculator)
                }
            }
            item {
                SettingsSectionCard(
                    title = "外观",
                    subtitle = "跟随系统或指定明暗主题",
                    accent = MaterialTheme.colorScheme.tertiary,
                ) {
                    SettingsFieldLabel("主题模式")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            if (index > 0) {
                                Box(
                                    Modifier
                                        .width(1.dp)
                                        .height(28.dp)
                                        .align(Alignment.CenterVertically)
                                        .background(
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        ),
                                )
                            }
                            SettingsChoice(
                                label = when (mode) {
                                    ThemeMode.SYSTEM -> "跟随系统"
                                    ThemeMode.LIGHT -> "浅色"
                                    ThemeMode.DARK -> "深色"
                                },
                                selected = themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                contentDescription = "主题：${themeModeLabel(mode)}",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            item {
                SettingsSectionCard(
                    title = "数据与隐私",
                    subtitle = "离线数据 · 权限说明 · 本机备份",
                    accent = MaterialTheme.colorScheme.tertiary,
                ) {
                    Text(
                        "数据默认保存在本机，可主动导出或恢复备份。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SettingsPrimaryAction(
                        label = "导出备份",
                        icon = Icons.Default.Download,
                        onClick = onExportData,
                        enabled = !recovering,
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        label = "导入备份",
                        icon = Icons.Default.Upload,
                        onClick = { confirmImport = true },
                        enabled = !recovering,
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        label = "隐私说明",
                        icon = Icons.Default.Lock,
                        onClick = { showPrivacy = true },
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        label = "来源与许可",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        onClick = { showDocuments = true },
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        label = if (recovering) "正在重置本机数据" else "重置本机数据",
                        icon = Icons.Default.Refresh,
                        onClick = { confirmRecovery = true },
                        enabled = !recovering,
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
            item {
                UpdateSettingsPanel(
                    state = updateState,
                    onCheckForUpdate = onCheckForUpdate,
                    onDownloadUpdate = onDownloadUpdate,
                    onCancelUpdateDownload = onCancelUpdateDownload,
                    onInstallUpdate = onInstallUpdate,
                    onOpenGitHub = onOpenGitHub,
                )
            }
            item {
                Text(
                    "元素周期表维护版 ${BuildConfig.VERSION_NAME}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
    if (confirmRecovery) {
        AlertDialog(
            onDismissRequest = { confirmRecovery = false },
            title = { Text("重置全部本机用户数据？") },
            text = { Text("这会删除收藏、笔记和外观偏好，无法撤销。元素主表数据不受影响。") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmRecovery = false
                        onRecover()
                    },
                ) {
                    Text("确认重置")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmRecovery = false }) {
                    Text("取消")
                }
            },
        )
    }
    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text("导入并替换本机数据？") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        "导入前会完整校验备份格式和取值范围。校验通过后，" +
                            "当前收藏、笔记和外观偏好会被备份内容替换；校验失败时现有数据不会改变。",
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmImport = false
                        onImportData()
                    },
                ) {
                    Text("选择备份并导入")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmImport = false }) {
                    Text("取消")
                }
            },
        )
    }
    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text("隐私说明") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("更新日期：2026-12-06", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "1. 应用离线可用，不收集设备使用数据。启动约 1.2 秒后会自动检查更新；若距" +
                            "上次成功检查不足 24 小时则跳过。用户主动点击“检查更新”时也会访问 " +
                            "GitHub API，读取 Aigooz/PeriodicTableMaintain 项目的发布信息。自动检查" +
                            "只读取版本信息，不会自动下载或安装更新；应用不包含广告、数据分析、" +
                            "故障上报或远程配置功能。",
                    )
                    Text("2. 收藏、笔记、主题与显示方式只存放在应用私有数据库。笔记内容不会写入系统日志。")
                    Text("3. 系统备份和设备迁移已关闭。用户可以主动通过系统文件选择器导出结构化备份文件；文件内容未由应用加密，接收方和存储位置由用户选择。")
                    Text("4. 导入备份前会校验格式、数量上限、元素范围和字段类型；校验失败不会改动现有数据。重置操作会删除本机收藏、笔记和外观偏好。")
                    Text(
                        "5. 开机广播权限用于恢复桌面小组件的每日刷新；网络权限只用于检查或下载更新；" +
                            "安装外部应用权限只在安装已完整下载并校验的更新包时请求。系统兼容组件" +
                            "还会声明仅供相同签名应用使用的内部动态广播权限。不申请外部存储、位置、" +
                            "相机、麦克风或后台服务权限。",
                    )
                    Text(
                        "6. 元素、同位素和物理性质来自公开科学数据快照；来源、许可边界和已知限制" +
                            "记录在应用附带的“数据来源”“第三方许可与使用边界”和“同位素数据审计”文档中。",
                    )
                    Text("7. 如需删除全部用户数据，可在“关于与隐私”中使用“重置本机用户数据”。卸载应用也会由 Android 删除其私有数据。")
                    Text(
                        "8. 更新文件保存在应用缓存目录。应用先核对更新清单中的应用标识、" +
                            "版本号、文件大小和完整性校验值，再交给系统安装程序执行签名与升级校验；" +
                            "系统会拒绝不同签名或包名的覆盖安装。",
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showPrivacy = false }) {
                    Text("关闭")
                }
            },
        )
    }
    if (showDocuments) {
        BundledDocumentsDialog(onDismiss = { showDocuments = false })
    }
}

@Composable
private fun ChemicalGlossaryScreen(
    onBack: () -> Unit,
) {
    var query by rememberSaveable(key = GLOSSARY_QUERY_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf("")
    }
    var selectedCategoryName by rememberSaveable(key = GLOSSARY_CATEGORY_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    val selectedCategory = selectedCategoryName?.let { savedName ->
        io.github.periodictable.maintain.data.ChemicalGlossaryCategory.entries
            .firstOrNull { it.name == savedName }
    }
    val matches = androidx.compose.runtime.remember(query, selectedCategory) {
        io.github.periodictable.maintain.data.searchChemicalGlossary(query)
            .filter { selectedCategory == null || it.category == selectedCategory }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        SettingsTopBar(
            onBack = onBack,
            title = "化学术语词典",
            subtitle = "中文释义 · English term",
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppVisualTokens.PageGutter, vertical = 8.dp),
            singleLine = true,
            leadingIcon = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            placeholder = {
                Text("搜索中文名、英文名、别名或释义")
            },
            trailingIcon = if (query.isNotBlank()) {
                {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            Icons.Default.Cancel,
                            contentDescription = "清除术语搜索",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = RoundedCornerShape(6.dp),
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                start = AppVisualTokens.PageGutter,
                end = AppVisualTokens.PageGutter,
                bottom = 8.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "glossary-category-all") {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategoryName = null },
                    label = { Text("全部领域") },
                )
            }
            items(
                items = io.github.periodictable.maintain.data.ChemicalGlossaryCategory.entries,
                key = { it.name },
            ) { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { selectedCategoryName = category.name },
                    label = { Text(category.displayName) },
                )
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = AppVisualTokens.PageGutter,
                end = AppVisualTokens.PageGutter,
                bottom = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            buildString {
                                append("${matches.size} 条术语")
                                selectedCategory?.let {
                                    append(" · ")
                                    append(it.displayName)
                                }
                                if (query.isNotBlank()) append(" · 已筛选")
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (query.isNotBlank() || selectedCategory != null) {
                            TextButton(
                                onClick = {
                                    query = ""
                                    selectedCategoryName = null
                                },
                            ) {
                                Text("清除筛选")
                            }
                        }
                    }
                }
            }
            if (matches.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                "没有匹配的术语",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "试试更短的关键词、英文名，或切换到“全部领域”。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            io.github.periodictable.maintain.data.ChemicalGlossaryCategory.entries.forEach { category ->
                val categoryEntries = matches.filter { it.category == category }
                if (categoryEntries.isNotEmpty()) {
                    item(key = "glossary-heading-${category.name}") {
                        Text(
                            category.displayName,
                            modifier = Modifier.padding(
                                start = 2.dp,
                                top = 5.dp,
                                bottom = 1.dp,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(categoryEntries, key = { it.id }) { entry ->
                        GlossaryEntryCard(entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlossaryEntryCard(
    entry: io.github.periodictable.maintain.data.ChemicalGlossaryEntry,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(7.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.5.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    entry.chineseName,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    entry.englishName,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.56f),
            ) {
                Text(
                    entry.category.displayName,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                entry.definition,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (entry.aliases.isNotEmpty()) {
                Text(
                    "别名：${entry.aliases.joinToString(" · ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsTopBar(
    onBack: () -> Unit,
    title: String = "设置",
    subtitle: String = "外观、工具与更新",
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppVisualTokens.HeaderHeight)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFD6A62E), Color(0xFF8B5A12)),
                            ),
                            RoundedCornerShape(6.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Au",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        title,
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            )
        }
    }
}

private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "跟随系统"
    ThemeMode.LIGHT -> "浅色"
    ThemeMode.DARK -> "深色"
}

@Composable
private fun SettingsFieldLabel(label: String) {
    Text(
        label,
        modifier = Modifier.padding(start = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 2.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    )
}

@Composable
private fun SettingsChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                } else {
                    Color.Transparent
                },
            )
            .semantics { this.contentDescription = contentDescription }
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Spacer(Modifier.width(2.dp))
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun TableFormChoice(
    option: PeriodicTableForm,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsChoice(
        label = option.controlLabel,
        selected = selected,
        onClick = onClick,
        contentDescription = "选择${option.displayName}",
        modifier = modifier,
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    supporting: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                role = Role.Switch,
            )
            .semantics {
                stateDescription = if (checked) "已开启" else "已关闭"
            }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                supporting,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun SettingsSliderRow(
    title: String,
    supporting: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                Text(
                    supporting,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            ) {
                Text(
                    valueLabel,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        androidx.compose.material3.Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
@Suppress("unused")
private fun LegacyTableFormChoice(
    option: PeriodicTableForm,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (selected) MaterialTheme.colorScheme.primary else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = modifier
            .widthIn(min = 132.dp)
            .heightIn(min = 94.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                },
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                option.controlLabel,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (selected) {
                Icon(
                    androidx.compose.material.icons.Icons.Default.Check,
                    contentDescription = "当前布局",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            val gap = 1.2.dp.toPx()
            val faint = accent.copy(alpha = 0.22f)
            when (option) {
                PeriodicTableForm.IUPAC -> {
                    val columns = 18
                    val rows = 9
                    val cellWidth = size.width / columns
                    val cellHeight = size.height / rows
                    repeat(7) { row ->
                        repeat(columns) { column ->
                            drawRoundRect(
                                color = if (
                                    row == 0 && (column == 0 || column == 17) ||
                                    row == 1 && (column == 0 || column == 1 || column == 16 || column == 17)
                                ) {
                                    faint
                                } else {
                                    accent.copy(alpha = 0.64f)
                                },
                                topLeft = androidx.compose.ui.geometry.Offset(
                                    column * cellWidth + gap,
                                    row * cellHeight + gap,
                                ),
                                size = androidx.compose.ui.geometry.Size(
                                    (cellWidth - gap * 2).coerceAtLeast(1f),
                                    (cellHeight - gap * 2).coerceAtLeast(1f),
                                ),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()),
                            )
                        }
                    }
                    listOf(7 to 2, 8 to 2).forEach { (row, start) ->
                        repeat(15) { index ->
                            drawRoundRect(
                                color = accent.copy(alpha = 0.48f),
                                topLeft = androidx.compose.ui.geometry.Offset(
                                    (start + index) * cellWidth + gap,
                                    row * cellHeight + gap,
                                ),
                                size = androidx.compose.ui.geometry.Size(
                                    (cellWidth - gap * 2).coerceAtLeast(1f),
                                    (cellHeight - gap * 2).coerceAtLeast(1f),
                                ),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()),
                            )
                        }
                    }
                }
                PeriodicTableForm.SHORT -> {
                    val columns = 10
                    val rows = 8
                    val cellWidth = size.width / columns
                    val cellHeight = size.height / rows
                    repeat(7) { row ->
                        repeat(columns) { column ->
                            drawRoundRect(
                                color = accent.copy(alpha = 0.62f),
                                topLeft = androidx.compose.ui.geometry.Offset(
                                    column * cellWidth + gap,
                                    row * cellHeight + gap,
                                ),
                                size = androidx.compose.ui.geometry.Size(
                                    (cellWidth - gap * 2).coerceAtLeast(1f),
                                    (cellHeight - gap * 2).coerceAtLeast(1f),
                                ),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()),
                            )
                        }
                    }
                    repeat(10) { index ->
                        drawRoundRect(
                            color = accent.copy(alpha = 0.42f),
                            topLeft = androidx.compose.ui.geometry.Offset(
                                index * cellWidth + gap,
                                7 * cellHeight + gap,
                            ),
                            size = androidx.compose.ui.geometry.Size(
                                (cellWidth - gap * 2).coerceAtLeast(1f),
                                (cellHeight - gap * 2).coerceAtLeast(1f),
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()),
                        )
                    }
                }
                PeriodicTableForm.GROUPED -> {
                    val rows = listOf(
                        0.16f to 0.32f,
                        0.38f to 0.55f,
                        0.61f to 0.82f,
                        0.84f to 0.98f,
                    )
                    rows.forEachIndexed { index, (top, bottom) ->
                        drawRoundRect(
                            color = accent.copy(alpha = 0.28f + index * 0.12f),
                            topLeft = androidx.compose.ui.geometry.Offset(
                                size.width * (0.04f + index * 0.035f),
                                size.height * top,
                            ),
                            size = androidx.compose.ui.geometry.Size(
                                size.width * (0.88f - index * 0.11f),
                                size.height * (bottom - top),
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                        )
                    }
                }
                PeriodicTableForm.LIST -> {
                    repeat(6) { index ->
                        drawRoundRect(
                            color = if (index == 0) {
                                accent.copy(alpha = 0.72f)
                            } else {
                                faint.copy(alpha = 0.52f)
                            },
                            topLeft = androidx.compose.ui.geometry.Offset(
                                2.dp.toPx() + index * 2.dp.toPx(),
                                index * size.height / 6f + gap,
                            ),
                            size = androidx.compose.ui.geometry.Size(
                                size.width - 4.dp.toPx() - index * 4.dp.toPx(),
                                size.height / 6f - gap * 2,
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                        )
                    }
                }
            }
        }
        Text(
            option.description,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    accent: Color,
    expanded: Boolean = true,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppVisualTokens.PanelRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onExpandedChange != null) {
                        Modifier
                            .clickable(
                                role = Role.Button,
                                onClickLabel = if (expanded) "收起$title" else "展开$title",
                            ) {
                                onExpandedChange(!expanded)
                            }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
            Column(
                Modifier.weight(1f).padding(start = 9.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onExpandedChange != null) {
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.graphicsLayer {
                        rotationZ = if (expanded) 180f else 0f
                    }.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (expanded) {
            SettingsDivider()
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsToolTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.secondary,
        )
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
        )
        Icon(
            Icons.Default.ExpandMore,
            contentDescription = null,
            modifier = Modifier
                .size(17.dp)
                .graphicsLayer { rotationZ = 270f },
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
        )
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            },
            maxLines = 1,
        )
    }
}

@Composable
private fun SettingsPrimaryAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
            tint = if (enabled) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            },
        )
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            },
            maxLines = 1,
        )
    }
}

@Composable
private fun UpdateSettingsPanel(
    state: UpdateUiState,
    onCheckForUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenGitHub: () -> Unit,
) {
    SettingsSectionCard(
        title = "软件更新",
        subtitle = "当前 ${state.currentVersionName.ifBlank { BuildConfig.VERSION_NAME }} · " +
            "版本号 ${state.currentVersionCode.takeIf { it > 0 } ?: BuildConfig.VERSION_CODE}",
        accent = MaterialTheme.colorScheme.primary,
    ) {
        if (state.latestVersionName.isNotBlank()) {
            val versionText = "最新版本 ${state.latestVersionName}" +
                state.releaseTag.takeIf { it.isNotBlank() }
                    ?.let { "（$it）" }
                    .orEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    versionText,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    updatePhaseLabel(state.phase),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.phase == UpdatePhase.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            SettingsDivider()
        }
        state.message?.let { message ->
            Text(
                message,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .padding(horizontal = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.phase == UpdatePhase.FAILED) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        when (state.phase) {
            UpdatePhase.CHECKING -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            UpdatePhase.DOWNLOADING -> {
                val fraction = if (state.totalBytes > 0) {
                    (state.downloadedBytes.toDouble() / state.totalBytes.toDouble())
                        .toFloat()
                        .coerceIn(0f, 1f)
                } else {
                    0f
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "${formatBytes(state.downloadedBytes)} / ${formatBytes(state.totalBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            UpdatePhase.VERIFYING,
            UpdatePhase.INSTALLING,
            -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            else -> Unit
        }
        if (state.releaseNotes.isNotBlank()) {
            Text(
                text = state.releaseNotes,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (updatePhaseHasPrimaryAction(state.phase)) {
            SettingsDivider()
            UpdatePrimaryAction(
                phase = state.phase,
                onCheckForUpdate = onCheckForUpdate,
                onDownloadUpdate = onDownloadUpdate,
                onInstallUpdate = onInstallUpdate,
                hasNewerVersion = state.latestVersionCode > state.currentVersionCode,
            )
        }
        if (state.phase == UpdatePhase.DOWNLOADING) {
            SettingsDivider()
            SettingsActionRow(
                label = "停止下载",
                icon = Icons.Default.Cancel,
                onClick = onCancelUpdateDownload,
            )
        }
        SettingsDivider()
        SettingsActionRow(
            label = "打开项目发布页",
            icon = Icons.AutoMirrored.Filled.OpenInNew,
            onClick = onOpenGitHub,
        )
        SettingsDivider()
        Text(
            "更新包只从指定项目发布页下载；下载完成后会核对应用标识、版本号、" +
                "文件大小和完整性校验值，再由系统执行签名校验与安装。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpdatePrimaryAction(
    phase: UpdatePhase,
    onCheckForUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    hasNewerVersion: Boolean,
) {
    when (phase) {
        UpdatePhase.AVAILABLE -> {
            SettingsPrimaryAction(
                label = "下载更新",
                icon = Icons.Default.Download,
                onClick = onDownloadUpdate,
            )
        }
        UpdatePhase.DOWNLOADING -> Unit
        UpdatePhase.READY_TO_INSTALL -> {
            SettingsPrimaryAction(
                label = "安装更新",
                icon = Icons.Default.SystemUpdate,
                onClick = onInstallUpdate,
            )
        }
        UpdatePhase.INSTALLING -> {
            SettingsPrimaryAction(
                label = "正在打开安装器",
                icon = Icons.Default.SystemUpdate,
                onClick = {},
                enabled = false,
            )
        }
        UpdatePhase.FAILED -> {
            if (hasNewerVersion) {
                SettingsPrimaryAction(
                    label = "重试下载",
                    icon = Icons.Default.Download,
                    onClick = onDownloadUpdate,
                )
            } else {
                SettingsPrimaryAction(
                    label = "重试检查",
                    icon = Icons.Default.Refresh,
                    onClick = onCheckForUpdate,
                )
            }
        }
        UpdatePhase.CHECKING,
        UpdatePhase.VERIFYING,
        -> Unit
        else -> {
            SettingsPrimaryAction(
                label = "检查更新",
                icon = Icons.Default.Refresh,
                onClick = onCheckForUpdate,
            )
        }
    }
}

private fun updatePhaseHasPrimaryAction(phase: UpdatePhase): Boolean =
    phase in setOf(
        UpdatePhase.IDLE,
        UpdatePhase.AVAILABLE,
        UpdatePhase.READY_TO_INSTALL,
        UpdatePhase.INSTALLING,
        UpdatePhase.UP_TO_DATE,
        UpdatePhase.FAILED,
    )

private fun updatePhaseLabel(phase: UpdatePhase): String = when (phase) {
    UpdatePhase.IDLE -> "可检查"
    UpdatePhase.CHECKING -> "检查中"
    UpdatePhase.AVAILABLE -> "可更新"
    UpdatePhase.DOWNLOADING -> "下载中"
    UpdatePhase.VERIFYING -> "校验中"
    UpdatePhase.READY_TO_INSTALL -> "待安装"
    UpdatePhase.INSTALLING -> "安装中"
    UpdatePhase.UP_TO_DATE -> "已是最新"
    UpdatePhase.FAILED -> "更新失败"
}

private data class BundledDocument(
    val label: String,
    val assetName: String,
)

private val bundledDocuments = listOf(
    BundledDocument("许可与边界", "THIRD_PARTY_NOTICES.md"),
    BundledDocument("数据来源", "DATA_SOURCES.md"),
    BundledDocument("同位素审计", "ISOTOPE_AUDIT.md"),
)

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun BundledDocumentsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var selectedDocumentIndex by rememberSaveable(key = SETTINGS_DOCUMENT_INDEX_SAVE_KEY) {
        androidx.compose.runtime.mutableIntStateOf(0)
    }
    var documentText by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    var documentError by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    var loading by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(true)
    }
    val selectedDocument = bundledDocuments[selectedDocumentIndex]
    LaunchedEffect(selectedDocument.assetName) {
        loading = true
        documentText = null
        documentError = null
        val result = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(selectedDocument.assetName).bufferedReader().use { it.readText() }
            }
        }
        result.onSuccess { documentText = it }
            .onFailure {
                documentError = "无法读取随包文档：${it.message ?: selectedDocument.assetName}"
            }
        loading = false
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("许可、来源与审计") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    bundledDocuments.forEachIndexed { index, document ->
                        FilterChip(
                            selected = selectedDocumentIndex == index,
                            onClick = { selectedDocumentIndex = index },
                            label = { Text(document.label) },
                        )
                    }
                }
                when {
                    loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Text("正在读取随包文档…")
                        }
                    }
                    documentError != null -> {
                        Text(
                            documentError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    else -> {
                        Text(
                            documentText.orEmpty(),
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("关闭")
            }
        },
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SavedScreen(
    favorites: List<Element>,
    notes: List<SavedNote>,
    elements: List<Element>,
    error: String? = null,
    loading: Boolean = false,
    recoveryAvailable: Boolean = false,
    recovering: Boolean = false,
    onOpenElement: (Element) -> Unit,
    onEditNote: (Int) -> Unit,
    onOpenCompare: () -> Unit,
    onRetry: () -> Unit = {},
    onRecover: () -> Unit = {},
    onBack: () -> Unit,
) {
    var confirmRecovery by rememberSaveable(key = SAVED_CONFIRM_RECOVERY_SAVE_KEY) {
        androidx.compose.runtime.mutableStateOf(false)
    }
        Column(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "收藏与笔记",
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedButton(onClick = onBack) { Text("返回") }
            }
        }
        item {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onOpenCompare) { Text("打开元素对比") }
                OutlinedButton(onClick = onBack) { Text("继续浏览") }
            }
        }
        item {
            Text("收藏元素", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        if (loading) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        "正在读取本机收藏与笔记…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (error != null) {
            item {
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            error,
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                            },
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        if (recoveryAvailable) {
                            Text(
                                "重置会删除本机收藏、笔记和外观偏好；元素主表数据不受影响。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            OutlinedButton(onClick = { confirmRecovery = true }, enabled = !recovering) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (recovering) "正在重置…" else "重置本机用户数据")
                            }
                        }
                    }
                }
            }
        }
        if (favorites.isEmpty() && error == null && !loading) {
            item { Text("还没有收藏。打开元素详情后点击星标。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(favorites, key = { "fav-${it.atomicNumber}" }) { element ->
                SavedElementRow(element = element, onClick = { onOpenElement(element) })
            }
        }
        item {
            Text("笔记", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        if (notes.isEmpty() && error == null && !loading) {
            item { Text("还没有笔记。笔记只保存在本机。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(notes, key = { "note-${it.elementNumber}" }) { note ->
                val element = elements.firstOrNull { it.atomicNumber == note.elementNumber }
                if (element != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${element.nameZh} (${element.symbol})", fontWeight = FontWeight.SemiBold)
                            Text(
                                note.text,
                                maxLines = 3,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(onClick = { onOpenElement(element) }) {
                                    Text("打开元素")
                                }
                                Button(onClick = { onEditNote(note.elementNumber) }) {
                                    Text("编辑笔记")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
        if (error != null) {
            OutlinedButton(
                onClick = onRetry,
                enabled = !loading && !recovering,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Text(if (loading) "正在重试…" else "重新读取")
            }
        }
    }
    if (confirmRecovery) {
        AlertDialog(
            onDismissRequest = { confirmRecovery = false },
            title = { Text("重置全部本机用户数据？") },
            text = { Text("这会删除收藏、笔记和外观偏好，无法撤销。元素主表数据不受影响。") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmRecovery = false
                        onRecover()
                    },
                ) {
                    Text("确认重置")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmRecovery = false }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun SavedElementRow(element: Element, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${element.atomicNumber} · ${element.symbol} · ${element.nameZh}",
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = onClick) { Text("查看") }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MolarMassScreen(
    formula: String,
    result: MolarMassResult?,
    error: String?,
    onFormulaChange: (String) -> Unit,
    onCalculate: () -> Unit,
    onBack: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "摩尔质量计算",
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedButton(onClick = onBack) { Text("返回") }
            }
        }
        item {
            Card(shape = RoundedCornerShape(8.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = formula,
                        onValueChange = { onFormulaChange(MolarMassCalculator.normalizeForInput(it)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                error?.let { this.error(it) }
                            },
                        isError = error != null,
                        label = { Text("化学式") },
                        placeholder = { Text("例如 Ca(OH)2 或 CuSO4·5H2O") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                onCalculate()
                                focusManager.clearFocus()
                            },
                        ),
                        textStyle = MaterialTheme.typography.bodyLarge,
                        supportingText = error?.let { message ->
                            {
                                Text(
                                    message,
                                    modifier = Modifier.semantics {
                                        liveRegion = LiveRegionMode.Polite
                                    },
                                )
                            }
                        },
                    )
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(onClick = onCalculate) { Text("计算") }
                        OutlinedButton(onClick = { onFormulaChange("H₂O") }) { Text("H₂O") }
                        OutlinedButton(onClick = { onFormulaChange("Ca(OH)₂") }) { Text("Ca(OH)₂") }
                    }
                }
            }
        }
        if (result != null) {
            item {
                Card(shape = RoundedCornerShape(8.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (result.hasMassRange) {
                            Text(
                                "%.4f – %.4f g/mol".format(
                                    java.util.Locale.ROOT,
                                    result.massMin,
                                    result.massMax,
                                ),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "区间按各元素的独立原子量范围逐项相加；若需更严格的统计区间，应结合同位素丰度进一步计算。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                "%.4f g/mol".format(java.util.Locale.ROOT, result.mass),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text("按标准原子量的近似值计算，结果不作为计量依据。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        result.atoms.forEach { (symbol, count) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(symbol)
                                Text("× ${formatAtomCount(count)}")
                            }
                        }
                    }
                }
            }
        }
        item {
            Text(
                "支持元素符号、整数或小数下标、圆括号、方括号和多个结晶水段；不支持电荷或结构式。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatAtomCount(count: Double): String =
    if (count == count.toLong().toDouble()) count.toLong().toString() else count.toString()

private const val NOTE_CONFIRM_DELETE_SAVE_KEY = "note_editor_confirm_delete_v1"
private const val SETTINGS_CONFIRM_RECOVERY_SAVE_KEY = "settings_confirm_recovery_v1"
private const val SETTINGS_SHOW_PRIVACY_SAVE_KEY = "settings_show_privacy_v1"
private const val SETTINGS_SHOW_DOCUMENTS_SAVE_KEY = "settings_show_documents_v1"
private const val SETTINGS_CONFIRM_IMPORT_SAVE_KEY = "settings_confirm_import_v1"
private const val SETTINGS_TABLE_EXPANDED_SAVE_KEY = "settings_table_expanded_v1"
private const val SETTINGS_TOOLS_EXPANDED_SAVE_KEY = "settings_tools_expanded_v1"
private const val SETTINGS_SHOW_GLOSSARY_SAVE_KEY = "settings_show_glossary_v1"
private const val SETTINGS_TABLE_ZOOM_SAVE_KEY = "settings_table_zoom_v1"
private const val SETTINGS_DOCUMENT_INDEX_SAVE_KEY = "settings_document_index_v1"
private const val SAVED_CONFIRM_RECOVERY_SAVE_KEY = "saved_confirm_recovery_v1"
private const val GLOSSARY_QUERY_SAVE_KEY = "chemical_glossary_query_v1"
private const val GLOSSARY_CATEGORY_SAVE_KEY = "chemical_glossary_category_v1"

package io.github.periodictable.maintain.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.BuildConfig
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
    var confirmDelete by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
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
    var confirmRecovery by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var showPrivacy by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var showDocuments by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var confirmImport by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "关于与隐私",
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = { showPrivacy = true }) { Text("查看隐私说明") }
                    OutlinedButton(onClick = onBack) { Text("返回") }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(8.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("维护版原则", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "默认离线：元素、同位素、图片和化学索引均随包提供；" +
                            "只有主动点击“检查更新”时才访问固定 GitHub Releases。",
                    )
                    Text(
                        "最小权限：网络权限只用于 GitHub 更新；安装权限只在用户确认安装" +
                            "已下载且校验通过的 APK 时使用。",
                    )
                    Text("不初始化 Firebase，不加载远程元素图片，不申请存储权限。")
                    Text("本地数据：收藏和笔记只写进应用私有 SQLite 数据库。")
                    Text("无广告、无分析 SDK、无可选遥测。")
                    Text("官方元素范围：仅 1–118；更高原子序数为假设研究内容，不混入正式表格。")
                    Text(
                        "维护版使用独立包名，不会直接读取原版 user_notes.db；" +
                            "旧笔记需先用工程内只读转换工具生成维护版备份。维护版收藏、笔记和" +
                            "外观偏好可经系统文件选择器导出为 JSON，也可在确认覆盖后导入。",
                    )
                }
            }
        }
        item {
            UpdateCard(
                state = updateState,
                onCheckForUpdate = onCheckForUpdate,
                onDownloadUpdate = onDownloadUpdate,
                onCancelUpdateDownload = onCancelUpdateDownload,
                onInstallUpdate = onInstallUpdate,
                onOpenGitHub = onOpenGitHub,
            )
        }
        item {
            Card(shape = RoundedCornerShape(8.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("外观", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "主题跟随系统，也可固定为浅色或深色。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = {
                                    Text(
                                        text = when (mode) {
                                            ThemeMode.SYSTEM -> "系统"
                                            ThemeMode.LIGHT -> "浅色"
                                            ThemeMode.DARK -> "深色"
                                        },
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(8.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("数据说明", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("元素名称、原子量和分类参考 IUPAC / CIAAW 公开数据；应用内 DATA_SOURCES.md 记录来源与边界。")
                    Text("同位素核素身份和稳定状态采用 NUBASE2020 快照；质量与半衰期优先使用 IAEA NuDat，并保留来源哈希和审计记录。")
                    Text("科学数据持续修订，应用不承诺适合计量、医疗、安全或商业决策。")
                    OutlinedButton(onClick = { showDocuments = true }) {
                        Text("查看许可与数据来源")
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(8.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("原始 APK 的已修复问题", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("• 移除启动远程检查、Firebase 和 297 条带 token 的图片 URL")
                    Text("• 移除旧式外部存储、WAKE_LOCK 和 FOREGROUND_SERVICE")
                    Text("• 网络权限仅用于用户主动触发的 GitHub Releases 更新")
                    Text("• 删除会打印用户笔记内容的日志")
                    Text("• 笔记从无主键表改为 element_number 唯一键 + 参数化 upsert")
                    Text("• 原安装来源常量自比较缺陷不再存在：维护版不依赖安装器渠道")
                    Text("• 同位素界面只显示清洗后的合法数值，拒绝异常质量与混合格式")
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(8.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("版本", fontWeight = FontWeight.SemiBold)
                    Text("Periodic Table Maintain ${BuildConfig.VERSION_NAME}")
                    Text("包名：${BuildConfig.APPLICATION_ID}")
                    Text("不包含原应用的签名、包名身份或 Firebase 配置。")
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(8.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("本机数据", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "重置会删除收藏、笔记和外观偏好，但不会影响元素与同位素数据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(onClick = onExportData, enabled = !recovering) {
                            Text("导出备份")
                        }
                        OutlinedButton(
                            onClick = { confirmImport = true },
                            enabled = !recovering,
                        ) {
                            Text("导入备份")
                        }
                    }
                    Text(
                        "备份文件包含收藏、笔记和外观偏好，可能含私人内容。请只保存到可信位置，不要上传给不可信服务。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { confirmRecovery = true },
                        enabled = !recovering,
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (recovering) "正在重置…" else "重置本机用户数据")
                    }
                }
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
                    Text("更新日期：2026-12-01", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "1. 默认离线、不收集遥测。只有用户点击“检查更新”时，应用才会访问固定仓库 " +
                            "Aigooz/PeriodicTableMaintain 的 GitHub Releases；不会自动轮询版本，" +
                            "也不包含广告、分析、崩溃上报或远程配置 SDK。",
                    )
                    Text("2. 收藏、笔记、主题与显示方式只存放在应用私有 SQLite 数据库。笔记内容不会写入系统日志。")
                    Text("3. 系统备份和设备迁移已关闭。用户可以主动通过系统文件选择器导出 JSON 备份；文件内容未由应用加密，接收方和存储位置由用户选择。")
                    Text("4. 导入备份前会校验格式、数量上限、元素范围和字段类型；校验失败不会改动现有数据。重置操作会删除本机收藏、笔记和外观偏好。")
                    Text(
                        "5. 应用声明开机完成广播权限，用于恢复桌面小组件的每日刷新；" +
                            "网络权限只用于用户主动触发的 GitHub 更新；安装未知应用权限只在" +
                            "用户安装已完整下载并校验通过的 APK 时请求。另有 AndroidX 自动生成、" +
                            "仅限同签名应用使用的内部动态广播权限。不申请外部存储、位置、相机、" +
                            "麦克风或后台服务权限。",
                    )
                    Text(
                        "6. 元素、同位素和物理性质来自公开科学数据快照；来源、许可边界和已知限制" +
                            "记录在应用附带的 DATA_SOURCES.md、THIRD_PARTY_NOTICES.md 和" +
                            "ISOTOPE_AUDIT.md。",
                    )
                    Text("7. 如需删除全部用户数据，可在“关于与隐私”中使用“重置本机用户数据”。卸载应用也会由 Android 删除其私有数据。")
                    Text(
                        "8. 更新文件保存在应用缓存目录。应用先核对 update.json 中的包名、" +
                            "versionCode、字节数和 SHA-256，再交给 Android 安装器执行签名与升级校验；" +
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
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun UpdateCard(
    state: UpdateUiState,
    onCheckForUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenGitHub: () -> Unit,
) {
    Card(shape = RoundedCornerShape(8.dp)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "软件更新",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "当前版本 ${state.currentVersionName.ifBlank { BuildConfig.VERSION_NAME }}" +
                    " (${state.currentVersionCode.takeIf { it > 0 } ?: BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.latestVersionName.isNotBlank()) {
                Text(
                    "最新版本 ${state.latestVersionName}" +
                        state.releaseTag.takeIf { it.isNotBlank() }
                            ?.let { "（$it）" }
                            .orEmpty(),
                    fontWeight = FontWeight.Medium,
                )
            }
            state.message?.let { message ->
                Text(
                    message,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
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
                        style = MaterialTheme.typography.bodySmall,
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
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (state.phase) {
                    UpdatePhase.AVAILABLE -> {
                        Button(onClick = onDownloadUpdate) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("下载更新")
                        }
                    }
                    UpdatePhase.DOWNLOADING -> {
                        OutlinedButton(onClick = onCancelUpdateDownload) {
                            Icon(Icons.Default.Cancel, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("停止下载")
                        }
                    }
                    UpdatePhase.READY_TO_INSTALL -> {
                        Button(onClick = onInstallUpdate) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("安装更新")
                        }
                    }
                    UpdatePhase.INSTALLING -> {
                        Button(onClick = {}, enabled = false) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("正在打开安装器")
                        }
                    }
                    UpdatePhase.FAILED -> {
                        if (state.latestVersionCode > state.currentVersionCode) {
                            Button(onClick = onDownloadUpdate) {
                                Icon(Icons.Default.Download, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("重试下载")
                            }
                        } else {
                            Button(onClick = onCheckForUpdate) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("重试检查")
                            }
                        }
                    }
                    UpdatePhase.CHECKING,
                    UpdatePhase.VERIFYING,
                    -> Unit
                    else -> {
                        Button(onClick = onCheckForUpdate) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("检查更新")
                        }
                    }
                }
                OutlinedButton(onClick = onOpenGitHub) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("打开 GitHub 发布页")
                }
            }
            Text(
                "更新包只从固定 GitHub Releases 下载；完整下载后会核对包名、versionCode、" +
                    "文件大小和 SHA-256，再由 Android 系统执行签名校验与安装。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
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
    var selectedDocumentIndex by androidx.compose.runtime.remember {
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
    var confirmRecovery by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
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

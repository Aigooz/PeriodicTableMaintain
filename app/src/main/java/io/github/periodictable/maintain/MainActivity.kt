package io.github.periodictable.maintain

import android.os.Bundle
import android.os.Build
import android.content.ClipData
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import io.github.periodictable.maintain.ui.AboutPrivacyScreen
import io.github.periodictable.maintain.ui.AppScreen
import io.github.periodictable.maintain.ui.AppViewModel
import io.github.periodictable.maintain.ui.AppViewModelFactory
import io.github.periodictable.maintain.ui.CompareScreen
import io.github.periodictable.maintain.ui.ChemistryScreen
import io.github.periodictable.maintain.ui.ElementDetailScreen
import io.github.periodictable.maintain.ui.NoteEditorScreen
import io.github.periodictable.maintain.ui.PeriodicTableScreen
import io.github.periodictable.maintain.ui.PeriodicTableTheme
import io.github.periodictable.maintain.ui.SavedScreen
import io.github.periodictable.maintain.ui.MolarMassScreen
import io.github.periodictable.maintain.ui.ThemeMode
import io.github.periodictable.maintain.widget.WidgetContract
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels { AppViewModelFactory(applicationContext) }
    private var installPermissionPending = false
    private val installPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val pending = appViewModel.state.value.update.pending
        if (!installPermissionPending && pending == null) return@registerForActivityResult
        installPermissionPending = false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            packageManager.canRequestPackageInstalls()
        ) {
            if (pending != null) {
                launchSystemInstaller(pending)
            } else {
                appViewModel.markUpdateFileMissing()
            }
        } else {
            appViewModel.markUpdateInstallBlocked(
                "尚未允许安装未知应用。请授权后再次点击“安装更新”。",
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        consumeRequestedElement(intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: AppViewModel = appViewModel
            val state by viewModel.state.collectAsState()
            val focusManager = LocalFocusManager.current
            LaunchedEffect(state.screen) {
                focusManager.clearFocus(force = true)
            }
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val darkTheme = when (state.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            PeriodicTableTheme(darkTheme = darkTheme) {
                BackHandler(enabled = state.screen != AppScreen.TABLE) {
                    if (state.screen == AppScreen.NOTES && state.noteSaving) {
                        return@BackHandler
                    }
                    when (state.screen) {
                        AppScreen.DETAIL -> viewModel.openDetailOrigin()
                        AppScreen.NOTES -> viewModel.backToDetail()
                        AppScreen.COMPARE -> viewModel.finishCompare()
                        else -> viewModel.openTable()
                    }
                }
                MaintainApp(
                    state = state,
                    viewModel = viewModel,
                    onInstallUpdate = ::installDownloadedUpdate,
                    onOpenGitHub = ::openGitHubReleases,
                    backLabel = if (state.detailOrigin == AppScreen.SAVED) "返回收藏" else "返回周期表",
                )
                if (state.noteDiscardRequested) {
                    AlertDialog(
                        onDismissRequest = viewModel::continueEditingNote,
                        title = { Text("放弃未保存的修改？") },
                        text = {
                            Text(
                                if (state.pendingElementNumber in 1..118) {
                                    "打开其他元素会丢弃本次未保存的笔记修改。"
                                } else {
                                    "离开后，本次未保存的笔记修改将被丢弃。"
                                },
                            )
                        },
                        confirmButton = {
                            Button(onClick = viewModel::discardNoteDraft) {
                                Text("放弃修改")
                            }
                        },
                        dismissButton = {
                            OutlinedButton(onClick = viewModel::continueEditingNote) {
                                Text("继续编辑")
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeRequestedElement(intent)
    }

    override fun onStop() {
        appViewModel.flushNoteDraft()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        appViewModel.restoreUpdateAfterInstallerReturn()
    }

    private fun consumeRequestedElement(intent: Intent) {
        if (intent.action != WidgetContract.ACTION_OPEN_ELEMENT) return
        val requested = intent.getIntExtra(WidgetContract.ELEMENT_NUMBER_EXTRA, 0)
        if (requested in 1..118) {
            intent.removeExtra(WidgetContract.ELEMENT_NUMBER_EXTRA)
            appViewModel.requestElement(requested)
        }
    }

    private fun installDownloadedUpdate() {
        val pending = appViewModel.beginUpdateInstall() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !packageManager.canRequestPackageInstalls()
        ) {
            installPermissionPending = true
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:$packageName"),
            )
            runCatching { installPermissionLauncher.launch(intent) }
                .onFailure { error ->
                    installPermissionPending = false
                    appViewModel.markUpdateInstallBlocked(
                        "无法打开安装权限设置：${error.message ?: "系统页面不可用"}",
                    )
                }
            return
        }
        launchSystemInstaller(pending)
    }

    private fun launchSystemInstaller(pending: io.github.periodictable.maintain.update.PendingUpdate) {
        if (!pending.apkFile.isFile) {
            appViewModel.markUpdateFileMissing()
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(
                this,
                "$packageName.update_files",
                pending.apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                clipData = ClipData.newRawUri("PeriodicTableMaintain update", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val systemInstaller = packageManager.queryIntentActivities(intent, 0)
                .firstOrNull { candidate ->
                    candidate.activityInfo.applicationInfo.flags and
                        ApplicationInfo.FLAG_SYSTEM != 0
                }
                ?: error("未找到可用的系统 APK 安装器")
            intent.setPackage(systemInstaller.activityInfo.packageName)
            startActivity(intent)
        }.onSuccess {
            appViewModel.markUpdateInstallerOpened()
        }.onFailure { error ->
            appViewModel.markUpdateInstallBlocked(
                "无法打开系统安装器：${error.message ?: "未知错误"}",
            )
        }
    }

    private fun openGitHubReleases() {
        runCatching {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(BuildConfig.UPDATE_RELEASES_URL),
                ),
            )
        }.onFailure { error ->
            appViewModel.reportUpdateMessage(
                "无法打开 GitHub 发布页：${error.message ?: "浏览器不可用"}",
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaintainApp(
    state: io.github.periodictable.maintain.ui.MaintainState,
    viewModel: AppViewModel,
    onInstallUpdate: () -> Unit,
    onOpenGitHub: () -> Unit,
    backLabel: String,
) {
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.exportUserData(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importUserData(uri)
    }
    if (state.loading) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Box(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    androidx.compose.material3.CircularProgressIndicator()
                    androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
                    Text("正在加载离线元素数据…")
                }
            }
        }
        return
    }
    if (state.error != null) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("数据加载失败", style = MaterialTheme.typography.titleLarge)
                    Text(state.error ?: "未知错误")
                    androidx.compose.foundation.layout.Spacer(
                        modifier = Modifier.height(12.dp),
                    )
                    OutlinedButton(onClick = viewModel::reload) {
                        Text("重新加载")
                    }
                }
            }
        }
        return
    }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.notice) {
        val notice = state.notice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = notice,
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        viewModel.consumeNotice()
    }
    val tableListState = rememberLazyListState()
    val tableGridScrollState = rememberScrollState()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (state.screen.hasMainNavigation()) {
                    MainNavigationBar(
                        selectedScreen = state.screen,
                        viewModel = viewModel,
                    )
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding()
                    .semantics { paneTitle = state.screen.accessibilityTitle() },
            ) {
                when (state.screen) {
                    AppScreen.DETAIL -> {
                        val element = state.selectedElement
                        if (element == null) {
                            SelectionUnavailableScreen(onBack = viewModel::openTable)
                        } else {
                            ElementDetailScreen(
                                element = element,
                                isotopes = viewModel.currentIsotopes(element),
                                properties = state.elementProperties[element.atomicNumber],
                                extendedProperties =
                                    state.elementExtendedProperties[element.atomicNumber],
                                isFavorite = element.atomicNumber in state.favorites,
                                note = viewModel.noteFor(element),
                                noteLoading = viewModel.isNoteLoading(element),
                                noteError = if (state.noteLoadFailed) state.noteError else null,
                                onBack = { viewModel.openDetailOrigin() },
                                onToggleFavorite = { viewModel.toggleFavorite(element) },
                                onEditNote = viewModel::openNoteEditor,
                                onRetryNoteLoad = viewModel::retryLoadNote,
                                backLabel = backLabel,
                                onCompare = {
                                    viewModel.addToCompare(element)
                                    viewModel.openCompare()
                                },
                            )
                        }
                    }
                    AppScreen.NOTES -> {
                        val element = state.selectedElement
                        if (element == null) {
                            SelectionUnavailableScreen(onBack = viewModel::openTable)
                        } else {
                            NoteEditorScreen(
                                element = element,
                                text = state.noteDraft,
                                saving = state.noteSaving,
                                error = state.noteError,
                                errorIsLoadFailure = state.noteErrorIsLoadFailure,
                                loading = state.noteLoadPending,
                                loadFailed = state.noteLoadFailed,
                                hadContent = state.noteDraftHadContent,
                                onTextChange = viewModel::updateNoteDraft,
                                onSave = viewModel::saveNote,
                                onDelete = viewModel::deleteNote,
                                onBack = viewModel::backToDetail,
                                onRetryLoad = viewModel::retryLoadNote,
                            )
                        }
                    }
                    AppScreen.COMPARE -> CompareScreen(
                        selected = state.compare,
                        allElements = state.elements,
                        onAdd = viewModel::addToCompare,
                        onRemove = viewModel::removeFromCompare,
                        onBack = viewModel::finishCompare,
                    )
                    AppScreen.SAVED -> SavedScreen(
                        favorites = state.elements.filter { it.atomicNumber in state.favorites },
                        notes = state.savedNotes,
                        elements = state.elements,
                        error = state.saveListError,
                        loading = state.saveListLoading,
                        recoveryAvailable = state.userDataRecoveryAvailable,
                        recovering = state.userDataClearing,
                        onOpenElement = viewModel::openFromList,
                        onEditNote = viewModel::openNoteEditorForNumber,
                        onOpenCompare = viewModel::openCompare,
                        onRetry = viewModel::refreshSaved,
                        onRecover = viewModel::recoverUserData,
                        onBack = viewModel::openTable,
                    )
                    AppScreen.CHEMISTRY -> ChemistryScreen(
                        compounds = state.compounds,
                        elements = state.elements,
                        dataWarning = state.compoundDataWarning,
                        onCalculateFormula = viewModel::openCalculatorForFormula,
                        onOpenCalculator = viewModel::openCalculator,
                        onBack = viewModel::openTable,
                    )
                    AppScreen.CALCULATOR -> MolarMassScreen(
                        formula = state.formula,
                        result = state.molarMassResult,
                        error = state.formulaError,
                        onFormulaChange = viewModel::setFormula,
                        onCalculate = viewModel::calculateMolarMass,
                        onBack = viewModel::openTable,
                    )
                    AppScreen.ABOUT -> AboutPrivacyScreen(
                        themeMode = state.themeMode,
                        onThemeModeChange = viewModel::setThemeMode,
                        updateState = state.update,
                        onCheckForUpdate = viewModel::checkForUpdates,
                        onDownloadUpdate = viewModel::downloadUpdate,
                        onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                        onInstallUpdate = onInstallUpdate,
                        onOpenGitHub = onOpenGitHub,
                        recovering = state.userDataClearing,
                        onExportData = { exportLauncher.launch(backupFileName()) },
                        onImportData = {
                            importLauncher.launch(
                                arrayOf("application/json", "text/plain", "application/octet-stream"),
                            )
                        },
                        onRecover = viewModel::recoverUserData,
                        onBack = viewModel::openTable,
                    )
                    AppScreen.TABLE -> PeriodicTableScreen(
                        elements = state.elements.filter { element ->
                            (state.category == null || element.category == state.category) &&
                                (state.query.isBlank() ||
                                    element.atomicNumber.toString() == state.query.trim() ||
                                    element.symbol.contains(state.query.trim(), ignoreCase = true) ||
                                    element.nameZh.contains(state.query.trim(), ignoreCase = true) ||
                                    element.nameEn.contains(state.query.trim(), ignoreCase = true))
                        },
                        query = state.query,
                        selectedCategory = state.category,
                        favorites = state.favorites,
                        onQueryChange = viewModel::setQuery,
                        onCategoryChange = viewModel::setCategory,
                        onElementClick = viewModel::openElement,
                        onToggleFavorite = viewModel::toggleFavorite,
                        dataWarning = state.dataWarning,
                        preferGrid = state.preferGrid,
                        onViewModeChange = viewModel::setPreferGrid,
                        listState = tableListState,
                        gridScrollState = tableGridScrollState,
                    )
                }
            }
        }
    }
}

private fun AppScreen.hasMainNavigation(): Boolean =
    this == AppScreen.TABLE ||
        this == AppScreen.SAVED ||
        this == AppScreen.CHEMISTRY ||
        this == AppScreen.CALCULATOR ||
        this == AppScreen.ABOUT

private fun AppScreen.accessibilityTitle(): String = when (this) {
    AppScreen.TABLE -> "元素周期表"
    AppScreen.DETAIL -> "元素详情"
    AppScreen.NOTES -> "元素笔记"
    AppScreen.COMPARE -> "元素对比"
    AppScreen.SAVED -> "收藏与笔记"
    AppScreen.CHEMISTRY -> "化学物质与化学式"
    AppScreen.CALCULATOR -> "摩尔质量计算"
    AppScreen.ABOUT -> "关于与隐私"
}

@Composable
private fun MainNavigationBar(
    selectedScreen: AppScreen,
    viewModel: AppViewModel,
) {
    Column {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            AppNavigationItem(
                selected = selectedScreen == AppScreen.TABLE,
                label = "元素",
                actionLabel = "打开周期表",
                onClick = viewModel::openTable,
                icon = { Icon(Icons.Default.GridView, contentDescription = null) },
            )
            AppNavigationItem(
                selected = selectedScreen == AppScreen.CHEMISTRY,
                label = "化学",
                actionLabel = "打开化学物质与化学式",
                onClick = viewModel::openChemistry,
                icon = { Icon(Icons.Default.Science, contentDescription = null) },
            )
            AppNavigationItem(
                selected = selectedScreen == AppScreen.SAVED,
                label = "收藏",
                actionLabel = "打开收藏与笔记",
                onClick = viewModel::openSaved,
                icon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
            )
            AppNavigationItem(
                selected = selectedScreen == AppScreen.CALCULATOR,
                label = "计算",
                actionLabel = "打开摩尔质量计算",
                onClick = viewModel::openCalculator,
                icon = { Icon(Icons.Default.Calculate, contentDescription = null) },
            )
            AppNavigationItem(
                selected = selectedScreen == AppScreen.ABOUT,
                label = "关于",
                actionLabel = "打开关于与隐私",
                onClick = viewModel::openAbout,
                icon = { Icon(Icons.Default.Info, contentDescription = null) },
            )
        }
    }
}

@Composable
private fun RowScope.AppNavigationItem(
    selected: Boolean,
    label: String,
    actionLabel: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = icon,
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = Modifier
            .weight(1f)
            .clearAndSetSemantics {
                role = Role.Tab
                contentDescription = if (selected) "$label，当前页面" else label
                stateDescription = if (selected) "已选中" else "未选中"
                onClick(label = actionLabel) {
                    onClick()
                    true
                }
            },
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun SelectionUnavailableScreen(onBack: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("元素信息不可用", style = MaterialTheme.typography.titleLarge)
            Text("返回周期表重新选择元素。")
            androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
            androidx.compose.material3.OutlinedButton(onClick = onBack) {
                Text("返回周期表")
            }
        }
    }
}

private fun backupFileName(): String {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
    return "periodic-table-backup-$stamp.json"
}

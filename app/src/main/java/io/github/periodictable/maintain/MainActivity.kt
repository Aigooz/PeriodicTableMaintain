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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import io.github.periodictable.maintain.ui.AppVisualTokens
import io.github.periodictable.maintain.ui.AppViewModel
import io.github.periodictable.maintain.ui.AppViewModelFactory
import io.github.periodictable.maintain.ui.CompareScreen
import io.github.periodictable.maintain.ui.ChemistryScreen
import io.github.periodictable.maintain.ui.ElementDetailScreen
import io.github.periodictable.maintain.ui.ElementListScreen
import io.github.periodictable.maintain.ui.ElementSearchScreen
import io.github.periodictable.maintain.ui.IsotopeSearchScreen
import io.github.periodictable.maintain.ui.NoteEditorScreen
import io.github.periodictable.maintain.ui.PeriodicTableScreen
import io.github.periodictable.maintain.ui.PeriodicTableTheme
import io.github.periodictable.maintain.ui.ReferenceTablesScreen
import io.github.periodictable.maintain.ui.ReferenceCatalog
import io.github.periodictable.maintain.ui.ReferenceCategory
import io.github.periodictable.maintain.ui.ReferenceColumn
import io.github.periodictable.maintain.ui.ReferenceRow
import io.github.periodictable.maintain.ui.ReferenceTable
import io.github.periodictable.maintain.ui.SavedScreen
import io.github.periodictable.maintain.ui.MolarMassScreen
import io.github.periodictable.maintain.ui.EnhancedMoleCalculatorScreen
import io.github.periodictable.maintain.data.SolubilityMark
import io.github.periodictable.maintain.ui.ReactionToolsScreen
import io.github.periodictable.maintain.ui.ToolsHubScreen
import io.github.periodictable.maintain.ui.ThemeMode
import io.github.periodictable.maintain.ui.detailBackLabel
import io.github.periodictable.maintain.ui.phaseZh
import io.github.periodictable.maintain.ui.spectrumSourceZh
import io.github.periodictable.maintain.ui.translateChemistryNote
import io.github.periodictable.maintain.widget.WidgetContract
import kotlinx.coroutines.delay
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
                    viewModel.navigateBack()
                }
                MaintainApp(
                    state = state,
                    viewModel = viewModel,
                    onInstallUpdate = ::installDownloadedUpdate,
                    onOpenGitHub = ::openGitHubReleases,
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
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Au",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "元素周期表维护版",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "正在加载离线元素数据…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 3.dp,
                    )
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
    val needsSupplementaryData = when (state.screen) {
        AppScreen.TABLE ->
            state.sortField != null ||
                state.cellMetric in setOf(
                    io.github.periodictable.maintain.ui.ElementCellMetric.ATOMIC_RADIUS,
                    io.github.periodictable.maintain.ui.ElementCellMetric.COVALENT_RADIUS,
                    io.github.periodictable.maintain.ui.ElementCellMetric.FIRST_IONIZATION,
                    io.github.periodictable.maintain.ui.ElementCellMetric.DENSITY,
                )
        AppScreen.SAVED,
        AppScreen.NOTES,
        AppScreen.TOOLS,
        AppScreen.SETTINGS,
        AppScreen.ABOUT -> false
        AppScreen.DETAIL,
        AppScreen.COMPARE,
        AppScreen.SEARCH,
        AppScreen.LIST,
        AppScreen.CHEMISTRY,
        AppScreen.CALCULATOR,
        AppScreen.ISOTOPES,
        AppScreen.REFERENCE_TABLES,
        AppScreen.REACTIONS -> true
    }
    LaunchedEffect(state.elements.isNotEmpty(), needsSupplementaryData) {
        if (state.elements.isNotEmpty() && needsSupplementaryData) {
            withFrameNanos { }
            delay(80)
            viewModel.ensureSupplementaryData()
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val saveableStateHolder = rememberSaveableStateHolder()
    val referenceOpenedFromShortcut = state.screen == AppScreen.REFERENCE_TABLES &&
        state.toolOriginStack.isNotEmpty()
    var referenceTableDetailOpen by remember(state.screen) { mutableStateOf(false) }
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
            contentWindowInsets = if (state.screen == AppScreen.DETAIL) {
                WindowInsets(0, 0, 0, 0)
            } else {
                WindowInsets.safeDrawing
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (state.screen.hasMainNavigation(referenceOpenedFromShortcut, referenceTableDetailOpen)) {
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
                    .graphicsLayer {
                        alpha = if (state.loading) 0f else 1f
                    }
                    .semantics { paneTitle = state.screen.accessibilityTitle() },
            ) {
                saveableStateHolder.SaveableStateProvider(state.screen.name) {
                    when (state.screen) {
                    AppScreen.SEARCH -> ElementSearchScreen(
                        elements = state.elements,
                        properties = state.elementProperties,
                        extendedProperties = state.elementExtendedProperties,
                        query = state.query,
                        field = state.elementSearchField,
                        selectedCategory = state.category,
                        favorites = state.favorites,
                        onQueryChange = viewModel::setQuery,
                        onFieldChange = viewModel::setElementSearchField,
                        onCategoryChange = viewModel::setCategory,
                        onElementClick = viewModel::openElement,
                        onElementLongClick = { element ->
                            viewModel.addToCompare(element)
                            viewModel.openCompare()
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                    )
                    AppScreen.LIST -> ElementListScreen(
                        elements = state.elements,
                        properties = state.elementProperties,
                        extendedProperties = state.elementExtendedProperties,
                        sortField = state.sortField,
                        sortAscending = state.sortAscending,
                        favorites = state.favorites,
                        onSortFieldChange = viewModel::setSortField,
                        onSortDirectionChange = viewModel::setSortAscending,
                        onElementClick = viewModel::openElement,
                        onElementLongClick = { element ->
                            viewModel.addToCompare(element)
                            viewModel.openCompare()
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                    )
                    AppScreen.TOOLS -> ToolsHubScreen(
                        onOpenSaved = viewModel::openSaved,
                        onOpenChemistry = viewModel::openChemistry,
                        onOpenCalculator = viewModel::openCalculator,
                        onOpenIsotopes = viewModel::openIsotopes,
                        onOpenReferenceTables = viewModel::openReferenceTables,
                        onOpenReactions = viewModel::openReactions,
                        onOpenSettings = viewModel::openSettings,
                        onOpenAboutPrivacy = viewModel::openAbout,
                    )
                    AppScreen.DETAIL -> {
                        val element = state.selectedElement
                        if (element == null) {
                            SelectionUnavailableScreen(onBack = viewModel::openTable)
                        } else {
                            ElementDetailScreen(
                                element = element,
                                isotopes = viewModel.currentIsotopes(element),
                                properties = state.elementProperties[element.atomicNumber],
                                propertySources = state.elementPropertySources,
                                extendedProperties =
                                    state.elementExtendedProperties[element.atomicNumber],
                                isFavorite = element.atomicNumber in state.favorites,
                                relatedCompounds = state.compounds,
                                allElements = state.elements,
                                note = viewModel.noteFor(element),
                                noteLoading = viewModel.isNoteLoading(element),
                                noteError = if (state.noteLoadFailed) state.noteError else null,
                                onBack = { viewModel.openDetailOrigin() },
                                onToggleFavorite = { viewModel.toggleFavorite(element) },
                                onEditNote = viewModel::openNoteEditor,
                                onRetryNoteLoad = viewModel::retryLoadNote,
                                backLabel = detailBackLabel(state.detailOrigin),
                                onCompare = {
                                    viewModel.addToCompare(element)
                                    viewModel.openCompare()
                                },
                                onCalculateFormula = viewModel::openCalculatorForFormula,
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
                        onBack = viewModel::navigateBack,
                    )
                    AppScreen.CHEMISTRY -> ChemistryScreen(
                        compounds = state.compounds,
                        elements = state.elements,
                        dataWarning = state.compoundDataWarning,
                        query = state.chemistryQuery,
                        kind = state.chemistryKind,
                        onQueryChange = viewModel::setChemistryQuery,
                        onKindChange = viewModel::setChemistryKind,
                        onCalculateFormula = viewModel::openCalculatorForFormula,
                        onOpenCalculator = viewModel::openCalculator,
                        onBack = viewModel::navigateBack,
                    )
                    AppScreen.CALCULATOR -> EnhancedMoleCalculatorScreen(
                        elements = state.elements,
                        formula = state.formula,
                        result = state.molarMassResult,
                        error = state.formulaError,
                        onFormulaChange = viewModel::setFormula,
                        onCalculate = viewModel::calculateMolarMass,
                        onBack = viewModel::navigateBack,
                    )
                    AppScreen.ISOTOPES -> IsotopeSearchScreen(
                        elements = state.elements,
                        isotopesByElement = state.isotopes,
                        onBack = viewModel::navigateBack,
                        onIsotopeClick = { _, element ->
                            viewModel.openElement(element, origin = AppScreen.ISOTOPES)
                        },
                    )
                    AppScreen.REFERENCE_TABLES -> ReferenceTablesScreen(
                        catalog = referenceCatalog(state),
                        onBack = viewModel::navigateBack,
                        showBack = referenceOpenedFromShortcut,
                        onTableDetailVisibilityChange = { referenceTableDetailOpen = it },
                    )
                    AppScreen.REACTIONS -> {
                        ReactionToolsScreen(
                            data = state.chemistryReferences,
                            elements = state.elements,
                            onBack = viewModel::navigateBack,
                        )
                    }
                    AppScreen.SETTINGS -> AboutPrivacyScreen(
                        themeMode = state.themeMode,
                        onThemeModeChange = viewModel::setThemeMode,
                        tableForm = state.tableForm,
                        onTableFormChange = viewModel::setTableForm,
                        cellMetric = state.cellMetric,
                        onCellMetricChange = viewModel::setCellMetric,
                        lanthanidesExpanded = state.lanthanidesExpanded,
                        actinidesExpanded = state.actinidesExpanded,
                        onLanthanidesExpandedChange = viewModel::setLanthanidesExpanded,
                        onActinidesExpandedChange = viewModel::setActinidesExpanded,
                        onOpenIsotopes = viewModel::openIsotopes,
                        onOpenReferenceTables = viewModel::openReferenceTables,
                        onOpenReactions = viewModel::openReactions,
                        onOpenCalculator = viewModel::openCalculator,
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
                        onBack = viewModel::navigateBack,
                    )
                    AppScreen.ABOUT -> AboutPrivacyDestination(
                        onBack = viewModel::navigateBack,
                        onOpenSettings = viewModel::openSettings,
                    )
                    AppScreen.TABLE -> PeriodicTableScreen(
                        elements = state.elements,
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
                        tableForm = state.tableForm,
                        cellMetric = state.cellMetric,
                        elementProperties = state.elementProperties,
                        elementExtendedProperties = state.elementExtendedProperties,
                        sortField = state.sortField,
                        sortAscending = state.sortAscending,
                        lanthanidesExpanded = state.lanthanidesExpanded,
                        actinidesExpanded = state.actinidesExpanded,
                        tableZoom = state.tableZoom,
                        onPreferencesChange = { preferences ->
                            if (state.tableForm != preferences.form) {
                                viewModel.setTableForm(preferences.form)
                            }
                            if (state.cellMetric != preferences.cellMetric) {
                                viewModel.setCellMetric(preferences.cellMetric)
                            }
                            if (state.lanthanidesExpanded != preferences.lanthanidesExpanded) {
                                viewModel.setLanthanidesExpanded(preferences.lanthanidesExpanded)
                            }
                            if (state.actinidesExpanded != preferences.actinidesExpanded) {
                                viewModel.setActinidesExpanded(preferences.actinidesExpanded)
                            }
                            if (state.sortField != preferences.sortField) {
                                viewModel.setSortField(preferences.sortField)
                            }
                            if (state.sortAscending != preferences.sortAscending) {
                                viewModel.setSortAscending(preferences.sortAscending)
                            }
                            if (state.tableZoom != preferences.zoom) {
                                viewModel.setTableZoom(preferences.zoom)
                            }
                        },
                        onSortFieldChange = viewModel::setSortField,
                        onSortDirectionChange = viewModel::setSortAscending,
                        onOpenIsotopes = viewModel::openIsotopes,
                        onOpenReferenceTables = viewModel::openReferenceTables,
                        onOpenReactions = viewModel::openReactions,
                        onOpenSettings = viewModel::openSettings,
                        listState = tableListState,
                        gridScrollState = tableGridScrollState,
                    )
                }
                }
            }
        }
    }
}

internal fun AppScreen.hasMainNavigation(
    referenceOpenedFromShortcut: Boolean = false,
    referenceTableDetailOpen: Boolean = false,
): Boolean = when (this) {
    AppScreen.TABLE, AppScreen.SEARCH, AppScreen.LIST, AppScreen.TOOLS -> true
    AppScreen.REFERENCE_TABLES -> !referenceOpenedFromShortcut && !referenceTableDetailOpen
    else -> false
}

internal fun referenceCatalog(
    state: io.github.periodictable.maintain.ui.MaintainState,
): ReferenceCatalog {
    val data = state.chemistryReferences
    val categories = listOf(
        ReferenceCategory("physical", "物理化学", "电导率、电离能、电负性、偶极矩与常数", androidx.compose.ui.graphics.Color(0xFF176B5B)),
        ReferenceCategory("spectra", "光谱", "电子层与元素发射光谱", androidx.compose.ui.graphics.Color(0xFFB55A22)),
        ReferenceCategory("solubility", "溶解性", "常见离子在水中的溶解性矩阵", androidx.compose.ui.graphics.Color(0xFF42629B)),
        ReferenceCategory("organic", "有机化学", "烷烃、多环芳烃与典型性质", androidx.compose.ui.graphics.Color(0xFF77539B)),
        ReferenceCategory("analytical", "分析化学", "酸碱指示剂与定性检验", androidx.compose.ui.graphics.Color(0xFF9A4D63)),
        ReferenceCategory("electrochemistry", "电化学", "标准电极电位与还原电对", androidx.compose.ui.graphics.Color(0xFF377681)),
    )

    val tables = buildList {
        add(
            ReferenceTable(
                id = "molecular-dipoles",
                categoryId = "physical",
                title = "分子电偶极矩",
                description = "常见分子的气相实验或计算偶极矩；1 D = 3.335641×10⁻³⁰ C·m。",
                columns = listOf(
                    ReferenceColumn("formula", "分子式", 0.72f),
                    ReferenceColumn("name", "名称", 1.45f),
                    ReferenceColumn("dipole", "偶极矩 D", 0.82f, numeric = true),
                    ReferenceColumn("si", "10⁻³⁰ C·m", 1.02f, numeric = true),
                    ReferenceColumn("method", "类型", 0.66f),
                ),
                rows = state.molecularDipoles.molecules.map { molecule ->
                    ReferenceRow(
                        id = molecule.id,
                        header = molecule.nameZh,
                        cells = listOf(
                            molecule.formula,
                            molecule.nameZh,
                            "%.3f".format(java.util.Locale.ROOT, molecule.dipoleDebye),
                            "%.3f".format(
                                java.util.Locale.ROOT,
                                molecule.dipoleCoulombMetre / 1e-30,
                            ),
                            molecule.method.displayName,
                        ),
                        detail = listOf(
                            phaseZh(molecule.phase),
                            translateChemistryNote(molecule.note),
                        )
                            .filter { it.isNotBlank() }
                            .joinToString("；"),
                    )
                },
                tags = listOf("偶极矩", "极性", "分子"),
                sourceLabel = "NIST 计算化学比较和基准数据库（CCCBDB）标准参考数据库 101，" +
                    "2022-05 第 22 版；数值为离线教学摘录",
            ),
        )
        add(
            ReferenceTable(
                id = "electronegativity",
                categoryId = "physical",
                title = "元素电负性",
                description = "按 Pauling 标度展示当前离线元素数据。",
                columns = listOf(
                    ReferenceColumn("element", "元素", 1.2f),
                    ReferenceColumn("value", "电负性", 0.8f, numeric = true),
                    ReferenceColumn("mass", "相对原子质量", 1.0f, numeric = true),
                ),
                rows = state.elements
                    .filter { it.electronegativity.isNotBlank() }
                    .map {
                        ReferenceRow(
                            id = it.atomicNumber.toString(),
                            header = "${it.atomicNumber} ${it.symbol} · ${it.nameZh}",
                            cells = listOf(it.electronegativity, it.atomicMassDisplay),
                        )
                    },
                tags = listOf("电负性", "周期趋势"),
                sourceLabel = "应用内已审核元素性质快照",
            ),
        )
        add(
            ReferenceTable(
                id = "density-overview",
                categoryId = "physical",
                title = "元素密度概览",
                description = "按元素汇总来源数据中明确给出的密度值，便于比较标准状态与特殊状态。",
                columns = listOf(
                    ReferenceColumn("element", "元素", 1.2f),
                    ReferenceColumn("density", "密度", 1.0f, numeric = true),
                    ReferenceColumn("state", "标准状态", 0.9f),
                ),
                rows = state.elements
                    .filter { it.density.isNotBlank() }
                    .map {
                        ReferenceRow(
                            id = it.atomicNumber.toString(),
                            header = "${it.atomicNumber} ${it.symbol} · ${it.nameZh}",
                            cells = listOf(it.density, it.standardStateZh),
                        )
                    },
                tags = listOf("密度", "物性", "元素比较"),
                sourceLabel = "应用内已审核元素性质快照",
            ),
        )
        add(
            ReferenceTable(
                id = "ionization",
                categoryId = "physical",
                title = "第一电离能",
                description = "元素基态原子的第一电离能，单位 eV。",
                columns = listOf(
                    ReferenceColumn("element", "元素", 1.2f),
                    ReferenceColumn("energy", "第一电离能 eV", 0.9f, numeric = true),
                    ReferenceColumn("system", "晶系", 1.3f),
                ),
                rows = state.elementProperties.values
                    .mapNotNull { property ->
                        val element = state.elements.firstOrNull {
                            it.atomicNumber == property.atomicNumber
                        } ?: return@mapNotNull null
                        property.firstIonizationEv?.let { value ->
                            ReferenceRow(
                                id = property.atomicNumber.toString(),
                                header = "${element.symbol} · ${element.nameZh}",
                                cells = listOf(
                                    "%.4f".format(java.util.Locale.ROOT, value),
                                    property.crystalSystem.ifBlank { "—" },
                                ),
                            )
                        }
                    },
                tags = listOf("电离能", "电子结构"),
                sourceLabel = "应用内元素性质数据",
            ),
        )
        add(
            ReferenceTable(
                id = "electron-configuration",
                categoryId = "spectra",
                title = "电子层排布",
                description = "查看各元素的电子层分布与轨道组态。",
                columns = listOf(
                    ReferenceColumn("element", "元素", 1.2f),
                    ReferenceColumn("shells", "各层电子数", 1.3f, numeric = true),
                    ReferenceColumn("orbitals", "轨道组态", 2.2f),
                    ReferenceColumn("block", "区块", 0.65f),
                ),
                rows = state.elements.map {
                    ReferenceRow(
                        id = it.atomicNumber.toString(),
                        header = "${it.atomicNumber} ${it.symbol} · ${it.nameZh}",
                        cells = listOf(
                            it.electronShells.joinToString(" · "),
                            io.github.periodictable.maintain.data.ElectronConfiguration
                                .displayConfiguration(it.electronConfiguration),
                            it.blockDisplay,
                        ),
                    )
                },
                tags = listOf("电子排布", "电子层"),
            ),
        )
        add(
            ReferenceTable(
                id = "emission-spectrum",
                categoryId = "spectra",
                title = "元素发射光谱",
                description = "仅列出有可追溯谱线数据的元素。",
                columns = listOf(
                    ReferenceColumn("element", "元素", 1.2f),
                    ReferenceColumn("lines", "主要谱线 nm", 2.0f),
                    ReferenceColumn("source", "来源", 1.0f),
                ),
                rows = state.elementExtendedProperties.values.mapNotNull { property ->
                    val element = state.elements.firstOrNull {
                        it.atomicNumber == property.atomicNumber
                    } ?: return@mapNotNull null
                    property.emissionLinesNm.takeIf { it.isNotEmpty() }?.let { lines ->
                        ReferenceRow(
                            id = property.atomicNumber.toString(),
                            header = "${element.symbol} · ${element.nameZh}",
                            cells = listOf(
                                lines.joinToString(" / ") { "%.1f".format(java.util.Locale.ROOT, it) },
                                property.emissionSpectrumSource
                                    .ifBlank { "—" }
                                    .let(::spectrumSourceZh),
                            ),
                        )
                    }
                },
                tags = listOf("发射光谱", "谱线"),
            ),
        )
        add(
            ReferenceTable(
                id = "constants",
                categoryId = "physical",
                title = "普适常数",
                description = "化学计算常用物理常数。",
                columns = listOf(
                    ReferenceColumn("name", "名称", 1.3f),
                    ReferenceColumn("symbol", "符号", 0.55f),
                    ReferenceColumn("value", "数值", 1.0f, numeric = true),
                    ReferenceColumn("unit", "单位", 0.9f),
                ),
                rows = data.constants.map {
                    ReferenceRow(
                        id = it.symbol.lowercase(),
                        header = it.nameZh,
                        cells = listOf(it.symbol, it.value.toString(), it.unit),
                        detail = it.note,
                    )
                },
                tags = listOf("常数", "计算"),
                sourceLabel = "应用内化学参考数据",
            ),
        )
        add(
            ReferenceTable(
                id = "neutron-cross-section",
                categoryId = "physical",
                title = "原子核中子截面",
                description = "元素级来源报告标量，单位靶恩（b）；能量、靶核素与反应道条件未区分。",
                columns = listOf(
                    ReferenceColumn("element", "元素", 1.2f),
                    ReferenceColumn("sigma", "截面 / b", 0.9f, numeric = true),
                    ReferenceColumn("note", "说明", 1.6f),
                ),
                rows = state.elements.mapNotNull { element ->
                    val crossSection = state.elementExtendedProperties[element.atomicNumber]
                        ?.neutronCrossSectionBarns
                        ?: return@mapNotNull null
                    ReferenceRow(
                        id = element.atomicNumber.toString(),
                        header = "${element.symbol} · ${element.nameZh}",
                        cells = listOf(
                            "%.6g".format(java.util.Locale.ROOT, crossSection),
                            "来源报告值；条件未区分",
                        ),
                    )
                },
                tags = listOf("中子截面", "核化学", "核工程"),
                sourceLabel = "应用内元素扩展性质快照；来源未限定能量与反应道，不推断热中子、吸收或散射语义",
            ),
        )
        add(
            ReferenceTable(
                id = "electrode-potential",
                categoryId = "electrochemistry",
                title = "标准电极电位",
                description = "标准还原半反应按 E° 从高到低排列。",
                columns = listOf(
                    ReferenceColumn("reaction", "半反应", 2.2f),
                    ReferenceColumn("potential", "E° / V", 0.8f, numeric = true),
                ),
                rows = data.electrochemicalSeries.map {
                    ReferenceRow(
                        id = it.id,
                        header = it.halfReaction,
                        cells = listOf("%.4f".format(java.util.Locale.ROOT, it.eStandardV)),
                        detail = it.note,
                    )
                },
                tags = listOf("标准电极电位", "氧化还原"),
                sourceLabel = "应用内化学参考数据",
            ),
        )
        add(
            ReferenceTable(
                id = "activity-series",
                categoryId = "electrochemistry",
                title = data.metalActivitySeries.title.ifBlank { "金属活动性顺序" },
                description = data.metalActivitySeries.note.ifBlank {
                    "按水溶液中金属失去电子能力由强到弱排列。"
                },
                columns = listOf(
                    ReferenceColumn("rank", "次序", 0.55f, numeric = true),
                    ReferenceColumn("symbol", "元素", 0.7f),
                    ReferenceColumn("name", "中文名", 1.0f),
                ),
                rows = data.metalActivitySeries.order.mapIndexed { index, entry ->
                    ReferenceRow(
                        id = "activity-${entry.symbol}",
                        header = "${entry.symbol} · ${entry.nameZh}",
                        cells = listOf((index + 1).toString(), entry.symbol, entry.nameZh),
                    )
                },
                tags = listOf("金属活动性", "置换反应", "电化学序"),
                sourceLabel = "水溶液，25 °C；金属活动性顺序不等同于标准电极电位表",
            ),
        )
        add(
            ReferenceTable(
                id = "indicators",
                categoryId = "analytical",
                title = "常见酸碱指示剂",
                description = "变色区间与酸式、碱式颜色。",
                columns = listOf(
                    ReferenceColumn("name", "指示剂", 1.2f),
                    ReferenceColumn("range", "pH 区间", 0.8f, numeric = true),
                    ReferenceColumn("acid", "酸式色", 0.7f),
                    ReferenceColumn("base", "碱式色", 0.7f),
                ),
                rows = data.indicators.map {
                    ReferenceRow(
                        id = it.nameEn,
                        header = it.nameZh,
                        cells = listOf(
                            "%.1f–%.1f".format(java.util.Locale.ROOT, it.phMin, it.phMax),
                            it.acidColor,
                            it.baseColor,
                        ),
                        detail = it.note,
                    )
                },
                tags = listOf("指示剂", "pH", "滴定"),
            ),
        )
        add(
            ReferenceTable(
                id = "qualitative",
                categoryId = "analytical",
                title = "定性反应与检验",
                description = "目标物种、试剂、观察现象与方程。",
                columns = listOf(
                    ReferenceColumn("target", "目标", 1.0f),
                    ReferenceColumn("reagent", "试剂", 1.0f),
                    ReferenceColumn("observation", "现象", 1.5f),
                    ReferenceColumn("equation", "方程", 1.8f),
                ),
                rows = data.qualitativeReactions.map {
                    ReferenceRow(
                        id = it.id,
                        header = it.target,
                        cells = listOf(it.target, it.reagent, it.observation, it.equation),
                        detail = listOf(it.targetType, it.note)
                            .filter(String::isNotBlank)
                            .joinToString("；"),
                    )
                },
                tags = listOf("定性分析", "检验"),
            ),
        )
        add(
            ReferenceTable(
                id = "solubility-matrix",
                categoryId = "solubility",
                title = "溶解性矩阵",
                description = "16 种阳离子 × 10 种阴离子的水溶液溶解性。",
                columns = listOf(
                    ReferenceColumn("cation", "阳离子", 0.8f),
                    ReferenceColumn("anion", "阴离子", 0.8f),
                    ReferenceColumn("result", "结果", 0.7f),
                    ReferenceColumn("note", "说明", 1.5f),
                ),
                rows = if (data.solubilityRules.isComplete) {
                    data.solubilityRules.cells.map {
                        ReferenceRow(
                            id = "${it.cation}-${it.anion}",
                            header = "${it.cation} / ${it.anion}",
                            cells = listOf(it.cation, it.anion, it.result.displayName, it.note),
                        )
                    }
                } else {
                    listOf(
                        ReferenceRow(
                            "solubility-unavailable",
                            "溶解性矩阵",
                            listOf("—", "—", SolubilityMark.NONE.displayName, "离线数据未通过完整性检查"),
                        ),
                    )
                },
                tags = listOf("溶解性", "离子", "沉淀"),
                sourceLabel = data.solubilityRules.generationNote.ifBlank { "应用内化学参考数据" },
            ),
        )
        add(
            ReferenceTable(
                id = "alkanes",
                categoryId = "organic",
                title = "烷烃性质",
                description = "直链烷烃的相对分子质量与相变温度。",
                columns = listOf(
                    ReferenceColumn("formula", "分子式", 0.7f),
                    ReferenceColumn("mass", "M / g·mol⁻¹", 0.9f, numeric = true),
                    ReferenceColumn("bp", "沸点 °C", 0.8f, numeric = true),
                    ReferenceColumn("mp", "熔点 °C", 0.8f, numeric = true),
                ),
                rows = data.alkanes.map {
                    ReferenceRow(
                        id = it.formula,
                        header = it.nameZh,
                        cells = listOf(
                            it.formula,
                            "%.3f".format(java.util.Locale.ROOT, it.molarMass),
                            "%.2f".format(java.util.Locale.ROOT, it.boilingPointC),
                            "%.2f".format(java.util.Locale.ROOT, it.meltingPointC),
                        ),
                    )
                },
                tags = listOf("烷烃", "有机化学"),
            ),
        )
        add(
            ReferenceTable(
                id = "pah",
                categoryId = "organic",
                title = "多环芳烃",
                description = "常见多环芳烃的环数、摩尔质量与相变温度。",
                columns = listOf(
                    ReferenceColumn("formula", "分子式", 0.7f),
                    ReferenceColumn("rings", "环数", 0.55f, numeric = true),
                    ReferenceColumn("mass", "M / g·mol⁻¹", 0.9f, numeric = true),
                    ReferenceColumn("mp", "熔点 °C", 0.8f, numeric = true),
                ),
                rows = data.polycyclicAromatics.map {
                    ReferenceRow(
                        id = it.formula,
                        header = it.nameZh,
                        cells = listOf(
                            it.formula,
                            it.ringCount.toString(),
                            "%.3f".format(java.util.Locale.ROOT, it.molarMass),
                            "%.2f".format(java.util.Locale.ROOT, it.meltingPointC),
                        ),
                        detail = it.note,
                    )
                },
                tags = listOf("多环芳烃", "PAH"),
            ),
        )
    }
    return ReferenceCatalog(
        categories = categories,
        tables = tables.filter { it.rows.isNotEmpty() },
        lastUpdatedLabel = "离线科学数据 · 内容随版本更新",
        solubilityMatrix = if (data.solubilityRules.isComplete) {
            io.github.periodictable.maintain.ui.SolubilityUiMatrix(
                cations = data.solubilityRules.cations.map { it.symbol },
                anions = data.solubilityRules.anions.map { it.symbol },
                marks = data.solubilityRules.cells.associate {
                    (it.cation to it.anion) to it.result.marker
                },
                notes = data.solubilityRules.cells
                    .filter { it.note.isNotBlank() }
                    .associate { (it.cation to it.anion) to it.note },
            )
        } else {
            null
        },
    )
}

private fun AppScreen.accessibilityTitle(): String = when (this) {
    AppScreen.TABLE -> "元素周期表"
    AppScreen.SEARCH -> "元素搜索"
    AppScreen.LIST -> "元素列表"
    AppScreen.TOOLS -> "更多工具"
    AppScreen.DETAIL -> "元素详情"
    AppScreen.NOTES -> "元素笔记"
    AppScreen.COMPARE -> "元素对比"
    AppScreen.SAVED -> "收藏与笔记"
    AppScreen.CHEMISTRY -> "化学物质与化学式"
    AppScreen.CALCULATOR -> "摩尔质量计算"
    AppScreen.ISOTOPES -> "同位素搜索"
    AppScreen.REFERENCE_TABLES -> "数据表"
    AppScreen.REACTIONS -> "化学反应与术语"
    AppScreen.SETTINGS -> "设置"
    AppScreen.ABOUT -> "关于与隐私"
}

@Composable
private fun MainNavigationBar(
    selectedScreen: AppScreen,
    viewModel: AppViewModel,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(
                horizontal = AppVisualTokens.NavigationInset,
                vertical = 4.dp,
            ),
    ) {
        NavigationBar(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppVisualTokens.NavigationHeight)
                .clip(RoundedCornerShape(AppVisualTokens.NavigationRadius)),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
        ) {
            AppNavigationItem(
                selected = selectedScreen == AppScreen.TABLE,
                label = "周期表",
                actionLabel = "打开周期表",
                onClick = viewModel::openTable,
                icon = { Icon(Icons.Default.GridView, contentDescription = null) },
            )
            AppNavigationItem(
                selected = selectedScreen == AppScreen.SEARCH,
                label = "搜索",
                actionLabel = "打开元素搜索",
                onClick = viewModel::openSearch,
                icon = { Icon(Icons.Default.Search, contentDescription = null) },
            )
            AppNavigationItem(
                selected = selectedScreen == AppScreen.LIST,
                label = "列表",
                actionLabel = "打开元素列表",
                onClick = viewModel::openElementList,
                icon = { Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = null) },
            )
            AppNavigationItem(
                selected = selectedScreen == AppScreen.REFERENCE_TABLES,
                label = "数据表",
                actionLabel = "打开数据表",
                onClick = viewModel::openReferenceTablesTab,
                icon = { Icon(Icons.Default.TableChart, contentDescription = null) },
            )
            AppNavigationItem(
                selected = selectedScreen == AppScreen.TOOLS,
                label = "更多",
                actionLabel = "打开更多工具",
                onClick = viewModel::openTools,
                icon = { Icon(Icons.Default.MoreVert, contentDescription = null) },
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
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.onSurface,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        icon = {
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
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
    )
}

@Composable
private fun AboutPrivacyDestination(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "关于与隐私",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "版本、数据与许可",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(AppVisualTokens.PageGutter),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AboutInfoSection(
                title = "元素周期表维护版",
                body = "版本 ${BuildConfig.VERSION_NAME}\n" +
                    "离线元素数据与化学参考工具。",
            )
            AboutInfoSection(
                title = "隐私说明",
                body = "收藏、笔记和外观偏好默认保存在本机，不会随更新上传。" +
                    "更新检查会访问配置的发布地址。",
            )
            AboutInfoSection(
                title = "数据与来源",
                body = "元素与化学参考数据随应用离线打包；导出备份仅在用户主动操作时写入所选位置。",
            )
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text("打开应用设置")
            }
        }
    }
}

@Composable
private fun AboutInfoSection(
    title: String,
    body: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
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

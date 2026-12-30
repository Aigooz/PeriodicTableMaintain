package io.github.periodictable.maintain.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.ElementExtendedProperties
import io.github.periodictable.maintain.data.ElementExtendedPropertyData
import io.github.periodictable.maintain.data.ElementJsonParser
import io.github.periodictable.maintain.data.ElementProperties
import io.github.periodictable.maintain.data.ElementPropertyData
import io.github.periodictable.maintain.data.ElementRepository
import io.github.periodictable.maintain.data.ElementSortField
import io.github.periodictable.maintain.data.sortElements
import io.github.periodictable.maintain.data.IsotopeParseResult
import io.github.periodictable.maintain.data.MolarMassCalculator
import io.github.periodictable.maintain.data.MolarMassResult
import io.github.periodictable.maintain.data.MolecularDipoleData
import io.github.periodictable.maintain.data.NoteDraftPersistence
import io.github.periodictable.maintain.data.NoteDraftStore
import io.github.periodictable.maintain.data.NoteWritePolicy
import io.github.periodictable.maintain.data.RestoredNoteDraft
import io.github.periodictable.maintain.data.SavedNote
import io.github.periodictable.maintain.data.BackupFileWriter
import io.github.periodictable.maintain.data.ChemistryReferenceData
import io.github.periodictable.maintain.data.CompoundKind
import io.github.periodictable.maintain.data.CompoundReference
import io.github.periodictable.maintain.data.UserDataBackupReader
import io.github.periodictable.maintain.data.UserDataBackupCodec
import io.github.periodictable.maintain.data.UserDataLimits
import io.github.periodictable.maintain.data.UserDataServices
import io.github.periodictable.maintain.data.UserDataStore
import io.github.periodictable.maintain.data.UserDataWriteQueue
import io.github.periodictable.maintain.BuildConfig
import io.github.periodictable.maintain.update.PendingUpdate
import io.github.periodictable.maintain.update.ReleaseAsset
import io.github.periodictable.maintain.update.ReleaseInfo
import io.github.periodictable.maintain.update.ReleaseLookupResult
import io.github.periodictable.maintain.update.UpdateClient
import io.github.periodictable.maintain.update.UpdateManifest
import io.github.periodictable.maintain.update.UpdatePhase
import io.github.periodictable.maintain.update.UpdateUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class ThemeMode(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    ;

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

data class MaintainState(
    val elements: List<Element> = emptyList(),
    val selectedElementNumber: Int = 0,
    val compareNumbers: List<Int> = emptyList(),
    val isotopes: Map<Int, List<io.github.periodictable.maintain.data.Isotope>> = emptyMap(),
    val elementProperties: Map<Int, ElementProperties> = emptyMap(),
    val elementPropertySources: Map<
        String,
        io.github.periodictable.maintain.data.ElementPropertySource,
        > = emptyMap(),
    val elementExtendedProperties: Map<Int, ElementExtendedProperties> = emptyMap(),
    val query: String = "",
    val elementSearchField: ElementSearchField = ElementSearchField.ALL,
    val category: ElementCategory? = null,
    val favorites: Set<Int> = emptySet(),
    val selectedElement: Element? = null,
    val screen: AppScreen = AppScreen.TABLE,
    val detailOrigin: AppScreen = AppScreen.TABLE,
    val compareOrigin: AppScreen = AppScreen.TABLE,
    val toolOriginStack: List<AppScreen> = emptyList(),
    val calculatorOrigin: AppScreen = AppScreen.TABLE,
    val compare: List<Element> = emptyList(),
    val noteDraft: String = "",
    val noteDraftDirty: Boolean = false,
    val noteDraftHadContent: Boolean = false,
    val noteSaving: Boolean = false,
    val noteError: String? = null,
    val noteErrorIsLoadFailure: Boolean = false,
    val noteLoadPending: Boolean = false,
    val noteLoadFailed: Boolean = false,
    val noteDiscardRequested: Boolean = false,
    val pendingElementNumber: Int = 0,
    val savedNotes: List<SavedNote> = emptyList(),
    val saveListError: String? = null,
    val saveListLoading: Boolean = false,
    val formula: String = "",
    val molarMassResult: MolarMassResult? = null,
    val formulaError: String? = null,
    val compounds: List<CompoundReference> = emptyList(),
    val chemistryQuery: String = "",
    val chemistryKind: CompoundKind? = null,
    val chemistryReferences: ChemistryReferenceData = ChemistryReferenceData(),
    val molecularDipoles: MolecularDipoleData = MolecularDipoleData(),
    val compoundDataWarning: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val preferGrid: Boolean = true,
    val tableForm: PeriodicTableForm = PeriodicTableForm.IUPAC,
    val cellMetric: ElementCellMetric = ElementCellMetric.NONE,
    val sortField: ElementSortField? = null,
    val sortAscending: Boolean = true,
    val lanthanidesExpanded: Boolean = true,
    val actinidesExpanded: Boolean = true,
    val tableZoom: Float = PeriodicTablePreferences.DEFAULT_ZOOM,
    val sortOptionsOpen: Boolean = false,
    val dataWarning: String? = null,
    val userDataRecoveryAvailable: Boolean = false,
    val userDataClearing: Boolean = false,
    val update: UpdateUiState = UpdateUiState(),
    val notice: String? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

enum class AppScreen {
    TABLE,
    SEARCH,
    LIST,
    TOOLS,
    DETAIL,
    NOTES,
    COMPARE,
    SAVED,
    CHEMISTRY,
    CALCULATOR,
    ISOTOPES,
    REFERENCE_TABLES,
    REACTIONS,
    SETTINGS,
    ABOUT,
}

internal enum class ScreenBackAction {
    TABLE,
    DETAIL_ORIGIN,
    NOTE_EDITOR,
    COMPARE_ORIGIN,
    CALCULATOR_ORIGIN,
    TOOL_ORIGIN,
}

internal fun screenBackAction(screen: AppScreen): ScreenBackAction = when (screen) {
    AppScreen.DETAIL -> ScreenBackAction.DETAIL_ORIGIN
    AppScreen.NOTES -> ScreenBackAction.NOTE_EDITOR
    AppScreen.COMPARE -> ScreenBackAction.COMPARE_ORIGIN
    AppScreen.CALCULATOR -> ScreenBackAction.CALCULATOR_ORIGIN
    AppScreen.SAVED,
    AppScreen.CHEMISTRY,
    AppScreen.ISOTOPES,
    AppScreen.REFERENCE_TABLES,
    AppScreen.REACTIONS,
    AppScreen.SETTINGS,
    AppScreen.ABOUT,
    -> ScreenBackAction.TOOL_ORIGIN
    AppScreen.TABLE,
    AppScreen.SEARCH,
    AppScreen.LIST,
    AppScreen.TOOLS,
    -> ScreenBackAction.TABLE
}

internal const val MAX_TOOL_ORIGIN_STACK_SIZE = 16

internal data class ToolOriginPop(
    val origin: AppScreen?,
    val remaining: List<AppScreen>,
)

internal fun pushToolOrigin(
    stack: List<AppScreen>,
    origin: AppScreen,
    maxSize: Int = MAX_TOOL_ORIGIN_STACK_SIZE,
): List<AppScreen> {
    val limit = maxSize.coerceAtLeast(1)
    val current = stack.takeLast(limit)
    if (current.lastOrNull() == origin) return current
    return (current + origin).takeLast(limit)
}

internal fun popToolOrigin(stack: List<AppScreen>): ToolOriginPop =
    if (stack.isEmpty()) {
        ToolOriginPop(origin = null, remaining = emptyList())
    } else {
        ToolOriginPop(
            origin = stack.last(),
            remaining = stack.dropLast(1),
        )
    }

internal fun calculatorReturnTarget(
    origin: AppScreen,
    hasSelectedElement: Boolean,
): AppScreen = when (origin) {
    AppScreen.DETAIL -> if (hasSelectedElement) AppScreen.DETAIL else AppScreen.TABLE
    AppScreen.TABLE,
    AppScreen.SEARCH,
    AppScreen.LIST,
    AppScreen.TOOLS,
    AppScreen.SAVED,
    AppScreen.CHEMISTRY,
    AppScreen.SETTINGS,
    AppScreen.ABOUT,
    -> origin
    else -> AppScreen.TABLE
}

internal fun toolReturnTarget(
    origin: AppScreen,
    hasSelectedElement: Boolean,
): AppScreen = when (origin) {
    AppScreen.DETAIL -> if (hasSelectedElement) AppScreen.DETAIL else AppScreen.TABLE
    AppScreen.TABLE,
    AppScreen.SEARCH,
    AppScreen.LIST,
    AppScreen.TOOLS,
    AppScreen.ABOUT,
    AppScreen.CHEMISTRY,
    AppScreen.SAVED,
    AppScreen.ISOTOPES,
    AppScreen.REFERENCE_TABLES,
    AppScreen.REACTIONS,
    AppScreen.SETTINGS,
    -> origin
    else -> AppScreen.TABLE
}

internal fun detailBackLabel(origin: AppScreen): String = when (origin) {
    AppScreen.TABLE -> "返回周期表"
    AppScreen.SEARCH -> "返回元素搜索"
    AppScreen.LIST -> "返回元素列表"
    AppScreen.SAVED -> "返回收藏"
    AppScreen.ISOTOPES -> "返回同位素"
    AppScreen.TOOLS -> "返回更多"
    AppScreen.SETTINGS -> "返回设置"
    AppScreen.ABOUT -> "返回关于与隐私"
    else -> "返回工具"
}

internal fun chemistryKindFromStorage(value: String?): CompoundKind? =
    value?.let { stored -> CompoundKind.entries.firstOrNull { it.name == stored } }

class AppViewModel(
    private val repository: ElementRepository,
    private val userDataStore: UserDataStore,
    private val userDataWrites: UserDataWriteQueue,
    private val noteDrafts: NoteDraftStore,
    private val savedStateHandle: SavedStateHandle,
    private val applicationContext: Context,
    private val updateClient: UpdateClient,
) : ViewModel() {
    private val restoredPendingUpdate = restorePendingUpdate()
    private val _state = MutableStateFlow(
        MaintainState(
            query = savedStateHandle[KEY_QUERY] ?: "",
            elementSearchField = savedStateHandle.get<String>(KEY_ELEMENT_SEARCH_FIELD)
                ?.let { value ->
                    ElementSearchField.entries.firstOrNull { it.name == value }
                }
                ?: ElementSearchField.ALL,
            category = savedStateHandle.get<String>(KEY_CATEGORY)
                ?.let { ElementCategory.fromId(it) }
                ?.takeUnless { it == ElementCategory.UNKNOWN },
            screen = savedStateHandle.get<String>(KEY_SCREEN)
                ?.let { runCatching { AppScreen.valueOf(it) }.getOrNull() }
                ?: AppScreen.TABLE,
            detailOrigin = savedStateHandle.get<String>(KEY_DETAIL_ORIGIN)
                ?.let { runCatching { AppScreen.valueOf(it) }.getOrNull() }
                ?: AppScreen.TABLE,
            compareOrigin = savedStateHandle.get<String>(KEY_COMPARE_ORIGIN)
                ?.let { runCatching { AppScreen.valueOf(it) }.getOrNull() }
                ?: AppScreen.TABLE,
            toolOriginStack = restoreToolOriginStack(savedStateHandle),
            calculatorOrigin = savedStateHandle.get<String>(KEY_CALCULATOR_ORIGIN)
                ?.let { runCatching { AppScreen.valueOf(it) }.getOrNull() }
                ?: AppScreen.TABLE,
            noteDraft = savedStateHandle[KEY_NOTE_DRAFT] ?: "",
            noteDraftDirty = savedStateHandle.get<Boolean>(KEY_NOTE_DRAFT_DIRTY) ?: false,
            noteDraftHadContent = savedStateHandle.get<Boolean>(KEY_NOTE_DRAFT_HAD_CONTENT) ?: false,
            noteLoadPending = savedStateHandle.get<Int>(KEY_SELECTED_ELEMENT) in 1..118 &&
                savedStateHandle.get<Boolean>(KEY_NOTE_LOAD_FAILED) != true,
            noteLoadFailed = savedStateHandle.get<Boolean>(KEY_NOTE_LOAD_FAILED) ?: false,
            pendingElementNumber = savedStateHandle.get<Int>(KEY_PENDING_ELEMENT) ?: 0,
            selectedElementNumber = savedStateHandle.get<Int>(KEY_SELECTED_ELEMENT) ?: 0,
            compareNumbers = savedStateHandle.get<IntArray>(KEY_COMPARE_NUMBERS)?.toList() ?: emptyList(),
            formula = savedStateHandle[KEY_FORMULA] ?: "",
            chemistryQuery = savedStateHandle[KEY_CHEMISTRY_QUERY] ?: "",
            chemistryKind = chemistryKindFromStorage(savedStateHandle[KEY_CHEMISTRY_KIND]),
            themeMode = ThemeMode.fromStorage(savedStateHandle[KEY_THEME_MODE]),
            preferGrid = savedStateHandle.get<Boolean>(KEY_PREFER_GRID) ?: true,
            tableForm = PeriodicTableForm.fromStorage(savedStateHandle[KEY_TABLE_FORM]),
            cellMetric = ElementCellMetric.fromStorage(savedStateHandle[KEY_CELL_METRIC]),
            sortField = savedStateHandle.get<String>(KEY_SORT_FIELD)
                ?.let { value -> ElementSortField.entries.firstOrNull { it.name == value } },
            sortAscending = savedStateHandle.get<Boolean>(KEY_SORT_ASCENDING) ?: true,
            lanthanidesExpanded = savedStateHandle.get<Boolean>(KEY_LANTHANIDES_EXPANDED)
                ?: savedStateHandle.get<Boolean>(KEY_SHOW_FBLOCK)
                ?: true,
            actinidesExpanded = savedStateHandle.get<Boolean>(KEY_ACTINIDES_EXPANDED)
                ?: savedStateHandle.get<Boolean>(KEY_SHOW_FBLOCK)
                ?: true,
            tableZoom = savedStateHandle.get<Float>(KEY_TABLE_ZOOM)
                ?.takeIf(Float::isFinite)
                ?.coerceIn(
                    PeriodicTablePreferences.MIN_ZOOM,
                    PeriodicTablePreferences.MAX_ZOOM,
                )
                ?: PeriodicTablePreferences.DEFAULT_ZOOM,
            update = restoredPendingUpdate?.let { pending ->
                UpdateUiState(
                    phase = UpdatePhase.READY_TO_INSTALL,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    releaseTag = pending.release.tagName,
                    latestVersionName = pending.manifest.versionName,
                    latestVersionCode = pending.manifest.versionCode,
                    releaseNotes = pending.manifest.releaseNotes.ifBlank { pending.release.body },
                    releaseUrl = pending.release.pageUrl,
                    downloadedBytes = pending.manifest.apkByteSize,
                    totalBytes = pending.manifest.apkByteSize,
                    message = "已恢复待安装的更新包，可继续安装。",
                    pending = pending,
                )
            } ?: UpdateUiState(
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE,
            ),
        ),
    )
    val state: StateFlow<MaintainState> = _state.asStateFlow()
    private var noteLoadGeneration = 0
    private var persistedDraft: RestoredNoteDraft? = null
    private var persistedDraftApplied = false
    private var favoriteIntentRevision = 0L
    private val latestFavoriteRevisionByElement = mutableMapOf<Int, Long>()
    private var latestThemeRevision = 0L
    private var latestGridRevision = 0L
    private var latestTableRevision = 0L
    private var latestMetricRevision = 0L
    private var latestSortFieldRevision = 0L
    private var latestSortDirectionRevision = 0L
    private var latestLanthanideRevision = 0L
    private var latestActinideRevision = 0L
    private var latestZoomRevision = 0L
    private var userDataMutationRevision = 0L
    private var loadGeneration = 0
    private var persistedThemeMode = _state.value.themeMode
    private var persistedPreferGrid = _state.value.preferGrid
    private var persistedTableForm = _state.value.tableForm
    private var persistedCellMetric = _state.value.cellMetric
    private var persistedSortField = _state.value.sortField
    private var persistedSortAscending = _state.value.sortAscending
    private var persistedLanthanidesExpanded = _state.value.lanthanidesExpanded
    private var persistedActinidesExpanded = _state.value.actinidesExpanded
    private var persistedTableZoom = _state.value.tableZoom
    private var tableZoomPersistJob: Job? = null
    private var dataLoaded = false
    private var supplementaryDataLoaded = false
    private var userDataLoadJob: Job? = null
    private var supplementaryLoadJob: Job? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    @Volatile
    private var updateDownloadRequestId = 0L
    private var availableUpdate: ReleaseLookupResult.UpdateAvailable? = null
    private val noteDraftPersistence = NoteDraftPersistence(
        scope = viewModelScope,
        ioDispatcher = Dispatchers.IO,
        writeDraft = noteDrafts::write,
        deleteDrafts = noteDrafts::delete,
    )
    private var noteDraftPersistenceFailureNotified = false
    private val selectedElementNumber: Int
        get() = savedStateHandle.get<Int>(KEY_SELECTED_ELEMENT) ?: 0
    private val compareNumbers: List<Int>
        get() = savedStateHandle.get<IntArray>(KEY_COMPARE_NUMBERS)?.toList() ?: emptyList()
    init {
        savedStateHandle.getStateFlow(KEY_COMPARE_NUMBERS, IntArray(0)).let { flow ->
            viewModelScope.launch {
                flow.collect { storedNumbers ->
                    val numbers = storedNumbers.toList()
                    val current = _state.value
                    if (current.elements.isEmpty()) {
                        _state.value = current.copy(compareNumbers = numbers)
                    } else {
                        val resolved = numbers.mapNotNull { number ->
                            current.elements.firstOrNull { it.atomicNumber == number }
                        }
                        _state.value = current.copy(
                            compareNumbers = resolved.map { it.atomicNumber },
                            compare = resolved,
                        )
                    }
                }
            }
        }
        loadData()
        viewModelScope.launch {
            val draft = withContext(Dispatchers.IO) {
                runCatching {
                    (1..118).firstNotNullOfOrNull { number ->
                        noteDrafts.read(number)
                    }
                }.getOrNull()
            }
            persistedDraft = draft
            applyPersistedDraftIfReady()
        }
    }

    fun reload() {
        if (_state.value.loading) return
        loadGeneration++
        dataLoaded = false
        supplementaryDataLoaded = false
        userDataLoadJob?.cancel()
        userDataLoadJob = null
        supplementaryLoadJob?.cancel()
        supplementaryLoadJob = null
        _state.update { it.copy(loading = true, error = null) }
        loadData()
    }

    /**
     * Starts the large isotope/reference snapshot only after the first visible frame has been
     * composed. The base 118-element table can then render without competing with thousands of
     * supplementary records for CPU time.
     */
    fun ensureSupplementaryData() {
        if (!dataLoaded || supplementaryDataLoaded) return
        val job = supplementaryLoadJob ?: return
        if (job.isCompleted) return
        if (!job.isActive) job.start()
    }

    private suspend fun loadPreferencesSnapshot(): PreferencesSnapshot =
        withContext(Dispatchers.IO) {
            val preferencesResult = runCatching { userDataStore.allPreferences() }
            val preferences = preferencesResult.getOrDefault(emptyMap())
            PreferencesSnapshot(
                preferencesAvailable = preferencesResult.isSuccess,
                preferGrid = preferences[PREF_PREFER_GRID]?.toBooleanStrictOrNull(),
                themeMode = ThemeMode.fromStorage(preferences[PREF_THEME_MODE]),
                tableForm = PeriodicTableForm.fromStorage(preferences[PREF_TABLE_FORM]),
                cellMetric = ElementCellMetric.fromStorage(preferences[PREF_CELL_METRIC]),
                sortField = preferences[PREF_SORT_FIELD]
                    ?.let { value ->
                        ElementSortField.entries.firstOrNull { it.name == value }
                    },
                sortAscending = preferences[PREF_SORT_ASCENDING]?.toBooleanStrictOrNull(),
                lanthanidesExpanded =
                    preferences[PREF_LANTHANIDES_EXPANDED]?.toBooleanStrictOrNull()
                        ?: preferences[PREF_SHOW_FBLOCK]?.toBooleanStrictOrNull(),
                actinidesExpanded =
                    preferences[PREF_ACTINIDES_EXPANDED]?.toBooleanStrictOrNull()
                        ?: preferences[PREF_SHOW_FBLOCK]?.toBooleanStrictOrNull(),
                tableZoom = preferences[PREF_TABLE_ZOOM]
                    ?.toFloatOrNull()
                    ?.takeIf(Float::isFinite)
                    ?.coerceIn(
                        PeriodicTablePreferences.MIN_ZOOM,
                        PeriodicTablePreferences.MAX_ZOOM,
                    )
                    ?: PeriodicTablePreferences.DEFAULT_ZOOM,
                lastUpdateCheckEpochMillis = preferences[PREF_LAST_UPDATE_CHECK_MS]
                    ?.toLongOrNull()
                    ?.takeIf { it > 0L },
            )
        }

    private suspend fun loadUserData(preferences: PreferencesSnapshot): UserDataSnapshot =
        withContext(Dispatchers.IO) {
            val favoritesResult = runCatching { userDataStore.favoriteNumbers() }
            val notesResult = runCatching { userDataStore.notes() }
            UserDataSnapshot(
                favorites = favoritesResult.getOrDefault(emptySet()),
                notes = notesResult.getOrDefault(emptyList()),
                preferencesAvailable = preferences.preferencesAvailable,
                preferGrid = preferences.preferGrid,
                themeMode = preferences.themeMode,
                tableForm = preferences.tableForm,
                cellMetric = preferences.cellMetric,
                sortField = preferences.sortField,
                sortAscending = preferences.sortAscending,
                lanthanidesExpanded = preferences.lanthanidesExpanded,
                actinidesExpanded = preferences.actinidesExpanded,
                tableZoom = preferences.tableZoom,
                loadFailed = !preferences.preferencesAvailable ||
                    favoritesResult.isFailure ||
                    notesResult.isFailure,
            )
        }

    private suspend fun loadScientificData(): ScientificData =
        withContext(Dispatchers.IO) {
            coroutineScope {
                val isotopeDeferred = async { runCatching { repository.isotopeData } }
                val propertiesDeferred = async { runCatching { repository.elementProperties } }
                val extendedPropertiesDeferred = async {
                    runCatching { repository.elementExtendedProperties }
                }
                val compoundReferencesDeferred = async {
                    runCatching { repository.compoundReferences }
                }
                val chemistryReferencesDeferred = async {
                    runCatching { repository.chemistryReferences }
                }
                val molecularDipolesDeferred = async {
                    runCatching { repository.molecularDipoles }
                }

                val isotopeResult = isotopeDeferred.await()
                val propertiesResult = propertiesDeferred.await()
                val extendedPropertiesResult = extendedPropertiesDeferred.await()
                val compoundReferencesResult = compoundReferencesDeferred.await()
                val chemistryReferencesResult = chemistryReferencesDeferred.await()
                val molecularDipolesResult = molecularDipolesDeferred.await()
                val isotopeData = isotopeResult.getOrElse { IsotopeParseResult(emptyMap(), 0) }
                val propertyData = propertiesResult.getOrElse { ElementPropertyData() }
                val extendedPropertyData = extendedPropertiesResult.getOrElse {
                    ElementExtendedPropertyData()
                }
                val compoundReferenceData = compoundReferencesResult.getOrElse {
                    io.github.periodictable.maintain.data.CompoundReferenceData()
                }
                val chemistryReferenceData = chemistryReferencesResult.getOrElse {
                    ChemistryReferenceData()
                }
                ScientificData(
                    isotopes = isotopeData.byElement,
                    elementProperties = propertyData.byElement,
                    elementPropertySources = propertyData.sources,
                    elementExtendedProperties = extendedPropertyData.byElement,
                    compounds = compoundReferenceData.compounds,
                    chemistryReferences = chemistryReferenceData,
                    molecularDipoles = molecularDipolesResult.getOrElse { MolecularDipoleData() },
                    rejectedIsotopes = isotopeData.rejectedRecords,
                    isotopeLoadFailed = isotopeResult.isFailure,
                    propertyLoadFailed = propertiesResult.isFailure,
                    extendedPropertyLoadFailed = extendedPropertiesResult.isFailure,
                    compoundLoadFailed = compoundReferencesResult.isFailure,
                    rejectedCompounds = compoundReferenceData.rejectedRecords,
                    chemistryReferenceLoadFailed = chemistryReferencesResult.isFailure,
                    rejectedChemistryReferences = chemistryReferenceData.rejectedRecords,
                    molecularDipoleLoadFailed = molecularDipolesResult.isFailure,
                    rejectedMolecularDipoles = molecularDipolesResult
                        .getOrElse { MolecularDipoleData() }
                        .rejectedRecords,
                )
            }
        }

    private fun loadData() {
        val generation = ++loadGeneration
        viewModelScope.launch {
            val baseDeferred = async(Dispatchers.IO) {
                runCatching {
                    repository.elements.also { elements ->
                        val issues = ElementJsonParser.validate(elements)
                        check(issues.isEmpty()) { issues.joinToString("；") }
                    }
                }
            }
            val preferences = loadPreferencesSnapshot()
            val base = baseDeferred.await()
            val elements = base.getOrElse { throwable ->
                if (generation != loadGeneration) return@launch
                _state.update {
                    it.copy(
                        loading = false,
                        error = throwable.message ?: "离线数据无法读取",
                    )
                }
                return@launch
            }
            if (generation != loadGeneration) return@launch

            val preferencesAvailable = preferences.preferencesAvailable
            if (preferencesAvailable && latestThemeRevision == 0L) {
                persistedThemeMode = preferences.themeMode
            }
            if (preferencesAvailable && latestGridRevision == 0L) {
                persistedPreferGrid = preferences.preferGrid ?: _state.value.preferGrid
            }
            if (preferencesAvailable && latestTableRevision == 0L) {
                persistedTableForm = preferences.tableForm
            }
            if (preferencesAvailable && latestMetricRevision == 0L) {
                persistedCellMetric = preferences.cellMetric
            }
            if (preferencesAvailable && latestSortFieldRevision == 0L) {
                persistedSortField = preferences.sortField
            }
            if (preferencesAvailable && latestSortDirectionRevision == 0L) {
                persistedSortAscending = preferences.sortAscending ?: _state.value.sortAscending
            }
            if (preferencesAvailable && latestLanthanideRevision == 0L) {
                persistedLanthanidesExpanded =
                    preferences.lanthanidesExpanded ?: _state.value.lanthanidesExpanded
            }
            if (preferencesAvailable && latestActinideRevision == 0L) {
                persistedActinidesExpanded =
                    preferences.actinidesExpanded ?: _state.value.actinidesExpanded
            }
            if (preferencesAvailable && latestZoomRevision == 0L) {
                persistedTableZoom = preferences.tableZoom
            }
            val initialSelectedNumber = selectedElementNumber
            _state.update { current ->
                current.copy(
                    elements = elements,
                    selectedElement = initialSelectedNumber
                        .takeIf { it in 1..118 }
                        ?.let { number -> elements.firstOrNull { it.atomicNumber == number } },
                    compare = compareNumbers.mapNotNull { number ->
                        elements.firstOrNull { it.atomicNumber == number }
                    },
                    themeMode = if (preferencesAvailable && latestThemeRevision == 0L) {
                        preferences.themeMode
                    } else {
                        current.themeMode
                    },
                    preferGrid = if (preferencesAvailable && latestGridRevision == 0L) {
                        preferences.preferGrid ?: current.preferGrid
                    } else {
                        current.preferGrid
                    },
                    tableForm = if (preferencesAvailable && latestTableRevision == 0L) {
                        preferences.tableForm
                    } else {
                        current.tableForm
                    },
                    cellMetric = if (preferencesAvailable && latestMetricRevision == 0L) {
                        preferences.cellMetric
                    } else {
                        current.cellMetric
                    },
                    sortField = if (preferencesAvailable && latestSortFieldRevision == 0L) {
                        preferences.sortField
                    } else {
                        current.sortField
                    },
                    sortAscending = if (
                        preferencesAvailable &&
                        latestSortDirectionRevision == 0L
                    ) {
                        preferences.sortAscending ?: current.sortAscending
                    } else {
                        current.sortAscending
                    },
                    lanthanidesExpanded = if (
                        preferencesAvailable &&
                        latestLanthanideRevision == 0L
                    ) {
                        preferences.lanthanidesExpanded ?: current.lanthanidesExpanded
                    } else {
                        current.lanthanidesExpanded
                    },
                    actinidesExpanded = if (
                        preferencesAvailable &&
                        latestActinideRevision == 0L
                    ) {
                        preferences.actinidesExpanded ?: current.actinidesExpanded
                    } else {
                        current.actinidesExpanded
                    },
                    tableZoom = if (preferencesAvailable && latestZoomRevision == 0L) {
                        preferences.tableZoom
                    } else {
                        current.tableZoom
                    },
                    loading = false,
                    error = null,
                )
            }
            if (initialSelectedNumber in 1..118) loadNote(initialSelectedNumber)
            dataLoaded = true
            openPendingElementIfReady()
            scheduleAutomaticUpdateCheck(preferences.lastUpdateCheckEpochMillis)

            val userDataRevision = userDataMutationRevision
            userDataLoadJob = viewModelScope.launch {
                runCatching { loadUserData(preferences) }.onSuccess { data ->
                    if (generation != loadGeneration) return@onSuccess
                    val themeRevision = latestThemeRevision
                    val gridRevision = latestGridRevision
                    val tableRevision = latestTableRevision
                    val metricRevision = latestMetricRevision
                    val sortFieldRevision = latestSortFieldRevision
                    val sortDirectionRevision = latestSortDirectionRevision
                    val lanthanideRevision = latestLanthanideRevision
                    val actinideRevision = latestActinideRevision
                    val zoomRevision = latestZoomRevision
                    val preferencesAvailable = data.preferencesAvailable
                    if (preferencesAvailable && themeRevision == 0L) {
                        persistedThemeMode = data.themeMode
                    }
                    if (preferencesAvailable && gridRevision == 0L) {
                        persistedPreferGrid = data.preferGrid ?: _state.value.preferGrid
                    }
                    if (preferencesAvailable && tableRevision == 0L) {
                        persistedTableForm = data.tableForm
                    }
                    if (preferencesAvailable && metricRevision == 0L) {
                        persistedCellMetric = data.cellMetric
                    }
                    if (preferencesAvailable && sortFieldRevision == 0L) {
                        persistedSortField = data.sortField
                    }
                    if (preferencesAvailable && sortDirectionRevision == 0L) {
                        persistedSortAscending = data.sortAscending ?: _state.value.sortAscending
                    }
                    if (preferencesAvailable && lanthanideRevision == 0L) {
                        persistedLanthanidesExpanded =
                            data.lanthanidesExpanded ?: _state.value.lanthanidesExpanded
                    }
                    if (preferencesAvailable && actinideRevision == 0L) {
                        persistedActinidesExpanded =
                            data.actinidesExpanded ?: _state.value.actinidesExpanded
                    }
                    if (preferencesAvailable && zoomRevision == 0L) {
                        persistedTableZoom = data.tableZoom
                    }
                    val userMutationsUnchanged = userDataRevision == userDataMutationRevision
                    _state.update { current ->
                        current.copy(
                            favorites = if (userMutationsUnchanged) {
                                data.favorites
                            } else {
                                current.favorites
                            },
                            savedNotes = if (userMutationsUnchanged) {
                                data.notes
                            } else {
                                current.savedNotes
                            },
                            themeMode = if (preferencesAvailable && themeRevision == 0L) {
                                data.themeMode
                            } else {
                                current.themeMode
                            },
                            preferGrid = if (preferencesAvailable && gridRevision == 0L) {
                                data.preferGrid ?: current.preferGrid
                            } else {
                                current.preferGrid
                            },
                            tableForm = if (preferencesAvailable && tableRevision == 0L) {
                                data.tableForm
                            } else {
                                current.tableForm
                            },
                            cellMetric = if (preferencesAvailable && metricRevision == 0L) {
                                data.cellMetric
                            } else {
                                current.cellMetric
                            },
                            sortField = if (preferencesAvailable && sortFieldRevision == 0L) {
                                data.sortField
                            } else {
                                current.sortField
                            },
                            sortAscending = if (
                                preferencesAvailable &&
                                sortDirectionRevision == 0L
                            ) {
                                data.sortAscending ?: current.sortAscending
                            } else {
                                current.sortAscending
                            },
                            lanthanidesExpanded = if (
                                preferencesAvailable &&
                                lanthanideRevision == 0L
                            ) {
                                data.lanthanidesExpanded ?: current.lanthanidesExpanded
                            } else {
                                current.lanthanidesExpanded
                            },
                            actinidesExpanded = if (
                                preferencesAvailable &&
                                actinideRevision == 0L
                            ) {
                                data.actinidesExpanded ?: current.actinidesExpanded
                            } else {
                                current.actinidesExpanded
                            },
                            tableZoom = if (preferencesAvailable && zoomRevision == 0L) {
                                data.tableZoom
                            } else {
                                current.tableZoom
                            },
                            saveListError = if (data.loadFailed) {
                                "本机收藏、笔记或偏好暂时不可读，元素主表仍可正常使用。"
                            } else {
                                null
                            },
                            dataWarning = if (data.loadFailed) {
                                listOfNotNull(
                                    current.dataWarning,
                                    "本机收藏、笔记或偏好暂时不可读，元素主表仍可正常使用。",
                                ).distinct().joinToString(" ")
                            } else {
                                current.dataWarning
                            },
                            userDataRecoveryAvailable = data.loadFailed,
                        )
                    }
                    applyPersistedDraftIfReady()
                    openPendingElementIfReady()
                    if (!userMutationsUnchanged && !_state.value.userDataClearing) {
                        refreshSaved()
                    }
                }.onFailure { throwable ->
                    if (generation != loadGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            saveListError = "本机数据读取失败：${throwable.message ?: "本地数据库暂时不可读"}",
                            dataWarning = listOfNotNull(
                                it.dataWarning,
                                "本机收藏、笔记或偏好暂时不可读，元素主表仍可正常使用。",
                            ).distinct().joinToString(" "),
                            userDataRecoveryAvailable = true,
                        )
                    }
                }
            }

            supplementaryLoadJob = viewModelScope.launch(start = CoroutineStart.LAZY) {
                val dataResult = runCatching { loadScientificData() }
                if (generation != loadGeneration) return@launch
                dataResult.onSuccess { data ->
                    val scientificWarning = buildList {
                        if (data.isotopeLoadFailed) {
                            add("同位素数据暂时不可用，元素主表仍可正常浏览。")
                        } else if (data.rejectedIsotopes > 0) {
                            add("同位素数据中有 ${data.rejectedIsotopes} 条记录不满足字段约定，已安全跳过。")
                        }
                        if (data.propertyLoadFailed) {
                            add("补充性质数据暂时不可用，基础元素资料仍可正常浏览。")
                        }
                        if (data.extendedPropertyLoadFailed) {
                            add("材料、核性质与环境丰度数据暂时不可用，其余元素资料仍可正常浏览。")
                        }
                        if (data.chemistryReferenceLoadFailed) {
                            add("化学反应与术语数据暂时不可用，其他功能仍可正常使用。")
                        } else if (data.rejectedChemistryReferences > 0) {
                            add("化学参考数据中有 ${data.rejectedChemistryReferences} 条记录已安全跳过。")
                        }
                        if (data.molecularDipoleLoadFailed) {
                            add("分子电偶极矩数据暂时不可用，其他参考表仍可正常使用。")
                        } else if (data.rejectedMolecularDipoles > 0) {
                            add("分子电偶极矩数据中有 ${data.rejectedMolecularDipoles} 条记录已安全跳过。")
                        }
                    }.joinToString(" ").ifBlank { null }
                    _state.update { current ->
                        current.copy(
                            isotopes = data.isotopes,
                            elementProperties = data.elementProperties,
                            elementPropertySources = data.elementPropertySources,
                            elementExtendedProperties = data.elementExtendedProperties,
                            compounds = data.compounds,
                            chemistryReferences = data.chemistryReferences,
                            molecularDipoles = data.molecularDipoles,
                            dataWarning = listOfNotNull(
                                current.dataWarning,
                                scientificWarning,
                            ).distinct().joinToString(" ").ifBlank { null },
                            compoundDataWarning = when {
                                data.compoundLoadFailed ->
                                    "化学物质索引暂时不可用，元素与计算功能仍可正常使用。"
                                data.rejectedCompounds > 0 ->
                                    "化学物质索引中有 ${data.rejectedCompounds} 条记录未通过校验，已跳过。"
                                else -> null
                            },
                        )
                    }
                    applyPersistedDraftIfReady()
                    openPendingElementIfReady()
                    supplementaryDataLoaded = true
                    if (_state.value.screen == AppScreen.CALCULATOR &&
                        _state.value.formula.isNotBlank() &&
                        _state.value.molarMassResult == null
                    ) {
                        calculateMolarMass()
                    }
                }.onFailure { throwable ->
                    _state.update {
                        it.copy(
                            dataWarning = listOfNotNull(
                                it.dataWarning,
                                "补充化学数据暂时不可用，元素主表仍可正常浏览：" +
                                    (throwable.message ?: "未知错误"),
                            ).joinToString(" "),
                        )
                    }
                }
            }
        }
    }

    fun setQuery(value: String) {
        savedStateHandle[KEY_QUERY] = value
        _state.value = _state.value.copy(query = value)
    }

    fun setElementSearchField(value: ElementSearchField) {
        savedStateHandle[KEY_ELEMENT_SEARCH_FIELD] = value.name
        _state.value = _state.value.copy(elementSearchField = value)
    }

    fun setCategory(category: ElementCategory?) {
        savedStateHandle[KEY_CATEGORY] = category?.name
        _state.value = _state.value.copy(category = category)
    }

    fun setChemistryQuery(value: String) {
        savedStateHandle[KEY_CHEMISTRY_QUERY] = value
        _state.value = _state.value.copy(chemistryQuery = value)
    }

    fun setChemistryKind(kind: CompoundKind?) {
        savedStateHandle[KEY_CHEMISTRY_KIND] = kind?.name
        _state.value = _state.value.copy(chemistryKind = kind)
    }

    fun openElement(
        element: Element,
        origin: AppScreen = when (_state.value.screen) {
            AppScreen.TABLE,
            AppScreen.SEARCH,
            AppScreen.LIST,
            AppScreen.TOOLS,
            AppScreen.SAVED,
            -> _state.value.screen
            else -> AppScreen.TABLE
        },
    ) {
        if (_state.value.userDataClearing) {
            _state.update { it.copy(notice = "本机数据正在重置，请稍后再打开元素。") }
            return
        }
        clearPersistedDraftIfChangingElement(element.atomicNumber)
        savedStateHandle[KEY_SELECTED_ELEMENT] = element.atomicNumber
        savedStateHandle[KEY_DETAIL_ORIGIN] = origin.name
        _state.update {
            it.copy(
                selectedElement = element,
                selectedElementNumber = element.atomicNumber,
                detailOrigin = origin,
                noteDraft = "",
                noteDraftDirty = false,
                noteDraftHadContent = false,
                noteLoadPending = true,
                noteLoadFailed = false,
                noteDiscardRequested = false,
                screen = AppScreen.DETAIL,
            )
        }
        savedStateHandle[KEY_SCREEN] = AppScreen.DETAIL.name
        savedStateHandle[KEY_NOTE_DRAFT] = ""
        savedStateHandle[KEY_NOTE_DRAFT_DIRTY] = false
        savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = false
        savedStateHandle[KEY_NOTE_LOAD_FAILED] = false
        loadNote(element.atomicNumber)
    }

    fun requestElement(elementNumber: Int) {
        if (elementNumber !in 1..118) return
        if (_state.value.userDataClearing) {
            _state.update { it.copy(notice = "本机数据正在重置，请稍后再试。") }
            return
        }
        savedStateHandle[KEY_PENDING_ELEMENT] = elementNumber
        _state.update { it.copy(pendingElementNumber = elementNumber) }
        if (_state.value.screen == AppScreen.NOTES && _state.value.noteSaving) return
        if (_state.value.screen == AppScreen.NOTES && _state.value.noteDraftDirty) {
            _state.update { it.copy(noteDiscardRequested = true) }
            return
        }
        openPendingElementIfReady()
    }

    fun openTable() {
        commitTableZoomIfNeeded()
        persistCurrentDraft()
        clearToolOriginStack()
        savedStateHandle[KEY_PENDING_ELEMENT] = 0
        _state.update {
            it.copy(
                noteDiscardRequested = false,
                noteError = null,
                noteErrorIsLoadFailure = false,
                noteLoadFailed = false,
                pendingElementNumber = 0,
            )
        }
        navigateTo(AppScreen.TABLE)
    }

    fun openSearch() {
        openScreen(AppScreen.SEARCH)
    }

    fun openElementList() {
        openScreen(AppScreen.LIST)
    }

    fun openReferenceTablesTab() {
        clearToolOriginStack()
        openScreen(AppScreen.REFERENCE_TABLES)
    }

    fun openTools() {
        openScreen(AppScreen.TOOLS)
    }

    fun navigateBack() {
        val current = _state.value
        if (current.screen == AppScreen.NOTES && current.noteSaving) return
        when (screenBackAction(current.screen)) {
            ScreenBackAction.TABLE -> openTable()
            ScreenBackAction.DETAIL_ORIGIN -> openDetailOrigin()
            ScreenBackAction.NOTE_EDITOR -> backToDetail()
            ScreenBackAction.COMPARE_ORIGIN -> finishCompare()
            ScreenBackAction.CALCULATOR_ORIGIN -> backFromCalculator()
            ScreenBackAction.TOOL_ORIGIN -> backFromTool()
        }
    }

    fun flushNoteDraft() {
        persistCurrentDraft()
    }

    fun openScreen(screen: AppScreen) {
        if (screen != AppScreen.DETAIL && screen != AppScreen.NOTES) {
            commitTableZoomIfNeeded()
            if (screen == AppScreen.SEARCH ||
                screen == AppScreen.LIST ||
                screen == AppScreen.TOOLS
            ) {
                clearToolOriginStack()
            }
            if (screen == AppScreen.SAVED) {
                openSaved()
                return
            }
            if (_state.value.noteDraftDirty && _state.value.screen == AppScreen.NOTES) {
                _state.update { it.copy(noteDiscardRequested = true) }
                return
            }
            if (_state.value.screen == AppScreen.DETAIL) persistCurrentDraft()
            savedStateHandle[KEY_PENDING_ELEMENT] = 0
            _state.update {
                it.copy(
                    pendingElementNumber = 0,
                    noteError = null,
                    noteErrorIsLoadFailure = false,
                    noteLoadFailed = false,
                )
            }
            navigateTo(screen)
        }
    }

    fun backToDetail(force: Boolean = false) {
        if (_state.value.noteSaving) return
        if (!force && _state.value.noteDraftDirty) {
            _state.update { it.copy(noteDiscardRequested = true) }
            return
        }
        if (_state.value.selectedElement == null) {
            openTable()
        } else {
            persistCurrentDraft()
            navigateTo(AppScreen.DETAIL)
        }
    }

    fun continueEditingNote() {
        savedStateHandle[KEY_PENDING_ELEMENT] = 0
        _state.update { it.copy(noteDiscardRequested = false, pendingElementNumber = 0) }
    }

    fun retryLoadNote() {
        val element = _state.value.selectedElement ?: return
        if (_state.value.noteLoadPending || _state.value.noteDraftDirty) return
        _state.update {
            it.copy(
                noteLoadPending = true,
                noteLoadFailed = false,
                noteError = null,
                noteErrorIsLoadFailure = false,
                pendingElementNumber = 0,
            )
        }
        restoreSavedNote(element.atomicNumber)
    }

    fun discardNoteDraft() {
        if (_state.value.noteSaving) return
        val element = _state.value.selectedElement ?: run {
            openTable()
            return
        }
        val stored = _state.value.savedNotes
            .firstOrNull { it.elementNumber == element.atomicNumber }
            ?.text
            .orEmpty()
        if (_state.value.pendingElementNumber !in 1..118) {
            setRestorableNoteDraft(stored, dirty = false)
            savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = false
            savedStateHandle[KEY_NOTE_LOAD_FAILED] = false
            _state.update {
                it.copy(
                    noteDraft = stored,
                    noteDraftDirty = false,
                    noteDraftHadContent = false,
                    noteDiscardRequested = false,
                    noteError = null,
                    noteErrorIsLoadFailure = false,
                    noteLoadFailed = false,
                )
            }
        } else {
            savedStateHandle[KEY_NOTE_DRAFT] = ""
            savedStateHandle[KEY_NOTE_DRAFT_DIRTY] = false
            savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = false
            savedStateHandle[KEY_NOTE_LOAD_FAILED] = false
            _state.update {
                it.copy(
                    noteDraft = "",
                    noteDraftDirty = false,
                    noteDiscardRequested = false,
                    noteError = null,
                    noteErrorIsLoadFailure = false,
                    noteLoadFailed = false,
                    noteDraftHadContent = false,
                )
            }
        }
        discardPersistedDraft()
        if (_state.value.pendingElementNumber in 1..118) {
            openPendingElementIfReady()
        } else {
            navigateTo(AppScreen.DETAIL)
        }
    }

    fun openDetailOrigin() {
        persistCurrentDraft()
        navigateTo(_state.value.detailOrigin)
    }

    fun openNotes() {
        openNoteEditor()
    }

    fun openCompare() {
        val origin = when (_state.value.screen) {
            AppScreen.DETAIL,
            AppScreen.SAVED,
            AppScreen.SEARCH,
            AppScreen.LIST,
            AppScreen.TOOLS,
            -> _state.value.screen
            else -> _state.value.compareOrigin.takeUnless { it == AppScreen.COMPARE }
                ?: AppScreen.TABLE
        }
        savedStateHandle[KEY_COMPARE_ORIGIN] = origin.name
        navigateTo(AppScreen.COMPARE)
    }

    fun openSaved() {
        if (_state.value.noteSaving) return
        if (_state.value.userDataClearing) {
            _state.update { it.copy(notice = "本机数据正在重置，请稍候。") }
            return
        }
        if (_state.value.screen != AppScreen.SAVED) {
            setToolOriginStack(
                pushToolOrigin(_state.value.toolOriginStack, _state.value.screen),
            )
        }
        navigateTo(AppScreen.SAVED)
        refreshSaved()
    }

    fun refreshSaved() {
        if (_state.value.saveListLoading || _state.value.userDataClearing) return
        val refreshRevision = userDataMutationRevision
        _state.update { it.copy(saveListLoading = true, saveListError = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    userDataWrites.awaitIdle()
                    Triple(
                        userDataStore.favoriteNumbers(),
                        userDataStore.notes(),
                        userDataStore.allPreferences(),
                    )
                }
            }
            result.onSuccess { saved ->
                if (refreshRevision != userDataMutationRevision) {
                    _state.update { it.copy(saveListLoading = false) }
                    return@onSuccess
                }
                _state.update {
                    it.copy(
                        favorites = saved.first,
                        savedNotes = saved.second,
                        saveListError = null,
                        saveListLoading = false,
                        userDataRecoveryAvailable = false,
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        saveListError = "本机用户数据读取失败：${error.message ?: "本地数据库暂时不可读"}",
                        saveListLoading = false,
                    )
                }
            }
        }
    }

    fun recoverUserData() {
        if (_state.value.loading || _state.value.userDataClearing ||
            _state.value.noteSaving || _state.value.saveListLoading
        ) {
            return
        }
        _state.update {
            it.copy(
                userDataClearing = true,
                notice = "正在重置本机收藏、笔记和外观偏好…",
            )
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    userDataWrites.awaitIdle()
                    userDataWrites.recoverCorruptedDatabase().await().getOrThrow()
                }
            }
            result.onSuccess {
                userDataMutationRevision++
                noteLoadGeneration++
                persistedThemeMode = ThemeMode.SYSTEM
                persistedPreferGrid = true
                persistedTableForm = PeriodicTableForm.IUPAC
                persistedCellMetric = ElementCellMetric.NONE
                persistedSortField = null
                persistedSortAscending = true
                persistedLanthanidesExpanded = true
                persistedActinidesExpanded = true
                persistedTableZoom = PeriodicTablePreferences.DEFAULT_ZOOM
                latestThemeRevision++
                latestGridRevision++
                latestTableRevision++
                latestMetricRevision++
                latestSortFieldRevision++
                latestSortDirectionRevision++
                latestLanthanideRevision++
                latestActinideRevision++
                latestZoomRevision++
                tableZoomPersistJob?.cancel()
                savedStateHandle[KEY_NOTE_DRAFT] = ""
                savedStateHandle[KEY_NOTE_DRAFT_DIRTY] = false
                savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = false
                savedStateHandle[KEY_NOTE_LOAD_FAILED] = false
                discardPersistedDraft()
                savedStateHandle[KEY_THEME_MODE] = ThemeMode.SYSTEM.storageValue
                savedStateHandle[KEY_PREFER_GRID] = true
                savedStateHandle[KEY_TABLE_FORM] = PeriodicTableForm.IUPAC.storageValue
                savedStateHandle[KEY_CELL_METRIC] = ElementCellMetric.NONE.storageValue
                savedStateHandle[KEY_SORT_FIELD] = ""
                savedStateHandle[KEY_SORT_ASCENDING] = true
                savedStateHandle[KEY_SHOW_FBLOCK] = true
                savedStateHandle[KEY_LANTHANIDES_EXPANDED] = true
                savedStateHandle[KEY_ACTINIDES_EXPANDED] = true
                savedStateHandle[KEY_TABLE_ZOOM] = PeriodicTablePreferences.DEFAULT_ZOOM
                _state.update {
                    it.copy(
                        favorites = emptySet(),
                        savedNotes = emptyList(),
                        noteDraft = "",
                        noteDraftDirty = false,
                        noteDraftHadContent = false,
                        noteLoadPending = false,
                        noteLoadFailed = false,
                        noteError = null,
                        noteErrorIsLoadFailure = false,
                        saveListError = null,
                        userDataRecoveryAvailable = false,
                        userDataClearing = false,
                        themeMode = ThemeMode.SYSTEM,
                        preferGrid = true,
                        tableForm = PeriodicTableForm.IUPAC,
                        cellMetric = ElementCellMetric.NONE,
                        sortField = null,
                        sortAscending = true,
                        lanthanidesExpanded = true,
                        actinidesExpanded = true,
                        tableZoom = PeriodicTablePreferences.DEFAULT_ZOOM,
                        sortOptionsOpen = false,
                        notice = "本机收藏、笔记和外观偏好已重置。",
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        userDataClearing = false,
                        saveListError = "重置本机数据失败：${error.message ?: "无法删除损坏的数据库"}",
                    )
                }
            }
        }
    }

    fun openCalculator() {
        val origin = _state.value.screen.takeUnless { it == AppScreen.CALCULATOR }
            ?: _state.value.calculatorOrigin
        savedStateHandle[KEY_CALCULATOR_ORIGIN] = origin.name
        _state.update { it.copy(calculatorOrigin = origin) }
        openScreen(AppScreen.CALCULATOR)
    }

    fun openChemistry() {
        openToolScreen(AppScreen.CHEMISTRY)
    }

    fun openIsotopes() {
        openToolScreen(AppScreen.ISOTOPES)
    }

    fun openReferenceTables() {
        openToolScreen(AppScreen.REFERENCE_TABLES)
    }

    fun openReactions() {
        openToolScreen(AppScreen.REACTIONS)
    }

    fun backFromCalculator() {
        val origin = _state.value.calculatorOrigin
        savedStateHandle[KEY_CALCULATOR_ORIGIN] = AppScreen.TABLE.name
        _state.update { it.copy(calculatorOrigin = AppScreen.TABLE) }
        navigateTo(calculatorReturnTarget(origin, _state.value.selectedElement != null))
    }

    fun backFromTool() {
        val pop = popToolOrigin(_state.value.toolOriginStack)
        setToolOriginStack(pop.remaining)
        navigateTo(
            toolReturnTarget(
                origin = pop.origin ?: AppScreen.TABLE,
                hasSelectedElement = _state.value.selectedElement != null,
            ),
        )
    }

    fun openCalculatorForFormula(formula: String) {
        setFormula(formula)
        openCalculator()
        calculateMolarMass()
    }

    fun openAbout() {
        openToolScreen(AppScreen.ABOUT)
    }

    fun openSettings() {
        openToolScreen(AppScreen.SETTINGS)
    }

    private fun openToolScreen(screen: AppScreen) {
        val current = _state.value
        if (current.screen != screen) {
            setToolOriginStack(pushToolOrigin(current.toolOriginStack, current.screen))
        }
        openScreen(screen)
    }

    fun checkForUpdates() {
        startUpdateCheck(automatic = false)
    }

    private fun scheduleAutomaticUpdateCheck(lastCheckEpochMillis: Long?) {
        val now = System.currentTimeMillis()
        if (lastCheckEpochMillis != null &&
            now - lastCheckEpochMillis in 0 until AUTOMATIC_UPDATE_CHECK_INTERVAL_MS
        ) {
            return
        }
        viewModelScope.launch {
            delay(1_200)
            if (_state.value.update.pending == null && !_state.value.update.isBusy) {
                startUpdateCheck(automatic = true)
            }
        }
    }

    private fun startUpdateCheck(automatic: Boolean) {
        if (_state.value.update.isBusy) return
        updateDownloadRequestId++
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        updateClient.cancelActiveDownload()
        updateCheckJob?.cancel()
        availableUpdate = null
        clearPersistedPendingUpdate()
        _state.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.CHECKING,
                    message = "正在检查 GitHub 发布页…",
                    pending = null,
                    downloadedBytes = 0,
                    totalBytes = 0,
                    latestVersionName = "",
                    latestVersionCode = 0,
                    releaseNotes = "",
                ),
            )
        }
        updateCheckJob = viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { updateClient.checkForUpdate() }
            }.onSuccess { result ->
                when (result) {
                    is ReleaseLookupResult.UpdateAvailable -> {
                        availableUpdate = result
                        _state.update {
                            it.copy(
                                notice = if (automatic) {
                                    "发现新版本 ${result.manifest.versionName}，" +
                                        "可在“设置 → 软件更新”下载。"
                                } else {
                                    it.notice
                                },
                                update = it.update.copy(
                                    phase = UpdatePhase.AVAILABLE,
                                    releaseTag = result.release.tagName,
                                    latestVersionName = result.manifest.versionName,
                                    latestVersionCode = result.manifest.versionCode,
                                    releaseNotes = result.manifest.releaseNotes
                                        .ifBlank { result.release.body },
                                    releaseUrl = result.release.pageUrl,
                                    totalBytes = result.asset.byteSize,
                                    message = "发现新版本 ${result.manifest.versionName}。",
                                ),
                            )
                        }
                        recordAutomaticUpdateCheck()
                    }
                    is ReleaseLookupResult.UpToDate -> {
                        availableUpdate = null
                        clearPersistedPendingUpdate()
                        _state.update {
                            it.copy(
                                update = it.update.copy(
                                    phase = UpdatePhase.UP_TO_DATE,
                                    releaseTag = result.release.tagName,
                                    releaseUrl = result.release.pageUrl,
                                    message = "已是最新版本。",
                                    pending = null,
                                    latestVersionName = "",
                                    latestVersionCode = 0,
                                    releaseNotes = "",
                                    downloadedBytes = 0,
                                    totalBytes = 0,
                                ),
                            )
                        }
                        recordAutomaticUpdateCheck()
                    }
                }
            }.onFailure { error ->
                if (error !is kotlinx.coroutines.CancellationException) {
                    if (!automatic) {
                        _state.update {
                            it.copy(
                                update = it.update.copy(
                                    phase = UpdatePhase.FAILED,
                                    message = error.message ?: "检查更新失败。",
                                ),
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                update = it.update.copy(
                                    phase = UpdatePhase.IDLE,
                                    message = "",
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun recordAutomaticUpdateCheck() {
        val checkedAt = System.currentTimeMillis()
        viewModelScope.launch {
            userDataWrites.setPreference(
                PREF_LAST_UPDATE_CHECK_MS,
                checkedAt.toString(),
            ).await()
        }
    }

    fun retryUpdate() {
        if (_state.value.update.isBusy) return
        checkForUpdates()
    }

    fun downloadUpdate() {
        if (_state.value.update.isBusy) return
        val available = availableUpdate ?: run {
            checkForUpdates()
            return
        }
        startUpdateDownload(available)
    }

    fun cancelUpdateDownload() {
        if (_state.value.update.phase != UpdatePhase.DOWNLOADING) return
        updateDownloadRequestId++
        updateClient.cancelActiveDownload()
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        clearPersistedPendingUpdate()
        _state.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.AVAILABLE,
                    downloadedBytes = 0,
                    message = "已停止下载，可重新下载。",
                ),
            )
        }
    }

    fun markUpdateInstallerOpened() {
        _state.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.INSTALLING,
                    message = "已打开系统安装器。安装完成后再检查版本。",
                ),
            )
        }
    }

    fun beginUpdateInstall(): PendingUpdate? {
        val update = _state.value.update
        if (update.phase == UpdatePhase.INSTALLING) return null
        val pending = update.pending
        if (update.phase != UpdatePhase.READY_TO_INSTALL || pending == null ||
            !pending.apkFile.isFile ||
            pending.apkFile.length() != pending.manifest.apkByteSize
        ) {
            markUpdateFileMissing()
            return null
        }
        _state.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.INSTALLING,
                    message = "正在打开系统安装器…",
                ),
            )
        }
        return pending
    }

    fun restoreUpdateAfterInstallerReturn() {
        if (_state.value.update.phase != UpdatePhase.INSTALLING) return
        _state.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.READY_TO_INSTALL,
                    message = "已返回应用；如安装未完成，可再次打开系统安装器。",
                ),
            )
        }
    }

    fun markUpdateInstallBlocked(message: String) {
        _state.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.READY_TO_INSTALL,
                    message = message,
                ),
            )
        }
    }

    fun markUpdateFileMissing() {
        _state.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.FAILED,
                    pending = null,
                    message = "更新缓存已不存在，请重新下载后再安装。",
                ),
            )
        }
        clearPersistedPendingUpdate()
    }

    fun markUpdateError(message: String) {
        _state.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.FAILED,
                    message = message,
                ),
            )
        }
    }

    fun reportUpdateMessage(message: String) {
        _state.update {
            it.copy(update = it.update.copy(message = message))
        }
    }

    private fun startUpdateDownload(result: ReleaseLookupResult.UpdateAvailable) {
        val requestId = ++updateDownloadRequestId
        updateClient.cancelActiveDownload()
        updateDownloadJob?.cancel()
        clearPersistedPendingUpdate()
        _state.update {
            it.copy(
                update = it.update.copy(
                    phase = UpdatePhase.DOWNLOADING,
                    latestVersionName = result.manifest.versionName,
                    latestVersionCode = result.manifest.versionCode,
                    releaseTag = result.release.tagName,
                    releaseNotes = result.manifest.releaseNotes.ifBlank {
                        result.release.body
                    },
                    releaseUrl = result.release.pageUrl,
                    downloadedBytes = 0,
                    totalBytes = result.asset.byteSize,
                        message = "正在完整下载安装包，下载完成前不会安装。",
                    pending = null,
                ),
            )
        }
        updateDownloadJob = viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    updateClient.downloadAndVerify(
                        result = result,
                        onProgress = { downloaded, total ->
                            updateDownloadState(requestId) { update ->
                                update.copy(
                                    phase = UpdatePhase.DOWNLOADING,
                                    downloadedBytes = downloaded,
                                    totalBytes = total,
                                )
                            }
                        },
                        onVerifying = {
                            updateDownloadState(requestId) { update ->
                                update.copy(
                                    phase = UpdatePhase.VERIFYING,
                                    downloadedBytes = result.asset.byteSize,
                                    totalBytes = result.asset.byteSize,
                        message = "下载完成，正在校验文件大小与完整性摘要…",
                                )
                            }
                        },
                    )
                }
            }.onSuccess { pending: PendingUpdate ->
                if (requestId != updateDownloadRequestId) return@onSuccess
                persistPendingUpdate(pending)
                updateDownloadState(requestId) { update ->
                    update.copy(
                        phase = UpdatePhase.READY_TO_INSTALL,
                        pending = pending,
                        downloadedBytes = pending.manifest.apkByteSize,
                        totalBytes = pending.manifest.apkByteSize,
                        message = "更新包已校验，可以安装。",
                    )
                }
            }.onFailure { error ->
                if (error !is kotlinx.coroutines.CancellationException) {
                    if (requestId == updateDownloadRequestId) {
                        availableUpdate = null
                        clearPersistedPendingUpdate()
                    }
                    updateDownloadState(requestId) { update ->
                        update.copy(
                            phase = UpdatePhase.FAILED,
                            message = error.message ?: "下载更新失败。",
                        )
                    }
                }
            }
        }
    }

    private fun updateDownloadState(
        requestId: Long,
        transform: (UpdateUiState) -> UpdateUiState,
    ) {
        if (requestId != updateDownloadRequestId) return
        _state.update { state ->
            if (requestId != updateDownloadRequestId) {
                state
            } else {
                state.copy(update = transform(state.update))
            }
        }
    }

    fun clearPendingUpdate() {
        if (_state.value.update.phase == UpdatePhase.INSTALLING) {
            _state.update {
                it.copy(
                    update = it.update.copy(
                        phase = UpdatePhase.IDLE,
                        pending = null,
                        message = null,
                    ),
                )
            }
            clearPersistedPendingUpdate()
        }
    }

    private fun persistPendingUpdate(pending: PendingUpdate) {
        savedStateHandle[KEY_UPDATE_PENDING_PATH] = pending.apkFile.absolutePath
        savedStateHandle[KEY_UPDATE_PENDING_VERSION_CODE] = pending.manifest.versionCode
        savedStateHandle[KEY_UPDATE_PENDING_VERSION_NAME] = pending.manifest.versionName
        savedStateHandle[KEY_UPDATE_PENDING_APPLICATION_ID] = pending.manifest.applicationId
        savedStateHandle[KEY_UPDATE_PENDING_APK_ASSET_NAME] = pending.manifest.apkAssetName
        savedStateHandle[KEY_UPDATE_PENDING_SHA256] = pending.manifest.sha256
        savedStateHandle[KEY_UPDATE_PENDING_BYTE_SIZE] = pending.manifest.apkByteSize
        savedStateHandle[KEY_UPDATE_PENDING_NOTES] = pending.manifest.releaseNotes
        savedStateHandle[KEY_UPDATE_PENDING_RELEASE_TAG] = pending.release.tagName
        savedStateHandle[KEY_UPDATE_PENDING_RELEASE_PAGE] = pending.release.pageUrl
        savedStateHandle[KEY_UPDATE_PENDING_RELEASE_BODY] = pending.release.body
        savedStateHandle[KEY_UPDATE_PENDING_ASSET_URL] = pending.asset.downloadUrl
        savedStateHandle[KEY_UPDATE_PENDING_ASSET_API_URL] = pending.asset.apiDownloadUrl
    }

    private fun clearPersistedPendingUpdate() {
        UPDATE_PENDING_KEYS.forEach { key ->
            savedStateHandle.remove<Any>(key)
        }
    }

    private fun restorePendingUpdate(): PendingUpdate? {
        val path = savedStateHandle.get<String>(KEY_UPDATE_PENDING_PATH) ?: return null
        val versionCode = savedStateHandle.get<Int>(KEY_UPDATE_PENDING_VERSION_CODE)
            ?: return null
        val versionName = savedStateHandle.get<String>(KEY_UPDATE_PENDING_VERSION_NAME)
            ?: return null
        val pendingApplicationId =
            savedStateHandle.get<String>(KEY_UPDATE_PENDING_APPLICATION_ID) ?: return null
        val apkAssetName = savedStateHandle.get<String>(KEY_UPDATE_PENDING_APK_ASSET_NAME)
            ?: return null
        val sha256 = savedStateHandle.get<String>(KEY_UPDATE_PENDING_SHA256) ?: return null
        val byteSize = savedStateHandle.get<Long>(KEY_UPDATE_PENDING_BYTE_SIZE) ?: return null
        val assetUrl = savedStateHandle.get<String>(KEY_UPDATE_PENDING_ASSET_URL) ?: return null
        val apkFile = File(path)
        if (versionCode <= BuildConfig.VERSION_CODE || byteSize < 1 || !apkFile.isFile) {
            return null
        }
        if (pendingApplicationId != BuildConfig.APPLICATION_ID ||
            apkAssetName != BuildConfig.UPDATE_APK_ASSET_NAME ||
            !sha256.matches(Regex("[0-9A-Fa-f]{64}"))
        ) {
            return null
        }
        val updatesRoot = File(applicationContext.cacheDir, "updates").canonicalFile
        val canonicalApk = runCatching { apkFile.canonicalFile }.getOrNull() ?: return null
        if (canonicalApk.parentFile != updatesRoot || canonicalApk.length() != byteSize) {
            return null
        }
        val asset = ReleaseAsset(
            name = apkAssetName,
            downloadUrl = assetUrl,
            byteSize = byteSize,
            apiDownloadUrl = savedStateHandle.get<String>(KEY_UPDATE_PENDING_ASSET_API_URL),
        )
        val release = ReleaseInfo(
            tagName = savedStateHandle.get<String>(KEY_UPDATE_PENDING_RELEASE_TAG).orEmpty(),
            pageUrl = savedStateHandle.get<String>(KEY_UPDATE_PENDING_RELEASE_PAGE).orEmpty(),
            publishedAt = "",
            body = savedStateHandle.get<String>(KEY_UPDATE_PENDING_RELEASE_BODY).orEmpty(),
            assets = listOf(asset),
        )
        return PendingUpdate(
            manifest = UpdateManifest(
                versionCode = versionCode,
                versionName = versionName,
                applicationId = pendingApplicationId,
                apkAssetName = apkAssetName,
                sha256 = sha256,
                apkByteSize = byteSize,
                releaseNotes = savedStateHandle.get<String>(KEY_UPDATE_PENDING_NOTES).orEmpty(),
            ),
            asset = asset,
            release = release,
            apkFile = apkFile,
        )
    }

    override fun onCleared() {
        updateClient.cancelActiveDownload()
        super.onCleared()
    }

    fun toggleFavorite(element: Element) {
        if (element.atomicNumber !in 1..118 || _state.value.userDataClearing) return
        val current = _state.value
        if (current.saveListLoading) {
            _state.update {
                it.copy(notice = "正在读取本机收藏，请稍后再试。")
            }
            return
        }
        val favorite = element.atomicNumber !in current.favorites
        userDataMutationRevision++
        val revision = ++favoriteIntentRevision
        latestFavoriteRevisionByElement[element.atomicNumber] = revision
        val write = userDataWrites.setFavorite(element.atomicNumber, favorite)
        _state.update {
            it.copy(
                favorites = if (favorite) {
                    it.favorites + element.atomicNumber
                } else {
                    it.favorites - element.atomicNumber
                },
                notice = null,
            )
        }
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (write.await().isFailure) {
                reconcileFavoriteAfterFailure(
                    elementNumber = element.atomicNumber,
                    operationRevision = revision,
                )
            }
        }
    }

    fun openNoteEditor() {
        openNoteEditor(requestedElementNumber = null)
    }

    fun openNoteEditorForNumber(elementNumber: Int) {
        if (elementNumber !in 1..118) return
        val current = _state.value
        if (current.noteSaving) {
            _state.update { it.copy(notice = "笔记正在保存，请稍候。") }
            return
        }
        val target = current.elements.firstOrNull {
            it.atomicNumber == elementNumber
        } ?: return
        if (current.selectedElement?.atomicNumber != elementNumber) {
            openElement(target, origin = AppScreen.SAVED)
        } else {
            savedStateHandle[KEY_DETAIL_ORIGIN] = AppScreen.SAVED.name
            _state.update { it.copy(detailOrigin = AppScreen.SAVED) }
        }
        openNoteEditor(requestedElementNumber = elementNumber)
    }

    private fun openNoteEditor(requestedElementNumber: Int?) {
        val element = _state.value.selectedElement ?: return
        if (_state.value.noteSaving) {
            _state.update { it.copy(notice = "笔记正在保存，请稍候。") }
            return
        }
        if (_state.value.userDataClearing) {
            _state.update { it.copy(notice = "本机数据正在重置，请稍后再编辑笔记。") }
            return
        }
        if (requestedElementNumber != null && element.atomicNumber != requestedElementNumber) {
            val target = _state.value.elements.firstOrNull {
                it.atomicNumber == requestedElementNumber
            } ?: return
            openElement(target, origin = AppScreen.SAVED)
            return
        }
        setRestorableNoteDraft(_state.value.noteDraft, dirty = _state.value.noteDraftDirty)
        if (_state.value.noteDraftDirty) {
            navigateTo(AppScreen.NOTES)
            return
        }
        _state.update {
            it.copy(
                noteLoadPending = true,
                noteLoadFailed = false,
                noteError = null,
                noteErrorIsLoadFailure = false,
                noteDraftHadContent = false,
            )
        }
        navigateTo(AppScreen.NOTES)
        loadNote(element.atomicNumber)
    }

    fun updateNoteDraft(value: String) {
        if (_state.value.noteSaving || _state.value.noteLoadPending || _state.value.noteLoadFailed) {
            return
        }
        val currentDraft = _state.value.noteDraft
        if (currentDraft.length > UserDataLimits.MAX_NOTE_LENGTH &&
            value.length > currentDraft.length
        ) {
            _state.update {
                it.copy(
                    noteError = "旧笔记超过 ${UserDataLimits.MAX_NOTE_LENGTH} 字符编辑上限。" +
                        "请先删除部分内容，再继续编辑。",
                    noteErrorIsLoadFailure = false,
                )
            }
            return
        }
        val limited = if (currentDraft.length > UserDataLimits.MAX_NOTE_LENGTH) {
            value
        } else {
            NoteWritePolicy.limitForEditor(value)
        }
        val exceededLimit = limited.length != value.length
        setRestorableNoteDraft(limited, dirty = true)
        savedStateHandle[KEY_NOTE_LOAD_FAILED] = false
        val hadContent = savedStateHandle.get<Boolean>(KEY_NOTE_DRAFT_HAD_CONTENT) == true ||
            limited.isNotBlank()
        savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = hadContent
        _state.value = _state.value.copy(
            noteDraft = limited,
            noteDraftDirty = true,
            noteDraftHadContent = hadContent,
            noteError = when {
                limited.length > UserDataLimits.MAX_NOTE_LENGTH ->
                    "旧笔记超过 ${UserDataLimits.MAX_NOTE_LENGTH} 字符编辑上限；" +
                        "可继续删减，降到上限后才能保存。"
                exceededLimit ->
                    "笔记最多允许 ${UserDataLimits.MAX_NOTE_LENGTH} 个字符，超出部分未写入。"
                else -> null
            },
            noteErrorIsLoadFailure = false,
            noteLoadFailed = false,
        )
        if (limited.isBlank()) {
            noteDraftPersistence.deleteNow()
        } else {
            scheduleDraftPersistence(_state.value.selectedElementNumber, limited)
        }
    }

    fun saveNote() {
        val element = _state.value.selectedElement ?: return
        val draft = _state.value.noteDraft
        if (draft.length > UserDataLimits.MAX_NOTE_LENGTH) {
            _state.update {
                it.copy(
                    noteError = "笔记最多允许 ${UserDataLimits.MAX_NOTE_LENGTH} 个字符。",
                    noteErrorIsLoadFailure = false,
                )
            }
            return
        }
        if (draft.isBlank() || _state.value.noteSaving ||
            _state.value.noteLoadPending || _state.value.noteLoadFailed ||
            _state.value.userDataClearing
        ) return
        userDataMutationRevision++
        _state.update {
            it.copy(
                noteSaving = true,
                noteError = null,
                noteErrorIsLoadFailure = false,
                noteDiscardRequested = false,
            )
        }
        val write = userDataWrites.saveNote(element.atomicNumber, draft)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val writeResult = write.await()
            if (writeResult.isFailure) {
                val error = writeResult.exceptionOrNull()
                _state.update {
                    it.copy(
                        noteSaving = false,
                        noteError = "保存失败：${error?.message ?: "本地数据库不可写"}",
                        noteErrorIsLoadFailure = false,
                    )
                }
                openPendingElementIfReady()
                return@launch
            }

            val notesResult = withContext(Dispatchers.IO) {
                runCatching { userDataStore.notes() }
            }
            run {
                val current = _state.value
                val unchangedDraft = current.selectedElement?.atomicNumber == element.atomicNumber &&
                    current.screen == AppScreen.NOTES &&
                    current.noteDraft == draft
                if (unchangedDraft) {
                    setRestorableNoteDraft(draft, dirty = false)
                    savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = false
                    discardPersistedDraft()
                }
                _state.update {
                    it.copy(
                        savedNotes = notesResult.getOrDefault(it.savedNotes),
                        noteSaving = false,
                        noteLoadPending = false,
                        noteLoadFailed = false,
                        noteDiscardRequested = false,
                        noteDraftDirty = if (unchangedDraft) false else it.noteDraftDirty,
                        noteDraftHadContent = if (unchangedDraft) {
                            false
                        } else {
                            it.noteDraftHadContent
                        },
                        notice = if (notesResult.isFailure) {
                            "笔记已保存，但收藏与笔记列表暂时无法刷新。"
                        } else {
                            it.notice
                        },
                    )
                }
                if (unchangedDraft) navigateTo(AppScreen.DETAIL)
            }
            openPendingElementIfReady()
        }
    }

    fun deleteNote() {
        val element = _state.value.selectedElement ?: return
        if (_state.value.noteSaving || _state.value.noteLoadPending ||
            _state.value.noteLoadFailed || _state.value.userDataClearing
        ) {
            return
        }
        userDataMutationRevision++
        _state.update {
            it.copy(
                noteSaving = true,
                noteError = null,
                noteErrorIsLoadFailure = false,
            )
        }
        val write = userDataWrites.deleteNote(element.atomicNumber)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val writeResult = write.await()
            if (writeResult.isFailure) {
                val error = writeResult.exceptionOrNull()
                _state.update {
                    it.copy(
                        noteSaving = false,
                        noteError = "清空失败：${error?.message ?: "本地数据库不可写"}",
                        noteErrorIsLoadFailure = false,
                    )
                }
                openPendingElementIfReady()
                return@launch
            }

            val notesResult = withContext(Dispatchers.IO) {
                runCatching { userDataStore.notes() }
            }
            run {
                val refreshedNotes = notesResult.getOrNull()
                val currentElementNumber = _state.value.selectedElementNumber
                val affectsCurrentDraft = currentElementNumber == element.atomicNumber
                if (affectsCurrentDraft) {
                    savedStateHandle[KEY_NOTE_DRAFT] = ""
                    savedStateHandle[KEY_NOTE_DRAFT_DIRTY] = false
                    savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = false
                    discardPersistedDraft()
                }
                _state.update {
                    it.copy(
                        noteDraft = if (affectsCurrentDraft) "" else it.noteDraft,
                        noteDraftDirty = if (affectsCurrentDraft) false else it.noteDraftDirty,
                        noteDraftHadContent = if (affectsCurrentDraft) {
                            false
                        } else {
                            it.noteDraftHadContent
                        },
                        noteDiscardRequested = false,
                        noteSaving = false,
                        noteLoadPending = false,
                        noteLoadFailed = false,
                        savedNotes = refreshedNotes ?: it.savedNotes.filterNot { note ->
                                note.elementNumber == element.atomicNumber
                        },
                        notice = if (notesResult.isFailure) {
                            "笔记已清空，但收藏与笔记列表暂时无法刷新。"
                        } else {
                            it.notice
                        },
                    )
                }
                if (affectsCurrentDraft && _state.value.selectedElement?.atomicNumber == element.atomicNumber) {
                    navigateTo(AppScreen.DETAIL)
                }
            }
            openPendingElementIfReady()
        }
    }

    fun addToCompare(element: Element) {
        val current = _state.value.compare
        if (current.none { it.atomicNumber == element.atomicNumber } && current.size < 4) {
            val updated = current + element
            savedStateHandle[KEY_COMPARE_NUMBERS] = updated.map { it.atomicNumber }.toIntArray()
            _state.value = _state.value.copy(compare = updated, compareNumbers = updated.map { it.atomicNumber })
        }
    }

    fun removeFromCompare(element: Element) {
        val updated = _state.value.compare.filterNot { it.atomicNumber == element.atomicNumber }
        savedStateHandle[KEY_COMPARE_NUMBERS] = updated.map { it.atomicNumber }.toIntArray()
        _state.value = _state.value.copy(
            compare = updated,
            compareNumbers = updated.map { it.atomicNumber },
        )
    }

    fun currentIsotopes(element: Element?) =
        element?.let { _state.value.isotopes[it.atomicNumber].orEmpty() }.orEmpty()

    fun noteFor(element: Element?): String {
        val selected = element ?: return ""
        val state = _state.value
        if (state.selectedElementNumber == selected.atomicNumber) {
            if (state.noteDraft.isNotBlank() || state.noteDraftDirty || !state.noteLoadPending) {
                return state.noteDraft
            }
        }
        return state.savedNotes
            .firstOrNull { it.elementNumber == selected.atomicNumber }
            ?.text
            .orEmpty()
    }

    fun isNoteLoading(element: Element?): Boolean =
        element != null &&
            _state.value.selectedElementNumber == element.atomicNumber &&
            _state.value.noteLoadPending

    fun setFormula(value: String) {
        val limited = MolarMassCalculator.normalizeForInput(
            value.take(MolarMassCalculator.MAX_FORMULA_LENGTH),
        )
        savedStateHandle[KEY_FORMULA] = limited
        _state.value = _state.value.copy(
            formula = limited,
            molarMassResult = null,
            formulaError = null,
        )
    }

    fun calculateMolarMass() {
        val state = _state.value
        if (state.loading || state.elements.isEmpty()) {
            _state.update {
                it.copy(
                    molarMassResult = null,
                    formulaError = "元素数据正在加载，请稍后重试",
                )
            }
            return
        }
        val result = MolarMassCalculator.calculate(state.formula, state.elements)
        result.onSuccess { value ->
            _state.update { current -> current.copy(molarMassResult = value, formulaError = null) }
        }.onFailure { error ->
            _state.update { current ->
                current.copy(
                    molarMassResult = null,
                    formulaError = error.message ?: "化学式无法解析",
                )
            }
        }
    }

    fun finishCompare() {
        val origin = _state.value.compareOrigin
        if (origin in setOf(
                AppScreen.TABLE,
                AppScreen.SEARCH,
                AppScreen.LIST,
                AppScreen.TOOLS,
                AppScreen.SAVED,
                AppScreen.DETAIL,
            ) &&
            origin != AppScreen.COMPARE
        ) {
            navigateTo(origin)
        } else {
            navigateTo(AppScreen.TABLE)
        }
    }

    fun openFromList(element: Element) {
        val origin = if (_state.value.screen == AppScreen.SAVED) AppScreen.SAVED else AppScreen.TABLE
        openElement(element, origin)
    }

    fun setThemeMode(mode: ThemeMode) {
        if (_state.value.userDataClearing) return
        val revision = ++latestThemeRevision
        savedStateHandle[KEY_THEME_MODE] = mode.storageValue
        _state.value = _state.value.copy(themeMode = mode, notice = null)
        val write = userDataWrites.setPreference(PREF_THEME_MODE, mode.storageValue)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (write.await().isSuccess) {
                persistedThemeMode = mode
            } else {
                val isLatestIntent = revision == latestThemeRevision
                if (isLatestIntent) {
                    savedStateHandle[KEY_THEME_MODE] = persistedThemeMode.storageValue
                }
                _state.update { current ->
                    current.copy(
                        themeMode = if (isLatestIntent) {
                            persistedThemeMode
                        } else {
                            current.themeMode
                        },
                        notice = "主题偏好保存失败，已恢复最近一次已保存的设置。",
                    )
                }
            }
        }
    }

    fun setPreferGrid(value: Boolean) {
        if (_state.value.userDataClearing) return
        val revision = ++latestGridRevision
        savedStateHandle[KEY_PREFER_GRID] = value
        _state.value = _state.value.copy(preferGrid = value, notice = null)
        val write = userDataWrites.setPreference(PREF_PREFER_GRID, value.toString())
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (write.await().isSuccess) {
                persistedPreferGrid = value
            } else {
                val isLatestIntent = revision == latestGridRevision
                if (isLatestIntent) {
                    savedStateHandle[KEY_PREFER_GRID] = persistedPreferGrid
                }
                _state.update { current ->
                    current.copy(
                        preferGrid = if (isLatestIntent) {
                            persistedPreferGrid
                        } else {
                            current.preferGrid
                        },
                        notice = "显示方式偏好保存失败，已恢复最近一次已保存的设置。",
                    )
                }
            }
        }
    }

    fun setTableForm(form: PeriodicTableForm) {
        if (_state.value.userDataClearing) return
        val revision = ++latestTableRevision
        val previous = persistedTableForm
        savedStateHandle[KEY_TABLE_FORM] = form.storageValue
        _state.value = _state.value.copy(
            tableForm = form,
            preferGrid = true,
            notice = null,
        )
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = userDataWrites.setPreference(PREF_TABLE_FORM, form.storageValue).await()
            if (result.isSuccess) {
                persistedTableForm = form
            } else if (revision == latestTableRevision) {
                savedStateHandle[KEY_TABLE_FORM] = previous.storageValue
                _state.update {
                    it.copy(
                        tableForm = previous,
                        notice = "周期表形式保存失败，已恢复最近一次设置。",
                    )
                }
            }
        }
    }

    fun setCellMetric(metric: ElementCellMetric) {
        if (_state.value.userDataClearing) return
        val revision = ++latestMetricRevision
        val previous = persistedCellMetric
        savedStateHandle[KEY_CELL_METRIC] = metric.storageValue
        _state.value = _state.value.copy(cellMetric = metric, notice = null)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = userDataWrites.setPreference(PREF_CELL_METRIC, metric.storageValue).await()
            if (result.isSuccess) {
                persistedCellMetric = metric
            } else if (revision == latestMetricRevision) {
                savedStateHandle[KEY_CELL_METRIC] = previous.storageValue
                _state.update {
                    it.copy(
                        cellMetric = previous,
                        notice = "周期表显示属性保存失败，已恢复最近一次设置。",
                    )
                }
            }
        }
    }

    fun setSortField(field: ElementSortField?) {
        if (_state.value.userDataClearing) return
        val revision = ++latestSortFieldRevision
        val previous = persistedSortField
        savedStateHandle[KEY_SORT_FIELD] = field?.name.orEmpty()
        _state.value = _state.value.copy(
            sortField = field,
            sortOptionsOpen = false,
            notice = null,
        )
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = userDataWrites.setPreference(PREF_SORT_FIELD, field?.name.orEmpty()).await()
            if (result.isSuccess) {
                persistedSortField = field
            } else if (revision == latestSortFieldRevision) {
                savedStateHandle[KEY_SORT_FIELD] = previous?.name.orEmpty()
                _state.update {
                    it.copy(
                        sortField = previous,
                        notice = "排序方式保存失败，已恢复最近一次设置。",
                    )
                }
            }
        }
    }

    fun setSortAscending(value: Boolean) {
        if (_state.value.userDataClearing) return
        val revision = ++latestSortDirectionRevision
        val previous = persistedSortAscending
        savedStateHandle[KEY_SORT_ASCENDING] = value
        _state.value = _state.value.copy(sortAscending = value, notice = null)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = userDataWrites.setPreference(PREF_SORT_ASCENDING, value.toString()).await()
            if (result.isSuccess) {
                persistedSortAscending = value
            } else if (revision == latestSortDirectionRevision) {
                savedStateHandle[KEY_SORT_ASCENDING] = previous
                _state.update {
                    it.copy(
                        sortAscending = previous,
                        notice = "排序方向保存失败，已恢复最近一次设置。",
                    )
                }
            }
        }
    }

    fun toggleSortOptions(open: Boolean = !_state.value.sortOptionsOpen) {
        _state.update { it.copy(sortOptionsOpen = open) }
    }

    fun setLanthanidesExpanded(value: Boolean) {
        if (_state.value.userDataClearing) return
        val revision = ++latestLanthanideRevision
        val previous = persistedLanthanidesExpanded
        savedStateHandle[KEY_LANTHANIDES_EXPANDED] = value
        _state.value = _state.value.copy(lanthanidesExpanded = value, notice = null)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = userDataWrites
                .setPreference(PREF_LANTHANIDES_EXPANDED, value.toString())
                .await()
            if (result.isSuccess) {
                persistedLanthanidesExpanded = value
            } else if (revision == latestLanthanideRevision) {
                savedStateHandle[KEY_LANTHANIDES_EXPANDED] = previous
                _state.update {
                    it.copy(
                        lanthanidesExpanded = previous,
                        notice = "镧系展开状态保存失败，已恢复最近一次设置。",
                    )
                }
            }
        }
    }

    fun setActinidesExpanded(value: Boolean) {
        if (_state.value.userDataClearing) return
        val revision = ++latestActinideRevision
        val previous = persistedActinidesExpanded
        savedStateHandle[KEY_ACTINIDES_EXPANDED] = value
        _state.value = _state.value.copy(actinidesExpanded = value, notice = null)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = userDataWrites
                .setPreference(PREF_ACTINIDES_EXPANDED, value.toString())
                .await()
            if (result.isSuccess) {
                persistedActinidesExpanded = value
            } else if (revision == latestActinideRevision) {
                savedStateHandle[KEY_ACTINIDES_EXPANDED] = previous
                _state.update {
                    it.copy(
                        actinidesExpanded = previous,
                        notice = "锕系展开状态保存失败，已恢复最近一次设置。",
                    )
                }
            }
        }
    }

    fun previewTableZoom(value: Float) {
        if (_state.value.userDataClearing) return
        val zoom = value
            .takeIf(Float::isFinite)
            ?.coerceIn(PeriodicTablePreferences.MIN_ZOOM, PeriodicTablePreferences.MAX_ZOOM)
            ?: PeriodicTablePreferences.DEFAULT_ZOOM
        if (zoom == _state.value.tableZoom) return
        latestZoomRevision++
        savedStateHandle[KEY_TABLE_ZOOM] = zoom
        _state.value = _state.value.copy(tableZoom = zoom, notice = null)
    }

    fun setTableZoom(value: Float) {
        if (_state.value.userDataClearing) return
        val zoom = value
            .takeIf(Float::isFinite)
            ?.coerceIn(PeriodicTablePreferences.MIN_ZOOM, PeriodicTablePreferences.MAX_ZOOM)
            ?: PeriodicTablePreferences.DEFAULT_ZOOM
        val revision = ++latestZoomRevision
        val previous = persistedTableZoom
        savedStateHandle[KEY_TABLE_ZOOM] = zoom
        _state.value = _state.value.copy(tableZoom = zoom, notice = null)
        tableZoomPersistJob?.cancel()
        tableZoomPersistJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            delay(TABLE_ZOOM_WRITE_DEBOUNCE_MS)
            if (revision != latestZoomRevision) return@launch
            val result = userDataWrites
                .setPreference(PREF_TABLE_ZOOM, zoom.toString())
                .await()
            if (result.isSuccess) {
                if (revision == latestZoomRevision) persistedTableZoom = zoom
            } else if (revision == latestZoomRevision) {
                savedStateHandle[KEY_TABLE_ZOOM] = previous
                _state.update {
                    it.copy(
                        tableZoom = previous,
                        notice = "周期表缩放保存失败，已恢复最近一次设置。",
                    )
                }
            }
        }
    }

    fun setShowFBlockRows(value: Boolean) {
        setLanthanidesExpanded(value)
        setActinidesExpanded(value)
    }

    fun sortedElements(): List<Element> {
        val current = _state.value
        val field = current.sortField ?: return current.elements
        return sortElements(
            elements = current.elements,
            properties = current.elementProperties,
            extendedProperties = current.elementExtendedProperties,
            field = field,
            ascending = current.sortAscending,
        )
    }

    /**
     * Keeps the IUPAC lattice on atomic-number coordinates while the list view
     * follows the user's chosen scientific property order.
     */
    fun tableElements(): List<Element> {
        val current = _state.value
        return if (current.tableForm == PeriodicTableForm.LIST && current.sortField != null) {
            sortedElements()
        } else {
            current.elements
        }
    }

    fun consumeNotice() {
        _state.update { it.copy(notice = null) }
    }

    fun exportUserData(uri: Uri) {
        val current = _state.value
        if (current.userDataClearing || current.noteSaving) {
            _state.update { it.copy(notice = "正在保存本机数据，请稍后再导出。") }
            return
        }
        _state.update {
            it.copy(
                userDataClearing = true,
                notice = "正在生成用户数据备份…",
            )
        }
        viewModelScope.launch {
            val result = runCatching {
                awaitUserDataWrites()
                val json = withContext(Dispatchers.IO) {
                    UserDataBackupCodec.encode(userDataStore.exportBackup())
                }
                withContext(Dispatchers.IO) {
                    val resolver = applicationContext.contentResolver
                    BackupFileWriter(
                        openInput = { resolver.openInputStream(uri) },
                        openOutput = {
                            resolver.openOutputStream(uri, "w")
                                ?: error("无法打开所选备份文件")
                        },
                        tempDirectory = applicationContext.cacheDir,
                    ).writeUtf8(json)
                }
            }
            result.onSuccess {
                _state.update {
                    it.copy(
                        userDataClearing = false,
                        notice = "收藏、笔记和外观偏好已导出。",
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        userDataClearing = false,
                        notice = "导出失败：${error.message ?: "无法写入备份文件"}",
                    )
                }
            }
        }
    }

    fun importUserData(uri: Uri) {
        val current = _state.value
        if (current.userDataClearing || current.noteSaving) {
            _state.update { it.copy(notice = "正在保存本机数据，请稍后再导入。") }
            return
        }
        if (current.saveListLoading) {
            _state.update { it.copy(notice = "正在读取收藏与笔记，请稍后再导入。") }
            return
        }
        if (current.noteDraftDirty) {
            _state.update { it.copy(notice = "请先保存或放弃未保存的笔记，再导入备份。") }
            return
        }
        _state.update {
            it.copy(
                userDataClearing = true,
                notice = "正在校验并导入用户数据备份…",
            )
        }
        viewModelScope.launch {
            val result = runCatching {
                awaitUserDataWrites()
                val json = withContext(Dispatchers.IO) {
                    readUtf8Limited(uri, UserDataLimits.MAX_BACKUP_BYTES)
                }
                val backup = withContext(Dispatchers.IO) {
                    UserDataBackupCodec.decode(json)
                }
                withContext(Dispatchers.IO) {
                    userDataWrites.replaceUserData(backup).await().getOrThrow()
                }
                backup
            }
            result.onSuccess { backup ->
                userDataMutationRevision++
                noteLoadGeneration++
                val themeMode = ThemeMode.fromStorage(backup.preferences[PREF_THEME_MODE])
                val preferGrid = backup.preferences[PREF_PREFER_GRID]
                    ?.toBooleanStrictOrNull()
                    ?: true
                val tableForm = PeriodicTableForm.fromStorage(backup.preferences[PREF_TABLE_FORM])
                val cellMetric = ElementCellMetric.fromStorage(backup.preferences[PREF_CELL_METRIC])
                val sortField = backup.preferences[PREF_SORT_FIELD]
                    ?.let { value -> ElementSortField.entries.firstOrNull { it.name == value } }
                val sortAscending = backup.preferences[PREF_SORT_ASCENDING]
                    ?.toBooleanStrictOrNull()
                    ?: true
                val lanthanidesExpanded =
                    backup.preferences[PREF_LANTHANIDES_EXPANDED]
                        ?.toBooleanStrictOrNull()
                        ?: backup.preferences[PREF_SHOW_FBLOCK]
                            ?.toBooleanStrictOrNull()
                        ?: true
                val actinidesExpanded =
                    backup.preferences[PREF_ACTINIDES_EXPANDED]
                        ?.toBooleanStrictOrNull()
                        ?: backup.preferences[PREF_SHOW_FBLOCK]
                            ?.toBooleanStrictOrNull()
                        ?: true
                val tableZoom = backup.preferences[PREF_TABLE_ZOOM]
                    ?.toFloatOrNull()
                    ?.takeIf(Float::isFinite)
                    ?.coerceIn(
                        PeriodicTablePreferences.MIN_ZOOM,
                        PeriodicTablePreferences.MAX_ZOOM,
                    )
                    ?: PeriodicTablePreferences.DEFAULT_ZOOM
                persistedThemeMode = themeMode
                persistedPreferGrid = preferGrid
                persistedTableForm = tableForm
                persistedCellMetric = cellMetric
                persistedSortField = sortField
                persistedSortAscending = sortAscending
                persistedLanthanidesExpanded = lanthanidesExpanded
                persistedActinidesExpanded = actinidesExpanded
                persistedTableZoom = tableZoom
                latestThemeRevision++
                latestGridRevision++
                latestTableRevision++
                latestMetricRevision++
                latestSortFieldRevision++
                latestSortDirectionRevision++
                latestLanthanideRevision++
                latestActinideRevision++
                latestZoomRevision++
                tableZoomPersistJob?.cancel()
                savedStateHandle[KEY_THEME_MODE] = themeMode.storageValue
                savedStateHandle[KEY_PREFER_GRID] = preferGrid
                savedStateHandle[KEY_TABLE_FORM] = tableForm.storageValue
                savedStateHandle[KEY_CELL_METRIC] = cellMetric.storageValue
                savedStateHandle[KEY_SORT_FIELD] = sortField?.name.orEmpty()
                savedStateHandle[KEY_SORT_ASCENDING] = sortAscending
                savedStateHandle[KEY_LANTHANIDES_EXPANDED] = lanthanidesExpanded
                savedStateHandle[KEY_ACTINIDES_EXPANDED] = actinidesExpanded
                savedStateHandle[KEY_TABLE_ZOOM] = tableZoom

                val importedNotes = backup.notes
                    .sortedBy { it.elementNumber }
                    .map {
                        SavedNote(
                            elementNumber = it.elementNumber,
                            text = it.text,
                            updatedAt = it.updatedAtEpochMs,
                        )
                    }
                val importedDraft = importedNotes
                    .firstOrNull { it.elementNumber == _state.value.selectedElementNumber }
                    ?.text
                    .orEmpty()
                setRestorableNoteDraft(importedDraft, dirty = false)
                discardPersistedDraft()
                savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = importedDraft.isNotBlank()
                savedStateHandle[KEY_NOTE_LOAD_FAILED] = false
                _state.update {
                    it.copy(
                        favorites = backup.favorites,
                        savedNotes = importedNotes,
                        noteDraft = importedDraft,
                        noteDraftDirty = false,
                        noteDraftHadContent = importedDraft.isNotBlank(),
                        noteLoadPending = false,
                        noteLoadFailed = false,
                        noteError = null,
                        noteErrorIsLoadFailure = false,
                        saveListError = null,
                        saveListLoading = false,
                        userDataRecoveryAvailable = false,
                        userDataClearing = false,
                        themeMode = themeMode,
                        preferGrid = preferGrid,
                        tableForm = tableForm,
                        cellMetric = cellMetric,
                        sortField = sortField,
                        sortAscending = sortAscending,
                        lanthanidesExpanded = lanthanidesExpanded,
                        actinidesExpanded = actinidesExpanded,
                        tableZoom = tableZoom,
                        sortOptionsOpen = false,
                        notice = "用户数据已导入：${backup.favorites.size} 个收藏，" +
                            "${backup.notes.size} 条笔记。",
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        userDataClearing = false,
                        notice = "导入失败：${error.message ?: "备份文件无效"}。" +
                            "请重新读取收藏与笔记以核对本机数据。",
                    )
                }
            }
        }
    }

    private suspend fun awaitUserDataWrites() {
        userDataWrites.awaitIdle()
    }

    private fun readUtf8Limited(uri: Uri, maxBytes: Int): String {
        val input = applicationContext.contentResolver.openInputStream(uri)
            ?: error("无法打开所选备份文件")
        return input.use { UserDataBackupReader.readUtf8(it, maxBytes) }
    }

    private fun navigateTo(screen: AppScreen) {
        savedStateHandle[KEY_SCREEN] = screen.name
        _state.value = _state.value.copy(
            screen = screen,
            noteLoadPending = if (screen == AppScreen.NOTES) {
                _state.value.noteLoadPending
            } else {
                false
            },
        )
    }

    private fun restoreToolOriginStack(handle: SavedStateHandle): List<AppScreen> {
        val stored = handle.get<ArrayList<String>>(KEY_TOOL_ORIGIN_STACK)
        if (stored != null) {
            return stored.mapNotNull { value ->
                runCatching { AppScreen.valueOf(value) }.getOrNull()
            }
            .takeLast(MAX_TOOL_ORIGIN_STACK_SIZE)
        }
        return listOfNotNull(
            handle.get<String>(KEY_LEGACY_TOOL_ORIGIN)?.let { value ->
                runCatching { AppScreen.valueOf(value) }.getOrNull()
            },
        )
    }

    private fun setToolOriginStack(stack: List<AppScreen>) {
        val bounded = stack.takeLast(MAX_TOOL_ORIGIN_STACK_SIZE)
        savedStateHandle[KEY_TOOL_ORIGIN_STACK] = ArrayList(bounded.map { it.name })
        savedStateHandle.remove<String>(KEY_LEGACY_TOOL_ORIGIN)
        _state.update { it.copy(toolOriginStack = bounded) }
    }

    private fun clearToolOriginStack() {
        if (_state.value.toolOriginStack.isEmpty()) return
        savedStateHandle[KEY_TOOL_ORIGIN_STACK] = ArrayList<String>()
        savedStateHandle.remove<String>(KEY_LEGACY_TOOL_ORIGIN)
        _state.update { it.copy(toolOriginStack = emptyList()) }
    }

    private fun commitTableZoomIfNeeded() {
        val zoom = _state.value.tableZoom
        if (zoom == persistedTableZoom || tableZoomPersistJob?.isActive == true) return
        setTableZoom(zoom)
    }

    private fun restoreSavedNote(elementNumber: Int) {
        if (_state.value.screen == AppScreen.NOTES) {
            _state.update { it.copy(noteLoadPending = true) }
        }
        savedStateHandle[KEY_NOTE_LOAD_FAILED] = false
        loadNote(elementNumber)
    }

    private fun loadNote(elementNumber: Int) {
        val generation = ++noteLoadGeneration
        savedStateHandle[KEY_NOTE_LOAD_FAILED] = false
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { userDataStore.note(elementNumber) }
            }
            result.onSuccess { note ->
                applyLoadedNote(elementNumber, generation, note)
            }.onFailure { error ->
                applyNoteLoadFailure(
                    elementNumber = elementNumber,
                    generation = generation,
                    error = error,
                )
            }
        }
    }

    private fun applyLoadedNote(elementNumber: Int, generation: Int, note: String) {
        if (generation != noteLoadGeneration) return
        val current = _state.value
        if (current.selectedElementNumber != elementNumber) return
        if (current.noteDraftDirty) {
            savedStateHandle[KEY_NOTE_LOAD_FAILED] = false
            _state.update {
                it.copy(
                    noteLoadPending = false,
                    noteLoadFailed = false,
                    noteError = null,
                    noteErrorIsLoadFailure = false,
                )
            }
            return
        }
        setRestorableNoteDraft(note, dirty = false)
        savedStateHandle[KEY_NOTE_LOAD_FAILED] = false
        savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = note.isNotBlank()
        _state.update {
            it.copy(
                noteDraft = note,
                noteDraftHadContent = note.isNotBlank(),
                noteLoadPending = false,
                noteLoadFailed = false,
                noteError = if (note.length > UserDataLimits.MAX_NOTE_LENGTH) {
                    "这是一条旧版超长笔记（${note.length} 个 UTF-16 单元）。" +
                        "内容已完整保留；删减到 ${UserDataLimits.MAX_NOTE_LENGTH} 字符以内后才能保存。"
                } else {
                    null
                },
                noteErrorIsLoadFailure = false,
            )
        }
    }

    private fun setRestorableNoteDraft(value: String, dirty: Boolean) {
        val canRestore = value.length <= UserDataLimits.MAX_RESTORABLE_NOTE_DRAFT_LENGTH
        savedStateHandle[KEY_NOTE_DRAFT] = if (canRestore) value else ""
        savedStateHandle[KEY_NOTE_DRAFT_DIRTY] = dirty && canRestore
    }

    private fun clearPersistedDraftIfChangingElement(nextElementNumber: Int) {
        val current = _state.value
        if (current.selectedElementNumber == nextElementNumber) return
        val persisted = persistedDraft
        if (current.noteDraftDirty && current.selectedElementNumber in 1..118) {
            persistCurrentDraft()
        } else if (persisted != null && persisted.elementNumber != nextElementNumber) {
            discardPersistedDraft()
        }
    }

    private fun persistCurrentDraft() {
        val current = _state.value
        val elementNumber = current.selectedElementNumber
        if (elementNumber !in 1..118 || !current.noteDraftDirty) {
            return
        }
        val text = current.noteDraft
        if (text.isBlank()) {
            noteDraftPersistence.deleteNow()
        } else {
            noteDraftPersistence.scheduleLatest(elementNumber, text, delayMillis = 0)
        }
    }

    private fun applyPersistedDraftIfReady() {
        if (persistedDraftApplied || _state.value.loading) return
        val draft = persistedDraft ?: return
        val current = _state.value
        if (current.selectedElementNumber != draft.elementNumber) {
            discardPersistedDraft()
            return
        }
        if (current.noteDraftDirty && current.noteDraft.isNotBlank()) {
            persistedDraftApplied = true
            return
        }
        val stored = current.savedNotes
            .firstOrNull { it.elementNumber == draft.elementNumber }
            ?.text
            .orEmpty()
        if (stored == draft.text) {
            discardPersistedDraft()
            persistedDraftApplied = true
            return
        }

        val canRestoreToState = draft.text.length <=
            UserDataLimits.MAX_RESTORABLE_NOTE_DRAFT_LENGTH
        setRestorableNoteDraft(if (canRestoreToState) draft.text else "", dirty = true)
        savedStateHandle[KEY_NOTE_DRAFT_DIRTY] = true
        savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = true
        _state.update {
            it.copy(
                noteDraft = draft.text,
                noteDraftDirty = true,
                noteDraftHadContent = true,
                noteLoadPending = false,
                noteLoadFailed = false,
                noteError = null,
                noteErrorIsLoadFailure = false,
                notice = "已恢复上次未保存的笔记草稿。",
            )
        }
        persistedDraftApplied = true
    }

    private fun scheduleDraftPersistence(elementNumber: Int, text: String) {
        if (elementNumber !in 1..118 || text.isBlank()) return
        noteDraftPersistence.scheduleLatest(
            elementNumber = elementNumber,
            text = text,
            delayMillis = NOTE_DRAFT_WRITE_DEBOUNCE_MS,
        ) { result ->
            result.exceptionOrNull()?.let { error ->
                if (!noteDraftPersistenceFailureNotified) {
                    noteDraftPersistenceFailureNotified = true
                    _state.update {
                        it.copy(
                            notice = "自动保存未保存草稿失败：${error.message ?: "本机存储不可写"}。" +
                                "请及时点击“保存笔记”。",
                        )
                    }
                }
            } ?: run {
                noteDraftPersistenceFailureNotified = false
            }
        }
    }

    private fun discardPersistedDraft() {
        persistedDraft = null
        persistedDraftApplied = false
        noteDraftPersistence.deleteNow { result ->
            result.exceptionOrNull()?.let { error ->
                _state.update {
                    it.copy(
                        notice = "未能删除临时笔记草稿：${error.message ?: "本机存储不可写"}。" +
                            "下次启动时可能再次出现该草稿。",
                    )
                }
            }
        }
    }

    private fun applyNoteLoadFailure(
        elementNumber: Int,
        generation: Int,
        error: Throwable,
    ) {
        if (generation != noteLoadGeneration) return
        if (_state.value.selectedElementNumber != elementNumber) return
        val current = _state.value
        val preserveDirtyDraft = current.noteDraftDirty
        val hadContent = preserveDirtyDraft &&
            (current.noteDraftHadContent || current.noteDraft.isNotBlank())
        savedStateHandle[KEY_NOTE_LOAD_FAILED] = true
        savedStateHandle[KEY_NOTE_DRAFT_HAD_CONTENT] = hadContent
        _state.update {
            it.copy(
                noteDraft = if (preserveDirtyDraft) current.noteDraft else "",
                noteDraftHadContent = hadContent,
                noteLoadPending = false,
                noteLoadFailed = true,
                noteError = "读取本机笔记失败：${error.message ?: "数据库暂时不可读"}",
                noteErrorIsLoadFailure = true,
            )
        }
    }

    private fun openPendingElementIfReady() {
        val current = _state.value
        if (current.loading || current.pendingElementNumber !in 1..118) return
        if (current.screen == AppScreen.NOTES && current.noteSaving) return
        if (current.screen == AppScreen.NOTES && current.noteDraftDirty) return
        val element = current.elements.firstOrNull {
            it.atomicNumber == current.pendingElementNumber
        } ?: return
        savedStateHandle[KEY_PENDING_ELEMENT] = 0
        _state.update { it.copy(pendingElementNumber = 0) }
        openElement(element)
    }

    private suspend fun reconcileFavoriteAfterFailure(
        elementNumber: Int,
        operationRevision: Long,
    ) {
        if (latestFavoriteRevisionByElement[elementNumber] != operationRevision || !dataLoaded) {
            return
        }
        val favorites = withContext(Dispatchers.IO) {
            runCatching { userDataStore.favoriteNumbers() }
        }
        if (latestFavoriteRevisionByElement[elementNumber] != operationRevision || !dataLoaded) {
            return
        }
        favorites.onSuccess { stored ->
            _state.update {
                it.copy(
                    favorites = if (elementNumber in stored) {
                        it.favorites + elementNumber
                    } else {
                        it.favorites - elementNumber
                    },
                    notice = "收藏保存失败，已从本机数据库恢复真实状态。",
                )
            }
        }.onFailure {
            _state.update {
                it.copy(notice = "收藏保存失败，且无法确认本机数据库状态，请重新进入收藏页检查。")
            }
        }
    }

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_ELEMENT_SEARCH_FIELD = "element_search_field"
        const val KEY_CATEGORY = "category"
        const val KEY_SCREEN = "screen"
        const val KEY_SELECTED_ELEMENT = "selected_element"
        const val KEY_DETAIL_ORIGIN = "detail_origin"
        const val KEY_COMPARE_ORIGIN = "compare_origin"
        const val KEY_TOOL_ORIGIN_STACK = "tool_origin_stack"
        const val KEY_LEGACY_TOOL_ORIGIN = "tool_origin"
        const val KEY_CALCULATOR_ORIGIN = "calculator_origin"
        const val KEY_COMPARE_NUMBERS = "compare_numbers"
        const val KEY_NOTE_DRAFT = "note_draft"
        const val KEY_NOTE_DRAFT_DIRTY = "note_draft_dirty"
        const val KEY_NOTE_DRAFT_HAD_CONTENT = "note_draft_had_content"
        const val KEY_NOTE_LOAD_FAILED = "note_load_failed"
        const val KEY_PENDING_ELEMENT = "pending_element"
        const val KEY_FORMULA = "formula"
        const val KEY_CHEMISTRY_QUERY = "chemistry_query"
        const val KEY_CHEMISTRY_KIND = "chemistry_kind"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_PREFER_GRID = "prefer_grid"
        const val KEY_TABLE_FORM = "table_form"
        const val KEY_CELL_METRIC = "cell_metric"
        const val KEY_SORT_FIELD = "sort_field"
        const val KEY_SORT_ASCENDING = "sort_ascending"
        const val KEY_SHOW_FBLOCK = "show_fblock"
        const val KEY_LANTHANIDES_EXPANDED = "lanthanides_expanded"
        const val KEY_ACTINIDES_EXPANDED = "actinides_expanded"
        const val KEY_TABLE_ZOOM = "table_zoom"
        const val KEY_UPDATE_PENDING_PATH = "update_pending_path"
        const val KEY_UPDATE_PENDING_VERSION_CODE = "update_pending_version_code"
        const val KEY_UPDATE_PENDING_VERSION_NAME = "update_pending_version_name"
        const val KEY_UPDATE_PENDING_APPLICATION_ID = "update_pending_application_id"
        const val KEY_UPDATE_PENDING_APK_ASSET_NAME = "update_pending_apk_asset_name"
        const val KEY_UPDATE_PENDING_SHA256 = "update_pending_sha256"
        const val KEY_UPDATE_PENDING_BYTE_SIZE = "update_pending_byte_size"
        const val KEY_UPDATE_PENDING_NOTES = "update_pending_notes"
        const val KEY_UPDATE_PENDING_RELEASE_TAG = "update_pending_release_tag"
        const val KEY_UPDATE_PENDING_RELEASE_PAGE = "update_pending_release_page"
        const val KEY_UPDATE_PENDING_RELEASE_BODY = "update_pending_release_body"
        const val KEY_UPDATE_PENDING_ASSET_URL = "update_pending_asset_url"
        const val KEY_UPDATE_PENDING_ASSET_API_URL = "update_pending_asset_api_url"
        val UPDATE_PENDING_KEYS = listOf(
            KEY_UPDATE_PENDING_PATH,
            KEY_UPDATE_PENDING_VERSION_CODE,
            KEY_UPDATE_PENDING_VERSION_NAME,
            KEY_UPDATE_PENDING_APPLICATION_ID,
            KEY_UPDATE_PENDING_APK_ASSET_NAME,
            KEY_UPDATE_PENDING_SHA256,
            KEY_UPDATE_PENDING_BYTE_SIZE,
            KEY_UPDATE_PENDING_NOTES,
            KEY_UPDATE_PENDING_RELEASE_TAG,
            KEY_UPDATE_PENDING_RELEASE_PAGE,
            KEY_UPDATE_PENDING_RELEASE_BODY,
            KEY_UPDATE_PENDING_ASSET_URL,
            KEY_UPDATE_PENDING_ASSET_API_URL,
        )
        const val PREF_THEME_MODE = "theme_mode"
        const val PREF_PREFER_GRID = "prefer_grid"
        const val PREF_TABLE_FORM = "table_form"
        const val PREF_CELL_METRIC = "cell_metric"
        const val PREF_SORT_FIELD = "sort_field"
        const val PREF_SORT_ASCENDING = "sort_ascending"
        const val PREF_SHOW_FBLOCK = "show_fblock"
        const val PREF_LANTHANIDES_EXPANDED = "lanthanides_expanded"
        const val PREF_ACTINIDES_EXPANDED = "actinides_expanded"
        const val PREF_TABLE_ZOOM = "table_zoom"
        const val PREF_LAST_UPDATE_CHECK_MS = "last_update_check_epoch_ms"
        const val AUTOMATIC_UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1_000L
        const val NOTE_DRAFT_WRITE_DEBOUNCE_MS = 600L
        const val TABLE_ZOOM_WRITE_DEBOUNCE_MS = 350L
    }
}

class AppViewModelFactory(
    private val context: Context,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        modelClass: Class<T>,
        extras: CreationExtras,
    ): T {
        val repository = ElementRepository(context.applicationContext)
        val appContext = context.applicationContext
        val store = UserDataServices.store(appContext)
        val writes = UserDataServices.writeQueue(appContext)
        val savedStateHandle = extras.createSavedStateHandle()
        return AppViewModel(
            repository = repository,
            userDataStore = store,
            userDataWrites = writes,
            noteDrafts = NoteDraftStore(appContext),
            savedStateHandle = savedStateHandle,
            applicationContext = appContext,
            updateClient = UpdateClient(
                context = appContext,
                latestReleaseApi = BuildConfig.UPDATE_LATEST_RELEASE_API,
                currentVersionCode = BuildConfig.VERSION_CODE,
                applicationId = BuildConfig.APPLICATION_ID,
                manifestAssetName = BuildConfig.UPDATE_MANIFEST_ASSET_NAME,
                apkAssetName = BuildConfig.UPDATE_APK_ASSET_NAME,
            ),
        ) as T
    }
}

private data class PreferencesSnapshot(
    val preferencesAvailable: Boolean,
    val preferGrid: Boolean?,
    val themeMode: ThemeMode,
    val tableForm: PeriodicTableForm,
    val cellMetric: ElementCellMetric,
    val sortField: ElementSortField?,
    val sortAscending: Boolean?,
    val lanthanidesExpanded: Boolean?,
    val actinidesExpanded: Boolean?,
    val tableZoom: Float,
    val lastUpdateCheckEpochMillis: Long?,
)

private data class UserDataSnapshot(
    val favorites: Set<Int>,
    val notes: List<SavedNote>,
    val preferencesAvailable: Boolean,
    val preferGrid: Boolean?,
    val themeMode: ThemeMode,
    val tableForm: PeriodicTableForm,
    val cellMetric: ElementCellMetric,
    val sortField: ElementSortField?,
    val sortAscending: Boolean?,
    val lanthanidesExpanded: Boolean?,
    val actinidesExpanded: Boolean?,
    val tableZoom: Float,
    val loadFailed: Boolean,
)

private data class ScientificData(
    val isotopes: Map<Int, List<io.github.periodictable.maintain.data.Isotope>>,
    val elementProperties: Map<Int, ElementProperties>,
    val elementPropertySources: Map<
        String,
        io.github.periodictable.maintain.data.ElementPropertySource,
        >,
    val elementExtendedProperties: Map<Int, ElementExtendedProperties>,
    val compounds: List<CompoundReference>,
    val chemistryReferences: ChemistryReferenceData,
    val molecularDipoles: MolecularDipoleData,
    val rejectedIsotopes: Int,
    val isotopeLoadFailed: Boolean,
    val propertyLoadFailed: Boolean,
    val extendedPropertyLoadFailed: Boolean,
    val compoundLoadFailed: Boolean,
    val rejectedCompounds: Int,
    val chemistryReferenceLoadFailed: Boolean,
    val rejectedChemistryReferences: Int,
    val molecularDipoleLoadFailed: Boolean,
    val rejectedMolecularDipoles: Int,
)


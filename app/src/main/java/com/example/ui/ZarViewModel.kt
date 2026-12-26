package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CustomCommandEntity
import com.example.data.MountedFolderEntity
import com.example.data.UsageStatEntity
import com.example.data.ZarBackupManager
import com.example.data.ZarDatabase
import com.example.data.ZarPreferencesStore
import com.example.data.ZarRepository
import com.example.grammar.AppFilterFacet
import com.example.grammar.BangEngine
import com.example.grammar.BangMatch
import com.example.grammar.CommandDomain
import com.example.grammar.CommutativeGrammar
import com.example.grammar.CommutativeIntent
import com.example.grammar.ConnectivityFacet
import com.example.grammar.ContactFilterFacet
import com.example.grammar.FileFilterFacet
import com.example.grammar.FileCommandMutator
import com.example.grammar.PipeActionFacet
import com.example.grammar.PowerActionFacet
import com.example.grammar.ProactiveSuggester
import com.example.grammar.RuleCliAction
import com.example.grammar.RuleValidationResult
import com.example.grammar.SmartActionCommand
import com.example.grammar.SmartEntityKind
import com.example.grammar.SmartInputEngine
import com.example.grammar.SmartSearchMatcher
import com.example.grammar.SmartSuggestedAction
import com.example.grammar.SortFacet
import com.example.grammar.ThemeActionFacet
import com.example.grammar.TimeKindFacet
import com.example.grammar.TokenChip
import com.example.grammar.UserGrammarEngine
import com.example.grammar.UserGrammarRule
import com.example.grammar.VolumeActionFacet
import com.example.grammar.VolumeChannelFacet
import com.example.grammar.WebKindFacet
import com.example.grammar.ZarTokenizer
import com.example.preview.FilePreviewContent
import com.example.preview.FilePreviewLoader
import com.example.server.LocalWifiFileServer
import com.example.server.QrCodeGenerator
import com.example.system.AndroidPermissionManager
import com.example.system.AppBridge
import com.example.system.AppShortcutAction
import com.example.system.ArchiveEntryItem
import com.example.system.AvailableWidgetInfo
import com.example.system.CapabilityGrantState
import com.example.system.ClockWidgetConfig
import com.example.system.ContactEntry
import com.example.system.ContactsBridge
import com.example.system.CustomQuickAction
import com.example.system.FilePowerTools
import com.example.system.QuickActionTarget
import com.example.system.buildContactActionVars
import com.example.system.FileThumbnailCache
import com.example.system.FolderEntry
import com.example.system.GestureBinding
import com.example.system.HardwareSystemBridge
import com.example.system.HardwareToggleId
import com.example.system.HomeGestureAction
import com.example.system.HomeGestureTrigger
import com.example.system.HomeWidgetController
import com.example.system.HomeWidgetEntry
import com.example.system.InstalledApp
import com.example.system.IntentBridge
import com.example.system.NetworkAndApkTools
import com.example.system.OsCreatureExplorer
import com.example.system.OsCreatureItem
import com.example.system.SafFileBridge
import com.example.system.SafFileItem
import com.example.system.StorageMountOption
import com.example.system.SystemWallpaperTarget
import com.example.system.WallpaperHelper
import com.example.system.WallpaperMode
import com.example.system.WallpaperPreset
import com.example.system.WidgetBindOutcome
import com.example.system.ZarCapability
import com.example.ui.theme.ZarThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.util.Locale

class ZarViewModel(application: Application) : AndroidViewModel(application) {

    private val db = ZarDatabase.getInstance(application)
    private val prefsStore = ZarPreferencesStore(application)
    private val repository = ZarRepository(db, prefsStore)
    private val appBridge = AppBridge(application)
    private val contactsBridge = ContactsBridge(application)
    private val hardwareBridge = HardwareSystemBridge(application)
    private val intentBridge = IntentBridge(application, appBridge, contactsBridge, hardwareBridge)
    private val fileBridge = SafFileBridge(application)
    private val wifiServer = LocalWifiFileServer(application)
    private val previewLoader = FilePreviewLoader(application)
    private val backupManager = ZarBackupManager(application)
    private val permissionManager = AndroidPermissionManager(application)
    val widgetController = HomeWidgetController(application)
    private val wallpaperHelper = WallpaperHelper(application)

    private data class PendingWidgetPlacement(
        val appWidgetId: Int,
        val providerFlatName: String,
        val label: String,
        val defaultHeightDp: Int
    )

    private var pendingWidgetPlacement: PendingWidgetPlacement? = null

    private val _uiState = MutableStateFlow(ZarUiState())
    val uiState: StateFlow<ZarUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ZarUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<ZarUiEvent> = _events.asSharedFlow()

    @Volatile
    private var installedApps: List<InstalledApp> = emptyList()
    @Volatile
    private var contacts: List<ContactEntry> = emptyList()
    @Volatile
    private var indexedFiles: List<SafFileItem> = emptyList()
    @Volatile
    private var rootFoldersCache: List<FolderEntry> = emptyList()
    @Volatile
    private var activeFolderSubfolders: List<FolderEntry> = emptyList()
    @Volatile
    private var activeFolderFiles: List<SafFileItem> = emptyList()
    @Volatile
    private var usageMap: Map<String, UsageStatEntity> = emptyMap()
    @Volatile
    private var cachedUsageBoosts: Map<String, Double> = emptyMap()
    @Volatile
    private var customCommandsCache: List<CustomCommandEntity> = emptyList()
    @Volatile
    private var cachedUserGrammarRules: List<UserGrammarRule> = emptyList()
    private var lastAuditActivity: WeakReference<Activity>? = null

    private var suggestionJob: Job? = null
    private var reindexJob: Job? = null
    private var folderLoadJob: Job? = null
    private var creaturePreviewJob: Job? = null
    private var pingJob: Job? = null
    private var duplicateScanJob: Job? = null
    private var archiveJob: Job? = null
    private var previewLoadJob: Job? = null
    private var pdfPrefetchJob: Job? = null
    private var lastInputLength: Int = 0
    private var lastDismissedClipboardText: String? = null
    private var lastAutoLaunchedKey: String? = null
    private var pendingDirectCallPhone: String? = null
    private var historyCursor: Int = -1

    init {
        viewModelScope.launch {
            repository.ensureStarterCommands()
        }
        observeStreams()
        refreshSystemData()
    }

    private fun observeStreams() {
        viewModelScope.launch {
            repository.customCommands.collect { list ->
                customCommandsCache = list
                cachedUserGrammarRules = list
                    .filter { UserGrammarEngine.isDotGrammarTrigger(it.trigger) }
                    .map { UserGrammarRule(it.trigger, it.expansion, it.description) }
                _uiState.update { state ->
                    state.copy(
                        customCommands = list,
                        feedbackCard = if (state.feedbackCard is InlineFeedbackCard.GrammarRulesCard) {
                            InlineFeedbackCard.GrammarRulesCard(
                                list.filter { UserGrammarEngine.isDotGrammarTrigger(it.trigger) }
                            )
                        } else state.feedbackCard
                    )
                }
                if (_uiState.value.inputText.isNotBlank()) {
                    recomputeSuggestions(_uiState.value.inputText)
                }
            }
        }
        viewModelScope.launch {
            repository.usageStats.collect { stats ->
                usageMap = stats.associateBy { it.targetKey }
                cachedUsageBoosts = usageMap.mapValues { ZarRepository.computeAdaptiveScore(it.value) }
                if (installedApps.isNotEmpty()) {
                    val favs = computeFavoriteApps(installedApps)
                    _uiState.update { it.copy(favoriteApps = favs) }
                }
                if (_uiState.value.inputText.isNotBlank()) {
                    recomputeSuggestions(_uiState.value.inputText)
                }
            }
        }
        viewModelScope.launch {
            repository.mountedFolders.collect { folders ->
                _uiState.update { it.copy(mountedFolders = folders) }
                refreshPermissions()
                reindexFiles(folders)
            }
        }
        viewModelScope.launch {
            repository.quickNotes.collect { notes ->
                _uiState.update { it.copy(quickNotes = notes) }
            }
        }
        viewModelScope.launch {
            repository.recentHistory.collect { history ->
                _uiState.update { it.copy(recentHistory = history) }
            }
        }
        viewModelScope.launch {
            repository.preferences.collect { prefs ->
                val prevPrefs = _uiState.value.preferences
                _uiState.update {
                    it.copy(
                        preferences = prefs,
                        clipboardSuggestion = if (!prefs.showClipboardPill) null else it.clipboardSuggestion
                    )
                }
                if (prevPrefs.contactsPermissionAskedBefore != prefs.contactsPermissionAskedBefore) {
                    refreshPermissions()
                }
                if (prevPrefs.themeMode != prefs.themeMode || prevPrefs.doubleTapToLock != prefs.doubleTapToLock) {
                    refreshHardwareToggleStates(prefs)
                }
                if (prevPrefs.fuzzySearchEnabled != prefs.fuzzySearchEnabled && _uiState.value.inputText.isNotBlank()) {
                    recomputeSuggestions(_uiState.value.inputText)
                }
                if (!prevPrefs.showClipboardPill && prefs.showClipboardPill) {
                    checkClipboardSuggestion()
                }
            }
        }
        viewModelScope.launch {
            wifiServer.session.collect { session ->
                _uiState.update { it.copy(wifiSession = session) }
            }
        }
        viewModelScope.launch {
            com.example.preview.BackgroundMediaEngine.init(getApplication())
            com.example.preview.BackgroundMediaEngine.state.collect { mediaState ->
                _uiState.update { it.copy(backgroundMedia = mediaState) }
            }
        }
    }

    fun refreshSystemData() {
        viewModelScope.launch {
            val hasContacts = contactsBridge.hasPermission()
            val (loadedApps, loadedContacts, telemetry) = coroutineScope {
                val appsDeferred = async { appBridge.loadInstalledApps() }
                val contactsDeferred = async { if (hasContacts) contactsBridge.loadContacts() else contacts }
                val telemetryDeferred = async { hardwareBridge.readTelemetryAsync(forceRefresh = true) }
                Triple(appsDeferred.await(), contactsDeferred.await(), telemetryDeferred.await())
            }
            installedApps = loadedApps
            contacts = loadedContacts

            val hasAllFiles = permissionManager.isAllFilesAccessGranted()
            val audit = permissionManager.auditAll(
                activity = lastAuditActivity?.get(),
                mountedFolders = _uiState.value.mountedFolders,
                contactsAskedBefore = _uiState.value.preferences.contactsPermissionAskedBefore
            )
            val prefs = _uiState.value.preferences
            val hwStates = hardwareBridge.readHardwareToggleStates(
                darkThemeOn = prefs.themeMode == ZarThemeMode.DARK,
                doubleTapLockEnabled = prefs.doubleTapToLock
            )
            val favApps = computeFavoriteApps(installedApps)
            _uiState.update {
                it.copy(
                    hasContactsPermission = hasContacts,
                    hasAllFilesAccess = hasAllFiles,
                    hardwareToggleStates = hwStates,
                    permissionAudit = audit,
                    allInstalledApps = installedApps,
                    favoriteApps = favApps,
                    installedAppCount = installedApps.size,
                    contactCount = contacts.size,
                    telemetry = telemetry,
                    feedbackCard = if (it.feedbackCard is InlineFeedbackCard.PermissionsCard) {
                        InlineFeedbackCard.PermissionsCard(audit)
                    } else it.feedbackCard
                )
            }
            if (hasAllFiles && indexedFiles.isEmpty()) {
                reindexFiles(_uiState.value.mountedFolders)
            }
            if (_uiState.value.inputText.isNotBlank()) {
                recomputeSuggestions(_uiState.value.inputText)
            }
        }
    }

    private fun computeFavoriteApps(apps: List<InstalledApp>): List<InstalledApp> {
        if (apps.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        return apps
            .sortedByDescending { app ->
                val stat = usageMap["app:${app.packageName}"]
                ZarRepository.computeAdaptiveScore(stat, app.firstInstallTime, now)
            }
            .take(5)
    }

    fun onHostResumed(activity: Activity) {
        val state = _uiState.value
        val wasLauncher = state.permissionAudit.itemFor(ZarCapability.DEFAULT_LAUNCHER)?.isGranted == true
        refreshPermissions(activity)
        refreshHardwareToggleStates()
        val isNowLauncher = permissionManager.isDefaultLauncher()
        if (isNowLauncher != wasLauncher) {
            refreshSystemData()
        } else {
            viewModelScope.launch {
                val telemetry = hardwareBridge.readTelemetryAsync(forceRefresh = false)
                _uiState.update { it.copy(telemetry = telemetry) }
            }
        }
        val prefs = _uiState.value.preferences
        if (prefs.clipboardHistoryEnabled) {
            viewModelScope.launch(Dispatchers.Default) {
                val clip = runCatching { hardwareBridge.readClipboard() }.getOrNull()?.trim()
                if (!clip.isNullOrBlank()) {
                    repository.preferencesStore.recordClipboardText(clip)
                }
            }
        }
        if (prefs.showClipboardPill) {
            checkClipboardSuggestion()
        }
        if (prefs.autoFocusKeyboard &&
            state.currentScreen == ZarScreen.HOME &&
            !state.isWidgetEditMode &&
            !state.showAppDrawer &&
            !state.isNumpadOpen &&
            !state.showQuickSketch &&
            state.activeArchiveFile == null &&
            state.activePreviewFile == null
        ) {
            _events.tryEmit(ZarUiEvent.FocusCommandCapsule)
        }
    }

    fun checkClipboardSuggestion() {
        val prefs = _uiState.value.preferences
        if (!prefs.showClipboardPill) {
            _uiState.update { it.copy(clipboardSuggestion = null) }
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            val rawClip = runCatching { hardwareBridge.readClipboard() }.getOrNull()?.trim().orEmpty()
            if (rawClip.isBlank() || rawClip.length > 220 || rawClip == lastDismissedClipboardText) {
                if (rawClip.isBlank()) {
                    _uiState.update { it.copy(clipboardSuggestion = null) }
                }
                return@launch
            }
            val analyzed = SmartInputEngine.analyze(
                rawInput = rawClip,
                contacts = contacts,
                installedApps = installedApps,
                hasCalcResult = false,
                contactQuickActions = _uiState.value.preferences.enabledActionsFor(QuickActionTarget.CONTACT)
            )
            val actionableKinds = setOf(
                SmartEntityKind.PHONE_NUMBER,
                SmartEntityKind.EMAIL_ADDRESS,
                SmartEntityKind.URL_OR_DOMAIN,
                SmartEntityKind.LOCAL_IP,
                SmartEntityKind.IBAN,
                SmartEntityKind.COORDINATES,
                SmartEntityKind.SOCIAL_HANDLE,
                SmartEntityKind.ANDROID_PACKAGE
            )
            val validSuggestion = analyzed?.takeIf { it.kind in actionableKinds && it.actions.isNotEmpty() }
            _uiState.update { it.copy(clipboardSuggestion = validSuggestion) }
        }
    }

    fun dismissClipboardPill() {
        val currentClip = runCatching { hardwareBridge.readClipboard() }.getOrNull()?.trim()
        if (!currentClip.isNullOrBlank()) {
            lastDismissedClipboardText = currentClip
        }
        _uiState.update { it.copy(clipboardSuggestion = null) }
    }

    fun executeClipboardSuggestionAction(action: SmartSuggestedAction) {
        dismissClipboardPill()
        executeSmartAction(action)
    }

    fun refreshHardwareToggleStates(prefsOverride: com.example.data.ZarPreferences? = null) {
        val prefs = prefsOverride ?: _uiState.value.preferences
        val hwStates = hardwareBridge.readHardwareToggleStates(
            darkThemeOn = prefs.themeMode == ZarThemeMode.DARK,
            doubleTapLockEnabled = prefs.doubleTapToLock
        )
        _uiState.update { it.copy(hardwareToggleStates = hwStates) }
    }

    fun refreshPermissions(activity: Activity? = null) {
        if (activity != null) {
            lastAuditActivity = WeakReference(activity)
        }
        val act = activity ?: lastAuditActivity?.get()
        val state = _uiState.value
        val wasContactsGranted = state.hasContactsPermission
        val wasAllFilesGranted = state.hasAllFilesAccess
        val audit = permissionManager.auditAll(
            activity = act,
            mountedFolders = state.mountedFolders,
            contactsAskedBefore = state.preferences.contactsPermissionAskedBefore
        )
        val isContactsGranted = audit.itemFor(ZarCapability.CONTACTS)?.isGranted == true
        val isAllFilesGranted = permissionManager.isAllFilesAccessGranted()
        val hwStates = hardwareBridge.readHardwareToggleStates(
            darkThemeOn = state.preferences.themeMode == ZarThemeMode.DARK,
            doubleTapLockEnabled = state.preferences.doubleTapToLock
        )

        _uiState.update {
            it.copy(
                hasContactsPermission = isContactsGranted,
                hasAllFilesAccess = isAllFilesGranted,
                hardwareToggleStates = hwStates,
                permissionAudit = audit,
                feedbackCard = if (it.feedbackCard is InlineFeedbackCard.PermissionsCard) {
                    InlineFeedbackCard.PermissionsCard(audit)
                } else it.feedbackCard
            )
        }

        if (isContactsGranted && (!wasContactsGranted || contacts.isEmpty())) {
            viewModelScope.launch {
                contacts = contactsBridge.loadContacts()
                _uiState.update { it.copy(contactCount = contacts.size) }
                recomputeSuggestions(_uiState.value.inputText)
            }
        }
        if (isAllFilesGranted && (!wasAllFilesGranted || indexedFiles.isEmpty())) {
            reindexFiles(state.mountedFolders)
        }
    }

    fun requestCapability(capability: ZarCapability, activity: Activity? = null) {
        if (activity != null) {
            lastAuditActivity = WeakReference(activity)
        }
        val act = activity ?: lastAuditActivity?.get()
        val audit = permissionManager.auditAll(
            activity = act,
            mountedFolders = _uiState.value.mountedFolders,
            contactsAskedBefore = _uiState.value.preferences.contactsPermissionAskedBefore
        )
        _uiState.update {
            it.copy(
                permissionAudit = audit,
                hasContactsPermission = audit.itemFor(ZarCapability.CONTACTS)?.isGranted == true
            )
        }
        val item = audit.itemFor(capability) ?: return

        when (capability) {
            ZarCapability.CONTACTS -> {
                when (item.state) {
                    CapabilityGrantState.GRANTED -> {
                        refreshPermissions(act)
                        showStatus("Rehber izni zaten aktif (${contacts.size} kişi).")
                    }
                    CapabilityGrantState.NOT_REQUESTED -> {
                        viewModelScope.launch { repository.preferencesStore.markContactsPermissionAsked() }
                        _events.tryEmit(ZarUiEvent.RequestContactsPermission)
                    }
                    CapabilityGrantState.RATIONALE_NEEDED,
                    CapabilityGrantState.PERMANENTLY_DENIED,
                    CapabilityGrantState.SETTINGS_REQUIRED,
                    CapabilityGrantState.REVOKED -> {
                        _uiState.update { it.copy(pendingPermissionDialog = item) }
                    }
                }
            }

            ZarCapability.DEFAULT_LAUNCHER, ZarCapability.APP_SHORTCUTS_HOST -> {
                if (item.isGranted) {
                    showStatus("Zar zaten varsayılan başlatıcı.")
                } else {
                    _events.tryEmit(ZarUiEvent.RequestRoleHome)
                }
            }

            ZarCapability.ALL_FILES_STORAGE -> {
                if (item.isGranted) {
                    reindexFiles(_uiState.value.mountedFolders)
                    showStatus("Tam depolama ve SD kart erişimi aktif (${indexedFiles.size} dosya).")
                } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    _uiState.update { it.copy(pendingPermissionDialog = item) }
                } else {
                    _events.tryEmit(ZarUiEvent.LaunchMountFolderPicker)
                }
            }

            ZarCapability.LOCK_SCREEN_ADMIN -> {
                if (item.isGranted) {
                    showStatus("Ekran kilidi (çift dokunuş / .kilit) yetkisi zaten aktif.")
                } else {
                    _uiState.update { it.copy(pendingPermissionDialog = item) }
                }
            }

            ZarCapability.WRITE_SYSTEM_SETTINGS -> {
                if (item.isGranted) {
                    showStatus("Sistem ayarları yazma izni zaten aktif.")
                } else {
                    _uiState.update { it.copy(pendingPermissionDialog = item) }
                }
            }

            ZarCapability.STORAGE_FOLDERS -> {
                _events.tryEmit(ZarUiEvent.LaunchMountFolderPicker)
            }

            ZarCapability.DND_SILENT_POLICY -> {
                if (item.isGranted) {
                    showStatus("Rahatsız Etme / Sessiz Mod izni zaten aktif.")
                } else {
                    _uiState.update { it.copy(pendingPermissionDialog = item) }
                }
            }
        }
    }

    fun confirmPermissionDialog() {
        val item = _uiState.value.pendingPermissionDialog ?: return
        _uiState.update { it.copy(pendingPermissionDialog = null) }
        when (item.capability) {
            ZarCapability.CONTACTS -> {
                if (item.state == CapabilityGrantState.PERMANENTLY_DENIED) {
                    _events.tryEmit(ZarUiEvent.OpenAppPermissionSettings)
                } else {
                    viewModelScope.launch { repository.preferencesStore.markContactsPermissionAsked() }
                    _events.tryEmit(ZarUiEvent.RequestContactsPermission)
                }
            }
            ZarCapability.ALL_FILES_STORAGE -> {
                _events.tryEmit(ZarUiEvent.RequestAllFilesAccess)
            }
            ZarCapability.LOCK_SCREEN_ADMIN -> {
                _events.tryEmit(ZarUiEvent.RequestDeviceAdminLock)
            }
            ZarCapability.WRITE_SYSTEM_SETTINGS -> {
                _events.tryEmit(ZarUiEvent.RequestWriteSettings)
            }
            ZarCapability.DND_SILENT_POLICY -> {
                _events.tryEmit(ZarUiEvent.OpenDndPolicySettings)
            }
            ZarCapability.DEFAULT_LAUNCHER, ZarCapability.APP_SHORTCUTS_HOST -> {
                _events.tryEmit(ZarUiEvent.RequestRoleHome)
            }
            ZarCapability.STORAGE_FOLDERS -> {
                _events.tryEmit(ZarUiEvent.LaunchMountFolderPicker)
            }
        }
    }

    fun dismissPermissionDialog() {
        _uiState.update { it.copy(pendingPermissionDialog = null) }
    }

    fun requestNextMissingPermission(activity: Activity? = null) {
        refreshPermissions(activity)
        val items = _uiState.value.permissionAudit.items
        val next = items.firstOrNull { it.isEssential && !it.isGranted }
            ?: items.firstOrNull { !it.isGranted }
        if (next == null) {
            showStatus("Tüm Android izinleri ve yetkileri aktif.")
        } else {
            requestCapability(next.capability, activity)
        }
    }

    fun onContactsPermissionResult(granted: Boolean, activity: Activity? = null) {
        if (activity != null) {
            lastAuditActivity = WeakReference(activity)
        }
        viewModelScope.launch {
            repository.preferencesStore.markContactsPermissionAsked()
            val audit = permissionManager.auditAll(
                activity = activity ?: lastAuditActivity?.get(),
                mountedFolders = _uiState.value.mountedFolders,
                contactsAskedBefore = true
            )
            if (granted) {
                contacts = contactsBridge.loadContacts()
                _uiState.update {
                    it.copy(
                        hasContactsPermission = true,
                        permissionAudit = audit,
                        contactCount = contacts.size,
                        feedbackCard = if (it.feedbackCard is InlineFeedbackCard.PermissionsCard) {
                            InlineFeedbackCard.PermissionsCard(audit)
                        } else {
                            InlineFeedbackCard.StatusBanner("${contacts.size} kişi rehberden senkronize edildi.")
                        }
                    )
                }
                recomputeSuggestions(_uiState.value.inputText)
            } else {
                val permDenied = audit.itemFor(ZarCapability.CONTACTS)?.state == CapabilityGrantState.PERMANENTLY_DENIED
                _uiState.update {
                    it.copy(
                        hasContactsPermission = false,
                        permissionAudit = audit,
                        feedbackCard = if (it.feedbackCard is InlineFeedbackCard.PermissionsCard) {
                            InlineFeedbackCard.PermissionsCard(audit)
                        } else {
                            InlineFeedbackCard.StatusBanner(
                                message = if (permDenied) {
                                    "Rehber izni Android ayarlarından kapatılmış. Ayarlardan açabilir veya numara yazarak devam edebilirsiniz."
                                } else {
                                    "Rehber izni verilmedi. Numara yazarak yine de arama veya mesaj başlatabilirsiniz."
                                },
                                isError = true,
                                actionLabel = if (permDenied) "İzinler" else null,
                                actionCommand = if (permDenied) ".izin" else null
                            )
                        }
                    )
                }
            }
        }
    }

    fun requestContactsPermission(activity: Activity? = null) {
        requestCapability(ZarCapability.CONTACTS, activity)
    }

    fun createRoleHomeIntent(): Intent? = permissionManager.createRoleHomeIntent()
    fun createHomeSettingsIntent(): Intent = permissionManager.createHomeSettingsIntent()
    fun createAppDetailsSettingsIntent(): Intent = permissionManager.createAppDetailsSettingsIntent()
    fun createDndPolicySettingsIntent(): Intent = permissionManager.createDndPolicySettingsIntent()
    fun createAllFilesAccessIntent(): Intent = permissionManager.createAllFilesAccessIntent()
    fun createAllFilesAccessFallbackIntent(): Intent = permissionManager.createAllFilesAccessFallbackIntent()
    fun createDeviceAdminLockIntent(): Intent = permissionManager.createDeviceAdminLockIntent()
    fun createWriteSettingsIntent(): Intent = permissionManager.createWriteSettingsIntent()

    fun onFolderMounted(uri: Uri) {
        viewModelScope.launch {
            val label = fileBridge.persistTreePermission(uri)
            repository.addMountedFolder(uri.toString(), label)
            _uiState.update {
                it.copy(
                    feedbackCard = InlineFeedbackCard.StatusBanner("'$label' klasörü bağlandı ve indekslendi.")
                )
            }
        }
    }

    fun removeMountedFolder(uri: String) {
        viewModelScope.launch {
            repository.removeMountedFolder(uri)
        }
    }

    fun onExternalFilePicked(uri: Uri) {
        viewModelScope.launch {
            val item = withContext(Dispatchers.IO) { fileBridge.inspectSingleUri(uri) }
            if (item != null) {
                openFilePreview(item)
            } else {
                showStatus("Seçilen dosya açılamadı.", isError = true)
            }
        }
    }

    private fun reindexFiles(folders: List<MountedFolderEntity>) {
        reindexJob?.cancel()
        val hasAllFiles = permissionManager.isAllFilesAccessGranted()
        if (folders.isEmpty() && !hasAllFiles) {
            indexedFiles = emptyList()
            rootFoldersCache = emptyList()
            _uiState.update { it.copy(isIndexingFiles = false, indexedFileCount = 0, folderMatches = emptyList()) }
            if (_uiState.value.inputText.isNotBlank()) recomputeSuggestions(_uiState.value.inputText)
            return
        }
        reindexJob = viewModelScope.launch {
            _uiState.update { it.copy(isIndexingFiles = true) }
            val (roots, files) = coroutineScope {
                val rootsDef = async { fileBridge.listRootFolders(folders, hasAllFiles) }
                val filesDef = async { fileBridge.indexAllFiles(folders, hasAllFiles) }
                rootsDef.await() to filesDef.await()
            }
            rootFoldersCache = roots
            indexedFiles = files
            _uiState.update {
                it.copy(
                    isIndexingFiles = false,
                    indexedFileCount = indexedFiles.size
                )
            }
            if (_uiState.value.folderStack.isNotEmpty()) {
                reloadCurrentFolder()
            } else if (_uiState.value.inputText.isNotBlank()) {
                recomputeSuggestions(_uiState.value.inputText)
            }
        }
    }

    fun onInputChanged(newText: String) {
        val prevLength = lastInputLength
        lastInputLength = newText.length
        historyCursor = -1
        if (newText.isBlank()) {
            lastAutoLaunchedKey = null
        }
        _uiState.update { it.copy(inputText = newText, selectedIndex = 0) }
        recomputeSuggestions(newText, isTypingForward = newText.length > prevLength)
    }

    fun clearInput() {
        suggestionJob?.cancel()
        folderLoadJob?.cancel()
        activeFolderSubfolders = emptyList()
        activeFolderFiles = emptyList()
        lastInputLength = 0
        lastAutoLaunchedKey = null
        historyCursor = -1
        _uiState.update {
            it.copy(
                inputText = "",
                selectedIndex = 0,
                feedbackCard = null,
                commandPlan = null,
                prediction = com.example.grammar.ProactivePrediction("", null, emptyList(), emptyList()),
                calcResult = null,
                bangMatch = null,
                smartContext = null,
                universalMatches = emptyList(),
                fileMatches = emptyList(),
                folderStack = emptyList(),
                folderMatches = emptyList(),
                contactActionMatches = emptyList(),
                osCreatureMatches = emptyList()
            )
        }
    }

    /** #6 Terminal-style capsule swipe right/left history cycling & swipe-up recall. */
    fun cycleCommandHistoryPrev(): Boolean {
        val history = _uiState.value.recentHistory.map { it.commandText }.distinct()
        if (history.isEmpty()) return false
        val nextIdx = (historyCursor + 1).coerceAtMost(history.lastIndex)
        if (nextIdx == historyCursor) return false
        historyCursor = nextIdx
        val cmd = history[nextIdx]
        lastInputLength = cmd.length
        _uiState.update { it.copy(inputText = cmd, selectedIndex = 0) }
        recomputeSuggestions(cmd, isTypingForward = false)
        return true
    }

    fun cycleCommandHistoryNext(): Boolean {
        if (historyCursor < 0) return false
        val history = _uiState.value.recentHistory.map { it.commandText }.distinct()
        val nextIdx = historyCursor - 1
        if (nextIdx < 0) {
            historyCursor = -1
            clearInput()
            return true
        }
        historyCursor = nextIdx
        val cmd = history.getOrNull(nextIdx) ?: return false
        lastInputLength = cmd.length
        _uiState.update { it.copy(inputText = cmd, selectedIndex = 0) }
        recomputeSuggestions(cmd, isTypingForward = false)
        return true
    }

    fun recallLastCommand(): Boolean {
        val last = _uiState.value.recentHistory.firstOrNull()?.commandText ?: return false
        historyCursor = 0
        lastInputLength = last.length
        _uiState.update { it.copy(inputText = last, selectedIndex = 0) }
        recomputeSuggestions(last, isTypingForward = false)
        return true
    }

    private fun activeUserGrammarRules(): List<UserGrammarRule> = cachedUserGrammarRules

    fun validateGrammarRule(trigger: String, expansion: String): RuleValidationResult {
        return UserGrammarEngine.validate(
            trigger = trigger,
            expansion = expansion,
            existingRules = activeUserGrammarRules()
        )
    }

    fun applyTokenChip(chip: TokenChip) {
        val current = _uiState.value.inputText
        val plan = CommutativeGrammar.parsePlan(current, activeUserGrammarRules())
        val updated = when {
            current.isBlank() -> chip.insertText
            chip.replacesActiveToken && plan.tokenized.activeDotPrefix != null -> {
                current.dropLast(plan.tokenized.activeDotPrefix.length) + chip.insertText
            }
            chip.replacesActiveToken && current.trim() == "." -> chip.insertText
            plan.tokenized.hasTrailingDot && chip.insertText.startsWith(".") -> {
                current.dropLast(1) + chip.insertText
            }
            chip.insertText.startsWith(".") && !current.endsWith(" ") && plan.primary.isCommandMode -> {
                current + chip.insertText
            }
            !current.endsWith(" ") && !chip.insertText.startsWith(" ") && !chip.insertText.startsWith(".") -> {
                "$current ${chip.insertText}"
            }
            else -> current + chip.insertText
        }
        onInputChanged(updated)
    }

    fun acceptGhostCompletion(): Boolean {
        val next = _uiState.value.prediction.acceptCompletionText ?: return false
        if (next == _uiState.value.inputText) return false
        onInputChanged(next)
        return true
    }

    fun moveSelection(delta: Int) {
        val state = _uiState.value
        val count = when {
            state.fileMatches.isNotEmpty() -> state.fileMatches.size
            state.folderMatches.isNotEmpty() -> state.folderMatches.size
            state.osCreatureMatches.isNotEmpty() -> state.osCreatureMatches.size.coerceAtMost(10)
            state.contactActionMatches.isNotEmpty() -> state.contactActionMatches.size.coerceAtMost(8)
            state.inputText.isNotBlank() && state.universalMatches.isNotEmpty() -> state.universalMatches.size.coerceAtMost(10)
            else -> 0
        }
        if (count <= 0) return
        val next = (state.selectedIndex + delta).coerceIn(0, count - 1)
        _uiState.update { it.copy(selectedIndex = next) }
    }

    fun openStudio() {
        _uiState.update { it.copy(currentScreen = ZarScreen.STUDIO) }
    }

    fun closeStudio() {
        val shouldFocus = _uiState.value.preferences.autoFocusKeyboard
        _uiState.update { it.copy(currentScreen = ZarScreen.HOME) }
        if (shouldFocus) {
            _events.tryEmit(ZarUiEvent.FocusCommandCapsule)
        }
    }

    fun openFidget() {
        _uiState.update {
            it.copy(
                currentScreen = ZarScreen.FIDGET,
                showHomeLongPressMenu = false
            )
        }
    }

    fun closeFidget() {
        _uiState.update { it.copy(currentScreen = ZarScreen.HOME) }
    }

    fun openCreaturePreview(item: OsCreatureItem) {
        creaturePreviewJob?.cancel()
        _uiState.update { it.copy(activeCreaturePreview = item) }
        val action = item.androidAction ?: return
        if (item.resolvedHandlers.isNotEmpty()) return
        creaturePreviewJob = viewModelScope.launch {
            val handlers = OsCreatureExplorer.resolveHandlersAsync(getApplication(), action, item.dataUri)
            if (handlers.isNotEmpty()) {
                _uiState.update { state ->
                    if (state.activeCreaturePreview?.id == item.id) {
                        state.copy(activeCreaturePreview = state.activeCreaturePreview.copy(resolvedHandlers = handlers))
                    } else state
                }
            }
        }
    }

    fun previewApp(app: InstalledApp) {
        openCreaturePreview(OsCreatureExplorer.buildAppPreview(app))
    }

    fun previewContact(contact: ContactEntry) {
        openCreaturePreview(OsCreatureExplorer.buildContactPreview(contact))
    }

    fun dismissCreaturePreview() {
        creaturePreviewJob?.cancel()
        _uiState.update { it.copy(activeCreaturePreview = null) }
    }

    fun executeCreature(item: OsCreatureItem) {
        dismissCreaturePreview()
        executeRawCommand(item.executeCommand)
    }

    fun openAppDrawer() {
        _uiState.update { it.copy(showAppDrawer = true, showHomeLongPressMenu = false) }
    }

    fun dismissAppDrawer() {
        _uiState.update { it.copy(showAppDrawer = false) }
    }

    fun openNumpad() {
        val currentText = _uiState.value.inputText.trim()
        val prefill = if (currentText.isNotEmpty() && currentText.all { it.isDigit() || it in "+*#- ()" }) {
            currentText.filter { it.isDigit() || it in "+*#" }.take(24)
        } else {
            _uiState.value.numpadDigits
        }
        val matches = computeNumpadT9Matches(prefill)
        _uiState.update {
            it.copy(
                isNumpadOpen = true,
                numpadDigits = prefill,
                numpadMatches = matches,
                showHomeLongPressMenu = false,
                showAppDrawer = false
            )
        }
    }

    fun closeNumpad(clearDigits: Boolean = true) {
        _uiState.update {
            it.copy(
                isNumpadOpen = false,
                numpadDigits = if (clearDigits) "" else it.numpadDigits,
                numpadMatches = if (clearDigits) emptyList() else it.numpadMatches
            )
        }
    }

    fun appendNumpadDigit(symbol: String) {
        val current = _uiState.value.numpadDigits
        if (current.length >= 24) return
        val next = current + symbol
        val matches = computeNumpadT9Matches(next)
        _uiState.update { it.copy(numpadDigits = next, numpadMatches = matches) }
    }

    fun backspaceNumpadDigit() {
        val current = _uiState.value.numpadDigits
        if (current.isEmpty()) return
        val next = current.dropLast(1)
        val matches = computeNumpadT9Matches(next)
        _uiState.update { it.copy(numpadDigits = next, numpadMatches = matches) }
    }

    fun clearNumpadDigits() {
        _uiState.update { it.copy(numpadDigits = "", numpadMatches = emptyList()) }
    }

    fun dialFromNumpad() {
        val state = _uiState.value
        val digits = state.numpadDigits.trim()
        if (digits.isNotEmpty()) {
            callPhoneDirectly(digits)
        } else if (state.lastDialedNumber.isNotBlank()) {
            val recalled = state.lastDialedNumber
            val matches = computeNumpadT9Matches(recalled)
            _uiState.update { it.copy(numpadDigits = recalled, numpadMatches = matches) }
        } else {
            contactsBridge.dial("")
        }
    }

    fun callContactFromNumpad(contact: ContactEntry) {
        val phone = contact.primaryPhone ?: return
        viewModelScope.launch { repository.recordUsage("contact:${contact.id}") }
        callPhoneDirectly(phone)
    }

    fun saveNumpadContact(rawPhone: String) {
        val clean = rawPhone.trim()
        if (clean.isBlank()) return
        if (!contactsBridge.insertContact(name = "", phone = clean)) {
            showStatus("Kişi ekleme ekranı açılamadı", isError = true)
        }
    }

    private fun computeNumpadT9Matches(rawQuery: String): List<ContactEntry> {
        val queryDigits = rawQuery.filter { it.isDigit() }
        if (queryDigits.isEmpty() || contacts.isEmpty()) return emptyList()
        val boosts = cachedUsageBoosts
        return contacts.mapNotNull { contact ->
            var bestScore = 0.0
            for (phoneEntry in contact.phones) {
                val phoneDigits = phoneEntry.number.filter { it.isDigit() }
                val idx = phoneDigits.indexOf(queryDigits)
                if (idx >= 0) {
                    val s = when {
                        idx == 0 -> 140.0
                        phoneDigits.startsWith("90") && idx == 2 -> 135.0
                        phoneDigits.startsWith("0") && idx == 1 -> 132.0
                        else -> 95.0 - idx.coerceAtMost(20)
                    }
                    if (s > bestScore) bestScore = s
                }
            }
            if (queryDigits.none { it == '0' || it == '1' }) {
                val t9Name = toT9Digits(contact.displayName)
                val nameIdx = t9Name.indexOf(queryDigits)
                if (nameIdx >= 0) {
                    val atWordStart = nameIdx == 0 || t9Name[nameIdx - 1] == ' '
                    val s = if (atWordStart) 128.0 - nameIdx.coerceAtMost(15) else 82.0 - nameIdx.coerceAtMost(20)
                    if (s > bestScore) bestScore = s
                } else {
                    val compactT9 = t9Name.replace(" ", "")
                    val cIdx = compactT9.indexOf(queryDigits)
                    if (cIdx >= 0) {
                        val s = if (cIdx == 0) 118.0 else 74.0 - cIdx.coerceAtMost(20)
                        if (s > bestScore) bestScore = s
                    }
                }
            }
            if (bestScore <= 0.0) return@mapNotNull null
            val starBonus = if (contact.isStarred) 12.0 else 0.0
            val usageBonus = (boosts["contact:${contact.id}"] ?: 0.0).coerceAtMost(25.0)
            contact to (bestScore + starBonus + usageBonus)
        }
            .sortedByDescending { it.second }
            .take(4)
            .map { it.first }
    }

    private fun toT9Digits(text: String): String = buildString(text.length) {
        for (ch in text.lowercase(Locale.ROOT)) {
            append(
                when (ch) {
                    'a', 'b', 'c', 'ç' -> '2'
                    'd', 'e', 'f' -> '3'
                    'g', 'ğ', 'h', 'i', 'ı', 'î' -> '4'
                    'j', 'k', 'l' -> '5'
                    'm', 'n', 'o', 'ö' -> '6'
                    'p', 'q', 'r', 's', 'ş' -> '7'
                    't', 'u', 'ü', 'v' -> '8'
                    'w', 'x', 'y', 'z' -> '9'
                    ' ' -> ' '
                    else -> if (ch.isDigit()) ch else ' '
                }
            )
        }
    }

    fun handleHomeBack() {
        val state = _uiState.value
        when {
            state.showQuickSketch -> dismissQuickSketch()
            state.activeArchiveFile != null -> dismissArchiveExplorer()
            state.activePreviewFile != null -> closeFilePreview()
            state.activeCreaturePreview != null -> dismissCreaturePreview()
            state.isNumpadOpen -> closeNumpad()
            state.showAppDrawer -> dismissAppDrawer()
            state.showHomeLongPressMenu -> dismissHomeLongPressMenu()
            state.showWidgetPickerSheet -> dismissWidgetPicker()
            state.showWallpaperSheet -> dismissWallpaperSheet()
            state.showStorageMountSheet -> dismissStorageMountSheet()
            state.editingGestureTrigger != null -> dismissGestureEditor()
            state.pendingPermissionDialog != null -> dismissPermissionDialog()
            state.showCreateFolderDialog -> dismissCreateFolderDialog()
            state.renameDialogTarget != null -> dismissRenameDialog()
            state.fileActionMenuTarget != null -> _uiState.update { it.copy(fileActionMenuTarget = null) }
            state.moveDialogFile != null -> _uiState.update { it.copy(moveDialogFile = null) }
            state.deleteConfirmFile != null -> _uiState.update { it.copy(deleteConfirmFile = null) }
            state.isWidgetEditMode -> exitWidgetEditMode()
            state.folderStack.isNotEmpty() -> navigateFolderUp()
            state.inputText.isNotEmpty() -> clearInput()
            state.feedbackCard != null -> _uiState.update { it.copy(feedbackCard = null) }
            else -> Unit // Empty clean Home screen — consume Back with no action
        }
    }

    fun handleEscape() {
        val state = _uiState.value
        when (state.currentScreen) {
            ZarScreen.STUDIO -> closeStudio()
            ZarScreen.FIDGET -> closeFidget()
            ZarScreen.HOME -> handleHomeBack()
        }
    }

    /**
     * Called from MainActivity.onNewIntent when the user taps the Android Home button
     * while Zar is already running in singleTask mode. Cleanly unwinds Studio/overlays
     * back to Home and triggers keyboard focus if enabled.
     */
    fun onHomeButtonPressed() {
        val state = _uiState.value
        val hadOverlay = state.currentScreen != ZarScreen.HOME ||
            state.showAppDrawer ||
            state.isNumpadOpen ||
            state.showQuickSketch ||
            state.activePreviewFile != null ||
            state.activeArchiveFile != null ||
            state.activeCreaturePreview != null ||
            state.showHomeLongPressMenu ||
            state.showWidgetPickerSheet ||
            state.showWallpaperSheet ||
            state.showStorageMountSheet ||
            state.isWidgetEditMode ||
            state.inputText.isNotEmpty() ||
            state.feedbackCard != null

        if (hadOverlay) {
            previewLoadJob?.cancel()
            pdfPrefetchJob?.cancel()
            _uiState.update {
                it.copy(
                    currentScreen = ZarScreen.HOME,
                    showAppDrawer = false,
                    isNumpadOpen = false,
                    numpadDigits = "",
                    numpadMatches = emptyList(),
                    showQuickSketch = false,
                    activePreviewFile = null,
                    previewSiblings = emptyList(),
                    activeArchiveFile = null,
                    activeCreaturePreview = null,
                    showHomeLongPressMenu = false,
                    showWidgetPickerSheet = false,
                    showWallpaperSheet = false,
                    showStorageMountSheet = false,
                    editingGestureTrigger = null,
                    isWidgetEditMode = false,
                    editingWidgetId = null,
                    feedbackCard = null
                )
            }
            if (state.inputText.isNotEmpty()) {
                clearInput()
            }
        }
        if (_uiState.value.preferences.autoFocusKeyboard) {
            _events.tryEmit(ZarUiEvent.FocusCommandCapsule)
        }
    }

    fun callPhoneDirectly(phoneNumber: String) {
        val clean = phoneNumber.trim()
        if (clean.isBlank()) return
        _uiState.update { it.copy(lastDialedNumber = clean) }
        if (contactsBridge.hasCallPhonePermission()) {
            contactsBridge.callDirectly(clean)
        } else {
            pendingDirectCallPhone = clean
            _events.tryEmit(ZarUiEvent.RequestCallPhonePermission)
        }
    }

    fun onCallPhonePermissionResult(granted: Boolean) {
        val phone = pendingDirectCallPhone ?: return
        pendingDirectCallPhone = null
        if (granted) {
            contactsBridge.callDirectly(phone)
        } else {
            contactsBridge.dial(phone)
            showStatus("Doğrudan arama izni verilmedi — arama ekranı açıldı")
        }
    }

    fun executePinnedSlot(slotIndex: Int) {
        val pinned = _uiState.value.customCommands.filter { it.isPinned }
        val cmd = pinned.getOrNull(slotIndex) ?: return
        executeRawCommand(cmd.expansion, recordTriggerKey = "macro:${cmd.trigger}")
    }

    private fun recomputeSuggestions(raw: String, isTypingForward: Boolean = false) {
        suggestionJob?.cancel()
        if (raw.isBlank()) {
            activeFolderSubfolders = emptyList()
            activeFolderFiles = emptyList()
            _uiState.update {
                it.copy(
                    commandPlan = null,
                    prediction = com.example.grammar.ProactivePrediction("", null, emptyList(), emptyList()),
                    calcResult = null,
                    bangMatch = null,
                    smartContext = null,
                    universalMatches = emptyList(),
                    fileMatches = emptyList(),
                    folderStack = emptyList(),
                    folderMatches = emptyList(),
                    contactActionMatches = emptyList(),
                    osCreatureMatches = emptyList()
                )
            }
            return
        }

        val userRules = cachedUserGrammarRules
        val boosts = cachedUsageBoosts
        val filesSnapshot = indexedFiles
        val inFolder = _uiState.value.folderStack.isNotEmpty()
        val folderSubsSnapshot = activeFolderSubfolders
        val folderFilesSnapshot = activeFolderFiles
        val rootFoldersSnapshot = rootFoldersCache

        suggestionJob = viewModelScope.launch(Dispatchers.Default) {
            val plan = CommutativeGrammar.parsePlan(raw, userRules)
            val intent = plan.primary

            val prefsSnapshot = _uiState.value.preferences
            val bangEligible = intent.calcResult == null &&
                intent.pipeActions.isEmpty() &&
                (intent.domain == CommandDomain.UNIVERSAL || intent.domain == CommandDomain.WEB)
            val bangMatch = if (bangEligible) {
                BangEngine.resolve(raw, prefsSnapshot.customBangs, prefsSnapshot.bangsEnabled)
            } else null

            val smartContext = if (!intent.isCommandMode && bangMatch == null) {
                SmartInputEngine.analyze(
                    rawInput = raw,
                    contacts = contacts,
                    installedApps = installedApps,
                    hasCalcResult = intent.calcResult != null,
                    contactQuickActions = prefsSnapshot.enabledActionsFor(QuickActionTarget.CONTACT)
                )
            } else {
                null
            }

            val universal = when {
                !intent.isCommandMode -> buildUniversalMatches(raw.trim())
                intent.domain == CommandDomain.APPS -> buildAppCommandMatches(intent)
                intent.domain == CommandDomain.FLASHLIGHT -> buildHardwareMatchesForIds(listOf(HardwareToggleId.TORCH))
                intent.domain == CommandDomain.VOLUME -> buildHardwareMatchesForIds(
                    listOf(HardwareToggleId.RINGER_SILENT, HardwareToggleId.MEDIA_MUTE, HardwareToggleId.DND)
                )
                else -> emptyList()
            }

            val (folders, files) = if (intent.domain == CommandDomain.FILES) {
                val fuzzy = prefsSnapshot.fuzzySearchEnabled
                val hasFileOnlyFilter = intent.fileFilters.isNotEmpty() || intent.globPatterns.isNotEmpty()
                if (inFolder) {
                    val matchedSubs = if (hasFileOnlyFilter) emptyList()
                    else fileBridge.filterAndSortFolders(folderSubsSnapshot, intent, fuzzyEnabled = fuzzy)
                    val matchedFiles = fileBridge.filterAndSort(folderFilesSnapshot, intent, fuzzyEnabled = fuzzy)
                    matchedSubs to matchedFiles
                } else {
                    val matchedRoots = if (hasFileOnlyFilter) emptyList()
                    else fileBridge.filterAndSortFolders(rootFoldersSnapshot, intent, fuzzyEnabled = fuzzy)
                    val matchedFiles = fileBridge.filterAndSort(filesSnapshot, intent, fuzzyEnabled = fuzzy)
                    matchedRoots to matchedFiles
                }
            } else {
                emptyList<FolderEntry>() to emptyList()
            }

            val contactCandidates = if (
                intent.domain in setOf(CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM, CommandDomain.CALL, CommandDomain.EMAIL, CommandDomain.CONTACTS)
            ) {
                searchContacts(intent.contactQuery, intent.contactFilters, intent.sort)
            } else if (intent.pipeActions.any { it in setOf(PipeActionFacet.PIPE_SMS, PipeActionFacet.PIPE_WHATSAPP, PipeActionFacet.PIPE_TELEGRAM, PipeActionFacet.PIPE_EMAIL) }) {
                searchContacts(intent.pipeTargetQuery.orEmpty(), intent.contactFilters, intent.sort)
            } else {
                emptyList()
            }

            val osCreatures = when (intent.domain) {
                CommandDomain.INTENT -> OsCreatureExplorer.queryIntentCreatures(null, intent)
                CommandDomain.CONNECTIVITY -> OsCreatureExplorer.querySettingCreatures(null, intent)
                else -> emptyList()
            }

            val prediction = ProactiveSuggester.predict(
                rawInput = raw,
                plan = plan,
                topUniversalSuggestionLabel = universal.firstOrNull()?.displayTitle,
                topContactName = contactCandidates.firstOrNull()?.displayName,
                usageBoosts = boosts,
                userGrammarRules = userRules
            )

            _uiState.update { current ->
                if (current.inputText != raw) current
                else current.copy(
                    commandPlan = plan,
                    prediction = prediction,
                    calcResult = intent.calcResult,
                    bangMatch = bangMatch,
                    smartContext = smartContext,
                    universalMatches = universal,
                    fileMatches = files,
                    folderMatches = folders,
                    contactActionMatches = contactCandidates,
                    osCreatureMatches = osCreatures
                )
            }

            // Optional Instant Auto-Launch when typing forward yields a single unique app match (>= 3 chars)
            val prefs = _uiState.value.preferences
            val trimmed = raw.trim()
            if (prefs.autoLaunchSingleApp &&
                isTypingForward &&
                !intent.isCommandMode &&
                trimmed.length >= 3 &&
                bangMatch == null &&
                smartContext == null &&
                intent.calcResult == null &&
                universal.size == 1 &&
                universal.first() is UniversalMatch.AppMatch
            ) {
                val uniqueApp = (universal.first() as UniversalMatch.AppMatch).app
                val launchKey = "${uniqueApp.packageName}:$trimmed"
                withContext(Dispatchers.Main.immediate) {
                    if (lastAutoLaunchedKey != launchKey && _uiState.value.inputText == raw) {
                        lastAutoLaunchedKey = launchKey
                        launchApp(uniqueApp)
                    }
                }
            }
        }
    }

    private fun buildUniversalMatches(query: String): List<UniversalMatch> {
        val normQ = ZarTokenizer.normalize(query)
        val now = System.currentTimeMillis()
        val results = mutableListOf<UniversalMatch>()

        if (normQ.isBlank()) {
            // Zero-state: show top adaptive apps (frequent + newly installed)
            installedApps.forEach { app ->
                val stat = usageMap["app:${app.packageName}"]
                val adaptive = ZarRepository.computeAdaptiveScore(stat, app.firstInstallTime, now)
                val isNew = app.firstInstallTime > 0L && (now - app.firstInstallTime) < 7L * 86_400_000L
                val isFreq = (stat?.useCount ?: 0) >= 3
                results += UniversalMatch.AppMatch(app, adaptive, isStartsWith = false, isFrequent = isFreq, isNew = isNew)
            }
            return results.sortedByDescending { it.score }.take(12)
        }

        val fuzzyEnabled = _uiState.value.preferences.fuzzySearchEnabled

        val isPrefixKind = { kind: SmartSearchMatcher.MatchKind ->
            kind == SmartSearchMatcher.MatchKind.EXACT ||
                kind == SmartSearchMatcher.MatchKind.STARTS_WITH ||
                kind == SmartSearchMatcher.MatchKind.WORD_STARTS ||
                kind == SmartSearchMatcher.MatchKind.INITIALS
        }

        // Scenario 1: Exact, Prefix, Word-Prefix, Contains + Optional Fuzzy/Initials across Apps, Contacts, Macros, Shortcuts & Hardware Toggles
        // Weighted dynamically by New (install/recent) + Frequent usage stats!
        val macrosSnapshot = customCommandsCache
        val usageSnapshot = usageMap
        for (macro in macrosSnapshot) {
            val normTrigger = ZarTokenizer.normalize(macro.trigger)
            val normDesc = ZarTokenizer.normalize(macro.description)
            val triggerKind = SmartSearchMatcher.match(macro.trigger, normTrigger, normQ, fuzzyEnabled)
            val descContains = triggerKind == SmartSearchMatcher.MatchKind.NONE && normDesc.contains(normQ)
            if (triggerKind != SmartSearchMatcher.MatchKind.NONE || descContains) {
                val stat = usageSnapshot["macro:${macro.trigger}"]
                val adaptive = ZarRepository.computeAdaptiveScore(stat, macro.createdAt, now)
                val base = if (triggerKind != SmartSearchMatcher.MatchKind.NONE) triggerKind.baseScore + 8.0 else 42.0
                results += UniversalMatch.MacroMatch(
                    command = macro,
                    score = base + adaptive,
                    isStartsWith = isPrefixKind(triggerKind),
                    isFrequent = (stat?.useCount ?: 0) >= 2,
                    isNew = (now - macro.createdAt) < 3L * 86_400_000L
                )
            }
        }

        for (app in installedApps) {
            val kind = SmartSearchMatcher.match(app.label, app.normalizedLabel, normQ, fuzzyEnabled)
            if (kind != SmartSearchMatcher.MatchKind.NONE) {
                val stat = usageMap["app:${app.packageName}"]
                val adaptive = ZarRepository.computeAdaptiveScore(stat, app.firstInstallTime, now)
                val isNew = app.firstInstallTime > 0L && (now - app.firstInstallTime) < 7L * 86_400_000L
                val isStarts = kind in setOf(
                    SmartSearchMatcher.MatchKind.EXACT,
                    SmartSearchMatcher.MatchKind.STARTS_WITH,
                    SmartSearchMatcher.MatchKind.WORD_STARTS,
                    SmartSearchMatcher.MatchKind.INITIALS
                )
                results += UniversalMatch.AppMatch(
                    app = app,
                    score = kind.baseScore + adaptive,
                    isStartsWith = isStarts,
                    isFrequent = (stat?.useCount ?: 0) >= 3,
                    isNew = isNew
                )
            }
            // Match app shortcuts too
            for (sc in app.shortcuts) {
                val scNorm = ZarTokenizer.normalize("${app.label} ${sc.shortLabel}")
                if (scNorm.contains(normQ) && normQ.length >= 3) {
                    results += UniversalMatch.ShortcutMatch(
                        appLabel = app.label,
                        shortcut = sc,
                        score = 50.0,
                        isStartsWith = ZarTokenizer.normalize(sc.shortLabel).startsWith(normQ),
                        isFrequent = false,
                        isNew = false
                    )
                }
            }
        }

        for (contact in contacts) {
            val nameKind = SmartSearchMatcher.match(contact.displayName, contact.normalizedName, normQ, fuzzyEnabled)
            val phoneMatch = nameKind == SmartSearchMatcher.MatchKind.NONE &&
                contact.phones.any { it.number.filter { c -> c.isDigit() }.contains(normQ) }
            if (nameKind != SmartSearchMatcher.MatchKind.NONE || phoneMatch) {
                val stat = usageMap["contact:${contact.id}"]
                val adaptive = ZarRepository.computeAdaptiveScore(stat, 0L, now)
                val base = if (nameKind != SmartSearchMatcher.MatchKind.NONE) (nameKind.baseScore - 4.0).coerceAtLeast(30.0) else 38.0
                val isNew = stat != null && (now - stat.lastUsedAt) < 24L * 3_600_000L
                val isStarts = nameKind in setOf(
                    SmartSearchMatcher.MatchKind.EXACT,
                    SmartSearchMatcher.MatchKind.STARTS_WITH,
                    SmartSearchMatcher.MatchKind.WORD_STARTS,
                    SmartSearchMatcher.MatchKind.INITIALS
                )
                results += UniversalMatch.ContactMatch(
                    contact = contact,
                    score = base + adaptive,
                    isStartsWith = isStarts,
                    isFrequent = (stat?.useCount ?: 0) >= 2,
                    isNew = isNew
                )
            }
        }

        // Match live toggleable hardware actions (e.g. "fener", "wifi", "bt", "dnd", "sessiz", "döndür", "kilit")
        val hwCatalog = currentHardwareToggleCatalog()
        for (hw in hwCatalog) {
            if (normQ.length < 2) continue
            val normTitle = ZarTokenizer.normalize(hw.title)
            val titleKind = SmartSearchMatcher.match(hw.title, normTitle, normQ, fuzzyEnabled)
            val kwStarts = hw.keywords.split(' ').any { it.startsWith(normQ) }
            val kwContains = !kwStarts && hw.keywords.contains(normQ)
            if (titleKind != SmartSearchMatcher.MatchKind.NONE || kwStarts || kwContains) {
                val stat = usageMap["hw:${hw.id.name}"]
                val adaptive = ZarRepository.computeAdaptiveScore(stat, 0L, now)
                val base = when {
                    titleKind == SmartSearchMatcher.MatchKind.EXACT -> 215.0
                    titleKind == SmartSearchMatcher.MatchKind.STARTS_WITH || kwStarts -> 118.0
                    titleKind != SmartSearchMatcher.MatchKind.NONE -> titleKind.baseScore
                    else -> 52.0
                }
                val isStarts = titleKind in setOf(
                    SmartSearchMatcher.MatchKind.EXACT,
                    SmartSearchMatcher.MatchKind.STARTS_WITH,
                    SmartSearchMatcher.MatchKind.WORD_STARTS
                ) || kwStarts
                results += UniversalMatch.HardwareToggleMatch(
                    toggle = hw,
                    score = base + adaptive,
                    isStartsWith = isStarts,
                    isFrequent = (stat?.useCount ?: 0) >= 2,
                    isNew = false
                )
            }
        }

        // #2 Match persistent user Snippets (e.g. "iban", "adres") directly in Universal Search
        for (snip in _uiState.value.preferences.snippets) {
            val normTrig = ZarTokenizer.normalize(snip.trigger)
            val normTitle = ZarTokenizer.normalize(snip.title)
            val trigKind = SmartSearchMatcher.match(snip.trigger, normTrig, normQ, fuzzyEnabled)
            val titleKind = if (trigKind == SmartSearchMatcher.MatchKind.NONE) {
                SmartSearchMatcher.match(snip.title, normTitle, normQ, fuzzyEnabled)
            } else SmartSearchMatcher.MatchKind.NONE
            if (trigKind != SmartSearchMatcher.MatchKind.NONE || titleKind != SmartSearchMatcher.MatchKind.NONE) {
                val bestKind = if (trigKind != SmartSearchMatcher.MatchKind.NONE) trigKind else titleKind
                val stat = usageMap["snippet:${snip.trigger}"]
                val adaptive = ZarRepository.computeAdaptiveScore(stat, 0L, now)
                val base = if (bestKind == SmartSearchMatcher.MatchKind.EXACT) 235.0 else bestKind.baseScore + 14.0
                results += UniversalMatch.SnippetMatch(
                    snippet = snip,
                    score = base + adaptive,
                    isStartsWith = bestKind in setOf(
                        SmartSearchMatcher.MatchKind.EXACT,
                        SmartSearchMatcher.MatchKind.STARTS_WITH,
                        SmartSearchMatcher.MatchKind.WORD_STARTS
                    ),
                    isFrequent = (stat?.useCount ?: 0) >= 2,
                    isNew = false
                )
            }
        }

        return results.sortedByDescending { it.score }.take(24)
    }

    private fun currentHardwareToggleCatalog(): List<com.example.system.HardwareToggleItem> {
        val state = _uiState.value
        val hwStates = state.hardwareToggleStates.ifEmpty {
            hardwareBridge.readHardwareToggleStates(
                darkThemeOn = state.preferences.themeMode == ZarThemeMode.DARK,
                doubleTapLockEnabled = state.preferences.doubleTapToLock
            )
        }
        return hardwareBridge.buildHardwareToggleCatalog(
            states = hwStates,
            hasWriteSettings = permissionManager.isWriteSettingsGranted(),
            hasDndPolicy = permissionManager.isDndPolicyGranted(),
            hasLockAdmin = permissionManager.isLockScreenAdminActive()
        )
    }

    private fun buildHardwareMatchesForIds(ids: List<HardwareToggleId>): List<UniversalMatch> {
        val catalog = currentHardwareToggleCatalog().associateBy { it.id }
        return ids.mapIndexedNotNull { idx, id ->
            val item = catalog[id] ?: return@mapIndexedNotNull null
            UniversalMatch.HardwareToggleMatch(
                toggle = item,
                score = 200.0 - idx * 10.0,
                isStartsWith = true,
                isFrequent = true,
                isNew = false
            )
        }
    }

    private fun buildAppCommandMatches(intent: CommutativeIntent): List<UniversalMatch> {
        val normQ = ZarTokenizer.normalize(intent.freeText)
        val now = System.currentTimeMillis()
        val filtered = installedApps.filter { app ->
            val textOk = normQ.isBlank() || app.normalizedLabel.contains(normQ) || app.packageName.lowercase().contains(normQ)
            val scOk = intent.appFilter != AppFilterFacet.HAS_SHORTCUTS || app.shortcuts.isNotEmpty()
            textOk && scOk
        }
        val mapped = filtered.map { app ->
            val stat = usageMap["app:${app.packageName}"]
            val score = when (intent.appFilter) {
                AppFilterFacet.NEWEST -> app.firstInstallTime.toDouble()
                AppFilterFacet.FREQUENT -> (stat?.useCount ?: 0).toDouble() * 100.0 + ZarRepository.computeAdaptiveScore(stat, app.firstInstallTime, now)
                AppFilterFacet.HAS_SHORTCUTS -> app.shortcuts.size * 50.0 + ZarRepository.computeAdaptiveScore(stat, app.firstInstallTime, now)
                null -> ZarRepository.computeAdaptiveScore(stat, app.firstInstallTime, now)
            }
            UniversalMatch.AppMatch(
                app = app,
                score = score,
                isStartsWith = normQ.isNotBlank() && app.normalizedLabel.startsWith(normQ),
                isFrequent = (stat?.useCount ?: 0) >= 3,
                isNew = app.firstInstallTime > 0L && (now - app.firstInstallTime) < 7L * 86_400_000L
            )
        }
        return when (intent.sort) {
            SortFacet.AZ -> mapped.sortedBy { it.app.normalizedLabel }
            SortFacet.ZA -> mapped.sortedByDescending { it.app.normalizedLabel }
            SortFacet.NEWEST -> mapped.sortedByDescending { it.app.firstInstallTime }
            SortFacet.OLDEST -> mapped.sortedBy { it.app.firstInstallTime }
            else -> mapped.sortedByDescending { it.score }
        }.take(30)
    }

    private fun searchContacts(
        query: String,
        filters: Set<ContactFilterFacet> = emptySet(),
        sort: SortFacet? = null
    ): List<ContactEntry> {
        val normQ = ZarTokenizer.normalize(query.trim())
        val now = System.currentTimeMillis()
        val baseList = contacts.filter { c ->
            (ContactFilterFacet.STARRED !in filters || c.isStarred) &&
                (ContactFilterFacet.HAS_EMAIL !in filters || c.emails.isNotEmpty()) &&
                (ContactFilterFacet.HAS_PHONE !in filters || c.phones.isNotEmpty()) &&
                (ContactFilterFacet.MOBILE !in filters || c.phones.any { it.typeLabel == "Mobil" }) &&
                (ContactFilterFacet.HOME !in filters || c.phones.any { it.typeLabel == "Ev" }) &&
                (ContactFilterFacet.WORK !in filters || c.phones.any { it.typeLabel == "İş" })
        }
        val matched = if (normQ.isBlank()) {
            baseList.sortedByDescending { c ->
                (if (c.isStarred) 20.0 else 0.0) +
                    ZarRepository.computeAdaptiveScore(usageMap["contact:${c.id}"], 0L, now)
            }
        } else {
            baseList
                .mapNotNull { c ->
                    val starts = c.normalizedName.startsWith(normQ)
                    val wordStarts = !starts && c.normalizedName.split(' ').any { it.startsWith(normQ) }
                    val contains = !starts && !wordStarts && (
                        c.normalizedName.contains(normQ) ||
                            c.phones.any { it.number.filter { ch -> ch.isDigit() }.contains(normQ) } ||
                            c.emails.any { ZarTokenizer.normalize(it).contains(normQ) }
                        )
                    if (!starts && !wordStarts && !contains) return@mapNotNull null
                    val base = if (starts) 100.0 else if (wordStarts) 75.0 else 35.0
                    val adaptive = ZarRepository.computeAdaptiveScore(usageMap["contact:${c.id}"], 0L, now)
                    c to (base + adaptive + if (c.isStarred) 10.0 else 0.0)
                }
                .sortedByDescending { it.second }
                .map { it.first }
        }
        return when (sort) {
            SortFacet.AZ -> matched.sortedBy { it.normalizedName }
            SortFacet.ZA -> matched.sortedByDescending { it.normalizedName }
            else -> matched
        }.take(16)
    }

    fun executePrimary() {
        val raw = _uiState.value.inputText.trim()
        if (raw.isBlank()) return

        // Direct custom macro trigger match for non-dot shortcuts (dot rules expand cleanly via CommutativeGrammar)
        val exactMacro = customCommandsCache.firstOrNull {
            !UserGrammarEngine.isDotGrammarTrigger(it.trigger) &&
                ZarTokenizer.normalize(it.trigger) == ZarTokenizer.normalize(raw)
        }
        if (exactMacro != null) {
            executeRawCommand(exactMacro.expansion, recordTriggerKey = "macro:${exactMacro.trigger}")
            return
        }

        executeRawCommand(raw)
    }

    fun executeRawCommand(raw: String, recordTriggerKey: String? = null) {
        viewModelScope.launch {
            repository.addHistory(raw)
            recordTriggerKey?.let { repository.recordUsage(it) }

            val plan = CommutativeGrammar.parsePlan(raw, activeUserGrammarRules())
            plan.appliedUserRules.forEach { trig -> repository.recordUsage("macro:$trig") }
            val messages = mutableListOf<String>()

            for (stage in plan.stages) {
                val msg = executeSingleStage(stage)
                if (!msg.isNullOrBlank()) messages.add(msg)
            }

            if (messages.isNotEmpty() && plan.isMultiStep) {
                showStatus(messages.joinToString(" · "))
            }
            val telemetry = hardwareBridge.readTelemetryAsync(forceRefresh = false)
            _uiState.update { it.copy(telemetry = telemetry) }
        }
    }

    private suspend fun executeSingleStage(intent: CommutativeIntent): String? {
        // 1. Instant calculator (with optional pipe!)
        intent.calcResult?.let { calc ->
            val pipe = intent.pipeActions.firstOrNull()
            return when (pipe) {
                PipeActionFacet.TO_QR -> {
                    showQr("Hesap Sonucu", calc.formattedValue)
                    clearInputPreserveFeedback()
                    null
                }
                PipeActionFacet.PIPE_NOTE -> {
                    repository.addNote("${calc.expression} = ${calc.formattedValue}")
                    showStatus("Hesap sonucu nota kaydedildi: ${calc.formattedValue}")
                    clearInputPreserveFeedback()
                    "Not kaydedildi"
                }
                PipeActionFacet.PIPE_SMS -> {
                    val target = searchContacts(intent.pipeTargetQuery.orEmpty()).firstOrNull()
                    if (target?.primaryPhone != null) {
                        contactsBridge.sendSms(target.primaryPhone!!, calc.formattedValue)
                        repository.recordUsage("contact:${target.id}")
                        clearInput()
                        "Mesaj açıldı"
                    } else {
                        hardwareBridge.copyToClipboard("Hesap", calc.formattedValue)
                        showStatus("Kişi bulunamadı, sonuç kopyalandı: ${calc.formattedValue}")
                        clearInputPreserveFeedback()
                        null
                    }
                }
                PipeActionFacet.PIPE_WHATSAPP -> {
                    val target = searchContacts(intent.pipeTargetQuery.orEmpty()).firstOrNull()
                    if (target?.primaryPhone != null) {
                        contactsBridge.openWhatsApp(target.primaryPhone!!, calc.formattedValue)
                        repository.recordUsage("contact:${target.id}")
                        clearInput()
                        "WhatsApp açıldı"
                    } else null
                }
                else -> {
                    hardwareBridge.copyToClipboard("Hesap", calc.formattedValue)
                    showStatus("Panoya kopyalandı: ${calc.formattedValue}")
                    clearInputPreserveFeedback()
                    "Kopyalandı"
                }
            }
        }

        // 2. Quick search engine shortcut (works prefix-free `yt lo-fi` OR single-dot `.td zarif`)
        if (intent.pipeActions.isEmpty() &&
            (intent.domain == CommandDomain.UNIVERSAL || intent.domain == CommandDomain.WEB)
        ) {
            val bang = _uiState.value.bangMatch
                ?: BangEngine.resolve(
                    intent.raw,
                    _uiState.value.preferences.customBangs,
                    _uiState.value.preferences.bangsEnabled
                )
            if (bang != null) {
                launchBang(bang)
                return bang.entry.label
            }
        }

        // 2b. Universal mode -> smart context primary action, selected match, or web/url
        if (!intent.isCommandMode) {
            val smartPrimary = _uiState.value.smartContext?.primaryAction
                ?: SmartInputEngine.analyze(
                    rawInput = intent.raw,
                    contacts = contacts,
                    installedApps = installedApps,
                    hasCalcResult = false,
                    contactQuickActions = _uiState.value.preferences.enabledActionsFor(QuickActionTarget.CONTACT)
                )?.primaryAction
            if (smartPrimary != null) {
                executeSmartCommand(smartPrimary.command)
                return smartPrimary.label
            }
            val matches = _uiState.value.universalMatches
            val selected = matches.getOrNull(_uiState.value.selectedIndex) ?: matches.firstOrNull()
            if (selected != null) {
                launchUniversalMatch(selected)
                return selected.displayTitle
            }
            // Fallback: URL or Web search
            hardwareBridge.openWeb(null, intent.raw)
            clearInput()
            return "Web açıldı"
        }

        repository.recordUsage("cmd:${intent.domain.code}")

        return when (intent.domain) {
            CommandDomain.FLASHLIGHT -> {
                val res = when (intent.powerAction) {
                    PowerActionFacet.ON -> hardwareBridge.setTorch(true)
                    PowerActionFacet.OFF -> hardwareBridge.setTorch(false)
                    PowerActionFacet.TOGGLE, null -> hardwareBridge.toggleTorch()
                }
                res.fold(
                    onSuccess = { on ->
                        refreshHardwareToggleStates()
                        val msg = if (on) "El feneri açıldı" else "El feneri kapatıldı"
                        showStatus(msg)
                        clearInputPreserveFeedback()
                        msg
                    },
                    onFailure = { e ->
                        showStatus(e.localizedMessage ?: "El feneri açılamadı", isError = true)
                        null
                    }
                )
            }

            CommandDomain.VOLUME -> {
                if (intent.volumeAction == VolumeActionFacet.SILENT &&
                    intent.volumeChannel != VolumeChannelFacet.MEDIA &&
                    !permissionManager.isDndPolicyGranted()
                ) {
                    requestCapability(ZarCapability.DND_SILENT_POLICY)
                    return "Rahatsız Etme izni gerekli"
                }
                val res = hardwareBridge.setVolume(intent.volumeChannel, intent.volumeLevel, intent.volumeAction)
                res.fold(
                    onSuccess = { msg ->
                        refreshHardwareToggleStates()
                        showStatus(msg)
                        clearInputPreserveFeedback()
                        msg
                    },
                    onFailure = { e -> showStatus(e.localizedMessage ?: "Ses ayarlanamadı", isError = true); null }
                )
            }

            CommandDomain.MEDIA -> {
                val action = intent.mediaAction
                if (action != null) {
                    hardwareBridge.dispatchMedia(action)
                    showStatus("Medya: ${action.label}")
                    clearInputPreserveFeedback()
                    action.label
                } else {
                    showStatus("Medya: .oynat, .dur, .pp, .ileri, .geri, .durdur, .sar")
                    null
                }
            }

            CommandDomain.CAMERA -> {
                hardwareBridge.launchCamera(intent.cameraAction).fold(
                    onSuccess = { msg -> clearInput(); msg },
                    onFailure = { e -> showStatus(e.localizedMessage ?: "Kamera açılamadı", isError = true); null }
                )
            }

            CommandDomain.CONNECTIVITY -> {
                val target = intent.connectivityTarget
                val creatures = OsCreatureExplorer.querySettingCreatures(getApplication(), intent)
                val selected = creatures.getOrNull(_uiState.value.selectedIndex) ?: creatures.firstOrNull()
                if (PipeActionFacet.PREVIEW in intent.pipeActions && selected != null) {
                    openCreaturePreview(selected)
                    return "Önizleme"
                }
                if (target != null) {
                    hardwareBridge.openConnectivity(target)
                    clearInput()
                    target.label
                } else if (selected != null) {
                    executeRawCommand(selected.executeCommand)
                    selected.title
                } else {
                    showStatus("Hedef seçin: .wifi, .bildirimgecmisi, .bt, .ekran, .pil, .dnd, .dev...")
                    null
                }
            }

            CommandDomain.FILES -> executeFilesStage(intent)

            CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM, CommandDomain.CALL, CommandDomain.EMAIL -> {
                executeCommunicationStage(intent)
            }

            CommandDomain.CONTACTS -> executeContactsStage(intent)

            CommandDomain.APPS -> {
                val top = _uiState.value.universalMatches.getOrNull(_uiState.value.selectedIndex) as? UniversalMatch.AppMatch
                    ?: _uiState.value.universalMatches.firstOrNull() as? UniversalMatch.AppMatch
                if (top != null) {
                    when {
                        PipeActionFacet.PREVIEW in intent.pipeActions -> {
                            previewApp(top.app)
                        }
                        PipeActionFacet.INFO in intent.pipeActions -> {
                            appBridge.openAppInfo(top.app.packageName)
                            clearInput()
                        }
                        PipeActionFacet.DELETE in intent.pipeActions -> {
                            appBridge.uninstallApp(top.app.packageName)
                            clearInput()
                        }
                        PipeActionFacet.STORE in intent.pipeActions -> {
                            appBridge.openInPlayStore(top.app.packageName)
                            clearInput()
                        }
                        PipeActionFacet.SHARE in intent.pipeActions -> {
                            appBridge.shareAppLink(top.app)
                            clearInput()
                        }
                        else -> launchApp(top.app)
                    }
                    top.app.label
                } else {
                    showStatus("Eşleşen uygulama bulunamadı", isError = true)
                    null
                }
            }

            CommandDomain.TIME -> executeTimeStage(intent)

            CommandDomain.WEB -> {
                val q = intent.freeText
                if (q.isBlank()) {
                    showStatus("Aramak veya gitmek istediğiniz ifadeyi yazın")
                    null
                } else {
                    hardwareBridge.openWeb(intent.webKind, q)
                    clearInput()
                    q
                }
            }

            CommandDomain.INTENT -> {
                val creatures = OsCreatureExplorer.queryIntentCreatures(getApplication(), intent)
                val selected = creatures.getOrNull(_uiState.value.selectedIndex) ?: creatures.firstOrNull()
                if ((PipeActionFacet.PREVIEW in intent.pipeActions || (intent.intentAction == null && intent.freeText.isBlank())) && selected != null) {
                    openCreaturePreview(selected)
                    return "Intent Önizleme"
                }
                intentBridge.executeIntentCommand(
                    intent = intent,
                    installedApps = installedApps,
                    onFallbackNote = { text -> viewModelScope.launch { repository.addNote(text) } }
                ).fold(
                    onSuccess = { msg -> clearInput(); msg },
                    onFailure = { e -> showStatus(e.localizedMessage ?: "Intent çalıştırılamadı", isError = true); null }
                )
            }

            CommandDomain.NOTES -> executeNotesStage(intent)

            CommandDomain.CLIPBOARD -> executeClipboardStage(intent)

            CommandDomain.QR -> {
                val payload = intent.freeText.ifBlank { hardwareBridge.readClipboard().orEmpty() }
                if (payload.isBlank()) {
                    showStatus("QR için metin yazın veya panoda metin olsun")
                } else {
                    showQr("QR Kod", payload)
                    clearInputPreserveFeedback()
                }
                null
            }

            CommandDomain.SYSTEM -> executeSystemStage(intent)

            CommandDomain.UNIVERSAL -> null
        }
    }

    private suspend fun executeContactsStage(intent: CommutativeIntent): String? {
        if (PipeActionFacet.NEW_ITEM in intent.pipeActions) {
            val parts = intent.freeWords
            val email = parts.firstOrNull { it.contains('@') }.orEmpty()
            val phone = parts.firstOrNull { it.count { c -> c.isDigit() } >= 6 }.orEmpty()
            val name = parts.filterNot { it == email || it == phone }.joinToString(" ")
            contactsBridge.insertContact(name, phone, email)
            clearInput()
            return "Kişi ekle"
        }
        if (!contactsBridge.hasPermission()) {
            requestContactsPermission()
            return null
        }
        val matches = searchContacts(intent.contactQuery, intent.contactFilters, intent.sort)
        val target = matches.getOrNull(_uiState.value.selectedIndex) ?: matches.firstOrNull()
        if (target == null) {
            showStatus("Rehberde eşleşen kişi bulunamadı.")
            return null
        }
        repository.recordUsage("contact:${target.id}")
        return when {
            PipeActionFacet.PREVIEW in intent.pipeActions -> {
                previewContact(target)
                "Önizleme"
            }
            PipeActionFacet.EDIT in intent.pipeActions -> {
                contactsBridge.editContact(target)
                clearInput()
                "Düzenle"
            }
            PipeActionFacet.VIEW_CARD in intent.pipeActions -> {
                contactsBridge.viewContactCard(target)
                clearInput()
                "Kişi kartı"
            }
            PipeActionFacet.TO_QR in intent.pipeActions -> {
                showQr(target.displayName, target.toMeCardPayload())
                clearInputPreserveFeedback()
                "MECARD QR"
            }
            PipeActionFacet.COPY in intent.pipeActions -> {
                val phone = target.preferredPhone(intent.contactFilters) ?: target.primaryEmail ?: target.displayName
                hardwareBridge.copyToClipboard(target.displayName, phone)
                showStatus("${target.displayName} kopyalandı: $phone")
                clearInputPreserveFeedback()
                "Kopyalandı"
            }
            PipeActionFacet.SHARE in intent.pipeActions -> {
                hardwareBridge.shareText(target.toShareSummary(), target.displayName)
                clearInput()
                "Paylaşıldı"
            }
            else -> {
                contactsBridge.viewContactCard(target)
                clearInput()
                target.displayName
            }
        }
    }

    private suspend fun executeFilesStage(intent: CommutativeIntent): String? {
        if (PipeActionFacet.STOP_WIFI in intent.pipeActions) {
            wifiServer.stop()
            showStatus("Yerel Wi-Fi dosya yayını durduruldu.")
            return "Yayın durduruldu"
        }
        if (PipeActionFacet.MOUNT_FOLDER in intent.pipeActions) {
            _events.tryEmit(ZarUiEvent.LaunchMountFolderPicker)
            return "Klasör seçici"
        }
        if (PipeActionFacet.PICK_FILE in intent.pipeActions) {
            _events.tryEmit(ZarUiEvent.LaunchFilePicker)
            return "Dosya seçici"
        }
        if (PipeActionFacet.PICK_PHOTO in intent.pipeActions) {
            _events.tryEmit(ZarUiEvent.LaunchPhotoPicker)
            return "Fotoğraf seçici"
        }
        if (PipeActionFacet.REFRESH in intent.pipeActions) {
            reindexFiles(_uiState.value.mountedFolders)
            showStatus("Bağlı klasörler yeniden taranıyor...")
            return "Yenile"
        }
        if (FileFilterFacet.DUPLICATES in intent.fileFilters) {
            scanDuplicateFiles()
            clearInputPreserveFeedback()
            return "Yinelenenler taranıyor"
        }

        val activeFilesPool = if (_uiState.value.folderStack.isNotEmpty()) activeFolderFiles else indexedFiles
        val matches = fileBridge.filterAndSort(
            activeFilesPool,
            intent,
            fuzzyEnabled = _uiState.value.preferences.fuzzySearchEnabled
        )
        if (PipeActionFacet.ZIP_CREATE in intent.pipeActions) {
            if (matches.isEmpty()) {
                val curFolder = _uiState.value.folderStack.lastOrNull()
                if (curFolder != null) {
                    zipAndShareFolder(curFolder)
                    return "ZIP oluşturuluyor"
                }
                showStatus("ZIP oluşturmak için eşleşen dosya bulunamadı.", isError = true)
                return null
            }
            val archiveTitle = intent.quotedPayloads.firstOrNull()
                ?: _uiState.value.folderStack.lastOrNull()?.name
                ?: "zar_dosyalar_${matches.size}"
            zipAndShareFiles(matches, archiveTitle)
            return "ZIP oluşturuluyor"
        }
        val wantsServe = PipeActionFacet.SERVE_WIFI in intent.pipeActions ||
            PipeActionFacet.SERVE_HTTP in intent.pipeActions ||
            PipeActionFacet.SERVE_HTTPS in intent.pipeActions ||
            PipeActionFacet.SERVE_PIN in intent.pipeActions

        if (wantsServe) {
            if (matches.isEmpty()) {
                _uiState.update {
                    it.copy(
                        feedbackCard = InlineFeedbackCard.StatusBanner(
                            message = if (indexedFiles.isEmpty()) "Wi-Fi yayını için önce bir klasör bağlayın." else "Filtreye uyan dosya bulunamadı.",
                            isError = true,
                            actionLabel = if (indexedFiles.isEmpty()) "Klasör Bağla" else null,
                            actionCommand = if (indexedFiles.isEmpty()) ".d.bağla" else null
                        )
                    )
                }
                return null
            }
            val title = intent.toBadges().joinToString(" · ") { it.label }.ifBlank { "Paylaşılan Dosyalar" }
            val prefs = _uiState.value.preferences
            val useHttps = when {
                PipeActionFacet.SERVE_HTTP in intent.pipeActions -> false
                PipeActionFacet.SERVE_HTTPS in intent.pipeActions -> true
                else -> prefs.wifiPreferHttps
            }
            val requirePin = PipeActionFacet.SERVE_PIN in intent.pipeActions || prefs.wifiRequirePin
            wifiServer.start(
                title = title,
                files = matches,
                useHttps = useHttps,
                requirePin = requirePin
            )
            return "Wi-Fi yayını başlatıldı"
        }

        val selected = matches.getOrNull(_uiState.value.selectedIndex) ?: matches.firstOrNull()

        if (PipeActionFacet.SHARE in intent.pipeActions && matches.isNotEmpty()) {
            if (matches.size > 1 && intent.fileFilters.isNotEmpty()) {
                fileBridge.shareMultipleFiles(matches)
                showStatus("${matches.size.coerceAtMost(20)} dosya paylaşılıyor")
            } else {
                fileBridge.shareFile(selected ?: matches.first())
            }
            return "Paylaşım açıldı"
        }

        if (selected != null) {
            return when {
                PipeActionFacet.OPEN_EXTERNAL in intent.pipeActions -> {
                    fileBridge.openExternal(selected)
                    selected.name
                }
                PipeActionFacet.MOVE in intent.pipeActions -> {
                    requestMoveFile(selected)
                    selected.name
                }
                PipeActionFacet.DELETE in intent.pipeActions -> {
                    requestDeleteFile(selected)
                    selected.name
                }
                PipeActionFacet.INFO in intent.pipeActions -> {
                    val info = fileBridge.computeFileInfoSummary(selected)
                    showStatus(info)
                    "Bilgi"
                }
                PipeActionFacet.COPY in intent.pipeActions -> {
                    hardwareBridge.copyToClipboard(selected.name, "${selected.name} (${selected.formattedSize})")
                    showStatus("Dosya bilgisi panoya kopyalandı: ${selected.name}")
                    "Kopyalandı"
                }
                PipeActionFacet.RENAME in intent.pipeActions -> {
                    val newName = intent.quotedPayloads.firstOrNull()
                    if (newName.isNullOrBlank()) {
                        showStatus("Yeni adı tırnak içinde yazın: .d.yeniden 'yeni_ad.pdf'")
                        null
                    } else {
                        fileBridge.renameFile(selected, newName).fold(
                            onSuccess = {
                                reindexFiles(_uiState.value.mountedFolders)
                                showStatus("'${selected.name}' → '$newName' olarak adlandırıldı")
                                newName
                            },
                            onFailure = { e -> showStatus("Yeniden adlandırılamadı: ${e.localizedMessage}", isError = true); null }
                        )
                    }
                }
                else -> {
                    openFilePreview(selected)
                    selected.name
                }
            }
        }

        val matchedFolders = _uiState.value.folderMatches
        if (matchedFolders.isNotEmpty() && intent.pipeActions.isEmpty()) {
            val targetFolder = matchedFolders.getOrNull(_uiState.value.selectedIndex) ?: matchedFolders.first()
            enterFolder(targetFolder)
            return targetFolder.name
        }

        if (indexedFiles.isEmpty() && _uiState.value.folderStack.isEmpty()) {
            _uiState.update {
                it.copy(
                    feedbackCard = InlineFeedbackCard.StatusBanner(
                        message = "Henüz bağlı klasör yok. Dosyaları aramak, önizlemek ve Wi-Fi'a açmak için klasör bağlayın.",
                        actionLabel = "Klasör Bağla",
                        actionCommand = ".d.bağla"
                    )
                )
            }
        } else {
            showStatus("Bu filtrelere uyan dosya bulunamadı.")
        }
        return null
    }

    private suspend fun executeCommunicationStage(intent: CommutativeIntent): String? {
        val query = intent.contactQuery
        val body = intent.messageBody
        val matches = searchContacts(query, intent.contactFilters)
        val directDigits = query.filter { it.isDigit() || it == '+' }

        val targetContact = matches.getOrNull(_uiState.value.selectedIndex) ?: matches.firstOrNull()
        val phone = targetContact?.preferredPhone(intent.contactFilters) ?: directDigits.takeIf { it.length >= 4 }

        // Support piping contact action to copy/QR/share directly e.g. `.a Ahmet .kopyala` or `.a Ahmet .qr`
        if (targetContact != null && PipeActionFacet.COPY in intent.pipeActions) {
            val copyVal = if (intent.domain == CommandDomain.EMAIL) targetContact.primaryEmail ?: "" else phone.orEmpty()
            if (copyVal.isNotBlank()) {
                hardwareBridge.copyToClipboard(targetContact.displayName, copyVal)
                showStatus("${targetContact.displayName} kopyalandı: $copyVal")
                clearInputPreserveFeedback()
                return "Kopyalandı"
            }
        }
        if (targetContact != null && PipeActionFacet.TO_QR in intent.pipeActions) {
            showQr(targetContact.displayName, targetContact.toMeCardPayload())
            clearInputPreserveFeedback()
            return "QR"
        }

        if (intent.domain == CommandDomain.EMAIL) {
            val email = targetContact?.primaryEmail ?: query.takeIf { it.contains('@') }
            if (email != null) {
                val subj = intent.quotedPayloads.getOrNull(0) ?: body
                val mailBody = intent.quotedPayloads.getOrNull(1).orEmpty()
                contactsBridge.sendEmail(email, subj, mailBody)
                targetContact?.let { repository.recordUsage("contact:${it.id}") }
                clearInput()
                return "E-posta"
            }
            showStatus("E-posta adresi bulunamadı.", isError = true)
            return null
        }

        if (intent.domain == CommandDomain.TELEGRAM && query.startsWith("@")) {
            contactsBridge.openTelegram(query, body)
            clearInput()
            return query
        }

        if (phone == null) {
            if (intent.domain == CommandDomain.SMS && query.isBlank() && body.isBlank()) {
                hardwareBridge.openDefaultSmsApp()
                clearInput()
                return "SMS"
            }
            if (!contactsBridge.hasPermission()) {
                requestContactsPermission()
            } else {
                showStatus("Eşleşen kişi veya numara bulunamadı.", isError = true)
            }
            return null
        }

        targetContact?.let { repository.recordUsage("contact:${it.id}") }
        when (intent.domain) {
            CommandDomain.SMS -> contactsBridge.sendSms(phone, body)
            CommandDomain.WHATSAPP -> contactsBridge.openWhatsApp(phone, body)
            CommandDomain.TELEGRAM -> contactsBridge.openTelegram(phone, body)
            CommandDomain.CALL -> callPhoneDirectly(phone)
            else -> Unit
        }
        clearInput()
        return targetContact?.displayName ?: phone
    }

    private fun executeTimeStage(intent: CommutativeIntent): String? {
        val text = intent.freeText
        val nums = Regex("""\d+""").findAll(text).mapNotNull { it.value.toIntOrNull() }.toList()
        val label = text.replace(Regex("""\d+[:.]?\d*"""), "")
            .replace(Regex("""\b(dk|dakika|sn|saniye|saat|min|sec|h|yarın|yarin|bugün|bugun)\b""", RegexOption.IGNORE_CASE), "")
            .trim()

        val result = when (intent.timeKind) {
            TimeKindFacet.SHOW_ALARMS -> {
                hardwareBridge.showAlarms()
                "Alarmlar"
            }
            TimeKindFacet.SHOW_TIMERS -> {
                hardwareBridge.showTimers()
                "Sayaçlar"
            }
            TimeKindFacet.CALENDAR_OPEN -> {
                hardwareBridge.openCalendarAgenda()
                "Takvim"
            }
            TimeKindFacet.TIMER -> {
                val baseVal = nums.firstOrNull() ?: 5
                val norm = ZarTokenizer.normalize(text)
                val seconds = when {
                    norm.contains("sn") || norm.contains("saniye") || norm.contains("sec") -> baseVal
                    norm.contains("saat") -> baseVal * 3600
                    else -> baseVal * 60
                }
                hardwareBridge.setTimer(seconds, label)
                "Sayaç"
            }
            TimeKindFacet.CALENDAR -> {
                val tomorrow = ZarTokenizer.normalize(text).contains("yarin")
                val hour = nums.getOrNull(0)
                val minute = nums.getOrNull(1)
                hardwareBridge.createCalendarEvent(label.ifBlank { text }, tomorrow, hour, minute)
                "Takvim"
            }
            TimeKindFacet.ALARM, null -> {
                val hour = nums.getOrNull(0) ?: 8
                val minute = nums.getOrNull(1) ?: 0
                hardwareBridge.setAlarm(hour, minute, label)
                "Alarm"
            }
        }
        clearInput()
        return result
    }

    private suspend fun executeNotesStage(intent: CommutativeIntent): String? {
        val notes = repository.getNotesOnce()
        val latest = notes.firstOrNull()
        val pipe = intent.pipeActions.firstOrNull()

        if (pipe == PipeActionFacet.COPY && latest != null) {
            hardwareBridge.copyToClipboard("Not", latest.content)
            showStatus("Son not panoya kopyalandı")
            clearInputPreserveFeedback()
            return "Kopyalandı"
        }
        if (pipe == PipeActionFacet.TO_QR && latest != null) {
            showQr("Son Not", latest.content)
            clearInputPreserveFeedback()
            return null
        }
        if (pipe == PipeActionFacet.SHARE && latest != null) {
            hardwareBridge.shareText(latest.content, "Not")
            clearInput()
            return "Paylaşıldı"
        }
        if (pipe == PipeActionFacet.PIPE_SMS && latest != null) {
            val target = searchContacts(intent.pipeTargetQuery.orEmpty()).firstOrNull()
            if (target?.primaryPhone != null) {
                contactsBridge.sendSms(target.primaryPhone!!, latest.content)
                clearInput()
                return "Aktarıldı"
            }
        }
        if (pipe == PipeActionFacet.PIPE_WHATSAPP && latest != null) {
            val target = searchContacts(intent.pipeTargetQuery.orEmpty()).firstOrNull()
            if (target?.primaryPhone != null) {
                contactsBridge.openWhatsApp(target.primaryPhone!!, latest.content)
                clearInput()
                return "Aktarıldı"
            }
        }

        if (PipeActionFacet.LIST in intent.pipeActions || intent.sort != null || intent.freeText.isBlank()) {
            val normQ = ZarTokenizer.normalize(intent.freeText)
            val filteredNotes = if (normQ.isBlank()) notes else notes.filter { ZarTokenizer.normalize(it.content).contains(normQ) }
            val sortedNotes = when (intent.sort) {
                SortFacet.AZ -> filteredNotes.sortedBy { ZarTokenizer.normalize(it.content) }
                SortFacet.ZA -> filteredNotes.sortedByDescending { ZarTokenizer.normalize(it.content) }
                SortFacet.OLDEST -> filteredNotes.sortedBy { it.createdAt }
                else -> filteredNotes.sortedByDescending { it.createdAt }
            }
            _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.NotesCard(sortedNotes)) }
            clearInputPreserveFeedback()
            return null
        }

        repository.addNote(intent.freeText)
        val updated = repository.getNotesOnce()
        _uiState.update {
            it.copy(
                inputText = "",
                feedbackCard = InlineFeedbackCard.NotesCard(updated)
            )
        }
        recomputeSuggestions("")
        return "Not kaydedildi"
    }

    private suspend fun executeClipboardStage(intent: CommutativeIntent): String? {
        val clip = hardwareBridge.readClipboard()?.trim().orEmpty()
        if (clip.isNotBlank() && _uiState.value.preferences.clipboardHistoryEnabled) {
            repository.preferencesStore.recordClipboardText(clip)
        }
        val firstPipe = intent.pipeActions.firstOrNull()
        if (firstPipe == PipeActionFacet.SNIPPETS) {
            _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.ClipboardVaultCard(initialTab = 1)) }
            clearInputPreserveFeedback()
            return "Şablonlar"
        }
        if (firstPipe != null && clip.isBlank()) {
            showStatus("Pano şu an boş.")
            clearInputPreserveFeedback()
            return null
        }
        return when (firstPipe) {
            PipeActionFacet.TO_QR -> { showQr("Pano QR", clip); clearInputPreserveFeedback(); null }
            PipeActionFacet.PIPE_NOTE -> {
                repository.addNote(clip)
                showStatus("Pano içeriği nota kaydedildi")
                clearInputPreserveFeedback()
                "Nota kaydedildi"
            }
            PipeActionFacet.PIPE_TRANSLATE -> {
                hardwareBridge.openWeb(com.example.grammar.WebKindFacet.TRANSLATE, clip)
                clearInput()
                "Çeviri"
            }
            PipeActionFacet.SHARE -> {
                hardwareBridge.shareText(clip)
                clearInput()
                "Paylaşıldı"
            }
            PipeActionFacet.PIPE_SMS -> {
                val target = searchContacts(intent.pipeTargetQuery.orEmpty()).firstOrNull()
                if (target?.primaryPhone != null) {
                    contactsBridge.sendSms(target.primaryPhone!!, clip)
                    clearInput()
                }
                null
            }
            PipeActionFacet.PIPE_WHATSAPP -> {
                val target = searchContacts(intent.pipeTargetQuery.orEmpty()).firstOrNull()
                if (target?.primaryPhone != null) {
                    contactsBridge.openWhatsApp(target.primaryPhone!!, clip)
                    clearInput()
                }
                null
            }
            else -> {
                if (_uiState.value.preferences.clipboardHistoryEnabled || _uiState.value.preferences.snippets.isNotEmpty()) {
                    _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.ClipboardVaultCard(initialTab = 0)) }
                } else if (clip.isNotBlank()) {
                    _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.ClipboardCard(clip)) }
                } else {
                    showStatus("Pano şu an boş.")
                }
                clearInputPreserveFeedback()
                null
            }
        }
    }

    private suspend fun executeSystemStage(intent: CommutativeIntent): String? {
        intent.themeAction?.let { theme ->
            val mode = when (theme) {
                ThemeActionFacet.LIGHT -> ZarThemeMode.LIGHT
                ThemeActionFacet.DARK -> ZarThemeMode.DARK
                ThemeActionFacet.SYSTEM -> ZarThemeMode.SYSTEM
            }
            repository.preferencesStore.setThemeMode(mode)
            showStatus("Tema değiştirildi: ${theme.label}")
            clearInputPreserveFeedback()
            return theme.label
        }

        val action = intent.pipeActions.firstOrNull()
        return when (action) {
            PipeActionFacet.STATUS, null -> {
                val t = hardwareBridge.readTelemetryAsync(forceRefresh = true)
                when {
                    PipeActionFacet.COPY in intent.pipeActions -> {
                        hardwareBridge.copyToClipboard("Cihaz Durumu", t.toSummaryText())
                        showStatus("Cihaz raporu panoya kopyalandı")
                        clearInputPreserveFeedback()
                    }
                    PipeActionFacet.SHARE in intent.pipeActions -> {
                        hardwareBridge.shareText(t.toSummaryText(), "Cihaz Durumu")
                        clearInput()
                    }
                    PipeActionFacet.TO_QR in intent.pipeActions -> {
                        showQr("Cihaz Durumu", t.toSummaryText())
                        clearInputPreserveFeedback()
                    }
                    else -> {
                        _uiState.update { it.copy(telemetry = t, feedbackCard = InlineFeedbackCard.TelemetryCard(t)) }
                        clearInputPreserveFeedback()
                    }
                }
                "Durum"
            }
            PipeActionFacet.REFRESH -> {
                refreshSystemData()
                reindexFiles(_uiState.value.mountedFolders)
                showStatus("Uygulamalar, rehber ve dosyalar yenilendi.")
                clearInputPreserveFeedback()
                "Yenilendi"
            }
            PipeActionFacet.HISTORY -> {
                _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.HistoryCard(it.recentHistory)) }
                clearInputPreserveFeedback()
                "Geçmiş"
            }
            PipeActionFacet.EXPORT_JSON -> {
                _events.tryEmit(ZarUiEvent.LaunchExportJsonPicker)
                clearInput()
                "Dışa aktar"
            }
            PipeActionFacet.IMPORT_JSON -> {
                _events.tryEmit(ZarUiEvent.LaunchImportJsonPicker)
                clearInput()
                "İçe aktar"
            }
            PipeActionFacet.DEFAULT_LAUNCHER -> {
                requestCapability(ZarCapability.DEFAULT_LAUNCHER)
                clearInput()
                "Başlatıcı ayarları"
            }
            PipeActionFacet.PERMISSIONS -> {
                refreshPermissions()
                _uiState.update {
                    it.copy(feedbackCard = InlineFeedbackCard.PermissionsCard(it.permissionAudit))
                }
                clearInputPreserveFeedback()
                "İzinler"
            }
            PipeActionFacet.LOCK_SCREEN -> {
                clearInput()
                lockScreenNow()
                "Ekran kilidi"
            }
            PipeActionFacet.NOTIFICATION_SHADE -> {
                clearInput()
                expandNotificationShade()
                "Bildirim paneli"
            }
            PipeActionFacet.QUICK_SETTINGS -> {
                clearInput()
                expandQuickSettings()
                "Hızlı ayarlar"
            }
            PipeActionFacet.WIDGETS -> {
                clearInput()
                openWidgetPicker()
                "Widget seçici"
            }
            PipeActionFacet.WALLPAPER -> {
                clearInput()
                openWallpaperSheet()
                "Duvar kağıdı"
            }
            PipeActionFacet.GESTURES -> {
                clearInput()
                openStudio()
                "Hareket ayarları"
            }
            PipeActionFacet.NETWORK_INFO -> {
                openNetworkDiagnostics()
                clearInputPreserveFeedback()
                "Ağ Röntgeni"
            }
            PipeActionFacet.PING -> {
                val host = intent.freeWords.joinToString(" ").trim().ifBlank { "1.1.1.1" }
                runPing(host)
                clearInputPreserveFeedback()
                "Ping $host"
            }
            PipeActionFacet.APK_EXPORT -> {
                val query = intent.freeWords.joinToString(" ").trim()
                exportApkByQuery(query)
                clearInputPreserveFeedback()
                "APK Yedekle"
            }
            PipeActionFacet.WORKSPACES -> {
                val requested = ZarTokenizer.normalize(intent.freeWords.joinToString(" ").trim())
                if (requested.isNotBlank()) {
                    val spaces = _uiState.value.preferences.workspaces
                    val matched = spaces.firstOrNull { sp ->
                        ZarTokenizer.normalize(sp.id) == requested ||
                            ZarTokenizer.normalize(sp.name).startsWith(requested)
                    }
                    if (matched != null) {
                        switchWorkspace(matched.id)
                        clearInputPreserveFeedback()
                        return matched.name
                    }
                }
                _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.WorkspaceSwitcherCard) }
                clearInputPreserveFeedback()
                "Çalışma Alanları"
            }
            PipeActionFacet.QUICK_SKETCH -> {
                clearInput()
                openQuickSketch()
                "Karalama Tahtası"
            }
            PipeActionFacet.FIDGET -> {
                clearInput()
                openFidget()
                "ZAR M-01 Fidget"
            }
            PipeActionFacet.SNIPPETS -> {
                _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.ClipboardVaultCard(initialTab = 1)) }
                clearInputPreserveFeedback()
                "Şablonlar"
            }
            PipeActionFacet.GRAMMAR_RULE -> executeGrammarRuleCli(intent.raw)
            PipeActionFacet.HELP -> {
                _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.HelpCard) }
                clearInputPreserveFeedback()
                null
            }
            PipeActionFacet.SHORTCUT_ADD, PipeActionFacet.LIST -> {
                clearInput()
                openStudio()
                null
            }
            else -> {
                val t = hardwareBridge.readTelemetryAsync(forceRefresh = true)
                _uiState.update { it.copy(telemetry = t, feedbackCard = InlineFeedbackCard.TelemetryCard(t)) }
                clearInputPreserveFeedback()
                null
            }
        }
    }

    private suspend fun executeGrammarRuleCli(raw: String): String? {
        return when (val action = UserGrammarEngine.parseRuleCliCommand(raw)) {
            RuleCliAction.ListRules -> {
                val dotRules = customCommandsCache.filter { UserGrammarEngine.isDotGrammarTrigger(it.trigger) }
                _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.GrammarRulesCard(dotRules)) }
                "Gramer Kuralları"
            }

            is RuleCliAction.DeleteRule -> {
                val targetNorm = ZarTokenizer.normalize(action.trigger)
                val existing = customCommandsCache.firstOrNull { ZarTokenizer.normalize(it.trigger) == targetNorm }
                if (existing != null) {
                    repository.deleteCustomCommand(existing.trigger)
                    showStatus("'${existing.trigger}' gramer kuralı silindi.")
                    "Kural silindi"
                } else {
                    showStatus("'${action.trigger}' adında kayıtlı gramer kuralı bulunamadı.", isError = true)
                    null
                }
            }

            is RuleCliAction.CreateRule -> {
                val cleanTrigger = action.trigger.trim().lowercase(Locale.getDefault())
                val cleanExp = action.expansion.trim()
                val validation = UserGrammarEngine.validate(cleanTrigger, cleanExp, activeUserGrammarRules())
                if (!validation.isValid) {
                    showStatus(validation.errorSummary ?: "Kural tutarlılık denetiminden geçemedi.", isError = true)
                    null
                } else {
                    repository.saveCustomCommand(
                        CustomCommandEntity(
                            trigger = cleanTrigger,
                            expansion = cleanExp,
                            description = action.description.ifBlank { "${validation.kind.label} · ${validation.inferredDomain.label}" },
                            isPinned = false,
                            pinOrder = 0
                        )
                    )
                    showStatus("'$cleanTrigger' kuralı eklendi (${validation.kind.label}) → $cleanExp")
                    clearInputPreserveFeedback()
                    "Kural eklendi"
                }
            }

            is RuleCliAction.InvalidUsage -> {
                showStatus(action.hint, isError = true)
                null
            }
        }
    }

    private fun clearInputPreserveFeedback() {
        _uiState.update { it.copy(inputText = "", selectedIndex = 0) }
        recomputeSuggestions("")
    }

    // --- Direct Interactive Actions from UI ---

    fun executeSmartAction(action: SmartSuggestedAction) {
        viewModelScope.launch {
            val raw = _uiState.value.inputText.trim()
            if (raw.isNotBlank()) repository.addHistory(raw)
            executeSmartCommand(action.command)
        }
    }

    private suspend fun executeSmartCommand(command: SmartActionCommand) {
        when (command) {
            is SmartActionCommand.Dial -> {
                callPhoneDirectly(command.phone)
                clearInput()
            }
            is SmartActionCommand.SendSms -> {
                contactsBridge.sendSms(command.phone, command.body)
                clearInput()
            }
            is SmartActionCommand.OpenWhatsApp -> {
                contactsBridge.openWhatsApp(command.phone, command.body)
                clearInput()
            }
            is SmartActionCommand.OpenTelegram -> {
                contactsBridge.openTelegram(command.target, command.body)
                clearInput()
            }
            is SmartActionCommand.CustomContactAction -> {
                executePhoneCustomAction(
                    rawPhone = command.rawPhone,
                    name = command.name,
                    email = command.email,
                    action = command.action,
                    message = command.message
                )
            }
            is SmartActionCommand.InsertContact -> {
                contactsBridge.insertContact(command.name, command.phone, command.email)
                clearInput()
            }
            is SmartActionCommand.ViewContact -> {
                repository.recordUsage("contact:${command.contact.id}")
                contactsBridge.viewContactCard(command.contact)
                clearInput()
            }
            is SmartActionCommand.SendEmail -> {
                contactsBridge.sendEmail(command.address, command.subject)
                clearInput()
            }
            is SmartActionCommand.OpenUrl -> {
                val ok = runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(command.url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    getApplication<Application>().startActivity(intent)
                    true
                }.getOrDefault(false)
                if (ok) {
                    clearInput()
                } else {
                    showStatus("Bağlantıyı açacak uygulama bulunamadı", isError = true)
                }
            }
            is SmartActionCommand.OpenWebSearch -> {
                hardwareBridge.openWeb(command.kind, command.query)
                clearInput()
            }
            is SmartActionCommand.SetAlarm -> {
                hardwareBridge.setAlarm(command.hour, command.minute, command.label)
                clearInput()
            }
            is SmartActionCommand.SetTimer -> {
                hardwareBridge.setTimer(command.seconds, command.label)
                clearInput()
            }
            is SmartActionCommand.CreateCalendarEvent -> {
                hardwareBridge.createCalendarEvent(command.title, command.tomorrow, command.hour, command.minute)
                clearInput()
            }
            is SmartActionCommand.LaunchPackage -> {
                val app = installedApps.firstOrNull { it.packageName == command.packageName }
                if (app != null) {
                    launchApp(app)
                } else {
                    appBridge.openInPlayStore(command.packageName)
                    clearInput()
                }
            }
            is SmartActionCommand.OpenAppInfo -> {
                appBridge.openAppInfo(command.packageName)
                clearInput()
            }
            is SmartActionCommand.OpenPlayStore -> {
                if (command.isExactPackage) {
                    appBridge.openInPlayStore(command.packageNameOrQuery)
                } else {
                    hardwareBridge.openWeb(WebKindFacet.PLAY_STORE, command.packageNameOrQuery)
                }
                clearInput()
            }
            is SmartActionCommand.CopyText -> {
                copyText(command.text, command.toastMessage)
                clearInputPreserveFeedback()
            }
            is SmartActionCommand.ShareText -> {
                hardwareBridge.shareText(command.text, command.title)
                clearInput()
            }
            is SmartActionCommand.ShowQr -> {
                showQr(command.title, command.content)
                clearInputPreserveFeedback()
            }
            is SmartActionCommand.SaveNote -> {
                repository.addNote(command.content)
                showStatus("Nota kaydedildi: ${command.content}")
                clearInputPreserveFeedback()
            }
        }
    }

    fun launchUniversalMatch(match: UniversalMatch) {
        viewModelScope.launch {
            when (match) {
                is UniversalMatch.AppMatch -> launchApp(match.app)
                is UniversalMatch.ContactMatch -> {
                    repository.recordUsage("contact:${match.contact.id}")
                    val lockedActionId = _uiState.value.preferences.contactDefaultChannels[match.contact.id]
                    val lockedAction = lockedActionId?.let { id ->
                        _uiState.value.preferences.enabledActionsFor(QuickActionTarget.CONTACT)
                            .firstOrNull { it.id == id }
                    }
                    if (lockedAction != null) {
                        executeContactCustomAction(match.contact, lockedAction)
                    } else {
                        val phone = match.contact.primaryPhone
                        if (phone != null) {
                            callPhoneDirectly(phone)
                        } else {
                            contactsBridge.viewContactCard(match.contact)
                        }
                        clearInput()
                    }
                }
                is UniversalMatch.MacroMatch -> {
                    executeRawCommand(match.command.expansion, recordTriggerKey = "macro:${match.command.trigger}")
                }
                is UniversalMatch.ShortcutMatch -> {
                    appBridge.launchShortcut(match.shortcut)
                    clearInput()
                }
                is UniversalMatch.HardwareToggleMatch -> {
                    // Keep list state intact so user can flip multiple inline hardware toggles
                    val liveOn = _uiState.value.hardwareToggleStates[match.toggle.id] ?: match.toggle.isOn
                    toggleHardwareAction(match.toggle.id, !liveOn)
                }
                is UniversalMatch.SnippetMatch -> {
                    repository.recordUsage("snippet:${match.snippet.trigger}")
                    copyText(match.snippet.content, "'${match.snippet.title}' panoya kopyalandı")
                    clearInputPreserveFeedback()
                }
            }
        }
    }

    fun handleHomeDoubleTap(activity: Activity? = null) {
        if (!_uiState.value.preferences.doubleTapToLock) return
        lockScreenNow(activity)
    }

    fun lockScreenNow(activity: Activity? = null) {
        if (hardwareBridge.isLockAdminActive()) {
            hardwareBridge.lockScreenNow().onFailure { err ->
                showStatus("Ekran kilitlenemedi: ${err.localizedMessage}", isError = true)
            }
        } else {
            requestCapability(ZarCapability.LOCK_SCREEN_ADMIN, activity)
        }
    }

    fun toggleHardwareAction(
        id: HardwareToggleId,
        targetOn: Boolean,
        activity: Activity? = null
    ) {
        viewModelScope.launch {
            repository.recordUsage("hw:${id.name}")
            when (id) {
                HardwareToggleId.TORCH -> {
                    hardwareBridge.setTorch(targetOn).fold(
                        onSuccess = { on -> showStatus(if (on) "El feneri açıldı" else "El feneri kapatıldı") },
                        onFailure = { err -> showStatus(err.localizedMessage ?: "El feneri açılamadı", isError = true) }
                    )
                }
                HardwareToggleId.DND -> {
                    if (permissionManager.isDndPolicyGranted()) {
                        hardwareBridge.setDndEnabled(targetOn).fold(
                            onSuccess = { on -> showStatus(if (on) "Rahatsız Etme açıldı" else "Rahatsız Etme kapatıldı") },
                            onFailure = { err -> showStatus(err.localizedMessage ?: "DND değiştirilemedi", isError = true) }
                        )
                    } else {
                        requestCapability(ZarCapability.DND_SILENT_POLICY, activity)
                    }
                }
                HardwareToggleId.RINGER_SILENT -> {
                    hardwareBridge.setRingerMutedOrVibrate(targetOn).fold(
                        onSuccess = { msg -> showStatus(msg) },
                        onFailure = { err -> showStatus(err.localizedMessage ?: "Zil profili değiştirilemedi", isError = true) }
                    )
                }
                HardwareToggleId.MEDIA_MUTE -> {
                    hardwareBridge.setMediaMuted(targetOn).fold(
                        onSuccess = { muted -> showStatus(if (muted) "Medya sesi susturuldu" else "Medya sesi açıldı") },
                        onFailure = { err -> showStatus(err.localizedMessage ?: "Medya sesi değiştirilemedi", isError = true) }
                    )
                }
                HardwareToggleId.AUTO_ROTATE -> {
                    if (permissionManager.isWriteSettingsGranted()) {
                        hardwareBridge.setAutoRotateEnabled(targetOn).fold(
                            onSuccess = { on -> showStatus(if (on) "Otomatik döndürme açıldı" else "Ekran yönü kilitlendi") },
                            onFailure = { err -> showStatus(err.localizedMessage ?: "Döndürme değiştirilemedi", isError = true) }
                        )
                    } else {
                        requestCapability(ZarCapability.WRITE_SYSTEM_SETTINGS, activity)
                    }
                }
                HardwareToggleId.AUTO_BRIGHTNESS -> {
                    if (permissionManager.isWriteSettingsGranted()) {
                        hardwareBridge.setAutoBrightnessEnabled(targetOn).fold(
                            onSuccess = { on -> showStatus(if (on) "Otomatik parlaklık açıldı" else "Manuel parlaklığa geçildi") },
                            onFailure = { err -> showStatus(err.localizedMessage ?: "Parlaklık değiştirilemedi", isError = true) }
                        )
                    } else {
                        requestCapability(ZarCapability.WRITE_SYSTEM_SETTINGS, activity)
                    }
                }
                HardwareToggleId.DARK_THEME -> {
                    val nextMode = if (targetOn) ZarThemeMode.DARK else ZarThemeMode.LIGHT
                    repository.preferencesStore.setThemeMode(nextMode)
                    showStatus(if (targetOn) "Koyu tema açıldı" else "Aydınlık tema açıldı")
                }
                HardwareToggleId.DOUBLE_TAP_LOCK -> {
                    if (targetOn && !permissionManager.isLockScreenAdminActive()) {
                        repository.preferencesStore.setDoubleTapToLock(true)
                        requestCapability(ZarCapability.LOCK_SCREEN_ADMIN, activity)
                    } else {
                        repository.preferencesStore.setDoubleTapToLock(targetOn)
                        showStatus(if (targetOn) "Çift dokunuşla ekran kilidi aktif" else "Çift dokunuşla ekran kilidi kapatıldı")
                    }
                }
                HardwareToggleId.WIFI -> hardwareBridge.openConnectivity(ConnectivityFacet.WIFI)
                HardwareToggleId.BLUETOOTH -> hardwareBridge.openConnectivity(ConnectivityFacet.BLUETOOTH)
                HardwareToggleId.LOCATION -> hardwareBridge.openConnectivity(ConnectivityFacet.LOCATION)
                HardwareToggleId.NFC -> hardwareBridge.openConnectivity(ConnectivityFacet.NFC)
                HardwareToggleId.AIRPLANE -> hardwareBridge.openConnectivity(ConnectivityFacet.AIRPLANE)
                HardwareToggleId.BATTERY_SAVER -> hardwareBridge.openConnectivity(ConnectivityFacet.BATTERY_SAVER)
            }
            refreshHardwareToggleStates()
        }
    }

    fun launchApp(app: InstalledApp, activityOptions: android.os.Bundle? = null) {
        viewModelScope.launch {
            repository.recordUsage("app:${app.packageName}")
            appBridge.launchApp(app, activityOptions)
            clearInput()
        }
    }

    fun launchAppShortcut(shortcut: AppShortcutAction) {
        appBridge.launchShortcut(shortcut)
        clearInput()
    }

    fun openAppInfo(packageName: String) {
        appBridge.openAppInfo(packageName)
    }

    fun executeContactTap(contact: ContactEntry, phoneOverride: String? = null) {
        viewModelScope.launch {
            repository.recordUsage("contact:${contact.id}")
            val intent = _uiState.value.commandPlan?.primary
            val pipes = intent?.pipeActions.orEmpty()
            val phone = phoneOverride ?: contact.preferredPhone(intent?.contactFilters.orEmpty())
            val body = intent?.messageBody.orEmpty()
            val pipedCalc = intent?.calcResult?.formattedValue
            val finalBody = pipedCalc ?: body

            when {
                PipeActionFacet.EDIT in pipes -> {
                    contactsBridge.editContact(contact)
                    clearInput()
                }
                PipeActionFacet.VIEW_CARD in pipes -> {
                    contactsBridge.viewContactCard(contact)
                    clearInput()
                }
                PipeActionFacet.TO_QR in pipes -> {
                    showQr(contact.displayName, contact.toMeCardPayload())
                    clearInputPreserveFeedback()
                }
                PipeActionFacet.COPY in pipes -> {
                    val value = if (intent?.domain == CommandDomain.EMAIL) contact.primaryEmail ?: "" else phone.orEmpty()
                    if (value.isNotBlank()) {
                        hardwareBridge.copyToClipboard(contact.displayName, value)
                        showStatus("${contact.displayName} kopyalandı: $value")
                        clearInputPreserveFeedback()
                    }
                }
                PipeActionFacet.SHARE in pipes -> {
                    hardwareBridge.shareText(contact.toShareSummary(), contact.displayName)
                    clearInput()
                }
                intent?.domain == CommandDomain.SMS || PipeActionFacet.PIPE_SMS in pipes -> {
                    if (phone != null) {
                        contactsBridge.sendSms(phone, finalBody)
                        clearInput()
                    }
                }
                intent?.domain == CommandDomain.WHATSAPP || PipeActionFacet.PIPE_WHATSAPP in pipes -> {
                    if (phone != null) {
                        contactsBridge.openWhatsApp(phone, finalBody)
                        clearInput()
                    }
                }
                intent?.domain == CommandDomain.TELEGRAM || PipeActionFacet.PIPE_TELEGRAM in pipes -> {
                    if (phone != null) {
                        contactsBridge.openTelegram(phone, finalBody)
                        clearInput()
                    }
                }
                intent?.domain == CommandDomain.EMAIL || PipeActionFacet.PIPE_EMAIL in pipes -> {
                    val email = contact.primaryEmail
                    if (email != null) {
                        contactsBridge.sendEmail(email, finalBody)
                        clearInput()
                    } else {
                        showStatus("${contact.displayName} için kayıtlı e-posta yok", isError = true)
                    }
                }
                intent?.domain == CommandDomain.CONTACTS -> {
                    if (phone != null) {
                        callPhoneDirectly(phone)
                    } else {
                        contactsBridge.viewContactCard(contact)
                    }
                    clearInput()
                }
                else -> {
                    if (phone != null) {
                        callPhoneDirectly(phone)
                    } else {
                        contactsBridge.viewContactCard(contact)
                    }
                    clearInput()
                }
            }
        }
    }

    fun quickContactAction(contact: ContactEntry, kind: CommandDomain) {
        viewModelScope.launch {
            repository.recordUsage("contact:${contact.id}")
            val phone = contact.primaryPhone
            var launched = false
            when (kind) {
                CommandDomain.CALL -> phone?.let { callPhoneDirectly(it); launched = true }
                CommandDomain.SMS -> phone?.let { contactsBridge.sendSms(it, ""); launched = true }
                CommandDomain.WHATSAPP -> phone?.let { contactsBridge.openWhatsApp(it, ""); launched = true }
                CommandDomain.TELEGRAM -> phone?.let {
                    val digits = it.filter(Char::isDigit)
                    launchCustomUri("https://t.me/+$digits", "Telegram")
                    launched = true
                }
                CommandDomain.EMAIL -> contact.primaryEmail?.let { contactsBridge.sendEmail(it, ""); launched = true }
                else -> Unit
            }
            if (launched) clearInput()
        }
    }

    /**
     * Completely decoupled quick-action runner for Contact cards & commands:
     * Executes built-in zar:// actions or any user-configured URI scheme accepting
     * {phone}/{raw_phone}/{e164}/{name}/{email}/{message}/{message_enc}.
     */
    fun executeContactCustomAction(
        contact: ContactEntry,
        action: CustomQuickAction,
        message: String = ""
    ) {
        viewModelScope.launch {
            repository.recordUsage("contact:${contact.id}")
            executePhoneCustomActionInternal(
                rawPhone = contact.primaryPhone.orEmpty(),
                name = contact.displayName,
                email = contact.primaryEmail.orEmpty(),
                action = action,
                message = message
            )
        }
    }

    fun executeContactPreviewCustomAction(creatureId: String, action: CustomQuickAction) {
        val contactId = creatureId.removePrefix("contact:")
        val contact = contacts.firstOrNull { it.id == contactId } ?: return
        dismissCreaturePreview()
        executeContactCustomAction(contact, action)
    }

    fun executePhoneCustomAction(
        rawPhone: String,
        name: String,
        email: String,
        action: CustomQuickAction,
        message: String = ""
    ) {
        viewModelScope.launch {
            executePhoneCustomActionInternal(rawPhone, name, email, action, message)
        }
    }

    private fun executePhoneCustomActionInternal(
        rawPhone: String,
        name: String,
        email: String,
        action: CustomQuickAction,
        message: String
    ) {
        val displayTitle = name.ifBlank { rawPhone }
        val vars = com.example.system.buildPhoneActionVars(
            rawPhone = rawPhone,
            name = name,
            email = email,
            message = message
        )
        val resolved = com.example.system.resolveContactActionUri(action, vars)
        when {
            resolved.startsWith("zar://copy/") -> {
                val text = resolved.removePrefix("zar://copy/").trim()
                if (text.isNotEmpty()) copyText(text, "$displayTitle kopyalandı")
                else showStatus("Kopyalanacak bilgi bulunamadı", isError = true)
            }
            resolved.startsWith("zar://qr/") -> {
                val payload = resolved.removePrefix("zar://qr/").split("|")
                val qrTitle = payload.getOrNull(0)?.ifBlank { displayTitle } ?: displayTitle
                val qrVal = payload.getOrNull(1)?.ifBlank { rawPhone } ?: rawPhone
                if (qrVal.isNotBlank()) showQr(qrTitle, qrVal)
                else showStatus("QR için numara bulunamadı", isError = true)
            }
            resolved.startsWith("mailto:") && email.isBlank() -> {
                showStatus("$displayTitle için e-posta kayıtlı değil", isError = true)
            }
            resolved.startsWith("tel:") -> {
                val phone = resolved.removePrefix("tel:").trim()
                if (phone.isNotBlank()) {
                    callPhoneDirectly(phone)
                    clearInput()
                }
            }
            else -> {
                if (launchCustomUri(resolved, action.label)) {
                    clearInput()
                }
            }
        }
    }

    /**
     * Decoupled quick-action runner for File cards (Pin PiP, Wi-Fi Serve, Share, Copy Name, or custom URI/command).
     */
    fun executeFileCustomAction(file: SafFileItem, action: CustomQuickAction) {
        when (action.uriTemplate.trim()) {
            "zar://file/pin" -> pinFileDirectly(file)
            "zar://file/wifi" -> serveSingleFileWifi(file)
            "zar://file/share" -> shareFile(file)
            "zar://file/copy_name" -> copyText(file.name, "Dosya adı kopyalandı")
            else -> {
                val resolved = action.resolveTemplate(
                    mapOf(
                        "file_name" to file.name,
                        "uri" to file.documentUri.toString(),
                        "folder" to file.folderLabel
                    )
                )
                if (resolved.startsWith(".")) executeRawCommand(resolved)
                else launchCustomUri(resolved, action.label)
            }
        }
    }

    /**
     * Decoupled quick-action runner for App cards (App Info, Copy Package, Uninstall, or custom URI).
     */
    fun executeAppCustomAction(app: InstalledApp, action: CustomQuickAction) {
        when (action.uriTemplate.trim()) {
            "zar://app/info" -> previewApp(app)
            "zar://app/copy_pkg" -> copyText(app.packageName, "Paket adı kopyalandı")
            "zar://app/uninstall" -> {
                val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { getApplication<Application>().startActivity(intent) }
                    .onFailure { showStatus("Kaldırma penceresi açılamadı", isError = true) }
            }
            else -> {
                val resolved = action.resolveTemplate(
                    mapOf("pkg" to app.packageName, "name" to app.label)
                )
                if (resolved.startsWith(".")) executeRawCommand(resolved)
                else launchCustomUri(resolved, action.label)
            }
        }
    }

    private fun launchCustomUri(uriString: String, label: String): Boolean {
        if (uriString.isBlank()) {
            showStatus("$label için geçerli hedef bulunamadı", isError = true)
            return false
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(intent)
            true
        }.getOrElse {
            showStatus("$label açılamadı (uyumlu uygulama bulunamadı)", isError = true)
            false
        }
    }

    fun toggleQuickAction(id: String, enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.toggleQuickAction(id, enabled) }
    }

    fun addCustomQuickAction(
        target: QuickActionTarget,
        label: String,
        uriTemplate: String,
        iconKey: String
    ) {
        viewModelScope.launch {
            repository.preferencesStore.addCustomQuickAction(target, label, uriTemplate, iconKey)
            showStatus("Hızlı aksiyon eklendi: ${label.trim()}")
        }
    }

    fun deleteCustomQuickAction(id: String) {
        viewModelScope.launch {
            repository.preferencesStore.deleteCustomQuickAction(id)
            showStatus("Hızlı aksiyon kaldırıldı")
        }
    }

    // --- File Preview & Gesture Actions (Scenario 2) ---

    fun openFilePreview(file: SafFileItem, originYFraction: Float = 0.5f) {
        if (FilePowerTools.isInspectableArchive(file)) {
            openArchiveExplorer(file)
            return
        }
        _uiState.update { it.copy(previewOriginYFraction = originYFraction.coerceIn(0.08f, 0.92f)) }
        val siblings = resolvePreviewSiblings(file)
        loadFilePreviewInternal(file = file, keepFullScreen = false, siblingsOverride = siblings)
    }

    fun openSiblingPreview(file: SafFileItem) {
        // Keep fullscreen immersion & preserve current sibling playlist while stepping through files
        val currentSiblings = _uiState.value.previewSiblings
        val siblings = if (currentSiblings.any { it.documentUri == file.documentUri }) {
            currentSiblings
        } else {
            resolvePreviewSiblings(file)
        }
        loadFilePreviewInternal(
            file = file,
            keepFullScreen = _uiState.value.isPreviewFullScreen,
            siblingsOverride = siblings
        )
    }

    private fun resolvePreviewSiblings(file: SafFileItem): List<SafFileItem> {
        val currentMatches = _uiState.value.fileMatches
        if (currentMatches.size > 1 && currentMatches.any { it.documentUri == file.documentUri }) {
            return currentMatches
        }
        val folderFiles = activeFolderFiles
        if (folderFiles.size > 1 && folderFiles.any { it.documentUri == file.documentUri }) {
            return folderFiles
        }
        val parentDir = file.localPath?.substringBeforeLast('/', "")
        val sameFolder = if (!parentDir.isNullOrBlank()) {
            indexedFiles.filter {
                it.folderLabel == file.folderLabel &&
                    it.localPath?.substringBeforeLast('/', "") == parentDir
            }
        } else {
            emptyList()
        }
        if (sameFolder.size > 1 && sameFolder.any { it.documentUri == file.documentUri }) {
            return sameFolder.sortedByDescending { it.lastModified }
        }
        val sameMount = indexedFiles.filter { it.folderLabel == file.folderLabel }
        if (sameMount.size > 1 && sameMount.any { it.documentUri == file.documentUri }) {
            return sameMount.sortedByDescending { it.lastModified }.take(120)
        }
        if (indexedFiles.size > 1 && indexedFiles.any { it.documentUri == file.documentUri }) {
            return indexedFiles.sortedByDescending { it.lastModified }.take(120)
        }
        return listOf(file)
    }

    private fun loadFilePreviewInternal(
        file: SafFileItem,
        keepFullScreen: Boolean,
        siblingsOverride: List<SafFileItem>? = null
    ) {
        previewLoadJob?.cancel()
        pdfPrefetchJob?.cancel()
        _uiState.update {
            it.copy(
                activePreviewFile = file,
                previewSiblings = siblingsOverride ?: it.previewSiblings,
                previewContent = FilePreviewContent.Loading,
                isPreviewFullScreen = keepFullScreen,
                fileActionMenuTarget = null
            )
        }
        previewLoadJob = viewModelScope.launch {
            val content = previewLoader.load(file, pdfPage = 0)
            if (_uiState.value.activePreviewFile?.documentUri != file.documentUri) return@launch
            _uiState.update { it.copy(previewContent = content) }
            if (content is FilePreviewContent.PdfContent && content.pageCount > 1) {
                pdfPrefetchJob = viewModelScope.launch {
                    previewLoader.prefetchPdfPage(file, 1)
                }
            }
        }
    }

    fun selectPdfPage(pageIndex: Int) {
        val file = _uiState.value.activePreviewFile ?: return
        previewLoadJob?.cancel()
        pdfPrefetchJob?.cancel()
        previewLoadJob = viewModelScope.launch {
            val content = previewLoader.load(file, pdfPage = pageIndex)
            if (_uiState.value.activePreviewFile?.documentUri != file.documentUri) return@launch
            _uiState.update { it.copy(previewContent = content) }
            if (content is FilePreviewContent.PdfContent && content.pageCount > 1) {
                pdfPrefetchJob = viewModelScope.launch {
                    if (pageIndex + 1 < content.pageCount) {
                        previewLoader.prefetchPdfPage(file, pageIndex + 1)
                    }
                    if (pageIndex - 1 >= 0) {
                        previewLoader.prefetchPdfPage(file, pageIndex - 1)
                    }
                }
            }
        }
    }

    fun togglePreviewFullScreen() {
        _uiState.update { it.copy(isPreviewFullScreen = !it.isPreviewFullScreen) }
    }

    fun closeFilePreview() {
        previewLoadJob?.cancel()
        pdfPrefetchJob?.cancel()
        previewLoader.clearTransientCaches()
        _uiState.update {
            it.copy(
                activePreviewFile = null,
                previewSiblings = emptyList(),
                previewContent = FilePreviewContent.Loading,
                isPreviewFullScreen = false
            )
        }
    }

    fun pinActivePreview() {
        val file = _uiState.value.activePreviewFile ?: return
        val content = _uiState.value.previewContent
        previewLoadJob?.cancel()
        pdfPrefetchJob?.cancel()
        _uiState.update {
            it.copy(
                pinnedPreviewFile = file,
                pinnedPreviewContent = if (content is FilePreviewContent.Loading) null else content,
                activePreviewFile = null,
                previewSiblings = emptyList(),
                previewContent = FilePreviewContent.Loading,
                isPreviewFullScreen = false,
                feedbackCard = InlineFeedbackCard.StatusBanner("Sabitlendi: ${file.name}")
            )
        }
        if (content is FilePreviewContent.Loading) {
            viewModelScope.launch {
                val loaded = previewLoader.load(file, pdfPage = 0)
                if (_uiState.value.pinnedPreviewFile?.documentUri == file.documentUri) {
                    _uiState.update { it.copy(pinnedPreviewContent = loaded) }
                }
            }
        }
    }

    fun pinFileDirectly(file: SafFileItem) {
        _uiState.update {
            it.copy(
                pinnedPreviewFile = file,
                pinnedPreviewContent = FilePreviewContent.Loading,
                feedbackCard = InlineFeedbackCard.StatusBanner("Sabitlendi: ${file.name}")
            )
        }
        viewModelScope.launch {
            val loaded = previewLoader.load(file, pdfPage = 0)
            if (_uiState.value.pinnedPreviewFile?.documentUri == file.documentUri) {
                _uiState.update { it.copy(pinnedPreviewContent = loaded) }
            }
        }
    }

    fun selectPinnedPdfPage(pageIndex: Int) {
        val file = _uiState.value.pinnedPreviewFile ?: return
        viewModelScope.launch {
            val loaded = previewLoader.load(file, pdfPage = pageIndex)
            if (_uiState.value.pinnedPreviewFile?.documentUri == file.documentUri) {
                _uiState.update { it.copy(pinnedPreviewContent = loaded) }
            }
        }
    }

    fun unpinPreview() {
        _uiState.update { it.copy(pinnedPreviewFile = null, pinnedPreviewContent = null) }
    }

    fun restorePinnedPreview() {
        val file = _uiState.value.pinnedPreviewFile ?: return
        val existingContent = _uiState.value.pinnedPreviewContent
        val siblings = resolvePreviewSiblings(file)
        _uiState.update {
            it.copy(
                pinnedPreviewFile = null,
                pinnedPreviewContent = null,
                activePreviewFile = file,
                previewSiblings = siblings,
                previewContent = existingContent ?: FilePreviewContent.Loading,
                isPreviewFullScreen = false
            )
        }
        if (existingContent == null || existingContent is FilePreviewContent.Loading) {
            loadFilePreviewInternal(file, keepFullScreen = false, siblingsOverride = siblings)
        }
    }

    fun startBackgroundMedia(
        file: SafFileItem,
        startPositionMs: Int = 0,
        speed: Float = 1.0f,
        closePreview: Boolean = true
    ) {
        val siblings = _uiState.value.previewSiblings.takeIf { it.isNotEmpty() } ?: resolvePreviewSiblings(file)
        com.example.preview.BackgroundMediaEngine.play(
            context = getApplication(),
            file = file,
            siblings = siblings,
            startPositionMs = startPositionMs,
            speed = speed
        )
        if (closePreview) {
            closeFilePreview()
        }
        _uiState.update {
            it.copy(feedbackCard = InlineFeedbackCard.StatusBanner("Arka planda çalıyor: ${file.name.substringBeforeLast('.')}"))
        }
    }

    fun toggleBackgroundMediaPlayPause() {
        com.example.preview.BackgroundMediaEngine.togglePlayPause()
    }

    fun seekBackgroundMediaBy(deltaMs: Int) {
        com.example.preview.BackgroundMediaEngine.seekBy(deltaMs)
    }

    fun seekBackgroundMediaToFraction(fraction: Float) {
        com.example.preview.BackgroundMediaEngine.seekToFraction(fraction)
    }

    fun cycleBackgroundMediaSpeed() {
        val next = com.example.preview.BackgroundMediaEngine.cycleSpeed()
        _uiState.update {
            it.copy(feedbackCard = InlineFeedbackCard.StatusBanner("Oynatma hızı: ${next}x"))
        }
    }

    fun nextBackgroundMedia() {
        com.example.preview.BackgroundMediaEngine.playNextSibling()
    }

    fun prevBackgroundMedia() {
        com.example.preview.BackgroundMediaEngine.playPrevSibling()
    }

    fun stopBackgroundMedia() {
        com.example.preview.BackgroundMediaEngine.stop()
        _uiState.update { it.copy(isIslandReachedDown = false) }
    }

    fun openBackgroundMediaInPreview() {
        val mediaFile = _uiState.value.backgroundMedia.file ?: return
        _uiState.update { it.copy(isIslandReachedDown = false) }
        openFilePreview(mediaFile)
    }

    fun triggerIslandReach() {
        val s = _uiState.value
        val hasSomethingInIsland = s.backgroundMedia.isActive ||
            (s.hardwareToggleStates[HardwareToggleId.TORCH] == true) ||
            s.wifiSession.isRunning
        if (hasSomethingInIsland) {
            _uiState.update { it.copy(isIslandReachedDown = true) }
        }
    }

    fun dismissIslandReach() {
        _uiState.update { it.copy(isIslandReachedDown = false) }
    }

    fun setLeftHandedMode(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setLeftHandedMode(enabled) }
    }

    fun setEyecandyEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setEyecandyEffectsEnabled(enabled) }
    }

    fun onTrimMemory() {
        previewLoader.clearTransientCaches()
        FileThumbnailCache.clearCache()
    }

    fun openFileExternal(file: SafFileItem) {
        fileBridge.openExternal(file)
    }

    fun shareFile(file: SafFileItem) {
        fileBridge.shareFile(file)
    }

    fun serveSingleFileWifi(file: SafFileItem) {
        closeFilePreview()
        val prefs = _uiState.value.preferences
        wifiServer.start(
            title = file.name,
            files = listOf(file),
            useHttps = prefs.wifiPreferHttps,
            requirePin = prefs.wifiRequirePin
        )
    }

    fun serveFilteredFilesWifi() {
        val list = _uiState.value.fileMatches.ifEmpty { indexedFiles }
        val prefs = _uiState.value.preferences
        wifiServer.start(
            title = "${list.size} dosya",
            files = list,
            useHttps = prefs.wifiPreferHttps,
            requirePin = prefs.wifiRequirePin
        )
    }

    fun toggleWifiProtocol() = wifiServer.toggleProtocol()

    fun stopWifiServer() = wifiServer.stop()

    fun openFileHoldMenu(file: SafFileItem) {
        _uiState.update { it.copy(fileActionMenuTarget = file) }
    }

    fun dismissFileHoldMenu() {
        _uiState.update { it.copy(fileActionMenuTarget = null) }
    }

    fun requestMoveFile(file: SafFileItem) {
        _uiState.update { it.copy(fileActionMenuTarget = null, moveDialogFile = file) }
    }

    fun dismissMoveDialog() {
        _uiState.update { it.copy(moveDialogFile = null) }
    }

    fun confirmMoveFile(file: SafFileItem, targetFolder: MountedFolderEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(moveDialogFile = null) }
            val res = fileBridge.moveFile(file, targetFolder)
            res.fold(
                onSuccess = {
                    if (_uiState.value.activePreviewFile?.documentUri == file.documentUri) {
                        closeFilePreview()
                    }
                    reindexFiles(_uiState.value.mountedFolders)
                    showStatus("'${file.name}' → '${targetFolder.label}' klasörüne taşındı.")
                },
                onFailure = { e ->
                    showStatus("Taşıma başarısız: ${e.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun requestDeleteFile(file: SafFileItem) {
        _uiState.update { it.copy(fileActionMenuTarget = null, deleteConfirmFile = file) }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(deleteConfirmFile = null) }
    }

    fun confirmDeleteFile(file: SafFileItem) {
        viewModelScope.launch {
            _uiState.update { it.copy(deleteConfirmFile = null) }
            val res = fileBridge.deleteFile(file)
            res.fold(
                onSuccess = { deleted ->
                    if (deleted) {
                        if (_uiState.value.activePreviewFile?.documentUri == file.documentUri) {
                            closeFilePreview()
                        }
                        if (_uiState.value.folderStack.isNotEmpty()) reloadCurrentFolder()
                        reindexFiles(_uiState.value.mountedFolders)
                        showStatus("'${file.name}' silindi.")
                    } else {
                        showStatus("Dosya silinemedi.", isError = true)
                    }
                },
                onFailure = { e ->
                    showStatus("Silme hatası: ${e.localizedMessage}", isError = true)
                }
            )
        }
    }

    // ---- Folder Navigation, In-Folder Search/Filter & Graduated File/Folder Actions ----

    fun setFileCategoryFilter(facet: FileFilterFacet?) {
        onInputChanged(FileCommandMutator.setCategoryFilter(_uiState.value.inputText, facet))
    }

    fun toggleFileModifierFilter(facet: FileFilterFacet) {
        onInputChanged(FileCommandMutator.toggleModifierFilter(_uiState.value.inputText, facet))
    }

    fun removeFileFilter(facet: FileFilterFacet) {
        onInputChanged(FileCommandMutator.removeFilter(_uiState.value.inputText, facet))
    }

    fun setFileSort(sort: SortFacet) {
        onInputChanged(FileCommandMutator.setSort(_uiState.value.inputText, sort))
    }

    fun clearAllFileFilters() {
        onInputChanged(FileCommandMutator.clearAllFiltersAndSearch())
    }

    fun enterFolder(folder: FolderEntry) {
        val nextStack = _uiState.value.folderStack + folder
        // Preserve active sort & filters while clearing stale free-text query for the newly opened folder
        val nextInput = FileCommandMutator.preserveFiltersForFolderNav(_uiState.value.inputText)
        _uiState.update {
            it.copy(
                folderStack = nextStack,
                inputText = nextInput,
                selectedIndex = 0
            )
        }
        loadFolderIntoState(folder, nextInput)
    }

    fun navigateFolderUp() {
        val currentStack = _uiState.value.folderStack
        if (currentStack.isEmpty()) return
        val nextStack = currentStack.dropLast(1)
        val nextInput = FileCommandMutator.preserveFiltersForFolderNav(_uiState.value.inputText)
        if (nextStack.isEmpty()) {
            folderLoadJob?.cancel()
            activeFolderSubfolders = emptyList()
            activeFolderFiles = emptyList()
            _uiState.update {
                it.copy(
                    folderStack = emptyList(),
                    inputText = nextInput,
                    selectedIndex = 0
                )
            }
            recomputeSuggestions(nextInput)
        } else {
            val parent = nextStack.last()
            _uiState.update {
                it.copy(
                    folderStack = nextStack,
                    inputText = nextInput,
                    selectedIndex = 0
                )
            }
            loadFolderIntoState(parent, nextInput)
        }
    }

    fun jumpToFolderBreadcrumb(index: Int) {
        val stack = _uiState.value.folderStack
        if (index !in stack.indices) return
        val nextStack = stack.take(index + 1)
        val target = nextStack.last()
        val nextInput = FileCommandMutator.preserveFiltersForFolderNav(_uiState.value.inputText)
        _uiState.update {
            it.copy(
                folderStack = nextStack,
                inputText = nextInput,
                selectedIndex = 0
            )
        }
        loadFolderIntoState(target, nextInput)
    }

    fun exitFolderNavigation() {
        folderLoadJob?.cancel()
        activeFolderSubfolders = emptyList()
        activeFolderFiles = emptyList()
        val nextInput = FileCommandMutator.preserveFiltersForFolderNav(_uiState.value.inputText)
        _uiState.update {
            it.copy(
                folderStack = emptyList(),
                inputText = nextInput,
                selectedIndex = 0
            )
        }
        recomputeSuggestions(nextInput)
    }

    private fun reloadCurrentFolder() {
        val current = _uiState.value.folderStack.lastOrNull() ?: return
        loadFolderIntoState(current, _uiState.value.inputText.ifBlank { ".d " })
    }

    private fun loadFolderIntoState(folder: FolderEntry, rawForRecompute: String) {
        folderLoadJob?.cancel()
        folderLoadJob = viewModelScope.launch {
            _uiState.update { it.copy(isIndexingFiles = true) }
            val (subs, files) = fileBridge.listFolderContents(folder)
            activeFolderSubfolders = subs
            activeFolderFiles = files
            _uiState.update { it.copy(isIndexingFiles = false) }
            recomputeSuggestions(rawForRecompute)
        }
    }

    fun copyFileToBuffer(file: SafFileItem) {
        val copyHint = file.localPath ?: file.name
        hardwareBridge.copyToClipboard(file.name, copyHint)
        _uiState.update { it.copy(copiedFile = file, copiedFolder = null) }
        showStatus("'${file.name}' kopyalandı — bir klasöre girip yapıştırabilirsiniz.")
    }

    fun copyFolderToBuffer(folder: FolderEntry) {
        val copyHint = folder.localPath ?: folder.name
        hardwareBridge.copyToClipboard(folder.name, copyHint)
        _uiState.update { it.copy(copiedFolder = folder, copiedFile = null) }
        showStatus("'${folder.name}' kopyalandı — hedef klasöre girip yapıştırabilirsiniz.")
    }

    fun clearCopiedBuffer() {
        _uiState.update { it.copy(copiedFile = null, copiedFolder = null) }
    }

    fun pasteCopiedIntoCurrentFolder() {
        val targetFolder = _uiState.value.folderStack.lastOrNull() ?: run {
            showStatus("Yapıştırmak için önce bir klasöre girin.", isError = true)
            return
        }
        val fileToCopy = _uiState.value.copiedFile
        val folderToCopy = _uiState.value.copiedFolder
        viewModelScope.launch {
            when {
                fileToCopy != null -> {
                    fileBridge.copyFileIntoFolder(fileToCopy, targetFolder).fold(
                        onSuccess = {
                            reloadCurrentFolder()
                            reindexFiles(_uiState.value.mountedFolders)
                            showStatus("'${fileToCopy.name}' → '${targetFolder.name}' içine yapıştırıldı.")
                        },
                        onFailure = { e ->
                            showStatus("Yapıştırma hatası: ${e.localizedMessage}", isError = true)
                        }
                    )
                }
                folderToCopy != null -> {
                    fileBridge.copyFolderIntoFolder(folderToCopy, targetFolder).fold(
                        onSuccess = {
                            reloadCurrentFolder()
                            reindexFiles(_uiState.value.mountedFolders)
                            showStatus("'${folderToCopy.name}' → '${targetFolder.name}' içine kopyalandı.")
                        },
                        onFailure = { e ->
                            showStatus("Klasör kopyalanamadı: ${e.localizedMessage}", isError = true)
                        }
                    )
                }
            }
        }
    }

    fun openCreateFolderDialog() {
        _uiState.update { it.copy(showCreateFolderDialog = true) }
    }

    fun dismissCreateFolderDialog() {
        _uiState.update { it.copy(showCreateFolderDialog = false) }
    }

    fun confirmCreateSubfolder(folderName: String) {
        val parent = _uiState.value.folderStack.lastOrNull() ?: return
        _uiState.update { it.copy(showCreateFolderDialog = false) }
        viewModelScope.launch {
            fileBridge.createSubfolder(parent, folderName).fold(
                onSuccess = { created ->
                    reloadCurrentFolder()
                    showStatus("'${created.name}' klasörü oluşturuldu.")
                },
                onFailure = { e ->
                    showStatus("Klasör oluşturulamadı: ${e.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun openRenameFileDialog(file: SafFileItem) {
        _uiState.update { it.copy(fileActionMenuTarget = null, renameDialogTarget = RenameDialogTarget.FileTarget(file)) }
    }

    fun openRenameFolderDialog(folder: FolderEntry) {
        _uiState.update { it.copy(renameDialogTarget = RenameDialogTarget.FolderTarget(folder)) }
    }

    fun dismissRenameDialog() {
        _uiState.update { it.copy(renameDialogTarget = null) }
    }

    fun confirmRenameTarget(newName: String) {
        val target = _uiState.value.renameDialogTarget ?: return
        _uiState.update { it.copy(renameDialogTarget = null) }
        viewModelScope.launch {
            when (target) {
                is RenameDialogTarget.FileTarget -> {
                    fileBridge.renameFile(target.file, newName).fold(
                        onSuccess = {
                            if (_uiState.value.folderStack.isNotEmpty()) reloadCurrentFolder()
                            reindexFiles(_uiState.value.mountedFolders)
                            showStatus("'${target.file.name}' → '$newName' olarak yeniden adlandırıldı.")
                        },
                        onFailure = { e ->
                            showStatus("Yeniden adlandırılamadı: ${e.localizedMessage}", isError = true)
                        }
                    )
                }
                is RenameDialogTarget.FolderTarget -> {
                    fileBridge.renameFolder(target.folder, newName).fold(
                        onSuccess = {
                            if (_uiState.value.folderStack.isNotEmpty()) reloadCurrentFolder()
                            reindexFiles(_uiState.value.mountedFolders)
                            showStatus("'${target.folder.name}' → '$newName' olarak yeniden adlandırıldı.")
                        },
                        onFailure = { e ->
                            showStatus("Klasör yeniden adlandırılamadı: ${e.localizedMessage}", isError = true)
                        }
                    )
                }
            }
        }
    }

    fun deleteFileDirectly(file: SafFileItem) {
        confirmDeleteFile(file)
    }

    fun deleteFolderDirectly(folder: FolderEntry) {
        viewModelScope.launch {
            fileBridge.deleteFolder(folder).fold(
                onSuccess = { deleted ->
                    if (deleted) {
                        if (_uiState.value.folderStack.isNotEmpty()) reloadCurrentFolder()
                        reindexFiles(_uiState.value.mountedFolders)
                        showStatus("'${folder.name}' klasörü silindi.")
                    } else {
                        showStatus("Klasör silinemedi.", isError = true)
                    }
                },
                onFailure = { e ->
                    showStatus("Klasör silme hatası: ${e.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun shareFolder(folder: FolderEntry) {
        viewModelScope.launch {
            val files = fileBridge.collectFilesInFolder(folder, maxFiles = 20)
            if (files.isNotEmpty()) {
                fileBridge.shareMultipleFiles(files)
            } else {
                hardwareBridge.shareText(folder.localPath ?: folder.name, folder.name)
                showStatus("'${folder.name}' boş olduğu için yolu paylaşıldı.")
            }
        }
    }

    fun serveFolderWifi(folder: FolderEntry) {
        viewModelScope.launch {
            val files = fileBridge.collectFilesInFolder(folder, maxFiles = 400)
            if (files.isEmpty()) {
                showStatus("'${folder.name}' içinde paylaşılacak dosya bulunamadı.", isError = true)
                return@launch
            }
            val prefs = _uiState.value.preferences
            wifiServer.start(
                title = folder.name,
                files = files,
                useHttps = prefs.wifiPreferHttps,
                requirePin = prefs.wifiRequirePin
            )
        }
    }

    fun serveCurrentFolderWifi() {
        val current = _uiState.value.folderStack.lastOrNull() ?: return
        serveFolderWifi(current)
    }

    // --- Quick Tools, Notes, QR, Export/Import & Studio ---

    fun toggleTorchDirect() {
        hardwareBridge.toggleTorch().fold(
            onSuccess = { on ->
                viewModelScope.launch {
                    val t = hardwareBridge.readTelemetryAsync(forceRefresh = true)
                    _uiState.update { it.copy(telemetry = t) }
                }
                showStatus(if (on) "El feneri açıldı" else "El feneri kapatıldı")
            },
            onFailure = { e -> showStatus(e.localizedMessage ?: "El feneri açılamadı", isError = true) }
        )
    }

    fun copyText(text: String, message: String = "Panoya kopyalandı") {
        hardwareBridge.copyToClipboard("Zar", text)
        _uiState.update { it.copy(copyPulseNonce = it.copyPulseNonce + 1) }
        if (_uiState.value.preferences.clipboardHistoryEnabled && text.isNotBlank()) {
            viewModelScope.launch {
                repository.preferencesStore.recordClipboardText(text)
            }
        }
        showStatus(message)
    }

    fun shareText(text: String) {
        hardwareBridge.shareText(text)
    }

    fun showQr(title: String, content: String) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.Default) { QrCodeGenerator.generate(content) }
            if (bmp != null) {
                _uiState.update {
                    it.copy(feedbackCard = InlineFeedbackCard.QrCard(title, content, bmp))
                }
            } else {
                showStatus("QR kod üretilemedi.", isError = true)
            }
        }
    }

    fun dismissFeedbackCard() {
        _uiState.update { it.copy(feedbackCard = null) }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repository.deleteNote(id)
            val notes = repository.getNotesOnce()
            if (_uiState.value.feedbackCard is InlineFeedbackCard.NotesCard) {
                _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.NotesCard(notes)) }
            }
        }
    }

    fun saveCustomCommand(trigger: String, expansion: String, description: String, isPinned: Boolean): Boolean {
        val cleanTrigger = trigger.trim().lowercase(Locale.getDefault())
        val cleanExp = expansion.trim()
        if (cleanTrigger.isBlank() || cleanExp.isBlank()) return false

        if (UserGrammarEngine.isDotGrammarTrigger(cleanTrigger)) {
            val validation = UserGrammarEngine.validate(cleanTrigger, cleanExp, activeUserGrammarRules())
            if (!validation.isValid) {
                showStatus(validation.errorSummary ?: "Kural tutarlılık denetiminden geçemedi.", isError = true)
                return false
            }
        }

        viewModelScope.launch {
            repository.saveCustomCommand(
                CustomCommandEntity(
                    trigger = cleanTrigger,
                    expansion = cleanExp,
                    description = description.trim(),
                    isPinned = isPinned,
                    pinOrder = if (isPinned) customCommandsCache.count { it.isPinned } + 1 else 0
                )
            )
            val kindLabel = if (UserGrammarEngine.isDotGrammarTrigger(cleanTrigger)) "gramer kuralı" else "kısayolu"
            showStatus("'$cleanTrigger' $kindLabel kaydedildi.")
        }
        return true
    }

    fun deleteCustomCommand(trigger: String) {
        viewModelScope.launch {
            repository.deleteCustomCommand(trigger)
        }
    }

    fun togglePinCommand(cmd: CustomCommandEntity) {
        viewModelScope.launch {
            repository.saveCustomCommand(cmd.copy(isPinned = !cmd.isPinned))
        }
    }

    fun setThemeMode(mode: ZarThemeMode) {
        viewModelScope.launch { repository.preferencesStore.setThemeMode(mode) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setHapticFeedback(enabled) }
    }

    fun setTactileSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setTactileSoundEnabled(enabled) }
    }

    fun toggleContactDefaultChannel(contact: ContactEntry, action: CustomQuickAction) {
        viewModelScope.launch {
            val current = _uiState.value.preferences.contactDefaultChannels[contact.id]
            val next = if (current == action.id) null else action.id
            repository.preferencesStore.setContactDefaultChannel(contact.id, next)
            val msg = if (next != null) {
                "${contact.displayName} varsayılan kanalı: ${action.label}"
            } else {
                "${contact.displayName} kanal kilidi kaldırıldı"
            }
            showStatus(msg)
        }
    }

    fun setWifiPreferHttps(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setWifiPreferHttps(enabled) }
    }

    fun setWifiRequirePin(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setWifiRequirePin(enabled) }
    }

    fun setDoubleTapToLock(enabled: Boolean, activity: Activity? = null) {
        viewModelScope.launch {
            repository.preferencesStore.setDoubleTapToLock(enabled)
            if (enabled && !permissionManager.isLockScreenAdminActive()) {
                requestCapability(ZarCapability.LOCK_SCREEN_ADMIN, activity)
            }
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setDynamicColorEnabled(enabled) }
    }

    fun setTranslucentSurfaces(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setTranslucentSurfaces(enabled) }
    }

    fun setShowFileThumbnails(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setShowFileThumbnails(enabled) }
    }

    fun setHighlightMatchText(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setHighlightMatchText(enabled) }
    }

    fun setFuzzySearchEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setFuzzySearchEnabled(enabled) }
    }

    fun setDismissKeyboardOnScroll(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setDismissKeyboardOnScroll(enabled) }
    }

    fun setAutoFocusKeyboard(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setAutoFocusKeyboard(enabled) }
    }

    fun setAutoLaunchSingleApp(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setAutoLaunchSingleApp(enabled) }
    }

    fun setShowFavoriteAppsRow(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setShowFavoriteAppsRow(enabled) }
    }

    fun setShowQuickCommandStrip(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setShowQuickCommandStrip(enabled) }
    }

    fun setShowClipboardPill(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setShowClipboardPill(enabled) }
    }

    fun setBangsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setBangsEnabled(enabled) }
    }

    fun setClipboardHistoryEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setClipboardHistoryEnabled(enabled) }
    }

    fun setCapsuleGesturesEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setCapsuleGesturesEnabled(enabled) }
    }

    fun setWorkspacesEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setWorkspacesEnabled(enabled) }
    }

    fun setThumbFirstResults(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setThumbFirstResults(enabled) }
    }

    fun setCursorScrubberEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setCursorScrubberEnabled(enabled) }
    }

    fun setDotQuickMenuEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setDotQuickMenuEnabled(enabled) }
    }

    fun setSpringAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setSpringAnimationsEnabled(enabled) }
    }

    fun setCapsuleAuraEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setCapsuleAuraEnabled(enabled) }
    }

    fun setFrostedGlassBlurEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setFrostedGlassBlurEnabled(enabled) }
    }

    fun setDynamicStatusPillEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setDynamicStatusPillEnabled(enabled) }
    }

    fun setLiveTokenPillsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setLiveTokenPillsEnabled(enabled) }
    }

    fun setSwipeRowActionsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setSwipeRowActionsEnabled(enabled) }
    }

    fun setAutoWallpaperContrastEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setAutoWallpaperContrastEnabled(enabled) }
    }

    // ---- Power-User Tools (#2 Clipboard/Snippets, #3 Archive/ZIP/Dup, #4 Bangs, #5 Spaces, #7 Net/Ping/APK, #8 Sketch) ----

    fun launchBang(match: BangMatch) {
        viewModelScope.launch {
            repository.addHistory("!${match.entry.trigger} ${match.query}")
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(match.resolvedUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                getApplication<Application>().startActivity(intent)
            }.onFailure {
                showStatus("Bağlantı açılamadı: ${match.entry.label}", isError = true)
            }
            clearInput()
        }
    }

    fun saveCustomBang(trigger: String, label: String, urlTemplate: String): Boolean {
        val norm = BangEngine.normalizeTrigger(trigger)
        val cleanTemplate = urlTemplate.trim()
        if (norm.isBlank() || cleanTemplate.isBlank()) return false
        viewModelScope.launch {
            repository.preferencesStore.saveCustomBang(
                com.example.grammar.BangEntry(
                    trigger = norm,
                    label = label.trim().ifBlank { norm.uppercase(Locale.getDefault()) },
                    urlTemplate = cleanTemplate,
                    isBuiltIn = false
                )
            )
            showStatus("'!$norm' arama motoru kaydedildi.")
        }
        return true
    }

    fun deleteCustomBang(trigger: String) {
        viewModelScope.launch {
            repository.preferencesStore.deleteCustomBang(trigger)
        }
    }

    fun deleteClipboardHistoryItem(id: String) {
        viewModelScope.launch {
            repository.preferencesStore.deleteClipboardEntry(id)
        }
    }

    fun clearClipboardHistory() {
        viewModelScope.launch {
            repository.preferencesStore.clearClipboardHistory()
            showStatus("Pano geçmişi temizlendi.")
        }
    }

    fun saveSnippet(trigger: String, title: String, content: String): Boolean {
        val cleanTrig = trigger.trim().lowercase(Locale.getDefault()).replace(" ", "_")
        val cleanContent = content.trim()
        if (cleanTrig.isBlank() || cleanContent.isBlank()) return false
        viewModelScope.launch {
            repository.preferencesStore.saveSnippet(
                com.example.data.SnippetEntry(
                    trigger = cleanTrig,
                    title = title.trim().ifBlank { cleanTrig },
                    content = cleanContent
                )
            )
            showStatus("'$cleanTrig' şablonu kaydedildi.")
        }
        return true
    }

    fun pinTextAsSnippet(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val baseWord = ZarTokenizer.normalize(trimmed.split(Regex("\\s+")).firstOrNull().orEmpty())
            .filter { it.isLetterOrDigit() }
            .take(12)
            .ifBlank { "sablon" }
        val existing = _uiState.value.preferences.snippets.map { it.trigger }.toSet()
        var trig = baseWord
        var idx = 2
        while (trig in existing) {
            trig = "${baseWord}_$idx"
            idx++
        }
        saveSnippet(trig, trimmed.take(24), trimmed)
    }

    fun deleteSnippet(trigger: String) {
        viewModelScope.launch {
            repository.preferencesStore.deleteSnippet(trigger)
        }
    }

    fun switchWorkspace(spaceId: String) {
        viewModelScope.launch {
            val target = _uiState.value.preferences.workspaces.firstOrNull { it.id == spaceId } ?: return@launch
            repository.preferencesStore.switchWorkspace(spaceId)
            _uiState.update { it.copy(isWidgetEditMode = false, editingWidgetId = null) }
            showStatus("Çalışma alanı: ${target.name}")
        }
    }

    fun cycleWorkspace(step: Int = 1) {
        viewModelScope.launch {
            val next = repository.preferencesStore.cycleWorkspace(step) ?: return@launch
            _uiState.update { it.copy(isWidgetEditMode = false, editingWidgetId = null) }
            showStatus("Çalışma alanı: ${next.name}")
        }
    }

    fun openQuickSketch() {
        _uiState.update {
            it.copy(
                showQuickSketch = true,
                isQuickSketchMinimized = false,
                showHomeLongPressMenu = false
            )
        }
    }

    fun minimizeQuickSketch() {
        _uiState.update { it.copy(isQuickSketchMinimized = true) }
    }

    fun restoreQuickSketch() {
        _uiState.update { it.copy(showQuickSketch = true, isQuickSketchMinimized = false) }
    }

    fun dismissQuickSketch() {
        _uiState.update { it.copy(showQuickSketch = false, isQuickSketchMinimized = false) }
    }

    fun reportStatusFromOverlay(message: String, isError: Boolean) {
        showStatus(message, isError = isError)
    }

    fun openArchiveExplorer(file: SafFileItem) {
        archiveJob?.cancel()
        _uiState.update {
            it.copy(
                activeArchiveFile = file,
                archiveEntries = emptyList(),
                isLoadingArchive = true,
                fileActionMenuTarget = null
            )
        }
        archiveJob = viewModelScope.launch {
            FilePowerTools.inspectArchive(getApplication(), file).fold(
                onSuccess = { entries ->
                    _uiState.update { it.copy(archiveEntries = entries, isLoadingArchive = false) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(activeArchiveFile = null, isLoadingArchive = false) }
                    showStatus("Arşiv okunamadı: ${err.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun dismissArchiveExplorer() {
        archiveJob?.cancel()
        _uiState.update { it.copy(activeArchiveFile = null, archiveEntries = emptyList(), isLoadingArchive = false) }
    }

    fun extractArchiveEntry(entry: ArchiveEntryItem) {
        val archive = _uiState.value.activeArchiveFile ?: return
        viewModelScope.launch {
            FilePowerTools.extractSingleEntry(getApplication(), archive, entry.path).fold(
                onSuccess = { outFile ->
                    showStatus("Çıkarıldı: ${outFile.parentFile?.name}/${outFile.name}")
                    reindexFiles(_uiState.value.mountedFolders)
                },
                onFailure = { err ->
                    showStatus("Çıkarma hatası: ${err.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun extractAllArchive() {
        val archive = _uiState.value.activeArchiveFile ?: return
        viewModelScope.launch {
            FilePowerTools.extractAll(getApplication(), archive).fold(
                onSuccess = { (dir, count) ->
                    dismissArchiveExplorer()
                    showStatus("$count dosya çıkarıldı → Downloads/ZarExtracted/${dir.name}")
                    reindexFiles(_uiState.value.mountedFolders)
                },
                onFailure = { err ->
                    showStatus("Arşiv çıkarılamadı: ${err.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun zipAndShareFile(file: SafFileItem) {
        dismissFileHoldMenu()
        zipAndShareFiles(listOf(file), file.name.substringBeforeLast('.'))
    }

    fun zipAndShareFiles(files: List<SafFileItem>, archiveName: String) {
        viewModelScope.launch {
            showStatus("${files.size} dosya ZIP yapılıyor...")
            FilePowerTools.createZipFromFiles(getApplication(), archiveName, files).fold(
                onSuccess = { zipFile ->
                    FilePowerTools.shareCachedFile(getApplication(), zipFile, "application/zip", "ZIP Paylaş")
                    showStatus("ZIP hazırlandı: ${zipFile.name} (${SafFileItem.formatBytes(zipFile.length())})")
                },
                onFailure = { err ->
                    showStatus("ZIP oluşturulamadı: ${err.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun zipAndShareFolder(folder: FolderEntry) {
        viewModelScope.launch {
            showStatus("'${folder.name}' ZIP yapılıyor...")
            val localPath = folder.localPath
            val res = if (!localPath.isNullOrBlank()) {
                FilePowerTools.createZipFromLocalFolder(getApplication(), folder.name, localPath)
            } else {
                val collected = fileBridge.collectFilesInFolder(folder, maxFiles = 200)
                FilePowerTools.createZipFromFiles(getApplication(), folder.name, collected)
            }
            res.fold(
                onSuccess = { zipFile ->
                    FilePowerTools.shareCachedFile(getApplication(), zipFile, "application/zip", "ZIP Paylaş")
                    showStatus("ZIP hazır: ${zipFile.name} (${SafFileItem.formatBytes(zipFile.length())})")
                },
                onFailure = { err ->
                    showStatus("Klasör ZIP yapılamadı: ${err.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun zipCurrentFolder() {
        val current = _uiState.value.folderStack.lastOrNull() ?: return
        zipAndShareFolder(current)
    }

    fun scanDuplicateFiles() {
        duplicateScanJob?.cancel()
        val pool = if (_uiState.value.folderStack.isNotEmpty()) activeFolderFiles else indexedFiles
        if (pool.isEmpty()) {
            showStatus("Taranacak dosya yok. Önce SD veya klasör bağlayın.", isError = true)
            return
        }
        _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.DuplicatesCard(isScanning = true)) }
        duplicateScanJob = viewModelScope.launch {
            val groups = FilePowerTools.findDuplicateFiles(getApplication(), pool)
            _uiState.update {
                it.copy(feedbackCard = InlineFeedbackCard.DuplicatesCard(groups = groups, isScanning = false))
            }
        }
    }

    fun openNetworkDiagnostics() {
        val diag = NetworkAndApkTools.inspectNetwork(getApplication())
        _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.NetworkCard(diag)) }
    }

    fun runPing(host: String) {
        pingJob?.cancel()
        val target = host.trim().ifBlank { "1.1.1.1" }
        _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.PingCard(host = target, isRunning = true)) }
        pingJob = viewModelScope.launch {
            val report = NetworkAndApkTools.runPingProbe(target, count = 4)
            _uiState.update {
                it.copy(feedbackCard = InlineFeedbackCard.PingCard(host = target, report = report, isRunning = false))
            }
        }
    }

    fun exportApkByQuery(query: String) {
        val norm = ZarTokenizer.normalize(query)
        if (norm.isBlank()) {
            showStatus("Yedeklemek için uygulama adı yazın (ör. .apk whatsapp)")
            return
        }
        val exactPkg = installedApps.firstOrNull { it.packageName.equals(query.trim(), ignoreCase = true) }
        val target = exactPkg ?: installedApps.firstOrNull { it.normalizedLabel == norm }
            ?: installedApps.firstOrNull { it.normalizedLabel.startsWith(norm) }
            ?: installedApps.firstOrNull { it.normalizedLabel.contains(norm) }
        if (target == null) {
            showStatus("'$query' ile eşleşen yüklü uygulama bulunamadı.", isError = true)
            return
        }
        exportAppApk(target)
    }

    fun exportAppApk(app: InstalledApp) {
        viewModelScope.launch {
            showStatus("${app.label} APK dosyası hazırlanıyor...")
            NetworkAndApkTools.exportInstalledAppApk(getApplication(), app).fold(
                onSuccess = { res ->
                    FilePowerTools.shareCachedFile(
                        getApplication(),
                        res.file,
                        "application/vnd.android.package-archive",
                        "${res.appLabel} APK Paylaş"
                    )
                    val extra = if (res.savedToDownloads) " (Downloads/ZarAPKs kaydedildi)" else ""
                    showStatus("${res.file.name} paylaşıma hazır$extra")
                },
                onFailure = { err ->
                    showStatus("APK dışa aktarılamadı: ${err.localizedMessage}", isError = true)
                }
            )
        }
    }

    // ---- Home Screen Gestures (Configurable Repertoire) ----

    fun executeHomeGesture(trigger: HomeGestureTrigger, activity: Activity? = null) {
        val binding = _uiState.value.preferences.gestureConfig.bindingFor(trigger)
        when (binding.action) {
            HomeGestureAction.NONE -> Unit
            HomeGestureAction.LOCK_SCREEN -> lockScreenNow(activity)
            HomeGestureAction.NOTIFICATION_SHADE -> expandNotificationShade()
            HomeGestureAction.QUICK_SETTINGS -> expandQuickSettings()
            HomeGestureAction.DEVICE_STATUS -> executeRawCommand(".k.durum")
            HomeGestureAction.OPEN_PERMISSIONS -> executeRawCommand(".izin")
            HomeGestureAction.TOGGLE_TORCH -> {
                val next = !hardwareBridge.isTorchOn()
                toggleHardwareAction(HardwareToggleId.TORCH, next, activity)
            }
            HomeGestureAction.TOGGLE_DND -> {
                val next = !hardwareBridge.isDndEnabled()
                toggleHardwareAction(HardwareToggleId.DND, next, activity)
            }
            HomeGestureAction.TOGGLE_SILENT -> {
                val next = !hardwareBridge.isRingerMutedOrVibrate()
                toggleHardwareAction(HardwareToggleId.RINGER_SILENT, next, activity)
            }
            HomeGestureAction.TOGGLE_MEDIA_MUTE -> {
                val next = !hardwareBridge.isMediaMuted()
                toggleHardwareAction(HardwareToggleId.MEDIA_MUTE, next, activity)
            }
            HomeGestureAction.TOGGLE_AUTO_ROTATE -> {
                val next = !hardwareBridge.isAutoRotateEnabled()
                toggleHardwareAction(HardwareToggleId.AUTO_ROTATE, next, activity)
            }
            HomeGestureAction.MEDIA_PLAY_PAUSE -> {
                hardwareBridge.dispatchMedia(com.example.grammar.MediaActionFacet.TOGGLE)
                showStatus("Medya oynat / duraklat")
            }
            HomeGestureAction.OPEN_CAMERA -> {
                hardwareBridge.launchCamera(com.example.grammar.CameraActionFacet.PHOTO)
            }
            HomeGestureAction.VOICE_RECORD -> {
                hardwareBridge.launchCamera(com.example.grammar.CameraActionFacet.VOICE)
            }
            HomeGestureAction.FOCUS_SEARCH -> {
                _events.tryEmit(ZarUiEvent.FocusCommandCapsule)
            }
            HomeGestureAction.APP_DRAWER -> {
                openAppDrawer()
            }
            HomeGestureAction.OPEN_APPS -> {
                onInputChanged(".u ")
                _events.tryEmit(ZarUiEvent.FocusCommandCapsule)
            }
            HomeGestureAction.OPEN_FILES -> {
                onInputChanged(".d ")
                _events.tryEmit(ZarUiEvent.FocusCommandCapsule)
            }
            HomeGestureAction.OPEN_DOWNLOADS -> {
                onInputChanged(".d.new download")
                _events.tryEmit(ZarUiEvent.FocusCommandCapsule)
            }
            HomeGestureAction.OPEN_CONTACTS -> {
                onInputChanged(".c ")
                _events.tryEmit(ZarUiEvent.FocusCommandCapsule)
            }
            HomeGestureAction.OPEN_SETTINGS_EXPLORER -> {
                onInputChanged(".b ")
                _events.tryEmit(ZarUiEvent.FocusCommandCapsule)
            }
            HomeGestureAction.OPEN_STUDIO -> openStudio()
            HomeGestureAction.HOME_MENU -> openHomeLongPressMenu()
            HomeGestureAction.ADD_WIDGET -> openWidgetPicker()
            HomeGestureAction.CHANGE_WALLPAPER -> openWallpaperSheet()
            HomeGestureAction.TOGGLE_DARK_THEME -> {
                val nextDark = _uiState.value.preferences.themeMode != ZarThemeMode.DARK
                toggleHardwareAction(HardwareToggleId.DARK_THEME, nextDark, activity)
            }
            HomeGestureAction.CYCLE_SPACE -> {
                if (_uiState.value.preferences.workspacesEnabled) {
                    cycleWorkspace(1)
                } else {
                    showStatus("Çalışma alanları Stüdyo'dan kapatılmış.")
                }
            }
            HomeGestureAction.QUICK_SKETCH -> openQuickSketch()
            HomeGestureAction.OPEN_FIDGET -> openFidget()
            HomeGestureAction.CLIPBOARD_VAULT -> {
                _uiState.update { it.copy(feedbackCard = InlineFeedbackCard.ClipboardVaultCard(initialTab = 0)) }
            }
            HomeGestureAction.NETWORK_INFO -> openNetworkDiagnostics()
            HomeGestureAction.CUSTOM_COMMAND -> {
                val cmd = binding.customCommand.trim()
                if (cmd.isNotBlank()) {
                    executeRawCommand(cmd)
                } else {
                    showStatus("Özel komut atanmamış", isError = true)
                }
            }
        }
    }

    fun expandNotificationShade() {
        hardwareBridge.expandNotificationShade().onFailure {
            showStatus("Bildirim paneli açılamadı", isError = true)
        }
    }

    fun expandQuickSettings() {
        hardwareBridge.expandQuickSettingsPanel().onFailure {
            showStatus("Hızlı ayarlar açılamadı", isError = true)
        }
    }

    fun openHomeLongPressMenu() {
        _uiState.update { it.copy(showHomeLongPressMenu = true) }
    }

    fun dismissHomeLongPressMenu() {
        _uiState.update { it.copy(showHomeLongPressMenu = false) }
    }

    fun openGestureEditor(trigger: HomeGestureTrigger) {
        _uiState.update { it.copy(editingGestureTrigger = trigger) }
    }

    fun dismissGestureEditor() {
        _uiState.update { it.copy(editingGestureTrigger = null) }
    }

    fun setGestureBinding(trigger: HomeGestureTrigger, binding: GestureBinding, activity: Activity? = null) {
        viewModelScope.launch {
            repository.preferencesStore.setGestureBinding(trigger, binding)
            _uiState.update { it.copy(editingGestureTrigger = null) }
            if (binding.action == HomeGestureAction.LOCK_SCREEN && !permissionManager.isLockScreenAdminActive()) {
                requestCapability(ZarCapability.LOCK_SCREEN_ADMIN, activity)
            }
        }
    }

    fun resetGesturesToDefault() {
        viewModelScope.launch {
            repository.preferencesStore.resetGesturesToDefault()
            showStatus("Tüm ana ekran hareketleri varsayılanlara sıfırlandı.")
        }
    }

    // ---- Resizable Android AppWidgetHost Controls ----

    fun openWidgetPicker() {
        viewModelScope.launch {
            val available = withContext(Dispatchers.Default) { widgetController.listAvailableWidgets() }
            _uiState.update {
                it.copy(
                    showHomeLongPressMenu = false,
                    showWidgetPickerSheet = true,
                    availableWidgets = available
                )
            }
        }
    }

    fun dismissWidgetPicker() {
        _uiState.update { it.copy(showWidgetPickerSheet = false) }
    }

    fun requestAddWidget(info: AvailableWidgetInfo) {
        val nextOrder = (_uiState.value.preferences.homeWidgets.maxOfOrNull { it.orderIndex } ?: -1) + 1
        _uiState.update { it.copy(showWidgetPickerSheet = false) }
        when (val outcome = widgetController.allocateAndTryBind(
            providerFlatName = info.providerFlatName,
            label = info.widgetLabel,
            defaultHeightDp = info.defaultHeightDp,
            nextOrderIndex = nextOrder
        )) {
            is WidgetBindOutcome.BoundReady -> {
                addWidgetEntry(outcome.entry)
            }
            is WidgetBindOutcome.NeedsBindPermission -> {
                pendingWidgetPlacement = PendingWidgetPlacement(
                    appWidgetId = outcome.appWidgetId,
                    providerFlatName = info.providerFlatName,
                    label = outcome.label,
                    defaultHeightDp = outcome.defaultHeightDp
                )
                _events.tryEmit(ZarUiEvent.LaunchWidgetBind(outcome.appWidgetId, outcome.bindIntent))
            }
            is WidgetBindOutcome.NeedsConfigure -> {
                pendingWidgetPlacement = PendingWidgetPlacement(
                    appWidgetId = outcome.appWidgetId,
                    providerFlatName = info.providerFlatName,
                    label = outcome.label,
                    defaultHeightDp = outcome.defaultHeightDp
                )
                _events.tryEmit(ZarUiEvent.LaunchWidgetConfigure(outcome.appWidgetId))
            }
            is WidgetBindOutcome.Failed -> {
                showStatus(outcome.reason, isError = true)
            }
        }
    }

    fun onWidgetBindResult(resultCode: Int, appWidgetId: Int) {
        val pending = pendingWidgetPlacement
        if (resultCode != Activity.RESULT_OK || pending == null || pending.appWidgetId != appWidgetId) {
            if (appWidgetId > 0) widgetController.deleteWidgetId(appWidgetId)
            pendingWidgetPlacement = null
            return
        }
        val providerInfo = widgetController.getProviderInfo(appWidgetId)
        if (providerInfo?.configure != null) {
            _events.tryEmit(ZarUiEvent.LaunchWidgetConfigure(appWidgetId))
            return
        }
        finalizePendingWidget(pending)
    }

    fun onWidgetConfigureResult(resultCode: Int, appWidgetId: Int) {
        val pending = pendingWidgetPlacement
        if (resultCode != Activity.RESULT_OK || pending == null) {
            if (appWidgetId > 0) widgetController.deleteWidgetId(appWidgetId)
            pendingWidgetPlacement = null
            return
        }
        finalizePendingWidget(pending)
    }

    private fun finalizePendingWidget(pending: PendingWidgetPlacement) {
        val nextOrder = (_uiState.value.preferences.homeWidgets.maxOfOrNull { it.orderIndex } ?: -1) + 1
        pendingWidgetPlacement = null
        addWidgetEntry(
            HomeWidgetEntry(
                appWidgetId = pending.appWidgetId,
                providerFlatName = pending.providerFlatName,
                label = pending.label,
                heightDp = pending.defaultHeightDp,
                fullWidth = true,
                orderIndex = nextOrder
            )
        )
    }

    private fun addWidgetEntry(entry: HomeWidgetEntry) {
        viewModelScope.launch {
            val current = _uiState.value.preferences.homeWidgets
            repository.preferencesStore.setHomeWidgets(current + entry)
            _uiState.update {
                it.copy(
                    currentScreen = ZarScreen.HOME,
                    isWidgetEditMode = true,
                    editingWidgetId = entry.appWidgetId,
                    showWidgetPickerSheet = false,
                    showHomeLongPressMenu = false
                )
            }
        }
    }

    fun enterWidgetEdit(appWidgetId: Int) {
        _uiState.update {
            it.copy(
                currentScreen = ZarScreen.HOME,
                isWidgetEditMode = true,
                editingWidgetId = appWidgetId,
                showHomeLongPressMenu = false
            )
        }
    }

    fun toggleWidgetEditMode() {
        val current = _uiState.value
        if (current.isWidgetEditMode) {
            exitWidgetEditMode()
        } else {
            val firstId = current.preferences.homeWidgets.firstOrNull()?.appWidgetId
            _uiState.update {
                it.copy(
                    isWidgetEditMode = firstId != null,
                    editingWidgetId = firstId,
                    currentScreen = ZarScreen.HOME
                )
            }
        }
    }

    fun exitWidgetEditMode() {
        _uiState.update { it.copy(isWidgetEditMode = false, editingWidgetId = null) }
    }

    fun resizeHomeWidget(appWidgetId: Int, newHeightDp: Int) {
        viewModelScope.launch {
            val clamped = newHeightDp.coerceIn(HomeWidgetEntry.MIN_HEIGHT_DP, HomeWidgetEntry.MAX_HEIGHT_DP)
            val updated = _uiState.value.preferences.homeWidgets.map {
                if (it.appWidgetId == appWidgetId) it.copy(heightDp = clamped) else it
            }
            repository.preferencesStore.setHomeWidgets(updated)
        }
    }

    fun updateWidgetBounds(appWidgetId: Int, newHeightDp: Int, newWidthFraction: Float) {
        viewModelScope.launch {
            val clampedH = newHeightDp.coerceIn(HomeWidgetEntry.MIN_HEIGHT_DP, HomeWidgetEntry.MAX_HEIGHT_DP)
            val clampedW = newWidthFraction.coerceIn(HomeWidgetEntry.MIN_WIDTH_FRACTION, HomeWidgetEntry.MAX_WIDTH_FRACTION)
            val updated = _uiState.value.preferences.homeWidgets.map {
                if (it.appWidgetId == appWidgetId) {
                    it.copy(
                        heightDp = clampedH,
                        widthFraction = clampedW,
                        fullWidth = clampedW >= 0.92f
                    )
                } else it
            }
            repository.preferencesStore.setHomeWidgets(updated)
        }
    }

    fun toggleHomeWidgetWidth(appWidgetId: Int) {
        viewModelScope.launch {
            val updated = _uiState.value.preferences.homeWidgets.map {
                if (it.appWidgetId == appWidgetId) {
                    val nextFull = !it.fullWidth
                    it.copy(fullWidth = nextFull, widthFraction = if (nextFull) 1.0f else 0.56f)
                } else it
            }
            repository.preferencesStore.setHomeWidgets(updated)
        }
    }

    fun cycleWidgetFrameStyle(appWidgetId: Int) {
        viewModelScope.launch {
            val updated = _uiState.value.preferences.homeWidgets.map {
                if (it.appWidgetId == appWidgetId) it.copy(frameStyle = it.frameStyle.next()) else it
            }
            repository.preferencesStore.setHomeWidgets(updated)
        }
    }

    fun updateClockWidgetConfig(appWidgetId: Int, config: ClockWidgetConfig) {
        viewModelScope.launch {
            val updated = _uiState.value.preferences.homeWidgets.map {
                if (it.appWidgetId == appWidgetId) it.copy(clockConfig = config) else it
            }
            repository.preferencesStore.setHomeWidgets(updated)
        }
    }

    fun addBuiltInClockWidget() {
        val nextOrder = (_uiState.value.preferences.homeWidgets.maxOfOrNull { it.orderIndex } ?: -1) + 1
        addWidgetEntry(HomeWidgetEntry.createBuiltInClock(nextOrder))
    }

    fun addBuiltInWellbeingWidget() {
        val nextOrder = (_uiState.value.preferences.homeWidgets.maxOfOrNull { it.orderIndex } ?: -1) + 1
        addWidgetEntry(HomeWidgetEntry.createBuiltInWellbeing(nextOrder))
    }

    fun moveHomeWidget(appWidgetId: Int, delta: Int) {
        viewModelScope.launch {
            val list = _uiState.value.preferences.homeWidgets.sortedBy { it.orderIndex }.toMutableList()
            val idx = list.indexOfFirst { it.appWidgetId == appWidgetId }
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (idx >= 0 && target != idx) {
                val item = list.removeAt(idx)
                list.add(target, item)
                val reordered = list.mapIndexed { i, e -> e.copy(orderIndex = i) }
                repository.preferencesStore.setHomeWidgets(reordered)
            }
        }
    }

    fun removeHomeWidget(appWidgetId: Int) {
        viewModelScope.launch {
            if (appWidgetId > 0) widgetController.deleteWidgetId(appWidgetId)
            val remaining = _uiState.value.preferences.homeWidgets
                .filterNot { it.appWidgetId == appWidgetId }
                .mapIndexed { idx, e -> e.copy(orderIndex = idx) }
            repository.preferencesStore.setHomeWidgets(remaining)
            if (remaining.isEmpty() || _uiState.value.editingWidgetId == appWidgetId) {
                _uiState.update { it.copy(isWidgetEditMode = false, editingWidgetId = null) }
            }
        }
    }

    // ---- Wallpaper Studio Controls ----

    fun openWallpaperSheet() {
        _uiState.update { it.copy(showHomeLongPressMenu = false, showWallpaperSheet = true) }
    }

    fun dismissWallpaperSheet() {
        _uiState.update { it.copy(showWallpaperSheet = false) }
    }

    fun setWallpaperMode(mode: WallpaperMode) {
        viewModelScope.launch {
            val current = _uiState.value.preferences.wallpaperConfig
            repository.preferencesStore.setWallpaperConfig(current.copy(mode = mode))
        }
    }

    fun setWallpaperPreset(preset: WallpaperPreset) {
        viewModelScope.launch {
            val current = _uiState.value.preferences.wallpaperConfig
            repository.preferencesStore.setWallpaperConfig(
                current.copy(mode = WallpaperMode.PRESET_GRADIENT, preset = preset)
            )
        }
    }

    fun setWallpaperScrim(alpha: Float) {
        viewModelScope.launch {
            val current = _uiState.value.preferences.wallpaperConfig
            repository.preferencesStore.setWallpaperConfig(current.copy(scrimAlpha = alpha.coerceIn(0f, 0.72f)))
        }
    }

    fun triggerPickWallpaperPhoto() {
        _events.tryEmit(ZarUiEvent.LaunchWallpaperPhotoPicker)
    }

    fun onWallpaperPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            wallpaperHelper.importPickedPhoto(uri).fold(
                onSuccess = { path ->
                    val current = _uiState.value.preferences.wallpaperConfig
                    repository.preferencesStore.setWallpaperConfig(
                        current.copy(mode = WallpaperMode.CUSTOM_PHOTO, customImagePath = path)
                    )
                    showStatus("Özel duvar kağıdı uygulandı.")
                },
                onFailure = { e ->
                    showStatus("Fotoğraf yüklenemedi: ${e.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun applyWallpaperToSystem(target: SystemWallpaperTarget) {
        val wp = _uiState.value.preferences.wallpaperConfig
        viewModelScope.launch {
            val result = when (wp.mode) {
                WallpaperMode.CUSTOM_PHOTO -> {
                    val path = wp.customImagePath
                    if (path != null) wallpaperHelper.applyCustomPhotoAsSystemWallpaper(path, target)
                    else Result.failure(IllegalStateException("Önce galeriden fotoğraf seçin"))
                }
                else -> wallpaperHelper.applyPresetAsSystemWallpaper(wp.preset, target)
            }
            result.fold(
                onSuccess = { showStatus("Sistem duvar kağıdı güncellendi (${target.label}).") },
                onFailure = { e -> showStatus("Duvar kağıdı uygulanamadı: ${e.localizedMessage}", isError = true) }
            )
        }
    }

    fun openSystemWallpaperChooser() {
        runCatching {
            getApplication<Application>().startActivity(wallpaperHelper.createSystemWallpaperChooserIntent())
        }.onFailure {
            showStatus("Sistem duvar kağıdı seçici açılamadı", isError = true)
        }
    }

    // ---- Direct Local Storage / Download / Full SD Card Quick-Mount ----

    fun openStorageMountSheet() {
        viewModelScope.launch {
            val hasAll = permissionManager.isAllFilesAccessGranted()
            val options = withContext(Dispatchers.IO) { fileBridge.discoverQuickMountOptions() }
            _uiState.update {
                it.copy(
                    showHomeLongPressMenu = false,
                    showStorageMountSheet = true,
                    hasAllFilesAccess = hasAll,
                    storageMountOptions = options
                )
            }
        }
    }

    fun dismissStorageMountSheet() {
        _uiState.update { it.copy(showStorageMountSheet = false) }
    }

    fun mountLocalStorageOption(option: StorageMountOption) {
        viewModelScope.launch {
            val alreadyMounted = _uiState.value.mountedFolders.any { it.uri == option.mountUri }
            if (alreadyMounted) {
                repository.removeMountedFolder(option.mountUri)
                showStatus("'${option.label}' listeden kaldırıldı.")
            } else {
                repository.addMountedFolder(option.mountUri, option.label)
                showStatus("'${option.label}' doğrudan eklendi ve taranıyor.")
            }
        }
    }

    fun triggerExportJson() {
        _events.tryEmit(ZarUiEvent.LaunchExportJsonPicker)
    }

    fun triggerImportJson() {
        _events.tryEmit(ZarUiEvent.LaunchImportJsonPicker)
    }

    fun triggerMountFolder() {
        _events.tryEmit(ZarUiEvent.LaunchMountFolderPicker)
    }

    fun openDefaultLauncherChooser(activity: Activity? = null) {
        requestCapability(ZarCapability.DEFAULT_LAUNCHER, activity)
    }

    fun onExportUriSelected(uri: Uri) {
        viewModelScope.launch {
            backupManager.exportToUri(uri, repository).fold(
                onSuccess = { count ->
                    showStatus("Yedek dışa aktarıldı ($count öğe JSON olarak kaydedildi).")
                },
                onFailure = { e ->
                    showStatus("Dışa aktarma hatası: ${e.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun onImportUriSelected(uri: Uri) {
        viewModelScope.launch {
            backupManager.parseFromUri(uri).fold(
                onSuccess = { preview ->
                    _uiState.update { it.copy(backupImportPreview = preview) }
                },
                onFailure = { e ->
                    showStatus("Yedek okunamadı: ${e.localizedMessage}", isError = true)
                }
            )
        }
    }

    fun confirmImportBackup(replaceExisting: Boolean) {
        val preview = _uiState.value.backupImportPreview ?: return
        viewModelScope.launch {
            repository.applyBackup(preview.payload, replaceExisting)
            _uiState.update { it.copy(backupImportPreview = null) }
            showStatus(
                if (replaceExisting) "Yedek tam olarak yüklendi (${preview.commandCount} kısayol)."
                else "Yedek mevcut verilerle birleştirildi (${preview.commandCount} kısayol)."
            )
        }
    }

    fun dismissImportPreview() {
        _uiState.update { it.copy(backupImportPreview = null) }
    }

    fun showStatusMessage(msg: String, isError: Boolean = false) {
        showStatus(msg, isError)
    }

    private fun showStatus(msg: String, isError: Boolean = false) {
        _uiState.update {
            it.copy(feedbackCard = InlineFeedbackCard.StatusBanner(msg, isError = isError))
        }
    }

    override fun onCleared() {
        super.onCleared()
        suggestionJob?.cancel()
        reindexJob?.cancel()
        folderLoadJob?.cancel()
        creaturePreviewJob?.cancel()
        pingJob?.cancel()
        duplicateScanJob?.cancel()
        archiveJob?.cancel()
        previewLoadJob?.cancel()
        pdfPrefetchJob?.cancel()
        previewLoader.clearTransientCaches()
        widgetController.stopListening()
        wifiServer.destroy()
    }
}

package com.example.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.example.data.BackupImportPreview
import com.example.data.CommandHistoryEntity
import com.example.data.CustomCommandEntity
import com.example.data.MountedFolderEntity
import com.example.data.QuickNoteEntity
import com.example.data.SnippetEntry
import com.example.data.ZarPreferences
import com.example.grammar.BangMatch
import com.example.grammar.CalcResult
import com.example.grammar.CommandPlan
import com.example.grammar.ProactivePrediction
import com.example.grammar.SmartContextSuggestion
import com.example.preview.BackgroundMediaState
import com.example.preview.FilePreviewContent
import com.example.server.LocalShareSession
import com.example.system.AppShortcutAction
import com.example.system.ArchiveEntryItem
import com.example.system.AvailableWidgetInfo
import com.example.system.CapabilityAuditItem
import com.example.system.ContactEntry
import com.example.system.DeviceTelemetry
import com.example.system.DuplicateFileGroup
import com.example.system.FolderEntry
import com.example.system.HardwareToggleId
import com.example.system.HardwareToggleItem
import com.example.system.HomeGestureTrigger
import com.example.system.InstalledApp
import com.example.system.NetworkDiagnostics
import com.example.system.OsCreatureItem
import com.example.system.PermissionAuditSnapshot
import com.example.system.PingReport
import com.example.system.SafFileItem
import com.example.system.StorageMountOption

enum class ZarScreen { HOME, STUDIO, FIDGET }

@Immutable
sealed class UniversalMatch {
    abstract val id: String
    abstract val displayTitle: String
    abstract val score: Double
    abstract val isStartsWith: Boolean
    abstract val isFrequent: Boolean
    abstract val isNew: Boolean

    data class AppMatch(
        val app: InstalledApp,
        override val score: Double,
        override val isStartsWith: Boolean,
        override val isFrequent: Boolean,
        override val isNew: Boolean
    ) : UniversalMatch() {
        override val id: String = "app:${app.packageName}"
        override val displayTitle: String = app.label
    }

    data class ContactMatch(
        val contact: ContactEntry,
        override val score: Double,
        override val isStartsWith: Boolean,
        override val isFrequent: Boolean,
        override val isNew: Boolean
    ) : UniversalMatch() {
        override val id: String = "contact:${contact.id}"
        override val displayTitle: String = contact.displayName
    }

    data class MacroMatch(
        val command: CustomCommandEntity,
        override val score: Double,
        override val isStartsWith: Boolean,
        override val isFrequent: Boolean,
        override val isNew: Boolean
    ) : UniversalMatch() {
        override val id: String = "macro:${command.trigger}"
        override val displayTitle: String = command.trigger
    }

    data class ShortcutMatch(
        val appLabel: String,
        val shortcut: AppShortcutAction,
        override val score: Double,
        override val isStartsWith: Boolean,
        override val isFrequent: Boolean,
        override val isNew: Boolean
    ) : UniversalMatch() {
        override val id: String = "shortcut:${shortcut.packageName}:${shortcut.id}"
        override val displayTitle: String = "$appLabel · ${shortcut.shortLabel}"
    }

    data class HardwareToggleMatch(
        val toggle: HardwareToggleItem,
        override val score: Double,
        override val isStartsWith: Boolean,
        override val isFrequent: Boolean,
        override val isNew: Boolean
    ) : UniversalMatch() {
        override val id: String = "hw:${toggle.id.name}"
        override val displayTitle: String = toggle.title
    }

    data class SnippetMatch(
        val snippet: SnippetEntry,
        override val score: Double,
        override val isStartsWith: Boolean,
        override val isFrequent: Boolean,
        override val isNew: Boolean
    ) : UniversalMatch() {
        override val id: String = "snippet:${snippet.trigger}"
        override val displayTitle: String = snippet.title
    }
}

@Immutable
sealed class InlineFeedbackCard {
    data class StatusBanner(
        val message: String,
        val isError: Boolean = false,
        val actionLabel: String? = null,
        val actionCommand: String? = null
    ) : InlineFeedbackCard()

    data class TelemetryCard(val telemetry: DeviceTelemetry) : InlineFeedbackCard()

    data class QrCard(
        val title: String,
        val content: String,
        val bitmap: ImageBitmap
    ) : InlineFeedbackCard()

    data class NotesCard(val notes: List<QuickNoteEntity>) : InlineFeedbackCard()

    data class ClipboardCard(val text: String) : InlineFeedbackCard()

    data class HistoryCard(val items: List<CommandHistoryEntity>) : InlineFeedbackCard()

    data class PermissionsCard(val snapshot: PermissionAuditSnapshot) : InlineFeedbackCard()

    data class GrammarRulesCard(val rules: List<CustomCommandEntity>) : InlineFeedbackCard()

    data class ClipboardVaultCard(val initialTab: Int = 0) : InlineFeedbackCard()

    data class NetworkCard(val diagnostics: NetworkDiagnostics) : InlineFeedbackCard()

    data class PingCard(
        val host: String,
        val report: PingReport? = null,
        val isRunning: Boolean = true
    ) : InlineFeedbackCard()

    data object WorkspaceSwitcherCard : InlineFeedbackCard()

    data class DuplicatesCard(
        val groups: List<DuplicateFileGroup> = emptyList(),
        val isScanning: Boolean = true
    ) : InlineFeedbackCard()

    data object HelpCard : InlineFeedbackCard()
}

sealed class ZarUiEvent {
    data object RequestContactsPermission : ZarUiEvent()
    data object RequestCallPhonePermission : ZarUiEvent()
    data object RequestRoleHome : ZarUiEvent()
    data object OpenAppPermissionSettings : ZarUiEvent()
    data object OpenDndPolicySettings : ZarUiEvent()
    data object RequestAllFilesAccess : ZarUiEvent()
    data object RequestDeviceAdminLock : ZarUiEvent()
    data object RequestWriteSettings : ZarUiEvent()
    data object LaunchMountFolderPicker : ZarUiEvent()
    data object LaunchFilePicker : ZarUiEvent()
    data object LaunchPhotoPicker : ZarUiEvent()
    data object LaunchWallpaperPhotoPicker : ZarUiEvent()
    data object LaunchExportJsonPicker : ZarUiEvent()
    data object LaunchImportJsonPicker : ZarUiEvent()
    data object FocusCommandCapsule : ZarUiEvent()
    data class LaunchWidgetBind(val appWidgetId: Int, val bindIntent: android.content.Intent) : ZarUiEvent()
    data class LaunchWidgetConfigure(val appWidgetId: Int) : ZarUiEvent()
}

@Immutable
sealed class RenameDialogTarget {
    data class FileTarget(val file: SafFileItem) : RenameDialogTarget()
    data class FolderTarget(val folder: FolderEntry) : RenameDialogTarget()
}

@Immutable
data class ZarUiState(
    val currentScreen: ZarScreen = ZarScreen.HOME,
    val inputText: String = "",
    val commandPlan: CommandPlan? = null,
    val prediction: ProactivePrediction = ProactivePrediction("", null, emptyList(), emptyList()),
    val selectedIndex: Int = 0,
    val calcResult: CalcResult? = null,
    val bangMatch: BangMatch? = null,
    val smartContext: SmartContextSuggestion? = null,
    val universalMatches: List<UniversalMatch> = emptyList(),
    val fileMatches: List<SafFileItem> = emptyList(),
    val folderStack: List<FolderEntry> = emptyList(),
    val folderMatches: List<FolderEntry> = emptyList(),
    val copiedFile: SafFileItem? = null,
    val copiedFolder: FolderEntry? = null,
    val showCreateFolderDialog: Boolean = false,
    val renameDialogTarget: RenameDialogTarget? = null,
    val contactActionMatches: List<ContactEntry> = emptyList(),
    val osCreatureMatches: List<OsCreatureItem> = emptyList(),
    val isIndexingFiles: Boolean = false,
    val telemetry: DeviceTelemetry? = null,
    val feedbackCard: InlineFeedbackCard? = null,
    val wifiSession: LocalShareSession = LocalShareSession(),
    val activePreviewFile: SafFileItem? = null,
    val previewOriginYFraction: Float = 0.5f,
    val previewSiblings: List<SafFileItem> = emptyList(),
    val pinnedPreviewFile: SafFileItem? = null,
    val pinnedPreviewContent: FilePreviewContent? = null,
    val backgroundMedia: BackgroundMediaState = BackgroundMediaState(),
    val isIslandReachedDown: Boolean = false,
    val copyPulseNonce: Int = 0,
    val activeArchiveFile: SafFileItem? = null,
    val archiveEntries: List<ArchiveEntryItem> = emptyList(),
    val isLoadingArchive: Boolean = false,
    val showQuickSketch: Boolean = false,
    val isQuickSketchMinimized: Boolean = false,
    val activeCreaturePreview: OsCreatureItem? = null,
    val previewContent: FilePreviewContent = FilePreviewContent.Loading,
    val isPreviewFullScreen: Boolean = false,
    val fileActionMenuTarget: SafFileItem? = null,
    val moveDialogFile: SafFileItem? = null,
    val deleteConfirmFile: SafFileItem? = null,
    val backupImportPreview: BackupImportPreview? = null,
    val hasContactsPermission: Boolean = false,
    val hasAllFilesAccess: Boolean = false,
    val hardwareToggleStates: Map<HardwareToggleId, Boolean> = emptyMap(),
    val permissionAudit: PermissionAuditSnapshot = PermissionAuditSnapshot(),
    val pendingPermissionDialog: CapabilityAuditItem? = null,
    val showHomeLongPressMenu: Boolean = false,
    val showAppDrawer: Boolean = false,
    val isNumpadOpen: Boolean = false,
    val numpadDigits: String = "",
    val numpadMatches: List<ContactEntry> = emptyList(),
    val lastDialedNumber: String = "",
    val allInstalledApps: List<InstalledApp> = emptyList(),
    val favoriteApps: List<InstalledApp> = emptyList(),
    val clipboardSuggestion: SmartContextSuggestion? = null,
    val showWidgetPickerSheet: Boolean = false,
    val availableWidgets: List<AvailableWidgetInfo> = emptyList(),
    val isWidgetEditMode: Boolean = false,
    val editingWidgetId: Int? = null,
    val showWallpaperSheet: Boolean = false,
    val showStorageMountSheet: Boolean = false,
    val storageMountOptions: List<StorageMountOption> = emptyList(),
    val editingGestureTrigger: HomeGestureTrigger? = null,
    val mountedFolders: List<MountedFolderEntity> = emptyList(),
    val customCommands: List<CustomCommandEntity> = emptyList(),
    val quickNotes: List<QuickNoteEntity> = emptyList(),
    val recentHistory: List<CommandHistoryEntity> = emptyList(),
    val preferences: ZarPreferences = ZarPreferences(),
    val installedAppCount: Int = 0,
    val indexedFileCount: Int = 0,
    val contactCount: Int = 0
) {
    val copiedItemLabel: String?
        get() = copiedFile?.name ?: copiedFolder?.name
}

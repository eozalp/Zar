package com.example.data

import com.example.ui.theme.ZarThemeMode
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import kotlin.math.exp
import kotlin.math.ln

class ZarRepository(
    private val db: ZarDatabase,
    val preferencesStore: ZarPreferencesStore
) {
    val customCommands: Flow<List<CustomCommandEntity>> = db.customCommandDao().observeAll()
    val usageStats: Flow<List<UsageStatEntity>> = db.usageStatDao().observeAll()
    val mountedFolders: Flow<List<MountedFolderEntity>> = db.mountedFolderDao().observeAll()
    val quickNotes: Flow<List<QuickNoteEntity>> = db.quickNoteDao().observeAll()
    val recentHistory: Flow<List<CommandHistoryEntity>> = db.commandHistoryDao().observeRecent()
    val preferences: Flow<ZarPreferences> = preferencesStore.preferences

    suspend fun ensureStarterCommands() {
        val existing = db.customCommandDao().getAllOnce()
        if (existing.isEmpty()) {
            db.customCommandDao().upsertAll(
                listOf(
                    CustomCommandEntity(
                        trigger = "gece",
                        expansion = ".f.off ve .s.medya.15 ve .s.zil.sessiz",
                        description = "Feneri kapatır, sesi kısar ve sessize alır",
                        isPinned = true,
                        pinOrder = 1
                    ),
                    CustomCommandEntity(
                        trigger = "sabah",
                        expansion = ".s.zil.normal ve .s.medya.55",
                        description = "Normal zil profili ve günlük medya sesi",
                        isPinned = true,
                        pinOrder = 2
                    ),
                    CustomCommandEntity(
                        trigger = "yayin",
                        expansion = ".d.new .sun",
                        description = "En yeni dosyaları yerel Wi-Fi HTTPS'te açar",
                        isPinned = true,
                        pinOrder = 3
                    ),
                    CustomCommandEntity(
                        trigger = "rapor",
                        expansion = ".k.durum",
                        description = "Pil, RAM ve depolama telemetrisini gösterir",
                        isPinned = true,
                        pinOrder = 4
                    )
                )
            )
        }
    }

    suspend fun saveCustomCommand(command: CustomCommandEntity) {
        db.customCommandDao().upsert(command)
    }

    suspend fun deleteCustomCommand(trigger: String) {
        db.customCommandDao().deleteByTrigger(trigger)
    }

    suspend fun recordUsage(targetKey: String) {
        val now = System.currentTimeMillis()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val existing = db.usageStatDao().getByKey(targetKey)
        val updated = if (existing != null) {
            existing.copy(
                useCount = existing.useCount + 1,
                lastUsedAt = now,
                lastHourOfDay = hour
            )
        } else {
            UsageStatEntity(
                targetKey = targetKey,
                useCount = 1,
                lastUsedAt = now,
                firstSeenAt = now,
                lastHourOfDay = hour
            )
        }
        db.usageStatDao().upsert(updated)
    }

    suspend fun addHistory(commandText: String) {
        val trimmed = commandText.trim()
        if (trimmed.isBlank()) return
        db.commandHistoryDao().insert(CommandHistoryEntity(commandText = trimmed))
        db.commandHistoryDao().trimOld()
    }

    suspend fun addMountedFolder(uri: String, label: String) {
        db.mountedFolderDao().upsert(MountedFolderEntity(uri = uri, label = label))
    }

    suspend fun removeMountedFolder(uri: String) {
        db.mountedFolderDao().deleteByUri(uri)
    }

    suspend fun getMountedFoldersOnce(): List<MountedFolderEntity> = db.mountedFolderDao().getAllOnce()

    suspend fun addNote(content: String) {
        val trimmed = content.trim()
        if (trimmed.isNotBlank()) {
            db.quickNoteDao().insert(QuickNoteEntity(content = trimmed))
        }
    }

    suspend fun deleteNote(id: Long) {
        db.quickNoteDao().deleteById(id)
    }

    suspend fun getNotesOnce(): List<QuickNoteEntity> = db.quickNoteDao().getAllOnce()

    suspend fun buildBackupPayload(): ZarBackupPayload {
        val cmds = db.customCommandDao().getAllOnce().map {
            BackupCommandDto(it.trigger, it.expansion, it.description, it.isPinned, it.pinOrder)
        }
        val notes = db.quickNoteDao().getAllOnce().map {
            BackupNoteDto(it.content, it.createdAt)
        }
        val stats = db.usageStatDao().getAllOnce().map {
            BackupUsageDto(it.targetKey, it.useCount, it.lastUsedAt, it.firstSeenAt)
        }
        val prefs = preferencesStore.getOnce()
        return ZarBackupPayload(
            commands = cmds,
            notes = notes,
            usageStats = stats,
            preferences = BackupPreferencesDto(
                themeMode = prefs.themeMode.name,
                autoFocusKeyboard = prefs.autoFocusKeyboard,
                hapticFeedback = prefs.hapticFeedback,
                wifiPreferHttps = prefs.wifiPreferHttps,
                wifiRequirePin = prefs.wifiRequirePin,
                gestureBindingsEncoded = prefs.gestureConfig.encode(),
                wallpaperMode = prefs.wallpaperConfig.mode.name,
                wallpaperPreset = prefs.wallpaperConfig.preset.name,
                wallpaperScrimAlpha = prefs.wallpaperConfig.scrimAlpha
            )
        )
    }

    suspend fun applyBackup(payload: ZarBackupPayload, replaceExisting: Boolean) {
        if (replaceExisting) {
            db.customCommandDao().clearAll()
            db.quickNoteDao().clearAll()
            db.usageStatDao().clearAll()
        }
        if (payload.commands.isNotEmpty()) {
            db.customCommandDao().upsertAll(
                payload.commands.map {
                    CustomCommandEntity(
                        trigger = it.trigger,
                        expansion = it.expansion,
                        description = it.description,
                        isPinned = it.isPinned,
                        pinOrder = it.pinOrder
                    )
                }
            )
        }
        if (payload.notes.isNotEmpty()) {
            val existingContents = db.quickNoteDao().getAllOnce().map { it.content }.toSet()
            val toInsert = payload.notes
                .filter { replaceExisting || it.content !in existingContents }
                .map { QuickNoteEntity(content = it.content, createdAt = it.createdAt) }
            if (toInsert.isNotEmpty()) db.quickNoteDao().insertAll(toInsert)
        }
        if (payload.usageStats.isNotEmpty()) {
            db.usageStatDao().upsertAll(
                payload.usageStats.map {
                    UsageStatEntity(
                        targetKey = it.targetKey,
                        useCount = it.useCount,
                        lastUsedAt = it.lastUsedAt,
                        firstSeenAt = it.firstSeenAt
                    )
                }
            )
        }
        val mode = runCatching { ZarThemeMode.valueOf(payload.preferences.themeMode) }
            .getOrDefault(ZarThemeMode.LIGHT)
        val restoredGestures = com.example.system.HomeGestureConfig.decode(
            payload.preferences.gestureBindingsEncoded.takeIf { it.isNotBlank() }
        )
        val wpMode = runCatching { com.example.system.WallpaperMode.valueOf(payload.preferences.wallpaperMode) }
            .getOrDefault(com.example.system.WallpaperMode.CLEAN_CANVAS)
        val wpPreset = runCatching { com.example.system.WallpaperPreset.valueOf(payload.preferences.wallpaperPreset) }
            .getOrDefault(com.example.system.WallpaperPreset.NIGHT_OCEAN)
        preferencesStore.applyAll(
            ZarPreferences(
                themeMode = mode,
                autoFocusKeyboard = payload.preferences.autoFocusKeyboard,
                hapticFeedback = payload.preferences.hapticFeedback,
                wifiPreferHttps = payload.preferences.wifiPreferHttps,
                wifiRequirePin = payload.preferences.wifiRequirePin,
                gestureConfig = restoredGestures,
                wallpaperConfig = com.example.system.WallpaperConfig(
                    mode = wpMode,
                    preset = wpPreset,
                    scrimAlpha = payload.preferences.wallpaperScrimAlpha.coerceIn(0f, 0.75f)
                )
            )
        )
    }

    companion object {
        /**
         * Adaptive New + Frequent scoring (Scenario 1):
         * Combines logarithmic frequency, exponential recency decay, time-of-day affinity,
         * and a freshness boost for newly installed apps / newly interacted items.
         */
        fun computeAdaptiveScore(
            stat: UsageStatEntity?,
            installedAtMillis: Long = 0L,
            nowMillis: Long = System.currentTimeMillis(),
            currentHour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        ): Double {
            var score = 0.0
            if (stat != null) {
                val freqComponent = ln(1.0 + stat.useCount.toDouble()) * 22.0
                val hoursSinceUsed = ((nowMillis - stat.lastUsedAt).coerceAtLeast(0L)) / 3_600_000.0
                val recencyComponent = 30.0 * exp(-hoursSinceUsed / 36.0)
                val hourAffinity = if (stat.lastHourOfDay >= 0) {
                    val diff = kotlin.math.abs(currentHour - stat.lastHourOfDay)
                    val wrapped = minOf(diff, 24 - diff)
                    if (wrapped <= 2) 8.0 else 0.0
                } else 0.0
                score += freqComponent + recencyComponent + hourAffinity
            }
            // Freshness boost for newly installed apps (within last 7 days)
            if (installedAtMillis > 0L) {
                val daysSinceInstall = ((nowMillis - installedAtMillis).coerceAtLeast(0L)) / 86_400_000.0
                if (daysSinceInstall <= 7.0) {
                    score += 18.0 * (1.0 - daysSinceInstall / 7.0)
                }
            }
            return score
        }
    }
}

package com.example.data

import android.content.Context
import android.net.Uri
import com.example.ui.theme.ZarThemeMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BackupCommandDto(
    val trigger: String,
    val expansion: String,
    val description: String = "",
    val isPinned: Boolean = false,
    val pinOrder: Int = 0
)

data class BackupNoteDto(
    val content: String,
    val createdAt: Long
)

data class BackupUsageDto(
    val targetKey: String,
    val useCount: Int,
    val lastUsedAt: Long,
    val firstSeenAt: Long
)

data class BackupPreferencesDto(
    val themeMode: String = ZarThemeMode.LIGHT.name,
    val autoFocusKeyboard: Boolean = false,
    val hapticFeedback: Boolean = true,
    val wifiPreferHttps: Boolean = true,
    val wifiRequirePin: Boolean = false,
    val gestureBindingsEncoded: String = "",
    val wallpaperMode: String = "CLEAN_CANVAS",
    val wallpaperPreset: String = "NIGHT_OCEAN",
    val wallpaperScrimAlpha: Float = 0.28f
)

data class ZarBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val app: String = "Zar",
    val commands: List<BackupCommandDto> = emptyList(),
    val notes: List<BackupNoteDto> = emptyList(),
    val usageStats: List<BackupUsageDto> = emptyList(),
    val preferences: BackupPreferencesDto = BackupPreferencesDto()
)

data class BackupImportPreview(
    val payload: ZarBackupPayload,
    val commandCount: Int,
    val noteCount: Int,
    val statCount: Int,
    val exportedAt: Long
)

class ZarBackupManager(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(ZarBackupPayload::class.java).indent("  ")

    suspend fun exportToUri(uri: Uri, repository: ZarRepository): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = repository.buildBackupPayload()
            val json = adapter.toJson(payload)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(json.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Hedef dosya açılamadı")
            payload.commands.size + payload.notes.size
        }
    }

    suspend fun parseFromUri(uri: Uri): Result<BackupImportPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val rawJson = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8)
            } ?: error("Dosya okunamadı")

            val payload = adapter.fromJson(rawJson) ?: error("Geçersiz Zar yedek dosyası")
            BackupImportPreview(
                payload = payload,
                commandCount = payload.commands.size,
                noteCount = payload.notes.size,
                statCount = payload.usageStats.size,
                exportedAt = payload.exportedAt
            )
        }
    }
}

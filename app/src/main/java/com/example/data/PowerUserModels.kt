package com.example.data

import androidx.compose.runtime.Immutable
import com.example.grammar.ZarTokenizer
import com.example.system.HomeWidgetEntry
import com.example.system.WallpaperConfig
import com.example.system.WallpaperMode
import com.example.system.WallpaperPreset
import java.util.Base64

@Immutable
data class ClipboardVaultEntry(
    val id: String,
    val text: String,
    val timestampMs: Long
) {
    companion object {
        const val MAX_ITEMS = 20

        fun encodeList(items: List<ClipboardVaultEntry>): String {
            return items.take(MAX_ITEMS).joinToString("\n") { item ->
                val encoded = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(item.text.toByteArray(Charsets.UTF_8))
                "${item.id}|${item.timestampMs}|$encoded"
            }
        }

        fun decodeList(raw: String?): List<ClipboardVaultEntry> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.lineSequence().mapNotNull { line ->
                val parts = line.split("|", limit = 3)
                if (parts.size < 3) return@mapNotNull null
                val id = parts[0].trim()
                val ts = parts[1].toLongOrNull() ?: 0L
                val text = runCatching {
                    String(Base64.getUrlDecoder().decode(parts[2]), Charsets.UTF_8)
                }.getOrNull() ?: return@mapNotNull null
                if (id.isBlank() || text.isBlank()) null
                else ClipboardVaultEntry(id = id, text = text, timestampMs = ts)
            }.toList()
        }
    }
}

@Immutable
data class SnippetEntry(
    val trigger: String,
    val title: String,
    val content: String
) {
    val normalizedTrigger: String get() = ZarTokenizer.normalize(trigger)
    val normalizedTitle: String get() = ZarTokenizer.normalize(title)

    companion object {
        fun encodeList(items: List<SnippetEntry>): String {
            return items.joinToString("\n") { s ->
                val t = s.trigger.replace("|", " ").replace("\n", " ").trim()
                val titleEnc = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(s.title.toByteArray(Charsets.UTF_8))
                val contentEnc = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(s.content.toByteArray(Charsets.UTF_8))
                "$t|$titleEnc|$contentEnc"
            }
        }

        fun decodeList(raw: String?): List<SnippetEntry> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.lineSequence().mapNotNull { line ->
                val parts = line.split("|", limit = 3)
                if (parts.size < 3) return@mapNotNull null
                val trigger = parts[0].trim()
                val title = runCatching {
                    String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
                }.getOrNull().orEmpty()
                val content = runCatching {
                    String(Base64.getUrlDecoder().decode(parts[2]), Charsets.UTF_8)
                }.getOrNull().orEmpty()
                if (trigger.isBlank() || content.isBlank()) null
                else SnippetEntry(trigger = trigger, title = title.ifBlank { trigger }, content = content)
            }.toList()
        }
    }
}

@Immutable
data class WorkspaceSpace(
    val id: String,
    val name: String,
    val wallpaperConfig: WallpaperConfig = WallpaperConfig(),
    val homeWidgets: List<HomeWidgetEntry> = emptyList()
) {
    val normalizedName: String get() = ZarTokenizer.normalize(name)

    companion object {
        const val DEFAULT_HOME_ID = "ev"
        const val DEFAULT_WORK_ID = "is"
        const val DEFAULT_FOCUS_ID = "odak"

        fun defaultSpaces(
            initialWallpaper: WallpaperConfig = WallpaperConfig(),
            initialWidgets: List<HomeWidgetEntry> = emptyList()
        ): List<WorkspaceSpace> = listOf(
            WorkspaceSpace(
                id = DEFAULT_HOME_ID,
                name = "Ev",
                wallpaperConfig = initialWallpaper,
                homeWidgets = initialWidgets
            ),
            WorkspaceSpace(
                id = DEFAULT_WORK_ID,
                name = "İş",
                wallpaperConfig = WallpaperConfig(
                    mode = WallpaperMode.PRESET_GRADIENT,
                    preset = WallpaperPreset.NIGHT_OCEAN,
                    scrimAlpha = 0.24f
                ),
                homeWidgets = emptyList()
            ),
            WorkspaceSpace(
                id = DEFAULT_FOCUS_ID,
                name = "Odak",
                wallpaperConfig = WallpaperConfig(mode = WallpaperMode.CLEAN_CANVAS),
                homeWidgets = emptyList()
            )
        )

        fun encodeList(spaces: List<WorkspaceSpace>): String {
            return spaces.joinToString("\n") { sp ->
                val nameEnc = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(sp.name.toByteArray(Charsets.UTF_8))
                val wp = sp.wallpaperConfig
                val wpPathEnc = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(wp.customImagePath.orEmpty().toByteArray(Charsets.UTF_8))
                val widgetsEnc = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(HomeWidgetEntry.encodeList(sp.homeWidgets).toByteArray(Charsets.UTF_8))
                listOf(
                    sp.id,
                    nameEnc,
                    wp.mode.name,
                    wp.preset.name,
                    wp.scrimAlpha.toString(),
                    wpPathEnc,
                    widgetsEnc
                ).joinToString("|")
            }
        }

        fun decodeList(
            raw: String?,
            fallbackWallpaper: WallpaperConfig = WallpaperConfig(),
            fallbackWidgets: List<HomeWidgetEntry> = emptyList()
        ): List<WorkspaceSpace> {
            if (raw.isNullOrBlank()) return defaultSpaces(fallbackWallpaper, fallbackWidgets)
            val parsed = raw.lineSequence().mapNotNull { line ->
                val parts = line.split("|")
                if (parts.size < 7) return@mapNotNull null
                val id = parts[0].trim()
                if (id.isBlank()) return@mapNotNull null
                val name = runCatching {
                    String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
                }.getOrDefault(id)
                val wpMode = runCatching { WallpaperMode.valueOf(parts[2]) }.getOrDefault(WallpaperMode.CLEAN_CANVAS)
                val wpPreset = runCatching { WallpaperPreset.valueOf(parts[3]) }.getOrDefault(WallpaperPreset.NIGHT_OCEAN)
                val scrim = parts[4].toFloatOrNull()?.coerceIn(0f, 0.75f) ?: 0.28f
                val wpPath = runCatching {
                    String(Base64.getUrlDecoder().decode(parts[5]), Charsets.UTF_8)
                }.getOrNull()?.takeIf { it.isNotBlank() }
                val widgetsRaw = runCatching {
                    String(Base64.getUrlDecoder().decode(parts[6]), Charsets.UTF_8)
                }.getOrNull()
                WorkspaceSpace(
                    id = id,
                    name = name,
                    wallpaperConfig = WallpaperConfig(
                        mode = wpMode,
                        preset = wpPreset,
                        customImagePath = wpPath,
                        scrimAlpha = scrim
                    ),
                    homeWidgets = HomeWidgetEntry.decodeList(widgetsRaw)
                )
            }.toList()
            return parsed.ifEmpty { defaultSpaces(fallbackWallpaper, fallbackWidgets) }
        }
    }
}

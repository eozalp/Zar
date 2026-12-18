package com.example.grammar

import androidx.compose.runtime.Immutable
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

@Immutable
data class BangEntry(
    val trigger: String,
    val label: String,
    val urlTemplate: String,
    val isBuiltIn: Boolean = false
)

@Immutable
data class BangMatch(
    val entry: BangEntry,
    val query: String,
    val resolvedUrl: String
)

/**
 * Instant "Bang" search engine & deep-link resolver.
 * Supports both natural prefix (`yt lo-fi`, `gh compose`) and bang prefix (`!yt lo-fi`)
 * across built-in engines and user-defined URL templates (`{q}` placeholder).
 */
object BangEngine {

    val builtInBangs: List<BangEntry> = listOf(
        BangEntry("yt", "YouTube", "https://www.youtube.com/results?search_query={q}", true),
        BangEntry("tr", "Çeviri (TR)", "https://translate.google.com/?sl=auto&tl=tr&text={q}&op=translate", true),
        BangEntry("en", "Çeviri (EN)", "https://translate.google.com/?sl=auto&tl=en&text={q}&op=translate", true),
        BangEntry("gh", "GitHub", "https://github.com/search?q={q}", true),
        BangEntry("map", "Harita", "https://www.google.com/maps/search/?api=1&query={q}", true),
        BangEntry("play", "Play Store", "https://play.google.com/store/search?q={q}&c=apps", true),
        BangEntry("wiki", "Vikipedi", "https://tr.wikipedia.org/w/index.php?search={q}", true),
        BangEntry("amz", "Amazon", "https://www.amazon.com.tr/s?k={q}", true),
        BangEntry("imdb", "IMDb", "https://www.imdb.com/find/?q={q}", true),
        BangEntry("rd", "Reddit", "https://www.reddit.com/search/?q={q}", true),
        BangEntry("so", "StackOverflow", "https://stackoverflow.com/search?q={q}", true),
        BangEntry("sp", "Spotify", "https://open.spotify.com/search/{q}", true),
        BangEntry("g", "Google", "https://www.google.com/search?q={q}", true),
        BangEntry("ddg", "DuckDuckGo", "https://duckduckgo.com/?q={q}", true)
    )

    fun allBangs(customBangs: List<BangEntry>): List<BangEntry> {
        val customByKey = customBangs.associateBy { normalizeTrigger(it.trigger) }
        val mergedBuiltIns = builtInBangs.filterNot { normalizeTrigger(it.trigger) in customByKey }
        return customBangs + mergedBuiltIns
    }

    fun normalizeTrigger(raw: String): String =
        ZarTokenizer.normalize(raw.trim().removePrefix("!").removePrefix("."))
            .filter { it.isLetterOrDigit() || it == '_' || it == '-' }

    /**
     * Mobile-first instant search engine & deep-link resolver.
     * Supports prefix-free `<trigger> <query>` (e.g. `yt lo-fi`, `gh compose`, `td zarif`)
     * AND single-dot `.<trigger> <query>` (e.g. `.yt lo-fi`, `.td zarif`) so the user never
     * has to switch to the symbols layer for `!`. Requires a non-blank query after the trigger
     * so bare words like "tr" still search installed apps/contacts naturally.
     */
    fun resolve(
        rawInput: String,
        customBangs: List<BangEntry>,
        enabled: Boolean
    ): BangMatch? {
        if (!enabled) return null
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val firstSpace = trimmed.indexOf(' ')
        if (firstSpace <= 0) return null

        val headRaw = trimmed.substring(0, firstSpace)
        // Never hijack multi-dot Zar grammar chains like `.d.big` or `.g.harita`
        if (headRaw.count { it == '.' } > 1) return null

        val query = trimmed.substring(firstSpace + 1).trim()
        if (query.isBlank()) return null

        val trigger = normalizeTrigger(headRaw)
        if (trigger.isEmpty()) return null

        val matched = allBangs(customBangs).firstOrNull { normalizeTrigger(it.trigger) == trigger }
            ?: return null

        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val template = matched.urlTemplate.trim()
        val resolvedUrl = when {
            template.contains("{q}") -> template.replace("{q}", encoded)
            template.contains("%s") -> template.replace("%s", encoded)
            else -> "$template$encoded"
        }
        return BangMatch(
            entry = matched,
            query = query,
            resolvedUrl = resolvedUrl
        )
    }

    fun encodeCustomList(list: List<BangEntry>): String {
        return list.joinToString("\n") { b ->
            val t = normalizeTrigger(b.trigger)
            val l = b.label.replace("|", " ").replace("\n", " ").trim()
            val u = b.urlTemplate.replace("|", "%7C").replace("\n", "").trim()
            "$t|$l|$u"
        }
    }

    fun decodeCustomList(raw: String?): List<BangEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val parts = line.split("|", limit = 3)
            if (parts.size < 3) return@mapNotNull null
            val trigger = normalizeTrigger(parts[0])
            val label = parts[1].trim()
            val url = parts[2].trim()
            if (trigger.isBlank() || url.isBlank()) return@mapNotNull null
            BangEntry(
                trigger = trigger,
                label = label.ifBlank { trigger.uppercase() },
                urlTemplate = url,
                isBuiltIn = false
            )
        }.toList()
    }
}

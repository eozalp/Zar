package com.example.grammar

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import kotlin.math.abs

/**
 * High-speed, zero-allocation-friendly fuzzy & initials matcher for Zar Launcher:
 * - Exact / Prefix / Word-prefix / Substring
 * - Word Initials / CamelCase (e.g. "gm" -> "Google Maps", "wa" -> "WhatsApp")
 * - 1-character typo tolerance (Damerau-Levenshtein distance <= 1 for queries >= 4 chars)
 * - Span highlighting helper for Compose UI rows.
 */
object SmartSearchMatcher {

    enum class MatchKind(val baseScore: Double) {
        NONE(0.0),
        EXACT(210.0),
        STARTS_WITH(120.0),
        WORD_STARTS(88.0),
        INITIALS(76.0),
        CONTAINS(45.0),
        FUZZY_TYPO(34.0)
    }

    /**
     * Scores a normalized target label against a normalized query.
     * When [fuzzyEnabled] is false, restricts strictly to exact/prefix/word-prefix/contains.
     */
    fun match(
        rawLabel: String,
        normalizedLabel: String,
        normalizedQuery: String,
        fuzzyEnabled: Boolean
    ): MatchKind {
        if (normalizedQuery.isBlank() || normalizedLabel.isBlank()) return MatchKind.NONE
        if (normalizedLabel == normalizedQuery) return MatchKind.EXACT
        if (normalizedLabel.startsWith(normalizedQuery)) return MatchKind.STARTS_WITH

        val words = normalizedLabel.split(' ').filter { it.isNotEmpty() }
        if (words.any { it.startsWith(normalizedQuery) }) return MatchKind.WORD_STARTS
        if (normalizedLabel.contains(normalizedQuery)) return MatchKind.CONTAINS

        if (!fuzzyEnabled) return MatchKind.NONE

        // 1. Word-initials & CamelCase initials (e.g., "gm" -> Google Maps, "wa" -> WhatsApp, "ytm" -> YouTube Music)
        if (normalizedQuery.length in 2..6 && !normalizedQuery.contains(' ')) {
            val initials = extractInitials(rawLabel, words)
            if (initials.isNotEmpty() && initials.startsWith(normalizedQuery)) {
                return MatchKind.INITIALS
            }
        }

        // 2. Single-character typo / adjacent transposition tolerance for queries >= 4 chars
        if (normalizedQuery.length >= 4 && !normalizedQuery.contains(' ')) {
            val prefixWindow = normalizedLabel.take(normalizedQuery.length + 1)
            if (isWithinOneEdit(normalizedQuery, prefixWindow) ||
                (normalizedLabel.length >= normalizedQuery.length &&
                    isWithinOneEdit(normalizedQuery, normalizedLabel.take(normalizedQuery.length))) ||
                words.any { w -> w.length >= 4 && isWithinOneEdit(normalizedQuery, w.take(normalizedQuery.length + 1)) }
            ) {
                return MatchKind.FUZZY_TYPO
            }
        }

        return MatchKind.NONE
    }

    /**
     * Extracts normalized initials from multi-word names and CamelCase boundaries.
     * Examples: "Google Maps" -> "gm", "WhatsApp" -> "wa", "YouTube Music" -> "ytm".
     */
    fun extractInitials(rawLabel: String, normalizedWords: List<String> = emptyList()): String {
        val sb = StringBuilder(8)
        // Prefer CamelCase + word-start capitals from rawLabel
        var prevIsBoundary = true
        var prevIsLower = false
        for (ch in rawLabel) {
            if (!ch.isLetterOrDigit()) {
                prevIsBoundary = true
                prevIsLower = false
                continue
            }
            val isUpper = ch.isUpperCase()
            if (prevIsBoundary || (isUpper && prevIsLower)) {
                sb.append(ZarTokenizer.normalize(ch.toString()))
            }
            prevIsBoundary = false
            prevIsLower = ch.isLowerCase()
        }
        val camel = sb.toString()
        if (camel.length >= 2) return camel
        return normalizedWords.mapNotNull { it.firstOrNull() }.joinToString("")
    }

    /**
     * Fast Damerau-Levenshtein <= 1 check (substitution, insertion, deletion, or adjacent swap).
     */
    fun isWithinOneEdit(a: String, b: String): Boolean {
        val lenA = a.length
        val lenB = b.length
        if (abs(lenA - lenB) > 1) return false
        if (a == b) return true

        var i = 0
        var j = 0
        var edits = 0
        while (i < lenA && j < lenB) {
            if (a[i] == b[j]) {
                i++
                j++
            } else {
                edits++
                if (edits > 1) return false
                // Adjacent transposition (e.g. "whtas" vs "whats")
                if (i + 1 < lenA && j + 1 < lenB && a[i] == b[j + 1] && a[i + 1] == b[j]) {
                    i += 2
                    j += 2
                } else if (lenA > lenB) {
                    i++
                } else if (lenB > lenA) {
                    j++
                } else {
                    i++
                    j++
                }
            }
        }
        if (i < lenA || j < lenB) edits++
        return edits <= 1
    }

    /**
     * Builds an [AnnotatedString] highlighting matched characters (substring or initials)
     * in [highlightColor] + [FontWeight.Bold] for instant visual scanning.
     */
    fun highlightText(
        text: String,
        query: String,
        highlightColor: Color,
        enabled: Boolean
    ): AnnotatedString {
        if (!enabled || query.isBlank() || text.isBlank()) return AnnotatedString(text)
        val cleanQ = ZarTokenizer.normalize(query.trim())
        if (cleanQ.isBlank()) return AnnotatedString(text)

        // Build per-char normalized mapping to preserve original casing & Turkish diacritics
        val normChars = CharArray(text.length) { idx ->
            ZarTokenizer.normalize(text[idx].toString()).firstOrNull() ?: text[idx].lowercaseChar()
        }
        val normStr = String(normChars)

        // 1. Direct substring match
        val directIdx = normStr.indexOf(cleanQ)
        if (directIdx >= 0) {
            return buildAnnotatedString {
                append(text.substring(0, directIdx))
                withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold)) {
                    append(text.substring(directIdx, (directIdx + cleanQ.length).coerceAtMost(text.length)))
                }
                if (directIdx + cleanQ.length < text.length) {
                    append(text.substring(directIdx + cleanQ.length))
                }
            }
        }

        // 2. Highlight matched initials / sequential fuzzy chars
        val matchedIndices = HashSet<Int>()
        var qPos = 0
        var prevBoundary = true
        var prevLower = false
        for (i in text.indices) {
            val ch = text[i]
            val isBoundary = !ch.isLetterOrDigit()
            if (!isBoundary && qPos < cleanQ.length) {
                val isInitial = prevBoundary || (ch.isUpperCase() && prevLower)
                if (isInitial && normChars[i] == cleanQ[qPos]) {
                    matchedIndices.add(i)
                    qPos++
                }
            }
            prevBoundary = isBoundary
            prevLower = ch.isLowerCase()
        }

        if (matchedIndices.isEmpty() || qPos < cleanQ.length) return AnnotatedString(text)

        return buildAnnotatedString {
            for (i in text.indices) {
                if (i in matchedIndices) {
                    withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold)) {
                        append(text[i])
                    }
                } else {
                    append(text[i])
                }
            }
        }
    }
}

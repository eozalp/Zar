package com.example.grammar

enum class RawTokenKind {
    DOT_TOKEN,
    QUOTED_TEXT,
    GLOB_PATTERN,
    WORD,
    PIPE_SEPARATOR,
    CHAIN_SEPARATOR
}

data class RawToken(
    val text: String,
    val normalized: String,
    val kind: RawTokenKind,
    val startIndex: Int,
    val endIndex: Int
)

data class TokenizedInput(
    val raw: String,
    val tokens: List<RawToken>,
    val hasTrailingDot: Boolean,
    val hasTrailingSpace: Boolean,
    val activeDotPrefix: String?
)

object ZarTokenizer {

    fun normalize(input: String): String {
        return input.lowercase()
            .replace('ı', 'i')
            .replace('İ', 'i')
            .replace('ğ', 'g')
            .replace('ü', 'u')
            .replace('ş', 's')
            .replace('ö', 'o')
            .replace('ç', 'c')
    }

    fun tokenize(raw: String): TokenizedInput {
        val tokens = mutableListOf<RawToken>()
        val len = raw.length
        var i = 0

        while (i < len) {
            while (i < len && raw[i].isWhitespace()) i++
            if (i >= len) break

            val ch = raw[i]
            when {
                ch == '\'' || ch == '"' -> {
                    val quote = ch
                    val start = i
                    i++
                    val sb = StringBuilder()
                    while (i < len && raw[i] != quote) {
                        sb.append(raw[i])
                        i++
                    }
                    if (i < len && raw[i] == quote) i++
                    val content = sb.toString()
                    tokens.add(
                        RawToken(
                            text = content,
                            normalized = normalize(content),
                            kind = RawTokenKind.QUOTED_TEXT,
                            startIndex = start,
                            endIndex = i
                        )
                    )
                }

                ch == '>' || ch == '|' -> {
                    tokens.add(
                        RawToken(
                            text = ch.toString(),
                            normalized = ch.toString(),
                            kind = RawTokenKind.PIPE_SEPARATOR,
                            startIndex = i,
                            endIndex = i + 1
                        )
                    )
                    i++
                }

                ch == ';' -> {
                    tokens.add(
                        RawToken(
                            text = ";",
                            normalized = ";",
                            kind = RawTokenKind.CHAIN_SEPARATOR,
                            startIndex = i,
                            endIndex = i + 1
                        )
                    )
                    i++
                }

                ch == '.' -> {
                    val chunkStart = i
                    while (i < len && !raw[i].isWhitespace() && raw[i] != '>' && raw[i] != '|' && raw[i] != ';') {
                        i++
                    }
                    val chunk = raw.substring(chunkStart, i)
                    // Split composable dot chain: .d.big.az.new -> [".d", ".big", ".az", ".new"]
                    var segStart = 0
                    while (segStart < chunk.length) {
                        if (chunk[segStart] == '.') {
                            var segEnd = segStart + 1
                            while (segEnd < chunk.length && chunk[segEnd] != '.') {
                                segEnd++
                            }
                            val seg = chunk.substring(segStart, segEnd)
                            if (seg.length > 1) {
                                tokens.add(
                                    RawToken(
                                        text = seg,
                                        normalized = normalize(seg),
                                        kind = RawTokenKind.DOT_TOKEN,
                                        startIndex = chunkStart + segStart,
                                        endIndex = chunkStart + segEnd
                                    )
                                )
                            }
                            segStart = segEnd
                        } else {
                            segStart++
                        }
                    }
                }

                else -> {
                    val start = i
                    while (i < len && !raw[i].isWhitespace() && raw[i] != '>' && raw[i] != '|' && raw[i] != ';' && raw[i] != '\'' && raw[i] != '"') {
                        i++
                    }
                    val word = raw.substring(start, i)
                    val norm = normalize(word)
                    val kind = when {
                        norm == "ve" || norm == "sonra" || norm == "and" || norm == "then" -> RawTokenKind.CHAIN_SEPARATOR
                        word.startsWith("*.") || word.contains('*') -> RawTokenKind.GLOB_PATTERN
                        else -> RawTokenKind.WORD
                    }
                    tokens.add(
                        RawToken(
                            text = word,
                            normalized = norm,
                            kind = kind,
                            startIndex = start,
                            endIndex = i
                        )
                    )
                }
            }
        }

        val trimmedEnd = raw.trimEnd()
        val hasTrailingSpace = raw.isNotEmpty() && raw.last().isWhitespace()
        val hasTrailingDot = !hasTrailingSpace && trimmedEnd.endsWith(".")
        val activeDotPrefix = if (!hasTrailingSpace && !hasTrailingDot) {
            val lastToken = tokens.lastOrNull()
            if (lastToken != null && lastToken.kind == RawTokenKind.DOT_TOKEN && lastToken.endIndex == raw.length) {
                lastToken.normalized
            } else null
        } else null

        return TokenizedInput(
            raw = raw,
            tokens = tokens,
            hasTrailingDot = hasTrailingDot,
            hasTrailingSpace = hasTrailingSpace,
            activeDotPrefix = activeDotPrefix
        )
    }
}

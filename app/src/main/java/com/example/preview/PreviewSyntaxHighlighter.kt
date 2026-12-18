package com.example.preview

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/**
 * Lightweight, allocation-conscious single-line syntax highlighter & search-match highlighter
 * designed for 60/120fps LazyColumn code/text previews without heavy regex engines.
 */
object PreviewSyntaxHighlighter {

    private val codeKeywords = setOf(
        "fun", "val", "var", "class", "object", "interface", "data", "sealed", "enum",
        "return", "if", "else", "when", "for", "while", "try", "catch", "finally",
        "import", "package", "private", "public", "internal", "override", "suspend",
        "const", "true", "false", "null", "def", "from", "async", "await", "function",
        "let", "export", "default", "struct", "impl", "fn", "pub", "SELECT", "FROM", "WHERE"
    )

    private val codeExtensions = setOf(
        "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "json", "xml",
        "yaml", "yml", "sh", "sql", "c", "cpp", "h", "rs", "go", "html", "css", "gradle"
    )

    fun isCodeExtension(ext: String): Boolean = ext.lowercase() in codeExtensions

    fun highlightLine(
        line: String,
        extension: String,
        searchQuery: String,
        keywordColor: Color,
        stringColor: Color,
        commentColor: Color,
        numberColor: Color,
        matchBgColor: Color,
        matchFgColor: Color
    ): AnnotatedString {
        if (line.isEmpty()) return AnnotatedString("")
        val isCode = isCodeExtension(extension)
        val trimmedStart = line.trimStart()
        val isCommentLine = isCode && (
            trimmedStart.startsWith("//") ||
                trimmedStart.startsWith("#") ||
                trimmedStart.startsWith("/*") ||
                trimmedStart.startsWith("*") ||
                trimmedStart.startsWith("--")
            )

        return buildAnnotatedString {
            append(line)

            if (isCommentLine) {
                addStyle(SpanStyle(color = commentColor), 0, line.length)
            } else if (isCode) {
                var i = 0
                val n = line.length
                while (i < n) {
                    val ch = line[i]
                    when {
                        // Line comment tail
                        ch == '/' && i + 1 < n && line[i + 1] == '/' -> {
                            addStyle(SpanStyle(color = commentColor), i, n)
                            break
                        }
                        // Quoted string
                        ch == '"' || ch == '\'' -> {
                            val quote = ch
                            var j = i + 1
                            while (j < n) {
                                if (line[j] == '\\' && j + 1 < n) {
                                    j += 2
                                    continue
                                }
                                if (line[j] == quote) {
                                    j++
                                    break
                                }
                                j++
                            }
                            addStyle(SpanStyle(color = stringColor), i, j)
                            i = j
                        }
                        // Numbers
                        ch.isDigit() && (i == 0 || !line[i - 1].isLetterOrDigit()) -> {
                            var j = i + 1
                            while (j < n && (line[j].isDigit() || line[j] == '.' || line[j] == '_' || line[j] == 'x' || line[j] == 'f')) {
                                j++
                            }
                            addStyle(SpanStyle(color = numberColor), i, j)
                            i = j
                        }
                        // Identifier / Keyword
                        ch.isLetter() || ch == '_' -> {
                            var j = i + 1
                            while (j < n && (line[j].isLetterOrDigit() || line[j] == '_')) {
                                j++
                            }
                            val word = line.substring(i, j)
                            if (word in codeKeywords) {
                                addStyle(SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold), i, j)
                            }
                            i = j
                        }
                        else -> i++
                    }
                }
            }

            // Overlay in-file search query highlights on top
            if (searchQuery.isNotBlank()) {
                val lowerLine = line.lowercase()
                val lowerQ = searchQuery.lowercase()
                var start = 0
                while (start < lowerLine.length) {
                    val idx = lowerLine.indexOf(lowerQ, startIndex = start)
                    if (idx < 0) break
                    addStyle(
                        SpanStyle(
                            background = matchBgColor,
                            color = matchFgColor,
                            fontWeight = FontWeight.Bold
                        ),
                        idx,
                        (idx + lowerQ.length).coerceAtMost(line.length)
                    )
                    start = idx + lowerQ.length
                }
            }
        }
    }
}

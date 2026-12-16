package com.example.grammar

/**
 * A user-defined dot-grammar rule that extends Zar's command language while
 * strictly preserving commutativity, core token integrity, and termination.
 */
data class UserGrammarRule(
    val trigger: String,
    val expansion: String,
    val description: String = ""
) {
    val normalizedTrigger: String
        get() = ZarTokenizer.normalize(trigger.trim())
}

enum class GrammarRuleKind(val label: String, val summary: String) {
    COMPOSABLE_FACET(
        label = "Değişimli",
        summary = "Zincirin her yerinde sıradan bağımsız birleşir (.d.kural.az == .kural.az.d)"
    ),
    PARAMETERIZED_TEMPLATE(
        label = "Parametreli",
        summary = "Dinamik argüman alır (\$1, \$2, \$*)"
    ),
    MULTI_STEP_CHAIN(
        label = "Zincir",
        summary = "Birden fazla komutu sırayla çalıştırır"
    )
}

enum class ConsistencyRuleId {
    DOT_SYNTAX,
    NO_CORE_SHADOWING,
    ACYCLIC_GRAPH,
    VALID_TARGET_SEMANTICS,
    COMMUTATIVE_CLASSIFICATION
}

data class ConsistencyCheckItem(
    val id: ConsistencyRuleId,
    val title: String,
    val passed: Boolean,
    val detail: String
)

data class RuleValidationResult(
    val isValid: Boolean,
    val kind: GrammarRuleKind,
    val checks: List<ConsistencyCheckItem>,
    val resolvedBadges: List<IntentBadge>,
    val inferredDomain: CommandDomain,
    val errorSummary: String?
)

data class ExpandedCommand(
    val expandedText: String,
    val appliedTriggers: List<String>
)

data class StarterGrammarTemplate(
    val trigger: String,
    val expansion: String,
    val description: String
)

/**
 * Rules-of-Consistency User Grammar Expansion Engine.
 *
 * Enforces 5 strict invariants on user-created `.token` rules:
 * 1. Single-token dot syntax (`^\.[a-zçğıöşü0-9_-]{1,17}$`)
 * 2. Zero core-token shadowing (built-in commands can never be hijacked)
 * 3. Acyclic expansion DAG with bounded depth (<= 5)
 * 4. Valid target semantics (all referenced dot-tokens exist and resolve cleanly)
 * 5. Explicit commutativity/composition classification
 */
object UserGrammarEngine {

    const val MAX_EXPANSION_DEPTH = 5

    private val validTriggerRegex = Regex("""^\.[a-zçğıöşü0-9_-]{1,17}$""", RegexOption.IGNORE_CASE)
    private val placeholderRegex = Regex("""\$(\*|[1-9])""")
    private val metaRuleTokens = setOf(".kural", ".kurallar", ".rule", ".rules")

    val starterTemplates: List<StarterGrammarTemplate> = listOf(
        StarterGrammarTemplate(
            trigger = ".film",
            expansion = ".vid.big.size",
            description = "Büyük videoları boyuta göre sırala"
        ),
        StarterGrammarTemplate(
            trigger = ".güvenli",
            expansion = ".sun.https.pin",
            description = "PIN korumalı HTTPS Wi-Fi yayını"
        ),
        StarterGrammarTemplate(
            trigger = ".odak",
            expansion = ".f.off ve .s.zil.sessiz ve .s.medya.20",
            description = "Odak modu: fener kapat, zil sessiz, medya %20"
        ),
        StarterGrammarTemplate(
            trigger = ".annem",
            expansion = ".w Annem '\$*'",
            description = "Anneme hızlı WhatsApp mesajı"
        ),
        StarterGrammarTemplate(
            trigger = ".jira",
            expansion = ".g.url https://jira.example.com/browse/\$1",
            description = "Jira kayıt numarasını doğrudan aç"
        )
    )

    fun isDotGrammarTrigger(trigger: String): Boolean = trigger.trim().startsWith(".")

    fun hasPlaceholders(expansion: String): Boolean = placeholderRegex.containsMatchIn(expansion)

    fun classifyKind(expansion: String): GrammarRuleKind {
        val trimmed = expansion.trim()
        if (hasPlaceholders(trimmed)) return GrammarRuleKind.PARAMETERIZED_TEMPLATE
        val tokens = ZarTokenizer.tokenize(trimmed).tokens
        if (tokens.any { it.kind == RawTokenKind.CHAIN_SEPARATOR }) {
            return GrammarRuleKind.MULTI_STEP_CHAIN
        }
        return GrammarRuleKind.COMPOSABLE_FACET
    }

    /**
     * Validates a candidate `.token -> expansion` rule against all 5 Rules of Consistency.
     */
    fun validate(
        trigger: String,
        expansion: String,
        existingRules: List<UserGrammarRule>
    ): RuleValidationResult {
        val cleanTrigger = trigger.trim()
        val normTrigger = ZarTokenizer.normalize(cleanTrigger)
        val cleanExpansion = expansion.trim()
        val kind = classifyKind(cleanExpansion)
        val checks = mutableListOf<ConsistencyCheckItem>()

        // Rule 1: Single-token dot syntax
        val syntaxOk = validTriggerRegex.matches(cleanTrigger) && cleanTrigger.count { it == '.' } == 1
        checks += ConsistencyCheckItem(
            id = ConsistencyRuleId.DOT_SYNTAX,
            title = "Nokta Sözdizimi",
            passed = syntaxOk,
            detail = if (syntaxOk) {
                "'$cleanTrigger' geçerli tekil komut eki"
            } else {
                "Tek nokta ile başlamalı, 2-18 karakter, boşluksuz olmalı (örn. .film)"
            }
        )

        // Rule 2: No shadowing of built-in core tokens
        val shadowsCore = syntaxOk && CommutativeGrammar.isBuiltInDotToken(normTrigger)
        checks += ConsistencyCheckItem(
            id = ConsistencyRuleId.NO_CORE_SHADOWING,
            title = "Çekirdek Koruması",
            passed = syntaxOk && !shadowsCore,
            detail = when {
                !syntaxOk -> "Önce geçerli bir .ek adı girin"
                shadowsCore -> "'$cleanTrigger' Zar çekirdek komutudur, üzerine yazılamaz"
                else -> "Yerleşik komutlarla çakışma yok"
            }
        )

        // Build rule lookup excluding self (for editing existing rule cleanly)
        val otherRules = existingRules.filter { it.normalizedTrigger != normTrigger }
        val otherRulesByNorm = otherRules.associateBy { it.normalizedTrigger }

        // Rule 3: Acyclic dependency graph & bounded depth
        val cycleError = if (syntaxOk && cleanExpansion.isNotBlank()) {
            detectCycleOrDepthViolation(normTrigger, cleanExpansion, otherRulesByNorm)
        } else null
        val acyclicOk = syntaxOk && cleanExpansion.isNotBlank() && cycleError == null
        checks += ConsistencyCheckItem(
            id = ConsistencyRuleId.ACYCLIC_GRAPH,
            title = "Döngüsüz Zincir",
            passed = acyclicOk,
            detail = when {
                cleanExpansion.isBlank() -> "Genişleme ifadesi boş olamaz"
                cycleError != null -> cycleError
                else -> "Döngü yok (derinlik ≤ $MAX_EXPANSION_DEPTH)"
            }
        )

        // Rule 4: Valid target semantics & zero unknown dot tokens
        var resolvedBadges: List<IntentBadge> = emptyList()
        var inferredDomain = CommandDomain.UNIVERSAL
        val semanticsError: String? = if (cleanExpansion.isBlank()) {
            "Hedef komut zinciri yazın (örn. .vid.big.size)"
        } else {
            val probeInput = substituteDummyPlaceholders(cleanExpansion)
            val probeTokens = ZarTokenizer.tokenize(probeInput).tokens
            val unknownDot = probeTokens.firstOrNull { tok ->
                tok.kind == RawTokenKind.DOT_TOKEN &&
                    tok.normalized != normTrigger &&
                    !CommutativeGrammar.isBuiltInDotToken(tok.normalized) &&
                    tok.normalized !in otherRulesByNorm
            }
            if (unknownDot != null) {
                "Tanınmayan komut eki: ${unknownDot.text}"
            } else {
                val expanded = expandInput(probeInput, otherRules).expandedText
                val plan = CommutativeGrammar.parsePlan(expanded)
                val validStage = plan.stages.any { st ->
                    st.domain != CommandDomain.UNIVERSAL || st.pipeActions.isNotEmpty() || st.calcResult != null
                }
                if (!validStage) {
                    "En az bir geçerli Zar komutu, filtresi veya eylemi içermeli"
                } else {
                    inferredDomain = plan.primary.domain
                    resolvedBadges = plan.stages.flatMap { it.toBadges() }.distinctBy { it.label }
                    null
                }
            }
        }
        val semanticsOk = semanticsError == null
        checks += ConsistencyCheckItem(
            id = ConsistencyRuleId.VALID_TARGET_SEMANTICS,
            title = "Geçerli Hedef Anlamı",
            passed = semanticsOk,
            detail = semanticsError ?: "${inferredDomain.label} · ${resolvedBadges.size} anlamlı parça"
        )

        // Rule 5: Composition & commutativity consistency
        val compositionOk = semanticsOk && acyclicOk
        val compositionDetail = when {
            !compositionOk -> "Hedef anlam doğrulandıktan sonra sınıf belirlenir"
            kind == GrammarRuleKind.COMPOSABLE_FACET -> "Sıradan bağımsız birleşir: .d$cleanTrigger == ${cleanTrigger}.d"
            kind == GrammarRuleKind.PARAMETERIZED_TEMPLATE -> "Argümanlı şablon: $cleanTrigger <argüman>"
            else -> "Çok adımlı sıralı makro zinciri"
        }
        checks += ConsistencyCheckItem(
            id = ConsistencyRuleId.COMMUTATIVE_CLASSIFICATION,
            title = "Bileşim Tutarlılığı (${kind.label})",
            passed = compositionOk,
            detail = compositionDetail
        )

        val allPassed = checks.all { it.passed }
        val firstError = checks.firstOrNull { !it.passed }?.let { "${it.title}: ${it.detail}" }

        return RuleValidationResult(
            isValid = allPassed,
            kind = kind,
            checks = checks,
            resolvedBadges = resolvedBadges,
            inferredDomain = inferredDomain,
            errorSummary = firstError
        )
    }

    /**
     * Expands user-defined `.token` rules inside `rawInput` before commutative parsing.
     * Skips meta-commands (`.kural` / `.rule`) so rule definitions and deletions stay intact.
     */
    fun expandInput(
        rawInput: String,
        rules: List<UserGrammarRule>
    ): ExpandedCommand {
        if (rawInput.isBlank() || rules.isEmpty()) {
            return ExpandedCommand(rawInput, emptyList())
        }

        val ruleMap = rules
            .filter { isDotGrammarTrigger(it.trigger) && it.expansion.isNotBlank() }
            .associateBy { it.normalizedTrigger }
        if (ruleMap.isEmpty()) {
            return ExpandedCommand(rawInput, emptyList())
        }

        val initialTokenized = ZarTokenizer.tokenize(rawInput)
        // Do not expand user rules while defining, listing, or deleting rules via .kural / .rule
        if (initialTokenized.tokens.any { it.kind == RawTokenKind.DOT_TOKEN && it.normalized in metaRuleTokens }) {
            return ExpandedCommand(rawInput, emptyList())
        }

        var current = rawInput
        val applied = linkedSetOf<String>()

        repeat(MAX_EXPANSION_DEPTH) {
            val tokenized = ZarTokenizer.tokenize(current)
            val matchIndex = tokenized.tokens.indexOfFirst { tok ->
                tok.kind == RawTokenKind.DOT_TOKEN && tok.normalized in ruleMap
            }
            if (matchIndex == -1) return ExpandedCommand(current, applied.toList())

            val matchedToken = tokenized.tokens[matchIndex]
            val rule = ruleMap[matchedToken.normalized] ?: return ExpandedCommand(current, applied.toList())
            applied.add(rule.trigger.trim())

            current = if (hasPlaceholders(rule.expansion)) {
                expandParameterizedOccurrence(current, tokenized, matchIndex, rule)
            } else {
                spliceSimpleOccurrence(current, matchedToken, rule.expansion)
            }
        }

        return ExpandedCommand(current, applied.toList())
    }

    /**
     * Infers the primary domain of a saved user rule so autocomplete can show it in context.
     */
    fun inferRuleDomain(rule: UserGrammarRule, allRules: List<UserGrammarRule>): CommandDomain {
        val probe = substituteDummyPlaceholders(rule.expansion)
        val expanded = expandInput(probe, allRules.filter { it.normalizedTrigger != rule.normalizedTrigger }).expandedText
        return CommutativeGrammar.parsePlan(expanded).primary.domain
    }

    private fun spliceSimpleOccurrence(
        source: String,
        token: RawToken,
        expansion: String
    ): String {
        val before = source.substring(0, token.startIndex)
        val after = source.substring(token.endIndex)
        val leftSpace = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
        val rightSpace = if (after.isNotEmpty() && !after.first().isWhitespace() && after.first() != '.') " " else ""
        // If `after` starts with '.' (like `.film.az`), separate cleanly unless it's a lone trailing dot `.film.`
        val finalRightSpace = if (after == ".") "" else if (after.startsWith(".")) " " else rightSpace
        return "$before$leftSpace${expansion.trim()}$finalRightSpace$after"
    }

    private fun expandParameterizedOccurrence(
        source: String,
        tokenized: TokenizedInput,
        matchIndex: Int,
        rule: UserGrammarRule
    ): String {
        val tokens = tokenized.tokens
        val matchedToken = tokens[matchIndex]

        // Collect trailing argument tokens within the same stage (stop at chain/pipe separator or another dot-token)
        val argIndices = mutableListOf<Int>()
        for (i in (matchIndex + 1) until tokens.size) {
            val t = tokens[i]
            if (t.kind == RawTokenKind.CHAIN_SEPARATOR || t.kind == RawTokenKind.PIPE_SEPARATOR || t.kind == RawTokenKind.DOT_TOKEN) {
                break
            }
            argIndices.add(i)
        }

        val argValues = argIndices.map { tokens[it].text }
        val instantiated = instantiateTemplate(rule.expansion.trim(), argValues)

        val replaceStart = matchedToken.startIndex
        val replaceEnd = if (argIndices.isNotEmpty()) tokens[argIndices.last()].endIndex else matchedToken.endIndex
        val before = source.substring(0, replaceStart)
        val after = source.substring(replaceEnd)
        val leftSpace = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
        val rightSpace = if (after.isNotEmpty() && !after.first().isWhitespace() && after != ".") " " else ""
        return "$before$leftSpace$instantiated$rightSpace$after"
    }

    private fun instantiateTemplate(template: String, args: List<String>): String {
        val joinedAll = args.joinToString(" ").trim()
        return placeholderRegex.replace(template) { m ->
            val key = m.groupValues[1]
            if (key == "*") {
                joinedAll
            } else {
                val idx = (key.toIntOrNull() ?: 1) - 1
                args.getOrElse(idx) { "" }
            }
        }.trim()
    }

    private fun substituteDummyPlaceholders(expansion: String): String {
        return placeholderRegex.replace(expansion) { m ->
            if (m.groupValues[1] == "*") "ornek" else "ornek${m.groupValues[1]}"
        }
    }

    private fun detectCycleOrDepthViolation(
        rootNorm: String,
        rootExpansion: String,
        otherRulesByNorm: Map<String, UserGrammarRule>
    ): String? {
        fun extractRuleRefs(text: String): List<String> {
            return ZarTokenizer.tokenize(substituteDummyPlaceholders(text)).tokens
                .filter { it.kind == RawTokenKind.DOT_TOKEN }
                .map { it.normalized }
        }

        fun dfs(currentNorm: String, currentExp: String, path: List<String>): String? {
            if (path.size > MAX_EXPANSION_DEPTH) {
                return "Zincir derinliği en fazla $MAX_EXPANSION_DEPTH olabilir"
            }
            for (ref in extractRuleRefs(currentExp)) {
                if (ref == rootNorm || ref in path) {
                    val cycleChain = (path + ref).joinToString(" → ")
                    return "Döngüsel kural tespit edildi: $cycleChain"
                }
                val nextRule = otherRulesByNorm[ref]
                if (nextRule != null) {
                    val err = dfs(ref, nextRule.expansion, path + ref)
                    if (err != null) return err
                }
            }
            return null
        }

        return dfs(rootNorm, rootExpansion, listOf(rootNorm))
    }

    /**
     * Parses inline `.kural` / `.rule` CLI commands:
     * - `.kural` / `.kurallar` / `.kural.liste` -> ListRules
     * - `.kural.sil .film` / `.rule.delete .film` -> DeleteRule(".film")
     * - `.kural .film '.vid.big.size'` / `.kural .film .vid.big.size` -> CreateRule(".film", ".vid.big.size")
     */
    fun parseRuleCliCommand(raw: String): RuleCliAction {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return RuleCliAction.ListRules

        val headEnd = trimmed.indexOfFirst { it.isWhitespace() }.let { if (it == -1) trimmed.length else it }
        val head = trimmed.substring(0, headEnd)
        val headTokens = ZarTokenizer.tokenize(head).tokens.map { it.normalized }.toSet()
        val rest = trimmed.substring(headEnd).trim()

        val isDelete = headTokens.any { it in setOf(".sil", ".delete", ".rm") }
        val isList = headTokens.any { it in setOf(".liste", ".list") }

        if (isList || (rest.isBlank() && !isDelete)) {
            return RuleCliAction.ListRules
        }

        if (isDelete) {
            if (rest.isBlank()) {
                return RuleCliAction.InvalidUsage("Silmek için kural adı yazın: .kural.sil .film")
            }
            val firstArg = rest.split(Regex("\\s+")).first().trim('\'', '"')
            val normalizedTarget = if (firstArg.startsWith(".")) firstArg else ".$firstArg"
            return RuleCliAction.DeleteRule(normalizedTarget)
        }

        // Create: <trigger> <expansion> [optional quoted description]
        val trigEnd = rest.indexOfFirst { it.isWhitespace() }.let { if (it == -1) rest.length else it }
        val trigger = rest.substring(0, trigEnd).trim('\'', '"')
        val afterTrig = rest.substring(trigEnd).trim()
        if (afterTrig.isBlank()) {
            return RuleCliAction.InvalidUsage("Kullanım: .kural .film '.vid.big.size' veya .kural.sil .film")
        }

        val (expansion, description) = if (afterTrig.first() == '\'' || afterTrig.first() == '"') {
            val quote = afterTrig.first()
            val closeIdx = afterTrig.indexOf(quote, startIndex = 1)
            if (closeIdx > 0) {
                val exp = afterTrig.substring(1, closeIdx).trim()
                val desc = afterTrig.substring(closeIdx + 1).trim().trim('\'', '"')
                exp to desc
            } else {
                afterTrig.removePrefix(quote.toString()).trim() to ""
            }
        } else {
            afterTrig to ""
        }

        if (expansion.isBlank()) {
            return RuleCliAction.InvalidUsage("Genişleme ifadesi boş olamaz: .kural $trigger '.vid.big.size'")
        }
        return RuleCliAction.CreateRule(trigger = trigger, expansion = expansion, description = description)
    }
}

sealed class RuleCliAction {
    data object ListRules : RuleCliAction()
    data class DeleteRule(val trigger: String) : RuleCliAction()
    data class CreateRule(
        val trigger: String,
        val expansion: String,
        val description: String = ""
    ) : RuleCliAction()
    data class InvalidUsage(val hint: String) : RuleCliAction()
}


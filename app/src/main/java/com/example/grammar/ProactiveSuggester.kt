package com.example.grammar

import androidx.compose.runtime.Immutable

@Immutable
data class TokenChip(
    val insertText: String,
    val displayLabel: String,
    val hint: String = "",
    val isPipe: Boolean = false,
    val replacesActiveToken: Boolean = false
)

@Immutable
data class ProactivePrediction(
    val ghostSuffix: String,
    val acceptCompletionText: String?,
    val nextTokenChips: List<TokenChip>,
    val intentBadges: List<IntentBadge>
)

object ProactiveSuggester {

    private val rootDomainChips = listOf(
        TokenChip(".d", ".d Dosya"),
        TokenChip(".f.on", ".f.on Fener"),
        TokenChip(".c ", ".c Kişiler"),
        TokenChip(".m ", ".m Mesaj"),
        TokenChip(".w ", ".w WhatsApp"),
        TokenChip(".tg ", ".tg Telegram"),
        TokenChip(".a ", ".a Ara"),
        TokenChip(".e ", ".e E-posta"),
        TokenChip(".i", ".i Intent"),
        TokenChip(".b", ".b Ayarlar"),
        TokenChip(".s", ".s Ses"),
        TokenChip(".cam", ".cam Kamera"),
        TokenChip(".p", ".p Medya"),
        TokenChip(".z", ".z Zaman"),
        TokenChip(".g ", ".g Web"),
        TokenChip(".u", ".u Uygulama"),
        TokenChip(".n ", ".n Not"),
        TokenChip(".pano", ".pano Pano"),
        TokenChip(".qr ", ".qr QR"),
        TokenChip(".k", ".k Sistem"),
        TokenChip(".izin", ".izin İzinler"),
        TokenChip(".kural", ".kural Kurallar"),
        TokenChip(".yardım", ".yardım")
    )

    fun predict(
        rawInput: String,
        plan: CommandPlan,
        topUniversalSuggestionLabel: String? = null,
        topContactName: String? = null,
        usageBoosts: Map<String, Double> = emptyMap(),
        userGrammarRules: List<UserGrammarRule> = emptyList()
    ): ProactivePrediction {
        val intent = plan.primary
        val tokenized = plan.tokenized
        val badges = buildList {
            if (plan.appliedUserRules.isNotEmpty()) {
                plan.appliedUserRules.forEach { trig ->
                    add(IntentBadge("✦ $trig", BadgeRole.MODIFIER))
                }
            }
            addAll(intent.toBadges())
        }

        val userRuleChips = userGrammarRules
            .filter { UserGrammarEngine.isDotGrammarTrigger(it.trigger) }
            .map { rule ->
                val isParam = UserGrammarEngine.hasPlaceholders(rule.expansion)
                val insert = if (isParam) "${rule.trigger.trim()} " else rule.trigger.trim()
                val label = if (rule.description.isNotBlank()) {
                    "${rule.trigger.trim()} · ${rule.description.take(14)}"
                } else {
                    "✦ ${rule.trigger.trim()}"
                }
                TokenChip(
                    insertText = insert,
                    displayLabel = label,
                    hint = rule.expansion
                )
            }

        // Zero-state: ZERO ribbon noise! Keep the home screen completely calm.
        if (rawInput.isBlank()) {
            return ProactivePrediction(
                ghostSuffix = "",
                acceptCompletionText = null,
                nextTokenChips = emptyList(),
                intentBadges = emptyList()
            )
        }

        // Just typed "." -> glide in clean domain options + user grammar tokens ordered by frecency
        if (rawInput.trim() == ".") {
            val combinedRoot = (userRuleChips + rootDomainChips)
                .distinctBy { ZarTokenizer.normalize(it.insertText.trim()) }
            val sorted = combinedRoot.sortedByDescending {
                val key = it.insertText.trim()
                (usageBoosts["cmd:$key"] ?: 0.0) + (usageBoosts["macro:$key"] ?: 0.0)
            }.map { it.copy(replacesActiveToken = true) }
            val top = sorted.first()
            return ProactivePrediction(
                ghostSuffix = top.insertText.removePrefix("."),
                acceptCompletionText = top.insertText,
                nextTokenChips = sorted.take(14),
                intentBadges = emptyList()
            )
        }

        // Universal search mode (no dot prefix)
        if (!intent.isCommandMode) {
            if (intent.calcResult != null) {
                val calcPipes = listOf(
                    TokenChip(" .kopyala", "Kopyala", isPipe = true),
                    TokenChip(" .m ", "Mesajla", isPipe = true),
                    TokenChip(" .w ", "WhatsApp", isPipe = true),
                    TokenChip(" .tg ", "Telegram", isPipe = true),
                    TokenChip(" .qr", "QR", isPipe = true),
                    TokenChip(" .n", "Nota ekle", isPipe = true)
                )
                return ProactivePrediction(
                    ghostSuffix = "",
                    acceptCompletionText = "${rawInput.trimEnd()} .kopyala",
                    nextTokenChips = calcPipes,
                    intentBadges = emptyList()
                )
            }

            // Silent inline ghost completion for top matching app/contact; NO redundant ribbon clutter!
            val trimmed = rawInput.trim()
            val ghost = if (topUniversalSuggestionLabel != null &&
                ZarTokenizer.normalize(topUniversalSuggestionLabel).startsWith(ZarTokenizer.normalize(trimmed)) &&
                topUniversalSuggestionLabel.length > trimmed.length
            ) {
                topUniversalSuggestionLabel.substring(trimmed.length)
            } else ""

            return ProactivePrediction(
                ghostSuffix = ghost,
                acceptCompletionText = if (ghost.isNotEmpty()) rawInput + ghost else topUniversalSuggestionLabel,
                nextTokenChips = emptyList(),
                intentBadges = emptyList()
            )
        }

        // Command mode: context-aware next tokens + domain-compatible user grammar tokens
        val domainUserChips = userGrammarRules
            .filter { rule ->
                UserGrammarEngine.isDotGrammarTrigger(rule.trigger) &&
                    !UserGrammarEngine.hasPlaceholders(rule.expansion) &&
                    rule.trigger.trim() !in plan.appliedUserRules &&
                    UserGrammarEngine.inferRuleDomain(rule, userGrammarRules) == intent.domain
            }
            .map { rule ->
                TokenChip(
                    insertText = rule.trigger.trim(),
                    displayLabel = "✦ ${rule.trigger.trim()}",
                    hint = rule.expansion
                )
            }
        val candidateChips = domainUserChips + buildDomainNextChips(intent, topContactName)

        // Typing a partial dot token (e.g. ".d.h" -> ".huge", ".d.fi" -> ".film", ".b.g" -> ".geliştirici")
        val activePrefix = tokenized.activeDotPrefix
        if (activePrefix != null && activePrefix.length >= 2) {
            val allKnown = userRuleChips + candidateChips + allDomainSubTokens(intent.domain) + rootDomainChips
            val matching = allKnown
                .distinctBy { ZarTokenizer.normalize(it.insertText.trim()) }
                .filter {
                    val norm = ZarTokenizer.normalize(it.insertText.trim())
                    norm.startsWith(activePrefix) && norm != activePrefix
                }
                .map { it.copy(replacesActiveToken = true) }

            if (matching.isNotEmpty()) {
                val best = matching.first()
                val cleanInsert = best.insertText.trim()
                val suffix = if (cleanInsert.length > activePrefix.length) cleanInsert.substring(activePrefix.length) else ""
                val baseWithoutActive = rawInput.dropLast(activePrefix.length)
                return ProactivePrediction(
                    ghostSuffix = suffix,
                    acceptCompletionText = baseWithoutActive + best.insertText,
                    nextTokenChips = matching.take(10),
                    intentBadges = badges
                )
            }
        }

        // Trailing dot (e.g. ".d.big." or ".i." or ".b." or ".c.")
        if (tokenized.hasTrailingDot) {
            val dotCandidates = candidateChips.filter { it.insertText.trim().startsWith(".") }.take(10)
            val best = dotCandidates.firstOrNull()
            val ghost = best?.insertText?.trim()?.removePrefix(".") ?: ""
            return ProactivePrediction(
                ghostSuffix = ghost,
                acceptCompletionText = if (best != null) rawInput.dropLast(1) + best.insertText.trim() else null,
                nextTokenChips = dotCandidates,
                intentBadges = badges
            )
        }

        val best = candidateChips.firstOrNull()
        val ghost = when {
            best == null -> ""
            intent.domain in setOf(CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM, CommandDomain.CALL, CommandDomain.EMAIL, CommandDomain.CONTACTS) &&
                topContactName != null && intent.contactQuery.isNotBlank() &&
                ZarTokenizer.normalize(topContactName).startsWith(ZarTokenizer.normalize(intent.contactQuery)) &&
                intent.messageBody.isBlank() && !rawInput.endsWith(" ") -> {
                topContactName.substring(intent.contactQuery.length)
            }
            best.insertText.startsWith(".") -> best.insertText
            rawInput.endsWith(" ") -> best.insertText.trimStart()
            else -> ""
        }

        return ProactivePrediction(
            ghostSuffix = ghost,
            acceptCompletionText = if (ghost.isNotEmpty()) rawInput + ghost else null,
            nextTokenChips = candidateChips.take(10),
            intentBadges = badges
        )
    }

    private fun allDomainSubTokens(domain: CommandDomain): List<TokenChip> = when (domain) {
        CommandDomain.FILES -> listOf(
            TokenChip(".big", ".big"), TokenChip(".huge", ".huge"), TokenChip(".small", ".small"),
            TokenChip(".empty", ".empty"), TokenChip(".today", ".today"), TokenChip(".week", ".week"),
            TokenChip(".month", ".month"), TokenChip(".new", ".new"), TokenChip(".old", ".old"),
            TokenChip(".az", ".az"), TokenChip(".za", ".za"), TokenChip(".size", ".size"),
            TokenChip(".smallest", ".smallest"), TokenChip(".type", ".type"),
            TokenChip(".img", ".img"), TokenChip(".vid", ".vid"), TokenChip(".aud", ".aud"),
            TokenChip(".pdf", ".pdf"), TokenChip(".doc", ".doc"), TokenChip(".code", ".code"),
            TokenChip(".zip", ".zip"), TokenChip(".apk", ".apk"),
            TokenChip(".sun", "Wi-Fi Sun", isPipe = true), TokenChip(".http", ".http", isPipe = true),
            TokenChip(".https", ".https", isPipe = true), TokenChip(".pin", ".pin", isPipe = true),
            TokenChip(".paylaş", "Paylaş", isPipe = true), TokenChip(".taşı", "Taşı", isPipe = true),
            TokenChip(".yeniden ", "Yeniden Ad", isPipe = true), TokenChip(".bilgi", "Bilgi/Hash", isPipe = true),
            TokenChip(".ext", "Dış Aç", isPipe = true), TokenChip(".sil", "Sil", isPipe = true),
            TokenChip(".bağla", "Klasör Bağla", isPipe = true), TokenChip(".seç", "Dosya Seç", isPipe = true),
            TokenChip(".galeri", "Galeri", isPipe = true), TokenChip(".yenile", "Yenile", isPipe = true)
        )
        CommandDomain.CONNECTIVITY -> listOf(
            TokenChip(".wifi", ".wifi"), TokenChip(".internet", ".internet"), TokenChip(".bt", ".bt"),
            TokenChip(".ekran", ".ekran"), TokenChip(".pil", ".pil"), TokenChip(".tasarruf", ".tasarruf"),
            TokenChip(".konum", ".konum"), TokenChip(".hotspot", ".hotspot"), TokenChip(".nfc", ".nfc"),
            TokenChip(".vpn", ".vpn"), TokenChip(".uçak", ".uçak"), TokenChip(".mobil", ".mobil"),
            TokenChip(".sim", ".sim"), TokenChip(".sesayar", ".sesayar"), TokenChip(".depolama", ".depolama"),
            TokenChip(".bildirim", ".bildirim"), TokenChip(".bildirimgecmisi", "Bildirim Geçmişi"),
            TokenChip(".dnd", ".dnd"), TokenChip(".güvenlik", ".güvenlik"),
            TokenChip(".gizlilik", ".gizlilik"), TokenChip(".dil", ".dil"), TokenChip(".tarih", ".tarih"),
            TokenChip(".uygulamalar", ".uygulamalar"), TokenChip(".varsayılan", ".varsayılan"),
            TokenChip(".klavye", ".klavye"), TokenChip(".geliştirici", ".geliştirici"),
            TokenChip(".hakkında", ".hakkında"), TokenChip(".erişilebilirlik", ".erişilebilirlik"),
            TokenChip(".yansıt", ".yansıt"), TokenChip(".hesap", ".hesap"), TokenChip(".yazdır", ".yazdır"),
            TokenChip(".az", ".az"), TokenChip(".za", ".za"), TokenChip(".type", ".type")
        )
        CommandDomain.INTENT -> listOf(
            TokenChip(".view ", ".view"), TokenChip(".share ", ".share"), TokenChip(".search ", ".search"),
            TokenChip(".store ", ".store"), TokenChip(".music ", ".music"), TokenChip(".map ", ".map"),
            TokenChip(".nav ", ".nav"), TokenChip(".cam", ".cam"), TokenChip(".video", ".video"),
            TokenChip(".voice", ".voice"), TokenChip(".appinfo ", ".appinfo"), TokenChip(".uninstall ", ".uninstall"),
            TokenChip(".pkg ", ".pkg"), TokenChip(".settings", ".settings"), TokenChip(".home", ".home"),
            TokenChip(".note ", ".note"), TokenChip(".dial ", ".dial"), TokenChip(".sms ", ".sms"),
            TokenChip(".mail ", ".mail"), TokenChip(".az", ".az"), TokenChip(".za", ".za"),
            TokenChip(".type", ".type"), TokenChip(".önizle", "Önizle", isPipe = true)
        )
        else -> emptyList()
    }

    private fun buildDomainNextChips(intent: CommutativeIntent, topContactName: String?): List<TokenChip> {
        return when (intent.domain) {
            CommandDomain.FILES -> buildList {
                if (FileFilterFacet.BIG !in intent.fileFilters) add(TokenChip(".big", ".big"))
                if (FileFilterFacet.HUGE !in intent.fileFilters) add(TokenChip(".huge", ".huge"))
                if (SortFacet.AZ != intent.sort) add(TokenChip(".az", ".az"))
                if (SortFacet.NEWEST != intent.sort && FileFilterFacet.RECENT !in intent.fileFilters) add(TokenChip(".new", ".new"))
                if (FileFilterFacet.TODAY !in intent.fileFilters) add(TokenChip(".today", ".today"))
                if (FileFilterFacet.IMAGE !in intent.fileFilters) add(TokenChip(".img", ".img"))
                if (FileFilterFacet.VIDEO !in intent.fileFilters) add(TokenChip(".vid", ".vid"))
                if (FileFilterFacet.DOCUMENT !in intent.fileFilters) add(TokenChip(".doc", ".doc"))
                if (FileFilterFacet.CODE !in intent.fileFilters) add(TokenChip(".code", ".code"))
                if (SortFacet.SIZE_DESC != intent.sort) add(TokenChip(".size", ".size"))
                if (PipeActionFacet.SERVE_WIFI !in intent.pipeActions) add(TokenChip(" .sun", "Wi-Fi Sun", isPipe = true))
                else {
                    if (PipeActionFacet.SERVE_HTTP !in intent.pipeActions) add(TokenChip(".http", ".http", isPipe = true))
                    if (PipeActionFacet.SERVE_PIN !in intent.pipeActions) add(TokenChip(".pin", ".pin", isPipe = true))
                    add(TokenChip(".kapat", "Durdur", isPipe = true))
                }
                add(TokenChip(" .paylaş", "Paylaş", isPipe = true))
                add(TokenChip(" .bilgi", "Bilgi", isPipe = true))
                add(TokenChip(" .taşı", "Taşı", isPipe = true))
                add(TokenChip(".bağla", "Klasör Bağla", isPipe = true))
                add(TokenChip(".seç", "Dosya Seç", isPipe = true))
                add(TokenChip(".galeri", "Galeri", isPipe = true))
            }

            CommandDomain.FLASHLIGHT -> buildList {
                if (intent.powerAction != PowerActionFacet.ON) add(TokenChip(".on", ".on"))
                if (intent.powerAction != PowerActionFacet.OFF) add(TokenChip(".off", ".off"))
                if (intent.powerAction != PowerActionFacet.TOGGLE) add(TokenChip(".toggle", ".toggle"))
                if (intent.raw.trim() == ".f" || intent.raw.trim() == ".f.") {
                    add(TokenChip(".big", ".big Dosya"))
                    add(TokenChip(".new", ".new Dosya"))
                    add(TokenChip(".sun", "Wi-Fi Sun", isPipe = true))
                }
            }

            CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM -> buildList {
                if (topContactName != null && intent.messageBody.isBlank()) {
                    add(TokenChip(" '", "'mesaj'"))
                }
                if (ContactFilterFacet.STARRED !in intent.contactFilters) add(TokenChip(".favori", ".favori"))
                if (ContactFilterFacet.MOBILE !in intent.contactFilters) add(TokenChip(".mobil", ".mobil"))
                if (ContactFilterFacet.WORK !in intent.contactFilters) add(TokenChip(".iş", ".iş"))
            }

            CommandDomain.CALL, CommandDomain.EMAIL -> buildList {
                if (ContactFilterFacet.STARRED !in intent.contactFilters) add(TokenChip(".favori", ".favori"))
                if (ContactFilterFacet.MOBILE !in intent.contactFilters) add(TokenChip(".mobil", ".mobil"))
                if (ContactFilterFacet.HOME !in intent.contactFilters) add(TokenChip(".ev", ".ev"))
                if (ContactFilterFacet.WORK !in intent.contactFilters) add(TokenChip(".iş", ".iş"))
                add(TokenChip(".kopyala", "Kopyala", isPipe = true))
                add(TokenChip(".qr", "QR Kart", isPipe = true))
            }

            CommandDomain.CONTACTS -> buildList {
                if (ContactFilterFacet.STARRED !in intent.contactFilters) add(TokenChip(".favori", ".favori"))
                if (ContactFilterFacet.HAS_EMAIL !in intent.contactFilters) add(TokenChip(".epostalı", ".epostalı"))
                if (intent.sort != SortFacet.AZ) add(TokenChip(".az", ".az"))
                if (intent.sort != SortFacet.ZA) add(TokenChip(".za", ".za"))
                add(TokenChip(".önizle ", "Önizle", isPipe = true))
                add(TokenChip(".yeni ", "Yeni kişi"))
                add(TokenChip(".kart ", "Kart aç", isPipe = true))
                add(TokenChip(".düzenle ", "Düzenle", isPipe = true))
                add(TokenChip(".qr ", "QR Kart", isPipe = true))
                add(TokenChip(".kopyala ", "Kopyala", isPipe = true))
                add(TokenChip(".paylaş ", "Paylaş", isPipe = true))
            }

            CommandDomain.VOLUME -> buildList {
                if (intent.volumeChannel == null) {
                    add(TokenChip(".medya", ".medya"))
                    add(TokenChip(".zil", ".zil"))
                    add(TokenChip(".alarm", ".alarm"))
                    add(TokenChip(".arama", ".arama"))
                    add(TokenChip(".bildirim", ".bildirim"))
                    add(TokenChip(".panel", "Panel"))
                }
                if (intent.volumeLevel == null) {
                    add(TokenChip(" 25", "25%"))
                    add(TokenChip(" 50", "50%"))
                    add(TokenChip(" 80", "80%"))
                    add(TokenChip(".max", ".max"))
                    add(TokenChip(".sessiz", ".sessiz"))
                    add(TokenChip(".titreşim", ".titreşim"))
                    add(TokenChip(".normal", ".normal"))
                }
            }

            CommandDomain.MEDIA -> listOf(
                TokenChip(".oynat", ".oynat"),
                TokenChip(".dur", ".dur"),
                TokenChip(".pp", ".pp"),
                TokenChip(".ileri", ".ileri"),
                TokenChip(".geri", ".geri"),
                TokenChip(".durdur", ".durdur"),
                TokenChip(".sar", ".sar"),
                TokenChip(".gerisar", ".gerisar")
            )

            CommandDomain.CAMERA -> listOf(
                TokenChip(".foto", ".foto"),
                TokenChip(".video", ".video"),
                TokenChip(".selfie", ".selfie"),
                TokenChip(".ses", ".ses Kaydı")
            )

            CommandDomain.CONNECTIVITY -> listOf(
                TokenChip(".bildirimgecmisi", "Bildirim Geçmişi"),
                TokenChip(".bildirim", ".bildirim"),
                TokenChip(".wifi", ".wifi"),
                TokenChip(".internet", ".internet"),
                TokenChip(".bt", ".bt"),
                TokenChip(".ekran", ".ekran"),
                TokenChip(".pil", ".pil"),
                TokenChip(".depolama", ".depolama"),
                TokenChip(".dnd", ".dnd"),
                TokenChip(".az", ".az"),
                TokenChip(".type", ".type"),
                TokenChip(".geliştirici", ".geliştirici"),
                TokenChip(".hakkında", ".hakkında")
            )

            CommandDomain.TIME -> buildList {
                if (intent.timeKind == null) {
                    add(TokenChip(".alarm ", ".alarm"))
                    add(TokenChip(".alarmlar", ".alarmlar"))
                    add(TokenChip(".sayaç ", ".sayaç"))
                    add(TokenChip(".sayaçlar", ".sayaçlar"))
                    add(TokenChip(".takvim ", ".takvim"))
                    add(TokenChip(".ajanda", ".ajanda"))
                } else if (intent.timeKind == TimeKindFacet.TIMER) {
                    add(TokenChip(" 3 dk", "3 dk"))
                    add(TokenChip(" 5 dk", "5 dk"))
                    add(TokenChip(" 10 dk", "10 dk"))
                    add(TokenChip(" 25 dk", "25 dk"))
                } else if (intent.timeKind == TimeKindFacet.ALARM) {
                    add(TokenChip(" 7 00", "07:00"))
                    add(TokenChip(" 7 30", "07:30"))
                    add(TokenChip(" 8 00", "08:00"))
                    add(TokenChip(" 9 00", "09:00"))
                } else if (intent.timeKind == TimeKindFacet.CALENDAR) {
                    add(TokenChip(" yarın 10:00 ", "Yarın 10:00"))
                    add(TokenChip(" bugün 15:00 ", "Bugün 15:00"))
                }
            }

            CommandDomain.WEB -> listOf(
                TokenChip(".harita ", ".harita"),
                TokenChip(".yol ", ".yol"),
                TokenChip(".yt ", ".yt"),
                TokenChip(".çevir ", ".çevir"),
                TokenChip(".en ", ".en"),
                TokenChip(".wiki ", ".wiki"),
                TokenChip(".gh ", ".gh"),
                TokenChip(".rd ", ".rd"),
                TokenChip(".sp ", ".sp"),
                TokenChip(".store ", ".store"),
                TokenChip(".sözlük ", ".sözlük"),
                TokenChip(".haber ", ".haber"),
                TokenChip(".görsel ", ".görsel")
            )

            CommandDomain.INTENT -> listOf(
                TokenChip(".view ", ".view"),
                TokenChip(".share ", ".share"),
                TokenChip(".search ", ".search"),
                TokenChip(".store ", ".store"),
                TokenChip(".music ", ".music"),
                TokenChip(".map ", ".map"),
                TokenChip(".appinfo ", ".appinfo"),
                TokenChip(".pkg ", ".pkg"),
                TokenChip(".az", ".az"),
                TokenChip(".type", ".type"),
                TokenChip(".önizle", "Önizle", isPipe = true)
            )

            CommandDomain.NOTES -> listOf(
                TokenChip(".liste", ".liste"),
                TokenChip(".son .kopyala", "Kopyala", isPipe = true),
                TokenChip(".son .qr", "QR", isPipe = true),
                TokenChip(".son .paylaş", "Paylaş", isPipe = true),
                TokenChip(".son .m ", "Mesajla", isPipe = true),
                TokenChip(".son .w ", "WhatsApp", isPipe = true)
            )

            CommandDomain.CLIPBOARD -> listOf(
                TokenChip(" .qr", "QR", isPipe = true),
                TokenChip(" .g.çevir", "Çevir", isPipe = true),
                TokenChip(" .n", "Nota ekle", isPipe = true),
                TokenChip(" .paylaş", "Paylaş", isPipe = true),
                TokenChip(" .m ", "Mesajla", isPipe = true),
                TokenChip(" .w ", "WhatsApp", isPipe = true)
            )

            CommandDomain.QR -> listOf(
                TokenChip(" .paylaş", "Paylaş", isPipe = true)
            )

            CommandDomain.APPS -> listOf(
                TokenChip(".yeni", ".yeni"),
                TokenChip(".sık", ".sık"),
                TokenChip(".kısayol", ".kısayol"),
                TokenChip(".az", ".az"),
                TokenChip(".za", ".za"),
                TokenChip(".önizle ", "Önizle", isPipe = true),
                TokenChip(".bilgi ", ".bilgi", isPipe = true),
                TokenChip(".store ", "Play Store", isPipe = true),
                TokenChip(".paylaş ", "Paylaş", isPipe = true),
                TokenChip(".sil ", "Kaldır", isPipe = true)
            )

            CommandDomain.SYSTEM -> listOf(
                TokenChip(".kural", "Kurallar"),
                TokenChip(".izin", "İzinler"),
                TokenChip(".durum", ".durum"),
                TokenChip(".koyu", "Koyu Tema"),
                TokenChip(".açık", "Açık Tema"),
                TokenChip(".oto", "Sistem Teması"),
                TokenChip(".yenile", "Yenile"),
                TokenChip(".geçmiş", "Geçmiş"),
                TokenChip(".dışa", "Export"),
                TokenChip(".içe", "Import"),
                TokenChip(".başlatıcı", "Başlatıcı"),
                TokenChip(".ekle", "Stüdyo"),
                TokenChip(".yardım", "Rehber")
            )

            CommandDomain.UNIVERSAL -> emptyList()
        }
    }
}

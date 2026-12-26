package com.example.grammar

object CommutativeGrammar {

    private val commonExtensions = setOf(
        "mp4", "mkv", "webm", "mov", "3gp", "avi",
        "jpg", "jpeg", "png", "webp", "gif", "heic", "bmp", "svg",
        "pdf", "txt", "md", "json", "csv", "xml", "yaml", "yml", "log",
        "kt", "java", "py", "js", "ts", "html", "css", "sh", "sql", "c", "cpp", "rs", "go",
        "mp3", "wav", "m4a", "ogg", "flac", "aac",
        "zip", "jar", "apk", "tar", "gz", "7z", "rar",
        "doc", "docx", "xls", "xlsx", "ppt", "pptx"
    )

    private val freeTextDominantStarts = setOf(
        ".m", ".mesaj", ".msg", ".sms",
        ".w", ".wp", ".whatsapp",
        ".tg", ".telegram",
        ".n", ".not", ".note",
        ".g", ".web", ".go", ".git",
        ".e", ".eposta", ".mail", ".email",
        ".i", ".intent", ".act",
        ".kural", ".kurallar", ".rule", ".rules"
    )

    fun parsePlan(
        rawInput: String,
        userRules: List<UserGrammarRule> = emptyList()
    ): CommandPlan {
        val rawTokenized = ZarTokenizer.tokenize(rawInput)
        val expanded = UserGrammarEngine.expandInput(rawInput, userRules)
        val tokenized = if (expanded.appliedTriggers.isEmpty()) {
            rawTokenized
        } else {
            ZarTokenizer.tokenize(expanded.expandedText)
        }

        if (tokenized.tokens.isEmpty()) {
            return CommandPlan(
                raw = rawInput,
                stages = listOf(CommutativeIntent(raw = rawInput, hasExplicitDot = rawTokenized.hasTrailingDot)),
                tokenized = rawTokenized,
                appliedUserRules = expanded.appliedTriggers
            )
        }

        val firstToken = tokenized.tokens.firstOrNull()
        val isFreeTextDominant = firstToken != null && firstToken.kind == RawTokenKind.DOT_TOKEN &&
            firstToken.normalized in freeTextDominantStarts

        val chunks = mutableListOf<List<RawToken>>()
        if (isFreeTextDominant) {
            chunks.add(tokenized.tokens)
        } else {
            var current = mutableListOf<RawToken>()
            for (t in tokenized.tokens) {
                if (t.kind == RawTokenKind.CHAIN_SEPARATOR && current.isNotEmpty()) {
                    chunks.add(current)
                    current = mutableListOf()
                } else {
                    current.add(t)
                }
            }
            if (current.isNotEmpty()) chunks.add(current)
        }

        val stages = chunks.mapIndexed { idx, chunk ->
            parseSingleIntent(
                raw = if (chunks.size == 1) expanded.expandedText else chunk.joinToString(" ") { it.text },
                tokens = chunk,
                hasTrailingDot = idx == chunks.lastIndex && rawTokenized.hasTrailingDot
            )
        }

        return CommandPlan(
            raw = rawInput,
            stages = stages,
            tokenized = rawTokenized,
            appliedUserRules = expanded.appliedTriggers
        )
    }

    /**
     * Single-source-of-truth check used by UserGrammarEngine (Rule 2: No Core Shadowing
     * and Rule 4: Valid Target Semantics) to verify whether a normalized `.token` is built into Zar.
     */
    fun isBuiltInDotToken(normalizedToken: String): Boolean {
        val n = ZarTokenizer.normalize(normalizedToken.trim())
        if (!n.startsWith(".") || n.length < 2) return false
        if (n == ".f") return true
        val bare = n.removePrefix(".")
        if (bare in commonExtensions) return true
        if (bare.toIntOrNull()?.let { it in 0..100 } == true) return true
        if (n in setOf(
                ".sik", ".freq", ".frequent", ".kisayol", ".shortcuts",
                ".yeni", ".new", ".ekle", ".add", ".olustur", ".create",
                ".ac", ".open", ".goster", ".view", ".show", ".kart", ".card", ".ext", ".dis"
            )
        ) return true

        return matchDomain(n) != null ||
            matchFileFilter(n) != null ||
            matchContactFilter(n) != null ||
            matchSort(n) != null ||
            matchPowerAction(n) != null ||
            matchVolumeChannel(n) != null ||
            matchVolumeAction(n) != null ||
            matchMediaAction(n) != null ||
            matchCameraAction(n) != null ||
            matchConnectivity(n) != null ||
            matchTimeKind(n) != null ||
            matchWebKind(n) != null ||
            matchIntentAction(n) != null ||
            matchThemeAction(n) != null ||
            matchPipeAction(n, null) != null ||
            matchPipeAction(n, CommandDomain.APPS) != null ||
            matchStandaloneAction(n) != null
    }

    private fun parseSingleIntent(
        raw: String,
        tokens: List<RawToken>,
        hasTrailingDot: Boolean
    ): CommutativeIntent {
        // Check for math expression before pipe token (e.g. "1850 * 1.2 .kopyala" or "1850 * 1.2 .m Ahmet")
        val firstDotIdx = tokens.indexOfFirst { it.kind == RawTokenKind.DOT_TOKEN || it.kind == RawTokenKind.PIPE_SEPARATOR }
        if (firstDotIdx > 0) {
            val headExpr = tokens.subList(0, firstDotIdx).joinToString(" ") { it.text }
            val calc = InstantCalculator.evaluate(headExpr)
            if (calc != null) {
                val tailTokens = tokens.subList(firstDotIdx, tokens.size)
                val pipeParsed = parsePipeTail(tailTokens)
                return CommutativeIntent(
                    raw = raw,
                    domain = CommandDomain.UNIVERSAL,
                    calcResult = calc,
                    pipeActions = pipeParsed.first,
                    pipeTargetQuery = pipeParsed.second,
                    hasExplicitDot = true
                )
            }
        } else if (firstDotIdx == -1) {
            val calc = InstantCalculator.evaluate(raw)
            if (calc != null) {
                return CommutativeIntent(raw = raw, domain = CommandDomain.UNIVERSAL, calcResult = calc)
            }
        }

        var domain: CommandDomain? = null
        var sawAmbiguousF = false
        val fileFilters = linkedSetOf<FileFilterFacet>()
        val contactFilters = linkedSetOf<ContactFilterFacet>()
        var appFilter: AppFilterFacet? = null
        var sort: SortFacet? = null
        var powerAction: PowerActionFacet? = null
        var volumeChannel: VolumeChannelFacet? = null
        var volumeAction: VolumeActionFacet? = null
        var volumeLevel: Int? = null
        var mediaAction: MediaActionFacet? = null
        var cameraAction: CameraActionFacet? = null
        var connectivityTarget: ConnectivityFacet? = null
        var timeKind: TimeKindFacet? = null
        var webKind: WebKindFacet? = null
        var intentAction: IntentActionFacet? = null
        var themeAction: ThemeActionFacet? = null
        val pipeActions = mutableListOf<PipeActionFacet>()
        val globPatterns = mutableListOf<String>()
        val quotedPayloads = mutableListOf<String>()
        val freeWords = mutableListOf<String>()
        var pipeTargetQuery: String? = null
        var hasAnyDot = hasTrailingDot
        var inPipeSection = false

        for (token in tokens) {
            when (token.kind) {
                RawTokenKind.PIPE_SEPARATOR -> {
                    inPipeSection = true
                    hasAnyDot = true
                }

                RawTokenKind.QUOTED_TEXT -> quotedPayloads.add(token.text)

                RawTokenKind.GLOB_PATTERN -> globPatterns.add(token.text.lowercase())

                RawTokenKind.DOT_TOKEN -> {
                    hasAnyDot = true
                    val n = token.normalized

                    // Special domain-scoped tokens first when domain is already INTENT
                    if (domain == CommandDomain.INTENT) {
                        matchIntentAction(n)?.let { intentAction = it; continue }
                    }

                    // Special domain-scoped tokens when domain is CAMERA
                    if (domain == CommandDomain.CAMERA) {
                        matchCameraAction(n)?.let { cameraAction = it; continue }
                    }

                    // Special domain-scoped tokens when domain is CONTACTS / communication
                    if (domain in setOf(CommandDomain.CONTACTS, CommandDomain.SMS, CommandDomain.WHATSAPP, CommandDomain.TELEGRAM, CommandDomain.CALL, CommandDomain.EMAIL)) {
                        matchContactFilter(n)?.let { contactFilters.add(it); continue }
                        if (n in setOf(".yeni", ".new", ".ekle", ".add", ".olustur", ".create")) {
                            if (PipeActionFacet.NEW_ITEM !in pipeActions) pipeActions.add(PipeActionFacet.NEW_ITEM)
                            continue
                        }
                        if (n in setOf(".ac", ".open", ".goster", ".view", ".show", ".kart", ".card")) {
                            if (PipeActionFacet.VIEW_CARD !in pipeActions) pipeActions.add(PipeActionFacet.VIEW_CARD)
                            continue
                        }
                    }

                    // Special domain-scoped tokens when domain is WEB
                    if (domain == CommandDomain.WEB) {
                        matchWebKind(n)?.let { webKind = it; continue }
                    }

                    // Special domain-scoped tokens when domain is SYSTEM
                    if (domain == CommandDomain.SYSTEM) {
                        matchThemeAction(n)?.let { themeAction = it; continue }
                    }

                    // Context-sensitive `.ac` / `.open` when domain is FILES -> open external
                    if ((domain == CommandDomain.FILES || fileFilters.isNotEmpty()) && n in setOf(".ac", ".open", ".ext", ".dis")) {
                        if (PipeActionFacet.OPEN_EXTERNAL !in pipeActions) pipeActions.add(PipeActionFacet.OPEN_EXTERNAL)
                        continue
                    }

                    // If we already have a source domain, check if this dot token is a pipe action
                    if (domain != null || sawAmbiguousF || inPipeSection) {
                        val pipeMatch = matchPipeAction(n, domain)
                        if (pipeMatch != null) {
                            if (pipeMatch == PipeActionFacet.STOP_WIFI ||
                                (n in setOf(".off", ".kapat", ".stop") && pipeActions.contains(PipeActionFacet.SERVE_WIFI))
                            ) {
                                pipeActions.remove(PipeActionFacet.SERVE_WIFI)
                                if (PipeActionFacet.STOP_WIFI !in pipeActions) pipeActions.add(PipeActionFacet.STOP_WIFI)
                            } else if (pipeMatch !in pipeActions) {
                                pipeActions.add(pipeMatch)
                            }
                            if (pipeMatch in setOf(PipeActionFacet.PIPE_SMS, PipeActionFacet.PIPE_WHATSAPP, PipeActionFacet.PIPE_TELEGRAM, PipeActionFacet.PIPE_EMAIL)) {
                                inPipeSection = true
                            }
                            continue
                        }
                    }

                    // 1. Check explicit Domain
                    if (n == ".f") {
                        sawAmbiguousF = true
                        continue
                    }
                    val matchedDomain = matchDomain(n)
                    if (matchedDomain != null && domain == null) {
                        domain = matchedDomain
                        when (n) {
                            ".zil" -> volumeChannel = VolumeChannelFacet.RING
                            ".alarm" -> timeKind = TimeKindFacet.ALARM
                            ".alarmlar", ".alarms" -> timeKind = TimeKindFacet.SHOW_ALARMS
                            ".sayac", ".timer" -> timeKind = TimeKindFacet.TIMER
                            ".sayaclar", ".timers", ".kronometre", ".stopwatch" -> timeKind = TimeKindFacet.SHOW_TIMERS
                            ".takvim", ".cal", ".etkinlik" -> timeKind = TimeKindFacet.CALENDAR
                            ".ajanda", ".agenda" -> timeKind = TimeKindFacet.CALENDAR_OPEN
                            ".harita", ".map" -> webKind = WebKindFacet.MAP
                            ".yol", ".nav" -> webKind = WebKindFacet.NAVIGATE
                            ".yt", ".youtube" -> webKind = WebKindFacet.YOUTUBE
                            ".cevir", ".translate", ".tr" -> webKind = WebKindFacet.TRANSLATE
                            ".en" -> webKind = WebKindFacet.TRANSLATE_EN
                            ".wiki" -> webKind = WebKindFacet.WIKI
                            ".gh", ".github" -> webKind = WebKindFacet.GITHUB
                            ".rd", ".reddit" -> webKind = WebKindFacet.REDDIT
                            ".sp", ".spotify" -> webKind = WebKindFacet.SPOTIFY
                            ".imdb" -> webKind = WebKindFacet.IMDB
                            ".sozluk", ".tdk", ".dict" -> webKind = WebKindFacet.DICTIONARY
                            ".haber", ".news" -> webKind = WebKindFacet.NEWS
                            ".ddg" -> webKind = WebKindFacet.DDG
                            ".rec", ".seskayit" -> cameraAction = CameraActionFacet.VOICE
                            ".videocek" -> cameraAction = CameraActionFacet.VIDEO
                            ".onkamera", ".selfie" -> cameraAction = CameraActionFacet.SELFIE
                            ".durum", ".status" -> pipeActions.add(PipeActionFacet.STATUS)
                            ".disa", ".export" -> pipeActions.add(PipeActionFacet.EXPORT_JSON)
                            ".ice", ".import" -> pipeActions.add(PipeActionFacet.IMPORT_JSON)
                            ".baslatici", ".launcher" -> pipeActions.add(PipeActionFacet.DEFAULT_LAUNCHER)
                            ".izin", ".izinler", ".perm", ".perms", ".permissions" -> pipeActions.add(PipeActionFacet.PERMISSIONS)
                            ".kural", ".kurallar", ".rule", ".rules" -> pipeActions.add(PipeActionFacet.GRAMMAR_RULE)
                            ".gecmis", ".history" -> pipeActions.add(PipeActionFacet.HISTORY)
                            ".yenile", ".refresh", ".reload" -> pipeActions.add(PipeActionFacet.REFRESH)
                            ".yardim", ".help", ".?" -> pipeActions.add(PipeActionFacet.HELP)
                            ".net", ".ag", ".ip" -> pipeActions.add(PipeActionFacet.NETWORK_INFO)
                            ".ping" -> pipeActions.add(PipeActionFacet.PING)
                            ".alan", ".space", ".spaces" -> pipeActions.add(PipeActionFacet.WORKSPACES)
                            ".ciz", ".sketch", ".tahta" -> pipeActions.add(PipeActionFacet.QUICK_SKETCH)
                            ".fidget", ".m01", ".kup" -> pipeActions.add(PipeActionFacet.FIDGET)
                            ".sablon", ".sablonlar", ".snippet", ".snippets" -> pipeActions.add(PipeActionFacet.SNIPPETS)
                        }
                        continue
                    }

                    // 2. Numeric volume level inside dot-chain e.g. `.s.40.medya` or `.40.medya.s`
                    val dotNum = n.removePrefix(".").toIntOrNull()
                    if (dotNum != null && dotNum in 0..100) {
                        volumeLevel = dotNum
                        continue
                    }

                    // 3. File Filter facets
                    matchFileFilter(n)?.let { fileFilters.add(it); continue }

                    // 3b. `.apk` outside file-domain exports installed app APKs; inside `.d.apk` filters APK files
                    if (n == ".apk" && domain != CommandDomain.FILES && fileFilters.isEmpty()) {
                        pipeActions.add(PipeActionFacet.APK_EXPORT)
                        continue
                    }

                    // 4. Extension as dot token e.g. `.mp4`, `.pdf`, `.jpg`, `.apk`, `.json`
                    val extCandidate = n.removePrefix(".")
                    if (extCandidate in commonExtensions) {
                        globPatterns.add("*.$extCandidate")
                        continue
                    }

                    // 5. Sort facets — support combining .az/.za/.size/.type WITH .new (recent filter + sort!)
                    matchSort(n)?.let { matchedSort ->
                        if (matchedSort == SortFacet.NEWEST) {
                            appFilter = AppFilterFacet.NEWEST
                            if (sort != null && sort != SortFacet.NEWEST) {
                                fileFilters.add(FileFilterFacet.RECENT)
                            } else {
                                sort = matchedSort
                            }
                        } else if (matchedSort == SortFacet.OLDEST) {
                            if (sort != null && sort != SortFacet.OLDEST) {
                                fileFilters.add(FileFilterFacet.OLD)
                            } else {
                                sort = matchedSort
                            }
                        } else {
                            if (sort == SortFacet.NEWEST) {
                                fileFilters.add(FileFilterFacet.RECENT)
                            } else if (sort == SortFacet.OLDEST) {
                                fileFilters.add(FileFilterFacet.OLD)
                            }
                            sort = matchedSort
                        }
                        continue
                    }

                    // 6. App filters
                    if (n in setOf(".sik", ".freq", ".frequent")) {
                        appFilter = AppFilterFacet.FREQUENT
                        continue
                    }
                    if (n in setOf(".kisayol", ".shortcuts")) {
                        appFilter = AppFilterFacet.HAS_SHORTCUTS
                        continue
                    }

                    // 7. Contact filters (commutative: `.favori.c` works!)
                    matchContactFilter(n)?.let { contactFilters.add(it); continue }

                    // 8. Theme actions (commutative: `.koyu.k` or `.dark` works!)
                    matchThemeAction(n)?.let { themeAction = it; continue }

                    // 9. Power action (`.on`, `.off`, `.ac`, `.kapat`, `.toggle`)
                    matchPowerAction(n)?.let {
                        if (pipeActions.contains(PipeActionFacet.SERVE_WIFI) && it == PowerActionFacet.OFF) {
                            pipeActions.remove(PipeActionFacet.SERVE_WIFI)
                            pipeActions.add(PipeActionFacet.STOP_WIFI)
                        } else {
                            powerAction = it
                        }
                        continue
                    }

                    // 10. Volume channel & mode
                    matchVolumeChannel(n)?.let { volumeChannel = it; continue }
                    matchVolumeAction(n)?.let { volumeAction = it; continue }

                    // 11. Media actions
                    matchMediaAction(n)?.let { mediaAction = it; continue }

                    // 12. Camera actions
                    matchCameraAction(n)?.let { cameraAction = it; continue }

                    // 13. Connectivity / Settings targets
                    matchConnectivity(n)?.let { connectivityTarget = it; continue }

                    // 14. Time kinds
                    matchTimeKind(n)?.let { timeKind = it; continue }

                    // 15. Web kinds
                    matchWebKind(n)?.let { webKind = it; continue }

                    // 16. Intent actions (commutative e.g. `.appinfo.i`)
                    matchIntentAction(n)?.let { intentAction = it; continue }

                    // 17. Standalone pipe/system actions
                    matchStandaloneAction(n)?.let { action ->
                        if (action !in pipeActions) pipeActions.add(action)
                        continue
                    }
                }

                RawTokenKind.WORD, RawTokenKind.CHAIN_SEPARATOR -> {
                    if (inPipeSection && pipeActions.any {
                            it in setOf(PipeActionFacet.PIPE_SMS, PipeActionFacet.PIPE_WHATSAPP, PipeActionFacet.PIPE_TELEGRAM, PipeActionFacet.PIPE_EMAIL)
                        }
                    ) {
                        pipeTargetQuery = listOfNotNull(pipeTargetQuery, token.text).joinToString(" ")
                        continue
                    }
                    val n = token.normalized
                    val asInt = n.toIntOrNull()
                    if (asInt != null && asInt in 0..100 && (domain == CommandDomain.VOLUME || volumeChannel != null)) {
                        volumeLevel = asInt
                        continue
                    }
                    if (n in commonExtensions && (domain == CommandDomain.FILES || sawAmbiguousF || fileFilters.isNotEmpty() || sort != null)) {
                        globPatterns.add("*.$n")
                        continue
                    }
                    if (domain == CommandDomain.VOLUME || volumeChannel != null) {
                        when (n) {
                            "sessiz", "mute", "silent" -> { volumeAction = VolumeActionFacet.SILENT; continue }
                            "titresim", "vibrate" -> { volumeAction = VolumeActionFacet.VIBRATE; continue }
                            "normal", "sesli" -> { volumeAction = VolumeActionFacet.NORMAL; continue }
                            "artir", "up", "+" -> { volumeAction = VolumeActionFacet.UP; continue }
                            "azalt", "down", "-" -> { volumeAction = VolumeActionFacet.DOWN; continue }
                            "max", "tam", "full" -> { volumeAction = VolumeActionFacet.MAX; continue }
                            "min", "kisik" -> { volumeAction = VolumeActionFacet.MIN; continue }
                            "yari", "half" -> { volumeAction = VolumeActionFacet.HALF; continue }
                        }
                    }
                    if (domain == CommandDomain.FLASHLIGHT || sawAmbiguousF) {
                        when (n) {
                            "on", "ac" -> { powerAction = PowerActionFacet.ON; continue }
                            "off", "kapat" -> { powerAction = PowerActionFacet.OFF; continue }
                        }
                    }
                    freeWords.add(token.text)
                }
            }
        }

        val resolvedDomain = resolveDomain(
            explicit = domain,
            sawAmbiguousF = sawAmbiguousF,
            fileFilters = fileFilters,
            contactFilters = contactFilters,
            appFilter = appFilter,
            sort = sort,
            powerAction = powerAction,
            volumeChannel = volumeChannel,
            volumeAction = volumeAction,
            volumeLevel = volumeLevel,
            mediaAction = mediaAction,
            cameraAction = cameraAction,
            connectivityTarget = connectivityTarget,
            timeKind = timeKind,
            webKind = webKind,
            intentAction = intentAction,
            themeAction = themeAction,
            pipeActions = pipeActions,
            globPatterns = globPatterns
        )

        return CommutativeIntent(
            raw = raw,
            domain = resolvedDomain,
            fileFilters = fileFilters,
            contactFilters = contactFilters,
            appFilter = if (resolvedDomain == CommandDomain.APPS) appFilter else null,
            sort = sort,
            powerAction = powerAction,
            volumeChannel = volumeChannel,
            volumeAction = volumeAction,
            volumeLevel = volumeLevel,
            mediaAction = mediaAction,
            cameraAction = cameraAction,
            connectivityTarget = connectivityTarget,
            timeKind = timeKind,
            webKind = webKind,
            intentAction = intentAction,
            themeAction = themeAction,
            pipeActions = pipeActions,
            globPatterns = globPatterns,
            quotedPayloads = quotedPayloads,
            freeWords = freeWords,
            pipeTargetQuery = pipeTargetQuery,
            hasExplicitDot = hasAnyDot
        )
    }

    private fun parsePipeTail(tailTokens: List<RawToken>): Pair<List<PipeActionFacet>, String?> {
        val actions = mutableListOf<PipeActionFacet>()
        val targetWords = mutableListOf<String>()
        for (t in tailTokens) {
            if (t.kind == RawTokenKind.DOT_TOKEN) {
                matchPipeAction(t.normalized, CommandDomain.UNIVERSAL)?.let { actions.add(it) }
                    ?: matchStandaloneAction(t.normalized)?.let { actions.add(it) }
            } else if (t.kind == RawTokenKind.WORD || t.kind == RawTokenKind.QUOTED_TEXT) {
                targetWords.add(t.text)
            }
        }
        return actions to targetWords.joinToString(" ").ifBlank { null }
    }

    private fun resolveDomain(
        explicit: CommandDomain?,
        sawAmbiguousF: Boolean,
        fileFilters: Set<FileFilterFacet>,
        contactFilters: Set<ContactFilterFacet>,
        appFilter: AppFilterFacet?,
        sort: SortFacet?,
        powerAction: PowerActionFacet?,
        volumeChannel: VolumeChannelFacet?,
        volumeAction: VolumeActionFacet?,
        volumeLevel: Int?,
        mediaAction: MediaActionFacet?,
        cameraAction: CameraActionFacet?,
        connectivityTarget: ConnectivityFacet?,
        timeKind: TimeKindFacet?,
        webKind: WebKindFacet?,
        intentAction: IntentActionFacet?,
        themeAction: ThemeActionFacet?,
        pipeActions: List<PipeActionFacet>,
        globPatterns: List<String>
    ): CommandDomain {
        if (explicit != null) return explicit

        val hasFileSignals = fileFilters.isNotEmpty() || globPatterns.isNotEmpty() ||
            sort != null || pipeActions.any {
                it in setOf(
                    PipeActionFacet.SERVE_WIFI, PipeActionFacet.SERVE_HTTP, PipeActionFacet.SERVE_HTTPS,
                    PipeActionFacet.SERVE_PIN, PipeActionFacet.STOP_WIFI,
                    PipeActionFacet.MOUNT_FOLDER, PipeActionFacet.PICK_FILE, PipeActionFacet.PICK_PHOTO,
                    PipeActionFacet.MOVE, PipeActionFacet.RENAME, PipeActionFacet.OPEN_EXTERNAL,
                    PipeActionFacet.ZIP_CREATE
                )
            }

        if (sawAmbiguousF) {
            return when {
                powerAction != null && !hasFileSignals -> CommandDomain.FLASHLIGHT
                hasFileSignals -> CommandDomain.FILES
                else -> CommandDomain.FLASHLIGHT
            }
        }

        return when {
            intentAction != null -> CommandDomain.INTENT
            contactFilters.isNotEmpty() || pipeActions.any { it in setOf(PipeActionFacet.EDIT, PipeActionFacet.VIEW_CARD, PipeActionFacet.OPEN_MAP) } -> CommandDomain.CONTACTS
            hasFileSignals -> CommandDomain.FILES
            cameraAction != null -> CommandDomain.CAMERA
            mediaAction != null -> CommandDomain.MEDIA
            powerAction != null -> CommandDomain.FLASHLIGHT
            volumeChannel != null || volumeAction != null || volumeLevel != null -> CommandDomain.VOLUME
            connectivityTarget != null -> CommandDomain.CONNECTIVITY
            timeKind != null -> CommandDomain.TIME
            webKind != null -> CommandDomain.WEB
            themeAction != null -> CommandDomain.SYSTEM
            appFilter != null -> CommandDomain.APPS
            pipeActions.any { it == PipeActionFacet.SNIPPETS } -> CommandDomain.CLIPBOARD
            pipeActions.any {
                it in setOf(
                    PipeActionFacet.STATUS, PipeActionFacet.EXPORT_JSON, PipeActionFacet.IMPORT_JSON,
                    PipeActionFacet.DEFAULT_LAUNCHER, PipeActionFacet.PERMISSIONS, PipeActionFacet.LOCK_SCREEN,
                    PipeActionFacet.NOTIFICATION_SHADE, PipeActionFacet.QUICK_SETTINGS,
                    PipeActionFacet.WIDGETS, PipeActionFacet.WALLPAPER, PipeActionFacet.GESTURES,
                    PipeActionFacet.GRAMMAR_RULE, PipeActionFacet.SHORTCUT_ADD, PipeActionFacet.HELP,
                    PipeActionFacet.HISTORY, PipeActionFacet.REFRESH,
                    PipeActionFacet.NETWORK_INFO, PipeActionFacet.PING, PipeActionFacet.APK_EXPORT,
                    PipeActionFacet.WORKSPACES, PipeActionFacet.QUICK_SKETCH, PipeActionFacet.FIDGET
                )
            } -> CommandDomain.SYSTEM
            pipeActions.contains(PipeActionFacet.TO_QR) -> CommandDomain.QR
            else -> CommandDomain.UNIVERSAL
        }
    }

    private fun matchDomain(n: String): CommandDomain? = when (n) {
        ".d", ".dosya", ".dosyalar", ".file", ".files" -> CommandDomain.FILES
        ".fl", ".fener", ".flash", ".torch", ".isik" -> CommandDomain.FLASHLIGHT
        ".m", ".mesaj", ".msg", ".sms" -> CommandDomain.SMS
        ".w", ".wp", ".whatsapp" -> CommandDomain.WHATSAPP
        ".tg", ".telegram" -> CommandDomain.TELEGRAM
        ".a", ".ara", ".call", ".dial", ".tel" -> CommandDomain.CALL
        ".e", ".eposta", ".mail", ".email" -> CommandDomain.EMAIL
        ".c", ".kisi", ".kisiler", ".rehber", ".contact", ".contacts" -> CommandDomain.CONTACTS
        ".s", ".ses", ".vol", ".volume", ".zil" -> CommandDomain.VOLUME
        ".p", ".muzik", ".player" -> CommandDomain.MEDIA
        ".cam", ".kamera", ".rec", ".seskayit", ".videocek", ".onkamera", ".selfie" -> CommandDomain.CAMERA
        ".b", ".baglanti", ".ayar", ".ayarlar", ".settings" -> CommandDomain.CONNECTIVITY
        ".u", ".uyg", ".uygulama", ".app", ".apps", ".open" -> CommandDomain.APPS
        ".z", ".zaman", ".time", ".alarm", ".alarmlar", ".alarms", ".sayac", ".timer", ".sayaclar", ".timers", ".kronometre", ".stopwatch", ".takvim", ".cal", ".etkinlik", ".ajanda", ".agenda" -> CommandDomain.TIME
        ".g", ".git", ".web", ".go", ".ddg", ".harita", ".map", ".yol", ".nav", ".yt", ".youtube", ".cevir", ".translate", ".tr", ".en", ".wiki", ".gh", ".github", ".rd", ".reddit", ".sp", ".spotify", ".imdb", ".sozluk", ".tdk", ".dict", ".haber", ".news" -> CommandDomain.WEB
        ".n", ".not", ".note", ".notlar", ".notes" -> CommandDomain.NOTES
        ".pano", ".panolar", ".clip", ".clipboard", ".sablon", ".sablonlar", ".snippet", ".snippets" -> CommandDomain.CLIPBOARD
        ".qr", ".karekod" -> CommandDomain.QR
        ".i", ".intent", ".act" -> CommandDomain.INTENT
        ".k", ".sys", ".sistem", ".cmd", ".makro", ".macro", ".durum", ".status", ".disa", ".export", ".ice", ".import", ".baslatici", ".launcher", ".izin", ".izinler", ".perm", ".perms", ".permissions", ".kural", ".kurallar", ".rule", ".rules", ".gecmis", ".history", ".yenile", ".refresh", ".reload", ".yardim", ".help", ".?", ".net", ".ag", ".ip", ".ping", ".alan", ".space", ".spaces", ".ciz", ".sketch", ".tahta", ".fidget", ".m01", ".kup" -> CommandDomain.SYSTEM
        else -> null
    }

    private fun matchFileFilter(n: String): FileFilterFacet? = when (n) {
        ".big", ".buyuk" -> FileFilterFacet.BIG
        ".huge", ".dev" -> FileFilterFacet.HUGE
        ".small", ".kucuk" -> FileFilterFacet.SMALL
        ".empty", ".bos" -> FileFilterFacet.EMPTY
        ".today", ".bugun" -> FileFilterFacet.TODAY
        ".week", ".hafta" -> FileFilterFacet.WEEK
        ".month", ".ay" -> FileFilterFacet.MONTH
        ".img", ".resim", ".foto" -> FileFilterFacet.IMAGE
        ".vid", ".video" -> FileFilterFacet.VIDEO
        ".aud", ".sesdosya" -> FileFilterFacet.AUDIO
        ".doc", ".belge" -> FileFilterFacet.DOCUMENT
        ".code", ".kod", ".metin" -> FileFilterFacet.CODE
        ".zip", ".arsiv" -> FileFilterFacet.ARCHIVE
        ".dup", ".yinelenen", ".kopyadosya" -> FileFilterFacet.DUPLICATES
        else -> null
    }

    private fun matchContactFilter(n: String): ContactFilterFacet? = when (n) {
        ".favori", ".fav", ".star", ".starred" -> ContactFilterFacet.STARRED
        ".epostali", ".hasmail" -> ContactFilterFacet.HAS_EMAIL
        ".telefonlu", ".hasphone" -> ContactFilterFacet.HAS_PHONE
        ".mobil", ".mobile" -> ContactFilterFacet.MOBILE
        ".ev", ".home" -> ContactFilterFacet.HOME
        ".is", ".work" -> ContactFilterFacet.WORK
        else -> null
    }

    private fun matchSort(n: String): SortFacet? = when (n) {
        ".az" -> SortFacet.AZ
        ".za" -> SortFacet.ZA
        ".new", ".yeni", ".son", ".recent" -> SortFacet.NEWEST
        ".old", ".eski" -> SortFacet.OLDEST
        ".size", ".boyut" -> SortFacet.SIZE_DESC
        ".smallest", ".enkucuk" -> SortFacet.SIZE_ASC
        ".type", ".tur", ".ext" -> SortFacet.TYPE
        else -> null
    }

    private fun matchPowerAction(n: String): PowerActionFacet? = when (n) {
        ".on", ".ac" -> PowerActionFacet.ON
        ".off", ".kapat" -> PowerActionFacet.OFF
        ".toggle", ".degistir" -> PowerActionFacet.TOGGLE
        else -> null
    }

    private fun matchVolumeChannel(n: String): VolumeChannelFacet? = when (n) {
        ".medya", ".media" -> VolumeChannelFacet.MEDIA
        ".zil", ".ring" -> VolumeChannelFacet.RING
        ".alarm" -> VolumeChannelFacet.ALARM
        ".arama", ".call" -> VolumeChannelFacet.CALL
        ".bildirim", ".notif" -> VolumeChannelFacet.NOTIFICATION
        ".sysvol" -> VolumeChannelFacet.SYSTEM
        else -> null
    }

    private fun matchVolumeAction(n: String): VolumeActionFacet? = when (n) {
        ".sessiz", ".mute", ".silent" -> VolumeActionFacet.SILENT
        ".titresim", ".vib", ".vibrate" -> VolumeActionFacet.VIBRATE
        ".normal", ".sesli" -> VolumeActionFacet.NORMAL
        ".artir", ".up" -> VolumeActionFacet.UP
        ".azalt", ".down" -> VolumeActionFacet.DOWN
        ".max", ".tam", ".full" -> VolumeActionFacet.MAX
        ".min", ".kisik" -> VolumeActionFacet.MIN
        ".yari", ".half" -> VolumeActionFacet.HALF
        ".panel" -> VolumeActionFacet.PANEL
        else -> null
    }

    private fun matchMediaAction(n: String): MediaActionFacet? = when (n) {
        ".play", ".oynat" -> MediaActionFacet.PLAY
        ".pause", ".dur", ".duraklat" -> MediaActionFacet.PAUSE
        ".pp", ".oynatdur" -> MediaActionFacet.TOGGLE
        ".next", ".ileri", ".sonraki", ".skip" -> MediaActionFacet.NEXT
        ".prev", ".geri", ".onceki" -> MediaActionFacet.PREV
        ".stop", ".durdur" -> MediaActionFacet.STOP
        ".ff", ".sar" -> MediaActionFacet.FAST_FORWARD
        ".rw", ".gerisar" -> MediaActionFacet.REWIND
        else -> null
    }

    private fun matchCameraAction(n: String): CameraActionFacet? = when (n) {
        ".foto", ".photo", ".still" -> CameraActionFacet.PHOTO
        ".vid", ".video" -> CameraActionFacet.VIDEO
        ".selfie", ".front", ".onkamera" -> CameraActionFacet.SELFIE
        ".ses", ".voice", ".mic", ".audio" -> CameraActionFacet.VOICE
        else -> null
    }

    private fun matchConnectivity(n: String): ConnectivityFacet? = when (n) {
        ".wifi" -> ConnectivityFacet.WIFI
        ".internet" -> ConnectivityFacet.INTERNET
        ".bt", ".bluetooth" -> ConnectivityFacet.BLUETOOTH
        ".ucak", ".airplane" -> ConnectivityFacet.AIRPLANE
        ".konum", ".gps", ".location" -> ConnectivityFacet.LOCATION
        ".hotspot", ".tether" -> ConnectivityFacet.HOTSPOT
        ".nfc" -> ConnectivityFacet.NFC
        ".vpn" -> ConnectivityFacet.VPN
        ".data", ".cellular" -> ConnectivityFacet.MOBILE_DATA
        ".sim" -> ConnectivityFacet.SIM
        ".ekran", ".display", ".parlaklik", ".brightness" -> ConnectivityFacet.DISPLAY
        ".sesayar", ".soundsettings" -> ConnectivityFacet.SOUND
        ".pil", ".battery", ".sarj" -> ConnectivityFacet.BATTERY
        ".tasarruf", ".saver" -> ConnectivityFacet.BATTERY_SAVER
        ".depolama", ".storage" -> ConnectivityFacet.STORAGE
        ".bildirim", ".notif", ".bildirimler" -> ConnectivityFacet.NOTIFICATIONS
        ".bildirimgecmisi", ".notifhistory", ".bildirimg" -> ConnectivityFacet.NOTIFICATION_HISTORY
        ".dnd", ".rahatsiz" -> ConnectivityFacet.DND
        ".guvenlik", ".security" -> ConnectivityFacet.SECURITY
        ".gizlilik", ".privacy" -> ConnectivityFacet.PRIVACY
        ".dil", ".lang", ".language" -> ConnectivityFacet.LANGUAGE
        ".tarih", ".date", ".saat", ".clock" -> ConnectivityFacet.DATE_TIME
        ".uygulamalar", ".manageapps" -> ConnectivityFacet.APPS_MANAGE
        ".varsayilan", ".defaults" -> ConnectivityFacet.DEFAULT_APPS
        ".klavye", ".keyboard", ".ime" -> ConnectivityFacet.KEYBOARD
        ".gelistirici", ".dev", ".developer" -> ConnectivityFacet.DEVELOPER
        ".hakkinda", ".about", ".cihaz", ".device" -> ConnectivityFacet.ABOUT_DEVICE
        ".erisebilirlik", ".a11y", ".accessibility" -> ConnectivityFacet.ACCESSIBILITY
        ".cast", ".yansit" -> ConnectivityFacet.CAST
        ".hesap", ".accounts", ".sync" -> ConnectivityFacet.ACCOUNTS
        ".yazdir", ".print" -> ConnectivityFacet.PRINT
        ".genel", ".all" -> ConnectivityFacet.GENERAL_SETTINGS
        else -> null
    }

    private fun matchTimeKind(n: String): TimeKindFacet? = when (n) {
        ".alarm" -> TimeKindFacet.ALARM
        ".alarmlar", ".alarms" -> TimeKindFacet.SHOW_ALARMS
        ".sayac", ".timer" -> TimeKindFacet.TIMER
        ".sayaclar", ".timers", ".kronometre", ".stopwatch" -> TimeKindFacet.SHOW_TIMERS
        ".takvim", ".cal", ".etkinlik" -> TimeKindFacet.CALENDAR
        ".ajanda", ".agenda" -> TimeKindFacet.CALENDAR_OPEN
        else -> null
    }

    private fun matchWebKind(n: String): WebKindFacet? = when (n) {
        ".web" -> WebKindFacet.SEARCH
        ".ddg" -> WebKindFacet.DDG
        ".harita", ".map" -> WebKindFacet.MAP
        ".yol", ".nav" -> WebKindFacet.NAVIGATE
        ".yt", ".youtube" -> WebKindFacet.YOUTUBE
        ".cevir", ".translate", ".tr" -> WebKindFacet.TRANSLATE
        ".en" -> WebKindFacet.TRANSLATE_EN
        ".wiki" -> WebKindFacet.WIKI
        ".gh", ".github" -> WebKindFacet.GITHUB
        ".rd", ".reddit" -> WebKindFacet.REDDIT
        ".sp", ".spotify" -> WebKindFacet.SPOTIFY
        ".store", ".play" -> WebKindFacet.PLAY_STORE
        ".imdb" -> WebKindFacet.IMDB
        ".sozluk", ".tdk", ".dict" -> WebKindFacet.DICTIONARY
        ".haber", ".news" -> WebKindFacet.NEWS
        ".gorsel", ".images" -> WebKindFacet.IMAGES
        ".url" -> WebKindFacet.DIRECT_URL
        else -> null
    }

    private fun matchIntentAction(n: String): IntentActionFacet? = when (n) {
        ".view", ".ac", ".open" -> IntentActionFacet.VIEW
        ".share", ".paylas", ".send" -> IntentActionFacet.SHARE
        ".search", ".ara" -> IntentActionFacet.WEB_SEARCH
        ".dial", ".call" -> IntentActionFacet.DIAL
        ".sms", ".msg" -> IntentActionFacet.SMS
        ".mail", ".email" -> IntentActionFacet.EMAIL
        ".cam", ".photo", ".foto" -> IntentActionFacet.CAMERA
        ".video", ".vid" -> IntentActionFacet.VIDEO_CAM
        ".voice", ".mic" -> IntentActionFacet.VOICE
        ".map", ".harita" -> IntentActionFacet.MAP
        ".nav", ".yol" -> IntentActionFacet.NAVIGATE
        ".play", ".store" -> IntentActionFacet.PLAY_STORE
        ".music", ".muzik" -> IntentActionFacet.MUSIC_SEARCH
        ".note", ".not" -> IntentActionFacet.CREATE_NOTE
        ".settings", ".ayar" -> IntentActionFacet.SETTINGS
        ".appinfo", ".bilgi" -> IntentActionFacet.APP_INFO
        ".uninstall", ".kaldir" -> IntentActionFacet.UNINSTALL
        ".home", ".baslatici" -> IntentActionFacet.HOME_SETTINGS
        ".pkg", ".paket" -> IntentActionFacet.PACKAGE_LAUNCH
        ".raw" -> IntentActionFacet.RAW
        else -> null
    }

    private fun matchThemeAction(n: String): ThemeActionFacet? = when (n) {
        ".acik", ".light" -> ThemeActionFacet.LIGHT
        ".koyu", ".dark" -> ThemeActionFacet.DARK
        ".oto", ".auto" -> ThemeActionFacet.SYSTEM
        else -> null
    }

    private fun matchPipeAction(n: String, currentDomain: CommandDomain?): PipeActionFacet? = when (n) {
        ".sun", ".serve", ".yayin" -> PipeActionFacet.SERVE_WIFI
        ".http" -> PipeActionFacet.SERVE_HTTP
        ".https" -> PipeActionFacet.SERVE_HTTPS
        ".pin" -> PipeActionFacet.SERVE_PIN
        ".qr", ".karekod" -> if (currentDomain != CommandDomain.QR) PipeActionFacet.TO_QR else null
        ".paylas", ".share" -> PipeActionFacet.SHARE
        ".kopyala", ".copy" -> PipeActionFacet.COPY
        ".onizle", ".preview" -> PipeActionFacet.PREVIEW
        ".ext", ".dis" -> PipeActionFacet.OPEN_EXTERNAL
        ".tasi", ".move" -> PipeActionFacet.MOVE
        ".yeniden", ".rename" -> PipeActionFacet.RENAME
        ".sil", ".delete", ".rm" -> PipeActionFacet.DELETE
        ".bagla", ".mount" -> PipeActionFacet.MOUNT_FOLDER
        ".sec", ".pick" -> PipeActionFacet.PICK_FILE
        ".galeri", ".photo" -> PipeActionFacet.PICK_PHOTO
        ".olustur", ".create" -> PipeActionFacet.NEW_ITEM
        ".duzenle", ".edit" -> PipeActionFacet.EDIT
        ".kart", ".card", ".goster", ".show" -> PipeActionFacet.VIEW_CARD
        ".adres" -> PipeActionFacet.OPEN_MAP
        ".bilgi", ".info", ".stat", ".hash" -> PipeActionFacet.INFO
        ".store" -> if (currentDomain == CommandDomain.APPS) PipeActionFacet.STORE else null
        ".sabitle" -> PipeActionFacet.PIN
        ".durum", ".status" -> PipeActionFacet.STATUS
        ".yenile", ".refresh", ".reindex", ".reload" -> PipeActionFacet.REFRESH
        ".gecmis", ".history" -> PipeActionFacet.HISTORY
        ".disa", ".export" -> PipeActionFacet.EXPORT_JSON
        ".ice", ".import" -> PipeActionFacet.IMPORT_JSON
        ".baslatici", ".launcher" -> PipeActionFacet.DEFAULT_LAUNCHER
        ".izin", ".izinler", ".perm", ".perms", ".permissions" -> PipeActionFacet.PERMISSIONS
        ".kilit", ".lock", ".ekrankilit", ".lockscreen" -> PipeActionFacet.LOCK_SCREEN
        ".bildirimpaneli", ".shade", ".cekmece" -> PipeActionFacet.NOTIFICATION_SHADE
        ".hizliayar", ".qs", ".quicksettings" -> PipeActionFacet.QUICK_SETTINGS
        ".widget", ".widgets", ".arac" -> PipeActionFacet.WIDGETS
        ".duvar", ".duvarkagidi", ".wallpaper", ".wpbg" -> PipeActionFacet.WALLPAPER
        ".hareket", ".hareketler", ".jest", ".gesture", ".gestures" -> PipeActionFacet.GESTURES
        ".kural", ".kurallar", ".rule", ".rules" -> PipeActionFacet.GRAMMAR_RULE
        ".ekle", ".add" -> PipeActionFacet.SHORTCUT_ADD
        ".liste", ".list" -> PipeActionFacet.LIST
        ".yardim", ".help", ".?" -> PipeActionFacet.HELP
        ".zipla", ".pack" -> PipeActionFacet.ZIP_CREATE
        ".net", ".ag", ".ip" -> PipeActionFacet.NETWORK_INFO
        ".ping" -> PipeActionFacet.PING
        ".apk" -> if (currentDomain != CommandDomain.FILES) PipeActionFacet.APK_EXPORT else null
        ".alan", ".space", ".spaces" -> PipeActionFacet.WORKSPACES
        ".ciz", ".sketch", ".tahta" -> PipeActionFacet.QUICK_SKETCH
        ".fidget", ".m01", ".kup" -> PipeActionFacet.FIDGET
        ".sablon", ".sablonlar", ".snippet", ".snippets" -> PipeActionFacet.SNIPPETS
        ".m", ".mesaj" -> if (currentDomain != CommandDomain.SMS) PipeActionFacet.PIPE_SMS else null
        ".w", ".wp" -> if (currentDomain != CommandDomain.WHATSAPP) PipeActionFacet.PIPE_WHATSAPP else null
        ".tg", ".telegram" -> if (currentDomain != CommandDomain.TELEGRAM) PipeActionFacet.PIPE_TELEGRAM else null
        ".e", ".eposta" -> if (currentDomain != CommandDomain.EMAIL) PipeActionFacet.PIPE_EMAIL else null
        ".n", ".not" -> if (currentDomain != CommandDomain.NOTES) PipeActionFacet.PIPE_NOTE else null
        ".cevir", ".translate" -> if (currentDomain != CommandDomain.WEB) PipeActionFacet.PIPE_TRANSLATE else null
        else -> null
    }

    private fun matchStandaloneAction(n: String): PipeActionFacet? = when (n) {
        ".sun", ".serve", ".yayin" -> PipeActionFacet.SERVE_WIFI
        ".http" -> PipeActionFacet.SERVE_HTTP
        ".https" -> PipeActionFacet.SERVE_HTTPS
        ".pin" -> PipeActionFacet.SERVE_PIN
        ".onizle", ".preview" -> PipeActionFacet.PREVIEW
        ".paylas", ".share" -> PipeActionFacet.SHARE
        ".kopyala", ".copy" -> PipeActionFacet.COPY
        ".bagla", ".mount" -> PipeActionFacet.MOUNT_FOLDER
        ".sec", ".pick" -> PipeActionFacet.PICK_FILE
        ".galeri", ".photo" -> PipeActionFacet.PICK_PHOTO
        ".duzenle", ".edit" -> PipeActionFacet.EDIT
        ".kart", ".card" -> PipeActionFacet.VIEW_CARD
        ".tasi", ".move" -> PipeActionFacet.MOVE
        ".yeniden", ".rename" -> PipeActionFacet.RENAME
        ".bilgi", ".info", ".hash" -> PipeActionFacet.INFO
        ".sabitle" -> PipeActionFacet.PIN
        ".durum", ".status" -> PipeActionFacet.STATUS
        ".yenile", ".refresh", ".reload" -> PipeActionFacet.REFRESH
        ".gecmis", ".history" -> PipeActionFacet.HISTORY
        ".disa", ".export" -> PipeActionFacet.EXPORT_JSON
        ".ice", ".import" -> PipeActionFacet.IMPORT_JSON
        ".baslatici", ".launcher" -> PipeActionFacet.DEFAULT_LAUNCHER
        ".izin", ".izinler", ".perm", ".perms", ".permissions" -> PipeActionFacet.PERMISSIONS
        ".kilit", ".lock", ".ekrankilit", ".lockscreen" -> PipeActionFacet.LOCK_SCREEN
        ".bildirimpaneli", ".shade", ".cekmece" -> PipeActionFacet.NOTIFICATION_SHADE
        ".hizliayar", ".qs", ".quicksettings" -> PipeActionFacet.QUICK_SETTINGS
        ".widget", ".widgets", ".arac" -> PipeActionFacet.WIDGETS
        ".duvar", ".duvarkagidi", ".wallpaper", ".wpbg" -> PipeActionFacet.WALLPAPER
        ".hareket", ".hareketler", ".jest", ".gesture", ".gestures" -> PipeActionFacet.GESTURES
        ".kural", ".kurallar", ".rule", ".rules" -> PipeActionFacet.GRAMMAR_RULE
        ".ekle", ".add" -> PipeActionFacet.SHORTCUT_ADD
        ".liste", ".list" -> PipeActionFacet.LIST
        ".yardim", ".help", ".?" -> PipeActionFacet.HELP
        ".zipla", ".pack" -> PipeActionFacet.ZIP_CREATE
        ".net", ".ag", ".ip" -> PipeActionFacet.NETWORK_INFO
        ".ping" -> PipeActionFacet.PING
        ".apk" -> PipeActionFacet.APK_EXPORT
        ".alan", ".space", ".spaces" -> PipeActionFacet.WORKSPACES
        ".ciz", ".sketch", ".tahta" -> PipeActionFacet.QUICK_SKETCH
        ".fidget", ".m01", ".kup" -> PipeActionFacet.FIDGET
        ".sablon", ".sablonlar", ".snippet", ".snippets" -> PipeActionFacet.SNIPPETS
        else -> null
    }
}

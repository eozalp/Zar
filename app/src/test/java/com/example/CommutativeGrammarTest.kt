package com.example

import androidx.compose.ui.graphics.Color
import com.example.grammar.CommandDomain
import com.example.grammar.CommutativeGrammar
import com.example.grammar.FileFilterFacet
import com.example.grammar.InstantCalculator
import com.example.grammar.PipeActionFacet
import com.example.grammar.PowerActionFacet
import com.example.grammar.SortFacet
import com.example.grammar.VolumeChannelFacet
import com.example.preview.PreviewSyntaxHighlighter
import com.example.server.SelfSignedTlsHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

import com.example.grammar.ConsistencyRuleId
import com.example.grammar.GrammarRuleKind
import com.example.grammar.ProactiveSuggester
import com.example.grammar.RuleCliAction
import com.example.grammar.SmartActionCommand
import com.example.grammar.SmartEntityKind
import com.example.grammar.SmartInputEngine
import com.example.grammar.UserGrammarEngine
import com.example.grammar.UserGrammarRule
import com.example.grammar.WebKindFacet
import com.example.system.ContactEntry
import com.example.system.ContactPhone
import com.example.system.InstalledApp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull

class CommutativeGrammarTest {

    @Test
    fun `scenario 2 file modifiers are strictly commutative`() {
        val a = CommutativeGrammar.parsePlan(".f.big.az.new *.mp4").primary
        val b = CommutativeGrammar.parsePlan(".new.big.d.az *.mp4").primary
        val c = CommutativeGrammar.parsePlan(".az.mp4.big.d.new").primary

        listOf(a, b, c).forEach { intent ->
            assertEquals(CommandDomain.FILES, intent.domain)
            assertTrue(FileFilterFacet.BIG in intent.fileFilters)
            assertTrue(FileFilterFacet.RECENT in intent.fileFilters)
            assertEquals(SortFacet.AZ, intent.sort)
            assertTrue(intent.globPatterns.contains("*.mp4"))
        }
    }

    @Test
    fun `scenario 3 flashlight dot f on and commutative on f`() {
        val a = CommutativeGrammar.parsePlan(".f.on").primary
        val b = CommutativeGrammar.parsePlan(".on.f").primary
        val c = CommutativeGrammar.parsePlan(".fl.off").primary

        assertEquals(CommandDomain.FLASHLIGHT, a.domain)
        assertEquals(PowerActionFacet.ON, a.powerAction)
        assertEquals(CommandDomain.FLASHLIGHT, b.domain)
        assertEquals(PowerActionFacet.ON, b.powerAction)
        assertEquals(CommandDomain.FLASHLIGHT, c.domain)
        assertEquals(PowerActionFacet.OFF, c.powerAction)
    }

    @Test
    fun `scenario 3 contact message works in both orders and without quotes`() {
        val quoted = CommutativeGrammar.parsePlan(".m Ahmet 'gelirken ekmek al'").primary
        val swapped = CommutativeGrammar.parsePlan(".m 'gelirken ekmek al' Ahmet").primary
        val unquoted = CommutativeGrammar.parsePlan(".m Ahmet gelirken ekmek al").primary

        listOf(quoted, swapped, unquoted).forEach { intent ->
            assertEquals(CommandDomain.SMS, intent.domain)
            assertEquals("Ahmet", intent.contactQuery)
            assertEquals("gelirken ekmek al", intent.messageBody)
        }
    }

    @Test
    fun `volume and piping work commutatively`() {
        val v1 = CommutativeGrammar.parsePlan(".s.medya.40").primary
        val v2 = CommutativeGrammar.parsePlan(".40.medya.s").primary
        assertEquals(CommandDomain.VOLUME, v1.domain)
        assertEquals(VolumeChannelFacet.MEDIA, v1.volumeChannel)
        assertEquals(40, v1.volumeLevel)
        assertEquals(v1.domain, v2.domain)
        assertEquals(v1.volumeChannel, v2.volumeChannel)
        assertEquals(v1.volumeLevel, v2.volumeLevel)

        val wifiPipe = CommutativeGrammar.parsePlan(".d.new.pdf .sun").primary
        assertEquals(CommandDomain.FILES, wifiPipe.domain)
        assertTrue(PipeActionFacet.SERVE_WIFI in wifiPipe.pipeActions)

        val calcPipe = CommutativeGrammar.parsePlan("1850 * 1.2 .m Ahmet").primary
        assertEquals("2220", calcPipe.calcResult?.formattedValue)
        assertTrue(PipeActionFacet.PIPE_SMS in calcPipe.pipeActions)
        assertEquals("Ahmet", calcPipe.pipeTargetQuery)
    }

    @Test
    fun `unit conversions and self signed tls context succeed`() {
        val unit = InstantCalculator.evaluate("100 km mil")
        assertNotNull(unit)
        assertTrue(unit!!.formattedValue.contains("62.1371"))

        val tls = SelfSignedTlsHelper.createSslContext("192.168.1.42")
        assertTrue("Expected TLS context to succeed: ${tls.exceptionOrNull()}", tls.isSuccess)
    }

    @Test
    fun `expanded contacts vocabulary is commutative and supports filters and actions`() {
        val a = CommutativeGrammar.parsePlan(".c.favori.qr Ahmet").primary
        val b = CommutativeGrammar.parsePlan(".favori.c.qr Ahmet").primary
        listOf(a, b).forEach { intent ->
            assertEquals(CommandDomain.CONTACTS, intent.domain)
            assertTrue(com.example.grammar.ContactFilterFacet.STARRED in intent.contactFilters)
            assertTrue(PipeActionFacet.TO_QR in intent.pipeActions)
            assertEquals("Ahmet", intent.contactQuery)
        }

        val edit = CommutativeGrammar.parsePlan(".c.düzenle Mehmet").primary
        assertEquals(CommandDomain.CONTACTS, edit.domain)
        assertTrue(PipeActionFacet.EDIT in edit.pipeActions)
        assertEquals("Mehmet", edit.contactQuery)

        val tg = CommutativeGrammar.parsePlan(".tg Ahmet 'selam'").primary
        assertEquals(CommandDomain.TELEGRAM, tg.domain)
        assertEquals("Ahmet", tg.contactQuery)
        assertEquals("selam", tg.messageBody)
    }

    @Test
    fun `expanded files, system actions, camera, and intents parse accurately`() {
        val fileServe = CommutativeGrammar.parsePlan(".d.huge.code.type .sun.http.pin").primary
        assertEquals(CommandDomain.FILES, fileServe.domain)
        assertTrue(FileFilterFacet.HUGE in fileServe.fileFilters)
        assertTrue(FileFilterFacet.CODE in fileServe.fileFilters)
        assertEquals(SortFacet.TYPE, fileServe.sort)
        assertTrue(PipeActionFacet.SERVE_WIFI in fileServe.pipeActions)
        assertTrue(PipeActionFacet.SERVE_HTTP in fileServe.pipeActions)
        assertTrue(PipeActionFacet.SERVE_PIN in fileServe.pipeActions)

        val devSettings = CommutativeGrammar.parsePlan(".b.geliştirici").primary
        assertEquals(CommandDomain.CONNECTIVITY, devSettings.domain)
        assertEquals(com.example.grammar.ConnectivityFacet.DEVELOPER, devSettings.connectivityTarget)

        val darkTheme = CommutativeGrammar.parsePlan(".k.koyu").primary
        assertEquals(CommandDomain.SYSTEM, darkTheme.domain)
        assertEquals(com.example.grammar.ThemeActionFacet.DARK, darkTheme.themeAction)

        val cam = CommutativeGrammar.parsePlan(".cam.selfie").primary
        assertEquals(CommandDomain.CAMERA, cam.domain)
        assertEquals(com.example.grammar.CameraActionFacet.SELFIE, cam.cameraAction)

        val intentStore = CommutativeGrammar.parsePlan(".i.store spotify").primary
        assertEquals(CommandDomain.INTENT, intentStore.domain)
        assertEquals(com.example.grammar.IntentActionFacet.PLAY_STORE, intentStore.intentAction)
        assertEquals("spotify", intentStore.freeText)

        val rawIntent = CommutativeGrammar.parsePlan(".i android.settings.WIFI_SETTINGS").primary
        assertEquals(CommandDomain.INTENT, rawIntent.domain)
        assertEquals("android.settings.WIFI_SETTINGS", rawIntent.freeWords.first())
    }

    @Test
    fun `permission audit commands parse across Turkish and English aliases`() {
        listOf(".izin", ".izinler", ".k.izin", ".perm", ".permissions", ".izin.k").forEach { raw ->
            val intent = CommutativeGrammar.parsePlan(raw).primary
            assertEquals("Expected SYSTEM domain for $raw", CommandDomain.SYSTEM, intent.domain)
            assertTrue("Expected PERMISSIONS action for $raw", PipeActionFacet.PERMISSIONS in intent.pipeActions)
        }
    }

    @Test
    fun `user grammar rules preserve strict commutativity and composition`() {
        val rules = listOf(
            UserGrammarRule(".film", ".vid.big.size", "Büyük videolar"),
            UserGrammarRule(".güvenli", ".sun.https.pin", "PIN'li HTTPS yayın"),
            UserGrammarRule(".taze", ".film.today", "Bugünkü büyük videolar")
        )

        // Composable facet (.film -> .vid.big.size) commutes strictly in any position
        val p1 = CommutativeGrammar.parsePlan(".d.film.today", rules)
        val p2 = CommutativeGrammar.parsePlan(".film.today.d", rules)
        val p3 = CommutativeGrammar.parsePlan(".today.d.film", rules)
        listOf(p1, p2, p3).forEach { plan ->
            assertEquals(CommandDomain.FILES, plan.primary.domain)
            assertTrue(FileFilterFacet.VIDEO in plan.primary.fileFilters)
            assertTrue(FileFilterFacet.BIG in plan.primary.fileFilters)
            assertTrue(FileFilterFacet.TODAY in plan.primary.fileFilters)
            assertEquals(SortFacet.SIZE_DESC, plan.primary.sort)
            assertTrue(".film" in plan.appliedUserRules)
        }

        // Reusable custom pipe token commutes with file filters
        val pipe1 = CommutativeGrammar.parsePlan(".d.pdf.güvenli", rules).primary
        val pipe2 = CommutativeGrammar.parsePlan(".güvenli.d.pdf", rules).primary
        listOf(pipe1, pipe2).forEach { intent ->
            assertEquals(CommandDomain.FILES, intent.domain)
            assertTrue("*.pdf" in intent.globPatterns)
            assertTrue(PipeActionFacet.SERVE_WIFI in intent.pipeActions)
            assertTrue(PipeActionFacet.SERVE_HTTPS in intent.pipeActions)
            assertTrue(PipeActionFacet.SERVE_PIN in intent.pipeActions)
        }

        // Recursive nested rule composition (.taze -> .film.today -> .vid.big.size.today)
        val nested = CommutativeGrammar.parsePlan(".d.taze", rules).primary
        assertEquals(CommandDomain.FILES, nested.domain)
        assertTrue(FileFilterFacet.VIDEO in nested.fileFilters)
        assertTrue(FileFilterFacet.BIG in nested.fileFilters)
        assertTrue(FileFilterFacet.TODAY in nested.fileFilters)
        assertEquals(SortFacet.SIZE_DESC, nested.sort)
    }

    @Test
    fun `parameterized and multi-step user grammar rules expand accurately`() {
        val rules = listOf(
            UserGrammarRule(".annem", ".w Annem '\$*'"),
            UserGrammarRule(".jira", ".g.url https://jira.example.com/browse/\$1"),
            UserGrammarRule(".odak", ".f.off ve .s.medya.20")
        )

        val msg = CommutativeGrammar.parsePlan(".annem yarın akşam görüşelim", rules).primary
        assertEquals(CommandDomain.WHATSAPP, msg.domain)
        assertEquals("Annem", msg.contactQuery)
        assertEquals("yarın akşam görüşelim", msg.messageBody)

        val jira = CommutativeGrammar.parsePlan(".jira ZAR-42", rules).primary
        assertEquals(CommandDomain.WEB, jira.domain)
        assertEquals(WebKindFacet.DIRECT_URL, jira.webKind)
        assertEquals("https://jira.example.com/browse/ZAR-42", jira.freeText)

        val chain = CommutativeGrammar.parsePlan(".odak", rules)
        assertEquals(2, chain.stages.size)
        assertEquals(CommandDomain.FLASHLIGHT, chain.stages[0].domain)
        assertEquals(PowerActionFacet.OFF, chain.stages[0].powerAction)
        assertEquals(CommandDomain.VOLUME, chain.stages[1].domain)
        assertEquals(20, chain.stages[1].volumeLevel)
    }

    @Test
    fun `five rules of consistency reject invalid rules and classify valid rules`() {
        val existing = listOf(
            UserGrammarRule(".film", ".vid.big.size"),
            UserGrammarRule(".alfa", ".beta")
        )

        // Valid composable rule
        val validComposable = UserGrammarEngine.validate(".güvenli", ".sun.https.pin", existing)
        assertTrue(validComposable.isValid)
        assertEquals(GrammarRuleKind.COMPOSABLE_FACET, validComposable.kind)
        assertTrue(validComposable.resolvedBadges.isNotEmpty())

        // Valid parameterized rule
        val validParam = UserGrammarEngine.validate(".annem", ".w Annem '\$*'", existing)
        assertTrue(validParam.isValid)
        assertEquals(GrammarRuleKind.PARAMETERIZED_TEMPLATE, validParam.kind)

        // Valid multi-step chain rule
        val validChain = UserGrammarEngine.validate(".odak", ".f.off ve .s.medya.20", existing)
        assertTrue(validChain.isValid)
        assertEquals(GrammarRuleKind.MULTI_STEP_CHAIN, validChain.kind)

        // Rule 1: Invalid dot syntax (spaces or double dot)
        val badSyntax = UserGrammarEngine.validate(".a.b", ".vid.big", existing)
        assertFalse(badSyntax.isValid)
        assertFalse(badSyntax.checks.first { it.id == ConsistencyRuleId.DOT_SYNTAX }.passed)

        // Rule 2: Core token shadowing forbidden (.d, .sun, .on, .kural)
        listOf(".d", ".sun", ".on", ".kural", ".izin").forEach { reserved ->
            val shadowed = UserGrammarEngine.validate(reserved, ".vid.big", existing)
            assertFalse("Expected $reserved to be rejected", shadowed.isValid)
            assertFalse(shadowed.checks.first { it.id == ConsistencyRuleId.NO_CORE_SHADOWING }.passed)
        }

        // Rule 3: Direct self-loop and indirect cycle forbidden
        val selfLoop = UserGrammarEngine.validate(".dongu", ".dongu.big", existing)
        assertFalse(selfLoop.isValid)
        assertFalse(selfLoop.checks.first { it.id == ConsistencyRuleId.ACYCLIC_GRAPH }.passed)

        val indirectCycle = UserGrammarEngine.validate(".beta", ".alfa.big", existing)
        assertFalse(indirectCycle.isValid)
        assertFalse(indirectCycle.checks.first { it.id == ConsistencyRuleId.ACYCLIC_GRAPH }.passed)

        // Rule 4: Unknown dot token rejected
        val unknownToken = UserGrammarEngine.validate(".testkural", ".bilinmeyenek", existing)
        assertFalse(unknownToken.isValid)
        assertFalse(unknownToken.checks.first { it.id == ConsistencyRuleId.VALID_TARGET_SEMANTICS }.passed)
    }

    @Test
    fun `kural cli parser and proactive autocomplete integrate user rules cleanly`() {
        val existing = listOf(UserGrammarRule(".film", ".vid.big.size", "Büyük videolar"))

        // Meta command .kural does NOT expand existing .film token
        val metaExpanded = UserGrammarEngine.expandInput(".kural.sil .film", existing)
        assertEquals(".kural.sil .film", metaExpanded.expandedText)
        assertTrue(metaExpanded.appliedTriggers.isEmpty())

        assertTrue(UserGrammarEngine.parseRuleCliCommand(".kural") is RuleCliAction.ListRules)
        assertEquals(
            RuleCliAction.DeleteRule(".film"),
            UserGrammarEngine.parseRuleCliCommand(".kural.sil .film")
        )
        assertEquals(
            RuleCliAction.CreateRule(".güvenli", ".sun.https.pin", "PIN yayını"),
            UserGrammarEngine.parseRuleCliCommand(".kural .güvenli '.sun.https.pin' 'PIN yayını'")
        )

        // Ghost autocomplete suggests user-defined .film on partial prefix .d.fi
        val plan = CommutativeGrammar.parsePlan(".d.fi", existing)
        val prediction = ProactiveSuggester.predict(".d.fi", plan, userGrammarRules = existing)
        assertEquals("lm", prediction.ghostSuffix)
        assertEquals(".d.film", prediction.acceptCompletionText)
    }

    @Test
    fun `os creature explorer searches, filters, sorts, and previews intents and settings`() {
        // Notification History zero-permission setting parses cleanly
        val notifHist = CommutativeGrammar.parsePlan(".b.bildirimgecmisi").primary
        assertEquals(CommandDomain.CONNECTIVITY, notifHist.domain)
        assertEquals(com.example.grammar.ConnectivityFacet.NOTIFICATION_HISTORY, notifHist.connectivityTarget)

        // Filter & sort System Settings by keyword + AZ/ZA
        val settingsFiltered = com.example.system.OsCreatureExplorer.querySettingCreatures(
            context = null,
            intent = CommutativeGrammar.parsePlan(".b.az bildirim").primary
        )
        assertTrue(settingsFiltered.any { it.commandHint == ".b.bildirimgecmisi" })
        assertTrue(settingsFiltered.any { it.commandHint == ".b.bildirim" })

        val settingsZa = com.example.system.OsCreatureExplorer.querySettingCreatures(
            context = null,
            intent = CommutativeGrammar.parsePlan(".b.za").primary
        )
        assertTrue(settingsZa.size > 20)
        assertTrue(
            com.example.grammar.ZarTokenizer.normalize(settingsZa.first().title) >=
                com.example.grammar.ZarTokenizer.normalize(settingsZa.last().title)
        )

        // Live custom Intent preview + Intent catalog search/sort
        val liveIntentItems = com.example.system.OsCreatureExplorer.queryIntentCreatures(
            context = null,
            intent = CommutativeGrammar.parsePlan(".i.view https://example.com").primary
        )
        assertTrue(liveIntentItems.isNotEmpty())
        assertEquals("https://example.com", liveIntentItems.first().dataUri)
    }

    @Test
    fun `self signed tls context caches per ip and avoids duplicate rsa keygen`() {
        val first = SelfSignedTlsHelper.createSslContext("192.168.1.99").getOrThrow()
        val second = SelfSignedTlsHelper.createSslContext("192.168.1.99").getOrThrow()
        assertTrue("Expected cached SSLContext instance reuse", first === second)
    }

    @Test
    fun `smart input engine detects phone numbers, inline messages, and existing contacts`() {
        // Hyphenated phone numbers must NOT be misread as subtraction by InstantCalculator
        assertNull(InstantCalculator.evaluate("0532-123-45-67"))
        assertNull(InstantCalculator.evaluate("+90 532 123 45 67"))
        assertNull(InstantCalculator.evaluate("(415) 555-2671"))
        // Real subtraction still works
        assertEquals("409", InstantCalculator.evaluate("532 - 123")?.formattedValue)

        // Standard Turkish mobile
        val mobile = SmartInputEngine.analyze("0532 123 45 67")
        assertNotNull(mobile)
        assertEquals(SmartEntityKind.PHONE_NUMBER, mobile!!.kind)
        assertEquals("0532 123 45 67", mobile.title)
        assertEquals("TR Mobil", mobile.statusChip)
        assertTrue(mobile.primaryAction?.command is SmartActionCommand.Dial)
        assertTrue(mobile.actions.any { it.command is SmartActionCommand.OpenWhatsApp })
        assertTrue(mobile.actions.any { it.command is SmartActionCommand.InsertContact })

        // Hyphenated & international + call center + emergency
        val hyphen = SmartInputEngine.analyze("0532-123-45-67")
        assertEquals(SmartEntityKind.PHONE_NUMBER, hyphen?.kind)
        assertEquals("0532 123 45 67", hyphen?.title)

        val intl = SmartInputEngine.analyze("+90 532 123 45 67")
        assertEquals(SmartEntityKind.PHONE_NUMBER, intl?.kind)
        assertEquals("+90 532 123 45 67", intl?.title)

        val callCenter = SmartInputEngine.analyze("444 0 333")
        assertEquals(SmartEntityKind.PHONE_NUMBER, callCenter?.kind)
        assertEquals("Çağrı Merkezi", callCenter?.statusChip)

        val emergency = SmartInputEngine.analyze("112")
        assertEquals(SmartEntityKind.PHONE_NUMBER, emergency?.kind)
        assertEquals("Acil Hat", emergency?.statusChip)

        // Phone + inline message promotes SMS to primary action with body
        val inlineMsg = SmartInputEngine.analyze("05321234567 merhaba akşam görüşelim")
        assertNotNull(inlineMsg)
        assertEquals(SmartEntityKind.PHONE_NUMBER, inlineMsg!!.kind)
        val smsCmd = inlineMsg.primaryAction?.command as? SmartActionCommand.SendSms
        assertNotNull(smsCmd)
        assertEquals("05321234567", smsCmd!!.phone)
        assertEquals("merhaba akşam görüşelim", smsCmd.body)

        // Cross-matching with user contacts shows contact name & ViewContact action
        val contacts = listOf(
            ContactEntry(
                id = "1",
                displayName = "Deniz Kaya",
                normalizedName = "deniz kaya",
                phones = listOf(ContactPhone("+90 532 123 45 67", "Mobil")),
                emails = listOf("deniz@firma.com")
            )
        )
        val matched = SmartInputEngine.analyze("05321234567", contacts = contacts)
        assertNotNull(matched)
        assertEquals("Kayıtlı Kişi", matched!!.statusChip)
        assertTrue(matched.subtitle.contains("Deniz Kaya"))
        assertTrue(matched.actions.any { it.command is SmartActionCommand.ViewContact })
        assertFalse(matched.actions.any { it.command is SmartActionCommand.InsertContact })
    }

    @Test
    fun `smart input engine understands structured entities and natural action intents`() {
        val contacts = listOf(
            ContactEntry(
                id = "1",
                displayName = "Ali Yılmaz",
                normalizedName = "ali yilmaz",
                phones = emptyList(),
                emails = listOf("ali@firma.com")
            )
        )
        val apps = listOf(
            InstalledApp(
                packageName = "com.whatsapp",
                activityName = "com.whatsapp.Main",
                label = "WhatsApp",
                normalizedLabel = "whatsapp",
                firstInstallTime = 0L,
                icon = null
            )
        )

        // Email + subject + contact match
        val email = SmartInputEngine.analyze("ali@firma.com toplantı notları", contacts = contacts)
        assertEquals(SmartEntityKind.EMAIL_ADDRESS, email?.kind)
        assertEquals("Kayıtlı Kişi", email?.statusChip)
        val emailCmd = email?.primaryAction?.command as? SmartActionCommand.SendEmail
        assertEquals("ali@firma.com", emailCmd?.address)
        assertEquals("toplantı notları", emailCmd?.subject)

        // Valid vs invalid TR IBAN Mod-97
        val validIban = SmartInputEngine.analyze("TR33 0006 1005 1978 6457 8413 26")
        assertEquals(SmartEntityKind.IBAN, validIban?.kind)
        assertEquals("Geçerli ✓", validIban?.statusChip)
        assertFalse(validIban!!.isWarningStatus)

        val badIban = SmartInputEngine.analyze("TR34 0006 1005 1978 6457 8413 26")
        assertEquals(SmartEntityKind.IBAN, badIban?.kind)
        assertTrue(badIban!!.isWarningStatus)

        // GPS coordinates
        val coords = SmartInputEngine.analyze("41.0082, 28.9784")
        assertEquals(SmartEntityKind.COORDINATES, coords?.kind)
        assertTrue(coords?.primaryAction?.command is SmartActionCommand.OpenUrl)

        // Bare domain & LAN IP
        val domain = SmartInputEngine.analyze("github.com/google")
        assertEquals(SmartEntityKind.URL_OR_DOMAIN, domain?.kind)
        assertEquals(
            "https://github.com/google",
            (domain?.primaryAction?.command as? SmartActionCommand.OpenUrl)?.url
        )

        val lanIp = SmartInputEngine.analyze("192.168.1.1:8080")
        assertEquals(SmartEntityKind.LOCAL_IP, lanIp?.kind)
        assertEquals(
            "http://192.168.1.1:8080",
            (lanIp?.primaryAction?.command as? SmartActionCommand.OpenUrl)?.url
        )

        // Alarm time & tomorrow calendar
        val alarm = SmartInputEngine.analyze("07:30 uyan")
        assertEquals(SmartEntityKind.TIME_ALARM, alarm?.kind)
        val alarmCmd = alarm?.primaryAction?.command as? SmartActionCommand.SetAlarm
        assertEquals(7, alarmCmd?.hour)
        assertEquals(30, alarmCmd?.minute)
        assertEquals("uyan", alarmCmd?.label)

        val tomorrowEvent = SmartInputEngine.analyze("yarın 09:00 doktor")
        assertEquals(SmartEntityKind.TIME_ALARM, tomorrowEvent?.kind)
        assertTrue(tomorrowEvent?.primaryAction?.command is SmartActionCommand.CreateCalendarEvent)

        // Countdown timer
        val timer = SmartInputEngine.analyze("15 dk çay")
        assertEquals(SmartEntityKind.DURATION_TIMER, timer?.kind)
        val timerCmd = timer?.primaryAction?.command as? SmartActionCommand.SetTimer
        assertEquals(900, timerCmd?.seconds)
        assertEquals("çay", timerCmd?.label)

        // HEX & RGB colors with live swatch
        val hexColor = SmartInputEngine.analyze("#0B57D0")
        assertEquals(SmartEntityKind.COLOR_CODE, hexColor?.kind)
        assertEquals(0xFF0B57D0L, hexColor?.previewColorArgb)

        val rgbColor = SmartInputEngine.analyze("rgb(255, 128, 0)")
        assertEquals(SmartEntityKind.COLOR_CODE, rgbColor?.kind)
        assertEquals("#FF8000", rgbColor?.title)

        // @handle & Android package ID
        val handle = SmartInputEngine.analyze("@zarlauncher")
        assertEquals(SmartEntityKind.SOCIAL_HANDLE, handle?.kind)

        val pkgInstalled = SmartInputEngine.analyze("com.whatsapp", installedApps = apps)
        assertEquals(SmartEntityKind.ANDROID_PACKAGE, pkgInstalled?.kind)
        assertEquals("Kurulu", pkgInstalled?.statusChip)
        assertTrue(pkgInstalled?.primaryAction?.command is SmartActionCommand.LaunchPackage)

        val pkgStore = SmartInputEngine.analyze("com.spotify.music", installedApps = apps)
        assertEquals(SmartEntityKind.ANDROID_PACKAGE, pkgStore?.kind)
        assertEquals("Play Store", pkgStore?.statusChip)
        assertTrue(pkgStore?.primaryAction?.command is SmartActionCommand.OpenPlayStore)

        // Natural translate, navigation, quick note
        val translate = SmartInputEngine.analyze("çevir ephemeral")
        assertEquals(SmartEntityKind.TRANSLATE_INTENT, translate?.kind)

        val route = SmartInputEngine.analyze("yol tarifi kadıköy")
        assertEquals(SmartEntityKind.MAP_NAVIGATION, route?.kind)
        assertEquals(
            WebKindFacet.NAVIGATE,
            (route?.primaryAction?.command as? SmartActionCommand.OpenWebSearch)?.kind
        )

        val note = SmartInputEngine.analyze("not: süt al")
        assertEquals(SmartEntityKind.QUICK_NOTE, note?.kind)
        assertEquals("süt al", (note?.primaryAction?.command as? SmartActionCommand.SaveNote)?.content)
    }

    @Test
    fun `lock screen commands parse commutatively and core token cannot be shadowed`() {
        listOf(".kilit", ".lock", ".ekrankilit", ".lockscreen", ".k.kilit", ".kilit.k").forEach { raw ->
            val intent = CommutativeGrammar.parsePlan(raw).primary
            assertEquals("Expected SYSTEM domain for $raw", CommandDomain.SYSTEM, intent.domain)
            assertTrue("Expected LOCK_SCREEN action for $raw", PipeActionFacet.LOCK_SCREEN in intent.pipeActions)
        }

        val shadowed = UserGrammarEngine.validate(".kilit", ".f.off", emptyList())
        assertFalse("Built-in .kilit token must not be shadowable", shadowed.isValid)
        assertFalse(shadowed.checks.first { it.id == ConsistencyRuleId.NO_CORE_SHADOWING }.passed)
    }

    @Test
    fun `os creature explorer exposes inline toggle ids for toggleable hardware actions`() {
        val allSettings = com.example.system.OsCreatureExplorer.querySettingCreatures(
            context = null,
            intent = CommutativeGrammar.parsePlan(".b").primary
        )
        val toggleIds = allSettings.mapNotNull { it.toggleId }.toSet()
        assertTrue(com.example.system.HardwareToggleId.TORCH in toggleIds)
        assertTrue(com.example.system.HardwareToggleId.WIFI in toggleIds)
        assertTrue(com.example.system.HardwareToggleId.BLUETOOTH in toggleIds)
        assertTrue(com.example.system.HardwareToggleId.DND in toggleIds)
        assertTrue(com.example.system.HardwareToggleId.RINGER_SILENT in toggleIds)
        assertTrue(com.example.system.HardwareToggleId.AUTO_ROTATE in toggleIds)
        assertTrue(com.example.system.HardwareToggleId.DOUBLE_TAP_LOCK in toggleIds)
    }

    @Test
    fun `home gesture config encodes, decodes, and supports full custom command repertoire`() {
        val defaults = com.example.system.HomeGestureConfig()
        assertEquals(
            com.example.system.HomeGestureAction.LOCK_SCREEN,
            defaults.bindingFor(com.example.system.HomeGestureTrigger.DOUBLE_TAP).action
        )
        assertEquals(
            com.example.system.HomeGestureAction.NOTIFICATION_SHADE,
            defaults.bindingFor(com.example.system.HomeGestureTrigger.SWIPE_DOWN).action
        )
        assertEquals(
            com.example.system.HomeGestureAction.HOME_MENU,
            defaults.bindingFor(com.example.system.HomeGestureTrigger.LONG_PRESS).action
        )

        val customized = defaults
            .withBinding(
                com.example.system.HomeGestureTrigger.SWIPE_LEFT,
                com.example.system.GestureBinding(
                    com.example.system.HomeGestureAction.CUSTOM_COMMAND,
                    ".d.new download"
                )
            )
            .withBinding(
                com.example.system.HomeGestureTrigger.TWO_FINGER_SWIPE_DOWN,
                com.example.system.GestureBinding(com.example.system.HomeGestureAction.TOGGLE_TORCH)
            )

        val decoded = com.example.system.HomeGestureConfig.decode(customized.encode())
        val swipeLeft = decoded.bindingFor(com.example.system.HomeGestureTrigger.SWIPE_LEFT)
        assertEquals(com.example.system.HomeGestureAction.CUSTOM_COMMAND, swipeLeft.action)
        assertEquals(".d.new download", swipeLeft.customCommand)
        assertEquals(
            com.example.system.HomeGestureAction.TOGGLE_TORCH,
            decoded.bindingFor(com.example.system.HomeGestureTrigger.TWO_FINGER_SWIPE_DOWN).action
        )
    }

    @Test
    fun `home widget entries serialize and clamp resize bounds cleanly`() {
        val list = listOf(
            com.example.system.HomeWidgetEntry(101, "com.example/.ClockWidget", "Saat", heightDp = 180, fullWidth = true, orderIndex = 0),
            com.example.system.HomeWidgetEntry(102, "com.example/.WeatherWidget", "Hava", heightDp = 240, fullWidth = false, orderIndex = 1)
        )
        val restored = com.example.system.HomeWidgetEntry.decodeList(
            com.example.system.HomeWidgetEntry.encodeList(list)
        )
        assertEquals(2, restored.size)
        assertEquals(180, restored[0].heightDp)
        assertTrue(restored[0].fullWidth)
        assertEquals(240, restored[1].heightDp)
        assertFalse(restored[1].fullWidth)
    }

    @Test
    fun `notification shade, quick settings, widget, wallpaper, and gesture commands parse without colliding with volume panel`() {
        val shade = CommutativeGrammar.parsePlan(".bildirimpaneli").primary
        assertEquals(CommandDomain.SYSTEM, shade.domain)
        assertTrue(PipeActionFacet.NOTIFICATION_SHADE in shade.pipeActions)

        val qs = CommutativeGrammar.parsePlan(".qs").primary
        assertEquals(CommandDomain.SYSTEM, qs.domain)
        assertTrue(PipeActionFacet.QUICK_SETTINGS in qs.pipeActions)

        val widget = CommutativeGrammar.parsePlan(".widget").primary
        assertEquals(CommandDomain.SYSTEM, widget.domain)
        assertTrue(PipeActionFacet.WIDGETS in widget.pipeActions)

        val wallpaper = CommutativeGrammar.parsePlan(".duvar").primary
        assertEquals(CommandDomain.SYSTEM, wallpaper.domain)
        assertTrue(PipeActionFacet.WALLPAPER in wallpaper.pipeActions)

        val gesture = CommutativeGrammar.parsePlan(".hareket").primary
        assertEquals(CommandDomain.SYSTEM, gesture.domain)
        assertTrue(PipeActionFacet.GESTURES in gesture.pipeActions)

        // Ensure .s.panel still parses as Volume Panel (no regression!)
        val volPanel = CommutativeGrammar.parsePlan(".s.panel").primary
        assertEquals(CommandDomain.VOLUME, volPanel.domain)
        assertEquals(com.example.grammar.VolumeActionFacet.PANEL, volPanel.volumeAction)
    }

    @Test
    fun `builtin clock widget config and borderless thin card frame styles roundtrip cleanly`() {
        val clock = com.example.system.HomeWidgetEntry.createBuiltInClock(orderIndex = 0).copy(
            frameStyle = com.example.system.WidgetFrameStyle.THIN,
            clockConfig = com.example.system.ClockWidgetConfig(
                showDate = true,
                showBattery = false,
                showSeconds = true,
                alignment = com.example.system.ClockAlignment.START,
                fontScale = 1.25f
            )
        )
        assertTrue(clock.isBuiltInClock)
        assertEquals(com.example.system.WidgetFrameStyle.CARD, clock.frameStyle.next())
        assertEquals(com.example.system.WidgetFrameStyle.NONE, clock.frameStyle.next().next())

        val restored = com.example.system.HomeWidgetEntry.decodeList(
            com.example.system.HomeWidgetEntry.encodeList(listOf(clock))
        ).single()

        assertTrue(restored.isBuiltInClock)
        assertEquals(com.example.system.WidgetFrameStyle.THIN, restored.frameStyle)
        assertTrue(restored.clockConfig.showDate)
        assertFalse(restored.clockConfig.showBattery)
        assertTrue(restored.clockConfig.showSeconds)
        assertEquals(com.example.system.ClockAlignment.START, restored.clockConfig.alignment)
        assertEquals(1.25f, restored.clockConfig.fontScale, 0.001f)

        // Legacy 6-column entries default to NONE (borderless) frame style
        val legacy = com.example.system.HomeWidgetEntry.decodeList("42|com.foo/.Widget|Notlar|160|true|0").single()
        assertEquals(com.example.system.WidgetFrameStyle.NONE, legacy.frameStyle)
        assertFalse(legacy.isBuiltInClock)
    }

    @Test
    fun `graduated left swipe ladder transitions smoothly across all five stages and flags delete as dangerous`() {
        assertEquals(com.example.ui.components.GraduatedSwipeStage.NONE, com.example.ui.components.GraduatedSwipeStage.fromLeftDragDp(12f))
        assertEquals(com.example.ui.components.GraduatedSwipeStage.SHARE, com.example.ui.components.GraduatedSwipeStage.fromLeftDragDp(48f))
        assertEquals(com.example.ui.components.GraduatedSwipeStage.COPY, com.example.ui.components.GraduatedSwipeStage.fromLeftDragDp(100f))
        assertEquals(com.example.ui.components.GraduatedSwipeStage.WIFI_SERVE, com.example.ui.components.GraduatedSwipeStage.fromLeftDragDp(155f))
        assertEquals(com.example.ui.components.GraduatedSwipeStage.MOVE_OR_RENAME, com.example.ui.components.GraduatedSwipeStage.fromLeftDragDp(210f))
        val deleteStage = com.example.ui.components.GraduatedSwipeStage.fromLeftDragDp(265f)
        assertEquals(com.example.ui.components.GraduatedSwipeStage.DELETE, deleteStage)
        assertTrue(deleteStage.isDangerous)
        assertFalse(com.example.ui.components.GraduatedSwipeStage.SHARE.isDangerous)
        assertFalse(com.example.ui.components.GraduatedSwipeStage.COPY.isDangerous)
    }

    @Test
    fun `home widget widthFraction persists smoothly and stays backward compatible`() {
        val custom = com.example.system.HomeWidgetEntry(
            appWidgetId = 55,
            providerFlatName = "com.example/.NotesWidget",
            label = "Notlar",
            heightDp = 210,
            fullWidth = false,
            orderIndex = 0,
            widthFraction = 0.72f
        )
        val restored = com.example.system.HomeWidgetEntry.decodeList(
            com.example.system.HomeWidgetEntry.encodeList(listOf(custom))
        ).single()
        assertEquals(210, restored.heightDp)
        assertEquals(0.72f, restored.widthFraction, 0.005f)
        assertFalse(restored.fullWidth)

        // Clamps out-of-range fractions cleanly
        val clamped = com.example.system.HomeWidgetEntry.decodeList(
            "77|com.foo/.W|Test|999|false|0|NONE|1,1,0,CENTER,1.0|0.10"
        ).single()
        assertEquals(com.example.system.HomeWidgetEntry.MAX_HEIGHT_DP, clamped.heightDp)
        assertEquals(com.example.system.HomeWidgetEntry.MIN_WIDTH_FRACTION, clamped.widthFraction, 0.001f)
    }

    @Test
    fun `smart search matcher supports initials, 1-typo tolerance, strict toggle, and span highlights`() {
        // Initials & CamelCase
        assertEquals(
            com.example.grammar.SmartSearchMatcher.MatchKind.INITIALS,
            com.example.grammar.SmartSearchMatcher.match("Google Maps", "google maps", "gm", fuzzyEnabled = true)
        )
        assertEquals(
            com.example.grammar.SmartSearchMatcher.MatchKind.INITIALS,
            com.example.grammar.SmartSearchMatcher.match("WhatsApp", "whatsapp", "wa", fuzzyEnabled = true)
        )
        assertEquals(
            com.example.grammar.SmartSearchMatcher.MatchKind.INITIALS,
            com.example.grammar.SmartSearchMatcher.match("YouTube Music", "youtube music", "ytm", fuzzyEnabled = true)
        )

        // 1-typo / transposition tolerance
        assertEquals(
            com.example.grammar.SmartSearchMatcher.MatchKind.FUZZY_TYPO,
            com.example.grammar.SmartSearchMatcher.match("WhatsApp", "whatsapp", "whtas", fuzzyEnabled = true)
        )
        assertEquals(
            com.example.grammar.SmartSearchMatcher.MatchKind.FUZZY_TYPO,
            com.example.grammar.SmartSearchMatcher.match("Telegram", "telegram", "telegran", fuzzyEnabled = true)
        )

        // Strict mode disables initials & typos
        assertEquals(
            com.example.grammar.SmartSearchMatcher.MatchKind.NONE,
            com.example.grammar.SmartSearchMatcher.match("Google Maps", "google maps", "gm", fuzzyEnabled = false)
        )
        assertEquals(
            com.example.grammar.SmartSearchMatcher.MatchKind.NONE,
            com.example.grammar.SmartSearchMatcher.match("Telegram", "telegram", "telegran", fuzzyEnabled = false)
        )

        // Highlight spans
        val highlighted = com.example.grammar.SmartSearchMatcher.highlightText(
            text = "Google Maps",
            query = "maps",
            highlightColor = androidx.compose.ui.graphics.Color.Blue,
            enabled = true
        )
        assertEquals("Google Maps", highlighted.text)
        assertTrue(highlighted.spanStyles.isNotEmpty())
    }

    @Test
    fun `quick toggles widget, app drawer gesture, and clutter-free preference defaults behave cleanly`() {
        // Built-in Quick Toggles widget roundtrip
        val togglesWidget = com.example.system.HomeWidgetEntry.createBuiltInToggles(orderIndex = 1)
        assertTrue(togglesWidget.isBuiltInToggles)
        assertTrue(togglesWidget.isBuiltIn)
        val restored = com.example.system.HomeWidgetEntry.decodeList(
            com.example.system.HomeWidgetEntry.encodeList(listOf(togglesWidget))
        ).single()
        assertTrue(restored.isBuiltInToggles)
        assertEquals(togglesWidget.appWidgetId, restored.appWidgetId)

        // APP_DRAWER gesture binding roundtrip
        val cfg = com.example.system.HomeGestureConfig().withBinding(
            com.example.system.HomeGestureTrigger.SWIPE_UP,
            com.example.system.GestureBinding(com.example.system.HomeGestureAction.APP_DRAWER)
        )
        val decodedCfg = com.example.system.HomeGestureConfig.decode(cfg.encode())
        assertEquals(
            com.example.system.HomeGestureAction.APP_DRAWER,
            decodedCfg.bindingFor(com.example.system.HomeGestureTrigger.SWIPE_UP).action
        )

        // Clutter-free default verification: Home extras OFF by default, visual polish ON by default
        val defaults = com.example.data.ZarPreferences()
        assertTrue(defaults.dynamicColorEnabled)
        assertTrue(defaults.translucentSurfaces)
        assertTrue(defaults.showFileThumbnails)
        assertTrue(defaults.highlightMatchText)
        assertTrue(defaults.fuzzySearchEnabled)
        assertTrue(defaults.dismissKeyboardOnScroll)
        assertFalse(defaults.autoFocusKeyboard)
        assertFalse(defaults.autoLaunchSingleApp)
        assertFalse(defaults.showFavoriteAppsRow)
        assertFalse(defaults.showQuickCommandStrip)
        assertFalse(defaults.showClipboardPill)
        assertTrue(defaults.bangsEnabled)
        assertTrue(defaults.clipboardHistoryEnabled)
        assertTrue(defaults.capsuleGesturesEnabled)
        assertTrue(defaults.workspacesEnabled)
        assertTrue(defaults.thumbFirstResults)
        assertTrue(defaults.cursorScrubberEnabled)
        assertTrue(defaults.dotQuickMenuEnabled)
        assertTrue(defaults.springAnimationsEnabled)
        assertTrue(defaults.capsuleAuraEnabled)
        assertTrue(defaults.frostedGlassBlurEnabled)
        assertTrue(defaults.dynamicStatusPillEnabled)
    }

    @Test
    fun `bang engine resolves built-in and custom templates cleanly without hijacking bare words or dot commands`() {
        val custom = listOf(
            com.example.grammar.BangEntry(
                trigger = "td",
                label = "TDK",
                urlTemplate = "https://sozluk.gov.tr/?ara={q}"
            ),
            com.example.grammar.BangEntry(
                trigger = "yt",
                label = "Invidious",
                urlTemplate = "https://yewtu.be/search?q={q}"
            )
        )

        // Custom override takes priority over built-in yt
        val ytMatch = com.example.grammar.BangEngine.resolve("yt lo-fi chill", custom, enabled = true)
        assertNotNull(ytMatch)
        assertEquals("Invidious", ytMatch!!.entry.label)
        assertEquals("lo-fi chill", ytMatch.query)
        assertEquals("https://yewtu.be/search?q=lo-fi+chill", ytMatch.resolvedUrl)

        // Single-dot prefix (.) works natively on mobile keyboards without switching to symbols
        val ghMatch = com.example.grammar.BangEngine.resolve(".gh jetpack compose", custom, enabled = true)
        assertNotNull(ghMatch)
        assertEquals("GitHub", ghMatch!!.entry.label)
        assertEquals("https://github.com/search?q=jetpack+compose", ghMatch.resolvedUrl)

        // Custom {q} shortcut works both prefix-free and with single dot
        val tdMatch = com.example.grammar.BangEngine.resolve("td zarif", custom, enabled = true)
        assertNotNull(tdMatch)
        assertEquals("https://sozluk.gov.tr/?ara=zarif", tdMatch!!.resolvedUrl)

        val tdDotMatch = com.example.grammar.BangEngine.resolve(".td zarif", custom, enabled = true)
        assertNotNull(tdDotMatch)
        assertEquals("https://sozluk.gov.tr/?ara=zarif", tdDotMatch!!.resolvedUrl)

        // Disabled toggle returns null
        assertNull(com.example.grammar.BangEngine.resolve("gh compose", custom, enabled = false))

        // Bare trigger without query returns null so app/contact search is untouched
        assertNull(com.example.grammar.BangEngine.resolve("yt", custom, enabled = true))
        assertNull(com.example.grammar.BangEngine.resolve("yt   ", custom, enabled = true))

        // Non-bang dot commands and multi-dot chains never resolve as quick search shortcuts
        assertNull(com.example.grammar.BangEngine.resolve(".d rapor", custom, enabled = true))
        assertNull(com.example.grammar.BangEngine.resolve(".g.harita kahve", custom, enabled = true))

        // Encode/decode roundtrip for custom bangs
        val restored = com.example.grammar.BangEngine.decodeCustomList(
            com.example.grammar.BangEngine.encodeCustomList(custom)
        )
        assertEquals(2, restored.size)
        assertEquals("td", restored[0].trigger)
        assertEquals("https://sozluk.gov.tr/?ara={q}", restored[0].urlTemplate)
    }

    @Test
    fun `clipboard vault, snippets, and multi-workspace persistence models roundtrip cleanly`() {
        val vault = listOf(
            com.example.data.ClipboardVaultEntry("id1", "TR12 0001 0002\nMulti-line | text", 1700000001L),
            com.example.data.ClipboardVaultEntry("id2", "https://zar.app", 1700000002L)
        )
        val restoredVault = com.example.data.ClipboardVaultEntry.decodeList(
            com.example.data.ClipboardVaultEntry.encodeList(vault)
        )
        assertEquals(vault, restoredVault)

        val snippets = listOf(
            com.example.data.SnippetEntry("iban", "Ana IBAN", "TR33 0006 1005 1978 6457 8413 26"),
            com.example.data.SnippetEntry("adres", "Ev Adresi", "Kadıköy\nİstanbul")
        )
        val restoredSnippets = com.example.data.SnippetEntry.decodeList(
            com.example.data.SnippetEntry.encodeList(snippets)
        )
        assertEquals(snippets, restoredSnippets)

        val spaces = com.example.data.WorkspaceSpace.defaultSpaces(
            initialWidgets = listOf(com.example.system.HomeWidgetEntry.createBuiltInClock(orderIndex = 0))
        )
        val restoredSpaces = com.example.data.WorkspaceSpace.decodeList(
            com.example.data.WorkspaceSpace.encodeList(spaces)
        )
        assertEquals(3, restoredSpaces.size)
        assertEquals("Ev", restoredSpaces[0].name)
        assertEquals(1, restoredSpaces[0].homeWidgets.size)
        assertEquals("İş", restoredSpaces[1].name)
        assertEquals("Odak", restoredSpaces[2].name)
    }

    @Test
    fun `power-user dot commands parse cleanly and preserve file apk extension filtering`() {
        // .net / .ip
        val netCmd = CommutativeGrammar.parsePlan(".net").primary
        assertEquals(CommandDomain.SYSTEM, netCmd.domain)
        assertTrue(PipeActionFacet.NETWORK_INFO in netCmd.pipeActions)

        val ipCmd = CommutativeGrammar.parsePlan(".ip").primary
        assertEquals(CommandDomain.SYSTEM, ipCmd.domain)
        assertTrue(PipeActionFacet.NETWORK_INFO in ipCmd.pipeActions)

        // .ping google.com
        val pingCmd = CommutativeGrammar.parsePlan(".ping google.com").primary
        assertEquals(CommandDomain.SYSTEM, pingCmd.domain)
        assertTrue(PipeActionFacet.PING in pingCmd.pipeActions)
        assertTrue(pingCmd.freeWords.contains("google.com"))

        // .apk whatsapp -> APK export action
        val apkExport = CommutativeGrammar.parsePlan(".apk whatsapp").primary
        assertEquals(CommandDomain.SYSTEM, apkExport.domain)
        assertTrue(PipeActionFacet.APK_EXPORT in apkExport.pipeActions)
        assertTrue(apkExport.freeWords.contains("whatsapp"))

        // .d.apk MUST stay in FILES domain with *.apk glob (do not hijack to APK_EXPORT!)
        val fileApk = CommutativeGrammar.parsePlan(".d.apk").primary
        assertEquals(CommandDomain.FILES, fileApk.domain)
        assertTrue("*.apk" in fileApk.globPatterns)
        assertFalse(PipeActionFacet.APK_EXPORT in fileApk.pipeActions)

        // .d.dup and .d.zipla
        val dupCmd = CommutativeGrammar.parsePlan(".d.dup").primary
        assertEquals(CommandDomain.FILES, dupCmd.domain)
        assertTrue(FileFilterFacet.DUPLICATES in dupCmd.fileFilters)

        val zipCmd = CommutativeGrammar.parsePlan(".d.zipla").primary
        assertEquals(CommandDomain.FILES, zipCmd.domain)
        assertTrue(PipeActionFacet.ZIP_CREATE in zipCmd.pipeActions)

        // .alan iş
        val spaceCmd = CommutativeGrammar.parsePlan(".alan iş").primary
        assertEquals(CommandDomain.SYSTEM, spaceCmd.domain)
        assertTrue(PipeActionFacet.WORKSPACES in spaceCmd.pipeActions)
        assertTrue(spaceCmd.freeWords.contains("iş"))

        // .çiz / .sketch
        val sketchCmd = CommutativeGrammar.parsePlan(".çiz").primary
        assertEquals(CommandDomain.SYSTEM, sketchCmd.domain)
        assertTrue(PipeActionFacet.QUICK_SKETCH in sketchCmd.pipeActions)

        // .pano and .şablon
        val panoCmd = CommutativeGrammar.parsePlan(".pano").primary
        assertEquals(CommandDomain.CLIPBOARD, panoCmd.domain)

        val sablonCmd = CommutativeGrammar.parsePlan(".şablon").primary
        assertEquals(CommandDomain.CLIPBOARD, sablonCmd.domain)
        assertTrue(PipeActionFacet.SNIPPETS in sablonCmd.pipeActions)
    }

    @Test
    fun `preview syntax highlighter styles keywords strings comments numbers and search matches`() {
        assertTrue(PreviewSyntaxHighlighter.isCodeExtension("kt"))
        assertTrue(PreviewSyntaxHighlighter.isCodeExtension("JSON"))
        assertFalse(PreviewSyntaxHighlighter.isCodeExtension("txt"))

        val kwColor = Color.Blue
        val strColor = Color.Green
        val cmtColor = Color.Gray
        val numColor = Color.Cyan
        val matchBg = Color.Yellow
        val matchFg = Color.Black

        val line = "val count = 42 // \"hello\" count"
        val highlighted = PreviewSyntaxHighlighter.highlightLine(
            line = line,
            extension = "kt",
            searchQuery = "count",
            keywordColor = kwColor,
            stringColor = strColor,
            commentColor = cmtColor,
            numberColor = numColor,
            matchBgColor = matchBg,
            matchFgColor = matchFg
        )

        assertEquals(line, highlighted.text)
        assertTrue(highlighted.spanStyles.any { it.item.color == kwColor && it.start == 0 && it.end == 3 })
        assertTrue(highlighted.spanStyles.any { it.item.color == numColor && it.start == 12 && it.end == 14 })
        assertTrue(highlighted.spanStyles.any { it.item.color == cmtColor && it.start == 15 && it.end == line.length })
        val searchSpans = highlighted.spanStyles.filter { it.item.background == matchBg && it.item.color == matchFg }
        assertEquals(2, searchSpans.size)
    }

    @Test
    fun `live token pills extract roles accurately and remove selected token cleanly`() {
        val raw = ".d.pdf.sun rapor"
        val pills = com.example.ui.components.extractLiveTokenPills(raw)
        assertEquals(3, pills.size)
        assertEquals(".d", pills[0].raw)
        assertEquals(com.example.ui.components.TokenPillRole.DOMAIN, pills[0].role)
        assertEquals(".pdf", pills[1].raw)
        assertEquals(com.example.ui.components.TokenPillRole.MODIFIER, pills[1].role)
        assertEquals(".sun", pills[2].raw)
        assertEquals(com.example.ui.components.TokenPillRole.PIPE, pills[2].role)

        val afterRemove = com.example.ui.components.removeTokenRange(raw, pills[1].startIndex, pills[1].endIndex)
        assertEquals(".d.sun rapor", afterRemove)
    }

    @Test
    fun `wallpaper preset luminance auto-contrast distinguishes dark and daylight presets`() {
        assertTrue(com.example.system.WallpaperPreset.NIGHT_OCEAN.isDarkBackdrop(0f))
        assertFalse(com.example.system.WallpaperPreset.DAYLIGHT_MIST.isDarkBackdrop(0f))
        assertFalse(com.example.system.WallpaperPreset.PAPER_WARMTH.isDarkBackdrop(0f))
        // Heavy dark scrim flips bright daylight wallpaper into dark backdrop automatically
        assertTrue(com.example.system.WallpaperPreset.DAYLIGHT_MIST.isDarkBackdrop(0.65f))
    }
}

package com.example

import com.example.grammar.CommandDomain
import com.example.grammar.CommutativeGrammar
import com.example.grammar.FileFilterFacet
import com.example.grammar.InstantCalculator
import com.example.grammar.PipeActionFacet
import com.example.grammar.PowerActionFacet
import com.example.grammar.SortFacet
import com.example.grammar.VolumeChannelFacet
import com.example.server.SelfSignedTlsHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

import com.example.grammar.ConsistencyRuleId
import com.example.grammar.GrammarRuleKind
import com.example.grammar.ProactiveSuggester
import com.example.grammar.RuleCliAction
import com.example.grammar.UserGrammarEngine
import com.example.grammar.UserGrammarRule
import com.example.grammar.WebKindFacet
import org.junit.Assert.assertFalse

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
}




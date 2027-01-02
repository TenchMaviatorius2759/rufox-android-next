package org.rufox.next.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainLogicTest {
    @Test
    fun autoNameExtractsKnownBrandsAndFallback() {
        assertEquals("YouTube", RufoxTabGroupName.suggestFromUrls(listOf("https://m.youtube.com/watch?v=1"), emptySet()))
        assertEquals("GitHub", RufoxTabGroupName.suggestFromUrls(listOf("https://github.com/org/repo"), emptySet()))
        assertEquals("СберБанк", RufoxTabGroupName.suggestFromUrls(listOf("https://online.sberbank.ru"), emptySet()))
        assertEquals("Группа 1", RufoxTabGroupName.suggestFromUrls(listOf("about:blank"), emptySet()))
        assertEquals("Группа 2", RufoxTabGroupName.suggestFromUrls(listOf("about:blank"), setOf("Группа 1")))
    }

    @Test
    fun ministryPolicyDetectsOverlapsAndRejectsIp() {
        val cfg = MinistryCertConfig(
            zoneRuEnabled = true,
            zoneRfEnabled = true,
            zoneSuEnabled = false,
            customDomains = listOf("bank.com", "online.sberbank.ru")
        )
        assertTrue(MinistryCertPolicy.coveringRules("online.sberbank.ru", cfg).contains("Зона .ru"))
        assertTrue(MinistryCertPolicy.coveringRules("bank.com", cfg).isEmpty())
        assertTrue(MinistryCertPolicy.validateNewDomain("192.168.1.1", cfg) is MinistryCertPolicy.DomainValidation.Invalid)
        assertTrue(MinistryCertPolicy.validateNewDomain("test.ru", cfg) is MinistryCertPolicy.DomainValidation.Invalid)
        assertTrue(MinistryCertPolicy.validateNewDomain("tochka.com", cfg) is MinistryCertPolicy.DomainValidation.Valid)
        assertFalse(MinistryCertPolicy.isEnabled(MinistryCertConfig(false, false, false, emptyList())))
    }

    @Test
    fun tabPartitionIsolatesContainersAndPrunesEmptyGroups() {
        val tabs = listOf(
            RufoxTab("t1", "https://github.com", "GH", groupId = "g1", createdAt = 1),
            RufoxTab("t2", "https://4pda.to", "4PDA", createdAt = 2),
            RufoxTab("t3", "https://github.com/a", "Act", groupId = "g1", createdAt = 3),
            RufoxTab("t4", "https://sberbank.ru", "SB", contextId = "bank", createdAt = 4)
        )
        val groups = listOf(
            RufoxTabGroup("g1", "GitHub", 0xFFC5B8FF),
            RufoxTabGroup("g2", "Empty", 0xFFF28B82)
        )
        assertEquals(3, TabPartitionLogic.countableNormalTabs(tabs).size)
        val swipeOrder = TabPartitionLogic.orderedSwipeTabs(tabs, groups, tabs[0])
        assertEquals(listOf("t1", "t3", "t2"), swipeOrder.map { it.id })
        assertEquals(listOf("g1"), TabPartitionLogic.pruneEmptyGroups(tabs, groups).map { it.id })
    }

    @Test
    fun searchSettingsAndHistoryRangesWorkCorrectly() {
        val custom = SearchEngineConfig("my", "Custom", "C", "https://search.example/?q={query}", enabled = true)
        val search = SearchSettings(defaultEngineId = "my", engines = RufoxDefaults.searchEngines + custom)
        assertEquals("https://search.example/?q=rufox", RufoxUrlResolver.resolveInput("rufox", search.activeEngine()))
        val now = 10_000_000_000L
        assertEquals(0L, HistoryClearRange.ALL_TIME.cutoffMillis(now))
        assertEquals(now - 3_600_000L, HistoryClearRange.LAST_HOUR.cutoffMillis(now))
        assertTrue(RufoxDefaults.homeShortcuts.isEmpty())
        assertTrue(RufoxDefaults.homeFolders.isEmpty())
        assertFalse(RufoxUrlResolver.isSafeNavigableUrl("javascript:alert(1)"))
        assertFalse(RufoxUrlResolver.isSafeNavigableUrl("file:///etc/passwd"))
        assertTrue(RufoxUrlResolver.isSafeNavigableUrl("https://sberbank.ru"))
        assertTrue(RufoxUrlResolver.isSafeNavigableUrl("about:config"))
        assertEquals(
            "rufox-banking",
            RufoxUrlResolver.findAutoContainerId("https://online.sberbank.ru", RufoxDefaults.containers)
        )
        assertEquals("example.co.uk", RufoxUrlResolver.baseDomain("sub.www.example.co.uk"))
        assertEquals("sberbank.ru", RufoxUrlResolver.baseDomain("online.sberbank.ru"))
        assertTrue(RufoxContainerSpec.isValidContextId("rufox-banking"))
        assertTrue(RufoxContainerSpec.isValidContainerStoreId("geckoview-context-rufox-banking"))
        assertFalse(RufoxContainerSpec.isValidContextId("invalid-id"))
        assertEquals(DnsMode.OFF, BrowserSettings().dns.mode)
        assertEquals(TrackingProtectionLevel.STANDARD, BrowserSettings().trackingLevel)
        assertTrue(RufoxUrlResolver.isSafeExtensionPageUrl("moz-extension://1234/options.html"))
        assertFalse(RufoxUrlResolver.isSafeNavigableUrl("moz-extension://1234/options.html"))
        assertTrue(RufoxGeckoPrefsCatalog.specs.size >= 15)
        assertTrue(RufoxGeckoPrefsCatalog.telemetryKeys.isNotEmpty())
        val hostPerms = SiteHostPermissions(camera = PermissionPolicy.ALLOW, notifications = PermissionPolicy.BLOCK)
        assertEquals(2, hostPerms.overrideCount())
        assertEquals(0, SiteHostPermissions().overrideCount())
    }

    @Test
    fun stressTest1000TabsPartitionIsolationAndSwipeBoundaries() {
        val containers = RufoxDefaults.containers
        val groups = (1..40).map { idx ->
            RufoxTabGroup(
                id = "g$idx",
                title = "Group $idx",
                colorArgb = RufoxDefaults.groupPalette[idx % RufoxDefaults.groupPalette.size],
                isPrivate = idx > 30
            )
        }
        val tabs = buildList<RufoxTab> {
            for (i in 1..600) {
                val gid = if (i % 3 == 0) "g${(i % 30) + 1}" else null
                add(RufoxTab("n$i", "https://site$i.example/page", "N$i", groupId = gid, createdAt = i.toLong()))
            }
            for (i in 1..200) {
                val gid = if (i % 4 == 0) "g${31 + (i % 10)}" else null
                add(RufoxTab("p$i", "https://priv$i.example/", "P$i", isPrivate = true, groupId = gid, createdAt = (600 + i).toLong()))
            }
            for (i in 1..200) {
                val cid = containers[i % containers.size].id
                add(RufoxTab("c$i", "https://ctx$i.example/", "C$i", contextId = cid, createdAt = (800 + i).toLong()))
            }
        }
        assertEquals(600, TabPartitionLogic.countableNormalTabs(tabs).size)
        val normalOrdered = TabPartitionLogic.orderedSwipeTabs(tabs, groups, tabs.first { it.id == "n1" })
        assertEquals(600, normalOrdered.size)
        assertTrue(normalOrdered.all { !it.isPrivate && it.contextId == null })

        val privOrdered = TabPartitionLogic.orderedSwipeTabs(tabs, groups, tabs.first { it.id == "p1" })
        assertEquals(200, privOrdered.size)
        assertTrue(privOrdered.all { it.isPrivate })

        val targetCid = containers.first().id
        val ctxOrdered = TabPartitionLogic.orderedSwipeTabs(tabs, groups, tabs.first { it.contextId == targetCid })
        assertEquals(50, ctxOrdered.size)
        assertTrue(ctxOrdered.all { !it.isPrivate && it.contextId == targetCid })

        val pruned = TabPartitionLogic.pruneEmptyGroups(tabs, groups + RufoxTabGroup("ghost", "Ghost", 0xFF000000))
        assertFalse(pruned.any { it.id == "ghost" })
    }

    @Test
    fun stressTestMinistry100DomainLimitAndUrlSecurityMatrix() {
        val fullDomains = (1..100).map { "bank$it.com" }
        val cfg = MinistryCertConfig(
            zoneRuEnabled = true,
            zoneRfEnabled = true,
            zoneSuEnabled = true,
            customDomains = fullDomains
        )
        assertTrue(MinistryCertPolicy.validateNewDomain("bank101.com", cfg) is MinistryCertPolicy.DomainValidation.Invalid)
        assertTrue(MinistryCertPolicy.validateNewDomain("bank50.com", cfg) is MinistryCertPolicy.DomainValidation.Invalid)
        assertTrue(MinistryCertPolicy.validateNewDomain("::1", cfg) is MinistryCertPolicy.DomainValidation.Invalid)

        val unsafeUrls = listOf(
            "javascript:void(0)",
            "JAVASCRIPT:alert(1)",
            "data:text/html,<script>alert(1)</script>",
            "file:///etc/hosts",
            "content://org.rufox.next/secret",
            "intent://scan/#Intent;end",
            "vbscript:msgbox(1)",
            "about:blank#evil"
        )
        unsafeUrls.forEach { bad ->
            if (!bad.startsWith("about:blank")) {
                assertFalse("Must reject $bad", RufoxUrlResolver.isSafeNavigableUrl(bad))
            }
        }
    }

    @Test
    fun historyNavigationSkipsSamePageHashDuplicatesAndAboutBlank() {
        val youtubeOnlySamePage = listOf(
            TabHistoryEntry(0, "about:blank", "about:blank", false),
            TabHistoryEntry(1, "Video", "https://m.youtube.com/watch?v=fskfBFvnSTo", false),
            TabHistoryEntry(2, "Video", "https://m.youtube.com/watch?v=fskfBFvnSTo#bottom-sheet", false),
            TabHistoryEntry(3, "Video", "https://m.youtube.com/watch?v=fskfBFvnSTo#", true),
            TabHistoryEntry(4, "Video", "https://m.youtube.com/watch?v=fskfBFvnSTo#comments", false)
        )
        assertNull(TabHistoryNavigationLogic.resolveBackTargetIndex(youtubeOnlySamePage, "https://m.youtube.com/watch?v=fskfBFvnSTo#"))
        assertNull(TabHistoryNavigationLogic.resolveForwardTargetIndex(youtubeOnlySamePage, "https://m.youtube.com/watch?v=fskfBFvnSTo#"))
        assertTrue(TabHistoryNavigationLogic.filteredMenuEntries(youtubeOnlySamePage, "https://m.youtube.com/watch?v=fskfBFvnSTo#", forward = false).isEmpty())
        assertTrue(TabHistoryNavigationLogic.filteredMenuEntries(youtubeOnlySamePage, "https://m.youtube.com/watch?v=fskfBFvnSTo#", forward = true).isEmpty())

        val multiPage = listOf(
            TabHistoryEntry(0, "Home", "https://m.youtube.com/", false),
            TabHistoryEntry(1, "Video", "https://m.youtube.com/watch?v=abc", false),
            TabHistoryEntry(2, "Video", "https://m.youtube.com/watch?v=abc#bottom-sheet", true),
            TabHistoryEntry(3, "Video", "https://m.youtube.com/watch?v=abc#", false),
            TabHistoryEntry(4, "Channel", "https://m.youtube.com/@demo", false)
        )
        assertEquals(0, TabHistoryNavigationLogic.resolveBackTargetIndex(multiPage, "https://m.youtube.com/watch?v=abc#bottom-sheet"))
        assertEquals(4, TabHistoryNavigationLogic.resolveForwardTargetIndex(multiPage, "https://m.youtube.com/watch?v=abc#bottom-sheet"))
        val backMenu = TabHistoryNavigationLogic.filteredMenuEntries(multiPage, "https://m.youtube.com/watch?v=abc#bottom-sheet", forward = false)
        assertEquals(listOf(0), backMenu.map { it.index })
        val fwdMenu = TabHistoryNavigationLogic.filteredMenuEntries(multiPage, "https://m.youtube.com/watch?v=abc#bottom-sheet", forward = true)
        assertEquals(listOf(4), fwdMenu.map { it.index })
    }

    @Test
    fun homeFolderCreateReorderDragOutAndAutoDissolve() {
        val s1 = HomeShortcut("s1", "ChatGPT", "https://chatgpt.com", "CH", 0xFF111111)
        val s2 = HomeShortcut("s2", "Cursor", "https://cursor.com", "CU", 0xFF222222)
        val s3 = HomeShortcut("s3", "GitHub", "https://github.com", "GH", 0xFF333333)

        val (folders1, shortcuts1) = HomeFolderLogic.createFolderFromShortcuts(
            folders = emptyList(),
            shortcuts = listOf(s1, s2, s3),
            draggedId = "s2",
            targetId = "s1",
            chosenName = "Вайбкодинг",
            newFolderId = "f1"
        )
        assertEquals(1, folders1.size)
        assertEquals("Вайбкодинг", folders1[0].name)
        assertEquals("f1", shortcuts1.first { it.id == "s1" }.folderId)
        assertEquals("f1", shortcuts1.first { it.id == "s2" }.folderId)
        assertNull(shortcuts1.first { it.id == "s3" }.folderId)

        val reorderedInFolder = HomeFolderLogic.reorderShortcut(shortcuts1, "s2", "s1", insertAfter = false)
        val inFolderIds = reorderedInFolder.filter { it.folderId == "f1" }.map { it.id }
        assertEquals(listOf("s2", "s1"), inFolderIds)

        val (folders2, shortcuts2) = HomeFolderLogic.moveShortcut(
            folders = folders1,
            shortcuts = reorderedInFolder,
            shortcutId = "s2",
            targetFolderId = null,
            reorderTargetId = "s3",
            insertAfter = false
        )
        assertEquals(1, folders2.size)
        assertEquals(listOf("s2", "s3"), shortcuts2.filter { it.folderId == null }.map { it.id })

        val (folders3, shortcuts3) = HomeFolderLogic.moveShortcut(
            folders = folders2,
            shortcuts = shortcuts2,
            shortcutId = "s1",
            targetFolderId = null
        )
        assertTrue(folders3.isEmpty())
        assertTrue(shortcuts3.all { it.folderId == null })

        val unifiedOrder = HomeFolderLogic.reorderRootTile(
            folders = listOf(HomeFolder("fA", "Работа"), HomeFolder("fB", "Медиа")),
            shortcuts = listOf(s1, s2),
            savedOrder = emptyList(),
            draggedKey = HomeFolderLogic.folderKey("fB"),
            targetKey = HomeFolderLogic.siteKey("s1"),
            insertAfter = false
        )
        assertEquals(
            listOf("folder_fB", "site_s1", "site_s2", "folder_fA"),
            unifiedOrder
        )

        val reorderedTabs = listOf(
            RufoxTab("t3", "https://c.example", "C", groupId = "g1", createdAt = 300),
            RufoxTab("t1", "https://a.example", "A", groupId = "g1", createdAt = 100),
            RufoxTab("t2", "https://b.example", "B", groupId = "g1", createdAt = 200),
            RufoxTab("t4", "https://d.example", "D", createdAt = 50)
        )
        val swipeFromMiddle = TabPartitionLogic.orderedSwipeTabs(
            reorderedTabs,
            listOf(RufoxTabGroup("g1", "Group", 0xFFC5B8FF)),
            reorderedTabs[1]
        )
        assertEquals(listOf("t3", "t1", "t2", "t4"), swipeFromMiddle.map { it.id })
        assertEquals(1, swipeFromMiddle.indexOfFirst { it.id == "t1" })
    }

    @Test
    fun closedTabQueueSequentialUndoExpiryCapAndDismiss() {
        val t1 = ClosedTabSnapshot(RufoxTab("c1", "https://a.example", "A"), null, closedAtMillis = 1000L)
        val t2 = ClosedTabSnapshot(RufoxTab("c2", "https://b.example", "B"), null, closedAtMillis = 2000L)
        val t3 = ClosedTabSnapshot(RufoxTab("c3", "https://c.example", "C"), null, closedAtMillis = 3000L)

        var q = ClosedTabQueueLogic.push(emptyList(), t1, nowMillis = 1000L)
        q = ClosedTabQueueLogic.push(q, t2, nowMillis = 2000L)
        q = ClosedTabQueueLogic.push(q, t3, nowMillis = 3000L)
        assertEquals(listOf("c1", "c2", "c3"), q.map { it.tab.id })

        val (firstPop, afterFirst) = ClosedTabQueueLogic.popLatestValid(q, nowMillis = 4600L)
        assertEquals("c3", firstPop?.tab?.id)
        assertEquals(listOf("c2"), afterFirst.map { it.tab.id })

        val (secondPop, afterSecond) = ClosedTabQueueLogic.popLatestValid(afterFirst, nowMillis = 5000L)
        assertEquals("c2", secondPop?.tab?.id)
        assertTrue(afterSecond.isEmpty())

        val (emptyPop, stillEmpty) = ClosedTabQueueLogic.popLatestValid(afterSecond, nowMillis = 5100L)
        assertNull(emptyPop)
        assertTrue(stillEmpty.isEmpty())

        val afterDismiss = ClosedTabQueueLogic.dismissLatest(listOf(t1, t2, t3), nowMillis = 3200L)
        assertEquals(listOf("c1", "c2"), afterDismiss.map { it.tab.id })

        var capped = emptyList<ClosedTabSnapshot>()
        for (i in 1..30) {
            val snap = ClosedTabSnapshot(
                tab = RufoxTab("cap$i", "https://site$i.example", "S$i"),
                group = null,
                closedAtMillis = 10_000L + i
            )
            capped = ClosedTabQueueLogic.push(capped, snap, nowMillis = 10_000L + i)
        }
        assertEquals(24, capped.size)
        assertEquals("cap7", capped.first().tab.id)
        assertEquals("cap30", capped.last().tab.id)
    }

    @Test
    fun ministryPolicyPermittedPrefCsvAndIdnPunycode() {
        assertEquals("ru,xn--p1ai,su", MinistryCertPolicy.toPermittedPrefCsv(MinistryCertConfig()))
        assertEquals(
            "",
            MinistryCertPolicy.toPermittedPrefCsv(
                MinistryCertConfig(
                    zoneRuEnabled = false,
                    zoneRfEnabled = false,
                    zoneSuEnabled = false,
                    customDomains = emptyList()
                )
            )
        )
        val customCfg = MinistryCertConfig(
            zoneRuEnabled = false,
            zoneRfEnabled = false,
            zoneSuEnabled = false,
            customDomains = listOf("пример.com", "Tochka.com", "tochka.com", "192.168.0.1", "*.bad.com")
        )
        assertEquals("xn--e1afmkfd.com,tochka.com", MinistryCertPolicy.toPermittedPrefCsv(customCfg))
        assertTrue(MinistryCertPolicy.coveringRules("api.tochka.com", customCfg).contains("Домен Tochka.com"))
        assertEquals("Только отдельные домены (5)", MinistryCertPolicy.summary(customCfg))
    }

    @Test
    fun urlResolverTranslationLanguagesAndContainerDetails() {
        val engine = RufoxDefaults.searchEngines.first()
        assertEquals("about:blank", RufoxUrlResolver.resolveInput("   ", engine))
        assertEquals("https://sberbank.ru", RufoxUrlResolver.resolveInput("sberbank.ru", engine))
        assertEquals("about:config", RufoxUrlResolver.resolveInput("about:config", engine))
        assertEquals("online." to "sberbank.ru", RufoxUrlResolver.splitTwoToneHost("https://online.sberbank.ru/CSAFront"))
        assertEquals("" to "github.com", RufoxUrlResolver.splitTwoToneHost("https://github.com/org/repo"))

        assertEquals("ru", RufoxTranslationLanguages.normalizeCode("Русский"))
        assertEquals("en", RufoxTranslationLanguages.normalizeCode("en-US"))
        assertNull(RufoxTranslationLanguages.normalizeCode("und"))
        assertTrue(RufoxTranslationLanguages.isNeverTranslateHost("https://www.sub.github.com/a", listOf("github.com")))
        assertFalse(RufoxTranslationLanguages.isNeverTranslateHost("https://habr.com/a", listOf("github.com")))
        assertTrue(RufoxTranslationLanguages.isNeverTranslateLanguage("en-GB", listOf("en")))

        val containerTabs = listOf(
            RufoxTab("t1", "https://online.sberbank.ru/a", "SB1", contextId = "rufox-banking"),
            RufoxTab("t2", "https://online.sberbank.ru/b", "SB2", contextId = "rufox-banking"),
            RufoxTab("t3", "https://gosuslugi.ru", "GU", contextId = "rufox-banking"),
            RufoxTab("t4", "https://github.com", "GH")
        )
        val details = TabPartitionLogic.containerDetails(containerTabs)
        assertEquals(1, details.size)
        val bank = details["rufox-banking"]
        assertEquals(3, bank?.tabCount)
        assertEquals("online.sberbank.ru", bank?.sites?.firstOrNull()?.host)
        assertEquals(2, bank?.sites?.firstOrNull()?.tabCount)
    }

    @Test
    fun downloadClassifierResolvesApkPdfMimeAndCategories() {
        assertEquals(
            "application/vnd.android.package-archive",
            RufoxDownloadClassifier.resolveMimeType("rufox-next-arm64-v8a.apk", "application/octet-stream")
        )
        assertEquals(
            "application/pdf",
            RufoxDownloadClassifier.resolveMimeType("statement.PDF", "application/octet-stream")
        )
        assertEquals(
            "image/png",
            RufoxDownloadClassifier.resolveMimeType("shot.png", "")
        )
        assertEquals(
            DownloadFileCategory.APK,
            RufoxDownloadClassifier.classify("app.apk", "application/octet-stream")
        )
        assertEquals(
            DownloadFileCategory.DOCUMENTS,
            RufoxDownloadClassifier.classify("manual.pdf", "application/octet-stream")
        )
        assertEquals(
            DownloadFileCategory.IMAGES,
            RufoxDownloadClassifier.classify("photo.webp", "application/octet-stream")
        )
        assertEquals(
            DownloadFileCategory.VIDEO,
            RufoxDownloadClassifier.classify("clip.mp4", "application/octet-stream")
        )
        assertEquals(
            DownloadFileCategory.AUDIO,
            RufoxDownloadClassifier.classify("track.flac", "application/octet-stream")
        )
        assertEquals(
            DownloadFileCategory.ARCHIVES,
            RufoxDownloadClassifier.classify("backup.tar.gz", "application/octet-stream")
        )
        assertEquals(
            DownloadFileCategory.OTHER,
            RufoxDownloadClassifier.classify("firmware.bin", "application/octet-stream")
        )
        assertEquals(listOf(TranslatorProvider.GOOGLE, TranslatorProvider.YANDEX), TranslatorProvider.entries)
    }

    @Test
    fun recentlyClosedTabsDeduplicateCapAndSkipPrivate() {
        val priv = ClosedTabSnapshot(RufoxTab("p1", "https://secret.example", "P", isPrivate = true), null, 100L)
        val blank = ClosedTabSnapshot(RufoxTab("b1", "about:blank", "Blank"), null, 101L)
        assertTrue(RecentlyClosedTabsLogic.record(emptyList(), priv).isEmpty())
        assertTrue(RecentlyClosedTabsLogic.record(emptyList(), blank).isEmpty())

        var list = emptyList<ClosedTabSnapshot>()
        val s1 = ClosedTabSnapshot(RufoxTab("t1", "https://github.com/a#top", "GH1"), null, 200L)
        val s2 = ClosedTabSnapshot(RufoxTab("t2", "https://habr.com/ru", "Habr"), null, 300L)
        val s3 = ClosedTabSnapshot(RufoxTab("t3", "https://github.com/a#bottom", "GH2"), null, 400L)
        list = RecentlyClosedTabsLogic.record(list, s1)
        list = RecentlyClosedTabsLogic.record(list, s2)
        list = RecentlyClosedTabsLogic.record(list, s3)
        assertEquals(listOf("t3", "t2"), list.map { it.tab.id })

        val removed = RecentlyClosedTabsLogic.remove(list, "t3", 400L)
        assertEquals(listOf("t2"), removed.map { it.tab.id })

        var capped = emptyList<ClosedTabSnapshot>()
        for (i in 1..30) {
            capped = RecentlyClosedTabsLogic.record(
                capped,
                ClosedTabSnapshot(RufoxTab("r$i", "https://site$i.example", "S$i"), null, 1000L + i)
            )
        }
        assertEquals(RecentlyClosedTabsLogic.MAX_HISTORY_SIZE, capped.size)
        assertEquals("r30", capped.first().tab.id)
    }

    @Test
    fun tabsFocusResolvesActiveGroupOrStandaloneIndex() {
        val groups = listOf(listOf("g1a", "g1b"), listOf("g2a", "g2b"))
        val standalone = listOf("s1", "s2", "s3")
        assertEquals(0, TabsFocusLogic.resolveActiveGridIndex(groups, standalone, "g1b"))
        assertEquals(1, TabsFocusLogic.resolveActiveGridIndex(groups, standalone, "g2a"))
        assertEquals(3, TabsFocusLogic.resolveActiveGridIndex(groups, standalone, "s2"))
        assertEquals(-1, TabsFocusLogic.resolveActiveGridIndex(groups, standalone, "missing"))
        assertEquals(-1, TabsFocusLogic.resolveActiveGridIndex(groups, standalone, null))
    }

    @Test
    fun dynamicToolbarSnapVisualsAndUrlExpandLogic() {
        assertEquals(200f, DynamicToolbarSnapLogic.resolveSnapTarget(24f, 200f, 520f, 24f, 6f), 0.01f)
        assertEquals(0f, DynamicToolbarSnapLogic.resolveSnapTarget(176f, 200f, -520f, -24f, -6f), 0.01f)
        assertEquals(200f, DynamicToolbarSnapLogic.resolveSnapTarget(140f, 200f, -120f, 90f, 4f), 0.01f)
        assertEquals(0f, DynamicToolbarSnapLogic.resolveSnapTarget(60f, 200f, 120f, -90f, -4f), 0.01f)

        val fullyHidden = DynamicToolbarSnapLogic.computeVisualState(199f, 200f, canCollapse = true)
        assertTrue(fullyHidden.fullyHidden)
        assertEquals(0f, fullyHidden.alpha, 0.001f)
        assertEquals(212f, fullyHidden.offsetPx, 0.01f)

        val fadingOut = DynamicToolbarSnapLogic.computeVisualState(180f, 200f, canCollapse = true)
        assertFalse(fadingOut.fullyHidden)
        assertTrue(fadingOut.alpha in 0.45f..0.55f)

        val expanded = DynamicToolbarSnapLogic.computeVisualState(0f, 200f, canCollapse = true)
        assertFalse(expanded.fullyHidden)
        assertEquals(1f, expanded.alpha, 0.001f)

        assertFalse(DynamicToolbarSnapLogic.shouldExpandOnUrlChange("https://m.youtube.com/watch?v=1", "https://m.youtube.com/watch?v=1#comments"))
        assertFalse(DynamicToolbarSnapLogic.shouldExpandOnUrlChange("https://habr.com/ru/feed/?page=1", "https://habr.com/ru/feed/?page=2"))
        assertTrue(DynamicToolbarSnapLogic.shouldExpandOnUrlChange("https://habr.com/ru/feed/", "https://habr.com/ru/articles/123/"))
        assertTrue(DynamicToolbarSnapLogic.shouldExpandOnUrlChange("https://habr.com/ru/feed/", "https://github.com/"))
    }

    @Test
    fun undoTabActionQueueSupportsTabsGroupDeleteAndUngroup() {
        val grp = RufoxTabGroup("g1", "YouTube", 0xFFE53935L)
        val t1 = RufoxTab("t1", "https://m.youtube.com/watch?v=1", "Video 1", groupId = "g1")
        val t2 = RufoxTab("t2", "https://m.youtube.com/watch?v=2", "Video 2", groupId = "g1")
        val a1 = UndoTabAction(
            id = "tab:t1:1000",
            kind = UndoTabActionKind.TAB_CLOSED,
            closedTab = ClosedTabSnapshot(t1, grp, 1000L),
            createdAtMillis = 1000L
        )
        val a2 = UndoTabAction(
            id = "delgrp:g1:2000",
            kind = UndoTabActionKind.GROUP_DELETED,
            group = grp,
            tabs = listOf(t1, t2),
            createdAtMillis = 2000L
        )
        val a3 = UndoTabAction(
            id = "ungroup:g1:3000",
            kind = UndoTabActionKind.GROUP_UNGROUPED,
            group = grp,
            tabIds = listOf("t1", "t2"),
            createdAtMillis = 3000L
        )

        assertEquals("Video 1", a1.bannerTitle)
        assertEquals("Группа «YouTube» удалена (2)", a2.bannerTitle)
        assertEquals("Группа «YouTube» расформирована", a3.bannerTitle)

        var q = emptyList<UndoTabAction>()
        q = UndoTabActionQueueLogic.push(q, a1, 1000L)
        q = UndoTabActionQueueLogic.push(q, a2, 2000L)
        q = UndoTabActionQueueLogic.push(q, a3, 3000L)
        assertEquals(3, q.size)

        val (popped1, rest1) = UndoTabActionQueueLogic.popLatestValid(q, 3500L)
        assertEquals(UndoTabActionKind.GROUP_UNGROUPED, popped1?.kind)
        assertEquals(2, rest1.size)

        val dismissed = UndoTabActionQueueLogic.dismissLatest(rest1, 3500L)
        assertEquals(1, dismissed.size)
        assertEquals("tab:t1:1000", dismissed.first().id)

        assertTrue(UndoTabActionQueueLogic.pruneExpired(q, 7000L).isEmpty())
    }

    @Test
    fun tabReorderLogicSupportsGroupReorderMergeAndSmartAdjacentSwap() {
        assertTrue(TabReorderLogic.resolveSmartInsertAfter(0, 1, pointerAfterCenter = false))
        assertFalse(TabReorderLogic.resolveSmartInsertAfter(1, 0, pointerAfterCenter = true))
        assertFalse(TabReorderLogic.resolveSmartInsertAfter(0, 2, pointerAfterCenter = false))
        assertTrue(TabReorderLogic.resolveSmartInsertAfter(0, 2, pointerAfterCenter = true))

        val g1 = RufoxTabGroup("g1", "Claude-hub", 0xFF38C96BL)
        val g2 = RufoxTabGroup("g2", "YouTube", 0xFFE53935L)
        val g3 = RufoxTabGroup("g3", "Docs", 0xFF42A5F5L)
        val privGroup = RufoxTabGroup("gp", "Private", 0xFF9C27B0L, isPrivate = true)

        val reordered = TabReorderLogic.reorderGroups(listOf(g1, g2, g3), "g1", "g2", insertAfter = true)
        assertEquals(listOf("g2", "g1", "g3"), reordered.map { it.id })

        val crossPartitionBlocked = TabReorderLogic.reorderGroups(listOf(g1, privGroup), "g1", "gp", insertAfter = true)
        assertEquals(listOf("g1", "gp"), crossPartitionBlocked.map { it.id })

        val tabs = listOf(
            RufoxTab("t1", "https://a.example", "A", groupId = "g1"),
            RufoxTab("t2", "https://b.example", "B", groupId = "g2"),
            RufoxTab("t3", "https://c.example", "C", groupId = "g2"),
            RufoxTab("t4", "https://d.example", "D")
        )
        val merged = TabReorderLogic.mergeGroups(tabs, listOf(g1, g2), sourceGroupId = "g2", targetGroupId = "g1")
        assertNotNull(merged)
        val (mergedTabs, mergedGroups) = merged ?: error("Expected merged result")
        assertEquals(listOf("g1"), mergedGroups.map { it.id })
        assertEquals(listOf("t1", "t2", "t3", "t4"), mergedTabs.map { it.id })
        assertEquals(listOf("g1", "g1", "g1", null), mergedTabs.map { it.groupId })

        val swappedStandalone = TabReorderLogic.reorderTabs(
            listOf(RufoxTab("s1", "https://1.example", "1"), RufoxTab("s2", "https://2.example", "2")),
            draggedTabId = "s1",
            targetTabId = "s2",
            insertAfter = true
        )
        assertEquals(listOf("s2", "s1"), swappedStandalone.map { it.id })

        val mixedTabs = listOf(
            RufoxTab("t1", "https://1.example", "1"),
            RufoxTab("t2", "https://2.example", "2", groupId = "g1"),
            RufoxTab("t3", "https://3.example", "3", groupId = "g1"),
            RufoxTab("t4", "https://4.example", "4")
        )
        val mixedGroups = listOf(g1)
        val mixedSwipe = TabPartitionLogic.orderedSwipeTabs(mixedTabs, mixedGroups, mixedTabs[0])
        assertEquals(listOf("t1", "t2", "t3", "t4"), mixedSwipe.map { it.id })

        val (movedGrpAfterTab, _) = TabReorderLogic.moveGridItem(
            tabs = mixedTabs,
            groups = mixedGroups,
            draggedId = "g1",
            draggedIsGroup = true,
            targetId = "t4",
            targetIsGroup = false,
            insertAfter = true
        )
        assertEquals(listOf("t1", "t4", "t2", "t3"), movedGrpAfterTab.map { it.id })

        val (movedTabBeforeGrp, _) = TabReorderLogic.moveGridItem(
            tabs = movedGrpAfterTab,
            groups = mixedGroups,
            draggedId = "t4",
            draggedIsGroup = false,
            targetId = "g1",
            targetIsGroup = true,
            insertAfter = true
        )
        assertEquals(listOf("t1", "t2", "t3", "t4"), movedTabBeforeGrp.map { it.id })
        assertNull(movedTabBeforeGrp.first { it.id == "t4" }.groupId)

        assertEquals(
            1,
            TabsFocusLogic.resolveMixedGridIndex(listOf(listOf("t1"), listOf("t2", "t3"), listOf("t4")), "t3")
        )
    }

    @Test
    fun bookmarkFolderLogicCountsHierarchyAndBlocksCycles() {
        val rootA = BookmarkFolder(id = "f-bar", name = "Панель закладок", parentId = null, position = 0)
        val childDesk = BookmarkFolder(id = "f-desk", name = "Desktop", parentId = "f-bar", position = 0)
        val childMob = BookmarkFolder(id = "f-mob", name = "Mobile", parentId = "f-bar", position = 1)
        val rootOther = BookmarkFolder(id = "f-other", name = "Другие", parentId = null, position = 1)
        val folders = listOf(rootA, childDesk, childMob, rootOther)
        val bookmarks = listOf(
            RufoxBookmark(id = "b1", title = "Root", url = "https://root.example", folderId = null),
            RufoxBookmark(id = "b2", title = "Bar", url = "https://bar.example", folderId = "f-bar"),
            RufoxBookmark(id = "b3", title = "Desk", url = "https://desk.example", folderId = "f-desk"),
            RufoxBookmark(id = "b4", title = "Mob1", url = "https://m1.example", folderId = "f-mob"),
            RufoxBookmark(id = "b5", title = "Mob2", url = "https://m2.example", folderId = "f-mob")
        )

        assertEquals(1, BookmarkFolderLogic.countBookmarksInSubtree(folders, bookmarks, null))
        assertEquals(4, BookmarkFolderLogic.countBookmarksInSubtree(folders, bookmarks, "f-bar"))
        assertEquals(1, BookmarkFolderLogic.countBookmarksInSubtree(folders, bookmarks, "f-desk"))
        assertEquals(2, BookmarkFolderLogic.countBookmarksInSubtree(folders, bookmarks, "f-mob"))
        assertEquals(0, BookmarkFolderLogic.countBookmarksInSubtree(folders, bookmarks, "f-other"))

        assertEquals(listOf("f-bar", "f-other"), BookmarkFolderLogic.childFolders(folders, null).map { it.id })
        assertEquals(listOf("f-desk", "f-mob"), BookmarkFolderLogic.childFolders(folders, "f-bar").map { it.id })
        assertEquals(
            listOf("f-other"),
            BookmarkFolderLogic.childFolders(folders, null, excludedIds = setOf("f-bar")).map { it.id }
        )

        assertTrue(BookmarkFolderLogic.isDescendantOrSame(folders, "f-mob", "f-bar"))
        assertTrue(BookmarkFolderLogic.isDescendantOrSame(folders, "f-bar", "f-bar"))
        assertFalse(BookmarkFolderLogic.isDescendantOrSame(folders, "f-other", "f-bar"))
        assertEquals("Панель закладок / Mobile", BookmarkFolderLogic.folderBreadcrumb(folders, "f-mob"))
        assertEquals(listOf("f-bar", "f-mob"), BookmarkFolderLogic.folderPath(folders, "f-mob").map { it.id })
    }

    @Test
    fun gridDragSlotLogicDeduplicatesAdjacentGapAndSuppressesNoOp() {
        val rightOfZero = GridDragSlotLogic.resolveCanonicalDrop(
            fromIndex = 2,
            targetIndex = 0,
            pointerAfterCenter = true,
            itemCount = 4,
            columns = 2
        )
        val leftOfOne = GridDragSlotLogic.resolveCanonicalDrop(
            fromIndex = 2,
            targetIndex = 1,
            pointerAfterCenter = false,
            itemCount = 4,
            columns = 2
        )
        assertNotNull(rightOfZero)
        assertEquals(rightOfZero, leftOfOne)
        assertEquals(0, leftOfOne?.targetIndex)
        assertEquals(true, leftOfOne?.insertAfter)
        assertEquals(1, leftOfOne?.canonicalGap)

        val smartSwapTwoWithOne = GridDragSlotLogic.resolveCanonicalDrop(
            fromIndex = 2,
            targetIndex = 1,
            pointerAfterCenter = true,
            itemCount = 4,
            columns = 2
        )
        assertEquals(rightOfZero, smartSwapTwoWithOne)

        assertNull(
            GridDragSlotLogic.resolveCanonicalDrop(
                fromIndex = 2,
                targetIndex = 2,
                pointerAfterCenter = true,
                itemCount = 4,
                columns = 2
            )
        )
        assertNull(
            GridDragSlotLogic.resolveCanonicalDrop(
                fromIndex = 0,
                targetIndex = 0,
                pointerAfterCenter = false,
                itemCount = 1,
                columns = 2
            )
        )

        val swapZeroWithOne = GridDragSlotLogic.resolveCanonicalDrop(
            fromIndex = 0,
            targetIndex = 1,
            pointerAfterCenter = false,
            itemCount = 4,
            columns = 2
        )
        assertEquals(1, swapZeroWithOne?.targetIndex)
        assertEquals(true, swapZeroWithOne?.insertAfter)
        assertEquals(2, swapZeroWithOne?.canonicalGap)

        val homeDedupLeft = GridDragSlotLogic.resolveCanonicalDrop(
            fromIndex = 0,
            targetIndex = 2,
            pointerAfterCenter = false,
            itemCount = 6,
            columns = 4
        )
        val homeDedupRight = GridDragSlotLogic.resolveCanonicalDrop(
            fromIndex = 0,
            targetIndex = 1,
            pointerAfterCenter = true,
            itemCount = 6,
            columns = 4
        )
        assertEquals(homeDedupRight, homeDedupLeft)
        assertEquals(1, homeDedupLeft?.targetIndex)
        assertEquals(true, homeDedupLeft?.insertAfter)
        assertEquals(2, homeDedupLeft?.canonicalGap)

        val nextRowStart = GridDragSlotLogic.resolveCanonicalDrop(
            fromIndex = 0,
            targetIndex = 4,
            pointerAfterCenter = false,
            itemCount = 6,
            columns = 4
        )
        assertEquals(4, nextRowStart?.targetIndex)
        assertEquals(false, nextRowStart?.insertAfter)
        assertEquals(4, nextRowStart?.canonicalGap)
    }

    @Test
    fun externalAppSchemeClassificationAndCertificateParsingWork() {
        assertNull(RufoxUrlResolver.classifyExternalAppRequest("https://github.com", null, true))
        assertNull(RufoxUrlResolver.classifyExternalAppRequest("javascript:alert(1)", null, true))
        assertNull(RufoxUrlResolver.classifyExternalAppRequest("file:///etc/hosts", null, true))
        assertNull(RufoxUrlResolver.classifyExternalAppRequest("data:text/html,hi", null, true))

        val tg = RufoxUrlResolver.classifyExternalAppRequest("tg://resolve?domain=rufox", "https://t.me/rufox", true)
        assertNotNull(tg)
        assertEquals("tg", tg?.scheme)
        assertEquals("t.me", tg?.triggerHost)

        val intentUri = "intent://pay#Intent;scheme=bank100000000111;package=ru.sberbankmobile;S.browser_fallback_url=https%3A%2F%2Fsberbank.ru%2Fpay;end"
        val intentReq = RufoxUrlResolver.classifyExternalAppRequest(intentUri, "https://shop.ru", true)
        assertNotNull(intentReq)
        assertEquals("intent", intentReq?.scheme)
        assertEquals("https://sberbank.ru/pay", intentReq?.fallbackUrl)

        val unsafeFallbackIntent = "intent://x#Intent;S.browser_fallback_url=javascript%3Aalert(1);end"
        val unsafeReq = RufoxUrlResolver.classifyExternalAppRequest(unsafeFallbackIntent, null, true)
        assertNull(unsafeReq?.fallbackUrl)

        assertTrue(RufoxUrlResolver.isSameRegistrableDomain("https://www.youtube.com/watch?v=1", "https://m.youtube.com/watch?v=2"))
        assertFalse(RufoxUrlResolver.isSameRegistrableDomain("https://google.com/search?q=yt", "https://m.youtube.com/watch?v=2"))
        assertFalse(RufoxUrlResolver.isSameRegistrableDomain(null, "https://t.me/rufox"))
        assertTrue(RufoxUrlResolver.isDeniedExternalScheme("javascript"))
        assertTrue(RufoxUrlResolver.isDeniedExternalScheme("file"))
        assertFalse(RufoxUrlResolver.isDeniedExternalScheme("tg"))
        assertFalse(RufoxUrlResolver.isDeniedExternalScheme("https"))

        val dn = "CN=Russian Trusted Sub CA, O=Ministry of Digital Development\\, Communications and Mass Media, C=RU"
        assertEquals("Russian Trusted Sub CA", CertificateInfoParser.extractDnAttribute(dn, "CN"))
        assertTrue(CertificateInfoParser.isMinistryCaIssuer("Russian Trusted Sub CA", "Ministry of Digital Development"))
        assertFalse(CertificateInfoParser.isMinistryCaIssuer("Let's Encrypt E5", "Let's Encrypt"))
    }
}

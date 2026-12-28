package org.rufox.next.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}

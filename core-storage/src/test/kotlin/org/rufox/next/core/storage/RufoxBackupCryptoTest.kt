package org.rufox.next.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.RufoxBackupPayload
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxHistoryItem

class RufoxBackupCryptoTest {
    @Test
    fun roundTripAes256GcmAndPlainJson() {
        val payload = RufoxBackupPayload(
            exportedAtMillis = 1_700_000_000_000L,
            settings = BrowserSettings(homeTileScalePercent = 125),
            homeFolders = listOf(HomeFolder("f1", "Dev")),
            homeShortcuts = listOf(HomeShortcut("s1", "GitHub", "https://github.com", "GH", 0xFF343A46)),
            bookmarks = listOf(RufoxBookmark("b1", "Rufox", "https://github.com/org/rufox"))
        )
        val encrypted = RufoxBackupCrypto.exportToJson(payload, "s3cr3t-pass!")
        assertTrue(RufoxBackupCrypto.isEncryptedBackup(encrypted))
        assertFalse(encrypted.contains("github.com"))
        val restored = RufoxBackupCrypto.importFromJson(encrypted, "s3cr3t-pass!")
        assertEquals(payload, restored)

        val plain = RufoxBackupCrypto.exportToJson(payload, null)
        assertFalse(RufoxBackupCrypto.isEncryptedBackup(plain))
        assertEquals(payload, RufoxBackupCrypto.importFromJson(plain, null))
    }

    @Test
    fun importPreviewCountsDuplicatesAccurately() {
        val incoming = RufoxBackupPayload(
            exportedAtMillis = 1L,
            settings = BrowserSettings(),
            homeFolders = listOf(HomeFolder("f1", "Вайбкодинг"), HomeFolder("f2", "Новости")),
            bookmarks = listOf(
                RufoxBookmark("b1", "GitHub", "https://github.com"),
                RufoxBookmark("b2", "Habr", "https://habr.com")
            )
        )
        val stats = RufoxBackupCrypto.computeImportPreview(
            incoming = incoming,
            existingBookmarks = listOf(RufoxBookmark("e1", "GitHub", "https://github.com")),
            existingFolders = listOf(HomeFolder("ef1", "Вайбкодинг")),
            existingShortcuts = emptyList()
        )
        assertEquals(1, stats.newBookmarks)
        assertEquals(1, stats.newFolders)
        assertEquals(1, stats.duplicatesSkipped)
        assertTrue(stats.includesSettings)
    }

    @Test
    fun backupImportStripsUnsafeUrlSchemes() {
        val payload = RufoxBackupPayload(
            exportedAtMillis = 1L,
            bookmarks = listOf(
                RufoxBookmark("b1", "Safe", "https://github.com"),
                RufoxBookmark("b2", "Evil", "javascript:alert(1)"),
                RufoxBookmark("b3", "Local", "file:///data/data/org.rufox.next/files")
            ),
            homeShortcuts = listOf(
                HomeShortcut("s1", "Safe", "https://habr.com", "H", 0xFF111111),
                HomeShortcut("s2", "Bad", "data:text/html,<h1>x</h1>", "B", 0xFF111111)
            )
        )
        val raw = RufoxBackupCrypto.exportToJson(payload, null)
        val restored = RufoxBackupCrypto.importFromJson(raw, null)
        assertEquals(1, restored.bookmarks.size)
        assertEquals("https://github.com", restored.bookmarks[0].url)
        assertEquals(1, restored.homeShortcuts.size)
        assertEquals("https://habr.com", restored.homeShortcuts[0].url)
    }

    @Test
    fun importPreviewCountsBookmarkFoldersAndHistory() {
        val incoming = RufoxBackupPayload(
            exportedAtMillis = 1L,
            bookmarkFolders = listOf(BookmarkFolder("bf1", "Dev")),
            history = listOf(
                RufoxHistoryItem("https://github.com", "GitHub", 100L),
                RufoxHistoryItem("javascript:alert(1)", "Bad", 200L)
            )
        )
        val raw = RufoxBackupCrypto.exportToJson(incoming, null)
        val restored = RufoxBackupCrypto.importFromJson(raw, null)
        assertEquals(1, restored.history.size)
        val stats = RufoxBackupCrypto.computeImportPreview(
            incoming = restored,
            existingBookmarks = emptyList(),
            existingFolders = emptyList(),
            existingShortcuts = emptyList()
        )
        assertEquals(1, stats.newBookmarkFolders)
        assertEquals(1, stats.newHistory)
    }
}

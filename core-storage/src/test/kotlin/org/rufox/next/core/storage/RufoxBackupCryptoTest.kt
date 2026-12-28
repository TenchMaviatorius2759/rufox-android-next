package org.rufox.next.core.storage

import org.json.JSONArray
import org.json.JSONObject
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
import java.util.Base64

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

    @Test
    fun legacyRufoxBackupSectionsAndEncryptedImport() {
        val containersJson = JSONArray()
            .put(
                JSONObject()
                    .put("id", "rufox-custom")
                    .put("name", "Тест")
                    .put("color", "green")
                    .put("icon", "briefcase")
            )
            .toString()
        val prefsJson = JSONObject()
            .put("rufox_containers", JSONObject().put("t", "s").put("v", containersJson))
            .put("pref_key_rufox_translator", JSONObject().put("t", "s").put("v", "yandex"))
            .put("pref_key_rufox_translate_target_language", JSONObject().put("t", "s").put("v", "ru"))
            .put("pref_key_rufox_haptics", JSONObject().put("t", "b").put("v", false))
        val geckoPrefsJson = JSONArray()
            .put(JSONObject().put("n", "network.dns.disableIPv6").put("t", "b").put("v", true))
        val cookiesJson = JSONArray()
            .put(
                JSONObject()
                    .put("domain", "example.com")
                    .put("hostOnly", true)
                    .put("name", "sid")
                    .put("value", "abc")
                    .put("path", "/")
                    .put("secure", true)
                    .put("httpOnly", true)
                    .put("sameSite", "lax")
                    .put("session", true)
                    .put("storeId", "geckoview-context-rufox-work")
            )
        val bookmarksJson = JSONObject().put(
            "mobile",
            JSONArray().put(
                JSONObject()
                    .put("t", "f")
                    .put("title", "Dev")
                    .put(
                        "children",
                        JSONArray().put(
                            JSONObject()
                                .put("t", "i")
                                .put("title", "GitHub")
                                .put("url", "https://github.com")
                        )
                    )
            )
        )
        val homepageJson = JSONObject()
            .put(
                "pinned",
                JSONArray().put(
                    JSONObject().put("k", "p0").put("title", "Cursor").put("url", "https://cursor.com")
                )
            )
            .put(
                "folders",
                JSONArray().put(
                    JSONObject()
                        .put("id", "f1")
                        .put("title", "Вайбкодинг")
                        .put("keys", JSONArray().put("p0"))
                )
            )
            .put("gridOrder", JSONArray().put("f:f1"))
        val sectionsJson = JSONObject()
            .put("cookies", cookiesJson)
            .put("settings", JSONObject().put("prefs", prefsJson).put("geckoPrefs", geckoPrefsJson))
            .put("bookmarks", bookmarksJson)
            .put("homepage", homepageJson)
        val legacyJson = JSONObject()
            .put("format", "rufox-backup")
            .put("version", 1)
            .put("createdAt", 1_700_000_000_000L)
            .put("sections", sectionsJson)
            .toString(2)

        assertFalse(RufoxBackupCrypto.isEncryptedBackup(legacyJson))
        val parsed = RufoxBackupCrypto.importFromJson(legacyJson, null)
        assertEquals(1, parsed.cookies.size)
        assertEquals(1, parsed.containers.size)
        assertEquals("rufox-custom", parsed.containers[0].id)
        assertEquals(1, parsed.geckoPrefs.size)
        assertEquals(1, parsed.bookmarkFolders.size)
        assertEquals(1, parsed.bookmarks.size)
        assertEquals(parsed.bookmarkFolders[0].id, parsed.bookmarks[0].folderId)
        assertEquals(1, parsed.homeFolders.size)
        assertEquals(1, parsed.homeShortcuts.size)
        assertEquals("f1", parsed.homeShortcuts[0].folderId)
        assertEquals(false, parsed.settings?.hapticsEnabled)

        val encryptedLegacy = RufoxCookieTransfer.encryptPayload(
            plainText = legacyJson,
            password = "testpassword123".toCharArray(),
            format = "rufox-backup-encrypted",
            version = 1
        )
        assertTrue(RufoxBackupCrypto.isEncryptedBackup(encryptedLegacy))
        val decrypted = RufoxBackupCrypto.importFromJson(encryptedLegacy, "testpassword123")
        assertEquals(1, decrypted.bookmarks.size)
        assertEquals(1, decrypted.homeShortcuts.size)
        assertEquals(1, decrypted.cookies.size)
    }

    @Test
    fun stressTestLargeAesGcmBackupAndTamperRejection() {
        val bookmarks = (1..500).map { i ->
            RufoxBookmark("bm$i", "Site $i", "https://site$i.example/path?q=$i", createdAt = i.toLong())
        }
        val history = (1..1000).map { i ->
            RufoxHistoryItem("https://hist$i.example/", "Hist $i", i.toLong())
        }
        val payload = RufoxBackupPayload(
            exportedAtMillis = 1_750_000_000_000L,
            settings = BrowserSettings(homeTileScalePercent = 125),
            bookmarks = bookmarks,
            history = history
        )
        val encrypted = RufoxBackupCrypto.exportToJson(payload, "Str0ng!Pass#2026")
        val restored = RufoxBackupCrypto.importFromJson(encrypted, "Str0ng!Pass#2026")
        assertEquals(500, restored.bookmarks.size)
        assertEquals(1000, restored.history.size)

        var wrongPassFailed = false
        try {
            RufoxBackupCrypto.importFromJson(encrypted, "wrong-password")
        } catch (_: RufoxWrongPasswordException) {
            wrongPassFailed = true
        }
        assertTrue(wrongPassFailed)

        val tamperedObj = JSONObject(encrypted)
        assertTrue(tamperedObj.has("ciphertextBase64"))
        val cipherBytes = Base64.getDecoder().decode(tamperedObj.getString("ciphertextBase64"))
        assertTrue(cipherBytes.size > 16)
        cipherBytes[cipherBytes.lastIndex] = (cipherBytes[cipherBytes.lastIndex].toInt() xor 0xFF).toByte()
        tamperedObj.put("ciphertextBase64", Base64.getEncoder().encodeToString(cipherBytes))
        var tamperFailed = false
        try {
            RufoxBackupCrypto.importFromJson(tamperedObj.toString(), "Str0ng!Pass#2026")
        } catch (_: RufoxWrongPasswordException) {
            tamperFailed = true
        }
        assertTrue(tamperFailed)

        for (badIterations in listOf(10, 99_999_999)) {
            val badKdfObj = JSONObject(encrypted).put("iterations", badIterations)
            var kdfRejected = false
            try {
                RufoxBackupCrypto.importFromJson(badKdfObj.toString(), "Str0ng!Pass#2026")
            } catch (_: IllegalArgumentException) {
                kdfRejected = true
            }
            assertTrue(kdfRejected)
        }
    }
}

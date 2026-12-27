package org.rufox.next.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rufox.next.core.model.RufoxCookieItem

class RufoxCookieTransferTest {
    @Test
    fun roundTripEncryptedAndPlainAndNetscapeCookies() {
        val cookies = listOf(
            RufoxCookieItem(
                name = "sid",
                value = "abc123",
                domain = ".example.com",
                path = "/",
                secure = true,
                httpOnly = true,
                sameSite = "lax",
                session = false,
                expirationDate = 2_000_000_000.0,
                storeId = "geckoview-context-rufox-work"
            )
        )
        val encrypted = RufoxCookieTransfer.encrypt(cookies, "secretpass123".toCharArray())
        val parsedEnc = RufoxCookieTransfer.read(encrypted)
        assertTrue(parsedEnc is RufoxCookieFile.Encrypted)
        val unlocked = RufoxCookieTransfer.decrypt((parsedEnc as RufoxCookieFile.Encrypted).envelope, "secretpass123".toCharArray())
        assertEquals(1, unlocked.size)
        assertEquals("sid", unlocked.first().name)
        assertEquals("geckoview-context-rufox-work", unlocked.first().storeId)

        val plain = RufoxCookieTransfer.toPlainJson(cookies)
        val parsedPlain = RufoxCookieTransfer.read(plain)
        assertTrue(parsedPlain is RufoxCookieFile.Plain)
        assertEquals(1, (parsedPlain as RufoxCookieFile.Plain).cookies.size)

        val netscape = "#HttpOnly_.site.ru\tTRUE\t/\tTRUE\t2000000000\ttoken\tval123\n"
        val parsedNetscape = RufoxCookieTransfer.read(netscape)
        assertTrue(parsedNetscape is RufoxCookieFile.Plain)
        val c = (parsedNetscape as RufoxCookieFile.Plain).cookies.first()
        assertEquals("token", c.name)
        assertTrue(c.httpOnly)
        assertTrue(c.secure)
    }

    @Test
    fun backupCryptoUnlocksLegacyFenixEncryptedBackup() {
        val legacyInner = """
            {
              "format": "rufox-backup",
              "version": 1,
              "cookies": [
                {"name": "auth", "value": "xyz", "domain": "bank.ru", "hostOnly": true, "path": "/", "secure": true, "httpOnly": true, "sameSite": "strict", "session": false, "expirationDate": 2000000000, "storeId": "geckoview-context-rufox-banking"}
              ],
              "bookmarks": {
                "mobile": [
                  {"type": "folder", "title": "Work", "children": [{"type": "item", "title": "GitHub", "url": "https://github.com"}]}
                ]
              }
            }
        """.trimIndent()
        val encrypted = RufoxCookieTransfer.encryptPayload(
            plainText = legacyInner,
            password = "mypassword99".toCharArray(),
            format = "rufox-backup-encrypted",
            version = 1
        )
        assertTrue(RufoxBackupCrypto.isEncryptedBackup(encrypted))
        val payload = RufoxBackupCrypto.importFromJson(encrypted, "mypassword99")
        assertEquals(1, payload.cookies.size)
        assertEquals("geckoview-context-rufox-banking", payload.cookies.first().storeId)
        assertEquals(1, payload.bookmarks.size)
        assertEquals(1, payload.bookmarkFolders.size)
    }
}

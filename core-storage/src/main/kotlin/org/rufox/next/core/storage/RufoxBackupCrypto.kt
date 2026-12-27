package org.rufox.next.core.storage

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.ImportPreviewStats
import org.rufox.next.core.model.RufoxBackupPayload
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.RufoxUrlResolver
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
private data class EncryptedEnvelope(
    val format: String = "rufox-backup-v1",
    val encrypted: Boolean,
    val iterations: Int = 0,
    val saltBase64: String = "",
    val ivBase64: String = "",
    val ciphertextBase64: String = "",
    val plainPayload: RufoxBackupPayload? = null
)

object RufoxBackupCrypto {
    private const val PBKDF2_ITERATIONS = 210_000
    private const val MIN_ITERATIONS = 100_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val MAX_BACKUP_CHARS = 10 * 1024 * 1024
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun exportToJson(payload: RufoxBackupPayload, password: String?): String {
        if (password.isNullOrEmpty()) {
            return json.encodeToString(EncryptedEnvelope(encrypted = false, plainPayload = payload))
        }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val key = deriveKey(password, salt, PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8)
        val cipherBytes = cipher.doFinal(plainBytes)
        val encoder = Base64.getEncoder()
        return json.encodeToString(
            EncryptedEnvelope(
                encrypted = true,
                iterations = PBKDF2_ITERATIONS,
                saltBase64 = encoder.encodeToString(salt),
                ivBase64 = encoder.encodeToString(iv),
                ciphertextBase64 = encoder.encodeToString(cipherBytes)
            )
        )
    }

    fun isEncryptedBackup(rawJson: String): Boolean {
        require(rawJson.length <= MAX_BACKUP_CHARS) { "Файл резервной копии слишком большой" }
        val envelope = json.decodeFromString<EncryptedEnvelope>(rawJson)
        return envelope.encrypted
    }

    fun importFromJson(rawJson: String, password: String?): RufoxBackupPayload {
        require(rawJson.length <= MAX_BACKUP_CHARS) { "Файл резервной копии слишком большой" }
        val envelope = json.decodeFromString<EncryptedEnvelope>(rawJson)
        val rawPayload = if (!envelope.encrypted) {
            requireNotNull(envelope.plainPayload) { "Отсутствуют данные резервной копии" }
        } else {
            require(!password.isNullOrEmpty()) { "Требуется пароль для расшифровки файла" }
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(envelope.saltBase64)
            val iv = decoder.decode(envelope.ivBase64)
            require(salt.size >= SALT_BYTES && iv.size == IV_BYTES) { "Некорректные параметры шифрования" }
            val cipherBytes = decoder.decode(envelope.ciphertextBase64)
            val iterations = envelope.iterations.coerceIn(MIN_ITERATIONS, MAX_ITERATIONS)
            val key = deriveKey(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainBytes = cipher.doFinal(cipherBytes)
            json.decodeFromString<RufoxBackupPayload>(String(plainBytes, StandardCharsets.UTF_8))
        }
        return sanitizePayload(rawPayload)
    }

    fun computeImportPreview(
        incoming: RufoxBackupPayload,
        existingBookmarks: List<RufoxBookmark>,
        existingFolders: List<HomeFolder>,
        existingShortcuts: List<HomeShortcut>,
        existingBookmarkFolders: List<BookmarkFolder> = emptyList(),
        existingContainers: List<RufoxContainer> = emptyList(),
        existingHistory: List<RufoxHistoryItem> = emptyList()
    ): ImportPreviewStats {
        val existingBookmarkUrls = existingBookmarks.map { it.url }.toSet()
        val existingBmFolderNames = existingBookmarkFolders.map { it.name.lowercase() }.toSet()
        val existingFolderNames = existingFolders.map { it.name.lowercase() }.toSet()
        val existingShortcutUrls = existingShortcuts.map { it.url }.toSet()
        val existingContainerIds = existingContainers.map { it.id }.toSet()
        val existingHistoryKeys = existingHistory.map { it.url to it.contextId }.toSet()

        val newBm = incoming.bookmarks.count { it.url !in existingBookmarkUrls }
        val dupBm = incoming.bookmarks.size - newBm
        val newBmFolders = incoming.bookmarkFolders.count { it.name.lowercase() !in existingBmFolderNames }
        val newFolders = incoming.homeFolders.count { it.name.lowercase() !in existingFolderNames }
        val newSc = incoming.homeShortcuts.count { it.url !in existingShortcutUrls }
        val dupSc = incoming.homeShortcuts.size - newSc
        val newContainers = incoming.containers.count { it.id !in existingContainerIds }
        val newHistory = incoming.history.count { (it.url to it.contextId) !in existingHistoryKeys }
        val dupHistory = incoming.history.size - newHistory

        return ImportPreviewStats(
            newBookmarks = newBm,
            newBookmarkFolders = newBmFolders,
            newFolders = newFolders,
            newShortcuts = newSc,
            newContainers = newContainers,
            newHistory = newHistory,
            duplicatesSkipped = dupBm + dupSc + dupHistory,
            includesSettings = incoming.settings != null
        )
    }

    private fun sanitizePayload(payload: RufoxBackupPayload): RufoxBackupPayload {
        return payload.copy(
            bookmarks = payload.bookmarks.filter { RufoxUrlResolver.isSafeNavigableUrl(it.url) },
            homeShortcuts = payload.homeShortcuts.filter { RufoxUrlResolver.isSafeNavigableUrl(it.url) },
            history = payload.history.filter { RufoxUrlResolver.isSafeNavigableUrl(it.url) }
        )
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        chars.fill('\u0000')
        val secret = factory.generateSecret(spec).encoded
        spec.clearPassword()
        val keySpec = SecretKeySpec(secret, "AES")
        secret.fill(0)
        return keySpec
    }
}

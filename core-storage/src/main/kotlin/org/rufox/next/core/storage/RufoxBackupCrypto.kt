package org.rufox.next.core.storage

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.ExportedGeckoPref
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.ImportPreviewStats
import org.rufox.next.core.model.MinistryCertConfig
import org.rufox.next.core.model.RufoxBackupPayload
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxContainerSpec
import org.rufox.next.core.model.RufoxDefaults
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.RufoxTranslationLanguages
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.ThemeMode
import org.rufox.next.core.model.TranslatorConfig
import org.rufox.next.core.model.TranslatorProvider
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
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
    private const val PBKDF2_ITERATIONS = 310_000
    private const val MIN_ITERATIONS = 100_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val MAX_BACKUP_CHARS = 18 * 1024 * 1024
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private const val NEXT_FORMAT = "rufox-backup-v1"
    private const val LEGACY_BACKUP_FORMAT = "rufox-backup"
    private const val LEGACY_ENCRYPTED_BACKUP_FORMAT = "rufox-backup-encrypted"
    private const val LEGACY_COOKIES_FORMAT = "rufox-cookies"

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
        val trimmed = rawJson.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (!trimmed.startsWith("{")) return false
        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return false
        return when (root.optString("format")) {
            LEGACY_ENCRYPTED_BACKUP_FORMAT, LEGACY_COOKIES_FORMAT -> true
            LEGACY_BACKUP_FORMAT -> false
            NEXT_FORMAT -> root.optBoolean("encrypted", false)
            else -> root.optBoolean("encrypted", false)
        }
    }

    fun importFromJson(rawJson: String, password: String?): RufoxBackupPayload {
        require(rawJson.length <= MAX_BACKUP_CHARS) { "Файл резервной копии слишком большой" }
        val trimmed = rawJson.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        require(trimmed.isNotEmpty()) { "Пустой файл" }

        if (trimmed.startsWith("<") || trimmed.contains("NETSCAPE-Bookmark-file", ignoreCase = true)) {
            val html = RufoxBookmarkHtmlCodec.importFromHtml(trimmed)
            return sanitizePayload(
                RufoxBackupPayload(
                    exportedAtMillis = System.currentTimeMillis(),
                    bookmarkFolders = html.folders,
                    bookmarks = html.bookmarks
                )
            )
        }

        if (!trimmed.startsWith("{")) {
            val cookieFile = RufoxCookieTransfer.read(trimmed)
            val cookies = when (cookieFile) {
                is RufoxCookieFile.Plain -> cookieFile.cookies
                is RufoxCookieFile.Encrypted -> {
                    require(!password.isNullOrEmpty()) { "Требуется пароль для расшифровки файла" }
                    RufoxCookieTransfer.decrypt(cookieFile.envelope, password.toCharArray())
                }
            }
            return sanitizePayload(
                RufoxBackupPayload(
                    exportedAtMillis = System.currentTimeMillis(),
                    cookies = cookies
                )
            )
        }

        val root = JSONObject(trimmed)
        val format = root.optString("format")
        val rawPayload = when (format) {
            LEGACY_ENCRYPTED_BACKUP_FORMAT -> {
                require(!password.isNullOrEmpty()) { "Требуется пароль для расшифровки файла" }
                val plain = RufoxCookieTransfer.decryptPayload(
                    envelope = root,
                    password = password.toCharArray(),
                    expectedFormat = LEGACY_ENCRYPTED_BACKUP_FORMAT,
                    expectedVersion = 1
                )
                parseLegacyRufoxBackup(JSONObject(plain))
            }
            LEGACY_BACKUP_FORMAT -> parseLegacyRufoxBackup(root)
            LEGACY_COOKIES_FORMAT -> {
                require(!password.isNullOrEmpty()) { "Требуется пароль для расшифровки файла" }
                val cookies = RufoxCookieTransfer.decrypt(root, password.toCharArray())
                RufoxBackupPayload(
                    exportedAtMillis = System.currentTimeMillis(),
                    cookies = cookies
                )
            }
            else -> decodeNextEnvelope(trimmed, password)
        }
        return sanitizePayload(rawPayload)
    }

    private fun decodeNextEnvelope(rawJson: String, password: String?): RufoxBackupPayload {
        val envelope = json.decodeFromString<EncryptedEnvelope>(rawJson)
        require(envelope.format == NEXT_FORMAT) { "Неподдерживаемый формат файла" }
        return if (!envelope.encrypted) {
            requireNotNull(envelope.plainPayload) { "Отсутствуют данные резервной копии" }
        } else {
            require(!password.isNullOrEmpty()) { "Требуется пароль для расшифровки файла" }
            require(envelope.iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "Некорректные параметры KDF" }
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(envelope.saltBase64)
            val iv = decoder.decode(envelope.ivBase64)
            val cipherBytes = decoder.decode(envelope.ciphertextBase64)
            require(salt.size >= SALT_BYTES && iv.size == IV_BYTES && cipherBytes.size > GCM_TAG_BITS / 8) {
                "Некорректные параметры шифрования"
            }
            val key = deriveKey(password, salt, envelope.iterations)
            val plainBytes = try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.doFinal(cipherBytes)
            } catch (_: GeneralSecurityException) {
                throw RufoxWrongPasswordException()
            }
            json.decodeFromString<RufoxBackupPayload>(String(plainBytes, StandardCharsets.UTF_8))
        }
    }

    private fun readLegacyString(prefsObj: JSONObject, key: String): String? {
        if (!prefsObj.has(key)) return null
        val wrapped = prefsObj.optJSONObject(key)
        if (wrapped != null && wrapped.has("v")) {
            return if (wrapped.optString("t") == "s" || wrapped.opt("v") is String) {
                wrapped.optString("v")
            } else {
                null
            }
        }
        return prefsObj.optString(key).takeIf { it.isNotEmpty() }
    }

    private fun readLegacyBool(prefsObj: JSONObject, key: String): Boolean? {
        if (!prefsObj.has(key)) return null
        val wrapped = prefsObj.optJSONObject(key)
        if (wrapped != null && wrapped.has("v")) {
            return if (wrapped.optString("t") == "b" || wrapped.opt("v") is Boolean) {
                wrapped.optBoolean("v")
            } else {
                null
            }
        }
        val raw = prefsObj.opt(key)
        return raw as? Boolean
    }

    private fun readLegacyStringSet(prefsObj: JSONObject, key: String): List<String>? {
        if (!prefsObj.has(key)) return null
        val wrapped = prefsObj.optJSONObject(key)
        val arr = when {
            wrapped != null && wrapped.optString("t") == "ss" -> wrapped.optJSONArray("v")
            else -> prefsObj.optJSONArray(key)
        } ?: return null
        return (0 until arr.length()).mapNotNull { idx ->
            arr.optString(idx).trim().takeIf { it.isNotEmpty() }
        }
    }

    private fun parseLegacyRufoxBackup(root: JSONObject): RufoxBackupPayload {
        val sections = root.optJSONObject("sections") ?: root
        val cookies = sections.optJSONArray("cookies")?.let { RufoxCookieTransfer.parseJsonList(it) }.orEmpty()
        val geckoPrefs = mutableListOf<ExportedGeckoPref>()
        val containers = mutableListOf<RufoxContainer>()
        var importedSettings: BrowserSettings? = null

        val settingsObj = sections.optJSONObject("settings")
        if (settingsObj != null) {
            val prefsObj = settingsObj.optJSONObject("prefs")
            if (prefsObj != null) {
                val rawContainers = readLegacyString(prefsObj, "rufox_containers")
                if (!rawContainers.isNullOrBlank()) {
                    runCatching {
                        val arr = JSONArray(rawContainers)
                        for (i in 0 until minOf(arr.length(), RufoxContainerSpec.MAX_CONTAINERS)) {
                            val c = arr.optJSONObject(i) ?: continue
                            val id = c.optString("id")
                            if (!RufoxContainerSpec.isValidContextId(id)) continue
                            val name = RufoxContainerSpec.cleanName(c.optString("name")).ifEmpty { id }
                            val colorKey = c.optString("color", "blue")
                            val iconKey = RufoxContainerSpec.normalizeIconKey(c.optString("icon", "fingerprint"))
                            containers.add(
                                RufoxContainer(
                                    id = id,
                                    name = name,
                                    colorArgb = RufoxContainerSpec.colorArgbForKey(colorKey),
                                    iconKey = iconKey
                                )
                            )
                        }
                    }
                }

                var mapped = BrowserSettings()
                var anyMapped = false

                readLegacyBool(prefsObj, "pref_key_rufox_site_dark_mode")
                    ?.let { mapped = mapped.copy(darkSitesEnabled = it); anyMapped = true }
                    ?: readLegacyBool(prefsObj, "pref_key_rufox_dark_mode")
                        ?.let { mapped = mapped.copy(darkSitesEnabled = it); anyMapped = true }

                readLegacyStringSet(prefsObj, "pref_key_rufox_dark_mode_exceptions")?.let { list ->
                    mapped = mapped.copy(darkSitesExceptions = list.distinct())
                    anyMapped = true
                }

                readLegacyBool(prefsObj, "pref_key_dark_theme")?.let { isDark ->
                    if (isDark) {
                        mapped = mapped.copy(themeMode = ThemeMode.DARK)
                        anyMapped = true
                    }
                }
                readLegacyBool(prefsObj, "pref_key_light_theme")?.let { isLight ->
                    if (isLight) {
                        mapped = mapped.copy(themeMode = ThemeMode.LIGHT)
                        anyMapped = true
                    }
                }

                val legacyProvider = readLegacyString(prefsObj, "pref_key_rufox_translator")
                val legacyTargetLang = readLegacyString(prefsObj, "pref_key_rufox_translate_target_language")
                val legacyNeverHosts = readLegacyStringSet(prefsObj, "pref_key_rufox_translate_never_hosts")
                val legacyNeverLangs = readLegacyStringSet(prefsObj, "rufox_translate_never_languages")
                if (legacyProvider != null || legacyTargetLang != null || legacyNeverHosts != null || legacyNeverLangs != null) {
                    val prov = when (legacyProvider?.lowercase()) {
                        "yandex" -> TranslatorProvider.YANDEX
                        "firefox" -> TranslatorProvider.LOCAL_GECKO
                        "google" -> TranslatorProvider.GOOGLE
                        else -> mapped.translator.provider
                    }
                    val target = if (legacyTargetLang != null) {
                        RufoxTranslationLanguages.normalizeCode(legacyTargetLang).orEmpty()
                    } else {
                        mapped.translator.targetLanguage
                    }
                    mapped = mapped.copy(
                        translator = TranslatorConfig(
                            provider = prov,
                            targetLanguage = target,
                            neverTranslateHosts = legacyNeverHosts?.distinct() ?: mapped.translator.neverTranslateHosts,
                            neverTranslateLanguages = legacyNeverLangs?.mapNotNull { RufoxTranslationLanguages.normalizeCode(it) }?.distinct()
                                ?: mapped.translator.neverTranslateLanguages
                        )
                    )
                    anyMapped = true
                }

                readLegacyBool(prefsObj, "pref_key_rufox_haptics")?.let {
                    mapped = mapped.copy(hapticsEnabled = it)
                    anyMapped = true
                }
                readLegacyBool(prefsObj, "pref_key_rufox_ask_external_link_mode")?.let {
                    mapped = mapped.copy(askExternalLinkMode = it)
                    anyMapped = true
                }
                readLegacyBool(prefsObj, "pref_key_https_only_mode")?.let {
                    mapped = mapped.copy(httpsOnly = it)
                    anyMapped = true
                }
                readLegacyBool(prefsObj, "pref_key_allow_screenshots_in_private_mode")?.let { allow ->
                    mapped = mapped.copy(blockIncognitoScreenshots = !allow)
                    anyMapped = true
                }
                readLegacyBool(prefsObj, "pref_key_dynamic_toolbar")?.let {
                    mapped = mapped.copy(collapseToolbarOnScroll = it)
                    anyMapped = true
                }
                readLegacyBool(prefsObj, "pref_key_swipe_toolbar_switch_tabs")?.let {
                    mapped = mapped.copy(swipeToolbarToSwitchTabs = it)
                    anyMapped = true
                }
                readLegacyBool(prefsObj, "pref_key_rufox_ministry_certs")?.let { enabled ->
                    mapped = mapped.copy(
                        ministryCert = MinistryCertConfig(
                            zoneRuEnabled = enabled,
                            zoneRfEnabled = enabled,
                            zoneSuEnabled = enabled
                        )
                    )
                    anyMapped = true
                }
                readLegacyBool(prefsObj, "rufox_cookie_auto_delete")?.let {
                    mapped = mapped.copy(cookieAutoDelete = it)
                    anyMapped = true
                }
                readLegacyStringSet(prefsObj, "rufox_cookie_keep_sites")?.let { kept ->
                    mapped = mapped.copy(keptCookieSites = kept.distinct())
                    anyMapped = true
                }

                if (anyMapped) {
                    importedSettings = mapped
                }
            }

            val gpArr = settingsObj.optJSONArray("geckoPrefs")
            if (gpArr != null) {
                for (i in 0 until gpArr.length()) {
                    val gp = gpArr.optJSONObject(i) ?: continue
                    val key = gp.optString("n").ifBlank { gp.optString("name") }
                    if (key.isBlank()) continue
                    val typeCode = gp.optString("t")
                    when {
                        typeCode == "b" -> geckoPrefs.add(ExportedGeckoPref(key = key, boolValue = gp.optBoolean("v")))
                        typeCode == "i" -> geckoPrefs.add(ExportedGeckoPref(key = key, intValue = gp.optInt("v")))
                        typeCode == "s" -> geckoPrefs.add(ExportedGeckoPref(key = key, stringValue = gp.optString("v")))
                        else -> {
                            when (val value = gp.opt("v") ?: gp.opt("value")) {
                                is Boolean -> geckoPrefs.add(ExportedGeckoPref(key = key, boolValue = value))
                                is Number -> geckoPrefs.add(ExportedGeckoPref(key = key, intValue = value.toInt()))
                                is String -> geckoPrefs.add(ExportedGeckoPref(key = key, stringValue = value))
                            }
                        }
                    }
                }
            }
        }

        val bookmarkFolders = mutableListOf<BookmarkFolder>()
        val bookmarks = mutableListOf<RufoxBookmark>()
        val bmRoot = sections.optJSONObject("bookmarks")
        if (bmRoot != null) {
            val rootPosCounter = IntArray(1)
            val now = System.currentTimeMillis()
            fun walk(arr: JSONArray?, folderId: String?, folderName: String, useRootCounter: Boolean) {
                if (arr == null) return
                var localPos = 0
                for (i in 0 until arr.length()) {
                    val node = arr.optJSONObject(i) ?: continue
                    val tag = node.optString("t").ifBlank { node.optString("type") }
                    val title = node.optString("title").trim()
                    val pos = if (useRootCounter) rootPosCounter[0]++ else localPos++
                    if (tag == "f" || tag == "folder") {
                        val newFid = UUID.randomUUID().toString()
                        val fname = title.ifEmpty { "Папка" }
                        bookmarkFolders.add(
                            BookmarkFolder(
                                id = newFid,
                                name = fname,
                                parentId = folderId,
                                position = pos,
                                createdAt = now
                            )
                        )
                        walk(node.optJSONArray("children"), newFid, fname, useRootCounter = false)
                    } else {
                        val url = node.optString("url").trim()
                        if (RufoxUrlResolver.isSafeNavigableUrl(url)) {
                            bookmarks.add(
                                RufoxBookmark(
                                    id = UUID.randomUUID().toString(),
                                    title = title.ifEmpty { RufoxUrlResolver.extractHost(url).ifEmpty { url } },
                                    url = url,
                                    folderId = folderId,
                                    folderName = folderName,
                                    position = pos,
                                    createdAt = now
                                )
                            )
                        }
                    }
                }
            }
            listOf("mobile", "toolbar", "menu", "unfiled").forEach { key ->
                walk(bmRoot.optJSONArray(key), null, "", useRootCounter = true)
            }
        }

        val homeFolders = mutableListOf<HomeFolder>()
        val homeShortcuts = mutableListOf<HomeShortcut>()
        val homeObj = sections.optJSONObject("homepage")
        if (homeObj != null) {
            val shortcutFolderByKey = mutableMapOf<String, String>()
            val foldersById = LinkedHashMap<String, HomeFolder>()
            val fArr = homeObj.optJSONArray("folders")
            if (fArr != null) {
                for (i in 0 until fArr.length()) {
                    val f = fArr.optJSONObject(i) ?: continue
                    val fid = f.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val fname = f.optString("title").trim().ifEmpty { "Папка" }
                    foldersById[fid] = HomeFolder(id = fid, name = fname)
                    val keys = f.optJSONArray("keys") ?: f.optJSONArray("shortcutKeys")
                    if (keys != null) {
                        for (j in 0 until keys.length()) {
                            val k = keys.optString(j)
                            if (k.isNotBlank()) shortcutFolderByKey[k] = fid
                        }
                    }
                }
            }

            val shortcutsByKey = LinkedHashMap<String, HomeShortcut>()
            val pArr = homeObj.optJSONArray("pinned")
            if (pArr != null) {
                for (i in 0 until pArr.length()) {
                    val p = pArr.optJSONObject(i) ?: continue
                    val url = p.optString("url").trim()
                    if (!RufoxUrlResolver.isSafeNavigableUrl(url)) continue
                    val key = p.optString("k").ifBlank { p.optString("key").ifBlank { "p$i" } }
                    val title = p.optString("title").trim().ifEmpty { RufoxUrlResolver.extractHost(url).ifEmpty { url } }
                    val color = RufoxDefaults.groupPalette[i % RufoxDefaults.groupPalette.size]
                    shortcutsByKey[key] = HomeShortcut(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        url = url,
                        badgeText = title.take(2).uppercase(),
                        colorArgb = color,
                        folderId = shortcutFolderByKey[key]
                    )
                }
            }

            val gridOrder = homeObj.optJSONArray("gridOrder")
            val addedFolderIds = mutableSetOf<String>()
            val addedShortcutKeys = mutableSetOf<String>()
            if (gridOrder != null) {
                for (i in 0 until gridOrder.length()) {
                    val token = gridOrder.optString(i)
                    when {
                        token.startsWith("f:") -> {
                            val fid = token.removePrefix("f:")
                            val folder = foldersById[fid]
                            if (folder != null && addedFolderIds.add(fid)) {
                                homeFolders.add(folder)
                            }
                        }
                        token.startsWith("s:") -> {
                            val sk = token.removePrefix("s:")
                            val sc = shortcutsByKey[sk]
                            if (sc != null && addedShortcutKeys.add(sk)) {
                                homeShortcuts.add(sc)
                            }
                        }
                    }
                }
            }
            foldersById.forEach { (fid, folder) ->
                if (addedFolderIds.add(fid)) homeFolders.add(folder)
            }
            shortcutsByKey.forEach { (sk, sc) ->
                if (addedShortcutKeys.add(sk)) homeShortcuts.add(sc)
            }
        }

        return RufoxBackupPayload(
            exportedAtMillis = root.optLong("createdAt", System.currentTimeMillis()),
            settings = importedSettings,
            cookies = cookies,
            geckoPrefs = geckoPrefs,
            containers = containers,
            homeFolders = homeFolders,
            homeShortcuts = homeShortcuts,
            bookmarkFolders = bookmarkFolders,
            bookmarks = bookmarks
        )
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
        val existingFolderNames = existingFolders.map { it.name.lowercase() }.toSet()
        val existingShortcutUrls = existingShortcuts.map { it.url }.toSet()
        val existingContainerIds = existingContainers.map { it.id }.toSet()
        val existingHistoryKeys = existingHistory.map { it.url to it.contextId }.toSet()

        val mergedBookmarksPreview = RufoxBookmarkHtmlCodec.mergeImportedTree(
            existingFolders = existingBookmarkFolders,
            existingBookmarks = existingBookmarks,
            importedFolders = incoming.bookmarkFolders,
            importedBookmarks = incoming.bookmarks
        )
        val newBm = mergedBookmarksPreview.addedBookmarks
        val dupBm = (incoming.bookmarks.size - newBm).coerceAtLeast(0)
        val newBmFolders = mergedBookmarksPreview.addedFolders
        val newFolders = incoming.homeFolders.count { it.name.lowercase() !in existingFolderNames }
        val newSc = incoming.homeShortcuts.count { it.url !in existingShortcutUrls }
        val dupSc = incoming.homeShortcuts.size - newSc
        val newContainers = incoming.containers.count { it.id !in existingContainerIds }
        val newHistory = incoming.history.count { (it.url to it.contextId) !in existingHistoryKeys }
        val dupHistory = incoming.history.size - newHistory
        val containerCookies = incoming.cookies.count { RufoxCookieTransfer.isValidContainerStoreId(it.storeId) }

        return ImportPreviewStats(
            cookiesCount = incoming.cookies.size,
            containerCookiesCount = containerCookies,
            geckoPrefsCount = incoming.geckoPrefs.size,
            newBookmarks = newBm,
            newBookmarkFolders = newBmFolders,
            newFolders = newFolders,
            newShortcuts = newSc,
            newContainers = newContainers,
            newHistory = newHistory,
            duplicatesSkipped = dupBm + dupSc + dupHistory,
            includesSettings = incoming.settings != null || incoming.geckoPrefs.isNotEmpty()
        )
    }

    private fun sanitizePayload(payload: RufoxBackupPayload): RufoxBackupPayload {
        return payload.copy(
            containers = payload.containers.filter { RufoxContainerSpec.isValidContextId(it.id) }.take(RufoxContainerSpec.MAX_CONTAINERS),
            cookies = payload.cookies.take(RufoxCookieTransfer.MAX_COOKIES),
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

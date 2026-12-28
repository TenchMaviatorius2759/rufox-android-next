package org.rufox.next.core.storage

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.rufox.next.core.model.RufoxContainerSpec
import org.rufox.next.core.model.RufoxCookieItem
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed interface RufoxCookieFile {
    data class Plain(val cookies: List<RufoxCookieItem>) : RufoxCookieFile
    data class Encrypted(val envelope: JSONObject) : RufoxCookieFile
}

class RufoxWrongPasswordException : Exception("Неверный пароль")

object RufoxCookieTransfer {
    private const val FORMAT = "rufox-cookies"
    private const val VERSION = 1
    private const val ITERATIONS = 310_000
    private const val MIN_ITERATIONS = 100_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val NETSCAPE_FIELDS = 7

    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_FILE_BYTES = 5 * 1024 * 1024
    const val MAX_COOKIES = 10_000

    private val random = SecureRandom()

    fun isValidContainerStoreId(storeId: String): Boolean {
        return RufoxContainerSpec.isValidContainerStoreId(storeId)
    }

    fun toJsonArray(cookies: List<RufoxCookieItem>): JSONArray {
        val array = JSONArray()
        cookies.forEach { c ->
            val obj = JSONObject()
                .put("domain", c.domain)
                .put("hostOnly", !c.domain.startsWith("."))
                .put("name", c.name)
                .put("value", c.value)
                .put("path", c.path)
                .put("secure", c.secure)
                .put("httpOnly", c.httpOnly)
                .put("sameSite", c.sameSite.ifEmpty { "unspecified" })
                .put("session", c.session || c.expirationDate <= 0.0)
            if (!c.session && c.expirationDate > 0.0) {
                obj.put("expirationDate", c.expirationDate)
            }
            if (isValidContainerStoreId(c.storeId)) {
                obj.put("storeId", c.storeId)
            }
            if (c.firstPartyDomain.isNotEmpty()) {
                obj.put("firstPartyDomain", c.firstPartyDomain)
            }
            if (c.partitionTopLevelSite.isNotEmpty()) {
                obj.put("partitionKey", JSONObject().put("topLevelSite", c.partitionTopLevelSite))
            }
            array.put(obj)
        }
        return array
    }

    fun toPlainJson(cookies: List<RufoxCookieItem>): String {
        return toJsonArray(cookies).toString(2)
    }

    fun encrypt(cookies: List<RufoxCookieItem>, password: CharArray): String {
        return encryptPayload(
            plainText = toPlainJson(cookies),
            password = password,
            format = FORMAT,
            version = VERSION
        )
    }

    fun decrypt(envelope: JSONObject, password: CharArray): List<RufoxCookieItem> {
        val plain = decryptPayload(envelope, password, FORMAT, VERSION)
        return parseJsonList(JSONArray(plain))
    }

    fun encryptPayload(
        plainText: String,
        password: CharArray,
        format: String,
        version: Int
    ): String {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, ITERATIONS), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD("$format:$version".toByteArray(StandardCharsets.UTF_8))
        val data = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val base64 = Base64.getEncoder()
        return JSONObject()
            .put("format", format)
            .put("version", version)
            .put("kdf", "PBKDF2-HMAC-SHA256")
            .put("iterations", ITERATIONS)
            .put("salt", base64.encodeToString(salt))
            .put("iv", base64.encodeToString(iv))
            .put("data", base64.encodeToString(data))
            .toString(2)
    }

    fun decryptPayload(
        envelope: JSONObject,
        password: CharArray,
        expectedFormat: String,
        expectedVersion: Int
    ): String {
        val iterations = envelope.optInt("iterations")
        require(envelope.optString("format") == expectedFormat) { "Неподдерживаемый формат файла" }
        require(envelope.optInt("version") == expectedVersion) { "Неподдерживаемая версия файла" }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "Некорректные параметры KDF" }
        val base64 = Base64.getDecoder()
        val salt = base64.decode(envelope.getString("salt"))
        val iv = base64.decode(envelope.getString("iv"))
        val data = base64.decode(envelope.getString("data"))
        require(salt.size == SALT_BYTES && iv.size == IV_BYTES && data.size > TAG_BITS / 8) {
            "Некорректный заголовок шифрования"
        }
        val plain = try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD("$expectedFormat:$expectedVersion".toByteArray(StandardCharsets.UTF_8))
            cipher.doFinal(data)
        } catch (_: GeneralSecurityException) {
            throw RufoxWrongPasswordException()
        }
        return String(plain, StandardCharsets.UTF_8)
    }

    fun read(text: String): RufoxCookieFile {
        require(text.length <= MAX_FILE_BYTES) { "Файл cookie слишком большой" }
        val trimmed = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return try {
            when {
                trimmed.startsWith("{") -> {
                    val json = JSONObject(trimmed)
                    require(json.optString("format") == FORMAT) { "Не является файлом cookie Rufox" }
                    RufoxCookieFile.Encrypted(json)
                }
                trimmed.startsWith("[") -> RufoxCookieFile.Plain(parseJsonList(JSONArray(trimmed)))
                else -> RufoxCookieFile.Plain(parseNetscape(trimmed))
            }
        } catch (e: JSONException) {
            throw IllegalArgumentException("Повреждённый JSON", e)
        }
    }

    fun parseJsonList(array: JSONArray): List<RufoxCookieItem> {
        val count = minOf(array.length(), MAX_COOKIES)
        val result = ArrayList<RufoxCookieItem>(count)
        for (index in 0 until count) {
            val json = array.optJSONObject(index) ?: continue
            val rawDomain = json.optString("domain").trim().lowercase(Locale.ROOT)
            if (rawDomain.isEmpty()) continue
            val hostOnly = if (json.has("hostOnly")) json.optBoolean("hostOnly") else !rawDomain.startsWith(".")
            val expires = json.optDouble("expirationDate", 0.0).takeIf { it.isFinite() } ?: 0.0
            val partition = json.optJSONObject("partitionKey")?.optString("topLevelSite")
                ?: json.optString("partitionTopLevelSite")
            val storeId = json.optString("storeId").takeIf(::isValidContainerStoreId) ?: "firefox-default"
            result.add(
                RufoxCookieItem(
                    name = json.optString("name"),
                    value = json.optString("value"),
                    domain = normalizeDomain(rawDomain, hostOnly),
                    path = json.optString("path").ifEmpty { "/" },
                    secure = json.optBoolean("secure"),
                    httpOnly = json.optBoolean("httpOnly"),
                    sameSite = normalizeSameSite(json.optString("sameSite")),
                    session = json.optBoolean("session", expires <= 0.0) || expires <= 0.0,
                    expirationDate = expires,
                    storeId = storeId,
                    firstPartyDomain = json.optString("firstPartyDomain"),
                    partitionTopLevelSite = partition.orEmpty()
                )
            )
        }
        return result
    }

    private fun parseNetscape(text: String): List<RufoxCookieItem> {
        val cookies = text.lineSequence()
            .mapNotNull { raw ->
                var line = raw.trimEnd('\r')
                var httpOnly = false
                if (line.startsWith("#HttpOnly_")) {
                    httpOnly = true
                    line = line.removePrefix("#HttpOnly_")
                }
                if (line.isBlank() || line.startsWith("#")) return@mapNotNull null
                val fields = line.split('\t')
                if (fields.size < NETSCAPE_FIELDS) return@mapNotNull null
                val subdomains = fields[1].equals("TRUE", ignoreCase = true)
                val expires = fields[4].toDoubleOrNull() ?: 0.0
                val rawDomain = fields[0].trim().lowercase(Locale.ROOT)
                if (rawDomain.isEmpty()) return@mapNotNull null
                RufoxCookieItem(
                    name = fields[5],
                    value = fields.subList(6, fields.size).joinToString("\t"),
                    domain = normalizeDomain(rawDomain, hostOnly = !subdomains),
                    path = fields[2].ifEmpty { "/" },
                    secure = fields[3].equals("TRUE", ignoreCase = true),
                    httpOnly = httpOnly,
                    sameSite = "unspecified",
                    session = expires <= 0.0,
                    expirationDate = expires,
                    storeId = "firefox-default",
                    firstPartyDomain = "",
                    partitionTopLevelSite = ""
                )
            }
            .take(MAX_COOKIES)
            .toList()
        require(cookies.isNotEmpty()) { "В файле не найдено cookie" }
        return cookies
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val copy = password.copyOf()
        val spec = PBEKeySpec(copy, salt, iterations, KEY_BITS)
        copy.fill('\u0000')
        val bytes = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        val keySpec = SecretKeySpec(bytes, "AES")
        bytes.fill(0)
        return keySpec
    }

    private fun normalizeDomain(domain: String, hostOnly: Boolean): String {
        val host = domain.removePrefix(".")
        return if (hostOnly) host else ".$host"
    }

    private fun normalizeSameSite(value: String): String {
        return when (value.lowercase(Locale.ROOT)) {
            "no_restriction", "none" -> "no_restriction"
            "lax" -> "lax"
            "strict" -> "strict"
            else -> "unspecified"
        }
    }
}

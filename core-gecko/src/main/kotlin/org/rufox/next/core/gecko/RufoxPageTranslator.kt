package org.rufox.next.core.gecko

import android.os.SystemClock
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import org.rufox.next.core.model.PageTranslationState
import org.rufox.next.core.model.RufoxTranslationLanguages
import org.rufox.next.core.model.SnippetTranslationState
import org.rufox.next.core.model.TranslationPhase
import org.rufox.next.core.model.TranslatorConfig
import org.rufox.next.core.model.TranslatorProvider
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID

object RufoxPageTranslator {
    private const val EXT_ID = "translate@rufox"
    private const val EXT_URI = "resource://android/assets/extensions/translate/"
    private const val NATIVE_APP = "rufox"
    private const val MAX_URL_LENGTH = 4096
    private const val MAX_REMEMBERED_PAGES = 64
    private const val PENDING_COMMAND_TTL_MS = 6000L
    private const val HTTP_OK = 200
    private const val HTTP_FORBIDDEN = 403
    private const val HTTP_TOO_MANY_REQUESTS = 429
    private const val TIMEOUT_MS = 20_000
    private const val BUFFER_SIZE = 16 * 1024
    private const val MAX_RESPONSE_BYTES = 4 * 1024 * 1024
    private const val KEY_TTL_MS = 20 * 60 * 1000L
    private const val GOOGLE_TRANSLATE_URL = "https://translate-pa.googleapis.com/v1/translateHtml"
    private const val YANDEX_TRANSLATE_URL = "https://translate.yandex.net/api/v1/tr.json/translate"
    private const val YANDEX_USER_AGENT = "ru.yandex.translate/24.10.1 (Android 14)"
    private const val USER_AGENT = "Mozilla/5.0 (Android 14; Mobile; rv:140.0) Gecko/140.0 Firefox/140.0"
    private const val GOOGLE_KEY_SCRIPT_URL =
        "https://translate.googleapis.com/_/translate_http/_/js/k=translate_http.tr.en_US.YusFYy3P_ro.O/" +
            "am=AAg/d=1/exm=el_conf/ed=1/rs=AN8SPfq1Hb8iJRleQqQc8zhdzXmF9E56eQ/m=el_main"

    private val keyPattern = Regex("['\"]x-goog-api-key['\"]\\s*:\\s*['\"](\\w{39})['\"]", RegexOption.IGNORE_CASE)
    private val entityRegex = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|amp|lt|gt|quot|apos|nbsp);")
    private val leftoverTagRegex = Regex("</?(?:a|b|i|pre)(?:\\s[^>]*)?>")
    private val htmlWrapperTagRegex = Regex("</?(?:b|i|pre)(?:\\s[^>]*)?>", RegexOption.IGNORE_CASE)
    private val langCodeRegex = Regex("[a-z]{2,3}")
    private val sessionCache = object : LruCache<String, String>(2000) {}
    private val fallbackGoogleKey = byteArrayOf(
        65, 73, 122, 97, 83, 121, 65, 84, 66, 88, 97, 106, 118, 122, 81, 76, 84, 68, 72, 69,
        81, 98, 99, 112, 113, 48, 73, 104, 101, 48, 118, 87, 68, 72, 109, 79, 53, 50, 48
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var installed: Boolean = false

    @Volatile
    private var activePort: WebExtension.Port? = null

    @Volatile
    private var currentConfig: TranslatorConfig = TranslatorConfig()

    @Volatile
    private var pendingCommand: JSONObject? = null

    @Volatile
    private var pendingCommandAt: Long = 0L

    @Volatile
    private var googleApiKey: String? = null

    @Volatile
    private var googleApiKeyTime: Long = 0L

    private val _externalStatus = MutableStateFlow<PageTranslationState?>(null)
    val externalStatus: StateFlow<PageTranslationState?> = _externalStatus.asStateFlow()

    private val _detectedLanguages = MutableStateFlow<Map<String, String>>(emptyMap())
    val detectedLanguages: StateFlow<Map<String, String>> = _detectedLanguages.asStateFlow()

    fun isWebPage(url: String?): Boolean {
        return !url.isNullOrBlank() &&
            (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true))
    }

    fun detectedLanguageFor(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return _detectedLanguages.value[url]
    }

    fun externalStatusFor(url: String?): PageTranslationState? {
        if (url.isNullOrBlank()) return null
        return _externalStatus.value?.takeIf { it.url == url }
    }

    fun isExternalActiveFor(url: String?): Boolean {
        val status = externalStatusFor(url) ?: return false
        return status.phase == TranslationPhase.TRANSLATING || status.phase == TranslationPhase.TRANSLATED
    }

    fun syncRuntime(runtime: GeckoRuntime, config: TranslatorConfig) {
        currentConfig = config
        ensureBuiltIn(runtime)
    }

    fun translate(
        runtime: GeckoRuntime,
        config: TranslatorConfig,
        url: String,
        markActiveTab: () -> Unit
    ) {
        if (!isWebPage(url)) return
        currentConfig = config
        markActiveTab()
        val targetCode = RufoxTranslationLanguages.effectiveTargetCode(config.targetLanguage)
        val payload = buildCommandPayload("translate", config.provider, targetCode, url)
        _externalStatus.value = PageTranslationState(
            url = url,
            phase = TranslationPhase.TRANSLATING,
            provider = config.provider,
            sourceLanguage = detectedLanguageFor(url),
            targetLanguage = targetCode
        )
        sendOrQueue(runtime, payload)
    }

    fun translateSnippet(
        config: TranslatorConfig,
        rawText: String,
        onResult: (SnippetTranslationState) -> Unit
    ) {
        val cleaned = rawText.trim().take(3000)
        val target = RufoxTranslationLanguages.effectiveTargetCode(config.targetLanguage)
        if (cleaned.isEmpty()) {
            onResult(
                SnippetTranslationState(
                    originalText = "",
                    translatedText = "",
                    provider = config.provider,
                    targetLanguage = target,
                    isLoading = false,
                    error = "Нет текста для перевода"
                )
            )
            return
        }
        scope.launch {
            val result = runCatching {
                translateWithCache(
                    texts = listOf(cleaned),
                    provider = config.provider,
                    target = target,
                    isHtml = false
                ).firstOrNull().orEmpty()
            }.fold(
                onSuccess = { translated ->
                    SnippetTranslationState(
                        originalText = cleaned,
                        translatedText = translated.ifBlank { cleaned },
                        provider = config.provider,
                        targetLanguage = target,
                        isLoading = false
                    )
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    SnippetTranslationState(
                        originalText = cleaned,
                        translatedText = "",
                        provider = config.provider,
                        targetLanguage = target,
                        isLoading = false,
                        error = err.message ?: "Не удалось перевести фрагмент"
                    )
                }
            )
            withContext(Dispatchers.Main) {
                onResult(result)
            }
        }
    }

    fun toggle(
        runtime: GeckoRuntime,
        config: TranslatorConfig,
        url: String,
        markActiveTab: () -> Unit
    ) {
        if (!isWebPage(url)) return
        currentConfig = config
        markActiveTab()
        if (isExternalActiveFor(url)) {
            restore(url)
            return
        }
        translate(runtime, config, url, markActiveTab)
    }

    fun restore(targetUrl: String? = null) {
        pendingCommand = null
        _externalStatus.value = null
        val payload = JSONObject().put("cmd", "restore")
        if (!targetUrl.isNullOrBlank()) {
            payload.put("targetUrl", targetUrl)
        }
        activePort?.let { port ->
            runCatching { port.postMessage(payload) }
        }
    }

    fun clearStatus() {
        _externalStatus.value = null
    }

    private fun buildCommandPayload(
        cmd: String,
        provider: TranslatorProvider,
        targetCode: String,
        url: String
    ): JSONObject {
        return JSONObject()
            .put("cmd", cmd)
            .put("targetUrl", url)
            .put("cacheKey", "${provider.name}:$targetCode")
            .put(
                "limits",
                JSONObject()
                    .put("texts", provider.maxTexts.coerceAtLeast(1))
                    .put("chars", provider.maxChars.coerceAtLeast(500))
            )
    }

    private fun sendOrQueue(runtime: GeckoRuntime, payload: JSONObject) {
        val port = activePort
        if (port != null) {
            runCatching { port.postMessage(payload) }.onFailure {
                pendingCommand = payload
                pendingCommandAt = SystemClock.elapsedRealtime()
                activePort = null
                ensureBuiltIn(runtime)
            }
        } else {
            pendingCommand = payload
            pendingCommandAt = SystemClock.elapsedRealtime()
            ensureBuiltIn(runtime)
        }
    }

    private fun ensureBuiltIn(runtime: GeckoRuntime) {
        if (installed) return
        installed = true
        runtime.webExtensionController.ensureBuiltIn(EXT_URI, EXT_ID).accept(
            { ext ->
                if (ext != null) {
                    attachDelegate(ext)
                    runtime.webExtensionController.setAllowedInPrivateBrowsing(ext, true).accept(
                        { updated ->
                            if (updated != null) {
                                attachDelegate(updated)
                            }
                        },
                        {}
                    )
                } else {
                    installed = false
                }
            },
            { installed = false }
        )
    }

    private fun attachDelegate(ext: WebExtension) {
        ext.setMessageDelegate(
            object : WebExtension.MessageDelegate {
                override fun onConnect(port: WebExtension.Port) {
                    activePort = port
                    port.setDelegate(object : WebExtension.PortDelegate {
                        override fun onPortMessage(message: Any, port: WebExtension.Port) {
                            val json = message as? JSONObject ?: return
                            when (json.optString("cmd")) {
                                "tr" -> scope.launch { handleTranslateRequest(json, port) }
                                "lang" -> rememberLanguage(json.optString("url"), json.optString("lang"))
                                "status" -> handleStatusMessage(json)
                                "error" -> {
                                    val url = json.optString("url")
                                    val err = json.optString("error").ifBlank { "Ошибка перевода" }
                                    if (url.isNotEmpty()) {
                                        _externalStatus.value = PageTranslationState(
                                            url = url,
                                            phase = TranslationPhase.ERROR,
                                            provider = currentConfig.provider,
                                            sourceLanguage = detectedLanguageFor(url),
                                            targetLanguage = RufoxTranslationLanguages.effectiveTargetCode(currentConfig.targetLanguage),
                                            error = err
                                        )
                                    }
                                }
                            }
                        }

                        override fun onDisconnect(port: WebExtension.Port) {
                            if (activePort === port) {
                                activePort = null
                            }
                        }
                    })
                    val queued = pendingCommand
                    if (queued != null && SystemClock.elapsedRealtime() - pendingCommandAt <= PENDING_COMMAND_TTL_MS) {
                        pendingCommand = null
                        runCatching { port.postMessage(queued) }
                    } else {
                        pendingCommand = null
                    }
                }
            },
            NATIVE_APP
        )
    }

    private fun rememberLanguage(url: String, language: String) {
        if (url.isEmpty() || url.length > MAX_URL_LENGTH || !langCodeRegex.matches(language)) return
        _detectedLanguages.update { map ->
            val updated = LinkedHashMap(map)
            updated.remove(url)
            updated[url] = language
            while (updated.size > MAX_REMEMBERED_PAGES) {
                updated.remove(updated.keys.first())
            }
            updated
        }
    }

    private fun handleStatusMessage(json: JSONObject) {
        val url = json.optString("url")
        if (url.isEmpty() || url.length > MAX_URL_LENGTH) return
        val cfg = currentConfig
        val target = RufoxTranslationLanguages.effectiveTargetCode(cfg.targetLanguage)
        when (json.optString("state")) {
            "translating" -> _externalStatus.value = PageTranslationState(
                url = url,
                phase = TranslationPhase.TRANSLATING,
                provider = cfg.provider,
                sourceLanguage = detectedLanguageFor(url),
                targetLanguage = target
            )
            "translated" -> _externalStatus.value = PageTranslationState(
                url = url,
                phase = TranslationPhase.TRANSLATED,
                provider = cfg.provider,
                sourceLanguage = detectedLanguageFor(url),
                targetLanguage = target
            )
            "error" -> _externalStatus.value = PageTranslationState(
                url = url,
                phase = TranslationPhase.ERROR,
                provider = cfg.provider,
                sourceLanguage = detectedLanguageFor(url),
                targetLanguage = target,
                error = json.optString("error").ifBlank { "Не удалось перевести страницу" }
            )
            "original" -> {
                if (_externalStatus.value?.url == url) {
                    _externalStatus.value = null
                }
            }
        }
    }

    private suspend fun handleTranslateRequest(request: JSONObject, port: WebExtension.Port) {
        val id = request.optInt("id")
        val isHtml = request.optString("format") == "html"
        val array = request.optJSONArray("texts") ?: JSONArray()
        val texts = List(array.length()) { array.optString(it) }
        val cfg = currentConfig
        val target = RufoxTranslationLanguages.effectiveTargetCode(cfg.targetLanguage)
        val reply = runCatching {
            translateWithCache(
                texts = texts,
                provider = cfg.provider,
                target = target,
                isHtml = isHtml
            )
        }.fold(
            onSuccess = { translated ->
                JSONObject()
                    .put("id", id)
                    .put("ok", true)
                    .put("texts", JSONArray(translated))
            },
            onFailure = { err ->
                if (err is CancellationException) throw err
                JSONObject()
                    .put("id", id)
                    .put("ok", false)
                    .put("error", err.message ?: err.javaClass.simpleName)
            }
        )
        withContext(Dispatchers.Main) {
            runCatching { port.postMessage(reply) }
        }
    }

    private fun translateWithCache(
        texts: List<String>,
        provider: TranslatorProvider,
        target: String,
        isHtml: Boolean
    ): List<String> {
        if (texts.isEmpty()) return emptyList()
        val formatTag = if (isHtml) "html" else "plain"
        val resolved = arrayOfNulls<String>(texts.size)
        val missingUnique = LinkedHashMap<String, MutableList<Int>>()
        texts.forEachIndexed { idx, src ->
            val key = "${provider.name}|$target|$formatTag|$src"
            val cached = synchronized(sessionCache) { sessionCache.get(key) }
            if (cached != null) {
                resolved[idx] = cached
            } else {
                missingUnique.getOrPut(src) { mutableListOf() }.add(idx)
            }
        }
        if (missingUnique.isNotEmpty()) {
            val missingList = missingUnique.keys.toList()
            val fetched = when (provider) {
                TranslatorProvider.GOOGLE -> translateGoogle(missingList, target, isHtml)
                TranslatorProvider.YANDEX -> translateYandex(missingList, target, isHtml)
            }
            missingList.forEachIndexed { i, src ->
                val tr = fetched.getOrNull(i).orEmpty()
                val key = "${provider.name}|$target|$formatTag|$src"
                if (tr.isNotEmpty()) {
                    synchronized(sessionCache) { sessionCache.put(key, tr) }
                }
                missingUnique[src].orEmpty().forEach { origIdx ->
                    resolved[origIdx] = tr
                }
            }
        }
        return List(texts.size) { idx -> resolved[idx].orEmpty() }
    }

    private fun translateGoogle(texts: List<String>, target: String, isHtml: Boolean): List<String> {
        val pieces = JSONArray(
            texts.map {
                if (isHtml) "<pre>$it</pre>" else "<pre>" + escapeHtml(it) + "</pre>"
            }
        )
        val body = JSONArray()
            .put(JSONArray().put(pieces).put("auto").put(target))
            .put("te")
            .toString()
        val response = httpPost(
            urlStr = GOOGLE_TRANSLATE_URL,
            body = body,
            headers = mapOf(
                "Content-Type" to "application/json+protobuf",
                "X-goog-api-key" to resolveGoogleKey(),
                "User-Agent" to USER_AGENT
            )
        )
        return parseGoogle(JSONArray(response), texts.size, isHtml)
    }

    private fun translateYandex(texts: List<String>, target: String, isHtml: Boolean): List<String> {
        val sid = UUID.randomUUID().toString().replace("-", "") + "-0-0"
        val encodedTarget = URLEncoder.encode(target, StandardCharsets.UTF_8.name())
        val formatParam = if (isHtml) "html" else "plain"
        val url = "$YANDEX_TRANSLATE_URL?lang=$encodedTarget&srv=android&sid=$sid&format=$formatParam"
        val body = texts.joinToString("&") {
            "text=" + URLEncoder.encode(it, StandardCharsets.UTF_8.name())
        }
        val response = httpPost(
            urlStr = url,
            body = body,
            headers = mapOf(
                "Content-Type" to "application/x-www-form-urlencoded; charset=UTF-8",
                "User-Agent" to YANDEX_USER_AGENT
            )
        )
        return parseYandex(JSONObject(response), texts.size)
    }

    @Synchronized
    private fun resolveGoogleKey(): String {
        val now = SystemClock.elapsedRealtime()
        googleApiKey?.takeIf { now - googleApiKeyTime < KEY_TTL_MS }?.let { return it }
        val fetched = runCatching {
            val script = httpGet(GOOGLE_KEY_SCRIPT_URL)
            keyPattern.find(script)?.groupValues?.get(1)
        }.getOrNull()
        val key = fetched ?: String(fallbackGoogleKey, StandardCharsets.US_ASCII)
        googleApiKey = key
        googleApiKeyTime = now
        return key
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
        }
        return try {
            val status = conn.responseCode
            check(status == HTTP_OK) { "HTTP $status" }
            conn.inputStream.use(::readLimited)
        } finally {
            conn.disconnect()
        }
    }

    private fun httpPost(urlStr: String, body: String, headers: Map<String, String>): String {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            useCaches = false
            doOutput = true
            instanceFollowRedirects = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            setFixedLengthStreamingMode(bytes.size)
        }
        return try {
            conn.outputStream.use { it.write(bytes) }
            val status = conn.responseCode
            if (status == HTTP_TOO_MANY_REQUESTS) error("Слишком много запросов, повторите позже")
            if (status == HTTP_FORBIDDEN) googleApiKey = null
            val stream = if (status in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = stream.use(::readLimited)
            check(status == HTTP_OK) { "HTTP $status" }
            text
        } finally {
            conn.disconnect()
        }
    }

    private fun readLimited(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            check(out.size() + read <= MAX_RESPONSE_BYTES) { "Ответ сервера слишком большой" }
            out.write(buffer, 0, read)
        }
        return out.toString(StandardCharsets.UTF_8.name())
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
    }

    private fun unescapeHtml(text: String): String {
        return entityRegex.replace(text) { match ->
            when (val name = match.groupValues[1]) {
                "amp" -> "&"
                "lt" -> "<"
                "gt" -> ">"
                "quot" -> "\""
                "apos" -> "'"
                "nbsp" -> "\u00a0"
                else -> {
                    val code = if (name.startsWith("#x", ignoreCase = true)) {
                        name.substring(2).toIntOrNull(16)
                    } else {
                        name.substring(1).toIntOrNull()
                    }
                    code?.takeIf { Character.isValidCodePoint(it) }
                        ?.let { String(Character.toChars(it)) }
                        ?: match.value
                }
            }
        }
    }

    private fun cleanGooglePiece(piece: String, isHtml: Boolean): String {
        var result = piece
        if (result.contains("<pre")) {
            result = result.replace("</pre>", "")
            val gt = result.indexOf('>')
            if (gt >= 0 && gt + 1 <= result.length) {
                result = result.substring(gt + 1)
            }
        }
        val sentences = mutableListOf<String>()
        var index = 0
        while (true) {
            val start = result.indexOf("<b>", index)
            if (start == -1) break
            val end = result.indexOf("<i>", start)
            if (end == -1) {
                sentences.add(result.substring(start + 3))
                break
            }
            sentences.add(result.substring(start + 3, end))
            index = end
        }
        if (sentences.isNotEmpty()) {
            result = sentences.joinToString(" ")
        }
        return if (isHtml) {
            htmlWrapperTagRegex.replace(result, "")
        } else {
            unescapeHtml(leftoverTagRegex.replace(result, ""))
        }
    }

    private fun parseYandex(json: JSONObject, expected: Int): List<String> {
        val code = json.optInt("code", 0)
        check(code == HTTP_OK) {
            "Яндекс: ${json.optString("message").ifEmpty { "код $code" }}"
        }
        val array = json.optJSONArray("text") ?: error("Яндекс не вернул перевод")
        check(array.length() == expected) {
            "Яндекс вернул ${array.length()} из $expected фрагментов"
        }
        return List(expected) { array.optString(it) }
    }

    private fun parseGoogle(array: JSONArray, expected: Int, isHtml: Boolean): List<String> {
        val translations = array.optJSONArray(0) ?: error("Google не вернул перевод")
        check(translations.length() == expected) {
            "Google вернул ${translations.length()} из $expected фрагментов"
        }
        return List(expected) { cleanGooglePiece(translations.optString(it), isHtml) }
    }
}

package org.rufox.next.core.design

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.rufox.next.core.model.RufoxUrlResolver
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

object RufoxTabThumbnailCache {
    private const val MAX_THUMB_WIDTH = 360
    private val cache = object : LruCache<String, ImageBitmap>(32) {}
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun put(tabId: String, raw: Bitmap) {
        if (tabId.isBlank() || raw.isRecycled || raw.width <= 0 || raw.height <= 0) return
        val software = if (raw.config == Bitmap.Config.HARDWARE) {
            runCatching { raw.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        } else {
            raw
        }
        val scaled = if (software.width > MAX_THUMB_WIDTH) {
            val ratio = MAX_THUMB_WIDTH.toFloat() / software.width.toFloat()
            val targetH = (software.height * ratio).toInt().coerceAtLeast(1)
            runCatching { Bitmap.createScaledBitmap(software, MAX_THUMB_WIDTH, targetH, true) }.getOrDefault(software)
        } else {
            software
        }
        cache.put(tabId, scaled.asImageBitmap())
        _revision.update { it + 1 }
    }

    fun get(tabId: String): ImageBitmap? {
        return cache.get(tabId)
    }

    fun remove(tabId: String) {
        if (cache.remove(tabId) != null) {
            _revision.update { it + 1 }
        }
    }
}

object RufoxFaviconLoader {
    private const val MAX_ICON_BYTES = 256 * 1024
    private const val TIMEOUT_MS = 3500
    private const val NEGATIVE_TTL_MS = 5 * 60 * 1000L

    private val memoryCache = object : LruCache<String, ImageBitmap>(128) {}
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ImageBitmap?>>()
    private val failedAt = ConcurrentHashMap<String, Long>()
    private val ipv4Regex = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$")

    fun getCached(rawUrl: String): ImageBitmap? {
        val host = RufoxUrlResolver.extractHost(rawUrl)
        if (host.isEmpty() || !host.contains('.')) return null
        return memoryCache.get(host)
    }

    private fun isPrivateOrLocalHost(host: String): Boolean {
        val h = host.lowercase()
        if (h == "localhost" || h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".internal") || h.endsWith(".home.arpa")) {
            return true
        }
        if (h.contains(':') || ipv4Regex.matches(h)) return true
        return false
    }

    suspend fun loadForUrl(context: Context, rawUrl: String): ImageBitmap? {
        val host = RufoxUrlResolver.extractHost(rawUrl)
        if (host.isEmpty() || !host.contains('.') || isPrivateOrLocalHost(host)) return null
        memoryCache.get(host)?.let { return it }
        val prevFail = failedAt[host]
        if (prevFail != null && SystemClock.elapsedRealtime() - prevFail < NEGATIVE_TTL_MS) {
            return null
        }
        val created = CompletableDeferred<ImageBitmap?>()
        val existing = inFlight.putIfAbsent(host, created)
        if (existing != null) {
            return existing.await()
        }
        return try {
            val loaded = withContext(Dispatchers.IO) {
                val cacheDir = File(context.cacheDir, "rufox_favicons").apply { mkdirs() }
                val cacheFile = File(cacheDir, sha256Short(host) + ".png")
                if (cacheFile.exists() && cacheFile.length() in 16..MAX_ICON_BYTES) {
                    val decoded = BitmapFactory.decodeFile(cacheFile.absolutePath)?.asImageBitmap()
                    if (decoded != null) {
                        memoryCache.put(host, decoded)
                        return@withContext decoded
                    }
                }
                val candidates = listOf(
                    "https://icons.duckduckgo.com/ip3/$host.ico",
                    "https://$host/favicon.ico",
                    "https://www.google.com/s2/favicons?domain=$host&sz=128"
                )
                for (candidate in candidates) {
                    val bmp = fetchBitmap(candidate)
                    if (bmp != null && bmp.width >= 16 && bmp.height >= 16) {
                        runCatching {
                            cacheFile.outputStream().use { out ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                            }
                        }
                        val img = bmp.asImageBitmap()
                        memoryCache.put(host, img)
                        return@withContext img
                    }
                }
                failedAt[host] = SystemClock.elapsedRealtime()
                null
            }
            created.complete(loaded)
            loaded
        } catch (t: Throwable) {
            created.complete(null)
            throw t
        } finally {
            inFlight.remove(host, created)
        }
    }

    private fun fetchBitmap(urlString: String): Bitmap? {
        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android 14; Mobile; rv:162.0) Gecko/162.0 Firefox/162.0")
            }
            try {
                if (conn.responseCode !in 200..299) return null
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                conn.inputStream.use { input ->
                    var total = 0
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_ICON_BYTES) return null
                        out.write(buf, 0, read)
                    }
                }
                val bytes = out.toByteArray()
                if (bytes.isEmpty()) null else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun sha256Short(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}

object RufoxExtensionIconCache {
    private val cache = object : LruCache<String, ImageBitmap>(96) {}
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun put(key: String, bitmap: Bitmap) {
        if (bitmap.isRecycled) return
        val safeBmp = if (bitmap.config == Bitmap.Config.HARDWARE) {
            runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        } else {
            bitmap
        }
        cache.put(key, safeBmp.asImageBitmap())
        _revision.update { it + 1 }
    }

    fun clearExtension(extensionId: String) {
        val prefix = "$extensionId:"
        val keys = cache.snapshot().keys.filter { it.startsWith(prefix) }
        if (keys.isNotEmpty()) {
            keys.forEach { cache.remove(it) }
            _revision.update { it + 1 }
        }
    }

    fun resolve(extensionId: String, tabId: String? = null): ImageBitmap? {
        if (!tabId.isNullOrBlank()) {
            cache.get("$extensionId:tab:$tabId")?.let { return it }
        }
        cache.get("$extensionId:action")?.let { return it }
        return cache.get("$extensionId:meta")
    }
}

@Composable
fun RufoxExtensionIcon(
    extensionId: String,
    tabId: String? = null,
    size: Dp = 20.dp,
    cornerRadius: Dp = 6.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val rev by RufoxExtensionIconCache.revision.collectAsState()
    val img = remember(extensionId, tabId, rev) {
        RufoxExtensionIconCache.resolve(extensionId, tabId)
    }
    if (img != null) {
        Image(
            bitmap = img,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
        )
    } else {
        Icon(
            imageVector = Icons.Rounded.Extension,
            contentDescription = null,
            tint = tint,
            modifier = modifier.size(size)
        )
    }
}

@Composable
fun RufoxFaviconIcon(
    url: String,
    fallbackText: String,
    fallbackColor: Color,
    size: Dp = 34.dp,
    cornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val host = remember(url) { RufoxUrlResolver.extractHost(url) }
    val isBlankOrInternal = remember(url, host) {
        url.isBlank() || url == "about:blank" || (host.isEmpty() && url.startsWith("about:"))
    }
    var bitmap by remember { mutableStateOf(RufoxFaviconLoader.getCached(url)) }
    var loadedHost by remember { mutableStateOf(if (bitmap != null) host else "") }

    LaunchedEffect(host) {
        if (host.isEmpty()) return@LaunchedEffect
        val cached = RufoxFaviconLoader.getCached(url)
        if (cached != null) {
            bitmap = cached
            loadedHost = host
            return@LaunchedEffect
        }
        if (loadedHost != host) {
            bitmap = null
        }
        val fetched = RufoxFaviconLoader.loadForUrl(context, url)
        if (fetched != null) {
            bitmap = fetched
            loadedHost = host
        }
    }

    val loaded = if (host.isNotEmpty() && loadedHost == host) bitmap else if (isBlankOrInternal) bitmap else null
    val safeFallback = remember(fallbackText, isBlankOrInternal) {
        val cleaned = fallbackText.trim()
        if (isBlankOrInternal || cleaned.equals("about:blank", ignoreCase = true) || cleaned.equals("ab", ignoreCase = true)) {
            ""
        } else {
            cleaned.take(2).uppercase()
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(if (loaded != null) Color.Transparent else fallbackColor),
        contentAlignment = Alignment.Center
    ) {
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (safeFallback.isNotEmpty()) {
            Text(
                text = safeFallback,
                fontSize = if (size <= 22.dp) 8.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Public,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size((size.value * 0.64f).dp)
            )
        }
    }
}

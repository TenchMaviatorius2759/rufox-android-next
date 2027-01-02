package org.rufox.next.core.gecko

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Browser
import android.util.LruCache
import org.rufox.next.core.model.ExternalAppRequest
import org.rufox.next.core.model.RufoxUrlResolver
import java.util.Locale

data class ResolvedExternalApp(
    val uri: String,
    val scheme: String,
    val appName: String,
    val packageName: String,
    val fallbackUrl: String?,
    val isHttpAppLink: Boolean,
    val hasInstalledApp: Boolean
)

object RufoxAppLinkResolver {
    private const val BROWSERS_CACHE_TTL_MS = 60_000L
    private const val RESOLVE_CACHE_TTL_MS = 20_000L
    private const val ANDROID_RESOLVER_PKG = "android"

    private data class CachedResolve(
        val atMs: Long,
        val result: ResolvedExternalApp?
    )

    private val lock = Any()
    private var cachedBrowserPackages: Set<String> = emptySet()
    private var cachedBrowsersAtMs: Long = 0L
    private val resolveCache = LruCache<String, CachedResolve>(64)
    private val iconCache = LruCache<String, Bitmap>(48)

    fun invalidateCaches() {
        synchronized(lock) {
            cachedBrowsersAtMs = 0L
            resolveCache.evictAll()
        }
    }

    fun resolveForUrl(
        context: Context,
        rawUri: String,
        includeHttpAppLinks: Boolean
    ): ResolvedExternalApp? {
        val trimmed = rawUri.trim()
        if (trimmed.isEmpty() || trimmed.length > 4096) return null
        val scheme = extractScheme(trimmed) ?: return null
        if (RufoxUrlResolver.isDeniedExternalScheme(scheme)) return null
        val isHttp = scheme == "http" || scheme == "https"
        if (isHttp && !includeHttpAppLinks) return null

        val cacheKey = "${if (includeHttpAppLinks) '1' else '0'}|$trimmed"
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            val cached = resolveCache.get(cacheKey)
            if (cached != null && now - cached.atMs <= RESOLVE_CACHE_TTL_MS) {
                return cached.result
            }
        }

        val resolved = computeResolve(context.applicationContext, trimmed, scheme, isHttp)
        synchronized(lock) {
            resolveCache.put(cacheKey, CachedResolve(now, resolved))
        }
        return resolved
    }

    fun buildRequestForUrl(
        context: Context,
        rawUri: String,
        sourceUrl: String = "",
        includeHttpAppLinks: Boolean = true,
        isUserGesture: Boolean = true,
        isManualPrompt: Boolean = false,
        tabId: String? = null
    ): ExternalAppRequest? {
        val info = resolveForUrl(context, rawUri, includeHttpAppLinks) ?: return null
        val cleanSource = sourceUrl.trim()
        val triggerHost = cleanSource.takeIf { it.isNotEmpty() }?.let { RufoxUrlResolver.extractHost(it) }.orEmpty()
        return ExternalAppRequest(
            uri = info.uri,
            scheme = info.scheme,
            sourceUrl = cleanSource,
            triggerHost = triggerHost,
            fallbackUrl = info.fallbackUrl,
            appName = info.appName,
            packageName = info.packageName,
            hasInstalledApp = info.hasInstalledApp,
            isHttpAppLink = info.isHttpAppLink,
            isUserGesture = isUserGesture,
            isManualPrompt = isManualPrompt,
            tabId = tabId
        )
    }

    fun loadAppIconBitmap(context: Context, packageName: String): Bitmap? {
        if (packageName.isBlank()) return null
        synchronized(iconCache) {
            iconCache.get(packageName)?.let { return it }
        }
        val bmp = runCatching {
            val drawable = context.applicationContext.packageManager.getApplicationIcon(packageName)
            val sizePx = 96
            if (drawable is BitmapDrawable) {
                val src = drawable.bitmap
                if (src != null && !src.isRecycled) {
                    val copy = src.copy(Bitmap.Config.ARGB_8888, false)
                    if (copy != null) return@runCatching copy
                }
            }
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            out
        }.getOrNull() ?: return null
        synchronized(iconCache) {
            iconCache.put(packageName, bmp)
        }
        return bmp
    }

    fun launchExternalApp(
        context: Context,
        uri: String,
        preferredPackage: String = ""
    ): Boolean {
        val appCtx = context.applicationContext
        val intent = buildSafeExternalIntent(appCtx, uri) ?: return false
        if (preferredPackage.isNotBlank() && preferredPackage != appCtx.packageName) {
            val targeted = Intent(intent).setPackage(preferredPackage)
            val launchedTargeted = runCatching {
                appCtx.startActivity(targeted)
                true
            }.getOrDefault(false)
            if (launchedTargeted) return true
        }
        return runCatching {
            appCtx.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun computeResolve(
        appCtx: Context,
        trimmed: String,
        scheme: String,
        isHttp: Boolean
    ): ResolvedExternalApp? {
        val intent = buildSafeExternalIntent(appCtx, trimmed) ?: return null
        val pm = appCtx.packageManager
        val browsers = getInstalledBrowserPackages(appCtx)
        val fallbackUrl = RufoxUrlResolver.extractIntentFallbackUrl(trimmed)

        val defaultMatch = resolveDefaultActivityCompat(pm, intent)
        val defaultPkg = defaultMatch?.activityInfo?.packageName
        val validDefault = defaultMatch?.takeIf { info ->
            val pkg = info.activityInfo?.packageName.orEmpty()
            pkg.isNotBlank() &&
                pkg != appCtx.packageName &&
                pkg != ANDROID_RESOLVER_PKG &&
                (!isHttp || pkg !in browsers)
        }

        val chosen: ResolveInfo? = validDefault ?: run {
            val candidates = queryIntentActivitiesCompat(
                pm,
                intent,
                PackageManager.MATCH_DEFAULT_ONLY or PackageManager.GET_RESOLVED_FILTER
            )
            candidates.firstOrNull { info ->
                val pkg = info.activityInfo?.packageName.orEmpty()
                if (pkg.isBlank() || pkg == appCtx.packageName || pkg == ANDROID_RESOLVER_PKG) return@firstOrNull false
                if (isHttp && pkg in browsers) return@firstOrNull false
                if (isHttp && info.filter != null && info.filter.countDataAuthorities() == 0 && info.filter.countDataPaths() == 0) {
                    return@firstOrNull false
                }
                true
            }
        }

        if (isHttp && chosen == null) {
            return null
        }

        val resolvedPkg = chosen?.activityInfo?.packageName
            ?: intent.`package`?.takeIf { it != appCtx.packageName }
            ?: defaultPkg?.takeIf { it != appCtx.packageName && it != ANDROID_RESOLVER_PKG && (!isHttp || it !in browsers) }
            ?: ""

        val resolvedLabel = chosen?.let { info ->
            runCatching {
                val ai = info.activityInfo?.applicationInfo
                if (ai != null) pm.getApplicationLabel(ai)?.toString()?.trim() else info.loadLabel(pm)?.toString()?.trim()
            }.getOrNull()
        }?.takeIf { it.isNotBlank() }
            ?: resolvedPkg.takeIf { it.isNotBlank() }?.let { pkg ->
                runCatching {
                    val ai = getApplicationInfoCompat(pm, pkg)
                    pm.getApplicationLabel(ai)?.toString()?.trim()
                }.getOrNull()
            }?.takeIf { it.isNotBlank() }
            ?: ""

        return ResolvedExternalApp(
            uri = trimmed,
            scheme = scheme,
            appName = resolvedLabel,
            packageName = resolvedPkg,
            fallbackUrl = fallbackUrl,
            isHttpAppLink = isHttp,
            hasInstalledApp = chosen != null
        )
    }

    private fun buildSafeExternalIntent(appCtx: Context, rawUri: String): Intent? {
        val trimmed = rawUri.trim()
        val scheme = extractScheme(trimmed) ?: return null
        if (RufoxUrlResolver.isDeniedExternalScheme(scheme)) return null
        return runCatching {
            val base = if (scheme == "intent") {
                val parsed = Intent.parseUri(trimmed, Intent.URI_INTENT_SCHEME)
                val innerScheme = parsed.data?.scheme?.lowercase(Locale.ROOT)
                if (innerScheme != null && RufoxUrlResolver.isDeniedExternalScheme(innerScheme)) {
                    return null
                }
                parsed.apply {
                    component = null
                    selector = null
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            }
            base.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            base.putExtra(Browser.EXTRA_APPLICATION_ID, appCtx.packageName)
            base
        }.getOrNull()
    }

    private fun extractScheme(trimmed: String): String? {
        val colon = trimmed.indexOf(':')
        if (colon <= 0 || colon > 32) return null
        val raw = trimmed.substring(0, colon)
        if (!raw[0].isLetter()) return null
        for (i in 1 until raw.length) {
            val ch = raw[i]
            if (!ch.isLetterOrDigit() && ch != '+' && ch != '-' && ch != '.') return null
        }
        return raw.lowercase(Locale.ROOT)
    }

    private fun getInstalledBrowserPackages(appCtx: Context): Set<String> {
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            if (cachedBrowsersAtMs > 0L && now - cachedBrowsersAtMs <= BROWSERS_CACHE_TTL_MS) {
                return cachedBrowserPackages
            }
        }
        val pm = appCtx.packageManager
        val result = HashSet<String>()
        result.add(appCtx.packageName)
        result.add(ANDROID_RESOLVER_PKG)
        val probeUrls = listOf("https://example.com", "http://example.com")
        for (probe in probeUrls) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(probe)).addCategory(Intent.CATEGORY_BROWSABLE)
            queryIntentActivitiesCompat(pm, intent, PackageManager.MATCH_ALL).forEach { info ->
                info.activityInfo?.packageName?.takeIf { it.isNotBlank() }?.let { result.add(it) }
            }
        }
        synchronized(lock) {
            cachedBrowserPackages = result
            cachedBrowsersAtMs = now
        }
        return result
    }

    @Suppress("DEPRECATION")
    private fun queryIntentActivitiesCompat(
        pm: PackageManager,
        intent: Intent,
        flags: Int
    ): List<ResolveInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
            } else {
                pm.queryIntentActivities(intent, flags)
            }
        }.getOrDefault(emptyList())
    }

    @Suppress("DEPRECATION")
    private fun resolveDefaultActivityCompat(
        pm: PackageManager,
        intent: Intent
    ): ResolveInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun getApplicationInfoCompat(
        pm: PackageManager,
        packageName: String
    ) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
    } else {
        pm.getApplicationInfo(packageName, 0)
    }
}

package org.rufox.next.core.gecko

import android.content.Context
import android.net.Uri
import org.mozilla.geckoview.WebRequestError
import org.rufox.next.core.model.MinistryCertConfig
import org.rufox.next.core.model.MinistryCertPolicy
import java.io.ByteArrayInputStream
import java.net.IDN
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Locale

object RufoxMinistryCertVerifier {
    private const val ASSET_ROOT = "certs/russian_trusted_root_ca.cer"
    private const val ASSET_SUB_2022 = "certs/russian_trusted_sub_ca_2022.cer"
    private const val ASSET_SUB_2024 = "certs/russian_trusted_sub_ca_2024.cer"

    @Volatile
    private var cachedBundle: PinnedCertBundle? = null

    private data class PinnedCertBundle(
        val rootDer: ByteArray,
        val root: X509Certificate,
        val sub2022: X509Certificate,
        val sub2024: X509Certificate
    )

    private fun loadBundle(context: Context): PinnedCertBundle? {
        cachedBundle?.let { return it }
        return synchronized(this) {
            cachedBundle?.let { return@synchronized it }
            runCatching {
                val assets = context.applicationContext.assets
                val cf = CertificateFactory.getInstance("X.509")
                val rootDer = assets.open(ASSET_ROOT).use { it.readBytes() }
                val sub2022Der = assets.open(ASSET_SUB_2022).use { it.readBytes() }
                val sub2024Der = assets.open(ASSET_SUB_2024).use { it.readBytes() }
                val root = cf.generateCertificate(ByteArrayInputStream(rootDer)) as X509Certificate
                val sub2022 = cf.generateCertificate(ByteArrayInputStream(sub2022Der)) as X509Certificate
                val sub2024 = cf.generateCertificate(ByteArrayInputStream(sub2024Der)) as X509Certificate
                PinnedCertBundle(rootDer, root, sub2022, sub2024).also { cachedBundle = it }
            }.getOrNull()
        }
    }

    fun loadRootCaDer(context: Context): ByteArray? {
        return loadBundle(context)?.rootDer?.copyOf()
    }

    fun verifyLeafForHost(
        context: Context,
        leafCert: X509Certificate?,
        host: String,
        config: MinistryCertConfig
    ): Boolean {
        if (leafCert == null || host.isBlank()) return false
        if (!MinistryCertPolicy.isEnabled(config)) return false
        if (MinistryCertPolicy.coveringRules(host, config).isEmpty()) return false
        val bundle = loadBundle(context) ?: return false

        if (leafCert.basicConstraints != -1) return false
        if (!runCatching { leafCert.checkValidity(); true }.getOrDefault(false)) return false
        if (!runCatching { bundle.root.checkValidity(); true }.getOrDefault(false)) return false
        if (!matchesHostname(leafCert, host)) return false

        val subCandidates = listOf(bundle.sub2024, bundle.sub2022)
        return subCandidates.any { sub ->
            runCatching {
                if (sub.basicConstraints < 0) return@runCatching false
                sub.checkValidity()
                sub.verify(bundle.root.publicKey)
                leafCert.verify(sub.publicKey)
                true
            }.getOrDefault(false)
        }
    }

    private fun matchesHostname(cert: X509Certificate, rawHost: String): Boolean {
        val asciiHost = runCatching {
            IDN.toASCII(rawHost.trim().trimEnd('.').lowercase(Locale.ROOT))
        }.getOrDefault(rawHost.trim().trimEnd('.').lowercase(Locale.ROOT))
        if (asciiHost.isEmpty()) return false

        val sans = runCatching { cert.subjectAlternativeNames }.getOrNull()
        if (sans != null && sans.isNotEmpty()) {
            for (entry in sans) {
                val type = entry.getOrNull(0) as? Int ?: continue
                if (type != 2) continue
                val pattern = (entry.getOrNull(1) as? String)?.trim()?.lowercase(Locale.ROOT) ?: continue
                if (dnsPatternMatches(pattern, asciiHost)) {
                    return true
                }
            }
            return false
        }
        return false
    }

    private fun dnsPatternMatches(pattern: String, host: String): Boolean {
        val cleanPattern = pattern.trimEnd('.')
        val cleanHost = host.trimEnd('.')
        if (cleanPattern.isEmpty() || cleanHost.isEmpty()) return false
        if (cleanPattern == cleanHost) return true
        if (!cleanPattern.startsWith("*.")) return false
        val suffix = cleanPattern.removePrefix("*.")
        if (suffix.indexOf('.') <= 0) return false
        if (!cleanHost.endsWith(".$suffix")) return false
        val prefix = cleanHost.removeSuffix(".$suffix")
        return prefix.isNotEmpty() && !prefix.contains('.')
    }

    fun buildErrorPageUri(
        failedUri: String,
        error: WebRequestError,
        autoMinistry: Boolean,
        isPrivate: Boolean,
        themeName: String
    ): String {
        val title = when (error.code) {
            WebRequestError.ERROR_SECURITY_BAD_CERT,
            WebRequestError.ERROR_BAD_HSTS_CERT -> "Сертификат сайта не прошёл проверку"
            WebRequestError.ERROR_SECURITY_SSL -> "Ошибка защищённого соединения"
            WebRequestError.ERROR_HTTPS_ONLY -> "Сайт не поддерживает HTTPS"
            WebRequestError.ERROR_UNKNOWN_HOST -> "Сервер не найден"
            WebRequestError.ERROR_NET_TIMEOUT -> "Время ожидания истекло"
            WebRequestError.ERROR_CONNECTION_REFUSED -> "Сервер отклонил подключение"
            WebRequestError.ERROR_OFFLINE -> "Нет подключения к интернету"
            WebRequestError.ERROR_NET_RESET,
            WebRequestError.ERROR_NET_INTERRUPT -> "Соединение прервано"
            WebRequestError.ERROR_REDIRECT_LOOP -> "Слишком много перенаправлений"
            else -> "Не удалось загрузить страницу"
        }
        val desc = when (error.code) {
            WebRequestError.ERROR_SECURITY_BAD_CERT ->
                "Сертификат безопасности этого сайта не доверен системой или недействителен."
            WebRequestError.ERROR_BAD_HSTS_CERT ->
                "Сайт требует строгую проверку HSTS, но его сертификат не доверен системой."
            WebRequestError.ERROR_HTTPS_ONLY ->
                "Включён режим «Только HTTPS», а этот сайт не отвечает по защищённому соединению."
            WebRequestError.ERROR_UNKNOWN_HOST ->
                "Проверьте адрес сайта, подключение к сети и настройки DNS."
            WebRequestError.ERROR_NET_TIMEOUT ->
                "Сайт слишком долго не отвечает. Попробуйте обновить страницу позже."
            WebRequestError.ERROR_OFFLINE ->
                "Проверьте Wi-Fi или мобильную передачу данных и повторите попытку."
            else ->
                "При загрузке страницы произошла сетевая ошибка (код ${error.code})."
        }
        val showSsl = error.code == WebRequestError.ERROR_SECURITY_BAD_CERT
        val httpsOnly = error.code == WebRequestError.ERROR_HTTPS_ONLY
        return Uri.parse("resource://android/assets/errorpages/error_page.html")
            .buildUpon()
            .appendQueryParameter("url", failedUri)
            .appendQueryParameter("title", title)
            .appendQueryParameter("desc", desc)
            .appendQueryParameter("theme", themeName)
            .appendQueryParameter("autoMinistry", if (autoMinistry) "1" else "0")
            .appendQueryParameter("private", if (isPrivate) "1" else "0")
            .appendQueryParameter("showSsl", if (showSsl) "1" else "0")
            .appendQueryParameter("httpsOnly", if (httpsOnly) "1" else "0")
            .build()
            .toString()
    }
}

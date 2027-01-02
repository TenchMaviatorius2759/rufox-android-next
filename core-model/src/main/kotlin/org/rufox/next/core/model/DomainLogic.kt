package org.rufox.next.core.model

import java.net.IDN
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object RufoxContainerSpec {
    const val MAX_CONTAINERS: Int = 30
    const val MAX_NAME_LENGTH: Int = 40
    private val contextIdRegex = Regex("^rufox-[a-z0-9-]{1,40}$")
    private val containerStoreRegex = Regex("^geckoview-context-rufox-[a-z0-9-]{1,40}$")

    val colors: List<Pair<String, Long>> = listOf(
        "blue" to 0xFF37ADFF,
        "turquoise" to 0xFF00C79A,
        "green" to 0xFF51CD00,
        "yellow" to 0xFFFFCB00,
        "orange" to 0xFFFF9F00,
        "red" to 0xFFFF613D,
        "pink" to 0xFFFF4BDA,
        "purple" to 0xFFAF51F5
    )

    val iconKeys: List<String> = listOf(
        "fingerprint",
        "briefcase",
        "dollar",
        "cart",
        "gift",
        "food",
        "tree",
        "pet",
        "circle"
    )

    val builtInIds: Set<String> = setOf(
        "rufox-personal",
        "rufox-work",
        "rufox-banking",
        "rufox-shopping",
        "rufox-container-personal",
        "rufox-container-work",
        "rufox-container-bank",
        "rufox-container-shop"
    )

    fun isValidContextId(id: String?): Boolean {
        return !id.isNullOrBlank() && contextIdRegex.matches(id)
    }

    fun isValidContainerStoreId(storeId: String?): Boolean {
        return !storeId.isNullOrBlank() && containerStoreRegex.matches(storeId)
    }

    fun isBuiltIn(id: String): Boolean {
        return id in builtInIds
    }

    fun cleanName(raw: String): String {
        return raw.filterNot { it.isISOControl() }.trim().take(MAX_NAME_LENGTH)
    }

    fun colorArgbForKey(key: String): Long {
        return colors.firstOrNull { it.first == key }?.second ?: colors.first().second
    }

    fun colorKeyForArgb(argb: Long): String {
        return colors.firstOrNull { it.second == argb }?.first ?: colors.first().first
    }

    fun normalizeIconKey(raw: String): String {
        return when (raw) {
            "user" -> "fingerprint"
            "bank" -> "dollar"
            in iconKeys -> raw
            else -> "fingerprint"
        }
    }
}

object RufoxDefaults {
    val searchEngines: List<SearchEngineConfig> = listOf(
        SearchEngineConfig(
            id = "ddg_noai",
            name = "DuckDuckGo (No AI)",
            shortLabel = "D",
            searchTemplate = "https://noai.duckduckgo.com/?q={query}",
            enabled = true,
            isBuiltIn = true
        ),
        SearchEngineConfig(
            id = "google_noai",
            name = "Google (No AI)",
            shortLabel = "G",
            searchTemplate = "https://www.google.com/search?udm=14&q={query}",
            enabled = true,
            isBuiltIn = true
        ),
        SearchEngineConfig(
            id = "yandex",
            name = "Яндекс",
            shortLabel = "Я",
            searchTemplate = "https://ya.ru/search/?text={query}",
            enabled = true,
            isBuiltIn = true
        ),
        SearchEngineConfig(
            id = "startpage",
            name = "Startpage",
            shortLabel = "S",
            searchTemplate = "https://www.startpage.com/sp/search?query={query}",
            enabled = true,
            isBuiltIn = true
        ),
        SearchEngineConfig(
            id = "perplexity",
            name = "Perplexity",
            shortLabel = "P",
            searchTemplate = "https://www.perplexity.ai/search?q={query}",
            enabled = true,
            isBuiltIn = true
        )
    )

    val containers: List<RufoxContainer> = listOf(
        RufoxContainer(
            id = "rufox-personal",
            name = "Личное",
            colorArgb = 0xFF37ADFF,
            iconKey = "fingerprint"
        ),
        RufoxContainer(
            id = "rufox-work",
            name = "Работа",
            colorArgb = 0xFFFF9F00,
            iconKey = "briefcase",
            autoDomains = listOf("disk.yandex.ru", "gitlab.com")
        ),
        RufoxContainer(
            id = "rufox-banking",
            name = "Банки",
            colorArgb = 0xFF51CD00,
            iconKey = "dollar",
            autoDomains = listOf("sberbank.ru", "gosuslugi.ru", "nalog.ru")
        ),
        RufoxContainer(
            id = "rufox-shopping",
            name = "Покупки",
            colorArgb = 0xFFFF4BDA,
            iconKey = "cart"
        )
    )

    val homeFolders: List<HomeFolder> = emptyList()

    val homeShortcuts: List<HomeShortcut> = emptyList()

    val groupPalette: List<Long> = listOf(
        0xFFC5B8FF,
        0xFF38C96B,
        0xFFF4A938,
        0xFF3FA9F5,
        0xFFE95D9E,
        0xFFF28B82
    )
}

object RufoxUrlResolver {
    private val hostPattern = Regex("^[a-zA-Z0-9а-яА-ЯёЁ.-]+\\.[a-zA-Zа-яА-ЯёЁ]{2,}(:\\d+)?(/.*)?$")
    private val allowedAboutPages = setOf("about:blank", "about:config", "about:support", "about:memory", "about:networking", "about:addons")
    private val validSchemeRegex = Regex("^([a-zA-Z][a-zA-Z0-9+.-]{1,31}):")
    private val deniedExternalSchemes = setOf(
        "about", "moz-extension", "blob", "data",
        "javascript", "vbscript", "file", "content", "resource", "chrome",
        "jar", "view-source", "ws", "wss", "ftp"
    )
    private val internalOrBlockedSchemes = deniedExternalSchemes + setOf("http", "https")
    private val intentFallbackRegex = Regex("(?:^|;)S\\.browser_fallback_url=([^;]+)")

    fun isDeniedExternalScheme(scheme: String?): Boolean {
        if (scheme.isNullOrBlank()) return true
        return scheme.trim().lowercase(Locale.ROOT) in deniedExternalSchemes
    }

    fun extractIntentFallbackUrl(uri: String): String? {
        val trimmed = uri.trim()
        if (!trimmed.startsWith("intent:", ignoreCase = true)) return null
        val fragment = trimmed.substringAfter("#Intent;", "")
        if (fragment.isEmpty()) return null
        val rawFallback = intentFallbackRegex.find(fragment)?.groupValues?.getOrNull(1) ?: return null
        val decoded = runCatching { URLDecoder.decode(rawFallback, StandardCharsets.UTF_8.name()) }.getOrNull()
        return decoded?.takeIf {
            isSafeNavigableUrl(it) && (it.startsWith("http://", true) || it.startsWith("https://", true))
        }
    }

    fun isSameRegistrableDomain(url1: String?, url2: String?): Boolean {
        val h1 = stripCommonAppLinkSubdomain(url1?.let { extractHost(it) })
        val h2 = stripCommonAppLinkSubdomain(url2?.let { extractHost(it) })
        return h1.isNotEmpty() && h1 == h2
    }

    private fun stripCommonAppLinkSubdomain(rawHost: String?): String {
        val h = rawHost?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when {
            h.startsWith("www.") -> h.removePrefix("www.")
            h.startsWith("m.") -> h.removePrefix("m.")
            h.startsWith("mobile.") -> h.removePrefix("mobile.")
            h.startsWith("maps.") -> h.removePrefix("maps.")
            else -> h
        }
    }

    fun classifyExternalAppRequest(
        uri: String,
        triggerUri: String?,
        isUserGesture: Boolean
    ): ExternalAppRequest? {
        val trimmed = uri.trim()
        if (trimmed.isEmpty()) return null
        val match = validSchemeRegex.find(trimmed) ?: return null
        val scheme = match.groupValues[1].lowercase(Locale.ROOT)
        if (scheme in internalOrBlockedSchemes) return null
        val fallbackUrl = extractIntentFallbackUrl(trimmed)
        val cleanSource = triggerUri?.trim().orEmpty()
        val triggerHost = cleanSource.takeIf { it.isNotEmpty() }?.let { extractHost(it) }.orEmpty()
        return ExternalAppRequest(
            uri = trimmed,
            scheme = scheme,
            sourceUrl = cleanSource,
            triggerHost = triggerHost,
            fallbackUrl = fallbackUrl,
            isHttpAppLink = false,
            isUserGesture = isUserGesture
        )
    }

    fun isSafeNavigableUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase(Locale.ROOT)
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return true
        return trimmed in allowedAboutPages
    }

    fun isSafeExtensionPageUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase(Locale.ROOT)
        return trimmed.startsWith("moz-extension://")
    }

    fun resolveInput(raw: String, engine: SearchEngineConfig): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "about:blank"
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower in allowedAboutPages || lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed
        }
        if (!trimmed.contains(' ') && !trimmed.contains(':') && hostPattern.matches(trimmed)) {
            return "https://$trimmed"
        }
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        return engine.searchTemplate.replace("{query}", encoded)
    }

    fun findAutoContainerId(url: String, containers: List<RufoxContainer>): String? {
        val host = extractHost(url)
        if (host.isEmpty()) return null
        return containers.firstOrNull { container ->
            container.autoDomains.any { rule ->
                val clean = MinistryCertPolicy.normalizeInput(rule)
                clean.isNotEmpty() && (host == clean || host.endsWith(".$clean"))
            }
        }?.id
    }

    private val twoPartPublicSuffixes: Set<String> = setOf(
        "co.uk", "org.uk", "ac.uk", "gov.uk", "com.au", "net.au", "org.au",
        "co.jp", "ne.jp", "or.jp", "com.br", "com.cn", "com.hk", "com.tw",
        "com.tr", "com.ua", "kiev.ua", "org.ru", "net.ru", "pp.ru", "spb.ru",
        "msk.ru", "gov.ru", "edu.ru", "com.ru", "co.in", "co.kr", "co.nz"
    )
    private val ipv4HostRegex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    fun baseDomain(rawHost: String): String {
        val host = rawHost.trim().lowercase(Locale.ROOT).removePrefix(".").trimEnd('.')
        if (host.isEmpty() || !host.contains('.') || host.contains(':') || ipv4HostRegex.matches(host)) {
            return host
        }
        val parts = host.split('.').filter { it.isNotEmpty() }
        if (parts.size <= 2) return host
        val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        return if (lastTwo in twoPartPublicSuffixes && parts.size >= 3) {
            "${parts[parts.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    fun extractHost(url: String): String {
        if (url.startsWith("about:")) return url
        return runCatching {
            URI(url).host?.lowercase(Locale.ROOT).orEmpty()
        }.getOrDefault("")
    }

    fun splitTwoToneHost(url: String): Pair<String, String> {
        val host = extractHost(url)
        if (host.isEmpty()) return "" to url
        val parts = host.split('.')
        if (parts.size <= 2) return "" to host
        val root = parts.takeLast(2).joinToString(".")
        val prefix = parts.dropLast(2).joinToString(".") + "."
        return prefix to root
    }
}

object RufoxTranslationLanguages {
    private val languageTagRegex = Regex("[a-z]{2,3}(?:[-_][a-z0-9]{1,8})*")

    val popularCodes: List<String> = listOf(
        "ru", "en", "uk", "be", "kk", "de", "fr", "es",
        "it", "pt", "zh", "ja", "ko", "tr", "pl", "ar",
        "nl", "cs", "sv", "vi", "th", "id", "hi", "he"
    )

    private val legacyNamesToCodes: Map<String, String> = mapOf(
        "русский" to "ru",
        "russian" to "ru",
        "english" to "en",
        "английский" to "en",
        "deutsch" to "de",
        "немецкий" to "de",
        "español" to "es",
        "испанский" to "es",
        "français" to "fr",
        "французский" to "fr",
        "italiano" to "it",
        "português" to "pt",
        "українська" to "uk",
        "беларуская" to "be",
        "қазақ" to "kk",
        "中文" to "zh",
        "日本語" to "ja",
        "한국어" to "ko",
        "türkçe" to "tr",
        "polski" to "pl"
    )

    fun normalizeCode(raw: String?): String? {
        val trimmed = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (trimmed.isEmpty()) return null
        legacyNamesToCodes[trimmed]?.let { return it }
        if (!languageTagRegex.matches(trimmed)) return null
        val code = trimmed.substringBefore('-').substringBefore('_')
        return code.takeUnless { it == "und" || it == "mul" }
    }

    fun effectiveTargetCode(preference: String?): String {
        return normalizeCode(preference)
            ?: normalizeCode(Locale.getDefault().language)
            ?: "ru"
    }

    fun displayName(code: String): String {
        val norm = normalizeCode(code) ?: return code
        val displayLocale = Locale.getDefault()
        val raw = Locale.forLanguageTag(norm).getDisplayLanguage(displayLocale).ifBlank { norm }
        return raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(displayLocale) else ch.toString()
        }
    }

    fun nativeName(code: String): String {
        val norm = normalizeCode(code) ?: return code
        val targetLocale = Locale.forLanguageTag(norm)
        val raw = targetLocale.getDisplayLanguage(targetLocale).ifBlank { norm }
        return raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(targetLocale) else ch.toString()
        }
    }

    fun hostOf(url: String?): String? {
        if (url.isNullOrBlank()) return null
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return null
        }
        val host = RufoxUrlResolver.extractHost(url).removePrefix("www.")
        return host.takeIf { it.isNotEmpty() && it.length <= 253 }
    }

    fun isNeverTranslateHost(url: String?, neverHosts: List<String>): Boolean {
        val host = hostOf(url) ?: return false
        return neverHosts.any { raw ->
            val clean = raw.trim().lowercase(Locale.ROOT).removePrefix("www.")
            clean.isNotEmpty() && (host == clean || host.endsWith(".$clean"))
        }
    }

    fun isNeverTranslateLanguage(code: String?, neverLanguages: List<String>): Boolean {
        val norm = normalizeCode(code) ?: return false
        return neverLanguages.any { normalizeCode(it) == norm }
    }

    fun allAvailableCodes(engineSupported: List<String> = emptyList()): List<String> {
        val fromEngine = engineSupported.mapNotNull(::normalizeCode).distinct()
        if (fromEngine.isNotEmpty()) {
            val priority = popularCodes.filter { it in fromEngine }
            val rest = fromEngine.filterNot { it in priority }.sortedBy { displayName(it).lowercase(Locale.getDefault()) }
            return priority + rest
        }
        val extra = Locale.getISOLanguages()
            .mapNotNull(::normalizeCode)
            .distinct()
            .filterNot { it in popularCodes }
            .sortedBy { displayName(it).lowercase(Locale.getDefault()) }
        return popularCodes + extra
    }
}

object RufoxTabGroupName {
    private val knownBrands: Map<String, String> = mapOf(
        "youtube" to "YouTube",
        "github" to "GitHub",
        "gitlab" to "GitLab",
        "sberbank" to "СберБанк",
        "gosuslugi" to "Госуслуги",
        "nalog" to "ФНС",
        "yandex" to "Яндекс",
        "ya" to "Яндекс",
        "google" to "Google",
        "duckduckgo" to "DuckDuckGo",
        "4pda" to "4PDA",
        "habr" to "Habr",
        "wikipedia" to "Wikipedia",
        "telegram" to "Telegram",
        "vk" to "VK",
        "ozon" to "Ozon",
        "wildberries" to "Wildberries",
        "reddit" to "Reddit",
        "claude" to "Claude",
        "cursor" to "Cursor"
    )

    private val stripSubdomains: Set<String> = setOf("www", "m", "mobile", "online", "app", "lk", "mail", "disk")

    fun suggestFromUrls(urls: List<String>, existingNames: Set<String>): String {
        for (url in urls) {
            if (!url.startsWith("http://") && !url.startsWith("https://")) continue
            val host = RufoxUrlResolver.extractHost(url)
            if (host.isNotEmpty()) {
                val labels = host.split('.').filter { it.isNotEmpty() }
                val core = when {
                    labels.size >= 3 && labels[0] in stripSubdomains -> labels[1]
                    labels.size >= 2 -> labels[labels.size - 2]
                    else -> labels.firstOrNull().orEmpty()
                }
                if (core.isNotEmpty()) {
                    val brand = knownBrands[core] ?: core.replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
                    }
                    return brand
                }
            }
        }
        var index = 1
        while ("Группа $index" in existingNames) {
            index++
        }
        return "Группа $index"
    }
}

object MinistryCertPolicy {
    const val GECKO_PERMITTED_PREF: String = "security.rurefox.ministry_ca.permitted"
    const val MAX_CUSTOM_DOMAINS: Int = 100
    const val ROOT_CA_NAME: String = "Russian Trusted Root CA (RSA, 2022)"
    const val ROOT_CA_EXPIRY: String = "27.02.2032, 21:04:15 UTC"
    const val ROOT_CA_SHA256: String = "d2:6d:2d:02:31:b7:d1:c9:4e:f3:1b:60:09:44:2e:8a"
    const val SUB_CA_2024_NAME: String = "Russian Trusted Sub CA (RSA, 2024)"
    const val SUB_CA_2024_EXPIRY: String = "19.07.2029, 12:50:41 UTC"
    const val SUB_CA_2022_NAME: String = "Russian Trusted Sub CA (RSA, 2022)"
    const val SUB_CA_2022_EXPIRY: String = "06.03.2027, 11:25:19 UTC"

    private val ipv4Regex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
    private val labelRegex = Regex("^[a-z0-9а-яё]([a-z0-9а-яё-]{0,61}[a-z0-9а-яё])?$")
    private val publicSuffixes = setOf("ru", "рф", "su", "com", "org", "net", "io", "dev", "gov", "edu", "by", "kz")

    sealed interface DomainValidation {
        data class Valid(val normalized: String) : DomainValidation
        data class Invalid(val reason: String) : DomainValidation
    }

    fun normalizeInput(raw: String): String {
        return raw.trim()
            .lowercase(Locale.ROOT)
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .trimEnd('.')
    }

    fun coveringRules(domain: String, config: MinistryCertConfig): List<String> {
        val d = normalizeInput(domain)
        val hits = mutableListOf<String>()
        if (config.zoneRuEnabled && d.endsWith(".ru") && d.length > 3) hits.add("Зона .ru")
        if (config.zoneRfEnabled && d.endsWith(".рф") && d.length > 3) hits.add("Зона .рф")
        if (config.zoneSuEnabled && d.endsWith(".su") && d.length > 3) hits.add("Зона .su")
        config.customDomains.forEach { other ->
            val o = normalizeInput(other)
            if (o != d && d.endsWith(".$o")) {
                hits.add("Домен $other")
            }
        }
        return hits
    }

    fun validateNewDomain(raw: String, config: MinistryCertConfig): DomainValidation {
        if (config.customDomains.size >= MAX_CUSTOM_DOMAINS) {
            return DomainValidation.Invalid("Достигнут лимит $MAX_CUSTOM_DOMAINS доменов")
        }
        val host = normalizeInput(raw)
        if (host.isEmpty()) {
            return DomainValidation.Invalid("Введите домен, например tochka.com")
        }
        if (host.length > 253) {
            return DomainValidation.Invalid("Слишком длинное имя домена")
        }
        if (ipv4Regex.matches(host) || host.contains(':')) {
            return DomainValidation.Invalid("IP-адреса не поддерживаются")
        }
        if (host.contains('*') || !host.contains('.')) {
            return DomainValidation.Invalid("Укажите домен без масок, например bank.com")
        }
        val labels = host.split('.')
        if (labels.any { !labelRegex.matches(it) }) {
            return DomainValidation.Invalid("Недопустимые символы в имени домена")
        }
        if (labels.size == 1 || (labels.size == 2 && labels[0].isEmpty()) || host in publicSuffixes) {
            return DomainValidation.Invalid("Нельзя добавлять целую доменную зону")
        }
        if (config.customDomains.any { normalizeInput(it) == host }) {
            return DomainValidation.Invalid("Этот домен уже добавлен")
        }
        val covers = coveringRules(host, config)
        if (covers.isNotEmpty()) {
            return DomainValidation.Invalid("Уже покрыто правилом: ${covers.joinToString(", ")}")
        }
        return DomainValidation.Valid(host)
    }

    fun isEnabled(config: MinistryCertConfig): Boolean {
        return config.zoneRuEnabled || config.zoneRfEnabled || config.zoneSuEnabled || config.customDomains.isNotEmpty()
    }

    fun toPermittedPrefCsv(config: MinistryCertConfig): String {
        val entries = LinkedHashSet<String>()
        if (config.zoneRuEnabled) entries.add("ru")
        if (config.zoneRfEnabled) entries.add("xn--p1ai")
        if (config.zoneSuEnabled) entries.add("su")
        for (raw in config.customDomains) {
            val host = normalizeInput(raw)
            if (host.isEmpty() || host.contains('*') || host.contains(':') || ipv4Regex.matches(host)) continue
            val ascii = runCatching { IDN.toASCII(host).lowercase(Locale.ROOT) }.getOrDefault(host)
            if (ascii.isNotEmpty() && ascii.length <= 253) {
                entries.add(ascii)
            }
            if (entries.size >= 128) break
        }
        return entries.joinToString(",")
    }

    fun summary(config: MinistryCertConfig): String {
        val zones = buildList<String> {
            if (config.zoneRuEnabled) add(".ru")
            if (config.zoneRfEnabled) add(".рф")
            if (config.zoneSuEnabled) add(".su")
        }
        val independent = config.customDomains.count { coveringRules(it, config).isEmpty() }
        if (zones.isEmpty() && config.customDomains.isEmpty()) {
            return "Доверие отключено"
        }
        if (zones.isEmpty()) {
            return "Только отдельные домены (${config.customDomains.size})"
        }
        val suffix = if (independent > 0) " + $independent домен" else ""
        return "Зоны ${zones.joinToString(", ")}$suffix"
    }
}

object TabPartitionLogic {
    fun countableNormalTabs(tabs: List<RufoxTab>): List<RufoxTab> {
        return tabs.filter { !it.isPrivate && it.contextId == null }
    }

    fun tabsInPartition(tabs: List<RufoxTab>, isPrivate: Boolean, contextId: String?): List<RufoxTab> {
        return tabs.filter { it.isPrivate == isPrivate && it.contextId == contextId }
    }

    fun orderedSwipeTabs(tabs: List<RufoxTab>, groups: List<RufoxTabGroup>, activeTab: RufoxTab): List<RufoxTab> {
        val partition = tabsInPartition(tabs, activeTab.isPrivate, activeTab.contextId)
        val knownGroupIds = groups
            .filter { it.isPrivate == activeTab.isPrivate && it.contextId == activeTab.contextId }
            .map { it.id }
            .toSet()
        val emittedGroups = HashSet<String>()
        val result = ArrayList<RufoxTab>(partition.size)
        partition.filter { it.isPinned }.forEach { result.add(it) }
        partition.filterNot { it.isPinned }.forEach { tab ->
            val gid = tab.groupId
            if (gid != null && gid in knownGroupIds) {
                if (emittedGroups.add(gid)) {
                    partition.forEach { member ->
                        if (!member.isPinned && member.groupId == gid) {
                            result.add(member)
                        }
                    }
                }
            } else {
                result.add(tab)
            }
        }
        return result
    }

    fun pruneEmptyGroups(tabs: List<RufoxTab>, groups: List<RufoxTabGroup>): List<RufoxTabGroup> {
        val usedIds = tabs.mapNotNull { it.groupId }.toSet()
        return groups.filter { it.id in usedIds }
    }

    fun groupForTab(tab: RufoxTab?, groups: List<RufoxTabGroup>): RufoxTabGroup? {
        val gid = tab?.groupId ?: return null
        return groups.firstOrNull { it.id == gid }
    }

    fun containerDetails(tabs: List<RufoxTab>): Map<String, ContainerTabDetails> {
        return tabs
            .filter { !it.isPrivate && !it.contextId.isNullOrBlank() }
            .groupBy { it.contextId.orEmpty() }
            .mapValues { (_, list) ->
                val sites = list
                    .mapNotNull { tab ->
                        val h = RufoxUrlResolver.extractHost(tab.url)
                        h.takeIf { it.isNotBlank() && !it.startsWith("about:") }
                    }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                    .map { ContainerSiteSummary(host = it.key, tabCount = it.value) }
                ContainerTabDetails(tabCount = list.size, sites = sites)
            }
    }
}

object TabReorderLogic {
    fun resolveSmartInsertAfter(
        fromIndex: Int,
        targetIndex: Int,
        pointerAfterCenter: Boolean
    ): Boolean {
        if (fromIndex < 0 || targetIndex < 0 || fromIndex == targetIndex) {
            return pointerAfterCenter
        }
        return when {
            fromIndex + 1 == targetIndex && !pointerAfterCenter -> true
            fromIndex - 1 == targetIndex && pointerAfterCenter -> false
            else -> pointerAfterCenter
        }
    }

    fun reorderTabs(
        tabs: List<RufoxTab>,
        draggedTabId: String,
        targetTabId: String,
        insertAfter: Boolean
    ): List<RufoxTab> {
        if (draggedTabId == targetTabId) return tabs
        val list = tabs.toMutableList()
        val fromIdx = list.indexOfFirst { it.id == draggedTabId }
        val toIdxRaw = list.indexOfFirst { it.id == targetTabId }
        if (fromIdx !in list.indices || toIdxRaw !in list.indices) return tabs
        val draggedTab = list[fromIdx]
        val targetTab = list[toIdxRaw]
        val samePartition = draggedTab.isPrivate == targetTab.isPrivate && draggedTab.contextId == targetTab.contextId
        if (!samePartition) return tabs
        val moved = list.removeAt(fromIdx).copy(groupId = targetTab.groupId)
        val newTargetIdx = list.indexOfFirst { it.id == targetTabId }
        val insertIdx = (if (insertAfter) newTargetIdx + 1 else newTargetIdx).coerceIn(0, list.size)
        list.add(insertIdx, moved)
        return list
    }

    fun reorderGroups(
        groups: List<RufoxTabGroup>,
        draggedGroupId: String,
        targetGroupId: String,
        insertAfter: Boolean
    ): List<RufoxTabGroup> {
        if (draggedGroupId == targetGroupId) return groups
        val list = groups.toMutableList()
        val fromIdx = list.indexOfFirst { it.id == draggedGroupId }
        val toIdxRaw = list.indexOfFirst { it.id == targetGroupId }
        if (fromIdx !in list.indices || toIdxRaw !in list.indices) return groups
        val dragged = list[fromIdx]
        val target = list[toIdxRaw]
        if (dragged.isPrivate != target.isPrivate || dragged.contextId != target.contextId) return groups
        val moved = list.removeAt(fromIdx)
        val newTargetIdx = list.indexOfFirst { it.id == targetGroupId }
        val insertIdx = (if (insertAfter) newTargetIdx + 1 else newTargetIdx).coerceIn(0, list.size)
        list.add(insertIdx, moved)
        return list
    }

    fun mergeGroups(
        tabs: List<RufoxTab>,
        groups: List<RufoxTabGroup>,
        sourceGroupId: String,
        targetGroupId: String
    ): Pair<List<RufoxTab>, List<RufoxTabGroup>>? {
        if (sourceGroupId == targetGroupId) return null
        val sourceGroup = groups.firstOrNull { it.id == sourceGroupId } ?: return null
        val targetGroup = groups.firstOrNull { it.id == targetGroupId } ?: return null
        if (sourceGroup.isPrivate != targetGroup.isPrivate || sourceGroup.contextId != targetGroup.contextId) {
            return null
        }
        val movedTabs = tabs
            .filter {
                it.groupId == sourceGroupId &&
                    it.isPrivate == sourceGroup.isPrivate &&
                    it.contextId == sourceGroup.contextId
            }
            .map { it.copy(groupId = targetGroupId) }
        if (movedTabs.isEmpty()) return null
        val movedIds = movedTabs.map { it.id }.toSet()
        val withoutSource = tabs.filterNot { it.id in movedIds }
        val lastTargetIdx = withoutSource.indexOfLast { it.groupId == targetGroupId }
        val nextTabs = ArrayList<RufoxTab>(withoutSource.size + movedTabs.size)
        nextTabs.addAll(withoutSource)
        val insertAt = if (lastTargetIdx >= 0) lastTargetIdx + 1 else nextTabs.size
        nextTabs.addAll(insertAt, movedTabs)
        val nextGroups = TabPartitionLogic.pruneEmptyGroups(
            nextTabs,
            groups.filterNot { it.id == sourceGroupId }
        )
        return nextTabs to nextGroups
    }

    fun moveGridItem(
        tabs: List<RufoxTab>,
        groups: List<RufoxTabGroup>,
        draggedId: String,
        draggedIsGroup: Boolean,
        targetId: String,
        targetIsGroup: Boolean,
        insertAfter: Boolean
    ): Pair<List<RufoxTab>, List<RufoxTabGroup>> {
        if (draggedIsGroup == targetIsGroup && draggedId == targetId) {
            return tabs to groups
        }
        val draggedTabs = if (draggedIsGroup) {
            tabs.filter { it.groupId == draggedId }
        } else {
            tabs.filter { it.id == draggedId }
        }
        if (draggedTabs.isEmpty()) return tabs to groups
        val firstDragged = draggedTabs.first()

        val targetMatches: (RufoxTab) -> Boolean = if (targetIsGroup) {
            { it.groupId == targetId }
        } else {
            { it.id == targetId }
        }
        val firstTarget = tabs.firstOrNull(targetMatches) ?: return tabs to groups
        if (firstDragged.isPrivate != firstTarget.isPrivate || firstDragged.contextId != firstTarget.contextId) {
            return tabs to groups
        }

        val draggedIds = draggedTabs.map { it.id }.toSet()
        val movingTabs = if (!draggedIsGroup) {
            val targetGroupId = if (targetIsGroup) null else firstTarget.groupId
            draggedTabs.map { it.copy(groupId = targetGroupId) }
        } else {
            draggedTabs
        }
        val remaining = tabs.filterNot { it.id in draggedIds }
        val firstTargetIdx = remaining.indexOfFirst(targetMatches)
        val lastTargetIdx = remaining.indexOfLast(targetMatches)
        if (firstTargetIdx < 0 || lastTargetIdx < 0) return tabs to groups

        val insertAt = (if (insertAfter) lastTargetIdx + 1 else firstTargetIdx).coerceIn(0, remaining.size)
        val nextTabs = ArrayList<RufoxTab>(remaining.size + movingTabs.size)
        nextTabs.addAll(remaining)
        nextTabs.addAll(insertAt, movingTabs)

        val appearanceOrder = LinkedHashMap<String, Int>()
        nextTabs.forEach { tab ->
            val gid = tab.groupId
            if (gid != null && gid !in appearanceOrder) {
                appearanceOrder[gid] = appearanceOrder.size
            }
        }
        val prunedGroups = TabPartitionLogic.pruneEmptyGroups(nextTabs, groups)
        val nextGroups = prunedGroups.sortedBy { appearanceOrder[it.id] ?: Int.MAX_VALUE }
        return nextTabs to nextGroups
    }
}

object TabHistoryNavigationLogic {
    fun canonicalDocumentUrl(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        val withoutHash = trimmed.substringBefore('#')
        return if (withoutHash.endsWith("?")) withoutHash.dropLast(1) else withoutHash
    }

    fun isMeaningfulHistoryUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        return lower.isNotEmpty() && lower != "about:blank"
    }

    fun resolveBackTargetIndex(entries: List<TabHistoryEntry>, currentUrl: String): Int? {
        if (entries.isEmpty()) return null
        val currentPos = entries.indexOfFirst { it.isCurrent }.takeIf { it >= 0 } ?: return null
        val activeCanon = canonicalDocumentUrl(
            entries[currentPos].url.ifBlank { currentUrl }
        )
        for (pos in currentPos - 1 downTo 0) {
            val candidate = entries[pos]
            if (!isMeaningfulHistoryUrl(candidate.url)) continue
            if (canonicalDocumentUrl(candidate.url) != activeCanon) {
                return candidate.index
            }
        }
        return null
    }

    fun resolveForwardTargetIndex(entries: List<TabHistoryEntry>, currentUrl: String): Int? {
        if (entries.isEmpty()) return null
        val currentPos = entries.indexOfFirst { it.isCurrent }.takeIf { it >= 0 } ?: return null
        val activeCanon = canonicalDocumentUrl(
            entries[currentPos].url.ifBlank { currentUrl }
        )
        for (pos in currentPos + 1 until entries.size) {
            val candidate = entries[pos]
            if (!isMeaningfulHistoryUrl(candidate.url)) continue
            if (canonicalDocumentUrl(candidate.url) != activeCanon) {
                return candidate.index
            }
        }
        return null
    }

    fun filteredMenuEntries(
        entries: List<TabHistoryEntry>,
        currentUrl: String,
        forward: Boolean
    ): List<TabHistoryEntry> {
        if (entries.isEmpty()) return emptyList()
        val currentPos = entries.indexOfFirst { it.isCurrent }.takeIf { it >= 0 } ?: return emptyList()
        val activeCanon = canonicalDocumentUrl(entries[currentPos].url.ifBlank { currentUrl })
        val rawSlice = if (forward) {
            entries.subList(currentPos + 1, entries.size)
        } else {
            entries.subList(0, currentPos).asReversed()
        }
        val result = ArrayList<TabHistoryEntry>(rawSlice.size)
        var lastCanon = activeCanon
        for (entry in rawSlice) {
            if (!isMeaningfulHistoryUrl(entry.url)) continue
            val canon = canonicalDocumentUrl(entry.url)
            if (canon == activeCanon || canon == lastCanon) continue
            result.add(entry)
            lastCanon = canon
        }
        return result
    }
}

object HomeFolderLogic {
    fun suggestFolderName(existingFolders: List<HomeFolder>): String {
        val used = existingFolders.map { it.name.trim().lowercase(Locale.ROOT) }.toSet()
        var candidate = "Папка"
        var num = 2
        while (candidate.lowercase(Locale.ROOT) in used) {
            candidate = "Папка $num"
            num += 1
        }
        return candidate
    }

    fun pruneDissolvedFolder(
        folders: List<HomeFolder>,
        shortcuts: List<HomeShortcut>,
        sourceFolderId: String?
    ): List<HomeFolder> {
        if (sourceFolderId == null) return folders
        val remainingCount = shortcuts.count { it.folderId == sourceFolderId }
        return if (remainingCount == 0) {
            folders.filterNot { it.id == sourceFolderId }
        } else {
            folders
        }
    }

    fun createFolderFromShortcuts(
        folders: List<HomeFolder>,
        shortcuts: List<HomeShortcut>,
        draggedId: String,
        targetId: String,
        chosenName: String,
        newFolderId: String
    ): Pair<List<HomeFolder>, List<HomeShortcut>> {
        if (draggedId == targetId) return folders to shortcuts
        val dragged = shortcuts.firstOrNull { it.id == draggedId } ?: return folders to shortcuts
        val target = shortcuts.firstOrNull { it.id == targetId && it.folderId == null } ?: return folders to shortcuts
        val sourceFolderId = dragged.folderId
        val cleanName = chosenName.trim().ifEmpty { suggestFolderName(folders) }
        val nextShortcuts = shortcuts.map { sc ->
            if (sc.id == target.id || sc.id == dragged.id) {
                sc.copy(folderId = newFolderId)
            } else {
                sc
            }
        }
        val pruned = pruneDissolvedFolder(folders, nextShortcuts, sourceFolderId)
        val nextFolders = pruned + HomeFolder(id = newFolderId, name = cleanName)
        return nextFolders to nextShortcuts
    }

    fun moveShortcut(
        folders: List<HomeFolder>,
        shortcuts: List<HomeShortcut>,
        shortcutId: String,
        targetFolderId: String?,
        reorderTargetId: String? = null,
        insertAfter: Boolean = false
    ): Pair<List<HomeFolder>, List<HomeShortcut>> {
        val dragged = shortcuts.firstOrNull { it.id == shortcutId } ?: return folders to shortcuts
        val sourceFolderId = dragged.folderId
        var nextShortcuts = shortcuts.map { sc ->
            if (sc.id == shortcutId) sc.copy(folderId = targetFolderId) else sc
        }
        if (reorderTargetId != null && reorderTargetId != shortcutId) {
            nextShortcuts = reorderShortcut(nextShortcuts, shortcutId, reorderTargetId, insertAfter)
        }
        val nextFolders = pruneDissolvedFolder(folders, nextShortcuts, sourceFolderId)
        return nextFolders to nextShortcuts
    }

    fun reorderShortcut(
        shortcuts: List<HomeShortcut>,
        draggedId: String,
        targetId: String,
        insertAfter: Boolean
    ): List<HomeShortcut> {
        if (draggedId == targetId) return shortcuts
        val list = shortcuts.toMutableList()
        val fromIdx = list.indexOfFirst { it.id == draggedId }
        val toIdx = list.indexOfFirst { it.id == targetId }
        if (fromIdx !in list.indices || toIdx !in list.indices) return shortcuts
        val targetFolderId = list[toIdx].folderId
        val item = list.removeAt(fromIdx).copy(folderId = targetFolderId)
        val newTargetIdx = list.indexOfFirst { it.id == targetId }
        if (newTargetIdx !in list.indices) return shortcuts
        val insertIdx = (if (insertAfter) newTargetIdx + 1 else newTargetIdx).coerceIn(0, list.size)
        list.add(insertIdx, item)
        return list
    }

    fun siteKey(id: String): String = "site_$id"

    fun folderKey(id: String): String = "folder_$id"

    fun orderedRootKeys(
        folders: List<HomeFolder>,
        shortcuts: List<HomeShortcut>,
        savedOrder: List<String>
    ): List<String> {
        val validKeys = LinkedHashSet<String>()
        shortcuts.forEach { if (it.folderId == null) validKeys.add(siteKey(it.id)) }
        folders.forEach { validKeys.add(folderKey(it.id)) }
        val result = ArrayList<String>(validKeys.size)
        val seen = HashSet<String>(validKeys.size)
        savedOrder.forEach { key ->
            if (key in validKeys && seen.add(key)) {
                result.add(key)
            }
        }
        validKeys.forEach { key ->
            if (seen.add(key)) {
                result.add(key)
            }
        }
        return result
    }

    fun reorderRootTile(
        folders: List<HomeFolder>,
        shortcuts: List<HomeShortcut>,
        savedOrder: List<String>,
        draggedKey: String,
        targetKey: String,
        insertAfter: Boolean
    ): List<String> {
        if (draggedKey == targetKey) return orderedRootKeys(folders, shortcuts, savedOrder)
        val list = orderedRootKeys(folders, shortcuts, savedOrder).toMutableList()
        val fromIdx = list.indexOf(draggedKey)
        val toIdx = list.indexOf(targetKey)
        if (fromIdx !in list.indices || toIdx !in list.indices) return list
        val moved = list.removeAt(fromIdx)
        val newTargetIdx = list.indexOf(targetKey)
        if (newTargetIdx !in list.indices) return list
        val insertIdx = (if (insertAfter) newTargetIdx + 1 else newTargetIdx).coerceIn(0, list.size)
        list.add(insertIdx, moved)
        return list
    }
}

object RufoxGeckoPrefsCatalog {
    val telemetryKeys: List<String> = listOf(
        "datareporting.healthreport.uploadEnabled",
        "toolkit.telemetry.enabled",
        "toolkit.telemetry.unified",
        "app.shield.optoutstudies.enabled"
    )

    val specs: List<GeckoPrefSpec> = listOf(
        GeckoPrefSpec(
            key = "privacy.fingerprintingProtection",
            section = "Приватность",
            title = "Защита от цифрового отпечатка",
            summary = "Скрывает параметры устройства, шрифты и часовой пояс без сброса тёмной темы сайтов",
            kind = GeckoPrefKind.BOOL,
            defaultBool = false
        ),
        GeckoPrefSpec(
            key = "network.http.referer.XOriginPolicy",
            section = "Приватность",
            title = "Политика Referer между сайтами",
            summary = "Ограничивает передачу исходного адреса при переходах",
            kind = GeckoPrefKind.INT_CHOICE,
            defaultInt = 0,
            choices = listOf(
                GeckoPrefChoice(0, "Всегда отправлять"),
                GeckoPrefChoice(1, "Только базовый домен"),
                GeckoPrefChoice(2, "Только свой домен")
            )
        ),
        GeckoPrefSpec(
            key = "network.http.referer.XOriginTrimmingPolicy",
            section = "Приватность",
            title = "Обрезка заголовка Referer",
            summary = "Срезает путь и параметры в межсайтовых переходах",
            kind = GeckoPrefKind.INT_CHOICE,
            defaultInt = 2,
            choices = listOf(
                GeckoPrefChoice(0, "Полный URL"),
                GeckoPrefChoice(1, "Схема, хост и порт"),
                GeckoPrefChoice(2, "Только схема и хост")
            )
        ),
        GeckoPrefSpec(
            key = "media.peerconnection.ice.default_address_only",
            section = "Приватность",
            title = "WebRTC: скрывать локальный IP",
            summary = "Запрещает утечку локальных адресов через ICE",
            kind = GeckoPrefKind.BOOL,
            defaultBool = true
        ),
        GeckoPrefSpec(
            key = "media.peerconnection.enabled",
            section = "Приватность",
            title = "WebRTC (аудио/видео звонки)",
            summary = "Отключение полностью блокирует WebRTC-соединения",
            kind = GeckoPrefKind.BOOL,
            defaultBool = true
        ),
        GeckoPrefSpec(
            key = "beacon.enabled",
            section = "Приватность",
            title = "Navigator.sendBeacon",
            summary = "Фоновая отправка аналитики при закрытии вкладки",
            kind = GeckoPrefKind.BOOL,
            defaultBool = false
        ),
        GeckoPrefSpec(
            key = "dom.event.clipboardevents.enabled",
            section = "Приватность",
            title = "События буфера обмена на сайтах",
            summary = "Позволяет страницам перехватывать копирование и вставку",
            kind = GeckoPrefKind.BOOL,
            defaultBool = true
        ),
        GeckoPrefSpec(
            key = "network.IDN_show_punycode",
            section = "Безопасность",
            title = "Показывать Punycode в адресах",
            summary = "Защита от подмены доменов похожими символами",
            kind = GeckoPrefKind.BOOL,
            defaultBool = false
        ),
        GeckoPrefSpec(
            key = "security.tls.version.min",
            section = "Безопасность",
            title = "Минимальная версия TLS",
            summary = "Минимальный протокол шифрования соединений",
            kind = GeckoPrefKind.INT_CHOICE,
            defaultInt = 3,
            choices = listOf(
                GeckoPrefChoice(3, "TLS 1.2"),
                GeckoPrefChoice(4, "Только TLS 1.3")
            )
        ),
        GeckoPrefSpec(
            key = "dom.security.https_first",
            section = "Безопасность",
            title = "Приоритет HTTPS (HTTPS-First)",
            summary = "Пробует HTTPS первым перед переходом на HTTP",
            kind = GeckoPrefKind.BOOL,
            defaultBool = true
        ),
        GeckoPrefSpec(
            key = "webgl.disabled",
            section = "Безопасность",
            title = "Отключить WebGL",
            summary = "Снижает поверхность атак и отпечаток видеочипа",
            kind = GeckoPrefKind.BOOL,
            defaultBool = false
        ),
        GeckoPrefSpec(
            key = "javascript.options.wasm",
            section = "Безопасность",
            title = "WebAssembly (WASM)",
            summary = "Выполнение скомпилированного кода на страницах",
            kind = GeckoPrefKind.BOOL,
            defaultBool = true
        ),
        GeckoPrefSpec(
            key = "network.prefetch-next",
            section = "Сеть",
            title = "Предзагрузка ссылок",
            summary = "Заранее загружает страницы, помеченные сайтом",
            kind = GeckoPrefKind.BOOL,
            defaultBool = false
        ),
        GeckoPrefSpec(
            key = "network.dns.disablePrefetch",
            section = "Сеть",
            title = "Отключить DNS-предзагрузку",
            summary = "Не запрашивает IP для ссылок до нажатия",
            kind = GeckoPrefKind.BOOL,
            defaultBool = true
        ),
        GeckoPrefSpec(
            key = "network.http.http3.enable",
            section = "Сеть",
            title = "HTTP/3 (QUIC)",
            summary = "Ускоряет загрузку на нестабильных мобильных сетях",
            kind = GeckoPrefKind.BOOL,
            defaultBool = true
        ),
        GeckoPrefSpec(
            key = "browser.cache.disk.enable",
            section = "Сеть",
            title = "Дисковый кэш",
            summary = "Ускоряет повторное открытие посещённых сайтов",
            kind = GeckoPrefKind.BOOL,
            defaultBool = true
        ),
        GeckoPrefSpec(
            key = "general.smoothScroll",
            section = "Страницы",
            title = "Плавная прокрутка Gecko",
            summary = "Сглаживание прокрутки веб-страниц",
            kind = GeckoPrefKind.BOOL,
            defaultBool = true
        ),
        GeckoPrefSpec(
            key = "pdfjs.disabled",
            section = "Страницы",
            title = "Отключить встроенный PDF-просмотрщик",
            summary = "Скачивать PDF вместо открытия внутри браузера",
            kind = GeckoPrefKind.BOOL,
            defaultBool = false
        )
    )
}

object RufoxDownloadClassifier {
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "heic", "heif", "avif", "ico")
    private val videoExts = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "ts", "flv", "wmv")
    private val audioExts = setOf("mp3", "ogg", "oga", "opus", "flac", "wav", "m4a", "aac", "wma", "mid")
    private val apkExts = setOf("apk", "apks", "apkm", "xapk")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "cab", "iso")
    private val documentExts = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp",
        "rtf", "txt", "md", "csv", "json", "xml", "html", "htm", "epub", "fb2", "djvu", "log"
    )

    private val extensionToMime: Map<String, String> = mapOf(
        "apk" to "application/vnd.android.package-archive",
        "pdf" to "application/pdf",
        "zip" to "application/zip",
        "rar" to "application/vnd.rar",
        "7z" to "application/x-7z-compressed",
        "tar" to "application/x-tar",
        "gz" to "application/gzip",
        "tgz" to "application/gzip",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "bmp" to "image/bmp",
        "svg" to "image/svg+xml",
        "heic" to "image/heic",
        "avif" to "image/avif",
        "mp4" to "video/mp4",
        "mkv" to "video/x-matroska",
        "webm" to "video/webm",
        "mov" to "video/quicktime",
        "avi" to "video/x-msvideo",
        "mp3" to "audio/mpeg",
        "ogg" to "audio/ogg",
        "opus" to "audio/opus",
        "flac" to "audio/flac",
        "wav" to "audio/wav",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "txt" to "text/plain",
        "log" to "text/plain",
        "md" to "text/markdown",
        "csv" to "text/csv",
        "json" to "application/json",
        "xml" to "application/xml",
        "html" to "text/html",
        "htm" to "text/html",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "epub" to "application/epub+zip",
        "fb2" to "application/x-fictionbook+xml"
    )

    fun extensionOf(fileName: String): String {
        val clean = fileName.substringBefore('?').substringBefore('#').trim()
        val dot = clean.lastIndexOf('.')
        if (dot <= 0 || dot >= clean.lastIndex) return ""
        return clean.substring(dot + 1).lowercase(Locale.ROOT)
    }

    fun resolveMimeType(fileName: String, rawMime: String?): String {
        val ext = extensionOf(fileName)
        if (ext == "apk") return "application/vnd.android.package-archive"
        if (ext == "pdf") return "application/pdf"
        val cleanRaw = rawMime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val generic = cleanRaw.isEmpty() ||
            cleanRaw == "*/*" ||
            cleanRaw == "application/octet-stream" ||
            cleanRaw == "binary/octet-stream" ||
            cleanRaw == "application/force-download" ||
            cleanRaw == "application/x-download"
        if (!generic) return cleanRaw
        return extensionToMime[ext] ?: "application/octet-stream"
    }

    fun classify(fileName: String, mimeType: String?): DownloadFileCategory {
        val ext = extensionOf(fileName)
        val mime = resolveMimeType(fileName, mimeType).lowercase(Locale.ROOT)
        return when {
            ext in apkExts || mime == "application/vnd.android.package-archive" -> DownloadFileCategory.APK
            ext in imageExts || mime.startsWith("image/") -> DownloadFileCategory.IMAGES
            ext in videoExts || mime.startsWith("video/") -> DownloadFileCategory.VIDEO
            ext in audioExts || mime.startsWith("audio/") -> DownloadFileCategory.AUDIO
            ext in archiveExts || mime in setOf("application/zip", "application/x-7z-compressed", "application/vnd.rar", "application/gzip", "application/x-tar") -> DownloadFileCategory.ARCHIVES
            ext in documentExts || mime == "application/pdf" || mime.startsWith("text/") -> DownloadFileCategory.DOCUMENTS
            else -> DownloadFileCategory.OTHER
        }
    }
}

object RecentlyClosedTabsLogic {
    const val MAX_HISTORY_SIZE: Int = 25

    fun record(
        history: List<ClosedTabSnapshot>,
        snapshot: ClosedTabSnapshot,
        maxSize: Int = MAX_HISTORY_SIZE
    ): List<ClosedTabSnapshot> {
        val url = snapshot.tab.url.trim()
        if (snapshot.tab.isPrivate || url.isEmpty() || url == "about:blank" || !RufoxUrlResolver.isSafeNavigableUrl(url)) {
            return history
        }
        val canon = TabHistoryNavigationLogic.canonicalDocumentUrl(url)
        val filtered = history.filterNot {
            TabHistoryNavigationLogic.canonicalDocumentUrl(it.tab.url) == canon
        }
        val next = listOf(snapshot) + filtered
        return if (next.size > maxSize) next.take(maxSize) else next
    }

    fun remove(
        history: List<ClosedTabSnapshot>,
        tabId: String,
        closedAtMillis: Long
    ): List<ClosedTabSnapshot> {
        return history.filterNot { it.tab.id == tabId && it.closedAtMillis == closedAtMillis }
    }
}

object TabsFocusLogic {
    fun resolveActiveGridIndex(
        groupMemberIds: List<List<String>>,
        standaloneTabIds: List<String>,
        activeTabId: String?
    ): Int {
        if (activeTabId.isNullOrBlank()) return -1
        val groupIdx = groupMemberIds.indexOfFirst { members -> activeTabId in members }
        if (groupIdx >= 0) return groupIdx
        val tabIdx = standaloneTabIds.indexOf(activeTabId)
        return if (tabIdx >= 0) groupMemberIds.size + tabIdx else -1
    }

    fun resolveMixedGridIndex(
        itemTabIds: List<List<String>>,
        activeTabId: String?
    ): Int {
        if (activeTabId.isNullOrBlank()) return -1
        return itemTabIds.indexOfFirst { ids -> activeTabId in ids }
    }
}

data class ToolbarVisualState(
    val offsetPx: Float,
    val alpha: Float,
    val fullyHidden: Boolean
)

object DynamicToolbarSnapLogic {
    fun resolveSnapTarget(
        currentOffsetPx: Float,
        maxHeightPx: Float,
        velocityPxPerSec: Float,
        netDragPx: Float,
        lastSignificantDeltaPx: Float
    ): Float {
        if (maxHeightPx <= 0f) return 0f
        val cur = currentOffsetPx.coerceIn(0f, maxHeightPx)
        val strongHideFlick = velocityPxPerSec >= 240f && (netDragPx > 10f || cur > maxHeightPx * 0.04f)
        val strongRevealFlick = velocityPxPerSec <= -240f && (netDragPx < -10f || cur < maxHeightPx * 0.96f)
        val contradictsNetDown = netDragPx > 32f && velocityPxPerSec < 0f && velocityPxPerSec > -480f
        val contradictsNetUp = netDragPx < -32f && velocityPxPerSec > 0f && velocityPxPerSec < 480f
        return when {
            strongHideFlick && !contradictsNetUp -> maxHeightPx
            strongRevealFlick && !contradictsNetDown -> 0f
            lastSignificantDeltaPx > 0f && cur >= maxHeightPx * 0.35f -> maxHeightPx
            lastSignificantDeltaPx < 0f && cur <= maxHeightPx * 0.65f -> 0f
            cur >= maxHeightPx * 0.5f -> maxHeightPx
            else -> 0f
        }
    }

    fun computeVisualState(
        offsetPx: Float,
        maxHeightPx: Float,
        canCollapse: Boolean
    ): ToolbarVisualState {
        if (!canCollapse || maxHeightPx <= 0f) {
            return ToolbarVisualState(offsetPx = 0f, alpha = 1f, fullyHidden = false)
        }
        val clamped = offsetPx.coerceIn(0f, maxHeightPx)
        val fraction = (clamped / maxHeightPx).coerceIn(0f, 1f)
        if (fraction >= 0.992f) {
            return ToolbarVisualState(offsetPx = maxHeightPx + 12f, alpha = 0f, fullyHidden = true)
        }
        val alpha = if (fraction > 0.80f) {
            ((1f - fraction) / 0.20f).coerceIn(0f, 1f)
        } else {
            1f
        }
        return ToolbarVisualState(offsetPx = clamped, alpha = alpha, fullyHidden = false)
    }

    fun shouldExpandOnUrlChange(previousUrl: String?, nextUrl: String?): Boolean {
        val prev = previousUrl?.trim().orEmpty()
        val next = nextUrl?.trim().orEmpty()
        if (prev.isEmpty() || next.isEmpty()) return false
        val prevCanon = TabHistoryNavigationLogic.canonicalDocumentUrl(prev)
        val nextCanon = TabHistoryNavigationLogic.canonicalDocumentUrl(next)
        if (prevCanon == nextCanon) return false
        val prevHost = RufoxUrlResolver.extractHost(prevCanon)
        val nextHost = RufoxUrlResolver.extractHost(nextCanon)
        if (prevHost != nextHost) return true
        val prevPath = prevCanon.substringBefore('?')
        val nextPath = nextCanon.substringBefore('?')
        return prevPath != nextPath
    }
}

object BookmarkFolderLogic {
    fun validFolderIds(folders: List<BookmarkFolder>): Set<String> {
        return folders.mapTo(HashSet(folders.size)) { it.id }
    }

    fun isDescendantOrSame(
        folders: List<BookmarkFolder>,
        candidateId: String?,
        ancestorId: String
    ): Boolean {
        val byId = folders.associateBy { it.id }
        var cur = candidateId
        var guard = 0
        while (cur != null && guard < 64) {
            if (cur == ancestorId) return true
            cur = byId[cur]?.parentId
            guard += 1
        }
        return false
    }

    fun collectSubtreeFolderIds(
        folders: List<BookmarkFolder>,
        rootFolderIds: Collection<String>
    ): Set<String> {
        val visited = rootFolderIds.toMutableSet()
        val queue = ArrayDeque<String>()
        rootFolderIds.forEach { queue.addLast(it) }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            folders.forEach { child ->
                if (child.parentId == cur && visited.add(child.id)) {
                    queue.addLast(child.id)
                }
            }
        }
        return visited
    }

    fun childFolders(
        folders: List<BookmarkFolder>,
        parentId: String?,
        excludedIds: Set<String> = emptySet()
    ): List<BookmarkFolder> {
        val valid = validFolderIds(folders)
        return folders
            .filter { folder ->
                folder.id !in excludedIds &&
                    if (parentId == null) {
                        folder.parentId == null || folder.parentId !in valid
                    } else {
                        folder.parentId == parentId
                    }
            }
            .sortedWith(compareBy<BookmarkFolder> { it.position }.thenBy { it.name.lowercase(Locale.ROOT) })
    }

    fun countBookmarksInSubtree(
        folders: List<BookmarkFolder>,
        bookmarks: List<RufoxBookmark>,
        folderId: String?
    ): Int {
        val valid = validFolderIds(folders)
        if (folderId == null) {
            return bookmarks.count { it.folderId == null || it.folderId !in valid }
        }
        val subtree = collectSubtreeFolderIds(folders, listOf(folderId))
        return bookmarks.count { it.folderId in subtree }
    }

    fun folderBreadcrumb(
        folders: List<BookmarkFolder>,
        folderId: String?
    ): String {
        return folderPath(folders, folderId).joinToString(" / ") { it.name }
    }

    fun folderPath(
        folders: List<BookmarkFolder>,
        folderId: String?
    ): List<BookmarkFolder> {
        val byId = folders.associateBy { it.id }
        val parts = mutableListOf<BookmarkFolder>()
        val visited = HashSet<String>()
        var cur = folderId
        var guard = 0
        while (cur != null && guard < 32 && visited.add(cur)) {
            val f = byId[cur] ?: break
            parts.add(f)
            cur = f.parentId
            guard += 1
        }
        return parts.asReversed()
    }
}

data class CanonicalGridDrop(
    val targetIndex: Int,
    val insertAfter: Boolean,
    val canonicalGap: Int
)

object GridDragSlotLogic {
    fun resolveCanonicalDrop(
        fromIndex: Int,
        targetIndex: Int,
        pointerAfterCenter: Boolean,
        itemCount: Int,
        columns: Int
    ): CanonicalGridDrop? {
        if (fromIndex < 0 || targetIndex < 0 || fromIndex == targetIndex || itemCount <= 1) return null
        val smartAfter = TabReorderLogic.resolveSmartInsertAfter(fromIndex, targetIndex, pointerAfterCenter)
        val gap = if (smartAfter) targetIndex + 1 else targetIndex
        if (gap == fromIndex || gap == fromIndex + 1) return null
        val sameRowLeftNeighbor = !smartAfter &&
            targetIndex > 0 &&
            columns > 1 &&
            (targetIndex % columns != 0) &&
            (targetIndex - 1 != fromIndex)
        return if (sameRowLeftNeighbor) {
            CanonicalGridDrop(
                targetIndex = targetIndex - 1,
                insertAfter = true,
                canonicalGap = gap
            )
        } else {
            CanonicalGridDrop(
                targetIndex = targetIndex,
                insertAfter = smartAfter,
                canonicalGap = gap
            )
        }
    }
}

object CertificateInfoParser {
    fun extractDnAttribute(dn: String, key: String): String {
        if (dn.isBlank()) return ""
        val target = key.uppercase(Locale.ROOT)
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        for (ch in dn) {
            if (escaped) {
                current.append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == ',') {
                parts.add(current.toString().trim())
                current.setLength(0)
            } else {
                current.append(ch)
            }
        }
        if (current.isNotEmpty()) {
            parts.add(current.toString().trim())
        }
        for (part in parts) {
            val eq = part.indexOf('=')
            if (eq > 0) {
                val attr = part.substring(0, eq).trim().uppercase(Locale.ROOT)
                if (attr == target) {
                    return part.substring(eq + 1).trim().trim('"')
                }
            }
        }
        return ""
    }

    fun isMinistryCaIssuer(issuerCn: String, issuerOrg: String): Boolean {
        val combined = "$issuerCn $issuerOrg".lowercase(Locale.ROOT)
        return combined.contains("russian trusted") ||
            combined.contains("ministry of digital development") ||
            combined.contains("минцифр")
    }
}

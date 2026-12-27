package org.rufox.next.core.model

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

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
        )
    )

    val containers: List<RufoxContainer> = listOf(
        RufoxContainer(
            id = "rufox-container-personal",
            name = "Личное",
            colorArgb = 0xFF3FA9F5,
            iconKey = "user"
        ),
        RufoxContainer(
            id = "rufox-container-work",
            name = "Работа",
            colorArgb = 0xFFF4A938,
            iconKey = "briefcase",
            autoDomains = listOf("disk.yandex.ru", "gitlab.com")
        ),
        RufoxContainer(
            id = "rufox-container-bank",
            name = "Банки",
            colorArgb = 0xFF38C96B,
            iconKey = "bank",
            autoDomains = listOf("sberbank.ru", "gosuslugi.ru", "nalog.ru")
        ),
        RufoxContainer(
            id = "rufox-container-shop",
            name = "Покупки",
            colorArgb = 0xFFE95D9E,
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

    fun isSafeNavigableUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase(Locale.ROOT)
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return true
        return trimmed in allowedAboutPages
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

    fun targetLanguageCode(languageName: String): String {
        return when (languageName.lowercase(Locale.ROOT)) {
            "english" -> "en"
            "deutsch" -> "de"
            "español" -> "es"
            "français" -> "fr"
            else -> "ru"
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
        val groupOrder = groups
            .filter { it.isPrivate == activeTab.isPrivate && it.contextId == activeTab.contextId }
            .map { it.id }
            .withIndex()
            .associate { it.value to it.index }
        val grouped = partition.filter { it.groupId != null }
            .sortedWith(compareBy<RufoxTab> { groupOrder[it.groupId] ?: Int.MAX_VALUE }.thenBy { it.createdAt })
        val ungrouped = partition.filter { it.groupId == null }.sortedBy { it.createdAt }
        return grouped + ungrouped
    }

    fun pruneEmptyGroups(tabs: List<RufoxTab>, groups: List<RufoxTabGroup>): List<RufoxTabGroup> {
        val usedIds = tabs.mapNotNull { it.groupId }.toSet()
        return groups.filter { it.id in usedIds }
    }
}

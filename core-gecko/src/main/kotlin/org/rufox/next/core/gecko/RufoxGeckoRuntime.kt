package org.rufox.next.core.gecko

import android.content.Context
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.CustomTrackingConfig
import org.rufox.next.core.model.DnsMode
import org.rufox.next.core.model.ExtensionMetaRecord
import org.rufox.next.core.model.InstalledExtensionInfo
import org.rufox.next.core.model.PendingExtensionInstallPrompt
import org.rufox.next.core.model.PermissionPolicy
import org.rufox.next.core.model.ThemeMode
import org.rufox.next.core.model.TrackingProtectionLevel
import java.util.concurrent.ConcurrentHashMap

object RufoxGeckoRuntime {
    private val builtInExtensionIds: Set<String> = setOf("darkreader@rufox", "cookies@rufox")
    private val extensionRefs = ConcurrentHashMap<String, WebExtension>()
    private val extensionActions = ConcurrentHashMap<String, WebExtension.Action>()
    private val extensionBadges = ConcurrentHashMap<String, String?>()

    @Volatile
    private var instance: GeckoRuntime? = null

    @Volatile
    private var badgeListener: (() -> Unit)? = null

    @Volatile
    private var popupSessionProvider: ((String) -> GeckoSession)? = null

    fun getOrCreate(context: Context, settings: BrowserSettings): GeckoRuntime {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: createRuntime(context.applicationContext, settings).also { instance = it }
        }
    }

    fun setExtensionActionCallbacks(
        onBadgeUpdated: () -> Unit,
        onCreatePopupSession: (title: String) -> GeckoSession
    ) {
        badgeListener = onBadgeUpdated
        popupSessionProvider = onCreatePopupSession
    }

    fun applyRuntimeSettings(runtime: GeckoRuntime, settings: BrowserSettings) {
        val rs = runtime.settings
        rs.setPreferredColorScheme(toGeckoColorScheme(settings.themeMode, settings.darkSitesEnabled))
        rs.setAllowInsecureConnections(
            if (settings.httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY
            else GeckoRuntimeSettings.HTTPS_ONLY_PRIVATE
        )
        when (settings.dns.mode) {
            DnsMode.OFF -> rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_OFF)
            DnsMode.AUTO -> rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_FIRST)
            DnsMode.CUSTOM -> {
                if (settings.dns.customUri.startsWith("https://")) {
                    rs.setTrustedRecursiveResolverUri(settings.dns.customUri)
                    rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_ONLY)
                } else {
                    rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_OFF)
                }
            }
        }
        applyContentBlocking(rs.contentBlocking, settings)
    }

    private fun buildCustomAntiTracking(cfg: CustomTrackingConfig): Int {
        var mask = ContentBlocking.AntiTracking.NONE
        if (cfg.blockAds) mask = mask or ContentBlocking.AntiTracking.AD
        if (cfg.blockAnalytics) mask = mask or ContentBlocking.AntiTracking.ANALYTIC
        if (cfg.blockSocial) mask = mask or ContentBlocking.AntiTracking.SOCIAL or ContentBlocking.AntiTracking.STP
        if (cfg.blockContent) mask = mask or ContentBlocking.AntiTracking.CONTENT
        if (cfg.blockCryptominers) mask = mask or ContentBlocking.AntiTracking.CRYPTOMINING
        if (cfg.blockFingerprinters) mask = mask or ContentBlocking.AntiTracking.FINGERPRINTING
        return mask
    }

    private fun resolveTrackingTriple(settings: BrowserSettings): Triple<Int, Int, Boolean> {
        return when (settings.trackingLevel) {
            TrackingProtectionLevel.OFF -> Triple(
                ContentBlocking.EtpLevel.NONE,
                ContentBlocking.AntiTracking.NONE,
                false
            )
            TrackingProtectionLevel.STANDARD -> Triple(
                ContentBlocking.EtpLevel.DEFAULT,
                ContentBlocking.AntiTracking.CRYPTOMINING or ContentBlocking.AntiTracking.FINGERPRINTING,
                false
            )
            TrackingProtectionLevel.CUSTOM -> {
                val mask = buildCustomAntiTracking(settings.customTracking)
                val level = if (mask == ContentBlocking.AntiTracking.NONE) {
                    ContentBlocking.EtpLevel.NONE
                } else {
                    ContentBlocking.EtpLevel.DEFAULT
                }
                Triple(level, mask, settings.customTracking.blockSocial)
            }
            TrackingProtectionLevel.STRICT -> Triple(
                ContentBlocking.EtpLevel.STRICT,
                ContentBlocking.AntiTracking.STRICT,
                true
            )
        }
    }

    private fun applyContentBlocking(cb: ContentBlocking.Settings, settings: BrowserSettings) {
        val (etpLevel, antiTracking, strictSocial) = resolveTrackingTriple(settings)
        cb.setEnhancedTrackingProtectionLevel(etpLevel)
        cb.setAntiTracking(antiTracking)
        cb.setStrictSocialTrackingProtection(strictSocial)
        cb.setCookieBehavior(toCookieBehavior(settings.sitePermissions.crossSiteCookies))
        cb.setCookieBehaviorPrivateMode(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
        cb.setQueryParameterStrippingEnabled(settings.stripTrackingParams && settings.trackingLevel != TrackingProtectionLevel.OFF)
        cb.setQueryParameterStrippingPrivateBrowsingEnabled(true)
    }

    fun clearCookiesForHost(
        runtime: GeckoRuntime,
        host: String,
        onComplete: () -> Unit
    ) {
        val flags = StorageController.ClearFlags.COOKIES or StorageController.ClearFlags.DOM_STORAGES
        runtime.storageController.clearDataFromHost(host, flags).accept(
            { onComplete() },
            { onComplete() }
        )
    }

    fun clearSiteDataForHost(
        runtime: GeckoRuntime,
        host: String,
        onComplete: () -> Unit
    ) {
        runtime.storageController.clearDataFromHost(host, StorageController.ClearFlags.SITE_DATA).accept(
            { onComplete() },
            { onComplete() }
        )
    }

    fun clearAllCookies(
        runtime: GeckoRuntime,
        onComplete: () -> Unit
    ) {
        val flags = StorageController.ClearFlags.COOKIES or StorageController.ClearFlags.DOM_STORAGES
        runtime.storageController.clearData(flags).accept(
            { onComplete() },
            { onComplete() }
        )
    }

    fun clearContainerData(runtime: GeckoRuntime, contextId: String) {
        runtime.storageController.clearDataForSessionContext(contextId)
    }

    fun registerExtensionPromptDelegate(
        runtime: GeckoRuntime,
        onInstallPrompt: (PendingExtensionInstallPrompt) -> Unit
    ) {
        runtime.webExtensionController.setPromptDelegate(object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                val allPerms = (permissions.toList() + origins.toList()).distinct()
                onInstallPrompt(
                    PendingExtensionInstallPrompt(
                        id = extension.id,
                        name = extension.metaData.name ?: extension.id,
                        version = extension.metaData.version,
                        permissions = allPerms,
                        downloadUrl = extension.metaData.downloadUrl,
                        onRespond = { allow, allowPrivate ->
                            result.complete(
                                WebExtension.PermissionPromptResponse(
                                    allow,
                                    allowPrivate,
                                    false
                                )
                            )
                        }
                    )
                )
                return result
            }

            override fun onUpdatePrompt(
                extension: WebExtension,
                newPermissions: Array<out String>,
                newOrigins: Array<out String>,
                newDataCollectionPermissions: Array<out String>
            ): GeckoResult<AllowOrDeny> {
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }
        })
    }

    private fun attachActionDelegate(ext: WebExtension) {
        extensionRefs[ext.id] = ext
        ext.setActionDelegate(object : WebExtension.ActionDelegate {
            override fun onBrowserAction(
                extension: WebExtension,
                session: GeckoSession?,
                action: WebExtension.Action
            ) {
                extensionActions[extension.id] = action
                val badge = action.badgeText?.takeIf { it.isNotBlank() }
                if (badge != null) {
                    extensionBadges[extension.id] = badge
                } else {
                    extensionBadges.remove(extension.id)
                }
                badgeListener?.invoke()
            }

            override fun onPageAction(
                extension: WebExtension,
                session: GeckoSession?,
                action: WebExtension.Action
            ) {
                if (!extensionActions.containsKey(extension.id)) {
                    extensionActions[extension.id] = action
                    badgeListener?.invoke()
                }
            }

            override fun onTogglePopup(
                extension: WebExtension,
                action: WebExtension.Action
            ): GeckoResult<GeckoSession>? {
                val provider = popupSessionProvider ?: return null
                val title = extension.metaData.name ?: extension.id
                return GeckoResult.fromValue(provider(title))
            }
        })
    }

    private fun mapExtensionInfo(
        ext: WebExtension,
        metaById: Map<String, ExtensionMetaRecord>
    ): InstalledExtensionInfo {
        val md = ext.metaData
        val record = metaById[ext.id]
        val perms = (md.requiredPermissions.toList() + md.grantedOptionalPermissions.toList()).distinct()
        val origins = (md.requiredOrigins.toList() + md.grantedOptionalOrigins.toList()).distinct()
        val rawDesc = md.description?.takeIf { it.isNotBlank() }
            ?: md.fullDescription?.takeIf { it.isNotBlank() }
            ?: ""
        val inferredSource = record?.installSource?.takeIf { it.isNotBlank() }
            ?: md.downloadUrl?.takeIf { it.isNotBlank() }
            ?: md.amoListingUrl?.takeIf { it.isNotBlank() }
            ?: "addons.mozilla.org"
        return InstalledExtensionInfo(
            id = ext.id,
            name = md.name ?: ext.id,
            version = md.version,
            enabled = md.enabled,
            description = rawDesc,
            creatorName = md.creatorName.orEmpty(),
            creatorUrl = md.creatorUrl,
            homepageUrl = md.homepageUrl ?: md.amoListingUrl,
            optionsPageUrl = md.optionsPageUrl,
            downloadUrl = md.downloadUrl,
            updateDate = md.updateDate,
            permissions = perms,
            origins = origins,
            allowedInPrivateBrowsing = md.allowedInPrivateBrowsing,
            installSource = inferredSource,
            installedAtMillis = record?.installedAtMillis ?: 0L,
            badgeText = extensionBadges[ext.id],
            hasAction = extensionActions.containsKey(ext.id)
        )
    }

    fun listInstalledExtensions(
        runtime: GeckoRuntime,
        metaRecords: List<ExtensionMetaRecord> = emptyList(),
        onResult: (List<InstalledExtensionInfo>) -> Unit
    ) {
        val metaById = metaRecords.associateBy { it.id }
        runtime.webExtensionController.list().accept(
            { list ->
                val userExtensions = list.orEmpty().filter { ext ->
                    !ext.isBuiltIn && ext.id !in builtInExtensionIds
                }
                userExtensions.forEach { attachActionDelegate(it) }
                val mapped = userExtensions.map { mapExtensionInfo(it, metaById) }
                onResult(mapped)
            },
            { onResult(emptyList()) }
        )
    }

    fun triggerExtensionAction(extensionId: String): Boolean {
        val action = extensionActions[extensionId] ?: return false
        action.click()
        return true
    }

    fun setExtensionAllowedInPrivateBrowsing(
        runtime: GeckoRuntime,
        extensionId: String,
        allowed: Boolean,
        onDone: () -> Unit
    ) {
        val cached = extensionRefs[extensionId]
        if (cached != null) {
            runtime.webExtensionController.setAllowedInPrivateBrowsing(cached, allowed).accept(
                { onDone() },
                { onDone() }
            )
            return
        }
        runtime.webExtensionController.list().accept(
            { list ->
                val target = list.orEmpty().firstOrNull { it.id == extensionId }
                if (target != null) {
                    runtime.webExtensionController.setAllowedInPrivateBrowsing(target, allowed).accept(
                        { onDone() },
                        { onDone() }
                    )
                } else {
                    onDone()
                }
            },
            { onDone() }
        )
    }

    fun uninstallExtensionById(
        runtime: GeckoRuntime,
        extensionId: String,
        onDone: () -> Unit
    ) {
        extensionRefs.remove(extensionId)
        extensionActions.remove(extensionId)
        extensionBadges.remove(extensionId)
        runtime.webExtensionController.list().accept(
            { list ->
                val target = list.orEmpty().firstOrNull { it.id == extensionId }
                if (target != null) {
                    runtime.webExtensionController.uninstall(target).accept({ onDone() }, { onDone() })
                } else {
                    onDone()
                }
            },
            { onDone() }
        )
    }

    fun setExtensionEnabledById(
        runtime: GeckoRuntime,
        extensionId: String,
        enabled: Boolean,
        onDone: () -> Unit
    ) {
        runtime.webExtensionController.list().accept(
            { list ->
                val target = list.orEmpty().firstOrNull { it.id == extensionId }
                if (target != null) {
                    val call = if (enabled) {
                        runtime.webExtensionController.enable(target, WebExtensionController.EnableSource.USER)
                    } else {
                        runtime.webExtensionController.disable(target, WebExtensionController.EnableSource.USER)
                    }
                    call.accept({ onDone() }, { onDone() })
                } else {
                    onDone()
                }
            },
            { onDone() }
        )
    }

    fun installExtensionFromUri(
        runtime: GeckoRuntime,
        uri: String,
        onSuccess: (InstalledExtensionInfo) -> Unit,
        onError: (String) -> Unit
    ) {
        runtime.webExtensionController.install(uri).accept(
            { ext ->
                if (ext != null) {
                    attachActionDelegate(ext)
                    onSuccess(mapExtensionInfo(ext, emptyMap()))
                } else {
                    onError("Не удалось установить расширение")
                }
            },
            { err ->
                onError(err?.localizedMessage ?: "Ошибка установки расширения")
            }
        )
    }

    private fun createRuntime(appContext: Context, settings: BrowserSettings): GeckoRuntime {
        val (etpLevel, antiTracking, strictSocial) = resolveTrackingTriple(settings)
        val cbSettings = ContentBlocking.Settings.Builder()
            .antiTracking(antiTracking)
            .enhancedTrackingProtectionLevel(etpLevel)
            .cookieBehavior(toCookieBehavior(settings.sitePermissions.crossSiteCookies))
            .cookieBehaviorPrivateMode(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
            .cookiePurging(true)
            .strictSocialTrackingProtection(strictSocial)
            .queryParameterStrippingEnabled(settings.stripTrackingParams && settings.trackingLevel != TrackingProtectionLevel.OFF)
            .queryParameterStrippingPrivateBrowsingEnabled(true)
            .safeBrowsing(ContentBlocking.SafeBrowsing.NONE)
            .build()

        val builder = GeckoRuntimeSettings.Builder()
            .locales(arrayOf("ru-RU", "en-US"))
            .contentBlocking(cbSettings)
            .globalPrivacyControlEnabled(true)
            .fissionEnabled(true)
            .aboutConfigEnabled(true)
            .extensionsProcessEnabled(true)
            .extensionsWebAPIEnabled(true)
            .enterpriseRootsEnabled(true)
            .translationsOfferPopup(false)
            .crashPullNeverShowAgain(true)
            .preferredColorScheme(toGeckoColorScheme(settings.themeMode, settings.darkSitesEnabled))
            .allowInsecureConnections(
                if (settings.httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY
                else GeckoRuntimeSettings.HTTPS_ONLY_PRIVATE
            )

        when (settings.dns.mode) {
            DnsMode.OFF -> builder.trustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_OFF)
            DnsMode.AUTO -> builder.trustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_FIRST)
            DnsMode.CUSTOM -> {
                if (settings.dns.customUri.startsWith("https://")) {
                    builder.trustedRecursiveResolverUri(settings.dns.customUri)
                    builder.trustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_ONLY)
                } else {
                    builder.trustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_OFF)
                }
            }
        }

        return GeckoRuntime.create(appContext, builder.build())
    }

    private fun toCookieBehavior(policy: PermissionPolicy): Int {
        return when (policy) {
            PermissionPolicy.ALLOW -> ContentBlocking.CookieBehavior.ACCEPT_ALL
            PermissionPolicy.ASK -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
            PermissionPolicy.BLOCK -> ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
        }
    }

    private fun toGeckoColorScheme(mode: ThemeMode, darkSitesEnabled: Boolean): Int {
        return if (darkSitesEnabled || mode != ThemeMode.LIGHT) {
            GeckoRuntimeSettings.COLOR_SCHEME_DARK
        } else {
            GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
        }
    }
}

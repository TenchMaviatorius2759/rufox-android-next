package org.rufox.next.core.gecko

import android.content.Context
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.DnsMode
import org.rufox.next.core.model.InstalledExtensionInfo
import org.rufox.next.core.model.PendingExtensionInstallPrompt
import org.rufox.next.core.model.PermissionPolicy
import org.rufox.next.core.model.ThemeMode
import org.rufox.next.core.model.TrackingProtectionLevel

object RufoxGeckoRuntime {
    @Volatile
    private var instance: GeckoRuntime? = null

    fun getOrCreate(context: Context, settings: BrowserSettings): GeckoRuntime {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: createRuntime(context.applicationContext, settings).also { instance = it }
        }
    }

    fun applyRuntimeSettings(runtime: GeckoRuntime, settings: BrowserSettings) {
        val rs = runtime.settings
        rs.setPreferredColorScheme(toGeckoColorScheme(settings.themeMode))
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
                    rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_FIRST)
                }
            }
        }
        val cb = rs.contentBlocking
        applyContentBlocking(cb, settings)
    }

    private fun applyContentBlocking(cb: ContentBlocking.Settings, settings: BrowserSettings) {
        when (settings.trackingLevel) {
            TrackingProtectionLevel.OFF -> {
                cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.NONE)
                cb.setAntiTracking(ContentBlocking.AntiTracking.NONE)
                cb.setStrictSocialTrackingProtection(false)
            }
            TrackingProtectionLevel.STANDARD -> {
                cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.DEFAULT)
                cb.setAntiTracking(
                    ContentBlocking.AntiTracking.CRYPTOMINING or ContentBlocking.AntiTracking.FINGERPRINTING
                )
                cb.setStrictSocialTrackingProtection(false)
            }
            TrackingProtectionLevel.CUSTOM -> {
                cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.DEFAULT)
                cb.setAntiTracking(ContentBlocking.AntiTracking.DEFAULT)
                cb.setStrictSocialTrackingProtection(false)
            }
            TrackingProtectionLevel.STRICT -> {
                cb.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
                cb.setAntiTracking(ContentBlocking.AntiTracking.STRICT)
                cb.setStrictSocialTrackingProtection(true)
            }
        }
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

    fun listInstalledExtensions(
        runtime: GeckoRuntime,
        onResult: (List<InstalledExtensionInfo>) -> Unit
    ) {
        runtime.webExtensionController.list().accept(
            { list ->
                val mapped = list.orEmpty().map { ext: WebExtension ->
                    InstalledExtensionInfo(
                        id = ext.id,
                        name = ext.metaData.name ?: ext.id,
                        version = ext.metaData.version,
                        enabled = ext.metaData.enabled
                    )
                }
                onResult(mapped)
            },
            { onResult(emptyList()) }
        )
    }

    fun uninstallExtensionById(
        runtime: GeckoRuntime,
        extensionId: String,
        onDone: () -> Unit
    ) {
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
                    onSuccess(
                        InstalledExtensionInfo(
                            id = ext.id,
                            name = ext.metaData.name ?: ext.id,
                            version = ext.metaData.version
                        )
                    )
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
        val (etpLevel, antiTracking, strictSocial) = when (settings.trackingLevel) {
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
            TrackingProtectionLevel.CUSTOM -> Triple(
                ContentBlocking.EtpLevel.DEFAULT,
                ContentBlocking.AntiTracking.DEFAULT,
                false
            )
            TrackingProtectionLevel.STRICT -> Triple(
                ContentBlocking.EtpLevel.STRICT,
                ContentBlocking.AntiTracking.STRICT,
                true
            )
        }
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
            .preferredColorScheme(toGeckoColorScheme(settings.themeMode))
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

    private fun toGeckoColorScheme(mode: ThemeMode): Int {
        return when (mode) {
            ThemeMode.LIGHT -> GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
            ThemeMode.DARK, ThemeMode.AMOLED -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
        }
    }
}

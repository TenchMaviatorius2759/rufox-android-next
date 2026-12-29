package org.rufox.next.core.gecko

import android.content.Context
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.StorageController
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.CustomTrackingConfig
import org.rufox.next.core.model.DnsMode
import org.rufox.next.core.model.MinistryCertPolicy
import org.rufox.next.core.model.PermissionPolicy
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
        val wantDark = settings.darkSitesEnabled
        rs.setPreferredColorScheme(toGeckoColorScheme(settings.darkSitesEnabled))
        val fppOverrides = if (wantDark) "-CSSPrefersColorScheme" else ""
        rs.setFingerprintingProtectionOverrides(fppOverrides)
        rs.setBaselineFingerprintingProtectionOverrides(fppOverrides)
        rs.setForceUserScalableEnabled(settings.forceZoomEnabled)
        val clampedFont = settings.fontSizePercent.coerceIn(50, 200)
        if (clampedFont == 100) {
            rs.setAutomaticFontSizeAdjustment(true)
            rs.setFontInflationEnabled(false)
        } else {
            rs.setAutomaticFontSizeAdjustment(false)
            rs.setFontSizeFactor(clampedFont / 100f)
            rs.setFontInflationEnabled(true)
        }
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
        runCatching {
            GeckoPreferenceController.setGeckoPref(
                MinistryCertPolicy.GECKO_PERMITTED_PREF,
                MinistryCertPolicy.toPermittedPrefCsv(settings.ministryCert),
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            GeckoPreferenceController.setGeckoPref(
                "dom.webnotifications.enabled",
                true,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            GeckoPreferenceController.setGeckoPref(
                "dom.webnotifications.requireuserinteraction",
                settings.sitePermissions.notifications == PermissionPolicy.BLOCK,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            val defaultNotifPref = when (settings.sitePermissions.notifications) {
                PermissionPolicy.ALLOW -> 1
                PermissionPolicy.BLOCK -> 2
                PermissionPolicy.ASK -> 0
            }
            GeckoPreferenceController.setGeckoPref(
                "permissions.default.desktop-notification",
                defaultNotifPref,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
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
            .crashPullNeverShowAgain(true)
            .preferredColorScheme(toGeckoColorScheme(settings.darkSitesEnabled))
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

        val runtime = GeckoRuntime.create(appContext, builder.build())
        applyRuntimeSettings(runtime, settings)
        return runtime
    }

    private fun toCookieBehavior(policy: PermissionPolicy): Int {
        return when (policy) {
            PermissionPolicy.ALLOW -> ContentBlocking.CookieBehavior.ACCEPT_ALL
            PermissionPolicy.ASK -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
            PermissionPolicy.BLOCK -> ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
        }
    }

    private fun toGeckoColorScheme(darkSitesEnabled: Boolean): Int {
        return if (darkSitesEnabled) {
            GeckoRuntimeSettings.COLOR_SCHEME_DARK
        } else {
            GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
        }
    }
}

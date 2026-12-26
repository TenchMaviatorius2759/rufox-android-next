package org.rufox.next.core.gecko

import android.content.Context
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.ThemeMode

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
        val cb = rs.contentBlocking
        cb.setEnhancedTrackingProtectionLevel(
            if (settings.strictTrackingProtection) ContentBlocking.EtpLevel.STRICT
            else ContentBlocking.EtpLevel.DEFAULT
        )
        cb.setAntiTracking(
            if (settings.strictTrackingProtection) ContentBlocking.AntiTracking.STRICT
            else ContentBlocking.AntiTracking.DEFAULT
        )
        cb.setQueryParameterStrippingEnabled(settings.strictTrackingProtection)
        cb.setQueryParameterStrippingPrivateBrowsingEnabled(true)
    }

    private fun createRuntime(appContext: Context, settings: BrowserSettings): GeckoRuntime {
        val cbSettings = ContentBlocking.Settings.Builder()
            .antiTracking(
                if (settings.strictTrackingProtection) ContentBlocking.AntiTracking.STRICT
                else ContentBlocking.AntiTracking.DEFAULT
            )
            .enhancedTrackingProtectionLevel(
                if (settings.strictTrackingProtection) ContentBlocking.EtpLevel.STRICT
                else ContentBlocking.EtpLevel.DEFAULT
            )
            .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
            .cookieBehaviorPrivateMode(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
            .cookiePurging(true)
            .strictSocialTrackingProtection(true)
            .queryParameterStrippingEnabled(settings.strictTrackingProtection)
            .queryParameterStrippingPrivateBrowsingEnabled(true)
            .safeBrowsing(ContentBlocking.SafeBrowsing.NONE)
            .build()

        val runtimeSettings = GeckoRuntimeSettings.Builder()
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
            .build()

        return GeckoRuntime.create(appContext, runtimeSettings)
    }

    private fun toGeckoColorScheme(mode: ThemeMode): Int {
        return when (mode) {
            ThemeMode.LIGHT -> GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
            ThemeMode.DARK, ThemeMode.AMOLED -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
        }
    }
}

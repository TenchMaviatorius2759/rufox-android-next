package org.rufox.next.core.gecko

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoRuntime
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.RufoxUrlResolver
import java.util.concurrent.ConcurrentHashMap

class RufoxSiteCleaner(
    private val runtime: GeckoRuntime,
    private val tabController: RufoxTabController,
    private val settingsProvider: () -> BrowserSettings,
    private val scope: CoroutineScope
) {
    private val pendingJobs = ConcurrentHashMap<String, Job>()
    @Volatile
    private var openBaseDomains: Set<String> = emptySet()
    @Volatile
    private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch {
            tabController.state
                .map { state -> extractNormalBaseDomains(state) }
                .distinctUntilChanged()
                .collect { currentDomains ->
                    onOpenSitesChanged(currentDomains)
                }
        }
        scope.launch {
            delay(STARTUP_DELAY_MS)
            val cfg = settingsProvider()
            if (cfg.cookieAutoDelete) {
                val keepSet = cfg.keptCookieSites.map { RufoxUrlResolver.baseDomain(it) }.toSet() + openBaseDomains
                RufoxCookieBridge.listNormalCookies(runtime) { cookies ->
                    val allDomains = cookies
                        .map { RufoxUrlResolver.baseDomain(it.host) }
                        .filter { it.isNotBlank() }
                        .toSet()
                    allDomains.filterNot { it in keepSet }.forEach { domain ->
                        RufoxCookieBridge.clearBaseDomain(runtime, domain, everything = true) {}
                    }
                }
            }
        }
    }

    fun onSiteKeptChanged(baseDomain: String, kept: Boolean) {
        if (kept) {
            val normalized = RufoxUrlResolver.baseDomain(baseDomain)
            pendingJobs.remove(normalized)?.cancel()
        }
    }

    private fun onOpenSitesChanged(current: Set<String>) {
        val gone = openBaseDomains - current
        current.forEach { pendingJobs.remove(it)?.cancel() }
        openBaseDomains = current
        val cfg = settingsProvider()
        if (!cfg.cookieAutoDelete) return
        val kept = cfg.keptCookieSites.map { RufoxUrlResolver.baseDomain(it) }.toSet()
        gone.filterNot { it in kept }.forEach { site ->
            pendingJobs.remove(site)?.cancel()
            pendingJobs[site] = scope.launch {
                delay(GRACE_MS)
                pendingJobs.remove(site)
                val latest = settingsProvider()
                val latestKept = latest.keptCookieSites.map { RufoxUrlResolver.baseDomain(it) }.toSet()
                if (latest.cookieAutoDelete && site !in openBaseDomains && site !in latestKept) {
                    RufoxCookieBridge.clearBaseDomain(runtime, site, everything = true) {}
                }
            }
        }
    }

    private fun extractNormalBaseDomains(state: BrowserEngineState): Set<String> {
        return state.tabs
            .asSequence()
            .filter {
                !it.isPrivate &&
                    it.contextId == null &&
                    (it.url.startsWith("http://") || it.url.startsWith("https://"))
            }
            .map { RufoxUrlResolver.extractHost(it.url) }
            .filter { it.isNotBlank() }
            .map { RufoxUrlResolver.baseDomain(it) }
            .filter { it.isNotBlank() }
            .toSet()
    }

    companion object {
        private const val GRACE_MS = 15_000L
        private const val STARTUP_DELAY_MS = 20_000L
    }
}

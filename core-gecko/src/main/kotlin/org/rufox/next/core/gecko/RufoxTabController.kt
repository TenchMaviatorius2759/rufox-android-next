package org.rufox.next.core.gecko

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.rufox.next.core.model.RufoxDefaults
import org.rufox.next.core.model.RufoxTab
import org.rufox.next.core.model.RufoxTabGroup
import org.rufox.next.core.model.RufoxTabGroupName
import org.rufox.next.core.model.SearchEngineId
import org.rufox.next.core.model.TabPartitionLogic
import org.rufox.next.core.model.RufoxUrlResolver
import java.util.UUID

data class BrowserEngineState(
    val tabs: List<RufoxTab> = emptyList(),
    val groups: List<RufoxTabGroup> = emptyList(),
    val activeTabId: String? = null
) {
    val activeTab: RufoxTab?
        get() = tabs.firstOrNull { it.id == activeTabId }

    val normalTabCount: Int
        get() = TabPartitionLogic.countableNormalTabs(tabs).size
}

class RufoxTabController(
    private val runtime: GeckoRuntime,
    private val onHistoryVisit: (url: String, title: String, contextId: String?) -> Unit
) {
    private val sessions = LinkedHashMap<String, GeckoSession>()
    private val _state = MutableStateFlow(BrowserEngineState())
    val state: StateFlow<BrowserEngineState> = _state.asStateFlow()

    fun getSession(tabId: String?): GeckoSession? = tabId?.let { sessions[it] }

    fun openNewTab(
        url: String,
        isPrivate: Boolean = false,
        contextId: String? = null,
        groupId: String? = null,
        select: Boolean = true
    ): RufoxTab {
        val tabId = UUID.randomUUID().toString()
        val tab = RufoxTab(
            id = tabId,
            url = url,
            title = RufoxUrlResolver.extractHost(url).ifEmpty { "Новая вкладка" },
            isPrivate = isPrivate,
            contextId = if (isPrivate) null else contextId,
            groupId = groupId,
            isSecure = url.startsWith("https://"),
            createdAt = System.currentTimeMillis()
        )
        val session = createAndAttachSession(tab)
        sessions[tabId] = session
        session.open(runtime)
        if (url.isNotBlank() && url != "about:blank") {
            session.loadUri(url)
        }
        _state.update { cur ->
            val nextTabs = cur.tabs + tab
            cur.copy(
                tabs = nextTabs,
                activeTabId = if (select) tabId else cur.activeTabId
            )
        }
        if (select) {
            updateSessionActivity(tabId)
        }
        return tab
    }

    fun selectTab(tabId: String) {
        if (_state.value.tabs.none { it.id == tabId }) return
        _state.update { it.copy(activeTabId = tabId) }
        updateSessionActivity(tabId)
    }

    fun loadInActiveOrNew(
        rawInput: String,
        engine: SearchEngineId,
        isPrivate: Boolean,
        contextId: String?
    ) {
        val resolved = RufoxUrlResolver.resolveInput(rawInput, engine)
        val current = _state.value.activeTab
        if (current != null && current.isPrivate == isPrivate && current.contextId == (if (isPrivate) null else contextId)) {
            sessions[current.id]?.loadUri(resolved)
            updateTab(current.id) { it.copy(url = resolved, isLoading = true) }
        } else {
            openNewTab(url = resolved, isPrivate = isPrivate, contextId = contextId, select = true)
        }
    }

    fun goBack(): Boolean {
        val active = _state.value.activeTab ?: return false
        if (!active.canGoBack) return false
        sessions[active.id]?.goBack()
        return true
    }

    fun goForward() {
        val active = _state.value.activeTab ?: return
        if (active.canGoForward) {
            sessions[active.id]?.goForward()
        }
    }

    fun reloadOrStop() {
        val active = _state.value.activeTab ?: return
        val session = sessions[active.id] ?: return
        if (active.isLoading) {
            session.stop()
        } else {
            session.reload()
        }
    }

    fun toggleDesktopModeForActiveTab(): Boolean {
        val active = _state.value.activeTab ?: return false
        val next = !active.isDesktopMode
        val session = sessions[active.id] ?: return false
        session.settings.userAgentMode = if (next) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        session.settings.viewportMode = if (next) {
            GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        }
        updateTab(active.id) { it.copy(isDesktopMode = next) }
        session.reload()
        return next
    }

    fun swipeAdjacentTab(delta: Int): Boolean {
        val cur = _state.value
        val active = cur.activeTab ?: return false
        val ordered = TabPartitionLogic.orderedSwipeTabs(cur.tabs, cur.groups, active)
        if (ordered.size <= 1) return false
        val index = ordered.indexOfFirst { it.id == active.id }
        val nextIndex = index + delta
        if (nextIndex !in ordered.indices) return false
        selectTab(ordered[nextIndex].id)
        return true
    }

    fun closeTab(tabId: String) {
        val cur = _state.value
        val target = cur.tabs.firstOrNull { it.id == tabId } ?: return
        sessions.remove(tabId)?.close()
        val remaining = cur.tabs.filterNot { it.id == tabId }
        val prunedGroups = TabPartitionLogic.pruneEmptyGroups(remaining, cur.groups)
        val nextActiveId = if (cur.activeTabId == tabId) {
            val samePartition = TabPartitionLogic.tabsInPartition(remaining, target.isPrivate, target.contextId)
            samePartition.lastOrNull()?.id ?: remaining.lastOrNull()?.id
        } else {
            cur.activeTabId
        }
        _state.value = cur.copy(
            tabs = remaining,
            groups = prunedGroups,
            activeTabId = nextActiveId
        )
        updateSessionActivity(nextActiveId)
    }

    fun createGroupFromActiveOrFirst(isPrivate: Boolean, contextId: String?): RufoxTabGroup? {
        val cur = _state.value
        val effectiveContext = if (isPrivate) null else contextId
        val candidates = TabPartitionLogic.tabsInPartition(cur.tabs, isPrivate, effectiveContext)
            .filter { it.groupId == null }
        val targetTab = candidates.firstOrNull { it.id == cur.activeTabId } ?: candidates.firstOrNull() ?: return null
        val existingNames = cur.groups.map { it.title }.toSet()
        val title = RufoxTabGroupName.suggestFromUrls(listOf(targetTab.url), existingNames)
        val color = RufoxDefaults.groupPalette[cur.groups.size % RufoxDefaults.groupPalette.size]
        val group = RufoxTabGroup(
            id = UUID.randomUUID().toString(),
            title = title,
            colorArgb = color,
            isPrivate = isPrivate,
            contextId = effectiveContext
        )
        _state.update { stateNow ->
            stateNow.copy(
                tabs = stateNow.tabs.map { if (it.id == targetTab.id) it.copy(groupId = group.id) else it },
                groups = stateNow.groups + group
            )
        }
        return group
    }

    fun addTabToGroup(tabId: String, groupId: String) {
        _state.update { cur ->
            val updatedTabs = cur.tabs.map { if (it.id == tabId) it.copy(groupId = groupId) else it }
            cur.copy(tabs = updatedTabs, groups = TabPartitionLogic.pruneEmptyGroups(updatedTabs, cur.groups))
        }
    }

    fun renameGroup(groupId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        _state.update { cur ->
            cur.copy(groups = cur.groups.map { if (it.id == groupId) it.copy(title = clean) else it })
        }
    }

    fun toggleGroupCollapsed(groupId: String) {
        _state.update { cur ->
            cur.copy(groups = cur.groups.map { if (it.id == groupId) it.copy(isCollapsed = !it.isCollapsed) else it })
        }
    }

    fun ungroup(groupId: String) {
        _state.update { cur ->
            val nextTabs = cur.tabs.map { if (it.groupId == groupId) it.copy(groupId = null) else it }
            cur.copy(tabs = nextTabs, groups = cur.groups.filterNot { it.id == groupId })
        }
    }

    fun deleteGroupAndTabs(groupId: String) {
        val cur = _state.value
        val toRemove = cur.tabs.filter { it.groupId == groupId }.map { it.id }.toSet()
        toRemove.forEach { id -> sessions.remove(id)?.close() }
        val remaining = cur.tabs.filterNot { it.id in toRemove }
        val nextActive = if (cur.activeTabId in toRemove) remaining.lastOrNull()?.id else cur.activeTabId
        _state.value = cur.copy(
            tabs = remaining,
            groups = TabPartitionLogic.pruneEmptyGroups(remaining, cur.groups.filterNot { it.id == groupId }),
            activeTabId = nextActive
        )
        updateSessionActivity(nextActive)
    }

    fun closeAllPrivateTabs() {
        val cur = _state.value
        val privateIds = cur.tabs.filter { it.isPrivate }.map { it.id }.toSet()
        privateIds.forEach { sessions.remove(it)?.close() }
        val remaining = cur.tabs.filterNot { it.isPrivate }
        val nextActive = if (cur.activeTabId in privateIds) remaining.lastOrNull()?.id else cur.activeTabId
        _state.value = cur.copy(
            tabs = remaining,
            groups = cur.groups.filterNot { it.isPrivate },
            activeTabId = nextActive
        )
        updateSessionActivity(nextActive)
    }

    fun releaseAll() {
        sessions.values.forEach { it.close() }
        sessions.clear()
    }

    private fun updateSessionActivity(activeId: String?) {
        sessions.forEach { (id, session) ->
            session.setActive(id == activeId)
        }
    }

    private fun updateTab(tabId: String, transform: (RufoxTab) -> RufoxTab) {
        _state.update { cur ->
            cur.copy(tabs = cur.tabs.map { if (it.id == tabId) transform(it) else it })
        }
    }

    private fun createAndAttachSession(tab: RufoxTab): GeckoSession {
        val settingsBuilder = GeckoSessionSettings.Builder()
            .usePrivateMode(tab.isPrivate)
            .useTrackingProtection(true)
            .userAgentMode(
                if (tab.isDesktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .viewportMode(
                if (tab.isDesktopMode) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
            )
        if (!tab.isPrivate && !tab.contextId.isNullOrBlank()) {
            settingsBuilder.contextId(tab.contextId)
        }
        val session = GeckoSession(settingsBuilder.build())
        val tabId = tab.id

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                updateTab(tabId) { it.copy(url = url, isLoading = true, progress = 10) }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                updateTab(tabId) { it.copy(isLoading = false, progress = if (success) 100 else 0) }
                val latest = _state.value.tabs.firstOrNull { it.id == tabId }
                if (latest != null && !latest.isPrivate && success) {
                    onHistoryVisit(latest.url, latest.title, latest.contextId)
                }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                updateTab(tabId) { it.copy(progress = progress, isLoading = progress in 1..99) }
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) {
                updateTab(tabId) { it.copy(isSecure = securityInfo.isSecure) }
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) {
                    updateTab(tabId) { it.copy(title = title) }
                }
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (!url.isNullOrBlank()) {
                    updateTab(tabId) { current ->
                        val fallbackTitle = RufoxUrlResolver.extractHost(url).ifEmpty { current.title }
                        current.copy(
                            url = url,
                            title = if (current.title == "Новая вкладка") fallbackTitle else current.title
                        )
                    }
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                updateTab(tabId) { it.copy(canGoBack = canGoBack) }
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                updateTab(tabId) { it.copy(canGoForward = canGoForward) }
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession> {
                val parent = _state.value.tabs.firstOrNull { it.id == tabId }
                val child = openNewTab(
                    url = uri,
                    isPrivate = parent?.isPrivate ?: false,
                    contextId = parent?.contextId,
                    groupId = parent?.groupId,
                    select = true
                )
                return GeckoResult.fromValue(requireNotNull(sessions[child.id]))
            }
        }

        return session
    }
}

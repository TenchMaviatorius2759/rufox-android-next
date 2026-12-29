package org.rufox.next.core.gecko

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.Image as GeckoImage
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import org.mozilla.geckoview.WebResponse
import org.rufox.next.core.model.ExtensionMetaRecord
import org.rufox.next.core.model.InstalledExtensionInfo
import org.rufox.next.core.model.PendingExtensionInstallPrompt
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class ActiveExtensionPopup(
    val extensionId: String,
    val title: String,
    val optionsPageUrl: String?,
    val session: GeckoSession
)

interface RufoxExtensionTabBridge {
    fun isInPrivateBrowsing(): Boolean
    fun getAllOpenSessions(): List<Pair<String, GeckoSession>>
    fun ensureActiveWebTabMarked()
    fun createOpenedPopupSession(isPrivate: Boolean, onCloseRequest: () -> Unit): GeckoSession
    fun createUnopenedExtensionTab(url: String, select: Boolean, isPrivate: Boolean): GeckoSession
    fun selectTabById(tabId: String)
    fun closeTabById(tabId: String): Boolean
    fun onExtensionRequestsBrowserRoute()
    fun onOpenOptionsPageUrl(url: String)
    fun onExtensionDownloadReady(
        request: PendingDownloadRequest,
        onFinished: (completed: Boolean, totalBytes: Long, fileName: String, mimeType: String) -> Unit
    )
}

object RufoxWebExtensionManager {
    private val builtInExtensionIds: Set<String> = setOf(
        "ultimadark@rufox",
        "darkreader@rufox",
        "chromedark@rufox",
        "bgmedia@rufox",
        "cookies@rufox",
        "translate@rufox"
    )
    private val extensions = ConcurrentHashMap<String, WebExtension>()
    private val defaultBrowserActions = ConcurrentHashMap<String, WebExtension.Action>()
    private val defaultPageActions = ConcurrentHashMap<String, WebExtension.Action>()
    private val tabBrowserActions = ConcurrentHashMap<String, ConcurrentHashMap<String, WebExtension.Action>>()
    private val tabPageActions = ConcurrentHashMap<String, ConcurrentHashMap<String, WebExtension.Action>>()

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    private val _activePopup = MutableStateFlow<ActiveExtensionPopup?>(null)
    val activePopup: StateFlow<ActiveExtensionPopup?> = _activePopup.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val nextExtDownloadId = AtomicInteger(1000)

    @Volatile
    private var boundRuntime: GeckoRuntime? = null

    @Volatile
    private var tabBridge: RufoxExtensionTabBridge? = null

    @Volatile
    private var installPromptCallback: ((PendingExtensionInstallPrompt) -> Unit)? = null

    @Volatile
    private var statusCallback: ((String) -> Unit)? = null

    @Volatile
    private var iconReadyCallback: ((String, Bitmap) -> Unit)? = null

    @Volatile
    private var iconClearCallback: ((String) -> Unit)? = null

    fun initialize(
        runtime: GeckoRuntime,
        bridge: RufoxExtensionTabBridge,
        onInstallPrompt: (PendingExtensionInstallPrompt) -> Unit,
        onStatusMessage: (String) -> Unit = {},
        onIconReady: (key: String, bitmap: Bitmap) -> Unit = { _, _ -> },
        onIconClear: (extensionId: String) -> Unit = {}
    ) {
        tabBridge = bridge
        installPromptCallback = onInstallPrompt
        statusCallback = onStatusMessage
        iconReadyCallback = onIconReady
        iconClearCallback = onIconClear

        val firstBind = boundRuntime !== runtime
        boundRuntime = runtime

        runtime.webExtensionController.setPromptDelegate(object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                decodeExtensionImage("${extension.id}:meta", extension.metaData.icon)
                val allPerms = (permissions.toList() + origins.toList()).distinct()
                installPromptCallback?.invoke(
                    PendingExtensionInstallPrompt(
                        id = extension.id,
                        name = extension.metaData.name ?: extension.id,
                        version = extension.metaData.version,
                        permissions = allPerms,
                        downloadUrl = extension.metaData.downloadUrl,
                        isOptional = false,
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
                ) ?: result.complete(WebExtension.PermissionPromptResponse(false, false, false))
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

            override fun onOptionalPrompt(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>
            ): GeckoResult<AllowOrDeny> {
                val result = GeckoResult<AllowOrDeny>()
                val allPerms = (permissions.toList() + origins.toList()).distinct()
                installPromptCallback?.invoke(
                    PendingExtensionInstallPrompt(
                        id = extension.id,
                        name = extension.metaData.name ?: extension.id,
                        version = extension.metaData.version,
                        permissions = allPerms,
                        downloadUrl = extension.metaData.downloadUrl,
                        isOptional = true,
                        onRespond = { allow, _ ->
                            result.complete(if (allow) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
                        }
                    )
                ) ?: result.complete(AllowOrDeny.DENY)
                return result
            }
        })

        runtime.webExtensionController.setAddonManagerDelegate(object : WebExtensionController.AddonManagerDelegate {
            override fun onInstalled(extension: WebExtension) {
                if (isUserExtension(extension)) {
                    registerUserExtension(extension)
                    bumpRevision()
                }
            }

            override fun onReady(extension: WebExtension) {
                if (isUserExtension(extension)) {
                    registerUserExtension(extension)
                    bumpRevision()
                }
            }

            override fun onEnabled(extension: WebExtension) {
                if (isUserExtension(extension)) {
                    registerUserExtension(extension)
                    bumpRevision()
                }
            }

            override fun onDisabled(extension: WebExtension) {
                if (isUserExtension(extension)) {
                    extensions[extension.id] = extension
                    if (_activePopup.value?.extensionId == extension.id) {
                        closePopup()
                    }
                    bumpRevision()
                }
            }

            override fun onUninstalled(extension: WebExtension) {
                extensions.remove(extension.id)
                defaultBrowserActions.remove(extension.id)
                defaultPageActions.remove(extension.id)
                tabBrowserActions.values.forEach { it.remove(extension.id) }
                tabPageActions.values.forEach { it.remove(extension.id) }
                iconClearCallback?.invoke(extension.id)
                if (_activePopup.value?.extensionId == extension.id) {
                    closePopup()
                }
                bumpRevision()
            }

            override fun onOptionalPermissionsChanged(extension: WebExtension) {
                if (isUserExtension(extension)) {
                    registerUserExtension(extension)
                    bumpRevision()
                }
            }

            override fun onInstallationFailed(
                extension: WebExtension?,
                installException: WebExtension.InstallException
            ) {
                val label = extension?.metaData?.name ?: installException.extensionName ?: "расширение"
                statusCallback?.invoke("Не удалось установить $label (код ${installException.code})")
            }
        })

        runtime.webExtensionController.setExtensionProcessDelegate(object : WebExtensionController.ExtensionProcessDelegate {
            override fun onDisabledProcessSpawning() {
                runCatching { runtime.webExtensionController.enableExtensionProcessSpawning() }
            }
        })

        runtime.webExtensionController.setDebuggerDelegate(object : WebExtensionController.DebuggerDelegate {
            override fun onExtensionListUpdated() {
                syncInstalledList(runtime)
            }
        })

        if (firstBind || extensions.isEmpty()) {
            syncInstalledList(runtime)
        } else {
            bridge.getAllOpenSessions().forEach { (tabId, session) ->
                attachSessionDelegates(session, tabId)
            }
        }
    }

    fun syncInstalledList(runtime: GeckoRuntime, onDone: (() -> Unit)? = null) {
        runtime.webExtensionController.list().accept(
            { list ->
                val userExtensions = list.orEmpty().filter { isUserExtension(it) }
                val liveIds = userExtensions.map { it.id }.toSet()
                extensions.keys.retainAll(liveIds)
                defaultBrowserActions.keys.retainAll(liveIds)
                defaultPageActions.keys.retainAll(liveIds)
                userExtensions.forEach { registerUserExtension(it) }
                bumpRevision()
                onDone?.invoke()
            },
            {
                onDone?.invoke()
            }
        )
    }

    fun attachSessionDelegates(session: GeckoSession, tabId: String) {
        extensions.values.forEach { ext ->
            attachSessionDelegatesForExtension(ext, session, tabId)
        }
    }

    fun detachSession(tabId: String) {
        tabBrowserActions.remove(tabId)
        tabPageActions.remove(tabId)
    }

    fun closePopup() {
        val current = _activePopup.value ?: return
        _activePopup.value = null
        runCatching { current.session.close() }
        tabBridge?.ensureActiveWebTabMarked()
    }

    fun snapshotInstalledExtensions(
        metaRecords: List<ExtensionMetaRecord>,
        activeTabId: String?
    ): List<InstalledExtensionInfo> {
        val metaById = metaRecords.associateBy { it.id }
        return extensions.values
            .filter { isUserExtension(it) }
            .map { mapExtensionInfo(it, metaById, activeTabId) }
            .sortedBy { it.name.lowercase() }
    }

    fun triggerExtensionAction(extensionId: String, activeTabId: String?): Boolean {
        tabBridge?.ensureActiveWebTabMarked()
        val action = resolveEffectiveAction(extensionId, activeTabId) ?: return false
        action.click()
        return true
    }

    fun setExtensionEnabledById(
        runtime: GeckoRuntime,
        extensionId: String,
        enabled: Boolean,
        onDone: () -> Unit
    ) {
        val target = extensions[extensionId]
        if (target != null) {
            val call = if (enabled) {
                runtime.webExtensionController.enable(target, WebExtensionController.EnableSource.USER)
            } else {
                runtime.webExtensionController.disable(target, WebExtensionController.EnableSource.USER)
            }
            call.accept(
                { updated ->
                    if (updated != null && isUserExtension(updated)) {
                        registerUserExtension(updated)
                    }
                    bumpRevision()
                    onDone()
                },
                { onDone() }
            )
            return
        }
        syncInstalledList(runtime) {
            val fresh = extensions[extensionId]
            if (fresh != null) {
                setExtensionEnabledById(runtime, extensionId, enabled, onDone)
            } else {
                onDone()
            }
        }
    }

    fun setExtensionAllowedInPrivateBrowsing(
        runtime: GeckoRuntime,
        extensionId: String,
        allowed: Boolean,
        onDone: () -> Unit
    ) {
        val target = extensions[extensionId]
        if (target != null) {
            runtime.webExtensionController.setAllowedInPrivateBrowsing(target, allowed).accept(
                { updated ->
                    if (updated != null && isUserExtension(updated)) {
                        registerUserExtension(updated)
                    }
                    bumpRevision()
                    onDone()
                },
                { onDone() }
            )
            return
        }
        syncInstalledList(runtime) {
            val fresh = extensions[extensionId]
            if (fresh != null) {
                setExtensionAllowedInPrivateBrowsing(runtime, extensionId, allowed, onDone)
            } else {
                onDone()
            }
        }
    }

    fun uninstallExtensionById(
        runtime: GeckoRuntime,
        extensionId: String,
        onDone: () -> Unit
    ) {
        val target = extensions[extensionId]
        if (_activePopup.value?.extensionId == extensionId) {
            closePopup()
        }
        if (target != null) {
            runtime.webExtensionController.uninstall(target).accept(
                {
                    extensions.remove(extensionId)
                    defaultBrowserActions.remove(extensionId)
                    defaultPageActions.remove(extensionId)
                    tabBrowserActions.values.forEach { it.remove(extensionId) }
                    tabPageActions.values.forEach { it.remove(extensionId) }
                    iconClearCallback?.invoke(extensionId)
                    bumpRevision()
                    onDone()
                },
                { onDone() }
            )
            return
        }
        runtime.webExtensionController.list().accept(
            { list ->
                val fresh = list.orEmpty().firstOrNull { it.id == extensionId }
                if (fresh != null) {
                    runtime.webExtensionController.uninstall(fresh).accept(
                        {
                            extensions.remove(extensionId)
                            bumpRevision()
                            onDone()
                        },
                        { onDone() }
                    )
                } else {
                    onDone()
                }
            },
            { onDone() }
        )
    }

    fun updateExtensionById(
        runtime: GeckoRuntime,
        extensionId: String,
        onDone: (updatedVersion: String?) -> Unit
    ) {
        val target = extensions[extensionId]
        if (target == null) {
            onDone(null)
            return
        }
        runtime.webExtensionController.update(target).accept(
            { updated ->
                if (updated != null && isUserExtension(updated)) {
                    registerUserExtension(updated)
                    bumpRevision()
                    onDone(updated.metaData.version)
                } else {
                    onDone(null)
                }
            },
            { onDone(null) }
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
                    if (isUserExtension(ext)) {
                        registerUserExtension(ext)
                        bumpRevision()
                    }
                    onSuccess(mapExtensionInfo(ext, emptyMap(), null))
                } else {
                    onError("Не удалось установить расширение")
                }
            },
            { err ->
                onError(err?.localizedMessage ?: "Ошибка установки расширения")
            }
        )
    }

    private fun isUserExtension(ext: WebExtension): Boolean {
        return !ext.isBuiltIn && ext.id !in builtInExtensionIds
    }

    private fun decodeExtensionImage(key: String, image: GeckoImage?) {
        if (image == null) return
        runCatching {
            image.getBitmap(96).accept(
                { bmp ->
                    if (bmp != null && !bmp.isRecycled) {
                        iconReadyCallback?.invoke(key, bmp)
                    }
                },
                {}
            )
        }
    }

    private fun registerUserExtension(ext: WebExtension) {
        extensions[ext.id] = ext
        decodeExtensionImage("${ext.id}:meta", ext.metaData.icon)

        ext.setActionDelegate(object : WebExtension.ActionDelegate {
            override fun onBrowserAction(
                extension: WebExtension,
                session: GeckoSession?,
                action: WebExtension.Action
            ) {
                decodeExtensionImage("${extension.id}:action", action.icon)
                val prev = defaultBrowserActions.put(extension.id, action)
                if (prev == null || prev.badgeText != action.badgeText || prev.enabled != action.enabled) {
                    bumpRevision()
                }
            }

            override fun onPageAction(
                extension: WebExtension,
                session: GeckoSession?,
                action: WebExtension.Action
            ) {
                decodeExtensionImage("${extension.id}:action", action.icon)
                val prev = defaultPageActions.put(extension.id, action)
                if (prev == null || prev.badgeText != action.badgeText || prev.enabled != action.enabled) {
                    bumpRevision()
                }
            }

            override fun onTogglePopup(
                extension: WebExtension,
                action: WebExtension.Action
            ): GeckoResult<GeckoSession>? {
                return openPopupForExtension(extension, isToggle = true)
            }

            override fun onOpenPopup(
                extension: WebExtension,
                action: WebExtension.Action
            ): GeckoResult<GeckoSession>? {
                return openPopupForExtension(extension, isToggle = false)
            }
        })

        ext.setTabDelegate(object : WebExtension.TabDelegate {
            override fun onNewTab(
                source: WebExtension,
                createDetails: WebExtension.CreateTabDetails
            ): GeckoResult<GeckoSession>? {
                val bridge = tabBridge ?: return null
                val inPrivate = bridge.isInPrivateBrowsing()
                if (inPrivate && !source.metaData.allowedInPrivateBrowsing) {
                    return null
                }
                val targetUrl = createDetails.url?.takeIf { it.isNotBlank() } ?: "about:blank"
                val select = createDetails.active ?: true
                if (select) {
                    closePopup()
                }
                val unopened = bridge.createUnopenedExtensionTab(targetUrl, select, inPrivate)
                if (select) {
                    bridge.onExtensionRequestsBrowserRoute()
                }
                return GeckoResult.fromValue(unopened)
            }

            override fun onOpenOptionsPage(source: WebExtension) {
                val optUrl = source.metaData.optionsPageUrl
                if (!optUrl.isNullOrBlank()) {
                    closePopup()
                    tabBridge?.onOpenOptionsPageUrl(optUrl)
                }
            }
        })

        ext.setDownloadDelegate(object : WebExtension.DownloadDelegate {
            override fun onDownload(
                source: WebExtension,
                request: WebExtension.DownloadRequest
            ): GeckoResult<WebExtension.DownloadInitData>? {
                val rt = boundRuntime ?: return null
                val bridge = tabBridge ?: return null
                val uri = request.request.uri
                val lowerUri = uri.trim().lowercase(Locale.ROOT)
                val allowed = lowerUri.startsWith("http://") ||
                    lowerUri.startsWith("https://") ||
                    lowerUri.startsWith("blob:") ||
                    lowerUri.startsWith("data:")
                if (!allowed) return null
                val extDownload = runCatching {
                    rt.webExtensionController.createDownload(nextExtDownloadId.getAndIncrement())
                }.getOrNull() ?: return null
                val startTime = System.currentTimeMillis()
                val requestedName = request.filename
                    ?.replace('\\', '/')
                    ?.substringAfterLast('/')
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                val initialName = requestedName ?: guessFileNameFromUri(uri, "application/octet-stream", "extension-export")
                val initInfo = buildExtensionDownloadInfo(
                    fileName = initialName,
                    mimeType = "application/octet-stream",
                    bytesReceived = 0L,
                    totalBytes = -1L,
                    startTime = startTime,
                    endTime = null,
                    state = WebExtension.Download.STATE_IN_PROGRESS,
                    errorCode = null,
                    fileExists = false
                )

                fun markInterrupted(errorCode: Int) {
                    mainHandler.post {
                        runCatching {
                            extDownload.update(
                                buildExtensionDownloadInfo(
                                    fileName = initialName,
                                    mimeType = "application/octet-stream",
                                    bytesReceived = 0L,
                                    totalBytes = -1L,
                                    startTime = startTime,
                                    endTime = System.currentTimeMillis(),
                                    state = WebExtension.Download.STATE_INTERRUPTED,
                                    errorCode = errorCode,
                                    fileExists = false
                                )
                            )
                        }
                    }
                }

                runCatching {
                    GeckoWebExecutor(rt).fetch(request.request, request.downloadFlags).accept(
                        { resp ->
                            if (resp == null) {
                                markInterrupted(WebExtension.Download.INTERRUPT_REASON_NETWORK_FAILED)
                                return@accept
                            }
                            if (!request.allowHttpErrors && resp.statusCode >= 400 &&
                                (lowerUri.startsWith("http://") || lowerUri.startsWith("https://"))
                            ) {
                                runCatching { resp.body?.close() }
                                markInterrupted(WebExtension.Download.INTERRUPT_REASON_SERVER_FAILED)
                                return@accept
                            }
                            val mime = resp.headers.entries
                                .firstOrNull { it.key.equals("content-type", ignoreCase = true) }
                                ?.value
                                ?.substringBefore(';')
                                ?.trim()
                                ?.lowercase(Locale.ROOT)
                                ?: "application/octet-stream"
                            val contentLength = resp.headers.entries
                                .firstOrNull { it.key.equals("content-length", ignoreCase = true) }
                                ?.value
                                ?.toLongOrNull()
                                ?: -1L
                            val finalName = requestedName ?: extractWebResponseFileName(resp, mime, "extension-export")
                            val pending = PendingDownloadRequest(
                                url = resp.uri.ifBlank { uri },
                                fileName = finalName,
                                mimeType = mime,
                                totalBytes = contentLength,
                                body = resp.body,
                                skipConfirmation = !request.saveAs
                            )
                            bridge.onExtensionDownloadReady(pending) { completed, savedBytes, savedName, savedMime ->
                                mainHandler.post {
                                    runCatching {
                                        extDownload.update(
                                            buildExtensionDownloadInfo(
                                                fileName = savedName.ifBlank { finalName },
                                                mimeType = savedMime.ifBlank { mime },
                                                bytesReceived = savedBytes,
                                                totalBytes = savedBytes,
                                                startTime = startTime,
                                                endTime = System.currentTimeMillis(),
                                                state = if (completed) {
                                                    WebExtension.Download.STATE_COMPLETE
                                                } else {
                                                    WebExtension.Download.STATE_INTERRUPTED
                                                },
                                                errorCode = if (completed) {
                                                    null
                                                } else {
                                                    WebExtension.Download.INTERRUPT_REASON_FILE_FAILED
                                                },
                                                fileExists = completed
                                            )
                                        )
                                    }
                                }
                            }
                        },
                        {
                            markInterrupted(WebExtension.Download.INTERRUPT_REASON_NETWORK_FAILED)
                        }
                    )
                }.onFailure {
                    markInterrupted(WebExtension.Download.INTERRUPT_REASON_NETWORK_INVALID_REQUEST)
                }

                return GeckoResult.fromValue(WebExtension.DownloadInitData(extDownload, initInfo))
            }
        })

        tabBridge?.getAllOpenSessions()?.forEach { (tabId, session) ->
            attachSessionDelegatesForExtension(ext, session, tabId)
        }
        tabBridge?.ensureActiveWebTabMarked()
    }

    private fun openPopupForExtension(
        extension: WebExtension,
        isToggle: Boolean
    ): GeckoResult<GeckoSession>? {
        val bridge = tabBridge ?: return null
        val existing = _activePopup.value
        if (isToggle && existing != null && existing.extensionId == extension.id) {
            closePopup()
            return null
        }
        closePopup()
        val isPrivate = bridge.isInPrivateBrowsing() && extension.metaData.allowedInPrivateBrowsing
        bridge.ensureActiveWebTabMarked()
        val popupSession = bridge.createOpenedPopupSession(
            isPrivate = isPrivate,
            onCloseRequest = { closePopup() }
        )
        _activePopup.value = ActiveExtensionPopup(
            extensionId = extension.id,
            title = extension.metaData.name ?: extension.id,
            optionsPageUrl = extension.metaData.optionsPageUrl,
            session = popupSession
        )
        return GeckoResult.fromValue(popupSession)
    }

    private fun attachSessionDelegatesForExtension(
        ext: WebExtension,
        session: GeckoSession,
        tabId: String
    ) {
        val controller = session.webExtensionController
        if (controller.getActionDelegate(ext) == null) {
            controller.setActionDelegate(ext, object : WebExtension.ActionDelegate {
                override fun onBrowserAction(
                    extension: WebExtension,
                    geckoSession: GeckoSession?,
                    action: WebExtension.Action
                ) {
                    decodeExtensionImage("${extension.id}:tab:$tabId", action.icon)
                    val map = tabBrowserActions.getOrPut(tabId) { ConcurrentHashMap() }
                    val prev = map.put(extension.id, action)
                    if (prev == null || prev.badgeText != action.badgeText || prev.enabled != action.enabled) {
                        bumpRevision()
                    }
                }

                override fun onPageAction(
                    extension: WebExtension,
                    geckoSession: GeckoSession?,
                    action: WebExtension.Action
                ) {
                    decodeExtensionImage("${extension.id}:tab:$tabId", action.icon)
                    val map = tabPageActions.getOrPut(tabId) { ConcurrentHashMap() }
                    val prev = map.put(extension.id, action)
                    if (prev == null || prev.badgeText != action.badgeText || prev.enabled != action.enabled) {
                        bumpRevision()
                    }
                }

                override fun onTogglePopup(
                    extension: WebExtension,
                    action: WebExtension.Action
                ): GeckoResult<GeckoSession>? {
                    return openPopupForExtension(extension, isToggle = true)
                }

                override fun onOpenPopup(
                    extension: WebExtension,
                    action: WebExtension.Action
                ): GeckoResult<GeckoSession>? {
                    return openPopupForExtension(extension, isToggle = false)
                }
            })
        }

        if (controller.getTabDelegate(ext) == null) {
            controller.setTabDelegate(ext, object : WebExtension.SessionTabDelegate {
                override fun onUpdateTab(
                    extension: WebExtension,
                    geckoSession: GeckoSession,
                    details: WebExtension.UpdateTabDetails
                ): GeckoResult<AllowOrDeny> {
                    if (details.active == true) {
                        closePopup()
                        tabBridge?.selectTabById(tabId)
                    }
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                }

                override fun onCloseTab(
                    source: WebExtension?,
                    geckoSession: GeckoSession
                ): GeckoResult<AllowOrDeny> {
                    val closed = tabBridge?.closeTabById(tabId) ?: false
                    return GeckoResult.fromValue(if (closed) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
                }
            })
        }
    }

    private fun resolveEffectiveAction(extensionId: String, activeTabId: String?): WebExtension.Action? {
        val tabBrowser = activeTabId?.let { tabBrowserActions[it]?.get(extensionId) }
        val defBrowser = defaultBrowserActions[extensionId]
        val mergedBrowser = when {
            tabBrowser != null && defBrowser != null -> tabBrowser.withDefault(defBrowser)
            tabBrowser != null -> tabBrowser
            else -> defBrowser
        }
        if (mergedBrowser != null) return mergedBrowser

        val tabPage = activeTabId?.let { tabPageActions[it]?.get(extensionId) }
        val defPage = defaultPageActions[extensionId]
        return when {
            tabPage != null && defPage != null -> tabPage.withDefault(defPage)
            tabPage != null -> tabPage
            else -> defPage
        }
    }

    private fun mapExtensionInfo(
        ext: WebExtension,
        metaById: Map<String, ExtensionMetaRecord>,
        activeTabId: String?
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
        val effectiveAction = resolveEffectiveAction(ext.id, activeTabId)
        val badge = effectiveAction?.badgeText?.takeIf { it.isNotBlank() }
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
            badgeText = badge,
            hasAction = effectiveAction != null
        )
    }

    private fun buildExtensionDownloadInfo(
        fileName: String,
        mimeType: String,
        bytesReceived: Long,
        totalBytes: Long,
        startTime: Long,
        endTime: Long?,
        state: Int,
        errorCode: Int?,
        fileExists: Boolean
    ): WebExtension.Download.Info {
        return object : WebExtension.Download.Info {
            override fun bytesReceived(): Long = bytesReceived
            override fun canResume(): Boolean = false
            override fun endTime(): Long? = endTime
            override fun error(): Int? = errorCode
            override fun estimatedEndTime(): Long? = endTime
            override fun fileExists(): Boolean = fileExists
            override fun filename(): String = fileName
            override fun fileSize(): Long = totalBytes
            override fun mime(): String = mimeType
            override fun paused(): Boolean = false
            override fun referrer(): String = ""
            override fun startTime(): Long = startTime
            override fun state(): Int = state
            override fun totalBytes(): Long = totalBytes
        }
    }

    private fun bumpRevision() {
        _revision.update { it + 1 }
    }
}

internal fun extractWebResponseFileName(
    response: WebResponse,
    mimeType: String,
    defaultPrefix: String = "download"
): String {
    val disposition = response.headers.entries
        .firstOrNull { it.key.equals("content-disposition", ignoreCase = true) }
        ?.value
    if (!disposition.isNullOrBlank()) {
        val utf8Match = Regex("filename\\*=UTF-8''([^;\\s]+)", RegexOption.IGNORE_CASE).find(disposition)
        if (utf8Match != null) {
            val decoded = runCatching {
                URLDecoder.decode(utf8Match.groupValues[1], StandardCharsets.UTF_8.name())
            }.getOrNull()
            if (!decoded.isNullOrBlank()) return decoded
        }
        val quotedMatch = Regex("filename=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(disposition)
        if (quotedMatch != null && quotedMatch.groupValues[1].isNotBlank()) {
            return quotedMatch.groupValues[1]
        }
        val plainMatch = Regex("filename=([^;\\s]+)", RegexOption.IGNORE_CASE).find(disposition)
        if (plainMatch != null && plainMatch.groupValues[1].isNotBlank()) {
            return plainMatch.groupValues[1]
        }
    }
    return guessFileNameFromUri(response.uri, mimeType, defaultPrefix)
}

internal fun guessFileNameFromUri(
    uri: String,
    mimeType: String,
    defaultPrefix: String = "download"
): String {
    val pathSegment = runCatching {
        val path = URI(uri).path.orEmpty()
        URLDecoder.decode(path.substringAfterLast('/'), StandardCharsets.UTF_8.name())
    }.getOrNull()
    if (!pathSegment.isNullOrBlank() && pathSegment.contains('.')) {
        return pathSegment
    }
    val ext = when {
        mimeType.contains("json") -> "json"
        mimeType.contains("plain") || mimeType.contains("text") -> "txt"
        mimeType.contains("html") -> "html"
        mimeType.contains("pdf") -> "pdf"
        mimeType.contains("zip") -> "zip"
        mimeType.contains("png") -> "png"
        mimeType.contains("jpeg") -> "jpg"
        else -> "bin"
    }
    return "${defaultPrefix}_${System.currentTimeMillis()}.$ext"
}

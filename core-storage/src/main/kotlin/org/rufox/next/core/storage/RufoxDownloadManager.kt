package org.rufox.next.core.storage

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Base64
import android.webkit.MimeTypeMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.rufox.next.core.model.DownloadConfig
import org.rufox.next.core.model.DownloadStatus
import org.rufox.next.core.model.RufoxDownloadClassifier
import org.rufox.next.core.model.RufoxDownloadItem
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class RufoxDownloadManager(
    private val context: Context,
    private val repository: RufoxPreferencesRepository,
    private val scope: CoroutineScope,
    private val downloadConfigProvider: () -> DownloadConfig = { DownloadConfig() },
    private val onDownloadNotification: (RufoxDownloadItem) -> Unit = {}
) {
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pausedIds = ConcurrentHashMap.newKeySet<String>()
    private val liveItems = ConcurrentHashMap<String, RufoxDownloadItem>()

    fun spoolToCacheFile(url: String, body: InputStream?): File? {
        val dir = File(context.cacheDir, "download_spool").apply { mkdirs() }
        val staleCutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        dir.listFiles()?.forEach { old ->
            if (old.isFile && old.lastModified() < staleCutoff) {
                runCatching { old.delete() }
            }
        }
        val target = File(dir, "spool_${UUID.randomUUID()}.bin")
        return try {
            if (body != null) {
                body.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            if (read > 0) output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                }
                target
            } else if (url.startsWith("data:", ignoreCase = true)) {
                val decoded = decodeDataUri(url) ?: return null
                target.outputStream().use { output ->
                    output.write(decoded)
                    output.flush()
                }
                target
            } else {
                null
            }
        } catch (_: Throwable) {
            runCatching { target.delete() }
            null
        } finally {
            runCatching { body?.close() }
        }
    }

    fun enqueueStreamDownload(
        url: String,
        fileName: String,
        mimeType: String,
        totalBytes: Long,
        body: InputStream?,
        spoolFilePath: String? = null,
        onFinished: ((RufoxDownloadItem) -> Unit)? = null
    ): String {
        val safeMime = resolveEffectiveMimeType(fileName, mimeType)
        val safeName = sanitizeFileName(fileName, safeMime)
        val id = UUID.randomUUID().toString()
        val persistedUrl = persistedUrlForStorage(url, safeMime)
        val initial = RufoxDownloadItem(
            id = id,
            fileName = safeName,
            url = persistedUrl,
            mimeType = safeMime,
            totalBytes = totalBytes,
            downloadedBytes = 0L,
            status = DownloadStatus.IN_PROGRESS,
            createdAt = System.currentTimeMillis(),
            supportsResume = url.startsWith("http://") || url.startsWith("https://")
        )
        startDownloadJob(
            initial = initial,
            sourceUrl = url,
            body = body,
            spoolFilePath = spoolFilePath,
            isResume = false,
            onFinished = onFinished
        )
        return id
    }

    fun pauseDownload(id: String) {
        if (!activeJobs.containsKey(id)) return
        pausedIds.add(id)
        activeJobs.remove(id)?.cancel()
    }

    fun resumeDownload(item: RufoxDownloadItem) {
        if (activeJobs.containsKey(item.id)) return
        pausedIds.remove(item.id)
        if (!item.url.startsWith("http://") && !item.url.startsWith("https://")) {
            val failed = item.copy(status = DownloadStatus.FAILED)
            scope.launch(Dispatchers.IO) {
                repository.upsertDownload(failed)
                onDownloadNotification(failed)
            }
            return
        }
        val resumed = item.copy(status = DownloadStatus.IN_PROGRESS)
        startDownloadJob(
            initial = resumed,
            sourceUrl = resumed.url,
            body = null,
            spoolFilePath = null,
            isResume = true,
            onFinished = null
        )
    }

    fun retryDownload(item: RufoxDownloadItem) {
        pausedIds.remove(item.id)
        activeJobs.remove(item.id)?.cancel()
        scope.launch(Dispatchers.IO) {
            deleteUriSilently(item.contentUri)
            repository.removeDownload(item.id)
        }
        enqueueStreamDownload(
            url = item.url,
            fileName = item.fileName,
            mimeType = item.mimeType,
            totalBytes = item.totalBytes,
            body = null
        )
    }

    fun cancelDownload(id: String) {
        pausedIds.remove(id)
        val running = activeJobs.remove(id)
        if (running != null) {
            running.cancel()
        } else {
            val existing = liveItems.remove(id)
            scope.launch(Dispatchers.IO) {
                if (existing != null) {
                    deleteUriSilently(existing.contentUri)
                    val cancelled = existing.copy(status = DownloadStatus.CANCELLED)
                    repository.upsertDownload(cancelled)
                    onDownloadNotification(cancelled)
                } else {
                    repository.removeDownload(id)
                }
            }
        }
    }

    fun cancelDownloadItem(item: RufoxDownloadItem) {
        pausedIds.remove(item.id)
        val running = activeJobs.remove(item.id)
        if (running != null) {
            running.cancel()
        } else {
            liveItems.remove(item.id)
            scope.launch(Dispatchers.IO) {
                deleteUriSilently(item.contentUri)
                val cancelled = item.copy(status = DownloadStatus.CANCELLED)
                repository.upsertDownload(cancelled)
                onDownloadNotification(cancelled)
            }
        }
    }

    fun deleteDownloads(items: List<RufoxDownloadItem>, deleteFiles: Boolean) {
        if (items.isEmpty()) return
        val ids = items.map { it.id }.toSet()
        items.forEach { item ->
            pausedIds.remove(item.id)
            activeJobs.remove(item.id)?.cancel()
            liveItems.remove(item.id)
        }
        scope.launch(Dispatchers.IO) {
            items.forEach { item ->
                val shouldRemoveFile = deleteFiles ||
                    item.status == DownloadStatus.IN_PROGRESS ||
                    item.status == DownloadStatus.PAUSED
                if (shouldRemoveFile) {
                    deleteUriSilently(item.contentUri)
                }
                onDownloadNotification(item.copy(status = DownloadStatus.CANCELLED))
            }
            repository.removeDownloads(ids)
        }
    }

    suspend fun pruneMissingFiles(items: List<RufoxDownloadItem>): Int = withContext(Dispatchers.IO) {
        val missingIds = mutableSetOf<String>()
        items.forEach { item ->
            if (item.status == DownloadStatus.COMPLETED) {
                val uriStr = item.contentUri
                if (uriStr.isNullOrBlank() || !isContentUriAccessible(uriStr, allowEmpty = item.downloadedBytes <= 0L)) {
                    missingIds.add(item.id)
                }
            }
        }
        if (missingIds.isNotEmpty()) {
            repository.removeDownloads(missingIds)
        }
        missingIds.size
    }

    fun isContentUriAccessible(uriStr: String, allowEmpty: Boolean = true): Boolean {
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                allowEmpty || afd.length != 0L
            } ?: false
        }.getOrDefault(false)
    }

    fun shareDownload(item: RufoxDownloadItem): Boolean {
        val uriStr = item.contentUri ?: return false
        if (!isContentUriAccessible(uriStr, allowEmpty = item.downloadedBytes <= 0L)) {
            scope.launch(Dispatchers.IO) { repository.removeDownload(item.id) }
            return false
        }
        return runCatching {
            val uri = Uri.parse(uriStr)
            val effectiveMime = resolveEffectiveMimeType(item.fileName, item.mimeType)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = effectiveMime
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(item.fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, item.fileName).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
            true
        }.getOrDefault(false)
    }

    fun clearFinishedDownloads(items: List<RufoxDownloadItem>, deleteFiles: Boolean) {
        scope.launch(Dispatchers.IO) {
            if (deleteFiles) {
                items
                    .filter { it.status != DownloadStatus.IN_PROGRESS && it.status != DownloadStatus.PAUSED }
                    .forEach { deleteUriSilently(it.contentUri) }
            }
            repository.clearFinishedDownloads()
        }
    }

    fun openDownload(item: RufoxDownloadItem): Boolean {
        val uriStr = item.contentUri ?: return false
        if (!isContentUriAccessible(uriStr, allowEmpty = item.downloadedBytes <= 0L)) {
            scope.launch(Dispatchers.IO) { repository.removeDownload(item.id) }
            return false
        }
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        val effectiveMime = resolveEffectiveMimeType(item.fileName, item.mimeType)
        val isApk = effectiveMime == "application/vnd.android.package-archive" ||
            RufoxDownloadClassifier.extensionOf(item.fileName) == "apk"

        if (isApk) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return runCatching {
                    context.startActivity(permIntent)
                    true
                }.getOrDefault(false)
            }
            val apkIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                clipData = ClipData.newRawUri(item.fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(apkIntent)
                true
            }.getOrDefault(false)
        }

        val typedIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, effectiveMime)
            clipData = ClipData.newRawUri(item.fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val hasTypedHandler = runCatching {
            context.packageManager.queryIntentActivities(typedIntent, 0).isNotEmpty()
        }.getOrDefault(false)
        if (hasTypedHandler) {
            val launched = runCatching {
                context.startActivity(
                    Intent.createChooser(typedIntent, item.fileName).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                )
                true
            }.getOrDefault(false)
            if (launched) return true
        }

        val wildcardIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "*/*")
            clipData = ClipData.newRawUri(item.fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(
                Intent.createChooser(wildcardIntent, item.fileName).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            )
            true
        }.getOrDefault(false)
    }

    fun handoffExternalManager(url: String, mimeType: String): Boolean {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(parsed, mimeType.substringBefore(';').trim().ifBlank { "*/*" })
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Открыть в менеджере загрузок").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }

    private fun startDownloadJob(
        initial: RufoxDownloadItem,
        sourceUrl: String,
        body: InputStream?,
        spoolFilePath: String?,
        isResume: Boolean,
        onFinished: ((RufoxDownloadItem) -> Unit)?
    ) {
        val id = initial.id
        liveItems[id] = initial
        val job = scope.launch(Dispatchers.IO) {
            repository.upsertDownload(initial)
            onDownloadNotification(initial)

            val spoolFile = spoolFilePath?.takeIf { it.isNotBlank() }?.let(::File)
            var targetUri: Uri? = if (isResume) {
                initial.contentUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
            } else {
                null
            }
            var isMediaStoreTarget = targetUri != null && !DocumentsContract.isDocumentUri(context, targetUri)
            var connection: HttpURLConnection? = null
            var terminalItem: RufoxDownloadItem? = null

            try {
                val resolver = context.contentResolver
                val cfg = downloadConfigProvider()

                if (targetUri == null) {
                    val customTree = cfg.downloadFolderUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    if (customTree != null) {
                        targetUri = runCatching {
                            val docId = DocumentsContract.getTreeDocumentId(customTree)
                            val parentDoc = DocumentsContract.buildDocumentUriUsingTree(customTree, docId)
                            DocumentsContract.createDocument(resolver, parentDoc, initial.mimeType, initial.fileName)
                        }.getOrNull()
                    }

                    if (targetUri == null) {
                        val relPath = resolveRelativeDownloadPath(cfg.downloadFolderPath)
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, initial.fileName)
                            put(MediaStore.Downloads.MIME_TYPE, initial.mimeType)
                            put(MediaStore.Downloads.RELATIVE_PATH, relPath)
                            put(MediaStore.Downloads.IS_PENDING, 1)
                        }
                        targetUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                            ?: error("Не удалось создать файл в Загрузках")
                        isMediaStoreTarget = true
                    }
                }

                val destinationUri: Uri = targetUri
                var startOffset = if (isResume && initial.downloadedBytes > 0L) initial.downloadedBytes else 0L
                var appendMode = false
                var capturedEtag: String? = initial.eTag
                var expectedTotal = initial.totalBytes

                val sourceStream: InputStream = when {
                    spoolFile != null && spoolFile.exists() -> {
                        if (expectedTotal <= 0L) {
                            expectedTotal = spoolFile.length()
                        }
                        spoolFile.inputStream()
                    }
                    body != null -> body
                    sourceUrl.startsWith("data:", ignoreCase = true) -> {
                        val decoded = decodeDataUri(sourceUrl) ?: error("Не удалось декодировать данные")
                        if (expectedTotal <= 0L) {
                            expectedTotal = decoded.size.toLong()
                        }
                        ByteArrayInputStream(decoded)
                    }
                    else -> {
                        val parsedUrl = URL(sourceUrl)
                        require(parsedUrl.protocol.equals("http", ignoreCase = true) || parsedUrl.protocol.equals("https", ignoreCase = true)) {
                            "Повторная загрузка недоступна для этого источника"
                        }
                        var activeConn = (parsedUrl.openConnection() as HttpURLConnection).apply {
                            connectTimeout = 15_000
                            readTimeout = 30_000
                            instanceFollowRedirects = true
                            setRequestProperty("User-Agent", "Mozilla/5.0 (Android; Mobile; rv:162.0) Gecko/162.0 Firefox/162.0")
                            if (startOffset > 0L) {
                                setRequestProperty("Range", "bytes=$startOffset-")
                                if (!initial.eTag.isNullOrBlank()) {
                                    setRequestProperty("If-Range", initial.eTag)
                                }
                            }
                        }
                        connection = activeConn
                        val code = activeConn.responseCode
                        capturedEtag = activeConn.getHeaderField("ETag")?.takeIf { it.isNotBlank() } ?: capturedEtag
                        when (code) {
                            HttpURLConnection.HTTP_PARTIAL -> {
                                appendMode = startOffset > 0L
                                val rangeTotal = parseContentRangeTotal(activeConn.getHeaderField("Content-Range"))
                                if (rangeTotal != null && rangeTotal > 0L) {
                                    expectedTotal = rangeTotal
                                } else if (activeConn.contentLengthLong > 0L) {
                                    expectedTotal = startOffset + activeConn.contentLengthLong
                                }
                            }
                            HttpURLConnection.HTTP_OK -> {
                                appendMode = false
                                startOffset = 0L
                                if (activeConn.contentLengthLong > 0L) {
                                    expectedTotal = activeConn.contentLengthLong
                                }
                            }
                            416 -> {
                                appendMode = false
                                startOffset = 0L
                                activeConn.disconnect()
                                val fresh = (parsedUrl.openConnection() as HttpURLConnection).apply {
                                    connectTimeout = 15_000
                                    readTimeout = 30_000
                                    instanceFollowRedirects = true
                                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android; Mobile; rv:162.0) Gecko/162.0 Firefox/162.0")
                                }
                                connection = fresh
                                activeConn = fresh
                                if (fresh.responseCode !in 200..299) {
                                    error("HTTP ${fresh.responseCode}")
                                }
                                if (fresh.contentLengthLong > 0L) {
                                    expectedTotal = fresh.contentLengthLong
                                }
                                capturedEtag = fresh.getHeaderField("ETag")?.takeIf { it.isNotBlank() } ?: capturedEtag
                            }
                            else -> error("HTTP $code")
                        }
                        activeConn.inputStream ?: error("Пустой поток ответа")
                    }
                }

                var downloaded = startOffset
                var lastReportMs = 0L
                val outputMode = if (appendMode) "wa" else "wt"
                val outStream = resolver.openOutputStream(destinationUri, outputMode)
                    ?: resolver.openOutputStream(destinationUri)
                    ?: error("Не удалось записать файл")

                sourceStream.use { input ->
                    outStream.use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            if (read > 0) {
                                output.write(buffer, 0, read)
                                downloaded += read
                            }
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 250L) {
                                lastReportMs = now
                                val progressItem = initial.copy(
                                    totalBytes = expectedTotal,
                                    downloadedBytes = downloaded,
                                    status = DownloadStatus.IN_PROGRESS,
                                    contentUri = destinationUri.toString(),
                                    eTag = capturedEtag
                                )
                                liveItems[id] = progressItem
                                repository.upsertDownload(progressItem)
                                onDownloadNotification(progressItem)
                            }
                        }
                        output.flush()
                    }
                }

                if (isMediaStoreTarget) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(destinationUri, doneValues, null, null)
                }
                val completedItem = initial.copy(
                    totalBytes = if (expectedTotal > 0L) expectedTotal else downloaded,
                    downloadedBytes = downloaded,
                    status = DownloadStatus.COMPLETED,
                    contentUri = destinationUri.toString(),
                    eTag = capturedEtag
                )
                terminalItem = completedItem
                liveItems.remove(id)
                repository.upsertDownload(completedItem)
                onDownloadNotification(completedItem)
            } catch (cancelled: CancellationException) {
                if (pausedIds.remove(id)) {
                    val latest = liveItems[id] ?: initial
                    val pausedItem = latest.copy(
                        status = DownloadStatus.PAUSED,
                        contentUri = targetUri?.toString() ?: latest.contentUri
                    )
                    terminalItem = pausedItem
                    liveItems[id] = pausedItem
                    withContext(NonCancellable) {
                        repository.upsertDownload(pausedItem)
                        onDownloadNotification(pausedItem)
                    }
                } else {
                    cleanupFailedUri(targetUri, isMediaStoreTarget)
                    val cancelledItem = initial.copy(status = DownloadStatus.CANCELLED)
                    terminalItem = cancelledItem
                    liveItems.remove(id)
                    withContext(NonCancellable) {
                        repository.upsertDownload(cancelledItem)
                        onDownloadNotification(cancelledItem)
                    }
                }
                throw cancelled
            } catch (_: Throwable) {
                if (!isResume) {
                    cleanupFailedUri(targetUri, isMediaStoreTarget)
                }
                val latest = liveItems[id] ?: initial
                val failedItem = latest.copy(
                    status = DownloadStatus.FAILED,
                    contentUri = if (isResume) targetUri?.toString() ?: latest.contentUri else null
                )
                terminalItem = failedItem
                liveItems.remove(id)
                withContext(NonCancellable) {
                    repository.upsertDownload(failedItem)
                    onDownloadNotification(failedItem)
                }
            } finally {
                runCatching { body?.close() }
                runCatching { spoolFile?.delete() }
                runCatching { connection?.disconnect() }
                activeJobs.remove(id)
                val finalResult = terminalItem
                if (finalResult != null && onFinished != null) {
                    runCatching { onFinished(finalResult) }
                }
            }
        }
        activeJobs[id] = job
    }

    private fun persistedUrlForStorage(url: String, mimeType: String): String {
        val lower = url.trim().lowercase(Locale.ROOT)
        return when {
            lower.startsWith("data:") -> "data:$mimeType"
            lower.startsWith("blob:") -> "blob:local"
            else -> url
        }
    }

    private fun decodeDataUri(uri: String): ByteArray? {
        val comma = uri.indexOf(',')
        if (comma < 5) return null
        val meta = uri.substring(5, comma)
        val payload = uri.substring(comma + 1)
        val isBase64 = meta.split(';').any { it.trim().equals("base64", ignoreCase = true) }
        val maxEncoded = if (isBase64) (MAX_DATA_URI_BYTES / 3L) * 4L + 16L else MAX_DATA_URI_BYTES.toLong() * 3L
        if (payload.length.toLong() > maxEncoded) return null
        val bytes = if (isBase64) {
            runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull()
        } else {
            percentDecodeRfc2397(payload)
        } ?: return null
        return if (bytes.size <= MAX_DATA_URI_BYTES) bytes else null
    }

    private fun percentDecodeRfc2397(input: String): ByteArray {
        val out = ByteArrayOutputStream(input.length)
        var i = 0
        val len = input.length
        while (i < len) {
            val ch = input[i]
            if (ch == '%' && i + 2 < len) {
                val hi = Character.digit(input[i + 1], 16)
                val lo = Character.digit(input[i + 2], 16)
                if (hi >= 0 && lo >= 0) {
                    out.write((hi shl 4) or lo)
                    i += 3
                    continue
                }
            }
            val bytes = ch.toString().toByteArray(StandardCharsets.UTF_8)
            out.write(bytes)
            i += 1
        }
        return out.toByteArray()
    }

    private fun parseContentRangeTotal(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val slash = header.lastIndexOf('/')
        if (slash < 0 || slash + 1 >= header.length) return null
        return header.substring(slash + 1).trim().toLongOrNull()
    }

    private fun deleteUriSilently(uriStr: String?) {
        if (uriStr.isNullOrBlank()) return
        val parsed = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return
        runCatching {
            if (DocumentsContract.isDocumentUri(context, parsed)) {
                DocumentsContract.deleteDocument(context.contentResolver, parsed)
            } else {
                context.contentResolver.delete(parsed, null, null)
            }
        }
    }

    private fun cleanupFailedUri(uri: Uri?, isMediaStore: Boolean) {
        if (uri == null) return
        runCatching {
            if (isMediaStore) {
                context.contentResolver.delete(uri, null, null)
            } else {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            }
        }
    }

    private fun resolveRelativeDownloadPath(configuredPath: String): String {
        val prefix = "/storage/emulated/0/"
        val stripped = configuredPath.trim().removePrefix(prefix).trim('/')
        val segments = stripped.split('/').filter { it.isNotEmpty() }
        val hasUnsafeSegment = segments.any { it == "." || it == ".." || it.contains('\\') || it.contains('\u0000') }
        return if (!hasUnsafeSegment && segments.firstOrNull() == Environment.DIRECTORY_DOWNLOADS) {
            segments.joinToString("/")
        } else {
            Environment.DIRECTORY_DOWNLOADS
        }
    }

    private fun sanitizeFileName(raw: String, mimeType: String): String {
        val sb = StringBuilder(raw.length.coerceAtMost(140))
        for (ch in raw) {
            if (sb.length >= 140) break
            val code = ch.code
            val isBidiControl = code in 0x202A..0x202E || code in 0x2066..0x2069 || code == 0x200E || code == 0x200F
            val isControl = code < 0x20 || code == 0x7F
            when {
                isBidiControl || isControl -> continue
                ch == '/' || ch == '\\' || ch == ':' || ch == '*' || ch == '?' || ch == '"' || ch == '<' || ch == '>' || ch == '|' -> sb.append('_')
                else -> sb.append(ch)
            }
        }
        val cleaned = sb.toString()
            .replace("..", "_")
            .trim()
            .trimStart('.')
            .trim()
        if (cleaned.isNotBlank()) return cleaned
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
        return "download_${System.currentTimeMillis()}.$ext"
    }

    companion object {
        private const val MAX_DATA_URI_BYTES = 32 * 1024 * 1024
        fun resolveEffectiveMimeType(fileName: String, rawMime: String?): String {
            val base = RufoxDownloadClassifier.resolveMimeType(fileName, rawMime)
            if (base != "application/octet-stream") return base
            val ext = RufoxDownloadClassifier.extensionOf(fileName)
            if (ext.isNotEmpty()) {
                val fromSystem = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                if (!fromSystem.isNullOrBlank()) return fromSystem
            }
            return base
        }

        fun formatTreeUriToPath(uri: Uri): String {
            val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return uri.toString()
            return if (docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trim('/')
                if (rel.isEmpty()) "/storage/emulated/0" else "/storage/emulated/0/$rel"
            } else {
                "/storage/${docId.replace(':', '/')}"
            }
        }
    }
}

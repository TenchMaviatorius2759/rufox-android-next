package org.rufox.next.core.storage

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.rufox.next.core.model.DownloadConfig
import org.rufox.next.core.model.DownloadStatus
import org.rufox.next.core.model.RufoxDownloadItem
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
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

    fun enqueueStreamDownload(
        url: String,
        fileName: String,
        mimeType: String,
        totalBytes: Long,
        body: InputStream?
    ): String {
        val safeMime = mimeType.substringBefore(';').trim().ifBlank { "application/octet-stream" }
        val safeName = sanitizeFileName(fileName, safeMime)
        val id = UUID.randomUUID().toString()
        val initial = RufoxDownloadItem(
            id = id,
            fileName = safeName,
            url = url,
            mimeType = safeMime,
            totalBytes = totalBytes,
            downloadedBytes = 0L,
            status = DownloadStatus.IN_PROGRESS,
            createdAt = System.currentTimeMillis()
        )
        val job = scope.launch(Dispatchers.IO) {
            repository.upsertDownload(initial)
            onDownloadNotification(initial)
            var targetUri: Uri? = null
            var isMediaStoreTarget = false
            var connection: HttpURLConnection? = null
            try {
                val resolver = context.contentResolver
                val cfg = downloadConfigProvider()
                val customTree = cfg.downloadFolderUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }

                if (customTree != null) {
                    targetUri = runCatching {
                        val docId = DocumentsContract.getTreeDocumentId(customTree)
                        val parentDoc = DocumentsContract.buildDocumentUriUsingTree(customTree, docId)
                        DocumentsContract.createDocument(resolver, parentDoc, safeMime, safeName)
                    }.getOrNull()
                }

                if (targetUri == null) {
                    val relPath = resolveRelativeDownloadPath(cfg.downloadFolderPath)
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                        put(MediaStore.Downloads.MIME_TYPE, safeMime)
                        put(MediaStore.Downloads.RELATIVE_PATH, relPath)
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    targetUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("Не удалось создать файл в Загрузках")
                    isMediaStoreTarget = true
                }

                val destinationUri = targetUri ?: error("Не удалось создать файл")
                val sourceStream: InputStream = body ?: run {
                    require(url.startsWith("http://") || url.startsWith("https://")) {
                        "Повторная загрузка недоступна для этого источника"
                    }
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Mozilla/5.0 (Android; Mobile; rv:162.0) Gecko/162.0 Firefox/162.0")
                    }
                    connection = conn
                    conn.inputStream
                }

                val expectedTotal = if (totalBytes > 0L) {
                    totalBytes
                } else {
                    connection?.contentLengthLong?.takeIf { it > 0L } ?: -1L
                }

                var downloaded = 0L
                var lastReportMs = 0L
                sourceStream.use { input ->
                    resolver.openOutputStream(destinationUri)?.use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 250L) {
                                lastReportMs = now
                                val progressItem = initial.copy(
                                    totalBytes = expectedTotal,
                                    downloadedBytes = downloaded,
                                    status = DownloadStatus.IN_PROGRESS,
                                    contentUri = destinationUri.toString()
                                )
                                repository.upsertDownload(progressItem)
                                onDownloadNotification(progressItem)
                            }
                        }
                        output.flush()
                    } ?: error("Не удалось записать файл")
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
                    contentUri = destinationUri.toString()
                )
                repository.upsertDownload(completedItem)
                onDownloadNotification(completedItem)
            } catch (cancelled: CancellationException) {
                cleanupFailedUri(targetUri, isMediaStoreTarget)
                val cancelledItem = initial.copy(status = DownloadStatus.CANCELLED)
                repository.upsertDownload(cancelledItem)
                onDownloadNotification(cancelledItem)
                throw cancelled
            } catch (_: Throwable) {
                cleanupFailedUri(targetUri, isMediaStoreTarget)
                val failedItem = initial.copy(status = DownloadStatus.FAILED)
                repository.upsertDownload(failedItem)
                onDownloadNotification(failedItem)
            } finally {
                runCatching { body?.close() }
                runCatching { connection?.disconnect() }
                activeJobs.remove(id)
            }
        }
        activeJobs[id] = job
        return id
    }

    fun retryDownload(item: RufoxDownloadItem) {
        scope.launch(Dispatchers.IO) {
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
        activeJobs.remove(id)?.cancel()
    }

    fun deleteDownload(item: RufoxDownloadItem) {
        activeJobs.remove(item.id)?.cancel()
        scope.launch(Dispatchers.IO) {
            val uriStr = item.contentUri
            if (!uriStr.isNullOrBlank()) {
                val parsed = runCatching { Uri.parse(uriStr) }.getOrNull()
                if (parsed != null) {
                    runCatching {
                        if (DocumentsContract.isDocumentUri(context, parsed)) {
                            DocumentsContract.deleteDocument(context.contentResolver, parsed)
                        } else {
                            context.contentResolver.delete(parsed, null, null)
                        }
                    }
                }
            }
            repository.removeDownload(item.id)
        }
    }

    fun openDownload(item: RufoxDownloadItem): Boolean {
        val uriStr = item.contentUri ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(uriStr), item.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, item.fileName).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }

    fun handoffExternalManager(url: String, mimeType: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(url), mimeType.substringBefore(';').trim().ifBlank { "*/*" })
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Открыть в менеджере загрузок").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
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
        return if (stripped.startsWith(Environment.DIRECTORY_DOWNLOADS)) {
            stripped
        } else {
            Environment.DIRECTORY_DOWNLOADS
        }
    }

    private fun sanitizeFileName(raw: String, mimeType: String): String {
        val cleaned = raw
            .replace('/', '_')
            .replace('\\', '_')
            .replace('\u0000', '_')
            .trim()
            .take(140)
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

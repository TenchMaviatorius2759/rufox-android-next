package org.rufox.next.core.storage

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
        val safeName = sanitizeFileName(fileName)
        val safeMime = mimeType.substringBefore(';').trim().ifBlank { "application/octet-stream" }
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
            var mediaUri: Uri? = null
            var connection: HttpURLConnection? = null
            try {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, safeMime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Rufox")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                mediaUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Не удалось создать файл в Загрузках")

                val sourceStream: InputStream = body ?: run {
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
                    resolver.openOutputStream(mediaUri)?.use { output ->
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
                                    contentUri = mediaUri.toString()
                                )
                                repository.upsertDownload(progressItem)
                                onDownloadNotification(progressItem)
                            }
                        }
                        output.flush()
                    } ?: error("Не удалось записать файл")
                }

                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(mediaUri, doneValues, null, null)
                val completedItem = initial.copy(
                    totalBytes = if (expectedTotal > 0L) expectedTotal else downloaded,
                    downloadedBytes = downloaded,
                    status = DownloadStatus.COMPLETED,
                    contentUri = mediaUri.toString()
                )
                repository.upsertDownload(completedItem)
                onDownloadNotification(completedItem)
            } catch (cancelled: CancellationException) {
                mediaUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
                val cancelledItem = initial.copy(status = DownloadStatus.CANCELLED)
                repository.upsertDownload(cancelledItem)
                onDownloadNotification(cancelledItem)
                throw cancelled
            } catch (_: Throwable) {
                mediaUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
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
                runCatching { context.contentResolver.delete(Uri.parse(uriStr), null, null) }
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

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace('/', '_')
            .replace('\\', '_')
            .replace('\u0000', '_')
            .trim()
            .take(140)
        return cleaned.ifBlank { "download_${System.currentTimeMillis()}.bin" }
    }
}

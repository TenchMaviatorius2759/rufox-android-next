package org.rufox.next

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebNotification
import org.mozilla.geckoview.WebNotificationDelegate
import org.rufox.next.core.model.DownloadStatus
import org.rufox.next.core.model.MediaPlaybackState
import org.rufox.next.core.model.RufoxDownloadItem
import org.rufox.next.core.storage.RufoxDownloadManager
import org.rufox.next.core.model.RufoxUrlResolver
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

object RufoxNotificationHub {
    const val GROUP_MEDIA: String = "rufox_group_media"
    const val GROUP_PRIVATE: String = "rufox_group_private"
    const val GROUP_DOWNLOADS: String = "rufox_group_downloads"
    const val GROUP_SITES: String = "rufox_group_sites"

    const val CHANNEL_MEDIA: String = "rufox_channel_media"
    const val CHANNEL_PRIVATE: String = "rufox_channel_private"
    const val CHANNEL_DOWNLOADS_PROGRESS: String = "rufox_channel_downloads_progress"
    const val CHANNEL_DOWNLOADS_DONE: String = "rufox_channel_downloads_done"
    const val CHANNEL_SITES: String = "rufox_channel_sites"
    const val CHANNEL_SITES_V2: String = "rufox_channel_sites_v2"

    const val ACTION_MEDIA_TOGGLE: String = "org.rufox.next.notif.MEDIA_TOGGLE"
    const val ACTION_MEDIA_STOP: String = "org.rufox.next.notif.MEDIA_STOP"
    const val ACTION_CLOSE_PRIVATE_TABS: String = "org.rufox.next.notif.CLOSE_PRIVATE"
    const val ACTION_SITE_NOTIF_CLICK: String = "org.rufox.next.notif.SITE_CLICK"
    const val ACTION_SITE_NOTIF_DISMISS: String = "org.rufox.next.notif.SITE_DISMISS"
    const val ACTION_DOWNLOAD_PAUSE: String = "org.rufox.next.notif.DOWNLOAD_PAUSE"
    const val ACTION_DOWNLOAD_RESUME: String = "org.rufox.next.notif.DOWNLOAD_RESUME"
    const val ACTION_DOWNLOAD_CANCEL: String = "org.rufox.next.notif.DOWNLOAD_CANCEL"
    const val EXTRA_NOTIF_ID: String = "notif_id"
    const val EXTRA_NOTIF_ACTION: String = "notif_action"
    const val EXTRA_NOTIF_ORIGIN: String = "notif_origin"
    const val EXTRA_DOWNLOAD_ID: String = "download_id"

    const val ID_MEDIA: Int = 1001
    private const val ID_PRIVATE: Int = 1002
    private const val ID_DOWNLOAD_BASE: Int = 2000
    private const val ID_SITE_BASE: Int = 15000

    private val activeWebNotifications = ConcurrentHashMap<Int, WebNotification>()

    @Volatile
    var latestMediaState: MediaPlaybackState = MediaPlaybackState()

    @Volatile
    var latestMediaArtwork: Bitmap? = null

    @Volatile
    var isInPipMode: Boolean = false

    @Volatile
    var onMediaToggle: (() -> Unit)? = null

    @Volatile
    var onMediaPlay: (() -> Unit)? = null

    @Volatile
    var onMediaPause: (() -> Unit)? = null

    @Volatile
    var onMediaStop: (() -> Unit)? = null

    @Volatile
    var onMediaSeekTo: ((Long) -> Unit)? = null

    @Volatile
    var onMediaNext: (() -> Unit)? = null

    @Volatile
    var onMediaPrevious: (() -> Unit)? = null

    @Volatile
    var onAudioFocusChanged: ((gain: Boolean, transient: Boolean) -> Unit)? = null

    @Volatile
    var onCloseAllPrivateTabs: (() -> Unit)? = null

    @Volatile
    var onDownloadPause: ((String) -> Unit)? = null

    @Volatile
    var onDownloadResume: ((String) -> Unit)? = null

    @Volatile
    var onDownloadCancel: ((String) -> Unit)? = null

    @Volatile
    var onNotificationPermissionMissing: (() -> Unit)? = null

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannelGroups(
            listOf(
                NotificationChannelGroup(GROUP_MEDIA, "Медиа"),
                NotificationChannelGroup(GROUP_PRIVATE, "Приватная вкладка"),
                NotificationChannelGroup(GROUP_DOWNLOADS, "Загрузки"),
                NotificationChannelGroup(GROUP_SITES, "Уведомления сайтов")
            )
        )

        val mediaChannel = NotificationChannel(
            CHANNEL_MEDIA,
            "Воспроизведение медиа",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            group = GROUP_MEDIA
            description = "Проигрывается медиа (музыка или видео) в данный момент"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }

        val privateChannel = NotificationChannel(
            CHANNEL_PRIVATE,
            "Приватная вкладка",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            group = GROUP_PRIVATE
            description = "Открыта приватная вкладка"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }

        val dlProgressChannel = NotificationChannel(
            CHANNEL_DOWNLOADS_PROGRESS,
            "Активные загрузки",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            group = GROUP_DOWNLOADS
            description = "Загружается файл в данный момент"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }

        val dlDoneChannel = NotificationChannel(
            CHANNEL_DOWNLOADS_DONE,
            "Завершённые загрузки",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            group = GROUP_DOWNLOADS
            description = "Файл загружен или произошла ошибка"
        }

        val sitesChannel = NotificationChannel(
            CHANNEL_SITES_V2,
            "Уведомления сайтов",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_SITES
            description = "Приходящие уведомления с сайтов"
            setShowBadge(true)
            enableVibration(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }

        runCatching { manager.deleteNotificationChannel(CHANNEL_SITES) }
        manager.createNotificationChannels(
            listOf(mediaChannel, privateChannel, dlProgressChannel, dlDoneChannel, sitesChannel)
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun openSystemNotificationSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun attachWebNotificationDelegate(context: Context, runtime: GeckoRuntime) {
        val appContext = context.applicationContext
        runtime.webNotificationDelegate = object : WebNotificationDelegate {
            private fun resolveNotificationId(notification: WebNotification): Int {
                val rawTag = notification.tag?.takeIf { it.isNotBlank() }
                val key = rawTag ?: "${notification.origin}|${notification.title.orEmpty()}|${notification.text.orEmpty()}"
                return ID_SITE_BASE + (abs(key.hashCode()) % 10_000)
            }

            override fun onShowNotification(notification: WebNotification) {
                val id = resolveNotificationId(notification)
                activeWebNotifications[id] = notification
                if (!hasNotificationPermission(appContext)) {
                    Log.w("RufoxNotificationHub", "WebNotification dropped: missing POST_NOTIFICATIONS")
                    onNotificationPermissionMissing?.invoke()
                    notification.dismiss()
                    activeWebNotifications.remove(id)
                    return
                }
                val originUrl = notification.source?.takeIf { it.isNotBlank() }
                    ?: notification.origin.substringBefore('^')
                val host = RufoxUrlResolver.extractHost(originUrl).ifBlank { notification.origin }
                val title = notification.title?.takeIf { it.isNotBlank() } ?: host
                val body = notification.text.orEmpty()

                val clickIntent = Intent(appContext, MainActivity::class.java).apply {
                    action = ACTION_SITE_NOTIF_CLICK
                    putExtra(EXTRA_NOTIF_ID, id)
                    putExtra(EXTRA_NOTIF_ORIGIN, originUrl)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val dismissIntent = Intent(appContext, RufoxNotificationReceiver::class.java).apply {
                    action = ACTION_SITE_NOTIF_DISMISS
                    putExtra(EXTRA_NOTIF_ID, id)
                }
                val clickPi = PendingIntent.getActivity(
                    appContext,
                    id,
                    clickIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val dismissPi = PendingIntent.getBroadcast(
                    appContext,
                    id + 50_000,
                    dismissIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val builder = NotificationCompat.Builder(appContext, CHANNEL_SITES_V2)
                    .setSmallIcon(R.drawable.ic_notif_site)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setSubText(host)
                    .setShowWhen(true)
                    .setWhen(System.currentTimeMillis())
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setAutoCancel(true)
                    .setSilent(notification.silent)
                    .setContentIntent(clickPi)
                    .setDeleteIntent(dismissPi)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)

                if (!notification.silent && notification.vibrate.isNotEmpty()) {
                    builder.setVibrate(notification.vibrate.map { it.toLong().coerceAtLeast(0L) }.toLongArray())
                }

                notification.actions.take(3).forEachIndexed { idx, webAction ->
                    val actionIntent = Intent(appContext, MainActivity::class.java).apply {
                        action = ACTION_SITE_NOTIF_CLICK
                        putExtra(EXTRA_NOTIF_ID, id)
                        putExtra(EXTRA_NOTIF_ACTION, webAction.name)
                        putExtra(EXTRA_NOTIF_ORIGIN, originUrl)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val actionPi = PendingIntent.getActivity(
                        appContext,
                        id + 60_000 + idx,
                        actionIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    builder.addAction(0, webAction.title, actionPi)
                }

                runCatching {
                    NotificationManagerCompat.from(appContext).notify(id, builder.build())
                    notification.show()
                }.onFailure { err ->
                    Log.w("RufoxNotificationHub", "WebNotification notify failed", err)
                    activeWebNotifications.remove(id)
                    notification.dismiss()
                }
            }

            override fun onCloseNotification(notification: WebNotification) {
                val id = resolveNotificationId(notification)
                activeWebNotifications.remove(id)
                NotificationManagerCompat.from(appContext).cancel(id)
            }
        }
    }

    @Volatile
    private var lastSyncedMediaKey: String = ""

    fun updateMediaNotification(context: Context, state: MediaPlaybackState, artwork: Bitmap? = null) {
        latestMediaState = state
        latestMediaArtwork = if (state.isActive) artwork else null
        val syncKey = "${state.isActive}|${state.isPlaying}|${state.tabId}|${state.title}|${state.artist}|${state.album}|${state.durationMs}|${state.canSeek}|${state.canNextTrack}|${state.canPreviousTrack}|${state.artworkRevision}|${state.audioSessionType}"
        if (syncKey == lastSyncedMediaKey && state.isActive) {
            return
        }
        lastSyncedMediaKey = if (state.isActive) syncKey else ""
        RufoxMediaPlaybackService.sync(context.applicationContext, state)
    }

    fun updatePrivateTabsNotification(context: Context, privateTabCount: Int) {
        val nm = NotificationManagerCompat.from(context)
        if (privateTabCount <= 0) {
            nm.cancel(ID_PRIVATE)
            return
        }
        if (!hasNotificationPermission(context)) return

        val closePi = PendingIntent.getBroadcast(
            context,
            ID_PRIVATE,
            Intent(context, RufoxNotificationReceiver::class.java).apply { action = ACTION_CLOSE_PRIVATE_TABS },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (privateTabCount == 1) {
            "Открыта приватная вкладка"
        } else {
            "Открыто приватных вкладок: $privateTabCount"
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_PRIVATE)
            .setSmallIcon(R.drawable.ic_notif_private)
            .setContentTitle(title)
            .setContentText("Нажмите, чтобы закрыть все приватные вкладки")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(closePi)
            .addAction(0, "Закрыть все", closePi)
            .build()

        runCatching { nm.notify(ID_PRIVATE, notif) }
    }

    fun updateDownloadNotification(context: Context, item: RufoxDownloadItem) {
        val nm = NotificationManagerCompat.from(context)
        val id = ID_DOWNLOAD_BASE + abs(item.id.hashCode() % 10_000)
        if (item.status == DownloadStatus.CANCELLED) {
            nm.cancel(id)
            return
        }
        if (!hasNotificationPermission(context)) return

        val openDownloadsPi = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_DOWNLOADS
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        when (item.status) {
            DownloadStatus.IN_PROGRESS -> {
                val indeterminate = item.totalBytes <= 0L
                val progressPct = if (indeterminate) {
                    0
                } else {
                    ((item.downloadedBytes * 100L) / item.totalBytes).toInt().coerceIn(0, 100)
                }
                val text = if (indeterminate) {
                    "Загружено: ${formatBytesShort(item.downloadedBytes)}"
                } else {
                    "${formatBytesShort(item.downloadedBytes)} / ${formatBytesShort(item.totalBytes)} ($progressPct%)"
                }
                val pausePi = PendingIntent.getBroadcast(
                    context,
                    id + 30_000,
                    Intent(context, RufoxNotificationReceiver::class.java).apply {
                        action = ACTION_DOWNLOAD_PAUSE
                        putExtra(EXTRA_DOWNLOAD_ID, item.id)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val cancelPi = PendingIntent.getBroadcast(
                    context,
                    id + 40_000,
                    Intent(context, RufoxNotificationReceiver::class.java).apply {
                        action = ACTION_DOWNLOAD_CANCEL
                        putExtra(EXTRA_DOWNLOAD_ID, item.id)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val builder = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS_PROGRESS)
                    .setSmallIcon(android.R.drawable.stat_sys_download)
                    .setContentTitle(item.fileName)
                    .setContentText(text)
                    .setProgress(100, progressPct, indeterminate)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setSilent(true)
                    .setContentIntent(openDownloadsPi)
                if (item.supportsResume) {
                    builder.addAction(R.drawable.ic_notif_pause, "Пауза", pausePi)
                }
                builder.addAction(0, "Отмена", cancelPi)
                runCatching { nm.notify(id, builder.build()) }
            }
            DownloadStatus.PAUSED -> {
                val indeterminate = item.totalBytes <= 0L
                val progressPct = if (indeterminate) {
                    0
                } else {
                    ((item.downloadedBytes * 100L) / item.totalBytes).toInt().coerceIn(0, 100)
                }
                val text = if (indeterminate) {
                    "На паузе · ${formatBytesShort(item.downloadedBytes)}"
                } else {
                    "На паузе · ${formatBytesShort(item.downloadedBytes)} / ${formatBytesShort(item.totalBytes)} ($progressPct%)"
                }
                val resumePi = PendingIntent.getBroadcast(
                    context,
                    id + 35_000,
                    Intent(context, RufoxNotificationReceiver::class.java).apply {
                        action = ACTION_DOWNLOAD_RESUME
                        putExtra(EXTRA_DOWNLOAD_ID, item.id)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val cancelPi = PendingIntent.getBroadcast(
                    context,
                    id + 40_000,
                    Intent(context, RufoxNotificationReceiver::class.java).apply {
                        action = ACTION_DOWNLOAD_CANCEL
                        putExtra(EXTRA_DOWNLOAD_ID, item.id)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val notif = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS_PROGRESS)
                    .setSmallIcon(R.drawable.ic_notif_download_pause)
                    .setContentTitle(item.fileName)
                    .setContentText(text)
                    .setProgress(100, progressPct, false)
                    .setOngoing(false)
                    .setOnlyAlertOnce(true)
                    .setSilent(true)
                    .setContentIntent(openDownloadsPi)
                    .addAction(R.drawable.ic_notif_play, "Продолжить", resumePi)
                    .addAction(0, "Отмена", cancelPi)
                    .build()
                runCatching { nm.notify(id, notif) }
            }
            DownloadStatus.COMPLETED -> {
                val contentUriStr = item.contentUri
                val tapPi = if (!contentUriStr.isNullOrBlank()) {
                    val uri = Uri.parse(contentUriStr)
                    val effectiveMime = RufoxDownloadManager.resolveEffectiveMimeType(item.fileName, item.mimeType)
                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, effectiveMime)
                        clipData = ClipData.newRawUri(item.fileName, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    PendingIntent.getActivity(
                        context,
                        id + 20_000,
                        viewIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                } else {
                    openDownloadsPi
                }
                val notif = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS_DONE)
                    .setSmallIcon(R.drawable.ic_notif_download_done)
                    .setContentTitle(item.fileName)
                    .setContentText("Загрузка завершена · ${formatBytesShort(item.downloadedBytes)}")
                    .setAutoCancel(true)
                    .setContentIntent(tapPi)
                    .build()
                runCatching { nm.notify(id, notif) }
            }
            DownloadStatus.FAILED -> {
                val notif = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS_DONE)
                    .setSmallIcon(R.drawable.ic_notif_download_failed)
                    .setContentTitle(item.fileName)
                    .setContentText("Ошибка загрузки")
                    .setAutoCancel(true)
                    .setContentIntent(openDownloadsPi)
                    .build()
                runCatching { nm.notify(id, notif) }
            }
            DownloadStatus.CANCELLED -> Unit
        }
    }

    internal fun handleWebNotificationClick(
        context: Context,
        id: Int,
        actionName: String? = null
    ): String? {
        val webNotif = activeWebNotifications.remove(id)
        if (webNotif != null) {
            runCatching {
                if (!actionName.isNullOrBlank()) {
                    webNotif.click(actionName)
                } else {
                    webNotif.click()
                }
            }
        }
        NotificationManagerCompat.from(context).cancel(id)
        return webNotif?.source?.takeIf { it.isNotBlank() } ?: webNotif?.origin?.substringBefore('^')
    }

    internal fun handleWebNotificationDismiss(id: Int) {
        val webNotif = activeWebNotifications.remove(id)
        webNotif?.dismiss()
    }

    private fun formatBytesShort(bytes: Long): String {
        if (bytes < 0L) return "—"
        if (bytes < 1024L) return "$bytes Б"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f КБ", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f МБ", mb)
        return String.format(Locale.US, "%.2f ГБ", mb / 1024.0)
    }
}

class RufoxNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            RufoxNotificationHub.ACTION_MEDIA_TOGGLE -> RufoxNotificationHub.onMediaToggle?.invoke()
            RufoxNotificationHub.ACTION_MEDIA_STOP -> RufoxNotificationHub.onMediaStop?.invoke()
            RufoxNotificationHub.ACTION_CLOSE_PRIVATE_TABS -> RufoxNotificationHub.onCloseAllPrivateTabs?.invoke()
            RufoxNotificationHub.ACTION_DOWNLOAD_PAUSE -> {
                val id = intent.getStringExtra(RufoxNotificationHub.EXTRA_DOWNLOAD_ID)
                if (!id.isNullOrBlank()) RufoxNotificationHub.onDownloadPause?.invoke(id)
            }
            RufoxNotificationHub.ACTION_DOWNLOAD_RESUME -> {
                val id = intent.getStringExtra(RufoxNotificationHub.EXTRA_DOWNLOAD_ID)
                if (!id.isNullOrBlank()) RufoxNotificationHub.onDownloadResume?.invoke(id)
            }
            RufoxNotificationHub.ACTION_DOWNLOAD_CANCEL -> {
                val id = intent.getStringExtra(RufoxNotificationHub.EXTRA_DOWNLOAD_ID)
                if (!id.isNullOrBlank()) RufoxNotificationHub.onDownloadCancel?.invoke(id)
            }
            RufoxNotificationHub.ACTION_SITE_NOTIF_CLICK -> {
                val id = intent.getIntExtra(RufoxNotificationHub.EXTRA_NOTIF_ID, -1)
                val actionName = intent.getStringExtra(RufoxNotificationHub.EXTRA_NOTIF_ACTION)
                if (id > 0) RufoxNotificationHub.handleWebNotificationClick(context, id, actionName)
            }
            RufoxNotificationHub.ACTION_SITE_NOTIF_DISMISS -> {
                val id = intent.getIntExtra(RufoxNotificationHub.EXTRA_NOTIF_ID, -1)
                if (id > 0) RufoxNotificationHub.handleWebNotificationDismiss(id)
            }
        }
    }
}

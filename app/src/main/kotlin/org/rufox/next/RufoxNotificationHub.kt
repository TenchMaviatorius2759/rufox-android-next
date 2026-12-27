package org.rufox.next

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebNotification
import org.mozilla.geckoview.WebNotificationDelegate
import org.rufox.next.core.model.DownloadStatus
import org.rufox.next.core.model.MediaPlaybackState
import org.rufox.next.core.model.RufoxDownloadItem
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

    const val ACTION_MEDIA_TOGGLE: String = "org.rufox.next.notif.MEDIA_TOGGLE"
    const val ACTION_MEDIA_STOP: String = "org.rufox.next.notif.MEDIA_STOP"
    const val ACTION_CLOSE_PRIVATE_TABS: String = "org.rufox.next.notif.CLOSE_PRIVATE"
    const val ACTION_SITE_NOTIF_CLICK: String = "org.rufox.next.notif.SITE_CLICK"
    const val ACTION_SITE_NOTIF_DISMISS: String = "org.rufox.next.notif.SITE_DISMISS"
    const val EXTRA_NOTIF_ID: String = "notif_id"

    private const val ID_MEDIA: Int = 1001
    private const val ID_PRIVATE: Int = 1002
    private const val ID_DOWNLOAD_BASE: Int = 2000
    private const val ID_SITE_BASE: Int = 15000

    private val activeWebNotifications = ConcurrentHashMap<Int, WebNotification>()

    @Volatile
    var onMediaToggle: (() -> Unit)? = null

    @Volatile
    var onMediaStop: (() -> Unit)? = null

    @Volatile
    var onCloseAllPrivateTabs: (() -> Unit)? = null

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
            CHANNEL_SITES,
            "Уведомления сайтов",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            group = GROUP_SITES
            description = "Приходящие уведомления с сайтов"
        }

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
            override fun onShowNotification(notification: WebNotification) {
                val id = ID_SITE_BASE + abs(notification.tag.hashCode() % 10_000)
                activeWebNotifications[id] = notification
                if (!hasNotificationPermission(appContext)) {
                    notification.dismiss()
                    activeWebNotifications.remove(id)
                    return
                }
                val host = RufoxUrlResolver.extractHost(notification.origin).ifBlank { notification.origin }
                val title = notification.title?.takeIf { it.isNotBlank() } ?: host
                val body = notification.text.orEmpty()

                val clickIntent = Intent(appContext, RufoxNotificationReceiver::class.java).apply {
                    action = ACTION_SITE_NOTIF_CLICK
                    putExtra(EXTRA_NOTIF_ID, id)
                }
                val dismissIntent = Intent(appContext, RufoxNotificationReceiver::class.java).apply {
                    action = ACTION_SITE_NOTIF_DISMISS
                    putExtra(EXTRA_NOTIF_ID, id)
                }
                val clickPi = PendingIntent.getBroadcast(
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

                val builder = NotificationCompat.Builder(appContext, CHANNEL_SITES)
                    .setSmallIcon(R.drawable.ic_shortcut_tab)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setSubText(host)
                    .setAutoCancel(true)
                    .setSilent(notification.silent)
                    .setContentIntent(clickPi)
                    .setDeleteIntent(dismissPi)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)

                runCatching {
                    NotificationManagerCompat.from(appContext).notify(id, builder.build())
                    notification.show()
                }.onFailure {
                    activeWebNotifications.remove(id)
                    notification.dismiss()
                }
            }

            override fun onCloseNotification(notification: WebNotification) {
                val id = ID_SITE_BASE + abs(notification.tag.hashCode() % 10_000)
                activeWebNotifications.remove(id)
                NotificationManagerCompat.from(appContext).cancel(id)
                notification.dismiss()
            }
        }
    }

    fun updateMediaNotification(context: Context, state: MediaPlaybackState) {
        val nm = NotificationManagerCompat.from(context)
        if (!state.isActive) {
            nm.cancel(ID_MEDIA)
            return
        }
        if (!hasNotificationPermission(context)) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_BROWSER
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            ID_MEDIA,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val togglePi = PendingIntent.getBroadcast(
            context,
            ID_MEDIA + 1,
            Intent(context, RufoxNotificationReceiver::class.java).apply { action = ACTION_MEDIA_TOGGLE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getBroadcast(
            context,
            ID_MEDIA + 2,
            Intent(context, RufoxNotificationReceiver::class.java).apply { action = ACTION_MEDIA_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = state.title.ifBlank { "Воспроизведение медиа" }
        val subtitle = state.artist.ifBlank { if (state.isPlaying) "Воспроизводится" else "На паузе" }
        val toggleLabel = if (state.isPlaying) "Пауза" else "Продолжить"

        val notif = NotificationCompat.Builder(context, CHANNEL_MEDIA)
            .setSmallIcon(R.drawable.ic_shortcut_tab)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setContentIntent(openPi)
            .addAction(0, toggleLabel, togglePi)
            .addAction(0, "Стоп", stopPi)
            .build()

        runCatching { nm.notify(ID_MEDIA, notif) }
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
            .setSmallIcon(R.drawable.ic_shortcut_private)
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
                val notif = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS_PROGRESS)
                    .setSmallIcon(R.drawable.ic_shortcut_tab)
                    .setContentTitle(item.fileName)
                    .setContentText(text)
                    .setProgress(100, progressPct, indeterminate)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setSilent(true)
                    .setContentIntent(openDownloadsPi)
                    .build()
                runCatching { nm.notify(id, notif) }
            }
            DownloadStatus.COMPLETED -> {
                val contentUriStr = item.contentUri
                val tapPi = if (!contentUriStr.isNullOrBlank()) {
                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(contentUriStr), item.mimeType.ifBlank { "*/*" })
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
                    .setSmallIcon(R.drawable.ic_shortcut_tab)
                    .setContentTitle(item.fileName)
                    .setContentText("Загрузка завершена · ${formatBytesShort(item.downloadedBytes)}")
                    .setAutoCancel(true)
                    .setContentIntent(tapPi)
                    .build()
                runCatching { nm.notify(id, notif) }
            }
            DownloadStatus.FAILED -> {
                val notif = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS_DONE)
                    .setSmallIcon(R.drawable.ic_shortcut_tab)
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

    internal fun handleWebNotificationClick(context: Context, id: Int) {
        val webNotif = activeWebNotifications.remove(id)
        webNotif?.click()
        NotificationManagerCompat.from(context).cancel(id)
        runCatching {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_BROWSER
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            context.startActivity(intent)
        }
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
            RufoxNotificationHub.ACTION_SITE_NOTIF_CLICK -> {
                val id = intent.getIntExtra(RufoxNotificationHub.EXTRA_NOTIF_ID, -1)
                if (id > 0) RufoxNotificationHub.handleWebNotificationClick(context, id)
            }
            RufoxNotificationHub.ACTION_SITE_NOTIF_DISMISS -> {
                val id = intent.getIntExtra(RufoxNotificationHub.EXTRA_NOTIF_ID, -1)
                if (id > 0) RufoxNotificationHub.handleWebNotificationDismiss(id)
            }
        }
    }
}

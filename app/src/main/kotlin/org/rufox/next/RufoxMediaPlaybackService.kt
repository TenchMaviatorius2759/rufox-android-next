package org.rufox.next

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.rufox.next.core.model.MediaPlaybackState

class RufoxMediaPlaybackService : Service() {
    private var mediaSession: MediaSession? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var focusRequestKey: Pair<String, String>? = null
    private var playDelayed: Boolean = false
    private var transientFocusLoss: Boolean = false
    private var isForeground: Boolean = false
    private var noisyRegistered: Boolean = false
    private var lastNotifiedKey: String = ""

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                RufoxNotificationHub.onMediaPause?.invoke()
            }
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                focusRequestKey = null
                playDelayed = false
                transientFocusLoss = false
                RufoxNotificationHub.onAudioFocusChanged?.invoke(false, false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                transientFocusLoss = true
                playDelayed = false
                RufoxNotificationHub.onAudioFocusChanged?.invoke(false, true)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                val resumeDelayed = playDelayed
                playDelayed = false
                transientFocusLoss = false
                if (resumeDelayed) {
                    RufoxNotificationHub.onMediaPlay?.invoke()
                }
                RufoxNotificationHub.onAudioFocusChanged?.invoke(true, false)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        RufoxNotificationHub.ensureChannels(applicationContext)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        mediaSession = MediaSession(this, "RufoxMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    focusRequestKey = null
                    val current = RufoxNotificationHub.latestMediaState
                    val shouldPlay = !isForeground || requestFocusIfNeeded(current)
                    if (shouldPlay) {
                        RufoxNotificationHub.onMediaPlay?.invoke()
                    }
                }

                override fun onPause() {
                    RufoxNotificationHub.onMediaPause?.invoke()
                }

                override fun onStop() {
                    RufoxNotificationHub.onMediaStop?.invoke()
                    shutdownService()
                }

                override fun onCustomAction(action: String, extras: Bundle?) {
                    if (action == CUSTOM_ACTION_CLOSE) {
                        RufoxNotificationHub.onMediaStop?.invoke()
                        shutdownService()
                    }
                }

                override fun onSeekTo(pos: Long) {
                    RufoxNotificationHub.onMediaSeekTo?.invoke(pos)
                }

                override fun onSkipToNext() {
                    RufoxNotificationHub.onMediaNext?.invoke()
                }

                override fun onSkipToPrevious() {
                    RufoxNotificationHub.onMediaPrevious?.invoke()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val state = RufoxNotificationHub.latestMediaState
        if (intent?.action == ACTION_STOP || !state.isActive) {
            shutdownService()
            return START_NOT_STICKY
        }

        val artwork = RufoxNotificationHub.latestMediaArtwork?.takeIf { !it.isRecycled }
        updateSystemMediaSession(state, artwork)
        val notifKey = "${state.isPlaying}|${state.title}|${state.artist}|${state.artworkRevision}|$isForeground"
        val needsNotificationUpdate = notifKey != lastNotifiedKey

        if (state.isPlaying) {
            registerNoisyIfNeeded()
            if (needsNotificationUpdate || !isForeground) {
                lastNotifiedKey = notifKey
                startOrUpdateForeground(buildMediaNotification(state, artwork))
            }
            requestFocusIfNeeded(state)
        } else {
            val keepSteady = transientFocusLoss || RufoxNotificationHub.isInPipMode
            transientFocusLoss = false
            if (!keepSteady) {
                focusRequestKey = null
                unregisterNoisyIfNeeded()
                if (isForeground) {
                    stopForeground(STOP_FOREGROUND_DETACH)
                    isForeground = false
                }
            }
            if (needsNotificationUpdate && RufoxNotificationHub.hasNotificationPermission(applicationContext)) {
                lastNotifiedKey = "${state.isPlaying}|${state.title}|${state.artist}|${state.artworkRevision}|$isForeground"
                runCatching {
                    NotificationManagerCompat.from(applicationContext).notify(
                        RufoxNotificationHub.ID_MEDIA,
                        buildMediaNotification(state, artwork)
                    )
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        RufoxNotificationHub.onMediaStop?.invoke()
        shutdownService()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        unregisterNoisyIfNeeded()
        abandonFocus()
        if (isForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForeground = false
        }
        mediaSession?.let { session ->
            runCatching {
                session.setPlaybackState(
                    PlaybackState.Builder()
                        .setState(PlaybackState.STATE_NONE, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                        .build()
                )
                session.isActive = false
                session.release()
            }
        }
        mediaSession = null
        NotificationManagerCompat.from(applicationContext).cancel(RufoxNotificationHub.ID_MEDIA)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateSystemMediaSession(state: MediaPlaybackState, artwork: Bitmap?) {
        val session = mediaSession ?: return
        val metaBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, state.title.ifBlank { "Воспроизведение медиа" })
            .putString(MediaMetadata.METADATA_KEY_ARTIST, state.artist.ifBlank { "Rufox" })
        if (state.album.isNotBlank()) {
            metaBuilder.putString(MediaMetadata.METADATA_KEY_ALBUM, state.album)
        }
        if (state.durationMs > 0L) {
            metaBuilder.putLong(MediaMetadata.METADATA_KEY_DURATION, state.durationMs)
        }
        if (artwork != null && !artwork.isRecycled) {
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, artwork)
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
        }
        session.setMetadata(metaBuilder.build())

        val pbState = if (state.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        var actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP
        if (state.canSeek || state.durationMs > 0L) {
            actions = actions or PlaybackState.ACTION_SEEK_TO
        }
        if (state.canNextTrack) {
            actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
        }
        if (state.canPreviousTrack) {
            actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        }
        val position = if (state.durationMs > 0L) state.positionMs else PlaybackState.PLAYBACK_POSITION_UNKNOWN
        val speed = if (state.isPlaying) state.playbackRate.coerceAtLeast(0.25f) else 0f
        val closeCustomAction = PlaybackState.CustomAction.Builder(
            CUSTOM_ACTION_CLOSE,
            "Закрыть",
            R.drawable.ic_notif_close
        ).build()
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(actions)
                .addCustomAction(closeCustomAction)
                .setState(pbState, position, speed)
                .build()
        )
    }

    private fun buildMediaNotification(state: MediaPlaybackState, artwork: Bitmap?): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_BROWSER
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this,
            RufoxNotificationHub.ID_MEDIA,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val togglePi = PendingIntent.getBroadcast(
            this,
            RufoxNotificationHub.ID_MEDIA + 1,
            Intent(this, RufoxNotificationReceiver::class.java).apply {
                action = RufoxNotificationHub.ACTION_MEDIA_TOGGLE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getBroadcast(
            this,
            RufoxNotificationHub.ID_MEDIA + 2,
            Intent(this, RufoxNotificationReceiver::class.java).apply {
                action = RufoxNotificationHub.ACTION_MEDIA_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = state.title.ifBlank { "Воспроизведение медиа" }
        val subtitle = state.artist.ifBlank { if (state.isPlaying) "Воспроизводится" else "На паузе" }
        val toggleIcon = if (state.isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
        val toggleLabel = if (state.isPlaying) "Пауза" else "Продолжить"

        val toggleAction = Notification.Action.Builder(
            Icon.createWithResource(this, toggleIcon),
            toggleLabel,
            togglePi
        ).build()

        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_close),
            "Закрыть",
            stopPi
        ).build()

        val builder = Notification.Builder(this, RufoxNotificationHub.CHANNEL_MEDIA)
            .setSmallIcon(R.drawable.ic_notif_media)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openPi)
            .setDeleteIntent(stopPi)
            .addAction(toggleAction)
            .addAction(stopAction)

        if (artwork != null && !artwork.isRecycled) {
            builder.setLargeIcon(artwork)
        }

        mediaSession?.sessionToken?.let { token ->
            builder.setStyle(
                Notification.MediaStyle()
                    .setMediaSession(token)
                    .setShowActionsInCompactView(0, 1)
            )
        }

        return builder.build()
    }

    private fun startOrUpdateForeground(notification: Notification) {
        if (!isForeground) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        RufoxNotificationHub.ID_MEDIA,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(RufoxNotificationHub.ID_MEDIA, notification)
                }
                isForeground = true
            }.onFailure {
                if (RufoxNotificationHub.hasNotificationPermission(applicationContext)) {
                    runCatching { NotificationManagerCompat.from(applicationContext).notify(RufoxNotificationHub.ID_MEDIA, notification) }
                }
            }
        } else if (RufoxNotificationHub.hasNotificationPermission(applicationContext)) {
            runCatching { NotificationManagerCompat.from(applicationContext).notify(RufoxNotificationHub.ID_MEDIA, notification) }
        }
    }

    private fun requestFocusIfNeeded(state: MediaPlaybackState): Boolean {
        val audioType = state.audioSessionType.ifBlank { "auto" }
        val key = state.tabId to audioType
        if (focusRequestKey == key) return true
        if (audioType == "ambient") {
            focusRequestKey = key
            return true
        }
        val am = audioManager ?: return false
        val (gain, usage, contentType) = when (audioType) {
            "play-and-record" -> Triple(
                AudioManager.AUDIOFOCUS_GAIN,
                AudioAttributes.USAGE_VOICE_COMMUNICATION,
                AudioAttributes.CONTENT_TYPE_SPEECH
            )
            "transient-solo" -> Triple(
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE,
                AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE,
                AudioAttributes.CONTENT_TYPE_SPEECH
            )
            "transient" -> Triple(
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                AudioAttributes.USAGE_NOTIFICATION,
                AudioAttributes.CONTENT_TYPE_SONIFICATION
            )
            else -> Triple(
                AudioManager.AUDIOFOCUS_GAIN,
                AudioAttributes.USAGE_MEDIA,
                AudioAttributes.CONTENT_TYPE_MUSIC
            )
        }
        val attrs = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(contentType)
            .build()
        val req = AudioFocusRequest.Builder(gain)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(true)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        focusRequest = req
        val result = am.requestAudioFocus(req)
        return when (result) {
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> {
                playDelayed = false
                focusRequestKey = key
                true
            }
            AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> {
                transientFocusLoss = true
                playDelayed = true
                focusRequestKey = null
                RufoxNotificationHub.onMediaPause?.invoke()
                false
            }
            else -> {
                playDelayed = false
                focusRequestKey = null
                RufoxNotificationHub.onMediaPause?.invoke()
                false
            }
        }
    }

    private fun abandonFocus() {
        val am = audioManager
        val req = focusRequest
        if (am != null && req != null) {
            runCatching { am.abandonAudioFocusRequest(req) }
        }
        focusRequest = null
        focusRequestKey = null
        playDelayed = false
        transientFocusLoss = false
    }

    private fun registerNoisyIfNeeded() {
        if (noisyRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                this,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyRegistered = true
        }
    }

    private fun unregisterNoisyIfNeeded() {
        if (!noisyRegistered) return
        runCatching { unregisterReceiver(noisyReceiver) }
        noisyRegistered = false
    }

    private fun shutdownService() {
        unregisterNoisyIfNeeded()
        abandonFocus()
        mediaSession?.let { session ->
            runCatching {
                session.setPlaybackState(
                    PlaybackState.Builder()
                        .setState(PlaybackState.STATE_NONE, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                        .build()
                )
                session.isActive = false
            }
        }
        if (isForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForeground = false
        }
        lastNotifiedKey = ""
        NotificationManagerCompat.from(applicationContext).cancel(RufoxNotificationHub.ID_MEDIA)
        stopSelf()
    }

    companion object {
        const val ACTION_SYNC = "org.rufox.next.media.SYNC"
        const val ACTION_STOP = "org.rufox.next.media.STOP"
        const val CUSTOM_ACTION_CLOSE = "org.rufox.next.media.CUSTOM_CLOSE"

        @Volatile
        private var activeInstance: RufoxMediaPlaybackService? = null

        fun sync(context: Context, state: MediaPlaybackState) {
            if (!state.isActive) {
                activeInstance?.shutdownService()
                runCatching {
                    context.stopService(Intent(context, RufoxMediaPlaybackService::class.java))
                }
                NotificationManagerCompat.from(context).cancel(RufoxNotificationHub.ID_MEDIA)
                return
            }
            val intent = Intent(context, RufoxMediaPlaybackService::class.java).apply {
                action = ACTION_SYNC
            }
            if (state.isPlaying) {
                runCatching { ContextCompat.startForegroundService(context, intent) }
                    .onFailure { runCatching { context.startService(intent) } }
            } else {
                runCatching { context.startService(intent) }
            }
        }
    }
}

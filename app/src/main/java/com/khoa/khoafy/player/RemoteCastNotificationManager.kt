package com.khoa.khoafy.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import com.khoa.khoafy.MainActivity
import com.khoa.khoafy.R
import com.khoa.khoafy.data.Song

/**
 * Displays a native Android MediaStyle notification + active MediaSession
 * while casting to Google Cast or DLNA speakers (when local ExoPlayer is paused).
 */
class RemoteCastNotificationManager(
    private val context: Context,
    private val onPlayPause: () -> Unit,
    private val onNext: () -> Unit,
    private val onPrevious: () -> Unit,
    private val onSeekTo: (Long) -> Unit,
    private val onStopCast: () -> Unit
) {
    companion object {
        const val CHANNEL_ID = "khoafy_remote_cast_channel"
        const val NOTIFICATION_ID = 4242

        const val ACTION_PREV = "com.khoa.khoafy.action.CAST_PREV"
        const val ACTION_PLAY_PAUSE = "com.khoa.khoafy.action.CAST_PLAY_PAUSE"
        const val ACTION_NEXT = "com.khoa.khoafy.action.CAST_NEXT"
        const val ACTION_STOP_CAST = "com.khoa.khoafy.action.CAST_STOP"
    }

    private val appContext = context.applicationContext
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private var mediaSession: MediaSession? = null
    private var lastSongId: String? = null
    private var lastDeviceName: String? = null
    private var lastIsPlaying: Boolean? = null
    private var lastDurationMs: Long = -1L
    private var lastArtSongId: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var lastPositionSentMs: Long = -1L
    private var lastStateTimestampMs: Long = 0L

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val existing = notificationManager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Phát qua Cast / DLNA",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Điều khiển nhạc khi đang truyền phát qua Google Cast hoặc DLNA"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                notificationManager.createNotificationChannel(ch)
            }
        }
    }

    private fun ensureSession(): MediaSession {
        mediaSession?.let { return it }
        return MediaSession(appContext, "KhoaFyRemoteCast").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    onPlayPause()
                }
                override fun onPause() {
                    onPlayPause()
                }
                override fun onSkipToNext() {
                    onNext()
                }
                override fun onSkipToPrevious() {
                    onPrevious()
                }
                override fun onSeekTo(pos: Long) {
                    onSeekTo(pos)
                }
                override fun onStop() {
                    onStopCast()
                }
            })
            isActive = true
            mediaSession = this
        }
    }

    fun updateArtwork(songId: String, bitmap: Bitmap?, song: Song?, deviceName: String?, isPlaying: Boolean, positionMs: Long, durationMs: Long) {
        if (song == null || deviceName.isNullOrBlank()) return
        if (song.id != songId) return
        lastArtSongId = songId
        cachedArtBitmap = bitmap
        update(song, deviceName, isPlaying, positionMs, durationMs, forceNotify = true)
    }

    fun update(
        song: Song?,
        deviceName: String?,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        forceNotify: Boolean = false
    ) {
        if (song == null || deviceName.isNullOrBlank()) {
            dismiss()
            return
        }

        ensureChannel()
        val session = ensureSession()
        if (!session.isActive) {
            session.isActive = true
        }

        if (lastArtSongId != song.id) {
            cachedArtBitmap = null
        }

        val songChanged = lastSongId != song.id || lastDeviceName != deviceName
        val playingChanged = lastIsPlaying != isPlaying
        val durChanged = kotlin.math.abs(durationMs - lastDurationMs) > 1000L

        if (songChanged || durChanged || forceNotify) {
            val metaBuilder = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, song.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "${song.artist} • $deviceName")
                .putString(MediaMetadata.METADATA_KEY_ALBUM, song.album.ifBlank { deviceName })
                .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs.coerceAtLeast(0L))
            cachedArtBitmap?.let { bmp ->
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
            }
            session.setMetadata(metaBuilder.build())
            lastDurationMs = durationMs
        }

        val now = System.currentTimeMillis()
        val posJumped = lastPositionSentMs < 0L || kotlin.math.abs(positionMs - lastPositionSentMs) > 2500L
        if (songChanged || playingChanged || posJumped || forceNotify || (now - lastStateTimestampMs) > 4000L) {
            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SEEK_TO or
                PlaybackState.ACTION_STOP
            val stateCode = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            val speed = if (isPlaying) 1.0f else 0.0f
            session.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(actions)
                    .setState(stateCode, positionMs.coerceAtLeast(0L), speed)
                    .build()
            )
            lastPositionSentMs = positionMs
            lastStateTimestampMs = now
        }

        if (songChanged || playingChanged || forceNotify) {
            lastSongId = song.id
            lastDeviceName = deviceName
            lastIsPlaying = isPlaying
            postNotification(session, song, deviceName, isPlaying)
        }
    }

    private fun actionPendingIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(appContext, RemoteCastActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            appContext,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @Suppress("DEPRECATION")
    private fun postNotification(
        session: MediaSession,
        song: Song,
        deviceName: String,
        isPlaying: Boolean
    ) {
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_now_playing", true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            4200,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = Notification.Action.Builder(
            android.R.drawable.ic_media_previous,
            "Trước",
            actionPendingIntent(ACTION_PREV, 4201)
        ).build()

        val playPauseAction = Notification.Action.Builder(
            if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            if (isPlaying) "Tạm dừng" else "Phát",
            actionPendingIntent(ACTION_PLAY_PAUSE, 4202)
        ).build()

        val nextAction = Notification.Action.Builder(
            android.R.drawable.ic_media_next,
            "Tiếp",
            actionPendingIntent(ACTION_NEXT, 4203)
        ).build()

        val stopAction = Notification.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Ngắt Cast",
            actionPendingIntent(ACTION_STOP_CAST, 4204)
        ).build()

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(appContext, CHANNEL_ID)
        } else {
            Notification.Builder(appContext)
        }

        builder
            .setSmallIcon(R.drawable.ic_khoafy_logo_fg)
            .setContentTitle(song.title)
            .setContentText("${song.artist} • $deviceName")
            .setSubText(deviceName)
            .setContentIntent(contentPendingIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(stopAction)
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )

        cachedArtBitmap?.let { builder.setLargeIcon(it) }

        try {
            notificationManager.notify(NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted
        } catch (_: Throwable) {
        }
    }

    fun dismiss() {
        lastSongId = null
        lastDeviceName = null
        lastIsPlaying = null
        lastDurationMs = -1L
        lastArtSongId = null
        cachedArtBitmap = null
        lastPositionSentMs = -1L
        try {
            notificationManager.cancel(NOTIFICATION_ID)
        } catch (_: Throwable) {
        }
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
        } catch (_: Throwable) {
        }
        mediaSession = null
    }
}

class RemoteCastActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val holder = PlayerStateHolder.peekInstance() ?: return
        when (intent?.action) {
            RemoteCastNotificationManager.ACTION_PREV -> holder.previous()
            RemoteCastNotificationManager.ACTION_PLAY_PAUSE -> holder.togglePlayPause()
            RemoteCastNotificationManager.ACTION_NEXT -> holder.next()
            RemoteCastNotificationManager.ACTION_STOP_CAST -> holder.disconnectRemotePlayback()
        }
    }
}

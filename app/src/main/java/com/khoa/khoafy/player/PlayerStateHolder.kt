package com.khoa.khoafy.player

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.common.images.WebImage
import com.khoa.khoafy.data.AppSettings
import com.khoa.khoafy.data.PrefsStore
import com.khoa.khoafy.data.RemotePlayQueue
import com.khoa.khoafy.data.Song
import com.khoa.khoafy.data.SubsonicClient
import com.khoa.khoafy.widget.KhoaFyWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.google.android.gms.cast.MediaMetadata as CastMediaMetadata

data class PlaybackUiState(
    val currentSong: Song? = null,
    val currentBitmap: Bitmap? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val starredSongIds: Set<String> = emptySet(),
    val downloadedSongIds: Set<String> = emptySet(),
    val downloadedSongs: List<Song> = emptyList(),
    val downloadingSongIds: Set<String> = emptySet(),
    val remotePlayQueue: RemotePlayQueue? = null,
    val recentlyPlayedLocal: List<Song> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val sleepTimerRemainingSec: Int = 0, // 0 = off, -1 = end of current track
    val castDeviceName: String? = null,
    val activeDlnaDevice: DlnaDevice? = null,
    val dlnaDevices: List<DlnaDevice> = emptyList(),
    val isScanningDlna: Boolean = false,
    val dlnaVolume: Int = 50,
    val remoteVolumeHud: Pair<String, Int>? = null,
    val remoteVolumeHudSeq: Int = 0
)

class PlayerStateHolder(
    private val context: Context,
    private val prefs: PrefsStore
) {
    companion object {
        @Volatile
        private var instance: PlayerStateHolder? = null

        fun getInstance(context: Context, prefs: PrefsStore): PlayerStateHolder {
            return instance ?: synchronized(this) {
                instance ?: PlayerStateHolder(context.applicationContext, prefs).also { instance = it }
            }
        }

        fun peekInstance(): PlayerStateHolder? = instance
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var activeClient: SubsonicClient? = null
    private var queueSongs: MutableList<Song> = mutableListOf()

    private val dlnaManager = DlnaManager(context)
    private val castNotificationManager = RemoteCastNotificationManager(
        context = context,
        onPlayPause = { togglePlayPause() },
        onNext = { next() },
        onPrevious = { previous() },
        onSeekTo = { pos -> seekTo(pos) },
        onStopCast = { disconnectRemotePlayback() }
    )

    private fun refreshCastNotificationArtwork(client: SubsonicClient, song: Song) {
        scope.launch {
            val bytes = client.fetchCoverArtBytes(song.coverArtId)
            val bmp = if (bytes != null && bytes.isNotEmpty()) {
                withContext(Dispatchers.Default) {
                    runCatching { android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                }
            } else null
            val st = _state.value
            if (isRemoteCasting() && st.currentSong?.id == song.id) {
                castNotificationManager.updateArtwork(
                    songId = song.id,
                    bitmap = bmp,
                    song = st.currentSong,
                    deviceName = st.castDeviceName,
                    isPlaying = st.isPlaying,
                    positionMs = st.positionMs,
                    durationMs = st.durationMs
                )
            }
        }
    }

    private fun syncCastNotification(force: Boolean = false) {
        val st = _state.value
        if (isRemoteCasting() && st.currentSong != null && !st.castDeviceName.isNullOrBlank()) {
            castNotificationManager.update(
                song = st.currentSong,
                deviceName = st.castDeviceName,
                isPlaying = st.isPlaying,
                positionMs = st.positionMs,
                durationMs = st.durationMs,
                forceNotify = force
            )
        } else {
            castNotificationManager.dismiss()
        }
    }
    private var dlnaWasPlaying = false
    private var dlnaAutoAdvanceLock = false
    private var lastQueueSyncMs = 0L
    private var lastCrossfadeTrackId: String? = null
    private var crossfadeTriggeredTrackId: String? = null

    private var castContext: CastContext? = null
    private var castSession: CastSession? = null
    private var castAutoAdvanceLock = false

    private var sleepEndTimestampMs: Long = 0L
    private var sleepAfterCurrentTrack: Boolean = false
    private var preloadJob: Job? = null
    private var radioJob: Job? = null

    private val _state = MutableStateFlow(
        PlaybackUiState(
            recentlyPlayedLocal = prefs.loadRecentlyPlayed(),
            settings = prefs.loadSettings(),
            downloadedSongIds = prefs.loadDownloadedSongIds(),
            downloadedSongs = prefs.loadDownloadedSongs()
        )
    )
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val castListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) {}
        override fun onSessionStarted(session: CastSession, sessionId: String) {
            onCastConnected(session)
        }
        override fun onSessionStartFailed(session: CastSession, error: Int) {}
        override fun onSessionEnding(session: CastSession) {}
        override fun onSessionEnded(session: CastSession, error: Int) {
            onCastDisconnected()
        }
        override fun onSessionResuming(session: CastSession, sessionId: String) {}
        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            onCastConnected(session)
        }
        override fun onSessionResumeFailed(session: CastSession, error: Int) {}
        override fun onSessionSuspended(session: CastSession, reason: Int) {}
    }

    init {
        AudioEffectsManager.applySettings(_state.value.settings)
        // Auto-sync Home Screen Widget whenever song, play state, or cover bitmap changes
        scope.launch {
            _state
                .distinctUntilChangedBy { Triple(it.currentSong?.id, it.isPlaying, it.currentBitmap) }
                .collect { st ->
                    KhoaFyWidgetProvider.updateAllWidgets(context, st.currentSong, st.isPlaying, st.currentBitmap)
                }
        }
        initCastSafely()
        scope.launch {
            connectController()
        }
        // Sleep timer watcher
        scope.launch {
            while (true) {
                if (sleepEndTimestampMs > 0L) {
                    val remMs = sleepEndTimestampMs - System.currentTimeMillis()
                    if (remMs <= 0L) {
                        sleepEndTimestampMs = 0L
                        _state.value = _state.value.copy(sleepTimerRemainingSec = 0)
                        pauseAll()
                    } else {
                        _state.value = _state.value.copy(sleepTimerRemainingSec = (remMs / 1000L).toInt().coerceAtLeast(1))
                    }
                }
                delay(1000)
            }
        }
        // Playback progress poller
        scope.launch {
            while (true) {
                val dlnaDev = _state.value.activeDlnaDevice
                val remote = castSession?.remoteMediaClient

                if (dlnaDev != null) {
                    val transport = dlnaManager.getTransportState(dlnaDev)
                    val posInfo = dlnaManager.getPositionInfo(dlnaDev)
                    val isPlayingNow = transport == "PLAYING" || transport == "TRANSITIONING"
                    val dur = posInfo?.durationMs?.takeIf { it > 0 }
                        ?: ((_state.value.currentSong?.durationSec ?: 0) * 1000L)
                    val pos = posInfo?.positionMs ?: _state.value.positionMs

                    _state.value = _state.value.copy(
                        isPlaying = isPlayingNow,
                        positionMs = pos,
                        durationMs = dur.coerceAtLeast(0L)
                    )
                    syncCastNotification()

                    if (transport == "PLAYING") {
                        dlnaWasPlaying = true
                        dlnaAutoAdvanceLock = false
                    } else if (transport == "STOPPED" && dlnaWasPlaying && !dlnaAutoAdvanceLock) {
                        dlnaWasPlaying = false
                        dlnaAutoAdvanceLock = true
                        if (sleepAfterCurrentTrack) {
                            cancelSleepTimer()
                        } else {
                            next(autoAdvance = true)
                        }
                    }
                    delay(1000)
                } else if (remote != null) {
                    val dur = remote.streamDuration.takeIf { it > 0 }
                        ?: ((_state.value.currentSong?.durationSec ?: 0) * 1000L)
                    val pos = remote.approximateStreamPosition.coerceAtLeast(0L)
                    val playing = remote.isPlaying
                    _state.value = _state.value.copy(
                        isPlaying = playing,
                        positionMs = pos,
                        durationMs = dur.coerceAtLeast(0L)
                    )
                    syncCastNotification()
                    val idleReason = remote.idleReason
                    if (remote.playerState == MediaStatus.PLAYER_STATE_IDLE &&
                        idleReason == MediaStatus.IDLE_REASON_FINISHED &&
                        !castAutoAdvanceLock
                    ) {
                        castAutoAdvanceLock = true
                        if (sleepAfterCurrentTrack) {
                            cancelSleepTimer()
                        } else {
                            next(autoAdvance = true)
                        }
                    } else if (playing) {
                        castAutoAdvanceLock = false
                    }
                    delay(500)
                } else {
                    val c = controller
                    if (c != null && c.playbackState != Player.STATE_IDLE) {
                        val dur = c.duration.takeIf { it > 0 }
                            ?: ((_state.value.currentSong?.durationSec ?: 0) * 1000L)
                        val pos = c.currentPosition.coerceAtLeast(0L)
                        val playing = c.isPlaying
                        _state.value = _state.value.copy(
                            isPlaying = playing,
                            isBuffering = c.playbackState == Player.STATE_BUFFERING,
                            positionMs = pos,
                            durationMs = dur.coerceAtLeast(0L)
                        )

                        // Smooth Crossfade (Fade-Out at track end + Fade-In at track start) when enabled
                        val cfSec = _state.value.settings.crossfadeSeconds
                        val curTrackId = _state.value.currentSong?.id
                        if (cfSec > 0 && playing && dur > (cfSec * 1000L + 4000L) && _state.value.repeatMode != Player.REPEAT_MODE_ONE) {
                            val cfMs = cfSec * 1000L
                            val remaining = dur - pos
                            val hasNextTrack = c.hasNextMediaItem() || (_state.value.currentIndex + 1 < _state.value.queue.size)
                            if (curTrackId != lastCrossfadeTrackId) {
                                lastCrossfadeTrackId = curTrackId
                                crossfadeTriggeredTrackId = null
                            }
                            if (hasNextTrack && remaining in 1L..cfMs) {
                                val frac = (remaining.toFloat() / cfMs.toFloat()).coerceIn(0.05f, 1f)
                                c.volume = frac
                                if (remaining <= 450L && crossfadeTriggeredTrackId != curTrackId) {
                                    crossfadeTriggeredTrackId = curTrackId
                                    c.seekToNextMediaItem()
                                }
                            } else if (pos < cfMs.coerceAtMost(2500L)) {
                                val fadeInMs = cfMs.coerceAtMost(2500L).toFloat()
                                val frac = (0.18f + 0.82f * (pos.toFloat() / fadeInMs)).coerceIn(0.18f, 1f)
                                c.volume = frac
                            } else if (c.volume < 0.99f) {
                                c.volume = 1f
                            }
                        } else if (c.volume < 0.99f) {
                            c.volume = 1f
                        }

                        // Periodic PlayQueue Sync to server (only when enabled in Settings)
                        val nowMs = System.currentTimeMillis()
                        if (_state.value.settings.syncPlayQueue && playing && nowMs - lastQueueSyncMs > 15_000L && curTrackId != null) {
                            lastQueueSyncMs = nowMs
                            syncPlayQueueToServer()
                        }
                    }
                    delay(if (_state.value.settings.crossfadeSeconds > 0) 200 else 450)
                }
            }
        }
    }

    private var settingsSyncJob: Job? = null

    fun effectiveBitrateKbps(): Int =
        PrefsStore.resolveEffectiveBitRateKbps(context, _state.value.settings)

    fun updateSettings(newSettings: AppSettings, pushToServer: Boolean = true) {
        val prevCacheMb = _state.value.settings.audioCacheMaxMb
        prefs.saveSettings(newSettings)
        _state.value = _state.value.copy(
            settings = newSettings,
            remotePlayQueue = if (newSettings.syncPlayQueue) _state.value.remotePlayQueue else null
        )
        AudioEffectsManager.applySettings(newSettings)
        if (newSettings.audioCacheMaxMb != prevCacheMb) {
            scope.launch(Dispatchers.IO) {
                AudioCacheManager.updateMaxCacheSizeMb(context, newSettings.audioCacheMaxMb)
            }
        }
        if (pushToServer) {
            val client = activeClient
            if (client != null) {
                settingsSyncJob?.cancel()
                settingsSyncJob = scope.launch(Dispatchers.IO) {
                    delay(1500)
                    val json = prefs.exportSettingsJson(newSettings)
                    client.saveUserSettingsToServer(json)
                }
            }
        }
    }

    suspend fun backupSettingsToServer(client: SubsonicClient): Result<Unit> {
        val json = prefs.exportSettingsJson(_state.value.settings)
        return client.saveUserSettingsToServer(json)
    }

    suspend fun restoreSettingsFromServer(client: SubsonicClient, onlyIfFreshInstall: Boolean = false): Result<Boolean> {
        if (onlyIfFreshInstall && prefs.hasSavedSettings()) {
            return Result.success(false)
        }
        val res = client.loadUserSettingsFromServer()
        if (res.isFailure) return Result.failure(res.exceptionOrNull() ?: Exception("Lỗi tải cấu hình"))
        val raw = res.getOrNull() ?: return Result.success(false)
        val restored = prefs.importSettingsJson(raw, _state.value.settings) ?: return Result.success(false)
        updateSettings(restored, pushToServer = false)
        return Result.success(true)
    }

    fun clearLocalHistory() {
        prefs.clearRecentlyPlayed()
        _state.value = _state.value.copy(recentlyPlayedLocal = emptyList())
    }

    /**
     * Fully resets user-specific playback state, queue, local history, starred IDs,
     * and hidden playlists when signing out / switching Mirasonic accounts.
     */
    fun resetForAccountSwitch() {
        preloadJob?.cancel()
        radioJob?.cancel()
        AudioCacheManager.cancelActivePreload()
        controller?.stop()
        controller?.clearMediaItems()
        queueSongs.clear()
        activeClient = null
        // Preserve each account's persisted per-user history & hidden playlists;
        // only clear active in-memory playback state!
        _state.value = _state.value.copy(
            currentSong = null,
            currentBitmap = null,
            isPlaying = false,
            isBuffering = false,
            positionMs = 0L,
            durationMs = 0L,
            queue = emptyList(),
            currentIndex = -1,
            starredSongIds = emptySet(),
            recentlyPlayedLocal = emptyList()
        )
    }

    fun reloadForActiveAccount() {
        val userSettings = prefs.loadSettings()
        val userRecent = prefs.loadRecentlyPlayed()
        AudioEffectsManager.applySettings(userSettings)
        _state.value = _state.value.copy(
            recentlyPlayedLocal = userRecent,
            settings = userSettings
        )
    }

    fun seedRecentFromServerIfEmpty(songs: List<Song>) {
        if (_state.value.recentlyPlayedLocal.isNotEmpty() || songs.isEmpty()) return
        val seeded = prefs.seedRecentlyPlayedIfEmpty(songs)
        if (seeded.isNotEmpty()) {
            _state.value = _state.value.copy(recentlyPlayedLocal = seeded)
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepAfterCurrentTrack = false
        if (minutes <= 0) {
            sleepEndTimestampMs = 0L
            _state.value = _state.value.copy(sleepTimerRemainingSec = 0)
        } else {
            sleepEndTimestampMs = System.currentTimeMillis() + minutes * 60_000L
            _state.value = _state.value.copy(sleepTimerRemainingSec = minutes * 60)
        }
    }

    fun setSleepAfterCurrentTrack() {
        sleepEndTimestampMs = 0L
        sleepAfterCurrentTrack = true
        _state.value = _state.value.copy(sleepTimerRemainingSec = -1)
    }

    fun cancelSleepTimer() {
        sleepEndTimestampMs = 0L
        sleepAfterCurrentTrack = false
        _state.value = _state.value.copy(sleepTimerRemainingSec = 0)
    }

    private fun pauseAll() {
        val dlnaDev = _state.value.activeDlnaDevice
        if (dlnaDev != null) {
            scope.launch { dlnaManager.pause(dlnaDev) }
        }
        castSession?.remoteMediaClient?.pause()
        controller?.pause()
    }

    fun updateStarredIds(ids: Set<String>) {
        _state.value = _state.value.copy(starredSongIds = ids)
    }

    fun toggleStar(client: SubsonicClient, song: Song) {
        val current = _state.value.starredSongIds
        val wasStarred = current.contains(song.id)
        val updated = if (wasStarred) current - song.id else current + song.id
        _state.value = _state.value.copy(starredSongIds = updated)
        scope.launch {
            if (wasStarred) client.unstarSong(song.id) else client.starSong(song.id)
        }
    }

    fun downloadSong(client: SubsonicClient, song: Song, onComplete: (Boolean) -> Unit = {}) {
        if (_state.value.downloadingSongIds.contains(song.id)) return
        if (_state.value.downloadedSongIds.contains(song.id)) {
            onComplete(true)
            return
        }
        _state.value = _state.value.copy(
            downloadingSongIds = _state.value.downloadingSongIds + song.id
        )
        val bitrate = effectiveBitrateKbps()
        val url = client.getStreamUrl(song.id, bitrate)
        val key = AudioCacheManager.cacheKey(song.id, bitrate)
        scope.launch {
            val ok = AudioCacheManager.downloadFullTrack(context, url, key)
            if (ok) {
                prefs.markSongDownloaded(song.id)
                prefs.saveDownloadedSong(song)
                _state.value = _state.value.copy(
                    downloadingSongIds = _state.value.downloadingSongIds - song.id,
                    downloadedSongIds = _state.value.downloadedSongIds + song.id,
                    downloadedSongs = prefs.loadDownloadedSongs()
                )
            } else {
                _state.value = _state.value.copy(
                    downloadingSongIds = _state.value.downloadingSongIds - song.id
                )
            }
            onComplete(ok)
        }
    }

    fun downloadSongsBatch(client: SubsonicClient, songs: List<Song>, onDone: (Int, Int) -> Unit = { _, _ -> }) {
        val toDownload = songs.filterNot { it.id in _state.value.downloadedSongIds || it.id in _state.value.downloadingSongIds }
        if (toDownload.isEmpty()) {
            onDone(0, 0)
            return
        }
        scope.launch {
            var successCount = 0
            val bitrate = effectiveBitrateKbps()
            for (s in toDownload) {
                _state.value = _state.value.copy(downloadingSongIds = _state.value.downloadingSongIds + s.id)
                val url = client.getStreamUrl(s.id, bitrate)
                val key = AudioCacheManager.cacheKey(s.id, bitrate)
                val ok = AudioCacheManager.downloadFullTrack(context, url, key)
                if (ok) {
                    successCount++
                    prefs.markSongDownloaded(s.id)
                    prefs.saveDownloadedSong(s)
                    _state.value = _state.value.copy(
                        downloadingSongIds = _state.value.downloadingSongIds - s.id,
                        downloadedSongIds = _state.value.downloadedSongIds + s.id,
                        downloadedSongs = prefs.loadDownloadedSongs()
                    )
                } else {
                    _state.value = _state.value.copy(downloadingSongIds = _state.value.downloadingSongIds - s.id)
                }
            }
            onDone(successCount, toDownload.size)
        }
    }

    fun removeDownloadedSong(songId: String) {
        prefs.removeDownloadedSong(songId)
        _state.value = _state.value.copy(
            downloadedSongIds = prefs.loadDownloadedSongIds(),
            downloadedSongs = prefs.loadDownloadedSongs()
        )
    }

    fun clearDownloadedFlags() {
        prefs.clearDownloadedSongIds()
        _state.value = _state.value.copy(downloadedSongIds = emptySet(), downloadedSongs = emptyList())
    }

    fun syncPlayQueueToServer() {
        if (!_state.value.settings.syncPlayQueue) return
        val client = activeClient ?: return
        val st = _state.value
        val cur = st.currentSong ?: return
        if (st.queue.isEmpty()) return
        val ids = st.queue.map { it.id }
        val pos = st.positionMs.coerceAtLeast(0L)
        scope.launch {
            client.savePlayQueue(ids, cur.id, pos)
        }
    }

    fun fetchRemotePlayQueue(client: SubsonicClient) {
        if (!_state.value.settings.syncPlayQueue) {
            _state.value = _state.value.copy(remotePlayQueue = null)
            return
        }
        scope.launch {
            val remote = client.getPlayQueue()
            if (remote != null && remote.songs.isNotEmpty()) {
                val curPlayingId = _state.value.currentSong?.id
                if (curPlayingId == null || curPlayingId != remote.currentId) {
                    _state.value = _state.value.copy(remotePlayQueue = remote)
                }
            }
        }
    }

    fun resumeRemotePlayQueue(client: SubsonicClient) {
        val remote = _state.value.remotePlayQueue ?: return
        val startIdx = remote.songs.indexOfFirst { it.id == remote.currentId }.coerceAtLeast(0)
        _state.value = _state.value.copy(remotePlayQueue = null)
        playQueue(client, remote.songs, startIdx, remote.positionMs)
    }

    fun dismissRemotePlayQueue() {
        _state.value = _state.value.copy(remotePlayQueue = null)
    }

    fun toggleShuffle() {
        val nextVal = !_state.value.shuffleEnabled
        _state.value = _state.value.copy(shuffleEnabled = nextVal)
        controller?.shuffleModeEnabled = nextVal
    }

    fun cycleRepeatMode() {
        val nextMode = when (_state.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        _state.value = _state.value.copy(repeatMode = nextMode)
        controller?.repeatMode = nextMode
    }

    enum class PlayNextResult { ADDED, MOVED_NEXT, ALREADY_NEXT }

    fun playNextInQueue(client: SubsonicClient, song: Song): PlayNextResult {
        if (queueSongs.isEmpty() || _state.value.currentSong == null) {
            playQueue(client, listOf(song), 0)
            return PlayNextResult.ADDED
        }
        val curIdx = _state.value.currentIndex
        val existingIdx = queueSongs.indexOfFirst { it.id == song.id }
        if (existingIdx != -1) {
            // Already playing right now or already queued as the immediate next track
            if (existingIdx == curIdx || existingIdx == curIdx + 1) {
                return PlayNextResult.ALREADY_NEXT
            }
            val targetIdx = if (existingIdx > curIdx) {
                (curIdx + 1).coerceIn(0, queueSongs.lastIndex)
            } else {
                curIdx.coerceIn(0, queueSongs.lastIndex)
            }
            moveQueueItem(existingIdx, targetIdx)
            return PlayNextResult.MOVED_NEXT
        }
        val insertIdx = (curIdx + 1).coerceIn(0, queueSongs.size)
        queueSongs.add(insertIdx, song)
        _state.value = _state.value.copy(queue = queueSongs.toList())
        if (_state.value.activeDlnaDevice == null && castSession == null) {
            scope.launch {
                val artBytes = client.fetchCoverArtBytes(song.coverArtId)
                controller?.addMediaItem(insertIdx, buildMediaItem(client, song, artBytes))
                scheduleNextTrackAudioPreload(_state.value.currentIndex)
            }
        }
        return PlayNextResult.ADDED
    }

    fun addToQueueEnd(client: SubsonicClient, song: Song): Boolean {
        if (queueSongs.any { it.id == song.id }) {
            return false
        }
        if (queueSongs.isEmpty() || _state.value.currentSong == null) {
            playQueue(client, listOf(song), 0)
            return true
        }
        queueSongs.add(song)
        _state.value = _state.value.copy(queue = queueSongs.toList())
        if (_state.value.activeDlnaDevice == null && castSession == null) {
            scope.launch {
                val artBytes = client.fetchCoverArtBytes(song.coverArtId)
                controller?.addMediaItem(buildMediaItem(client, song, artBytes))
            }
        }
        return true
    }

    fun jumpToQueueIndex(index: Int) {
        val client = activeClient ?: return
        if (index !in queueSongs.indices) return
        if (_state.value.activeDlnaDevice != null || castSession != null) {
            playQueue(client, queueSongs.toList(), index)
        } else {
            controller?.seekToDefaultPosition(index)
            controller?.play()
        }
    }

    /**
     * Moves a song from `fromIndex` to `toIndex` inside the queue (e.g. pulling a track up to play sooner).
     */
    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in queueSongs.indices || toIndex !in queueSongs.indices || fromIndex == toIndex) return
        val moved = queueSongs.removeAt(fromIndex)
        queueSongs.add(toIndex, moved)

        val curIdx = _state.value.currentIndex
        val newCurIdx = when {
            curIdx == fromIndex -> toIndex
            fromIndex < curIdx && toIndex >= curIdx -> curIdx - 1
            fromIndex > curIdx && toIndex <= curIdx -> curIdx + 1
            else -> curIdx
        }

        _state.value = _state.value.copy(
            queue = queueSongs.toList(),
            currentIndex = newCurIdx
        )

        if (_state.value.activeDlnaDevice == null && castSession == null) {
            controller?.moveMediaItem(fromIndex, toIndex)
            activeClient?.let { client ->
                val nextIdx = newCurIdx + 1
                if (nextIdx in queueSongs.indices) {
                    scheduleNextTrackAudioPreload(newCurIdx)
                    prewarmTrack(nextIdx)
                }
            }
        }
    }

    /**
     * Removes a song at `index` from the queue and automatically fetches a replacement song
     * to append at the bottom of the queue when possible.
     */
    fun removeQueueAtAndRefill(index: Int) {
        if (index !in queueSongs.indices) return
        val client = activeClient
        val removed = queueSongs.removeAt(index)
        val curIdx = _state.value.currentIndex

        val isPlayingRemoved = (index == curIdx)
        val updatedCurIdx = when {
            queueSongs.isEmpty() -> -1
            index < curIdx -> (curIdx - 1).coerceAtLeast(0)
            index == curIdx -> index.coerceAtMost(queueSongs.size - 1)
            else -> curIdx
        }

        _state.value = _state.value.copy(
            queue = queueSongs.toList(),
            currentIndex = updatedCurIdx,
            currentSong = if (updatedCurIdx in queueSongs.indices) queueSongs[updatedCurIdx] else null
        )

        if (_state.value.activeDlnaDevice == null && castSession == null) {
            val c = controller
            if (c != null && index < c.mediaItemCount) {
                if (isPlayingRemoved && queueSongs.isNotEmpty()) {
                    val nextMediaItems = queueSongs.mapIndexed { i, s ->
                        val bytes = if (i == updatedCurIdx) client!!.getCachedCoverArtBytes(s.coverArtId) else null
                        buildMediaItem(client!!, s, bytes)
                    }
                    c.setMediaItems(nextMediaItems, updatedCurIdx, 0L)
                    c.prepare()
                    if (_state.value.isPlaying) c.play()
                } else {
                    c.removeMediaItem(index)
                }
            }
        } else if (isPlayingRemoved && client != null && updatedCurIdx in queueSongs.indices) {
            playQueue(client, queueSongs.toList(), updatedCurIdx)
        }

        if (client != null && queueSongs.isNotEmpty()) {
            scope.launch {
                val existingIds = queueSongs.map { it.id }.toHashSet()
                existingIds.add(removed.id)
                val seed = queueSongs.getOrNull(updatedCurIdx) ?: queueSongs.last()
                val candidates = client.getSimilarSongs(seed, 10)
                val replacement = candidates.firstOrNull { !existingIds.contains(it.id) }
                    ?: client.getRandomSongs(10).firstOrNull { !existingIds.contains(it.id) }

                if (replacement != null) {
                    queueSongs.add(replacement)
                    _state.value = _state.value.copy(queue = queueSongs.toList())
                    if (_state.value.activeDlnaDevice == null && castSession == null) {
                        val artBytes = client.fetchCoverArtBytes(replacement.coverArtId)
                        controller?.addMediaItem(buildMediaItem(client, replacement, artBytes))
                    }
                }
            }
        }
    }

    private fun recordPlayed(client: SubsonicClient, song: Song) {
        prefs.addRecentlyPlayed(song)
        _state.value = _state.value.copy(recentlyPlayedLocal = prefs.loadRecentlyPlayed())
        scope.launch {
            delay(3_000)
            if (_state.value.currentSong?.id == song.id) {
                client.scrobble(song.id)
            }
        }
    }

    // --- UPnP / DLNA Public Controls (for Edifier MS50A) ---

    fun scanDlnaDevices() {
        scope.launch {
            _state.value = _state.value.copy(isScanningDlna = true)
            val devices = dlnaManager.discoverRenderers(2800L)
            _state.value = _state.value.copy(
                dlnaDevices = devices,
                isScanningDlna = false
            )
        }
    }

    fun selectDlnaDevice(device: DlnaDevice) {
        scope.launch {
            controller?.pause()
            try {
                castContext?.sessionManager?.endCurrentSession(true)
            } catch (_: Throwable) {
            }

            dlnaWasPlaying = false
            dlnaAutoAdvanceLock = false
            val vol = dlnaManager.getVolume(device) ?: 50
            _state.value = _state.value.copy(
                activeDlnaDevice = device,
                castDeviceName = "${device.name} (DLNA)",
                dlnaVolume = vol
            )

            val song = _state.value.currentSong
            val client = activeClient
            if (song != null && client != null) {
                loadSongOnDlna(device, client, song)
            }
        }
    }

    fun disconnectRemotePlayback() {
        scope.launch {
            val prevDlna = _state.value.activeDlnaDevice
            val lastPos = _state.value.positionMs
            if (prevDlna != null) {
                dlnaManager.stop(prevDlna)
            }
            try {
                castContext?.sessionManager?.endCurrentSession(true)
            } catch (_: Throwable) {
            }
            castNotificationManager.dismiss()
            _state.value = _state.value.copy(
                activeDlnaDevice = null,
                castDeviceName = null
            )

            val idx = _state.value.currentIndex
            val client = activeClient
            if (client != null && idx in queueSongs.indices) {
                playQueueLocal(client, queueSongs.toList(), idx, lastPos)
            }
        }
    }

    fun setDlnaVolume(volume0To100: Int) {
        val dev = _state.value.activeDlnaDevice ?: return
        val v = volume0To100.coerceIn(0, 100)
        _state.value = _state.value.copy(dlnaVolume = v)
        scope.launch {
            dlnaManager.setVolume(dev, v)
        }
    }

    fun isRemoteCasting(): Boolean {
        return _state.value.activeDlnaDevice != null || castSession != null
    }

    /**
     * Maps physical phone Volume Up / Volume Down buttons directly to the active
     * DLNA/UPnP speaker (e.g. Edifier MS50A) or Google Cast device.
     */
    fun adjustRemoteVolume(deltaPercent: Int): Boolean {
        val dlnaDev = _state.value.activeDlnaDevice
        if (dlnaDev != null) {
            val nextVol = (_state.value.dlnaVolume + deltaPercent).coerceIn(0, 100)
            _state.value = _state.value.copy(
                dlnaVolume = nextVol,
                remoteVolumeHud = dlnaDev.name to nextVol,
                remoteVolumeHudSeq = _state.value.remoteVolumeHudSeq + 1
            )
            scope.launch {
                dlnaManager.setVolume(dlnaDev, nextVol)
            }
            return true
        }
        val session = castSession
        if (session != null) {
            val curPct = runCatching { (session.volume * 100.0).toInt() }.getOrDefault(_state.value.dlnaVolume)
            val nextPct = (curPct + deltaPercent).coerceIn(0, 100)
            runCatching { session.setVolume(nextPct / 100.0) }
            val devName = session.castDevice?.friendlyName ?: "Google Cast"
            _state.value = _state.value.copy(
                dlnaVolume = nextPct,
                remoteVolumeHud = devName to nextPct,
                remoteVolumeHudSeq = _state.value.remoteVolumeHudSeq + 1
            )
            return true
        }
        return false
    }

    private suspend fun loadSongOnDlna(device: DlnaDevice, client: SubsonicClient, song: Song) {
        dlnaWasPlaying = false
        dlnaAutoAdvanceLock = false
        val mime = song.contentType.takeIf { it.isNotBlank() } ?: when (song.normalizedFormat) {
            "FLAC" -> "audio/flac"
            "MP3" -> "audio/mpeg"
            "WAV" -> "audio/wav"
            else -> "audio/mp4"
        }
        dlnaManager.playUri(
            device = device,
            streamUrl = client.getStreamUrl(song.id, effectiveBitrateKbps()),
            title = song.title,
            artist = song.artist,
            album = song.album.ifBlank { song.artist },
            coverUrl = client.getCoverArtUrl(song.coverArtId, 600),
            mimeType = mime
        )
        syncCastNotification(force = true)
        refreshCastNotificationArtwork(client, song)
    }

    // --- Google Cast Helpers ---

    @Suppress("DEPRECATION")
    private fun initCastSafely() {
        try {
            val ctx = CastContext.getSharedInstance(context)
            castContext = ctx
            ctx.sessionManager.addSessionManagerListener(castListener, CastSession::class.java)
            ctx.sessionManager.currentCastSession?.let { active ->
                if (active.isConnected) {
                    castSession = active
                    _state.value = _state.value.copy(
                        castDeviceName = active.castDevice?.friendlyName ?: "Google Cast"
                    )
                }
            }
        } catch (_: Throwable) {
            castContext = null
        }
    }

    private fun onCastConnected(session: CastSession) {
        val prevDlna = _state.value.activeDlnaDevice
        if (prevDlna != null) {
            scope.launch { dlnaManager.stop(prevDlna) }
        }
        castSession = session
        val name = session.castDevice?.friendlyName ?: "Google Cast"
        _state.value = _state.value.copy(
            activeDlnaDevice = null,
            castDeviceName = name
        )

        val localPos = controller?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
        controller?.pause()

        val currentSong = _state.value.currentSong
        val client = activeClient
        if (currentSong != null && client != null) {
            loadSongOnCast(client, currentSong, localPos)
        }
    }

    private fun onCastDisconnected() {
        val lastPos = castSession?.remoteMediaClient?.approximateStreamPosition?.coerceAtLeast(0L)
            ?: _state.value.positionMs
        castSession = null
        if (_state.value.activeDlnaDevice == null) {
            castNotificationManager.dismiss()
            _state.value = _state.value.copy(castDeviceName = null)
            val idx = _state.value.currentIndex
            val client = activeClient
            if (client != null && idx in queueSongs.indices) {
                playQueueLocal(client, queueSongs.toList(), idx, startPosMs = lastPos)
            }
        }
    }

    private fun loadSongOnCast(client: SubsonicClient, song: Song, startPosMs: Long = 0L) {
        val remote = castSession?.remoteMediaClient ?: return
        val metadata = CastMediaMetadata(CastMediaMetadata.MEDIA_TYPE_MUSIC_TRACK).apply {
            putString(CastMediaMetadata.KEY_TITLE, song.title)
            putString(CastMediaMetadata.KEY_ARTIST, song.artist)
            putString(CastMediaMetadata.KEY_ALBUM_TITLE, song.album.ifBlank { song.artist })
            client.getCoverArtUrl(song.coverArtId, 600)?.let { url ->
                addImage(WebImage(Uri.parse(url)))
            }
        }
        val mime = song.contentType.takeIf { it.isNotBlank() } ?: "audio/mp4"
        val mediaInfo = MediaInfo.Builder(client.getStreamUrl(song.id, effectiveBitrateKbps()))
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(mime)
            .setMetadata(metadata)
            .build()

        val loadReq = MediaLoadRequestData.Builder()
            .setMediaInfo(mediaInfo)
            .setAutoplay(true)
            .setCurrentTime(startPosMs)
            .build()

        castAutoAdvanceLock = false
        remote.load(loadReq)
        syncCastNotification(force = true)
        refreshCastNotificationArtwork(client, song)
    }

    // --- Local Media3 Playback (Synchronous Bitmap Embedding for DUDU Launcher) ---

    private suspend fun connectController() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, KhoaFyPlaybackService::class.java))
        val c = MediaController.Builder(context, token).buildAsync().await()
        c.shuffleModeEnabled = _state.value.shuffleEnabled
        c.repeatMode = _state.value.repeatMode
        c.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (castSession == null && _state.value.activeDlnaDevice == null) {
                    _state.value = _state.value.copy(isPlaying = isPlaying)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (castSession == null && _state.value.activeDlnaDevice == null) {
                    _state.value = _state.value.copy(
                        isBuffering = playbackState == Player.STATE_BUFFERING
                    )
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (castSession != null || _state.value.activeDlnaDevice != null) return
                if (sleepAfterCurrentTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    c.pause()
                    cancelSleepTimer()
                    return
                }
                val idx = c.currentMediaItemIndex
                val song = queueSongs.getOrNull(idx)
                if (song != null) {
                    _state.value = _state.value.copy(
                        currentSong = song,
                        currentIndex = idx
                    )
                    activeClient?.let { recordPlayed(it, song) }
                    scope.launch { refreshBitmapAndPrewarm(idx) }
                    scheduleNextTrackAudioPreload(idx)
                    ensureAutoPlayQueue(idx)
                } else if (mediaItem != null) {
                    syncStateFromController(c)
                }
            }
        })
        controller = c
        syncStateFromController(c)
    }

    fun attachClient(client: SubsonicClient) {
        activeClient = client
        syncFromControllerIfNeeded()
    }

    fun syncFromControllerIfNeeded() {
        val c = controller
        if (c == null) {
            scope.launch { connectController() }
            return
        }
        if (castSession == null && _state.value.activeDlnaDevice == null &&
            (_state.value.currentSong == null || queueSongs.isEmpty()) &&
            c.mediaItemCount > 0
        ) {
            syncStateFromController(c)
        }
    }

    private fun songFromMediaItem(item: MediaItem, knownById: Map<String, Song>): Song {
        val id = item.mediaId.ifBlank { item.localConfiguration?.uri?.toString().orEmpty() }
        knownById[id]?.let { return it }
        val meta = item.mediaMetadata
        val title = meta.title?.toString()?.takeIf { it.isNotBlank() } ?: "Không tên"
        val artist = meta.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Nghệ sĩ không rõ"
        val album = meta.albumTitle?.toString().orEmpty()
        return Song(
            id = id,
            title = title,
            artist = artist,
            album = album,
            coverArtId = id,
            durationSec = 0
        )
    }

    private fun syncStateFromController(c: MediaController) {
        if (castSession != null || _state.value.activeDlnaDevice != null) return
        val count = c.mediaItemCount
        if (count <= 0) return

        val knownById = HashMap<String, Song>()
        prefs.loadDownloadedSongs().forEach { knownById[it.id] = it }
        prefs.loadRecentlyPlayed().forEach { knownById[it.id] = it }
        _state.value.queue.forEach { knownById[it.id] = it }
        _state.value.currentSong?.let { knownById[it.id] = it }

        val restored = buildList {
            for (i in 0 until count) {
                add(songFromMediaItem(c.getMediaItemAt(i), knownById))
            }
        }
        val curIdx = c.currentMediaItemIndex.coerceIn(0, restored.lastIndex)
        val curSong = restored[curIdx]
        val dur = c.duration.takeIf { it > 0 } ?: (curSong.durationSec * 1000L)
        val pos = c.currentPosition.coerceAtLeast(0L)

        queueSongs = restored.toMutableList()
        _state.value = _state.value.copy(
            currentSong = curSong,
            queue = restored,
            currentIndex = curIdx,
            isPlaying = c.isPlaying,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            positionMs = pos,
            durationMs = dur.coerceAtLeast(0L)
        )
        scope.launch { refreshBitmapAndPrewarm(curIdx) }
    }

    /**
     * Plays a single chosen song (e.g. from Search) immediately at 0ms delay,
     * then automatically fetches & appends similar songs (Radio) so playback continues seamlessly.
     */
    fun playSingleWithRadio(client: SubsonicClient, song: Song, forceRadio: Boolean = false) {
        radioJob?.cancel()
        playQueue(client, listOf(song), 0)
        if (forceRadio || _state.value.settings.autoPlaySimilar) {
            appendSimilarSongsFor(client, song)
        }
    }

    private fun ensureAutoPlayQueue(currentIndex: Int) {
        if (!_state.value.settings.autoPlaySimilar) return
        if (_state.value.repeatMode != Player.REPEAT_MODE_OFF) return
        val client = activeClient ?: return
        val currentSong = queueSongs.getOrNull(currentIndex) ?: return
        // When reaching the last track (or 1 track before end), fetch more similar tracks
        if (currentIndex >= queueSongs.size - 1) {
            appendSimilarSongsFor(client, currentSong)
        }
    }

    private suspend fun waitUntilPlayingOrTimeout(maxWaitMs: Long = 6_000L) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < maxWaitMs) {
            val c = controller
            if (_state.value.activeDlnaDevice != null || castSession != null) {
                if (_state.value.isPlaying) break
            } else if (c != null && (c.isPlaying || c.playbackState == Player.STATE_READY)) {
                break
            }
            delay(250)
        }
    }

    private fun appendSimilarSongsFor(client: SubsonicClient, seed: Song) {
        radioJob?.cancel()
        radioJob = scope.launch {
            // Wait until the first track starts playing so Mirasonic dedicates 100% bandwidth/CPU to audio first
            waitUntilPlayingOrTimeout(6_000L)
            delay(600)
            if (_state.value.currentSong?.id != seed.id && queueSongs.none { it.id == seed.id }) return@launch
            val similar = client.getSimilarSongs(seed, 25)
            if (similar.isEmpty()) return@launch
            // Make sure the user didn't switch to a completely different queue while loading
            val existingIds = queueSongs.map { it.id }.toHashSet()
            val toAdd = similar.filter { existingIds.add(it.id) }
            if (toAdd.isEmpty()) return@launch

            queueSongs.addAll(toAdd)
            _state.value = _state.value.copy(queue = queueSongs.toList())

            if (_state.value.activeDlnaDevice == null && castSession == null) {
                val mediaItems = toAdd.map { s ->
                    buildMediaItem(client, s, null)
                }
                controller?.addMediaItems(mediaItems)
            }

            // Preload the next track right away so gapless transition is instant
            val curIdx = _state.value.currentIndex
            if (curIdx >= 0) {
                scheduleNextTrackAudioPreload(curIdx)
                prewarmTrack(curIdx + 1)
            }
        }
    }

    fun playQueue(client: SubsonicClient, songs: List<Song>, startIndex: Int, startPosMs: Long = 0L) {
        activeClient = client
        queueSongs = songs.toMutableList()
        val targetSong = songs.getOrNull(startIndex) ?: return
        recordPlayed(client, targetSong)

        val dlnaDev = _state.value.activeDlnaDevice
        if (dlnaDev != null) {
            scope.launch {
                val artBytes = client.fetchCoverArtBytes(targetSong.coverArtId)
                val bmp = artBytes?.let {
                    withContext(Dispatchers.Default) {
                        BitmapFactory.decodeByteArray(it, 0, it.size)
                    }
                }
                _state.value = _state.value.copy(
                    currentSong = targetSong,
                    currentBitmap = bmp,
                    queue = songs,
                    currentIndex = startIndex,
                    positionMs = 0L,
                    durationMs = targetSong.durationSec * 1000L
                )
                loadSongOnDlna(dlnaDev, client, targetSong)
                if (songs.size == 1) {
                    ensureAutoPlayQueue(startIndex)
                }
            }
            return
        }

        if (castSession != null) {
            scope.launch {
                val artBytes = client.fetchCoverArtBytes(targetSong.coverArtId)
                val bmp = artBytes?.let {
                    withContext(Dispatchers.Default) {
                        BitmapFactory.decodeByteArray(it, 0, it.size)
                    }
                }
                _state.value = _state.value.copy(
                    currentSong = targetSong,
                    currentBitmap = bmp,
                    queue = songs,
                    currentIndex = startIndex,
                    positionMs = 0L,
                    durationMs = targetSong.durationSec * 1000L
                )
                loadSongOnCast(client, targetSong, startPosMs)
                if (songs.size == 1) {
                    ensureAutoPlayQueue(startIndex)
                }
            }
            return
        }

        playQueueLocal(client, songs, startIndex, startPosMs)
    }

    private fun playQueueLocal(client: SubsonicClient, songs: List<Song>, startIndex: Int, startPosMs: Long) {
        val targetSong = songs.getOrNull(startIndex) ?: return
        scope.launch {
            connectController()
            val c = controller ?: return@launch

            // Instant 0ms RAM lookup — NEVER block playback start waiting for cover art download!
            val cachedBytes = client.getCachedCoverArtBytes(targetSong.coverArtId)
            val cachedBmp = cachedBytes?.let {
                withContext(Dispatchers.Default) {
                    BitmapFactory.decodeByteArray(it, 0, it.size)
                }
            }

            val mediaItems = songs.mapIndexed { idx, song ->
                // Only embed raw artworkData bytes for the active track to keep Binder IPC instant
                val bytesForThis = if (idx == startIndex) cachedBytes else null
                buildMediaItem(client, song, bytesForThis)
            }

            _state.value = _state.value.copy(
                currentSong = targetSong,
                currentBitmap = cachedBmp,
                isBuffering = true,
                queue = songs,
                currentIndex = startIndex,
                positionMs = startPosMs,
                durationMs = targetSong.durationSec * 1000L
            )

            // Start playback IMMEDIATELY
            c.setMediaItems(mediaItems, startIndex, startPosMs)
            c.prepare()
            c.play()

            // Fetch cover art asynchronously for Spotify gradient + DUDU Launcher
            if (cachedBytes == null) {
                launch { refreshBitmapAndPrewarm(startIndex) }
            } else {
                prewarmTrack(startIndex + 1)
            }

            // Pre-cache the next track's audio to disk while this track plays (Tempus-style)
            scheduleNextTrackAudioPreload(startIndex)
            if (songs.size == 1) {
                ensureAutoPlayQueue(startIndex)
            }
        }
    }

    private fun scheduleNextTrackAudioPreload(currentIndex: Int) {
        preloadJob?.cancel()
        AudioCacheManager.cancelActivePreload()
        val client = activeClient ?: return
        val total = queueSongs.size
        if (total <= 1) return

        // Build rolling list of up to 2 upcoming tracks so consecutive Next taps start in 0ms
        val upcomingIndices = mutableListOf<Int>()
        for (offset in 1..2) {
            val cand = currentIndex + offset
            when {
                cand in queueSongs.indices -> upcomingIndices.add(cand)
                _state.value.repeatMode == Player.REPEAT_MODE_ALL -> {
                    val wrapped = cand % total
                    if (wrapped != currentIndex && wrapped !in upcomingIndices) {
                        upcomingIndices.add(wrapped)
                    }
                }
            }
        }
        if (upcomingIndices.isEmpty()) return

        val bitrate = effectiveBitrateKbps()
        val targets = upcomingIndices.mapNotNull { idx ->
            val song = queueSongs.getOrNull(idx) ?: return@mapNotNull null
            Triple(
                client.getStreamUrl(song.id, bitrate, isPreload = true),
                AudioCacheManager.cacheKey(song.id, bitrate),
                song.isLossless && bitrate == 0
            )
        }

        preloadJob = scope.launch {
            // Wait until current track is playing with >= 8s buffered ahead (or 2s played)
            val start = System.currentTimeMillis()
            while (System.currentTimeMillis() - start < 15_000L) {
                val c = controller
                if (c != null && c.isPlaying) {
                    val aheadMs = c.bufferedPosition - c.currentPosition
                    if (aheadMs >= 8_000L || c.currentPosition >= 2_000L) {
                        break
                    }
                }
                delay(300)
            }
            if (_state.value.currentIndex != currentIndex) return@launch

            targets.forEachIndexed { pos, (url, key, isLossless) ->
                if (_state.value.currentIndex != currentIndex) return@launch
                AudioCacheManager.preloadTrack(
                    context = context,
                    streamUrl = url,
                    key = key,
                    isLossless = isLossless,
                    fastHeadOnly = (pos > 0)
                )
            }
        }
    }

    private suspend fun refreshBitmapAndPrewarm(index: Int) {
        val client = activeClient ?: return
        val c = controller ?: return
        val song = queueSongs.getOrNull(index) ?: return

        // Wait briefly for stream startup so cover art fetch doesn't compete with initial audio packets
        waitUntilPlayingOrTimeout(4_000L)
        if (_state.value.currentIndex != index) return

        val artBytes = client.fetchCoverArtBytes(song.coverArtId)
        val bmp = artBytes?.let {
            withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(it, 0, it.size)
            }
        }
        if (_state.value.currentIndex == index) {
            _state.value = _state.value.copy(currentBitmap = bmp)
        }

        // Only embed Bitmap into MediaSession once STATE_READY so we never disrupt buffering
        if (artBytes != null && index in 0 until c.mediaItemCount && c.playbackState == Player.STATE_READY) {
            val currentItem = c.getMediaItemAt(index)
            if (currentItem.mediaMetadata.artworkData == null && currentItem.mediaId == song.id) {
                c.replaceMediaItem(index, buildMediaItem(client, song, artBytes))
            }
        }

        prewarmTrack(index + 1)
    }

    private fun prewarmTrack(nextIndex: Int) {
        val client = activeClient ?: return
        val c = controller ?: return
        val nextSong = queueSongs.getOrNull(nextIndex) ?: return
        scope.launch {
            val bytes = client.fetchCoverArtBytes(nextSong.coverArtId) ?: return@launch
            if (nextIndex in 0 until c.mediaItemCount) {
                val existing = c.getMediaItemAt(nextIndex)
                if (existing.mediaMetadata.artworkData == null) {
                    c.replaceMediaItem(nextIndex, buildMediaItem(client, nextSong, bytes))
                }
            }
        }
    }

    private fun buildMediaItem(client: SubsonicClient, song: Song, artBytes: ByteArray?): MediaItem {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album.ifBlank { song.artist })

        val artUrl = client.getCoverArtUrl(song.coverArtId, 600)
        if (artUrl != null) {
            metaBuilder.setArtworkUri(Uri.parse(artUrl))
        }
        if (artBytes != null && artBytes.isNotEmpty()) {
            metaBuilder.setArtworkData(artBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }

        val bitrate = effectiveBitrateKbps()
        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(client.getStreamUrl(song.id, bitrate))
            .setCustomCacheKey(AudioCacheManager.cacheKey(song.id, bitrate))
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    fun togglePlayPause() {
        val dlnaDev = _state.value.activeDlnaDevice
        if (dlnaDev != null) {
            scope.launch {
                if (_state.value.isPlaying) {
                    dlnaManager.pause(dlnaDev)
                } else {
                    dlnaManager.play(dlnaDev)
                }
            }
            return
        }
        val remote = castSession?.remoteMediaClient
        if (remote != null) {
            if (remote.isPlaying) remote.pause() else remote.play()
            return
        }
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun seekTo(ms: Long) {
        val target = ms.coerceAtLeast(0L)
        val dlnaDev = _state.value.activeDlnaDevice
        if (dlnaDev != null) {
            _state.value = _state.value.copy(positionMs = target)
            scope.launch { dlnaManager.seek(dlnaDev, target) }
            return
        }
        val remote = castSession?.remoteMediaClient
        if (remote != null) {
            remote.seek(MediaSeekOptions.Builder().setPosition(target).build())
            _state.value = _state.value.copy(positionMs = target)
            return
        }
        controller?.seekTo(target)
        _state.value = _state.value.copy(positionMs = target)
    }

    fun next(autoAdvance: Boolean = false) {
        if (_state.value.activeDlnaDevice != null || castSession != null) {
            val client = activeClient ?: return
            if (queueSongs.isEmpty()) return
            val curIdx = _state.value.currentIndex
            val nextIdx = when {
                autoAdvance && _state.value.repeatMode == Player.REPEAT_MODE_ONE -> curIdx
                _state.value.shuffleEnabled && queueSongs.size > 1 -> {
                    (queueSongs.indices - curIdx).random()
                }
                curIdx + 1 < queueSongs.size -> curIdx + 1
                _state.value.repeatMode == Player.REPEAT_MODE_ALL -> 0
                else -> return
            }
            playQueue(client, queueSongs.toList(), nextIdx)
            return
        }
        val c = controller ?: return
        if (c.hasNextMediaItem()) c.seekToNextMediaItem()
    }

    fun previous() {
        if (_state.value.activeDlnaDevice != null || castSession != null) {
            val client = activeClient ?: return
            val curPos = _state.value.positionMs
            val prevIdx = _state.value.currentIndex - 1
            if (curPos > 3000L) {
                seekTo(0L)
            } else if (prevIdx in queueSongs.indices) {
                playQueue(client, queueSongs.toList(), prevIdx)
            } else {
                seekTo(0L)
            }
            return
        }
        val c = controller ?: return
        if (c.currentPosition > 3000L) {
            c.seekTo(0L)
        } else if (c.hasPreviousMediaItem()) {
            c.seekToPreviousMediaItem()
        } else {
            c.seekTo(0L)
        }
    }

    fun release() {
        try {
            castContext?.sessionManager?.removeSessionManagerListener(castListener, CastSession::class.java)
        } catch (_: Throwable) {}
        preloadJob?.cancel()
        radioJob?.cancel()
        AudioCacheManager.cancelActivePreload()
        castNotificationManager.dismiss()
        controller?.release()
        controller = null
    }
}

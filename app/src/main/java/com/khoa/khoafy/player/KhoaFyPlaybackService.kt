package com.khoa.khoafy.player

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.khoa.khoafy.MainActivity
import com.khoa.khoafy.data.PrefsStore
import com.khoa.khoafy.data.Song
import com.khoa.khoafy.data.SubsonicClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.future
import java.util.concurrent.ConcurrentHashMap

@OptIn(UnstableApi::class)
class KhoaFyPlaybackService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // In-memory lookup for Android Auto item selection & queue expansion
    private val songById = ConcurrentHashMap<String, Song>()
    private val parentTracksBySongId = ConcurrentHashMap<String, List<Song>>()
    private val searchResultsByQuery = ConcurrentHashMap<String, List<Song>>()

    companion object {
        private const val ROOT_ID = "khoafy_root"
        private const val TAB_HOME = "tab_home"
        private const val TAB_PLAYLISTS = "tab_playlists"
        private const val TAB_ALBUMS = "tab_albums"
        private const val TAB_ARTISTS = "tab_artists"

        private const val SEC_RECENT = "sec_recent"
        private const val SEC_LIKED = "sec_liked"
        private const val SEC_DOWNLOADED = "sec_downloaded"
        private const val SEC_RANDOM = "sec_random"
    }

    private fun buildClientOrNull(): SubsonicClient? {
        val cfg = PrefsStore(applicationContext).loadConfig() ?: return null
        return SubsonicClient(cfg)
    }

    private fun browsableItem(
        id: String,
        title: String,
        subtitle: String? = null,
        artUrl: String? = null,
        mediaType: Int = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
    ): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .apply {
                if (!subtitle.isNullOrBlank()) setSubtitle(subtitle)
                if (!artUrl.isNullOrBlank()) setArtworkUri(Uri.parse(artUrl))
            }
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(mediaType)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(meta)
            .build()
    }

    private fun playableItem(client: SubsonicClient, song: Song, includeUri: Boolean = false): MediaItem {
        val artUrl = client.getCoverArtUrl(song.coverArtId, 500)
        val meta = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album.ifBlank { song.artist })
            .apply {
                if (!artUrl.isNullOrBlank()) setArtworkUri(Uri.parse(artUrl))
            }
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .build()

        val builder = MediaItem.Builder()
            .setMediaId(song.id)
            .setMediaMetadata(meta)

        if (includeUri) {
            val bitrate = PrefsStore(applicationContext).loadSettings().maxBitRateKbps
            val effBitrate = if (song.requiresServerTranscode && bitrate == 0) 320 else bitrate
            builder
                .setUri(client.getStreamUrl(song, bitrate))
                .setCustomCacheKey(AudioCacheManager.cacheKey(song.id, effBitrate))
        }
        return builder.build()
    }

    private fun cacheTrackList(client: SubsonicClient, songs: List<Song>): List<MediaItem> {
        songs.forEach { s ->
            songById[s.id] = s
            parentTracksBySongId[s.id] = songs
        }
        return songs.map { playableItem(client, it, includeUri = false) }
    }

    private fun paginate(items: List<MediaItem>, page: Int, pageSize: Int): ImmutableList<MediaItem> {
        if (items.isEmpty()) return ImmutableList.of()
        if (pageSize <= 0 || page < 0) return ImmutableList.copyOf(items)
        val from = (page * pageSize).coerceAtMost(items.size)
        val to = (from + pageSize).coerceAtMost(items.size)
        return ImmutableList.copyOf(items.subList(from, to))
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = browsableItem(ROOT_ID, "KhoaFy", mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = serviceScope.future {
            val prefs = PrefsStore(applicationContext)
            val client = buildClientOrNull()
            if (client == null) {
                return@future LibraryResult.ofItemList(ImmutableList.of(), params)
            }

            val items: List<MediaItem> = when {
                parentId == ROOT_ID -> listOf(
                    browsableItem(TAB_HOME, "Trang chủ", mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                    browsableItem(TAB_PLAYLISTS, "Playlist", mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
                    browsableItem(TAB_ALBUMS, "Album", mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
                    browsableItem(TAB_ARTISTS, "Nghệ sĩ", mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS)
                )

                parentId == TAB_HOME -> listOf(
                    browsableItem(SEC_RECENT, "Nghe gần đây", mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                    browsableItem(SEC_LIKED, "Bài hát đã thích", mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                    browsableItem(SEC_DOWNLOADED, "Nhạc đã tải (Offline)", mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                    browsableItem(SEC_RANDOM, "Phát ngẫu nhiên", mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                )

                parentId == SEC_RECENT -> {
                    val recent = prefs.loadRecentlyPlayed().ifEmpty { client.getRandomSongs(20) }
                    cacheTrackList(client, recent)
                }

                parentId == SEC_LIKED -> {
                    val starred = client.getStarred2().songs
                    cacheTrackList(client, starred)
                }

                parentId == SEC_DOWNLOADED -> {
                    val offline = prefs.loadDownloadedSongs()
                    cacheTrackList(client, offline)
                }

                parentId == SEC_RANDOM -> {
                    val rnd = client.getRandomSongs(25)
                    cacheTrackList(client, rnd)
                }

                parentId == TAB_PLAYLISTS -> {
                    val hidden = prefs.loadSettings().hiddenPlaylistIds
                    client.getPlaylists()
                        .filterNot { it.id in hidden }
                        .map { pl ->
                            browsableItem(
                                id = "pl:${pl.id}",
                                title = pl.name,
                                subtitle = "${pl.songCount} bài hát",
                                artUrl = client.getCoverArtUrl(pl.coverArtId, 400),
                                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
                            )
                        }
                }

                parentId.startsWith("pl:") -> {
                    val plId = parentId.removePrefix("pl:")
                    val songs = client.getPlaylistSongs(plId)
                    cacheTrackList(client, songs)
                }

                parentId == TAB_ALBUMS -> {
                    client.getAlbumList("recent", 25).map { al ->
                        browsableItem(
                            id = "al:${al.id}",
                            title = al.name,
                            subtitle = al.artist,
                            artUrl = client.getCoverArtUrl(al.coverArtId, 400),
                            mediaType = MediaMetadata.MEDIA_TYPE_ALBUM
                        )
                    }
                }

                parentId.startsWith("al:") -> {
                    val alId = parentId.removePrefix("al:")
                    val songs = client.getAlbumSongs(alId)
                    cacheTrackList(client, songs)
                }

                parentId == TAB_ARTISTS -> {
                    val starredArtists = client.getStarred2().artists
                    val allArtists = client.getArtists()
                    val merged = LinkedHashMap<String, com.khoa.khoafy.data.ArtistItem>()
                    starredArtists.forEach { merged[it.id] = it }
                    allArtists.forEach { if (it.id !in merged) merged[it.id] = it }
                    merged.values.take(60).map { ar ->
                        browsableItem(
                            id = "ar:${ar.id}|${ar.name}",
                            title = ar.name,
                            subtitle = "${ar.albumCount} album",
                            artUrl = client.getCoverArtUrl(ar.coverArtId, 400),
                            mediaType = MediaMetadata.MEDIA_TYPE_ARTIST
                        )
                    }
                }

                parentId.startsWith("ar:") -> {
                    val raw = parentId.removePrefix("ar:")
                    val sep = raw.indexOf('|')
                    val arId = if (sep >= 0) raw.substring(0, sep) else raw
                    val arName = if (sep >= 0) raw.substring(sep + 1) else ""
                    val songs = client.getArtistSongs(arId, arName)
                    cacheTrackList(client, songs)
                }

                else -> emptyList()
            }

            LibraryResult.ofItemList(paginate(items, page, pageSize), params)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> = serviceScope.future {
            val client = buildClientOrNull()
            val song = songById[mediaId]
            if (client != null && song != null) {
                LibraryResult.ofItem(playableItem(client, song, includeUri = true), null)
            } else {
                LibraryResult.ofItem(browsableItem(mediaId, "KhoaFy"), null)
            }
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> = serviceScope.future {
            val client = buildClientOrNull()
            val clean = query.trim()
            if (client != null && clean.isNotEmpty()) {
                val results = client.searchOnline(clean, songCount = 25)
                searchResultsByQuery[clean.lowercase()] = results
                cacheTrackList(client, results)
                session.notifySearchResultChanged(browser, query, results.size, params)
            } else {
                session.notifySearchResultChanged(browser, query, 0, params)
            }
            LibraryResult.ofVoid(params)
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = serviceScope.future {
            val client = buildClientOrNull()
            val clean = query.trim()
            if (client == null || clean.isEmpty()) {
                return@future LibraryResult.ofItemList(ImmutableList.of(), params)
            }
            val songs = searchResultsByQuery[clean.lowercase()]
                ?: client.searchOnline(clean, songCount = 25).also {
                    searchResultsByQuery[clean.lowercase()] = it
                }
            val items = cacheTrackList(client, songs)
            LibraryResult.ofItemList(paginate(items, page, pageSize), params)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> = serviceScope.future {
            val client = buildClientOrNull() ?: return@future mediaItems
            val resolved = mediaItems.map { item ->
                if (item.localConfiguration != null) {
                    item
                } else {
                    val song = songById[item.mediaId]
                    if (song != null) playableItem(client, song, includeUri = true) else item
                }
            }.toMutableList()
            resolved
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = serviceScope.future {
            // If items already have playable stream URIs (from in-app PlayerStateHolder), pass through untouched
            if (mediaItems.isNotEmpty() && mediaItems.all { it.localConfiguration != null }) {
                return@future MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs)
            }

            val client = buildClientOrNull()
                ?: return@future MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs)

            // Android Auto tapped a single song from a browse folder -> expand its whole parent list so Next/Prev work!
            if (mediaItems.size == 1) {
                val tappedId = mediaItems.first().mediaId
                val parentList = parentTracksBySongId[tappedId]
                if (!parentList.isNullOrEmpty()) {
                    val idx = parentList.indexOfFirst { it.id == tappedId }.coerceAtLeast(0)
                    val resolvedQueue = parentList.map { playableItem(client, it, includeUri = true) }
                    return@future MediaSession.MediaItemsWithStartPosition(resolvedQueue, idx, 0L)
                }
            }

            // Voice command ("Play <query> on KhoaFy") or multi-item request without URIs
            val resolved = mediaItems.flatMap { item ->
                if (item.localConfiguration != null) {
                    listOf(item)
                } else {
                    val cached = songById[item.mediaId]
                    if (cached != null) {
                        listOf(playableItem(client, cached, includeUri = true))
                    } else {
                        val searchQ = item.requestMetadata.searchQuery?.trim().orEmpty()
                        if (searchQ.isNotEmpty()) {
                            val found = client.searchOnline(searchQ, songCount = 20)
                            cacheTrackList(client, found)
                            found.map { playableItem(client, it, includeUri = true) }
                        } else {
                            listOf(item)
                        }
                    }
                }
            }

            val safeIdx = startIndex.coerceIn(0, (resolved.size - 1).coerceAtLeast(0))
            MediaSession.MediaItemsWithStartPosition(resolved, safeIdx, startPositionMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Ultra-fast 120ms startup buffer + 30s-50s progressive buffer
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 30_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 120,
                /* bufferForPlaybackAfterRebufferMs = */ 500
            )
            .setBackBuffer(15_000, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        val cacheDataSourceFactory = AudioCacheManager.buildCacheDataSourceFactory(this)
        val mediaSourceFactory = DefaultMediaSourceFactory(this, extractorsFactory)
            .setDataSourceFactory(cacheDataSourceFactory)

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setPauseAtEndOfMediaItems(false) // Native Gapless Playback
            .build()

        AudioEffectsManager.attachToSession(player.audioSessionId)
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                AudioEffectsManager.attachToSession(audioSessionId)
            }
        })

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_now_playing", true)
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, libraryCallback)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onDestroy() {
        serviceScope.cancel()
        AudioCacheManager.cancelActivePreload()
        AudioEffectsManager.release()
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }
}

package com.khoa.khoafy.data

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class PrefsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences("khoafy_prefs", Context.MODE_PRIVATE)

    fun saveConfig(config: ServerConfig) {
        prefs.edit()
            .putString("url", config.url.trim().trimEnd('/'))
            .putString("username", config.username.trim())
            .putString("password", config.password)
            .apply()
    }

    fun loadConfig(): ServerConfig? {
        val url = prefs.getString("url", "") ?: ""
        val user = prefs.getString("username", "") ?: ""
        val pass = prefs.getString("password", "") ?: ""
        val cfg = ServerConfig(url, user, pass)
        return if (cfg.isValid) cfg else null
    }

    fun clearConfig() {
        prefs.edit().remove("url").remove("username").remove("password").apply()
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putInt("max_bitrate_kbps", settings.maxBitRateKbps)
            .putBoolean("keep_screen_on", settings.keepScreenOn)
            .putBoolean("auto_play_similar", settings.autoPlaySimilar)
            .putString("app_language", settings.language)
            .putString("home_section_order", settings.homeSectionOrder.joinToString(","))
            .putStringSet("hidden_home_sections", settings.hiddenHomeSections)
            .putStringSet("hidden_playlist_ids", settings.hiddenPlaylistIds)
            .putBoolean("volume_normalization", settings.volumeNormalization)
            .putBoolean("eq_enabled", settings.eqEnabled)
            .putString("eq_preset", settings.eqPreset)
            .putString("eq_bands_db", settings.eqBandsDb.joinToString(","))
            .putString("theme_id", settings.themeId)
            .apply()
    }

    fun loadSettings(): AppSettings {
        val savedOrderRaw = prefs.getString("home_section_order", null)
        val parsedOrder = if (!savedOrderRaw.isNullOrBlank()) {
            val existing = savedOrderRaw.split(",").filter { it in HomeSectionIds.DEFAULT_ORDER }
            val missing = HomeSectionIds.DEFAULT_ORDER.filter { it !in existing }
            existing + missing
        } else {
            HomeSectionIds.DEFAULT_ORDER
        }
        val hidden = prefs.getStringSet("hidden_home_sections", emptySet())?.toSet() ?: emptySet()
        val hiddenPl = prefs.getStringSet("hidden_playlist_ids", emptySet())?.toSet() ?: emptySet()
        val bandsRaw = prefs.getString("eq_bands_db", null)
        val parsedBands = bandsRaw?.split(",")?.mapNotNull { it.toIntOrNull()?.coerceIn(-12, 12) }
            ?.takeIf { it.size == 5 } ?: listOf(0, 0, 0, 0, 0)
        return AppSettings(
            maxBitRateKbps = prefs.getInt("max_bitrate_kbps", 0),
            keepScreenOn = prefs.getBoolean("keep_screen_on", false),
            autoPlaySimilar = prefs.getBoolean("auto_play_similar", true),
            language = prefs.getString("app_language", "vi") ?: "vi",
            homeSectionOrder = parsedOrder,
            hiddenHomeSections = hidden,
            hiddenPlaylistIds = hiddenPl,
            volumeNormalization = prefs.getBoolean("volume_normalization", false),
            eqEnabled = prefs.getBoolean("eq_enabled", false),
            eqPreset = prefs.getString("eq_preset", "flat") ?: "flat",
            eqBandsDb = parsedBands,
            themeId = prefs.getString("theme_id", "green") ?: "green"
        )
    }

    fun addRecentlyPlayed(song: Song) {
        val current = loadRecentlyPlayed().toMutableList()
        current.removeAll { it.id == song.id }
        current.add(0, song)
        val trimmed = current.take(25)
        val arr = JSONArray()
        for (s in trimmed) {
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("artist", s.artist)
                    put("album", s.album)
                    put("coverArtId", s.coverArtId ?: "")
                    put("durationSec", s.durationSec)
                    put("suffix", s.suffix)
                    put("bitRate", s.bitRate)
                    put("samplingRate", s.samplingRate)
                    put("bitDepth", s.bitDepth)
                    put("contentType", s.contentType)
                    put("path", s.path)
                    put("albumId", s.albumId)
                    put("artistId", s.artistId)
                    put("year", s.year)
                    put("genre", s.genre)
                }
            )
        }
        prefs.edit().putString("recently_played_songs", arr.toString()).apply()
    }

    fun loadRecentlyPlayed(): List<Song> {
        val raw = prefs.getString("recently_played_songs", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    if (id.isBlank()) continue
                    add(
                        Song(
                            id = id,
                            title = o.optString("title", "Không tên"),
                            artist = o.optString("artist", ""),
                            album = o.optString("album", ""),
                            coverArtId = o.optString("coverArtId").takeIf { it.isNotBlank() } ?: id,
                            durationSec = o.optInt("durationSec", 0),
                            suffix = o.optString("suffix", ""),
                            bitRate = o.optInt("bitRate", 0),
                            samplingRate = o.optInt("samplingRate", 0),
                            bitDepth = o.optInt("bitDepth", 0),
                            contentType = o.optString("contentType", ""),
                            path = o.optString("path", ""),
                            albumId = o.optString("albumId", ""),
                            artistId = o.optString("artistId", ""),
                            year = o.optInt("year", 0),
                            genre = o.optString("genre", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clearRecentlyPlayed() {
        prefs.edit().remove("recently_played_songs").apply()
    }

    fun addSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val current = loadSearchHistory().toMutableList()
        current.removeAll { it.equals(clean, ignoreCase = true) }
        current.add(0, clean)
        val arr = JSONArray()
        current.take(10).forEach { arr.put(it) }
        prefs.edit().putString("search_history", arr.toString()).apply()
    }

    fun loadSearchHistory(): List<String> {
        val raw = prefs.getString("search_history", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i)
                    if (s.isNotBlank()) add(s)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clearSearchHistory() {
        prefs.edit().remove("search_history").apply()
    }

    fun loadDownloadedSongIds(): Set<String> {
        return prefs.getStringSet("downloaded_song_ids", emptySet())?.toSet() ?: emptySet()
    }

    fun markSongDownloaded(songId: String) {
        val updated = loadDownloadedSongIds().toMutableSet()
        updated.add(songId)
        prefs.edit().putStringSet("downloaded_song_ids", updated).apply()
    }

    fun clearDownloadedSongIds() {
        prefs.edit().remove("downloaded_song_ids").apply()
    }

    // --- Instant 0ms Home Layout & Data Cache ---
    private val homeCacheFile: File
        get() = File(appContext.cacheDir, "khoafy_home_cache.json")

    fun saveHomeCache(ownerKey: String, snapshot: HomeCacheSnapshot) {
        runCatching {
            val root = JSONObject().apply {
                put("owner", ownerKey)
                put("randomSongs", encodeSongs(snapshot.randomSongs))
                put("selfHostedLosslessSongs", encodeSongs(snapshot.selfHostedLosslessSongs))
                put("newestAlbums", encodeAlbums(snapshot.newestAlbums))
                put("recentAlbums", encodeAlbums(snapshot.recentAlbums))
                put("mostPlayedAlbums", encodeAlbums(snapshot.mostPlayedAlbums))
                put("playlists", encodePlaylists(snapshot.playlists))
                put("starredSongs", encodeSongs(snapshot.starredData.songs))
                put("starredAlbums", encodeAlbums(snapshot.starredData.albums))
                put("starredArtists", encodeArtists(snapshot.starredData.artists))
                put("allArtists", encodeArtists(snapshot.allArtists))
            }
            homeCacheFile.writeText(root.toString())
        }
    }

    fun loadHomeCache(expectedOwnerKey: String): HomeCacheSnapshot? {
        return runCatching {
            if (!homeCacheFile.exists()) return null
            val raw = homeCacheFile.readText()
            if (raw.isBlank()) return null
            val root = JSONObject(raw)
            if (root.optString("owner", "") != expectedOwnerKey) return null
            HomeCacheSnapshot(
                randomSongs = decodeSongs(root.optJSONArray("randomSongs")),
                selfHostedLosslessSongs = decodeSongs(root.optJSONArray("selfHostedLosslessSongs")),
                newestAlbums = decodeAlbums(root.optJSONArray("newestAlbums")),
                recentAlbums = decodeAlbums(root.optJSONArray("recentAlbums")),
                mostPlayedAlbums = decodeAlbums(root.optJSONArray("mostPlayedAlbums")),
                playlists = decodePlaylists(root.optJSONArray("playlists")),
                starredData = StarredData(
                    songs = decodeSongs(root.optJSONArray("starredSongs")),
                    albums = decodeAlbums(root.optJSONArray("starredAlbums")),
                    artists = decodeArtists(root.optJSONArray("starredArtists"))
                ),
                allArtists = decodeArtists(root.optJSONArray("allArtists"))
            )
        }.getOrNull()
    }

    fun clearHomeCache() {
        runCatching {
            if (homeCacheFile.exists()) homeCacheFile.delete()
        }
    }

    private fun encodeSongs(list: List<Song>): JSONArray = JSONArray().apply {
        list.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("artist", s.artist)
                put("album", s.album)
                put("coverArtId", s.coverArtId ?: "")
                put("durationSec", s.durationSec)
                put("suffix", s.suffix)
                put("bitRate", s.bitRate)
                put("samplingRate", s.samplingRate)
                put("bitDepth", s.bitDepth)
                put("contentType", s.contentType)
                put("path", s.path)
                put("albumId", s.albumId)
                put("artistId", s.artistId)
                put("year", s.year)
                put("genre", s.genre)
            })
        }
    }

    private fun decodeSongs(arr: JSONArray?): List<Song> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                add(
                    Song(
                        id = id,
                        title = o.optString("title", ""),
                        artist = o.optString("artist", ""),
                        album = o.optString("album", ""),
                        coverArtId = o.optString("coverArtId").takeIf { it.isNotBlank() },
                        durationSec = o.optInt("durationSec", 0),
                        suffix = o.optString("suffix", ""),
                        bitRate = o.optInt("bitRate", 0),
                        samplingRate = o.optInt("samplingRate", 0),
                        bitDepth = o.optInt("bitDepth", 0),
                        contentType = o.optString("contentType", ""),
                        path = o.optString("path", ""),
                        albumId = o.optString("albumId", ""),
                        artistId = o.optString("artistId", ""),
                        year = o.optInt("year", 0),
                        genre = o.optString("genre", "")
                    )
                )
            }
        }
    }

    private fun encodeAlbums(list: List<AlbumItem>): JSONArray = JSONArray().apply {
        list.forEach { a ->
            put(JSONObject().apply {
                put("id", a.id)
                put("name", a.name)
                put("artist", a.artist)
                put("coverArtId", a.coverArtId ?: "")
                put("songCount", a.songCount)
            })
        }
    }

    private fun decodeAlbums(arr: JSONArray?): List<AlbumItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                add(
                    AlbumItem(
                        id = id,
                        name = o.optString("name", "Album"),
                        artist = o.optString("artist", ""),
                        coverArtId = o.optString("coverArtId").takeIf { it.isNotBlank() },
                        songCount = o.optInt("songCount", 0)
                    )
                )
            }
        }
    }

    private fun encodePlaylists(list: List<PlaylistItem>): JSONArray = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("songCount", p.songCount)
                put("coverArtId", p.coverArtId ?: "")
            })
        }
    }

    private fun decodePlaylists(arr: JSONArray?): List<PlaylistItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                add(
                    PlaylistItem(
                        id = id,
                        name = o.optString("name", "Playlist"),
                        songCount = o.optInt("songCount", 0),
                        coverArtId = o.optString("coverArtId").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }

    private fun encodeArtists(list: List<ArtistItem>): JSONArray = JSONArray().apply {
        list.forEach { ar ->
            put(JSONObject().apply {
                put("id", ar.id)
                put("name", ar.name)
                put("albumCount", ar.albumCount)
                put("coverArtId", ar.coverArtId ?: "")
            })
        }
    }

    private fun decodeArtists(arr: JSONArray?): List<ArtistItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                add(
                    ArtistItem(
                        id = id,
                        name = o.optString("name", "Artist"),
                        albumCount = o.optInt("albumCount", 0),
                        coverArtId = o.optString("coverArtId").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }
}

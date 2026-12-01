package com.khoa.khoafy.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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

    fun currentUserKey(): String {
        val url = (prefs.getString("url", "") ?: "").trim().trimEnd('/').lowercase()
        val user = (prefs.getString("username", "") ?: "").trim().lowercase()
        if (url.isBlank() || user.isBlank()) return "default"
        val safeUser = user.replace(Regex("[^a-z0-9._-]"), "_")
        val urlHash = (url.hashCode().toLong() and 0xFFFFFFFFL).toString(16)
        return "${urlHash}_${safeUser}"
    }

    fun hasSavedSettings(): Boolean = prefs.getBoolean("settings_initialized", false)

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putBoolean("settings_initialized", true)
            .putInt("max_bitrate_kbps", settings.wifiBitRateKbps.coerceAtLeast(0))
            .putInt("wifi_bitrate_kbps", settings.wifiBitRateKbps)
            .putInt("mobile_bitrate_kbps", settings.mobileBitRateKbps)
            .putBoolean("keep_screen_on", settings.keepScreenOn)
            .putBoolean("auto_play_similar", settings.autoPlaySimilar)
            .putString("app_language", settings.language)
            .putString("home_section_order", settings.homeSectionOrder.joinToString(","))
            .putStringSet("hidden_home_sections", settings.hiddenHomeSections)
            .putStringSet("hidden_playlist_ids_${currentUserKey()}", settings.hiddenPlaylistIds)
            .putBoolean("volume_normalization", settings.volumeNormalization)
            .putBoolean("eq_enabled", settings.eqEnabled)
            .putString("eq_preset", settings.eqPreset)
            .putString("eq_bands_db", settings.eqBandsDb.joinToString(","))
            .putString("theme_id", settings.themeId)
            .putBoolean("liquid_glass_ui", settings.uiStyle == "liquid_glass")
            .putString("ui_style", settings.uiStyle)
            .putBoolean("waveform_seek_bar", settings.waveformSeekBar)
            .putInt("crossfade_seconds", settings.crossfadeSeconds)
            .putBoolean("sync_play_queue", settings.syncPlayQueue)
            .putInt("audio_cache_max_mb", settings.audioCacheMaxMb)
            .putString("aurral_url", settings.aurralUrl.trim())
            .putBoolean("enable_lrclib", settings.enableLrcLib)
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
        val hiddenPl = prefs.getStringSet("hidden_playlist_ids_${currentUserKey()}", emptySet())?.toSet() ?: emptySet()
        val bandsRaw = prefs.getString("eq_bands_db", null)
        val parsedBands = bandsRaw?.split(",")?.mapNotNull { it.toIntOrNull()?.coerceIn(-12, 12) }
            ?.takeIf { it.size == 5 } ?: listOf(0, 0, 0, 0, 0)
        return AppSettings(
            maxBitRateKbps = prefs.getInt("max_bitrate_kbps", 0),
            wifiBitRateKbps = prefs.getInt("wifi_bitrate_kbps", prefs.getInt("max_bitrate_kbps", 0)),
            mobileBitRateKbps = prefs.getInt("mobile_bitrate_kbps", -1),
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
            themeId = prefs.getString("theme_id", "cover_art") ?: "cover_art",
            liquidGlass = (prefs.getString("ui_style", null) ?: if (prefs.getBoolean("liquid_glass_ui", false)) "liquid_glass" else "material_you") == "liquid_glass",
            uiStyle = prefs.getString("ui_style", null) ?: if (prefs.getBoolean("liquid_glass_ui", false)) "liquid_glass" else "material_you",
            waveformSeekBar = prefs.getBoolean("waveform_seek_bar", true),
            crossfadeSeconds = prefs.getInt("crossfade_seconds", 0).coerceIn(0, 10),
            syncPlayQueue = prefs.getBoolean("sync_play_queue", false),
            audioCacheMaxMb = prefs.getInt("audio_cache_max_mb", 1536).let {
                if (it in setOf(256, 512, 1024, 1536, 2048, 3072)) it else 1536
            },
            aurralUrl = prefs.getString("aurral_url", "")?.trim() ?: "",
            enableLrcLib = prefs.getBoolean("enable_lrclib", true)
        )
    }

    private fun recentlyPlayedKey(): String = "recently_played_songs_${currentUserKey()}"

    private fun saveRecentlyPlayedList(list: List<Song>) {
        val arr = encodeSongs(list.take(25))
        prefs.edit().putString(recentlyPlayedKey(), arr.toString()).apply()
    }

    fun addRecentlyPlayed(song: Song) {
        val current = loadRecentlyPlayed().toMutableList()
        current.removeAll { it.id == song.id }
        current.add(0, song)
        saveRecentlyPlayedList(current)
    }

    fun seedRecentlyPlayedIfEmpty(songs: List<Song>): List<Song> {
        val existing = loadRecentlyPlayed()
        if (existing.isNotEmpty() || songs.isEmpty()) return existing
        val deduped = songs.distinctBy { it.id }.take(20)
        saveRecentlyPlayedList(deduped)
        return deduped
    }

    fun loadRecentlyPlayed(): List<Song> {
        val key = recentlyPlayedKey()
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            decodeSongs(JSONArray(raw))
        }.getOrDefault(emptyList())
    }

    fun clearRecentlyPlayed() {
        prefs.edit().remove(recentlyPlayedKey()).apply()
    }

    private fun searchHistoryKey(): String = "search_history_${currentUserKey()}"

    fun addSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val current = loadSearchHistory().toMutableList()
        current.removeAll { it.equals(clean, ignoreCase = true) }
        current.add(0, clean)
        val arr = JSONArray()
        current.take(10).forEach { arr.put(it) }
        prefs.edit().putString(searchHistoryKey(), arr.toString()).apply()
    }

    fun loadSearchHistory(): List<String> {
        val raw = prefs.getString(searchHistoryKey(), null) ?: return emptyList()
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
        prefs.edit().remove(searchHistoryKey()).apply()
    }

    fun loadDownloadedSongIds(): Set<String> {
        return prefs.getStringSet("downloaded_song_ids", emptySet())?.toSet() ?: emptySet()
    }

    fun markSongDownloaded(songId: String) {
        val updated = loadDownloadedSongIds().toMutableSet()
        updated.add(songId)
        prefs.edit().putStringSet("downloaded_song_ids", updated).apply()
    }

    fun loadDownloadedSongs(): List<Song> {
        val raw = prefs.getString("downloaded_songs_json", null) ?: return emptyList()
        return runCatching { decodeSongs(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveDownloadedSong(song: Song) {
        val list = loadDownloadedSongs().toMutableList()
        list.removeAll { it.id == song.id }
        list.add(0, song)
        prefs.edit()
            .putString("downloaded_songs_json", encodeSongs(list).toString())
            .apply()
    }

    fun removeDownloadedSong(songId: String) {
        val updatedIds = loadDownloadedSongIds().toMutableSet().apply { remove(songId) }
        val updatedList = loadDownloadedSongs().filterNot { it.id == songId }
        prefs.edit()
            .putStringSet("downloaded_song_ids", updatedIds)
            .putString("downloaded_songs_json", encodeSongs(updatedList).toString())
            .apply()
    }

    fun clearDownloadedSongIds() {
        prefs.edit()
            .remove("downloaded_song_ids")
            .remove("downloaded_songs_json")
            .apply()
    }

    // --- Instant 0ms Home Layout & Data Cache ---
    private val homeCacheFile: File
        get() = File(appContext.cacheDir, "khoafy_home_cache_${currentUserKey()}.json")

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

    // --- Instant 0ms Persistent Disk Cache for Local HDD Library ---
    private val hddCacheFile: File
        get() = File(appContext.cacheDir, "khoafy_hdd_cache_${currentUserKey()}.json")

    fun saveHddCache(ownerKey: String, data: HddLibraryData) {
        runCatching {
            val root = JSONObject().apply {
                put("owner", ownerKey)
                put("savedAt", System.currentTimeMillis())
                put("albums", encodeAlbums(data.albums))
                put("artists", encodeArtists(data.artists))
                put("songs", encodeSongs(data.songs))
            }
            hddCacheFile.writeText(root.toString())
        }
    }

    fun loadHddCache(expectedOwnerKey: String): Pair<Long, HddLibraryData>? {
        return runCatching {
            if (!hddCacheFile.exists()) return null
            val raw = hddCacheFile.readText()
            if (raw.isBlank()) return null
            val root = JSONObject(raw)
            if (root.optString("owner", "") != expectedOwnerKey) return null
            val savedAt = root.optLong("savedAt", 0L)
            val data = HddLibraryData(
                albums = decodeAlbums(root.optJSONArray("albums")),
                artists = decodeArtists(root.optJSONArray("artists")),
                songs = decodeSongs(root.optJSONArray("songs"))
            )
            if (data.albums.isEmpty() && data.songs.isEmpty()) null else (savedAt to data)
        }.getOrNull()
    }

    fun removeSongFromHddCache(ownerKey: String, songId: String) {
        runCatching {
            val existing = loadHddCache(ownerKey) ?: return
            val (_, data) = existing
            val updated = data.copy(songs = data.songs.filterNot { it.id == songId })
            saveHddCache(ownerKey, updated)
        }
    }

    fun clearHddCache() {
        runCatching {
            if (hddCacheFile.exists()) hddCacheFile.delete()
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

    fun exportSettingsJson(settings: AppSettings): String {
        val obj = JSONObject().apply {
            put("v", 1)
            put("wifiBitRateKbps", settings.wifiBitRateKbps)
            put("mobileBitRateKbps", settings.mobileBitRateKbps)
            put("keepScreenOn", settings.keepScreenOn)
            put("autoPlaySimilar", settings.autoPlaySimilar)
            put("language", settings.language)
            put("homeSectionOrder", JSONArray(settings.homeSectionOrder))
            put("hiddenHomeSections", JSONArray(settings.hiddenHomeSections.toList()))
            put("hiddenPlaylistIds", JSONArray(settings.hiddenPlaylistIds.toList()))
            put("volumeNormalization", settings.volumeNormalization)
            put("eqEnabled", settings.eqEnabled)
            put("eqPreset", settings.eqPreset)
            put("eqBandsDb", JSONArray(settings.eqBandsDb))
            put("themeId", settings.themeId)
            put("uiStyle", settings.uiStyle)
            put("waveformSeekBar", settings.waveformSeekBar)
            put("crossfadeSeconds", settings.crossfadeSeconds)
            put("syncPlayQueue", settings.syncPlayQueue)
            put("audioCacheMaxMb", settings.audioCacheMaxMb)
            put("aurralUrl", settings.aurralUrl)
            put("enableLrcLib", settings.enableLrcLib)
        }
        return obj.toString()
    }

    fun importSettingsJson(rawJson: String, fallback: AppSettings): AppSettings? {
        return runCatching {
            if (rawJson.isBlank()) return null
            val o = JSONObject(rawJson)
            fun readStrList(key: String, def: List<String>): List<String> {
                val a = o.optJSONArray(key) ?: return def
                return buildList {
                    for (i in 0 until a.length()) {
                        val s = a.optString(i)
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            fun readIntList(key: String, def: List<Int>): List<Int> {
                val a = o.optJSONArray(key) ?: return def
                val out = buildList {
                    for (i in 0 until a.length()) add(a.optInt(i).coerceIn(-12, 12))
                }
                return if (out.size == 5) out else def
            }
            val parsedOrderRaw = readStrList("homeSectionOrder", fallback.homeSectionOrder)
                .filter { it in HomeSectionIds.DEFAULT_ORDER }
            val mergedOrder = parsedOrderRaw + HomeSectionIds.DEFAULT_ORDER.filter { it !in parsedOrderRaw }
            val style = o.optString("uiStyle", fallback.uiStyle).ifBlank { "material_you" }
            val cacheMb = o.optInt("audioCacheMaxMb", fallback.audioCacheMaxMb).let {
                if (it in setOf(256, 512, 1024, 1536, 2048, 3072)) it else 1536
            }
            fallback.copy(
                maxBitRateKbps = o.optInt("wifiBitRateKbps", fallback.wifiBitRateKbps).coerceAtLeast(0),
                wifiBitRateKbps = o.optInt("wifiBitRateKbps", fallback.wifiBitRateKbps),
                mobileBitRateKbps = o.optInt("mobileBitRateKbps", fallback.mobileBitRateKbps),
                keepScreenOn = o.optBoolean("keepScreenOn", fallback.keepScreenOn),
                autoPlaySimilar = o.optBoolean("autoPlaySimilar", fallback.autoPlaySimilar),
                language = o.optString("language", fallback.language).ifBlank { "vi" },
                homeSectionOrder = mergedOrder,
                hiddenHomeSections = readStrList("hiddenHomeSections", fallback.hiddenHomeSections.toList()).toSet(),
                hiddenPlaylistIds = readStrList("hiddenPlaylistIds", fallback.hiddenPlaylistIds.toList()).toSet(),
                volumeNormalization = o.optBoolean("volumeNormalization", fallback.volumeNormalization),
                eqEnabled = o.optBoolean("eqEnabled", fallback.eqEnabled),
                eqPreset = o.optString("eqPreset", fallback.eqPreset).ifBlank { "flat" },
                eqBandsDb = readIntList("eqBandsDb", fallback.eqBandsDb),
                themeId = o.optString("themeId", fallback.themeId).ifBlank { "cover_art" },
                liquidGlass = style == "liquid_glass",
                uiStyle = style,
                waveformSeekBar = o.optBoolean("waveformSeekBar", fallback.waveformSeekBar),
                crossfadeSeconds = o.optInt("crossfadeSeconds", fallback.crossfadeSeconds).coerceIn(0, 10),
                syncPlayQueue = o.optBoolean("syncPlayQueue", fallback.syncPlayQueue),
                audioCacheMaxMb = cacheMb,
                aurralUrl = o.optString("aurralUrl", fallback.aurralUrl).trim(),
                enableLrcLib = o.optBoolean("enableLrcLib", fallback.enableLrcLib)
            )
        }.getOrNull()
    }

    companion object {
        fun resolveEffectiveBitRateKbps(context: Context, settings: AppSettings): Int {
            val cm = runCatching {
                context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            }.getOrNull()
            val caps = runCatching { cm?.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
            val isWifiOrEth = caps == null ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)

            val configured = if (isWifiOrEth) settings.wifiBitRateKbps else settings.mobileBitRateKbps
            if (configured >= 0) return configured

            if (isWifiOrEth) return 0
            val downKbps = runCatching { caps?.linkDownstreamBandwidthKbps ?: 0 }.getOrDefault(0)
            return when {
                downKbps >= 20_000 -> 320
                downKbps >= 5_000 -> 256
                downKbps >= 1_500 -> 192
                downKbps > 0 -> 128
                else -> 256
            }
        }
    }
}
package com.khoa.khoafy.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PrefsStore(context: Context) {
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
            .apply()
    }

    fun loadSettings(): AppSettings {
        return AppSettings(
            maxBitRateKbps = prefs.getInt("max_bitrate_kbps", 0),
            keepScreenOn = prefs.getBoolean("keep_screen_on", false),
            autoPlaySimilar = prefs.getBoolean("auto_play_similar", true),
            language = prefs.getString("app_language", "vi") ?: "vi"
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
}

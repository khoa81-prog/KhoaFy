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
                            durationSec = o.optInt("durationSec", 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

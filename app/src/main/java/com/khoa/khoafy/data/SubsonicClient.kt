package com.khoa.khoafy.data

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

class SubsonicClient(val config: ServerConfig) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    // FIXED: Stable salt/token per session so cover art URLs stay identical across Compose recompositions (ZERO flickering!)
    private val sessionSalt = UUID.randomUUID().toString().replace("-", "").take(10)
    private val sessionToken = md5(config.password + sessionSalt)

    // Cache cover art bytes in RAM for instant MediaSession Bitmap embedding (DUDU Launcher fix)
    private val artCache = object : LruCache<String, ByteArray>(25 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size
    }

    private fun md5(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun buildUrl(endpoint: String, extraParams: Map<String, String> = emptyMap()): String {
        val base = config.url.trimEnd('/')
        val builder = "$base/rest/$endpoint".toHttpUrlOrNull()?.newBuilder()
            ?: throw IllegalArgumentException("URL không hợp lệ: $base")
        builder.addQueryParameter("u", config.username)
        builder.addQueryParameter("t", sessionToken)
        builder.addQueryParameter("s", sessionSalt)
        builder.addQueryParameter("v", "1.16.1")
        builder.addQueryParameter("c", "KhoaFy")
        builder.addQueryParameter("f", "json")
        extraParams.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    fun getStreamUrl(songId: String): String {
        return buildUrl("stream.view", mapOf("id" to songId))
    }

    fun getCoverArtUrl(coverArtId: String?, size: Int = 600): String? {
        if (coverArtId.isNullOrBlank()) return null
        return buildUrl("getCoverArt.view", mapOf("id" to coverArtId, "size" to size.toString()))
    }

    suspend fun fetchCoverArtBytes(coverArtId: String?): ByteArray? = withContext(Dispatchers.IO) {
        if (coverArtId.isNullOrBlank()) return@withContext null
        artCache.get(coverArtId)?.let { return@withContext it }
        try {
            val url = getCoverArtUrl(coverArtId, 600) ?: return@withContext null
            val req = Request.Builder().url(url).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val bytes = resp.body?.bytes()
                if (bytes != null && bytes.isNotEmpty()) {
                    artCache.put(coverArtId, bytes)
                }
                bytes
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun getJson(endpoint: String, params: Map<String, String> = emptyMap()): JSONObject =
        withContext(Dispatchers.IO) {
            val url = buildUrl(endpoint, params)
            val req = Request.Builder().url(url).build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string() ?: throw Exception("Phản hồi rỗng từ máy chủ")
                if (!resp.isSuccessful) throw Exception("HTTP ${resp.code}")
                val root = JSONObject(body)
                val sub = root.optJSONObject("subsonic-response")
                    ?: throw Exception("Không phải máy chủ Subsonic hợp lệ")
                if (sub.optString("status") != "ok") {
                    val err = sub.optJSONObject("error")?.optString("message") ?: "Lỗi xác thực"
                    throw Exception(err)
                }
                sub
            }
        }

    suspend fun ping(): Result<Unit> = runCatching {
        getJson("ping.view")
    }

    suspend fun getRandomSongs(size: Int = 25): List<Song> = runCatching {
        val sub = getJson("getRandomSongs.view", mapOf("size" to size.toString()))
        val arr = sub.optJSONObject("randomSongs")?.optJSONArray("song")
        parseSongs(arr)
    }.getOrDefault(emptyList())

    suspend fun getAlbumList(type: String, size: Int = 15): List<AlbumItem> = runCatching {
        val sub = getJson("getAlbumList2.view", mapOf("type" to type, "size" to size.toString()))
        val arr = sub.optJSONObject("albumList2")?.optJSONArray("album")
        parseAlbums(arr)
    }.getOrDefault(emptyList())

    suspend fun getAlbumSongs(albumId: String): List<Song> = runCatching {
        val sub = getJson("getAlbum.view", mapOf("id" to albumId))
        val arr = sub.optJSONObject("album")?.optJSONArray("song")
        parseSongs(arr)
    }.getOrDefault(emptyList())

    suspend fun getPlaylists(): List<PlaylistItem> = runCatching {
        val sub = getJson("getPlaylists.view")
        val arr = sub.optJSONObject("playlists")?.optJSONArray("playlist") ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    PlaylistItem(
                        id = o.optString("id"),
                        name = o.optString("name", "Playlist"),
                        songCount = o.optInt("songCount", 0),
                        coverArtId = o.optString("coverArt").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    suspend fun getPlaylistSongs(playlistId: String): List<Song> = runCatching {
        val sub = getJson("getPlaylist.view", mapOf("id" to playlistId))
        val arr = sub.optJSONObject("playlist")?.optJSONArray("entry")
        parseSongs(arr)
    }.getOrDefault(emptyList())

    suspend fun getStarred2(): StarredData = runCatching {
        val sub = getJson("getStarred2.view")
        val starred = sub.optJSONObject("starred2") ?: return@runCatching StarredData()
        StarredData(
            songs = parseSongs(starred.optJSONArray("song")),
            albums = parseAlbums(starred.optJSONArray("album")),
            artists = parseArtists(starred.optJSONArray("artist"))
        )
    }.getOrDefault(StarredData())

    suspend fun getArtists(): List<ArtistItem> = runCatching {
        val sub = getJson("getArtists.view")
        val indexes = sub.optJSONObject("artists")?.optJSONArray("index") ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until indexes.length()) {
                val idxObj = indexes.optJSONObject(i) ?: continue
                addAll(parseArtists(idxObj.optJSONArray("artist")))
            }
        }
    }.getOrDefault(emptyList())

    suspend fun getArtistSongs(artistId: String, artistName: String): List<Song> = runCatching {
        val sub = getJson("getArtist.view", mapOf("id" to artistId))
        val albums = parseAlbums(sub.optJSONObject("artist")?.optJSONArray("album"))
        val collected = mutableListOf<Song>()
        for (al in albums.take(6)) {
            collected.addAll(getAlbumSongs(al.id))
        }
        if (collected.isEmpty() && artistName.isNotBlank()) {
            searchOnline(artistName)
        } else {
            collected
        }
    }.getOrDefault(emptyList())

    suspend fun starSong(songId: String): Boolean = runCatching {
        getJson("star.view", mapOf("id" to songId))
        true
    }.getOrDefault(false)

    suspend fun unstarSong(songId: String): Boolean = runCatching {
        getJson("unstar.view", mapOf("id" to songId))
        true
    }.getOrDefault(false)

    suspend fun scrobble(songId: String) {
        runCatching {
            getJson("scrobble.view", mapOf("id" to songId, "submission" to "true"))
        }
    }

    suspend fun searchOnline(query: String): List<Song> = runCatching {
        val sub = getJson(
            "search3.view",
            mapOf(
                "query" to query,
                "songCount" to "35",
                "albumCount" to "0",
                "artistCount" to "0"
            )
        )
        val arr = sub.optJSONObject("searchResult3")?.optJSONArray("song")
        parseSongs(arr)
    }.getOrDefault(emptyList())

    private fun parseSongs(arr: JSONArray?): List<Song> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                add(
                    Song(
                        id = id,
                        title = o.optString("title", "Không tên"),
                        artist = o.optString("artist", "Nghệ sĩ không rõ"),
                        album = o.optString("album", ""),
                        coverArtId = o.optString("coverArt").takeIf { it.isNotBlank() } ?: id,
                        durationSec = o.optInt("duration", 0)
                    )
                )
            }
        }
    }

    private fun parseAlbums(arr: JSONArray?): List<AlbumItem> {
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
                        coverArtId = o.optString("coverArt").takeIf { it.isNotBlank() },
                        songCount = o.optInt("songCount", 0)
                    )
                )
            }
        }
    }

    private fun parseArtists(arr: JSONArray?): List<ArtistItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                add(
                    ArtistItem(
                        id = id,
                        name = o.optString("name", "Nghệ sĩ"),
                        albumCount = o.optInt("albumCount", 0),
                        coverArtId = o.optString("coverArt").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }
}

package com.khoa.khoafy.data

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import com.khoa.khoafy.player.AudioCacheManager
import okhttp3.OkHttpClient
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

class SubsonicClient(val config: ServerConfig) {

    val isAdminUser: Boolean
        get() = config.username.trim().equals("admin", ignoreCase = true)

    private val http: OkHttpClient = AudioCacheManager.sharedOkHttpClient

    // Stable salt/token per session so cover art URLs stay identical (ZERO flickering!)
    private val sessionSalt = UUID.randomUUID().toString().replace("-", "").take(10)
    private val sessionToken = md5(config.password + sessionSalt)

    // RAM cache for synchronous MediaSession Bitmap embedding (DUDU Launcher fix)
    private val artCache = object : LruCache<String, ByteArray>(25 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size
    }

    // 10-minute RAM cache for Artist song lists so revisiting an artist is 0ms instant
    private val artistSongsCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<Song>>>()
    @Volatile
    private var hddLibraryCache: Pair<Long, HddLibraryData>? = null

    private val lrcLibCache = LruCache<String, List<LyricLine>>(128)

    fun clearLyricsCache() {
        lrcLibCache.evictAll()
    }

    fun clearArtCache() {
        artCache.evictAll()
        artistSongsCache.clear()
        hddLibraryCache = null
    }

    fun getCachedCoverArtBytes(coverArtId: String?): ByteArray? {
        if (coverArtId.isNullOrBlank()) return null
        return artCache.get(coverArtId)
    }

    private fun md5(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun buildUrlMulti(endpoint: String, extraParams: List<Pair<String, String>> = emptyList()): String {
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

    private fun buildUrl(endpoint: String, extraParams: Map<String, String> = emptyMap()): String {
        return buildUrlMulti(endpoint, extraParams.entries.map { it.key to it.value })
    }

    fun getStreamUrl(songId: String, maxBitRateKbps: Int = 0, isPreload: Boolean = false): String {
        val params = mutableMapOf("id" to songId)
        if (maxBitRateKbps > 0) {
            params["maxBitRate"] = maxBitRateKbps.toString()
        }
        if (isPreload) {
            params["preload"] = "1"
        }
        return buildUrl("stream.view", params)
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

    private suspend fun getJsonMulti(endpoint: String, params: List<Pair<String, String>> = emptyList()): JSONObject =
        withContext(Dispatchers.IO) {
            val url = buildUrlMulti(endpoint, params)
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

    private suspend fun getJson(endpoint: String, params: Map<String, String> = emptyMap()): JSONObject =
        getJsonMulti(endpoint, params.entries.map { it.key to it.value })

    suspend fun ping(): Result<Unit> = runCatching {
        getJson("ping.view")
    }

    suspend fun getMusicFolders(): List<Pair<String, String>> = runCatching {
        val sub = getJson("getMusicFolders.view")
        val arr = sub.optJSONObject("musicFolders")?.optJSONArray("musicFolder") ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val name = o.optString("name", "")
                if (id.isNotBlank()) add(id to name)
            }
        }
    }.getOrDefault(emptyList())

    suspend fun getRandomSongs(size: Int = 25, musicFolderId: String? = null): List<Song> = runCatching {
        val params = mutableMapOf("size" to size.toString())
        if (!musicFolderId.isNullOrBlank()) {
            params["musicFolderId"] = musicFolderId
        }
        val sub = getJson("getRandomSongs.view", params)
        val arr = sub.optJSONObject("randomSongs")?.optJSONArray("song")
        parseSongs(arr).filterNot { isNonMusicSpam(it) }
    }.getOrDefault(emptyList())

    // Strictly fetch self-hosted Lossless songs from HDD (NEVER mix YouTube Music M4A tracks!)
    suspend fun getRandomSelfHostedLosslessSongs(size: Int = 25): List<Song> = runCatching {
        val collected = LinkedHashMap<String, Song>()

        // 1. Check dedicated local music folders first if Mirasonic exposes multiple folders
        val folders = getMusicFolders()
        val localFolders = folders.filter { (_, name) ->
            val low = name.lowercase()
            !low.contains("youtube") && !low.contains("ytm") && !low.contains("online")
        }
        for ((folderId, _) in localFolders.take(3)) {
            val songs = getRandomSongs(250, musicFolderId = folderId)
            songs.filter { it.isLossless }.forEach { collected[it.id] = it }
            if (collected.size >= size) break
        }

        // 2. Query large random pool without folder filter and keep ONLY strictly lossless tracks
        if (collected.size < size) {
            val pool = getRandomSongs(350)
            pool.filter { it.isLossless }.forEach { collected[it.id] = it }
        }

        // 3. If still not enough lossless tracks, sample random albums from library in parallel
        if (collected.size < size) {
            val randomAlbums = getAlbumList("random", 30)
            val albumSongs = coroutineScope {
                randomAlbums.take(12).map { al ->
                    async { getAlbumSongs(al.id) }
                }.awaitAll().flatten()
            }
            albumSongs.filter { it.isLossless }.forEach { collected[it.id] = it }
        }

        // 4. Final fallback: scan newest & alphabetical albums for lossless tracks
        if (collected.size < 8) {
            val moreAlbums = (getAlbumList("alphabeticalByName", 25) + getAlbumList("newest", 20))
                .distinctBy { it.id }
                .shuffled()
            val albumSongs = coroutineScope {
                moreAlbums.take(10).map { al ->
                    async { getAlbumSongs(al.id) }
                }.awaitAll().flatten()
            }
            albumSongs.filter { it.isLossless }.forEach { collected[it.id] = it }
        }

        collected.values.toList().shuffled().take(size)
    }.getOrDefault(emptyList())


    private fun stripHddPrefix(raw: String): String =
        raw.replace(Regex("^\\s*\\[HDD\\]\\s*", RegexOption.IGNORE_CASE), "").trim()

    private fun hddSortKey(raw: String): String {
        val clean = stripHddPrefix(raw).lowercase().replace('đ', 'd').trim()
        var hasNonAscii = false
        for (i in 0 until clean.length) {
            if (clean[i].code > 127) {
                hasNonAscii = true
                break
            }
        }
        if (!hasNonAscii) return clean
        val norm = java.text.Normalizer.normalize(clean, java.text.Normalizer.Form.NFD)
        return norm.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").trim()
    }

    private fun isHddItemId(id: String, coverArtId: String?): Boolean {
        val lowId = id.trim().lowercase()
        val lowCov = coverArtId?.trim()?.lowercase().orEmpty()
        return lowId.startsWith("hdd") || lowCov.startsWith("hdd")
    }

    /**
     * Loads the full local HDD (High-Quality / Lossless) library directly from Navidrome via Mirasonic
     * using an empty search3 query (bypasses YouTube completely), sorted alphabetically A-Z by album name.
     * Cached in RAM for 15 minutes for instant 0ms tab switching and local-only search.
     */
    suspend fun getHddLibrary(forceRefresh: Boolean = false): HddLibraryData = withContext(Dispatchers.Default) { runCatching {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            hddLibraryCache?.let { (ts, cached) ->
                if (now - ts < 15 * 60 * 1000L && (cached.albums.isNotEmpty() || cached.songs.isNotEmpty())) {
                    return@runCatching cached
                }
            }
        }

        val pageSize = 500
        val firstSub = getJson(
            "search3.view",
            mapOf(
                "query" to "",
                "artistCount" to pageSize.toString(),
                "artistOffset" to "0",
                "albumCount" to pageSize.toString(),
                "albumOffset" to "0",
                "songCount" to pageSize.toString(),
                "songOffset" to "0"
            )
        )
        val firstSr = firstSub.optJSONObject("searchResult3")

        val rawAlbumsPage0 = parseAlbums(firstSr?.optJSONArray("album"))
        val rawArtistsPage0 = parseArtists(firstSr?.optJSONArray("artist"))
        val rawSongsPage0 = parseSongs(firstSr?.optJSONArray("song"))

        val allAlbums = LinkedHashMap<String, AlbumItem>()
        val allArtists = LinkedHashMap<String, ArtistItem>()
        val allSongs = LinkedHashMap<String, Song>()

        rawAlbumsPage0.filter { isHddItemId(it.id, it.coverArtId) }.forEach { allAlbums[it.id] = it }
        rawArtistsPage0.filter { isHddItemId(it.id, it.coverArtId) }.forEach { allArtists[it.id] = it }
        rawSongsPage0.filter { !it.isOnlineSource || isHddItemId(it.id, it.coverArtId) }.forEach { allSongs[it.id] = it }

        // Navidrome caps search3.view at 500 items per page -> paginate remaining albums, artists & songs concurrently!
        coroutineScope {
            val dMoreAlbums = async {
                if (rawAlbumsPage0.size < pageSize) return@async emptyList<AlbumItem>()
                val extra = mutableListOf<AlbumItem>()
                var offset = pageSize
                while (offset < 5000) {
                    val waveOffsets = listOf(offset, offset + pageSize).filter { it < 5000 }
                    val waveResults = waveOffsets.map { off ->
                        async {
                            runCatching {
                                val s = getJson(
                                    "search3.view",
                                    mapOf(
                                        "query" to "",
                                        "artistCount" to "0",
                                        "albumCount" to pageSize.toString(),
                                        "albumOffset" to off.toString(),
                                        "songCount" to "0"
                                    )
                                )
                                parseAlbums(s.optJSONObject("searchResult3")?.optJSONArray("album"))
                            }.getOrDefault(emptyList())
                        }
                    }.awaitAll()
                    var reachedEnd = false
                    for (batch in waveResults) {
                        extra.addAll(batch)
                        if (batch.size < pageSize) reachedEnd = true
                    }
                    if (reachedEnd) break
                    offset += waveOffsets.size * pageSize
                }
                extra
            }

            val dMoreArtists = async {
                if (rawArtistsPage0.size < pageSize) return@async emptyList<ArtistItem>()
                val extra = mutableListOf<ArtistItem>()
                var offset = pageSize
                while (offset < 3000) {
                    val batch = runCatching {
                        val s = getJson(
                            "search3.view",
                            mapOf(
                                "query" to "",
                                "artistCount" to pageSize.toString(),
                                "artistOffset" to offset.toString(),
                                "albumCount" to "0",
                                "songCount" to "0"
                            )
                        )
                        parseArtists(s.optJSONObject("searchResult3")?.optJSONArray("artist"))
                    }.getOrDefault(emptyList())
                    extra.addAll(batch)
                    if (batch.size < pageSize) break
                    offset += pageSize
                }
                extra
            }

            val dMoreSongs = async {
                if (rawSongsPage0.size < pageSize) return@async emptyList<Song>()
                val extra = mutableListOf<Song>()
                var offset = pageSize
                while (offset < 15000) {
                    val waveOffsets = listOf(offset, offset + pageSize, offset + pageSize * 2).filter { it < 15000 }
                    val waveResults = waveOffsets.map { off ->
                        async {
                            runCatching {
                                val s = getJson(
                                    "search3.view",
                                    mapOf(
                                        "query" to "",
                                        "artistCount" to "0",
                                        "albumCount" to "0",
                                        "songCount" to pageSize.toString(),
                                        "songOffset" to off.toString()
                                    )
                                )
                                parseSongs(s.optJSONObject("searchResult3")?.optJSONArray("song"))
                            }.getOrDefault(emptyList())
                        }
                    }.awaitAll()
                    var reachedEnd = false
                    for (batch in waveResults) {
                        extra.addAll(batch)
                        if (batch.size < pageSize) reachedEnd = true
                    }
                    if (reachedEnd) break
                    offset += waveOffsets.size * pageSize
                }
                extra
            }

            dMoreAlbums.await().filter { isHddItemId(it.id, it.coverArtId) }.forEach { allAlbums[it.id] = it }
            dMoreArtists.await().filter { isHddItemId(it.id, it.coverArtId) }.forEach { allArtists[it.id] = it }
            dMoreSongs.await().filter { !it.isOnlineSource || isHddItemId(it.id, it.coverArtId) }.forEach { allSongs[it.id] = it }
        }

        val hddAlbums = allAlbums.values
            .map { it.copy(name = stripHddPrefix(it.name)) }
            .sortedBy { hddSortKey(it.name) }

        val hddArtists = allArtists.values
            .sortedBy { hddSortKey(it.name) }

        val hddSongs = allSongs.values
            .map { it.copy(title = stripHddPrefix(it.title), album = stripHddPrefix(it.album)) }
            .sortedBy { hddSortKey(it.title) }

        // Fallback if search3 returned no albums directly: build from alphabeticalByName or group from hddSongs
        val finalAlbums = when {
            hddAlbums.isNotEmpty() -> hddAlbums
            else -> {
                val fromList = getAlbumList("alphabeticalByName", 500)
                    .filter { isHddItemId(it.id, it.coverArtId) }
                    .distinctBy { it.id }
                    .map { it.copy(name = stripHddPrefix(it.name)) }
                    .sortedBy { hddSortKey(it.name) }
                if (fromList.isNotEmpty()) {
                    fromList
                } else {
                    hddSongs
                        .filter { it.albumId.isNotBlank() && it.album.isNotBlank() }
                        .groupBy { it.albumId }
                        .map { (alId, list) ->
                            val first = list.first()
                            AlbumItem(
                                id = alId,
                                name = first.album,
                                artist = first.artist,
                                coverArtId = first.coverArtId,
                                songCount = list.size
                            )
                        }
                        .sortedBy { hddSortKey(it.name) }
                }
            }
        }

        val data = HddLibraryData(
            albums = finalAlbums,
            artists = hddArtists,
            songs = hddSongs
        )
        if (data.albums.isNotEmpty() || data.songs.isNotEmpty()) {
            hddLibraryCache = now to data
        }
        data
    }.getOrDefault(HddLibraryData()) }


    /**
     * Queries search3.view on the server and keeps ONLY local HDD albums, artists & songs
     * (never mixes YouTube / YouTube Music tracks). Used to complement local HDD cache search.
     */
    suspend fun searchHddOnServer(query: String): HddLibraryData = withContext(Dispatchers.Default) {
        runCatching {
            val cleanQ = query.trim()
            if (cleanQ.length < 2) return@runCatching HddLibraryData()
            val sub = getJson(
                "search3.view",
                mapOf(
                    "query" to cleanQ,
                    "artistCount" to "25",
                    "albumCount" to "40",
                    "songCount" to "80"
                )
            )
            val sr = sub.optJSONObject("searchResult3")
            val albums = parseAlbums(sr?.optJSONArray("album"))
                .filter { isHddItemId(it.id, it.coverArtId) }
                .distinctBy { it.id }
                .map { it.copy(name = stripHddPrefix(it.name)) }
            val artists = parseArtists(sr?.optJSONArray("artist"))
                .filter { isHddItemId(it.id, it.coverArtId) }
                .distinctBy { it.id }
            val songs = parseSongs(sr?.optJSONArray("song"))
                .filter { !it.isOnlineSource || isHddItemId(it.id, it.coverArtId) }
                .distinctBy { it.id }
                .map { it.copy(title = stripHddPrefix(it.title), album = stripHddPrefix(it.album)) }
            HddLibraryData(albums = albums, artists = artists, songs = songs)
        }.getOrDefault(HddLibraryData())
    }

    suspend fun getAlbumList(type: String, size: Int = 15): List<AlbumItem> = runCatching {
        val sub = getJson("getAlbumList2.view", mapOf("type" to type, "size" to size.toString()))
        val arr = sub.optJSONObject("albumList2")?.optJSONArray("album")
        parseAlbums(arr).filterNot { isNonMusicSpamAlbum(it) }
    }.getOrDefault(emptyList())

    private fun isCompilationLabel(artist: String, albumName: String): Boolean {
        val aLow = artist.trim().lowercase()
        val nLow = albumName.trim().lowercase()
        if (aLow.isBlank()) return true
        val vaArtists = setOf(
            "various", "various artists", "v.a", "va", "nhiều ca sĩ", "nhieu ca si",
            "tổng hợp", "tong hop", "unknown", "unknown artist", "album", "nghệ sĩ"
        )
        if (aLow in vaArtists || aLow.contains("various") || aLow.contains("nhiều ca sĩ") || aLow.contains("nhieu ca si")) {
            return true
        }
        val vaAlbumHints = listOf(
            "tuyển tập", "tuyen tap", "liên khúc", "lien khuc", "various",
            "compilation", "nhiều ca sĩ", "nhieu ca si", "soundtrack", "nhạc phim", "nhac phim"
        )
        return vaAlbumHints.any { nLow.contains(it) }
    }

    suspend fun getAlbumSongs(
        albumId: String,
        expectedArtist: String = "",
        expectedAlbumName: String = ""
    ): List<Song> = runCatching {
        val sub = getJson("getAlbum.view", mapOf("id" to albumId))
        val albumObj = sub.optJSONObject("album")
        val arr = albumObj?.optJSONArray("song")
        val songs = parseSongs(arr).map {
            it.copy(title = stripHddPrefix(it.title), album = stripHddPrefix(it.album))
        }
        val effectiveArtist = expectedArtist.ifBlank { albumObj?.optString("artist", "").orEmpty() }.trim()
        val effectiveAlbumName = stripHddPrefix(
            expectedAlbumName.ifBlank { albumObj?.optString("name", "").orEmpty() }
        ).trim()

        if (songs.size <= 1 || isCompilationLabel(effectiveArtist, effectiveAlbumName)) {
            return@runCatching songs
        }
        val matched = songs.filter { songMatchesArtist(it, effectiveArtist) }
        val unmatched = songs.filterNot { songMatchesArtist(it, effectiveArtist) }
        if (matched.isEmpty() || unmatched.isEmpty()) {
            return@runCatching songs
        }
        val distinctUnrelatedArtists = unmatched
            .map { it.artist.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val hasForeignAlbumTag = effectiveAlbumName.isNotBlank() && unmatched.any {
            it.album.isNotBlank() && !it.album.equals(effectiveAlbumName, ignoreCase = true)
        }
        // Guard against merged/corrupted HDD albums where a solo artist's album gets polluted by unrelated artists
        if (distinctUnrelatedArtists >= 2 || hasForeignAlbumTag) {
            matched
        } else {
            songs
        }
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
                addAll(parseArtists(idxObj.optJSONArray("artist")).filterNot { isNonMusicSpamArtist(it) })
            }
        }
    }.getOrDefault(emptyList())

    /**
     * Filters out non-music YouTube spam: movie/drama channels (e.g. POCO PHIM, Ghiền Phim, Kẹo Sữa Drama, Tổng Tài TV),
     * movie recaps, audiobooks/podcasts, commercial audio-shop ads, and long (>45m) non-music videos.
     * Preserves legitimate movie soundtracks ("nhạc phim" / "OST") and long Bolero/Nonstop music mixes.
     */
    private fun isNonMusicTextSpam(
        title: String,
        artist: String = "",
        album: String = "",
        durationSec: Int = 0,
        isOnline: Boolean = true,
        allowKaraoke: Boolean = false
    ): Boolean {
        val rawTitle = title.trim()
        if (rawTitle.isNotEmpty()) {
            val firstCp = rawTitle.codePointAt(0)
            if (firstCp >= 0x1F300 || firstCp in 0x2600..0x27BF) return true
        }
        val combined = "${rawTitle.lowercase()} ${artist.lowercase()} ${album.lowercase()}"
        val artistLow = artist.trim().lowercase()

        // 1. Commercial / audio-hardware shop ads
        val adKeywords = listOf(
            "vang số", "vang so", "vang cơ", "vang co",
            "dàn karaoke", "dan karaoke", "pin sạc", "pin sac",
            "khuyến mãi", "khuyen mai", "giá rẻ", "gia re",
            "mua combo", "combo giá", "combo gia",
            "hàng chính hãng", "chính hãng", "nhập khẩu",
            "thiết bị âm thanh", "thiet bi am thanh", "thiết bị",
            "cục đẩy", "cuc day", "đẩy công suất", "loa kéo", "loa keo",
            "micro không dây", "micro khong day", "amply", "bàn mixer",
            "loa sub", "loa full", "báo giá", "thanh lý", "giảm giá", "xả kho",
            "ship cod", "bảo hành", "test loa", "test mic", "test vang",
            "chỉnh vang", "hướng dẫn chỉnh", "đập hộp", "mở hộp", "unboxing",
            "review loa", "so sánh loa", "trăm triệu", "triệu đồng",
            "cửa hàng", "showroom", "hotline", "zalo", "điện máy",
            "mua ngay", "giá tốt", "lắp đặt dàn", "duy quang audio"
        )
        if (adKeywords.any { combined.contains(it) }) return true
        if (Regex("\\b0[35789]\\d{7,8}\\b").containsMatchIn(combined)) return true

        // 2. Movie / Drama / Short-Drama / Story / Review / Podcast spam
        val isSoundtrack = combined.contains("nhạc phim") || combined.contains("nhac phim") ||
            Regex("\\b(ost|soundtrack)\\b").containsMatchIn(combined)

        if (!isSoundtrack) {
            if (Regex("\\b(phim|drama|cinema|movie|movies)\\b").containsMatchIn(combined)) return true
            if (artistLow.endsWith(" tv") || artistLow.contains("phim") || artistLow.contains("drama")) return true
        }

        val movieDramaKeywords = listOf(
            "review phim", "tóm tắt phim", "tom tat phim", "rạp phim", "rap phim",
            "ghiền phim", "ghien phim", "poco phim", "mê phim", "me phim",
            "phim ngắn", "phim ngan", "phim bộ", "phim bo", "phim lẻ", "phim le",
            "phim ngôn tình", "phim ngon tinh", "phim hay", "phim mới", "phim moi",
            "thuyết minh", "thuyet minh", "lồng tiếng", "long tieng",
            "full bộ", "full bo", "trọn bộ", "tron bo", "tập cuối", "tap cuoi",
            "short drama", "full movie",
            "tổng tài", "tong tai", "ngôn tình", "ngon tinh",
            "giả nghèo", "gia ngheo", "con rể", "con re",
            "ép cưới", "ep cuoi", "hào môn", "hao mon", "bá đạo", "ba dao",
            "xuyên không", "xuyen khong", "trọng sinh", "trong sinh",
            "cô vợ", "co vo", "tiểu tam", "tieu tam", "chủ tịch giả", "chu tich gia",
            "thiên kim", "thien kim", "phản diện", "phan dien",
            "nữ chính", "nu chinh", "nam chính", "nam chinh", "đại tiểu thư", "dai tieu thu",
            "truyện ma", "truyen ma", "truyện đêm", "truyen dem", "đọc truyện", "doc truyen",
            "truyện ngắn", "truyen ngan", "truyện dài", "truyen dai",
            "truyện audio", "truyen audio", "audio truyện", "audio truyen",
            "nghe truyện", "nghe truyen", "radio truyện", "radio truyen",
            "đêm tân hôn", "dem tan hon", "bí mật động trời", "bi mat dong troi",
            "đẫm nước mắt", "dam nuoc mat", "đuổi khỏi nhà", "duoi khoi nha",
            "đuổi tôi khỏi nhà", "mẹ chồng", "me chong", "con dâu", "con dau",
            "ngoại tình", "ngoai tinh", "chồng cũ", "chong cu", "vợ cũ", "vo cu",
            "ly hôn", "ly hon", "trả thù", "tra thu", "báo ứng", "bao ung",
            "gia tài", "gia tai", "di chúc", "di chuc", "thừa kế", "thua ke",
            "tâm sự đêm", "tam su dem", "chuyện đời", "chuyen doi",
            "kể chuyện", "ke chuyen", "audiobook", "sách nói", "sach noi",
            "podcast", "thời sự", "thoi su", "bản tin", "ban tin", "tin tức", "tin tuc",
            "gameplay", "walkthrough", "reaction"
        )
        if (movieDramaKeywords.any { combined.contains(it) }) return true
        if (Regex("\\b(tập|tap|episode|phần|phan|chương|chuong)\\s*\\d+\\b").containsMatchIn(combined)) return true

        // 2a. Audiobook / Story channels using "<Name> audio <number>" or "||" clickbait separators
        val titleLow = rawTitle.lowercase()
        val isLegitAudioTag = Regex("\\b(official|lyric|lyrics|hq|hd|hi-res|hires|lossless|spatial|3d|8d|dolby|studio|master|original)\\s+audio\\b")
            .containsMatchIn(titleLow)
        if (!isLegitAudioTag) {
            if (Regex("\\baudio\\s*\\d+\\b").containsMatchIn(combined)) return true
            if (artistLow.endsWith(" audio") || titleLow.contains(" audio ||") || titleLow.contains(" audio |")) return true
        }

        // 2b. Karaoke / Beat / Backing-track channels & videos (unless user explicitly searched for karaoke)
        if (!allowKaraoke) {
            val karaokeKeywords = listOf(
                "kara ", " kara", "[kara", "(kara",
                "beat chuẩn", "beat chuan", "nhạc beat", "nhac beat",
                "beat gốc", "beat goc", "beat nam", "beat nữ", "beat nu",
                "tone nam", "tone nữ", "tone nu", "tông nam", "tông nữ", "tong nam", "tong nu",
                "song ca karaoke", "phối beat", "phoi beat",
                "beat bolero", "beat nhạc", "beat nhac",
                "trọng hiếu karaoke", "âm nhạc karaoke", "am nhac karaoke"
            )
            if (karaokeKeywords.any { combined.contains(it) }) return true
            if (Regex("\\b(karaoke|kara|beat|backing\\s*track|sing\\s*along)\\b").containsMatchIn(combined)) return true
        }

        // 3. Online clickbait long-title guard & long video guard (>= 45 min)
        if (isOnline) {
            val musicMixHints = listOf(
                "nhạc", "nhac", "bolero", "liên khúc", "lien khuc", "lk ", "tuyển tập", "tuyen tap",
                "album", "remix", "nonstop", "mix", "mashup", "medley", "live", "concert",
                "hòa tấu", "hoa tau", "acoustic", "ballad", "trữ tình", "tru tinh",
                "lofi", "chill", "piano", "guitar", "violin", "sax", "ost", "music",
                "songs", "hits", "best of", "collection", "khúc", "tình ca", "tinh ca",
                "official mv", "official lyric", "feat", "ft.", "symphony", "concerto", "sonata"
            )
            val hasMusicHint = musicMixHints.any { combined.contains(it) }
            val titleWordCount = rawTitle.split(Regex("\\s+")).count { it.isNotBlank() }

            // Block clickbait story/drama titles with "||" separator or overly long sentence-like titles
            if (rawTitle.contains("||") && rawTitle.length >= 35 && !hasMusicHint) return true
            if ((rawTitle.length >= 75 || titleWordCount >= 14) && !hasMusicHint) return true
            if (rawTitle.length >= 115 && !combined.contains("liên khúc") && !combined.contains("lien khuc") &&
                !combined.contains("tuyển tập") && !combined.contains("tuyen tap") &&
                !combined.contains("mashup") && !combined.contains("medley") && !combined.contains("nonstop")
            ) return true

            if (durationSec >= 2700 && !hasMusicHint) return true
        }

        return false
    }

    private fun isNonMusicSpam(song: Song, allowKaraoke: Boolean = false): Boolean {
        if (!song.isOnlineSource) return false
        return isNonMusicTextSpam(
            title = song.title,
            artist = song.artist,
            album = song.album,
            durationSec = song.durationSec,
            isOnline = true,
            allowKaraoke = allowKaraoke
        )
    }

    private fun isNonMusicSpamAlbum(album: AlbumItem): Boolean {
        val lowId = album.id.trim().lowercase()
        val lowCov = album.coverArtId?.trim()?.lowercase().orEmpty()
        if (lowId.startsWith("hdd") || lowCov.startsWith("hdd")) return false
        return isNonMusicTextSpam(
            title = album.name,
            artist = album.artist,
            album = album.name,
            durationSec = 0,
            isOnline = true
        )
    }

    private fun isNonMusicSpamArtist(artist: ArtistItem): Boolean {
        val lowId = artist.id.trim().lowercase()
        if (lowId.startsWith("hdd")) return false
        return isNonMusicTextSpam(
            title = "",
            artist = artist.name,
            album = "",
            durationSec = 0,
            isOnline = true
        )
    }

    private fun songMatchesArtist(song: Song, targetArtist: String): Boolean {
        val target = targetArtist.trim().lowercase()
        if (target.isBlank()) return true
        val artistField = song.artist.trim().lowercase()
        if (artistField == target) return true
        // Match collaborations / featured artists (e.g. "Phương Ý, Quang Lê", "Phương Ý ft. ...")
        val separators = listOf(",", "&", "ft.", "feat.", "x", "|", "/")
        if (artistField.contains(target)) {
            val idx = artistField.indexOf(target)
            val beforeOk = idx == 0 || !artistField[idx - 1].isLetterOrDigit()
            val afterIdx = idx + target.length
            val afterOk = afterIdx >= artistField.length || !artistField[afterIdx].isLetterOrDigit()
            if (beforeOk && afterOk) return true
        }
        // Fallback for YouTube tracks where channel name differs but title explicitly starts with "Artist | ..."
        val titleField = song.title.trim().lowercase()
        if (titleField.startsWith("$target |") || titleField.startsWith("$target -")) return true
        return false
    }

    suspend fun getArtistSongs(artistId: String, artistName: String): List<Song> = runCatching {
        val cacheKey = "${artistId.trim().lowercase()}|${artistName.trim().lowercase()}"
        val now = System.currentTimeMillis()
        artistSongsCache[cacheKey]?.let { (ts, cachedList) ->
            if (now - ts < 10 * 60 * 1000L && cachedList.isNotEmpty()) {
                return@runCatching cachedList
            }
        }

        val collected = LinkedHashMap<String, Song>()

        // 1. Fast path: getTopSongs.view (Mirasonic returns up to 50 HDD + YouTube Music tracks in ONE call!)
        if (artistName.isNotBlank()) {
            val topTracks = withTimeoutOrNull(7000L) {
                runCatching {
                    val topSub = getJson("getTopSongs.view", mapOf("artist" to artistName, "count" to "50"))
                    val arr = topSub.optJSONObject("topSongs")?.optJSONArray("song")
                    parseSongs(arr)
                }.getOrDefault(emptyList())
            }.orEmpty()
            topTracks.forEach { s ->
                if (!isNonMusicSpam(s) && songMatchesArtist(s, artistName)) collected[s.id] = s
            }
            // If strict match filtered too aggressively but server returned tracks, keep clean ones
            if (collected.isEmpty() && topTracks.isNotEmpty()) {
                topTracks.filterNot { isNonMusicSpam(it) }.forEach { collected[it.id] = it }
            }
        }

        // 2. Only if getTopSongs returned fewer than 15 tracks, supplement in PARALLEL (never sequential 10-album loop!)
        if (collected.size < 15) {
            coroutineScope {
                val dAlbums = async {
                    if (artistId.isBlank()) return@async emptyList<Song>()
                    withTimeoutOrNull(6500L) {
                        runCatching {
                            val sub = getJson("getArtist.view", mapOf("id" to artistId))
                            val albums = parseAlbums(sub.optJSONObject("artist")?.optJSONArray("album"))
                            // Skip virtual single-video YouTube albums (al_<11-char>) which trigger heavy Endless Radio on Mirasonic
                            val realAlbums = albums.filterNot { al ->
                                al.id.startsWith("pl_") ||
                                    (al.id.startsWith("al_") && al.id.length == 14)
                            }.ifEmpty { albums.take(2) }
                            realAlbums.take(4).map { al ->
                                async {
                                    withTimeoutOrNull(3500L) { getAlbumSongs(al.id) }.orEmpty()
                                }
                            }.awaitAll().flatten()
                        }.getOrDefault(emptyList())
                    }.orEmpty()
                }
                val dSearch = async {
                    if (artistName.isBlank()) return@async emptyList<Song>()
                    withTimeoutOrNull(6000L) {
                        searchOnline(artistName, songCount = 35)
                    }.orEmpty()
                }

                (dAlbums.await() + dSearch.await()).forEach { s ->
                    if (!isNonMusicSpam(s) && songMatchesArtist(s, artistName)) {
                        collected[s.id] = s
                    }
                }
            }
        }

        val finalList = collected.values.toList()
        if (finalList.isNotEmpty()) {
            artistSongsCache[cacheKey] = now to finalList
        }
        finalList
    }.getOrDefault(emptyList())

    suspend fun getLyrics(song: Song, useLrcLib: Boolean = true): List<LyricLine> {
        val openLyrics: List<LyricLine> = runCatching {
            val sub = getJson("getLyricsBySongId.view", mapOf("id" to song.id))
            val list = sub.optJSONObject("lyricsList")?.optJSONArray("structuredLyrics")
            if (list != null && list.length() > 0) {
                val first = list.optJSONObject(0)
                val synced = first?.optBoolean("synced", false) == true
                val linesArr = first?.optJSONArray("line")
                if (linesArr != null && linesArr.length() > 0) {
                    return@runCatching buildList {
                        for (i in 0 until linesArr.length()) {
                            val l = linesArr.optJSONObject(i) ?: continue
                            val txt = l.optString("value", "").trim()
                            if (txt.isBlank()) continue
                            val start = if (synced && l.has("start")) l.optLong("start") else null
                            add(LyricLine(start, txt))
                        }
                    }
                }
            }
            emptyList<LyricLine>()
        }.getOrDefault(emptyList())

        val serverLyrics = if (openLyrics.isNotEmpty()) {
            openLyrics
        } else {
            runCatching {
                val sub = getJson(
                    "getLyrics.view",
                    mapOf("artist" to song.artist, "title" to song.title)
                )
                val raw = sub.optJSONObject("lyrics")?.optString("value", "") ?: ""
                parsePlainOrLrcLyrics(raw)
            }.getOrDefault(emptyList())
        }

        // If server already provides time-synced lyrics, use them immediately
        val serverHasSynced = serverLyrics.any { it.timeMs != null }
        if (serverHasSynced || !useLrcLib) {
            return serverLyrics
        }

        // Fallback to LRCLIB for synced lyrics (or plain lyrics if server had none)
        val lrcLines = fetchLyricsFromLrcLib(song)
        val lrcHasSynced = lrcLines.any { it.timeMs != null }
        return when {
            lrcHasSynced -> lrcLines
            serverLyrics.isNotEmpty() -> serverLyrics
            else -> lrcLines
        }
    }

    private fun cleanLrcLibQuery(raw: String): String {
        var s = stripHddPrefix(raw)
        s = s.replace(Regex("\\([^)]*(official|mv|video|lyric|lyrics|audio|live|remix|version|remaster|hd|hq|4k|flac|ape|feat|ft)[^)]*\\)", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("\\[[^\\]]*\\]"), " ")
        s = s.replace(Regex("\\b(feat\\.?|ft\\.?|featuring)\\b.*$", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("\\s+"), " ").trim()
        return s
    }

    private suspend fun fetchLyricsFromLrcLib(song: Song): List<LyricLine> {
        val cleanTitle = cleanLrcLibQuery(song.title).ifBlank { song.title.trim() }
        val cleanArtist = cleanLrcLibQuery(
            song.artist.split(",", ";", "&", " feat", " ft.", ignoreCase = true).firstOrNull().orEmpty()
        ).ifBlank { song.artist.trim() }
        if (cleanTitle.isBlank()) return emptyList()

        val cacheKey = "${cleanArtist.lowercase()}|${cleanTitle.lowercase()}|${song.durationSec}"
        lrcLibCache.get(cacheKey)?.let { return it }

        val fetched = withContext(Dispatchers.IO) {
            runCatching {
                // 1. Try exact match endpoint (/api/get) first when artist is known
                if (cleanArtist.isNotBlank()) {
                    val encTrack = URLEncoder.encode(cleanTitle, "UTF-8")
                    val encArtist = URLEncoder.encode(cleanArtist, "UTF-8")
                    val durPart = if (song.durationSec > 0) "&duration=${song.durationSec}" else ""
                    val getUrl = "https://lrclib.net/api/get?track_name=$encTrack&artist_name=$encArtist$durPart"
                    val req = Request.Builder()
                        .url(getUrl)
                        .header("User-Agent", "KhoaFy/1.7.12 (https://github.com/khoa81-prog/KhoaFy)")
                        .build()
                    http.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val obj = JSONObject(resp.body?.string().orEmpty())
                            val synced = obj.optString("syncedLyrics", "").trim()
                            if (synced.isNotBlank() && synced != "null") {
                                val parsed = parsePlainOrLrcLyrics(synced)
                                if (parsed.isNotEmpty()) return@runCatching parsed
                            }
                            val plain = obj.optString("plainLyrics", "").trim()
                            if (plain.isNotBlank() && plain != "null") {
                                val parsed = parsePlainOrLrcLyrics(plain)
                                if (parsed.isNotEmpty()) return@runCatching parsed
                            }
                        }
                    }
                }

                // 2. Fallback to search endpoint (/api/search) and pick best synced/duration match
                val encTrack = URLEncoder.encode(cleanTitle, "UTF-8")
                val encArtist = URLEncoder.encode(cleanArtist, "UTF-8")
                val searchUrl = if (cleanArtist.isNotBlank()) {
                    "https://lrclib.net/api/search?track_name=$encTrack&artist_name=$encArtist"
                } else {
                    "https://lrclib.net/api/search?q=$encTrack"
                }
                val req = Request.Builder()
                    .url(searchUrl)
                    .header("User-Agent", "KhoaFy/1.7.12 (https://github.com/khoa81-prog/KhoaFy)")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching emptyList()
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    if (arr.length() == 0) return@runCatching emptyList()

                    var bestSynced: List<LyricLine>? = null
                    var bestSyncedDiff = Int.MAX_VALUE
                    var bestPlain: List<LyricLine>? = null
                    var bestPlainDiff = Int.MAX_VALUE

                    for (i in 0 until arr.length().coerceAtMost(8)) {
                        val item = arr.optJSONObject(i) ?: continue
                        val dur = item.optDouble("duration", 0.0).toInt()
                        val diff = if (song.durationSec > 0 && dur > 0) kotlin.math.abs(dur - song.durationSec) else 0
                        val syncedRaw = item.optString("syncedLyrics", "").trim()
                        if (syncedRaw.isNotBlank() && syncedRaw != "null") {
                            val parsed = parsePlainOrLrcLyrics(syncedRaw)
                            if (parsed.isNotEmpty() && diff < bestSyncedDiff) {
                                bestSynced = parsed
                                bestSyncedDiff = diff
                            }
                        }
                        val plainRaw = item.optString("plainLyrics", "").trim()
                        if (plainRaw.isNotBlank() && plainRaw != "null") {
                            val parsed = parsePlainOrLrcLyrics(plainRaw)
                            if (parsed.isNotEmpty() && diff < bestPlainDiff) {
                                bestPlain = parsed
                                bestPlainDiff = diff
                            }
                        }
                    }
                    bestSynced ?: bestPlain ?: emptyList()
                }
            }.getOrDefault(emptyList())
        }

        lrcLibCache.put(cacheKey, fetched)
        return fetched
    }

    private fun parsePlainOrLrcLyrics(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@mapNotNull null
            if (trimmed.startsWith("[")) {
                val closeIdx = trimmed.indexOf(']')
                if (closeIdx > 1) {
                    val timeTag = trimmed.substring(1, closeIdx)
                    val text = trimmed.substring(closeIdx + 1).trim()
                    val colonIdx = timeTag.indexOf(':')
                    if (colonIdx > 0) {
                        val min = timeTag.substring(0, colonIdx).toLongOrNull()
                        val secPart = timeTag.substring(colonIdx + 1)
                        val dotIdx = secPart.indexOf('.')
                        val sec = (if (dotIdx >= 0) secPart.substring(0, dotIdx) else secPart).toLongOrNull()
                        val ms = if (dotIdx >= 0) {
                            secPart.substring(dotIdx + 1).padEnd(3, '0').take(3).toLongOrNull() ?: 0L
                        } else 0L
                        if (min != null && sec != null) {
                            return@mapNotNull if (text.isBlank()) null else LyricLine((min * 60 + sec) * 1000L + ms, text)
                        }
                    }
                }
            }
            LyricLine(null, trimmed)
        }
    }

    suspend fun starSong(songId: String): Boolean = runCatching {
        getJson("star.view", mapOf("id" to songId))
        true
    }.getOrDefault(false)

    suspend fun unstarSong(songId: String): Boolean = runCatching {
        getJson("unstar.view", mapOf("id" to songId))
        true
    }.getOrDefault(false)

    suspend fun starArtist(artistId: String): Boolean = runCatching {
        if (artistId.isBlank()) return@runCatching false
        getJson("star.view", mapOf("artistId" to artistId))
        true
    }.getOrDefault(false)

    suspend fun unstarArtist(artistId: String): Boolean = runCatching {
        if (artistId.isBlank()) return@runCatching false
        getJson("unstar.view", mapOf("artistId" to artistId))
        true
    }.getOrDefault(false)

    suspend fun scrobble(songId: String) {
        runCatching {
            getJson("scrobble.view", mapOf("id" to songId, "submission" to "true"))
        }
    }

    private fun extractHddFolderKeys(path: String): Pair<String, String> {
        val parts = path.replace('\\', '/')
            .split('/')
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (parts.size < 2) return "" to ""
        val generic = setOf(
            "music", "audio", "hdd", "data", "media", "flac", "lossless",
            "share", "mnt", "storage", "downloads", "download", "library", "songs", "albums"
        )
        val dirs = parts.dropLast(1)
        val leaf = dirs.lastOrNull()?.lowercase()?.takeIf { it !in generic }.orEmpty()
        val parent = dirs.dropLast(1).lastOrNull()?.lowercase()?.takeIf { it !in generic }.orEmpty()
        return leaf to parent
    }

    suspend fun getSimilarSongs(seed: Song, count: Int = 25): List<Song> = coroutineScope {
        val targetSource = seed.musicSource
        val seedArtistClean = seed.artist.trim()
        val hasValidArtist = seedArtistClean.isNotBlank() &&
            !seedArtistClean.equals("Nghệ sĩ không rõ", ignoreCase = true) &&
            !seedArtistClean.equals("Unknown Artist", ignoreCase = true) &&
            !seedArtistClean.equals("Various Artists", ignoreCase = true)

        fun normTitle(t: String): String = stripHddPrefix(t).lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val seedTitleNorm = normTitle(seed.title)

        // =========================================================================
        // BRANCH 1: STRICTLY HDD-ONLY SMART RADIO (Zero YouTube / YTM mixing!)
        // =========================================================================
        if (targetSource == MusicSource.HDD) {
            val hddLib = getHddLibrary(forceRefresh = false)
            val allHdd = hddLib.songs.filter { it.musicSource == MusicSource.HDD && it.id != seed.id }
            val (seedLeafFolder, seedParentFolder) = extractHddFolderKeys(seed.path)
            val seedGenreLow = seed.genre.trim().lowercase()
            val genericGenres = setOf("", "unknown", "other", "misc", "music", "audio")

            val seenTitles = hashSetOf(seedTitleNorm)
            val sameArtistPool = mutableListOf<Song>()
            val sameFolderPool = mutableListOf<Song>()
            val sameGenrePool = mutableListOf<Song>()

            // 1a. Same Artist on HDD (highest priority)
            if (hasValidArtist) {
                allHdd.filter { songMatchesArtist(it, seedArtistClean) }.shuffled().forEach { s ->
                    val tn = normTitle(s.title)
                    if (tn !in seenTitles) {
                        seenTitles.add(tn)
                        sameArtistPool.add(s)
                    }
                }
            }

            // 1b. Same HDD Folder / Parent Category (e.g. Nhac Phap, Bolero, Nhac Tru Tinh)
            if (seedLeafFolder.isNotBlank() || seedParentFolder.isNotBlank()) {
                val perArtistCap = HashMap<String, Int>()
                allHdd.shuffled().forEach { s ->
                    val tn = normTitle(s.title)
                    if (tn in seenTitles) return@forEach
                    val (leaf, parent) = extractHddFolderKeys(s.path)
                    val sameDir = (seedLeafFolder.isNotBlank() && (leaf == seedLeafFolder || parent == seedLeafFolder)) ||
                        (seedParentFolder.isNotBlank() && (parent == seedParentFolder || leaf == seedParentFolder))
                    if (sameDir) {
                        val aKey = s.artist.trim().lowercase()
                        val c = perArtistCap[aKey] ?: 0
                        if (c < 3) {
                            perArtistCap[aKey] = c + 1
                            seenTitles.add(tn)
                            sameFolderPool.add(s)
                        }
                    }
                }
            }

            // 1c. Same Genre (+ similar era/year) on HDD
            if (seedGenreLow !in genericGenres) {
                val perArtistCap = HashMap<String, Int>()
                val genreCandidates = allHdd
                    .filter { it.genre.trim().lowercase() == seedGenreLow }
                    .sortedBy { s ->
                        if (seed.year > 0 && s.year > 0) kotlin.math.abs(s.year - seed.year) else 50
                    }
                genreCandidates.forEach { s ->
                    val tn = normTitle(s.title)
                    if (tn in seenTitles) return@forEach
                    val aKey = s.artist.trim().lowercase()
                    val c = perArtistCap[aKey] ?: 0
                    if (c < 2) {
                        perArtistCap[aKey] = c + 1
                        seenTitles.add(tn)
                        sameGenrePool.add(s)
                    }
                }
            }

            // 1d. Server fallback (strictly filtered to MusicSource.HDD only!)
            val secondaryPool = (sameFolderPool + sameGenrePool).toMutableList()
            if (sameArtistPool.size + secondaryPool.size < count) {
                val srvHdd = withTimeoutOrNull(5000L) {
                    runCatching {
                        val sub = getJson("getSimilarSongs2.view", mapOf("id" to seed.id, "count" to (count * 2).toString()))
                        parseSongs(sub.optJSONObject("similarSongs2")?.optJSONArray("song"))
                    }.getOrDefault(emptyList())
                }.orEmpty().filter { it.musicSource == MusicSource.HDD && it.id != seed.id }

                val perArtistCap = HashMap<String, Int>()
                srvHdd.forEach { s ->
                    val tn = normTitle(s.title)
                    if (tn in seenTitles) return@forEach
                    if (hasValidArtist && songMatchesArtist(s, seedArtistClean)) {
                        seenTitles.add(tn)
                        sameArtistPool.add(s)
                    } else {
                        val aKey = s.artist.trim().lowercase()
                        val c = perArtistCap[aKey] ?: 0
                        if (c < 2) {
                            perArtistCap[aKey] = c + 1
                            seenTitles.add(tn)
                            secondaryPool.add(s)
                        }
                    }
                }
            }

            // Interleave ~45% same artist HDD + ~55% same folder/genre HDD
            val result = LinkedHashMap<String, Song>()
            var aIdx = 0
            var sIdx = 0
            while (result.size < count && (aIdx < sameArtistPool.size || sIdx < secondaryPool.size)) {
                if (aIdx < sameArtistPool.size) {
                    val track = sameArtistPool[aIdx++]
                    result[track.id] = track
                }
                if (result.size >= count) break
                repeat(2) {
                    if (result.size < count && sIdx < secondaryPool.size) {
                        val track = secondaryPool[sIdx++]
                        result[track.id] = track
                    }
                }
            }
            return@coroutineScope result.values.toList()
        }

        // =========================================================================
        // BRANCH 2: ONLINE SMART RADIO (YouTube Music / YouTube) — NEVER mixes HDD, prefers exact sub-source,
        //           falls back to other online radio tracks if Mirasonic omits sub-source tags so queue ALWAYS hits 20-25 tracks!
        // =========================================================================
        fun prioritizeOnlineSubSource(list: List<Song>): List<Song> {
            val onlineOnly = list.filter { it.musicSource != MusicSource.HDD }
            val exact = onlineOnly.filter { it.musicSource == targetSource }
            val otherOnline = onlineOnly.filter { it.musicSource != targetSource }
            return if (exact.size >= 12) exact else exact + otherOnline
        }

        val dArtistTop = async {
            if (!hasValidArtist) return@async emptyList<Song>()
            val fetched = withTimeoutOrNull(5500L) {
                runCatching {
                    val topSub = getJson("getTopSongs.view", mapOf("artist" to seedArtistClean, "count" to "30"))
                    parseSongs(topSub.optJSONObject("topSongs")?.optJSONArray("song"))
                }.getOrDefault(emptyList())
            }.orEmpty().filter { s ->
                s.musicSource != MusicSource.HDD &&
                    s.id != seed.id &&
                    normTitle(s.title) != seedTitleNorm &&
                    songMatchesArtist(s, seedArtistClean) &&
                    !isNonMusicSpam(s)
            }
            prioritizeOnlineSubSource(fetched)
        }

        val dRawSimilar = async {
            val fetchCount = (count * 2).coerceIn(35, 55)
            val primaryRaw = withTimeoutOrNull(6500L) {
                runCatching {
                    val sub = getJson("getSimilarSongs2.view", mapOf("id" to seed.id, "count" to fetchCount.toString()))
                    parseSongs(sub.optJSONObject("similarSongs2")?.optJSONArray("song"))
                }.getOrDefault(emptyList())
            }.orEmpty().filter { it.musicSource != MusicSource.HDD }

            val combined = if (primaryRaw.size >= 10) {
                primaryRaw
            } else {
                val fallbackRaw = withTimeoutOrNull(5500L) {
                    runCatching {
                        val sub = getJson("getSimilarSongs.view", mapOf("id" to seed.id, "count" to fetchCount.toString()))
                        parseSongs(sub.optJSONObject("similarSongs")?.optJSONArray("song"))
                    }.getOrDefault(emptyList())
                }.orEmpty().filter { it.musicSource != MusicSource.HDD }
                (primaryRaw + fallbackRaw).distinctBy { it.id }
            }
            prioritizeOnlineSubSource(combined)
        }

        val artistPool = dArtistTop.await().distinctBy { normTitle(it.title) }.toMutableList()
        val rawSimilar = dRawSimilar.await().filter { s ->
            s.musicSource != MusicSource.HDD && s.id != seed.id && normTitle(s.title) != seedTitleNorm
        }

        // Anti-Hijack Spam Filter (v1.8.1)
        val nonSeedArtistCounts = HashMap<String, Int>()
        rawSimilar.forEach { s ->
            if (!hasValidArtist || !songMatchesArtist(s, seedArtistClean)) {
                val k = s.artist.trim().lowercase()
                if (k.isNotBlank()) {
                    nonSeedArtistCounts[k] = (nonSeedArtistCounts[k] ?: 0) + 1
                }
            }
        }
        val hijackerThreshold = (rawSimilar.size * 0.30f).toInt().coerceAtLeast(4)
        val hijackerArtists = nonSeedArtistCounts.filter { (_, c) -> c >= hijackerThreshold }.keys

        val perArtistCap = HashMap<String, Int>()
        val cleanSimilarPool = mutableListOf<Song>()
        val seenTitles = hashSetOf(seedTitleNorm)

        rawSimilar.forEach { s ->
            val tNorm = normTitle(s.title)
            if (tNorm in seenTitles) return@forEach
            val isSameArtist = hasValidArtist && songMatchesArtist(s, seedArtistClean)
            if (isSameArtist) {
                if (!isNonMusicSpam(s)) {
                    seenTitles.add(tNorm)
                    artistPool.add(s)
                }
                return@forEach
            }
            val aKey = s.artist.trim().lowercase()
            if (aKey in hijackerArtists) return@forEach
            if (isNonMusicSpam(s)) return@forEach
            val curCnt = perArtistCap[aKey] ?: 0
            if (curCnt >= 2) return@forEach
            perArtistCap[aKey] = curCnt + 1
            seenTitles.add(tNorm)
            cleanSimilarPool.add(s)
        }

        // Supplement strictly from Online (never HDD) if pool is below target count (20-25)
        if (artistPool.size + cleanSimilarPool.size < count && hasValidArtist) {
            val extra = prioritizeOnlineSubSource(
                withTimeoutOrNull(5500L) {
                    searchOnline(seedArtistClean, songCount = 35)
                }.orEmpty()
            )
            extra.forEach { s ->
                val tNorm = normTitle(s.title)
                if (s.id != seed.id && tNorm !in seenTitles && !isNonMusicSpam(s)) {
                    seenTitles.add(tNorm)
                    if (songMatchesArtist(s, seedArtistClean)) {
                        artistPool.add(s)
                    } else {
                        val aKey = s.artist.trim().lowercase()
                        val curCnt = perArtistCap[aKey] ?: 0
                        if (curCnt < 2) {
                            perArtistCap[aKey] = curCnt + 1
                            cleanSimilarPool.add(s)
                        }
                    }
                }
            }
        }

        // Interleave ~45% Seed Artist + ~55% Diverse Similar Artists (same source ONLY)
        val distinctArtistPool = artistPool.distinctBy { it.id }.shuffled()
        val result = LinkedHashMap<String, Song>()
        var aIdx = 0
        var sIdx = 0
        while (result.size < count && (aIdx < distinctArtistPool.size || sIdx < cleanSimilarPool.size)) {
            if (aIdx < distinctArtistPool.size) {
                val track = distinctArtistPool[aIdx++]
                result[track.id] = track
            }
            if (result.size >= count) break
            repeat(2) {
                if (result.size < count && sIdx < cleanSimilarPool.size) {
                    val track = cleanSimilarPool[sIdx++]
                    result[track.id] = track
                }
            }
        }
        result.values.toList()
    }

    suspend fun searchOnline(query: String, songCount: Int = 35): List<Song> = runCatching {
        val sub = getJson(
            "search3.view",
            mapOf(
                "query" to query,
                "songCount" to songCount.toString(),
                "albumCount" to "0",
                "artistCount" to "0"
            )
        )
        val arr = sub.optJSONObject("searchResult3")?.optJSONArray("song")
        val raw = parseSongs(arr)
        val qLow = query.lowercase()
        val wantsKaraoke = qLow.contains("karaoke") || Regex("\\bbeat\\b").containsMatchIn(qLow)
        raw.filterNot { isNonMusicSpam(it, allowKaraoke = wantsKaraoke) }
    }.getOrDefault(emptyList())

    data class LyricsSearchResult(
        val matchedTitles: List<String>,
        val songs: List<Song>
    )

    private fun cleanOnlineVideoTitle(raw: String): String {
        var s = raw
            .replace(Regex("""\([^)]*(official|video|mv|lyric|audio|hd|4k|live|karaoke|beat|full|ver|remix|nhạc|lời)[^)]*\)""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\[[^\]]*\]"""), " ")
            .replace(Regex("""【[^】]*】"""), " ")
            .replace(Regex("""(?i)\b(official\s+music\s+video|official\s+video|official\s+mv|official\s+audio|music\s+video|lyric\s+video|lyrics|vietsub|karaoke|hd\s*1080p|4k)\b"""), " ")
            .replace("|", " ")
            .replace("•", " ")
            .replace("–", " ")
            .replace("—", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        // Remove trailing standalone hyphens/slashes
        s = s.trim('-', '/', ':', ' ')
        return s.take(75).trim()
    }

    // 1. Genius Full-Text Lyric Body Search API (no API key needed; indexes English & Vietnamese lyrics)
    private suspend fun lookupGeniusLyricCandidates(lyricQuery: String): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(lyricQuery, "UTF-8")
            val req = Request.Builder()
                .url("https://genius.com/api/search/lyric?q=$encoded")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                .header("Accept", "application/json")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) return@runCatching emptyList()
                val root = JSONObject(raw)
                val sections = root.optJSONObject("response")?.optJSONArray("sections")
                    ?: return@runCatching emptyList()
                val pairs = LinkedHashSet<Pair<String, String>>()
                for (i in 0 until sections.length()) {
                    val sec = sections.optJSONObject(i) ?: continue
                    val hits = sec.optJSONArray("hits") ?: continue
                    for (j in 0 until hits.length()) {
                        val hit = hits.optJSONObject(j) ?: continue
                        val res = hit.optJSONObject("result") ?: continue
                        val title = res.optString("title", "").trim()
                        val artist = res.optJSONObject("primary_artist")?.optString("name", "")?.trim().orEmpty()
                        if (title.isNotBlank()) {
                            pairs.add(title to artist)
                        }
                        if (pairs.size >= 4) break
                    }
                    if (pairs.size >= 4) break
                }
                pairs.toList()
            }
        }.getOrDefault(emptyList())
    }

    // 2. YouTube Web Lyric & Caption Search (very strong for Vietnamese Bolero / pre-1975 / V-pop & English lyrics)
    private suspend fun lookupYouTubeLyricCandidates(lyricQuery: String): List<String> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(lyricQuery, "UTF-8")
            val req = Request.Builder()
                .url("https://www.youtube.com/results?search_query=$encoded")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val html = resp.body?.string().orEmpty()
                if (html.isBlank()) return@runCatching emptyList()

                val titleRegex = Regex(""""title":\{"runs":\[\{"text":"([^"\\]*(?:\\.[^"\\]*)*)"\}""")
                val chunks = html.split("\"videoRenderer\":")
                val found = LinkedHashSet<String>()
                for (c in chunks.drop(1).take(12)) {
                    val m = titleRegex.find(c) ?: continue
                    val rawEscaped = m.groupValues[1]
                    val decoded = runCatching {
                        JSONObject("{\"t\":\"$rawEscaped\"}").optString("t", rawEscaped)
                    }.getOrDefault(rawEscaped)
                    val cleaned = cleanOnlineVideoTitle(decoded)
                    if (cleaned.length >= 2) {
                        found.add(cleaned)
                    }
                    if (found.size >= 4) break
                }
                found.toList()
            }
        }.getOrDefault(emptyList())
    }

    suspend fun searchByLyrics(lyricSnippet: String, songCount: Int = 35): LyricsSearchResult = runCatching {
        val clean = lyricSnippet.trim()
        if (clean.isEmpty()) return@runCatching LyricsSearchResult(emptyList(), emptyList())

        coroutineScope {
            val dGenius = async { lookupGeniusLyricCandidates(clean) }
            val dYouTube = async { lookupYouTubeLyricCandidates(clean) }

            val geniusPairs = dGenius.await()
            val ytTitles = dYouTube.await()

            val displayLabels = LinkedHashSet<String>()
            val queryList = LinkedHashSet<String>()

            geniusPairs.take(3).forEach { (track, artist) ->
                val label = if (artist.isNotBlank()) "$track - $artist" else track
                displayLabels.add(label)
                queryList.add(if (artist.isNotBlank()) "$track $artist" else track)
            }
            ytTitles.take(3).forEach { t ->
                displayLabels.add(t)
                queryList.add(t)
            }

            val resolvedSongs = if (queryList.isNotEmpty()) {
                queryList.take(4).map { q ->
                    async { searchOnline(q, songCount = 8) }
                }.awaitAll().flatten()
            } else {
                // Only fall back to raw Mirasonic query when online lyric servers returned nothing
                searchOnline(clean, songCount = 15)
            }

            val merged = LinkedHashMap<String, Song>()
            resolvedSongs.forEach { merged[it.id] = it }

            LyricsSearchResult(
                matchedTitles = displayLabels.take(4),
                songs = merged.values.take(songCount)
            )
        }
    }.getOrDefault(LyricsSearchResult(emptyList(), emptyList()))

    suspend fun createPlaylistWithSongs(name: String, songIds: List<String>): Result<String> = runCatching {
        val cleanName = name.trim().ifBlank { "KhoaFy Imported Playlist" }
        val uniqueIds = songIds.distinct()
        val firstBatch = uniqueIds.take(20)
        val createParams = mutableListOf("name" to cleanName)
        firstBatch.forEach { id -> createParams.add("songId" to id) }

        val sub = getJsonMulti("createPlaylist.view", createParams)
        var playlistId = sub.optJSONObject("playlist")?.optString("id").orEmpty()

        // Fallback lookup by name if server didn't return playlist.id in createPlaylist response
        if (playlistId.isBlank()) {
            playlistId = getPlaylists().lastOrNull { it.name == cleanName }?.id.orEmpty()
        }

        val remaining = uniqueIds.drop(20)
        if (remaining.isNotEmpty() && playlistId.isNotBlank()) {
            for (chunk in remaining.chunked(20)) {
                val updateParams = mutableListOf("playlistId" to playlistId)
                chunk.forEach { id -> updateParams.add("songIdToAdd" to id) }
                getJsonMulti("updatePlaylist.view", updateParams)
            }
        }
        playlistId.ifBlank { cleanName }
    }

    enum class AddToPlaylistResult { ADDED, ALREADY_EXISTS }

    suspend fun addSongToPlaylist(playlistId: String, song: Song): Result<AddToPlaylistResult> = runCatching {
        val existing = getPlaylistSongs(playlistId)
        val targetTitle = stripHddPrefix(song.title).trim().lowercase()
        val targetArtist = song.artist.trim().lowercase()
        val alreadyExists = existing.any { ex ->
            ex.id == song.id || (
                targetTitle.isNotBlank() &&
                    stripHddPrefix(ex.title).trim().lowercase() == targetTitle &&
                    ex.artist.trim().lowercase() == targetArtist
                )
        }
        if (alreadyExists) {
            return@runCatching AddToPlaylistResult.ALREADY_EXISTS
        }
        getJsonMulti(
            "updatePlaylist.view",
            listOf("playlistId" to playlistId, "songIdToAdd" to song.id)
        )
        AddToPlaylistResult.ADDED
    }

    suspend fun removeSongFromPlaylist(playlistId: String, songIndex: Int): Result<Unit> = runCatching {
        getJsonMulti(
            "updatePlaylist.view",
            listOf("playlistId" to playlistId, "songIndexToRemove" to songIndex.toString())
        )
        Unit
    }

    suspend fun removeDuplicatesFromPlaylist(playlistId: String, currentSongs: List<Song>): Result<Int> = runCatching {
        val seenIds = HashSet<String>()
        val seenMeta = HashSet<String>()
        val dupIndices = mutableListOf<Int>()
        currentSongs.forEachIndexed { idx, s ->
            val titleKey = stripHddPrefix(s.title).trim().lowercase()
            val artistKey = s.artist.trim().lowercase()
            val metaKey = if (titleKey.isNotBlank()) "$titleKey|||$artistKey" else ""
            val isDup = !seenIds.add(s.id) || (metaKey.isNotBlank() && !seenMeta.add(metaKey))
            if (isDup) {
                dupIndices.add(idx)
            }
        }
        if (dupIndices.isEmpty()) return@runCatching 0
        val params = mutableListOf("playlistId" to playlistId)
        dupIndices.forEach { idx ->
            params.add("songIndexToRemove" to idx.toString())
        }
        getJsonMulti("updatePlaylist.view", params)
        dupIndices.size
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> = runCatching {
        getJson("deletePlaylist.view", mapOf("id" to playlistId))
        Unit
    }

    /**
     * Admin-only: permanently deletes a local HDD audio file via Mirasonic's /rest/deleteHddSong.view endpoint.
     */
    suspend fun deleteHddSong(songId: String, songPath: String = ""): Result<String> = runCatching {
        if (!isAdminUser) {
            error("Chỉ tài khoản admin mới có quyền xóa nhạc trên ổ cứng HDD")
        }
        val params = mutableMapOf("id" to songId)
        if (songPath.isNotBlank()) {
            params["path"] = songPath
        }
        val sub = getJson("deleteHddSong.view", params)
        hddLibraryCache = null
        sub.optString("message").ifBlank { "Đã xóa bài hát khỏi ổ cứng HDD" }
    }


    suspend fun saveUserSettingsToServer(settingsJson: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val url = buildUrlMulti("saveUserPrefs.view", emptyList())
            val form = FormBody.Builder()
                .add("data", settingsJson)
                .build()
            val req = Request.Builder()
                .url(url)
                .post(form)
                .build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string() ?: throw Exception("Phản hồi rỗng từ máy chủ")
                if (!resp.isSuccessful) throw Exception("HTTP ${resp.code}")
                val sub = JSONObject(body).optJSONObject("subsonic-response")
                    ?: throw Exception("Máy chủ chưa bật tính năng lưu cấu hình (K36)")
                if (sub.optString("status") != "ok") {
                    val err = sub.optJSONObject("error")?.optString("message") ?: "Không lưu được cấu hình"
                    throw Exception(err)
                }
            }
            Unit
        }
    }

    suspend fun loadUserSettingsFromServer(): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            val sub = getJson("getUserPrefs.view")
            val raw = sub.optString("data", "").trim()
            raw.takeIf { it.startsWith("{") }
        }
    }

    suspend fun savePlayQueue(songIds: List<String>, currentId: String, positionMs: Long): Boolean = runCatching {
        if (songIds.isEmpty() || currentId.isBlank()) return@runCatching false
        val params = mutableListOf<Pair<String, String>>()
        songIds.take(40).forEach { id -> params.add("id" to id) }
        params.add("current" to currentId)
        params.add("position" to positionMs.coerceAtLeast(0L).toString())
        getJsonMulti("savePlayQueue.view", params)
        true
    }.getOrDefault(false)

    suspend fun getPlayQueue(): RemotePlayQueue? = runCatching {
        val sub = getJson("getPlayQueue.view")
        val pq = sub.optJSONObject("playQueue") ?: return@runCatching null
        val entries = parseSongs(pq.optJSONArray("entry"))
        if (entries.isEmpty()) return@runCatching null
        val curId = pq.optString("current", "").ifBlank { entries.first().id }
        val posMs = pq.optLong("position", 0L).coerceAtLeast(0L)
        val changedBy = pq.optString("changedBy", "")
        RemotePlayQueue(
            currentId = curId,
            positionMs = posMs,
            songs = entries,
            changedBy = changedBy
        )
    }.getOrNull()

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
                        durationSec = o.optInt("duration", 0),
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

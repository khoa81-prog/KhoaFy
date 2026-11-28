package com.khoa.khoafy.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ExternalTrack(
    val title: String,
    val artist: String
)

data class ExternalPlaylist(
    val name: String,
    val source: String,
    val tracks: List<ExternalTrack>
)

data class ImportProgress(
    val stage: String,
    val current: Int = 0,
    val total: Int = 0,
    val matched: Int = 0
)

data class ImportResult(
    val playlistName: String,
    val source: String,
    val totalFound: Int,
    val matchedCount: Int,
    val unmatchedSample: List<String>
)

object PlaylistImporter {

    private val http = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    suspend fun importFromUrl(
        rawUrl: String,
        customName: String?,
        client: SubsonicClient,
        onProgress: (ImportProgress) -> Unit
    ): Result<ImportResult> = runCatching {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            throw IllegalArgumentException("Vui lòng dán đường dẫn playlist Spotify hoặc YouTube Music.")
        }

        onProgress(ImportProgress(stage = "Đang đọc danh sách bài hát từ link..."))
        val external = fetchExternalPlaylist(trimmed)
        if (external.tracks.isEmpty()) {
            throw Exception("Không tìm thấy bài hát nào. Hãy đảm bảo playlist đang ở chế độ Công khai (Public) hoặc Không công khai (Unlisted).")
        }

        val finalName = customName?.trim()?.takeIf { it.isNotBlank() } ?: external.name
        val matchedIds = mutableListOf<String>()
        val seenIds = HashSet<String>()
        val unmatched = mutableListOf<String>()
        val total = external.tracks.size

        for ((index, track) in external.tracks.withIndex()) {
            onProgress(
                ImportProgress(
                    stage = "Đang tìm trên Mirasonic (${index + 1}/$total): ${track.title}",
                    current = index + 1,
                    total = total,
                    matched = matchedIds.size
                )
            )
            val found = matchTrackOnMirasonic(client, track)
            if (found != null) {
                if (seenIds.add(found.id)) {
                    matchedIds.add(found.id)
                }
            } else {
                val label = if (track.artist.isNotBlank()) "${track.title} - ${track.artist}" else track.title
                unmatched.add(label)
            }
        }

        if (matchedIds.isEmpty()) {
            throw Exception("Không khớp được bài nào trên máy chủ Mirasonic.")
        }

        onProgress(
            ImportProgress(
                stage = "Đang tạo playlist \"$finalName\" (${matchedIds.size} bài)...",
                current = total,
                total = total,
                matched = matchedIds.size
            )
        )

        val createRes = client.createPlaylistWithSongs(finalName, matchedIds)
        if (createRes.isFailure) {
            throw createRes.exceptionOrNull() ?: Exception("Không thể tạo playlist trên Mirasonic.")
        }

        ImportResult(
            playlistName = finalName,
            source = external.source,
            totalFound = total,
            matchedCount = matchedIds.size,
            unmatchedSample = unmatched.take(5)
        )
    }

    private suspend fun fetchExternalPlaylist(rawUrl: String): ExternalPlaylist = withContext(Dispatchers.IO) {
        val low = rawUrl.lowercase()
        when {
            low.contains("spotify.com") || low.contains("spotify.link") || low.contains("spoti.fi") || low.startsWith("spotify:playlist:") -> {
                fetchSpotifyPlaylist(rawUrl)
            }
            low.contains("youtube.com") || low.contains("youtu.be") -> {
                fetchYouTubePlaylist(rawUrl)
            }
            else -> {
                throw IllegalArgumentException("Chỉ hỗ trợ link playlist từ Spotify hoặc YouTube / YouTube Music.")
            }
        }
    }

    private fun fetchSpotifyPlaylist(rawUrl: String): ExternalPlaylist {
        val playlistId = extractSpotifyPlaylistId(rawUrl)
            ?: throw IllegalArgumentException("Không nhận diện được mã Playlist Spotify từ link này.")

        val embedUrl = "https://open.spotify.com/embed/playlist/$playlistId"
        val req = Request.Builder()
            .url(embedUrl)
            .header("User-Agent", DESKTOP_UA)
            .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8")
            .build()

        val html = http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("Spotify trả về lỗi HTTP ${resp.code} (hãy kiểm tra playlist có đang Public không).")
            resp.body?.string() ?: throw Exception("Không đọc được dữ liệu từ Spotify.")
        }

        val marker = "id=\"__NEXT_DATA__\""
        val markerIdx = html.indexOf(marker)
        if (markerIdx < 0) {
            throw Exception("Không đọc được danh sách bài hát Spotify. Hãy kiểm tra link có phải playlist công khai không.")
        }
        val jsonStart = html.indexOf('>', markerIdx) + 1
        val jsonEnd = html.indexOf("</script>", jsonStart)
        if (jsonStart <= 0 || jsonEnd <= jsonStart) {
            throw Exception("Cấu trúc trang Spotify không hợp lệ.")
        }

        val root = JSONObject(html.substring(jsonStart, jsonEnd))
        val entity = root.optJSONObject("props")
            ?.optJSONObject("pageProps")
            ?.optJSONObject("state")
            ?.optJSONObject("data")
            ?.optJSONObject("entity")

        val playlistName = entity?.optString("name")?.takeIf { it.isNotBlank() } ?: "Spotify Playlist"
        val trackList = entity?.optJSONArray("trackList") ?: findJsonArrayByKey(root, "trackList")
            ?: throw Exception("Không thấy danh sách bài hát trong playlist Spotify này.")

        val tracks = buildList {
            for (i in 0 until trackList.length()) {
                val item = trackList.optJSONObject(i) ?: continue
                val title = item.optString("title", "").trim()
                val subtitle = item.optString("subtitle", "").replace('\u00A0', ' ').trim()
                if (title.isNotBlank()) {
                    add(ExternalTrack(title = title, artist = subtitle))
                }
            }
        }

        return ExternalPlaylist(
            name = playlistName,
            source = "Spotify",
            tracks = tracks
        )
    }

    private fun extractSpotifyPlaylistId(rawUrl: String): String? {
        if (rawUrl.startsWith("spotify:playlist:", ignoreCase = true)) {
            return rawUrl.substringAfter("spotify:playlist:").substringBefore('?').trim().takeIf { it.isNotBlank() }
        }
        var targetUrl = rawUrl
        if (rawUrl.contains("spotify.link", true) || rawUrl.contains("spoti.fi", true)) {
            val req = Request.Builder().url(rawUrl).header("User-Agent", DESKTOP_UA).build()
            runCatching {
                http.newCall(req).execute().use { resp ->
                    targetUrl = resp.request.url.toString()
                }
            }
        }
        val idx = targetUrl.indexOf("/playlist/")
        if (idx < 0) return null
        val after = targetUrl.substring(idx + "/playlist/".length)
        return after.substringBefore('?').substringBefore('/').trim().takeIf { it.isNotBlank() }
    }

    private fun fetchYouTubePlaylist(rawUrl: String): ExternalPlaylist {
        val listId = rawUrl.toHttpUrlOrNull()?.queryParameter("list")?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Link YouTube / YouTube Music chưa có tham số 'list=' của playlist.")

        val url = "https://www.youtube.com/playlist?list=$listId"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Cookie", "CONSENT=YES+cb.20210328-17-p0.en+FX+417")
            .build()

        val html = http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("YouTube trả về lỗi HTTP ${resp.code}.")
            resp.body?.string() ?: throw Exception("Không đọc được dữ liệu từ YouTube.")
        }

        val jsonText = extractJsonAfterMarker(html, "var ytInitialData = ")
            ?: extractJsonAfterMarker(html, "window[\"ytInitialData\"] = ")
            ?: throw Exception("Không tìm thấy dữ liệu playlist YouTube. Hãy đảm bảo playlist đang Public hoặc Unlisted.")

        val root = JSONObject(jsonText)
        val playlistName = root.optJSONObject("metadata")
            ?.optJSONObject("playlistMetadataRenderer")
            ?.optString("title")
            ?.takeIf { it.isNotBlank() }
            ?: "YouTube Music Playlist"

        val tracks = mutableListOf<ExternalTrack>()
        collectYouTubeVideos(root, tracks)

        return ExternalPlaylist(
            name = playlistName,
            source = "YouTube Music",
            tracks = tracks
        )
    }

    private fun extractJsonAfterMarker(html: String, marker: String): String? {
        val idx = html.indexOf(marker)
        if (idx < 0) return null
        val start = html.indexOf('{', idx + marker.length)
        if (start < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until html.length) {
            val ch = html[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return html.substring(start, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    private fun collectYouTubeVideos(node: Any?, out: MutableList<ExternalTrack>) {
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("playlistVideoRenderer")
                if (renderer != null) {
                    val title = extractYtText(renderer.optJSONObject("title")).trim()
                    val artistRaw = extractYtText(renderer.optJSONObject("shortBylineText")).trim()
                    val artist = if (artistRaw.endsWith(" - Topic", ignoreCase = true)) {
                        artistRaw.dropLast(" - Topic".length).trim()
                    } else {
                        artistRaw
                    }
                    if (title.isNotBlank() &&
                        !title.equals("[Deleted video]", ignoreCase = true) &&
                        !title.equals("[Private video]", ignoreCase = true)
                    ) {
                        out.add(ExternalTrack(title = title, artist = artist))
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k != "playlistVideoRenderer") {
                        collectYouTubeVideos(node.opt(k), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectYouTubeVideos(node.opt(i), out)
                }
            }
        }
    }

    private fun extractYtText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText", "")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text", "").orEmpty())
            }
        }
    }

    private fun findJsonArrayByKey(node: Any?, targetKey: String): JSONArray? {
        when (node) {
            is JSONObject -> {
                val direct = node.optJSONArray(targetKey)
                if (direct != null) return direct
                val keys = node.keys()
                while (keys.hasNext()) {
                    val res = findJsonArrayByKey(node.opt(keys.next()), targetKey)
                    if (res != null) return res
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val res = findJsonArrayByKey(node.opt(i), targetKey)
                    if (res != null) return res
                }
            }
        }
        return null
    }

    private fun cleanTitle(title: String): String {
        var result = title
        val noiseTags = listOf(
            "(Official Video)", "(Official Music Video)", "(Official Audio)", "(Official MV)",
            "[Official Video]", "[Official Music Video]", "[Official Audio]", "[Official MV]",
            "(Lyrics)", "[Lyrics]", "(Lyric Video)", "(Audio)", "[Audio]", "(MV)", "[MV]",
            "| Official MV", "| Official Music Video"
        )
        for (tag in noiseTags) {
            val idx = result.indexOf(tag, ignoreCase = true)
            if (idx >= 0) {
                result = result.removeRange(idx, idx + tag.length)
            }
        }
        return result.trim()
    }

    private suspend fun matchTrackOnMirasonic(client: SubsonicClient, track: ExternalTrack): Song? {
        val titleClean = cleanTitle(track.title)
        val primaryArtist = track.artist.substringBefore(',').trim()
        val combinedQuery = if (primaryArtist.isNotBlank() && !titleClean.contains(primaryArtist, ignoreCase = true)) {
            "$titleClean $primaryArtist"
        } else {
            titleClean
        }

        val firstTry = client.searchOnline(combinedQuery, songCount = 5)
        pickBestMatch(firstTry, titleClean, primaryArtist)?.let { return it }

        if (combinedQuery != titleClean && titleClean.isNotBlank()) {
            val secondTry = client.searchOnline(titleClean, songCount = 5)
            pickBestMatch(secondTry, titleClean, primaryArtist)?.let { return it }
        }
        return null
    }

    private fun pickBestMatch(candidates: List<Song>, title: String, artist: String): Song? {
        if (candidates.isEmpty()) return null
        val tLow = title.lowercase()
        val aLow = artist.lowercase()
        return candidates.firstOrNull { s ->
            val st = s.title.lowercase()
            val sa = s.artist.lowercase()
            (st.contains(tLow) || tLow.contains(st)) && (aLow.isBlank() || sa.contains(aLow) || aLow.contains(sa))
        } ?: candidates.firstOrNull { s ->
            val st = s.title.lowercase()
            st.contains(tLow) || tLow.contains(st)
        } ?: candidates.first()
    }
}

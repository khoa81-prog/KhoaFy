package com.khoa.khoafy.data

data class ServerConfig(
    val url: String,
    val username: String,
    val password: String
) {
    val isValid: Boolean
        get() = url.isNotBlank() && username.isNotBlank() && password.isNotBlank()
}

data class AppSettings(
    val maxBitRateKbps: Int = 0, // 0 = Lossless / Original
    val keepScreenOn: Boolean = false,
    val autoPlaySimilar: Boolean = true,
    val language: String = "vi" // "vi" or "en"
)

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val coverArtId: String?,
    val durationSec: Int,
    val suffix: String = "",
    val bitRate: Int = 0,
    val samplingRate: Int = 0,
    val bitDepth: Int = 0,
    val contentType: String = "",
    val path: String = "",
    val albumId: String = "",
    val artistId: String = "",
    val year: Int = 0,
    val genre: String = ""
) {
    val normalizedFormat: String
        get() {
            val s = suffix.trim().uppercase()
            if (s.isNotBlank()) return s
            val ct = contentType.lowercase()
            return when {
                ct.contains("flac") -> "FLAC"
                ct.contains("wav") -> "WAV"
                ct.contains("opus") -> "OPUS"
                ct.contains("mp4") || ct.contains("aac") || ct.contains("m4a") -> "M4A"
                ct.contains("mpeg") || ct.contains("mp3") -> "MP3"
                ct.contains("ogg") -> "OGG"
                else -> ""
            }
        }

    val isLossless: Boolean
        get() {
            val fmt = normalizedFormat
            if (fmt in setOf("FLAC", "WAV", "ALAC", "AIFF", "APE", "DSF", "DFF", "WV")) return true
            val lowPath = path.lowercase()
            if (lowPath.endsWith(".flac") || lowPath.endsWith(".wav") || lowPath.endsWith(".alac") ||
                lowPath.endsWith(".aiff") || lowPath.endsWith(".ape") || lowPath.endsWith(".dsf") ||
                lowPath.endsWith(".dff") || lowPath.endsWith(".wv")) return true
            if (bitRate >= 500) return true
            return false
        }

    val isOnlineSource: Boolean
        get() {
            val lowId = id.lowercase()
            return lowId.startsWith("yt_") || lowId.startsWith("ytm_") ||
                lowId.startsWith("youtube") || lowId.startsWith("sc_") ||
                lowId.startsWith("ext_")
        }

    fun qualityBadgeLabel(maxBitRateSetting: Int = 0): String {
        if (maxBitRateSetting > 0 && (bitRate == 0 || bitRate > maxBitRateSetting)) {
            return "TRANSCODE • ${maxBitRateSetting} kbps"
        }
        val parts = mutableListOf<String>()
        val fmt = normalizedFormat
        if (fmt.isNotBlank()) parts.add(fmt)
        if (bitDepth > 0 && samplingRate > 0) {
            val khz = if (samplingRate % 1000 == 0) {
                "${samplingRate / 1000}"
            } else {
                String.format("%.1f", samplingRate / 1000.0)
            }
            parts.add("${bitDepth}-bit / ${khz} kHz")
        } else if (samplingRate > 0) {
            val khz = if (samplingRate % 1000 == 0) {
                "${samplingRate / 1000}"
            } else {
                String.format("%.1f", samplingRate / 1000.0)
            }
            parts.add("${khz} kHz")
        }
        if (bitRate > 0) {
            parts.add("${bitRate} kbps")
        }
        return if (parts.isEmpty()) "MIRASONIC STREAM" else parts.joinToString(" • ")
    }
}

data class PlaylistItem(
    val id: String,
    val name: String,
    val songCount: Int,
    val coverArtId: String?
)

data class AlbumItem(
    val id: String,
    val name: String,
    val artist: String,
    val coverArtId: String?,
    val songCount: Int
)

data class ArtistItem(
    val id: String,
    val name: String,
    val albumCount: Int,
    val coverArtId: String?
)

data class StarredData(
    val songs: List<Song> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val artists: List<ArtistItem> = emptyList()
)

data class LyricLine(
    val timeMs: Long?, // null for plain unsynced lyrics
    val text: String
)

package com.khoa.khoafy.data

data class ServerConfig(
    val url: String,
    val username: String,
    val password: String
) {
    val isValid: Boolean
        get() = url.isNotBlank() && username.isNotBlank() && password.isNotBlank()
}

object HomeSectionIds {
    const val QUICK_GRID = "quick_grid"
    const val RECENTLY_PLAYED = "recently_played"
    const val DAILY_MIX = "daily_mix"
    const val RECENT_ALBUMS = "recent_albums"
    const val MOST_PLAYED = "most_played"
    const val SELF_HOSTED = "self_hosted"
    const val ARTISTS = "artists"
    const val FAVORITE_SONGS = "favorite_songs"
    const val YOUR_PLAYLISTS = "your_playlists"
    const val NEWEST_ALBUMS = "newest_albums"
    const val QUICK_PICKS = "quick_picks"

    val DEFAULT_ORDER = listOf(
        QUICK_GRID,
        DAILY_MIX,
        RECENTLY_PLAYED,
        RECENT_ALBUMS,
        MOST_PLAYED,
        SELF_HOSTED,
        ARTISTS,
        FAVORITE_SONGS,
        YOUR_PLAYLISTS,
        NEWEST_ALBUMS,
        QUICK_PICKS
    )
}

data class AppSettings(
    val maxBitRateKbps: Int = 0, // Legacy fallback (0 = Lossless / Original)
    val wifiBitRateKbps: Int = 0, // 0 = Lossless / Original (default on Wi-Fi), -1 = Automatic
    val mobileBitRateKbps: Int = -1, // -1 = Automatic (default on Mobile), 0 = Lossless, 128..320
    val keepScreenOn: Boolean = false,
    val autoPlaySimilar: Boolean = true,
    val language: String = "vi", // "vi" or "en"
    val homeSectionOrder: List<String> = HomeSectionIds.DEFAULT_ORDER,
    val hiddenHomeSections: Set<String> = emptySet(),
    val hiddenPlaylistIds: Set<String> = emptySet(),
    val volumeNormalization: Boolean = false,
    val eqEnabled: Boolean = false,
    val eqPreset: String = "flat",
    val eqBandsDb: List<Int> = listOf(0, 0, 0, 0, 0),
    val themeId: String = "cover_art",
    val liquidGlass: Boolean = false,
    val uiStyle: String = "material_you", // "classic", "liquid_glass", "material_you"
    val waveformSeekBar: Boolean = true,
    val crossfadeSeconds: Int = 0, // 0 = Off (Gapless only), 2, 4, 6, 8
    val syncPlayQueue: Boolean = false, // Default OFF so banner doesn't nag
    val audioCacheMaxMb: Int = 1536, // Local audio disk cache limit: 256, 512, 1024, 1536 (default 1.5 GB), 2048, or 3072 MB (3 GB)
    val aurralUrl: String = "", // Admin-only embedded Aurral server URL (blank by default)
    val enableLrcLib: Boolean = true // Fetch synced lyrics from LRCLIB when server has none or unsynced
)

data class RemotePlayQueue(
    val currentId: String,
    val positionMs: Long,
    val songs: List<Song>,
    val changedBy: String = ""
)

data class HomeCacheSnapshot(
    val randomSongs: List<Song> = emptyList(),
    val selfHostedLosslessSongs: List<Song> = emptyList(),
    val newestAlbums: List<AlbumItem> = emptyList(),
    val recentAlbums: List<AlbumItem> = emptyList(),
    val mostPlayedAlbums: List<AlbumItem> = emptyList(),
    val playlists: List<PlaylistItem> = emptyList(),
    val starredData: StarredData = StarredData(),
    val allArtists: List<ArtistItem> = emptyList()
)

enum class MusicSource {
    HDD,
    YOUTUBE_MUSIC,
    YOUTUBE
}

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
            val lowId = id.trim().lowercase()
            val lowCov = coverArtId?.trim()?.lowercase().orEmpty()
            if (lowId.startsWith("hdd") || lowCov.startsWith("hdd")) return false
            val lowGenre = genre.trim().lowercase()
            val isYtVidId = lowId.length == 11 && lowId.all { it.isLetterOrDigit() || it == '_' || it == '-' }
            return lowId.startsWith("yt") || lowCov.startsWith("yt") ||
                lowId.startsWith("youtube") || lowId.startsWith("sc_") ||
                lowId.startsWith("ext_") || lowGenre.contains("youtube") || isYtVidId
        }

    val musicSource: MusicSource
        get() {
            val lowId = id.trim().lowercase()
            val lowCov = coverArtId?.trim()?.lowercase().orEmpty()
            if (lowId.startsWith("hdd") || lowCov.startsWith("hdd") || !isOnlineSource) {
                return MusicSource.HDD
            }
            val lowGenre = genre.trim().lowercase()
            val lowPath = path.trim().lowercase()
            if (lowGenre.contains("youtube music") || lowPath.contains("youtube music") || lowId.startsWith("ytm_")) {
                return MusicSource.YOUTUBE_MUSIC
            }
            val isYt = lowGenre == "youtube" ||
                lowId.startsWith("yt_") ||
                (lowPath.contains("youtube/") && !lowPath.contains("youtube music"))
            return if (isYt) MusicSource.YOUTUBE else MusicSource.YOUTUBE_MUSIC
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

data class HddLibraryData(
    val albums: List<AlbumItem> = emptyList(),
    val artists: List<ArtistItem> = emptyList(),
    val songs: List<Song> = emptyList()
)

package com.khoa.khoafy.data

data class ServerConfig(
    val url: String,
    val username: String,
    val password: String
) {
    val isValid: Boolean
        get() = url.isNotBlank() && username.isNotBlank() && password.isNotBlank()
}

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val coverArtId: String?,
    val durationSec: Int
)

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

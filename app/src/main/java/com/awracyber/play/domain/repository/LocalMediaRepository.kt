package com.awracyber.play.domain.repository

import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.Playlist
import kotlinx.coroutines.flow.Flow

interface LocalMediaRepository {
    suspend fun scanAudio(): List<MediaItem>
    suspend fun scanVideos(): List<MediaItem>
    fun observeFavorites(): Flow<List<MediaItem>>
    fun observeFavoriteIds(): Flow<Set<String>>
    suspend fun toggleFavorite(item: MediaItem)
    fun observeRecentlyPlayed(): Flow<List<MediaItem>>
    suspend fun recordPlayed(item: MediaItem)
    fun observePlaylists(): Flow<List<Playlist>>
    fun observePlaylistItems(playlistId: Long): Flow<List<MediaItem>>
    suspend fun createPlaylist(name: String): Long
    suspend fun renamePlaylist(playlistId: Long, newName: String)
    suspend fun deletePlaylist(playlistId: Long)
    suspend fun addToPlaylist(playlistId: Long, item: MediaItem)
    suspend fun removeFromPlaylist(playlistId: Long, mediaId: String)
}

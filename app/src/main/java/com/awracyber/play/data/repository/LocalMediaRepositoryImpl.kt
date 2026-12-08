package com.awracyber.play.data.repository

import com.awracyber.play.data.local.db.dao.FavoriteDao
import com.awracyber.play.data.local.db.dao.PlaylistDao
import com.awracyber.play.data.local.db.dao.RecentPlayDao
import com.awracyber.play.data.local.db.entity.PlaylistEntity
import com.awracyber.play.data.local.mediastore.LocalMediaScanner
import com.awracyber.play.data.mapper.toDomain
import com.awracyber.play.data.mapper.toFavoriteEntity
import com.awracyber.play.data.mapper.toPlaylistItemEntity
import com.awracyber.play.data.mapper.toRecentEntity
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.Playlist
import com.awracyber.play.domain.repository.LocalMediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalMediaRepositoryImpl @Inject constructor(
    private val scanner: LocalMediaScanner,
    private val favoriteDao: FavoriteDao,
    private val recentPlayDao: RecentPlayDao,
    private val playlistDao: PlaylistDao
) : LocalMediaRepository {

    override suspend fun scanAudio(): List<MediaItem> = scanner.scanAudio()

    override suspend fun scanVideos(): List<MediaItem> = scanner.scanVideos()

    override fun observeFavorites(): Flow<List<MediaItem>> =
        favoriteDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeFavoriteIds(): Flow<Set<String>> =
        favoriteDao.observeIds().map { it.toSet() }

    override suspend fun toggleFavorite(item: MediaItem) {
        if (favoriteDao.exists(item.id)) {
            favoriteDao.deleteById(item.id)
        } else {
            favoriteDao.insert(item.toFavoriteEntity(System.currentTimeMillis()))
        }
    }

    override fun observeRecentlyPlayed(): Flow<List<MediaItem>> =
        recentPlayDao.observeRecent().map { list -> list.map { it.toDomain() } }

    override suspend fun recordPlayed(item: MediaItem) {
        recentPlayDao.upsert(item.toRecentEntity(System.currentTimeMillis()))
    }

    override fun observePlaylists(): Flow<List<Playlist>> =
        playlistDao.observePlaylists().map { rows ->
            rows.map { Playlist(it.id, it.name, it.itemCount, it.createdAtMs) }
        }

    override fun observePlaylistItems(playlistId: Long): Flow<List<MediaItem>> =
        playlistDao.observeItems(playlistId).map { list -> list.map { it.toDomain() } }

    override suspend fun createPlaylist(name: String): Long =
        playlistDao.insertPlaylist(PlaylistEntity(name = name.trim(), createdAtMs = System.currentTimeMillis()))

    override suspend fun renamePlaylist(playlistId: Long, newName: String) {
        playlistDao.renamePlaylist(playlistId, newName.trim())
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    override suspend fun addToPlaylist(playlistId: Long, item: MediaItem) {
        playlistDao.insertItem(item.toPlaylistItemEntity(playlistId, System.currentTimeMillis()))
    }

    override suspend fun removeFromPlaylist(playlistId: Long, mediaId: String) {
        playlistDao.removeItem(playlistId, mediaId)
    }
}

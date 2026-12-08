package com.awracyber.play.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.awracyber.play.data.local.db.entity.FavoriteEntity
import com.awracyber.play.data.local.db.entity.PlaylistEntity
import com.awracyber.play.data.local.db.entity.PlaylistItemEntity
import com.awracyber.play.data.local.db.entity.RecentPlayEntity
import com.awracyber.play.data.local.db.entity.TrackTagOverrideEntity
import com.awracyber.play.data.local.db.entity.YouTubeCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface YouTubeCacheDao {
    @Query("SELECT * FROM youtube_cache WHERE cacheKey = :cacheKey")
    suspend fun getByKey(cacheKey: String): List<YouTubeCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<YouTubeCacheEntity>)

    @Query("DELETE FROM youtube_cache WHERE cacheKey = :cacheKey")
    suspend fun deleteByKey(cacheKey: String)

    @Query("DELETE FROM youtube_cache")
    suspend fun clearAll()
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAtMs DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT mediaId FROM favorites")
    fun observeIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaId = :mediaId)")
    suspend fun exists(mediaId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaId = :mediaId")
    suspend fun deleteById(mediaId: String)
}

@Dao
interface RecentPlayDao {
    @Query("SELECT * FROM recent_plays ORDER BY playedAtMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<RecentPlayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentPlayEntity)
}

data class PlaylistWithCountRow(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val itemCount: Int
)

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, p.createdAtMs, COUNT(pi.mediaId) AS itemCount
        FROM playlists p
        LEFT JOIN playlist_items pi ON p.id = pi.playlistId
        GROUP BY p.id
        ORDER BY p.createdAtMs DESC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistWithCountRow>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY addedAtMs DESC")
    fun observeItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Insert
    suspend fun insertPlaylist(entity: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: PlaylistItemEntity)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaId = :mediaId")
    suspend fun removeItem(playlistId: Long, mediaId: String)
}

@Dao
interface TrackTagDao {
    @Query("SELECT * FROM track_tag_overrides")
    fun observeAll(): Flow<List<TrackTagOverrideEntity>>

    @Query("SELECT * FROM track_tag_overrides WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getById(mediaId: String): TrackTagOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TrackTagOverrideEntity)
}

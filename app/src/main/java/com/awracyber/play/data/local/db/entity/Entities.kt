package com.awracyber.play.data.local.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "youtube_cache",
    primaryKeys = ["cacheKey", "videoId"]
)
data class YouTubeCacheEntity(
    val cacheKey: String,
    val videoId: String,
    val title: String,
    val channelName: String,
    val durationText: String,
    val durationMs: Long,
    val thumbnailUrl: String,
    val viewCountText: String,
    val watchUrl: String,
    val category: String,
    val cachedAtMs: Long
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val mediaId: String,
    val title: String,
    val artistOrChannel: String,
    val durationMs: Long,
    val durationText: String,
    val thumbnailUrl: String?,
    val mediaUri: String,
    val isVideo: Boolean,
    val isRemote: Boolean,
    val videoId: String?,
    val addedAtMs: Long
)

@Entity(tableName = "recent_plays")
data class RecentPlayEntity(
    @PrimaryKey val mediaId: String,
    val title: String,
    val artistOrChannel: String,
    val durationMs: Long,
    val durationText: String,
    val thumbnailUrl: String?,
    val mediaUri: String,
    val isVideo: Boolean,
    val isRemote: Boolean,
    val videoId: String?,
    val playedAtMs: Long
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "mediaId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId")]
)
data class PlaylistItemEntity(
    val playlistId: Long,
    val mediaId: String,
    val title: String,
    val artistOrChannel: String,
    val durationMs: Long,
    val durationText: String,
    val thumbnailUrl: String?,
    val mediaUri: String,
    val isVideo: Boolean,
    val isRemote: Boolean,
    val videoId: String?,
    val addedAtMs: Long
)

@Entity(tableName = "track_tag_overrides")
data class TrackTagOverrideEntity(
    @PrimaryKey val mediaId: String,
    val title: String,
    val artistOrChannel: String,
    val thumbnailUrl: String? = null,
    val updatedAtMs: Long
)

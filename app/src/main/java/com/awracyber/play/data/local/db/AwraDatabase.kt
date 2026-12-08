package com.awracyber.play.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.awracyber.play.data.local.db.dao.FavoriteDao
import com.awracyber.play.data.local.db.dao.PlaylistDao
import com.awracyber.play.data.local.db.dao.RecentPlayDao
import com.awracyber.play.data.local.db.dao.TrackTagDao
import com.awracyber.play.data.local.db.dao.YouTubeCacheDao
import com.awracyber.play.data.local.db.entity.FavoriteEntity
import com.awracyber.play.data.local.db.entity.PlaylistEntity
import com.awracyber.play.data.local.db.entity.PlaylistItemEntity
import com.awracyber.play.data.local.db.entity.RecentPlayEntity
import com.awracyber.play.data.local.db.entity.TrackTagOverrideEntity
import com.awracyber.play.data.local.db.entity.YouTubeCacheEntity

@Database(
    entities = [
        YouTubeCacheEntity::class,
        FavoriteEntity::class,
        RecentPlayEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        TrackTagOverrideEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AwraDatabase : RoomDatabase() {
    abstract fun youTubeCacheDao(): YouTubeCacheDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun recentPlayDao(): RecentPlayDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun trackTagDao(): TrackTagDao
}

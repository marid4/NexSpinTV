package com.awracyber.play.di

import android.content.Context
import androidx.room.Room
import com.awracyber.play.data.local.db.AwraDatabase
import com.awracyber.play.data.local.db.dao.FavoriteDao
import com.awracyber.play.data.local.db.dao.PlaylistDao
import com.awracyber.play.data.local.db.dao.RecentPlayDao
import com.awracyber.play.data.local.db.dao.TrackTagDao
import com.awracyber.play.data.local.db.dao.YouTubeCacheDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAwraDatabase(@ApplicationContext context: Context): AwraDatabase =
        Room.databaseBuilder(
            context,
            AwraDatabase::class.java,
            "awra_cyber_play.db"
        ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideYouTubeCacheDao(db: AwraDatabase): YouTubeCacheDao = db.youTubeCacheDao()

    @Provides
    fun provideFavoriteDao(db: AwraDatabase): FavoriteDao = db.favoriteDao()

    @Provides
    fun provideRecentPlayDao(db: AwraDatabase): RecentPlayDao = db.recentPlayDao()

    @Provides
    fun providePlaylistDao(db: AwraDatabase): PlaylistDao = db.playlistDao()

    @Provides
    fun provideTrackTagDao(db: AwraDatabase): TrackTagDao = db.trackTagDao()
}

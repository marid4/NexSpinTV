package com.awracyber.play.di

import com.awracyber.play.data.repository.LocalMediaRepositoryImpl
import com.awracyber.play.data.repository.SettingsRepositoryImpl
import com.awracyber.play.data.repository.YouTubeRepositoryImpl
import com.awracyber.play.domain.repository.LocalMediaRepository
import com.awracyber.play.domain.repository.SettingsRepository
import com.awracyber.play.domain.repository.YouTubeRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindYouTubeRepository(impl: YouTubeRepositoryImpl): YouTubeRepository

    @Binds
    @Singleton
    abstract fun bindLocalMediaRepository(impl: LocalMediaRepositoryImpl): LocalMediaRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}

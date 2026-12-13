package com.awracyber.play.data.repository

import com.awracyber.play.data.local.datastore.UserPreferencesDataStore
import com.awracyber.play.domain.repository.SettingsRepository
import com.awracyber.play.domain.repository.UserSettings
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: UserPreferencesDataStore
) : SettingsRepository {
    override val settings: Flow<UserSettings> = dataStore.settingsFlow
    override suspend fun setDefaultPlaybackSpeed(speed: Float) = dataStore.setDefaultSpeed(speed)
    override suspend fun setWifiOnlyScraper(enabled: Boolean) = dataStore.setWifiOnlyScraper(enabled)
    override suspend fun setCacheExpiryMinutes(minutes: Int) = dataStore.setCacheExpiryMinutes(minutes)
    override suspend fun setAutoPlayNext(enabled: Boolean) = dataStore.setAutoPlayNext(enabled)
    override suspend fun setAutoLyricsEnabled(enabled: Boolean) = dataStore.setAutoLyricsEnabled(enabled)
    override suspend fun addMusicFolderUri(uri: String) = dataStore.addMusicFolderUri(uri)
    override suspend fun removeMusicFolderUri(uri: String) = dataStore.removeMusicFolderUri(uri)
    override suspend fun clearMusicFolderUris() = dataStore.clearMusicFolderUris()
    override suspend fun setEqEnabled(enabled: Boolean) = dataStore.setEqEnabled(enabled)
    override suspend fun setEqPreset(presetName: String, bandLevelsDb: List<Int>) =
        dataStore.setEqPreset(presetName, bandLevelsDb)
    override suspend fun saveCustomEqPreset(name: String, bandLevelsDb: List<Int>) =
        dataStore.saveCustomEqPreset(name, bandLevelsDb)
    override suspend fun deleteCustomEqPreset(name: String) =
        dataStore.deleteCustomEqPreset(name)
    override suspend fun setYouTubeApiKey(apiKey: String) = dataStore.setYouTubeApiKey(apiKey)
    override suspend fun addSearchHistory(query: String) = dataStore.addSearchHistory(query)
    override suspend fun removeSearchHistory(query: String) = dataStore.removeSearchHistory(query)
    override suspend fun clearSearchHistory() = dataStore.clearSearchHistory()
    override suspend fun setYouTubeAuth(loggedIn: Boolean, cookie: String) =
        dataStore.setYouTubeAuth(loggedIn, cookie)
    override suspend fun setJooxAuth(loggedIn: Boolean, cookie: String) =
        dataStore.setJooxAuth(loggedIn, cookie)
    override suspend fun setSpotifyAuth(loggedIn: Boolean, cookie: String) =
        dataStore.setSpotifyAuth(loggedIn, cookie)
    override suspend fun setAppleMusicAuth(loggedIn: Boolean, cookie: String) =
        dataStore.setAppleMusicAuth(loggedIn, cookie)
    override suspend fun setAudioDspEffects(bassBoost: Int, virtualizer: Int, loudnessMb: Int, reverbPreset: Int) =
        dataStore.setAudioDspEffects(bassBoost, virtualizer, loudnessMb, reverbPreset)
    override suspend fun setAppThemeName(themeName: String) = dataStore.setAppThemeName(themeName)
    override suspend fun setYtdlpDownloadDir(path: String) =
        dataStore.setYtdlpDownloadDir(path)
}

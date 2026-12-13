package com.awracyber.play.domain.repository

import kotlinx.coroutines.flow.Flow

data class CustomEqPresetData(
    val name: String,
    val bandsDb: List<Int>
)

data class UserSettings(
    val defaultPlaybackSpeed: Float = 1.0f,
    val wifiOnlyScraper: Boolean = false,
    val cacheExpiryMinutes: Int = 30,
    val autoPlayNext: Boolean = true,
    val autoLyricsEnabled: Boolean = true,
    val selectedMusicFolderUris: Set<String> = emptySet(),
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Flat",
    val eqBandLevelsDb: List<Int> = List(10) { 0 },
    val savedCustomEqPresets: List<CustomEqPresetData> = emptyList(),
    val youtubeLoggedIn: Boolean = false,
    val youtubeCookie: String = "",
    val jooxLoggedIn: Boolean = false,
    val jooxCookie: String = "",
    val spotifyLoggedIn: Boolean = false,
    val spotifyCookie: String = "",
    val appleMusicLoggedIn: Boolean = false,
    val appleMusicCookie: String = "",
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val loudnessGainMb: Int = 0,
    val reverbPreset: Int = 0,
    val youtubeApiKey: String = "",
    val recentSearches: List<String> = emptyList(),
    val ytdlpDownloadDir: String = "",
    val ytdlpFolderPromptShown: Boolean = false,
    val appThemeName: String = "CYBER_NEON"
)

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun setDefaultPlaybackSpeed(speed: Float)
    suspend fun setWifiOnlyScraper(enabled: Boolean)
    suspend fun setCacheExpiryMinutes(minutes: Int)
    suspend fun setAutoPlayNext(enabled: Boolean)
    suspend fun setAutoLyricsEnabled(enabled: Boolean)
    suspend fun addMusicFolderUri(uri: String)
    suspend fun removeMusicFolderUri(uri: String)
    suspend fun clearMusicFolderUris()
    suspend fun setEqEnabled(enabled: Boolean)
    suspend fun setEqPreset(presetName: String, bandLevelsDb: List<Int>)
    suspend fun saveCustomEqPreset(name: String, bandLevelsDb: List<Int>)
    suspend fun deleteCustomEqPreset(name: String)
    suspend fun setYouTubeAuth(loggedIn: Boolean, cookie: String)
    suspend fun setYouTubeApiKey(apiKey: String)
    suspend fun addSearchHistory(query: String)
    suspend fun removeSearchHistory(query: String)
    suspend fun clearSearchHistory()
    suspend fun setJooxAuth(loggedIn: Boolean, cookie: String)
    suspend fun setSpotifyAuth(loggedIn: Boolean, cookie: String)
    suspend fun setAppleMusicAuth(loggedIn: Boolean, cookie: String)
    suspend fun setAudioDspEffects(bassBoost: Int, virtualizer: Int, loudnessMb: Int, reverbPreset: Int)
    suspend fun setYtdlpDownloadDir(path: String)
    suspend fun setAppThemeName(themeName: String)
}

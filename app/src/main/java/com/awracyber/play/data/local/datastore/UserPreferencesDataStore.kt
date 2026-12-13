package com.awracyber.play.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.awracyber.play.domain.repository.CustomEqPresetData
import com.awracyber.play.domain.repository.UserSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "awra_cyber_prefs")

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val DEFAULT_SPEED = floatPreferencesKey("default_playback_speed")
        val WIFI_ONLY_SCRAPER = booleanPreferencesKey("wifi_only_scraper")
        val CACHE_EXPIRY_MIN = intPreferencesKey("cache_expiry_minutes")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val AUTO_LYRICS = booleanPreferencesKey("auto_lyrics_enabled")
        val MUSIC_FOLDERS = stringSetPreferencesKey("selected_music_folder_uris")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset_name")
        val EQ_BANDS = stringPreferencesKey("eq_band_levels_db")
        val CUSTOM_EQ_PRESETS = stringPreferencesKey("saved_custom_eq_presets")
        val YT_LOGGED_IN = booleanPreferencesKey("youtube_logged_in")
        val YT_COOKIE = stringPreferencesKey("youtube_cookie")
        val JOOX_LOGGED_IN = booleanPreferencesKey("joox_logged_in")
        val JOOX_COOKIE = stringPreferencesKey("joox_cookie")
        val SPOTIFY_LOGGED_IN = booleanPreferencesKey("spotify_logged_in")
        val SPOTIFY_COOKIE = stringPreferencesKey("spotify_cookie")
        val APPLE_MUSIC_LOGGED_IN = booleanPreferencesKey("apple_music_logged_in")
        val APPLE_MUSIC_COOKIE = stringPreferencesKey("apple_music_cookie")
        val BASS_BOOST = intPreferencesKey("dsp_bass_boost")
        val VIRTUALIZER = intPreferencesKey("dsp_virtualizer")
        val LOUDNESS_MB = intPreferencesKey("dsp_loudness_mb")
        val REVERB_PRESET = intPreferencesKey("dsp_reverb_preset")
        val YT_API_KEY = stringPreferencesKey("youtube_api_key")
        val RECENT_SEARCHES = stringPreferencesKey("recent_search_queries")
        val YTDLP_DIR = stringPreferencesKey("ytdlp_download_dir")
        val YTDLP_PROMPT_SHOWN = booleanPreferencesKey("ytdlp_folder_prompt_shown")
        val APP_THEME = stringPreferencesKey("app_color_theme")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BANDS]
        val parsedBands = rawBands?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.size == 10 }
            ?: List(10) { 0 }

        val customPresets = parseCustomPresets(prefs[Keys.CUSTOM_EQ_PRESETS].orEmpty())

        UserSettings(
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            wifiOnlyScraper = prefs[Keys.WIFI_ONLY_SCRAPER] ?: false,
            cacheExpiryMinutes = prefs[Keys.CACHE_EXPIRY_MIN] ?: 30,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            autoLyricsEnabled = prefs[Keys.AUTO_LYRICS] ?: true,
            selectedMusicFolderUris = prefs[Keys.MUSIC_FOLDERS] ?: emptySet(),
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPresetName = prefs[Keys.EQ_PRESET] ?: "Flat",
            eqBandLevelsDb = parsedBands,
            savedCustomEqPresets = customPresets,
            youtubeLoggedIn = prefs[Keys.YT_LOGGED_IN] ?: false,
            youtubeCookie = prefs[Keys.YT_COOKIE] ?: "",
            jooxLoggedIn = prefs[Keys.JOOX_LOGGED_IN] ?: false,
            jooxCookie = prefs[Keys.JOOX_COOKIE] ?: "",
            spotifyLoggedIn = prefs[Keys.SPOTIFY_LOGGED_IN] ?: false,
            spotifyCookie = prefs[Keys.SPOTIFY_COOKIE] ?: "",
            appleMusicLoggedIn = prefs[Keys.APPLE_MUSIC_LOGGED_IN] ?: false,
            appleMusicCookie = prefs[Keys.APPLE_MUSIC_COOKIE] ?: "",
            bassBoostStrength = prefs[Keys.BASS_BOOST] ?: 0,
            virtualizerStrength = prefs[Keys.VIRTUALIZER] ?: 0,
            loudnessGainMb = prefs[Keys.LOUDNESS_MB] ?: 0,
            reverbPreset = prefs[Keys.REVERB_PRESET] ?: 0,
            youtubeApiKey = prefs[Keys.YT_API_KEY] ?: "",
            recentSearches = prefs[Keys.RECENT_SEARCHES]
                ?.split("||")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList(),
            ytdlpDownloadDir = prefs[Keys.YTDLP_DIR] ?: "",
            ytdlpFolderPromptShown = prefs[Keys.YTDLP_PROMPT_SHOWN] ?: false,
            appThemeName = prefs[Keys.APP_THEME] ?: "CYBER_NEON"
        )
    }

    private fun parseCustomPresets(raw: String): List<CustomEqPresetData> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { entry ->
            val idx = entry.indexOf(":")
            if (idx <= 0) return@mapNotNull null
            val name = entry.substring(0, idx).trim()
            val bands = entry.substring(idx + 1).split(",")
                .mapNotNull { it.trim().toIntOrNull() }
            if (name.isBlank() || bands.size != 10) return@mapNotNull null
            CustomEqPresetData(name, bands)
        }
    }

    private fun serializeCustomPresets(list: List<CustomEqPresetData>): String {
        return list.joinToString(";") { "${it.name}:${it.bandsDb.take(10).joinToString(",")}" }
    }

    suspend fun setDefaultSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.DEFAULT_SPEED] = speed }
    }

    suspend fun setWifiOnlyScraper(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_ONLY_SCRAPER] = enabled }
    }

    suspend fun setCacheExpiryMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.CACHE_EXPIRY_MIN] = minutes }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setAutoLyricsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_LYRICS] = enabled }
    }

    suspend fun addMusicFolderUri(uri: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.MUSIC_FOLDERS] ?: emptySet()
            prefs[Keys.MUSIC_FOLDERS] = current + uri
        }
    }

    suspend fun removeMusicFolderUri(uri: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.MUSIC_FOLDERS] ?: emptySet()
            prefs[Keys.MUSIC_FOLDERS] = current - uri
        }
    }

    suspend fun clearMusicFolderUris() {
        context.dataStore.edit { it[Keys.MUSIC_FOLDERS] = emptySet() }
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqPreset(presetName: String, bandLevelsDb: List<Int>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_PRESET] = presetName
            prefs[Keys.EQ_BANDS] = bandLevelsDb.take(10).joinToString(",")
        }
    }

    suspend fun saveCustomEqPreset(name: String, bandLevelsDb: List<Int>) {
        val cleanName = name.trim().replace(":", " ").replace(";", " ")
        if (cleanName.isBlank()) return
        val cleanBands = bandLevelsDb.take(10).let { if (it.size == 10) it else List(10) { 0 } }
        context.dataStore.edit { prefs ->
            val current = parseCustomPresets(prefs[Keys.CUSTOM_EQ_PRESETS].orEmpty())
                .filterNot { it.name.equals(cleanName, ignoreCase = true) }
            val updated = current + CustomEqPresetData(cleanName, cleanBands)
            prefs[Keys.CUSTOM_EQ_PRESETS] = serializeCustomPresets(updated)
            prefs[Keys.EQ_PRESET] = cleanName
            prefs[Keys.EQ_BANDS] = cleanBands.joinToString(",")
        }
    }

    suspend fun deleteCustomEqPreset(name: String) {
        context.dataStore.edit { prefs ->
            val updated = parseCustomPresets(prefs[Keys.CUSTOM_EQ_PRESETS].orEmpty())
                .filterNot { it.name.equals(name, ignoreCase = true) }
            prefs[Keys.CUSTOM_EQ_PRESETS] = serializeCustomPresets(updated)
        }
    }

    suspend fun setYouTubeAuth(loggedIn: Boolean, cookie: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.YT_LOGGED_IN] = loggedIn
            prefs[Keys.YT_COOKIE] = cookie
        }
    }

    suspend fun addSearchHistory(query: String) {
        val clean = query.trim().replace("||", " ")
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("||")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
            val updated = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }).take(15)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("||")
        }
    }

    suspend fun removeSearchHistory(query: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("||")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && !it.equals(query, ignoreCase = true) }
                ?: emptyList()
            prefs[Keys.RECENT_SEARCHES] = current.joinToString("||")
        }
    }

    suspend fun clearSearchHistory() {
        context.dataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

    suspend fun setYouTubeApiKey(apiKey: String) {
        context.dataStore.edit { it[Keys.YT_API_KEY] = apiKey.trim() }
    }

    suspend fun setJooxAuth(loggedIn: Boolean, cookie: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.JOOX_LOGGED_IN] = loggedIn
            prefs[Keys.JOOX_COOKIE] = cookie
        }
    }

    suspend fun setAudioDspEffects(bassBoost: Int, virtualizer: Int, loudnessMb: Int, reverbPreset: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BASS_BOOST] = bassBoost.coerceIn(0, 1000)
            prefs[Keys.VIRTUALIZER] = virtualizer.coerceIn(0, 1000)
            prefs[Keys.LOUDNESS_MB] = loudnessMb.coerceIn(0, 1000)
            prefs[Keys.REVERB_PRESET] = reverbPreset.coerceIn(0, 6)
        }
    }

    suspend fun setAppThemeName(themeName: String) {
        context.dataStore.edit { it[Keys.APP_THEME] = themeName }
    }

    suspend fun setYtdlpDownloadDir(path: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.YTDLP_DIR] = path.trim()
            prefs[Keys.YTDLP_PROMPT_SHOWN] = true
        }
    }

    suspend fun setSpotifyAuth(loggedIn: Boolean, cookie: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SPOTIFY_LOGGED_IN] = loggedIn
            prefs[Keys.SPOTIFY_COOKIE] = cookie
        }
    }

    suspend fun setAppleMusicAuth(loggedIn: Boolean, cookie: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APPLE_MUSIC_LOGGED_IN] = loggedIn
            prefs[Keys.APPLE_MUSIC_COOKIE] = cookie
        }
    }
}

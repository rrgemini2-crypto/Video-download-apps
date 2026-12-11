package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.DarkModeOption
import com.example.model.DefaultQualityOption
import com.example.model.DownloadLocationOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "clipvault_settings")

class SettingsDataStore(private val context: Context) {

  private object Keys {
    val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
    val DOWNLOAD_LOCATION = stringPreferencesKey("download_location")
    val MAX_CONCURRENT = intPreferencesKey("max_concurrent")
    val WIFI_ONLY = booleanPreferencesKey("wifi_only")
    val BACKGROUND_DOWNLOAD = booleanPreferencesKey("background_download")
    val DARK_MODE = stringPreferencesKey("dark_mode")
  }

  val settingsFlow: Flow<AppSettings> =
    context.settingsDataStore.data.map { prefs ->
      AppSettings(
        defaultQuality =
          prefs[Keys.DEFAULT_QUALITY]?.let { name ->
            DefaultQualityOption.entries.firstOrNull { it.name == name }
          } ?: DefaultQualityOption.Q720P,
        downloadLocation =
          prefs[Keys.DOWNLOAD_LOCATION]?.let { name ->
            DownloadLocationOption.entries.firstOrNull { it.name == name }
          } ?: DownloadLocationOption.MEDIA_STORE,
        maxSimultaneousDownloads = (prefs[Keys.MAX_CONCURRENT] ?: 2).coerceIn(1, 5),
        wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: false,
        backgroundDownloadsEnabled = prefs[Keys.BACKGROUND_DOWNLOAD] ?: true,
        darkMode =
          prefs[Keys.DARK_MODE]?.let { name ->
            DarkModeOption.entries.firstOrNull { it.name == name }
          } ?: DarkModeOption.LIGHT,
      )
    }

  suspend fun setDefaultQuality(option: DefaultQualityOption) {
    context.settingsDataStore.edit { it[Keys.DEFAULT_QUALITY] = option.name }
  }

  suspend fun setDownloadLocation(option: DownloadLocationOption) {
    context.settingsDataStore.edit { it[Keys.DOWNLOAD_LOCATION] = option.name }
  }

  suspend fun setMaxSimultaneousDownloads(count: Int) {
    context.settingsDataStore.edit { it[Keys.MAX_CONCURRENT] = count.coerceIn(1, 5) }
  }

  suspend fun setWifiOnlyDownloads(enabled: Boolean) {
    context.settingsDataStore.edit { it[Keys.WIFI_ONLY] = enabled }
  }

  suspend fun setBackgroundDownloadsEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { it[Keys.BACKGROUND_DOWNLOAD] = enabled }
  }

  suspend fun setDarkMode(option: DarkModeOption) {
    context.settingsDataStore.edit { it[Keys.DARK_MODE] = option.name }
  }
}

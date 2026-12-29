package com.linkload.downloader.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.linkload.downloader.domain.model.AppSettings
import com.linkload.downloader.domain.model.QualityPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.linkLoadDataStore: DataStore<Preferences> by preferencesDataStore(name = "linkload_settings")

class SettingsPreferences(private val context: Context) {

    private object Keys {
        val PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val DOWNLOAD_LOCATION = stringPreferencesKey("download_location")
        val SIMULTANEOUS_DOWNLOADS = intPreferencesKey("simultaneous_downloads")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val AUTO_FILE_NAMING = booleanPreferencesKey("auto_file_naming")
    }

    val settingsFlow: Flow<AppSettings> = context.linkLoadDataStore.data.map { prefs ->
        val qualityName = prefs[Keys.PREFERRED_QUALITY] ?: QualityPreference.BEST_AVAILABLE.name
        val quality = runCatching { QualityPreference.valueOf(qualityName) }
            .getOrDefault(QualityPreference.BEST_AVAILABLE)
        AppSettings(
            preferredQuality = quality,
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
            downloadLocation = prefs[Keys.DOWNLOAD_LOCATION] ?: "Downloads/LinkLoad",
            simultaneousDownloads = (prefs[Keys.SIMULTANEOUS_DOWNLOADS] ?: 2).coerceIn(1, 4),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            autoFileNaming = prefs[Keys.AUTO_FILE_NAMING] ?: true,
        )
    }

    suspend fun current(): AppSettings = settingsFlow.first()

    suspend fun setPreferredQuality(quality: QualityPreference) {
        context.linkLoadDataStore.edit { it[Keys.PREFERRED_QUALITY] = quality.name }
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        context.linkLoadDataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setDownloadLocation(location: String) {
        context.linkLoadDataStore.edit { it[Keys.DOWNLOAD_LOCATION] = location }
    }

    suspend fun setSimultaneousDownloads(count: Int) {
        context.linkLoadDataStore.edit { it[Keys.SIMULTANEOUS_DOWNLOADS] = count.coerceIn(1, 4) }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.linkLoadDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setAutoFileNaming(enabled: Boolean) {
        context.linkLoadDataStore.edit { it[Keys.AUTO_FILE_NAMING] = enabled }
    }
}

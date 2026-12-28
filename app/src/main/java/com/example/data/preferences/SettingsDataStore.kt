package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.spatial.model.GraphicsQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val arabicLabel: String) {
    SYSTEM("تلقائي حسب النظام"),
    LIGHT("الوضع النهاري"),
    DARK("الوضع الليلي")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val highQualityPhotos: Boolean = false,
    val showLogicalPathOnCards: Boolean = true,
    val lastBackupTimestamp: Long = 0L,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM
)

private val Context.atharDataStore: DataStore<Preferences> by preferencesDataStore(name = "athar_settings")

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HIGH_QUALITY_PHOTOS = booleanPreferencesKey("high_quality_photos")
        val SHOW_LOGICAL_PATH = booleanPreferencesKey("show_logical_path")
        val LAST_BACKUP_AT = stringPreferencesKey("last_backup_at")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
    }

    val settingsFlow: Flow<AppSettings> = context.atharDataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        val qualityStr = prefs[Keys.GRAPHICS_QUALITY] ?: GraphicsQuality.MEDIUM.name
        val quality = runCatching { GraphicsQuality.valueOf(qualityStr) }.getOrDefault(GraphicsQuality.MEDIUM)
        AppSettings(
            themeMode = themeMode,
            highQualityPhotos = prefs[Keys.HIGH_QUALITY_PHOTOS] ?: false,
            showLogicalPathOnCards = prefs[Keys.SHOW_LOGICAL_PATH] ?: true,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP_AT]?.toLongOrNull() ?: 0L,
            graphicsQuality = quality
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.atharDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setHighQualityPhotos(enabled: Boolean) {
        context.atharDataStore.edit { it[Keys.HIGH_QUALITY_PHOTOS] = enabled }
    }

    suspend fun setShowLogicalPath(show: Boolean) {
        context.atharDataStore.edit { it[Keys.SHOW_LOGICAL_PATH] = show }
    }

    suspend fun recordBackupTimestamp(timestamp: Long) {
        context.atharDataStore.edit { it[Keys.LAST_BACKUP_AT] = timestamp.toString() }
    }

    suspend fun setGraphicsQuality(quality: GraphicsQuality) {
        context.atharDataStore.edit { it[Keys.GRAPHICS_QUALITY] = quality.name }
    }
}

package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ExportFormat
import com.example.model.RecentExportItem
import com.example.ui.theme.StudioThemeMode
import com.example.util.StudioLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "celia_studio_prefs")

data class StudioSettings(
    val themeMode: StudioThemeMode = StudioThemeMode.DARK,
    val language: StudioLanguage = StudioLanguage.SYSTEM,
    val defaultExportFormat: ExportFormat = ExportFormat.JPEG,
    val defaultExportQuality: Int = 92,
    val showRuleOfThirdsGrid: Boolean = true,
    val recentExports: List<RecentExportItem> = emptyList()
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("app_language")
        val EXPORT_FORMAT = stringPreferencesKey("export_format")
        val EXPORT_QUALITY = intPreferencesKey("export_quality")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val RECENT_EXPORTS = stringPreferencesKey("recent_exports_v1")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            StudioThemeMode.entries.firstOrNull { it.name == name }
        } ?: StudioThemeMode.DARK

        val language = prefs[Keys.LANGUAGE]?.let { name ->
            StudioLanguage.entries.firstOrNull { it.name == name }
        } ?: StudioLanguage.SYSTEM

        val format = prefs[Keys.EXPORT_FORMAT]?.let { name ->
            ExportFormat.entries.firstOrNull { it.name == name }
        } ?: ExportFormat.JPEG

        val quality = (prefs[Keys.EXPORT_QUALITY] ?: 92).coerceIn(60, 100)
        val showGrid = prefs[Keys.SHOW_GRID] ?: true
        val recent = decodeRecentExports(prefs[Keys.RECENT_EXPORTS].orEmpty())
            .filter { File(it.previewPath).exists() }

        StudioSettings(
            themeMode = theme,
            language = language,
            defaultExportFormat = format,
            defaultExportQuality = quality,
            showRuleOfThirdsGrid = showGrid,
            recentExports = recent
        )
    }

    suspend fun setThemeMode(mode: StudioThemeMode) {
        context.studioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: StudioLanguage) {
        context.studioDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setDefaultExportFormat(format: ExportFormat) {
        context.studioDataStore.edit { it[Keys.EXPORT_FORMAT] = format.name }
    }

    suspend fun setDefaultExportQuality(quality: Int) {
        context.studioDataStore.edit { it[Keys.EXPORT_QUALITY] = quality.coerceIn(60, 100) }
    }

    suspend fun setShowGrid(show: Boolean) {
        context.studioDataStore.edit { it[Keys.SHOW_GRID] = show }
    }

    suspend fun addRecentExport(item: RecentExportItem) {
        context.studioDataStore.edit { prefs ->
            val current = decodeRecentExports(prefs[Keys.RECENT_EXPORTS].orEmpty())
                .filter { it.id != item.id && File(it.previewPath).exists() }
            val updated = (listOf(item) + current).take(12)
            prefs[Keys.RECENT_EXPORTS] = encodeRecentExports(updated)
        }
    }

    suspend fun removeRecentExport(id: String) {
        context.studioDataStore.edit { prefs ->
            val current = decodeRecentExports(prefs[Keys.RECENT_EXPORTS].orEmpty())
            val target = current.firstOrNull { it.id == id }
            target?.let { runCatching { File(it.previewPath).delete() } }
            val updated = current.filter { it.id != id }
            prefs[Keys.RECENT_EXPORTS] = encodeRecentExports(updated)
        }
    }

    suspend fun clearRecentExports() {
        context.studioDataStore.edit { prefs ->
            val current = decodeRecentExports(prefs[Keys.RECENT_EXPORTS].orEmpty())
            current.forEach { item ->
                runCatching { File(item.previewPath).delete() }
            }
            prefs.remove(Keys.RECENT_EXPORTS)
        }
    }

    private fun encodeRecentExports(items: List<RecentExportItem>): String {
        return items.joinToString(separator = "\n") { item ->
            listOf(
                item.id,
                item.previewPath.replace("|", "_"),
                item.shareUriString.replace("|", "_"),
                item.displayName.replace("|", " ").replace("\n", " "),
                item.width.toString(),
                item.height.toString(),
                item.timestampMs.toString()
            ).joinToString("|")
        }
    }

    private fun decodeRecentExports(raw: String): List<RecentExportItem> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .mapNotNull { line ->
                val parts = line.split("|")
                if (parts.size < 7) return@mapNotNull null
                val w = parts[4].toIntOrNull() ?: return@mapNotNull null
                val h = parts[5].toIntOrNull() ?: return@mapNotNull null
                val ts = parts[6].toLongOrNull() ?: return@mapNotNull null
                RecentExportItem(
                    id = parts[0],
                    previewPath = parts[1],
                    shareUriString = parts[2],
                    displayName = parts[3],
                    width = w,
                    height = h,
                    timestampMs = ts
                )
            }
            .toList()
    }
}

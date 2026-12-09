package com.example.qrscanner.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How a list of scans, documents or notes is laid out. */
enum class ViewMode { GRID, LARGE, LIST, SMALL, ICON, COMPACT }

data class AppSettings(
    val vibrate: Boolean = true,
    val beep: Boolean = false,
    val autoOpenLinks: Boolean = false,
    /** QR scan history. On by default so new users don't lose anything. */
    val saveHistory: Boolean = true,
    /** Keep scanned documents on the phone. When off, a scan is deleted once the user leaves it. */
    val saveDocs: Boolean = true,
    /** Keep snapped notes on the phone. When off, a note is deleted once the user leaves it. */
    val saveNotes: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Pure black backgrounds when dark — saves battery on AMOLED screens. */
    val amoled: Boolean = false,
    /** Material You colours from the wallpaper (Android 12+). */
    val dynamicColor: Boolean = true,
    /** Chosen layout for each screen's list. */
    val historyView: ViewMode = ViewMode.GRID,
    val docsView: ViewMode = ViewMode.GRID,
    val notesView: ViewMode = ViewMode.GRID,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val VIBRATE = booleanPreferencesKey("vibrate")
        val BEEP = booleanPreferencesKey("beep")
        val AUTO_OPEN = booleanPreferencesKey("auto_open_links")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val SAVE_DOCS = booleanPreferencesKey("save_docs")
        val SAVE_NOTES = booleanPreferencesKey("save_notes")
        val THEME = stringPreferencesKey("theme_mode")
        val AMOLED = booleanPreferencesKey("amoled")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val VIEW_HISTORY = stringPreferencesKey("view_history")
        val VIEW_DOCS = stringPreferencesKey("view_docs")
        val VIEW_NOTES = stringPreferencesKey("view_notes")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            vibrate = p[Keys.VIBRATE] ?: d.vibrate,
            beep = p[Keys.BEEP] ?: d.beep,
            autoOpenLinks = p[Keys.AUTO_OPEN] ?: d.autoOpenLinks,
            saveHistory = p[Keys.SAVE_HISTORY] ?: d.saveHistory,
            saveDocs = p[Keys.SAVE_DOCS] ?: d.saveDocs,
            saveNotes = p[Keys.SAVE_NOTES] ?: d.saveNotes,
            themeMode = p[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
            amoled = p[Keys.AMOLED] ?: d.amoled,
            dynamicColor = p[Keys.DYNAMIC] ?: d.dynamicColor,
            historyView = p[Keys.VIEW_HISTORY].toViewMode() ?: d.historyView,
            docsView = p[Keys.VIEW_DOCS].toViewMode() ?: d.docsView,
            notesView = p[Keys.VIEW_NOTES].toViewMode() ?: d.notesView,
        )
    }

    suspend fun setVibrate(on: Boolean) = set(Keys.VIBRATE, on)
    suspend fun setBeep(on: Boolean) = set(Keys.BEEP, on)
    suspend fun setAutoOpenLinks(on: Boolean) = set(Keys.AUTO_OPEN, on)
    suspend fun setSaveHistory(on: Boolean) = set(Keys.SAVE_HISTORY, on)
    suspend fun setSaveDocs(on: Boolean) = set(Keys.SAVE_DOCS, on)
    suspend fun setSaveNotes(on: Boolean) = set(Keys.SAVE_NOTES, on)
    suspend fun setAmoled(on: Boolean) = set(Keys.AMOLED, on)
    suspend fun setDynamicColor(on: Boolean) = set(Keys.DYNAMIC, on)

    suspend fun setHistoryView(mode: ViewMode) = setView(Keys.VIEW_HISTORY, mode)
    suspend fun setDocsView(mode: ViewMode) = setView(Keys.VIEW_DOCS, mode)
    suspend fun setNotesView(mode: ViewMode) = setView(Keys.VIEW_NOTES, mode)

    private suspend fun setView(key: Preferences.Key<String>, mode: ViewMode) {
        context.dataStore.edit { it[key] = mode.name }
    }

    private fun String?.toViewMode(): ViewMode? = this?.let { runCatching { ViewMode.valueOf(it) }.getOrNull() }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME] = mode.name }
    }

    private suspend fun set(key: Preferences.Key<Boolean>, value: Boolean) {
        context.dataStore.edit { it[key] = value }
    }
}

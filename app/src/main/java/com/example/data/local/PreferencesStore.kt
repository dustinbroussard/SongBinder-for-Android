package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppAccent
import com.example.data.model.AppThemeMode
import com.example.data.model.PerformanceFallbackSettings
import com.example.data.model.PerformanceGlobalSettings
import com.example.data.model.UserSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.songBinderDataStore: DataStore<Preferences> by preferencesDataStore(name = "songbinder_prefs")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val ACCENT = stringPreferencesKey("accent")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size")
        val EDITOR_ADVANCED_MODE = booleanPreferencesKey("editor_advanced_mode")
        val PERF_LINE_HEIGHT = floatPreferencesKey("perf_line_height")
        val PERF_SECTION_SPACING = floatPreferencesKey("perf_section_spacing")
        val PERF_IS_BOLD = booleanPreferencesKey("perf_is_bold")
        val PERF_TEXT_ALIGN = stringPreferencesKey("perf_text_align")
        val PERF_SHOW_NOTES = booleanPreferencesKey("perf_show_notes")
        val PERF_FALLBACK_FONT_SIZE = intPreferencesKey("perf_fb_font_size")
        val PERF_FALLBACK_LAYOUT = stringPreferencesKey("perf_fb_layout")
        val PERF_FALLBACK_SCROLL_SPEED = floatPreferencesKey("perf_fb_scroll_speed")
        val PERF_FALLBACK_SCROLL_DELAY = intPreferencesKey("perf_fb_scroll_delay")
        val PERF_FALLBACK_FONT_FAMILY = stringPreferencesKey("perf_fb_font_family")
        val USER_ID = stringPreferencesKey("session_user_id")
        val USER_EMAIL = stringPreferencesKey("session_user_email")
        val USER_TOKEN = stringPreferencesKey("session_user_token")
    }

    val themeMode: Flow<AppThemeMode> = context.songBinderDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME] ?: "dark"
        AppThemeMode.entries.firstOrNull { it.id == raw } ?: AppThemeMode.DARK
    }

    val accent: Flow<AppAccent> = context.songBinderDataStore.data.map { prefs ->
        val raw = prefs[Keys.ACCENT] ?: "green"
        AppAccent.entries.firstOrNull { it.id == raw } ?: AppAccent.GREEN
    }

    val editorFontSize: Flow<Int> = context.songBinderDataStore.data.map { prefs ->
        prefs[Keys.EDITOR_FONT_SIZE] ?: 24
    }

    val editorAdvancedMode: Flow<Boolean> = context.songBinderDataStore.data.map { prefs ->
        prefs[Keys.EDITOR_ADVANCED_MODE] ?: false
    }

    val performanceGlobal: Flow<PerformanceGlobalSettings> = context.songBinderDataStore.data.map { prefs ->
        PerformanceGlobalSettings(
            lineHeight = prefs[Keys.PERF_LINE_HEIGHT] ?: 1.5f,
            sectionSpacing = prefs[Keys.PERF_SECTION_SPACING] ?: 2.0f,
            isBold = prefs[Keys.PERF_IS_BOLD] ?: false,
            textAlign = prefs[Keys.PERF_TEXT_ALIGN] ?: "center",
            showPerformanceNotes = prefs[Keys.PERF_SHOW_NOTES] ?: false
        )
    }

    val performanceFallback: Flow<PerformanceFallbackSettings> = context.songBinderDataStore.data.map { prefs ->
        PerformanceFallbackSettings(
            fontSize = prefs[Keys.PERF_FALLBACK_FONT_SIZE] ?: 28,
            layoutMode = prefs[Keys.PERF_FALLBACK_LAYOUT] ?: "standard",
            scrollSpeed = prefs[Keys.PERF_FALLBACK_SCROLL_SPEED] ?: 1.0f,
            autoScrollDelay = prefs[Keys.PERF_FALLBACK_SCROLL_DELAY] ?: 3,
            fontFamily = prefs[Keys.PERF_FALLBACK_FONT_FAMILY] ?: "sans"
        )
    }

    val userSession: Flow<UserSession?> = context.songBinderDataStore.data.map { prefs ->
        val uid = prefs[Keys.USER_ID]
        val email = prefs[Keys.USER_EMAIL]
        if (!uid.isNullOrBlank() && !email.isNullOrBlank()) {
            UserSession(uid, email, prefs[Keys.USER_TOKEN])
        } else {
            null
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.songBinderDataStore.edit { it[Keys.THEME] = mode.id }
    }

    suspend fun setAccent(accent: AppAccent) {
        context.songBinderDataStore.edit { it[Keys.ACCENT] = accent.id }
    }

    suspend fun setEditorFontSize(size: Int) {
        context.songBinderDataStore.edit { it[Keys.EDITOR_FONT_SIZE] = size.coerceIn(10, 72) }
    }

    suspend fun setEditorAdvancedMode(enabled: Boolean) {
        context.songBinderDataStore.edit { it[Keys.EDITOR_ADVANCED_MODE] = enabled }
    }

    suspend fun updatePerformanceGlobal(transform: (PerformanceGlobalSettings) -> PerformanceGlobalSettings) {
        context.songBinderDataStore.edit { prefs ->
            val current = PerformanceGlobalSettings(
                lineHeight = prefs[Keys.PERF_LINE_HEIGHT] ?: 1.5f,
                sectionSpacing = prefs[Keys.PERF_SECTION_SPACING] ?: 2.0f,
                isBold = prefs[Keys.PERF_IS_BOLD] ?: false,
                textAlign = prefs[Keys.PERF_TEXT_ALIGN] ?: "center",
                showPerformanceNotes = prefs[Keys.PERF_SHOW_NOTES] ?: false
            )
            val next = transform(current)
            prefs[Keys.PERF_LINE_HEIGHT] = next.lineHeight
            prefs[Keys.PERF_SECTION_SPACING] = next.sectionSpacing
            prefs[Keys.PERF_IS_BOLD] = next.isBold
            prefs[Keys.PERF_TEXT_ALIGN] = next.textAlign
            prefs[Keys.PERF_SHOW_NOTES] = next.showPerformanceNotes
        }
    }

    suspend fun updatePerformanceFallback(transform: (PerformanceFallbackSettings) -> PerformanceFallbackSettings) {
        context.songBinderDataStore.edit { prefs ->
            val current = PerformanceFallbackSettings(
                fontSize = prefs[Keys.PERF_FALLBACK_FONT_SIZE] ?: 28,
                layoutMode = prefs[Keys.PERF_FALLBACK_LAYOUT] ?: "standard",
                scrollSpeed = prefs[Keys.PERF_FALLBACK_SCROLL_SPEED] ?: 1.0f,
                autoScrollDelay = prefs[Keys.PERF_FALLBACK_SCROLL_DELAY] ?: 3,
                fontFamily = prefs[Keys.PERF_FALLBACK_FONT_FAMILY] ?: "sans"
            )
            val next = transform(current)
            prefs[Keys.PERF_FALLBACK_FONT_SIZE] = next.fontSize
            prefs[Keys.PERF_FALLBACK_LAYOUT] = next.layoutMode
            prefs[Keys.PERF_FALLBACK_SCROLL_SPEED] = next.scrollSpeed
            prefs[Keys.PERF_FALLBACK_SCROLL_DELAY] = next.autoScrollDelay
            prefs[Keys.PERF_FALLBACK_FONT_FAMILY] = next.fontFamily
        }
    }

    fun observeSetlistProgress(key: String): Flow<Int> = context.songBinderDataStore.data.map { prefs ->
        prefs[intPreferencesKey("setlist_progress_$key")] ?: 0
    }

    suspend fun saveSetlistProgress(key: String, index: Int) {
        context.songBinderDataStore.edit { prefs ->
            prefs[intPreferencesKey("setlist_progress_$key")] = index.coerceAtLeast(0)
        }
    }

    suspend fun clearSession() {
        context.songBinderDataStore.edit { prefs ->
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_EMAIL)
            prefs.remove(Keys.USER_TOKEN)
        }
    }
}

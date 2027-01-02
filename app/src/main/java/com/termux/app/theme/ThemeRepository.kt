package com.termux.app.theme

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "termux_theme")

private val COLOR_SCHEME_KEY = stringPreferencesKey("color_scheme")
private val DARK_MODE_KEY = booleanPreferencesKey("dark_mode")
private val TEXTURE_KEY = stringPreferencesKey("texture")
private val CORNER_RADIUS_KEY = intPreferencesKey("corner_radius")
private val BORDER_WIDTH_KEY = floatPreferencesKey("border_width")
private val MOTION_STYLE_KEY = stringPreferencesKey("motion_style")

class ThemeRepository(private val context: Context) {

    val prefsFlow: Flow<ThemePrefs> = context.dataStore.data.map { prefs ->
        ThemePrefs(
            colorSchemeName = prefs[COLOR_SCHEME_KEY] ?: "深海蓝",
            darkMode = prefs[DARK_MODE_KEY] ?: false,
            textureName = prefs[TEXTURE_KEY] ?: "无",
            cornerRadius = prefs[CORNER_RADIUS_KEY] ?: 16,
            borderWidth = prefs[BORDER_WIDTH_KEY] ?: 0f,
            motionStyle = prefs[MOTION_STYLE_KEY] ?: "弹入"
        )
    }

    suspend fun updateAll(prefs: ThemePrefs) {
        context.dataStore.edit { p ->
            p[COLOR_SCHEME_KEY] = prefs.colorSchemeName
            p[DARK_MODE_KEY] = prefs.darkMode
            p[TEXTURE_KEY] = prefs.textureName
            p[CORNER_RADIUS_KEY] = prefs.cornerRadius
            p[BORDER_WIDTH_KEY] = prefs.borderWidth
            p[MOTION_STYLE_KEY] = prefs.motionStyle
        }
    }
}

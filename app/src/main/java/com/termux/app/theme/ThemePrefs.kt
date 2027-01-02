package com.termux.app.theme

import androidx.compose.runtime.Immutable

@Immutable
data class ThemePrefs(
    val colorSchemeName: String = "深海蓝",
    val darkMode: Boolean = false,
    val textureName: String = "无",
    val cornerRadius: Int = 16,
    val borderWidth: Float = 0f,
    val motionStyle: String = "弹入"
) {
    fun getColorScheme(): AppColorScheme {
        return if (darkMode) {
            darkSchemes[colorSchemeName] ?: presetSchemes[colorSchemeName] ?: error("Unknown scheme")
        } else {
            presetSchemes[colorSchemeName] ?: error("Unknown scheme")
        }
    }

    fun getTexture(): TextureStyle = when (textureName) {
        "噪点" -> TextureStyle.Noise
        "网格" -> TextureStyle.Grid
        "波浪" -> TextureStyle.Wave
        else -> TextureStyle.None
    }
}

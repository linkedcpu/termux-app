package com.termux.app.theme

import androidx.compose.ui.graphics.Color

// 预设配色方案
data class AppColorScheme(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
)

// 深海蓝（默认）
val DeepSeaBlue = AppColorScheme(
    primary = Color(0xFF1A237E),
    onPrimary = Color(0xFFE8EAF6),
    primaryContainer = Color(0xFF3949AB),
    onPrimaryContainer = Color(0xFFC5CAE9),
    secondary = Color(0xFFFF7043),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFAB91),
    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
)

// 暗色版
val DeepSeaBlueDark = AppColorScheme(
    primary = Color(0xFFC5CAE9),
    onPrimary = Color(0xFF1A237E),
    primaryContainer = Color(0xFF3949AB),
    onPrimaryContainer = Color(0xFFE8EAF6),
    secondary = Color(0xFFFFAB91),
    onSecondary = Color(0xFF3E2723),
    secondaryContainer = Color(0xFFFF7043),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE8EAF6),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFE8EAF6),
)

// 珊瑚橙
val CoralOrange = AppColorScheme(
    primary = Color(0xFFFF7043),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFAB91),
    onPrimaryContainer = Color(0xFF3E2723),
    secondary = Color(0xFF1A237E),
    onSecondary = Color(0xFFE8EAF6),
    secondaryContainer = Color(0xFF3949AB),
    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
)

// 青蓝
val CyanBlue = AppColorScheme(
    primary = Color(0xFF00BCD4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB2EBF2),
    onPrimaryContainer = Color(0xFF006064),
    secondary = Color(0xFFFF7043),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFAB91),
    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
)

// 深紫
val DeepPurple = AppColorScheme(
    primary = Color(0xFF7B1FA2),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBA68C8),
    onPrimaryContainer = Color(0xFF4A148C),
    secondary = Color(0xFF388E3C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF81C784),
    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
)

// 翠绿
val EmeraldGreen = AppColorScheme(
    primary = Color(0xFF388E3C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF81C784),
    onPrimaryContainer = Color(0xFF1B5E20),
    secondary = Color(0xFFFBC02D),
    onSecondary = Color(0xFF3E2723),
    secondaryContainer = Color(0xFFFDD835),
    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
)

// 金黄
val GoldenYellow = AppColorScheme(
    primary = Color(0xFFFBC02D),
    onPrimary = Color(0xFF3E2723),
    primaryContainer = Color(0xFFFDD835),
    onPrimaryContainer = Color(0xFF5D4037),
    secondary = Color(0xFF7B1FA2),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFBA68C8),
    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
)

// 暗色预设映射
val darkSchemes = mapOf(
    "深海蓝" to DeepSeaBlueDark,
    "珊瑚橙" to CoralOrange.copy(
        primary = Color(0xFFFFAB91), onPrimary = Color(0xFF3E2723),
        background = Color(0xFF121212), surface = Color(0xFF1E1E1E),
        onBackground = Color(0xFFE8EAF6), onSurface = Color(0xFFE8EAF6)
    ),
    "青蓝" to CyanBlue.copy(
        primary = Color(0xFFB2EBF2), onPrimary = Color(0xFF006064),
        background = Color(0xFF121212), surface = Color(0xFF1E1E1E),
        onBackground = Color(0xFFE8EAF6), onSurface = Color(0xFFE8EAF6)
    ),
    "深紫" to DeepPurple.copy(
        primary = Color(0xFFBA68C8), onPrimary = Color(0xFF4A148C),
        background = Color(0xFF121212), surface = Color(0xFF1E1E1E),
        onBackground = Color(0xFFE8EAF6), onSurface = Color(0xFFE8EAF6)
    ),
    "翠绿" to EmeraldGreen.copy(
        primary = Color(0xFF81C784), onPrimary = Color(0xFF1B5E20),
        background = Color(0xFF121212), surface = Color(0xFF1E1E1E),
        onBackground = Color(0xFFE8EAF6), onSurface = Color(0xFFE8EAF6)
    ),
    "金黄" to GoldenYellow.copy(
        primary = Color(0xFFFDD835), onPrimary = Color(0xFF5D4037),
        background = Color(0xFF121212), surface = Color(0xFF1E1E1E),
        onBackground = Color(0xFFE8EAF6), onSurface = Color(0xFFE8EAF6)
    ),
)

val presetSchemes = mapOf(
    "深海蓝" to DeepSeaBlue,
    "珊瑚橙" to CoralOrange,
    "青蓝" to CyanBlue,
    "深紫" to DeepPurple,
    "翠绿" to EmeraldGreen,
    "金黄" to GoldenYellow,
)

val Accent = Color(0xFF00BCD4)

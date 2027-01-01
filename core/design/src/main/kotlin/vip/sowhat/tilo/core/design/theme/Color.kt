package vip.sowhat.tilo.core.design.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Tilo「Paper & Ink」主题色板（Light）。
 * 与 Penpot 设计稿 · Color Tokens（Light）及 Penpot Tokens「Light」集一一对应。
 */
val TiloLightColorScheme = lightColorScheme(
    primary = Color(0xFF146B57),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA4F2D8),
    onPrimaryContainer = Color(0xFF00201A),
    inversePrimary = Color(0xFF88D5BE),

    secondary = Color(0xFF4B635A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE8DD),
    onSecondaryContainer = Color(0xFF072019),

    tertiary = Color(0xFF7A5B00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDF92),
    onTertiaryContainer = Color(0xFF271B00),

    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    background = Color(0xFFFAF8F2),
    onBackground = Color(0xFF1A1C19),
    surface = Color(0xFFFAF8F2),
    onSurface = Color(0xFF1A1C19),
    surfaceVariant = Color(0xFFDEDDD3),
    onSurfaceVariant = Color(0xFF45483F),
    surfaceTint = Color(0xFF146B57),

    inverseSurface = Color(0xFF2F312D),
    inverseOnSurface = Color(0xFFF1F0EA),

    outline = Color(0xFF75786D),
    outlineVariant = Color(0xFFC6C6BA),
    scrim = Color(0xFF000000),

    surfaceBright = Color(0xFFFAF8F2),
    surfaceDim = Color(0xFFDAD9D2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F2EC),
    surfaceContainer = Color(0xFFEEECE6),
    surfaceContainerHigh = Color(0xFFE9E7E0),
    surfaceContainerHighest = Color(0xFFE3E1DA),
)

/** Tilo「Paper & Ink」主题色板（Dark）。对应 Penpot · Color Tokens（Dark）。 */
val TiloDarkColorScheme = darkColorScheme(
    primary = Color(0xFF88D5BE),
    onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF005141),
    onPrimaryContainer = Color(0xFFA4F2D8),
    inversePrimary = Color(0xFF146B57),

    secondary = Color(0xFFB1CCC1),
    onSecondary = Color(0xFF1D352C),
    secondaryContainer = Color(0xFF344C42),
    onSecondaryContainer = Color(0xFFCDE8DD),

    tertiary = Color(0xFFEBC26A),
    onTertiary = Color(0xFF412D00),
    tertiaryContainer = Color(0xFF5D4100),
    onTertiaryContainer = Color(0xFFFFDF92),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    background = Color(0xFF111411),
    onBackground = Color(0xFFE2E3DC),
    surface = Color(0xFF111411),
    onSurface = Color(0xFFE2E3DC),
    surfaceVariant = Color(0xFF45483F),
    onSurfaceVariant = Color(0xFFC6C6BA),
    surfaceTint = Color(0xFF88D5BE),

    inverseSurface = Color(0xFFE2E3DC),
    inverseOnSurface = Color(0xFF2F312D),

    outline = Color(0xFF90938A),
    outlineVariant = Color(0xFF45483F),
    scrim = Color(0xFF000000),

    surfaceBright = Color(0xFF323532),
    surfaceDim = Color(0xFF111411),
    surfaceContainerLowest = Color(0xFF0C0E0D),
    surfaceContainerLow = Color(0xFF191C19),
    surfaceContainer = Color(0xFF1D201E),
    surfaceContainerHigh = Color(0xFF272A27),
    surfaceContainerHighest = Color(0xFF323532),
)

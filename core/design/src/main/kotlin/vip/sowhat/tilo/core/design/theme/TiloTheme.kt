package vip.sowhat.tilo.core.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Tilo 主题入口：Material 3 色板 / 字阶 / 形状，跟随系统深浅色切换。
 */
@Composable
fun TiloTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) TiloDarkColorScheme else TiloLightColorScheme,
        typography = TiloTypography,
        shapes = TiloShapes,
        content = content,
    )
}

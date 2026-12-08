package com.example.aimposter.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = LightBlueDark,
    onPrimary = TextDark,
    primaryContainer = LightBluePrimary,
    onPrimaryContainer = TextDark,
    background = PaperWhite,
    onBackground = TextDark,
    surface = PaperWhite,
    onSurface = TextDark,
    surfaceVariant = LightBluePrimary.copy(alpha = 0.2f),
    onSurfaceVariant = TextDark
)

@Composable
fun AImposterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = LightColors // Принудительно светлая тема для "бумажного" эффекта
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = true
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
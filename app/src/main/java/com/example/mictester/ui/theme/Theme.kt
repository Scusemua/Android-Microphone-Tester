package com.example.mictester.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = Teal,
    onPrimary = Color.Black,
    primaryContainer = TealDark,
    onPrimaryContainer = Color.White,
    secondary = Coral,
    onSecondary = Color.White,
    error = Coral,
    onError = Color.White,
    errorContainer = CoralDark,
    background = DarkSurface,
    onBackground = WarmWhite,
    surface = DarkSurface,
    onSurface = WarmWhite,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = SubtleGray,
    surfaceContainerLow = DarkCard,
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkSurfaceVariant,
    outline = SubtleGray,
    outlineVariant = Color(0xFF2A2A4A)
)

private val LightColorScheme = lightColorScheme(
    primary = TealDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4F5F2),
    onPrimaryContainer = Color(0xFF003733),
    secondary = Coral,
    onSecondary = Color.White,
    error = Coral,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    background = LightSurface,
    onBackground = Color(0xFF1A1A2E),
    surface = LightSurface,
    onSurface = Color(0xFF1A1A2E),
    surfaceVariant = Color(0xFFEEEEF5),
    onSurfaceVariant = Color(0xFF5A5A6E),
    surfaceContainerLow = LightCard,
    surfaceContainer = LightCard,
    surfaceContainerHigh = Color(0xFFF0F0F5),
    outline = Color(0xFFBBBBCC),
    outlineVariant = Color(0xFFE0E0EA)
)

@Composable
fun MicTesterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

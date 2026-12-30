package com.example.myfinancetracker.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = GreenPrimary,
    primaryContainer = GreenPrimaryContainer,
    secondary = NeutralGray,
    background = androidx.compose.ui.graphics.Color(0xFFF7F8F4),
    surface = androidx.compose.ui.graphics.Color(0xFFFFFEFA),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFFE9EEE8),
    onSurface = androidx.compose.ui.graphics.Color(0xFF1B2820),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF526259),
    error = ExpenseRed
)

private val DarkColors = darkColorScheme(
    primary = DarkGreenPrimary,
    primaryContainer = DarkGreenPrimaryContainer,
    secondary = DarkGreenPrimary,
    background = androidx.compose.ui.graphics.Color(0xFF111B17),
    surface = androidx.compose.ui.graphics.Color(0xFF1A2821),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFF273A2F),
    onSurface = androidx.compose.ui.graphics.Color(0xFFE7F0E9),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFB5C5B9),
    error = androidx.compose.ui.graphics.Color(0xFFFFB4AA)
)

@Composable
fun MyFinanceTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}

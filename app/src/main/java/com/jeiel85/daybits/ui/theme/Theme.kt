package com.jeiel85.daybits.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = M3PrimaryDark,
    secondary = M3SecondaryDark,
    tertiary = M3TertiaryDark,
    background = M3BackgroundDark,
    surface = M3SurfaceDark,
    onPrimary = M3OnPrimaryDark,
    onBackground = M3OnBackgroundDark,
    onSurface = M3OnSurfaceDark
)

private val LightColorScheme = lightColorScheme(
    primary = M3PrimaryLight,
    secondary = M3SecondaryLight,
    tertiary = M3TertiaryLight,
    background = M3BackgroundLight,
    surface = M3SurfaceLight,
    onPrimary = M3OnPrimaryLight,
    onBackground = M3OnBackgroundLight,
    onSurface = M3OnSurfaceLight
)

@Composable
fun DayBitsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = BakeryBlueDark,
    onPrimary = Color.White,
    secondary = BakeryAccent,
    onSecondary = Color.Black,
    background = BakeryDarkBg,
    onBackground = BakeryDarkTextLight,
    surface = BakeryDarkSurface,
    onSurface = BakeryDarkTextLight,
    surfaceVariant = BakeryDarkCard,
    onSurfaceVariant = BakeryDarkTextLight
)

private val LightColorScheme = lightColorScheme(
    primary = BakeryBlue,
    onPrimary = Color.White,
    secondary = BakeryAccent,
    onSecondary = Color.White,
    background = BakerySurfaceLight,
    onBackground = BakeryDarkText,
    surface = BakeryCardBackground,
    onSurface = BakeryDarkText,
    surfaceVariant = BakeryBlueLight,
    onSurfaceVariant = BakeryDarkText
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colors,
        typography = Typography,
        content = content
    )
}

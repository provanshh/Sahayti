package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = CivicGreenSecondary,
    secondary = CivicGreenPrimary,
    tertiary = CivicCoralAccent,
    background = CivicDarkBg,
    surface = CivicCardDark,
    onPrimary = CivicDarkBg,
    onSecondary = CivicDarkBg,
    onBackground = CivicLightBg,
    onSurface = CivicLightBg
  )

private val LightColorScheme =
  lightColorScheme(
    primary = CivicGreenPrimary,
    secondary = CivicGreenSecondary,
    tertiary = CivicCoralAccent,
    background = CivicLightBg,
    surface = CivicCardLight,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = CivicDarkBg,
    onSurface = CivicDarkBg
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Dynamic color is available on Android 12+
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}

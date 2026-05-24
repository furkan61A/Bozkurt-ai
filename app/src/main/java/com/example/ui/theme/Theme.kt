package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = GokturkTurquoise,
    secondary = WolfWolfGold,
    tertiary = SecureGreen,
    background = MidnightSteel,
    surface = DeepCharcoal,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    onSecondary = MidnightSteel,
    onBackground = LightSlate,
    onSurface = LightSlate
  )

private val LightColorScheme =
  lightColorScheme(
    primary = GokturkTurquoise,
    secondary = AshSilver,
    tertiary = SecureGreen,
    background = MidnightSteel,
    surface = DeepCharcoal,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    onSecondary = LightSlate,
    onBackground = LightSlate,
    onSurface = LightSlate
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Dynamic color is disabled to preserve Clean Minimalism brand identity
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}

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
    primary = CoralOrigin,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5A1D11),
    onPrimaryContainer = Color(0xFFFFDAD2),
    secondary = MintPhantom,
    onSecondary = InkDeep,
    tertiary = MarigoldExplorer,
    background = Color(0xFF111726),
    surface = Color(0xFF192133),
    onBackground = PaperCream,
    onSurface = PaperCream,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = CoralOrigin,
    onPrimary = Color.White,
    primaryContainer = CoralContainer,
    onPrimaryContainer = InkDeep,
    secondary = MintPhantom,
    onSecondary = InkDeep,
    tertiary = MarigoldExplorer,
    background = PaperCream,
    surface = PaperCreamElevated,
    onBackground = InkDeep,
    onSurface = InkDeep,
    surfaceVariant = PaperGridLine,
    onSurfaceVariant = InkMuted,
  )

@Composable
fun SketchArTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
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

  MaterialTheme(colorScheme = colorScheme, typography = SketchTypography, content = content)
}

package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val NushaDarkColorScheme =
  darkColorScheme(
    primary = FacebookBlueBright,
    onPrimary = TextPrimary,
    primaryContainer = FacebookBlueContainer,
    onPrimaryContainer = FacebookBlueBright,
    secondary = FacebookBlue,
    onSecondary = TextPrimary,
    secondaryContainer = CarbonElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldOnline,
    onTertiary = ObsidianBlack,
    error = CrimsonAlert,
    onError = TextPrimary,
    errorContainer = CrimsonContainer,
    onErrorContainer = ColorErrorText,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = CarbonElevated,
    onSurfaceVariant = TextSecondary,
    outline = CarbonBorder,
    outlineVariant = CarbonBorder,
  )

private val ColorErrorText
  get() = androidx.compose.ui.graphics.Color(0xFFFCA5A5)

@Composable
fun NushaLiteTheme(content: @Composable () -> Unit) {
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.isAppearanceLightStatusBars = false
        insetsController.isAppearanceLightNavigationBars = false
      }
    }
  }

  MaterialTheme(
    colorScheme = NushaDarkColorScheme,
    typography = Typography,
    content = content,
  )
}

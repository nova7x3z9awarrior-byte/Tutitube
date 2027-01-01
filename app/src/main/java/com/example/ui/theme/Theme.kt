package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NewTubeDarkColorScheme = darkColorScheme(
  primary = CinemaCrimson,
  onPrimary = Color.White,
  primaryContainer = Color(0xFF3A1214),
  onPrimaryContainer = CinemaCrimsonLight,
  secondary = StatusEmerald,
  onSecondary = Color(0xFF062318),
  tertiary = StatusAmber,
  background = ObsidianBg,
  onBackground = TextPrimaryDark,
  surface = ObsidianSurface,
  onSurface = TextPrimaryDark,
  surfaceVariant = ObsidianSurfaceVariant,
  onSurfaceVariant = TextSecondaryDark,
  outline = ObsidianOutline,
)

private val NewTubeLightColorScheme = lightColorScheme(
  primary = CinemaCrimsonDark,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFFFDAD6),
  onPrimaryContainer = Color(0xFF410002),
  secondary = StatusEmerald,
  onSecondary = Color.White,
  tertiary = StatusAmber,
  background = LightBg,
  onBackground = TextPrimaryLight,
  surface = LightSurface,
  onSurface = TextPrimaryLight,
  surfaceVariant = LightSurfaceVariant,
  onSurfaceVariant = TextSecondaryLight,
  outline = Color(0xFFD0D0DA),
)

private val NewTubeShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
)

@Composable
fun NewTubeTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = if (darkTheme) NewTubeDarkColorScheme else NewTubeLightColorScheme,
    typography = Typography,
    shapes = NewTubeShapes,
    content = content,
  )
}

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  NewTubeTheme(darkTheme = darkTheme, content = content)
}

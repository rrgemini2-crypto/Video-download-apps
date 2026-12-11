package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.DarkModeOption

private val LightColorScheme =
  lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = PureWhite,
    primaryContainer = CrimsonContainerLight,
    onPrimaryContainer = OnCrimsonContainerLight,
    secondary = CrimsonDark,
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFFFFECEA),
    onSecondaryContainer = CrimsonDark,
    tertiary = TextPrimaryLight,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = TextPrimaryLight,
    surface = PureWhite,
    onSurface = TextPrimaryLight,
    surfaceVariant = CardSurfaceLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = SoftSurfaceLight,
    surfaceContainer = CardSurfaceLight,
    outline = OutlineLight,
    outlineVariant = Color(0xFFEEEEF2),
    error = Color(0xFFBA1A1A),
    onError = PureWhite,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = PureWhite,
    primaryContainer = CrimsonContainerDark,
    onPrimaryContainer = OnCrimsonContainerDark,
    secondary = CrimsonLight,
    onSecondary = Color(0xFF690005),
    secondaryContainer = Color(0xFF3A1617),
    onSecondaryContainer = CrimsonLight,
    tertiary = TextPrimaryDark,
    onTertiary = DarkBackground,
    background = DarkBackground,
    onBackground = TextPrimaryDark,
    surface = DarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkCardSurface,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkCardSurface,
    outline = OutlineDark,
    outlineVariant = Color(0xFF2B2B33),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
  )

val ClipVaultShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun ClipVaultTheme(
  darkModeOption: DarkModeOption = DarkModeOption.LIGHT,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (darkModeOption) {
      DarkModeOption.SYSTEM -> isSystemInDarkTheme()
      DarkModeOption.LIGHT -> false
      DarkModeOption.DARK -> true
    }

  MaterialTheme(
    colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
    typography = ClipVaultTypography,
    shapes = ClipVaultShapes,
    content = content,
  )
}

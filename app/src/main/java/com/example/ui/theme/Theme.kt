package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StarryNightColorScheme =
  darkColorScheme(
    primary = FairyGold,
    onPrimary = DeepGoldText,
    primaryContainer = EvergreenContainer,
    onPrimaryContainer = MintGlow,
    secondary = MintGlow,
    onSecondary = MidnightNavy,
    secondaryContainer = FrostedCardHigh,
    onSecondaryContainer = SnowCream,
    tertiary = CranberryRed,
    onTertiary = Color.White,
    tertiaryContainer = CranberryContainer,
    onTertiaryContainer = SoftRose,
    background = MidnightNavy,
    onBackground = SnowCream,
    surface = DeepSlate,
    onSurface = SnowCream,
    surfaceVariant = FrostedCard,
    onSurfaceVariant = MoonlightText,
    surfaceContainerLowest = MidnightNavy,
    surfaceContainerLow = DeepSlate,
    surfaceContainer = FrostedCard,
    surfaceContainerHigh = FrostedCardHigh,
    outline = OutlineFrost,
    error = CranberryRed,
    onError = Color.White,
  )

private val DaylightSnowColorScheme =
  lightColorScheme(
    primary = PinePrimaryLight,
    onPrimary = WarmPorcelain,
    primaryContainer = SoftPineTint,
    onPrimaryContainer = PinePrimaryLight,
    secondary = GoldAccentLight,
    onSecondary = WarmPorcelain,
    secondaryContainer = ColorTokens.WarmGoldTint,
    onSecondaryContainer = CharcoalInk,
    tertiary = CranberryLight,
    onTertiary = Color.White,
    background = SnowBackground,
    onBackground = CharcoalInk,
    surface = WarmPorcelain,
    onSurface = CharcoalInk,
    surfaceVariant = SoftPineTint,
    onSurfaceVariant = SlateInk,
    outline = OutlineSnow,
    error = CranberryLight,
    onError = Color.White,
  )

private object ColorTokens {
  val WarmGoldTint = androidx.compose.ui.graphics.Color(0xFFFFF0CE)
}

val TwinkleShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
  )

@Composable
fun TwinkleMapTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) StarryNightColorScheme else DaylightSnowColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = TwinkleTypography,
    shapes = TwinkleShapes,
    content = content,
  )
}

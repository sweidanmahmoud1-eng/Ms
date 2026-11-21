package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ExpressAmber,
    onPrimary = SlateMidnight,
    primaryContainer = Color(0xFF452B00),
    onPrimaryContainer = ExpressAmberSoft,
    secondary = TelemetryCyan,
    onSecondary = SlateMidnight,
    secondaryContainer = Color(0xFF083344),
    onSecondaryContainer = TelemetryCyanSoft,
    tertiary = DeliveredEmerald,
    onTertiary = SlateMidnight,
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = DeliveredEmeraldSoft,
    background = SlateDeep,
    onBackground = PureWhite,
    surface = SlateCardDark,
    onSurface = PureWhite,
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = SlateBorderDark,
    error = AlertRose,
    onError = PureWhite,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = AlertRoseSoft
)

private val LightColorScheme = lightColorScheme(
    primary = SlateMidnight,
    onPrimary = PureWhite,
    primaryContainer = ExpressAmberSoft,
    onPrimaryContainer = SlateMidnight,
    secondary = ExpressAmberDark,
    onSecondary = PureWhite,
    secondaryContainer = TelemetryCyanSoft,
    onSecondaryContainer = SlateMidnight,
    tertiary = TelemetryCyanDark,
    onTertiary = PureWhite,
    tertiaryContainer = DeliveredEmeraldSoft,
    onTertiaryContainer = Color(0xFF065F46),
    background = AlabasterCanvas,
    onBackground = SlateInk,
    surface = PureWhite,
    onSurface = SlateInk,
    surfaceVariant = MistSurface,
    onSurfaceVariant = SlateMuted,
    outline = OutlineLight,
    error = AlertRose,
    onError = PureWhite,
    errorContainer = AlertRoseSoft,
    onErrorContainer = Color(0xFF7F1D1D)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MasarExpressTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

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

private val LightColorScheme = lightColorScheme(
    primary = MarigoldPrimary,
    onPrimary = Color.White,
    primaryContainer = MarigoldContainer,
    onPrimaryContainer = OnMarigoldContainer,
    secondary = PeacockTeal,
    onSecondary = Color.White,
    secondaryContainer = PeacockContainer,
    onSecondaryContainer = OnPeacockContainer,
    tertiary = BanyanGreen,
    onTertiary = Color.White,
    tertiaryContainer = BanyanContainer,
    onTertiaryContainer = OnBanyanContainer,
    background = WarmCreamBackground,
    onBackground = DeepSlateInk,
    surface = WarmSurface,
    onSurface = DeepSlateInk,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = MutedSlateInk,
    outline = SoftBorder,
    error = ErrorCoral,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkMarigold,
    onPrimary = DarkOnMarigold,
    primaryContainer = DarkMarigoldContainer,
    onPrimaryContainer = MarigoldContainer,
    secondary = DarkPeacock,
    onSecondary = DarkOnPeacock,
    secondaryContainer = DarkPeacockContainer,
    onSecondaryContainer = PeacockContainer,
    tertiary = DarkBanyan,
    onTertiary = OnBanyanContainer,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMutedText,
    outline = Color(0xFF4B423B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val BoliGuruShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun BoliGuruTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BoliGuruTypography,
        shapes = BoliGuruShapes,
        content = content
    )
}

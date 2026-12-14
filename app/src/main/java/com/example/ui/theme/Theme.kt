package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = OnEmerald,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = SoftLeafSecondary,
    onSecondary = Color.White,
    secondaryContainer = PaidGreenContainer,
    onSecondaryContainer = OnMintContainer,
    tertiary = WhatsAppGreen,
    onTertiary = Color.White,
    background = SoftMintSurface,
    onBackground = TextPrimaryDark,
    surface = PureWhiteSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = Color(0xFFE9F5EE),
    onSurfaceVariant = TextSecondaryMuted,
    outline = CardBorderGreen,
    outlineVariant = DividerGreen,
    error = CreditDueRed,
    onError = Color.White,
    errorContainer = CreditDueContainer,
    onErrorContainer = OnCreditDueContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkOnEmerald,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkMintContainerText,
    secondary = DarkEmeraldPrimary,
    onSecondary = DarkOnEmerald,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkMintContainerText,
    tertiary = WhatsAppGreen,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = Color(0xFF2D4A39),
    outlineVariant = Color(0xFF22382B),
    error = DarkCreditRed,
    onError = Color(0xFF5F0005),
    errorContainer = DarkCreditContainer,
    onErrorContainer = Color(0xFFFFDAD6)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BakirKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}

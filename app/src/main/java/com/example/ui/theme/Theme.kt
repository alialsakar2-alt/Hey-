package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZynkDarkColorScheme = darkColorScheme(
    primary = ZynkCyan,
    onPrimary = Color(0xFF042234),
    primaryContainer = ZynkCyanContainer,
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = ZynkIndigo,
    onSecondary = Color.White,
    secondaryContainer = ZynkDarkCardAlt,
    onSecondaryContainer = ZynkDarkTextPrimary,
    tertiary = ZynkEmerald,
    onTertiary = Color(0xFF052E16),
    background = ZynkDarkBg,
    onBackground = ZynkDarkTextPrimary,
    surface = ZynkDarkSurface,
    onSurface = ZynkDarkTextPrimary,
    surfaceVariant = ZynkDarkCard,
    onSurfaceVariant = ZynkDarkTextSecondary,
    surfaceContainer = ZynkDarkCard,
    surfaceContainerHigh = ZynkDarkCardAlt,
    outline = ZynkDarkBorder,
    outlineVariant = Color(0xFF1F2D40),
    error = ZynkCoral,
    onError = Color.White
)

private val ZynkLightColorScheme = lightColorScheme(
    primary = ZynkCyanDark,
    onPrimary = Color.White,
    primaryContainer = ZynkCyanContainerLight,
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = ZynkIndigo,
    onSecondary = Color.White,
    secondaryContainer = ZynkLightCardAlt,
    onSecondaryContainer = ZynkLightTextPrimary,
    tertiary = ZynkEmerald,
    onTertiary = Color.White,
    background = ZynkLightBg,
    onBackground = ZynkLightTextPrimary,
    surface = ZynkLightSurface,
    onSurface = ZynkLightTextPrimary,
    surfaceVariant = ZynkLightCard,
    onSurfaceVariant = ZynkLightTextSecondary,
    surfaceContainer = ZynkLightCard,
    surfaceContainerHigh = ZynkLightCardAlt,
    outline = ZynkLightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = ZynkCoral,
    onError = Color.White
)

val ZynkShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class ZynkExtendedColors(
    val isDark: Boolean,
    val cardBackground: Color,
    val cardAltBackground: Color,
    val cardBorder: Color,
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val onlineDot: Color,
    val secretBadge: Color,
    val warningAmber: Color,
    val destructiveRed: Color
)

val LocalZynkColors = staticCompositionLocalOf {
    ZynkExtendedColors(
        isDark = true,
        cardBackground = ZynkDarkCard,
        cardAltBackground = ZynkDarkCardAlt,
        cardBorder = ZynkDarkBorder,
        outgoingBubble = OutgoingBubbleDark,
        incomingBubble = IncomingBubbleDark,
        onlineDot = ZynkEmerald,
        secretBadge = ZynkSecretPurple,
        warningAmber = ZynkAmber,
        destructiveRed = ZynkCoral
    )
}

enum class ChatWallpaper(val id: String, val gradientTop: Color, val gradientBottom: Color) {
    MIDNIGHT_SLATE("midnight", Color(0xFF0D1520), Color(0xFF091019)),
    OCEAN_AURORA("aurora", Color(0xFF0B2239), Color(0xFF0A1424)),
    CYBER_INDIGO("indigo", Color(0xFF151936), Color(0xFF0C1021)),
    EMERALD_NOIR("emerald", Color(0xFF0A2420), Color(0xFF091318)),
    FROST_CLEAN("frost", Color(0xFFEEF3F9), Color(0xFFE2EAF4))
}

@Composable
fun ZynkTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ZynkDarkColorScheme else ZynkLightColorScheme
    val extended = if (darkTheme) {
        ZynkExtendedColors(
            isDark = true,
            cardBackground = ZynkDarkCard,
            cardAltBackground = ZynkDarkCardAlt,
            cardBorder = ZynkDarkBorder,
            outgoingBubble = OutgoingBubbleDark,
            incomingBubble = IncomingBubbleDark,
            onlineDot = ZynkEmerald,
            secretBadge = ZynkSecretPurple,
            warningAmber = ZynkAmber,
            destructiveRed = ZynkCoral
        )
    } else {
        ZynkExtendedColors(
            isDark = false,
            cardBackground = ZynkLightCard,
            cardAltBackground = ZynkLightCardAlt,
            cardBorder = ZynkLightBorder,
            outgoingBubble = OutgoingBubbleLight,
            incomingBubble = IncomingBubbleLight,
            onlineDot = ZynkEmerald,
            secretBadge = ZynkSecretPurple,
            warningAmber = ZynkAmber,
            destructiveRed = ZynkCoral
        )
    }

    CompositionLocalProvider(LocalZynkColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZynkTypography,
            shapes = ZynkShapes,
            content = content
        )
    }
}

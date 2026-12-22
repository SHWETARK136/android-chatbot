package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class BotCraftColors(
    val headerContainer: Color,
    val headerContent: Color,
    val chatWallpaper: Color,
    val outgoingBubble: Color,
    val onOutgoingBubble: Color,
    val incomingBubble: Color,
    val onIncomingBubble: Color,
    val ruleBadgeBg: Color,
    val ruleBadgeFg: Color,
    val aiBadgeBg: Color,
    val aiBadgeFg: Color,
    val tickRead: Color,
    val onlineDot: Color,
    val isDark: Boolean
)

private val LightBotCraftColors = BotCraftColors(
    headerContainer = EmeraldDeep,
    headerContent = Color.White,
    chatWallpaper = ChatWallpaperLight,
    outgoingBubble = OutgoingBubbleLight,
    onOutgoingBubble = Color(0xFF111B21),
    incomingBubble = IncomingBubbleLight,
    onIncomingBubble = Color(0xFF111B21),
    ruleBadgeBg = AmberSoft,
    ruleBadgeFg = Color(0xFF8A5A00),
    aiBadgeBg = TealContainer,
    aiBadgeFg = Color(0xFF005C4B),
    tickRead = SkyTick,
    onlineDot = Color(0xFF25D366),
    isDark = false
)

private val DarkBotCraftColors = BotCraftColors(
    headerContainer = EmeraldHeaderDark,
    headerContent = DarkOnSurface,
    chatWallpaper = ChatWallpaperDark,
    outgoingBubble = OutgoingBubbleDark,
    onOutgoingBubble = Color(0xFFE9EDEF),
    incomingBubble = IncomingBubbleDark,
    onIncomingBubble = DarkOnSurface,
    ruleBadgeBg = Color(0xFF3E3016),
    ruleBadgeFg = Color(0xFFFFCA68),
    aiBadgeBg = Color(0xFF133A34),
    aiBadgeFg = Color(0xFF7BE8CC),
    tickRead = SkyTick,
    onlineDot = Color(0xFF25D366),
    isDark = true
)

val LocalBotCraftColors = staticCompositionLocalOf { LightBotCraftColors }

private val LightColorScheme = lightColorScheme(
    primary = JadePrimary,
    onPrimary = Color.White,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = TealContainer,
    onSecondaryContainer = EmeraldDeep,
    tertiary = AmberAccent,
    onTertiary = Color(0xFF2C1A00),
    tertiaryContainer = AmberSoft,
    onTertiaryContainer = Color(0xFF5A3900),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = RoseError,
    errorContainer = RoseSoft
)

private val DarkColorScheme = darkColorScheme(
    primary = JadeDarkMode,
    onPrimary = Color(0xFF00382C),
    primaryContainer = MintContainerDark,
    onPrimaryContainer = Color(0xFFB5F2D6),
    secondary = Color(0xFF4CD6B8),
    onSecondary = Color(0xFF00382C),
    secondaryContainer = Color(0xFF133A34),
    onSecondaryContainer = Color(0xFFA0F0DC),
    tertiary = Color(0xFFF3B85A),
    onTertiary = Color(0xFF422C00),
    tertiaryContainer = Color(0xFF5E400C),
    onTertiaryContainer = Color(0xFFFFDFAA),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BotCraftTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val botCraftColors = if (darkTheme) DarkBotCraftColors else LightBotCraftColors

    CompositionLocalProvider(LocalBotCraftColors provides botCraftColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}

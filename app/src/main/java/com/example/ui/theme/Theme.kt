package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("White Light"),
    DARK("Deep Navy"),
    AMOLED("AMOLED Black"),
}

@Immutable
data class NexagramExtendedColors(
    val verified: Color,
    val pending: Color,
    val evidence: Color,
    val silverHairline: Color,
    val royalGradientStart: Color,
    val royalGradientEnd: Color,
    val metallicSheen: Color,
    val outgoingBubble: Color,
    val onOutgoingBubble: Color,
    val incomingBubble: Color,
    val onIncomingBubble: Color,
)

private val LightExtendedColors = NexagramExtendedColors(
    verified = EmeraldVerifiedLight,
    pending = AmberPendingLight,
    evidence = CrimsonEvidenceLight,
    silverHairline = SilverHairlineLight,
    royalGradientStart = Color(0xFF0E2B7A),
    royalGradientEnd = Color(0xFF1D4ED8),
    metallicSheen = Color(0xFFE2E8F0),
    outgoingBubble = RoyalBluePrimary,
    onOutgoingBubble = CrispWhite,
    incomingBubble = SurfaceContainerLight,
    onIncomingBubble = InkNavyText,
)

private val DarkExtendedColors = NexagramExtendedColors(
    verified = EmeraldVerifiedDark,
    pending = AmberPendingDark,
    evidence = CrimsonEvidenceDark,
    silverHairline = SilverHairlineDark,
    royalGradientStart = Color(0xFF0B1F4F),
    royalGradientEnd = Color(0xFF1A43A8),
    metallicSheen = Color(0xFF334B78),
    outgoingBubble = Color(0xFF1D4ED8),
    onOutgoingBubble = SoftIceWhite,
    incomingBubble = DeepNavySurfaceHigh,
    onIncomingBubble = SoftIceWhite,
)

private val AmoledExtendedColors = NexagramExtendedColors(
    verified = EmeraldVerifiedDark,
    pending = AmberPendingDark,
    evidence = CrimsonEvidenceDark,
    silverHairline = Color(0xFF1C273D),
    royalGradientStart = Color(0xFF071535),
    royalGradientEnd = Color(0xFF163D9E),
    metallicSheen = Color(0xFF22304D),
    outgoingBubble = Color(0xFF1A47BF),
    onOutgoingBubble = CrispWhite,
    incomingBubble = Color(0xFF121722),
    onIncomingBubble = SoftIceWhite,
)

val LocalNexagramColors = staticCompositionLocalOf { LightExtendedColors }

private val NexagramLightColorScheme = lightColorScheme(
    primary = RoyalBluePrimary,
    onPrimary = CrispWhite,
    primaryContainer = RoyalBlueContainerLight,
    onPrimaryContainer = RoyalBlueOnContainerLight,
    secondary = SilverMetallic,
    onSecondary = CrispWhite,
    secondaryContainer = SilverContainerLight,
    onSecondaryContainer = SilverOnContainerLight,
    tertiary = IceCyanAccentLight,
    onTertiary = CrispWhite,
    tertiaryContainer = Color(0xFFD9F0FF),
    onTertiaryContainer = Color(0xFF063754),
    background = SoftSilverWhite,
    onBackground = InkNavyText,
    surface = CrispWhite,
    onSurface = InkNavyText,
    surfaceVariant = SurfaceContainerLight,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLowest = CrispWhite,
    surfaceContainerLow = SoftSilverWhite,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = SilverMetallic,
    outlineVariant = SilverHairlineLight,
    error = CrimsonEvidenceLight,
    onError = CrispWhite,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val NexagramDarkColorScheme = darkColorScheme(
    primary = RoyalBlueLight,
    onPrimary = Color(0xFF061B4D),
    primaryContainer = RoyalBlueContainerDark,
    onPrimaryContainer = RoyalBlueOnContainerDark,
    secondary = SilverMetallicBright,
    onSecondary = Color(0xFF142238),
    secondaryContainer = SilverContainerDark,
    onSecondaryContainer = SilverOnContainerDark,
    tertiary = IceCyanAccentDark,
    onTertiary = Color(0xFF032A40),
    tertiaryContainer = Color(0xFF0C3854),
    onTertiaryContainer = Color(0xFFC5EBFF),
    background = DeepNavyBackground,
    onBackground = SoftIceWhite,
    surface = DeepNavySurface,
    onSurface = SoftIceWhite,
    surfaceVariant = DeepNavySurfaceContainer,
    onSurfaceVariant = MutedSilverTextDark,
    surfaceContainerLowest = Color(0xFF040A17),
    surfaceContainerLow = DeepNavySurfaceLow,
    surfaceContainer = DeepNavySurfaceContainer,
    surfaceContainerHigh = DeepNavySurfaceHigh,
    surfaceContainerHighest = DeepNavySurfaceHighest,
    outline = Color(0xFF567099),
    outlineVariant = SilverHairlineDark,
    error = CrimsonEvidenceDark,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C151B),
    onErrorContainer = Color(0xFFFECACA),
)

private val NexagramAmoledColorScheme = darkColorScheme(
    primary = RoyalBlueLight,
    onPrimary = Color(0xFF04143B),
    primaryContainer = Color(0xFF10285C),
    onPrimaryContainer = Color(0xFFD8E4FF),
    secondary = SilverMetallicBright,
    onSecondary = Color(0xFF0F1826),
    secondaryContainer = Color(0xFF141C2B),
    onSecondaryContainer = Color(0xFFD2DFEE),
    tertiary = IceCyanAccentDark,
    onTertiary = Color(0xFF021E2E),
    tertiaryContainer = Color(0xFF08283D),
    onTertiaryContainer = Color(0xFFC5EBFF),
    background = Color(0xFF000000),
    onBackground = SoftIceWhite,
    surface = Color(0xFF05070C),
    onSurface = SoftIceWhite,
    surfaceVariant = Color(0xFF0D121C),
    onSurfaceVariant = MutedSilverTextDark,
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0D14),
    surfaceContainer = Color(0xFF101521),
    surfaceContainerHigh = Color(0xFF171E2E),
    surfaceContainerHighest = Color(0xFF1E283D),
    outline = Color(0xFF475C80),
    outlineVariant = Color(0xFF1C273D),
    error = CrimsonEvidenceDark,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF4D1016),
    onErrorContainer = Color(0xFFFECACA),
)

private val NexagramShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun NexagramTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    fontProfile: FontProfile = FontProfile.ROYAL_OUTFIT,
    fontSizeScale: FontSizeScale = FontSizeScale.STANDARD,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val colorScheme = when {
        themeMode == ThemeMode.AMOLED -> NexagramAmoledColorScheme
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> NexagramDarkColorScheme
        else -> NexagramLightColorScheme
    }

    val extendedColors = when {
        themeMode == ThemeMode.AMOLED -> AmoledExtendedColors
        darkTheme -> DarkExtendedColors
        else -> LightExtendedColors
    }
    val typography = nexagramTypography(fontProfile, fontSizeScale)

    CompositionLocalProvider(LocalNexagramColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = NexagramShapes,
            content = content,
        )
    }
}

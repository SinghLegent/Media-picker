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
import com.example.domain.model.ThemeMode

@Immutable
data class VaultExtendedColors(
    val glassBackground: Color,
    val glassBorder: Color,
    val goldAccent: Color,
    val goldGlow: Color,
    val purpleAccent: Color,
    val purpleGlow: Color,
    val success: Color,
    val warning: Color,
    val info: Color,
    val isDark: Boolean
)

val LocalVaultColors = staticCompositionLocalOf {
    VaultExtendedColors(
        glassBackground = ObsidianGlass,
        glassBorder = ObsidianGlassBorder,
        goldAccent = ChampagneGold,
        goldGlow = Color(0x33E5B84B),
        purpleAccent = RoyalViolet,
        purpleGlow = Color(0x2E8B5CF6),
        success = EmeraldSuccess,
        warning = AmberWarning,
        info = CyanInfo,
        isDark = true
    )
}

private val VaultDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianBlack,
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = BrightGold,
    secondary = RoyalViolet,
    onSecondary = IvoryText,
    secondaryContainer = VioletContainerDark,
    onSecondaryContainer = SoftLavender,
    tertiary = CyanInfo,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = IvoryText,
    surface = ObsidianSurface,
    onSurface = IvoryText,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = MutedSlateText,
    outline = ObsidianGlassBorder,
    outlineVariant = SubtleDividerDark,
    error = CrimsonError,
    onError = IvoryText
)

private val VaultLightColorScheme = lightColorScheme(
    primary = BronzeGold,
    onPrimary = PearlSurface,
    primaryContainer = GoldContainerLight,
    onPrimaryContainer = Color(0xFF473000),
    secondary = IndigoViolet,
    onSecondary = PearlSurface,
    secondaryContainer = VioletContainerLight,
    onSecondaryContainer = Color(0xFF281270),
    tertiary = Color(0xFF0284C7),
    onTertiary = PearlSurface,
    background = AlabasterBg,
    onBackground = InkText,
    surface = PearlSurface,
    onSurface = InkText,
    surfaceVariant = PearlElevated,
    onSurfaceVariant = SlateTextLight,
    outline = PearlGlassBorder,
    outlineVariant = SubtleDividerLight,
    error = CrimsonError,
    onError = PearlSurface
)

val MediaVaultShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MediaVaultTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) VaultDarkColorScheme else VaultLightColorScheme
    val extendedColors = if (useDark) {
        VaultExtendedColors(
            glassBackground = ObsidianGlass,
            glassBorder = ObsidianGlassBorder,
            goldAccent = ChampagneGold,
            goldGlow = Color(0x2AE5B84B),
            purpleAccent = RoyalViolet,
            purpleGlow = Color(0x288B5CF6),
            success = EmeraldSuccess,
            warning = AmberWarning,
            info = CyanInfo,
            isDark = true
        )
    } else {
        VaultExtendedColors(
            glassBackground = PearlGlass,
            glassBorder = PearlGlassBorder,
            goldAccent = BronzeGold,
            goldGlow = Color(0x229C6E10),
            purpleAccent = IndigoViolet,
            purpleGlow = Color(0x1E6D4AFF),
            success = Color(0xFF15803D),
            warning = Color(0xFFD97706),
            info = Color(0xFF0284C7),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalVaultColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MediaVaultTypography,
            shapes = MediaVaultShapes,
            content = content
        )
    }
}

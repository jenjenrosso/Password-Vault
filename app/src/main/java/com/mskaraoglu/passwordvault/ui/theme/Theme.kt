package com.mskaraoglu.passwordvault.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// ──────────────────────────────────────────
// Light Color Scheme
// ──────────────────────────────────────────
private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
)

// ──────────────────────────────────────────
// Dark Color Scheme
// ──────────────────────────────────────────
private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
)

// ──────────────────────────────────────────
// Tema tercihi enum
// ──────────────────────────────────────────
enum class ThemePreference {
    LIGHT, DARK, SYSTEM
}

// ──────────────────────────────────────────
// CompositionLocal for custom colors
// ──────────────────────────────────────────
data class ExtendedColors(
    val strengthVeryWeak: Color,
    val strengthWeak: Color,
    val strengthMedium: Color,
    val strengthStrong: Color,
    val strengthVeryStrong: Color,
    val goldAccent: Color,
    val glassOverlay: Color,
    val glassBorder: Color
)

val LocalExtendedColors = staticCompositionLocalOf {
    ExtendedColors(
        strengthVeryWeak = StrengthVeryWeak,
        strengthWeak = StrengthWeak,
        strengthMedium = StrengthMedium,
        strengthStrong = StrengthStrong,
        strengthVeryStrong = StrengthVeryStrong,
        goldAccent = GoldAccent,
        glassOverlay = GlassOverlay,
        glassBorder = GlassBorder
    )
}

// ──────────────────────────────────────────
// Main Theme Composable
// ──────────────────────────────────────────
@Composable
fun PasswordVaultTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        // Material You dynamic color – Android 12+
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    // Status bar & navigation bar transparent + edge-to-edge
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalExtendedColors provides ExtendedColors(
            strengthVeryWeak = StrengthVeryWeak,
            strengthWeak = StrengthWeak,
            strengthMedium = StrengthMedium,
            strengthStrong = StrengthStrong,
            strengthVeryStrong = StrengthVeryStrong,
            goldAccent = GoldAccent,
            glassOverlay = GlassOverlay,
            glassBorder = GlassBorder
        )
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PasswordVaultTypography,
            content = content
        )
    }
}

// Extension for easy access to extended colors
val MaterialTheme.extendedColors: ExtendedColors
    @Composable
    get() = LocalExtendedColors.current

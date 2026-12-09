package com.example.focusflow.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class FocusFlowPalette(
    val themeOption: FocusThemeOption = FocusThemeOption.WARM_CREAM,
    val background: Color = FocusThemeOption.WARM_CREAM.backgroundColor,
    val accent: Color = FocusThemeOption.WARM_CREAM.accentColor,
    val accentSoft: Color = FocusThemeOption.WARM_CREAM.accentSoftColor,
    val onAccent: Color = FocusThemeOption.WARM_CREAM.onAccentColor,
    val cardSurface: Color = FocusColors.CardSurface,
    val cardSurfaceStrong: Color = FocusColors.CardSurfaceStrong,
    val cardBorder: Color = FocusColors.CardBorder,
    val textPrimary: Color = FocusColors.TextPrimary,
    val textSecondary: Color = FocusColors.TextSecondary
)

val LocalFocusPalette = staticCompositionLocalOf { FocusFlowPalette() }

fun FocusThemeOption.toPalette(): FocusFlowPalette = FocusFlowPalette(
    themeOption = this,
    background = backgroundColor,
    accent = accentColor,
    accentSoft = accentSoftColor,
    onAccent = onAccentColor
)

@Composable
fun FocusFlowTheme(
    themeOption: FocusThemeOption = FocusThemeOption.WARM_CREAM,
    content: @Composable () -> Unit
) {
    val palette = themeOption.toPalette()
    val colorScheme = lightColorScheme(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        primaryContainer = palette.accentSoft,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.accent,
        onSecondary = palette.onAccent,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.cardSurfaceStrong,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.cardSurface,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.cardBorder
    )

    CompositionLocalProvider(LocalFocusPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

package com.example.focusflow.ui.theme

import androidx.compose.ui.graphics.Color

enum class ThemeToneGroup(val label: String) {
    SOFT_WARM("Soft Warm Tones"),
    MUTED_COOL("Muted Cool Tones")
}

enum class FocusThemeOption(
    val key: String,
    val displayName: String,
    val subtitle: String,
    val toneGroup: ThemeToneGroup,
    val backgroundColor: Color,
    val accentColor: Color,
    val accentSoftColor: Color,
    val onAccentColor: Color
) {
    WARM_CREAM(
        key = "warm_cream",
        displayName = "Warm Cream",
        subtitle = "Soft linen & sunlit apricot",
        toneGroup = ThemeToneGroup.SOFT_WARM,
        backgroundColor = Color(0xFFFDF7EE),
        accentColor = Color(0xFFF4B69C),
        accentSoftColor = Color(0x33F4B69C),
        onAccentColor = Color(0xFF2B2B2B)
    ),
    SOFT_PEACH(
        key = "soft_peach",
        displayName = "Soft Peach",
        subtitle = "Gentle blush & warm terracotta",
        toneGroup = ThemeToneGroup.SOFT_WARM,
        backgroundColor = Color(0xFFFCE8DC),
        accentColor = Color(0xFFE8997B),
        accentSoftColor = Color(0x33E8997B),
        onAccentColor = Color(0xFF2B2B2B)
    ),
    SOFT_BLUE(
        key = "soft_blue",
        displayName = "Soft Blue",
        subtitle = "Calm mist & muted slate blue",
        toneGroup = ThemeToneGroup.MUTED_COOL,
        backgroundColor = Color(0xFFEAF2F8),
        accentColor = Color(0xFF7EA8C9),
        accentSoftColor = Color(0x337EA8C9),
        onAccentColor = Color(0xFF2B2B2B)
    ),
    SAGE_GREEN(
        key = "sage_green",
        displayName = "Sage Green",
        subtitle = "Quiet meadow & botanical sage",
        toneGroup = ThemeToneGroup.MUTED_COOL,
        backgroundColor = Color(0xFFEBF3EC),
        accentColor = Color(0xFF7FA686),
        accentSoftColor = Color(0x337FA686),
        onAccentColor = Color(0xFF2B2B2B)
    );

    companion object {
        fun fromKey(key: String?): FocusThemeOption =
            entries.firstOrNull { it.key == key } ?: WARM_CREAM
    }
}

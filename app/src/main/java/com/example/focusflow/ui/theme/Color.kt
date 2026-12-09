package com.example.focusflow.ui.theme

import androidx.compose.ui.graphics.Color

object FocusColors {
    val TextPrimary = Color(0xFF2B2B2B)
    val TextSecondary = Color(0xFF6E6E6E)
    val CardSurface = Color(0xE6FFFFFF) // 90% opaque white over tinted background
    val CardSurfaceStrong = Color(0xEBFFFFFF) // 92% opaque white
    val CardSurfaceSubtle = Color(0xD9FFFFFF) // 85% opaque white
    val CardBorder = Color(0x172B2B2B) // ~9% charcoal border
    val SubtleDivider = Color(0x142B2B2B)

    val PriorityHigh = Color(0xFFD96B5A)
    val PriorityMedium = Color(0xFFD89A4B)
    val PriorityLow = Color(0xFF7FA686)

    val Danger = Color(0xFFC85A4D)
    val Success = Color(0xFF5D8F68)
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF7EA8C9)): Color {
    return try {
        val cleaned = hex.removePrefix("#")
        val value = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

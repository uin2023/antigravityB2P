package com.bridge2phone.app.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AnthropicPalette(
    val isDark: Boolean,
    val background: Color,
    val surfaceSubtle: Color,
    val card: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val codeBackground: Color,
)

val LightAnthropicPalette = AnthropicPalette(
    isDark = false,
    background = Color(0xFFFAF9F5),
    surfaceSubtle = Color(0xFFF0EEE6),
    card = Color(0xFFFFFFFF),
    border = Color(0xFFE5E2D9),
    textPrimary = Color(0xFF141413),
    textSecondary = Color(0xFF6B685E),
    accent = Color(0xFFD97757),
    accentSoft = Color(0x1FD97757),
    onAccent = Color(0xFFFAF9F5),
    success = Color(0xFF2E7D52),
    warning = Color(0xFFB76E1C),
    danger = Color(0xFFC24136),
    codeBackground = Color(0xFFF3F1EA),
)

val DarkAnthropicPalette = AnthropicPalette(
    isDark = true,
    background = Color(0xFF191918),
    surfaceSubtle = Color(0xFF242320),
    card = Color(0xFF2C2B27),
    border = Color(0xFF383630),
    textPrimary = Color(0xFFECEBE4),
    textSecondary = Color(0xFF9E9B90),
    accent = Color(0xFFE08666),
    accentSoft = Color(0x26E08666),
    onAccent = Color(0xFF191918),
    success = Color(0xFF4CAF78),
    warning = Color(0xFFE09F3E),
    danger = Color(0xFFE56B60),
    codeBackground = Color(0xFF201F1C),
)

val LocalAnthropicColors = staticCompositionLocalOf { LightAnthropicPalette }

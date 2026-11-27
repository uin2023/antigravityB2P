package com.bridge2phone.app.core.design

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    SYSTEM("系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

object EditorialTextStyles {
    // Serif Display (NEVER FontWeight.Bold)
    val HeroSerif = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        lineHeight = 35.sp,
    )
    val SubHeroSerif = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 27.sp,
    )

    // Sans UI & Prose
    val StatValue = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
    )
    val ComposerInput = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
    )
    val Prose = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
    val SecondaryBody = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
    val SectionEyebrow = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.8.sp,
    )

    // Mono Technical Metadata
    val InlineCode = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
    )
    val ToolSummary = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
    )
    val CodeBlock = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
    )
    val DiffLine = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 20.sp,
    )
    val MonoMeta = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    )
}

object EditorialShapes {
    val DockCard = RoundedCornerShape(22.dp)      // Permission / Question / Modal card
    val Composer = RoundedCornerShape(20.dp)      // Main task input
    val UserBubble = RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)
    val ActionButton = RoundedCornerShape(16.dp)  // Primary CTA / ReplyBar
    val Card = RoundedCornerShape(14.dp)          // Standard card / Segmented / Picker
    val ToolRow = RoundedCornerShape(12.dp)       // Flattened tool / log row
    val Code = RoundedCornerShape(10.dp)          // CodeBlock / Chip / Thumbnail
    val Pill = RoundedCornerShape(999.dp)
}

object EditorialMotion {
    // High-damping, decisive, zero overshoot bounce
    fun <T> settle() = spring<T>(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
    fun <T> press() = spring<T>(dampingRatio = 0.90f, stiffness = Spring.StiffnessMedium)
}

private val EditorialTypography = Typography(
    headlineMedium = EditorialTextStyles.HeroSerif,
    titleLarge = EditorialTextStyles.SubHeroSerif,
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyLarge = EditorialTextStyles.Prose,
    bodyMedium = EditorialTextStyles.SecondaryBody,
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

@Composable
fun Bridge2PhoneTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val target = if (useDark) DarkClayPalette else LightClayPalette
    val animSpec = EditorialMotion.settle<Color>()

    val p = EditorialClayPalette(
        isDark = useDark,
        bg = animateColorAsState(target.bg, animSpec, label = "bg").value,
        card = animateColorAsState(target.card, animSpec, label = "card").value,
        surface = animateColorAsState(target.surface, animSpec, label = "surface").value,
        surface2 = animateColorAsState(target.surface2, animSpec, label = "surface2").value,
        surface3 = animateColorAsState(target.surface3, animSpec, label = "surface3").value,
        codeBg = animateColorAsState(target.codeBg, animSpec, label = "codeBg").value,
        divider = animateColorAsState(target.divider, animSpec, label = "divider").value,
        border = animateColorAsState(target.border, animSpec, label = "border").value,
        borderStrong = animateColorAsState(target.borderStrong, animSpec, label = "borderStrong").value,
        text = animateColorAsState(target.text, animSpec, label = "text").value,
        textSoft = animateColorAsState(target.textSoft, animSpec, label = "textSoft").value,
        muted = animateColorAsState(target.muted, animSpec, label = "muted").value,
        faint = animateColorAsState(target.faint, animSpec, label = "faint").value,
        clay = animateColorAsState(target.clay, animSpec, label = "clay").value,
        onClay = animateColorAsState(target.onClay, animSpec, label = "onClay").value,
        clayBg = animateColorAsState(target.clayBg, animSpec, label = "clayBg").value,
        clayPill = animateColorAsState(target.clayPill, animSpec, label = "clayPill").value,
        permBg = animateColorAsState(target.permBg, animSpec, label = "permBg").value,
        permBorder = animateColorAsState(target.permBorder, animSpec, label = "permBorder").value,
        green = animateColorAsState(target.green, animSpec, label = "green").value,
        greenBg = animateColorAsState(target.greenBg, animSpec, label = "greenBg").value,
        amber = animateColorAsState(target.amber, animSpec, label = "amber").value,
        amberBg = animateColorAsState(target.amberBg, animSpec, label = "amberBg").value,
        red = animateColorAsState(target.red, animSpec, label = "red").value,
        addBg = target.addBg,
        addText = target.addText,
        delBg = target.delBg,
        delText = target.delText,
        hunkBg = target.hunkBg,
        seriesSky = target.seriesSky,
        seriesSage = target.seriesSage,
        seriesFig = target.seriesFig,
        seriesOat = target.seriesOat,
    )

    val selectionColors = TextSelectionColors(
        handleColor = p.clay,
        backgroundColor = p.clay.copy(alpha = if (p.isDark) 0.42f else 0.34f),
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !p.isDark
            controller.isAppearanceLightNavigationBars = !p.isDark
        }
    }

    val m3Scheme = if (p.isDark) {
        darkColorScheme(
            primary = p.clay,
            onPrimary = p.onClay,
            background = p.bg,
            onBackground = p.text,
            surface = p.card,
            onSurface = p.text,
            surfaceVariant = p.surface,
            onSurfaceVariant = p.muted,
            outline = p.border,
            error = p.red,
        )
    } else {
        lightColorScheme(
            primary = p.clay,
            onPrimary = p.onClay,
            background = p.bg,
            onBackground = p.text,
            surface = p.card,
            onSurface = p.text,
            surfaceVariant = p.surface,
            onSurfaceVariant = p.muted,
            outline = p.border,
            error = p.red,
        )
    }

    CompositionLocalProvider(
        LocalEditorialClay provides p,
        LocalTextSelectionColors provides selectionColors,
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = EditorialTypography,
            content = content,
        )
    }
}

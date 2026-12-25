package com.paceblock.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.paceblock.app.R
import com.paceblock.app.model.PhaseKind
import com.paceblock.app.model.VisualTheme
import kotlin.math.ceil

object PaceBlockColors {
    // Pure black & matte charcoal surfaces (Share Aura monochrome system)
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF121215)
    val SurfaceElevated = Color(0xFF18191E)
    val SurfaceVariant = Color(0xFF202128)
    val SheetBackground = Color(0xFF111216)
    val HudCard = Color(0xE60E0E12)
    val Border = Color(0x16FFFFFF)
    val BorderStrong = Color(0x28FFFFFF)
    val Scrim = Color(0x99000000)
    val ChipInactive = Color(0xFF1E1F26)

    // Crisp monochrome text
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF9898A0)
    val TextMuted = Color(0xFF63636A)

    // Primary brand accent — Electric Cobalt Blue
    val Cobalt = Color(0xFF2945FF)
    val CobaltGlow = Color(0xFF1A31E8)

    // Surgical functional phase accents
    val WorkAccent = Color(0xFFFF3B30)
    val WorkGlowSecondary = Color(0xFF9E1B16)
    val WorkWashTop = Color(0xFF1C0708)
    val WorkWashBottom = Color(0xFF000000)

    val ManualAccent = Color(0xFF2945FF)
    val ManualGlowSecondary = Color(0xFF1A31E8)
    val ManualWashTop = Color(0xFF090F2B)
    val ManualWashBottom = Color(0xFF000000)

    val RestAccent = Color(0xFF30D158)
    val RestGlowSecondary = Color(0xFF0D7A3E)
    val RestWashTop = Color(0xFF051A0D)
    val RestWashBottom = Color(0xFF000000)

    val PrepAccent = Color(0xFFFFCC00)
    val PrepGlowSecondary = Color(0xFF9E6B00)
    val PrepWashTop = Color(0xFF1C1504)
    val PrepWashBottom = Color(0xFF000000)

    val CompleteAccent = Color(0xFF2945FF)
    val CompleteGlowPrimary = Color(0xFF1A31E8)
    val CompleteGlowSecondary = Color(0xFF0F1C7A)
    val CompleteWashTop = Color(0xFF080D26)
    val CompleteWashBottom = Color(0xFF000000)

    // Legacy compatibility aliases (mapped cleanly to monochrome + cobalt/red)
    val GlassFill = Color(0x14FFFFFF)
    val GlassDarkFill = Color(0xE60E0E12)
    val GlassBorderBright = Color(0x28FFFFFF)
    val GlassBorderSubtle = Color(0x16FFFFFF)
    val AuraViolet = Color(0xFF2945FF)
    val AuraCyan = Color(0xFFFFFFFF)
    val AuraMagenta = Color(0xFFFF3B30)
}

val AuraSerifFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.instrument_serif_regular,
        weight = FontWeight.Normal,
        style = FontStyle.Normal
    ),
    Font(
        resId = R.font.instrument_serif_italic,
        weight = FontWeight.Normal,
        style = FontStyle.Italic
    )
)

val EditorialMicroStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.6.sp
)

private val PaceBlockDarkColorScheme = darkColorScheme(
    primary = PaceBlockColors.Cobalt,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF111D66),
    onPrimaryContainer = Color(0xFFDDE3FF),
    secondary = PaceBlockColors.RestAccent,
    onSecondary = Color(0xFF03210D),
    secondaryContainer = Color(0xFF073618),
    onSecondaryContainer = Color(0xFFC2F7D0),
    tertiary = PaceBlockColors.PrepAccent,
    onTertiary = Color(0xFF261D00),
    tertiaryContainer = Color(0xFF3A2D00),
    onTertiaryContainer = Color(0xFFFFEEAA),
    background = PaceBlockColors.Background,
    onBackground = PaceBlockColors.TextPrimary,
    surface = PaceBlockColors.Surface,
    onSurface = PaceBlockColors.TextPrimary,
    surfaceVariant = PaceBlockColors.SurfaceVariant,
    onSurfaceVariant = PaceBlockColors.TextSecondary,
    outline = PaceBlockColors.BorderStrong,
    outlineVariant = PaceBlockColors.Border,
    error = PaceBlockColors.WorkAccent,
    onError = Color(0xFFFFFFFF)
)

private val PaceBlockTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 58.sp,
        lineHeight = 62.sp,
        letterSpacing = (-2.0).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp
    )
)

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

fun phaseAccentColor(kind: PhaseKind): Color = when (kind) {
    PhaseKind.WORK -> PaceBlockColors.WorkAccent
    PhaseKind.MANUAL_WORK -> PaceBlockColors.ManualAccent
    PhaseKind.REST -> PaceBlockColors.RestAccent
    PhaseKind.PREP, PhaseKind.TRANSITION -> PaceBlockColors.PrepAccent
}

fun phaseAuraGlowColors(kind: PhaseKind): Pair<Color, Color> = when (kind) {
    PhaseKind.WORK -> PaceBlockColors.WorkAccent to PaceBlockColors.WorkGlowSecondary
    PhaseKind.MANUAL_WORK -> PaceBlockColors.ManualAccent to PaceBlockColors.ManualGlowSecondary
    PhaseKind.REST -> PaceBlockColors.RestAccent to PaceBlockColors.RestGlowSecondary
    PhaseKind.PREP, PhaseKind.TRANSITION -> PaceBlockColors.PrepAccent to PaceBlockColors.PrepGlowSecondary
}

fun phaseWashColors(kind: PhaseKind): Pair<Color, Color> = when (kind) {
    PhaseKind.WORK -> PaceBlockColors.WorkWashTop to PaceBlockColors.WorkWashBottom
    PhaseKind.MANUAL_WORK -> PaceBlockColors.ManualWashTop to PaceBlockColors.ManualWashBottom
    PhaseKind.REST -> PaceBlockColors.RestWashTop to PaceBlockColors.RestWashBottom
    PhaseKind.PREP, PhaseKind.TRANSITION -> PaceBlockColors.PrepWashTop to PaceBlockColors.PrepWashBottom
}

fun phaseLabel(kind: PhaseKind): String = when (kind) {
    PhaseKind.PREP -> "GET READY"
    PhaseKind.WORK -> "WORK"
    PhaseKind.REST -> "REST"
    PhaseKind.TRANSITION -> "TRANSITION"
    PhaseKind.MANUAL_WORK -> "MANUAL SET"
}

/**
 * Formats an elapsed duration using floor seconds (e.g. 0:00, 1:05, 1:02:03).
 */
fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/**
 * Formats an estimated total duration cleanly (e.g. "3:50", "23:05", "1h 55m", "2h").
 * Does not include a leading "~"; callers may prefix one as needed.
 */
fun formatDurationHuman(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    return if (s >= 3600) {
        val hours = s / 3600
        val minutes = (s % 3600) / 60
        if (minutes == 0) "${hours}h" else "${hours}h ${minutes}m"
    } else {
        val minutes = s / 60
        val seconds = s % 60
        "%d:%02d".format(minutes, seconds)
    }
}

/**
 * Formats a remaining countdown using ceiling seconds so 0:01 displays until 0:00 hits cleanly.
 */
fun formatCountdown(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val totalSeconds = if (clamped == 0L) 0L else ceil(clamped / 1000.0).toLong()
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/**
 * Formats seconds compactly for badges and quick chips (e.g. 45s, 1m, 1:30, 25m).
 */
fun formatSecondsCompact(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    return when {
        s == 0 -> "0s"
        s < 60 -> "${s}s"
        s % 60 == 0 -> "${s / 60}m"
        else -> "%d:%02d".format(s / 60, s % 60)
    }
}

@Immutable
data class DunePalette(
    val visualTheme: VisualTheme,
    val isLight: Boolean,
    val background: Color,
    val sheetBackground: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceVariant: Color,
    val border: Color,
    val borderStrong: Color,
    val scrim: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val homeFooterText: Color,
    val timerCenterText: Color,
    val timerCenterMuted: Color,
    val timerFooterText: Color,
    val accent: Color,
    val onAccent: Color,
    val spiceDot: Color,
    val danger: Color,
    val iconButtonBg: Color,
    val iconButtonBorder: Color,
    val iconButtonTint: Color,
    val progressTrack: Color,
    val progressActive: Color
)

private val DesertHorizonLightPalette = DunePalette(
    visualTheme = VisualTheme.DESERT_HORIZON,
    isLight = true,
    background = Color(0xFFEEDBB9),
    sheetBackground = Color(0xFFF5E8D2),
    surface = Color(0xFFEAD8BA),
    surfaceElevated = Color(0xFFDFC8A2),
    surfaceVariant = Color(0xFFD2B68B),
    border = Color(0x291C1108),
    borderStrong = Color(0x471C1108),
    scrim = Color(0x991C1108),
    textPrimary = Color(0xFF1C1108),
    textSecondary = Color(0xFF5E4029),
    textMuted = Color(0xFF7A5638),
    homeFooterText = Color(0xFFF6ECDA),
    timerCenterText = Color(0xFF1C1108),
    timerCenterMuted = Color(0xFF5E4029),
    timerFooterText = Color(0xFFF6ECDA),
    accent = Color(0xFF1C1108),
    onAccent = Color(0xFFF5E4C8),
    spiceDot = Color(0xFFE84A0C),
    danger = Color(0xFFC93514),
    iconButtonBg = Color(0x221C1108),
    iconButtonBorder = Color(0x2E1C1108),
    iconButtonTint = Color(0xFF1C1108),
    progressTrack = Color(0x291C1108),
    progressActive = Color(0xFFE84A0C)
)

private val DesertHorizonDarkPalette = DunePalette(
    visualTheme = VisualTheme.DESERT_HORIZON,
    isLight = false,
    background = Color(0xFF0D0906),
    sheetBackground = Color(0xFF17100B),
    surface = Color(0xFF1E140E),
    surfaceElevated = Color(0xFF281B12),
    surfaceVariant = Color(0xFF332318),
    border = Color(0x29F6ECDA),
    borderStrong = Color(0x45F6ECDA),
    scrim = Color(0xB8000000),
    textPrimary = Color(0xFFF6ECDA),
    textSecondary = Color(0xFFC2A27E),
    textMuted = Color(0xFF8F7254),
    homeFooterText = Color(0xFFF6ECDA),
    timerCenterText = Color(0xFFF6ECDA),
    timerCenterMuted = Color(0xFFC2A27E),
    timerFooterText = Color(0xFFF6ECDA),
    accent = Color(0xFFE84A0C),
    onAccent = Color(0xFF0A0604),
    spiceDot = Color(0xFFE84A0C),
    danger = Color(0xFFFF4D2E),
    iconButtonBg = Color(0x550D0906),
    iconButtonBorder = Color(0x33F6ECDA),
    iconButtonTint = Color(0xFFF6ECDA),
    progressTrack = Color(0x2BF6ECDA),
    progressActive = Color(0xFFE84A0C)
)

private val GiediPrimeDarkPalette = DunePalette(
    visualTheme = VisualTheme.GIEDI_PRIME,
    isLight = false,
    background = Color(0xFF060607),
    sheetBackground = Color(0xFF111114),
    surface = Color(0xFF16161A),
    surfaceElevated = Color(0xFF1F1F25),
    surfaceVariant = Color(0xFF2A2A32),
    border = Color(0x29F2F0EB),
    borderStrong = Color(0x45F2F0EB),
    scrim = Color(0xB8000000),
    textPrimary = Color(0xFFF2F0EB),
    textSecondary = Color(0xFF9E9B94),
    textMuted = Color(0xFF73706A),
    homeFooterText = Color(0xFFF2F0EB),
    timerCenterText = Color(0xFFF6F4EF),
    timerCenterMuted = Color(0xADF2F0EB),
    timerFooterText = Color(0xFFE6E4DE),
    accent = Color(0xFFF2F0EB),
    onAccent = Color(0xFF060607),
    spiceDot = Color(0xFFF2F0EB),
    danger = Color(0xFFFF3B30),
    iconButtonBg = Color(0x800A0A0D),
    iconButtonBorder = Color(0x33F2F0EB),
    iconButtonTint = Color(0xFFF2F0EB),
    progressTrack = Color(0x2BF2F0EB),
    progressActive = Color(0xFFFFFFFF)
)

private val GiediPrimeLightPalette = DunePalette(
    visualTheme = VisualTheme.GIEDI_PRIME,
    isLight = true,
    background = Color(0xFFEAE8E0),
    sheetBackground = Color(0xFFEFECE5),
    surface = Color(0xFFE3DFD6),
    surfaceElevated = Color(0xFFD7D2C8),
    surfaceVariant = Color(0xFFC9C3B8),
    border = Color(0x290B0B0C),
    borderStrong = Color(0x450B0B0C),
    scrim = Color(0x99000000),
    textPrimary = Color(0xFF0B0B0C),
    textSecondary = Color(0xFF4F4D48),
    textMuted = Color(0xFF6B6861),
    homeFooterText = Color(0xFFECEAE4),
    timerCenterText = Color(0xFFF6F4EF),
    timerCenterMuted = Color(0xADF2F0EB),
    timerFooterText = Color(0xFF0B0B0C),
    accent = Color(0xFF0B0B0C),
    onAccent = Color(0xFFECEAE4),
    spiceDot = Color(0xFF0B0B0C),
    danger = Color(0xFFC92A2A),
    iconButtonBg = Color(0x44FFFFFF),
    iconButtonBorder = Color(0x2E0B0B0C),
    iconButtonTint = Color(0xFF0B0B0C),
    progressTrack = Color(0x290B0B0C),
    progressActive = Color(0xFF0B0B0C)
)

fun resolveDunePalette(theme: VisualTheme, isLight: Boolean): DunePalette = when (theme) {
    VisualTheme.DESERT_HORIZON -> if (isLight) DesertHorizonLightPalette else DesertHorizonDarkPalette
    VisualTheme.GIEDI_PRIME -> if (isLight) GiediPrimeLightPalette else GiediPrimeDarkPalette
}

val LocalDunePalette = staticCompositionLocalOf {
    resolveDunePalette(VisualTheme.GIEDI_PRIME, isLight = false)
}

@Composable
fun PaceBlockTheme(
    visualTheme: VisualTheme = VisualTheme.DESERT_HORIZON,
    isLight: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = resolveDunePalette(visualTheme, isLight)
    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.surfaceElevated,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.spiceDot,
            onSecondary = palette.onAccent,
            secondaryContainer = palette.surfaceElevated,
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.textSecondary,
            onTertiary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.sheetBackground,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surfaceElevated,
            surfaceContainerHighest = palette.surfaceVariant,
            outline = palette.borderStrong,
            outlineVariant = palette.border,
            error = palette.danger,
            onError = palette.onAccent
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.surfaceElevated,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.spiceDot,
            onSecondary = palette.onAccent,
            secondaryContainer = palette.surfaceElevated,
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.textSecondary,
            onTertiary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.sheetBackground,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surfaceElevated,
            surfaceContainerHighest = palette.surfaceVariant,
            outline = palette.borderStrong,
            outlineVariant = palette.border,
            error = palette.danger,
            onError = Color(0xFFFFFFFF)
        )
    }

    CompositionLocalProvider(LocalDunePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PaceBlockTypography,
            content = content
        )
    }
}

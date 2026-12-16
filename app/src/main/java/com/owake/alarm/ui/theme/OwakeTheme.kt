package com.owake.alarm.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.theme.LocalCouiDarkTheme
import com.owake.alarm.data.AccentOption
import com.owake.alarm.data.AppSettings
import com.owake.alarm.data.ThemeMode
import com.owake.alarm.data.VisualEffectsLevel
import java.io.File

val LocalVisualEffectsLevel = compositionLocalOf { VisualEffectsLevel.FULL }

object OwakeColors {
    // Exact ColorOS 17 COUI surface tokens captured from OPPO CPH2797
    val DarkPage = Color(0xFF000000)
    val DarkCard = Color(0xFF1A1A1A)
    val DarkSheetCard = Color(0xFF242424)
    val DarkTextPrimary = Color(0xE6FFFFFF)
    val DarkTextSecondary = Color(0x8AFFFFFF)
    val DarkTextDisabled = Color(0x4DFFFFFF)
    val DarkDivider = Color(0x26FFFFFF)

    val LightPage = Color(0xFFF0F1F2)
    val LightCard = Color(0xFFFFFFFF)
    val LightSheetCard = Color(0xFFFFFFFF)
    val LightTextPrimary = Color(0xE6000000)
    val LightTextSecondary = Color(0x8A000000)
    val LightTextDisabled = Color(0x42000000)
    val LightDivider = Color(0x1F000000)

    // Calibrated to OPPO Clock's exact soft Monet rose (#DCAFAE) and clean COUI presets
    val AccentRoseDark = Color(0xFFDCAFAE)
    val AccentRoseLight = Color(0xFFD9A7A6)
    val AccentBlueDark = Color(0xFF3395FF)
    val AccentBlueLight = Color(0xFF0080FF)
    val AccentGreenDark = Color(0xFF2EC94A)
    val AccentGreenLight = Color(0xFF00BD13)
    val AccentAmberDark = Color(0xFFF59E42)
    val AccentAmberLight = Color(0xFFFF881A)

    val ErrorDark = Color(0xFFFF6C61)
    val ErrorLight = Color(0xFFDB382C)
    val SuccessDark = Color(0xFF34D399)
    val SuccessLight = Color(0xFF00A844)
}

/**
 * Loads the device's native One Sans / OPPO Sans variable system font cleanly from /system/fonts
 * (SysFont-Regular.ttf -> OPSans-En-Regular.ttf on OPPO/OnePlus ColorOS 17), falling back to
 * SansSerif on devices that do not ship it.
 */
@OptIn(ExperimentalTextApi::class)
val OneSansFontFamily: FontFamily by lazy {
    val candidates = listOf(
        "/system/fonts/SysFont-Regular.ttf",
        "/system/fonts/OPSans-En-Regular.ttf",
        "/system/fonts/SysSans-En-Regular.ttf",
    )
    val fontFile = candidates.map(::File).firstOrNull { it.exists() && it.canRead() }
    if (fontFile != null) {
        runCatching {
            FontFamily(
                Font(
                    file = fontFile,
                    weight = FontWeight.Light,
                    variationSettings = FontVariation.Settings(FontVariation.weight(300)),
                ),
                Font(
                    file = fontFile,
                    weight = FontWeight.Normal,
                    variationSettings = FontVariation.Settings(FontVariation.weight(400)),
                ),
                Font(
                    file = fontFile,
                    weight = FontWeight.Medium,
                    variationSettings = FontVariation.Settings(FontVariation.weight(500)),
                ),
                Font(
                    file = fontFile,
                    weight = FontWeight.SemiBold,
                    variationSettings = FontVariation.Settings(FontVariation.weight(600)),
                ),
                Font(
                    file = fontFile,
                    weight = FontWeight.Bold,
                    variationSettings = FontVariation.Settings(FontVariation.weight(700)),
                ),
            )
        }.getOrElse { FontFamily.SansSerif }
    } else {
        FontFamily.SansSerif
    }
}

val OwakeTypography: Typography by lazy {
    val family = OneSansFontFamily
    Typography(
        displayLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Light, fontSize = 56.sp, lineHeight = 62.sp, letterSpacing = (-1.2).sp),
        displayMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 42.sp, lineHeight = 48.sp, letterSpacing = (-0.8).sp),
        headlineLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
        headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.2).sp),
        headlineSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
        titleSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 17.sp),
        labelLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
        labelMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
    )
}

@Composable
fun resolveIsDark(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun OwakeTheme(
    settings: AppSettings,
    forceDark: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val isDark = forceDark ?: resolveIsDark(settings.themeMode)
    val context = LocalContext.current

    val baseScheme: ColorScheme = when {
        settings.accentOption == AccentOption.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) {
                val dyn = dynamicDarkColorScheme(context)
                val onPri = if (dyn.primary.luminance() > 0.65f) Color(0xE6000000) else Color.White
                // Preserve Android's native Monet dark primary (~#DCAFAE pastel rose on OPPO Clock)
                dyn.copy(
                    onPrimary = onPri,
                    inversePrimary = dyn.primary,
                )
            } else {
                val dyn = dynamicLightColorScheme(context)
                // Android Light primary is tone 40 (dark); lift toward primaryContainer to match
                // OPPO ColorOS 17's soft pastel Monet accent in Light Mode (#DCAFAE on Clock)
                val colorOsPastelPrimary = lerp(dyn.primary, dyn.primaryContainer, 0.56f)
                val onPri = if (colorOsPastelPrimary.luminance() > 0.65f) Color(0xE6000000) else Color.White
                dyn.copy(
                    primary = colorOsPastelPrimary,
                    onPrimary = onPri,
                    inversePrimary = colorOsPastelPrimary,
                )
            }
        }
        else -> {
            val accent = if (settings.accentOption == AccentOption.CUSTOM) {
                Color(settings.customAccentArgb.toInt())
            } else {
                if (isDark) OwakeColors.AccentRoseDark else OwakeColors.AccentRoseLight
            }
            val onPri = if (accent.luminance() > 0.65f) Color(0xE6000000) else Color.White
            if (isDark) {
                darkColorScheme(
                    primary = accent,
                    onPrimary = onPri,
                    inversePrimary = accent,
                    secondary = accent,
                    tertiary = accent,
                )
            } else {
                lightColorScheme(
                    primary = accent,
                    onPrimary = onPri,
                    inversePrimary = accent,
                    secondary = accent,
                    tertiary = accent,
                )
            }
        }
    }

    val colorScheme = if (isDark) {
        baseScheme.copy(
            background = OwakeColors.DarkPage,
            surface = OwakeColors.DarkPage,
            surfaceBright = OwakeColors.DarkCard,
            surfaceContainer = OwakeColors.DarkCard,
            surfaceContainerLow = OwakeColors.DarkCard,
            surfaceContainerHigh = OwakeColors.DarkSheetCard,
            onBackground = OwakeColors.DarkTextPrimary,
            onSurface = OwakeColors.DarkTextPrimary,
            onSurfaceVariant = OwakeColors.DarkTextSecondary,
            outlineVariant = OwakeColors.DarkDivider,
            error = OwakeColors.ErrorDark,
        )
    } else {
        baseScheme.copy(
            background = OwakeColors.LightPage,
            surface = OwakeColors.LightPage,
            surfaceBright = OwakeColors.LightCard,
            surfaceContainer = OwakeColors.LightCard,
            surfaceContainerLow = OwakeColors.LightCard,
            surfaceContainerHigh = OwakeColors.LightSheetCard,
            onBackground = OwakeColors.LightTextPrimary,
            onSurface = OwakeColors.LightTextPrimary,
            onSurfaceVariant = OwakeColors.LightTextSecondary,
            outlineVariant = OwakeColors.LightDivider,
            error = OwakeColors.ErrorLight,
        )
    }

    val contourGlow = settings.visualEffects != VisualEffectsLevel.OFF

    MaterialTheme(
        colorScheme = colorScheme,
        typography = OwakeTypography,
    ) {
        CompositionLocalProvider(
            LocalCouiDarkTheme provides isDark,
            LocalCouiContourGlowEnabled provides contourGlow,
            LocalVisualEffectsLevel provides settings.visualEffects,
        ) {
            content()
        }
    }
}

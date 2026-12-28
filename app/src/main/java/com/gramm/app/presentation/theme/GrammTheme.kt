package com.gramm.app.presentation.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gramm.app.data.local.entity.ThemeSettingsEntity
import com.gramm.app.domain.model.*
import com.gramm.app.presentation.motion.GrammMotion

object GrammFontScale {
    const val MIN_SCALE = 0.90f
    const val DEFAULT_SCALE = 1.00f
    const val MAX_SCALE = 1.40f
    const val MAX_COMBINED_WITH_SYSTEM = 1.65f
    val PRESET_STEPS = listOf(0.90f, 1.00f, 1.10f, 1.20f, 1.30f, 1.40f)

    /**
     * Blends Gramm's in-app text scale with Android's system accessibility fontScale
     * so users can use both without runaway double-scaling or clipped layouts.
     */
    fun computeEffectiveMultiplier(appFontScale: Float, systemFontScale: Float): Float {
        val clampedApp = appFontScale.coerceIn(MIN_SCALE, MAX_SCALE)
        val safeSystem = systemFontScale.coerceAtLeast(0.85f)
        val combined = clampedApp * safeSystem
        return if (combined > MAX_COMBINED_WITH_SYSTEM) {
            (MAX_COMBINED_WITH_SYSTEM / safeSystem).coerceIn(MIN_SCALE, MAX_SCALE)
        } else {
            clampedApp
        }
    }
}

/**
 * Pure, testable palette resolver used by GrammTheme to guarantee crisp contrast
 * across every ThemePreset (including SILVER) in Light, Dark, and OLED modes.
 */
object GrammThemePaletteResolver {
    fun buildColorScheme(
        preset: ThemePreset,
        useDark: Boolean,
        isOled: Boolean,
        highContrast: Boolean,
        customBackgroundHex: Long? = null,
        customSurfaceHex: Long? = null
    ): ColorScheme {
        return if (useDark) {
            val primary = Color(preset.primaryHex)
            val secondary = Color(preset.secondaryHex)
            val bg = when {
                isOled -> Color.Black
                customBackgroundHex != null -> Color(customBackgroundHex)
                else -> Color(preset.darkBgHex)
            }
            val surface = when {
                isOled -> Color(0xFF0E1015)
                customSurfaceHex != null -> Color(customSurfaceHex)
                else -> Color(preset.darkSurfaceHex)
            }
            val surfaceVariant = if (isOled) {
                Color(0xFF191D26)
            } else {
                lerp(surface, Color.White, 0.085f)
            }
            val outlineBase = Color(preset.darkOutlineHex)
            val outline = if (highContrast) lerp(outlineBase, Color.White, 0.28f) else outlineBase
            val onPrimary = if (primary.luminance() > 0.36f) Color(0xFF0E1117) else Color(0xFFF6F8FA)
            val onSecondary = if (secondary.luminance() > 0.36f) Color(0xFF0E1117) else Color(0xFFF6F8FA)

            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primary.copy(alpha = 0.22f),
                onPrimaryContainer = lerp(primary, Color.White, 0.72f),
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondary.copy(alpha = 0.22f),
                onSecondaryContainer = lerp(secondary, Color.White, 0.72f),
                tertiary = Color(0xFFC8A36A),
                onTertiary = Color(0xFF14110B),
                background = bg,
                onBackground = if (highContrast) Color.White else Color(0xFFF0F3F7),
                surface = surface,
                onSurface = if (highContrast) Color.White else Color(0xFFF0F3F7),
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = if (highContrast) Color(0xFFD6DCE6) else Color(0xFFA6B0BF),
                outline = outline,
                outlineVariant = lerp(surface, outline, 0.55f),
                error = Color(0xFFE5737B),
                onError = Color(0xFF1A0A0C),
                errorContainer = Color(0xFF3E1E23),
                onErrorContainer = Color(0xFFF8C6CB)
            )
        } else {
            val primary = Color(preset.lightPrimaryHex)
            val secondary = Color(preset.lightSecondaryHex)
            val bg = customBackgroundHex?.let { Color(it) } ?: Color(preset.lightBgHex)
            val surface = customSurfaceHex?.let { Color(it) } ?: Color(preset.lightSurfaceHex)
            val surfaceVariant = lerp(bg, Color(0xFF1A202C), 0.065f)
            val outlineBase = Color(preset.lightOutlineHex)
            val outline = if (highContrast) lerp(outlineBase, Color.Black, 0.42f) else outlineBase
            val onPrimary = if (primary.luminance() > 0.52f) Color(0xFF111419) else Color.White
            val onSecondary = if (secondary.luminance() > 0.52f) Color(0xFF111419) else Color.White

            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primary.copy(alpha = 0.13f),
                onPrimaryContainer = lerp(primary, Color.Black, 0.35f),
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondary.copy(alpha = 0.13f),
                onSecondaryContainer = lerp(secondary, Color.Black, 0.35f),
                tertiary = Color(0xFF96703B),
                onTertiary = Color.White,
                background = bg,
                onBackground = if (highContrast) Color.Black else Color(0xFF141820),
                surface = surface,
                onSurface = if (highContrast) Color.Black else Color(0xFF141820),
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = if (highContrast) Color(0xFF232934) else Color(0xFF4B5565),
                outline = outline,
                outlineVariant = lerp(bg, outline, 0.50f),
                error = Color(0xFFC04250),
                onError = Color.White,
                errorContainer = Color(0xFFFCE8EA),
                onErrorContainer = Color(0xFF6B1E27)
            )
        }
    }
}

data class GrammDesignTokens(
    val cornerRadius: Dp = 20.dp,
    val cardPadding: Dp = 16.dp,
    val sectionSpacing: Dp = 12.dp,
    val elementScale: Float = 1.0f,
    val chartStyle: ChartStyle = ChartStyle.RING,
    val indicatorStyle: IndicatorStyle = IndicatorStyle.ARC,
    val isDark: Boolean = true,
    val isOled: Boolean = false,
    val proteinColor: Color = Color(0xFF94A3B8),
    val fatColor: Color = Color(0xFFC29B62),
    val carbsColor: Color = Color(0xFF6488B8),
    val fiberColor: Color = Color(0xFF6FA88D),
    val waterColor: Color = Color(0xFF5698B8),
    val saltColor: Color = Color(0xFFB58E7A),
    val navDockSurface: Color = Color(0xFF1A1E26),
    val navDockBorder: Color = Color(0xFF2B313C),
    val elevatedSurface: Color = Color(0xFF1E222B)
)

val LocalGrammDesignTokens = staticCompositionLocalOf { GrammDesignTokens() }

@Composable
fun GrammTheme(
    settings: ThemeSettingsEntity,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.OLED -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val isOled = settings.themeMode == ThemeMode.OLED
    val context = LocalContext.current
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val systemFontScale = LocalDensity.current.fontScale
    val highContrast = settings.contrastMode == ContrastMode.HIGH

    val targetColorScheme = when {
        settings.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isOled) {
                base.copy(
                    background = Color.Black,
                    surface = Color(0xFF0E1015),
                    surfaceVariant = Color(0xFF191D26),
                    surfaceContainer = Color(0xFF101319)
                )
            } else base
        }
        else -> GrammThemePaletteResolver.buildColorScheme(
            preset = settings.preset,
            useDark = useDark,
            isOled = isOled,
            highContrast = highContrast,
            customBackgroundHex = settings.customBackgroundHex,
            customSurfaceHex = settings.customSurfaceHex
        )
    }

    val colorSpec = GrammMotion.tweenStandard<Color>(GrammMotion.DURATION_MEDIUM, reducedMotion)
    val animPrimary by animateColorAsState(targetColorScheme.primary, colorSpec, label = "primary")
    val animOnPrimary by animateColorAsState(targetColorScheme.onPrimary, colorSpec, label = "onPrimary")
    val animBg by animateColorAsState(targetColorScheme.background, colorSpec, label = "bg")
    val animSurface by animateColorAsState(targetColorScheme.surface, colorSpec, label = "surface")
    val animSurfaceVariant by animateColorAsState(targetColorScheme.surfaceVariant, colorSpec, label = "surfaceVariant")
    val animOutline by animateColorAsState(targetColorScheme.outline, colorSpec, label = "outline")

    val colorScheme = targetColorScheme.copy(
        primary = animPrimary,
        onPrimary = animOnPrimary,
        background = animBg,
        surface = animSurface,
        surfaceVariant = animSurfaceVariant,
        outline = animOutline
    )

    val radius = settings.cornerRadiusDp.coerceIn(8, 28).dp
    val cardPad = when (settings.densityMode) {
        DensityMode.COMPACT -> 12.dp
        DensityMode.COMFORTABLE -> 15.dp
        DensityMode.SPACIOUS -> 19.dp
    }
    val spacing = when (settings.densityMode) {
        DensityMode.COMPACT -> 9.dp
        DensityMode.COMFORTABLE -> 12.dp
        DensityMode.SPACIOUS -> 16.dp
    }
    val targetFontScale = GrammFontScale.computeEffectiveMultiplier(settings.elementScale, systemFontScale)
    val scale by animateFloatAsState(
        targetValue = targetFontScale,
        animationSpec = GrammMotion.tweenStandard(GrammMotion.DURATION_FAST, reducedMotion),
        label = "font_scale"
    )

    val typography = Typography(
        displaySmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = (30f * scale).sp,
            lineHeight = (36f * scale).sp,
            letterSpacing = (-0.6).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (23f * scale).sp,
            lineHeight = (29f * scale).sp,
            letterSpacing = (-0.35).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20f * scale).sp,
            lineHeight = (26f * scale).sp,
            letterSpacing = (-0.25).sp
        ),
        titleLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18.5f * scale).sp,
            lineHeight = (24f * scale).sp,
            letterSpacing = (-0.2).sp
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15.5f * scale).sp,
            lineHeight = (21f * scale).sp
        ),
        titleSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * scale).sp,
            lineHeight = (19f * scale).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * scale).sp,
            lineHeight = (21f * scale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * scale).sp,
            lineHeight = (19f * scale).sp
        ),
        bodySmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = (12f * scale).sp,
            lineHeight = (16.5f * scale).sp
        ),
        labelLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13f * scale).sp,
            lineHeight = (17.5f * scale).sp
        ),
        labelMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (12f * scale).sp,
            lineHeight = (16f * scale).sp
        ),
        labelSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * scale).sp,
            lineHeight = (14.5f * scale).sp,
            letterSpacing = 0.2.sp
        )
    )

    val shapes = Shapes(
        small = RoundedCornerShape((radius.value * 0.55f).dp),
        medium = RoundedCornerShape(radius),
        large = RoundedCornerShape((radius.value * 1.25f).coerceAtMost(32f).dp)
    )

    val tokens = GrammDesignTokens(
        cornerRadius = radius,
        cardPadding = cardPad,
        sectionSpacing = spacing,
        elementScale = settings.elementScale.coerceIn(GrammFontScale.MIN_SCALE, GrammFontScale.MAX_SCALE),
        chartStyle = settings.chartStyle,
        indicatorStyle = settings.indicatorStyle,
        isDark = useDark,
        isOled = isOled,
        proteinColor = if (useDark) Color(0xFFB6C3D6) else Color(0xFF3A4961),
        fatColor = if (useDark) Color(0xFFCAA56C) else Color(0xFF997034),
        carbsColor = if (useDark) Color(0xFF7298C9) else Color(0xFF386091),
        fiberColor = if (useDark) Color(0xFF73B092) else Color(0xFF2E7555),
        waterColor = if (useDark) Color(0xFF62A7C7) else Color(0xFF287294),
        saltColor = if (useDark) Color(0xFFC79583) else Color(0xFF99604C),
        navDockSurface = if (useDark) {
            if (isOled) Color(0xF012151D) else lerp(colorScheme.surface, Color.White, 0.08f).copy(alpha = 0.95f)
        } else {
            Color(0xF7FFFFFF)
        },
        navDockBorder = if (useDark) colorScheme.outline else colorScheme.outline,
        elevatedSurface = if (useDark) lerp(colorScheme.surface, Color.White, 0.05f) else colorScheme.surface
    )

    CompositionLocalProvider(LocalGrammDesignTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}

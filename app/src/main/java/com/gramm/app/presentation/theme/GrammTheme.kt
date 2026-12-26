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

    val rawPrimary = Color(settings.primaryColorHex)
    val rawSecondary = Color(settings.secondaryColorHex)
    val highContrast = settings.contrastMode == ContrastMode.HIGH

    val onPrimaryDark = if (rawPrimary.luminance() > 0.42f) Color(0xFF0E1116) else Color(0xFFF6F7F9)
    val onPrimaryLight = if (rawPrimary.luminance() > 0.55f) Color(0xFF111419) else Color(0xFFFFFFFF)
    val onSecondaryDark = if (rawSecondary.luminance() > 0.42f) Color(0xFF0E1116) else Color(0xFFF6F7F9)
    val onSecondaryLight = if (rawSecondary.luminance() > 0.55f) Color(0xFF111419) else Color(0xFFFFFFFF)

    val targetColorScheme = when {
        settings.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isOled) {
                base.copy(
                    background = Color.Black,
                    surface = Color(0xFF0B0C0F),
                    surfaceVariant = Color(0xFF14161B),
                    surfaceContainer = Color(0xFF0D0F13)
                )
            } else base
        }
        useDark -> {
            val bg = when {
                isOled -> Color.Black
                settings.customBackgroundHex != null -> Color(settings.customBackgroundHex)
                else -> Color(settings.preset.darkBgHex)
            }
            val surface = when {
                isOled -> Color(0xFF0C0E12)
                settings.customSurfaceHex != null -> Color(settings.customSurfaceHex)
                else -> lerp(bg, Color.White, 0.055f)
            }
            val surfaceVariant = if (isOled) Color(0xFF161920) else lerp(bg, Color.White, 0.105f)
            darkColorScheme(
                primary = rawPrimary,
                onPrimary = onPrimaryDark,
                primaryContainer = rawPrimary.copy(alpha = 0.20f),
                onPrimaryContainer = lerp(rawPrimary, Color.White, 0.72f),
                secondary = rawSecondary,
                onSecondary = onSecondaryDark,
                secondaryContainer = rawSecondary.copy(alpha = 0.20f),
                onSecondaryContainer = lerp(rawSecondary, Color.White, 0.72f),
                tertiary = Color(0xFFC29B62),
                onTertiary = Color(0xFF14110B),
                background = bg,
                onBackground = if (highContrast) Color.White else Color(0xFFECEFF4),
                surface = surface,
                onSurface = if (highContrast) Color.White else Color(0xFFECEFF4),
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = if (highContrast) Color(0xFFD2D8E2) else Color(0xFF9AA3B2),
                outline = if (highContrast) Color(0xFF5A6577) else Color(0xFF2D333E),
                outlineVariant = Color(0xFF20252E),
                error = Color(0xFFE06C75),
                onError = Color(0xFF1A0A0C),
                errorContainer = Color(0xFF3A1D21),
                onErrorContainer = Color(0xFFF6C2C7)
            )
        }
        else -> {
            val bg = settings.customBackgroundHex?.let { Color(it) } ?: Color(settings.preset.lightBgHex)
            val surface = settings.customSurfaceHex?.let { Color(it) } ?: Color(0xFFFFFFFF)
            val effectivePrimary = if (rawPrimary.luminance() > 0.65f) Color(0xFF2B3240) else rawPrimary
            val effectiveSecondary = if (rawSecondary.luminance() > 0.65f) Color(0xFF4B5568) else rawSecondary
            lightColorScheme(
                primary = effectivePrimary,
                onPrimary = if (effectivePrimary.luminance() > 0.55f) Color(0xFF111419) else Color.White,
                primaryContainer = effectivePrimary.copy(alpha = 0.12f),
                onPrimaryContainer = lerp(effectivePrimary, Color.Black, 0.42f),
                secondary = effectiveSecondary,
                onSecondary = if (effectiveSecondary.luminance() > 0.55f) Color(0xFF111419) else Color.White,
                secondaryContainer = effectiveSecondary.copy(alpha = 0.12f),
                onSecondaryContainer = lerp(effectiveSecondary, Color.Black, 0.42f),
                tertiary = Color(0xFF9A7440),
                onTertiary = Color.White,
                background = bg,
                onBackground = if (highContrast) Color.Black else Color(0xFF13161C),
                surface = surface,
                onSurface = if (highContrast) Color.Black else Color(0xFF13161C),
                surfaceVariant = lerp(bg, Color.Black, 0.045f),
                onSurfaceVariant = if (highContrast) Color(0xFF272D38) else Color(0xFF565E6D),
                outline = if (highContrast) Color(0xFF5B6373) else Color(0xFFD5DAE3),
                outlineVariant = Color(0xFFE7EAF0),
                error = Color(0xFFC04854),
                onError = Color.White,
                errorContainer = Color(0xFFFCE8EA),
                onErrorContainer = Color(0xFF6B1E27)
            )
        }
    }

    val colorSpec = GrammMotion.tweenStandard<Color>(GrammMotion.DURATION_MEDIUM, reducedMotion)
    val animPrimary by animateColorAsState(targetColorScheme.primary, colorSpec, label = "primary")
    val animBg by animateColorAsState(targetColorScheme.background, colorSpec, label = "bg")
    val animSurface by animateColorAsState(targetColorScheme.surface, colorSpec, label = "surface")

    val colorScheme = targetColorScheme.copy(
        primary = animPrimary,
        background = animBg,
        surface = animSurface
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
        proteinColor = if (useDark) Color(0xFFB4C0D3) else Color(0xFF3E4C63),
        fatColor = if (useDark) Color(0xFFC8A36A) else Color(0xFF9F773B),
        carbsColor = if (useDark) Color(0xFF6D93C4) else Color(0xFF3D6596),
        waterColor = if (useDark) Color(0xFF5FA3C2) else Color(0xFF2D7696),
        saltColor = if (useDark) Color(0xFFC49280) else Color(0xFF9C6450),
        navDockSurface = if (useDark) {
            if (isOled) Color(0xEE11141B) else lerp(colorScheme.surface, Color.White, 0.08f).copy(alpha = 0.94f)
        } else {
            Color(0xF5FFFFFF)
        },
        navDockBorder = if (useDark) Color(0xFF313846) else Color(0xFFD5DCE7),
        elevatedSurface = if (useDark) lerp(colorScheme.surface, Color.White, 0.045f) else colorScheme.surface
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

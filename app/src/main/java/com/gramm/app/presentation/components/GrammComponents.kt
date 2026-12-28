package com.gramm.app.presentation.components
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.border

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import com.gramm.app.core.icon.AppIconVariant
import com.gramm.app.core.icon.AppIconManager
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gramm.app.R
import com.gramm.app.domain.model.IndicatorStyle
import com.gramm.app.presentation.motion.GrammMotion
import com.gramm.app.presentation.motion.grammPressScale
import com.gramm.app.presentation.theme.LocalGrammDesignTokens

@Composable
fun GrammSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalGrammDesignTokens.current
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val shape = RoundedCornerShape(tokens.cornerRadius)
    val border = BorderStroke(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = if (tokens.isOled) 0.52f else 0.36f)
    )
    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = modifier
                .fillMaxWidth()
                .grammPressScale(interactionSource, reducedMotion, pressedScale = 0.982f),
            shape = shape,
            color = MaterialTheme.colorScheme.surface,
            border = border
        ) {
            Column(modifier = Modifier.padding(tokens.cardPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = MaterialTheme.colorScheme.surface,
            border = border
        ) {
            Column(modifier = Modifier.padding(tokens.cardPadding), content = content)
        }
    }
}

/**
 * Gramm dynamic brand mark synced with the user's selected AppIconVariant.
 * Uses the exact adaptive background & foreground vector drawables as a single source of truth.
 */
@Composable
fun GrammBrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    selectedIcon: AppIconVariant = AppIconVariant.GRAPHITE,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val bgRes = AppIconManager.backgroundDrawableRes(selectedIcon)
    val fgRes = AppIconManager.foregroundDrawableRes(selectedIcon)
    val cornerRadius = (size.value * 0.28f).dp
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.50f),
                shape = RoundedCornerShape(cornerRadius)
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = bgRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )
        Image(
            painter = painterResource(id = fgRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )
    }
}

data class GrammNavItem(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
)

/**
 * Gramm 4.0 Sleek Floating Capsule Navigation Bar.
 * Compact height, lightweight translucent dock, smooth sliding spring pill indicator,
 * generous touch targets, and clean Android gesture bar clearance.
 */
@Composable
fun GrammFloatingNavBar(
    items: List<GrammNavItem>,
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGrammDesignTokens.current
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val selectedIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (tokens.isDark) 8.dp else 6.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color.Black.copy(alpha = 0.25f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                ),
            shape = RoundedCornerShape(26.dp),
            color = tokens.navDockSurface,
            border = BorderStroke(0.75.dp, tokens.navDockBorder)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = 5.dp)
            ) {
                val count = items.size.coerceAtLeast(1)
                val slotWidth = maxWidth / count
                val indicatorOffset by animateDpAsState(
                    targetValue = slotWidth * selectedIndex,
                    animationSpec = GrammMotion.springTabPill(reducedMotion),
                    label = "nav_pill_offset"
                )

                // Smooth sliding active pill behind the selected tab
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .height(48.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.17f else 0.13f))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { _, item ->
                        val isSelected = currentRoute == item.route
                        val label = stringResource(item.labelRes)
                        val interactionSource = remember { MutableInteractionSource() }

                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = GrammMotion.tweenStandard(GrammMotion.DURATION_FAST, reducedMotion),
                            label = "nav_fg_${item.route}"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.07f else 0.94f,
                            animationSpec = GrammMotion.springSnappy(reducedMotion),
                            label = "nav_scale_${item.route}"
                        )
                        val itemAlpha by animateFloatAsState(
                            targetValue = if (isSelected) 1f else 0.72f,
                            animationSpec = GrammMotion.tweenStandard(GrammMotion.DURATION_FAST, reducedMotion),
                            label = "nav_alpha_${item.route}"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(21.dp))
                                .grammPressScale(interactionSource, reducedMotion, pressedScale = 0.94f)
                                .semantics {
                                    this.selected = isSelected
                                    this.contentDescription = label
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onSelect(item.route) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .alpha(itemAlpha)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .scale(iconScale)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GrammStatusBanner(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = GrammMotion.rememberReducedMotion()
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = GrammMotion.bannerEnter(reducedMotion),
        exit = GrammMotion.bannerExit(reducedMotion),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
            }
        }
    }
}

/**
 * Full 4-style Calorie Indicator respecting tokens.indicatorStyle (RING, ARC, LINEAR, MINIMAL)
 * with smooth AnimatedContent transitions when the user switches styles in Settings.
 */
@Composable
fun GrammCalorieIndicator(
    consumed: Int,
    goal: Int,
    consumedLabel: String,
    remainingLabel: String,
    overLabel: String,
    unitLabel: String,
    modifier: Modifier = Modifier,
    styleOverride: IndicatorStyle? = null
) {
    val tokens = LocalGrammDesignTokens.current
    val activeStyle = styleOverride ?: tokens.indicatorStyle
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val safeGoal = goal.coerceAtLeast(1)
    val rawRatio = consumed.toFloat() / safeGoal.toFloat()

    val animatedRatio by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_COUNTER, reducedMotion),
        label = "cal_progress"
    )
    val animatedConsumed by animateIntAsState(
        targetValue = consumed,
        animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_COUNTER, reducedMotion),
        label = "cal_consumed"
    )
    val isOver = consumed > safeGoal
    val diff = kotlin.math.abs(safeGoal - consumed)
    val animatedDiff by animateIntAsState(
        targetValue = diff,
        animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_COUNTER, reducedMotion),
        label = "cal_diff"
    )

    val activeColor = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val goalLabel = stringResource(R.string.dashboard_goal)
    val progressLabel = stringResource(R.string.dashboard_progress)

    AnimatedContent(
        targetState = activeStyle,
        transitionSpec = { GrammMotion.cardEnter(reducedMotion) togetherWith GrammMotion.cardExit(reducedMotion) },
        modifier = modifier.fillMaxWidth(),
        label = "calorie_indicator_style"
    ) { style ->
        when (style) {
            IndicatorStyle.RING -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier.size(126.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                            val strokeW = 11.dp.toPx()
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = activeColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedRatio,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${(rawRatio * 100).toInt()}%",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = activeColor
                            )
                            Text(
                                text = "$animatedConsumed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        StatLine(if (isOver) overLabel else remainingLabel, "$animatedDiff $unitLabel")
                        StatLine(consumedLabel, "$animatedConsumed $unitLabel")
                        StatLine(goalLabel, "$safeGoal $unitLabel")
                    }
                }
            }
            IndicatorStyle.ARC -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier.size(128.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(7.dp)) {
                            val strokeW = 11.dp.toPx()
                            drawArc(
                                color = trackColor,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = activeColor,
                                startAngle = 135f,
                                sweepAngle = 270f * animatedRatio,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$animatedDiff",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = activeColor
                            )
                            Text(
                                text = if (isOver) overLabel else remainingLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        StatLine(consumedLabel, "$animatedConsumed $unitLabel")
                        StatLine(goalLabel, "$safeGoal $unitLabel")
                        StatLine(progressLabel, "${(rawRatio * 100).toInt()}%")
                    }
                }
            }
            IndicatorStyle.LINEAR -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("$animatedConsumed", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("$consumedLabel / $safeGoal $unitLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("$animatedDiff $unitLabel", style = MaterialTheme.typography.titleLarge, color = activeColor)
                            Text(if (isOver) overLabel else remainingLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { animatedRatio },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp)),
                        color = activeColor,
                        trackColor = trackColor,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
            IndicatorStyle.MINIMAL -> {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("$animatedConsumed / $safeGoal $unitLabel", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "${if (isOver) overLabel else remainingLabel}: $animatedDiff $unitLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = activeColor
                            )
                        }
                        Text(
                            "${(rawRatio * 100).toInt()}%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = activeColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animatedRatio },
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        color = activeColor,
                        trackColor = trackColor.copy(alpha = 0.6f),
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * Adaptive Macro / Nutrient Indicator that responds globally to tokens.indicatorStyle.
 */
@Composable
fun GrammMacroBar(
    label: String,
    currentGrams: Int,
    targetGrams: Int,
    color: Color,
    unitLabel: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGrammDesignTokens.current
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val safeTarget = targetGrams.coerceAtLeast(1)
    val progress by animateFloatAsState(
        targetValue = (currentGrams.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f),
        animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_SLOW, reducedMotion),
        label = "macro_bar"
    )
    val animatedCurrent by animateIntAsState(
        targetValue = currentGrams,
        animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_SLOW, reducedMotion),
        label = "macro_val"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val pct = ((currentGrams * 100f) / safeTarget).toInt()

    when (tokens.indicatorStyle) {
        IndicatorStyle.RING, IndicatorStyle.ARC -> {
            val isFullRing = tokens.indicatorStyle == IndicatorStyle.RING
            Row(
                modifier = modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
                        val sw = 4.dp.toPx()
                        val startA = if (isFullRing) -90f else 135f
                        val sweepA = if (isFullRing) 360f else 270f
                        drawArc(trackColor, startA, sweepA, false, style = Stroke(sw, cap = StrokeCap.Round))
                        drawArc(color, startA, sweepA * progress, false, style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Text(
                        "${pct.coerceAtMost(999)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                        maxLines = 1
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "$animatedCurrent / $safeTarget $unitLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        IndicatorStyle.LINEAR -> {
            Column(modifier = modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "$animatedCurrent / $safeTarget $unitLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = color,
                    trackColor = trackColor,
                    strokeCap = StrokeCap.Round
                )
            }
        }
        IndicatorStyle.MINIMAL -> {
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text(
                        "$animatedCurrent/$safeTarget $unitLabel • $pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = color
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                    color = color,
                    trackColor = trackColor.copy(alpha = 0.55f),
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Adaptive Fluid Progress Indicator for HydrationScreen that respects all 4 IndicatorStyles
 * while preserving the visual separation between pure water and other beverages.
 */
@Composable
fun GrammFluidProgressIndicator(
    waterShare: Float,
    totalShare: Float,
    pct: Int,
    formattedEffective: String,
    formattedGoal: String,
    waterLabel: String,
    otherLabel: String,
    goalLabel: String,
    adjustGoalLabel: String,
    onAdjustGoal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGrammDesignTokens.current
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val waterColor = tokens.waterColor
    val otherColor = MaterialTheme.colorScheme.secondary

    val animWater by animateFloatAsState(
        targetValue = waterShare.coerceIn(0f, 1f),
        animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_SLOW, reducedMotion),
        label = "fluid_water_arc"
    )
    val animTotal by animateFloatAsState(
        targetValue = totalShare.coerceIn(0f, 1f),
        animationSpec = GrammMotion.tweenDecelerate(GrammMotion.DURATION_SLOW, reducedMotion),
        label = "fluid_total_arc"
    )

    AnimatedContent(
        targetState = tokens.indicatorStyle,
        transitionSpec = { GrammMotion.cardEnter(reducedMotion) togetherWith GrammMotion.cardExit(reducedMotion) },
        modifier = modifier.fillMaxWidth(),
        label = "fluid_indicator_style"
    ) { style ->
        when (style) {
            IndicatorStyle.RING, IndicatorStyle.ARC -> {
                val isFullRing = style == IndicatorStyle.RING
                val startA = if (isFullRing) -90f else 140f
                val sweepA = if (isFullRing) 360f else 260f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokePx = 11.dp.toPx()
                            val inset = strokePx / 2f
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            val topLeft = Offset(inset, inset)
                            drawArc(trackColor, startA, sweepA, false, topLeft, arcSize, style = Stroke(strokePx, cap = StrokeCap.Round))
                            if (animTotal > 0.005f) {
                                drawArc(otherColor, startA, sweepA * animTotal, false, topLeft, arcSize, style = Stroke(strokePx, cap = StrokeCap.Round))
                            }
                            if (animWater > 0.005f) {
                                drawArc(waterColor, startA, sweepA * animWater, false, topLeft, arcSize, style = Stroke(strokePx, cap = StrokeCap.Round))
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$pct%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = waterColor)
                            Text(formattedEffective, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(goalLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formattedGoal, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(waterLabel, style = MaterialTheme.typography.bodySmall, color = waterColor)
                        Text(otherLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = onAdjustGoal, contentPadding = PaddingValues(0.dp)) {
                            Text(adjustGoalLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            IndicatorStyle.LINEAR -> {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(formattedEffective, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = waterColor)
                            Text("$goalLabel: $formattedGoal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("$pct%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = waterColor)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(trackColor)) {
                        Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(animTotal).clip(RoundedCornerShape(5.dp)).background(otherColor))
                        Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(animWater).clip(RoundedCornerShape(5.dp)).background(waterColor))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(waterLabel, style = MaterialTheme.typography.bodySmall, color = waterColor)
                            Text(otherLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = onAdjustGoal, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            Text(adjustGoalLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            IndicatorStyle.MINIMAL -> {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("$formattedEffective / $formattedGoal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("$waterLabel • $otherLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("$pct%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = waterColor)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(trackColor.copy(alpha = 0.55f))) {
                        Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(animTotal).background(otherColor))
                        Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(animWater).background(waterColor))
                    }
                    TextButton(onClick = onAdjustGoal, contentPadding = PaddingValues(0.dp)) {
                        Text(adjustGoalLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun GrammTrendChart(
    values: List<Double>,
    secondaryValues: List<Double>? = null,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier.fillMaxWidth().height(130.dp)
) {
    if (values.isEmpty()) return
    val allVals = values + secondaryValues.orEmpty()
    val minV = (allVals.minOrNull() ?: 0.0) - 0.5
    val maxV = (allVals.maxOrNull() ?: 1.0) + 0.5
    val span = (maxV - minV).coerceAtLeast(1.0)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier.padding(vertical = 8.dp, horizontal = 4.dp)) {
        val w = size.width
        val h = size.height

        for (i in 0..2) {
            val y = h * i / 2f
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }

        fun plot(series: List<Double>, color: Color, strokeWidth: Float, drawDots: Boolean) {
            if (series.size == 1) {
                val y = h - (((series[0] - minV) / span) * h).toFloat()
                drawCircle(color, radius = 4.dp.toPx(), center = Offset(w / 2f, y))
                return
            }
            val stepX = w / (series.size - 1).coerceAtLeast(1)
            val path = Path()
            series.forEachIndexed { idx, v ->
                val x = idx * stepX
                val y = h - (((v - minV) / span) * h).toFloat()
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                if (drawDots) {
                    drawCircle(color, radius = 3.dp.toPx(), center = Offset(x, y))
                }
            }
            drawPath(path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
        }

        plot(values, lineColor.copy(alpha = 0.55f), 2.dp.toPx(), true)
        if (!secondaryValues.isNullOrEmpty()) {
            plot(secondaryValues, secondaryColor, 3.dp.toPx(), false)
        }
    }
}


/**
 * Custom high-contrast Gramm toggle switch (Update 5.0).
 * Replaces Material 3 default Switch so ON and OFF states are unmistakable across
 * Dark, OLED, Light, High-Contrast, and Material You themes without appearing dim or broken.
 */
@Composable
fun GrammSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val reducedMotion = GrammMotion.rememberReducedMotion()
    val trackWidth = 52.dp
    val trackHeight = 30.dp
    val thumbSize = 22.dp
    val horizontalPadding = 4.dp

    val targetTrackColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        checked -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val targetBorderColor = when {
        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        checked -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.78f)
    }
    val targetThumbColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
        checked -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
    }

    val trackColor by animateColorAsState(
        targetValue = targetTrackColor,
        animationSpec = GrammMotion.tweenStandard(GrammMotion.DURATION_FAST, reducedMotion),
        label = "gramm_switch_track"
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = GrammMotion.tweenStandard(GrammMotion.DURATION_FAST, reducedMotion),
        label = "gramm_switch_border"
    )
    val thumbColor by animateColorAsState(
        targetValue = targetThumbColor,
        animationSpec = GrammMotion.tweenStandard(GrammMotion.DURATION_FAST, reducedMotion),
        label = "gramm_switch_thumb"
    )
    val thumbOffset by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (checked) trackWidth - thumbSize - horizontalPadding * 2 else 0.dp,
        animationSpec = GrammMotion.springSnappy(reducedMotion),
        label = "gramm_switch_offset"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .wrapContentWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .grammPressScale(interactionSource, reducedMotion = reducedMotion, pressedScale = 0.94f)
                .width(trackWidth)
                .height(trackHeight)
                .clip(CircleShape)
                .background(trackColor)
                .border(
                    width = if (isFocused) 2.dp else 1.5.dp,
                    color = if (isFocused) MaterialTheme.colorScheme.primary else borderColor,
                    shape = CircleShape
                )
                .padding(horizontal = horizontalPadding),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(thumbColor),
                contentAlignment = Alignment.Center
            ) {
                if (checked && enabled) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

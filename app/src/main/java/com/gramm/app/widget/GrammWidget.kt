package com.gramm.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.gramm.app.MainActivity
import com.gramm.app.R
import com.gramm.app.core.date.DateUtils
import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.domain.calculator.HydrationCalculator
import com.gramm.app.domain.calculator.HydrationLogItem
import kotlin.math.abs
import kotlin.math.roundToInt

data class WidgetDailySummary(
    val caloriesConsumed: Int,
    val caloriesGoal: Int,
    val proteinGrams: Int,
    val fatGrams: Int,
    val carbsGrams: Int,
    val waterMl: Int,
    val waterGoalMl: Int
)

class GrammWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = GrammDatabase.create(context)
        val today = DateUtils.todayEpochDay()
        val entries = db.diaryDao().getEntriesForDateOnce(today)
        val goals = db.profileAndSettingsDao().getGoalsOnce()
        val waters = db.hydrationAndBodyDao().getWaterForDateOnce(today)

        val hydration = HydrationCalculator.summarize(
            waters.map { HydrationLogItem(it.volumeMl, it.beverageType, it.customCoefficient) },
            goals?.waterGoalMl ?: 2100
        )

        val summary = WidgetDailySummary(
            caloriesConsumed = entries.sumOf { it.calories }.roundToInt(),
            caloriesGoal = goals?.targetCalories ?: 2000,
            proteinGrams = entries.sumOf { it.protein }.roundToInt(),
            fatGrams = entries.sumOf { it.fat }.roundToInt(),
            carbsGrams = entries.sumOf { it.carbs }.roundToInt(),
            waterMl = hydration.effectiveWaterMl,
            waterGoalMl = hydration.goalMl
        )

        provideContent {
            GrammWidgetContent(context, summary)
        }
    }
}

@Composable
private fun GrammWidgetContent(context: Context, s: WidgetDailySummary) {
    val diff = s.caloriesGoal - s.caloriesConsumed
    val statusText = if (diff >= 0) {
        context.getString(R.string.widget_remaining_fmt, diff)
    } else {
        context.getString(R.string.widget_over_fmt, abs(diff))
    }

    // Graphite dark luxury palette (zero bright green)
    val bgColor = ColorProvider(Color(0xFF15181E))
    val accent = ColorProvider(Color(0xFFC29B62))
    val waterAccent = ColorProvider(Color(0xFF6BA7C4))
    val textPrimary = ColorProvider(Color(0xFFECEFF4))
    val textSecondary = ColorProvider(Color(0xFF9AA3B2))

    val pShort = context.getString(R.string.macro_p_short)
    val fShort = context.getString(R.string.macro_f_short)
    val cShort = context.getString(R.string.macro_c_short)
    val unitG = context.getString(R.string.unit_g)
    val unitKcal = context.getString(R.string.unit_kcal)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgColor)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "GRAMM",
                style = TextStyle(color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = statusText,
                style = TextStyle(color = textSecondary, fontSize = 11.sp)
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        Text(
            text = "${s.caloriesConsumed} / ${s.caloriesGoal} $unitKcal",
            style = TextStyle(color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        )

        Spacer(modifier = GlanceModifier.height(8.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = "$pShort ${s.proteinGrams}$unitG  •  $fShort ${s.fatGrams}$unitG  •  $cShort ${s.carbsGrams}$unitG",
                style = TextStyle(color = textSecondary, fontSize = 12.sp)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = context.getString(R.string.widget_water_fmt, s.waterMl, s.waterGoalMl),
                style = TextStyle(color = waterAccent, fontWeight = FontWeight.Medium, fontSize = 11.sp)
            )
        }
    }
}

class GrammWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GrammWidget()
}

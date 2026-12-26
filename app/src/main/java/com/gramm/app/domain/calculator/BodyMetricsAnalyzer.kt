package com.gramm.app.domain.calculator

import com.gramm.app.domain.model.BodyPeriod

data class WeightPoint(
    val epochDay: Long,
    val weightKg: Double
)

data class WeightTrendPoint(
    val epochDay: Long,
    val rawWeightKg: Double,
    val smoothedWeightKg: Double
)

data class WeightPeriodStats(
    val latestWeightKg: Double?,
    val latestSmoothedKg: Double?,
    val averageWeightKg: Double?,
    val deltaKg: Double?,
    val trendPoints: List<WeightTrendPoint>
)

object BodyMetricsAnalyzer {

    /**
     * Computes 7-day exponential moving average (EMA, alpha = 0.25) to smooth daily water fluctuations.
     */
    fun computeSmoothedTrend(points: List<WeightPoint>, alpha: Double = 0.25): List<WeightTrendPoint> {
        if (points.isEmpty()) return emptyList()
        val sorted = points.sortedBy { it.epochDay }
        var ema = sorted.first().weightKg
        return sorted.mapIndexed { idx, pt ->
            ema = if (idx == 0) pt.weightKg else (alpha * pt.weightKg) + ((1.0 - alpha) * ema)
            WeightTrendPoint(
                epochDay = pt.epochDay,
                rawWeightKg = pt.weightKg,
                smoothedWeightKg = ema
            )
        }
    }

    fun analyzePeriod(
        allPoints: List<WeightPoint>,
        period: BodyPeriod,
        referenceEpochDay: Long
    ): WeightPeriodStats {
        val smoothedAll = computeSmoothedTrend(allPoints)
        val filtered = if (period.days == null) {
            smoothedAll
        } else {
            val minDay = referenceEpochDay - period.days
            smoothedAll.filter { it.epochDay >= minDay }
        }
        if (filtered.isEmpty()) {
            return WeightPeriodStats(null, null, null, null, emptyList())
        }
        val first = filtered.first()
        val last = filtered.last()
        val avg = filtered.map { it.rawWeightKg }.average()
        return WeightPeriodStats(
            latestWeightKg = last.rawWeightKg,
            latestSmoothedKg = last.smoothedWeightKg,
            averageWeightKg = avg,
            deltaKg = last.rawWeightKg - first.rawWeightKg,
            trendPoints = filtered
        )
    }
}

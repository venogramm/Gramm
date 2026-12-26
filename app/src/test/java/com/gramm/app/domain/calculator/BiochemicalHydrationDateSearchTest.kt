package com.gramm.app.domain.calculator

import com.gramm.app.core.date.DateUtils
import com.gramm.app.domain.model.BeverageType
import com.gramm.app.domain.model.BodyPeriod
import com.gramm.app.domain.model.NutrientCategory
import com.gramm.app.domain.model.NutrientValueStatus
import com.gramm.app.domain.search.FoodSearchMatcher
import org.junit.Assert.*
import org.junit.Test

class BiochemicalHydrationDateSearchTest {

    @Test
    fun biochemicalAnalyzer_neverTurnsMissingValuesIntoZero() {
        val defs = listOf(
            NutrientDefinition("vit_d", "Vitamin D", "Витамин D", "mcg", NutrientCategory.VITAMIN, 15.0, "DRI"),
            NutrientDefinition("vit_c", "Vitamin C", "Витамин C", "mg", NutrientCategory.VITAMIN, 90.0, "DRI")
        )
        val items = listOf(
            LoggedItemNutrientInput(
                effectiveGrams = 100.0,
                nutrientsPer100g = mapOf(
                    "vit_c" to NutrientSnapshot("vit_c", 45.0, NutrientValueStatus.KNOWN)
                    // vit_d intentionally missing!
                )
            )
        )
        val summaries = BiochemicalAnalyzer.analyze(defs, items).associateBy { it.definition.code }

        assertEquals(NutrientValueStatus.UNKNOWN, summaries["vit_d"]?.status)
        assertNull(summaries["vit_d"]?.totalAmount)
        assertEquals(0, summaries["vit_d"]?.itemsWithDataCount)

        assertEquals(NutrientValueStatus.KNOWN, summaries["vit_c"]?.status)
        assertEquals(45.0, summaries["vit_c"]?.totalAmount ?: -1.0, 0.01)
        assertEquals(50.0, summaries["vit_c"]?.percentOfTarget ?: -1.0, 0.01)
    }

    @Test
    fun hydrationCalculator_distinguishesTotalFluidAndEffectiveWater() {
        val summary = HydrationCalculator.summarize(
            items = listOf(
                HydrationLogItem(500, BeverageType.WATER),   // 500 ml effective
                HydrationLogItem(200, BeverageType.COFFEE),  // 170 ml effective (0.85)
                HydrationLogItem(300, BeverageType.TEA)      // 285 ml effective (0.95)
            ),
            goalMl = 2000
        )
        assertEquals(1000, summary.totalFluidMl)
        assertEquals(955, summary.effectiveWaterMl)
        assertEquals(955f / 2000f, summary.progressRatio, 0.001f)
    }

    @Test
    fun bodyMetricsAnalyzer_computesEmaAndPeriodDelta() {
        val points = listOf(
            WeightPoint(100, 80.0),
            WeightPoint(101, 79.6),
            WeightPoint(102, 79.8),
            WeightPoint(105, 79.0)
        )
        val stats = BodyMetricsAnalyzer.analyzePeriod(points, BodyPeriod.WEEK, 105)
        assertEquals(79.0, stats.latestWeightKg ?: 0.0, 0.01)
        assertEquals(-1.0, stats.deltaKg ?: 0.0, 0.01)
        assertNotNull(stats.latestSmoothedKg)
        assertTrue((stats.latestSmoothedKg ?: 0.0) > 79.0 && (stats.latestSmoothedKg ?: 0.0) < 80.0)
    }

    @Test
    fun dateUtils_shiftsDaysAndChecksTodayCorrectly() {
        val base = 20000L
        assertEquals(19999L, DateUtils.shiftDays(base, -1))
        assertEquals(20001L, DateUtils.shiftDays(base, 1))
        assertTrue(DateUtils.isToday(base, today = base))
        assertTrue(DateUtils.isYesterday(19999L, today = base))
        assertEquals(7, DateUtils.epochRangeForDaysBack(base, 7).count())
    }

    @Test
    fun foodSearchMatcher_handlesRussianSynonymsBrandsAndTypos() {
        // Exact Russian & synonym match
        assertTrue(FoodSearchMatcher.scoreMatch("buckwheat", "Гречка ядрица", "Buckwheat groats", "Мистраль") > 100)
        // Brand match
        assertTrue(FoodSearchMatcher.scoreMatch("мистраль", "Гречка ядрица", "Buckwheat", "Мистраль") >= 200)
        // Typo tolerance ("гречкa" -> "гричка")
        assertTrue(FoodSearchMatcher.scoreMatch("гричка", "Гречка ядрица", "Buckwheat", "Мистраль") >= 100)
        // Non-match
        assertEquals(0, FoodSearchMatcher.scoreMatch("автомобиль", "Гречка ядрица", "Buckwheat", "Мистраль"))
    }
}

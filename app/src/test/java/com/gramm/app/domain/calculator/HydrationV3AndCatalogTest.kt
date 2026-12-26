package com.gramm.app.domain.calculator

import com.gramm.app.data.local.seed.ExpandedRussianFoodsCatalog
import com.gramm.app.domain.model.ActivityLevel
import com.gramm.app.domain.model.BeverageType
import com.gramm.app.domain.model.BiologicalSex
import com.gramm.app.domain.model.FluidUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HydrationV3AndCatalogTest {

    @Test
    fun `individual fluid goal scales with weight activity and age and falls back safely`() {
        val sedentary = HydrationCalculator.calculateIndividualGoal(
            weightKg = 70.0,
            ageYears = 30,
            heightCm = 170.0,
            activityLevel = ActivityLevel.SEDENTARY,
            sex = BiologicalSex.FEMALE
        )
        val active = HydrationCalculator.calculateIndividualGoal(
            weightKg = 70.0,
            ageYears = 30,
            heightCm = 175.0,
            activityLevel = ActivityLevel.VERY_ACTIVE,
            sex = BiologicalSex.MALE
        )
        assertFalse(sedentary.usedFallback)
        assertFalse(active.usedFallback)
        assertTrue(active.goalMl > sedentary.goalMl)
        assertTrue(sedentary.goalMl in HydrationCalculator.MIN_GOAL_ML..HydrationCalculator.MAX_GOAL_ML)
        assertTrue(active.goalMl in HydrationCalculator.MIN_GOAL_ML..HydrationCalculator.MAX_GOAL_ML)

        val fallback = HydrationCalculator.calculateIndividualGoal(
            weightKg = null,
            ageYears = null,
            heightCm = null,
            activityLevel = ActivityLevel.SEDENTARY,
            sex = BiologicalSex.OTHER
        )
        assertTrue(fallback.usedFallback)
        assertEquals(HydrationCalculator.DEFAULT_FALLBACK_GOAL_ML, fallback.goalMl)
    }

    @Test
    fun `beverage summary separates pure water vs other drinks and sums beverage macros accurately`() {
        val latteMacros = HydrationCalculator.calculateDrinkMacros(
            volumeMl = 250,
            kcalPer100Ml = 54.0,
            proteinPer100Ml = 3.0,
            fatPer100Ml = 2.6,
            carbsPer100Ml = 4.6
        )
        assertEquals(135.0, latteMacros.calories, 0.1)

        val summary = HydrationCalculator.summarize(
            items = listOf(
                HydrationLogItem(volumeMl = 300, beverageType = BeverageType.WATER),
                HydrationLogItem(volumeMl = 200, beverageType = BeverageType.MINERAL_WATER),
                HydrationLogItem(
                    volumeMl = 250,
                    beverageType = BeverageType.COFFEE,
                    calories = latteMacros.calories,
                    protein = latteMacros.protein,
                    fat = latteMacros.fat,
                    carbs = latteMacros.carbs
                )
            ),
            goalMl = 2000
        )

        assertEquals(500, summary.waterOnlyMl)
        assertEquals(250, summary.otherDrinksMl)
        assertEquals(750, summary.totalFluidMl)
        assertEquals(135.0, summary.beverageCalories, 0.1)
        assertEquals(7.5, summary.beverageProtein, 0.1)
        assertTrue(summary.effectiveWaterMl < summary.totalFluidMl) // coffee coef < 1.0
    }

    @Test
    fun `fluid unit formatting outputs ml liters and fl oz cleanly`() {
        assertEquals("250 ml", HydrationCalculator.formatVolume(250, FluidUnit.ML, "ml", "L", "fl oz"))
        assertEquals("250 мл", HydrationCalculator.formatVolume(250, FluidUnit.ML, "мл", "л", "fl oz"))
        assertEquals("1.50 L", HydrationCalculator.formatVolume(1500, FluidUnit.LITERS, "ml", "L", "fl oz"))
        assertEquals("1.50 л", HydrationCalculator.formatVolume(1500, FluidUnit.LITERS, "мл", "л", "fl oz"))
        assertTrue(HydrationCalculator.formatVolume(296, FluidUnit.FL_OZ, "ml", "L", "fl oz").contains("10.0"))
    }

    @Test
    fun `expanded Russian food catalog has broad coverage and zero duplicate keys`() {
        val expanded = ExpandedRussianFoodsCatalog.allItems()
        assertTrue("Expected at least 110 expanded foods, got ${expanded.size}", expanded.size >= 110)

        val categories = expanded.map { it.category }.toSet()
        assertTrue("Expected at least 12 categories, got ${categories.size}", categories.size >= 12)

        val seenKeys = mutableSetOf<String>()
        var duplicates = 0
        for (item in expanded) {
            assertTrue("Calories must be >= 0 for ${item.nameRu}", item.kcal >= 0.0)
            assertTrue("Protein must be >= 0 for ${item.nameRu}", item.p >= 0.0)
            assertTrue("Fat must be >= 0 for ${item.nameRu}", item.f >= 0.0)
            assertTrue("Carbs must be >= 0 for ${item.nameRu}", item.c >= 0.0)
            assertTrue("Russian name blank", item.nameRu.isNotBlank())
            assertTrue("English name blank", item.nameEn.isNotBlank())
            val key = "${item.nameRu.trim().lowercase()}|${item.brand.orEmpty().trim().lowercase()}"
            if (!seenKeys.add(key)) {
                duplicates++
            }
        }
        assertEquals("Found duplicate seeded food entries", 0, duplicates)
    }
}

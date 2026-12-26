package com.gramm.app.domain.calculator

import com.gramm.app.domain.model.NutrientValueStatus
import com.gramm.app.domain.model.PreparationState
import org.junit.Assert.*
import org.junit.Test

class CookingAndRecipeCalculatorTest {

    @Test
    fun boiledBuckwheat_convertsCookedWeightToRawEquivalentWithoutDoubleCounting() {
        // 100g dry buckwheat -> 250g boiled (yield = 2.5). Logging 250g boiled should equal 100g dry.
        val macros = CookingWeightCalculator.calculateEntryMacros(
            loggedGrams = 250.0,
            caloriesPer100g = 343.0,
            proteinPer100g = 13.3,
            fatPer100g = 3.4,
            carbsPer100g = 71.5,
            preparationState = PreparationState.BOILED,
            yieldFactor = 2.5,
            foodCardIsAlreadyCooked = false
        )
        assertEquals(343.0, macros.calories, 0.01)
        assertEquals(13.3, macros.protein, 0.01)
        assertEquals(71.5, macros.carbs, 0.01)
    }

    @Test
    fun bakedChicken_scalesUpForMoistureLoss() {
        // 200g raw chicken -> 150g baked (yield = 0.75). Logging 150g baked = 200g raw.
        val macros = CookingWeightCalculator.calculateEntryMacros(
            loggedGrams = 150.0,
            caloriesPer100g = 113.0,
            proteinPer100g = 23.6,
            fatPer100g = 1.9,
            carbsPer100g = 0.0,
            preparationState = PreparationState.BAKED,
            yieldFactor = 0.75,
            foodCardIsAlreadyCooked = false
        )
        assertEquals(226.0, macros.calories, 0.01)
        assertEquals(47.2, macros.protein, 0.01)
    }

    @Test
    fun alreadyCookedFoodCard_doesNotDoubleCountYield() {
        val macros = CookingWeightCalculator.calculateEntryMacros(
            loggedGrams = 150.0,
            caloriesPer100g = 120.0,
            proteinPer100g = 16.0,
            fatPer100g = 5.0,
            carbsPer100g = 3.0,
            preparationState = PreparationState.BOILED,
            yieldFactor = 2.5,
            foodCardIsAlreadyCooked = true
        )
        assertEquals(180.0, macros.calories, 0.01)
    }

    @Test
    fun recipeCalculation_computesPer100gPerServingAndPreservesUnknownNutrients() {
        val ing1 = RecipeIngredientInput(
            foodId = 1,
            rawGrams = 200.0,
            caloriesPer100g = 113.0,
            proteinPer100g = 23.6,
            fatPer100g = 1.9,
            carbsPer100g = 0.0,
            nutrientsPer100g = mapOf(
                "iron" to NutrientSnapshot("iron", 0.4, NutrientValueStatus.KNOWN),
                "vit_c" to NutrientSnapshot("vit_c", 0.0, NutrientValueStatus.ZERO)
            )
        )
        val ing2 = RecipeIngredientInput(
            foodId = 2,
            rawGrams = 100.0,
            caloriesPer100g = 343.0,
            proteinPer100g = 13.3,
            fatPer100g = 3.4,
            carbsPer100g = 71.5,
            nutrientsPer100g = mapOf(
                "iron" to NutrientSnapshot("iron", 2.2, NutrientValueStatus.KNOWN),
                "vit_c" to NutrientSnapshot("vit_c", 0.0, NutrientValueStatus.ZERO),
                "iodine" to NutrientSnapshot("iodine", null, NutrientValueStatus.UNKNOWN)
            )
        )

        val result = CookingWeightCalculator.calculateRecipe(
            ingredients = listOf(ing1, ing2),
            finalCookedGramsInput = 400.0,
            servings = 2
        )

        // Total kcal = 226 + 343 = 569 kcal
        assertEquals(300.0, result.totalRawGrams, 0.01)
        assertEquals(400.0, result.finalCookedGrams, 0.01)
        assertEquals(400.0 / 300.0, result.yieldFactor, 0.001)
        assertEquals(569.0, result.totalMacros.calories, 0.01)
        assertEquals(142.25, result.per100gCooked.calories, 0.01)
        assertEquals(284.5, result.perServing.calories, 0.01)

        // Iron total = 0.8 + 2.2 = 3.0 mg -> per 100g = 0.75 mg
        assertEquals(NutrientValueStatus.KNOWN, result.per100gNutrients["iron"]?.status)
        assertEquals(0.75, result.per100gNutrients["iron"]?.amount ?: -1.0, 0.01)

        // Vitamin C verified zero across all ingredients
        assertEquals(NutrientValueStatus.ZERO, result.per100gNutrients["vit_c"]?.status)

        // Iodine unknown must remain UNKNOWN (never 0)
        assertEquals(NutrientValueStatus.UNKNOWN, result.per100gNutrients["iodine"]?.status)
        assertNull(result.per100gNutrients["iodine"]?.amount)
    }
}

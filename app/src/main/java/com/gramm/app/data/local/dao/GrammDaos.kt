package com.gramm.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gramm.app.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileAndSettingsDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("SELECT * FROM nutrition_goals WHERE id = 1")
    fun observeGoals(): Flow<NutritionGoalsEntity?>

    @Query("SELECT * FROM nutrition_goals WHERE id = 1")
    suspend fun getGoalsOnce(): NutritionGoalsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: NutritionGoalsEntity)

    @Query("SELECT * FROM goal_history ORDER BY changedAtEpochMs DESC LIMIT 50")
    fun observeGoalHistory(): Flow<List<GoalHistoryEntity>>

    @Query("SELECT * FROM goal_history ORDER BY changedAtEpochMs DESC LIMIT 50")
    suspend fun getGoalHistoryOnce(): List<GoalHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoalHistory(entry: GoalHistoryEntity): Long

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeAppSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getAppSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppSettings(settings: AppSettingsEntity)

    @Query("SELECT * FROM theme_settings WHERE id = 1")
    fun observeThemeSettings(): Flow<ThemeSettingsEntity?>

    @Query("SELECT * FROM theme_settings WHERE id = 1")
    suspend fun getThemeSettingsOnce(): ThemeSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThemeSettings(theme: ThemeSettingsEntity)
}

@Dao
interface FoodDao {
    @Query("SELECT * FROM food ORDER BY nameRu ASC")
    fun observeAllFoods(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM food ORDER BY id ASC")
    suspend fun getAllFoodsOnce(): List<FoodEntity>

    @Query("SELECT * FROM food WHERE id = :id")
    suspend fun getFoodById(id: Long): FoodEntity?

    @Query("SELECT * FROM food WHERE id IN (:ids)")
    suspend fun getFoodsByIds(ids: List<Long>): List<FoodEntity>

    @Query(
        """
        SELECT food.* FROM food
        JOIN food_fts ON food.id = food_fts.docid
        WHERE food_fts MATCH :ftsQuery
        LIMIT 80
        """
    )
    suspend fun searchFts(ftsQuery: String): List<FoodEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFood(food: FoodEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoods(foods: List<FoodEntity>): List<Long>

    @Update
    suspend fun updateFood(food: FoodEntity)

    @Delete
    suspend fun deleteFood(food: FoodEntity)

    @Query("SELECT COUNT(*) FROM food")
    suspend fun countFoods(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBrand(brand: FoodBrandEntity): Long

    @Query("SELECT * FROM food_brand WHERE name = :name LIMIT 1")
    suspend fun findBrandByName(name: String): FoodBrandEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBarcode(barcode: FoodBarcodeEntity): Long

    @Query(
        """
        SELECT food.* FROM food
        INNER JOIN food_barcode ON food.id = food_barcode.foodId
        WHERE food_barcode.barcode = :barcode
        LIMIT 1
        """
    )
    suspend fun findFoodByBarcode(barcode: String): FoodEntity?

    @Query(
        """
        SELECT food.* FROM food
        INNER JOIN food_barcode ON food.id = food_barcode.foodId
        WHERE food_barcode.barcode IN (:candidates)
        LIMIT 1
        """
    )
    suspend fun findFoodByBarcodeCandidates(candidates: List<String>): FoodEntity?

    @Query("SELECT * FROM food_barcode")
    suspend fun getAllBarcodesOnce(): List<FoodBarcodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNutrients(nutrients: List<NutrientEntity>)

    @Query("SELECT * FROM nutrient ORDER BY sortOrder ASC")
    fun observeAllNutrients(): Flow<List<NutrientEntity>>

    @Query("SELECT * FROM nutrient ORDER BY sortOrder ASC")
    suspend fun getAllNutrientsOnce(): List<NutrientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodNutrients(items: List<FoodNutrientEntity>)

    @Query("SELECT * FROM food_nutrient WHERE foodId = :foodId")
    suspend fun getNutrientsForFood(foodId: Long): List<FoodNutrientEntity>

    @Query("SELECT * FROM food_nutrient WHERE foodId IN (:foodIds)")
    suspend fun getNutrientsForFoods(foodIds: List<Long>): List<FoodNutrientEntity>

    @Query("SELECT * FROM food_nutrient")
    suspend fun getAllFoodNutrientsOnce(): List<FoodNutrientEntity>

    // Favorites & Recents
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(fav: FavoriteFoodEntity)

    @Query("DELETE FROM favorite_food WHERE foodId = :foodId")
    suspend fun removeFavorite(foodId: Long)

    @Query("SELECT foodId FROM favorite_food")
    fun observeFavoriteIds(): Flow<List<Long>>

    @Query(
        """
        SELECT food.* FROM food
        INNER JOIN favorite_food ON food.id = favorite_food.foodId
        ORDER BY favorite_food.addedAtEpochMs DESC
        """
    )
    fun observeFavoriteFoods(): Flow<List<FoodEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecent(recent: RecentFoodEntity)

    @Query("SELECT * FROM recent_food WHERE foodId = :foodId")
    suspend fun getRecent(foodId: Long): RecentFoodEntity?

    @Query(
        """
        SELECT food.* FROM food
        INNER JOIN recent_food ON food.id = recent_food.foodId
        ORDER BY recent_food.lastUsedAtEpochMs DESC
        LIMIT 40
        """
    )
    fun observeRecentFoods(): Flow<List<FoodEntity>>

    // Search History
    @Query("SELECT * FROM search_history ORDER BY lastUsedAtEpochMs DESC LIMIT 12")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistory(item: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteSearchHistory(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}

@Dao
interface DiaryDao {
    @Query("SELECT * FROM meal ORDER BY sortOrder ASC")
    fun observeAllMeals(): Flow<List<MealEntity>>

    @Query("SELECT * FROM meal ORDER BY sortOrder ASC")
    suspend fun getAllMealsOnce(): List<MealEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeal(meal: MealEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeals(meals: List<MealEntity>)

    @Update
    suspend fun updateMeal(meal: MealEntity)

    @Delete
    suspend fun deleteMeal(meal: MealEntity)

    @Query("SELECT COUNT(*) FROM meal")
    suspend fun countMeals(): Int

    @Query("SELECT * FROM meal_entry WHERE dateEpochDay = :dateEpochDay ORDER BY createdAtEpochMs ASC")
    fun observeEntriesForDate(dateEpochDay: Long): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entry WHERE dateEpochDay = :dateEpochDay ORDER BY createdAtEpochMs ASC")
    suspend fun getEntriesForDateOnce(dateEpochDay: Long): List<MealEntryEntity>

    @Query("SELECT DISTINCT dateEpochDay FROM meal_entry WHERE dateEpochDay BETWEEN :startDay AND :endDay")
    fun observeDatesWithMealEntries(startDay: Long, endDay: Long): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM meal_entry WHERE dateEpochDay = :dateEpochDay AND mealId = :mealId")
    suspend fun countEntriesForMealOnDate(dateEpochDay: Long, mealId: Long): Int

    @Query("SELECT * FROM meal_entry WHERE dateEpochDay BETWEEN :startDay AND :endDay ORDER BY dateEpochDay ASC, createdAtEpochMs ASC")
    suspend fun getEntriesInRangeOnce(startDay: Long, endDay: Long): List<MealEntryEntity>

    @Query("SELECT * FROM meal_entry ORDER BY dateEpochDay DESC, createdAtEpochMs DESC")
    suspend fun getAllEntriesOnce(): List<MealEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: MealEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<MealEntryEntity>)

    @Update
    suspend fun updateEntry(entry: MealEntryEntity)

    @Query("DELETE FROM meal_entry WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)

    @Query("UPDATE meal_entry SET mealId = :newMealId WHERE id = :entryId")
    suspend fun moveEntryToMeal(entryId: Long, newMealId: Long)

    @Transaction
    suspend fun copyMealFromDate(sourceDate: Long, sourceMealId: Long, targetDate: Long, targetMealId: Long): Int {
        val sourceEntries = getEntriesForDateOnce(sourceDate).filter { it.mealId == sourceMealId }
        if (sourceEntries.isEmpty()) return 0
        val copied = sourceEntries.map {
            it.copy(id = 0, dateEpochDay = targetDate, mealId = targetMealId, createdAtEpochMs = System.currentTimeMillis())
        }
        insertEntries(copied)
        return copied.size
    }

    @Transaction
    suspend fun copyWholeDay(sourceDate: Long, targetDate: Long): Int {
        val sourceEntries = getEntriesForDateOnce(sourceDate)
        if (sourceEntries.isEmpty()) return 0
        val copied = sourceEntries.map {
            it.copy(id = 0, dateEpochDay = targetDate, createdAtEpochMs = System.currentTimeMillis())
        }
        insertEntries(copied)
        return copied.size
    }
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipe ORDER BY updatedAtEpochMs DESC")
    fun observeAllRecipes(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipe ORDER BY updatedAtEpochMs DESC")
    suspend fun getAllRecipesOnce(): List<RecipeEntity>

    @Query("SELECT * FROM recipe WHERE id = :id")
    suspend fun getRecipeById(id: Long): RecipeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipe(recipe: RecipeEntity): Long

    @Query("DELETE FROM recipe WHERE id = :recipeId")
    suspend fun deleteRecipeById(recipeId: Long)

    @Query("SELECT * FROM recipe_ingredient WHERE recipeId = :recipeId")
    suspend fun getIngredientsForRecipe(recipeId: Long): List<RecipeIngredientEntity>

    @Query("SELECT * FROM recipe_ingredient")
    suspend fun getAllIngredientsOnce(): List<RecipeIngredientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>)

    @Query("DELETE FROM recipe_ingredient WHERE recipeId = :recipeId")
    suspend fun deleteIngredientsForRecipe(recipeId: Long)

    @Transaction
    suspend fun saveRecipeWithIngredients(
        recipe: RecipeEntity,
        ingredients: List<RecipeIngredientEntity>
    ): Long {
        val id = upsertRecipe(recipe)
        deleteIngredientsForRecipe(id)
        insertIngredients(ingredients.map { it.copy(id = 0, recipeId = id) })
        return id
    }
}

@Dao
interface HydrationAndBodyDao {
    @Query("SELECT * FROM water_entry WHERE dateEpochDay = :dateEpochDay ORDER BY createdAtEpochMs DESC")
    fun observeWaterForDate(dateEpochDay: Long): Flow<List<WaterEntryEntity>>

    @Query("SELECT * FROM water_entry WHERE dateEpochDay = :dateEpochDay ORDER BY createdAtEpochMs DESC")
    suspend fun getWaterForDateOnce(dateEpochDay: Long): List<WaterEntryEntity>

    @Query("SELECT DISTINCT dateEpochDay FROM water_entry WHERE dateEpochDay BETWEEN :startDay AND :endDay")
    fun observeDatesWithWaterEntries(startDay: Long, endDay: Long): Flow<List<Long>>

    @Query("SELECT * FROM water_entry WHERE dateEpochDay BETWEEN :startDay AND :endDay ORDER BY dateEpochDay ASC")
    fun observeWaterInRange(startDay: Long, endDay: Long): Flow<List<WaterEntryEntity>>

    @Query("SELECT * FROM water_entry ORDER BY dateEpochDay DESC")
    suspend fun getAllWaterOnce(): List<WaterEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWater(entry: WaterEntryEntity): Long

    @Update
    suspend fun updateWater(entry: WaterEntryEntity)

    @Query("DELETE FROM water_entry WHERE id = :id")
    suspend fun deleteWaterById(id: Long)

    // Custom Beverages
    @Query("SELECT * FROM custom_beverage ORDER BY createdAtEpochMs DESC")
    fun observeCustomBeverages(): Flow<List<CustomBeverageEntity>>

    @Query("SELECT * FROM custom_beverage ORDER BY createdAtEpochMs DESC")
    suspend fun getCustomBeveragesOnce(): List<CustomBeverageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomBeverage(beverage: CustomBeverageEntity): Long

    @Query("DELETE FROM custom_beverage WHERE id = :id")
    suspend fun deleteCustomBeverageById(id: Long)

    // Weight & Body Measurements
    @Query("SELECT * FROM weight_entry ORDER BY dateEpochDay ASC, createdAtEpochMs ASC")
    fun observeAllWeights(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entry ORDER BY dateEpochDay DESC LIMIT 1")
    suspend fun getLatestWeightOnce(): WeightEntryEntity?

    @Query("SELECT * FROM weight_entry ORDER BY dateEpochDay ASC")
    suspend fun getAllWeightsOnce(): List<WeightEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeight(entry: WeightEntryEntity): Long

    @Query("DELETE FROM weight_entry WHERE id = :id")
    suspend fun deleteWeightById(id: Long)

    @Query("SELECT * FROM body_measurement ORDER BY dateEpochDay DESC, createdAtEpochMs DESC")
    fun observeAllMeasurements(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM body_measurement ORDER BY dateEpochDay DESC")
    suspend fun getAllMeasurementsOnce(): List<BodyMeasurementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeasurement(entry: BodyMeasurementEntity): Long

    @Query("DELETE FROM body_measurement WHERE id = :id")
    suspend fun deleteMeasurementById(id: Long)
}

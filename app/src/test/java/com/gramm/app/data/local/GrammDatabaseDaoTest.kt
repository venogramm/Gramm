package com.gramm.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gramm.app.data.local.entity.MealEntryEntity
import com.gramm.app.data.local.entity.ThemeSettingsEntity
import com.gramm.app.data.local.entity.WaterEntryEntity
import com.gramm.app.data.local.entity.WeightEntryEntity
import com.gramm.app.data.local.seed.DatabaseSeeder
import com.gramm.app.domain.model.BeverageType
import com.gramm.app.domain.model.ThemeMode
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GrammDatabaseDaoTest {

    private lateinit var db: GrammDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GrammDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun seeder_populatesNutrientsMealsAndCuratedFoods() = runTest {
        DatabaseSeeder.seedIfNeeded(db)
        assertTrue(db.foodDao().getAllNutrientsOnce().size >= 30)
        assertEquals(6, db.diaryDao().countMeals())
        assertTrue(db.foodDao().countFoods() >= 30)
        assertNotNull(db.foodDao().findFoodByBarcode("4607016240013"))
    }

    @Test
    fun diaryDao_insertsMovesAndCopiesEntriesAcrossDays() = runTest {
        DatabaseSeeder.seedIfNeeded(db)
        val meals = db.diaryDao().getAllMealsOnce()
        val breakfast = meals[0]
        val lunch = meals[2]
        val food = db.foodDao().getAllFoodsOnce().first()

        val entryId = db.diaryDao().insertEntry(
            MealEntryEntity(
                dateEpochDay = 20000L,
                mealId = breakfast.id,
                foodId = food.id,
                loggedGrams = 100.0,
                calories = food.caloriesPer100g,
                protein = food.proteinPer100g,
                fat = food.fatPer100g,
                carbs = food.carbsPer100g
            )
        )
        assertEquals(1, db.diaryDao().getEntriesForDateOnce(20000L).size)

        db.diaryDao().moveEntryToMeal(entryId, lunch.id)
        assertEquals(lunch.id, db.diaryDao().getEntriesForDateOnce(20000L).first().mealId)

        val copied = db.diaryDao().copyWholeDay(20000L, 20001L)
        assertEquals(1, copied)
        assertEquals(1, db.diaryDao().getEntriesForDateOnce(20001L).size)
    }

    @Test
    fun hydrationWeightAndThemeSettings_persistProperly() = runTest {
        DatabaseSeeder.seedIfNeeded(db)
        db.hydrationAndBodyDao().insertWater(
            WaterEntryEntity(dateEpochDay = 20000L, volumeMl = 350, beverageType = BeverageType.WATER)
        )
        assertEquals(350, db.hydrationAndBodyDao().getWaterForDateOnce(20000L).sumOf { it.volumeMl })

        db.hydrationAndBodyDao().insertWeight(WeightEntryEntity(dateEpochDay = 20000L, weightKg = 72.4))
        assertEquals(72.4, db.hydrationAndBodyDao().getLatestWeightOnce()?.weightKg ?: 0.0, 0.001)

        db.profileAndSettingsDao().upsertThemeSettings(
            ThemeSettingsEntity(id = 1, themeMode = ThemeMode.OLED, cornerRadiusDp = 12)
        )
        val savedTheme = db.profileAndSettingsDao().getThemeSettingsOnce()
        assertEquals(ThemeMode.OLED, savedTheme?.themeMode)
        assertEquals(12, savedTheme?.cornerRadiusDp)
    }
}

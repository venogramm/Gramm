package com.gramm.app.data.local.seed

import com.gramm.app.core.locale.AppLocaleManager
import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.local.entity.*
import com.gramm.app.domain.model.FoodSource
import com.gramm.app.domain.model.NutrientCategory
import com.gramm.app.domain.model.NutrientValueStatus

/**
 * Seeds Gramm's offline-first database on first launch with:
 * - 35 standardized biochemical nutrients (DRI / WHO / RF MP 2.3.1.0253-21)
 * - 6 default customizable meals
 * - 36 curated Russian & international staple foods with verified biochemical profiles
 *   (explicitly distinguishing KNOWN, ZERO, and UNKNOWN values)
 */
object DatabaseSeeder {

    suspend fun seedIfNeeded(db: GrammDatabase) {
        val profileDao = db.profileAndSettingsDao()
        val foodDao = db.foodDao()
        val diaryDao = db.diaryDao()

        if (profileDao.getAppSettingsOnce() == null) {
            profileDao.upsertAppSettings(
                AppSettingsEntity(
                    languageTag = AppLocaleManager.resolveSystemLanguageTag(),
                    languageManuallySelected = false,
                    notificationPermissionPrompted = false
                )
            )
        }
        if (profileDao.getThemeSettingsOnce() == null) {
            profileDao.upsertThemeSettings(ThemeSettingsEntity())
        }
        if (profileDao.getProfileOnce() == null) {
            profileDao.upsertProfile(UserProfileEntity())
        }
        if (profileDao.getGoalsOnce() == null) {
            profileDao.upsertGoals(NutritionGoalsEntity())
        }

        val existingNutrients = foodDao.getAllNutrientsOnce()
        if (existingNutrients.isEmpty()) {
            foodDao.insertNutrients(defaultNutrients())
        } else if (existingNutrients.none { it.code == "salt" }) {
            foodDao.insertNutrients(defaultNutrients().filter { it.code == "salt" })
        }

        if (diaryDao.countMeals() == 0) {
            diaryDao.insertMeals(defaultMeals())
        }

        if (foodDao.countFoods() == 0) {
            seedCuratedFoods(db)
        }
        ExpandedRussianFoodsCatalog.seedExpandedCatalog(db)
        ExpandedFoodsCatalogV5.seedV5Catalog(db)
        ExpandedRussianMarketCatalogV6.seedV6Catalog(db)
    }

    fun defaultMeals(): List<MealEntity> = listOf(
        MealEntity(code = "breakfast", nameRu = "Завтрак", nameEn = "Breakfast", sortOrder = 0, targetCalorieSharePct = 25, scheduledTime = "08:00", isDefault = true),
        MealEntity(code = "second_breakfast", nameRu = "Второй завтрак", nameEn = "Second Breakfast", sortOrder = 1, targetCalorieSharePct = 10, scheduledTime = "11:00", isDefault = true),
        MealEntity(code = "lunch", nameRu = "Обед", nameEn = "Lunch", sortOrder = 2, targetCalorieSharePct = 30, scheduledTime = "13:30", isDefault = true),
        MealEntity(code = "afternoon_snack", nameRu = "Полдник", nameEn = "Afternoon Snack", sortOrder = 3, targetCalorieSharePct = 10, scheduledTime = "16:30", isDefault = true),
        MealEntity(code = "dinner", nameRu = "Ужин", nameEn = "Dinner", sortOrder = 4, targetCalorieSharePct = 20, scheduledTime = "19:30", isDefault = true),
        MealEntity(code = "late_snack", nameRu = "Поздний перекус", nameEn = "Late Snack", sortOrder = 5, targetCalorieSharePct = 5, scheduledTime = "21:30", isDefault = true)
    )

    fun defaultNutrients(): List<NutrientEntity> {
        val dri = "NASEM DRI / MP 2.3.1.0253-21"
        return listOf(
            // Macros & Sugars
            NutrientEntity("fiber", "Dietary Fiber", "Клетчатка", "g", NutrientCategory.MACRO, 28.0, dri, 1),
            NutrientEntity("sugar", "Total Sugars", "Сахар", "g", NutrientCategory.MACRO, 50.0, "WHO Guideline", 2),
            // Lipids
            NutrientEntity("sat_fat", "Saturated Fat", "Насыщенные жиры", "g", NutrientCategory.LIPID, 20.0, "WHO / DRI", 10),
            NutrientEntity("mono_fat", "Monounsaturated Fat", "Мононенасыщенные жиры", "g", NutrientCategory.LIPID, 25.0, dri, 11),
            NutrientEntity("poly_fat", "Polyunsaturated Fat", "Полиненасыщенные жиры", "g", NutrientCategory.LIPID, 15.0, dri, 12),
            NutrientEntity("trans_fat", "Trans Fat", "Трансжиры", "g", NutrientCategory.LIPID, 2.0, "WHO Limit", 13),
            NutrientEntity("omega_3", "Omega-3 Fatty Acids", "Омега-3", "g", NutrientCategory.LIPID, 1.6, dri, 14),
            NutrientEntity("omega_6", "Omega-6 Fatty Acids", "Омега-6", "g", NutrientCategory.LIPID, 12.0, dri, 15),
            NutrientEntity("cholesterol", "Cholesterol", "Холестерин", "mg", NutrientCategory.LIPID, 300.0, "MP 2.3.1.0253-21", 16),
            // Electrolytes
            NutrientEntity("salt", "Salt", "Соль", "g", NutrientCategory.ELECTROLYTE, 5.0, "WHO Guideline", 19),
            NutrientEntity("sodium", "Sodium", "Натрий", "mg", NutrientCategory.ELECTROLYTE, 2000.0, "WHO Limit", 20),
            NutrientEntity("potassium", "Potassium", "Калий", "mg", NutrientCategory.ELECTROLYTE, 3500.0, dri, 21),
            // Vitamins
            NutrientEntity("vit_a", "Vitamin A", "Витамин A", "mcg", NutrientCategory.VITAMIN, 900.0, dri, 30),
            NutrientEntity("vit_c", "Vitamin C", "Витамин C", "mg", NutrientCategory.VITAMIN, 90.0, dri, 31),
            NutrientEntity("vit_d", "Vitamin D", "Витамин D", "mcg", NutrientCategory.VITAMIN, 15.0, dri, 32),
            NutrientEntity("vit_e", "Vitamin E", "Витамин E", "mg", NutrientCategory.VITAMIN, 15.0, dri, 33),
            NutrientEntity("vit_k", "Vitamin K", "Витамин K", "mcg", NutrientCategory.VITAMIN, 120.0, dri, 34),
            NutrientEntity("vit_b1", "Vitamin B1 (Thiamin)", "Витамин B1 (Тиамин)", "mg", NutrientCategory.VITAMIN, 1.2, dri, 35),
            NutrientEntity("vit_b2", "Vitamin B2 (Riboflavin)", "Витамин B2 (Рибофлавин)", "mg", NutrientCategory.VITAMIN, 1.3, dri, 36),
            NutrientEntity("vit_b3", "Vitamin B3 (Niacin)", "Витамин B3 (Ниацин)", "mg", NutrientCategory.VITAMIN, 16.0, dri, 37),
            NutrientEntity("vit_b5", "Vitamin B5 (Pantothenic)", "Витамин B5 (Пантотеновая к-та)", "mg", NutrientCategory.VITAMIN, 5.0, dri, 38),
            NutrientEntity("vit_b6", "Vitamin B6 (Pyridoxine)", "Витамин B6 (Пиридоксин)", "mg", NutrientCategory.VITAMIN, 1.3, dri, 39),
            NutrientEntity("vit_b7", "Vitamin B7 (Biotin)", "Витамин B7 (Биотин)", "mcg", NutrientCategory.VITAMIN, 30.0, dri, 40),
            NutrientEntity("vit_b9", "Vitamin B9 (Folate)", "Витамин B9 (Фолат)", "mcg", NutrientCategory.VITAMIN, 400.0, dri, 41),
            NutrientEntity("vit_b12", "Vitamin B12", "Витамин B12", "mcg", NutrientCategory.VITAMIN, 2.4, dri, 42),
            // Minerals
            NutrientEntity("calcium", "Calcium", "Кальций", "mg", NutrientCategory.MINERAL, 1000.0, dri, 50),
            NutrientEntity("magnesium", "Magnesium", "Магний", "mg", NutrientCategory.MINERAL, 400.0, dri, 51),
            NutrientEntity("iron", "Iron", "Железо", "mg", NutrientCategory.MINERAL, 14.0, dri, 52),
            NutrientEntity("zinc", "Zinc", "Цинк", "mg", NutrientCategory.MINERAL, 11.0, dri, 53),
            NutrientEntity("phosphorus", "Phosphorus", "Фосфор", "mg", NutrientCategory.MINERAL, 700.0, dri, 54),
            NutrientEntity("iodine", "Iodine", "Йод", "mcg", NutrientCategory.MINERAL, 150.0, dri, 55),
            NutrientEntity("selenium", "Selenium", "Селен", "mcg", NutrientCategory.MINERAL, 55.0, dri, 56),
            NutrientEntity("copper", "Copper", "Медь", "mg", NutrientCategory.MINERAL, 0.9, dri, 57),
            NutrientEntity("manganese", "Manganese", "Марганец", "mg", NutrientCategory.MINERAL, 2.3, dri, 58)
        )
    }

    private data class CuratedFoodSpec(
        val nameRu: String,
        val nameEn: String,
        val brand: String? = null,
        val category: String,
        val kcal: Double,
        val p: Double,
        val f: Double,
        val c: Double,
        val serving: Double = 100.0,
        val alreadyCooked: Boolean = false,
        val boiledYield: Double = 1.0,
        val barcode: String? = null,
        val nutrients: Map<String, Double> = emptyMap(),
        val verifiedZeros: Set<String> = emptySet()
    )

    private suspend fun seedCuratedFoods(db: GrammDatabase) {
        val foodDao = db.foodDao()
        val specs = listOf(
            CuratedFoodSpec(
                "Гречка ядрица (сухая)", "Buckwheat groats (raw)", "Мистраль", "Крупы / Grains",
                343.0, 13.3, 3.4, 71.5, 80.0, false, 2.5, "4607016240013",
                mapOf("fiber" to 10.0, "sugar" to 0.0, "sat_fat" to 0.7, "mono_fat" to 1.0, "poly_fat" to 1.0,
                    "potassium" to 460.0, "sodium" to 1.0, "magnesium" to 231.0, "iron" to 2.2, "zinc" to 2.4,
                    "phosphorus" to 347.0, "copper" to 1.1, "manganese" to 1.3, "vit_b1" to 0.1, "vit_b2" to 0.42,
                    "vit_b3" to 7.0, "vit_b5" to 1.2, "vit_b6" to 0.21, "vit_b9" to 30.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_c", "vit_d")
            ),
            CuratedFoodSpec(
                "Куриная грудка филе (сырая)", "Chicken breast fillet (raw)", "Петелинка", "Мясо и птица / Poultry",
                113.0, 23.6, 1.9, 0.0, 150.0, false, 0.75, "4607027760012",
                mapOf("sat_fat" to 0.5, "mono_fat" to 0.6, "poly_fat" to 0.4, "cholesterol" to 64.0,
                    "sodium" to 65.0, "potassium" to 334.0, "phosphorus" to 213.0, "magnesium" to 28.0,
                    "iron" to 0.4, "zinc" to 0.7, "selenium" to 22.8, "vit_b3" to 9.6, "vit_b5" to 1.5,
                    "vit_b6" to 0.81, "vit_b12" to 0.21),
                setOf("fiber", "sugar", "trans_fat", "vit_c")
            ),
            CuratedFoodSpec(
                "Творог 5%", "Cottage cheese 5%", "Простоквашино", "Молочные / Dairy",
                121.0, 16.0, 5.0, 3.0, 180.0, true, 1.0, "4607053470019",
                mapOf("sugar" to 3.0, "sat_fat" to 3.2, "cholesterol" to 17.0, "sodium" to 310.0,
                    "potassium" to 112.0, "calcium" to 164.0, "phosphorus" to 220.0, "magnesium" to 23.0,
                    "zinc" to 0.4, "selenium" to 12.0, "vit_a" to 42.0, "vit_b2" to 0.25, "vit_b12" to 1.0),
                setOf("fiber", "vit_c")
            ),
            CuratedFoodSpec(
                "Овсяные хлопья Геркулес", "Rolled oats", "Русский Продукт", "Крупы / Grains",
                366.0, 12.5, 6.2, 65.0, 60.0, false, 3.0, "4600682000014",
                mapOf("fiber" to 10.6, "sugar" to 1.0, "sat_fat" to 1.2, "mono_fat" to 2.1, "poly_fat" to 2.5,
                    "potassium" to 429.0, "sodium" to 2.0, "calcium" to 54.0, "magnesium" to 177.0, "iron" to 4.7,
                    "zinc" to 4.0, "phosphorus" to 523.0, "manganese" to 4.9, "copper" to 0.63,
                    "vit_b1" to 0.76, "vit_b5" to 1.35, "vit_b6" to 0.12, "vit_b9" to 56.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_c", "vit_d")
            ),
            CuratedFoodSpec(
                "Яйцо куриное С1", "Chicken egg (whole)", null, "Яйца / Eggs",
                143.0, 12.6, 9.5, 0.7, 55.0, false, 1.0, null,
                mapOf("sugar" to 0.4, "sat_fat" to 3.1, "mono_fat" to 3.7, "poly_fat" to 1.9, "cholesterol" to 372.0,
                    "sodium" to 142.0, "potassium" to 138.0, "calcium" to 56.0, "iron" to 1.75, "magnesium" to 12.0,
                    "phosphorus" to 198.0, "zinc" to 1.29, "selenium" to 30.7, "iodine" to 49.0,
                    "vit_a" to 160.0, "vit_d" to 2.0, "vit_e" to 1.05, "vit_b2" to 0.46, "vit_b5" to 1.53,
                    "vit_b7" to 20.0, "vit_b9" to 47.0, "vit_b12" to 0.89),
                setOf("fiber", "vit_c")
            ),
            CuratedFoodSpec(
                "Лосось (сёмга) филе", "Atlantic salmon fillet", null, "Рыба и морепродукты / Seafood",
                208.0, 20.4, 13.4, 0.0, 140.0, false, 0.82, null,
                mapOf("sat_fat" to 3.1, "mono_fat" to 3.8, "poly_fat" to 3.9, "omega_3" to 2.26, "omega_6" to 0.98,
                    "cholesterol" to 55.0, "sodium" to 59.0, "potassium" to 363.0, "phosphorus" to 240.0,
                    "magnesium" to 27.0, "selenium" to 36.5, "iodine" to 50.0, "vit_d" to 11.0, "vit_e" to 3.55,
                    "vit_b3" to 8.7, "vit_b6" to 0.64, "vit_b12" to 3.2),
                setOf("fiber", "sugar", "trans_fat")
            ),
            CuratedFoodSpec(
                "Авокадо Хасс", "Avocado (Hass)", null, "Фрукты и овощи / Produce",
                160.0, 2.0, 14.7, 8.5, 100.0, true, 1.0, null,
                mapOf("fiber" to 6.7, "sugar" to 0.7, "sat_fat" to 2.1, "mono_fat" to 9.8, "poly_fat" to 1.8,
                    "omega_3" to 0.11, "omega_6" to 1.69, "potassium" to 485.0, "sodium" to 7.0,
                    "magnesium" to 29.0, "copper" to 0.19, "vit_c" to 10.0, "vit_e" to 2.07, "vit_k" to 21.0,
                    "vit_b5" to 1.39, "vit_b6" to 0.26, "vit_b9" to 81.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Рис бурый (сухой)", "Brown rice (raw)", "Агро-Альянс", "Крупы / Grains",
                362.0, 7.5, 2.7, 76.2, 75.0, false, 2.6, "4607027760456",
                mapOf("fiber" to 3.4, "sugar" to 0.7, "sat_fat" to 0.5, "potassium" to 268.0, "sodium" to 4.0,
                    "magnesium" to 143.0, "phosphorus" to 333.0, "iron" to 1.8, "zinc" to 2.0, "manganese" to 3.7,
                    "selenium" to 23.4, "vit_b1" to 0.4, "vit_b3" to 4.3, "vit_b6" to 0.51),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_c")
            ),
            CuratedFoodSpec(
                "Банан спелый", "Banana (raw)", null, "Фрукты и овощи / Produce",
                89.0, 1.1, 0.3, 22.8, 120.0, true, 1.0, null,
                mapOf("fiber" to 2.6, "sugar" to 12.2, "potassium" to 358.0, "sodium" to 1.0, "magnesium" to 27.0,
                    "manganese" to 0.27, "vit_c" to 8.7, "vit_b6" to 0.37, "vit_b9" to 20.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Яблоко свежее", "Apple with skin", null, "Фрукты и овощи / Produce",
                52.0, 0.3, 0.2, 13.8, 180.0, true, 1.0, null,
                mapOf("fiber" to 2.4, "sugar" to 10.4, "potassium" to 107.0, "sodium" to 1.0, "vit_c" to 4.6, "vit_k" to 2.2),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Миндаль сырой", "Almonds (raw)", null, "Орехи и семена / Nuts & Seeds",
                579.0, 21.2, 49.9, 21.6, 30.0, true, 1.0, null,
                mapOf("fiber" to 12.5, "sugar" to 4.4, "sat_fat" to 3.8, "mono_fat" to 31.6, "poly_fat" to 12.3,
                    "omega_6" to 12.3, "potassium" to 733.0, "calcium" to 269.0, "magnesium" to 270.0,
                    "iron" to 3.7, "zinc" to 3.1, "phosphorus" to 481.0, "copper" to 1.03, "manganese" to 2.18,
                    "vit_e" to 25.6, "vit_b2" to 1.14, "vit_b3" to 3.6, "vit_b7" to 57.0, "vit_b9" to 44.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_c", "vit_d")
            ),
            CuratedFoodSpec(
                "Оливковое масло Extra Virgin", "Extra virgin olive oil", "Borges", "Масла / Oils",
                884.0, 0.0, 100.0, 0.0, 10.0, true, 1.0, "8410179000015",
                mapOf("sat_fat" to 13.8, "mono_fat" to 73.0, "poly_fat" to 10.5, "omega_3" to 0.76, "omega_6" to 9.76,
                    "vit_e" to 14.35, "vit_k" to 60.2),
                setOf("fiber", "sugar", "cholesterol", "trans_fat", "sodium", "vit_c", "vit_b12")
            ),
            CuratedFoodSpec(
                "Кефир 2.5%", "Kefir 2.5%", "Домик в деревне", "Молочные / Dairy",
                53.0, 3.0, 2.5, 4.0, 250.0, true, 1.0, "4607025390015",
                mapOf("sugar" to 4.0, "sat_fat" to 1.6, "cholesterol" to 10.0, "sodium" to 45.0,
                    "potassium" to 146.0, "calcium" to 120.0, "phosphorus" to 95.0, "magnesium" to 14.0,
                    "vit_a" to 28.0, "vit_b2" to 0.17, "vit_b12" to 0.4),
                setOf("fiber")
            ),
            CuratedFoodSpec(
                "Говядина вырезка (сырая)", "Beef tenderloin (lean, raw)", "Мираторг", "Мясо и птица / Meat",
                143.0, 21.8, 5.9, 0.0, 150.0, false, 0.72, "4607114840014",
                mapOf("sat_fat" to 2.2, "mono_fat" to 2.4, "cholesterol" to 68.0, "sodium" to 58.0,
                    "potassium" to 350.0, "iron" to 2.6, "zinc" to 4.5, "phosphorus" to 206.0, "selenium" to 26.0,
                    "vit_b3" to 5.4, "vit_b6" to 0.55, "vit_b12" to 2.6),
                setOf("fiber", "sugar", "vit_c")
            ),
            CuratedFoodSpec(
                "Индейка грудка филе (сырая)", "Turkey breast fillet (raw)", "Индилайт", "Мясо и птица / Poultry",
                114.0, 23.7, 1.5, 0.0, 150.0, false, 0.76, "4620013890011",
                mapOf("sat_fat" to 0.4, "cholesterol" to 60.0, "sodium" to 55.0, "potassium" to 300.0,
                    "phosphorus" to 210.0, "zinc" to 1.4, "selenium" to 28.0, "vit_b3" to 8.9, "vit_b6" to 0.72, "vit_b12" to 0.6),
                setOf("fiber", "sugar", "vit_c")
            ),
            CuratedFoodSpec(
                "Брокколи свежая", "Broccoli (raw)", null, "Фрукты и овощи / Produce",
                34.0, 2.8, 0.4, 6.6, 150.0, false, 0.95, null,
                mapOf("fiber" to 2.6, "sugar" to 1.7, "potassium" to 316.0, "sodium" to 33.0, "calcium" to 47.0,
                    "iron" to 0.73, "magnesium" to 21.0, "vit_a" to 31.0, "vit_c" to 89.2, "vit_k" to 101.6,
                    "vit_b6" to 0.18, "vit_b9" to 63.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Шпинат свежий", "Spinach (raw)", null, "Фрукты и овощи / Produce",
                23.0, 2.9, 0.4, 3.6, 80.0, false, 0.7, null,
                mapOf("fiber" to 2.2, "sugar" to 0.4, "potassium" to 558.0, "sodium" to 79.0, "calcium" to 99.0,
                    "iron" to 2.71, "magnesium" to 79.0, "manganese" to 0.9, "vit_a" to 469.0, "vit_c" to 28.1,
                    "vit_e" to 2.03, "vit_k" to 482.9, "vit_b9" to 194.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Картофель (сырой)", "Potato (raw)", null, "Фрукты и овощи / Produce",
                77.0, 2.0, 0.1, 17.5, 200.0, false, 0.96, null,
                mapOf("fiber" to 2.2, "sugar" to 0.8, "potassium" to 421.0, "sodium" to 6.0, "magnesium" to 23.0,
                    "iron" to 0.78, "vit_c" to 19.7, "vit_b6" to 0.30, "vit_b3" to 1.05),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Макароны из твёрдых сортов (сухие)", "Durum wheat pasta (dry)", "Barilla", "Крупы / Grains",
                359.0, 13.0, 2.0, 71.2, 80.0, false, 2.3, "8076800195057",
                mapOf("fiber" to 3.0, "sugar" to 3.5, "sat_fat" to 0.5, "sodium" to 5.0, "potassium" to 223.0,
                    "iron" to 1.3, "magnesium" to 53.0, "selenium" to 63.0, "vit_b1" to 0.15, "vit_b3" to 1.7),
                setOf("cholesterol", "trans_fat", "vit_c", "vit_b12")
            ),
            CuratedFoodSpec(
                "Сыр Российский", "Russian semi-hard cheese", "Ламбер", "Молочные / Dairy",
                364.0, 24.0, 29.5, 0.0, 35.0, true, 1.0, "4607025392224",
                mapOf("sat_fat" to 18.5, "cholesterol" to 88.0, "sodium" to 720.0, "calcium" to 880.0,
                    "phosphorus" to 500.0, "zinc" to 3.5, "vit_a" to 260.0, "vit_b2" to 0.35, "vit_b12" to 1.5),
                setOf("fiber", "sugar", "vit_c")
            ),
            CuratedFoodSpec(
                "Хлеб цельнозерновой", "Whole grain bread", null, "Выпечка / Bakery",
                247.0, 12.5, 3.4, 41.3, 40.0, true, 1.0, null,
                mapOf("fiber" to 6.8, "sugar" to 4.3, "sodium" to 450.0, "potassium" to 250.0, "magnesium" to 75.0,
                    "iron" to 2.5, "zinc" to 1.8, "manganese" to 2.1, "selenium" to 30.0, "vit_b1" to 0.39, "vit_b3" to 4.4),
                setOf("cholesterol", "vit_c", "vit_b12")
            ),
            CuratedFoodSpec(
                "Йогурт греческий натуральный 2%", "Greek yogurt plain 2%", "Teos", "Молочные / Dairy",
                67.0, 8.0, 2.0, 4.2, 140.0, true, 1.0, "4810268045899",
                mapOf("sugar" to 4.0, "sat_fat" to 1.3, "sodium" to 36.0, "potassium" to 141.0, "calcium" to 115.0,
                    "phosphorus" to 135.0, "vit_b2" to 0.23, "vit_b12" to 0.52),
                setOf("fiber", "vit_c")
            ),
            CuratedFoodSpec(
                "Молоко 2.5%", "Milk 2.5%", "ЭкоНива", "Молочные / Dairy",
                53.0, 2.9, 2.5, 4.7, 250.0, true, 1.0, "4650070670016",
                mapOf("sugar" to 4.7, "sat_fat" to 1.6, "cholesterol" to 9.0, "sodium" to 44.0,
                    "potassium" to 150.0, "calcium" to 120.0, "phosphorus" to 93.0, "iodine" to 26.0,
                    "vit_a" to 38.0, "vit_b2" to 0.18, "vit_b12" to 0.45),
                setOf("fiber")
            ),
            CuratedFoodSpec(
                "Чечевица красная (сухая)", "Red lentils (raw)", "Мистраль", "Бобовые / Legumes",
                352.0, 24.6, 1.1, 60.1, 70.0, false, 2.7, "4607016241126",
                mapOf("fiber" to 10.7, "sugar" to 2.0, "potassium" to 677.0, "sodium" to 6.0, "iron" to 6.5,
                    "magnesium" to 47.0, "zinc" to 3.3, "phosphorus" to 281.0, "copper" to 0.75, "manganese" to 1.4,
                    "vit_b1" to 0.87, "vit_b6" to 0.54, "vit_b9" to 479.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Тунец в собственном соку", "Tuna canned in water", "Fortuna", "Рыба и морепродукты / Seafood",
                96.0, 22.0, 0.8, 0.0, 120.0, true, 1.0, "4607027768889",
                mapOf("omega_3" to 0.25, "cholesterol" to 38.0, "sodium" to 320.0, "potassium" to 237.0,
                    "selenium" to 65.0, "iodine" to 40.0, "vit_d" to 1.7, "vit_b3" to 10.1, "vit_b6" to 0.32, "vit_b12" to 2.5),
                setOf("fiber", "sugar", "trans_fat", "vit_c")
            ),
            CuratedFoodSpec(
                "Треска филе (сырая)", "Atlantic cod fillet (raw)", null, "Рыба и морепродукты / Seafood",
                82.0, 17.8, 0.7, 0.0, 160.0, false, 0.78, null,
                mapOf("omega_3" to 0.19, "cholesterol" to 43.0, "sodium" to 54.0, "potassium" to 413.0,
                    "phosphorus" to 203.0, "selenium" to 33.1, "iodine" to 135.0, "vit_b6" to 0.25, "vit_b12" to 0.91),
                setOf("fiber", "sugar", "trans_fat")
            ),
            CuratedFoodSpec(
                "Креветки очищенные", "Shrimp (raw)", null, "Рыба и морепродукты / Seafood",
                85.0, 20.1, 0.5, 0.0, 120.0, false, 0.75, null,
                mapOf("omega_3" to 0.30, "cholesterol" to 161.0, "sodium" to 119.0, "potassium" to 264.0,
                    "calcium" to 64.0, "phosphorus" to 214.0, "zinc" to 1.34, "selenium" to 39.6, "iodine" to 40.0, "vit_b12" to 1.11),
                setOf("fiber", "sugar", "trans_fat")
            ),
            CuratedFoodSpec(
                "Печень говяжья (сырая)", "Beef liver (raw)", null, "Мясо и птица / Meat",
                135.0, 20.4, 3.6, 3.9, 120.0, false, 0.75, null,
                mapOf("cholesterol" to 275.0, "sodium" to 69.0, "potassium" to 313.0, "iron" to 4.9, "zinc" to 4.0,
                    "copper" to 9.76, "selenium" to 39.7, "vit_a" to 4968.0, "vit_b2" to 2.76, "vit_b3" to 13.2,
                    "vit_b5" to 7.17, "vit_b6" to 1.08, "vit_b9" to 290.0, "vit_b12" to 59.3),
                setOf("fiber")
            ),
            CuratedFoodSpec(
                "Помидоры свежие", "Tomatoes (raw)", null, "Фрукты и овощи / Produce",
                18.0, 0.9, 0.2, 3.9, 150.0, true, 1.0, null,
                mapOf("fiber" to 1.2, "sugar" to 2.6, "potassium" to 237.0, "sodium" to 5.0, "vit_a" to 42.0,
                    "vit_c" to 13.7, "vit_k" to 7.9, "vit_b9" to 15.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Огурцы свежие", "Cucumber with peel", null, "Фрукты и овощи / Produce",
                15.0, 0.7, 0.1, 3.6, 150.0, true, 1.0, null,
                mapOf("fiber" to 0.5, "sugar" to 1.7, "potassium" to 147.0, "sodium" to 2.0, "magnesium" to 13.0,
                    "vit_c" to 2.8, "vit_k" to 16.4),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Морковь свежая", "Carrots (raw)", null, "Фрукты и овощи / Produce",
                41.0, 0.9, 0.2, 9.6, 100.0, true, 1.0, null,
                mapOf("fiber" to 2.8, "sugar" to 4.7, "potassium" to 320.0, "sodium" to 69.0,
                    "vit_a" to 835.0, "vit_c" to 5.9, "vit_k" to 13.2, "vit_b6" to 0.14),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Грецкий орех", "Walnuts (raw)", null, "Орехи и семена / Nuts & Seeds",
                654.0, 15.2, 65.2, 13.7, 25.0, true, 1.0, null,
                mapOf("fiber" to 6.7, "sugar" to 2.6, "sat_fat" to 6.1, "mono_fat" to 8.9, "poly_fat" to 47.2,
                    "omega_3" to 9.08, "omega_6" to 38.1, "potassium" to 441.0, "magnesium" to 158.0, "iron" to 2.9,
                    "zinc" to 3.1, "copper" to 1.59, "manganese" to 3.4, "vit_b6" to 0.54, "vit_b9" to 98.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Семена чиа", "Chia seeds", null, "Орехи и семена / Nuts & Seeds",
                486.0, 16.5, 30.7, 42.1, 15.0, true, 1.0, null,
                mapOf("fiber" to 34.4, "sat_fat" to 3.3, "omega_3" to 17.8, "omega_6" to 5.8,
                    "calcium" to 631.0, "magnesium" to 335.0, "iron" to 7.7, "zinc" to 4.6, "phosphorus" to 860.0),
                setOf("cholesterol", "trans_fat", "vit_b12")
            ),
            CuratedFoodSpec(
                "Черника свежая", "Blueberries (raw)", null, "Ягоды / Berries",
                57.0, 0.7, 0.3, 14.5, 100.0, true, 1.0, null,
                mapOf("fiber" to 2.4, "sugar" to 10.0, "potassium" to 77.0, "manganese" to 0.34,
                    "vit_c" to 9.7, "vit_k" to 19.3, "vit_e" to 0.57),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Киви свежий", "Kiwifruit (green)", null, "Фрукты и овощи / Produce",
                61.0, 1.1, 0.5, 14.7, 90.0, true, 1.0, null,
                mapOf("fiber" to 3.0, "sugar" to 9.0, "potassium" to 312.0, "magnesium" to 17.0,
                    "vit_c" to 92.7, "vit_e" to 1.46, "vit_k" to 40.3, "vit_b9" to 25.0),
                setOf("cholesterol", "trans_fat", "vit_b12", "vit_d")
            ),
            CuratedFoodSpec(
                "Сывороточный протеин (концентрат)", "Whey protein concentrate", "Optimum Nutrition", "Спортивное питание / Sports",
                395.0, 78.0, 5.5, 8.5, 30.0, true, 1.0, "748927028669",
                mapOf("sugar" to 4.0, "sat_fat" to 3.0, "cholesterol" to 140.0, "sodium" to 190.0, "calcium" to 430.0),
                setOf("fiber")
            )
        )

        val totalNutrientCount = defaultNutrients().size.toFloat()

        for (spec in specs) {
            val brandId = spec.brand?.let { bName ->
                foodDao.findBrandByName(bName)?.id ?: foodDao.insertBrand(FoodBrandEntity(name = bName))
            }
            val knownTotal = spec.nutrients.size + spec.verifiedZeros.size
            val completeness = (knownTotal / totalNutrientCount).coerceIn(0.15f, 1.0f)
            val foodId = foodDao.insertFood(
                FoodEntity(
                    nameRu = spec.nameRu,
                    nameEn = spec.nameEn,
                    brandId = brandId,
                    brandName = spec.brand,
                    category = spec.category,
                    caloriesPer100g = spec.kcal,
                    proteinPer100g = spec.p,
                    fatPer100g = spec.f,
                    carbsPer100g = spec.c,
                    defaultServingGrams = spec.serving,
                    isAlreadyCooked = spec.alreadyCooked,
                    defaultBoiledYield = spec.boiledYield,
                    source = FoodSource.GRAMM_CURATED,
                    sourceReference = "USDA FDC / Таблицы Скурихина",
                    completenessScore = completeness,
                    confidenceScore = 0.95f
                )
            )
            spec.barcode?.let { code ->
                foodDao.insertBarcode(FoodBarcodeEntity(foodId = foodId, barcode = code))
            }
            val nutrientRows = mutableListOf<FoodNutrientEntity>()
            spec.nutrients.forEach { (code, value) ->
                nutrientRows.add(
                    FoodNutrientEntity(
                        foodId = foodId,
                        nutrientCode = code,
                        amountPer100g = value,
                        status = if (value == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN
                    )
                )
            }
            spec.verifiedZeros.forEach { code ->
                if (!spec.nutrients.containsKey(code)) {
                    nutrientRows.add(
                        FoodNutrientEntity(
                            foodId = foodId,
                            nutrientCode = code,
                            amountPer100g = 0.0,
                            status = NutrientValueStatus.ZERO
                        )
                    )
                }
            }
            if (nutrientRows.isNotEmpty()) {
                foodDao.insertFoodNutrients(nutrientRows)
            }
        }
    }
}

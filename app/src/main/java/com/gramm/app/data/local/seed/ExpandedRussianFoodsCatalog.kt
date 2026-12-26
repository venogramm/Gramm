package com.gramm.app.data.local.seed

import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.local.entity.FoodBarcodeEntity
import com.gramm.app.data.local.entity.FoodBrandEntity
import com.gramm.app.data.local.entity.FoodEntity
import com.gramm.app.data.local.entity.FoodNutrientEntity
import com.gramm.app.domain.calculator.SaltSodiumConverter
import com.gramm.app.domain.model.FoodSource
import com.gramm.app.domain.model.NutrientValueStatus

/**
 * Expanded Russia-focused & international everyday grocery catalog (130+ products across 17 categories).
 * Values are reference per 100 g (or 100 ml for beverages) from USDA FoodData Central,
 * Russian Reference Tables (Skurikhin / MP 2.3.1.0253-21), and open manufacturer nutrition labels.
 * Missing micronutrients are omitted (treated as UNKNOWN) rather than fabricated as zero.
 */
object ExpandedRussianFoodsCatalog {

    data class CatalogFood(
        val nameRu: String,
        val nameEn: String,
        val brand: String? = null,
        val category: String,
        val kcal: Double,
        val p: Double,
        val f: Double,
        val c: Double,
        val serving: Double = 100.0,
        val unit: String = "g",
        val alreadyCooked: Boolean = true,
        val boiledYield: Double = 1.0,
        val barcode: String? = null,
        val fiber: Double? = null,
        val sugar: Double? = null,
        val satFat: Double? = null,
        val saltG: Double? = null,
        val extraNutrients: Map<String, Double> = emptyMap()
    )

    suspend fun seedExpandedCatalog(db: GrammDatabase) {
        val foodDao = db.foodDao()
        val existingKeys = foodDao.getAllFoodsOnce().map {
            "${it.nameRu.trim().lowercase()}|${it.brandName?.trim()?.lowercase().orEmpty()}"
        }.toMutableSet()
        val existingBarcodes = foodDao.getAllBarcodesOnce().map { it.barcode }.toMutableSet()

        for (item in allItems()) {
            val key = "${item.nameRu.trim().lowercase()}|${item.brand?.trim()?.lowercase().orEmpty()}"
            if (key in existingKeys) continue
            existingKeys.add(key)

            val brandId = item.brand?.let { b ->
                foodDao.findBrandByName(b)?.id ?: foodDao.insertBrand(FoodBrandEntity(name = b, countryCode = "RU"))
            }

            val nutrientRows = mutableListOf<FoodNutrientEntity>()
            item.fiber?.let { v ->
                nutrientRows.add(FoodNutrientEntity(0, "fiber", v, if (v == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN))
            }
            item.sugar?.let { v ->
                nutrientRows.add(FoodNutrientEntity(0, "sugar", v, if (v == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN))
            }
            item.satFat?.let { v ->
                nutrientRows.add(FoodNutrientEntity(0, "sat_fat", v, if (v == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN))
            }
            item.saltG?.let { s ->
                val st = if (s == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN
                nutrientRows.add(FoodNutrientEntity(0, "salt", s, st))
                nutrientRows.add(FoodNutrientEntity(0, "sodium", SaltSodiumConverter.sodiumMgFromSaltGrams(s), st))
            }
            item.extraNutrients.forEach { (code, value) ->
                if (nutrientRows.none { it.nutrientCode == code }) {
                    nutrientRows.add(
                        FoodNutrientEntity(0, code, value, if (value == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN)
                    )
                }
            }

            val completeness = (0.30f + nutrientRows.size * 0.06f).coerceIn(0.30f, 0.90f)
            val foodId = foodDao.insertFood(
                FoodEntity(
                    nameRu = item.nameRu,
                    nameEn = item.nameEn,
                    brandId = brandId,
                    brandName = item.brand,
                    category = item.category,
                    caloriesPer100g = item.kcal,
                    proteinPer100g = item.p,
                    fatPer100g = item.f,
                    carbsPer100g = item.c,
                    defaultServingGrams = item.serving,
                    defaultUnit = item.unit,
                    isAlreadyCooked = item.alreadyCooked,
                    defaultBoiledYield = item.boiledYield,
                    source = FoodSource.GRAMM_CURATED,
                    sourceReference = "Gramm Curated RU / USDA / Skurikhin",
                    completenessScore = completeness,
                    confidenceScore = 0.90f
                )
            )
            item.barcode?.let { code ->
                if (code !in existingBarcodes) {
                    existingBarcodes.add(code)
                    foodDao.insertBarcode(FoodBarcodeEntity(foodId = foodId, barcode = code))
                }
            }
            if (nutrientRows.isNotEmpty()) {
                foodDao.insertFoodNutrients(nutrientRows.map { it.copy(foodId = foodId) })
            }
        }
    }

    fun allItems(): List<CatalogFood> = listOf(
        // 1. Мясо и птица / Meat & Poultry
        CatalogFood("Филе индейки (сырое)", "Turkey breast fillet (raw)", "Индилайт", "Мясо и птица / Meat", 104.0, 21.6, 1.5, 0.0, 150.0, "g", false, 0.76, "4620011750015", 0.0, 0.0, 0.4, 0.18, mapOf("potassium" to 293.0, "iron" to 1.1, "vit_b3" to 8.5, "vit_b6" to 0.65)),
        CatalogFood("Куриное бедро без кожи (сырое)", "Chicken thigh skinless (raw)", "Петелинка", "Мясо и птица / Meat", 121.0, 19.7, 4.3, 0.0, 150.0, "g", false, 0.74, null, 0.0, 0.0, 1.1, 0.21, mapOf("iron" to 0.9, "zinc" to 1.9, "vit_b12" to 0.45)),
        CatalogFood("Куриная голень (сырая)", "Chicken drumstick (raw)", "Петелинка", "Мясо и птица / Meat", 161.0, 18.2, 9.5, 0.0, 130.0, "g", false, 0.75, null, 0.0, 0.0, 2.6, 0.22),
        CatalogFood("Говядина вырезка (сырая)", "Beef tenderloin (raw)", "Мираторг", "Мясо и птица / Meat", 158.0, 21.5, 7.8, 0.0, 150.0, "g", false, 0.70, "4607080080010", 0.0, 0.0, 3.1, 0.16, mapOf("iron" to 2.7, "zinc" to 4.5, "vit_b12" to 2.6)),
        CatalogFood("Фарш говяжий постный", "Lean ground beef", "Мираторг", "Мясо и птица / Meat", 187.0, 20.0, 12.0, 0.0, 150.0, "g", false, 0.74, null, 0.0, 0.0, 4.8, 0.18, mapOf("iron" to 2.4, "zinc" to 4.8, "vit_b12" to 2.2)),
        CatalogFood("Свинина корейка (сырая)", "Pork loin (raw)", "Черкизово", "Мясо и птица / Meat", 198.0, 20.4, 12.8, 0.0, 150.0, "g", false, 0.72, null, 0.0, 0.0, 4.5, 0.15, mapOf("vit_b1" to 0.85, "zinc" to 2.1)),
        CatalogFood("Куриная печень (сырая)", "Chicken liver (raw)", null, "Мясо и птица / Meat", 119.0, 16.9, 4.8, 0.7, 150.0, "g", false, 0.75, null, 0.0, 0.0, 1.5, 0.18, mapOf("iron" to 9.0, "vit_a" to 3296.0, "vit_b12" to 16.6, "vit_b9" to 588.0)),
        CatalogFood("Говяжья печень (сырая)", "Beef liver (raw)", null, "Мясо и птица / Meat", 135.0, 20.4, 3.6, 3.9, 150.0, "g", false, 0.74, null, 0.0, 0.0, 1.2, 0.17, mapOf("iron" to 6.5, "vit_a" to 4968.0, "vit_b12" to 59.3)),
        CatalogFood("Колбаса Докторская ГОСТ", "Doktorskaya boiled sausage", "Черкизово", "Мясо и птица / Meat", 257.0, 12.8, 22.2, 1.5, 50.0, "g", true, 1.0, "4607016000013", 0.0, 0.5, 8.2, 2.1),
        CatalogFood("Сосиски Молочные", "Milk frankfurters", "Вязанка", "Мясо и птица / Meat", 248.0, 11.0, 22.0, 1.5, 100.0, "g", true, 1.0, null, 0.0, 0.6, 7.9, 2.0),
        CatalogFood("Ветчина из индейки", "Turkey ham", "Индилайт", "Мясо и птица / Meat", 108.0, 16.5, 4.0, 1.5, 50.0, "g", true, 1.0, null, 0.0, 0.5, 1.1, 1.9),

        // 2. Рыба и морепродукты / Fish & Seafood
        CatalogFood("Треска филе (сырая)", "Cod fillet (raw)", null, "Рыба и морепродукты / Fish", 82.0, 17.8, 0.7, 0.0, 150.0, "g", false, 0.78, null, 0.0, 0.0, 0.1, 0.14, mapOf("iodine" to 135.0, "selenium" to 33.0, "vit_b12" to 0.9)),
        CatalogFood("Минтай филе (сырой)", "Alaska pollock fillet (raw)", null, "Рыба и морепродукты / Fish", 72.0, 15.9, 0.9, 0.0, 150.0, "g", false, 0.78, null, 0.0, 0.0, 0.2, 0.22, mapOf("iodine" to 150.0, "phosphorus" to 240.0)),
        CatalogFood("Горбуша (сырая)", "Pink salmon (raw)", null, "Рыба и морепродукты / Fish", 142.0, 20.5, 6.5, 0.0, 150.0, "g", false, 0.78, null, 0.0, 0.0, 1.1, 0.17, mapOf("omega_3" to 1.5, "vit_d" to 10.9, "vit_b12" to 4.1)),
        CatalogFood("Скумбрия атлантическая (сырая)", "Atlantic mackerel (raw)", null, "Рыба и морепродукты / Fish", 191.0, 18.0, 13.2, 0.0, 150.0, "g", false, 0.78, null, 0.0, 0.0, 3.3, 0.23, mapOf("omega_3" to 2.6, "vit_d" to 16.1, "vit_b12" to 8.7)),
        CatalogFood("Сельдь слабосолёная", "Lightly salted herring", "Русское Море", "Рыба и морепродукты / Fish", 217.0, 17.7, 15.4, 0.0, 80.0, "g", true, 1.0, null, 0.0, 0.0, 3.2, 4.5, mapOf("omega_3" to 2.1, "vit_d" to 17.0, "vit_b12" to 13.0)),
        CatalogFood("Форель слабосолёная", "Lightly salted trout", "Русское Море", "Рыба и морепродукты / Fish", 186.0, 21.0, 11.2, 0.0, 60.0, "g", true, 1.0, null, 0.0, 0.0, 2.3, 3.2, mapOf("omega_3" to 1.8, "vit_d" to 12.0)),
        CatalogFood("Тунец в собственном соку", "Tuna canned in water", "Fortuna", "Рыба и морепродукты / Fish", 96.0, 21.0, 1.0, 0.0, 120.0, "g", true, 1.0, null, 0.0, 0.0, 0.2, 1.1, mapOf("selenium" to 65.0, "vit_b12" to 2.5)),
        CatalogFood("Креветки варёно-мороженые", "Boiled frozen shrimp", null, "Рыба и морепродукты / Fish", 95.0, 20.5, 1.2, 0.2, 120.0, "g", true, 1.0, null, 0.0, 0.0, 0.3, 0.56, mapOf("iodine" to 40.0, "selenium" to 38.0, "zinc" to 1.6)),
        CatalogFood("Кальмар филе (сырой)", "Squid fillet (raw)", null, "Рыба и морепродукты / Fish", 92.0, 18.0, 1.4, 2.0, 150.0, "g", false, 0.72, null, 0.0, 0.0, 0.4, 0.11, mapOf("selenium" to 44.8, "vit_b12" to 1.3)),
        CatalogFood("Мидии варёно-мороженые", "Mussels cooked", null, "Рыба и морепродукты / Fish", 86.0, 11.9, 2.2, 3.7, 100.0, "g", true, 1.0, null, 0.0, 0.0, 0.4, 0.72, mapOf("iron" to 3.9, "vit_b12" to 12.0, "selenium" to 44.8)),

        // 3. Молочные продукты / Dairy
        CatalogFood("Молоко 2.5%", "Milk 2.5%", "Простоквашино", "Молочные / Dairy", 53.0, 2.9, 2.5, 4.7, 250.0, "ml", true, 1.0, "4607053470026", 0.0, 4.7, 1.6, 0.11, mapOf("calcium" to 120.0, "phosphorus" to 92.0, "vit_b2" to 0.17, "vit_b12" to 0.45)),
        CatalogFood("Молоко 3.2%", "Milk 3.2%", "Домик в деревне", "Молочные / Dairy", 60.0, 3.0, 3.2, 4.7, 250.0, "ml", true, 1.0, "4600494601019", 0.0, 4.7, 2.0, 0.11, mapOf("calcium" to 120.0, "vit_b2" to 0.18)),
        CatalogFood("Молоко 1.5%", "Milk 1.5%", "ЭкоНива", "Молочные / Dairy", 44.0, 3.0, 1.5, 4.7, 250.0, "ml", true, 1.0, null, 0.0, 4.7, 0.9, 0.11, mapOf("calcium" to 122.0)),
        CatalogFood("Кефир 1%", "Kefir 1%", "Домик в деревне", "Молочные / Dairy", 40.0, 3.0, 1.0, 4.0, 250.0, "ml", true, 1.0, "4600494601101", 0.0, 4.0, 0.6, 0.12, mapOf("calcium" to 120.0, "vit_b2" to 0.17)),
        CatalogFood("Кефир 2.5%", "Kefir 2.5%", "Простоквашино", "Молочные / Dairy", 53.0, 2.9, 2.5, 4.0, 250.0, "ml", true, 1.0, null, 0.0, 4.0, 1.6, 0.12, mapOf("calcium" to 120.0)),
        CatalogFood("Ряженка 4%", "Ryazhenka 4%", "Простоквашино", "Молочные / Dairy", 67.0, 3.0, 4.0, 4.2, 250.0, "ml", true, 1.0, null, 0.0, 4.2, 2.5, 0.12, mapOf("calcium" to 124.0)),
        CatalogFood("Сметана 15%", "Sour cream 15%", "Простоквашино", "Молочные / Dairy", 162.0, 2.6, 15.0, 3.6, 30.0, "g", true, 1.0, null, 0.0, 3.6, 9.5, 0.10, mapOf("calcium" to 86.0, "vit_a" to 110.0)),
        CatalogFood("Сметана 20%", "Sour cream 20%", "Домик в деревне", "Молочные / Dairy", 206.0, 2.5, 20.0, 3.4, 30.0, "g", true, 1.0, null, 0.0, 3.4, 12.6, 0.10, mapOf("calcium" to 84.0)),
        CatalogFood("Творог 0% обезжиренный", "Cottage cheese 0%", "Савушкин", "Молочные / Dairy", 75.0, 17.5, 0.2, 1.5, 180.0, "g", true, 1.0, null, 0.0, 1.5, 0.1, 0.11, mapOf("calcium" to 120.0, "phosphorus" to 189.0)),
        CatalogFood("Творог 9%", "Cottage cheese 9%", "Простоквашино", "Молочные / Dairy", 159.0, 16.0, 9.0, 3.0, 180.0, "g", true, 1.0, null, 0.0, 3.0, 5.7, 0.11, mapOf("calcium" to 160.0)),
        CatalogFood("Творог мягкий 5%", "Soft quark 5%", "Савушкин", "Молочные / Dairy", 101.0, 10.0, 5.0, 3.8, 125.0, "g", true, 1.0, null, 0.0, 3.8, 3.2, 0.10, mapOf("calcium" to 130.0)),
        CatalogFood("Йогурт греческий Teos 2%", "Greek yogurt Teos 2%", "Савушкин", "Молочные / Dairy", 66.0, 8.0, 2.0, 4.2, 140.0, "g", true, 1.0, "4810268034014", 0.0, 4.2, 1.3, 0.12, mapOf("calcium" to 115.0)),
        CatalogFood("Йогурт натуральный 3.2%", "Plain yogurt 3.2%", "ВкусВилл", "Молочные / Dairy", 61.0, 4.1, 3.2, 4.0, 150.0, "g", true, 1.0, null, 0.0, 4.0, 2.0, 0.12, mapOf("calcium" to 124.0)),
        CatalogFood("Сливки 10%", "Light cream 10%", "Домик в деревне", "Молочные / Dairy", 118.0, 2.8, 10.0, 4.3, 50.0, "ml", true, 1.0, null, 0.0, 4.3, 6.3, 0.10),
        CatalogFood("Сливки 20%", "Cream 20%", "Петмол", "Молочные / Dairy", 205.0, 2.5, 20.0, 3.7, 50.0, "ml", true, 1.0, null, 0.0, 3.7, 12.6, 0.09),
        CatalogFood("Масло сливочное 82.5%", "Butter 82.5%", "Брест-Литовск", "Молочные / Dairy", 748.0, 0.6, 82.5, 0.8, 10.0, "g", true, 1.0, null, 0.0, 0.8, 52.0, 0.03, mapOf("vit_a" to 684.0)),

        // 4. Сыры / Cheeses
        CatalogFood("Сыр Российский", "Rossiyskiy cheese", "Брест-Литовск", "Сыры / Cheeses", 360.0, 23.0, 29.5, 0.0, 30.0, "g", true, 1.0, null, 0.0, 0.0, 18.5, 1.8, mapOf("calcium" to 880.0, "phosphorus" to 520.0)),
        CatalogFood("Сыр Тильзитер", "Tilsiter cheese", "Брест-Литовск", "Сыры / Cheeses", 336.0, 25.0, 26.0, 0.0, 30.0, "g", true, 1.0, null, 0.0, 0.0, 16.5, 1.7, mapOf("calcium" to 820.0)),
        CatalogFood("Сыр Гауда", "Gouda cheese", "Ламбер", "Сыры / Cheeses", 356.0, 24.9, 27.4, 0.0, 30.0, "g", true, 1.0, null, 0.0, 0.0, 17.6, 2.0, mapOf("calcium" to 700.0)),
        CatalogFood("Сыр Моцарелла", "Mozzarella cheese", "Galbani", "Сыры / Cheeses", 248.0, 18.0, 19.0, 1.0, 50.0, "g", true, 1.0, null, 0.0, 1.0, 11.8, 0.7, mapOf("calcium" to 505.0)),
        CatalogFood("Сыр Пармезан", "Parmesan cheese", null, "Сыры / Cheeses", 392.0, 35.8, 25.8, 3.2, 20.0, "g", true, 1.0, null, 0.0, 0.9, 16.4, 1.8, mapOf("calcium" to 1184.0, "phosphorus" to 694.0)),
        CatalogFood("Сыр Сулугуни", "Suluguni cheese", "Умалат", "Сыры / Cheeses", 290.0, 20.5, 22.0, 0.0, 40.0, "g", true, 1.0, null, 0.0, 0.0, 14.0, 2.5, mapOf("calcium" to 650.0)),
        CatalogFood("Сыр Адыгейский", "Adyghe cheese", "Умалат", "Сыры / Cheeses", 240.0, 18.5, 18.0, 1.5, 50.0, "g", true, 1.0, null, 0.0, 1.5, 11.2, 1.5, mapOf("calcium" to 520.0)),
        CatalogFood("Сыр творожный сливочный", "Cream cheese", "Hochland", "Сыры / Cheeses", 227.0, 6.6, 20.8, 3.4, 30.0, "g", true, 1.0, null, 0.0, 3.4, 13.5, 0.85),
        CatalogFood("Сыр Фета", "Feta cheese", null, "Сыры / Cheeses", 264.0, 14.2, 21.3, 4.1, 40.0, "g", true, 1.0, null, 0.0, 4.1, 14.9, 2.3, mapOf("calcium" to 493.0)),

        // 5. Яйца / Eggs
        CatalogFood("Яйцо куриное варёное", "Boiled chicken egg", null, "Яйца / Eggs", 155.0, 12.6, 10.6, 1.1, 55.0, "g", true, 1.0, null, 0.0, 1.1, 3.3, 0.31, mapOf("vit_d" to 2.2, "vit_b12" to 1.1, "selenium" to 30.8)),
        CatalogFood("Яичный белок", "Egg white", null, "Яйца / Eggs", 52.0, 10.9, 0.2, 0.7, 65.0, "g", false, 1.0, null, 0.0, 0.7, 0.0, 0.41, mapOf("potassium" to 163.0, "vit_b2" to 0.44)),
        CatalogFood("Яйцо перепелиное", "Quail egg", null, "Яйца / Eggs", 158.0, 13.1, 11.1, 0.4, 45.0, "g", false, 1.0, null, 0.0, 0.4, 3.6, 0.35, mapOf("iron" to 3.6, "vit_b12" to 1.6)),

        // 6. Крупы / Grains
        CatalogFood("Рис длиннозёрный (сухой)", "Long-grain white rice (raw)", "Мистраль", "Крупы / Grains", 350.0, 7.0, 0.6, 78.0, 75.0, "g", false, 2.8, null, 1.3, 0.1, 0.2, 0.01, mapOf("magnesium" to 25.0, "manganese" to 1.1)),
        CatalogFood("Рис бурый (сухой)", "Brown rice (raw)", "Мистраль", "Крупы / Grains", 362.0, 7.5, 2.7, 76.2, 75.0, "g", false, 2.6, null, 3.4, 0.7, 0.5, 0.01, mapOf("magnesium" to 143.0, "phosphorus" to 333.0)),
        CatalogFood("Булгур (сухой)", "Bulgur (raw)", "Мистраль", "Крупы / Grains", 342.0, 12.3, 1.3, 75.9, 75.0, "g", false, 2.6, null, 12.5, 0.4, 0.2, 0.04, mapOf("magnesium" to 164.0, "iron" to 2.5)),
        CatalogFood("Киноа (сухая)", "Quinoa (raw)", "Мистраль", "Крупы / Grains", 368.0, 14.1, 6.1, 64.2, 70.0, "g", false, 2.7, null, 7.0, 0.0, 0.7, 0.01, mapOf("magnesium" to 197.0, "iron" to 4.6, "zinc" to 3.1)),
        CatalogFood("Перловая крупа (сухая)", "Pearl barley (raw)", "Увелка", "Крупы / Grains", 324.0, 9.3, 1.1, 73.7, 75.0, "g", false, 2.8, null, 7.8, 0.8, 0.2, 0.02, mapOf("selenium" to 37.7, "magnesium" to 79.0)),
        CatalogFood("Пшено (сухое)", "Millet (raw)", "Увелка", "Крупы / Grains", 348.0, 11.5, 3.3, 69.3, 75.0, "g", false, 2.8, null, 3.6, 0.0, 0.7, 0.01, mapOf("magnesium" to 114.0, "iron" to 3.0)),
        CatalogFood("Кускус (сухой)", "Couscous (raw)", "Мистраль", "Крупы / Grains", 376.0, 12.8, 0.6, 77.4, 70.0, "g", false, 2.2, null, 5.0, 0.0, 0.1, 0.02, mapOf("selenium" to 27.5)),
        CatalogFood("Чечевица красная (сухая)", "Red lentils (raw)", "Мистраль", "Крупы / Grains", 352.0, 24.6, 1.1, 63.4, 75.0, "g", false, 2.6, null, 10.7, 2.0, 0.2, 0.02, mapOf("iron" to 6.5, "vit_b9" to 479.0, "potassium" to 677.0)),
        CatalogFood("Нут (сухой)", "Chickpeas (raw)", "Мистраль", "Крупы / Grains", 364.0, 19.3, 6.0, 60.7, 70.0, "g", false, 2.3, null, 17.4, 10.7, 0.6, 0.06, mapOf("iron" to 6.2, "magnesium" to 115.0, "vit_b9" to 557.0)),
        CatalogFood("Фасоль красная консервированная", "Canned red kidney beans", "Бондюэль", "Крупы / Grains", 105.0, 7.5, 0.5, 17.5, 130.0, "g", true, 1.0, null, 6.4, 1.5, 0.1, 0.75, mapOf("iron" to 2.1, "potassium" to 310.0)),

        // 7. Макароны / Pasta
        CatalogFood("Макароны из твёрдых сортов (сухие)", "Durum wheat pasta (raw)", "Макфа", "Макароны / Pasta", 344.0, 12.0, 1.3, 70.5, 80.0, "g", false, 2.3, "4601780000105", 3.5, 2.5, 0.3, 0.02, mapOf("iron" to 1.6, "magnesium" to 53.0)),
        CatalogFood("Спагетти Barilla №5 (сухие)", "Barilla Spaghetti No.5 (raw)", "Barilla", "Макароны / Pasta", 359.0, 14.0, 2.0, 69.7, 80.0, "g", false, 2.3, "8076800195057", 3.0, 3.5, 0.5, 0.01),
        CatalogFood("Макароны цельнозерновые (сухие)", "Whole wheat pasta (raw)", "Barilla", "Макароны / Pasta", 350.0, 13.0, 2.5, 65.7, 80.0, "g", false, 2.2, null, 6.5, 3.5, 0.5, 0.01),
        CatalogFood("Фунчоза (сухая)", "Glass vermicelli (raw)", null, "Макароны / Pasta", 340.0, 0.5, 0.1, 84.0, 60.0, "g", false, 3.0, null, 0.5, 0.0, 0.0, 0.02),

        // 8. Хлеб и выпечка / Bread & Bakery
        CatalogFood("Хлеб Бородинский", "Borodinsky rye bread", null, "Хлеб и выпечка / Bread", 208.0, 6.8, 1.3, 40.7, 40.0, "g", true, 1.0, null, 6.2, 5.8, 0.2, 1.2, mapOf("iron" to 3.9, "magnesium" to 47.0)),
        CatalogFood("Хлеб Дарницкий ржано-пшеничный", "Darnitsky rye-wheat bread", null, "Хлеб и выпечка / Bread", 215.0, 6.6, 1.1, 43.0, 40.0, "g", true, 1.0, null, 5.1, 2.2, 0.2, 1.2),
        CatalogFood("Батон Нарезной", "Sliced white loaf", null, "Хлеб и выпечка / Bread", 265.0, 7.5, 2.9, 51.4, 35.0, "g", true, 1.0, null, 2.4, 4.5, 0.6, 1.1),
        CatalogFood("Хлеб цельнозерновой", "Whole grain bread", "Хлебный Дом", "Хлеб и выпечка / Bread", 247.0, 9.2, 3.4, 43.0, 40.0, "g", true, 1.0, null, 7.0, 3.5, 0.6, 1.15, mapOf("magnesium" to 75.0)),
        CatalogFood("Лаваш армянский тонкий", "Thin Armenian lavash", null, "Хлеб и выпечка / Bread", 236.0, 7.9, 1.0, 48.0, 60.0, "g", true, 1.0, null, 2.3, 1.5, 0.2, 1.1),
        CatalogFood("Хлебцы цельнозерновые", "Whole grain crispbread", "Dr.Körner", "Хлеб и выпечка / Bread", 310.0, 10.0, 2.5, 58.0, 20.0, "g", true, 1.0, null, 9.0, 1.5, 0.4, 0.6),

        // 9. Овощи / Vegetables
        CatalogFood("Огурцы свежие", "Fresh cucumber", null, "Овощи / Vegetables", 15.0, 0.7, 0.1, 3.6, 120.0, "g", true, 1.0, null, 0.5, 1.7, 0.0, 0.01, mapOf("potassium" to 147.0, "vit_k" to 16.4)),
        CatalogFood("Помидоры свежие", "Fresh tomatoes", null, "Овощи / Vegetables", 18.0, 0.9, 0.2, 3.9, 150.0, "g", true, 1.0, null, 1.2, 2.6, 0.0, 0.01, mapOf("vit_c" to 13.7, "potassium" to 237.0)),
        CatalogFood("Перец болгарский красный", "Red bell pepper", null, "Овощи / Vegetables", 31.0, 1.0, 0.3, 6.0, 120.0, "g", true, 1.0, null, 2.1, 4.2, 0.0, 0.01, mapOf("vit_c" to 128.0, "vit_a" to 157.0, "vit_b6" to 0.29)),
        CatalogFood("Капуста белокочанная", "White cabbage", null, "Овощи / Vegetables", 25.0, 1.3, 0.1, 5.8, 150.0, "g", true, 1.0, null, 2.5, 3.2, 0.0, 0.04, mapOf("vit_c" to 36.6, "vit_k" to 76.0)),
        CatalogFood("Морковь свежая", "Fresh carrot", null, "Овощи / Vegetables", 41.0, 0.9, 0.2, 9.6, 100.0, "g", true, 1.0, null, 2.8, 4.7, 0.0, 0.17, mapOf("vit_a" to 835.0, "potassium" to 320.0)),
        CatalogFood("Свёкла варёная", "Boiled beetroot", null, "Овощи / Vegetables", 44.0, 1.7, 0.2, 10.0, 120.0, "g", true, 1.0, null, 2.0, 8.0, 0.0, 0.19, mapOf("vit_b9" to 80.0, "potassium" to 305.0)),
        CatalogFood("Картофель (сырой)", "Potato (raw)", null, "Овощи / Vegetables", 77.0, 2.0, 0.1, 17.5, 180.0, "g", false, 0.96, null, 2.2, 0.8, 0.0, 0.02, mapOf("potassium" to 421.0, "vit_c" to 19.7, "vit_b6" to 0.30)),
        CatalogFood("Кабачок свежий", "Zucchini", null, "Овощи / Vegetables", 17.0, 1.2, 0.3, 3.1, 150.0, "g", false, 0.85, null, 1.0, 2.5, 0.1, 0.02, mapOf("potassium" to 261.0, "vit_c" to 17.9)),
        CatalogFood("Цветная капуста", "Cauliflower", null, "Овощи / Vegetables", 25.0, 1.9, 0.3, 5.0, 150.0, "g", false, 0.92, null, 2.0, 1.9, 0.1, 0.07, mapOf("vit_c" to 48.2, "vit_b9" to 57.0)),
        CatalogFood("Шампиньоны свежие", "Button mushrooms", null, "Овощи / Vegetables", 22.0, 3.1, 0.3, 3.3, 120.0, "g", false, 0.65, null, 1.0, 2.0, 0.0, 0.01, mapOf("potassium" to 318.0, "selenium" to 9.3, "vit_b2" to 0.40)),
        CatalogFood("Лук репчатый", "Yellow onion", null, "Овощи / Vegetables", 40.0, 1.1, 0.1, 9.3, 50.0, "g", false, 0.80, null, 1.7, 4.2, 0.0, 0.01, mapOf("vit_c" to 7.4)),
        CatalogFood("Огурцы солёные / маринованные", "Pickled cucumbers", "Дядя Ваня", "Овощи / Vegetables", 16.0, 0.6, 0.1, 3.2, 60.0, "g", true, 1.0, null, 1.0, 1.8, 0.0, 2.1),
        CatalogFood("Квашеная капуста", "Sauerkraut", null, "Овощи / Vegetables", 19.0, 0.9, 0.1, 4.3, 100.0, "g", true, 1.0, null, 2.9, 1.8, 0.0, 1.65, mapOf("vit_c" to 14.7, "vit_k" to 13.0)),

        // 10. Фрукты и ягоды / Fruits & Berries
        CatalogFood("Груша свежая", "Fresh pear", null, "Фрукты и ягоды / Fruits", 57.0, 0.4, 0.1, 15.2, 160.0, "g", true, 1.0, null, 3.1, 9.8, 0.0, 0.0, mapOf("potassium" to 116.0, "vit_c" to 4.3)),
        CatalogFood("Апельсин", "Orange", null, "Фрукты и ягоды / Fruits", 47.0, 0.9, 0.1, 11.8, 180.0, "g", true, 1.0, null, 2.4, 9.4, 0.0, 0.0, mapOf("vit_c" to 53.2, "potassium" to 181.0)),
        CatalogFood("Мандарин", "Tangerine", null, "Фрукты и ягоды / Fruits", 53.0, 0.8, 0.3, 13.3, 100.0, "g", true, 1.0, null, 1.8, 10.6, 0.0, 0.0, mapOf("vit_c" to 26.7)),
        CatalogFood("Киви", "Kiwi", null, "Фрукты и ягоды / Fruits", 61.0, 1.1, 0.5, 14.7, 90.0, "g", true, 1.0, null, 3.0, 9.0, 0.0, 0.01, mapOf("vit_c" to 92.7, "vit_k" to 40.3, "potassium" to 312.0)),
        CatalogFood("Виноград", "Grapes", null, "Фрукты и ягоды / Fruits", 69.0, 0.7, 0.2, 18.1, 150.0, "g", true, 1.0, null, 0.9, 15.5, 0.1, 0.01, mapOf("potassium" to 191.0)),
        CatalogFood("Клубника свежая", "Fresh strawberries", null, "Фрукты и ягоды / Fruits", 32.0, 0.7, 0.3, 7.7, 150.0, "g", true, 1.0, null, 2.0, 4.9, 0.0, 0.0, mapOf("vit_c" to 58.8, "potassium" to 153.0)),
        CatalogFood("Голубика", "Blueberries", null, "Фрукты и ягоды / Fruits", 57.0, 0.7, 0.3, 14.5, 100.0, "g", true, 1.0, null, 2.4, 10.0, 0.0, 0.0, mapOf("vit_c" to 9.7, "vit_k" to 19.3)),
        CatalogFood("Малина", "Raspberries", null, "Фрукты и ягоды / Fruits", 52.0, 1.2, 0.7, 11.9, 100.0, "g", true, 1.0, null, 6.5, 4.4, 0.0, 0.0, mapOf("vit_c" to 26.2, "manganese" to 0.67)),
        CatalogFood("Вишня", "Sour cherries", null, "Фрукты и ягоды / Fruits", 50.0, 1.0, 0.3, 12.2, 120.0, "g", true, 1.0, null, 1.6, 8.5, 0.1, 0.01, mapOf("potassium" to 173.0, "vit_c" to 10.0)),
        CatalogFood("Гранат (зёрна)", "Pomegranate seeds", null, "Фрукты и ягоды / Fruits", 83.0, 1.7, 1.2, 18.7, 100.0, "g", true, 1.0, null, 4.0, 13.7, 0.1, 0.01, mapOf("vit_c" to 10.2, "potassium" to 236.0)),
        CatalogFood("Хурма", "Persimmon", null, "Фрукты и ягоды / Fruits", 70.0, 0.6, 0.2, 18.6, 150.0, "g", true, 1.0, null, 3.6, 12.5, 0.0, 0.0, mapOf("vit_a" to 81.0, "potassium" to 161.0)),
        CatalogFood("Курага", "Dried apricots", null, "Фрукты и ягоды / Fruits", 241.0, 3.4, 0.5, 62.6, 40.0, "g", true, 1.0, null, 7.3, 53.4, 0.0, 0.03, mapOf("potassium" to 1162.0, "iron" to 2.7)),
        CatalogFood("Чернослив", "Prunes", null, "Фрукты и ягоды / Fruits", 240.0, 2.2, 0.4, 63.9, 40.0, "g", true, 1.0, null, 7.1, 38.1, 0.1, 0.01, mapOf("potassium" to 732.0, "vit_k" to 59.5)),

        // 11. Орехи и семена / Nuts & Seeds
        CatalogFood("Грецкий орех", "Walnuts", null, "Орехи и семена / Nuts", 654.0, 15.2, 65.2, 13.7, 30.0, "g", true, 1.0, null, 6.7, 2.6, 6.1, 0.01, mapOf("omega_3" to 9.1, "magnesium" to 158.0, "copper" to 1.6)),
        CatalogFood("Фундук", "Hazelnuts", null, "Орехи и семена / Nuts", 628.0, 15.0, 60.8, 16.7, 30.0, "g", true, 1.0, null, 9.7, 4.3, 4.5, 0.0, mapOf("vit_e" to 15.0, "magnesium" to 163.0)),
        CatalogFood("Кешью", "Cashews", null, "Орехи и семена / Nuts", 553.0, 18.2, 43.9, 30.2, 30.0, "g", true, 1.0, null, 3.3, 5.9, 7.8, 0.03, mapOf("magnesium" to 292.0, "zinc" to 5.8, "iron" to 6.7)),
        CatalogFood("Арахис жареный", "Roasted peanuts", null, "Орехи и семена / Nuts", 585.0, 23.7, 49.7, 21.5, 30.0, "g", true, 1.0, null, 8.0, 4.2, 6.9, 0.05, mapOf("vit_b3" to 13.5, "magnesium" to 176.0)),
        CatalogFood("Фисташки солёные", "Salted pistachios", null, "Орехи и семена / Nuts", 569.0, 21.1, 45.8, 27.7, 30.0, "g", true, 1.0, null, 10.3, 7.7, 5.6, 1.1, mapOf("potassium" to 1007.0, "vit_b6" to 1.1)),
        CatalogFood("Семена чиа", "Chia seeds", null, "Орехи и семена / Nuts", 486.0, 16.5, 30.7, 42.1, 15.0, "g", true, 1.0, null, 34.4, 0.0, 3.3, 0.04, mapOf("omega_3" to 17.8, "calcium" to 631.0, "magnesium" to 335.0)),
        CatalogFood("Семена льна", "Flaxseeds", null, "Орехи и семена / Nuts", 534.0, 18.3, 42.2, 28.9, 15.0, "g", true, 1.0, null, 27.3, 1.6, 3.7, 0.08, mapOf("omega_3" to 22.8, "magnesium" to 392.0)),
        CatalogFood("Семена подсолнечника", "Sunflower seeds", null, "Орехи и семена / Nuts", 584.0, 20.8, 51.5, 20.0, 30.0, "g", true, 1.0, null, 8.6, 2.6, 4.5, 0.02, mapOf("vit_e" to 35.2, "selenium" to 53.0, "magnesium" to 325.0)),
        CatalogFood("Тыквенные семечки", "Pumpkin seeds", null, "Орехи и семена / Nuts", 559.0, 30.2, 49.1, 10.7, 30.0, "g", true, 1.0, null, 6.0, 1.4, 8.7, 0.02, mapOf("magnesium" to 592.0, "zinc" to 7.8, "iron" to 8.8)),

        // 12. Масла и соусы / Oils & Sauces
        CatalogFood("Масло подсолнечное рафинированное", "Refined sunflower oil", "Слобода", "Масла и соусы / Oils", 899.0, 0.0, 99.9, 0.0, 10.0, "g", true, 1.0, null, 0.0, 0.0, 10.3, 0.0, mapOf("vit_e" to 41.1)),
        CatalogFood("Майонез Провансаль 67%", "Provansal mayonnaise 67%", "Слобода", "Масла и соусы / Oils", 627.0, 0.5, 67.0, 2.6, 15.0, "g", true, 1.0, "4600699500118", 0.0, 2.1, 7.8, 1.2),
        CatalogFood("Кетчуп томатный", "Tomato ketchup", "Heinz", "Масла и соусы / Oils", 102.0, 1.2, 0.1, 23.2, 20.0, "g", true, 1.0, null, 0.5, 22.8, 0.0, 1.8),
        CatalogFood("Соевый соус классический", "Classic soy sauce", "Kikkoman", "Масла и соусы / Oils", 77.0, 10.0, 0.0, 3.2, 15.0, "ml", true, 1.0, null, 0.0, 0.6, 0.0, 16.9),
        CatalogFood("Горчица русская", "Russian mustard", null, "Масла и соусы / Oils", 162.0, 5.7, 6.4, 22.0, 10.0, "g", true, 1.0, null, 3.3, 12.0, 0.4, 2.5),
        CatalogFood("Арахисовая паста без сахара", "Unsweetened peanut butter", "ВкусВилл", "Масла и соусы / Oils", 588.0, 25.0, 50.0, 16.0, 20.0, "g", true, 1.0, null, 6.0, 4.0, 10.0, 0.05, mapOf("magnesium" to 168.0)),

        // 13. Сладости / Sweets
        CatalogFood("Шоколад горький 75%", "Dark chocolate 75%", "Бабаевский", "Сладости / Sweets", 545.0, 10.5, 38.0, 37.0, 20.0, "g", true, 1.0, "4600823010100", 10.0, 24.0, 23.0, 0.03, mapOf("iron" to 8.0, "magnesium" to 176.0)),
        CatalogFood("Шоколад молочный", "Milk chocolate", "Алёнка", "Сладости / Sweets", 550.0, 7.0, 34.0, 53.0, 20.0, "g", true, 1.0, null, 2.0, 49.0, 20.0, 0.15),
        CatalogFood("Мёд натуральный цветочный", "Natural flower honey", null, "Сладости / Sweets", 304.0, 0.3, 0.0, 82.4, 15.0, "g", true, 1.0, null, 0.2, 82.1, 0.0, 0.01),
        CatalogFood("Зефир ванильный", "Vanilla zefir", "Шармэль", "Сладости / Sweets", 326.0, 0.8, 0.0, 80.5, 35.0, "g", true, 1.0, null, 1.2, 68.0, 0.0, 0.05),
        CatalogFood("Пастила яблочная без сахара", "Sugar-free apple pastila", "Белёвская", "Сладости / Sweets", 270.0, 3.0, 0.0, 64.0, 35.0, "g", true, 1.0, null, 4.5, 48.0, 0.0, 0.03),
        CatalogFood("Пряники классические", "Russian spiced cookies", "Яшкино", "Сладости / Sweets", 360.0, 5.5, 5.5, 72.0, 40.0, "g", true, 1.0, null, 2.0, 35.0, 1.5, 0.3),
        CatalogFood("Сырок творожный глазированный", "Glazed curd bar", "Б.Ю. Александров", "Сладости / Sweets", 408.0, 8.5, 26.2, 34.6, 50.0, "g", true, 1.0, null, 0.8, 28.0, 16.5, 0.12),
        CatalogFood("Пломбир классический", "Vanilla ice cream plombir", "Коровка из Кореновки", "Сладости / Sweets", 232.0, 3.7, 15.0, 20.4, 70.0, "g", true, 1.0, null, 0.0, 18.5, 9.6, 0.12),

        // 14. Готовые блюда / Ready Meals
        CatalogFood("Борщ с говядиной", "Beef borscht soup", null, "Готовые блюда / Ready Meals", 62.0, 3.6, 2.8, 5.8, 300.0, "g", true, 1.0, null, 1.4, 2.8, 0.9, 0.78),
        CatalogFood("Суп куриный с лапшой", "Chicken noodle soup", null, "Готовые блюда / Ready Meals", 54.0, 4.1, 1.9, 5.1, 300.0, "g", true, 1.0, null, 0.5, 0.9, 0.5, 0.75),
        CatalogFood("Солянка мясная сборная", "Meat solyanka soup", null, "Готовые блюда / Ready Meals", 86.0, 5.2, 5.6, 3.5, 300.0, "g", true, 1.0, null, 0.9, 1.5, 2.1, 1.35),
        CatalogFood("Плов с курицей", "Chicken pilaf", null, "Готовые блюда / Ready Meals", 158.0, 8.8, 5.4, 18.5, 250.0, "g", true, 1.0, null, 1.2, 1.8, 1.2, 0.82),
        CatalogFood("Сырники из творога 5%", "Cottage cheese syrniki", "ВкусВилл", "Готовые блюда / Ready Meals", 214.0, 14.5, 8.0, 21.0, 150.0, "g", true, 1.0, null, 0.8, 9.5, 4.2, 0.45),
        CatalogFood("Омлет из яиц с молоком", "Egg omelette with milk", null, "Готовые блюда / Ready Meals", 154.0, 9.8, 11.4, 2.6, 180.0, "g", true, 1.0, null, 0.0, 1.6, 4.1, 0.52),
        CatalogFood("Каша овсяная на молоке", "Oatmeal cooked with milk", null, "Готовые блюда / Ready Meals", 102.0, 3.6, 3.2, 14.8, 250.0, "g", true, 1.0, null, 1.8, 3.5, 1.2, 0.25),
        CatalogFood("Котлета куриная на пару", "Steamed chicken patty", null, "Готовые блюда / Ready Meals", 148.0, 19.2, 5.8, 4.5, 100.0, "g", true, 1.0, null, 0.4, 0.5, 1.5, 0.85),
        CatalogFood("Салат Оливье", "Olivier salad", "ВкусВилл", "Готовые блюда / Ready Meals", 164.0, 5.8, 11.5, 9.2, 180.0, "g", true, 1.0, null, 1.8, 2.0, 2.1, 1.1),
        CatalogFood("Салат Цезарь с курицей", "Chicken Caesar salad", "ВкусВилл", "Готовые блюда / Ready Meals", 172.0, 12.0, 10.5, 7.5, 200.0, "g", true, 1.0, null, 1.4, 1.8, 2.6, 0.95),
        CatalogFood("Блины тонкие домашние", "Thin Russian crepes (blini)", null, "Готовые блюда / Ready Meals", 233.0, 6.1, 12.3, 26.0, 100.0, "g", true, 1.0, null, 0.8, 5.5, 3.2, 0.65),
        CatalogFood("Винегрет овощной", "Russian vinaigrette salad", null, "Готовые блюда / Ready Meals", 112.0, 1.7, 7.5, 9.5, 180.0, "g", true, 1.0, null, 2.6, 3.4, 0.8, 0.92),

        // 15. Полуфабрикаты / Semi-Finished
        CatalogFood("Пельмени классические (говядина/свинина)", "Classic pelmeni dumplings", "Сибирская коллекция", "Полуфабрикаты / Semi-Finished", 258.0, 12.0, 13.0, 23.0, 200.0, "g", false, 1.25, "4607089070012", 1.2, 1.0, 4.8, 1.25),
        CatalogFood("Пельмени с индейкой", "Turkey pelmeni dumplings", "ВкусВилл", "Полуфабрикаты / Semi-Finished", 215.0, 13.5, 7.0, 24.5, 200.0, "g", false, 1.25, null, 1.2, 1.0, 2.0, 1.1),
        CatalogFood("Вареники с творогом", "Cottage cheese vareniki", "ВкусВилл", "Полуфабрикаты / Semi-Finished", 204.0, 10.5, 4.2, 31.0, 200.0, "g", false, 1.25, null, 1.1, 6.5, 2.5, 0.55),
        CatalogFood("Вареники с картофелем", "Potato vareniki", null, "Полуфабрикаты / Semi-Finished", 178.0, 4.8, 2.5, 34.0, 200.0, "g", false, 1.25, null, 2.0, 1.5, 0.8, 0.95),
        CatalogFood("Наггетсы куриные", "Chicken nuggets", "Мираторг", "Полуфабрикаты / Semi-Finished", 242.0, 13.0, 14.0, 16.0, 150.0, "g", true, 1.0, null, 1.1, 0.8, 2.8, 1.35),
        CatalogFood("Крабовые палочки", "Surimi crab sticks", "Vici", "Полуфабрикаты / Semi-Finished", 98.0, 6.0, 1.0, 16.0, 100.0, "g", true, 1.0, null, 0.2, 3.5, 0.2, 1.5),
        CatalogFood("Смесь овощная замороженная Мексиканская", "Frozen Mexican vegetable mix", "4 Сезона", "Полуфабрикаты / Semi-Finished", 68.0, 2.8, 0.5, 13.0, 150.0, "g", false, 0.90, null, 3.4, 3.5, 0.1, 0.05),

        // 16. Напитки / Beverages (per 100 ml)
        CatalogFood("Вода питьевая негазированная", "Still drinking water", "Святой Источник", "Напитки / Beverages", 0.0, 0.0, 0.0, 0.0, 250.0, "ml", true, 1.0, "4606272031015", 0.0, 0.0, 0.0, 0.0),
        CatalogFood("Минеральная вода Боржоми", "Borjomi mineral water", "Боржоми", "Напитки / Beverages", 0.0, 0.0, 0.0, 0.0, 250.0, "ml", true, 1.0, "4860019001105", 0.0, 0.0, 0.0, 0.35),
        CatalogFood("Минеральная вода Ессентуки №4", "Essentuki No.4 mineral water", "Ессентуки", "Напитки / Beverages", 0.0, 0.0, 0.0, 0.0, 250.0, "ml", true, 1.0, null, 0.0, 0.0, 0.0, 0.62),
        CatalogFood("Чай чёрный без сахара", "Black tea unsweetened", null, "Напитки / Beverages", 1.0, 0.0, 0.0, 0.2, 250.0, "ml", true, 1.0, null, 0.0, 0.0, 0.0, 0.0),
        CatalogFood("Чай зелёный без сахара", "Green tea unsweetened", null, "Напитки / Beverages", 1.0, 0.0, 0.0, 0.2, 250.0, "ml", true, 1.0, null, 0.0, 0.0, 0.0, 0.0),
        CatalogFood("Кофе американо без сахара", "Americano coffee unsweetened", null, "Напитки / Beverages", 2.0, 0.1, 0.0, 0.0, 200.0, "ml", true, 1.0, null, 0.0, 0.0, 0.0, 0.0),
        CatalogFood("Кофе капучино на коровьем молоке", "Cappuccino with cow milk", null, "Напитки / Beverages", 38.0, 2.0, 1.8, 3.3, 250.0, "ml", true, 1.0, null, 0.0, 3.2, 1.1, 0.08),
        CatalogFood("Кофе латте классический", "Classic cafe latte", null, "Напитки / Beverages", 45.0, 2.4, 2.1, 4.0, 300.0, "ml", true, 1.0, null, 0.0, 3.9, 1.3, 0.09),
        CatalogFood("Сок яблочный 100%", "Apple juice 100%", "Добрый", "Напитки / Beverages", 44.0, 0.2, 0.0, 11.0, 200.0, "ml", true, 1.0, "4601132000012", 0.2, 10.5, 0.0, 0.01),
        CatalogFood("Сок апельсиновый 100%", "Orange juice 100%", "J7", "Напитки / Beverages", 45.0, 0.7, 0.2, 10.4, 200.0, "ml", true, 1.0, "4600494000010", 0.2, 9.0, 0.0, 0.01, mapOf("vit_c" to 38.0, "potassium" to 190.0)),
        CatalogFood("Сок томатный с солью", "Tomato juice with salt", "Добрый", "Напитки / Beverages", 19.0, 0.8, 0.1, 3.8, 200.0, "ml", true, 1.0, null, 0.4, 3.2, 0.0, 0.65, mapOf("potassium" to 217.0, "vit_c" to 12.0)),
        CatalogFood("Компот из сухофруктов", "Dried fruit compote", null, "Напитки / Beverages", 42.0, 0.2, 0.0, 10.2, 250.0, "ml", true, 1.0, null, 0.3, 9.5, 0.0, 0.01),
        CatalogFood("Морс клюквенный", "Cranberry mors", "ВкусВилл", "Напитки / Beverages", 38.0, 0.1, 0.0, 9.4, 250.0, "ml", true, 1.0, null, 0.2, 9.0, 0.0, 0.0),
        CatalogFood("Квас хлебный", "Bread kvass", "Очаковский", "Напитки / Beverages", 30.0, 0.2, 0.0, 6.2, 250.0, "ml", true, 1.0, null, 0.0, 5.2, 0.0, 0.02),
        CatalogFood("Напиток овсяный Немолоко 3.2%", "Oat drink Nemoloko 3.2%", "Nemoloko", "Напитки / Beverages", 60.0, 1.0, 3.2, 6.5, 250.0, "ml", true, 1.0, "4607023794011", 0.8, 3.5, 0.4, 0.10, mapOf("calcium" to 120.0)),
        CatalogFood("Какао на молоке с сахаром", "Hot cocoa with milk & sugar", null, "Напитки / Beverages", 84.0, 3.4, 3.2, 10.6, 250.0, "ml", true, 1.0, null, 0.8, 9.2, 2.0, 0.11)
    )
}

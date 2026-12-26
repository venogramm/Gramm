package com.gramm.app.data.local.seed

import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.local.entity.FoodBarcodeEntity
import com.gramm.app.data.local.entity.FoodBrandEntity
import com.gramm.app.data.local.entity.FoodEntity
import com.gramm.app.data.local.entity.FoodNutrientEntity
import com.gramm.app.domain.barcode.BarcodeNormalizer
import com.gramm.app.domain.calculator.SaltSodiumConverter
import com.gramm.app.domain.model.FoodSource
import com.gramm.app.domain.model.NutrientValueStatus

/**
 * Update 5.0 expansion (+105 curated real everyday foods across Legumes, Seafood, Cheeses,
 * Oils & Sauces, Bakery, Sports Nutrition, Ready Meals, Russian staples, Nuts/Seeds, Fruits/Veg,
 * and Dairy/Plant alternatives).
 * - Reference values per 100 g (or 100 ml for liquids) from USDA FoodData Central,
 *   Russian Reference Tables (Skurikhin / MP 2.3.1.0253-21), and open manufacturer nutrition facts.
 * - Missing micronutrients are omitted (UNKNOWN) rather than fabricated as zero.
 * - Non-destructive idempotent seeding: never duplicates or overwrites user custom foods.
 */
object ExpandedFoodsCatalogV5 {

    data class V5CatalogFood(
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

    suspend fun seedV5Catalog(db: GrammDatabase): Int {
        val foodDao = db.foodDao()
        val existingKeys = foodDao.getAllFoodsOnce().map {
            normalizeKey(it.nameRu, it.brandName)
        }.toMutableSet()
        val existingBarcodes = foodDao.getAllBarcodesOnce().map { it.barcode }.toMutableSet()

        var inserted = 0
        for (item in allItems()) {
            val key = normalizeKey(item.nameRu, item.brand)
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

            val completeness = (0.35f + nutrientRows.size * 0.06f).coerceIn(0.35f, 0.92f)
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
                    sourceReference = "USDA FDC / MP 2.3.1.0253-21 (v5)",
                    completenessScore = completeness,
                    confidenceScore = 0.92f
                )
            )
            if (nutrientRows.isNotEmpty()) {
                foodDao.insertFoodNutrients(nutrientRows.map { it.copy(foodId = foodId) })
            }
            item.barcode?.let { rawCode ->
                val normalized = BarcodeNormalizer.normalize(rawCode)?.normalizedValue ?: rawCode.trim()
                if (normalized.isNotEmpty() && normalized !in existingBarcodes) {
                    existingBarcodes.add(normalized)
                    foodDao.insertBarcode(FoodBarcodeEntity(foodId = foodId, barcode = normalized))
                }
            }
            inserted++
        }
        return inserted
    }

    private fun normalizeKey(nameRu: String, brand: String?): String =
        "${nameRu.trim().lowercase()}|${brand?.trim()?.lowercase().orEmpty()}"

    fun allItems(): List<V5CatalogFood> = listOf(
        // === LEGUMES & PLANT PROTEINS (12) ===
        V5CatalogFood("Нут отварной", "Chickpeas (Boiled)", category = "Legumes", kcal = 164.0, p = 8.9, f = 2.6, c = 27.4, serving = 150.0, fiber = 7.6, sugar = 4.8, satFat = 0.3, saltG = 0.02, extraNutrients = mapOf("iron" to 2.9, "magnesium" to 48.0, "vit_b9" to 172.0)),
        V5CatalogFood("Чечевица красная сухая", "Red Lentils (Dry)", category = "Legumes", kcal = 352.0, p = 24.6, f = 1.1, c = 63.4, serving = 70.0, alreadyCooked = false, boiledYield = 2.5, fiber = 10.7, sugar = 2.0, satFat = 0.2, saltG = 0.01, extraNutrients = mapOf("iron" to 6.5, "potassium" to 677.0)),
        V5CatalogFood("Чечевица зелёная отварная", "Green Lentils (Boiled)", category = "Legumes", kcal = 116.0, p = 9.0, f = 0.4, c = 20.1, serving = 150.0, fiber = 7.9, sugar = 1.8, satFat = 0.1, saltG = 0.01, extraNutrients = mapOf("iron" to 3.3, "vit_b9" to 181.0)),
        V5CatalogFood("Фасоль красная отварная", "Red Kidney Beans (Boiled)", category = "Legumes", kcal = 127.0, p = 8.7, f = 0.5, c = 22.8, serving = 150.0, fiber = 6.4, sugar = 0.3, satFat = 0.1, saltG = 0.01, extraNutrients = mapOf("iron" to 2.9, "potassium" to 403.0)),
        V5CatalogFood("Фасоль белая консервированная", "White Beans (Canned)", category = "Legumes", kcal = 114.0, p = 7.3, f = 0.3, c = 21.2, serving = 130.0, fiber = 4.8, sugar = 0.4, satFat = 0.1, saltG = 0.75),
        V5CatalogFood("Маш (бобы мунг) отварной", "Mung Beans (Boiled)", category = "Legumes", kcal = 105.0, p = 7.0, f = 0.4, c = 19.2, serving = 150.0, fiber = 7.6, sugar = 2.0, satFat = 0.1, saltG = 0.01),
        V5CatalogFood("Горох жёлтый колотый сухой", "Yellow Split Peas (Dry)", category = "Legumes", kcal = 341.0, p = 24.6, f = 1.2, c = 60.4, serving = 70.0, alreadyCooked = false, boiledYield = 2.6, fiber = 25.5, sugar = 8.0, satFat = 0.2, saltG = 0.04),
        V5CatalogFood("Эдамаме отварные", "Edamame (Boiled)", category = "Legumes", kcal = 121.0, p = 11.9, f = 5.2, c = 8.9, serving = 100.0, fiber = 5.2, sugar = 2.2, satFat = 0.6, saltG = 0.02, extraNutrients = mapOf("calcium" to 63.0, "iron" to 2.3)),
        V5CatalogFood("Тофу плотный натуральный", "Firm Tofu (Plain)", category = "Legumes", kcal = 144.0, p = 15.8, f = 8.7, c = 2.8, serving = 120.0, fiber = 2.3, sugar = 0.6, satFat = 1.3, saltG = 0.03, extraNutrients = mapOf("calcium" to 350.0, "iron" to 2.7)),
        V5CatalogFood("Темпе соевый", "Tempeh", category = "Legumes", kcal = 192.0, p = 20.3, f = 10.8, c = 7.6, serving = 100.0, fiber = 4.0, sugar = 0.0, satFat = 2.5, saltG = 0.02),
        V5CatalogFood("Хумус классический", "Classic Hummus", category = "Legumes", kcal = 237.0, p = 7.9, f = 17.1, c = 14.3, serving = 40.0, fiber = 6.0, sugar = 0.3, satFat = 2.4, saltG = 1.10),
        V5CatalogFood("Фалафель запечённый", "Baked Falafel", category = "Legumes", kcal = 245.0, p = 10.5, f = 9.2, c = 30.1, serving = 100.0, fiber = 6.2, saltG = 1.20),

        // === SEAFOOD & FISH (12) ===
        V5CatalogFood("Форель радужная филе", "Rainbow Trout Fillet", category = "Seafood", kcal = 141.0, p = 19.9, f = 6.2, c = 0.0, serving = 150.0, alreadyCooked = false, satFat = 1.5, saltG = 0.13, extraNutrients = mapOf("omega_3" to 1.1, "vit_d" to 15.9, "vit_b12" to 4.5)),
        V5CatalogFood("Дорадо филе", "Gilthead Bream (Dorado)", category = "Seafood", kcal = 96.0, p = 18.0, f = 2.5, c = 0.0, serving = 150.0, alreadyCooked = false, satFat = 0.6, saltG = 0.15, extraNutrients = mapOf("phosphorus" to 210.0)),
        V5CatalogFood("Сибас филе", "Sea Bass Fillet", category = "Seafood", kcal = 97.0, p = 18.4, f = 2.0, c = 0.0, serving = 150.0, alreadyCooked = false, satFat = 0.5, saltG = 0.17),
        V5CatalogFood("Скумбрия атлантическая", "Atlantic Mackerel", category = "Seafood", kcal = 205.0, p = 18.6, f = 13.9, c = 0.0, serving = 120.0, alreadyCooked = false, satFat = 3.3, saltG = 0.22, extraNutrients = mapOf("omega_3" to 2.6, "vit_d" to 16.1, "vit_b12" to 8.7)),
        V5CatalogFood("Сельдь слабосолёная", "Lightly Salted Herring", category = "Seafood", kcal = 217.0, p = 17.7, f = 15.5, c = 0.0, serving = 80.0, satFat = 3.2, saltG = 4.20, extraNutrients = mapOf("omega_3" to 1.8, "vit_d" to 11.0)),
        V5CatalogFood("Минтай филе", "Alaska Pollock Fillet", category = "Seafood", kcal = 72.0, p = 15.9, f = 0.9, c = 0.0, serving = 150.0, alreadyCooked = false, satFat = 0.2, saltG = 0.22, extraNutrients = mapOf("iodine" to 150.0, "selenium" to 36.5)),
        V5CatalogFood("Хек филе", "Hake Fillet", category = "Seafood", kcal = 86.0, p = 16.6, f = 2.2, c = 0.0, serving = 150.0, alreadyCooked = false, satFat = 0.4, saltG = 0.18),
        V5CatalogFood("Креветки варёно-мороженые", "Boiled Shrimps", category = "Seafood", kcal = 99.0, p = 24.0, f = 0.3, c = 0.2, serving = 120.0, satFat = 0.1, saltG = 0.70, extraNutrients = mapOf("selenium" to 49.5, "iodine" to 40.0)),
        V5CatalogFood("Кальмар отварной", "Boiled Squid", category = "Seafood", kcal = 110.0, p = 21.2, f = 2.2, c = 2.0, serving = 120.0, satFat = 0.5, saltG = 0.28, extraNutrients = mapOf("vit_b12" to 1.3)),
        V5CatalogFood("Мидии варёные", "Boiled Mussels", category = "Seafood", kcal = 172.0, p = 23.8, f = 4.5, c = 7.4, serving = 100.0, satFat = 0.8, saltG = 0.92, extraNutrients = mapOf("iron" to 6.7, "vit_b12" to 24.0)),
        V5CatalogFood("Икра красная лососёвая", "Red Salmon Caviar", category = "Seafood", kcal = 250.0, p = 31.5, f = 13.2, c = 1.0, serving = 25.0, satFat = 2.7, saltG = 4.50, extraNutrients = mapOf("omega_3" to 3.4, "vit_d" to 5.8)),
        V5CatalogFood("Тунец консервированный в масле", "Canned Tuna in Oil (Drained)", category = "Seafood", kcal = 198.0, p = 29.1, f = 8.2, c = 0.0, serving = 100.0, satFat = 1.5, saltG = 0.95),

        // === CHEESES (10) ===
        V5CatalogFood("Сыр Моцарелла 45%", "Mozzarella Cheese", category = "Cheese", kcal = 280.0, p = 22.2, f = 20.0, c = 2.2, serving = 50.0, satFat = 12.5, saltG = 1.25, extraNutrients = mapOf("calcium" to 505.0)),
        V5CatalogFood("Сыр Пармезан 32%", "Parmesan Cheese", category = "Cheese", kcal = 392.0, p = 35.8, f = 25.8, c = 3.2, serving = 20.0, satFat = 16.4, saltG = 1.80, extraNutrients = mapOf("calcium" to 1184.0)),
        V5CatalogFood("Сыр Фета", "Feta Cheese", category = "Cheese", kcal = 264.0, p = 14.2, f = 21.3, c = 4.1, serving = 40.0, satFat = 14.9, saltG = 2.50, extraNutrients = mapOf("calcium" to 493.0)),
        V5CatalogFood("Сыр Сулугуни", "Suluguni Cheese", category = "Cheese", kcal = 286.0, p = 20.5, f = 22.0, c = 0.4, serving = 40.0, satFat = 13.8, saltG = 2.10, extraNutrients = mapOf("calcium" to 650.0)),
        V5CatalogFood("Сыр Адыгейский", "Adygean Cheese", category = "Cheese", kcal = 240.0, p = 18.5, f = 18.0, c = 1.5, serving = 50.0, satFat = 11.2, saltG = 1.20, extraNutrients = mapOf("calcium" to 520.0)),
        V5CatalogFood("Сыр Рикотта", "Ricotta Cheese", category = "Cheese", kcal = 150.0, p = 11.3, f = 10.2, c = 3.0, serving = 60.0, satFat = 6.5, saltG = 0.30, extraNutrients = mapOf("calcium" to 207.0)),
        V5CatalogFood("Сыр Чеддер", "Cheddar Cheese", category = "Cheese", kcal = 403.0, p = 24.9, f = 33.1, c = 1.3, serving = 30.0, satFat = 21.1, saltG = 1.60, extraNutrients = mapOf("calcium" to 721.0)),
        V5CatalogFood("Сыр Гауда", "Gouda Cheese", category = "Cheese", kcal = 356.0, p = 24.9, f = 27.4, c = 2.2, serving = 30.0, satFat = 17.6, saltG = 2.05, extraNutrients = mapOf("calcium" to 700.0)),
        V5CatalogFood("Сыр Творожный сливочный", "Cream Cheese", category = "Cheese", kcal = 253.0, p = 6.0, f = 24.0, c = 3.4, serving = 25.0, satFat = 15.2, saltG = 0.85),
        V5CatalogFood("Сыр Лёгкий 15%", "Light Cheese 15%", category = "Cheese", kcal = 225.0, p = 30.0, f = 11.5, c = 0.0, serving = 40.0, satFat = 7.1, saltG = 1.70, extraNutrients = mapOf("calcium" to 800.0)),

        // === OILS, FATS & SAUCES (12) ===
        V5CatalogFood("Масло подсолнечное рафинированное", "Refined Sunflower Oil", category = "Oils & Sauces", kcal = 884.0, p = 0.0, f = 100.0, c = 0.0, serving = 10.0, satFat = 10.3, saltG = 0.0, extraNutrients = mapOf("vit_e" to 41.1)),
        V5CatalogFood("Масло льняное", "Flaxseed Oil", category = "Oils & Sauces", kcal = 884.0, p = 0.0, f = 100.0, c = 0.0, serving = 10.0, satFat = 9.0, saltG = 0.0, extraNutrients = mapOf("omega_3" to 53.3)),
        V5CatalogFood("Масло кокосовое", "Coconut Oil", category = "Oils & Sauces", kcal = 862.0, p = 0.0, f = 99.1, c = 0.0, serving = 10.0, satFat = 82.5, saltG = 0.0),
        V5CatalogFood("Масло топлёное Гхи", "Ghee Clarified Butter", category = "Oils & Sauces", kcal = 876.0, p = 0.0, f = 99.5, c = 0.0, serving = 10.0, satFat = 61.9, saltG = 0.0),
        V5CatalogFood("Соевый соус классический", "Classic Soy Sauce", category = "Oils & Sauces", kcal = 53.0, p = 8.1, f = 0.6, c = 4.9, serving = 15.0, unit = "ml", sugar = 0.4, saltG = 14.0),
        V5CatalogFood("Соус Терияки", "Teriyaki Sauce", category = "Oils & Sauces", kcal = 89.0, p = 5.9, f = 0.0, c = 15.6, serving = 20.0, unit = "ml", sugar = 14.0, saltG = 9.5),
        V5CatalogFood("Кетчуп томатный", "Tomato Ketchup", category = "Oils & Sauces", kcal = 101.0, p = 1.3, f = 0.1, c = 25.0, serving = 20.0, sugar = 21.3, saltG = 2.3),
        V5CatalogFood("Майонез Провансаль 67%", "Mayonnaise 67%", category = "Oils & Sauces", kcal = 624.0, p = 2.8, f = 67.0, c = 2.6, serving = 15.0, satFat = 9.8, saltG = 1.4),
        V5CatalogFood("Горчица русская", "Russian Mustard", category = "Oils & Sauces", kcal = 162.0, p = 5.7, f = 6.4, c = 22.0, serving = 10.0, saltG = 2.8),
        V5CatalogFood("Соус Песто базиликовый", "Basil Pesto Sauce", category = "Oils & Sauces", kcal = 420.0, p = 5.0, f = 41.0, c = 6.5, serving = 20.0, satFat = 6.8, saltG = 2.1),
        V5CatalogFood("Томатная паста 25%", "Tomato Paste", category = "Oils & Sauces", kcal = 82.0, p = 4.3, f = 0.5, c = 18.9, serving = 30.0, fiber = 4.1, sugar = 12.2, saltG = 0.25),
        V5CatalogFood("Тахини (кунжутная паста)", "Tahini Sesame Paste", category = "Oils & Sauces", kcal = 595.0, p = 17.0, f = 53.8, c = 21.2, serving = 15.0, fiber = 9.3, satFat = 7.5, saltG = 0.28, extraNutrients = mapOf("calcium" to 426.0)),

        // === BAKERY & GRAINS (12) ===
        V5CatalogFood("Хлеб Бородинский", "Borodinsky Rye Bread", category = "Bakery", kcal = 208.0, p = 6.8, f = 1.3, c = 40.7, serving = 35.0, fiber = 5.6, sugar = 6.2, saltG = 1.35),
        V5CatalogFood("Хлеб цельнозерновой", "Whole Grain Bread", category = "Bakery", kcal = 247.0, p = 10.7, f = 3.4, c = 41.3, serving = 35.0, fiber = 6.8, sugar = 4.3, saltG = 1.15),
        V5CatalogFood("Лаваш армянский тонкий", "Thin Armenian Lavash", category = "Bakery", kcal = 236.0, p = 7.9, f = 1.0, c = 47.6, serving = 60.0, fiber = 2.2, saltG = 1.10),
        V5CatalogFood("Хлебцы ржаные цельнозерновые", "Wholegrain Rye Crispbread", category = "Bakery", kcal = 315.0, p = 10.2, f = 2.1, c = 59.0, serving = 20.0, fiber = 15.0, saltG = 1.20),
        V5CatalogFood("Булгур отварной", "Cooked Bulgur", category = "Grains", kcal = 83.0, p = 3.1, f = 0.2, c = 18.6, serving = 150.0, fiber = 4.5, saltG = 0.01),
        V5CatalogFood("Киноа отварная", "Cooked Quinoa", category = "Grains", kcal = 120.0, p = 4.4, f = 1.9, c = 21.3, serving = 150.0, fiber = 2.8, saltG = 0.02, extraNutrients = mapOf("magnesium" to 64.0, "iron" to 1.5)),
        V5CatalogFood("Кускус отварной", "Cooked Couscous", category = "Grains", kcal = 112.0, p = 3.8, f = 0.2, c = 23.2, serving = 150.0, fiber = 1.4, saltG = 0.01),
        V5CatalogFood("Перловка отварная", "Cooked Pearl Barley", category = "Grains", kcal = 123.0, p = 2.3, f = 0.4, c = 28.2, serving = 150.0, fiber = 3.8, saltG = 0.01),
        V5CatalogFood("Пшено отварное", "Cooked Millet", category = "Grains", kcal = 119.0, p = 3.5, f = 1.0, c = 23.7, serving = 150.0, fiber = 1.3, saltG = 0.01),
        V5CatalogFood("Рис бурый отварной", "Cooked Brown Rice", category = "Grains", kcal = 112.0, p = 2.6, f = 0.9, c = 23.5, serving = 150.0, fiber = 1.8, saltG = 0.01),
        V5CatalogFood("Макароны из твёрдых сортов (отварные)", "Durum Wheat Pasta (Cooked)", category = "Grains", kcal = 131.0, p = 5.0, f = 1.1, c = 25.0, serving = 180.0, fiber = 1.8, saltG = 0.01),
        V5CatalogFood("Соба гречневая лапша (отварная)", "Buckwheat Soba Noodles (Cooked)", category = "Grains", kcal = 99.0, p = 5.1, f = 0.1, c = 21.4, serving = 150.0, fiber = 1.5, saltG = 0.15),

        // === SPORTS NUTRITION (10) ===
        V5CatalogFood("Сывороточный протеин (концентрат)", "Whey Protein Concentrate", category = "Sports Nutrition", kcal = 395.0, p = 78.0, f = 6.0, c = 7.0, serving = 30.0, sugar = 5.0, satFat = 3.5, saltG = 0.50, extraNutrients = mapOf("calcium" to 450.0)),
        V5CatalogFood("Изолят сывороточного протеина", "Whey Protein Isolate", category = "Sports Nutrition", kcal = 370.0, p = 86.0, f = 1.5, c = 2.5, serving = 30.0, sugar = 1.5, satFat = 0.8, saltG = 0.45),
        V5CatalogFood("Казеиновый протеин", "Micellar Casein Protein", category = "Sports Nutrition", kcal = 365.0, p = 78.0, f = 2.5, c = 7.5, serving = 30.0, sugar = 3.5, saltG = 0.55, extraNutrients = mapOf("calcium" to 1200.0)),
        V5CatalogFood("Гороховый протеин изолят", "Pea Protein Isolate", category = "Sports Nutrition", kcal = 375.0, p = 80.0, f = 5.0, c = 3.5, serving = 30.0, fiber = 2.0, saltG = 1.80, extraNutrients = mapOf("iron" to 18.0)),
        V5CatalogFood("Протеиновый батончик без сахара (60г)", "Sugar-Free Protein Bar", category = "Sports Nutrition", kcal = 315.0, p = 33.0, f = 11.0, c = 14.0, serving = 60.0, fiber = 22.0, sugar = 2.0, satFat = 4.5, saltG = 0.40),
        V5CatalogFood("Протеиновое печенье (40г)", "Protein Cookie", category = "Sports Nutrition", kcal = 340.0, p = 25.0, f = 12.0, c = 28.0, serving = 40.0, fiber = 12.0, sugar = 3.0, saltG = 0.45),
        V5CatalogFood("Креатин моногидрат", "Creatine Monohydrate", category = "Sports Nutrition", kcal = 0.0, p = 0.0, f = 0.0, c = 0.0, serving = 5.0, saltG = 0.0),
        V5CatalogFood("Изотоник спортивный напиток", "Isotonic Sports Drink", category = "Sports Nutrition", kcal = 26.0, p = 0.0, f = 0.0, c = 6.2, serving = 500.0, unit = "ml", sugar = 5.8, saltG = 0.12),
        V5CatalogFood("Гейнер углеводно-белковый", "Mass Gainer Powder", category = "Sports Nutrition", kcal = 385.0, p = 22.0, f = 4.0, c = 65.0, serving = 100.0, sugar = 12.0, saltG = 0.40),
        V5CatalogFood("Арахисовая паста без сахара", "Unsweetened Peanut Butter", category = "Sports Nutrition", kcal = 588.0, p = 25.1, f = 50.4, c = 16.1, serving = 20.0, fiber = 6.0, sugar = 4.0, satFat = 10.3, saltG = 0.04, extraNutrients = mapOf("magnesium" to 154.0, "vit_e" to 9.1)),

        // === RUSSIAN & EVERYDAY READY MEALS (15) ===
        V5CatalogFood("Борщ с говядиной", "Beef Borscht Soup", category = "Ready Meals", kcal = 58.0, p = 3.8, f = 2.2, c = 5.9, serving = 300.0, fiber = 1.6, saltG = 0.95),
        V5CatalogFood("Куриный суп с лапшой", "Chicken Noodle Soup", category = "Ready Meals", kcal = 48.0, p = 4.2, f = 1.4, c = 4.6, serving = 300.0, saltG = 0.90),
        V5CatalogFood("Солянка мясная сборная", "Solyanka Meat Soup", category = "Ready Meals", kcal = 78.0, p = 5.4, f = 4.8, c = 3.2, serving = 300.0, saltG = 1.40),
        V5CatalogFood("Окрошка на кефире", "Okroshka on Kefir", category = "Ready Meals", kcal = 54.0, p = 3.9, f = 2.1, c = 4.8, serving = 300.0, saltG = 0.75),
        V5CatalogFood("Котлета куриная на пару", "Steamed Chicken Cutlet", category = "Ready Meals", kcal = 148.0, p = 18.2, f = 6.2, c = 4.8, serving = 100.0, saltG = 0.90),
        V5CatalogFood("Котлета говяжья домашняя", "Homemade Beef Cutlet", category = "Ready Meals", kcal = 228.0, p = 16.5, f = 14.5, c = 7.8, serving = 100.0, saltG = 1.10),
        V5CatalogFood("Плов с курицей", "Chicken Pilaf (Plov)", category = "Ready Meals", kcal = 158.0, p = 9.2, f = 5.4, c = 18.2, serving = 250.0, saltG = 0.95),
        V5CatalogFood("Сырники из творога запечённые", "Baked Cottage Cheese Syrniki", category = "Ready Meals", kcal = 185.0, p = 14.8, f = 6.5, c = 16.8, serving = 140.0, sugar = 6.0, saltG = 0.35),
        V5CatalogFood("Омлет из 2 яиц с молоком", "2-Egg Omelette with Milk", category = "Ready Meals", kcal = 132.0, p = 9.8, f = 9.4, c = 2.1, serving = 150.0, satFat = 3.1, saltG = 0.65),
        V5CatalogFood("Шакшука классическая", "Classic Shakshuka", category = "Ready Meals", kcal = 98.0, p = 6.2, f = 5.8, c = 5.4, serving = 250.0, fiber = 1.8, saltG = 0.85),
        V5CatalogFood("Греческий салат с оливковым маслом", "Greek Salad with Olive Oil", category = "Ready Meals", kcal = 106.0, p = 3.4, f = 8.4, c = 4.5, serving = 220.0, fiber = 1.5, saltG = 0.70),
        V5CatalogFood("Салат Цезарь с курицей", "Chicken Caesar Salad", category = "Ready Meals", kcal = 165.0, p = 11.8, f = 10.2, c = 6.5, serving = 220.0, saltG = 1.05),
        V5CatalogFood("Пельмени с говядиной и свининой (варёные)", "Boiled Beef & Pork Pelmeni", category = "Ready Meals", kcal = 224.0, p = 10.5, f = 9.8, c = 23.5, serving = 200.0, saltG = 1.25),
        V5CatalogFood("Вареники с творогом (варёные)", "Boiled Cottage Cheese Vareniki", category = "Ready Meals", kcal = 189.0, p = 9.6, f = 4.2, c = 28.1, serving = 200.0, saltG = 0.65),
        V5CatalogFood("Голубцы с говядиной и рисом", "Stuffed Cabbage Rolls (Golubtsy)", category = "Ready Meals", kcal = 112.0, p = 6.8, f = 5.4, c = 9.2, serving = 250.0, fiber = 1.9, saltG = 0.90),

        // === MEAT & POULTRY ADDITIONS (8) ===
        V5CatalogFood("Филе бедра индейки", "Turkey Thigh Fillet (Raw)", category = "Meat & Poultry", kcal = 144.0, p = 19.6, f = 7.2, c = 0.0, serving = 150.0, alreadyCooked = false, satFat = 2.0, saltG = 0.16, extraNutrients = mapOf("iron" to 1.6, "zinc" to 2.9)),
        V5CatalogFood("Куриное бедро без кожи", "Skinless Chicken Thigh (Raw)", category = "Meat & Poultry", kcal = 121.0, p = 19.7, f = 4.1, c = 0.0, serving = 150.0, alreadyCooked = false, satFat = 1.1, saltG = 0.19),
        V5CatalogFood("Говядина вырезка постная", "Lean Beef Tenderloin (Raw)", category = "Meat & Poultry", kcal = 155.0, p = 21.8, f = 7.4, c = 0.0, serving = 150.0, alreadyCooked = false, satFat = 2.9, saltG = 0.14, extraNutrients = mapOf("iron" to 2.6, "vit_b12" to 2.4, "zinc" to 4.1)),
        V5CatalogFood("Печень куриная", "Chicken Liver (Raw)", category = "Meat & Poultry", kcal = 119.0, p = 16.9, f = 4.8, c = 0.7, serving = 120.0, alreadyCooked = false, satFat = 1.6, saltG = 0.18, extraNutrients = mapOf("iron" to 9.0, "vit_a" to 3296.0, "vit_b12" to 16.6)),
        V5CatalogFood("Печень говяжья", "Beef Liver (Raw)", category = "Meat & Poultry", kcal = 135.0, p = 20.4, f = 3.6, c = 3.9, serving = 120.0, alreadyCooked = false, satFat = 1.2, saltG = 0.17, extraNutrients = mapOf("iron" to 4.9, "vit_b12" to 59.3)),
        V5CatalogFood("Свиная вырезка постная", "Lean Pork Tenderloin (Raw)", category = "Meat & Poultry", kcal = 143.0, p = 21.0, f = 6.0, c = 0.0, serving = 150.0, alreadyCooked = false, satFat = 2.1, saltG = 0.13, extraNutrients = mapOf("vit_b1" to 0.9)),
        V5CatalogFood("Кролик тушка постная", "Lean Rabbit Meat (Raw)", category = "Meat & Poultry", kcal = 136.0, p = 20.1, f = 5.6, c = 0.0, serving = 150.0, alreadyCooked = false, satFat = 1.7, saltG = 0.10),
        V5CatalogFood("Язык говяжий отварной", "Boiled Beef Tongue", category = "Meat & Poultry", kcal = 231.0, p = 19.3, f = 16.5, c = 0.0, serving = 100.0, satFat = 6.9, saltG = 0.16, extraNutrients = mapOf("vit_b12" to 3.1, "zinc" to 4.1)),

        // === DAIRY & PLANT ALTERNATIVES (8) ===
        V5CatalogFood("Простокваша 2.5%", "Prostokvasha Cultured Milk 2.5%", category = "Dairy", kcal = 53.0, p = 2.9, f = 2.5, c = 4.1, serving = 200.0, unit = "ml", sugar = 4.1, satFat = 1.6, saltG = 0.10, extraNutrients = mapOf("calcium" to 120.0)),
        V5CatalogFood("Айран 1.5%", "Ayran 1.5%", category = "Dairy", kcal = 35.0, p = 2.0, f = 1.5, c = 3.4, serving = 250.0, unit = "ml", saltG = 0.80),
        V5CatalogFood("Тан 1.5%", "Tan Fermented Drink 1.5%", category = "Dairy", kcal = 34.0, p = 1.8, f = 1.5, c = 3.2, serving = 250.0, unit = "ml", saltG = 0.85),
        V5CatalogFood("Скир исландский натуральный 0.2%", "Plain Icelandic Skyr 0.2%", category = "Dairy", kcal = 63.0, p = 11.0, f = 0.2, c = 4.0, serving = 150.0, sugar = 4.0, satFat = 0.1, saltG = 0.10, extraNutrients = mapOf("calcium" to 130.0)),
        V5CatalogFood("Молоко овсяное без сахара", "Unsweetened Oat Milk", category = "Dairy", kcal = 42.0, p = 1.0, f = 1.5, c = 6.5, serving = 200.0, unit = "ml", fiber = 0.8, sugar = 2.5, saltG = 0.10),
        V5CatalogFood("Молоко миндальное без сахара", "Unsweetened Almond Milk", category = "Dairy", kcal = 15.0, p = 0.5, f = 1.2, c = 0.4, serving = 200.0, unit = "ml", sugar = 0.0, saltG = 0.12, extraNutrients = mapOf("calcium" to 120.0)),
        V5CatalogFood("Молоко соевое без сахара", "Unsweetened Soy Milk", category = "Dairy", kcal = 33.0, p = 3.3, f = 1.8, c = 0.7, serving = 200.0, unit = "ml", fiber = 0.5, sugar = 0.2, saltG = 0.09),
        V5CatalogFood("Молоко кокосовое 17% (кулинарное)", "Coconut Milk 17% (Culinary)", category = "Dairy", kcal = 178.0, p = 1.6, f = 17.5, c = 3.0, serving = 100.0, unit = "ml", satFat = 15.4, saltG = 0.04),

        // === VEGETABLES, FRUITS, BERRIES & NUTS/SEEDS (18) ===
        V5CatalogFood("Кабачок свежий", "Fresh Zucchini", category = "Vegetables", kcal = 17.0, p = 1.2, f = 0.3, c = 3.1, serving = 150.0, fiber = 1.0, sugar = 2.5, saltG = 0.02, extraNutrients = mapOf("vit_c" to 17.9, "potassium" to 261.0)),
        V5CatalogFood("Баклажан свежий", "Fresh Eggplant", category = "Vegetables", kcal = 25.0, p = 1.0, f = 0.2, c = 5.9, serving = 150.0, fiber = 3.0, sugar = 3.5, saltG = 0.01),
        V5CatalogFood("Цветная капуста", "Cauliflower", category = "Vegetables", kcal = 25.0, p = 1.9, f = 0.3, c = 5.0, serving = 150.0, fiber = 2.0, sugar = 1.9, saltG = 0.08, extraNutrients = mapOf("vit_c" to 48.2)),
        V5CatalogFood("Спаржа зелёная", "Green Asparagus", category = "Vegetables", kcal = 20.0, p = 2.2, f = 0.1, c = 3.9, serving = 120.0, fiber = 2.1, sugar = 1.9, saltG = 0.01, extraNutrients = mapOf("vit_k" to 41.6, "vit_b9" to 52.0)),
        V5CatalogFood("Фасоль стручковая зелёная", "Green String Beans", category = "Vegetables", kcal = 31.0, p = 1.8, f = 0.2, c = 7.0, serving = 150.0, fiber = 2.7, sugar = 3.3, saltG = 0.02),
        V5CatalogFood("Свёкла отварная", "Boiled Beetroot", category = "Vegetables", kcal = 44.0, p = 1.7, f = 0.2, c = 10.0, serving = 120.0, fiber = 2.0, sugar = 8.0, saltG = 0.19, extraNutrients = mapOf("potassium" to 305.0, "vit_b9" to 80.0)),
        V5CatalogFood("Тыква запечённая", "Baked Pumpkin", category = "Vegetables", kcal = 32.0, p = 1.1, f = 0.1, c = 7.5, serving = 150.0, fiber = 1.5, sugar = 3.2, saltG = 0.01, extraNutrients = mapOf("vit_a" to 426.0)),
        V5CatalogFood("Шампиньоны свежие", "Fresh Champignon Mushrooms", category = "Vegetables", kcal = 22.0, p = 3.1, f = 0.3, c = 3.3, serving = 100.0, fiber = 1.0, sugar = 2.0, saltG = 0.01, extraNutrients = mapOf("potassium" to 318.0)),
        V5CatalogFood("Квашеная капуста", "Sauerkraut", category = "Vegetables", kcal = 19.0, p = 0.9, f = 0.1, c = 4.3, serving = 100.0, fiber = 2.9, sugar = 1.8, saltG = 1.65, extraNutrients = mapOf("vit_c" to 14.7)),
        V5CatalogFood("Манго спелое", "Ripe Mango", category = "Fruits", kcal = 60.0, p = 0.8, f = 0.4, c = 15.0, serving = 150.0, fiber = 1.6, sugar = 13.7, saltG = 0.0, extraNutrients = mapOf("vit_c" to 36.4, "vit_a" to 54.0)),
        V5CatalogFood("Гранат (зёрна)", "Pomegranate Seeds", category = "Fruits", kcal = 83.0, p = 1.7, f = 1.2, c = 18.7, serving = 100.0, fiber = 4.0, sugar = 13.7, saltG = 0.01, extraNutrients = mapOf("vit_c" to 10.2, "potassium" to 236.0)),
        V5CatalogFood("Хурма", "Persimmon", category = "Fruits", kcal = 70.0, p = 0.6, f = 0.2, c = 18.6, serving = 150.0, fiber = 3.6, sugar = 12.5, saltG = 0.0),
        V5CatalogFood("Персик свежий", "Fresh Peach", category = "Fruits", kcal = 39.0, p = 0.9, f = 0.3, c = 9.5, serving = 150.0, fiber = 1.5, sugar = 8.4, saltG = 0.0),
        V5CatalogFood("Вишня свежая", "Fresh Sour Cherries", category = "Fruits", kcal = 50.0, p = 1.0, f = 0.3, c = 12.2, serving = 100.0, fiber = 1.6, sugar = 8.5, saltG = 0.0),
        V5CatalogFood("Семена чиа", "Chia Seeds", category = "Nuts & Seeds", kcal = 486.0, p = 16.5, f = 30.7, c = 42.1, serving = 15.0, fiber = 34.4, satFat = 3.3, saltG = 0.04, extraNutrients = mapOf("omega_3" to 17.8, "calcium" to 631.0, "magnesium" to 335.0)),
        V5CatalogFood("Семена льна", "Flax Seeds", category = "Nuts & Seeds", kcal = 534.0, p = 18.3, f = 42.2, c = 28.9, serving = 15.0, fiber = 27.3, satFat = 3.7, saltG = 0.08, extraNutrients = mapOf("omega_3" to 22.8, "magnesium" to 392.0)),
        V5CatalogFood("Семена тыквы очищенные", "Pumpkin Seeds (Shelled)", category = "Nuts & Seeds", kcal = 559.0, p = 30.2, f = 49.0, c = 10.7, serving = 25.0, fiber = 6.0, satFat = 8.7, saltG = 0.02, extraNutrients = mapOf("magnesium" to 592.0, "zinc" to 7.8, "iron" to 8.8)),
        V5CatalogFood("Фисташки жареные несолёные", "Unsalted Roasted Pistachios", category = "Nuts & Seeds", kcal = 562.0, p = 20.2, f = 45.3, c = 27.2, serving = 30.0, fiber = 10.6, sugar = 7.7, satFat = 5.9, saltG = 0.02, extraNutrients = mapOf("potassium" to 1025.0, "vit_b6" to 1.7)),
        // === ADDITIONAL EVERYDAY STAPLES (12) ===
        V5CatalogFood("Перловка варёная", "Cooked Pearl Barley", category = "Grains", kcal = 109.0, p = 2.3, f = 0.4, c = 24.2, serving = 180.0, fiber = 3.8),
        V5CatalogFood("Пшено варёное", "Cooked Millet", category = "Grains", kcal = 119.0, p = 3.5, f = 1.0, c = 23.7, serving = 180.0, fiber = 1.3),
        V5CatalogFood("Морская капуста (ламинария)", "Seaweed (Kelp)", category = "Vegetables", kcal = 25.0, p = 0.9, f = 0.2, c = 3.0, serving = 100.0, fiber = 1.3, extraNutrients = mapOf("iodine" to 300.0)),
        V5CatalogFood("Сельдь слабосолёная", "Lightly Salted Herring", category = "Seafood", kcal = 217.0, p = 17.7, f = 15.8, c = 0.0, serving = 100.0, saltG = 3.2, extraNutrients = mapOf("omega_3" to 2.1, "vit_d" to 16.0)),
        V5CatalogFood("Ряженка 2.5%", "Ryazhenka 2.5%", category = "Dairy", kcal = 54.0, p = 2.9, f = 2.5, c = 4.2, serving = 200.0, unit = "ml", sugar = 4.2, satFat = 1.6, extraNutrients = mapOf("calcium" to 124.0)),
        V5CatalogFood("Сливки 10%", "Light Cream 10%", category = "Dairy", kcal = 119.0, p = 2.7, f = 10.0, c = 4.5, serving = 30.0, unit = "ml", satFat = 6.2),
        V5CatalogFood("Клюква свежая", "Fresh Cranberries", category = "Fruits", kcal = 46.0, p = 0.5, f = 0.1, c = 12.2, serving = 50.0, fiber = 4.6, extraNutrients = mapOf("vit_c" to 14.0)),
        V5CatalogFood("Облепиха свежая", "Fresh Sea Buckthorn", category = "Fruits", kcal = 82.0, p = 1.2, f = 5.4, c = 5.7, serving = 50.0, fiber = 2.0, extraNutrients = mapOf("vit_c" to 200.0)),
        V5CatalogFood("Финики сушёные", "Dried Dates", category = "Fruits", kcal = 282.0, p = 2.5, f = 0.4, c = 75.0, serving = 30.0, fiber = 8.0, sugar = 63.0, extraNutrients = mapOf("potassium" to 656.0)),
        V5CatalogFood("Курага сушёная", "Dried Apricots", category = "Fruits", kcal = 241.0, p = 3.4, f = 0.5, c = 62.6, serving = 30.0, fiber = 7.3, sugar = 53.4, extraNutrients = mapOf("potassium" to 1162.0)),
        V5CatalogFood("Чернослив без косточки", "Pitted Prunes", category = "Fruits", kcal = 240.0, p = 2.2, f = 0.4, c = 63.9, serving = 30.0, fiber = 7.1, sugar = 38.1, extraNutrients = mapOf("potassium" to 732.0)),
        V5CatalogFood("Зелёный горошек консервированный", "Canned Green Peas", category = "Vegetables", kcal = 55.0, p = 3.6, f = 0.2, c = 9.8, serving = 100.0, fiber = 4.1, saltG = 0.7)
    )
}

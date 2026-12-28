package com.gramm.app.data.local.seed

import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.local.entity.FoodBarcodeEntity
import com.gramm.app.data.local.entity.FoodEntity
import com.gramm.app.data.local.entity.FoodNutrientEntity
import com.gramm.app.domain.model.FoodSource
import com.gramm.app.domain.model.NutrientValueStatus

/**
 * Post-Beta (v0.1.0-beta.2) Russian-market offline catalog expansion.
 *
 * Covers high-frequency everyday Russian retail & household foods across:
 * - Dairy & fermented dairy (кефир, ряженка, творог, сыры, сметана, йогурты)
 * - Meat, poultry & deli (индейка, говядина, свинина, субпродукты, ГОСТ)
 * - Fish & seafood (лосось, форель, треска, минтай, горбуша, сельдь, креветки)
 * - Grains, pasta & legumes (рис, перловка, пшено, булгур, киноа, чечевица, нут)
 * - Bread & bakery (Бородинский, Дарницкий, батон, лаваш, хлебцы)
 * - Vegetables, fruits, berries & mushrooms
 * - Nuts, seeds & oils
 * - Traditional Russian ready meals (борщ, щи, солянка, сырники, пельмени, винегрет)
 * - Beverages & moderate sweets (квас, морс, зефир, пастила, тёмный шоколад)
 *
 * Grounded in standard Russian food composition references (Скурихин И.М. / МР 2.3.1.0253-21)
 * and USDA FoodData Central (CC0). Unverified micronutrients are intentionally omitted
 * (kept as UNKNOWN) — zero fabricated nutrient values.
 */
object ExpandedRussianMarketCatalogV6 {

    private data class Item(
        val nameRu: String,
        val nameEn: String,
        val brand: String? = null,
        val category: String,
        val kcal: Double,
        val p: Double,
        val f: Double,
        val c: Double,
        val fiber: Double? = null,
        val sugar: Double? = null,
        val sodiumMg: Double? = null,
        val serving: Double = 100.0,
        val cooked: Boolean = true,
        val boiledYield: Double = 1.0,
        val barcode: String? = null
    )

    private val items: List<Item> = listOf(
        // --- Молочные и кисломолочные (Dairy) ---
        Item("Кефир 1%", "Kefir 1%", "Домик в деревне", "Молочные / Dairy", 40.0, 3.0, 1.0, 4.0, 0.0, 4.0, 50.0, 250.0),
        Item("Кефир 2.5%", "Kefir 2.5%", "Простоквашино", "Молочные / Dairy", 53.0, 2.9, 2.5, 4.0, 0.0, 4.0, 50.0, 250.0),
        Item("Кефир 3.2%", "Kefir 3.2%", "ВкусВилл", "Молочные / Dairy", 59.0, 3.0, 3.2, 4.0, 0.0, 4.0, 50.0, 250.0),
        Item("Ряженка 4%", "Ryazhenka 4%", "Простоквашино", "Молочные / Dairy", 67.0, 2.8, 4.0, 4.2, 0.0, 4.2, 50.0, 250.0),
        Item("Простокваша Мечниковская 4%", "Mechnikov sour milk 4%", "ВкусВилл", "Молочные / Dairy", 65.0, 2.9, 4.0, 4.1, 0.0, 4.1, 50.0, 200.0),
        Item("Йогурт греческий натуральный 2%", "Greek yogurt plain 2%", "Teos", "Молочные / Dairy", 67.0, 8.0, 2.0, 4.2, 0.0, 4.2, 45.0, 140.0),
        Item("Творог обезжиренный 0.1%", "Non-fat cottage cheese 0.1%", "Савушкин", "Молочные / Dairy", 71.0, 16.5, 0.1, 1.3, 0.0, 1.3, 44.0, 180.0),
        Item("Творог 2%", "Cottage cheese 2%", "Простоквашино", "Молочные / Dairy", 101.0, 18.0, 2.0, 3.3, 0.0, 3.0, 45.0, 180.0),
        Item("Творог 9%", "Cottage cheese 9%", "Домик в деревне", "Молочные / Dairy", 159.0, 16.0, 9.0, 3.0, 0.0, 2.8, 45.0, 180.0),
        Item("Творог зернёный в сливках 5%", "Granulated cottage cheese 5%", "Савушкин", "Молочные / Dairy", 107.0, 13.0, 5.0, 2.5, 0.0, 2.5, 320.0, 130.0),
        Item("Сметана 10%", "Sour cream 10%", "Простоквашино", "Молочные / Dairy", 116.0, 3.0, 10.0, 2.9, 0.0, 2.9, 40.0, 30.0),
        Item("Сметана 15%", "Sour cream 15%", "Простоквашино", "Молочные / Dairy", 160.0, 2.6, 15.0, 3.6, 0.0, 3.5, 38.0, 30.0),
        Item("Сметана 20%", "Sour cream 20%", "Домик в деревне", "Молочные / Dairy", 206.0, 2.5, 20.0, 3.4, 0.0, 3.2, 36.0, 30.0),
        Item("Молоко 1.5%", "Milk 1.5%", "Домик в деревне", "Молочные / Dairy", 44.0, 2.9, 1.5, 4.7, 0.0, 4.7, 48.0, 250.0),
        Item("Молоко 3.2%", "Whole milk 3.2%", "ЭкоНива", "Молочные / Dairy", 60.0, 3.0, 3.2, 4.7, 0.0, 4.7, 48.0, 250.0),
        Item("Сливки 10%", "Light cream 10%", "Петмол", "Молочные / Dairy", 118.0, 2.8, 10.0, 4.2, 0.0, 4.2, 40.0, 30.0),
        Item("Масло сливочное 82.5% ГОСТ", "Butter 82.5%", "Брест-Литовск", "Молочные / Dairy", 748.0, 0.6, 82.5, 0.8, 0.0, 0.8, 15.0, 15.0),
        Item("Сыр Российский 50%", "Russian cheese 50%", "Ламбер", "Молочные / Dairy", 363.0, 23.2, 29.5, 0.0, 0.0, 0.0, 810.0, 30.0),
        Item("Сыр Тильзитер 45%", "Tilsiter cheese 45%", "Брест-Литовск", "Молочные / Dairy", 334.0, 25.5, 25.2, 0.0, 0.0, 0.0, 740.0, 30.0),
        Item("Сыр Адыгейский", "Adygean soft cheese", "ВкусВилл", "Молочные / Dairy", 240.0, 18.5, 17.5, 1.5, 0.0, 1.5, 450.0, 50.0),
        Item("Сыр Сулугуни", "Suluguni cheese", "Умалат", "Молочные / Dairy", 290.0, 20.5, 22.0, 0.4, 0.0, 0.4, 780.0, 40.0),
        Item("Сыр Моцарелла в рассоле", "Mozzarella fresh", "Galbani", "Молочные / Dairy", 248.0, 18.0, 19.0, 1.0, 0.0, 1.0, 280.0, 50.0),
        Item("Сыр творожный сливочный", "Cream cheese", "Hochland", "Молочные / Dairy", 285.0, 6.2, 27.0, 4.2, 0.0, 3.8, 340.0, 30.0),
        Item("Молоко сгущённое с сахаром 8.5%", "Sweetened condensed milk", "Рогачёвъ", "Молочные / Dairy", 329.0, 7.2, 8.5, 56.0, 0.0, 56.0, 110.0, 30.0),

        // --- Мясо, птица, яйца и колбасы (Meat & Poultry) ---
        Item("Филе грудки индейки (сырое)", "Turkey breast fillet (raw)", "Индилайт", "Мясо и птица / Poultry", 104.0, 21.6, 1.8, 0.0, 0.0, 0.0, 65.0, 150.0, false, 0.74),
        Item("Филе бедра индейки (сырое)", "Turkey thigh fillet (raw)", "Индилайт", "Мясо и птица / Poultry", 142.0, 19.2, 7.1, 0.0, 0.0, 0.0, 72.0, 150.0, false, 0.72),
        Item("Куриное бедро без кожи (сырое)", "Chicken thigh skinless (raw)", "Петелинка", "Мясо и птица / Poultry", 121.0, 19.7, 4.1, 0.0, 0.0, 0.0, 82.0, 150.0, false, 0.74),
        Item("Куриная печень (сырая)", "Chicken liver (raw)", "Петелинка", "Мясо и птица / Poultry", 119.0, 16.9, 4.8, 0.7, 0.0, 0.0, 71.0, 120.0, false, 0.76),
        Item("Говядина вырезка (сырая)", "Beef tenderloin (raw)", "Мираторг", "Мясо / Meat", 136.0, 21.5, 5.5, 0.0, 0.0, 0.0, 58.0, 150.0, false, 0.70),
        Item("Фарш говяжий постный 10%", "Lean ground beef 10%", "Мираторг", "Мясо / Meat", 176.0, 20.0, 10.0, 0.0, 0.0, 0.0, 66.0, 150.0, false, 0.75),
        Item("Фарш домашний (говядина/свинина)", "Mixed ground beef & pork", "Мираторг", "Мясо / Meat", 254.0, 16.5, 20.8, 0.0, 0.0, 0.0, 70.0, 150.0, false, 0.72),
        Item("Свинина карбонад (сырой)", "Pork loin (raw)", "Слово Мясника", "Мясо / Meat", 143.0, 21.0, 6.5, 0.0, 0.0, 0.0, 55.0, 150.0, false, 0.72),
        Item("Ветчина из индейки нежирная", "Lean turkey ham", "Империя Вкуса", "Мясо / Meat", 96.0, 15.0, 3.0, 2.0, 0.0, 1.0, 890.0, 50.0),
        Item("Колбаса Докторская ГОСТ", "Doktorskaya boiled sausage", "Рублёвский", "Мясо / Meat", 257.0, 12.8, 22.2, 1.5, 0.0, 0.5, 920.0, 50.0),
        Item("Сосиски молочные ГОСТ", "Milk sausages GOST", "Дымов", "Мясо / Meat", 266.0, 11.0, 24.0, 1.5, 0.0, 0.8, 880.0, 100.0),
        Item("Яйцо куриное С1 (варёное)", "Boiled chicken egg", null, "Яйца / Eggs", 155.0, 12.6, 10.6, 1.1, 0.0, 1.1, 124.0, 55.0),
        Item("Яичный белок куриный", "Egg white", null, "Яйца / Eggs", 52.0, 10.9, 0.2, 0.7, 0.0, 0.7, 166.0, 35.0),

        // --- Рыба и морепродукты (Fish & Seafood) ---
        Item("Сёмга / Лосось свежий (сырой)", "Atlantic salmon (raw)", null, "Рыба / Seafood", 208.0, 20.4, 13.4, 0.0, 0.0, 0.0, 59.0, 150.0, false, 0.80),
        Item("Форель слабосолёная", "Lightly salted trout", "Русское Море", "Рыба / Seafood", 186.0, 21.0, 11.0, 0.0, 0.0, 0.0, 1150.0, 50.0),
        Item("Филе минтая (сырое)", "Alaska pollock fillet (raw)", null, "Рыба / Seafood", 72.0, 15.9, 0.9, 0.0, 0.0, 0.0, 86.0, 150.0, false, 0.78),
        Item("Филе трески (сырое)", "Cod fillet (raw)", null, "Рыба / Seafood", 78.0, 17.7, 0.7, 0.0, 0.0, 0.0, 70.0, 150.0, false, 0.78),
        Item("Горбуша филе (сырая)", "Pink salmon fillet (raw)", null, "Рыба / Seafood", 140.0, 20.5, 6.5, 0.0, 0.0, 0.0, 68.0, 150.0, false, 0.78),
        Item("Скумбрия атлантическая (сырая)", "Atlantic mackerel (raw)", null, "Рыба / Seafood", 191.0, 18.0, 13.2, 0.0, 0.0, 0.0, 90.0, 150.0, false, 0.80),
        Item("Сельдь филе слабосолёная", "Lightly salted herring fillet", "Русское Море", "Рыба / Seafood", 217.0, 17.7, 16.0, 0.0, 0.0, 0.0, 1650.0, 60.0),
        Item("Тунец в собственном соку", "Canned tuna in water", "Fortuna", "Рыба / Seafood", 96.0, 22.0, 0.8, 0.0, 0.0, 0.0, 380.0, 100.0),
        Item("Креветки варёно-мороженые очищенные", "Cooked peeled shrimp", "Vici", "Рыба / Seafood", 95.0, 20.5, 1.2, 0.0, 0.0, 0.0, 220.0, 100.0),
        Item("Кальмар очищенный (сырой)", "Squid cleaned (raw)", null, "Рыба / Seafood", 92.0, 18.0, 1.4, 2.0, 0.0, 0.0, 110.0, 120.0, false, 0.65),
        Item("Икра красная лососёвая", "Red salmon caviar", null, "Рыба / Seafood", 249.0, 31.5, 13.2, 1.0, 0.0, 0.0, 1500.0, 20.0),

        // --- Крупы, макароны и бобовые (Grains, Pasta, Legumes) ---
        Item("Рис басмати (сухой)", "Basmati rice (raw)", "Мистраль", "Крупы / Grains", 348.0, 7.5, 0.7, 77.5, 1.3, 0.1, 3.0, 70.0, false, 2.7),
        Item("Рис бурый нешлифованный (сухой)", "Brown rice (raw)", "Мистраль", "Крупы / Grains", 362.0, 7.5, 2.7, 76.2, 3.5, 0.8, 5.0, 70.0, false, 2.6),
        Item("Перловая крупа (сухая)", "Pearl barley (raw)", "Ярмарка", "Крупы / Grains", 320.0, 9.3, 1.1, 66.9, 7.8, 0.8, 9.0, 70.0, false, 3.0),
        Item("Пшено шлифованное (сухое)", "Millet groats (raw)", "Мистраль", "Крупы / Grains", 342.0, 11.5, 3.3, 66.5, 3.6, 0.2, 5.0, 70.0, false, 2.8),
        Item("Булгур (сухой)", "Bulgur wheat (raw)", "Мистраль", "Крупы / Grains", 342.0, 12.3, 1.3, 69.0, 12.5, 0.4, 17.0, 70.0, false, 2.6),
        Item("Кускус (сухой)", "Couscous (raw)", "Мистраль", "Крупы / Grains", 376.0, 12.8, 0.6, 72.4, 5.0, 0.1, 10.0, 70.0, false, 2.4),
        Item("Киноа белая (сухая)", "White quinoa (raw)", "Мистраль", "Крупы / Grains", 368.0, 14.1, 6.1, 57.2, 7.0, 1.6, 5.0, 70.0, false, 2.7),
        Item("Манная крупа (сухая)", "Semolina (raw)", "Макфа", "Крупы / Grains", 333.0, 10.3, 1.0, 70.6, 3.6, 0.3, 2.0, 50.0, false, 4.0),
        Item("Макароны из твёрдых сортов (сухие)", "Durum wheat pasta (dry)", "Barilla", "Макароны / Pasta", 359.0, 14.0, 2.0, 70.0, 3.0, 3.5, 5.0, 80.0, false, 2.3),
        Item("Макароны цельнозерновые (сухие)", "Whole wheat pasta (dry)", "Макфа", "Макароны / Pasta", 342.0, 13.5, 2.4, 64.5, 8.5, 2.5, 6.0, 80.0, false, 2.3),
        Item("Чечевица красная (сухая)", "Red lentils (dry)", "Мистраль", "Бобовые / Legumes", 341.0, 24.0, 1.5, 53.0, 11.5, 2.0, 6.0, 70.0, false, 2.5),
        Item("Нут (сухой)", "Chickpeas (dry)", "Мистраль", "Бобовые / Legumes", 364.0, 19.3, 6.0, 53.0, 12.2, 4.8, 24.0, 70.0, false, 2.3),
        Item("Фасоль красная консервированная", "Canned red kidney beans", "Bonduelle", "Бобовые / Legumes", 99.0, 6.9, 0.5, 14.2, 5.4, 1.2, 340.0, 120.0),
        Item("Горошек зелёный консервированный", "Canned green peas", "Bonduelle", "Бобовые / Legumes", 72.0, 4.4, 0.4, 10.2, 4.5, 4.0, 290.0, 100.0),

        // --- Хлеб, хлебцы и выпечка (Bakery) ---
        Item("Хлеб Бородинский", "Borodinsky rye bread", "Черемушки", "Хлеб / Bakery", 208.0, 6.8, 1.3, 40.7, 5.8, 6.5, 440.0, 40.0),
        Item("Хлеб Дарницкий ржано-пшеничный", "Darnitsky rye-wheat bread", "Коломенский", "Хлеб / Bakery", 214.0, 6.6, 1.1, 42.3, 5.2, 2.0, 480.0, 40.0),
        Item("Батон нарезной пшеничный", "Sliced white loaf", "Коломенский", "Хлеб / Bakery", 265.0, 7.5, 2.9, 51.4, 2.4, 4.5, 460.0, 35.0),
        Item("Хлеб цельнозерновой с семенами", "Whole grain seeded bread", "Fazer", "Хлеб / Bakery", 248.0, 9.2, 4.6, 39.5, 7.4, 2.8, 430.0, 40.0),
        Item("Лаваш армянский тонкий", "Thin Armenian lavash", null, "Хлеб / Bakery", 236.0, 7.9, 1.0, 47.7, 2.6, 1.2, 510.0, 60.0),
        Item("Хлебцы гречневые хрустящие", "Buckwheat crispbreads", "Dr.Körner", "Хлеб / Bakery", 300.0, 10.0, 2.5, 57.0, 10.0, 0.8, 120.0, 30.0),
        Item("Хлебцы ржаные цельнозерновые", "Whole rye crispbreads", "Finn Crisp", "Хлеб / Bakery", 347.0, 10.0, 2.6, 61.0, 20.0, 1.6, 560.0, 24.0),

        // --- Овощи, грибы, фрукты и ягоды (Produce) ---
        Item("Огурцы свежие", "Fresh cucumber", null, "Овощи / Vegetables", 15.0, 0.8, 0.1, 2.8, 1.0, 1.7, 2.0, 120.0),
        Item("Помидоры свежие", "Fresh tomatoes", null, "Овощи / Vegetables", 20.0, 0.9, 0.2, 3.8, 1.2, 2.6, 5.0, 150.0),
        Item("Капуста белокочанная свежая", "White cabbage", null, "Овощи / Vegetables", 27.0, 1.8, 0.1, 4.7, 2.0, 3.2, 18.0, 150.0),
        Item("Капуста квашеная", "Sauerkraut", null, "Овощи / Vegetables", 19.0, 1.8, 0.1, 3.0, 2.9, 1.8, 660.0, 120.0),
        Item("Брокколи свежая", "Fresh broccoli", null, "Овощи / Vegetables", 34.0, 2.8, 0.4, 4.0, 2.6, 1.7, 33.0, 150.0),
        Item("Цветная капуста", "Cauliflower", null, "Овощи / Vegetables", 25.0, 1.9, 0.3, 3.0, 2.0, 1.9, 30.0, 150.0),
        Item("Морковь свежая", "Fresh carrot", null, "Овощи / Vegetables", 35.0, 1.3, 0.1, 6.9, 2.8, 4.7, 69.0, 100.0),
        Item("Свёкла варёная", "Boiled beetroot", null, "Овощи / Vegetables", 44.0, 1.7, 0.2, 8.0, 2.0, 6.8, 77.0, 120.0),
        Item("Картофель варёный в мундире", "Boiled potato", null, "Овощи / Vegetables", 82.0, 2.0, 0.1, 16.7, 1.8, 0.8, 5.0, 180.0),
        Item("Кабачок свежий", "Zucchini", null, "Овощи / Vegetables", 24.0, 0.6, 0.3, 4.6, 1.0, 2.5, 8.0, 180.0),
        Item("Перец болгарский сладкий", "Bell pepper", null, "Овощи / Vegetables", 27.0, 1.3, 0.1, 5.3, 2.1, 4.2, 4.0, 120.0),
        Item("Шампиньоны свежие", "Button mushrooms", null, "Овощи / Vegetables", 22.0, 3.1, 0.3, 2.3, 1.0, 1.7, 5.0, 120.0),
        Item("Яблоко свежее", "Fresh apple", null, "Фрукты / Fruits", 52.0, 0.3, 0.2, 11.4, 2.4, 10.4, 1.0, 180.0),
        Item("Банан спелый", "Ripe banana", null, "Фрукты / Fruits", 89.0, 1.1, 0.3, 20.2, 2.6, 12.2, 1.0, 120.0),
        Item("Апельсин", "Orange", null, "Фрукты / Fruits", 47.0, 0.9, 0.1, 9.4, 2.4, 9.3, 0.0, 180.0),
        Item("Мандарин", "Mandarin", null, "Фрукты / Fruits", 53.0, 0.8, 0.3, 11.5, 1.8, 10.6, 2.0, 100.0),
        Item("Груша свежая", "Fresh pear", null, "Фрукты / Fruits", 57.0, 0.4, 0.1, 12.1, 3.1, 9.8, 1.0, 180.0),
        Item("Киви", "Kiwifruit", null, "Фрукты / Fruits", 61.0, 1.1, 0.5, 11.7, 3.0, 9.0, 3.0, 90.0),
        Item("Клубника свежая", "Strawberries", null, "Ягоды / Berries", 32.0, 0.7, 0.3, 5.7, 2.0, 4.9, 1.0, 150.0),
        Item("Черника свежая", "Blueberries", null, "Ягоды / Berries", 57.0, 0.7, 0.3, 12.1, 2.4, 10.0, 1.0, 100.0),
        Item("Малина свежая", "Raspberries", null, "Ягоды / Berries", 52.0, 1.2, 0.6, 5.4, 6.5, 4.4, 1.0, 100.0),
        Item("Авокадо Хасс", "Hass avocado", null, "Фрукты / Fruits", 160.0, 2.0, 14.7, 1.8, 6.7, 0.7, 7.0, 100.0),

        // --- Орехи, семена и масла (Nuts, Seeds, Oils) ---
        Item("Грецкий орех", "Walnuts", null, "Орехи / Nuts", 654.0, 15.2, 65.2, 7.0, 6.7, 2.6, 2.0, 30.0),
        Item("Миндаль сырой", "Raw almonds", null, "Орехи / Nuts", 579.0, 21.2, 49.9, 9.1, 12.5, 4.4, 1.0, 30.0),
        Item("Фундук", "Hazelnuts", null, "Орехи / Nuts", 628.0, 15.0, 60.8, 7.0, 9.7, 4.3, 0.0, 30.0),
        Item("Кешью", "Cashews", null, "Орехи / Nuts", 553.0, 18.2, 43.9, 26.9, 3.3, 5.9, 12.0, 30.0),
        Item("Семена чиа", "Chia seeds", null, "Семена / Seeds", 486.0, 16.5, 30.7, 7.7, 34.4, 0.0, 16.0, 15.0),
        Item("Семена льна", "Flaxseeds", null, "Семена / Seeds", 534.0, 18.3, 42.2, 1.6, 27.3, 1.5, 30.0, 15.0),
        Item("Семечки тыквенные очищенные", "Pumpkin seeds", null, "Семена / Seeds", 559.0, 30.2, 49.0, 4.7, 6.0, 1.4, 7.0, 25.0),
        Item("Масло оливковое Extra Virgin", "Extra virgin olive oil", null, "Масла / Oils", 884.0, 0.0, 100.0, 0.0, 0.0, 0.0, 2.0, 10.0),
        Item("Масло подсолнечное рафинированное", "Refined sunflower oil", "Слобода", "Масла / Oils", 899.0, 0.0, 99.9, 0.0, 0.0, 0.0, 0.0, 10.0),
        Item("Арахисовая паста без сахара", "Unsweetened peanut butter", null, "Орехи / Nuts", 588.0, 25.0, 50.0, 12.0, 8.0, 4.5, 18.0, 20.0),

        // --- Готовые блюда и кухня РФ (Russian Ready Meals) ---
        Item("Борщ классический с говядиной", "Classic beef borscht", null, "Готовые блюда / Meals", 58.0, 3.4, 2.2, 6.1, 1.4, 2.6, 360.0, 350.0),
        Item("Щи из свежей капусты на курином бульоне", "Fresh cabbage shchi soup", null, "Готовые блюда / Meals", 42.0, 2.8, 1.5, 4.2, 1.3, 1.8, 320.0, 350.0),
        Item("Солянка сборная мясная", "Meat solyanka soup", null, "Готовые блюда / Meals", 76.0, 5.2, 4.8, 3.1, 0.8, 1.2, 540.0, 350.0),
        Item("Плов с курицей", "Chicken pilaf", null, "Готовые блюда / Meals", 158.0, 9.8, 5.6, 17.2, 1.1, 1.2, 340.0, 250.0),
        Item("Пельмени домашние (варёные)", "Boiled beef & pork pelmeni", "Сибирская Коллекция", "Готовые блюда / Meals", 248.0, 11.9, 11.4, 24.5, 1.2, 1.0, 420.0, 200.0),
        Item("Вареники с творогом (варёные)", "Boiled cottage cheese vareniki", null, "Готовые блюда / Meals", 204.0, 10.6, 4.2, 31.0, 1.1, 5.8, 220.0, 200.0),
        Item("Сырники из творога 5%", "Cottage cheese syrniki", null, "Готовые блюда / Meals", 198.0, 14.5, 6.8, 19.6, 0.8, 6.5, 140.0, 150.0),
        Item("Блины тонкие на молоке", "Thin milk blini", null, "Готовые блюда / Meals", 227.0, 6.1, 7.6, 33.4, 1.1, 6.2, 310.0, 120.0),
        Item("Винегрет классический с маслом", "Classic Russian vinegret salad", null, "Готовые блюда / Meals", 84.0, 1.6, 4.8, 8.6, 2.4, 3.4, 310.0, 200.0),
        Item("Салат Оливье с курицей", "Olivier salad with chicken", null, "Готовые блюда / Meals", 162.0, 7.8, 10.4, 9.1, 1.6, 1.8, 430.0, 200.0),
        Item("Котлета куриная паровая", "Steamed chicken patty", null, "Готовые блюда / Meals", 148.0, 19.4, 5.8, 4.5, 0.5, 0.6, 340.0, 120.0),
        Item("Омлет из яиц с молоком", "Egg omelette with milk", null, "Готовые блюда / Meals", 146.0, 9.8, 10.6, 2.6, 0.0, 2.2, 260.0, 180.0),

        // --- Напитки и сладости РФ (Beverages & Sweets) ---
        Item("Квас хлебный натурального брожения", "Traditional bread kvass", "Очаковский", "Напитки / Beverages", 27.0, 0.2, 0.0, 5.2, 0.0, 4.8, 10.0, 300.0),
        Item("Морс клюквенный", "Cranberry mors", "ВкусВилл", "Напитки / Beverages", 41.0, 0.1, 0.0, 10.2, 0.2, 9.8, 5.0, 250.0),
        Item("Капучино на коровьем молоке", "Cappuccino (dairy milk)", null, "Напитки / Beverages", 42.0, 2.1, 2.0, 3.6, 0.0, 3.5, 32.0, 250.0),
        Item("Капучино на овсяном молоке", "Oat milk cappuccino", "Nemoloko", "Напитки / Beverages", 48.0, 0.8, 1.8, 7.2, 0.6, 3.8, 35.0, 250.0),
        Item("Мёд цветочный натуральный", "Natural flower honey", null, "Сладости / Sweets", 304.0, 0.3, 0.0, 82.0, 0.2, 82.0, 4.0, 20.0),
        Item("Зефир ванильный классический", "Vanilla zefir", "Шармэль", "Сладости / Sweets", 326.0, 0.8, 0.0, 79.8, 1.8, 72.0, 20.0, 45.0),
        Item("Пастила яблочная Белёвская без сахара", "Belevskaya apple pastila (no sugar)", "Белёвская", "Сладости / Sweets", 256.0, 3.2, 0.0, 60.8, 6.2, 48.0, 18.0, 50.0),
        Item("Шоколад тёмный 70% какао", "Dark chocolate 70% cocoa", "Бабаевский", "Сладости / Sweets", 545.0, 8.8, 35.5, 42.0, 9.5, 28.0, 15.0, 25.0),
        Item("Протеиновый батончик без сахара", "Sugar-free protein bar", "Bombbar", "Спортивное питание / Sport", 285.0, 33.0, 8.0, 6.5, 25.0, 2.0, 180.0, 60.0)
    )

    suspend fun seedV6Catalog(db: GrammDatabase): Int {
        val foodDao = db.foodDao()
        val existing = foodDao.getAllFoodsOnce()
        val existingKeys = existing.mapTo(mutableSetOf()) {
            "${it.nameRu.trim().lowercase()}|${it.brandName?.trim()?.lowercase().orEmpty()}"
        }
        var inserted = 0
        for (item in items) {
            val key = "${item.nameRu.trim().lowercase()}|${item.brand?.trim()?.lowercase().orEmpty()}"
            if (key in existingKeys) continue

            val knownExtras = listOfNotNull(item.fiber, item.sugar, item.sodiumMg).size
            val completeness = (0.35f + knownExtras * 0.12f).coerceAtMost(0.75f)

            val foodId = foodDao.insertFood(
                FoodEntity(
                    nameRu = item.nameRu,
                    nameEn = item.nameEn,
                    brandName = item.brand,
                    category = item.category,
                    caloriesPer100g = item.kcal,
                    proteinPer100g = item.p,
                    fatPer100g = item.f,
                    carbsPer100g = item.c,
                    defaultServingGrams = item.serving,
                    defaultUnit = "g",
                    isAlreadyCooked = item.cooked,
                    defaultBoiledYield = item.boiledYield,
                    source = FoodSource.GRAMM_CURATED,
                    sourceReference = "Gramm RU Reference Catalog",
                    completenessScore = completeness,
                    confidenceScore = 0.90f
                )
            )
            item.barcode?.let { code ->
                if (foodDao.findFoodByBarcode(code) == null) {
                    foodDao.insertBarcode(FoodBarcodeEntity(foodId = foodId, barcode = code))
                }
            }
            val nutrients = mutableListOf<FoodNutrientEntity>()
            item.fiber?.let { v ->
                nutrients.add(FoodNutrientEntity(foodId, "fiber", v, if (v == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN))
            }
            item.sugar?.let { v ->
                nutrients.add(FoodNutrientEntity(foodId, "sugar", v, if (v == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN))
            }
            item.sodiumMg?.let { v ->
                nutrients.add(FoodNutrientEntity(foodId, "sodium", v, if (v == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN))
                val saltG = (v * 2.5) / 1000.0
                nutrients.add(FoodNutrientEntity(foodId, "salt", saltG, if (saltG == 0.0) NutrientValueStatus.ZERO else NutrientValueStatus.KNOWN))
            }
            if (nutrients.isNotEmpty()) {
                foodDao.insertFoodNutrients(nutrients)
            }
            existingKeys.add(key)
            inserted++
        }
        return inserted
    }
}

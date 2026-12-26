package com.gramm.app.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.gramm.app.R
import com.gramm.app.core.date.DateUtils
import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.local.entity.*
import com.gramm.app.domain.calculator.CookingWeightCalculator
import com.gramm.app.domain.calculator.SaltSodiumConverter
import com.gramm.app.domain.model.NutrientValueStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
data class GrammBackupSnapshot(
    val schemaVersion: Int = 2,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val diaryEntries: List<BackupMealEntry> = emptyList(),
    val waterEntries: List<BackupWaterEntry> = emptyList(),
    val weightEntries: List<BackupWeightEntry> = emptyList(),
    val bodyMeasurements: List<BackupBodyMeasurement> = emptyList()
)

@Serializable
data class BackupMealEntry(
    val dateEpochDay: Long,
    val mealId: Long,
    val foodId: Long?,
    val customLabel: String?,
    val loggedGrams: Double,
    val preparationState: String,
    val yieldFactor: Double,
    val calories: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double
)

@Serializable
data class BackupWaterEntry(
    val dateEpochDay: Long,
    val volumeMl: Int,
    val beverageType: String,
    val customName: String?,
    val customCoefficient: Double?
)

@Serializable
data class BackupWeightEntry(
    val dateEpochDay: Long,
    val weightKg: Double,
    val note: String?
)

@Serializable
data class BackupBodyMeasurement(
    val dateEpochDay: Long,
    val waistCm: Double?,
    val hipsCm: Double?,
    val chestCm: Double?,
    val armsCm: Double?,
    val legsCm: Double?,
    val bodyFatPct: Double?,
    val note: String?
)

class DataExportAndBackupManager(
    private val context: Context,
    private val db: GrammDatabase
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private fun exportsDir(): File = File(context.cacheDir, "exports").apply { mkdirs() }
    private fun backupsDir(): File = File(context.filesDir, "backups").apply { mkdirs() }

    private fun isRussianLocale(): Boolean =
        Locale.getDefault().language.equals("ru", ignoreCase = true)

    suspend fun exportDiaryToCsv(): File = withContext(Dispatchers.IO) {
        val entries = db.diaryDao().getAllEntriesOnce()
        val meals = db.diaryDao().getAllMealsOnce().associateBy { it.id }
        val foods = db.foodDao().getAllFoodsOnce().associateBy { it.id }
        val foodIds = entries.mapNotNull { it.foodId }.distinct()
        val nutrientsByFood = if (foodIds.isEmpty()) emptyMap()
        else db.foodDao().getNutrientsForFoods(foodIds).groupBy { it.foodId }

        val waters = db.hydrationAndBodyDao().getAllWaterOnce()
        val weights = db.hydrationAndBodyDao().getAllWeightsOnce()
        val isRu = isRussianLocale()

        val file = File(exportsDir(), "gramm_export_${DateUtils.formatIso(DateUtils.todayEpochDay())}.csv")
        val sb = StringBuilder()
        sb.appendLine("Type,Date,Meal,Item,GramsOrMl,PrepState,Calories,Protein_g,Fat_g,Carbs_g,Salt_g,Sodium_mg,Extra")

        for (e in entries) {
            val meal = meals[e.mealId]
            val mealName = if (isRu) meal?.nameRu else meal?.nameEn
            val food = e.foodId?.let { foods[it] }
            val itemName = e.customLabel ?: (if (isRu) food?.nameRu else food?.nameEn)
                ?: context.getString(R.string.common_food_fallback)

            val (saltStr, sodiumStr) = computeEntrySaltSodium(e, food, nutrientsByFood[e.foodId].orEmpty())
            sb.appendLine(
                listOf(
                    "FOOD",
                    DateUtils.formatIso(e.dateEpochDay),
                    csvEscape(mealName ?: context.getString(R.string.common_meal_fallback)),
                    csvEscape(itemName),
                    String.format(Locale.US, "%.1f", e.loggedGrams),
                    e.preparationState.name,
                    String.format(Locale.US, "%.1f", e.calories),
                    String.format(Locale.US, "%.1f", e.protein),
                    String.format(Locale.US, "%.1f", e.fat),
                    String.format(Locale.US, "%.1f", e.carbs),
                    saltStr,
                    sodiumStr,
                    ""
                ).joinToString(",")
            )
        }
        for (w in waters) {
            sb.appendLine(
                "WATER,${DateUtils.formatIso(w.dateEpochDay)},,${csvEscape(w.customName ?: w.beverageType.name)},${w.volumeMl},,,,,,,,${w.beverageType.name}"
            )
        }
        for (wt in weights) {
            sb.appendLine(
                "WEIGHT,${DateUtils.formatIso(wt.dateEpochDay)},,Weight,${wt.weightKg},,,,,,,,${csvEscape(wt.note.orEmpty())}"
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        file
    }

    suspend fun exportNutritionReportPdf(): File = withContext(Dispatchers.IO) {
        val today = DateUtils.todayEpochDay()
        val start = today - 6
        val entries = db.diaryDao().getEntriesInRangeOnce(start, today)
        val foods = db.foodDao().getAllFoodsOnce().associateBy { it.id }
        val foodIds = entries.mapNotNull { it.foodId }.distinct()
        val nutrientsByFood = if (foodIds.isEmpty()) emptyMap()
        else db.foodDao().getNutrientsForFoods(foodIds).groupBy { it.foodId }

        val goals = db.profileAndSettingsDao().getGoalsOnce()
        val weights = db.hydrationAndBodyDao().getAllWeightsOnce().takeLast(7)

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.rgb(21, 24, 30)
            textSize = 18f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.rgb(66, 76, 94)
            textSize = 13f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(38, 42, 50)
            textSize = 10.5f
            isAntiAlias = true
        }

        var y = 52f
        canvas.drawText(context.getString(R.string.pdf_report_title), 40f, y, titlePaint)
        y += 22f
        canvas.drawText(
            context.getString(R.string.pdf_report_period_fmt, DateUtils.formatIso(start), DateUtils.formatIso(today)),
            40f, y, bodyPaint
        )
        y += 28f

        canvas.drawText(context.getString(R.string.pdf_daily_targets), 40f, y, headingPaint)
        y += 18f
        if (goals != null) {
            canvas.drawText(
                context.getString(
                    R.string.pdf_targets_line_fmt,
                    goals.targetCalories,
                    goals.proteinGrams,
                    goals.fatGrams,
                    goals.carbsGrams,
                    goals.saltGoalGrams,
                    goals.waterGoalMl
                ),
                40f, y, bodyPaint
            )
        }
        y += 28f

        canvas.drawText(context.getString(R.string.pdf_daily_summary), 40f, y, headingPaint)
        y += 18f
        val byDay = entries.groupBy { it.dateEpochDay }
        for (day in start..today) {
            val list = byDay[day].orEmpty()
            val kcal = list.sumOf { it.calories }.roundToInt()
            val p = list.sumOf { it.protein }.roundToInt()
            val f = list.sumOf { it.fat }.roundToInt()
            val c = list.sumOf { it.carbs }.roundToInt()
            var saltTotal = 0.0
            for (e in list) {
                val saltVal = computeEntrySaltGrams(e, e.foodId?.let { foods[it] }, nutrientsByFood[e.foodId].orEmpty())
                if (saltVal != null) saltTotal += saltVal
            }
            canvas.drawText(
                context.getString(
                    R.string.pdf_day_line_fmt,
                    DateUtils.formatIso(day),
                    kcal, p, f, c, saltTotal, list.size
                ),
                40f, y, bodyPaint
            )
            y += 16f
        }

        y += 18f
        canvas.drawText(context.getString(R.string.pdf_recent_weights), 40f, y, headingPaint)
        y += 18f
        val unitKg = context.getString(R.string.unit_kg)
        if (weights.isEmpty()) {
            canvas.drawText(context.getString(R.string.pdf_no_weights), 40f, y, bodyPaint)
        } else {
            for (wt in weights) {
                canvas.drawText("${DateUtils.formatIso(wt.dateEpochDay)} — ${wt.weightKg} $unitKg", 40f, y, bodyPaint)
                y += 16f
            }
        }

        y += 24f
        canvas.drawText(
            context.getString(R.string.pdf_disclaimer),
            40f, y.coerceAtMost(810f), bodyPaint
        )

        pdf.finishPage(page)
        val file = File(exportsDir(), "gramm_report_${DateUtils.formatIso(today)}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    private fun computeEntrySaltGrams(
        entry: MealEntryEntity,
        food: FoodEntity?,
        nutrients: List<FoodNutrientEntity>
    ): Double? {
        val byCode = nutrients.associateBy { it.nutrientCode }
        val salt = byCode["salt"]
        val sodium = byCode["sodium"]
        val pair = SaltSodiumConverter.resolvePair(
            saltGrams = salt?.amountPer100g,
            saltStatus = salt?.status ?: NutrientValueStatus.UNKNOWN,
            sodiumMg = sodium?.amountPer100g,
            sodiumStatus = sodium?.status ?: NutrientValueStatus.UNKNOWN
        )
        val per100 = pair.saltGrams ?: return null
        val effectiveGrams = CookingWeightCalculator.rawEquivalentGrams(
            loggedGrams = entry.loggedGrams,
            preparationState = entry.preparationState,
            yieldFactor = entry.yieldFactor,
            foodCardIsAlreadyCooked = food?.isAlreadyCooked ?: true
        )
        return per100 * (effectiveGrams / 100.0)
    }

    private fun computeEntrySaltSodium(
        entry: MealEntryEntity,
        food: FoodEntity?,
        nutrients: List<FoodNutrientEntity>
    ): Pair<String, String> {
        val byCode = nutrients.associateBy { it.nutrientCode }
        val salt = byCode["salt"]
        val sodium = byCode["sodium"]
        val pair = SaltSodiumConverter.resolvePair(
            saltGrams = salt?.amountPer100g,
            saltStatus = salt?.status ?: NutrientValueStatus.UNKNOWN,
            sodiumMg = sodium?.amountPer100g,
            sodiumStatus = sodium?.status ?: NutrientValueStatus.UNKNOWN
        )
        val effectiveGrams = CookingWeightCalculator.rawEquivalentGrams(
            loggedGrams = entry.loggedGrams,
            preparationState = entry.preparationState,
            yieldFactor = entry.yieldFactor,
            foodCardIsAlreadyCooked = food?.isAlreadyCooked ?: true
        )
        val factor = effectiveGrams / 100.0
        val saltStr = pair.saltGrams?.let { String.format(Locale.US, "%.2f", it * factor) }.orEmpty()
        val sodiumStr = pair.sodiumMg?.let { String.format(Locale.US, "%.0f", it * factor) }.orEmpty()
        return saltStr to sodiumStr
    }

    suspend fun createJsonBackup(): File = withContext(Dispatchers.IO) {
        val snapshot = GrammBackupSnapshot(
            diaryEntries = db.diaryDao().getAllEntriesOnce().map {
                BackupMealEntry(
                    it.dateEpochDay, it.mealId, it.foodId, it.customLabel,
                    it.loggedGrams, it.preparationState.name, it.yieldFactor,
                    it.calories, it.protein, it.fat, it.carbs
                )
            },
            waterEntries = db.hydrationAndBodyDao().getAllWaterOnce().map {
                BackupWaterEntry(it.dateEpochDay, it.volumeMl, it.beverageType.name, it.customName, it.customCoefficient)
            },
            weightEntries = db.hydrationAndBodyDao().getAllWeightsOnce().map {
                BackupWeightEntry(it.dateEpochDay, it.weightKg, it.note)
            },
            bodyMeasurements = db.hydrationAndBodyDao().getAllMeasurementsOnce().map {
                BackupBodyMeasurement(it.dateEpochDay, it.waistCm, it.hipsCm, it.chestCm, it.armsCm, it.legsCm, it.bodyFatPct, it.note)
            }
        )
        val file = File(backupsDir(), "gramm_backup_latest.json")
        file.writeText(json.encodeToString(snapshot), Charsets.UTF_8)
        file
    }

    suspend fun restoreLatestJsonBackup(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(backupsDir(), "gramm_backup_latest.json")
            if (!file.exists()) error("No backup file found")
            val snapshot = json.decodeFromString(GrammBackupSnapshot.serializer(), file.readText())
            var restored = 0
            val meals = db.diaryDao().getAllMealsOnce()
            val fallbackMealId = meals.firstOrNull()?.id ?: 1L
            val validMealIds = meals.map { it.id }.toSet()

            for (e in snapshot.diaryEntries) {
                db.diaryDao().insertEntry(
                    MealEntryEntity(
                        dateEpochDay = e.dateEpochDay,
                        mealId = if (e.mealId in validMealIds) e.mealId else fallbackMealId,
                        foodId = e.foodId,
                        customLabel = e.customLabel,
                        loggedGrams = e.loggedGrams,
                        preparationState = runCatching { com.gramm.app.domain.model.PreparationState.valueOf(e.preparationState) }
                            .getOrDefault(com.gramm.app.domain.model.PreparationState.RAW),
                        yieldFactor = e.yieldFactor,
                        calories = e.calories,
                        protein = e.protein,
                        fat = e.fat,
                        carbs = e.carbs
                    )
                )
                restored++
            }
            for (w in snapshot.waterEntries) {
                db.hydrationAndBodyDao().insertWater(
                    WaterEntryEntity(
                        dateEpochDay = w.dateEpochDay,
                        volumeMl = w.volumeMl,
                        beverageType = runCatching { com.gramm.app.domain.model.BeverageType.valueOf(w.beverageType) }
                            .getOrDefault(com.gramm.app.domain.model.BeverageType.WATER),
                        customName = w.customName,
                        customCoefficient = w.customCoefficient
                    )
                )
                restored++
            }
            for (wt in snapshot.weightEntries) {
                db.hydrationAndBodyDao().insertWeight(
                    WeightEntryEntity(dateEpochDay = wt.dateEpochDay, weightKg = wt.weightKg, note = wt.note)
                )
                restored++
            }
            for (m in snapshot.bodyMeasurements) {
                db.hydrationAndBodyDao().insertMeasurement(
                    BodyMeasurementEntity(
                        dateEpochDay = m.dateEpochDay,
                        waistCm = m.waistCm, hipsCm = m.hipsCm, chestCm = m.chestCm,
                        armsCm = m.armsCm, legsCm = m.legsCm, bodyFatPct = m.bodyFatPct, note = m.note
                    )
                )
                restored++
            }
            restored
        }
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}

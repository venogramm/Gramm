package com.gramm.app

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.gramm.app.core.locale.AppLocaleManager
import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.local.seed.DatabaseSeeder
import com.gramm.app.data.local.seed.ExpandedRussianMarketCatalogV6
import com.gramm.app.domain.model.ThemePreset
import com.gramm.app.presentation.theme.GrammThemePaletteResolver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PostBetaUpdateTest {

    private fun contrastRatio(a: Color, b: Color): Double {
        val l1 = a.luminance().toDouble()
        val l2 = b.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun localeAutoDetection_supportsRuAndEn_andFallsBackToEn() {
        assertEquals("ru", AppLocaleManager.resolveSystemLanguageTag(Locale("ru", "RU")))
        assertEquals("en", AppLocaleManager.resolveSystemLanguageTag(Locale.US))
        assertEquals("en", AppLocaleManager.resolveSystemLanguageTag(Locale.GERMAN))
        assertEquals("en", AppLocaleManager.resolveSystemLanguageTag(Locale.JAPANESE))
        assertEquals("ru", AppLocaleManager.normalizeTag("RU"))
        assertEquals("en", AppLocaleManager.normalizeTag("fr"))
    }

    @Test
    fun allThemePalettes_includingSilver_haveReadableContrastInLightDarkAndOled() {
        for (preset in ThemePreset.entries) {
            for ((useDark, isOled) in listOf(false to false, true to false, true to true)) {
                val scheme = GrammThemePaletteResolver.buildColorScheme(
                    preset = preset,
                    useDark = useDark,
                    isOled = isOled,
                    highContrast = false
                )
                val primaryVsBg = contrastRatio(scheme.primary, scheme.background)
                val onPrimaryVsPrimary = contrastRatio(scheme.onPrimary, scheme.primary)
                val onSurfaceVsSurface = contrastRatio(scheme.onSurface, scheme.surface)

                assertTrue(
                    "Preset=$preset dark=$useDark oled=$isOled primary/bg contrast too low: $primaryVsBg",
                    primaryVsBg >= 4.0
                )
                assertTrue(
                    "Preset=$preset dark=$useDark oled=$isOled onPrimary/primary contrast too low: $onPrimaryVsPrimary",
                    onPrimaryVsPrimary >= 4.5
                )
                assertTrue(
                    "Preset=$preset dark=$useDark oled=$isOled onSurface/surface contrast too low: $onSurfaceVsSurface",
                    onSurfaceVsSurface >= 10.0
                )
            }
        }
    }

    @Test
    fun expandedRussianCatalogV6_seedsIdempotentlyAndPreservesUnknownNutrients() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GrammDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            DatabaseSeeder.seedIfNeeded(db)
            val countAfterFirst = db.foodDao().countFoods()
            assertTrue("Expected large Russian catalog (>=150 foods), got $countAfterFirst", countAfterFirst >= 150)

            val insertedSecondRun = ExpandedRussianMarketCatalogV6.seedV6Catalog(db)
            assertEquals("Second seed run must be idempotent (0 duplicates)", 0, insertedSecondRun)

            val foods = db.foodDao().getAllFoodsOnce()
            val kefir = foods.firstOrNull { it.nameRu.contains("Кефир 2.5%") }
            assertTrue("Expected Кефир 2.5% in catalog", kefir != null)

            val borscht = foods.firstOrNull { it.nameRu.contains("Борщ классический") }
            assertTrue("Expected Борщ классический in catalog", borscht != null)
            val borschtNutrients = db.foodDao().getNutrientsForFood(borscht!!.id)
            assertTrue("Borscht should have fiber recorded", borschtNutrients.any { it.nutrientCode == "fiber" })
            assertTrue(
                "Unverified vitamin B12 must not be fabricated",
                borschtNutrients.none { it.nutrientCode == "vit_b12" }
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun migration4To5_preservesAppSettingsAndAddsPerformanceIndices() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_4_5_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE app_settings (
                                id INTEGER NOT NULL PRIMARY KEY,
                                onboardingCompleted INTEGER NOT NULL,
                                languageTag TEXT NOT NULL,
                                cloudSyncEnabled INTEGER NOT NULL,
                                notificationsMasterEnabled INTEGER NOT NULL,
                                waterRemindersEnabled INTEGER NOT NULL,
                                waterReminderIntervalMinutes INTEGER NOT NULL,
                                waterReminderStartMinutes INTEGER NOT NULL,
                                waterReminderEndMinutes INTEGER NOT NULL,
                                waterReminderDaysCsv TEXT NOT NULL,
                                mealRemindersEnabled INTEGER NOT NULL,
                                notificationsMutedUntilEpochMs INTEGER NOT NULL,
                                dashboardBlocksOrderCsv TEXT NOT NULL,
                                hiddenDashboardBlocksCsv TEXT NOT NULL,
                                selectedAppIcon TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE TABLE food (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, source TEXT NOT NULL, nameRu TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE meal_entry (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, dateEpochDay INTEGER NOT NULL, mealId INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE water_entry (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, dateEpochDay INTEGER NOT NULL, createdAtEpochMs INTEGER NOT NULL)")
                        db.execSQL(
                            """
                            INSERT INTO app_settings VALUES (
                                1, 1, 'ru', 0, 1, 1, 90, 540, 1260, '1,2,3,4,5,6,7', 1, 0,
                                'CALORIES,MACROS', '', 'SILVER'
                            )
                            """.trimIndent()
                        )
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        try {
            val sqliteDb = helper.writableDatabase
            GrammDatabase.MIGRATION_4_5.migrate(sqliteDb)

            sqliteDb.query("SELECT onboardingCompleted, languageTag, selectedAppIcon, languageManuallySelected, notificationPermissionPrompted FROM app_settings WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
                assertEquals("ru", c.getString(1))
                assertEquals("SILVER", c.getString(2))
                assertEquals(0, c.getInt(3))
                assertEquals(0, c.getInt(4))
            }

            val indices = mutableSetOf<String>()
            sqliteDb.query("SELECT name FROM sqlite_master WHERE type = 'index'").use { c ->
                while (c.moveToNext()) indices.add(c.getString(0))
            }
            assertTrue("index_food_source_nameRu" in indices)
            assertTrue("index_meal_entry_dateEpochDay_mealId" in indices)
            assertTrue("index_water_entry_dateEpochDay_createdAtEpochMs" in indices)
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }
}

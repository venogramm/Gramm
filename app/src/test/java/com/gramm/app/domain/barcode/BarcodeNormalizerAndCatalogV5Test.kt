package com.gramm.app.domain.barcode

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gramm.app.data.local.GrammDatabase
import com.gramm.app.data.local.entity.GoalHistoryEntity
import com.gramm.app.data.local.seed.DatabaseSeeder
import com.gramm.app.data.local.seed.ExpandedFoodsCatalogV5
import com.gramm.app.domain.model.NutritionGoalType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BarcodeNormalizerAndCatalogV5Test {

    @Test
    fun barcodeNormalizer_preservesLeadingZerosAndValidatesGs1() {
        // EAN-13 with leading zero (valid GS1 check digit)
        val ean13LeadingZero = BarcodeNormalizer.normalize("0049000028904")
        assertNotNull(ean13LeadingZero)
        assertEquals("0049000028904", ean13LeadingZero!!.normalizedValue)
        assertEquals(RetailBarcodeFormat.EAN_13, ean13LeadingZero.format)
        assertTrue(ean13LeadingZero.isValidCheckDigit)
        assertTrue("0049000028904" in ean13LeadingZero.lookupCandidates)
        assertTrue("049000028904" in ean13LeadingZero.lookupCandidates)

        // UPC-A (12 digits) -> also produces 0-prefixed EAN-13 candidate
        val upcA = BarcodeNormalizer.normalize("036000291452")
        assertNotNull(upcA)
        assertEquals(RetailBarcodeFormat.UPC_A, upcA!!.format)
        assertTrue(upcA.isValidCheckDigit)
        assertTrue("0036000291452" in upcA.lookupCandidates)

        // EAN-8 (valid check digit)
        val ean8 = BarcodeNormalizer.normalize("96385074")
        assertNotNull(ean8)
        assertEquals(RetailBarcodeFormat.EAN_8, ean8!!.format)
        assertTrue(ean8.isValidCheckDigit)

        // UPC-E expansion to UPC-A & EAN-13
        val upcE = BarcodeNormalizer.normalize("04210005", hintedFormat = RetailBarcodeFormat.UPC_E)
        assertNotNull(upcE)
        assertEquals(RetailBarcodeFormat.UPC_E, upcE!!.format)
        assertTrue(upcE.lookupCandidates.any { it.length == 12 })

        // Corrupted check digit must be flagged invalid
        val invalid = BarcodeNormalizer.normalize("4607065370019")
        assertNotNull(invalid)
        assertFalse(invalid!!.isValidCheckDigit)
    }

    @Test
    fun expandedCatalogV5_seedsOver280UniqueValidFoodsAndGoalHistoryPersists() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GrammDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            DatabaseSeeder.seedIfNeeded(db)
            val allFoods = db.foodDao().getAllFoodsOnce()
            assertTrue("Expected >= 280 offline foods after v5 seeding, got ${allFoods.size}", allFoods.size >= 280)

            // No duplicate name+brand pairs
            val keys = allFoods.map { "${it.nameRu.trim().lowercase()}|${it.brandName?.trim()?.lowercase().orEmpty()}" }
            assertEquals("Duplicate foods detected in seeded catalog", keys.size, keys.toSet().size)

            // Every item in ExpandedFoodsCatalogV5 has valid non-negative macros
            ExpandedFoodsCatalogV5.allItems().forEach { item ->
                assertTrue(item.kcal >= 0.0)
                assertTrue(item.p >= 0.0)
                assertTrue(item.f >= 0.0)
                assertTrue(item.c >= 0.0)
                assertTrue(item.serving > 0.0)
            }

            // Re-running seeder must be 100% idempotent
            val secondInsertCount = ExpandedFoodsCatalogV5.seedV5Catalog(db)
            assertEquals(0, secondInsertCount)

            // GoalHistoryEntity persistence
            db.profileAndSettingsDao().insertGoalHistory(
                GoalHistoryEntity(
                    reason = "ONBOARDING",
                    goalType = NutritionGoalType.MAINTENANCE,
                    bmrKcal = 1650,
                    tdeeKcal = 2350,
                    targetCalories = 2350,
                    proteinGrams = 120,
                    fatGrams = 73,
                    carbsGrams = 303,
                    isManualOverride = false,
                    weightKgAtChange = 72.0
                )
            )
            val history = db.profileAndSettingsDao().getGoalHistoryOnce()
            assertEquals(1, history.size)
            assertEquals("ONBOARDING", history.first().reason)
        } finally {
            db.close()
        }
    }
}

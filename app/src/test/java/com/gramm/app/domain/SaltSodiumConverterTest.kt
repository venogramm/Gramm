package com.gramm.app.domain

import com.gramm.app.domain.calculator.BiochemicalAnalyzer
import com.gramm.app.domain.calculator.LoggedItemNutrientInput
import com.gramm.app.domain.calculator.NutrientDefinition
import com.gramm.app.domain.calculator.NutrientSnapshot
import com.gramm.app.domain.calculator.SaltSodiumConverter
import com.gramm.app.domain.model.NutrientCategory
import com.gramm.app.domain.model.NutrientValueStatus
import org.junit.Assert.*
import org.junit.Test

class SaltSodiumConverterTest {

    @Test
    fun `2000 mg sodium converts accurately to 5g salt`() {
        val salt = SaltSodiumConverter.saltGramsFromSodiumMg(2000.0)
        assertEquals(5.0, salt, 0.001)
    }

    @Test
    fun `5g salt converts accurately to 2000 mg sodium`() {
        val sodium = SaltSodiumConverter.sodiumMgFromSaltGrams(5.0)
        assertEquals(2000.0, sodium, 0.1)
    }

    @Test
    fun `resolvePair derives salt from sodium without double counting`() {
        val pair = SaltSodiumConverter.resolvePair(
            saltGrams = null,
            saltStatus = NutrientValueStatus.UNKNOWN,
            sodiumMg = 800.0,
            sodiumStatus = NutrientValueStatus.KNOWN
        )
        assertEquals(NutrientValueStatus.KNOWN, pair.saltStatus)
        assertEquals(2.0, pair.saltGrams!!, 0.001)
        assertEquals(800.0, pair.sodiumMg!!, 0.1)
        assertTrue(pair.saltDerivedFromSodium)
        assertFalse(pair.sodiumDerivedFromSalt)
    }

    @Test
    fun `resolvePair derives sodium from salt when only salt is known`() {
        val pair = SaltSodiumConverter.resolvePair(
            saltGrams = 1.5,
            saltStatus = NutrientValueStatus.KNOWN,
            sodiumMg = null,
            sodiumStatus = NutrientValueStatus.UNKNOWN
        )
        assertEquals(NutrientValueStatus.KNOWN, pair.sodiumStatus)
        assertEquals(600.0, pair.sodiumMg!!, 0.1)
        assertTrue(pair.sodiumDerivedFromSalt)
        assertFalse(pair.saltDerivedFromSodium)
    }

    @Test
    fun `resolvePair preserves UNKNOWN when both salt and sodium are missing`() {
        val pair = SaltSodiumConverter.resolvePair(
            saltGrams = null,
            saltStatus = NutrientValueStatus.UNKNOWN,
            sodiumMg = null,
            sodiumStatus = NutrientValueStatus.UNKNOWN
        )
        assertEquals(NutrientValueStatus.UNKNOWN, pair.saltStatus)
        assertEquals(NutrientValueStatus.UNKNOWN, pair.sodiumStatus)
        assertNull(pair.saltGrams)
        assertNull(pair.sodiumMg)
    }

    @Test
    fun `BiochemicalAnalyzer derives daily salt from sodium and applies custom salt goal`() {
        val defs = listOf(
            NutrientDefinition("salt", "Salt", "Соль", "g", NutrientCategory.ELECTROLYTE, 5.0, "WHO"),
            NutrientDefinition("sodium", "Sodium", "Натрий", "mg", NutrientCategory.ELECTROLYTE, 2000.0, "WHO")
        )
        val logged = listOf(
            LoggedItemNutrientInput(
                effectiveGrams = 200.0,
                nutrientsPer100g = mapOf(
                    "sodium" to NutrientSnapshot("sodium", 400.0, NutrientValueStatus.KNOWN)
                )
            )
        )
        val result = BiochemicalAnalyzer.analyze(defs, logged, customSaltGoalGrams = 4.0)
        val salt = result.first { it.definition.code == "salt" }
        val sodium = result.first { it.definition.code == "sodium" }

        // 200g * 400mg/100g = 800mg sodium -> 2.0g salt -> 50% of 4.0g custom goal
        assertEquals(800.0, sodium.totalAmount!!, 0.1)
        assertEquals(2.0, salt.totalAmount!!, 0.01)
        assertEquals(4.0, salt.definition.dailyReference, 0.001)
        assertEquals(50.0, salt.percentOfTarget!!, 0.1)
    }
}

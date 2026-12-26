package com.gramm.app.domain.calculator

import com.gramm.app.domain.model.NutrientValueStatus
import kotlin.math.roundToInt

data class ResolvedSaltSodiumPair(
    val saltGrams: Double?,
    val saltStatus: NutrientValueStatus,
    val sodiumMg: Double?,
    val sodiumStatus: NutrientValueStatus,
    val saltDerivedFromSodium: Boolean = false,
    val sodiumDerivedFromSalt: Boolean = false
)

/**
 * Bidirectional conversion between Salt (g) and Sodium (mg / g) using the standard
 * WHO / EU / RF nutritional conversion factor:
 *   Salt (g) = Sodium (g) × 2.5  = (Sodium (mg) / 1000) × 2.5
 *   Sodium (g) = Salt (g) ÷ 2.5  => Sodium (mg) = (Salt (g) / 2.5) × 1000
 *
 * Never double-counts salt and sodium as two independent totals; when only one is known
 * for a product, derives the equivalent counterpart cleanly while preserving UNKNOWN when both are absent.
 */
object SaltSodiumConverter {
    const val CONVERSION_FACTOR = 2.5
    const val DEFAULT_WHO_SALT_GOAL_GRAMS = 5.0
    const val WHO_DAILY_SALT_LIMIT_GRAMS = DEFAULT_WHO_SALT_GOAL_GRAMS
    const val DEFAULT_WHO_SODIUM_GOAL_MG = 2000.0

    fun saltGramsFromSodiumMg(sodiumMg: Double): Double {
        val safe = sodiumMg.coerceAtLeast(0.0)
        return roundTo2((safe / 1000.0) * CONVERSION_FACTOR)
    }

    fun sodiumMgFromSaltGrams(saltGrams: Double): Double {
        val safe = saltGrams.coerceAtLeast(0.0)
        return roundTo1((safe / CONVERSION_FACTOR) * 1000.0)
    }

    fun resolvePair(
        saltGrams: Double?,
        saltStatus: NutrientValueStatus,
        sodiumMg: Double?,
        sodiumStatus: NutrientValueStatus
    ): ResolvedSaltSodiumPair {
        val hasSalt = saltGrams != null && saltStatus != NutrientValueStatus.UNKNOWN
        val hasSodium = sodiumMg != null && sodiumStatus != NutrientValueStatus.UNKNOWN

        return when {
            hasSalt && hasSodium -> ResolvedSaltSodiumPair(
                saltGrams = saltGrams,
                saltStatus = saltStatus,
                sodiumMg = sodiumMg,
                sodiumStatus = sodiumStatus
            )
            hasSodium -> {
                val naMg = sodiumMg!!
                val derivedSalt = saltGramsFromSodiumMg(naMg)
                val derivedStatus = if (sodiumStatus == NutrientValueStatus.ZERO || derivedSalt == 0.0) {
                    NutrientValueStatus.ZERO
                } else {
                    NutrientValueStatus.KNOWN
                }
                ResolvedSaltSodiumPair(
                    saltGrams = derivedSalt,
                    saltStatus = derivedStatus,
                    sodiumMg = naMg,
                    sodiumStatus = sodiumStatus,
                    saltDerivedFromSodium = true
                )
            }
            hasSalt -> {
                val sG = saltGrams!!
                val derivedNa = sodiumMgFromSaltGrams(sG)
                val derivedStatus = if (saltStatus == NutrientValueStatus.ZERO || derivedNa == 0.0) {
                    NutrientValueStatus.ZERO
                } else {
                    NutrientValueStatus.KNOWN
                }
                ResolvedSaltSodiumPair(
                    saltGrams = sG,
                    saltStatus = saltStatus,
                    sodiumMg = derivedNa,
                    sodiumStatus = derivedStatus,
                    sodiumDerivedFromSalt = true
                )
            }
            else -> ResolvedSaltSodiumPair(
                saltGrams = null,
                saltStatus = NutrientValueStatus.UNKNOWN,
                sodiumMg = null,
                sodiumStatus = NutrientValueStatus.UNKNOWN
            )
        }
    }

    fun resolvePair(
        salt: NutrientSnapshot?,
        sodium: NutrientSnapshot?
    ): Pair<NutrientSnapshot, NutrientSnapshot> {
        val resolved = resolvePair(
            saltGrams = salt?.amount,
            saltStatus = salt?.status ?: NutrientValueStatus.UNKNOWN,
            sodiumMg = sodium?.amount,
            sodiumStatus = sodium?.status ?: NutrientValueStatus.UNKNOWN
        )
        return NutrientSnapshot("salt", resolved.saltGrams, resolved.saltStatus) to
            NutrientSnapshot("sodium", resolved.sodiumMg, resolved.sodiumStatus)
    }

    private fun roundTo1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
    private fun roundTo2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}

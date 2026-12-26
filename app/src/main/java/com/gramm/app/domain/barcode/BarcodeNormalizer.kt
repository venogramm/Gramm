package com.gramm.app.domain.barcode

enum class RetailBarcodeFormat {
    EAN_13,
    EAN_8,
    UPC_A,
    UPC_E,
    GTIN_14,
    CODE_128,
    UNKNOWN
}

data class NormalizedBarcode(
    val rawValue: String,
    val normalizedValue: String,
    val format: RetailBarcodeFormat,
    val isValidCheckDigit: Boolean,
    val lookupCandidates: List<String>
)

/**
 * Strict GTIN / retail barcode normalizer.
 * - Preserves all leading zeros strictly as String (never converts to Int/Long).
 * - Validates GS1 Modulo-10 check digits for EAN-8, UPC-A (12), EAN-13 (13), and GTIN-14 (14).
 * - Expands UPC-E (8 digits) to UPC-A and EAN-13 lookup candidates.
 * - Produces ordered deduplicated lookup candidates so local DB and Open Food Facts match reliably.
 */
object BarcodeNormalizer {

    fun normalize(raw: String, hintedFormat: RetailBarcodeFormat? = null): NormalizedBarcode? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val digitsOnly = trimmed.filter { it.isDigit() }
        val isPureNumeric = trimmed.all { it.isDigit() || it.isWhitespace() || it == '-' }

        if (!isPureNumeric) {
            // Alphanumeric CODE_128 fallback
            val cleaned = trimmed.replace("\\s+".toRegex(), "")
            if (cleaned.length < 4 || cleaned.length > 64) return null
            return NormalizedBarcode(
                rawValue = trimmed,
                normalizedValue = cleaned,
                format = hintedFormat ?: RetailBarcodeFormat.CODE_128,
                isValidCheckDigit = true,
                lookupCandidates = listOf(cleaned)
            )
        }

        if (digitsOnly.isEmpty()) return null

        val detectedFormat = when {
            hintedFormat == RetailBarcodeFormat.UPC_E && (digitsOnly.length == 6 || digitsOnly.length == 8) -> RetailBarcodeFormat.UPC_E
            digitsOnly.length == 13 -> RetailBarcodeFormat.EAN_13
            digitsOnly.length == 12 -> RetailBarcodeFormat.UPC_A
            digitsOnly.length == 8 -> if (hintedFormat == RetailBarcodeFormat.UPC_E) RetailBarcodeFormat.UPC_E else RetailBarcodeFormat.EAN_8
            digitsOnly.length == 14 -> RetailBarcodeFormat.GTIN_14
            digitsOnly.length in 4..32 -> RetailBarcodeFormat.CODE_128
            else -> RetailBarcodeFormat.UNKNOWN
        }

        val candidates = linkedSetOf<String>()
        candidates.add(digitsOnly)

        val checkValid = when (detectedFormat) {
            RetailBarcodeFormat.EAN_13 -> {
                if (digitsOnly.startsWith("0")) {
                    // Equivalent UPC-A without leading zero
                    candidates.add(digitsOnly.substring(1))
                }
                isValidGs1CheckDigit(digitsOnly)
            }
            RetailBarcodeFormat.UPC_A -> {
                // Equivalent EAN-13 with leading zero
                candidates.add("0$digitsOnly")
                isValidGs1CheckDigit(digitsOnly)
            }
            RetailBarcodeFormat.EAN_8 -> {
                isValidGs1CheckDigit(digitsOnly)
            }
            RetailBarcodeFormat.UPC_E -> {
                val upcE8 = if (digitsOnly.length == 6) "0${digitsOnly}" else digitsOnly
                val expandedUpcA = expandUpcEToUpcA(upcE8)
                if (expandedUpcA != null) {
                    candidates.add(expandedUpcA)
                    candidates.add("0$expandedUpcA")
                    isValidGs1CheckDigit(expandedUpcA)
                } else {
                    false
                }
            }
            RetailBarcodeFormat.GTIN_14 -> {
                if (digitsOnly.startsWith("0")) {
                    candidates.add(digitsOnly.substring(1))
                }
                isValidGs1CheckDigit(digitsOnly)
            }
            RetailBarcodeFormat.CODE_128 -> true
            RetailBarcodeFormat.UNKNOWN -> false
        }

        return NormalizedBarcode(
            rawValue = trimmed,
            normalizedValue = digitsOnly,
            format = detectedFormat,
            isValidCheckDigit = checkValid,
            lookupCandidates = candidates.toList()
        )
    }

    /**
     * Standard GS1 Modulo-10 check digit validation for GTIN-8, GTIN-12 (UPC-A), GTIN-13 (EAN-13), GTIN-14.
     * Weights alternate 3 and 1 starting from the rightmost payload digit (just left of check digit).
     */
    fun isValidGs1CheckDigit(digits: String): Boolean {
        if (digits.length !in listOf(8, 12, 13, 14) || !digits.all { it.isDigit() }) return false
        val expectedCheck = computeGs1CheckDigit(digits.dropLast(1)) ?: return false
        return (digits.last() - '0') == expectedCheck
    }

    fun computeGs1CheckDigit(payloadWithoutCheck: String): Int? {
        if (payloadWithoutCheck.isEmpty() || !payloadWithoutCheck.all { it.isDigit() }) return null
        var sum = 0
        var weight = 3
        for (i in payloadWithoutCheck.length - 1 downTo 0) {
            sum += (payloadWithoutCheck[i] - '0') * weight
            weight = if (weight == 3) 1 else 3
        }
        return (10 - (sum % 10)) % 10
    }

    /**
     * Expands an 8-digit UPC-E (numberSystem + 6 digits + checkDigit) to 12-digit UPC-A.
     */
    fun expandUpcEToUpcA(upcE: String): String? {
        if (upcE.length != 8 || !upcE.all { it.isDigit() }) return null
        val ns = upcE[0]
        if (ns != '0' && ns != '1') return null
        val d1 = upcE[1]
        val d2 = upcE[2]
        val d3 = upcE[3]
        val d4 = upcE[4]
        val d5 = upcE[5]
        val d6 = upcE[6]
        val check = upcE[7]
        val body = when (d6) {
            '0', '1', '2' -> "$ns$d1$d2${d6}0000$d3$d4$d5"
            '3' -> "$ns$d1$d2${d3}00000$d4$d5"
            '4' -> "$ns$d1$d2$d3${d4}00000$d5"
            else -> "$ns$d1$d2$d3$d4${d5}0000$d6"
        }
        return "$body$check"
    }
}

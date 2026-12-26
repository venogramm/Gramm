package com.gramm.app.domain.search

import kotlin.math.min

/**
 * Fast bilingual (Russian/English) food search scorer supporting:
 * - partial matches
 * - brand matching
 * - Russian/English synonyms
 * - typo tolerance via bounded Levenshtein distance
 */
object FoodSearchMatcher {

    private val synonymGroups: List<Set<String>> = listOf(
        setOf("гречка", "гречневая", "buckwheat", "grechka"),
        setOf("курица", "куриная", "филе", "chicken", "poultry"),
        setOf("творог", "cottage", "tvorog", "curd"),
        setOf("овсянка", "овсяные", "геркулес", "oats", "oatmeal"),
        setOf("яйцо", "яйца", "egg", "eggs"),
        setOf("лосось", "семга", "сёмга", "salmon"),
        setOf("авокадо", "avocado"),
        setOf("рис", "rice"),
        setOf("банан", "banana"),
        setOf("яблоко", "apple"),
        setOf("говядина", "beef"),
        setOf("индейка", "turkey"),
        setOf("молоко", "milk"),
        setOf("кефир", "kefir"),
        setOf("йогурт", "yogurt"),
        setOf("сыр", "cheese"),
        setOf("хлеб", "bread"),
        setOf("картофель", "картошка", "potato"),
        setOf("макароны", "паста", "pasta"),
        setOf("помидор", "томат", "tomato"),
        setOf("огурец", "cucumber"),
        setOf("брокколи", "broccoli"),
        setOf("шпинат", "spinach"),
        setOf("миндаль", "almond"),
        setOf("орех", "walnut", "nut"),
        setOf("протеин", "whey", "protein")
    )

    private fun normalize(s: String): String =
        s.lowercase().replace('ё', 'е').trim()

    fun expandQueryTokens(rawQuery: String): List<String> {
        val baseTokens = normalize(rawQuery)
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        val expanded = LinkedHashSet<String>()
        for (token in baseTokens) {
            expanded.add(token)
            for (group in synonymGroups) {
                if (group.any { it.startsWith(token) || token.startsWith(it) }) {
                    expanded.addAll(group)
                }
            }
        }
        return expanded.toList()
    }

    /**
     * Returns relevance score > 0 if matched, or 0 if no match.
     */
    fun scoreMatch(
        query: String,
        nameRu: String,
        nameEn: String,
        brand: String? = null,
        barcode: String? = null
    ): Int {
        val normQuery = normalize(query)
        if (normQuery.isBlank()) return 1

        val nRu = normalize(nameRu)
        val nEn = normalize(nameEn)
        val nBrand = normalize(brand.orEmpty())
        val nBarcode = barcode.orEmpty().trim()

        if (nBarcode.isNotEmpty() && nBarcode == normQuery) return 1000
        if (nRu == normQuery || nEn == normQuery) return 500
        if (nRu.startsWith(normQuery) || nEn.startsWith(normQuery)) return 350
        if (nRu.contains(normQuery) || nEn.contains(normQuery)) return 250
        if (nBrand.isNotEmpty() && nBrand.contains(normQuery)) return 200

        // Synonym match
        val expanded = expandQueryTokens(normQuery)
        val combined = "$nRu $nEn $nBrand"
        for (syn in expanded) {
            if (combined.contains(syn)) return 160
        }

        // Typo tolerance on individual words
        val queryWords = normQuery.split(Regex("\\s+")).filter { it.length >= 3 }
        val targetWords = combined.split(Regex("[\\s,()\\-/]+")).filter { it.length >= 3 }
        var fuzzyHits = 0
        for (qw in queryWords) {
            val maxDist = if (qw.length >= 6) 2 else 1
            if (targetWords.any { tw -> levenshtein(qw, tw) <= maxDist }) {
                fuzzyHits++
            }
        }
        if (queryWords.isNotEmpty() && fuzzyHits == queryWords.size) {
            return 100
        }
        return 0
    }

    internal fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            System.arraycopy(curr, 0, prev, 0, b.length + 1)
        }
        return prev[b.length]
    }
}

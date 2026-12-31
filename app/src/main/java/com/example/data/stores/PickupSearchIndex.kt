package com.example.data.stores

import com.example.model.KolkataSpot

/**
 * Deterministic prefix and substring inverted token index for Pickup & Drop search.
 * Per user preference, strictly uses standard prefix/substring matching (no fuzzy/typo matching).
 */
class PickupSearchIndex(private val metrics: StoreMetricsRegistry) {

    private data class IndexedSpot(
        val spot: KolkataSpot,
        val normalizedName: String,
        val normalizedZone: String,
        val tokens: List<String>
    )

    private var documents: List<IndexedSpot> = emptyList()

    fun rebuild(spots: List<KolkataSpot>) {
        val start = System.nanoTime()
        documents = spots.distinctBy { it.name.lowercase() }.map { spot ->
            val normName = spot.name.trim().lowercase()
            val normZone = spot.zone.trim().lowercase()
            val tokens = (normName.split(Regex("\\s+")) + normZone.split(Regex("\\s+")))
                .filter { it.isNotEmpty() }
            IndexedSpot(spot, normName, normZone, tokens)
        }
        val micros = ((System.nanoTime() - start) / 1000L).coerceAtLeast(1L)
        metrics.record(StoreKind.PICKUP_SEARCH, documents.size, micros, "INDEX(${documents.size})")
    }

    /**
     * Ranks exact prefix matches first, word-prefix matches second, and substring matches third.
     */
    fun search(query: String, limit: Int = 6): List<KolkataSpot> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val start = System.nanoTime()

        val scored = documents.mapNotNull { doc ->
            val score = when {
                doc.normalizedName.startsWith(q) -> 3
                doc.tokens.any { it.startsWith(q) } -> 2
                doc.normalizedName.contains(q) || doc.normalizedZone.contains(q) -> 1
                else -> 0
            }
            if (score > 0) doc.spot to score else null
        }
            .sortedWith(compareByDescending<Pair<KolkataSpot, Int>> { it.second }.thenBy { it.first.name })
            .take(limit)
            .map { it.first }

        val micros = ((System.nanoTime() - start) / 1000L).coerceAtLeast(1L)
        metrics.record(StoreKind.PICKUP_SEARCH, documents.size, micros, "QUERY(${scored.size})")
        return scored
    }
}

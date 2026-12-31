package com.example.data.stores

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

data class OtpCacheEntry(
    val rideId: String,
    val code: String,
    val createdAtMs: Long,
    val expiresAtMs: Long
) {
    fun remainingSeconds(nowMs: Long = System.currentTimeMillis()): Int =
        (((expiresAtMs - nowMs) + 999L) / 1000L).toInt().coerceAtLeast(0)

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= expiresAtMs
}

/**
 * Redis-pattern in-memory TTL store for 4-digit ride start OTPs.
 * Every key expires automatically after 60 seconds with O(1) lookup.
 */
class OtpTtlStore(
    private val metrics: StoreMetricsRegistry,
    private val ttlMillis: Long = DEFAULT_OTP_TTL_MS
) {
    private val cache = ConcurrentHashMap<String, OtpCacheEntry>()
    private val _activeEntries = MutableStateFlow<Map<String, OtpCacheEntry>>(emptyMap())
    val activeEntries: StateFlow<Map<String, OtpCacheEntry>> = _activeEntries.asStateFlow()

    fun issueOtp(rideId: String, fixedCode: String? = null): OtpCacheEntry {
        val start = System.nanoTime()
        evictExpired()
        val code = fixedCode?.take(6)
            ?: (1000 + ((System.nanoTime() and 0x7FFFFFFFL) % 9000L).toInt()).toString()
        val now = System.currentTimeMillis()
        val entry = OtpCacheEntry(
            rideId = rideId,
            code = code,
            createdAtMs = now,
            expiresAtMs = now + ttlMillis
        )
        cache[rideId] = entry
        _activeEntries.value = cache.toMap()
        val micros = ((System.nanoTime() - start) / 1000L).coerceAtLeast(1L)
        metrics.record(StoreKind.OTP_TTL, cache.size, micros, "SETEX 60s")
        return entry
    }

    fun getOtp(rideId: String): OtpCacheEntry? {
        val start = System.nanoTime()
        evictExpired()
        val found = cache[rideId]
        val micros = ((System.nanoTime() - start) / 1000L).coerceAtLeast(1L)
        metrics.record(StoreKind.OTP_TTL, cache.size, micros, if (found != null) "GET HIT" else "GET MISS")
        return found
    }

    fun evictExpired(nowMs: Long = System.currentTimeMillis()) {
        var changed = false
        val iterator = cache.entries.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (item.value.isExpired(nowMs)) {
                iterator.remove()
                changed = true
            }
        }
        if (changed) {
            _activeEntries.value = cache.toMap()
        }
    }

    companion object {
        const val DEFAULT_OTP_TTL_MS = 60_000L
    }
}

package com.andalushospital.warddoctor.ai

import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * IPv4-First DNS Resolver for Android mobile networks & hotspots (especially Egyptian ISPs / cellular NAT).
 * Many mobile Wi-Fi routers advertise broken IPv6 routes that stall TLS handshakes for 15–30s before
 * falling back to IPv4. Sorting IPv4 addresses ahead of IPv6 eliminates silent connection blackholes
 * while preserving full IPv6 fallback when IPv4 is unavailable.
 */
object Ipv4FirstDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val all = Dns.SYSTEM.lookup(hostname)
        if (all.size <= 1) return all
        val v4 = all.filterIsInstance<Inet4Address>()
        val others = all.filter { it !is Inet4Address }
        return v4 + others
    }
}

/**
 * Mobile-hardened OkHttp stack engineered specifically for long-running AI SSE streams over mobile data & hotspots:
 * 1) IPv4-first DNS (no 20s dead IPv6 handshake stalls)
 * 2) HTTP/2 keep-alive PING every 15s (stops hotspot/carrier NAT routers from silently dropping idle streams while Gemini thinks!)
 * 3) Short-lived clean ConnectionPool (45s) + explicit `evictPool()` on any failure so Run #2 NEVER inherits a zombie socket
 * 4) Dedicated HTTP/1.1 fallback client for automatic recovery whenever HTTP/2 resets or stalls past first-byte watchdog
 */
object AiNetworkStack {

    private fun newDispatcher(): Dispatcher = Dispatcher().apply {
        maxRequests = 16
        maxRequestsPerHost = 8
    }

    fun createBaseClient(
        connectSec: Long = 12L,
        writeSec: Long = 35L,
        readSec: Long = 60L,
        callSec: Long = 0L,
        http1Only: Boolean = false
    ): OkHttpClient {
        val pool = ConnectionPool(4, 45, TimeUnit.SECONDS)
        val builder = OkHttpClient.Builder()
            .dns(Ipv4FirstDns)
            .dispatcher(newDispatcher())
            .connectionPool(pool)
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.CLEARTEXT))
            .retryOnConnectionFailure(true)
            .connectTimeout(connectSec, TimeUnit.SECONDS)
            .writeTimeout(writeSec, TimeUnit.SECONDS)
            .readTimeout(readSec, TimeUnit.SECONDS)
            .pingInterval(15, TimeUnit.SECONDS)
        if (callSec > 0L) {
            builder.callTimeout(callSec, TimeUnit.SECONDS)
        }
        if (http1Only) {
            builder.protocols(listOf(Protocol.HTTP_1_1))
        }
        return builder.build()
    }

    fun evictPool(client: OkHttpClient) {
        runCatching { client.connectionPool.evictAll() }
    }
}

/**
 * Lightweight in-memory Circuit Breaker & Health Tracker for AI (key, model) slots.
 *
 * When a free-tier endpoint returns 429 (quota), 503 (high demand), or stalls past TTFT watchdog,
 * we put that exact `(slotId)` on a short smart cooldown so the VERY NEXT scan bypasses the congested
 * route in 0.01s instead of wasting 30–50s slamming the same busy queue again!
 * Cooled-down slots remain at the tail as a last-resort fallback and auto-recover once cooldown expires.
 */
object AiModelHealthTracker {
    private val cooldownUntilMs = ConcurrentHashMap<String, Long>()

    fun slotKey(providerId: String, keyFingerprint: String, model: String): String =
        "${providerId.lowercase()}|$keyFingerprint|${model.trim().removePrefix("models/").lowercase()}"

    fun keyFingerprint(rawKey: String): String {
        val clean = rawKey.trim()
        return if (clean.length <= 6) "k0" else "k_${clean.takeLast(6).hashCode()}"
    }

    fun isCoolingDown(slotId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = cooldownUntilMs[slotId] ?: return false
        if (nowMs >= until) {
            cooldownUntilMs.remove(slotId)
            return false
        }
        return true
    }

    fun remainingCooldownSec(slotId: String, nowMs: Long = System.currentTimeMillis()): Int {
        val until = cooldownUntilMs[slotId] ?: return 0
        val rem = ((until - nowMs) / 1000L).toInt()
        return rem.coerceAtLeast(0)
    }

    fun recordSuccess(slotId: String) {
        cooldownUntilMs.remove(slotId)
    }

    fun recordTransientOverload(slotId: String, nowMs: Long = System.currentTimeMillis()) {
        // 40s cooldown for 503 / TTFT stall / mid-stream drop
        cooldownUntilMs[slotId] = maxOf(cooldownUntilMs[slotId] ?: 0L, nowMs + 40_000L)
    }

    fun recordRateLimit(slotId: String, isDailyQuota: Boolean = false, nowMs: Long = System.currentTimeMillis()) {
        // 65s for RPM/TPM burst limit; 10 min for daily RPD exhaustion
        val durationMs = if (isDailyQuota) 600_000L else 65_000L
        cooldownUntilMs[slotId] = maxOf(cooldownUntilMs[slotId] ?: 0L, nowMs + durationMs)
    }

    /**
     * Stable partition: moves healthy candidates ahead of cooled-down candidates while preserving
     * relative user priority inside each group.
     */
    fun <T> prioritizeHealthy(
        items: List<T>,
        slotIdFor: (T) -> String,
        nowMs: Long = System.currentTimeMillis()
    ): List<T> {
        if (items.size <= 1) return items
        val (cooling, healthy) = items.partition { isCoolingDown(slotIdFor(it), nowMs) }
        return healthy + cooling
    }

    fun clearAll() {
        cooldownUntilMs.clear()
    }
}

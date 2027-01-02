package com.andalushospital.warddoctor.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 3-Layer Resilient DNS Resolver engineered for Egyptian mobile hotspots & VoWiFi handoffs:
 * 1) System DNS sorted IPv4-first (eliminates broken IPv6 blackholes) with 15-min fresh IP cache.
 * 2) Zero-DNS DNS-over-HTTPS (DoH) fallback dialing raw IPs `8.8.8.8` (Google) & `1.1.1.1` (Cloudflare)
 *    whenever local hotspot/VoWiFi router DNS drops (`Unable to resolve host`).
 * 3) 90-minute stale IPv4 emergency cache if both System DNS and DoH fail transiently during network switch.
 */
object ResilientAiDns : Dns {
    private const val FRESH_TTL_MS = 15L * 60L * 1000L
    private const val STALE_TTL_MS = 90L * 60L * 1000L

    private data class CachedDnsEntry(
        val addresses: List<InetAddress>,
        val resolvedAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CachedDnsEntry>()
    private val ipv4Regex = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
    private val dohDataFieldRegex = Regex(""""data"\s*:\s*"(\d{1,3}(?:\.\d{1,3}){3})"""")

    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(Dns.SYSTEM)
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    private val AI_PREFETCH_HOSTS = listOf(
        "generativelanguage.googleapis.com",
        "api.groq.com",
        "openrouter.ai",
        "api.mistral.ai"
    )

    private fun sortIpv4First(all: List<InetAddress>): List<InetAddress> {
        if (all.size <= 1) return all
        val v4 = all.filterIsInstance<Inet4Address>()
        val others = all.filter { it !is Inet4Address }
        return v4 + others
    }

    internal fun parseDohIpv4Answers(jsonBody: String): List<InetAddress> {
        if (jsonBody.isBlank()) return emptyList()
        val found = LinkedHashSet<String>()
        dohDataFieldRegex.findAll(jsonBody).forEach { match ->
            val ip = match.groupValues[1]
            if (ipv4Regex.matches(ip)) {
                val octets = ip.split('.').mapNotNull { it.toIntOrNull() }
                if (octets.size == 4 && octets.all { it in 0..255 }) {
                    found.add(ip)
                }
            }
        }
        return found.mapNotNull { ip ->
            runCatching { InetAddress.getByName(ip) }.getOrNull()
        }
    }

    private fun queryDohByRawIp(hostname: String): List<InetAddress> {
        val safeHost = hostname.trim()
        if (safeHost.isBlank() || ipv4Regex.matches(safeHost)) return emptyList()
        val endpoints = listOf(
            "https://8.8.8.8/resolve?name=$safeHost&type=A",
            "https://1.1.1.1/dns-query?name=$safeHost&type=A"
        )
        for (url in endpoints) {
            val resolved = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/dns-json")
                    .get()
                    .build()
                dohClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) emptyList()
                    else parseDohIpv4Answers(resp.body?.string().orEmpty())
                }
            }.getOrDefault(emptyList())
            if (resolved.isNotEmpty()) return resolved
        }
        return emptyList()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val key = hostname.trim().lowercase()
        val now = System.currentTimeMillis()
        val cached = cache[key]

        // Layer 1: System DNS (IPv4-first)
        val systemResult = runCatching { sortIpv4First(Dns.SYSTEM.lookup(hostname)) }.getOrNull()
        if (!systemResult.isNullOrEmpty()) {
            cache[key] = CachedDnsEntry(systemResult, now)
            return systemResult
        }

        // Fast-path fresh cache hit if System DNS flickered on hotspot/VoWiFi handoff
        if (cached != null && now - cached.resolvedAtMs <= FRESH_TTL_MS && cached.addresses.isNotEmpty()) {
            return cached.addresses
        }

        // Layer 2: Zero-DNS DoH fallback directly over 8.8.8.8 / 1.1.1.1
        val dohResult = queryDohByRawIp(hostname)
        if (dohResult.isNotEmpty()) {
            cache[key] = CachedDnsEntry(dohResult, now)
            return dohResult
        }

        // Layer 3: Stale IPv4 emergency cache (up to 90 min)
        if (cached != null && now - cached.resolvedAtMs <= STALE_TTL_MS && cached.addresses.isNotEmpty()) {
            return cached.addresses
        }

        throw UnknownHostException("Unable to resolve host \"$hostname\" (System DNS & DoH 8.8.8.8/1.1.1.1 unavailable)")
    }

    /** Warms AI host IPv4 addresses quietly in background when opening AI Assistant. */
    fun prefetchAiHosts() {
        AI_PREFETCH_HOSTS.forEach { host ->
            runCatching { lookup(host) }
        }
    }

    internal fun seedCacheForTest(hostname: String, addresses: List<InetAddress>, resolvedAtMs: Long = System.currentTimeMillis()) {
        cache[hostname.trim().lowercase()] = CachedDnsEntry(addresses, resolvedAtMs)
    }

    internal fun clearCache() {
        cache.clear()
    }
}

/** Backward-compatible alias delegating to [ResilientAiDns]. */
object Ipv4FirstDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> = ResilientAiDns.lookup(hostname)
}

/**
 * Mobile-hardened OkHttp stack engineered specifically for long-running AI SSE streams over mobile data & hotspots:
 * 1) 3-layer Resilient DNS (IPv4-first + DoH 8.8.8.8/1.1.1.1 fallback + stale IP cache — survives VoWiFi/hotspot drops!)
 * 2) HTTP/2 keep-alive PING every 15s (stops hotspot/carrier NAT routers from silently dropping idle streams while Gemini thinks!)
 * 3) Short-lived clean ConnectionPool (45s) + explicit `evictPool()` on any failure so Run #2 NEVER inherits a zombie socket
 * 4) Dedicated HTTP/1.1 fallback client for automatic recovery whenever HTTP/2 resets or stalls past first-byte watchdog
 */
object AiNetworkStack {

    /**
     * Remembers when the user's current hotspot/VoWiFi drops HTTP/2 streams and succeeds over HTTP/1.1,
     * so subsequent scans connect over HTTP/1.1 directly on Attempt #1 (skipping the 18s HTTP/2 stall!).
     */
    @Volatile
    var preferHttp1ForSession: Boolean = false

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
            .dns(ResilientAiDns)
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

    /** Safe offline check using ConnectivityManager (returns true if service is unavailable in tests). */
    fun isNetworkAvailable(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)
}

/**
 * Lightweight in-memory Circuit Breaker & Health Tracker for AI (key, model) slots.
 *
 * When a free-tier endpoint returns 429 (quota), 503 (high demand), or stalls past TTFT watchdog,
 * we put that exact `(slotId)` on a 5-minute smart cooldown AND remember the fast winning sibling model
 * (e.g. `gemini-4-helium`) so the VERY NEXT scan hits the responsive model on Attempt #1 with zero delay!
 */
object AiModelHealthTracker {
    private val cooldownUntilMs = ConcurrentHashMap<String, Long>()
    private val fastWinnerByProvider = ConcurrentHashMap<String, Pair<String, Long>>()
    private const val FAST_WINNER_TTL_MS = 2L * 60L * 60L * 1000L // 2 hours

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

    fun recordFastWinner(providerId: String, model: String, nowMs: Long = System.currentTimeMillis()) {
        val clean = model.trim().removePrefix("models/")
        if (clean.isNotBlank()) {
            fastWinnerByProvider[providerId.lowercase()] = clean to nowMs
        }
    }

    fun fastWinnerModel(providerId: String, nowMs: Long = System.currentTimeMillis()): String? {
        val entry = fastWinnerByProvider[providerId.lowercase()] ?: return null
        if (nowMs - entry.second > FAST_WINNER_TTL_MS) {
            fastWinnerByProvider.remove(providerId.lowercase())
            return null
        }
        return entry.first
    }

    fun recordTransientOverload(slotId: String, nowMs: Long = System.currentTimeMillis()) {
        // 5-minute cooldown for 503 / TTFT stall / mid-stream drop so we never repeat the same failure loop!
        cooldownUntilMs[slotId] = maxOf(cooldownUntilMs[slotId] ?: 0L, nowMs + 300_000L)
    }

    fun recordRateLimit(slotId: String, isDailyQuota: Boolean = false, nowMs: Long = System.currentTimeMillis()) {
        // 2 min for RPM/TPM burst limit; 15 min for daily RPD exhaustion
        val durationMs = if (isDailyQuota) 900_000L else 120_000L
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
        fastWinnerByProvider.clear()
        AiNetworkStack.preferHttp1ForSession = false
    }
}

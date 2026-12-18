package com.v2ray.ang.handler

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.v2ray.ang.AppConfig
import com.v2ray.ang.core.AetherDelayTester
import com.v2ray.ang.dto.IPAPIInfo
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.util.CountryFlagResolver
import com.v2ray.ang.util.JsonUtil
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.Utils
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Resolves a server profile's destination country code during real-delay testing without stalling
 * concurrent ping batches. Results are cached per resolved IP and hostname in memory, deduplicating
 * simultaneous GeoIP lookups for nodes that share an endpoint IP.
 */
object ServerCountryResolver {

    private const val DNS_TIMEOUT_MS = 1_200L
    private const val GEOIP_TIMEOUT_MS = 1_800L
    private const val MAX_CACHE_ENTRIES = 1_024

    private val dnsExecutor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "CountryDnsResolve").apply { isDaemon = true }
    }

    private val geoIpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(GEOIP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(GEOIP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(GEOIP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .connectionPool(ConnectionPool(8, 2, TimeUnit.MINUTES))
            .followRedirects(true)
            .build()
    }

    private val hostToIpCache = ConcurrentHashMap<String, String>()
    private val ipToCountryCache = ConcurrentHashMap<String, String>()
    private val inFlightIpLookups = ConcurrentHashMap<String, CompletableFuture<String?>>()

    fun resolveCountryForProfile(guid: String, profile: ProfileItem): String? {
        if (profile.configType == EConfigType.AETHER) {
            CountryFlagResolver.extractAetherExitCountryCode(profile.aetherExitLoc)?.let { return it }
            CountryFlagResolver.extractCountryCodeFromRemarks(profile.remarks)?.let { return it }
        }

        val targetHost = extractTargetHost(guid, profile)
        if (!targetHost.isNullOrBlank()) {
            val resolvedIp = resolvePublicIp(targetHost)
            if (resolvedIp != null) {
                lookupCountryByIp(resolvedIp)?.let { return it }
            }
        }

        return CountryFlagResolver.extractFallbackCountryCode(profile)
    }

    private fun extractTargetHost(guid: String, profile: ProfileItem): String? {
        val candidate = when (profile.configType) {
            EConfigType.AETHER -> AetherDelayTester.probeHost(profile)
            EConfigType.CUSTOM, EConfigType.CUSTOM_OUTBOUND -> {
                profile.server?.takeIf { it.isNotBlank() } ?: extractCustomOutboundAddress(guid)
            }
            else -> profile.server
        }
        return candidate?.trim()?.removeSurrounding("[", "]")?.takeIf { it.isNotEmpty() }
    }

    private fun extractCustomOutboundAddress(guid: String): String? {
        val raw = MmkvManager.decodeServerRaw(guid)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val root = JsonParser.parseString(JsonUtil.sanitizeJson(raw)).asJsonObject
            val outbounds = root.getAsJsonArray("outbounds") ?: return null
            for (element in outbounds) {
                val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val protocol = obj.get("protocol")?.asString?.lowercase().orEmpty()
                if (protocol in setOf("freedom", "blackhole", "dns", "loopback")) continue
                val settings = obj.getAsJsonObject("settings") ?: continue
                findAddressInSettings(settings)?.let { return it }
            }
            null
        }.getOrNull()
    }

    private fun findAddressInSettings(settings: JsonElement): String? {
        val obj = settings.takeIf { it.isJsonObject }?.asJsonObject ?: return null
        obj.get("address")?.asString?.takeIf { it.isNotBlank() }?.let { return it }
        obj.getAsJsonArray("vnext")?.firstOrNull()?.asJsonObject?.get("address")?.asString
            ?.takeIf { it.isNotBlank() }?.let { return it }
        obj.getAsJsonArray("servers")?.firstOrNull()?.asJsonObject?.get("address")?.asString
            ?.takeIf { it.isNotBlank() }?.let { return it }
        obj.getAsJsonArray("peers")?.firstOrNull()?.asJsonObject?.get("endpoint")?.asString
            ?.substringBeforeLast(':')?.takeIf { it.isNotBlank() }?.let { return it }
        return null
    }

    private fun resolvePublicIp(host: String): String? {
        if (Utils.isPureIpAddress(host)) {
            return host.takeUnless(::isNonPublicAddress)
        }
        hostToIpCache[host]?.let { cached ->
            return cached.takeUnless(::isNonPublicAddress)
        }
        val address = runCatching {
            val future = dnsExecutor.submit<InetAddress> { InetAddress.getByName(host) }
            try {
                future.get(DNS_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            } catch (e: Exception) {
                future.cancel(true)
                null
            }
        }.getOrNull() ?: return null

        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isSiteLocalAddress || address.isLinkLocalAddress || address.isMulticastAddress) {
            return null
        }
        val ip = address.hostAddress?.substringBefore('%') ?: return null
        if (isNonPublicAddress(ip)) return null

        if (hostToIpCache.size > MAX_CACHE_ENTRIES) hostToIpCache.clear()
        hostToIpCache[host] = ip
        return ip
    }

    private fun isNonPublicAddress(ip: String): Boolean {
        val lower = ip.lowercase()
        return lower == "localhost" ||
            lower == "::1" ||
            lower == "::" ||
            lower.startsWith("127.") ||
            lower.startsWith("10.") ||
            lower.startsWith("192.168.") ||
            lower.startsWith("169.254.") ||
            lower.startsWith("0.") ||
            lower.startsWith("fc") ||
            lower.startsWith("fd") ||
            lower.startsWith("fe80:")
    }

    private fun lookupCountryByIp(ip: String): String? {
        ipToCountryCache[ip]?.let { return it }

        val created = CompletableFuture<String?>()
        val existing = inFlightIpLookups.putIfAbsent(ip, created)
        if (existing != null) {
            return runCatching { existing.get(GEOIP_TIMEOUT_MS + 300L, TimeUnit.MILLISECONDS) }.getOrNull()
        }

        return try {
            val resolved = fetchCountryCodeFromGeoIpApis(ip)
            if (resolved != null) {
                if (ipToCountryCache.size > MAX_CACHE_ENTRIES) ipToCountryCache.clear()
                ipToCountryCache[ip] = resolved
            }
            created.complete(resolved)
            resolved
        } catch (t: Throwable) {
            created.complete(null)
            LogUtil.d(AppConfig.TAG, "ServerCountryResolver failed for $ip: ${t.message}")
            null
        } finally {
            inFlightIpLookups.remove(ip, created)
        }
    }

    private fun fetchCountryCodeFromGeoIpApis(ip: String): String? {
        queryIpSb(ip)?.let { return it }
        queryCountryIs(ip)?.let { return it }
        return null
    }

    private fun queryIpSb(ip: String): String? {
        val body = executeGet("https://api.ip.sb/geoip/$ip") ?: return null
        val info = JsonUtil.fromJsonSafe(body, IPAPIInfo::class.java) ?: return null
        return listOf(info.country_code, info.countryCode, info.country, info.location?.country_code)
            .firstNotNullOfOrNull { CountryFlagResolver.normalizeCountryCode(it) }
    }

    private fun queryCountryIs(ip: String): String? {
        val body = executeGet("https://api.country.is/$ip") ?: return null
        val info = JsonUtil.fromJsonSafe(body, IPAPIInfo::class.java) ?: return null
        return listOf(info.country, info.country_code, info.countryCode)
            .firstNotNullOfOrNull { CountryFlagResolver.normalizeCountryCode(it) }
    }

    private fun executeGet(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .build()
        geoIpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()
        }
    }.getOrNull()
}

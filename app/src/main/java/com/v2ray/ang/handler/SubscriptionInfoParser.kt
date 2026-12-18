package com.v2ray.ang.handler

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import com.v2ray.ang.util.Utils
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import kotlin.math.pow

/**
 * Parses the account information subscription panels publish via:
 *
 * 1. HTTP response headers (`Subscription-Userinfo`, `Profile-Title`, `Support-Url`, `Profile-Web-Page-Url`),
 * 2. Subscription JSON response metadata, and
 * 3. Info-banner first configuration remarks (traffic used/remaining, days left, Telegram/panel links).
 *
 * Pure functions only, so the logic is covered by plain JVM tests.
 */
object SubscriptionInfoParser {
    private const val BASE64_PREFIX = "base64:"
    private const val MAX_TITLE_LENGTH = 100
    private const val MAX_URL_LENGTH = 2048
    private const val SECONDS_PER_DAY = 86_400L
    private const val MAX_REMARKS_DAYS = 36_500L

    /** Values at or above this are epoch milliseconds, not seconds (year 5138 in seconds). */
    private const val MILLIS_THRESHOLD = 100_000_000_000L

    private val SAFE_SCHEMES = setOf("http", "https", "tg")
    private val TELEGRAM_HOSTS = setOf("t.me", "telegram.me", "telegram.dog", "telegram.org")
    private val JSON_CONTAINER_KEYS = listOf("subscription", "meta", "userinfo", "user_info", "data", "info")

    private val SLASH_TRAFFIC_REGEX = Regex(
        """(\d+(?:[.,]\d+)?)\s*(TB|GB|MB|KB|TiB|GiB|MiB|KiB|B)\s*/\s*(\d+(?:[.,]\d+)?)\s*(TB|GB|MB|KB|TiB|GiB|MiB|KiB|B)""",
        RegexOption.IGNORE_CASE,
    )
    private val REMAINING_TRAFFIC_REGEX = Regex(
        """(?:remaining|remain|left|باقی(?:\s*مانده)?|حجم(?:\s*باقی(?:\s*مانده)?)?)\s*[:=]?\s*(\d+(?:[.,]\d+)?)\s*(TB|GB|MB|KB|TiB|GiB|MiB|KiB|B)""",
        RegexOption.IGNORE_CASE,
    )
    private val USED_TRAFFIC_REGEX = Regex(
        """(?:used|usage|consumed|مصرف(?:\s*شده)?)\s*[:=]?\s*(\d+(?:[.,]\d+)?)\s*(TB|GB|MB|KB|TiB|GiB|MiB|KiB|B)""",
        RegexOption.IGNORE_CASE,
    )
    private val TOTAL_TRAFFIC_REGEX = Regex(
        """(?:total|quota|limit|حجم\s*کل|کل)\s*[:=]?\s*(\d+(?:[.,]\d+)?)\s*(TB|GB|MB|KB|TiB|GiB|MiB|KiB|B)""",
        RegexOption.IGNORE_CASE,
    )
    private val SINGLE_TRAFFIC_LEFT_REGEX = Regex(
        """(\d+(?:[.,]\d+)?)\s*(TB|GB|MB|KB|TiB|GiB|MiB|KiB|B)\s*(?:left|remaining|باقی(?:\s*مانده)?)""",
        RegexOption.IGNORE_CASE,
    )
    private val DAYS_REMAINING_REGEX = Regex(
        """(?:(?:expires?|expir(?:y|ing)|remaining|remain|time|days?|زمان|اعتبار|باقی(?:\s*مانده)?)\s*[:=]?\s*)?(\d{1,5})\s*(?:days?|روز)(?:\s*(?:left|remaining|باقی(?:\s*مانده)?))?|(\d{1,5})\s*d(?:\s+(?:left|remaining)|\b(?=[|•·/\s]|$))""",
        RegexOption.IGNORE_CASE,
    )
    private val EXPLICIT_URL_REGEX = Regex(
        """(?:https?://|tg://|t\.me/|telegram\.me/|telegram\.dog/)[^\s<>()\[\]"'|]+""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Builds usage info from raw header values.
     *
     * @return null when the panel sent none of the supported headers, so the UI shows nothing.
     */
    fun parse(
        userInfo: String?,
        profileTitle: String?,
        supportUrl: String?,
        webPageUrl: String?,
        decodeBase64: (String) -> String = Utils::decode,
    ): SubscriptionUsageInfo? {
        val fields = parseUserInfoFields(userInfo)
        val title = decodeTitle(profileTitle, decodeBase64)
        val support = sanitizeLink(supportUrl)
        val webPage = sanitizeLink(webPageUrl)

        if (fields == null && title == null && support == null && webPage == null) return null

        return SubscriptionUsageInfo(
            upload = fields?.get("upload") ?: 0,
            download = fields?.get("download") ?: 0,
            total = fields?.get("total") ?: 0,
            expire = normalizeExpire(fields?.get("expire") ?: 0),
            title = title,
            supportUrl = support,
            webPageUrl = webPage,
        )
    }

    /**
     * Extracts subscription usage info, title, and links from a JSON subscription payload
     * (either raw JSON or base64-encoded JSON). Returns null when [rawBody] is not JSON or
     * carries no recognized metadata.
     */
    fun parseFromJson(
        rawBody: String?,
        nowMillis: Long = System.currentTimeMillis(),
        decodeBase64: (String) -> String = Utils::decode,
    ): SubscriptionUsageInfo? = runCatching {
        val trimmed = rawBody?.trim().orEmpty()
        if (trimmed.isEmpty()) return@runCatching null
        val jsonText = when {
            trimmed.startsWith("{") || trimmed.startsWith("[") -> trimmed
            else -> decodeBase64(trimmed).trim().takeIf { it.startsWith("{") || it.startsWith("[") }
        } ?: return@runCatching null

        val root = JsonParser.parseString(jsonText)
        parseJsonElement(root, nowMillis, decodeBase64)
    }.getOrNull()

    /**
     * Extracts subscription usage info, remaining days, and Telegram/panel links from the
     * remarks of the first configurations of a subscription (used as a fallback when headers or
     * JSON metadata are unavailable).
     */
    fun parseFromConfigRemarks(
        remarksList: List<String>,
        nowMillis: Long = System.currentTimeMillis(),
    ): SubscriptionUsageInfo? = runCatching {
        if (remarksList.isEmpty()) return@runCatching null

        var upload = 0L
        var download = 0L
        var total = 0L
        var expire = 0L
        var supportUrl: String? = null
        var webPageUrl: String? = null
        var hasTrafficOrExpire = false

        for (rawRemark in remarksList) {
            val remark = rawRemark.trim()
            if (remark.isEmpty()) continue

            if (total == 0L && download == 0L) {
                SLASH_TRAFFIC_REGEX.find(remark)?.let { m ->
                    val usedVal = parseTrafficBytes(m.groupValues[1], m.groupValues[2])
                    val totalVal = parseTrafficBytes(m.groupValues[3], m.groupValues[4])
                    if (usedVal != null && totalVal != null) {
                        download = usedVal
                        total = totalVal
                        hasTrafficOrExpire = true
                    }
                }
            }

            if (total == 0L && download == 0L) {
                val explicitUsed = USED_TRAFFIC_REGEX.find(remark)
                    ?.let { parseTrafficBytes(it.groupValues[1], it.groupValues[2]) }
                val explicitRemaining = REMAINING_TRAFFIC_REGEX.find(remark)
                    ?.let { parseTrafficBytes(it.groupValues[1], it.groupValues[2]) }
                    ?: SINGLE_TRAFFIC_LEFT_REGEX.find(remark)
                        ?.let { parseTrafficBytes(it.groupValues[1], it.groupValues[2]) }
                val explicitTotal = TOTAL_TRAFFIC_REGEX.find(remark)
                    ?.let { parseTrafficBytes(it.groupValues[1], it.groupValues[2]) }

                when {
                    explicitUsed != null && explicitTotal != null -> {
                        download = explicitUsed
                        total = explicitTotal
                        hasTrafficOrExpire = true
                    }
                    explicitUsed != null && explicitRemaining != null -> {
                        download = explicitUsed
                        total = (explicitUsed + explicitRemaining).coerceAtLeast(explicitUsed)
                        hasTrafficOrExpire = true
                    }
                    explicitTotal != null && explicitRemaining != null -> {
                        total = explicitTotal
                        download = (explicitTotal - explicitRemaining).coerceAtLeast(0L)
                        hasTrafficOrExpire = true
                    }
                    explicitRemaining != null -> {
                        download = 0L
                        total = explicitRemaining
                        hasTrafficOrExpire = true
                    }
                    explicitUsed != null -> {
                        download = explicitUsed
                        hasTrafficOrExpire = true
                    }
                }
            }

            if (expire == 0L) {
                DAYS_REMAINING_REGEX.find(remark)?.let { m ->
                    val rawDays = m.groupValues[1].ifEmpty { m.groupValues[2] }.toLongOrNull()
                    if (rawDays != null && rawDays in 0L..MAX_REMARKS_DAYS) {
                        expire = (nowMillis / 1000L).coerceAtLeast(0L) + rawDays * SECONDS_PER_DAY
                        hasTrafficOrExpire = true
                    }
                }
            }

            EXPLICIT_URL_REGEX.findAll(remark).forEach { match ->
                val rawLink = match.value.trimEnd('.', ',', ';', ')', ']')
                val normalized = if (
                    rawLink.startsWith("t.me/", ignoreCase = true) ||
                    rawLink.startsWith("telegram.me/", ignoreCase = true) ||
                    rawLink.startsWith("telegram.dog/", ignoreCase = true)
                ) {
                    "https://$rawLink"
                } else {
                    rawLink
                }
                val safe = sanitizeLink(normalized) ?: return@forEach
                if (isTelegramLink(safe)) {
                    if (supportUrl == null) supportUrl = safe
                } else {
                    if (webPageUrl == null) webPageUrl = safe
                }
            }
        }

        if (!hasTrafficOrExpire && supportUrl == null && webPageUrl == null) return@runCatching null

        SubscriptionUsageInfo(
            upload = upload,
            download = download,
            total = total,
            expire = expire,
            title = null,
            supportUrl = supportUrl,
            webPageUrl = webPageUrl,
        )
    }.getOrNull()

    /**
     * Merges [primary] and [fallback] without replacing any traffic, expiry, title, or link
     * field already present in [primary].
     */
    fun mergeUsageInfo(
        primary: SubscriptionUsageInfo?,
        fallback: SubscriptionUsageInfo?,
    ): SubscriptionUsageInfo? {
        if (primary == null) return fallback
        if (fallback == null) return primary
        val hasPrimaryTraffic = primary.total > 0L || primary.used > 0L
        return SubscriptionUsageInfo(
            upload = if (hasPrimaryTraffic) primary.upload else fallback.upload,
            download = if (hasPrimaryTraffic) primary.download else fallback.download,
            total = if (hasPrimaryTraffic) primary.total else fallback.total,
            expire = if (primary.expire > 0L) primary.expire else fallback.expire,
            title = primary.title ?: fallback.title,
            supportUrl = primary.supportUrl ?: fallback.supportUrl,
            webPageUrl = primary.webPageUrl ?: fallback.webPageUrl,
        )
    }

    /**
     * The subscription URL itself answers with the panel's information page when it is opened in
     * a browser (3x-ui, Marzban), so it is the fallback target of the "info page" button.
     */
    fun withWebPageFallback(info: SubscriptionUsageInfo, subscriptionUrl: String): SubscriptionUsageInfo {
        if (info.webPageUrl != null) return info
        return info.copy(webPageUrl = sanitizeLink(subscriptionUrl))
    }

    /** Returns [raw] when it is an http(s) or tg:// link that is safe to hand to ACTION_VIEW. */
    fun sanitizeLink(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty() || value.length > MAX_URL_LENGTH) return null
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme !in SAFE_SCHEMES) return null
        if (scheme != "tg" && uri.host.isNullOrEmpty()) return null
        return value
    }

    /** True for links that open in the Telegram app. */
    fun isTelegramLink(url: String?): Boolean {
        val uri = runCatching { URI(url.orEmpty().trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme == "tg") return true
        return uri.host?.lowercase(Locale.ROOT) in TELEGRAM_HOSTS
    }

    private fun parseJsonElement(
        element: JsonElement?,
        nowMillis: Long,
        decodeBase64: (String) -> String,
    ): SubscriptionUsageInfo? {
        if (element == null || element.isJsonNull) return null
        if (element.isJsonObject) {
            return parseJsonObject(element.asJsonObject, nowMillis, decodeBase64, insideContainer = false)
        }
        if (element.isJsonArray) {
            val arr = element.asJsonArray
            var merged: SubscriptionUsageInfo? = null
            val remarks = mutableListOf<String>()
            for (i in 0 until minOf(arr.size(), 5)) {
                val item = arr[i]
                if (item.isJsonObject) {
                    val obj = item.asJsonObject
                    merged = mergeUsageInfo(merged, parseJsonObject(obj, nowMillis, decodeBase64, insideContainer = false))
                    obj.firstString("remarks", "ps", "name", "tag")?.let { remarks += it }
                }
            }
            if (remarks.isNotEmpty()) {
                merged = mergeUsageInfo(merged, parseFromConfigRemarks(remarks, nowMillis))
            }
            return merged
        }
        return null
    }

    private fun looksLikeProxyConfig(obj: JsonObject): Boolean {
        return obj.has("outbounds") ||
            obj.has("inbounds") ||
            obj.has("protocol") ||
            obj.has("routing") ||
            obj.has("server") ||
            obj.has("add") ||
            obj.has("vnext") ||
            obj.has("servers")
    }

    private fun parseJsonObject(
        obj: JsonObject,
        nowMillis: Long,
        decodeBase64: (String) -> String,
        insideContainer: Boolean = false,
    ): SubscriptionUsageInfo? {
        val userInfoHeader = obj.firstString("subscription_userinfo", "subscription-userinfo", "userinfo")
        val explicitSupportUrl = obj.firstString("support_url", "supportUrl", "support-url", "telegram", "telegram_url", "channel")
        val explicitWebPageUrl = obj.firstString("profile_web_page_url", "profile-web-page-url", "web_page_url", "webPageUrl", "panel_url", "panelUrl")
        val headerParsed = parse(
            userInfo = userInfoHeader,
            profileTitle = null,
            supportUrl = explicitSupportUrl,
            webPageUrl = explicitWebPageUrl,
            decodeBase64 = decodeBase64,
        )

        var upload = headerParsed?.upload?.takeIf { it > 0L } ?: (obj.firstLong("upload", "up") ?: 0L)
        var download = headerParsed?.download?.takeIf { it > 0L } ?: (obj.firstLong("download", "down") ?: 0L)
        var total = headerParsed?.total?.takeIf { it > 0L } ?: (obj.firstLong("total", "quota", "limit") ?: 0L)
        val used = obj.firstLong("used", "usage")
        val remaining = obj.firstLong("remaining", "left", "remain")
        if (upload == 0L && download == 0L && used != null) {
            download = used.coerceAtLeast(0L)
        }
        if (remaining != null) {
            val safeRem = remaining.coerceAtLeast(0L)
            when {
                total > 0L && upload == 0L && download == 0L -> download = (total - safeRem).coerceAtLeast(0L)
                total == 0L && (upload + download) > 0L -> total = (upload + download + safeRem).coerceAtLeast(0L)
                total == 0L -> total = safeRem
            }
        }

        var expire = headerParsed?.expire?.takeIf { it > 0L }
            ?: normalizeExpire(obj.firstLong("expire", "expired_at", "expire_at", "expiry") ?: 0L)
        if (expire == 0L) {
            val days = obj.firstLong("days_left", "remaining_days", "days")
            if (days != null && days in 0L..MAX_REMARKS_DAYS) {
                expire = (nowMillis / 1000L).coerceAtLeast(0L) + days * SECONDS_PER_DAY
            }
        }

        val hasQuotaOrExpiry = userInfoHeader != null || upload > 0L || download > 0L || total > 0L || expire > 0L
        val hasLinks = headerParsed?.supportUrl != null || headerParsed?.webPageUrl != null
        val isProxyConfig = looksLikeProxyConfig(obj)
        val rawTitle = obj.firstString(
            "profile_title",
            "profile-title",
            "profileTitle",
            "subscription_title",
            "subscriptionTitle",
            "sub_title",
            "subTitle",
            "subscription_name",
            "subscriptionName",
            "sub_name",
            "subName",
        ) ?: if (!isProxyConfig) {
            obj.firstString("title")
                ?: if (insideContainer || hasQuotaOrExpiry || hasLinks) obj.firstString("name") else null
        } else {
            null
        }
        val decodedTitle = decodeTitle(rawTitle, decodeBase64)

        val direct = if (
            hasQuotaOrExpiry || decodedTitle != null || hasLinks
        ) {
            SubscriptionUsageInfo(
                upload = upload.coerceAtLeast(0L),
                download = download.coerceAtLeast(0L),
                total = total.coerceAtLeast(0L),
                expire = expire.coerceAtLeast(0L),
                title = decodedTitle,
                supportUrl = headerParsed?.supportUrl,
                webPageUrl = headerParsed?.webPageUrl,
            )
        } else {
            null
        }

        var merged = direct
        for (nestedKey in JSON_CONTAINER_KEYS) {
            val nested = obj.get(nestedKey) ?: continue
            if (nested.isJsonObject) {
                merged = mergeUsageInfo(
                    merged,
                    parseJsonObject(nested.asJsonObject, nowMillis, decodeBase64, insideContainer = true),
                )
            }
        }
        return merged
    }

    private fun JsonObject.firstString(vararg keys: String): String? {
        for (k in keys) {
            val el = get(k) ?: continue
            if (el.isJsonPrimitive && el.asJsonPrimitive.isString) {
                val s = el.asString.trim()
                if (s.isNotEmpty()) return s
            }
        }
        return null
    }

    private fun JsonObject.firstLong(vararg keys: String): Long? {
        for (k in keys) {
            val el = get(k) ?: continue
            if (!el.isJsonPrimitive) continue
            val prim = el.asJsonPrimitive
            val value = when {
                prim.isNumber -> runCatching { prim.asDouble }.getOrNull()?.takeIf { it.isFinite() }?.toLong()
                prim.isString -> {
                    val s = prim.asString.trim()
                    s.toLongOrNull() ?: s.toDoubleOrNull()?.takeIf { it.isFinite() }?.toLong()
                }
                else -> null
            }
            if (value != null) return value.coerceAtLeast(0L)
        }
        return null
    }

    private fun parseTrafficBytes(numberText: String, unit: String): Long? {
        val number = numberText.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
        val exponent = when (unit.lowercase(Locale.ROOT)) {
            "b" -> 0
            "kb", "kib" -> 1
            "mb", "mib" -> 2
            "gb", "gib" -> 3
            "tb", "tib" -> 4
            else -> return null
        }
        val bytes = number * 1024.0.pow(exponent)
        return if (bytes.isFinite() && bytes <= Long.MAX_VALUE.toDouble()) bytes.toLong().coerceAtLeast(0L) else null
    }

    private fun parseUserInfoFields(header: String?): Map<String, Long>? {
        if (header.isNullOrBlank()) return null
        val result = HashMap<String, Long>()
        for (part in header.split(';')) {
            val separator = part.indexOf('=')
            if (separator <= 0) continue
            val key = part.substring(0, separator).trim().lowercase(Locale.ROOT)
            val raw = part.substring(separator + 1).trim()
            val number = raw.toLongOrNull() ?: raw.toDoubleOrNull()?.takeIf { it.isFinite() }?.toLong()
            if (number != null) result[key] = number.coerceAtLeast(0)
        }
        return result.takeIf { it.isNotEmpty() }
    }

    private fun normalizeExpire(value: Long): Long =
        if (value >= MILLIS_THRESHOLD) value / 1000 else value

    private fun decodeTitle(raw: String?, decodeBase64: (String) -> String): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        val decoded = when {
            value.startsWith(BASE64_PREFIX, ignoreCase = true) ->
                decodeBase64(value.substring(BASE64_PREFIX.length).trim())

            value.contains('%') ->
                runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

            else -> value
        }
        return decoded.trim().take(MAX_TITLE_LENGTH).ifEmpty { null }
    }
}

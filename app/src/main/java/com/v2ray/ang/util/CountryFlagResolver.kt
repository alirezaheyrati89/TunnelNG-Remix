package com.v2ray.ang.util

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Normalizes ISO 3166-1 alpha-2 country codes, country names, and flag emojis,
 * and converts valid country codes into Unicode regional indicator flag emojis.
 */
object CountryFlagResolver {

    private const val REGIONAL_INDICATOR_A = 0x1F1E6
    private const val REGIONAL_INDICATOR_Z = 0x1F1FF

    private val PAREN_CODE_REGEX = Regex("\\(([A-Za-z]{2})\\)")
    private val BRACKET_CODE_REGEX = Regex("[\\[\\(【]([A-Za-z]{2})[\\]\\)】]")
    private val DELIMITED_TOKEN_REGEX = Regex("(?:^|[\\s|/_\\-·])([A-Z]{2})(?=$|[\\s|/_\\-·0-9])")

    private val normalizedCodeCache = ConcurrentHashMap<String, String>(64)
    private val flagEmojiCache = ConcurrentHashMap<String, String>(64)

    private val isoCountries: Set<String> by lazy {
        Locale.getISOCountries().mapTo(HashSet()) { it.uppercase(Locale.US) }
    }

    private val countryNameToCode: Map<String, String> by lazy {
        buildMap {
            Locale.getISOCountries().forEach { iso ->
                val code = iso.uppercase(Locale.US)
                val name = Locale("", code).getDisplayCountry(Locale.ENGLISH).trim().lowercase(Locale.US)
                if (name.isNotEmpty()) {
                    put(name, code)
                }
            }
            // Common abbreviations, short names, and localized spellings seen in GeoIP APIs and node remarks.
            put("uk", "GB")
            put("u.k.", "GB")
            put("great britain", "GB")
            put("england", "GB")
            put("britain", "GB")
            put("us", "US")
            put("usa", "US")
            put("u.s.", "US")
            put("u.s.a.", "US")
            put("united states of america", "US")
            put("america", "US")
            put("uae", "AE")
            put("russia", "RU")
            put("russian federation", "RU")
            put("south korea", "KR")
            put("korea, republic of", "KR")
            put("republic of korea", "KR")
            put("korea", "KR")
            put("north korea", "KP")
            put("iran", "IR")
            put("iran, islamic republic of", "IR")
            put("turkey", "TR")
            put("türkiye", "TR")
            put("turkiye", "TR")
            put("taiwan", "TW")
            put("taiwan, province of china", "TW")
            put("hong kong", "HK")
            put("hongkong", "HK")
            put("macau", "MO")
            put("macao", "MO")
            put("vietnam", "VN")
            put("viet nam", "VN")
            put("czechia", "CZ")
            put("czech republic", "CZ")
            put("holland", "NL")
            put("the netherlands", "NL")
            put("netherlands", "NL")
            put("deutschland", "DE")
            put("germany", "DE")
            put("frankreich", "FR")
            put("france", "FR")
            put("schweiz", "CH")
            put("switzerland", "CH")
            put("españa", "ES")
            put("spain", "ES")
            put("italia", "IT")
            put("italy", "IT")
            put("japan", "JP")
            put("singapore", "SG")
            put("canada", "CA")
            put("australia", "AU")
            put("india", "IN")
            put("brazil", "BR")
            put("finland", "FI")
            put("sweden", "SE")
            put("norway", "NO")
            put("poland", "PL")
            put("austria", "AT")
            put("ireland", "IE")
            put("romania", "RO")
            put("ukraine", "UA")
            put("moldova", "MD")
            put("bulgaria", "BG")
            put("hungary", "HU")
            put("portugal", "PT")
            put("belgium", "BE")
            put("denmark", "DK")
            put("greece", "GR")
            put("israel", "IL")
            put("saudi arabia", "SA")
            put("indonesia", "ID")
            put("malaysia", "MY")
            put("thailand", "TH")
            put("philippines", "PH")
            put("new zealand", "NZ")
            put("mexico", "MX")
            put("argentina", "AR")
            put("chile", "CL")
            put("colombia", "CO")
            put("south africa", "ZA")
            put("egypt", "EG")
            put("kazakhstan", "KZ")
            put("georgia", "GE")
            put("armenia", "AM")
            put("azerbaijan", "AZ")
            put("latvia", "LV")
            put("lithuania", "LT")
            put("estonia", "EE")
            put("luxembourg", "LU")
            put("iceland", "IS")
            put("cyprus", "CY")
        }
    }

    // Ambiguous 2-letter English words / tech acronyms that should never be misread as ISO country tokens in remarks.
    private val ambiguousRemarkTokens = setOf(
        "AM", "AS", "AT", "BY", "DO", "GO", "ID", "IN", "IS", "IT", "ME",
        "MY", "NO", "OF", "OK", "ON", "OR", "PM", "SO", "TO", "TV", "UP",
        "AI", "IP", "CN", "V4", "V6", "WS", "H2", "H3",
    )

    // Pre-sorted longest-first multi-word / distinct country names for remark matching.
    private val remarkCountryNames: List<Pair<String, String>> by lazy {
        countryNameToCode.entries
            .filter { (name, _) -> name.length >= 4 }
            .sortedByDescending { it.key.length }
            .map { it.key to it.value }
    }

    /**
     * Normalizes an ISO alpha-2 code, full country name, or regional-indicator flag emoji
     * into a canonical uppercase ISO 3166-1 alpha-2 code, or null if unknown/synthetic.
     */
    fun normalizeCountryCode(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        normalizedCodeCache[trimmed]?.let { cached ->
            return cached.ifEmpty { null }
        }

        val resolved = resolveCountryCodeUncached(trimmed)
        if (normalizedCodeCache.size < 512) {
            normalizedCodeCache.putIfAbsent(trimmed, resolved.orEmpty())
        }
        return resolved
    }

    private fun resolveCountryCodeUncached(trimmed: String): String? {
        // Fast path for the most common case ("US", "DE", "gb").
        if (trimmed.length == 2) {
            val c0 = trimmed[0]
            val c1 = trimmed[1]
            if ((c0 in 'A'..'Z' || c0 in 'a'..'z') && (c1 in 'A'..'Z' || c1 in 'a'..'z')) {
                val u0 = if (c0 in 'a'..'z') c0 - 32 else c0
                val u1 = if (c1 in 'a'..'z') c1 - 32 else c1
                val code = if (u0 == 'U' && u1 == 'K') "GB" else "$u0$u1"
                return code.takeIf { it in isoCountries }
            }
        }

        extractFlagCode(trimmed)?.let { return it }

        val normalizedName = trimmed.lowercase(Locale.US)
        countryNameToCode[normalizedName]?.let { return it }

        // Handle "City, Country" or parenthesized annotations like "Germany (DE)"
        val parenCode = PAREN_CODE_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
        if (parenCode != null) {
            normalizeCountryCode(parenCode)?.let { return it }
        }
        return null
    }

    /**
     * Converts a 2-letter country code (or country name / existing flag) into its flag emoji.
     */
    fun toFlagEmoji(countryCodeOrName: String?): String? {
        val code = normalizeCountryCode(countryCodeOrName) ?: return null
        return flagEmojiCache.getOrPut(code) {
            val first = REGIONAL_INDICATOR_A + (code[0].code - 'A'.code)
            val second = REGIONAL_INDICATOR_A + (code[1].code - 'A'.code)
            String(Character.toChars(first)) + String(Character.toChars(second))
        }
    }

    /**
     * Extracts a country code from profile metadata (explicit Aether exit country, flag emoji,
     * or unambiguous country cue in server remarks) when live GeoIP cannot determine it.
     */
    fun extractFallbackCountryCode(profile: ProfileItem): String? {
        if (profile.configType == EConfigType.AETHER) {
            extractAetherExitCountryCode(profile.aetherExitLoc)?.let { return it }
        }
        return extractCountryCodeFromRemarks(profile.remarks)
    }

    fun extractAetherExitCountryCode(aetherExitLoc: String?): String? {
        val raw = aetherExitLoc?.trim().orEmpty()
        if (raw.isEmpty() || raw.startsWith("!") || raw.contains(',')) return null
        return normalizeCountryCode(raw)
    }

    fun extractCountryCodeFromRemarks(remarks: String?): String? {
        val text = remarks?.trim().orEmpty()
        if (text.isEmpty()) return null

        // 1. Flag emoji anywhere in the remarks string (most reliable indicator).
        extractFlagCode(text)?.let { return it }

        // 2. Bracketed ISO codes such as [DE], (US), 【JP】.
        val bracketMatch = BRACKET_CODE_REGEX.find(text)
        if (bracketMatch != null) {
            val candidate = bracketMatch.groupValues[1].uppercase(Locale.US)
            if (candidate != "V4" && candidate != "V6") {
                normalizeCountryCode(candidate)?.let { return it }
            }
        }

        // 3. Explicit country names in remarks (longest match first on word boundaries).
        val lower = text.lowercase(Locale.US)
        for ((name, code) in remarkCountryNames) {
            val idx = lower.indexOf(name)
            if (idx >= 0) {
                val beforeOk = idx == 0 || !lower[idx - 1].isLetter()
                val afterIdx = idx + name.length
                val afterOk = afterIdx == lower.length || !lower[afterIdx].isLetter()
                if (beforeOk && afterOk) {
                    return code
                }
            }
        }

        // 4. Delimited uppercase 2-letter token (e.g., "DE-01", "FR | Paris", "SG_VIP"), excluding ambiguous words.
        for (match in DELIMITED_TOKEN_REGEX.findAll(text)) {
            val token = match.groupValues[1]
            if (token in ambiguousRemarkTokens) continue
            normalizeCountryCode(token)?.let { return it }
        }

        return null
    }

    private fun extractFlagCode(text: String): String? {
        var i = 0
        while (i < text.length) {
            val first = text.codePointAt(i)
            val firstCount = Character.charCount(first)
            if (first in REGIONAL_INDICATOR_A..REGIONAL_INDICATOR_Z && i + firstCount < text.length) {
                val second = text.codePointAt(i + firstCount)
                if (second in REGIONAL_INDICATOR_A..REGIONAL_INDICATOR_Z) {
                    val c1 = ('A'.code + (first - REGIONAL_INDICATOR_A)).toChar()
                    val c2 = ('A'.code + (second - REGIONAL_INDICATOR_A)).toChar()
                    val code = "$c1$c2"
                    val mapped = if (code == "UK") "GB" else code
                    if (mapped in isoCountries) {
                        return mapped
                    }
                }
            }
            i += firstCount
        }
        return null
    }
}

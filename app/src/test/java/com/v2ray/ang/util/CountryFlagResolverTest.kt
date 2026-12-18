package com.v2ray.ang.util

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CountryFlagResolverTest {

    @Test
    fun normalizeCountryCodeHandlesIsoAliasesNamesAndFlags() {
        assertEquals("DE", CountryFlagResolver.normalizeCountryCode("de"))
        assertEquals("GB", CountryFlagResolver.normalizeCountryCode("UK"))
        assertEquals("US", CountryFlagResolver.normalizeCountryCode("United States"))
        assertEquals("IR", CountryFlagResolver.normalizeCountryCode("Iran"))
        assertEquals("DE", CountryFlagResolver.normalizeCountryCode("Germany"))
        assertEquals("TR", CountryFlagResolver.normalizeCountryCode("Türkiye"))
        assertEquals("FR", CountryFlagResolver.normalizeCountryCode("🇫🇷"))
        assertEquals("JP", CountryFlagResolver.normalizeCountryCode("Tokyo (JP)"))
        assertNull(CountryFlagResolver.normalizeCountryCode("XX"))
        assertNull(CountryFlagResolver.normalizeCountryCode(""))
        assertNull(CountryFlagResolver.normalizeCountryCode(null))
    }

    @Test
    fun toFlagEmojiConvertsValidCodesAndRejectsInvalidOnes() {
        assertEquals("🇩🇪", CountryFlagResolver.toFlagEmoji("DE"))
        assertEquals("🇬🇧", CountryFlagResolver.toFlagEmoji("uk"))
        assertEquals("🇺🇸", CountryFlagResolver.toFlagEmoji("United States"))
        assertNull(CountryFlagResolver.toFlagEmoji("ZZ"))
        assertNull(CountryFlagResolver.toFlagEmoji(null))
    }

    @Test
    fun extractAetherExitCountryCodeParsesSinglePositiveExitCountry() {
        assertEquals("DE", CountryFlagResolver.extractAetherExitCountryCode("de"))
        assertNull(CountryFlagResolver.extractAetherExitCountryCode("!IR"))
        assertNull(CountryFlagResolver.extractAetherExitCountryCode("DE,FR"))
        assertNull(CountryFlagResolver.extractAetherExitCountryCode(""))
    }

    @Test
    fun extractCountryCodeFromRemarksParsesExplicitCuesAndSkipsAmbiguousTokens() {
        assertEquals("US", CountryFlagResolver.extractCountryCodeFromRemarks("🇺🇸 US-01 Premium"))
        assertEquals("DE", CountryFlagResolver.extractCountryCodeFromRemarks("[DE] Frankfurt"))
        assertEquals("DE", CountryFlagResolver.extractCountryCodeFromRemarks("Germany Node 1"))
        assertEquals("SG", CountryFlagResolver.extractCountryCodeFromRemarks("SG_VIP-02"))
        // Ambiguous English words / protocol tokens must not trigger false country flags.
        assertNull(CountryFlagResolver.extractCountryCodeFromRemarks("Node IN Cloud OR ID 01"))
        assertNull(CountryFlagResolver.extractCountryCodeFromRemarks("Relay IP-V4 WS"))
    }

    @Test
    fun extractFallbackCountryCodePrefersAetherExitLocOverRemarks() {
        val aetherProfile = ProfileItem.create(EConfigType.AETHER).apply {
            aetherExitLoc = "NL"
            remarks = "🇩🇪 Fallback Remark"
        }
        assertEquals("NL", CountryFlagResolver.extractFallbackCountryCode(aetherProfile))

        val vlessProfile = ProfileItem.create(EConfigType.VLESS).apply {
            remarks = "🇯🇵 Tokyo Relay"
        }
        assertEquals("JP", CountryFlagResolver.extractFallbackCountryCode(vlessProfile))
    }
}

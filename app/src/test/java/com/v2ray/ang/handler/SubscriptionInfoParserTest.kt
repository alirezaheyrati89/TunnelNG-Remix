package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Base64

class SubscriptionInfoParserTest {
    private val decode: (String) -> String = { String(Base64.getDecoder().decode(it), Charsets.UTF_8) }

    private fun parse(
        userInfo: String? = null,
        title: String? = null,
        support: String? = null,
        web: String? = null,
    ) = SubscriptionInfoParser.parse(userInfo, title, support, web, decode)

    @Test
    fun noHeadersGivesNull() {
        assertNull(parse())
        assertNull(parse(userInfo = "  ", title = "", support = "ftp://x", web = "javascript:alert(1)"))
    }

    @Test
    fun parsesStandardUserInfo() {
        val info = parse(userInfo = "upload=100; download=200; total=1000; expire=1893456000")!!
        assertEquals(100, info.upload)
        assertEquals(200, info.download)
        assertEquals(300, info.used)
        assertEquals(1000, info.total)
        assertEquals(1893456000, info.expire)
    }

    @Test
    fun toleratesCaseSpacesFloatsAndUnknownKeys() {
        val info = parse(userInfo = "Upload=1.5e3;DOWNLOAD = 10 ;foo=bar;total=-5;expire=")!!
        assertEquals(1500, info.upload)
        assertEquals(10, info.download)
        assertEquals(0, info.total)
        assertEquals(0, info.expire)
    }

    @Test
    fun expireInMillisecondsIsNormalizedToSeconds() {
        assertEquals(1893456000, parse(userInfo = "expire=1893456000000")!!.expire)
    }

    @Test
    fun garbageUserInfoWithoutOtherHeadersGivesNull() {
        assertNull(parse(userInfo = "hello world"))
    }

    @Test
    fun decodesBase64PlainAndPercentEncodedTitles() {
        val b64 = Base64.getEncoder().encodeToString("اشتراک من".toByteArray())
        assertEquals("اشتراک من", parse(title = "base64:$b64")!!.title)
        assertEquals("My Plan", parse(title = "My Plan")!!.title)
        assertEquals("My Plan", parse(title = "My%20Plan")!!.title)
    }

    @Test
    fun onlyHttpHttpsAndTgLinksAreAccepted() {
        assertEquals("https://t.me/support", parse(support = " https://t.me/support ")!!.supportUrl)
        assertEquals("tg://resolve?domain=x", parse(support = "tg://resolve?domain=x")!!.supportUrl)
        assertNull(SubscriptionInfoParser.sanitizeLink("javascript:alert(1)"))
        assertNull(SubscriptionInfoParser.sanitizeLink("intent://x#Intent;end"))
        assertNull(SubscriptionInfoParser.sanitizeLink("file:///etc/passwd"))
        assertNull(SubscriptionInfoParser.sanitizeLink("https://"))
        assertNull(SubscriptionInfoParser.sanitizeLink(null))
    }

    @Test
    fun detectsTelegramLinks() {
        assertTrue(SubscriptionInfoParser.isTelegramLink("https://t.me/abc"))
        assertTrue(SubscriptionInfoParser.isTelegramLink("tg://resolve?domain=abc"))
        assertFalse(SubscriptionInfoParser.isTelegramLink("https://example.com/t.me"))
        assertFalse(SubscriptionInfoParser.isTelegramLink(null))
    }

    @Test
    fun webPageFallsBackToSubscriptionUrl() {
        val base = SubscriptionUsageInfo(total = 1)
        assertEquals("https://p.example/sub/abc", SubscriptionInfoParser.withWebPageFallback(base, "https://p.example/sub/abc").webPageUrl)
        val own = base.copy(webPageUrl = "https://p.example/info")
        assertEquals("https://p.example/info", SubscriptionInfoParser.withWebPageFallback(own, "https://p.example/sub/abc").webPageUrl)
        assertNull(SubscriptionInfoParser.withWebPageFallback(base, "not a url").webPageUrl)
    }

    @Test
    fun parsesJsonSubscriptionMetadataAndLinks() {
        val json = """
            {
              "subscription": {
                "profile_title": "VIP Plan",
                "upload": 1024,
                "download": 2048,
                "total": 10240,
                "days_left": 12,
                "support_url": "https://t.me/vip_support",
                "panel_url": "https://panel.vip.example/me"
              }
            }
        """.trimIndent()

        val now = 1_700_000_000_000L
        val info = SubscriptionInfoParser.parseFromJson(json, nowMillis = now, decodeBase64 = decode)!!
        assertEquals("VIP Plan", info.title)
        assertEquals(3072L, info.used)
        assertEquals(10240L, info.total)
        assertEquals((now / 1000L) + 12L * 86_400L, info.expire)
        assertEquals("https://t.me/vip_support", info.supportUrl)
        assertEquals("https://panel.vip.example/me", info.webPageUrl)
    }

    @Test
    fun parsesConfigRemarksWithTrafficDaysAndLinks() {
        val now = 1_700_000_000_000L
        val remarks = listOf(
            "📊 12.5 GB / 50 GB | ⏳ 14 days left",
            "💬 https://t.me/channel_test | 🌐 https://user.panel.example/sub",
        )
        val info = SubscriptionInfoParser.parseFromConfigRemarks(remarks, nowMillis = now)!!
        assertEquals((12.5 * 1024 * 1024 * 1024).toLong(), info.used)
        assertEquals(50L * 1024L * 1024L * 1024L, info.total)
        assertEquals((now / 1000L) + 14L * 86_400L, info.expire)
        assertEquals("https://t.me/channel_test", info.supportUrl)
        assertEquals("https://user.panel.example/sub", info.webPageUrl)
    }

    @Test
    fun parsesExplicitRemainingTrafficAndToleratesGarbageRemarks() {
        val now = 1_700_000_000_000L
        val remarks = listOf("Used: 2 GB | Remaining: 8 GB | 3d left")
        val info = SubscriptionInfoParser.parseFromConfigRemarks(remarks, nowMillis = now)!!
        assertEquals(2L * 1024L * 1024L * 1024L, info.used)
        assertEquals(10L * 1024L * 1024L * 1024L, info.total)
        assertEquals((now / 1000L) + 3L * 86_400L, info.expire)
        assertNull(info.supportUrl)
        assertNull(info.webPageUrl)

        assertNull(SubscriptionInfoParser.parseFromConfigRemarks(listOf("DE-Frankfurt-01", "US-NewYork-02")))
        assertNull(SubscriptionInfoParser.parseFromJson("not-json-at-all", decodeBase64 = { "" }))
    }

    @Test
    fun mergeUsageInfoPreservesPrimaryAndFillsMissingLinks() {
        val primary = SubscriptionUsageInfo(
            upload = 100L,
            download = 200L,
            total = 1000L,
            title = "Primary",
        )
        val fallback = SubscriptionUsageInfo(
            download = 500L,
            total = 2000L,
            expire = 1_800_000_000L,
            title = "Fallback",
            supportUrl = "https://t.me/fallback",
            webPageUrl = "https://panel.fallback.example",
        )
        val merged = SubscriptionInfoParser.mergeUsageInfo(primary, fallback)!!
        assertEquals(300L, merged.used)
        assertEquals(1000L, merged.total)
        assertEquals(1_800_000_000L, merged.expire)
        assertEquals("Primary", merged.title)
        assertEquals("https://t.me/fallback", merged.supportUrl)
        assertEquals("https://panel.fallback.example", merged.webPageUrl)
    }

    @Test
    fun jsonConfigRemarksAndProxyConfigNamesDoNotBecomeSubscriptionTitle() {
        val singleCustomConfig = """
            {
              "remarks": "🇩🇪 Germany-01",
              "inbounds": [{"port": 10808, "protocol": "socks"}],
              "outbounds": [{"protocol": "vless", "tag": "proxy"}]
            }
        """.trimIndent()
        assertNull(SubscriptionInfoParser.parseFromJson(singleCustomConfig, decodeBase64 = decode)?.title)

        val configArrayWithUsage = """
            [
              {
                "remarks": "📊 5 GB / 50 GB | ⏳ 10 days left",
                "outbounds": [{"protocol": "vless", "tag": "proxy"}]
              },
              {
                "name": "🇺🇸 US-02",
                "server": "us2.example.com",
                "port": 443
              }
            ]
        """.trimIndent()
        val parsed = SubscriptionInfoParser.parseFromJson(configArrayWithUsage, decodeBase64 = decode)!!
        assertNull(parsed.title)
        assertEquals(5L * 1024L * 1024L * 1024L, parsed.used)
        assertEquals(50L * 1024L * 1024L * 1024L, parsed.total)

        val wrappedSubscriptionName = """
            {
              "subscription": {
                "name": "Gold Plan",
                "total": 10737418240
              },
              "remarks": "Node-01"
            }
        """.trimIndent()
        val wrapped = SubscriptionInfoParser.parseFromJson(wrappedSubscriptionName, decodeBase64 = decode)!!
        assertEquals("Gold Plan", wrapped.title)
    }
}

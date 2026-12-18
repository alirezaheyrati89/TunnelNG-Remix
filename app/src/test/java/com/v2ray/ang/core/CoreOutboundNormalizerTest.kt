package com.v2ray.ang.core

import com.v2ray.ang.util.JsonUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CoreOutboundNormalizerTest {

    @Test
    fun flattensLegacyVlessVnextAndPreservesFieldsAndIntegerPort() {
        val raw = """
            {
              "outbounds": [
                {
                  "tag": "proxy",
                  "protocol": "vless",
                  "settings": {
                    "vnext": [
                      {
                        "address": "vless.example.com",
                        "port": 443,
                        "users": [
                          {
                            "id": "27848739-7e62-4138-9fd3-098a63964b6b",
                            "flow": "xtls-rprx-vision",
                            "level": 0,
                            "email": "user@example.com"
                          }
                        ]
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val root = JsonUtil.parseString(raw)!!
        CoreOutboundNormalizer.normalizeConfigOutbounds(root)

        val settings = root.getAsJsonArray("outbounds")[0].asJsonObject.getAsJsonObject("settings")
        assertFalse(settings.has("vnext"))
        assertEquals("vless.example.com", settings.get("address").asString)
        assertEquals(443, settings.get("port").asInt)
        assertEquals("27848739-7e62-4138-9fd3-098a63964b6b", settings.get("id").asString)
        assertEquals("xtls-rprx-vision", settings.get("flow").asString)
        assertEquals("none", settings.get("encryption").asString)
        assertEquals(0, settings.get("level").asInt)
        assertEquals("user@example.com", settings.get("email").asString)

        val pretty = JsonUtil.toJsonPretty(root)!!
        assertTrue(pretty.contains("\"port\": 443"), pretty)
    }

    @Test
    fun defaultsBlankVlessEncryptionWhenAlreadyFlat() {
        val raw = """
            {
              "tag": "proxy",
              "protocol": "vless",
              "settings": {
                "address": "flat.example.com",
                "port": 443,
                "id": "uuid",
                "encryption": " "
              }
            }
        """.trimIndent()

        val outbound = JsonUtil.parseString(raw)!!
        CoreOutboundNormalizer.normalizeOutbound(outbound)

        assertEquals("none", outbound.getAsJsonObject("settings").get("encryption").asString)
    }

    @Test
    fun flattensLegacyVmessVnextDropsAlterIdAndDefaultsSecurity() {
        val raw = """
            {
              "tag": "proxy",
              "protocol": "vmess",
              "settings": {
                "vnext": [
                  {
                    "address": "vmess.example.com",
                    "port": 8443,
                    "users": [
                      {
                        "id": "27848739-7e62-4138-9fd3-098a63964b6b",
                        "alterId": 0,
                        "security": "",
                        "level": 1
                      }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val outbound = JsonUtil.parseString(raw)!!
        CoreOutboundNormalizer.normalizeOutbound(outbound)

        val settings = outbound.getAsJsonObject("settings")
        assertFalse(settings.has("vnext"))
        assertFalse(settings.has("alterId"))
        assertEquals("vmess.example.com", settings.get("address").asString)
        assertEquals(8443, settings.get("port").asInt)
        assertEquals("27848739-7e62-4138-9fd3-098a63964b6b", settings.get("id").asString)
        assertEquals("auto", settings.get("security").asString)
        assertEquals(1, settings.get("level").asInt)
    }

    @Test
    fun flattensLegacyServersForTrojanShadowsocksSocksAndHttp() {
        val raw = """
            {
              "outbounds": [
                {
                  "tag": "trojan-out",
                  "protocol": "trojan",
                  "settings": {
                    "servers": [{"address": "t.example.com", "port": 443, "password": "secret", "email": "t@e.com"}]
                  }
                },
                {
                  "tag": "ss-out",
                  "protocol": "shadowsocks",
                  "settings": {
                    "servers": [{"address": "ss.example.com", "port": 8388, "method": "2022-blake3-aes-128-gcm", "password": "key", "uot": true}]
                  }
                },
                {
                  "tag": "socks-out",
                  "protocol": "socks",
                  "settings": {
                    "servers": [{"address": "s.example.com", "port": 1080, "users": [{"user": "u", "pass": "p", "level": 2}]}]
                  }
                },
                {
                  "tag": "http-out",
                  "protocol": "http",
                  "settings": {
                    "servers": [{"address": "h.example.com", "port": 8080, "users": [{"user": "hu", "pass": "hp"}], "headers": {"X-Test": "1"}}]
                  }
                }
              ]
            }
        """.trimIndent()

        val root = JsonUtil.parseString(raw)!!
        CoreOutboundNormalizer.normalizeConfigOutbounds(root)
        val outbounds = root.getAsJsonArray("outbounds")

        val trojan = outbounds[0].asJsonObject.getAsJsonObject("settings")
        assertFalse(trojan.has("servers"))
        assertEquals("t.example.com", trojan.get("address").asString)
        assertEquals(443, trojan.get("port").asInt)
        assertEquals("secret", trojan.get("password").asString)

        val ss = outbounds[1].asJsonObject.getAsJsonObject("settings")
        assertFalse(ss.has("servers"))
        assertEquals("2022-blake3-aes-128-gcm", ss.get("method").asString)
        assertTrue(ss.get("uot").asBoolean)

        val socks = outbounds[2].asJsonObject.getAsJsonObject("settings")
        assertFalse(socks.has("servers"))
        assertEquals("s.example.com", socks.get("address").asString)
        assertEquals(1080, socks.get("port").asInt)
        assertEquals("u", socks.get("user").asString)
        assertEquals("p", socks.get("pass").asString)
        assertEquals(2, socks.get("level").asInt)

        val http = outbounds[3].asJsonObject.getAsJsonObject("settings")
        assertFalse(http.has("servers"))
        assertEquals("h.example.com", http.get("address").asString)
        assertEquals(8080, http.get("port").asInt)
        assertEquals("hu", http.get("user").asString)
        assertEquals("hp", http.get("pass").asString)
        assertEquals("1", http.getAsJsonObject("headers").get("X-Test").asString)
    }

    @Test
    fun migratesLegacyProxySettingsTagToSockoptDialerProxy() {
        val raw = """
            {
              "tag": "proxy",
              "protocol": "vless",
              "proxySettings": {"tag": "warp-out"},
              "settings": {"address": "1.2.3.4", "port": 443, "id": "uuid"}
            }
        """.trimIndent()

        val outbound = JsonUtil.parseString(raw)!!
        CoreOutboundNormalizer.normalizeOutbound(outbound)

        assertFalse(outbound.has("proxySettings"))
        val dialerProxy = outbound.getAsJsonObject("streamSettings")
            .getAsJsonObject("sockopt")
            .get("dialerProxy").asString
        assertEquals("warp-out", dialerProxy)
    }
}

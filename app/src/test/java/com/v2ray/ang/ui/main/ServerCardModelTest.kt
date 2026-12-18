package com.v2ray.ang.ui.main

import androidx.compose.ui.graphics.Color
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.ui.mobile.main.component.PingTier
import com.v2ray.ang.ui.mobile.main.component.pingPillStyleFor
import com.v2ray.ang.ui.mobile.main.component.protocolStripLabel
import com.v2ray.ang.ui.mobile.main.component.resolvePingTier
import com.v2ray.ang.ui.mobile.main.component.resolvedFlagEmoji
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ServerCardModelTest {

    @Test
    fun pingTiersAndPillColorsMatchSpecification() {
        assertEquals(PingTier.UNTESTED, resolvePingTier(0L))
        assertNull(pingPillStyleFor(0L))

        assertEquals(PingTier.FAILED, resolvePingTier(-1L))
        val failedStyle = requireNotNull(pingPillStyleFor(-1L))
        assertEquals(Color(0xFFD32F2F), failedStyle.background)
        assertEquals(Color.White, failedStyle.content)

        assertEquals(PingTier.GOOD, resolvePingTier(1L))
        assertEquals(PingTier.GOOD, resolvePingTier(200L))
        val goodStyle = requireNotNull(pingPillStyleFor(120L))
        assertEquals(Color(0xFF2E7D32), goodStyle.background)
        assertEquals(Color.White, goodStyle.content)

        assertEquals(PingTier.HIGH, resolvePingTier(201L))
        assertEquals(PingTier.HIGH, resolvePingTier(1500L))
        val highStyle = requireNotNull(pingPillStyleFor(201L))
        assertEquals(Color(0xFFEF6C00), highStyle.background)
        assertEquals(Color.White, highStyle.content)
    }

    @Test
    fun countryFlagIsShownOnlyWhenPingResolvesPositively() {
        assertNull(resolvedFlagEmoji(0L, "DE"))
        assertNull(resolvedFlagEmoji(-1L, "DE"))
        assertNull(resolvedFlagEmoji(100L, null))
        assertEquals("🇩🇪", resolvedFlagEmoji(1L, "DE"))
        assertEquals("🇺🇸", resolvedFlagEmoji(350L, "us"))
    }

    @Test
    fun protocolStripLabelIsAllCapsProtocolName() {
        assertEquals("VLESS", protocolStripLabel(EConfigType.VLESS))
        assertEquals("VMESS", protocolStripLabel(EConfigType.VMESS))
        assertEquals("WIREGUARD", protocolStripLabel(EConfigType.WIREGUARD))
        assertEquals("SHADOWSOCKS", protocolStripLabel(EConfigType.SHADOWSOCKS))
        assertEquals("TROJAN", protocolStripLabel(EConfigType.TROJAN))
        assertEquals("CUSTOM", protocolStripLabel(EConfigType.CUSTOM_OUTBOUND))
    }
}

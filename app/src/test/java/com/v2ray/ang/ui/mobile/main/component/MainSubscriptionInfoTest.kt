package com.v2ray.ang.ui.mobile.main.component

import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.TimeUnit

class MainSubscriptionInfoTest {
    @Test
    fun buildsTrafficAndDaysRemainingModel() {
        val nowMillis = 1_700_000_000_000L
        val expireSeconds = (nowMillis / 1000L) + TimeUnit.DAYS.toSeconds(5) + 3600L
        val info = SubscriptionUsageInfo(
            upload = 200L,
            download = 300L,
            total = 1000L,
            expire = expireSeconds,
            title = "  My Sub  ",
            supportUrl = "https://t.me/my_channel",
            webPageUrl = "https://panel.example.com/user",
        )

        val model = buildSubscriptionInfoUiModel(info, nowMillis)

        assertEquals("My Sub", model.title)
        assertEquals(500L, model.usedBytes)
        assertEquals(1000L, model.totalBytes)
        assertTrue(model.hasTrafficInfo)
        assertEquals(500L, model.remainingBytes)
        assertEquals(0.5f, model.trafficFraction!!, 0.0001f)
        assertFalse(model.trafficLow)
        assertFalse(model.expired)
        assertEquals(5L, model.remainingDays)
        assertEquals("https://t.me/my_channel", model.supportUrl)
        assertEquals("https://panel.example.com/user", model.webPageUrl)
    }

    @Test
    fun clampsFractionAndMarksTrafficWarning() {
        val info = SubscriptionUsageInfo(
            upload = 900L,
            download = 500L,
            total = 1000L,
        )
        val model = buildSubscriptionInfoUiModel(info, nowMillis = 1_700_000_000_000L)
        assertEquals(1400L, model.usedBytes)
        assertTrue(model.hasTrafficInfo)
        assertEquals(0L, model.remainingBytes)
        assertEquals(1.0f, model.trafficFraction!!, 0.0001f)
        assertTrue(model.trafficLow)
        assertNull(model.remainingDays)
        assertFalse(model.expired)
    }

    @Test
    fun marksExpiredAndHandlesUnlimitedTotal() {
        val nowMillis = 1_700_000_000_000L
        val expiredInfo = SubscriptionUsageInfo(
            upload = 50L,
            download = 100L,
            total = 0L,
            expire = (nowMillis / 1000L) - 10L,
            supportUrl = "javascript:alert(1)",
            webPageUrl = "",
        )
        val model = buildSubscriptionInfoUiModel(expiredInfo, nowMillis)
        assertEquals(150L, model.usedBytes)
        assertTrue(model.hasTrafficInfo)
        assertNull(model.remainingBytes)
        assertNull(model.trafficFraction)
        assertTrue(model.expired)
        assertNull(model.remainingDays)
        assertNull(model.supportUrl)
        assertNull(model.webPageUrl)
    }

    @Test
    fun guardsAgainstNegativeAndOverflowValues() {
        val info = SubscriptionUsageInfo(
            upload = Long.MAX_VALUE,
            download = 1000L,
            total = -50L,
            expire = Long.MAX_VALUE,
        )
        val model = buildSubscriptionInfoUiModel(info, nowMillis = 1_700_000_000_000L)
        assertEquals(Long.MAX_VALUE, model.usedBytes)
        assertEquals(0L, model.totalBytes)
        assertTrue(model.hasTrafficInfo)
        assertNull(model.remainingBytes)
        assertNull(model.trafficFraction)
        assertEquals(Long.MAX_VALUE, model.expireMillis)
        assertFalse(model.expired)
    }

    @Test
    fun marksMissingTrafficInfoForFallbackSubscriptionCard() {
        val model = buildSubscriptionInfoUiModel(
            SubscriptionUsageInfo(webPageUrl = "https://panel.example.com"),
            nowMillis = 1_700_000_000_000L,
        )
        assertFalse(model.hasTrafficInfo)
        assertNull(model.remainingBytes)
        assertNull(model.trafficFraction)
        assertNull(model.remainingDays)
        assertFalse(model.expired)
        assertNull(model.supportUrl)
        assertEquals("https://panel.example.com", model.webPageUrl)
    }

    @Test
    fun computesDraggedTabTargetAndShiftWithAllTabPinned() {
        val groups = listOf(
            GroupMapItem(id = "", remarks = "All"),
            GroupMapItem(id = "sub1", remarks = "Sub 1"),
            GroupMapItem(id = "sub2", remarks = "Sub 2"),
            GroupMapItem(id = "sub3", remarks = "Sub 3"),
        )
        val bounds = mapOf(
            "" to (0 to 60),
            "sub1" to (64 to 90),
            "sub2" to (158 to 90),
            "sub3" to (252 to 90),
        )

        // Dragging sub3 past sub1 (even far left into "All") clamps to index 1 ("sub1"), never index 0 ("All").
        val targetPastAll = computeDraggedTabTargetIndex(
            groups = groups,
            tabBounds = bounds,
            draggedId = "sub3",
            dragStartIndex = 3,
            dragDeltaX = -250f,
            spacingPx = 4f,
        )
        assertEquals(1, targetPastAll)

        // When sub3 (index 3) moves to index 1, sub1 (index 1) shifts right by sub3 width + spacing = 94px.
        val sub1Shift = computeTabVisualShiftX(
            groups = groups,
            tabBounds = bounds,
            itemIndex = 1,
            dragStartIndex = 3,
            targetIndex = 1,
            spacingPx = 4f,
        )
        assertEquals(94f, sub1Shift, 0.01f)

        // Pinned "All" tab stays at 0 shift.
        val allShift = computeTabVisualShiftX(
            groups = groups,
            tabBounds = bounds,
            itemIndex = 0,
            dragStartIndex = 3,
            targetIndex = 1,
            spacingPx = 4f,
        )
        assertEquals(0f, allShift, 0.01f)
    }
}

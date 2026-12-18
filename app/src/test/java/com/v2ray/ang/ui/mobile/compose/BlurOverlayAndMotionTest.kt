package com.v2ray.ang.ui.mobile.compose

import TNG.R
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BlurOverlayAndMotionTest {

    @Test
    fun clampBlurRadiusPxCapsAtNinePixels() {
        assertEquals(0f, clampBlurRadiusPx(-4f), 0.0001f)
        assertEquals(0f, clampBlurRadiusPx(0f), 0.0001f)
        assertEquals(6.5f, clampBlurRadiusPx(6.5f), 0.0001f)
        assertEquals(9f, clampBlurRadiusPx(9f), 0.0001f)
        assertEquals(9f, clampBlurRadiusPx(24f), 0.0001f)
        assertEquals(9f, MAX_BLUR_RADIUS_PX, 0.0001f)
    }

    @Test
    fun effectiveOverlayAlphaSwitchesBetweenBlurAndDisabledBlurMode() {
        assertEquals(0.5f, effectiveOverlayAlpha(blurDisabled = false), 0.0001f)
        assertEquals(0.9f, effectiveOverlayAlpha(blurDisabled = true), 0.0001f)
    }

    @Test
    fun translucentOverlayColorAppliesExpectedAlphaWithoutSideEffects() {
        val base = Color(red = 0.2f, green = 0.4f, blue = 0.6f, alpha = 1f)
        val defaultColored = translucentOverlayColor(base)
        val disabledColored = translucentOverlayColor(base, blurDisabled = true)

        assertEquals(base.copy(alpha = 0.5f), defaultColored)
        assertEquals(base.copy(alpha = 0.9f), disabledColored)
        assertEquals(0.5f, defaultColored.alpha, 0.01f)
        assertEquals(0.9f, disabledColored.alpha, 0.01f)
    }

    @Test
    fun iconMotionMappingGivesPrimaryActionIconsDistinctAnimations() {
        val mappings = listOf(
            R.drawable.ic_menu_24dp to IconMotion.Menu,
            R.drawable.ic_arrow_back_24dp to IconMotion.Back,
            R.drawable.ic_search_24dp to IconMotion.Search,
            R.drawable.ic_add_24dp to IconMotion.Add,
            R.drawable.ic_more_vert_24dp to IconMotion.More,
            R.drawable.ic_refresh_24dp to IconMotion.Refresh,
            R.drawable.ic_share_24dp to IconMotion.Share,
            R.drawable.ic_edit_24dp to IconMotion.Edit,
            R.drawable.ic_delete_24dp to IconMotion.Delete,
            R.drawable.ic_fab_check to IconMotion.SaveCheck,
            R.drawable.ic_copy to IconMotion.Copy,
            R.drawable.ic_cloud_download_24dp to IconMotion.Download,
            R.drawable.ic_backup_24dp to IconMotion.Upload,
            R.drawable.ic_telegram_24dp to IconMotion.Telegram,
            R.drawable.ic_public_24dp to IconMotion.Globe,
            R.drawable.ic_settings_24dp to IconMotion.Settings,
            R.drawable.ic_flash_on_24dp to IconMotion.Flash,
            R.drawable.ic_routing_24dp to IconMotion.Routing,
            R.drawable.ic_subscriptions_24dp to IconMotion.Subscriptions,
            R.drawable.ic_per_apps_24dp to IconMotion.AppsGrid,
            R.drawable.ic_logcat_24dp to IconMotion.Document,
            R.drawable.ic_about_24dp to IconMotion.Info,
            R.drawable.ic_lock_24dp to IconMotion.Lock,
            R.drawable.ic_stopwatch_24dp to IconMotion.Timer,
            R.drawable.ic_sub_update_24dp to IconMotion.Refresh,
            R.drawable.ic_real_delay_24dp to IconMotion.Timer,
            R.drawable.ic_ping_all_24dp to IconMotion.Flash,
            R.drawable.ic_sort_results_24dp to IconMotion.AppsGrid,
            R.drawable.ic_locate_selected_24dp to IconMotion.Search,
            R.drawable.ic_export_all_24dp to IconMotion.Upload,
            R.drawable.ic_delete_invalid_24dp to IconMotion.Delete,
            R.drawable.ic_delete_duplicate_24dp to IconMotion.Delete,
            R.drawable.ic_delete_all_24dp to IconMotion.Delete,
            R.drawable.ic_restart_service_24dp to IconMotion.Refresh,
        )

        mappings.forEach { (drawableRes, expectedMotion) ->
            assertEquals(expectedMotion, iconMotionForDrawable(drawableRes))
        }
        assertNotEquals(
            iconMotionForDrawable(R.drawable.ic_refresh_24dp),
            iconMotionForDrawable(R.drawable.ic_settings_24dp)
        )
        assertNotEquals(
            iconMotionForDrawable(R.drawable.ic_edit_24dp),
            iconMotionForDrawable(R.drawable.ic_delete_24dp)
        )
        assertEquals(IconMotion.SubtlePop, iconMotionForDrawable(0))
    }

    @Test
    fun popupMotionToleranceAvoidsRedundantReblurForSubTwoPxJitterAndUpdatesOnRealShift() {
        // Sub-2px rounding jitter avoids re-recording blur.
        assertEquals(
            true,
            withinPopupMotionTolerance(
                aX = 500, aY = 180, aW = 240, aH = 420,
                bX = 502, bY = 178, bW = 241, bH = 420,
            )
        )
        // Genuine layout resize or repositioning (> 2px) triggers a fresh blur crop without offset drift.
        assertEquals(
            false,
            withinPopupMotionTolerance(
                aX = 500, aY = 180, aW = 240, aH = 420,
                bX = 514, bY = 180, bW = 240, bH = 420,
            )
        )
    }

    @Test
    fun backdropOwnershipPreventsOffscreenPagerFromClearingActivePageBlur() {
        val state = BackdropBlurOwnershipState()
        val activePageOwner = Any()
        val offscreenPageOwner = Any()

        assertTrue(state.update(activePageOwner, effectiveEnabled = true))
        state.hasRecordedFrame = true
        state.frameToken = 42L

        // Adjacent/offscreen page calling update(enabled = false) or release must NOT clobber active page.
        assertFalse(state.update(offscreenPageOwner, effectiveEnabled = false))
        state.release(offscreenPageOwner)
        assertTrue(state.enabled)
        assertTrue(state.hasRecordedFrame)
        assertEquals(activePageOwner, state.activeOwner)

        // New page becoming active cleanly takes ownership; old owner releasing after handoff is ignored.
        assertTrue(state.update(offscreenPageOwner, effectiveEnabled = true))
        state.release(activePageOwner)
        assertTrue(state.enabled)
        assertEquals(offscreenPageOwner, state.activeOwner)

        // Current owner releasing clears state cleanly.
        state.release(offscreenPageOwner)
        assertFalse(state.enabled)
        assertFalse(state.hasRecordedFrame)
        assertEquals(null, state.activeOwner)
    }

    @Test
    fun motionInteractionSourceDispatchesSynchronouslyAndRemovesListeners() {
        val source = MotionInteractionSource()
        val received = mutableListOf<Interaction>()
        val listener: (Interaction) -> Unit = { received += it }

        source.addListener(listener)
        val press = PressInteraction.Press(Offset.Zero)
        val release = PressInteraction.Release(press)

        assertTrue(source.tryEmit(press))
        assertTrue(source.tryEmit(release))
        assertEquals(listOf<Interaction>(press, release), received)

        source.removeListener(listener)
        assertTrue(source.tryEmit(PressInteraction.Cancel(press)))
        assertEquals(2, received.size)
    }

    @Test
    fun motionInteractionSourceHandlesSelfRemovalDuringDispatch() {
        val source = MotionInteractionSource()
        val received = mutableListOf<String>()
        lateinit var firstListener: (Interaction) -> Unit
        firstListener = {
            received += "first"
            source.removeListener(firstListener)
        }
        val secondListener: (Interaction) -> Unit = {
            received += "second"
        }

        source.addListener(firstListener)
        source.addListener(secondListener)

        val press = PressInteraction.Press(Offset.Zero)
        assertTrue(source.tryEmit(press))
        assertEquals(listOf("first", "second"), received)

        assertTrue(source.tryEmit(PressInteraction.Release(press)))
        assertEquals(listOf("first", "second", "second"), received)
    }
}

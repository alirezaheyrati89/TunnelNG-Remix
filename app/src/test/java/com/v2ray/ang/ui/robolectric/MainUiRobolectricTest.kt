package com.v2ray.ang.ui.robolectric

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.v2ray.ang.dto.ClipboardSubscriptionPreview
import com.v2ray.ang.dto.LiveVpnTelemetry
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.ui.mobile.compose.BackdropBlurSource
import com.v2ray.ang.ui.mobile.compose.BackdropOverlayTarget
import com.v2ray.ang.ui.mobile.compose.LocalBlurDisabled
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.SlideUpDeleteConfirmPopup
import com.v2ray.ang.ui.mobile.compose.withinPopupMotionTolerance
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.component.AddConfigPopupDialog
import com.v2ray.ang.ui.mobile.main.component.ClipboardSubscriptionPreviewDialog
import com.v2ray.ang.ui.mobile.main.component.MainBottomBar
import com.v2ray.ang.ui.mobile.main.component.MainDestination
import com.v2ray.ang.ui.mobile.main.component.MainDrawerContent
import com.v2ray.ang.ui.mobile.main.component.MainMoreMenuAction
import com.v2ray.ang.ui.mobile.main.component.MoreMenuContent
import com.v2ray.ang.ui.mobile.main.component.ServerBubbleCard
import com.v2ray.ang.ui.mobile.main.component.ServerRowActions
import com.v2ray.ang.ui.mobile.main.component.ServerRowUiModel
import com.v2ray.ang.ui.mobile.main.component.drawerItems
import com.v2ray.ang.util.Utils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    qualifiers = "w411dp-h915dp",
    application = RobolectricTestApplication::class,
    shadows = [ShadowMmkv::class],
)
class MainUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Composable
    private fun TestThemeWrapper(
        darkTheme: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        MaterialTheme(colorScheme = darkColorScheme()) {
            CompositionLocalProvider(
                LocalDarkTheme provides darkTheme,
                LocalBlurDisabled provides true,
            ) {
                content()
            }
        }
    }

    @Test
    fun serverBubbleCardDisplaysProtocolNameAddressFlagsAndPingAndHandlesClicks() {
        val selected = mutableListOf<String>()
        val deleted = mutableListOf<Pair<String, String>>()
        val actions = ServerRowActions(
            select = { selected += it },
            edit = { _, _ -> },
            share = { _, _ -> },
            more = { _, _ -> },
            remove = { guid, remarks -> deleted += guid to remarks },
            moreDesc = "More",
            shareDesc = "Share",
            editDesc = "Edit",
            deleteDesc = "Delete",
            selectedAccDesc = "Selected",
        )

        val goodRow = ServerRowUiModel(
            guid = "g1",
            profile = ProfileItem.create(EConfigType.VLESS).apply {
                remarks = "Frankfurt Node"
                server = "de.example.com"
                serverPort = "443"
            },
            remarks = "Frankfurt Node",
            statistics = "de.example.com:443",
            typeDescription = "VLESS",
            testDelayMillis = 48L,
            subscriptionBadge = "",
            countryCode = "DE",
        )
        val failedRow = ServerRowUiModel(
            guid = "g2",
            profile = ProfileItem.create(EConfigType.WIREGUARD).apply {
                remarks = "Failed Node"
                server = "us.example.com"
                serverPort = "51820"
            },
            remarks = "Failed Node",
            statistics = "us.example.com:51820",
            typeDescription = "WIREGUARD",
            testDelayMillis = -1L,
            subscriptionBadge = "",
            countryCode = "US",
        )

        composeTestRule.setContent {
            TestThemeWrapper {
                androidx.compose.foundation.layout.Column {
                    ServerBubbleCard(
                        row = goodRow,
                        isSelected = true,
                        doubleColumnDisplay = false,
                        actions = actions,
                    )
                    ServerBubbleCard(
                        row = failedRow,
                        isSelected = false,
                        doubleColumnDisplay = false,
                        actions = actions,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("VLESS").assertIsDisplayed()
        composeTestRule.onNodeWithText("Frankfurt Node").assertIsDisplayed()
        composeTestRule.onNodeWithText("de.example.com:443").assertIsDisplayed()
        composeTestRule.onNodeWithTag("server_flag_g1", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("server_flag_g1", useUnmergedTree = true).assertContentDescriptionEquals("DE")
        composeTestRule.onNodeWithTag("server_ping_pill_g1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("48 ms").assertIsDisplayed()

        composeTestRule.onNodeWithText("WIREGUARD").assertIsDisplayed()
        composeTestRule.onNodeWithTag("server_ping_pill_g2", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("-1 ms").assertIsDisplayed()
        composeTestRule.onNodeWithTag("server_flag_g2", useUnmergedTree = true).assertDoesNotExist()

        composeTestRule.onNodeWithTag("server_card_g2").performClick()
        composeTestRule.onNodeWithTag("server_delete_button_g1").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf("g2"), selected)
        assertEquals(listOf("g1" to "Frankfurt Node"), deleted)
    }

    @Test
    fun mainBottomBarTransitionsBetweenConnectDisconnectAndFailedStates() {
        var isRunning by mutableStateOf(false)
        var connectionFailed by mutableStateOf(false)
        val dispatched = mutableListOf<MainAction>()

        composeTestRule.setContent {
            TestThemeWrapper {
                MainBottomBar(
                    displayText = "Ready",
                    isRunning = isRunning,
                    connectionFailed = connectionFailed,
                    isDarkTheme = true,
                    onAction = { dispatched += it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("connect_vpn_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Connect").assertIsDisplayed()
        composeTestRule.onNodeWithTag("connect_vpn_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf<MainAction>(MainAction.ToggleService), dispatched)

        isRunning = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Disconnect").assertIsDisplayed()

        isRunning = false
        connectionFailed = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Failed!").assertIsDisplayed()

        connectionFailed = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Connect").assertIsDisplayed()
    }

    @Test
    fun addConfigPopupShowsRawAndManualTilesAndDispatchesSelections() {
        var dismissed = false
        val dispatched = mutableListOf<MainAction>()

        composeTestRule.setContent {
            TestThemeWrapper {
                AddConfigPopupDialog(
                    onDismiss = { dismissed = true },
                    onAction = { dispatched += it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_popup_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add...").assertIsDisplayed()
        composeTestRule.onNodeWithText("Raw").assertIsDisplayed()
        composeTestRule.onNodeWithText("Manual").assertIsDisplayed()

        val expectedTags = listOf(
            "add_raw_clipboard",
            "add_raw_local",
            "add_raw_qr",
            "add_manual_policy_group",
            "add_manual_proxy_chain",
            "add_manual_vmess",
            "add_manual_vless",
            "add_manual_ss",
            "add_manual_socks",
            "add_manual_http",
            "add_manual_trojan",
            "add_manual_wireguard",
            "add_manual_hysteria2",
            "add_manual_masque",
            "add_manual_aether",
            "add_popup_cancel",
        )
        expectedTags.forEach { tag ->
            composeTestRule.onNodeWithTag(tag).assertExists()
        }

        composeTestRule.onNodeWithTag("add_raw_clipboard").performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
        assertEquals(listOf<MainAction>(MainAction.ImportClipboard), dispatched)

        composeTestRule.onNodeWithTag("add_manual_vless").performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            listOf<MainAction>(MainAction.ImportClipboard, MainAction.ImportManually(EConfigType.VLESS.value)),
            dispatched,
        )
    }

    @Test
    fun clipboardSubscriptionPreviewValidatesInputsAndSubmitsEditedMetadata() {
        val preview = ClipboardSubscriptionPreview(
            url = "https://example.com/sub.txt",
            remarks = "Original Sub",
            enabled = true,
            autoUpdate = false,
            updateInterval = 1440L,
            configs = listOf(
                ProfileItem.create(EConfigType.VLESS).apply { remarks = "Node Alpha" },
                ProfileItem.create(EConfigType.TROJAN).apply { remarks = "Node Beta" },
            ),
        )
        var saved: List<Any>? = null
        var dismissed = false

        composeTestRule.setContent {
            TestThemeWrapper {
                ClipboardSubscriptionPreviewDialog(
                    preview = preview,
                    onDismiss = { dismissed = true },
                    onSave = { remarks, enabled, autoUpdate, interval ->
                        saved = listOf(remarks, enabled, autoUpdate, interval)
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("clipboard_sub_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("https://example.com/sub.txt").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sub_preview_config_item_0").assertExists()
        composeTestRule.onNodeWithTag("sub_preview_config_item_1").assertExists()
        composeTestRule.onNodeWithText("Node Alpha").assertIsDisplayed()
        composeTestRule.onNodeWithText("Node Beta").assertIsDisplayed()

        // Blank remarks must block saving.
        composeTestRule.onNodeWithTag("sub_preview_name_input").performTextReplacement("   ")
        composeTestRule.onNodeWithTag("sub_preview_save_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(null, saved)

        // Valid edit + auto-update + interval submits edited values.
        composeTestRule.onNodeWithTag("sub_preview_name_input").performScrollTo().performTextReplacement("Custom Work Sub")
        composeTestRule.onAllNodes(
            hasAnyAncestor(hasTestTag("sub_preview_auto_update_switch")) and hasClickAction()
        )[0].performScrollTo().performClick()
        composeTestRule.onNode(
            hasAnyAncestor(hasTestTag("sub_preview_interval_input")) and hasSetTextAction()
        ).performScrollTo().performTextReplacement("120")
        composeTestRule.onNodeWithTag("sub_preview_save_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf("Custom Work Sub", true, true, 120L), saved)
        assertFalse(dismissed)

        composeTestRule.onNodeWithTag("sub_preview_cancel_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun slideUpDeleteConfirmPopupAndRoundedQrCodeDialogWorkProperly() {
        var visible by mutableStateOf(true)
        var confirmed = false
        var dismissed = false
        val qrBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)

        composeTestRule.setContent {
            TestThemeWrapper {
                androidx.compose.foundation.layout.Box {
                    QRCodeDialog(bitmap = qrBitmap, onDismiss = {})
                    SlideUpDeleteConfirmPopup(
                        visible = visible,
                        message = "Delete this item?",
                        itemName = "Server 1",
                        onConfirm = { confirmed = true; visible = false },
                        onDismiss = { dismissed = true; visible = false },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("qr_code_rounded_container").assertExists()
        composeTestRule.onNodeWithTag("slide_up_delete_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Server 1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("slide_up_delete_confirm").performClick()
        composeTestRule.waitForIdle()

        assertTrue(confirmed)
        assertFalse(dismissed)
        composeTestRule.onNodeWithTag("slide_up_delete_sheet").assertDoesNotExist()
    }

    @Test
    fun mainDrawerRendersPillButtonsWithoutCheckUpdateEntry() {
        val navigated = mutableListOf<MainDestination>()

        composeTestRule.setContent {
            TestThemeWrapper {
                val drawerState = rememberDrawerState(DrawerValue.Open)
                MainDrawerContent(
                    drawerState = drawerState,
                    onNavigate = { navigated += it },
                )
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(MainDestination.entries.none { it.name == "CheckUpdate" })
        composeTestRule.onNodeWithText("Check for update").assertDoesNotExist()

        drawerItems.forEach { dest ->
            composeTestRule.onNodeWithTag("drawer_item_${dest.name}").assertExists()
        }

        composeTestRule.onNodeWithTag("drawer_item_UserAssets").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(MainDestination.UserAssets), navigated)
    }

    @Test
    fun blurOverlayToleranceOverlayTrackingAndTimestampFormattingWork() {
        // Strict <= 2px tolerance prevents stale window blur offsets on AddConfigPopupDialog.
        assertTrue(withinPopupMotionTolerance(100, 200, 300, 400, 102, 198, 300, 401))
        assertFalse(withinPopupMotionTolerance(100, 200, 300, 400, 108, 200, 300, 400))

        var hasAttachedBefore = true
        var hasAttachedMid = false
        var hasAttachedAfter = true
        val target = object : BackdropOverlayTarget {
            override fun onBackdropUpdated() = Unit
        }
        composeTestRule.setContent {
            val l1 = rememberGraphicsLayer()
            val l2 = rememberGraphicsLayer()
            val source = BackdropBlurSource(l1, l2)
            hasAttachedBefore = source.hasAttachedOverlays()
            source.attachOverlay(target)
            hasAttachedMid = source.hasAttachedOverlays()
            source.detachOverlay(target)
            hasAttachedAfter = source.hasAttachedOverlays()
        }
        composeTestRule.waitForIdle()
        assertFalse(hasAttachedBefore)
        assertTrue(hasAttachedMid)
        assertFalse(hasAttachedAfter)

        assertEquals("", Utils.formatTimestamp(null))
        assertEquals("", Utils.formatTimestamp(0L))
        val ts = 1_700_000_000_000L
        val first = Utils.formatTimestamp(ts, locale = Locale.US)
        val second = Utils.formatTimestamp(ts, locale = Locale.US)
        assertTrue(first.isNotEmpty())
        assertEquals(first, second)
    }

    @Test
    fun moreMenuContentRendersAllActionsAndTriggersSelectedCallback() {
        val selected = mutableListOf<MainMoreMenuAction>()
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        composeTestRule.setContent {
            TestThemeWrapper {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    MoreMenuContent(onSelected = { selected += it })
                }
            }
        }
        composeTestRule.waitForIdle()

        MainMoreMenuAction.entries.forEach { action ->
            composeTestRule.onNodeWithText(context.getString(action.labelRes))
                .performScrollTo()
                .performClick()
        }
        composeTestRule.waitForIdle()

        assertEquals(MainMoreMenuAction.entries, selected)
    }

    @Test
    fun backdropOverlaySyncIfStaleSkipsOverlaysAlreadyAtLatestFrameToken() {
        var drawnToken = 5L
        var updates = 0
        val target = object : BackdropOverlayTarget {
            override val lastDrawnFrameToken: Long
                get() = drawnToken

            override fun onBackdropUpdated() {
                updates++
            }
        }

        target.syncIfStale(5L)
        assertEquals(0, updates)

        target.syncIfStale(6L)
        assertEquals(1, updates)
    }

    @Test
    fun mainBottomBarShowsLiveTelemetryWhenConnectedAndRevertsOnDisconnect() {
        var isRunning by mutableStateOf(false)
        var displayText by mutableStateOf("Not connected")
        var liveTelemetry by mutableStateOf<LiveVpnTelemetry?>(null)

        composeTestRule.setContent {
            TestThemeWrapper {
                MainBottomBar(
                    displayText = displayText,
                    isRunning = isRunning,
                    liveTelemetry = liveTelemetry,
                    isDarkTheme = true,
                    onAction = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Not connected").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_bar_live_telemetry").assertDoesNotExist()
        composeTestRule.onNodeWithText("Connect").assertIsDisplayed()

        isRunning = true
        displayText = "Connected. Tap to check connection."
        liveTelemetry = LiveVpnTelemetry(downloadBytesPerSec = 0L, uploadBytesPerSec = 0L, pingMillis = 0L)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bottom_bar_live_telemetry").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_bar_download_speed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_bar_upload_speed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_bar_live_ping").assertIsDisplayed()
        composeTestRule.onNodeWithText("-- ms", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Connected. Tap to check connection.").assertDoesNotExist()
        composeTestRule.onNodeWithText("Disconnect").assertIsDisplayed()

        liveTelemetry = LiveVpnTelemetry(
            downloadBytesPerSec = 1_572_864L,
            uploadBytesPerSec = 262_144L,
            pingMillis = 64L,
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("1.5 MB/s", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("256.0 KB/s", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("64 ms", useUnmergedTree = true).assertIsDisplayed()

        liveTelemetry = LiveVpnTelemetry(
            downloadBytesPerSec = 0L,
            uploadBytesPerSec = 0L,
            pingMillis = -1L,
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("-1 ms", useUnmergedTree = true).assertIsDisplayed()

        isRunning = false
        displayText = "Not connected"
        liveTelemetry = null
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bottom_bar_live_telemetry").assertDoesNotExist()
        composeTestRule.onNodeWithText("Not connected").assertIsDisplayed()
        composeTestRule.onNodeWithText("Connect").assertIsDisplayed()
    }
}

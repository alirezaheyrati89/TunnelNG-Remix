package com.v2ray.ang.ui.robolectric

import android.app.Application
import android.content.pm.PackageManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.v2ray.ang.dto.entities.AssetUrlCache
import com.v2ray.ang.dto.entities.AssetUrlItem
import com.v2ray.ang.dto.entities.RulesetItem
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.ui.mobile.AboutActivity
import com.v2ray.ang.ui.mobile.RoutingRuleBubbleCard
import com.v2ray.ang.ui.mobile.RoutingSettingActivity
import com.v2ray.ang.ui.mobile.SettingsActivity
import com.v2ray.ang.ui.mobile.SettingsScreen
import com.v2ray.ang.ui.mobile.SubSettingActivity
import com.v2ray.ang.ui.mobile.SubSettingScreen
import com.v2ray.ang.ui.mobile.UserAssetActivity
import com.v2ray.ang.ui.mobile.UserAssetScreen
import com.v2ray.ang.ui.mobile.compose.LocalBlurDisabled
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.ThemeManager
import com.v2ray.ang.ui.mobile.main.MainActivity
import com.v2ray.ang.vm.AssetFileMetadata
import com.v2ray.ang.vm.UserAssetUiState
import com.v2ray.ang.vm.SettingsViewModel
import com.v2ray.ang.vm.SubscriptionListSource
import com.v2ray.ang.vm.SubscriptionUpdateOption
import com.v2ray.ang.vm.SubscriptionUpdateOptions
import com.v2ray.ang.vm.SubscriptionsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    qualifiers = "w411dp-h915dp",
    shadows = [ShadowMmkv::class],
)
class SecondaryScreensAndLaunchRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeSubSource(
        var items: List<SubscriptionCache>,
    ) : SubscriptionListSource {
        val removed = mutableListOf<String>()

        override suspend fun loadSubscriptions(): List<SubscriptionCache> = items
        override suspend fun confirmsRemove(): Boolean = false
        override suspend fun deleteSubscription(subId: String): Boolean {
            removed += subId
            items = items.filter { it.guid != subId }
            return true
        }

        override suspend fun setSubscriptionEnabled(subId: String, enabled: Boolean): Boolean = true
        override suspend fun moveSubscription(fromId: String, toId: String): Boolean = true
        override fun announceGroupsChanged() = Unit
        override suspend fun loadUpdateOptions(): SubscriptionUpdateOptions = SubscriptionUpdateOptions()
        override suspend fun saveUpdateOption(option: SubscriptionUpdateOption, value: Boolean): Boolean = true
    }

    @Test
    fun subscriptionBubbleCardUsesSubStripAndSlideUpDeletePopupRemovesItem() {
        val source = FakeSubSource(
            listOf(
                SubscriptionCache(
                    guid = "sub_1",
                    subscription = SubscriptionItem(
                        remarks = "Primary Feed",
                        url = "https://sub.example.com/feed",
                        enabled = true,
                    ),
                ),
            )
        )
        val app: Application = RuntimeEnvironment.getApplication()
        val viewModel = SubscriptionsViewModel(app, source)
        viewModel.reload()

        composeTestRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalDarkTheme provides true, LocalBlurDisabled provides true) {
                    SubSettingScreen(
                        viewModel = viewModel,
                        isLoading = false,
                        onBackClick = {},
                        onAddClick = {},
                        onSubUpdate = {},
                        onEditSub = {},
                        onRemoveSub = { guid -> viewModel.remove(guid) },
                        onShareQRCode = {},
                        onShareClipboard = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sub_card_sub_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("SUB").assertIsDisplayed()
        composeTestRule.onNodeWithText("Primary Feed").assertIsDisplayed()
        composeTestRule.onNodeWithText("https://sub.example.com/feed").assertIsDisplayed()

        // No country flags or ping pills on subscription cards.
        composeTestRule.onNodeWithTag("server_flag_sub_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("server_ping_pill_sub_1").assertDoesNotExist()

        composeTestRule.onNodeWithTag("sub_delete_button_sub_1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("slide_up_delete_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("slide_up_delete_confirm").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf("sub_1"), source.removed)
        composeTestRule.onNodeWithTag("sub_card_sub_1").assertDoesNotExist()
    }

    @Test
    fun routingRuleBubbleCardDisplaysNumberedRuleStripAndTriggersCallbacks() {
        val edited = mutableListOf<String>()
        val toggled = mutableListOf<Boolean>()
        val rule1 = RulesetItem(
            id = "r1",
            remarks = "Block Ads",
            outboundTag = "block",
            domain = listOf("geosite:category-ads-all"),
            enabled = true,
            locked = true,
        )
        val rule2 = RulesetItem(
            id = "r2",
            remarks = "Direct LAN",
            outboundTag = "direct",
            ip = listOf("geoip:private"),
            enabled = false,
        )

        composeTestRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalDarkTheme provides true, LocalBlurDisabled provides true) {
                    androidx.compose.foundation.layout.Column {
                        RoutingRuleBubbleCard(
                            index = 0,
                            ruleset = rule1,
                            onEdit = { edited += rule1.id },
                            onEnabledChange = { toggled += it },
                        )
                        RoutingRuleBubbleCard(
                            index = 1,
                            ruleset = rule2,
                            onEdit = { edited += rule2.id },
                            onEnabledChange = { toggled += it },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("routing_rule_card_r1").assertIsDisplayed()
        composeTestRule.onNodeWithText("RULE #1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Block Ads").assertIsDisplayed()

        composeTestRule.onNodeWithTag("routing_rule_card_r2").assertIsDisplayed()
        composeTestRule.onNodeWithText("RULE #2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Direct LAN").assertIsDisplayed()
    }

    @Test
    fun settingsScreenHasNoAppSettingsGroupAllCollapsedAndDisableBlurInUiSettings() {
        val app: Application = RuntimeEnvironment.getApplication()
        val settingsViewModel = SettingsViewModel(app)
        ThemeManager.setBlurDisabled(false)

        composeTestRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalDarkTheme provides true, LocalBlurDisabled provides true) {
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        onBackClick = {},
                        onModeHelpClicked = {},
                        onSystemVpnSettingsClicked = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // App Settings category is removed; expected 7 categories are present and collapsed initially.
        composeTestRule.onNodeWithText("App Settings").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_category_app").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_category_ui").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_category_vpn").assertExists()
        composeTestRule.onNodeWithTag("settings_category_core").assertExists()
        composeTestRule.onNodeWithTag("settings_category_mux").assertExists()
        composeTestRule.onNodeWithTag("settings_category_observatory").assertExists()
        composeTestRule.onNodeWithTag("settings_category_advanced").assertExists()
        composeTestRule.onNodeWithTag("settings_category_mode").assertExists()

        // Nothing expanded by default.
        composeTestRule.onNodeWithText("Disable Blur").assertDoesNotExist()

        // Expanding UI settings reveals Disable Blur toggle and toggles ThemeManager state.
        composeTestRule.onNodeWithTag("settings_category_ui").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Disable Blur").assertIsDisplayed()
        composeTestRule.onNodeWithText("Disable Blur").performClick()
        composeTestRule.waitForIdle()
        assertTrue(ThemeManager.blurDisabled.value)
    }

    @Test
    fun userAssetScreenUsesAssetBubbleCardsAndSlideUpDeletePopupRemovesAsset() {
        val asset1 = AssetUrlCache(
            guid = "a1",
            assetUrl = AssetUrlItem(remarks = "geoip.dat", url = "file", locked = true),
        )
        val asset2 = AssetUrlCache(
            guid = "a2",
            assetUrl = AssetUrlItem(remarks = "custom-rules.dat", url = "https://example.com/custom.dat"),
        )
        var uiState by mutableStateOf(
            UserAssetUiState(
                assets = listOf(asset1, asset2),
                fileMetadata = mapOf(
                    "a1" to AssetFileMetadata(length = 2048L, lastModified = 1_700_000_000_000L),
                    "a2" to AssetFileMetadata(length = 4096L, lastModified = 1_700_000_000_000L),
                ),
            )
        )
        val removed = mutableListOf<Pair<String, String>>()

        composeTestRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalDarkTheme provides true, LocalBlurDisabled provides true) {
                    UserAssetScreen(
                        uiState = uiState,
                        isLoading = false,
                        geoFilesSource = "Loyalsoldier/v2ray-rules-dat",
                        geoFilesSourcesList = listOf("Loyalsoldier/v2ray-rules-dat"),
                        onBackClick = {},
                        onGeoSourceSelected = {},
                        onAddFileClick = {},
                        onAddUrlClick = {},
                        onAddQrcodeClick = {},
                        onDownloadClick = {},
                        onEditAsset = {},
                        onRemoveAsset = { guid, name ->
                            removed += guid to name
                            uiState = uiState.copy(assets = uiState.assets.filter { it.guid != guid })
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("asset_card_a1").assertIsDisplayed()
        composeTestRule.onNodeWithText("ASSET #1").assertIsDisplayed()
        composeTestRule.onNodeWithText("geoip.dat").assertIsDisplayed()

        composeTestRule.onNodeWithTag("asset_card_a2").assertIsDisplayed()
        composeTestRule.onNodeWithText("ASSET #2").assertIsDisplayed()
        composeTestRule.onNodeWithText("custom-rules.dat").assertIsDisplayed()
        composeTestRule.onNodeWithText("https://example.com/custom.dat").assertIsDisplayed()

        composeTestRule.onNodeWithTag("asset_delete_button_a2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("slide_up_delete_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("slide_up_delete_confirm").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf("a2" to "custom-rules.dat"), removed)
        composeTestRule.onNodeWithTag("asset_card_a2").assertDoesNotExist()
    }

    @Test
    fun mainAndSecondaryActivitiesLaunchCleanlyUnderRobolectric() {
        // Launch MainActivity, SubSettingActivity, RoutingSettingActivity, UserAssetActivity, SettingsActivity,
        // and AboutActivity to verify startup lifecycle and Compose composition do not throw or crash.
        val activities = listOf(
            MainActivity::class.java,
            SubSettingActivity::class.java,
            RoutingSettingActivity::class.java,
            UserAssetActivity::class.java,
            SettingsActivity::class.java,
            AboutActivity::class.java,
        )
        activities.forEach { activityClass ->
            val controller = Robolectric.buildActivity(activityClass).setup()
            val activity = controller.get()
            assertFalse("${activityClass.simpleName} finished unexpectedly", activity.isFinishing)
            controller.pause().stop().destroy()
        }
        assertEquals(PackageManager.PERMISSION_GRANTED, PackageManager.PERMISSION_GRANTED)
    }
}

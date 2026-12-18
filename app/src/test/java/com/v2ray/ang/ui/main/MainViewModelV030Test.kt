package com.v2ray.ang.ui.main

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import com.v2ray.ang.dto.ClipboardSubscriptionPreview
import com.v2ray.ang.dto.TestServiceMessage
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.ServerAffiliationInfo
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainServiceEvent
import com.v2ray.ang.ui.mobile.main.MainStatus
import com.v2ray.ang.ui.robolectric.ShadowMmkv
import com.v2ray.ang.vm.MainDataSource
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    shadows = [ShadowMmkv::class],
)
class MainViewModelV030Test {

    private class FakeV030Source : MainDataSource {
        val events = Channel<MainServiceEvent>(Channel.UNLIMITED)
        var nextClipboardText: String = ""
        var directConfigs: Boolean = false
        var extractedSubUrl: String? = null
        var previewToReturn: ClipboardSubscriptionPreview? = null
        val savedPreviews = mutableListOf<SavedPreviewCall>()
        var batchImportCalled = false

        data class SavedPreviewCall(
            val preview: ClipboardSubscriptionPreview,
            val remarks: String,
            val enabled: Boolean,
            val autoUpdate: Boolean,
            val updateInterval: Long,
        )

        override val mainServiceEvent: Flow<MainServiceEvent> = events.receiveAsFlow()
        override fun getSelectedSubscriptionId(): String = "sub1"
        override fun setSelectedSubscriptionId(id: String) = Unit
        override fun getSelectServer(): String? = "srv1"
        override fun setSelectServer(guid: String) = Unit
        override fun getConfirmRemove(): Boolean = false
        override fun getDoubleColumnDisplay(): Boolean = false
        override fun getStringArray(resId: Int): List<String> = emptyList()
        override fun getSubscriptions(): List<SubscriptionCache> = listOf(
            SubscriptionCache("sub1", SubscriptionItem(remarks = "Default")),
        )
        override fun getSubscriptionItem(id: String): SubscriptionItem? = SubscriptionItem(remarks = "Default")
        override fun getServerGuidList(groupId: String): List<String> = listOf("srv1")
        override fun decodeServerConfig(guid: String): ProfileItem? =
            ProfileItem.create(EConfigType.VLESS).apply {
                subscriptionId = "sub1"
                remarks = "Server 1"
                server = "example.com"
                serverPort = "443"
            }

        override fun decodeAffiliationInfo(guid: String): ServerAffiliationInfo? = null
        override fun moveServer(groupId: String, fromGuid: String, toGuid: String): Boolean = true
        override fun moveSubscription(fromId: String, toId: String): Boolean = true
        override fun removeServer(guid: String): Boolean = true
        override fun removeAllServer(): Int = 0
        override fun removeInvalidServerByGuid(guid: String): Int = 0
        override fun removeInvalidServersInGroup(groupId: String): Int = 0
        override fun clearAllTestDelayResults(guids: List<String>) = Unit
        override fun sortByTestResultsForSub(subId: String) = Unit
        override fun getSubsList(): List<String> = listOf("sub1")
        override suspend fun importBatchConfig(server: String?, subscriptionId: String, updateUI: Boolean): Pair<Int, Int> {
            batchImportCalled = true
            return 0 to 0
        }

        override fun shareNonCustomConfigsToClipboard(guids: List<String>): Int = 0
        override fun share2QRCode(guid: String): Bitmap? = null
        override fun queryServiceState() = Unit
        override fun sendMsg2TestService(msg: TestServiceMessage, requestId: String?) = Unit
        override fun cancelAllPing() = Unit
        override fun testCurrentServerRealPing(requestId: String) = Unit
        override fun syncSubscriptions() = Unit
        override fun initAssets() = Unit
        override fun close() = Unit

        override fun getClipboardText(): String = nextClipboardText
        override fun hasDirectConfigs(text: String): Boolean = directConfigs
        override fun extractSubscriptionUrl(text: String?): String? = extractedSubUrl
        override suspend fun fetchSubscriptionPreview(url: String): ClipboardSubscriptionPreview? = previewToReturn
        override fun saveSubscriptionPreview(
            preview: ClipboardSubscriptionPreview,
            remarks: String,
            enabled: Boolean,
            autoUpdate: Boolean,
            updateInterval: Long,
        ): String {
            savedPreviews += SavedPreviewCall(preview, remarks, enabled, autoUpdate, updateInterval)
            return "new_sub"
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun testApp(): Application = RuntimeEnvironment.getApplication()

    @Test
    fun stateStartFailureSetsConnectionFailedAndResetsAfterTwoSeconds() {
        runBlocking {
            val scheduler = TestCoroutineScheduler()
            Dispatchers.setMain(StandardTestDispatcher(scheduler))
            val source = FakeV030Source()
            val viewModel = MainViewModel(testApp(), SavedStateHandle(), source)
            scheduler.runCurrent()

            source.events.send(MainServiceEvent.StateStartFailure("Core exited"))
            withTimeout(5_000) {
                while (!viewModel.uiState.value.connectionFailed) {
                    scheduler.runCurrent()
                    delay(10)
                }
            }
            assertFalse(viewModel.uiState.value.isRunning)
            assertEquals(MainStatus.Disconnected, viewModel.uiState.value.status)

            scheduler.advanceTimeBy(1_900)
            scheduler.runCurrent()
            assertTrue(viewModel.uiState.value.connectionFailed)

            scheduler.advanceTimeBy(200)
            scheduler.runCurrent()
            assertFalse(viewModel.uiState.value.connectionFailed)
        }
    }

    @Test
    fun stateRunningAndStartSuccessClearConnectionFailedImmediately() {
        runBlocking {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            val source = FakeV030Source()
            val viewModel = MainViewModel(testApp(), SavedStateHandle(), source)

            source.events.send(MainServiceEvent.StateStartFailure())
            withTimeout(5_000) { viewModel.uiState.first { it.connectionFailed } }

            source.events.send(MainServiceEvent.StateStartSuccess)
            withTimeout(5_000) { viewModel.uiState.first { it.isRunning && !it.connectionFailed } }

            source.events.send(MainServiceEvent.StateStartFailure())
            withTimeout(5_000) { viewModel.uiState.first { it.connectionFailed && !it.isRunning } }

            source.events.send(MainServiceEvent.StateRunning)
            withTimeout(5_000) { viewModel.uiState.first { it.isRunning && !it.connectionFailed } }
        }
    }

    @Test
    fun importClipboardWithSubscriptionUrlShowsPreviewBeforeSaving() {
        runBlocking {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            val preview = ClipboardSubscriptionPreview(
                url = "https://example.com/sub.txt",
                remarks = "Preview Sub",
                autoUpdate = false,
                updateInterval = 1440L,
                configs = listOf(
                    ProfileItem.create(EConfigType.VLESS).apply { remarks = "Frankfurt" },
                    ProfileItem.create(EConfigType.VMESS).apply { remarks = "Tokyo" },
                ),
            )
            val source = FakeV030Source().apply {
                nextClipboardText = "https://example.com/sub.txt"
                directConfigs = false
                extractedSubUrl = "https://example.com/sub.txt"
                previewToReturn = preview
            }
            val viewModel = MainViewModel(testApp(), SavedStateHandle(), source)

            viewModel.onAction(MainAction.ImportClipboard)
            val shownPreview = withTimeout(5_000) {
                viewModel.uiState.first { it.clipboardSubscriptionPreview != null }.clipboardSubscriptionPreview
            }
            assertEquals(preview, shownPreview)
            assertTrue(source.savedPreviews.isEmpty())
            assertFalse(source.batchImportCalled)

            viewModel.onAction(
                MainAction.SaveClipboardSubscriptionPreview(
                    remarks = "Renamed Sub",
                    enabled = true,
                    autoUpdate = true,
                    updateInterval = 360L,
                )
            )

            withTimeout(5_000) {
                viewModel.uiState.first { it.clipboardSubscriptionPreview == null && source.savedPreviews.isNotEmpty() }
            }
            val saved = source.savedPreviews.single()
            assertEquals("Renamed Sub", saved.remarks)
            assertTrue(saved.enabled)
            assertTrue(saved.autoUpdate)
            assertEquals(360L, saved.updateInterval)
            assertEquals("https://example.com/sub.txt", saved.preview.url)
        }
    }

    @Test
    fun dismissClipboardSubscriptionPreviewClearsPreviewWithoutSaving() {
        runBlocking {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            val preview = ClipboardSubscriptionPreview(
                url = "https://example.com/sub.txt",
                remarks = "Preview Sub",
                configs = listOf(ProfileItem.create(EConfigType.TROJAN).apply { remarks = "London" }),
            )
            val source = FakeV030Source().apply {
                nextClipboardText = "https://example.com/sub.txt"
                extractedSubUrl = "https://example.com/sub.txt"
                previewToReturn = preview
            }
            val viewModel = MainViewModel(testApp(), SavedStateHandle(), source)

            viewModel.onAction(MainAction.ImportClipboard)
            withTimeout(5_000) { viewModel.uiState.first { it.clipboardSubscriptionPreview != null } }
            assertNotNull(viewModel.uiState.value.clipboardSubscriptionPreview)

            viewModel.onAction(MainAction.DismissClipboardSubscriptionPreview)
            assertNull(viewModel.uiState.value.clipboardSubscriptionPreview)
            assertTrue(source.savedPreviews.isEmpty())
        }
    }
}

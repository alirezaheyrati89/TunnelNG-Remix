package com.v2ray.ang.ui.main

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.dto.LiveVpnTelemetry
import com.v2ray.ang.dto.OutboundTrafficStat
import com.v2ray.ang.dto.TestServiceMessage
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.ServerAffiliationInfo
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.handler.NotificationManager
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainServiceEvent
import com.v2ray.ang.ui.robolectric.ShadowMmkv
import com.v2ray.ang.vm.MainDataSource
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class MainViewModelV040Test {

    private open class FakeV040Source : MainDataSource {
        val events = Channel<MainServiceEvent>(Channel.UNLIMITED)
        val foregroundSignals = mutableListOf<Boolean>()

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
        override suspend fun importBatchConfig(server: String?, subscriptionId: String, updateUI: Boolean): Pair<Int, Int> = 0 to 0
        override fun shareNonCustomConfigsToClipboard(guids: List<String>): Int = 0
        override fun share2QRCode(guid: String): Bitmap? = null
        override fun queryServiceState() = Unit
        override fun setUiForeground(active: Boolean) {
            foregroundSignals += active
        }
        override fun sendMsg2TestService(msg: TestServiceMessage, requestId: String?) = Unit
        override fun cancelAllPing() = Unit
        override fun testCurrentServerRealPing(requestId: String) = Unit
        override fun syncSubscriptions() = Unit
        override fun initAssets() = Unit
        override fun close() = Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun testApp(): Application = RuntimeEnvironment.getApplication()

    @Test
    fun setUiForegroundForwardsLifecycleAndReconfirmsOnStartSuccess() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val source = FakeV040Source()
        val viewModel = MainViewModel(testApp(), SavedStateHandle(), source)

        viewModel.onAction(MainAction.SetUiForeground(true))
        assertEquals(listOf(true), source.foregroundSignals)

        source.events.send(MainServiceEvent.StateStartSuccess)
        withTimeout(5_000) { viewModel.uiState.first { it.isRunning } }
        assertEquals(listOf(true, true), source.foregroundSignals)

        viewModel.onAction(MainAction.SetUiForeground(false))
        assertEquals(listOf(true, true, false), source.foregroundSignals)

        source.events.send(MainServiceEvent.StateRunning)
        // Backgrounded UI should not re-enable foreground polling on StateRunning.
        assertEquals(listOf(true, true, false), source.foregroundSignals)
    }

    @Test
    fun liveTelemetryUpdatesOnlyWhileRunningAndClearsOnStop() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val source = FakeV040Source()
        val viewModel = MainViewModel(testApp(), SavedStateHandle(), source)

        val ignored = LiveVpnTelemetry(downloadBytesPerSec = 999L, uploadBytesPerSec = 111L, pingMillis = 42L)
        source.events.send(MainServiceEvent.LiveTelemetry(ignored))
        assertNull(viewModel.uiState.value.liveTelemetry)

        source.events.send(MainServiceEvent.StateStartSuccess)
        withTimeout(5_000) { viewModel.uiState.first { it.isRunning } }
        assertEquals(LiveVpnTelemetry(), viewModel.uiState.value.liveTelemetry)

        val activeSample = LiveVpnTelemetry(downloadBytesPerSec = 524_288L, uploadBytesPerSec = 131_072L, pingMillis = 58L)
        source.events.send(MainServiceEvent.LiveTelemetry(activeSample))
        val updated = withTimeout(5_000) { viewModel.uiState.first { it.liveTelemetry == activeSample } }
        assertEquals(activeSample, updated.liveTelemetry)

        source.events.send(MainServiceEvent.StateStopSuccess)
        withTimeout(5_000) { viewModel.uiState.first { !it.isRunning } }
        assertNull(viewModel.uiState.value.liveTelemetry)
    }

    @Test
    fun manualDelayResultAlsoUpdatesLiveTelemetryPing() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val customSource = object : FakeV040Source() {
            var lastRequestId: String = ""
            override fun testCurrentServerRealPing(requestId: String) {
                lastRequestId = requestId
            }
        }
        val viewModel = MainViewModel(testApp(), SavedStateHandle(), customSource)

        customSource.events.send(MainServiceEvent.StateStartSuccess)
        withTimeout(5_000) { viewModel.uiState.first { it.isRunning } }

        viewModel.testCurrentServerRealPing()
        customSource.events.send(
            MainServiceEvent.MeasureDelayResult(
                ConnectionTestResult(delayMillis = 123L, country = "DE", ipAddress = "1.2.3.4"),
                customSource.lastRequestId,
            )
        )

        val state = withTimeout(5_000) { viewModel.uiState.first { it.liveTelemetry?.pingMillis == 123L } }
        assertEquals(123L, state.liveTelemetry?.pingMillis)
    }

    @Test
    fun computeTrafficRateSampleAggregatesProxyAndDirectAndSkipsShortIntervals() {
        val stats = listOf(
            OutboundTrafficStat(tag = AppConfig.TAG_PROXY, direction = AppConfig.DOWNLINK, value = 300_000L),
            OutboundTrafficStat(tag = AppConfig.TAG_PROXY, direction = AppConfig.UPLINK, value = 60_000L),
            OutboundTrafficStat(tag = AppConfig.TAG_DIRECT, direction = AppConfig.DOWNLINK, value = 30_000L),
            OutboundTrafficStat(tag = AppConfig.TAG_DIRECT, direction = AppConfig.UPLINK, value = 15_000L),
            OutboundTrafficStat(tag = AppConfig.TAG_BLOCKED, direction = AppConfig.DOWNLINK, value = 999_999L),
            OutboundTrafficStat(tag = AppConfig.TAG_EXIT_NODE, direction = AppConfig.UPLINK, value = 888_888L),
        )

        assertNull(NotificationManager.computeTrafficRateSample(stats, 1_500L))

        val sample = NotificationManager.computeTrafficRateSample(stats, 3_000L)
        assertNotNull(sample)
        assertEquals(110_000L, sample!!.downloadBytesPerSec)
        assertEquals(25_000L, sample.uploadBytesPerSec)
        assertEquals(360_000L, sample.proxyTotal)
        assertEquals(45_000L, sample.directTotal)
    }
}

package com.v2ray.ang.vm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.v2ray.ang.AngApplication
import com.v2ray.ang.AppConfig
import TNG.R
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.dto.LiveVpnTelemetry
import com.v2ray.ang.dto.RealPingResult
import com.v2ray.ang.dto.TestServiceMessage
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.ServerAffiliationInfo
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.extension.serializable
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.AppLocaleManager
import com.v2ray.ang.handler.AppNotificationManager
import com.v2ray.ang.handler.LiveAlertEventKind
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.handler.SubscriptionUpdater
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.helper.NotificationHelper
import com.v2ray.ang.ui.mobile.main.MainServiceEvent
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import java.util.concurrent.atomic.AtomicBoolean

/** PattNG: the storage and the services of the main screen, as the app has them, see [MainDataSource]. */
class MainRepository(
    private val app: AngApplication
) : MainDataSource {

    private val localizedContext: Context
        get() = AppLocaleManager.localizedContext(app)

    private val closed = AtomicBoolean(false)

    // Probe results are finite and must remain lossless until the ViewModel coalesces them.
    private val mainServiceEventChannel = Channel<MainServiceEvent>(Channel.UNLIMITED)

    override val mainServiceEvent: Flow<MainServiceEvent> = mainServiceEventChannel.receiveAsFlow()

    private val serviceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val safeIntent = intent ?: return
            val requestId = safeIntent.getStringExtra(MessageHelper.EXTRA_REQUEST_ID).orEmpty()
            val event = when (safeIntent.getIntExtra("key", 0)) {
                AppConfig.MSG_STATE_RUNNING -> MainServiceEvent.StateRunning
                AppConfig.MSG_STATE_NOT_RUNNING -> MainServiceEvent.StateNotRunning
                AppConfig.MSG_STATE_START_SUCCESS -> MainServiceEvent.StateStartSuccess
                AppConfig.MSG_STATE_START_FAILURE -> MainServiceEvent.StateStartFailure(
                    safeIntent.getStringExtra("content")
                )
                AppConfig.MSG_STATE_CONNECTING -> MainServiceEvent.StateConnecting(safeIntent.getStringExtra("content").orEmpty())

                AppConfig.MSG_STATE_STOP_SUCCESS -> MainServiceEvent.StateStopSuccess
                AppConfig.MSG_LIVE_TELEMETRY -> safeIntent
                    .serializable<LiveVpnTelemetry>("content")
                    ?.let { MainServiceEvent.LiveTelemetry(it) }
                AppConfig.MSG_MEASURE_DELAY_RESULT -> safeIntent
                    .serializable<ConnectionTestResult>("content")
                    ?.let { MainServiceEvent.MeasureDelayResult(it, requestId) }
                AppConfig.MSG_MEASURE_DELAY_CANCEL -> MainServiceEvent.MeasureDelayCancelled(requestId)

                AppConfig.MSG_MEASURE_CONFIG_SUCCESS -> safeIntent
                    .serializable<RealPingResult>("content")
                    ?.let { MainServiceEvent.MeasureConfigSuccess(it, requestId) }
                AppConfig.MSG_MEASURE_CONFIG_NOTIFY -> MainServiceEvent.MeasureConfigNotify(
                    safeIntent.getStringExtra("content").orEmpty(), requestId
                )

                AppConfig.MSG_MEASURE_CONFIG_FINISH -> MainServiceEvent.MeasureConfigFinish(
                    requestId
                )
                AppConfig.MSG_MEASURE_CONFIG_CANCEL -> MainServiceEvent.MeasureConfigCancelled(requestId)
                AppConfig.MSG_SERVERS_CHANGED -> MainServiceEvent.ServersChanged

                else -> null
            }
            event?.let { mainServiceEventChannel.trySend(it) }
        }
    }

    init {
        ContextCompat.registerReceiver(
            app,
            serviceReceiver,
            IntentFilter(AppConfig.BROADCAST_ACTION_ACTIVITY),
            Utils.receiverFlags()
        )
        MessageHelper.sendMsg2Service(app, AppConfig.MSG_REGISTER_CLIENT, "")
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        runCatching {
            MessageHelper.sendMsg2Service(app, AppConfig.MSG_UNREGISTER_CLIENT, "")
        }.onFailure {
            LogUtil.e(AppConfig.TAG, "Failed to unregister service client", it)
        }
        runCatching {
            app.unregisterReceiver(serviceReceiver)
        }.onFailure {
            LogUtil.e(AppConfig.TAG, "Failed to unregister main service receiver", it)
        }
        mainServiceEventChannel.close()
    }

    override fun getSelectedSubscriptionId(): String =
        MmkvManager.decodeSettingsString(AppConfig.CACHE_SUBSCRIPTION_ID, "").orEmpty()

    override fun setSelectedSubscriptionId(id: String) {
        MmkvManager.encodeSettings(AppConfig.CACHE_SUBSCRIPTION_ID, id)
    }

    override fun getSelectServer(): String? = MmkvManager.getSelectServer()

    override fun setSelectServer(guid: String) = MmkvManager.setSelectServer(guid)

    override fun getConfirmRemove(): Boolean =
        MmkvManager.decodeSettingsBool(AppConfig.PREF_CONFIRM_REMOVE, false)

    override fun getDoubleColumnDisplay(): Boolean =
        MmkvManager.decodeSettingsBool(AppConfig.PREF_DOUBLE_COLUMN_DISPLAY, false)

    private fun isGroupAllDisplayEnabled(): Boolean =
        MmkvManager.decodeSettingsBool(AppConfig.PREF_GROUP_ALL_DISPLAY)

    override fun getStringArray(resId: Int): List<String> = localizedContext.resources.getStringArray(resId).toList()

    override fun getSubscriptions(): List<SubscriptionCache> {
        val result = mutableListOf<SubscriptionCache>()
        if (isGroupAllDisplayEnabled()) {
            result += SubscriptionCache(
                guid = "",
                subscription = SubscriptionItem().apply {
                    remarks = localizedContext.getString(R.string.filter_config_all)
                }
            )
        }
        result += MmkvManager.decodeSubscriptions()
        return result
    }

    override fun getSubscriptionItem(id: String): SubscriptionItem? =
        MmkvManager.decodeSubscription(id)

    override fun getServerGuidList(groupId: String): List<String> =
        if (groupId.isEmpty()) {
            MmkvManager.decodeAllServerList()
        } else {
            MmkvManager.decodeServerList(groupId)
        }

    override fun decodeServerConfig(guid: String): ProfileItem? =
        MmkvManager.decodeServerConfig(guid)

    override fun decodeAffiliationInfo(guid: String): ServerAffiliationInfo? =
        MmkvManager.decodeServerAffiliationInfo(guid)

    override fun moveServer(groupId: String, fromGuid: String, toGuid: String) =
        MmkvManager.tryMoveServer(groupId, fromGuid, toGuid)

    override fun moveSubscription(fromId: String, toId: String): Boolean =
        MmkvManager.tryMoveSubscription(fromId, toId)

    override fun removeServer(guid: String) = MmkvManager.tryRemoveServer(guid)

    override fun removeAllServer(): Int = MmkvManager.removeAllServer()

    override fun removeInvalidServerByGuid(guid: String): Int =
        MmkvManager.removeInvalidServer(guid)

    override fun removeInvalidServersInGroup(groupId: String): Int =
        if (groupId.isEmpty()) {
            MmkvManager.removeInvalidServer("")
        } else {
            getServerGuidList(groupId).sumOf(::removeInvalidServerByGuid)
        }

    override fun clearAllTestDelayResults(guids: List<String>) =
        MmkvManager.clearAllTestDelayResults(guids)

    override fun sortByTestResultsForSub(subId: String) {
        AngConfigManager.sortByTestResultsForSub(subId)
    }

    override fun getSubsList(): List<String> = MmkvManager.decodeSubsList()

    override suspend fun importBatchConfig(
        server: String?,
        subscriptionId: String,
        updateUI: Boolean
    ): Pair<Int, Int> = AngConfigManager.importBatchConfig(server, subscriptionId, updateUI)

    override fun shareNonCustomConfigsToClipboard(guids: List<String>): Int =
        AngConfigManager.shareNonCustomConfigsToClipboard(app, guids)

    override fun share2QRCode(guid: String): android.graphics.Bitmap? =
        AngConfigManager.share2QRCode(guid)

    override fun sendMsg2TestService(msg: TestServiceMessage, requestId: String?) =
        MessageHelper.sendMsg2TestService(app, msg, requestId)

    override fun cancelAllPing() {
        sendMsg2TestService(
            TestServiceMessage(key = AppConfig.MSG_MEASURE_CONFIG_CANCEL)
        )
    }

    override fun queryServiceState() {
        // The daemon cannot report its own death, so what the screen shows is only as good as the last
        // message. Only the daemon's receiver takes this broadcast: no acknowledgement means no service.
        MessageHelper.sendMsg2ServiceForResult(app, AppConfig.MSG_REGISTER_CLIENT, "") { acknowledged ->
            MainServiceEvent.forStateQuery(acknowledged)?.let { mainServiceEventChannel.trySend(it) }
        }
    }

    override fun setUiForeground(active: Boolean) {
        MessageHelper.sendMsg2Service(
            app,
            if (active) AppConfig.MSG_UI_FOREGROUND else AppConfig.MSG_UI_BACKGROUND,
            "",
        )
    }

    override fun testCurrentServerRealPing(requestId: String) {
        MessageHelper.sendMsg2ServiceForResult(app, AppConfig.MSG_MEASURE_DELAY, requestId) { handled ->
            if (!handled) mainServiceEventChannel.trySend(MainServiceEvent.MeasureDelayCancelled(requestId))
            // Only the daemon takes this message as well, so a test nobody took found no service either.
            MainServiceEvent.forStateQuery(handled)?.let { mainServiceEventChannel.trySend(it) }
        }
    }

    override fun getClipboardText(): String = Utils.getClipboard(app)

    override fun hasDirectConfigs(text: String): Boolean = AngConfigManager.hasDirectConfigs(text)

    override fun extractSubscriptionUrl(text: String?): String? = AngConfigManager.extractSubscriptionUrl(text)

    override suspend fun fetchSubscriptionPreview(url: String): com.v2ray.ang.dto.ClipboardSubscriptionPreview? =
        AngConfigManager.fetchSubscriptionPreview(url)

    override fun saveSubscriptionPreview(
        preview: com.v2ray.ang.dto.ClipboardSubscriptionPreview,
        remarks: String,
        enabled: Boolean,
        autoUpdate: Boolean,
        updateInterval: Long,
    ): String? = AngConfigManager.saveSubscriptionPreview(
        context = app,
        preview = preview,
        remarks = remarks,
        enabled = enabled,
        autoUpdate = autoUpdate,
        updateInterval = updateInterval,
    )

    override fun syncSubscriptions() {
        SubscriptionUpdater.sync(app)
    }

    override fun initAssets() {
        SettingsManager.initAssets(app, app.assets)
    }

    override fun showConnectedLiveAlert(profile: ProfileItem?, guid: String?) {
        val ctx = localizedContext
        val serverName = profile?.remarks?.takeIf { it.isNotBlank() }
            ?: ctx.getString(R.string.live_alert_server_fallback)
        val protocolLabel = profile?.configType?.toString().orEmpty()
        val modeLabel = NotificationHelper.resolveRunModeLabel(ctx)
        val endpoint = NotificationHelper.formatProfileEndpoint(profile)
        val detail = listOfNotNull(
            modeLabel.takeIf { it.isNotBlank() },
            endpoint.takeIf { it.isNotBlank() },
        ).joinToString(" • ")

        AppNotificationManager.showLiveAlert(
            eventKind = LiveAlertEventKind.CONNECTED,
            title = ctx.getString(R.string.live_alert_connected_title),
            subtitle = serverName,
            message = ctx.getString(R.string.live_notification_connected_text, serverName, modeLabel),
            badgeLabel = protocolLabel,
            endpointLabel = detail,
            statusChip = ctx.getString(R.string.live_alert_chip_live),
            isLivePulse = true,
            targetGuid = guid,
        )
    }

    override fun showDisconnectedLiveAlert(profile: ProfileItem?, guid: String?) {
        val ctx = localizedContext
        val serverName = profile?.remarks?.takeIf { it.isNotBlank() }
            ?: ctx.getString(R.string.live_alert_server_fallback)
        val protocolLabel = profile?.configType?.toString().orEmpty()
        val detail = ctx.getString(R.string.live_alert_disconnected_detail)

        AppNotificationManager.showLiveAlert(
            eventKind = LiveAlertEventKind.DISCONNECTED,
            title = ctx.getString(R.string.live_alert_disconnected_title),
            subtitle = serverName,
            message = ctx.getString(R.string.live_notification_disconnected_text, serverName),
            badgeLabel = protocolLabel,
            endpointLabel = detail,
            statusChip = ctx.getString(R.string.live_alert_chip_offline),
            isLivePulse = false,
            targetGuid = guid,
        )
    }

    override fun showServerAddedLiveAlert(
        title: String,
        serverName: String,
        protocolLabel: String,
        detailLine: String,
        targetGuid: String?,
    ) {
        val ctx = localizedContext
        AppNotificationManager.showLiveAlert(
            eventKind = LiveAlertEventKind.SERVER_ADDED,
            title = title,
            subtitle = serverName,
            message = title,
            badgeLabel = protocolLabel,
            endpointLabel = detailLine,
            statusChip = ctx.getString(R.string.live_alert_chip_new),
            isLivePulse = false,
            targetGuid = targetGuid,
        )
        NotificationHelper.postServerAddedLiveNotification(
            context = app,
            title = title,
            serverName = serverName,
            protocolBadge = protocolLabel,
            detailLine = detailLine,
        )
    }
}

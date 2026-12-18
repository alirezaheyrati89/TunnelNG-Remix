package com.v2ray.ang.handler

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import androidx.core.app.NotificationCompat
import com.v2ray.ang.AppConfig
import TNG.R
import com.v2ray.ang.core.CoreServiceManager
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.delay
import com.v2ray.ang.extension.toSpeedString
import com.v2ray.ang.helper.NotificationHelper
import com.v2ray.ang.ui.mobile.main.MainActivity
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.min

object NotificationManager {
    private const val NOTIFICATION_ID = 1
    private const val NOTIFICATION_PENDING_INTENT_CONTENT = 0
    private const val NOTIFICATION_PENDING_INTENT_STOP_V2RAY = 1
    private const val NOTIFICATION_PENDING_INTENT_RESTART_V2RAY = 2
    private const val NOTIFICATION_ICON_THRESHOLD = 3000
    private const val QUERY_INTERVAL_MS = 3000L

    internal data class TrafficRateSample(
        val downloadBytesPerSec: Long,
        val uploadBytesPerSec: Long,
        val proxyTotal: Long,
        val directTotal: Long,
        val notificationText: String,
    )

    private var lastQueryTime = 0L
    private var mBuilder: NotificationCompat.Builder? = null
    private var speedNotificationJob: Job? = null
    private var mNotificationManager: NotificationManager? = null
    private var statusLine: String? = null
    private var lastContentText: String? = null

    @Volatile
    private var lastDownloadBytesPerSec = 0L

    @Volatile
    private var lastUploadBytesPerSec = 0L

    private fun isSpeedDisplayEnabled(): Boolean =
        MmkvManager.decodeSettingsBool(AppConfig.PREF_SPEED_ENABLED, AppConfig.DEFAULT_SPEED_ENABLED)

    internal fun latestSpeedSnapshot(): Pair<Long, Long> =
        lastDownloadBytesPerSec to lastUploadBytesPerSec

    /**
     * Shows a line above the traffic text while the running profile cannot carry traffic yet;
     * pass null once it can. The Aether warm-up uses it, since Xray is up before the tunnel
     * behind it is.
     */
    fun setStatusLine(text: String?) {
        statusLine = text
        val builder = mBuilder ?: return
        val content = composeContentText()
        builder.setStyle(NotificationCompat.BigTextStyle().bigText(content))
        builder.setContentText(content)
        getNotificationManager()?.notify(NOTIFICATION_ID, builder.build())
    }

    private fun composeContentText(): String? =
        listOfNotNull(statusLine, lastContentText?.takeIf { it.isNotEmpty() })
            .joinToString("\n")
            .ifEmpty { null }

    /**
     * Starts the speed loop when connected: refreshes the notification if speed display is
     * enabled, and emits UI telemetry only while the app UI is actively foregrounded.
     */
    fun startSpeedNotification() {
        val speedEnabled = isSpeedDisplayEnabled()
        val uiForeground = CoreServiceManager.isUiForeground()
        if (!speedEnabled && !uiForeground) return
        if (speedNotificationJob != null || CoreServiceManager.isRunning() == false) return

        var lastZeroSpeed = false

        speedNotificationJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                lastZeroSpeed = updateSpeedNotificationOnce(lastZeroSpeed)
                delay(QUERY_INTERVAL_MS)
            }
        }
    }

    /**
     * Ensures the speed sampler matches current foreground / notification-speed state.
     */
    fun syncForegroundTelemetryLoop() {
        if (!CoreServiceManager.isRunning()) return
        if (CoreServiceManager.isUiForeground() || isSpeedDisplayEnabled()) {
            startSpeedNotification()
        } else {
            speedNotificationJob?.cancel()
            speedNotificationJob = null
        }
    }

    /**
     * Shows the notification.
     * @param currentConfig The current profile configuration.
     */
    fun showNotification(currentConfig: ProfileItem?) {
        val service = getService() ?: return

        // Reset last query time to avoid querying stats too soon after showing the notification
        lastQueryTime = System.currentTimeMillis()
        lastContentText = null
        lastDownloadBytesPerSec = 0L
        lastUploadBytesPerSec = 0L

        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        val startMainIntent = Intent(service, MainActivity::class.java)
        val contentPendingIntent = PendingIntent.getActivity(service, NOTIFICATION_PENDING_INTENT_CONTENT, startMainIntent, flags)

        val stopV2RayIntent = Intent(AppConfig.BROADCAST_ACTION_SERVICE)
        stopV2RayIntent.`package` = AppConfig.ANG_PACKAGE
        stopV2RayIntent.putExtra("key", AppConfig.MSG_STATE_STOP)
        val stopV2RayPendingIntent = PendingIntent.getBroadcast(service, NOTIFICATION_PENDING_INTENT_STOP_V2RAY, stopV2RayIntent, flags)

        val restartV2RayIntent = Intent(AppConfig.BROADCAST_ACTION_SERVICE)
        restartV2RayIntent.`package` = AppConfig.ANG_PACKAGE
        restartV2RayIntent.putExtra("key", AppConfig.MSG_STATE_RESTART)
        val restartV2RayPendingIntent = PendingIntent.getBroadcast(service, NOTIFICATION_PENDING_INTENT_RESTART_V2RAY, restartV2RayIntent, flags)

        val channelId = createNotificationChannel()

        mBuilder = NotificationCompat.Builder(service, channelId)
            .setSmallIcon(R.drawable.ic_stat_name)
            .setContentTitle(currentConfig?.remarks ?: service.getString(R.string.app_name))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                R.drawable.ic_delete_24dp,
                service.getString(R.string.notification_action_stop_v2ray),
                stopV2RayPendingIntent
            )
            .addAction(
                R.drawable.ic_restore_24dp,
                service.getString(R.string.title_service_restart),
                restartV2RayPendingIntent
            )

        //mBuilder?.setDefaults(NotificationCompat.FLAG_ONLY_ALERT_ONCE)

        service.startForeground(NOTIFICATION_ID, mBuilder?.build())
    }

    /**
     * Fulfills or refreshes the foreground-service contract before a start command can
     * return early. A duplicate startForegroundService call still requires the service
     * to enter foreground state promptly, even when the core is already running.
     */
    fun ensureForeground() {
        val service = getService() ?: return
        val notification = mBuilder?.build()
        if (notification == null) showNotification(null) else service.startForeground(NOTIFICATION_ID, notification)
    }

    /**
     * Cancels the notification. Leaving the foreground removes the notification a service holds
     * there, but the proxy-only and the root service tear down in onDestroy, when stopSelf() has
     * already taken them out of the foreground: whatever was posted since is an ordinary
     * notification, and it is cancelled by its id.
     */
    fun cancelNotification() {
        val service = getService() ?: return
        speedNotificationJob?.cancel()
        speedNotificationJob = null
        service.stopForeground(Service.STOP_FOREGROUND_REMOVE)
        getNotificationManager()?.cancel(NOTIFICATION_ID)

        mBuilder = null
        statusLine = null
        lastContentText = null
        lastDownloadBytesPerSec = 0L
        lastUploadBytesPerSec = 0L
        mNotificationManager = null
    }

    /**
     * Stops the speed notification.
     */
    fun stopSpeedNotification() {
        speedNotificationJob?.let {
            it.cancel()
            speedNotificationJob = null
            lastDownloadBytesPerSec = 0L
            lastUploadBytesPerSec = 0L
            if (isSpeedDisplayEnabled()) {
                updateNotification("", 0, 0)
            }
        }
    }

    /**
     * Creates the notification channel.
     * @return The channel ID.
     */
    private fun createNotificationChannel(): String {
        val channelId = AppConfig.RAY_NG_CHANNEL_ID
        val service = getService() ?: return channelId
        NotificationHelper.ensureNotificationChannel(
            context = service,
            channelId = channelId,
            channelNameRes = R.string.notification_channel_service,
            // Foreground-service notifications must remain visible; LOW is silent but valid.
            importance = NotificationManager.IMPORTANCE_LOW,
        ) {
            lightColor = Color.DKGRAY
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        return channelId
    }

    /**
     * Updates the notification with the given content text and traffic data.
     * @param contentText The content text.
     * @param proxyTraffic The proxy traffic.
     * @param directTraffic The direct traffic.
     */
    private fun updateNotification(contentText: String?, proxyTraffic: Long, directTraffic: Long) {
        // Taken once: the speed job runs on its own thread, and a stop clears the builder meanwhile.
        val builder = mBuilder ?: return
        if (proxyTraffic < NOTIFICATION_ICON_THRESHOLD && directTraffic < NOTIFICATION_ICON_THRESHOLD) {
            builder.setSmallIcon(R.drawable.ic_stat_name)
        } else if (proxyTraffic > directTraffic) {
            builder.setSmallIcon(R.drawable.ic_stat_proxy)
        } else {
            builder.setSmallIcon(R.drawable.ic_stat_direct)
        }
        lastContentText = contentText
        val content = composeContentText()
        builder.setStyle(NotificationCompat.BigTextStyle().bigText(content))
        builder.setContentText(content)
        getNotificationManager()?.notify(NOTIFICATION_ID, builder.build())
    }

    /**
     * Gets the notification manager.
     * @return The notification manager.
     */
    private fun getNotificationManager(): NotificationManager? {
        if (mNotificationManager == null) {
            val service = getService() ?: return null
            mNotificationManager = service.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        }
        return mNotificationManager
    }

    /**
     * Appends the speed string to the given text.
     * @param text The text to append to.
     * @param name The name of the tag.
     * @param up The uplink speed.
     * @param down The downlink speed.
     */
    private fun appendSpeedString(text: StringBuilder, name: String?, up: Double, down: Double) {
        var n = name ?: "no tag"
        n = n.take(min(n.length, 6))
        text.append(n)
        for (i in n.length..6 step 2) {
            text.append("\t")
        }
        text.append("•  ${up.toLong().toSpeedString()}↑  ${down.toLong().toSpeedString()}↓\n")
    }

    internal fun computeTrafficRateSample(
        stats: List<com.v2ray.ang.dto.OutboundTrafficStat>,
        elapsedMillis: Long,
    ): TrafficRateSample? {
        if (elapsedMillis < QUERY_INTERVAL_MS) return null
        val sinceLastQueryInSeconds = elapsedMillis / 1000.0

        var proxyUplink = 0L
        var proxyDownlink = 0L
        var directUplink = 0L
        var directDownlink = 0L

        stats.forEach { stat ->
            when {
                // PattNG: the Aether core's tunnel, the traffic of the outbound that dials it a second time.
                stat.tag == AppConfig.TAG_EXIT_NODE -> Unit

                stat.tag == AppConfig.TAG_DIRECT -> {
                    when (stat.direction) {
                        AppConfig.UPLINK -> directUplink += stat.value
                        AppConfig.DOWNLINK -> directDownlink += stat.value
                    }
                }

                // Accumulate stats for all proxy outbounds (including custom subscription tags)
                stat.tag != AppConfig.TAG_BLOCKED -> {
                    when (stat.direction) {
                        AppConfig.UPLINK -> proxyUplink += stat.value
                        AppConfig.DOWNLINK -> proxyDownlink += stat.value
                    }
                }
            }
        }

        val proxyTotal = proxyUplink + proxyDownlink
        val directTotal = directUplink + directDownlink
        val proxyUpBps = proxyUplink / sinceLastQueryInSeconds
        val proxyDownBps = proxyDownlink / sinceLastQueryInSeconds
        val directUpBps = directUplink / sinceLastQueryInSeconds
        val directDownBps = directDownlink / sinceLastQueryInSeconds

        val text = StringBuilder()
        appendSpeedString(text, AppConfig.TAG_PROXY, proxyUpBps, proxyDownBps)
        appendSpeedString(text, AppConfig.TAG_DIRECT, directUpBps, directDownBps)

        return TrafficRateSample(
            downloadBytesPerSec = (proxyDownBps + directDownBps).toLong().coerceAtLeast(0L),
            uploadBytesPerSec = (proxyUpBps + directUpBps).toLong().coerceAtLeast(0L),
            proxyTotal = proxyTotal,
            directTotal = directTotal,
            notificationText = text.toString(),
        )
    }

    /**
     * Updates the speed notification once.
     * Queries traffic stats, separates proxy and direct, updates the notification (if enabled),
     * and notifies foreground UI telemetry when the app UI is active.
     */
    private fun updateSpeedNotificationOnce(lastZeroSpeed: Boolean): Boolean {
        val queryTime = System.currentTimeMillis()
        val sinceLastQueryIn = (queryTime - lastQueryTime)

        val sample = if (sinceLastQueryIn >= QUERY_INTERVAL_MS) {
            computeTrafficRateSample(CoreServiceManager.queryAllOutboundTrafficStats(), sinceLastQueryIn)
        } else {
            LogUtil.w(AppConfig.TAG, "Query interval too short: ${sinceLastQueryIn}ms, skipping")
            null
        }
        if (sample == null) {
            lastQueryTime = queryTime
            return lastZeroSpeed
        }

        lastDownloadBytesPerSec = sample.downloadBytesPerSec
        lastUploadBytesPerSec = sample.uploadBytesPerSec

        val zeroSpeed = sample.proxyTotal + sample.directTotal == 0L
        if (isSpeedDisplayEnabled() && (!zeroSpeed || !lastZeroSpeed)) {
            updateNotification(sample.notificationText, sample.proxyTotal, sample.directTotal)
        }
        if (CoreServiceManager.isUiForeground()) {
            CoreServiceManager.onTrafficSpeedSampled(sample.downloadBytesPerSec, sample.uploadBytesPerSec)
        }
        lastQueryTime = queryTime
        return zeroSpeed
    }

    /**
     * Gets the service instance.
     * @return The service instance.
     */
    private fun getService(): Service? {
        return CoreServiceManager.serviceControl?.get()?.getService()
    }
}

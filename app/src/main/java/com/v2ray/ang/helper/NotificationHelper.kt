package com.v2ray.ang.helper

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import TNG.R
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.NotificationChannelType
import com.v2ray.ang.handler.AppLocaleManager
import com.v2ray.ang.handler.LiveAlertEventKind
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.ui.mobile.main.MainActivity
import com.v2ray.ang.util.LogUtil

/**
 * Unified notification helper for different notification channels.
 * Supports regular notifications, custom live event notifications, and foreground service notifications.
 */
object NotificationHelper {

    private const val LIVE_CONTENT_REQUEST_CODE = 1401
    private const val LIVE_STOP_REQUEST_CODE = 1402
    private const val LIVE_SERVER_CONTENT_REQUEST_CODE = 1501

    // Cached instances for performance
    private var cachedNotificationManager: NotificationManager? = null
    private val builderCache = mutableMapOf<Int, NotificationCompat.Builder>()

    /**
     * Notify with a regular notification (non-foreground).
     */
    fun notify(
        channelType: NotificationChannelType,
        context: Context,
        title: String,
        content: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannelCreated(channelType, context)
        val notificationManager = getNotificationManager(context)
        val builder = buildNotificationBuilder(channelType, context, title, content)
        try {
            notificationManager.notify(channelType.notificationId, builder.build())
        } catch (e: SecurityException) {
            LogUtil.w(AppConfig.TAG, "Notification permission denied for ${channelType.channelId}", e)
        }
    }

    /**
     * Posts a custom-card live system notification when a tunnel connects.
     */
    fun postConnectedLiveNotification(
        context: Context,
        profile: ProfileItem?,
    ) {
        val localized = AppLocaleManager.localizedContext(context)
        val serverName = profile?.remarks?.takeIf { it.isNotBlank() }
            ?: localized.getString(R.string.live_alert_server_fallback)
        val protocolLabel = profile?.configType?.toString().orEmpty()
        val modeLabel = resolveRunModeLabel(localized)
        val endpoint = formatProfileEndpoint(profile)
        val detailLine = listOfNotNull(
            modeLabel.takeIf { it.isNotBlank() },
            endpoint.takeIf { it.isNotBlank() },
        ).joinToString(" • ")

        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val stopIntent = Intent(AppConfig.BROADCAST_ACTION_SERVICE).apply {
            `package` = AppConfig.ANG_PACKAGE
            putExtra("key", AppConfig.MSG_STATE_STOP)
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            LIVE_STOP_REQUEST_CODE,
            stopIntent,
            flags,
        )
        val stopAction = NotificationCompat.Action.Builder(
            R.drawable.ic_stop_24dp,
            localized.getString(R.string.notification_action_stop_v2ray),
            stopPendingIntent,
        ).build()

        postLiveEventNotification(
            context = context,
            channelType = NotificationChannelType.LIVE_ALERT,
            eventKind = LiveAlertEventKind.CONNECTED,
            title = localized.getString(R.string.live_alert_connected_title),
            statusChip = localized.getString(R.string.live_alert_chip_live),
            serverName = serverName,
            protocolBadge = protocolLabel,
            detailLine = detailLine,
            fallbackText = localized.getString(R.string.live_notification_connected_text, serverName, modeLabel),
            autoCancel = false,
            action = stopAction,
            requestCode = LIVE_CONTENT_REQUEST_CODE,
        )
    }

    /**
     * Posts a custom-card live system notification when a tunnel disconnects.
     */
    fun postDisconnectedLiveNotification(
        context: Context,
        profile: ProfileItem?,
    ) {
        val localized = AppLocaleManager.localizedContext(context)
        val serverName = profile?.remarks?.takeIf { it.isNotBlank() }
            ?: localized.getString(R.string.live_alert_server_fallback)
        val protocolLabel = profile?.configType?.toString().orEmpty()
        val detailLine = localized.getString(R.string.live_alert_disconnected_detail)

        postLiveEventNotification(
            context = context,
            channelType = NotificationChannelType.LIVE_ALERT,
            eventKind = LiveAlertEventKind.DISCONNECTED,
            title = localized.getString(R.string.live_alert_disconnected_title),
            statusChip = localized.getString(R.string.live_alert_chip_offline),
            serverName = serverName,
            protocolBadge = protocolLabel,
            detailLine = detailLine,
            fallbackText = localized.getString(R.string.live_notification_disconnected_text, serverName),
            autoCancel = true,
            action = null,
            requestCode = LIVE_CONTENT_REQUEST_CODE,
        )
    }

    /**
     * Posts a custom-card live system notification when new server(s) or a subscription are added.
     */
    fun postServerAddedLiveNotification(
        context: Context,
        title: String,
        serverName: String,
        protocolBadge: String,
        detailLine: String,
    ) {
        val localized = AppLocaleManager.localizedContext(context)
        val statusChip = localized.getString(R.string.live_alert_chip_new)
        val fallback = if (protocolBadge.isNotBlank()) {
            localized.getString(R.string.live_notification_server_added_text, serverName, protocolBadge)
        } else {
            serverName
        }

        postLiveEventNotification(
            context = context,
            channelType = NotificationChannelType.LIVE_SERVER_ALERT,
            eventKind = LiveAlertEventKind.SERVER_ADDED,
            title = title,
            statusChip = statusChip,
            serverName = serverName,
            protocolBadge = protocolBadge,
            detailLine = detailLine,
            fallbackText = fallback,
            autoCancel = true,
            action = null,
            requestCode = LIVE_SERVER_CONTENT_REQUEST_CODE,
        )
    }

    private fun postLiveEventNotification(
        context: Context,
        channelType: NotificationChannelType,
        eventKind: LiveAlertEventKind,
        title: String,
        statusChip: String,
        serverName: String,
        protocolBadge: String,
        detailLine: String,
        fallbackText: String,
        autoCancel: Boolean,
        action: NotificationCompat.Action?,
        requestCode: Int,
    ) {
        if (!canPostNotifications(context)) return
        ensureChannelCreated(channelType, context)

        @DrawableRes val railRes: Int
        @DrawableRes val pillRes: Int
        val accentColorRes: Int
        when (eventKind) {
            LiveAlertEventKind.CONNECTED -> {
                railRes = R.drawable.bg_live_notif_rail_connected
                pillRes = R.drawable.bg_live_notif_pill_connected
                accentColorRes = R.color.live_notif_connected_accent
            }
            LiveAlertEventKind.DISCONNECTED -> {
                railRes = R.drawable.bg_live_notif_rail_disconnected
                pillRes = R.drawable.bg_live_notif_pill_disconnected
                accentColorRes = R.color.live_notif_disconnected_accent
            }
            LiveAlertEventKind.SERVER_ADDED,
            LiveAlertEventKind.GENERAL -> {
                railRes = R.drawable.bg_live_notif_rail_added
                pillRes = R.drawable.bg_live_notif_pill_added
                accentColorRes = R.color.live_notif_added_accent
            }
        }

        val collapsedSubtitle = listOfNotNull(
            serverName.takeIf { it.isNotBlank() },
            protocolBadge.takeIf { it.isNotBlank() },
            detailLine.takeIf { it.isNotBlank() },
        ).joinToString(" • ")

        val collapsedViews = RemoteViews(context.packageName, R.layout.notification_live_alert).apply {
            setImageViewResource(R.id.notif_accent_rail, railRes)
            setInt(R.id.notif_status_chip, "setBackgroundResource", pillRes)
            setTextViewText(R.id.notif_title, title)
            setTextViewText(R.id.notif_status_chip, statusChip)
            setTextViewText(R.id.notif_subtitle, collapsedSubtitle)
        }

        val expandedViews = RemoteViews(context.packageName, R.layout.notification_live_alert_expanded).apply {
            setImageViewResource(R.id.notif_accent_rail, railRes)
            setInt(R.id.notif_status_chip, "setBackgroundResource", pillRes)
            setTextViewText(R.id.notif_title, title)
            setTextViewText(R.id.notif_status_chip, statusChip)
            setTextViewText(R.id.notif_server_name, serverName)
            setTextViewText(R.id.notif_protocol_badge, protocolBadge)
            setTextViewText(R.id.notif_detail_line, detailLine.ifBlank { fallbackText })
        }

        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentIntent = PendingIntent.getActivity(context, requestCode, launchIntent, flags)

        val builder = NotificationCompat.Builder(context, channelType.channelId)
            .setSmallIcon(R.drawable.ic_stat_name)
            .setContentTitle(title)
            .setContentText(fallbackText)
            .setCustomContentView(collapsedViews)
            .setCustomBigContentView(expandedViews)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setColor(ContextCompat.getColor(context, accentColorRes))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(autoCancel)
            .setOnlyAlertOnce(false)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setContentIntent(contentIntent)
            .apply { action?.let(::addAction) }

        try {
            getNotificationManager(context).notify(channelType.notificationId, builder.build())
        } catch (e: SecurityException) {
            LogUtil.w(AppConfig.TAG, "Failed to post live notification", e)
        }
    }

    internal fun resolveRunModeLabel(context: Context): String = when {
        SettingsManager.isRootMode() -> context.getString(R.string.live_alert_mode_root)
        SettingsManager.isVpnMode() -> context.getString(R.string.live_alert_mode_vpn)
        else -> context.getString(R.string.live_alert_mode_proxy)
    }

    internal fun formatProfileEndpoint(profile: ProfileItem?): String {
        if (profile == null) return ""
        val desc = profile.description?.trim().orEmpty()
        if (desc.isNotEmpty()) return desc
        val server = profile.server?.trim().orEmpty()
        val port = profile.serverPort?.trim().orEmpty()
        return when {
            server.isNotEmpty() && port.isNotEmpty() -> "$server:$port"
            server.isNotEmpty() -> server
            else -> ""
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return true
    }

    /**
     * Update an existing notification's content.
     */
    fun updateNotification(
        channelType: NotificationChannelType,
        context: Context,
        title: String,
        content: String
    ) {
        if (!canPostNotifications(context)) return
        val notificationManager = getNotificationManager(context)

        val builder = builderCache.getOrPut(channelType.notificationId) {
            buildNotificationBuilder(channelType, context, title, content)
        }

        builder.setContentText(content)
        try {
            notificationManager.notify(channelType.notificationId, builder.build())
        } catch (e: SecurityException) {
            LogUtil.w(AppConfig.TAG, "Notification permission denied for ${channelType.channelId}", e)
        }
    }

    /**
     * Start a foreground service with a notification.
     */
    fun startForeground(
        service: Service,
        channelType: NotificationChannelType,
        title: String,
        content: String,
        action: NotificationCompat.Action? = null
    ) {
        ensureChannelCreated(channelType, service)
        val builder = buildNotificationBuilder(channelType, service, title, content, action)
        builderCache[channelType.notificationId] = builder
        service.startForeground(channelType.notificationId, builder.build())
    }

    /**
     * Stop the foreground notification for a service.
     */
    fun stopForeground(service: Service) {
        service.stopForeground(Service.STOP_FOREGROUND_REMOVE)
    }

    /**
     * Cancel a notification and clean up cached builder.
     */
    fun cancel(
        channelType: NotificationChannelType,
        context: Context
    ) {
        getNotificationManager(context).cancel(channelType.notificationId)
        builderCache.remove(channelType.notificationId)
    }

    // ====== Private helper methods ======

    private fun getNotificationManager(context: Context): NotificationManager {
        if (cachedNotificationManager == null) {
            cachedNotificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        }
        return cachedNotificationManager!!
    }

    private fun ensureChannelCreated(channelType: NotificationChannelType, context: Context) =
        ensureNotificationChannel(
            context = context,
            channelId = channelType.channelId,
            channelNameRes = channelType.channelNameRes,
            importance = channelType.importance,
        )

    /**
     * Creates a channel or updates only its localized name.
     */
    internal fun ensureNotificationChannel(
        context: Context,
        channelId: String,
        @StringRes channelNameRes: Int,
        importance: Int,
        configureNewChannel: NotificationChannel.() -> Unit = {},
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val localizedName = AppLocaleManager.localizedContext(context).getString(channelNameRes)
        val existingChannel = notificationManager.getNotificationChannel(channelId)
        if (existingChannel == null) {
            NotificationChannel(channelId, localizedName, importance)
                .apply {
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                    configureNewChannel()
                }
                .also(notificationManager::createNotificationChannel)
        } else if (existingChannel.name.toString() != localizedName) {
            existingChannel.name = localizedName
            notificationManager.createNotificationChannel(existingChannel)
        }
    }

    private fun buildNotificationBuilder(
        channelType: NotificationChannelType,
        context: Context,
        title: String,
        content: String,
        action: NotificationCompat.Action? = null
    ): NotificationCompat.Builder {
        val channelId = channelType.channelId

        val displayTitle = title.ifEmpty { context.getString(R.string.app_name) }
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_name)
            .setContentTitle(displayTitle)
            .setContentText(content)
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .apply { action?.let(::addAction) }
    }
}

package com.v2ray.ang.enums

import android.app.NotificationManager
import androidx.annotation.StringRes
import TNG.R

/**
 * Enum defining different notification channels.
 * Each channel has a unique channelId, notificationId, and display name.
 */
enum class NotificationChannelType(
    val channelId: String,
    @StringRes val channelNameRes: Int,
    val notificationId: Int,
    val importance: Int = NotificationManager.IMPORTANCE_LOW,
) {
    SUBSCRIPTION_UPDATE(
        channelId = "subscription_update_channel",
        channelNameRes = R.string.notification_channel_subscription_updates,
        notificationId = 13,
        importance = NotificationManager.IMPORTANCE_LOW,
    ),
    CORE_TEST(
        channelId = "core_test_channel",
        channelNameRes = R.string.notification_channel_connection_checks,
        notificationId = 12,
        importance = NotificationManager.IMPORTANCE_LOW,
    ),
    LIVE_ALERT(
        channelId = "live_alert_channel",
        channelNameRes = R.string.notification_channel_live_alerts,
        notificationId = 14,
        importance = NotificationManager.IMPORTANCE_HIGH,
    ),
    LIVE_SERVER_ALERT(
        channelId = "live_alert_channel",
        channelNameRes = R.string.notification_channel_live_alerts,
        notificationId = 15,
        importance = NotificationManager.IMPORTANCE_HIGH,
    ),
}

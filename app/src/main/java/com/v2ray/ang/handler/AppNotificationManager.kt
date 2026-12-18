package com.v2ray.ang.handler

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import java.util.concurrent.atomic.AtomicLong

enum class AppNotificationType {
    NORMAL, SUCCESS, ERROR, INFO
}

enum class LiveAlertEventKind {
    GENERAL,
    CONNECTED,
    DISCONNECTED,
    SERVER_ADDED,
}

/**
 * Calculates display duration based on text length.
 * Base 1500ms + 30ms per character, min 2000ms (2.0s), max 5000ms (5.0s).
 */
fun calculateNotificationDuration(message: CharSequence): Long {
    val length = message.length
    val calculated = 1500L + (length * 30L)
    return calculated.coerceIn(2000L, 5000L)
}

data class AppNotificationData(
    val id: Long = nextAlertId(),
    val message: CharSequence,
    val type: AppNotificationType = AppNotificationType.NORMAL,
    val durationMs: Long = calculateNotificationDuration(message),
    val eventKind: LiveAlertEventKind = LiveAlertEventKind.GENERAL,
    val title: String = "",
    val subtitle: String = "",
    val badgeLabel: String = "",
    val endpointLabel: String = "",
    val statusChip: String = "",
    val isLivePulse: Boolean = false,
    val targetGuid: String? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
) {
    companion object {
        private val idGenerator = AtomicLong(1L)
        fun nextAlertId(): Long = idGenerator.getAndIncrement()
    }
}

object AppNotificationManager {
    private val _notifications = Channel<AppNotificationData>(
        capacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val notifications = _notifications.receiveAsFlow()

    fun show(
        message: CharSequence,
        type: AppNotificationType = AppNotificationType.NORMAL,
        durationMs: Long = calculateNotificationDuration(message)
    ) {
        _notifications.trySend(
            AppNotificationData(
                message = message,
                type = type,
                durationMs = durationMs
            )
        )
    }

    fun showLiveAlert(
        eventKind: LiveAlertEventKind,
        title: String,
        subtitle: String,
        message: CharSequence = subtitle,
        badgeLabel: String = "",
        endpointLabel: String = "",
        statusChip: String = "",
        isLivePulse: Boolean = eventKind == LiveAlertEventKind.CONNECTED,
        targetGuid: String? = null,
        type: AppNotificationType = when (eventKind) {
            LiveAlertEventKind.CONNECTED -> AppNotificationType.SUCCESS
            LiveAlertEventKind.DISCONNECTED -> AppNotificationType.NORMAL
            LiveAlertEventKind.SERVER_ADDED -> AppNotificationType.INFO
            LiveAlertEventKind.GENERAL -> AppNotificationType.NORMAL
        },
        durationMs: Long = 4500L,
    ) {
        _notifications.trySend(
            AppNotificationData(
                message = message,
                type = type,
                durationMs = durationMs,
                eventKind = eventKind,
                title = title,
                subtitle = subtitle,
                badgeLabel = badgeLabel,
                endpointLabel = endpointLabel,
                statusChip = statusChip,
                isLivePulse = isLivePulse,
                targetGuid = targetGuid,
            )
        )
    }
}

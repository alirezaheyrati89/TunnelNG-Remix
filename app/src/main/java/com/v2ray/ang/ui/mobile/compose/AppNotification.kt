package com.v2ray.ang.ui.mobile.compose

import TNG.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.v2ray.ang.extension.delay
import com.v2ray.ang.handler.AppNotificationData
import com.v2ray.ang.handler.AppNotificationManager
import com.v2ray.ang.handler.AppNotificationType
import com.v2ray.ang.handler.LiveAlertEventKind

val LocalAppNotification = staticCompositionLocalOf<AppNotificationManager> {
    AppNotificationManager
}

private const val MaxNotificationQueueSize = 8
private const val InterNotificationDelayMs = 200L

@Composable
fun AppNotificationBridge() {
    val lifecycleOwner = LocalLifecycleOwner.current
    val queue = remember { mutableStateListOf<AppNotificationData>() }
    var currentData by remember { mutableStateOf<AppNotificationData?>(null) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            AppNotificationManager.notifications.collect { data ->
                if (data.eventKind != LiveAlertEventKind.GENERAL) {
                    // Live event cards surface immediately rather than waiting behind stale toasts.
                    queue.removeAll { it.eventKind == LiveAlertEventKind.GENERAL }
                    currentData = data
                } else {
                    if (queue.size >= MaxNotificationQueueSize) {
                        queue.removeAt(0)
                    }
                    queue.add(data)
                }
            }
        }
    }

    LaunchedEffect(queue.size, currentData) {
        if (currentData == null && queue.isNotEmpty()) {
            currentData = queue.removeAt(0)
        }
    }

    LaunchedEffect(currentData?.id) {
        val active = currentData ?: return@LaunchedEffect
        delay(active.durationMs)
        if (currentData?.id == active.id) {
            currentData = null
            delay(InterNotificationDelayMs)
        }
    }

    AppNotificationHost(
        data = currentData,
        onDismiss = { currentData = null }
    )
}

private val LiveAlertTopOffset = 10.dp
private val NotificationBottomOffset = 80.dp

// Notification Colors
private val notificationNormalBgLight = Color(0xD9353A3E)
private val notificationNormalBgDark = Color(0xD94A4F54)
private val notificationSuccessBg = Color(0xD9388E3C)
private val notificationErrorBg = Color(0xD9D50000)
private val notificationInfoBg = Color(0xD93F51B5)

@Composable
fun AppNotificationHost(
    data: AppNotificationData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxNotificationCardHeight = screenHeight * 0.6f
    val maxTextScrollHeight = screenHeight * 0.5f
    val density = LocalDensity.current
    val statusBarHeight = with(density) {
        WindowInsets.statusBars.getTop(this).toDp()
    }
    val navigationBarHeight = with(density) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }

    val isRichLiveAlert = data != null && data.eventKind != LiveAlertEventKind.GENERAL
    val alignment = if (isRichLiveAlert) Alignment.TopCenter else Alignment.BottomCenter
    val containerPadding = if (isRichLiveAlert) {
        Modifier.padding(top = LiveAlertTopOffset + statusBarHeight)
    } else {
        Modifier.padding(bottom = NotificationBottomOffset + navigationBarHeight)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(999f)
            .then(containerPadding),
        contentAlignment = alignment
    ) {
        AnimatedVisibility(
            visible = data != null,
            enter = if (isRichLiveAlert) {
                slideInVertically(
                    animationSpec = ExpressiveMotionSpecs.fastSpatial(),
                    initialOffsetY = { -it }
                ) + fadeIn(animationSpec = ExpressiveMotionSpecs.fastEffects())
            } else {
                slideInVertically(initialOffsetY = { it }) + fadeIn()
            },
            exit = if (isRichLiveAlert) {
                slideOutVertically(
                    animationSpec = ExpressiveMotionSpecs.fastSpatial(),
                    targetOffsetY = { -it }
                ) + fadeOut(animationSpec = ExpressiveMotionSpecs.fastEffects())
            } else {
                slideOutVertically(targetOffsetY = { it }) + fadeOut()
            }
        ) {
            if (data != null) {
                if (data.eventKind != LiveAlertEventKind.GENERAL) {
                    LiveAlertCard(
                        data = data,
                        onDismiss = onDismiss,
                    )
                } else {
                    val isDark = LocalDarkTheme.current
                    val bgColor = when (data.type) {
                        AppNotificationType.NORMAL -> if (isDark) notificationNormalBgDark else notificationNormalBgLight
                        AppNotificationType.SUCCESS -> notificationSuccessBg
                        AppNotificationType.ERROR -> notificationErrorBg
                        AppNotificationType.INFO -> notificationInfoBg
                    }

                    val textScrollState = rememberScrollState()
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .widthIn(max = 420.dp)
                            .heightIn(max = maxNotificationCardHeight)
                            .testTag("toast_notification_card")
                            .clickable { onDismiss() },
                        shape = RoundedCornerShape(20.dp),
                        color = bgColor,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 18.dp, top = 8.dp, end = 6.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(max = maxTextScrollHeight)
                                    .padding(vertical = 4.dp)
                                    .verticalScroll(textScrollState)
                            ) {
                                Text(
                                    text = data.message.toString(),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        lineHeight = 19.sp
                                    ),
                                    color = Color.White,
                                    maxLines = 50,
                                    overflow = TextOverflow.Clip
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("toast_dismiss_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.acc_dismiss_live_alert),
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

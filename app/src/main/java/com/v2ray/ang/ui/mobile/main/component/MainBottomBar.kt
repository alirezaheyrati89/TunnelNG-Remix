package com.v2ray.ang.ui.mobile.main.component

import TNG.R
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.dto.LiveVpnTelemetry
import com.v2ray.ang.extension.toSpeedString
import com.v2ray.ang.ui.mobile.compose.BackdropBlurSource
import com.v2ray.ang.ui.mobile.compose.ExpressiveMotionSpecs
import com.v2ray.ang.ui.mobile.compose.colorConfigType
import com.v2ray.ang.ui.mobile.compose.colorFabInactiveDark
import com.v2ray.ang.ui.mobile.compose.colorFabInactiveLight
import com.v2ray.ang.ui.mobile.compose.tactileClick
import com.v2ray.ang.ui.mobile.compose.translucentBlurredOverlay
import com.v2ray.ang.ui.mobile.main.MainAction
import kotlinx.coroutines.launch

private val PILL_HEIGHT = 48.dp
private val BAR_MAX_WIDTH = 480.dp
private const val TEXT_MAX_SP = 14f
private const val TEXT_MIN_SP = 10f
private const val TEXT_LINE_HEIGHT_FACTOR = 1.3f

private val ConnectGreenColor = Color(0xFF2E7D32)
private val ConnectFailedRedColor = Color(0xFFD32F2F)
private val LivePingHighOrangeColor = Color(0xFFEF6C00)

private enum class ConnectButtonVisualState {
    CONNECT,
    CONNECTED,
    FAILED,
}

/**
 * Connection status bar: a rounded track with the live telemetry / status message and the pill
 * connect button.
 *
 * The pill button always sits on the physical right edge, in left-to-right and right-to-left
 * languages alike, and never moves horizontally off the edge. Tapping the track tests the current
 * server. On wide screens the bar is capped at [BAR_MAX_WIDTH] and centered.
 */
@Composable
fun MainBottomBar(
    displayText: String,
    isRunning: Boolean,
    connectionFailed: Boolean = false,
    liveTelemetry: LiveVpnTelemetry? = null,
    isDarkTheme: Boolean,
    onAction: (MainAction) -> Unit,
    modifier: Modifier = Modifier,
    backdropSource: BackdropBlurSource? = null,
) {
    val scope = rememberCoroutineScope()
    val rotationAnim = remember { Animatable(0f) }
    val stopPulseAnim = remember { Animatable(1f) }
    val textLayoutDirection = LocalLayoutDirection.current

    LaunchedEffect(isRunning, connectionFailed) {
        if (!isRunning) {
            rotationAnim.snapTo(0f)
        }
    }

    val buttonState = when {
        connectionFailed -> ConnectButtonVisualState.FAILED
        isRunning -> ConnectButtonVisualState.CONNECTED
        else -> ConnectButtonVisualState.CONNECT
    }

    val targetContainerColor = when (buttonState) {
        ConnectButtonVisualState.FAILED -> ConnectFailedRedColor
        ConnectButtonVisualState.CONNECTED -> ConnectGreenColor
        ConnectButtonVisualState.CONNECT ->
            if (isDarkTheme) colorFabInactiveDark else colorFabInactiveLight
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = ExpressiveMotionSpecs.fastEffects(),
        label = "connectPillContainerColor",
    )

    val twoLinesHeight = with(LocalDensity.current) {
        (TEXT_MAX_SP * TEXT_LINE_HEIGHT_FACTOR * 2).sp.toDp()
    }
    val trackHeight = maxOf(PILL_HEIGHT + 12.dp, twoLinesHeight + 20.dp)
    val knobInset = (trackHeight - PILL_HEIGHT) / 2
    val showTelemetry = isRunning && liveTelemetry != null

    Box(
        modifier = modifier
            .widthIn(max = BAR_MAX_WIDTH)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .tactileClick(pressedScale = 0.975f, overshootScale = 1.0f)
                        .translucentBlurredOverlay(
                            backdropSource = backdropSource,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            shape = CircleShape,
                        )
                        .clickable(onClick = { onAction(MainAction.TestCurrentServer) })
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = if (showTelemetry) 16.dp else 20.dp, end = knobInset),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides textLayoutDirection) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (showTelemetry) {
                                LiveTelemetryContent(telemetry = liveTelemetry)
                            } else {
                                var fontSizeSp by remember(displayText) { mutableFloatStateOf(TEXT_MAX_SP) }
                                Text(
                                    text = displayText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * TEXT_LINE_HEIGHT_FACTOR).sp,
                                        lineHeightStyle = LineHeightStyle(
                                            alignment = LineHeightStyle.Alignment.Center,
                                            trim = LineHeightStyle.Trim.None
                                        )
                                    ),
                                    textAlign = TextAlign.Start,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { layout ->
                                        if (layout.hasVisualOverflow && fontSizeSp > TEXT_MIN_SP) {
                                            fontSizeSp = (fontSizeSp - 1f).coerceAtLeast(TEXT_MIN_SP)
                                        }
                                    },
                                    modifier = Modifier.semantics { contentDescription = displayText }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (!isRunning) {
                                scope.launch {
                                    rotationAnim.animateTo(
                                        targetValue = 720f,
                                        animationSpec = tween(durationMillis = 3000)
                                    )
                                }
                            } else {
                                scope.launch {
                                    stopPulseAnim.animateTo(0.80f, tween(90))
                                    stopPulseAnim.animateTo(
                                        1f,
                                        spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
                                    )
                                }
                            }
                            onAction(MainAction.ToggleService)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = containerColor,
                            contentColor = Color.White,
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 4.dp,
                            pressedElevation = 6.dp,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(PILL_HEIGHT)
                            .testTag("connect_vpn_button")
                            .tactileClick(pressedScale = 0.965f, overshootScale = 1.0f),
                    ) {
                        val iconRes = when (buttonState) {
                            ConnectButtonVisualState.FAILED -> R.drawable.ic_error_exclamation_24dp
                            ConnectButtonVisualState.CONNECTED -> R.drawable.ic_stop_24dp
                            ConnectButtonVisualState.CONNECT -> R.drawable.ic_play_24dp
                        }
                        val accDescRes = when (buttonState) {
                            ConnectButtonVisualState.FAILED -> R.string.acc_failure
                            ConnectButtonVisualState.CONNECTED -> R.string.acc_stop
                            ConnectButtonVisualState.CONNECT -> R.string.acc_start
                        }
                        val labelRes = when (buttonState) {
                            ConnectButtonVisualState.FAILED -> R.string.action_failed
                            ConnectButtonVisualState.CONNECTED -> R.string.action_disconnect
                            ConnectButtonVisualState.CONNECT -> R.string.action_connect
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = stringResource(accDescRes),
                                tint = Color.White,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        if (buttonState == ConnectButtonVisualState.FAILED) {
                                            rotationZ = 0f
                                            scaleX = 1f
                                            scaleY = 1f
                                        } else {
                                            rotationZ = rotationAnim.value
                                            scaleX = stopPulseAnim.value
                                            scaleY = stopPulseAnim.value
                                        }
                                    }
                            )

                            AnimatedContent(
                                targetState = labelRes,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(220)) togetherWith
                                        fadeOut(animationSpec = tween(180))
                                },
                                label = "connectPillTextFade",
                            ) { targetLabelRes ->
                                Text(
                                    text = stringResource(targetLabelRes),
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTelemetryContent(
    telemetry: LiveVpnTelemetry,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val downSpeedText = remember(telemetry.downloadBytesPerSec) {
        telemetry.downloadBytesPerSec.coerceAtLeast(0L).toSpeedString()
    }
    val upSpeedText = remember(telemetry.uploadBytesPerSec) {
        telemetry.uploadBytesPerSec.coerceAtLeast(0L).toSpeedString()
    }
    val pingText = when (telemetry.pingMillis) {
        0L -> stringResource(R.string.live_ping_pending)
        else -> stringResource(R.string.server_test_delay_value, telemetry.pingMillis)
    }
    val pingBgColor = when {
        telemetry.pingMillis == 0L -> colors.surfaceContainerHighest
        telemetry.pingMillis < 0L -> ConnectFailedRedColor
        telemetry.pingMillis <= 200L -> ConnectGreenColor
        else -> LivePingHighOrangeColor
    }
    val pingContentColor = if (telemetry.pingMillis == 0L) colors.onSurfaceVariant else Color.White

    val downAcc = stringResource(R.string.acc_download_speed, downSpeedText)
    val upAcc = stringResource(R.string.acc_upload_speed, upSpeedText)
    val pingAcc = stringResource(R.string.acc_live_ping, pingText)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bottom_bar_live_telemetry"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .testTag("bottom_bar_download_speed")
                    .semantics(mergeDescendants = true) { contentDescription = downAcc },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_download_speed_24dp),
                    contentDescription = null,
                    tint = colors.tertiary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = downSpeedText,
                    style = LocalTextStyle.current.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .testTag("bottom_bar_upload_speed")
                    .semantics(mergeDescendants = true) { contentDescription = upAcc },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_upload_speed_24dp),
                    contentDescription = null,
                    tint = colorConfigType,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = upSpeedText,
                    style = LocalTextStyle.current.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .testTag("bottom_bar_live_ping")
                .clip(CircleShape)
                .background(pingBgColor)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .semantics(mergeDescendants = true) { contentDescription = pingAcc },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ping_all_24dp),
                contentDescription = null,
                tint = pingContentColor,
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = pingText,
                style = LocalTextStyle.current.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = pingContentColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

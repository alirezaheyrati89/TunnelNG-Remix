package com.v2ray.ang.ui.mobile.compose

import TNG.R
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.handler.AppNotificationData
import com.v2ray.ang.handler.LiveAlertEventKind

private data class LiveAlertPalette(
    val accent: Color,
    val badgeBg: Color,
    val chipBg: Color,
    val chipText: Color,
    val cardBorder: Color,
    val innerCartBg: Color,
    val innerCartBorder: Color,
    val iconRes: Int,
)

@Composable
private fun rememberLiveAlertPalette(
    eventKind: LiveAlertEventKind,
    isDark: Boolean,
): LiveAlertPalette {
    val scheme = MaterialTheme.colorScheme
    return when (eventKind) {
        LiveAlertEventKind.CONNECTED -> LiveAlertPalette(
            accent = if (isDark) Color(0xFF4CAF50) else Color(0xFF2E7D32),
            badgeBg = if (isDark) Color(0xFF1B3A22) else Color(0xFFE6F4EA),
            chipBg = if (isDark) Color(0xFF2E7D32) else Color(0xFF2E7D32),
            chipText = Color.White,
            cardBorder = if (isDark) Color(0xFF2E7D32).copy(alpha = 0.55f) else Color(0xFF2E7D32).copy(alpha = 0.35f),
            innerCartBg = if (isDark) Color(0xFF1B241E) else Color(0xFFF3FAF5),
            innerCartBorder = if (isDark) Color(0xFF2F4A36) else Color(0xFFCDE9D4),
            iconRes = R.drawable.ic_play_24dp,
        )

        LiveAlertEventKind.DISCONNECTED -> LiveAlertPalette(
            accent = if (isDark) Color(0xFFFF8A65) else Color(0xFFD84315),
            badgeBg = if (isDark) Color(0xFF3A241E) else Color(0xFFFBE9E7),
            chipBg = if (isDark) Color(0xFF4E342E) else Color(0xFFEFEBE9),
            chipText = if (isDark) Color(0xFFFFCCBC) else Color(0xFFBF360C),
            cardBorder = if (isDark) Color(0xFFFF8A65).copy(alpha = 0.45f) else Color(0xFFD84315).copy(alpha = 0.30f),
            innerCartBg = if (isDark) Color(0xFF251F1E) else Color(0xFFFAF5F4),
            innerCartBorder = if (isDark) Color(0xFF4A3733) else Color(0xFFEDD6D0),
            iconRes = R.drawable.ic_stop_24dp,
        )

        LiveAlertEventKind.SERVER_ADDED -> LiveAlertPalette(
            accent = colorConfigType,
            badgeBg = if (isDark) Color(0xFF3B2612) else Color(0xFFFFF0E2),
            chipBg = colorConfigType,
            chipText = Color.White,
            cardBorder = colorConfigType.copy(alpha = if (isDark) 0.55f else 0.40f),
            innerCartBg = if (isDark) Color(0xFF261E18) else Color(0xFFFFF8F2),
            innerCartBorder = if (isDark) Color(0xFF523822) else Color(0xFFFADBC1),
            iconRes = R.drawable.ic_add_24dp,
        )

        LiveAlertEventKind.GENERAL -> LiveAlertPalette(
            accent = scheme.secondary,
            badgeBg = scheme.secondaryContainer,
            chipBg = scheme.secondary,
            chipText = scheme.onSecondary,
            cardBorder = scheme.outlineVariant,
            innerCartBg = scheme.surfaceContainerHigh,
            innerCartBorder = scheme.outlineVariant,
            iconRes = R.drawable.ic_action_done,
        )
    }
}

@Composable
fun LiveAlertCard(
    data: AppNotificationData,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkTheme.current
    val palette = rememberLiveAlertPalette(data.eventKind, isDark)
    val scheme = MaterialTheme.colorScheme

    val progressAnim = remember(data.id) { Animatable(1f) }
    LaunchedEffect(data.id) {
        progressAnim.snapTo(1f)
        progressAnim.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = data.durationMs.toInt().coerceAtLeast(500),
                easing = LinearEasing,
            ),
        )
    }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) {
                onDismiss()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {},
        modifier = modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 440.dp),
    ) {
        val cardSurface = if (isDark) Color(0xFF1A1B20) else Color(0xFFFFFFFF)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_alert_card")
                .clickable { onDismiss() },
            shape = RoundedCornerShape(22.dp),
            color = cardSurface,
            border = BorderStroke(1.dp, palette.cardBorder),
            shadowElevation = 10.dp,
            tonalElevation = 4.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(start = 12.dp, top = 12.dp, end = 6.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    // Left live accent rail
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(palette.accent, palette.accent.copy(alpha = 0.45f))
                                )
                            )
                    )
                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LiveEventBadge(
                                iconRes = palette.iconRes,
                                accentColor = palette.accent,
                                badgeBg = palette.badgeBg,
                                isLivePulse = data.isLivePulse,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = data.title.ifBlank { data.message.toString() },
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.5.sp,
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (data.statusChip.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = palette.chipBg,
                                        ) {
                                            Text(
                                                text = data.statusChip,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    letterSpacing = 0.6.sp,
                                                ),
                                                color = palette.chipText,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                if (data.subtitle.isNotBlank() && data.endpointLabel.isBlank() && data.badgeLabel.isBlank()) {
                                    Text(
                                        text = data.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("live_alert_dismiss_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.acc_dismiss_live_alert),
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        // Custom nested detail card ("cart")
                        if (data.subtitle.isNotBlank() || data.endpointLabel.isNotBlank() || data.badgeLabel.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 6.dp)
                                    .testTag("live_alert_detail_cart"),
                                shape = RoundedCornerShape(14.dp),
                                color = palette.innerCartBg,
                                border = BorderStroke(1.dp, palette.innerCartBorder),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_server_name_24dp),
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = data.subtitle.ifBlank { data.message.toString() },
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.5.sp,
                                            ),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (data.badgeLabel.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = palette.accent.copy(alpha = 0.14f),
                                            ) {
                                                Text(
                                                    text = data.badgeLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.5.sp,
                                                    ),
                                                    color = palette.accent,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (data.endpointLabel.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_server_address_24dp),
                                                contentDescription = null,
                                                tint = scheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = data.endpointLabel,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Live alert countdown progress indicator
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(palette.accent.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressAnim.value.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(palette.accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveEventBadge(
    iconRes: Int,
    accentColor: Color,
    badgeBg: Color,
    isLivePulse: Boolean,
) {
    Box(
        modifier = Modifier.size(38.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isLivePulse) {
            val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
            val pulseScale by pulseTransition.animateFloat(
                initialValue = 0.9f,
                targetValue = 1.25f,
                animationSpec = infiniteRepeatable(
                    animation = tween(950, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "pulse_scale",
            )
            val pulseAlpha by pulseTransition.animateFloat(
                initialValue = 0.45f,
                targetValue = 0.08f,
                animationSpec = infiniteRepeatable(
                    animation = tween(950, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "pulse_alpha",
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .scale(pulseScale)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

package com.v2ray.ang.ui.mobile.main.component

import TNG.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.handler.SubscriptionInfoParser
import com.v2ray.ang.ui.mobile.compose.BackdropBlurSource
import com.v2ray.ang.ui.mobile.compose.MotionIcon
import com.v2ray.ang.ui.mobile.compose.MotionIconButton
import com.v2ray.ang.ui.mobile.compose.translucentBlurredOverlay
import com.v2ray.ang.util.Utils
import java.util.concurrent.TimeUnit

private const val TRAFFIC_WARNING_THRESHOLD = 0.85f
private const val EXPIRY_WARNING_DAYS = 3L

internal data class SubscriptionInfoUiModel(
    val title: String?,
    val usedBytes: Long,
    val totalBytes: Long,
    val hasTrafficInfo: Boolean,
    val remainingBytes: Long?,
    val trafficFraction: Float?,
    val trafficLow: Boolean,
    val expireMillis: Long?,
    val expired: Boolean,
    val remainingDays: Long?,
    val supportUrl: String?,
    val webPageUrl: String?,
)

internal fun buildSubscriptionInfoUiModel(
    info: SubscriptionUsageInfo,
    nowMillis: Long = System.currentTimeMillis(),
): SubscriptionInfoUiModel {
    val safeUpload = info.upload.coerceAtLeast(0L)
    val safeDownload = info.download.coerceAtLeast(0L)
    val safeUsed = if (safeUpload > Long.MAX_VALUE - safeDownload) Long.MAX_VALUE else safeUpload + safeDownload
    val safeTotal = info.total.coerceAtLeast(0L)
    val hasTrafficInfo = safeTotal > 0L || safeUsed > 0L
    val remainingBytes = if (safeTotal > 0L) (safeTotal - safeUsed).coerceAtLeast(0L) else null
    val fraction = if (safeTotal > 0L) {
        (safeUsed.toDouble() / safeTotal.toDouble()).toFloat().let { raw ->
            if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
        }
    } else {
        null
    }
    val safeExpireSeconds = info.expire.coerceAtLeast(0L)
    val expireMillis = if (safeExpireSeconds > 0L) {
        if (safeExpireSeconds > Long.MAX_VALUE / 1000L) Long.MAX_VALUE else safeExpireSeconds * 1000L
    } else {
        null
    }
    val remainingMillis = expireMillis?.minus(nowMillis)
    val expired = remainingMillis != null && remainingMillis <= 0L
    val remainingDays = if (remainingMillis != null && !expired) {
        remainingMillis / TimeUnit.DAYS.toMillis(1)
    } else {
        null
    }
    return SubscriptionInfoUiModel(
        title = info.title?.trim()?.takeIf { it.isNotEmpty() },
        usedBytes = safeUsed,
        totalBytes = safeTotal,
        hasTrafficInfo = hasTrafficInfo,
        remainingBytes = remainingBytes,
        trafficFraction = fraction,
        trafficLow = fraction != null && fraction >= TRAFFIC_WARNING_THRESHOLD,
        expireMillis = expireMillis,
        expired = expired,
        remainingDays = remainingDays,
        supportUrl = SubscriptionInfoParser.sanitizeLink(info.supportUrl),
        webPageUrl = SubscriptionInfoParser.sanitizeLink(info.webPageUrl),
    )
}

@Composable
fun SubscriptionInfoCard(
    info: SubscriptionUsageInfo,
    fallbackTitle: String,
    onRefresh: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    backdropSource: BackdropBlurSource? = null,
    serverCount: Int = 0,
    lastUpdated: Long = 0L,
) {
    val model = remember(info) { buildSubscriptionInfoUiModel(info) }
    val displayTitle = model.title
        ?: fallbackTitle.trim().takeIf { it.isNotEmpty() }
        ?: stringResource(R.string.sub_info_default_title)

    val trafficText = when {
        model.remainingBytes != null -> stringResource(
            R.string.sub_info_used_remaining,
            model.usedBytes.toTrafficString(),
            model.remainingBytes.toTrafficString(),
        )
        model.hasTrafficInfo -> stringResource(
            R.string.sub_info_used_unlimited,
            model.usedBytes.toTrafficString(),
        )
        serverCount == 1 -> stringResource(R.string.sub_info_config_count_single)
        else -> stringResource(R.string.sub_info_configs_count, serverCount)
    }

    val daysText = when {
        model.expired -> stringResource(R.string.sub_info_expired)
        model.remainingDays != null && model.remainingDays > 0L ->
            stringResource(R.string.sub_info_days_left, model.remainingDays)
        model.remainingDays == 0L -> stringResource(R.string.sub_info_less_than_day)
        lastUpdated > 0L -> Utils.formatTimestamp(lastUpdated)
        model.hasTrafficInfo -> "∞"
        else -> stringResource(R.string.sub_info_not_updated)
    }

    val trafficColor = if (model.trafficLow) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val daysColor = if (model.expired || (model.remainingDays != null && model.remainingDays <= EXPIRY_WARNING_DAYS)) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val shape = MaterialTheme.shapes.medium
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 10.dp, top = 2.dp, end = 10.dp, bottom = 6.dp)
            .translucentBlurredOverlay(
                backdropSource = backdropSource,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = shape,
            )
            .testTag("subscription_info_card"),
        shape = shape,
        color = Color.Transparent,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, end = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subscription_info_title"),
                )
                if (model.supportUrl != null) {
                    val supportIconRes = if (SubscriptionInfoParser.isTelegramLink(model.supportUrl)) {
                        R.drawable.ic_telegram_24dp
                    } else {
                        R.drawable.ic_feedback_24dp
                    }
                    MotionIconButton(
                        onClick = { onOpenLink(model.supportUrl) },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("subscription_info_telegram_button"),
                    ) {
                        MotionIcon(
                            iconRes = supportIconRes,
                            contentDescription = stringResource(R.string.sub_info_open_support),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (model.webPageUrl != null) {
                    MotionIconButton(
                        onClick = { onOpenLink(model.webPageUrl) },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("subscription_info_panel_button"),
                    ) {
                        MotionIcon(
                            iconRes = R.drawable.ic_public_24dp,
                            contentDescription = stringResource(R.string.sub_info_open_page),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                MotionIconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("subscription_info_refresh_button"),
                ) {
                    MotionIcon(
                        iconRes = R.drawable.ic_refresh_24dp,
                        contentDescription = stringResource(R.string.acc_update_subscriptions),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = trafficText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        textDirection = TextDirection.Ltr
                    ),
                    color = trafficColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 8.dp)
                        .testTag("subscription_info_traffic_text"),
                )
                Text(
                    text = daysText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        textDirection = TextDirection.Ltr
                    ),
                    color = daysColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("subscription_info_days_text"),
                )
            }

            if (model.trafficFraction != null) {
                LinearProgressIndicator(
                    progress = { model.trafficFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .testTag("subscription_info_progress"),
                    color = if (model.trafficLow) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                )
            }
        }
    }
}

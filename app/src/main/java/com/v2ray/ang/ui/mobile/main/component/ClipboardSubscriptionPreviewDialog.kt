package com.v2ray.ang.ui.mobile.main.component

import TNG.R
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.ClipboardSubscriptionPreview
import com.v2ray.ang.extension.toLongEx
import com.v2ray.ang.ui.mobile.compose.ApplyTranslucentDialogWindowBlur
import com.v2ray.ang.ui.mobile.compose.FormTextField
import com.v2ray.ang.ui.mobile.compose.SettingsSegmentPosition
import com.v2ray.ang.ui.mobile.compose.SettingsSwitchItem
import com.v2ray.ang.ui.mobile.compose.TranslucentDialogPillButton
import com.v2ray.ang.ui.mobile.compose.colorConfigType
import com.v2ray.ang.ui.mobile.compose.translucentOverlayColor
import com.v2ray.ang.ui.mobile.compose.translucentWindowBlurredOverlay
import java.util.Locale

private val PreviewPopupShape = RoundedCornerShape(24.dp)
private val PreviewRowShape = RoundedCornerShape(14.dp)

/**
 * Frosted confirmation preview shown when adding a subscription URL from clipboard, displaying
 * editable subscription name, parsed configuration list, auto-update toggle & interval, and a
 * wide Save button with icon before anything is written to storage.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipboardSubscriptionPreviewDialog(
    preview: ClipboardSubscriptionPreview,
    onDismiss: () -> Unit,
    onSave: (remarks: String, enabled: Boolean, autoUpdate: Boolean, updateInterval: Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var remarks by rememberSaveable(preview.url) { mutableStateOf(preview.remarks) }
    var enabled by rememberSaveable(preview.url) { mutableStateOf(preview.enabled) }
    var autoUpdate by rememberSaveable(preview.url) { mutableStateOf(preview.autoUpdate) }
    var updateInterval by rememberSaveable(preview.url) { mutableStateOf(preview.updateInterval.toString()) }
    var isRemarksError by rememberSaveable(preview.url) { mutableStateOf(false) }
    var isIntervalError by rememberSaveable(preview.url) { mutableStateOf(false) }

    val containerColor = translucentOverlayColor(colors.surfaceContainerHigh)
    val borderColor = colors.outlineVariant.copy(alpha = 0.48f)

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ApplyTranslucentDialogWindowBlur()
        Surface(
            shape = PreviewPopupShape,
            color = Color.Transparent,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(min = 280.dp, max = 560.dp)
                .heightIn(max = 700.dp)
                .testTag("clipboard_sub_preview_dialog")
                .translucentWindowBlurredOverlay(
                    containerColor = containerColor,
                    borderColor = borderColor,
                    shape = PreviewPopupShape,
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Text(
                    text = stringResource(R.string.title_preview_subscription),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = remarks,
                    onValueChange = {
                        remarks = it
                        isRemarksError = false
                    },
                    label = { Text(stringResource(R.string.sub_setting_remarks)) },
                    isError = isRemarksError,
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = colors.secondary,
                        cursorColor = colors.secondary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sub_preview_name_input"),
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_link_24dp),
                        contentDescription = stringResource(R.string.acc_subscription_url),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = preview.url,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                SettingsSwitchItem(
                    title = stringResource(R.string.sub_setting_enable),
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    segmentPosition = SettingsSegmentPosition.Top,
                    modifier = Modifier.testTag("sub_preview_enabled_switch"),
                )
                Spacer(modifier = Modifier.height(2.dp))
                SettingsSwitchItem(
                    title = stringResource(R.string.sub_auto_update),
                    checked = autoUpdate,
                    onCheckedChange = {
                        autoUpdate = it
                        if (!it) isIntervalError = false
                    },
                    segmentPosition = SettingsSegmentPosition.Bottom,
                    modifier = Modifier.testTag("sub_preview_auto_update_switch"),
                )

                FormTextField(
                    label = stringResource(R.string.title_pref_auto_update_interval),
                    value = updateInterval,
                    onValueChange = {
                        updateInterval = it
                        isIntervalError = false
                    },
                    keyboardType = KeyboardType.Number,
                    isError = isIntervalError,
                    supportingText = if (isIntervalError) {
                        stringResource(R.string.toast_invalid_update_interval)
                    } else null,
                    modifier = Modifier
                        .padding(horizontal = 0.dp)
                        .testTag("sub_preview_interval_input"),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.sub_preview_configs_list, preview.configs.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = PreviewRowShape,
                    color = colors.surfaceContainer.copy(alpha = 0.56f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp, max = 210.dp)
                        .border(
                            width = 0.5.dp,
                            color = colors.outlineVariant.copy(alpha = 0.42f),
                            shape = PreviewRowShape,
                        ),
                ) {
                    if (preview.configs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.sub_preview_no_configs),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp)
                                .testTag("sub_preview_configs_list"),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            itemsIndexed(preview.configs) { index, config ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sub_preview_config_item_$index")
                                        .border(
                                            width = 0.5.dp,
                                            color = colors.outlineVariant.copy(alpha = 0.35f),
                                            shape = PreviewRowShape,
                                        )
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = config.configType.name.uppercase(Locale.US),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colorConfigType,
                                    )
                                    Text(
                                        text = config.remarks.ifBlank {
                                            config.server.orEmpty().ifBlank { "-" }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TranslucentDialogPillButton(
                        onClick = {
                            val trimmedRemarks = remarks.trim()
                            val parsedInterval = updateInterval.trim().toLongEx()
                            val remarksErr = trimmedRemarks.isEmpty()
                            val intervalErr =
                                autoUpdate && parsedInterval < AppConfig.SUBSCRIPTION_MIN_INTERVAL_MINUTES
                            isRemarksError = remarksErr
                            isIntervalError = intervalErr
                            if (!remarksErr && !intervalErr) {
                                onSave(
                                    trimmedRemarks,
                                    enabled,
                                    autoUpdate,
                                    if (parsedInterval > 0L) parsedInterval else preview.updateInterval,
                                )
                            }
                        },
                        containerColor = colors.secondary.copy(alpha = 0.92f),
                        contentColor = colors.onSecondary,
                        borderColor = colors.secondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sub_preview_save_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_save_24dp),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_save_subscription),
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    TranslucentDialogPillButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sub_preview_cancel_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

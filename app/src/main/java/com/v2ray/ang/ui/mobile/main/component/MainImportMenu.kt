package com.v2ray.ang.ui.mobile.main.component

import TNG.R
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.ui.mobile.compose.AppDropdownMenuItems
import com.v2ray.ang.ui.mobile.compose.ApplyTranslucentDialogWindowBlur
import com.v2ray.ang.ui.mobile.compose.SelectListDialog
import com.v2ray.ang.ui.mobile.compose.TranslucentDialogPillButton
import com.v2ray.ang.ui.mobile.compose.colorConfigType
import com.v2ray.ang.ui.mobile.compose.tactileClick
import com.v2ray.ang.ui.mobile.compose.translucentOverlayColor
import com.v2ray.ang.ui.mobile.compose.translucentWindowBlurredOverlay
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.ui.mobile.main.MainAction

internal enum class ImportMenuAction(@StringRes val labelRes: Int, val action: MainAction) {
    QRCode(R.string.menu_item_import_config_qrcode, MainAction.ImportQRcode),
    Clipboard(R.string.menu_item_import_config_clipboard, MainAction.ImportClipboard),
    LocalFile(R.string.menu_item_import_config_local, MainAction.ImportConfigLocal),
    PolicyGroup(R.string.menu_item_import_config_policy_group, MainAction.ImportManually(EConfigType.POLICYGROUP.value)),
    ProxyChain(R.string.menu_item_import_config_proxy_chain, MainAction.ImportManually(EConfigType.PROXYCHAIN.value)),
    Vmess(R.string.menu_item_import_config_manually_vmess, MainAction.ImportManually(EConfigType.VMESS.value)),
    Vless(R.string.menu_item_import_config_manually_vless, MainAction.ImportManually(EConfigType.VLESS.value)),
    Shadowsocks(R.string.menu_item_import_config_manually_ss, MainAction.ImportManually(EConfigType.SHADOWSOCKS.value)),
    Socks(R.string.menu_item_import_config_manually_socks, MainAction.ImportManually(EConfigType.SOCKS.value)),
    Http(R.string.menu_item_import_config_manually_http, MainAction.ImportManually(EConfigType.HTTP.value)),
    Trojan(R.string.menu_item_import_config_manually_trojan, MainAction.ImportManually(EConfigType.TROJAN.value)),
    WireGuard(R.string.menu_item_import_config_manually_wireguard, MainAction.ImportManually(EConfigType.WIREGUARD.value)),
    Hysteria2(R.string.menu_item_import_config_manually_hysteria2, MainAction.ImportManually(EConfigType.HYSTERIA2.value)),
    Masque(R.string.menu_item_import_config_manually_masque, MainAction.ImportManually(EConfigType.MASQUE.value)),
    Aether(R.string.menu_item_import_config_manually_aether, MainAction.ImportManually(EConfigType.AETHER.value))
}

internal data class AddOptionTile(
    val tag: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
    val action: MainAction,
)

internal val rawAddTiles = listOf(
    AddOptionTile("add_raw_clipboard", R.string.add_raw_clipboard, R.drawable.ic_clipboard_paste_24dp, MainAction.ImportClipboard),
    AddOptionTile("add_raw_local", R.string.add_raw_local_file, R.drawable.ic_file_24dp, MainAction.ImportConfigLocal),
    AddOptionTile("add_raw_qr", R.string.add_raw_qr_code, R.drawable.ic_scan_24dp, MainAction.ImportQRcode),
)

internal val manualAddTiles = listOf(
    AddOptionTile("add_manual_policy_group", R.string.add_manual_policy_group, R.drawable.ic_protocol_group_24dp, MainAction.ImportManually(EConfigType.POLICYGROUP.value)),
    AddOptionTile("add_manual_proxy_chain", R.string.add_manual_proxy_chain, R.drawable.ic_protocol_chain_24dp, MainAction.ImportManually(EConfigType.PROXYCHAIN.value)),
    AddOptionTile("add_manual_vmess", R.string.add_manual_vmess, R.drawable.ic_protocol_bolt_24dp, MainAction.ImportManually(EConfigType.VMESS.value)),
    AddOptionTile("add_manual_vless", R.string.add_manual_vless, R.drawable.ic_protocol_bolt_24dp, MainAction.ImportManually(EConfigType.VLESS.value)),
    AddOptionTile("add_manual_ss", R.string.add_manual_ss, R.drawable.ic_privacy_24dp, MainAction.ImportManually(EConfigType.SHADOWSOCKS.value)),
    AddOptionTile("add_manual_socks", R.string.add_manual_socks, R.drawable.ic_server_address_24dp, MainAction.ImportManually(EConfigType.SOCKS.value)),
    AddOptionTile("add_manual_http", R.string.add_manual_http, R.drawable.ic_public_24dp, MainAction.ImportManually(EConfigType.HTTP.value)),
    AddOptionTile("add_manual_trojan", R.string.add_manual_trojan, R.drawable.ic_lock_24dp, MainAction.ImportManually(EConfigType.TROJAN.value)),
    AddOptionTile("add_manual_wireguard", R.string.add_manual_wireguard, R.drawable.ic_vpn_settings_24dp, MainAction.ImportManually(EConfigType.WIREGUARD.value)),
    AddOptionTile("add_manual_hysteria2", R.string.add_manual_hysteria2, R.drawable.ic_flash_on_24dp, MainAction.ImportManually(EConfigType.HYSTERIA2.value)),
    AddOptionTile("add_manual_masque", R.string.add_manual_masque, R.drawable.ic_link_24dp, MainAction.ImportManually(EConfigType.MASQUE.value)),
    AddOptionTile("add_manual_aether", R.string.add_manual_aether, R.drawable.ic_core_settings_24dp, MainAction.ImportManually(EConfigType.AETHER.value)),
)

enum class MainMoreMenuAction(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
) {
    RestartService(R.string.title_service_restart, R.drawable.ic_restart_service_24dp),
    DeleteAll(R.string.title_del_all_config, R.drawable.ic_delete_all_24dp),
    DeleteDuplicate(R.string.title_del_duplicate_config, R.drawable.ic_delete_duplicate_24dp),
    DeleteInvalid(R.string.title_del_invalid_config, R.drawable.ic_delete_invalid_24dp),
    ExportAll(R.string.title_export_all, R.drawable.ic_export_all_24dp),
    LocateSelected(R.string.title_locate_selected_config, R.drawable.ic_locate_selected_24dp),
    SortByTestResults(R.string.title_sort_by_test_results, R.drawable.ic_sort_results_24dp),
    TestAll(R.string.title_ping_all_server, R.drawable.ic_ping_all_24dp),
    TestAllRealPing(R.string.title_real_ping_all_server, R.drawable.ic_real_delay_24dp),
    UpdateSubscriptions(R.string.title_sub_update, R.drawable.ic_sub_update_24dp)
}

internal enum class ServerMenuAction(
    @StringRes val labelRes: Int,
    val isShareAction: Boolean,
    val supportsComplexProfiles: Boolean,
) {
    ShareQRCode(R.string.share_method_qrcode, isShareAction = true, supportsComplexProfiles = false),
    ShareClipboard(R.string.share_method_clipboard, isShareAction = true, supportsComplexProfiles = false),
    ShareFullContent(R.string.share_method_full_content, isShareAction = true, supportsComplexProfiles = true),
    Edit(R.string.action_edit, isShareAction = false, supportsComplexProfiles = true),
    Delete(R.string.action_delete, isShareAction = false, supportsComplexProfiles = true),
}

internal fun serverMenuActions(
    isComplexProfile: Boolean,
    includeManagementActions: Boolean,
): List<ServerMenuAction> = ServerMenuAction.entries.filter { action ->
    (includeManagementActions || action.isShareAction) && (!isComplexProfile || action.supportsComplexProfiles)
}

@Composable
fun ImportMenuContent(onAction: (MainAction) -> Unit) = AppDropdownMenuItems(
    items = ImportMenuAction.entries,
    labelRes = { it.labelRes },
    onSelected = { onAction(it.action) }
)

@Composable
fun MoreMenuContent(onSelected: (MainMoreMenuAction) -> Unit) = AppDropdownMenuItems(
    items = MainMoreMenuAction.entries,
    labelRes = { it.labelRes },
    iconRes = { it.iconRes },
    iconTint = { action ->
        when (action) {
            MainMoreMenuAction.DeleteAll,
            MainMoreMenuAction.DeleteDuplicate,
            MainMoreMenuAction.DeleteInvalid -> colorConfigType
            else -> null
        }
    },
    onSelected = onSelected,
)

@Composable
fun ShareMethodDialog(
    guid: String,
    profile: ProfileItem,
    more: Boolean,
    onDismiss: () -> Unit,
    onAction: (MainAction) -> Unit,
    onRemove: (String, String) -> Unit,
) {
    val menuActions = serverMenuActions(
        isComplexProfile = profile.configType.isComplexType(),
        includeManagementActions = more,
    )
    SelectListDialog(
        options = menuActions,
        optionText = { stringResource(it.labelRes) },
        onSelected = { action ->
            onDismiss()
            action.dispatch(guid, profile, onAction, onRemove)
        },
        onDismiss = onDismiss
    )
}

internal fun ServerMenuAction.dispatch(guid: String, profile: ProfileItem, onAction: (MainAction) -> Unit, onRemove: (String, String) -> Unit) {
    when (this) {
        ServerMenuAction.ShareQRCode -> onAction(MainAction.ShareQRCode(guid))
        ServerMenuAction.ShareClipboard -> onAction(MainAction.ShareClipboard(guid))
        ServerMenuAction.ShareFullContent -> onAction(MainAction.ShareFullContent(guid))
        ServerMenuAction.Edit -> onAction(MainAction.EditServer(guid, profile))
        ServerMenuAction.Delete -> onRemove(guid, profile.remarks)
    }
}

private val AddPopupShape = RoundedCornerShape(24.dp)
private val AddGroupBoxShape = RoundedCornerShape(18.dp)
private val AddTileShape = RoundedCornerShape(16.dp)

/**
 * Semi-full-size frosted popup for adding configurations from Raw sources (Clipboard, Local file,
 * QR code) or creating Manual protocol configurations.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddConfigPopupDialog(
    onDismiss: () -> Unit,
    onAction: (MainAction) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val containerColor = translucentOverlayColor(colors.surfaceContainerHigh)
    val borderColor = colors.outlineVariant.copy(alpha = 0.48f)

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ApplyTranslucentDialogWindowBlur()
        Surface(
            shape = AddPopupShape,
            color = Color.Transparent,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(min = 280.dp, max = 560.dp)
                .heightIn(max = 680.dp)
                .testTag("add_popup_dialog")
                .translucentWindowBlurredOverlay(
                    containerColor = containerColor,
                    borderColor = borderColor,
                    shape = AddPopupShape,
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Text(
                    text = stringResource(R.string.title_add_config_popup),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .verticalScrollbar(scrollState),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AddGroupBox(
                        title = stringResource(R.string.add_group_raw),
                        iconRes = R.drawable.ic_raw_code_24dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rawAddTiles.forEach { tile ->
                                AddSquareOptionButton(
                                    tile = tile,
                                    onClick = {
                                        onDismiss()
                                        onAction(tile.action)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f),
                                )
                            }
                        }
                    }

                    AddGroupBox(
                        title = stringResource(R.string.add_group_manual),
                        iconRes = R.drawable.ic_manual_tune_24dp,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            manualAddTiles.chunked(3).forEach { rowTiles ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    rowTiles.forEach { tile ->
                                        AddSquareOptionButton(
                                            tile = tile,
                                            onClick = {
                                                onDismiss()
                                                onAction(tile.action)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f),
                                        )
                                    }
                                    repeat(3 - rowTiles.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    TranslucentDialogPillButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("add_popup_cancel"),
                    ) {
                        Text(stringResource(R.string.action_cancel), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddGroupBox(
    title: String,
    @DrawableRes iconRes: Int,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = AddGroupBoxShape,
        color = colors.surfaceContainer.copy(alpha = 0.56f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 0.5.dp,
                color = colors.outlineVariant.copy(alpha = 0.42f),
                shape = AddGroupBoxShape,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = colors.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
            }
            content()
        }
    }
}

@Composable
private fun AddSquareOptionButton(
    tile: AddOptionTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(tile.labelRes)
    Surface(
        shape = AddTileShape,
        color = colors.surfaceContainerHighest.copy(alpha = 0.58f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .testTag(tile.tag)
            .tactileClick(pressedScale = 0.95f, overshootScale = 1.0f)
            .clip(AddTileShape)
            .border(
                width = 0.5.dp,
                color = colors.outlineVariant.copy(alpha = 0.45f),
                shape = AddTileShape,
            )
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(tile.iconRes),
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                color = colors.onSurface,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

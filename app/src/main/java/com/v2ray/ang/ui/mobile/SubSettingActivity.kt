package com.v2ray.ang.ui.mobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import TNG.R
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.extension.toastError
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.FrostedDropdownMenuItem
import com.v2ray.ang.ui.mobile.compose.LeftStripBubbleFrame
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.MotionIcon
import com.v2ray.ang.ui.mobile.compose.MotionIconButton
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.ReorderableListItem
import com.v2ray.ang.ui.mobile.compose.SelectListDialog
import com.v2ray.ang.ui.mobile.compose.SlideUpDeleteConfirmPopup
import com.v2ray.ang.ui.mobile.compose.SubscriptionUpdateDialog
import com.v2ray.ang.ui.mobile.compose.TranslucentDropdownMenu
import com.v2ray.ang.ui.mobile.compose.backdropBlurSource
import com.v2ray.ang.ui.mobile.compose.colorConfigType
import com.v2ray.ang.ui.mobile.compose.rememberBackdropBlurSource
import com.v2ray.ang.ui.mobile.compose.rotateCounterClockwise90
import com.v2ray.ang.ui.mobile.compose.tactileClick
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.util.Utils
import com.v2ray.ang.vm.SubscriptionsViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import com.v2ray.ang.vm.SubEditRepository

private enum class SubscriptionShareAction(@StringRes val labelRes: Int) {
    QRCode(R.string.share_subscription_qrcode),
    Clipboard(R.string.share_subscription_clipboard)
}

private data class SubscriptionDeleteTarget(val guid: String, val name: String)

class SubSettingActivity : BaseComponentActivity() {
    /** PattNG: the list, read and changed off the main thread, see [SubscriptionsViewModel]. */
    private val viewModel: SubscriptionsViewModel by viewModels {
        viewModelFactory {
            initializer { SubscriptionsViewModel(application, SubEditRepository()) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    @Composable
    override fun ScreenContent() {
        val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
        // PattNG: a change the storage refused is told once, each refusal by its number, so that one set again right
        // after the last was told is told too; the list shows the subscriptions as stored.
        val refusal = viewModel.refused.collectAsStateWithLifecycle().value
        val failureText = stringResource(R.string.toast_failure)
        LaunchedEffect(refusal) {
            if (refusal != null) {
                toastError(failureText)
                viewModel.onRefusalShown(refusal)
            }
        }
        SubSettingScreen(
            viewModel = viewModel,
            isLoading = isLoading,
            onBackClick = { finish() },
            onAddClick = { startActivity(Intent(this, SubEditActivity::class.java)) },
            onSubUpdate = { subId -> viewModel.updateSubscriptionsOnly(subId) },
            onEditSub = { subId ->
                startActivity(Intent(this, SubEditActivity::class.java).putExtra("subId", subId))
            },
            onRemoveSub = { subId -> removeSub(subId) },
            onShareQRCode = viewModel::shareQRCode,
            onShareClipboard = { url -> viewModel.shareClipboard(url) }
        )
    }

    override fun onResume() {
        super.onResume()
        viewModel.onScreenShown()
        viewModel.reload()
    }

    /**
     * PattNG: what the list stores while out of sight is told to the main screen, see
     * [SubscriptionsViewModel.onScreenHidden]: this runs before the main screen gets the list's result, whether the list
     * finishes itself or the system closes it, as when the notification brings the main screen up.
     */
    override fun onPause() {
        viewModel.onScreenHidden()
        super.onPause()
    }

    private fun removeSub(subId: String) {
        viewModel.remove(subId)
    }
}

private val SubBubbleShape = RoundedCornerShape(18.dp)
private val SubBubbleDarkBackground = Color(0xFF141418)
private val SubBubbleDarkBorder = Color(0xFF282830)
private val SubBubbleLightBackground = Color(0xFFF3F3F7)
private val SubBubbleLightBorder = Color(0xFFDCDCE6)
private val SubStripDarkBg = Color(0xFFA0A0AA)
private val SubStripLightBg = Color(0xFFD0D0D8)
private val SubStripText = Color(0xFF222228)

@Composable
fun SubSettingScreen(
    viewModel: SubscriptionsViewModel,
    isLoading: Boolean,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onSubUpdate: (String?) -> Unit,
    onEditSub: (String) -> Unit,
    onRemoveSub: (String) -> Unit,
    onShareQRCode: (String) -> Unit,
    onShareClipboard: (String) -> Unit
) {
    val subscriptions by viewModel.subsFlow.collectAsStateWithLifecycle()
    var showMenu by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<SubscriptionDeleteTarget?>(null) }
    val deleteBackdropSource = rememberBackdropBlurSource()
    var deletePopupActive by remember { mutableStateOf(false) }

    var shareTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    val qrCodeBitmap by viewModel.qrCode.collectAsStateWithLifecycle()

    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        // PattNG: by the keys of the subscriptions, which the rows are keyed by, not by their positions.
        viewModel.move(from.key as? String ?: return@rememberReorderableLazyListState, to.key as? String ?: return@rememberReorderableLazyListState)
    }
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.backdropBlurSource(
                deleteBackdropSource,
                enabled = removeTarget != null || deletePopupActive,
            ),
            contentWindowInsets = WindowInsets(0),
            topBar = {
                AppTopBar(
                    title = stringResource(R.string.title_sub_setting),
                    onBackClick = onBackClick,
                    isLoading = isLoading,
                    actions = {
                        MotionIconButton(onClick = onAddClick) {
                            MotionIcon(R.drawable.ic_add_24dp, contentDescription = stringResource(R.string.acc_add_subscription))
                        }
                        Box {
                            MotionIconButton(onClick = { showMenu = true }) {
                                MotionIcon(
                                    R.drawable.ic_more_vert_24dp,
                                    contentDescription = stringResource(R.string.acc_more)
                                )
                            }
                            TranslucentDropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                            ) {
                                FrostedDropdownMenuItem(
                                    text = stringResource(R.string.title_sub_update),
                                    iconRes = R.drawable.ic_sub_update_24dp,
                                    onClick = {
                                        showMenu = false
                                        onSubUpdate(null)
                                    }
                                )
                                FrostedDropdownMenuItem(
                                    text = stringResource(R.string.title_sub_update_more),
                                    iconRes = R.drawable.ic_cloud_download_24dp,
                                    onClick = {
                                        showMenu = false
                                        showUpdateDialog = true
                                    }
                                )
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScrollbar(lazyListState),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = 10.dp,
                    end = 12.dp,
                    bottom = navBottomPadding + 16.dp,
                )
            ) {
                itemsIndexed(
                    items = subscriptions,
                    key = { _, item -> item.guid }
                ) { _, subCache ->
                    ReorderableItem(reorderableState, key = subCache.guid) { isDragging ->
                        ReorderableListItem(
                            scope = this,
                            isDragging = isDragging
                        ) {
                            SubscriptionBubbleCard(
                                subCache = subCache,
                                onSubUpdate = { onSubUpdate(subCache.guid) },
                                onShareClick = { shareTarget = Pair(subCache.guid, subCache.subscription.url) },
                                onEditClick = { onEditSub(subCache.guid) },
                                onDeleteClick = {
                                    removeTarget = SubscriptionDeleteTarget(
                                        guid = subCache.guid,
                                        name = subCache.subscription.remarks,
                                    )
                                },
                                onEnabledChange = { checked -> viewModel.setEnabled(subCache.guid, checked) },
                            )
                        }
                    }
                }
            }
        }

        if (shareTarget != null) {
            val (_, url) = shareTarget!!
            SelectListDialog(
                options = SubscriptionShareAction.entries,
                optionText = { stringResource(it.labelRes) },
                onSelected = { action ->
                    shareTarget = null
                    when (action) {
                        SubscriptionShareAction.QRCode -> onShareQRCode(url)
                        SubscriptionShareAction.Clipboard -> onShareClipboard(url)
                    }
                },
                onDismiss = { shareTarget = null }
            )
        }

        // QR Code Dialog
        if (qrCodeBitmap != null) {
            QRCodeDialog(
                bitmap = qrCodeBitmap,
                onDismiss = viewModel::dismissQRCode
            )
        }

        if (showUpdateDialog) {
            SubscriptionUpdateDialog(
                onLoadingStateChanged = { loading -> viewModel.setLoading(loading) },
                onUpdated = { viewModel.reload() },
                storedSubscriptions = viewModel::storedSubscriptions,
                onDismiss = { showUpdateDialog = false }
            )
        }

        SlideUpDeleteConfirmPopup(
            visible = removeTarget != null,
            message = stringResource(R.string.confirm_delete_subscription_group),
            itemName = removeTarget?.name,
            onConfirm = {
                val target = removeTarget
                removeTarget = null
                if (target != null) {
                    onRemoveSub(target.guid)
                }
            },
            onDismiss = { removeTarget = null },
            backdropSource = deleteBackdropSource,
            onActiveChanged = { deletePopupActive = it },
        )
    }
}

@Composable
internal fun SubscriptionBubbleCard(
    subCache: SubscriptionCache,
    onSubUpdate: () -> Unit,
    onShareClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDarkTheme = LocalDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    val containerColor = if (isDarkTheme) SubBubbleDarkBackground else SubBubbleLightBackground
    val borderColor = if (isDarkTheme) SubBubbleDarkBorder else SubBubbleLightBorder
    val stripBgColor = if (isDarkTheme) SubStripDarkBg else SubStripLightBg

    val sub = subCache.subscription
    val hasUrl = sub.url.isNotEmpty()
    val displayName = sub.remarks.ifBlank { "-" }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sub_card_${subCache.guid}")
            .tactileClick(pressedScale = 0.98f, overshootScale = 1.0f)
            .clip(SubBubbleShape)
            .background(containerColor)
            .border(width = 1.dp, color = borderColor, shape = SubBubbleShape)
    ) {
        LeftStripBubbleFrame(
            stripWidth = 28.dp,
            minBubbleHeight = 96.dp,
            strip = {
                Box(
                    modifier = Modifier
                        .background(stripBgColor)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sub_strip_label),
                        modifier = Modifier.rotateCounterClockwise90(),
                        color = SubStripText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            },
            centerBody = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_server_name_24dp),
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = displayName,
                            modifier = Modifier.weight(1f),
                            style = typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                lineHeight = 18.sp,
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (hasUrl) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_link_24dp),
                                contentDescription = stringResource(R.string.acc_subscription_url),
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = sub.url,
                                modifier = Modifier.weight(1f),
                                style = typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val usageInfo = sub.usageInfo
                        if (usageInfo != null) {
                            val totalText = if (usageInfo.total > 0L) {
                                usageInfo.total.toTrafficString()
                            } else {
                                stringResource(R.string.sub_info_unlimited)
                            }
                            Text(
                                text = stringResource(R.string.sub_info_traffic, usageInfo.used.toTrafficString(), totalText),
                                style = typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Text(
                            text = Utils.formatTimestamp(sub.lastUpdated),
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasUrl) {
                            Switch(
                                checked = sub.enabled,
                                onCheckedChange = onEnabledChange,
                                modifier = Modifier
                                    .tactileClick()
                                    .scale(0.72f),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.onSecondary,
                                    checkedTrackColor = colors.secondary,
                                ),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (hasUrl) {
                            MotionIconButton(onClick = onSubUpdate) {
                                MotionIcon(
                                    iconRes = R.drawable.ic_refresh_24dp,
                                    contentDescription = stringResource(R.string.title_sub_update),
                                    modifier = Modifier.size(18.dp),
                                    tint = colors.onSurfaceVariant,
                                )
                            }
                            MotionIconButton(onClick = onShareClick) {
                                MotionIcon(
                                    iconRes = R.drawable.ic_share_24dp,
                                    contentDescription = stringResource(R.string.acc_share_subscription),
                                    modifier = Modifier.size(18.dp),
                                    tint = colors.onSurfaceVariant,
                                )
                            }
                        }
                        MotionIconButton(onClick = onEditClick) {
                            MotionIcon(
                                iconRes = R.drawable.ic_edit_24dp,
                                contentDescription = stringResource(R.string.acc_edit),
                                modifier = Modifier.size(18.dp),
                                tint = colors.onSurfaceVariant,
                            )
                        }
                        MotionIconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier.testTag("sub_delete_button_${subCache.guid}"),
                        ) {
                            MotionIcon(
                                iconRes = R.drawable.ic_delete_24dp,
                                contentDescription = stringResource(R.string.acc_delete),
                                modifier = Modifier.size(18.dp),
                                tint = colorConfigType,
                            )
                        }
                    }
                }
            },
            rightTop = null,
            rightBottom = null,
        )
    }
}

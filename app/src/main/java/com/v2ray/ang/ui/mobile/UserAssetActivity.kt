package com.v2ray.ang.ui.mobile

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import TNG.R
import com.v2ray.ang.dto.entities.AssetUrlCache
import com.v2ray.ang.dto.entities.AssetUrlItem
import com.v2ray.ang.extension.toast
import com.v2ray.ang.extension.toastError
import com.v2ray.ang.extension.toastSuccess
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.base.HelperBaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppDropdownMenuItems
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.LeftStripBubbleFrame
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.MotionIcon
import com.v2ray.ang.ui.mobile.compose.MotionIconButton
import com.v2ray.ang.ui.mobile.compose.SettingsListItem
import com.v2ray.ang.ui.mobile.compose.SlideUpDeleteConfirmPopup
import com.v2ray.ang.ui.mobile.compose.TranslucentDropdownMenu
import com.v2ray.ang.ui.mobile.compose.backdropBlurSource
import com.v2ray.ang.ui.mobile.compose.colorConfigType
import com.v2ray.ang.ui.mobile.compose.rememberBackdropBlurSource
import com.v2ray.ang.ui.mobile.compose.rotateCounterClockwise90
import com.v2ray.ang.ui.mobile.compose.tactileClick
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.Utils
import com.v2ray.ang.vm.AssetFileMetadata
import com.v2ray.ang.vm.UserAssetUiState
import com.v2ray.ang.vm.UserAssetViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

private enum class AddAssetMenuAction(@StringRes val labelRes: Int, @DrawableRes val iconRes: Int) {
    File(R.string.menu_item_add_file, R.drawable.ic_file_24dp),
    Url(R.string.menu_item_add_url, R.drawable.ic_link_24dp),
    QRCode(R.string.menu_item_scan_qrcode, R.drawable.ic_scan_24dp)
}

private data class AssetDeleteTarget(val guid: String, val name: String) {
    companion object {
        val Saver = listSaver<AssetDeleteTarget?, String>(
            save = { target -> target?.let { listOf(it.guid, it.name) }.orEmpty() },
            restore = { AssetDeleteTarget(it[0], it[1]) },
        )
    }
}

class UserAssetActivity : HelperBaseComponentActivity() {

    private val viewModel: UserAssetViewModel by viewModels()
    private val extDir by lazy { File(Utils.userAssetPath(this)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    @Composable
    override fun ScreenContent() {
        val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
        val geoFilesSource by viewModel.geoFilesSource.collectAsStateWithLifecycle()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        UserAssetScreen(
            uiState = uiState,
            isLoading = isLoading,
            geoFilesSource = geoFilesSource,
            geoFilesSourcesList = AppConfig.GEO_FILES_SOURCES.toList(),
            onBackClick = { finish() },
            onGeoSourceSelected = { value -> viewModel.setGeoFilesSource(value, extDir) },
            onAddFileClick = { showFileChooser() },
            onAddUrlClick = { startActivity(Intent(this, UserAssetUrlActivity::class.java)) },
            onAddQrcodeClick = { importAssetFromQRcode() },
            onDownloadClick = { viewModel.downloadGeoFilesAndRefresh(extDir) },
            onEditAsset = { guid ->
                startActivity(Intent(this, UserAssetUrlActivity::class.java).putExtra("assetId", guid))
            },
            onRemoveAsset = { guid, name ->
                viewModel.removeAsset(guid, name, extDir)
            }
        )
    }

    override fun onResume() {
        super.onResume()
        viewModel.reload(extDir)
    }

    private fun showFileChooser() {
        launchFileChooser { uri ->
            if (uri == null) {
                return@launchFileChooser
            }

            val assetId = Utils.getUuid()
            runCatching {
                val assetItem = AssetUrlItem(
                    getCursorName(uri) ?: uri.toString(),
                    "file"
                )

                val assetList = MmkvManager.decodeAssetUrls()
                if (assetList.any { it.assetUrl.remarks == assetItem.remarks && it.guid != assetId }) {
                    toast(R.string.msg_remark_is_duplicate)
                } else {
                    MmkvManager.encodeAsset(assetId, assetItem)
                    copyFile(uri)
                }
            }.onFailure {
                toastError(R.string.toast_asset_copy_failed)
                MmkvManager.removeAssetUrl(assetId)
            }
        }
    }

    private fun copyFile(uri: Uri): String {
        val targetFile = File(extDir, getCursorName(uri) ?: uri.toString())
        contentResolver.openInputStream(uri).use { inputStream ->
            targetFile.outputStream().use { fileOut ->
                inputStream?.copyTo(fileOut)
                toastSuccess(R.string.toast_success)
                viewModel.reload(extDir)
            }
        }
        return targetFile.path
    }

    private fun getCursorName(uri: Uri): String? = try {
        contentResolver.query(uri, null, null, null, null)?.let { cursor ->
            cursor.run {
                if (moveToFirst()) getString(getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
                else null
            }.also { cursor.close() }
        }
    } catch (e: Exception) {
        LogUtil.e(AppConfig.TAG, "Failed to get cursor name", e)
        null
    }

    private fun importAssetFromQRcode(): Boolean {
        launchQRCodeScanner { scanResult ->
            if (scanResult != null) {
                importAsset(scanResult)
            }
        }
        return true
    }

    private fun importAsset(url: String?): Boolean {
        try {
            if (!Utils.isValidUrl(url)) {
                toast(R.string.toast_invalid_url)
                return false
            }
            startActivity(
                Intent(this, UserAssetUrlActivity::class.java)
                    .putExtra(UserAssetUrlActivity.ASSET_URL_QRCODE, url)
            )
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to import asset from URL", e)
            return false
        }
        return true
    }
}

@Composable
internal fun UserAssetScreen(
    uiState: UserAssetUiState,
    isLoading: Boolean,
    geoFilesSource: String,
    geoFilesSourcesList: List<String>,
    onBackClick: () -> Unit,
    onGeoSourceSelected: (String) -> Unit,
    onAddFileClick: () -> Unit,
    onAddUrlClick: () -> Unit,
    onAddQrcodeClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onEditAsset: (String) -> Unit,
    onRemoveAsset: (String, String) -> Unit
) {
    var showAddMenu by rememberSaveable { mutableStateOf(false) }
    var deleteTarget by rememberSaveable(stateSaver = AssetDeleteTarget.Saver) { mutableStateOf<AssetDeleteTarget?>(null) }
    val deleteBackdropSource = rememberBackdropBlurSource()
    var deletePopupActive by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val is24Hour = DateFormat.is24HourFormat(context)
    val dateFormatter = remember(locale, is24Hour) {
        val skeleton = if (is24Hour) "yMMMdHm" else "yMMMdhm"
        SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.backdropBlurSource(
                deleteBackdropSource,
                enabled = deleteTarget != null || deletePopupActive,
            ),
            contentWindowInsets = WindowInsets(0),
            topBar = {
                AppTopBar(
                    title = stringResource(R.string.title_user_asset_setting),
                    onBackClick = onBackClick,
                    isLoading = isLoading,
                    actions = {
                        Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                            MotionIconButton(onClick = { showAddMenu = true }) {
                                MotionIcon(R.drawable.ic_add_24dp, contentDescription = stringResource(R.string.acc_add_asset))
                            }
                            TranslucentDropdownMenu(
                                expanded = showAddMenu,
                                onDismissRequest = { showAddMenu = false },
                                offset = DpOffset(x = 0.dp, y = 0.dp),
                                modifier = Modifier.wrapContentWidth(Alignment.End)
                            ) {
                                AppDropdownMenuItems(
                                    items = AddAssetMenuAction.entries,
                                    labelRes = { it.labelRes },
                                    iconRes = { it.iconRes },
                                ) { action ->
                                    showAddMenu = false
                                    when (action) {
                                        AddAssetMenuAction.File -> onAddFileClick()
                                        AddAssetMenuAction.Url -> onAddUrlClick()
                                        AddAssetMenuAction.QRCode -> onAddQrcodeClick()
                                    }
                                }
                            }
                        }
                        MotionIconButton(onClick = onDownloadClick) {
                            MotionIcon(R.drawable.ic_cloud_download_24dp, contentDescription = stringResource(R.string.acc_download_file))
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScrollbar(listState),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = 8.dp,
                    end = 12.dp,
                    bottom = navBottomPadding + 16.dp,
                )
            ) {
                item(key = "geo_source") {
                    SettingsListItem(
                        title = stringResource(R.string.asset_geo_files_sources),
                        entries = geoFilesSourcesList,
                        values = geoFilesSourcesList,
                        selectedValue = geoFilesSource,
                        onSelected = { onGeoSourceSelected(it) }
                    )
                }
                item(key = "assets_section_header") {
                    Text(
                        text = stringResource(R.string.title_user_asset_setting),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
                itemsIndexed(
                    items = uiState.assets,
                    key = { _, item -> item.guid },
                    contentType = { _, _ -> "asset_card" },
                ) { index, item ->
                    AssetBubbleCard(
                        index = index,
                        item = item,
                        fileMetadata = uiState.fileMetadata[item.guid],
                        dateFormatter = dateFormatter,
                        isDownloading = uiState.downloadingItem == item.assetUrl.remarks,
                        onEdit = { onEditAsset(item.guid) },
                        onDeleteClick = {
                            deleteTarget = AssetDeleteTarget(item.guid, item.assetUrl.remarks)
                        }
                    )
                }
            }
        }

        SlideUpDeleteConfirmPopup(
            visible = deleteTarget != null,
            message = stringResource(R.string.confirm_delete_asset_file),
            itemName = deleteTarget?.name,
            onConfirm = {
                val asset = deleteTarget
                deleteTarget = null
                if (asset != null) {
                    onRemoveAsset(asset.guid, asset.name)
                }
            },
            onDismiss = { deleteTarget = null },
            backdropSource = deleteBackdropSource,
            onActiveChanged = { deletePopupActive = it },
        )
    }
}

private val AssetBubbleShape = RoundedCornerShape(18.dp)
private val AssetBubbleDarkBackground = Color(0xFF141418)
private val AssetBubbleDarkBorder = Color(0xFF282830)
private val AssetBubbleLightBackground = Color(0xFFF3F3F7)
private val AssetBubbleLightBorder = Color(0xFFDCDCE6)
private val AssetStripDarkBg = Color(0xFFA0A0AA)
private val AssetStripLightBg = Color(0xFFD0D0D8)
private val AssetStripText = Color(0xFF222228)

@Composable
internal fun AssetBubbleCard(
    index: Int,
    item: AssetUrlCache,
    fileMetadata: AssetFileMetadata?,
    dateFormatter: SimpleDateFormat,
    isDownloading: Boolean = false,
    onEdit: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDarkTheme = LocalDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    val containerColor = if (isDarkTheme) AssetBubbleDarkBackground else AssetBubbleLightBackground
    val borderColor = if (isDarkTheme) AssetBubbleDarkBorder else AssetBubbleLightBorder
    val stripBgColor = if (isDarkTheme) AssetStripDarkBg else AssetStripLightBg
    val stripLabel = stringResource(R.string.asset_strip_label, index + 1)
    val notFoundLabel = stringResource(R.string.msg_file_not_found)

    val propertiesText = remember(fileMetadata, notFoundLabel, dateFormatter) {
        if (fileMetadata != null) {
            val fileSize = Formatter.formatFileSize(context, fileMetadata.length)
            val formattedDate = dateFormatter.format(Date(fileMetadata.lastModified))
            "$fileSize  •  $formattedDate"
        } else {
            notFoundLabel
        }
    }
    val hasUrl = item.assetUrl.url != "file" && item.assetUrl.url.isNotBlank()
    val showEditButton = item.assetUrl.locked != true && item.assetUrl.url != "file"
    val displayName = item.assetUrl.remarks.ifBlank { "-" }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("asset_card_${item.guid}")
            .tactileClick(pressedScale = 0.98f, overshootScale = 1.0f)
            .clip(AssetBubbleShape)
            .background(containerColor)
            .border(width = 1.dp, color = borderColor, shape = AssetBubbleShape)
    ) {
        LeftStripBubbleFrame(
            stripWidth = 28.dp,
            minBubbleHeight = 88.dp,
            strip = {
                Box(
                    modifier = Modifier
                        .background(stripBgColor)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stripLabel,
                        modifier = Modifier.rotateCounterClockwise90(),
                        color = AssetStripText,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp,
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
                            painter = painterResource(R.drawable.ic_file_24dp),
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
                            maxLines = 2,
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
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = item.assetUrl.url,
                                modifier = Modifier.weight(1f),
                                style = typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_description_24dp),
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = propertiesText,
                            modifier = Modifier.weight(1f),
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (isDownloading) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            color = colors.secondary,
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (showEditButton) {
                            MotionIconButton(
                                onClick = onEdit,
                                modifier = Modifier.testTag("asset_edit_button_${item.guid}"),
                            ) {
                                MotionIcon(
                                    iconRes = R.drawable.ic_edit_24dp,
                                    contentDescription = stringResource(R.string.acc_edit),
                                    modifier = Modifier.size(18.dp),
                                    tint = colors.onSurfaceVariant,
                                )
                            }
                        }
                        MotionIconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier.testTag("asset_delete_button_${item.guid}"),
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

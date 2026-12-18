package com.v2ray.ang.ui.mobile

import android.content.Intent
import android.os.Bundle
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
import androidx.compose.ui.res.stringArrayResource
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
import com.v2ray.ang.dto.entities.RulesetItem
import com.v2ray.ang.enums.RoutingType
import com.v2ray.ang.ui.mobile.base.HelperBaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppDropdownMenuItems
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.LeftStripBubbleFrame
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.MotionIcon
import com.v2ray.ang.ui.mobile.compose.MotionIconButton
import com.v2ray.ang.ui.mobile.compose.ReorderableListItem
import com.v2ray.ang.ui.mobile.compose.SelectListDialog
import com.v2ray.ang.ui.mobile.compose.SettingsListItem
import com.v2ray.ang.ui.mobile.compose.TranslucentDropdownMenu
import com.v2ray.ang.ui.mobile.compose.colorConfigType
import com.v2ray.ang.ui.mobile.compose.rotateCounterClockwise90
import com.v2ray.ang.ui.mobile.compose.tactileClick
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.vm.RoutingSettingsViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import com.v2ray.ang.vm.RoutingEditRepository

private enum class RoutingMenuAction(@StringRes val labelRes: Int, @DrawableRes val iconRes: Int) {
    ImportPredefined(R.string.routing_settings_import_predefined_rulesets, R.drawable.ic_routing_24dp),
    ImportClipboard(R.string.routing_settings_import_rulesets_from_clipboard, R.drawable.ic_clipboard_paste_24dp),
    ImportQRCode(R.string.routing_settings_import_rulesets_from_qrcode, R.drawable.ic_scan_24dp),
    ExportClipboard(R.string.routing_settings_export_rulesets_to_clipboard, R.drawable.ic_export_all_24dp)
}

private enum class RoutingPreset(val type: RoutingType, @StringRes val labelRes: Int) {
    ChinaWhitelist(RoutingType.WHITE, R.string.routing_preset_china_whitelist),
    ChinaBlacklist(RoutingType.BLACK, R.string.routing_preset_china_blacklist),
    Global(RoutingType.GLOBAL, R.string.routing_preset_global),
    IranWhitelist(RoutingType.WHITE_IRAN, R.string.routing_preset_iran_whitelist),
    RussiaWhitelist(RoutingType.WHITE_RUSSIA, R.string.routing_preset_russia_whitelist)
}

class RoutingSettingActivity : HelperBaseComponentActivity() {
    private val viewModel: RoutingSettingsViewModel by viewModels {
        viewModelFactory {
            initializer { RoutingSettingsViewModel(application, RoutingEditRepository()) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    @Composable
    override fun ScreenContent() {
        RoutingSettingScreen(
            viewModel = viewModel,
            onBackClick = { finish() },
            onAddRule = { startActivity(Intent(this, RoutingEditActivity::class.java)) },
            onEditRule = { position, id ->
                // PattNG: with the rule's id, by which the editor finds it, the list's order having maybe changed since.
                startActivity(Intent(this, RoutingEditActivity::class.java).putExtra("position", position).putExtra(EXTRA_RULE_ID, id))
            },
            onDomainStrategySelected = { value -> viewModel.setDomainStrategy(value) },
            onImportPredefined = { type -> viewModel.importPredefined(type) },
            onImportClipboard = { viewModel.importFromClipboard() },
            onImportQRcode = { importQRcode() },
            onExportClipboard = { viewModel.exportToClipboard() }
        )
    }

    override fun onResume() {
        super.onResume()
        viewModel.reload()
    }

    private fun importQRcode() {
        launchQRCodeScanner { scanResult ->
            if (scanResult != null) {
                viewModel.importRulesets(scanResult)
            }
        }
    }
}

@Composable
fun RoutingSettingScreen(
    viewModel: RoutingSettingsViewModel,
    onBackClick: () -> Unit,
    onAddRule: () -> Unit,
    onEditRule: (position: Int, id: String) -> Unit,
    onDomainStrategySelected: (String) -> Unit,
    onImportPredefined: (RoutingType) -> Unit,
    onImportClipboard: () -> Unit,
    onImportQRcode: () -> Unit,
    onExportClipboard: () -> Unit
) {
    val rulesets by viewModel.rulesetsFlow.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val domainStrategy by viewModel.domainStrategy.collectAsStateWithLifecycle()
    var showMenu by remember { mutableStateOf(false) }
    var showPresetDialog by remember { mutableStateOf(false) }

    val domainStrategies = stringArrayResource(R.array.routing_domain_strategy).toList()
    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        // Lazy list indices include the preceding non-rule content, so resolve the stable rule keys.
        // PattNG: by the ids, which the view model finds in the list it holds.
        viewModel.move(from.key as? String ?: return@rememberReorderableLazyListState, to.key as? String ?: return@rememberReorderableLazyListState)
    }
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            AppTopBar(
                title = stringResource(R.string.routing_settings_title),
                onBackClick = onBackClick,
                isLoading = isLoading,
                actions = {
                    MotionIconButton(onClick = onAddRule) {
                        MotionIcon(
                            R.drawable.ic_add_24dp,
                            contentDescription = stringResource(R.string.acc_add_rule)
                        )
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
                            AppDropdownMenuItems(
                                items = RoutingMenuAction.entries,
                                labelRes = { it.labelRes },
                                iconRes = { it.iconRes },
                            ) { action ->
                                showMenu = false
                                when (action) {
                                    RoutingMenuAction.ImportPredefined -> showPresetDialog = true
                                    RoutingMenuAction.ImportClipboard -> onImportClipboard()
                                    RoutingMenuAction.ImportQRCode -> onImportQRcode()
                                    RoutingMenuAction.ExportClipboard -> onExportClipboard()
                                }
                            }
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
            contentPadding = PaddingValues(top = 8.dp, bottom = navBottomPadding + 16.dp),
        ) {
            item(key = "domain_strategy") {
                SettingsListItem(
                    title = stringResource(R.string.routing_settings_domain_strategy),
                    entries = domainStrategies,
                    values = domainStrategies,
                    selectedValue = domainStrategy,
                    onSelected = { onDomainStrategySelected(it) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            item(key = "rules_header") {
                Text(
                    text = stringResource(R.string.routing_settings_rule_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            itemsIndexed(
                items = rulesets,
                key = { _, ruleset -> ruleset.id }
            ) { index, ruleset ->
                ReorderableItem(reorderableState, key = ruleset.id) { isDragging ->
                    ReorderableListItem(
                        scope = this,
                        isDragging = isDragging
                    ) {
                        RoutingRuleBubbleCard(
                            index = index,
                            ruleset = ruleset,
                            onEdit = { onEditRule(index, ruleset.id) },
                            onEnabledChange = { checked ->
                                viewModel.update(ruleset.copy(enabled = checked))
                            },
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }
            }
        }
    }


    if (showPresetDialog) {
        SelectListDialog(
            title = stringResource(R.string.routing_settings_import_predefined_rulesets),
            options = RoutingPreset.entries,
            optionText = { stringResource(it.labelRes) },
            onSelected = { preset ->
                showPresetDialog = false
                onImportPredefined(preset.type)
            },
            onDismiss = { showPresetDialog = false }
        )
    }
}

private val RuleBubbleShape = RoundedCornerShape(18.dp)
private val RuleBubbleDarkBackground = Color(0xFF141418)
private val RuleBubbleDarkBorder = Color(0xFF282830)
private val RuleBubbleLightBackground = Color(0xFFF3F3F7)
private val RuleBubbleLightBorder = Color(0xFFDCDCE6)
private val RuleStripDarkBg = Color(0xFFA0A0AA)
private val RuleStripLightBg = Color(0xFFD0D0D8)
private val RuleStripText = Color(0xFF222228)

@Composable
internal fun RoutingRuleBubbleCard(
    index: Int,
    ruleset: RulesetItem,
    onEdit: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDarkTheme = LocalDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    val containerColor = if (isDarkTheme) RuleBubbleDarkBackground else RuleBubbleLightBackground
    val borderColor = if (isDarkTheme) RuleBubbleDarkBorder else RuleBubbleLightBorder
    val stripBgColor = if (isDarkTheme) RuleStripDarkBg else RuleStripLightBg
    val stripLabel = stringResource(R.string.rule_strip_label, index + 1)
    val domainIpInfo = (ruleset.domain ?: ruleset.ip ?: ruleset.process ?: ruleset.port)?.toString().orEmpty()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("routing_rule_card_${ruleset.id}")
            .tactileClick(pressedScale = 0.98f, overshootScale = 1.0f)
            .clip(RuleBubbleShape)
            .background(containerColor)
            .border(width = 1.dp, color = borderColor, shape = RuleBubbleShape)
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
                        color = RuleStripText,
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
                        Text(
                            text = ruleset.remarks.orEmpty().ifBlank { "-" },
                            modifier = Modifier.weight(1f, fill = false),
                            style = typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                lineHeight = 18.sp,
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (ruleset.locked == true) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                painter = painterResource(R.drawable.ic_lock_24dp),
                                contentDescription = stringResource(R.string.acc_locked),
                                modifier = Modifier.size(15.dp),
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    }

                    if (domainIpInfo.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = domainIpInfo,
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!ruleset.outboundTag.isNullOrEmpty()) {
                            Text(
                                text = ruleset.outboundTag,
                                style = typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorConfigType,
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        MotionIconButton(onClick = onEdit) {
                            MotionIcon(
                                iconRes = R.drawable.ic_edit_24dp,
                                contentDescription = stringResource(R.string.acc_edit),
                                modifier = Modifier.size(18.dp),
                                tint = colors.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = ruleset.enabled ?: false,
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
                }
            },
            rightTop = null,
            rightBottom = null,
        )
    }
}

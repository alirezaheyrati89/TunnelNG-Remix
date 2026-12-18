package com.v2ray.ang.ui.mobile

import TNG.R
import android.os.Build
import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.AppConfig.VPN
import com.v2ray.ang.handler.AppLocaleManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.MmkvManager.rememberMmkvBool
import com.v2ray.ang.handler.MmkvManager.rememberMmkvString
import com.v2ray.ang.handler.SettingsChangeManager
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.SettingsCategoryHeaderItem
import com.v2ray.ang.ui.mobile.compose.SettingsListItem
import com.v2ray.ang.ui.mobile.compose.SettingsSegmentPosition
import com.v2ray.ang.ui.mobile.compose.SettingsSliderItem
import com.v2ray.ang.ui.mobile.compose.SettingsSwitchItem
import com.v2ray.ang.ui.mobile.compose.SettingsTextBoxItem
import com.v2ray.ang.ui.mobile.compose.ThemeManager
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.vm.SettingsViewModel
import kotlinx.coroutines.launch

class SettingsActivity : BaseComponentActivity() {

    private val viewModel: SettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.refreshSystemVpnSettingsAvailability()
            }
        }
    }

    @Composable
    override fun ScreenContent() {
        SettingsScreen(
            viewModel = viewModel,
            onBackClick = { finish() },
            onModeHelpClicked = { viewModel.openModeHelp(this) },
            onSystemVpnSettingsClicked = { viewModel.openSystemVpnSettings(this) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBackClick: () -> Unit,
    onModeHelpClicked: () -> Unit,
    onSystemVpnSettingsClicked: () -> Unit
) {
    val listState = rememberLazyListState()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val systemVpnSettingsAvailable by viewModel.systemVpnSettingsAvailable.collectAsStateWithLifecycle()
    val aetherListenPort by viewModel.aetherListenPort.collectAsStateWithLifecycle()

    // None of the settings categories start open by default.
    var uiSettingsExpanded by rememberSaveable { mutableStateOf(false) }
    var vpnSettingsExpanded by rememberSaveable { mutableStateOf(false) }
    var coreSettingsExpanded by rememberSaveable { mutableStateOf(false) }
    var muxSettingsExpanded by rememberSaveable { mutableStateOf(false) }
    var observatorySettingsExpanded by rememberSaveable { mutableStateOf(false) }
    var advancedSettingsExpanded by rememberSaveable { mutableStateOf(false) }
    var modeSettingsExpanded by rememberSaveable { mutableStateOf(false) }

    var localDns by rememberMmkvBool(AppConfig.PREF_LOCAL_DNS_ENABLED, true)
    var fakeDns by rememberMmkvBool(AppConfig.PREF_FAKE_DNS_ENABLED, true)
    var appendHttpProxy by rememberMmkvBool(AppConfig.PREF_APPEND_HTTP_PROXY, false)
    var vpnDns by rememberMmkvString(AppConfig.PREF_VPN_DNS, "")
    var vpnBypassLan by rememberMmkvString(AppConfig.PREF_VPN_BYPASS_LAN, AppConfig.DEFAULT_VPN_BYPASS_LAN)
    var vpnInterfaceAddress by rememberMmkvString(AppConfig.PREF_VPN_INTERFACE_ADDRESS_CONFIG_INDEX, "0")
    var vpnMtu by rememberMmkvString(AppConfig.PREF_VPN_MTU, "")

    var mux by rememberMmkvBool(AppConfig.PREF_MUX_ENABLED, false)
    var muxConcurrency by rememberMmkvString(AppConfig.PREF_MUX_CONCURRENCY, "8")
    var muxXudpConcurrency by rememberMmkvString(AppConfig.PREF_MUX_XUDP_CONCURRENCY, AppConfig.DEFAULT_MUX_XUDP_CONCURRENCY)
    var muxXudpQuic by rememberMmkvString(AppConfig.PREF_MUX_XUDP_QUIC, "reject")

    var hysteriaPortHoppingInterval by rememberMmkvString(AppConfig.PREF_HYSTERIA_PORT_HOPPING_INTERVAL, "30")
    var observatoryLeastPingInterval by rememberMmkvString(AppConfig.PREF_OBSERVATORY_LEAST_PING_INTERVAL, AppConfig.OBSERVATORY_LEAST_PING_INTERVAL)
    var observatoryLeastLoadInterval by rememberMmkvString(AppConfig.PREF_OBSERVATORY_LEAST_LOAD_INTERVAL, AppConfig.OBSERVATORY_LEAST_LOAD_INTERVAL)
    var observatoryLeastLoadMethod by rememberMmkvString(AppConfig.PREF_OBSERVATORY_LEAST_LOAD_METHOD, AppConfig.OBSERVATORY_LEAST_LOAD_METHOD)
    var observatoryLeastLoadSampling by rememberMmkvString(AppConfig.PREF_OBSERVATORY_LEAST_LOAD_SAMPLING, AppConfig.OBSERVATORY_LEAST_LOAD_SAMPLING)
    var observatoryLeastLoadTimeout by rememberMmkvString(AppConfig.PREF_OBSERVATORY_LEAST_LOAD_TIMEOUT, AppConfig.OBSERVATORY_LEAST_LOAD_TIMEOUT)

    var mode by rememberMmkvString(AppConfig.PREF_MODE, VPN)
    var enableRootMode by rememberMmkvBool(AppConfig.PREF_ROOT_MODE_ENABLE, false)
    var lanSharing by rememberMmkvBool(AppConfig.PREF_ROOT_LAN_SHARING, false)

    var hevTunLogLevel by rememberMmkvString(AppConfig.PREF_HEV_TUNNEL_LOGLEVEL, AppConfig.DEFAULT_HEV_TUNNEL_LOGLEVEL)
    var hevTunRwTimeout by rememberMmkvString(AppConfig.PREF_HEV_TUNNEL_RW_TIMEOUT, "")
    var useHevTun by rememberMmkvBool(AppConfig.PREF_USE_HEV_TUNNEL, false)

    var enableLocalProxy by rememberMmkvBool(AppConfig.PREF_ENABLE_LOCAL_PROXY, true)
    var socksPort by rememberMmkvString(AppConfig.PREF_SOCKS_PORT, "")
    var dynamicSocksPort by rememberMmkvBool(AppConfig.PREF_DYNAMIC_SOCKS_PORT, false)
    var socksUsername by rememberMmkvString(AppConfig.PREF_SOCKS_USERNAME, "")
    var socksPassword by rememberMmkvString(AppConfig.PREF_SOCKS_PASSWORD, "")
    var socksEnableUdp by rememberMmkvBool(AppConfig.PREF_SOCKS_ENABLE_UDP, AppConfig.DEFAULT_SOCKS_ENABLE_UDP)
    var proxySharing by rememberMmkvBool(AppConfig.PREF_PROXY_SHARING, false)

    var speedEnabled by rememberMmkvBool(AppConfig.PREF_SPEED_ENABLED, AppConfig.DEFAULT_SPEED_ENABLED)
    var confirmRemove by rememberMmkvBool(AppConfig.PREF_CONFIRM_REMOVE, false)
    var doubleColumnDisplay by rememberMmkvBool(AppConfig.PREF_DOUBLE_COLUMN_DISPLAY, false)
    var groupAllDisplay by rememberMmkvBool(AppConfig.PREF_GROUP_ALL_DISPLAY, false)
    var language by remember {
        mutableStateOf(
            MmkvManager.decodeSettingsString(AppConfig.PREF_LANGUAGE, "auto") ?: "auto"
        )
    }
    var uiModeNight by rememberMmkvString(AppConfig.PREF_UI_MODE_NIGHT, "0")
    var dynamicColor by rememberMmkvBool(AppConfig.PREF_DYNAMIC_COLOR, true)
    var disableBlur by rememberMmkvBool(AppConfig.PREF_DISABLE_BLUR, false)

    var ipv6Enabled by rememberMmkvBool(AppConfig.PREF_IPV6_ENABLED, AppConfig.DEFAULT_IPV6_ENABLED)
    var preferIpv6 by rememberMmkvBool(AppConfig.PREF_PREFER_IPV6, false)
    var sniffingEnabled by rememberMmkvBool(AppConfig.PREF_SNIFFING_ENABLED, true)
    var routeOnlyEnabled by rememberMmkvBool(AppConfig.PREF_ROUTE_ONLY_ENABLED, false)
    var remoteDns by rememberMmkvString(AppConfig.PREF_REMOTE_DNS, "")
    var domesticDns by rememberMmkvString(AppConfig.PREF_DOMESTIC_DNS, "")
    var dnsParallelQuery by rememberMmkvBool(AppConfig.PREF_DNS_PARALLEL_QUERY, false)
    var dnsServeStale by rememberMmkvBool(AppConfig.PREF_DNS_SERVE_STALE, false)
    var validateRegion by rememberMmkvBool(AppConfig.PREF_DNS_VALIDATE_REGION, false)
    var dnsHosts by rememberMmkvString(AppConfig.PREF_DNS_HOSTS, "")
    var coreLogLevel by rememberMmkvString(AppConfig.PREF_LOGLEVEL, "warning")
    var outboundResolveMethod by rememberMmkvString(AppConfig.PREF_OUTBOUND_DOMAIN_RESOLVE_METHOD, AppConfig.DEFAULT_OUTBOUND_DOMAIN_RESOLVE_METHOD)

    var isBooted by rememberMmkvBool(AppConfig.PREF_IS_BOOTED, false)
    var delayTestUrl by rememberMmkvString(AppConfig.PREF_DELAY_TEST_URL, "")
    var realPingConcurrency by rememberMmkvString(AppConfig.PREF_REAL_PING_CONCURRENCY, AppConfig.DEFAULT_REAL_PING_CONCURRENCY)
    var ipApiUrl by rememberMmkvString(AppConfig.PREF_IP_API_URL, "")

    val isVpn = mode == VPN
    val hevTunEnabled = isVpn && useHevTun
    // the core also keeps the local proxy for the root mode and its LAN sharing, which reach it through HEV
    val localProxyForced = hevTunEnabled || enableRootMode || lanSharing
    val effectiveLocalProxy = enableLocalProxy || localProxyForced

    val dynamicColorSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    LaunchedEffect(dynamicColorSupported) {
        if (!dynamicColorSupported && dynamicColor) {
            dynamicColor = false
            ThemeManager.setDynamicColorEnabled(false)
        }
    }

    val languageEntries = stringArrayResource(R.array.language_select).toList()
    val languageValues = stringArrayResource(R.array.language_select_value).toList()
    val uiModeNightEntries = stringArrayResource(R.array.ui_mode_night).toList()
    val uiModeNightValues = stringArrayResource(R.array.ui_mode_night_value).toList()
    val bypassLanEntries = stringArrayResource(R.array.vpn_bypass_lan).toList()
    val bypassLanValues = stringArrayResource(R.array.vpn_bypass_lan_value).toList()
    val interfaceAddrEntries = stringArrayResource(R.array.vpn_interface_address).toList()
    val interfaceAddrValues = stringArrayResource(R.array.vpn_interface_address_value).toList()
    val hevLogEntries = stringArrayResource(R.array.hev_tunnel_loglevel).toList()
    val hevLogValues = stringArrayResource(R.array.hev_tunnel_loglevel).toList()
    val coreLogLevelEntries = stringArrayResource(R.array.core_loglevel).toList()
    val coreLogLevelValues = stringArrayResource(R.array.core_loglevel).toList()
    val outboundResolveEntries = stringArrayResource(R.array.outbound_domain_resolve_method).toList()
    val outboundResolveValues = stringArrayResource(R.array.outbound_domain_resolve_method_value).toList()
    val xudpQuicEntries = stringArrayResource(R.array.mux_xudp_quic_entries).toList()
    val xudpQuicValues = stringArrayResource(R.array.mux_xudp_quic_value).toList()
    val observatoryLeastLoadMethodEntries = stringArrayResource(R.array.observatory_least_load_method).toList()
    val observatoryLeastLoadMethodValues = stringArrayResource(R.array.observatory_least_load_method).toList()
    val modeEntries = stringArrayResource(R.array.mode_entries).toList()
    val modeValues = stringArrayResource(R.array.mode_value).toList()

    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            AppTopBar(
                title = stringResource(R.string.title_settings),
                onBackClick = onBackClick,
                isLoading = isLoading
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScrollbar(listState),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 12.dp,
                end = 16.dp,
                bottom = 24.dp + navBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            uiSettingsCategorySection(
                expanded = uiSettingsExpanded,
                onExpandedChange = { uiSettingsExpanded = it },
                speedEnabled = speedEnabled,
                onSpeedEnabledChange = { speedEnabled = it },
                confirmRemove = confirmRemove,
                onConfirmRemoveChange = { confirmRemove = it },
                doubleColumnDisplay = doubleColumnDisplay,
                onDoubleColumnDisplayChange = {
                    doubleColumnDisplay = it
                    SettingsChangeManager.makeSetupGroupTab()
                },
                groupAllDisplay = groupAllDisplay,
                onGroupAllDisplayChange = {
                    groupAllDisplay = it
                    SettingsChangeManager.makeSetupGroupTab()
                },
                dynamicColor = dynamicColor,
                dynamicColorSupported = dynamicColorSupported,
                onDynamicColorChange = {
                    dynamicColor = it
                    ThemeManager.setDynamicColorEnabled(it)
                },
                disableBlur = disableBlur,
                onDisableBlurChange = {
                    disableBlur = it
                    ThemeManager.setBlurDisabled(it)
                },
                language = language,
                languageEntries = languageEntries,
                languageValues = languageValues,
                onLanguageSelected = {
                    language = it
                    AppLocaleManager.setApplicationLanguage(it)
                },
                uiModeNight = uiModeNight,
                uiModeNightEntries = uiModeNightEntries,
                uiModeNightValues = uiModeNightValues,
                onUiModeNightSelected = {
                    uiModeNight = it
                    ThemeManager.setThemeMode(it)
                },
            )

            settingsCategorySpacer("spacer_after_ui")

            vpnSettingsCategorySection(
                expanded = vpnSettingsExpanded,
                onExpandedChange = { vpnSettingsExpanded = it },
                isVpn = isVpn,
                hevTunEnabled = hevTunEnabled,
                effectiveLocalProxy = effectiveLocalProxy,
                ipv6Enabled = ipv6Enabled,
                onIpv6EnabledChange = { ipv6Enabled = it },
                preferIpv6 = preferIpv6,
                onPreferIpv6Change = { preferIpv6 = it },
                localDns = localDns,
                onLocalDnsChange = { localDns = it },
                fakeDns = fakeDns,
                onFakeDnsChange = { fakeDns = it },
                vpnDns = vpnDns,
                onVpnDnsChange = { vpnDns = it },
                appendHttpProxy = appendHttpProxy,
                onAppendHttpProxyChange = { appendHttpProxy = it },
                vpnBypassLan = vpnBypassLan,
                bypassLanEntries = bypassLanEntries,
                bypassLanValues = bypassLanValues,
                onVpnBypassLanSelected = { vpnBypassLan = it },
                vpnInterfaceAddress = vpnInterfaceAddress,
                interfaceAddrEntries = interfaceAddrEntries,
                interfaceAddrValues = interfaceAddrValues,
                onVpnInterfaceAddressSelected = { vpnInterfaceAddress = it },
                vpnMtu = vpnMtu,
                onVpnMtuChange = { vpnMtu = it },
                useHevTun = useHevTun,
                onUseHevTunChange = {
                    useHevTun = it
                    if (it && !enableLocalProxy) {
                        enableLocalProxy = true
                    }
                },
                hevTunLogLevel = hevTunLogLevel,
                hevLogEntries = hevLogEntries,
                hevLogValues = hevLogValues,
                onHevTunLogLevelSelected = { hevTunLogLevel = it },
                hevTunRwTimeout = hevTunRwTimeout,
                onHevTunRwTimeoutChange = { hevTunRwTimeout = it },
            )

            settingsCategorySpacer("spacer_after_vpn")

            coreSettingsCategorySection(
                expanded = coreSettingsExpanded,
                onExpandedChange = { coreSettingsExpanded = it },
                localProxyForced = localProxyForced,
                effectiveLocalProxy = effectiveLocalProxy,
                sniffingEnabled = sniffingEnabled,
                onSniffingEnabledChange = { sniffingEnabled = it },
                routeOnlyEnabled = routeOnlyEnabled,
                onRouteOnlyEnabledChange = { routeOnlyEnabled = it },
                enableLocalProxy = enableLocalProxy,
                onEnableLocalProxyChange = {
                    if (!localProxyForced) {
                        enableLocalProxy = it
                        if (!it && appendHttpProxy) {
                            appendHttpProxy = false
                        }
                    }
                },
                proxySharing = proxySharing,
                onProxySharingChange = { proxySharing = it },
                dynamicSocksPort = dynamicSocksPort,
                onDynamicSocksPortChange = { dynamicSocksPort = it },
                socksPort = socksPort,
                onSocksPortChange = { socksPort = it },
                socksUsername = socksUsername,
                onSocksUsernameChange = { socksUsername = it },
                socksPassword = socksPassword,
                onSocksPasswordChange = { socksPassword = it },
                socksEnableUdp = socksEnableUdp,
                onSocksEnableUdpChange = { socksEnableUdp = it },
                aetherListenPort = aetherListenPort,
                onAetherListenPortChange = viewModel::setAetherListenPort,
                remoteDns = remoteDns,
                onRemoteDnsChange = { remoteDns = it },
                domesticDns = domesticDns,
                onDomesticDnsChange = { domesticDns = it },
                dnsParallelQuery = dnsParallelQuery,
                onDnsParallelQueryChange = { dnsParallelQuery = it },
                dnsServeStale = dnsServeStale,
                onDnsServeStaleChange = { dnsServeStale = it },
                validateRegion = validateRegion,
                onValidateRegionChange = { validateRegion = it },
                dnsHosts = dnsHosts,
                onDnsHostsChange = { dnsHosts = it },
                coreLogLevel = coreLogLevel,
                coreLogLevelEntries = coreLogLevelEntries,
                coreLogLevelValues = coreLogLevelValues,
                onCoreLogLevelSelected = { coreLogLevel = it },
                outboundResolveMethod = outboundResolveMethod,
                outboundResolveEntries = outboundResolveEntries,
                outboundResolveValues = outboundResolveValues,
                onOutboundResolveMethodSelected = { outboundResolveMethod = it },
                hysteriaPortHoppingInterval = hysteriaPortHoppingInterval,
                onHysteriaPortHoppingIntervalChange = { hysteriaPortHoppingInterval = it },
            )

            settingsCategorySpacer("spacer_after_core")

            muxSettingsCategorySection(
                expanded = muxSettingsExpanded,
                onExpandedChange = { muxSettingsExpanded = it },
                mux = mux,
                onMuxChange = { mux = it },
                muxConcurrency = muxConcurrency,
                onMuxConcurrencyChange = { muxConcurrency = it },
                muxXudpConcurrency = muxXudpConcurrency,
                onMuxXudpConcurrencyChange = { muxXudpConcurrency = it },
                muxXudpQuic = muxXudpQuic,
                onMuxXudpQuicChange = { muxXudpQuic = it },
                xudpQuicEntries = xudpQuicEntries,
                xudpQuicValues = xudpQuicValues,
            )

            settingsCategorySpacer("spacer_after_mux")

            observatorySettingsCategorySection(
                expanded = observatorySettingsExpanded,
                onExpandedChange = { observatorySettingsExpanded = it },
                viewModel = viewModel,
                leastPingInterval = observatoryLeastPingInterval,
                onLeastPingIntervalChange = { observatoryLeastPingInterval = it },
                leastLoadInterval = observatoryLeastLoadInterval,
                onLeastLoadIntervalChange = { observatoryLeastLoadInterval = it },
                leastLoadMethod = observatoryLeastLoadMethod,
                onLeastLoadMethodChange = { observatoryLeastLoadMethod = it },
                leastLoadSampling = observatoryLeastLoadSampling,
                onLeastLoadSamplingChange = { observatoryLeastLoadSampling = it },
                leastLoadTimeout = observatoryLeastLoadTimeout,
                onLeastLoadTimeoutChange = { observatoryLeastLoadTimeout = it },
                methodEntries = observatoryLeastLoadMethodEntries,
                methodValues = observatoryLeastLoadMethodValues,
            )

            settingsCategorySpacer("spacer_after_observatory")

            advancedSettingsCategorySection(
                expanded = advancedSettingsExpanded,
                onExpandedChange = { advancedSettingsExpanded = it },
                isBooted = isBooted,
                onIsBootedChange = { isBooted = it },
                systemVpnSettingsAvailable = systemVpnSettingsAvailable,
                onSystemVpnSettingsClicked = onSystemVpnSettingsClicked,
                delayTestUrl = delayTestUrl,
                onDelayTestUrlChange = { delayTestUrl = it },
                realPingConcurrency = realPingConcurrency,
                onRealPingConcurrencyChange = { realPingConcurrency = it },
                ipApiUrl = ipApiUrl,
                onIpApiUrlChange = { ipApiUrl = it },
            )

            settingsCategorySpacer("spacer_after_advanced")

            modeSettingsCategorySection(
                expanded = modeSettingsExpanded,
                onExpandedChange = { modeSettingsExpanded = it },
                viewModel = viewModel,
                mode = mode,
                onModeChange = { mode = it },
                modeEntries = modeEntries,
                modeValues = modeValues,
                onModeHelpClicked = onModeHelpClicked,
                enableRootMode = enableRootMode,
                onEnableRootModeChange = { enableRootMode = it },
                lanSharing = lanSharing,
                onLanSharingChange = { lanSharing = it },
            )

            item(key = "settings_bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

private fun LazyListScope.uiSettingsCategorySection(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    speedEnabled: Boolean,
    onSpeedEnabledChange: (Boolean) -> Unit,
    confirmRemove: Boolean,
    onConfirmRemoveChange: (Boolean) -> Unit,
    doubleColumnDisplay: Boolean,
    onDoubleColumnDisplayChange: (Boolean) -> Unit,
    groupAllDisplay: Boolean,
    onGroupAllDisplayChange: (Boolean) -> Unit,
    dynamicColor: Boolean,
    dynamicColorSupported: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    disableBlur: Boolean,
    onDisableBlurChange: (Boolean) -> Unit,
    language: String,
    languageEntries: List<String>,
    languageValues: List<String>,
    onLanguageSelected: (String) -> Unit,
    uiModeNight: String,
    uiModeNightEntries: List<String>,
    uiModeNightValues: List<String>,
    onUiModeNightSelected: (String) -> Unit,
) {
    item(key = "cat_ui_header", contentType = "category_header") {
        SettingsCategoryHeaderItem(
            icon = painterResource(R.drawable.ic_ui_settings_24dp),
            title = stringResource(R.string.title_ui_settings),
            summary = stringResource(R.string.summary_settings_cat_ui),
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            testTag = "settings_category_ui",
            modifier = settingsAnimateModifier(),
        )
    }

    if (expanded) {
        item(key = "ui_speed_enabled", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_speed_enabled),
                summary = stringResource(R.string.summary_pref_speed_enabled),
                checked = speedEnabled,
                onCheckedChange = onSpeedEnabledChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "ui_confirm_remove", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_confirm_remove),
                summary = stringResource(R.string.summary_pref_confirm_remove),
                checked = confirmRemove,
                onCheckedChange = onConfirmRemoveChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "ui_double_column", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_double_column_display),
                summary = stringResource(R.string.summary_pref_double_column_display),
                checked = doubleColumnDisplay,
                onCheckedChange = onDoubleColumnDisplayChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "ui_group_all", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_group_all_display),
                summary = stringResource(R.string.summary_pref_group_all_display),
                checked = groupAllDisplay,
                onCheckedChange = onGroupAllDisplayChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "ui_dynamic_color", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_dynamic_color),
                summary = stringResource(R.string.summary_pref_dynamic_color),
                checked = dynamicColor,
                enabled = dynamicColorSupported,
                onCheckedChange = onDynamicColorChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "ui_disable_blur", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_disable_blur),
                summary = stringResource(R.string.summary_pref_disable_blur),
                checked = disableBlur,
                onCheckedChange = onDisableBlurChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "ui_language", contentType = "list") {
            SettingsListItem(
                title = stringResource(R.string.title_language),
                entries = languageEntries,
                values = languageValues,
                selectedValue = language,
                onSelected = onLanguageSelected,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "ui_night_mode", contentType = "list") {
            SettingsListItem(
                title = stringResource(R.string.title_pref_ui_mode_night),
                entries = uiModeNightEntries,
                values = uiModeNightValues,
                selectedValue = uiModeNight,
                onSelected = onUiModeNightSelected,
                segmentPosition = SettingsSegmentPosition.Bottom,
                modifier = settingsAnimateModifier(),
            )
        }
    }
}

private fun LazyListScope.vpnSettingsCategorySection(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    isVpn: Boolean,
    hevTunEnabled: Boolean,
    effectiveLocalProxy: Boolean,
    ipv6Enabled: Boolean,
    onIpv6EnabledChange: (Boolean) -> Unit,
    preferIpv6: Boolean,
    onPreferIpv6Change: (Boolean) -> Unit,
    localDns: Boolean,
    onLocalDnsChange: (Boolean) -> Unit,
    fakeDns: Boolean,
    onFakeDnsChange: (Boolean) -> Unit,
    vpnDns: String,
    onVpnDnsChange: (String) -> Unit,
    appendHttpProxy: Boolean,
    onAppendHttpProxyChange: (Boolean) -> Unit,
    vpnBypassLan: String,
    bypassLanEntries: List<String>,
    bypassLanValues: List<String>,
    onVpnBypassLanSelected: (String) -> Unit,
    vpnInterfaceAddress: String,
    interfaceAddrEntries: List<String>,
    interfaceAddrValues: List<String>,
    onVpnInterfaceAddressSelected: (String) -> Unit,
    vpnMtu: String,
    onVpnMtuChange: (String) -> Unit,
    useHevTun: Boolean,
    onUseHevTunChange: (Boolean) -> Unit,
    hevTunLogLevel: String,
    hevLogEntries: List<String>,
    hevLogValues: List<String>,
    onHevTunLogLevelSelected: (String) -> Unit,
    hevTunRwTimeout: String,
    onHevTunRwTimeoutChange: (String) -> Unit,
) {
    item(key = "cat_vpn_header", contentType = "category_header") {
        SettingsCategoryHeaderItem(
            icon = painterResource(R.drawable.ic_vpn_settings_24dp),
            title = stringResource(R.string.title_vpn_settings),
            summary = stringResource(R.string.summary_settings_cat_vpn),
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            testTag = "settings_category_vpn",
            modifier = settingsAnimateModifier(),
        )
    }

    if (expanded) {
        item(key = "vpn_ipv6", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_ipv6_enabled),
                summary = stringResource(R.string.summary_pref_ipv6_enabled),
                checked = ipv6Enabled,
                onCheckedChange = onIpv6EnabledChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_prefer_ipv6", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_prefer_ipv6),
                summary = stringResource(R.string.summary_pref_prefer_ipv6),
                checked = preferIpv6,
                onCheckedChange = onPreferIpv6Change,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_local_dns", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_local_dns_enabled),
                summary = stringResource(R.string.summary_pref_local_dns_enabled),
                checked = localDns,
                enabled = isVpn,
                onCheckedChange = onLocalDnsChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_fake_dns", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_fake_dns_enabled),
                summary = stringResource(R.string.summary_pref_fake_dns_enabled),
                checked = fakeDns,
                enabled = isVpn && localDns,
                onCheckedChange = onFakeDnsChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_dns", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_vpn_dns),
                value = vpnDns,
                placeholder = AppConfig.DNS_VPN,
                enabled = isVpn && !localDns,
                onValueChanged = onVpnDnsChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_append_http_proxy", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_append_http_proxy),
                summary = stringResource(R.string.summary_pref_append_http_proxy),
                checked = appendHttpProxy,
                enabled = effectiveLocalProxy,
                onCheckedChange = onAppendHttpProxyChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_bypass_lan", contentType = "list") {
            SettingsListItem(
                title = stringResource(R.string.title_pref_vpn_bypass_lan),
                entries = bypassLanEntries,
                values = bypassLanValues,
                selectedValue = vpnBypassLan,
                enabled = isVpn,
                onSelected = onVpnBypassLanSelected,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_interface_address", contentType = "list") {
            SettingsListItem(
                title = stringResource(R.string.title_pref_vpn_interface_address),
                entries = interfaceAddrEntries,
                values = interfaceAddrValues,
                selectedValue = vpnInterfaceAddress,
                enabled = isVpn,
                onSelected = onVpnInterfaceAddressSelected,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_mtu", contentType = "slider") {
            SettingsSliderItem(
                title = stringResource(R.string.title_pref_vpn_mtu),
                value = vpnMtu,
                valueRange = 576f..9000f,
                defaultValueFallback = 1500f,
                enabled = isVpn,
                onValueChanged = onVpnMtuChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_use_hev_tunnel", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_use_hev_tunnel),
                summary = stringResource(R.string.summary_pref_use_hev_tunnel),
                checked = useHevTun,
                enabled = isVpn,
                onCheckedChange = onUseHevTunChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_hev_loglevel", contentType = "list") {
            SettingsListItem(
                title = stringResource(R.string.title_pref_hev_tunnel_loglevel),
                entries = hevLogEntries,
                values = hevLogValues,
                selectedValue = hevTunLogLevel,
                enabled = hevTunEnabled,
                onSelected = onHevTunLogLevelSelected,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "vpn_hev_rw_timeout", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_hev_tunnel_rw_timeout),
                value = hevTunRwTimeout,
                enabled = hevTunEnabled,
                keyboardNumber = true,
                onValueChanged = onHevTunRwTimeoutChange,
                segmentPosition = SettingsSegmentPosition.Bottom,
                modifier = settingsAnimateModifier(),
            )
        }
    }
}

private fun LazyListScope.coreSettingsCategorySection(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    localProxyForced: Boolean,
    effectiveLocalProxy: Boolean,
    sniffingEnabled: Boolean,
    onSniffingEnabledChange: (Boolean) -> Unit,
    routeOnlyEnabled: Boolean,
    onRouteOnlyEnabledChange: (Boolean) -> Unit,
    enableLocalProxy: Boolean,
    onEnableLocalProxyChange: (Boolean) -> Unit,
    proxySharing: Boolean,
    onProxySharingChange: (Boolean) -> Unit,
    dynamicSocksPort: Boolean,
    onDynamicSocksPortChange: (Boolean) -> Unit,
    socksPort: String,
    onSocksPortChange: (String) -> Unit,
    socksUsername: String,
    onSocksUsernameChange: (String) -> Unit,
    socksPassword: String,
    onSocksPasswordChange: (String) -> Unit,
    socksEnableUdp: Boolean,
    onSocksEnableUdpChange: (Boolean) -> Unit,
    aetherListenPort: String,
    onAetherListenPortChange: (String) -> Unit,
    remoteDns: String,
    onRemoteDnsChange: (String) -> Unit,
    domesticDns: String,
    onDomesticDnsChange: (String) -> Unit,
    dnsParallelQuery: Boolean,
    onDnsParallelQueryChange: (Boolean) -> Unit,
    dnsServeStale: Boolean,
    onDnsServeStaleChange: (Boolean) -> Unit,
    validateRegion: Boolean,
    onValidateRegionChange: (Boolean) -> Unit,
    dnsHosts: String,
    onDnsHostsChange: (String) -> Unit,
    coreLogLevel: String,
    coreLogLevelEntries: List<String>,
    coreLogLevelValues: List<String>,
    onCoreLogLevelSelected: (String) -> Unit,
    outboundResolveMethod: String,
    outboundResolveEntries: List<String>,
    outboundResolveValues: List<String>,
    onOutboundResolveMethodSelected: (String) -> Unit,
    hysteriaPortHoppingInterval: String,
    onHysteriaPortHoppingIntervalChange: (String) -> Unit,
) {
    item(key = "cat_core_header", contentType = "category_header") {
        SettingsCategoryHeaderItem(
            icon = painterResource(R.drawable.ic_core_settings_24dp),
            title = stringResource(R.string.title_core_settings),
            summary = stringResource(R.string.summary_settings_cat_core),
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            testTag = "settings_category_core",
            modifier = settingsAnimateModifier(),
        )
    }

    if (expanded) {
        item(key = "core_sniffing", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_sniffing_enabled),
                summary = stringResource(R.string.summary_pref_sniffing_enabled),
                checked = sniffingEnabled,
                onCheckedChange = onSniffingEnabledChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_route_only", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_route_only_enabled),
                summary = stringResource(R.string.summary_pref_route_only_enabled),
                checked = routeOnlyEnabled,
                onCheckedChange = onRouteOnlyEnabledChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_local_proxy", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_enable_local_proxy),
                summary = stringResource(R.string.summary_pref_enable_local_proxy),
                checked = enableLocalProxy,
                enabled = !localProxyForced,
                onCheckedChange = onEnableLocalProxyChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_proxy_sharing", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_proxy_sharing_enabled),
                summary = stringResource(R.string.summary_pref_proxy_sharing_enabled),
                checked = proxySharing,
                enabled = effectiveLocalProxy,
                onCheckedChange = onProxySharingChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_dynamic_socks_port", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_dynamic_socks_port),
                summary = stringResource(R.string.summary_pref_dynamic_socks_port),
                checked = dynamicSocksPort,
                enabled = effectiveLocalProxy,
                onCheckedChange = onDynamicSocksPortChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_socks_port", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_socks_port),
                value = socksPort,
                placeholder = AppConfig.PORT_SOCKS,
                enabled = effectiveLocalProxy && !dynamicSocksPort,
                keyboardNumber = true,
                onValueChanged = onSocksPortChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_socks_username", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_socks_username),
                value = socksUsername,
                enabled = effectiveLocalProxy,
                onValueChanged = onSocksUsernameChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_socks_password", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_socks_password),
                value = socksPassword,
                enabled = effectiveLocalProxy,
                isPassword = true,
                onValueChanged = onSocksPasswordChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_socks_udp", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_socks_enable_udp),
                summary = stringResource(R.string.summary_pref_socks_enable_udp),
                checked = socksEnableUdp,
                enabled = effectiveLocalProxy,
                onCheckedChange = onSocksEnableUdpChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        // PattNG: the port every Aether core listens on, the three after it taken as well; it is there with or without the local proxy.
        item(key = "core_aether_listen_port", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_aether_listen_port),
                value = aetherListenPort,
                placeholder = AppConfig.PORT_AETHER_SOCKS,
                keyboardNumber = true,
                commitOnValueChange = false,
                onValueChanged = onAetherListenPortChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_remote_dns", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_remote_dns),
                value = remoteDns,
                placeholder = AppConfig.DNS_PROXY,
                onValueChanged = onRemoteDnsChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_domestic_dns", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_domestic_dns),
                value = domesticDns,
                placeholder = AppConfig.DNS_DIRECT,
                onValueChanged = onDomesticDnsChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_dns_parallel_query", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_dns_parallel_query),
                summary = stringResource(R.string.summary_dns_parallel_query),
                checked = dnsParallelQuery,
                onCheckedChange = onDnsParallelQueryChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_dns_serve_stale", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_dns_serve_stale),
                summary = stringResource(R.string.summary_dns_serve_stale),
                checked = dnsServeStale,
                onCheckedChange = onDnsServeStaleChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_dns_validate_region", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_dns_validate_region),
                summary = stringResource(R.string.summary_pref_dns_validate_region),
                checked = validateRegion,
                onCheckedChange = onValidateRegionChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_dns_hosts", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_dns_hosts),
                value = dnsHosts,
                onValueChanged = onDnsHostsChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_loglevel", contentType = "list") {
            SettingsListItem(
                title = stringResource(R.string.title_core_loglevel),
                entries = coreLogLevelEntries,
                values = coreLogLevelValues,
                selectedValue = coreLogLevel,
                onSelected = onCoreLogLevelSelected,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_outbound_resolve_method", contentType = "list") {
            SettingsListItem(
                title = stringResource(R.string.title_outbound_domain_resolve_method),
                entries = outboundResolveEntries,
                values = outboundResolveValues,
                selectedValue = outboundResolveMethod,
                onSelected = onOutboundResolveMethodSelected,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "core_hysteria_port_hopping", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_hysteria_port_hopping_interval),
                value = hysteriaPortHoppingInterval,
                placeholder = "30",
                keyboardNumber = true,
                onValueChanged = onHysteriaPortHoppingIntervalChange,
                segmentPosition = SettingsSegmentPosition.Bottom,
                modifier = settingsAnimateModifier(),
            )
        }
    }
}

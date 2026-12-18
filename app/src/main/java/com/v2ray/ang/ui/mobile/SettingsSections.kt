package com.v2ray.ang.ui.mobile

import TNG.R
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.v2ray.ang.AppConfig
import com.v2ray.ang.root.RootManager
import com.v2ray.ang.ui.mobile.compose.ExpressiveMotionSpecs
import com.v2ray.ang.ui.mobile.compose.SettingsCategoryHeaderItem
import com.v2ray.ang.ui.mobile.compose.SettingsListItem
import com.v2ray.ang.ui.mobile.compose.SettingsMenuItem
import com.v2ray.ang.ui.mobile.compose.SettingsSegmentPosition
import com.v2ray.ang.ui.mobile.compose.SettingsSliderItem
import com.v2ray.ang.ui.mobile.compose.SettingsSwitchItem
import com.v2ray.ang.ui.mobile.compose.SettingsTextBoxItem
import com.v2ray.ang.vm.SettingsViewModel

@Composable
internal fun LazyItemScope.settingsAnimateModifier(): Modifier {
    return Modifier.animateItem(
        fadeInSpec = ExpressiveMotionSpecs.fastEffects<Float>(),
        placementSpec = ExpressiveMotionSpecs.fastSpatial<IntOffset>(),
        fadeOutSpec = ExpressiveMotionSpecs.fastEffects<Float>(),
    )
}

internal fun LazyListScope.settingsCategorySpacer(key: String) {
    item(key = key, contentType = "category_spacer") {
        Spacer(modifier = Modifier.height(10.dp))
    }
}

internal fun LazyListScope.muxSettingsCategorySection(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    mux: Boolean,
    onMuxChange: (Boolean) -> Unit,
    muxConcurrency: String,
    onMuxConcurrencyChange: (String) -> Unit,
    muxXudpConcurrency: String,
    onMuxXudpConcurrencyChange: (String) -> Unit,
    muxXudpQuic: String,
    onMuxXudpQuicChange: (String) -> Unit,
    xudpQuicEntries: List<String>,
    xudpQuicValues: List<String>,
) {
    val muxXudpConcurrencyInt = muxXudpConcurrency.toIntOrNull()
        ?: AppConfig.DEFAULT_MUX_XUDP_CONCURRENCY.toInt()

    item(key = "cat_mux_header", contentType = "category_header") {
        SettingsCategoryHeaderItem(
            icon = painterResource(R.drawable.ic_mux_settings_24dp),
            title = stringResource(R.string.title_mux_settings),
            summary = stringResource(R.string.summary_settings_cat_mux),
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            testTag = "settings_category_mux",
            modifier = settingsAnimateModifier(),
        )
    }

    if (expanded) {
        item(key = "mux_enabled", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_mux_enabled),
                summary = stringResource(R.string.summary_pref_mux_enabled),
                checked = mux,
                onCheckedChange = onMuxChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "mux_concurrency", contentType = "slider") {
            SettingsSliderItem(
                title = stringResource(R.string.title_pref_mux_concurrency),
                value = muxConcurrency,
                valueRange = -1f..128f,
                defaultValueFallback = 8f,
                enabled = mux,
                onValueChanged = onMuxConcurrencyChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "mux_xudp_concurrency", contentType = "slider") {
            SettingsSliderItem(
                title = stringResource(R.string.title_pref_mux_xudp_concurrency),
                value = muxXudpConcurrency,
                valueRange = -1f..128f,
                defaultValueFallback = AppConfig.DEFAULT_MUX_XUDP_CONCURRENCY.toFloat(),
                enabled = mux,
                onValueChanged = onMuxXudpConcurrencyChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "mux_xudp_quic", contentType = "list") {
            SettingsListItem(
                title = stringResource(R.string.title_pref_mux_xudp_quic),
                entries = xudpQuicEntries,
                values = xudpQuicValues,
                selectedValue = muxXudpQuic,
                enabled = mux && muxXudpConcurrencyInt >= 0,
                onSelected = onMuxXudpQuicChange,
                segmentPosition = SettingsSegmentPosition.Bottom,
                modifier = settingsAnimateModifier(),
            )
        }
    }
}

internal fun LazyListScope.observatorySettingsCategorySection(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    viewModel: SettingsViewModel,
    leastPingInterval: String,
    onLeastPingIntervalChange: (String) -> Unit,
    leastLoadInterval: String,
    onLeastLoadIntervalChange: (String) -> Unit,
    leastLoadMethod: String,
    onLeastLoadMethodChange: (String) -> Unit,
    leastLoadSampling: String,
    onLeastLoadSamplingChange: (String) -> Unit,
    leastLoadTimeout: String,
    onLeastLoadTimeoutChange: (String) -> Unit,
    methodEntries: List<String>,
    methodValues: List<String>,
) {
    item(key = "cat_observatory_header", contentType = "category_header") {
        SettingsCategoryHeaderItem(
            icon = painterResource(R.drawable.ic_observatory_settings_24dp),
            title = stringResource(R.string.title_observatory_settings),
            summary = stringResource(R.string.summary_settings_cat_observatory),
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            testTag = "settings_category_observatory",
            modifier = settingsAnimateModifier(),
        )
    }

    if (expanded) {
        item(key = "obs_least_ping_interval", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_observatory_least_ping_interval),
                value = leastPingInterval,
                placeholder = AppConfig.OBSERVATORY_LEAST_PING_INTERVAL,
                commitOnValueChange = false,
                onValueChanged = { raw ->
                    viewModel.validateObservatoryDuration(raw)?.let(onLeastPingIntervalChange)
                },
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "obs_least_load_interval", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_observatory_least_load_interval),
                value = leastLoadInterval,
                placeholder = AppConfig.OBSERVATORY_LEAST_LOAD_INTERVAL,
                commitOnValueChange = false,
                onValueChanged = { raw ->
                    viewModel.validateObservatoryDuration(raw)?.let(onLeastLoadIntervalChange)
                },
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "obs_least_load_method", contentType = "list") {
            SettingsListItem(
                title = stringResource(R.string.title_pref_observatory_least_load_method),
                entries = methodEntries,
                values = methodValues,
                selectedValue = leastLoadMethod,
                onSelected = onLeastLoadMethodChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "obs_least_load_sampling", contentType = "slider") {
            SettingsSliderItem(
                title = stringResource(R.string.title_pref_observatory_least_load_sampling),
                value = leastLoadSampling,
                valueRange = 1f..10f,
                steps = 8,
                defaultValueFallback = AppConfig.OBSERVATORY_LEAST_LOAD_SAMPLING.toFloat(),
                onValueChanged = { raw ->
                    viewModel.validateObservatorySampling(raw)?.let(onLeastLoadSamplingChange)
                },
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "obs_least_load_timeout", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_observatory_least_load_timeout),
                value = leastLoadTimeout,
                placeholder = AppConfig.OBSERVATORY_LEAST_LOAD_TIMEOUT,
                commitOnValueChange = false,
                onValueChanged = { raw ->
                    viewModel.validateObservatoryDuration(raw)?.let(onLeastLoadTimeoutChange)
                },
                segmentPosition = SettingsSegmentPosition.Bottom,
                modifier = settingsAnimateModifier(),
            )
        }
    }
}

internal fun LazyListScope.advancedSettingsCategorySection(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    isBooted: Boolean,
    onIsBootedChange: (Boolean) -> Unit,
    systemVpnSettingsAvailable: Boolean,
    onSystemVpnSettingsClicked: () -> Unit,
    delayTestUrl: String,
    onDelayTestUrlChange: (String) -> Unit,
    realPingConcurrency: String,
    onRealPingConcurrencyChange: (String) -> Unit,
    ipApiUrl: String,
    onIpApiUrlChange: (String) -> Unit,
) {
    item(key = "cat_advanced_header", contentType = "category_header") {
        SettingsCategoryHeaderItem(
            icon = painterResource(R.drawable.ic_advanced_settings_24dp),
            title = stringResource(R.string.title_advanced),
            summary = stringResource(R.string.summary_settings_cat_advanced),
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            testTag = "settings_category_advanced",
            modifier = settingsAnimateModifier(),
        )
    }

    if (expanded) {
        item(key = "adv_is_booted", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_pref_is_booted),
                summary = stringResource(R.string.summary_pref_is_booted),
                checked = isBooted,
                onCheckedChange = onIsBootedChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        if (systemVpnSettingsAvailable) {
            item(key = "adv_system_vpn", contentType = "menu") {
                SettingsMenuItem(
                    title = stringResource(R.string.title_system_vpn_settings),
                    subtitle = stringResource(R.string.summary_system_vpn_settings),
                    onClick = onSystemVpnSettingsClicked,
                    segmentPosition = SettingsSegmentPosition.Middle,
                    modifier = settingsAnimateModifier(),
                )
            }
        }
        item(key = "adv_delay_test_url", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_delay_test_url),
                value = delayTestUrl,
                placeholder = AppConfig.DELAY_TEST_URL,
                onValueChanged = onDelayTestUrlChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "adv_real_ping_concurrency", contentType = "slider") {
            SettingsSliderItem(
                title = stringResource(R.string.title_pref_real_ping_concurrency),
                value = realPingConcurrency,
                valueRange = 1f..128f,
                defaultValueFallback = AppConfig.DEFAULT_REAL_PING_CONCURRENCY.toFloat(),
                onValueChanged = onRealPingConcurrencyChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "adv_ip_api_url", contentType = "textbox") {
            SettingsTextBoxItem(
                title = stringResource(R.string.title_pref_ip_api_url),
                value = ipApiUrl,
                placeholder = AppConfig.IP_API_URL,
                onValueChanged = onIpApiUrlChange,
                segmentPosition = SettingsSegmentPosition.Bottom,
                modifier = settingsAnimateModifier(),
            )
        }
    }
}

internal fun LazyListScope.modeSettingsCategorySection(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    viewModel: SettingsViewModel,
    mode: String,
    onModeChange: (String) -> Unit,
    modeEntries: List<String>,
    modeValues: List<String>,
    onModeHelpClicked: () -> Unit,
    enableRootMode: Boolean,
    onEnableRootModeChange: (Boolean) -> Unit,
    lanSharing: Boolean,
    onLanSharingChange: (Boolean) -> Unit,
) {
    item(key = "cat_mode_header", contentType = "category_header") {
        SettingsCategoryHeaderItem(
            icon = painterResource(R.drawable.ic_mode_settings_24dp),
            title = stringResource(R.string.title_mode_settings),
            summary = stringResource(R.string.summary_settings_cat_mode),
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            testTag = "settings_category_mode",
            modifier = settingsAnimateModifier(),
        )
    }

    if (expanded) {
        item(key = "mode_select", contentType = "list") {
            SettingsListItem(
                title = stringResource(R.string.title_mode),
                entries = modeEntries,
                values = modeValues,
                selectedValue = mode,
                onSelected = onModeChange,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "mode_help", contentType = "menu") {
            SettingsMenuItem(
                title = stringResource(R.string.title_mode_help),
                onClick = onModeHelpClicked,
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "mode_root_enable", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_root_mode_enabled),
                summary = stringResource(R.string.summary_root_mode_enabled),
                checked = enableRootMode,
                onCheckedChange = { newValue ->
                    if (newValue && !RootManager.cachedRoot()) {
                        viewModel.checkAndRequestRoot {
                            onEnableRootModeChange(true)
                        }
                    } else {
                        onEnableRootModeChange(newValue)
                    }
                },
                segmentPosition = SettingsSegmentPosition.Middle,
                modifier = settingsAnimateModifier(),
            )
        }
        item(key = "mode_lan_sharing", contentType = "switch") {
            SettingsSwitchItem(
                title = stringResource(R.string.title_root_lan_sharing),
                summary = stringResource(R.string.summary_root_lan_sharing),
                checked = lanSharing,
                onCheckedChange = { newValue ->
                    if (newValue && !RootManager.cachedRoot()) {
                        viewModel.checkAndRequestRoot {
                            onLanSharingChange(true)
                        }
                    } else {
                        onLanSharingChange(newValue)
                    }
                },
                segmentPosition = SettingsSegmentPosition.Bottom,
                modifier = settingsAnimateModifier(),
            )
        }
    }
}

package com.v2ray.ang.dto

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo

/**
 * In-memory preview of a clipboard subscription fetched before persisting it to storage.
 */
data class ClipboardSubscriptionPreview(
    val url: String,
    val remarks: String,
    val allowInsecureUrl: Boolean = false,
    val enabled: Boolean = true,
    val autoUpdate: Boolean = false,
    val updateInterval: Long = 1440L,
    val usageInfo: SubscriptionUsageInfo? = null,
    val configs: List<ProfileItem> = emptyList(),
    val rawConfigs: Map<Int, String> = emptyMap(),
)

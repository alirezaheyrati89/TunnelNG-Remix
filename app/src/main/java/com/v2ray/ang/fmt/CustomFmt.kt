package com.v2ray.ang.fmt

import com.google.gson.JsonParser
import com.v2ray.ang.core.CoreOutboundNormalizer
import com.v2ray.ang.dto.V2rayConfig
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.util.JsonUtil

object CustomFmt : FmtBase() {
    /**
     * Parses a JSON string into a ProfileItem object.
     *
     * @param str the JSON string to parse
     * @return the parsed ProfileItem object, or null if parsing fails
     */
    fun parse(str: String): ProfileItem {
        val config = ProfileItem.create(EConfigType.CUSTOM)

        val sanitized = JsonUtil.sanitizeJson(str)
        val parsed = JsonParser.parseString(sanitized)
        val fullConfig = if (parsed != null && parsed.isJsonObject) {
            val normalized = parsed.asJsonObject.deepCopy().also { CoreOutboundNormalizer.normalizeConfigOutbounds(it) }
            JsonUtil.fromJson(normalized.toString(), V2rayConfig::class.java)
        } else {
            JsonUtil.fromJson(sanitized, V2rayConfig::class.java)
        }
        val outbound = fullConfig?.getProxyOutbound()

        config.remarks = fullConfig?.remarks ?: System.currentTimeMillis().toString()
        config.server = outbound?.getServerAddress()
        config.serverPort = outbound?.getServerPort()?.toString()

        return config
    }
}
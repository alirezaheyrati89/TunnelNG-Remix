package com.v2ray.ang.core

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.v2ray.ang.AppConfig

/**
 * Normalizes outbound JSON objects to the flat schema required by Xray-core v26+:
 * - Flattens legacy `settings.vnext[0]` (`vless`, `vmess`) and `settings.servers[0]`
 *   (`trojan`, `shadowsocks`, `socks`, `http`), preserving extra fields and integer types.
 * - Ensures `vless` `settings.encryption` defaults to `"none"` and `vmess` `settings.security`
 *   defaults to [AppConfig.DEFAULT_SECURITY] (`"auto"`) when missing or blank.
 * - Migrates deprecated outbound `proxySettings.tag` into `streamSettings.sockopt.dialerProxy`.
 */
object CoreOutboundNormalizer {

    fun normalizeConfigOutbounds(root: JsonObject) {
        val outbounds = root.get("outbounds")?.takeIf { it.isJsonArray }?.asJsonArray ?: return
        for (element in outbounds) {
            if (element.isJsonObject) {
                normalizeOutbound(element.asJsonObject)
            }
        }
    }

    fun normalizeOutbound(outbound: JsonObject) {
        migrateProxySettings(outbound)

        val protocol = outbound.get("protocol")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
            ?.trim()
            ?.lowercase()
            ?: return
        val settings = outbound.get("settings")?.takeIf { it.isJsonObject }?.asJsonObject ?: return

        when (protocol) {
            "vless" -> normalizeVlessSettings(settings)
            "vmess" -> normalizeVmessSettings(settings)
            "trojan" -> normalizeFirstServerSettings(settings, flattenUsers = false)
            "shadowsocks" -> normalizeFirstServerSettings(settings, flattenUsers = false)
            "socks", "http" -> normalizeFirstServerSettings(settings, flattenUsers = true)
        }
    }

    private fun migrateProxySettings(outbound: JsonObject) {
        val proxySettings = outbound.get("proxySettings")?.takeIf { it.isJsonObject }?.asJsonObject ?: return
        val tag = proxySettings.get("tag")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
            ?.trim()
        if (!tag.isNullOrEmpty()) {
            val streamSettings = getOrCreateObject(outbound, "streamSettings")
            val sockopt = getOrCreateObject(streamSettings, "sockopt")
            val existingDialer = sockopt.get("dialerProxy")
                ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                ?.asString
            if (existingDialer.isNullOrBlank()) {
                sockopt.addProperty("dialerProxy", tag)
            }
        }
        outbound.remove("proxySettings")
    }

    private fun normalizeVlessSettings(settings: JsonObject) {
        val firstVnext = firstObjectElement(settings.get("vnext"))
        if (firstVnext != null) {
            copyObjectFields(
                source = firstVnext,
                target = settings,
                excludedKeys = setOf("users"),
            )
            val firstUser = firstObjectElement(firstVnext.get("users"))
            if (firstUser != null) {
                copyObjectFields(
                    source = firstUser,
                    target = settings,
                    excludedKeys = emptySet(),
                )
            }
        }
        settings.remove("vnext")

        val encryption = settings.get("encryption")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
        if (encryption.isNullOrBlank()) {
            settings.addProperty("encryption", "none")
        }
    }

    private fun normalizeVmessSettings(settings: JsonObject) {
        val firstVnext = firstObjectElement(settings.get("vnext"))
        if (firstVnext != null) {
            copyObjectFields(
                source = firstVnext,
                target = settings,
                excludedKeys = setOf("users", "alterId"),
            )
            val firstUser = firstObjectElement(firstVnext.get("users"))
            if (firstUser != null) {
                copyObjectFields(
                    source = firstUser,
                    target = settings,
                    excludedKeys = setOf("alterId"),
                )
            }
        }
        settings.remove("vnext")
        settings.remove("alterId")

        val security = settings.get("security")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
        if (security.isNullOrBlank()) {
            settings.addProperty("security", AppConfig.DEFAULT_SECURITY)
        }
    }

    private fun normalizeFirstServerSettings(settings: JsonObject, flattenUsers: Boolean) {
        val firstServer = firstObjectElement(settings.get("servers"))
        if (firstServer != null) {
            copyObjectFields(
                source = firstServer,
                target = settings,
                excludedKeys = if (flattenUsers) setOf("users") else emptySet(),
            )
            if (flattenUsers) {
                val firstUser = firstObjectElement(firstServer.get("users"))
                if (firstUser != null) {
                    copyObjectFields(
                        source = firstUser,
                        target = settings,
                        excludedKeys = emptySet(),
                    )
                }
            }
        }
        settings.remove("servers")
    }

    private fun firstObjectElement(element: JsonElement?): JsonObject? {
        val array = element?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
        if (array.size() == 0) return null
        return array[0]?.takeIf { it.isJsonObject }?.asJsonObject
    }

    private fun copyObjectFields(
        source: JsonObject,
        target: JsonObject,
        excludedKeys: Set<String>,
    ) {
        for ((key, value) in source.entrySet()) {
            if (key in excludedKeys || value == null || value.isJsonNull) continue
            val existing = target.get(key)
            val shouldWrite = existing == null ||
                existing.isJsonNull ||
                (existing.isJsonPrimitive && existing.asJsonPrimitive.isString && existing.asString.isBlank())
            if (shouldWrite) {
                target.add(key, value.deepCopy())
            }
        }
    }

    private fun getOrCreateObject(parent: JsonObject, key: String): JsonObject {
        val existing = parent.get(key)?.takeIf { it.isJsonObject }?.asJsonObject
        if (existing != null) return existing
        return JsonObject().also { parent.add(key, it) }
    }
}

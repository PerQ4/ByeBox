package com.v2ray.ang.core

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.v2ray.ang.dto.V2rayConfig
import com.v2ray.ang.util.JsonUtil

/** Upgrade the in-memory config only. The original subscription remains editable and exportable. */
internal object XrayRuntimeConfig {
    fun generated(config: V2rayConfig): String {
        // Retain JsonUtil's integral-number handling for untyped fields such as XHTTP extra.
        val root = requireNotNull(JsonUtil.parseString(JsonUtil.toJsonPretty(config)))
        return normalize(root).toString()
    }

    fun normalize(root: JsonObject): JsonObject {
        val outbounds = root.get("outbounds") as? JsonArray ?: return root
        for (element in outbounds) {
            val outbound = element as? JsonObject ?: continue
            migrateProxyChain(outbound)
            val protocol = outbound.get("protocol")?.takeIf { it.isJsonPrimitive }?.asString?.lowercase()
            val legacyKey = when (protocol) {
                "vless", "vmess" -> "vnext"
                "trojan", "shadowsocks", "socks", "http" -> "servers"
                else -> continue
            }
            val settings = outbound.get("settings") as? JsonObject ?: continue
            val endpoint = settings.singleObject(legacyKey)
            val flat = JsonObject()
            // Explicit flat values take priority in transitional configs containing both formats.
            flat.copyFields(settings)
            if (endpoint != null) {
                flat.copyFields(endpoint)
                endpoint.singleObject("users")?.let { flat.copyFields(it) }
            }
            if (protocol == "vless" && flat.get("encryption")?.asString.isNullOrBlank()) {
                flat.addProperty("encryption", "none")
            }
            outbound.add("settings", flat)
        }
        return root
    }

    private fun migrateProxyChain(outbound: JsonObject) {
        val legacy = outbound.remove("proxySettings")?.takeUnless { it.isJsonNull } ?: return
        val tag = (legacy as? JsonObject)?.get("tag")?.takeIf { it.isJsonPrimitive }?.asString
        require(!tag.isNullOrBlank()) { "Missing outbound proxy chain tag" }
        val stream = outbound.get("streamSettings") as? JsonObject
            ?: JsonObject().also { outbound.add("streamSettings", it) }
        val socket = stream.get("sockopt") as? JsonObject ?: JsonObject().also { stream.add("sockopt", it) }
        val current = socket.get("dialerProxy")?.takeIf { it.isJsonPrimitive }?.asString
        require(current.isNullOrBlank() || current == tag) { "Conflicting outbound proxy chain tags" }
        socket.addProperty("dialerProxy", tag)
    }

    private fun JsonObject.singleObject(key: String): JsonObject? {
        val value = get(key)?.takeUnless { it.isJsonNull } ?: return null
        require(value is JsonArray && value.size() <= 1) {
            "Expected one entry in outbound $key. Use separate outbounds for multiple entries."
        }
        if (value.size() == 0) return null
        return requireNotNull(value[0] as? JsonObject) { "Invalid outbound $key" }
    }

    private fun JsonObject.copyFields(source: JsonObject) {
        for ((key, value) in source.entrySet()) {
            if (key == "vnext" || key == "servers" || key == "users" || value.isJsonNull) continue
            if (!has(key)) add(key, value)
        }
    }
}

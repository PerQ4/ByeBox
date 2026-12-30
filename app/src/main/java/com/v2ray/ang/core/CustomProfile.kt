package com.v2ray.ang.core

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.v2ray.ang.dto.OutboundTrafficStat

/** Operations on runtime copies only. Never rewrite a subscription's stored JSON. */
internal object CustomProfile {
    private val serviceProtocols = setOf("freedom", "direct", "blackhole", "block", "dns", "loopback")
    private fun JsonObject.string(key: String) = get(key)?.takeIf { it.isJsonPrimitive }?.asString
    private fun JsonObject.objects(key: String) = (get(key) as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
    private fun JsonObject.isProxy() = string("protocol")?.lowercase()?.let {
        it.isNotBlank() && it !in serviceProtocols
    } == true

    fun proxyTags(root: JsonObject): Set<String> = root.objects("outbounds")
        .filter { it.isProxy() }.mapNotNull { it.string("tag") }.toSet()

    fun tagAnonymousProxies(root: JsonObject) {
        val outbounds = root.objects("outbounds")
        val tags = outbounds.mapNotNull { it.string("tag") }.toMutableSet()
        var index = 0
        for (outbound in outbounds) {
            if (!outbound.isProxy() || !outbound.string("tag").isNullOrBlank()) continue
            var tag: String
            do { tag = "byebox-out-${index++}" } while (!tags.add(tag))
            outbound.addProperty("tag", tag)
        }
    }

    /** The native delay tester uses the first outbound, with no routing or listeners. */
    fun probeConfig(root: JsonObject): String? {
        val outbounds = root.objects("outbounds")
        val primary = outbounds.firstOrNull { it.isProxy() && it.string("tag") == "proxy" }
            ?: outbounds.firstOrNull { it.isProxy() } ?: return null
        val probe = JsonObject().apply {
            add("outbounds", JsonArray().apply {
                add(primary.deepCopy())
                // Keep dependencies such as proxySettings.tag and sockopt.dialerProxy.
                outbounds.filter { it !== primary }.forEach { add(it.deepCopy()) }
            })
            add("log", JsonObject().apply { addProperty("loglevel", "none") })
        }
        return XrayRuntimeConfig.normalize(probe).toString()
    }

    fun configureTun(root: JsonObject, mtu: Int, template: () -> JsonObject) {
        val inbounds = root.get("inbounds") as? JsonArray ?: JsonArray().also { root.add("inbounds", it) }
        val existing = inbounds.filterIsInstance<JsonObject>()
        val tun = existing.firstOrNull { it.string("protocol") == "tun" } ?: run {
            val used = existing.mapNotNull { it.string("tag") }.toSet()
            val rules = (root.get("routing") as? JsonObject)?.objects("rules").orEmpty()
            val selectors = rules.mapNotNull { it.get("inboundTag") as? JsonArray }
            val referenced = selectors.flatMap { it.mapNotNull { e -> e.takeIf { e.isJsonPrimitive }?.asString } }
            val expected = referenced.firstOrNull { it !in used && it.contains("tun", ignoreCase = true) }
            val tag = expected ?: generateSequence("tun") { "$it-in" }.first { it !in used }
            // Desktop configs can scope routes to SOCKS/HTTP. Do not copy API or DNS selectors.
            if (expected == null) {
                val localTags = existing.filter { it.string("protocol") in setOf("http", "socks", "mixed") }
                    .mapNotNull { it.string("tag") }.toSet()
                selectors.filter { list -> list.any { it.isJsonPrimitive && it.asString in localTags } }
                    .forEach { it.add(tag) }
            }
            template().also {
                it.addProperty("tag", tag)
                inbounds.add(it)
            }
        }
        val settings = tun.get("settings") as? JsonObject ?: JsonObject().also { tun.add("settings", it) }
        settings.remove("MTU")
        settings.addProperty("mtu", mtu)
    }
}

// Tags are arbitrary text. Split only on the two separators to the right of a tag.
internal fun parseTrafficStats(payload: String): List<OutboundTrafficStat> =
    payload.splitToSequence(';').mapNotNull { record ->
        val valueAt = record.lastIndexOf(',')
        val directionAt = record.lastIndexOf(',', valueAt - 1)
        if (directionAt <= 0) return@mapNotNull null
        val direction = record.substring(directionAt + 1, valueAt)
        if (direction != "uplink" && direction != "downlink") return@mapNotNull null
        val value = record.substring(valueAt + 1).toLongOrNull() ?: return@mapNotNull null
        if (value <= 0) return@mapNotNull null
        OutboundTrafficStat(record.substring(0, directionAt), direction, value)
    }.toList()

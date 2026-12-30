package com.v2ray.ang.handler

import com.v2ray.ang.dto.SubscriptionIssue
import java.util.UUID

/** Stable across retries, even when a failed import leaves no saved subscription. */
internal fun initialSubscriptionHwid(installationId: String, url: String): String {
    // A fragment is a local display name. Different query strings may identify different accounts.
    val identity = installationId + "\u0000" + url.trim().substringBefore('#')
    return UUID.nameUUIDFromBytes(identity.toByteArray(Charsets.UTF_8)).toString()
}

internal fun isSubscriptionWebPage(body: String): Boolean {
    val start = body.take(1024).trimStart { it.isWhitespace() || it == '\uFEFF' }
    return start.startsWith("<!doctype html", ignoreCase = true) ||
        start.startsWith("<html", ignoreCase = true)
}

internal fun isHwidLimitReached(headers: Map<String, String>): Boolean =
    headers.any { (key, value) ->
        key.equals("x-hwid-max-devices-reached", ignoreCase = true) &&
            (value.trim().equals("true", ignoreCase = true) || value.trim() == "1")
    }

internal class SubscriptionResponse(
    val body: String,
    val headers: Map<String, String>,
    val userAgent: String,
    val issue: SubscriptionIssue? = null,
)

/** Only retry alternate formats after a page or a failed fetch. Device limits are definitive. */
internal fun selectSubscriptionResponse(
    candidates: List<String>,
    fetch: (String, Boolean) -> Pair<String, Map<String, String>>?,
): SubscriptionResponse? {
    var page: SubscriptionResponse? = null
    for ((index, agent) in candidates.withIndex()) {
        val proxied = if (index == 0) fetch(agent, true) else null
        val (body, headers) = proxied ?: fetch(agent, false) ?: continue
        if (isHwidLimitReached(headers)) {
            return SubscriptionResponse("", emptyMap(), agent, SubscriptionIssue.DEVICE_LIMIT)
        }
        if (isSubscriptionWebPage(body)) {
            page = SubscriptionResponse("", emptyMap(), agent, SubscriptionIssue.WEB_PAGE)
        } else if (body.isNotBlank()) {
            return SubscriptionResponse(body, headers, agent)
        }
    }
    return page
}

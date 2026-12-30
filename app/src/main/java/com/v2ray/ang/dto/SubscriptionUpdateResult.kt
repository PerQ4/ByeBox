package com.v2ray.ang.dto

enum class SubscriptionIssue { WEB_PAGE, DEVICE_LIMIT }

data class SubscriptionUpdateResult(
    val configCount: Int = 0,
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val skipCount: Int = 0,
    val issue: SubscriptionIssue? = null,
) {
    operator fun plus(other: SubscriptionUpdateResult): SubscriptionUpdateResult {
        return SubscriptionUpdateResult(
            configCount = configCount + other.configCount,
            successCount = successCount + other.successCount,
            failureCount = failureCount + other.failureCount,
            skipCount = skipCount + other.skipCount,
            // A mixed failure must not attribute one provider's policy to all sources.
            issue = when {
                failureCount == 0 -> other.issue
                other.failureCount == 0 || issue == other.issue -> issue
                else -> null
            }
        )
    }
}

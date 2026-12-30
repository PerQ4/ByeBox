package com.v2ray.ang.dto.entities

data class ServerAffiliationInfo(
    var testDelayMillis: Long = 0L,
    var outboundDelayMillis: Long = 0L,
    var outboundCheckedAt: Long = 0L
) {
    // Background TCP pings never qualify a node for the automatic profile.
    fun recentOutboundDelay(now: Long): Long? = outboundDelayMillis.takeIf {
        it > 0 && outboundCheckedAt > 0 && now - outboundCheckedAt in 0L..300_000L
    }


    fun getTestDelayString(): String {
        if (testDelayMillis <= 0L) {
            return ""
        }
        return testDelayMillis.toString() + "ms"
    }
}

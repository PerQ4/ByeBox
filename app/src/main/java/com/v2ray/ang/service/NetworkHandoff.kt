package com.v2ray.ang.service

/** Called on the callback handler. Android may announce the replacement before losing the old network. */
internal class NetworkHandoff<T : Any> {
    enum class Change { FIRST, REPLACED, UNCHANGED }

    private var current: T? = null
    private var seen = false

    fun available(network: T): Change {
        if (network == current) return Change.UNCHANGED
        current = network
        val change = if (seen) Change.REPLACED else Change.FIRST
        seen = true
        return change
    }

    fun lost(network: T): Boolean {
        if (network != current) return false
        current = null
        return true
    }
}

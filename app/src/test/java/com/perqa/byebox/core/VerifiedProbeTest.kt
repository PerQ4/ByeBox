package com.perqa.byebox.core

import com.perqa.byebox.data.ProxyConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class VerifiedProbeTest {
    private val servers = (1..5).map {
        ProxyConfig("s$it", "server $it", protocol = "vless", address = "example.invalid", port = 443, uuid = "")
    }

    @Test fun openTcpPortAloneCannotWin() = runBlocking {
        val calls = mutableListOf<String>()
        val chosen = PingProbe.fastestVerified(servers, mapOf("s1" to 10, "s2" to 2, "s4" to 8)) {
            calls.add(it.id)
            mapOf("s1" to 75L, "s4" to 180L)[it.id]
        }
        assertEquals("s1", chosen?.first?.id)
        assertEquals(setOf("s1", "s2", "s4"), calls.toSet())
    }

    @Test fun udpOnlyCandidateCanSucceedInNextBatch() = runBlocking {
        val chosen = PingProbe.fastestVerified(servers, mapOf("s2" to 1, "s3" to 4, "s5" to 7)) {
            if (it.id == "s4") 1040L else null
        }
        assertEquals("s4", chosen?.first?.id)
    }

    @Test fun failureDoesNotFallBackToStoredLatency() = runBlocking {
        assertNull(PingProbe.fastestVerified(servers.map { it.copy(ping = 1) }, mapOf("s1" to 1)) { null })
    }
}

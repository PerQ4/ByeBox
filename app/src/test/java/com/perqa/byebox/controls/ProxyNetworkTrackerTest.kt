package com.perqa.byebox.controls

import com.amurcanov.tgwsproxy.ProxyNetworkTracker
import com.amurcanov.tgwsproxy.RejectionTracker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyNetworkTrackerTest {
    @Test fun repeatedRejectionsClearAfterQuietOrRestart() {
        val tracker = RejectionTracker()
        assertFalse(tracker.update(1, 0, 0))
        assertFalse(tracker.update(2, 0, 0))
        assertTrue(tracker.update(4, 0, 0))
        assertTrue(tracker.update(4, 0, 0))
        assertFalse(tracker.update(4, 0, 0))
        assertTrue(tracker.update(200, 0, 0))
        assertFalse(tracker.update(0, 0, 0))
    }

    @Test fun rejectedBackgroundChecksDoNotReplaceWorkingStatus() {
        val tracker = RejectionTracker()
        assertFalse(tracker.update(8, 1, 1))
        assertFalse(tracker.update(16, 1, 1))
        assertFalse(tracker.update(18, 1, 0))
        assertTrue(tracker.update(20, 1, 0))
        assertFalse(tracker.update(22, 2, 0))
        assertFalse(tracker.update(22, 2, 1))
    }

    @Test fun acceptedButUnreachableUpstreamIsNotALocalRejection() {
        val tracker = RejectionTracker()
        repeat(5) { assertFalse(tracker.update(10L * it, 1L + it, 0)) }
        assertFalse(tracker.update(0, 0, 0))
        assertTrue(tracker.update(4, 0, 0))
    }

    @Test fun startupAndDuplicateCallbacksLeaveSessionsAlone() {
        val tracker = ProxyNetworkTracker(10)
        assertFalse(tracker.available(10))
        assertFalse(tracker.transportChanged(10, true))
        assertFalse(tracker.transportChanged(10, true))
        assertFalse(tracker.available(10))
    }

    @Test fun replacementBeforeLossIgnoresStaleEvents() {
        val tracker = ProxyNetworkTracker(10)
        assertTrue(tracker.available(11))
        assertFalse(tracker.lost(10))
        assertFalse(tracker.transportChanged(10, true))
        assertFalse(tracker.transportChanged(11, false))
        assertFalse(tracker.available(11))
    }

    @Test fun resumesAfterOfflineStartupOrLossOfSameNetwork() {
        val tracker = ProxyNetworkTracker(null)
        assertFalse(tracker.isAvailable)
        assertTrue(tracker.available(11))
        assertTrue(tracker.isAvailable)
        assertTrue(tracker.lost(11))
        assertFalse(tracker.isAvailable)
        assertFalse(tracker.lost(11))
        assertTrue(tracker.available(11))
    }

    @Test fun underlyingNetworkCanChangeWithSameVpnHandle() {
        val tracker = ProxyNetworkTracker(1)
        assertFalse(tracker.transportChanged(1, true))
        assertTrue(tracker.transportChanged(1, false))
        assertFalse(tracker.transportChanged(1, false))
        assertTrue(tracker.transportChanged(1, true))
    }
}

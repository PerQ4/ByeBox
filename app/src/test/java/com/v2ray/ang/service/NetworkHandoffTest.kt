package com.v2ray.ang.service

import com.v2ray.ang.service.NetworkHandoff.Change
import org.junit.Assert.*
import org.junit.Test

class NetworkHandoffTest {
    @Test fun ignoresLateLossAndDuplicateCallbacks() {
        val tracker = NetworkHandoff<String>()
        assertEquals(Change.FIRST, tracker.available("wifi"))
        assertEquals(Change.REPLACED, tracker.available("cell"))
        assertFalse(tracker.lost("wifi"))
        assertEquals(Change.UNCHANGED, tracker.available("cell"))
        assertTrue(tracker.lost("cell"))
    }

    @Test fun lossBeforeReplacementAlsoReconnectsOnce() {
        val tracker = NetworkHandoff<Int>()
        assertFalse(tracker.lost(1))
        assertEquals(Change.FIRST, tracker.available(1))
        assertTrue(tracker.lost(1))
        assertFalse(tracker.lost(1))
        assertEquals(Change.REPLACED, tracker.available(2))
        assertEquals(Change.UNCHANGED, tracker.available(2))
    }
}

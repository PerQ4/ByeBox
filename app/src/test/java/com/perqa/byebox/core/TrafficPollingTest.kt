package com.perqa.byebox.core

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrafficPollingTest {
    @Test fun slowsWhileAsleepRefreshesOnWakeAndStops() = runTest {
        val screen = MutableStateFlow(true)
        var samples = 0
        val job = backgroundScope.launch { pollTraffic(screen) { samples++ } }
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(20, samples)
        screen.value = false
        runCurrent()
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(22, samples)
        screen.value = true
        runCurrent()
        assertEquals(23, samples)
        job.cancel()
        advanceTimeBy(60_000)
        assertEquals(23, samples)
    }
}

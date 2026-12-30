package com.v2ray.ang.handler

import com.v2ray.ang.dto.SubscriptionIssue
import com.v2ray.ang.dto.SubscriptionUpdateResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionWebPageTest {
    @Test fun recognizesInstallationPages() {
        assertTrue(isSubscriptionWebPage("<!doctype html>\n<html lang='ru'>"))
        assertTrue(isSubscriptionWebPage("\uFEFF  <HTML>"))
    }

    @Test fun leavesSubscriptionsAlone() {
        for (text in listOf("vless://example#<html>", "dmxlc3M6Ly8=", """{"remarks":"<html>"}""")) {
            assertFalse(isSubscriptionWebPage(text))
        }
    }

    @Test fun failedRetryKeepsDeviceIdentityWithoutSharingItAcrossAccounts() {
        val link = "https://example.invalid/s/test?user=1"
        val id = initialSubscriptionHwid("installation", link)
        assertEquals(id, initialSubscriptionHwid("installation", " $link#New title "))
        assertNotEquals(id, initialSubscriptionHwid("other installation", link))
        assertNotEquals(id, initialSubscriptionHwid("installation", link.replace("user=1", "user=2")))
    }

    @Test fun aWebPageDoesNotBlockALaterSubscription() {
        val attempts = mutableListOf<Pair<String, Boolean>>()
        val response = selectSubscriptionResponse(listOf("first", "second", "third")) { ua, proxy ->
            attempts.add(ua to proxy)
            when {
                proxy -> null
                ua == "first" -> "<html>" to emptyMap()
                else -> "vless://example" to emptyMap()
            }
        }
        assertEquals(listOf("first" to true, "first" to false, "second" to false), attempts)
        assertEquals("vless://example", response?.body)
        assertEquals("second", response?.userAgent)
        assertNull(response?.issue)
    }

    @Test fun webPageIsNotEvidenceOfDeviceLimit() {
        val response = selectSubscriptionResponse(listOf("one", "two")) { ua, _ ->
            if (ua == "one") "<html>" to mapOf("x-hwid-active" to "true") else null
        }
        assertEquals(SubscriptionIssue.WEB_PAGE, response?.issue)
        assertNull(selectSubscriptionResponse(listOf("one")) { _, _ -> null })
    }

    @Test fun explicitDeviceLimitStopsAllRetriesAndDiscardsDummyProfiles() {
        for (body in listOf("", "<html>", "vless://example")) {
            var attempts = 0
            val response = selectSubscriptionResponse(listOf("first", "next")) { _, _ ->
                attempts++
                body to mapOf("X-HWID-Max-Devices-Reached" to " TRUE ")
            }
            assertEquals(1, attempts)
            assertEquals(SubscriptionIssue.DEVICE_LIMIT, response?.issue)
            assertEquals("", response?.body)
        }
    }

    @Test fun mixedFailuresDoNotMisreportADeviceLimit() {
        val limit = SubscriptionUpdateResult(failureCount = 1, issue = SubscriptionIssue.DEVICE_LIMIT)
        val html = SubscriptionUpdateResult(failureCount = 1, issue = SubscriptionIssue.WEB_PAGE)
        assertEquals(limit, SubscriptionUpdateResult() + limit)
        assertNull((limit + html + limit).issue)
        assertEquals(2, (limit + html).failureCount)
    }
}

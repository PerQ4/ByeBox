package com.v2ray.ang.handler

import android.app.Application
import com.v2ray.ang.dto.SubscriptionIssue
import com.v2ray.ang.dto.UrlContentRequest
import com.v2ray.ang.util.HttpUtil
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class SubscriptionHttpTest {
    @Test fun explicitLimitSurvivesHttp403WithoutBody() {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val request = FutureTask {
                server.accept().use { socket ->
                    socket.soTimeout = 5000
                    val input = socket.getInputStream().bufferedReader()
                    val lines = generateSequence { input.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                    val reply = "HTTP/1.1 403 Forbidden\r\nX-HWID-Max-Devices-Reached: 1\r\n" +
                        "Content-Length: 0\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().write(reply.toByteArray())
                    lines
                }
            }
            thread(isDaemon = true) { request.run() }
            val url = "http://127.0.0.1:${server.localPort}/s/example"
            val id = initialSubscriptionHwid("test", url)
            var attempts = 0
            val result = selectSubscriptionResponse(listOf("client", "fallback")) { ua, _ ->
                check(++attempts == 1)
                HttpUtil.getUrlContentAndHeaders(UrlContentRequest(url, timeout = 5000, userAgent = ua, hwid = id))
            }
            assertEquals(SubscriptionIssue.DEVICE_LIMIT, result?.issue)
            assertTrue(request.get(5, TimeUnit.SECONDS).any { it.equals("x-hwid: $id", true) })
        }
    }
}

package com.perqa.byebox.core

import android.content.Context
import com.perqa.byebox.data.ProxyConfig
import com.v2ray.ang.AppConfig
import com.v2ray.ang.core.CoreConfigManager
import com.v2ray.ang.core.CoreNativeManager
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import kotlin.system.measureTimeMillis

data class ProbeSummary(val total: Int, val ok: Int, val failed: Int)

object PingProbe {
    suspend fun probeConfigs(
        configs: List<ProxyConfig>,
        onStart: (config: ProxyConfig) -> Unit = { _ -> },
        onResult: (config: ProxyConfig, ping: Int?) -> Unit = { _, _ -> }
    ): ProbeSummary = coroutineScope {
        var ok = 0
        var failed = 0
        configs.chunked(8).forEach { batch ->
            batch.map { config ->
                async {
                    onStart(config)
                    config to probeTcpLatency(config)
                }
            }.awaitAll().forEach { (config, ping) ->
                if (ping != null) {
                    ok += 1
                } else {
                    failed += 1
                }
                onResult(config, ping)
            }
        }
        ProbeSummary(configs.size, ok, failed)
    }

    suspend fun probeOutbound(context: Context, id: String, rawUrl: String): Long? = withContext(Dispatchers.IO) {
        val url = rawUrl.trim().ifEmpty { AppConfig.DELAY_TEST_URL }.let {
            if (it.contains("://")) it else "https://$it"
        }
        try {
            CoreNativeManager.initCoreEnv(context)
            val config = CoreConfigManager.getV2rayConfig4Speedtest(context, id)
            if (!config.status || config.content.isBlank()) return@withContext null
            currentCoroutineContext().ensureActive()
            CoreNativeManager.measureOutboundDelay(config.content, url).takeIf { it >= 0 }?.coerceAtLeast(1)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** TCP determines probe order only. UDP-only and unknown endpoints remain eligible. */
    internal suspend fun fastestVerified(
        candidates: List<ProxyConfig>,
        tcp: Map<String, Int>,
        verify: suspend (ProxyConfig) -> Long?
    ): Pair<ProxyConfig, Long>? = coroutineScope {
        val ordered = candidates.sortedBy { tcp[it.id] ?: Int.MAX_VALUE }
        val started = System.nanoTime()
        for (batch in ordered.chunked(3)) {
            // Each native probe has a 12 s deadline. Limit additional work on large subscriptions.
            if (System.nanoTime() - started >= 24_000_000_000L) break
            val results = batch.map { candidate ->
                async { verify(candidate)?.let { candidate to it } }
            }.awaitAll()
            val best = results.filterNotNull().minByOrNull { it.second }
            if (best != null) return@coroutineScope best
        }
        null
    }

    suspend fun probeTcpLatency(config: ProxyConfig): Int? = withContext(Dispatchers.IO) {
        if (config.address.isBlank() || config.port <= 0) return@withContext null
        var socket: Socket? = null
        try {
            val elapsed = measureTimeMillis {
                socket = Socket()
                socket.soTimeout = 2500
                socket.connect(InetSocketAddress(config.address, config.port), 2500)
            }
            elapsed.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun probeResource(rawUrl: String): Boolean = withContext(Dispatchers.IO) {
        // Пустой/невалидный URL — не считаем успешной проверкой ресурса.
        if (rawUrl.isBlank()) return@withContext false
        val normalizedUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
        val connection = try {
            (URL(normalizedUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 3500
                readTimeout = 3500
                instanceFollowRedirects = false
            }
        } catch (_: Exception) {
            return@withContext false
        }
        try {
            val code = connection.responseCode
            code in 200..399 || code == 204 || code == 405
        } catch (_: Exception) {
            false
        } finally {
            connection.disconnect()
        }
    }
}

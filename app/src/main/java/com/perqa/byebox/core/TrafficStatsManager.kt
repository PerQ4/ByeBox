package com.perqa.byebox.core

import android.os.SystemClock
import com.v2ray.ang.AppConfig
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.currentCoroutineContext
import com.v2ray.ang.core.CoreServiceManager
import com.v2ray.ang.core.CustomProfile
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.util.JsonUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Singleton owner of the core outbound traffic counters.
 *
 * The v2ray core is configured with per-outbound proxy counters (tag = proxy+, either
 * uplink or downlink) that are RESET on every query. Polling them from more than one place
 * (previously the dashboard poller in MainScreenViewModel and the speed notification poller
 * in NotificationManager) caused the two pollers to steal accumulated bytes from each other,
 * so both readouts raced between 0 and the real value.
 *
 * This manager is the single owner of the native counters: it is the only component that
 * queries and resets them. Everything else — the dashboard speed cells and the speed
 * notification — consumes the StateFlows below instead of querying the core itself.
 */
object TrafficStatsManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var pollJob: Job? = null
    private val interactive = MutableStateFlow(true)
    private var generation = 0L
    data class Speed(val up: Long = 0, val down: Long = 0)
    private val currentSpeed = MutableStateFlow(Speed())
    val speed: StateFlow<Speed> = currentSpeed.asStateFlow()

    fun setInteractive(enabled: Boolean) {
        interactive.value = enabled
    }

    @Synchronized
    fun start(configJson: String? = null, screenOn: Boolean = true) {
        if (pollJob?.isActive == true) return
        val tags = extractProxyTags(configJson)
        val session = ++generation
        MmkvManager.encodeSettings(AppConfig.PREF_SPEED_UPLOAD_BPS, 0L)
        MmkvManager.encodeSettings(AppConfig.PREF_SPEED_DOWNLOAD_BPS, 0L)
        interactive.value = screenOn
        pollJob = scope.launch {
            var last = SystemClock.elapsedRealtime()
            pollTraffic(interactive) {
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - last
                if (elapsed <= 0) return@pollTraffic
                var up = 0L
                var down = 0L
                try {
                    CoreServiceManager.queryAllOutboundTrafficStats().forEach { stat ->
                        if (tags?.contains(stat.tag) ?: stat.tag.startsWith(AppConfig.TAG_PROXY)) {
                            when (stat.direction) {
                                AppConfig.UPLINK -> up += stat.value
                                AppConfig.DOWNLINK -> down += stat.value
                            }
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.w("ByeBox", "Traffic counters unavailable", e)
                    return@pollTraffic
                }
                last = now
                synchronized(this@TrafficStatsManager) {
                    if (generation != session) return@pollTraffic
                    val next = Speed((up * 1000.0 / elapsed).toLong(), (down * 1000.0 / elapsed).toLong())
                    val previous = currentSpeed.value
                    if (next.up != previous.up) MmkvManager.encodeSettings(AppConfig.PREF_SPEED_UPLOAD_BPS, next.up)
                    if (next.down != previous.down) MmkvManager.encodeSettings(AppConfig.PREF_SPEED_DOWNLOAD_BPS, next.down)
                    if (up > 0) MmkvManager.encodeSettings(SessionStatsManager.PREF_SESSION_UPLOAD_BYTES,
                        SessionStatsManager.uploadBytes() + up)
                    if (down > 0) MmkvManager.encodeSettings(SessionStatsManager.PREF_SESSION_DOWNLOAD_BYTES,
                        SessionStatsManager.downloadBytes() + down)
                    currentSpeed.value = next
                }
            }
        }
    }

    @Synchronized
    fun stop() {
        generation++
        pollJob?.cancel()
        pollJob = null
        currentSpeed.value = Speed()
        MmkvManager.encodeSettings(AppConfig.PREF_SPEED_UPLOAD_BPS, 0L)
        MmkvManager.encodeSettings(AppConfig.PREF_SPEED_DOWNLOAD_BPS, 0L)
    }

    /**
     * Collect the outbound tags carrying proxied traffic from a runtime config.
     *
     * Generated configs name every proxy outbound after {@link AppConfig.TAG_PROXY}, but
     * custom configs use arbitrary tags (for example "p1-frda-..."). Builtin service
     * outbounds are filtered out so only real proxy traffic is aggregated.
     */
    private fun extractProxyTags(configJson: String?): Set<String>? {
        if (configJson.isNullOrBlank()) return null

        return try {
            val root = JsonUtil.parseString(configJson) ?: return null
            CustomProfile.proxyTags(root)
        } catch (_: Exception) {
            null
        }
    }

    /** Formats a bytes-per-second value as a compact human-readable speed string. */
    fun formatSpeed(bytesPerSec: Long): String {
        return when {
            bytesPerSec >= 1_048_576L -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / 1_048_576.0)
            bytesPerSec >= 1024L -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
            else -> "$bytesPerSec B/s"
        }
    }
}

// The core accumulates bytes between reads. Screen-off time is included in the rate.
internal suspend fun pollTraffic(interactive: StateFlow<Boolean>, sample: () -> Unit) {
    var initial = true
    interactive.collectLatest { screenOn ->
        if (screenOn && !initial) sample()
        initial = false
        while (currentCoroutineContext().isActive) {
            delay(if (screenOn) AppConfig.SPEED_QUERY_INTERVAL_MS else 30_000L)
            sample()
        }
    }
}

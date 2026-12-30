package com.perqa.byebox.controls

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.VpnService
import android.widget.Toast
import com.amurcanov.tgwsproxy.ProxyController
import com.amurcanov.tgwsproxy.ProxyService
import com.amurcanov.tgwsproxy.TProxyLocale
import com.perqa.byebox.R
import com.perqa.byebox.core.SessionStatsManager
import com.perqa.byebox.core.TgwsLang
import com.perqa.byebox.data.PreferenceKeys
import com.perqa.byebox.data.ProfilePresetManager
import com.perqa.byebox.widget.WidgetHost
import com.v2ray.ang.AppConfig
import com.v2ray.ang.core.CoreServiceManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.util.MessageUtil
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Widget and tile commands run in the main process. The VPN daemon publishes its own results. */
internal object QuickControls {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val refreshLock = Mutex()
    private val snapshots = MutableStateFlow<ControlState?>(null)
    val state = snapshots.filterNotNull()
    val telegram = combine(
        ProxyService.isStarting, ProxyService.isRunning, ProxyService.isVerifiedRunning,
        ProxyService.hasReceivedData, ::telegramStatus
    ).stateIn(scope, SharingStarted.Lazily, Status.OFF)
    private var preferences: SharedPreferences.OnSharedPreferenceChangeListener? = null
    @Volatile private var vpnTransition: Status? = null
    private var timeout: Job? = null
    private var proxyCommand: Job? = null
    var profileRevision = 0L
        private set
    private var restarting = false

    fun initialize(context: Context) {
        preferences = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                PreferenceKeys.LANGUAGE -> {
                    TgwsLang.sync(context)
                    changed()
                }
                PreferenceKeys.DYNAMIC_PROFILES, PreferenceKeys.ACTIVE_PROFILE_ID,
                PreferenceKeys.BASE_PROFILE_DATA -> changed()
            }
        }
        context.getSharedPreferences(PreferenceKeys.BYEBOX_SETTINGS, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(preferences)
        scope.launch {
            changes.collect { refresh(context).join() }
        }
        scope.launch {
            telegram.collect { changed() }
        }
    }

    fun changed() { changes.tryEmit(Unit) }

    fun refresh(context: Context, force: Boolean = false): Job = scope.launch {
        withContext(Dispatchers.IO) {
            refreshLock.withLock {
                try {
                    val localized = TProxyLocale.wrap(context)
                    val snapshot = ControlState.read(localized)
                    if (force || snapshots.value != snapshot) {
                        snapshots.value = snapshot
                        WidgetHost.update(localized, snapshot)
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    android.util.Log.e("ByeBox", "Could not refresh quick controls", e)
                }
            }
        }
    }

    fun vpnStatus(context: Context) = vpnTransition ?:
        if (SessionStatsManager.isRunning(context)) Status.ONLINE else Status.OFF

    private fun transition(status: Status?, restart: Boolean = false) {
        timeout?.cancel()
        restarting = restart
        vpnTransition = status
        if (status != null) {
            // Recover from a failed start or a daemon that died without sending a reply.
            timeout = scope.launch {
                delay(12_000)
                restarting = false
                vpnTransition = null
                changed()
            }
        }
        changed()
    }

    fun coreEvent(event: Int) {
        when (event) {
            AppConfig.MSG_STATE_RESTART -> transition(Status.STARTING, restart = true)
            AppConfig.MSG_STATE_STOP_SUCCESS -> if (!restarting) transition(null)
            AppConfig.MSG_STATE_START_SUCCESS, AppConfig.MSG_STATE_START_FAILURE -> transition(null)
        }
    }

    fun permission(context: Context): Intent? =
        if (SettingsManager.isVpnMode() && vpnStatus(context) == Status.OFF) VpnService.prepare(context) else null

    fun toggleVpn(context: Context, startOnly: Boolean = false) {
        val status = vpnStatus(context)
        if (status.busy || (startOnly && status.active)) return
        try {
            if (status.active) {
                transition(Status.STOPPING)
                CoreServiceManager.stopVService(context)
            } else {
                transition(Status.STARTING)
                if (!CoreServiceManager.startVServiceFromToggle(context)) transition(null)
            }
        } catch (_: Exception) {
            transition(null)
            failure(context)
        }
    }

    fun toggleTelegram(context: Context): Job {
        proxyCommand?.takeIf { it.isActive }?.let { return it }
        val app = context.applicationContext
        return scope.launch {
            try {
                if (ProxyService.isRunning.value || ProxyService.isStarting.value) {
                    ProxyController.stop(app)
                } else {
                    // DataStore suspends for disk reads. Keep validation toasts on the main thread.
                    val started = ProxyController.startFromSavedSettings(app, showInvalidPortToast = true)
                    if (started) withTimeoutOrNull(1500) {
                        combine(ProxyService.isStarting, ProxyService.isRunning) { a, b -> a || b }.first { it }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                failure(app)
            } finally {
                changed()
            }
        }.also { proxyCommand = it }
    }

    fun select(context: Context, id: String) {
        if (!Profiles.read(context).canSelect(id) || vpnTransition != null) return
        val active = SessionStatsManager.isRunning(context)
        if (!ProfilePresetManager.switchActiveProfile(context, id)) {
            failure(context)
            return
        }
        profileRevision++
        if (active) {
            transition(Status.STARTING, restart = true)
            MessageUtil.sendMsg2Service(context, AppConfig.MSG_STATE_RESTART, "")
        }
        changed()
    }

    fun failure(context: Context) {
        Toast.makeText(context, TProxyLocale.wrap(context).getString(R.string.widget_fallback), Toast.LENGTH_SHORT).show()
    }
}

/** Explicit, non-exported bridge from the daemon and the Telegram widget to the app process. */
class ControlUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val task = if (intent.action == TOGGLE_TELEGRAM) {
            QuickControls.toggleTelegram(app)
        } else {
            QuickControls.coreEvent(intent.getIntExtra(EVENT, 0))
            QuickControls.refresh(app, force = !intent.hasExtra(EVENT))
        }
        val token = goAsync()
        task.invokeOnCompletion { token.finish() }
    }

    companion object {
        const val TOGGLE_TELEGRAM = "com.perqa.byebox.widget.TELEGRAM"
        private const val EVENT = "event"
        fun notify(context: Context, event: Int) {
            context.sendBroadcast(Intent(context, ControlUpdateReceiver::class.java).putExtra(EVENT, event))
        }
    }
}

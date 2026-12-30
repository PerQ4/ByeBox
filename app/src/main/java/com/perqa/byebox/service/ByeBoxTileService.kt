package com.perqa.byebox.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.edit
import com.amurcanov.tgwsproxy.ProxyTileService
import com.amurcanov.tgwsproxy.TProxyLocale
import com.perqa.byebox.R
import com.perqa.byebox.controls.*
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.*

class ByeBoxTileService : ControlTileService(QuickTile.VPN)

enum class QuickTile(val service: Class<out TileService>, val icon: Int, val label: Int) {
    VPN(ByeBoxTileService::class.java, R.drawable.ic_qs_vpn, R.string.qs_vpn),
    PROFILE(ByeBoxProfileTileService::class.java, R.drawable.ic_quick_switch, R.string.qs_profile_tile_label),
    TELEGRAM(ProxyTileService::class.java, R.drawable.ic_qs_telegram, R.string.qs_telegram);

    fun markAdded(context: Context, added: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(name, false) != added) prefs.edit { putBoolean(name, added) }
    }

    companion object {
        // Old "qs_tiles" entries were based on a private API and could remain true forever.
        const val PREFS = "added_quick_tiles"
    }
}

internal data class TilePresentation(val title: String, val detail: String, val state: Int)

internal fun QuickTile.presentation(context: Context, data: ControlState): TilePresentation {
    if (this == QuickTile.PROFILE) {
        return TilePresentation(
            context.getString(label), data.profiles.current?.name.orEmpty(),
            if (data.vpn.busy) Tile.STATE_UNAVAILABLE else Tile.STATE_INACTIVE
        )
    }
    val vpn = this == QuickTile.VPN
    val status = if (vpn) data.vpn else data.telegram
    return TilePresentation(
        if (vpn && !data.vpnMode) "ByeBox " + context.getString(R.string.widget_proxy) else context.getString(label),
        when {
            vpn && status.active && data.server != null -> data.server
            !vpn && status == Status.ONLINE -> context.getString(R.string.widget_connected)
            else -> context.getString(status.text)
        },
        when {
            status.busy -> Tile.STATE_UNAVAILABLE
            status.active -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
    )
}

/** Standard (non-active) tiles subscribe only while visible, including across shade reopens. */
abstract class ControlTileService(private val kind: QuickTile) : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var listening: Job? = null

    override fun onTileAdded() {
        super.onTileAdded()
        kind.markAdded(this, true)
    }

    override fun onTileRemoved() {
        kind.markAdded(this, false)
        super.onTileRemoved()
    }

    override fun onStartListening() {
        super.onStartListening()
        kind.markAdded(this, true)
        listening?.cancel()
        listening = scope.launch {
            QuickControls.refresh(applicationContext).join()
            QuickControls.state.collect { snapshot ->
                val data = kind.presentation(TProxyLocale.wrap(this@ControlTileService), snapshot)
                qsTile?.apply {
                    icon = Icon.createWithResource(this@ControlTileService, kind.icon)
                    state = data.state
                    label = if (Build.VERSION.SDK_INT < 29 && kind == QuickTile.PROFILE) data.detail else data.title
                    if (Build.VERSION.SDK_INT >= 29) subtitle = data.detail
                    if (Build.VERSION.SDK_INT >= 30) stateDescription = data.detail
                    contentDescription = listOf(data.title, data.detail).joinToString(", ")
                    updateTile()
                }
            }
        }
    }

    override fun onStopListening() {
        listening?.cancel()
        listening = null
        super.onStopListening()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun(::performAction) else performAction()
    }

    private fun performAction() {
        try {
            when (kind) {
                QuickTile.VPN -> {
                    if (QuickControls.vpnStatus(this) == Status.OFF &&
                        (MmkvManager.getSelectServer().isNullOrEmpty() || QuickControls.permission(this) != null)
                    ) open(Control.VPN) else QuickControls.toggleVpn(this)
                }
                QuickTile.TELEGRAM -> QuickControls.toggleTelegram(this)
                QuickTile.PROFILE -> {
                    val profiles = Profiles.read(this)
                    if (profiles.needsPicker) open(Control.PROFILE)
                    else ControlActivity.switchPair(this, profiles)
                }
            }
        } catch (_: Exception) {
            QuickControls.failure(this)
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun open(control: Control) {
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(ControlActivity.pending(this, control))
        else startActivityAndCollapse(ControlActivity.intent(this, control))
    }
}

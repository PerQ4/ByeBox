package com.perqa.byebox.controls

import android.content.Context
import com.perqa.byebox.R
import com.perqa.byebox.core.SessionStatsManager
import com.perqa.byebox.data.PreferenceKeys
import com.perqa.byebox.data.ProfilePresetManager
import com.perqa.byebox.ui.main.dashboard.localizedProfileName
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager

internal enum class Control { VPN, TELEGRAM, PROFILE }

internal enum class Status(val text: Int) {
    OFF(R.string.widget_off),
    STARTING(R.string.widget_connecting),
    STOPPING(R.string.widget_stopping),
    LISTENING(R.string.widget_waiting),
    ONLINE(R.string.widget_ready);

    val active get() = this == ONLINE || this == LISTENING
    val busy get() = this == STARTING || this == STOPPING
}

internal fun telegramStatus(starting: Boolean, running: Boolean, verified: Boolean, received: Boolean) = when {
    starting || (running && !verified) -> Status.STARTING
    !running -> Status.OFF
    received -> Status.ONLINE
    else -> Status.LISTENING
}

internal data class Preset(val id: String, val name: String)
internal data class Profiles(val items: List<Preset>, val selected: String?) {
    val current = items.find { it.id == selected } ?: items.firstOrNull()
    val other get() = if (items.size == 2) items.firstOrNull { it.id != current?.id } else null
    val needsPicker get() = items.size > 2
    fun canSelect(id: String) = current?.id != id && items.any { it.id == id }

    companion object {
        fun read(context: Context): Profiles {
            val prefs = context.getSharedPreferences(PreferenceKeys.BYEBOX_SETTINGS, Context.MODE_PRIVATE)
            val lang = prefs.getString(PreferenceKeys.LANGUAGE, "system") ?: "system"
            val items = ProfilePresetManager.loadProfiles(context).distinctBy { it.id }.map {
                Preset(it.id, it.localizedProfileName(lang))
            }
            return Profiles(items, prefs.getString(PreferenceKeys.ACTIVE_PROFILE_ID, "base"))
        }
    }
}

internal data class ControlState(
    val vpn: Status,
    val telegram: Status,
    val vpnMode: Boolean,
    val server: String?,
    val sessionBase: Long,
    val profiles: Profiles,
    val locale: String = ""
) {
    companion object {
        fun read(context: Context): ControlState {
            val config = MmkvManager.getSelectServer()?.let { MmkvManager.decodeServerConfig(it) }
            val vpn = QuickControls.vpnStatus(context)
            return ControlState(
                vpn, QuickControls.telegram.value,
                SettingsManager.isVpnMode(),
                config?.remarks?.trim()?.takeIf { it.isNotBlank() }?.take(100),
                if (vpn.active) SessionStatsManager.chronometerBase() else 0L,
                Profiles.read(context), context.resources.configuration.locales.toLanguageTags()
            )
        }
    }
}

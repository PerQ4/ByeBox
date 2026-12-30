package com.perqa.byebox.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.perqa.byebox.MainActivity
import com.perqa.byebox.R
import com.perqa.byebox.controls.*

private const val ROOT = android.R.id.background

/** Uses the same RemoteViews for the launcher, the in-app gallery and render tests. */
internal fun widgetViews(
    context: Context,
    kind: WidgetKind,
    data: ControlState,
    wide: Boolean = false,
    preview: Boolean = false,
    compactPanel: Boolean = false
): RemoteViews {
    val layout = when (kind) {
        WidgetKind.PANEL -> R.layout.widget_panel
        WidgetKind.VPN_CARD, WidgetKind.TG_CARD -> R.layout.widget_card
        WidgetKind.VPN_ISLAND -> R.layout.widget_vpn_island
        WidgetKind.TG_ISLAND -> R.layout.widget_tg_island
        WidgetKind.PROFILE -> R.layout.widget_profile
        else -> if (wide) R.layout.widget_switch else R.layout.widget_icon
    }
    val views = RemoteViews(context.packageName, layout)
    val profile = data.profiles.current?.name ?: context.getString(R.string.widget_base)
    val vpn = if (data.vpnMode) "VPN" else context.getString(R.string.widget_proxy)
    val telegram = context.getString(R.string.widget_tg_name)
    val status = if (kind.telegram) data.telegram else data.vpn
    val title = if (kind.telegram) telegram else vpn
    val power = when {
        kind.telegram -> if (status.active) R.drawable.widget_tg_on else R.drawable.widget_tg_off
        !status.active -> R.drawable.widget_vpn_off
        else -> R.drawable.widget_vpn_on
    }

    fun RemoteViews.textColor(id: Int, color: Int) {
        if (Build.VERSION.SDK_INT >= 31) setColor(id, "setTextColor", color)
        else setTextColor(id, context.getColor(color))
    }

    fun RemoteViews.bind(id: Int, action: Control) {
        val state = if (action == Control.VPN) data.vpn else data.telegram
        val desc = if (action == Control.PROFILE) {
            when {
                data.profiles.needsPicker -> context.getString(R.string.widget_pick) + ", " + profile
                data.profiles.other != null -> context.getString(R.string.widget_cycle, profile)
                else -> profile + ", " + context.getString(R.string.widget_one_profile)
            }
        } else {
            val label = if (action == Control.VPN) vpn else telegram
            val verb = if (state.active) R.string.widget_stop else R.string.widget_start
            val detail = if (state.busy) label else context.getString(verb, label)
            detail + ", " + context.getString(if (action == Control.TELEGRAM && state == Status.ONLINE)
                R.string.widget_connected else state.text)
        }
        setContentDescription(id, desc)
        if (!preview) {
            val pending = if (action == Control.TELEGRAM) {
                val intent = Intent(context, ControlUpdateReceiver::class.java).setAction(ControlUpdateReceiver.TOGGLE_TELEGRAM)
                PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            } else ControlActivity.pending(context, action)
            setOnClickPendingIntent(id, pending)
        }
    }

    fun RemoteViews.time(compact: Boolean = false) {
        val running = !kind.telegram && status.active
        val live = running && !preview
        setChronometer(R.id.widget_clock, data.sessionBase, null, live)
        setViewVisibility(R.id.widget_clock, if (live) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_headline, if (live) View.GONE else View.VISIBLE)
        val label = when {
            live -> ""
            running -> "42:16" // gallery only
            status == Status.ONLINE -> context.getString(R.string.widget_connected)
            compact && status == Status.OFF -> context.getString(R.string.widget_short_off)
            else -> context.getString(status.text)
        }
        setTextViewText(R.id.widget_headline, label)
    }

    return views.apply {
        if (kind == WidgetKind.PANEL || kind == WidgetKind.VPN_ISLAND) {
            setTextViewText(R.id.widget_server, data.server ?: context.getString(R.string.widget_choose))
        }
        when (kind) {
            WidgetKind.PANEL -> {
                setViewVisibility(R.id.widget_caption_row, if (compactPanel) View.GONE else View.VISIBLE)
                val caption = if (data.vpnMode && status.active) context.getString(R.string.widget_vpn_active) else "ByeBox $vpn"
                setTextViewText(R.id.widget_label, caption)
                setImageViewResource(R.id.widget_power, power)
                time()
                setTextViewText(R.id.widget_profile_label, profile)
                val on = data.telegram.active
                setInt(R.id.widget_telegram, "setBackgroundResource", if (on) R.drawable.widget_left_active else R.drawable.widget_left)
                setImageViewResource(R.id.widget_plane, if (on) R.drawable.widget_plane_on else R.drawable.widget_plane)
                textColor(R.id.widget_tg_label, if (on) R.color.widget_on_secondary else R.color.widget_on_surface_variant)
                bind(R.id.widget_power, Control.VPN)
                bind(R.id.widget_telegram, Control.TELEGRAM)
                bind(R.id.widget_profile, Control.PROFILE)
                setContentDescription(R.id.widget_summary, context.getString(R.string.widget_open) + ", " + caption + ", " + data.server.orEmpty())
                if (!preview) {
                    val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    setOnClickPendingIntent(R.id.widget_summary, PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
                }
            }
            WidgetKind.VPN_CARD, WidgetKind.TG_CARD -> {
                val background = when {
                    !status.active -> R.drawable.widget_panel
                    kind.telegram -> R.drawable.widget_card_tg
                    else -> R.drawable.widget_card_vpn
                }
                val color = when {
                    !status.active -> R.color.widget_on_surface
                    kind.telegram -> R.color.widget_on_secondary_container
                    else -> R.color.widget_on_primary_container
                }
                setInt(ROOT, "setBackgroundResource", background)
                setImageViewResource(R.id.widget_power, power)
                setImageViewResource(R.id.widget_mark, when {
                    kind.telegram && status.active -> R.drawable.widget_trail
                    status.active -> R.drawable.widget_wave
                    else -> R.drawable.widget_flat
                })
                setTextViewText(R.id.widget_label, title)
                textColor(R.id.widget_label, color)
                textColor(R.id.widget_headline, color)
                textColor(R.id.widget_clock, color)
                time()
                bind(ROOT, if (kind.telegram) Control.TELEGRAM else Control.VPN)
            }
            WidgetKind.VPN_ISLAND -> {
                setTextViewText(R.id.widget_label, vpn)
                setImageViewResource(R.id.widget_power, power)
                setImageViewResource(R.id.widget_mark, if (status.active) R.drawable.widget_wave else R.drawable.widget_flat)
                time(compact = true)
                bind(ROOT, Control.VPN)
            }
            WidgetKind.TG_ISLAND -> {
                setInt(ROOT, "setBackgroundResource", if (status.active) R.drawable.widget_tg_pill else R.drawable.widget_pill)
                setImageViewResource(R.id.widget_power, if (status.active) R.drawable.widget_plane_tonal else R.drawable.widget_plane)
                textColor(R.id.widget_label, if (status.active) R.color.widget_on_secondary_container else R.color.widget_on_surface)
                bind(ROOT, Control.TELEGRAM)
            }
            WidgetKind.PROFILE -> {
                setTextViewText(R.id.widget_label, profile)
                bind(ROOT, Control.PROFILE)
            }
            WidgetKind.VPN_MINI, WidgetKind.TG_MINI -> {
                setImageViewResource(if (wide) R.id.widget_power else ROOT, power)
                if (wide) {
                    setTextViewText(R.id.widget_label, title)
                    time(compact = true)
                }
                bind(ROOT, if (kind.telegram) Control.TELEGRAM else Control.VPN)
            }
        }
    }
}

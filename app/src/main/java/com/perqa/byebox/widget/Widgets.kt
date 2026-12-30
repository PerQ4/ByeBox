package com.perqa.byebox.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.perqa.byebox.R
import com.perqa.byebox.controls.ControlState
import com.perqa.byebox.controls.QuickControls

class PanelWidget : ByeBoxWidget()
class VpnCardWidget : ByeBoxWidget()
class TelegramCardWidget : ByeBoxWidget()
class VpnIslandWidget : ByeBoxWidget()
class TelegramIslandWidget : ByeBoxWidget()
class ProfileWidget : ByeBoxWidget()
class VpnMiniWidget : ByeBoxWidget()
class TelegramMiniWidget : ByeBoxWidget()

abstract class ByeBoxWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context)

    private fun refresh(context: Context) {
        val token = goAsync()
        QuickControls.refresh(context.applicationContext, force = true).invokeOnCompletion { token.finish() }
    }
}

internal enum class WidgetKind(val provider: Class<out ByeBoxWidget>, val nameId: Int) {
    PANEL(PanelWidget::class.java, R.string.widget_panel),
    VPN_CARD(VpnCardWidget::class.java, R.string.widget_vpn_card),
    TG_CARD(TelegramCardWidget::class.java, R.string.widget_tg_card),
    VPN_ISLAND(VpnIslandWidget::class.java, R.string.widget_vpn_island),
    TG_ISLAND(TelegramIslandWidget::class.java, R.string.widget_tg_island),
    PROFILE(ProfileWidget::class.java, R.string.widget_profile),
    VPN_MINI(VpnMiniWidget::class.java, R.string.widget_vpn),
    TG_MINI(TelegramMiniWidget::class.java, R.string.widget_tg);

    val mini get() = this == VPN_MINI || this == TG_MINI
    val telegram get() = this == TG_CARD || this == TG_ISLAND || this == TG_MINI
}

internal object WidgetHost {
    fun update(context: Context, data: ControlState) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        for (kind in WidgetKind.entries) {
            try {
                val ids = manager.getAppWidgetIds(ComponentName(context, kind.provider))
                if (ids.isEmpty()) continue
                val regular = widgetViews(context, kind, data)
                when {
                    kind == WidgetKind.PANEL -> responsive(
                        manager, ids, widgetViews(context, kind, data, compactPanel = true), regular, height = true
                    )
                    kind.mini -> responsive(manager, ids, regular, widgetViews(context, kind, data, wide = true))
                    else -> manager.updateAppWidget(ids, regular)
                }
            } catch (e: RuntimeException) {
                android.util.Log.w("ByeBox", "Cannot update ${kind.name} widget", e)
            }
        }
    }

    private fun responsive(
        manager: AppWidgetManager, ids: IntArray, compact: RemoteViews, expanded: RemoteViews,
        height: Boolean = false
    ) {
        val threshold = if (height) 150 else 122
        if (Build.VERSION.SDK_INT >= 31) {
            val small = if (height) SizeF(230f, 104f) else SizeF(40f, 40f)
            val large = if (height) SizeF(230f, threshold.toFloat()) else SizeF(threshold.toFloat(), 40f)
            manager.updateAppWidget(ids, RemoteViews(mapOf(small to compact, large to expanded)))
            return
        }
        // Older launchers report the short and long edges across orientations.
        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val min = options.getInt(if (height) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val max = options.getInt(if (height) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
            manager.updateAppWidget(id, when {
                min >= threshold -> expanded
                max < threshold -> compact
                height -> RemoteViews(compact, expanded)
                else -> RemoteViews(expanded, compact)
            })
        }
    }
}

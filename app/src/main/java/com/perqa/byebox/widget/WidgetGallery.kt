package com.perqa.byebox.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.perqa.byebox.R
import com.perqa.byebox.controls.*
import com.perqa.byebox.widget.WidgetKind.*
import java.util.Locale

@Composable
internal fun Context.localized(language: String): Context {
    val base = this
    val config = LocalConfiguration.current
    return remember(base, config, language) {
        if (language == "system") base else base.createConfigurationContext(
            Configuration(config).apply { setLocale(Locale.forLanguageTag(language)) }
        )
    }
}

internal fun previewState(strings: Context, active: Boolean = true): ControlState {
    val status = if (active) Status.ONLINE else Status.OFF
    return ControlState(status, status, true, strings.getString(R.string.widget_preview_server), 0,
        Profiles(listOf(Preset("base", strings.getString(R.string.widget_base)),
            Preset("work", strings.getString(R.string.widget_preview_profile))), "work"))
}

private fun pin(context: Context, kind: WidgetKind) {
    val manager = AppWidgetManager.getInstance(context)
    if (Build.VERSION.SDK_INT >= 26 && manager != null && manager.isRequestPinAppWidgetSupported) {
        val sent = runCatching {
            manager.requestPinAppWidget(ComponentName(context, kind.provider), null, null)
        }.getOrDefault(false)
        if (sent) return
    }
    Toast.makeText(context, context.getString(R.string.widget_manual), Toast.LENGTH_LONG).show()
}

@Composable
internal fun WidgetGallery(strings: Context, showVpn: Boolean, showTgws: Boolean) {
    val sample = remember(strings) { previewState(strings) }
    @Composable fun section(title: Int, cells: String) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(strings.getString(title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            Text(cells, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    @Composable fun RowScope.item(kind: WidgetKind, height: Int) {
        val label = strings.getString(R.string.widget_add, strings.getString(kind.nameId))
        Column(
            modifier = Modifier.weight(1f).semantics { contentDescription = label }
                .clickable(role = Role.Button, onClickLabel = label) { pin(strings, kind) },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            key(kind, strings) {
                AndroidView(
                    factory = { context ->
                        widgetViews(strings, kind, sample, preview = true).apply(context, FrameLayout(context)).apply {
                            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                        }
                    },
                    modifier = Modifier.height(height.dp).fillMaxWidth()
                )
            }
            Row(Modifier.padding(top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary)
                Text(strings.getString(kind.nameId), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    val gap = Arrangement.spacedBy(8.dp)
    if (showVpn && showTgws) {
        section(R.string.widget_panel, "4 × 2")
        Row { item(PANEL, 162) }
    }
    section(R.string.widget_card, "2 × 2")
    Row(horizontalArrangement = gap) {
        if (showVpn) item(VPN_CARD, 154)
        if (showTgws) item(TG_CARD, 154)
        if (!showVpn || !showTgws) Spacer(Modifier.weight(1f))
    }
    section(R.string.widget_island, if (showVpn) "4 × 1 · 2 × 1" else "2 × 1")
    if (showVpn) Row { item(VPN_ISLAND, 74) }
    Row(horizontalArrangement = gap) {
        if (showTgws) item(TG_ISLAND, 64)
        if (showVpn) item(PROFILE, 64)
        if (!showVpn || !showTgws) Spacer(Modifier.weight(1f))
    }
    section(R.string.widget_mini, "1 × 1 · 2 × 1")
    Row(horizontalArrangement = gap) {
        if (showVpn) item(VPN_MINI, 70)
        if (showTgws) item(TG_MINI, 70)
    }
    Text(strings.getString(R.string.widget_manual), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

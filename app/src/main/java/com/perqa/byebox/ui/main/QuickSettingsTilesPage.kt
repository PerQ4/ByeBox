package com.perqa.byebox.ui.main

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.perqa.byebox.findActivity
import com.perqa.byebox.service.QuickTile
import com.perqa.byebox.widget.WidgetGallery
import com.perqa.byebox.widget.localized

@Composable
fun QuickSettingsTilesPage(
    scaleFactor: Float,
    cornerRoundness: String,
    language: String,
    showTgws: Boolean,
    showVpn: Boolean = true
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val strings = context.localized(language)
    var gallery by rememberSaveable { mutableStateOf(false) }
    val prefs = remember(context) { context.getSharedPreferences(QuickTile.PREFS, Context.MODE_PRIVATE) }
    val added = remember { mutableStateMapOf<String, Boolean>() }
    DisposableEffect(prefs) {
        fun read() = QuickTile.entries.forEach { added[it.name] = prefs.getBoolean(it.name, false) }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> read() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        read()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val tiles = QuickTile.entries.filter { if (it == QuickTile.TELEGRAM) showTgws else showVpn }
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null
    var requesting by remember { mutableStateOf(false) }

    fun request(tile: QuickTile) {
        fun hint() = Toast.makeText(context, Loc.get("tile_add_manual", language), Toast.LENGTH_LONG).show()
        if (Build.VERSION.SDK_INT < 33 || activity == null) return hint()
        if (requesting) return
        val manager = activity.getSystemService(StatusBarManager::class.java) ?: return hint()
        requesting = true
        try {
            manager.requestAddTileService(
                ComponentName(activity, tile.service), strings.getString(tile.label),
                Icon.createWithResource(activity, tile.icon), activity.mainExecutor
            ) { result ->
                requesting = false
                when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED,
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> tile.markAdded(context, true)
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> tile.markAdded(context, false)
                    else -> hint()
                }
            }
        } catch (_: RuntimeException) {
            requesting = false
            hint()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SegmentedSelector(
            options = listOf(false to Loc.get("tiles_tab", language), true to Loc.get("widgets_tab", language)),
            selected = gallery, onSelected = { gallery = it }
        )
        if (gallery) {
            WidgetGallery(strings, showVpn, showTgws)
            return@Column
        }
        SettingsGroup(title = Loc.get("tiles_group", language)) {
            tiles.forEachIndexed { index, tile ->
                val isAdded = added[tile.name] == true
                val (key, icon) = when (tile) {
                    QuickTile.VPN -> "tiles_toggle" to Icons.Filled.Shield
                    QuickTile.PROFILE -> "tiles_cycle" to Icons.Filled.Repeat
                    QuickTile.TELEGRAM -> "tiles_tgws" to Icons.AutoMirrored.Filled.Send
                }
                SettingsRowSurface(
                    top = index == 0, bottom = index == tiles.lastIndex,
                    selected = isAdded, scaleFactor = scaleFactor, cornerRoundness = cornerRoundness,
                    onClick = if (isAdded) null else ({ request(tile) })
                ) {
                    if (showLeadingIcon()) SettingsRowIcon(
                        icon = icon, containerAlpha = if (isAdded) 0.42f else 0.18f,
                        contentColor = if (isAdded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        cornerRoundness = cornerRoundness
                    )
                    Column(Modifier.weight(1f)) {
                        SettingsRowText(Loc.get(key, language), Loc.get(key + "_sub", language))
                        Text(
                            Loc.get(if (isAdded) "tiles_added" else "tiles_add_btn", language),
                            modifier = Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        for (key in listOf(if (supported) "tiles_note" else "tiles_unsupported", "tiles_longpress")) {
            Text(Loc.get(key, language), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.settingsSubtitleColor, modifier = Modifier.padding(horizontal = 8.dp))
        }
    }
}

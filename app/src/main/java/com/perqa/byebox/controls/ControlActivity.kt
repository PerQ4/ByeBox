package com.perqa.byebox.controls

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.amurcanov.tgwsproxy.TProxyLocale
import com.perqa.byebox.MainActivity
import com.perqa.byebox.R
import com.perqa.byebox.data.PreferenceKeys
import com.perqa.byebox.theme.AppTheme
import com.perqa.byebox.theme.ByeBoxTheme
import com.perqa.byebox.theme.DarkThemeStyle
import com.perqa.byebox.ui.main.SettingsRowSurface
import com.v2ray.ang.handler.MmkvManager

/** Private entry point for operations that can require a system prompt or a chooser. */
class ControlActivity : ComponentActivity() {
    private val grant = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) QuickControls.toggleVpn(this, startOnly = true)
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent.action) {
            Control.PROFILE.name -> {
                val profiles = Profiles.read(this)
                if (profiles.needsPicker) {
                    val prefs = getSharedPreferences(PreferenceKeys.BYEBOX_SETTINGS, MODE_PRIVATE)
                    val theme = AppTheme.entries.find { it.name == prefs.getString("app_theme", "") }
                    val dark = DarkThemeStyle.entries.find { it.name == prefs.getString(PreferenceKeys.DARK_THEME_STYLE, "") }
                    val strings = TProxyLocale.wrap(this)
                    setContent {
                        ByeBoxTheme(theme ?: AppTheme.SYSTEM_DYNAMIC, darkThemeStyle = dark ?: DarkThemeStyle.STANDARD) {
                            ProfilePicker(profiles, strings, onDismiss = ::finish) { id ->
                                QuickControls.select(this, id)
                                finish()
                            }
                        }
                    }
                    return
                }
                if (savedInstanceState == null) switchPair(this, profiles)
            }
            Control.VPN.name -> {
                if (savedInstanceState != null) return // Permission result is delivered by ActivityResultRegistry.
                try {
                    if (QuickControls.vpnStatus(this) == Status.OFF && MmkvManager.getSelectServer().isNullOrEmpty()) {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK))
                    } else {
                        val request = QuickControls.permission(this)
                        if (request != null) {
                            grant.launch(request)
                            return
                        }
                        QuickControls.toggleVpn(this)
                    }
                } catch (_: Exception) {
                    QuickControls.failure(this)
                }
            }
        }
        finish()
    }

    companion object {
        internal fun switchPair(context: Context, profiles: Profiles) {
            val target = profiles.other
            if (target != null) QuickControls.select(context, target.id)
            else Toast.makeText(context, TProxyLocale.wrap(context).getString(R.string.widget_one_profile), Toast.LENGTH_SHORT).show()
        }

        internal fun intent(context: Context, action: Control) =
            Intent(context, ControlActivity::class.java).setAction(action.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)

        internal fun pending(context: Context, action: Control): PendingIntent =
            PendingIntent.getActivity(context, 0, intent(context, action), PendingIntent.FLAG_IMMUTABLE)
    }
}

@Composable
internal fun ProfilePicker(profiles: Profiles, strings: Context, onDismiss: () -> Unit, select: (String) -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = .46f))
            .pointerInput(onDismiss) { detectTapGestures { onDismiss() } })
        Surface(
            modifier = Modifier.safeDrawingPadding().padding(20.dp).widthIn(max = 400.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    strings.getString(R.string.widget_pick),
                    Modifier.padding(start = 8.dp, top = 6.dp, bottom = 16.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    itemsIndexed(profiles.items, key = { _, item -> item.id }) { index, item ->
                        val active = item.id == profiles.current?.id
                        SettingsRowSurface(
                            top = index == 0, bottom = index == profiles.items.lastIndex,
                            selected = active, radio = true,
                            onClick = { if (active) onDismiss() else select(item.id) }
                        ) {
                            Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            if (active) Text(strings.getString(R.string.widget_current), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(top = 8.dp)) {
                    Text(strings.getString(android.R.string.cancel))
                }
            }
        }
    }
}

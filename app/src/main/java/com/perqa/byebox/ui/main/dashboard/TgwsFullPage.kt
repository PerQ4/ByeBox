package com.perqa.byebox.ui.main.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.perqa.byebox.controls.QuickControls
import com.perqa.byebox.controls.Status
import com.amurcanov.tgwsproxy.SettingsStore
import com.perqa.byebox.theme.ByeBoxShapes
import com.perqa.byebox.ui.main.ConnectionStatus
import com.perqa.byebox.ui.main.Loc
import com.perqa.byebox.ui.main.MainScreenViewModel
import com.perqa.byebox.ui.main.TgWsProxySettingsContent

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TgwsFullPage(
    language: String = "ru",
    cornerRoundness: String = "expressive",
    modifier: Modifier = Modifier,
    viewModel: MainScreenViewModel? = null
) {
    val context = LocalContext.current
    val settingsStore = remember { SettingsStore(context) }

    val proxyStatus by QuickControls.telegram.collectAsStateWithLifecycle()
    val isRunning = proxyStatus.active
    val cfEnabled by settingsStore.cfproxyEnabled.collectAsStateWithLifecycle(initialValue = true)
    val poolSize by settingsStore.poolSize.collectAsStateWithLifecycle(initialValue = 4)
    val port by settingsStore.port.collectAsStateWithLifecycle(initialValue = "1443")

    var applyMode by remember { mutableStateOf("packages") }

    val status = when {
        isRunning -> ConnectionStatus.CONNECTED
        proxyStatus.busy -> ConnectionStatus.CONNECTING
        else -> ConnectionStatus.DISCONNECTED
    }
    val statusText = proxyStatus.telegramLabel(language)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        ConnectionPanel(
            title = Loc.get("title_telegram", language),
            subtitle = statusText,
            status = status,
            language = language,
            expressive = cornerRoundness == "expressive",
            pulse = false,
            onToggle = { QuickControls.toggleTelegram(context) }
        )
        Surface(
            shape = ByeBoxShapes.card(cornerRoundness == "expressive"),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(Modifier.padding(vertical = 12.dp)) {
                TelegramExpandedContent(
                    context = context,
                    language = language,
                    isRunning = isRunning,
                    cfEnabled = cfEnabled,
                    poolSize = poolSize,
                    port = port,
                    applyMode = applyMode,
                    onApplyModeChange = { applyMode = it },
                    cornerRoundness = cornerRoundness
                )
            }
        }

        TgWsProxySettingsContent(
            scaleFactor = 0.90f,
            cornerRoundness = cornerRoundness,
            language = language,
            viewModel = viewModel
        )
    }
}

package com.perqa.byebox.ui.main.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amurcanov.tgwsproxy.ProxyController
import com.amurcanov.tgwsproxy.ProxyService
import com.amurcanov.tgwsproxy.SettingsStore
import com.perqa.byebox.theme.ByeBoxShapes
import com.perqa.byebox.ui.main.ConnectionStatus
import com.perqa.byebox.ui.main.Loc
import com.perqa.byebox.ui.main.MainScreenViewModel
import com.perqa.byebox.ui.main.TgWsProxySettingsContent
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TgwsFullPage(
    language: String = "ru",
    cornerRoundness: String = "expressive",
    modifier: Modifier = Modifier,
    viewModel: MainScreenViewModel? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsStore = remember { SettingsStore(context) }

    val isRunning by ProxyService.isRunning.collectAsStateWithLifecycle()
    val hasReceivedData by ProxyService.hasReceivedData.collectAsStateWithLifecycle()
    val isVerifiedRunning by ProxyService.isVerifiedRunning.collectAsStateWithLifecycle()
    val cfEnabled by settingsStore.cfproxyEnabled.collectAsStateWithLifecycle(initialValue = true)
    val poolSize by settingsStore.poolSize.collectAsStateWithLifecycle(initialValue = 4)
    val port by settingsStore.port.collectAsStateWithLifecycle(initialValue = "1443")

    var isStarting by remember { mutableStateOf(false) }
    var applyMode by remember { mutableStateOf("packages") }

    LaunchedEffect(isRunning, isVerifiedRunning) {
        if (isVerifiedRunning || !isRunning) isStarting = false
    }

    val status = when {
        isVerifiedRunning -> ConnectionStatus.CONNECTED
        isStarting || isRunning -> ConnectionStatus.CONNECTING
        else -> ConnectionStatus.DISCONNECTED
    }
    val statusText = when {
        isVerifiedRunning && hasReceivedData -> Loc.get("tgws_status_connected", language)
        isVerifiedRunning -> Loc.get("tgws_status_listening", language)
        isStarting || isRunning -> Loc.get("tgws_status_connecting", language)
        else -> Loc.get("tgws_status_disconnected", language)
    }
    val isActiveVisual = isRunning || isStarting

    val connectAction = {
        if (!isRunning && !isStarting) {
            isStarting = true
            scope.launch {
                val started = withContext(Dispatchers.IO) {
                    ProxyController.startFromSavedSettings(context, showInvalidPortToast = true)
                }
                if (!started) isStarting = false
            }
        }
    }
    val disconnectAction = {
        if (isRunning || isStarting) ProxyController.stop(context)
    }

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
            onToggle = { if (isActiveVisual) disconnectAction() else connectAction() }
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

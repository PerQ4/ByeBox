package com.perqa.byebox.ui.main.dashboard

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.perqa.byebox.MainActivity
import com.perqa.byebox.data.ProxyConfig
import com.perqa.byebox.data.SettingsProfileData
import com.perqa.byebox.ui.main.ConnectionStatus
import com.perqa.byebox.ui.main.localizedName
import com.perqa.byebox.ui.main.Loc
import com.perqa.byebox.ui.main.MainScreenViewModel
import com.perqa.byebox.ui.main.MainUiState

@Composable
fun DashboardScreen(
    state: MainUiState,
    viewModel: MainScreenViewModel,
    activeConfig: ProxyConfig?,
    activity: MainActivity?,
    onNavigateToManager: () -> Unit,
    onNavigateToProxy: () -> Unit,
    onEditProfile: (SettingsProfileData) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    val scrollState = rememberScrollState()
    val appMode by viewModel.appMode.collectAsStateWithLifecycle()
    var tgwsExpanded by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (appMode == "tgws") {
            TgwsFullPage(language = state.language, cornerRoundness = state.cornerRoundness, viewModel = viewModel)
        } else {
            LiveTrafficStatus(state, viewModel) {
                val host = activity ?: return@LiveTrafficStatus
                val shouldConnect = state.connectionStatus == ConnectionStatus.DISCONNECTED
                if (shouldConnect && !viewModel.setConnectingState()) {
                    viewModel.showToast(Loc.get("no_active_config", state.language))
                    return@LiveTrafficStatus
                }
                host.handleVpnToggle(shouldConnect)
            }
            if (activeConfig != null) {
                CockpitServerCard(
                    activeConfig = activeConfig,
                    onPingRefresh = { viewModel.testActiveConfigPing() },
                    onNavigateToProxy = onNavigateToProxy,
                    language = state.language
                )
            } else {
                OutlinedButton(onClick = onNavigateToProxy, modifier = Modifier.fillMaxWidth()) {
                    Text(Loc.get(if (state.configs.isEmpty()) "import_config" else "select_server", state.language))
                }
            }
            if (appMode != "vpn") {
                TelegramProxyCard(
                    language = state.language,
                    cornerRoundness = state.cornerRoundness,
                    isExpanded = tgwsExpanded,
                    onToggle = { tgwsExpanded = !tgwsExpanded }
                )
            }
            ProfilePresetsCard(
                state = state,
                onSelectProfile = { viewModel.changeActiveProfileId(it) },
                onDeleteProfile = onDeleteProfile,
                onEditProfile = onEditProfile,
                onManageClick = onNavigateToManager
            )
        }
        Spacer(Modifier.height(100.dp).navigationBarsPadding())
    }
}

@Composable
private fun LiveTrafficStatus(state: MainUiState, viewModel: MainScreenViewModel, onToggle: () -> Unit) {
    val live by viewModel.liveTraffic.collectAsStateWithLifecycle()
    val key = when (state.connectionStatus) {
        ConnectionStatus.CONNECTED -> "status_connected"
        ConnectionStatus.CONNECTING -> "status_connecting"
        ConnectionStatus.RECONNECTING -> "status_reconnecting"
        ConnectionStatus.DISCONNECTED -> "status_disconnected"
    }
    val title = if (state.vpnModeEnabled) Loc.get(key, state.language)
        else Loc.get("local_proxy", state.language)
    val subtitle = if (state.vpnModeEnabled) state.dnsServer.localizedName(state.language)
        else when (state.connectionStatus) {
            ConnectionStatus.CONNECTED -> "127.0.0.1:${state.socksPort}"
            ConnectionStatus.DISCONNECTED -> Loc.get("tgws_status_disconnected", state.language)
            else -> Loc.get("tgws_status_connecting", state.language)
        }
    ConnectionPanel(title, subtitle, state.connectionStatus, state.language,
        state.cornerRoundness == "expressive", state.pulseEnabled, live, onToggle)
}

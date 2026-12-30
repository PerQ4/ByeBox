package com.perqa.byebox.ui.main

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.perqa.byebox.MainActivity
import com.perqa.byebox.findActivity
import com.perqa.byebox.theme.DarkThemeStyle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    onItemClick: (androidx.navigation3.runtime.NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MainScreenViewModel? = null
) {
    val context = LocalContext.current
    val viewModel: MainScreenViewModel = viewModel ?: viewModel { MainScreenViewModel(context.applicationContext) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, viewModel) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.runVisiblePingChecks() }
    }

    // Тост-сообщения приходят очередью: показываем их по одному, не теряя
    // серию быстрых сообщений (раньше следующее перетирало предыдущее).
    LaunchedEffect(Unit) {
        viewModel.toastMessages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            delay(1800L)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
            val tabOrder by viewModel.tabOrder.collectAsStateWithLifecycle()
            val appMode by viewModel.appMode.collectAsStateWithLifecycle()
            val onboardingDone by viewModel.onboardingDone.collectAsStateWithLifecycle()
            val visibleTabs = tabOrder.filter { isTabVisible(it, appMode) }
            var selectedTab by rememberSaveable { mutableStateOf(viewModel.defaultTabId.value ?: "main") }
            val currentTabId = if (selectedTab in visibleTabs) selectedTab else (visibleTabs.firstOrNull() ?: "settings")
            var showModeDialog by rememberSaveable { mutableStateOf(false) }
            var showBottomBar by remember { mutableStateOf(true) }
            var showImportDialog by remember { mutableStateOf(false) }
            var speedDialExpanded by remember { mutableStateOf(false) }

            // Онбординг — только для первой установки: без настроенных серверов,
            // без выбранного режима и без флага завершённой настройки.
            LaunchedEffect(state.configs.size) {
                if (!showModeDialog && appMode.isEmpty() && !onboardingDone && state.configs.isEmpty()) {
                    showModeDialog = true
                }
            }

            LaunchedEffect(selectedTab) {
                speedDialExpanded = false
                showBottomBar = true
            }

            val hazeState = remember { HazeState() }

            val qrLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val url = result.data?.getStringExtra("SCAN_RESULT")
                if (url != null) {
                    showImportDialog = false
                    viewModel.addConfigFromUrl(url)
                }
            }

            BackHandler(enabled = speedDialExpanded) {
                speedDialExpanded = false
            }

            LaunchedEffect(visibleTabs) {
                if (selectedTab !in visibleTabs) selectedTab = visibleTabs.firstOrNull() ?: "settings"
            }

            BackHandler(enabled = !speedDialExpanded && currentTabId != (visibleTabs.firstOrNull() ?: "settings")) {
                selectedTab = visibleTabs.firstOrNull() ?: "settings"
            }

            if (showImportDialog) {
                ImportConfigDialog(
                    onDismiss = { showImportDialog = false },
                    onImport = { url ->
                        viewModel.addConfigFromUrl(url)
                    },
                    language = state.language
                )
            }

            // Выезжающая шторка обновления — в духе меню настроек конфига.
            var updateSheetDismissed by rememberSaveable { mutableStateOf(false) }
            val updateInfo = state.updateInfo
            LaunchedEffect(updateInfo?.latestVersionCode) {
                if (updateInfo != null) updateSheetDismissed = false
            }
            if (updateInfo != null && !updateSheetDismissed && !showModeDialog) {
                UpdateAvailableSheet(
                    info = updateInfo,
                    downloadState = state.updateDownload,
                    language = state.language,
                    onInstall = { viewModel.downloadUpdate() },
                    onCancelDownload = { viewModel.cancelUpdateDownload() },
                    onSkip = {
                        updateSheetDismissed = true
                        viewModel.skipUpdateVersion()
                    },
                    onDontShowAgain = {
                        updateSheetDismissed = true
                        viewModel.setAutoCheckUpdates(false)
                        viewModel.skipUpdateVersion()
                    },
                    onDismiss = { updateSheetDismissed = true }
                )
            }

            if (showModeDialog) {
                OnboardingScreen(
                    language = state.language,
                    cornerRoundness = state.cornerRoundness,
                    configs = state.configs,
                    uiState = state,
                    initialMode = appMode,
                    onRequestApps = viewModel::ensureInstalledApps,
                    onImportSubscription = viewModel::importSubscriptionFromUrl,
                    onFinish = { result ->
                        if (result.language != state.language) viewModel.changeLanguage(result.language)
                        if (result.appMode != appMode) viewModel.setAppMode(result.appMode)
                        if (result.routingProfile != state.routingProfile.name)
                            viewModel.changeRoutingProfile(RoutingProfile.valueOf(result.routingProfile))
                        if (result.appRoutingMode != state.appRoutingMode.name)
                            viewModel.changeAppRoutingMode(AppRoutingMode.valueOf(result.appRoutingMode))
                        val packages = result.perAppPackages.sorted().joinToString("\n")
                        if (packages != state.appRoutingPackages) viewModel.changeAppRoutingPackages(packages)
                        if (result.customDnsServer != state.customDnsServer)
                            viewModel.changeCustomDnsServer(result.customDnsServer)
                        if (result.dnsServer != state.dnsServer.name)
                            viewModel.changeDnsServer(DnsServer.valueOf(result.dnsServer))
                        if (result.cornerRoundness != state.cornerRoundness)
                            viewModel.changeCornerRoundness(result.cornerRoundness)
                        if (result.darkThemeStyle != state.darkThemeStyle.name)
                            viewModel.changeDarkThemeStyle(DarkThemeStyle.valueOf(result.darkThemeStyle))
                        if (result.glassmorphicBar != state.glassmorphicBar)
                            viewModel.changeGlassmorphicBar(result.glassmorphicBar)
                        result.presets.forEach { viewModel.addProfile(it) }
                        viewModel.setOnboardingDone()
                        selectedTab = "main"
                        showModeDialog = false
                    },
                    onSkip = { chosenLanguage ->
                        viewModel.changeLanguage(chosenLanguage)
                        viewModel.setOnboardingDone()
                        showModeDialog = false
                    }
                )
            }

            Box(modifier = modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize().haze(hazeState)) {
                    // 1. Main Content Tab Container
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize()
                            .statusBarsPadding()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {


                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            // Живёт строго одна вкладка за раз: AnimatedContent держит
                            // только текущую и предыдущую во время кросс-фейда, а после
                            // его завершения предыдущая выходит из композиции. Поэтому
                            // две тяжёлые вкладки не компонуются одновременно надолго.
                            // SaveableStateProvider сохраняет saveable-состояние вкладки
                            // между выходами из композиции (поиск/фильтр/позиция списка
                            // в ProxyTab; в SettingsTab — если его состояние saveable).
                            val saveableStateHolder = rememberSaveableStateHolder()
                            AnimatedContent(
                                targetState = currentTabId,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(300)) togetherWith
                                        fadeOut(animationSpec = tween(300))
                                },
                                modifier = Modifier.fillMaxSize(),
                                label = "tabContent"
                            ) { tabId ->
                                saveableStateHolder.SaveableStateProvider(tabId) {
                                    when (tabId) {
                                        "main" -> DashboardTab(
                                            state = state,
                                            viewModel = viewModel,
                                            onTabSelected = { selectedTab = it },
                                            onShowBottomBar = { showBottomBar = it }
                                        )
                                        "proxies" -> ProxyTab(
                                            state = state,
                                            viewModel = viewModel
                                        )
                                        else -> SettingsTab(
                                            state = state,
                                            viewModel = viewModel,
                                            onSetup = { showModeDialog = true },
                                            onShowBottomBar = { showBottomBar = it }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Bottom Fade
                    BottomEdgeFade(
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )

                    // Import actions appear above the FAB.
                    AnimatedVisibility(
                        visible = speedDialExpanded && currentTabId == "proxies",
                        enter = androidx.compose.animation.fadeIn(animationSpec = tween(200)),
                        exit = androidx.compose.animation.fadeOut(animationSpec = tween(200)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    speedDialExpanded = false
                                }
                        ) {
                            val clipboardManager = LocalClipboardManager.current
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .navigationBarsPadding()
                                    .padding(bottom = 90.dp, end = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                ImportBubble(
                                    label = Loc.get("import_link", state.language),
                                    icon = Icons.Default.Link,
                                    index = 0,
                                    scaleFactor = state.tapImpactScale,
                                    glassmorphic = state.glassmorphicBar,
                                    maxBlurEnabled = state.maxBlurEnabled,
                                    onClick = {
                                        speedDialExpanded = false
                                        showImportDialog = true
                                    }
                                )
                                ImportBubble(
                                    label = Loc.get("import_qr", state.language),
                                    icon = Icons.Default.QrCodeScanner,
                                    index = 1,
                                    scaleFactor = state.tapImpactScale,
                                    glassmorphic = state.glassmorphicBar,
                                    maxBlurEnabled = state.maxBlurEnabled,
                                    onClick = {
                                        speedDialExpanded = false
                                        qrLauncher.launch(
                                            Intent(context, QrScanActivity::class.java)
                                        )
                                    }
                                )
                                ImportBubble(
                                    label = Loc.get("import_clipboard", state.language),
                                    icon = Icons.Default.ContentPaste,
                                    index = 2,
                                    scaleFactor = state.tapImpactScale,
                                    glassmorphic = state.glassmorphicBar,
                                    maxBlurEnabled = state.maxBlurEnabled,
                                    onClick = {
                                        speedDialExpanded = false
                                        val clip = clipboardManager.getText()?.toString()?.trim()
                                        if (!clip.isNullOrBlank()) {
                                            viewModel.addConfigFromUrl(clip)
                                        } else {
                                            Toast.makeText(context, Loc.get("clipboard_empty", state.language), Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                if (showBottomBar) {
                    val scope = rememberCoroutineScope()
                    MainTabBar(
                        selectedTab = currentTabId,
                        onTabSelected = { selectedTab = it },
                        scaleFactor = state.tapImpactScale,
                        glassmorphic = state.glassmorphicBar,
                        maxBlurEnabled = state.maxBlurEnabled,
                        hazeState = hazeState,
                        language = state.language,
                        order = visibleTabs,
                        expanded = speedDialExpanded,
                        pinging = state.isPinging,
                        onAction = {
                            if (currentTabId == "proxies") {
                                speedDialExpanded = !speedDialExpanded
                            } else {
                                val connect = state.connectionStatus == ConnectionStatus.DISCONNECTED
                                scope.launch {
                                    val id = viewModel.selectBestConfig() ?: return@launch
                                    val host = context.findActivity() as? MainActivity ?: return@launch
                                    if (connect && host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                                        state.connectionStatus == ConnectionStatus.DISCONNECTED &&
                                        viewModel.uiState.value.activeConfigId == id && viewModel.setConnectingState()
                                    ) host.handleVpnToggle(true)
                                }
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                    )
                }
            }
    }
}

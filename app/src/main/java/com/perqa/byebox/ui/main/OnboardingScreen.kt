package com.perqa.byebox.ui.main

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.perqa.byebox.data.ProxyConfig
import com.perqa.byebox.data.SettingsProfileData
import com.perqa.byebox.theme.DarkThemeStyle
import com.perqa.byebox.ui.main.dashboard.QuickSwitchEditScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class OnboardingResult(
    val appMode: String,
    val language: String,
    val routingProfile: String,
    val appRoutingMode: String,
    val perAppPackages: Set<String>,
    val customDnsServer: String,
    val dnsServer: String,
    val cornerRoundness: String,
    val darkThemeStyle: String,
    val glassmorphicBar: Boolean,
    val presets: List<SettingsProfileData>
)

private val presetSaver = Saver<List<SettingsProfileData>, String>(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString<List<SettingsProfileData>>(it) }
)

@Composable
fun OnboardingScreen(
    language: String,
    cornerRoundness: String,
    configs: List<ProxyConfig>,
    uiState: MainUiState,
    onImportSubscription: suspend (String) -> ImportOutcome,
    onFinish: (OnboardingResult) -> Unit,
    initialMode: String,
    onRequestApps: () -> Unit,
    onSkip: (String) -> Unit
) {
    var page by rememberSaveable { mutableStateOf(SetupPage.Welcome) }
    var mode by rememberSaveable { mutableStateOf(SetupMode.entries.firstOrNull { it.id == initialMode } ?: SetupMode.Both) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var lang by rememberSaveable { mutableStateOf(language) }
    val pages = rememberSaveableStateHolder()
    var routingProfile by rememberSaveable { mutableStateOf(uiState.routingProfile.name) }
    var appRoutingMode by rememberSaveable { mutableStateOf(uiState.appRoutingMode.name) }
    var packageText by rememberSaveable { mutableStateOf(uiState.appRoutingPackages) }
    val perAppPackages = remember(packageText) { packageText.lines().filter { it.isNotBlank() }.toSet() }
    var customDns by rememberSaveable { mutableStateOf(uiState.customDnsServer) }
    var dnsServer by rememberSaveable { mutableStateOf(uiState.dnsServer.name) }
    var roundness by rememberSaveable { mutableStateOf(cornerRoundness) }
    var darkStyle by rememberSaveable { mutableStateOf(uiState.darkThemeStyle.name) }
    var glassBar by rememberSaveable { mutableStateOf(uiState.glassmorphicBar) }
    var subscriptionUrl by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    var imported by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var presetDrafts by rememberSaveable(stateSaver = presetSaver) { mutableStateOf(listOf<SettingsProfileData>()) }
    var editingPreset by remember { mutableStateOf<SettingsProfileData?>(null) }
    var showAppPicker by remember { mutableStateOf(false) }

    val qrLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val url = result.data?.getStringExtra("SCAN_RESULT")
        if (!url.isNullOrBlank()) {
            subscriptionUrl = url
            failed = null
        }
    }

    val isExpressive = roundness == "expressive"

    fun finish() {
        onFinish(OnboardingResult(
            appMode = mode.id,
            language = lang,
            routingProfile = if (mode.vpn) routingProfile else uiState.routingProfile.name,
            appRoutingMode = if (mode.vpn) appRoutingMode else uiState.appRoutingMode.name,
            perAppPackages = if (mode.vpn) perAppPackages else uiState.appRoutingPackages.lines().filter { it.isNotBlank() }.toSet(),
            customDnsServer = if (mode.vpn) customDns.trim() else uiState.customDnsServer,
            dnsServer = if (mode.vpn) dnsServer else uiState.dnsServer.name,
            cornerRoundness = roundness,
            darkThemeStyle = darkStyle,
            glassmorphicBar = glassBar,
            presets = if (mode.vpn) presetDrafts else emptyList()
        ))
    }

    val ctx = LocalContext.current
    val busy = importing
    val invalidDns = page == SetupPage.Dns && dnsServer == DnsServer.CUSTOM.name &&
        !com.v2ray.ang.util.Utils.isPureIpAddress(customDns.trim())
    val invalidApps = page == SetupPage.PerApp &&
        appRoutingMode == AppRoutingMode.ONLY_SELECTED.name && perAppPackages.isEmpty()
    fun back() {
        if (busy) return
        if (invalidApps) appRoutingMode = AppRoutingMode.OFF.name
        if (invalidDns) {
            dnsServer = uiState.dnsServer.name
            customDns = uiState.customDnsServer
        }
        when (page) {
            SetupPage.Welcome -> onSkip(lang)
            SetupPage.Guide -> page = SetupPage.Welcome
            else -> page = SetupPage.Guide
        }
    }

    Dialog(
        onDismissRequest = { if (editingPreset != null) editingPreset = null else back() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val editing = editingPreset
        if (editing != null) {
            QuickSwitchEditScreen(
                profile = editing,
                configs = configs,
                apps = uiState.installedApps,
                onRequestApps = onRequestApps,
                state = uiState.copy(language = lang),
                onBack = { editingPreset = null },
                onSave = { saved ->
                    if (saved.name.isNotBlank()) {
                        val idx = presetDrafts.indexOfFirst { it.id == saved.id }
                        presetDrafts = if (idx >= 0) {
                            presetDrafts.mapIndexed { i, p -> if (i == idx) saved else p }
                        } else {
                            presetDrafts + saved
                        }
                        editingPreset = null
                    }
                }
            )
            return@Dialog
        }
        BackHandler { back() }
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
                contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 600.dp).fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    pages.SaveableStateProvider(page.name) {
                        when (page) {
                            SetupPage.Welcome -> WelcomeStep(lang, mode, { mode = it }, { lang = it },
                                { page = SetupPage.Guide }, { onSkip(lang) })
                            SetupPage.Guide -> SetupGuide(lang, mode, maxOf(imported, configs.size), expanded, { expanded = !expanded },
                                { page = it }, ::back, ::finish)
                            else -> {
                                val error = when {
                                    invalidApps -> "setup_empty_apps"
                                    invalidDns -> if (customDns.isBlank()) "setup_empty_dns" else "toast_invalid_dns_ip"
                                    else -> null
                                }
                                SectionHeader(Loc.get(if (page == SetupPage.Import) "setup_import" else "setup_extra", lang),
                                    lang, ::back)
                                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                                    when (page) {
                                        SetupPage.Import -> ImportStep(lang, subscriptionUrl, importing, failed,
                                            { subscriptionUrl = it; failed = null },
                                            { qrLauncher.launch(Intent(ctx, QrScanActivity::class.java)) })
                                        SetupPage.Routing -> RoutingProfileStep(lang, isExpressive, routingProfile) { routingProfile = it }
                                        SetupPage.PerApp -> AppRoutingStep(
                                            language = lang,
                                            isExpressive = isExpressive,
                                            mode = appRoutingMode,
                                            packages = perAppPackages,
                                            onModeSelect = { appRoutingMode = it },
                                            onOpenPicker = { onRequestApps(); showAppPicker = true }
                                        )
                                        SetupPage.Dns -> DnsStep(
                                            language = lang,
                                            isExpressive = isExpressive,
                                            selected = dnsServer,
                                            customDns = customDns,
                                            onSelect = { dnsServer = it },
                                            onCustomDnsChange = { customDns = it }
                                        )
                                        SetupPage.Appearance -> AppearanceStep(
                                            language = lang,
                                            isExpressive = isExpressive,
                                            roundness = roundness,
                                            darkStyle = darkStyle,
                                            glassBar = glassBar,
                                            onRoundnessChange = { roundness = it },
                                            onDarkStyleChange = { darkStyle = it.name },
                                            onGlassChange = { glassBar = it }
                                        )
                                        SetupPage.Preset -> PresetStep(
                                            language = lang,
                                            isExpressive = isExpressive,
                                            drafts = presetDrafts,
                                            configs = configs,
                                            onCreate = {
                                                editingPreset = SettingsProfileData(
                                                    name = "",
                                                    assignedConfigId = "LAST_ACTIVE"
                                                )
                                            },
                                            onEdit = { preset -> editingPreset = preset },
                                            onDelete = { id ->
                                                presetDrafts = presetDrafts.filter { it.id != id }
                                            }
                                        )
                                        SetupPage.Tiles -> QuickSettingsTilesPage(
                                            scaleFactor = 1f,
                                            cornerRoundness = if (isExpressive) "expressive" else "18dp",
                                            language = lang,
                                            showVpn = mode.vpn,
                                            showTgws = mode.telegram
                                        )
                                        else -> Unit
                                    }
                                }
                                if (error != null) Text(Loc.get(error, lang), color = MaterialTheme.colorScheme.error)
                                Button(
                                    enabled = !busy && error == null && (page != SetupPage.Import || subscriptionUrl.isNotBlank()),
                                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 52.dp),
                                    onClick = {
                                        if (page != SetupPage.Import) {
                                            back()
                                        } else {
                                            importing = true
                                            failed = null
                                            scope.launch {
                                                try {
                                                    val result = onImportSubscription(subscriptionUrl.trim())
                                                    if (result.count > 0) {
                                                        imported += result.count
                                                        subscriptionUrl = ""
                                                        page = SetupPage.Guide
                                                    } else failed = result.errorKey ?: "onboarding_sub_fail"
                                                } catch (e: kotlinx.coroutines.CancellationException) {
                                                    throw e
                                                } catch (_: Exception) {
                                                    failed = "onboarding_sub_fail"
                                                } finally {
                                                    importing = false
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    else Text(Loc.get(if (page == SetupPage.Import) "setup_import" else "onboarding_finish", lang))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showAppPicker) {
            AppPickerSheet(
                apps = uiState.installedApps,
                selectedPackages = perAppPackages,
                onSave = { packageText = it.joinToString("\n"); showAppPicker = false },
                onDismiss = { showAppPicker = false },
                language = lang
            )
        }
    }
}

@Composable
internal fun ImportStep(
    language: String, url: String, busy: Boolean, failed: String?,
    onUrlChange: (String) -> Unit, onScanQr: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(Loc.get("setup_link", language), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = url, onValueChange = onUrlChange, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp), singleLine = true, enabled = !busy, isError = failed != null,
            placeholder = { Text(Loc.get("onboarding_sub_placeholder", language)) }
        )
        if (failed != null) Text(Loc.get(failed, language), color = MaterialTheme.colorScheme.error)
        androidx.compose.material3.FilledTonalButton(onClick = onScanQr, enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Default.QrCode2, null)
            Spacer(Modifier.width(8.dp))
            Text(Loc.get("import_qr", language))
        }
    }
}

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
        )
    }
}

@Composable
private fun ChoiceTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    isExpressive: Boolean,
    onClick: () -> Unit
) {
    SettingsChoiceRow(title, subtitle, selected, icon, top = true, bottom = true,
        cornerRoundness = if (isExpressive) "expressive" else "standard", onClick = onClick)
}

@Composable
private fun RoutingProfileStep(language: String, isExpressive: Boolean, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StepHeader(
            Loc.get("onboarding_routing_title", language),
            Loc.get("onboarding_routing_q", language)
        )
        Spacer(modifier = Modifier.height(2.dp))
        RoutingProfile.entries.forEach { profile ->
            val icon = when (profile) {
                RoutingProfile.BYPASS_LAN_CN_RU -> Icons.Default.AltRoute
                RoutingProfile.PROXY_ALL -> Icons.Default.Language
                RoutingProfile.DIRECT -> Icons.Default.Navigation
            }
            val subtitle = when (profile) {
                RoutingProfile.BYPASS_LAN_CN_RU -> Loc.get("routing_bypass_desc", language)
                RoutingProfile.PROXY_ALL -> Loc.get("routing_proxy_all_desc", language)
                RoutingProfile.DIRECT -> Loc.get("routing_direct_desc", language)
            }
            ChoiceTile(
                profile.localizedName(language),
                subtitle,
                icon,
                selected == profile.name,
                isExpressive
            ) { onSelect(profile.name) }
        }
    }
}

@Composable
private fun AppRoutingStep(
    language: String,
    isExpressive: Boolean,
    mode: String,
    packages: Set<String>,
    onModeSelect: (String) -> Unit,
    onOpenPicker: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StepHeader(
            Loc.get("onboarding_perapp_title", language),
            Loc.get("onboarding_perapp_q", language)
        )
        Spacer(modifier = Modifier.height(2.dp))
        AppRoutingMode.entries.forEach { m ->
            val icon = when (m) {
                AppRoutingMode.OFF -> Icons.Default.Language
                AppRoutingMode.ONLY_SELECTED -> Icons.Default.List
                AppRoutingMode.BYPASS_SELECTED -> Icons.Default.AltRoute
            }
            val subKey = when (m) {
                AppRoutingMode.OFF -> "app_routing_all_sub"
                AppRoutingMode.ONLY_SELECTED -> "app_routing_selected_sub"
                AppRoutingMode.BYPASS_SELECTED -> "app_routing_bypass_sub"
            }
            ChoiceTile(
                m.localizedName(language),
                Loc.get(subKey, language),
                icon,
                mode == m.name,
                isExpressive
            ) { onModeSelect(m.name) }
        }
        if (mode != AppRoutingMode.OFF.name) {
            Spacer(modifier = Modifier.height(2.dp))
            SettingsActionRow(
                title = Loc.get("app_routing_select_title", language),
                subtitle = String.format(Loc.get("app_routing_select_sub", language), packages.size),
                button = Loc.get("app_routing_select_btn", language),
                enabled = true,
                cornerRoundness = if (isExpressive) "expressive" else "18dp",
                onClick = onOpenPicker
            )
        }
    }
}

@Composable
private fun DnsStep(
    language: String,
    isExpressive: Boolean,
    selected: String,
    customDns: String,
    onSelect: (String) -> Unit,
    onCustomDnsChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StepHeader(
            Loc.get("onboarding_dns_title", language),
            Loc.get("onboarding_dns_q", language)
        )
        Spacer(modifier = Modifier.height(2.dp))
        DnsServer.entries.forEach { dns ->
            val icon = when (dns) {
                DnsServer.SYSTEM -> Icons.Default.Dns
                DnsServer.CLOUDFLARE -> Icons.Default.Cloud
                DnsServer.GOOGLE -> Icons.Default.Language
                DnsServer.ADGUARD -> Icons.Default.Shield
                DnsServer.CUSTOM -> Icons.Default.Settings
            }
            val subtitle = if (dns == DnsServer.CUSTOM) {
                customDns.ifBlank { Loc.get("press_to_enter_ip", language) }
            } else {
                dns.localizedAddress(language)
            }
            ChoiceTile(
                dns.localizedName(language),
                subtitle,
                icon,
                selected == dns.name,
                isExpressive
            ) { onSelect(dns.name) }
        }
        if (selected == DnsServer.CUSTOM.name) {
            OutlinedTextField(
                value = customDns,
                onValueChange = onCustomDnsChange,
                placeholder = { Text(Loc.get("example_dns", language)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(if (isExpressive) 24.dp else 14.dp)
            )
        }
    }
}

@Composable
private fun AppearanceStep(
    language: String,
    isExpressive: Boolean,
    roundness: String,
    darkStyle: String,
    glassBar: Boolean,
    onRoundnessChange: (String) -> Unit,
    onDarkStyleChange: (DarkThemeStyle) -> Unit,
    onGlassChange: (Boolean) -> Unit
) {
    val rowRoundness = if (isExpressive) "expressive" else "18dp"
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StepHeader(
            Loc.get("onboarding_appearance_title", language),
            Loc.get("onboarding_appearance_q", language)
        )
        Text(
            Loc.get("roundness_title", language),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurfaceVariant)
        )
        ChoiceTile(
            Loc.get("corner_std", language),
            Loc.get("corner_std_sub", language),
            Icons.Default.CropSquare,
            roundness == "standard",
            isExpressive
        ) { onRoundnessChange("standard") }
        ChoiceTile(
            Loc.get("corner_expr", language),
            Loc.get("corner_expr_sub", language),
            Icons.Default.Category,
            roundness == "expressive",
            isExpressive
        ) { onRoundnessChange("expressive") }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            Loc.get("dark_theme_style_title", language),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurfaceVariant)
        )
        val darkLabel = remember(darkStyle) { DarkThemeStyle.entries.firstOrNull { it.name == darkStyle } ?: DarkThemeStyle.STANDARD }
        DarkThemeStyle.entries.forEach { style ->
            ChoiceTile(
                when (style) {
                    DarkThemeStyle.STANDARD -> Loc.get("dark_standard", language)
                    DarkThemeStyle.DEEP_SLATE -> Loc.get("dark_deep_slate", language)
                    DarkThemeStyle.MIDNIGHT_NAVY -> Loc.get("dark_midnight_navy", language)
                    DarkThemeStyle.PURE_BLACK -> Loc.get("dark_pure_black", language)
                },
                when (style) {
                    DarkThemeStyle.STANDARD -> Loc.get("dark_standard_sub", language)
                    DarkThemeStyle.DEEP_SLATE -> Loc.get("dark_deep_slate_sub", language)
                    DarkThemeStyle.MIDNIGHT_NAVY -> Loc.get("dark_midnight_navy_sub", language)
                    DarkThemeStyle.PURE_BLACK -> Loc.get("dark_pure_black_sub", language)
                },
                Icons.Default.CheckCircle,
                darkLabel == style,
                isExpressive
            ) { onDarkStyleChange(style) }
        }

        Spacer(modifier = Modifier.height(6.dp))

        SettingsSwitchRow(
            title = Loc.get("glass_bar", language),
            subtitle = Loc.get("glass_bar_sub", language),
            checked = glassBar,
            icon = Icons.Default.Share,
            top = true,
            bottom = true,
            cornerRoundness = rowRoundness,
            onCheckedChange = onGlassChange
        )
    }
}

@Composable
private fun PresetStep(
    language: String,
    isExpressive: Boolean,
    drafts: List<SettingsProfileData>,
    configs: List<ProxyConfig>,
    onCreate: () -> Unit,
    onEdit: (SettingsProfileData) -> Unit,
    onDelete: (String) -> Unit
) {
    val rowRoundness = if (isExpressive) "expressive" else "18dp"
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StepHeader(
            Loc.get("onboarding_preset_title", language),
            Loc.get("setup_preset", language)
        )
        Spacer(modifier = Modifier.height(2.dp))

        if (drafts.isEmpty()) {
            Text(
                Loc.get("onboarding_preset_empty", language),
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        } else {
            drafts.forEach { draft ->
                val serverText = when (draft.assignedConfigId) {
                    "FASTEST" -> "\u26A1 ${Loc.get("fastest_server", language)}"
                    "LAST_ACTIVE" -> "\uD83D\uDD04 ${Loc.get("last_active_server", language)}"
                    null -> Loc.get("dont_change_server", language)
                    else -> configs.find { it.id == draft.assignedConfigId }?.name
                        ?: Loc.get("no_assigned_server", language)
                }
                SettingsRowSurface(cornerRoundness = rowRoundness) {
                    SettingsRowText(
                        title = draft.name,
                        subtitle = serverText,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onEdit(draft) }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = Loc.get("edit_cd", language),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { onDelete(draft.id) }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = Loc.get("delete_cd", language),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        Button(
            onClick = onCreate,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(if (isExpressive) 26.dp else 14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Text(Loc.get("onboarding_preset_add", language), fontWeight = FontWeight.Bold)
        }
    }
}

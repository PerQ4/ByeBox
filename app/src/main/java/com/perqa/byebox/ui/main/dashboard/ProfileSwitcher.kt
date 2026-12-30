package com.perqa.byebox.ui.main.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.perqa.byebox.data.ProxyConfig
import com.perqa.byebox.data.SettingsProfileData
import com.perqa.byebox.ui.main.AppPickerSheet
import com.perqa.byebox.ui.main.DnsServer
import com.perqa.byebox.ui.main.InstalledAppInfo
import com.perqa.byebox.ui.main.Loc
import com.perqa.byebox.ui.main.MainUiState
import com.perqa.byebox.ui.main.PlainDragHandle
import com.perqa.byebox.ui.main.ReorderableList
import com.perqa.byebox.ui.main.SearchInput
import com.perqa.byebox.ui.main.SectionHeader
import com.perqa.byebox.ui.main.SegmentedSelector
import com.perqa.byebox.ui.main.settingsControlRadius
import com.perqa.byebox.ui.main.settingsCardRadius
import com.perqa.byebox.ui.main.SettingsActionRow
import com.perqa.byebox.ui.main.SettingsChoiceRow
import com.perqa.byebox.ui.main.SettingsGroup
import com.perqa.byebox.ui.main.SettingsRowSurface
import com.perqa.byebox.ui.main.SettingsRowText
import com.perqa.byebox.ui.main.localizedName
import com.perqa.byebox.ui.main.rememberTactileFeedback

@Composable
fun QuickSwitchManagerScreen(
    profiles: List<SettingsProfileData>,
    activeProfileId: String,
    configs: List<ProxyConfig>,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onAdd: (SettingsProfileData) -> Unit,
    onDelete: (String) -> Unit,
    onEditTriggered: (SettingsProfileData) -> Unit,
    onReorder: (List<SettingsProfileData>) -> Unit,
    state: MainUiState
) {
    val tactileFeedback = rememberTactileFeedback()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 8.dp)
    ) {
        SectionHeader(Loc.get("quick_switch_profiles", state.language), state.language, onBack) {
            FilledTonalIconButton(
                onClick = {
                    tactileFeedback()
                    val newProfile = SettingsProfileData(name = Loc.get("new_profile", state.language))
                    onAdd(newProfile)
                    onEditTriggered(newProfile)
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = Loc.get("add_cd", state.language)
                )
            }
        }

        Text(
            text = Loc.get("profile_sort_hint", state.language),
            style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        ReorderableList(
            items = profiles,
            key = { it.id },
            onReorder = onReorder,
            modifier = Modifier.fillMaxWidth().weight(1f),
            language = state.language,
            cornerRoundness = state.cornerRoundness,
            cardColor = { profile, dragged ->
                when {
                    dragged -> MaterialTheme.colorScheme.surfaceContainerHighest
                    profile.id == activeProfileId -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainer
                }
            }
        ) { profile, _ ->
            val assigned = configs.find { it.id == profile.assignedConfigId }
            val subtitle = when (profile.assignedConfigId) {
                "FASTEST" -> Loc.get("fastest_server", state.language)
                "LAST_ACTIVE" -> Loc.get("last_active_server", state.language)
                null -> Loc.get("dont_change_server", state.language)
                else -> assigned?.let { "${it.countryFlag} ${it.name}" } ?: Loc.get("no_assigned_server", state.language)
            }
            val active = profile.id == activeProfileId
            Column(Modifier.weight(1f)) {
                Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = active) {
                    tactileFeedback()
                    onSelect(profile.id)
                }) {
                    if (active) Text(Loc.get("active_label", state.language),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    SettingsRowText(profile.localizedProfileName(state.language), subtitle)
                }
                Row(Modifier.align(Alignment.End)) {
                    IconButton(onClick = { tactileFeedback(); onEditTriggered(profile) }) {
                        Icon(Icons.Default.Edit, Loc.get("edit_cd", state.language))
                    }
                    if (profile.id != "base" && profiles.size > 1) {
                        IconButton(onClick = { tactileFeedback(); onDelete(profile.id) }) {
                            Icon(Icons.Default.Delete, Loc.get("delete_cd", state.language), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(30.dp).navigationBarsPadding())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSwitchEditScreen(
    profile: SettingsProfileData,
    configs: List<ProxyConfig>,
    apps: List<InstalledAppInfo>,
    onRequestApps: () -> Unit,
    state: MainUiState,
    onBack: () -> Unit,
    onSave: (SettingsProfileData) -> Unit
) {
    var name by remember(profile) { mutableStateOf(profile.name) }
    var assignedConfigId by remember(profile) { mutableStateOf(profile.assignedConfigId) }
    var routingProfile by remember(profile) { mutableStateOf(profile.routingProfile) }
    var dnsServer by remember(profile) { mutableStateOf(profile.dnsServer) }
    var customDnsServer by remember(profile) { mutableStateOf(profile.customDnsServer) }
    var appRoutingMode by remember(profile) { mutableStateOf(profile.appRoutingMode) }
    var fakeDnsEnabled by remember(profile) { mutableStateOf(profile.fakeDnsEnabled) }
    var fragmentEnabled by remember(profile) { mutableStateOf(profile.fragmentEnabled) }
    var muxEnabled by remember(profile) { mutableStateOf(profile.muxEnabled) }
    var sniffingEnabled by remember(profile) { mutableStateOf(profile.sniffingEnabled) }
    var customDirectRules by remember(profile) { mutableStateOf(profile.customDirectRules) }
    var customProxyRules by remember(profile) { mutableStateOf(profile.customProxyRules) }
    var appRoutingPackages by remember(profile) { mutableStateOf(profile.appRoutingPackages ?: emptySet()) }

    var showServerPicker by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val assignedServer = configs.find { it.id == assignedConfigId }
    val scrollState = rememberScrollState()
    val tactileFeedback = rememberTactileFeedback()

    val hasChanges by remember(profile) {
        derivedStateOf<Boolean> {
            name != profile.name ||
            assignedConfigId != profile.assignedConfigId ||
            routingProfile != profile.routingProfile ||
            dnsServer != profile.dnsServer ||
            customDnsServer != profile.customDnsServer ||
            appRoutingMode != profile.appRoutingMode ||
            fakeDnsEnabled != profile.fakeDnsEnabled ||
            fragmentEnabled != profile.fragmentEnabled ||
            muxEnabled != profile.muxEnabled ||
            sniffingEnabled != profile.sniffingEnabled ||
            customDirectRules != profile.customDirectRules ||
            customProxyRules != profile.customProxyRules ||
            appRoutingPackages != (profile.appRoutingPackages ?: emptySet<String>())
        }
    }

    BackHandler(enabled = showAppPicker || showServerPicker || showDiscardConfirm || hasChanges) {
        if (showAppPicker) {
            showAppPicker = false
        } else if (showServerPicker) {
            showServerPicker = false
        } else if (showDiscardConfirm) {
            showDiscardConfirm = false
        } else if (hasChanges) {
            showDiscardConfirm = true
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(text = Loc.get("unsaved_changes_title", state.language)) },
            text = { Text(text = Loc.get("unsaved_changes_msg", state.language)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onBack()
                    }
                ) {
                    Text(Loc.get("discard_btn", state.language))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text(Loc.get("cancel_btn", state.language))
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 8.dp)
    ) {
        SectionHeader(
            title = Loc.get("profile_settings", state.language),
            language = state.language,
            onBack = { if (hasChanges) showDiscardConfirm = true else onBack() }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsGroup(title = Loc.get("basic_settings", state.language)) {
                SettingsRowSurface(
                    top = true,
                    bottom = false,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(Loc.get("profile_name_label", state.language)) },
                            singleLine = true,
                            shape = RoundedCornerShape(settingsControlRadius(state.cornerRoundness)),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = Loc.get("profile_name_hint", state.language),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }

                val selectedServerName = when (assignedConfigId) {
                    "LAST_ACTIVE" -> Loc.get("last_active_server", state.language)
                    "FASTEST" -> Loc.get("fastest_server", state.language)
                    null -> Loc.get("dont_change_server", state.language)
                    else -> assignedServer?.let { "${it.countryFlag} ${it.name} (${it.protocol})" } ?: Loc.get("use_current_server", state.language)
                }
                SettingsRowSurface(
                    top = false,
                    bottom = true,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = { showServerPicker = true }
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SettingsRowText(
                            title = Loc.get("assigned_server", state.language),
                            subtitle = selectedServerName
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = Loc.get("assigned_server_hint", state.language),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = null,
                        modifier = Modifier
                            .size(24.dp)
                            .rotate(180f)
                    )
                }
            }

            SettingsGroup(title = Loc.get("dns_servers_title", state.language)) {
                SettingsChoiceRow(
                    title = Loc.get("inherit_dns", state.language),
                    subtitle = Loc.get("inherit_dns_sub", state.language),
                    selected = dnsServer == "INHERIT",
                    top = true,
                    bottom = false,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = {
                        tactileFeedback()
                        dnsServer = "INHERIT"
                    }
                )
                DnsServer.values().forEachIndexed { index, dns ->
                    val isLast = index == DnsServer.values().lastIndex
                    val dnsSub = when (dns.name) {
                        "SYSTEM" -> Loc.get("dns_system_desc", state.language)
                        "GOOGLE" -> Loc.get("dns_google_desc", state.language)
                        "CLOUDFLARE" -> Loc.get("dns_cloudflare_desc", state.language)
                        "ADGUARD" -> Loc.get("dns_adguard_desc", state.language)
                        "CUSTOM" -> customDnsServer.orEmpty().ifBlank { Loc.get("press_to_enter_ip", state.language) }
                        else -> dns.address
                    }
                    SettingsChoiceRow(
                        title = dns.localizedName(state.language),
                        subtitle = dnsSub,
                        selected = dnsServer == dns.name,
                        top = false,
                        bottom = isLast && dnsServer != "CUSTOM",
                        scaleFactor = state.tapImpactScale,
                        cornerRoundness = state.cornerRoundness,
                        onClick = {
                            tactileFeedback()
                            dnsServer = dns.name
                        }
                    )
                }
                if (dnsServer == "CUSTOM") {
                    SettingsRowSurface(
                        bottom = true,
                        scaleFactor = state.tapImpactScale,
                        cornerRoundness = state.cornerRoundness
                    ) {
                        OutlinedTextField(
                            value = customDnsServer ?: "",
                            onValueChange = { customDnsServer = it },
                            placeholder = { Text(Loc.get("example_dns", state.language)) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            shape = RoundedCornerShape(settingsControlRadius(state.cornerRoundness))
                        )
                    }
                }
            }

            SettingsGroup(title = Loc.get("xray_core_features", state.language)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(settingsCardRadius(state.cornerRoundness)))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val binaryOptions = listOf(
                        null to Loc.get("option_inherit", state.language),
                        true to Loc.get("option_enabled", state.language),
                        false to Loc.get("option_disabled", state.language)
                    )

                    @Composable
                    fun XrayOption(
                        label: String,
                        description: String,
                        selected: Boolean?,
                        onSelected: (Boolean?) -> Unit
                    ) {
                        Column {
                            SegmentedSelector(
                                label = label,
                                options = binaryOptions,
                                selected = selected,
                                onSelected = onSelected
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    XrayOption(
                        label = Loc.get("xray_sniffing", state.language),
                        description = Loc.get("xray_sniffing_desc", state.language),
                        selected = sniffingEnabled,
                        onSelected = { sniffingEnabled = it }
                    )

                    XrayOption(
                        label = "Fragment",
                        description = Loc.get("xray_fragment_desc", state.language),
                        selected = fragmentEnabled,
                        onSelected = { fragmentEnabled = it }
                    )

                    XrayOption(
                        label = "Mux",
                        description = Loc.get("xray_mux_desc", state.language),
                        selected = muxEnabled,
                        onSelected = { muxEnabled = it }
                    )

                    XrayOption(
                        label = "Fake DNS",
                        description = Loc.get("xray_fake_dns_desc", state.language),
                        selected = fakeDnsEnabled,
                        onSelected = { fakeDnsEnabled = it }
                    )
                }
            }

            SettingsGroup(title = Loc.get("routing_title", state.language)) {
                SettingsChoiceRow(
                    title = Loc.get("routing_inherit", state.language),
                    subtitle = Loc.get("routing_inherit_sub", state.language),
                    selected = routingProfile == "INHERIT",
                    top = true,
                    bottom = false,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = {
                        tactileFeedback()
                        routingProfile = "INHERIT"
                    }
                )
                SettingsChoiceRow(
                    title = Loc.get("routing_bypass", state.language),
                    subtitle = Loc.get("routing_bypass_sub", state.language),
                    selected = routingProfile == "BYPASS_LAN_CN_RU",
                    top = false,
                    bottom = false,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = { routingProfile = "BYPASS_LAN_CN_RU" }
                )
                SettingsChoiceRow(
                    title = Loc.get("routing_proxy_all", state.language),
                    subtitle = Loc.get("routing_proxy_all_sub", state.language),
                    selected = routingProfile == "PROXY_ALL",
                    top = false,
                    bottom = false,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = { routingProfile = "PROXY_ALL" }
                )
                SettingsChoiceRow(
                    title = Loc.get("routing_direct", state.language),
                    subtitle = Loc.get("routing_direct_sub", state.language),
                    selected = routingProfile == "DIRECT",
                    top = false,
                    bottom = true,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = { routingProfile = "DIRECT" }
                )
            }

            SettingsGroup(title = Loc.get("app_routing_title", state.language)) {
                SettingsChoiceRow(
                    title = Loc.get("app_routing_inherit", state.language),
                    subtitle = Loc.get("app_routing_inherit_sub", state.language),
                    selected = appRoutingMode == "INHERIT",
                    top = true,
                    bottom = false,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = {
                        tactileFeedback()
                        appRoutingMode = "INHERIT"
                    }
                )
                SettingsChoiceRow(
                    title = Loc.get("app_routing_all", state.language),
                    subtitle = Loc.get("app_routing_all_sub", state.language),
                    selected = appRoutingMode == "OFF",
                    top = false,
                    bottom = false,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = { appRoutingMode = "OFF" }
                )
                SettingsChoiceRow(
                    title = Loc.get("app_routing_selected", state.language),
                    subtitle = Loc.get("app_routing_selected_sub", state.language),
                    selected = appRoutingMode == "ONLY_SELECTED",
                    top = false,
                    bottom = false,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = { appRoutingMode = "ONLY_SELECTED" }
                )
                SettingsChoiceRow(
                    title = Loc.get("app_routing_bypass", state.language),
                    subtitle = Loc.get("app_routing_bypass_sub", state.language),
                    selected = appRoutingMode == "BYPASS_SELECTED",
                    top = false,
                    bottom = appRoutingMode == "OFF" || appRoutingMode == "INHERIT",
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = { appRoutingMode = "BYPASS_SELECTED" }
                )
                if (appRoutingMode != "OFF" && appRoutingMode != "INHERIT") {
                    SettingsActionRow(
                        title = Loc.get("app_routing_select_title", state.language),
                        subtitle = String.format(Loc.get("app_routing_select_sub", state.language), appRoutingPackages.size),
                        button = Loc.get("app_routing_select_btn", state.language),
                        enabled = true,
                        scaleFactor = state.tapImpactScale,
                        cornerRoundness = state.cornerRoundness,
                        onClick = { showAppPicker = true },
                        bottom = true
                    )
                }
            }

            SettingsGroup(title = Loc.get("custom_rules_title", state.language)) {
                SettingsChoiceRow(
                    title = Loc.get("custom_rules_inherit_direct", state.language),
                    subtitle = Loc.get("custom_rules_inherit_direct_sub", state.language),
                    selected = customDirectRules == null,
                    top = true,
                    bottom = false,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = {
                        tactileFeedback()
                        customDirectRules = null
                    }
                )
                SettingsChoiceRow(
                    title = Loc.get("custom_rules_own_direct", state.language),
                    subtitle = Loc.get("custom_rules_own_direct_sub", state.language),
                    selected = customDirectRules != null,
                    top = false,
                    bottom = customDirectRules == null,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = {
                        tactileFeedback()
                        if (customDirectRules == null) {
                            customDirectRules = ""
                        }
                    }
                )
                if (customDirectRules != null) {
                    SettingsRowSurface(
                        bottom = true,
                        scaleFactor = state.tapImpactScale,
                        cornerRoundness = state.cornerRoundness
                    ) {
                        OutlinedTextField(
                            value = customDirectRules ?: "",
                            onValueChange = { customDirectRules = it },
                            placeholder = { Text("domain:yandex.ru, geoip:private, 192.168.1.0/24") },
                            singleLine = false,
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            shape = RoundedCornerShape(settingsControlRadius(state.cornerRoundness))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                SettingsChoiceRow(
                    title = Loc.get("custom_rules_inherit_proxy", state.language),
                    subtitle = Loc.get("custom_rules_inherit_proxy_sub", state.language),
                    selected = customProxyRules == null,
                    top = true,
                    bottom = false,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = {
                        tactileFeedback()
                        customProxyRules = null
                    }
                )
                SettingsChoiceRow(
                    title = Loc.get("custom_rules_own_proxy", state.language),
                    subtitle = Loc.get("custom_rules_own_proxy_sub", state.language),
                    selected = customProxyRules != null,
                    top = false,
                    bottom = customProxyRules == null,
                    scaleFactor = state.tapImpactScale,
                    cornerRoundness = state.cornerRoundness,
                    onClick = {
                        tactileFeedback()
                        if (customProxyRules == null) {
                            customProxyRules = ""
                        }
                    }
                )
                if (customProxyRules != null) {
                    SettingsRowSurface(
                        bottom = true,
                        scaleFactor = state.tapImpactScale,
                        cornerRoundness = state.cornerRoundness
                    ) {
                        OutlinedTextField(
                            value = customProxyRules ?: "",
                            onValueChange = { customProxyRules = it },
                            placeholder = { Text("domain:youtube.com, domain:instagram.com") },
                            singleLine = false,
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            shape = RoundedCornerShape(settingsControlRadius(state.cornerRoundness))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        Button(
            onClick = {
                tactileFeedback()
                onSave(profile.copy(
                    name = name,
                    assignedConfigId = assignedConfigId,
                    routingProfile = routingProfile,
                    dnsServer = dnsServer,
                    customDnsServer = customDnsServer,
                    appRoutingMode = appRoutingMode,
                    tunStack = profile.tunStack,
                    fakeDnsEnabled = fakeDnsEnabled,
                    fragmentEnabled = fragmentEnabled,
                    muxEnabled = muxEnabled,
                    sniffingEnabled = sniffingEnabled,
                    customDirectRules = customDirectRules,
                    customProxyRules = customProxyRules,
                    appRoutingPackages = if (appRoutingMode == "INHERIT") null else appRoutingPackages
                ))
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .heightIn(min = 54.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(Loc.get("save_changes", state.language), fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(12.dp).navigationBarsPadding())
    }

    if (showAppPicker) {
        LaunchedEffect(Unit) { onRequestApps() }
        AppPickerSheet(
            apps = apps,
            selectedPackages = appRoutingPackages,
            onSave = {
                appRoutingPackages = it
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false },
            language = state.language
        )
    }

    if (showServerPicker) {
        ProfileServerPickerSheet(
            configs = configs,
            selectedConfigId = assignedConfigId,
            onSelect = {
                assignedConfigId = it
                showServerPicker = false
            },
            onDismiss = { showServerPicker = false },
            language = state.language
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileServerPickerSheet(
    configs: List<ProxyConfig>,
    selectedConfigId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
    language: String
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = { PlainDragHandle() }
    ) {
        ProfileServerChoices(configs, selectedConfigId, onSelect, language)
    }
}

@Composable
internal fun ProfileServerChoices(
    configs: List<ProxyConfig>,
    selectedConfigId: String?,
    onSelect: (String?) -> Unit,
    language: String
) {
    var query by rememberSaveable { mutableStateOf("") }
    val policies = listOf(
        Triple(null, "dont_change_server_picker", Icons.Default.HorizontalRule),
        Triple("LAST_ACTIVE", "last_active_server_picker", Icons.Default.History),
        Triple("FASTEST", "fastest_server_picker", Icons.Default.Bolt)
    )
    val matches = remember(configs, query) {
        configs.filter { query.isBlank() || it.name.contains(query, true) ||
            it.protocol.contains(query, true) || it.countryFlag.contains(query) }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(Loc.get("select_server", language), style = MaterialTheme.typography.titleLarge)
        if (configs.isNotEmpty()) SearchInput(query, { query = it }, Loc.get("search_nodes", language), language)
        LazyColumn(Modifier.weight(1f, fill = false).selectableGroup(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (query.isBlank()) {
                items(policies) { (id, key, icon) ->
                    SettingsChoiceRow(Loc.get(key, language), "", selectedConfigId == id,
                        icon = icon, top = id == null, bottom = id == "FASTEST", onClick = { onSelect(id) })
                }
                if (matches.isNotEmpty()) item { Spacer(Modifier.height(8.dp)) }
            } else if (matches.isEmpty()) {
                item { Text(Loc.get("search_try_again", language)) }
            }
            items(matches, key = { it.id }) { config ->
                SettingsChoiceRow(
                    title = listOf(config.countryFlag, config.name).filter { it.isNotBlank() }.joinToString("  "),
                    subtitle = "${config.protocol} · ${com.v2ray.ang.util.Utils.maskServerAddress(config.address)}:${config.port}",
                    selected = config.id == selectedConfigId,
                    top = config == matches.first(),
                    bottom = config == matches.last(),
                    onClick = { onSelect(config.id) }
                )
            }
        }
    }
}

/**
 * The base ("default") preset is seeded with a hard-coded Russian label by
 * [com.perqa.byebox.data.ProfilePresetManager] and is not stored per language,
 * so resolve its label from the active UI language at display time.
 * Any other name — including a user rename of the base preset — is shown as-is.
 */
internal fun SettingsProfileData.localizedProfileName(language: String): String =
    if (id == "base" && name == "По умолчанию") Loc.get("default_profile", language) else name

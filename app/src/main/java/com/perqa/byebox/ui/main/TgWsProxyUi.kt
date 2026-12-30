package com.perqa.byebox.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amurcanov.tgwsproxy.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@Composable
fun TgWsProxySettingsContent(
    scaleFactor: Float = 0.90f,
    cornerRoundness: String = "expressive",
    language: String = "ru",
    viewModel: MainScreenViewModel? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsStore = remember { SettingsStore(context) }

    val isDcAuto by settingsStore.isDcAuto.collectAsStateWithLifecycle(initialValue = true)
    val cfEnabled by settingsStore.cfproxyEnabled.collectAsStateWithLifecycle(initialValue = true)
    val experimental by settingsStore.isExperimentalMode.collectAsStateWithLifecycle(initialValue = false)
    val autostart by settingsStore.autoStartOnBoot.collectAsStateWithLifecycle(initialValue = false)
    val port by settingsStore.port.collectAsStateWithLifecycle(initialValue = "1443")
    val poolSize by settingsStore.poolSize.collectAsStateWithLifecycle(initialValue = 4)
    val secretKey by settingsStore.secretKey.collectAsStateWithLifecycle(initialValue = "")
    val bypassEnabled by settingsStore.bypassClientEnabled.collectAsStateWithLifecycle(initialValue = false)
    val bypassPkg by settingsStore.bypassClientPackage.collectAsStateWithLifecycle(initialValue = "")
    val bufferKb by settingsStore.bufferSizeKb.collectAsStateWithLifecycle(initialValue = 0)
    val cfWorkerDomains by settingsStore.cfWorkerDomains.collectAsStateWithLifecycle(initialValue = "")
    val fakeTlsDomain by settingsStore.fakeTlsDomain.collectAsStateWithLifecycle(initialValue = "")
    val disableSecure by settingsStore.disableSecure.collectAsStateWithLifecycle(initialValue = false)
    val forceTestDc by settingsStore.forceTestDc.collectAsStateWithLifecycle(initialValue = false)
    val proxyProtocol by settingsStore.proxyProtocol.collectAsStateWithLifecycle(initialValue = false)
    val byedpiEnabled by settingsStore.byedpiEnabled.collectAsStateWithLifecycle(initialValue = true)
    val byedpiArgs by settingsStore.byedpiArgs.collectAsStateWithLifecycle(initialValue = SettingsStore.DEFAULT_BYEDPI_ARGS)

    var advanced by rememberSaveable { mutableStateOf(false) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel, bypassEnabled, showPicker) {
        if (bypassEnabled || showPicker) viewModel?.ensureInstalledApps()
    }
    val installedAppsFlow = remember(viewModel) {
        viewModel?.installedAppsState ?: MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    }
    val installed by installedAppsFlow.collectAsStateWithLifecycle()
    val clientApps = remember(installed) { installed.filter { it.packageName in telegramPackages } }
    val rows = remember(language, scaleFactor, cornerRoundness) { TgwsRows(language, scaleFactor, cornerRoundness) }
    fun selectClient(pkg: String) {
        scope.launch {
            if (bypassEnabled && pkg != bypassPkg) viewModel?.setTgwsBypass(false, bypassPkg)
            settingsStore.saveBypassClientPackage(pkg)
            settingsStore.saveBypassClientEnabled(true)
            viewModel?.setTgwsBypass(true, pkg)
        }
    }

    with(rows) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            SettingsGroup(label("connection")) {
                Edit(Icons.Default.Link, label("port"), port, TgwsField.Port, top = true) {
                    scope.launch { settingsStore.savePort(it) }
                }
                Toggle(Icons.Default.PowerSettingsNew, label("launch"), label("launch_hint"), autostart) {
                    scope.launch { settingsStore.saveAutoStartOnBoot(it) }
                }
                Toggle(Icons.Default.VpnLock, label("vpn_exclusion"), label("vpn_hint"),
                    bypassEnabled, bottom = !bypassEnabled) { on ->
                    if (on) {
                        if (clientApps.any { it.packageName == bypassPkg }) selectClient(bypassPkg)
                        else showPicker = true
                    } else scope.launch {
                        settingsStore.saveBypassClientEnabled(false)
                        viewModel?.setTgwsBypass(false, bypassPkg)
                    }
                }
                if (bypassEnabled) {
                    val client = clientApps.firstOrNull { it.packageName == bypassPkg }
                    Link(Icons.Default.Apps, label("client"),
                        client?.label ?: bypassPkg.ifBlank { label("choose_title") }, bottom = true) {
                        showPicker = true
                    }
                }
            }

            SettingsGroup(label("network")) {
                Toggle(Icons.Default.Lock, label("tls"), when {
                    disableSecure -> label("tls_off")
                    cfEnabled && !forceTestDc -> label("tls_on")
                    else -> "TLS · 443"
                }, !disableSecure, top = true) {
                    scope.launch { settingsStore.saveDisableSecure(!it) }
                }
                Toggle(Icons.Default.Dns, label("autodc"), label(if (isDcAuto) "auto_dc_on" else "auto_dc_off"), isDcAuto) {
                    scope.launch { settingsStore.saveIsDcAuto(it) }
                }
                Toggle(Icons.Default.Cloud, "Cloudflare", label("cf_hint"), cfEnabled) {
                    scope.launch { settingsStore.saveCfproxyEnabled(it) }
                }
                Toggle(Icons.Default.Shield, "ByeDPI", label("dpi_detail"), byedpiEnabled, bottom = true) {
                    scope.launch { settingsStore.saveByeDpiEnabled(it) }
                }
            }

            if (!isDcAuto) DcAddresses(rows, settingsStore, experimental)

            Link(Icons.Default.Tune, label("advanced"), label("advanced_hint"),
                top = true, bottom = true, expanded = advanced) { advanced = !advanced }

            if (advanced) {
                SettingsGroup(label("performance")) {
                    TgwsNumberRow(poolSize, { scope.launch { settingsStore.savePoolSize(it) } },
                        false, scale, corners, language)
                    TgwsNumberRow(bufferKb, { scope.launch { settingsStore.saveBufferSizeKb(it) } },
                        true, scale, corners, language)
                }
                SettingsGroup(label("core_title")) {
                    Edit(Icons.Default.Key, label("key"), secretKey, TgwsField.Secret, top = true) {
                        scope.launch { settingsStore.saveSecretKey(it) }
                    }
                    if (byedpiEnabled) {
                        Edit(Icons.Default.Terminal, Loc.get("byedpi_args", language), byedpiArgs, TgwsField.Arguments,
                            summary = label(if (byedpiArgs == SettingsStore.DEFAULT_BYEDPI_ARGS) "defaults" else "custom")) {
                            scope.launch { settingsStore.saveByeDpiArgs(it) }
                        }
                    }
                    val workers = TgwsField.Worker.normalize(cfWorkerDomains)
                    val workerSummary = workers.takeIf(String::isNotBlank)?.let {
                        val more = it.count { c -> c == ',' }
                        it.substringBefore(',') + if (more > 0) " +$more" else ""
                    }
                    Edit(Icons.Default.CloudQueue, label("worker_domains"), cfWorkerDomains,
                        TgwsField.Worker, summary = workerSummary) {
                        scope.launch { settingsStore.saveCfWorkerDomains(it) }
                    }
                    Edit(Icons.Default.Language, label("fake_tls_domain"), fakeTlsDomain, TgwsField.Domain, bottom = true) {
                        scope.launch { settingsStore.saveFakeTlsDomain(it) }
                    }
                }
                SettingsGroup(label("protocols")) {
                    Toggle(Icons.AutoMirrored.Filled.AltRoute, label("proxy_protocol"), label("proxy_protocol_help"),
                        proxyProtocol, top = true) {
                        scope.launch { settingsStore.saveProxyProtocol(it) }
                    }
                    Toggle(Icons.Default.Science, label("force_test_dc"), label("force_test_dc_help"), forceTestDc) {
                        scope.launch { settingsStore.saveForceTestDc(it) }
                    }
                    Toggle(Icons.Default.Build, label("experimental"), label("experimental_hint"),
                        experimental, bottom = !experimental) {
                        scope.launch { settingsStore.saveIsExperimentalMode(it) }
                    }
                    if (experimental) {
                        val bind by settingsStore.bindIp.collectAsStateWithLifecycle(initialValue = "127.0.0.1")
                        Edit(Icons.Default.Router, label("bind_ip"), bind, TgwsField.Bind, bottom = true) {
                            scope.launch { settingsStore.saveBindIp(it) }
                        }
                    }
                }
            }
            Text(label("restart"), Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (showPicker) {
            AlertDialog(
                onDismissRequest = { showPicker = false },
                title = { Text(label("choose_title")) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (clientApps.isEmpty()) Text(label("no_clients"))
                        clientApps.forEachIndexed { index, app ->
                            val selected = app.packageName == bypassPkg
                            SettingsRowSurface(
                                top = index == 0, bottom = index == clientApps.lastIndex,
                                scaleFactor = scale, cornerRoundness = corners,
                                selected = selected, radio = true,
                                onClick = { selectClient(app.packageName); showPicker = false }
                            ) {
                                RadioButton(selected = selected, onClick = null)
                                SettingsRowText(app.label, app.packageName, Modifier.weight(1f))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showPicker = false }) { Text(Loc.get("cancel", language)) }
                }
            )
        }
    }
}

@Composable
private fun DcAddresses(rows: TgwsRows, store: SettingsStore, experimental: Boolean) = with(rows) {
    val scope = rememberCoroutineScope()
    val dcs = if (experimental) listOf(1, 2, 3, 4, 5, 203) else listOf(1, 2, 3, 4)
    val ids = dcs.map { "dc$it" } + if (experimental) dcs.map { "dc${it}m" } else emptyList()
    SettingsGroup(label("endpoints")) {
        ids.forEachIndexed { index, id ->
            key(id) {
                val flow = remember(store, id) { store.dcByName(id) }
                val address by flow.collectAsStateWithLifecycle(initialValue = "")
                val media = id.endsWith('m')
                val name = id.removeSuffix("m").uppercase() + if (media) " · " + label("media") else ""
                Edit(if (media) Icons.Default.Movie else Icons.Default.Dns, name, address,
                    TgwsField.Address, top = index == 0, bottom = index == ids.lastIndex) {
                    scope.launch { store.saveDc(id, it) }
                }
            }
        }
    }
}

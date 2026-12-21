package com.perqa.byebox.ui.main
import android.widget.Toast
import android.content.Intent
import android.net.Uri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amurcanov.tgwsproxy.ProxyController
import com.amurcanov.tgwsproxy.ProxyService
import com.amurcanov.tgwsproxy.R as TgwsR
import com.amurcanov.tgwsproxy.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun generateRandomSecret(): String {
    val bytes = ByteArray(16)
    java.security.SecureRandom().nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
}

@Composable
private fun TgwsPortRow(
    value: String,
    onValueChange: (String) -> Unit,
    top: Boolean = false,
    bottom: Boolean = false,
    scaleFactor: Float,
    cornerRoundness: String,
    language: String
) {
    SettingsRowSurface(top = top, bottom = bottom, scaleFactor = scaleFactor, cornerRoundness = cornerRoundness) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(TgwsR.string.port),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = Loc.get("tgws_port_help", language),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it.filter { c -> c.isDigit() }.take(5)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(120.dp),
            shape = RoundedCornerShape(settingsControlRadius(cornerRoundness)),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            )
        )
    }
}

@Composable
private fun TgwsTextFieldRow(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    help: String = "",
    top: Boolean = false,
    bottom: Boolean = false,
    scaleFactor: Float,
    cornerRoundness: String
) {
    SettingsRowSurface(top = top, bottom = bottom, scaleFactor = scaleFactor, cornerRoundness = cornerRoundness) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (help.isNotEmpty()) {
                Text(
                    text = help,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
                )
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            modifier = Modifier.width(200.dp),
            shape = RoundedCornerShape(settingsControlRadius(cornerRoundness)),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            )
        )
    }
}

@Composable
private fun TgwsPoolRow(
    value: Int,
    onValueChange: (Int) -> Unit,
    top: Boolean = false,
    bottom: Boolean = false,
    scaleFactor: Float,
    cornerRoundness: String,
    language: String
) {
    SettingsRowSurface(top = top, bottom = bottom, scaleFactor = scaleFactor, cornerRoundness = cornerRoundness) {
        Text(
            text = stringResource(TgwsR.string.pool_short, value),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { onValueChange((value - 1).coerceAtLeast(1)) },
                modifier = Modifier.semantics { contentDescription = Loc.get("tgws_pool_dec", language) }
            ) {
                Text("−", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(
                onClick = { onValueChange((value + 1).coerceAtMost(16)) },
                modifier = Modifier.semantics { contentDescription = Loc.get("tgws_pool_inc", language) }
            ) {
                Text("+", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun TgwsBufKbRow(
    value: Int,
    onValueChange: (Int) -> Unit,
    top: Boolean = false,
    bottom: Boolean = false,
    scaleFactor: Float,
    cornerRoundness: String,
    language: String
) {
    SettingsRowSurface(top = top, bottom = bottom, scaleFactor = scaleFactor, cornerRoundness = cornerRoundness) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = Loc.get("tgws_buf_kb", language),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = Loc.get("tgws_buf_kb_help", language),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val step = if (value < 256) 16 else 64
            IconButton(
                onClick = { onValueChange((value - step).coerceAtLeast(0)) },
                modifier = Modifier.semantics { contentDescription = Loc.get("tgws_buf_dec", language) }
            ) {
                Text("−", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = if (value == 0) Loc.get("tgws_buf_auto", language) else value.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(
                onClick = { onValueChange((value + step).coerceAtMost(4096)) },
                modifier = Modifier.semantics { contentDescription = Loc.get("tgws_buf_inc", language) }
            ) {
                Text("+", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun TgwsSecretRow(
    value: String,
    onValueChange: (String) -> Unit,
    top: Boolean = false,
    bottom: Boolean = false,
    scaleFactor: Float,
    cornerRoundness: String
) {
    SettingsRowSurface(top = top, bottom = bottom, scaleFactor = scaleFactor, cornerRoundness = cornerRoundness) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(TgwsR.string.secret_key),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(TgwsR.string.help_secret_key_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
            )
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(settingsControlRadius(cornerRoundness)),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            )
        }
    }
}

@Composable
private fun TgwsClientRow(
    packageName: String,
    label: String,
    onClick: () -> Unit,
    top: Boolean = false,
    bottom: Boolean = false,
    scaleFactor: Float,
    cornerRoundness: String
) {
    SettingsRowSurface(top = top, bottom = bottom, scaleFactor = scaleFactor, cornerRoundness = cornerRoundness, onClick = onClick) {
        val iconPainter = rememberAppIconPainter(packageName)
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (iconPainter != null) {
                Image(
                    painter = iconPainter,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(6.dp))
                )
            } else {
                Box(
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label.take(1).uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = packageName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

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
    var byedpiDraft by remember { mutableStateOf(byedpiArgs) }
    LaunchedEffect(byedpiArgs) { byedpiDraft = byedpiArgs }

    var checkingWorker by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var poolExpanded by remember { mutableStateOf(false) }
    val installedAppsFlow = remember(viewModel) {
        viewModel?.installedAppsState ?: MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    }
    val installed by installedAppsFlow.collectAsStateWithLifecycle()
    val clientApps = remember(installed) {
        installed.filter { it.packageName in telegramPackages }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroup(title = stringResource(TgwsR.string.connection)) {
            SettingsSwitchRow(
                title = stringResource(TgwsR.string.autostart),
                subtitle = stringResource(TgwsR.string.help_autostart_text),
                checked = autostart,
                icon = Icons.Default.PowerSettingsNew,
                top = true,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                onCheckedChange = { scope.launch { settingsStore.saveAutoStartOnBoot(it) } }
            )
            TgwsPortRow(
                value = port,
                onValueChange = { scope.launch { settingsStore.savePort(it) } },
                top = false,
                bottom = false,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                language = language
            )
            TgwsPoolRow(
                value = poolSize,
                onValueChange = { scope.launch { settingsStore.savePoolSize(it) } },
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                language = language
            )
            SettingsRowSurface(onClick = { poolExpanded = !poolExpanded }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (poolExpanded) Loc.get("tgws_hide", language) else Loc.get("tgws_more", language),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (poolExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            AnimatedVisibility(visible = poolExpanded) {
                Text(
                    text = stringResource(TgwsR.string.help_ws_pool_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 2.dp)
                )
            }
            SettingsSwitchRow(
                title = stringResource(TgwsR.string.auto_cf_enabled),
                subtitle = stringResource(TgwsR.string.help_cloudflare_text),
                checked = cfEnabled,
                icon = Icons.Default.Cloud,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                onCheckedChange = { scope.launch { settingsStore.saveCfproxyEnabled(it) } }
            )
            SettingsSwitchRow(
                title = stringResource(TgwsR.string.help_auto_dc_title),
                subtitle = stringResource(TgwsR.string.help_auto_dc_text),
                checked = isDcAuto,
                icon = Icons.Default.Language,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                onCheckedChange = { scope.launch { settingsStore.saveIsDcAuto(it) } }
            )
            SettingsSwitchRow(
                title = stringResource(TgwsR.string.experimental_mode),
                subtitle = stringResource(TgwsR.string.help_experimental_text),
                checked = experimental,
                icon = Icons.Default.Build,
                bottom = true,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                onCheckedChange = { scope.launch { settingsStore.saveIsExperimentalMode(it) } }
                )
            }

        SettingsGroup(title = Loc.get("byedpi_title", language)) {
            SettingsSwitchRow(
                title = "ByeDPI",
                subtitle = Loc.get("byedpi_enable_sub", language),
                checked = byedpiEnabled,
                icon = Icons.Default.Security,
                top = true,
                bottom = !byedpiEnabled,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                onCheckedChange = { scope.launch { settingsStore.saveByeDpiEnabled(it) } }
            )
            if (byedpiEnabled) {
                SettingsRowSurface(top = false, bottom = true) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = Loc.get("byedpi_args", language),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = byedpiDraft,
                            onValueChange = { byedpiDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                            ),
                            minLines = 2,
                            maxLines = 5
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = Loc.get("byedpi_hint", language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        settingsStore.saveByeDpiArgs(byedpiDraft.trim())
                                    }
                                    Toast.makeText(
                                        context,
                                        Loc.get("byedpi_saved", language),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            ) {
                                Text(Loc.get("byedpi_save", language), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (experimental) {
            SettingsGroup(title = Loc.get("tgws_dc_title", language)) {
                val dcNames = listOf("dc1", "dc2", "dc3", "dc4", "dc5", "dc203")
                dcNames.forEachIndexed { i, name ->
                    // dcByName — это функция, возвращающая новый Flow на каждый вызов.
                    // Без remember коллектор пересоздаётся на каждой рекомпозиции и
                    // поле мигает initialValue. Фиксируем Flow по имени.
                    val dcFlow = remember(name) { settingsStore.dcByName(name) }
                    val v by dcFlow.collectAsStateWithLifecycle(initialValue = "")
                    TgwsTextFieldRow(
                        title = name.uppercase(),
                        value = v,
                        onValueChange = { scope.launch { settingsStore.saveDc(name, it.trim()) } },
                        top = i == 0,
                        bottom = i == dcNames.lastIndex,
                        scaleFactor = scaleFactor,
                        cornerRoundness = cornerRoundness
                    )
                }
            }
            SettingsGroup(title = Loc.get("tgws_bind_ip", language)) {
                val bindIpVal by settingsStore.bindIp.collectAsStateWithLifecycle(initialValue = "127.0.0.1")
                TgwsTextFieldRow(
                    title = Loc.get("tgws_bind_ip", language),
                    value = bindIpVal,
                    onValueChange = { scope.launch { settingsStore.saveBindIp(it.trim()) } },
                    top = true,
                    bottom = true,
                    scaleFactor = scaleFactor,
                    cornerRoundness = cornerRoundness
                )
            }
        }


        SettingsGroup(title = Loc.get("tgws_bypass", language)) {
            val selectedClient = clientApps.firstOrNull { it.packageName == bypassPkg }
            SettingsSwitchRow(
                title = Loc.get("tgws_bypass", language),
                subtitle = Loc.get("tgws_bypass_sub", language),
                checked = bypassEnabled,
                icon = Icons.Default.Language,
                top = true,
                bottom = !bypassEnabled,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                onCheckedChange = { on ->
                    scope.launch {
                        settingsStore.saveBypassClientEnabled(on)
                        val pkg = if (on && bypassPkg.isBlank()) clientApps.firstOrNull()?.packageName.orEmpty() else bypassPkg
                        if (on && pkg.isNotBlank()) settingsStore.saveBypassClientPackage(pkg)
                        viewModel?.setTgwsBypass(on, pkg)
                    }
                }
            )
            if (bypassEnabled) {
                TgwsClientRow(
                    packageName = selectedClient?.packageName ?: bypassPkg,
                    label = selectedClient?.label ?: bypassPkg,
                    top = false,
                    bottom = true,
                    scaleFactor = scaleFactor,
                    cornerRoundness = cornerRoundness,
                    onClick = { showPicker = true }
                )
            }
        }

        SettingsGroup(title = Loc.get("tgws_worker_title", language)) {
            TgwsTextFieldRow(
                title = Loc.get("tgws_cf_worker_domains", language),
                value = cfWorkerDomains,
                onValueChange = { scope.launch { settingsStore.saveCfWorkerDomains(it) } },
                help = Loc.get("tgws_worker_help", language),
                top = true,
                bottom = false,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness
            )
            SettingsRowSurface(
                top = false,
                bottom = true,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val uriHandler = LocalUriHandler.current
                    TextButton(
                        onClick = {
                            uriHandler.openUri("https://github.com/Flowseal/tg-ws-proxy/blob/main/docs/RU/CfWorker.md")
                        }
                    ) {
                        Text(Loc.get("tgws_worker_deploy", language), fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        enabled = !checkingWorker,
                        onClick = {
                            val domainsAtStart = cfWorkerDomains
                            val domain = domainsAtStart
                                .split(',', ' ', '\n')
                                .firstOrNull { it.isNotBlank() }
                                ?.trim()
                                ?.removePrefix("https://")
                                ?.removePrefix("http://")
                                ?.trimEnd('/')
                            if (domain.isNullOrBlank()) {
                                Toast.makeText(
                                    context,
                                    Loc.get("tgws_worker_empty", language),
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@TextButton
                            }
                            checkingWorker = true
                            scope.launch {
                                try {
                                    val ok = withContext(Dispatchers.IO) {
                                        checkWorkerResponse(domain)
                                    }
                                    if (cfWorkerDomains == domainsAtStart) {
                                        val key = if (ok) "tgws_worker_ok" else "tgws_worker_fail"
                                        Toast.makeText(context, Loc.get(key, language), Toast.LENGTH_LONG).show()
                                    }
                                } finally {
                                    checkingWorker = false
                                }
                            }
                        }
                    ) {
                        Text(Loc.get("tgws_worker_check", language), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        SettingsGroup(title = Loc.get("tgws_core_title", language)) {
            TgwsBufKbRow(
                value = bufferKb,
                onValueChange = { scope.launch { settingsStore.saveBufferSizeKb(it) } },
                top = true,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                language = language
            )
            TgwsTextFieldRow(
                title = Loc.get("tgws_fake_tls_domain", language),
                value = fakeTlsDomain,
                onValueChange = { scope.launch { settingsStore.saveFakeTlsDomain(it.trim()) } },
                help = Loc.get("tgws_fake_tls_domain_help", language),
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness
            )
            SettingsSwitchRow(
                title = Loc.get("tgws_disable_secure", language),
                subtitle = Loc.get("tgws_disable_secure_help", language),
                checked = disableSecure,
                icon = Icons.Default.Cloud,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                onCheckedChange = { scope.launch { settingsStore.saveDisableSecure(it) } }
            )
            SettingsSwitchRow(
                title = Loc.get("tgws_force_test_dc", language),
                subtitle = Loc.get("tgws_force_test_dc_help", language),
                checked = forceTestDc,
                icon = Icons.Default.Build,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                onCheckedChange = { scope.launch { settingsStore.saveForceTestDc(it) } }
            )
            SettingsSwitchRow(
                title = Loc.get("tgws_proxy_protocol", language),
                subtitle = Loc.get("tgws_proxy_protocol_help", language),
                checked = proxyProtocol,
                icon = Icons.Default.Language,
                bottom = true,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                onCheckedChange = { scope.launch { settingsStore.saveProxyProtocol(it) } }
            )
        }

        SettingsGroup(title = stringResource(TgwsR.string.secret_key)) {
            TgwsSecretRow(
                value = secretKey,
                onValueChange = { scope.launch { settingsStore.saveSecretKey(it) } },
                top = true,
                bottom = false,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness
            )
            SettingsActionRow(
                title = Loc.get("tgws_regen_title", language),
                subtitle = stringResource(TgwsR.string.help_secret_key_text),
                button = Loc.get("tgws_regenerate", language),
                enabled = true,
                scaleFactor = scaleFactor,
                cornerRoundness = cornerRoundness,
                bottom = true,
                onClick = { scope.launch { settingsStore.saveSecretKey(generateRandomSecret()) } }
            )
        }

        Spacer(modifier = Modifier.height(120.dp))
    }

    if (showPicker) {
        AppPickerSheet(
            apps = clientApps,
            selectedPackages = if (bypassPkg.isNotBlank()) setOf(bypassPkg) else emptySet(),
            onSave = { selected ->
                val pkg = selected.firstOrNull()
                if (pkg != null) {
                    scope.launch {
                        settingsStore.saveBypassClientEnabled(true)
                        settingsStore.saveBypassClientPackage(pkg)
                        viewModel?.setTgwsBypass(true, pkg)
                    }
                }
                showPicker = false
            },
            onDismiss = { showPicker = false },
            language = language
        )
    }
}

private fun checkWorkerResponse(domain: String): Boolean = try {
    val connection = java.net.URL("https://$domain/").openConnection() as java.net.HttpURLConnection
    try {
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        connection.responseCode == 426
    } finally {
        connection.disconnect()
    }
} catch (_: java.io.IOException) {
    false
} catch (_: IllegalArgumentException) {
    false
}

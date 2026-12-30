package com.perqa.byebox.ui.main

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class TgwsRows(val language: String, val scale: Float, val corners: String) {
    fun label(key: String) = Loc.get("tgws_" + key, language)

    @Composable
    fun Toggle(
        icon: ImageVector, title: String, detail: String, checked: Boolean,
        top: Boolean = false, bottom: Boolean = false, change: (Boolean) -> Unit
    ) {
        SettingsSwitchRow(
            title, detail, checked, icon, top = top, bottom = bottom,
            scaleFactor = scale, cornerRoundness = corners, onCheckedChange = change
        )
    }

    @Composable
    fun Link(
        icon: ImageVector, title: String, detail: String,
        top: Boolean = false, bottom: Boolean = false, expanded: Boolean? = null,
        click: () -> Unit
    ) {
        SettingsRowSurface(
            top = top, bottom = bottom, scaleFactor = scale, cornerRoundness = corners, onClick = click
        ) {
            if (showLeadingIcon()) SettingsRowIcon(icon, cornerRoundness = corners)
            SettingsRowText(title, detail, Modifier.weight(1f))
            val arrow = when (expanded) {
                true -> Icons.Default.ExpandLess
                false -> Icons.Default.ExpandMore
                null -> Icons.Default.ChevronRight
            }
            Icon(arrow, expanded?.let { label(if (it) "hide" else "more") },
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    @Composable
    fun Edit(
        icon: ImageVector, title: String, value: String, kind: TgwsField,
        top: Boolean = false, bottom: Boolean = false, summary: String? = null,
        save: (String) -> Unit
    ) {
        var open by remember { mutableStateOf(false) }
        val detail = when {
            kind == TgwsField.Secret -> if (value.isBlank()) label("key_new") else "•••• •••• •••• ••••"
            summary != null -> summary
            value.isBlank() -> label("optional")
            else -> value
        }
        Link(icon, title, detail, top, bottom) { open = true }
        if (open) TgwsEditDialog(this, kind, title, value, { open = false }) {
            save(it)
            open = false
        }
    }
}

internal fun adjacentBufferKb(value: Int, increase: Boolean): Int {
    val step = if (value < 256 || (value == 256 && !increase)) 16 else 64
    return (value + if (increase) step else -step).coerceIn(0, 4096)
}

@Composable
internal fun TgwsNumberRow(
    value: Int, onValueChange: (Int) -> Unit, buffer: Boolean,
    scaleFactor: Float, cornerRoundness: String, language: String
) {
    val key = if (buffer) "tgws_buf" else "tgws_pool"
    val title = Loc.get(if (buffer) "tgws_buffer" else "tgws_pool", language)
    val label = if (buffer && value == 0) Loc.get("tgws_buf_auto", language) else value.toString()
    SettingsStepperRow(
        title = title, value = label, icon = if (buffer) Icons.Default.Memory else Icons.Default.Hub,
        top = !buffer, bottom = buffer, scaleFactor = scaleFactor, cornerRoundness = cornerRoundness,
        decreaseLabel = Loc.get(key + "_dec", language), increaseLabel = Loc.get(key + "_inc", language),
        canDecrease = value > (if (buffer) 0 else 1), canIncrease = value < (if (buffer) 4096 else 16),
        onDecrease = { onValueChange(if (buffer) adjacentBufferKb(value, false) else value - 1) },
        onIncrease = { onValueChange(if (buffer) adjacentBufferKb(value, true) else value + 1) }
    )
}

internal enum class TgwsField { Port, Secret, Worker, Domain, Bind, Address, Arguments }

private val domainPart = Regex("[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?")
private fun validHost(host: String) =
    host.length <= 253 && '.' in host && host.split('.').all(domainPart::matches)

internal fun TgwsField.normalize(input: String): String {
    val text = input.trim()
    return when (this) {
        TgwsField.Worker -> text.split(Regex("[,;\\s]+")).filter(String::isNotBlank)
            .map { it.lowercase().removePrefix("https://").removePrefix("http://").trimEnd('/') }
            .distinct().joinToString(",")
        TgwsField.Secret -> if (text.length == 34 && text.startsWith("dd", true)) text.drop(2) else text
        TgwsField.Bind, TgwsField.Address -> text.removeSurrounding("[", "]")
        else -> text
    }
}

internal fun TgwsField.error(value: String): String? = when (this) {
    TgwsField.Port -> if (value.toIntOrNull() !in 1..65535 || value.any { it !in '0'..'9' }) "port_bad" else null
    TgwsField.Secret -> if (value.length != 32 || value.any { it !in "0123456789abcdefABCDEF" }) "key_bad" else null
    TgwsField.Address, TgwsField.Bind -> if (this == TgwsField.Address && value.isBlank() ||
        Utils.isPureIpAddress(value)) null else "ip_bad"
    TgwsField.Domain, TgwsField.Worker -> if (value.isEmpty() ||
        (if (this == TgwsField.Domain) validHost(value) else value.split(',').all(::validHost))) null else "domain_bad"
    TgwsField.Arguments -> null
}

@Composable
internal fun TgwsEditDialog(
    rows: TgwsRows, kind: TgwsField, title: String, initial: String,
    dismiss: () -> Unit, save: (String) -> Unit
) = with(rows) {
    androidx.compose.ui.window.Dialog(onDismissRequest = dismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            TgwsEditorForm(rows, kind, title, initial, dismiss, save)
        }
    }
}

@Composable
internal fun TgwsEditorForm(
    rows: TgwsRows, kind: TgwsField, title: String, initial: String,
    dismiss: () -> Unit, save: (String) -> Unit
) = with(rows) {
    // Keep unsaved keys out of saved instance state and out of the list.
    var draft by remember { mutableStateOf(initial) }
    var reveal by remember { mutableStateOf(false) }
    val secret = kind == TgwsField.Secret
    val multiline = kind == TgwsField.Arguments || kind == TgwsField.Worker
    val value = kind.normalize(draft)
    val error = kind.error(value)
    val help = when (kind) {
        TgwsField.Port -> label("port_note")
        TgwsField.Secret -> label("key_help")
        TgwsField.Worker -> label("worker_help")
        TgwsField.Domain -> label("fake_tls_domain_help")
        else -> label("restart")
    }
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(help, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = !multiline,
                minLines = if (multiline) 3 else 1,
                maxLines = if (multiline) 6 else 1,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(settingsControlRadius(corners)),
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = when {
                        kind == TgwsField.Port -> KeyboardType.Number
                        secret -> KeyboardType.Password
                        else -> KeyboardType.Ascii
                    }
                ),
                isError = error != null,
                supportingText = if (error == null) null else ({ Text(label(error)) }),
                visualTransformation = if (secret && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
                trailingIcon = if (!secret) null else ({
                    IconButton({ reveal = !reveal }) {
                        Icon(if (reveal) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            label(if (reveal) "key_hide" else "key_show"))
                    }
                })
            )
            if (secret) TextButton(onClick = { draft = generateRandomSecret() }) {
                Text(label("regen_title"))
            }
            if (kind == TgwsField.Worker) WorkerActions(rows, value, error == null)
        }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = dismiss) { Text(Loc.get("cancel", language)) }
            Button(onClick = { save(value) }, enabled = error == null && value != initial) {
                Text(Loc.get("save", language))
            }
        }
    }
}

@Composable
private fun WorkerActions(rows: TgwsRows, domains: String, valid: Boolean) = with(rows) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(domains)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = {
            try {
                uriHandler.openUri("https://github.com/Flowseal/tg-ws-proxy/blob/main/docs/RU/CfWorker.md")
            } catch (_: IllegalArgumentException) {
                Toast.makeText(context, label("open_error"), Toast.LENGTH_SHORT).show()
            }
        }) { Text(label("worker_deploy")) }
        TextButton(enabled = !checking && valid && domains.isNotEmpty(), onClick = {
            checking = true
            scope.launch {
                try {
                    val ok = withContext(Dispatchers.IO) { checkWorkerResponse(domains.substringBefore(',')) }
                    if (domains == latest) {
                        Toast.makeText(context, label(if (ok) "worker_ok" else "worker_fail"), Toast.LENGTH_LONG).show()
                    }
                } finally {
                    checking = false
                }
            }
        }) {
            if (checking) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(label("worker_check"))
        }
    }
}

private fun generateRandomSecret(): String {
    val bytes = ByteArray(16)
    java.security.SecureRandom().nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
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

package com.perqa.byebox.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amurcanov.tgwsproxy.LogManager

@Composable
fun LogsTab(
    state: MainUiState,
    viewModel: MainScreenViewModel,
    embedMode: Boolean = false
) {
    val context = LocalContext.current
    var source by rememberSaveable { mutableIntStateOf(0) }
    val tgwsLogs by LogManager.logs.collectAsStateWithLifecycle(initialValue = emptyList())
    val telegramLogs = source == 1
    DisposableEffect(telegramLogs) {
        if (telegramLogs) LogManager.startListening()
        onDispose { if (telegramLogs) LogManager.stopListening() }
    }

    val lines = if (!telegramLogs) state.logs else tgwsLogs.map { entry ->
        val base = if (entry.count > 1) "${entry.message} ×${entry.count}" else entry.message
        when {
            entry.isError -> "[ERROR] $base"
            entry.priority == 5 -> "[WARNING] $base"
            entry.priority == 3 -> "[DEBUG] $base"
            else -> base
        }
    }

    LogPanel(state.language, lines, source, { source = it },
        { viewModel.exportLogs(context) }, viewModel::clearLogs, embedMode)
}

@Composable
internal fun LogPanel(
    language: String,
    lines: List<String>,
    source: Int,
    onSourceChange: (Int) -> Unit,
    onExport: () -> Unit,
    onClear: () -> Unit,
    embedMode: Boolean = true
) {
    var query by rememberSaveable { mutableStateOf("") }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val visible = remember(query, lines) {
        if (query.isBlank()) lines else lines.filter { it.contains(query, ignoreCase = true) }
    }
    LaunchedEffect(query, source) { list.scrollToItem(0) }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(Loc.get("logs_clear_confirmation", language)) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; onClear() }) {
                    Text(Loc.get("logs_clear", language), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(Loc.get("cancel_btn", language)) }
            }
        )
    }
    Column(
        Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = if (embedMode) 12.dp else 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SegmentedSelector(
            options = listOf(0 to "VPN", 1 to Loc.get("title_telegram", language)),
            selected = source, onSelected = onSourceChange
        )
        SearchInput(query, { query = it }, Loc.get("search_logs", language), language)
        if (source == 0) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = onExport, enabled = lines.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.IosShare, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(Loc.get("logs_export", language))
                }
                IconButton(onClick = { confirmClear = true }, enabled = lines.isNotEmpty()) {
                    Icon(Icons.Default.DeleteOutline, Loc.get("logs_clear", language))
                }
            }
        }
        val colors = MaterialTheme.colorScheme
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainer), contentAlignment = Alignment.Center) {
            if (visible.isEmpty()) {
                Text(Loc.get(if (query.isBlank()) "logs_empty" else "search_try_again", language),
                    modifier = Modifier.padding(16.dp), color = colors.onSurfaceVariant)
            } else {
                LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(visible, contentType = { "log" }) { log ->
                        val color = when {
                            log.contains("[ERROR]", true) -> colors.error
                            log.contains("[WARNING]", true) -> colors.tertiary
                            log.contains("[INFO]", true) -> colors.primary
                            log.contains("[DEBUG]", true) -> colors.onSurfaceVariant
                            else -> colors.onSurface
                        }
                        Text(log, color = color, style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

package com.perqa.byebox.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONException
import org.json.JSONObject

internal class JsonEditorState(private val initial: String) {
    var text by mutableStateOf(initial)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    val changed get() = text != initial

    fun edit(value: String) {
        if (saving) return
        text = value
        error = null
    }

    fun reset() = edit(initial)

    fun save(persist: (String, (Boolean) -> Unit) -> Unit, onSaved: () -> Unit) {
        if (saving) return
        val raw = text.trim()
        if (raw.isEmpty()) {
            error = "json_editor_empty"
            return
        }
        try {
            JSONObject(raw)
        } catch (_: JSONException) {
            error = "json_editor_invalid"
            return
        }
        saving = true
        error = null
        persist(raw) { accepted ->
            saving = false
            if (accepted) onSaved() else error = "json_editor_rejected"
        }
    }
}

@Composable
fun JsonConfigEditorDialog(
    configId: String,
    configName: String,
    viewModel: MainScreenViewModel,
    language: String = "ru",
    onDismiss: () -> Unit
) {
    val editor = remember(configId) { JsonEditorState(viewModel.getConfigEditorJson(configId).orEmpty()) }
    var confirmExit by remember(configId) { mutableStateOf(false) }
    val requestExit: () -> Unit = {
        if (!editor.saving) {
            if (editor.changed) confirmExit = true else onDismiss()
        }
    }

    Dialog(onDismissRequest = requestExit, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            JsonEditorContent(editor, configName, language, requestExit) {
                editor.save({ raw, result -> viewModel.saveConfigFromJson(configId, raw, result) }, onDismiss)
            }
        }
        if (confirmExit) {
            AlertDialog(
                onDismissRequest = { confirmExit = false },
                title = { Text(Loc.get("unsaved_changes_title", language)) },
                text = { Text(Loc.get("unsaved_changes_msg", language)) },
                confirmButton = {
                    TextButton(onClick = onDismiss) { Text(Loc.get("discard_btn", language)) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmExit = false }) { Text(Loc.get("cancel_btn", language)) }
                }
            )
        }
    }
}

@Composable
internal fun JsonEditorContent(
    editor: JsonEditorState,
    configName: String,
    language: String,
    requestExit: () -> Unit,
    save: () -> Unit
) {
    var confirmReset by remember(editor) { mutableStateOf(false) }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            text = { Text(Loc.get("json_editor_confirm_reset", language)) },
            confirmButton = {
                TextButton(onClick = { editor.reset(); confirmReset = false }) {
                    Text(Loc.get("json_editor_reset", language))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(Loc.get("cancel_btn", language)) }
            }
        )
    }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val title = if (showLeadingIcon()) Loc.get("json_editor_title", language) else "JSON"
        SectionHeader(title, language, requestExit, close = true) {
            IconButton(onClick = { confirmReset = true }, enabled = editor.changed && !editor.saving) {
                Icon(Icons.Default.Restore, Loc.get("json_editor_reset", language))
            }
        }
        Text(configName, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Surface(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            BasicTextField(
                value = editor.text,
                onValueChange = editor::edit,
                readOnly = editor.saving,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurface, fontFamily = FontFamily.Monospace
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxSize().padding(12.dp)
            )
        }
        editor.error?.let {
            Text(Loc.get(it, language), color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = save, enabled = !editor.saving && editor.changed,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(Loc.get("json_editor_save", language))
        }
    }
}

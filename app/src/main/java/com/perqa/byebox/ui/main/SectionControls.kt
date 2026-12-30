package com.perqa.byebox.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// Parent screens already apply system insets. Let long titles grow beyond one line.
@Composable
internal fun SectionHeader(
    title: String,
    language: String,
    onBack: () -> Unit,
    close: Boolean = false,
    action: @Composable RowScope.() -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(if (close) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                Loc.get(if (close) "close_btn" else "back", language))
        }
        Text(title, modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        action()
    }
}

@Composable
internal fun SearchInput(
    query: String,
    onChange: (String) -> Unit,
    hint: String,
    language: String,
    action: (@Composable () -> Unit)? = null
) {
    val container = MaterialTheme.colorScheme.surfaceContainerHighest
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        singleLine = true,
        placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = if (query.isEmpty() && action == null) null else ({
            Row {
                if (query.isNotEmpty()) IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Default.Close, Loc.get("clear_search", language))
                }
                action?.invoke()
            }
        }),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = container,
            unfocusedContainerColor = container
        )
    )
}

// Short choices share a row. At large font sizes give every option its own
// line so the whole label and a full touch target stay available.
@Composable
internal fun <T> SegmentedSelector(
    label: String = "",
    options: List<Pair<T, String>>,
    selected: T,
    onSelected: (T) -> Unit
) {
    if (options.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.labelLarge
    val measure = rememberTextMeasurer()
    val density = LocalDensity.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotBlank()) Text(
            text = label, style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 4.dp)
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val available = (maxWidth - 4.dp * (options.size + 1)) / options.size
            val stack = options.any { (_, title) ->
                val measured = measure.measure(title, textStyle.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                with(density) { measured.size.width.toDp() } + 16.dp > available
            }
            val group = Modifier.fillMaxWidth().selectableGroup()
                .clip(RoundedCornerShape(if (stack) 24.dp else 28.dp))
                .background(colors.surfaceContainerHighest)
                .padding(4.dp)
            val item: @Composable (Pair<T, String>, Modifier) -> Unit = { (value, title), modifier ->
                val active = value == selected
                Box(
                    modifier.clip(RoundedCornerShape(if (stack) 20.dp else 24.dp))
                        .background(if (active) colors.primary else Color.Transparent)
                        .selectable(selected = active, role = Role.RadioButton, onClick = {
                            if (!active) onSelected(value)
                        })
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(title, style = textStyle, textAlign = TextAlign.Center,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) colors.onPrimary else colors.onSurfaceVariant)
                }
            }
            if (stack) {
                Column(group, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { item(it, Modifier.fillMaxWidth()) }
                }
            } else {
                Row(group, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { item(it, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
internal fun SettingsStepperRow(
    title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    top: Boolean, bottom: Boolean, scaleFactor: Float, cornerRoundness: String,
    decreaseLabel: String, increaseLabel: String, canDecrease: Boolean, canIncrease: Boolean,
    onDecrease: () -> Unit, onIncrease: () -> Unit, subtitle: String = ""
) {
    val controls: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(enabled = canDecrease, onClick = onDecrease) {
                Icon(Icons.Default.Remove, decreaseLabel)
            }
            Box(Modifier.widthIn(min = 40.dp), contentAlignment = Alignment.Center) {
                Text(value, style = MaterialTheme.typography.titleMedium)
            }
            FilledTonalIconButton(enabled = canIncrease, onClick = onIncrease) {
                Icon(Icons.Default.Add, increaseLabel)
            }
        }
    }
    SettingsRowSurface(top, bottom, scaleFactor = scaleFactor, cornerRoundness = cornerRoundness) {
        if (showLeadingIcon()) SettingsRowIcon(icon, cornerRoundness = cornerRoundness)
        BoxWithConstraints(Modifier.weight(1f)) {
            if (maxWidth >= 280.dp * LocalDensity.current.fontScale && subtitle.isBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsRowText(title, subtitle, Modifier.weight(1f))
                    controls()
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsRowText(title, subtitle)
                    Box(Modifier.align(Alignment.CenterHorizontally)) { controls() }
                }
            }
        }
    }
}

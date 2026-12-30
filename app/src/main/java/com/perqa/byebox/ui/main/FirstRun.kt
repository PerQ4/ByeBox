package com.perqa.byebox.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal enum class SetupPage { Welcome, Guide, Import, Routing, PerApp, Dns, Appearance, Preset, Tiles }

internal enum class SetupMode(val id: String) {
    Both("both"), Vpn("vpn"), Telegram("tgws");

    val vpn get() = this != Telegram
    val telegram get() = this != Vpn

    fun options() = buildList {
        if (vpn) addAll(listOf(SetupPage.PerApp, SetupPage.Routing, SetupPage.Dns, SetupPage.Preset))
        add(SetupPage.Appearance)
        add(SetupPage.Tiles)
    }
}

@Composable
private fun LanguageMenu(language: String, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val labels = mapOf("system" to Loc.get("onboarding_lbl_auto", language),
        "ru" to "Русский", "en" to "English", "zh" to "简体中文")
    Box {
        TextButton(onClick = { open = true }) {
            Icon(Icons.Default.Language, Loc.get("onboarding_language_title", language))
            if (showLeadingIcon()) {
                Spacer(Modifier.width(6.dp))
                Text(labels[language].orEmpty())
            }
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            labels.forEach { (id, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onChange(id) },
                    leadingIcon = { RadioButton(selected = id == language, onClick = null) })
            }
        }
    }
}

@Composable
private fun WelcomeBanner() {
    val colors = MaterialTheme.colorScheme
    if (!showLeadingIcon()) {
        Text("ByeBox", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            color = colors.primary)
        return
    }
    Box(Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(28.dp))
        .background(colors.primaryContainer)) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawCircle(colors.surface.copy(alpha = 0.6f), h * 0.3f, Offset(w * 0.81f, h * 0.39f))
            val ridge = Path().apply {
                moveTo(0f, h * 0.7f)
                cubicTo(w * 0.35f, h * 0.3f, w * 0.45f, h * 1.35f, w, h * 0.38f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(ridge, colors.primary.copy(alpha = 0.22f))
            val hill = Path().apply {
                moveTo(0f, h * 0.96f)
                cubicTo(w * 0.34f, h * 1.18f, w * 0.62f, h * 0.37f, w, h * 0.79f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(hill, colors.primary.copy(alpha = 0.5f))
            val route = Path().apply {
                moveTo(w * 0.1f, h * 0.78f)
                cubicTo(w * 0.29f, h * 0.82f, w * 0.51f, h * 0.16f, w * 0.57f, h * 0.4f)
                cubicTo(w * 0.61f, h * 0.64f, w * 0.43f, h * 0.56f, w * 0.71f, h * 0.4f)
            }
            drawPath(route, colors.onPrimaryContainer, style = Stroke(1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
            drawCircle(colors.onPrimaryContainer, 4.dp.toPx(), Offset(w * 0.1f, h * 0.78f))
        }
        Text("ByeBox", Modifier.padding(20.dp), style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold, color = colors.onPrimaryContainer)
        Icon(Icons.AutoMirrored.Filled.Send, null, tint = colors.onPrimaryContainer,
            modifier = Modifier.align(Alignment.TopEnd).fillMaxWidth(0.38f).padding(top = 29.dp)
                .height(42.dp).rotate(-24f))
    }
}

@Composable
internal fun WelcomeStep(
    language: String,
    mode: SetupMode,
    onMode: (SetupMode) -> Unit,
    onLanguage: (String) -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                LanguageMenu(language, onLanguage)
                TextButton(onClick = onSkip) { Text(Loc.get("onboarding_skip", language)) }
            }
            Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WelcomeBanner()
                Text(Loc.get("setup_question", language), Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text(Loc.get("setup_change", language), style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant)
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SetupMode.entries.forEach { option ->
                    val active = option == mode
                    val icon = when (option) {
                        SetupMode.Both -> Icons.Default.Layers
                        SetupMode.Vpn -> Icons.Default.VpnKey
                        SetupMode.Telegram -> Icons.AutoMirrored.Filled.Send
                    }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(if (active) colors.primaryContainer else colors.surfaceContainer)
                        .selectable(active, role = Role.RadioButton) { onMode(option) }
                        .padding(horizontal = 16.dp, vertical = if (showLeadingIcon()) 18.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (showLeadingIcon()) Icon(icon, null, tint = if (active) colors.onPrimaryContainer else colors.primary)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(Loc.get("mode_${option.id}", language), style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = if (active) colors.onPrimaryContainer else colors.onSurface)
                            Text(Loc.get("setup_${option.id}", language), style = MaterialTheme.typography.bodyMedium,
                                color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant)
                        }
                        RadioButton(selected = active, onClick = null)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp)) {
            Text(Loc.get("onboarding_next", language), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(10.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
        }
    }
}

@Composable
internal fun SetupGuide(
    language: String,
    mode: SetupMode,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpen: (SetupPage) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        SectionHeader(Loc.get("mode_${mode.id}", language), language, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(Loc.get("setup_ready", language), style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            if (mode.vpn) {
                Column(Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(24.dp))
                    .padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("VPN", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (count > 0) Text(String.format(Loc.get("setup_servers", language), count), color = colors.primary)
                    Text(Loc.get(if (count > 0) "setup_vpn_ready" else "setup_vpn_help", language),
                        color = colors.onSurfaceVariant)
                    FilledTonalButton(onClick = { onOpen(SetupPage.Import) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text(Loc.get("setup_import", language))
                    }
                }
            }
            if (mode.telegram) {
                Column(Modifier.fillMaxWidth().background(colors.secondaryContainer, RoundedCornerShape(24.dp))
                    .padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Telegram", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        color = colors.onSecondaryContainer)
                    Text(Loc.get("setup_telegram_help", language), color = colors.onSecondaryContainer)
                }
            }
            TextButton(onClick = onToggle, modifier = Modifier.fillMaxWidth()) {
                Text(Loc.get("setup_extra", language), Modifier.weight(1f))
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
            }
            if (expanded) {
                val options = mode.options()
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    options.forEachIndexed { index, option ->
                        val key = when (option) {
                            SetupPage.PerApp -> "onboarding_perapp_title"
                            SetupPage.Routing -> "onboarding_routing_title"
                            SetupPage.Dns -> "onboarding_dns_title"
                            SetupPage.Preset -> "quick_switch_profiles"
                            SetupPage.Appearance -> "onboarding_appearance_title"
                            SetupPage.Tiles -> "tiles_title"
                            else -> error("Unexpected setup option")
                        }
                        SettingsRowSurface(top = index == 0, bottom = index == options.lastIndex,
                            onClick = { onOpen(option) }) {
                            Text(Loc.get(key, language), Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        }
                    }
                }
            }
        }
        Button(onClick = onFinish, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp)) {
            Text(Loc.get("setup_open", language), style = MaterialTheme.typography.titleMedium)
        }
    }
}

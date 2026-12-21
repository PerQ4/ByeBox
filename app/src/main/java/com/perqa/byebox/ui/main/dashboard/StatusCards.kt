package com.perqa.byebox.ui.main.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.perqa.byebox.data.ProxyConfig
import com.perqa.byebox.theme.ByeBoxShapes
import com.perqa.byebox.theme.LocalByeBoxMotion
import com.perqa.byebox.ui.main.ConnectionStatus
import com.perqa.byebox.ui.main.LiveTraffic
import com.perqa.byebox.ui.main.Loc
import com.v2ray.ang.util.Utils

@Composable
internal fun ConnectionPanel(
    title: String,
    subtitle: String,
    status: ConnectionStatus,
    language: String,
    expressive: Boolean,
    pulse: Boolean,
    traffic: LiveTraffic? = null,
    onToggle: () -> Unit
) {
    val connected = status == ConnectionStatus.CONNECTED
    val scheme = MaterialTheme.colorScheme
    val motion = LocalByeBoxMotion.current
    val background by animateColorAsState(
        if (connected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        motion.effectsDefault(), label = "connectionSurface"
    )
    val ink = if (connected) scheme.onPrimaryContainer else scheme.onSurface
    Surface(color = background, contentColor = ink, shape = ByeBoxShapes.card(expressive)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(
                    shape = CircleShape,
                    color = if (connected) scheme.primary else scheme.surface,
                    contentColor = if (connected) scheme.onPrimary else scheme.primary
                ) {
                    Icon(
                        when {
                            traffic == null -> Icons.AutoMirrored.Filled.Send
                            connected -> Icons.Default.VerifiedUser
                            else -> Icons.Default.Shield
                        },
                        null, Modifier.padding(12.dp).size(28.dp)
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                        color = if (connected) ink else scheme.onSurfaceVariant)
                }
            }
            if (connected && traffic != null) {
                HorizontalDivider(color = ink.copy(alpha = 0.18f))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Rate(Icons.Default.ArrowDownward, Loc.get("download", language), traffic.downloadSpeed,
                        traffic.sessionDownload, Modifier.widthIn(min = 124.dp).weight(1f))
                    Rate(Icons.Default.ArrowUpward, Loc.get("upload", language), traffic.uploadSpeed,
                        traffic.sessionUpload, Modifier.widthIn(min = 124.dp).weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Schedule, null, Modifier.size(18.dp))
                    Text(Loc.get("session_label", language), style = MaterialTheme.typography.labelLarge)
                    Text(traffic.sessionDuration, style = MaterialTheme.typography.labelLarge)
                }
            }
            ConnectionButton(status, pulse, language, onClick = onToggle)
        }
    }
}

@Composable
private fun Rate(icon: ImageVector, label: String, speed: String, total: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
        Text(speed, style = MaterialTheme.typography.titleLarge)
        if (total.isNotBlank()) Text(total, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun CockpitServerCard(
    activeConfig: ProxyConfig,
    onPingRefresh: () -> Unit,
    onNavigateToProxy: () -> Unit,
    language: String = "ru"
) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onNavigateToProxy, shape = CircleShape,
        color = colors.surfaceContainer) {
        ActionCardLayout(
            details = {
                if (activeConfig.countryFlag.isNotBlank()) {
                    Text(activeConfig.countryFlag, style = MaterialTheme.typography.headlineSmall)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(activeConfig.name, style = MaterialTheme.typography.titleMedium, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    Text("${activeConfig.protocol} · ${Utils.maskServerAddress(activeConfig.address)}:${activeConfig.port}",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            },
            actions = {
                FilledTonalButton(onClick = onPingRefresh, contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Refresh, Loc.get("ping_cd", language), Modifier.size(18.dp))
                    activeConfig.ping?.let {
                        Spacer(Modifier.width(4.dp))
                        Text("$it ms")
                    }
                }
            }
        )
    }
}

@Composable
internal fun ActionCardLayout(
    details: @Composable RowScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        val stacked = maxWidth < 326.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp), content = details)
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, content = actions)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                details()
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
            }
        }
    }
}

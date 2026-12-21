package com.perqa.byebox.ui.main.dashboard

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.perqa.byebox.ui.main.ConnectionStatus
import com.perqa.byebox.ui.main.Loc
import com.perqa.byebox.ui.main.rememberTactileFeedback

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConnectionButton(
    status: ConnectionStatus,
    pulseEnabled: Boolean = true,
    language: String = "ru",
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val haptic = rememberTactileFeedback()
    val connected = status == ConnectionStatus.CONNECTED
    val busy = status == ConnectionStatus.CONNECTING || status == ConnectionStatus.RECONNECTING
    val label = when {
        busy -> "cancel_btn"
        connected -> "disconnect_action"
        else -> "connect_action"
    }
    Button(
        onClick = { haptic(); onClick() },
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp),
        shapes = ButtonDefaults.shapes(
            shape = if (connected) RoundedCornerShape(20.dp) else CircleShape,
            pressedShape = RoundedCornerShape(12.dp)
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(24.dp), color = LocalContentColor.current, strokeWidth = 3.dp)
        } else {
            val pulse = if (connected && pulseEnabled) {
                val alpha by rememberInfiniteTransition(label = "connected").animateFloat(
                    1f, 0.68f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse),
                    label = "power"
                )
                Modifier.graphicsLayer { this.alpha = alpha }
            } else Modifier
            Icon(Icons.Default.PowerSettingsNew, null, pulse.size(26.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(Loc.get(label, language), style = MaterialTheme.typography.titleLarge)
    }
}

package com.perqa.byebox.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.perqa.byebox.BuildConfig
import com.perqa.byebox.core.UpdateDownloadState
import com.perqa.byebox.core.UpdateInfo

/**
 * Выезжающая снизу шторка обновления — в том же духе, что меню настроек
 * конфига/подписки: полупрозрачный фон, drag handle и три действия.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateAvailableSheet(
    info: UpdateInfo,
    downloadState: UpdateDownloadState,
    language: String,
    onInstall: () -> Unit,
    onCancelDownload: () -> Unit,
    onSkip: () -> Unit,
    onDontShowAgain: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = { PlainDragHandle() }
    ) {
        UpdateContent(info.latestVersion, info.releaseNotes, downloadState, language, onInstall,
            onCancelDownload, onSkip, onDontShowAgain)
    }
}

@Composable
internal fun UpdateContent(
    latestVersion: String,
    releaseNotes: String,
    downloadState: UpdateDownloadState,
    language: String,
    onInstall: () -> Unit,
    onCancelDownload: () -> Unit,
    onSkip: () -> Unit,
    onDontShowAgain: () -> Unit
) {
    val version = String.format(
        Loc.get("update_current_version", language),
        BuildConfig.VERSION_NAME
    )
    val build = String.format(
        Loc.get("update_build", language),
        BuildConfig.BUILD_DATE,
        BuildConfig.BUILD_NUMBER.toString()
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = String.format(
                        Loc.get("update_available", language),
                        latestVersion
                    ),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$version · $build",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (releaseNotes.isNotBlank()) {
            // Заметки релиза приходят в Markdown — рендерим заголовки,
            // списки, ссылки и код, а не показываем сырые «##».
            MarkdownText(
                text = releaseNotes,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
            )
        }

        when (downloadState) {
            is UpdateDownloadState.Downloading -> {
                LinearProgressIndicator(
                    progress = { downloadState.percent / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format(
                            Loc.get("update_downloading", language),
                            downloadState.percent
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onCancelDownload) {
                        Text(Loc.get("update_cancel", language))
                    }
                }
            }

            is UpdateDownloadState.Verifying -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = Loc.get("update_verifying", language),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            is UpdateDownloadState.Error -> {
                Text(
                    text = Loc.get("update_download_failed", language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                InstallButton(language = language, onClick = onInstall)
            }

            UpdateDownloadState.Idle -> {
                InstallButton(language = language, onClick = onInstall)
            }
        }

        Column(Modifier.fillMaxWidth()) {
            TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
                Text(Loc.get("update_skip", language))
            }
            TextButton(onClick = onDontShowAgain, modifier = Modifier.fillMaxWidth()) {
                Text(Loc.get("update_dont_show", language))
            }
        }
    }
}

@Composable
private fun InstallButton(language: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        // Кнопка-стадион: торцы — идеальные полукруги.
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Text(
            text = Loc.get("update_install", language),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

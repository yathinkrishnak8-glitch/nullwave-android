package dev.nullwave.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.nullwave.app.data.download.DownloadStatus
import dev.nullwave.app.data.download.ModelDownloadManager
import dev.nullwave.app.data.download.ModelDownloadState
import dev.nullwave.app.data.model.ModelCatalog
import dev.nullwave.app.data.model.ModelKind
import dev.nullwave.app.data.model.ModelSpec
import dev.nullwave.app.data.prefs.AppSettings
import dev.nullwave.app.ui.theme.NullwaveColors

@Composable
fun SettingsAndModelsScreen(
    settings: AppSettings,
    downloadStates: Map<String, ModelDownloadState>,
    isOnline: Boolean,
    initiallyExpandAdvanced: Boolean,
    onSetVisualizer: (Boolean) -> Unit,
    onSetAutoRead: (Boolean) -> Unit,
    onSelectVoiceModelWeight: (String) -> Unit,
    onSetNoRepack: (Boolean) -> Unit,
    onSetCpuThreads: (Int) -> Unit,
    onSetContextLength: (Int) -> Unit,
    onSetMaxTokens: (Int) -> Unit,
    onDownload: (String) -> Unit,
    onPause: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
    onExportModel: (modelId: String, deleteAfter: Boolean) -> Unit,
    onImportModel: (modelId: String) -> Unit,
    onClose: () -> Unit
) {
    var advancedExpanded by remember(initiallyExpandAdvanced) {
        mutableStateOf(initiallyExpandAdvanced)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = NullwaveColors.SheetBackdrop,
        contentColor = NullwaveColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close settings",
                        tint = NullwaveColors.TextPrimary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Settings & Models",
                    style = MaterialTheme.typography.titleLarge,
                    color = NullwaveColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!isOnline) {
                    Surface(
                        color = NullwaveColors.WarningAmber.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = NullwaveColors.WarningAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Offline mode — chat runs locally once models are downloaded.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NullwaveColors.WarningAmber
                            )
                        }
                    }
                }

                // General Settings Card
                Surface(
                    color = NullwaveColors.CardDeep,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("General", style = MaterialTheme.typography.titleSmall, color = NullwaveColors.TextPrimary)
                        Spacer(Modifier.height(10.dp))
                        SettingSwitchRow(
                            title = "Multi-harmonic visualizer",
                            subtitle = "Reactive AMOLED wave behind active chat",
                            checked = settings.showVisualizer,
                            onCheckedChange = onSetVisualizer
                        )
                        HorizontalDivider(
                            color = NullwaveColors.Hairline,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        SettingSwitchRow(
                            title = "Auto-voice on replies",
                            subtitle = "Speak replies automatically (toggle anytime near Send)",
                            checked = settings.autoReadReplies,
                            onCheckedChange = onSetAutoRead
                        )
                    }
                }

                // Advanced Section (Models, Audio Weights & Engine Controls)
                Surface(
                    color = NullwaveColors.CardDeep,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { advancedExpanded = !advancedExpanded }
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Models & Audio Weights",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NullwaveColors.TextPrimary
                                )
                                Text(
                                    "LFM2.5 chat + adjustable Pocket TTS 18M / 100M weights",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NullwaveColors.TextSecondary
                                )
                            }
                            Icon(
                                imageVector = if (advancedExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Toggle Advanced",
                                tint = NullwaveColors.TextPrimary
                            )
                        }

                        AnimatedVisibility(visible = advancedExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HorizontalDivider(color = NullwaveColors.Hairline)

                                Text(
                                    text = "DEFAULT CHAT MODEL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NullwaveColors.TextMuted
                                )

                                ModelCard(
                                    spec = ModelCatalog.defaultChatModel,
                                    state = downloadStates[ModelCatalog.defaultChatModel.id] ?: ModelDownloadState(
                                        modelId = ModelCatalog.defaultChatModel.id,
                                        totalBytes = ModelCatalog.defaultChatModel.totalSizeBytes
                                    ),
                                    isActiveSelection = true,
                                    isOnline = isOnline,
                                    onSelectActive = {},
                                    onDownload = { onDownload(ModelCatalog.defaultChatModel.id) },
                                    onPause = { onPause(ModelCatalog.defaultChatModel.id) },
                                    onRetry = { onRetry(ModelCatalog.defaultChatModel.id) },
                                    onDelete = { onDelete(ModelCatalog.defaultChatModel.id) },
                                    onExport = { deleteAfter -> onExportModel(ModelCatalog.defaultChatModel.id, deleteAfter) },
                                    onImport = { onImportModel(ModelCatalog.defaultChatModel.id) }
                                )

                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "AUDIO MODEL WEIGHTS (ADJUSTABLE 18M / 100M)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NullwaveColors.TextMuted
                                )

                                ModelCatalog.downloadableVoiceModels.forEach { spec ->
                                    ModelCard(
                                        spec = spec,
                                        state = downloadStates[spec.id] ?: ModelDownloadState(
                                            modelId = spec.id,
                                            totalBytes = spec.totalSizeBytes
                                        ),
                                        isActiveSelection = settings.activeVoiceModelId == spec.id,
                                        isOnline = isOnline,
                                        onSelectActive = { onSelectVoiceModelWeight(spec.id) },
                                        onDownload = { onDownload(spec.id) },
                                        onPause = { onPause(spec.id) },
                                        onRetry = { onRetry(spec.id) },
                                        onDelete = { onDelete(spec.id) },
                                        onExport = { deleteAfter -> onExportModel(spec.id, deleteAfter) },
                                        onImport = { onImportModel(spec.id) }
                                    )
                                }

                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "EXPERIMENTAL CHAT MODELS (DOWNLOAD DISABLED)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NullwaveColors.TextMuted
                                )

                                ModelCatalog.experimentalModels.forEach { spec ->
                                    ModelCard(
                                        spec = spec,
                                        state = ModelDownloadState(modelId = spec.id),
                                        isActiveSelection = false,
                                        isOnline = isOnline,
                                        onSelectActive = {},
                                        onDownload = {},
                                        onPause = {},
                                        onRetry = {},
                                        onDelete = {},
                                        onExport = {},
                                        onImport = {}
                                    )
                                }

                                HorizontalDivider(color = NullwaveColors.Hairline)
                                Text(
                                    text = "ENGINE PARAMETERS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NullwaveColors.TextMuted
                                )

                                SettingSwitchRow(
                                    title = "RAM saver (--no-repack)",
                                    subtitle = "Avoids extra CPU weight repack copy (~450 MB saved)",
                                    checked = settings.noRepackRamSaver,
                                    onCheckedChange = onSetNoRepack
                                )

                                Text(
                                    text = "CPU Threads: ${settings.cpuThreads}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NullwaveColors.TextSecondary
                                )
                                Slider(
                                    value = settings.cpuThreads.toFloat(),
                                    onValueChange = { onSetCpuThreads(it.toInt()) },
                                    valueRange = 1f..6f,
                                    steps = 4
                                )

                                Text(
                                    text = "Context Window: ${settings.contextLength} tokens",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NullwaveColors.TextSecondary
                                )
                                Slider(
                                    value = settings.contextLength.toFloat(),
                                    onValueChange = { onSetContextLength((it.toInt() / 512) * 512) },
                                    valueRange = 1024f..4096f,
                                    steps = 5
                                )

                                Text(
                                    text = "Max Reply Length: ${settings.maxTokens} tokens",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NullwaveColors.TextSecondary
                                )
                                Slider(
                                    value = settings.maxTokens.toFloat(),
                                    onValueChange = { onSetMaxTokens((it.toInt() / 64) * 64) },
                                    valueRange = 128f..1024f,
                                    steps = 13
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelCard(
    spec: ModelSpec,
    state: ModelDownloadState,
    isActiveSelection: Boolean,
    isOnline: Boolean,
    onSelectActive: () -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onExport: (deleteAfter: Boolean) -> Unit,
    onImport: () -> Unit
) {
    Surface(
        color = NullwaveColors.SurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(spec.displayName, style = MaterialTheme.typography.titleSmall, color = NullwaveColors.TextPrimary)
                    Text(
                        text = if (spec.isExperimental) {
                            "Experimental · ~${spec.ramEstimateMb} MB RAM"
                        } else {
                            "${spec.versionTag} · ${ModelDownloadManager.formatBytes(spec.totalSizeBytes)} · ~${spec.ramEstimateMb} MB RAM"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (spec.isExperimental) NullwaveColors.WarningAmber else NullwaveColors.TextSecondary
                    )
                }
                if (spec.kind == ModelKind.VOICE_TTS && isActiveSelection) {
                    Surface(
                        color = NullwaveColors.AccentIndigoContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "ACTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = NullwaveColors.AccentIndigo,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (state.status == DownloadStatus.INSTALLED) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Installed and verified",
                        tint = NullwaveColors.SuccessGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = spec.summary,
                style = MaterialTheme.typography.bodySmall,
                color = NullwaveColors.TextSecondary
            )

            if (spec.isExperimental) {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Experimental · Download disabled")
                }
                return@Column
            }

            if (state.status == DownloadStatus.DOWNLOADING ||
                state.status == DownloadStatus.PAUSED ||
                state.status == DownloadStatus.VERIFYING
            ) {
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth()
                )
                val statusLabel = when (state.status) {
                    DownloadStatus.VERIFYING -> "Verifying SHA-256 checksum..."
                    DownloadStatus.PAUSED -> "Paused · ${ModelDownloadManager.formatBytes(state.downloadedBytes)} / ${ModelDownloadManager.formatBytes(state.totalBytes)}"
                    else -> "${(state.progress * 100).toInt()}% · ${ModelDownloadManager.formatBytes(state.downloadedBytes)} / ${ModelDownloadManager.formatBytes(state.totalBytes)}"
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = NullwaveColors.AccentIndigo
                )
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = NullwaveColors.ErrorRed
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (spec.kind == ModelKind.VOICE_TTS && !isActiveSelection) {
                    OutlinedButton(
                        onClick = onSelectActive,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Use ${spec.shortLabel}")
                    }
                }

                when (state.status) {
                    DownloadStatus.IDLE -> {
                        Button(
                            onClick = onDownload,
                            enabled = isOnline,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isOnline) "Download" else "Offline")
                        }
                        OutlinedButton(
                            onClick = onImport,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import")
                        }
                    }

                    DownloadStatus.DOWNLOADING -> {
                        OutlinedButton(
                            onClick = onPause,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pause")
                        }
                    }

                    DownloadStatus.PAUSED -> {
                        Button(
                            onClick = onDownload,
                            enabled = isOnline,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Resume")
                        }
                        OutlinedButton(
                            onClick = onDelete,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }

                    DownloadStatus.VERIFYING -> {
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Verifying...")
                        }
                    }

                    DownloadStatus.INSTALLED -> {
                        OutlinedButton(
                            onClick = { onExport(false) },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = { onExport(true) },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Move out")
                        }
                        OutlinedButton(
                            onClick = onDelete,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NullwaveColors.ErrorRed)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }

                    DownloadStatus.ERROR -> {
                        Button(
                            onClick = onRetry,
                            enabled = isOnline,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                        OutlinedButton(
                            onClick = onImport,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Import")
                        }
                        OutlinedButton(
                            onClick = onDelete,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = NullwaveColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NullwaveColors.TextSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

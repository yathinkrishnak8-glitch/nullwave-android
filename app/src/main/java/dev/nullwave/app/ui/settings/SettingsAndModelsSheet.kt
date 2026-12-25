package dev.nullwave.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nullwave.app.data.download.DownloadStatus
import dev.nullwave.app.data.download.ModelDownloadManager
import dev.nullwave.app.data.download.ModelDownloadState
import dev.nullwave.app.data.model.ModelCatalog
import dev.nullwave.app.data.model.ModelKind
import dev.nullwave.app.data.model.ModelSpec
import dev.nullwave.app.data.prefs.AppSettings
import dev.nullwave.app.ui.theme.NullwaveColors

@OptIn(ExperimentalLayoutApi::class)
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
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var modelsExpanded by remember(initiallyExpandAdvanced) {
        mutableStateOf(initiallyExpandAdvanced)
    }
    var experimentalExpanded by remember { mutableStateOf(false) }

    val defaultChatState = downloadStates[ModelCatalog.defaultChatModel.id] ?: ModelDownloadState(
        modelId = ModelCatalog.defaultChatModel.id,
        totalBytes = ModelCatalog.defaultChatModel.totalSizeBytes
    )
    val activeVoiceSpec = remember(settings.activeVoiceModelId) {
        ModelCatalog.downloadableVoiceModels.firstOrNull { it.id == settings.activeVoiceModelId }
            ?: ModelCatalog.downloadableVoiceModels.firstOrNull()
    }
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier.fillMaxSize(),
        color = NullwaveColors.SheetBackdrop,
        contentColor = NullwaveColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close settings",
                        tint = NullwaveColors.TextPrimary
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Settings & Models",
                        style = MaterialTheme.typography.titleLarge,
                        color = NullwaveColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "On-device LLM, audio weights & tuning",
                        style = MaterialTheme.typography.bodySmall,
                        color = NullwaveColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = NullwaveColors.Hairline)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Status summary strip
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatusPill(
                        label = if (defaultChatState.status == DownloadStatus.INSTALLED) {
                            "Chat model ready"
                        } else {
                            "Chat model missing"
                        },
                        dotColor = if (defaultChatState.status == DownloadStatus.INSTALLED) {
                            NullwaveColors.SuccessGreen
                        } else {
                            NullwaveColors.WarningAmber
                        }
                    )
                    if (activeVoiceSpec != null) {
                        StatusPill(
                            label = "Voice: ${activeVoiceSpec.shortLabel}",
                            dotColor = NullwaveColors.AccentIndigo
                        )
                    }
                    StatusPill(
                        label = if (settings.noRepackRamSaver) "RAM saver on" else "Full speed",
                        dotColor = NullwaveColors.AccentCyan
                    )
                }

                if (!isOnline) {
                    Surface(
                        color = NullwaveColors.WarningAmber.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, NullwaveColors.WarningAmber.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = NullwaveColors.WarningAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Offline mode — chat runs locally once models are installed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NullwaveColors.WarningAmber
                            )
                        }
                    }
                }

                // General Experience
                SettingsSectionCard(
                    title = "Experience",
                    icon = Icons.Rounded.AutoAwesome,
                    iconTint = NullwaveColors.AccentIndigo
                ) {
                    SettingSwitchRow(
                        title = "Multi-harmonic visualizer",
                        subtitle = "Reactive AMOLED wave behind active chat",
                        icon = Icons.Rounded.GraphicEq,
                        checked = settings.showVisualizer,
                        onCheckedChange = onSetVisualizer
                    )
                    HorizontalDivider(
                        color = NullwaveColors.Hairline,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    SettingSwitchRow(
                        title = "Auto-voice on replies",
                        subtitle = "Speak replies automatically (toggle anytime beside Send)",
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        checked = settings.autoReadReplies,
                        onCheckedChange = onSetAutoRead
                    )
                }

                // Models & Audio Weights
                Surface(
                    color = NullwaveColors.CardDeep,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, NullwaveColors.Hairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { modelsExpanded = !modelsExpanded }
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = Icons.Rounded.Memory,
                                tint = NullwaveColors.AccentViolet
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Models & Audio Weights",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NullwaveColors.TextPrimary
                                )
                                Text(
                                    text = "LFM2.5 chat & Pocket TTS 18M / 100M",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NullwaveColors.TextSecondary
                                )
                            }
                            Icon(
                                imageVector = if (modelsExpanded) {
                                    Icons.Rounded.KeyboardArrowUp
                                } else {
                                    Icons.Rounded.KeyboardArrowDown
                                },
                                contentDescription = if (modelsExpanded) "Collapse models" else "Expand models",
                                tint = NullwaveColors.TextSecondary
                            )
                        }

                        AnimatedVisibility(
                            visible = modelsExpanded,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HorizontalDivider(color = NullwaveColors.Hairline)

                                SectionEyebrow("DEFAULT CHAT MODEL")

                                ModelCard(
                                    spec = ModelCatalog.defaultChatModel,
                                    state = defaultChatState,
                                    isActiveSelection = true,
                                    isOnline = isOnline,
                                    onSelectActive = {},
                                    onDownload = { onDownload(ModelCatalog.defaultChatModel.id) },
                                    onPause = { onPause(ModelCatalog.defaultChatModel.id) },
                                    onRetry = { onRetry(ModelCatalog.defaultChatModel.id) },
                                    onDelete = { onDelete(ModelCatalog.defaultChatModel.id) },
                                    onExport = { deleteAfter ->
                                        onExportModel(ModelCatalog.defaultChatModel.id, deleteAfter)
                                    },
                                    onImport = { onImportModel(ModelCatalog.defaultChatModel.id) }
                                )

                                Spacer(Modifier.height(2.dp))
                                SectionEyebrow("VOICE WEIGHTS (18M / 100M)")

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

                                // Collapsible Experimental section to reduce visual clutter
                                Surface(
                                    color = NullwaveColors.SurfaceCard,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(role = Role.Button) {
                                                    experimentalExpanded = !experimentalExpanded
                                                }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Science,
                                                contentDescription = null,
                                                tint = NullwaveColors.WarningAmber,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Experimental models (${ModelCatalog.experimentalModels.size})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = NullwaveColors.TextSecondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = if (experimentalExpanded) {
                                                    Icons.Rounded.KeyboardArrowUp
                                                } else {
                                                    Icons.Rounded.KeyboardArrowDown
                                                },
                                                contentDescription = null,
                                                tint = NullwaveColors.TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        AnimatedVisibility(visible = experimentalExpanded) {
                                            Column(
                                                modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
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
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Engine Tuning (always cleanly accessible in its own card)
                SettingsSectionCard(
                    title = "Engine Tuning",
                    icon = Icons.Rounded.Tune,
                    iconTint = NullwaveColors.AccentCyan
                ) {
                    SettingSwitchRow(
                        title = "RAM saver (--no-repack)",
                        subtitle = "Avoids extra CPU weight repack copy (~450 MB saved)",
                        icon = Icons.Rounded.Speed,
                        checked = settings.noRepackRamSaver,
                        onCheckedChange = onSetNoRepack
                    )

                    HorizontalDivider(
                        color = NullwaveColors.Hairline,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    ParameterSliderRow(
                        label = "CPU Threads",
                        valueText = "${settings.cpuThreads}",
                        minLabel = "1",
                        maxLabel = "6",
                        value = settings.cpuThreads.toFloat(),
                        valueRange = 1f..6f,
                        steps = 4,
                        onValueChange = { onSetCpuThreads(it.toInt()) }
                    )

                    Spacer(Modifier.height(10.dp))

                    ParameterSliderRow(
                        label = "Context Window",
                        valueText = "${settings.contextLength} tok",
                        minLabel = "1024",
                        maxLabel = "4096",
                        value = settings.contextLength.toFloat(),
                        valueRange = 1024f..4096f,
                        steps = 5,
                        onValueChange = { onSetContextLength((it.toInt() / 512) * 512) }
                    )

                    Spacer(Modifier.height(10.dp))

                    ParameterSliderRow(
                        label = "Max Reply Length",
                        valueText = "${settings.maxTokens} tok",
                        minLabel = "128",
                        maxLabel = "1024",
                        value = settings.maxTokens.toFloat(),
                        valueRange = 128f..1024f,
                        steps = 13,
                        onValueChange = { onSetMaxTokens((it.toInt() / 64) * 64) }
                    )
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = NullwaveColors.CardDeep,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, NullwaveColors.Hairline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon = icon, tint = iconTint)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = NullwaveColors.TextPrimary
                )
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun IconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun StatusPill(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = NullwaveColors.CardDeep,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, NullwaveColors.Hairline),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = NullwaveColors.TextSecondary
            )
        }
    }
}

@Composable
private fun SectionEyebrow(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = NullwaveColors.TextMuted,
        modifier = modifier.padding(top = 2.dp)
    )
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
    onImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isHighlighted = state.status == DownloadStatus.INSTALLED &&
        (spec.kind != ModelKind.VOICE_TTS || isActiveSelection)

    Surface(
        color = NullwaveColors.SurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = if (isHighlighted) {
            BorderStroke(1.dp, NullwaveColors.AccentIndigo.copy(alpha = 0.35f))
        } else {
            BorderStroke(1.dp, NullwaveColors.Hairline)
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = spec.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = NullwaveColors.TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (spec.isExperimental) {
                            MetaChip("Experimental", NullwaveColors.WarningAmber)
                            MetaChip("~${spec.ramEstimateMb} MB RAM", NullwaveColors.TextSecondary)
                        } else {
                            MetaChip(spec.versionTag, NullwaveColors.TextSecondary)
                            MetaChip(ModelDownloadManager.formatBytes(spec.totalSizeBytes), NullwaveColors.TextSecondary)
                            MetaChip("~${spec.ramEstimateMb} MB RAM", NullwaveColors.TextSecondary)
                        }
                    }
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (state.status == DownloadStatus.INSTALLED) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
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
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Download disabled")
                }
                return@Column
            }

            if (state.status == DownloadStatus.DOWNLOADING ||
                state.status == DownloadStatus.PAUSED ||
                state.status == DownloadStatus.VERIFYING
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { state.progress },
                        color = NullwaveColors.AccentIndigo,
                        trackColor = NullwaveColors.SurfaceCard,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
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
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Use ${spec.shortLabel}")
                    }
                }

                when (state.status) {
                    DownloadStatus.IDLE -> {
                        Button(
                            onClick = onDownload,
                            enabled = isOnline,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NullwaveColors.AccentIndigo,
                                contentColor = NullwaveColors.AmoledBlack
                            )
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isOnline) "Download" else "Offline")
                        }
                        OutlinedButton(
                            onClick = onImport,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import")
                        }
                    }

                    DownloadStatus.DOWNLOADING -> {
                        OutlinedButton(
                            onClick = onPause,
                            shape = RoundedCornerShape(12.dp)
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
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NullwaveColors.AccentIndigo,
                                contentColor = NullwaveColors.AmoledBlack
                            )
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Resume")
                        }
                        OutlinedButton(
                            onClick = onDelete,
                            shape = RoundedCornerShape(12.dp)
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
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Verifying...")
                        }
                    }

                    DownloadStatus.INSTALLED -> {
                        OutlinedButton(
                            onClick = { onExport(false) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = { onExport(true) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Move out")
                        }
                        OutlinedButton(
                            onClick = onDelete,
                            shape = RoundedCornerShape(12.dp),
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
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NullwaveColors.AccentIndigo,
                                contentColor = NullwaveColors.AmoledBlack
                            )
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                        OutlinedButton(
                            onClick = onImport,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Import")
                        }
                        OutlinedButton(
                            onClick = onDelete,
                            shape = RoundedCornerShape(12.dp)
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
private fun MetaChip(
    text: String,
    color: Color
) {
    Surface(
        color = NullwaveColors.SurfaceCard,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ParameterSliderRow(
    label: String,
    valueText: String,
    minLabel: String,
    maxLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = NullwaveColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = NullwaveColors.AccentIndigoContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium,
                    color = NullwaveColors.AccentIndigo,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = NullwaveColors.AccentIndigo,
                activeTrackColor = NullwaveColors.AccentIndigo,
                inactiveTrackColor = NullwaveColors.SurfaceElevated
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(minLabel, style = MaterialTheme.typography.labelSmall, color = NullwaveColors.TextMuted)
            Text(maxLabel, style = MaterialTheme.typography.labelSmall, color = NullwaveColors.TextMuted)
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NullwaveColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = NullwaveColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = NullwaveColors.TextSecondary
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NullwaveColors.AmoledBlack,
                checkedTrackColor = NullwaveColors.AccentIndigo,
                uncheckedThumbColor = NullwaveColors.TextSecondary,
                uncheckedTrackColor = NullwaveColors.SurfaceElevated,
                uncheckedBorderColor = NullwaveColors.BorderSubtle
            )
        )
    }
}

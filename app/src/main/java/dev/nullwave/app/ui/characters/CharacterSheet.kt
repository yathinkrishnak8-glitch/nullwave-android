package dev.nullwave.app.ui.characters

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nullwave.app.data.db.CharacterEntity
import dev.nullwave.app.data.download.DownloadStatus
import dev.nullwave.app.data.download.ModelDownloadState
import dev.nullwave.app.data.model.ModelCatalog
import dev.nullwave.app.data.model.PocketVoicePresets
import dev.nullwave.app.ui.theme.NullwaveColors
import dev.nullwave.app.ui.theme.parseHexColor
import java.io.File

@Composable
fun CharacterControlSheet(
    characters: List<CharacterEntity>,
    activeCharacter: CharacterEntity?,
    downloadStates: Map<String, ModelDownloadState>,
    activeVoiceModelId: String,
    isSpeaking: Boolean,
    onSelectCharacter: (CharacterEntity) -> Unit,
    onEditCharacter: (CharacterEntity) -> Unit,
    onCreateCharacter: () -> Unit,
    onImportJson: () -> Unit,
    onExportAllJson: () -> Unit,
    onPreviewActiveVoice: (CharacterEntity) -> Unit,
    onStopVoice: () -> Unit,
    onOpenVoiceLibrary: () -> Unit,
    onOpenSettings: (openAdvanced: Boolean) -> Unit,
    onClose: () -> Unit
) {
    var expanded by remember { mutableStateOf(true) }
    val chatModelInstalled = downloadStates[ModelCatalog.DEFAULT_CHAT_MODEL_ID]?.status == DownloadStatus.INSTALLED
    val activeWeightLabel = ModelCatalog.findById(activeVoiceModelId)?.shortLabel ?: "18M"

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NULLWAVE",
                    style = MaterialTheme.typography.labelMedium,
                    color = NullwaveColors.TextMuted,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                )
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close sheet",
                        tint = NullwaveColors.TextPrimary
                    )
                }
            }

            // Gemini-style Inverted Deep Hero Card (#0B0C0E on #151619)
            Surface(
                color = NullwaveColors.CardDeep,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (activeCharacter != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = !expanded }
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                CharacterAvatarBadge(
                                    initials = activeCharacter.avatarInitials,
                                    accentHex = activeCharacter.accentColorHex,
                                    avatarImagePath = activeCharacter.avatarImagePath,
                                    sizeDp = 56,
                                    showGradientRing = true
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(NullwaveColors.SurfaceElevated)
                                        .clickable { onEditCharacter(activeCharacter) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Edit active character",
                                        modifier = Modifier.size(13.dp),
                                        tint = NullwaveColors.TextPrimary
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeCharacter.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = NullwaveColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeCharacter.tagline.ifBlank { "Custom profile" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NullwaveColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    color = NullwaveColors.AccentIndigoContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = if (!activeCharacter.customVoicePath.isNullOrBlank()) {
                                            "Voice · ${activeCharacter.customVoiceName ?: "Custom"}"
                                        } else {
                                            "${PocketVoicePresets.labelFor(activeCharacter.voicePresetId).substringBefore(" (")} · $activeWeightLabel"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NullwaveColors.AccentIndigo,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Surface(
                                color = NullwaveColors.SurfaceElevated,
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Toggle character list",
                                        tint = NullwaveColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = expanded) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = NullwaveColors.Hairline)
                            characters.filter { it.id != activeCharacter?.id }.forEach { char ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectCharacter(char)
                                            onClose()
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CharacterAvatarBadge(
                                        initials = char.avatarInitials,
                                        accentHex = char.accentColorHex,
                                        avatarImagePath = char.avatarImagePath,
                                        sizeDp = 38
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = char.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = NullwaveColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = char.tagline.ifBlank { "Custom profile" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NullwaveColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onEditCharacter(char) }) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Edit ${char.name}",
                                            tint = NullwaveColors.TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = NullwaveColors.Hairline)
                            SingleLineSheetRow(
                                icon = Icons.Rounded.Add,
                                title = "Create custom character",
                                onClick = onCreateCharacter
                            )
                        }
                    }
                }
            }

            // Voice & Sound Library Group
            Surface(
                color = NullwaveColors.CardDeep,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    if (activeCharacter != null) {
                        SingleLineSheetRow(
                            icon = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            title = if (isSpeaking) "Stop voice preview" else "Preview ${activeCharacter.name}'s voice",
                            onClick = {
                                if (isSpeaking) onStopVoice() else onPreviewActiveVoice(activeCharacter)
                            }
                        )
                        HorizontalDivider(color = NullwaveColors.Hairline)
                    }
                    SingleLineSheetRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Voice & Sound Library",
                        trailingBadge = activeWeightLabel,
                        onClick = onOpenVoiceLibrary
                    )
                }
            }

            // Models & Transfer Group
            Surface(
                color = NullwaveColors.CardDeep,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SingleLineSheetRow(
                        icon = Icons.Rounded.Download,
                        title = "Models & Audio Weights",
                        trailingBadge = if (chatModelInstalled) "READY" else "SETUP",
                        onClick = { onOpenSettings(true) }
                    )
                    HorizontalDivider(color = NullwaveColors.Hairline)
                    SingleLineSheetRow(
                        icon = Icons.Rounded.FileDownload,
                        title = "Import characters (JSON)",
                        onClick = onImportJson
                    )
                    HorizontalDivider(color = NullwaveColors.Hairline)
                    SingleLineSheetRow(
                        icon = Icons.Rounded.FileUpload,
                        title = "Export all characters (JSON)",
                        onClick = onExportAllJson
                    )
                }
            }

            // Settings Card
            Surface(
                color = NullwaveColors.CardDeep,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SingleLineSheetRow(
                    icon = Icons.Rounded.Settings,
                    title = "Settings",
                    onClick = { onOpenSettings(false) }
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun CharacterAvatarBadge(
    initials: String,
    accentHex: String,
    sizeDp: Int,
    modifier: Modifier = Modifier,
    avatarImagePath: String? = null,
    showGradientRing: Boolean = false
) {
    val bg = parseHexColor(accentHex)
    val bitmap = remember(avatarImagePath) {
        if (!avatarImagePath.isNullOrBlank()) {
            val f = File(avatarImagePath)
            if (f.exists()) {
                runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
            } else {
                null
            }
        } else {
            null
        }
    }

    val ringModifier = if (showGradientRing) {
        modifier
            .size((sizeDp + 4).dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        NullwaveColors.AccentIndigo,
                        NullwaveColors.AccentViolet,
                        NullwaveColors.AccentCyan
                    )
                )
            )
            .padding(2.dp)
    } else {
        modifier.size(sizeDp.dp)
    }

    Box(
        modifier = ringModifier
            .clip(CircleShape)
            .background(if (bitmap != null) Color.Black else bg.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = initials,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials.take(2).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = bg
            )
        }
    }
}

@Composable
private fun SingleLineSheetRow(
    icon: ImageVector,
    title: String,
    trailingBadge: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NullwaveColors.TextPrimary,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.width(15.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = NullwaveColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailingBadge.isNullOrBlank()) {
            Text(
                text = trailingBadge,
                style = MaterialTheme.typography.labelSmall,
                color = NullwaveColors.TextSecondary
            )
        }
    }
}

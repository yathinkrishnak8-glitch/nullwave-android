package dev.nullwave.app.ui.voice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nullwave.app.data.db.CharacterEntity
import dev.nullwave.app.data.model.AmbientSoundbed
import dev.nullwave.app.data.model.ModelCatalog
import dev.nullwave.app.data.model.PocketVoicePresets
import dev.nullwave.app.ui.theme.NullwaveColors

@Composable
fun VoiceLibraryScreen(
    activeCharacter: CharacterEntity?,
    activeSoundbed: AmbientSoundbed,
    activeVoiceModelId: String,
    isSpeaking: Boolean,
    onSelectSoundbed: (AmbientSoundbed) -> Unit,
    onPreviewPreset: (String) -> Unit,
    onAssignPresetToActive: (String) -> Unit,
    onStopVoice: () -> Unit,
    onOpenAudioWeights: () -> Unit,
    onClose: () -> Unit
) {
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Voice & Sound Library",
                    style = MaterialTheme.typography.titleLarge,
                    color = NullwaveColors.TextPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp)
                )
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close voice library",
                        tint = NullwaveColors.TextPrimary
                    )
                }
            }

            // Active Audio Weight Tier Shortcut Card
            Surface(
                color = NullwaveColors.CardDeep,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAudioWeights)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = NullwaveColors.AccentIndigo,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "Audio engine weights",
                        style = MaterialTheme.typography.bodyLarge,
                        color = NullwaveColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = NullwaveColors.AccentIndigoContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Pocket TTS $activeWeightLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = NullwaveColors.AccentIndigo,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Zero-MB Procedural Ambient Soundbeds
            Text(
                text = "AMBIENT SOUNDBEDS · 0 MB PROCEDURAL",
                style = MaterialTheme.typography.labelSmall,
                color = NullwaveColors.TextMuted,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
            )
            Surface(
                color = NullwaveColors.CardDeep,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AmbientSoundbed.entries.forEachIndexed { idx, bed ->
                        if (idx > 0) {
                            HorizontalDivider(color = NullwaveColors.Hairline)
                        }
                        val selected = bed == activeSoundbed
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectSoundbed(bed) }
                                .padding(horizontal = 18.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (selected) NullwaveColors.AccentIndigo else NullwaveColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bed.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = NullwaveColors.TextPrimary
                                )
                            }
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Active soundbed",
                                    tint = NullwaveColors.AccentIndigo,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Built-in Pocket TTS Voice Presets
            Text(
                text = "VOICE PRESETS · TAP TO ASSIGN TO ${activeCharacter?.name?.uppercase() ?: "ACTIVE"}",
                style = MaterialTheme.typography.labelSmall,
                color = NullwaveColors.TextMuted,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
            )
            Surface(
                color = NullwaveColors.CardDeep,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PocketVoicePresets.presets.forEachIndexed { idx, (id, label) ->
                        if (idx > 0) {
                            HorizontalDivider(color = NullwaveColors.Hairline)
                        }
                        val isAssigned = activeCharacter?.customVoicePath.isNullOrBlank() &&
                            activeCharacter?.voicePresetId == id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAssignPresetToActive(id) }
                                .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label.substringBefore(" ("),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isAssigned) NullwaveColors.AccentIndigo else NullwaveColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = label.substringAfter("(", "").removeSuffix(")"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NullwaveColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isAssigned) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Assigned",
                                    tint = NullwaveColors.AccentIndigo,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (isSpeaking) onStopVoice() else onPreviewPreset(id)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = "Preview $label",
                                    tint = NullwaveColors.TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

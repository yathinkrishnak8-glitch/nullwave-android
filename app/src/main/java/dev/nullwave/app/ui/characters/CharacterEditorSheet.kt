package dev.nullwave.app.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.nullwave.app.data.db.CharacterEntity
import dev.nullwave.app.data.model.PocketVoicePresets
import dev.nullwave.app.ui.theme.NullwaveColors
import dev.nullwave.app.ui.theme.parseHexColor
import java.util.UUID

private val AccentPalette = listOf(
    "#E4E4E7", "#818CF8", "#38BDF8", "#34D399", "#F472B6", "#FBBF24", "#FB7185"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterEditorScreen(
    initial: CharacterEntity?,
    pendingAvatarImagePath: String?,
    avatarResetRequested: Boolean,
    pendingCustomVoicePath: String?,
    pendingCustomVoiceName: String?,
    isSpeaking: Boolean,
    onPickAvatarImage: () -> Unit,
    onResetAvatarImage: () -> Unit,
    onPickVoiceSample: () -> Unit,
    onPreviewVoice: (CharacterEntity) -> Unit,
    onStopVoice: () -> Unit,
    onResetVoiceSample: () -> Unit,
    onExportSingle: (CharacterEntity) -> Unit,
    onDelete: (CharacterEntity) -> Unit,
    onSave: (CharacterEntity) -> Unit,
    onClose: () -> Unit
) {
    val isNew = initial == null
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var tagline by remember(initial?.id) { mutableStateOf(initial?.tagline ?: "") }
    var systemPrompt by remember(initial?.id) { mutableStateOf(initial?.systemPrompt ?: "") }
    var accentHex by remember(initial?.id) { mutableStateOf(initial?.accentColorHex ?: "#818CF8") }
    var temperature by remember(initial?.id) { mutableFloatStateOf(initial?.temperature ?: 0.45f) }
    var topP by remember(initial?.id) { mutableFloatStateOf(initial?.topP ?: 0.88f) }
    var repeatPenalty by remember(initial?.id) { mutableFloatStateOf(initial?.repeatPenalty ?: 1.12f) }
    var voicePresetId by remember(initial?.id) {
        mutableStateOf(initial?.voicePresetId ?: PocketVoicePresets.DEFAULT_VOICE_ID)
    }

    val effectiveAvatarPath = when {
        pendingAvatarImagePath != null -> pendingAvatarImagePath
        avatarResetRequested -> null
        else -> initial?.avatarImagePath
    }
    val effectiveVoicePath = pendingCustomVoicePath ?: initial?.customVoicePath
    val effectiveVoiceName = pendingCustomVoiceName ?: initial?.customVoiceName
    var permissionConfirmed by remember(initial?.id, effectiveVoicePath) {
        mutableStateOf(
            if (pendingCustomVoicePath != null) false else (initial?.voicePermissionConfirmed ?: false)
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun buildDraft(): CharacterEntity {
        val now = System.currentTimeMillis()
        val cleanName = name.trim().ifEmpty { "Untitled" }
        return CharacterEntity(
            id = initial?.id ?: "char_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            tagline = tagline.trim(),
            systemPrompt = systemPrompt.trim(),
            avatarInitials = cleanName.take(2).uppercase(),
            avatarImagePath = effectiveAvatarPath,
            accentColorHex = accentHex,
            temperature = temperature,
            topP = topP,
            repeatPenalty = repeatPenalty,
            voicePresetId = voicePresetId,
            customVoicePath = effectiveVoicePath,
            customVoiceName = effectiveVoiceName,
            voicePermissionConfirmed = if (effectiveVoicePath != null) permissionConfirmed else false,
            isBuiltIn = initial?.isBuiltIn ?: false,
            isDefault = initial?.isDefault ?: false,
            createdAt = initial?.createdAt ?: now,
            updatedAt = now
        )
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
                IconButton(onClick = {
                    onStopVoice()
                    onClose()
                }) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close editor",
                        tint = NullwaveColors.TextPrimary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isNew) "Create Character" else "Edit ${initial?.name}",
                    style = MaterialTheme.typography.titleLarge,
                    color = NullwaveColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (!isNew && initial != null) {
                    IconButton(onClick = { onExportSingle(buildDraft()) }) {
                        Icon(
                            Icons.Rounded.FileUpload,
                            contentDescription = "Export JSON",
                            tint = NullwaveColors.TextPrimary
                        )
                    }
                    if (!initial.isDefault) {
                        IconButton(onClick = {
                            onStopVoice()
                            onDelete(initial)
                            onClose()
                        }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete character",
                                tint = NullwaveColors.ErrorRed
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        if (name.trim().isEmpty()) {
                            validationError = "Give this character a name."
                            return@Button
                        }
                        if (!effectiveVoicePath.isNullOrBlank() && !permissionConfirmed) {
                            validationError = "Please confirm you have permission to use the custom voice sample, or reset to default."
                            return@Button
                        }
                        onStopVoice()
                        onSave(buildDraft())
                        onClose()
                    },
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text("Save")
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (validationError != null) {
                    Surface(
                        color = NullwaveColors.ErrorRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError!!,
                            color = NullwaveColors.ErrorRed,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Profile Photo & Identity card
                Surface(
                    color = NullwaveColors.CardDeep,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CharacterAvatarBadge(
                                initials = name.trim().ifEmpty { "NW" }.take(2).uppercase(),
                                accentHex = accentHex,
                                avatarImagePath = effectiveAvatarPath,
                                sizeDp = 64,
                                showGradientRing = true,
                                modifier = Modifier.clickable(onClick = onPickAvatarImage)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Profile image",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NullwaveColors.TextPrimary
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onPickAvatarImage,
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.AddPhotoAlternate,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (effectiveAvatarPath == null) "Upload photo" else "Change")
                                    }
                                    if (effectiveAvatarPath != null) {
                                        TextButton(onClick = onResetAvatarImage) {
                                            Text("Reset")
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = NullwaveColors.Hairline)

                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                validationError = null
                            },
                            label = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tagline,
                            onValueChange = { tagline = it },
                            label = { Text("Short tagline") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = systemPrompt,
                            onValueChange = { systemPrompt = it },
                            label = { Text("System instructions / framing") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            "Accent badge",
                            style = MaterialTheme.typography.labelMedium,
                            color = NullwaveColors.TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AccentPalette.forEach { hex ->
                                val selected = accentHex.equals(hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColor(hex))
                                        .then(
                                            if (selected) Modifier.border(2.5.dp, Color.White, CircleShape)
                                            else Modifier
                                        )
                                        .clickable { accentHex = hex }
                                )
                            }
                        }
                    }
                }

                // Custom Voice Section (Kyutai Pocket TTS)
                Surface(
                    color = NullwaveColors.CardDeep,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Voice (Pocket TTS)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NullwaveColors.TextPrimary
                                )
                                Text(
                                    "Pick a preset or attach a custom voice sample.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NullwaveColors.TextSecondary
                                )
                            }
                            TextButton(
                                onClick = {
                                    onStopVoice()
                                    voicePresetId = PocketVoicePresets.DEFAULT_VOICE_ID
                                    permissionConfirmed = false
                                    validationError = null
                                    onResetVoiceSample()
                                }
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PocketVoicePresets.presets.forEach { (id, label) ->
                                FilterChip(
                                    selected = effectiveVoicePath == null && voicePresetId == id,
                                    onClick = {
                                        voicePresetId = id
                                        if (effectiveVoicePath != null) {
                                            onResetVoiceSample()
                                        }
                                    },
                                    label = { Text(label.substringBefore(" (")) }
                                )
                            }
                        }

                        HorizontalDivider(color = NullwaveColors.Hairline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onPickVoiceSample,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (effectiveVoicePath == null) "Add voice sample" else "Change sample")
                            }

                            Button(
                                onClick = {
                                    if (isSpeaking) {
                                        onStopVoice()
                                    } else {
                                        onPreviewVoice(buildDraft())
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NullwaveColors.SurfaceElevated,
                                    contentColor = NullwaveColors.TextPrimary
                                ),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(
                                    if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = "Preview voice",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isSpeaking) "Stop" else "Preview")
                            }
                        }

                        if (!effectiveVoicePath.isNullOrBlank()) {
                            Surface(
                                color = NullwaveColors.SurfaceElevated,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Sample: ${effectiveVoiceName ?: "Custom audio"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NullwaveColors.AccentIndigo
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                permissionConfirmed = !permissionConfirmed
                                                validationError = null
                                            }
                                    ) {
                                        Checkbox(
                                            checked = permissionConfirmed,
                                            onCheckedChange = {
                                                permissionConfirmed = it
                                                validationError = null
                                            }
                                        )
                                        Text(
                                            text = "I confirm I have permission from the speaker to use this voice sample.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NullwaveColors.TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Sampling tuning card
                Surface(
                    color = NullwaveColors.CardDeep,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Response Tuning (LFM2.5-1.2B)",
                            style = MaterialTheme.typography.titleSmall,
                            color = NullwaveColors.TextPrimary
                        )
                        Text(
                            "Temperature: ${"%.2f".format(temperature)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NullwaveColors.TextSecondary
                        )
                        Slider(
                            value = temperature,
                            onValueChange = { temperature = it },
                            valueRange = 0.1f..1.2f
                        )
                        Text(
                            "Top-P: ${"%.2f".format(topP)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NullwaveColors.TextSecondary
                        )
                        Slider(
                            value = topP,
                            onValueChange = { topP = it },
                            valueRange = 0.5f..1.0f
                        )
                        Text(
                            "Repeat Penalty: ${"%.2f".format(repeatPenalty)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NullwaveColors.TextSecondary
                        )
                        Slider(
                            value = repeatPenalty,
                            onValueChange = { repeatPenalty = it },
                            valueRange = 1.0f..1.35f
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

package dev.nullwave.app.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nullwave.app.data.db.CharacterEntity
import dev.nullwave.app.data.db.ChatSessionEntity
import dev.nullwave.app.data.model.ModelCatalog
import dev.nullwave.app.ui.characters.CharacterAvatarBadge
import dev.nullwave.app.ui.theme.NullwaveColors

@Composable
fun HistoryDrawerContent(
    sessions: List<ChatSessionEntity>,
    activeSessionId: String?,
    activeCharacter: CharacterEntity?,
    characters: List<CharacterEntity>,
    activeVoiceModelId: String,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectSession: (ChatSessionEntity) -> Unit,
    onTogglePin: (ChatSessionEntity) -> Unit,
    onDeleteSession: (String) -> Unit,
    onOpenCharacters: () -> Unit,
    onOpenVoiceLibrary: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit
) {
    var searchExpanded by remember { mutableStateOf(false) }
    var filterByActiveCharacter by remember { mutableStateOf(false) }
    val activeWeightLabel = ModelCatalog.findById(activeVoiceModelId)?.shortLabel ?: "18M"

    val displayedSessions = remember(sessions, filterByActiveCharacter, activeCharacter?.id) {
        if (filterByActiveCharacter && activeCharacter != null) {
            sessions.filter { it.characterId == activeCharacter.id }
        } else {
            sessions
        }
    }

    ModalDrawerSheet(
        drawerContainerColor = NullwaveColors.AmoledBlack,
        drawerContentColor = NullwaveColors.TextPrimary,
        modifier = Modifier.fillMaxWidth(0.92f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NULLWAVE",
                    style = MaterialTheme.typography.titleLarge,
                    color = NullwaveColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded && searchQuery.isNotEmpty()) {
                            onSearchChange("")
                        }
                    }
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = "Search history",
                        tint = if (searchExpanded) NullwaveColors.AccentIndigo else NullwaveColors.TextPrimary
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close drawer",
                        tint = NullwaveColors.TextPrimary
                    )
                }
            }

            AnimatedVisibility(visible = searchExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search chats & messages") },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }

            DrawerNavRow(
                icon = Icons.Rounded.EditNote,
                label = "New chat",
                onClick = onNewChat
            )
            DrawerNavRow(
                icon = Icons.Rounded.PersonOutline,
                label = "Characters (${characters.size})",
                onClick = onOpenCharacters
            )
            DrawerNavRow(
                icon = Icons.Rounded.GraphicEq,
                label = "Voice Library",
                onClick = onOpenVoiceLibrary
            )
            DrawerNavRow(
                icon = Icons.Rounded.Download,
                label = "Models & Weights",
                onClick = onOpenModels
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (filterByActiveCharacter && activeCharacter != null) {
                        activeCharacter.name
                    } else {
                        "All"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = NullwaveColors.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { filterByActiveCharacter = !filterByActiveCharacter }
                ) {
                    Icon(
                        Icons.Rounded.FilterList,
                        contentDescription = "Filter chats by active character",
                        tint = if (filterByActiveCharacter) NullwaveColors.AccentIndigo else NullwaveColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (displayedSessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "No saved chats yet." else "No matches for \"$searchQuery\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = NullwaveColors.TextMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(displayedSessions, key = { it.id }) { session ->
                        val selected = session.id == activeSessionId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectSession(session) }
                                .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (selected) NullwaveColors.TextPrimary else NullwaveColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(NullwaveColors.AccentIndigo)
                                )
                            }
                            IconButton(
                                onClick = { onTogglePin(session) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.PushPin,
                                    contentDescription = if (session.isPinned) "Unpin chat" else "Pin chat",
                                    tint = if (session.isPinned) NullwaveColors.TextPrimary else NullwaveColors.TextMuted.copy(alpha = 0.45f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSession(session.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete chat",
                                    tint = NullwaveColors.TextMuted.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = NullwaveColors.Hairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenCharacters)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CharacterAvatarBadge(
                        initials = activeCharacter?.avatarInitials ?: "BL",
                        accentHex = activeCharacter?.accentColorHex ?: "#E4E4E7",
                        avatarImagePath = activeCharacter?.avatarImagePath,
                        sizeDp = 38,
                        showGradientRing = true
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = activeCharacter?.name ?: "Blank",
                            style = MaterialTheme.typography.titleSmall,
                            color = NullwaveColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "LFM2.5 · $activeWeightLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = NullwaveColors.TextMuted
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Open settings",
                        tint = NullwaveColors.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerNavRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NullwaveColors.TextPrimary,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = NullwaveColors.TextPrimary
        )
    }
}

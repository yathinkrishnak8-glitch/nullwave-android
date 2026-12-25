package dev.nullwave.app.ui.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.nullwave.app.data.db.CharacterEntity
import dev.nullwave.app.data.db.ChatMessageEntity
import dev.nullwave.app.data.engine.VoiceEngine
import dev.nullwave.app.data.model.AmbientSoundbed
import dev.nullwave.app.data.model.ModelCatalog
import dev.nullwave.app.ui.characters.CharacterAvatarBadge
import dev.nullwave.app.ui.characters.CharacterControlSheet
import dev.nullwave.app.ui.characters.CharacterEditorScreen
import dev.nullwave.app.ui.components.BackgroundWaveVisualizer
import dev.nullwave.app.ui.components.VisualizerMode
import dev.nullwave.app.ui.settings.SettingsAndModelsScreen
import dev.nullwave.app.ui.theme.NullwaveColors
import dev.nullwave.app.ui.voice.VoiceLibraryScreen
import kotlinx.coroutines.launch

private enum class ActiveOverlay {
    NONE,
    CHARACTER_SHEET,
    CHARACTER_EDITOR,
    VOICE_LIBRARY,
    SETTINGS
}

private data class SlashCommandItem(
    val command: String,
    val description: String
)

private val SlashCommands = listOf(
    SlashCommandItem("/drift", "Autonomous engaging conversation loop"),
    SlashCommandItem("/stop", "Stop Drift mode and generation"),
    SlashCommandItem("/voice", "Toggle auto-voice on replies"),
    SlashCommandItem("/clear", "Start a fresh chat session")
)

@Composable
fun NullwaveApp(
    viewModel: MainViewModel,
    voiceEngine: VoiceEngine
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSpeaking by voiceEngine.isSpeaking.collectAsStateWithLifecycle()
    val activeSoundbed by voiceEngine.activeSoundbed.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var overlay by remember { mutableStateOf(ActiveOverlay.NONE) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var editingCharacter by remember { mutableStateOf<CharacterEntity?>(null) }
    var openSettingsAdvanced by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<ChatMessageEntity?>(null) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingAvatarPath by remember { mutableStateOf<String?>(null) }
    var avatarResetRequested by remember { mutableStateOf(false) }
    var pendingVoicePath by remember { mutableStateOf<String?>(null) }
    var pendingVoiceName by remember { mutableStateOf<String?>(null) }
    var pendingModelExport by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var pendingModelImportId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.autoSpeakEvents.collect { (text, char) ->
            voiceEngine.speakMessage(text, char) { err ->
                scope.launch { snackbarHostState.showSnackbar(err) }
            }
        }
    }

    LaunchedEffect(uiState.settings.activeSoundbedId) {
        voiceEngine.setAmbientSoundbed(AmbientSoundbed.fromId(uiState.settings.activeSoundbedId))
    }

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (raw != null) {
                viewModel.importCharactersJson(raw)
            } else {
                scope.launch { snackbarHostState.showSnackbar("Could not read selected file.") }
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = pendingExportJson
        pendingExportJson = null
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(payload) }
            }.onSuccess {
                scope.launch { snackbarHostState.showSnackbar("Exported characters to JSON.") }
            }.onFailure {
                scope.launch { snackbarHostState.showSnackbar("Failed to save JSON file.") }
            }
        }
    }

    val pickAvatarImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            voiceEngine.importAvatarImage(uri)
                .onSuccess { localPath ->
                    voiceEngine.deleteAvatarFile(pendingAvatarPath)
                    pendingAvatarPath = localPath
                    avatarResetRequested = false
                    scope.launch { snackbarHostState.showSnackbar("Profile image updated.") }
                }
                .onFailure { err ->
                    scope.launch { snackbarHostState.showSnackbar(err.message ?: "Could not load image.") }
                }
        }
    }

    val pickVoiceSampleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            voiceEngine.importVoiceSample(uri)
                .onSuccess { res ->
                    pendingVoicePath = res.localPath
                    pendingVoiceName = res.displayName
                    scope.launch {
                        snackbarHostState.showSnackbar("Attached ${res.displayName}. Confirm permission to enable.")
                    }
                }
                .onFailure { err ->
                    scope.launch { snackbarHostState.showSnackbar(err.message ?: "Could not load voice sample.") }
                }
        }
    }

    val exportModelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val req = pendingModelExport
        pendingModelExport = null
        if (uri != null && req != null) {
            val out = runCatching { context.contentResolver.openOutputStream(uri) }.getOrNull()
            if (out != null) {
                viewModel.exportModelToStream(req.first, out, req.second)
            } else {
                scope.launch { snackbarHostState.showSnackbar("Could not open destination file.") }
            }
        }
    }

    val importModelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val modelId = pendingModelImportId
        pendingModelImportId = null
        if (uri != null && modelId != null) {
            val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            if (input != null) {
                viewModel.importModelFromStream(modelId, input)
            } else {
                scope.launch { snackbarHostState.showSnackbar("Could not read selected model file.") }
            }
        }
    }

    BackHandler(enabled = editingMessage != null || overlay != ActiveOverlay.NONE || drawerState.isOpen) {
        when {
            editingMessage != null -> editingMessage = null
            overlay == ActiveOverlay.CHARACTER_EDITOR -> {
                voiceEngine.stop()
                pendingAvatarPath = null
                avatarResetRequested = false
                pendingVoicePath = null
                pendingVoiceName = null
                overlay = ActiveOverlay.CHARACTER_SHEET
            }
            overlay != ActiveOverlay.NONE -> {
                voiceEngine.stop()
                overlay = ActiveOverlay.NONE
            }
            drawerState.isOpen -> scope.launch { drawerState.close() }
        }
    }

    val visualizerMode = when {
        isSpeaking -> VisualizerMode.SPEAKING
        uiState.isStreaming -> VisualizerMode.STREAMING
        uiState.isDriftActive -> VisualizerMode.DRIFT
        else -> VisualizerMode.IDLE
    }

    val matchingSlashCommands = remember(inputText) {
        if (!inputText.startsWith("/")) {
            emptyList()
        } else {
            val q = inputText.trim().lowercase()
            SlashCommands.filter { it.command.startsWith(q) || q == "/" }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            HistoryDrawerContent(
                sessions = uiState.sessions,
                activeSessionId = uiState.activeSessionId,
                activeCharacter = uiState.activeCharacter,
                characters = uiState.characters,
                activeVoiceModelId = uiState.settings.activeVoiceModelId,
                searchQuery = uiState.searchQuery,
                onSearchChange = viewModel::updateSearchQuery,
                onNewChat = {
                    viewModel.startNewSession()
                    scope.launch { drawerState.close() }
                },
                onSelectSession = { session ->
                    viewModel.selectSession(session)
                    scope.launch { drawerState.close() }
                },
                onTogglePin = viewModel::toggleSessionPinned,
                onDeleteSession = viewModel::deleteSession,
                onOpenCharacters = {
                    scope.launch { drawerState.close() }
                    overlay = ActiveOverlay.CHARACTER_SHEET
                },
                onOpenVoiceLibrary = {
                    scope.launch { drawerState.close() }
                    overlay = ActiveOverlay.VOICE_LIBRARY
                },
                onOpenModels = {
                    scope.launch { drawerState.close() }
                    openSettingsAdvanced = true
                    overlay = ActiveOverlay.SETTINGS
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    openSettingsAdvanced = false
                    overlay = ActiveOverlay.SETTINGS
                },
                onClose = { scope.launch { drawerState.close() } }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NullwaveColors.AmoledBlack)
        ) {
            if (uiState.settings.showVisualizer) {
                BackgroundWaveVisualizer(mode = visualizerMode)
            }

            Scaffold(
                containerColor = NullwaveColors.AmoledBlack.copy(alpha = 0f),
                contentColor = NullwaveColors.TextPrimary,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                Icons.Rounded.Menu,
                                contentDescription = "Open chat history",
                                tint = NullwaveColors.TextPrimary
                            )
                        }

                        // Top-left LLM Model Selector (LFM2.5-1.2B ⌄)
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { modelDropdownExpanded = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ModelCatalog.defaultChatModel.shortLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NullwaveColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Select LLM model",
                                    tint = NullwaveColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = modelDropdownExpanded,
                                onDismissRequest = { modelDropdownExpanded = false },
                                containerColor = NullwaveColors.CardDeep
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = ModelCatalog.defaultChatModel.shortLabel,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = NullwaveColors.TextPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = "Active",
                                                tint = NullwaveColors.AccentIndigo,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    onClick = { modelDropdownExpanded = false }
                                )
                                ModelCatalog.experimentalModels.forEach { spec ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${spec.shortLabel} · Experimental",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = NullwaveColors.TextMuted
                                            )
                                        },
                                        enabled = false,
                                        onClick = {}
                                    )
                                }
                                HorizontalDivider(color = NullwaveColors.Hairline)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Models & Audio Weights",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = NullwaveColors.AccentIndigo
                                        )
                                    },
                                    onClick = {
                                        modelDropdownExpanded = false
                                        openSettingsAdvanced = true
                                        overlay = ActiveOverlay.SETTINGS
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        if (uiState.isDriftActive) {
                            Surface(
                                color = NullwaveColors.AccentIndigoContainer,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .clickable {
                                        viewModel.stopDrift()
                                        voiceEngine.stop()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(NullwaveColors.AccentIndigo)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "DRIFT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NullwaveColors.AccentIndigo
                                    )
                                }
                            }
                        }

                        if (!uiState.isOnline) {
                            Icon(
                                Icons.Rounded.WifiOff,
                                contentDescription = "Offline",
                                tint = NullwaveColors.TextMuted,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(18.dp)
                            )
                        }

                        val activeChar = uiState.activeCharacter
                        Box(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .clickable { overlay = ActiveOverlay.CHARACTER_SHEET }
                        ) {
                            CharacterAvatarBadge(
                                initials = activeChar?.avatarInitials ?: "BL",
                                accentHex = activeChar?.accentColorHex ?: "#E4E4E7",
                                avatarImagePath = activeChar?.avatarImagePath,
                                sizeDp = 34,
                                showGradientRing = true
                            )
                        }
                    }
                },
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        // Floating Slash Command Menu when user types "/"
                        AnimatedVisibility(visible = matchingSlashCommands.isNotEmpty()) {
                            Surface(
                                color = NullwaveColors.CardDeep,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    matchingSlashCommands.forEachIndexed { idx, item ->
                                        if (idx > 0) {
                                            HorizontalDivider(color = NullwaveColors.Hairline)
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    inputText = ""
                                                    viewModel.sendMessage(item.command)
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.command,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = NullwaveColors.AccentIndigo
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text(
                                                text = item.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = NullwaveColors.TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            color = NullwaveColors.SurfacePill,
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { overlay = ActiveOverlay.VOICE_LIBRARY },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = "Open Voice & Sound Library",
                                        tint = NullwaveColors.TextSecondary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp)
                                ) {
                                    if (inputText.isEmpty()) {
                                        Text(
                                            text = "Message or type /drift...",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = NullwaveColors.TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = inputText,
                                        onValueChange = { inputText = it },
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = NullwaveColors.TextPrimary
                                        ),
                                        cursorBrush = SolidColor(NullwaveColors.AccentIndigo),
                                        maxLines = 5,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                // Auto-Voice Enable/Disable Toggle Button right beside Send
                                val autoVoiceEnabled = uiState.settings.autoReadReplies
                                Surface(
                                    color = if (autoVoiceEnabled) NullwaveColors.AccentIndigoContainer else NullwaveColors.SurfaceElevated,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clickable {
                                            if (isSpeaking) {
                                                voiceEngine.stop()
                                            }
                                            viewModel.toggleAutoVoice()
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (autoVoiceEnabled) {
                                                Icons.AutoMirrored.Rounded.VolumeUp
                                            } else {
                                                Icons.AutoMirrored.Rounded.VolumeOff
                                            },
                                            contentDescription = if (autoVoiceEnabled) "Mute auto-voice" else "Enable auto-voice",
                                            tint = if (autoVoiceEnabled) NullwaveColors.AccentIndigo else NullwaveColors.TextMuted,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.width(6.dp))

                                if (uiState.isStreaming) {
                                    Surface(
                                        color = NullwaveColors.ErrorRed.copy(alpha = 0.2f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clickable {
                                                viewModel.stopGeneration()
                                                voiceEngine.stop()
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.Stop,
                                                contentDescription = "Stop generating",
                                                tint = NullwaveColors.ErrorRed
                                            )
                                        }
                                    }
                                } else if (inputText.isNotBlank()) {
                                    Surface(
                                        color = NullwaveColors.AccentIndigo,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clickable {
                                                voiceEngine.stop()
                                                val toSend = inputText
                                                inputText = ""
                                                viewModel.sendMessage(toSend)
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = "Send message",
                                                tint = NullwaveColors.AmoledBlack,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                } else {
                                    // Live Drift / Voice Orb when input is empty
                                    Surface(
                                        color = if (uiState.isDriftActive) NullwaveColors.AccentViolet else NullwaveColors.AccentIndigo,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clickable {
                                                if (uiState.isDriftActive) {
                                                    viewModel.stopDrift()
                                                    voiceEngine.stop()
                                                } else {
                                                    viewModel.startDrift()
                                                }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (uiState.isDriftActive) Icons.Rounded.Stop else Icons.Rounded.GraphicEq,
                                                contentDescription = if (uiState.isDriftActive) "Stop Drift" else "Start Drift",
                                                tint = NullwaveColors.AmoledBlack,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (uiState.requiresModelDownloadBanner) {
                        Surface(
                            color = NullwaveColors.SurfaceCard,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .clickable {
                                    openSettingsAdvanced = true
                                    overlay = ActiveOverlay.SETTINGS
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = NullwaveColors.AccentIndigo,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Model download required",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = NullwaveColors.TextPrimary
                                    )
                                    Text(
                                        "Tap to download LFM2.5-1.2B (697 MB) & Pocket TTS (18M / 100M).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NullwaveColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (!uiState.inlineError.isNullOrBlank()) {
                        Surface(
                            color = NullwaveColors.ErrorRed.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = uiState.inlineError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NullwaveColors.ErrorRed,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::dismissError) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }

                    if (uiState.messages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = uiState.activeCharacter?.name ?: "NULLWAVE",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = NullwaveColors.TextPrimary
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = uiState.activeCharacter?.tagline?.ifBlank { "Offline ARM64 companion" }
                                        ?: "Offline ARM64 companion",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NullwaveColors.TextSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            itemsIndexed(uiState.messages, key = { _, m -> m.id }) { index, msg ->
                                val isLastAssistant = msg.role == "assistant" && index == uiState.messages.lastIndex
                                MessageRow(
                                    message = msg,
                                    characterName = uiState.activeCharacter?.name ?: "NULLWAVE",
                                    isStreamingThis = uiState.isStreaming && uiState.streamingMessageId == msg.id,
                                    showRegenerate = isLastAssistant && !uiState.isStreaming,
                                    onCopy = {
                                        copyToClipboard(context, msg.content)
                                        scope.launch { snackbarHostState.showSnackbar("Copied to clipboard") }
                                    },
                                    onEdit = { editingMessage = msg },
                                    onRegenerate = viewModel::regenerateLastReply,
                                    onSpeak = {
                                        val char = uiState.activeCharacter ?: return@MessageRow
                                        voiceEngine.speakMessage(msg.content, char) { err ->
                                            scope.launch { snackbarHostState.showSnackbar(err) }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            when (overlay) {
                ActiveOverlay.CHARACTER_SHEET -> {
                    CharacterControlSheet(
                        characters = uiState.characters,
                        activeCharacter = uiState.activeCharacter,
                        downloadStates = uiState.downloadStates,
                        activeVoiceModelId = uiState.settings.activeVoiceModelId,
                        isSpeaking = isSpeaking,
                        onSelectCharacter = { viewModel.selectCharacter(it.id) },
                        onEditCharacter = { char ->
                            editingCharacter = char
                            pendingAvatarPath = null
                            avatarResetRequested = false
                            pendingVoicePath = null
                            pendingVoiceName = null
                            overlay = ActiveOverlay.CHARACTER_EDITOR
                        },
                        onCreateCharacter = {
                            editingCharacter = null
                            pendingAvatarPath = null
                            avatarResetRequested = false
                            pendingVoicePath = null
                            pendingVoiceName = null
                            overlay = ActiveOverlay.CHARACTER_EDITOR
                        },
                        onImportJson = {
                            importJsonLauncher.launch(arrayOf("application/json", "text/plain"))
                        },
                        onExportAllJson = {
                            pendingExportJson = viewModel.buildExportJson(null)
                            exportJsonLauncher.launch("nullwave_characters.json")
                        },
                        onPreviewActiveVoice = { char ->
                            voiceEngine.previewCharacterVoice(char) { err ->
                                scope.launch { snackbarHostState.showSnackbar(err) }
                            }
                        },
                        onStopVoice = { voiceEngine.stop() },
                        onOpenVoiceLibrary = { overlay = ActiveOverlay.VOICE_LIBRARY },
                        onOpenSettings = { advanced ->
                            openSettingsAdvanced = advanced
                            overlay = ActiveOverlay.SETTINGS
                        },
                        onClose = { overlay = ActiveOverlay.NONE }
                    )
                }

                ActiveOverlay.CHARACTER_EDITOR -> {
                    CharacterEditorScreen(
                        initial = editingCharacter,
                        pendingAvatarImagePath = pendingAvatarPath,
                        avatarResetRequested = avatarResetRequested,
                        pendingCustomVoicePath = pendingVoicePath,
                        pendingCustomVoiceName = pendingVoiceName,
                        isSpeaking = isSpeaking,
                        onPickAvatarImage = { pickAvatarImageLauncher.launch("image/*") },
                        onResetAvatarImage = {
                            voiceEngine.deleteAvatarFile(pendingAvatarPath)
                            pendingAvatarPath = null
                            avatarResetRequested = true
                        },
                        onPickVoiceSample = {
                            pickVoiceSampleLauncher.launch(arrayOf("audio/*"))
                        },
                        onPreviewVoice = { draft ->
                            voiceEngine.previewCharacterVoice(draft) { err ->
                                scope.launch { snackbarHostState.showSnackbar(err) }
                            }
                        },
                        onStopVoice = { voiceEngine.stop() },
                        onResetVoiceSample = {
                            voiceEngine.deleteVoiceFile(pendingVoicePath)
                            pendingVoicePath = null
                            pendingVoiceName = null
                            editingCharacter?.let { existing ->
                                voiceEngine.deleteVoiceFile(existing.customVoicePath)
                                viewModel.resetCharacterVoice(existing.id)
                                editingCharacter = existing.copy(
                                    customVoicePath = null,
                                    customVoiceName = null,
                                    voicePermissionConfirmed = false
                                )
                            }
                        },
                        onExportSingle = { draft ->
                            pendingExportJson = viewModel.buildExportJson(draft)
                            exportJsonLauncher.launch("${draft.name.lowercase().replace(" ", "_")}.json")
                        },
                        onDelete = viewModel::deleteCharacter,
                        onSave = viewModel::saveCharacter,
                        onClose = {
                            pendingAvatarPath = null
                            avatarResetRequested = false
                            pendingVoicePath = null
                            pendingVoiceName = null
                            overlay = ActiveOverlay.CHARACTER_SHEET
                        }
                    )
                }

                ActiveOverlay.VOICE_LIBRARY -> {
                    VoiceLibraryScreen(
                        activeCharacter = uiState.activeCharacter,
                        activeSoundbed = activeSoundbed,
                        activeVoiceModelId = uiState.settings.activeVoiceModelId,
                        isSpeaking = isSpeaking,
                        onSelectSoundbed = { bed ->
                            viewModel.setActiveSoundbed(bed)
                            voiceEngine.setAmbientSoundbed(bed)
                        },
                        onPreviewPreset = { presetId ->
                            voiceEngine.previewPreset(presetId) { err ->
                                scope.launch { snackbarHostState.showSnackbar(err) }
                            }
                        },
                        onAssignPresetToActive = { presetId ->
                            viewModel.assignVoicePresetToActive(presetId)
                        },
                        onStopVoice = { voiceEngine.stop() },
                        onOpenAudioWeights = {
                            openSettingsAdvanced = true
                            overlay = ActiveOverlay.SETTINGS
                        },
                        onClose = { overlay = ActiveOverlay.NONE }
                    )
                }

                ActiveOverlay.SETTINGS -> {
                    SettingsAndModelsScreen(
                        settings = uiState.settings,
                        downloadStates = uiState.downloadStates,
                        isOnline = uiState.isOnline,
                        initiallyExpandAdvanced = openSettingsAdvanced,
                        onSetVisualizer = viewModel::setShowVisualizer,
                        onSetAutoRead = viewModel::setAutoReadReplies,
                        onSelectVoiceModelWeight = viewModel::setActiveVoiceModelId,
                        onSetNoRepack = viewModel::setNoRepackRamSaver,
                        onSetCpuThreads = viewModel::setCpuThreads,
                        onSetContextLength = viewModel::setContextLength,
                        onSetMaxTokens = viewModel::setMaxTokens,
                        onDownload = viewModel::startOrResumeModelDownload,
                        onPause = viewModel::pauseModelDownload,
                        onRetry = viewModel::retryModelDownload,
                        onDelete = viewModel::deleteModel,
                        onExportModel = { modelId, deleteAfter ->
                            pendingModelExport = modelId to deleteAfter
                            exportModelLauncher.launch(viewModel.primaryModelFileName(modelId))
                        },
                        onImportModel = { modelId ->
                            pendingModelImportId = modelId
                            importModelLauncher.launch(arrayOf("*/*"))
                        },
                        onClose = { overlay = ActiveOverlay.NONE }
                    )
                }

                ActiveOverlay.NONE -> Unit
            }

            val msgToEdit = editingMessage
            if (msgToEdit != null) {
                var editedText by remember(msgToEdit.id) { mutableStateOf(msgToEdit.content) }
                AlertDialog(
                    onDismissRequest = { editingMessage = null },
                    title = { Text("Edit message") },
                    text = {
                        OutlinedTextField(
                            value = editedText,
                            onValueChange = { editedText = it },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val updated = editedText.trim()
                                editingMessage = null
                                if (updated.isNotEmpty()) {
                                    viewModel.editUserMessageAndResend(msgToEdit, updated)
                                }
                            }
                        ) {
                            Text("Save & Re-run")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { editingMessage = null }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: ChatMessageEntity,
    characterName: String,
    isStreamingThis: Boolean,
    showRegenerate: Boolean,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onSpeak: () -> Unit
) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Surface(
                color = NullwaveColors.SurfaceElevated,
                shape = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp)
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = NullwaveColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                )
            }
            Row(modifier = Modifier.padding(top = 2.dp)) {
                IconButton(onClick = onSpeak, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Speak message",
                        tint = NullwaveColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Edit message",
                        tint = NullwaveColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "Copy message",
                        tint = NullwaveColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else {
            Text(
                text = if (isStreamingThis) "$characterName · streaming" else characterName,
                style = MaterialTheme.typography.labelMedium,
                color = if (message.isError) NullwaveColors.ErrorRed else NullwaveColors.TextMuted
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message.content.ifEmpty { if (isStreamingThis) "..." else "" },
                style = MaterialTheme.typography.bodyLarge,
                color = if (message.isError) NullwaveColors.ErrorRed else NullwaveColors.TextPrimary
            )
            if (!isStreamingThis && message.content.isNotBlank()) {
                Row(modifier = Modifier.padding(top = 4.dp)) {
                    IconButton(onClick = onSpeak, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Speak reply",
                            tint = NullwaveColors.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onCopy, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy reply",
                            tint = NullwaveColors.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (showRegenerate) {
                        IconButton(onClick = onRegenerate, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Regenerate reply",
                                tint = NullwaveColors.TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("NULLWAVE message", text))
}

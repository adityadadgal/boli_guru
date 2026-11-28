package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.LanguageCapability
import com.example.data.ai.ChatbotRole
import com.example.data.ai.GeminiChatMessage
import com.example.data.ai.SpeechListeningStatus
import com.example.data.ai.SpeechRecognitionState
import com.example.data.ai.VoicePlaybackState
import com.example.ui.components.BoliGuruTeacherAvatar
import com.example.ui.components.VoicePlaybackControlBar
import com.example.ui.theme.BanyanContainer
import com.example.ui.theme.BanyanGreen
import com.example.ui.theme.BerryContainer
import com.example.ui.theme.BerryPlum
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MarigoldContainer
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal
import com.example.viewmodel.GeminiChatUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiChatScreen(
    state: GeminiChatUiState,
    language: LanguageCapability,
    playbackState: VoicePlaybackState,
    speechState: SpeechRecognitionState,
    onBack: () -> Unit,
    onSelectRole: (ChatbotRole) -> Unit,
    onSelectModel: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onStartListening: ((String) -> Unit) -> Unit,
    onStopListening: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplaySpeaking: () -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val isListening = speechState.status == SpeechListeningStatus.LISTENING
    val isTranscribing = speechState.status == SpeechListeningStatus.PROCESSING

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micNotice = null
            onStartListening { spoken ->
                onSendMessage(spoken)
            }
        } else {
            micNotice = "Allow microphone permission to speak your question, or type below."
        }
    }

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.text?.length) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val availableModels = listOf(
        "gemini-4-hydrogen" to "General (4-Hydrogen)",
        "gemini-4-carbon" to "Deep Reasoning (4-Carbon)",
        "gemini-4-neon" to "Interactive (4-Neon)",
        "gemini-3.1-flash-lite" to "Fast (3.1 Flash-Lite)"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Boli-Guru AI Chat", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${state.activeRole.title} • ${state.selectedModel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PeacockTeal
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("gemini_chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("gemini_chat_clear_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Start new chat")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                // Role selector row (gives chatbot distinct system instructions)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ChatbotRole.entries) { role ->
                        FilterChip(
                            selected = state.activeRole == role,
                            onClick = { onSelectRole(role) },
                            label = { Text(role.title) },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("chat_role_${role.name.lowercase()}")
                        )
                    }
                }

                // Explicit model picker row
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(availableModels) { (modelId, label) ->
                        FilterChip(
                            selected = state.selectedModel == modelId,
                            onClick = { onSelectModel(modelId) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("chat_model_$modelId")
                        )
                    }
                }

                VoicePlaybackControlBar(
                    playbackState = playbackState,
                    onStop = onStopSpeaking,
                    onReplay = onReplaySpeaking,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                // Scrollable multi-turn thread
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.messages.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = PeacockContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, PeacockTeal.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(20.dp)
                                ) {
                                    BoliGuruTeacherAvatar(size = 76.dp)
                                    Text(
                                        text = "${state.activeRole.title} (${language.nativeName})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PeacockTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${state.activeRole.subtitle}. Ask anything by voice or typing — I remember our whole conversation!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    items(state.messages, key = { it.id }) { msg ->
                        ChatThreadBubble(
                            message = msg,
                            onSpeak = { onSpeakText(msg.text) }
                        )
                    }

                    if (state.errorMessage != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                // Voice listening status strip
                val speechBanner = micNotice
                    ?: speechState.errorMessage
                    ?: speechState.partialText.takeIf { isListening || isTranscribing }

                if (!speechBanner.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isListening) MarigoldContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = speechBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                // Bottom composer (Voice Mic + Text Field + Send)
                Surface(
                    tonalElevation = 3.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Surface(
                            onClick = {
                                if (isListening) {
                                    onStopListening()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        micNotice = null
                                        onStartListening { spoken ->
                                            onSendMessage(spoken)
                                        }
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = if (isListening) ErrorCoral else MarigoldPrimary,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("gemini_chat_mic_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isTranscribing) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                        contentDescription = if (isListening) "Stop recording" else "Speak message",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Ask in ${language.nativeName} or English...") },
                            maxLines = 3,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gemini_chat_input")
                        )

                        Surface(
                            onClick = {
                                val textToSend = inputText.trim()
                                if (textToSend.isNotEmpty() && !state.isSending) {
                                    inputText = ""
                                    onSendMessage(textToSend)
                                }
                            },
                            shape = CircleShape,
                            color = if (inputText.isNotBlank() && !state.isSending) PeacockTeal else MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("gemini_chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (state.isSending) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send chat message",
                                        tint = Color.White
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

@Composable
private fun ChatThreadBubble(
    message: GeminiChatMessage,
    onSpeak: () -> Unit
) {
    Row(
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (message.isUser) 20.dp else 6.dp,
                bottomEnd = if (message.isUser) 6.dp else 20.dp
            ),
            color = if (message.isUser) MarigoldPrimary else MaterialTheme.colorScheme.surface,
            border = if (message.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                if (!message.isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Boli-Guru",
                                style = MaterialTheme.typography.labelLarge,
                                color = PeacockTeal
                            )
                            if (message.modelUsed.isNotBlank()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = BerryContainer
                                ) {
                                    Text(
                                        text = message.modelUsed,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BerryPlum,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (!message.isStreaming && message.text.isNotBlank()) {
                            IconButton(
                                onClick = onSpeak,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Read reply aloud",
                                    tint = MarigoldPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = if (message.isStreaming && message.text.isBlank()) "Thinking..." else message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (message.isUser) Color.White else MaterialTheme.colorScheme.onSurface
                )

                if (message.isStreaming) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(BanyanGreen, CircleShape)
                    )
                }
            }
        }
    }
}

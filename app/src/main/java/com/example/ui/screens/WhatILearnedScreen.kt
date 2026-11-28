package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.ai.SpeechListeningStatus
import com.example.data.ai.SpeechRecognitionState
import com.example.data.ai.VoicePlaybackState
import com.example.data.ai.VoicePlaybackStatus
import com.example.ui.components.BoliGuruTeacherAvatar
import com.example.ui.components.GiantVoiceMicButton
import com.example.ui.components.LanguagePickerBottomSheet
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.VoicePlaybackControlBar
import com.example.ui.theme.BanyanContainer
import com.example.ui.theme.BanyanGreen
import com.example.ui.theme.MarigoldContainer
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal
import com.example.ui.theme.TurmericContainer
import com.example.viewmodel.RevisionMessage
import com.example.viewmodel.RevisionUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatILearnedScreen(
    state: RevisionUiState,
    language: LanguageCapability,
    playbackState: VoicePlaybackState,
    speechState: SpeechRecognitionState,
    onBack: () -> Unit,
    onStartFreshIfEmpty: () -> Unit,
    onResetSession: () -> Unit,
    onSendUtterance: (String) -> Unit,
    onStartListening: ((String) -> Unit) -> Unit,
    onStopListening: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplaySpeaking: () -> Unit,
    onSaveSession: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onOpenLiveVoice: () -> Unit,
    onOpenTextbookCamera: () -> Unit
) {
    val context = LocalContext.current
    var showTypeFallback by remember { mutableStateOf(false) }
    var typedInput by remember { mutableStateOf("") }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var permissionDeniedNote by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = null
            onStartListening { transcript -> onSendUtterance(transcript) }
        } else {
            permissionDeniedNote = "Microphone permission is needed to talk. You can also tap the keyboard button to type."
        }
    }

    LaunchedEffect(Unit) {
        onStartFreshIfEmpty()
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    if (showLanguagePicker) {
        LanguagePickerBottomSheet(
            selectedCode = language.code,
            onSelect = { onSelectLanguage(it.code) },
            onDismiss = { showLanguagePicker = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("What Did You Learn?", style = MaterialTheme.typography.titleLarge)
                        if (state.topic.isNotBlank()) {
                            Text(
                                text = "${state.subject} • ${state.topic}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("revision_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home")
                    }
                },
                actions = {
                    LanguageSelectorPill(
                        language = language,
                        onClick = { showLanguagePicker = true },
                        testTagName = "revision_language_pill"
                    )
                    IconButton(onClick = onResetSession, modifier = Modifier.testTag("revision_reset_button")) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Start new revision")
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
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxSize()
            ) {
                // Quick helper chips: Don't remember? Snap textbook! / Switch to Live Voice
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        AssistChip(
                            onClick = onOpenLiveVoice,
                            label = { Text("Live Voice Call") },
                            leadingIcon = {
                                Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenTextbookCamera,
                            label = { Text("Forgot? Snap Textbook") },
                            leadingIcon = {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        )
                    }
                    if (state.messages.size >= 3 && !state.sessionSaved) {
                        item {
                            AssistChip(
                                onClick = onSaveSession,
                                label = { Text("Save Progress ⭐") },
                                leadingIcon = {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            )
                        }
                    }
                }

                // Language switch banner or capability notice
                if (state.languageSwitchNotice != null) {
                    Surface(
                        color = PeacockContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = state.languageSwitchNotice,
                            style = MaterialTheme.typography.labelMedium,
                            color = PeacockTeal,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!language.sttAvailable) {
                    Surface(
                        color = TurmericContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = language.limitationNoticeNative,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                VoicePlaybackControlBar(
                    playbackState = playbackState,
                    onStop = onStopSpeaking,
                    onReplay = onReplaySpeaking,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                // Conversation messages
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(state.messages, key = { it.id }) { msg ->
                        RevisionMessageBubble(
                            message = msg,
                            onSpeak = { onSpeakText(msg.text + if (msg.nextQuestion.isNotBlank()) " ${msg.nextQuestion}" else "") }
                        )
                    }

                    if (state.sessionSaved) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = BanyanContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = BanyanGreen)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Revision saved! You earned 5 stars for today's study!",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = BanyanGreen
                                    )
                                }
                            }
                        }
                    }
                }

                // Live partial speech transcript or error
                val liveBanner = speechState.partialText.takeIf { it.isNotBlank() }
                    ?: speechState.errorMessage
                    ?: permissionDeniedNote
                    ?: state.errorMessage

                if (liveBanner != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (speechState.partialText.isNotBlank()) PeacockContainer
                        else MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = liveBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (speechState.partialText.isNotBlank()) PeacockTeal
                            else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Quick topic starter chips when conversation just started
                if (state.messages.size <= 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val starters = listOf(
                            "Today I learned about plants",
                            "Water cycle and rain",
                            "Multiplication tables",
                            "Fractions with chapati",
                            "Explain this in English"
                        )
                        items(starters) { sample ->
                            OutlinedButton(
                                onClick = { onSendUtterance(sample) },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(sample, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Optional keyboard fallback
                AnimatedVisibility(visible = showTypeFallback) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        OutlinedTextField(
                            value = typedInput,
                            onValueChange = { typedInput = it },
                            placeholder = { Text("Type what you learned or answer...") },
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("revision_text_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (typedInput.isNotBlank()) {
                                    onSendUtterance(typedInput)
                                    typedInput = ""
                                }
                            },
                            modifier = Modifier.testTag("revision_send_text_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send text message",
                                tint = MarigoldPrimary
                            )
                        }
                    }
                }

                // Bottom Voice-First Control Dock
                Surface(
                    tonalElevation = 3.dp,
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        BoliGuruTeacherAvatar(
                            isSpeaking = playbackState.status == VoicePlaybackStatus.SPEAKING,
                            isListening = speechState.status == SpeechListeningStatus.LISTENING,
                            size = 56.dp
                        )

                        GiantVoiceMicButton(
                            listeningStatus = speechState.status,
                            isProcessingAi = state.isProcessing,
                            rmsLevel = speechState.rmsLevel,
                            label = "Tap & Speak",
                            onClick = {
                                if (speechState.status == SpeechListeningStatus.LISTENING) {
                                    onStopListening()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onStartListening { transcript -> onSendUtterance(transcript) }
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            testTagName = "revision_mic_button"
                        )

                        IconButton(
                            onClick = { showTypeFallback = !showTypeFallback },
                            modifier = Modifier.testTag("revision_toggle_keyboard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Keyboard,
                                contentDescription = "Toggle typing fallback",
                                tint = if (showTypeFallback) MarigoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RevisionMessageBubble(
    message: RevisionMessage,
    onSpeak: () -> Unit
) {
    val alignment = if (message.isFromTeacher) Alignment.Start else Alignment.End
    Column(
        horizontalAlignment = alignment,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 22.dp,
                topEnd = 22.dp,
                bottomStart = if (message.isFromTeacher) 6.dp else 22.dp,
                bottomEnd = if (message.isFromTeacher) 22.dp else 6.dp
            ),
            color = if (message.isFromTeacher) MaterialTheme.colorScheme.surface else MarigoldPrimary,
            border = if (message.isFromTeacher) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
            shadowElevation = 2.dp,
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (message.isFromTeacher) "Boli-Guru Teacher" else "You",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (message.isFromTeacher) MarigoldPrimary else Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Bold
                    )
                    if (message.isFromTeacher) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (message.evaluationBadge.isNotBlank() && message.evaluationBadge != "NEW_TOPIC") {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = when (message.evaluationBadge) {
                                        "CORRECT" -> BanyanContainer
                                        "PARTIAL" -> TurmericContainer
                                        else -> MarigoldContainer
                                    }
                                ) {
                                    Text(
                                        text = when (message.evaluationBadge) {
                                            "CORRECT" -> "Great Answer!"
                                            "PARTIAL" -> "Almost There!"
                                            else -> "Let's Learn Together"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            IconButton(onClick = onSpeak, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Read aloud",
                                    tint = MarigoldPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (message.isFromTeacher) MaterialTheme.colorScheme.onSurface else Color.White
                )

                if (message.explanation.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = message.explanation,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (message.example.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TurmericContainer.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                            .padding(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lightbulb,
                            contentDescription = "Everyday example",
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = message.example,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF4A2E00)
                        )
                    }
                }

                if (message.nextQuestion.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PeacockContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Question: ${message.nextQuestion}",
                            style = MaterialTheme.typography.titleSmall,
                            color = PeacockTeal,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.LanguageCapability
import com.example.data.ai.VideoDurationOption
import com.example.data.voice.LiveVoiceState
import com.example.data.voice.LiveVoiceStatus
import com.example.ui.components.BoliGuruTeacherAvatar
import com.example.ui.components.LanguagePickerBottomSheet
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.LivePhotoLessonStudioCard
import com.example.ui.components.LiveTextbookPhotoPromptCard
import com.example.ui.components.SafeInAppYouTubePlayer
import com.example.ui.theme.BerryPlum
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldContainer
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveVoiceScreen(
    state: LiveVoiceState,
    language: LanguageCapability,
    classLevel: Int,
    boardShortName: String,
    isOnline: Boolean,
    autoStartOnLaunch: Boolean = true,
    isRootLaunchScreen: Boolean = false,
    onBack: () -> Unit,
    onOpenClassroomHome: () -> Unit,
    onStartLive: (topicHint: String?) -> Unit,
    onStopLive: () -> Unit,
    onSendLiveNudge: (String) -> Unit,
    onToggleSpeakerphone: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSubmitTextbookPhoto: (Bitmap) -> Unit,
    onSelectLessonMediaMode: (String) -> Unit,
    onSelectVideoDuration: (VideoDurationOption) -> Unit,
    onCreateAiVideo: (VideoDurationOption) -> Unit,
    onReplayPhotoAudio: () -> Unit,
    onSpeakNarration: (String) -> Unit,
    onClearPhotoLesson: () -> Unit
) {
    val context = LocalContext.current
    var selectedTopic by remember { mutableStateOf<String?>(null) }
    var liveTextNudge by remember { mutableStateOf("") }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showInlineCamera by remember { mutableStateOf(false) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var hasAutoTriggered by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionMessage = null
            onStartLive(selectedTopic)
        } else {
            permissionMessage = "Please allow Microphone permission so Boli-Guru can talk with you automatically!"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionMessage = null
            showInlineCamera = true
        } else {
            permissionMessage = "Allow Camera permission to snap your textbook page, or tap Gallery instead!"
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeBitmapFromUri(context, uri)?.let { bmp ->
                showInlineCamera = false
                onSubmitTextbookPhoto(bmp)
            }
        }
    }

    // ZERO-CLICK AUTO-LAUNCH: Automatically starts the live voice assistant as soon as the app opens!
    LaunchedEffect(autoStartOnLaunch, isOnline, language.code, state.status) {
        if (autoStartOnLaunch && !hasAutoTriggered && isOnline && state.status == LiveVoiceStatus.IDLE) {
            hasAutoTriggered = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onStartLive(selectedTopic)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { onStopLive() }
    }

    BackHandler(enabled = showInlineCamera) {
        showInlineCamera = false
    }

    if (showInlineCamera) {
        CameraXCaptureView(
            onPhotoCaptured = { bmp ->
                showInlineCamera = false
                onSubmitTextbookPhoto(bmp)
            },
            onCancel = { showInlineCamera = false },
            onError = { err ->
                showInlineCamera = false
                permissionMessage = err
            },
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    if (showLanguagePicker) {
        LanguagePickerBottomSheet(
            selectedCode = language.code,
            onSelect = {
                onSelectLanguage(it.code)
                if (state.status == LiveVoiceStatus.LIVE_ACTIVE) {
                    onStopLive()
                    hasAutoTriggered = false
                }
            },
            onDismiss = { showLanguagePicker = false }
        )
    }

    val isLive = state.status == LiveVoiceStatus.LIVE_ACTIVE
    val isConnecting = state.status == LiveVoiceStatus.CONNECTING

    val infiniteTransition = rememberInfiniteTransition(label = "live_waves")
    val waveScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_wave_scale"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isRootLaunchScreen) "Boli-Guru Live" else "Live Voice Teacher",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    if (isRootLaunchScreen) {
                        TextButton(
                            onClick = {
                                onStopLive()
                                onOpenClassroomHome()
                            },
                            modifier = Modifier.testTag("live_open_classroom_home_button")
                        ) {
                            Icon(Icons.Filled.Apps, contentDescription = "Open all tools", tint = PeacockTeal)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("All Tools", color = PeacockTeal)
                        }
                    } else {
                        IconButton(
                            onClick = {
                                onStopLive()
                                onBack()
                            },
                            modifier = Modifier.testTag("live_voice_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (isLive) {
                        IconButton(
                            onClick = onToggleSpeakerphone,
                            modifier = Modifier.testTag("live_voice_speaker_toggle")
                        ) {
                            Icon(
                                imageVector = if (state.speakerphoneEnabled) {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                },
                                contentDescription = if (state.speakerphoneEnabled) "Speaker on" else "Speaker off",
                                tint = PeacockTeal
                            )
                        }
                    }
                    LanguageSelectorPill(
                        language = language,
                        onClick = { showLanguagePicker = true },
                        testTagName = "live_voice_language_pill"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = PeacockContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, PeacockTeal.copy(alpha = 0.4f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalance,
                            contentDescription = null,
                            tint = PeacockTeal,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Synced: Class $classLevel • $boardShortName",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = PeacockTeal
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isLive) PeacockContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (isLive) PeacockTeal else MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = when {
                            !isOnline -> "Offline — Open All Tools for offline lessons"
                            state.handsFreeLoopActive && state.handsFreePhaseLabel.isNotBlank() -> state.handsFreePhaseLabel
                            isLive -> "HANDS-FREE LIVE • Just speak (${language.nativeName})"
                            isConnecting -> "Boli-Guru is greeting you..."
                            else -> "Ready in ${language.nativeName}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isLive) PeacockTeal else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                Text(
                    text = language.whatLearnedPrompt,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    color = MarigoldPrimary
                )
                Text(
                    text = if (isLive) {
                        "No need to tap anything! Just answer aloud — Boli-Guru listens and asks the next question automatically."
                    } else {
                        "Boli-Guru starts automatically and asks what you learned in school today."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Central Animated Teacher + Live Wave Rings
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(204.dp)) {
                    if (isLive) {
                        Box(
                            modifier = Modifier
                                .size(196.dp)
                                .scale(waveScale)
                                .clip(CircleShape)
                                .background(PeacockTeal.copy(alpha = 0.14f))
                        )
                        Box(
                            modifier = Modifier
                                .size(156.dp)
                                .scale(1f + (waveScale - 1f) * 0.6f)
                                .clip(CircleShape)
                                .background(MarigoldBright.copy(alpha = 0.18f))
                        )
                    }
                    BoliGuruTeacherAvatar(
                        isSpeaking = isLive,
                        isListening = isLive,
                        size = 122.dp
                    )
                }

                // Inline Textbook Photo -> Voice-Over + Priority #1 Internet + Priority #2 10s/20s/30s AI Video
                val hasPhotoLesson = state.textbookPhotoBitmap != null || state.isAnalyzingTextbookPhoto || state.photoLessonResult != null
                if (hasPhotoLesson) {
                    LivePhotoLessonStudioCard(
                        state = state,
                        language = language,
                        boardShortName = boardShortName,
                        onSelectMediaMode = onSelectLessonMediaMode,
                        onSelectVideoDuration = onSelectVideoDuration,
                        onCreateAiVideo = onCreateAiVideo,
                        onReplayAudio = onReplayPhotoAudio,
                        onSpeakNarration = onSpeakNarration,
                        onClearLesson = onClearPhotoLesson
                    )
                } else {
                    // PRIORITY #1 for spoken story/poem/lesson requests (even without taking a photo!)
                    val spokenEdu = state.educationalResource
                    if (state.isSearchingResources) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PeacockContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = PeacockTeal,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Priority #1: Finding Class $classLevel ($boardShortName) videos & notes...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PeacockTeal
                                )
                            }
                        }
                    } else if (spokenEdu != null) {
                        if (spokenEdu.crossCheckVerified && spokenEdu.verifiedVideos.isNotEmpty()) {
                            SafeInAppYouTubePlayer(
                                verifiedVideos = spokenEdu.verifiedVideos,
                                topicTitle = spokenEdu.verifiedVideos.first().title,
                                classLevel = spokenEdu.classLevel,
                                boardShortName = spokenEdu.boardShortName.ifBlank { boardShortName }
                            )
                        }
                        if (spokenEdu.studySummary.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Text(
                                        text = "Google Study Info (Class $classLevel • $boardShortName)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = BerryPlum
                                    )
                                    Text(
                                        text = spokenEdu.studySummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Always-ready Textbook Photo Capture Card (highlights when child can't explain!)
                LiveTextbookPhotoPromptCard(
                    language = language,
                    highlighted = state.suggestPhotoPrompt,
                    enabled = isOnline && !state.isAnalyzingTextbookPhoto,
                    onTakePhotoClick = {
                        val camGranted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (camGranted) {
                            showInlineCamera = true
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onPickGalleryClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )

                // Live conversation log (shown when hands-free fallback loop runs or turns occur)
                if (state.liveTranscriptLog.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        state.liveTranscriptLog.takeLast(4).forEach { (isTeacher, line) ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isTeacher) MaterialTheme.colorScheme.surface else MarigoldContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (isTeacher) MaterialTheme.colorScheme.outline else MarigoldPrimary.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (isTeacher) "Boli-Guru" else "You",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isTeacher) PeacockTeal else MarigoldPrimary
                                    )
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                } else if (state.sessionNotes.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            state.sessionNotes.forEach { note ->
                                Text(
                                    text = "• $note",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (isLive) {
                    val liveNudges = listOf(
                        "Explain with an Indian example",
                        "Ask me another question",
                        "Tell a short story about this",
                        "Speak a little slower"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(liveNudges) { nudge ->
                            AssistChip(
                                onClick = { onSendLiveNudge(nudge) },
                                label = { Text(nudge) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = liveTextNudge,
                            onValueChange = { liveTextNudge = it },
                            placeholder = { Text("Or type your answer here...") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_voice_text_nudge_input")
                        )
                        IconButton(
                            onClick = {
                                val text = liveTextNudge.trim()
                                if (text.isNotEmpty()) {
                                    liveTextNudge = ""
                                    onSendLiveNudge(text)
                                }
                            },
                            modifier = Modifier.testTag("live_voice_text_nudge_send")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send answer", tint = PeacockTeal)
                        }
                    }
                } else {
                    val topics = listOf("Today's School Day", "Plants & Nature", "Water Cycle", "Math Tables", "English Words")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(topics) { topic ->
                            FilterChip(
                                selected = selectedTopic == topic,
                                onClick = { selectedTopic = if (selectedTopic == topic) null else topic },
                                label = { Text(topic) },
                                enabled = !isConnecting
                            )
                        }
                    }
                }

                val errorText = permissionMessage ?: state.errorMessage
                if (errorText != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Pause / Restart Live Assistant button (only needed if user wants to pause or restart)
                Surface(
                    onClick = {
                        if (isLive || isConnecting) {
                            onStopLive()
                        } else if (isOnline) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                onStartLive(selectedTopic)
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    enabled = isOnline || isLive || isConnecting,
                    shape = CircleShape,
                    shadowElevation = 10.dp,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(88.dp)
                        .testTag("live_voice_toggle_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.background(
                            Brush.linearGradient(
                                if (isLive) listOf(ErrorCoral, Color(0xFFE53935))
                                else listOf(PeacockTeal, Color(0xFF00BFA5))
                            ),
                            CircleShape
                        )
                    ) {
                        when {
                            isConnecting -> CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
                            isLive -> Icon(Icons.Filled.CallEnd, contentDescription = "Pause live voice assistant", tint = Color.White, modifier = Modifier.size(40.dp))
                            else -> Icon(Icons.Filled.Mic, contentDescription = "Start live voice assistant", tint = Color.White, modifier = Modifier.size(40.dp))
                        }
                    }
                }

                Text(
                    text = when {
                        isConnecting -> "Starting automatically..."
                        isLive -> "Tap red button anytime to pause"
                        else -> "Tap to resume Live Assistant"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

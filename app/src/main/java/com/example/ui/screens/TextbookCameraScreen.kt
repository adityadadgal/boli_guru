package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.LanguageCapability
import com.example.core.LanguageRegistry
import com.example.data.ai.SpeechListeningStatus
import com.example.data.ai.SpeechRecognitionState
import com.example.data.ai.VideoDurationOption
import com.example.data.ai.VoicePlaybackState
import com.example.ui.components.BuiltInAiVideoEditorCard
import com.example.ui.components.SafeInAppYouTubePlayer
import com.example.ui.components.VoicePlaybackControlBar
import com.example.ui.theme.BanyanContainer
import com.example.ui.theme.BanyanGreen
import com.example.ui.theme.BerryPlum
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldContainer
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal
import com.example.ui.theme.TurmericContainer
import com.example.viewmodel.TextbookUiState

private const val TAG = "TextbookCameraScreen"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextbookCameraScreen(
    state: TextbookUiState,
    language: LanguageCapability,
    classLevel: Int,
    boardShortName: String,
    playbackState: VoicePlaybackState,
    speechState: SpeechRecognitionState,
    onBack: () -> Unit,
    onBitmapSelected: (Bitmap?) -> Unit,
    onRotateBitmap: () -> Unit,
    onAnalyzePage: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSelectVideoDuration: (VideoDurationOption) -> Unit,
    onCreateAiVideo: (VideoDurationOption) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplaySpeaking: () -> Unit,
    onStartListening: ((String) -> Unit) -> Unit,
    onStopListening: () -> Unit,
    onAnswerQuizQuestion: (question: String, answer: String) -> Unit
) {
    val context = LocalContext.current
    var showLiveCamera by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraError = null
            showLiveCamera = true
        } else {
            cameraError = "Camera permission is needed to snap a textbook page, or pick an existing photo from Gallery."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            cameraError = "Microphone permission is needed to answer quiz questions by voice."
        }
    }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeBitmapFromUri(context, uri)?.let { bmp ->
                showLiveCamera = false
                onBitmapSelected(bmp)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Textbook Photo Lesson", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Class $classLevel • $boardShortName",
                            style = MaterialTheme.typography.labelMedium,
                            color = PeacockTeal
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("textbook_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home")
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
        ) {
            if (showLiveCamera) {
                CameraXCaptureView(
                    onPhotoCaptured = { bitmap ->
                        showLiveCamera = false
                        onBitmapSelected(bitmap)
                    },
                    onCancel = { showLiveCamera = false },
                    onError = { msg ->
                        showLiveCamera = false
                        cameraError = msg
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .widthIn(max = 700.dp)
                        .fillMaxSize()
                ) {
                    item {
                        VoicePlaybackControlBar(
                            playbackState = playbackState,
                            onStop = onStopSpeaking,
                            onReplay = onReplaySpeaking
                        )
                    }

                    // Camera / Gallery action buttons
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = "Don't remember what teacher taught? Snap a textbook page!",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.CAMERA
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                showLiveCamera = true
                                            } else {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MarigoldPrimary),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
                                            .testTag("textbook_open_camera_button")
                                    ) {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Open Camera")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
                                            .testTag("textbook_pick_photo_button")
                                    ) {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Upload Photo")
                                    }
                                }
                            }
                        }
                    }

                    val errorToShow = cameraError ?: state.errorMessage
                    if (errorToShow != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorToShow,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    // Selected photo preview + Rotate + Submit
                    val bitmap = state.selectedBitmap
                    if (bitmap != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(230.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Color.Black.copy(alpha = 0.06f))
                                    ) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "Captured textbook page preview",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .rotate(state.rotationDegrees)
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedButton(
                                            onClick = onRotateBitmap,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .height(50.dp)
                                                .testTag("textbook_rotate_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate page")
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Rotate")
                                        }
                                        Button(
                                            onClick = onAnalyzePage,
                                            enabled = !state.isAnalyzing,
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = PeacockTeal),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp)
                                                .testTag("textbook_analyze_button")
                                        ) {
                                            if (state.isAnalyzing) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.5.dp,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text("Reading Textbook...")
                                            } else {
                                                Icon(Icons.Filled.AutoStories, contentDescription = null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Teach Me in ${language.nativeName}")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // AI Learning Result
                    val result = state.result
                    if (result != null) {
                        if (!result.imageReadable) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = TurmericContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.Warning, contentDescription = null, tint = MarigoldPrimary)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Photo is a bit blurry", style = MaterialTheme.typography.titleMedium)
                                        }
                                        Text(
                                            text = result.guidanceIfUnreadable.ifBlank {
                                                "Please hold the phone steady over the page in bright light and take another photo."
                                            },
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Button(
                                            onClick = { onBitmapSelected(null) },
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Take Another Photo")
                                        }
                                    }
                                }
                            }
                        } else {
                            val detectedLang = LanguageRegistry.findExactByCodeOrName(result.detectedLanguageCode)
                                ?: language

                            // IMMEDIATE VOICE-OVER CARD RIGHT BELOW THE PHOTO
                            item {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MarigoldContainer,
                                    border = BorderStroke(1.5.dp, MarigoldPrimary.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "VOICE-OVER • ${detectedLang.nativeName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MarigoldPrimary
                                                )
                                                Text(
                                                    text = LanguageRegistry.howToReciteHeading(detectedLang, result.contentType),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF4A1900)
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    val voiceOverText = buildString {
                                                        if (result.howToSayIt.isNotBlank()) append(result.howToSayIt.trim())
                                                        if (result.explanation.isNotBlank()) {
                                                            if (isNotEmpty()) append(" ")
                                                            append(result.explanation.trim())
                                                        }
                                                    }.ifBlank { "${result.spokenGreeting} ${result.explanation}" }
                                                    onSpeakText(voiceOverText)
                                                },
                                                shape = RoundedCornerShape(14.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = MarigoldPrimary),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("textbook_voice_over_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = "Play voice-over"
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Listen")
                                            }
                                        }
                                        if (result.howToSayIt.isNotBlank()) {
                                            Text(
                                                text = result.howToSayIt,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color(0xFF4A1900)
                                            )
                                        }
                                    }
                                }
                            }

                            // PRIORITY #1: INTERNET SOURCES (GOOGLE & YOUTUBE — CLASS + EDUCATION BOARD)
                            val eduResource = state.educationalResource
                            if (state.isSearchingResources) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = PeacockContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                color = PeacockTeal,
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                text = "Priority #1: Searching Google & YouTube for Class $classLevel ($boardShortName)...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PeacockTeal
                                            )
                                        }
                                    }
                                }
                            } else if (eduResource != null) {
                                if (eduResource.crossCheckVerified && eduResource.verifiedVideos.isNotEmpty()) {
                                    item {
                                        SafeInAppYouTubePlayer(
                                            verifiedVideos = eduResource.verifiedVideos,
                                            topicTitle = result.detectedTopic,
                                            classLevel = eduResource.classLevel,
                                            boardShortName = eduResource.boardShortName.ifBlank { boardShortName }
                                        )
                                    }
                                }
                                if (eduResource.studySummary.isNotBlank()) {
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(14.dp)
                                            ) {
                                                Text(
                                                    text = "Google Study Info (Class $classLevel • $boardShortName)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = BerryPlum
                                                )
                                                Text(
                                                    text = eduResource.studySummary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // PRIORITY #2: BUILT-IN AI VIDEO CREATOR (10s / 20s / 30s) RIGHT UNDER PHOTO
                            item {
                                BuiltInAiVideoEditorCard(
                                    contentTypeLabel = result.contentType.lowercase().ifBlank { "lesson" },
                                    selectedDuration = state.selectedVideoDuration,
                                    isGenerating = state.isGeneratingAiVideo,
                                    statusMessage = state.aiVideoStatus,
                                    videoResult = state.aiVideoResult,
                                    language = detectedLang,
                                    errorMessage = state.aiVideoError,
                                    onSelectDuration = onSelectVideoDuration,
                                    onCreateOrRegenerateVideo = onCreateAiVideo,
                                    onSpeakNarration = { script ->
                                        onSpeakText(script.ifBlank { result.howToSayIt.ifBlank { result.explanation } })
                                    }
                                )
                            }

                            item {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = result.detectedSubject.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PeacockTeal,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = result.detectedTopic,
                                                    style = MaterialTheme.typography.headlineSmall
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    val spoken = when (state.activeTab) {
                                                        1 -> result.story
                                                        2 -> result.quizQuestions.firstOrNull().orEmpty()
                                                        else -> "${result.spokenGreeting} ${result.explanation}"
                                                    }
                                                    onSpeakText(spoken)
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = "Listen to lesson",
                                                    tint = MarigoldPrimary,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))
                                        TabRow(selectedTabIndex = state.activeTab) {
                                            Tab(selected = state.activeTab == 0, onClick = { onSelectTab(0) }, text = { Text("Explain") })
                                            Tab(selected = state.activeTab == 1, onClick = { onSelectTab(1) }, text = { Text("Story") })
                                            Tab(selected = state.activeTab == 2, onClick = { onSelectTab(2) }, text = { Text("Quiz") })
                                        }
                                        Spacer(modifier = Modifier.height(14.dp))

                                        when (state.activeTab) {
                                            0 -> {
                                                Text(result.spokenGreeting, style = MaterialTheme.typography.titleMedium, color = MarigoldPrimary)
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(result.explanation, style = MaterialTheme.typography.bodyLarge)
                                                if (result.extractedTextSummary.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(10.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(14.dp),
                                                        color = MaterialTheme.colorScheme.surfaceVariant
                                                    ) {
                                                        Text(
                                                            text = "Page Summary: ${result.extractedTextSummary}",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            modifier = Modifier.padding(12.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            1 -> {
                                                Text(result.story, style = MaterialTheme.typography.bodyLarge)
                                                Spacer(modifier = Modifier.height(12.dp))
                                                Button(
                                                    onClick = { onSpeakText(result.story) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MarigoldBright),
                                                    shape = RoundedCornerShape(16.dp)
                                                ) {
                                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text("Narrate This Story")
                                                }
                                            }
                                            2 -> {
                                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    result.quizQuestions.forEachIndexed { idx, q ->
                                                        Surface(
                                                            shape = RoundedCornerShape(16.dp),
                                                            color = PeacockContainer.copy(alpha = 0.55f),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Column(modifier = Modifier.padding(12.dp)) {
                                                                Text("Q${idx + 1}. $q", style = MaterialTheme.typography.titleSmall)
                                                                Spacer(modifier = Modifier.height(8.dp))
                                                                Button(
                                                                    onClick = {
                                                                        if (speechState.status == SpeechListeningStatus.LISTENING) {
                                                                            onStopListening()
                                                                        } else {
                                                                            val granted = ContextCompat.checkSelfPermission(
                                                                                context,
                                                                                Manifest.permission.RECORD_AUDIO
                                                                            ) == PackageManager.PERMISSION_GRANTED
                                                                            if (granted) {
                                                                                onStartListening { ans -> onAnswerQuizQuestion(q, ans) }
                                                                            } else {
                                                                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                                            }
                                                                        }
                                                                    },
                                                                    shape = RoundedCornerShape(14.dp),
                                                                    colors = ButtonDefaults.buttonColors(containerColor = PeacockTeal)
                                                                ) {
                                                                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                                                    Spacer(modifier = Modifier.width(6.dp))
                                                                    Text(
                                                                        if (speechState.status == SpeechListeningStatus.LISTENING) "Stop & Send"
                                                                        else "Speak Your Answer"
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }

                                                    if (state.isEvaluatingAnswer) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Text("Checking your answer...")
                                                        }
                                                    }

                                                    state.evaluationFeedback?.let { eval ->
                                                        Surface(
                                                            shape = RoundedCornerShape(16.dp),
                                                            color = BanyanContainer,
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Column(modifier = Modifier.padding(14.dp)) {
                                                                Text(
                                                                    text = "${eval.result} • ${eval.feedback}",
                                                                    style = MaterialTheme.typography.titleSmall,
                                                                    color = BanyanGreen
                                                                )
                                                                if (eval.gentleExplanation.isNotBlank()) {
                                                                    Spacer(modifier = Modifier.height(4.dp))
                                                                    Text(eval.gentleExplanation, style = MaterialTheme.typography.bodyMedium)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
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
fun CameraXCaptureView(
    onPhotoCaptured: (Bitmap) -> Unit,
    onCancel: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember { ImageCapture.Builder().build() }
    var isCapturing by remember { mutableStateOf(false) }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageCapture
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "CameraX bind failed", e)
                        onError("Camera unavailable on this device. Please use Upload Photo instead.")
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(vertical = 20.dp, horizontal = 16.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = BorderStroke(1.dp, Color.White)
            ) {
                Text("Cancel")
            }

            Button(
                onClick = {
                    if (isCapturing) return@Button
                    isCapturing = true
                    imageCapture.takePicture(
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val bmp = imageProxyToBitmap(image)
                                image.close()
                                isCapturing = false
                                if (bmp != null) onPhotoCaptured(bmp)
                                else onError("Could not capture photo. Try again.")
                            }

                            override fun onError(exception: ImageCaptureException) {
                                isCapturing = false
                                onError(exception.localizedMessage ?: "Camera capture failed.")
                            }
                        }
                    )
                },
                enabled = !isCapturing,
                colors = ButtonDefaults.buttonColors(containerColor = MarigoldBright),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .height(56.dp)
                    .testTag("camera_shutter_button")
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = "Capture textbook page")
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isCapturing) "Capturing..." else "Snap Page")
            }
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    val buffer = image.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rotation = image.imageInfo.rotationDegrees
    if (rotation == 0) return raw
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
}

@Suppress("DEPRECATION")
fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    }.getOrNull()
}

package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.LanguageCapability
import com.example.data.ai.SpeechListeningStatus
import com.example.data.ai.SpeechRecognitionState
import com.example.data.ai.VoicePlaybackState
import com.example.ui.components.VoicePlaybackControlBar
import com.example.ui.theme.BanyanContainer
import com.example.ui.theme.BanyanGreen
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.TurmericContainer
import com.example.viewmodel.HomeworkUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeworkSolverScreen(
    state: HomeworkUiState,
    language: LanguageCapability,
    playbackState: VoicePlaybackState,
    speechState: SpeechRecognitionState,
    onBack: () -> Unit,
    onSetImage: (Bitmap?) -> Unit,
    onSolve: (String) -> Unit,
    onStartListening: ((String) -> Unit) -> Unit,
    onStopListening: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplaySpeaking: () -> Unit
) {
    val context = LocalContext.current
    var questionText by remember { mutableStateOf("") }
    var showCamera by remember { mutableStateOf(false) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionMessage = null
            onStartListening { transcript ->
                questionText = transcript
                onSolve(transcript)
            }
        } else {
            permissionMessage = "Microphone permission needed to speak your question."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionMessage = null
            showCamera = true
        } else {
            permissionMessage = "Camera permission needed to snap homework, or pick a photo."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeBitmapFromUri(context, uri)?.let { onSetImage(it) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ask Boli-Guru (Homework)", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("homework_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            if (showCamera) {
                CameraXCaptureView(
                    onPhotoCaptured = { bmp ->
                        showCamera = false
                        onSetImage(bmp)
                    },
                    onCancel = { showCamera = false },
                    onError = { msg ->
                        showCamera = false
                        permissionMessage = msg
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

                    // Input Card: Voice + Photo + Text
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
                                    text = "Speak or snap any Math, Science, or English homework question!",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                OutlinedTextField(
                                    value = questionText,
                                    onValueChange = { questionText = it },
                                    placeholder = { Text("e.g., 24 x 6 = ? or Why does rain fall?") },
                                    minLines = 2,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("homework_question_input")
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            if (speechState.status == SpeechListeningStatus.LISTENING) {
                                                onStopListening()
                                            } else {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    onStartListening { transcript ->
                                                        questionText = transcript
                                                        onSolve(transcript)
                                                    }
                                                } else {
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("homework_mic_button")
                                    ) {
                                        Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (speechState.status == SpeechListeningStatus.LISTENING) "Stop" else "Speak"
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.CAMERA
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) showCamera = true
                                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.testTag("homework_camera_button")
                                    ) {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = "Snap question", modifier = Modifier.size(18.dp))
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.testTag("homework_gallery_button")
                                    ) {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = "Pick question photo", modifier = Modifier.size(18.dp))
                                    }
                                }

                                state.questionImage?.let { bmp ->
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Attached homework photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(150.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                        )
                                        IconButton(
                                            onClick = { onSetImage(null) },
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove photo", tint = Color.White)
                                        }
                                    }
                                }

                                Button(
                                    onClick = { onSolve(questionText) },
                                    enabled = !state.isSolving,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SkyBlue),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("homework_solve_button")
                                ) {
                                    if (state.isSolving) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Preparing Step-by-Step Solution...")
                                    } else {
                                        Icon(Icons.Filled.Psychology, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Explain Step by Step (${language.nativeName})")
                                    }
                                }
                            }
                        }
                    }

                    val errorText = permissionMessage ?: state.errorMessage
                    if (errorText != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    // Step-by-Step Solution Result
                    state.result?.let { hw ->
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(18.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = SkyContainer
                                        ) {
                                            Text(
                                                text = "${hw.subject} • Class ${hw.classLevel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = SkyBlue,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                            )
                                        }
                                        IconButton(onClick = { onSpeakText("${hw.spokenSummary} ${hw.practiceQuestion}") }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "Listen to homework walkthrough",
                                                tint = MarigoldPrimary
                                            )
                                        }
                                    }

                                    Text(hw.questionUnderstood, style = MaterialTheme.typography.titleLarge)

                                    if (hw.givenInfo.isNotBlank()) {
                                        HomeworkSectionBox("Given Information", hw.givenInfo, MaterialTheme.colorScheme.surfaceVariant)
                                    }
                                    if (hw.requiredMethod.isNotBlank()) {
                                        HomeworkSectionBox("How We Solve It", hw.requiredMethod, PeacockContainer.copy(alpha = 0.6f))
                                    }

                                    Text("Step-by-Step Solution", style = MaterialTheme.typography.titleMedium, color = SkyBlue)
                                    hw.steps.forEachIndexed { idx, step ->
                                        Row(verticalAlignment = Alignment.Top) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = SkyBlue,
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${idx + 1}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(step, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                        }
                                    }

                                    if (hw.finalAnswer.isNotBlank()) {
                                        HomeworkSectionBox("Final Answer", hw.finalAnswer, BanyanContainer)
                                    }

                                    if (hw.everydayExample.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = TurmericContainer,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(modifier = Modifier.padding(12.dp)) {
                                                Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = Color(0xFFB45309))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(hw.everydayExample, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                    }

                                    if (hw.practiceQuestion.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = PeacockContainer,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Text(
                                                    text = "Now You Try!",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = PeacockTeal,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(hw.practiceQuestion, style = MaterialTheme.typography.bodyLarge)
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
private fun HomeworkSectionBox(title: String, body: String, containerColor: Color) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(3.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

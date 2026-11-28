package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.LanguageCapability
import com.example.data.ai.SpeechListeningStatus
import com.example.data.ai.SpeechRecognitionState
import com.example.data.ai.VoicePlaybackState
import com.example.data.ai.VoicePlaybackStatus
import com.example.data.firestore.QuizDifficulty
import com.example.ui.components.BoliGuruTeacherAvatar
import com.example.ui.components.GiantVoiceMicButton
import com.example.ui.components.VoicePlaybackControlBar
import com.example.ui.theme.BanyanContainer
import com.example.ui.theme.BanyanGreen
import com.example.ui.theme.BerryContainer
import com.example.ui.theme.BerryPlum
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldContainer
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.OnTurmericContainer
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal
import com.example.ui.theme.TurmericContainer
import com.example.ui.theme.TurmericGold
import com.example.viewmodel.QuizUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceQuizScreen(
    state: QuizUiState,
    language: LanguageCapability,
    classLevel: Int,
    boardShortName: String,
    playbackState: VoicePlaybackState,
    speechState: SpeechRecognitionState,
    onBack: () -> Unit,
    onSelectBookPhoto: (Bitmap?) -> Unit,
    onRotateBookPhoto: () -> Unit,
    onStartBookPhotoQuiz: (QuizDifficulty) -> Unit,
    onStartQuiz: (subject: String, topic: String, difficulty: QuizDifficulty) -> Unit,
    onSelectOption: (Int) -> Unit,
    onReadQuestionAndOptions: () -> Unit,
    onReadSingleOption: (Int) -> Unit,
    onSubmitAnswer: (String) -> Unit,
    onNextQuestion: () -> Unit,
    onRetryMissedQuestions: () -> Unit,
    onResetQuiz: () -> Unit,
    onStartListening: ((String) -> Unit) -> Unit,
    onStopListening: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplaySpeaking: () -> Unit
) {
    val context = LocalContext.current
    var selectedSubject by remember { mutableStateOf("Marathi / Language") }
    var topicText by remember { mutableStateOf("Story & Poem") }
    var selectedDifficulty by remember { mutableStateOf(QuizDifficulty.EASY) }
    var typedAnswer by remember { mutableStateOf("") }
    var showHint by remember { mutableStateOf(false) }
    var showRecap by remember { mutableStateOf(false) }
    var showInlineCamera by remember { mutableStateOf(false) }
    var permissionNotice by remember { mutableStateOf<String?>(null) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionNotice = null
            onStartListening { spoken -> onSubmitAnswer(spoken) }
        } else {
            permissionNotice = "Allow microphone permission to speak answers, or just tap one of the big answer cards!"
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionNotice = null
            showInlineCamera = true
        } else {
            permissionNotice = "Allow Camera permission to snap your book page, or use Upload Photo!"
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeBitmapFromUri(context, uri)?.let { bmp ->
                showInlineCamera = false
                permissionNotice = null
                onSelectBookPhoto(bmp)
            }
        }
    }

    BackHandler(enabled = showInlineCamera) {
        showInlineCamera = false
    }

    if (showInlineCamera) {
        CameraXCaptureView(
            onPhotoCaptured = { bmp ->
                showInlineCamera = false
                onSelectBookPhoto(bmp)
            },
            onCancel = { showInlineCamera = false },
            onError = { err ->
                showInlineCamera = false
                permissionNotice = err
            },
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Play a Quiz", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Class $classLevel • $boardShortName",
                            style = MaterialTheme.typography.labelMedium,
                            color = PeacockTeal
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("quiz_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.questions.isNotEmpty() || state.isFinished) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = TurmericContainer,
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = "Stars earned in quiz",
                                    tint = TurmericGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "+${state.starsEarned}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = OnTurmericContainer
                                )
                            }
                        }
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

                // STATE 1: QUIZ SETUP (HERO BOOK PHOTO STORY/POEM QUIZ + QUICK SUBJECT QUIZ)
                if (state.questions.isEmpty() && !state.isFinished) {
                    // HERO CARD #1: BOOK PHOTO -> STORY / POEM QUIZ MAGIC!
                    item {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, MarigoldPrimary.copy(alpha = 0.55f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(MarigoldPrimary, MarigoldBright)
                                            )
                                        )
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.22f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "BOOK PHOTO QUIZ MAGIC",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White.copy(alpha = 0.92f)
                                            )
                                            Text(
                                                text = "Snap Your Story or Poem Page!",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "Upload today's school page — Boli-Guru turns it into a fun 5-question game!",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.92f)
                                            )
                                        }
                                    }
                                }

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
                                            if (granted) showInlineCamera = true
                                            else cameraLauncher.launch(Manifest.permission.CAMERA)
                                        },
                                        enabled = !state.isLoading,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MarigoldPrimary),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("quiz_take_book_photo_button")
                                    ) {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Take Photo")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        enabled = !state.isLoading,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("quiz_upload_book_photo_button")
                                    ) {
                                        Icon(Icons.Filled.Upload, contentDescription = null, tint = PeacockTeal, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Upload Photo")
                                    }
                                }

                                val bookBitmap = state.bookPhotoBitmap
                                if (bookBitmap != null) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(190.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color.Black.copy(alpha = 0.06f))
                                    ) {
                                        Image(
                                            bitmap = bookBitmap.asImageBitmap(),
                                            contentDescription = "Selected book page for quiz",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .rotate(state.bookPhotoRotation)
                                        )
                                        IconButton(
                                            onClick = { onSelectBookPhoto(null) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.55f))
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove photo", tint = Color.White)
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedButton(
                                            onClick = onRotateBookPhoto,
                                            enabled = !state.isLoading,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.height(52.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate book page")
                                        }
                                        Button(
                                            onClick = { onStartBookPhotoQuiz(selectedDifficulty) },
                                            enabled = !state.isLoading,
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = BerryPlum),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .testTag("quiz_start_from_photo_button")
                                        ) {
                                            if (state.isLoading && state.isFromBookPhoto) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.5.dp,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Reading Story/Poem...")
                                            } else {
                                                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Make Quiz from Book!")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // CARD #2: QUICK SUBJECT & CHAPTER QUIZ (SYNCED TO CLASS + BOARD)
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
                                    text = "Or Pick a Quick Chapter Quiz",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                val subjects = listOf(
                                    "Marathi / Language" to "Poem & Story",
                                    "Science" to "Plants & Water Cycle",
                                    "Mathematics" to "Tables & Addition",
                                    "EVS" to "Animals & Our Village",
                                    "English" to "Words & Sentences"
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    subjects.forEach { (subj, defaultTopic) ->
                                        FilterChip(
                                            selected = selectedSubject == subj,
                                            onClick = {
                                                selectedSubject = subj
                                                topicText = defaultTopic
                                            },
                                            label = { Text(subj) }
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = topicText,
                                    onValueChange = { topicText = it },
                                    label = { Text("Poem, Story, or Chapter Name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quiz_topic_input")
                                )

                                Text("Difficulty Level", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    QuizDifficulty.entries.forEach { diff ->
                                        FilterChip(
                                            selected = selectedDifficulty == diff,
                                            onClick = { selectedDifficulty = diff },
                                            label = {
                                                Text(
                                                    when (diff) {
                                                        QuizDifficulty.EASY -> "Easy"
                                                        QuizDifficulty.MEDIUM -> "Medium"
                                                        QuizDifficulty.CHALLENGING -> "Star"
                                                    }
                                                )
                                            }
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        onStartQuiz(
                                            selectedSubject,
                                            topicText.ifBlank { selectedSubject },
                                            selectedDifficulty
                                        )
                                    },
                                    enabled = !state.isLoading,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PeacockTeal),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("quiz_start_button")
                                ) {
                                    if (state.isLoading && !state.isFromBookPhoto) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Creating Quiz...")
                                    } else {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Start Quick Quiz (${language.nativeName})")
                                    }
                                }
                            }
                        }
                    }
                }

                // STATE 2: ACTIVE INTERACTIVE QUESTION (TAP BIG CARDS OR SPEAK ALOUD!)
                if (state.questions.isNotEmpty() && !state.isFinished) {
                    val currentQ = state.questions.getOrNull(state.currentIndex)
                    if (currentQ != null) {
                        // Visual progress dots + Streak Pill
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Question ${state.currentIndex + 1} of ${state.questions.size}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = BerryPlum
                                    )
                                    if (state.streakCount >= 2) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MarigoldContainer
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.LocalFireDepartment,
                                                    contentDescription = "Streak",
                                                    tint = MarigoldPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "${state.streakCount} Streak!",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MarigoldPrimary
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = state.topic,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Colorful Question Step Dots
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    state.questions.indices.forEach { idx ->
                                        val dotColor = when {
                                            idx < state.currentIndex -> BanyanGreen
                                            idx == state.currentIndex -> BerryPlum
                                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(dotColor)
                                        )
                                    }
                                }
                            }
                        }

                        // Optional Story/Poem Recap bar (especially helpful for Book Photo Quizzes!)
                        if (state.storyOrPoemRecap.isNotBlank()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = PeacockContainer.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, PeacockTeal.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                if (state.bookPhotoBitmap != null) {
                                                    Image(
                                                        bitmap = state.bookPhotoBitmap.asImageBitmap(),
                                                        contentDescription = "Book page thumbnail",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                                        contentDescription = null,
                                                        tint = PeacockTeal
                                                    )
                                                }
                                                Text(
                                                    text = "${state.contentType.lowercase().replaceFirstChar { it.uppercase() }} Recap • ${state.topic}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PeacockTeal
                                                )
                                            }
                                            Row {
                                                IconButton(
                                                    onClick = { onSpeakText(state.storyOrPoemRecap) },
                                                    modifier = Modifier.testTag("quiz_listen_recap_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                        contentDescription = "Listen to story recap",
                                                        tint = PeacockTeal
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = { showRecap = !showRecap },
                                                    shape = RoundedCornerShape(50),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Text(if (showRecap) "Hide" else "Peek")
                                                }
                                            }
                                        }
                                        if (showRecap) {
                                            Text(
                                                text = state.storyOrPoemRecap,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // AUDIO-VISUAL QUESTION CARD WITH ANIMATED AI TEACHER READER
                        item {
                            val isTeacherSpeaking = playbackState.status == VoicePlaybackStatus.SPEAKING ||
                                playbackState.status == VoicePlaybackStatus.SYNTHESIZING
                            val styleLabel = when (currentQ.questionStyle.uppercase()) {
                                "POEM_LINE" -> "Complete the Poem Line"
                                "STORY_WHO" -> "Story Detective"
                                "WORD_MEANING" -> "Word Meaning & Moral"
                                else -> "Audio-Visual Quiz"
                            }
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = BerryContainer.copy(alpha = 0.55f),
                                border = BorderStroke(
                                    width = if (isTeacherSpeaking) 2.dp else 1.5.dp,
                                    color = if (isTeacherSpeaking) MarigoldPrimary else BerryPlum.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(18.dp)
                                ) {
                                    // Live Audio-Visual AI Teacher Header
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        BoliGuruTeacherAvatar(
                                            isSpeaking = isTeacherSpeaking,
                                            size = 56.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.85f)) {
                                                Text(
                                                    text = styleLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = BerryPlum,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = if (isTeacherSpeaking) {
                                                    "Boli-Guru is reading the question & 4 options aloud..."
                                                } else {
                                                    "Tap Read Aloud anytime to hear the question & options!"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isTeacherSpeaking) MarigoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Text(
                                        text = currentQ.question,
                                        style = MaterialTheme.typography.headlineSmall,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Button(
                                            onClick = onReadQuestionAndOptions,
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(containerColor = MarigoldPrimary),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("quiz_hear_question_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Read Question & 4 Options")
                                        }
                                        if (currentQ.hint.isNotBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    showHint = !showHint
                                                    if (showHint) onSpeakText(currentQ.hint)
                                                },
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("quiz_hint_button")
                                            ) {
                                                Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Hint")
                                            }
                                        }
                                    }
                                    if (showHint && currentQ.hint.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = TurmericContainer
                                        ) {
                                            Text(
                                                text = "Hint: ${currentQ.hint}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4 BIG COLORFUL AUDIO-VISUAL OPTION CARDS (A, B, C, D) WITH PER-OPTION SPEAKER ICON
                        if (currentQ.options.size >= 2) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = if (state.latestEvaluation == null) {
                                            "Tap an option (A / B / C / D), tap speaker to hear it, or speak aloud!"
                                        } else {
                                            "4 Answer Options"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val letters = listOf("A", "B", "C", "D")
                                    val badgeColors = listOf(MarigoldPrimary, PeacockTeal, BerryPlum, BanyanGreen)
                                    currentQ.options.take(4).forEachIndexed { idx, optionText ->
                                        val answered = state.latestEvaluation != null
                                        val isCorrectOption = idx == currentQ.correctOptionIndex
                                        val isSelected = state.selectedOptionIndex == idx
                                        val accent = badgeColors.getOrElse(idx) { BerryPlum }

                                        val bgColor = when {
                                            answered && isCorrectOption -> BanyanContainer
                                            answered && isSelected && !isCorrectOption -> MaterialTheme.colorScheme.errorContainer
                                            else -> MaterialTheme.colorScheme.surface
                                        }
                                        val borderColor = when {
                                            answered && isCorrectOption -> BanyanGreen
                                            answered && isSelected && !isCorrectOption -> ErrorCoral
                                            else -> accent.copy(alpha = 0.4f)
                                        }

                                        Surface(
                                            onClick = { if (!answered && !state.isEvaluating) onSelectOption(idx) },
                                            enabled = !answered && !state.isEvaluating,
                                            shape = RoundedCornerShape(18.dp),
                                            color = bgColor,
                                            border = BorderStroke(if (answered && (isCorrectOption || isSelected)) 2.dp else 1.2.dp, borderColor),
                                            shadowElevation = if (!answered) 2.dp else 0.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("quiz_option_$idx")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                answered && isCorrectOption -> BanyanGreen
                                                                answered && isSelected && !isCorrectOption -> ErrorCoral
                                                                else -> accent
                                                            }
                                                        )
                                                ) {
                                                    Text(
                                                        text = letters.getOrElse(idx) { "${idx + 1}" },
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                                Text(
                                                    text = optionText,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (answered && isCorrectOption) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = "Correct option",
                                                        tint = BanyanGreen,
                                                        modifier = Modifier.padding(end = 8.dp)
                                                    )
                                                } else {
                                                    IconButton(
                                                        onClick = { onReadSingleOption(idx) },
                                                        modifier = Modifier.testTag("quiz_option_speak_$idx")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                            contentDescription = "Listen to option ${letters.getOrElse(idx) { idx + 1 }}",
                                                            tint = accent
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // SPEAK OR TYPE ANSWER (Active before answering)
                        if (state.latestEvaluation == null) {
                            item {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    GiantVoiceMicButton(
                                        listeningStatus = speechState.status,
                                        isProcessingAi = state.isEvaluating,
                                        rmsLevel = speechState.rmsLevel,
                                        label = when (speechState.status) {
                                            SpeechListeningStatus.LISTENING -> "Listening... Speak now!"
                                            SpeechListeningStatus.PROCESSING -> "Checking your voice..."
                                            else -> "Or Tap & Speak Your Answer"
                                        },
                                        onClick = {
                                            if (speechState.status == SpeechListeningStatus.LISTENING) {
                                                onStopListening()
                                            } else {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    onStartListening { ans -> onSubmitAnswer(ans) }
                                                } else {
                                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                        },
                                        testTagName = "quiz_mic_button"
                                    )

                                    if (speechState.partialText.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = PeacockContainer
                                        ) {
                                            Text(
                                                text = "Hearing: \"${speechState.partialText}\"",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PeacockTeal,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedTextField(
                                            value = typedAnswer,
                                            onValueChange = { typedAnswer = it },
                                            placeholder = { Text("Or type your answer here...") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("quiz_text_answer_input")
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        IconButton(
                                            onClick = {
                                                if (typedAnswer.isNotBlank()) {
                                                    onSubmitAnswer(typedAnswer)
                                                    typedAnswer = ""
                                                }
                                            },
                                            modifier = Modifier.testTag("quiz_send_answer_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Submit answer", tint = BerryPlum)
                                        }
                                    }
                                }
                            }
                        } else {
                            // Warm Praise & Explanation Card
                            val eval = state.latestEvaluation
                            item {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = when (eval.result) {
                                        "CORRECT" -> BanyanContainer
                                        "PARTIAL" -> TurmericContainer
                                        else -> MarigoldContainer
                                    },
                                    border = BorderStroke(
                                        1.5.dp,
                                        when (eval.result) {
                                            "CORRECT" -> BanyanGreen
                                            "PARTIAL" -> TurmericGold
                                            else -> MarigoldPrimary
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(18.dp)
                                    ) {
                                        Text(
                                            text = when (eval.result) {
                                                "CORRECT" -> "Wonderful! You Got It Right!"
                                                "PARTIAL" -> "Good Try! Almost There!"
                                                else -> "Nice Effort! Let's Learn Together!"
                                            },
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (eval.result == "CORRECT") BanyanGreen else MarigoldPrimary
                                        )
                                        if (state.submittedAnswerText.isNotBlank()) {
                                            Text(
                                                text = "Your answer: ${state.submittedAnswerText}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(eval.feedback, style = MaterialTheme.typography.bodyLarge)
                                        if (eval.gentleExplanation.isNotBlank()) {
                                            Text(eval.gentleExplanation, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Button(
                                            onClick = {
                                                showHint = false
                                                showRecap = false
                                                onNextQuestion()
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = PeacockTeal),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("quiz_next_question_button")
                                        ) {
                                            Text(
                                                if (state.currentIndex + 1 >= state.questions.size) "See My Stars & Summary"
                                                else "Next Question"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // STATE 3: QUIZ SUMMARY CELEBRATION
                if (state.isFinished) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, TurmericGold),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(22.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = "Quiz trophy",
                                    tint = TurmericGold,
                                    modifier = Modifier.size(64.dp)
                                )
                                Text(
                                    text = "Quiz Complete!",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MarigoldPrimary
                                )
                                Text(
                                    text = "${state.topic} • +${state.starsEarned} Stars Earned!",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PeacockTeal,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    QuizStatPill("Correct", "${state.correctCount}", BanyanContainer, BanyanGreen)
                                    QuizStatPill("Partial", "${state.partialCount}", TurmericContainer, Color(0xFFB45309))
                                    QuizStatPill("Revise", "${state.incorrectCount}", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.error)
                                }

                                if (state.conceptsUnderstood.isNotEmpty()) {
                                    Text(
                                        text = "Mastered: ${state.conceptsUnderstood.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BanyanGreen,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                if (state.conceptsToRevise.isNotEmpty()) {
                                    Text(
                                        text = "Let's Revise Next: ${state.conceptsToRevise.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MarigoldPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                if (state.missedQuestions.isNotEmpty()) {
                                    Button(
                                        onClick = {
                                            showHint = false
                                            showRecap = false
                                            onRetryMissedQuestions()
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MarigoldPrimary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("quiz_retry_missed_button")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Practice ${state.missedQuestions.size} Missed Question(s) Again")
                                    }
                                }

                                Button(
                                    onClick = {
                                        showHint = false
                                        showRecap = false
                                        onResetQuiz()
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BerryPlum),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("quiz_play_another_button")
                                ) {
                                    Text("Snap Next Book Page or Play Another Quiz")
                                }
                            }
                        }
                    }
                }

                // Clear error notice — now also surfaces speech recognition errors!
                val err = permissionNotice ?: speechState.errorMessage ?: state.errorMessage
                if (err != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizStatPill(label: String, value: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(16.dp), color = bg) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = fg, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

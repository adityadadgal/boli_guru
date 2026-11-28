package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop169
import androidx.compose.material.icons.filled.CropPortrait
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.LanguageCapability
import com.example.data.ai.GeneratedVideoResult
import com.example.data.ai.SpeechListeningStatus
import com.example.data.ai.SpeechRecognitionState
import com.example.data.ai.VIDEO_INTERACTIONS_MODEL
import com.example.data.ai.VideoAspectRatio
import com.example.ui.theme.BanyanContainer
import com.example.ui.theme.BanyanGreen
import com.example.ui.theme.BerryContainer
import com.example.ui.theme.BerryPlum
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal
import com.example.viewmodel.VideoStudioUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoStudioScreen(
    state: VideoStudioUiState,
    language: LanguageCapability,
    speechState: SpeechRecognitionState,
    onBack: () -> Unit,
    onSelectAspectRatio: (VideoAspectRatio) -> Unit,
    onSetSourcePhoto: (Bitmap?) -> Unit,
    onGenerateTextToVideo: (prompt: String) -> Unit,
    onAnimatePhotoToVideo: (motionPrompt: String) -> Unit,
    onStartListening: ((String) -> Unit) -> Unit,
    onStopListening: () -> Unit,
    onSpeakNarration: (String) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }
    var textPrompt by remember { mutableStateOf("") }
    var motionPrompt by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }

    val isListening = speechState.status == SpeechListeningStatus.LISTENING

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = decodeBitmapFromUri(context, uri)
            onSetSourcePhoto(bmp)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micNotice = null
            onStartListening { spoken ->
                if (activeTab == 0) textPrompt = spoken else motionPrompt = spoken
            }
        } else {
            micNotice = "Allow microphone permission to describe your video by voice."
        }
    }

    val textVideoSuggestions = listOf(
        "Monsoon rain falling gently on green Indian village paddy fields",
        "A tiny mango seed sprouting and growing into a leafy green tree",
        "Colorful planets orbiting around a bright smiling sun in space",
        "A friendly peacock dancing happily in a sunny garden"
    )

    val photoAnimationSuggestions = listOf(
        "Gently bring this drawing to life with warm sunlight and soft motion",
        "Make the characters smile, wave hello, and move playfully",
        "Add gentle breeze moving the trees and floating clouds in the background"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("AI Video Studio", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Firebase AI Logic • $VIDEO_INTERACTIONS_MODEL",
                            style = MaterialTheme.typography.labelSmall,
                            color = BerryPlum
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("video_studio_back_button")) {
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
                .imePadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                TabRow(selectedTabIndex = activeTab) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("Text to Video") },
                        icon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null) },
                        modifier = Modifier.testTag("video_tab_text_to_video")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("Animate Photo") },
                        icon = { Icon(Icons.Filled.Movie, contentDescription = null) },
                        modifier = Modifier.testTag("video_tab_animate_photo")
                    )
                }

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Aspect Ratio Selector (16:9 Landscape / 9:16 Portrait)
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text("Video Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    VideoAspectRatio.entries.forEach { ratio ->
                                        FilterChip(
                                            selected = state.aspectRatio == ratio,
                                            onClick = { onSelectAspectRatio(ratio) },
                                            enabled = !state.isGenerating,
                                            label = { Text(ratio.label) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (ratio == VideoAspectRatio.LANDSCAPE_16_9) {
                                                        Icons.Filled.Crop169
                                                    } else {
                                                        Icons.Filled.CropPortrait
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("video_ratio_${ratio.apiValue}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (activeTab == 0) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Text("Describe a Learning Video Scene", style = MaterialTheme.typography.titleMedium)

                                    OutlinedTextField(
                                        value = textPrompt,
                                        onValueChange = { textPrompt = it },
                                        placeholder = { Text("e.g., How rain forms from clouds over Indian hills...") },
                                        minLines = 2,
                                        maxLines = 4,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("video_text_prompt_input")
                                    )

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(textVideoSuggestions) { suggestion ->
                                            AssistChip(
                                                onClick = { textPrompt = suggestion },
                                                label = { Text(suggestion.take(36) + if (suggestion.length > 36) "…" else "") }
                                            )
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                if (isListening) {
                                                    onStopListening()
                                                } else {
                                                    val granted = ContextCompat.checkSelfPermission(
                                                        context,
                                                        Manifest.permission.RECORD_AUDIO
                                                    ) == PackageManager.PERMISSION_GRANTED
                                                    if (granted) {
                                                        onStartListening { spoken -> textPrompt = spoken }
                                                    } else {
                                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .height(52.dp)
                                                .testTag("video_voice_prompt_button")
                                        ) {
                                            Icon(
                                                imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                                contentDescription = "Speak video idea",
                                                tint = if (isListening) ErrorCoral else MarigoldPrimary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (isListening) "Stop" else "Speak")
                                        }

                                        Button(
                                            onClick = { onGenerateTextToVideo(textPrompt) },
                                            enabled = !state.isGenerating && textPrompt.isNotBlank(),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = BerryPlum),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .testTag("video_generate_text_button")
                                        ) {
                                            Icon(Icons.Filled.VideoLibrary, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Generate Video")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Text("Upload a Photo to Animate", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Pick a drawing, textbook diagram, or nature photo to turn into an animated clip!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    if (state.sourcePhoto != null) {
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            Image(
                                                bitmap = state.sourcePhoto.asImageBitmap(),
                                                contentDescription = "Selected photo to animate",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(210.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                            )
                                            IconButton(
                                                onClick = { onSetSourcePhoto(null) },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp)
                                                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                                            ) {
                                                Icon(Icons.Filled.Close, contentDescription = "Remove photo", tint = Color.White)
                                            }
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(62.dp)
                                                .testTag("video_pick_photo_button")
                                        ) {
                                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = PeacockTeal)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text("Choose Photo from Gallery")
                                        }
                                    }

                                    OutlinedTextField(
                                        value = motionPrompt,
                                        onValueChange = { motionPrompt = it },
                                        placeholder = { Text("How should this photo move? (e.g., birds flying, clouds drifting)") },
                                        minLines = 2,
                                        maxLines = 3,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("video_motion_prompt_input")
                                    )

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(photoAnimationSuggestions) { tip ->
                                            AssistChip(
                                                onClick = { motionPrompt = tip },
                                                label = { Text(tip.take(36) + "…") }
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = { onAnimatePhotoToVideo(motionPrompt) },
                                        enabled = !state.isGenerating && state.sourcePhoto != null,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MarigoldBright),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .testTag("video_animate_photo_button")
                                    ) {
                                        Icon(Icons.Filled.Movie, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Animate Photo into ${state.aspectRatio.apiValue} Video")
                                    }
                                }
                            }
                        }
                    }

                    val notice = micNotice ?: speechState.errorMessage ?: speechState.partialText.takeIf { isListening }
                    if (!notice.isNullOrBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = PeacockContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = notice,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    if (state.isGenerating) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = BerryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.padding(18.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = BerryPlum,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Creating Animated AI Video...",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BerryPlum
                                        )
                                        Text(
                                            text = state.statusMessage.ifBlank { "Generating scenes with Firebase AI Logic..." },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.errorMessage != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    val generated = state.result
                    if (generated != null && generated.frames.isNotEmpty()) {
                        item {
                            AnimatedCinemaCard(
                                result = generated,
                                language = language,
                                onSpeakNarration = onSpeakNarration
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
fun AnimatedCinemaCard(
    result: GeneratedVideoResult,
    language: LanguageCapability,
    onSpeakNarration: (String) -> Unit
) {
    var currentFrameIndex by remember(result) { mutableIntStateOf(0) }
    var isPlaying by remember(result) { mutableStateOf(true) }

    LaunchedEffect(result, isPlaying) {
        while (isPlaying && result.frames.size > 1) {
            delay(2600L)
            currentFrameIndex = (currentFrameIndex + 1) % result.frames.size
        }
    }

    val motionTransition = rememberInfiniteTransition(label = "ken_burns")
    val zoomScale by motionTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ken_burns_zoom"
    )

    val aspect = if (result.aspectRatio == VideoAspectRatio.LANDSCAPE_16_9) 16f / 9f else 9f / 16f
    val activeFrame = result.frames[currentFrameIndex.coerceIn(0, result.frames.lastIndex)]

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, BanyanGreen),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(shape = RoundedCornerShape(50), color = BanyanContainer) {
                    Text(
                        text = "Ready • ${result.aspectRatio.label} • ${result.frames.size} Scenes",
                        style = MaterialTheme.typography.labelMedium,
                        color = BanyanGreen,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Row {
                    IconButton(onClick = { isPlaying = !isPlaying }) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = PeacockTeal
                        )
                    }
                    IconButton(onClick = {
                        currentFrameIndex = 0
                        isPlaying = true
                    }) {
                        Icon(Icons.Filled.Replay, contentDescription = "Replay", tint = MarigoldPrimary)
                    }
                    IconButton(onClick = { onSpeakNarration(result.narrationScript) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Listen to narration in ${language.nativeName}",
                            tint = BerryPlum
                        )
                    }
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
            ) {
                Box(
                    modifier = if (result.aspectRatio == VideoAspectRatio.LANDSCAPE_16_9) {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                    } else {
                        Modifier
                            .height(420.dp)
                            .aspectRatio(aspect)
                    }
                ) {
                    Crossfade(
                        targetState = activeFrame,
                        animationSpec = tween(700),
                        label = "video_scene_fade"
                    ) { frame ->
                        Image(
                            bitmap = frame.bitmap.asImageBitmap(),
                            contentDescription = frame.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val s = if (isPlaying) zoomScale else 1.0f
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = activeFrame.caption,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (currentFrameIndex + 1).toFloat() / result.frames.size.coerceAtLeast(1).toFloat() },
                color = BerryPlum,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            if (result.narrationScript.isNotBlank()) {
                Text(
                    text = result.narrationScript,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

package com.example.ui.components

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LanguageCapability
import com.example.data.ai.GeneratedVideoResult
import com.example.data.ai.VideoDurationOption
import com.example.ui.theme.BanyanContainer
import com.example.ui.theme.BanyanGreen
import com.example.ui.theme.BerryContainer
import com.example.ui.theme.BerryPlum
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.PeacockTeal
import kotlinx.coroutines.delay

/**
 * Built-in AI Video Editor & Player (10s / 20s / 30s) placed directly underneath textbook photos
 * and inside the Live Assistant so poems, stories, and lessons can be converted into synchronized
 * animated videos with automatic voice-over narration and transparent error feedback.
 */
@Composable
fun BuiltInAiVideoEditorCard(
    contentTypeLabel: String,
    selectedDuration: VideoDurationOption,
    isGenerating: Boolean,
    statusMessage: String,
    videoResult: GeneratedVideoResult?,
    language: LanguageCapability,
    onSelectDuration: (VideoDurationOption) -> Unit,
    onCreateOrRegenerateVideo: (VideoDurationOption) -> Unit,
    onSpeakNarration: (String) -> Unit,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, BerryPlum.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Movie,
                    contentDescription = null,
                    tint = BerryPlum,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Video Creator (10s / 20s / 30s)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = BerryPlum
                    )
                    Text(
                        text = "Convert this $contentTypeLabel into an animated video with voice-over",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Duration picker chips: 10 sec / 20 sec / 30 sec
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                VideoDurationOption.entries.forEach { option ->
                    FilterChip(
                        selected = selectedDuration == option,
                        onClick = { onSelectDuration(option) },
                        enabled = !isGenerating,
                        label = { Text(option.label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_video_duration_${option.seconds}s")
                    )
                }
            }

            Button(
                onClick = { onCreateOrRegenerateVideo(selectedDuration) },
                enabled = !isGenerating,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BerryPlum),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ai_video_create_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(statusMessage.ifBlank { "Creating ${selectedDuration.seconds}s AI video..." })
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (videoResult == null) {
                            "Create ${selectedDuration.seconds}s AI Video"
                        } else {
                            "Rebuild as ${selectedDuration.seconds}s AI Video"
                        }
                    )
                }
            }

            if (errorMessage != null && !isGenerating) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_video_error_banner")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Video creation error",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        OutlinedButton(
                            onClick = { onCreateOrRegenerateVideo(selectedDuration) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ErrorCoral),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ai_video_retry_button")
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null, tint = ErrorCoral, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Try Again", color = ErrorCoral, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (videoResult != null && videoResult.frames.isNotEmpty()) {
                TimedAnimatedVideoPlayer(
                    result = videoResult,
                    language = language,
                    onSpeakNarration = onSpeakNarration
                )
            } else if (isGenerating) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = BerryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = statusMessage.ifBlank { "Rendering scenes for your ${selectedDuration.seconds}-second animated video..." },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BerryPlum
                        )
                        LinearProgressIndicator(
                            color = BerryPlum,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimedAnimatedVideoPlayer(
    result: GeneratedVideoResult,
    language: LanguageCapability,
    onSpeakNarration: (String) -> Unit
) {
    val totalSeconds = result.durationSeconds.coerceIn(10, 30)
    var elapsedSeconds by remember(result) { mutableIntStateOf(0) }
    var isPlaying by remember(result) { mutableStateOf(true) }

    val frameCount = result.frames.size.coerceAtLeast(1)
    val currentFrameIndex = ((elapsedSeconds * frameCount) / totalSeconds).coerceIn(0, result.frames.lastIndex)

    // Automatically narrate the poem/story voice-over as soon as the generated video starts playing
    LaunchedEffect(result) {
        if (result.narrationScript.isNotBlank()) {
            onSpeakNarration(result.narrationScript)
        }
    }

    LaunchedEffect(result, isPlaying) {
        while (isPlaying) {
            delay(1000L)
            elapsedSeconds = if (elapsedSeconds + 1 >= totalSeconds) 0 else elapsedSeconds + 1
        }
    }

    val motionTransition = rememberInfiniteTransition(label = "editor_ken_burns")
    val zoomScale by motionTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "editor_zoom"
    )
    val panOffset by motionTransition.animateFloat(
        initialValue = -16f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "editor_pan"
    )

    val activeFrame = result.frames[currentFrameIndex]

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(shape = RoundedCornerShape(50), color = BanyanContainer) {
                Text(
                    text = "${totalSeconds}s Video • Scene ${currentFrameIndex + 1}/$frameCount • 0:${elapsedSeconds.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = BanyanGreen,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Row {
                IconButton(onClick = { isPlaying = !isPlaying }) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause video" else "Play video",
                        tint = PeacockTeal
                    )
                }
                IconButton(onClick = {
                    elapsedSeconds = 0
                    isPlaying = true
                    onSpeakNarration(result.narrationScript)
                }) {
                    Icon(Icons.Filled.Replay, contentDescription = "Replay video with voice-over", tint = MarigoldPrimary)
                }
                IconButton(onClick = { onSpeakNarration(result.narrationScript) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Play voice-over in ${language.nativeName}",
                        tint = MarigoldBright
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
                .testTag("built_in_ai_video_player")
        ) {
            Crossfade(
                targetState = activeFrame,
                animationSpec = tween(700),
                label = "editor_scene_fade"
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
                            translationX = if (isPlaying) {
                                if (currentFrameIndex % 2 == 0) panOffset else -panOffset
                            } else {
                                0f
                            }
                        }
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)))
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = activeFrame.caption,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
            }
        }

        LinearProgressIndicator(
            progress = { (elapsedSeconds + 1).toFloat() / totalSeconds.toFloat() },
            color = BerryPlum,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}

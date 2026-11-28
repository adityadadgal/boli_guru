package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CapabilityStatus
import com.example.core.LanguageCapability
import com.example.core.LanguageRegistry
import com.example.data.ai.SpeechListeningStatus
import com.example.data.ai.VoicePlaybackState
import com.example.data.ai.VoicePlaybackStatus
import com.example.ui.theme.BanyanGreen
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.PeacockTeal
import com.example.ui.theme.TurmericContainer
import com.example.ui.theme.TurmericGold

@Composable
fun BoliGuruTeacherAvatar(
    isSpeaking: Boolean = false,
    isListening: Boolean = false,
    size: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "teacher_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isSpeaking || isListening) 1.12f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isSpeaking) 550 else 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatar_halo_scale"
    )

    val ringColor = when {
        isListening -> PeacockTeal
        isSpeaking -> MarigoldBright
        else -> TurmericGold.copy(alpha = 0.45f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size + 18.dp)
    ) {
        Box(
            modifier = Modifier
                .size(size + 12.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(ringColor.copy(alpha = if (isSpeaking || isListening) 0.24f else 0.14f))
        )
        Image(
            painter = painterResource(id = R.drawable.img_boli_guru_teacher_1795849854286),
            contentDescription = "Boli-Guru friendly AI school teacher",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(3.dp, ringColor, CircleShape)
        )
    }
}

@Composable
fun GiantVoiceMicButton(
    listeningStatus: SpeechListeningStatus,
    isProcessingAi: Boolean,
    rmsLevel: Float = 0f,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String = "voice_mic_button"
) {
    val isListening = listeningStatus == SpeechListeningStatus.LISTENING
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic_ring"
    )

    val gradientColors = when {
        isListening -> listOf(PeacockTeal, Color(0xFF00BFA5))
        isProcessingAi -> listOf(TurmericGold, MarigoldBright)
        else -> listOf(MarigoldPrimary, MarigoldBright)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isListening) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .scale(pulse + rmsLevel * 0.12f)
                        .clip(CircleShape)
                        .background(PeacockTeal.copy(alpha = 0.22f))
                )
            }
            Surface(
                onClick = onClick,
                shape = CircleShape,
                shadowElevation = 10.dp,
                color = Color.Transparent,
                modifier = Modifier
                    .size(82.dp)
                    .minimumInteractiveComponentSize()
                    .testTag(testTagName)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .background(Brush.linearGradient(gradientColors), CircleShape)
                ) {
                    when {
                        isProcessingAi -> CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(34.dp)
                        )
                        isListening -> Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = "Listening to your voice",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                        else -> Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "Speak to Boli-Guru",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                isProcessingAi -> "Boli-Guru is thinking..."
                isListening -> "Listening... Tap to stop"
                else -> label
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun VoicePlaybackControlBar(
    playbackState: VoicePlaybackState,
    onStop: () -> Unit,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBusy = playbackState.status == VoicePlaybackStatus.SPEAKING ||
        playbackState.status == VoicePlaybackStatus.SYNTHESIZING
    val hasReplayable = playbackState.lastSpokenText.isNotBlank()

    AnimatedVisibility(visible = isBusy || hasReplayable || playbackState.errorMessage != null) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
            modifier = modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (playbackState.status == VoicePlaybackStatus.SYNTHESIZING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Teacher audio status",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = when (playbackState.status) {
                                VoicePlaybackStatus.SYNTHESIZING -> "Preparing teacher voice (${playbackState.activeProvider})..."
                                VoicePlaybackStatus.SPEAKING -> "Boli-Guru is speaking (${playbackState.activeProvider})"
                                VoicePlaybackStatus.ERROR -> playbackState.errorMessage ?: "Voice note"
                                VoicePlaybackStatus.IDLE -> "Tap replay to listen again"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isBusy) {
                        IconButton(
                            onClick = onStop,
                            modifier = Modifier.testTag("stop_tts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Stop speaking",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    } else if (hasReplayable) {
                        IconButton(
                            onClick = onReplay,
                            modifier = Modifier.testTag("replay_tts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = "Repeat teacher answer",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineStatusBanner(
    isOnline: Boolean,
    pendingSyncCount: Int,
    onOpenOfflineLessons: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = !isOnline || pendingSyncCount > 0) {
        Surface(
            onClick = onOpenOfflineLessons,
            shape = RoundedCornerShape(16.dp),
            color = TurmericContainer,
            border = BorderStroke(1.dp, TurmericGold.copy(alpha = 0.55f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag("offline_status_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = "Offline status",
                    tint = Color(0xFF8C4A00),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!isOnline) "Offline Mode • Cached Lessons Ready" else "Syncing $pendingSyncCount offline session(s)...",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFF4A2E00)
                    )
                    Text(
                        text = if (!isOnline) {
                            "Cloud AI needs internet. Tap here to revise saved lessons offline."
                        } else {
                            "Internet is back! Progress is syncing automatically."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF6E4300)
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageSelectorPill(
    language: LanguageCapability,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String = "language_selector_pill"
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTagName)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Translate,
                contentDescription = "Change language",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = language.nativeName,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerBottomSheet(
    title: String = "Choose Your Language (22+ Indian Languages)",
    selectedCode: String,
    onSelect: (LanguageCapability) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) LanguageRegistry.allLanguages
        else LanguageRegistry.allLanguages.filter {
            it.englishName.contains(query, ignoreCase = true) ||
                it.nativeName.contains(query, ignoreCase = true) ||
                it.code.contains(query, ignoreCase = true)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search Hindi, मराठी, தமிழ், বাংলা...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("language_search_input")
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
            ) {
                items(filtered, key = { it.code }) { lang ->
                    val isSelected = lang.code == selectedCode
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(lang)
                                onDismiss()
                            }
                            .testTag("language_option_${lang.code}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${lang.nativeName}  •  ${lang.englishName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val capsText = buildString {
                                    append(if (lang.sttAvailable) "Voice In ✓" else "Text/Live In")
                                    append("  •  ")
                                    append(if (lang.ttsAvailable) "Voice Out ✓" else "Text Out")
                                    append("  •  ")
                                    append(
                                        when (lang.testingStatus) {
                                            CapabilityStatus.VERIFIED -> "Full Support"
                                            CapabilityStatus.BETA -> "Beta"
                                            CapabilityStatus.TEXT_FALLBACK -> "AI Text + Live"
                                        }
                                    )
                                }
                                Text(
                                    text = capsText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (lang.testingStatus == CapabilityStatus.VERIFIED) BanyanGreen
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected language",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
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
import com.example.ui.theme.TurmericContainer
import com.example.viewmodel.StoryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryLearningScreen(
    state: StoryUiState,
    language: LanguageCapability,
    playbackState: VoicePlaybackState,
    speechState: SpeechRecognitionState,
    onBack: () -> Unit,
    onGenerateStory: (topic: String, modifier: String?) -> Unit,
    onStartListening: ((String) -> Unit) -> Unit,
    onStopListening: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplaySpeaking: () -> Unit
) {
    val context = LocalContext.current
    var topicInput by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micNotice = null
            onStartListening { spoken ->
                topicInput = spoken
                onGenerateStory(spoken, null)
            }
        } else {
            micNotice = "Allow microphone permission to request stories by voice."
        }
    }

    val storyTopics = listOf(
        "Water Cycle (Rain Journey)",
        "Photosynthesis (How Trees Cook)",
        "Fractions with Chapati",
        "Multiplication with Mangoes",
        "Solar System Space Trip",
        "Animals & Their Homes",
        "Clean Hands & Water Safety"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Learn Through Stories", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("story_back_button")) {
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
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxSize()
            ) {
                item {
                    Image(
                        painter = painterResource(id = R.drawable.img_story_banner_1795849855003),
                        contentDescription = "Indian village storybook learning illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                }

                item {
                    VoicePlaybackControlBar(
                        playbackState = playbackState,
                        onStop = onStopSpeaking,
                        onReplay = onReplaySpeaking
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Pick a Curriculum Story", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(storyTopics) { topic ->
                                AssistChip(
                                    onClick = {
                                        topicInput = topic
                                        onGenerateStory(topic, null)
                                    },
                                    label = { Text(topic) }
                                )
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            OutlinedTextField(
                                value = topicInput,
                                onValueChange = { topicInput = it },
                                placeholder = { Text("Ask for a story about any school topic...") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("story_topic_input")
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                                onStartListening { spoken ->
                                                    topicInput = spoken
                                                    onGenerateStory(spoken, null)
                                                }
                                            } else {
                                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.height(50.dp)
                                ) {
                                    Icon(Icons.Filled.Mic, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (speechState.status == SpeechListeningStatus.LISTENING) "Stop & Send" else "Speak")
                                }
                                Button(
                                    onClick = { onGenerateStory(topicInput.ifBlank { "Water Cycle" }, null) },
                                    enabled = !state.isGenerating,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BanyanGreen),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("story_generate_button")
                                ) {
                                    if (state.isGenerating) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Writing Story...")
                                    } else {
                                        Icon(Icons.Filled.AutoStories, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Tell Story in ${language.nativeName}")
                                    }
                                }
                            }
                        }
                    }
                }

                val err = micNotice ?: state.errorMessage
                if (err != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                        }
                    }
                }

                state.story?.let { story ->
                    item {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${story.subject} • ${story.topic}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BanyanGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(story.title, style = MaterialTheme.typography.headlineSmall)
                                    }
                                    IconButton(
                                        onClick = { onSpeakText("${story.spokenIntro} ${story.storyText}") },
                                        modifier = Modifier.testTag("story_narrate_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Narrate story",
                                            tint = MarigoldPrimary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }

                                if (story.characters.isNotEmpty()) {
                                    Text(
                                        text = "Characters: ${story.characters.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(story.storyText, style = MaterialTheme.typography.bodyLarge)

                                if (story.moralOrTakeaway.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = BanyanContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "What We Learned: ${story.moralOrTakeaway}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BanyanGreen,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                // Interactive story controls ("Tell another story", "Make it shorter", "Explain again")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        AssistChip(
                                            onClick = { onGenerateStory(story.topic, "Tell a completely different new story with new characters") },
                                            label = { Text("Tell another story") },
                                            leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = { onGenerateStory(story.topic, "Make it very short and extra simple in 4 sentences") },
                                            label = { Text("Make it shorter") }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = { onSpeakText(story.storyText) },
                                            label = { Text("Read again") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        )
                                    }
                                }

                                if (story.comprehensionQuestions.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = PeacockContainer.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Text(
                                                text = "Story Questions — Can You Answer?",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = PeacockTeal,
                                                fontWeight = FontWeight.Bold
                                            )
                                            story.comprehensionQuestions.forEachIndexed { idx, q ->
                                                Text("${idx + 1}. $q", style = MaterialTheme.typography.bodyMedium)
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

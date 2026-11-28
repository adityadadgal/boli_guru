package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.EducationBoardRegistry
import com.example.core.LanguageCapability
import com.example.data.ai.VoicePlaybackState
import com.example.data.ai.VoicePlaybackStatus
import com.example.data.firestore.StudentProfile
import com.example.ui.components.BoliGuruTeacherAvatar
import com.example.ui.components.EducationBoardPickerBottomSheet
import com.example.ui.components.LanguagePickerBottomSheet
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.components.VoicePlaybackControlBar
import com.example.ui.theme.BerryContainer
import com.example.ui.theme.BerryPlum
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldContainer
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.OnBerryContainer
import com.example.ui.theme.OnPeacockContainer
import com.example.ui.theme.OnTurmericContainer
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal
import com.example.ui.theme.TurmericContainer
import com.example.ui.theme.TurmericGold

@Composable
fun HomeScreen(
    profile: StudentProfile,
    language: LanguageCapability,
    isOnline: Boolean,
    pendingSyncCount: Int,
    downloadedTextbookCount: Int = 0,
    playbackState: VoicePlaybackState,
    onSelectLanguage: (String) -> Unit,
    onSelectBoard: (String) -> Unit,
    onSpeakGreeting: () -> Unit,
    onStopSpeaking: () -> Unit,
    onReplaySpeaking: () -> Unit,
    onOpenLiveVoice: () -> Unit,
    onOpenTextbookCamera: () -> Unit,
    onOpenTextbookLibrary: () -> Unit,
    onOpenVoiceQuiz: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenParentMode: () -> Unit
) {
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showBoardPicker by remember { mutableStateOf(false) }
    val activeBoard = remember(profile.educationBoard) {
        EducationBoardRegistry.findByCode(profile.educationBoard)
    }

    if (showLanguagePicker) {
        LanguagePickerBottomSheet(
            selectedCode = language.code,
            onSelect = { onSelectLanguage(it.code) },
            onDismiss = { showLanguagePicker = false }
        )
    }

    if (showBoardPicker) {
        EducationBoardPickerBottomSheet(
            selectedBoardCode = activeBoard.code,
            onSelect = { onSelectBoard(it.code) },
            onDismiss = { showBoardPicker = false }
        )
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            // Top bar: Child greeting badge + Language switcher + Parent Mode button
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = TurmericContainer,
                            border = BorderStroke(1.dp, TurmericGold.copy(alpha = 0.5f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = "Stars earned",
                                    tint = TurmericGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${profile.totalStars}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = OnTurmericContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "${profile.childName} • Class ${profile.classLevel}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                onClick = { showBoardPicker = true },
                                shape = RoundedCornerShape(50),
                                color = PeacockContainer,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .testTag("home_board_chip")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AccountBalance,
                                        contentDescription = "Change school education board",
                                        tint = PeacockTeal,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = activeBoard.shortName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PeacockTeal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguageSelectorPill(
                            language = language,
                            onClick = { showLanguagePicker = true },
                            testTagName = "home_language_button"
                        )
                        Surface(
                            onClick = onOpenParentMode,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_parent_icon_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.FamilyRestroom,
                                    contentDescription = "Parent Mode",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }

            // Offline status banner
            item {
                OfflineStatusBanner(
                    isOnline = isOnline,
                    pendingSyncCount = pendingSyncCount,
                    onOpenOfflineLessons = onOpenProgress
                )
            }

            // Friendly AI Teacher Greeting Card
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        BoliGuruTeacherAvatar(
                            isSpeaking = playbackState.status == VoicePlaybackStatus.SPEAKING,
                            size = 84.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = language.greeting,
                                style = MaterialTheme.typography.titleLarge,
                                color = MarigoldPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = language.whatLearnedPrompt,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onSpeakGreeting,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_speak_greeting_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Listen to Boli-Guru greeting",
                                tint = MarigoldPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            item {
                VoicePlaybackControlBar(
                    playbackState = playbackState,
                    onStop = onStopSpeaking,
                    onReplay = onReplaySpeaking
                )
            }

            // HERO PRIMARY BUTTON: "Talk Live with Boli-Guru" (strictly synced to Class + Board)
            item {
                Surface(
                    onClick = onOpenLiveVoice,
                    shape = RoundedCornerShape(30.dp),
                    shadowElevation = 8.dp,
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_live_voice_button")
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(MarigoldPrimary, MarigoldBright, Color(0xFFFF8F00))
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = "LIVE VOICE • CLASS ${profile.classLevel} • ${activeBoard.shortName.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Talk Live with Boli-Guru",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Speak any story, poem, or lesson in ${language.nativeName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.92f)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = "Talk Live with Boli-Guru",
                                    tint = MarigoldPrimary,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }
                }
            }

            // FEATURED CARD: Take a Textbook Photo (Voice-Over + Google/YouTube + 10s/20s/30s AI Video)
            item {
                Surface(
                    onClick = onOpenTextbookCamera,
                    shape = RoundedCornerShape(24.dp),
                    color = MarigoldContainer,
                    border = BorderStroke(1.dp, MarigoldPrimary.copy(alpha = 0.25f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_textbook_camera_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MarigoldPrimary)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "Take a Textbook Photo",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Take a Textbook Photo",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4A1900)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Voice-over, Class ${profile.classLevel} (${activeBoard.shortName}) videos & 10s–30s AI Video Creator",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF4A1900).copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // FEATURED CARD: My Textbooks (Download Class + Board books & find poems offline)
            item {
                Surface(
                    onClick = onOpenTextbookLibrary,
                    shape = RoundedCornerShape(24.dp),
                    color = PeacockContainer,
                    border = BorderStroke(1.dp, PeacockTeal.copy(alpha = 0.3f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_textbook_library_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(PeacockTeal)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = "My Textbooks",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "My Textbooks",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = OnPeacockContainer
                                )
                                if (downloadedTextbookCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = PeacockTeal
                                    ) {
                                        Text(
                                            text = "$downloadedTextbookCount Offline",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Download Class ${profile.classLevel} (${activeBoard.shortName}) books & search any poem or story offline",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnPeacockContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // BALANCED 2-TILE ROW: Play a Quiz + My Learning Progress
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HomeActionTile(
                        title = "Play a Quiz",
                        subtitle = "Book photo story/poem quiz • Tap or speak",
                        icon = Icons.Filled.Quiz,
                        containerColor = BerryContainer,
                        accentColor = BerryPlum,
                        onContainerColor = OnBerryContainer,
                        onClick = onOpenVoiceQuiz,
                        testTagName = "home_quiz_button",
                        modifier = Modifier.weight(1f)
                    )
                    HomeActionTile(
                        title = "My Learning Progress",
                        subtitle = "${profile.totalSessions} lessons & offline pack",
                        icon = Icons.Filled.BarChart,
                        containerColor = TurmericContainer,
                        accentColor = Color(0xFFB45309),
                        onContainerColor = OnTurmericContainer,
                        onClick = onOpenProgress,
                        testTagName = "home_progress_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // FULL-WIDTH CARD: Parent Mode
            item {
                Surface(
                    onClick = onOpenParentMode,
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, PeacockTeal.copy(alpha = 0.3f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_parent_mode_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PeacockTeal)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FamilyRestroom,
                                contentDescription = "Parent Mode",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Parent Mode",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Weekly audio report, privacy controls & PIN lock",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HomeActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    accentColor: Color,
    onContainerColor: Color,
    onClick: () -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .height(150.dp)
            .testTag(testTagName)
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = onContainerColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = onContainerColor.copy(alpha = 0.78f),
                    maxLines = 2
                )
            }
        }
    }
}

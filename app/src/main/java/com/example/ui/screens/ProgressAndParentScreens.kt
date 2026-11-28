package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.EducationBoardRegistry
import com.example.core.LanguageCapability
import com.example.core.LanguageRegistry
import com.example.data.ai.VoicePlaybackState
import com.example.data.firestore.LearningSession
import com.example.data.firestore.QuizAttempt
import com.example.data.firestore.StudentProfile
import com.example.data.local.CachedLessonEntity
import com.example.ui.components.EducationBoardPickerBottomSheet
import com.example.ui.components.LanguagePickerBottomSheet
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.VoicePlaybackControlBar
import com.example.ui.theme.BanyanContainer
import com.example.ui.theme.BanyanGreen
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MarigoldContainer
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal
import com.example.ui.theme.TurmericContainer
import com.example.ui.theme.TurmericGold
import com.example.viewmodel.DataUiState
import com.example.viewmodel.ParentUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(
    profile: StudentProfile,
    sessionsState: DataUiState<List<LearningSession>>,
    quizState: DataUiState<List<QuizAttempt>>,
    offlineLessons: List<CachedLessonEntity>,
    playbackState: VoicePlaybackState,
    onBack: () -> Unit,
    onSpeakLesson: (String, LanguageCapability) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplaySpeaking: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    val sessions = (sessionsState as? DataUiState.Success)?.data.orEmpty()
    val quizzes = (quizState as? DataUiState.Success)?.data.orEmpty()
    val weakTopics = remember(sessions, quizzes) {
        (sessions.flatMap { it.conceptsToRevise } + quizzes.flatMap { it.conceptsToRevise })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Learning Progress", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("progress_back_button")) {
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
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxSize()
            ) {
                // Summary Stats Header
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    ProgressStatCard("Stars", "${profile.totalStars} ⭐", TurmericContainer, Color(0xFF92400E), Modifier.weight(1f))
                    ProgressStatCard("Sessions", "${profile.totalSessions}", PeacockContainer, PeacockTeal, Modifier.weight(1f))
                    ProgressStatCard("Offline Pack", "${offlineLessons.size}", BanyanContainer, BanyanGreen, Modifier.weight(1f))
                }

                VoicePlaybackControlBar(
                    playbackState = playbackState,
                    onStop = onStopSpeaking,
                    onReplay = onReplaySpeaking,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                )

                TabRow(selectedTabIndex = activeTab) {
                    Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("My Activity") })
                    Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Offline Lessons (${offlineLessons.size})") })
                }

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (activeTab == 0) {
                        if (weakTopics.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MarigoldContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text("Topics to Revise Together", style = MaterialTheme.typography.titleSmall, color = MarigoldPrimary)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(weakTopics.joinToString("  •  "), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }

                        if (sessions.isEmpty() && quizzes.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(24.dp)
                                    ) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = TurmericGold, modifier = Modifier.size(44.dp))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("Your learning journey starts today!", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "Tell Boli-Guru what you learned in school or play a voice quiz to earn your first stars!",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        items(sessions, key = { it.id }) { session ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${session.subject} • ${session.mode.replace('_', ' ')}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PeacockTeal
                                        )
                                        Text(
                                            text = "${session.scorePercent}%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = BanyanGreen
                                        )
                                    }
                                    Text(session.topic, style = MaterialTheme.typography.titleMedium)
                                    if (session.summary.isNotBlank()) {
                                        Text(
                                            text = session.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3
                                        )
                                    }
                                }
                            }
                        }

                        items(quizzes, key = { it.id }) { attempt ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Voice Quiz • ${attempt.difficulty}", style = MaterialTheme.typography.labelMedium, color = MarigoldPrimary)
                                        Text("${attempt.correctCount}/${attempt.totalQuestions} Correct", style = MaterialTheme.typography.labelLarge, color = BanyanGreen)
                                    }
                                    Text("${attempt.subject}: ${attempt.topic}", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    } else {
                        // Offline Cached Lessons (Room DB)
                        items(offlineLessons, key = { it.localId }) { lesson ->
                            val lessonLang = LanguageRegistry.findByCode(lesson.languageCode)
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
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
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (lesson.isBuiltIn) Icons.Filled.OfflinePin else Icons.Filled.CloudDone,
                                                contentDescription = null,
                                                tint = BanyanGreen,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "${lesson.subject} • Class ${lesson.classLevel} • ${lessonLang.nativeName}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = BanyanGreen
                                            )
                                        }
                                        IconButton(
                                            onClick = { onSpeakLesson("${lesson.title}. ${lesson.explanation} ${lesson.storyText}", lessonLang) }
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen offline", tint = MarigoldPrimary)
                                        }
                                    }
                                    Text(lesson.title, style = MaterialTheme.typography.titleLarge)
                                    Text(lesson.explanation, style = MaterialTheme.typography.bodyMedium)
                                    if (lesson.storyText.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = TurmericContainer.copy(alpha = 0.6f)
                                        ) {
                                            Text(
                                                text = "Story: ${lesson.storyText}",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                    if (lesson.practiceQuestion.isNotBlank()) {
                                        Text(
                                            text = "Think: ${lesson.practiceQuestion}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = PeacockTeal
                                        )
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
private fun ProgressStatCard(label: String, value: String, bg: Color, fg: Color, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(18.dp), color = bg, modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = fg, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentModeScreen(
    profile: StudentProfile,
    parentState: ParentUiState,
    parentLanguage: LanguageCapability,
    playbackState: VoicePlaybackState,
    onBack: () -> Unit,
    onVerifyPin: (String) -> Unit,
    onLock: () -> Unit,
    onSelectParentLanguage: (String) -> Unit,
    onRefreshReport: () -> Unit,
    onSpeakReport: (String, LanguageCapability) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplaySpeaking: () -> Unit,
    onUpdateChildDetails: (name: String, classLevel: Int, boardCode: String, languageCode: String, onDone: () -> Unit) -> Unit,
    onDeleteAllData: () -> Unit,
    onSignOut: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showEditDataDialog by remember { mutableStateOf(false) }
    var draftName by remember(profile.childName, showEditDataDialog) { mutableStateOf(profile.childName) }
    var draftClassLevel by remember(profile.classLevel, showEditDataDialog) { mutableIntStateOf(profile.classLevel.coerceIn(1, 5)) }
    var draftBoardCode by remember(profile.educationBoard, showEditDataDialog) { mutableStateOf(profile.educationBoard) }
    var draftLanguageCode by remember(profile.preferredLanguageCode, showEditDataDialog) { mutableStateOf(profile.preferredLanguageCode) }
    var showEditBoardPicker by remember { mutableStateOf(false) }
    var showEditStudentLanguagePicker by remember { mutableStateOf(false) }

    if (showLanguagePicker) {
        LanguagePickerBottomSheet(
            title = "Select Parent Report Language",
            selectedCode = parentLanguage.code,
            onSelect = {
                onSelectParentLanguage(it.code)
                onRefreshReport()
            },
            onDismiss = { showLanguagePicker = false }
        )
    }

    if (showEditDataDialog) {
        val selectedBoard = remember(draftBoardCode) { EducationBoardRegistry.findByCode(draftBoardCode) }
        val selectedLang = remember(draftLanguageCode) { LanguageRegistry.findByCode(draftLanguageCode) }

        AlertDialog(
            onDismissRequest = {
                if (!parentState.isSavingProfileEdit) {
                    showEditDataDialog = false
                }
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = PeacockTeal,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Edit Student Data", style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Update Class, School Board, Name, or Learning Language anytime. All lessons, voice guidance, and quizzes automatically sync to the updated Class and Board.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it.take(50) },
                        label = { Text("Student Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_edit_name_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.School,
                                contentDescription = null,
                                tint = MarigoldPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Select Class (Std 1 – 5)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            (1..5).forEach { cls ->
                                val isSelected = draftClassLevel == cls
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { draftClassLevel = cls },
                                    label = {
                                        Text(
                                            text = "$cls",
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MarigoldPrimary,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("parent_edit_class_$cls")
                                )
                            }
                        }
                    }

                    // School Education Board Selector (All 36 Indian Boards)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PeacockContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, PeacockTeal.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalance,
                                    contentDescription = null,
                                    tint = PeacockTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "School Education Board",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PeacockTeal,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = selectedBoard.shortName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${selectedBoard.fullName} • ${selectedBoard.textbookAuthority}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { showEditBoardPicker = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PeacockTeal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("parent_edit_board_button")
                            ) {
                                Text("Change Board (All 36 Indian Boards)", color = PeacockTeal)
                            }
                        }
                    }

                    // Student Learning Language Selector
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MarigoldContainer.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MarigoldPrimary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Translate,
                                    contentDescription = null,
                                    tint = MarigoldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Learning Language",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${selectedLang.nativeName} (${selectedLang.englishName})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            TextButton(
                                onClick = { showEditStudentLanguagePicker = true },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("parent_edit_language_button")
                            ) {
                                Text("Change", color = MarigoldPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (parentState.profileEditError != null) {
                        Text(
                            text = parentState.profileEditError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateChildDetails(
                            draftName,
                            draftClassLevel,
                            draftBoardCode,
                            draftLanguageCode
                        ) {
                            showEditDataDialog = false
                        }
                    },
                    enabled = draftName.trim().isNotEmpty() && !parentState.isSavingProfileEdit,
                    colors = ButtonDefaults.buttonColors(containerColor = PeacockTeal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("parent_save_edit_button")
                ) {
                    if (parentState.isSavingProfileEdit) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditDataDialog = false },
                    enabled = !parentState.isSavingProfileEdit,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("parent_cancel_edit_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEditBoardPicker) {
        EducationBoardPickerBottomSheet(
            selectedBoardCode = draftBoardCode,
            onSelect = { selected ->
                draftBoardCode = selected.code
                showEditBoardPicker = false
            },
            onDismiss = { showEditBoardPicker = false }
        )
    }

    if (showEditStudentLanguagePicker) {
        LanguagePickerBottomSheet(
            title = "Select Student Learning Language",
            selectedCode = draftLanguageCode,
            onSelect = { selected ->
                draftLanguageCode = selected.code
                showEditStudentLanguagePicker = false
            },
            onDismiss = { showEditStudentLanguagePicker = false }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete All Child Learning Data?") },
            text = {
                Text("This permanently deletes your child's profile, learning sessions, quiz history, and saved lessons from cloud and device cache. This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCoral)
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Parent Mode", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            onLock()
                            onBack()
                        },
                        modifier = Modifier.testTag("parent_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (parentState.isUnlocked) {
                        LanguageSelectorPill(
                            language = parentLanguage,
                            onClick = { showLanguagePicker = true },
                            testTagName = "parent_language_pill"
                        )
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
            if (!parentState.isUnlocked) {
                // PIN Gate
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .padding(24.dp)
                ) {
                    Spacer(modifier = Modifier.height(24.dp))
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Parent PIN lock",
                        tint = PeacockTeal,
                        modifier = Modifier.size(64.dp)
                    )
                    Text("Enter 4-Digit Parent PIN", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Parent Mode keeps weekly study reports, language capabilities, and privacy settings safe for guardians.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("4-Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_pin_verify_input")
                    )
                    if (parentState.pinError != null) {
                        Text(parentState.pinError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(
                        onClick = { onVerifyPin(pinInput) },
                        enabled = pinInput.length == 4,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PeacockTeal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("parent_unlock_button")
                    ) {
                        Text("Unlock Parent Mode")
                    }
                }
            } else {
                // Unlocked Parent Dashboard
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

                    // Weekly Audio & Text Report Card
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
                                    Text(
                                        text = "Weekly Report (${parentLanguage.nativeName})",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = PeacockTeal
                                    )
                                    IconButton(onClick = onRefreshReport) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh weekly report")
                                    }
                                }

                                if (parentState.isGeneratingReport) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Preparing ${profile.childName}'s weekly study report in ${parentLanguage.nativeName}...")
                                    }
                                } else if (parentState.reportError != null) {
                                    Text(parentState.reportError, color = MaterialTheme.colorScheme.error)
                                } else {
                                    parentState.report?.let { report ->
                                        Text(report.headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(report.weeklySummaryText, style = MaterialTheme.typography.bodyLarge)

                                        Button(
                                            onClick = { onSpeakReport(report.audioSummaryScript.ifBlank { report.weeklySummaryText }, parentLanguage) },
                                            shape = RoundedCornerShape(18.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = MarigoldPrimary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(54.dp)
                                                .testTag("parent_listen_report_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text("Listen to Audio Summary (${parentLanguage.nativeName})")
                                        }

                                        if (report.strengths.isNotEmpty()) {
                                            Surface(shape = RoundedCornerShape(14.dp), color = BanyanContainer, modifier = Modifier.fillMaxWidth()) {
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Text("Doing Well In", style = MaterialTheme.typography.labelLarge, color = BanyanGreen)
                                                    Text(report.strengths.joinToString(" • "), style = MaterialTheme.typography.bodyMedium)
                                                }
                                            }
                                        }

                                        if (report.topicsNeedingPractice.isNotEmpty()) {
                                            Surface(shape = RoundedCornerShape(14.dp), color = MarigoldContainer, modifier = Modifier.fillMaxWidth()) {
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Text("Needs Extra Practice", style = MaterialTheme.typography.labelLarge, color = MarigoldPrimary)
                                                    Text(report.topicsNeedingPractice.joinToString(" • "), style = MaterialTheme.typography.bodyMedium)
                                                }
                                            }
                                        }

                                        if (report.simpleHomeTips.isNotEmpty()) {
                                            Surface(shape = RoundedCornerShape(14.dp), color = TurmericContainer, modifier = Modifier.fillMaxWidth()) {
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                                                    Text("Simple Ways to Help at Home", style = MaterialTheme.typography.labelLarge)
                                                    report.simpleHomeTips.forEach { tip ->
                                                        Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Child Privacy & Account Controls
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(18.dp)
                            ) {
                                Text("Child Privacy & Account", style = MaterialTheme.typography.titleMedium)
                                val boardName = EducationBoardRegistry.findByCode(profile.educationBoard).shortName
                                val studentLangName = LanguageRegistry.findByCode(profile.preferredLanguageCode).nativeName
                                Text(
                                    text = "Student: ${profile.childName} (Class ${profile.classLevel} • $boardName • $studentLangName) • Guardian Consent Verified ✓",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BanyanGreen
                                )
                                Text(
                                    text = "All conversations are strictly private to your signed-in account. Raw child voice recordings are never permanently saved.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (parentState.profileEditMessage != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = BanyanContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = BanyanGreen,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = parentState.profileEditMessage,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = BanyanGreen,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = { showEditDataDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = PeacockTeal),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("parent_edit_data_button")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Edit Data (Class, Board & Name)")
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = { showDeleteConfirm = true },
                                        enabled = !parentState.isDeletingData,
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCoral),
                                        border = BorderStroke(1.dp, ErrorCoral),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("parent_delete_data_button")
                                    ) {
                                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Delete Data")
                                    }
                                    OutlinedButton(
                                        onClick = onSignOut,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("parent_sign_out_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Sign Out")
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

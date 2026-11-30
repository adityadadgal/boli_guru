package com.example.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.ConnectivityMonitor
import com.example.core.EducationBoardRegistry
import com.example.core.LanguageRegistry
import com.example.data.ai.GeminiChatService
import com.example.data.ai.GeminiTutorService
import com.example.data.ai.GeminiVideoInteractionsService
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOutFromBoliGuru
import com.example.data.firestore.BoliGuruFirestoreRepository
import com.example.data.local.BoliGuruDatabase
import com.example.data.textbook.BoardTextbookRepository
import com.example.data.voice.AndroidSpeechRecognitionProvider
import com.example.data.voice.GeminiLiveVoiceManager
import com.example.data.voice.GeminiTtsProvider
import com.example.ui.components.BoliGuruTeacherAvatar
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GuardianSetupScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveVoiceScreen
import com.example.ui.screens.ParentModeScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.TextbookCameraScreen
import com.example.ui.screens.TextbookLibraryScreen
import com.example.ui.screens.VoiceQuizScreen
import com.example.viewmodel.BoliGuruViewModel
import com.example.viewmodel.DataUiState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.flowOf

object BoliGuruRoutes {
    const val HOME = "home"
    const val LIVE_VOICE = "live_voice"
    const val TEXTBOOK_CAMERA = "textbook_camera"
    const val TEXTBOOK_LIBRARY = "textbook_library"
    const val VOICE_QUIZ = "voice_quiz"
    const val PROGRESS = "progress"
    const val PARENT_MODE = "parent_mode"
}

@Composable
fun BoliGuruAppNavigation() {
    val context = LocalContext.current
    val isFirebaseInitialized = remember(context) {
        FirebaseApp.getApps(context).isNotEmpty()
    }
    val authFlow = remember(isFirebaseInitialized) {
        if (isFirebaseInitialized) Firebase.auth.authStateFlow() else flowOf(null)
    }
    val initialUser = remember(isFirebaseInitialized) {
        if (isFirebaseInitialized) Firebase.auth.currentUser else null
    }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = initialUser)

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow updates automatically */ })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedBoliGuruFlow(userId = uid)
        }
    }
}

@Composable
private fun AuthenticatedBoliGuruFlow(userId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: BoliGuruViewModel = viewModel(
        key = "boli_guru_vm_$userId",
        factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    ?: error("Application context unavailable")
                val firestoreRepository = BoliGuruFirestoreRepository(app)
                val offlineDao = BoliGuruDatabase.getInstance(app).offlineLearningDao()
                val geminiTutor = GeminiTutorService()
                val chatService = GeminiChatService()
                val videoService = GeminiVideoInteractionsService(app)
                val ttsProvider = GeminiTtsProvider(app)
                val speechProvider = AndroidSpeechRecognitionProvider(app)
                val liveVoiceManager = GeminiLiveVoiceManager(app)
                val connectivityMonitor = ConnectivityMonitor(app)
                val textbookRepository = BoardTextbookRepository(app, offlineDao)
                BoliGuruViewModel(
                    currentUserId = userId,
                    firestoreRepository = firestoreRepository,
                    offlineDao = offlineDao,
                    aiProvider = geminiTutor,
                    imageProvider = geminiTutor,
                    chatService = chatService,
                    videoService = videoService,
                    ttsProvider = ttsProvider,
                    speechProvider = speechProvider,
                    liveVoiceManager = liveVoiceManager,
                    connectivityMonitor = connectivityMonitor,
                    textbookRepository = textbookRepository
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val isSavingSetup by viewModel.isSavingSetup.collectAsStateWithLifecycle()
    val setupError by viewModel.setupError.collectAsStateWithLifecycle()

    when (val state = profileState) {
        is DataUiState.Loading -> {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        BoliGuruTeacherAvatar(isSpeaking = false, size = 96.dp)
                        CircularProgressIndicator(modifier = Modifier.size(36.dp))
                        Text(
                            text = "Opening your Boli-Guru classroom...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        is DataUiState.Error -> {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        BoliGuruTeacherAvatar(isSpeaking = false, size = 84.dp)
                        Text(
                            text = "Could not load your classroom",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                signOutFromBoliGuru(credentialManager, scope)
                            }
                        ) {
                            Text("Sign Out & Try Again")
                        }
                    }
                }
            }
        }

        is DataUiState.Success -> {
            val profile = state.data
            if (profile == null) {
                GuardianSetupScreen(
                    isSaving = isSavingSetup,
                    errorMessage = setupError,
                    onSaveSetup = { childName, classLevel, educationBoardCode, languageCode, parentPin, consent ->
                        viewModel.saveGuardianSetup(
                            childName = childName,
                            classLevel = classLevel,
                            educationBoardCode = educationBoardCode,
                            preferredLanguageCode = languageCode,
                            parentPin = parentPin,
                            consentAccepted = consent
                        )
                    }
                )
            } else {
                val navController = rememberNavController()
                val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
                val quizAttemptsState by viewModel.quizAttemptsState.collectAsStateWithLifecycle()
                val offlineLessons by viewModel.offlineLessons.collectAsStateWithLifecycle()
                val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
                val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
                val playbackState by viewModel.voicePlaybackState.collectAsStateWithLifecycle()
                val speechState by viewModel.speechRecognitionState.collectAsStateWithLifecycle()
                val liveVoiceState by viewModel.liveVoiceState.collectAsStateWithLifecycle()
                val textbookState by viewModel.textbookState.collectAsStateWithLifecycle()
                val textbookLibraryState by viewModel.textbookLibraryState.collectAsStateWithLifecycle()
                val quizState by viewModel.quizState.collectAsStateWithLifecycle()
                val parentState by viewModel.parentState.collectAsStateWithLifecycle()

                val activeLanguage = remember(profile.preferredLanguageCode) {
                    LanguageRegistry.findByCode(profile.preferredLanguageCode)
                }
                val activeBoard = remember(profile.educationBoard) {
                    EducationBoardRegistry.findByCode(profile.educationBoard)
                }
                val parentLanguage = remember(profile.parentLanguageCode, profile.preferredLanguageCode) {
                    LanguageRegistry.findByCode(profile.parentLanguageCode.ifBlank { profile.preferredLanguageCode })
                }

                NavHost(
                    navController = navController,
                    startDestination = BoliGuruRoutes.HOME
                ) {
                    composable(BoliGuruRoutes.HOME) {
                        HomeScreen(
                            profile = profile,
                            language = activeLanguage,
                            isOnline = isOnline,
                            pendingSyncCount = pendingSyncCount,
                            downloadedTextbookCount = textbookLibraryState.books.count { it.isDownloaded },
                            playbackState = playbackState,
                            onSelectLanguage = { viewModel.selectStudentLanguage(it) },
                            onSelectBoard = { viewModel.selectEducationBoard(it) },
                            onSpeakGreeting = {
                                viewModel.speakText(
                                    "${activeLanguage.greeting} ${profile.childName}! ${activeLanguage.whatLearnedPrompt}",
                                    activeLanguage
                                )
                            },
                            onStopSpeaking = { viewModel.stopSpeaking() },
                            onReplaySpeaking = { viewModel.replayLastSpoken(activeLanguage) },
                            onOpenLiveVoice = {
                                if (!navController.popBackStack(BoliGuruRoutes.LIVE_VOICE, inclusive = false)) {
                                    navController.navigate(BoliGuruRoutes.LIVE_VOICE) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onOpenTextbookCamera = { navController.navigate(BoliGuruRoutes.TEXTBOOK_CAMERA) },
                            onOpenTextbookLibrary = { navController.navigate(BoliGuruRoutes.TEXTBOOK_LIBRARY) },
                            onOpenVoiceQuiz = { navController.navigate(BoliGuruRoutes.VOICE_QUIZ) },
                            onOpenProgress = { navController.navigate(BoliGuruRoutes.PROGRESS) },
                            onOpenParentMode = { navController.navigate(BoliGuruRoutes.PARENT_MODE) }
                        )
                    }

                    composable(BoliGuruRoutes.LIVE_VOICE) {
                        val isRoot = navController.previousBackStackEntry == null
                        LiveVoiceScreen(
                            state = liveVoiceState,
                            language = activeLanguage,
                            classLevel = profile.classLevel,
                            boardShortName = activeBoard.shortName,
                            isOnline = isOnline,
                            autoStartOnLaunch = true,
                            isRootLaunchScreen = isRoot,
                            onBack = {
                                viewModel.stopLiveVoiceTeacher()
                                navController.popBackStack()
                            },
                            onOpenClassroomHome = {
                                viewModel.stopLiveVoiceTeacher()
                                navController.navigate(BoliGuruRoutes.HOME) {
                                    launchSingleTop = true
                                }
                            },
                            onStartLive = { topicHint -> viewModel.startLiveVoiceTeacher(topicHint) },
                            onStopLive = { viewModel.stopLiveVoiceTeacher() },
                            onSendLiveNudge = { viewModel.sendLiveVoiceNudge(it) },
                            onToggleSpeakerphone = { viewModel.toggleLiveSpeakerphone() },
                            onSelectLanguage = { viewModel.selectStudentLanguage(it) },
                            onSubmitTextbookPhoto = { bmp -> viewModel.submitLiveTextbookPhoto(bmp) },
                            onSelectLessonMediaMode = { mode -> viewModel.setLiveLessonMediaMode(mode) },
                            onSelectVideoDuration = { duration -> viewModel.setLiveVideoDuration(duration) },
                            onCreateAiVideo = { duration -> viewModel.generateLivePhotoAiVideo(duration) },
                            onReplayPhotoAudio = { viewModel.replayLivePhotoLessonAudio() },
                            onSpeakNarration = { text -> viewModel.speakText(text, activeLanguage) },
                            onClearPhotoLesson = { viewModel.clearLivePhotoLesson() }
                        )
                    }

                    composable(BoliGuruRoutes.TEXTBOOK_CAMERA) {
                        TextbookCameraScreen(
                            state = textbookState,
                            language = activeLanguage,
                            classLevel = profile.classLevel,
                            boardShortName = activeBoard.shortName,
                            playbackState = playbackState,
                            speechState = speechState,
                            onBack = {
                                viewModel.stopSpeaking()
                                viewModel.stopVoiceListening()
                                navController.popBackStack()
                            },
                            onBitmapSelected = { viewModel.setTextbookBitmap(it) },
                            onRotateBitmap = { viewModel.rotateTextbookBitmap() },
                            onAnalyzePage = { viewModel.analyzeTextbookPage() },
                            onSelectTab = { viewModel.setTextbookTab(it) },
                            onSelectVideoDuration = { duration -> viewModel.setTextbookVideoDuration(duration) },
                            onCreateAiVideo = { duration -> viewModel.generateTextbookAiVideo(duration) },
                            onSpeakText = { text -> viewModel.speakText(text, activeLanguage) },
                            onStopSpeaking = { viewModel.stopSpeaking() },
                            onReplaySpeaking = { viewModel.replayLastSpoken(activeLanguage) },
                            onStartListening = { onResult ->
                                viewModel.startVoiceListening(activeLanguage, onResult)
                            },
                            onStopListening = { viewModel.stopVoiceListening() },
                            onAnswerQuizQuestion = { question, answer ->
                                viewModel.answerTextbookQuizQuestion(question, answer)
                            }
                        )
                    }

                    composable(BoliGuruRoutes.TEXTBOOK_LIBRARY) {
                        TextbookLibraryScreen(
                            state = textbookLibraryState,
                            classLevel = profile.classLevel,
                            board = activeBoard,
                            language = activeLanguage,
                            isOnline = isOnline,
                            officialPortalUrl = viewModel.officialPortalUrlForActiveBoard(),
                            playbackState = playbackState,
                            speechState = speechState,
                            onBack = {
                                viewModel.stopSpeaking()
                                viewModel.stopVoiceListening()
                                viewModel.closePdfReader()
                                navController.popBackStack()
                            },
                            onAutoDiscoverIfEmpty = { viewModel.discoverBoardTextbooksIfEmpty() },
                            onDiscoverBooks = { viewModel.discoverBoardTextbooks() },
                            onDownloadBook = { book -> viewModel.downloadSingleTextbook(book) },
                            onDownloadAllBooks = { viewModel.downloadAllBoardTextbooks() },
                            onImportLocalPdf = { uri, fileName ->
                                viewModel.importLocalTextbookPdf(uri, fileName)
                            },
                            onDeleteBook = { book -> viewModel.deleteDownloadedTextbook(book) },
                            onSearchQueryChange = { q -> viewModel.updateTextbookSearchQuery(q) },
                            onVoiceSearch = { viewModel.listenForPoemSearch() },
                            onStopVoiceSearch = { viewModel.stopVoiceListening() },
                            onSpeakChapter = { book, chapter ->
                                viewModel.speakChapterExplanation(book, chapter)
                            },
                            onStopSpeaking = { viewModel.stopSpeaking() },
                            onReplaySpeaking = { viewModel.replayLastSpoken(activeLanguage) },
                            onQuizChapter = { book, chapter ->
                                viewModel.startQuizForTextbookChapter(book, chapter)
                                navController.navigate(BoliGuruRoutes.VOICE_QUIZ)
                            },
                            onAskLiveTeacherAboutQuery = { query ->
                                viewModel.stopSpeaking()
                                viewModel.startLiveVoiceTeacher(topicHint = query)
                                if (!navController.popBackStack(BoliGuruRoutes.LIVE_VOICE, inclusive = false)) {
                                    navController.navigate(BoliGuruRoutes.LIVE_VOICE) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onOpenPdfReader = { book -> viewModel.openPdfReader(book) },
                            onNavigatePdfPage = { delta -> viewModel.navigatePdfPage(delta) },
                            onClosePdfReader = { viewModel.closePdfReader() },
                            onExplainActivePdfPage = {
                                if (viewModel.sendActivePdfPageToVoiceOver()) {
                                    navController.navigate(BoliGuruRoutes.TEXTBOOK_CAMERA)
                                }
                            },
                            onQuizActivePdfPage = {
                                if (viewModel.sendActivePdfPageToQuiz()) {
                                    navController.navigate(BoliGuruRoutes.VOICE_QUIZ)
                                }
                            }
                        )
                    }

                    composable(BoliGuruRoutes.VOICE_QUIZ) {
                        val quizLang = remember(quizState.quizLanguageCode, activeLanguage.code) {
                            if (quizState.quizLanguageCode.isNotBlank()) {
                                LanguageRegistry.findByCode(quizState.quizLanguageCode)
                            } else {
                                activeLanguage
                            }
                        }
                        VoiceQuizScreen(
                            state = quizState,
                            language = quizLang,
                            classLevel = profile.classLevel,
                            boardShortName = activeBoard.shortName,
                            playbackState = playbackState,
                            speechState = speechState,
                            onBack = {
                                viewModel.stopSpeaking()
                                viewModel.stopVoiceListening()
                                navController.popBackStack()
                            },
                            onSelectBookPhoto = { viewModel.setQuizBookPhoto(it) },
                            onRotateBookPhoto = { viewModel.rotateQuizBookPhoto() },
                            onStartBookPhotoQuiz = { difficulty ->
                                viewModel.startBookPhotoQuiz(difficulty)
                            },
                            onStartQuiz = { subject, topic, difficulty ->
                                viewModel.startOralQuiz(subject, topic, difficulty)
                            },
                            onSelectOption = { idx -> viewModel.submitQuizOption(idx) },
                            onReadQuestionAndOptions = { viewModel.speakCurrentQuizQuestionAndOptions() },
                            onReadSingleOption = { idx -> viewModel.speakSingleQuizOption(idx) },
                            onSubmitAnswer = { viewModel.submitQuizAnswer(it) },
                            onNextQuestion = { viewModel.advanceToNextQuizQuestion() },
                            onRetryMissedQuestions = { viewModel.retryMissedQuizQuestions() },
                            onResetQuiz = { viewModel.resetQuiz() },
                            onStartListening = { onResult ->
                                viewModel.startVoiceListening(quizLang, onResult)
                            },
                            onStopListening = { viewModel.stopVoiceListening() },
                            onSpeakText = { text -> viewModel.speakText(text, quizLang) },
                            onStopSpeaking = { viewModel.stopSpeaking() },
                            onReplaySpeaking = { viewModel.replayLastSpoken(quizLang) }
                        )
                    }

                    composable(BoliGuruRoutes.PROGRESS) {
                        ProgressScreen(
                            profile = profile,
                            sessionsState = sessionsState,
                            quizState = quizAttemptsState,
                            offlineLessons = offlineLessons,
                            playbackState = playbackState,
                            onBack = {
                                viewModel.stopSpeaking()
                                navController.popBackStack()
                            },
                            onSpeakLesson = { text, lang -> viewModel.speakText(text, lang) },
                            onStopSpeaking = { viewModel.stopSpeaking() },
                            onReplaySpeaking = { viewModel.replayLastSpoken(activeLanguage) }
                        )
                    }

                    composable(BoliGuruRoutes.PARENT_MODE) {
                        ParentModeScreen(
                            profile = profile,
                            parentState = parentState,
                            parentLanguage = parentLanguage,
                            playbackState = playbackState,
                            onBack = {
                                viewModel.stopSpeaking()
                                navController.popBackStack()
                            },
                            onVerifyPin = { viewModel.verifyParentPin(it) },
                            onLock = { viewModel.lockParentMode() },
                            onSelectParentLanguage = { viewModel.selectParentLanguage(it) },
                            onRefreshReport = { viewModel.generateParentReport() },
                            onSpeakReport = { text, lang -> viewModel.speakText(text, lang) },
                            onStopSpeaking = { viewModel.stopSpeaking() },
                            onReplaySpeaking = { viewModel.replayLastSpoken(parentLanguage) },
                            onUpdateChildDetails = { name, classLevel, boardCode, langCode, onDone ->
                                viewModel.updateChildDetailsFromParent(
                                    name = name,
                                    classLevel = classLevel,
                                    educationBoardCode = boardCode,
                                    preferredLanguageCode = langCode,
                                    onComplete = onDone
                                )
                            },
                            onDeleteAllData = {
                                viewModel.deleteAllChildData {
                                    viewModel.lockParentMode()
                                }
                            },
                            onSignOut = {
                                viewModel.stopSpeaking()
                                viewModel.stopLiveVoiceTeacher()
                                viewModel.lockParentMode()
                                signOutFromBoliGuru(credentialManager, scope)
                            }
                        )
                    }
                }
            }
        }
    }
}

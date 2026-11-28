package com.example.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ConnectivityMonitor
import com.example.core.EducationBoard
import com.example.core.EducationBoardRegistry
import com.example.core.LanguageCapability
import com.example.core.LanguageRegistry
import com.example.core.hashPin
import com.example.data.ai.AIModelProvider
import com.example.data.ai.ChatStreamEvent
import com.example.data.ai.ChatTurn
import com.example.data.ai.ChatbotRole
import com.example.data.ai.EducationalResourceFinder
import com.example.data.ai.EducationalResourceResult
import com.example.data.ai.GeminiChatMessage
import com.example.data.ai.GeminiChatService
import com.example.data.ai.GeminiVideoInteractionsService
import com.example.data.ai.GeneratedVideoResult
import com.example.data.ai.HomeworkResponse
import com.example.data.ai.ImageLearningResponse
import com.example.data.ai.ImageUnderstandingProvider
import com.example.data.ai.ParentReportResponse
import com.example.data.ai.QuizEvaluationResponse
import com.example.data.ai.QuizQuestionItem
import com.example.data.ai.SpeechListeningStatus
import com.example.data.ai.SpeechRecognitionProvider
import com.example.data.ai.SpeechRecognitionState
import com.example.data.ai.StoryResponse
import com.example.data.ai.TeachResponse
import com.example.data.ai.TextToSpeechProvider
import com.example.data.ai.VideoAspectRatio
import com.example.data.ai.VideoDurationOption
import com.example.data.ai.VoicePlaybackState
import com.example.data.ai.VoicePlaybackStatus
import com.example.data.firestore.BoliGuruFirestoreRepository
import com.example.data.firestore.LearningMode
import com.example.data.firestore.LearningSession
import com.example.data.firestore.QuizAttempt
import com.example.data.firestore.QuizDifficulty
import com.example.data.firestore.SavedLesson
import com.example.data.firestore.StudentProfile
import com.example.data.local.BuiltInCurriculumSeeds
import com.example.data.local.CachedLessonEntity
import com.example.data.local.DownloadedTextbookEntity
import com.example.data.local.OfflineLearningDao
import com.example.data.local.PendingSessionEntity
import com.example.data.textbook.BoardTextbookRepository
import com.example.data.textbook.PoemSearchMatch
import com.example.data.textbook.TextbookChapterItem
import com.example.data.voice.GeminiLiveVoiceManager
import com.example.data.voice.LiveVoiceState
import com.example.data.voice.LiveVoiceStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "BoliGuruViewModel"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class RevisionMessage(
    val id: Long = System.nanoTime(),
    val isFromTeacher: Boolean,
    val text: String,
    val explanation: String = "",
    val example: String = "",
    val nextQuestion: String = "",
    val evaluationBadge: String = "",
    val languageCode: String = "hi"
)

data class RevisionUiState(
    val topic: String = "",
    val subject: String = "General",
    val messages: List<RevisionMessage> = emptyList(),
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val scorePercent: Int = 0,
    val conceptsUnderstood: List<String> = emptyList(),
    val conceptsToRevise: List<String> = emptyList(),
    val sessionSaved: Boolean = false,
    val languageSwitchNotice: String? = null
)

data class TextbookUiState(
    val selectedBitmap: Bitmap? = null,
    val rotationDegrees: Float = 0f,
    val isAnalyzing: Boolean = false,
    val result: ImageLearningResponse? = null,
    val activeTab: Int = 0, // 0 = Explain, 1 = Story, 2 = Quiz
    val errorMessage: String? = null,
    val evaluationFeedback: QuizEvaluationResponse? = null,
    val isEvaluatingAnswer: Boolean = false,
    val isSearchingResources: Boolean = false,
    val educationalResource: EducationalResourceResult? = null,
    val selectedVideoDuration: VideoDurationOption = VideoDurationOption.MEDIUM_20S,
    val isGeneratingAiVideo: Boolean = false,
    val aiVideoStatus: String = "",
    val aiVideoError: String? = null,
    val aiVideoResult: GeneratedVideoResult? = null
)

data class HomeworkUiState(
    val questionImage: Bitmap? = null,
    val isSolving: Boolean = false,
    val result: HomeworkResponse? = null,
    val errorMessage: String? = null
)

data class StoryUiState(
    val isGenerating: Boolean = false,
    val story: StoryResponse? = null,
    val errorMessage: String? = null
)

data class QuizUiState(
    val subject: String = "Science",
    val topic: String = "Plants",
    val difficulty: QuizDifficulty = QuizDifficulty.EASY,
    val bookPhotoBitmap: Bitmap? = null,
    val bookPhotoRotation: Float = 0f,
    val isFromBookPhoto: Boolean = false,
    val contentType: String = "LESSON", // POEM, STORY, LESSON
    val storyOrPoemRecap: String = "",
    val quizLanguageCode: String = "",
    val isLoading: Boolean = false,
    val questions: List<QuizQuestionItem> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val submittedAnswerText: String = "",
    val isEvaluating: Boolean = false,
    val latestEvaluation: QuizEvaluationResponse? = null,
    val correctCount: Int = 0,
    val partialCount: Int = 0,
    val incorrectCount: Int = 0,
    val streakCount: Int = 0,
    val starsEarned: Int = 0,
    val missedQuestions: List<QuizQuestionItem> = emptyList(),
    val conceptsUnderstood: List<String> = emptyList(),
    val conceptsToRevise: List<String> = emptyList(),
    val isFinished: Boolean = false,
    val errorMessage: String? = null
)

data class ParentUiState(
    val isUnlocked: Boolean = false,
    val pinError: String? = null,
    val isGeneratingReport: Boolean = false,
    val report: ParentReportResponse? = null,
    val reportError: String? = null,
    val isSavingProfileEdit: Boolean = false,
    val profileEditMessage: String? = null,
    val profileEditError: String? = null,
    val isDeletingData: Boolean = false,
    val deleteMessage: String? = null
)

data class GeminiChatUiState(
    val activeRole: ChatbotRole = ChatbotRole.GENERAL_TUTOR,
    val selectedModel: String = ChatbotRole.GENERAL_TUTOR.defaultModel,
    val messages: List<GeminiChatMessage> = emptyList(),
    val isSending: Boolean = false,
    val errorMessage: String? = null
)

data class VideoStudioUiState(
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
    val sourcePhoto: Bitmap? = null,
    val isGenerating: Boolean = false,
    val statusMessage: String = "",
    val result: GeneratedVideoResult? = null,
    val errorMessage: String? = null
)

data class TextbookLibraryUiState(
    val books: List<DownloadedTextbookEntity> = emptyList(),
    val isDiscovering: Boolean = false,
    val downloadingBookIds: Set<String> = emptySet(),
    val isDownloadingAll: Boolean = false,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val searchMatches: List<PoemSearchMatch> = emptyList(),
    val activePdfBook: DownloadedTextbookEntity? = null,
    val activePdfPageIndex: Int = 0,
    val activePdfBitmap: Bitmap? = null,
    val isRenderingPdfPage: Boolean = false
)

class BoliGuruViewModel(
    private val currentUserId: String,
    private val firestoreRepository: BoliGuruFirestoreRepository,
    private val offlineDao: OfflineLearningDao,
    private val aiProvider: AIModelProvider,
    private val imageProvider: ImageUnderstandingProvider,
    private val chatService: GeminiChatService,
    private val videoService: GeminiVideoInteractionsService,
    private val ttsProvider: TextToSpeechProvider,
    private val speechProvider: SpeechRecognitionProvider,
    private val liveVoiceManager: GeminiLiveVoiceManager,
    private val connectivityMonitor: ConnectivityMonitor,
    private val resourceFinder: EducationalResourceFinder = EducationalResourceFinder(),
    private val textbookRepository: BoardTextbookRepository? = null
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = connectivityMonitor.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), connectivityMonitor.isCurrentlyOnline())

    val profileState: StateFlow<DataUiState<StudentProfile?>> =
        firestoreRepository.observeStudentProfile(currentUserId)
            .map<StudentProfile?, DataUiState<StudentProfile?>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing student profile", rootError)
                emit(DataUiState.Error(rootError.message ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val sessionsState: StateFlow<DataUiState<List<LearningSession>>> =
        firestoreRepository.observeLearningSessions(currentUserId)
            .map<List<LearningSession>, DataUiState<List<LearningSession>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing sessions", rootError)
                emit(DataUiState.Error(rootError.message ?: "Failed to load sessions"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val quizAttemptsState: StateFlow<DataUiState<List<QuizAttempt>>> =
        firestoreRepository.observeQuizAttempts(currentUserId)
            .map<List<QuizAttempt>, DataUiState<List<QuizAttempt>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing quiz attempts", rootError)
                emit(DataUiState.Error(rootError.message ?: "Failed to load quizzes"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val savedLessonsState: StateFlow<DataUiState<List<SavedLesson>>> =
        firestoreRepository.observeSavedLessons(currentUserId)
            .map<List<SavedLesson>, DataUiState<List<SavedLesson>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing saved lessons", rootError)
                emit(DataUiState.Error(rootError.message ?: "Failed to load saved lessons"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val offlineLessons: StateFlow<List<CachedLessonEntity>> = offlineDao.observeAllLessons()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingSyncCount: StateFlow<Int> = offlineDao.observePendingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val voicePlaybackState: StateFlow<VoicePlaybackState> = ttsProvider.playbackState
    val speechRecognitionState: StateFlow<SpeechRecognitionState> = speechProvider.recognitionState
    val liveVoiceState: StateFlow<LiveVoiceState> = liveVoiceManager.state

    private val _revisionState = MutableStateFlow(RevisionUiState())
    val revisionState: StateFlow<RevisionUiState> = _revisionState.asStateFlow()

    private val _textbookState = MutableStateFlow(TextbookUiState())
    val textbookState: StateFlow<TextbookUiState> = _textbookState.asStateFlow()

    private val _homeworkState = MutableStateFlow(HomeworkUiState())
    val homeworkState: StateFlow<HomeworkUiState> = _homeworkState.asStateFlow()

    private val _storyState = MutableStateFlow(StoryUiState())
    val storyState: StateFlow<StoryUiState> = _storyState.asStateFlow()

    private val _quizState = MutableStateFlow(QuizUiState())
    val quizState: StateFlow<QuizUiState> = _quizState.asStateFlow()

    private val _parentState = MutableStateFlow(ParentUiState())
    val parentState: StateFlow<ParentUiState> = _parentState.asStateFlow()

    private val _chatState = MutableStateFlow(GeminiChatUiState())
    val chatState: StateFlow<GeminiChatUiState> = _chatState.asStateFlow()

    private val _videoState = MutableStateFlow(VideoStudioUiState())
    val videoState: StateFlow<VideoStudioUiState> = _videoState.asStateFlow()

    private val _textbookLibraryState = MutableStateFlow(TextbookLibraryUiState())
    val textbookLibraryState: StateFlow<TextbookLibraryUiState> = _textbookLibraryState.asStateFlow()

    private val _setupError = MutableStateFlow<String?>(null)
    val setupError: StateFlow<String?> = _setupError.asStateFlow()

    private val _isSavingSetup = MutableStateFlow(false)
    val isSavingSetup: StateFlow<Boolean> = _isSavingSetup.asStateFlow()

    private var liveStartJob: Job? = null
    private var handsFreeLoopJob: Job? = null
    private var livePhotoJob: Job? = null
    private var livePhotoVideoJob: Job? = null
    private var liveResourceJob: Job? = null
    private var textbookResourceJob: Job? = null
    private var textbookVideoJob: Job? = null
    private var quizJob: Job? = null
    private var textbookObserveJob: Job? = null
    private var textbookLibraryJob: Job? = null
    private var pdfRenderJob: Job? = null
    @Volatile
    private var pendingManualLiveReply: CompletableDeferred<String?>? = null

    init {
        seedOfflineCurriculumIfNeeded()
        observeConnectivityForSync()
        observeBoardTextbooksForProfile()
    }

    private fun seedOfflineCurriculumIfNeeded() {
        viewModelScope.launch {
            runCatching {
                if (offlineDao.getLessonCount() == 0) {
                    offlineDao.insertLessons(BuiltInCurriculumSeeds.classes1To5Seeds)
                }
            }
        }
    }

    private fun observeConnectivityForSync() {
        viewModelScope.launch {
            connectivityMonitor.isOnlineFlow.collect { online ->
                if (online) {
                    syncPendingSessions()
                }
            }
        }
    }

    private suspend fun syncPendingSessions() {
        val pending = runCatching { offlineDao.getPendingSessions() }.getOrDefault(emptyList())
        for (item in pending) {
            val result = firestoreRepository.saveLearningSession(
                userId = currentUserId,
                mode = LearningMode.fromRaw(item.mode),
                subject = item.subject,
                topic = item.topic,
                languageCode = item.languageCode,
                summary = item.summary,
                scorePercent = item.scorePercent,
                conceptsUnderstood = item.conceptsUnderstoodCsv.split("|").filter { it.isNotBlank() },
                conceptsToRevise = item.conceptsToReviseCsv.split("|").filter { it.isNotBlank() },
                messageCount = item.messageCount
            )
            if (result.isSuccess) {
                offlineDao.deletePendingSession(item.localId)
            }
        }
    }

    fun currentProfile(): StudentProfile? = (profileState.value as? DataUiState.Success)?.data

    fun activeLanguage(): LanguageCapability =
        LanguageRegistry.findByCode(currentProfile()?.preferredLanguageCode)

    fun activeBoard(): EducationBoard =
        EducationBoardRegistry.findByCode(currentProfile()?.educationBoard)

    fun activeClassLevel(): Int =
        (currentProfile()?.classLevel ?: 3).coerceIn(1, 5)

    fun parentLanguage(): LanguageCapability =
        LanguageRegistry.findByCode(currentProfile()?.parentLanguageCode ?: currentProfile()?.preferredLanguageCode)

    // --- GUARDIAN SETUP & PROFILE ---

    fun saveGuardianSetup(
        childName: String,
        classLevel: Int,
        educationBoardCode: String,
        preferredLanguageCode: String,
        parentPin: String,
        consentAccepted: Boolean
    ) {
        if (childName.isBlank()) {
            _setupError.value = "Please enter your child's first name or nickname."
            return
        }
        if (parentPin.length != 4 || !parentPin.all { it.isDigit() }) {
            _setupError.value = "Please set a 4-digit Parent Mode PIN."
            return
        }
        if (!consentAccepted) {
            _setupError.value = "Guardian consent is required before saving child learning progress."
            return
        }

        val resolvedBoard = EducationBoardRegistry.findByCode(educationBoardCode)
        viewModelScope.launch {
            _isSavingSetup.value = true
            _setupError.value = null
            val result = firestoreRepository.createStudentProfile(
                userId = currentUserId,
                childName = childName,
                classLevel = classLevel,
                educationBoard = resolvedBoard.code,
                preferredLanguageCode = preferredLanguageCode,
                parentLanguageCode = preferredLanguageCode,
                parentPinHash = hashPin(parentPin),
                guardianConsentGiven = true
            )
            _isSavingSetup.value = false
            result.onFailure { err ->
                _setupError.value = err.localizedMessage ?: "Could not save profile. Please try again."
            }
        }
    }

    fun selectStudentLanguage(languageCode: String) {
        viewModelScope.launch {
            firestoreRepository.updateLanguagePreference(currentUserId, languageCode)
        }
    }

    fun selectEducationBoard(boardCode: String) {
        val board = EducationBoardRegistry.findByCode(boardCode)
        viewModelScope.launch {
            firestoreRepository.updateEducationBoard(currentUserId, board.code)
        }
    }

    fun selectParentLanguage(languageCode: String) {
        viewModelScope.launch {
            firestoreRepository.updateParentLanguagePreference(currentUserId, languageCode)
        }
    }

    // --- VOICE HELPERS ---

    fun speakText(text: String, language: LanguageCapability = activeLanguage()) {
        viewModelScope.launch {
            ttsProvider.speak(text, language, preferOffline = !isOnline.value)
        }
    }

    fun stopSpeaking() {
        ttsProvider.stop()
    }

    fun replayLastSpoken(language: LanguageCapability = activeLanguage()) {
        ttsProvider.replayLast(language)
    }

    fun startVoiceListening(
        language: LanguageCapability = activeLanguage(),
        onTranscript: (String) -> Unit
    ) {
        ttsProvider.stop()
        speechProvider.startListening(language, onTranscript)
    }

    fun stopVoiceListening() {
        speechProvider.stopListening()
    }

    fun clearSpeechError() {
        speechProvider.clearError()
    }

    // --- FEATURE 1: "WHAT DID YOU LEARN TODAY?" ---

    fun startFreshRevisionIfEmpty() {
        val current = _revisionState.value
        if (current.messages.isNotEmpty()) return
        val lang = activeLanguage()
        val greeting = "${lang.greeting} ${lang.whatLearnedPrompt}"
        _revisionState.value = RevisionUiState(
            messages = listOf(
                RevisionMessage(
                    isFromTeacher = true,
                    text = greeting,
                    languageCode = lang.code
                )
            )
        )
        speakText(greeting, lang)
    }

    fun resetRevisionSession() {
        ttsProvider.stop()
        _revisionState.value = RevisionUiState()
        startFreshRevisionIfEmpty()
    }

    fun sendRevisionUtterance(utterance: String) {
        val clean = utterance.trim()
        if (clean.isEmpty()) return

        val profile = currentProfile()
        val childName = profile?.childName ?: "Friend"
        val classLevel = profile?.classLevel ?: 3

        // Check for explicit voice language switch request ("Explain in English", "मला मराठीत समजावून सांग", etc.)
        val detectedSwitch = LanguageRegistry.detectLanguageSwitchRequest(clean)
        val effectiveLanguage = detectedSwitch ?: activeLanguage()
        if (detectedSwitch != null && detectedSwitch.code != profile?.preferredLanguageCode) {
            selectStudentLanguage(detectedSwitch.code)
        }

        val currentMessages = _revisionState.value.messages + RevisionMessage(
            isFromTeacher = false,
            text = clean,
            languageCode = effectiveLanguage.code
        )

        if (!isOnline.value) {
            _revisionState.value = _revisionState.value.copy(
                messages = currentMessages,
                errorMessage = "Internet is offline right now. Open 'My Progress' to revise saved offline lessons!"
            )
            return
        }

        _revisionState.value = _revisionState.value.copy(
            messages = currentMessages,
            isProcessing = true,
            errorMessage = null,
            languageSwitchNotice = detectedSwitch?.let { "Switched teacher language to ${it.nativeName} (${it.englishName})" }
        )

        viewModelScope.launch {
            val history = currentMessages.dropLast(1).map {
                ChatTurn(role = if (it.isFromTeacher) "teacher" else "student", text = it.text)
            }
            val result = aiProvider.conductRevisionTurn(
                childName = childName,
                classLevel = classLevel,
                language = effectiveLanguage,
                history = history,
                studentUtterance = clean
            )

            result.onSuccess { teach ->
                handleTeachResponse(teach, effectiveLanguage)
            }.onFailure { err ->
                _revisionState.value = _revisionState.value.copy(
                    isProcessing = false,
                    errorMessage = err.localizedMessage ?: "Boli-Guru could not reply right now."
                )
            }
        }
    }

    private fun handleTeachResponse(teach: TeachResponse, language: LanguageCapability) {
        val teacherMsg = RevisionMessage(
            isFromTeacher = true,
            text = teach.spokenResponse,
            explanation = teach.explanation,
            example = teach.example,
            nextQuestion = teach.nextQuestion,
            evaluationBadge = teach.evaluationResult,
            languageCode = language.code
        )
        val updatedUnderstood = (_revisionState.value.conceptsUnderstood + teach.correctConcepts).distinct().take(15)
        val updatedRevise = (_revisionState.value.conceptsToRevise + teach.missingConcepts).distinct().take(15)

        val updatedMessages = _revisionState.value.messages + teacherMsg
        _revisionState.value = _revisionState.value.copy(
            subject = teach.subject.ifBlank { _revisionState.value.subject },
            topic = teach.topic.ifBlank { _revisionState.value.topic },
            messages = updatedMessages,
            isProcessing = false,
            scorePercent = teach.score,
            conceptsUnderstood = updatedUnderstood,
            conceptsToRevise = updatedRevise,
            errorMessage = null
        )

        val fullSpoken = buildString {
            append(teach.spokenResponse)
            if (teach.nextQuestion.isNotBlank() && !teach.spokenResponse.contains(teach.nextQuestion)) {
                append(" ")
                append(teach.nextQuestion)
            }
        }
        if (teach.audioRequired && fullSpoken.isNotBlank()) {
            speakText(fullSpoken, language)
        }

        if (teach.sessionCompleted && !_revisionState.value.sessionSaved) {
            saveCurrentRevisionSession()
        }
    }

    fun saveCurrentRevisionSession() {
        val state = _revisionState.value
        if (state.messages.size <= 1) return
        val lang = activeLanguage()
        val summary = state.messages.lastOrNull { it.isFromTeacher }?.let {
            "${it.text} ${it.explanation}".trim()
        } ?: "Daily school revision on ${state.topic.ifBlank { "school topics" }}"

        viewModelScope.launch {
            if (isOnline.value) {
                firestoreRepository.saveLearningSession(
                    userId = currentUserId,
                    mode = LearningMode.WHAT_I_LEARNED,
                    subject = state.subject.ifBlank { "General" },
                    topic = state.topic.ifBlank { "Daily Revision" },
                    languageCode = lang.code,
                    summary = summary,
                    scorePercent = state.scorePercent.coerceIn(50, 100),
                    conceptsUnderstood = state.conceptsUnderstood,
                    conceptsToRevise = state.conceptsToRevise,
                    messageCount = state.messages.size
                )
            } else {
                offlineDao.insertPendingSession(
                    PendingSessionEntity(
                        mode = LearningMode.WHAT_I_LEARNED.name,
                        subject = state.subject.ifBlank { "General" },
                        topic = state.topic.ifBlank { "Daily Revision" },
                        languageCode = lang.code,
                        summary = summary,
                        scorePercent = state.scorePercent.coerceIn(50, 100),
                        conceptsUnderstoodCsv = state.conceptsUnderstood.joinToString("|"),
                        conceptsToReviseCsv = state.conceptsToRevise.joinToString("|"),
                        messageCount = state.messages.size
                    )
                )
            }
            _revisionState.value = _revisionState.value.copy(sessionSaved = true)
        }
    }

    // --- LIVE VOICE CONVERSATION (gemini-3.8-live + Automatic Hands-Free Loop Fallback) ---

    fun startLiveVoiceTeacher(topicHint: String? = null) {
        if (!isOnline.value) {
            return
        }
        liveStartJob?.cancel()
        handsFreeLoopJob?.cancel()
        livePhotoJob?.cancel()
        livePhotoVideoJob?.cancel()
        liveResourceJob?.cancel()
        pendingManualLiveReply?.cancel()
        pendingManualLiveReply = null
        ttsProvider.stop()
        speechProvider.stopListening()

        val profile = currentProfile()
        val lang = activeLanguage()
        val board = activeBoard()
        liveStartJob = viewModelScope.launch {
            val connectedLive = liveVoiceManager.startLiveConversation(
                childName = profile?.childName ?: "Friend",
                classLevel = profile?.classLevel ?: 3,
                language = lang,
                educationBoard = board,
                topicHint = topicHint,
                onStreamInterrupted = {
                    viewModelScope.launch {
                        if (isOnline.value) {
                            startHandsFreeAssistantLoop(topicHint)
                        }
                    }
                }
            )
            if (!connectedLive && isActive) {
                startHandsFreeAssistantLoop(topicHint)
            }
        }
    }

    /**
     * Called right from the Live Assistant when a young student snaps a photo or uploads a screenshot
     * of today's poem, story, or lesson ("मी हे शिकलो!"):
     * 1. Auto-detects the language written in the photo/screenshot.
     * 2. Searches Google & YouTube (via Firebase AI Logic Grounding) for a free safe educational
     *    YouTube video (played strictly inside our locked in-app embed player — NEVER leaving the app!)
     *    plus animated storyboard frames in parallel.
     * 3. First asks "यात काय होतं?" ("What was in this?") and listens warmly.
     * 4. Explains the poem/story/lesson completely like a caring primary-school teacher, showing
     *    "ही कविता अशी म्हणता येते" / "How to recite/say it" both on screen and aloud.
     * 5. Asks "तुला यातून काय समजलं?" ("What did you understand?") and continues strict on-topic
     *    follow-up questions with patient re-asking (for 4-5 yr olds) and joyful शाबासकी praise!
     */
    fun submitLiveTextbookPhoto(bitmap: Bitmap, studentNote: String = "") {
        if (!isOnline.value) {
            liveVoiceManager.updatePhotoLessonState {
                it.copy(errorMessage = "Internet is needed to read your textbook photo.")
            }
            return
        }

        liveStartJob?.cancel()
        handsFreeLoopJob?.cancel()
        livePhotoJob?.cancel()
        livePhotoVideoJob?.cancel()
        liveResourceJob?.cancel()
        pendingManualLiveReply?.cancel()
        pendingManualLiveReply = null
        ttsProvider.stop()
        speechProvider.stopListening()

        val profile = currentProfile()
        val childName = profile?.childName ?: "Friend"
        val classLevel = profile?.classLevel ?: 3
        val initialLang = activeLanguage()
        val childCaption = studentNote.trim().ifBlank {
            when (initialLang.code) {
                "mr" -> "📸 मी आज पुस्तकात हे शिकलो!"
                "hi" -> "📸 मैंने आज किताब में यह सीखा!"
                else -> "📸 I learned this page in school today!"
            }
        }

        livePhotoJob = viewModelScope.launch {
            liveVoiceManager.stopLiveConversation()
            val startTranscript = listOf(false to childCaption)
            liveVoiceManager.updatePhotoLessonState {
                it.copy(
                    status = LiveVoiceStatus.LIVE_ACTIVE,
                    statusLabel = "Reading your textbook page & detecting language...",
                    handsFreeLoopActive = true,
                    handsFreePhaseLabel = "Detecting language & reading your textbook photo...",
                    activeLanguageName = initialLang.nativeName,
                    liveTranscriptLog = startTranscript,
                    suggestPhotoPrompt = false,
                    textbookPhotoBitmap = bitmap,
                    isAnalyzingTextbookPhoto = true,
                    detectedPhotoLanguageName = null,
                    photoLessonResult = null,
                    isGeneratingLessonVideo = false,
                    lessonVideoStatus = "",
                    lessonVideoResult = null,
                    isSearchingResources = false,
                    educationalResource = null,
                    latestPraiseMessage = null,
                    errorMessage = null
                )
            }

            val board = activeBoard()
            val analysisResult = imageProvider.analyzeTextbookPage(
                childName = childName,
                classLevel = classLevel,
                language = initialLang,
                pageBitmap = bitmap,
                studentNote = childCaption,
                educationBoard = board
            )

            analysisResult.onFailure { err ->
                Log.e(TAG, "Live textbook photo analysis failed", err)
                liveVoiceManager.updatePhotoLessonState {
                    it.copy(
                        isAnalyzingTextbookPhoto = false,
                        suggestPhotoPrompt = true,
                        handsFreePhaseLabel = "Could not read photo — try taking a clearer picture!",
                        errorMessage = err.localizedMessage ?: "Could not read the textbook page right now."
                    )
                }
            }.onSuccess { imgResult ->
                val detectedLang = LanguageRegistry.findExactByCodeOrName(imgResult.detectedLanguageCode)
                    ?: LanguageRegistry.findExactByCodeOrName(imgResult.detectedLanguageName)
                    ?: LanguageRegistry.findExactByCodeOrName(imgResult.language)
                    ?: initialLang

                if (detectedLang.code != activeLanguage().code) {
                    selectStudentLanguage(detectedLang.code)
                }

                val detectedDisplayName = "${detectedLang.nativeName} (${detectedLang.englishName})"

                if (!imgResult.imageReadable) {
                    val guidance = imgResult.guidanceIfUnreadable.ifBlank {
                        LanguageRegistry.photoSuggestionPrompt(detectedLang)
                    }
                    val updatedLog = liveVoiceManager.state.value.liveTranscriptLog + (true to guidance)
                    liveVoiceManager.updatePhotoLessonState {
                        it.copy(
                            isAnalyzingTextbookPhoto = false,
                            suggestPhotoPrompt = true,
                            activeLanguageName = detectedLang.nativeName,
                            detectedPhotoLanguageName = detectedDisplayName,
                            handsFreePhaseLabel = "Hold camera steady in good light and try again!",
                            liveTranscriptLog = updatedLog
                        )
                    }
                    speakAndWaitForCompletion(guidance, detectedLang)
                    return@launch
                }

                // Cache & save this photo lesson for progress + offline revision
                runCatching { cacheAndSaveTextbookLesson(imgResult, classLevel, detectedLang.code) }

                val contentLabel = when (imgResult.contentType.uppercase()) {
                    "POEM" -> "Poem"
                    "STORY" -> "Story"
                    else -> "Lesson"
                }

                liveVoiceManager.updatePhotoLessonState {
                    it.copy(
                        isAnalyzingTextbookPhoto = false,
                        activeLanguageName = detectedLang.nativeName,
                        detectedPhotoLanguageName = detectedDisplayName,
                        photoLessonResult = imgResult,
                        isSearchingResources = true,
                        isGeneratingLessonVideo = false,
                        lessonVideoStatus = "",
                        handsFreePhaseLabel = "Detected ${detectedLang.nativeName} $contentLabel (Class $classLevel • ${board.shortName})!"
                    )
                }

                // PRIORITY #1: Search Internet (Google + YouTube) first for Class + Education Board resources!
                liveResourceJob?.cancel()
                liveResourceJob = viewModelScope.launch {
                    val res = resourceFinder.findFreeResources(
                        topic = imgResult.detectedTopic,
                        subject = imgResult.detectedSubject,
                        contentType = imgResult.contentType,
                        classLevel = classLevel,
                        language = detectedLang,
                        extractedSummary = imgResult.extractedTextSummary,
                        educationBoard = board
                    )
                    var foundVerifiedVideo = false
                    res.onSuccess { eduResource ->
                        foundVerifiedVideo = eduResource.crossCheckVerified && eduResource.verifiedVideos.isNotEmpty()
                        liveVoiceManager.updatePhotoLessonState {
                            it.copy(
                                isSearchingResources = false,
                                educationalResource = eduResource
                            )
                        }
                    }.onFailure {
                        liveVoiceManager.updatePhotoLessonState {
                            it.copy(isSearchingResources = false)
                        }
                    }

                    // PRIORITY #2 fallback: Auto-create a 20s AI video if no verified YouTube video was found
                    if (!foundVerifiedVideo && isActive) {
                        generateLivePhotoAiVideo(liveVoiceManager.state.value.selectedVideoDuration)
                    }
                }

                // TEACHER STEP 1: First ask the child "यात काय होतं?" ("What was in this?") and listen!
                val firstLookPrompt = LanguageRegistry.whatWasInPhotoPrompt(
                    language = detectedLang,
                    topic = imgResult.detectedTopic,
                    contentType = imgResult.contentType
                )
                liveVoiceManager.updatePhotoLessonState {
                    it.copy(
                        handsFreePhaseLabel = "Asking: What was in this ${contentLabel.lowercase()}?",
                        liveTranscriptLog = it.liveTranscriptLog + (true to firstLookPrompt)
                    )
                }
                speakAndWaitForCompletion(firstLookPrompt, detectedLang)
                if (!isActive) return@launch

                liveVoiceManager.updatePhotoLessonState {
                    it.copy(handsFreePhaseLabel = "Listening... Tell me what you remember!")
                }
                val initialChildAttempt = awaitSpokenOrTypedReply(
                    language = detectedLang,
                    currentTranscript = liveVoiceManager.state.value.liveTranscriptLog
                )
                if (!isActive) return@launch

                val bridgeText = if (!initialChildAttempt.isNullOrBlank() && !LanguageRegistry.cannotExplainDetected(initialChildAttempt)) {
                    val praise = LanguageRegistry.praisePhrase(detectedLang)
                    liveVoiceManager.updatePhotoLessonState {
                        it.copy(
                            liveTranscriptLog = it.liveTranscriptLog + (false to initialChildAttempt),
                            latestPraiseMessage = praise
                        )
                    }
                    praise
                } else {
                    if (!initialChildAttempt.isNullOrBlank()) {
                        liveVoiceManager.updatePhotoLessonState {
                            it.copy(liveTranscriptLog = it.liveTranscriptLog + (false to initialChildAttempt))
                        }
                    }
                    LanguageRegistry.teacherWillExplainNowPrompt(detectedLang)
                }

                // TEACHER STEP 2: Full teacher-style explanation + "ही कविता अशी म्हणता येते..."
                val reciteHeading = LanguageRegistry.howToReciteHeading(detectedLang, imgResult.contentType)
                val fullExplanationSpeech = buildString {
                    if (bridgeText.isNotBlank()) append(bridgeText.trim())
                    if (imgResult.howToSayIt.isNotBlank()) {
                        if (isNotEmpty()) append(" ")
                        val howText = imgResult.howToSayIt.trim()
                        if (!howText.contains(reciteHeading.take(12), ignoreCase = true)) {
                            append(reciteHeading)
                            append(". ")
                        }
                        append(howText)
                    }
                    if (imgResult.explanation.isNotBlank()) {
                        if (isNotEmpty()) append(" ")
                        append(imgResult.explanation.trim())
                    }
                    if (imgResult.contentType.equals("STORY", ignoreCase = true) &&
                        imgResult.story.isNotBlank() &&
                        !imgResult.explanation.contains(imgResult.story.take(25))
                    ) {
                        if (isNotEmpty()) append(" ")
                        append(imgResult.story.trim())
                    }
                }.ifBlank { imgResult.explanation.ifBlank { imgResult.extractedTextSummary } }

                liveVoiceManager.updatePhotoLessonState {
                    it.copy(
                        handsFreePhaseLabel = "Boli-Guru is explaining '${imgResult.detectedTopic}' in ${detectedLang.nativeName}...",
                        liveTranscriptLog = it.liveTranscriptLog + (true to fullExplanationSpeech)
                    )
                }
                speakAndWaitForCompletion(fullExplanationSpeech, detectedLang)
                if (!isActive) return@launch

                // TEACHER STEP 3: Ask "तुला यातून काय समजलं?" ("What did you understand from this?")
                val understandQuestion = LanguageRegistry.whatDidYouUnderstandPrompt(detectedLang)
                liveVoiceManager.updatePhotoLessonState {
                    it.copy(
                        handsFreePhaseLabel = "Asking: What did you understand?",
                        liveTranscriptLog = it.liveTranscriptLog + (true to understandQuestion)
                    )
                }
                speakAndWaitForCompletion(understandQuestion, detectedLang)
                if (!isActive) return@launch

                // TEACHER STEP 4: Continuous strict on-topic Q&A loop with patient re-asking & शाबासकी praise!
                val seededHistory = mutableListOf(
                    ChatTurn(
                        role = "student",
                        text = "I showed a textbook page (${imgResult.contentType}) titled '${imgResult.detectedTopic}' in ${detectedLang.englishName}. Content: ${imgResult.extractedTextSummary}"
                    ),
                    ChatTurn(
                        role = "teacher",
                        text = "$fullExplanationSpeech\nQuestion just asked to student: $understandQuestion\nNext prepared follow-up questions strictly on '${imgResult.detectedTopic}': ${imgResult.quizQuestions.joinToString(" | ")}"
                    )
                )
                val seededTranscript = liveVoiceManager.state.value.liveTranscriptLog.toMutableList()
                handsFreeLoopJob?.cancel()
                handsFreeLoopJob = viewModelScope.launch {
                    runHandsFreeConversationLoop(
                        childName = childName,
                        classLevel = classLevel,
                        initialLanguage = detectedLang,
                        history = seededHistory,
                        transcriptLog = seededTranscript,
                        initialLastQuestion = understandQuestion,
                        lockedTopic = imgResult.detectedTopic
                    )
                }
            }
        }
    }

    fun setLiveLessonMediaMode(mode: String) {
        liveVoiceManager.updatePhotoLessonState { it.copy(lessonMediaMode = mode) }
    }

    fun setLiveVideoDuration(duration: VideoDurationOption) {
        liveVoiceManager.updatePhotoLessonState { it.copy(selectedVideoDuration = duration) }
    }

    fun generateLivePhotoAiVideo(duration: VideoDurationOption = liveVoiceManager.state.value.selectedVideoDuration) {
        val currentLiveState = liveVoiceManager.state.value
        val imgResult = currentLiveState.photoLessonResult ?: return
        if (!isOnline.value) {
            liveVoiceManager.updatePhotoLessonState {
                it.copy(
                    isGeneratingLessonVideo = false,
                    lessonVideoError = "Internet connection is required to create an AI short video."
                )
            }
            return
        }
        val profile = currentProfile()
        val classLevel = profile?.classLevel ?: 3
        val board = activeBoard()
        val detectedLang = LanguageRegistry.findExactByCodeOrName(imgResult.detectedLanguageCode) ?: activeLanguage()
        val contentLabel = when (imgResult.contentType.uppercase()) {
            "POEM" -> "Poem"
            "STORY" -> "Story"
            else -> "Lesson"
        }
        val visualPrompt = imgResult.videoScenePrompt.ifBlank {
            "Colorful Indian children's animated $contentLabel about ${imgResult.detectedTopic}: ${imgResult.extractedTextSummary.take(260)}"
        }

        livePhotoVideoJob?.cancel()
        liveVoiceManager.updatePhotoLessonState {
            it.copy(
                selectedVideoDuration = duration,
                isGeneratingLessonVideo = true,
                lessonVideoError = null,
                lessonVideoStatus = "Creating ${duration.seconds}s AI $contentLabel video..."
            )
        }
        livePhotoVideoJob = viewModelScope.launch {
            val videoRes = videoService.generateVideoFromText(
                prompt = visualPrompt,
                aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
                duration = duration,
                languageName = detectedLang.englishName,
                classLevel = classLevel,
                boardName = board.shortName,
                sourceBitmap = currentLiveState.textbookPhotoBitmap,
                onStatusUpdate = { status ->
                    liveVoiceManager.updatePhotoLessonState {
                        it.copy(lessonVideoStatus = status)
                    }
                }
            )
            videoRes.onSuccess { generated ->
                liveVoiceManager.updatePhotoLessonState {
                    it.copy(
                        isGeneratingLessonVideo = false,
                        lessonVideoError = null,
                        lessonVideoStatus = "${duration.seconds}s AI $contentLabel video ready!",
                        lessonVideoResult = generated
                    )
                }
            }.onFailure { err ->
                Log.w(TAG, "Live AI video creation failed: ${err.message}")
                liveVoiceManager.updatePhotoLessonState {
                    it.copy(
                        isGeneratingLessonVideo = false,
                        lessonVideoStatus = "",
                        lessonVideoError = err.localizedMessage ?: "Could not create the AI video right now. Please try again."
                    )
                }
            }
        }
    }

    fun replayLivePhotoLessonAudio() {
        val result = liveVoiceManager.state.value.photoLessonResult ?: return
        val lang = LanguageRegistry.findExactByCodeOrName(result.detectedLanguageCode) ?: activeLanguage()
        val speech = buildString {
            if (result.howToSayIt.isNotBlank()) append(result.howToSayIt.trim())
            if (result.explanation.isNotBlank()) {
                if (isNotEmpty()) append(" ")
                append(result.explanation.trim())
            }
        }.ifBlank { result.spokenGreeting }
        speakText(speech, lang)
    }

    fun clearLivePhotoLesson() {
        livePhotoVideoJob?.cancel()
        livePhotoVideoJob = null
        liveResourceJob?.cancel()
        liveResourceJob = null
        liveVoiceManager.updatePhotoLessonState {
            it.copy(
                textbookPhotoBitmap = null,
                isAnalyzingTextbookPhoto = false,
                detectedPhotoLanguageName = null,
                photoLessonResult = null,
                isGeneratingLessonVideo = false,
                lessonVideoStatus = "",
                lessonVideoError = null,
                lessonVideoResult = null,
                isSearchingResources = false,
                educationalResource = null,
                latestPraiseMessage = null,
                suggestPhotoPrompt = false
            )
        }
    }

    /**
     * Seamless zero-click hands-free voice loop fallback:
     * 1. Greets the child aloud and asks what they learned in school today.
     * 2. If the child forgot or hesitates, suggests taking a photo of today's poem, story, or lesson!
     * 3. Stays strictly on-topic, gently re-asks the same question if unanswered, and praises warmly!
     */
    private fun startHandsFreeAssistantLoop(topicHint: String? = null) {
        handsFreeLoopJob?.cancel()
        handsFreeLoopJob = viewModelScope.launch {
            val currentLang = activeLanguage()
            val profile = currentProfile()
            val childName = profile?.childName ?: "Friend"
            val classLevel = profile?.classLevel ?: 3
            val history = mutableListOf<ChatTurn>()
            val transcriptLog = mutableListOf<Pair<Boolean, String>>()

            try {
                val openingQuestion = buildString {
                    append(currentLang.greeting)
                    append(" ")
                    append(childName)
                    append("! ")
                    append(currentLang.whatLearnedPrompt)
                    if (!topicHint.isNullOrBlank()) {
                        append(" (")
                        append(topicHint)
                        append(")")
                    }
                }
                transcriptLog.add(true to openingQuestion)
                history.add(ChatTurn(role = "teacher", text = openingQuestion))

                liveVoiceManager.updateHandsFreeState(
                    active = true,
                    phaseLabel = "Boli-Guru is asking in ${currentLang.nativeName}...",
                    languageName = currentLang.nativeName,
                    transcriptLog = transcriptLog.toList(),
                    suggestPhotoPrompt = false
                )
                speakAndWaitForCompletion(openingQuestion, currentLang)

                runHandsFreeConversationLoop(
                    childName = childName,
                    classLevel = classLevel,
                    initialLanguage = currentLang,
                    history = history,
                    transcriptLog = transcriptLog,
                    initialLastQuestion = currentLang.whatLearnedPrompt,
                    lockedTopic = topicHint
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Hands-free voice loop stopped with error", e)
                liveVoiceManager.updateHandsFreeState(
                    active = false,
                    phaseLabel = "Live assistant paused",
                    languageName = currentLang.nativeName,
                    transcriptLog = transcriptLog.toList(),
                    errorMessage = e.localizedMessage ?: "Voice assistant paused. Tap the mic to resume!"
                )
            }
        }
    }

    private suspend fun runHandsFreeConversationLoop(
        childName: String,
        classLevel: Int,
        initialLanguage: LanguageCapability,
        history: MutableList<ChatTurn>,
        transcriptLog: MutableList<Pair<Boolean, String>>,
        initialLastQuestion: String,
        lockedTopic: String?
    ) {
        var currentLang = initialLanguage
        var silentRetries = 0
        var lastAskedQuestion = initialLastQuestion.ifBlank { currentLang.whatLearnedPrompt }
        var activeTopic = lockedTopic
        var photoSuggestedOnce = liveVoiceManager.state.value.photoLessonResult != null

        try {
            while (kotlin.coroutines.coroutineContext.isActive && isOnline.value) {
                liveVoiceManager.updateHandsFreeState(
                    active = true,
                    phaseLabel = "Listening in ${currentLang.nativeName}... Speak your answer!",
                    languageName = currentLang.nativeName,
                    transcriptLog = transcriptLog.toList()
                )

                val studentAnswer = awaitSpokenOrTypedReply(currentLang, transcriptLog.toList())
                if (!kotlin.coroutines.coroutineContext.isActive) break

                if (studentAnswer.isNullOrBlank()) {
                    silentRetries++

                    // If we haven't discussed a topic yet and child is silent, gently ask for a textbook photo!
                    if (activeTopic == null && !photoSuggestedOnce && silentRetries == 1) {
                        photoSuggestedOnce = true
                        val photoPrompt = LanguageRegistry.photoSuggestionPrompt(currentLang)
                        transcriptLog.add(true to photoPrompt)
                        history.add(ChatTurn(role = "teacher", text = photoPrompt))
                        liveVoiceManager.updateHandsFreeState(
                            active = true,
                            phaseLabel = "Forgot what you learned? Take a photo of your poem, story, or lesson!",
                            languageName = currentLang.nativeName,
                            transcriptLog = transcriptLog.toList(),
                            suggestPhotoPrompt = true
                        )
                        speakAndWaitForCompletion(photoPrompt, currentLang)
                        continue
                    }

                    // For young children (4-5 yrs old patience): Gently re-ask the EXACT SAME question on-topic!
                    if (silentRetries <= 3) {
                        val gentleRepeat = LanguageRegistry.gentleReAskSameQuestion(currentLang, lastAskedQuestion)
                        transcriptLog.add(true to gentleRepeat)
                        liveVoiceManager.updateHandsFreeState(
                            active = true,
                            phaseLabel = "Asking gently again — take your time!",
                            languageName = currentLang.nativeName,
                            transcriptLog = transcriptLog.toList()
                        )
                        speakAndWaitForCompletion(gentleRepeat, currentLang)
                        continue
                    }

                    // Pause cleanly after 4 full silent rounds so the mic doesn't spin endlessly
                    liveVoiceManager.updateHandsFreeState(
                        active = false,
                        phaseLabel = "Whenever you're ready, tap the mic or camera to continue!",
                        languageName = currentLang.nativeName,
                        transcriptLog = transcriptLog.toList(),
                        suggestPhotoPrompt = activeTopic == null
                    )
                    break
                }

                silentRetries = 0
                val detectedSwitch = LanguageRegistry.detectLanguageSwitchRequest(studentAnswer)
                if (detectedSwitch != null && detectedSwitch.code != currentLang.code) {
                    currentLang = detectedSwitch
                    selectStudentLanguage(detectedSwitch.code)
                }

                transcriptLog.add(false to studentAnswer)

                // If a young child says they forgot / can't explain before showing a photo, ask for a textbook photo!
                if (!photoSuggestedOnce && activeTopic == null && LanguageRegistry.cannotExplainDetected(studentAnswer)) {
                    photoSuggestedOnce = true
                    history.add(ChatTurn(role = "student", text = studentAnswer))
                    val photoPrompt = LanguageRegistry.photoSuggestionPrompt(currentLang)
                    transcriptLog.add(true to photoPrompt)
                    history.add(ChatTurn(role = "teacher", text = photoPrompt))
                    liveVoiceManager.updateHandsFreeState(
                        active = true,
                        phaseLabel = "Tap Camera below to show your poem, story, or lesson!",
                        languageName = currentLang.nativeName,
                        transcriptLog = transcriptLog.toList(),
                        suggestPhotoPrompt = true
                    )
                    speakAndWaitForCompletion(photoPrompt, currentLang)
                    continue
                }

                liveVoiceManager.updateHandsFreeState(
                    active = true,
                    phaseLabel = "Boli-Guru is listening & preparing शाबासकी + next question...",
                    languageName = currentLang.nativeName,
                    transcriptLog = transcriptLog.toList()
                )

                val board = activeBoard()
                val turnResult = aiProvider.conductRevisionTurn(
                    childName = childName,
                    classLevel = classLevel,
                    language = currentLang,
                    history = history.toList(),
                    studentUtterance = studentAnswer,
                    educationBoard = board
                )

                history.add(ChatTurn(role = "student", text = studentAnswer))

                val praise = LanguageRegistry.praisePhrase(currentLang)
                val replyText = turnResult.fold(
                    onSuccess = { teach ->
                        val wasNewTopic = activeTopic.isNullOrBlank() && teach.topic.isNotBlank()
                        if (wasNewTopic) {
                            activeTopic = teach.topic
                            // PRIORITY #1 for spoken story/poem/topic too: find Class + Board Google/YouTube resources!
                            if (liveVoiceManager.state.value.educationalResource == null) {
                                liveResourceJob?.cancel()
                                liveVoiceManager.updatePhotoLessonState { it.copy(isSearchingResources = true) }
                                liveResourceJob = viewModelScope.launch {
                                    val res = resourceFinder.findFreeResources(
                                        topic = teach.topic,
                                        subject = teach.subject.ifBlank { "General" },
                                        contentType = "STORY",
                                        classLevel = classLevel,
                                        language = currentLang,
                                        extractedSummary = studentAnswer,
                                        educationBoard = board
                                    )
                                    res.onSuccess { eduResource ->
                                        liveVoiceManager.updatePhotoLessonState {
                                            it.copy(
                                                isSearchingResources = false,
                                                educationalResource = eduResource
                                            )
                                        }
                                    }.onFailure {
                                        liveVoiceManager.updatePhotoLessonState {
                                            it.copy(isSearchingResources = false)
                                        }
                                    }
                                }
                            }
                        }
                        if (teach.nextQuestion.isNotBlank()) {
                            lastAskedQuestion = teach.nextQuestion.trim()
                        }
                        buildString {
                            append(teach.spokenResponse.trim())
                            if (teach.nextQuestion.isNotBlank() && !teach.spokenResponse.contains(teach.nextQuestion)) {
                                if (isNotEmpty()) append(" ")
                                append(teach.nextQuestion.trim())
                            }
                        }.ifBlank { "$praise $lastAskedQuestion" }
                    },
                    onFailure = { err ->
                        Log.w(TAG, "Hands-free turn failed", err)
                        "$praise $lastAskedQuestion"
                    }
                )

                transcriptLog.add(true to replyText)
                history.add(ChatTurn(role = "teacher", text = replyText))

                liveVoiceManager.updatePhotoLessonState {
                    it.copy(
                        status = LiveVoiceStatus.LIVE_ACTIVE,
                        handsFreeLoopActive = true,
                        handsFreePhaseLabel = "Boli-Guru is speaking in ${currentLang.nativeName}...",
                        activeLanguageName = currentLang.nativeName,
                        liveTranscriptLog = transcriptLog.toList(),
                        latestPraiseMessage = praise
                    )
                }
                speakAndWaitForCompletion(replyText, currentLang)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Hands-free conversation loop stopped with error", e)
            liveVoiceManager.updateHandsFreeState(
                active = false,
                phaseLabel = "Live assistant paused",
                languageName = currentLang.nativeName,
                transcriptLog = transcriptLog.toList(),
                errorMessage = e.localizedMessage ?: "Voice assistant paused. Tap the mic to resume!"
            )
        }
    }

    private suspend fun speakAndWaitForCompletion(text: String, language: LanguageCapability) {
        if (text.isBlank()) return
        ttsProvider.speak(text, language, preferOffline = false)
        // Allow TTS state to settle into SYNTHESIZING / SPEAKING before awaiting IDLE
        delay(200L)
        withTimeoutOrNull(60_000L) {
            ttsProvider.playbackState.first {
                it.status == VoicePlaybackStatus.IDLE || it.status == VoicePlaybackStatus.ERROR
            }
        }
        // Short acoustic pause so the mic doesn't catch speaker echo
        delay(350L)
    }

    private suspend fun awaitSpokenOrTypedReply(
        language: LanguageCapability,
        currentTranscript: List<Pair<Boolean, String>>
    ): String? {
        val replyDeferred = CompletableDeferred<String?>()
        pendingManualLiveReply = replyDeferred

        val watcherJob = viewModelScope.launch {
            var sawListeningOrProcessing = false
            speechProvider.recognitionState.collect { st ->
                when (st.status) {
                    SpeechListeningStatus.LISTENING -> sawListeningOrProcessing = true
                    SpeechListeningStatus.PROCESSING -> {
                        sawListeningOrProcessing = true
                        liveVoiceManager.updateHandsFreeState(
                            active = true,
                            phaseLabel = "Understanding your answer in ${language.nativeName}...",
                            languageName = language.nativeName,
                            transcriptLog = currentTranscript
                        )
                    }
                    SpeechListeningStatus.ERROR -> {
                        if (sawListeningOrProcessing && !replyDeferred.isCompleted) {
                            replyDeferred.complete(null)
                        }
                    }
                    SpeechListeningStatus.IDLE -> Unit
                }
            }
        }

        return try {
            speechProvider.clearError()
            speechProvider.startListening(language) { spoken ->
                if (!replyDeferred.isCompleted) {
                    replyDeferred.complete(spoken)
                }
            }
            withTimeoutOrNull(45_000L) {
                replyDeferred.await()
            }
        } finally {
            watcherJob.cancel()
            if (pendingManualLiveReply === replyDeferred) {
                pendingManualLiveReply = null
            }
        }
    }

    fun stopLiveVoiceTeacher() {
        liveStartJob?.cancel()
        liveStartJob = null
        handsFreeLoopJob?.cancel()
        handsFreeLoopJob = null
        livePhotoJob?.cancel()
        livePhotoJob = null
        livePhotoVideoJob?.cancel()
        livePhotoVideoJob = null
        liveResourceJob?.cancel()
        liveResourceJob = null
        pendingManualLiveReply?.cancel()
        pendingManualLiveReply = null
        ttsProvider.stop()
        speechProvider.stopListening()

        val snapshot = liveVoiceManager.state.value
        val wasActive = snapshot.status == LiveVoiceStatus.LIVE_ACTIVE
        val turnCount = snapshot.liveTranscriptLog.size.coerceAtLeast(4)
        viewModelScope.launch {
            liveVoiceManager.stopLiveConversation()
            if (wasActive && isOnline.value) {
                firestoreRepository.saveLearningSession(
                    userId = currentUserId,
                    mode = LearningMode.LIVE_VOICE,
                    subject = snapshot.photoLessonResult?.detectedSubject ?: "Voice Revision",
                    topic = snapshot.photoLessonResult?.detectedTopic ?: "Live Teacher Talk",
                    languageCode = activeLanguage().code,
                    summary = snapshot.photoLessonResult?.explanation?.take(300)
                        ?: "Completed a live voice conversation with Boli-Guru.",
                    scorePercent = 85,
                    conceptsUnderstood = listOf(snapshot.photoLessonResult?.detectedTopic ?: "Active Oral Speaking"),
                    conceptsToRevise = emptyList(),
                    messageCount = turnCount
                )
            }
        }
    }

    fun sendLiveVoiceNudge(message: String) {
        val clean = message.trim()
        if (clean.isEmpty()) return
        val manualReply = pendingManualLiveReply
        if (liveVoiceManager.state.value.handsFreeLoopActive && manualReply != null && !manualReply.isCompleted) {
            manualReply.complete(clean)
            speechProvider.stopListening()
            return
        }
        viewModelScope.launch {
            liveVoiceManager.sendLiveTextNudge(clean)
        }
    }

    fun toggleLiveSpeakerphone() {
        liveVoiceManager.toggleSpeakerphone()
    }

    // --- ABILITY: GEMINI MULTI-TURN CHATBOT ---

    fun selectChatRole(role: ChatbotRole) {
        _chatState.value = _chatState.value.copy(
            activeRole = role,
            selectedModel = role.defaultModel,
            errorMessage = null
        )
    }

    fun selectChatModel(modelName: String) {
        _chatState.value = _chatState.value.copy(
            selectedModel = modelName,
            errorMessage = null
        )
    }

    fun clearChatHistory() {
        ttsProvider.stop()
        _chatState.value = _chatState.value.copy(
            messages = emptyList(),
            isSending = false,
            errorMessage = null
        )
    }

    fun sendChatMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _chatState.value.isSending) return
        if (!isOnline.value) {
            _chatState.value = _chatState.value.copy(
                errorMessage = "Internet is offline. Reconnect to chat with Boli-Guru!"
            )
            return
        }

        val detectedSwitch = LanguageRegistry.detectLanguageSwitchRequest(text)
        val lang = detectedSwitch ?: activeLanguage()
        if (detectedSwitch != null) selectStudentLanguage(detectedSwitch.code)

        val current = _chatState.value
        val previousHistory = current.messages
        val userMsg = GeminiChatMessage(isUser = true, text = text)
        val placeholderAiId = System.nanoTime() + 1L
        val placeholderAiMsg = GeminiChatMessage(
            id = placeholderAiId,
            isUser = false,
            text = "",
            modelUsed = current.selectedModel,
            isStreaming = true
        )

        _chatState.value = current.copy(
            messages = previousHistory + userMsg + placeholderAiMsg,
            isSending = true,
            errorMessage = null
        )

        val profile = currentProfile()
        viewModelScope.launch {
            chatService.sendMessageStreaming(
                role = current.activeRole,
                selectedModel = current.selectedModel,
                childName = profile?.childName ?: "Friend",
                classLevel = profile?.classLevel ?: 3,
                language = lang,
                history = previousHistory,
                userMessage = text
            ).collect { event ->
                when (event) {
                    is ChatStreamEvent.Chunk -> {
                        val updated = _chatState.value.messages.map { msg ->
                            if (msg.id == placeholderAiId) {
                                msg.copy(text = event.accumulatedText, modelUsed = event.modelUsed, isStreaming = true)
                            } else {
                                msg
                            }
                        }
                        _chatState.value = _chatState.value.copy(messages = updated)
                    }
                    is ChatStreamEvent.Completed -> {
                        val updated = _chatState.value.messages.map { msg ->
                            if (msg.id == placeholderAiId) {
                                msg.copy(text = event.finalText, modelUsed = event.modelUsed, isStreaming = false)
                            } else {
                                msg
                            }
                        }
                        _chatState.value = _chatState.value.copy(
                            messages = updated,
                            isSending = false,
                            errorMessage = null
                        )
                    }
                    is ChatStreamEvent.Error -> {
                        val cleaned = _chatState.value.messages.filterNot { it.id == placeholderAiId && it.text.isBlank() }
                        _chatState.value = _chatState.value.copy(
                            messages = cleaned,
                            isSending = false,
                            errorMessage = event.message
                        )
                    }
                }
            }
        }
    }

    // --- ABILITIES: TEXT-TO-VIDEO & ANIMATE IMAGE TO VIDEO (gemini-omni-1.2-flash Interactions API) ---

    fun selectVideoAspectRatio(ratio: VideoAspectRatio) {
        _videoState.value = _videoState.value.copy(aspectRatio = ratio, errorMessage = null)
    }

    fun setVideoSourcePhoto(bitmap: Bitmap?) {
        _videoState.value = _videoState.value.copy(sourcePhoto = bitmap, errorMessage = null)
    }

    fun generateTextToVideo(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _videoState.value.isGenerating) return
        if (!isOnline.value) {
            _videoState.value = _videoState.value.copy(errorMessage = "Internet is needed to generate AI videos.")
            return
        }
        val ratio = _videoState.value.aspectRatio
        _videoState.value = _videoState.value.copy(
            isGenerating = true,
            statusMessage = "Starting text-to-video generation...",
            errorMessage = null
        )
        viewModelScope.launch {
            val result = videoService.generateVideoFromText(
                prompt = clean,
                aspectRatio = ratio,
                onStatusUpdate = { status ->
                    _videoState.value = _videoState.value.copy(statusMessage = status)
                }
            )
            result.onSuccess { generated ->
                _videoState.value = _videoState.value.copy(
                    isGenerating = false,
                    statusMessage = "Video ready!",
                    result = generated,
                    errorMessage = null
                )
            }.onFailure { err ->
                _videoState.value = _videoState.value.copy(
                    isGenerating = false,
                    statusMessage = "",
                    errorMessage = err.localizedMessage ?: "Video generation failed."
                )
            }
        }
    }

    fun animatePhotoToVideo(motionPrompt: String) {
        val state = _videoState.value
        val photo = state.sourcePhoto ?: return
        if (state.isGenerating) return
        if (!isOnline.value) {
            _videoState.value = state.copy(errorMessage = "Internet is needed to animate photos into video.")
            return
        }
        _videoState.value = state.copy(
            isGenerating = true,
            statusMessage = "Uploading photo to animate...",
            errorMessage = null
        )
        viewModelScope.launch {
            val result = videoService.animateImageToVideo(
                sourceBitmap = photo,
                motionPrompt = motionPrompt,
                aspectRatio = state.aspectRatio,
                onStatusUpdate = { status ->
                    _videoState.value = _videoState.value.copy(statusMessage = status)
                }
            )
            result.onSuccess { generated ->
                _videoState.value = _videoState.value.copy(
                    isGenerating = false,
                    statusMessage = "Animated video ready!",
                    result = generated,
                    errorMessage = null
                )
            }.onFailure { err ->
                _videoState.value = _videoState.value.copy(
                    isGenerating = false,
                    statusMessage = "",
                    errorMessage = err.localizedMessage ?: "Could not animate photo into video."
                )
            }
        }
    }

    // --- FEATURE 2: CAMERA-BASED TEXTBOOK LEARNING ---

    fun setTextbookBitmap(bitmap: Bitmap?) {
        textbookResourceJob?.cancel()
        textbookVideoJob?.cancel()
        _textbookState.value = TextbookUiState(selectedBitmap = bitmap)
    }

    fun rotateTextbookBitmap() {
        val current = _textbookState.value
        val nextAngle = (current.rotationDegrees + 90f) % 360f
        _textbookState.value = current.copy(rotationDegrees = nextAngle)
    }

    fun setTextbookTab(tabIndex: Int) {
        _textbookState.value = _textbookState.value.copy(activeTab = tabIndex)
    }

    fun setTextbookVideoDuration(duration: VideoDurationOption) {
        _textbookState.value = _textbookState.value.copy(selectedVideoDuration = duration)
    }

    fun generateTextbookAiVideo(duration: VideoDurationOption = _textbookState.value.selectedVideoDuration) {
        val currentState = _textbookState.value
        val imgResult = currentState.result ?: return
        if (!isOnline.value) {
            _textbookState.value = currentState.copy(
                isGeneratingAiVideo = false,
                aiVideoError = "Internet connection is required to create an AI short video."
            )
            return
        }
        val profile = currentProfile()
        val classLevel = profile?.classLevel ?: 3
        val board = activeBoard()
        val detectedLang = LanguageRegistry.findExactByCodeOrName(imgResult.detectedLanguageCode) ?: activeLanguage()
        val contentLabel = when (imgResult.contentType.uppercase()) {
            "POEM" -> "Poem"
            "STORY" -> "Story"
            else -> "Lesson"
        }
        val visualPrompt = imgResult.videoScenePrompt.ifBlank {
            "Colorful Indian children's animated $contentLabel about ${imgResult.detectedTopic}: ${imgResult.extractedTextSummary.take(260)}"
        }
        val sourceBitmap = currentState.selectedBitmap?.let { bmp ->
            if (currentState.rotationDegrees != 0f) {
                val matrix = android.graphics.Matrix().apply { postRotate(currentState.rotationDegrees) }
                Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            } else {
                bmp
            }
        }

        textbookVideoJob?.cancel()
        _textbookState.value = _textbookState.value.copy(
            selectedVideoDuration = duration,
            isGeneratingAiVideo = true,
            aiVideoError = null,
            aiVideoStatus = "Creating ${duration.seconds}s AI $contentLabel video..."
        )
        textbookVideoJob = viewModelScope.launch {
            val videoRes = videoService.generateVideoFromText(
                prompt = visualPrompt,
                aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
                duration = duration,
                languageName = detectedLang.englishName,
                classLevel = classLevel,
                boardName = board.shortName,
                sourceBitmap = sourceBitmap,
                onStatusUpdate = { status ->
                    _textbookState.value = _textbookState.value.copy(aiVideoStatus = status)
                }
            )
            videoRes.onSuccess { generated ->
                _textbookState.value = _textbookState.value.copy(
                    isGeneratingAiVideo = false,
                    aiVideoError = null,
                    aiVideoStatus = "${duration.seconds}s AI $contentLabel video ready!",
                    aiVideoResult = generated
                )
            }.onFailure { err ->
                Log.w(TAG, "Textbook AI video generation failed: ${err.message}")
                _textbookState.value = _textbookState.value.copy(
                    isGeneratingAiVideo = false,
                    aiVideoStatus = "",
                    aiVideoError = err.localizedMessage ?: "Could not create the AI video right now. Please try again."
                )
            }
        }
    }

    fun analyzeTextbookPage(studentNote: String = "") {
        val state = _textbookState.value
        val bitmap = state.selectedBitmap ?: return
        if (!isOnline.value) {
            _textbookState.value = state.copy(errorMessage = "Internet is needed to analyze a textbook photo. Try cached lessons in My Progress!")
            return
        }

        textbookResourceJob?.cancel()
        textbookVideoJob?.cancel()

        val rotatedBitmap = if (state.rotationDegrees != 0f) {
            val matrix = android.graphics.Matrix().apply { postRotate(state.rotationDegrees) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } else {
            bitmap
        }

        val profile = currentProfile()
        val classLevel = profile?.classLevel ?: 3
        val board = activeBoard()
        val lang = activeLanguage()
        _textbookState.value = state.copy(
            isAnalyzing = true,
            errorMessage = null,
            evaluationFeedback = null,
            educationalResource = null,
            aiVideoResult = null,
            aiVideoError = null,
            isSearchingResources = false,
            isGeneratingAiVideo = false
        )

        viewModelScope.launch {
            val result = imageProvider.analyzeTextbookPage(
                childName = profile?.childName ?: "Friend",
                classLevel = classLevel,
                language = lang,
                pageBitmap = rotatedBitmap,
                studentNote = studentNote,
                educationBoard = board
            )
            result.onSuccess { imgResult ->
                val detectedLang = LanguageRegistry.findExactByCodeOrName(imgResult.detectedLanguageCode)
                    ?: LanguageRegistry.findExactByCodeOrName(imgResult.detectedLanguageName)
                    ?: lang
                if (imgResult.imageReadable && detectedLang.code != lang.code) {
                    selectStudentLanguage(detectedLang.code)
                }
                _textbookState.value = _textbookState.value.copy(
                    isAnalyzing = false,
                    result = imgResult,
                    errorMessage = null,
                    isSearchingResources = imgResult.imageReadable
                )
                if (!imgResult.imageReadable) {
                    speakText(imgResult.guidanceIfUnreadable.ifBlank { imgResult.spokenGreeting }, lang)
                } else {
                    // Immediate Voice-Over right below the snapped textbook photo
                    val spoken = listOf(imgResult.spokenGreeting, imgResult.howToSayIt, imgResult.explanation)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    speakText(spoken, detectedLang)
                    cacheAndSaveTextbookLesson(imgResult, classLevel, detectedLang.code)

                    // PRIORITY #1: Search Google & YouTube specifically for Class + Education Board + Topic
                    textbookResourceJob = viewModelScope.launch {
                        val res = resourceFinder.findFreeResources(
                            topic = imgResult.detectedTopic,
                            subject = imgResult.detectedSubject,
                            contentType = imgResult.contentType,
                            classLevel = classLevel,
                            language = detectedLang,
                            extractedSummary = imgResult.extractedTextSummary,
                            educationBoard = board
                        )
                        var foundVerifiedVideo = false
                        res.onSuccess { eduResource ->
                            foundVerifiedVideo = eduResource.crossCheckVerified && eduResource.verifiedVideos.isNotEmpty()
                            _textbookState.value = _textbookState.value.copy(
                                isSearchingResources = false,
                                educationalResource = eduResource
                            )
                        }.onFailure {
                            _textbookState.value = _textbookState.value.copy(isSearchingResources = false)
                        }

                        // PRIORITY #2 fallback: Auto-create a 20s AI video if no verified YouTube video was found
                        if (!foundVerifiedVideo && isActive) {
                            generateTextbookAiVideo(_textbookState.value.selectedVideoDuration)
                        }
                    }
                }
            }.onFailure { err ->
                _textbookState.value = _textbookState.value.copy(
                    isAnalyzing = false,
                    errorMessage = err.localizedMessage ?: "Could not analyze the textbook page."
                )
            }
        }
    }

    fun answerTextbookQuizQuestion(question: String, answer: String) {
        val result = _textbookState.value.result ?: return
        val profile = currentProfile()
        val lang = activeLanguage()
        _textbookState.value = _textbookState.value.copy(isEvaluatingAnswer = true)
        viewModelScope.launch {
            val eval = aiProvider.evaluateOralAnswer(
                childName = profile?.childName ?: "Friend",
                classLevel = profile?.classLevel ?: 3,
                language = lang,
                topic = result.detectedTopic,
                question = question,
                studentAnswer = answer
            )
            eval.onSuccess { feedback ->
                _textbookState.value = _textbookState.value.copy(
                    isEvaluatingAnswer = false,
                    evaluationFeedback = feedback
                )
                speakText("${feedback.feedback} ${feedback.gentleExplanation}", lang)
            }.onFailure { err ->
                _textbookState.value = _textbookState.value.copy(
                    isEvaluatingAnswer = false,
                    errorMessage = err.localizedMessage
                )
            }
        }
    }

    private suspend fun cacheAndSaveTextbookLesson(
        imgResult: ImageLearningResponse,
        classLevel: Int,
        langCode: String
    ) {
        offlineDao.insertLesson(
            CachedLessonEntity(
                title = imgResult.detectedTopic,
                subject = imgResult.detectedSubject,
                topic = imgResult.detectedTopic,
                classLevel = classLevel,
                languageCode = langCode,
                explanation = imgResult.explanation,
                storyText = imgResult.story,
                exampleText = imgResult.extractedTextSummary,
                practiceQuestion = imgResult.quizQuestions.firstOrNull().orEmpty(),
                isBuiltIn = false
            )
        )
        firestoreRepository.saveLesson(
            userId = currentUserId,
            title = imgResult.detectedTopic,
            subject = imgResult.detectedSubject,
            topic = imgResult.detectedTopic,
            classLevel = classLevel,
            languageCode = langCode,
            explanation = imgResult.explanation,
            storyText = imgResult.story,
            exampleText = imgResult.extractedTextSummary
        )
        firestoreRepository.saveLearningSession(
            userId = currentUserId,
            mode = LearningMode.TEXTBOOK,
            subject = imgResult.detectedSubject,
            topic = imgResult.detectedTopic,
            languageCode = langCode,
            summary = imgResult.explanation.take(400),
            scorePercent = 85,
            conceptsUnderstood = listOf(imgResult.detectedTopic),
            conceptsToRevise = emptyList(),
            messageCount = 2
        )
    }

    // --- FEATURE 3: HOMEWORK SOLVER ("ASK BOLI-GURU") ---

    fun setHomeworkImage(bitmap: Bitmap?) {
        _homeworkState.value = _homeworkState.value.copy(questionImage = bitmap)
    }

    fun solveHomework(questionText: String) {
        val current = _homeworkState.value
        if (questionText.isBlank() && current.questionImage == null) {
            _homeworkState.value = current.copy(errorMessage = "Speak, type, or take a photo of your question!")
            return
        }
        if (!isOnline.value) {
            _homeworkState.value = current.copy(errorMessage = "Internet is offline. Reconnect to ask Boli-Guru new homework questions.")
            return
        }

        val detectedSwitch = LanguageRegistry.detectLanguageSwitchRequest(questionText)
        val lang = detectedSwitch ?: activeLanguage()
        if (detectedSwitch != null) selectStudentLanguage(detectedSwitch.code)

        val profile = currentProfile()
        _homeworkState.value = current.copy(isSolving = true, errorMessage = null)

        viewModelScope.launch {
            val result = aiProvider.solveHomework(
                childName = profile?.childName ?: "Friend",
                classLevel = profile?.classLevel ?: 3,
                language = lang,
                questionText = questionText,
                questionImage = current.questionImage
            )
            result.onSuccess { hw ->
                _homeworkState.value = _homeworkState.value.copy(
                    isSolving = false,
                    result = hw,
                    errorMessage = null
                )
                speakText("${hw.spokenSummary} ${hw.practiceQuestion}", lang)
                firestoreRepository.saveLearningSession(
                    userId = currentUserId,
                    mode = LearningMode.HOMEWORK,
                    subject = hw.subject,
                    topic = hw.questionUnderstood.take(100),
                    languageCode = lang.code,
                    summary = hw.spokenSummary,
                    scorePercent = 80,
                    conceptsUnderstood = listOf(hw.requiredMethod.take(60).ifBlank { hw.subject }),
                    conceptsToRevise = emptyList(),
                    messageCount = 2
                )
            }.onFailure { err ->
                _homeworkState.value = _homeworkState.value.copy(
                    isSolving = false,
                    errorMessage = err.localizedMessage ?: "Could not solve homework right now."
                )
            }
        }
    }

    // --- FEATURE 4: LEARN THROUGH STORIES ---

    fun generateStory(topic: String, styleModifier: String? = null) {
        if (topic.isBlank()) return
        if (!isOnline.value) {
            _storyState.value = _storyState.value.copy(
                errorMessage = "Internet is offline. You can read built-in stories in My Progress!"
            )
            return
        }
        val profile = currentProfile()
        val lang = activeLanguage()
        _storyState.value = _storyState.value.copy(isGenerating = true, errorMessage = null)

        viewModelScope.launch {
            val result = aiProvider.generateEducationalStory(
                childName = profile?.childName ?: "Friend",
                classLevel = profile?.classLevel ?: 3,
                language = lang,
                topicOrRequest = topic,
                styleModifier = styleModifier
            )
            result.onSuccess { story ->
                _storyState.value = StoryUiState(isGenerating = false, story = story)
                speakText("${story.spokenIntro} ${story.storyText}", lang)

                offlineDao.insertLesson(
                    CachedLessonEntity(
                        title = story.title,
                        subject = story.subject,
                        topic = story.topic,
                        classLevel = profile?.classLevel ?: 3,
                        languageCode = lang.code,
                        explanation = story.moralOrTakeaway,
                        storyText = story.storyText,
                        exampleText = story.characters.joinToString(", "),
                        practiceQuestion = story.comprehensionQuestions.firstOrNull().orEmpty(),
                        isBuiltIn = false
                    )
                )
                firestoreRepository.saveLesson(
                    userId = currentUserId,
                    title = story.title,
                    subject = story.subject,
                    topic = story.topic,
                    classLevel = profile?.classLevel ?: 3,
                    languageCode = lang.code,
                    explanation = story.moralOrTakeaway.ifBlank { story.title },
                    storyText = story.storyText,
                    exampleText = story.characters.joinToString(", ")
                )
                firestoreRepository.saveLearningSession(
                    userId = currentUserId,
                    mode = LearningMode.STORY,
                    subject = story.subject,
                    topic = story.topic,
                    languageCode = lang.code,
                    summary = "${story.title}: ${story.moralOrTakeaway}",
                    scorePercent = 90,
                    conceptsUnderstood = listOf(story.topic),
                    conceptsToRevise = emptyList(),
                    messageCount = 2
                )
            }.onFailure { err ->
                _storyState.value = _storyState.value.copy(
                    isGenerating = false,
                    errorMessage = err.localizedMessage ?: "Could not create a story right now."
                )
            }
        }
    }

    // --- FEATURE 5: BOOK-TO-QUIZ & INTERACTIVE TAP-OR-SPEAK QUIZ ---

    fun quizLanguage(): LanguageCapability {
        val code = _quizState.value.quizLanguageCode
        return if (code.isNotBlank()) LanguageRegistry.findByCode(code) else activeLanguage()
    }

    fun setQuizBookPhoto(bitmap: Bitmap?) {
        quizJob?.cancel()
        ttsProvider.stop()
        speechProvider.clearError()
        _quizState.value = _quizState.value.copy(
            bookPhotoBitmap = bitmap,
            bookPhotoRotation = 0f,
            errorMessage = null
        )
    }

    fun rotateQuizBookPhoto() {
        val current = _quizState.value
        _quizState.value = current.copy(bookPhotoRotation = (current.bookPhotoRotation + 90f) % 360f)
    }

    fun startBookPhotoQuiz(difficulty: QuizDifficulty) {
        val bitmap = _quizState.value.bookPhotoBitmap
        if (bitmap == null) {
            _quizState.value = _quizState.value.copy(
                errorMessage = "Please take or upload a photo of your book's story, poem, or lesson first!"
            )
            return
        }
        if (!isOnline.value) {
            _quizState.value = _quizState.value.copy(
                errorMessage = "Internet is needed to read your book page and create a quiz."
            )
            return
        }

        quizJob?.cancel()
        ttsProvider.stop()
        speechProvider.clearError()

        val currentRot = _quizState.value.bookPhotoRotation
        val rotatedBitmap = if (currentRot != 0f) {
            val matrix = android.graphics.Matrix().apply { postRotate(currentRot) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } else {
            bitmap
        }

        val profile = currentProfile()
        val lang = activeLanguage()
        val board = activeBoard()
        _quizState.value = QuizUiState(
            difficulty = difficulty,
            bookPhotoBitmap = bitmap,
            bookPhotoRotation = currentRot,
            isFromBookPhoto = true,
            isLoading = true
        )

        quizJob = viewModelScope.launch {
            val result = imageProvider.generateQuizFromBookPhoto(
                childName = profile?.childName ?: "Friend",
                classLevel = profile?.classLevel ?: 3,
                language = lang,
                pageBitmap = rotatedBitmap,
                difficulty = difficulty,
                questionCount = 5,
                educationBoard = board
            )
            result.onSuccess { generated ->
                val detectedLang = LanguageRegistry.findExactByCodeOrName(generated.detectedLanguageCode)
                    ?: LanguageRegistry.findExactByCodeOrName(generated.language)
                    ?: lang
                if (!generated.imageReadable || generated.questions.isEmpty()) {
                    _quizState.value = _quizState.value.copy(
                        isLoading = false,
                        errorMessage = generated.guidanceIfUnreadable.ifBlank {
                            "The book photo was a bit blurry. Hold the camera steady in bright light and try again!"
                        }
                    )
                    return@onSuccess
                }
                _quizState.value = _quizState.value.copy(
                    subject = generated.subject,
                    topic = generated.topic,
                    contentType = generated.contentType,
                    storyOrPoemRecap = generated.storyOrPoemRecap,
                    quizLanguageCode = detectedLang.code,
                    isLoading = false,
                    questions = generated.questions,
                    currentIndex = 0,
                    selectedOptionIndex = null,
                    submittedAnswerText = "",
                    latestEvaluation = null,
                    errorMessage = null
                )
                val firstQ = generated.questions.first()
                val readAloudScript = buildAudioVisualQuizScript(firstQ, 1, detectedLang)
                val introAndQ = if (generated.storyOrPoemRecap.isNotBlank()) {
                    "${generated.storyOrPoemRecap} $readAloudScript"
                } else {
                    readAloudScript
                }
                speakText(introAndQ, detectedLang)
            }.onFailure { err ->
                _quizState.value = _quizState.value.copy(
                    isLoading = false,
                    errorMessage = err.localizedMessage ?: "Could not create a quiz from this photo right now."
                )
            }
        }
    }

    fun startOralQuiz(subject: String, topic: String, difficulty: QuizDifficulty) {
        if (!isOnline.value) {
            _quizState.value = _quizState.value.copy(errorMessage = "Internet is needed to generate a new AI quiz.")
            return
        }
        quizJob?.cancel()
        ttsProvider.stop()
        speechProvider.clearError()

        val profile = currentProfile()
        val lang = activeLanguage()
        val board = activeBoard()
        val cleanTopic = topic.trim().ifBlank { subject }

        _quizState.value = QuizUiState(
            subject = subject,
            topic = cleanTopic,
            difficulty = difficulty,
            isFromBookPhoto = false,
            quizLanguageCode = lang.code,
            isLoading = true
        )

        quizJob = viewModelScope.launch {
            val result = aiProvider.generateOralQuiz(
                childName = profile?.childName ?: "Friend",
                classLevel = profile?.classLevel ?: 3,
                language = lang,
                subject = subject,
                topic = cleanTopic,
                difficulty = difficulty,
                questionCount = 5,
                educationBoard = board
            )
            result.onSuccess { generated ->
                if (generated.questions.isEmpty()) {
                    _quizState.value = _quizState.value.copy(
                        isLoading = false,
                        errorMessage = "No questions generated. Please try another topic."
                    )
                } else {
                    _quizState.value = _quizState.value.copy(
                        subject = generated.subject.ifBlank { subject },
                        topic = generated.topic.ifBlank { cleanTopic },
                        contentType = generated.contentType,
                        storyOrPoemRecap = generated.storyOrPoemRecap,
                        quizLanguageCode = lang.code,
                        isLoading = false,
                        questions = generated.questions,
                        currentIndex = 0,
                        selectedOptionIndex = null,
                        submittedAnswerText = "",
                        latestEvaluation = null,
                        errorMessage = null
                    )
                    speakText(
                        buildAudioVisualQuizScript(generated.questions.first(), 1, lang),
                        lang
                    )
                }
            }.onFailure { err ->
                _quizState.value = _quizState.value.copy(
                    isLoading = false,
                    errorMessage = err.localizedMessage ?: "Could not start quiz right now."
                )
            }
        }
    }

    fun submitQuizOption(optionIndex: Int) {
        val state = _quizState.value
        if (state.isEvaluating || state.latestEvaluation != null) return
        val currentQ = state.questions.getOrNull(state.currentIndex) ?: return
        val chosenText = currentQ.options.getOrNull(optionIndex) ?: return

        speechProvider.stopListening()
        speechProvider.clearError()
        ttsProvider.stop()

        val lang = quizLanguage()
        val hasKey = currentQ.correctOptionIndex in currentQ.options.indices
        if (!hasKey) {
            submitQuizAnswer(chosenText)
            return
        }

        val isCorrect = optionIndex == currentQ.correctOptionIndex
        val correctText = currentQ.options[currentQ.correctOptionIndex]
        val praise = LanguageRegistry.praisePhrase(lang)
        val explanation = currentQ.funExplanation.ifBlank {
            if (isCorrect) {
                "You remembered '${currentQ.conceptTag}' clearly!"
            } else {
                "The right answer is: $correctText."
            }
        }
        val eval = QuizEvaluationResponse(
            intent = "EVALUATE",
            result = if (isCorrect) "CORRECT" else "INCORRECT",
            score = if (isCorrect) 100 else 35,
            correctConcepts = if (isCorrect) listOf(currentQ.conceptTag) else emptyList(),
            missingConcepts = if (!isCorrect) listOf(currentQ.conceptTag) else emptyList(),
            feedback = if (isCorrect) praise else "Good try! The answer is: $correctText",
            gentleExplanation = explanation,
            nextAction = "NEXT_QUESTION"
        )

        applyQuizEvaluation(
            currentQ = currentQ,
            eval = eval,
            selectedOptionIndex = optionIndex,
            submittedAnswer = chosenText,
            lang = lang
        )
    }

    fun submitQuizAnswer(studentAnswer: String) {
        val state = _quizState.value
        if (state.isEvaluating || state.latestEvaluation != null) return
        val currentQ = state.questions.getOrNull(state.currentIndex) ?: return
        val cleanAnswer = studentAnswer.trim()
        if (cleanAnswer.isEmpty()) return

        speechProvider.stopListening()
        speechProvider.clearError()
        ttsProvider.stop()

        // Fast-path: if the child spoke one of the displayed choices (or "A" / "B" / "C"), evaluate instantly!
        if (currentQ.options.size >= 2 && currentQ.correctOptionIndex in currentQ.options.indices) {
            val matchedIdx = matchSpokenQuizOption(cleanAnswer, currentQ.options)
            if (matchedIdx != null) {
                submitQuizOption(matchedIdx)
                return
            }
        }

        val profile = currentProfile()
        val lang = quizLanguage()
        val board = activeBoard()
        _quizState.value = state.copy(
            isEvaluating = true,
            submittedAnswerText = cleanAnswer,
            errorMessage = null
        )

        quizJob = viewModelScope.launch {
            val result = aiProvider.evaluateOralAnswer(
                childName = profile?.childName ?: "Friend",
                classLevel = profile?.classLevel ?: 3,
                language = lang,
                topic = state.topic,
                question = currentQ.question,
                studentAnswer = cleanAnswer,
                educationBoard = board,
                pageContext = state.storyOrPoemRecap
            )
            result.onSuccess { eval ->
                applyQuizEvaluation(
                    currentQ = currentQ,
                    eval = eval,
                    selectedOptionIndex = null,
                    submittedAnswer = cleanAnswer,
                    lang = lang
                )
            }.onFailure { err ->
                _quizState.value = _quizState.value.copy(
                    isEvaluating = false,
                    errorMessage = err.localizedMessage ?: "Could not check your answer. Tap an option or try again!"
                )
            }
        }
    }

    private fun applyQuizEvaluation(
        currentQ: QuizQuestionItem,
        eval: QuizEvaluationResponse,
        selectedOptionIndex: Int?,
        submittedAnswer: String,
        lang: LanguageCapability
    ) {
        val latest = _quizState.value
        val addCorrect = if (eval.result == "CORRECT") 1 else 0
        val addPartial = if (eval.result == "PARTIAL") 1 else 0
        val addIncorrect = if (eval.result == "INCORRECT") 1 else 0

        val nextStreak = if (addCorrect == 1) latest.streakCount + 1 else 0
        val earnedStars = when (eval.result) {
            "CORRECT" -> if (nextStreak >= 3) 2 else 1
            "PARTIAL" -> 1
            else -> 0
        }
        val nextMissed = if (addIncorrect == 1 && latest.missedQuestions.none { it.question == currentQ.question }) {
            latest.missedQuestions + currentQ
        } else {
            latest.missedQuestions
        }

        val understood = (latest.conceptsUnderstood + eval.correctConcepts +
            if (addCorrect == 1) listOf(currentQ.conceptTag) else emptyList()).distinct().take(20)
        val toRevise = (latest.conceptsToRevise + eval.missingConcepts +
            if (addIncorrect == 1) listOf(currentQ.conceptTag) else emptyList()).distinct().take(20)

        _quizState.value = latest.copy(
            isEvaluating = false,
            selectedOptionIndex = selectedOptionIndex,
            submittedAnswerText = submittedAnswer,
            latestEvaluation = eval,
            correctCount = latest.correctCount + addCorrect,
            partialCount = latest.partialCount + addPartial,
            incorrectCount = latest.incorrectCount + addIncorrect,
            streakCount = nextStreak,
            starsEarned = latest.starsEarned + earnedStars,
            missedQuestions = nextMissed,
            conceptsUnderstood = understood,
            conceptsToRevise = toRevise,
            errorMessage = null
        )
        val spokenFeedback = listOf(eval.feedback, eval.gentleExplanation)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        if (spokenFeedback.isNotBlank()) {
            speakText(spokenFeedback, lang)
        }
    }

    fun advanceToNextQuizQuestion() {
        ttsProvider.stop()
        speechProvider.clearError()
        val state = _quizState.value
        val lang = quizLanguage()
        val nextIdx = state.currentIndex + 1
        if (nextIdx >= state.questions.size) {
            val total = state.questions.size.coerceAtLeast(1)
            val scorePct = (((state.correctCount * 100) + (state.partialCount * 50)) / total).coerceIn(0, 100)
            _quizState.value = state.copy(
                isFinished = true,
                latestEvaluation = null,
                selectedOptionIndex = null,
                submittedAnswerText = ""
            )
            val celebration = "${LanguageRegistry.praisePhrase(lang)} ${state.correctCount} out of $total!"
            speakText(celebration, lang)
            viewModelScope.launch {
                firestoreRepository.saveQuizAttempt(
                    userId = currentUserId,
                    subject = state.subject,
                    topic = state.topic,
                    difficulty = state.difficulty,
                    languageCode = lang.code,
                    totalQuestions = total,
                    correctCount = state.correctCount,
                    partialCount = state.partialCount,
                    incorrectCount = state.incorrectCount,
                    scorePercent = scorePct,
                    conceptsUnderstood = state.conceptsUnderstood,
                    conceptsToRevise = state.conceptsToRevise
                )
            }
        } else {
            _quizState.value = state.copy(
                currentIndex = nextIdx,
                latestEvaluation = null,
                selectedOptionIndex = null,
                submittedAnswerText = "",
                errorMessage = null
            )
            speakText(
                buildAudioVisualQuizScript(state.questions[nextIdx], nextIdx + 1, lang),
                lang
            )
        }
    }

    fun speakCurrentQuizQuestionAndOptions() {
        val state = _quizState.value
        val currentQ = state.questions.getOrNull(state.currentIndex) ?: return
        val lang = quizLanguage()
        speakText(
            buildAudioVisualQuizScript(currentQ, state.currentIndex + 1, lang),
            lang
        )
    }

    fun speakSingleQuizOption(optionIndex: Int) {
        val state = _quizState.value
        val currentQ = state.questions.getOrNull(state.currentIndex) ?: return
        val optionText = currentQ.options.getOrNull(optionIndex) ?: return
        val lang = quizLanguage()
        val label = optionSpokenPrefix(optionIndex, lang)
        speakText("$label $optionText", lang)
    }

    fun retryMissedQuizQuestions() {
        val state = _quizState.value
        val missed = state.missedQuestions
        if (missed.isEmpty()) return
        ttsProvider.stop()
        speechProvider.clearError()
        val lang = quizLanguage()
        _quizState.value = state.copy(
            questions = missed,
            currentIndex = 0,
            selectedOptionIndex = null,
            submittedAnswerText = "",
            latestEvaluation = null,
            correctCount = 0,
            partialCount = 0,
            incorrectCount = 0,
            streakCount = 0,
            starsEarned = 0,
            missedQuestions = emptyList(),
            isFinished = false,
            errorMessage = null
        )
        speakText(buildAudioVisualQuizScript(missed.first(), 1, lang), lang)
    }

    fun resetQuiz() {
        quizJob?.cancel()
        quizJob = null
        ttsProvider.stop()
        speechProvider.stopListening()
        speechProvider.clearError()
        _quizState.value = QuizUiState()
    }

    // --- FEATURE 6: PARENT MODE ---

    fun verifyParentPin(enteredPin: String) {
        val profile = currentProfile()
        if (profile == null) {
            _parentState.value = _parentState.value.copy(pinError = "Profile still loading.")
            return
        }
        val expectedHash = profile.parentPinHash
        if (expectedHash.isBlank() || hashPin(enteredPin) == expectedHash) {
            _parentState.value = _parentState.value.copy(isUnlocked = true, pinError = null)
            generateParentReport()
        } else {
            _parentState.value = _parentState.value.copy(pinError = "Incorrect 4-digit PIN. Please try again.")
        }
    }

    fun lockParentMode() {
        ttsProvider.stop()
        _parentState.value = _parentState.value.copy(
            isUnlocked = false,
            pinError = null,
            profileEditMessage = null,
            profileEditError = null
        )
    }

    fun generateParentReport() {
        if (!isOnline.value) {
            _parentState.value = _parentState.value.copy(
                reportError = "Internet is needed to generate the AI parent audio report."
            )
            return
        }
        val profile = currentProfile() ?: return
        val sessions = (sessionsState.value as? DataUiState.Success)?.data.orEmpty()
        val quizzes = (quizAttemptsState.value as? DataUiState.Success)?.data.orEmpty()
        val pLang = parentLanguage()

        _parentState.value = _parentState.value.copy(isGeneratingReport = true, reportError = null)
        viewModelScope.launch {
            val result = aiProvider.generateParentWeeklyReport(
                childName = profile.childName,
                classLevel = profile.classLevel,
                parentLanguage = pLang,
                sessions = sessions,
                quizAttempts = quizzes
            )
            result.onSuccess { report ->
                _parentState.value = _parentState.value.copy(
                    isGeneratingReport = false,
                    report = report,
                    reportError = null
                )
            }.onFailure { err ->
                _parentState.value = _parentState.value.copy(
                    isGeneratingReport = false,
                    reportError = err.localizedMessage ?: "Could not generate report."
                )
            }
        }
    }

    fun updateChildDetailsFromParent(
        name: String,
        classLevel: Int,
        educationBoardCode: String,
        preferredLanguageCode: String,
        onComplete: () -> Unit = {}
    ) {
        val safeName = name.trim().take(50)
        if (safeName.isEmpty()) {
            _parentState.value = _parentState.value.copy(
                profileEditError = "Please enter the student's name."
            )
            return
        }
        val safeClass = classLevel.coerceIn(1, 5)
        val resolvedBoard = EducationBoardRegistry.findByCode(educationBoardCode)
        val resolvedLang = LanguageRegistry.findByCode(preferredLanguageCode)

        viewModelScope.launch {
            _parentState.value = _parentState.value.copy(
                isSavingProfileEdit = true,
                profileEditMessage = null,
                profileEditError = null
            )
            val result = firestoreRepository.updateStudentProfileFromParent(
                userId = currentUserId,
                childName = safeName,
                classLevel = safeClass,
                educationBoard = resolvedBoard.code,
                preferredLanguageCode = resolvedLang.code
            )
            result.onSuccess {
                _parentState.value = _parentState.value.copy(
                    isSavingProfileEdit = false,
                    profileEditMessage = "Saved: $safeName • Class $safeClass • ${resolvedBoard.shortName} (${resolvedLang.nativeName})",
                    profileEditError = null
                )
                onComplete()
            }.onFailure { err ->
                _parentState.value = _parentState.value.copy(
                    isSavingProfileEdit = false,
                    profileEditError = err.localizedMessage ?: "Could not save changes. Please try again."
                )
            }
        }
    }

    fun clearParentEditStatus() {
        _parentState.value = _parentState.value.copy(
            profileEditMessage = null,
            profileEditError = null
        )
    }

    fun deleteAllChildData(onComplete: () -> Unit) {
        viewModelScope.launch {
            _parentState.value = _parentState.value.copy(isDeletingData = true, deleteMessage = null)
            val result = firestoreRepository.deleteAllChildData(currentUserId)
            runCatching {
                offlineDao.clearUserCachedLessons()
                offlineDao.clearPendingSessions()
                offlineDao.clearAllTextbooks()
            }
            _parentState.value = _parentState.value.copy(
                isDeletingData = false,
                isUnlocked = false,
                deleteMessage = if (result.isSuccess) "All child learning records deleted." else "Failed to delete records."
            )
            if (result.isSuccess) onComplete()
        }
    }

    // --- OFFLINE CLASS & BOARD TEXTBOOK LIBRARY + POEM/STORY FINDER ---

    private fun observeBoardTextbooksForProfile() {
        val repo = textbookRepository ?: return
        viewModelScope.launch {
            profileState
                .map { state ->
                    val profile = (state as? DataUiState.Success)?.data
                    if (profile != null) {
                        val boardCode = EducationBoardRegistry.findByCode(profile.educationBoard).code
                        boardCode to profile.classLevel.coerceIn(1, 5)
                    } else {
                        null
                    }
                }
                .distinctUntilChanged()
                .collect { pair ->
                    textbookObserveJob?.cancel()
                    if (pair == null) return@collect
                    val (boardCode, classLevel) = pair
                    textbookObserveJob = viewModelScope.launch {
                        repo.observeTextbooks(boardCode, classLevel).collect { books ->
                            val current = _textbookLibraryState.value
                            val updatedMatches = BoardTextbookRepository.searchChaptersAcrossBooks(
                                books = books,
                                query = current.searchQuery
                            )
                            _textbookLibraryState.value = current.copy(
                                books = books,
                                searchMatches = updatedMatches
                            )
                        }
                    }
                }
        }
    }

    fun officialPortalUrlForActiveBoard(): String {
        val board = activeBoard()
        return textbookRepository?.officialPortalUrlForBoard(board) ?: "https://diksha.gov.in/"
    }

    fun discoverBoardTextbooksIfEmpty() {
        val state = _textbookLibraryState.value
        if (state.books.isEmpty() && !state.isDiscovering && isOnline.value) {
            discoverBoardTextbooks()
        }
    }

    fun discoverBoardTextbooks() {
        val repo = textbookRepository ?: return
        val board = activeBoard()
        val classLevel = activeClassLevel()
        val language = activeLanguage()
        if (!isOnline.value) {
            _textbookLibraryState.value = _textbookLibraryState.value.copy(
                errorMessage = "You are offline. Downloaded books and poems are still available below!"
            )
            return
        }
        textbookLibraryJob?.cancel()
        textbookLibraryJob = viewModelScope.launch {
            _textbookLibraryState.value = _textbookLibraryState.value.copy(
                isDiscovering = true,
                errorMessage = null,
                statusMessage = "Finding official Class $classLevel (${board.shortName}) books..."
            )
            val result = repo.discoverBoardTextbooks(board, classLevel, language)
            result.fold(
                onSuccess = { discovered ->
                    _textbookLibraryState.value = _textbookLibraryState.value.copy(
                        isDiscovering = false,
                        statusMessage = "Found ${discovered.size} Class $classLevel (${board.shortName}) textbooks! Tap Download to save offline."
                    )
                },
                onFailure = { error ->
                    _textbookLibraryState.value = _textbookLibraryState.value.copy(
                        isDiscovering = false,
                        statusMessage = "",
                        errorMessage = error.message ?: "Could not fetch books right now. Please try again."
                    )
                }
            )
        }
    }

    fun downloadSingleTextbook(book: DownloadedTextbookEntity) {
        val repo = textbookRepository ?: return
        if (!isOnline.value) {
            _textbookLibraryState.value = _textbookLibraryState.value.copy(
                errorMessage = "Internet needed once to download \"${book.title}\" for offline use."
            )
            return
        }
        val board = activeBoard()
        val language = activeLanguage()
        viewModelScope.launch {
            _textbookLibraryState.value = _textbookLibraryState.value.copy(
                downloadingBookIds = _textbookLibraryState.value.downloadingBookIds + book.bookId,
                errorMessage = null,
                statusMessage = "Downloading ${book.title}..."
            )
            val result = repo.downloadTextbook(
                book = book,
                board = board,
                language = language,
                onStatus = { msg ->
                    _textbookLibraryState.value = _textbookLibraryState.value.copy(statusMessage = msg)
                }
            )
            result.fold(
                onSuccess = { updated ->
                    val chapterCount = BoardTextbookRepository.parseChapters(updated.chaptersJson).size
                    val pdfSuffix = if (updated.pageCount > 0) " + ${updated.pageCount}-page PDF" else ""
                    _textbookLibraryState.value = _textbookLibraryState.value.copy(
                        downloadingBookIds = _textbookLibraryState.value.downloadingBookIds - book.bookId,
                        statusMessage = "Saved ${updated.title} offline ($chapterCount poems/chapters$pdfSuffix)."
                    )
                },
                onFailure = { error ->
                    _textbookLibraryState.value = _textbookLibraryState.value.copy(
                        downloadingBookIds = _textbookLibraryState.value.downloadingBookIds - book.bookId,
                        statusMessage = "",
                        errorMessage = error.message ?: "Could not download ${book.title}."
                    )
                }
            )
        }
    }

    fun downloadAllBoardTextbooks() {
        val repo = textbookRepository ?: return
        if (!isOnline.value) {
            _textbookLibraryState.value = _textbookLibraryState.value.copy(
                errorMessage = "Please connect to the internet once to download all Class ${activeClassLevel()} books."
            )
            return
        }
        val board = activeBoard()
        val classLevel = activeClassLevel()
        val language = activeLanguage()

        textbookLibraryJob?.cancel()
        textbookLibraryJob = viewModelScope.launch {
            _textbookLibraryState.value = _textbookLibraryState.value.copy(
                isDownloadingAll = true,
                errorMessage = null,
                statusMessage = "Preparing all Class $classLevel (${board.shortName}) books..."
            )
            var booksToSave = _textbookLibraryState.value.books
            if (booksToSave.isEmpty()) {
                val discovered = repo.discoverBoardTextbooks(board, classLevel, language)
                booksToSave = discovered.getOrElse { error ->
                    _textbookLibraryState.value = _textbookLibraryState.value.copy(
                        isDownloadingAll = false,
                        statusMessage = "",
                        errorMessage = error.message ?: "Could not find books to download."
                    )
                    return@launch
                }
            }

            val pending = booksToSave.filter { !it.isDownloaded }.ifEmpty { booksToSave }
            var savedCount = 0
            pending.forEachIndexed { idx, book ->
                _textbookLibraryState.value = _textbookLibraryState.value.copy(
                    downloadingBookIds = _textbookLibraryState.value.downloadingBookIds + book.bookId,
                    statusMessage = "Downloading ${idx + 1}/${pending.size}: ${book.title}..."
                )
                val res = repo.downloadTextbook(
                    book = book,
                    board = board,
                    language = language,
                    onStatus = { msg ->
                        _textbookLibraryState.value = _textbookLibraryState.value.copy(statusMessage = msg)
                    }
                )
                if (res.isSuccess) savedCount++
                _textbookLibraryState.value = _textbookLibraryState.value.copy(
                    downloadingBookIds = _textbookLibraryState.value.downloadingBookIds - book.bookId
                )
            }

            _textbookLibraryState.value = _textbookLibraryState.value.copy(
                isDownloadingAll = false,
                statusMessage = if (savedCount > 0) {
                    "Downloaded $savedCount Class $classLevel (${board.shortName}) books offline! Search any poem or story below."
                } else {
                    ""
                },
                errorMessage = if (savedCount == 0) "Could not download books right now. Please try again." else null
            )
        }
    }

    fun importLocalTextbookPdf(uri: Uri, displayName: String, subject: String = "Textbook PDF") {
        val repo = textbookRepository ?: return
        val board = activeBoard()
        val classLevel = activeClassLevel()
        val language = activeLanguage()
        viewModelScope.launch {
            _textbookLibraryState.value = _textbookLibraryState.value.copy(
                errorMessage = null,
                statusMessage = "Importing PDF textbook..."
            )
            val result = repo.importLocalPdf(
                uri = uri,
                displayTitle = displayName,
                subject = subject,
                board = board,
                classLevel = classLevel,
                languageCode = language.code
            )
            result.fold(
                onSuccess = { book ->
                    _textbookLibraryState.value = _textbookLibraryState.value.copy(
                        statusMessage = "Added \"${book.title}\" (${book.pageCount} pages) to offline books!"
                    )
                },
                onFailure = { error ->
                    _textbookLibraryState.value = _textbookLibraryState.value.copy(
                        statusMessage = "",
                        errorMessage = error.message ?: "Could not import PDF file."
                    )
                }
            )
        }
    }

    fun deleteDownloadedTextbook(book: DownloadedTextbookEntity) {
        val repo = textbookRepository ?: return
        viewModelScope.launch {
            if (_textbookLibraryState.value.activePdfBook?.bookId == book.bookId) {
                closePdfReader()
            }
            repo.deleteTextbook(book)
            _textbookLibraryState.value = _textbookLibraryState.value.copy(
                statusMessage = "Removed ${book.title}."
            )
        }
    }

    fun updateTextbookSearchQuery(query: String) {
        val current = _textbookLibraryState.value
        val matches = BoardTextbookRepository.searchChaptersAcrossBooks(current.books, query)
        _textbookLibraryState.value = current.copy(
            searchQuery = query,
            searchMatches = matches
        )
    }

    fun listenForPoemSearch() {
        val lang = activeLanguage()
        startVoiceListening(lang) { spoken ->
            val cleaned = spoken.trim()
            if (cleaned.isNotBlank()) {
                updateTextbookSearchQuery(cleaned)
            }
        }
    }

    fun speakChapterExplanation(book: DownloadedTextbookEntity, chapter: TextbookChapterItem) {
        val lang = activeLanguage()
        val script = buildString {
            append("${book.title}. ")
            append("${chapter.title}. ")
            if (chapter.keyLines.isNotBlank()) {
                append("${chapter.keyLines}. ")
            }
            if (chapter.summary.isNotBlank()) {
                append(chapter.summary)
            }
        }.trim()
        if (script.isNotBlank()) {
            speakText(script, lang)
        }
    }

    fun startQuizForTextbookChapter(book: DownloadedTextbookEntity, chapter: TextbookChapterItem) {
        startOralQuiz(
            subject = book.subject,
            topic = "${chapter.title} (${book.title})",
            difficulty = QuizDifficulty.EASY
        )
    }

    fun openPdfReader(book: DownloadedTextbookEntity, pageIndex: Int = 0) {
        val path = book.localPdfPath ?: return
        val maxPage = (book.pageCount - 1).coerceAtLeast(0)
        val safePage = pageIndex.coerceIn(0, maxPage)
        _textbookLibraryState.value = _textbookLibraryState.value.copy(
            activePdfBook = book,
            activePdfPageIndex = safePage,
            isRenderingPdfPage = true,
            errorMessage = null
        )
        loadPdfPage(path, safePage)
    }

    fun navigatePdfPage(delta: Int) {
        val current = _textbookLibraryState.value
        val book = current.activePdfBook ?: return
        val path = book.localPdfPath ?: return
        val maxPage = (book.pageCount - 1).coerceAtLeast(0)
        val target = (current.activePdfPageIndex + delta).coerceIn(0, maxPage)
        if (target == current.activePdfPageIndex && current.activePdfBitmap != null) return
        _textbookLibraryState.value = current.copy(
            activePdfPageIndex = target,
            isRenderingPdfPage = true
        )
        loadPdfPage(path, target)
    }

    private fun loadPdfPage(localPdfPath: String, pageIndex: Int) {
        val repo = textbookRepository ?: return
        pdfRenderJob?.cancel()
        pdfRenderJob = viewModelScope.launch {
            val bitmap = repo.renderPdfPage(localPdfPath, pageIndex)
            _textbookLibraryState.value = _textbookLibraryState.value.copy(
                activePdfBitmap = bitmap,
                isRenderingPdfPage = false,
                errorMessage = if (bitmap == null) "Could not render this PDF page." else null
            )
        }
    }

    fun closePdfReader() {
        pdfRenderJob?.cancel()
        _textbookLibraryState.value = _textbookLibraryState.value.copy(
            activePdfBook = null,
            activePdfPageIndex = 0,
            activePdfBitmap = null,
            isRenderingPdfPage = false
        )
    }

    fun sendActivePdfPageToVoiceOver(): Boolean {
        val current = _textbookLibraryState.value
        val bitmap = current.activePdfBitmap ?: return false
        val book = current.activePdfBook
        val pageLabel = if (book != null) {
            "From ${book.title} (Class ${book.classLevel} ${book.boardName}), Page ${current.activePdfPageIndex + 1}"
        } else {
            ""
        }
        setTextbookBitmap(bitmap)
        analyzeTextbookPage(studentNote = pageLabel)
        closePdfReader()
        return true
    }

    fun sendActivePdfPageToQuiz(): Boolean {
        val bitmap = _textbookLibraryState.value.activePdfBitmap ?: return false
        setQuizBookPhoto(bitmap)
        startBookPhotoQuiz(QuizDifficulty.EASY)
        closePdfReader()
        return true
    }

    override fun onCleared() {
        super.onCleared()
        liveStartJob?.cancel()
        handsFreeLoopJob?.cancel()
        livePhotoJob?.cancel()
        livePhotoVideoJob?.cancel()
        liveResourceJob?.cancel()
        textbookResourceJob?.cancel()
        textbookVideoJob?.cancel()
        quizJob?.cancel()
        textbookObserveJob?.cancel()
        textbookLibraryJob?.cancel()
        pdfRenderJob?.cancel()
        pendingManualLiveReply?.cancel()
        ttsProvider.release()
        speechProvider.release()
        viewModelScope.launch { liveVoiceManager.stopLiveConversation() }
    }

    companion object {
        /**
         * Matches a child's spoken choice (e.g. "A", "option 2", "पर्याय ब", or exact option text)
         * against displayed quiz choices for instant zero-lag evaluation.
         */
        fun matchSpokenQuizOption(spokenAnswer: String, options: List<String>): Int? {
            if (options.size < 2) return null
            val normalized = spokenAnswer.trim().lowercase()
                .replace(Regex("[।.,!?\"'()-]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (normalized.isEmpty()) return null

            val letterMap = mapOf(
                0 to setOf("a", "option a", "1", "one", "first", "अ", "पर्याय अ", "एक", "पहिला", "पहला"),
                1 to setOf("b", "option b", "2", "two", "second", "ब", "पर्याय ब", "दोन", "दो", "दुसरा", "दूसरा"),
                2 to setOf("c", "option c", "3", "three", "third", "क", "पर्याय क", "तीन", "तिसरा", "तीसरा"),
                3 to setOf("d", "option d", "4", "four", "fourth", "ड", "पर्याय ड", "चार", "चौथा")
            )
            letterMap.forEach { (idx, aliases) ->
                if (idx in options.indices && normalized in aliases) return idx
            }

            options.forEachIndexed { idx, opt ->
                val normOpt = opt.trim().lowercase()
                    .replace(Regex("[।.,!?\"'()-]"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                if (normOpt.isNotEmpty() && (normalized == normOpt || normalized.contains(normOpt))) {
                    return idx
                }
            }
            return null
        }

        fun optionSpokenPrefix(index: Int, language: LanguageCapability): String {
            return when (language.code.lowercase()) {
                "mr" -> when (index) {
                    0 -> "पर्याय अ:"
                    1 -> "पर्याय ब:"
                    2 -> "पर्याय क:"
                    else -> "पर्याय ड:"
                }
                "hi" -> when (index) {
                    0 -> "विकल्प अ:"
                    1 -> "विकल्प ब:"
                    2 -> "विकल्प क:"
                    else -> "विकल्प ड:"
                }
                else -> when (index) {
                    0 -> "Option A:"
                    1 -> "Option B:"
                    2 -> "Option C:"
                    else -> "Option D:"
                }
            }
        }

        /**
         * Builds the full audio-visual narration script reading BOTH the question
         * AND all 4 choices (A, B, C, D) aloud for Class 1-5 children.
         */
        fun buildAudioVisualQuizScript(
            item: QuizQuestionItem,
            questionNumber: Int,
            language: LanguageCapability
        ): String {
            val qHeader = when (language.code.lowercase()) {
                "mr" -> "प्रश्न $questionNumber."
                "hi" -> "प्रश्न $questionNumber."
                else -> "Question $questionNumber."
            }
            return buildString {
                append(qHeader)
                append(" ")
                append(item.question.trim())
                if (item.options.isNotEmpty()) {
                    item.options.take(4).forEachIndexed { idx, opt ->
                        append(" ")
                        append(optionSpokenPrefix(idx, language))
                        append(" ")
                        append(opt.trim())
                        if (!opt.trim().endsWith(".") && !opt.trim().endsWith("।")) {
                            append(".")
                        }
                    }
                }
            }
        }
    }
}

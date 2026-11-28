package com.example.data.ai

import android.graphics.Bitmap
import com.example.core.EducationBoard
import com.example.core.EducationBoardRegistry
import com.example.core.LanguageCapability
import com.example.data.firestore.LearningSession
import com.example.data.firestore.QuizAttempt
import com.example.data.firestore.QuizDifficulty
import kotlinx.coroutines.flow.StateFlow
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

data class ChatTurn(
    val role: String, // "student" or "teacher"
    val text: String
)

data class TeachResponse(
    val intent: String,
    val language: String,
    val subject: String,
    val topic: String,
    val spokenResponse: String,
    val explanation: String,
    val example: String,
    val nextQuestion: String,
    val audioRequired: Boolean,
    val evaluationResult: String, // CORRECT, PARTIAL, NEEDS_HELP, NEW_TOPIC
    val score: Int,
    val correctConcepts: List<String>,
    val missingConcepts: List<String>,
    val sessionCompleted: Boolean
)

data class ImageLearningResponse(
    val intent: String,
    val detectedSubject: String,
    val detectedTopic: String,
    val language: String,
    val detectedLanguageCode: String = "",
    val detectedLanguageName: String = "",
    val contentType: String = "LESSON", // POEM, STORY, LESSON
    val imageReadable: Boolean,
    val guidanceIfUnreadable: String,
    val extractedTextSummary: String,
    val spokenGreeting: String,
    val howToSayIt: String = "",
    val explanation: String,
    val story: String,
    val videoScenePrompt: String = "",
    val quizQuestions: List<String>
)

data class HomeworkResponse(
    val subject: String,
    val classLevel: Int,
    val language: String,
    val questionUnderstood: String,
    val givenInfo: String,
    val requiredMethod: String,
    val steps: List<String>,
    val finalAnswer: String,
    val everydayExample: String,
    val practiceQuestion: String,
    val spokenSummary: String
)

data class StoryResponse(
    val title: String,
    val subject: String,
    val topic: String,
    val language: String,
    val characters: List<String>,
    val storyText: String,
    val moralOrTakeaway: String,
    val comprehensionQuestions: List<String>,
    val spokenIntro: String
)

data class QuizQuestionItem(
    val question: String,
    val hint: String,
    val conceptTag: String,
    val questionStyle: String = "UNDERSTANDING", // POEM_LINE, STORY_WHO, WORD_MEANING, UNDERSTANDING
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int = -1,
    val funExplanation: String = ""
)

data class QuizGenerationResponse(
    val subject: String,
    val topic: String,
    val difficulty: String,
    val language: String,
    val detectedLanguageCode: String = "",
    val contentType: String = "LESSON", // POEM, STORY, LESSON
    val imageReadable: Boolean = true,
    val guidanceIfUnreadable: String = "",
    val storyOrPoemRecap: String = "",
    val questions: List<QuizQuestionItem>
)

data class QuizEvaluationResponse(
    val intent: String,
    val result: String, // CORRECT, PARTIAL, INCORRECT
    val score: Int,
    val correctConcepts: List<String>,
    val missingConcepts: List<String>,
    val feedback: String,
    val gentleExplanation: String,
    val nextAction: String
)

data class ParentReportResponse(
    val language: String,
    val headline: String,
    val weeklySummaryText: String,
    val audioSummaryScript: String,
    val subjectsStudied: List<String>,
    val strengths: List<String>,
    val topicsNeedingPractice: List<String>,
    val simpleHomeTips: List<String>
)

interface AIModelProvider {
    suspend fun conductRevisionTurn(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        history: List<ChatTurn>,
        studentUtterance: String,
        educationBoard: EducationBoard = EducationBoardRegistry.findByCode(null)
    ): Result<TeachResponse>

    suspend fun solveHomework(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        questionText: String,
        questionImage: Bitmap?
    ): Result<HomeworkResponse>

    suspend fun generateEducationalStory(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        topicOrRequest: String,
        styleModifier: String? = null
    ): Result<StoryResponse>

    suspend fun generateOralQuiz(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        subject: String,
        topic: String,
        difficulty: QuizDifficulty,
        questionCount: Int = 5,
        educationBoard: EducationBoard = EducationBoardRegistry.findByCode(null)
    ): Result<QuizGenerationResponse>

    suspend fun evaluateOralAnswer(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        topic: String,
        question: String,
        studentAnswer: String,
        educationBoard: EducationBoard = EducationBoardRegistry.findByCode(null),
        pageContext: String = ""
    ): Result<QuizEvaluationResponse>

    suspend fun generateParentWeeklyReport(
        childName: String,
        classLevel: Int,
        parentLanguage: LanguageCapability,
        sessions: List<LearningSession>,
        quizAttempts: List<QuizAttempt>
    ): Result<ParentReportResponse>
}

interface ImageUnderstandingProvider {
    suspend fun analyzeTextbookPage(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        pageBitmap: Bitmap,
        studentNote: String = "",
        educationBoard: EducationBoard = EducationBoardRegistry.findByCode(null)
    ): Result<ImageLearningResponse>

    suspend fun generateQuizFromBookPhoto(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        pageBitmap: Bitmap,
        difficulty: QuizDifficulty,
        questionCount: Int = 5,
        educationBoard: EducationBoard = EducationBoardRegistry.findByCode(null)
    ): Result<QuizGenerationResponse>
}

enum class VoicePlaybackStatus {
    IDLE,
    SYNTHESIZING,
    SPEAKING,
    ERROR
}

data class VoicePlaybackState(
    val status: VoicePlaybackStatus = VoicePlaybackStatus.IDLE,
    val lastSpokenText: String = "",
    val activeProvider: String = "Gemini TTS",
    val errorMessage: String? = null
)

interface TextToSpeechProvider {
    val playbackState: StateFlow<VoicePlaybackState>
    suspend fun speak(text: String, language: LanguageCapability, preferOffline: Boolean = false)
    fun replayLast(language: LanguageCapability)
    fun stop()
    fun release()
}

enum class SpeechListeningStatus {
    IDLE,
    LISTENING,
    PROCESSING,
    ERROR
}

data class SpeechRecognitionState(
    val status: SpeechListeningStatus = SpeechListeningStatus.IDLE,
    val partialText: String = "",
    val finalText: String = "",
    val rmsLevel: Float = 0f,
    val errorMessage: String? = null
)

interface SpeechRecognitionProvider {
    val recognitionState: StateFlow<SpeechRecognitionState>
    fun startListening(language: LanguageCapability, onResult: (String) -> Unit)
    fun stopListening()
    fun clearError()
    fun release()
}

/**
 * Optional BHASHINI ULCA Compute Pipeline Retrofit interface for Indian regional ASR/TTS integration.
 * Activated when BHASHINI credentials are configured on a secure backend relay.
 */
interface BhashiniPipelineService {
    @POST("services/inference/pipeline")
    suspend fun executePipeline(
        @Header("Authorization") authToken: String,
        @Body payload: Map<String, Any>
    ): Map<String, Any>
}

package com.example.data.voice

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.example.core.EducationBoard
import com.example.core.EducationBoardRegistry
import com.example.core.LanguageCapability
import com.example.core.LanguageRegistry
import com.example.data.ai.BoliGuruSystemPrompt
import com.example.data.ai.EducationalResourceResult
import com.example.data.ai.GeminiQuotaResilience
import com.example.data.ai.GeneratedVideoResult
import com.example.data.ai.ImageLearningResponse
import com.example.data.ai.VideoDurationOption
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiLiveVoice"
private const val LIVE_MODEL_NAME = "gemini-3.8-live"

enum class LiveVoiceStatus {
    IDLE,
    CONNECTING,
    LIVE_ACTIVE,
    ERROR
}

data class LiveVoiceState(
    val status: LiveVoiceStatus = LiveVoiceStatus.IDLE,
    val statusLabel: String = "Boli-Guru Live Assistant is getting ready...",
    val errorMessage: String? = null,
    val activeLanguageName: String = "",
    val speakerphoneEnabled: Boolean = true,
    val sessionNotes: List<String> = emptyList(),
    val handsFreeLoopActive: Boolean = false,
    val handsFreePhaseLabel: String = "",
    val liveTranscriptLog: List<Pair<Boolean, String>> = emptyList(), // Pair(isTeacher, text)
    val suggestPhotoPrompt: Boolean = false,
    val textbookPhotoBitmap: Bitmap? = null,
    val isAnalyzingTextbookPhoto: Boolean = false,
    val detectedPhotoLanguageName: String? = null,
    val photoLessonResult: ImageLearningResponse? = null,
    val isGeneratingLessonVideo: Boolean = false,
    val lessonVideoStatus: String = "",
    val lessonVideoError: String? = null,
    val lessonVideoResult: GeneratedVideoResult? = null,
    val selectedVideoDuration: VideoDurationOption = VideoDurationOption.MEDIUM_20S,
    val isSearchingResources: Boolean = false,
    val educationalResource: EducationalResourceResult? = null,
    val latestPraiseMessage: String? = null,
    val lessonMediaMode: String = "VIDEO" // "VIDEO" or "AUDIO"
)

/**
 * Manages real-time hands-free bidirectional voice conversations using Firebase AI Logic
 * Gemini Live API (`gemini-3.8-live`).
 *
 * Automatically greets the student on app open, asks what they learned in school today,
 * waits patiently for their spoken answer, and asks contextual follow-up questions.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiLiveVoiceManager(context: Context? = null) {

    private val audioManager = context?.applicationContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(LiveVoiceState())
    val state: StateFlow<LiveVoiceState> = _state.asStateFlow()

    private var activeSession: LiveSession? = null
    private var audioLoopJob: Job? = null
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL

    /**
     * Connects to `gemini-3.8-live` and begins a hands-free audio conversation.
     * Returns `true` if connected successfully, or `false` if Live API failed to connect
     * (allowing the ViewModel to automatically engage the hands-free voice fallback loop).
     */
    @SuppressLint("MissingPermission")
    suspend fun startLiveConversation(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        educationBoard: EducationBoard = EducationBoardRegistry.findByCode(null),
        topicHint: String? = null,
        onStreamInterrupted: (() -> Unit)? = null
    ): Boolean {
        stopLiveConversation()

        if (GeminiQuotaResilience.isLiveModelCoolingDown()) {
            Log.w(TAG, "Skipping $LIVE_MODEL_NAME during quota cooldown; using low-quota voice assistant")
            return false
        }

        _state.value = LiveVoiceState(
            status = LiveVoiceStatus.CONNECTING,
            statusLabel = "Boli-Guru is joining live in ${language.nativeName} (Class $classLevel • ${educationBoard.shortName})...",
            errorMessage = null,
            activeLanguageName = language.nativeName,
            speakerphoneEnabled = true,
            sessionNotes = listOf("Connecting to Boli-Guru Live Assistant ($LIVE_MODEL_NAME)...")
        )

        return try {
            val baseInstruction = BoliGuruSystemPrompt.buildContextualInstruction(
                childName = childName,
                classLevel = classLevel,
                language = language,
                educationBoard = educationBoard
            )
            val fullInstruction = buildString {
                append(baseInstruction)
                append("\n\nHANDS-FREE LIVE ASSISTANT RULES (VERY IMPORTANT):\n")
                append("1. As soon as the session starts, warmly greet $childName in ${language.englishName} (${language.nativeName}) and ask: '${language.whatLearnedPrompt}'\n")
                append("2. STOP speaking after asking that ONE question and WAIT silently and patiently for $childName's spoken answer.\n")
                append("3. STRICT CLASS & BOARD FILTER: Always analyze the student's spoken story, poem, or lesson strictly for Class $classLevel under ${educationBoard.fullName} (${educationBoard.textbookAuthority}). Never drift to other grades or boards!\n")
                append("4. After $childName answers, ALWAYS give warm शाबासकी praise first, add one clear everyday explanation, and ask ONE follow-up question strictly on the SAME topic.\n")
                append("5. BALANCED LANGUAGE: Speak in natural, everyday Class 1-5 ${language.englishName} (${language.nativeName}) — neither overly formal/literary nor overly broken/babyish.\n")
                append("6. YOUNG CHILD PATIENCE (4-5 yrs old): If $childName stays quiet or doesn't answer a question, gently re-ask the SAME question warmly — NEVER change the subject or wander off-topic!\n")
                append("7. If $childName forgot or cannot explain what they learned today, warmly reassure them and ask: '${LanguageRegistry.photoSuggestionPrompt(language)}'\n")
                if (!topicHint.isNullOrBlank()) {
                    append("8. Today's optional focus topic: $topicHint\n")
                }
            }

            configureAudioForLiveCall(enableSpeaker = true)

            val liveModel = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                modelName = LIVE_MODEL_NAME,
                generationConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                    speechConfig = SpeechConfig(voice = Voice("Sulafat"))
                },
                systemInstruction = content { text(fullInstruction) }
            )

            val session = withTimeout(20_000L) {
                liveModel.connect()
            }
            activeSession = session

            _state.value = LiveVoiceState(
                status = LiveVoiceStatus.LIVE_ACTIVE,
                statusLabel = "Live Assistant Active • Just speak, no taps needed!",
                errorMessage = null,
                activeLanguageName = language.nativeName,
                speakerphoneEnabled = true,
                sessionNotes = listOf(
                    "Connected live in ${language.nativeName} ($LIVE_MODEL_NAME)",
                    "Boli-Guru is asking what you learned in school today — just answer aloud!"
                )
            )

            audioLoopJob = sessionScope.launch {
                try {
                    session.startAudioConversation()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Live audio conversation loop interrupted", e)
                    cleanupSession()
                    if (onStreamInterrupted != null) {
                        onStreamInterrupted()
                    } else {
                        _state.value = _state.value.copy(
                            status = LiveVoiceStatus.ERROR,
                            statusLabel = "Live voice disconnected",
                            errorMessage = e.localizedMessage ?: "Live audio stream was interrupted."
                        )
                    }
                }
            }

            // Trigger Boli-Guru's opening question immediately so the child doesn't have to say anything first
            sessionScope.launch {
                delay(450L)
                runCatching {
                    session.send(
                        content("user") {
                            text(
                                "The student $childName just opened the app. Immediately greet them warmly in ${language.englishName} (${language.nativeName}) " +
                                    "and ask '${language.whatLearnedPrompt}'. Then stop and wait silently for their spoken reply."
                            )
                        }
                    )
                }.onFailure { err ->
                    Log.w(TAG, "Opening live greeting trigger note: ${err.message}")
                }
            }
            true
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Gemini Live connection timed out; switching to hands-free voice assistant", e)
            cleanupSession()
            false
        } catch (e: CancellationException) {
            cleanupSession()
            throw e
        } catch (e: Exception) {
            if (GeminiQuotaResilience.isQuotaOrRateLimitError(e)) {
                GeminiQuotaResilience.markLiveModelExhausted()
            }
            Log.w(TAG, "Gemini Live unavailable (${e.message}); switching to hands-free voice assistant", e)
            cleanupSession()
            false
        }
    }

    fun updateHandsFreeState(
        active: Boolean,
        phaseLabel: String = "",
        languageName: String = _state.value.activeLanguageName,
        transcriptLog: List<Pair<Boolean, String>> = _state.value.liveTranscriptLog,
        errorMessage: String? = null,
        suggestPhotoPrompt: Boolean = _state.value.suggestPhotoPrompt
    ) {
        _state.value = _state.value.copy(
            status = when {
                errorMessage != null -> LiveVoiceStatus.ERROR
                active -> LiveVoiceStatus.LIVE_ACTIVE
                else -> LiveVoiceStatus.IDLE
            },
            statusLabel = if (active) phaseLabel.ifBlank { "Hands-Free Assistant Active" } else "Tap the mic to talk live with Boli-Guru",
            activeLanguageName = languageName,
            handsFreeLoopActive = active,
            handsFreePhaseLabel = phaseLabel,
            liveTranscriptLog = transcriptLog,
            errorMessage = errorMessage,
            suggestPhotoPrompt = suggestPhotoPrompt
        )
    }

    fun updatePhotoLessonState(transform: (LiveVoiceState) -> LiveVoiceState) {
        _state.value = transform(_state.value)
    }

    suspend fun sendLiveTextNudge(message: String) {
        val clean = message.trim()
        val session = activeSession ?: return
        if (clean.isEmpty()) return

        runCatching {
            session.send(content("user") { text(clean) })
            _state.value = _state.value.copy(
                sessionNotes = (_state.value.sessionNotes + "You: $clean").takeLast(6)
            )
        }.onFailure { err ->
            Log.e(TAG, "Failed to send live text nudge", err)
            _state.value = _state.value.copy(
                errorMessage = "Could not send prompt to live session: ${err.localizedMessage}"
            )
        }
    }

    fun toggleSpeakerphone() {
        val next = !_state.value.speakerphoneEnabled
        configureAudioForLiveCall(enableSpeaker = next)
        _state.value = _state.value.copy(speakerphoneEnabled = next)
    }

    suspend fun stopLiveConversation() {
        cleanupSession()
        _state.value = LiveVoiceState(
            status = LiveVoiceStatus.IDLE,
            statusLabel = "Tap the mic to talk live with Boli-Guru",
            errorMessage = null,
            handsFreeLoopActive = false
        )
    }

    private suspend fun cleanupSession() {
        audioLoopJob?.cancel()
        audioLoopJob = null
        val session = activeSession
        activeSession = null
        if (session != null) {
            runCatching { session.stopAudioConversation() }
            runCatching { session.close() }
        }
        restoreAudioMode()
    }

    private fun configureAudioForLiveCall(enableSpeaker: Boolean) {
        val am = audioManager ?: return
        runCatching {
            previousAudioMode = am.mode
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enableSpeaker) {
                    val speaker = am.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) {
                        am.setCommunicationDevice(speaker)
                    }
                } else {
                    am.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = enableSpeaker
            }
        }.onFailure { e ->
            Log.w(TAG, "Could not configure speakerphone routing: ${e.message}")
        }
    }

    private fun restoreAudioMode() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
            }
            am.mode = previousAudioMode
        }
    }
}

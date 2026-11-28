package com.example.data.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.core.LanguageCapability
import com.example.data.ai.GeminiQuotaResilience
import com.example.data.ai.TextToSpeechProvider
import com.example.data.ai.VoicePlaybackState
import com.example.data.ai.VoicePlaybackStatus
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.UUID

private const val TAG = "GeminiTtsProvider"
private const val PRIMARY_TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val SECONDARY_TTS_MODEL = "gemini-3.8-flash-tts"
private const val SAMPLE_RATE_HZ = 24_000

/**
 * Reliable multilingual TTS powered by Firebase AI Logic (`gemini-3.1-flash-tts-preview`
 * with fallback to `gemini-3.8-flash-tts` and on-device Android TextToSpeech).
 * Automatically handles RIFF/WAV headers vs raw 24kHz PCM, audio focus, and instant interruption.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiTtsProvider(context: Context) : TextToSpeechProvider {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    override val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    private var activeJob: Job? = null
    @Volatile
    private var activeAudioTrack: AudioTrack? = null
    private var focusRequest: AudioFocusRequest? = null

    private var androidTts: TextToSpeech? = null
    @Volatile
    private var androidTtsReady: Boolean = false

    private val ttsConfig by lazy {
        generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = SpeechConfig(voice = Voice("Sulafat"))
        }
    }

    private val primaryTtsModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_TTS_MODEL,
            generationConfig = ttsConfig
        )
    }

    private val secondaryTtsModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = SECONDARY_TTS_MODEL,
            generationConfig = ttsConfig
        )
    }

    init {
        androidTts = TextToSpeech(appContext) { status ->
            androidTtsReady = (status == TextToSpeech.SUCCESS)
            androidTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _playbackState.value = _playbackState.value.copy(
                        status = VoicePlaybackStatus.SPEAKING,
                        activeProvider = "Device Voice",
                        errorMessage = null
                    )
                }

                override fun onDone(utteranceId: String?) {
                    abandonAudioFocus()
                    _playbackState.value = _playbackState.value.copy(
                        status = VoicePlaybackStatus.IDLE
                    )
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    abandonAudioFocus()
                    _playbackState.value = _playbackState.value.copy(
                        status = VoicePlaybackStatus.IDLE
                    )
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    abandonAudioFocus()
                    _playbackState.value = _playbackState.value.copy(
                        status = VoicePlaybackStatus.IDLE
                    )
                }
            })
        }
    }

    override suspend fun speak(
        text: String,
        language: LanguageCapability,
        preferOffline: Boolean
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        stop()

        _playbackState.value = VoicePlaybackState(
            status = VoicePlaybackStatus.SYNTHESIZING,
            lastSpokenText = cleanText,
            activeProvider = if (preferOffline) "Device Voice" else "Gemini Voice",
            errorMessage = null
        )

        // Always prefer fast, unlimited, zero-quota on-device Android TTS when ready
        // (supports Marathi, Hindi, English, and major Indian languages natively without burning Gemini quota!).
        if (preferOffline || androidTtsReady || GeminiQuotaResilience.isCloudTtsCoolingDown()) {
            val spokeOnDevice = speakWithAndroidTts(cleanText, language)
            if (spokeOnDevice || preferOffline || GeminiQuotaResilience.isCloudTtsCoolingDown()) {
                return
            }
        }

        val job = scope.launch {
            try {
                val prompt = "Speak warmly and clearly like a gentle Indian primary-school teacher in ${language.englishName} (${language.nativeName}): $cleanText"
                val audioBytes = synthesizeWithModelFallback(prompt)
                if (audioBytes != null && audioBytes.isNotEmpty()) {
                    val pcmBytes = stripWavHeaderIfPresent(audioBytes)
                    _playbackState.value = _playbackState.value.copy(
                        status = VoicePlaybackStatus.SPEAKING,
                        activeProvider = "Gemini Voice",
                        errorMessage = null
                    )
                    playPcm24kMono(pcmBytes)
                    _playbackState.value = _playbackState.value.copy(
                        status = VoicePlaybackStatus.IDLE
                    )
                } else {
                    Log.w(TAG, "Gemini TTS returned empty audio; falling back to device TTS")
                    speakWithAndroidTts(cleanText, language)
                }
            } catch (e: CancellationException) {
                _playbackState.value = _playbackState.value.copy(status = VoicePlaybackStatus.IDLE)
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS failed; attempting device voice fallback", e)
                speakWithAndroidTts(cleanText, language)
            }
        }
        activeJob = job
    }

    private suspend fun synthesizeWithModelFallback(prompt: String): ByteArray? {
        if (GeminiQuotaResilience.isCloudTtsCoolingDown()) return null
        val models = listOf(
            PRIMARY_TTS_MODEL to primaryTtsModel,
            SECONDARY_TTS_MODEL to secondaryTtsModel
        )
        var lastException: Exception? = null
        for ((name, model) in models) {
            try {
                val response = withTimeout(35_000L) {
                    model.generateContent(prompt)
                }
                val audioPart = response.candidates
                    .firstOrNull()
                    ?.content
                    ?.parts
                    ?.filterIsInstance<InlineDataPart>()
                    ?.firstOrNull()
                val bytes = audioPart?.inlineData
                if (bytes != null && bytes.isNotEmpty()) {
                    Log.d(TAG, "Synthesized ${bytes.size} bytes via $name")
                    return bytes
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.w(TAG, "TTS model $name timed out", e)
                    lastException = e
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.w(TAG, "TTS model $name unavailable: ${e.message}")
                lastException = e
                if (GeminiQuotaResilience.isQuotaOrRateLimitError(e)) {
                    GeminiQuotaResilience.markCloudTtsExhausted()
                    break
                }
            }
        }
        if (lastException != null) {
            Log.e(TAG, "All Gemini TTS models failed", lastException)
        }
        return null
    }

    override fun replayLast(language: LanguageCapability) {
        val text = _playbackState.value.lastSpokenText
        if (text.isNotBlank()) {
            scope.launch {
                speak(text, language, preferOffline = false)
            }
        }
    }

    override fun stop() {
        activeJob?.cancel()
        activeJob = null
        runCatching {
            activeAudioTrack?.pause()
            activeAudioTrack?.flush()
            activeAudioTrack?.stop()
            activeAudioTrack?.release()
        }
        activeAudioTrack = null
        runCatching { androidTts?.stop() }
        abandonAudioFocus()
        _playbackState.value = _playbackState.value.copy(status = VoicePlaybackStatus.IDLE)
    }

    override fun release() {
        stop()
        runCatching { androidTts?.shutdown() }
        androidTts = null
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .build()
            focusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
        }
    }

    private suspend fun playPcm24kMono(pcmData: ByteArray) = withContext(Dispatchers.IO) {
        requestAudioFocus()
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, minBuf * 2))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeAudioTrack = track
        try {
            track.play()
            var offset = 0
            val chunkSize = minBuf
            while (offset < pcmData.size && activeAudioTrack == track) {
                ensureActive()
                val toWrite = minOf(chunkSize, pcmData.size - offset)
                val written = track.write(pcmData, offset, toWrite)
                if (written <= 0) break
                offset += written
            }
            val remainingMs = ((minBuf.toLong() * 1000L) / (SAMPLE_RATE_HZ * 2L)).coerceIn(80L, 350L)
            delay(remainingMs)
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
            if (activeAudioTrack == track) {
                activeAudioTrack = null
            }
            abandonAudioFocus()
        }
    }

    private fun speakWithAndroidTts(text: String, language: LanguageCapability): Boolean {
        val tts = androidTts
        if (!androidTtsReady || tts == null) {
            if (GeminiQuotaResilience.isCloudTtsCoolingDown()) {
                _playbackState.value = _playbackState.value.copy(
                    status = VoicePlaybackStatus.ERROR,
                    activeProvider = "Text Mode",
                    errorMessage = language.limitationNoticeNative
                )
            }
            return false
        }
        val candidates = listOf(
            Locale.forLanguageTag(language.bcp47),
            Locale.Builder().setLanguage(language.code).setRegion("IN").build(),
            Locale.forLanguageTag(language.code)
        )
        val matchedLocale = candidates.firstOrNull { locale ->
            tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
        }
        return if (matchedLocale != null) {
            requestAudioFocus()
            tts.language = matchedLocale
            tts.setSpeechRate(0.92f)
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
            true
        } else {
            if (GeminiQuotaResilience.isCloudTtsCoolingDown()) {
                _playbackState.value = _playbackState.value.copy(
                    status = VoicePlaybackStatus.ERROR,
                    activeProvider = "Text Mode",
                    errorMessage = language.limitationNoticeNative
                )
            }
            false
        }
    }

    companion object {
        fun stripWavHeaderIfPresent(audioData: ByteArray): ByteArray {
            if (audioData.size > 44 &&
                audioData[0] == 'R'.code.toByte() &&
                audioData[1] == 'I'.code.toByte() &&
                audioData[2] == 'F'.code.toByte() &&
                audioData[3] == 'F'.code.toByte()
            ) {
                return audioData.copyOfRange(44, audioData.size)
            }
            return audioData
        }
    }
}

package com.example.data.voice

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.core.LanguageCapability
import com.example.data.ai.GeminiQuotaResilience
import com.example.data.ai.SpeechListeningStatus
import com.example.data.ai.SpeechRecognitionProvider
import com.example.data.ai.SpeechRecognitionState
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

private const val TAG = "HybridSpeechProvider"
private const val RECORD_SAMPLE_RATE = 16_000
private const val MAX_RECORD_MS = 22_000L
private const val SILENCE_TIMEOUT_MS = 2_400L
private const val SPEECH_RMS_THRESHOLD = 420.0

/**
 * Reliable multilingual speech-to-text for all 22 Indian languages + English.
 *
 * Primary path: Captures real 16kHz PCM microphone audio via Android `AudioRecord`,
 * computes live RMS waveform energy, wraps into WAV, and transcribes accurately with
 * Firebase AI Logic (`gemini-3.8-flash`) — works on every device/emulator and supports
 * all scheduled Indian languages + Hinglish/Marathi-English code-mixing!
 *
 * Fallback path: Uses Android's on-device `SpeechRecognizer` when `AudioRecord`
 * cannot initialize or when offline.
 */
class AndroidSpeechRecognitionProvider(context: Context) : SpeechRecognitionProvider {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var speechRecognizer: SpeechRecognizer? = null
    private var recordingJob: Job? = null
    private val isRecordingFlag = AtomicBoolean(false)

    private val _recognitionState = MutableStateFlow(SpeechRecognitionState())
    override val recognitionState: StateFlow<SpeechRecognitionState> = _recognitionState.asStateFlow()

    private fun buildTranscriptionModel(modelName: String) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName
        )

    @SuppressLint("MissingPermission")
    override fun startListening(language: LanguageCapability, onResult: (String) -> Unit) {
        if (isRecordingFlag.get()) {
            // Tapping mic again while recording stops & submits immediately
            stopListening()
            return
        }

        // Cancel any previous fallback recognizer
        mainHandler.post { runCatching { speechRecognizer?.destroy() }; speechRecognizer = null }
        recordingJob?.cancel()

        // Prefer zero-quota on-device Android SpeechRecognizer whenever available on the phone
        // (supports Marathi, Hindi, English, Tamil, Telugu, Gujarati, Bengali natively for FREE without burning Gemini API quota!).
        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            startAndroidSpeechRecognizerFallback(language, onResult)
            return
        }

        val minBufSize = AudioRecord.getMinBufferSize(
            RECORD_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufSize <= 0) {
            Log.w(TAG, "AudioRecord invalid buffer size ($minBufSize); falling back to Android SpeechRecognizer")
            startAndroidSpeechRecognizerFallback(language, onResult)
            return
        }

        val recorder = createBestAudioRecord(minBufSize)
        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder?.release() }
            Log.w(TAG, "AudioRecord could not initialize; falling back to Android SpeechRecognizer")
            startAndroidSpeechRecognizerFallback(language, onResult)
            return
        }

        isRecordingFlag.set(true)
        _recognitionState.value = SpeechRecognitionState(
            status = SpeechListeningStatus.LISTENING,
            partialText = "Listening in ${language.nativeName}... Tap mic when done",
            errorMessage = null,
            rmsLevel = 0.08f
        )

        recordingJob = scope.launch {
            val pcmStream = ByteArrayOutputStream()
            val shortBuf = ShortArray(minBufSize / 2)
            val startTime = System.currentTimeMillis()
            var detectedSpeech = false
            var lastVoiceTime = startTime

            try {
                recorder.startRecording()
                while (isActive && isRecordingFlag.get()) {
                    val readCount = recorder.read(shortBuf, 0, shortBuf.size)
                    if (readCount > 0) {
                        // Compute RMS for live visual animation & gentle silence detection
                        var sumSq = 0.0
                        val byteBuf = ByteBuffer.allocate(readCount * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until readCount) {
                            val sample = shortBuf[i]
                            sumSq += sample.toDouble() * sample.toDouble()
                            byteBuf.putShort(sample)
                        }
                        pcmStream.write(byteBuf.array())

                        val rms = sqrt(sumSq / readCount)
                        val normalized = (rms / 4500.0).toFloat().coerceIn(0.05f, 1f)
                        val now = System.currentTimeMillis()
                        val elapsedSec = ((now - startTime) / 1000L).coerceAtLeast(0L)

                        if (rms > SPEECH_RMS_THRESHOLD) {
                            detectedSpeech = true
                            lastVoiceTime = now
                        }

                        _recognitionState.value = _recognitionState.value.copy(
                            status = SpeechListeningStatus.LISTENING,
                            rmsLevel = normalized,
                            partialText = if (detectedSpeech) {
                                "Hearing you (${elapsedSec}s)... Tap mic to send"
                            } else {
                                "Listening in ${language.nativeName} (${elapsedSec}s)..."
                            }
                        )

                        // Auto-stop after natural pause following speech or max duration
                        if (now - startTime >= MAX_RECORD_MS) {
                            isRecordingFlag.set(false)
                        } else if (detectedSpeech && (now - lastVoiceTime >= SILENCE_TIMEOUT_MS) && (now - startTime >= 2_000L)) {
                            isRecordingFlag.set(false)
                        }
                    }
                }
            } catch (e: CancellationException) {
                isRecordingFlag.set(false)
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error during AudioRecord capture", e)
            } finally {
                isRecordingFlag.set(false)
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }

            val rawPcm = pcmStream.toByteArray()
            if (rawPcm.size < RECORD_SAMPLE_RATE / 4) {
                _recognitionState.value = SpeechRecognitionState(
                    status = SpeechListeningStatus.ERROR,
                    errorMessage = "I didn't hear you clearly yet. Tap the mic, speak, and tap again!"
                )
                return@launch
            }

            _recognitionState.value = SpeechRecognitionState(
                status = SpeechListeningStatus.PROCESSING,
                partialText = "Understanding your voice in ${language.nativeName}...",
                rmsLevel = 0f
            )

            try {
                val wavBytes = encodePcm16MonoToWav(rawPcm, RECORD_SAMPLE_RATE)
                val response = withTimeout(30_000L) {
                    GeminiQuotaResilience.executeWithModelFallback(
                        operationName = "speechTranscription",
                        preferFlashFirst = false
                    ) { modelName ->
                        buildTranscriptionModel(modelName).generateContent(
                            content {
                                inlineData(wavBytes, "audio/wav")
                                text(
                                    "You are an accurate multilingual speech transcriber for Indian school children. " +
                                        "The child's selected language is ${language.englishName} (${language.nativeName}, BCP-47 ${language.bcp47}), " +
                                        "though they may also speak in another Indian language or English. " +
                                        "Transcribe EXACTLY what was spoken in its natural script. " +
                                        "Return ONLY the spoken transcript text with no quotes, labels, or explanations. " +
                                        "If there is only silence or background noise with no speech, return an empty string."
                                )
                            }
                        )
                    }
                }

                val transcript = response.text?.trim().orEmpty()
                if (transcript.isNotBlank()) {
                    _recognitionState.value = SpeechRecognitionState(
                        status = SpeechListeningStatus.IDLE,
                        finalText = transcript,
                        partialText = "",
                        errorMessage = null
                    )
                    withContext(Dispatchers.Main) {
                        onResult(transcript)
                    }
                } else {
                    _recognitionState.value = SpeechRecognitionState(
                        status = SpeechListeningStatus.ERROR,
                        errorMessage = "I didn't catch any words. Tap the mic and speak a little louder!"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini audio transcription timed out", e)
                _recognitionState.value = SpeechRecognitionState(
                    status = SpeechListeningStatus.ERROR,
                    errorMessage = "Voice transcription timed out. Please try speaking again or type below."
                )
            } catch (e: CancellationException) {
                _recognitionState.value = SpeechRecognitionState(status = SpeechListeningStatus.IDLE)
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini audio transcription failed", e)
                _recognitionState.value = SpeechRecognitionState(
                    status = SpeechListeningStatus.ERROR,
                    errorMessage = "Could not transcribe voice right now (${e.localizedMessage ?: "network issue"}). You can type below!"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createBestAudioRecord(minBufSize: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord(
                    source,
                    RECORD_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBufSize * 2
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            runCatching { candidate?.release() }
        }
        return null
    }

    override fun stopListening() {
        if (isRecordingFlag.compareAndSet(true, false)) {
            // Let recordingJob exit loop and transcribe captured audio!
            return
        }
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            if (_recognitionState.value.status == SpeechListeningStatus.LISTENING) {
                _recognitionState.value = _recognitionState.value.copy(
                    status = SpeechListeningStatus.IDLE,
                    rmsLevel = 0f
                )
            }
        }
    }

    override fun clearError() {
        _recognitionState.value = _recognitionState.value.copy(
            status = SpeechListeningStatus.IDLE,
            errorMessage = null
        )
    }

    override fun release() {
        isRecordingFlag.set(false)
        recordingJob?.cancel()
        recordingJob = null
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
    }

    private fun startAndroidSpeechRecognizerFallback(
        language: LanguageCapability,
        onResult: (String) -> Unit
    ) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _recognitionState.value = SpeechRecognitionState(
                    status = SpeechListeningStatus.ERROR,
                    errorMessage = language.limitationNoticeNative
                )
                return@post
            }

            runCatching { speechRecognizer?.destroy() }
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _recognitionState.value = SpeechRecognitionState(
                        status = SpeechListeningStatus.LISTENING,
                        partialText = "",
                        errorMessage = null
                    )
                }

                override fun onBeginningOfSpeech() {
                    _recognitionState.value = _recognitionState.value.copy(
                        status = SpeechListeningStatus.LISTENING
                    )
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _recognitionState.value = _recognitionState.value.copy(rmsLevel = normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _recognitionState.value = _recognitionState.value.copy(
                        status = SpeechListeningStatus.PROCESSING,
                        rmsLevel = 0f
                    )
                }

                override fun onError(error: Int) {
                    Log.w(TAG, "Fallback SpeechRecognizer error: $error for ${language.bcp47}")
                    val message = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't hear anything yet. Tap the mic and speak clearly!"
                        else -> language.limitationNoticeNative
                    }
                    _recognitionState.value = SpeechRecognitionState(
                        status = SpeechListeningStatus.ERROR,
                        errorMessage = message
                    )
                }

                override fun onResults(results: Bundle?) {
                    val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        _recognitionState.value = SpeechRecognitionState(
                            status = SpeechListeningStatus.IDLE,
                            finalText = best,
                            partialText = ""
                        )
                        onResult(best)
                    } else {
                        _recognitionState.value = SpeechRecognitionState(
                            status = SpeechListeningStatus.ERROR,
                            errorMessage = "Please speak again a little louder!"
                        )
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) {
                        _recognitionState.value = _recognitionState.value.copy(partialText = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.bcp47)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            runCatching {
                recognizer.startListening(intent)
            }.onFailure { e ->
                Log.e(TAG, "Failed to start fallback SpeechRecognizer", e)
                _recognitionState.value = SpeechRecognitionState(
                    status = SpeechListeningStatus.ERROR,
                    errorMessage = language.limitationNoticeNative
                )
            }
        }
    }

    companion object {
        fun encodePcm16MonoToWav(pcmBytes: ByteArray, sampleRate: Int = RECORD_SAMPLE_RATE): ByteArray {
            val channels = 1
            val bitsPerSample = 16
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = (channels * bitsPerSample / 8).toShort()
            val totalDataLen = pcmBytes.size + 36

            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(totalDataLen)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16) // PCM subchunk size
            header.putShort(1) // AudioFormat = 1 (PCM)
            header.putShort(channels.toShort())
            header.putInt(sampleRate)
            header.putInt(byteRate)
            header.putShort(blockAlign)
            header.putShort(bitsPerSample.toShort())
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(pcmBytes.size)

            val output = ByteArray(44 + pcmBytes.size)
            System.arraycopy(header.array(), 0, output, 0, 44)
            System.arraycopy(pcmBytes, 0, output, 44, pcmBytes.size)
            return output
        }
    }
}

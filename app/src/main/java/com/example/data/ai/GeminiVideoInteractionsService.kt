package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiVideoStudio"
const val VIDEO_INTERACTIONS_MODEL = "gemini-nano-banana-2.1"
private const val FALLBACK_IMAGE_MODEL = "gemini-3.1-flash-lite-image"

enum class VideoAspectRatio(val apiValue: String, val label: String) {
    LANDSCAPE_16_9("16:9", "16:9 Landscape"),
    PORTRAIT_9_16("9:16", "9:16 Portrait")
}

enum class VideoDurationOption(val seconds: Int, val sceneCount: Int, val label: String) {
    SHORT_10S(10, 3, "10 sec"),
    MEDIUM_20S(20, 4, "20 sec"),
    LONG_30S(30, 5, "30 sec")
}

data class AnimatedVideoFrame(
    val bitmap: Bitmap,
    val caption: String
)

data class GeneratedVideoResult(
    val frames: List<AnimatedVideoFrame>,
    val narrationScript: String,
    val aspectRatio: VideoAspectRatio,
    val durationSeconds: Int = 20,
    val modelUsed: String = VIDEO_INTERACTIONS_MODEL
)

/**
 * Keyless AI Video Studio powered by Firebase AI Logic (`Firebase.ai`):
 * - Uses `gemini-3.8-flash` (multimodal when a scanned textbook photo is supplied) to plan
 *   child-friendly sequential storyboards, localized captions, and spoken narration.
 * - Uses `gemini-nano-banana-2.1` (with zero-config baseline and `gemini-3.1-flash-lite-image`
 *   fallback) to synthesize illustrated scenes for the poem or story.
 * - Requires zero client-side API keys (authenticated via Firebase App Check).
 */
@OptIn(PublicPreviewAPI::class)
class GeminiVideoInteractionsService(
    @Suppress("UNUSED_PARAMETER") context: Context
) {

    private val storyboardSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "narrationScript" to Schema.string(description = "Warm 2-4 sentence educational voice-over narration for primary school children"),
                "framePrompts" to Schema.array(
                    items = Schema.string(),
                    description = "Sequential English visual scene prompts matching the requested scene count, showing smooth story or poem progression"
                ),
                "captions" to Schema.array(
                    items = Schema.string(),
                    description = "Short kid-friendly captions in the child's language, one per scene"
                )
            )
        )
    }

    private fun buildStoryboardModel(modelName: String) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = storyboardSchema
            }
        )

    private fun configuredImageModel(aspectRatio: VideoAspectRatio) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = VIDEO_INTERACTIONS_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(
                        if (aspectRatio == VideoAspectRatio.LANDSCAPE_16_9) {
                            AspectRatio.LANDSCAPE_16x9
                        } else {
                            AspectRatio.PORTRAIT_9x16
                        }
                    )
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )

    private fun baselineImageModel(modelName: String = VIDEO_INTERACTIONS_MODEL) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )

    /**
     * Attempts image synthesis using the configured `gemini-nano-banana-2.1` model first,
     * then falls back to the zero-config baseline and `gemini-3.1-flash-lite-image` if needed.
     * Never returns fake/mock images; rethrows real failures for transparent UI reporting.
     */
    private suspend fun synthesizeSceneBitmap(
        scenePrompt: String,
        aspectRatio: VideoAspectRatio
    ): Pair<Bitmap, String> {
        val styledPrompt = "Vibrant Indian children's storybook animated film frame, colorful, warm classroom-safe illustration, no text or watermarks: $scenePrompt"
        val attempts: List<Pair<String, () -> com.google.firebase.ai.GenerativeModel>> = listOf(
            VIDEO_INTERACTIONS_MODEL to { configuredImageModel(aspectRatio) },
            VIDEO_INTERACTIONS_MODEL to { baselineImageModel(VIDEO_INTERACTIONS_MODEL) },
            FALLBACK_IMAGE_MODEL to { baselineImageModel(FALLBACK_IMAGE_MODEL) }
        )

        var lastError: Throwable? = null
        for ((modelName, factory) in attempts) {
            try {
                val imgResp = withTimeout(60_000L) {
                    factory().generateContent(styledPrompt)
                }
                val bmp = imgResp.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
                if (bmp != null) {
                    return bmp to modelName
                }
                lastError = IllegalStateException("Model $modelName returned no image frame.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Image synthesis attempt with $modelName failed: ${e.message}")
                lastError = e
                // If this is a hard billing/quota/App Check error, avoid redundant retries on the same model
                val msg = e.message.orEmpty().lowercase()
                if (msg.contains("billing") || msg.contains("blaze") || msg.contains("app check") || msg.contains("403")) {
                    // Still allow trying the lite model once if primary failed; break if already on fallback
                    if (modelName == FALLBACK_IMAGE_MODEL) break
                }
            }
        }
        throw lastError ?: IllegalStateException("No video frame was returned by Firebase AI Logic.")
    }

    suspend fun generateVideoFromText(
        prompt: String,
        aspectRatio: VideoAspectRatio,
        duration: VideoDurationOption = VideoDurationOption.MEDIUM_20S,
        languageName: String = "",
        classLevel: Int = 3,
        boardName: String = "",
        sourceBitmap: Bitmap? = null,
        onStatusUpdate: (String) -> Unit
    ): Result<GeneratedVideoResult> {
        return try {
            val targetScenes = duration.sceneCount
            val langInstruction = if (languageName.isNotBlank()) {
                "Write narrationScript and captions in warm, natural everyday Class $classLevel $languageName."
            } else {
                "Write narrationScript and captions in clear, simple Class $classLevel language."
            }
            val boardNote = if (boardName.isNotBlank()) " ($boardName)" else ""

            onStatusUpdate("Planning ${duration.seconds}s story video ($targetScenes scenes)...")
            val storyboardPrompt = buildString {
                append("Plan a colorful, safe, child-friendly $targetScenes-scene animated educational short video ")
                append("(total duration: ${duration.seconds} seconds) for an Indian Class $classLevel$boardNote student ")
                append("based on this textbook poem/story/lesson: \"$prompt\". ")
                if (sourceBitmap != null) {
                    append("Use the attached textbook page photo to stay faithful to the exact characters, rhyme, and scenes on the page. ")
                }
                append("Return EXACTLY $targetScenes sequential English visual framePrompts keeping consistent characters and setting while advancing the poem/story step-by-step. ")
                append("Return EXACTLY $targetScenes short captions. ")
                append("$langInstruction Keep narrationScript lively and paced comfortably to fit ${duration.seconds} seconds.")
            }

            val planResp = withTimeout(45_000L) {
                GeminiQuotaResilience.executeWithModelFallback("videoStoryboardPlan") { modelName ->
                    val model = buildStoryboardModel(modelName)
                    if (sourceBitmap != null) {
                        val scaled = scaleBitmapIfNeeded(sourceBitmap)
                        model.generateContent(
                            content {
                                image(scaled)
                                text(storyboardPrompt)
                            }
                        )
                    } else {
                        model.generateContent(storyboardPrompt)
                    }
                }
            }

            val planText = planResp.text?.trim().orEmpty()
            val planJson = if (planText.startsWith("{")) {
                JSONObject(planText)
            } else {
                val start = planText.indexOf('{')
                val end = planText.lastIndexOf('}')
                if (start >= 0 && end > start) JSONObject(planText.substring(start, end + 1))
                else JSONObject()
            }

            val narration = planJson.optString("narrationScript", "").ifBlank { prompt }
            val promptsArray = planJson.optJSONArray("framePrompts")
            val captionsArray = planJson.optJSONArray("captions")

            val scenePrompts = (0 until (promptsArray?.length() ?: 0))
                .mapNotNull { idx -> promptsArray?.optString(idx)?.takeIf { it.isNotBlank() } }
                .take(targetScenes)
                .ifEmpty {
                    (1..targetScenes).map { idx ->
                        "$prompt, lively Indian children's storybook animated scene $idx of $targetScenes"
                    }
                }

            val captions = (0 until (captionsArray?.length() ?: 0))
                .mapNotNull { idx -> captionsArray?.optString(idx)?.takeIf { it.isNotBlank() } }

            val frames = mutableListOf<AnimatedVideoFrame>()
            var lastSceneError: Throwable? = null
            var usedModelName = VIDEO_INTERACTIONS_MODEL

            scenePrompts.forEachIndexed { index, scenePrompt ->
                onStatusUpdate("Drawing scene ${index + 1} of ${scenePrompts.size} for your ${duration.seconds}s video...")
                try {
                    val (bmp, modelUsed) = synthesizeSceneBitmap(scenePrompt, aspectRatio)
                    usedModelName = modelUsed
                    frames.add(
                        AnimatedVideoFrame(
                            bitmap = bmp,
                            caption = captions.getOrNull(index).orEmpty().ifBlank { "Scene ${index + 1}" }
                        )
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Scene ${index + 1} generation failed", e)
                    lastSceneError = e
                    // If the very first scene fails due to billing/quota/permission, stop early instead of waiting on remaining scenes
                    val msg = e.message.orEmpty().lowercase()
                    if (frames.isEmpty() && (msg.contains("quota") || msg.contains("billing") || msg.contains("blaze") || msg.contains("429") || msg.contains("403"))) {
                        return Result.failure(formatActionableVideoError(e))
                    }
                }
            }

            if (frames.isEmpty()) {
                return Result.failure(
                    formatActionableVideoError(
                        lastSceneError ?: IllegalStateException("No video scenes were generated by Firebase AI Logic.")
                    )
                )
            }

            Result.success(
                GeneratedVideoResult(
                    frames = frames,
                    narrationScript = narration,
                    aspectRatio = aspectRatio,
                    durationSeconds = duration.seconds,
                    modelUsed = usedModelName
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Text-to-video timed out", e)
            Result.failure(IllegalStateException("Video creation timed out. Please try the 10 sec option or tap Try Again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Text-to-video generation failed", e)
            Result.failure(formatActionableVideoError(e))
        }
    }

    suspend fun animateImageToVideo(
        sourceBitmap: Bitmap,
        motionPrompt: String,
        aspectRatio: VideoAspectRatio,
        onStatusUpdate: (String) -> Unit
    ): Result<GeneratedVideoResult> {
        val cleanMotion = motionPrompt.trim()
            .ifBlank { "Gently bring this image to life with warm sunlight and lively natural motion." }

        return try {
            val scaledSource = scaleBitmapIfNeeded(sourceBitmap)
            val imgModel = configuredImageModel(aspectRatio)
            val frames = mutableListOf<AnimatedVideoFrame>()

            // Frame 1: original uploaded photo as starting frame
            frames.add(AnimatedVideoFrame(bitmap = scaledSource, caption = "Starting Scene"))

            val motionSteps = listOf(
                "Create the next smooth animation frame continuing directly from this image: $cleanMotion. Keep the exact same subject and style while showing natural mid-action movement.",
                "Create the joyful closing animation frame continuing directly from this image: $cleanMotion. Show completed gentle motion and vibrant lighting while preserving the same subject."
            )

            motionSteps.forEachIndexed { idx, stepPrompt ->
                onStatusUpdate("Animating frame ${idx + 2} of 3 (${aspectRatio.apiValue})...")
                try {
                    val resp = withTimeout(60_000L) {
                        imgModel.generateContent(
                            content {
                                image(frames.last().bitmap)
                                text(stepPrompt)
                            }
                        )
                    }
                    val bmp = resp.candidates.firstOrNull()
                        ?.content?.parts?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()?.image
                    if (bmp != null) {
                        frames.add(
                            AnimatedVideoFrame(
                                bitmap = bmp,
                                caption = if (idx == 0) "In Motion" else "Lively Finale"
                            )
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Animation frame ${idx + 2} failed: ${e.message}")
                    if (frames.size < 2) throw e
                }
            }

            if (frames.size < 2) {
                return Result.failure(
                    IllegalStateException("Could not generate animated continuation frames for this photo. Please try again.")
                )
            }

            Result.success(
                GeneratedVideoResult(
                    frames = frames,
                    narrationScript = cleanMotion,
                    aspectRatio = aspectRatio,
                    modelUsed = VIDEO_INTERACTIONS_MODEL
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image animation timed out", e)
            Result.failure(IllegalStateException("Photo animation timed out. Please try again!"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image animation failed", e)
            Result.failure(formatActionableVideoError(e))
        }
    }

    private fun formatActionableVideoError(err: Throwable): IllegalStateException {
        val raw = err.localizedMessage ?: err.message ?: "Unknown AI video error"
        val lower = raw.lowercase()
        val friendly = when {
            lower.contains("billing") || lower.contains("blaze") ->
                "AI image/video generation requires the Firebase Blaze (pay-as-you-go) plan on your Firebase project. ($raw)"
            lower.contains("quota") || lower.contains("429") || lower.contains("resource_exhausted") ->
                "Daily AI image/video quota reached on your Firebase project. Upgrade to Blaze or try again after quota reset. ($raw)"
            lower.contains("app check") || lower.contains("403") ->
                "Firebase App Check rejected the AI video request. Please ensure you are running a verified build. ($raw)"
            lower.contains("timeout") ->
                "AI video creation took too long. Try the 10 sec video option on a stable connection."
            else ->
                "Could not create the AI video right now: $raw"
        }
        return IllegalStateException(friendly, err)
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap): Bitmap {
        val maxDim = 1024
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * scale).toInt().coerceAtLeast(1),
            (h * scale).toInt().coerceAtLeast(1),
            true
        )
    }
}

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
 * - Uses `gemini-3.8-flash` to plan child-friendly 3-scene motion storyboards & narration.
 * - Uses `gemini-nano-banana-2.1` to synthesize high-quality 16:9 or 9:16 visual frames
 *   from text prompts OR animate a user-uploaded photo into sequential motion frames.
 * - Requires zero client-side API keys (authenticated via Firebase App Check).
 */
@OptIn(PublicPreviewAPI::class)
class GeminiVideoInteractionsService(
    @Suppress("UNUSED_PARAMETER") context: Context
) {

    private val storyboardSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "narrationScript" to Schema.string(description = "Warm 2-3 sentence educational narration for children"),
                "framePrompts" to Schema.array(
                    items = Schema.string(),
                    description = "Exactly 3 sequential visual motion scene prompts showing smooth progression"
                ),
                "captions" to Schema.array(
                    items = Schema.string(),
                    description = "Exactly 3 short kid-friendly captions, one per scene"
                )
            )
        )
    }

    private val storyboardModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = storyboardSchema
            }
        )
    }

    private fun imageModelFor(aspectRatio: VideoAspectRatio) =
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

    suspend fun generateVideoFromText(
        prompt: String,
        aspectRatio: VideoAspectRatio,
        duration: VideoDurationOption = VideoDurationOption.MEDIUM_20S,
        languageName: String = "",
        classLevel: Int = 3,
        boardName: String = "",
        onStatusUpdate: (String) -> Unit
    ): Result<GeneratedVideoResult> {
        return try {
            val targetScenes = duration.sceneCount
            val langInstruction = if (languageName.isNotBlank()) {
                "Write narrationScript and captions in natural everyday Class $classLevel $languageName."
            } else {
                "Write narrationScript and captions in clear, simple Class $classLevel language."
            }
            val boardNote = if (boardName.isNotBlank()) " ($boardName)" else ""

            onStatusUpdate("Planning ${duration.seconds}s animated video ($targetScenes scenes)...")
            val planResp = withTimeout(45_000L) {
                storyboardModel.generateContent(
                    "Plan a colorful, safe, child-friendly $targetScenes-scene animated educational video " +
                        "(total duration: ${duration.seconds} seconds) for an Indian Class $classLevel$boardNote student about: \"$prompt\". " +
                        "Return EXACTLY $targetScenes sequential English visual framePrompts keeping consistent characters and setting while advancing the poem/story step-by-step. " +
                        "$langInstruction Keep narrationScript paced comfortably to fit ${duration.seconds} seconds."
                )
            }
            val planJson = JSONObject(planResp.text ?: throw IllegalStateException("Empty storyboard response."))
            val narration = planJson.optString("narrationScript", prompt)
            val promptsArray = planJson.optJSONArray("framePrompts")
            val captionsArray = planJson.optJSONArray("captions")

            val scenePrompts = (0 until (promptsArray?.length() ?: 0))
                .map { promptsArray!!.getString(it) }
                .take(targetScenes)
                .ifEmpty {
                    (1..targetScenes).map { idx ->
                        "$prompt, lively children's storybook animated scene $idx of $targetScenes"
                    }
                }

            val captions = (0 until (captionsArray?.length() ?: 0))
                .map { captionsArray!!.getString(it) }

            val imgModel = imageModelFor(aspectRatio)
            val frames = mutableListOf<AnimatedVideoFrame>()

            scenePrompts.forEachIndexed { index, scenePrompt ->
                onStatusUpdate("Creating ${duration.seconds}s AI video: scene ${index + 1} of ${scenePrompts.size}...")
                val imgResp = withTimeout(60_000L) {
                    imgModel.generateContent(
                        "Vibrant Indian children's storybook animated film frame, bright warm lighting, no text watermark: $scenePrompt"
                    )
                }
                val bmp = imgResp.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
                if (bmp != null) {
                    frames.add(
                        AnimatedVideoFrame(
                            bitmap = bmp,
                            caption = captions.getOrNull(index).orEmpty().ifBlank { "Scene ${index + 1}" }
                        )
                    )
                }
            }

            if (frames.isEmpty()) {
                return Result.failure(IllegalStateException("No video frames were generated by Firebase AI Logic."))
            }

            Result.success(
                GeneratedVideoResult(
                    frames = frames,
                    narrationScript = narration,
                    aspectRatio = aspectRatio,
                    durationSeconds = duration.seconds,
                    modelUsed = VIDEO_INTERACTIONS_MODEL
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Text-to-video timed out", e)
            Result.failure(IllegalStateException("Video generation timed out. Please try a shorter scene!"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Text-to-video generation failed", e)
            Result.failure(e)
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
            val imgModel = imageModelFor(aspectRatio)
            val frames = mutableListOf<AnimatedVideoFrame>()

            // Frame 1: original uploaded photo as starting frame
            frames.add(AnimatedVideoFrame(bitmap = scaledSource, caption = "Starting Scene"))

            val motionSteps = listOf(
                "Create the next smooth animation frame continuing directly from this image: $cleanMotion. Keep the exact same subject and style while showing natural mid-action movement.",
                "Create the joyful closing animation frame continuing directly from this image: $cleanMotion. Show completed gentle motion and vibrant lighting while preserving the same subject."
            )

            motionSteps.forEachIndexed { idx, stepPrompt ->
                onStatusUpdate("Animating frame ${idx + 2} of 3 (${aspectRatio.apiValue})...")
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
            Result.failure(e)
        }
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

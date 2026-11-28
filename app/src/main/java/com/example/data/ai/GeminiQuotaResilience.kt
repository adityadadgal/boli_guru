package com.example.data.ai

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "GeminiQuotaResilience"

/**
 * Central quota-resilience & automatic model-failover coordinator for Firebase AI Logic.
 *
 * Firebase AI Logic enforces free-tier rate/daily quotas per model:
 * - `gemini-3.5-flash-lite`: High-volume free-tier workhorse (fastest, highest RPD/RPM, no billing required).
 * - `gemini-3.8-flash`: General-purpose Flash model (separate free-tier quota pool, no billing required).
 *
 * When any model returns a 429 / RESOURCE_EXHAUSTED / quota error, it is placed into a temporary
 * cooldown window and requests automatically fail over to the next healthy model in the pool.
 */
object GeminiQuotaResilience {

    const val HIGH_VOLUME_MODEL = "gemini-3.5-flash-lite"
    const val STANDARD_FLASH_MODEL = "gemini-3.8-flash"

    private const val MODEL_QUOTA_COOLDOWN_MS = 15 * 60 * 1000L // 15 minutes
    private const val CLOUD_TTS_COOLDOWN_MS = 30 * 60 * 1000L   // 30 minutes
    private const val LIVE_MODEL_COOLDOWN_MS = 30 * 60 * 1000L  // 30 minutes

    private val modelCooldownUntilMs = ConcurrentHashMap<String, Long>()
    @Volatile
    private var cloudTtsCooldownUntilMs: Long = 0L
    @Volatile
    private var liveModelCooldownUntilMs: Long = 0L

    fun isQuotaOrRateLimitError(error: Throwable): Boolean {
        var cursor: Throwable? = error
        var depth = 0
        while (cursor != null && depth < 6) {
            val msg = (cursor.message ?: "").lowercase()
            val cls = cursor.javaClass.simpleName.lowercase()
            if (
                msg.contains("quota") ||
                msg.contains("resource_exhausted") ||
                msg.contains("429") ||
                msg.contains("rate limit") ||
                msg.contains("too many requests") ||
                msg.contains("limit exceeded") ||
                msg.contains("daily limit") ||
                cls.contains("quota")
            ) {
                return true
            }
            cursor = cursor.cause
            depth++
        }
        return false
    }

    fun isTransientOrFallbackWorthyError(error: Throwable): Boolean {
        if (isQuotaOrRateLimitError(error)) return true
        val msg = (error.message ?: "").lowercase()
        return msg.contains("overloaded") ||
            msg.contains("unavailable") ||
            msg.contains("503") ||
            msg.contains("not found") ||
            msg.contains("404") ||
            msg.contains("not supported")
    }

    fun markModelQuotaExhausted(modelName: String, cooldownMs: Long = MODEL_QUOTA_COOLDOWN_MS) {
        modelCooldownUntilMs[modelName] = System.currentTimeMillis() + cooldownMs
        runCatching { Log.w(TAG, "Model $modelName hit quota/rate limit — cooling down for ${cooldownMs / 60000}m") }
    }

    fun isModelCoolingDown(modelName: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = modelCooldownUntilMs[modelName] ?: return false
        return nowMs < until
    }

    fun markCloudTtsExhausted() {
        cloudTtsCooldownUntilMs = System.currentTimeMillis() + CLOUD_TTS_COOLDOWN_MS
        runCatching { Log.w(TAG, "Cloud Gemini TTS hit quota — using zero-quota Android Device Voice for 30m") }
    }

    fun isCloudTtsCoolingDown(nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs < cloudTtsCooldownUntilMs

    fun markLiveModelExhausted() {
        liveModelCooldownUntilMs = System.currentTimeMillis() + LIVE_MODEL_COOLDOWN_MS
        runCatching { Log.w(TAG, "Gemini Live model hit quota — using low-quota text/voice mode for 30m") }
    }

    fun isLiveModelCoolingDown(nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs < liveModelCooldownUntilMs

    fun resetCooldownsForTesting() {
        modelCooldownUntilMs.clear()
        cloudTtsCooldownUntilMs = 0L
        liveModelCooldownUntilMs = 0L
    }

    /**
     * Returns candidate models ordered with healthy (non-cooling-down) models first.
     * Defaults to `gemini-3.5-flash-lite` first for maximum free-tier daily capacity,
     * falling back automatically to `gemini-3.8-flash` (and vice versa).
     */
    fun orderedCandidateModels(
        preferFlashFirst: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): List<String> {
        val base = if (preferFlashFirst) {
            listOf(STANDARD_FLASH_MODEL, HIGH_VOLUME_MODEL)
        } else {
            listOf(HIGH_VOLUME_MODEL, STANDARD_FLASH_MODEL)
        }
        val healthy = base.filterNot { isModelCoolingDown(it, nowMs) }
        val cooling = base.filter { isModelCoolingDown(it, nowMs) }
        return (healthy + cooling).distinct()
    }

    /**
     * Executes a Firebase AI Logic call across the model pool (`gemini-3.5-flash-lite` <-> `gemini-3.8-flash`),
     * seamlessly failing over if one model hits its per-model rate or daily quota.
     */
    suspend fun <T> executeWithModelFallback(
        operationName: String,
        preferFlashFirst: Boolean = false,
        block: suspend (modelName: String) -> T
    ): T {
        val candidates = orderedCandidateModels(preferFlashFirst = preferFlashFirst)
        var lastError: Exception? = null

        for ((index, modelName) in candidates.withIndex()) {
            try {
                return block(modelName)
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "$operationName timed out on $modelName", e)
                lastError = e
                if (index == candidates.lastIndex) throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (isQuotaOrRateLimitError(e)) {
                    markModelQuotaExhausted(modelName)
                }
                if (index < candidates.lastIndex && isTransientOrFallbackWorthyError(e)) {
                    Log.w(TAG, "$operationName failed on $modelName (${e.message}); switching to fallback model")
                    continue
                }
                throw formatUserFriendlyException(e)
            }
        }
        throw formatUserFriendlyException(lastError ?: IllegalStateException("No AI models available"))
    }

    fun formatUserFriendlyException(error: Exception): Exception {
        if (isQuotaOrRateLimitError(error)) {
            return Exception(
                "Today's free AI limit on your Firebase project is currently full. " +
                    "Offline textbooks, saved lessons, and device voice still work — or wait a bit / enable Blaze billing in Firebase Console for higher limits."
            )
        }
        return error
    }
}

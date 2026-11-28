package com.example.data.ai

import android.util.Log
import com.example.core.LanguageCapability
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiChatService"
private const val FALLBACK_MODEL = "gemini-3.8-flash"

enum class ChatbotRole(
    val title: String,
    val subtitle: String,
    val defaultModel: String,
    val modelTag: String,
    val systemRolePrompt: String
) {
    GENERAL_TUTOR(
        title = "Friendly Tutor",
        subtitle = "General everyday school help",
        defaultModel = "gemini-4-hydrogen",
        modelTag = "gemini-4-hydrogen",
        systemRolePrompt = "You are Boli-Guru's Friendly General Tutor for Indian primary school children (Classes 1-5). Explain school topics clearly using warm, simple Indian everyday examples (chapati, mangoes, monsoon rain, school bus, family). Keep answers concise, encouraging, and easy to read aloud."
    ),
    DEEP_REASONING(
        title = "Deep Reasoning Coach",
        subtitle = "Step-by-step math & logic",
        defaultModel = "gemini-4-carbon",
        modelTag = "gemini-4-carbon",
        systemRolePrompt = "You are Boli-Guru's Deep Reasoning Coach specializing in math puzzles, logic riddles, word problems, and 'why' questions for Indian Classes 1-5. Break down every problem into numbered, crystal-clear logical steps and check understanding gently."
    ),
    COMPLEX_INTERACTIVE(
        title = "Interactive Explorer",
        subtitle = "Hands-on science & projects",
        defaultModel = "gemini-4-neon",
        modelTag = "gemini-4-neon",
        systemRolePrompt = "You are Boli-Guru's Interactive Science & Creativity Explorer. Guide children through fun roleplay adventures, safe home science activities, and interactive 'choose what happens next' learning journeys tailored to Indian primary school curricula."
    ),
    FAST_HELPER(
        title = "Quick Flash Helper",
        subtitle = "Instant meanings & quick facts",
        defaultModel = "gemini-3.1-flash-lite",
        modelTag = "gemini-3.1-flash-lite",
        systemRolePrompt = "You are Boli-Guru's Quick Flash Helper. Give ultra-fast, accurate, bite-sized answers (2-4 short sentences) for spellings, word meanings, multiplication tables, capitals, and rapid revision questions."
    )
}

data class GeminiChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val modelUsed: String = "",
    val isStreaming: Boolean = false
)

sealed interface ChatStreamEvent {
    data class Chunk(val accumulatedText: String, val modelUsed: String) : ChatStreamEvent
    data class Completed(val finalText: String, val modelUsed: String) : ChatStreamEvent
    data class Error(val message: String) : ChatStreamEvent
}

/**
 * Multi-turn streaming Gemini chatbot powered by Firebase AI Logic (`Firebase.ai`).
 * Maintains full conversation history and applies role-specific system instructions.
 */
class GeminiChatService {

    fun sendMessageStreaming(
        role: ChatbotRole,
        selectedModel: String,
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        history: List<GeminiChatMessage>,
        userMessage: String
    ): Flow<ChatStreamEvent> = flow {
        val systemInstructionText = buildString {
            append(role.systemRolePrompt)
            append("\n\nSTUDENT CONTEXT:\n")
            append("- Student Name: $childName (Class $classLevel, Indian primary school)\n")
            append("- Respond in ${language.englishName} (${language.nativeName}) using natural native script unless the child explicitly asks for another language.\n")
            append("- Maintain strict child safety, warmth, and patience at all times.\n")
        }

        val chatHistory = history
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .takeLast(20)
            .map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val candidateModels = (
            listOf(selectedModel) +
                GeminiQuotaResilience.orderedCandidateModels(preferFlashFirst = false) +
                listOf(FALLBACK_MODEL)
            ).distinct()
        var lastError: Exception? = null

        for (modelName in candidateModels) {
            val accumulated = StringBuilder()
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelName,
                    systemInstruction = content { text(systemInstructionText) }
                )
                val chat = model.startChat(history = chatHistory)
                withTimeout(60_000L) {
                    chat.sendMessageStream(userMessage).collect { chunk ->
                        val delta = chunk.text.orEmpty()
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                            emit(ChatStreamEvent.Chunk(accumulated.toString(), modelName))
                        }
                    }
                }
                val finalAnswer = accumulated.toString().trim()
                if (finalAnswer.isNotEmpty()) {
                    emit(ChatStreamEvent.Completed(finalAnswer, modelName))
                    return@flow
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out on $modelName", e)
                emit(ChatStreamEvent.Error("Boli-Guru took too long to reply. Please try again!"))
                return@flow
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Chat model $modelName failed (${e.message}); trying fallback if available", e)
                lastError = e
                // If partial chunks were already streamed, stop rather than duplicating output
                if (accumulated.isNotEmpty()) {
                    emit(ChatStreamEvent.Completed(accumulated.toString().trim(), modelName))
                    return@flow
                }
            }
        }

        emit(
            ChatStreamEvent.Error(
                lastError?.localizedMessage ?: "Could not reach Boli-Guru Chat right now. Check your internet and try again."
            )
        )
    }
}

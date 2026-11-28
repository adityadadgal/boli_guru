package com.example.data.firestore

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LearningMode {
    WHAT_I_LEARNED,
    LIVE_VOICE,
    TEXTBOOK,
    HOMEWORK,
    STORY,
    QUIZ;

    companion object {
        fun fromRaw(raw: String?): LearningMode =
            entries.firstOrNull { it.name == raw } ?: WHAT_I_LEARNED
    }
}

enum class QuizDifficulty {
    EASY,
    MEDIUM,
    CHALLENGING;

    companion object {
        fun fromRaw(raw: String?): QuizDifficulty =
            entries.firstOrNull { it.name == raw } ?: EASY
    }
}

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val childName: String = "",
    val classLevel: Int = 3,
    val educationBoard: String = "CBSE",
    val preferredLanguageCode: String = "hi",
    val parentLanguageCode: String = "hi",
    val parentPinHash: String = "",
    val guardianConsentGiven: Boolean = false,
    val totalSessions: Int = 0,
    val totalStars: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LearningSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = LearningMode.WHAT_I_LEARNED.name,
    val subject: String = "General",
    val topic: String = "",
    val languageCode: String = "hi",
    val summary: String = "",
    val scorePercent: Int = 0,
    val conceptsUnderstood: List<String> = emptyList(),
    val conceptsToRevise: List<String> = emptyList(),
    val messageCount: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "General",
    val topic: String = "",
    val difficulty: String = QuizDifficulty.EASY.name,
    val languageCode: String = "hi",
    val totalQuestions: Int = 3,
    val correctCount: Int = 0,
    val partialCount: Int = 0,
    val incorrectCount: Int = 0,
    val scorePercent: Int = 0,
    val conceptsUnderstood: List<String> = emptyList(),
    val conceptsToRevise: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedLesson(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "General",
    val topic: String = "",
    val classLevel: Int = 3,
    val languageCode: String = "hi",
    val explanation: String = "",
    val storyText: String = "",
    val exampleText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

package com.example.data.firestore

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BoliGuruFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Signed-in user changed; refusing cross-user write." }
        }
        return uid
    }

    fun observeStudentProfile(userId: String): Flow<StudentProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StudentProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeLearningSessions(userId: String): Flow<List<LearningSession>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/learning_sessions"
        emitAll(
            db.collection("users").document(uid)
                .collection("learning_sessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LearningSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeQuizAttempts(userId: String): Flow<List<QuizAttempt>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/quiz_attempts"
        emitAll(
            db.collection("users").document(uid)
                .collection("quiz_attempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        QuizAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSavedLessons(userId: String): Flow<List<SavedLesson>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/saved_lessons"
        emitAll(
            db.collection("users").document(uid)
                .collection("saved_lessons")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedLesson::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createStudentProfile(
        userId: String,
        childName: String,
        classLevel: Int,
        educationBoard: String = "CBSE",
        preferredLanguageCode: String,
        parentLanguageCode: String,
        parentPinHash: String,
        guardianConsentGiven: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = childName.trim().take(50).ifBlank { "Student" }
            val safeClass = classLevel.coerceIn(1, 5)
            val safeBoard = educationBoard.trim().take(80).ifBlank { "CBSE" }
            val safeLang = preferredLanguageCode.trim().take(10).ifBlank { "hi" }
            val safeParentLang = parentLanguageCode.trim().take(10).ifBlank { safeLang }
            require(parentPinHash.length in 4..64) { "Invalid PIN hash length" }

            val payload = mapOf(
                "userId" to uid,
                "childName" to safeName,
                "classLevel" to safeClass,
                "educationBoard" to safeBoard,
                "preferredLanguageCode" to safeLang,
                "parentLanguageCode" to safeParentLang,
                "parentPinHash" to parentPinHash,
                "guardianConsentGiven" to guardianConsentGiven,
                "totalSessions" to 0,
                "totalStars" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLanguagePreference(
        userId: String,
        preferredLanguageCode: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeLang = preferredLanguageCode.trim().take(10).ifBlank { "hi" }
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredLanguageCode" to safeLang,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateParentLanguagePreference(
        userId: String,
        parentLanguageCode: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeLang = parentLanguageCode.trim().take(10).ifBlank { "hi" }
            db.collection("users").document(uid).update(
                mapOf(
                    "parentLanguageCode" to safeLang,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEducationBoard(
        userId: String,
        educationBoard: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeBoard = educationBoard.trim().take(80).ifBlank { "CBSE" }
            db.collection("users").document(uid).update(
                mapOf(
                    "educationBoard" to safeBoard,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudentClassAndName(
        userId: String,
        childName: String,
        classLevel: Int
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = childName.trim().take(50).ifBlank { "Student" }
            val safeClass = classLevel.coerceIn(1, 5)
            db.collection("users").document(uid).update(
                mapOf(
                    "childName" to safeName,
                    "classLevel" to safeClass,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudentProfileFromParent(
        userId: String,
        childName: String,
        classLevel: Int,
        educationBoard: String,
        preferredLanguageCode: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = childName.trim().take(50).ifBlank { "Student" }
            val safeClass = classLevel.coerceIn(1, 5)
            val safeBoard = educationBoard.trim().take(80).ifBlank { "CBSE" }
            val safeLang = preferredLanguageCode.trim().take(10).ifBlank { "hi" }
            db.collection("users").document(uid).update(
                mapOf(
                    "childName" to safeName,
                    "classLevel" to safeClass,
                    "educationBoard" to safeBoard,
                    "preferredLanguageCode" to safeLang,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveLearningSession(
        userId: String,
        mode: LearningMode,
        subject: String,
        topic: String,
        languageCode: String,
        summary: String,
        scorePercent: Int,
        conceptsUnderstood: List<String>,
        conceptsToRevise: List<String>,
        messageCount: Int,
        starsEarned: Int = 5
    ): Result<String> {
        var docPath = "users/$userId/learning_sessions"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("learning_sessions").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "mode" to mode.name,
                "subject" to subject.trim().take(60).ifBlank { "General" },
                "topic" to topic.trim().take(120).ifBlank { "School Revision" },
                "languageCode" to languageCode.trim().take(10).ifBlank { "hi" },
                "summary" to summary.trim().take(1500),
                "scorePercent" to scorePercent.coerceIn(0, 100),
                "conceptsUnderstood" to conceptsUnderstood.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(20),
                "conceptsToRevise" to conceptsToRevise.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(20),
                "messageCount" to messageCount.coerceIn(0, 500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            // Increment totalSessions and totalStars safely
            db.collection("users").document(uid).update(
                mapOf(
                    "totalSessions" to FieldValue.increment(1L),
                    "totalStars" to FieldValue.increment(starsEarned.coerceIn(1, 50).toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveQuizAttempt(
        userId: String,
        subject: String,
        topic: String,
        difficulty: QuizDifficulty,
        languageCode: String,
        totalQuestions: Int,
        correctCount: Int,
        partialCount: Int,
        incorrectCount: Int,
        scorePercent: Int,
        conceptsUnderstood: List<String>,
        conceptsToRevise: List<String>
    ): Result<String> {
        var docPath = "users/$userId/quiz_attempts"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("quiz_attempts").document()
            docPath = docRef.path

            val safeTotal = totalQuestions.coerceIn(1, 50)
            val payload = mapOf(
                "userId" to uid,
                "subject" to subject.trim().take(60).ifBlank { "General" },
                "topic" to topic.trim().take(120).ifBlank { "Oral Quiz" },
                "difficulty" to difficulty.name,
                "languageCode" to languageCode.trim().take(10).ifBlank { "hi" },
                "totalQuestions" to safeTotal,
                "correctCount" to correctCount.coerceIn(0, 50),
                "partialCount" to partialCount.coerceIn(0, 50),
                "incorrectCount" to incorrectCount.coerceIn(0, 50),
                "scorePercent" to scorePercent.coerceIn(0, 100),
                "conceptsUnderstood" to conceptsUnderstood.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(20),
                "conceptsToRevise" to conceptsToRevise.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(20),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            val stars = (correctCount * 3 + partialCount).coerceIn(2, 30)
            db.collection("users").document(uid).update(
                mapOf(
                    "totalSessions" to FieldValue.increment(1L),
                    "totalStars" to FieldValue.increment(stars.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveLesson(
        userId: String,
        title: String,
        subject: String,
        topic: String,
        classLevel: Int,
        languageCode: String,
        explanation: String,
        storyText: String,
        exampleText: String
    ): Result<String> {
        var docPath = "users/$userId/saved_lessons"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("saved_lessons").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(140).ifBlank { topic.trim().take(140).ifBlank { "Lesson" } },
                "subject" to subject.trim().take(60).ifBlank { "General" },
                "topic" to topic.trim().take(120).ifBlank { "Lesson" },
                "classLevel" to classLevel.coerceIn(1, 5),
                "languageCode" to languageCode.trim().take(10).ifBlank { "hi" },
                "explanation" to explanation.trim().take(3000).ifBlank { "Saved lesson explanation." },
                "storyText" to storyText.trim().take(4000),
                "exampleText" to exampleText.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Child privacy data deletion: deletes subcollections and user profile document.
     */
    suspend fun deleteAllChildData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)
            val subcollections = listOf("learning_sessions", "quiz_attempts", "saved_lessons")
            for (sub in subcollections) {
                val snap = userDoc.collection(sub).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            userDoc.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

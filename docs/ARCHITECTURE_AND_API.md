# Boli-Guru Architecture, Data Schema & Privacy Design

## 1. Firestore Schema (`firebase-blueprint.json`)
All child data is strictly isolated under `/users/{userId}` where `userId == request.auth.uid`:

- `/users/{userId}` (`StudentProfile`)
  - `childName`, `classLevel` (1–5), `preferredLanguageCode`, `parentLanguageCode`
  - `parentPinHash` (SHA-256 hex digest of 4-digit Parent Mode PIN)
  - `guardianConsentGiven` (Boolean), `guardianConsentAt` (server timestamp)
  - `totalStars`, `totalSessions`, `createdAt`, `updatedAt`
- `/users/{userId}/learning_sessions/{sessionId}` (`LearningSession`)
  - `mode` (`WHAT_I_LEARNED`, `LIVE_VOICE`, `TEXTBOOK`, `HOMEWORK`, `STORY`, `QUIZ`)
  - `subject`, `topic`, `languageCode`, `summary`, `scorePercent`
  - `conceptsUnderstood[]`, `conceptsToRevise[]`, `messageCount`, `createdAt`
- `/users/{userId}/quiz_attempts/{attemptId}` (`QuizAttempt`)
  - `subject`, `topic`, `difficulty` (`EASY`, `MEDIUM`, `CHALLENGING`), `languageCode`
  - `totalQuestions`, `correctCount`, `partialCount`, `incorrectCount`, `scorePercent`
  - `conceptsUnderstood[]`, `conceptsToRevise[]`, `createdAt`
- `/users/{userId}/saved_lessons/{lessonId}` (`SavedLesson`)
  - `title`, `subject`, `topic`, `classLevel`, `languageCode`
  - `explanation`, `storyText`, `exampleText`, `createdAt`

## 2. Offline Room Cache (`OfflineDatabase.kt`)
- `cached_lessons`: Built-in Classes 1–5 Indian curriculum seeds + child's scanned textbook & generated story lessons for offline study.
- `pending_sync_sessions`: Offline revision sessions queued locally and automatically pushed to Firestore when `ConnectivityMonitor` detects internet restoration.

## 3. Child Privacy & Safety (DPDP-Aligned)
- Guardian Google Sign-In required before accessing cloud features; no public child profiles or leaderboards.
- Verifiable guardian consent checkbox recorded before profile creation.
- Raw voice audio streams are never permanently saved in Firestore or local storage.
- Full cloud + local child data deletion available inside PIN-protected Parent Mode.
- Zero broad storage permissions: photo selection uses Android Photo Picker (`ActivityResultContracts.PickVisualMedia`).

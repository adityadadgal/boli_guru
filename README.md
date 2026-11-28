# Boli-Guru — Voice-First Multilingual AI Teacher for Indian Children (Classes 1–5)

**Tagline:** *Your Personal Teacher. Just Speak and Learn.*

Boli-Guru is an Android learning companion (Kotlin + Jetpack Compose + Material 3) built for children aged 6–11 across India, paired with a zero-key Docker web preview on port `3000`. The Android app is powered by **Firebase AI Logic**, **Firebase Firestore**, **Jetpack Credential Manager (Google Sign-In)**, and an **offline Room curriculum cache**.

## Quick Start with Docker (One Command, No API Keys Required)
```bash
docker compose up
```
Open **http://localhost:3000** in your browser.
- Starts cleanly **without a `.env` file** and **without any secret keys**.
- Shows the full Boli-Guru interactive interface (Talk Live, Textbook Photo & Voice-Over, Audio-Visual 4-Option Quiz, and Parent Mode with Edit Data across all 36 Indian School Boards).
- If `GEMINI_API_KEY` is not configured, the app displays a clear **"API key not set"** notice and runs in interactive preview mode. Copy `.env.example` to `.env` to optionally enable live cloud Gemini responses in the web preview.

Optional Docker profiles:
- Android APK build & unit tests: `docker compose --profile build run --rm android-build`
- Firestore Emulator & rules tests: `docker compose --profile test run --rm firestore-rules-test`

## Key Features
1. **22 Scheduled Indian Languages + English (23 total)** in native script with capability status badges (UI, STT, TTS, AI), voice-triggered language switching, and native limitation notices.
2. **"What Did You Learn Today?" (Daily Voice Revision)** — Warm greeting, conversational oral revision, Indian everyday examples, adaptive follow-ups, and session summary tracking.
3. **Live Voice Teacher (`gemini-3.8-live`)** — Real-time bidirectional voice tutoring via the Firebase AI Logic Live API.
4. **Camera-Based Textbook Learning (`gemini-3.8-flash`)** — CameraX live capture and zero-permission Android Photo Picker (`PickVisualMedia`), image rotation, multimodal explanation, story mode, and interactive voice quiz with honest unreadability guidance.
5. **Homework Solver ("Ask Boli-Guru")** — Voice, text, or photo questions answered step-by-step with given information, method, everyday example, final answer, and a similar practice question.
6. **Learn Through Stories (`gemini-3.8-flash` + `gemini-3.8-flash-tts`)** — Relatable Indian curriculum stories narrated aloud with quick modifiers ("Tell another story", "Make it shorter", "Read again") and comprehension checks.
7. **Adaptive Voice Quiz** — Easy, Medium, and Challenging oral quizzes with semantic concept evaluation and progress summary.
8. **My Learning Progress & Offline Support** — Cloud-synced history in Firestore plus pre-seeded Classes 1–5 Room offline lessons and automatic pending-session sync when connectivity returns.
9. **Parent Mode** — 4-digit SHA-256 PIN gate, parent language picker, weekly AI study report + audio narration (`gemini-3.8-flash-tts`), guardian consent status, one-tap child data deletion, and Google Sign-Out.

## Architecture & Models
- **UI**: Jetpack Compose + Material 3 (`BoliGuruTheme`, Baloo 2 + Nunito bundled fonts, adaptive width constraints, edge-to-edge).
- **State**: MVVM (`BoliGuruViewModel` + `StateFlow` + `collectAsStateWithLifecycle`).
- **AI Stack (Firebase AI Logic — no client-side API key required)**:
  - Structured tutoring, multimodal textbook OCR, homework, stories, quizzes, parent reports: `gemini-3.8-flash`
  - Natural multilingual voice narration (TTS): `gemini-3.8-flash-tts` (with offline Android `TextToSpeech` fallback)
  - Real-time live voice tutoring: `gemini-3.8-live`
- **Cloud Persistence & Auth**: Firebase Firestore (custom database ID in `res/values/firebase_applet_config.xml`) secured by owner-scoped `firestore.rules` + Google Sign-In via Jetpack Credential Manager + Firebase App Check.
- **Offline Cache**: Room (`BoliGuruDatabase`) storing built-in and saved lessons plus pending sync sessions.
- **Provider Abstraction**: Clean interfaces (`AIModelProvider`, `ImageUnderstandingProvider`, `TextToSpeechProvider`, `SpeechRecognitionProvider`, plus optional `BhashiniPipelineService` contract) for future Bhashini/custom pipeline plug-in.

## Build & Test
```bash
gradle :app:compileDebugKotlin
gradle :app:testDebugUnitTest
```
Firestore security rules tests (against local emulator):
```bash
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
See `docs/ARCHITECTURE_AND_API.md` for the Firestore data model and security architecture.

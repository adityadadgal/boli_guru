package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.EducationBoard
import com.example.core.LanguageCapability
import com.example.data.firestore.LearningSession
import com.example.data.firestore.QuizAttempt
import com.example.data.firestore.QuizDifficulty
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiTutorService"
private const val TIMEOUT_MS = 60_000L

class GeminiTutorService : AIModelProvider, ImageUnderstandingProvider {

    private val teachSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "intent" to Schema.string(description = "TEACH or EVALUATE"),
                "language" to Schema.string(description = "ISO language code used in response"),
                "subject" to Schema.string(description = "Detected school subject, e.g. Science, Mathematics, EVS, English"),
                "topic" to Schema.string(description = "Specific topic being revised"),
                "spokenResponse" to Schema.string(description = "Short, warm, spoken response (2-3 sentences max) in the student's language"),
                "explanation" to Schema.string(description = "Clear, age-appropriate explanation of one concept"),
                "example" to Schema.string(description = "Relatable everyday Indian life example"),
                "nextQuestion" to Schema.string(description = "One simple follow-up question to check understanding"),
                "audioRequired" to Schema.boolean(description = "Whether this response should be read aloud"),
                "evaluationResult" to Schema.enumeration(
                    values = listOf("NEW_TOPIC", "CORRECT", "PARTIAL", "NEEDS_HELP"),
                    description = "Evaluation of the student's latest answer"
                ),
                "score" to Schema.integer(description = "Understanding score from 0 to 100"),
                "correctConcepts" to Schema.array(
                    items = Schema.string(),
                    description = "Concepts the child understood well"
                ),
                "missingConcepts" to Schema.array(
                    items = Schema.string(),
                    description = "Concepts that need gentle explanation or revision"
                ),
                "sessionCompleted" to Schema.boolean(description = "True only if a full mini-revision summary has been delivered")
            )
        )
    }

    private val imageLearningSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "intent" to Schema.string(description = "IMAGE_LEARNING"),
                "detectedSubject" to Schema.string(description = "Detected school subject"),
                "detectedTopic" to Schema.string(description = "Detected poem title, story title, or chapter topic"),
                "language" to Schema.string(description = "ISO code of the language used in the explanation (matches detectedLanguageCode when readable)"),
                "detectedLanguageCode" to Schema.string(description = "Exact ISO language code auto-detected from the printed text in the photo, e.g. mr, hi, en, bn, ta, te, gu, kn, ml, pa, or, as, ur, ne, sa"),
                "detectedLanguageName" to Schema.string(description = "Human-readable detected language name, e.g. Marathi (मराठी), Hindi (हिन्दी), English"),
                "contentType" to Schema.enumeration(
                    values = listOf("POEM", "STORY", "LESSON"),
                    description = "Whether the textbook page is primarily a POEM, a STORY, or a general LESSON"
                ),
                "imageReadable" to Schema.boolean(description = "False if blurry, dark, or unreadable; never invent text"),
                "guidanceIfUnreadable" to Schema.string(description = "Friendly instructions to hold camera steady and in good light if unreadable, else empty string"),
                "extractedTextSummary" to Schema.string(description = "Brief accurate summary or lines of visible text, poem stanzas, or diagrams"),
                "spokenGreeting" to Schema.string(description = "Warm 1-2 sentence opening in the auto-detected page language announcing what was found"),
                "howToSayIt" to Schema.string(description = "Warm, expressive recitation or easy spoken example showing the child how they can say/recite/explain this poem or story aloud (e.g. 'हे आपण असं म्हणू शकतो...' in Marathi, or equivalent in the detected language)"),
                "explanation" to Schema.string(description = "Simple, joyful Class 1-5 explanation of the poem, story, or concept in the auto-detected language"),
                "story" to Schema.string(description = "Short, vivid Indian storybook narration bringing this poem or lesson alive in the auto-detected language"),
                "videoScenePrompt" to Schema.string(description = "Vivid 1-2 sentence English visual description of the poem, story, or lesson characters and setting to turn it into a 3-scene animated kids video"),
                "quizQuestions" to Schema.array(
                    items = Schema.string(),
                    description = "3 simple, warm oral comprehension questions in the auto-detected language to ask the child right after explaining"
                )
            )
        )
    }

    private val homeworkSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "subject" to Schema.string(description = "Mathematics, Science, English, EVS, etc."),
                "classLevel" to Schema.integer(description = "Estimated primary school class 1-5"),
                "language" to Schema.string(description = "Response language code"),
                "questionUnderstood" to Schema.string(description = "Restatement of the child's homework question"),
                "givenInfo" to Schema.string(description = "What information is given in the problem"),
                "requiredMethod" to Schema.string(description = "What calculation or concept is needed"),
                "steps" to Schema.array(
                    items = Schema.string(),
                    description = "Clear step-by-step teaching steps (never just the final answer)"
                ),
                "finalAnswer" to Schema.string(description = "Final verified answer"),
                "everydayExample" to Schema.string(description = "Relatable Indian everyday example"),
                "practiceQuestion" to Schema.string(description = "One similar practice question for the child to try"),
                "spokenSummary" to Schema.string(description = "Short, encouraging spoken walkthrough (2-4 sentences)")
            )
        )
    }

    private val storySchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Catchy storybook title"),
                "subject" to Schema.string(description = "School subject"),
                "topic" to Schema.string(description = "Curriculum topic taught by the story"),
                "language" to Schema.string(description = "Language code"),
                "characters" to Schema.array(
                    items = Schema.string(),
                    description = "Relatable Indian characters in the story"
                ),
                "storyText" to Schema.string(description = "Short story with clear beginning, middle, and end (120-200 words)"),
                "moralOrTakeaway" to Schema.string(description = "One-sentence key learning takeaway"),
                "comprehensionQuestions" to Schema.array(
                    items = Schema.string(),
                    description = "3 fun comprehension questions about the story"
                ),
                "spokenIntro" to Schema.string(description = "Excited 1-sentence intro before narrating")
            )
        )
    }

    private val quizGenerationSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "subject" to Schema.string(),
                "topic" to Schema.string(description = "Detected poem title, story title, or chapter topic"),
                "difficulty" to Schema.string(),
                "language" to Schema.string(),
                "detectedLanguageCode" to Schema.string(description = "Exact ISO language code of the quiz/book page, e.g. mr, hi, en, gu, ta, te, bn, kn, ml, pa"),
                "contentType" to Schema.enumeration(
                    values = listOf("POEM", "STORY", "LESSON"),
                    description = "Whether the quiz is based on a POEM, STORY, or LESSON"
                ),
                "imageReadable" to Schema.boolean(description = "True for text quizzes or readable book photos; false ONLY if photo is too blurry/dark to read"),
                "guidanceIfUnreadable" to Schema.string(description = "Friendly tip to retake photo in good light if unreadable, else empty string"),
                "storyOrPoemRecap" to Schema.string(description = "Warm 2-3 sentence child-friendly summary/recap of the story, poem, or chapter so the child can refresh before answering"),
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string(description = "Short, joyful 1-sentence question easy for a Class 1-5 child"),
                            "hint" to Schema.string(description = "Encouraging clue if the child gets stuck"),
                            "conceptTag" to Schema.string(description = "Short 1-3 word concept or story point name"),
                            "questionStyle" to Schema.enumeration(
                                values = listOf("POEM_LINE", "STORY_WHO", "WORD_MEANING", "UNDERSTANDING"),
                                description = "Style of question: POEM_LINE (complete rhyme/line), STORY_WHO (who did what), WORD_MEANING (meaning/moral), or UNDERSTANDING"
                            ),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "EXACTLY 4 short, clear, kid-friendly answer choices (A, B, C, D) in the same language (1 correct, 3 plausible)"
                            ),
                            "correctOptionIndex" to Schema.integer(description = "0-based index (0, 1, 2, or 3) of the correct choice in options"),
                            "funExplanation" to Schema.string(description = "Warm 1-2 sentence praise & simple explanation of why the answer is right")
                        )
                    )
                )
            )
        )
    }

    private val quizEvaluationSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "intent" to Schema.string(description = "EVALUATE"),
                "result" to Schema.enumeration(values = listOf("CORRECT", "PARTIAL", "INCORRECT")),
                "score" to Schema.integer(description = "Score 0 to 100 based on conceptual understanding, ignoring grammar or accent"),
                "correctConcepts" to Schema.array(items = Schema.string()),
                "missingConcepts" to Schema.array(items = Schema.string()),
                "feedback" to Schema.string(description = "Warm, encouraging spoken feedback"),
                "gentleExplanation" to Schema.string(description = "Simple explanation with an Indian everyday example"),
                "nextAction" to Schema.enumeration(values = listOf("NEXT_QUESTION", "EXPLAIN_AGAIN", "FINISH"))
            )
        )
    }

    private val parentReportSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "language" to Schema.string(),
                "headline" to Schema.string(description = "Warm headline for the parent"),
                "weeklySummaryText" to Schema.string(description = "Simple 3-4 sentence progress summary for parents with no jargon"),
                "audioSummaryScript" to Schema.string(description = "Natural conversational spoken summary (4-5 short sentences) for a parent who prefers listening"),
                "subjectsStudied" to Schema.array(items = Schema.string()),
                "strengths" to Schema.array(items = Schema.string()),
                "topicsNeedingPractice" to Schema.array(items = Schema.string()),
                "simpleHomeTips" to Schema.array(
                    items = Schema.string(),
                    description = "3 practical, zero-cost home activities parents can do even without formal schooling"
                )
            )
        )
    }

    private fun buildModel(modelName: String, schema: Schema, systemInstruction: String) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                temperature = 0.6f
            },
            systemInstruction = content { text(systemInstruction) }
        )

    override suspend fun conductRevisionTurn(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        history: List<ChatTurn>,
        studentUtterance: String,
        educationBoard: EducationBoard
    ): Result<TeachResponse> {
        return runAiCall("conductRevisionTurn") { modelName ->
            val system = BoliGuruSystemPrompt.buildContextualInstruction(childName, classLevel, language, educationBoard)
            val model = buildModel(modelName, teachSchema, system)

            val historyText = if (history.isEmpty()) {
                "None (this is the start of today's revision)."
            } else {
                history.takeLast(8).joinToString("\n") { "${it.role.uppercase()}: ${it.text}" }
            }

            val prompt = """
                |Student Profile: $childName | Class $classLevel | Board: ${educationBoard.fullName} (${educationBoard.textbookAuthority})
                |Conversation so far:
                |$historyText
                |
                |Student just said: "$studentUtterance"
                |
                |INSTRUCTIONS:
                |1. FIRST analyze the student's spoken story, poem, or lesson strictly for Class $classLevel under ${educationBoard.fullName} (${educationBoard.textbookAuthority}). Never drift to other grades or boards!
                |2. Stay STRICTLY ON THE SAME TOPIC as the conversation above — NEVER drift to a different subject!
                |3. Speak in natural, balanced Class 1–5 everyday ${language.englishName} (${language.nativeName}) — neither overly formal/bookish nor overly babyish/broken.
                |4. Always start with warm, joyful praise (शाबासकी — e.g. "शाब्बास! खूप छान!" in Marathi, "शाबाश! बहुत बढ़िया!" in Hindi, "Well done!" in English) for trying or answering!
                |5. If the student answered your previous question (or shared what they understood), gently praise what they got right, clarify any missing detail simply like a patient teacher for a 4-to-5-year-old, and ask ONE clear follow-up question on the EXACT SAME poem/story/lesson.
                |6. If 5+ exchanges have occurred and the student understands the core idea, give big celebratory praise and set sessionCompleted = true.
                |7. Keep spokenResponse short (2-3 warm sentences) and strictly in ${language.englishName} (${language.nativeName}).
            """.trimMargin()

            val response = model.generateContent(prompt)
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty response from Boli-Guru"))
            TeachResponse(
                intent = json.optString("intent", "TEACH"),
                language = json.optString("language", language.code),
                subject = json.optString("subject", "General"),
                topic = json.optString("topic", "Daily Revision"),
                spokenResponse = json.optString("spokenResponse", ""),
                explanation = json.optString("explanation", ""),
                example = json.optString("example", ""),
                nextQuestion = json.optString("nextQuestion", ""),
                audioRequired = json.optBoolean("audioRequired", true),
                evaluationResult = json.optString("evaluationResult", "NEW_TOPIC"),
                score = json.optInt("score", 75).coerceIn(0, 100),
                correctConcepts = json.optJSONArray("correctConcepts").toStringList(),
                missingConcepts = json.optJSONArray("missingConcepts").toStringList(),
                sessionCompleted = json.optBoolean("sessionCompleted", false)
            )
        }
    }

    override suspend fun analyzeTextbookPage(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        pageBitmap: Bitmap,
        studentNote: String,
        educationBoard: EducationBoard
    ): Result<ImageLearningResponse> {
        return runAiCall("analyzeTextbookPage") { modelName ->
            val system = BoliGuruSystemPrompt.buildContextualInstruction(childName, classLevel, language, educationBoard)
            val model = buildModel(modelName, imageLearningSchema, system)
            val scaledBitmap = scaleBitmapSafely(pageBitmap, maxDimension = 1280)

            val promptText = """
                |Analyze this textbook page photo for $childName (Class $classLevel, Board: ${educationBoard.fullName} / ${educationBoard.textbookAuthority}).
                |Student note: ${studentNote.ifBlank { "I learned this page in school today!" }}
                |
                |CRITICAL RULES:
                |1. FIRST, AUTOMATICALLY DETECT THE WRITTEN LANGUAGE on the textbook page (e.g. Marathi 'mr', Hindi 'hi', English 'en', Gujarati 'gu', Bengali 'bn', Tamil 'ta', Telugu 'te', Kannada 'kn', Malayalam 'ml', Punjabi 'pa', Odia 'or', Urdu 'ur', Sanskrit 'sa', etc.). Look carefully at Devanagari words to distinguish Marathi ('mr', e.g. 'आहे', 'आणि', 'माझा', 'ळ') from Hindi ('hi', e.g. 'है', 'और', 'मेरा'). Set detectedLanguageCode and detectedLanguageName accurately!
                |2. If the photo is blurry, dark, or text/diagrams cannot be reliably read, set imageReadable = false, NEVER invent textbook content, and give warm camera positioning tips in ${language.englishName} (${language.nativeName}) inside guidanceIfUnreadable.
                |3. If readable, write spokenGreeting, howToSayIt, explanation, story, and quizQuestions ENTIRELY in BALANCED, NATURAL, EVERYDAY Class 1–5 language in the AUTO-DETECTED LANGUAGE of the photo (NOT overly high-level/literary and NOT overly dumbed-down or broken)!
                |4. Detect contentType: POEM, STORY, or LESSON.
                |5. In extractedTextSummary: include the key lines/stanzas or clear bullet highlights from the page so the child can also read/follow along on screen.
                |6. In howToSayIt: teach the child like a loving teacher how to recite the poem with rhythm or tell the story clearly! For Marathi poems start naturally with 'ही कविता अशी म्हणता येते:' (or for stories 'ही गोष्ट अशी सांगता येते:'), for Hindi 'यह कविता ऐसे बोल सकते हैं:', for English 'Here is how you can recite this poem:'.
                |7. In explanation: explain the full meaning of the poem/story/lesson warmly like a primary-school teacher explaining to a young 5-year-old child, using clear everyday words.
                |8. In videoScenePrompt: write a short, vibrant English visual scene description (characters, colors, action) so we can automatically create a colorful 3-scene animated kids video.
                |9. In quizQuestions: create 3 simple, joyful spoken questions strictly about THIS poem/story/lesson to ask the child right after asking what they understood.
            """.trimMargin()

            val response = model.generateContent(
                content {
                    image(scaledBitmap)
                    text(promptText)
                }
            )
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty image analysis response"))
            val detectedCode = json.optString("detectedLanguageCode", "").trim().ifBlank {
                json.optString("language", language.code)
            }
            ImageLearningResponse(
                intent = json.optString("intent", "IMAGE_LEARNING"),
                detectedSubject = json.optString("detectedSubject", "Textbook Lesson"),
                detectedTopic = json.optString("detectedTopic", "Chapter"),
                language = json.optString("language", detectedCode),
                detectedLanguageCode = detectedCode,
                detectedLanguageName = json.optString("detectedLanguageName", language.nativeName),
                contentType = json.optString("contentType", "LESSON"),
                imageReadable = json.optBoolean("imageReadable", true),
                guidanceIfUnreadable = json.optString("guidanceIfUnreadable", ""),
                extractedTextSummary = json.optString("extractedTextSummary", ""),
                spokenGreeting = json.optString("spokenGreeting", ""),
                howToSayIt = json.optString("howToSayIt", ""),
                explanation = json.optString("explanation", ""),
                story = json.optString("story", ""),
                videoScenePrompt = json.optString("videoScenePrompt", ""),
                quizQuestions = json.optJSONArray("quizQuestions").toStringList()
            )
        }
    }

    override suspend fun solveHomework(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        questionText: String,
        questionImage: Bitmap?
    ): Result<HomeworkResponse> {
        return runAiCall("solveHomework") { modelName ->
            val system = BoliGuruSystemPrompt.buildContextualInstruction(childName, classLevel, language)
            val model = buildModel(modelName, homeworkSchema, system)

            val promptText = """
                |Help $childName (Class $classLevel) understand and solve this homework question in ${language.englishName} (${language.nativeName}).
                |Question text: ${questionText.ifBlank { "Please read the question from the attached photo." }}
                |
                |RULES:
                |- For Math: show Given Information, Required Calculation, numbered step-by-step solution, Final Answer, everyday Indian example, and ONE similar practice question. Never give only the answer.
                |- For Science: explain what the concept means, why it happens, an everyday Indian example, and one understanding check question.
                |- For English/Language: explain grammar/vocabulary simply in ${language.englishName} (${language.nativeName}).
                |- Encourage independent thinking rather than copying.
            """.trimMargin()

            val response = if (questionImage != null) {
                val scaled = scaleBitmapSafely(questionImage, maxDimension = 1280)
                model.generateContent(
                    content {
                        image(scaled)
                        text(promptText)
                    }
                )
            } else {
                model.generateContent(promptText)
            }

            val json = JSONObject(response.text ?: throw IllegalStateException("Empty homework response"))
            HomeworkResponse(
                subject = json.optString("subject", "Homework"),
                classLevel = json.optInt("classLevel", classLevel).coerceIn(1, 5),
                language = json.optString("language", language.code),
                questionUnderstood = json.optString("questionUnderstood", questionText),
                givenInfo = json.optString("givenInfo", ""),
                requiredMethod = json.optString("requiredMethod", ""),
                steps = json.optJSONArray("steps").toStringList(),
                finalAnswer = json.optString("finalAnswer", ""),
                everydayExample = json.optString("everydayExample", ""),
                practiceQuestion = json.optString("practiceQuestion", ""),
                spokenSummary = json.optString("spokenSummary", "")
            )
        }
    }

    override suspend fun generateEducationalStory(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        topicOrRequest: String,
        styleModifier: String?
    ): Result<StoryResponse> {
        return runAiCall("generateEducationalStory") { modelName ->
            val system = BoliGuruSystemPrompt.buildContextualInstruction(childName, classLevel, language)
            val model = buildModel(modelName, storySchema, system)

            val modifierLine = if (!styleModifier.isNullOrBlank()) {
                "Special style request from the child: $styleModifier"
            } else {
                ""
            }

            val prompt = """
                |Create an educational story for $childName (Class $classLevel) in ${language.englishName} (${language.nativeName}).
                |Topic: $topicOrRequest
                |$modifierLine
                |
                |STORY REQUIREMENTS:
                |- Based on Indian Classes 1-5 curriculum.
                |- Use relatable Indian characters (like Aarav, Meera, Dadi, Chotu the squirrel, Boondi the water droplet).
                |- Clear beginning, middle, and end.
                |- Short, warm, and easy to listen to aloud.
                |- End with 3 fun comprehension questions.
            """.trimMargin()

            val response = model.generateContent(prompt)
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty story response"))
            StoryResponse(
                title = json.optString("title", topicOrRequest),
                subject = json.optString("subject", "General"),
                topic = json.optString("topic", topicOrRequest),
                language = json.optString("language", language.code),
                characters = json.optJSONArray("characters").toStringList(),
                storyText = json.optString("storyText", ""),
                moralOrTakeaway = json.optString("moralOrTakeaway", ""),
                comprehensionQuestions = json.optJSONArray("comprehensionQuestions").toStringList(),
                spokenIntro = json.optString("spokenIntro", "")
            )
        }
    }

    override suspend fun generateOralQuiz(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        subject: String,
        topic: String,
        difficulty: QuizDifficulty,
        questionCount: Int,
        educationBoard: EducationBoard
    ): Result<QuizGenerationResponse> {
        return runAiCall("generateOralQuiz") { modelName ->
            val system = BoliGuruSystemPrompt.buildContextualInstruction(childName, classLevel, language, educationBoard)
            val model = buildModel(modelName, quizGenerationSchema, system)

            val prompt = """
                |Generate $questionCount fun, kid-friendly after-school quiz questions for $childName (Class $classLevel, Board: ${educationBoard.fullName} / ${educationBoard.textbookAuthority}) in natural, everyday ${language.englishName} (${language.nativeName}).
                |Subject: $subject
                |Topic: $topic
                |Difficulty: ${difficulty.name}
                |
                |CRITICAL RULES FOR CLASS 1-5 KIDS:
                |1. Keep every question short (1 playful, easy-to-hear sentence) in balanced, natural everyday ${language.nativeName} (never overly bookish or overly babyish).
                |2. Strictly align questions with Class $classLevel under ${educationBoard.fullName} (${educationBoard.textbookAuthority}).
                |3. Provide EXACTLY 4 short, clear, distinct answer options (A, B, C, D) for EVERY question (so the AI voice can read the question and all 4 options aloud and kids can tap or speak their answer!), with accurate 0-based correctOptionIndex (0, 1, 2, or 3).
                |4. Vary correctOptionIndex across questions (0, 1, 2, 3) so the right answer isn't always in the same position!
                |5. Provide a helpful 2-sentence storyOrPoemRecap warming up the topic, a kind hint, and a joyful funExplanation for every question.
                |6. Set imageReadable = true and detectedLanguageCode = "${language.code}".
            """.trimMargin()

            val response = model.generateContent(prompt)
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty quiz response"))
            parseQuizGenerationResponse(
                json = json,
                fallbackSubject = subject,
                fallbackTopic = topic,
                fallbackDifficulty = difficulty.name,
                fallbackLangCode = language.code
            )
        }
    }

    override suspend fun generateQuizFromBookPhoto(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        pageBitmap: Bitmap,
        difficulty: QuizDifficulty,
        questionCount: Int,
        educationBoard: EducationBoard
    ): Result<QuizGenerationResponse> {
        return runAiCall("generateQuizFromBookPhoto") { modelName ->
            val system = BoliGuruSystemPrompt.buildContextualInstruction(childName, classLevel, language, educationBoard)
            val model = buildModel(modelName, quizGenerationSchema, system)
            val scaledBitmap = scaleBitmapSafely(pageBitmap, maxDimension = 1280)

            val promptText = """
                |Look carefully at this textbook page photo uploaded by $childName (Class $classLevel, Board: ${educationBoard.fullName} / ${educationBoard.textbookAuthority}) after coming home from school!
                |Create an interactive $questionCount-question Story/Poem/Lesson Quiz directly from THIS exact book page!
                |Difficulty: ${difficulty.name}
                |
                |CRITICAL RULES:
                |1. AUTO-DETECT the language printed on the book page (e.g., Marathi 'mr', Hindi 'hi', English 'en', Gujarati 'gu', Tamil 'ta', etc.). Distinguish Marathi ('आहे', 'आणि', 'ळ') from Hindi ('है', 'और') accurately! Write the recap, ALL questions, options, hints, and funExplanations in that AUTO-DETECTED language in simple, natural Class 1-5 words.
                |2. If the photo is too blurry, dark, or unreadable, set imageReadable = false, NEVER make up fake story details, and give a warm tip in ${language.nativeName} inside guidanceIfUnreadable.
                |3. Detect contentType: POEM, STORY, or LESSON.
                |4. Write a short, warm 2-3 sentence storyOrPoemRecap summarizing this exact story/poem/page so the child can refresh their memory before playing.
                |5. Create $questionCount fun, strictly page-based questions with playful variety:
                |   - For a POEM: include "Complete the poem line" (POEM_LINE), word meaning (WORD_MEANING), and what the poem is about (UNDERSTANDING).
                |   - For a STORY: include "Who did what?" (STORY_WHO), what happened next (UNDERSTANDING), and story moral/word meaning (WORD_MEANING).
                |   - For a LESSON: clear concept recall & everyday Indian examples (UNDERSTANDING).
                |6. Every question MUST have EXACTLY 4 short, distinct, easy-to-hear answer options (A, B, C, D — indices 0, 1, 2, 3) with correctOptionIndex accurately pointing to the right option (and varied across 0, 1, 2, 3!), plus a friendly hint and warm funExplanation.
            """.trimMargin()

            val response = model.generateContent(
                content {
                    image(scaledBitmap)
                    text(promptText)
                }
            )
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty book photo quiz response"))
            parseQuizGenerationResponse(
                json = json,
                fallbackSubject = "Textbook",
                fallbackTopic = "Book Page Quiz",
                fallbackDifficulty = difficulty.name,
                fallbackLangCode = language.code
            )
        }
    }

    private fun parseQuizGenerationResponse(
        json: JSONObject,
        fallbackSubject: String,
        fallbackTopic: String,
        fallbackDifficulty: String,
        fallbackLangCode: String
    ): QuizGenerationResponse {
        val questionsJson = json.optJSONArray("questions") ?: JSONArray()
        val topicName = json.optString("topic", fallbackTopic).ifBlank { fallbackTopic }
        val questions = (0 until questionsJson.length()).mapNotNull { idx ->
            val obj = questionsJson.optJSONObject(idx) ?: return@mapNotNull null
            val qText = obj.optString("question", "").trim()
            if (qText.isBlank()) return@mapNotNull null
            val rawOptions = obj.optJSONArray("options").toStringList().distinct().take(4)
            val rawCorrectIdx = obj.optInt("correctOptionIndex", -1)
            val validCorrectIdx = if (rawOptions.size >= 2 && rawCorrectIdx in rawOptions.indices) {
                rawCorrectIdx
            } else {
                -1
            }
            QuizQuestionItem(
                question = qText,
                hint = obj.optString("hint", "").trim(),
                conceptTag = obj.optString("conceptTag", topicName).trim().ifBlank { topicName },
                questionStyle = obj.optString("questionStyle", "UNDERSTANDING").trim().ifBlank { "UNDERSTANDING" },
                options = if (validCorrectIdx >= 0) rawOptions else emptyList(),
                correctOptionIndex = validCorrectIdx,
                funExplanation = obj.optString("funExplanation", "").trim()
            )
        }

        val detectedCode = json.optString("detectedLanguageCode", "").trim().ifBlank {
            json.optString("language", fallbackLangCode).trim().ifBlank { fallbackLangCode }
        }
        return QuizGenerationResponse(
            subject = json.optString("subject", fallbackSubject).ifBlank { fallbackSubject },
            topic = topicName,
            difficulty = json.optString("difficulty", fallbackDifficulty).ifBlank { fallbackDifficulty },
            language = json.optString("language", detectedCode).ifBlank { detectedCode },
            detectedLanguageCode = detectedCode,
            contentType = json.optString("contentType", "LESSON").ifBlank { "LESSON" },
            imageReadable = json.optBoolean("imageReadable", true),
            guidanceIfUnreadable = json.optString("guidanceIfUnreadable", "").trim(),
            storyOrPoemRecap = json.optString("storyOrPoemRecap", "").trim(),
            questions = questions
        )
    }

    override suspend fun evaluateOralAnswer(
        childName: String,
        classLevel: Int,
        language: LanguageCapability,
        topic: String,
        question: String,
        studentAnswer: String,
        educationBoard: EducationBoard,
        pageContext: String
    ): Result<QuizEvaluationResponse> {
        return runAiCall("evaluateOralAnswer") { modelName ->
            val system = BoliGuruSystemPrompt.buildContextualInstruction(childName, classLevel, language, educationBoard)
            val model = buildModel(modelName, quizEvaluationSchema, system)

            val contextBlock = if (pageContext.isNotBlank()) {
                "\nStory/Poem/Book Page Context:\n$pageContext\n"
            } else {
                ""
            }

            val prompt = """
                |Evaluate $childName's spoken answer (Class $classLevel, Board: ${educationBoard.shortName}) in natural, simple ${language.englishName} (${language.nativeName}).
                |Topic: $topic$contextBlock
                |Question asked: "$question"
                |Student's spoken answer: "$studentAnswer"
                |
                |CRITICAL RULES:
                |- Judge ONLY conceptual understanding based on the story/poem/lesson, NEVER grammar, accent, or spelling.
                |- Always start with warm encouragement or praise (शाबासकी)!
                |- If PARTIAL or INCORRECT, give a short, super-clear gentle explanation (1-2 sentences) so a young Class 1-5 child learns happily.
            """.trimMargin()

            val response = model.generateContent(prompt)
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty evaluation response"))
            QuizEvaluationResponse(
                intent = json.optString("intent", "EVALUATE"),
                result = json.optString("result", "PARTIAL"),
                score = json.optInt("score", 60).coerceIn(0, 100),
                correctConcepts = json.optJSONArray("correctConcepts").toStringList(),
                missingConcepts = json.optJSONArray("missingConcepts").toStringList(),
                feedback = json.optString("feedback", ""),
                gentleExplanation = json.optString("gentleExplanation", ""),
                nextAction = json.optString("nextAction", "NEXT_QUESTION")
            )
        }
    }

    override suspend fun generateParentWeeklyReport(
        childName: String,
        classLevel: Int,
        parentLanguage: LanguageCapability,
        sessions: List<LearningSession>,
        quizAttempts: List<QuizAttempt>
    ): Result<ParentReportResponse> {
        return runAiCall("generateParentWeeklyReport") { modelName ->
            val system = BoliGuruSystemPrompt.buildContextualInstruction(childName, classLevel, parentLanguage)
            val model = buildModel(modelName, parentReportSchema, system)

            val sessionsSummary = if (sessions.isEmpty()) {
                "No sessions logged yet this week."
            } else {
                sessions.take(15).joinToString("\n") { s ->
                    "- ${s.subject}: ${s.topic} (${s.mode}), score ${s.scorePercent}%, understood: ${s.conceptsUnderstood.joinToString()}, needs revision: ${s.conceptsToRevise.joinToString()}"
                }
            }

            val quizSummary = if (quizAttempts.isEmpty()) {
                "No quizzes taken yet this week."
            } else {
                quizAttempts.take(10).joinToString("\n") { q ->
                    "- Quiz on ${q.subject}/${q.topic} (${q.difficulty}): ${q.correctCount}/${q.totalQuestions} correct (${q.scorePercent}%), revise: ${q.conceptsToRevise.joinToString()}"
                }
            }

            val prompt = """
                |Prepare a warm, respectful, super-simple weekly parent study report for the parent of $childName (Class $classLevel).
                |Write ENTIRELY in ${parentLanguage.englishName} (${parentLanguage.nativeName}) so a parent who may not read English can easily understand or listen to it.
                |
                |Recent learning sessions:
                |$sessionsSummary
                |
                |Recent quizzes:
                |$quizSummary
                |
                |Include:
                |- A reassuring headline
                |- A short weekly summary
                |- A warm audioSummaryScript suitable for reading aloud to the parent
                |- Subjects studied, strengths, topics needing practice, and 3 zero-cost everyday home tips.
            """.trimMargin()

            val response = model.generateContent(prompt)
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty parent report response"))
            ParentReportResponse(
                language = json.optString("language", parentLanguage.code),
                headline = json.optString("headline", ""),
                weeklySummaryText = json.optString("weeklySummaryText", ""),
                audioSummaryScript = json.optString("audioSummaryScript", ""),
                subjectsStudied = json.optJSONArray("subjectsStudied").toStringList(),
                strengths = json.optJSONArray("strengths").toStringList(),
                topicsNeedingPractice = json.optJSONArray("topicsNeedingPractice").toStringList(),
                simpleHomeTips = json.optJSONArray("simpleHomeTips").toStringList()
            )
        }
    }

    private suspend fun <T> runAiCall(
        operationName: String,
        preferFlashFirst: Boolean = false,
        block: suspend (modelName: String) -> T
    ): Result<T> {
        return try {
            val value = withTimeout(TIMEOUT_MS) {
                GeminiQuotaResilience.executeWithModelFallback(
                    operationName = operationName,
                    preferFlashFirst = preferFlashFirst,
                    block = block
                )
            }
            Result.success(value)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "$operationName timed out after 60s", e)
            Result.failure(Exception("Boli-Guru took too long to respond. Please check your internet and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "$operationName failed", e)
            val friendly = GeminiQuotaResilience.formatUserFriendlyException(e)
            Result.failure(Exception(friendly.localizedMessage ?: "Could not reach Boli-Guru right now."))
        }
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = width.toFloat() / height.toFloat()
        val (newW, newH) = if (width >= height) {
            maxDimension to (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            (maxDimension * ratio).toInt().coerceAtLeast(1) to maxDimension
        }
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { idx ->
            optString(idx, "").trim().takeIf { it.isNotEmpty() }
        }
    }
}

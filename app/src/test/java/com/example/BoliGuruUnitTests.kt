package com.example

import com.example.core.LanguageRegistry
import com.example.core.hashPin
import com.example.data.ai.ChatbotRole
import com.example.data.ai.GeminiVideoInteractionsService
import com.example.data.ai.VIDEO_INTERACTIONS_MODEL
import com.example.data.ai.VideoAspectRatio
import com.example.data.firestore.LearningMode
import com.example.data.firestore.QuizDifficulty
import com.example.data.local.BuiltInCurriculumSeeds
import com.example.data.voice.AndroidSpeechRecognitionProvider
import com.example.data.voice.GeminiTtsProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoliGuruUnitTests {

    @Test
    fun languageRegistry_containsAll22ScheduledLanguagesPlusEnglish() {
        val all = LanguageRegistry.allLanguages
        assertEquals(23, all.size)

        val expectedCodes = setOf(
            "en", "as", "bn", "brx", "doi", "gu", "hi", "kn", "ks", "kok",
            "mai", "ml", "mni", "mr", "ne", "or", "pa", "sa", "sat", "sd",
            "ta", "te", "ur"
        )
        assertEquals(expectedCodes, all.map { it.code }.toSet())

        all.forEach { lang ->
            assertTrue("Native name blank for ${lang.code}", lang.nativeName.isNotBlank())
            assertTrue("English name blank for ${lang.code}", lang.englishName.isNotBlank())
            assertTrue("Greeting blank for ${lang.code}", lang.greeting.isNotBlank())
            assertTrue("Prompt blank for ${lang.code}", lang.whatLearnedPrompt.isNotBlank())
            assertTrue("BCP-47 tag blank for ${lang.code}", lang.bcp47.isNotBlank())
        }
    }

    @Test
    fun languageRegistry_detectsVoiceLanguageSwitchRequests() {
        val marathi = LanguageRegistry.detectLanguageSwitchRequest("मला मराठीत समजावून सांग")
        assertNotNull(marathi)
        assertEquals("mr", marathi?.code)

        val english = LanguageRegistry.detectLanguageSwitchRequest("Please explain this in English")
        assertNotNull(english)
        assertEquals("en", english?.code)

        val hindi = LanguageRegistry.detectLanguageSwitchRequest("हिंदी में बताओ")
        assertNotNull(hindi)
        assertEquals("hi", hindi?.code)

        val tamil = LanguageRegistry.detectLanguageSwitchRequest("Tell me in Tamil")
        assertNotNull(tamil)
        assertEquals("ta", tamil?.code)

        val noSwitch = LanguageRegistry.detectLanguageSwitchRequest("Photosynthesis helps plants make food")
        assertNull(noSwitch)
    }

    @Test
    fun hashPin_isDeterministicAndDistinct() {
        val hash1234a = hashPin("1234")
        val hash1234b = hashPin("1234")
        val hash5678 = hashPin("5678")

        assertEquals(hash1234a, hash1234b)
        assertNotEquals(hash1234a, hash5678)
        assertEquals(64, hash1234a.length) // SHA-256 hex digest
    }

    @Test
    fun firestoreEnums_handleUnknownRawValuesSafely() {
        assertEquals(LearningMode.WHAT_I_LEARNED, LearningMode.fromRaw("WHAT_I_LEARNED"))
        assertEquals(LearningMode.TEXTBOOK, LearningMode.fromRaw("TEXTBOOK"))
        assertEquals(LearningMode.WHAT_I_LEARNED, LearningMode.fromRaw("UNKNOWN_FUTURE_MODE"))
        assertEquals(LearningMode.WHAT_I_LEARNED, LearningMode.fromRaw(null))

        assertEquals(QuizDifficulty.CHALLENGING, QuizDifficulty.fromRaw("CHALLENGING"))
        assertEquals(QuizDifficulty.EASY, QuizDifficulty.fromRaw("INVALID_LEVEL"))
        assertEquals(QuizDifficulty.EASY, QuizDifficulty.fromRaw(null))
    }

    @Test
    fun builtInCurriculumSeeds_coverClasses1To5() {
        val seeds = BuiltInCurriculumSeeds.classes1To5Seeds
        assertTrue("Expected at least 5 built-in lessons", seeds.size >= 5)
        val coveredClasses = seeds.map { it.classLevel }.toSet()
        for (cls in 1..5) {
            assertTrue("Missing built-in offline lesson for Class $cls", cls in coveredClasses)
        }
        seeds.forEach { lesson ->
            assertTrue(lesson.isBuiltIn)
            assertTrue(lesson.title.isNotBlank())
            assertTrue(lesson.explanation.isNotBlank())
        }
    }

    @Test
    fun wavEncodingAndHeaderStripping_roundTripsPcmCorrectly() {
        val pcm = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val wav = AndroidSpeechRecognitionProvider.encodePcm16MonoToWav(pcm, 16_000)

        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))

        val stripped = GeminiTtsProvider.stripWavHeaderIfPresent(wav)
        assertArrayEquals(pcm, stripped)

        // Raw PCM without RIFF header stays untouched
        assertArrayEquals(pcm, GeminiTtsProvider.stripWavHeaderIfPresent(pcm))
    }

    @Test
    fun chatbotRoles_mapToExactRequestedGeminiModels() {
        assertEquals("gemini-4-hydrogen", ChatbotRole.GENERAL_TUTOR.defaultModel)
        assertEquals("gemini-4-carbon", ChatbotRole.DEEP_REASONING.defaultModel)
        assertEquals("gemini-4-neon", ChatbotRole.COMPLEX_INTERACTIVE.defaultModel)
        assertEquals("gemini-3.1-flash-lite", ChatbotRole.FAST_HELPER.defaultModel)
        ChatbotRole.entries.forEach { role ->
            assertTrue(role.systemRolePrompt.isNotBlank())
        }
    }

    @Test
    fun videoInteractionsConfig_supportsKeylessFirebaseModelAnd16x9And9x16Ratios() {
        assertEquals("gemini-nano-banana-2.1", VIDEO_INTERACTIONS_MODEL)
        assertEquals("16:9", VideoAspectRatio.LANDSCAPE_16_9.apiValue)
        assertEquals("9:16", VideoAspectRatio.PORTRAIT_9_16.apiValue)
        assertEquals(2, VideoAspectRatio.entries.size)
    }

    @Test
    fun languageRegistry_photoFlowAndAutoLanguageLookupWorks() {
        assertEquals("mr", LanguageRegistry.findExactByCodeOrName("mr-IN")?.code)
        assertEquals("mr", LanguageRegistry.findExactByCodeOrName("Marathi")?.code)
        assertEquals("hi", LanguageRegistry.findExactByCodeOrName("हिन्दी")?.code)
        assertEquals("en", LanguageRegistry.findExactByCodeOrName("en")?.code)
        assertNull(LanguageRegistry.findExactByCodeOrName("unknown_lang_xyz"))

        assertTrue(LanguageRegistry.cannotExplainDetected("मला सांगता येत नाही"))
        assertTrue(LanguageRegistry.cannotExplainDetected("मुझे याद नहीं है"))
        assertTrue(LanguageRegistry.cannotExplainDetected("I don't know how to explain"))

        val marathiLang = LanguageRegistry.findByCode("mr")
        assertTrue(LanguageRegistry.photoSuggestionPrompt(marathiLang).contains("फोटो"))
        assertTrue(LanguageRegistry.whatWasInPhotoPrompt(marathiLang, "पाऊस", "POEM").contains("यात काय होतं"))
        assertTrue(LanguageRegistry.whatDidYouUnderstandPrompt(marathiLang).contains("तुला यातून काय समजलं"))
        assertTrue(LanguageRegistry.howToReciteHeading(marathiLang, "POEM").contains("ही कविता अशी म्हणता येते"))
        assertTrue(LanguageRegistry.praisePhrase(marathiLang).contains("शाब्बास"))
        assertTrue(
            LanguageRegistry.gentleReAskSameQuestion(marathiLang, "यात काय होतं?").contains("यात काय होतं?")
        )
    }

    @Test
    fun educationalResourceFinder_validatesYouTubeIdsAndLocksInAppEmbedOnly() {
        val validId = "dQw4w9WgXcQ"
        assertEquals(
            validId,
            com.example.data.ai.EducationalResourceFinder.extractSafeYouTubeVideoIdPure(
                "https://www.youtube.com/watch?v=$validId"
            )
        )
        assertEquals(
            validId,
            com.example.data.ai.EducationalResourceFinder.extractSafeYouTubeVideoIdPure(
                "https://youtu.be/$validId?si=abc"
            )
        )
        // Reject YouTube Shorts by default for primary-school lessons
        assertNull(
            com.example.data.ai.EducationalResourceFinder.extractSafeYouTubeVideoIdPure(
                "https://www.youtube.com/shorts/$validId"
            )
        )
        assertEquals(
            validId,
            com.example.data.ai.EducationalResourceFinder.extractSafeYouTubeVideoIdPure(
                "https://www.youtube-nocookie.com/embed/$validId"
            )
        )

        // Deterministic educational & Class 1-5 filter rejects distractions & higher grades
        assertTrue(
            com.example.data.ai.EducationalResourceFinder.passesDeterministicEducationalFilter(
                title = "इयत्ता तिसरी मराठी कविता - पाऊस | Balbharati Class 3 Poem",
                sourceUrl = "https://www.youtube.com/watch?v=$validId",
                classLevel = 3
            )
        )
        assertEquals(
            false,
            com.example.data.ai.EducationalResourceFinder.passesDeterministicEducationalFilter(
                title = "Funny Gaming Gameplay Vlog Prank",
                sourceUrl = "https://www.youtube.com/watch?v=$validId",
                classLevel = 3
            )
        )
        assertEquals(
            false,
            com.example.data.ai.EducationalResourceFinder.passesDeterministicEducationalFilter(
                title = "Class 10 SSC Board Marathi Full Lecture",
                sourceUrl = "https://www.youtube.com/watch?v=$validId",
                classLevel = 3
            )
        )
        assertEquals(
            false,
            com.example.data.ai.EducationalResourceFinder.passesDeterministicEducationalFilter(
                title = "Cute Poem Clip",
                sourceUrl = "https://www.youtube.com/shorts/$validId",
                classLevel = 3
            )
        )

        // Reject unsafe schemes, untrusted hosts, and malformed IDs
        assertNull(
            com.example.data.ai.EducationalResourceFinder.extractSafeYouTubeVideoIdPure(
                "javascript:alert(1)"
            )
        )
        assertNull(
            com.example.data.ai.EducationalResourceFinder.extractSafeYouTubeVideoIdPure(
                "https://evil.example.com/watch?v=$validId"
            )
        )
        assertNull(
            com.example.data.ai.EducationalResourceFinder.extractSafeYouTubeVideoIdPure(
                "https://www.youtube.com/watch?v=short"
            )
        )

        val lockedUrl = com.example.data.ai.EducationalResourceFinder.buildLockedEmbedUrl(validId)
        assertNotNull(lockedUrl)
        assertTrue(lockedUrl!!.startsWith("https://www.youtube-nocookie.com/embed/$validId?"))
        assertTrue(lockedUrl.contains("rel=0"))
        assertNull(com.example.data.ai.EducationalResourceFinder.buildLockedEmbedUrl("../bad"))

        // Locked HTML shell rejects injection attempts & includes video-ID drift lock + end-screen cover
        assertNull(
            com.example.data.ai.EducationalResourceFinder.buildLockedPlayerHtml("\"><script>alert(1)</script>")
        )
        val lockedHtml = com.example.data.ai.EducationalResourceFinder.buildLockedPlayerHtml(validId)
        assertNotNull(lockedHtml)
        assertTrue(lockedHtml!!.contains("https://www.youtube-nocookie.com"))
        assertTrue(lockedHtml.contains("LOCKED_ID = \"$validId\""))
        assertTrue(lockedHtml.contains("data.video_id !== LOCKED_ID"))
        assertTrue(lockedHtml.contains("YT.PlayerState.ENDED"))

        // Locked embed navigation check allows ONLY the single embed video and blocks all escapes
        assertTrue(
            com.example.data.ai.EducationalResourceFinder.isAllowedLockedEmbedUrl(lockedUrl, validId)
        )
        assertEquals(
            false,
            com.example.data.ai.EducationalResourceFinder.isAllowedLockedEmbedUrl(
                "https://www.youtube.com/watch?v=$validId",
                validId
            )
        )
        assertEquals(
            false,
            com.example.data.ai.EducationalResourceFinder.isAllowedLockedEmbedUrl(
                "https://www.youtube-nocookie.com/embed/otherVideo1",
                validId
            )
        )
        assertEquals(
            false,
            com.example.data.ai.EducationalResourceFinder.isAllowedLockedEmbedUrl(
                "https://www.youtube-nocookie.com/embed/$validId/extra",
                validId
            )
        )
    }

    @Test
    fun educationBoardRegistry_containsAllIndiaNationalAndStateBoards() {
        val allBoards = com.example.core.EducationBoardRegistry.allBoards
        assertTrue("Expected at least 35 Indian boards, got ${allBoards.size}", allBoards.size >= 35)

        val codes = allBoards.map { it.code }.toSet()
        listOf("CBSE", "CISCE", "NIOS", "MSBSHSE", "UPMSP", "GSEB", "RBSE", "TNSCERT", "KSEAB", "WBBSE").forEach { code ->
            assertTrue("Missing expected board $code", code in codes)
        }

        // Default board aligns with student's language
        assertEquals("MSBSHSE", com.example.core.EducationBoardRegistry.defaultBoardForLanguage("mr").code)
        assertEquals("GSEB", com.example.core.EducationBoardRegistry.defaultBoardForLanguage("gu").code)
        assertEquals("TNSCERT", com.example.core.EducationBoardRegistry.defaultBoardForLanguage("ta").code)

        // Search works by state name, code, and textbook authority
        val maharashtraResults = com.example.core.EducationBoardRegistry.searchBoards("Balbharati")
        assertTrue(maharashtraResults.any { it.code == "MSBSHSE" })
        val icseResults = com.example.core.EducationBoardRegistry.searchBoards("ICSE")
        assertTrue(icseResults.any { it.code == "CISCE" })
    }

    @Test
    fun videoDurationOption_supports10s20s30sBuiltInCreator() {
        val options = com.example.data.ai.VideoDurationOption.entries
        assertEquals(3, options.size)
        assertEquals(10, com.example.data.ai.VideoDurationOption.SHORT_10S.seconds)
        assertEquals(3, com.example.data.ai.VideoDurationOption.SHORT_10S.sceneCount)
        assertEquals(20, com.example.data.ai.VideoDurationOption.MEDIUM_20S.seconds)
        assertEquals(4, com.example.data.ai.VideoDurationOption.MEDIUM_20S.sceneCount)
        assertEquals(30, com.example.data.ai.VideoDurationOption.LONG_30S.seconds)
        assertEquals(5, com.example.data.ai.VideoDurationOption.LONG_30S.sceneCount)
    }

    @Test
    fun quizSpokenOptionMatcher_matchesLettersNumbersAndTextInMultipleLanguages() {
        val options = listOf("पाऊस", "सूर्य", "चंदोबा")
        assertEquals(0, com.example.viewmodel.BoliGuruViewModel.matchSpokenQuizOption("A", options))
        assertEquals(1, com.example.viewmodel.BoliGuruViewModel.matchSpokenQuizOption("पर्याय ब", options))
        assertEquals(2, com.example.viewmodel.BoliGuruViewModel.matchSpokenQuizOption("तीन", options))
        assertEquals(0, com.example.viewmodel.BoliGuruViewModel.matchSpokenQuizOption("पाऊस पडतो", options))
        assertEquals(2, com.example.viewmodel.BoliGuruViewModel.matchSpokenQuizOption("चंदोबा", options))
        assertNull(com.example.viewmodel.BoliGuruViewModel.matchSpokenQuizOption("मला वेगळं उत्तर वाटतं", options))
    }

    @Test
    fun audioVisualQuizScript_readsQuestionAndAll4OptionsAloud() {
        val q = com.example.data.ai.QuizQuestionItem(
            question = "कवितेत पाऊस कुठे पडतो?",
            hint = "आकाशातून",
            conceptTag = "पाऊस",
            options = listOf("डोंगरावर", "शेतात", "घरावर", "नदीत"),
            correctOptionIndex = 1
        )
        val mrScript = com.example.viewmodel.BoliGuruViewModel.buildAudioVisualQuizScript(
            item = q,
            questionNumber = 1,
            language = LanguageRegistry.findByCode("mr")
        )
        assertTrue(mrScript.contains("प्रश्न 1."))
        assertTrue(mrScript.contains("पर्याय अ: डोंगरावर"))
        assertTrue(mrScript.contains("पर्याय ब: शेतात"))
        assertTrue(mrScript.contains("पर्याय क: घरावर"))
        assertTrue(mrScript.contains("पर्याय ड: नदीत"))

        val enScript = com.example.viewmodel.BoliGuruViewModel.buildAudioVisualQuizScript(
            item = q,
            questionNumber = 2,
            language = LanguageRegistry.findByCode("en")
        )
        assertTrue(enScript.contains("Question 2."))
        assertTrue(enScript.contains("Option A:"))
        assertTrue(enScript.contains("Option D:"))
    }

    @Test
    fun boardTextbookRepository_serializesChaptersAndFindsMarathiAndEnglishPoems() {
        val chapters = listOf(
            com.example.data.textbook.TextbookChapterItem(
                number = 1,
                title = "पाऊस",
                type = "POEM",
                summary = "पावसाळ्यातील निसर्गाचे सुंदर वर्णन करणारी कविता.",
                keyLines = "टपटप थेंब पडती धरणीवर"
            ),
            com.example.data.textbook.TextbookChapterItem(
                number = 2,
                title = "चंदोबा चंदोबा भागलास का",
                type = "POEM",
                summary = "लहान मुलांची आवडती चंदोबाची कविता.",
                keyLines = "चंदोबा चंदोबा भागलास का"
            ),
            com.example.data.textbook.TextbookChapterItem(
                number = 3,
                title = "Water Cycle Adventure",
                type = "LESSON",
                summary = "How clouds form from sunlight and rain falls back to earth."
            )
        )

        val json = com.example.data.textbook.BoardTextbookRepository.serializeChapters(chapters)
        val restored = com.example.data.textbook.BoardTextbookRepository.parseChapters(json)
        assertEquals(3, restored.size)
        assertEquals("पाऊस", restored[0].title)
        assertEquals("POEM", restored[0].type)

        val book = com.example.data.local.DownloadedTextbookEntity(
            bookId = "MSBSHSE_cls3_marathi_mr",
            title = "मराठी बालभारती इयत्ता तिसरी",
            subject = "Marathi",
            classLevel = 3,
            boardCode = "MSBSHSE",
            boardName = "Maharashtra State Board",
            languageCode = "mr",
            publisher = "Balbharati",
            sourceUrl = "",
            officialPortalUrl = "https://cart.ebalbharati.in/BalBooks/ebook.aspx",
            localPdfPath = null,
            pageCount = 0,
            chaptersJson = json,
            isDownloaded = true,
            downloadedAtMillis = 1_700_000_000_000L
        )

        val marathiMatches = com.example.data.textbook.BoardTextbookRepository.searchChaptersAcrossBooks(
            books = listOf(book),
            query = "चंदोबा"
        )
        assertEquals(1, marathiMatches.size)
        assertEquals("चंदोबा चंदोबा भागलास का", marathiMatches.first().chapter.title)

        val englishMatches = com.example.data.textbook.BoardTextbookRepository.searchChaptersAcrossBooks(
            books = listOf(book),
            query = "water cycle"
        )
        assertEquals(1, englishMatches.size)
        assertEquals("Water Cycle Adventure", englishMatches.first().chapter.title)
    }

    @Test
    fun geminiQuotaResilience_detectsQuotaAndFailsOverBetweenModels() {
        com.example.data.ai.GeminiQuotaResilience.resetCooldownsForTesting()
        assertTrue(
            com.example.data.ai.GeminiQuotaResilience.isQuotaOrRateLimitError(
                RuntimeException("HTTP 429 RESOURCE_EXHAUSTED: Quota exceeded for model")
            )
        )
        assertEquals(
            listOf(
                com.example.data.ai.GeminiQuotaResilience.HIGH_VOLUME_MODEL,
                com.example.data.ai.GeminiQuotaResilience.STANDARD_FLASH_MODEL
            ),
            com.example.data.ai.GeminiQuotaResilience.orderedCandidateModels(preferFlashFirst = false)
        )

        // Marking flash-lite exhausted automatically promotes gemini-3.8-flash first
        com.example.data.ai.GeminiQuotaResilience.markModelQuotaExhausted(
            com.example.data.ai.GeminiQuotaResilience.HIGH_VOLUME_MODEL
        )
        assertEquals(
            com.example.data.ai.GeminiQuotaResilience.STANDARD_FLASH_MODEL,
            com.example.data.ai.GeminiQuotaResilience.orderedCandidateModels(preferFlashFirst = false).first()
        )
        com.example.data.ai.GeminiQuotaResilience.resetCooldownsForTesting()
    }
}

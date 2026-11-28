package com.example.data.ai

import android.net.Uri
import android.util.Log
import com.example.core.EducationBoard
import com.example.core.EducationBoardRegistry
import com.example.core.LanguageCapability
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "EduResourceFinder"
private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
private val URL_EXTRACT_REGEX = Regex("https?://[^\\s)\"'<>]+")
private val ALLOWED_YOUTUBE_HOSTS = setOf(
    "youtube.com",
    "www.youtube.com",
    "m.youtube.com",
    "youtu.be",
    "www.youtube-nocookie.com",
    "youtube-nocookie.com"
)

/**
 * Deterministic blocklist for obvious non-educational / distracting YouTube content.
 * Even before the AI cross-check gate runs, any candidate containing these terms is rejected.
 */
private val NON_EDUCATIONAL_BLOCK_KEYWORDS = listOf(
    "prank", "vlog", "gaming", "gameplay", "pubg", "bgmi", "free fire", "minecraft", "roblox",
    "trailer", "full movie", "movie scene", "movie clip", "bollywood song", "item song",
    "dj remix", "dj song", "remix", "whatsapp status", "status video", "reels", "roast",
    "standup comedy", "funny fails", "unboxing", "tiktok", "challenge", "reaction video",
    "meme", "gossip", "breaking news", "news live", "politics", "horror", "scary", "ghost",
    "wwe", "fight", "cricket highlights", "ipl highlights", "bigg boss", "serial episode",
    "troll", "gta ", "fortnite", "clickbait", "lottery", "betting", "casino"
)

/**
 * Higher-grade / competitive-exam keywords that should NEVER appear for Class 1-5 primary kids.
 */
private val HIGHER_GRADE_BLOCK_KEYWORDS = listOf(
    "class 9", "class 10", "class 11", "class 12",
    "std 9", "std 10", "std 11", "std 12",
    "9th class", "10th class", "11th class", "12th class",
    "ssc board", "hsc board", "jee ", "neet ", "upsc", "mpsc", "gate ", "iit ",
    "college lecture", "university", "b.sc", "m.sc", "engineering",
    "इयत्ता 9", "इयत्ता 10", "इयत्ता 11", "इयत्ता 12",
    "इयत्ता नववी", "इयत्ता दहावी", "दहावी बोर्ड", "बारावी"
)

data class CandidateVideo(
    val videoId: String,
    val title: String,
    val sourceUrl: String
)

data class VerifiedEducationalVideo(
    val videoId: String,
    val title: String,
    val educationalReason: String,
    val classLevel: Int
)

data class EducationalResourceResult(
    val youtubeVideoId: String? = null,
    val youtubeTitle: String = "",
    val verifiedVideos: List<VerifiedEducationalVideo> = emptyList(),
    val crossCheckVerified: Boolean = false,
    val rejectedCandidateCount: Int = 0,
    val classLevel: Int = 3,
    val boardShortName: String = "CBSE",
    val studySummary: String = "",
    val sourceTitles: List<String> = emptyList()
)

/**
 * Finds and strictly cross-checks free educational YouTube videos and kid-friendly study highlights
 * for an uploaded textbook photo or screenshot using keyless Firebase AI Logic.
 *
 * 3-Layer Child-Safety & Educational Cross-Check:
 * 1. Deterministic pre-filter rejects non-educational/distracting titles, YouTube Shorts, and
 *    Class 9-12 / competitive exam lectures.
 * 2. Dedicated Gemini JSON Cross-Check Gate verifies EVERY candidate video against 4 strict flags:
 *    (a) strictly educational, (b) directly matches the exact lesson topic, (c) appropriate for
 *    primary school Class 1-5 (`classLevel`), and (d) kid-safe & distraction-free.
 *    Fail-closed: unverified or hallucinated IDs are NEVER returned.
 * 3. Approved videos play ONLY inside a locked in-app embed player that blocks external navigation,
 *    covers YouTube's end-screen recommendations, and shows ONLY verified class+topic related videos.
 */
class EducationalResourceFinder {

    private fun buildSearchModel(modelName: String) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            tools = listOf(Tool.googleSearch())
        )

    private val crossCheckSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "verdicts" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "videoId" to Schema.string(description = "Exact 11-character YouTube video ID from the candidate list"),
                            "isEducational" to Schema.boolean(description = "True ONLY if strictly a school educational lesson, poem recitation, or kids learning story"),
                            "matchesExactTopic" to Schema.boolean(description = "True ONLY if directly related to the exact textbook topic/poem/story without drifting off-topic"),
                            "matchesClassLevel" to Schema.boolean(description = "True ONLY if suitable for Indian primary school Class 1-5 (reject Class 9-12, college, adult, or competitive exam videos)"),
                            "isKidSafeAndDistractionFree" to Schema.boolean(description = "True ONLY if completely free from movies, gaming, vlogs, pranks, clickbait, or entertainment distractions"),
                            "cleanTitle" to Schema.string(description = "Short, clean kid-friendly title in the target language"),
                            "educationalReason" to Schema.string(description = "Short 1-line note explaining how this video teaches this class and topic")
                        )
                    )
                )
            )
        )
    }

    private fun buildCrossCheckModel(modelName: String) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = crossCheckSchema
                temperature = 0.1f
            },
            systemInstruction = content {
                text(
                    """
                    |You are a strict primary-school (Class 1-5) educational safety reviewer for Boli-Guru.
                    |Your job is to cross-check candidate YouTube videos so children NEVER see non-educational,
                    |distracting, off-topic, or higher-grade videos.
                    |
                    |Strict Rules:
                    |1. Approve a candidate (all 4 booleans = true) ONLY if you are confident from its title and context
                    |   that it is genuinely educational (e.g. Balbharati/NCERT/SCERT/Diksha/primary teacher explanation,
                    |   kids poem recitation, or educational animated story), directly matches the given topic/poem/lesson,
                    |   and fits Class 1-5 primary school students.
                    |2. Reject (set relevant booleans to false) if it looks like entertainment, a movie song, vlog, gaming,
                    |   comedy, news, unrelated chapter, higher class (Class 8-12 / college / exam prep), or ambiguous/vague.
                    |3. NEVER invent new videoIds. Evaluate ONLY the exact videoIds provided in the candidate list.
                    """.trimMargin()
                )
            }
        )

    suspend fun findFreeResources(
        topic: String,
        subject: String,
        contentType: String,
        classLevel: Int,
        language: LanguageCapability,
        extractedSummary: String,
        educationBoard: EducationBoard = EducationBoardRegistry.findByCode(null)
    ): Result<EducationalResourceResult> {
        return try {
            val safeClass = classLevel.coerceIn(1, 5)
            val prompt = """
                |PRIORITY #1 INTERNET RESOURCE SEARCH:
                |Search Google and YouTube for up to 3 free, strictly educational YouTube videos AND official curriculum notes matching this EXACT student profile:
                |- School Class: Class $safeClass (Indian primary school)
                |- Education Board: ${educationBoard.fullName}
                |- Official Textbooks / Authority: ${educationBoard.textbookAuthority} (${educationBoard.stateOrCategory})
                |- Exact Title / Topic: $topic
                |- Type: $contentType (Poem / Story / Lesson)
                |- Subject: $subject
                |- Language: ${language.englishName} (${language.nativeName})
                |- Excerpt from textbook page or child's spoken story: ${extractedSummary.take(220)}
                |
                |Strict Search Rules:
                |1. FIRST prioritize genuine Class $safeClass ${educationBoard.shortName} (${educationBoard.textbookAuthority}) textbook videos, poem recitations, animated stories, or primary teacher explanations of "$topic".
                |2. Do NOT include entertainment clips, movie songs, YouTube Shorts, vlogs, gaming, or Class 8-12 lectures.
                |3. Include the exact YouTube watch URLs (https://www.youtube.com/watch?v=...) for up to 3 relevant educational videos on this exact topic, class, and board.
                |4. Also write 2-3 short, friendly sentences in balanced, everyday ${language.englishName} (${language.nativeName}) summarizing key curriculum points or fun facts from Google/textbook sources for Class $safeClass ${educationBoard.shortName}.
            """.trimMargin()

            val response = withTimeout(45_000L) {
                GeminiQuotaResilience.executeWithModelFallback("educationalResourceSearch") { modelName ->
                    buildSearchModel(modelName).generateContent(prompt)
                }
            }

            val rawText = response.text.orEmpty()
            val groundingChunks = response.candidates
                .firstOrNull()
                ?.groundingMetadata
                ?.groundingChunks
                .orEmpty()

            val candidatesById = linkedMapOf<String, CandidateVideo>()
            val sourceTitles = mutableListOf<String>()
            var preFilteredRejected = 0

            // Stage 1A: Collect candidate YouTube watch videos from verified Google Search grounding chunks
            for (chunk in groundingChunks) {
                val web = chunk.web ?: continue
                val uri = web.uri.orEmpty()
                val title = web.title.orEmpty().trim()
                if (title.isNotBlank() && title !in sourceTitles) {
                    sourceTitles.add(title)
                }
                val candidateId = extractSafeYouTubeVideoId(uri, allowShorts = false)
                if (candidateId != null && candidateId !in candidatesById) {
                    if (passesDeterministicEducationalFilter(title, uri, safeClass)) {
                        candidatesById[candidateId] = CandidateVideo(
                            videoId = candidateId,
                            title = title.ifBlank { topic },
                            sourceUrl = uri
                        )
                    } else {
                        preFilteredRejected++
                        Log.i(TAG, "Deterministic filter rejected YouTube candidate $candidateId ($title)")
                    }
                }
            }

            // Stage 1B: Also inspect explicit YouTube watch URLs in the grounded response text
            for (match in URL_EXTRACT_REGEX.findAll(rawText)) {
                val url = match.value
                val candidateId = extractSafeYouTubeVideoId(url, allowShorts = false) ?: continue
                if (candidateId !in candidatesById) {
                    if (passesDeterministicEducationalFilter(topic, url, safeClass)) {
                        candidatesById[candidateId] = CandidateVideo(
                            videoId = candidateId,
                            title = topic,
                            sourceUrl = url
                        )
                    } else {
                        preFilteredRejected++
                    }
                }
            }

            // Stage 2: Mandatory AI Educational & Topic Cross-Check Gate (fail-closed!)
            val candidateList = candidatesById.values.take(5)
            val (verifiedVideos, aiRejectedCount) = if (candidateList.isNotEmpty()) {
                crossCheckCandidates(
                    candidates = candidateList,
                    topic = topic,
                    subject = subject,
                    contentType = contentType,
                    classLevel = safeClass,
                    language = language,
                    extractedSummary = extractedSummary,
                    educationBoard = educationBoard
                )
            } else {
                emptyList<VerifiedEducationalVideo>() to 0
            }

            val primaryVideo = verifiedVideos.firstOrNull()

            // Clean raw URLs out of the kid-facing on-screen summary text
            val cleanSummary = rawText
                .replace(URL_EXTRACT_REGEX, "")
                .replace(Regex("\\[[^]]*]\\(\\)"), "")
                .replace(Regex("\\s{2,}"), " ")
                .trim()
                .take(420)

            Result.success(
                EducationalResourceResult(
                    youtubeVideoId = primaryVideo?.videoId,
                    youtubeTitle = primaryVideo?.title.orEmpty(),
                    verifiedVideos = verifiedVideos,
                    crossCheckVerified = verifiedVideos.isNotEmpty(),
                    rejectedCandidateCount = preFilteredRejected + aiRejectedCount,
                    classLevel = safeClass,
                    boardShortName = educationBoard.shortName,
                    studySummary = cleanSummary,
                    sourceTitles = sourceTitles.take(3)
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Educational resource search timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Educational resource search unavailable: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Stage-2 fail-closed cross-check: asks Gemini to strictly verify each discovered YouTube
     * candidate for educational authenticity, exact topic match, Class 1-5 level, and kid safety.
     * Any unapproved or hallucinated video ID is dropped.
     */
    private suspend fun crossCheckCandidates(
        candidates: List<CandidateVideo>,
        topic: String,
        subject: String,
        contentType: String,
        classLevel: Int,
        language: LanguageCapability,
        extractedSummary: String,
        educationBoard: EducationBoard
    ): Pair<List<VerifiedEducationalVideo>, Int> {
        val allowedCandidateMap = candidates.associateBy { it.videoId }
        return try {
            val candidateLines = candidates.joinToString("\n") { c ->
                "- videoId: ${c.videoId} | title: ${c.title} | url: ${c.sourceUrl}"
            }
            val checkPrompt = """
                |Cross-check these candidate YouTube videos for a Class $classLevel Indian primary student:
                |- Education Board: ${educationBoard.fullName} (${educationBoard.textbookAuthority})
                |- Target Topic: $topic
                |- Content Type: $contentType
                |- Subject: $subject
                |- Language: ${language.englishName} (${language.nativeName})
                |- Textbook Excerpt: ${extractedSummary.take(200)}
                |
                |Candidates to verify:
                |$candidateLines
                |
                |Return a JSON verdict for EVERY videoId above. Be strict: reject anything off-topic, non-educational, or for higher classes.
            """.trimMargin()

            val checkResponse = withTimeout(25_000L) {
                GeminiQuotaResilience.executeWithModelFallback("educationalResourceCrossCheck") { modelName ->
                    buildCrossCheckModel(modelName).generateContent(checkPrompt)
                }
            }
            val payload = checkResponse.text.orEmpty()
            val root = JSONObject(payload)
            val verdictsArray = root.optJSONArray("verdicts")

            val approved = mutableListOf<VerifiedEducationalVideo>()
            val seenIds = mutableSetOf<String>()

            if (verdictsArray != null) {
                for (i in 0 until verdictsArray.length()) {
                    val item = verdictsArray.optJSONObject(i) ?: continue
                    val safeId = validateYouTubeVideoId(item.optString("videoId", "")) ?: continue
                    // Anti-hallucination check: must be one of our originally discovered candidates
                    val original = allowedCandidateMap[safeId] ?: continue
                    if (safeId in seenIds) continue
                    seenIds.add(safeId)

                    val isEducational = item.optBoolean("isEducational", false)
                    val matchesExactTopic = item.optBoolean("matchesExactTopic", false)
                    val matchesClassLevel = item.optBoolean("matchesClassLevel", false)
                    val isKidSafe = item.optBoolean("isKidSafeAndDistractionFree", false)
                    val cleanTitle = item.optString("cleanTitle", "").trim()
                    val educationalReason = item.optString("educationalReason", "").trim()

                    val allChecksPassed = isEducational &&
                        matchesExactTopic &&
                        matchesClassLevel &&
                        isKidSafe &&
                        passesDeterministicEducationalFilter(cleanTitle, original.sourceUrl, classLevel)

                    if (allChecksPassed) {
                        approved.add(
                            VerifiedEducationalVideo(
                                videoId = safeId,
                                title = cleanTitle.ifBlank { original.title }.take(90),
                                educationalReason = educationalReason.ifBlank {
                                    "Class $classLevel • $topic"
                                }.take(110),
                                classLevel = classLevel
                            )
                        )
                    } else {
                        Log.i(TAG, "Cross-check rejected candidate $safeId (${original.title})")
                    }
                }
            }

            val rejectedCount = (candidates.size - approved.size).coerceAtLeast(0)
            approved.take(3) to rejectedCount
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Fail-closed: if cross-check cannot verify safety/relevance, play NO YouTube video
            Log.w(TAG, "Educational video cross-check failed (fail-closed, hiding unverified videos)", e)
            emptyList<VerifiedEducationalVideo>() to candidates.size
        }
    }

    companion object {
        /**
         * Deterministic educational & grade-level pre-filter.
         * Rejects YouTube Shorts, obvious non-educational/distracting titles, and higher-class
         * (Class 9-12 / college / exam prep) videos when teaching Class 1-5 students.
         */
        fun passesDeterministicEducationalFilter(
            title: String,
            sourceUrl: String,
            classLevel: Int = 3
        ): Boolean {
            val lowerUrl = sourceUrl.lowercase()
            if (lowerUrl.contains("/shorts/")) return false

            val lowerTitle = title.lowercase()
            if (NON_EDUCATIONAL_BLOCK_KEYWORDS.any { lowerTitle.contains(it) }) {
                return false
            }
            if (classLevel in 1..5 && HIGHER_GRADE_BLOCK_KEYWORDS.any { lowerTitle.contains(it) }) {
                return false
            }
            return true
        }

        /**
         * Strictly validates and extracts an 11-character YouTube video ID from an HTTPS YouTube URL.
         * Rejects non-HTTPS schemes, untrusted domains, malformed IDs, and (by default) Shorts.
         */
        fun extractSafeYouTubeVideoId(rawUrl: String, allowShorts: Boolean = false): String? {
            val cleaned = rawUrl.trim().trimEnd('.', ',', ';', ')', ']')
            if (!cleaned.startsWith("https://", ignoreCase = true) &&
                !cleaned.startsWith("http://", ignoreCase = true)
            ) {
                return null
            }

            val parsed = runCatching { Uri.parse(cleaned) }.getOrNull() ?: return null
            val host = parsed.host?.lowercase() ?: return null
            if (host !in ALLOWED_YOUTUBE_HOSTS) return null

            val firstSeg = parsed.pathSegments.firstOrNull()
            if (!allowShorts && firstSeg == "shorts") return null

            val candidate = when {
                host == "youtu.be" -> firstSeg
                firstSeg == "watch" -> parsed.getQueryParameter("v")
                firstSeg == "embed" -> parsed.pathSegments.getOrNull(1)
                firstSeg == "shorts" -> parsed.pathSegments.getOrNull(1)
                else -> parsed.getQueryParameter("v")
            }?.trim()

            return candidate?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
        }

        /**
         * Pure-JVM helper for unit testing without Android Uri dependency.
         */
        fun extractSafeYouTubeVideoIdPure(rawUrl: String, allowShorts: Boolean = false): String? {
            val cleaned = rawUrl.trim().trimEnd('.', ',', ';', ')', ']')
            val lower = cleaned.lowercase()
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null

            val withoutScheme = cleaned.substringAfter("://")
            val host = withoutScheme.substringBefore("/").substringBefore("?").lowercase()
            if (host !in ALLOWED_YOUTUBE_HOSTS) return null

            val pathAndQuery = withoutScheme.substringAfter("/", "")
            val path = pathAndQuery.substringBefore("?")
            val query = pathAndQuery.substringAfter("?", "")

            if (!allowShorts && path.startsWith("shorts/")) return null

            val candidate = when {
                host == "youtu.be" -> path.substringBefore("/")
                path.startsWith("embed/") -> path.removePrefix("embed/").substringBefore("/")
                path.startsWith("shorts/") -> path.removePrefix("shorts/").substringBefore("/")
                else -> query.split("&")
                    .firstOrNull { it.startsWith("v=") }
                    ?.removePrefix("v=")
            }?.trim()

            return candidate?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
        }

        fun validateYouTubeVideoId(videoId: String): String? {
            return videoId.trim().takeIf { YOUTUBE_ID_REGEX.matches(it) }
        }

        fun buildLockedEmbedUrl(videoId: String): String? {
            val safeId = validateYouTubeVideoId(videoId) ?: return null
            return "https://www.youtube-nocookie.com/embed/$safeId?rel=0&modestbranding=1&playsinline=1&fs=0&iv_load_policy=3&disablekb=1"
        }

        /**
         * Verifies that a WebView navigation target strictly stays on the single locked
         * `youtube-nocookie.com/embed/<safeVideoId>` page, preventing any escape to the
         * YouTube app, related videos, or external browser URLs.
         */
        fun isAllowedLockedEmbedUrl(targetUrl: String, safeVideoId: String): Boolean {
            val validId = validateYouTubeVideoId(safeVideoId) ?: return false
            val trimmed = targetUrl.trim()
            if (!trimmed.startsWith("https://www.youtube-nocookie.com/embed/")) return false
            val afterEmbed = trimmed.removePrefix("https://www.youtube-nocookie.com/embed/")
            val pathPart = afterEmbed.substringBefore("?").substringBefore("#")
            return pathPart == validId
        }

        /**
         * Builds a locked HTML shell using the official YouTube IFrame Player API pointing at
         * `youtube-nocookie.com`. Enforces two strict in-player anti-drift locks:
         * 1. If the player ever tries to switch to a different video ID (e.g. channel suggestion),
         *    it immediately snaps back to `safeVideoId`.
         * 2. When playback finishes (`ENDED`), a full-screen replay overlay immediately covers
         *    YouTube's end-screen "More Videos" grid so children cannot click off-topic videos.
         */
        fun buildLockedPlayerHtml(videoId: String): String? {
            val safeId = validateYouTubeVideoId(videoId) ?: return null
            return """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                  <style>
                    html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; font-family: sans-serif; }
                    #player { width: 100%; height: 100%; }
                    #cover {
                      display: none; position: fixed; inset: 0; z-index: 999;
                      background: rgba(18, 22, 32, 0.94); color: #fff;
                      flex-direction: column; align-items: center; justify-content: center;
                      text-align: center; padding: 16px; box-sizing: border-box;
                    }
                    #cover h3 { margin: 0 0 8px 0; font-size: 16px; }
                    #cover p { margin: 0 0 14px 0; font-size: 13px; color: #dbe7f0; }
                    #replayBtn {
                      background: #F59E0B; color: #1a1200; border: none; border-radius: 999px;
                      padding: 10px 22px; font-size: 14px; font-weight: bold; cursor: pointer;
                    }
                  </style>
                </head>
                <body>
                  <div id="player"></div>
                  <div id="cover">
                    <h3 id="coverTitle">Lesson Video Complete!</h3>
                    <p id="coverSub">Tap Replay to watch again, or pick another verified class video below.</p>
                    <button id="replayBtn" onclick="replayLocked()">Replay Video</button>
                  </div>
                  <script src="https://www.youtube.com/iframe_api"></script>
                  <script>
                    var LOCKED_ID = "$safeId";
                    var player = null;
                    function onYouTubeIframeAPIReady() {
                      player = new YT.Player('player', {
                        host: 'https://www.youtube-nocookie.com',
                        videoId: LOCKED_ID,
                        width: '100%',
                        height: '100%',
                        playerVars: {
                          rel: 0,
                          modestbranding: 1,
                          playsinline: 1,
                          fs: 0,
                          iv_load_policy: 3,
                          disablekb: 1,
                          origin: 'https://www.youtube-nocookie.com'
                        },
                        events: {
                          onStateChange: onPlayerStateChange,
                          onError: onPlayerError
                        }
                      });
                    }
                    function onPlayerStateChange(event) {
                      try {
                        var data = player && player.getVideoData ? player.getVideoData() : null;
                        if (data && data.video_id && data.video_id !== LOCKED_ID) {
                          player.stopVideo();
                          player.cueVideoById(LOCKED_ID);
                          return;
                        }
                      } catch (e) {}
                      var cover = document.getElementById('cover');
                      if (event.data === YT.PlayerState.ENDED) {
                        document.getElementById('coverTitle').innerText = 'Lesson Video Complete!';
                        document.getElementById('coverSub').innerText = 'Tap Replay or choose another verified class video below.';
                        document.getElementById('replayBtn').style.display = 'inline-block';
                        cover.style.display = 'flex';
                      } else if (event.data === YT.PlayerState.PLAYING) {
                        cover.style.display = 'none';
                      }
                    }
                    function onPlayerError() {
                      var cover = document.getElementById('cover');
                      document.getElementById('coverTitle').innerText = 'Video Unavailable In-App';
                      document.getElementById('coverSub').innerText = 'Watch another verified class video below or the animated Boli-Guru story!';
                      document.getElementById('replayBtn').style.display = 'none';
                      cover.style.display = 'flex';
                    }
                    function replayLocked() {
                      if (player) {
                        document.getElementById('cover').style.display = 'none';
                        player.seekTo(0, true);
                        player.playVideo();
                      }
                    }
                  </script>
                </body>
                </html>
            """.trimIndent()
        }
    }
}

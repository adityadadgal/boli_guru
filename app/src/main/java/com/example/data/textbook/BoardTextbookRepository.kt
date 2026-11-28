package com.example.data.textbook

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.example.core.EducationBoard
import com.example.core.LanguageCapability
import com.example.data.ai.GeminiQuotaResilience
import com.example.data.local.DownloadedTextbookEntity
import com.example.data.local.OfflineLearningDao
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "BoardTextbookRepo"
private val PDF_URL_REGEX = Regex("https?://[^\\s\"'<>()]+\\.pdf(?:\\?[^\\s\"'<>()]*)?", RegexOption.IGNORE_CASE)

data class TextbookChapterItem(
    val number: Int,
    val title: String,
    val type: String, // POEM, STORY, LESSON
    val summary: String,
    val keyLines: String = ""
)

data class PoemSearchMatch(
    val book: DownloadedTextbookEntity,
    val chapter: TextbookChapterItem
)

/**
 * Discovers, downloads, stores offline, and searches official free Class 1-5 school textbooks
 * for all 36 Indian School Education Boards (eBalbharati, NCERT, DIKSHA, State SCERTs).
 */
class BoardTextbookRepository(
    private val context: Context,
    private val dao: OfflineLearningDao
) {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private fun buildSearchModel(modelName: String) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            tools = listOf(Tool.googleSearch())
        )

    private val catalogSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "books" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(description = "Official textbook name, e.g. Marathi Balbharati Class 3"),
                            "subject" to Schema.string(description = "Subject name such as Marathi, English, Mathematics, EVS, Hindi"),
                            "publisher" to Schema.string(description = "Official publisher e.g. Balbharati, NCERT, SCERT"),
                            "directPdfUrl" to Schema.string(description = "Verified direct HTTPS .pdf URL if found in search, otherwise empty string"),
                            "sampleChapters" to Schema.array(
                                items = Schema.obj(
                                    properties = mapOf(
                                        "number" to Schema.integer(),
                                        "title" to Schema.string(),
                                        "type" to Schema.string(description = "POEM, STORY, or LESSON"),
                                        "summary" to Schema.string(description = "Simple 1-2 line kid-friendly summary")
                                    )
                                )
                            )
                        )
                    )
                )
            )
        )
    }

    private fun buildCatalogFormatModel(modelName: String) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = catalogSchema
                temperature = 0.2f
            }
        )

    private val chapterPackSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "chapters" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "number" to Schema.integer(),
                            "title" to Schema.string(description = "Exact poem, story, or chapter title in the textbook language"),
                            "type" to Schema.string(description = "POEM, STORY, or LESSON"),
                            "summary" to Schema.string(description = "Simple Class 1-5 explanation in the child's language"),
                            "keyLines" to Schema.string(description = "Short recitation cue, opening lines, or key takeaway for the child")
                        )
                    )
                )
            )
        )
    }

    private fun buildChapterPackModel(modelName: String) =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chapterPackSchema
                temperature = 0.2f
            }
        )

    fun observeTextbooks(boardCode: String, classLevel: Int): Flow<List<DownloadedTextbookEntity>> =
        dao.observeTextbooksForBoardAndClass(boardCode, classLevel)

    fun observeAllDownloadedTextbooks(): Flow<List<DownloadedTextbookEntity>> =
        dao.observeAllTextbooks()

    fun officialPortalUrlForBoard(board: EducationBoard): String = when (board.code.uppercase()) {
        "MSBSHSE" -> "https://cart.ebalbharati.in/BalBooks/ebook.aspx"
        "CBSE" -> "https://ncert.nic.in/textbook.php"
        "GSEB" -> "https://www.gseb.org/"
        "TNSCERT" -> "https://textbookcorp.tn.gov.in/"
        "KSEAB" -> "https://ktbs.kar.nic.in/"
        "KBPE" -> "https://samagra.kite.kerala.gov.in/"
        "BSEB" -> "https://bstbpc.gov.in/"
        "RBSE" -> "https://rajeduboard.rajasthan.gov.in/"
        "WBBSE" -> "https://banglarshiksha.wb.gov.in/"
        "UPMSP" -> "https://diksha.gov.in/up/"
        "MPBSE" -> "https://diksha.gov.in/mp/"
        else -> "https://diksha.gov.in/"
    }

    /**
     * Discovers all official Class (1-5) textbooks available online for the student's selected
     * Education Board and Language via Google Search grounding and saves the catalog in Room.
     */
    suspend fun discoverBoardTextbooks(
        board: EducationBoard,
        classLevel: Int,
        language: LanguageCapability
    ): Result<List<DownloadedTextbookEntity>> = withContext(Dispatchers.IO) {
        try {
            val portalUrl = officialPortalUrlForBoard(board)
            val searchPrompt = buildString {
                append("Find the official free government school textbooks available online for ")
                append("Class $classLevel (${board.fullName}, publisher: ${board.textbookAuthority}), ")
                append("medium/language: ${language.englishName} (${language.nativeName}). ")
                append("List all core subjects (Mother Tongue / ${language.englishName}, English, Mathematics, EVS / Science, Hindi) ")
                append("with their official textbook titles, any direct official free PDF download URLs ")
                append("(from ${board.textbookAuthority}, ncert.nic.in, ebalbharati.in, diksha.gov.in, or official state SCERT sites), ")
                append("and 4-6 real poems, stories, or lessons from each book.")
            }

            val groundedText = runCatching {
                withTimeout(45_000L) {
                    GeminiQuotaResilience.executeWithModelFallback("discoverBoardTextbooks_search") { modelName ->
                        buildSearchModel(modelName).generateContent(searchPrompt).text.orEmpty()
                    }
                }
            }.getOrDefault("")

            val extractedPdfUrls = PDF_URL_REGEX.findAll(groundedText)
                .map { it.value.trimEnd('.', ',', ';') }
                .distinct()
                .toList()

            val formatPrompt = buildString {
                append("Build the official textbook catalog JSON for Class $classLevel ${board.fullName} ")
                append("(${board.textbookAuthority}, medium: ${language.englishName} / ${language.nativeName}).\n")
                append("Include 4 to 6 main school textbooks (Language, English, Mathematics, EVS/Science, Hindi if applicable).\n")
                append("For directPdfUrl, ONLY include a real .pdf URL explicitly present in the research notes below; otherwise leave directPdfUrl as empty string.\n")
                append("Write sampleChapters titles and summaries in clear, child-friendly Class $classLevel ${language.englishName} (${language.nativeName}).\n\n")
                if (extractedPdfUrls.isNotEmpty()) {
                    append("Verified PDF links found: ${extractedPdfUrls.joinToString(", ")}\n\n")
                }
                if (groundedText.isNotBlank()) {
                    append("Research notes:\n$groundedText")
                }
            }

            val formattedJson = withTimeout(45_000L) {
                GeminiQuotaResilience.executeWithModelFallback("discoverBoardTextbooks_format") { modelName ->
                    buildCatalogFormatModel(modelName).generateContent(formatPrompt).text.orEmpty()
                }
            }

            val existing = dao.getTextbooksForBoardAndClass(board.code, classLevel)
                .associateBy { it.bookId }

            val parsedBooks = parseCatalogJson(
                rawJson = formattedJson,
                board = board,
                classLevel = classLevel,
                languageCode = language.code,
                officialPortalUrl = portalUrl,
                existingById = existing
            )

            if (parsedBooks.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Could not find textbooks for Class $classLevel (${board.shortName}). Please try again.")
                )
            }

            dao.upsertTextbooks(parsedBooks)
            Result.success(parsedBooks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Textbook discovery failed", e)
            Result.failure(GeminiQuotaResilience.formatUserFriendlyException(e))
        }
    }

    /**
     * Downloads a textbook for offline use:
     * 1) If a direct public PDF URL is present, streams and verifies the real PDF file to app storage
     *    and reads its exact page count via Android's PdfRenderer.
     * 2) Fetches and caches the full offline Poem/Story/Chapter Index for this exact book in Room
     *    so the student can search any poem/story name instantly even offline.
     */
    suspend fun downloadTextbook(
        book: DownloadedTextbookEntity,
        board: EducationBoard,
        language: LanguageCapability,
        onStatus: (String) -> Unit = {}
    ): Result<DownloadedTextbookEntity> = withContext(Dispatchers.IO) {
        try {
            var localPdfPath = book.localPdfPath
            var pageCount = book.pageCount

            if (book.sourceUrl.startsWith("https://") &&
                book.sourceUrl.contains(".pdf", ignoreCase = true) &&
                (localPdfPath.isNullOrBlank() || !File(localPdfPath).exists())
            ) {
                onStatus("Downloading PDF for ${book.title}...")
                val pdfResult = downloadPdfToAppStorage(book.bookId, book.sourceUrl)
                if (pdfResult != null) {
                    localPdfPath = pdfResult.first
                    pageCount = pdfResult.second
                }
            }

            onStatus("Saving offline poems & chapters for ${book.title}...")
            val packJsonText = withTimeout(45_000L) {
                GeminiQuotaResilience.executeWithModelFallback("downloadTextbook_chapters") { modelName ->
                    buildChapterPackModel(modelName).generateContent(
                        "Build the structured JSON list of 8 to 14 real official chapters, poems, and stories for the textbook " +
                            "\"${book.title}\" (Subject: ${book.subject}, Class ${book.classLevel}, ${board.fullName}, Publisher: ${book.publisher}). " +
                            "Write exact titles, simple Class ${book.classLevel} summaries, and short recitation/key lines in natural " +
                            "${language.englishName} (${language.nativeName})."
                    ).text.orEmpty()
                }
            }

            val parsedChapters = parseChaptersFromJson(packJsonText)
            val finalChaptersJson = if (parsedChapters.isNotEmpty()) {
                serializeChapters(parsedChapters)
            } else {
                book.chaptersJson
            }

            val updated = book.copy(
                localPdfPath = localPdfPath,
                pageCount = pageCount,
                chaptersJson = finalChaptersJson,
                isDownloaded = true,
                downloadedAtMillis = System.currentTimeMillis()
            )
            dao.upsertTextbook(updated)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Textbook download failed for ${book.title}", e)
            Result.failure(GeminiQuotaResilience.formatUserFriendlyException(e))
        }
    }

    /**
     * Imports a user-selected official textbook PDF via zero-permission SAF (`OpenDocument`)
     * into app-private storage so the child can read pages and run Boli-Guru Voice-Over/Quiz on any page.
     */
    suspend fun importLocalPdf(
        uri: Uri,
        displayTitle: String,
        subject: String,
        board: EducationBoard,
        classLevel: Int,
        languageCode: String
    ): Result<DownloadedTextbookEntity> = withContext(Dispatchers.IO) {
        try {
            val cleanTitle = displayTitle.removeSuffix(".pdf").removeSuffix(".PDF").trim()
                .ifBlank { "Class $classLevel ${board.shortName} Textbook" }
            val bookId = "local_${board.code}_cls${classLevel}_${System.currentTimeMillis()}"
            val outDir = File(context.filesDir, "textbooks").apply { mkdirs() }
            val outFile = File(outDir, "$bookId.pdf")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Could not open selected PDF file."))

            if (!isValidPdfFile(outFile)) {
                outFile.delete()
                return@withContext Result.failure(IllegalStateException("Selected file is not a valid PDF document."))
            }

            val pages = countPdfPages(outFile)
            val entity = DownloadedTextbookEntity(
                bookId = bookId,
                title = cleanTitle,
                subject = subject.ifBlank { "Textbook PDF" },
                classLevel = classLevel,
                boardCode = board.code,
                boardName = board.shortName,
                languageCode = languageCode,
                publisher = board.textbookAuthority,
                sourceUrl = "",
                officialPortalUrl = officialPortalUrlForBoard(board),
                localPdfPath = outFile.absolutePath,
                pageCount = pages,
                chaptersJson = "[]",
                isDownloaded = true,
                downloadedAtMillis = System.currentTimeMillis()
            )
            dao.upsertTextbook(entity)
            Result.success(entity)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Local PDF import failed", e)
            Result.failure(e)
        }
    }

    /**
     * Renders a single page from a downloaded/imported textbook PDF into a crisp Bitmap
     * using Android's built-in PdfRenderer (zero extra dependencies).
     */
    suspend fun renderPdfPage(localPdfPath: String, pageIndex: Int): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(localPdfPath)
        if (!file.exists()) return@withContext null
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) return@use null
                    val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIndex).use { page ->
                        val scale = 2.0f
                        val width = (page.width * scale).toInt().coerceIn(320, 1440)
                        val height = (page.height * scale).toInt().coerceIn(420, 2048)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.onFailure {
            Log.e(TAG, "Failed to render PDF page $pageIndex", it)
        }.getOrNull()
    }

    suspend fun deleteTextbook(book: DownloadedTextbookEntity) = withContext(Dispatchers.IO) {
        book.localPdfPath?.let { path ->
            runCatching { File(path).delete() }
        }
        dao.deleteTextbookById(book.bookId)
    }

    private fun downloadPdfToAppStorage(bookId: String, url: String): Pair<String, Int>? {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "BoliGuru-Android/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body ?: return@use null
                val outDir = File(context.filesDir, "textbooks").apply { mkdirs() }
                val outFile = File(outDir, "$bookId.pdf")
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                }
                if (!isValidPdfFile(outFile)) {
                    outFile.delete()
                    return@use null
                }
                val pages = countPdfPages(outFile)
                if (pages <= 0) {
                    outFile.delete()
                    return@use null
                }
                outFile.absolutePath to pages
            }
        }.onFailure {
            Log.w(TAG, "Direct PDF download unavailable for $url: ${it.message}")
        }.getOrNull()
    }

    private fun isValidPdfFile(file: File): Boolean {
        if (!file.exists() || file.length() < 5) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(5)
                val read = input.read(header)
                read == 5 && String(header, Charsets.US_ASCII) == "%PDF-"
            }
        }.getOrDefault(false)
    }

    private fun countPdfPages(file: File): Int {
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        }.getOrDefault(0)
    }

    private fun parseCatalogJson(
        rawJson: String,
        board: EducationBoard,
        classLevel: Int,
        languageCode: String,
        officialPortalUrl: String,
        existingById: Map<String, DownloadedTextbookEntity>
    ): List<DownloadedTextbookEntity> {
        val obj = runCatching {
            val trimmed = rawJson.trim()
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            if (start >= 0 && end > start) JSONObject(trimmed.substring(start, end + 1)) else JSONObject()
        }.getOrDefault(JSONObject())

        val arr = obj.optJSONArray("books") ?: return emptyList()
        val result = mutableListOf<DownloadedTextbookEntity>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val title = item.optString("title", "").trim()
            val subject = item.optString("subject", "").trim().ifBlank { "General" }
            if (title.isBlank()) continue
            val publisher = item.optString("publisher", "").trim().ifBlank { board.textbookAuthority }
            val rawPdfUrl = item.optString("directPdfUrl", "").trim()
            val safePdfUrl = if (rawPdfUrl.startsWith("https://") && rawPdfUrl.contains(".pdf", ignoreCase = true)) {
                rawPdfUrl
            } else {
                ""
            }

            val slug = subject.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "book_$i" }
            val bookId = "${board.code}_cls${classLevel}_${slug}_$languageCode"
            val existing = existingById[bookId]

            val sampleChapters = mutableListOf<TextbookChapterItem>()
            val chaptersArr = item.optJSONArray("sampleChapters")
            if (chaptersArr != null) {
                for (c in 0 until chaptersArr.length()) {
                    val ch = chaptersArr.optJSONObject(c) ?: continue
                    val chTitle = ch.optString("title", "").trim()
                    if (chTitle.isBlank()) continue
                    sampleChapters.add(
                        TextbookChapterItem(
                            number = ch.optInt("number", c + 1),
                            title = chTitle,
                            type = ch.optString("type", "LESSON").uppercase(),
                            summary = ch.optString("summary", "").trim()
                        )
                    )
                }
            }

            val mergedChaptersJson = if (existing != null && parseChapters(existing.chaptersJson).size > sampleChapters.size) {
                existing.chaptersJson
            } else {
                serializeChapters(sampleChapters)
            }

            result.add(
                DownloadedTextbookEntity(
                    bookId = bookId,
                    title = title,
                    subject = subject,
                    classLevel = classLevel,
                    boardCode = board.code,
                    boardName = board.shortName,
                    languageCode = languageCode,
                    publisher = publisher,
                    sourceUrl = safePdfUrl.ifBlank { existing?.sourceUrl.orEmpty() },
                    officialPortalUrl = officialPortalUrl,
                    localPdfPath = existing?.localPdfPath,
                    pageCount = existing?.pageCount ?: 0,
                    chaptersJson = mergedChaptersJson,
                    isDownloaded = existing?.isDownloaded == true,
                    downloadedAtMillis = existing?.downloadedAtMillis ?: System.currentTimeMillis()
                )
            )
        }
        return result
    }

    private fun parseChaptersFromJson(rawJson: String): List<TextbookChapterItem> {
        val obj = runCatching {
            val trimmed = rawJson.trim()
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            if (start >= 0 && end > start) JSONObject(trimmed.substring(start, end + 1)) else JSONObject()
        }.getOrDefault(JSONObject())

        val arr = obj.optJSONArray("chapters") ?: return emptyList()
        val list = mutableListOf<TextbookChapterItem>()
        for (i in 0 until arr.length()) {
            val ch = arr.optJSONObject(i) ?: continue
            val title = ch.optString("title", "").trim()
            if (title.isBlank()) continue
            list.add(
                TextbookChapterItem(
                    number = ch.optInt("number", i + 1),
                    title = title,
                    type = ch.optString("type", "LESSON").uppercase(),
                    summary = ch.optString("summary", "").trim(),
                    keyLines = ch.optString("keyLines", "").trim()
                )
            )
        }
        return list
    }

    companion object {
        private val chapterListAdapter by lazy {
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
            val listType = Types.newParameterizedType(List::class.java, TextbookChapterItem::class.java)
            moshi.adapter<List<TextbookChapterItem>>(listType)
        }

        fun parseChapters(chaptersJson: String): List<TextbookChapterItem> {
            if (chaptersJson.isBlank() || chaptersJson == "[]") return emptyList()
            return runCatching {
                chapterListAdapter.fromJson(chaptersJson)
                    ?.filter { it.title.isNotBlank() }
                    .orEmpty()
            }.getOrDefault(emptyList())
        }

        fun serializeChapters(chapters: List<TextbookChapterItem>): String {
            if (chapters.isEmpty()) return "[]"
            return runCatching {
                chapterListAdapter.toJson(chapters)
            }.getOrDefault("[]")
        }

        /**
         * Searches across all books for a poem, story, or chapter title (Unicode-safe for Marathi,
         * Hindi, English, and regional scripts).
         */
        fun searchChaptersAcrossBooks(
            books: List<DownloadedTextbookEntity>,
            query: String
        ): List<PoemSearchMatch> {
            val q = query.trim().lowercase()
            if (q.isBlank()) return emptyList()
            val tokens = q.split(Regex("\\s+")).filter { it.length >= 2 }
            val matches = mutableListOf<PoemSearchMatch>()
            books.forEach { book ->
                val chapters = parseChapters(book.chaptersJson)
                chapters.forEach { chapter ->
                    val haystack = "${chapter.title} ${chapter.summary} ${chapter.keyLines} ${book.subject} ${book.title}".lowercase()
                    val directMatch = haystack.contains(q)
                    val tokenMatch = tokens.isNotEmpty() && tokens.all { haystack.contains(it) }
                    if (directMatch || tokenMatch) {
                        matches.add(PoemSearchMatch(book = book, chapter = chapter))
                    }
                }
            }
            return matches
        }
    }
}

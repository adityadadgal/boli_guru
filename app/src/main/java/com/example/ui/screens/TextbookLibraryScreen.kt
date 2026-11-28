package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.EducationBoard
import com.example.core.LanguageCapability
import com.example.data.ai.SpeechListeningStatus
import com.example.data.ai.SpeechRecognitionState
import com.example.data.ai.VoicePlaybackState
import com.example.data.local.DownloadedTextbookEntity
import com.example.data.textbook.BoardTextbookRepository
import com.example.data.textbook.PoemSearchMatch
import com.example.data.textbook.TextbookChapterItem
import com.example.ui.components.VoicePlaybackControlBar
import com.example.ui.theme.BerryContainer
import com.example.ui.theme.BerryPlum
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldContainer
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.OnBerryContainer
import com.example.ui.theme.OnPeacockContainer
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal
import com.example.ui.theme.TurmericContainer
import com.example.ui.theme.TurmericGold
import com.example.viewmodel.TextbookLibraryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextbookLibraryScreen(
    state: TextbookLibraryUiState,
    classLevel: Int,
    board: EducationBoard,
    language: LanguageCapability,
    isOnline: Boolean,
    officialPortalUrl: String,
    playbackState: VoicePlaybackState,
    speechState: SpeechRecognitionState,
    onBack: () -> Unit,
    onAutoDiscoverIfEmpty: () -> Unit,
    onDiscoverBooks: () -> Unit,
    onDownloadBook: (DownloadedTextbookEntity) -> Unit,
    onDownloadAllBooks: () -> Unit,
    onImportLocalPdf: (Uri, String) -> Unit,
    onDeleteBook: (DownloadedTextbookEntity) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onStopVoiceSearch: () -> Unit,
    onSpeakChapter: (DownloadedTextbookEntity, TextbookChapterItem) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplaySpeaking: () -> Unit,
    onQuizChapter: (DownloadedTextbookEntity, TextbookChapterItem) -> Unit,
    onAskLiveTeacherAboutQuery: (String) -> Unit,
    onOpenPdfReader: (DownloadedTextbookEntity) -> Unit,
    onNavigatePdfPage: (Int) -> Unit,
    onClosePdfReader: () -> Unit,
    onExplainActivePdfPage: () -> Unit,
    onQuizActivePdfPage: () -> Unit
) {
    val context = LocalContext.current
    val expandedBooks = remember { mutableStateMapOf<String, Boolean>() }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = resolveDisplayFileName(context, uri)
            onImportLocalPdf(uri, fileName)
        }
    }

    LaunchedEffect(classLevel, board.code) {
        onAutoDiscoverIfEmpty()
    }

    val downloadedCount = remember(state.books) {
        state.books.count { it.isDownloaded }
    }

    if (state.activePdfBook != null) {
        PdfPageReaderDialog(
            state = state,
            onPrevPage = { onNavigatePdfPage(-1) },
            onNextPage = { onNavigatePdfPage(1) },
            onExplainPage = onExplainActivePdfPage,
            onQuizPage = onQuizActivePdfPage,
            onDismiss = onClosePdfReader
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "My Textbooks",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Class $classLevel • ${board.shortName} (${language.nativeName})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("textbook_library_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Home"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onDiscoverBooks,
                        enabled = !state.isDiscovering && !state.isDownloadingAll,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("textbook_library_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh Class $classLevel books",
                            tint = PeacockTeal
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                // Hero Board + Class Download Banner
                item {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = Color.Transparent,
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(PeacockTeal, Color(0xFF0B6E7D))
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "CLASS $classLevel • ${board.textbookAuthority.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = TurmericGold
                                ) {
                                    Text(
                                        text = "$downloadedCount/${state.books.size} Offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF3E2200),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Download All Class $classLevel Books & Find Any Poem Offline",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Save official ${board.shortName} books once. Then speak or type any poem or story name to listen, read, or play a quiz anytime!",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = onDownloadAllBooks,
                                    enabled = !state.isDownloadingAll && !state.isDiscovering && isOnline,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MarigoldPrimary,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("textbook_library_download_all_button")
                                ) {
                                    if (state.isDownloadingAll) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Downloading...", maxLines = 1)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.CloudDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (state.books.isEmpty()) "Find & Download All" else "Download All",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("textbook_library_import_pdf_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.UploadFile,
                                        contentDescription = "Import PDF textbook",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Import PDF")
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(officialPortalUrl))
                                            )
                                        }
                                    },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("textbook_library_official_portal_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Free ${board.textbookAuthority} PDF Portal",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }

                // Voice playback controls if speaking a poem/chapter
                item {
                    VoicePlaybackControlBar(
                        playbackState = playbackState,
                        onStop = onStopSpeaking,
                        onReplay = onReplaySpeaking
                    )
                }

                // Status / Error banner
                if (state.statusMessage.isNotBlank() || state.errorMessage != null || state.isDiscovering) {
                    item {
                        val isErr = state.errorMessage != null
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isErr) MaterialTheme.colorScheme.errorContainer else TurmericContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                if (state.isDiscovering || state.isDownloadingAll || state.downloadingBookIds.isNotEmpty()) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.5.dp,
                                        color = PeacockTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = state.errorMessage ?: state.statusMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isErr) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        Color(0xFF4A2500)
                                    }
                                )
                            }
                        }
                    }
                }

                // Poem & Story Finder Bar (Type or Speak poem name!)
                item {
                    val isListening = speechState.status == SpeechListeningStatus.LISTENING
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, PeacockTeal.copy(alpha = 0.25f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "Find Any Poem or Story from Your Books",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = state.searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    placeholder = {
                                        Text(
                                            text = if (language.code == "mr") {
                                                "कविता / धड्याचे नाव लिहा (उदा. पाऊस, चंदोबा)"
                                            } else {
                                                "Type or speak poem/story name..."
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = "Search poems and stories"
                                        )
                                    },
                                    trailingIcon = {
                                        if (state.searchQuery.isNotBlank()) {
                                            IconButton(
                                                onClick = { onSearchQueryChange("") },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Clear search"
                                                )
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("textbook_poem_search_input")
                                )

                                Surface(
                                    onClick = {
                                        if (isListening) onStopVoiceSearch() else onVoiceSearch()
                                    },
                                    shape = CircleShape,
                                    color = if (isListening) MarigoldPrimary else PeacockContainer,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .testTag("textbook_poem_search_mic_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isListening) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                                            contentDescription = if (isListening) "Stop listening" else "Speak poem or story name",
                                            tint = if (isListening) Color.White else PeacockTeal,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                            if (isListening) {
                                Text(
                                    text = "Listening in ${language.nativeName}... Say the poem or story name!",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MarigoldPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Instant Poem/Story Search Matches across Downloaded Books
                if (state.searchQuery.isNotBlank()) {
                    item {
                        PoemSearchResultsCard(
                            query = state.searchQuery,
                            matches = state.searchMatches,
                            onSpeakChapter = onSpeakChapter,
                            onQuizChapter = onQuizChapter,
                            onAskLiveTeacher = { onAskLiveTeacherAboutQuery(state.searchQuery) }
                        )
                    }
                }

                // Empty state when no books fetched yet
                if (state.books.isEmpty() && !state.isDiscovering) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = PeacockTeal,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "No Class $classLevel (${board.shortName}) books saved yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tap 'Find Online Books' to discover free official textbooks for Class $classLevel (${board.shortName}), or import any PDF you already have.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onDiscoverBooks,
                                    enabled = isOnline,
                                    colors = ButtonDefaults.buttonColors(containerColor = PeacockTeal),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("textbook_library_discover_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Find Online Books")
                                }
                            }
                        }
                    }
                }

                // Section Header for Subject Textbooks
                if (state.books.isNotEmpty()) {
                    item {
                        Text(
                            text = "Class $classLevel • ${board.shortName} Textbooks (${state.books.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    items(state.books, key = { it.bookId }) { book ->
                        val isDownloading = book.bookId in state.downloadingBookIds
                        val isExpanded = expandedBooks[book.bookId] == true
                        TextbookBookCard(
                            book = book,
                            isDownloading = isDownloading,
                            isExpanded = isExpanded,
                            isOnline = isOnline,
                            onToggleExpand = { expandedBooks[book.bookId] = !isExpanded },
                            onDownload = { onDownloadBook(book) },
                            onOpenPdf = { onOpenPdfReader(book) },
                            onOpenPortal = {
                                val target = book.officialPortalUrl.ifBlank { officialPortalUrl }
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                }
                            },
                            onDelete = { onDeleteBook(book) },
                            onSpeakChapter = { ch -> onSpeakChapter(book, ch) },
                            onQuizChapter = { ch -> onQuizChapter(book, ch) }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun PoemSearchResultsCard(
    query: String,
    matches: List<PoemSearchMatch>,
    onSpeakChapter: (DownloadedTextbookEntity, TextbookChapterItem) -> Unit,
    onQuizChapter: (DownloadedTextbookEntity, TextbookChapterItem) -> Unit,
    onAskLiveTeacher: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MarigoldContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MarigoldPrimary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = if (matches.isNotEmpty()) {
                    "Found ${matches.size} match(es) for \"$query\" in your books:"
                } else {
                    "No offline chapter named \"$query\" yet"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4A1900)
            )

            if (matches.isEmpty()) {
                Text(
                    text = "Download your books above, or ask Boli-Guru Live directly to recite & explain \"$query\"!",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4A1900).copy(alpha = 0.85f)
                )
                Button(
                    onClick = onAskLiveTeacher,
                    colors = ButtonDefaults.buttonColors(containerColor = MarigoldPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("textbook_search_ask_live_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ask Boli-Guru Live about \"$query\"")
                }
            } else {
                matches.take(8).forEach { match ->
                    ChapterRowItem(
                        chapter = match.chapter,
                        bookSubtitle = "${match.book.title} • ${match.book.subject}",
                        onSpeak = { onSpeakChapter(match.book, match.chapter) },
                        onQuiz = { onQuizChapter(match.book, match.chapter) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TextbookBookCard(
    book: DownloadedTextbookEntity,
    isDownloading: Boolean,
    isExpanded: Boolean,
    isOnline: Boolean,
    onToggleExpand: () -> Unit,
    onDownload: () -> Unit,
    onOpenPdf: () -> Unit,
    onOpenPortal: () -> Unit,
    onDelete: () -> Unit,
    onSpeakChapter: (TextbookChapterItem) -> Unit,
    onQuizChapter: (TextbookChapterItem) -> Unit
) {
    val chapters = remember(book.chaptersJson) {
        BoardTextbookRepository.parseChapters(book.chaptersJson)
    }
    val hasLocalPdf = !book.localPdfPath.isNullOrBlank() && book.pageCount > 0

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (book.isDownloaded) PeacockTeal.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("textbook_card_${book.bookId}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = PeacockContainer
                        ) {
                            Text(
                                text = book.subject,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = OnPeacockContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (book.isDownloaded) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFDCFCE7)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Offline Ready",
                                        tint = Color(0xFF15803D),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Offline Ready",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF15803D)
                                    )
                                }
                            }
                        }
                        if (hasLocalPdf) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = BerryContainer
                            ) {
                                Text(
                                    text = "PDF • ${book.pageCount}p",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = OnBerryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${book.publisher} • ${chapters.size} poems & chapters indexed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (book.isDownloaded) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove ${book.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Primary action buttons for this book
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onDownload,
                    enabled = !isDownloading && isOnline,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (book.isDownloaded) PeacockContainer else MarigoldPrimary,
                        contentColor = if (book.isDownloaded) OnPeacockContainer else Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Saving...", maxLines = 1)
                    } else {
                        Icon(
                            imageVector = if (book.isDownloaded) Icons.Filled.DownloadDone else Icons.Filled.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (book.isDownloaded) "Update Offline" else "Download Offline",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (hasLocalPdf) {
                    FilledTonalButton(
                        onClick = onOpenPdf,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            tint = BerryPlum,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Read PDF")
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenPortal,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Portal")
                    }
                }
            }

            // Expandable Poems, Stories & Chapters list
            if (chapters.isNotEmpty()) {
                OutlinedButton(
                    onClick = onToggleExpand,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isExpanded) {
                            "Hide Poems & Chapters"
                        } else {
                            "View ${chapters.size} Poems, Stories & Chapters"
                        }
                    )
                }

                AnimatedVisibility(visible = isExpanded) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        chapters.forEach { chapter ->
                            ChapterRowItem(
                                chapter = chapter,
                                bookSubtitle = null,
                                onSpeak = { onSpeakChapter(chapter) },
                                onQuiz = { onQuizChapter(chapter) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterRowItem(
    chapter: TextbookChapterItem,
    bookSubtitle: String?,
    onSpeak: () -> Unit,
    onQuiz: () -> Unit
) {
    val typeBadgeColor = when (chapter.type.uppercase()) {
        "POEM" -> BerryContainer
        "STORY" -> MarigoldContainer
        else -> PeacockContainer
    }
    val typeTextColor = when (chapter.type.uppercase()) {
        "POEM" -> OnBerryContainer
        "STORY" -> Color(0xFF4A1900)
        else -> OnPeacockContainer
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = typeBadgeColor
                    ) {
                        Text(
                            text = chapter.type.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = typeTextColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${chapter.number}. ${chapter.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!bookSubtitle.isNullOrBlank()) {
                Text(
                    text = bookSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = PeacockTeal,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (chapter.keyLines.isNotBlank()) {
                Text(
                    text = "\"${chapter.keyLines}\"",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (chapter.summary.isNotBlank()) {
                Text(
                    text = chapter.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = onSpeak,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = MarigoldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Listen & Explain", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onQuiz,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Quiz,
                        contentDescription = null,
                        tint = BerryPlum,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Quiz")
                }
            }
        }
    }
}

@Composable
private fun PdfPageReaderDialog(
    state: TextbookLibraryUiState,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onExplainPage: () -> Unit,
    onQuizPage: () -> Unit,
    onDismiss: () -> Unit
) {
    val book = state.activePdfBook ?: return
    val currentPageNum = state.activePdfPageIndex + 1
    val totalPages = book.pageCount.coerceAtLeast(1)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Page $currentPageNum of $totalPages",
                            style = MaterialTheme.typography.labelMedium,
                            color = PeacockTeal
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pdf_reader_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close PDF reader"
                        )
                    }
                }

                // Rendered PDF Page Area
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFF3F4F6))
                ) {
                    when {
                        state.isRenderingPdfPage -> {
                            CircularProgressIndicator(color = PeacockTeal)
                        }
                        state.activePdfBitmap != null -> {
                            Image(
                                bitmap = state.activePdfBitmap.asImageBitmap(),
                                contentDescription = "${book.title} Page $currentPageNum",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Text(
                                text = "Could not display this page.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Page Navigation Row
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onPrevPage,
                        enabled = state.activePdfPageIndex > 0,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous Page",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Prev")
                    }

                    Text(
                        text = "$currentPageNum / $totalPages",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedButton(
                        onClick = onNextPage,
                        enabled = state.activePdfPageIndex < totalPages - 1,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Next")
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next Page",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Send current PDF page directly to Boli-Guru Voice-Over / Video or Quiz!
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onExplainPage,
                        enabled = state.activePdfBitmap != null,
                        colors = ButtonDefaults.buttonColors(containerColor = MarigoldPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pdf_reader_explain_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Explain & Video", maxLines = 1)
                    }

                    Button(
                        onClick = onQuizPage,
                        enabled = state.activePdfBitmap != null,
                        colors = ButtonDefaults.buttonColors(containerColor = BerryPlum),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pdf_reader_quiz_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Quiz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Quiz This Page", maxLines = 1)
                    }
                }
            }
        }
    }
}

private fun resolveDisplayFileName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }.getOrNull().orEmpty().ifBlank { "Imported Textbook.pdf" }
}

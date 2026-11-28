package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.LanguageCapability
import com.example.core.LanguageRegistry
import com.example.data.ai.EducationalResourceFinder
import com.example.data.ai.VerifiedEducationalVideo
import com.example.data.ai.VideoDurationOption
import com.example.data.voice.LiveVoiceState
import com.example.ui.theme.BanyanContainer
import com.example.ui.theme.BanyanGreen
import com.example.ui.theme.BerryContainer
import com.example.ui.theme.BerryPlum
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldContainer
import com.example.ui.theme.MarigoldPrimary
import com.example.ui.theme.PeacockContainer
import com.example.ui.theme.PeacockTeal

@Composable
fun LiveTextbookPhotoPromptCard(
    language: LanguageCapability,
    highlighted: Boolean,
    enabled: Boolean,
    onTakePhotoClick: () -> Unit,
    onPickGalleryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (highlighted) MarigoldContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (highlighted) 2.dp else 1.dp,
            color = if (highlighted) MarigoldPrimary else MaterialTheme.colorScheme.outline
        ),
        shadowElevation = if (highlighted) 4.dp else 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = if (highlighted) MarigoldPrimary else PeacockTeal,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (highlighted) {
                        "Show Your Poem, Story, or Lesson!"
                    } else {
                        "Forgot? Take or Upload a Photo!"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (highlighted) MarigoldPrimary else MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = LanguageRegistry.photoSuggestionPrompt(language),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onTakePhotoClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MarigoldBright),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("live_snap_textbook_photo_button")
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Take Photo")
                }

                OutlinedButton(
                    onClick = onPickGalleryClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("live_upload_textbook_photo_button")
                ) {
                    Icon(Icons.Filled.Upload, contentDescription = null, tint = PeacockTeal, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload")
                }
            }
        }
    }
}

@Composable
fun LivePhotoLessonStudioCard(
    state: LiveVoiceState,
    language: LanguageCapability,
    boardShortName: String,
    onSelectMediaMode: (String) -> Unit,
    onSelectVideoDuration: (VideoDurationOption) -> Unit,
    onCreateAiVideo: (VideoDurationOption) -> Unit,
    onReplayAudio: () -> Unit,
    onSpeakNarration: (String) -> Unit,
    onClearLesson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lesson = state.photoLessonResult
    val photoBitmap = state.textbookPhotoBitmap
    val eduResource = state.educationalResource

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, PeacockTeal),
        shadowElevation = 3.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            // Celebratory शाबासकी (Praise) Banner whenever the child answers!
            if (!state.latestPraiseMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = BanyanContainer,
                    border = BorderStroke(1.dp, BanyanGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Praise",
                            tint = BanyanGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = state.latestPraiseMessage,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BanyanGreen
                        )
                    }
                }
            }

            // Header row: Photo thumbnail + Auto-Detected Language + Close
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap.asImageBitmap(),
                        contentDescription = "Captured textbook page",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = lesson?.detectedTopic?.ifBlank { "Textbook Lesson" }
                            ?: "Reading Your Textbook Page...",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    val detectedLangLabel = state.detectedPhotoLanguageName
                    if (!detectedLangLabel.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BanyanContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = BanyanGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                val typeBadge = lesson?.contentType?.ifBlank { "LESSON" } ?: "LESSON"
                                Text(
                                    text = "Auto-Detected: $detectedLangLabel • $typeBadge",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BanyanGreen
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onClearLesson,
                    modifier = Modifier.testTag("live_clear_photo_lesson_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close textbook lesson")
                }
            }

            if (state.isAnalyzingTextbookPhoto) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PeacockContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        CircularProgressIndicator(
                            color = PeacockTeal,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "Detecting language & reading your poem or story...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PeacockTeal
                        )
                    }
                }
            }

            if (lesson != null && lesson.imageReadable) {
                // VOICE-OVER RIGHT BELOW THE PHOTO: "ही कविता अशी म्हणता येते" + Instant Listen/Replay
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MarigoldContainer,
                    border = BorderStroke(1.dp, MarigoldPrimary.copy(alpha = 0.35f)),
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
                            Text(
                                text = LanguageRegistry.howToReciteHeading(language, lesson.contentType),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MarigoldPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onReplayAudio,
                                modifier = Modifier.testTag("live_replay_photo_audio_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Listen to voice-over again",
                                    tint = MarigoldPrimary
                                )
                            }
                        }

                        if (lesson.howToSayIt.isNotBlank()) {
                            Text(
                                text = lesson.howToSayIt,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (lesson.explanation.isNotBlank()) {
                            Text(
                                text = lesson.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Switch between Video & Audio Guide modes
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = state.lessonMediaMode == "VIDEO",
                        onClick = { onSelectMediaMode("VIDEO") },
                        label = { Text("Videos & AI Creator") },
                        leadingIcon = {
                            Icon(Icons.Filled.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_lesson_mode_video")
                    )
                    FilterChip(
                        selected = state.lessonMediaMode == "AUDIO",
                        onClick = { onSelectMediaMode("AUDIO") },
                        label = { Text("Poem & Notes") },
                        leadingIcon = {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_lesson_mode_audio")
                    )
                }

                // VIDEO MODE:
                // Priority #1 -> Cross-Checked Internet Educational Videos (Google & YouTube, Class + Board)
                // Priority #2 -> Built-In AI Video Creator (10s / 20s / 30s)
                if (state.lessonMediaMode == "VIDEO") {
                    val verifiedVideos = eduResource?.verifiedVideos.orEmpty()
                    if (eduResource?.crossCheckVerified == true && verifiedVideos.isNotEmpty()) {
                        SafeInAppYouTubePlayer(
                            verifiedVideos = verifiedVideos,
                            topicTitle = lesson.detectedTopic,
                            classLevel = eduResource.classLevel,
                            boardShortName = eduResource.boardShortName.ifBlank { boardShortName }
                        )
                    } else if (state.isSearchingResources) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PeacockContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = PeacockTeal,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Priority #1: Searching Google & YouTube for $boardShortName educational videos...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PeacockTeal
                                )
                            }
                        }
                    }

                    // Priority #2: Built-In AI Video Creator (10s / 20s / 30s)
                    BuiltInAiVideoEditorCard(
                        contentTypeLabel = lesson.contentType.lowercase().ifBlank { "lesson" },
                        selectedDuration = state.selectedVideoDuration,
                        isGenerating = state.isGeneratingLessonVideo,
                        statusMessage = state.lessonVideoStatus,
                        videoResult = state.lessonVideoResult,
                        language = language,
                        errorMessage = state.lessonVideoError,
                        onSelectDuration = onSelectVideoDuration,
                        onCreateOrRegenerateVideo = onCreateAiVideo,
                        onSpeakNarration = { script ->
                            if (script.isNotBlank()) onSpeakNarration(script) else onReplayAudio()
                        }
                    )
                }

                // On-Screen Poem / Story Key Lines & Info Box
                if (lesson.extractedTextSummary.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PeacockContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, PeacockTeal.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = PeacockTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${lesson.detectedTopic} • On-Screen Info",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = PeacockTeal
                                )
                            }
                            Text(
                                text = lesson.extractedTextSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Safe In-App Google Educational Resource Notes (zero external browser clicks)
                if (eduResource != null && eduResource.studySummary.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = "Google Study Info ($boardShortName • Safe In-App)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = BerryPlum
                            )
                            Text(
                                text = eduResource.studySummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Strictly locked in-app YouTube educational player using `youtube-nocookie.com` + YouTube IFrame API.
 * Guarantees 3 layers of distraction protection for Class 1-5 children:
 * 1. Plays ONLY videos that passed the strict Educational + Exact Topic + Class 1-5 Cross-Check Gate.
 * 2. Covers YouTube's end-screen "More Videos" grid on completion & blocks internal/external video drift.
 * 3. Displays ONLY curated, cross-checked related educational videos for the exact same class & topic.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SafeInAppYouTubePlayer(
    verifiedVideos: List<VerifiedEducationalVideo>,
    topicTitle: String,
    classLevel: Int,
    boardShortName: String = "",
    modifier: Modifier = Modifier
) {
    val validVideos = remember(verifiedVideos) {
        verifiedVideos.filter { EducationalResourceFinder.validateYouTubeVideoId(it.videoId) != null }
    }
    if (validVideos.isEmpty()) return

    var selectedIndex by remember(validVideos) { mutableIntStateOf(0) }
    val activeVideo = validVideos.getOrElse(selectedIndex) { validVideos.first() }
    val safeVideoId = remember(activeVideo.videoId) {
        EducationalResourceFinder.validateYouTubeVideoId(activeVideo.videoId)
    } ?: return
    val lockedHtml = remember(safeVideoId) {
        EducationalResourceFinder.buildLockedPlayerHtml(safeVideoId)
    } ?: return

    val badgeLabel = if (boardShortName.isNotBlank()) {
        "Class $classLevel • $boardShortName"
    } else {
        "Class $classLevel • Safe"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, BerryPlum),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayCircle,
                    contentDescription = null,
                    tint = BerryPlum,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeVideo.title.ifBlank { topicTitle.ifBlank { "Educational Video" } },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeVideo.educationalReason.isNotBlank()) {
                        Text(
                            text = activeVideo.educationalReason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = BanyanContainer) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "Cross-checked educational video",
                            tint = BanyanGreen,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BanyanGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .testTag("safe_in_app_youtube_player")
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.setSupportMultipleWindows(false)
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            webChromeClient = WebChromeClient()
                            tag = safeVideoId
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val targetUrl = request?.url?.toString().orEmpty()
                                    val currentLockedId = (view?.tag as? String).orEmpty()
                                    // Allow ONLY the active cross-checked embed video; block all YouTube/browser exits!
                                    return !EducationalResourceFinder.isAllowedLockedEmbedUrl(targetUrl, currentLockedId)
                                }
                            }
                            loadDataWithBaseURL(
                                "https://www.youtube-nocookie.com",
                                lockedHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    },
                    update = { webView ->
                        if (webView.tag != safeVideoId) {
                            webView.tag = safeVideoId
                            webView.stopLoading()
                            webView.loadDataWithBaseURL(
                                "https://www.youtube-nocookie.com",
                                lockedHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    },
                    onRelease = { webView ->
                        webView.stopLoading()
                        webView.loadUrl("about:blank")
                        webView.destroy()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Curated In-App Related Educational Videos (ONLY verified Class + Topic videos!)
            if (validVideos.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = PeacockTeal,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Related Educational Videos (Class $classLevel • Same Topic Only)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = PeacockTeal
                        )
                    }
                    validVideos.forEachIndexed { idx, video ->
                        val isSelected = idx == selectedIndex
                        Surface(
                            onClick = { selectedIndex = idx },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) BerryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) BerryPlum else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verified_related_video_$idx")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircle,
                                    contentDescription = null,
                                    tint = if (isSelected) BerryPlum else PeacockTeal,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = video.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (video.educationalReason.isNotBlank()) {
                                        Text(
                                            text = video.educationalReason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = if (isSelected) "Playing" else "Watch",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) BerryPlum else PeacockTeal
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Cross-checked for Class $classLevel educational content only — YouTube recommendations & outside links are blocked.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

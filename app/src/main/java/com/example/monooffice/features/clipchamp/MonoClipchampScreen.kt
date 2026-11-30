package com.example.monooffice.features.clipchamp

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.features.suite.SuiteTopBar
import com.example.monooffice.features.suite.parseHexColorSafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TITLE_COLORS = listOf("#6B8AFF", "#45B884", "#E39B4B", "#E06C75", "#1F2937")

@Composable
fun MonoClipchampScreen(
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onNavigateBack)

    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var clipSummary by remember { mutableStateOf<VideoClipSummary?>(null) }
    var trimRangeSec by remember { mutableStateOf(0f..10f) }
    var titleCardHeadline by remember { mutableStateOf("Project Walkthrough") }
    var titleCardSubtitle by remember { mutableStateOf("Edited offline with Mono Clipchamp") }
    var titleCardColorHex by remember { mutableStateOf(TITLE_COLORS.first()) }
    var showTitleOverlay by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val pickVideoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            videoUri = uri
            isPlaying = false
            statusNotice = "Inspecting local video..."
        }
    }

    LaunchedEffect(videoUri) {
        val uri = videoUri ?: return@LaunchedEffect
        val res = withContext(Dispatchers.IO) { VideoTrimEngine.inspectVideo(context, uri) }
        res.onSuccess { summary ->
            clipSummary = summary
            val totalSec = (summary.durationMs / 1000f).coerceAtLeast(1f)
            trimRangeSec = 0f..totalSec
            statusNotice = "Loaded ${summary.width}x${summary.height} (${totalSec.toInt()}s)"
        }.onFailure { err ->
            statusNotice = "Could not load video: ${err.message}"
        }
    }

    val exportMp4Launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("video/mp4")
    ) { outUri ->
        val src = videoUri ?: return@rememberLauncherForActivityResult
        if (outUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            statusNotice = "Muxing trimmed MP4 locally..."
            val startMs = (trimRangeSec.start * 1000f).toLong()
            val endMs = (trimRangeSec.endInclusive * 1000f).toLong().coerceAtLeast(startMs + 500L)
            val res = withContext(Dispatchers.IO) {
                VideoTrimEngine.trimMp4ToUri(context, src, outUri, startMs, endMs)
            }
            statusNotice = res.fold(
                onSuccess = { durMs -> "Exported ${durMs / 1000}s trimmed MP4 clip." },
                onFailure = { err -> "MP4 export failed: ${err.message}" }
            )
        }
    }

    val exportStoryboardLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val summary = clipSummary ?: return@rememberLauncherForActivityResult
        if (outUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val startMs = (trimRangeSec.start * 1000f).toLong()
            val endMs = (trimRangeSec.endInclusive * 1000f).toLong()
            val res = withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(outUri)?.use { os ->
                    VideoTrimEngine.exportStoryboardPdf(
                        title = titleCardHeadline,
                        subtitle = titleCardSubtitle,
                        accentHex = titleCardColorHex,
                        startMs = startMs,
                        endMs = endMs,
                        thumbnails = summary.thumbnails,
                        output = os
                    )
                } ?: Result.failure(IllegalStateException("Unable to open output file"))
            }
            statusNotice = res.fold(
                onSuccess = { "Exported Storyboard PDF." },
                onFailure = { err -> "Storyboard export failed: ${err.message}" }
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SuiteTopBar(
            title = "Mono Clipchamp",
            subtitle = clipSummary?.let { "${it.width}x${it.height} • ${(it.durationMs / 1000)}s" } ?: "Offline Video Trimmer & Storyboard",
            onNavigateBack = onNavigateBack,
            backTestTag = "clipchamp_back_button"
        ) {
            IconButton(
                onClick = { pickVideoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                modifier = Modifier.testTag("clipchamp_pick_video_button")
            ) {
                Icon(Icons.Outlined.VideoLibrary, "Pick Video", tint = colors.primaryText)
            }
            if (clipSummary != null) {
                IconButton(onClick = { exportStoryboardLauncher.launch("MonoClipchamp_Storyboard.pdf") }) {
                    Icon(Icons.Outlined.PictureAsPdf, "Export Storyboard PDF", tint = colors.pdfAccent)
                }
                IconButton(
                    onClick = { exportMp4Launcher.launch("MonoClipchamp_Trimmed.mp4") },
                    modifier = Modifier.testTag("clipchamp_export_mp4_button")
                ) {
                    Icon(Icons.Outlined.Download, "Export Trimmed MP4", tint = colors.accent)
                }
            }
        }

        statusNotice?.let { msg ->
            Surface(color = colors.accent.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                    Text("Dismiss", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.accent, modifier = Modifier.clickable { statusNotice = null })
                }
            }
        }

        val summary = clipSummary
        val uri = videoUri
        if (uri == null || summary == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                MonoEmptyState(
                    icon = Icons.Outlined.Movie,
                    title = "Mono Clipchamp Studio",
                    subtitle = "Pick a local video using Android Photo Picker, inspect timeline frames, preview a custom title card, trim timestamps cleanly via native MediaMuxer, or export a Storyboard PDF.",
                    actionLabel = "Pick Local Video",
                    onAction = { pickVideoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                    actionTestTag = "clipchamp_empty_pick_button"
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Video Stage with optional Title Card Overlay preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(uri)
                                setOnCompletionListener { isPlaying = false }
                                videoViewRef = this
                            }
                        },
                        update = { vv ->
                            videoViewRef = vv
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (showTitleOverlay && !isPlaying) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(parseHexColorSafe(titleCardColorHex, colors.accent).copy(alpha = 0.88f))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Column {
                                Text(titleCardHeadline, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                if (titleCardSubtitle.isNotBlank()) {
                                    Text(titleCardSubtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
                                }
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            val vv = videoViewRef ?: return@Surface
                            if (isPlaying) {
                                vv.pause()
                                isPlaying = false
                            } else {
                                vv.seekTo((trimRangeSec.start * 1000).toInt())
                                vv.start()
                                isPlaying = true
                            }
                        },
                        shape = CircleShape,
                        color = colors.background.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                if (isPlaying) "Pause" else "Play from Trim Start",
                                tint = colors.primaryText
                            )
                        }
                    }
                }

                // Frame strip
                if (summary.thumbnails.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        summary.thumbnails.forEachIndexed { idx, bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Timeline frame ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                            )
                        }
                    }
                }

                // Trim controls
                val totalSec = (summary.durationMs / 1000f).coerceAtLeast(1f)
                MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("TRIM RANGE", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            Text(
                                "${trimRangeSec.start.toInt()}s – ${trimRangeSec.endInclusive.toInt()}s (of ${totalSec.toInt()}s)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont),
                                color = colors.accent
                            )
                        }
                        RangeSlider(
                            value = trimRangeSec,
                            onValueChange = { r ->
                                val minSpan = 1f.coerceAtMost(totalSec)
                                if (r.endInclusive - r.start >= minSpan) {
                                    trimRangeSec = r
                                }
                            },
                            valueRange = 0f..totalSec
                        )
                    }
                }

                // Title Card Builder
                MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("TITLE CARD & STORYBOARD", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            OutlinedButton(onClick = { showTitleOverlay = !showTitleOverlay }) {
                                Text(if (showTitleOverlay) "Hide Card" else "Show Card")
                            }
                        }
                        OutlinedTextField(
                            value = titleCardHeadline,
                            onValueChange = { titleCardHeadline = it },
                            label = { Text("Title Headline") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = titleCardSubtitle,
                            onValueChange = { titleCardSubtitle = it },
                            label = { Text("Subtitle") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TITLE_COLORS.forEach { hex ->
                                Surface(
                                    onClick = { titleCardColorHex = hex },
                                    shape = CircleShape,
                                    color = parseHexColorSafe(hex, colors.accent),
                                    border = if (titleCardColorHex == hex) BorderStroke(2.dp, colors.primaryText) else null,
                                    modifier = Modifier.size(28.dp)
                                ) {}
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { exportStoryboardLauncher.launch("MonoClipchamp_Storyboard.pdf") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Storyboard PDF")
                    }
                    Button(
                        onClick = { exportMp4Launcher.launch("MonoClipchamp_Trimmed.mp4") },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Export Trimmed MP4")
                    }
                }
            }
        }
    }
}

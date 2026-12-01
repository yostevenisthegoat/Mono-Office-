package com.example.monooffice.features.slides

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.proof.ProofingReport
import com.example.monooffice.engines.monoslide.CustomSlideShow
import com.example.monooffice.engines.monoslide.MonoPresentation
import com.example.monooffice.engines.monoslide.MonoSlide
import com.example.monooffice.engines.monoslide.SlideMacro
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun SlidesCustomShowDialog(
    deck: MonoPresentation,
    onCreateShow: (String, List<String>) -> Unit,
    onStartShow: (CustomSlideShow) -> Unit,
    onDismiss: () -> Unit
) {
    var showName by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>().apply { addAll(deck.slides.map { it.id }) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Slide Shows") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = showName, onValueChange = { showName = it }, label = { Text("New Custom Show Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                deck.slides.forEachIndexed { idx, s ->
                    val checked = s.id in selectedIds
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable {
                        if (checked) selectedIds.remove(s.id) else selectedIds.add(s.id)
                    }) {
                        Checkbox(checked = checked, onCheckedChange = { if (it) selectedIds.add(s.id) else selectedIds.remove(s.id) })
                        Text("Slide ${idx + 1}: ${s.title}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                TextButton(onClick = { onCreateShow(showName, selectedIds.toList()); showName = "" }) { Text("+ Save Custom Show") }
                if (deck.customShows.isNotEmpty()) {
                    HorizontalDivider()
                    deck.customShows.forEach { show ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${show.name} (${show.slideIds.size} slides)", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { onStartShow(show); onDismiss() }) { Text("Present") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun SlidesProofingAndReviewDialog(
    report: ProofingReport?,
    accessibilityIssues: List<String>?,
    comparisonDiffs: List<String>?,
    otherDecks: List<DocumentMetadata>,
    onApplyFix: (String, String) -> Unit,
    onCompareDeck: (String) -> Unit,
    onSetPassword: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var pwd by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Presentation Review & Security") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (report != null) {
                    Text("Spell & Grammar Check: ${report.spellingIssues.size} spelling issue(s)", style = MaterialTheme.typography.labelLarge)
                    report.spellingIssues.take(8).forEach { issue ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("\"${issue.word}\" → ${issue.suggestions.firstOrNull() ?: "?"}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            issue.suggestions.firstOrNull()?.let { sug ->
                                TextButton(onClick = { onApplyFix(issue.word, sug) }) { Text("Fix") }
                            }
                        }
                    }
                    HorizontalDivider()
                }
                if (accessibilityIssues != null) {
                    Text("Accessibility Checker", style = MaterialTheme.typography.labelLarge)
                    if (accessibilityIssues.isEmpty()) Text("No accessibility warnings!", color = colors.success, style = MaterialTheme.typography.bodySmall)
                    else accessibilityIssues.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = colors.warning) }
                    HorizontalDivider()
                }
                if (otherDecks.isNotEmpty()) {
                    Text("Compare Against Another Deck", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        otherDecks.forEach { d ->
                            FilterChip(selected = false, onClick = { onCompareDeck(d.id) }, label = { Text(d.title) })
                        }
                    }
                    comparisonDiffs?.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    HorizontalDivider()
                }
                Text("Deck Password Protection", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = pwd, onValueChange = { pwd = it }, label = { Text("Password (blank=clear)") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onSetPassword(pwd) }) { Text("Save") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun SlidesMacroDialog(
    macros: List<SlideMacro>,
    isRecording: Boolean,
    recordedCount: Int,
    onToggleRecord: () -> Unit,
    onSaveMacro: (String) -> Unit,
    onRunMacro: (SlideMacro) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Presentation Macros") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = isRecording, onClick = onToggleRecord, label = { Text(if (isRecording) "Stop ($recordedCount steps)" else "Record Macro") })
                if (isRecording || recordedCount > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onSaveMacro(name); name = "" }) { Text("Save") }
                    }
                }
                HorizontalDivider()
                if (macros.isEmpty()) Text("No macros yet.")
                else macros.forEach { m ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${m.name} (${m.actions.size} steps)", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { onRunMacro(m); onDismiss() }) { Text("Run") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun PresenterModeView(
    deck: MonoPresentation,
    slideIds: List<String>,
    slideIndex: Int,
    onStep: (Int, Int) -> Unit,
    onJumpSlideNumber: (Int) -> Unit,
    onExit: (Int) -> Unit,
    slideRenderer: @Composable (MonoSlide, Int, Int, (String?) -> Unit) -> Unit
) {
    var elapsedSec by remember { mutableIntStateOf(0) }
    var slideSec by remember(slideIndex) { mutableIntStateOf(0) }
    var laserEnabled by remember { mutableStateOf(false) }
    var penEnabled by remember { mutableStateOf(false) }
    var captionsEnabled by remember { mutableStateOf(true) }
    var laserX by remember { mutableFloatStateOf(0.5f) }
    var laserY by remember { mutableFloatStateOf(0.5f) }
    val inkStrokes = remember(slideIndex) { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

    val safeSlides = deck.slides.ifEmpty { listOf(MonoSlide(title = "Blank Slide")) }
    val currentId = slideIds.getOrElse(slideIndex) { safeSlides.first().id }
    val realIdx = safeSlides.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
    val slide = safeSlides[realIdx]
    val nextId = slideIds.getOrNull(slideIndex + 1)
    val nextSlide = nextId?.let { nid -> safeSlides.firstOrNull { it.id == nid } }

    val toneGenerator = remember {
        runCatching {
            android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 60)
        }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { toneGenerator?.release() }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsedSec++
            slideSec++
        }
    }

    LaunchedEffect(slideIndex, slide.autoAdvanceSec) {
        if (slide.autoAdvanceSec > 0 && slideIndex < slideIds.lastIndex) {
            delay(slide.autoAdvanceSec * 1000L)
            onStep(1, slideSec)
        }
    }

    LaunchedEffect(slideIndex, slide.transitionSound) {
        if (slide.transitionSound) {
            runCatching {
                toneGenerator?.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 120)
            }
        }
    }

    val mins = elapsedSec / 60
    val secs = elapsedSec % 60
    val displayTotal = slideIds.size.coerceAtLeast(1)

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A0A)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Slide ${slideIndex + 1}/$displayTotal • %02d:%02d (${slideSec}s)".format(mins, secs),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoCodeFont),
                color = Color(0xFFB0B0B0),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(end = 6.dp)
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(selected = laserEnabled, onClick = { laserEnabled = !laserEnabled; if (laserEnabled) penEnabled = false }, label = { Text("Laser") })
                FilterChip(selected = penEnabled, onClick = { penEnabled = !penEnabled; if (penEnabled) laserEnabled = false }, label = { Text("Pen") })
                FilterChip(selected = captionsEnabled, onClick = { captionsEnabled = !captionsEnabled }, label = { Text("CC") })
                IconButton(onClick = { onExit(slideSec) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Outlined.Close, "Exit Presenter", tint = Color.White)
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(laserEnabled, penEnabled) {
                    if (laserEnabled || penEnabled) {
                        detectDragGestures(
                            onDragStart = { start ->
                                if (penEnabled && size.width > 0 && size.height > 0) {
                                    activeStroke = listOf(Offset(start.x / size.width, start.y / size.height))
                                }
                            },
                            onDragEnd = {
                                if (penEnabled && activeStroke.size > 1) {
                                    inkStrokes.add(activeStroke)
                                }
                                activeStroke = emptyList()
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (size.width > 0 && size.height > 0) {
                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                    if (laserEnabled) { laserX = nx; laserY = ny }
                                    if (penEnabled) { activeStroke = activeStroke + Offset(nx, ny) }
                                }
                            }
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val ratio = deck.slideSize.aspectRatio.coerceIn(0.4f, 2.5f)
            val availW = maxWidth
            val availH = maxHeight
            val (stageW, stageH) = if (availW / availH.coerceAtLeast(1.dp) > ratio) {
                (availH * ratio) to availH
            } else {
                availW to (availW / ratio)
            }

            Box(modifier = Modifier.width(stageW).height(stageH)) {
                slideRenderer(slide, realIdx + 1, safeSlides.size) { elemId ->
                    val target = slide.elements.firstOrNull { it.id == elemId }?.hyperlinkTarget?.toIntOrNull()
                    if (target != null) onJumpSlideNumber(target)
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val all = inkStrokes + listOfNotNull(activeStroke.takeIf { it.isNotEmpty() })
                    all.forEach { pts ->
                        if (pts.size >= 2) {
                            val p = Path()
                            pts.forEachIndexed { idx, pt ->
                                val x = pt.x * size.width; val y = pt.y * size.height
                                if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                            }
                            drawPath(p, color = Color(0xFFF43F5E), style = Stroke(width = 5f))
                        }
                    }
                }
            }
            if (laserEnabled) {
                val safeLaserX = if (laserX.isFinite()) laserX.coerceIn(0f, 1f) else 0.5f
                val safeLaserY = if (laserY.isFinite()) laserY.coerceIn(0f, 1f) else 0.5f
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            IntOffset(
                                (safeLaserX * constraints.maxWidth - 10).roundToInt(),
                                (safeLaserY * constraints.maxHeight - 10).roundToInt()
                            )
                        }
                        .size(18.dp).clip(CircleShape).background(Color(0xFFE11D48)).border(2.dp, Color.White, CircleShape)
                )
            }
        }

        if (captionsEnabled && slide.speakerNotes.isNotBlank()) {
            Surface(color = Color(0xCC111827), shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth()) {
                Text(slide.speakerNotes, color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(8.dp))
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = { onStep(-1, slideSec) },
                enabled = slideIndex > 0,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Outlined.ChevronLeft, null); Text("Prev")
            }
            if (nextSlide != null) {
                Text(
                    "Next: ${nextSlide.title}",
                    color = Color(0xFF9CA3AF),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
            }
            Button(
                onClick = { onStep(1, slideSec) },
                enabled = slideIndex < slideIds.lastIndex,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Next"); Icon(Icons.Outlined.ChevronRight, null)
            }
        }
    }
}

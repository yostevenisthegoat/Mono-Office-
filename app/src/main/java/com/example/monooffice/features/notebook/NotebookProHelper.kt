package com.example.monooffice.features.notebook

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.example.monooffice.engines.mononote.MonoNotePage
import com.example.monooffice.engines.mononote.MonoNotebook
import java.io.File
import java.io.OutputStream
import java.util.UUID

data class NotebookSearchHit(
    val sectionIndex: Int,
    val pageIndex: Int,
    val sectionName: String,
    val pageTitle: String,
    val snippet: String
)

object NotebookProHelper {

    fun searchNotebook(notebook: MonoNotebook, query: String): List<NotebookSearchHit> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val hits = mutableListOf<NotebookSearchHit>()
        notebook.sections.forEachIndexed { sIdx, sec ->
            sec.pages.forEachIndexed { pIdx, pg ->
                val titleMatch = pg.title.lowercase().contains(q)
                val bodyMatch = pg.bodyText.lowercase().contains(q)
                val tagMatch = pg.tags.any { it.lowercase().contains(q) }
                val checkMatch = pg.checklist.any { it.text.lowercase().contains(q) }
                if (titleMatch || bodyMatch || tagMatch || checkMatch) {
                    val snippet = when {
                        bodyMatch -> pg.bodyText.lineSequence().firstOrNull { it.lowercase().contains(q) }.orEmpty()
                        tagMatch -> "Tags: ${pg.tags.joinToString(", ")}"
                        checkMatch -> pg.checklist.firstOrNull { it.text.lowercase().contains(q) }?.text.orEmpty()
                        else -> pg.bodyText.take(80)
                    }
                    hits.add(
                        NotebookSearchHit(
                            sectionIndex = sIdx,
                            pageIndex = pIdx,
                            sectionName = sec.name,
                            pageTitle = pg.title.ifBlank { "Page ${pIdx + 1}" },
                            snippet = snippet.take(100)
                        )
                    )
                }
            }
        }
        return hits
    }

    fun exportPageToMarkdown(sectionName: String, page: MonoNotePage): String = buildString {
        appendLine("# ${page.title.ifBlank { "Untitled Page" }}")
        appendLine("_Section: ${sectionName}_")
        if (page.tags.isNotEmpty()) {
            appendLine("Tags: ${page.tags.joinToString(" ") { "#$it" }}")
        }
        appendLine()
        if (page.bodyText.isNotBlank()) {
            appendLine(page.bodyText)
            appendLine()
        }
        if (page.checklist.isNotEmpty()) {
            appendLine("## Checklist")
            page.checklist.forEach { item ->
                appendLine("- [${if (item.checked) "x" else " "}] ${item.text}")
            }
            appendLine()
        }
        if (page.audioMemos.isNotEmpty()) {
            appendLine("## Voice Memos (${page.audioMemos.size})")
            page.audioMemos.forEach { memo ->
                appendLine("- ${memo.label} (${memo.durationMs / 1000}s)")
            }
        }
    }

    fun exportPageToPdf(sectionName: String, page: MonoNotePage, output: OutputStream): Result<Unit> = runCatching {
        val doc = PdfDocument()
        try {
            val pageW = 595
            val pageH = 842
            val pdfPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            val canvas: Canvas = pdfPage.canvas
            canvas.drawColor(Color.WHITE)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(22, 26, 36)
                textSize = 20f
                isFakeBoldText = true
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 110, 130)
                textSize = 11f
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(34, 38, 48)
                textSize = 12f
            }

            var y = 52f
            canvas.drawText(page.title.ifBlank { "Untitled Page" }, 44f, y, titlePaint)
            y += 18f
            val tagsText = if (page.tags.isNotEmpty()) " • Tags: ${page.tags.joinToString(", ")}" else ""
            canvas.drawText("Section: $sectionName$tagsText", 44f, y, metaPaint)
            y += 22f

            page.bodyText.lines().forEach { rawLine ->
                if (y > pageH - 120f) return@forEach
                canvas.drawText(rawLine.take(86), 44f, y, bodyPaint)
                y += 16f
            }
            if (page.checklist.isNotEmpty()) {
                y += 10f
                page.checklist.forEach { item ->
                    if (y > pageH - 80f) return@forEach
                    val box = if (item.checked) "[x]" else "[ ]"
                    canvas.drawText("$box ${item.text}", 44f, y, bodyPaint)
                    y += 16f
                }
            }

            if (page.strokes.isNotEmpty()) {
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                page.strokes.forEach { s ->
                    if (s.points.size >= 2) {
                        val baseColor = runCatching { Color.parseColor(s.colorHex) }.getOrDefault(Color.BLUE)
                        strokePaint.color = if (s.isHighlighter) {
                            Color.argb(90, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                        } else baseColor
                        strokePaint.strokeWidth = if (s.isHighlighter) 12f else 3f
                        val path = Path().apply {
                            moveTo(s.points[0].xRatio * pageW, s.points[0].yRatio * pageH)
                            for (i in 1 until s.points.size) {
                                lineTo(s.points[i].xRatio * pageW, s.points[i].yRatio * pageH)
                            }
                        }
                        canvas.drawPath(path, strokePaint)
                    }
                }
            }

            doc.finishPage(pdfPage)
            doc.writeTo(output)
        } finally {
            doc.close()
        }
    }

    fun startAudioRecording(context: Context): Pair<MediaRecorder, File> {
        val dir = File(context.filesDir, "mono_audio").apply { mkdirs() }
        val file = File(dir, "memo_${UUID.randomUUID()}.m4a")
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        recorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(96000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        return recorder to file
    }

    fun playAudioFile(filePath: String, onCompleted: () -> Unit): MediaPlayer? = runCatching {
        MediaPlayer().apply {
            setDataSource(filePath)
            prepare()
            setOnCompletionListener {
                onCompleted()
            }
            start()
        }
    }.getOrNull()
}

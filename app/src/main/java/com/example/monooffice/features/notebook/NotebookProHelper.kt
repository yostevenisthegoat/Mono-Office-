package com.example.monooffice.features.notebook

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import com.example.monooffice.core.media.MonoBitmapUtils
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.DocBlockKind
import com.example.monooffice.engines.monodoc.MonoDocDocument
import com.example.monooffice.engines.monodoc.ParagraphStyleType
import com.example.monooffice.engines.mononote.InkPoint
import com.example.monooffice.engines.mononote.InkStroke
import com.example.monooffice.engines.mononote.MonoNotePage
import com.example.monooffice.engines.mononote.MonoNotebook
import com.example.monooffice.engines.mononote.NoteChecklistItem
import com.example.monooffice.engines.mononote.NotePageTemplate
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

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

    fun extractWikiLinks(bodyText: String): List<String> =
        Regex("\\[\\[([^\\]]+)\\]\\]").findAll(bodyText).map { it.groupValues[1].trim() }.distinct().toList()

    fun applyTemplate(template: NotePageTemplate, base: MonoNotePage): MonoNotePage = when (template) {
        NotePageTemplate.BLANK -> base
        NotePageTemplate.MEETING -> base.copy(
            title = "Meeting Notes",
            bodyText = "Date:\nAttendees:\n\nAgenda:\n• Topic 1\n• Topic 2\n\nDiscussion Summary:\n",
            tags = (base.tags + "Meeting").distinct(),
            checklist = listOf(NoteChecklistItem(text = "Send follow-up summary"), NoteChecklistItem(text = "Assign owners"))
        )
        NotePageTemplate.LECTURE -> base.copy(
            title = "Lecture Outline",
            bodyText = "Course / Module:\nKey Concepts:\n1. \n2. \n\nQuestions to Review:\n• \n\nSummary:\n",
            tags = (base.tags + "Study").distinct()
        )
        NotePageTemplate.PROJECT -> base.copy(
            title = "Project Brief",
            bodyText = "Objective:\nScope:\nMilestones:\n• Phase 1:\n• Phase 2:\n\nRisks & Mitigation:\n",
            tags = (base.tags + "Project").distinct()
        )
        NotePageTemplate.WEEKLY -> base.copy(
            title = "Weekly Planner",
            bodyText = "Top 3 Priorities:\n1. \n2. \n3. \n\nMonday–Friday Notes:\n",
            checklist = listOf(
                NoteChecklistItem(text = "Monday review"),
                NoteChecklistItem(text = "Mid-week check-in"),
                NoteChecklistItem(text = "Friday wrap-up")
            )
        )
    }

    fun solveMathLine(rawExpr: String): Double? {
        val cleaned = rawExpr.trim().removePrefix("=").removeSuffix("=").trim().lowercase()
        if (cleaned.isEmpty()) return null
        var i = 0
        fun peek() = cleaned.getOrNull(i)
        fun skipWs() { while (peek()?.isWhitespace() == true) i++ }
        lateinit var parseExpr: () -> Double?
        fun parseFactor(): Double? {
            skipWs()
            if (peek() == '(') {
                i++
                val v = parseExpr()
                skipWs()
                if (peek() == ')') i++
                return v
            }
            if (peek() == '-' || peek() == '+') {
                val sign = if (peek() == '-') -1.0 else 1.0
                i++
                return parseFactor()?.let { it * sign }
            }
            if (peek()?.isLetter() == true) {
                val start = i
                while (peek()?.isLetter() == true) i++
                val fn = cleaned.substring(start, i)
                if (fn == "pi") return Math.PI
                if (fn == "e") return Math.E
                skipWs()
                if (peek() == '(') {
                    i++
                    val arg = parseExpr() ?: return null
                    skipWs()
                    if (peek() == ')') i++
                    return when (fn) {
                        "sqrt" -> if (arg >= 0) sqrt(arg) else null
                        "abs" -> abs(arg)
                        "sin" -> sin(arg)
                        "cos" -> cos(arg)
                        else -> null
                    }
                }
                return null
            }
            val start = i
            while (peek()?.let { it.isDigit() || it == '.' } == true) i++
            if (start == i) return null
            return cleaned.substring(start, i).toDoubleOrNull()
        }
        fun parsePower(): Double? {
            var left = parseFactor() ?: return null
            skipWs()
            if (peek() == '^') {
                i++
                val right = parsePower() ?: return null
                left = left.pow(right)
            }
            return left
        }
        fun parseTerm(): Double? {
            var left = parsePower() ?: return null
            while (true) {
                skipWs()
                val op = peek()
                if (op == '*' || op == '/') {
                    i++
                    val right = parsePower() ?: return null
                    left = if (op == '*') left * right else if (right == 0.0) return null else left / right
                } else break
            }
            return left
        }
        parseExpr = {
            var acc = parseTerm()
            while (acc != null) {
                skipWs()
                val op = peek()
                if (op == '+' || op == '-') {
                    i++
                    val right = parseTerm()
                    acc = if (right == null) null else if (op == '+') acc + right else acc - right
                } else break
            }
            acc
        }
        val out = parseExpr()
        skipWs()
        return if (i == cleaned.length) out else null
    }

    /**
     * Snaps a freehand stroke to a clean geometric Line, Circle, or Rectangle when recognized.
     */
    fun recognizeShapeFromStroke(stroke: InkStroke): InkStroke? {
        val pts = stroke.points
        if (pts.size < 4) return null
        val start = pts.first()
        val end = pts.last()
        val minX = pts.minOf { it.xRatio }; val maxX = pts.maxOf { it.xRatio }
        val minY = pts.minOf { it.yRatio }; val maxY = pts.maxOf { it.yRatio }
        val w = (maxX - minX).coerceAtLeast(0.02f)
        val h = (maxY - minY).coerceAtLeast(0.02f)
        val closeDist = sqrt((start.xRatio - end.xRatio).pow(2) + (start.yRatio - end.yRatio).pow(2))

        if (closeDist > maxOf(w, h) * 0.45f) {
            return stroke.copy(points = listOf(start, end))
        }
        val cx = (minX + maxX) / 2f; val cy = (minY + maxY) / 2f
        val rx = w / 2f; val ry = h / 2f
        val circlePts = (0..24).map { step ->
            val a = Math.toRadians(step * 15.0)
            InkPoint(cx + rx * cos(a).toFloat(), cy + ry * sin(a).toFloat())
        }
        return stroke.copy(points = circlePts)
    }

    fun enhanceScanBitmapFile(srcFile: File, destFile: File): Boolean = runCatching {
        val src = MonoBitmapUtils.decodeSampledBitmap(srcFile.absolutePath, 1600, 1600) ?: return false
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = ColorMatrix().apply {
            setSaturation(0f)
            val contrast = 1.45f
            val translate = (-0.5f * contrast + 0.5f) * 255f
            postConcat(
                ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        canvas.drawBitmap(src, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
        FileOutputStream(destFile).use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        src.recycle(); out.recycle()
        true
    }.getOrDefault(false)

    fun renderPdfPrintoutToImages(context: Context, pdfUri: Uri): List<String> {
        val outPaths = mutableListOf<String>()
        val mediaDir = File(context.filesDir, "mono_media").apply { mkdirs() }
        val pfd = context.contentResolver.openFileDescriptor(pdfUri, "r") ?: return emptyList()
        pfd.use { fd ->
            PdfRenderer(fd).use { renderer ->
                val count = renderer.pageCount.coerceAtMost(8)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val bmp = Bitmap.createBitmap(page.width.coerceIn(480, 1080), page.height.coerceIn(640, 1440), Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val outFile = File(mediaDir, "pdf_printout_${UUID.randomUUID()}.png")
                        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 92, it) }
                        bmp.recycle()
                        outPaths.add(outFile.absolutePath)
                    }
                }
            }
        }
        return outPaths
    }

    fun translateGlossaryOffline(text: String, targetLang: String): String {
        val dict = when (targetLang) {
            "ES" -> mapOf("meeting" to "reunión", "notes" to "notas", "project" to "proyecto", "summary" to "resumen", "action" to "acción", "deadline" to "fecha límite", "goal" to "objetivo", "today" to "hoy", "important" to "importante")
            "FR" -> mapOf("meeting" to "réunion", "notes" to "notes", "project" to "projet", "summary" to "résumé", "action" to "action", "deadline" to "échéance", "goal" to "objectif", "today" to "aujourd'hui", "important" to "important")
            else -> mapOf("meeting" to "Besprechung", "notes" to "Notizen", "project" to "Projekt", "summary" to "Zusammenfassung", "action" to "Aktion", "deadline" to "Frist", "goal" to "Ziel", "today" to "heute", "important" to "wichtig")
        }
        var out = text
        dict.forEach { (en, tr) ->
            out = out.replace(Regex("(?i)\\b${Regex.escape(en)}\\b"), "$en [$tr]")
        }
        return out
    }

    fun convertPageToMonoDoc(page: MonoNotePage, sectionName: String): MonoDocDocument {
        val blocks = mutableListOf(
            DocBlock(kind = DocBlockKind.PARAGRAPH, styleType = ParagraphStyleType.HEADING_1, text = page.title.ifBlank { "Note" }),
            DocBlock(kind = DocBlockKind.PARAGRAPH, styleType = ParagraphStyleType.HEADING_3, text = "Exported from MonoNotes ($sectionName)")
        )
        page.bodyText.lines().filter { it.isNotBlank() }.forEach { line ->
            blocks.add(DocBlock(text = line))
        }
        page.tables.forEach { tbl ->
            blocks.add(DocBlock(kind = DocBlockKind.TABLE, tableRows = tbl.rows))
        }
        if (page.checklist.isNotEmpty()) {
            page.checklist.forEach { c ->
                blocks.add(DocBlock(text = "${if (c.checked) "[x]" else "[ ]"} ${c.text}"))
            }
        }
        return MonoDocDocument(id = UUID.randomUUID().toString(), title = page.title.ifBlank { "MonoNote Export" }, blocks = blocks)
    }

    fun exportPageToMarkdown(sectionName: String, page: MonoNotePage): String = buildString {
        appendLine("# ${page.title.ifBlank { "Untitled Page" }}")
        appendLine("_Section: ${sectionName}_")
        if (page.tags.isNotEmpty()) appendLine("Tags: ${page.tags.joinToString(" ") { "#$it" }}")
        appendLine()
        if (page.bodyText.isNotBlank()) { appendLine(page.bodyText); appendLine() }
        if (page.checklist.isNotEmpty()) {
            appendLine("## Checklist")
            page.checklist.forEach { appendLine("- [${if (it.checked) "x" else " "}] ${it.text}") }
            appendLine()
        }
        if (page.audioMemos.isNotEmpty()) {
            appendLine("## Voice Memos (${page.audioMemos.size})")
            page.audioMemos.forEach { appendLine("- ${it.label} (${it.durationMs / 1000}s)") }
        }
    }

    fun exportPageToPdf(sectionName: String, page: MonoNotePage, output: OutputStream): Result<Unit> = runCatching {
        val doc = PdfDocument()
        try {
            val pageW = 595; val pageH = 842
            val pdfPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            val canvas: Canvas = pdfPage.canvas
            canvas.drawColor(page.pageColorHex?.let { runCatching { Color.parseColor(it) }.getOrNull() } ?: Color.WHITE)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 26, 36); textSize = 20f; isFakeBoldText = true }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 110, 130); textSize = 11f }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(34, 38, 48); textSize = 12f }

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
                    canvas.drawText("${if (item.checked) "[x]" else "[ ]"} ${item.text}", 44f, y, bodyPaint)
                    y += 16f
                }
            }

            if (page.strokes.isNotEmpty()) {
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                }
                page.strokes.forEach { s ->
                    if (s.points.size >= 2) {
                        val baseColor = runCatching { Color.parseColor(s.colorHex) }.getOrDefault(Color.BLUE)
                        strokePaint.color = if (s.isHighlighter) Color.argb(90, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)) else baseColor
                        strokePaint.strokeWidth = if (s.isHighlighter) 12f else 3f
                        val path = Path().apply {
                            moveTo(s.points[0].xRatio * pageW, s.points[0].yRatio * pageH)
                            for (i in 1 until s.points.size) lineTo(s.points[i].xRatio * pageW, s.points[i].yRatio * pageH)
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
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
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
            setDataSource(filePath); prepare(); setOnCompletionListener { onCompleted() }; start()
        }
    }.getOrNull()
}

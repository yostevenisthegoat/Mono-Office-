package com.example.monooffice.engines.monodoc

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Xml
import java.io.File
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ActiveFormatState(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val superscript: Boolean = false,
    val subscript: Boolean = false,
    val fontFamily: DocFontFamily = DocFontFamily.INTER,
    val fontSizeSp: Float = 15f,
    val textColorHex: String? = null,
    val highlightHex: String? = null,
    val letterSpacingSp: Float = 0f,
    val effect: TextEffectType = TextEffectType.NONE
)

data class DocStats(
    val words: Int,
    val characters: Int,
    val paragraphs: Int,
    val estimatedPages: Int
)

data class FindResult(
    val blockId: String,
    val start: Int,
    val end: Int,
    val matchedText: String
)

class MonoDocEngine {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(MonoDocDocument::class.java)

    private val undoStack = ArrayDeque<MonoDocDocument>()
    private val redoStack = ArrayDeque<MonoDocDocument>()
    private val maxHistory = 100

    fun toJson(doc: MonoDocDocument): String = adapter.toJson(doc)

    fun fromJson(json: String): MonoDocDocument? = runCatching { adapter.fromJson(json) }.getOrNull()

    fun resetHistory() {
        undoStack.clear()
        redoStack.clear()
    }

    fun recordUndo(previous: MonoDocDocument) {
        if (undoStack.lastOrNull() == previous) return
        if (undoStack.size >= maxHistory) undoStack.removeFirst()
        undoStack.addLast(previous)
        redoStack.clear()
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo(current: MonoDocDocument): MonoDocDocument? {
        val prev = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        return prev
    }

    fun redo(current: MonoDocDocument): MonoDocDocument? {
        val next = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        return next
    }

    fun computeStats(doc: MonoDocDocument): DocStats {
        var words = 0
        var chars = 0
        var paras = 0
        var pageBreaks = 0
        for (block in doc.blocks) {
            when (block.kind) {
                DocBlockKind.PARAGRAPH, DocBlockKind.DROP_CAP, DocBlockKind.TEXT_BOX,
                DocBlockKind.WORDART, DocBlockKind.COVER_PAGE, DocBlockKind.EQUATION,
                DocBlockKind.DIAGRAM, DocBlockKind.HYPERLINK, DocBlockKind.CONTENT_CONTROL -> {
                    paras++
                    chars += block.text.length
                    val trimmed = block.text.trim()
                    if (trimmed.isNotEmpty()) {
                        words += trimmed.split(Regex("\\s+")).size
                    }
                }
                DocBlockKind.TABLE -> {
                    paras++
                    block.tableRows.forEach { row ->
                        row.forEach { cell ->
                            chars += cell.length
                            val t = cell.trim()
                            if (t.isNotEmpty()) words += t.split(Regex("\\s+")).size
                        }
                    }
                }
                DocBlockKind.IMAGE -> {
                    paras++
                    if (block.imageCaption.isNotBlank()) {
                        chars += block.imageCaption.length
                        words += block.imageCaption.trim().split(Regex("\\s+")).size
                    }
                }
                DocBlockKind.SHAPE, DocBlockKind.CHART -> {
                    paras++
                    chars += block.text.length
                }
                DocBlockKind.PAGE_BREAK, DocBlockKind.SECTION_BREAK -> pageBreaks++
                DocBlockKind.DIVIDER -> Unit
            }
        }
        val estimatedPages = maxOf(1, pageBreaks + (words / 320) + 1)
        return DocStats(words, chars, paras, estimatedPages)
    }

    fun applyFormattingToSelection(
        block: DocBlock,
        selStart: Int,
        selEnd: Int,
        transform: (TextSpanRun) -> TextSpanRun
    ): DocBlock {
        if (block.kind != DocBlockKind.PARAGRAPH) return block
        val start = minOf(selStart, selEnd).coerceIn(0, block.text.length)
        val end = maxOf(selStart, selEnd).coerceIn(0, block.text.length)
        if (start == end) {
            // Apply to whole paragraph if nothing is selected
            if (block.text.isEmpty()) return block
            val base = block.runs.firstOrNull() ?: TextSpanRun(0, block.text.length)
            return block.copy(
                runs = listOf(transform(base.copy(start = 0, end = block.text.length)))
            )
        }
        val updated = adjustRunsForRange(block.runs, block.text.length, start, end, transform)
        return block.copy(runs = updated)
    }

    fun adjustRunsOnTextChange(
        oldText: String,
        newText: String,
        oldRuns: List<TextSpanRun>,
        activeFormat: ActiveFormatState
    ): List<TextSpanRun> {
        if (newText.isEmpty()) return emptyList()
        if (oldText == newText) return oldRuns

        // Compute common prefix & suffix to detect inserted/deleted span cleanly
        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
        var oldSuffix = oldText.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix &&
            oldText[oldSuffix - 1] == newText[newSuffix - 1]
        ) {
            oldSuffix--
            newSuffix--
        }

        val delta = newText.length - oldText.length
        val shifted = mutableListOf<TextSpanRun>()
        for (r in oldRuns) {
            val s = r.start.coerceIn(0, oldText.length)
            val e = r.end.coerceIn(s, oldText.length)
            if (e <= prefix) {
                shifted.add(r.copy(start = s, end = e))
            } else if (s >= oldSuffix) {
                val ns = (s + delta).coerceIn(0, newText.length)
                val ne = (e + delta).coerceIn(ns, newText.length)
                if (ne > ns) shifted.add(r.copy(start = ns, end = ne))
            } else {
                // Overlapping edit: clip left & right
                if (s < prefix) {
                    shifted.add(r.copy(start = s, end = prefix))
                }
                if (e > oldSuffix) {
                    val ns = newSuffix.coerceIn(0, newText.length)
                    val ne = (e + delta).coerceIn(ns, newText.length)
                    if (ne > ns) shifted.add(r.copy(start = ns, end = ne))
                }
            }
        }
        // Add run for newly inserted characters if any
        if (newSuffix > prefix) {
            shifted.add(
                TextSpanRun(
                    start = prefix,
                    end = newSuffix,
                    bold = activeFormat.bold,
                    italic = activeFormat.italic,
                    underline = activeFormat.underline,
                    strikethrough = activeFormat.strikethrough,
                    superscript = activeFormat.superscript,
                    subscript = activeFormat.subscript,
                    fontFamily = activeFormat.fontFamily,
                    fontSizeSp = activeFormat.fontSizeSp,
                    textColorHex = activeFormat.textColorHex,
                    highlightHex = activeFormat.highlightHex,
                    letterSpacingSp = activeFormat.letterSpacingSp,
                    effect = activeFormat.effect
                )
            )
        }
        return normalizeRuns(shifted, newText.length)
    }

    private fun adjustRunsForRange(
        runs: List<TextSpanRun>,
        textLen: Int,
        targetStart: Int,
        targetEnd: Int,
        transform: (TextSpanRun) -> TextSpanRun
    ): List<TextSpanRun> {
        if (textLen == 0 || targetStart >= targetEnd) return runs
        // Build per-character or interval partition
        val boundaries = sortedSetOf(0, textLen, targetStart, targetEnd)
        runs.forEach {
            boundaries.add(it.start.coerceIn(0, textLen))
            boundaries.add(it.end.coerceIn(0, textLen))
        }
        val pts = boundaries.toList()
        val result = mutableListOf<TextSpanRun>()
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            if (a >= b) continue
            val existing = runs.firstOrNull { it.start <= a && it.end >= b }
                ?: TextSpanRun(start = a, end = b)
            val base = existing.copy(start = a, end = b)
            if (a >= targetStart && b <= targetEnd) {
                result.add(transform(base))
            } else {
                result.add(base)
            }
        }
        return normalizeRuns(result, textLen)
    }

    private fun normalizeRuns(runs: List<TextSpanRun>, textLen: Int): List<TextSpanRun> {
        val sorted = runs
            .mapNotNull {
                val s = it.start.coerceIn(0, textLen)
                val e = it.end.coerceIn(0, textLen)
                if (e > s) it.copy(start = s, end = e) else null
            }
            .sortedBy { it.start }
        if (sorted.isEmpty()) return emptyList()
        val merged = mutableListOf<TextSpanRun>()
        for (run in sorted) {
            val last = merged.lastOrNull()
            if (last != null && last.end == run.start && last.hasSameStyle(run)) {
                merged[merged.lastIndex] = last.copy(end = run.end)
            } else {
                merged.add(run)
            }
        }
        return merged
    }

    private fun TextSpanRun.hasSameStyle(other: TextSpanRun): Boolean =
        bold == other.bold &&
            italic == other.italic &&
            underline == other.underline &&
            strikethrough == other.strikethrough &&
            superscript == other.superscript &&
            subscript == other.subscript &&
            fontFamily == other.fontFamily &&
            fontSizeSp == other.fontSizeSp &&
            textColorHex == other.textColorHex &&
            highlightHex == other.highlightHex &&
            letterSpacingSp == other.letterSpacingSp &&
            effect == other.effect

    fun findMatches(doc: MonoDocDocument, query: String, useRegex: Boolean): List<FindResult> {
        if (query.isEmpty()) return emptyList()
        val regex = if (useRegex) {
            runCatching { Regex(query, RegexOption.IGNORE_CASE) }.getOrNull() ?: return emptyList()
        } else {
            Regex(Regex.escape(query), RegexOption.IGNORE_CASE)
        }
        val results = mutableListOf<FindResult>()
        for (block in doc.blocks) {
            if (block.kind == DocBlockKind.PARAGRAPH && block.text.isNotEmpty()) {
                regex.findAll(block.text).forEach { m ->
                    results.add(FindResult(block.id, m.range.first, m.range.last + 1, m.value))
                }
            }
        }
        return results
    }

    fun replaceAll(
        doc: MonoDocDocument,
        query: String,
        replacement: String,
        useRegex: Boolean
    ): Pair<MonoDocDocument, Int> {
        if (query.isEmpty()) return doc to 0
        val regex = if (useRegex) {
            runCatching { Regex(query, RegexOption.IGNORE_CASE) }.getOrNull() ?: return doc to 0
        } else {
            Regex(Regex.escape(query), RegexOption.IGNORE_CASE)
        }
        var count = 0
        val updatedBlocks = doc.blocks.map { block ->
            if (block.kind != DocBlockKind.PARAGRAPH || block.text.isEmpty()) {
                block
            } else {
                val matches = regex.findAll(block.text).count()
                if (matches == 0) block
                else {
                    count += matches
                    val newText = regex.replace(block.text) {
                        if (useRegex) replacement else Regex.escapeReplacement(replacement)
                    }
                    block.copy(
                        text = newText,
                        runs = block.runs.mapNotNull { r ->
                            val s = r.start.coerceIn(0, newText.length)
                            val e = r.end.coerceIn(0, newText.length)
                            if (e > s) r.copy(start = s, end = e) else null
                        }
                    )
                }
            }
        }
        return doc.copy(blocks = updatedBlocks) to count
    }

    fun extractPlainText(doc: MonoDocDocument): String {
        val sb = StringBuilder()
        var listCounter = 1
        for (block in doc.blocks) {
            when (block.kind) {
                DocBlockKind.PARAGRAPH, DocBlockKind.DROP_CAP -> {
                    val prefix = when (block.listStyle) {
                        ListStyleType.BULLET -> "• "
                        ListStyleType.NUMBERED -> "${listCounter++}. "
                        ListStyleType.MULTILEVEL -> when (block.indentLevel) {
                            0 -> "${listCounter++}. "
                            1 -> "a. "
                            else -> "i. "
                        }
                        ListStyleType.NONE -> {
                            listCounter = 1
                            ""
                        }
                    }
                    sb.append(prefix).append(block.text).append('\n')
                }
                DocBlockKind.TABLE -> {
                    block.tableRows.forEach { row ->
                        sb.append(row.joinToString("\t")).append('\n')
                    }
                }
                DocBlockKind.IMAGE -> {
                    val caption = block.imageCaption.ifBlank { "Image" }
                    sb.append("[Image: ").append(caption).append("]\n")
                }
                DocBlockKind.DIVIDER -> sb.append("---\n")
                DocBlockKind.PAGE_BREAK -> sb.append("\n=== Page Break ===\n\n")
                DocBlockKind.SECTION_BREAK -> sb.append("\n=== Section Break ===\n\n")
                DocBlockKind.HYPERLINK -> sb.append("${block.text} (${block.hyperlinkUrl})\n")
                DocBlockKind.CONTENT_CONTROL -> sb.append("[${block.controlType.label}: ${block.text} = ${block.controlValue}]\n")
                else -> if (block.text.isNotBlank()) sb.append(block.text).append('\n')
            }
        }
        if (doc.footnotes.isNotEmpty()) {
            sb.append("\nNotes:\n")
            doc.footnotes.sortedBy { it.number }.forEach { fn ->
                val tag = if (fn.isEndnote) "Endnote" else "Footnote"
                sb.append("[$tag ${fn.number}] ${fn.text}\n")
            }
        }
        return sb.toString().trimEnd()
    }

    fun exportToMarkdown(doc: MonoDocDocument): String {
        val sb = StringBuilder()
        sb.append("# ").append(doc.title).append("\n\n")
        var num = 1
        for (block in doc.blocks) {
            when (block.kind) {
                DocBlockKind.PARAGRAPH, DocBlockKind.DROP_CAP -> {
                    val line = when (block.styleType) {
                        ParagraphStyleType.HEADING_1 -> "# ${block.text}"
                        ParagraphStyleType.HEADING_2 -> "## ${block.text}"
                        ParagraphStyleType.HEADING_3 -> "### ${block.text}"
                        ParagraphStyleType.QUOTE -> "> ${block.text}"
                        ParagraphStyleType.CODE -> "```\n${block.text}\n```"
                        ParagraphStyleType.BODY -> when (block.listStyle) {
                            ListStyleType.BULLET -> "- ${block.text}"
                            ListStyleType.NUMBERED -> "${num++}. ${block.text}"
                            ListStyleType.MULTILEVEL -> "${"  ".repeat(block.indentLevel)}${num++}. ${block.text}"
                            ListStyleType.NONE -> {
                                num = 1
                                block.text
                            }
                        }
                    }
                    sb.append(line).append("\n\n")
                }
                DocBlockKind.TABLE -> {
                    block.tableRows.forEachIndexed { idx, row ->
                        sb.append("| ").append(row.joinToString(" | ")).append(" |\n")
                        if (idx == 0) {
                            sb.append("| ").append(row.joinToString(" | ") { "---" }).append(" |\n")
                        }
                    }
                    sb.append('\n')
                }
                DocBlockKind.IMAGE -> {
                    val alt = block.imageCaption.ifBlank { "Embedded Image" }
                    val path = block.imagePath ?: ""
                    sb.append("![").append(alt).append("](").append(path).append(")\n\n")
                }
                DocBlockKind.DIVIDER -> sb.append("---\n\n")
                DocBlockKind.PAGE_BREAK, DocBlockKind.SECTION_BREAK -> sb.append("\n---\n\n")
                DocBlockKind.HYPERLINK -> sb.append("[${block.text}](${block.hyperlinkUrl})\n\n")
                DocBlockKind.EQUATION -> sb.append("$$\n${block.text}\n$$\n\n")
                else -> if (block.text.isNotBlank()) sb.append(block.text).append("\n\n")
            }
        }
        if (doc.footnotes.isNotEmpty()) {
            sb.append("---\n\n")
            doc.footnotes.sortedBy { it.number }.forEach { fn ->
                sb.append("[^${fn.number}]: ${fn.text}\n")
            }
            sb.append('\n')
        }
        return sb.toString()
    }

    fun exportToOdt(doc: MonoDocDocument, output: OutputStream) {
        val mimetypeBytes = "application/vnd.oasis.opendocument.text".toByteArray(Charsets.UTF_8)
        val manifestXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0" manifest:version="1.2">
              <manifest:file-entry manifest:full-path="/" manifest:media-type="application/vnd.oasis.opendocument.text"/>
              <manifest:file-entry manifest:full-path="content.xml" manifest:media-type="text/xml"/>
              <manifest:file-entry manifest:full-path="meta.xml" manifest:media-type="text/xml"/>
            </manifest:manifest>
        """.trimIndent()
        val metaXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <office:document-meta xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:dc="http://purl.org/dc/elements/1.1/" office:version="1.2">
              <office:meta><dc:title>${escapeXml(doc.title)}</dc:title><dc:creator>${escapeXml(doc.properties.author)}</dc:creator></office:meta>
            </office:document-meta>
        """.trimIndent()
        val bodyXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append("""<office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0" xmlns:table="urn:oasis:names:tc:opendocument:xmlns:table:1.0" office:version="1.2">""")
            append("<office:body><office:text>")
            for (block in doc.blocks) {
                when (block.kind) {
                    DocBlockKind.PARAGRAPH, DocBlockKind.DROP_CAP -> {
                        when (block.styleType) {
                            ParagraphStyleType.HEADING_1 -> append("<text:h text:outline-level=\"1\">${escapeXml(block.text)}</text:h>")
                            ParagraphStyleType.HEADING_2 -> append("<text:h text:outline-level=\"2\">${escapeXml(block.text)}</text:h>")
                            ParagraphStyleType.HEADING_3 -> append("<text:h text:outline-level=\"3\">${escapeXml(block.text)}</text:h>")
                            else -> append("<text:p>${escapeXml(block.text)}</text:p>")
                        }
                    }
                    DocBlockKind.TABLE -> {
                        append("<table:table>")
                        block.tableRows.forEach { row ->
                            append("<table:table-row>")
                            row.forEach { cell ->
                                append("<table:table-cell><text:p>${escapeXml(cell)}</text:p></table:table-cell>")
                            }
                            append("</table:table-row>")
                        }
                        append("</table:table>")
                    }
                    DocBlockKind.IMAGE -> {
                        val label = block.imageCaption.ifBlank { "Image" }
                        append("<text:p>[${escapeXml(label)}]</text:p>")
                    }
                    DocBlockKind.DIVIDER -> append("<text:p>---</text:p>")
                    DocBlockKind.PAGE_BREAK, DocBlockKind.SECTION_BREAK -> append("<text:p/>")
                    else -> append("<text:p>${escapeXml(block.text)}</text:p>")
                }
            }
            if (doc.footnotes.isNotEmpty()) {
                append("<text:p>---</text:p>")
                doc.footnotes.sortedBy { it.number }.forEach { fn ->
                    append("<text:p>[${fn.number}] ${escapeXml(fn.text)}</text:p>")
                }
            }
            append("</office:text></office:body></office:document-content>")
        }

        ZipOutputStream(output).use { zos ->
            // ODF spec requires mimetype as first uncompressed STORED entry
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimetypeBytes.size.toLong()
                compressedSize = mimetypeBytes.size.toLong()
                val crc = CRC32().apply { update(mimetypeBytes) }
                this.crc = crc.value
            }
            zos.putNextEntry(mimeEntry)
            zos.write(mimetypeBytes)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("META-INF/manifest.xml"))
            zos.write(manifestXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("meta.xml"))
            zos.write(metaXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("content.xml"))
            zos.write(bodyXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
    }

    fun exportToPdf(doc: MonoDocDocument, output: OutputStream) {
        val pdf = PdfDocument()
        val isLandscape = doc.pageSettings.orientation == PageOrientation.LANDSCAPE
        val pageWidth = if (isLandscape) doc.pageSettings.size.heightPt else doc.pageSettings.size.widthPt
        val pageHeight = if (isLandscape) doc.pageSettings.size.widthPt else doc.pageSettings.size.heightPt
        val margin = doc.pageSettings.margins.marginPt.toFloat()
        val contentWidth = (pageWidth - margin * 2).toInt().coerceAtLeast(100)

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        var y = margin

        fun drawWatermark(c: Canvas) {
            if (doc.watermarkText.isBlank()) return
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(36, 100, 116, 139)
                textSize = 48f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            c.save()
            c.rotate(-35f, pageWidth / 2f, pageHeight / 2f)
            c.drawText(doc.watermarkText.uppercase(), pageWidth / 2f, pageHeight / 2f, wmPaint)
            c.restore()
        }

        fun drawHeaderFooter(c: Canvas, num: Int) {
            if (doc.pageBorderEnabled) {
                val bPaint = Paint().apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f
                    color = runCatching { android.graphics.Color.parseColor(doc.pageBorderColorHex) }
                        .getOrDefault(android.graphics.Color.DKGRAY)
                }
                c.drawRect(margin * 0.65f, margin * 0.65f, pageWidth - margin * 0.65f, pageHeight - margin * 0.65f, bPaint)
            }
            drawWatermark(c)
            val hfPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.DKGRAY
                textSize = 9f
            }
            if (doc.headerText.isNotBlank()) {
                c.drawText(doc.headerText, margin, margin * 0.55f, hfPaint)
            }
            val footer = buildString {
                if (doc.footerText.isNotBlank()) append(doc.footerText)
                if (doc.showPageNumbers) {
                    if (isNotEmpty()) append("   •   ")
                    append("Page $num")
                }
            }
            if (footer.isNotBlank()) {
                c.drawText(footer, margin, pageHeight - margin * 0.42f, hfPaint)
            }
        }

        fun nextPage() {
            drawHeaderFooter(canvas, pageNum)
            pdf.finishPage(page)
            pageNum++
            pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            page = pdf.startPage(pageInfo)
            canvas = page.canvas
            y = margin
        }

        val maxY = pageHeight - margin
        var listNum = 1
        for (block in doc.blocks) {
            when (block.kind) {
                DocBlockKind.PAGE_BREAK, DocBlockKind.SECTION_BREAK -> nextPage()
                DocBlockKind.DIVIDER -> {
                    if (y + 16f > maxY) nextPage()
                    val p = Paint().apply {
                        color = android.graphics.Color.LTGRAY
                        strokeWidth = 1f
                    }
                    canvas.drawLine(margin, y + 6f, pageWidth - margin, y + 6f, p)
                    y += 16f
                }
                DocBlockKind.IMAGE -> {
                    val bmp = block.imagePath?.let { path ->
                        val f = File(path)
                        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                    }
                    val targetW = (contentWidth * block.imageWidthPercent.coerceIn(0.25f, 1f))
                    val targetH = if (bmp != null && bmp.width > 0) {
                        (targetW * bmp.height / bmp.width.toFloat()).coerceAtMost(maxY - margin - 30f)
                    } else 80f
                    if (y + targetH + 22f > maxY && y > margin) nextPage()
                    val left = margin + (contentWidth - targetW) / 2f
                    if (bmp != null) {
                        canvas.drawBitmap(bmp, null, RectF(left, y, left + targetW, y + targetH), null)
                        bmp.recycle()
                    } else {
                        val boxPaint = Paint().apply {
                            style = Paint.Style.STROKE
                            color = android.graphics.Color.GRAY
                        }
                        canvas.drawRect(left, y, left + targetW, y + targetH, boxPaint)
                    }
                    y += targetH + 6f
                    if (block.imageCaption.isNotBlank()) {
                        val capPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.DKGRAY
                            textSize = 9.5f
                            textAlign = Paint.Align.CENTER
                        }
                        canvas.drawText(block.imageCaption, margin + contentWidth / 2f, y + 8f, capPaint)
                        y += 16f
                    }
                }
                DocBlockKind.TABLE -> {
                    val rowHeight = 22f
                    val cols = block.tableRows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                    val colW = contentWidth.toFloat() / cols
                    val borderPaint = Paint().apply {
                        style = Paint.Style.STROKE
                        color = android.graphics.Color.GRAY
                        strokeWidth = 0.8f
                    }
                    val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.BLACK
                        textSize = 10f
                    }
                    block.tableRows.forEachIndexed { rIdx, row ->
                        if (y + rowHeight > maxY) nextPage()
                        cellPaint.isFakeBoldText = rIdx == 0 && block.tableHasHeader
                        for (cIdx in 0 until cols) {
                            val left = margin + cIdx * colW
                            canvas.drawRect(left, y, left + colW, y + rowHeight, borderPaint)
                            val txt = row.getOrElse(cIdx) { "" }
                            canvas.drawText(txt.take(28), left + 4f, y + 15f, cellPaint)
                        }
                        y += rowHeight
                    }
                    y += 10f
                }
                DocBlockKind.COVER_PAGE -> {
                    val boxH = 150f
                    if (y + boxH > maxY && y > margin) nextPage()
                    val fillP = Paint().apply {
                        color = runCatching { android.graphics.Color.parseColor(block.accentHex) }
                            .getOrDefault(android.graphics.Color.rgb(45, 85, 229))
                    }
                    canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + boxH), 8f, 8f, fillP)
                    val titleP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        textSize = 22f
                        typeface = Typeface.DEFAULT_BOLD
                    }
                    canvas.drawText(block.text.ifBlank { doc.title }.take(40), margin + 20f, y + 72f, titleP)
                    val subP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb(220, 255, 255, 255)
                        textSize = 11f
                    }
                    canvas.drawText("${doc.properties.author} • ${doc.documentThemeName}", margin + 20f, y + 102f, subP)
                    y += boxH + 14f
                }
                DocBlockKind.TEXT_BOX, DocBlockKind.WORDART, DocBlockKind.SHAPE,
                DocBlockKind.EQUATION, DocBlockKind.DIAGRAM, DocBlockKind.CHART,
                DocBlockKind.HYPERLINK, DocBlockKind.CONTENT_CONTROL -> {
                    val boxH = if (block.kind == DocBlockKind.CHART) 90f else 42f
                    if (y + boxH > maxY && y > margin) nextPage()
                    val strokeP = Paint().apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 1.2f
                        color = runCatching { android.graphics.Color.parseColor(block.accentHex) }
                            .getOrDefault(android.graphics.Color.DKGRAY)
                    }
                    canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + boxH), 6f, 6f, strokeP)
                    val label = when (block.kind) {
                        DocBlockKind.WORDART -> "WORDART: ${block.text}"
                        DocBlockKind.EQUATION -> "f(x): ${block.text}"
                        DocBlockKind.HYPERLINK -> "${block.text} (${block.hyperlinkUrl})"
                        DocBlockKind.CONTENT_CONTROL -> "[${block.controlType.label}] ${block.text}: ${block.controlValue}"
                        DocBlockKind.CHART -> "Chart (${block.text}): " + block.chartLabels.zip(block.chartValues).joinToString { "${it.first}=${it.second}" }
                        else -> "${block.kind.name}: ${block.text}"
                    }
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.BLACK
                        textSize = 10.5f
                    }
                    canvas.drawText(label.take(72), margin + 10f, y + 24f, tp)
                    y += boxH + 8f
                }
                DocBlockKind.PARAGRAPH, DocBlockKind.DROP_CAP -> {
                    val prefix = when (block.listStyle) {
                        ListStyleType.BULLET -> "•  "
                        ListStyleType.NUMBERED -> "${listNum++}.  "
                        ListStyleType.MULTILEVEL -> when (block.indentLevel) {
                            0 -> "${listNum++}.  "
                            1 -> "a.  "
                            else -> "i.  "
                        }
                        ListStyleType.NONE -> {
                            listNum = 1
                            ""
                        }
                    }
                    val textToDraw = (prefix + block.text).ifEmpty { " " }
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.BLACK
                        textSize = when (block.styleType) {
                            ParagraphStyleType.HEADING_1 -> 20f
                            ParagraphStyleType.HEADING_2 -> 16f
                            ParagraphStyleType.HEADING_3 -> 13.5f
                            ParagraphStyleType.CODE -> 10.5f
                            else -> 11.5f
                        }
                        typeface = when {
                            block.styleType == ParagraphStyleType.CODE -> Typeface.MONOSPACE
                            block.styleType.isBoldDefault -> Typeface.DEFAULT_BOLD
                            else -> Typeface.DEFAULT
                        }
                    }
                    val align = when (block.alignment) {
                        DocAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
                        DocAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                        else -> Layout.Alignment.ALIGN_NORMAL
                    }
                    val layout = StaticLayout.Builder
                        .obtain(textToDraw, 0, textToDraw.length, tp, contentWidth)
                        .setAlignment(align)
                        .setLineSpacing(0f, block.lineSpacing)
                        .build()
                    if (y + layout.height > maxY && y > margin) {
                        nextPage()
                    }
                    y += block.spaceBeforePt * 0.6f
                    canvas.save()
                    canvas.translate(margin + block.indentLevel * 14f, y)
                    layout.draw(canvas)
                    canvas.restore()
                    y += layout.height + block.spaceAfterPt + 4f
                }
            }
        }
        if (doc.footnotes.isNotEmpty()) {
            if (y + 32f > maxY) nextPage()
            val divPaint = Paint().apply {
                color = android.graphics.Color.GRAY
                strokeWidth = 0.8f
            }
            canvas.drawLine(margin, y + 4f, margin + contentWidth * 0.4f, y + 4f, divPaint)
            y += 14f
            val fnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.DKGRAY
                textSize = 9.5f
            }
            doc.footnotes.sortedBy { it.number }.forEach { fn ->
                val tag = if (fn.isEndnote) "Endnote" else "Note"
                val line = "[${fn.number}] ($tag) ${fn.text}"
                val layout = StaticLayout.Builder
                    .obtain(line, 0, line.length, fnPaint, contentWidth)
                    .build()
                if (y + layout.height > maxY && y > margin) nextPage()
                canvas.save()
                canvas.translate(margin, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 4f
            }
        }
        drawHeaderFooter(canvas, pageNum)
        pdf.finishPage(page)
        pdf.writeTo(output)
        pdf.close()
    }

    fun importFromPlainText(title: String, content: String): MonoDocDocument {
        val lines = content.replace("\r\n", "\n").split('\n')
        val blocks = if (lines.isEmpty()) {
            listOf(DocBlock())
        } else {
            lines.map { line ->
                when {
                    line.startsWith("# ") -> DocBlock(text = line.removePrefix("# "), styleType = ParagraphStyleType.HEADING_1)
                    line.startsWith("## ") -> DocBlock(text = line.removePrefix("## "), styleType = ParagraphStyleType.HEADING_2)
                    line.startsWith("### ") -> DocBlock(text = line.removePrefix("### "), styleType = ParagraphStyleType.HEADING_3)
                    line.startsWith("- ") || line.startsWith("* ") -> DocBlock(text = line.drop(2), listStyle = ListStyleType.BULLET)
                    line.trim() == "---" -> DocBlock(kind = DocBlockKind.DIVIDER)
                    else -> DocBlock(text = line)
                }
            }
        }
        return MonoDocDocument(id = UUID.randomUUID().toString(), title = title, blocks = blocks)
    }

    fun importFromOdt(title: String, bytes: ByteArray): MonoDocDocument {
        var contentXml: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "content.xml") {
                    contentXml = zis.readBytes()
                    break
                }
                entry = zis.nextEntry
            }
        }
        if (contentXml == null) {
            return MonoDocDocument(
                id = UUID.randomUUID().toString(),
                title = title,
                importWarnings = listOf("ODT content.xml was missing; opened empty document.")
            )
        }
        val blocks = mutableListOf<DocBlock>()
        val warnings = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(contentXml), "UTF-8")
        var event = parser.eventType
        val currentText = StringBuilder()
        var currentTag: String? = null
        var outlineLevel = 1
        var hasUnsupportedDrawing = false
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name ?: ""
                    if (name.endsWith(":p") || name == "p" || name.endsWith(":h") || name == "h") {
                        currentTag = if (name.endsWith(":h") || name == "h") "h" else "p"
                        currentText.clear()
                        outlineLevel = parser.getAttributeValue(null, "text:outline-level")?.toIntOrNull() ?: 1
                    } else if (name.contains("frame") || name.contains("draw")) {
                        hasUnsupportedDrawing = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (currentTag != null) currentText.append(parser.text ?: "")
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name ?: ""
                    if ((name.endsWith(":p") || name == "p" || name.endsWith(":h") || name == "h") && currentTag != null) {
                        val style = if (currentTag == "h") {
                            when (outlineLevel) {
                                1 -> ParagraphStyleType.HEADING_1
                                2 -> ParagraphStyleType.HEADING_2
                                else -> ParagraphStyleType.HEADING_3
                            }
                        } else ParagraphStyleType.BODY
                        blocks.add(DocBlock(text = currentText.toString(), styleType = style))
                        currentTag = null
                    }
                }
            }
            event = parser.next()
        }
        if (hasUnsupportedDrawing) {
            warnings.add("Some embedded ODT drawing frames were omitted during import.")
        }
        return MonoDocDocument(
            id = UUID.randomUUID().toString(),
            title = title,
            blocks = blocks.ifEmpty { listOf(DocBlock()) },
            importWarnings = warnings
        )
    }

    fun importFromDocx(title: String, bytes: ByteArray): MonoDocDocument {
        var documentXml: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    documentXml = zis.readBytes()
                    break
                }
                entry = zis.nextEntry
            }
        }
        if (documentXml == null) {
            return MonoDocDocument(
                id = UUID.randomUUID().toString(),
                title = title,
                importWarnings = listOf("DOCX word/document.xml could not be parsed.")
            )
        }
        val blocks = mutableListOf<DocBlock>()
        val warnings = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(documentXml), "UTF-8")
        var event = parser.eventType
        val currentText = StringBuilder()
        var inParagraph = false
        var inText = false
        var hasDrawing = false
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name ?: ""
                    if (name == "w:p" || name == "p") {
                        inParagraph = true
                        currentText.clear()
                    } else if (name == "w:t" || name == "t") {
                        inText = true
                    } else if (name.contains("drawing") || name.contains("pict")) {
                        hasDrawing = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inParagraph && inText) currentText.append(parser.text ?: "")
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name ?: ""
                    if (name == "w:t" || name == "t") {
                        inText = false
                    } else if ((name == "w:p" || name == "p") && inParagraph) {
                        blocks.add(DocBlock(text = currentText.toString()))
                        inParagraph = false
                    }
                }
            }
            event = parser.next()
        }
        if (hasDrawing) {
            warnings.add("Embedded DOCX images/drawings are not yet rendered and were preserved as text-only import.")
        }
        return MonoDocDocument(
            id = UUID.randomUUID().toString(),
            title = title,
            blocks = blocks.ifEmpty { listOf(DocBlock()) },
            importWarnings = warnings
        )
    }

    fun generateTocBlocks(doc: MonoDocDocument): List<DocBlock> {
        val headings = doc.blocks.filter {
            it.kind == DocBlockKind.PARAGRAPH &&
                (it.styleType == ParagraphStyleType.HEADING_1 ||
                    it.styleType == ParagraphStyleType.HEADING_2 ||
                    it.styleType == ParagraphStyleType.HEADING_3) &&
                it.text.isNotBlank()
        }
        val entries = mutableListOf(
            DocBlock(
                text = "Table of Contents",
                styleType = ParagraphStyleType.HEADING_2
            )
        )
        if (headings.isEmpty()) {
            entries.add(DocBlock(text = "(Add Heading 1–3 paragraphs to populate TOC)"))
        } else {
            var h1Index = 0
            var h2Index = 0
            headings.forEach { h ->
                val indent = when (h.styleType) {
                    ParagraphStyleType.HEADING_1 -> {
                        h1Index++
                        h2Index = 0
                        0
                    }
                    ParagraphStyleType.HEADING_2 -> {
                        h2Index++
                        1
                    }
                    else -> 2
                }
                val prefix = when (h.styleType) {
                    ParagraphStyleType.HEADING_1 -> "$h1Index. "
                    ParagraphStyleType.HEADING_2 -> "$h1Index.$h2Index "
                    else -> "• "
                }
                entries.add(
                    DocBlock(
                        text = "$prefix${h.text.trim()}",
                        indentLevel = indent,
                        styleType = ParagraphStyleType.BODY
                    )
                )
            }
        }
        entries.add(DocBlock(kind = DocBlockKind.DIVIDER))
        return entries
    }

    fun recordRevision(doc: MonoDocDocument, blockId: String, oldText: String, newText: String): MonoDocDocument {
        if (!doc.trackChangesEnabled || oldText == newText) return doc
        val existingIdx = doc.revisions.indexOfLast {
            it.blockId == blockId && it.status == RevisionStatus.PENDING
        }
        val updatedRevs = doc.revisions.toMutableList()
        if (existingIdx >= 0) {
            val prev = updatedRevs[existingIdx]
            updatedRevs[existingIdx] = prev.copy(
                proposedText = newText,
                timestamp = System.currentTimeMillis()
            )
        } else {
            updatedRevs.add(
                DocRevision(
                    blockId = blockId,
                    kind = if (oldText.isEmpty()) RevisionKind.INSERT else RevisionKind.EDIT,
                    originalText = oldText,
                    proposedText = newText
                )
            )
        }
        return doc.copy(revisions = updatedRevs)
    }

    fun acceptRevision(doc: MonoDocDocument, revId: String): MonoDocDocument {
        val updatedRevs = doc.revisions.map {
            if (it.id == revId) it.copy(status = RevisionStatus.ACCEPTED) else it
        }
        return doc.copy(revisions = updatedRevs)
    }

    fun rejectRevision(doc: MonoDocDocument, revId: String): MonoDocDocument {
        val rev = doc.revisions.firstOrNull { it.id == revId } ?: return doc
        val updatedBlocks = doc.blocks.map { block ->
            if (block.id == rev.blockId && block.kind == DocBlockKind.PARAGRAPH) {
                block.copy(
                    text = rev.originalText,
                    runs = block.runs.mapNotNull { r ->
                        val s = r.start.coerceIn(0, rev.originalText.length)
                        val e = r.end.coerceIn(0, rev.originalText.length)
                        if (e > s) r.copy(start = s, end = e) else null
                    }
                )
            } else block
        }
        val updatedRevs = doc.revisions.map {
            if (it.id == revId) it.copy(status = RevisionStatus.REJECTED) else it
        }
        return doc.copy(blocks = updatedBlocks, revisions = updatedRevs)
    }

    fun acceptAllRevisions(doc: MonoDocDocument): MonoDocDocument =
        doc.copy(revisions = doc.revisions.map {
            if (it.status == RevisionStatus.PENDING) it.copy(status = RevisionStatus.ACCEPTED) else it
        })

    fun rejectAllRevisions(doc: MonoDocDocument): MonoDocDocument {
        var current = doc
        doc.revisions.filter { it.status == RevisionStatus.PENDING }.forEach { rev ->
            current = rejectRevision(current, rev.id)
        }
        return current
    }

    fun exportToDocx(doc: MonoDocDocument, output: OutputStream) = MonoDocCodecs.exportToDocx(doc, output)

    fun exportToRtf(doc: MonoDocDocument): String = MonoDocCodecs.exportToRtf(doc)

    fun importFromRtf(title: String, bytes: ByteArray): MonoDocDocument = MonoDocCodecs.importFromRtf(title, bytes)

    fun importFromLegacyDoc(title: String, bytes: ByteArray): MonoDocDocument = MonoDocCodecs.importFromLegacyDoc(title, bytes)

    fun compareDocuments(base: MonoDocDocument, other: MonoDocDocument): List<DocumentDiffEntry> =
        MonoDocCodecs.compareDocuments(base, other)

    fun generateBibliographyBlocks(doc: MonoDocDocument): List<DocBlock> =
        MonoDocCodecs.generateBibliographyBlocks(doc)

    fun generateIndexBlocks(doc: MonoDocDocument): List<DocBlock> =
        MonoDocCodecs.generateIndexBlocks(doc)

    fun convertCase(text: String, mode: String): String = when (mode.uppercase()) {
        "UPPER" -> text.uppercase()
        "LOWER" -> text.lowercase()
        "TITLE" -> text.split(Regex("\\s+")).joinToString(" ") { w ->
            w.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
        else -> text.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    fun applyDocumentTemplate(doc: MonoDocDocument, templateName: String): MonoDocDocument {
        val blocks = when (templateName) {
            "Business Report" -> listOf(
                DocBlock(kind = DocBlockKind.COVER_PAGE, text = doc.title, accentHex = "#2D55E5"),
                DocBlock(text = "Executive Summary", styleType = ParagraphStyleType.HEADING_1),
                DocBlock(text = "Summarize key metrics, goals, and operational milestones here."),
                DocBlock(text = "Key Findings", styleType = ParagraphStyleType.HEADING_2),
                DocBlock(text = "Revenue growth increased by 18% quarter-over-quarter.", listStyle = ListStyleType.BULLET),
                DocBlock(kind = DocBlockKind.CHART, text = "Quarterly Trend", chartLabels = listOf("Q1", "Q2", "Q3", "Q4"), chartValues = listOf(42f, 58f, 71f, 89f))
            )
            "Modern Resume" -> listOf(
                DocBlock(text = "Alex Rivera", styleType = ParagraphStyleType.HEADING_1, alignment = DocAlignment.CENTER),
                DocBlock(text = "Senior Software Engineer • Local Portfolio", alignment = DocAlignment.CENTER),
                DocBlock(kind = DocBlockKind.DIVIDER),
                DocBlock(text = "Experience", styleType = ParagraphStyleType.HEADING_2),
                DocBlock(text = "Lead Android Architect (2022–Present)", styleType = ParagraphStyleType.HEADING_3),
                DocBlock(text = "Designed offline-first Jetpack Compose apps and local SQLite engines.", listStyle = ListStyleType.BULLET),
                DocBlock(text = "Education & Skills", styleType = ParagraphStyleType.HEADING_2),
                DocBlock(text = "Kotlin, Jetpack Compose, SQLite, Accessibility, Systems Design")
            )
            "Formal Letter" -> listOf(
                DocBlock(text = "{{Date}}", alignment = DocAlignment.RIGHT),
                DocBlock(text = "Dear {{Name}},", styleType = ParagraphStyleType.HEADING_3),
                DocBlock(text = "Thank you for partnering with us on {{Organization}} initiatives. Please find the local summary enclosed."),
                DocBlock(text = "Sincerely,\nMonoOffice Author")
            )
            else -> listOf(
                DocBlock(text = doc.title, styleType = ParagraphStyleType.HEADING_1),
                DocBlock(text = "Section 1: Overview", styleType = ParagraphStyleType.HEADING_2),
                DocBlock(text = "Begin drafting your structured document here.")
            )
        }
        return doc.copy(blocks = blocks)
    }

    fun generateLabelsOrEnvelopeBlocks(mode: String, recipient: String, sender: String): List<DocBlock> {
        return if (mode == "ENVELOPE") {
            listOf(
                DocBlock(kind = DocBlockKind.TEXT_BOX, text = "FROM:\n$sender", alignment = DocAlignment.LEFT, accentHex = "#475569"),
                DocBlock(kind = DocBlockKind.TEXT_BOX, text = "TO:\n$recipient", alignment = DocAlignment.CENTER, accentHex = "#2D55E5")
            )
        } else {
            val rows = listOf(
                listOf(recipient, recipient),
                listOf(recipient, recipient)
            )
            listOf(DocBlock(kind = DocBlockKind.TABLE, tableRows = rows, tableHasHeader = false))
        }
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}

package com.example.monooffice.features.publish

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.monooffice.core.database.UserSqlSandbox
import com.example.monooffice.core.media.MonoBitmapUtils
import com.example.monooffice.core.proof.MonoProofingEngine
import com.example.monooffice.core.proof.ProofingReport
import com.example.monooffice.engines.monosheet.MonoWorkbook
import com.squareup.moshi.Moshi
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PreflightWarning(
    val elementId: String?,
    val pageLabel: String,
    val severity: String, // ERROR, WARNING
    val title: String,
    val detail: String
)

data class LinkedTextFlowResult(
    val assignedText: Map<String, String>,
    val overflowElementIds: Set<String>
)

object MonoPublishRenderer {

    fun parseHexIntSafe(hex: String, fallback: Int = 0xFF171717.toInt()): Int {
        val clean = hex.trim().removePrefix("#")
        return when (clean.length) {
            6 -> runCatching { (0xFF000000L or clean.toLong(16)).toInt() }.getOrDefault(fallback)
            8 -> runCatching { clean.toLong(16).toInt() }.getOrDefault(fallback)
            else -> fallback
        }
    }

    fun relativeLuminance(argb: Int): Double {
        fun channel(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        val r = channel((argb shr 16) and 0xFF)
        val g = channel((argb shr 8) and 0xFF)
        val b = channel(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(fgArgb: Int, bgArgb: Int): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        val hi = max(l1, l2)
        val lo = min(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    fun estimateMaxChars(el: PublishElement, pageW: Float, pageH: Float): Int {
        val boxW = (el.wRatio * pageW - 14f).coerceAtLeast(32f)
        val boxH = (el.hRatio * pageH - 12f).coerceAtLeast(24f)
        val font = el.fontSizePt.coerceIn(7f, 64f)
        val charsPerLine = (boxW / (font * 0.56f)).toInt().coerceAtLeast(6)
        val linesPerBox = (boxH / (font * 1.32f)).toInt().coerceAtLeast(1)
        return charsPerLine * linesPerBox
    }

    /**
     * Resolves chained text overflow across PublishElement.linkedNextId chains
     * without requiring Android Canvas so it is 100% deterministic and testable.
     */
    fun resolveLinkedTextFlow(doc: PublishDocument): LinkedTextFlowResult {
        val byId = doc.elements.associateBy { it.id }
        val linkedTargets = doc.elements.mapNotNull { it.linkedNextId }.toSet()
        val assigned = mutableMapOf<String, String>()
        val overflows = mutableSetOf<String>()
        val pageW = doc.resolvedWidthPt()
        val pageH = doc.resolvedHeightPt()

        // Find chain heads (elements that are not linked-to from another element, or break cycles safely)
        val visited = mutableSetOf<String>()
        val roots = doc.elements.filter { it.id !in linkedTargets } + doc.elements.filter { it.id in linkedTargets }

        for (root in roots) {
            if (root.id in visited) continue
            if (root.kind != PublishBoxKind.TEXT_BOX && root.kind != PublishBoxKind.LINKED_TEXT_BOX) continue

            val chain = mutableListOf<PublishElement>()
            var cur: PublishElement? = root
            while (cur != null && cur.id !in visited) {
                visited += cur.id
                chain += cur
                val nextId = cur.linkedNextId
                cur = if (nextId != null) byId[nextId] else null
            }

            if (chain.size == 1) {
                val cap = estimateMaxChars(chain[0], pageW, pageH)
                assigned[chain[0].id] = chain[0].text
                if (chain[0].text.length > cap) {
                    overflows += chain[0].id
                }
            } else {
                var remaining = chain.joinToString("\n") { it.text }.trimStart()
                chain.forEachIndexed { idx, box ->
                    val cap = estimateMaxChars(box, pageW, pageH)
                    if (remaining.isEmpty()) {
                        assigned[box.id] = ""
                    } else if (remaining.length <= cap) {
                        assigned[box.id] = remaining
                        remaining = ""
                    } else {
                        val splitAt = remaining.lastIndexOf(' ', cap).let { if (it > cap / 3) it else cap }
                        assigned[box.id] = remaining.substring(0, splitAt).trimEnd()
                        remaining = remaining.substring(splitAt).trimStart()
                        if (idx == chain.lastIndex && remaining.isNotEmpty()) {
                            overflows += box.id
                        }
                    }
                }
            }
        }
        return LinkedTextFlowResult(assigned, overflows)
    }

    fun runPreflight(doc: PublishDocument): List<PreflightWarning> {
        val warnings = mutableListOf<PreflightWarning>()
        val pageMap = doc.pages.associateBy { it.id }
        val flow = resolveLinkedTextFlow(doc)
        val pageW = doc.resolvedWidthPt()
        val pageH = doc.resolvedHeightPt()
        val marginRatioX = doc.marginPt / pageW
        val marginRatioY = doc.marginPt / pageH

        doc.elements.forEach { el ->
            val page = pageMap[el.pageId]
            val pageLabel = page?.label ?: "Page"
            if (el.id in flow.overflowElementIds) {
                warnings += PreflightWarning(
                    elementId = el.id,
                    pageLabel = pageLabel,
                    severity = "ERROR",
                    title = "Text Overflow in \"${el.title}\"",
                    detail = "Copy exceeds frame height. Link another text box or expand this frame."
                )
            }
            if (el.kind == PublishBoxKind.IMAGE && el.imagePath.isNullOrBlank()) {
                warnings += PreflightWarning(
                    elementId = el.id,
                    pageLabel = pageLabel,
                    severity = "WARNING",
                    title = "Empty Image Frame \"${el.title}\"",
                    detail = "Tap the frame to select a photo before printing."
                )
            }
            if (el.xRatio < marginRatioX * 0.4f || el.yRatio < marginRatioY * 0.4f ||
                el.xRatio + el.wRatio > 1f - marginRatioX * 0.4f ||
                el.yRatio + el.hRatio > 1f - marginRatioY * 0.4f
            ) {
                warnings += PreflightWarning(
                    elementId = el.id,
                    pageLabel = pageLabel,
                    severity = "WARNING",
                    title = "Near Bleed Edge: \"${el.title}\"",
                    detail = "Frame sits close to trim edge; verify full bleed or nudge inside margins."
                )
            }
            if (el.kind in listOf(PublishBoxKind.TEXT_BOX, PublishBoxKind.LINKED_TEXT_BOX, PublishBoxKind.WORDART)) {
                val fg = parseHexIntSafe(el.textColorHex, 0xFF171717.toInt())
                val bg = parseHexIntSafe(el.fillHex, parseHexIntSafe(page?.backgroundHex ?: "#FFFFFF", 0xFFFFFFFF.toInt()))
                if (contrastRatio(fg, bg) < 3.0) {
                    warnings += PreflightWarning(
                        elementId = el.id,
                        pageLabel = pageLabel,
                        severity = "WARNING",
                        title = "Low Text Contrast in \"${el.title}\"",
                        detail = "Text and fill colors have < 3.0:1 contrast ratio for print readability."
                    )
                }
            }
        }
        return warnings
    }

    fun runSpellcheck(doc: PublishDocument): List<Pair<PublishElement, ProofingReport>> {
        return doc.elements.mapNotNull { el ->
            if (el.text.isBlank()) return@mapNotNull null
            val report = MonoProofingEngine.checkText(el.text)
            if (report.spellingIssues.isNotEmpty() || report.grammarIssues.isNotEmpty()) {
                el to report
            } else null
        }
    }

    fun parseCsvRecords(csvText: String): List<Map<String, String>> {
        val lines = csvText.replace("\r\n", "\n").split('\n').filter { it.isNotBlank() }
        if (lines.size < 2) return emptyList()
        val headers = splitCsvLine(lines.first()).map { it.trim() }
        return lines.drop(1).map { line ->
            val vals = splitCsvLine(line)
            headers.mapIndexed { idx, h -> h to vals.getOrElse(idx) { "" }.trim() }.toMap()
        }
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    out += cur.toString()
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        out += cur.toString()
        return out
    }

    fun extractSheetMailMergeRecords(wb: MonoWorkbook): List<Map<String, String>> {
        val sheet = wb.sheets.getOrNull(wb.activeSheetIndex) ?: wb.sheets.firstOrNull() ?: return emptyList()
        val maxCol = (sheet.cells.maxOfOrNull { it.col } ?: -1)
        val maxRow = (sheet.cells.maxOfOrNull { it.row } ?: -1)
        if (maxCol < 0 || maxRow < 1) return emptyList()
        val cellMap = sheet.cells.associateBy { it.row to it.col }
        val headers = (0..maxCol).map { c ->
            cellMap[0 to c]?.cachedDisplay?.ifBlank { cellMap[0 to c]?.rawInput }?.trim().orEmpty()
        }
        val rows = mutableListOf<Map<String, String>>()
        for (r in 1..maxRow) {
            val map = mutableMapOf<String, String>()
            var nonEmpty = false
            headers.forEachIndexed { c, header ->
                if (header.isNotBlank()) {
                    val v = cellMap[r to c]?.cachedDisplay?.ifBlank { cellMap[r to c]?.rawInput } ?: ""
                    if (v.isNotBlank()) nonEmpty = true
                    map[header] = v
                }
            }
            if (nonEmpty) rows += map
        }
        return rows
    }

    fun extractSqliteMailMergeRecords(sandbox: UserSqlSandbox, tableName: String): List<Map<String, String>> {
        val res = sandbox.executeSql("SELECT * FROM \"${tableName.replace("\"", "\"\"")}\" LIMIT 200").getOrNull() ?: return emptyList()
        return res.rows.map { row ->
            res.columns.mapIndexed { idx, col -> col to row.getOrElse(idx) { "" } }.toMap()
        }
    }

    fun applyMailMerge(doc: PublishDocument, records: List<Map<String, String>>): PublishDocument {
        if (records.isEmpty()) return doc
        val mergedPages = mutableListOf<PublishPage>()
        val mergedElements = mutableListOf<PublishElement>()

        records.forEachIndexed { recIdx, record ->
            val idRemap = mutableMapOf<String, String>()
            doc.pages.forEach { p ->
                val newPageId = UUID.randomUUID().toString()
                idRemap[p.id] = newPageId
                mergedPages += p.copy(id = newPageId, label = "${p.label} (#${recIdx + 1})")
            }
            val elRemap = doc.elements.associate { it.id to UUID.randomUUID().toString() }
            doc.elements.forEach { el ->
                val targetPage = idRemap[el.pageId] ?: return@forEach
                fun sub(raw: String): String {
                    var out = raw
                    record.forEach { (k, v) ->
                        out = out.replace("{{$k}}", v, ignoreCase = true)
                    }
                    return out
                }
                mergedElements += el.copy(
                    id = elRemap[el.id] ?: UUID.randomUUID().toString(),
                    pageId = targetPage,
                    linkedNextId = el.linkedNextId?.let { elRemap[it] },
                    text = sub(el.text),
                    tableRows = el.tableRows.map { row -> row.map { sub(it) } }
                )
            }
        }
        return doc.copy(pages = mergedPages, elements = mergedElements)
    }

    fun renderPageToBitmap(
        doc: PublishDocument,
        pageIndex: Int,
        targetWidthPx: Int = 900,
        includePrintMarks: Boolean = false
    ): Bitmap {
        val pageW = doc.resolvedWidthPt()
        val pageH = doc.resolvedHeightPt()
        val markPadPt = if (includePrintMarks) 24f else 0f
        val totalW = pageW + markPadPt * 2
        val totalH = pageH + markPadPt * 2
        val scale = targetWidthPx / totalW
        val bmpW = targetWidthPx.coerceAtLeast(64)
        val bmpH = (totalH * scale).roundToInt().coerceAtLeast(64)
        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        drawPageOnCanvas(doc, pageIndex, canvas, includePrintMarks)
        return bmp
    }

    fun drawPageOnCanvas(
        doc: PublishDocument,
        pageIndex: Int,
        canvas: Canvas,
        includePrintMarks: Boolean = false
    ) {
        val page = doc.pages.getOrNull(pageIndex) ?: return
        val pageW = doc.resolvedWidthPt()
        val pageH = doc.resolvedHeightPt()
        val markPad = if (includePrintMarks) 24f else 0f
        val flow = resolveLinkedTextFlow(doc).assignedText
        val scheme = PublishColorSchemes.find(doc.colorSchemeId)

        val cmykFilter = if (doc.cmykPreview) {
            val cm = ColorMatrix().apply { setSaturation(0.84f) }
            ColorMatrixColorFilter(cm)
        } else null

        if (includePrintMarks) {
            canvas.drawColor(0xFFF3F4F6.toInt())
        }

        canvas.save()
        canvas.translate(markPad, markPad)

        // Page background
        val bgPaint = Paint().apply {
            color = parseHexIntSafe(page.backgroundHex, 0xFFFFFFFF.toInt())
            colorFilter = cmykFilter
        }
        canvas.drawRect(0f, 0f, pageW, pageH, bgPaint)

        // Master Page border
        val borderPaint = Paint().apply {
            style = Paint.Style.STROKE
            isAntiAlias = true
            colorFilter = cmykFilter
        }
        val m = doc.marginPt.coerceIn(12f, 120f)
        when (doc.masterPage.borderStyle) {
            "THIN" -> {
                borderPaint.color = 0xFFCBD5E1.toInt()
                borderPaint.strokeWidth = 1f
                canvas.drawRect(m * 0.5f, m * 0.5f, pageW - m * 0.5f, pageH - m * 0.5f, borderPaint)
            }
            "DOUBLE" -> {
                borderPaint.color = 0xFF64748B.toInt()
                borderPaint.strokeWidth = 1.2f
                canvas.drawRect(m * 0.45f, m * 0.45f, pageW - m * 0.45f, pageH - m * 0.45f, borderPaint)
                canvas.drawRect(m * 0.55f, m * 0.55f, pageW - m * 0.55f, pageH - m * 0.55f, borderPaint)
            }
            "ACCENT" -> {
                borderPaint.color = parseHexIntSafe(scheme.primaryHex)
                borderPaint.strokeWidth = 3f
                canvas.drawRect(m * 0.5f, m * 0.5f, pageW - m * 0.5f, pageH - m * 0.5f, borderPaint)
            }
        }

        // Master Header & Footer
        val hfPaint = TextPaint().apply {
            color = 0xFF64748B.toInt()
            textSize = 9.5f
            isAntiAlias = true
        }
        if (doc.masterPage.headerText.isNotBlank()) {
            canvas.drawText(doc.masterPage.headerText, m, m * 0.72f, hfPaint)
        }
        val footerRight = if (doc.masterPage.showPageNumbers) {
            "${doc.masterPage.pageNumberPrefix}${pageIndex + 1} / ${doc.pages.size}"
        } else ""
        if (doc.masterPage.footerText.isNotBlank() || footerRight.isNotBlank()) {
            val fText = listOf(doc.masterPage.footerText, footerRight).filter { it.isNotBlank() }.joinToString("  •  ")
            canvas.drawText(fText, m, pageH - m * 0.45f, hfPaint)
        }

        // Elements sorted by zOrder
        val elements = doc.elements.filter { it.pageId == page.id }.sortedBy { it.zOrder }
        for (el in elements) {
            val left = el.xRatio * pageW
            val top = el.yRatio * pageH
            val w = (el.wRatio * pageW).coerceAtLeast(16f)
            val h = (el.hRatio * pageH).coerceAtLeast(16f)

            canvas.save()
            canvas.rotate(el.rotationDeg, left + w / 2f, top + h / 2f)

            val alphaInt = (el.opacity.coerceIn(0.05f, 1f) * 255).toInt()
            val fillPaint = Paint().apply {
                style = Paint.Style.FILL
                color = parseHexIntSafe(el.fillHex, 0xFFF8FAFC.toInt())
                alpha = alphaInt
                isAntiAlias = true
                colorFilter = cmykFilter
            }
            val strokePaint = Paint().apply {
                style = Paint.Style.STROKE
                color = parseHexIntSafe(el.borderHex, 0xFFCBD5E1.toInt())
                strokeWidth = el.borderWidthPt
                alpha = alphaInt
                isAntiAlias = true
                colorFilter = cmykFilter
            }

            when (el.kind) {
                PublishBoxKind.SHAPE_CIRCLE -> {
                    val oval = RectF(left, top, left + w, top + h)
                    canvas.drawOval(oval, fillPaint)
                    if (el.borderWidthPt > 0f) canvas.drawOval(oval, strokePaint)
                }
                PublishBoxKind.IMAGE -> {
                    val rect = RectF(left, top, left + w, top + h)
                    val imgFile = el.imagePath?.let { File(it) }
                    if (imgFile != null && imgFile.exists()) {
                        val imgBmp = MonoBitmapUtils.decodeSampledBitmap(imgFile.absolutePath, 1024, 1024)
                        if (imgBmp != null) {
                            canvas.save()
                            canvas.clipRect(rect)
                            val zoom = el.cropZoom.coerceIn(0.5f, 3f)
                            val drawPaint = Paint().apply { alpha = alphaInt; colorFilter = cmykFilter; isFilterBitmap = true }
                            val dst = RectF(
                                left - (w * (zoom - 1f) / 2f),
                                top - (h * (zoom - 1f) / 2f),
                                left + w + (w * (zoom - 1f) / 2f),
                                top + h + (h * (zoom - 1f) / 2f)
                            )
                            canvas.drawBitmap(imgBmp, null, dst, drawPaint)
                            imgBmp.recycle()
                            canvas.restore()
                        } else {
                            canvas.drawRect(rect, fillPaint)
                        }
                    } else {
                        canvas.drawRect(rect, fillPaint)
                    }
                    if (el.borderWidthPt > 0f) canvas.drawRect(rect, strokePaint)
                }
                PublishBoxKind.TABLE -> {
                    val rect = RectF(left, top, left + w, top + h)
                    canvas.drawRect(rect, fillPaint)
                    val rows = el.tableRows.ifEmpty { listOf(listOf("Col A", "Col B"), listOf("100", "200")) }
                    val rowH = h / rows.size.coerceAtLeast(1)
                    val tPaint = TextPaint().apply {
                        color = parseHexIntSafe(el.textColorHex)
                        textSize = (el.fontSizePt * 0.85f).coerceIn(7f, 18f)
                        isAntiAlias = true
                    }
                    rows.forEachIndexed { rIdx, rCells ->
                        val colCount = rCells.size.coerceAtLeast(1)
                        val colW = w / colCount
                        val rTop = top + rIdx * rowH
                        if (rIdx == 0) {
                            val hdrPaint = Paint().apply { color = parseHexIntSafe(el.accentHex); alpha = 42 }
                            canvas.drawRect(left, rTop, left + w, rTop + rowH, hdrPaint)
                        }
                        rCells.forEachIndexed { cIdx, cellVal ->
                            val cLeft = left + cIdx * colW
                            canvas.drawRect(cLeft, rTop, cLeft + colW, rTop + rowH, strokePaint)
                            canvas.drawText(cellVal.take(18), cLeft + 4f, rTop + rowH * 0.65f, tPaint)
                        }
                    }
                }
                PublishBoxKind.CHART -> {
                    val rect = RectF(left, top, left + w, top + h)
                    canvas.drawRect(rect, fillPaint)
                    if (el.borderWidthPt > 0f) canvas.drawRect(rect, strokePaint)
                    val vals = el.chartValues.ifEmpty { listOf(30f, 60f, 45f, 85f) }
                    val labels = el.chartLabels
                    val maxVal = (vals.maxOrNull() ?: 100f).coerceAtLeast(1f)
                    val titleP = TextPaint().apply { color = parseHexIntSafe(el.textColorHex); textSize = 11f; isFakeBoldText = true; isAntiAlias = true }
                    canvas.drawText(el.text.ifBlank { el.title }, left + 8f, top + 16f, titleP)
                    val barAreaTop = top + 24f
                    val barAreaH = (h - 42f).coerceAtLeast(16f)
                    val barW = ((w - 20f) / vals.size.coerceAtLeast(1))
                    val barPaint = Paint().apply { color = parseHexIntSafe(el.accentHex); colorFilter = cmykFilter }
                    vals.forEachIndexed { idx, v ->
                        val ratio = (v / maxVal).coerceIn(0f, 1f)
                        val bh = barAreaH * ratio
                        val bx = left + 12f + idx * barW
                        canvas.drawRect(bx, barAreaTop + (barAreaH - bh), bx + barW * 0.68f, barAreaTop + barAreaH, barPaint)
                        val lbl = labels.getOrElse(idx) { "${idx + 1}" }
                        canvas.drawText(lbl.take(5), bx, top + h - 5f, hfPaint)
                    }
                }
                else -> {
                    val rect = RectF(left, top, left + w, top + h)
                    canvas.drawRoundRect(rect, 4f, 4f, fillPaint)
                    if (el.borderWidthPt > 0f) canvas.drawRoundRect(rect, 4f, 4f, strokePaint)
                }
            }

            // Text rendering for textual/shape/wordart frames
            if (el.kind in listOf(
                    PublishBoxKind.TEXT_BOX,
                    PublishBoxKind.LINKED_TEXT_BOX,
                    PublishBoxKind.SHAPE_RECT,
                    PublishBoxKind.SHAPE_CIRCLE,
                    PublishBoxKind.WORDART,
                    PublishBoxKind.HEADER,
                    PublishBoxKind.FOOTER
                )
            ) {
                val displayText = flow[el.id] ?: el.text
                if (displayText.isNotBlank()) {
                    val baseFamily = when (el.fontFamily) {
                        "Serif" -> Typeface.SERIF
                        "Mono" -> Typeface.MONOSPACE
                        else -> Typeface.SANS_SERIF
                    }
                    val styleBits = (if (el.bold) Typeface.BOLD else 0) or (if (el.italic) Typeface.ITALIC else 0)
                    val tp = TextPaint().apply {
                        color = parseHexIntSafe(el.textColorHex)
                        textSize = el.fontSizePt.coerceIn(7f, 72f)
                        typeface = Typeface.create(baseFamily, styleBits)
                        alpha = alphaInt
                        isAntiAlias = true
                        colorFilter = cmykFilter
                        if (el.kind == PublishBoxKind.WORDART) {
                            setShadowLayer(2.5f, 1.5f, 1.5f, 0x55000000)
                        }
                    }
                    val pad = 8f
                    val availW = (w - pad * 2).toInt().coerceAtLeast(12)
                    val align = if (el.kind == PublishBoxKind.WORDART || el.kind == PublishBoxKind.SHAPE_CIRCLE) {
                        Layout.Alignment.ALIGN_CENTER
                    } else {
                        Layout.Alignment.ALIGN_NORMAL
                    }
                    val layout = StaticLayout.Builder.obtain(displayText, 0, displayText.length, tp, availW)
                        .setAlignment(align)
                        .setIncludePad(false)
                        .build()
                    canvas.save()
                    canvas.clipRect(left + pad / 2f, top + pad / 2f, left + w - pad / 2f, top + h - pad / 2f)
                    val dy = if (el.kind == PublishBoxKind.WORDART || el.kind == PublishBoxKind.SHAPE_CIRCLE) {
                        top + ((h - layout.height) / 2f).coerceAtLeast(pad)
                    } else {
                        top + pad
                    }
                    canvas.translate(left + pad, dy)
                    layout.draw(canvas)
                    canvas.restore()
                }
            }

            canvas.restore()
        }
        canvas.restore()

        // Commercial Print Marks (Bleed frame + Corner Crop Marks + Registration Crosshairs)
        if (includePrintMarks) {
            val markPaint = Paint().apply {
                color = 0xFF111111.toInt()
                strokeWidth = 0.8f
                style = Paint.Style.STROKE
                isAntiAlias = true
            }
            val bleedPaint = Paint().apply {
                color = 0xFFE11D48.toInt()
                strokeWidth = 0.7f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
            }
            val b = doc.bleedPt.coerceIn(4f, 20f)
            canvas.drawRect(markPad - b, markPad - b, markPad + pageW + b, markPad + pageH + b, bleedPaint)

            // Crop marks at 4 corners
            val len = 14f
            // Top-Left
            canvas.drawLine(markPad - len - 4f, markPad, markPad - 4f, markPad, markPaint)
            canvas.drawLine(markPad, markPad - len - 4f, markPad, markPad - 4f, markPaint)
            // Top-Right
            canvas.drawLine(markPad + pageW + 4f, markPad, markPad + pageW + len + 4f, markPad, markPaint)
            canvas.drawLine(markPad + pageW, markPad - len - 4f, markPad + pageW, markPad - 4f, markPaint)
            // Bottom-Left
            canvas.drawLine(markPad - len - 4f, markPad + pageH, markPad - 4f, markPad + pageH, markPaint)
            canvas.drawLine(markPad, markPad + pageH + 4f, markPad, markPad + pageH + len + 4f, markPaint)
            // Bottom-Right
            canvas.drawLine(markPad + pageW + 4f, markPad + pageH, markPad + pageW + len + 4f, markPad + pageH, markPaint)
            canvas.drawLine(markPad + pageW, markPad + pageH + 4f, markPad + pageW, markPad + pageH + len + 4f, markPaint)

            // Registration crosshairs (Top center & Left center)
            fun drawRegTarget(cx: Float, cy: Float) {
                canvas.drawCircle(cx, cy, 5f, markPaint)
                canvas.drawLine(cx - 8f, cy, cx + 8f, cy, markPaint)
                canvas.drawLine(cx, cy - 8f, cx, cy + 8f, markPaint)
            }
            drawRegTarget(markPad + pageW / 2f, markPad - 12f)
            drawRegTarget(markPad - 12f, markPad + pageH / 2f)
        }
    }

    fun exportToPdf(
        doc: PublishDocument,
        outStream: OutputStream,
        includePrintMarks: Boolean = false
    ): Boolean = runCatching {
        val pdf = PdfDocument()
        val markPad = if (includePrintMarks) 24 else 0
        val w = doc.resolvedWidthPt().roundToInt() + markPad * 2
        val h = doc.resolvedHeightPt().roundToInt() + markPad * 2
        doc.pages.forEachIndexed { idx, _ ->
            val info = PdfDocument.PageInfo.Builder(w, h, idx + 1).create()
            val page = pdf.startPage(info)
            drawPageOnCanvas(doc, idx, page.canvas, includePrintMarks)
            pdf.finishPage(page)
        }
        pdf.writeTo(outStream)
        pdf.close()
        true
    }.getOrDefault(false)

    fun exportToPngZip(
        doc: PublishDocument,
        outStream: OutputStream,
        includePrintMarks: Boolean = false
    ): Boolean = runCatching {
        ZipOutputStream(outStream).use { zip ->
            doc.pages.forEachIndexed { idx, page ->
                val bmp = renderPageToBitmap(doc, idx, targetWidthPx = 1240, includePrintMarks = includePrintMarks)
                val safeName = page.label.replace(Regex("[^A-Za-z0-9_-]"), "_")
                zip.putNextEntry(ZipEntry("page_${idx + 1}_$safeName.png"))
                bmp.compress(Bitmap.CompressFormat.PNG, 95, zip)
                zip.closeEntry()
                bmp.recycle()
            }
        }
        true
    }.getOrDefault(false)

    fun exportToMopubZip(
        title: String,
        doc: PublishDocument,
        moshi: Moshi,
        outStream: OutputStream
    ): Boolean = runCatching {
        val adapter = moshi.adapter(PublishDocument::class.java)
        ZipOutputStream(outStream).use { zip ->
            val remapped = doc.elements.mapIndexed { idx, el ->
                val imgFile = el.imagePath?.let { File(it) }
                if (imgFile != null && imgFile.exists()) {
                    val entryName = "media/asset_${idx}_${imgFile.name}"
                    zip.putNextEntry(ZipEntry(entryName))
                    imgFile.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    el.copy(imagePath = entryName)
                } else {
                    el
                }
            }
            val packagedDoc = doc.copy(elements = remapped)
            zip.putNextEntry(ZipEntry("manifest.json"))
            val manifest = """{"format":"mopub","version":"3.0.0","title":"${title.replace("\"", "'")}","pages":${doc.pages.size}}"""
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("publication.json"))
            zip.write(adapter.toJson(packagedDoc).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        true
    }.getOrDefault(false)

    fun importFromMopubZip(
        bytes: ByteArray,
        assetsDir: File,
        moshi: Moshi
    ): Pair<String, PublishDocument>? = runCatching {
        assetsDir.mkdirs()
        var pubJson: String? = null
        var title = "Imported Publication"
        val extractedAssets = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val content = zis.readBytes()
                    when {
                        entry.name == "publication.json" -> pubJson = content.toString(Charsets.UTF_8)
                        entry.name == "manifest.json" -> {
                            val mText = content.toString(Charsets.UTF_8)
                            val match = Regex("\"title\"\\s*:\\s*\"([^\"]+)\"").find(mText)
                            if (match != null) title = match.groupValues[1]
                        }
                        entry.name.startsWith("media/") -> {
                            val outFile = File(assetsDir, "${UUID.randomUUID()}_${File(entry.name).name}")
                            outFile.writeBytes(content)
                            extractedAssets[entry.name] = outFile.absolutePath
                        }
                    }
                }
                entry = zis.nextEntry
            }
        }
        val doc = pubJson?.let { moshi.adapter(PublishDocument::class.java).fromJson(it) } ?: return null
        val restoredElements = doc.elements.map { el ->
            val mappedPath = el.imagePath?.let { extractedAssets[it] ?: it }
            el.copy(imagePath = mappedPath)
        }
        title to doc.copy(elements = restoredElements)
    }.getOrNull()
}

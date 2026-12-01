package com.example.monooffice.engines.monoslide

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.monooffice.core.media.MonoBitmapUtils
import java.io.OutputStream
import kotlin.math.cos
import kotlin.math.sin

object SlidePdfExporter {

    fun renderSlideToBitmap(
        deck: MonoPresentation,
        slide: MonoSlide,
        slideIndex: Int,
        totalSlides: Int,
        width: Int = 1280,
        height: Int = 720
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawSlideOnCanvas(canvas, deck, slide, slideIndex, totalSlides, width.toFloat(), height.toFloat())
        return bmp
    }

    fun drawSlideOnCanvas(
        canvas: Canvas,
        deck: MonoPresentation,
        slide: MonoSlide,
        slideIndex: Int,
        totalSlides: Int,
        pageWidth: Float,
        slideHeight: Float
    ) {
        val bgColor = parseColor(slide.backgroundColorHex ?: deck.theme.bgHex, Color.DKGRAY)
        val gradColor = slide.backgroundGradientHex?.let { parseColor(it, bgColor) }
        val fgColor = parseColor(deck.theme.textHex, Color.WHITE)
        val accentColor = parseColor(deck.theme.accentHex, Color.CYAN)

        val bgPaint = Paint().apply {
            style = Paint.Style.FILL
            if (gradColor != null) {
                shader = LinearGradient(0f, 0f, pageWidth, slideHeight, bgColor, gradColor, Shader.TileMode.CLAMP)
            } else {
                color = bgColor
            }
        }
        canvas.drawRect(0f, 0f, pageWidth, slideHeight, bgPaint)

        slide.backgroundImagePath?.let { bgPath ->
            MonoBitmapUtils.decodeSampledBitmap(bgPath, 1280, 720)?.let { bgBmp ->
                val p = Paint().apply { alpha = 120 }
                canvas.drawBitmap(bgBmp, null, RectF(0f, 0f, pageWidth, slideHeight), p)
                bgBmp.recycle()
            }
        }

        if (deck.master.headerBadge.isNotBlank()) {
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor; textSize = slideHeight * 0.025f; isFakeBoldText = true
            }
            canvas.drawText(deck.master.headerBadge, pageWidth * 0.03f, slideHeight * 0.05f, hp)
        }

        slide.elements.sortedBy { it.zOrder }.forEach { elem ->
            val xr = if (elem.xRatio.isFinite()) elem.xRatio.coerceIn(0f, 0.96f) else 0.08f
            val yr = if (elem.yRatio.isFinite()) elem.yRatio.coerceIn(0f, 0.96f) else 0.12f
            val wr = if (elem.wRatio.isFinite()) elem.wRatio.coerceIn(0.05f, 1f) else 0.4f
            val hr = if (elem.hRatio.isFinite()) elem.hRatio.coerceIn(0.03f, 1f) else 0.2f
            val left = xr * pageWidth
            val top = yr * slideHeight
            val w = (wr * pageWidth).coerceAtLeast(20f)
            val h = (hr * slideHeight).coerceAtLeast(8f)
            val rect = RectF(left, top, left + w, top + h)
            val alphaInt = ((if (elem.opacity.isFinite()) elem.opacity else 1f).coerceIn(0.1f, 1f) * 255).toInt()

            canvas.save()
            val rot = if (elem.rotationDeg.isFinite()) elem.rotationDeg else 0f
            if (rot != 0f) {
                canvas.rotate(rot, rect.centerX(), rect.centerY())
            }

            when (elem.kind) {
                SlideElementKind.IMAGE -> {
                    MonoBitmapUtils.decodeSampledBitmap(elem.imagePath, 1280, 1280)?.let { bmp ->
                        canvas.drawBitmap(bmp, null, rect, Paint().apply { alpha = alphaInt })
                        bmp.recycle()
                    }
                }
                SlideElementKind.CIRCLE -> {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = parseColor(elem.fillColorHex ?: deck.theme.accentHex, accentColor)
                        alpha = alphaInt
                        style = Paint.Style.FILL
                    }
                    canvas.drawOval(rect, p)
                }
                SlideElementKind.STAR -> {
                    val path = Path()
                    val cx = rect.centerX(); val cy = rect.centerY()
                    val outer = minOf(w, h) * 0.48f; val inner = outer * 0.42f
                    for (i in 0 until 10) {
                        val r = if (i % 2 == 0) outer else inner
                        val angle = Math.toRadians((i * 36.0) - 90.0)
                        val px = cx + (r * cos(angle)).toFloat()
                        val py = cy + (r * sin(angle)).toFloat()
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = parseColor(elem.fillColorHex ?: deck.theme.accentHex, accentColor); alpha = alphaInt
                    })
                }
                SlideElementKind.ARROW -> {
                    val path = Path().apply {
                        moveTo(left, top + h * 0.3f)
                        lineTo(left + w * 0.65f, top + h * 0.3f)
                        lineTo(left + w * 0.65f, top)
                        lineTo(left + w, top + h * 0.5f)
                        lineTo(left + w * 0.65f, top + h)
                        lineTo(left + w * 0.65f, top + h * 0.7f)
                        lineTo(left, top + h * 0.7f)
                        close()
                    }
                    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = parseColor(elem.fillColorHex ?: deck.theme.accentHex, accentColor); alpha = alphaInt
                    })
                }
                SlideElementKind.LINE -> {
                    canvas.drawLine(left, top + h / 2f, left + w, top + h / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = parseColor(elem.fillColorHex ?: deck.theme.accentHex, accentColor); strokeWidth = 4f; alpha = alphaInt
                    })
                }
                SlideElementKind.CHART -> {
                    val bars = elem.chartData.ifEmpty { listOf(40f, 75f, 55f, 92f) }
                    val maxV = (bars.maxOrNull() ?: 100f).coerceAtLeast(1f)
                    val slot = w / bars.size
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor; alpha = alphaInt }
                    bars.forEachIndexed { i, v ->
                        val bh = (v / maxV) * (h - 12f)
                        canvas.drawRect(left + i * slot + slot * 0.15f, top + h - bh, left + (i + 1) * slot - slot * 0.15f, top + h, p)
                    }
                }
                SlideElementKind.TABLE -> {
                    val rows = elem.tableRows.ifEmpty { listOf(listOf("Item", "Value"), listOf("Q1", "120")) }
                    val rH = h / rows.size
                    val cW = w / (rows.firstOrNull()?.size ?: 1).coerceAtLeast(1)
                    val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = fgColor; strokeWidth = 1.5f; alpha = alphaInt }
                    val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fgColor; textSize = 11f; alpha = alphaInt }
                    rows.forEachIndexed { r, cols ->
                        cols.forEachIndexed { c, cell ->
                            val cx = left + c * cW; val cy = top + r * rH
                            canvas.drawRect(cx, cy, cx + cW, cy + rH, borderP)
                            canvas.drawText(cell.take(12), cx + 4f, cy + rH * 0.65f, textP)
                        }
                    }
                }
                SlideElementKind.MODEL_3D -> {
                    val wireP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = accentColor; strokeWidth = 2.5f; alpha = alphaInt }
                    val s = minOf(w, h) * 0.45f
                    val dx = s * 0.35f; val dy = s * 0.35f
                    val cx = rect.centerX() - s * 0.6f; val cy = rect.centerY() - s * 0.4f
                    canvas.drawRect(cx, cy + dy, cx + s, cy + dy + s, wireP)
                    canvas.drawRect(cx + dx, cy, cx + dx + s, cy + s, wireP)
                    canvas.drawLine(cx, cy + dy, cx + dx, cy, wireP)
                    canvas.drawLine(cx + s, cy + dy, cx + dx + s, cy, wireP)
                    canvas.drawLine(cx, cy + dy + s, cx + dx, cy + s, wireP)
                    canvas.drawLine(cx + s, cy + dy + s, cx + dx + s, cy + s, wireP)
                }
                else -> {
                    if (elem.fillColorHex != null) {
                        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = parseColor(elem.fillColorHex, accentColor); style = Paint.Style.FILL; alpha = alphaInt
                        })
                    }
                    val displayTxt = when (elem.kind) {
                        SlideElementKind.AUDIO -> "♪ Audio: ${elem.text.ifBlank { "Clip" }}"
                        SlideElementKind.VIDEO -> "▶ Video: ${elem.text.ifBlank { "Media" }}"
                        SlideElementKind.SMARTART -> elem.text.ifBlank { "Step 1 → Step 2 → Step 3" }
                        SlideElementKind.EQUATION -> elem.text.ifBlank { "E = mc²" }
                        else -> elem.text
                    }
                    if (displayTxt.isNotBlank()) {
                        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = parseColor(elem.textColorHex ?: deck.theme.textHex, fgColor)
                            alpha = alphaInt
                            textSize = elem.fontSizeSp.coerceIn(10f, 44f) * (slideHeight / 440f)
                            typeface = when {
                                elem.bold && elem.italic -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
                                elem.bold || elem.kind == SlideElementKind.WORDART -> Typeface.DEFAULT_BOLD
                                elem.italic -> Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                                else -> Typeface.DEFAULT
                            }
                        }
                        val layout = StaticLayout.Builder
                            .obtain(displayTxt, 0, displayTxt.length, tp, w.toInt().coerceAtLeast(24))
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .build()
                        canvas.save()
                        canvas.translate(left + 6f, top + 6f)
                        layout.draw(canvas)
                        canvas.restore()
                    }
                }
            }
            canvas.restore()
        }

        val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor; alpha = 165; textSize = slideHeight * 0.023f
        }
        if (deck.master.footerText.isNotBlank()) {
            canvas.drawText(deck.master.footerText, pageWidth * 0.03f, slideHeight * 0.965f, fp)
        }
        if (deck.master.showSlideNumber) {
            canvas.drawText("${slideIndex + 1} / $totalSlides", pageWidth * 0.91f, slideHeight * 0.965f, fp)
        }
    }

    fun exportDeckToPdf(
        deck: MonoPresentation,
        output: OutputStream,
        includeHidden: Boolean = false,
        includeNotes: Boolean = true
    ) {
        val slides = deck.slides.filter { includeHidden || !it.isHidden }
            .ifEmpty { deck.slides }
            .ifEmpty { listOf(MonoSlide(title = "Blank Slide")) }
        val pdf = PdfDocument()
        val pageWidth = 842
        val pageHeight = if (includeNotes) 595 else 474
        val slideHeight = if (includeNotes) 440f else pageHeight.toFloat()

        slides.forEachIndexed { idx, slide ->
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
            val page = pdf.startPage(info)
            val canvas = page.canvas

            drawSlideOnCanvas(canvas, deck, slide, idx, slides.size, pageWidth.toFloat(), slideHeight)

            if (includeNotes) {
                val notesBg = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
                canvas.drawRect(0f, slideHeight, pageWidth.toFloat(), pageHeight.toFloat(), notesBg)
                val borderP = Paint().apply { color = Color.LTGRAY; strokeWidth = 1f }
                canvas.drawLine(0f, slideHeight, pageWidth.toFloat(), slideHeight, borderP)
                val np = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 11f }
                val noteStr = if (slide.speakerNotes.isNotBlank()) "Speaker Notes: ${slide.speakerNotes}" else "Slide ${idx + 1}: ${slide.title}"
                val layout = StaticLayout.Builder.obtain(noteStr, 0, noteStr.length, np, pageWidth - 48).build()
                canvas.save()
                canvas.translate(24f, slideHeight + 16f)
                layout.draw(canvas)
                canvas.restore()
            }

            pdf.finishPage(page)
        }

        pdf.writeTo(output)
        pdf.close()
    }

    private fun parseColor(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)
}

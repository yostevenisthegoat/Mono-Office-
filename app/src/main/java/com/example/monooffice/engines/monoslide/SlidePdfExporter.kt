package com.example.monooffice.engines.monoslide

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.OutputStream

object SlidePdfExporter {

    fun exportDeckToPdf(
        deck: MonoPresentation,
        output: OutputStream,
        includeHidden: Boolean = false,
        includeNotes: Boolean = true
    ) {
        val slides = deck.slides.filter { includeHidden || !it.isHidden }.ifEmpty { deck.slides }
        val pdf = PdfDocument()
        val pageWidth = 842
        val pageHeight = if (includeNotes) 595 else 474
        val slideHeight = if (includeNotes) 440f else pageHeight.toFloat()

        val bgColor = parseColor(deck.theme.bgHex, Color.DKGRAY)
        val fgColor = parseColor(deck.theme.textHex, Color.WHITE)
        val accentColor = parseColor(deck.theme.accentHex, Color.CYAN)

        slides.forEachIndexed { idx, slide ->
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
            val page = pdf.startPage(info)
            val canvas = page.canvas

            val bgPaint = Paint().apply { color = bgColor; style = Paint.Style.FILL }
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), slideHeight, bgPaint)

            if (deck.master.headerBadge.isNotBlank()) {
                val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    textSize = 11f
                    isFakeBoldText = true
                }
                canvas.drawText(deck.master.headerBadge, 24f, 22f, hp)
            }

            slide.elements.forEach { elem ->
                val left = elem.xRatio * pageWidth
                val top = elem.yRatio * slideHeight
                val w = (elem.wRatio * pageWidth).coerceAtLeast(20f)
                val h = (elem.hRatio * slideHeight).coerceAtLeast(8f)
                val rect = RectF(left, top, left + w, top + h)

                when (elem.kind) {
                    SlideElementKind.IMAGE -> {
                        val path = elem.imagePath
                        if (!path.isNullOrBlank() && File(path).exists()) {
                            val bmp = BitmapFactory.decodeFile(path)
                            if (bmp != null) {
                                canvas.drawBitmap(bmp, null, rect, null)
                                bmp.recycle()
                            }
                        }
                    }
                    SlideElementKind.CIRCLE -> {
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = parseColor(elem.fillColorHex ?: deck.theme.accentHex, accentColor)
                            style = Paint.Style.FILL
                        }
                        canvas.drawOval(rect, p)
                    }
                    SlideElementKind.LINE -> {
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = parseColor(elem.fillColorHex ?: deck.theme.accentHex, accentColor)
                            strokeWidth = 4f
                        }
                        canvas.drawLine(left, top + h / 2f, left + w, top + h / 2f, p)
                    }
                    SlideElementKind.RECTANGLE, SlideElementKind.TEXT_BOX -> {
                        if (elem.fillColorHex != null) {
                            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = parseColor(elem.fillColorHex, accentColor)
                                style = Paint.Style.FILL
                            }
                            canvas.drawRoundRect(rect, 8f, 8f, p)
                        }
                        if (elem.text.isNotBlank()) {
                            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = parseColor(elem.textColorHex ?: deck.theme.textHex, fgColor)
                                textSize = elem.fontSizeSp.coerceIn(10f, 44f)
                                typeface = when {
                                    elem.bold && elem.italic -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
                                    elem.bold -> Typeface.DEFAULT_BOLD
                                    elem.italic -> Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                                    else -> Typeface.DEFAULT
                                }
                            }
                            val layout = StaticLayout.Builder
                                .obtain(elem.text, 0, elem.text.length, tp, w.toInt().coerceAtLeast(24))
                                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                                .build()
                            canvas.save()
                            canvas.translate(left + 6f, top + 6f)
                            layout.draw(canvas)
                            canvas.restore()
                        }
                    }
                }
            }

            // Master Footer & Slide Number
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgColor
                alpha = 165
                textSize = 10f
            }
            if (deck.master.footerText.isNotBlank()) {
                canvas.drawText(deck.master.footerText, 24f, slideHeight - 12f, fp)
            }
            if (deck.master.showSlideNumber) {
                canvas.drawText("${idx + 1} / ${slides.size}", pageWidth - 54f, slideHeight - 12f, fp)
            }

            // Optional Speaker Notes Strip below slide
            if (includeNotes) {
                val notesBg = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
                canvas.drawRect(0f, slideHeight, pageWidth.toFloat(), pageHeight.toFloat(), notesBg)
                val borderP = Paint().apply { color = Color.LTGRAY; strokeWidth = 1f }
                canvas.drawLine(0f, slideHeight, pageWidth.toFloat(), slideHeight, borderP)
                val np = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.DKGRAY
                    textSize = 11f
                }
                val noteStr = if (slide.speakerNotes.isNotBlank()) "Speaker Notes: ${slide.speakerNotes}" else "Slide ${idx + 1}: ${slide.title}"
                val layout = StaticLayout.Builder
                    .obtain(noteStr, 0, noteStr.length, np, pageWidth - 48)
                    .build()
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

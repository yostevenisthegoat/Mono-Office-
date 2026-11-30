package com.example.monooffice.features.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import org.json.JSONArray
import java.io.OutputStream
import java.util.UUID

data class PdfStampedSignature(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int,
    val name: String,
    val strokes: List<List<Offset>>,
    val xRatio: Float = 0.62f,
    val yRatio: Float = 0.78f,
    val widthRatio: Float = 0.28f,
    val heightRatio: Float = 0.12f
)

data class PdfFormTextBox(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int,
    val text: String,
    val xRatio: Float = 0.14f,
    val yRatio: Float = 0.22f,
    val fontSizeSp: Float = 14f
)

object PdfProEngine {

    fun encodeSignatureStrokes(strokes: List<List<Offset>>): String {
        val root = JSONArray()
        strokes.forEach { stroke ->
            val arr = JSONArray()
            stroke.forEach { pt ->
                val p = JSONArray()
                p.put(pt.x.toDouble())
                p.put(pt.y.toDouble())
                arr.put(p)
            }
            root.put(arr)
        }
        return root.toString()
    }

    fun decodeSignatureStrokes(json: String): List<List<Offset>> = runCatching {
        val root = JSONArray(json)
        buildList {
            for (i in 0 until root.length()) {
                val strokeArr = root.getJSONArray(i)
                val pts = buildList {
                    for (j in 0 until strokeArr.length()) {
                        val p = strokeArr.getJSONArray(j)
                        add(Offset(p.getDouble(0).toFloat(), p.getDouble(1).toFloat()))
                    }
                }
                if (pts.size >= 2) add(pts)
            }
        }
    }.getOrDefault(emptyList())

    fun mergePdfs(
        context: Context,
        sourceUris: List<Uri>,
        output: OutputStream
    ): Result<Int> = runCatching {
        require(sourceUris.isNotEmpty()) { "Select at least one PDF file to merge." }
        val doc = PdfDocument()
        var outPageNum = 1
        try {
            sourceUris.forEach { uri ->
                context.contentResolver.openFileDescriptor(uri, "r")?.use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                val w = page.width.coerceAtLeast(1)
                                val h = page.height.coerceAtLeast(1)
                                val scale = 2
                                val bmp = Bitmap.createBitmap(w * scale, h * scale, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                val info = PdfDocument.PageInfo.Builder(w, h, outPageNum++).create()
                                val outPage = doc.startPage(info)
                                outPage.canvas.drawBitmap(bmp, null, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
                                doc.finishPage(outPage)
                                bmp.recycle()
                            }
                        }
                    }
                } ?: error("Unable to open selected PDF.")
            }
            doc.writeTo(output)
            outPageNum - 1
        } finally {
            doc.close()
        }
    }

    fun exportTransformedPdf(
        context: Context,
        sourceUri: Uri,
        pageOrder: List<Int>,
        pageRotations: Map<Int, Float>,
        inkAnnotations: Map<Int, List<List<Offset>>>,
        stampedSignatures: List<PdfStampedSignature>,
        formTextOverlays: List<PdfFormTextBox>,
        output: OutputStream
    ): Result<Int> = runCatching {
        require(pageOrder.isNotEmpty()) { "At least one page must remain for export." }
        val doc = PdfDocument()
        var outPageNum = 1
        try {
            context.contentResolver.openFileDescriptor(sourceUri, "r")?.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    pageOrder.forEach { origIdx ->
                        if (origIdx !in 0 until renderer.pageCount) return@forEach
                        renderer.openPage(origIdx).use { page ->
                            val baseW = page.width.coerceAtLeast(1)
                            val baseH = page.height.coerceAtLeast(1)
                            val scale = 2
                            val bmp = Bitmap.createBitmap(baseW * scale, baseH * scale, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val rot = (((pageRotations[origIdx] ?: 0f) % 360f) + 360f) % 360f
                            val swapDims = rot == 90f || rot == 270f
                            val outW = if (swapDims) baseH else baseW
                            val outH = if (swapDims) baseW else baseH

                            val info = PdfDocument.PageInfo.Builder(outW, outH, outPageNum++).create()
                            val outPage = doc.startPage(info)
                            val canvas = outPage.canvas

                            canvas.save()
                            when (rot) {
                                90f -> {
                                    canvas.translate(outW.toFloat(), 0f)
                                    canvas.rotate(90f)
                                }
                                180f -> {
                                    canvas.translate(outW.toFloat(), outH.toFloat())
                                    canvas.rotate(180f)
                                }
                                270f -> {
                                    canvas.translate(0f, outH.toFloat())
                                    canvas.rotate(270f)
                                }
                            }
                            canvas.drawBitmap(bmp, null, Rect(0, 0, baseW, baseH), Paint(Paint.FILTER_BITMAP_FLAG))

                            // Draw ink highlighter strokes (in unrotated page space matching UI overlay)
                            drawInkAnnotations(canvas, baseW.toFloat(), baseH.toFloat(), inkAnnotations[origIdx].orEmpty())
                            canvas.restore()

                            // Draw stamped signatures & form overlays in visual page space
                            drawSignatures(
                                canvas = canvas,
                                pageW = outW.toFloat(),
                                pageH = outH.toFloat(),
                                sigs = stampedSignatures.filter { it.pageIndex == origIdx }
                            )
                            drawFormText(
                                canvas = canvas,
                                pageW = outW.toFloat(),
                                pageH = outH.toFloat(),
                                boxes = formTextOverlays.filter { it.pageIndex == origIdx }
                            )

                            doc.finishPage(outPage)
                            bmp.recycle()
                        }
                    }
                }
            } ?: error("Unable to read source PDF.")
            doc.writeTo(output)
            outPageNum - 1
        } finally {
            doc.close()
        }
    }

    private fun drawInkAnnotations(
        canvas: Canvas,
        width: Float,
        height: Float,
        strokes: List<List<Offset>>
    ) {
        if (strokes.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x66FACC15
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = (width * 0.022f).coerceAtLeast(8f)
        }
        strokes.forEach { pts ->
            if (pts.size >= 2) {
                val path = Path().apply {
                    moveTo(pts[0].x * width, pts[0].y * height)
                    for (i in 1 until pts.size) {
                        lineTo(pts[i].x * width, pts[i].y * height)
                    }
                }
                canvas.drawPath(path, paint)
            }
        }
    }

    private fun drawSignatures(
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        sigs: List<PdfStampedSignature>
    ) {
        if (sigs.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 36, 92)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = (pageW * 0.0045f).coerceAtLeast(1.8f)
        }
        sigs.forEach { sig ->
            val left = sig.xRatio * pageW
            val top = sig.yRatio * pageH
            val boxW = sig.widthRatio * pageW
            val boxH = sig.heightRatio * pageH
            sig.strokes.forEach { stroke ->
                if (stroke.size >= 2) {
                    val path = Path().apply {
                        moveTo(left + stroke[0].x * boxW, top + stroke[0].y * boxH)
                        for (i in 1 until stroke.size) {
                            lineTo(left + stroke[i].x * boxW, top + stroke[i].y * boxH)
                        }
                    }
                    canvas.drawPath(path, paint)
                }
            }
        }
    }

    private fun drawFormText(
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        boxes: List<PdfFormTextBox>
    ) {
        if (boxes.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 24, 38)
        }
        boxes.forEach { box ->
            paint.textSize = (box.fontSizeSp * (pageW / 595f)).coerceAtLeast(10f)
            val lines = box.text.split("\n")
            var y = box.yRatio * pageH + paint.textSize
            val x = box.xRatio * pageW
            lines.forEach { line ->
                canvas.drawText(line, x, y, paint)
                y += paint.textSize * 1.25f
            }
        }
    }
}

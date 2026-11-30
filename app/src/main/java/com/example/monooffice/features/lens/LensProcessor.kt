package com.example.monooffice.features.lens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import java.io.File
import java.io.OutputStream
import kotlin.math.min
import kotlin.math.roundToInt

enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    CRISP_DOC("Crisp Doc"),
    GRAYSCALE("Grayscale"),
    BW_THRESHOLD("B&W Scan")
}

data class ScannedPageItem(
    val id: String,
    val filePath: String,
    val filter: ScanFilter = ScanFilter.CRISP_DOC,
    val cropMarginPercent: Int = 0,
    val rotationDeg: Float = 0f
)

object LensProcessor {

    fun loadDecodedBitmap(filePath: String, maxDim: Int = 1400): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, opts)
        val w = opts.outWidth
        val h = opts.outHeight
        if (w <= 0 || h <= 0) return null
        var sample = 1
        while (w / sample > maxDim || h / sample > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = BitmapFactory.decodeFile(filePath, decodeOpts) ?: return null

        val exifOrientation = runCatching {
            ExifInterface(filePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val deg = when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        return if (deg != 0f) {
            val m = Matrix().apply { postRotate(deg) }
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            if (rotated != raw) raw.recycle()
            rotated
        } else raw
    }

    fun processPageBitmap(item: ScannedPageItem, previewMaxDim: Int = 1200): Bitmap? {
        var bmp = loadDecodedBitmap(item.filePath, previewMaxDim) ?: return null

        if (item.rotationDeg % 360f != 0f) {
            val m = Matrix().apply { postRotate(item.rotationDeg) }
            val rot = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (rot != bmp) bmp.recycle()
            bmp = rot
        }

        val margin = (item.cropMarginPercent.coerceIn(0, 22)) / 100f
        if (margin > 0f) {
            val left = (bmp.width * margin).roundToInt()
            val top = (bmp.height * margin).roundToInt()
            val cw = (bmp.width - 2 * left).coerceAtLeast(16)
            val ch = (bmp.height - 2 * top).coerceAtLeast(16)
            val cropped = Bitmap.createBitmap(bmp, left, top, cw, ch)
            if (cropped != bmp) bmp.recycle()
            bmp = cropped
        }

        if (item.filter == ScanFilter.ORIGINAL) return bmp

        val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = ColorMatrix()
        when (item.filter) {
            ScanFilter.ORIGINAL -> Unit
            ScanFilter.GRAYSCALE -> cm.setSaturation(0f)
            ScanFilter.CRISP_DOC -> {
                val contrast = 1.32f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 14f
                cm.set(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            ScanFilter.BW_THRESHOLD -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 2.6f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 35f
                val thresh = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(gray)
                cm.postConcat(thresh)
            }
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(bmp, 0f, 0f, paint)
        bmp.recycle()
        return out
    }

    fun exportScansToPdf(pages: List<ScannedPageItem>, output: OutputStream): Result<Int> = runCatching {
        require(pages.isNotEmpty()) { "Scan or pick at least one page first." }
        val doc = PdfDocument()
        try {
            val pageW = 595
            val pageH = 842
            pages.forEachIndexed { idx, item ->
                val processed = processPageBitmap(item, previewMaxDim = 1600)
                    ?: error("Missing image file for scan #${idx + 1}")
                val pdfPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create())
                val canvas = pdfPage.canvas
                canvas.drawColor(Color.WHITE)

                val margin = 24f
                val availW = pageW - 2 * margin
                val availH = pageH - 2 * margin
                val scale = min(availW / processed.width, availH / processed.height)
                val drawW = (processed.width * scale).roundToInt()
                val drawH = (processed.height * scale).roundToInt()
                val left = ((pageW - drawW) / 2f).roundToInt()
                val top = ((pageH - drawH) / 2f).roundToInt()

                canvas.drawBitmap(
                    processed,
                    null,
                    Rect(left, top, left + drawW, top + drawH),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
                processed.recycle()
                doc.finishPage(pdfPage)
            }
            doc.writeTo(output)
            pages.size
        } finally {
            doc.close()
        }
    }

    fun lensDir(context: Context): File = File(context.filesDir, "mono_lens").apply { mkdirs() }
}

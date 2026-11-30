package com.example.monooffice.features.clipchamp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import java.io.OutputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min

data class VideoClipSummary(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDeg: Int,
    val thumbnails: List<Bitmap>
)

object VideoTrimEngine {

    fun inspectVideo(context: Context, uri: Uri): Result<VideoClipSummary> = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0

            val count = 6
            val thumbs = buildList {
                if (durationMs > 0) {
                    for (i in 0 until count) {
                        val tUs = (durationMs * 1000L * i) / count
                        val raw = retriever.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        if (raw != null) {
                            val scaled = Bitmap.createScaledBitmap(raw, 220, 124, true)
                            if (scaled != raw) raw.recycle()
                            add(scaled)
                        }
                    }
                }
            }
            VideoClipSummary(durationMs, width, height, rot, thumbs)
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun trimMp4ToUri(
        context: Context,
        sourceUri: Uri,
        outputUri: Uri,
        startMs: Long,
        endMs: Long
    ): Result<Long> = runCatching {
        require(endMs > startMs) { "End time must be after start time." }
        val extractor = MediaExtractor()
        val pfdOut = context.contentResolver.openFileDescriptor(outputUri, "rw")
            ?: error("Unable to open destination MP4 file.")
        var muxer: MediaMuxer? = null

        try {
            val retriever = MediaMetadataRetriever()
            val rotDeg = runCatching {
                retriever.setDataSource(context, sourceUri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            }.getOrDefault(0)
            runCatching { retriever.release() }

            extractor.setDataSource(context, sourceUri, null)
            val trackCount = extractor.trackCount
            val outMuxer = MediaMuxer(pfdOut.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = outMuxer
            if (rotDeg != 0) outMuxer.setOrientationHint(rotDeg)

            val trackMap = mutableMapOf<Int, Int>()
            var maxBufferSize = 1024 * 1024

            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val dstIdx = outMuxer.addTrack(format)
                    trackMap[i] = dstIdx
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufferSize = max(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
            }
            require(trackMap.isNotEmpty()) { "No audio/video tracks found in selected file." }

            outMuxer.start()
            val startUs = startMs * 1000L
            val endUs = endMs * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            val buffer = ByteBuffer.allocate(maxBufferSize)
            val info = MediaCodec.BufferInfo()
            val baseSampleUsByTrack = mutableMapOf<Int, Long>()

            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) break

                val srcTrack = extractor.sampleTrackIndex
                val dstTrack = trackMap[srcTrack]
                if (dstTrack != null) {
                    val baseUs = baseSampleUsByTrack.getOrPut(srcTrack) { sampleTimeUs }
                    info.presentationTimeUs = (sampleTimeUs - baseUs).coerceAtLeast(0L)
                    @Suppress("DEPRECATION")
                    info.flags = extractor.sampleFlags
                    outMuxer.writeSampleData(dstTrack, buffer, info)
                }
                extractor.advance()
            }
            endMs - startMs
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { pfdOut.close() }
        }
    }

    fun exportStoryboardPdf(
        title: String,
        subtitle: String,
        accentHex: String,
        startMs: Long,
        endMs: Long,
        thumbnails: List<Bitmap>,
        output: OutputStream
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        try {
            val pageW = 595
            val pageH = 842
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            val c: Canvas = page.canvas
            c.drawColor(Color.WHITE)

            val accent = runCatching { Color.parseColor(accentHex) }.getOrDefault(Color.rgb(88, 101, 242))
            val bannerPaint = Paint().apply { color = accent }
            c.drawRect(36f, 36f, pageW - 36f, 126f, bannerPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20f
                isFakeBoldText = true
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(230, 255, 255, 255)
                textSize = 12f
            }
            c.drawText(title.ifBlank { "Mono Clipchamp Storyboard" }, 54f, 76f, titlePaint)
            c.drawText(subtitle.ifBlank { "Trim Range: ${startMs / 1000}s – ${endMs / 1000}s" }, 54f, 102f, subPaint)

            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(45, 52, 68)
                textSize = 12f
            }
            c.drawText("Selected Clip Window: ${startMs / 1000}s to ${endMs / 1000}s (${((endMs - startMs) / 1000).coerceAtLeast(1)}s)", 36f, 154f, metaPaint)

            var x = 36f
            var y = 176f
            val thumbW = 248f
            val thumbH = 140f
            thumbnails.forEachIndexed { idx, bmp ->
                c.drawBitmap(bmp, null, Rect(x.toInt(), y.toInt(), (x + thumbW).toInt(), (y + thumbH).toInt()), Paint(Paint.FILTER_BITMAP_FLAG))
                c.drawText("Frame #${idx + 1}", x, y + thumbH + 16f, metaPaint)
                if (idx % 2 == 0) {
                    x = 310f
                } else {
                    x = 36f
                    y += thumbH + 40f
                }
            }
            doc.finishPage(page)
            doc.writeTo(output)
        } finally {
            doc.close()
        }
    }
}

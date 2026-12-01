package com.example.monooffice.engines.monoslide

import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object SlideVideoExporter {

    fun exportDeckPngZip(deck: MonoPresentation, out: OutputStream) {
        val slides = deck.slides.filter { !it.isHidden }
            .ifEmpty { deck.slides }
            .ifEmpty { listOf(MonoSlide(title = "Blank Slide")) }
        ZipOutputStream(out).use { zos ->
            slides.forEachIndexed { idx, slide ->
                val bmp = SlidePdfExporter.renderSlideToBitmap(deck, slide, idx, slides.size, 1280, 720)
                zos.putNextEntry(ZipEntry("slide_${idx + 1}.png"))
                bmp.compress(Bitmap.CompressFormat.PNG, 95, zos)
                zos.closeEntry()
                bmp.recycle()
            }
        }
    }

    /**
     * Encodes each visible slide into a real H.264/AVC MP4 video file using Android MediaCodec + MediaMuxer.
     */
    fun exportDeckToMp4(deck: MonoPresentation, tempMp4File: File, secondsPerSlide: Int = 3) {
        val width = 640
        val height = 360
        val fps = 10
        val bitRate = 1_200_000
        val slides = deck.slides.filter { !it.isHidden }
            .ifEmpty { deck.slides }
            .ifEmpty { listOf(MonoSlide(title = "Blank Slide")) }

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val supportedColorFormat = chooseColorFormat(codec)
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, supportedColorFormat)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val muxer = MediaMuxer(tempMp4File.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var frameIndex = 0L
            val framesPerSlide = (secondsPerSlide.coerceIn(1, 10)) * fps

            fun drainEncoder(endOfStream: Boolean) {
                var idleSpinCount = 0
                while (true) {
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                            idleSpinCount++
                            if (idleSpinCount > 150) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = muxer.addTrack(codec.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            idleSpinCount = 0
                            val encoded = codec.getOutputBuffer(outIdx)
                            if (encoded != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            val usePlanar = supportedColorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
            slides.forEachIndexed { idx, slide ->
                val bmp = SlidePdfExporter.renderSlideToBitmap(deck, slide, idx, slides.size, width, height)
                val yuv = if (usePlanar) bitmapToI420(bmp, width, height) else bitmapToNv12(bmp, width, height)
                bmp.recycle()

                repeat(framesPerSlide) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        val bytesToCopy = minOf(yuv.size, inBuf?.capacity() ?: 0)
                        if (inBuf != null && bytesToCopy > 0) {
                            inBuf.clear()
                            inBuf.put(yuv, 0, bytesToCopy)
                        }
                        val ptsUs = (frameIndex * 1_000_000L) / fps
                        codec.queueInputBuffer(inIdx, 0, bytesToCopy, ptsUs, 0)
                        frameIndex++
                    }
                    drainEncoder(false)
                }
            }

            val eosIdx = codec.dequeueInputBuffer(10_000)
            if (eosIdx >= 0) {
                val ptsUs = (frameIndex * 1_000_000L) / fps
                codec.queueInputBuffer(eosIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drainEncoder(true)
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { if (muxerStarted) muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun chooseColorFormat(codec: MediaCodec): Int {
        val caps = runCatching {
            codec.codecInfo.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
        }.getOrNull() ?: return MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible

        val preferred = listOf(
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
        )
        return preferred.firstOrNull { it in caps.colorFormats }
            ?: MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
    }

    private fun bitmapToNv12(bmp: Bitmap, width: Int, height: Int): ByteArray {
        val argb = IntArray(width * height)
        bmp.getPixels(argb, 0, width, 0, 0, width, height)
        val yuv = ByteArray(width * height * 3 / 2)
        var yIdx = 0
        var uvIdx = width * height
        for (j in 0 until height) {
            for (i in 0 until width) {
                val c = argb[j * width + i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIdx++] = y.coerceIn(0, 255).toByte()
                if (j % 2 == 0 && i % 2 == 0 && uvIdx + 1 < yuv.size) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    yuv[uvIdx++] = u.coerceIn(0, 255).toByte()
                    yuv[uvIdx++] = v.coerceIn(0, 255).toByte()
                }
            }
        }
        return yuv
    }

    private fun bitmapToI420(bmp: Bitmap, width: Int, height: Int): ByteArray {
        val argb = IntArray(width * height)
        bmp.getPixels(argb, 0, width, 0, 0, width, height)
        val frameSize = width * height
        val yuv = ByteArray(frameSize * 3 / 2)
        var yIdx = 0
        var uIdx = frameSize
        var vIdx = frameSize + frameSize / 4
        for (j in 0 until height) {
            for (i in 0 until width) {
                val c = argb[j * width + i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIdx++] = y.coerceIn(0, 255).toByte()
                if (j % 2 == 0 && i % 2 == 0 && uIdx < frameSize + frameSize / 4 && vIdx < yuv.size) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    yuv[uIdx++] = u.coerceIn(0, 255).toByte()
                    yuv[vIdx++] = v.coerceIn(0, 255).toByte()
                }
            }
        }
        return yuv
    }
}

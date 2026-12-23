package com.nitinindore99.khilkhil.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import com.nitinindore99.khilkhil.audio.AudioFeatureExtractor
import com.nitinindore99.khilkhil.audio.CreatureSongPlayer
import com.nitinindore99.khilkhil.audio.LaughRecorder
import com.nitinindore99.khilkhil.model.CreatureDna
import com.nitinindore99.khilkhil.renderer.CreatureRenderer
import com.nitinindore99.khilkhil.renderer.EggRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Exports a 720x1280, ~8 s H.264/AAC MP4 using MediaCodec + MediaMuxer:
 * - 0.0 s - 2.2 s: Egg shaking + progressive crack
 * - 2.2 s - 3.0 s: Egg cracking open + confetti
 * - 3.0 s - 6.2 s: Creature bouncing + Laugh type + Name
 * - 6.2 s - 8.0 s: End card ("What does YOUR laugh look like?") with app name and QR
 *
 * Uses the exact same CreatureRenderer & EggRenderer Canvas drawing as the live UI.
 */
object VideoExporter {
    private const val WIDTH = 720
    private const val HEIGHT = 1280
    private const val FPS = 30
    private const val DURATION_SEC = 8
    private const val TOTAL_FRAMES = FPS * DURATION_SEC // 240 frames (~8.0 s)
    private const val FRAME_DURATION_US = 1_000_000L / FPS
    private const val AUDIO_SAMPLE_RATE = 44100

    private data class MuxerPacket(
        val isVideo: Boolean,
        val data: ByteArray,
        val info: MediaCodec.BufferInfo
    )

    suspend fun exportMp4(
        context: Context,
        dna: CreatureDna,
        laughWavFile: File?,
        includeRealVoice: Boolean,
        laughTypeLabel: String,
        endCardHeadline: String,
        appName: String,
        onProgress: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val outDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val outFile = File(outDir, "khilkhil_${dna.seed}.mp4")
        if (outFile.exists()) outFile.delete()

        val qrBitmap = QrCodec.generateQrBitmap(dna.toQrString(), 420)
        val audioPcm = buildAudioTrack44k(dna, laughWavFile, includeRealVoice)
        val frameEnergies = computePerFrameEnergy(audioPcm)

        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 2_200_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
            }
        }

        val audioFormat = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            AUDIO_SAMPLE_RATE,
            1
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        var videoTrackIdx = -1
        var audioTrackIdx = -1
        var muxerStarted = false
        val pendingPackets = mutableListOf<MuxerPacket>()
        var emittedVideoFrames = 0L

        fun maybeStartMuxer() {
            if (!muxerStarted && videoTrackIdx >= 0 && audioTrackIdx >= 0) {
                muxer.start()
                muxerStarted = true
                for (pkt in pendingPackets) {
                    val track = if (pkt.isVideo) videoTrackIdx else audioTrackIdx
                    muxer.writeSampleData(track, ByteBuffer.wrap(pkt.data), pkt.info)
                }
                pendingPackets.clear()
            }
        }

        fun writeOrBuffer(isVideo: Boolean, buf: ByteBuffer, info: MediaCodec.BufferInfo) {
            if (info.size <= 0 || (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) return
            val adjusted = MediaCodec.BufferInfo().apply {
                val pts = if (isVideo) {
                    (emittedVideoFrames++ * FRAME_DURATION_US)
                } else {
                    info.presentationTimeUs
                }
                set(0, info.size, pts, info.flags)
            }
            if (muxerStarted) {
                buf.position(info.offset)
                buf.limit(info.offset + info.size)
                muxer.writeSampleData(if (isVideo) videoTrackIdx else audioTrackIdx, buf, adjusted)
            } else {
                val copy = ByteArray(info.size)
                buf.position(info.offset)
                buf.get(copy)
                pendingPackets.add(MuxerPacket(isVideo, copy, adjusted))
            }
        }

        fun drainVideo(eos: Boolean) {
            if (eos) videoEncoder.signalEndOfInputStream()
            val info = MediaCodec.BufferInfo()
            while (true) {
                val idx = videoEncoder.dequeueOutputBuffer(info, if (eos) 10_000L else 0L)
                when {
                    idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) break
                    idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        videoTrackIdx = muxer.addTrack(videoEncoder.outputFormat)
                        maybeStartMuxer()
                    }
                    idx >= 0 -> {
                        val outBuf = videoEncoder.getOutputBuffer(idx)
                        if (outBuf != null) {
                            writeOrBuffer(true, outBuf, info)
                        }
                        videoEncoder.releaseOutputBuffer(idx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }
        }

        fun drainAudio(eos: Boolean) {
            val info = MediaCodec.BufferInfo()
            while (true) {
                val idx = audioEncoder.dequeueOutputBuffer(info, if (eos) 10_000L else 0L)
                when {
                    idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) break
                    idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        audioTrackIdx = muxer.addTrack(audioEncoder.outputFormat)
                        maybeStartMuxer()
                    }
                    idx >= 0 -> {
                        val outBuf = audioEncoder.getOutputBuffer(idx)
                        if (outBuf != null) {
                            writeOrBuffer(false, outBuf, info)
                        }
                        audioEncoder.releaseOutputBuffer(idx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }
        }

        var inputSurface: android.view.Surface? = null
        try {
            videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            audioEncoder.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            audioEncoder.start()

            // Feed all audio first / concurrently in chunks
            var audioOffset = 0
            val chunkSamples = 1024
            var audioInputDone = false
            var audioPtsSamples = 0L

            for (frame in 0 until TOTAL_FRAMES) {
                val canvas = inputSurface.lockCanvas(null)
                try {
                    drawVideoFrame(
                        canvas = canvas,
                        frameIndex = frame,
                        dna = dna,
                        energy = frameEnergies[frame],
                        qrBitmap = qrBitmap,
                        laughTypeLabel = laughTypeLabel,
                        endCardHeadline = endCardHeadline,
                        appName = appName
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainVideo(false)

                // Pump audio buffers alongside video frames
                var pumped = 0
                while (!audioInputDone && pumped < 4) {
                    val inIdx = audioEncoder.dequeueInputBuffer(2_000L)
                    if (inIdx < 0) break
                    val inBuf = audioEncoder.getInputBuffer(inIdx) ?: break
                    inBuf.clear()
                    if (audioOffset >= audioPcm.size) {
                        audioEncoder.queueInputBuffer(
                            inIdx, 0, 0,
                            (audioPtsSamples * 1_000_000L) / AUDIO_SAMPLE_RATE,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        audioInputDone = true
                    } else {
                        val toWrite = minOf(chunkSamples, audioPcm.size - audioOffset)
                        for (i in 0 until toWrite) {
                            val s = audioPcm[audioOffset + i].toInt()
                            inBuf.put((s and 0xFF).toByte())
                            inBuf.put(((s ushr 8) and 0xFF).toByte())
                        }
                        val ptsUs = (audioPtsSamples * 1_000_000L) / AUDIO_SAMPLE_RATE
                        audioEncoder.queueInputBuffer(inIdx, 0, toWrite * 2, ptsUs, 0)
                        audioOffset += toWrite
                        audioPtsSamples += toWrite
                    }
                    pumped++
                }
                drainAudio(false)
                onProgress((frame + 1).toFloat() / TOTAL_FRAMES)
            }

            // Finish remaining audio samples if any
            while (!audioInputDone) {
                val inIdx = audioEncoder.dequeueInputBuffer(10_000L)
                if (inIdx >= 0) {
                    val inBuf = audioEncoder.getInputBuffer(inIdx)
                    if (inBuf != null) {
                        inBuf.clear()
                        if (audioOffset >= audioPcm.size) {
                            audioEncoder.queueInputBuffer(
                                inIdx, 0, 0,
                                (audioPtsSamples * 1_000_000L) / AUDIO_SAMPLE_RATE,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            audioInputDone = true
                        } else {
                            val toWrite = minOf(chunkSamples, audioPcm.size - audioOffset)
                            for (i in 0 until toWrite) {
                                val s = audioPcm[audioOffset + i].toInt()
                                inBuf.put((s and 0xFF).toByte())
                                inBuf.put(((s ushr 8) and 0xFF).toByte())
                            }
                            val ptsUs = (audioPtsSamples * 1_000_000L) / AUDIO_SAMPLE_RATE
                            audioEncoder.queueInputBuffer(inIdx, 0, toWrite * 2, ptsUs, 0)
                            audioOffset += toWrite
                            audioPtsSamples += toWrite
                        }
                    }
                }
                drainAudio(false)
            }

            drainVideo(true)
            drainAudio(true)
        } finally {
            runCatching { inputSurface?.release() }
            runCatching { videoEncoder.stop() }
            runCatching { videoEncoder.release() }
            runCatching { audioEncoder.stop() }
            runCatching { audioEncoder.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }
        outFile
    }

    private fun drawVideoFrame(
        canvas: Canvas,
        frameIndex: Int,
        dna: CreatureDna,
        energy: Float,
        qrBitmap: Bitmap,
        laughTypeLabel: String,
        endCardHeadline: String,
        appName: String
    ) {
        val timeMs = (frameIndex * 1000L) / FPS
        val tSec = timeMs / 1000f
        val w = WIDTH.toFloat()
        val h = HEIGHT.toFloat()

        if (tSec >= 6.2f) {
            ShareHelper.drawVideoEndCard(
                canvas = canvas,
                width = w,
                height = h,
                dna = dna,
                qrBitmap = qrBitmap,
                headline = endCardHeadline,
                appName = appName,
                laughTypeLabel = laughTypeLabel
            )
            return
        }

        // Warm playful gradient backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                if (dna.isRare) Color.rgb(255, 244, 198) else Color.rgb(255, 244, 236),
                Color.rgb(255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val ink = Color.rgb(42, 32, 56)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Top watermark
        textPaint.textSize = 40f
        textPaint.color = Color.rgb(255, 122, 89)
        canvas.drawText(appName, w * 0.5f, 96f, textPaint)

        when {
            tSec < 2.2f -> {
                // Phase 1: Egg shaking with energy + crack building up
                val crack = ((tSec - 1.3f) / 0.9f).coerceIn(0f, 0.55f)
                EggRenderer.drawEgg(
                    canvas = canvas,
                    width = w,
                    height = h * 0.78f,
                    timeMs = timeMs,
                    energy = (energy * 1.1f).coerceIn(0.15f, 1f),
                    crackProgress = crack
                )
            }
            tSec < 3.0f -> {
                // Phase 2: Egg cracks open, creature peeks out!
                val crack = (0.55f + ((tSec - 2.2f) / 0.8f) * 0.45f).coerceIn(0.55f, 1f)
                canvas.save()
                val popScale = ((tSec - 2.2f) / 0.8f).coerceIn(0.2f, 1f)
                canvas.translate(w * 0.5f, h * 0.52f)
                canvas.scale(popScale, popScale)
                canvas.translate(-w * 0.5f, -h * 0.52f)
                CreatureRenderer.draw(canvas, w, h * 0.82f, dna, timeMs, energy)
                canvas.restore()

                EggRenderer.drawEgg(
                    canvas = canvas,
                    width = w,
                    height = h * 0.78f,
                    timeMs = timeMs,
                    energy = 0.85f,
                    crackProgress = crack
                )
            }
            else -> {
                // Phase 3: Creature bouncing + Laugh type + Name
                canvas.save()
                canvas.translate(0f, h * 0.06f)
                CreatureRenderer.draw(canvas, w, h * 0.65f, dna, timeMs, energy)
                canvas.restore()

                textPaint.color = ink
                textPaint.textSize = 64f
                canvas.drawText(dna.name, w * 0.5f, h * 0.77f, textPaint)

                // Pill badge for laugh type
                val pillRect = RectF(w * 0.16f, h * 0.80f, w * 0.84f, h * 0.865f)
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (dna.isRare) Color.rgb(255, 228, 128) else Color.rgb(255, 224, 212)
                }
                canvas.drawRoundRect(pillRect, 42f, 42f, pillPaint)

                textPaint.textSize = 36f
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("${dna.laughType.emoji} $laughTypeLabel", w * 0.5f, h * 0.843f, textPaint)
            }
        }
    }

    private fun buildAudioTrack44k(
        dna: CreatureDna,
        laughWavFile: File?,
        includeRealVoice: Boolean
    ): ShortArray {
        val totalSamples = AUDIO_SAMPLE_RATE * DURATION_SEC
        val out = ShortArray(totalSamples)
        val (songPcm, _) = CreatureSongPlayer.synthesizeSongPcm(dna, AUDIO_SAMPLE_RATE)

        val voice16k = if (includeRealVoice && laughWavFile != null && laughWavFile.exists()) {
            LaughRecorder.loadWavFromFile(laughWavFile)
        } else {
            ShortArray(0)
        }

        if (voice16k.isNotEmpty()) {
            // Resample 16 kHz -> 44.1 kHz for first 3.2 s
            val voiceEnd = minOf(totalSamples, (AUDIO_SAMPLE_RATE * 3.2f).toInt())
            for (i in 0 until voiceEnd) {
                val srcPos = (i.toFloat() * AudioFeatureExtractor.SAMPLE_RATE) / AUDIO_SAMPLE_RATE
                val idx0 = srcPos.toInt()
                if (idx0 < voice16k.size) {
                    val idx1 = minOf(idx0 + 1, voice16k.lastIndex)
                    val frac = srcPos - idx0
                    out[i] = (voice16k[idx0] * (1f - frac) + voice16k[idx1] * frac)
                        .toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            // Creature song from 3.0 s to 8.0 s
            val songStart = (AUDIO_SAMPLE_RATE * 3.0f).toInt()
            if (songPcm.isNotEmpty()) {
                for (i in songStart until totalSamples) {
                    val sIdx = (i - songStart) % songPcm.size
                    val mixed = out[i].toInt() + songPcm[sIdx].toInt()
                    out[i] = mixed.coerceIn(-32767, 32767).toShort()
                }
            }
        } else if (songPcm.isNotEmpty()) {
            // Creature song only across the clip
            for (i in 0 until totalSamples) {
                out[i] = songPcm[i % songPcm.size]
            }
        }
        return out
    }

    private fun computePerFrameEnergy(pcm: ShortArray): FloatArray {
        val samplesPerFrame = AUDIO_SAMPLE_RATE / FPS
        return FloatArray(TOTAL_FRAMES) { f ->
            val start = f * samplesPerFrame
            val end = minOf(pcm.size, start + samplesPerFrame)
            if (end <= start) 0.25f else {
                var sumSq = 0.0
                for (i in start until end) {
                    val v = pcm[i] / 32768.0
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / (end - start)).toFloat()
                (rms * 4.5f).coerceIn(0.15f, 1f)
            }
        }
    }
}

package com.example.domain.video

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.model.VideoScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min

private const val TAG = "OnDeviceMp4Renderer"

data class RenderedMp4Result(
    val mp4File: File,
    val fileSizeBytes: Long,
    val width: Int,
    val height: Int,
    val totalDurationSeconds: Int,
    val hasAudioTrack: Boolean,
    val audioNote: String
)

private data class WavPcmData(
    val sampleRate: Int,
    val channels: Int,
    val pcmBytes: ByteArray
)

object OnDeviceMp4Renderer {

    suspend fun renderVideoMp4(
        context: Context,
        projectId: String,
        aspectRatio: String,
        scenes: List<VideoScene>,
        onProgress: (String) -> Unit = {}
    ): Result<RenderedMp4Result> = withContext(Dispatchers.Default) {
        if (scenes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No scenes available to render."))
        }

        // Standard 16-pixel-aligned dimensions guaranteed to work on H.264 hardware/software encoders
        val (width, height) = when (aspectRatio) {
            "9:16" -> 720 to 1280
            "1:1" -> 720 to 720
            else -> 1280 to 720
        }
        val fps = 15
        val bitRate = 2_400_000

        val outDir = File(context.filesDir, "rc_studio/$projectId").apply { mkdirs() }
        val outputFile = File(outDir, "rc_final_${System.currentTimeMillis()}.mp4")
        if (outputFile.exists()) outputFile.delete()

        // Concatenate any synthesized WAV audio clips into a single continuous PCM stream
        val combinedWav = combineSceneWavAudio(scenes)

        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            // Try configuring AAC audio encoder if real TTS WAV narration exists
            var audioNote = "No narration WAV clips were available; rendered video-only MP4."
            var useAudio = false
            if (combinedWav != null && combinedWav.pcmBytes.isNotEmpty()) {
                runCatching {
                    val audioFormat = MediaFormat.createAudioFormat(
                        MediaFormat.MIMETYPE_AUDIO_AAC,
                        combinedWav.sampleRate,
                        combinedWav.channels
                    ).apply {
                        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                        setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
                        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
                    }
                    val aEnc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                    aEnc.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    aEnc.start()
                    audioEncoder = aEnc
                    useAudio = true
                    audioNote = "AAC audio narration muxed (${combinedWav.sampleRate}Hz, ${combinedWav.channels}ch)."
                }.onFailure { err ->
                    Log.w(TAG, "AAC encoder setup failed; continuing with video-only H.264 MP4", err)
                    audioEncoder?.release()
                    audioEncoder = null
                    useAudio = false
                    audioNote = "Device AAC encoder rejected WAV parameters (${err.localizedMessage}); rendered video-only MP4."
                }
            }

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            var videoTrackIndex = -1
            var audioTrackIndex = -1
            val pendingVideoSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
            val pendingAudioSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()

            fun tryStartMuxer() {
                if (muxerStarted) return
                val videoReady = videoTrackIndex >= 0
                val audioReady = !useAudio || audioTrackIndex >= 0
                if (videoReady && audioReady) {
                    muxer.start()
                    muxerStarted = true
                    pendingVideoSamples.forEach { (bytes, info) ->
                        muxer.writeSampleData(videoTrackIndex, ByteBuffer.wrap(bytes), info)
                    }
                    pendingVideoSamples.clear()
                    if (useAudio) {
                        pendingAudioSamples.forEach { (bytes, info) ->
                            muxer.writeSampleData(audioTrackIndex, ByteBuffer.wrap(bytes), info)
                        }
                        pendingAudioSamples.clear()
                    }
                }
            }

            val frameDurationUs = 1_000_000L / fps
            var outputVideoFrameIndex = 0L
            val videoBufferInfo = MediaCodec.BufferInfo()
            fun drainVideo(endOfStream: Boolean) {
                if (endOfStream) {
                    videoEncoder.signalEndOfInputStream()
                }
                var emptyPolls = 0
                while (true) {
                    val outIndex = videoEncoder.dequeueOutputBuffer(videoBufferInfo, 10_000L)
                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                            emptyPolls++
                            if (emptyPolls > 150) break
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (videoTrackIndex < 0) {
                                videoTrackIndex = muxer.addTrack(videoEncoder.outputFormat)
                                tryStartMuxer()
                            }
                        }
                        outIndex >= 0 -> {
                            emptyPolls = 0
                            val encodedBuf = videoEncoder.getOutputBuffer(outIndex)
                            if (encodedBuf != null && (videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && videoBufferInfo.size > 0) {
                                // Stamp deterministic 15fps presentation time so surface encoding speed never compresses playback duration
                                val deterministicPtsUs = outputVideoFrameIndex * frameDurationUs
                                outputVideoFrameIndex++
                                videoBufferInfo.presentationTimeUs = deterministicPtsUs

                                encodedBuf.position(videoBufferInfo.offset)
                                encodedBuf.limit(videoBufferInfo.offset + videoBufferInfo.size)
                                if (muxerStarted) {
                                    muxer.writeSampleData(videoTrackIndex, encodedBuf, videoBufferInfo)
                                } else {
                                    val copy = ByteArray(videoBufferInfo.size)
                                    encodedBuf.get(copy)
                                    val infoCopy = MediaCodec.BufferInfo().apply {
                                        set(0, copy.size, deterministicPtsUs, videoBufferInfo.flags)
                                    }
                                    pendingVideoSamples.add(copy to infoCopy)
                                }
                            }
                            videoEncoder.releaseOutputBuffer(outIndex, false)
                            if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            // Encode video frames scene by scene
            var frameIndex = 0L
            var totalSeconds = 0
            scenes.forEachIndexed { idx, scene ->
                ensureActive()
                onProgress("Rendering scene ${idx + 1}/${scenes.size} (${width}x${height} H.264)...")
                val sceneDurationSec = scene.durationSeconds.coerceIn(3, 12)
                totalSeconds += sceneDurationSec
                val totalFrames = sceneDurationSec * fps
                val bitmap = scene.localImagePath.takeIf { it.isNotBlank() }?.let { path ->
                    val f = File(path)
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                }

                try {
                    for (f in 0 until totalFrames) {
                        ensureActive()
                        val progress = f.toFloat() / max(1, totalFrames - 1).toFloat()
                        val canvas = inputSurface.lockCanvas(null)
                        try {
                            drawSceneFrame(
                                canvas = canvas,
                                width = width,
                                height = height,
                                sceneBitmap = bitmap,
                                subtitle = scene.subtitle.ifBlank { scene.narration },
                                sceneBadge = "SCENE ${scene.sceneNumber}/${scenes.size}",
                                kenBurnsProgress = progress
                            )
                        } finally {
                            inputSurface.unlockCanvasAndPost(canvas)
                        }
                        frameIndex++
                        drainVideo(endOfStream = false)
                    }
                } finally {
                    bitmap?.recycle()
                }
            }

            drainVideo(endOfStream = true)

            // Encode AAC audio stream if enabled
            val aEnc = audioEncoder
            if (useAudio && aEnc != null && combinedWav != null) {
                onProgress("Muxing AAC narration audio track...")
                val pcm = combinedWav.pcmBytes
                val bytesPerSecond = combinedWav.sampleRate * combinedWav.channels * 2
                var offset = 0
                var audioInputDone = false
                var audioOutputDone = false
                val audioBufferInfo = MediaCodec.BufferInfo()

                var audioEmptyPolls = 0
                while (!audioOutputDone) {
                    ensureActive()
                    if (!audioInputDone) {
                        val inIdx = aEnc.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = aEnc.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                inBuf.clear()
                                val remaining = pcm.size - offset
                                if (remaining <= 0) {
                                    val ptsUs = (offset.toLong() * 1_000_000L) / max(1, bytesPerSecond)
                                    aEnc.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    audioInputDone = true
                                } else {
                                    val chunkSize = min(remaining, inBuf.capacity())
                                    inBuf.put(pcm, offset, chunkSize)
                                    val ptsUs = (offset.toLong() * 1_000_000L) / max(1, bytesPerSecond)
                                    aEnc.queueInputBuffer(inIdx, 0, chunkSize, ptsUs, 0)
                                    offset += chunkSize
                                }
                            }
                        }
                    }

                    val outIdx = aEnc.dequeueOutputBuffer(audioBufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (audioInputDone) {
                                audioEmptyPolls++
                                if (audioEmptyPolls > 150) audioOutputDone = true
                            }
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (audioTrackIndex < 0) {
                                audioTrackIndex = muxer.addTrack(aEnc.outputFormat)
                                tryStartMuxer()
                            }
                        }
                        outIdx >= 0 -> {
                            audioEmptyPolls = 0
                            val outBuf = aEnc.getOutputBuffer(outIdx)
                            if (outBuf != null && (audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && audioBufferInfo.size > 0) {
                                outBuf.position(audioBufferInfo.offset)
                                outBuf.limit(audioBufferInfo.offset + audioBufferInfo.size)
                                if (muxerStarted) {
                                    muxer.writeSampleData(audioTrackIndex, outBuf, audioBufferInfo)
                                } else {
                                    val copy = ByteArray(audioBufferInfo.size)
                                    outBuf.get(copy)
                                    val infoCopy = MediaCodec.BufferInfo().apply {
                                        set(0, copy.size, audioBufferInfo.presentationTimeUs, audioBufferInfo.flags)
                                    }
                                    pendingAudioSamples.add(copy to infoCopy)
                                }
                            }
                            aEnc.releaseOutputBuffer(outIdx, false)
                            if ((audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                audioOutputDone = true
                            }
                        }
                    }
                }
            }

            if (!muxerStarted && videoTrackIndex >= 0) {
                // Edge fallback if audio track never emitted format changed
                useAudio = false
                audioNote = "Audio track did not initialize; exported H.264 video MP4."
                muxer.start()
                muxerStarted = true
                pendingVideoSamples.forEach { (bytes, info) ->
                    muxer.writeSampleData(videoTrackIndex, ByteBuffer.wrap(bytes), info)
                }
            }

            if (muxerStarted) {
                muxer.stop()
            }

            if (!outputFile.exists() || outputFile.length() <= 1024L) {
                return@withContext Result.failure(IllegalStateException("Rendered MP4 file is empty or invalid."))
            }

            Result.success(
                RenderedMp4Result(
                    mp4File = outputFile,
                    fileSizeBytes = outputFile.length(),
                    width = width,
                    height = height,
                    totalDurationSeconds = totalSeconds,
                    hasAudioTrack = useAudio,
                    audioNote = audioNote
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "MP4 render failed", e)
            Result.failure(e)
        } finally {
            runCatching { videoEncoder?.stop() }
            runCatching { videoEncoder?.release() }
            runCatching { audioEncoder?.stop() }
            runCatching { audioEncoder?.release() }
            runCatching { muxer?.release() }
        }
    }

    private fun drawSceneFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        sceneBitmap: Bitmap?,
        subtitle: String,
        sceneBadge: String,
        kenBurnsProgress: Float
    ) {
        canvas.drawColor(Color.parseColor("#040914"))

        if (sceneBitmap != null && !sceneBitmap.isRecycled) {
            // Subtle Ken Burns zoom from 1.00x to 1.07x centered on the scene bitmap
            val zoom = 1.0f + (0.07f * kenBurnsProgress)
            val srcRatio = sceneBitmap.width.toFloat() / max(1, sceneBitmap.height).toFloat()
            val dstRatio = width.toFloat() / max(1, height).toFloat()

            val baseW: Float
            val baseH: Float
            if (srcRatio > dstRatio) {
                baseH = height * zoom
                baseW = baseH * srcRatio
            } else {
                baseW = width * zoom
                baseH = baseW / srcRatio
            }
            val left = (width - baseW) / 2f
            val top = (height - baseH) / 2f
            val dstRect = RectF(left, top, left + baseW, top + baseH)
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(sceneBitmap, null, dstRect, imgPaint)
        } else {
            // Clean dark studio backdrop if image generation failed for this scene
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    Color.parseColor("#061428"),
                    Color.parseColor("#020610"),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        }

        // Bottom readability vignette gradient
        val gradientPaint = Paint().apply {
            shader = LinearGradient(
                0f, height * 0.62f, 0f, height.toFloat(),
                Color.TRANSPARENT,
                Color.argb(225, 2, 6, 16),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, height * 0.62f, width.toFloat(), height.toFloat(), gradientPaint)

        // Subtle top-left scene telemetry pill
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00D8FF")
            textSize = (min(width, height) * 0.032f).coerceIn(18f, 28f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val badgeBounds = Rect()
        badgeTextPaint.getTextBounds(sceneBadge, 0, sceneBadge.length, badgeBounds)
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 4, 15, 32)
        }
        val padH = 22f
        val padV = 12f
        val badgeRect = RectF(
            28f,
            28f,
            28f + badgeBounds.width() + padH * 2,
            28f + badgeBounds.height() + padV * 2
        )
        canvas.drawRoundRect(badgeRect, 14f, 14f, badgeBgPaint)
        canvas.drawText(sceneBadge, badgeRect.left + padH, badgeRect.bottom - padV - 2f, badgeTextPaint)

        // Burned-in wrapped subtitle caption pill at the bottom
        val cleanSub = subtitle.replace("\n", " ").trim().take(150)
        if (cleanSub.isNotEmpty()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (min(width, height) * 0.046f).coerceIn(24f, 40f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                setShadowLayer(4f, 0f, 2f, Color.BLACK)
            }
            val maxLineWidth = width * 0.84f
            val lines = wrapText(cleanSub, subPaint, maxLineWidth).take(3)
            val lineHeight = subPaint.textSize * 1.28f
            val boxHeight = lines.size * lineHeight + 28f
            val boxBottom = height - (height * 0.06f)
            val boxTop = boxBottom - boxHeight

            val subBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(180, 4, 10, 22)
            }
            val subBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(120, 0, 216, 255)
            }
            val boxRect = RectF(width * 0.05f, boxTop, width * 0.95f, boxBottom)
            canvas.drawRoundRect(boxRect, 18f, 18f, subBoxPaint)
            canvas.drawRoundRect(boxRect, 18f, 18f, subBorderPaint)

            var y = boxTop + 14f + subPaint.textSize
            lines.forEach { line ->
                canvas.drawText(line, width / 2f, y, subPaint)
                y += lineHeight
            }
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    private fun combineSceneWavAudio(scenes: List<VideoScene>): WavPcmData? {
        val parsedPerScene = scenes.map { scene ->
            val path = scene.localAudioPath.takeIf { it.isNotBlank() } ?: return@map null
            val f = File(path)
            if (!f.exists() || f.length() <= 44L) null else readWavPcm(f)
        }
        val reference = parsedPerScene.firstOrNull { it != null } ?: return null
        val targetSampleRate = reference.sampleRate
        val targetChannels = reference.channels
        val frameAlign = targetChannels * 2 // 16-bit PCM per channel
        val bytesPerSecond = targetSampleRate * frameAlign
        val out = ByteArrayOutputStream()

        scenes.forEachIndexed { idx, scene ->
            val sceneDurationSec = scene.durationSeconds.coerceIn(3, 12)
            val expectedBytes = sceneDurationSec * bytesPerSecond
            val parsed = parsedPerScene[idx]
            if (parsed != null && parsed.sampleRate == targetSampleRate && parsed.channels == targetChannels) {
                val alignedLen = (min(parsed.pcmBytes.size, expectedBytes) / frameAlign) * frameAlign
                if (alignedLen > 0) {
                    out.write(parsed.pcmBytes, 0, alignedLen)
                }
                val padBytes = expectedBytes - alignedLen
                if (padBytes > 0) {
                    out.write(ByteArray(padBytes))
                }
            } else {
                // Insert silence matching this scene's duration so subsequent scenes remain A/V synchronized
                out.write(ByteArray(expectedBytes))
            }
        }

        val bytes = out.toByteArray()
        return if (bytes.isEmpty()) null else WavPcmData(targetSampleRate, targetChannels, bytes)
    }

    private fun readWavPcm(file: File): WavPcmData? {
        return try {
            val raw = file.readBytes()
            if (raw.size < 44) return null
            val channels = (raw[22].toInt() and 0xFF) or ((raw[23].toInt() and 0xFF) shl 8)
            val sampleRate = (raw[24].toInt() and 0xFF) or
                ((raw[25].toInt() and 0xFF) shl 8) or
                ((raw[26].toInt() and 0xFF) shl 16) or
                ((raw[27].toInt() and 0xFF) shl 24)
            if (sampleRate !in 8000..48000 || channels !in 1..2) return null

            // Locate 'data' sub-chunk cleanly
            var pos = 12
            while (pos + 8 <= raw.size) {
                val id = String(raw, pos, 4, Charsets.US_ASCII)
                val chunkSize = (raw[pos + 4].toInt() and 0xFF) or
                    ((raw[pos + 5].toInt() and 0xFF) shl 8) or
                    ((raw[pos + 6].toInt() and 0xFF) shl 16) or
                    ((raw[pos + 7].toInt() and 0xFF) shl 24)
                if (id == "data") {
                    val start = pos + 8
                    val end = min(raw.size, start + chunkSize.coerceAtLeast(0))
                    if (end > start) {
                        return WavPcmData(sampleRate, channels, raw.copyOfRange(start, end))
                    }
                    return null
                }
                pos += 8 + max(0, chunkSize)
            }
            // Fallback to offset 44
            WavPcmData(sampleRate, channels, raw.copyOfRange(44, raw.size))
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveVideoToMediaStore(
        context: Context,
        mp4File: File,
        title: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!mp4File.exists() || mp4File.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("Video file not found on device."))
        }
        try {
            val safeName = title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40).ifBlank { "RC_Video" }
            val displayName = "${safeName}_${System.currentTimeMillis()}.mp4"
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/RC Studio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Unable to create MediaStore video entry."))

            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(mp4File).use { input ->
                    input.copyTo(out)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open MediaStore output stream."))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            }
            Result.success(uri.toString())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareVideoFile(context: Context, mp4File: File, title: String): Boolean {
        if (!mp4File.exists()) return false
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", mp4File)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share $title").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openVideoInPlayer(context: Context, mp4File: File): Boolean {
        if (!mp4File.exists()) return false
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", mp4File)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "video/mp4")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}

package com.example.media

import android.content.Context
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
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import com.example.data.model.ContentLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.min
import kotlin.math.sin

data class RenderedVideoResult(
    val videoFile: File,
    val durationSec: Long,
    val width: Int,
    val height: Int,
    val mimeType: String = "video/mp4"
)

class VideoProductionEngine(context: Context) {

    private val appContext = context.applicationContext
    private val mediaDir = File(appContext.filesDir, "shivam_media").apply { mkdirs() }

    suspend fun saveThumbnailBitmap(projectId: String, bitmap: Bitmap): File = withContext(Dispatchers.IO) {
        val outFile = File(mediaDir, "${projectId}_thumb.jpg")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        outFile
    }

    suspend fun synthesizeNarrationWav(
        projectId: String,
        scriptText: String,
        language: ContentLanguage,
        voiceGender: String,
        voiceSpeed: Double
    ): Result<File> = withContext(Dispatchers.Main) {
        val outFile = File(mediaDir, "${projectId}_narration.wav")
        var tts: TextToSpeech? = null
        try {
            val resultFile = suspendCancellableCoroutine<File> { cont ->
                val utteranceId = "utt_${UUID.randomUUID()}"
                tts = TextToSpeech(appContext) { status ->
                    if (status != TextToSpeech.SUCCESS) {
                        if (cont.isActive) {
                            cont.resumeWithException(
                                IllegalStateException("Android TextToSpeech engine unavailable (status=$status)")
                            )
                        }
                        return@TextToSpeech
                    }
                    val engine = tts ?: return@TextToSpeech
                    val targetLocale = when (language) {
                        ContentLanguage.HI -> Locale.forLanguageTag("hi-IN")
                        ContentLanguage.HINGLISH -> Locale.forLanguageTag("en-IN")
                        ContentLanguage.EN -> Locale.US
                    }
                    val langResult = engine.setLanguage(targetLocale)
                    if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale.US)
                    }
                    val pitch = if (voiceGender.equals("MALE", ignoreCase = true)) 0.86f else 1.10f
                    engine.setPitch(pitch)
                    engine.setSpeechRate(voiceSpeed.toFloat().coerceIn(0.6f, 1.8f))

                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {}
                        override fun onDone(id: String?) {
                            if (id == utteranceId && cont.isActive) {
                                cont.resume(outFile)
                            }
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) {
                            if (id == utteranceId && cont.isActive) {
                                cont.resumeWithException(IllegalStateException("TTS synthesis failed for $id"))
                            }
                        }
                        override fun onError(id: String?, errorCode: Int) {
                            if (id == utteranceId && cont.isActive) {
                                cont.resumeWithException(
                                    IllegalStateException("TTS synthesis failed (errorCode=$errorCode)")
                                )
                            }
                        }
                    })

                    val synthStatus = engine.synthesizeToFile(
                        scriptText.take(3500),
                        Bundle(),
                        outFile,
                        utteranceId
                    )
                    if (synthStatus != TextToSpeech.SUCCESS && cont.isActive) {
                        cont.resumeWithException(
                            IllegalStateException("TextToSpeech synthesizeToFile rejected (code=$synthStatus)")
                        )
                    }
                }
                cont.invokeOnCancellation {
                    try {
                        tts.stop()
                        tts.shutdown()
                    } catch (_: Exception) { }
                }
            }
            Result.success(resultFile)
        } catch (e: Exception) {
            Log.e(TAG, "Narration synthesis failed", e)
            Result.failure(e)
        } finally {
            try {
                tts?.shutdown()
            } catch (_: Exception) { }
        }
    }

    /**
     * Renders a real H.264/AVC MP4 video on-device using Android MediaCodec + MediaMuxer + Canvas Surface.
     * Supports 9:16 (720x1280) for Shorts/Reels and 16:9 (1280x720) for YouTube Standard Video.
     */
    suspend fun renderMp4Video(
        projectId: String,
        title: String,
        hook: String,
        scriptBody: String,
        aspectRatio: String,
        thumbnailPath: String?,
        targetDurationSec: Int,
        syntheticDisclosed: Boolean,
        onProgress: (Float) -> Unit = {}
    ): Result<RenderedVideoResult> = withContext(Dispatchers.Default) {
        val outFile = File(mediaDir, "${projectId}_render.mp4")
        val primaryWidth = if (aspectRatio == "16:9") 1280 else 720
        val primaryHeight = if (aspectRatio == "16:9") 720 else 1280
        val fallbackWidth = if (aspectRatio == "16:9") 848 else 480
        val fallbackHeight = if (aspectRatio == "16:9") 480 else 848

        val fps = 15
        val durationSec = targetDurationSec.coerceIn(8, 30)
        val thumbBitmap: Bitmap? = thumbnailPath?.let { path ->
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
        }
        val captionLines = buildCaptionSegments(hook, scriptBody)

        try {
            val primaryAttempt = runCatching {
                encodeVideoAttempt(
                    outFile = outFile,
                    width = primaryWidth,
                    height = primaryHeight,
                    fps = fps,
                    durationSec = durationSec,
                    title = title,
                    captionLines = captionLines,
                    thumbBitmap = thumbBitmap,
                    syntheticDisclosed = syntheticDisclosed,
                    onProgress = onProgress
                )
            }
            if (primaryAttempt.isSuccess) {
                return@withContext Result.success(primaryAttempt.getOrThrow())
            }

            Log.w(TAG, "Primary MP4 encode ($primaryWidth x $primaryHeight) failed, retrying safe baseline", primaryAttempt.exceptionOrNull())
            val fallbackAttempt = encodeVideoAttempt(
                outFile = outFile,
                width = fallbackWidth,
                height = fallbackHeight,
                fps = fps,
                durationSec = durationSec,
                title = title,
                captionLines = captionLines,
                thumbBitmap = thumbBitmap,
                syntheticDisclosed = syntheticDisclosed,
                onProgress = onProgress
            )
            Result.success(fallbackAttempt)
        } catch (e: Exception) {
            Log.e(TAG, "MP4 rendering failed", e)
            if (outFile.exists() && outFile.length() == 0L) outFile.delete()
            Result.failure(e)
        } finally {
            thumbBitmap?.recycle()
        }
    }

    private fun encodeVideoAttempt(
        outFile: File,
        width: Int,
        height: Int,
        fps: Int,
        durationSec: Int,
        title: String,
        captionLines: List<String>,
        thumbBitmap: Bitmap?,
        syntheticDisclosed: Boolean,
        onProgress: (Float) -> Unit
    ): RenderedVideoResult {
        if (outFile.exists()) outFile.delete()

        val totalFrames = durationSec * fps
        val frameDurationUs = 1_000_000L / fps
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var samplesWritten = 0
        var lastPtsUs = -frameDurationUs

        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, if (width > 900 || height > 900) 2_200_000 else 1_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(190, 10, 16, 34)
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = Color.rgb(0, 240, 255)
            }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = if (width > height) 40f else 42f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(241, 245, 249)
                textSize = if (width > height) 30f else 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(0, 240, 255)
                textSize = 22f
                typeface = Typeface.MONOSPACE
            }

            fun drainEncoder(endOfStream: Boolean) {
                val activeEncoder = encoder ?: return
                val activeMuxer = muxer ?: return
                if (endOfStream) {
                    activeEncoder.signalEndOfInputStream()
                }
                var eosTryAgainCount = 0
                while (true) {
                    val outStatus = activeEncoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outStatus == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                            eosTryAgainCount++
                            if (eosTryAgainCount > 150) {
                                Log.w(TAG, "Timed out waiting for MediaCodec EOS")
                                break
                            }
                        }
                        outStatus == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = activeMuxer.addTrack(activeEncoder.outputFormat)
                                activeMuxer.start()
                                muxerStarted = true
                            }
                        }
                        outStatus >= 0 -> {
                            val encodedData = activeEncoder.getOutputBuffer(outStatus)
                            if (encodedData != null && bufferInfo.size > 0 && muxerStarted &&
                                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                if (bufferInfo.presentationTimeUs <= lastPtsUs) {
                                    bufferInfo.presentationTimeUs = lastPtsUs + frameDurationUs
                                }
                                lastPtsUs = bufferInfo.presentationTimeUs
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                activeMuxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                                samplesWritten++
                            }
                            activeEncoder.releaseOutputBuffer(outStatus, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            for (frameIdx in 0 until totalFrames) {
                val progress = frameIdx.toFloat() / totalFrames.toFloat()
                val canvas: Canvas = inputSurface.lockCanvas(null)
                try {
                    drawVideoFrame(
                        canvas = canvas,
                        width = width,
                        height = height,
                        frameIdx = frameIdx,
                        progress = progress,
                        title = title,
                        captionLines = captionLines,
                        thumbBitmap = thumbBitmap,
                        syntheticDisclosed = syntheticDisclosed,
                        bgPaint = bgPaint,
                        accentPaint = accentPaint,
                        cardPaint = cardPaint,
                        borderPaint = borderPaint,
                        titlePaint = titlePaint,
                        captionPaint = captionPaint,
                        badgePaint = badgePaint
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainEncoder(false)
                if (frameIdx % 10 == 0) {
                    onProgress(progress)
                }
            }
            drainEncoder(true)
            onProgress(1f)

            if (!muxerStarted || samplesWritten == 0) {
                error("No video frames were muxed into MP4 container")
            }

            return RenderedVideoResult(
                videoFile = outFile,
                durationSec = durationSec.toLong(),
                width = width,
                height = height
            )
        } finally {
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            if (muxerStarted && samplesWritten > 0) {
                try { muxer?.stop() } catch (_: Exception) {}
            }
            try { muxer?.release() } catch (_: Exception) {}
            if (!muxerStarted || samplesWritten == 0) {
                if (outFile.exists()) outFile.delete()
            }
        }
    }

    private fun drawVideoFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        frameIdx: Int,
        progress: Float,
        title: String,
        captionLines: List<String>,
        thumbBitmap: Bitmap?,
        syntheticDisclosed: Boolean,
        bgPaint: Paint,
        accentPaint: Paint,
        cardPaint: Paint,
        borderPaint: Paint,
        titlePaint: TextPaint,
        captionPaint: TextPaint,
        badgePaint: TextPaint
    ) {
        bgPaint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(Color.rgb(5, 8, 17), Color.rgb(12, 20, 46), Color.rgb(21, 14, 48)),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle animated neon waveform bars
        accentPaint.color = Color.argb(65, 0, 240, 255)
        val barCount = 24
        val barW = width.toFloat() / barCount
        for (i in 0 until barCount) {
            val amp = (sin(frameIdx * 0.14 + i * 0.55) * 0.5 + 0.5).toFloat()
            val barH = 30f + amp * 110f
            canvas.drawRect(i * barW + 4f, height - barH - 28f, (i + 1) * barW - 4f, height - 28f, accentPaint)
        }

        val pad = width * 0.055f
        val artTop = height * 0.12f
        val artHeight = height * 0.34f
        val artRect = RectF(pad, artTop, width - pad, artTop + artHeight)

        if (thumbBitmap != null && !thumbBitmap.isRecycled) {
            canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(artRect, 24f, 24f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            val srcRect = Rect(0, 0, thumbBitmap.width, thumbBitmap.height)
            canvas.drawBitmap(thumbBitmap, srcRect, artRect, null)
            canvas.restore()
            canvas.drawRoundRect(artRect, 24f, 24f, borderPaint)
        } else {
            canvas.drawRoundRect(artRect, 24f, 24f, cardPaint)
            canvas.drawRoundRect(artRect, 24f, 24f, borderPaint)
        }

        // Top Header Badge
        val badgeText = if (syntheticDisclosed) "SHIVAM AI • AI-ASSISTED MEDIA" else "SHIVAM AI • STUDIO"
        canvas.drawText(badgeText, pad, height * 0.07f, badgePaint)

        // Title block
        val titleTop = artRect.bottom + height * 0.03f
        val titleWidth = (width - pad * 2).toInt().coerceAtLeast(100)
        val titleLayout = StaticLayout.Builder.obtain(
            title, 0, min(title.length, 90), titlePaint, titleWidth
        ).setMaxLines(2).build()
        canvas.save()
        canvas.translate(pad, titleTop)
        titleLayout.draw(canvas)
        canvas.restore()

        // Active kinetic subtitle segment
        val segIndex = ((progress * captionLines.size).toInt()).coerceIn(0, (captionLines.size - 1).coerceAtLeast(0))
        val activeCaption = captionLines.getOrElse(segIndex) { title }
        val captionBoxTop = titleTop + titleLayout.height + height * 0.025f
        val captionBoxBottom = (height - height * 0.09f).coerceAtLeast(captionBoxTop + 64f)
        val captionBox = RectF(pad, captionBoxTop, width - pad, captionBoxBottom)
        canvas.drawRoundRect(captionBox, 20f, 20f, cardPaint)
        val capWidth = (captionBox.width() - 40f).toInt().coerceAtLeast(80)
        val capLayout = StaticLayout.Builder.obtain(
            activeCaption, 0, min(activeCaption.length, 180), captionPaint, capWidth
        ).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(4).build()
        canvas.save()
        canvas.translate(captionBox.left + 20f, captionBox.top + 20f)
        capLayout.draw(canvas)
        canvas.restore()

        // Progress bar at bottom
        accentPaint.color = Color.rgb(139, 92, 246)
        canvas.drawRect(pad, height - 20f, pad + (width - pad * 2) * progress, height - 12f, accentPaint)
    }

    private fun buildCaptionSegments(hook: String, scriptBody: String): List<String> {
        val raw = buildList {
            if (hook.isNotBlank()) add(hook.trim())
            scriptBody.split(Regex("[.\\n!?]+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .forEach { add(it) }
        }
        return raw.ifEmpty { listOf("Autonomous Media Production") }
    }

    companion object {
        private const val TAG = "VideoProductionEngine"
    }
}

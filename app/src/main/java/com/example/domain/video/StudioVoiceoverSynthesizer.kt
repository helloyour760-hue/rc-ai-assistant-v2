package com.example.domain.video

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.domain.voice.VoicePersonality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

data class SynthesizedAudioClip(
    val file: File,
    val estimatedDurationMs: Long
)

class StudioVoiceoverSynthesizer(
    private val context: Context
) {
    suspend fun synthesizeNarrationToWav(
        projectId: String,
        fileName: String,
        text: String,
        languageCode: String,
        personality: VoicePersonality
    ): Result<SynthesizedAudioClip> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Narration text is empty."))
        }

        val dir = File(context.filesDir, "rc_studio/$projectId").apply { mkdirs() }
        val outputFile = File(dir, "$fileName.wav")
        if (outputFile.exists()) outputFile.delete()

        var ttsInstance: TextToSpeech? = null
        try {
            val synthesized = withTimeout(30_000L) {
                suspendCancellableCoroutine<Result<File>> { cont ->
                    val utteranceId = "rc_vo_${UUID.randomUUID()}"
                    var engine: TextToSpeech? = null

                    val listener = object : UtteranceProgressListener() {
                        override fun onStart(id: String?) = Unit

                        override fun onDone(id: String?) {
                            if (id == utteranceId && cont.isActive) {
                                if (outputFile.exists() && outputFile.length() > 44L) {
                                    cont.resume(Result.success(outputFile))
                                } else {
                                    cont.resume(Result.failure(IllegalStateException("TTS produced an empty WAV file.")))
                                }
                            }
                        }

                        @Deprecated("Deprecated in Android API")
                        override fun onError(id: String?) {
                            if (id == utteranceId && cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("Android TTS synthesis failed.")))
                            }
                        }

                        override fun onError(id: String?, errorCode: Int) {
                            if (id == utteranceId && cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("Android TTS error code $errorCode")))
                            }
                        }
                    }

                    engine = TextToSpeech(context.applicationContext) { status ->
                        if (status != TextToSpeech.SUCCESS) {
                            if (cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("Android TTS engine unavailable on this device.")))
                            }
                            return@TextToSpeech
                        }
                        val tts = engine ?: return@TextToSpeech
                        val targetLocale = if (languageCode == "bn") Locale.forLanguageTag("bn-BD") else Locale.US
                        val langResult = tts.setLanguage(targetLocale)
                        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                            if (languageCode == "bn") {
                                val bnFallback = tts.setLanguage(Locale.forLanguageTag("bn-IN"))
                                if (bnFallback == TextToSpeech.LANG_MISSING_DATA || bnFallback == TextToSpeech.LANG_NOT_SUPPORTED) {
                                    tts.setLanguage(Locale.US)
                                }
                            } else {
                                tts.setLanguage(Locale.US)
                            }
                        }
                        when (personality) {
                            VoicePersonality.MALE -> {
                                tts.setPitch(0.88f)
                                tts.setSpeechRate(0.98f)
                            }
                            VoicePersonality.FEMALE -> {
                                tts.setPitch(1.14f)
                                tts.setSpeechRate(1.02f)
                            }
                        }
                        tts.setOnUtteranceProgressListener(listener)
                        val enqueue = tts.synthesizeToFile(cleanText, Bundle(), outputFile, utteranceId)
                        if (enqueue != TextToSpeech.SUCCESS && cont.isActive) {
                            cont.resume(Result.failure(IllegalStateException("TTS synthesizeToFile call was rejected.")))
                        }
                    }
                    ttsInstance = engine

                    cont.invokeOnCancellation {
                        runCatching {
                            engine?.stop()
                            engine?.shutdown()
                        }
                    }
                }
            }

            synthesized.map { wavFile ->
                val durationMs = estimateWavDurationMs(wavFile).coerceAtLeast(2500L)
                SynthesizedAudioClip(file = wavFile, estimatedDurationMs = durationMs)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching {
                ttsInstance?.stop()
                ttsInstance?.shutdown()
            }
        }
    }

    private fun estimateWavDurationMs(wavFile: File): Long {
        if (!wavFile.exists() || wavFile.length() <= 44L) return 0L
        return try {
            val header = ByteArray(44)
            wavFile.inputStream().use { it.read(header) }
            val byteRate = readLittleEndianInt(header, 28)
            if (byteRate <= 0) return 4000L
            val dataBytes = (wavFile.length() - 44L).coerceAtLeast(0L)
            (dataBytes * 1000L) / byteRate
        } catch (_: Exception) {
            4000L
        }
    }

    private fun readLittleEndianInt(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}

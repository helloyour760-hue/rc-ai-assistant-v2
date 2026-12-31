package com.example.domain.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.core.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "JarvisVoiceManager"

enum class VoicePersonality(val labelEn: String, val labelBn: String, val pitch: Float) {
    MALE("Male", "পুরুষ কণ্ঠ", 0.86f),
    FEMALE("Female", "নারী কণ্ঠ", 1.14f);

    companion object {
        fun fromName(raw: String?): VoicePersonality =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MALE
    }
}

data class VoiceEngineState(
    val listening: Boolean = false,
    val speaking: Boolean = false,
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val speechAvailable: Boolean = true,
    val ttsReady: Boolean = false,
    val personality: VoicePersonality = VoicePersonality.MALE,
    val statusMessage: String? = null
)

class JarvisVoiceManager(private val appContext: Context) {

    private val _state = MutableStateFlow(
        VoiceEngineState(
            speechAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
        )
    )
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var activeLanguage: AppLanguage = AppLanguage.ENGLISH
    private var activePersonality: VoicePersonality = VoicePersonality.MALE
    private var onFinalResultCallback: ((String) -> Unit)? = null

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        try {
            textToSpeech = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    applyTtsVoiceConfig(activeLanguage, activePersonality)
                    textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.value = _state.value.copy(speaking = true)
                        }

                        override fun onDone(utteranceId: String?) {
                            _state.value = _state.value.copy(speaking = false)
                        }

                        @Deprecated("Deprecated in Android API")
                        override fun onError(utteranceId: String?) {
                            _state.value = _state.value.copy(speaking = false)
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _state.value = _state.value.copy(speaking = false)
                        }
                    })
                    _state.value = _state.value.copy(ttsReady = true)
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status $status")
                    _state.value = _state.value.copy(
                        ttsReady = false,
                        statusMessage = "Android Text-to-Speech engine is unavailable on this device."
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
            _state.value = _state.value.copy(
                ttsReady = false,
                statusMessage = "TTS initialization error: ${e.localizedMessage}"
            )
        }
    }

    fun setLanguage(language: AppLanguage) {
        activeLanguage = language
        if (_state.value.ttsReady) {
            applyTtsVoiceConfig(language, activePersonality)
        }
    }

    fun setVoicePersonality(personality: VoicePersonality) {
        activePersonality = personality
        _state.value = _state.value.copy(personality = personality)
        if (_state.value.ttsReady) {
            applyTtsVoiceConfig(activeLanguage, personality)
        }
    }

    private fun applyTtsVoiceConfig(language: AppLanguage, personality: VoicePersonality) {
        val tts = textToSpeech ?: return
        val locale = Locale.forLanguageTag(language.localeTag)
        val result = tts.setLanguage(locale)
        var resolvedLocale = locale
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (language == AppLanguage.BENGALI) {
                val bnFallbackLocale = Locale.forLanguageTag("bn-IN")
                val bnFallback = tts.setLanguage(bnFallbackLocale)
                if (bnFallback == TextToSpeech.LANG_MISSING_DATA || bnFallback == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.US)
                    resolvedLocale = Locale.US
                    _state.value = _state.value.copy(
                        statusMessage = "Bengali TTS voice pack not installed on device; using English voice fallback."
                    )
                } else {
                    resolvedLocale = bnFallbackLocale
                    _state.value = _state.value.copy(statusMessage = null)
                }
            } else {
                tts.setLanguage(Locale.US)
                resolvedLocale = Locale.US
                _state.value = _state.value.copy(statusMessage = null)
            }
        } else {
            _state.value = _state.value.copy(statusMessage = null)
        }

        // Select matching system voice if available and apply natural pitch tuning
        try {
            val matchingVoices = tts.voices?.filter { voice ->
                voice.locale.language.equals(resolvedLocale.language, ignoreCase = true) && !voice.isNetworkConnectionRequired
            }.orEmpty()
            val desiredHints = if (personality == VoicePersonality.MALE) {
                listOf("male", "iom", "iob", "sfg", "tpd", "b-local", "d-local")
            } else {
                listOf("female", "iol", "iog", "sfb", "tpf", "a-local", "c-local")
            }
            val chosenVoice = matchingVoices.firstOrNull { voice ->
                val lower = voice.name.lowercase()
                desiredHints.any { hint -> lower.contains(hint) }
            }
            if (chosenVoice != null) {
                tts.voice = chosenVoice
                tts.setPitch(1.0f)
            } else {
                tts.setPitch(personality.pitch)
            }
            tts.setSpeechRate(1.0f)
        } catch (_: Exception) {
            tts.setPitch(personality.pitch)
        }
    }

    fun speak(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val tts = textToSpeech
        if (tts == null || !_state.value.ttsReady) {
            _state.value = _state.value.copy(
                statusMessage = "Text-to-Speech is not ready on this device."
            )
            return
        }
        applyTtsVoiceConfig(activeLanguage, activePersonality)
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        textToSpeech?.stop()
        _state.value = _state.value.copy(speaking = false)
    }

    fun startListening(language: AppLanguage, onTranscriptReady: (String) -> Unit) {
        activeLanguage = language
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _state.value = _state.value.copy(
                speechAvailable = false,
                listening = false,
                statusMessage = if (language == AppLanguage.BENGALI) {
                    "এই ডিভাইসে Android Speech Recognition সার্ভিস পাওয়া যায়নি।"
                } else {
                    "Android Speech Recognition service is not available on this device."
                }
            )
            return
        }

        stopSpeaking()
        onFinalResultCallback = onTranscriptReady

        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = _state.value.copy(
                        listening = true,
                        partialTranscript = "",
                        statusMessage = null
                    )
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _state.value = _state.value.copy(rmsLevel = normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _state.value = _state.value.copy(listening = false, rmsLevel = 0f)
                }

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission denied."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition network error."
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            if (activeLanguage == AppLanguage.BENGALI) "কোনো কথা শনাক্ত হয়নি। আবার চেষ্টা করুন।"
                            else "No speech detected. Tap the microphone and try again."
                        else -> "Speech recognition error (code $error)."
                    }
                    _state.value = _state.value.copy(
                        listening = false,
                        rmsLevel = 0f,
                        statusMessage = msg
                    )
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val transcript = matches?.firstOrNull()?.trim().orEmpty()
                    _state.value = _state.value.copy(
                        listening = false,
                        rmsLevel = 0f,
                        partialTranscript = ""
                    )
                    if (transcript.isNotEmpty()) {
                        onFinalResultCallback?.invoke(transcript)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _state.value = _state.value.copy(partialTranscript = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            speechRecognizer = recognizer

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to start SpeechRecognizer", e)
            _state.value = _state.value.copy(
                listening = false,
                statusMessage = "Voice input unavailable: ${e.localizedMessage}"
            )
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            Log.w(TAG, "stopListening error", e)
        }
        _state.value = _state.value.copy(listening = false, rmsLevel = 0f)
    }

    fun clearStatusMessage() {
        _state.value = _state.value.copy(statusMessage = null)
    }

    fun release() {
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {
        }
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
            textToSpeech = null
        } catch (_: Exception) {
        }
    }
}

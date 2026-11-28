package com.example.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.model.VoiceLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class VoiceEngineState(
    val isPreparing: Boolean = false,
    val isListening: Boolean = false,
    val isProcessing: Boolean = false,
    val partialTranscript: String = "",
    val speechAvailable: Boolean = true,
    val ttsReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val lastError: String? = null
)

class VoiceEngine(context: Context) : TextToSpeech.OnInitListener {
    private var hostContext: Context? = context
    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var currentLanguage: VoiceLanguage = VoiceLanguage.ENGLISH

    private val _state = MutableStateFlow(
        VoiceEngineState(
            speechAvailable = isAnySpeechRecognitionAvailable(context)
        )
    )
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    init {
        textToSpeech = TextToSpeech(appContext, this).apply {
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _state.update { it.copy(isSpeaking = true) }
                }

                override fun onDone(utteranceId: String?) {
                    _state.update { it.copy(isSpeaking = false) }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _state.update { it.copy(isSpeaking = false) }
                }
            })
        }
    }

    override fun onInit(status: Int) {
        val ready = status == TextToSpeech.SUCCESS
        _state.update { it.copy(ttsReady = ready) }
        if (ready) {
            applyTtsLanguage(currentLanguage)
        }
    }

    private fun applyTtsLanguage(language: VoiceLanguage) {
        val locale = Locale.forLanguageTag(language.localeTag)
        val result = textToSpeech?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            textToSpeech?.setLanguage(Locale.forLanguageTag("en-IN"))
        }
    }

    fun speak(message: String, language: VoiceLanguage, enabled: Boolean) {
        currentLanguage = language
        if (!enabled || !_state.value.ttsReady || message.isBlank()) return
        try {
            applyTtsLanguage(language)
            textToSpeech?.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "vyapaar_tts_${System.currentTimeMillis()}"
            )
        } catch (e: Exception) {
            Log.w(TAG, "TTS speak failed: ${e.message}")
        }
    }

    fun buildRecognizeIntent(language: VoiceLanguage): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in ${language.displayName}")
        }
    }

    private fun isAnySpeechRecognitionAvailable(context: Context): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context) ||
            findBestRecognitionComponent(context) != null
    }

    /**
     * On Vivo (Funtouch OS / OriginOS) and other OEM ROMs, the default RecognitionService setting
     * can be unset or bound to a stub service. Prefer Google's Speech Recognition / TTS service when installed.
     */
    private fun findBestRecognitionComponent(context: Context): ComponentName? {
        return try {
            val pm = context.packageManager
            val queryIntent = Intent(RecognitionService.SERVICE_INTERFACE)
            val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(queryIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(queryIntent, 0)
            }
            if (services.isEmpty()) return null

            val preferredPackages = listOf(
                "com.google.android.tts",
                "com.google.android.googlequicksearchbox",
                "com.google.android.as"
            )
            val chosen = preferredPackages.firstNotNullOfOrNull { pkg ->
                services.firstOrNull { it.serviceInfo?.packageName == pkg }
            } ?: services.firstOrNull()

            chosen?.serviceInfo?.let { info ->
                ComponentName(info.packageName, info.name)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not query RecognitionService components: ${e.message}")
            null
        }
    }

    private fun createBestSpeechRecognizer(ctx: Context): SpeechRecognizer {
        val preferredComponent = findBestRecognitionComponent(ctx)
        if (preferredComponent != null) {
            try {
                return SpeechRecognizer.createSpeechRecognizer(ctx, preferredComponent)
            } catch (e: Exception) {
                Log.w(TAG, "Preferred component recognizer failed ($preferredComponent): ${e.message}")
            }
        }
        return SpeechRecognizer.createSpeechRecognizer(ctx)
    }

    fun startListening(
        language: VoiceLanguage,
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit,
        onFallbackToSystemDialog: (() -> Unit)? = null
    ) {
        currentLanguage = language
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }

        val ctx = hostContext ?: appContext
        val available = isAnySpeechRecognitionAvailable(ctx)
        if (!available) {
            _state.update {
                it.copy(
                    speechAvailable = false,
                    isPreparing = false,
                    isListening = false,
                    isProcessing = false,
                    isSpeaking = false
                )
            }
            if (onFallbackToSystemDialog != null) {
                onFallbackToSystemDialog()
            } else {
                val msg = "Speech recognition service is unavailable on this device. Please use text input below."
                _state.update { it.copy(lastError = msg) }
                onError(msg)
            }
            return
        }

        destroyRecognizer()

        _state.update {
            it.copy(
                speechAvailable = true,
                isPreparing = true,
                isListening = false,
                isProcessing = false,
                isSpeaking = false,
                partialTranscript = "",
                lastError = null
            )
        }

        try {
            val recognizer = createBestSpeechRecognizer(ctx)
            speechRecognizer = recognizer
            var sessionCompleted = false

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (sessionCompleted) return
                    _state.update {
                        it.copy(
                            speechAvailable = true,
                            isPreparing = false,
                            isListening = true,
                            isProcessing = false,
                            lastError = null
                        )
                    }
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    if (sessionCompleted) return
                    _state.update {
                        it.copy(
                            isPreparing = false,
                            isListening = false,
                            isProcessing = true
                        )
                    }
                }

                override fun onError(error: Int) {
                    if (sessionCompleted) return
                    sessionCompleted = true

                    val shouldAutoFallback = error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                        error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                        error == 14 // SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT

                    if (shouldAutoFallback && onFallbackToSystemDialog != null) {
                        Log.w(TAG, "Inline SpeechRecognizer failed (code $error); switching to System Voice Dialog")
                        _state.update {
                            it.copy(
                                isPreparing = false,
                                isListening = false,
                                isProcessing = false,
                                lastError = null
                            )
                        }
                        onFallbackToSystemDialog()
                        return
                    }

                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO ->
                            "Microphone audio unavailable. Check mic access or tap 'Try System Voice Dialog' below."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission is required. Grant audio permission in Settings and try again."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network unavailable for speech recognition. Check internet or type your command below."
                        SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
                            "Speech service disconnected. Tap mic again, try System Voice Dialog, or type below."
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "Didn't catch any words. Speak clearly near the mic or tap 'Try System Voice Dialog'."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "No speech heard. Tap the microphone and speak right away."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                            "Voice recognizer is busy. Wait a moment and tap again."
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "${language.displayName} offline pack isn't ready. Try System Voice Dialog or switch to English."
                        SpeechRecognizer.ERROR_CLIENT ->
                            "Voice service could not start inline. Tap 'Try System Voice Dialog' or type below."
                        else ->
                            "Could not capture voice (error $error). Try System Voice Dialog or type below."
                    }
                    _state.update {
                        it.copy(
                            isPreparing = false,
                            isListening = false,
                            isProcessing = false,
                            lastError = msg
                        )
                    }
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    if (sessionCompleted) return
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val transcript = matches?.firstOrNull().orEmpty().trim()
                    sessionCompleted = true
                    _state.update {
                        it.copy(
                            isPreparing = false,
                            isListening = false,
                            isProcessing = false,
                            partialTranscript = transcript,
                            lastError = if (transcript.isBlank()) "Could not recognize speech. Please repeat or type below." else null
                        )
                    }
                    if (transcript.isNotBlank()) {
                        onFinalResult(transcript)
                    } else {
                        onError("Could not recognize speech. Please repeat or type below.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (sessionCompleted) return
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _state.update { it.copy(partialTranscript = partial) }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            recognizer.startListening(buildRecognizeIntent(language))
        } catch (e: Exception) {
            Log.w(TAG, "Failed starting inline SpeechRecognizer: ${e.message}")
            if (onFallbackToSystemDialog != null) {
                _state.update {
                    it.copy(
                        isPreparing = false,
                        isListening = false,
                        isProcessing = false,
                        lastError = null
                    )
                }
                onFallbackToSystemDialog()
            } else {
                val msg = "Unable to start speech recognition: ${e.localizedMessage ?: "unknown error"}. Please use text input."
                _state.update {
                    it.copy(
                        isPreparing = false,
                        isListening = false,
                        isProcessing = false,
                        lastError = msg
                    )
                }
                onError(msg)
            }
        }
    }

    /**
     * Signals the recognizer that the user has finished speaking so it finalizes and delivers onResults.
     * Does NOT destroy the recognizer prematurely.
     */
    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _state.update {
            it.copy(
                isPreparing = false,
                isListening = false,
                isProcessing = true
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(lastError = null) }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        _state.update {
            it.copy(
                isPreparing = false,
                isListening = false,
                isProcessing = false
            )
        }
    }

    fun release() {
        destroyRecognizer()
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        textToSpeech = null
        hostContext = null
    }

    private companion object {
        const val TAG = "VoiceEngine"
    }
}

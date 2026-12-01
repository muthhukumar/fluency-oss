package com.muthukumar.fluency.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.muthukumar.fluency.data.Accent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Text-to-speech using the device's engine (works offline with the voice data most
 * phones ship with). One shared instance for the whole module.
 */
class Voice private constructor(context: Context) {
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _speaking = MutableStateFlow<String?>(null)
    /** Text currently being spoken, for animating speaker buttons. */
    val speaking: StateFlow<String?> = _speaking.asStateFlow()

    private var accent = Accent.US
    private var rate = 0.9f

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            applyLanguage()
            _ready.value = true
        }
    }.apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) { _speaking.value = id }
            override fun onDone(id: String?) { if (_speaking.value == id) _speaking.value = null }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { if (_speaking.value == id) _speaking.value = null }
            override fun onStop(id: String?, interrupted: Boolean) { if (_speaking.value == id) _speaking.value = null }
        })
    }

    fun configure(accent: Accent, rate: Float) {
        this.accent = accent
        this.rate = rate
        if (_ready.value) applyLanguage()
    }

    private fun applyLanguage() {
        val locale = if (accent == Accent.UK) Locale.UK else Locale.US
        val result = tts.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.ENGLISH)
        }
        tts.setSpeechRate(rate)
    }

    /** Speaks [text]; [slow] halves the speed for tricky words. */
    fun speak(text: String, slow: Boolean = false) {
        if (!_ready.value || text.isBlank()) return
        tts.setSpeechRate(if (slow) rate * 0.55f else rate)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), text)
    }

    /** When false, [say] stays quiet; set from the "Speak automatically" setting. */
    var autoSpeak = true
        set(value) {
            field = value
            if (!value) stop()
        }

    /** Speaks [text] unprompted (a new word, a checked answer) unless auto-speak is muted. */
    fun say(text: String) {
        if (autoSpeak) speak(text)
    }

    fun stop() {
        tts.stop()
        _speaking.value = null
    }

    companion object {
        @Volatile private var instance: Voice? = null
        fun get(context: Context): Voice = instance ?: synchronized(this) {
            instance ?: Voice(context.applicationContext).also { instance = it }
        }
    }
}

/** State of one listening attempt. */
sealed interface Hearing {
    data object Idle : Hearing
    data object Listening : Hearing
    data class Partial(val text: String) : Hearing
    data class Heard(val text: String) : Hearing
    data class Failed(val message: String) : Hearing
}

/**
 * Speech recognition. Prefers the on-device recogniser (Android 13+) and otherwise asks
 * the system recogniser to work offline, so no data leaves the phone where possible.
 */
class Listener(private val context: Context) {
    private val _state = MutableStateFlow<Hearing>(Hearing.Idle)
    val state: StateFlow<Hearing> = _state.asStateFlow()
    private var recognizer: SpeechRecognizer? = null

    val available: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context) ||
            (Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context))

    fun start() {
        stop()
        val onDevice = Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        val r = if (onDevice && Build.VERSION.SDK_INT >= 33) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { _state.value = Hearing.Listening }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) { level.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { level.value = 0f }
            override fun onError(error: Int) {
                level.value = 0f
                _state.value = Hearing.Failed(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that. Tap the mic and try again."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                            "Offline speech isn't installed. Download English (offline) in your phone's voice typing settings."
                        else -> "Speech recognition isn't available right now."
                    }
                )
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                _state.value = if (text.isBlank()) Hearing.Failed("I didn't catch that. Try again.") else Hearing.Heard(text)
            }
            override fun onPartialResults(partial: Bundle?) {
                val text = partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) _state.value = Hearing.Partial(text)
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        _state.value = Hearing.Listening
        runCatching { r.startListening(intent) }.onFailure {
            _state.value = Hearing.Failed("Speech recognition isn't available on this phone.")
        }
    }

    /** Microphone input level 0..1 while listening, for the pulsing mic. */
    val level = MutableStateFlow(0f)

    fun reset() { _state.value = Hearing.Idle }

    fun stop() {
        recognizer?.let { runCatching { it.cancel(); it.destroy() } }
        recognizer = null
        level.value = 0f
    }
}

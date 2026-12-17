package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class KoreanTtsEngine(context: Context) {

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isKoreanAvailable = MutableStateFlow(false)
    val isKoreanAvailable: StateFlow<Boolean> = _isKoreanAvailable.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private var onCompleteCallback: (() -> Unit)? = null
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val langResult = engine.setLanguage(Locale.KOREAN)
                val available = langResult != TextToSpeech.LANG_MISSING_DATA &&
                    langResult != TextToSpeech.LANG_NOT_SUPPORTED
                _isKoreanAvailable.value = available
                _isReady.value = true
                engine.setSpeechRate(0.95f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        val cb = onCompleteCallback
                        onCompleteCallback = null
                        cb?.invoke()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        val cb = onCompleteCallback
                        onCompleteCallback = null
                        cb?.invoke()
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                        val cb = onCompleteCallback
                        onCompleteCallback = null
                        cb?.invoke()
                    }
                })
            } else {
                _isReady.value = true
                _isKoreanAvailable.value = false
            }
        }
    }

    fun speakOnce(text: String, utteranceId: String, onFinished: () -> Unit): Boolean {
        val engine = tts
        if (engine == null || !_isKoreanAvailable.value) {
            return false
        }
        onCompleteCallback = onFinished
        _isSpeaking.value = true
        val res = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (res != TextToSpeech.SUCCESS) {
            _isSpeaking.value = false
            onCompleteCallback = null
            return false
        }
        return true
    }

    fun stop() {
        onCompleteCallback = null
        _isSpeaking.value = false
        tts?.stop()
    }

    fun release() {
        stop()
        tts?.shutdown()
        tts = null
    }
}

package app.orvi.pdfreader.pdf

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class TtsReaderController(
    context: Context,
    initialSpeed: Float = 1.0f,
    private val onPageFinished: () -> Unit
) {
    private var tts: TextToSpeech? = null
    private var currentChunks: List<String> = emptyList()
    private var chunkIndex: Int = 0
    private var activeSessionId: Int = 0

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speed = MutableStateFlow(initialSpeed.coerceIn(0.6f, 2.2f))
    val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _statusText = MutableStateFlow("")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                engine?.language = Locale.getDefault()
                engine?.setSpeechRate(_speed.value)
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == null || !utteranceId.startsWith("s${activeSessionId}_")) return
                        chunkIndex++
                        if (chunkIndex < currentChunks.size) {
                            speakCurrentChunk()
                        } else {
                            _isSpeaking.value = false
                            onPageFinished()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        _statusText.value = "Speech error"
                    }
                })
                _isReady.value = true
            } else {
                _statusText.value = "TTS unavailable on device"
            }
        }
    }

    fun setSpeed(newSpeed: Float) {
        val clamped = newSpeed.coerceIn(0.6f, 2.2f)
        _speed.value = clamped
        tts?.setSpeechRate(clamped)
    }

    fun speakText(text: String) {
        val cleaned = text.trim()
        if (!_isReady.value) {
            _statusText.value = "Initializing speech..."
            return
        }
        if (cleaned.isEmpty()) {
            _statusText.value = "No readable text on this page"
            _isSpeaking.value = false
            return
        }
        activeSessionId++
        currentChunks = chunkText(cleaned, maxLen = 1400)
        chunkIndex = 0
        _statusText.value = ""
        _isSpeaking.value = true
        speakCurrentChunk()
    }

    private fun speakCurrentChunk() {
        val chunk = currentChunks.getOrNull(chunkIndex) ?: return
        tts?.setSpeechRate(_speed.value)
        tts?.speak(
            chunk,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "s${activeSessionId}_$chunkIndex"
        )
    }

    fun stop() {
        activeSessionId++
        _isSpeaking.value = false
        tts?.stop()
    }

    fun release() {
        activeSessionId++
        _isSpeaking.value = false
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private fun chunkText(text: String, maxLen: Int): List<String> {
        if (text.length <= maxLen) return listOf(text)
        val chunks = mutableListOf<String>()
        var remaining = text
        while (remaining.length > maxLen) {
            var splitAt = remaining.lastIndexOf('.', maxLen)
            if (splitAt < maxLen / 2) splitAt = remaining.lastIndexOf(' ', maxLen)
            if (splitAt <= 0) splitAt = maxLen
            chunks.add(remaining.substring(0, splitAt + 1).trim())
            remaining = remaining.substring(splitAt + 1).trim()
        }
        if (remaining.isNotEmpty()) chunks.add(remaining)
        return chunks
    }
}

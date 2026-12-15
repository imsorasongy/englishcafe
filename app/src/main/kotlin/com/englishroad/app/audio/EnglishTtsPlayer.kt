package com.englishroad.app.audio

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class SpokenLineRequest(
    val textEn: String,
    val isMale: Boolean = false
)

class EnglishTtsPlayer(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var currentSpeechRate = 0.92f

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speakingText = MutableStateFlow("")
    val speakingText: StateFlow<String> = _speakingText.asStateFlow()

    private val _activeSequenceIndex = MutableStateFlow(-1)
    val activeSequenceIndex: StateFlow<Int> = _activeSequenceIndex.asStateFlow()

    private var sequenceQueue: List<SpokenLineRequest> = emptyList()
    private var sequenceCursor: Int = -1
    private var onSequenceDone: (() -> Unit)? = null
    private var onSingleDone: (() -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val res = engine.setLanguage(Locale.US)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.ENGLISH)
                }
                engine.setSpeechRate(currentSpeechRate)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post { _isSpeaking.value = true }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post { handleUtteranceComplete(utteranceId) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            _isSpeaking.value = false
                            _speakingText.value = ""
                            _activeSequenceIndex.value = -1
                        }
                    }
                })
                isReady = true
            }
        }
    }

    fun setSpeechRate(rate: Float) {
        currentSpeechRate = rate.coerceIn(0.65f, 1.3f)
        tts?.setSpeechRate(currentSpeechRate)
    }

    fun speak(
        textEn: String,
        isMale: Boolean = false,
        onComplete: (() -> Unit)? = null
    ) {
        stop()
        if (!isReady || textEn.isBlank()) {
            onComplete?.invoke()
            return
        }
        onSingleDone = onComplete
        speakInternal(textEn, isMale, utteranceId = "single_${UUID.randomUUID()}")
    }

    fun speakSequence(
        lines: List<SpokenLineRequest>,
        onComplete: (() -> Unit)? = null
    ) {
        stop()
        if (!isReady || lines.isEmpty()) {
            onComplete?.invoke()
            return
        }
        sequenceQueue = lines
        sequenceCursor = 0
        onSequenceDone = onComplete
        playCurrentSequenceItem()
    }

    private fun playCurrentSequenceItem() {
        val idx = sequenceCursor
        if (idx !in sequenceQueue.indices) {
            val done = onSequenceDone
            sequenceQueue = emptyList()
            sequenceCursor = -1
            onSequenceDone = null
            _isSpeaking.value = false
            _speakingText.value = ""
            _activeSequenceIndex.value = -1
            done?.invoke()
            return
        }
        val item = sequenceQueue[idx]
        _activeSequenceIndex.value = idx
        speakInternal(item.textEn, item.isMale, utteranceId = "seq_$idx")
    }

    private fun speakInternal(textEn: String, isMale: Boolean, utteranceId: String) {
        val engine = tts ?: return
        val cleanText = textEn.replace("~", "something").replace("...", " ")
        engine.setSpeechRate(currentSpeechRate)
        engine.setPitch(if (isMale) 0.86f else 1.07f)
        _speakingText.value = cleanText
        _isSpeaking.value = true
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    private fun handleUtteranceComplete(utteranceId: String?) {
        if (utteranceId != null && utteranceId.startsWith("seq_")) {
            val expected = "seq_$sequenceCursor"
            if (utteranceId == expected) {
                sequenceCursor++
                mainHandler.postDelayed({
                    if (sequenceQueue.isNotEmpty()) {
                        playCurrentSequenceItem()
                    }
                }, 320L)
            }
        } else {
            _isSpeaking.value = false
            _speakingText.value = ""
            val cb = onSingleDone
            onSingleDone = null
            cb?.invoke()
        }
    }

    fun stop() {
        sequenceQueue = emptyList()
        sequenceCursor = -1
        onSequenceDone = null
        onSingleDone = null
        tts?.stop()
        _isSpeaking.value = false
        _speakingText.value = ""
        _activeSequenceIndex.value = -1
    }

    fun openTtsInstallSettings() {
        val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
    }
}

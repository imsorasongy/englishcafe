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
    private var pendingSingle: Triple<String, Boolean, (() -> Unit)?>? = null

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
                            // 읽다 실패해도 기다리는 쪽이 멈추지 않게
                            val done = onSingleDone
                            onSingleDone = null
                            done?.invoke()
                        }
                    }
                })
                isReady = true
                pendingSingle?.let { (t, m, done) ->
                    pendingSingle = null
                    mainHandler.post { speak(t, m, done) }
                }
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
        if (textEn.isBlank()) {
            onComplete?.invoke()
            return
        }
        if (!isReady) {
            // 읽기 장치가 아직 준비 중이면(화면을 막 열었을 때) 준비되는 대로 읽음
            pendingSingle = Triple(textEn, isMale, onComplete)
            return
        }
        onSingleDone = onComplete
        speakInternal(textEn, isMale, utteranceId = "single_${UUID.randomUUID()}")
    }

    /**
     * 한국어로 말함(에마가 약점을 짚어 주는 말). 같은 엔진의 한국어 목소리로 넣고 곧바로 영어로 되돌림.
     * 한국어 목소리가 없으면 false(이때 onComplete는 부르지 않음).
     */
    fun speakKo(textKo: String, onComplete: (() -> Unit)? = null): Boolean {
        stop()
        val engine = tts ?: return false
        if (!isReady || textKo.isBlank()) return false
        val ko = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
            .filter { it.locale.language == "ko" && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
            .maxByOrNull { it.quality }
        val ok = if (ko != null) runCatching { engine.voice = ko }.isSuccess
            else engine.setLanguage(Locale.KOREAN).let { it != TextToSpeech.LANG_MISSING_DATA && it != TextToSpeech.LANG_NOT_SUPPORTED }
        if (!ok) { backToEnglish(engine); return false }
        onSingleDone = onComplete
        engine.setSpeechRate(currentSpeechRate)
        engine.setPitch(1.07f)
        _speakingText.value = textKo
        _isSpeaking.value = true
        engine.speak(textKo, TextToSpeech.QUEUE_FLUSH, null, "single_ko_${UUID.randomUUID()}")
        backToEnglish(engine)
        return true
    }

    private fun backToEnglish(engine: TextToSpeech) {
        val res = engine.setLanguage(Locale.US)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) engine.setLanguage(Locale.ENGLISH)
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
        pendingSingle = null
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

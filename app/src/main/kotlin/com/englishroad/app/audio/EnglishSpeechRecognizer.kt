package com.englishroad.app.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class EnglishSpeechRecognizer(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _errorKo = MutableStateFlow<String?>(null)
    val errorKo: StateFlow<String?> = _errorKo.asStateFlow()

    private var onResultCallback: ((List<String>) -> Unit)? = null
    private var session = 0
    private var retried = false
    private val main = Handler(Looper.getMainLooper())

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(onResults: (List<String>) -> Unit) {
        retried = false
        begin(onResults)
    }

    // 음성 인식기는 한 번 만들어 계속 씀(매번 끊고 새로 만들면 연결이 엉켜 오류가 남)
    private fun begin(onResults: (List<String>) -> Unit) {
        runCatching { recognizer?.cancel() }
        main.removeCallbacksAndMessages(null)
        val my = ++session
        _errorKo.value = null
        _partialText.value = ""
        onResultCallback = onResults

        if (!isAvailable()) {
            _errorKo.value = "이 기기에서 Google 음성 인식을 사용할 수 없어요."
            return
        }

        val sr = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (my != session) return
                _isListening.value = true
                _errorKo.value = null
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (my != session) return
                _isListening.value = false
            }

            override fun onError(error: Int) {
                if (my != session) return
                // 인식 엔진 연결이 잠깐 엉킨 경우: 새로 연결해서 한 번 더 자동으로 시도
                val glitch = error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                    error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED ||
                    error == SpeechRecognizer.ERROR_SERVER
                val cb = onResultCallback
                if (glitch && !retried && cb != null) {
                    retried = true
                    runCatching { recognizer?.destroy() }
                    recognizer = null
                    main.postDelayed({ if (my == session) begin(cb) }, 400)
                    return
                }
                _isListening.value = false
                _errorKo.value = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "잘 알아듣지 못했어요. 한 번 더 말해 주세요."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "말소리가 들리지 않았어요. 마이크를 누르고 말해 보세요."
                    SpeechRecognizer.ERROR_AUDIO -> "마이크 입력 오류가 생겼어요."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "마이크 권한을 허용해 주세요."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "음성 인식을 위해 인터넷 연결이 필요해요."
                    else -> "음성 인식 중 잠시 오류가 있었어요. 다시 시도해 주세요."
                }
            }

            override fun onResults(results: Bundle?) {
                if (my != session) return
                _isListening.value = false
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.filter { it.isNotBlank() }
                    ?: emptyList()
                val cb = onResultCallback
                onResultCallback = null
                if (list.isNotEmpty()) {
                    _partialText.value = list.first()
                    cb?.invoke(list)
                } else {
                    _errorKo.value = "인식된 문장이 없어요. 다시 말해 주세요."
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (my != session) return
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    _partialText.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-US")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
        }
        _isListening.value = true
        sr.startListening(intent)
    }

    // 다 말했을 때: 지금까지 말한 것으로 결과를 받음
    fun finish() {
        runCatching { recognizer?.stopListening() }
    }

    // 듣기만 멈춤(인식기는 남겨 둠)
    fun stop() {
        session++
        main.removeCallbacksAndMessages(null)
        _isListening.value = false
        runCatching { recognizer?.cancel() }
    }

    fun clearError() {
        _errorKo.value = null
    }
}

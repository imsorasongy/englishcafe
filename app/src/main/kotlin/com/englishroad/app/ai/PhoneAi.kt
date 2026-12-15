package com.englishroad.app.ai

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Content
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.content
import com.englishroad.core.ai.AiChatMessage
import kotlinx.coroutines.flow.Flow

/**
 * 폰 안의 구글 AI(Gemini Nano, ML Kit Prompt API)로 에마 대화. (니혼고로드의 폰 AI와 같은 방식)
 * 키·인터넷이 필요 없고 대화가 폰 밖으로 나가지 않음. 지원하는 폰(갤럭시 S25, 픽셀 9 이상 등)에서만 됨.
 * 앱 화면이 앞에 있을 때만 동작함(구글 제한).
 */
object PhoneAi {
    enum class State { CHECKING, UNAVAILABLE, DOWNLOADABLE, DOWNLOADING, READY }

    private val model: GenerativeModel by lazy { Generation.getClient() }

    /** 마지막 확인에서 받은 값이나 오류(안 될 때 원인을 찾으려고 화면에 보여 줌) */
    var lastCheck: String = ""
        private set

    suspend fun state(): State = try {
        val s = model.checkStatus()
        lastCheck = "상태 값 $s"
        when (s) {
            FeatureStatus.AVAILABLE -> State.READY
            FeatureStatus.DOWNLOADABLE -> State.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> State.DOWNLOADING
            else -> State.UNAVAILABLE
        }
    } catch (e: Throwable) {
        lastCheck = (if (e is GenAiException) "오류 코드 ${e.errorCode}: " else "${e.javaClass.simpleName}: ") + (e.message ?: "")
        State.UNAVAILABLE
    }

    fun aicoreVersion(context: android.content.Context): String? = try {
        context.packageManager.getPackageInfo(AICORE, 0).versionName ?: "?"
    } catch (e: Exception) {
        null
    }

    const val AICORE = "com.google.android.aicore"

    fun download(): Flow<DownloadStatus> = model.download()

    suspend fun modelName(): String = runCatching { model.getBaseModelName() }.getOrDefault("")

    /** 지시문 + 최근 대화 + 이번 사용자 말을 보내고 대답(글)을 받음 */
    suspend fun send(system: String, history: List<AiChatMessage>, userInput: String): String {
        val all = history.takeLast(8).map { it.isUser to it.textEn } + (true to userInput)
        var h = all
        while (h.isNotEmpty() && !h.first().first) h = h.drop(1)
        val useSystem = runCatching { model.isSystemPromptAvailable() }.getOrDefault(false)
        val contents = h.mapIndexed { i, (fromUser, text) ->
            val full = if (!useSystem && i == 0) "$system\n\n$text" else text
            content(if (fromUser) Content.Role.USER else Content.Role.MODEL) { text(full) }
        }
        val req = GenerateContentRequest.Builder(contents).apply {
            if (useSystem) systemInstruction = SystemInstruction(system)
            temperature = 0.7f
            maxOutputTokens = 400
        }.build()
        return try {
            model.generateContent(req).candidates.firstOrNull()?.text?.trim()?.takeIf { it.isNotEmpty() }
                ?: throw IllegalStateException("폰 AI가 대답하지 않았어요. 다시 말해 보세요.")
        } catch (e: GenAiException) {
            throw IllegalStateException("폰 AI 오류(${e.errorCode}): ${e.message ?: ""}".trim())
        }
    }
}

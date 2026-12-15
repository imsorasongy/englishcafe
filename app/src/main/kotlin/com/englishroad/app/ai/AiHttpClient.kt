package com.englishroad.app.ai

import com.englishroad.core.ai.AiChatMessage
import com.englishroad.core.ai.AiConfig
import com.englishroad.core.ai.AiConversationEngine
import com.englishroad.core.ai.AiRoleplayContext
import com.englishroad.core.ai.AiTurnResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class AiHttpClient {
    suspend fun sendTurn(
        config: AiConfig,
        context: AiRoleplayContext,
        history: List<AiChatMessage>,
        userText: String,
        speechCandidates: List<String> = emptyList()
    ): Result<AiTurnResponse> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("설정 > AI 대화에서 API 키를 먼저 입력해 주세요.")
            )
        }

        if (config.provider == com.englishroad.core.ai.AiProvider.PHONE) {
            // 폰 안의 AI: 인터넷 없이 바로
            return@withContext runCatching {
                val formatted = AiConversationEngine.formatUserTurnInput(userText, speechCandidates)
                val text = PhoneAi.send(AiConversationEngine.buildSystemPrompt(context), history, formatted)
                AiConversationEngine.parseTurnResponse(text, context.targetExpressions, userText)
            }
        }
        runCatching {
            val formattedInput = AiConversationEngine.formatUserTurnInput(userText, speechCandidates)
            val spec = AiConversationEngine.buildRequest(config, context, history, formattedInput)
            val conn = (URL(spec.url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                for ((k, v) in spec.headers) {
                    setRequestProperty(k, v)
                }
            }
            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(spec.bodyJson)
                    writer.flush()
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val rawBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val friendly = when (code) {
                        401, 403 -> "API 키가 올바르지 않거나 권한이 없어요. 설정에서 키를 확인해 주세요. (HTTP $code)"
                        429 -> "요청 한도를 잠시 넘겼어요. 잠시 뒤에 다시 말해 보세요. (HTTP 429)"
                        404 -> "모델 이름 또는 API 주소를 확인해 주세요. (HTTP 404)"
                        else -> "AI 서버 응답 오류가 생겼어요. (HTTP $code)"
                    }
                    throw IllegalStateException(friendly)
                }
                val modelText = AiConversationEngine.extractModelText(config.provider, rawBody)
                AiConversationEngine.parseTurnResponse(
                    modelText = modelText,
                    targetExpressions = context.targetExpressions,
                    userSpokenText = userText
                )
            } finally {
                conn.disconnect()
            }
        }
    }
}

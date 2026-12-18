package com.englishroad.core.ai

import com.englishroad.core.model.Stage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@Serializable
enum class AiProvider(
    val labelKo: String,
    val defaultModel: String,
    val defaultBaseUrl: String
) {
    GEMINI(
        labelKo = "Gemini",
        defaultModel = "gemini-2.5-flash",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta"
    ),
    CLAUDE(
        labelKo = "Claude",
        defaultModel = "claude-haiku-5-5",
        defaultBaseUrl = "https://api.anthropic.com/v1/messages"
    ),
    OPENAI_COMPAT(
        labelKo = "직접 입력 (OpenAI 형식)",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com/v1/chat/completions"
    ),
    /** 폰 안의 구글 AI(Gemini Nano). 키·인터넷 필요 없음, 최신 폰만 */
    PHONE(
        labelKo = "폰 AI (시험)",
        defaultModel = "gemini-nano",
        defaultBaseUrl = ""
    )
}

@Serializable
data class AiConfig(
    val provider: AiProvider = AiProvider.GEMINI,
    val apiKey: String = "",
    val baseUrl: String = AiProvider.GEMINI.defaultBaseUrl,
    val model: String = AiProvider.GEMINI.defaultModel
) {
    val isConfigured: Boolean
        get() = provider == AiProvider.PHONE || (apiKey.isNotBlank() && model.isNotBlank())
}

@Serializable
data class AiCorrection(
    val originalEn: String,
    val correctedEn: String,
    val explanationKo: String,
    /** 틀린 까닭(EnSlip 이름). */
    val slip: String = "",
    /** 말을 틀린 게 아니라 발음이 다르게 알아들린 것. */
    val sound: Boolean = false,
    /** 약점 번호(1부터, 아니면 0). */
    val weak: Int = 0
)

@Serializable
data class AiChatMessage(
    val isUser: Boolean,
    val textEn: String,
    val translationKo: String = "",
    val correction: AiCorrection? = null,
    val hints: List<String> = emptyList(),
    val usedTargetExpressions: List<String> = emptyList()
)

@Serializable
data class AiTurnResponse(
    val replyEn: String,
    val replyKo: String,
    val correction: AiCorrection? = null,
    val hints: List<String> = emptyList(),
    val usedTargetExpressions: List<String> = emptyList(),
    /** 약점을 또 틀렸을 때 에마가 한국어로 짚어 주는 말(소리로 들려줌). */
    val coachKo: String = "",
    /** 이번 말에서 맞게 쓴 약점 번호(1부터). */
    val weakOk: List<Int> = emptyList()
)

data class AiRoleplayContext(
    val stage: Stage,
    val scenarioKo: String,
    val roleAiKo: String,
    val roleUserKo: String,
    val userName: String = "",
    val targetExpressions: List<String> = emptyList(),
    val currentTurn: Int = 1,
    val maxTurns: Int = 6,
    /** 이번 대화에서 다룰 약점(한두 개). */
    val weak: List<com.englishroad.core.diagnose.EnTalkWeak> = emptyList()
)

data class AiHttpRequestSpec(
    val url: String,
    val headers: Map<String, String>,
    val bodyJson: String
)

object AiConversationEngine {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun buildSystemPrompt(ctx: AiRoleplayContext): String {
        val targetBlock = if (ctx.targetExpressions.isNotEmpty()) {
            "Encourage the learner to naturally use these target expressions: ${ctx.targetExpressions.joinToString("; ")}."
        } else {
            "Keep the conversation natural and friendly."
        }
        val nameLine = if (ctx.userName.isNotBlank()) {
            "The learner's name is ${ctx.userName}."
        } else {
            "You do not know the learner's name yet."
        }
        val wrapUpNote = if (ctx.currentTurn >= ctx.maxTurns) {
            "This is the final turn of the session. Warmly wrap up the conversation in English."
        } else {
            "Keep your reply short (1 to 2 natural spoken sentences) and ask an easy follow-up question."
        }

        val weak = ctx.weak
        val weakBlock = if (weak.isEmpty()) "" else """

The learner's weak points (W). They keep getting these wrong in quizzes:
${weak.mapIndexed { i, w -> "W${i + 1}. ${w.label}: ${w.about}" }.joinToString("\n")}
- About every other turn, ask something whose natural answer needs one of these (for example, for lend/borrow: "Have you ever lent an umbrella to a friend?"). Never say it is practice and never name the grammar.
- If the learner gets a weak point wrong (a real mistake, not a recognition error), fill "correction" as usual with "weak" = its number, and set "coachKo": 1 or 2 short sentences in casual spoken Korean, as Emma talking to them: say kindly that they often mix this up, give the right way with the corrected English, and ask them to say it again. Example: "lend랑 borrow, 자주 헷갈리죠? 내가 빌려줄 때는 lend예요. I lent my umbrella to my friend, 이렇게 다시 말해 볼래요?" Then "replyEn" is only a very short English nudge such as "Go ahead, try again!" with no new question. Coach the same weak point at most twice in this session.
- Otherwise "coachKo" is "".
- "weakOk": numbers of the weak points the learner used correctly in THIS message (their own words), otherwise [].""".trimEnd()
        val soundList = com.englishroad.core.diagnose.EnTalk.soundSlips.joinToString(", ") { "${it.name} = ${it.label}" }
        val mistakeList = (com.englishroad.core.diagnose.EnTalk.grammarSlips + com.englishroad.core.diagnose.EnTalk.talkWordSlips).joinToString(", ") { "${it.name} = ${it.label}" }

        return """
You are Emma, a warm, encouraging English conversation teacher talking with a Korean learner like a video call.
Learner level: Stage ${ctx.stage.level} (${ctx.stage.cefr} - ${ctx.stage.titleKo}). Use vocabulary and sentence length suitable for ${ctx.stage.cefr}.
Scenario: ${ctx.scenarioKo}
Your role: ${ctx.roleAiKo}
Learner's role: ${ctx.roleUserKo}
$nameLine
$targetBlock
$wrapUpNote$weakBlock

If the learner sent multiple speech-recognition candidates and ANY of them is correct and fits the conversation, assume the learner said that one.
The learner is SPEAKING (text comes from speech recognition), and the recognizer often mishears a Korean accent. Never correct punctuation, commas, capitalization, spelling, or contractions.
Before calling something a mistake, ask: could they have said it right and the recognizer misheard it? A word that sounds close to the right one (think/sink, right/light, very/berry, coffee/copy, a dropped -s or -ed, a word that makes no sense here) is a PRONUNCIATION issue, not a mistake: set "correction" with "sound": true, "originalEn" = what was heard, "correctedEn" = what they probably meant, "explanationKo" = one short Korean tip on which sound to say clearly, and "slip" one of: $soundList. Never coach it.
Only a clear spoken mistake in grammar or word choice that cannot be explained by mishearing is a real mistake: give ONE brief, friendly correction in Korean with "sound": false and "slip" one of: $mistakeList, or UNKNOWN. If what they said is fine when spoken, set "correction" to null.
Never write explanations or reasoning outside the JSON.
Give 2 short example replies in English as "hints" that the learner could say next.

Respond ONLY with valid JSON matching this exact schema (no markdown fences):
{
${if (weak.isNotEmpty()) "  \"coachKo\": \"\",\n" else ""}  "replyEn": "your natural English reply",
  "replyKo": "natural Korean translation of replyEn",
  "correction": {
    "originalEn": "what the learner said",
    "correctedEn": "more natural English sentence",
    "explanationKo": "one short Korean explanation",
    "slip": "TENSE",
    "sound": false${if (weak.isNotEmpty()) ",\n    \"weak\": 0" else ""}
  },
  "hints": ["short English hint 1", "short English hint 2"],
  "usedTargetExpressions": ["any target expression from the list that the learner used"]${if (weak.isNotEmpty()) ",\n  \"weakOk\": []" else ""}
}
""".trim()
    }

    fun formatUserTurnInput(userText: String, speechCandidates: List<String> = emptyList()): String {
        val unique = speechCandidates.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        return if (unique.size <= 1) {
            userText.trim()
        } else {
            "Learner speech candidates (pick the best fit): ${unique.joinToString(" | ")}"
        }
    }

    fun buildRequest(
        config: AiConfig,
        context: AiRoleplayContext,
        history: List<AiChatMessage>,
        userInput: String
    ): AiHttpRequestSpec {
        val systemPrompt = buildSystemPrompt(context)
        val model = config.model.trim().ifBlank { config.provider.defaultModel }
        val apiKey = config.apiKey.trim()

        return when (config.provider) {
            AiProvider.GEMINI -> {
                val base = config.baseUrl.trim().trimEnd('/').ifBlank { AiProvider.GEMINI.defaultBaseUrl }
                val url = "$base/models/$model:generateContent?key=$apiKey"
                val contents = buildJsonArray {
                    for (msg in history) {
                        add(buildJsonObject {
                            put("role", if (msg.isUser) "user" else "model")
                            put("parts", buildJsonArray {
                                add(buildJsonObject { put("text", msg.textEn) })
                            })
                        })
                    }
                    add(buildJsonObject {
                        put("role", "user")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", userInput) })
                        })
                    })
                }
                val body = buildJsonObject {
                    put("systemInstruction", buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", systemPrompt) })
                        })
                    })
                    put("contents", contents)
                    put("generationConfig", buildJsonObject {
                        put("temperature", 0.7)
                        put("maxOutputTokens", 800)
                        put("responseMimeType", "application/json")
                    })
                }
                AiHttpRequestSpec(
                    url = url,
                    headers = mapOf("Content-Type" to "application/json"),
                    bodyJson = body.toString()
                )
            }

            AiProvider.CLAUDE -> {
                val url = config.baseUrl.trim().ifBlank { AiProvider.CLAUDE.defaultBaseUrl }
                val messages = buildJsonArray {
                    for (msg in history) {
                        add(buildJsonObject {
                            put("role", if (msg.isUser) "user" else "assistant")
                            put("content", msg.textEn)
                        })
                    }
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", userInput)
                    })
                }
                val body = buildJsonObject {
                    put("model", model)
                    put("max_tokens", 800)
                    // 짧게 주고받는 회화라 생각 단계는 끄고 바로 답하게(빠른 답)
                    put("thinking", buildJsonObject { put("type", "disabled") })
                    put("system", systemPrompt)
                    put("messages", messages)
                }
                AiHttpRequestSpec(
                    url = url,
                    headers = mapOf(
                        "Content-Type" to "application/json",
                        "x-api-key" to apiKey,
                        "anthropic-version" to "2023-06-01"
                    ),
                    bodyJson = body.toString()
                )
            }

            AiProvider.PHONE -> error("폰 AI는 앱 안에서 바로 처리해요.")

            AiProvider.OPENAI_COMPAT -> {
                val url = config.baseUrl.trim().ifBlank { AiProvider.OPENAI_COMPAT.defaultBaseUrl }
                val messages = buildJsonArray {
                    add(buildJsonObject {
                        put("role", "system")
                        put("content", systemPrompt)
                    })
                    for (msg in history) {
                        add(buildJsonObject {
                            put("role", if (msg.isUser) "user" else "assistant")
                            put("content", msg.textEn)
                        })
                    }
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", userInput)
                    })
                }
                val body = buildJsonObject {
                    put("model", model)
                    put("temperature", 0.7)
                    put("max_tokens", 800)
                    put("messages", messages)
                }
                AiHttpRequestSpec(
                    url = url,
                    headers = mapOf(
                        "Content-Type" to "application/json",
                        "Authorization" to "Bearer $apiKey"
                    ),
                    bodyJson = body.toString()
                )
            }
        }
    }

    fun extractModelText(provider: AiProvider, rawHttpBody: String): String {
        val root = json.parseToJsonElement(rawHttpBody).jsonObject
        return when (provider) {
            AiProvider.GEMINI -> {
                val candidates = root["candidates"]?.jsonArray
                    ?: error("Gemini 응답에 candidates가 없습니다.")
                val first = candidates.firstOrNull()?.jsonObject
                    ?: error("Gemini 응답이 비어 있습니다.")
                val parts = first["content"]?.jsonObject?.get("parts")?.jsonArray
                    ?: error("Gemini 응답에 content.parts가 없습니다.")
                parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    .joinToString("\n")
                    .trim()
            }

            AiProvider.CLAUDE -> {
                val content = root["content"]?.jsonArray
                    ?: error("Claude 응답에 content가 없습니다.")
                content.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    .joinToString("\n")
                    .trim()
            }

            AiProvider.PHONE -> error("폰 AI는 앱 안에서 바로 처리해요.")

            AiProvider.OPENAI_COMPAT -> {
                val choices = root["choices"]?.jsonArray
                    ?: error("응답에 choices가 없습니다.")
                val first = choices.firstOrNull()?.jsonObject
                    ?: error("응답이 비어 있습니다.")
                first["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull?.trim()
                    ?: error("응답에 message.content가 없습니다.")
            }
        }
    }

    fun parseTurnResponse(
        modelText: String,
        targetExpressions: List<String> = emptyList(),
        userSpokenText: String = ""
    ): AiTurnResponse {
        val cleaned = stripCodeFence(modelText)
        // AI가 답 앞뒤에 설명을 붙여도 { ... } 부분만 골라 읽음
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        val jsonPart = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        val parsed = runCatching {
            val obj = json.parseToJsonElement(jsonPart).jsonObject
            val replyEn = obj["replyEn"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val replyKo = obj["replyKo"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val corrObj = obj["correction"] as? JsonObject
            val correction = corrObj?.let { c ->
                val orig = c["originalEn"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val fixed = c["correctedEn"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val exp = c["explanationKo"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                // 말하기에선 쉼표·마침표·대소문자·줄임말 차이는 지적하지 않음
                fun spoken(t: String) = t.lowercase()
                    .replace("’", "'")
                    .replace(Regex("\\b(i|you|we|they|he|she|it|that|there|what)'(m|re|s|ve|ll|d)\\b")) { m ->
                        m.groupValues[1] + " " + mapOf("m" to "am", "re" to "are", "s" to "is", "ve" to "have", "ll" to "will", "d" to "would")[m.groupValues[2]]
                    }
                    .replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
                val onlyPunct = orig.isNotBlank() && spoken(orig) == spoken(fixed)
                if (fixed.isNotBlank() && !onlyPunct && !fixed.equals(orig, ignoreCase = true)) {
                    val sound = c["sound"]?.jsonPrimitive?.contentOrNull == "true"
                    val slip = c["slip"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase()
                        ?.let { n -> com.englishroad.core.diagnose.EnSlip.of(n) }?.name ?: ""
                    AiCorrection(
                        originalEn = orig.ifBlank { userSpokenText },
                        correctedEn = fixed,
                        explanationKo = exp.ifBlank { "조금 더 자연스럽게 바꾼 표현이에요." },
                        slip = slip,
                        sound = sound,
                        weak = if (sound) 0 else c["weak"]?.jsonPrimitive?.contentOrNull?.trim()?.toIntOrNull() ?: 0
                    )
                } else null
            }
            val hints = (obj["hints"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
                ?.filter { it.isNotBlank() }
                ?.take(2)
                ?: emptyList()
            val usedFromAi = (obj["usedTargetExpressions"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
                ?.filter { it.isNotBlank() }
                ?: emptyList()

            val detected = detectUsedTargets(userSpokenText, targetExpressions)
            val mergedUsed = (usedFromAi + detected).distinct()

            AiTurnResponse(
                replyEn = replyEn.ifBlank { error("replyEn 없음") },
                replyKo = replyKo,
                correction = correction,
                hints = hints,
                usedTargetExpressions = mergedUsed,
                coachKo = if (correction?.sound == true) "" else obj["coachKo"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                weakOk = (obj["weakOk"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.removePrefix("W")?.toIntOrNull() }.orEmpty()
            )
        }.getOrNull()

        // 형식이 깨졌으면: "replyEn" 값만이라도 꺼내고, 그것도 없고 JSON 조각이 섞였으면 화면에 띄우지 않음
        val looseReply = Regex("\"replyEn\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(cleaned)
            ?.groupValues?.get(1)?.replace("\\\"", "\"")?.trim()
        val fallback = when {
            !looseReply.isNullOrBlank() -> looseReply
            start >= 0 -> ""
            else -> cleaned
        }
        return parsed ?: AiTurnResponse(
            replyEn = fallback.ifBlank { "Sorry, could you say that one more time?" },
            replyKo = "",
            correction = null,
            hints = emptyList(),
            usedTargetExpressions = detectUsedTargets(userSpokenText, targetExpressions)
        )
    }

    fun detectUsedTargets(userText: String, targetExpressions: List<String>): List<String> {
        if (userText.isBlank() || targetExpressions.isEmpty()) return emptyList()
        val normalizedUser = userText.lowercase().replace(Regex("[^a-z0-9'\\s]"), " ")
        return targetExpressions.filter { expr ->
            val corePhrase = expr
                .replace("~", "")
                .replace("...", "")
                .lowercase()
                .replace(Regex("[^a-z0-9'\\s]"), " ")
                .trim()
                .replace(Regex("\\s+"), " ")
            if (corePhrase.length < 3) return@filter false
            normalizedUser.contains(corePhrase)
        }
    }

    private fun stripCodeFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val lines = trimmed.lines()
        val body = lines.drop(1).dropLastWhile { it.trim().startsWith("```") }
        return body.joinToString("\n").trim()
    }
}

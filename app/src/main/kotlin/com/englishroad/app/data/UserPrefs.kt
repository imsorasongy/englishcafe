package com.englishroad.app.data

import android.content.Context
import com.englishroad.core.ai.AiConfig
import com.englishroad.core.ai.AiProvider
import com.englishroad.core.planner.StudyMinutes

class UserPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("english_road_prefs", Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(value) = prefs.edit().putBoolean("onboarding_done", value).apply()

    var currentStage: Int
        get() = prefs.getInt("current_stage", 1).coerceIn(1, 5)
        set(value) = prefs.edit().putInt("current_stage", value.coerceIn(1, 5)).apply()

    var studyMinutes: StudyMinutes
        get() = StudyMinutes.fromMinutes(prefs.getInt("study_minutes", 30))
        set(value) = prefs.edit().putInt("study_minutes", value.minutes).apply()

    var userName: String
        get() = prefs.getString("user_name", "") ?: ""
        set(value) = prefs.edit().putString("user_name", value.trim()).apply()

    var speechRate: Float
        get() = prefs.getFloat("speech_rate", 0.92f).coerceIn(0.65f, 1.3f)
        set(value) = prefs.edit().putFloat("speech_rate", value.coerceIn(0.65f, 1.3f)).apply()

    /** 레벨업 창을 마지막으로 보여 준 레벨 */
    /** 단어장(별표)에 넣은 단어 id */
    /** 외우는 방법을 바꿔 다시 익힌 카드: "id=날" 을 ;로. */
    var leechHandled: String
        get() = prefs.getString("leech_handled", "") ?: ""
        set(value) = prefs.edit().putString("leech_handled", value).apply()

    /** 약점 연습을 마친 날. */
    var practiceDay: Long
        get() = prefs.getLong("practice_day", 0L)
        set(value) = prefs.edit().putLong("practice_day", value).apply()

    var starredWords: Set<String>
        get() = prefs.getStringSet("starred_words", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("starred_words", value).apply()

    var lastSeenLevel: Int
        get() = prefs.getInt("last_seen_level", 1)
        set(value) = prefs.edit().putInt("last_seen_level", value).apply()

    var activeDayId: String?
        get() = prefs.getString("active_day_id", null)
        set(value) = prefs.edit().putString("active_day_id", value).apply()

    /** 지금 하루를 다 마친 날(또는 직접 고른 날). 이날이 지나야 다음 Day로 넘어감. */
    var dayHoldUntil: Long
        get() = prefs.getLong("day_hold_until", -1L)
        set(value) = prefs.edit().putLong("day_hold_until", value).apply()

    fun getAiConfig(): AiConfig {
        val providerName = prefs.getString("ai_provider", AiProvider.GEMINI.name) ?: AiProvider.GEMINI.name
        val provider = runCatching { AiProvider.valueOf(providerName) }.getOrDefault(AiProvider.GEMINI)
        val apiKey = prefs.getString("ai_api_key", "") ?: ""
        val baseUrl = prefs.getString("ai_base_url", provider.defaultBaseUrl) ?: provider.defaultBaseUrl
        // 예전 기본값(하이쿠 4.5)을 저장해 둔 경우 새 기본값으로
        val model = (prefs.getString("ai_model", provider.defaultModel) ?: provider.defaultModel)
            .let { if (it == "claude-haiku-4-5") provider.defaultModel else it }
        return AiConfig(
            provider = provider,
            apiKey = apiKey,
            baseUrl = baseUrl,
            model = model
        )
    }

    fun saveAiConfig(config: AiConfig) {
        prefs.edit()
            .putString("ai_provider", config.provider.name)
            .putString("ai_api_key", config.apiKey.trim())
            .putString("ai_base_url", config.baseUrl.trim())
            .putString("ai_model", config.model.trim())
            .apply()
    }

    fun resetLearningPrefs() {
        prefs.edit()
            .remove("active_day_id")
            .putInt("current_stage", 1)
            .apply()
    }
}

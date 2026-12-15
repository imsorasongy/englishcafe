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

    var activeDayId: String?
        get() = prefs.getString("active_day_id", null)
        set(value) = prefs.edit().putString("active_day_id", value).apply()

    fun getAiConfig(): AiConfig {
        val providerName = prefs.getString("ai_provider", AiProvider.GEMINI.name) ?: AiProvider.GEMINI.name
        val provider = runCatching { AiProvider.valueOf(providerName) }.getOrDefault(AiProvider.GEMINI)
        val apiKey = prefs.getString("ai_api_key", "") ?: ""
        val baseUrl = prefs.getString("ai_base_url", provider.defaultBaseUrl) ?: provider.defaultBaseUrl
        val model = prefs.getString("ai_model", provider.defaultModel) ?: provider.defaultModel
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

package dev.marlschu.klartext

import android.content.Context

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

object Prefs {
    private const val FILE = "klartext"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var targetLanguage: String
        get() = sp(App.appContext).getString("target_language", "German") ?: "German"
        set(v) = sp(App.appContext).edit().putString("target_language", v).apply()

    var backend: String
        get() = sp(App.appContext).getString("backend", "CPU") ?: "CPU"
        set(v) = sp(App.appContext).edit().putString("backend", v).apply()

    var modelUrl: String
        get() = sp(App.appContext).getString("model_url", "") ?: ""
        set(v) = sp(App.appContext).edit().putString("model_url", v).apply()

    var selectedModelId: String
        get() = sp(App.appContext).getString("selected_model_id", "") ?: ""
        set(v) = sp(App.appContext).edit().putString("selected_model_id", v).apply()

    var selectedSttModelId: String
        get() = sp(App.appContext).getString("selected_stt_model_id", VoiceModelCatalog.defaultSttId)
            ?: VoiceModelCatalog.defaultSttId
        set(v) = sp(App.appContext).edit().putString("selected_stt_model_id", v).apply()

    var selectedTtsModelId: String
        get() = sp(App.appContext).getString("selected_tts_model_id", VoiceModelCatalog.defaultTtsId)
            ?: VoiceModelCatalog.defaultTtsId
        set(v) = sp(App.appContext).edit().putString("selected_tts_model_id", v).apply()

    var voiceReplies: Boolean
        get() = sp(App.appContext).getBoolean("voice_replies", true)
        set(v) = sp(App.appContext).edit().putBoolean("voice_replies", v).apply()

    var speakExplanations: Boolean
        get() = sp(App.appContext).getBoolean("speak_explanations", false)
        set(v) = sp(App.appContext).edit().putBoolean("speak_explanations", v).apply()

    var thinkingEnabled: Boolean
        get() = sp(App.appContext).getBoolean("thinking_enabled", false)
        set(v) = sp(App.appContext).edit().putBoolean("thinking_enabled", v).apply()

    var voiceSpeed: Float
        get() = sp(App.appContext).getFloat("voice_speed", 1.0f).coerceIn(0.7f, 1.3f)
        set(v) = sp(App.appContext).edit().putFloat("voice_speed", v.coerceIn(0.7f, 1.3f)).apply()

    var themeMode: AppThemeMode
        get() = runCatching {
            AppThemeMode.valueOf(sp(App.appContext).getString("theme_mode", "SYSTEM") ?: "SYSTEM")
        }.getOrDefault(AppThemeMode.SYSTEM)
        set(v) = sp(App.appContext).edit().putString("theme_mode", v.name).apply()

    var dynamicColor: Boolean
        get() = sp(App.appContext).getBoolean("dynamic_color", true)
        set(v) = sp(App.appContext).edit().putBoolean("dynamic_color", v).apply()

    var amoledDark: Boolean
        get() = sp(App.appContext).getBoolean("amoled_dark", false)
        set(v) = sp(App.appContext).edit().putBoolean("amoled_dark", v).apply()

    var reducedMotion: Boolean
        get() = sp(App.appContext).getBoolean("reduced_motion", false)
        set(v) = sp(App.appContext).edit().putBoolean("reduced_motion", v).apply()
}

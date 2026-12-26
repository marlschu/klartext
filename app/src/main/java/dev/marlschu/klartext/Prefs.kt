package dev.marlschu.klartext

import android.content.Context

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

    var voiceReplies: Boolean
        get() = sp(App.appContext).getBoolean("voice_replies", true)
        set(v) = sp(App.appContext).edit().putBoolean("voice_replies", v).apply()
}

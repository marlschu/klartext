package dev.marlschu.klartext

import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession

class KlarTextVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
        setDisabledShowContext(
            VoiceInteractionSession.SHOW_WITH_ASSIST or
                VoiceInteractionSession.SHOW_WITH_SCREENSHOT,
        )
    }
}

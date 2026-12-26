package dev.marlschu.klartext

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.view.View
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy

class KlarTextVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle): VoiceInteractionSession =
        KlarTextVoiceInteractionSession(this)
}

class KlarTextVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {

    private val sessionContext = context
    private var controller: VoiceAssistantController? = null
    private var composeView: ComposeView? = null

    init {
        setTheme(R.style.Theme_KlarText_Assistant)
    }

    override fun onCreateContentView(): View {
        val voiceController = VoiceAssistantController(sessionContext).also { controller = it }
        return ComposeView(sessionContext).also { view ->
            view.setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnDetachedFromWindow,
            )
            view.setContent {
                VoiceAssistantScreen(
                    controller = voiceController,
                    onClose = { finish() },
                    onOpenSetup = {
                        startVoiceActivity(
                            Intent(sessionContext, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                        finish()
                    },
                )
            }
            composeView = view
        }
    }

    override fun onHide() {
        controller?.stop()
    }

    override fun onBackPressed() {
        finish()
    }

    override fun onDestroy() {
        composeView?.disposeComposition()
        controller?.close()
        super.onDestroy()
    }
}

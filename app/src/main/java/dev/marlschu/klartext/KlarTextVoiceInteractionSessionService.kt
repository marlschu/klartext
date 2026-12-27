package dev.marlschu.klartext

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner

class KlarTextVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle): VoiceInteractionSession =
        KlarTextVoiceInteractionSession(this)
}

class KlarTextVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {

    private val sessionContext = context
    private val lifecycleOwner = SessionLifecycleOwner()
    private var controller: VoiceAssistantController? = null
    private var composeView: ComposeView? = null

    init {
        setTheme(R.style.Theme_KlarText_Assistant)
    }

    override fun onCreateContentView(): View {
        configureInputWindow()
        val voiceController = VoiceAssistantController(sessionContext).also { controller = it }
        return ComposeView(sessionContext).also { view ->
            view.isFocusable = true
            view.isFocusableInTouchMode = true
            view.setViewTreeLifecycleOwner(lifecycleOwner)
            view.setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed,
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
            lifecycleOwner.registry.currentState = Lifecycle.State.RESUMED
        }
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        configureInputWindow()
        lifecycleOwner.registry.currentState = Lifecycle.State.RESUMED
    }

    private fun configureInputWindow() {
        getWindow().window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED,
        )
    }

    override fun onHide() {
        controller?.stop()
        lifecycleOwner.registry.currentState = Lifecycle.State.STARTED
    }

    override fun onBackPressed() {
        finish()
    }

    override fun onDestroy() {
        lifecycleOwner.registry.currentState = Lifecycle.State.DESTROYED
        composeView?.disposeComposition()
        controller?.close()
        super.onDestroy()
    }
}

private class SessionLifecycleOwner : LifecycleOwner {
    val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle
        get() = registry
}

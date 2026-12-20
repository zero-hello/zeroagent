package me.rerere.zeroagent.voice

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import androidx.lifecycle.*
import androidx.savedstate.*
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.ui.components.ui.ChatPrivacy
import me.rerere.zeroagent.ui.pages.quickchat.VisualQuestionActivity
import me.rerere.zeroagent.ui.theme.ZeroAgentTheme
import org.koin.android.ext.android.inject

class ZeroVoiceInteractionSessionService : VoiceInteractionSessionService() {
    private val chat: ChatService by inject()
    override fun onNewSession(args: Bundle?) = ZeroVoiceInteractionSession(this, chat)
}

class ZeroVoiceInteractionSession(context: Context, private val chat: ChatService) :
    VoiceInteractionSession(context), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val controller = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val viewModelStore = ViewModelStore()
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
    private var content: ComposeView? = null
    private var turn by mutableStateOf<VoiceTurn?>(null)
    private var showing = false
    override fun onCreate() {
        controller.performAttach()
        controller.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
        super.onCreate()
    }
    private fun View.installOwners() {
        setViewTreeLifecycleOwner(this@ZeroVoiceInteractionSession)
        setViewTreeViewModelStoreOwner(this@ZeroVoiceInteractionSession)
        setViewTreeSavedStateRegistryOwner(this@ZeroVoiceInteractionSession)
    }
    override fun onCreateContentView(): View {
        window?.window?.let { w ->
            w.decorView.installOwners()
            w.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            WindowCompat.setDecorFitsSystemWindows(w, false)
        }
        return ComposeView(context).apply {
            installOwners()
            content = this
            setContent {
                ZeroAgentTheme {
                    VoicePanel(turn, onHide = { hide() }, camera = {
                        hide()
                        runCatching { context.startActivity(Intent(context, VisualQuestionActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    })
                }
            }
        }
    }
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        VoiceGate.owner?.sessionShown() ?: VoiceGate.visible(true)
        showing = true
        registry.currentState = Lifecycle.State.RESUMED
        turn?.close()
        val locked = context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == true || ChatPrivacy.appLocked(context)
        turn = if (locked) null else VoiceTurn(context, chat).also { it.listen() }
    }
    override fun onBackPressed() = hide()
    override fun onCloseSystemDialogs() = hide()
    override fun onLockscreenShown() = hide()
    private fun releaseTurn() {
        if (!showing) return
        showing = false
        turn?.close()
        turn = null
        registry.currentState = Lifecycle.State.CREATED
        VoiceGate.visible(false)
    }
    override fun onHide() { releaseTurn(); super.onHide() }
    override fun onDestroy() {
        releaseTurn()
        content?.disposeComposition()
        content = null
        registry.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
        super.onDestroy()
    }
}

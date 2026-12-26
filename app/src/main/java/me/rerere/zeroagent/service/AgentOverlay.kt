package me.rerere.zeroagent.service

import androidx.lifecycle.*
import androidx.savedstate.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.mochi.AppStyle
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.theme.MochiTheme

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import me.rerere.zeroagent.R
import me.rerere.zeroagent.utils.zeroAgentLocalizedContext

/** A touchable capsule for the active phone operation; pausing cancels the owning run first. */
object AgentOverlay {
    private val handler = Handler(Looper.getMainLooper())
    private class WindowOwner : SavedStateRegistryOwner, ViewModelStoreOwner {
        val registry = LifecycleRegistry(this)
        private val controller = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore = ViewModelStore()
        override val savedStateRegistry get() = controller.savedStateRegistry
        init {
            controller.performAttach()
            controller.performRestore(null)
            registry.currentState = Lifecycle.State.CREATED
        }
        fun release() {
            registry.currentState = Lifecycle.State.DESTROYED
            viewModelStore.clear()
        }
    }
    private var windowOwner: WindowOwner? = null
    private var view: ComposeView? = null
    private val title = mutableStateOf("")
    private var owner: Any? = null
    private var pauseAction: (() -> Unit)? = null
    fun canShow(context: Context) = Settings.canDrawOverlays(context)

    fun show(context: Context, text: String? = null, owner: Any? = null, onPause: () -> Unit = {}) {
        val app = context.applicationContext
        if (!canShow(app)) return
        handler.post {
            val localized = app.zeroAgentLocalizedContext()
            this.owner = owner; pauseAction = onPause
            val label = text ?: localized.getString(R.string.zeroagent_voice_agent_working)
            title.value = label
            if (view != null) return@post
            val wm = app.getSystemService(WindowManager::class.java)
            val density = app.resources.displayMetrics.density
            val night = localized.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            val tree = WindowOwner()
            val pill = ComposeView(localized).apply {
                setViewTreeLifecycleOwner(tree)
                setViewTreeSavedStateRegistryOwner(tree)
                setViewTreeViewModelStoreOwner(tree)
                setContent {
                    AppStyle(isDark = night == Configuration.UI_MODE_NIGHT_YES) {
                        MochiSurface(shape = MochiTheme.shapes.full) {
                            Row(Modifier.padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(title.value, Modifier.widthIn(max = 200.dp), maxLines = 2,
                                    overflow = TextOverflow.Ellipsis, style = MochiTheme.textStyles.bodySmall)
                                MochiButton(minHeight = MochiButtonDefaults.IconSizeSmall, onClick = {
                                    val current = this@AgentOverlay.owner
                                    runCatching { pauseAction?.invoke() }
                                    hide(app, current)
                                    val intent = app.packageManager.getLaunchIntentForPackage(app.packageName)
                                    if (intent != null) runCatching {
                                        app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                                    }
                                }) { Text(localized.getString(R.string.zeroagent_voice_pause_agent), color = MochiTheme.colorScheme.onPrimary) }
                            }
                        }
                    }
                }
            }
            val params = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = (48*density).toInt()
            }
            runCatching { wm.addView(pill, params) }.onSuccess {
                windowOwner = tree
                view = pill
                tree.registry.currentState = Lifecycle.State.RESUMED
            }.onFailure {
                pill.disposeComposition()
                tree.release()
                title.value = ""; pauseAction = null; this.owner = null
            }
        }
    }
    fun hide(context: Context, owner: Any? = null) {
        handler.post {
            if (owner != null && this.owner !== owner) return@post
            view?.let { runCatching { context.applicationContext.getSystemService(WindowManager::class.java).removeViewImmediate(it) } }
            view?.disposeComposition()
            windowOwner?.release()
            windowOwner = null
            view = null; title.value = ""; this.owner = null; pauseAction = null
        }
    }
}

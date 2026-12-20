package me.rerere.zeroagent.voice

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.voice.VoiceInteractionService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal object AssistantRole {
    fun selected(context: Context): Boolean {
        val component = ComponentName(context, ZeroVoiceInteractionService::class.java)
        val bound = runCatching { VoiceInteractionService.isActiveService(context, component) }.getOrDefault(false)
        val manager = context.getSystemService(RoleManager::class.java)
        return if (manager?.isRoleAvailable(RoleManager.ROLE_ASSISTANT) == true) {
            manager.isRoleHeld(RoleManager.ROLE_ASSISTANT) && bound
        } else bound || Settings.Secure.getString(context.contentResolver, "voice_interaction_service")
            ?.let(ComponentName::unflattenFromString) == component
    }
    fun open(context: Context) {
        val manager = context.getSystemService(RoleManager::class.java)
        val intents = buildList {
            if (manager?.isRoleAvailable(RoleManager.ROLE_ASSISTANT) == true && !manager.isRoleHeld(RoleManager.ROLE_ASSISTANT))
                add(manager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT))
            add(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
            add(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in intents) if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
}

internal fun Context.canRecord() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

internal class VoiceSettings private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("hey_zero_v1", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(VoiceOptions(prefs.getBoolean("standby", false),
        prefs.getInt("percent", 70), prefs.getBoolean("pulse", true), prefs.getInt("silence", 1000),
        prefs.getBoolean("male", false), prefs.getFloat("rate", 1f)).normalized())
    val options = current.asStateFlow()
    fun change(block: VoiceOptions.() -> VoiceOptions) {
        val next = current.value.block().normalized()
        current.value = next
        prefs.edit().putBoolean("standby", next.standby).putInt("percent", next.threshold)
            .putBoolean("pulse", next.vibrate).putInt("silence", next.silenceMs)
            .putBoolean("male", next.male).putFloat("rate", next.rate).apply()
    }
    companion object {
        @Volatile private var instance: VoiceSettings? = null
        fun get(c: Context) = instance ?: synchronized(this) {
            instance ?: VoiceSettings(c.applicationContext).also { instance = it }
        }
    }
}

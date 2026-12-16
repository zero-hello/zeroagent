package me.rerere.zeroagent.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager

/** One snapshot shared by the live monitor and model admission control. */
data class DeviceResources(
    val availableBytes: Long,
    val heapBytes: Long,
    val batteryCelsius: Float?,
    val thermalStatus: Int,
) {
    companion object {
        fun read(context: Context): DeviceResources {
            val app = context.applicationContext
            val memory = ActivityManager.MemoryInfo()
            app.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
            val battery = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val raw = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            val runtime = Runtime.getRuntime()
            return DeviceResources(
                memory.availMem, runtime.totalMemory() - runtime.freeMemory(),
                raw?.takeIf { it in -500..1200 }?.div(10f),
                app.getSystemService(PowerManager::class.java).currentThermalStatus,
            )
        }
    }
}

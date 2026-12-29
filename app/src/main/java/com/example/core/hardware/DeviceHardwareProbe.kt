package com.example.core.hardware

import android.app.ActivityManager
import android.content.Context
import com.example.domain.model.DeviceHardwareProfile

/**
 * Reads live device RAM and CPU core count via Android ActivityManager and Runtime
 * so the Model Router can incorporate actual local hardware headroom.
 */
object DeviceHardwareProbe {
    fun inspect(context: Context): DeviceHardwareProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val totalMb = (info.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        val availMb = (info.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        return DeviceHardwareProfile(
            totalRamMb = totalMb,
            availableRamMb = availMb,
            cpuCores = cores,
            isLowMemory = info.lowMemory || totalMb < 4_000L
        )
    }
}

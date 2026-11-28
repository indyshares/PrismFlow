package com.example.engine

import android.app.ActivityManager
import android.content.Context
import com.example.data.model.MemoryPressureLevel
import com.example.data.model.MemoryTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MemoryMonitor(context: Context) {
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _telemetry = MutableStateFlow(sampleTelemetry(userMaxConcurrency = 2, memoryGuardEnabled = true))
    val telemetry: StateFlow<MemoryTelemetry> = _telemetry.asStateFlow()

    @Volatile
    private var latestUserMaxConcurrency: Int = 2

    @Volatile
    private var latestMemoryGuardEnabled: Boolean = true

    init {
        scope.launch {
            while (isActive) {
                _telemetry.value = sampleTelemetry(latestUserMaxConcurrency, latestMemoryGuardEnabled)
                delay(1500L)
            }
        }
    }

    fun updatePolicy(userMaxConcurrency: Int, memoryGuardEnabled: Boolean) {
        latestUserMaxConcurrency = userMaxConcurrency.coerceIn(1, 3)
        latestMemoryGuardEnabled = memoryGuardEnabled
        _telemetry.value = sampleTelemetry(latestUserMaxConcurrency, latestMemoryGuardEnabled)
    }

    fun sampleNow(): MemoryTelemetry {
        val snapshot = sampleTelemetry(latestUserMaxConcurrency, latestMemoryGuardEnabled)
        _telemetry.value = snapshot
        return snapshot
    }

    private fun sampleTelemetry(userMaxConcurrency: Int, memoryGuardEnabled: Boolean): MemoryTelemetry {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val availRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(1L)
        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)

        val runtime = Runtime.getRuntime()
        val usedHeapBytes = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        val maxHeapBytes = runtime.maxMemory().coerceAtLeast(1L)
        val usedHeapMb = usedHeapBytes / (1024L * 1024L)
        val maxHeapMb = maxHeapBytes / (1024L * 1024L)
        val heapRatio = usedHeapBytes.toDouble() / maxHeapBytes.toDouble()

        val pressureLevel = when {
            memInfo.lowMemory || availRamMb < 180L || heapRatio > 0.86 -> MemoryPressureLevel.CRITICAL
            availRamMb < 420L || heapRatio > 0.72 -> MemoryPressureLevel.HIGH
            availRamMb < 850L || heapRatio > 0.58 -> MemoryPressureLevel.MODERATE
            else -> MemoryPressureLevel.OPTIMAL
        }

        val effectiveConcurrency = if (!memoryGuardEnabled) {
            userMaxConcurrency
        } else {
            when (pressureLevel) {
                MemoryPressureLevel.CRITICAL -> 0
                MemoryPressureLevel.HIGH -> 1
                MemoryPressureLevel.MODERATE -> userMaxConcurrency.coerceAtMost(2)
                MemoryPressureLevel.OPTIMAL -> userMaxConcurrency
            }
        }

        // Room persists up to 100 queued jobs on disk with minimal RAM; however on low-RAM devices
        // we compute adaptive headroom guidance so users understand safe capacity.
        val safeQueueHeadroom = when {
            totalRamMb < 1600L -> 40
            totalRamMb < 2600L -> 75
            else -> 100
        }

        return MemoryTelemetry(
            availRamMb = availRamMb,
            totalRamMb = totalRamMb,
            usedHeapMb = usedHeapMb,
            maxHeapMb = maxHeapMb,
            isSystemLowMemory = memInfo.lowMemory,
            pressureLevel = pressureLevel,
            effectiveConcurrency = effectiveConcurrency,
            safeQueueHeadroom = safeQueueHeadroom
        )
    }
}

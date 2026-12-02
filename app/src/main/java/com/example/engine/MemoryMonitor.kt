package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecList
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import android.os.PowerManager
import android.os.Process
import com.example.data.model.GpuVendor
import com.example.data.model.MemoryPressureLevel
import com.example.data.model.MemoryTelemetry
import com.example.data.model.RenderComputeMode
import com.example.data.model.computeDeviceMaxWorkers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class MemoryMonitor(context: Context) {
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val cpuCores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    private val gpuProbe: GpuProbeResult by lazy { probeHardwareGpuCodecsAndGl() }

    private var prevProcCpuMs = Process.getElapsedCpuTime()
    private var prevWallClockMs = System.currentTimeMillis()
    private var prevSysTotalJiffies = -1L
    private var prevSysIdleJiffies = -1L

    @Volatile
    private var latestUserMaxConcurrency: Int = 2

    @Volatile
    private var latestMemoryGuardEnabled: Boolean = true

    @Volatile
    private var latestCpuGuardEnabled: Boolean = true

    @Volatile
    private var latestGpuGuardEnabled: Boolean = true

    @Volatile
    private var latestRenderMode: RenderComputeMode = RenderComputeMode.AUTO

    @Volatile
    private var activeDownloadWorkers: Int = 0

    @Volatile
    private var activeRenderWorkers: Int = 0

    private val _telemetry = MutableStateFlow(sampleTelemetry())
    val telemetry: StateFlow<MemoryTelemetry> = _telemetry.asStateFlow()

    init {
        scope.launch {
            while (isActive) {
                _telemetry.value = sampleTelemetry()
                delay(1500L)
            }
        }
    }

    fun updatePolicy(
        userMaxConcurrency: Int,
        memoryGuardEnabled: Boolean,
        cpuGuardEnabled: Boolean = latestCpuGuardEnabled,
        gpuGuardEnabled: Boolean = latestGpuGuardEnabled,
        renderComputeMode: RenderComputeMode = latestRenderMode
    ) {
        val deviceMax = sampleDeviceMaxWorkers()
        latestUserMaxConcurrency = userMaxConcurrency.coerceIn(1, deviceMax)
        latestMemoryGuardEnabled = memoryGuardEnabled
        latestCpuGuardEnabled = cpuGuardEnabled
        latestGpuGuardEnabled = gpuGuardEnabled
        latestRenderMode = renderComputeMode
        _telemetry.value = sampleTelemetry()
    }

    fun updateActiveWorkload(downloadWorkers: Int, renderWorkers: Int) {
        activeDownloadWorkers = downloadWorkers.coerceAtLeast(0)
        activeRenderWorkers = renderWorkers.coerceAtLeast(0)
    }

    fun sampleNow(): MemoryTelemetry {
        val snapshot = sampleTelemetry()
        _telemetry.value = snapshot
        return snapshot
    }

    private fun sampleDeviceMaxWorkers(): Int {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        return computeDeviceMaxWorkers(cpuCores, totalRamMb)
    }

    private fun sampleTelemetry(): MemoryTelemetry {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val availRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(1L)
        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        val deviceMaxWorkers = computeDeviceMaxWorkers(cpuCores, totalRamMb)

        val runtime = Runtime.getRuntime()
        val usedHeapBytes = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        val maxHeapBytes = runtime.maxMemory().coerceAtLeast(1L)
        val usedHeapMb = usedHeapBytes / (1024L * 1024L)
        val maxHeapMb = maxHeapBytes / (1024L * 1024L)
        val heapRatio = usedHeapBytes.toDouble() / maxHeapBytes.toDouble()

        val ramPressure = when {
            memInfo.lowMemory || availRamMb < 180L || heapRatio > 0.86 -> MemoryPressureLevel.CRITICAL
            availRamMb < 420L || heapRatio > 0.72 -> MemoryPressureLevel.HIGH
            availRamMb < 850L || heapRatio > 0.58 -> MemoryPressureLevel.MODERATE
            else -> MemoryPressureLevel.OPTIMAL
        }

        val thermalCode = sampleThermalStatus()
        val thermalLabel = when {
            thermalCode >= 4 -> "Critical Heat"
            thermalCode == 3 -> "Throttled"
            thermalCode == 2 -> "Warm"
            thermalCode == 1 -> "Light"
            else -> "Normal"
        }

        val cpuLoadPercent = sampleCpuLoadPercent(thermalCode)
        val cpuPressure = when {
            thermalCode >= 4 || cpuLoadPercent >= 90 -> MemoryPressureLevel.CRITICAL
            thermalCode == 3 || cpuLoadPercent >= 74 -> MemoryPressureLevel.HIGH
            thermalCode == 2 || cpuLoadPercent >= 54 -> MemoryPressureLevel.MODERATE
            else -> MemoryPressureLevel.OPTIMAL
        }

        val (gpuLoadPercent, gpuClockMhz) = sampleGpuMetrics(thermalCode, gpuProbe.vendor)
        val gpuPressure = when {
            !gpuProbe.hasHardwareGpu -> MemoryPressureLevel.MODERATE
            thermalCode >= 4 || gpuLoadPercent >= 90 -> MemoryPressureLevel.CRITICAL
            thermalCode == 3 || gpuLoadPercent >= 75 -> MemoryPressureLevel.HIGH
            thermalCode == 2 || gpuLoadPercent >= 55 -> MemoryPressureLevel.MODERATE
            else -> MemoryPressureLevel.OPTIMAL
        }

        val userCap = latestUserMaxConcurrency.coerceIn(1, deviceMaxWorkers)

        val ramAllowed = if (!latestMemoryGuardEnabled) {
            userCap
        } else {
            when (ramPressure) {
                MemoryPressureLevel.CRITICAL -> 0
                MemoryPressureLevel.HIGH -> 1
                MemoryPressureLevel.MODERATE -> userCap.coerceAtMost(maxOf(2, (deviceMaxWorkers * 2) / 3))
                MemoryPressureLevel.OPTIMAL -> userCap
            }
        }

        val cpuAllowed = if (!latestCpuGuardEnabled) {
            userCap
        } else {
            when (cpuPressure) {
                MemoryPressureLevel.CRITICAL -> 0
                MemoryPressureLevel.HIGH -> maxOf(1, userCap / 3)
                MemoryPressureLevel.MODERATE -> userCap.coerceAtMost(maxOf(2, (deviceMaxWorkers * 3) / 4))
                MemoryPressureLevel.OPTIMAL -> userCap
            }
        }

        val activeComputeTarget = resolveRenderTarget(cpuPressure, gpuPressure)

        val gpuAllowed = if (!latestGpuGuardEnabled || activeComputeTarget == RenderComputeMode.CPU) {
            userCap
        } else {
            when (gpuPressure) {
                MemoryPressureLevel.CRITICAL -> 1
                MemoryPressureLevel.HIGH -> maxOf(1, userCap / 2)
                MemoryPressureLevel.MODERATE -> userCap.coerceAtMost(maxOf(2, (deviceMaxWorkers * 3) / 4))
                MemoryPressureLevel.OPTIMAL -> userCap
            }
        }

        val effectiveConcurrency = minOf(userCap, ramAllowed, cpuAllowed, gpuAllowed).coerceIn(0, userCap)

        val baseThreads = when (activeComputeTarget) {
            RenderComputeMode.GPU -> 2
            RenderComputeMode.HYBRID -> maxOf(2, cpuCores / 2)
            RenderComputeMode.CPU -> maxOf(2, (cpuCores * 3) / 4)
            RenderComputeMode.AUTO -> maxOf(2, cpuCores / 2)
        }
        val guardedFfmpegThreads = if (!latestCpuGuardEnabled) {
            baseThreads.coerceIn(1, cpuCores)
        } else {
            when (cpuPressure) {
                MemoryPressureLevel.CRITICAL -> 1
                MemoryPressureLevel.HIGH -> minOf(baseThreads, maxOf(2, cpuCores / 3))
                MemoryPressureLevel.MODERATE -> minOf(baseThreads, maxOf(2, cpuCores / 2))
                MemoryPressureLevel.OPTIMAL -> baseThreads.coerceIn(1, cpuCores)
            }
        }

        val overallGuardPressure = maxOf(ramPressure, cpuPressure, gpuPressure)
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
            pressureLevel = overallGuardPressure,
            effectiveConcurrency = effectiveConcurrency,
            safeQueueHeadroom = safeQueueHeadroom,
            cpuCores = cpuCores,
            cpuLoadPercent = cpuLoadPercent,
            cpuPressure = cpuPressure,
            gpuName = gpuProbe.label,
            gpuVendor = gpuProbe.vendor,
            gpuClockMhz = gpuClockMhz,
            gpuProfileHint = gpuProbe.profileHint,
            hasHardwareGpu = gpuProbe.hasHardwareGpu,
            gpuLoadPercent = gpuLoadPercent,
            gpuPressure = gpuPressure,
            thermalStatusLabel = thermalLabel,
            deviceMaxWorkers = deviceMaxWorkers,
            recommendedFfmpegThreads = guardedFfmpegThreads,
            activeRenderTarget = activeComputeTarget
        )
    }

    private fun resolveRenderTarget(
        cpuPressure: MemoryPressureLevel,
        gpuPressure: MemoryPressureLevel
    ): RenderComputeMode {
        return when (latestRenderMode) {
            RenderComputeMode.CPU -> RenderComputeMode.CPU
            RenderComputeMode.GPU -> {
                if (latestGpuGuardEnabled && (!gpuProbe.hasHardwareGpu || gpuPressure == MemoryPressureLevel.CRITICAL)) {
                    RenderComputeMode.CPU
                } else {
                    RenderComputeMode.GPU
                }
            }
            RenderComputeMode.HYBRID -> {
                when {
                    !gpuProbe.hasHardwareGpu -> RenderComputeMode.CPU
                    latestGpuGuardEnabled && gpuPressure == MemoryPressureLevel.CRITICAL -> RenderComputeMode.CPU
                    latestCpuGuardEnabled && cpuPressure == MemoryPressureLevel.CRITICAL && gpuPressure <= MemoryPressureLevel.MODERATE -> RenderComputeMode.GPU
                    else -> RenderComputeMode.HYBRID
                }
            }
            RenderComputeMode.AUTO -> {
                when {
                    !gpuProbe.hasHardwareGpu -> RenderComputeMode.CPU
                    latestGpuGuardEnabled && gpuPressure >= MemoryPressureLevel.HIGH -> RenderComputeMode.CPU
                    latestCpuGuardEnabled && cpuPressure >= MemoryPressureLevel.HIGH && gpuPressure <= MemoryPressureLevel.MODERATE -> RenderComputeMode.GPU
                    else -> RenderComputeMode.HYBRID
                }
            }
        }
    }

    private fun sampleThermalStatus(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return runCatching { powerManager?.currentThermalStatus ?: 0 }.getOrDefault(0)
        }
        return 0
    }

    private fun sampleCpuLoadPercent(thermalCode: Int): Int {
        readProcStatPercent()?.let { sysLoad ->
            return ((sysLoad + thermalCode * 8).coerceIn(1, 100))
        }

        val nowWall = System.currentTimeMillis()
        val nowCpu = Process.getElapsedCpuTime()
        val wallDelta = (nowWall - prevWallClockMs).coerceAtLeast(1L)
        val cpuDelta = (nowCpu - prevProcCpuMs).coerceAtLeast(0L)
        prevWallClockMs = nowWall
        prevProcCpuMs = nowCpu

        val procUsage = ((cpuDelta.toDouble() / (wallDelta * cpuCores).toDouble()) * 100.0).toInt()
        val freqScalingPct = readCpuFreqScalingPercent()
        val activeBoost = (activeDownloadWorkers * 7) + (activeRenderWorkers * 14) + (thermalCode * 10)
        return maxOf(procUsage, (freqScalingPct * 0.35f).toInt() + activeBoost).coerceIn(4, 100)
    }

    private fun readProcStatPercent(): Int? = runCatching {
        val statLine = File("/proc/stat").bufferedReader().use { it.readLine() } ?: return@runCatching null
        if (!statLine.startsWith("cpu ")) return@runCatching null
        val parts = statLine.trim().split(Regex("""\s+""")).drop(1).mapNotNull { it.toLongOrNull() }
        if (parts.size < 4) return@runCatching null
        val idle = parts[3] + parts.getOrElse(4) { 0L }
        val total = parts.sum()
        val prevTotal = prevSysTotalJiffies
        val prevIdle = prevSysIdleJiffies
        prevSysTotalJiffies = total
        prevSysIdleJiffies = idle
        if (prevTotal < 0L || total <= prevTotal) return@runCatching null
        val dTotal = total - prevTotal
        val dIdle = (idle - prevIdle).coerceAtLeast(0L)
        (((dTotal - dIdle).toDouble() / dTotal.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }.getOrNull()

    private fun readCpuFreqScalingPercent(): Int = runCatching {
        val curFile = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")
        val maxFile = File("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq")
        if (!curFile.exists() || !maxFile.exists()) return@runCatching 25
        val cur = curFile.readText().trim().toLongOrNull() ?: return@runCatching 25
        val max = maxFile.readText().trim().toLongOrNull()?.coerceAtLeast(1L) ?: return@runCatching 25
        ((cur.toDouble() / max.toDouble()) * 100.0).toInt().coerceIn(5, 100)
    }.getOrDefault(25)

    private fun sampleGpuMetrics(thermalCode: Int, vendor: GpuVendor): Pair<Int, Int> {
        var clockMhz = 0

        // 1) Qualcomm Adreno sysfs metrics
        if (vendor == GpuVendor.ADRENO || File("/sys/class/kgsl/kgsl-3d0").exists()) {
            clockMhz = runCatching {
                val freqFile = File("/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq")
                if (freqFile.exists()) (freqFile.readText().trim().toLongOrNull() ?: 0L).div(1_000_000L).toInt() else 0
            }.getOrDefault(0)

            val kgslBusy = runCatching {
                val file = File("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage")
                if (file.exists()) file.readText().replace("%", "").trim().toIntOrNull() else null
            }.getOrNull()
            if (kgslBusy != null) {
                return ((kgslBusy + thermalCode * 8).coerceIn(1, 100)) to clockMhz
            }
        }

        // 2) ARM Mali sysfs metrics (mali0 utilization or devfreq mali node)
        if (vendor == GpuVendor.MALI || File("/sys/class/misc/mali0").exists()) {
            val maliUtil = runCatching {
                val utilFile = File("/sys/class/misc/mali0/device/utilization")
                if (utilFile.exists()) {
                    utilFile.readText().trim().toIntOrNull()
                } else {
                    val devfreqDirs = File("/sys/class/devfreq").listFiles { f ->
                        f.isDirectory && (f.name.contains("mali", ignoreCase = true) || f.name.contains("gpu", ignoreCase = true))
                    }
                    val firstNode = devfreqDirs?.firstOrNull()
                    val freq = firstNode?.let { File(it, "cur_freq") }
                    if (freq != null && freq.exists()) {
                        val rawHz = freq.readText().trim().toLongOrNull() ?: 0L
                        clockMhz = (rawHz / 1_000_000L).toInt()
                    }
                    val loadFile = firstNode?.let { File(it, "load") }
                    if (loadFile != null && loadFile.exists()) {
                        loadFile.readText().substringBefore('@').trim().toIntOrNull()
                    } else null
                }
            }.getOrNull()
            if (maliUtil != null) {
                return ((maliUtil + thermalCode * 8).coerceIn(1, 100)) to clockMhz
            }
        }

        val gpuRenderContribution = if (latestRenderTargetUsesGpu()) activeRenderWorkers * 20 else 0
        val estimatedLoad = (6 + gpuRenderContribution + activeDownloadWorkers * 3 + thermalCode * 12).coerceIn(2, 100)
        return estimatedLoad to clockMhz
    }

    private fun latestRenderTargetUsesGpu(): Boolean {
        return latestRenderMode == RenderComputeMode.GPU ||
            latestRenderMode == RenderComputeMode.HYBRID ||
            latestRenderMode == RenderComputeMode.AUTO
    }

    private data class GpuProbeResult(
        val hasHardwareGpu: Boolean,
        val vendor: GpuVendor,
        val label: String,
        val profileHint: String
    )

    private fun probeHardwareGpuCodecsAndGl(): GpuProbeResult {
        val glRenderer = queryEglRendererString().orEmpty()
        val glLower = glRenderer.lowercase()

        val codecInfos = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos }.getOrDefault(emptyArray())
        val hwVideoCodecs = codecInfos.filter { info ->
            val isVideo = info.supportedTypes.any { it.startsWith("video/", ignoreCase = true) }
            if (!isVideo) return@filter false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                val lower = info.name.lowercase()
                !lower.startsWith("omx.google.") && !lower.startsWith("c2.android.")
            }
        }

        val codecNames = hwVideoCodecs.joinToString(" ") { it.name.lowercase() }
        val hasAdrenoKernel = File("/sys/class/kgsl/kgsl-3d0").exists()
        val hasMaliKernel = File("/sys/class/misc/mali0").exists()

        val detectedVendor = when {
            glLower.contains("adreno") || hasAdrenoKernel || codecNames.contains("qti") || codecNames.contains("qcom") ->
                GpuVendor.ADRENO
            glLower.contains("mali") || glLower.contains("immortalis") || hasMaliKernel ||
                codecNames.contains("mtk") || codecNames.contains("exynos") || codecNames.contains("arm") ->
                GpuVendor.MALI
            glLower.contains("powervr") || glLower.contains("rogue") ->
                GpuVendor.POWERVR
            hwVideoCodecs.isEmpty() ->
                GpuVendor.SOFTWARE
            else ->
                GpuVendor.OTHER
        }

        val label = when {
            glRenderer.isNotBlank() && detectedVendor == GpuVendor.ADRENO -> "$glRenderer • c2.qti HW"
            glRenderer.isNotBlank() && detectedVendor == GpuVendor.MALI -> "$glRenderer • Mali HW"
            detectedVendor == GpuVendor.ADRENO -> "Qualcomm Adreno • c2.qti HW (${hwVideoCodecs.size})"
            detectedVendor == GpuVendor.MALI -> "ARM Mali • MTK/ARM HW (${hwVideoCodecs.size})"
            detectedVendor == GpuVendor.POWERVR -> "PowerVR GPU (${hwVideoCodecs.size})"
            detectedVendor == GpuVendor.SOFTWARE -> "Software CPU Codec"
            else -> "Hardware GPU (${hwVideoCodecs.size} codecs)"
        }

        val profileHint = when (detectedVendor) {
            GpuVendor.ADRENO -> "Adreno TBDR • c2.qti Affinity"
            GpuVendor.MALI -> "Mali Tile-Sync • Zero-Copy Codec"
            GpuVendor.POWERVR -> "PowerVR Tile Deferred"
            GpuVendor.OTHER -> "Adaptive HW MediaCodec"
            GpuVendor.SOFTWARE -> "CPU Multi-Thread Software"
        }

        return GpuProbeResult(
            hasHardwareGpu = detectedVendor != GpuVendor.SOFTWARE,
            vendor = detectedVendor,
            label = label,
            profileHint = profileHint
        )
    }

    private fun queryEglRendererString(): String? = runCatching {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return@runCatching null
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) return@runCatching null
        val configAttr = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(display, configAttr, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] <= 0) {
            EGL14.eglTerminate(display)
            return@runCatching null
        }
        val ctxAttr = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        val eglCtx = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttr, 0)
        val surfAttr = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
        val eglSurf = EGL14.eglCreatePbufferSurface(display, configs[0], surfAttr, 0)
        EGL14.eglMakeCurrent(display, eglSurf, eglSurf, eglCtx)
        val renderer = GLES20.glGetString(GLES20.GL_RENDERER)?.takeIf { it.isNotBlank() }
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, eglSurf)
        EGL14.eglDestroyContext(display, eglCtx)
        EGL14.eglTerminate(display)
        renderer
    }.getOrNull()
}

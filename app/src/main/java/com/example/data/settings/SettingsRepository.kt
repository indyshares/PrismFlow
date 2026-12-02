package com.example.data.settings

import android.app.ActivityManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.AudioCodecPref
import com.example.data.model.AudioContainer
import com.example.data.model.DownloadMode
import com.example.data.model.RenderComputeMode
import com.example.data.model.ResolutionPref
import com.example.data.model.VideoCodecPref
import com.example.data.model.VideoContainer
import com.example.data.model.computeDeviceMaxWorkers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "fluxdl_settings")

data class EngineSettings(
    val maxConcurrentDownloads: Int = 2,
    val memoryGuardEnabled: Boolean = true,
    val cpuGuardEnabled: Boolean = true,
    val gpuGuardEnabled: Boolean = true,
    val renderComputeMode: RenderComputeMode = RenderComputeMode.AUTO,
    val maxQueueCapacity: Int = 100,
    val defaultMode: DownloadMode = DownloadMode.VIDEO_AUDIO,
    val defaultVideoContainer: VideoContainer = VideoContainer.AUTO,
    val defaultAudioContainer: AudioContainer = AudioContainer.M4A,
    val defaultVideoCodec: VideoCodecPref = VideoCodecPref.AUTO,
    val defaultAudioCodec: AudioCodecPref = AudioCodecPref.AUTO,
    val defaultResolution: ResolutionPref = ResolutionPref.BEST,
    val useAria2c: Boolean = false,
    val liveFromStart: Boolean = true,
    val darkMode: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent")
        val MEMORY_GUARD = booleanPreferencesKey("memory_guard")
        val CPU_GUARD = booleanPreferencesKey("cpu_guard")
        val GPU_GUARD = booleanPreferencesKey("gpu_guard")
        val RENDER_COMPUTE_MODE = stringPreferencesKey("render_compute_mode")
        val MAX_QUEUE = intPreferencesKey("max_queue_capacity")
        val DEFAULT_MODE = stringPreferencesKey("default_mode")
        val DEFAULT_VIDEO_CONTAINER = stringPreferencesKey("default_video_container")
        val DEFAULT_AUDIO_CONTAINER = stringPreferencesKey("default_audio_container")
        val DEFAULT_VIDEO_CODEC = stringPreferencesKey("default_video_codec")
        val DEFAULT_AUDIO_CODEC = stringPreferencesKey("default_audio_codec")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val USE_ARIA2C = booleanPreferencesKey("use_aria2c")
        val LIVE_FROM_START = booleanPreferencesKey("live_from_start")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val deviceMaxWorkers: Int by lazy {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val totalRamMb = (info.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        computeDeviceMaxWorkers(cores, totalRamMb)
    }

    private val defaultWorkersForDevice: Int
        get() = (deviceMaxWorkers / 2).coerceIn(2, 4)

    val settingsFlow: Flow<EngineSettings> = context.settingsDataStore.data.map { prefs ->
        EngineSettings(
            maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT] ?: defaultWorkersForDevice)
                .coerceIn(1, deviceMaxWorkers),
            memoryGuardEnabled = prefs[Keys.MEMORY_GUARD] ?: true,
            cpuGuardEnabled = prefs[Keys.CPU_GUARD] ?: true,
            gpuGuardEnabled = prefs[Keys.GPU_GUARD] ?: true,
            renderComputeMode = enumOrDefault(prefs[Keys.RENDER_COMPUTE_MODE], RenderComputeMode.AUTO),
            maxQueueCapacity = (prefs[Keys.MAX_QUEUE] ?: 100).coerceIn(10, 100),
            defaultMode = enumOrDefault(prefs[Keys.DEFAULT_MODE], DownloadMode.VIDEO_AUDIO),
            defaultVideoContainer = enumOrDefault(prefs[Keys.DEFAULT_VIDEO_CONTAINER], VideoContainer.AUTO),
            defaultAudioContainer = enumOrDefault(prefs[Keys.DEFAULT_AUDIO_CONTAINER], AudioContainer.M4A),
            defaultVideoCodec = enumOrDefault(prefs[Keys.DEFAULT_VIDEO_CODEC], VideoCodecPref.AUTO),
            defaultAudioCodec = enumOrDefault(prefs[Keys.DEFAULT_AUDIO_CODEC], AudioCodecPref.AUTO),
            defaultResolution = enumOrDefault(prefs[Keys.DEFAULT_RESOLUTION], ResolutionPref.BEST),
            useAria2c = prefs[Keys.USE_ARIA2C] ?: false,
            liveFromStart = prefs[Keys.LIVE_FROM_START] ?: true,
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            appLanguage = enumOrDefault(prefs[Keys.APP_LANGUAGE], AppLanguage.SYSTEM)
        )
    }

    suspend fun setMaxConcurrentDownloads(value: Int) {
        context.settingsDataStore.edit { it[Keys.MAX_CONCURRENT] = value.coerceIn(1, deviceMaxWorkers) }
    }

    suspend fun setMemoryGuardEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.MEMORY_GUARD] = enabled }
    }

    suspend fun setCpuGuardEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.CPU_GUARD] = enabled }
    }

    suspend fun setGpuGuardEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.GPU_GUARD] = enabled }
    }

    suspend fun setRenderComputeMode(mode: RenderComputeMode) {
        context.settingsDataStore.edit { it[Keys.RENDER_COMPUTE_MODE] = mode.name }
    }

    suspend fun setMaxQueueCapacity(value: Int) {
        context.settingsDataStore.edit { it[Keys.MAX_QUEUE] = value.coerceIn(10, 100) }
    }

    suspend fun setUseAria2c(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_ARIA2C] = enabled }
    }

    suspend fun setLiveFromStart(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.LIVE_FROM_START] = enabled }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun updateDefaultPresets(
        mode: DownloadMode,
        videoContainer: VideoContainer,
        audioContainer: AudioContainer,
        videoCodec: VideoCodecPref,
        audioCodec: AudioCodecPref,
        resolution: ResolutionPref
    ) {
        context.settingsDataStore.edit {
            it[Keys.DEFAULT_MODE] = mode.name
            it[Keys.DEFAULT_VIDEO_CONTAINER] = videoContainer.name
            it[Keys.DEFAULT_AUDIO_CONTAINER] = audioContainer.name
            it[Keys.DEFAULT_VIDEO_CODEC] = videoCodec.name
            it[Keys.DEFAULT_AUDIO_CODEC] = audioCodec.name
            it[Keys.DEFAULT_RESOLUTION] = resolution.name
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw == null) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}

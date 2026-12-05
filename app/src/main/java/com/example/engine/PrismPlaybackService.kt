package com.example.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.FluxDlApplication
import com.example.MainActivity
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.GpuVendor
import com.example.data.model.MemoryPressureLevel
import com.example.ui.withAppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.math.roundToInt

enum class PlaybackEqPreset(
    val label: String,
    val gainsNormalized: List<Float>,
    val bassStrength: Float
) {
    FLAT("Flat", listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f), 0f),
    BASS_BOOST("Bass+", listOf(0.88f, 0.72f, 0.50f, 0.52f, 0.55f), 0.75f),
    POP("Pop", listOf(0.45f, 0.65f, 0.75f, 0.68f, 0.52f), 0.30f),
    ROCK("Rock", listOf(0.78f, 0.62f, 0.42f, 0.68f, 0.80f), 0.45f),
    JAZZ("Jazz", listOf(0.68f, 0.58f, 0.46f, 0.65f, 0.72f), 0.35f),
    VOCAL("Vocal", listOf(0.35f, 0.48f, 0.78f, 0.74f, 0.55f), 0.15f),
    CUSTOM("Custom", listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f), 0f)
}

data class PlaybackAudioFxState(
    val eqAvailable: Boolean = false,
    val eqEnabled: Boolean = true,
    val selectedPreset: PlaybackEqPreset = PlaybackEqPreset.FLAT,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bandCount: Int = 5,
    val bandLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"),
    val bandSliders: List<Float> = listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
    val bassStrength: Float = 0f
)

/**
 * Shared Media3 MediaSessionService handling background audio & video-audio playback,
 * system notification panel MediaStyle controls, Bluetooth/lock-screen keys,
 * persistent Hardware Equalizer/BassBoost, and continuous same-folder queue progression.
 */
@OptIn(UnstableApi::class)
class PrismPlaybackService : MediaSessionService() {

    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var hardwareEq: Equalizer? = null
    private var hardwareBass: BassBoost? = null

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        ensurePlaybackChannel()

        val telemetry = (application as? FluxDlApplication)?.memoryMonitor?.telemetry?.value
        val player = HardwareRenderOptimizer.createOptimizedExoPlayer(
            context = this,
            gpuVendor = telemetry?.gpuVendor ?: GpuVendor.ADRENO,
            pressureLevel = telemetry?.pressureLevel ?: MemoryPressureLevel.OPTIMAL
        ).apply {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
            setAudioAttributes(audioAttributes, true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_LOCAL)
        }

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachHardwareAudioEffects(audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    attachHardwareAudioEffects(player.audioSessionId)
                }
            }
        })

        val openPlayerIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_OPEN_PLAYER
            putExtra(EXTRA_OPEN_PLAYER, true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            4301,
            openPlayerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val session = MediaSession.Builder(this, player)
            .setSessionActivity(sessionPendingIntent)
            .build()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.notif_channel_playback_name)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_prism_playback_notif)
            }
        setMediaNotificationProvider(notificationProvider)

        exoPlayer = player
        mediaSession = session

        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            attachHardwareAudioEffects(player.audioSessionId)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        releaseHardwareAudioEffects()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        exoPlayer = null
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    private fun ensurePlaybackChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val loc = runCatching {
                    val repo = (application as? FluxDlApplication)?.settingsRepository
                    val lang = repo?.let { runBlocking { it.settingsFlow.first().appLanguage } } ?: AppLanguage.SYSTEM
                    withAppLanguage(lang)
                }.getOrDefault(this)
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    loc.getString(R.string.notif_channel_playback_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = loc.getString(R.string.notif_channel_playback_desc)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun attachHardwareAudioEffects(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        if (lastAttachedSessionId == sessionId && hardwareEq != null) return
        releaseHardwareAudioEffects()
        lastAttachedSessionId = sessionId

        val currentFx = _audioFxState.value
        var eq: Equalizer? = null
        var bass: BassBoost? = null

        var eqAvailable = false
        var minMb = currentFx.minLevelMb
        var maxMb = currentFx.maxLevelMb
        var bandCount = currentFx.bandCount
        val labels = mutableListOf<String>()
        val sliders = mutableListOf<Float>()

        runCatching {
            val createdEq = Equalizer(0, sessionId).apply {
                enabled = currentFx.eqEnabled
            }
            eq = createdEq
            val count = createdEq.numberOfBands.toInt().coerceIn(1, 10)
            val range = createdEq.bandLevelRange
            minMb = range[0].toInt()
            maxMb = range[1].toInt()
            bandCount = count
            for (b in 0 until count) {
                val hz = createdEq.getCenterFreq(b.toShort()) / 1000
                labels += if (hz >= 1000) String.format("%.1fkHz", hz / 1000f) else "${hz}Hz"
                val norm = currentFx.bandSliders.getOrElse(b) { 0.5f }.coerceIn(0f, 1f)
                sliders += norm
                val targetMb = (minMb + (maxMb - minMb) * norm).roundToInt().toShort()
                createdEq.setBandLevel(b.toShort(), targetMb)
            }
            eqAvailable = true
        }

        runCatching {
            bass = BassBoost(0, sessionId).apply {
                enabled = currentFx.eqEnabled && currentFx.bassStrength > 0.02f
                if (strengthSupported) {
                    setStrength((currentFx.bassStrength * 1000f).roundToInt().coerceIn(0, 1000).toShort())
                }
            }
        }

        hardwareEq = eq
        hardwareBass = bass
        _audioFxState.value = currentFx.copy(
            eqAvailable = eqAvailable,
            minLevelMb = minMb,
            maxLevelMb = maxMb,
            bandCount = bandCount,
            bandLabels = if (labels.isNotEmpty()) labels else currentFx.bandLabels,
            bandSliders = if (sliders.isNotEmpty()) sliders else currentFx.bandSliders
        )
    }

    private fun releaseHardwareAudioEffects() {
        lastAttachedSessionId = C.AUDIO_SESSION_ID_UNSET
        runCatching { hardwareEq?.release() }
        runCatching { hardwareBass?.release() }
        hardwareEq = null
        hardwareBass = null
    }

    private fun applyEqEnabledInternal(enabled: Boolean) {
        val current = _audioFxState.value
        runCatching { hardwareEq?.enabled = enabled }
        runCatching { hardwareBass?.enabled = enabled && current.bassStrength > 0.02f }
        _audioFxState.value = current.copy(eqEnabled = enabled)
    }

    private fun applyBandGainInternal(bandIdx: Int, normalized: Float) {
        val current = _audioFxState.value
        val clamped = normalized.coerceIn(0f, 1f)
        val updated = current.bandSliders.toMutableList()
        if (bandIdx in updated.indices) {
            updated[bandIdx] = clamped
        }
        hardwareEq?.let { eq ->
            runCatching {
                eq.enabled = current.eqEnabled
                val level = (current.minLevelMb + (current.maxLevelMb - current.minLevelMb) * clamped)
                    .roundToInt()
                    .toShort()
                eq.setBandLevel(bandIdx.toShort(), level)
            }
        }
        _audioFxState.value = current.copy(
            selectedPreset = PlaybackEqPreset.CUSTOM,
            bandSliders = updated
        )
    }

    private fun applyBassStrengthInternal(normalized: Float) {
        val current = _audioFxState.value
        val clamped = normalized.coerceIn(0f, 1f)
        hardwareBass?.let { bass ->
            runCatching {
                bass.enabled = current.eqEnabled && clamped > 0.02f
                if (bass.strengthSupported) {
                    bass.setStrength((clamped * 1000f).roundToInt().coerceIn(0, 1000).toShort())
                }
            }
        }
        _audioFxState.value = current.copy(
            selectedPreset = PlaybackEqPreset.CUSTOM,
            bassStrength = clamped
        )
    }

    private fun applyPresetInternal(preset: PlaybackEqPreset) {
        val current = _audioFxState.value
        val updated = current.bandSliders.toMutableList()
        for (i in 0 until current.bandCount.coerceAtMost(updated.size)) {
            val target = preset.gainsNormalized.getOrElse(i) { preset.gainsNormalized.last() }.coerceIn(0f, 1f)
            updated[i] = target
            hardwareEq?.let { eq ->
                runCatching {
                    eq.enabled = current.eqEnabled
                    val level = (current.minLevelMb + (current.maxLevelMb - current.minLevelMb) * target)
                        .roundToInt()
                        .toShort()
                    eq.setBandLevel(i.toShort(), level)
                }
            }
        }
        hardwareBass?.let { bass ->
            runCatching {
                bass.enabled = current.eqEnabled && preset.bassStrength > 0.02f
                if (bass.strengthSupported) {
                    bass.setStrength((preset.bassStrength * 1000f).roundToInt().coerceIn(0, 1000).toShort())
                }
            }
        }
        _audioFxState.value = current.copy(
            selectedPreset = preset,
            bandSliders = updated,
            bassStrength = preset.bassStrength
        )
    }

    companion object {
        const val CHANNEL_ID = "prismflow_media_playback"
        const val ACTION_OPEN_PLAYER = "com.example.action.OPEN_MEDIA_PLAYER"
        const val EXTRA_OPEN_PLAYER = "extra_open_media_player"

        @Volatile
        private var activeInstance: PrismPlaybackService? = null

        @Volatile
        private var lastAttachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET

        private val _audioFxState = MutableStateFlow(PlaybackAudioFxState())
        val audioFxState: StateFlow<PlaybackAudioFxState> = _audioFxState.asStateFlow()

        fun setEqEnabled(enabled: Boolean) {
            val svc = activeInstance
            if (svc != null) svc.applyEqEnabledInternal(enabled)
            else _audioFxState.value = _audioFxState.value.copy(eqEnabled = enabled)
        }

        fun setBandGain(bandIdx: Int, normalized: Float) {
            val svc = activeInstance
            if (svc != null) svc.applyBandGainInternal(bandIdx, normalized)
            else {
                val curr = _audioFxState.value
                val list = curr.bandSliders.toMutableList()
                if (bandIdx in list.indices) list[bandIdx] = normalized.coerceIn(0f, 1f)
                _audioFxState.value = curr.copy(selectedPreset = PlaybackEqPreset.CUSTOM, bandSliders = list)
            }
        }

        fun setBassStrength(normalized: Float) {
            val svc = activeInstance
            if (svc != null) svc.applyBassStrengthInternal(normalized)
            else _audioFxState.value = _audioFxState.value.copy(
                selectedPreset = PlaybackEqPreset.CUSTOM,
                bassStrength = normalized.coerceIn(0f, 1f)
            )
        }

        fun applyEqPreset(preset: PlaybackEqPreset) {
            val svc = activeInstance
            if (svc != null) svc.applyPresetInternal(preset)
            else _audioFxState.value = _audioFxState.value.copy(
                selectedPreset = preset,
                bandSliders = preset.gainsNormalized,
                bassStrength = preset.bassStrength
            )
        }

        fun hasActiveSession(): Boolean {
            val svc = activeInstance ?: return false
            val p = svc.exoPlayer ?: return false
            return p.mediaItemCount > 0 && p.playbackState != Player.STATE_IDLE
        }

        fun stopPlaybackService() {
            activeInstance?.let { svc ->
                runCatching {
                    svc.exoPlayer?.stop()
                    svc.exoPlayer?.clearMediaItems()
                }
                svc.stopForeground(STOP_FOREGROUND_REMOVE)
                svc.stopSelf()
            }
        }
    }
}

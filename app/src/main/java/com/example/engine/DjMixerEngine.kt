package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

enum class DeckId { A, B }

enum class DjSamplerPad(val label: String) {
    KICK("KICK"),
    SNARE("SNARE"),
    HAT("HI-HAT"),
    HORN("AIRHORN")
}

data class DjDeckUiState(
    val deckId: DeckId,
    val title: String = "Empty Deck",
    val subtitle: String = "Tap Load to pick track",
    val isLoading: Boolean = false,
    val isLoaded: Boolean = false,
    val isPlaying: Boolean = false,
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val bpm: Float = 124f,
    val tempoRatio: Float = 1.0f, // 0.84 .. 1.16
    val volume: Float = 0.90f,
    val eqLow: Float = 0.5f,      // 0..1 (0 = kill, 0.5 = flat, 1 = +6dB)
    val eqMid: Float = 0.5f,
    val eqHigh: Float = 0.5f,
    val filterSweep: Float = 0f,  // -1 (LPF) .. 0 (Flat) .. +1 (HPF)
    val vocalCutEnabled: Boolean = false,
    val loopBeats: Int = 0,       // 0 = off, 1/2/4/8
    val hotCuesSec: List<Double?> = listOf(null, null, null, null),
    val cuePointSec: Double = 0.0,
    val waveformPeaks: List<Float> = emptyList(),
    val vuLevel: Float = 0f
) {
    val effectiveBpm: Float get() = bpm * tempoRatio
}

data class DjMixerUiState(
    val deckA: DjDeckUiState = DjDeckUiState(DeckId.A),
    val deckB: DjDeckUiState = DjDeckUiState(DeckId.B),
    val crossfader: Float = 0.5f, // 0 = A, 0.5 = Center, 1 = B
    val masterGain: Float = 0.9f,
    val echoWet: Float = 0f,      // 0..0.75
    val flangerWet: Float = 0f,   // 0..0.75
    val reverbWet: Float = 0f,    // 0..0.75
    val masterVu: Float = 0f,
    val errorMessage: String? = null
)

/**
 * Real-time Open-Source Dual-Deck 44.1kHz Stereo PCM DJ Mixer Engine.
 * Zero external proprietary blobs: uses Android AudioTrack + MediaCodec decoding + pure Kotlin biquad DSP:
 * - Constant-power crossfader & per-deck gain
 * - Resampling pitch/tempo control (±16%) + BPM estimation & Sync
 * - 3-Band EQ (Low/Mid/High) + Sweeping Resonant LPF/HPF Filter + Live Mid/Side Vocal Cut
 * - Beat Loops, 4 Hot Cues, Platter Jogging, Synth Sampler Pads, and Echo/Flanger/Reverb FX.
 */
class DjMixerEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = OpenSourceAudioProcessor.SAMPLE_RATE

    private class InternalDeck(val id: DeckId) {
        @Volatile var left: FloatArray = FloatArray(0)
        @Volatile var right: FloatArray = FloatArray(0)
        @Volatile var totalFrames: Int = 0
        @Volatile var playPos: Double = 0.0
        @Volatile var isPlaying: Boolean = false
        @Volatile var tempoRatio: Float = 1.0f
        @Volatile var volume: Float = 0.90f
        @Volatile var eqLow: Float = 0.5f
        @Volatile var eqMid: Float = 0.5f
        @Volatile var eqHigh: Float = 0.5f
        @Volatile var filterSweep: Float = 0f
        @Volatile var vocalCutEnabled: Boolean = false
        @Volatile var cueFrame: Int = 0
        @Volatile var loopBeats: Int = 0
        @Volatile var loopStartFrame: Int = 0
        @Volatile var loopEndFrame: Int = 0
        @Volatile var detectedBpm: Float = 124f
        val hotCueFrames = arrayOfNulls<Int>(4)
        @Volatile var vuPeak: Float = 0f

        // Per-deck biquad states (Low/High shelf & Sweep filter)
        var lpStateL = 0f; var lpStateR = 0f
        var hpStateL = 0f; var hpStateR = 0f
        var hpPrevInL = 0f; var hpPrevInR = 0f
        var bassKeepL = 0f; var bassKeepR = 0f
        var sweepStateL = 0f; var sweepStateR = 0f
        var sweepHpL = 0f; var sweepHpR = 0f; var sweepHpPrevL = 0f; var sweepHpPrevR = 0f
    }

    private val deckA = InternalDeck(DeckId.A)
    private val deckB = InternalDeck(DeckId.B)

    private val _state = MutableStateFlow(DjMixerUiState())
    val state: StateFlow<DjMixerUiState> = _state.asStateFlow()

    @Volatile private var mixerRunning = false
    @Volatile private var crossfaderVal: Float = 0.5f
    @Volatile private var masterGainVal: Float = 0.9f
    @Volatile private var echoWetVal: Float = 0f
    @Volatile private var flangerWetVal: Float = 0f
    @Volatile private var reverbWetVal: Float = 0f
    @Volatile private var masterVuPeak: Float = 0f

    private var audioJob: Job? = null
    private var uiTickerJob: Job? = null
    private var loadJobA: Job? = null
    private var loadJobB: Job? = null

    // Master FX buffers
    private val echoDelayFrames = (sampleRate * 0.375).toInt() // 3/8s rhythmic echo
    private val echoBufL = FloatArray(echoDelayFrames)
    private val echoBufR = FloatArray(echoDelayFrames)
    private var echoWriteIdx = 0

    private val flangerBufSize = 2048
    private val flangerBufL = FloatArray(flangerBufSize)
    private val flangerBufR = FloatArray(flangerBufSize)
    private var flangerWriteIdx = 0
    private var flangerPhase = 0.0

    private val reverbDelayA = (sampleRate * 0.043).toInt()
    private val reverbDelayB = (sampleRate * 0.067).toInt()
    private val revBufAL = FloatArray(reverbDelayA)
    private val revBufAR = FloatArray(reverbDelayA)
    private val revBufBL = FloatArray(reverbDelayB)
    private val revBufBR = FloatArray(reverbDelayB)
    private var revIdxA = 0
    private var revIdxB = 0

    private data class ActivePadVoice(val samples: FloatArray, var pos: Int = 0)
    private val activePadVoices = java.util.concurrent.CopyOnWriteArrayList<ActivePadVoice>()
    private val padWaves: Map<DjSamplerPad, FloatArray> by lazy { generateProceduralPads() }

    private fun internalDeck(id: DeckId) = if (id == DeckId.A) deckA else deckB

    @Synchronized
    fun startEngine() {
        if (mixerRunning && audioJob?.isActive == true) return
        mixerRunning = true
        audioJob?.cancel()
        uiTickerJob?.cancel()
        audioJob = scope.launch(Dispatchers.Default) {
            runAudioRenderLoop()
        }
        uiTickerJob = scope.launch {
            while (isActive && mixerRunning) {
                publishUiSnapshot()
                delay(45L)
            }
        }
    }

    @Synchronized
    fun stopEngine() {
        mixerRunning = false
        deckA.isPlaying = false
        deckB.isPlaying = false
        audioJob?.cancel()
        uiTickerJob?.cancel()
        audioJob = null
        uiTickerJob = null
        publishUiSnapshot()
    }

    fun loadTrack(
        deckId: DeckId,
        pathOrUri: String,
        title: String,
        subtitle: String
    ) {
        startEngine()
        val deck = internalDeck(deckId)
        deck.isPlaying = false
        if (deckId == DeckId.A) loadJobA?.cancel() else loadJobB?.cancel()

        updateDeckUi(deckId) {
            it.copy(
                title = title,
                subtitle = "Decoding waveform…",
                isLoading = true,
                isPlaying = false
            )
        }
        _state.update { it.copy(errorMessage = null) }

        val job = scope.launch(Dispatchers.IO) {
            val tempWav = File.createTempFile("dj_deck_${deckId.name}_", ".wav", context.cacheDir)
            try {
                OpenSourceAudioProcessor.decodeMediaToStereoWav(context, pathOrUri, tempWav)
                val (left, right) = OpenSourceAudioProcessor.readWavStereoFramesStreaming(tempWav)
                val frameCount = minOf(left.size, right.size)
                if (frameCount <= 0) throw IllegalStateException("Track contains no decodable audio")

                val peaks = computeWaveformPeaks(left, right, 96)
                val estimatedBpm = estimateBpm(left, frameCount)

                deck.left = left
                deck.right = right
                deck.totalFrames = frameCount
                deck.playPos = 0.0
                deck.cueFrame = 0
                deck.loopBeats = 0
                deck.detectedBpm = estimatedBpm
                for (i in 0..3) deck.hotCueFrames[i] = null

                updateDeckUi(deckId) {
                    it.copy(
                        title = title,
                        subtitle = subtitle,
                        isLoading = false,
                        isLoaded = true,
                        isPlaying = false,
                        positionSec = 0.0,
                        durationSec = frameCount.toDouble() / sampleRate.toDouble(),
                        bpm = estimatedBpm,
                        waveformPeaks = peaks,
                        hotCuesSec = listOf(null, null, null, null),
                        cuePointSec = 0.0,
                        loopBeats = 0
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w("DjMixerEngine", "Track load failed for $title: ${t.message}", t)
                updateDeckUi(deckId) {
                    it.copy(isLoading = false, subtitle = t.message ?: "Failed to load audio")
                }
                _state.update { it.copy(errorMessage = t.message ?: "Could not load DJ track") }
            } finally {
                runCatching { tempWav.delete() }
            }
        }
        if (deckId == DeckId.A) loadJobA = job else loadJobB = job
    }

    fun togglePlayPause(deckId: DeckId) {
        val deck = internalDeck(deckId)
        if (deck.totalFrames <= 0) return
        if (!deck.isPlaying && deck.playPos >= deck.totalFrames - 1) {
            deck.playPos = 0.0
        }
        deck.isPlaying = !deck.isPlaying
        publishUiSnapshot()
    }

    fun triggerCue(deckId: DeckId) {
        val deck = internalDeck(deckId)
        if (deck.totalFrames <= 0) return
        if (deck.isPlaying) {
            deck.isPlaying = false
            deck.playPos = deck.cueFrame.toDouble()
        } else {
            deck.cueFrame = deck.playPos.toInt().coerceIn(0, (deck.totalFrames - 1).coerceAtLeast(0))
            deck.isPlaying = true
        }
        publishUiSnapshot()
    }

    fun seekToFraction(deckId: DeckId, fraction: Float) {
        val deck = internalDeck(deckId)
        if (deck.totalFrames <= 0) return
        deck.playPos = (fraction.coerceIn(0f, 1f) * (deck.totalFrames - 1)).toDouble()
        publishUiSnapshot()
    }

    fun jogFrames(deckId: DeckId, deltaSeconds: Double) {
        val deck = internalDeck(deckId)
        if (deck.totalFrames <= 0) return
        val deltaFrames = deltaSeconds * sampleRate.toDouble()
        deck.playPos = (deck.playPos + deltaFrames).coerceIn(0.0, (deck.totalFrames - 1).toDouble())
    }

    fun syncDeck(deckId: DeckId) {
        val target = internalDeck(deckId)
        val other = if (deckId == DeckId.A) deckB else deckA
        if (target.totalFrames <= 0 || other.totalFrames <= 0) return
        val desiredRatio = (other.detectedBpm * other.tempoRatio) / target.detectedBpm.coerceAtLeast(40f)
        target.tempoRatio = desiredRatio.coerceIn(0.84f, 1.16f)
        publishUiSnapshot()
    }

    fun toggleLoop(deckId: DeckId, beats: Int) {
        val deck = internalDeck(deckId)
        if (deck.totalFrames <= 0) return
        if (deck.loopBeats == beats) {
            deck.loopBeats = 0
        } else {
            val secPerBeat = 60.0 / deck.detectedBpm.coerceIn(60f, 180f)
            val loopFrames = (beats * secPerBeat * sampleRate).roundToInt().coerceAtLeast(sampleRate / 4)
            val start = deck.playPos.toInt().coerceIn(0, (deck.totalFrames - 1).coerceAtLeast(0))
            deck.loopStartFrame = start
            deck.loopEndFrame = (start + loopFrames).coerceAtMost(deck.totalFrames - 1)
            deck.loopBeats = beats
        }
        publishUiSnapshot()
    }

    fun triggerHotCue(deckId: DeckId, slot: Int) {
        val deck = internalDeck(deckId)
        if (deck.totalFrames <= 0 || slot !in 0..3) return
        val existing = deck.hotCueFrames[slot]
        if (existing == null) {
            deck.hotCueFrames[slot] = deck.playPos.toInt().coerceIn(0, deck.totalFrames - 1)
        } else {
            deck.playPos = existing.toDouble()
        }
        publishUiSnapshot()
    }

    fun clearHotCue(deckId: DeckId, slot: Int) {
        val deck = internalDeck(deckId)
        if (slot in 0..3) {
            deck.hotCueFrames[slot] = null
            publishUiSnapshot()
        }
    }

    fun setTempoRatio(deckId: DeckId, ratio: Float) {
        internalDeck(deckId).tempoRatio = ratio.coerceIn(0.84f, 1.16f)
        publishUiSnapshot()
    }

    fun setDeckVolume(deckId: DeckId, vol: Float) {
        internalDeck(deckId).volume = vol.coerceIn(0f, 1f)
        publishUiSnapshot()
    }

    fun setEqLow(deckId: DeckId, v: Float) {
        internalDeck(deckId).eqLow = v.coerceIn(0f, 1f)
        publishUiSnapshot()
    }

    fun setEqMid(deckId: DeckId, v: Float) {
        internalDeck(deckId).eqMid = v.coerceIn(0f, 1f)
        publishUiSnapshot()
    }

    fun setEqHigh(deckId: DeckId, v: Float) {
        internalDeck(deckId).eqHigh = v.coerceIn(0f, 1f)
        publishUiSnapshot()
    }

    fun setFilterSweep(deckId: DeckId, v: Float) {
        internalDeck(deckId).filterSweep = v.coerceIn(-1f, 1f)
        publishUiSnapshot()
    }

    fun toggleVocalCut(deckId: DeckId) {
        val d = internalDeck(deckId)
        d.vocalCutEnabled = !d.vocalCutEnabled
        publishUiSnapshot()
    }

    fun setCrossfader(value: Float) {
        val v = value.coerceIn(0f, 1f)
        crossfaderVal = v
        _state.update { it.copy(crossfader = v) }
    }

    fun setMasterGain(value: Float) {
        val v = value.coerceIn(0f, 1f)
        masterGainVal = v
        _state.update { it.copy(masterGain = v) }
    }

    fun setEchoWet(value: Float) {
        val v = value.coerceIn(0f, 0.75f)
        echoWetVal = v
        _state.update { it.copy(echoWet = v) }
    }

    fun setFlangerWet(value: Float) {
        val v = value.coerceIn(0f, 0.75f)
        flangerWetVal = v
        _state.update { it.copy(flangerWet = v) }
    }

    fun setReverbWet(value: Float) {
        val v = value.coerceIn(0f, 0.75f)
        reverbWetVal = v
        _state.update { it.copy(reverbWet = v) }
    }

    fun triggerSamplerPad(pad: DjSamplerPad) {
        startEngine()
        padWaves[pad]?.let { wave ->
            activePadVoices.add(ActivePadVoice(wave, 0))
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun runAudioRenderLoop() {
        val blockFrames = 1024
        val queriedMinBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val minBufBytes = (if (queriedMinBuf > 0) queriedMinBuf else blockFrames * 4 * 2)
            .coerceAtLeast(blockFrames * 4 * 2)

        val audioTrack = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBufBytes)
                .build()
        }.getOrNull()

        if (audioTrack == null || audioTrack.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { audioTrack?.release() }
            _state.update { it.copy(errorMessage = "Audio output device unavailable") }
            return
        }

        val pcmOut = ShortArray(blockFrames * 2)
        val blockOutL = FloatArray(blockFrames)
        val blockOutR = FloatArray(blockFrames)

        try {
            audioTrack.play()
            while (mixerRunning) {
                val xf = crossfaderVal
                // Constant-power crossfader law
                val xfGainA = cos(xf * (PI / 2.0)).toFloat()
                val xfGainB = sin(xf * (PI / 2.0)).toFloat()

                val masterGain = masterGainVal
                val echoWet = echoWetVal
                val flangerWet = flangerWetVal
                val reverbWet = reverbWetVal

                var peakA = 0f
                var peakB = 0f
                var peakMaster = 0f

                for (i in 0 until blockFrames) {
                    val sampleA = sampleAndProcessDeck(deckA)
                    val sampleB = sampleAndProcessDeck(deckB)

                    val aL = sampleA.first * deckA.volume * xfGainA
                    val aR = sampleA.second * deckA.volume * xfGainA
                    val bL = sampleB.first * deckB.volume * xfGainB
                    val bR = sampleB.second * deckB.volume * xfGainB

                    peakA = maxOf(peakA, abs(aL), abs(aR))
                    peakB = maxOf(peakB, abs(bL), abs(bR))

                    var mixL = aL + bL
                    var mixR = aR + bR

                    // Mix any triggered procedural Synth Drum/FX Sampler Pads
                    val itVoices = activePadVoices.iterator()
                    while (itVoices.hasNext()) {
                        val voice = itVoices.next()
                        if (voice.pos < voice.samples.size) {
                            val padVal = voice.samples[voice.pos++] * 0.72f
                            mixL += padVal
                            mixR += padVal
                        } else {
                            activePadVoices.remove(voice)
                        }
                    }

                    // Flanger FX
                    if (flangerWet > 0.01f) {
                        flangerBufL[flangerWriteIdx] = mixL
                        flangerBufR[flangerWriteIdx] = mixR
                        val modDelay = 120.0 + 95.0 * sin(flangerPhase)
                        flangerPhase += 0.00018
                        val readIdx = ((flangerWriteIdx - modDelay.toInt()) + flangerBufSize * 2) % flangerBufSize
                        mixL = mixL * (1f - flangerWet * 0.4f) + flangerBufL[readIdx] * flangerWet * 0.65f
                        mixR = mixR * (1f - flangerWet * 0.4f) + flangerBufR[readIdx] * flangerWet * 0.65f
                        flangerWriteIdx = (flangerWriteIdx + 1) % flangerBufSize
                    }

                    // Echo / Delay FX
                    val delayedL = echoBufL[echoWriteIdx]
                    val delayedR = echoBufR[echoWriteIdx]
                    echoBufL[echoWriteIdx] = tanh(mixL + delayedL * 0.48f)
                    echoBufR[echoWriteIdx] = tanh(mixR + delayedR * 0.48f)
                    echoWriteIdx = (echoWriteIdx + 1) % echoDelayFrames
                    if (echoWet > 0.01f) {
                        mixL += delayedL * echoWet
                        mixR += delayedR * echoWet
                    }

                    // Reverb FX (dual feedback comb)
                    if (reverbWet > 0.01f) {
                        val rA = revBufAL[revIdxA]; val rB = revBufBL[revIdxB]
                        val rAr = revBufAR[revIdxA]; val rBr = revBufBR[revIdxB]
                        revBufAL[revIdxA] = tanh(mixL * 0.5f + rA * 0.42f)
                        revBufAR[revIdxA] = tanh(mixR * 0.5f + rAr * 0.42f)
                        revBufBL[revIdxB] = tanh(mixL * 0.5f + rB * 0.38f)
                        revBufBR[revIdxB] = tanh(mixR * 0.5f + rBr * 0.38f)
                        revIdxA = (revIdxA + 1) % reverbDelayA
                        revIdxB = (revIdxB + 1) % reverbDelayB
                        mixL += (rA + rB) * 0.5f * reverbWet
                        mixR += (rAr + rBr) * 0.5f * reverbWet
                    }

                    val outL = tanh(mixL * masterGain)
                    val outR = tanh(mixR * masterGain)
                    blockOutL[i] = outL
                    blockOutR[i] = outR
                    peakMaster = maxOf(peakMaster, abs(outL), abs(outR))

                    pcmOut[i * 2] = (outL * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
                    pcmOut[i * 2 + 1] = (outR * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
                }

                deckA.vuPeak = peakA.coerceIn(0f, 1f)
                deckB.vuPeak = peakB.coerceIn(0f, 1f)
                masterVuPeak = peakMaster.coerceIn(0f, 1f)
                audioTrack.write(pcmOut, 0, pcmOut.size)
            }
        } catch (t: Throwable) {
            Log.w("DjMixerEngine", "Audio render loop stopped: ${t.message}")
        } finally {
            runCatching { audioTrack.stop() }
            runCatching { audioTrack.release() }
        }
    }

    private fun sampleAndProcessDeck(deck: InternalDeck): Pair<Float, Float> {
        if (!deck.isPlaying || deck.totalFrames <= 1) {
            return 0f to 0f
        }
        val pos = deck.playPos
        val idx0 = pos.toInt().coerceIn(0, deck.totalFrames - 1)
        val idx1 = (idx0 + 1).coerceAtMost(deck.totalFrames - 1)
        val frac = (pos - idx0).toFloat()

        var inL = deck.left[idx0] + (deck.left[idx1] - deck.left[idx0]) * frac
        var inR = deck.right[idx0] + (deck.right[idx1] - deck.right[idx0]) * frac

        // Advance playhead & handle seamless Beat Loop
        var nextPos = pos + deck.tempoRatio.toDouble()
        if (deck.loopBeats > 0 && deck.loopEndFrame > deck.loopStartFrame) {
            if (nextPos >= deck.loopEndFrame.toDouble()) {
                nextPos = deck.loopStartFrame.toDouble()
            }
        } else if (nextPos >= (deck.totalFrames - 1).toDouble()) {
            deck.isPlaying = false
            nextPos = (deck.totalFrames - 1).toDouble()
        }
        deck.playPos = nextPos

        // Live Bass-Preserving Vocal Cut (Mid-Side + 170Hz Sub-Bass Keep)
        if (deck.vocalCutEnabled) {
            val mid = 0.5f * (inL + inR)
            val side = 0.5f * (inL - inR)
            deck.bassKeepL += 0.025f * (mid - deck.bassKeepL)
            val keepSub = deck.bassKeepL
            inL = side * 1.2f + keepSub * 0.95f + mid * 0.08f
            inR = -side * 1.2f + keepSub * 0.95f + mid * 0.08f
        }

        // 3-Band EQ (260Hz Low, Band Mid, 3.8kHz High)
        val alphaLow = 0.036f
        deck.lpStateL += alphaLow * (inL - deck.lpStateL)
        deck.lpStateR += alphaLow * (inR - deck.lpStateR)

        val alphaHigh = 0.58f
        deck.hpStateL = alphaHigh * (deck.hpStateL + inL - deck.hpPrevInL)
        deck.hpStateR = alphaHigh * (deck.hpStateR + inR - deck.hpPrevInR)
        deck.hpPrevInL = inL
        deck.hpPrevInR = inR

        val midL = inL - deck.lpStateL - deck.hpStateL
        val midR = inR - deck.lpStateR - deck.hpStateR

        val gLow = eqKnobToGain(deck.eqLow)
        val gMid = eqKnobToGain(deck.eqMid)
        val gHigh = eqKnobToGain(deck.eqHigh)

        var outL = deck.lpStateL * gLow + midL * gMid + deck.hpStateL * gHigh
        var outR = deck.lpStateR * gLow + midR * gMid + deck.hpStateR * gHigh

        // Pioneer-style LPF (< 0) / HPF (> 0) Sweep Filter
        val sweep = deck.filterSweep
        if (sweep < -0.04f) {
            val norm = (1f + sweep).coerceIn(0.02f, 1f)
            val coeff = (norm * norm * 0.85f).coerceIn(0.015f, 0.9f)
            deck.sweepStateL += coeff * (outL - deck.sweepStateL)
            deck.sweepStateR += coeff * (outR - deck.sweepStateR)
            outL = deck.sweepStateL
            outR = deck.sweepStateR
        } else if (sweep > 0.04f) {
            val coeff = (1f - sweep * 0.72f).coerceIn(0.18f, 0.98f)
            deck.sweepHpL = coeff * (deck.sweepHpL + outL - deck.sweepHpPrevL)
            deck.sweepHpR = coeff * (deck.sweepHpR + outR - deck.sweepHpPrevR)
            deck.sweepHpPrevL = outL
            deck.sweepHpPrevR = outR
            outL = deck.sweepHpL
            outR = deck.sweepHpR
        }

        return outL to outR
    }

    private fun eqKnobToGain(v: Float): Float {
        return when {
            v <= 0.02f -> 0f // True kill switch!
            v < 0.5f -> (v * 2f).pow(1.4f)
            else -> 1f + (v - 0.5f) * 1.6f
        }
    }

    private fun publishUiSnapshot() {
        _state.update { cur ->
            cur.copy(
                crossfader = crossfaderVal,
                masterGain = masterGainVal,
                echoWet = echoWetVal,
                flangerWet = flangerWetVal,
                reverbWet = reverbWetVal,
                masterVu = masterVuPeak,
                deckA = cur.deckA.copy(
                    isPlaying = deckA.isPlaying,
                    positionSec = deckA.playPos / sampleRate.toDouble(),
                    tempoRatio = deckA.tempoRatio,
                    volume = deckA.volume,
                    eqLow = deckA.eqLow,
                    eqMid = deckA.eqMid,
                    eqHigh = deckA.eqHigh,
                    filterSweep = deckA.filterSweep,
                    vocalCutEnabled = deckA.vocalCutEnabled,
                    loopBeats = deckA.loopBeats,
                    hotCuesSec = deckA.hotCueFrames.map { f -> f?.let { it.toDouble() / sampleRate.toDouble() } },
                    cuePointSec = deckA.cueFrame.toDouble() / sampleRate.toDouble(),
                    bpm = deckA.detectedBpm,
                    vuLevel = deckA.vuPeak
                ),
                deckB = cur.deckB.copy(
                    isPlaying = deckB.isPlaying,
                    positionSec = deckB.playPos / sampleRate.toDouble(),
                    tempoRatio = deckB.tempoRatio,
                    volume = deckB.volume,
                    eqLow = deckB.eqLow,
                    eqMid = deckB.eqMid,
                    eqHigh = deckB.eqHigh,
                    filterSweep = deckB.filterSweep,
                    vocalCutEnabled = deckB.vocalCutEnabled,
                    loopBeats = deckB.loopBeats,
                    hotCuesSec = deckB.hotCueFrames.map { f -> f?.let { it.toDouble() / sampleRate.toDouble() } },
                    cuePointSec = deckB.cueFrame.toDouble() / sampleRate.toDouble(),
                    bpm = deckB.detectedBpm,
                    vuLevel = deckB.vuPeak
                )
            )
        }
    }

    private inline fun updateDeckUi(deckId: DeckId, crossinline transform: (DjDeckUiState) -> DjDeckUiState) {
        _state.update { cur ->
            if (deckId == DeckId.A) cur.copy(deckA = transform(cur.deckA)) else cur.copy(deckB = transform(cur.deckB))
        }
    }

    private fun computeWaveformPeaks(left: FloatArray, right: FloatArray, bins: Int): List<Float> {
        if (left.isEmpty()) return List(bins) { 0.1f }
        val step = (left.size / bins).coerceAtLeast(1)
        return List(bins) { b ->
            val start = b * step
            val end = ((b + 1) * step).coerceAtMost(left.size)
            var peak = 0f
            var i = start
            while (i < end) {
                val m = maxOf(abs(left[i]), abs(right[i]))
                if (m > peak) peak = m
                i += (step / 12).coerceAtLeast(1)
            }
            peak.coerceIn(0.08f, 1.0f)
        }
    }

    private fun estimateBpm(left: FloatArray, frames: Int): Float {
        if (frames < sampleRate * 4) return 120f
        val maxAnalyzeFrames = minOf(frames, sampleRate * 24)
        val envHop = 512 // ~86 Hz energy envelope
        val envLen = maxAnalyzeFrames / envHop
        val env = FloatArray(envLen)
        for (i in 0 until envLen) {
            val base = i * envHop
            var e = 0f
            for (k in 0 until envHop step 4) {
                val s = left[base + k]
                e += abs(s)
            }
            env[i] = e
        }
        val envRate = sampleRate.toFloat() / envHop.toFloat()
        var bestBpm = 124f
        var bestScore = -1f
        for (bpm in 76..164 step 2) {
            val lag = ((60f / bpm.toFloat()) * envRate).roundToInt()
            if (lag <= 2 || lag >= envLen / 2) continue
            var sum = 0f
            for (i in lag until envLen) {
                sum += env[i] * env[i - lag]
            }
            if (sum > bestScore) {
                bestScore = sum
                bestBpm = bpm.toFloat()
            }
        }
        return bestBpm
    }

    private fun generateProceduralPads(): Map<DjSamplerPad, FloatArray> {
        val kickLen = (sampleRate * 0.35).toInt()
        val kick = FloatArray(kickLen) { i ->
            val t = i.toFloat() / sampleRate
            val freq = 48f + 115f * exp(-t * 24f)
            (sin(2.0 * PI * freq * t) * exp(-t * 11f)).toFloat()
        }

        val snareLen = (sampleRate * 0.25).toInt()
        val rng = java.util.Random(42L)
        val snare = FloatArray(snareLen) { i ->
            val t = i.toFloat() / sampleRate
            val tone = sin(2.0 * PI * 185.0 * t).toFloat() * exp(-t * 20f)
            val noise = (rng.nextFloat() * 2f - 1f) * exp(-t * 14f)
            (tone * 0.45f + noise * 0.65f)
        }

        val hatLen = (sampleRate * 0.10).toInt()
        val hat = FloatArray(hatLen) { i ->
            val t = i.toFloat() / sampleRate
            val n = (rng.nextFloat() * 2f - 1f)
            val nPrev = (rng.nextFloat() * 2f - 1f)
            ((n - nPrev) * 0.5f * exp(-t * 36f))
        }

        val hornLen = (sampleRate * 0.60).toInt()
        val horn = FloatArray(hornLen) { i ->
            val t = i.toFloat() / sampleRate
            val f1 = 466.16 * (1.0 - 0.04 * exp(-t * 18f))
            val f2 = 698.46 * (1.0 - 0.04 * exp(-t * 18f))
            val s = tanh((sin(2.0 * PI * f1 * t) + 0.7 * sin(2.0 * PI * f2 * t)) * 1.4).toFloat()
            val env = if (t < 0.03f) t / 0.03f else exp(-(t - 0.03f) * 3.8f)
            s * env * 0.55f
        }

        return mapOf(
            DjSamplerPad.KICK to kick,
            DjSamplerPad.SNARE to snare,
            DjSamplerPad.HAT to hat,
            DjSamplerPad.HORN to horn
        )
    }
}

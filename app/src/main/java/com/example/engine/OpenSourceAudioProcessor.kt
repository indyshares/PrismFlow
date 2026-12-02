package com.example.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class StemSeparationResult(
    val instrumentalFile: File?,
    val vocalFile: File?
)

enum class MidiInstrumentPreset(val label: String, val programNumber: Int) {
    PIANO("Grand Piano", 0),
    ELECTRIC_PIANO("Electric Piano", 4),
    ACOUSTIC_GUITAR("Nylon Guitar", 24),
    STRINGS("String Ensemble", 48),
    SYNTH_LEAD("Synth Lead", 80)
}

/**
 * 100% Open-Source Pure Kotlin + AOSP MediaCodec DSP Audio Lab:
 * - Universal audio/video decoding to 44.1kHz stereo 16-bit PCM WAV (with resampling & upmix)
 * - STFT Mid/Side + Sub-Bass-Preserving Vocal Cut & Dual Stem Separation (Vocals + Instrumental)
 * - FFT + Harmonic Product Spectrum polyphonic transcription to Standard MIDI File (SMF .mid)
 */
object OpenSourceAudioProcessor {
    const val SAMPLE_RATE = 44100

    suspend fun separateVocalsAndMusic(
        context: Context,
        inputPathOrUri: String,
        outputDir: File,
        baseName: String,
        produceInstrumental: Boolean,
        produceVocal: Boolean,
        vocalSuppressionStrength: Float = 0.92f,
        preserveBass: Boolean = true,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<StemSeparationResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (!outputDir.exists()) outputDir.mkdirs()
            val decodedWav = File.createTempFile("prism_stems_src_", ".wav", context.cacheDir)
            try {
                onProgress(0.05f, "Decoding audio stream…")
                decodeMediaToStereoWav(context, inputPathOrUri, decodedWav) { p ->
                    onProgress(0.05f + p * 0.30f, "Decoding PCM… ${(p * 100).toInt()}%")
                }

                val instrOut = if (produceInstrumental) {
                    uniqueOutFile(outputDir, "${baseName} (Vocal Cut).wav")
                } else null
                val vocalOut = if (produceVocal) {
                    uniqueOutFile(outputDir, "${baseName} (Vocals).wav")
                } else null

                onProgress(0.36f, "Running STFT spectral separation…")
                processStftStemsWav(
                    srcWav = decodedWav,
                    instrWav = instrOut,
                    vocalWav = vocalOut,
                    vocalStrength = vocalSuppressionStrength.coerceIn(0.4f, 1.0f),
                    preserveBass = preserveBass,
                    onProgress = { p ->
                        onProgress(0.36f + p * 0.62f, "Separating stems… ${(p * 100).toInt()}%")
                    }
                )
                onProgress(1.0f, "Stem separation ready")
                StemSeparationResult(instrumentalFile = instrOut, vocalFile = vocalOut)
            } finally {
                runCatching { decodedWav.delete() }
            }
        }
    }

    suspend fun transcribeToMidi(
        context: Context,
        inputPathOrUri: String,
        outputDir: File,
        baseName: String,
        instrument: MidiInstrumentPreset = MidiInstrumentPreset.PIANO,
        sensitivity: Float = 0.65f,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!outputDir.exists()) outputDir.mkdirs()
            val decodedWav = File.createTempFile("prism_midi_src_", ".wav", context.cacheDir)
            try {
                onProgress(0.05f, "Decoding audio stream…")
                decodeMediaToStereoWav(context, inputPathOrUri, decodedWav) { p ->
                    onProgress(0.05f + p * 0.35f, "Decoding PCM… ${(p * 100).toInt()}%")
                }
                val midiOut = uniqueOutFile(outputDir, "${baseName}.mid")
                onProgress(0.42f, "Analyzing pitch & note onsets…")
                convertWavToStandardMidi(
                    srcWav = decodedWav,
                    destMidi = midiOut,
                    programNumber = instrument.programNumber,
                    sensitivity = sensitivity.coerceIn(0.2f, 1.0f),
                    onProgress = { p ->
                        onProgress(0.42f + p * 0.56f, "Writing MIDI events… ${(p * 100).toInt()}%")
                    }
                )
                onProgress(1.0f, "MIDI saved")
                midiOut
            } finally {
                runCatching { decodedWav.delete() }
            }
        }
    }

    fun decodeMediaToStereoWav(
        context: Context,
        inputPathOrUri: String,
        destWav: File,
        onProgress: (Float) -> Unit = {}
    ) {
        val extractor = MediaExtractor()
        try {
            if (inputPathOrUri.startsWith("content://", ignoreCase = true) ||
                inputPathOrUri.startsWith("file://", ignoreCase = true)
            ) {
                extractor.setDataSource(context, Uri.parse(inputPathOrUri), null)
            } else {
                extractor.setDataSource(inputPathOrUri)
            }

            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/", ignoreCase = true)) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            require(audioTrackIndex >= 0 && inputFormat != null) { "No audio track found in media" }
            extractor.selectTrack(audioTrackIndex)

            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: "audio/mp4a-latm"
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
            } else 1L

            var inRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else SAMPLE_RATE
            var inChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 2

            val codec = MediaCodec.createDecoderByType(mime)
            val tempPcm = File.createTempFile("prism_raw_pcm_", ".bin", context.cacheDir)
            try {
                codec.configure(inputFormat, null, null, 0)
                codec.start()

                BufferedOutputStream(FileOutputStream(tempPcm), 64 * 1024).use { pcmOut ->
                    val bufferInfo = MediaCodec.BufferInfo()
                    var sawInputEos = false
                    var sawOutputEos = false
                    var lastSamplePts = 0L

                    while (!sawOutputEos) {
                        if (!sawInputEos) {
                            val inIdx = codec.dequeueInputBuffer(10_000L)
                            if (inIdx >= 0) {
                                val buf = codec.getInputBuffer(inIdx) ?: continue
                                val sampleSize = extractor.readSampleData(buf, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    sawInputEos = true
                                } else {
                                    val pts = extractor.sampleTime
                                    lastSamplePts = pts
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                    extractor.advance()
                                }
                            }
                        }

                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                        when {
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                val outFmt = codec.outputFormat
                                if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                    inRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                }
                                if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                    inChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                                }
                            }
                            outIdx >= 0 -> {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null && bufferInfo.size > 0) {
                                    outBuf.position(bufferInfo.offset)
                                    outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                    val bytes = ByteArray(bufferInfo.size)
                                    outBuf.get(bytes)
                                    pcmOut.write(bytes)
                                    if (durationUs > 1L) {
                                        onProgress((lastSamplePts.toFloat() / durationUs.toFloat()).coerceIn(0f, 0.9f))
                                    }
                                }
                                codec.releaseOutputBuffer(outIdx, false)
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    sawOutputEos = true
                                }
                            }
                        }
                    }
                    pcmOut.flush()
                }

                // Write normalized 44.1kHz stereo 16-bit WAV
                writeNormalizedStereoWav(tempPcm, inRate.coerceAtLeast(8000), inChannels.coerceAtLeast(1), destWav)
                onProgress(1.0f)
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
                runCatching { tempPcm.delete() }
            }
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun writeNormalizedStereoWav(
        rawPcmFile: File,
        srcRate: Int,
        srcChannels: Int,
        destWav: File
    ) {
        val totalSamples = (rawPcmFile.length() / 2L).toInt().coerceAtLeast(0)
        val totalFrames = totalSamples / srcChannels
        if (totalFrames <= 0) {
            writeWavHeader(destWav, 0)
            return
        }

        val srcBytes = ByteArray(totalFrames * srcChannels * 2)
        DataInputStream(BufferedInputStream(FileInputStream(rawPcmFile), 64 * 1024)).use {
            it.readFully(srcBytes)
        }
        val shortBuf = ByteBuffer.wrap(srcBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val srcArr = ShortArray(totalFrames * srcChannels)
        shortBuf.get(srcArr)

        val step = srcRate.toDouble() / SAMPLE_RATE.toDouble()
        val outFrames = ((totalFrames.toDouble() / srcRate.toDouble()) * SAMPLE_RATE.toDouble())
            .roundToInt().coerceAtLeast(1)

        val headerPlaceholder = ByteArray(44)
        BufferedOutputStream(FileOutputStream(destWav), 64 * 1024).use { out ->
            out.write(headerPlaceholder)
            val chunk = ByteBuffer.allocate(4096 * 4).order(ByteOrder.LITTLE_ENDIAN)

            for (f in 0 until outFrames) {
                val srcPos = (f * step).coerceAtMost((totalFrames - 1).toDouble())
                val idx0 = srcPos.toInt()
                val idx1 = (idx0 + 1).coerceAtMost(totalFrames - 1)
                val frac = (srcPos - idx0).toFloat()

                val l0 = srcArr[idx0 * srcChannels].toFloat()
                val l1 = srcArr[idx1 * srcChannels].toFloat()
                val left = (l0 + (l1 - l0) * frac).roundToInt().coerceIn(-32768, 32767).toShort()

                val right = if (srcChannels >= 2) {
                    val r0 = srcArr[idx0 * srcChannels + 1].toFloat()
                    val r1 = srcArr[idx1 * srcChannels + 1].toFloat()
                    (r0 + (r1 - r0) * frac).roundToInt().coerceIn(-32768, 32767).toShort()
                } else {
                    left
                }

                chunk.putShort(left)
                chunk.putShort(right)
                if (!chunk.hasRemaining()) {
                    out.write(chunk.array(), 0, chunk.position())
                    chunk.clear()
                }
            }
            if (chunk.position() > 0) {
                out.write(chunk.array(), 0, chunk.position())
            }
            out.flush()
        }
        patchWavHeader(destWav, outFrames * 4L)
    }

    private fun readStereoWavFrames(wavFile: File): Pair<FloatArray, FloatArray> {
        val bytes = wavFile.readBytes()
        if (bytes.size <= 44) return FloatArray(0) to FloatArray(0)
        val dataBytes = bytes.size - 44
        val frameCount = dataBytes / 4
        val sb = ByteBuffer.wrap(bytes, 44, frameCount * 4).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val left = FloatArray(frameCount)
        val right = FloatArray(frameCount)
        for (i in 0 until frameCount) {
            left[i] = sb.get() / 32768f
            right[i] = sb.get() / 32768f
        }
        return left to right
    }

    internal fun processStftStemsPcm(
        leftIn: FloatArray,
        rightIn: FloatArray,
        vocalStrength: Float,
        preserveBass: Boolean,
        onProgress: (Float) -> Unit = {}
    ): Pair<Pair<FloatArray, FloatArray>, Pair<FloatArray, FloatArray>> {
        val len = minOf(leftIn.size, rightIn.size)
        if (len == 0) {
            return (FloatArray(0) to FloatArray(0)) to (FloatArray(0) to FloatArray(0))
        }

        val fftSize = 2048
        val hopSize = 1024
        val halfFft = fftSize / 2
        val window = FloatArray(fftSize) { i ->
            (0.5f * (1f - cos(2.0 * PI * i / fftSize))).toFloat()
        }
        val sharpness = 1.5f + (1f - vocalSuppressionScale(vocalStrength)) * 2.5f

        val instrL = FloatArray(len)
        val instrR = FloatArray(len)
        val vocalL = FloatArray(len)
        val vocalR = FloatArray(len)
        val normAcc = FloatArray(len)

        val realL = FloatArray(fftSize)
        val imagL = FloatArray(fftSize)
        val realR = FloatArray(fftSize)
        val imagR = FloatArray(fftSize)
        val iRealL = FloatArray(fftSize)
        val iImagL = FloatArray(fftSize)
        val iRealR = FloatArray(fftSize)
        val iImagR = FloatArray(fftSize)
        val vReal = FloatArray(fftSize)
        val vImag = FloatArray(fftSize)

        val hzPerBin = SAMPLE_RATE.toFloat() / fftSize.toFloat()
        var pos = 0
        var frameIdx = 0
        val totalFrames = (len / hopSize).coerceAtLeast(1)

        while (pos < len) {
            for (i in 0 until fftSize) {
                val sampleIdx = pos + i
                if (sampleIdx < len) {
                    val w = window[i]
                    realL[i] = leftIn[sampleIdx] * w
                    realR[i] = rightIn[sampleIdx] * w
                } else {
                    realL[i] = 0f
                    realR[i] = 0f
                }
                imagL[i] = 0f
                imagR[i] = 0f
            }

            fft(realL, imagL, invert = false)
            fft(realR, imagR, invert = false)

            for (k in 0..halfFft) {
                val freq = k * hzPerBin
                val mRe = 0.5f * (realL[k] + realR[k])
                val mIm = 0.5f * (imagL[k] + imagR[k])
                val sRe = 0.5f * (realL[k] - realR[k])
                val sIm = 0.5f * (imagL[k] - imagR[k])

                val midPow = mRe * mRe + mIm * mIm
                val sidePow = sRe * sRe + sIm * sIm
                val centerCoherence = midPow / (midPow + sharpness * sidePow + 1e-12f)

                val bandWeight = when {
                    preserveBass && freq < 140f -> 0.04f
                    preserveBass && freq < 240f -> 0.04f + 0.96f * ((freq - 140f) / 100f)
                    freq > 8200f -> 0.25f
                    freq > 6200f -> 1.0f - 0.75f * ((freq - 6200f) / 2000f)
                    else -> 1.0f
                }
                val vocalMask = (centerCoherence * bandWeight * vocalStrength).coerceIn(0f, 1f)

                val vR = mRe * vocalMask
                val vI = mIm * vocalMask
                val keepMRe = mRe * (1f - vocalMask)
                val keepMIm = mIm * (1f - vocalMask)

                vReal[k] = vR
                vImag[k] = vI
                iRealL[k] = keepMRe + sRe
                iImagL[k] = keepMIm + sIm
                iRealR[k] = keepMRe - sRe
                iImagR[k] = keepMIm - sIm

                if (k > 0 && k < halfFft) {
                    val mirror = fftSize - k
                    vReal[mirror] = vR
                    vImag[mirror] = -vI
                    iRealL[mirror] = iRealL[k]
                    iImagL[mirror] = -iImagL[k]
                    iRealR[mirror] = iRealR[k]
                    iImagR[mirror] = -iImagR[k]
                }
            }

            fft(iRealL, iImagL, invert = true)
            fft(iRealR, iImagR, invert = true)
            fft(vReal, vImag, invert = true)

            for (i in 0 until fftSize) {
                val outIdx = pos + i
                if (outIdx < len) {
                    val w = window[i]
                    instrL[outIdx] += iRealL[i] * w
                    instrR[outIdx] += iRealR[i] * w
                    vocalL[outIdx] += vReal[i] * w
                    vocalR[outIdx] += vReal[i] * w
                    normAcc[outIdx] += w * w
                }
            }

            pos += hopSize
            frameIdx++
            if (frameIdx % 25 == 0) {
                onProgress((frameIdx.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f))
            }
        }

        for (i in 0 until len) {
            val d = normAcc[i].coerceAtLeast(0.15f)
            instrL[i] = (instrL[i] / d).coerceIn(-1f, 1f)
            instrR[i] = (instrR[i] / d).coerceIn(-1f, 1f)
            vocalL[i] = (vocalL[i] / d).coerceIn(-1f, 1f)
            vocalR[i] = (vocalR[i] / d).coerceIn(-1f, 1f)
        }
        onProgress(1f)
        return (instrL to instrR) to (vocalL to vocalR)
    }

    private fun vocalSuppressionScale(s: Float): Float = s.coerceIn(0.4f, 1.0f)

    private fun processStftStemsWav(
        srcWav: File,
        instrWav: File?,
        vocalWav: File?,
        vocalStrength: Float,
        preserveBass: Boolean,
        onProgress: (Float) -> Unit
    ) {
        val (leftIn, rightIn) = readStereoWavFrames(srcWav)
        val (instrPair, vocalPair) = processStftStemsPcm(
            leftIn = leftIn,
            rightIn = rightIn,
            vocalStrength = vocalStrength,
            preserveBass = preserveBass,
            onProgress = onProgress
        )
        instrWav?.let { writeStereoWavFromFloats(instrPair.first, instrPair.second, it) }
        vocalWav?.let { writeStereoWavFromFloats(vocalPair.first, vocalPair.second, it) }
    }

    private fun writeStereoWavFromFloats(left: FloatArray, right: FloatArray, destWav: File) {
        val len = minOf(left.size, right.size)
        BufferedOutputStream(FileOutputStream(destWav), 64 * 1024).use { out ->
            out.write(ByteArray(44))
            val buf = ByteBuffer.allocate(4096 * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until len) {
                buf.putShort((left[i] * 32767f).roundToInt().coerceIn(-32768, 32767).toShort())
                buf.putShort((right[i] * 32767f).roundToInt().coerceIn(-32768, 32767).toShort())
                if (!buf.hasRemaining()) {
                    out.write(buf.array(), 0, buf.position())
                    buf.clear()
                }
            }
            if (buf.position() > 0) {
                out.write(buf.array(), 0, buf.position())
            }
            out.flush()
        }
        patchWavHeader(destWav, len * 4L)
    }

    private fun convertWavToStandardMidi(
        srcWav: File,
        destMidi: File,
        programNumber: Int,
        sensitivity: Float,
        onProgress: (Float) -> Unit
    ) {
        val (left, right) = readStereoWavFrames(srcWav)
        val mono = FloatArray(left.size) { i -> 0.5f * (left[i] + right[i]) }
        val midiBytes = transcribeMonoPcmToMidiBytes(
            monoPcm = mono,
            sampleRate = SAMPLE_RATE,
            programNumber = programNumber,
            sensitivity = sensitivity,
            onProgress = onProgress
        )
        destMidi.writeBytes(midiBytes)
    }

    /**
     * Pure Kotlin open-source polyphonic FFT + Harmonic Product Spectrum transcription -> SMF Type 0 (.mid).
     */
    internal fun transcribeMonoPcmToMidiBytes(
        monoPcm: FloatArray,
        sampleRate: Int = SAMPLE_RATE,
        programNumber: Int = 0,
        sensitivity: Float = 0.65f,
        onProgress: (Float) -> Unit = {}
    ): ByteArray {
        val fftSize = 4096
        val hopSize = 1024 // ~23.2 ms @ 44.1kHz
        val ticksPerQuarter = 480 // @ 120 BPM => 500,000 us/quarter => 1.04167 ms/tick
        val ticksPerFrame = ((hopSize.toDouble() / sampleRate.toDouble()) * 960.0).roundToInt().coerceAtLeast(1)

        val window = FloatArray(fftSize) { i ->
            (0.5f * (1f - cos(2.0 * PI * i / fftSize))).toFloat()
        }
        val real = FloatArray(fftSize)
        val imag = FloatArray(fftSize)
        val mag = FloatArray(fftSize / 2)

        data class MidiEvent(val tick: Int, val status: Int, val data1: Int, val data2: Int)
        val events = mutableListOf<MidiEvent>()

        val activeNotes = HashMap<Int, Int>() // midiNote -> frameStarted
        val thresholdFactor = (1.15f - sensitivity * 0.75f).coerceIn(0.25f, 1.0f)

        val totalFrames = (monoPcm.size / hopSize).coerceAtLeast(1)
        var pos = 0
        var frameIdx = 0

        while (pos < monoPcm.size) {
            var rmsSum = 0.0
            for (i in 0 until fftSize) {
                val idx = pos + i
                val s = if (idx < monoPcm.size) monoPcm[idx] else 0f
                rmsSum += s * s
                real[i] = s * window[i]
                imag[i] = 0f
            }
            val rms = sqrt(rmsSum / fftSize).toFloat()

            fft(real, imag, invert = false)
            var peakMag = 0f
            for (k in 0 until fftSize / 2) {
                val m = sqrt(real[k] * real[k] + imag[k] * imag[k])
                mag[k] = m
                if (m > peakMag) peakMag = m
            }

            val detectedNotes = HashMap<Int, Int>() // note -> velocity
            if (rms > 0.008f && peakMag > 1.5f) {
                val noteFloor = peakMag * 0.24f * thresholdFactor
                val binMin = ((65.0 * fftSize) / sampleRate).roundToInt().coerceAtLeast(3)
                val binMax = ((3200.0 * fftSize) / sampleRate).roundToInt().coerceAtMost(fftSize / 3)

                // Find top 4 harmonic-weighted spectral peaks
                val peaks = mutableListOf<Pair<Int, Float>>()
                for (k in (binMin + 1) until (binMax - 1)) {
                    val m = mag[k]
                    if (m > noteFloor && m >= mag[k - 1] && m >= mag[k + 1]) {
                        val h2 = if (k * 2 < mag.size) mag[k * 2] else 0f
                        val h3 = if (k * 3 < mag.size) mag[k * 3] else 0f
                        val hpsScore = m + h2 * 0.35f + h3 * 0.18f
                        peaks.add(k to hpsScore)
                    }
                }
                peaks.sortByDescending { it.second }

                for ((bin, score) in peaks.take(4)) {
                    val freq = bin.toDouble() * sampleRate.toDouble() / fftSize.toDouble()
                    val midiNote = (69.0 + 12.0 * log2(freq / 440.0)).roundToInt()
                    if (midiNote in 24..100 && !detectedNotes.containsKey(midiNote)) {
                        val vel = ((score / peakMag.coerceAtLeast(1f)) * 105f).roundToInt().coerceIn(40, 120)
                        detectedNotes[midiNote] = vel
                    }
                }
            }

            val currentTick = frameIdx * ticksPerFrame
            // Stop notes no longer present (with minimum 2 frames sustain to avoid trill chatter)
            val toStop = activeNotes.filterKeys { !detectedNotes.containsKey(it) }
            toStop.forEach { (note, startFrame) ->
                if (frameIdx - startFrame >= 2) {
                    events += MidiEvent(currentTick, 0x80, note, 0)
                    activeNotes.remove(note)
                }
            }

            // Trigger newly detected notes
            detectedNotes.forEach { (note, vel) ->
                if (!activeNotes.containsKey(note)) {
                    activeNotes[note] = frameIdx
                    events += MidiEvent(currentTick, 0x90, note, vel)
                }
            }

            pos += hopSize
            frameIdx++
            if (frameIdx % 40 == 0) {
                onProgress((frameIdx.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f))
            }
        }

        val endTick = frameIdx * ticksPerFrame
        activeNotes.keys.forEach { note ->
            events += MidiEvent(endTick, 0x80, note, 0)
        }
        events.sortBy { it.tick }

        // Encode Standard MIDI File Format 0
        val trackBaos = ByteArrayOutputStream()
        val trk = DataOutputStream(trackBaos)
        // Tempo meta-event: 120 BPM (500,000 us = 0x07A120)
        writeVarLen(trk, 0)
        trk.writeByte(0xFF)
        trk.writeByte(0x51)
        trk.writeByte(0x03)
        trk.writeByte(0x07)
        trk.writeByte(0xA1)
        trk.writeByte(0x20)

        // Program Change on channel 0
        writeVarLen(trk, 0)
        trk.writeByte(0xC0)
        trk.writeByte(programNumber.coerceIn(0, 127))

        var lastTick = 0
        for (ev in events) {
            val delta = (ev.tick - lastTick).coerceAtLeast(0)
            lastTick = ev.tick
            writeVarLen(trk, delta)
            trk.writeByte(ev.status)
            trk.writeByte(ev.data1 and 0x7F)
            trk.writeByte(ev.data2 and 0x7F)
        }

        // End of Track meta event
        writeVarLen(trk, 0)
        trk.writeByte(0xFF)
        trk.writeByte(0x2F)
        trk.writeByte(0x00)
        trk.flush()

        val trackBytes = trackBaos.toByteArray()
        val fileBaos = ByteArrayOutputStream()
        val dos = DataOutputStream(fileBaos)
        dos.writeBytes("MThd")
        dos.writeInt(6)
        dos.writeShort(0) // Format 0
        dos.writeShort(1) // 1 track
        dos.writeShort(ticksPerQuarter)
        dos.writeBytes("MTrk")
        dos.writeInt(trackBytes.size)
        dos.write(trackBytes)
        dos.flush()
        onProgress(1f)
        return fileBaos.toByteArray()
    }

    private fun writeVarLen(out: DataOutputStream, value: Int) {
        var v = value.coerceAtLeast(0)
        var buffer = v and 0x7F
        while ((v shr 7) > 0) {
            v = v shr 7
            buffer = (buffer shl 8) or ((v and 0x7F) or 0x80)
        }
        while (true) {
            out.writeByte(buffer and 0xFF)
            if ((buffer and 0x80) != 0) {
                buffer = buffer shr 8
            } else {
                break
            }
        }
    }

    internal fun fft(real: FloatArray, imag: FloatArray, invert: Boolean) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = 2.0 * PI / len * if (invert) 1.0 else -1.0
            val wlenRe = cos(ang).toFloat()
            val wlenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                for (k in 0 until (len / 2)) {
                    val uRe = real[i + k]
                    val uIm = imag[i + k]
                    val vRe = real[i + k + len / 2] * wRe - imag[i + k + len / 2] * wIm
                    val vIm = real[i + k + len / 2] * wIm + imag[i + k + len / 2] * wRe
                    real[i + k] = uRe + vRe
                    imag[i + k] = uIm + vIm
                    real[i + k + len / 2] = uRe - vRe
                    imag[i + k + len / 2] = uIm - vIm
                    val nextWRe = wRe * wlenRe - wIm * wlenIm
                    wIm = wRe * wlenIm + wIm * wlenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
        if (invert) {
            val invN = 1f / n
            for (i in 0 until n) {
                real[i] *= invN
                imag[i] *= invN
            }
        }
    }

    private fun uniqueOutFile(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        var idx = 1
        while (f.exists() && idx < 999) {
            f = File(dir, if (ext.isNotEmpty()) "$base ($idx).$ext" else "$base ($idx)")
            idx++
        }
        return f
    }

    private fun writeWavHeader(file: File, dataSize: Long) {
        FileOutputStream(file).use { out ->
            out.write(buildWavHeader(dataSize))
        }
    }

    private fun patchWavHeader(file: File, dataSize: Long) {
        java.io.RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(buildWavHeader(dataSize))
        }
    }

    private fun buildWavHeader(dataSize: Long): ByteArray {
        val totalSize = dataSize + 36L
        val byteRate = SAMPLE_RATE * 2 * 2
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put('R'.code.toByte()); put('I'.code.toByte()); put('F'.code.toByte()); put('F'.code.toByte())
            putInt(totalSize.toInt())
            put('W'.code.toByte()); put('A'.code.toByte()); put('V'.code.toByte()); put('E'.code.toByte())
            put('f'.code.toByte()); put('m'.code.toByte()); put('t'.code.toByte()); put(' '.code.toByte())
            putInt(16)
            putShort(1) // PCM
            putShort(2) // Stereo
            putInt(SAMPLE_RATE)
            putInt(byteRate)
            putShort(4)
            putShort(16)
            put('d'.code.toByte()); put('a'.code.toByte()); put('t'.code.toByte()); put('a'.code.toByte())
            putInt(dataSize.toInt())
        }.array()
    }

    data class MediaAudioSummary(
        val durationMs: Long,
        val hasVideo: Boolean,
        val videoWidth: Int,
        val videoHeight: Int,
        val waveformPeaks: List<Float>
    )

    suspend fun probeMediaSummary(
        context: Context,
        inputPathOrUri: String,
        bucketCount: Int = 180
    ): MediaAudioSummary = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        try {
            if (inputPathOrUri.startsWith("content://", ignoreCase = true) ||
                inputPathOrUri.startsWith("file://", ignoreCase = true)
            ) {
                extractor.setDataSource(context, Uri.parse(inputPathOrUri), null)
            } else {
                extractor.setDataSource(inputPathOrUri)
            }

            var audioIdx = -1
            var audioFmt: MediaFormat? = null
            var hasVideo = false
            var videoW = 0
            var videoH = 0
            var maxDurationUs = 0L

            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                val dur = if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                    fmt.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(0L)
                } else 0L
                if (dur > maxDurationUs) maxDurationUs = dur

                if (mime.startsWith("video/", ignoreCase = true)) {
                    hasVideo = true
                    if (fmt.containsKey(MediaFormat.KEY_WIDTH)) videoW = fmt.getInteger(MediaFormat.KEY_WIDTH)
                    if (fmt.containsKey(MediaFormat.KEY_HEIGHT)) videoH = fmt.getInteger(MediaFormat.KEY_HEIGHT)
                } else if (audioIdx < 0 && mime.startsWith("audio/", ignoreCase = true)) {
                    audioIdx = i
                    audioFmt = fmt
                }
            }

            val durationMs = (maxDurationUs / 1000L).coerceAtLeast(1000L)
            val peaks = if (audioIdx >= 0 && audioFmt != null && maxDurationUs > 0L) {
                extractSeekSampledPeaks(extractor, audioIdx, audioFmt, maxDurationUs, bucketCount.coerceIn(32, 360))
            } else {
                List(bucketCount.coerceIn(32, 360)) { 0.35f }
            }

            MediaAudioSummary(
                durationMs = durationMs,
                hasVideo = hasVideo,
                videoWidth = videoW,
                videoHeight = videoH,
                waveformPeaks = peaks
            )
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun extractSeekSampledPeaks(
        extractor: MediaExtractor,
        audioIdx: Int,
        audioFmt: MediaFormat,
        durationUs: Long,
        bucketCount: Int
    ): List<Float> {
        val peaks = MutableList(bucketCount) { 0.15f }
        val mime = audioFmt.getString(MediaFormat.KEY_MIME) ?: return peaks
        val codec = runCatching { MediaCodec.createDecoderByType(mime) }.getOrNull() ?: return peaks

        try {
            extractor.selectTrack(audioIdx)
            codec.configure(audioFmt, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            for (b in 0 until bucketCount) {
                val targetUs = ((b.toDouble() + 0.5) / bucketCount.toDouble() * durationUs.toDouble()).toLong()
                extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()

                var localPeak = 0f
                var decodedSamples = 0
                var attempts = 0
                while (attempts < 10 && decodedSamples < 2048) {
                    attempts++
                    val inIdx = codec.dequeueInputBuffer(4000L)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)
                        if (buf != null) {
                            val size = extractor.readSampleData(buf, 0)
                            if (size > 0) {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            } else {
                                break
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 4000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size >= 2) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val sb = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            while (sb.hasRemaining()) {
                                val v = kotlin.math.abs(sb.get().toInt()) / 32768f
                                if (v > localPeak) localPeak = v
                                decodedSamples++
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                    }
                }
                peaks[b] = localPeak.coerceIn(0.06f, 1.0f)
            }
        } catch (_: Throwable) {
            // Fallback smooth waveform if codec seek probe is restricted
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
        }

        val maxPeak = peaks.maxOrNull()?.coerceAtLeast(0.08f) ?: 1f
        return peaks.map { (it / maxPeak).coerceIn(0.08f, 1.0f) }
    }

    /**
     * Detects quiet gaps in normalized waveform / energy envelope to propose track split timestamps (in ms).
     * Pure Kotlin algorithm suitable for long multi-song mixes (e.g. 10 tracks inside a single MP3).
     */
    fun detectSplitPointsFromEnvelope(
        peaks: List<Float>,
        durationMs: Long,
        minSilenceRatio: Float = 0.24f,
        minSegmentMs: Long = 15_000L,
        maxSplits: Int = 30
    ): List<Long> {
        if (peaks.size < 12 || durationMs <= minSegmentMs * 2) return emptyList()
        val msPerBucket = durationMs.toDouble() / peaks.size.toDouble()
        val result = mutableListOf<Long>()
        var lastSplitMs = 0L

        var i = 1
        while (i < peaks.size - 1 && result.size < maxSplits) {
            if (peaks[i] <= minSilenceRatio) {
                var endIdx = i
                var minIdx = i
                var minVal = peaks[i]
                while (endIdx + 1 < peaks.size && peaks[endIdx + 1] <= minSilenceRatio * 1.15f) {
                    endIdx++
                    if (peaks[endIdx] < minVal) {
                        minVal = peaks[endIdx]
                        minIdx = endIdx
                    }
                }
                val centerMs = ((minIdx + 0.5) * msPerBucket).toLong()
                if (centerMs - lastSplitMs >= minSegmentMs && durationMs - centerMs >= minSegmentMs) {
                    result += centerMs
                    lastSplitMs = centerMs
                }
                i = endIdx + 1
            } else {
                i++
            }
        }
        return result
    }

    suspend fun detectTrackSplitPoints(
        context: Context,
        inputPathOrUri: String,
        durationMs: Long,
        bucketCount: Int = 360
    ): List<Long> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        try {
            if (inputPathOrUri.startsWith("content://", ignoreCase = true) ||
                inputPathOrUri.startsWith("file://", ignoreCase = true)
            ) {
                extractor.setDataSource(context, Uri.parse(inputPathOrUri), null)
            } else {
                extractor.setDataSource(inputPathOrUri)
            }
            var audioIdx = -1
            var audioFmt: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/", ignoreCase = true)) {
                    audioIdx = i
                    audioFmt = fmt
                    break
                }
            }
            if (audioIdx < 0 || audioFmt == null) return@withContext emptyList()
            val peaks = extractSeekSampledPeaks(
                extractor = extractor,
                audioIdx = audioIdx,
                audioFmt = audioFmt,
                durationUs = durationMs * 1000L,
                bucketCount = bucketCount
            )
            val minSeg = when {
                durationMs < 180_000L -> 8_000L
                durationMs < 600_000L -> 15_000L
                else -> 25_000L
            }
            detectSplitPointsFromEnvelope(
                peaks = peaks,
                durationMs = durationMs,
                minSilenceRatio = 0.25f,
                minSegmentMs = minSeg
            )
        } finally {
            runCatching { extractor.release() }
        }
    }

    suspend fun exportAudioRangeToWav(
        context: Context,
        inputPathOrUri: String,
        destWav: File,
        startMs: Long,
        endMs: Long,
        speed: Float = 1.0f,
        volume: Float = 1.0f,
        fadeInMs: Long = 0L,
        fadeOutMs: Long = 0L
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val fullTempWav = File.createTempFile("prism_cut_full_", ".wav", context.cacheDir)
            try {
                decodeMediaRangeToStereoWav(
                    context = context,
                    inputPathOrUri = inputPathOrUri,
                    destWav = fullTempWav,
                    startMs = startMs,
                    endMs = endMs
                )
                val (leftIn, rightIn) = readStereoWavFrames(fullTempWav)
                if (leftIn.isEmpty()) {
                    writeWavHeader(destWav, 0L)
                    return@runCatching destWav
                }

                val safeSpeed = speed.coerceIn(0.25f, 4.0f)
                val safeVol = volume.coerceIn(0f, 2.0f)
                val outLen = ((leftIn.size / safeSpeed).roundToInt()).coerceAtLeast(1)
                val outL = FloatArray(outLen)
                val outR = FloatArray(outLen)

                val fadeInSamples = ((fadeInMs / 1000.0) * SAMPLE_RATE).roundToInt().coerceIn(0, outLen / 2)
                val fadeOutSamples = ((fadeOutMs / 1000.0) * SAMPLE_RATE).roundToInt().coerceIn(0, outLen / 2)

                for (i in 0 until outLen) {
                    val srcPos = (i * safeSpeed.toDouble()).coerceAtMost((leftIn.size - 1).toDouble())
                    val i0 = srcPos.toInt()
                    val i1 = (i0 + 1).coerceAtMost(leftIn.size - 1)
                    val frac = (srcPos - i0).toFloat()

                    var l = leftIn[i0] + (leftIn[i1] - leftIn[i0]) * frac
                    var r = rightIn[i0] + (rightIn[i1] - rightIn[i0]) * frac

                    var env = safeVol
                    if (fadeInSamples > 0 && i < fadeInSamples) {
                        env *= (i.toFloat() / fadeInSamples.toFloat())
                    }
                    if (fadeOutSamples > 0 && i >= outLen - fadeOutSamples) {
                        val rem = (outLen - 1 - i).coerceAtLeast(0)
                        env *= (rem.toFloat() / fadeOutSamples.toFloat())
                    }
                    outL[i] = (l * env).coerceIn(-1f, 1f)
                    outR[i] = (r * env).coerceIn(-1f, 1f)
                }

                writeStereoWavFromFloats(outL, outR, destWav)
                destWav
            } finally {
                runCatching { fullTempWav.delete() }
            }
        }
    }

    private fun decodeMediaRangeToStereoWav(
        context: Context,
        inputPathOrUri: String,
        destWav: File,
        startMs: Long,
        endMs: Long
    ) {
        val extractor = MediaExtractor()
        try {
            if (inputPathOrUri.startsWith("content://", ignoreCase = true) ||
                inputPathOrUri.startsWith("file://", ignoreCase = true)
            ) {
                extractor.setDataSource(context, Uri.parse(inputPathOrUri), null)
            } else {
                extractor.setDataSource(inputPathOrUri)
            }

            var audioIdx = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/", ignoreCase = true)) {
                    audioIdx = i
                    inputFormat = fmt
                    break
                }
            }
            require(audioIdx >= 0 && inputFormat != null) { "No audio track found in media" }
            extractor.selectTrack(audioIdx)

            val startUs = (startMs * 1000L).coerceAtLeast(0L)
            val endUs = (endMs * 1000L).coerceAtLeast(startUs + 50_000L)
            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: "audio/mp4a-latm"
            var inRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else SAMPLE_RATE
            var inChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 2

            val codec = MediaCodec.createDecoderByType(mime)
            val tempPcm = File.createTempFile("prism_range_pcm_", ".bin", context.cacheDir)
            try {
                codec.configure(inputFormat, null, null, 0)
                codec.start()

                BufferedOutputStream(FileOutputStream(tempPcm), 64 * 1024).use { pcmOut ->
                    val bufferInfo = MediaCodec.BufferInfo()
                    var sawInputEos = false
                    var sawOutputEos = false

                    while (!sawOutputEos) {
                        if (!sawInputEos) {
                            val inIdx = codec.dequeueInputBuffer(10_000L)
                            if (inIdx >= 0) {
                                val buf = codec.getInputBuffer(inIdx) ?: continue
                                val pts = extractor.sampleTime
                                val sampleSize = extractor.readSampleData(buf, 0)
                                if (sampleSize < 0 || (pts >= 0L && pts > endUs + 250_000L)) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    sawInputEos = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                    extractor.advance()
                                }
                            }
                        }

                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                        when {
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                val outFmt = codec.outputFormat
                                if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                    inRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                }
                                if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                    inChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                                }
                            }
                            outIdx >= 0 -> {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null && bufferInfo.size > 0) {
                                    val pts = bufferInfo.presentationTimeUs
                                    if (pts in startUs..endUs) {
                                        outBuf.position(bufferInfo.offset)
                                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                        val bytes = ByteArray(bufferInfo.size)
                                        outBuf.get(bytes)
                                        pcmOut.write(bytes)
                                    }
                                }
                                codec.releaseOutputBuffer(outIdx, false)
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    sawOutputEos = true
                                }
                            }
                        }
                    }
                    pcmOut.flush()
                }
                writeNormalizedStereoWav(tempPcm, inRate.coerceAtLeast(8000), inChannels.coerceAtLeast(1), destWav)
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
                runCatching { tempPcm.delete() }
            }
        } finally {
            runCatching { extractor.release() }
        }
    }
}

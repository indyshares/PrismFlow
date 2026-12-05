package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jtransforms.fft.FloatFFT_1D
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class StemSeparationResult(
    val instrumentalFile: File?,
    val vocalFile: File?,
    val balancedMixFile: File? = null
)

data class InteractiveStemsSession(
    val sourceTitle: String,
    val sampleRate: Int,
    val instrLeft: ShortArray,
    val instrRight: ShortArray,
    val vocalLeft: ShortArray,
    val vocalRight: ShortArray
) {
    val frameCount: Int get() = minOf(instrLeft.size, instrRight.size, vocalLeft.size, vocalRight.size)
    val durationMs: Long get() = ((frameCount.toDouble() / sampleRate.toDouble()) * 1000.0).toLong().coerceAtLeast(0L)
}

enum class MidiInstrumentPreset(val label: String, val programNumber: Int) {
    PIANO("Grand Piano", 0),
    ELECTRIC_PIANO("Electric Piano", 4),
    ACOUSTIC_GUITAR("Nylon Guitar", 24),
    STRINGS("String Ensemble", 48),
    SYNTH_LEAD("Synth Lead", 80)
}

/**
 * 100% Free & Unlimited Open-Source Audio DSP Lab powered by JTransforms FFT + AOSP MediaCodec + FFmpeg:
 * - Multi-stage REPET / Harmonic-Percussive Source Separation (HPSS) + Stereo Azimuth Wiener Masking
 * - Parametric Vocal <-> Music Balance Slider (-1.0 Vocal Solo/Music Mute .. 0.0 Balanced .. +1.0 Vocal Mute/Karaoke)
 * - Real-time AudioTrack PCM Stem Preview Player for interactive slider monitoring
 * - JTransforms FFT + Harmonic Product Spectrum polyphonic transcription to Standard MIDI File (SMF .mid)
 */
object OpenSourceAudioProcessor {
    const val SAMPLE_RATE = 44100

    /**
     * Maps stemBalance in [-1f..+1f] to (vocalGain, musicGain):
     * - `-1.0f`: 100% Vocals, 0% Music (Music Muted / Vocal Solo)
     * - ` 0.0f`: 100% Vocals, 100% Music (Balanced Original)
     * - `+1.0f`: 0% Vocals, 100% Music (Vocals Muted / Pure Instrumental)
     */
    fun computeStemGains(balance: Float): Pair<Float, Float> {
        val b = balance.coerceIn(-1f, 1f)
        return if (b <= 0f) {
            1.0f to (1.0f + b).coerceIn(0f, 1f)
        } else {
            (1.0f - b).coerceIn(0f, 1f) to 1.0f
        }
    }

    fun mixStemsWithBalance(
        instrL: FloatArray,
        instrR: FloatArray,
        vocalL: FloatArray,
        vocalR: FloatArray,
        balance: Float
    ): Pair<FloatArray, FloatArray> {
        val len = minOf(instrL.size, instrR.size, vocalL.size, vocalR.size)
        val outL = FloatArray(len)
        val outR = FloatArray(len)
        val (vocalGain, musicGain) = computeStemGains(balance)
        for (i in 0 until len) {
            val l = instrL[i] * musicGain + vocalL[i] * vocalGain
            val r = instrR[i] * musicGain + vocalR[i] * vocalGain
            outL[i] = softClipSample(l)
            outR[i] = softClipSample(r)
        }
        return outL to outR
    }

    private fun softClipSample(x: Float): Float {
        val ax = abs(x)
        return if (ax <= 0.92f) {
            x
        } else {
            val sign = if (x >= 0f) 1f else -1f
            val over = ax - 0.92f
            (sign * (0.92f + (over / (1f + over * 4.5f)) * 0.08f)).coerceIn(-1f, 1f)
        }
    }

    suspend fun separateVocalsAndMusic(
        context: Context,
        inputPathOrUri: String,
        outputDir: File,
        baseName: String,
        produceInstrumental: Boolean,
        produceVocal: Boolean,
        vocalSuppressionStrength: Float = 0.92f,
        preserveBass: Boolean = true,
        stemBalance: Float = 1.0f,
        produceBalancedMix: Boolean = false,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<StemSeparationResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (!outputDir.exists()) outputDir.mkdirs()
            val decodedWav = File.createTempFile("prism_stems_src_", ".wav", context.cacheDir)
            try {
                onProgress(0.05f, "Decoding audio stream…")
                decodeMediaToStereoWav(context, inputPathOrUri, decodedWav) { p ->
                    onProgress(0.05f + p * 0.28f, "Decoding PCM… ${(p * 100).toInt()}%")
                }

                val instrOut = if (produceInstrumental) {
                    uniqueOutFile(outputDir, "${baseName} (Vocal Cut).wav")
                } else null
                val vocalOut = if (produceVocal) {
                    uniqueOutFile(outputDir, "${baseName} (Vocals).wav")
                } else null
                val mixOut = if (produceBalancedMix) {
                    val tag = when {
                        stemBalance <= -0.95f -> "Vocal Solo"
                        stemBalance >= 0.95f -> "Vocal Cut"
                        else -> "Balance Mix"
                    }
                    uniqueOutFile(outputDir, "${baseName} ($tag).wav")
                } else null

                onProgress(0.35f, "Running JTransforms HPSS + Spectral Wiener separation…")
                val (leftIn, rightIn) = readStereoWavFrames(decodedWav)
                val (instrPair, vocalPair) = processStftStemsPcm(
                    leftIn = leftIn,
                    rightIn = rightIn,
                    vocalStrength = vocalSuppressionStrength.coerceIn(0.4f, 1.0f),
                    preserveBass = preserveBass,
                    onProgress = { p ->
                        onProgress(0.35f + p * 0.57f, "Separating stems… ${(p * 100).toInt()}%")
                    }
                )

                onProgress(0.93f, "Writing high-precision stems…")
                instrOut?.let { writeStereoWavFromFloats(instrPair.first, instrPair.second, it) }
                vocalOut?.let { writeStereoWavFromFloats(vocalPair.first, vocalPair.second, it) }
                mixOut?.let { dest ->
                    val (mixL, mixR) = mixStemsWithBalance(
                        instrL = instrPair.first,
                        instrR = instrPair.second,
                        vocalL = vocalPair.first,
                        vocalR = vocalPair.second,
                        balance = stemBalance
                    )
                    writeStereoWavFromFloats(mixL, mixR, dest)
                }

                onProgress(1.0f, "Stem separation ready")
                StemSeparationResult(
                    instrumentalFile = instrOut,
                    vocalFile = vocalOut,
                    balancedMixFile = mixOut
                )
            } finally {
                runCatching { decodedWav.delete() }
            }
        }
    }

    suspend fun prepareInteractiveStems(
        context: Context,
        inputPathOrUri: String,
        sourceTitle: String,
        vocalSuppressionStrength: Float = 0.92f,
        preserveBass: Boolean = true,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<InteractiveStemsSession> = withContext(Dispatchers.IO) {
        runCatching {
            val decodedWav = File.createTempFile("prism_live_stems_", ".wav", context.cacheDir)
            try {
                onProgress(0.05f, "Decoding audio stream…")
                decodeMediaToStereoWav(context, inputPathOrUri, decodedWav) { p ->
                    onProgress(0.05f + p * 0.30f, "Decoding PCM… ${(p * 100).toInt()}%")
                }
                val (leftIn, rightIn) = readStereoWavFrames(decodedWav)
                onProgress(0.36f, "Analyzing Vocal + Instrumental stems (JTransforms HPSS)…")
                val (instrPair, vocalPair) = processStftStemsPcm(
                    leftIn = leftIn,
                    rightIn = rightIn,
                    vocalStrength = vocalSuppressionStrength.coerceIn(0.4f, 1.0f),
                    preserveBass = preserveBass,
                    onProgress = { p ->
                        onProgress(0.36f + p * 0.62f, "Separating stems… ${(p * 100).toInt()}%")
                    }
                )
                val len = minOf(
                    instrPair.first.size, instrPair.second.size,
                    vocalPair.first.size, vocalPair.second.size
                )
                val iL = ShortArray(len) { idx -> (instrPair.first[idx] * 32767f).roundToInt().coerceIn(-32768, 32767).toShort() }
                val iR = ShortArray(len) { idx -> (instrPair.second[idx] * 32767f).roundToInt().coerceIn(-32768, 32767).toShort() }
                val vL = ShortArray(len) { idx -> (vocalPair.first[idx] * 32767f).roundToInt().coerceIn(-32768, 32767).toShort() }
                val vR = ShortArray(len) { idx -> (vocalPair.second[idx] * 32767f).roundToInt().coerceIn(-32768, 32767).toShort() }
                onProgress(1.0f, "Interactive stem mixer ready")
                InteractiveStemsSession(
                    sourceTitle = sourceTitle,
                    sampleRate = SAMPLE_RATE,
                    instrLeft = iL,
                    instrRight = iR,
                    vocalLeft = vL,
                    vocalRight = vR
                )
            } finally {
                runCatching { decodedWav.delete() }
            }
        }
    }

    suspend fun exportInteractiveSessionMix(
        session: InteractiveStemsSession,
        outputDir: File,
        fileNameBase: String,
        balance: Float
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!outputDir.exists()) outputDir.mkdirs()
            val outFile = uniqueOutFile(outputDir, "$fileNameBase.wav")
            val len = session.frameCount
            val (vocalGain, musicGain) = computeStemGains(balance)
            BufferedOutputStream(FileOutputStream(outFile), 64 * 1024).use { out ->
                out.write(ByteArray(44))
                val buf = ByteBuffer.allocate(4096 * 4).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until len) {
                    val mixL = session.instrLeft[i] * musicGain + session.vocalLeft[i] * vocalGain
                    val mixR = session.instrRight[i] * musicGain + session.vocalRight[i] * vocalGain
                    val sL = softClipSample(mixL / 32768f) * 32767f
                    val sR = softClipSample(mixR / 32768f) * 32767f
                    buf.putShort(sL.roundToInt().coerceIn(-32768, 32767).toShort())
                    buf.putShort(sR.roundToInt().coerceIn(-32768, 32767).toShort())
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
            patchWavHeader(outFile, len * 4L)
            outFile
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
        val codecResult = runCatching {
            decodeMediaWithMediaCodec(context, inputPathOrUri, destWav, onProgress)
        }
        if (codecResult.isSuccess && destWav.exists() && destWav.length() > 1024L) {
            return
        }

        // Fallback to bundled FFmpeg so WebM/Opus/MKV/FLAC/content:// URIs decode reliably without OOM
        val ffOk = decodeRangeWithFfmpeg(
            context = context,
            inputPathOrUri = inputPathOrUri,
            destWav = destWav,
            startMs = null,
            endMs = null
        )
        if (ffOk && destWav.exists() && destWav.length() > 44L) {
            onProgress(1.0f)
            return
        }
        codecResult.exceptionOrNull()?.let { throw it }
        throw IllegalStateException("Unable to decode audio stream from media")
    }

    private fun decodeMediaWithMediaCodec(
        context: Context,
        inputPathOrUri: String,
        destWav: File,
        onProgress: (Float) -> Unit
    ) {
        val extractor = MediaExtractor()
        try {
            setExtractorDataSource(extractor, context, inputPathOrUri)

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
            var isFloatPcm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                inputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                inputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT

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
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                                    outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                                ) {
                                    isFloatPcm = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                                }
                            }
                            outIdx >= 0 -> {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null && bufferInfo.size > 0) {
                                    outBuf.position(bufferInfo.offset)
                                    outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                    val bytes = ByteArray(bufferInfo.size)
                                    outBuf.get(bytes)
                                    if (isFloatPcm) {
                                        writeFloatBytesAsPcm16(bytes, pcmOut)
                                    } else {
                                        pcmOut.write(bytes)
                                    }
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

                // Write normalized 44.1kHz stereo 16-bit WAV cleanly via chunked streaming (no full-file heap spike)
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

    private fun writeFloatBytesAsPcm16(floatBytes: ByteArray, pcmOut: BufferedOutputStream) {
        val sampleCount = floatBytes.size / 4
        if (sampleCount <= 0) return
        val fb = ByteBuffer.wrap(floatBytes, 0, sampleCount * 4).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        val sb = ByteBuffer.allocate(sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            val s = (fb.get() * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
            sb.putShort(s)
        }
        pcmOut.write(sb.array())
    }

    private fun writeNormalizedStereoWav(
        rawPcmFile: File,
        srcRate: Int,
        srcChannels: Int,
        destWav: File
    ) {
        val frameBytes = srcChannels * 2
        val totalFrames = (rawPcmFile.length() / frameBytes.toLong()).toInt().coerceAtLeast(0)
        if (totalFrames <= 0) {
            writeWavHeader(destWav, 0)
            return
        }

        val step = srcRate.toDouble() / SAMPLE_RATE.toDouble()
        val outFrames = ((totalFrames.toDouble() / srcRate.toDouble()) * SAMPLE_RATE.toDouble())
            .roundToInt().coerceAtLeast(1)

        // Chunked file reader so a long mix never allocates one giant PCM array in RAM
        val chunkFrames = 16384
        var chunkStartFrame = -1
        var chunkFramesCount = 0
        val chunkShorts = ShortArray(chunkFrames * srcChannels)
        val rawChunkBuf = ByteArray(chunkFrames * frameBytes)

        java.io.RandomAccessFile(rawPcmFile, "r").use { raf ->
            fun ensureFrameLoaded(frameIdx: Int) {
                if (frameIdx >= chunkStartFrame && frameIdx < chunkStartFrame + chunkFramesCount) return
                val start = (frameIdx - 2).coerceIn(0, (totalFrames - 1).coerceAtLeast(0))
                val toReadFrames = minOf(chunkFrames, totalFrames - start)
                val toReadBytes = toReadFrames * frameBytes
                raf.seek(start.toLong() * frameBytes.toLong())
                raf.readFully(rawChunkBuf, 0, toReadBytes)
                val sb = ByteBuffer.wrap(rawChunkBuf, 0, toReadBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                sb.get(chunkShorts, 0, toReadFrames * srcChannels)
                chunkStartFrame = start
                chunkFramesCount = toReadFrames
            }

            fun sampleAt(frameIdx: Int, ch: Int): Float {
                val safeFrame = frameIdx.coerceIn(0, totalFrames - 1)
                ensureFrameLoaded(safeFrame)
                val localIdx = safeFrame - chunkStartFrame
                val safeCh = ch.coerceIn(0, srcChannels - 1)
                return chunkShorts[localIdx * srcChannels + safeCh].toFloat()
            }

            BufferedOutputStream(FileOutputStream(destWav), 64 * 1024).use { out ->
                out.write(ByteArray(44))
                val outBuf = ByteBuffer.allocate(4096 * 4).order(ByteOrder.LITTLE_ENDIAN)

                for (f in 0 until outFrames) {
                    val srcPos = (f * step).coerceAtMost((totalFrames - 1).toDouble())
                    val idx0 = srcPos.toInt()
                    val idx1 = (idx0 + 1).coerceAtMost(totalFrames - 1)
                    val frac = (srcPos - idx0).toFloat()

                    val l0 = sampleAt(idx0, 0)
                    val l1 = sampleAt(idx1, 0)
                    val left = (l0 + (l1 - l0) * frac).roundToInt().coerceIn(-32768, 32767).toShort()

                    val right = if (srcChannels >= 2) {
                        val r0 = sampleAt(idx0, 1)
                        val r1 = sampleAt(idx1, 1)
                        (r0 + (r1 - r0) * frac).roundToInt().coerceIn(-32768, 32767).toShort()
                    } else {
                        left
                    }

                    outBuf.putShort(left)
                    outBuf.putShort(right)
                    if (!outBuf.hasRemaining()) {
                        out.write(outBuf.array(), 0, outBuf.position())
                        outBuf.clear()
                    }
                }
                if (outBuf.position() > 0) {
                    out.write(outBuf.array(), 0, outBuf.position())
                }
                out.flush()
            }
        }
        patchWavHeader(destWav, outFrames * 4L)
    }

    private fun readStereoWavFrames(wavFile: File): Pair<FloatArray, FloatArray> =
        readWavStereoFramesStreaming(wavFile)

    /**
     * Streams a 16-bit stereo WAV into FloatArrays using a small I/O buffer (no duplicate full-file ByteArray)
     * and scans WAV RIFF chunks so both AOSP and FFmpeg WAV outputs (with optional LIST/INFO chunks) parse accurately.
     */
    fun readWavStereoFramesStreaming(wavFile: File): Pair<FloatArray, FloatArray> {
        if (!wavFile.exists() || wavFile.length() <= 44L) return FloatArray(0) to FloatArray(0)
        java.io.RandomAccessFile(wavFile, "r").use { raf ->
            val fileLen = raf.length()
            var dataOffset = 44L
            var dataBytes = (fileLen - 44L).coerceAtLeast(0L)

            // Parse RIFF chunks cleanly starting at offset 12
            if (fileLen >= 44L) {
                val hdr = ByteArray(12)
                raf.seek(0L)
                raf.readFully(hdr)
                val riff = String(hdr, 0, 4, Charsets.US_ASCII)
                val wave = String(hdr, 8, 4, Charsets.US_ASCII)
                if (riff == "RIFF" && wave == "WAVE") {
                    var pos = 12L
                    val chunkHdr = ByteArray(8)
                    while (pos + 8L <= fileLen) {
                        raf.seek(pos)
                        raf.readFully(chunkHdr)
                        val id = String(chunkHdr, 0, 4, Charsets.US_ASCII)
                        val chunkSize = ByteBuffer.wrap(chunkHdr, 4, 4)
                            .order(ByteOrder.LITTLE_ENDIAN)
                            .int.toLong() and 0xFFFFFFFFL
                        if (id == "data") {
                            dataOffset = pos + 8L
                            dataBytes = minOf(chunkSize, (fileLen - dataOffset).coerceAtLeast(0L))
                            break
                        }
                        val nextPos = pos + 8L + chunkSize + (chunkSize and 1L)
                        if (nextPos <= pos) break
                        pos = nextPos
                    }
                }
            }

            val frameCount = (dataBytes / 4L).toInt().coerceAtLeast(0)
            if (frameCount <= 0) return FloatArray(0) to FloatArray(0)

            val left = FloatArray(frameCount)
            val right = FloatArray(frameCount)
            val buf = ByteArray(64 * 1024)
            raf.seek(dataOffset)

            var frameIdx = 0
            while (frameIdx < frameCount) {
                val remainingBytes = (frameCount - frameIdx) * 4
                val toRead = minOf(buf.size, remainingBytes)
                var readTotal = 0
                while (readTotal < toRead) {
                    val r = raf.read(buf, readTotal, toRead - readTotal)
                    if (r <= 0) break
                    readTotal += r
                }
                val usableFrames = readTotal / 4
                if (usableFrames <= 0) break
                val sb = ByteBuffer.wrap(buf, 0, usableFrames * 4)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asShortBuffer()
                for (i in 0 until usableFrames) {
                    left[frameIdx] = sb.get() / 32768f
                    right[frameIdx] = sb.get() / 32768f
                    frameIdx++
                }
            }
            return if (frameIdx < frameCount) {
                left.copyOf(frameIdx) to right.copyOf(frameIdx)
            } else {
                left to right
            }
        }
    }

    /**
     * Pro Open-Source Source Separation using JTransforms 75%-Overlap STFT + 2D HPSS + Stereo Azimuth Wiener Masking.
     * Stage 1: Complex STFT forward transform via JTransforms FloatFFT_1D.
     * Stage 2: Streaming 11-frame Temporal Harmonic vs 9-bin Spectral Percussive separation (HPSS) so center drums stay in Music.
     * Stage 3: Complex L/R Phase Coherence + Azimuth Center Index + Band Shaping + Temporally Smoothed Wiener Masking.
     */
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

        val fftSize = if (len >= 16384) 4096 else 2048
        val hopSize = fftSize / 4 // 75% overlap for artifact-free overlap-add
        val halfFft = fftSize / 2
        val bins = halfFft + 1
        val window = FloatArray(fftSize) { i ->
            (0.5f * (1f - cos(2.0 * PI * i / fftSize))).toFloat()
        }
        val fftEngine = FloatFFT_1D(fftSize.toLong())
        val sharpness = 1.65f + (1f - vocalSuppressionScale(vocalStrength)) * 2.8f

        val instrL = FloatArray(len)
        val instrR = FloatArray(len)
        val vocalL = FloatArray(len)
        val vocalR = FloatArray(len)
        val normAcc = FloatArray(len)

        val fftComplexL = FloatArray(fftSize * 2)
        val fftComplexR = FloatArray(fftSize * 2)
        val iComplexL = FloatArray(fftSize * 2)
        val iComplexR = FloatArray(fftSize * 2)
        val vComplexL = FloatArray(fftSize * 2)
        val vComplexR = FloatArray(fftSize * 2)

        // Sliding temporal window for Harmonic-Percussive Source Separation (HPSS)
        val hpssWin = 9 // 9 frames * 23ms ~ 210ms harmonic sustain context
        val hpssHalf = hpssWin / 2
        val ringPos = IntArray(hpssWin)
        val ringMidMag = Array(hpssWin) { FloatArray(bins) }
        val ringLRe = Array(hpssWin) { FloatArray(bins) }
        val ringLIm = Array(hpssWin) { FloatArray(bins) }
        val ringRRe = Array(hpssWin) { FloatArray(bins) }
        val ringRIm = Array(hpssWin) { FloatArray(bins) }

        val timeScratch = FloatArray(hpssWin)
        val freqScratch = FloatArray(9)
        val prevMask = FloatArray(bins)

        val hzPerBin = SAMPLE_RATE.toFloat() / fftSize.toFloat()
        val bandWeights = FloatArray(bins) { k ->
            val freq = k * hzPerBin
            when {
                preserveBass && freq < 130f -> 0.02f
                preserveBass && freq < 230f -> 0.02f + 0.98f * ((freq - 130f) / 100f)
                freq > 8600f -> 0.16f
                freq > 5800f -> 1.0f - 0.84f * ((freq - 5800f) / 2800f)
                else -> 1.0f
            }
        }

        val framePositions = ArrayList<Int>((len / hopSize) + 2)
        var pCursor = 0
        while (pCursor < len) {
            framePositions += pCursor
            pCursor += hopSize
        }
        val totalFrames = framePositions.size.coerceAtLeast(1)

        fun emitSynthesizedFrame(ringSlot: Int, validSlots: Int) {
            val outPos = ringPos[ringSlot]
            val lReArr = ringLRe[ringSlot]
            val lImArr = ringLIm[ringSlot]
            val rReArr = ringRRe[ringSlot]
            val rImArr = ringRIm[ringSlot]
            val centerMidMag = ringMidMag[ringSlot]

            for (k in 0..halfFft) {
                val lRe = lReArr[k]
                val lIm = lImArr[k]
                val rRe = rReArr[k]
                val rIm = rImArr[k]

                val mRe = 0.5f * (lRe + rRe)
                val mIm = 0.5f * (lIm + rIm)
                val sRe = 0.5f * (lRe - rRe)
                val sIm = 0.5f * (lIm - rIm)

                val lPow = lRe * lRe + lIm * lIm
                val rPow = rRe * rRe + rIm * rIm
                val midPow = mRe * mRe + mIm * mIm
                val sidePow = sRe * sRe + sIm * sIm

                // Complex L/R phase alignment (distinguishes panned reverb from lead vocal)
                val lrDot = lRe * rRe + lIm * rIm
                val phaseCoherence = ((2f * lrDot) / (lPow + rPow + 1e-12f)).coerceIn(0f, 1f)
                val azimuthCenter = (midPow / (midPow + sharpness * sidePow + 1e-12f)) *
                    (0.42f + 0.58f * phaseCoherence)

                // Stage 2: HPSS Median Filter (Time median = Harmonic vocal, Freq median = Percussive drum)
                val filledSlots = validSlots.coerceIn(1, hpssWin)
                for (t in 0 until filledSlots) {
                    timeScratch[t] = ringMidMag[t][k]
                }
                val hMed = fastMedian(timeScratch, filledSlots)

                var fCnt = 0
                for (dk in -4..4) {
                    val fk = k + dk
                    if (fk in 0..halfFft) {
                        freqScratch[fCnt++] = centerMidMag[fk]
                    }
                }
                val pMed = fastMedian(freqScratch, fCnt)
                val hPow = hMed * hMed
                val pPow = pMed * pMed
                val harmonicMask = (hPow + 1e-12f) / (hPow + 0.85f * pPow + 1e-12f)

                val rawVocalMask = (azimuthCenter * (0.38f + 0.62f * harmonicMask) * bandWeights[k])
                    .coerceIn(0f, 1f)
                // Temporal Wiener smoothing prevents watery musical noise
                val smoothed = (prevMask[k] * 0.22f + rawVocalMask * 0.78f).coerceIn(0f, 1f)
                prevMask[k] = smoothed
                val vocalMask = (smoothed.pow(1.08f) * vocalStrength).coerceIn(0f, 1f)

                // Separate L/R preserving natural stereo width on both Vocal & Instrumental
                val vMidRe = mRe * vocalMask
                val vMidIm = mIm * vocalMask
                val vSideScale = vocalMask * 0.14f
                val vReL = vMidRe + sRe * vSideScale
                val vImL = vMidIm + sIm * vSideScale
                val vReR = vMidRe - sRe * vSideScale
                val vImR = vMidIm - sIm * vSideScale

                val iReL = lRe - vReL
                val iImL = lIm - vImL
                val iReR = rRe - vReR
                val iImR = rIm - vImR

                vComplexL[2 * k] = vReL
                vComplexL[2 * k + 1] = vImL
                vComplexR[2 * k] = vReR
                vComplexR[2 * k + 1] = vImR

                iComplexL[2 * k] = iReL
                iComplexL[2 * k + 1] = iImL
                iComplexR[2 * k] = iReR
                iComplexR[2 * k + 1] = iImR

                if (k > 0 && k < halfFft) {
                    val m2 = 2 * (fftSize - k)
                    vComplexL[m2] = vReL
                    vComplexL[m2 + 1] = -vImL
                    vComplexR[m2] = vReR
                    vComplexR[m2 + 1] = -vImR

                    iComplexL[m2] = iReL
                    iComplexL[m2 + 1] = -iImL
                    iComplexR[m2] = iReR
                    iComplexR[m2 + 1] = -iImR
                }
            }

            fftEngine.complexInverse(iComplexL, true)
            fftEngine.complexInverse(iComplexR, true)
            fftEngine.complexInverse(vComplexL, true)
            fftEngine.complexInverse(vComplexR, true)

            for (i in 0 until fftSize) {
                val outIdx = outPos + i
                if (outIdx < len) {
                    val w = window[i]
                    instrL[outIdx] += iComplexL[2 * i] * w
                    instrR[outIdx] += iComplexR[2 * i] * w
                    vocalL[outIdx] += vComplexL[2 * i] * w
                    vocalR[outIdx] += vComplexR[2 * i] * w
                    normAcc[outIdx] += w * w
                }
            }
        }

        for (frameIdx in 0 until totalFrames) {
            val pos = framePositions[frameIdx]
            for (i in 0 until fftSize) {
                val sampleIdx = pos + i
                val w = window[i]
                if (sampleIdx < len) {
                    fftComplexL[2 * i] = leftIn[sampleIdx] * w
                    fftComplexR[2 * i] = rightIn[sampleIdx] * w
                } else {
                    fftComplexL[2 * i] = 0f
                    fftComplexR[2 * i] = 0f
                }
                fftComplexL[2 * i + 1] = 0f
                fftComplexR[2 * i + 1] = 0f
            }

            fftEngine.complexForward(fftComplexL)
            fftEngine.complexForward(fftComplexR)

            val slot = frameIdx % hpssWin
            ringPos[slot] = pos
            val lReArr = ringLRe[slot]
            val lImArr = ringLIm[slot]
            val rReArr = ringRRe[slot]
            val rImArr = ringRIm[slot]
            val midMagArr = ringMidMag[slot]

            for (k in 0..halfFft) {
                val lRe = fftComplexL[2 * k]
                val lIm = fftComplexL[2 * k + 1]
                val rRe = fftComplexR[2 * k]
                val rIm = fftComplexR[2 * k + 1]
                lReArr[k] = lRe
                lImArr[k] = lIm
                rReArr[k] = rRe
                rImArr[k] = rIm
                val mRe = 0.5f * (lRe + rRe)
                val mIm = 0.5f * (lIm + rIm)
                midMagArr[k] = sqrt(mRe * mRe + mIm * mIm)
            }

            if (frameIdx >= hpssHalf) {
                emitSynthesizedFrame((frameIdx - hpssHalf) % hpssWin, minOf(frameIdx + 1, hpssWin))
                if (frameIdx % 25 == 0) {
                    onProgress(((frameIdx - hpssHalf).toFloat() / totalFrames.toFloat()).coerceIn(0f, 0.96f))
                }
            }
        }

        // Flush remaining centered frames in the HPSS lookahead ring
        val startFlush = (totalFrames - hpssHalf).coerceAtLeast(0)
        val finalValid = minOf(totalFrames, hpssWin)
        for (f in startFlush until totalFrames) {
            emitSynthesizedFrame(f % hpssWin, finalValid)
        }

        for (i in 0 until len) {
            val d = normAcc[i].coerceAtLeast(0.15f)
            instrL[i] = softClipSample(instrL[i] / d)
            instrR[i] = softClipSample(instrR[i] / d)
            vocalL[i] = softClipSample(vocalL[i] / d)
            vocalR[i] = softClipSample(vocalR[i] / d)
        }
        onProgress(1f)
        return (instrL to instrR) to (vocalL to vocalR)
    }

    private fun fastMedian(buf: FloatArray, count: Int): Float {
        if (count <= 0) return 0f
        if (count == 1) return buf[0]
        // Small N (<= 11) insertion sort in place
        for (i in 1 until count) {
            val key = buf[i]
            var j = i - 1
            while (j >= 0 && buf[j] > key) {
                buf[j + 1] = buf[j]
                j--
            }
            buf[j + 1] = key
        }
        return buf[count / 2]
    }

    private fun vocalSuppressionScale(s: Float): Float = s.coerceIn(0.4f, 1.0f)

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
            setExtractorDataSource(extractor, context, inputPathOrUri)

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

            var durationMs = (maxDurationUs / 1000L).coerceAtLeast(0L)
            if (durationMs <= 0L) {
                durationMs = probeDurationViaRetriever(context, inputPathOrUri).coerceAtLeast(1000L)
            }
            val safeDurationUs = durationMs * 1000L
            val peaks = if (audioIdx >= 0 && audioFmt != null && safeDurationUs > 0L) {
                extractSeekSampledPeaks(extractor, audioIdx, audioFmt, safeDurationUs, bucketCount.coerceIn(32, 360))
            } else {
                List(bucketCount.coerceIn(32, 360)) { 0.35f }
            }

            MediaAudioSummary(
                durationMs = durationMs.coerceAtLeast(1000L),
                hasVideo = hasVideo,
                videoWidth = videoW,
                videoHeight = videoH,
                waveformPeaks = peaks
            )
        } catch (t: Throwable) {
            val durMs = probeDurationViaRetriever(context, inputPathOrUri).coerceAtLeast(1000L)
            MediaAudioSummary(
                durationMs = durMs,
                hasVideo = inputPathOrUri.lowercase().let { it.endsWith(".mp4") || it.endsWith(".mkv") || it.endsWith(".webm") },
                videoWidth = 0,
                videoHeight = 0,
                waveformPeaks = List(bucketCount.coerceIn(32, 360)) { 0.35f }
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
        val codecResult = runCatching {
            decodeRangeWithMediaCodec(context, inputPathOrUri, destWav, startMs, endMs)
        }
        if (codecResult.isSuccess && destWav.exists() && destWav.length() > 1024L) {
            return
        }
        val ffOk = decodeRangeWithFfmpeg(
            context = context,
            inputPathOrUri = inputPathOrUri,
            destWav = destWav,
            startMs = startMs,
            endMs = endMs
        )
        if (ffOk && destWav.exists() && destWav.length() > 44L) {
            return
        }
        codecResult.exceptionOrNull()?.let { throw it }
        throw IllegalStateException("Unable to decode audio slice from media")
    }

    private fun decodeRangeWithMediaCodec(
        context: Context,
        inputPathOrUri: String,
        destWav: File,
        startMs: Long,
        endMs: Long
    ) {
        val extractor = MediaExtractor()
        try {
            setExtractorDataSource(extractor, context, inputPathOrUri)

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
            var isFloatPcm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                inputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                inputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT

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
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                                    outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                                ) {
                                    isFloatPcm = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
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
                                        if (isFloatPcm) {
                                            writeFloatBytesAsPcm16(bytes, pcmOut)
                                        } else {
                                            pcmOut.write(bytes)
                                        }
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

    private fun setExtractorDataSource(extractor: MediaExtractor, context: Context, pathOrUri: String) {
        if (pathOrUri.startsWith("content://", ignoreCase = true) ||
            pathOrUri.startsWith("file://", ignoreCase = true)
        ) {
            extractor.setDataSource(context, Uri.parse(pathOrUri), null)
        } else {
            extractor.setDataSource(pathOrUri)
        }
    }

    private fun probeDurationViaRetriever(context: Context, pathOrUri: String): Long {
        val mmr = MediaMetadataRetriever()
        return try {
            if (pathOrUri.startsWith("content://", ignoreCase = true) ||
                pathOrUri.startsWith("file://", ignoreCase = true)
            ) {
                mmr.setDataSource(context, Uri.parse(pathOrUri))
            } else {
                mmr.setDataSource(pathOrUri)
            }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun decodeRangeWithFfmpeg(
        context: Context,
        inputPathOrUri: String,
        destWav: File,
        startMs: Long?,
        endMs: Long?
    ): Boolean {
        var tempCopied: File? = null
        return try {
            runCatching { FFmpeg.getInstance().init(context) }
            val nativeLibDir = context.applicationInfo.nativeLibraryDir
            val pkgDir = File(context.noBackupFilesDir, "youtubedl-android")
            val candidates = listOfNotNull(
                File(pkgDir, "packages/ffmpeg/usr/bin/ffmpeg"),
                File(pkgDir, "packages/ffmpeg/ffmpeg"),
                File(nativeLibDir, "libffmpeg.so")
            ).toMutableList()
            if (pkgDir.exists()) {
                pkgDir.walkTopDown().maxDepth(5)
                    .filter { it.isFile && (it.name == "ffmpeg" || it.name == "libffmpeg.so") }
                    .forEach { candidates += it }
            }
            val exe = candidates.firstOrNull { f ->
                f.exists() && f.length() > 0L && (f.canExecute() || f.setExecutable(true))
            } ?: return false

            val localSrc = if (inputPathOrUri.startsWith("content://", ignoreCase = true)) {
                val f = File.createTempFile("prism_ff_in_", ".media", context.cacheDir)
                tempCopied = f
                context.contentResolver.openInputStream(Uri.parse(inputPathOrUri))?.use { inp ->
                    FileOutputStream(f).use { out -> inp.copyTo(out, bufferSize = 64 * 1024) }
                } ?: return false
                f
            } else if (inputPathOrUri.startsWith("file://", ignoreCase = true)) {
                File(Uri.parse(inputPathOrUri).path ?: return false)
            } else {
                File(inputPathOrUri)
            }
            if (!localSrc.exists() || localSrc.length() <= 0L) return false

            val args = mutableListOf(exe.absolutePath, "-y")
            if (startMs != null && endMs != null && endMs > startMs) {
                args += listOf(
                    "-ss", String.format(Locale.US, "%.3f", startMs / 1000.0),
                    "-t", String.format(Locale.US, "%.3f", (endMs - startMs).coerceAtLeast(200L) / 1000.0)
                )
            }
            args += listOf(
                "-i", localSrc.absolutePath,
                "-vn", "-ac", "2", "-ar", SAMPLE_RATE.toString(), "-acodec", "pcm_s16le",
                destWav.absolutePath
            )

            val libPaths = buildList {
                if (!nativeLibDir.isNullOrBlank()) add(nativeLibDir)
                val ffLib = File(pkgDir, "packages/ffmpeg/usr/lib")
                if (ffLib.exists()) add(ffLib.absolutePath)
                val pyLib = File(pkgDir, "packages/python/usr/lib")
                if (pyLib.exists()) add(pyLib.absolutePath)
            }.joinToString(":")

            val pb = ProcessBuilder(args)
            pb.redirectErrorStream(true)
            pb.environment()["LD_LIBRARY_PATH"] = libPaths
            val proc = pb.start()
            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                while (reader.readLine() != null) { /* drain */ }
            }
            proc.waitFor() == 0 && destWav.exists() && destWav.length() > 44L
        } catch (t: Throwable) {
            Log.w("OpenSourceAudioProcessor", "FFmpeg fallback decode failed: ${t.message}")
            false
        } finally {
            runCatching { tempCopied?.delete() }
        }
    }
}

/**
 * Low-latency streaming PCM AudioTrack player for real-time Vocal <-> Music balance preview.
 * Reads [balance] on every 2048-frame chunk so dragging the slider reflects immediately in audio output.
 */
class LiveStemPreviewPlayer {
    @Volatile
    private var session: InteractiveStemsSession? = null

    @Volatile
    private var balance: Float = 0f

    @Volatile
    private var currentFrame: Int = 0

    @Volatile
    private var playing: Boolean = false

    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null

    fun loadSession(newSession: InteractiveStemsSession?) {
        pause()
        session = newSession
        currentFrame = 0
    }

    fun setBalance(newBalance: Float) {
        balance = newBalance.coerceIn(-1f, 1f)
    }

    fun seekToMs(ms: Long) {
        val s = session ?: return
        val target = ((ms.coerceAtLeast(0L) / 1000.0) * s.sampleRate.toDouble())
            .roundToInt()
            .coerceIn(0, (s.frameCount - 1).coerceAtLeast(0))
        currentFrame = target
    }

    fun play(scope: CoroutineScope, onPositionUpdate: (positionMs: Long, isPlaying: Boolean) -> Unit) {
        val s = session ?: return
        if (s.frameCount <= 0) return
        if (playing) return
        if (currentFrame >= s.frameCount - 1) {
            currentFrame = 0
        }
        playing = true
        playJob?.cancel()
        playJob = scope.launch(Dispatchers.IO) {
            val sr = s.sampleRate.coerceIn(8000, 96000)
            val minBuf = AudioTrack.getMinBufferSize(
                sr,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(8192)
            val track = runCatching {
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
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf * 2)
                    .build()
            }.getOrNull()

            if (track == null) {
                playing = false
                onPositionUpdate(0L, false)
                return@launch
            }
            audioTrack = track
            val chunkFrames = 2048
            val pcmShorts = ShortArray(chunkFrames * 2)
            var lastUiNotifyMs = 0L

            try {
                track.play()
                val total = s.frameCount
                while (isActive && playing && currentFrame < total) {
                    val framesNow = minOf(chunkFrames, total - currentFrame)
                    val (vocalGain, musicGain) = OpenSourceAudioProcessor.computeStemGains(balance)
                    val base = currentFrame
                    for (i in 0 until framesNow) {
                        val idx = base + i
                        val mL = s.instrLeft[idx] * musicGain + s.vocalLeft[idx] * vocalGain
                        val mR = s.instrRight[idx] * musicGain + s.vocalRight[idx] * vocalGain
                        pcmShorts[i * 2] = mL.roundToInt().coerceIn(-32768, 32767).toShort()
                        pcmShorts[i * 2 + 1] = mR.roundToInt().coerceIn(-32768, 32767).toShort()
                    }
                    track.write(pcmShorts, 0, framesNow * 2)
                    currentFrame += framesNow

                    val now = System.currentTimeMillis()
                    if (now - lastUiNotifyMs >= 90L) {
                        lastUiNotifyMs = now
                        val posMs = ((currentFrame.toDouble() / sr.toDouble()) * 1000.0).toLong()
                        onPositionUpdate(posMs, true)
                    }
                }
                if (currentFrame >= total) {
                    currentFrame = 0
                }
            } catch (_: Throwable) {
                // Stop safely on audio focus or track release
            } finally {
                playing = false
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.release() }
                if (audioTrack === track) audioTrack = null
                val posMs = ((currentFrame.toDouble() / sr.toDouble()) * 1000.0).toLong()
                onPositionUpdate(posMs, false)
            }
        }
    }

    fun pause() {
        playing = false
        playJob?.cancel()
        playJob = null
        runCatching { audioTrack?.pause() }
        runCatching { audioTrack?.flush() }
        runCatching { audioTrack?.release() }
        audioTrack = null
    }

    fun release() {
        pause()
        session = null
        currentFrame = 0
    }
}


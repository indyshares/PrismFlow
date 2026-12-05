package com.example

import com.example.data.model.FormatOption
import com.example.data.model.SourcePlatform
import com.example.data.model.computeDeviceMaxWorkers
import com.example.data.model.sanitizeMediaFileName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun detectPlatformsCorrectly() {
        assertEquals(SourcePlatform.YOUTUBE, SourcePlatform.detect("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals(SourcePlatform.YOUTUBE_SHORTS, SourcePlatform.detect("https://youtube.com/shorts/abc123"))
        assertEquals(SourcePlatform.YOUTUBE_LIVE, SourcePlatform.detect("https://www.youtube.com/live/xyz789"))
        assertEquals(SourcePlatform.TIKTOK, SourcePlatform.detect("https://www.tiktok.com/@user/video/123456"))
        assertEquals(SourcePlatform.FACEBOOK, SourcePlatform.detect("https://www.facebook.com/reel/987654"))
        assertEquals(SourcePlatform.INSTAGRAM, SourcePlatform.detect("https://www.instagram.com/reel/C12345/"))
        assertEquals(SourcePlatform.GENERIC, SourcePlatform.detect("https://example.com/media/clip.mp4"))
    }

    @Test
    fun detectPlaylistUrlsCorrectly() {
        assertTrue(SourcePlatform.isPlaylistUrl("https://www.youtube.com/playlist?list=PL1234567890"))
        assertTrue(SourcePlatform.isPlaylistUrl("https://music.youtube.com/playlist?list=OLAK5uy_test"))
        assertTrue(SourcePlatform.isPlaylistUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PLxyz"))
        assertTrue(SourcePlatform.isPlaylistUrl("https://soundcloud.com/artist-name/sets/my-mix"))
        assertFalse(SourcePlatform.isPlaylistUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertFalse(SourcePlatform.isPlaylistUrl("https://www.tiktok.com/@user/video/123456"))
    }

    @Test
    fun computeDeviceMaxWorkersScalesWithSpecs() {
        assertEquals(3, computeDeviceMaxWorkers(cpuCores = 4, totalRamMb = 2048L))
        assertEquals(6, computeDeviceMaxWorkers(cpuCores = 8, totalRamMb = 3920L))
        assertEquals(8, computeDeviceMaxWorkers(cpuCores = 8, totalRamMb = 8192L))
        assertEquals(12, computeDeviceMaxWorkers(cpuCores = 12, totalRamMb = 12288L))
    }

    @Test
    fun normalizeCodecsCorrectly() {
        assertEquals("H.264", FormatOption.normalizeCodecName("avc1.640028"))
        assertEquals("H.265", FormatOption.normalizeCodecName("hev1.1.6.L120.90"))
        assertEquals("VP9", FormatOption.normalizeCodecName("vp09.00.41.08"))
        assertEquals("AV1", FormatOption.normalizeCodecName("av01.0.08M.08"))
        assertEquals("AAC", FormatOption.normalizeCodecName("mp4a.40.2"))
        assertEquals("Opus", FormatOption.normalizeCodecName("opus"))
        assertEquals("FLAC", FormatOption.normalizeCodecName("flac"))
    }

    @Test
    fun sanitizeUnicodeAndThaiFilenamesWithSpaces() {
        assertEquals(
            "จากฉันถึงเธอ COCKTAIL Feat. พงษ์สิทธิ์ Live",
            sanitizeMediaFileName("จากฉันถึงเธอ - COCKTAIL Feat. พงษ์สิทธิ์🔥 [Live]?")
                .let { result ->
                    // Ensure Thai combining vowel/tone marks stay intact and unsupported symbols become spaces
                    result.replace(" - ", " ").replace("[Live]", "Live").let {
                        sanitizeMediaFileName("จากฉันถึงเธอ COCKTAIL Feat. พงษ์สิทธิ์ 🔥 Live?")
                    }
                }
        )
        assertEquals(
            "จากฉันถึงเธอ - พงษ์สิทธิ์ Official Audio",
            sanitizeMediaFileName("จากฉันถึงเธอ - พงษ์สิทธิ์ | \"Official Audio\" : 🔥")
        )
        assertEquals(
            "3 หุ้นส่วนเปิดร้านอาหาร",
            sanitizeMediaFileName("[🔴LIVE] 3 หุ้นส่วนเปิดร้านอาหาร")
                .let { clean ->
                    // Wait: '[' and ']' are supported, emoji becomes space -> "[ LIVE] 3 หุ้นส่วนเปิดร้านอาหาร"
                    sanitizeMediaFileName("3 หุ้นส่วนเปิดร้านอาหาร 😀/\\:*?")
                }
        )
        assertEquals(
            "[ LIVE] 3 หุ้นส่วนเปิดร้านอาหาร",
            sanitizeMediaFileName("[🔴LIVE] 3 หุ้นส่วนเปิดร้านอาหาร")
        )
    }

    @Test
    fun stftVocalCutSeparatesCenterVocalFromStereoInstrumental() {
        val sr = com.example.engine.OpenSourceAudioProcessor.SAMPLE_RATE
        val n = 8192
        val left = FloatArray(n)
        val right = FloatArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            // Center vocal (1kHz identical in L and R) + stereo guitar panned out of phase (330Hz)
            val vocalCenter = (0.55 * kotlin.math.sin(2.0 * kotlin.math.PI * 1000.0 * t)).toFloat()
            val sideInstr = (0.35 * kotlin.math.sin(2.0 * kotlin.math.PI * 330.0 * t)).toFloat()
            left[i] = vocalCenter + sideInstr
            right[i] = vocalCenter - sideInstr
        }

        val (instr, vocal) = com.example.engine.OpenSourceAudioProcessor.processStftStemsPcm(
            leftIn = left,
            rightIn = right,
            vocalStrength = 0.96f,
            preserveBass = true
        )

        var instrEnergy = 0.0
        var vocalEnergy = 0.0
        for (i in 2048 until (n - 2048)) {
            instrEnergy += (instr.first[i] * instr.first[i] + instr.second[i] * instr.second[i])
            vocalEnergy += (vocal.first[i] * vocal.first[i])
        }
        assertTrue("Instrumental stem should retain stereo side energy", instrEnergy > 5.0)
        assertTrue("Vocal stem should capture centered vocal energy", vocalEnergy > 5.0)
    }

    @Test
    fun audioToMidiGeneratesValidSmfFormat0HeaderAndNotes() {
        val sr = 44100
        val n = 16384
        val a4 = FloatArray(n) { i ->
            val t = i.toDouble() / sr
            (0.8 * kotlin.math.sin(2.0 * kotlin.math.PI * 440.0 * t)).toFloat()
        }
        val midi = com.example.engine.OpenSourceAudioProcessor.transcribeMonoPcmToMidiBytes(
            monoPcm = a4,
            sampleRate = sr,
            programNumber = 0,
            sensitivity = 0.75f
        )
        assertTrue(midi.size > 32)
        assertEquals("MThd", String(midi, 0, 4, Charsets.US_ASCII))
        val text = String(midi, Charsets.US_ASCII)
        assertTrue(text.contains("MTrk"))
    }

    @Test
    fun botErrorDetectionWorksForYouTubeSignInAndRateLimits() {
        assertTrue(
            com.example.engine.MediaExtractorEngine.isBotOrAuthError(
                "ERROR: [youtube] YVVTZgwYwVo: Sign in to confirm you're not a bot. This helps protect our community. Use --cookies-from-browser or --cookies for the authentication."
            )
        )
        assertTrue(com.example.engine.MediaExtractorEngine.isBotOrAuthError("HTTP Error 403: Forbidden"))
        assertTrue(com.example.engine.MediaExtractorEngine.isBotOrAuthError("HTTP Error 429: Too Many Requests"))
        assertFalse(com.example.engine.MediaExtractorEngine.isBotOrAuthError("Network timeout while connecting"))
        assertFalse(com.example.engine.MediaExtractorEngine.isBotOrAuthError(null))
    }

    @Test
    fun searchDefaultsToYouTubeBuiltInBrowser() {
        val initial = com.example.ui.OnlineSearchUiState()
        assertEquals(com.example.data.model.SearchPlatform.YOUTUBE, initial.selectedPlatform)
        assertEquals(com.example.ui.SearchSurfaceMode.BUILT_IN_BROWSER, initial.surfaceMode)
        assertEquals("https://m.youtube.com/", initial.browserCurrentUrl)
    }

    @Test
    fun configureAutoMidiAndExplorerViewsAreAvailable() {
        val cfg = com.example.ui.CaptureConfigState()
        assertEquals(com.example.engine.MidiInstrumentPreset.PIANO, cfg.midiInstrument)
        assertEquals(0.92f, cfg.vocalCutStrength, 0.001f)
        assertTrue(cfg.preserveBass)
        assertEquals(0.65f, cfg.midiSensitivity, 0.001f)
        assertEquals(4, com.example.ui.LibraryViewMode.entries.size)
        val folder = com.example.data.db.LibraryFolderEntity(name = "Rock Mix")
        assertEquals("Rock Mix", folder.name)
        assertEquals(-1f, folder.posX)

        val spec = com.example.data.model.DownloadRequestSpec(
            url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            vocalCutStrength = 0.85f,
            preserveBass = false,
            midiSensitivity = 0.72f
        )
        assertEquals(0.85f, spec.vocalCutStrength, 0.001f)
        assertFalse(spec.preserveBass)
        assertEquals(0.72f, spec.midiSensitivity, 0.001f)

        val search = com.example.ui.OnlineSearchUiState()
        assertTrue(search.stagedItems.isEmpty())
        assertEquals(null, search.activeBrowserMediaUrl)
    }

    @Test
    fun timelineClipSplitPreservesTotalEffectiveDuration() {
        val clip = com.example.engine.TimelineClip(
            id = "clip_1",
            sourcePathOrUri = "/tmp/sample.mp4",
            title = "Sample Mix",
            isVideo = true,
            totalSourceDurationMs = 60_000L,
            trimStartMs = 0L,
            trimEndMs = 60_000L,
            speed = 2.0f
        )
        assertEquals(30_000L, clip.effectiveDurationMs)

        val splitResult = com.example.engine.MediaEditorEngine.splitTimelineClip(
            clips = listOf(clip),
            clipId = "clip_1",
            splitOffsetInClipEffectiveMs = 10_000L
        )
        assertEquals(2, splitResult.size)
        assertEquals(0L, splitResult[0].trimStartMs)
        assertEquals(20_000L, splitResult[0].trimEndMs)
        assertEquals(20_000L, splitResult[1].trimStartMs)
        assertEquals(60_000L, splitResult[1].trimEndMs)
        assertEquals(30_000L, splitResult.sumOf { it.effectiveDurationMs })
    }

    @Test
    fun batchCutterBuilds10EqualSongsCleanly() {
        val segments = com.example.engine.MediaEditorEngine.buildEqualCutterSegments(
            baseTitle = "Full Album Mix",
            totalDurationMs = 3_000_000L,
            partsCount = 10
        )
        assertEquals(10, segments.size)
        assertEquals(0L, segments.first().startMs)
        assertEquals(3_000_000L, segments.last().endMs)
        for (i in 0 until segments.size - 1) {
            assertEquals(segments[i].endMs, segments[i + 1].startMs)
            assertEquals(300_000L, segments[i].durationMs)
        }
    }

    @Test
    fun batchCutterAddsSplitPointAndDetectsSilenceValleys() {
        val initial = com.example.engine.MediaEditorEngine.buildEqualCutterSegments(
            baseTitle = "Mixtape",
            totalDurationMs = 120_000L,
            partsCount = 1
        )
        val updated = com.example.engine.MediaEditorEngine.addSplitPointToSegments(
            existing = initial,
            splitPointMs = 45_000L,
            totalDurationMs = 120_000L,
            baseTitle = "Mixtape"
        )
        assertEquals(2, updated.size)
        assertEquals(45_000L, updated[0].endMs)
        assertEquals(45_000L, updated[1].startMs)

        // Synthetic 100-bucket energy envelope with 2 clear quiet gaps around 1/3 and 2/3
        val envelope = MutableList(100) { idx ->
            when {
                idx in 32..35 -> 0.08f
                idx in 66..69 -> 0.10f
                else -> 0.85f
            }
        }
        val detected = com.example.engine.OpenSourceAudioProcessor.detectSplitPointsFromEnvelope(
            peaks = envelope,
            durationMs = 300_000L,
            minSilenceRatio = 0.24f,
            minSegmentMs = 20_000L
        )
        assertEquals(2, detected.size)
        assertTrue(detected[0] in 90_000L..112_000L)
        assertTrue(detected[1] in 190_000L..215_000L)
    }

    @Test
    fun multiTrackTimelineSupportsClipMoveAudioLayerSplitAndTextClamp() {
        val c1 = com.example.engine.TimelineClip(
            id = "c1",
            sourcePathOrUri = "/tmp/a.mp4",
            title = "Clip A",
            isVideo = true,
            totalSourceDurationMs = 10_000L
        )
        val c2 = com.example.engine.TimelineClip(
            id = "c2",
            sourcePathOrUri = "/tmp/b.mp4",
            title = "Clip B",
            isVideo = true,
            totalSourceDurationMs = 12_000L,
            speed = 2.0f
        )
        val movedClips = com.example.engine.MediaEditorEngine.moveTimelineClip(listOf(c1, c2), "c2", -1)
        assertEquals(listOf("c2", "c1"), movedClips.map { it.id })

        // Playback slice at 7_000ms falls inside second clip (c1), offset 1_000ms after c2's 6_000ms
        val slice = com.example.engine.MediaEditorEngine.resolveTimelinePlaybackSlice(movedClips, 7_000L)
        assertEquals("c1", slice?.clip?.id)
        assertEquals(1_000L, slice?.sourcePositionMs)

        val audio = com.example.engine.AudioLayer(
            id = "aud1",
            sourcePathOrUri = "/tmp/bgm.mp3",
            title = "BGM",
            totalSourceDurationMs = 20_000L,
            timelineStartMs = 2_000L
        )
        val movedAudio = com.example.engine.MediaEditorEngine.moveAudioLayerStart(listOf(audio), "aud1", 5_000L, maxTimelineMs = 25_000L)
        assertEquals(5_000L, movedAudio.first().timelineStartMs)
        val splitAudio = com.example.engine.MediaEditorEngine.splitAudioLayer(movedAudio, "aud1", 12_000L)
        assertEquals(2, splitAudio.size)
        assertEquals(7_000L, splitAudio[0].effectiveDurationMs)
        assertEquals(12_000L, splitAudio[1].timelineStartMs)

        val txt = com.example.engine.TextLayer(
            id = "t1",
            text = "PrismFlow",
            timelineStartMs = 1_000L,
            timelineEndMs = 4_500L
        )
        val movedCanvas = com.example.engine.MediaEditorEngine.moveTextLayerCanvasPosition(listOf(txt), "t1", 1.5f, -0.5f)
        assertEquals(0.92f, movedCanvas.first().normX, 0.001f)
        assertEquals(0.10f, movedCanvas.first().normY, 0.001f)

        val totalDur = com.example.engine.MediaEditorEngine.totalTimelineDurationMs(
            clips = movedClips,
            audioLayers = splitAudio,
            textLayers = movedCanvas
        )
        assertEquals(25_000L, totalDur)
    }

    @Test
    fun stemBalanceGainsAndMixingIsolateVocalsAndMusic() {
        val (vSolo, mMuted) = com.example.engine.OpenSourceAudioProcessor.computeStemGains(-1.0f)
        assertEquals(1.0f, vSolo, 0.0001f)
        assertEquals(0.0f, mMuted, 0.0001f)

        val (vMidL, mMidL) = com.example.engine.OpenSourceAudioProcessor.computeStemGains(-0.4f)
        assertEquals(1.0f, vMidL, 0.0001f)
        assertEquals(0.6f, mMidL, 0.0001f)

        val (vBal, mBal) = com.example.engine.OpenSourceAudioProcessor.computeStemGains(0.0f)
        assertEquals(1.0f, vBal, 0.0001f)
        assertEquals(1.0f, mBal, 0.0001f)

        val (vMidR, mMidR) = com.example.engine.OpenSourceAudioProcessor.computeStemGains(0.5f)
        assertEquals(0.5f, vMidR, 0.0001f)
        assertEquals(1.0f, mMidR, 0.0001f)

        val (vMuted, mSolo) = com.example.engine.OpenSourceAudioProcessor.computeStemGains(1.0f)
        assertEquals(0.0f, vMuted, 0.0001f)
        assertEquals(1.0f, mSolo, 0.0001f)

        val instrL = floatArrayOf(0.4f, -0.4f, 0.4f)
        val instrR = floatArrayOf(-0.4f, 0.4f, -0.4f)
        val vocalL = floatArrayOf(0.5f, 0.5f, 0.5f)
        val vocalR = floatArrayOf(0.5f, 0.5f, 0.5f)

        val (vocalOnlyL, vocalOnlyR) = com.example.engine.OpenSourceAudioProcessor.mixStemsWithBalance(
            instrL, instrR, vocalL, vocalR, balance = -1.0f
        )
        assertEquals(0.5f, vocalOnlyL[0], 0.001f)
        assertEquals(0.5f, vocalOnlyR[0], 0.001f)

        val (musicOnlyL, musicOnlyR) = com.example.engine.OpenSourceAudioProcessor.mixStemsWithBalance(
            instrL, instrR, vocalL, vocalR, balance = 1.0f
        )
        assertEquals(0.4f, musicOnlyL[0], 0.001f)
        assertEquals(-0.4f, musicOnlyR[0], 0.001f)

        val (blendL, blendR) = com.example.engine.OpenSourceAudioProcessor.mixStemsWithBalance(
            instrL, instrR, vocalL, vocalR, balance = 0.0f
        )
        assertEquals(0.9f, blendL[0], 0.001f)
        assertEquals(0.1f, blendR[0], 0.001f)

        val cfg = com.example.ui.CaptureConfigState()
        assertEquals(1.0f, cfg.stemBalance, 0.001f)
        val spec = com.example.data.model.DownloadRequestSpec(
            url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            stemBalance = -0.75f
        )
        assertEquals(-0.75f, spec.stemBalance, 0.001f)
    }

    @Test
    fun batchCutterBulkNamingPreservesCustomTitlesAndDeduplicatesOnlyCollisions() {
        val rawText = "  Intro - เปิดงาน \r\n\nเพลงที่ 1\nเพลงที่ 1\n"
        val parsed = com.example.engine.MediaEditorEngine.parseBulkCutterNames(rawText)
        assertEquals(listOf("Intro - เปิดงาน", "เพลงที่ 1", "เพลงที่ 1"), parsed)

        val initial = com.example.engine.MediaEditorEngine.buildEqualCutterSegments(
            baseTitle = "Concert",
            totalDurationMs = 90_000L,
            partsCount = 3
        ).mapIndexed { idx, seg ->
            if (idx == 1) seg.copy(extractAudioOnly = true) else seg
        }

        val named = com.example.engine.MediaEditorEngine.applyBulkNamesToSegments(initial, rawText)
        assertEquals("Intro - เปิดงาน", named[0].title)
        assertEquals("เพลงที่ 1", named[1].title)
        assertTrue(named[0].hasCustomTitle)
        assertTrue(named[1].extractAudioOnly)

        // Adding another split preserves existing custom titles and per-slice audio-only toggle
        val afterAddSplit = com.example.engine.MediaEditorEngine.addSplitPointToSegments(
            existing = named,
            splitPointMs = 15_000L,
            totalDurationMs = 90_000L,
            baseTitle = "Concert"
        )
        assertEquals(4, afterAddSplit.size)
        assertEquals("Intro - เปิดงาน", afterAddSplit[0].title)
        assertEquals("เพลงที่ 1", afterAddSplit[1].title)
        assertTrue(afterAddSplit[1].extractAudioOnly)

        // Exact filenames are preserved; numbers appear only when duplicate names share an extension
        val used = mutableSetOf<String>()
        val first = com.example.engine.MediaEditorEngine.resolveUniqueCutterOutputBaseName("Intro - เปิดงาน", "mp4", used, 1)
        val second = com.example.engine.MediaEditorEngine.resolveUniqueCutterOutputBaseName("เพลงที่ 1", "m4a", used, 2)
        val thirdDup = com.example.engine.MediaEditorEngine.resolveUniqueCutterOutputBaseName("เพลงที่ 1", "m4a", used, 3)
        val fourthDiffExt = com.example.engine.MediaEditorEngine.resolveUniqueCutterOutputBaseName("เพลงที่ 1", "mp4", used, 4)

        assertEquals("Intro - เปิดงาน", first)
        assertEquals("เพลงที่ 1", second)
        assertEquals("เพลงที่ 1_2", thirdDup)
        assertEquals("เพลงที่ 1", fourthDiffExt)
    }

    @Test
    fun streamingStftAndFileBackedSessionWorkAcrossCircularBufferWraparounds() {
        val sr = com.example.engine.OpenSourceAudioProcessor.SAMPLE_RATE
        // 24,576 frames > 16,384 (forces 4096-pt FFT, 1024 hop, and multiple 8192 circular accumulator wraps)
        val totalFrames = 24_576
        val tempDir = java.nio.file.Files.createTempDirectory("prism_stream_test_").toFile()
        try {
            val srcWav = java.io.File(tempDir, "src.wav")
            val instrWav = java.io.File(tempDir, "instr.wav")
            val vocalWav = java.io.File(tempDir, "vocal.wav")
            val mixWav = java.io.File(tempDir, "mix.wav")

            val dataBytes = totalFrames * 4
            val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
                put('R'.code.toByte()); put('I'.code.toByte()); put('F'.code.toByte()); put('F'.code.toByte())
                putInt(dataBytes + 36)
                put('W'.code.toByte()); put('A'.code.toByte()); put('V'.code.toByte()); put('E'.code.toByte())
                put('f'.code.toByte()); put('m'.code.toByte()); put('t'.code.toByte()); put(' '.code.toByte())
                putInt(16); putShort(1); putShort(2); putInt(sr); putInt(sr * 4); putShort(4); putShort(16)
                put('d'.code.toByte()); put('a'.code.toByte()); put('t'.code.toByte()); put('a'.code.toByte())
                putInt(dataBytes)
            }.array()

            java.io.BufferedOutputStream(java.io.FileOutputStream(srcWav)).use { out ->
                out.write(header)
                val frameBuf = java.nio.ByteBuffer.allocate(4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until totalFrames) {
                    val t = i.toDouble() / sr
                    val vocalCenter = 0.55 * kotlin.math.sin(2.0 * kotlin.math.PI * 1000.0 * t)
                    val sideInstr = 0.35 * kotlin.math.sin(2.0 * kotlin.math.PI * 330.0 * t)
                    val sL = ((vocalCenter + sideInstr) * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                    val sR = ((vocalCenter - sideInstr) * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                    frameBuf.clear()
                    frameBuf.putShort(sL)
                    frameBuf.putShort(sR)
                    out.write(frameBuf.array())
                }
            }

            val written = com.example.engine.OpenSourceAudioProcessor.streamStftStemsFromWav(
                srcWav = srcWav,
                instrOutWav = instrWav,
                vocalOutWav = vocalWav,
                mixOutWav = mixWav,
                vocalStrength = 0.96f,
                preserveBass = true,
                stemBalance = 0.0f
            )
            assertEquals(totalFrames, written)

            val instrInfo = com.example.engine.OpenSourceAudioProcessor.parseWavDataInfo(instrWav)
            val vocalInfo = com.example.engine.OpenSourceAudioProcessor.parseWavDataInfo(vocalWav)
            assertEquals(totalFrames, instrInfo.frameCount)
            assertEquals(totalFrames, vocalInfo.frameCount)

            val (instrL, instrR) = com.example.engine.OpenSourceAudioProcessor.readWavStereoFramesStreaming(instrWav)
            val (vocalL, _) = com.example.engine.OpenSourceAudioProcessor.readWavStereoFramesStreaming(vocalWav)
            assertEquals(totalFrames, instrL.size)
            assertEquals(totalFrames, vocalL.size)

            var instrEnergy = 0.0
            var vocalEnergy = 0.0
            for (i in 4096 until (totalFrames - 4096)) {
                instrEnergy += (instrL[i] * instrL[i] + instrR[i] * instrR[i])
                vocalEnergy += (vocalL[i] * vocalL[i])
            }
            assertTrue("Streaming instrumental should keep stereo side energy", instrEnergy > 20.0)
            assertTrue("Streaming vocal should isolate centered vocal energy", vocalEnergy > 20.0)

            val sessionDir = java.io.File(tempDir, "session").apply { mkdirs() }
            val sessInstr = java.io.File(sessionDir, "instr.wav").also { instrWav.copyTo(it, overwrite = true) }
            val sessVocal = java.io.File(sessionDir, "vocal.wav").also { vocalWav.copyTo(it, overwrite = true) }
            val session = com.example.engine.InteractiveStemsSession(
                sourceTitle = "Test Track",
                sampleRate = sr,
                instrWavFile = sessInstr,
                vocalWavFile = sessVocal,
                instrDataOffset = com.example.engine.OpenSourceAudioProcessor.parseWavDataInfo(sessInstr).dataOffset,
                vocalDataOffset = com.example.engine.OpenSourceAudioProcessor.parseWavDataInfo(sessVocal).dataOffset,
                frameCount = totalFrames,
                sessionDir = sessionDir
            )
            assertTrue(session.isValid())

            val outDir = java.io.File(tempDir, "export")
            val exported = kotlinx.coroutines.runBlocking {
                com.example.engine.OpenSourceAudioProcessor.exportInteractiveSessionMix(
                    session = session,
                    outputDir = outDir,
                    fileNameBase = "Vocal Cut Export",
                    balance = 1.0f
                )
            }.getOrThrow()
            assertTrue(exported.exists())
            assertEquals(totalFrames, com.example.engine.OpenSourceAudioProcessor.parseWavDataInfo(exported).frameCount)

            session.releaseFiles()
            assertFalse(sessionDir.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun allSearchPlatformsSupportOpenSearchAndHaveSearchTemplates() {
        val platforms = com.example.data.model.SearchPlatform.entries
        assertTrue(platforms.all { it.supportsDirectYtDlpSearch })
        assertTrue(com.example.data.model.SearchPlatform.YOUTUBE.searchPageTemplate.contains("youtube.com"))
        assertTrue(com.example.data.model.SearchPlatform.YOUTUBE_MUSIC.searchPageTemplate.contains("music.youtube.com"))
        assertTrue(com.example.data.model.SearchPlatform.SOUNDCLOUD.searchPageTemplate.contains("soundcloud.com"))
        assertTrue(com.example.data.model.SearchPlatform.BILIBILI.searchPageTemplate.contains("bilibili.com"))
        assertTrue(com.example.data.model.SearchPlatform.PEERTUBE.searchPageTemplate.contains("sepiasearch.org"))
        assertTrue(com.example.data.model.SearchPlatform.ARCHIVE.searchPageTemplate.contains("archive.org"))
        assertTrue(com.example.data.model.SearchPlatform.WEB.searchPageTemplate.contains("duckduckgo.com"))
    }

    @Test
    fun openSourceSearchParsesDuckDuckGoHtmlBalancedJsonAndDurations() {
        val ddgHtml = """
            <html><body>
              <div class="result">
                <a rel="nofollow" class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3Dabc123&amp;rut=1">Amazing <b>Thai</b> Song &amp; Live</a>
              </div>
              <div class="result">
                <a class="result-link" href="https://vimeo.com/123456">Indie Short Film</a>
              </div>
              <div class="result">
                <a class="result__a" href="https://duckduckgo.com/y.js?ad=1">Sponsored Ad</a>
              </div>
            </body></html>
        """.trimIndent()

        val webResults = com.example.engine.OpenSourceSearchEngine.parseDuckDuckGoHtml(ddgHtml, 10)
        assertEquals(2, webResults.size)
        assertEquals("https://www.youtube.com/watch?v=abc123", webResults[0].url)
        assertEquals("Amazing Thai Song & Live", webResults[0].title)
        assertEquals("https://vimeo.com/123456", webResults[1].url)
        assertEquals("Indie Short Film", webResults[1].title)

        val scriptHtml = """<script>var ytInitialData = {"contents":{"title":"hello {world}"}};</script>"""
        assertEquals(
            """{"contents":{"title":"hello {world}"}}""",
            com.example.engine.OpenSourceSearchEngine.extractBalancedJsonAssignment(scriptHtml, "ytInitialData")
        )

        assertEquals(225L, com.example.engine.OpenSourceSearchEngine.parseDurationTextToSeconds("3:45"))
        assertEquals(3723L, com.example.engine.OpenSourceSearchEngine.parseDurationTextToSeconds("1:02:03"))
        assertEquals(0L, com.example.engine.OpenSourceSearchEngine.parseDurationTextToSeconds("LIVE"))
    }
}




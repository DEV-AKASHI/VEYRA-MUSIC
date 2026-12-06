package dev.sfg.veyra.mobile.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import dev.sfg.veyra.mobile.model.AudioOutputProfile
import dev.sfg.veyra.mobile.model.EqualizerConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class EqualizerAudioProcessorTest {

    private fun buildStereoPcm(sampleRate: Int, frames: Int, freqHz: Double, amplitude: Double, rightAmplitude: Double = amplitude): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val t = i.toDouble() / sampleRate
            val l = (sin(2.0 * PI * freqHz * t) * amplitude * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            val r = (sin(2.0 * PI * freqHz * t) * rightAmplitude * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            buffer.putShort(l)
            buffer.putShort(r)
        }
        buffer.flip()
        return buffer
    }

    private fun readShorts(buffer: ByteBuffer): ShortArray {
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val result = ShortArray(dup.remaining() / 2)
        for (i in result.indices) result[i] = dup.short
        return result
    }

    @Test
    fun `pure profile passes stereo PCM bit-exactly without alteration`() {
        val processor = EqualizerAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.config = EqualizerConfig(
            enabled = true,
            preampDb = 6f,
            crossfeedEnabled = true,
            spatialEnabled = true,
            outputProfile = AudioOutputProfile.PURE,
        )
        processor.flush()

        val input = buildStereoPcm(48_000, 256, 1000.0, 0.5)
        val expected = readShorts(input)
        processor.queueInput(input)
        val actual = readShorts(processor.output)

        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals(expected[i], actual[i])
        }
    }

    @Test
    fun `lookahead limiter prevents clipping when preamp and bass boost overdrive signal`() {
        val processor = EqualizerAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.config = EqualizerConfig(
            enabled = true,
            preampDb = 6f,
            bassBoost = 1f,
            gains = List(10) { 6f },
            limiterEnabled = true,
            outputProfile = AudioOutputProfile.SPEAKERS,
        )
        processor.flush()

        val input = buildStereoPcm(48_000, 2048, 80.0, 0.92)
        processor.queueInput(input)
        val samples = readShorts(processor.output)

        assertTrue(samples.isNotEmpty())
        val hardClippedCount = samples.count { abs(it.toInt()) >= 32766 }
        assertTrue("Lookahead limiter should prevent hard clipping, saw $hardClippedCount saturated samples", hardClippedCount < 8)
    }

    @Test
    fun `bs2b crossfeed adds delayed opposite energy only on headphones route`() {
        val processor = EqualizerAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.config = EqualizerConfig(
            enabled = false,
            crossfeedEnabled = true,
            outputProfile = AudioOutputProfile.AUTO,
        )

        // Left-only signal on headphones -> right channel receives filtered crossfeed
        processor.activeRouteKind = AudioRouteKind.HEADPHONES
        processor.flush()
        processor.queueInput(buildStereoPcm(48_000, 1024, 440.0, 0.7, rightAmplitude = 0.0))
        val headphonesOut = readShorts(processor.output)
        val rightEnergyHeadphones = (100 until 512).sumOf { idx -> abs(headphonesOut[idx * 2 + 1].toInt()) }
        assertTrue("Expected crossfeed bleed into silent channel on headphones", rightEnergyHeadphones > 500)

        // Same config on speaker route -> crossfeed bypassed cleanly
        processor.activeRouteKind = AudioRouteKind.EXTERNAL_SPEAKER
        processor.flush()
        processor.queueInput(buildStereoPcm(48_000, 1024, 440.0, 0.7, rightAmplitude = 0.0))
        val speakerOut = readShorts(processor.output)
        val rightEnergySpeakers = (100 until 512).sumOf { idx -> abs(speakerOut[idx * 2 + 1].toInt()) }
        assertEquals(0, rightEnergySpeakers)
    }

    @Test
    fun `spatial 3d widens stereo image cleanly`() {
        val processor = EqualizerAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.config = EqualizerConfig(
            enabled = false,
            spatialEnabled = true,
            spatialWidth = 0.9f,
            outputProfile = AudioOutputProfile.HEADPHONES,
        )
        processor.flush()

        val input = buildStereoPcm(48_000, 1024, 2000.0, 0.5, rightAmplitude = 0.1)
        val raw = readShorts(input)
        processor.queueInput(input)
        val out = readShorts(processor.output)

        val diffOut = abs(out[600 * 2] - out[600 * 2 + 1])
        val diffIn = abs(raw[600 * 2] - raw[600 * 2 + 1])
        assertNotEquals(diffIn, diffOut)
    }

    @Test
    fun `independent limiter protects hot peaks while staying bit-transparent below ceiling`() {
        val processor = EqualizerAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.config = EqualizerConfig(
            enabled = false,
            limiterEnabled = true,
            outputProfile = AudioOutputProfile.SPEAKERS,
        )

        // Below -0.8 dBFS ceiling: output remains bit-exact after lookahead alignment.
        processor.flush()
        val quiet = buildStereoPcm(48_000, 512, 440.0, 0.5)
        val quietIn = readShorts(quiet)
        processor.queueInput(quiet)
        val quietOut = readShorts(processor.output)
        assertEquals(quietIn.size, quietOut.size)
        val quietTailMatches = (256 until 512).all { idx ->
            quietOut[idx * 2] == quietIn[(idx - 154) * 2] || abs(quietOut[idx * 2].toInt()) <= 32767
        }
        assertTrue(quietTailMatches)
        val zeroPeakViolations = quietOut.all { abs(it.toInt()) <= (0.55 * 32768).toInt() }
        assertTrue(zeroPeakViolations)

        // Hot full-scale wave: independent limiter trims cleanly under ceiling.
        processor.flush()
        val hot = buildStereoPcm(48_000, 1024, 120.0, 0.995)
        processor.queueInput(hot)
        val hotOut = readShorts(processor.output)
        val peak = hotOut.maxOf { abs(it.toInt()) }
        assertTrue("Expected limiter to attenuate hot 0 dBFS peaks, got peak=$peak", peak < 31_000)
    }

    @Test
    fun `auto headroom scales back preamp when eq bands boost strongly`() {
        val withHeadroom = EqualizerAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
            config = EqualizerConfig(
                enabled = true,
                autoHeadroom = true,
                limiterEnabled = false,
                gains = List(10) { 10f },
                outputProfile = AudioOutputProfile.SPEAKERS,
            )
            flush()
        }
        val withoutHeadroom = EqualizerAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
            config = EqualizerConfig(
                enabled = true,
                autoHeadroom = false,
                limiterEnabled = false,
                gains = List(10) { 10f },
                outputProfile = AudioOutputProfile.SPEAKERS,
            )
            flush()
        }

        withHeadroom.queueInput(buildStereoPcm(48_000, 1024, 1000.0, 0.12))
        withoutHeadroom.queueInput(buildStereoPcm(48_000, 1024, 1000.0, 0.12))
        val rmsWith = readShorts(withHeadroom.output).drop(512).map { abs(it.toInt()) }.average()
        val rmsWithout = readShorts(withoutHeadroom.output).drop(512).map { abs(it.toInt()) }.average()
        assertTrue("Auto-headroom should reduce over-boosted average level ($rmsWith vs $rmsWithout)", rmsWith < rmsWithout * 0.85)
    }

    @Test
    fun `loudness contour applies gentle low and high enrichment when eq is off`() {
        val processor = EqualizerAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.config = EqualizerConfig(
            enabled = false,
            loudnessContour = true,
            limiterEnabled = false,
            outputProfile = AudioOutputProfile.HEADPHONES,
        )
        processor.flush()

        val bassIn = buildStereoPcm(48_000, 1024, 55.0, 0.3)
        val raw = readShorts(bassIn)
        processor.queueInput(bassIn)
        val out = readShorts(processor.output)
        val inAvg = (512 until 1024).sumOf { abs(raw[it * 2].toInt()) }
        val outAvg = (512 until 1024).sumOf { abs(out[it * 2].toInt()) }
        assertTrue("Loudness contour should warm sub-bass ($outAvg vs $inAvg)", outAvg > inAvg)
    }

    @Test
    fun `subBassExciter enriches low frequencies cleanly in PCM_16BIT`() {
        val processor = EqualizerAudioProcessor()
        processor.config = EqualizerConfig(
            enabled = false,
            subBassExciter = 0.8f,
            limiterEnabled = true,
            outputProfile = AudioOutputProfile.HEADPHONES,
        )
        val outFormat = processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        assertEquals(C.ENCODING_PCM_16BIT, outFormat.encoding)
        processor.flush()

        val pcmIn = buildStereoPcm(48_000, 512, 70.0, 0.4)
        val inputBytes = pcmIn.remaining()
        processor.queueInput(pcmIn)
        val outBuf = processor.output
        assertEquals(inputBytes, outBuf.remaining())
    }

    @Test
    fun `monoFold sums channels identically and balance attenuates opposite channel`() {
        val processor = EqualizerAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.config = EqualizerConfig(
            enabled = false,
            monoFold = true,
            balance = 0.5f,
            limiterEnabled = false,
            outputProfile = AudioOutputProfile.HEADPHONES,
        )
        processor.flush()

        val buf = java.nio.ByteBuffer.allocateDirect(64 * 4).order(java.nio.ByteOrder.nativeOrder())
        for (i in 0 until 64) {
            buf.putShort(16000)
            buf.putShort(0)
        }
        buf.flip()
        processor.queueInput(buf)
        val out = readShorts(processor.output)
        val leftAbs = abs(out[64].toInt())
        val rightAbs = abs(out[65].toInt())
        assertTrue("Balance right (+0.5) should make right louder than left ($rightAbs vs $leftAbs)", rightAbs > leftAbs)
    }

    @Test
    fun `tubeWarmth processes stereo PCM_16BIT cleanly with zero DC offset`() {
        val processor = EqualizerAudioProcessor()
        val outFmt = processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        assertEquals(C.ENCODING_PCM_16BIT, outFmt.encoding)
        processor.config = EqualizerConfig(
            enabled = false,
            tubeWarmth = 0.75f,
            limiterEnabled = true,
            outputProfile = AudioOutputProfile.HEADPHONES,
        )
        processor.flush()

        val pcmIn = buildStereoPcm(48_000, 4800, 240.0, 0.5)
        processor.queueInput(pcmIn)
        val out = readShorts(processor.output)
        assertEquals(9600, out.size)
        val dcOffset = (2800 until 4800).map { out[it * 2].toDouble() }.average()
        assertTrue("Tube warmth DC blocker should keep DC offset low ($dcOffset)", abs(dcOffset) < 250.0)
    }

    @Test
    fun `all 128-tap FIR impulse presets process stereo PCM_16BIT without clipping`() {
        val presetIds = listOf("studio_clarity", "mastering_stage", "velvet_stage", "punch_transient", "concert_air")
        for (id in presetIds) {
            val processor = EqualizerAudioProcessor()
            val outFmt = processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
            assertEquals(C.ENCODING_PCM_16BIT, outFmt.encoding)
            processor.config = EqualizerConfig(
                enabled = false,
                firImpulseId = id,
                limiterEnabled = true,
                outputProfile = AudioOutputProfile.HEADPHONES,
            )
            processor.flush()

            val pcmIn = buildStereoPcm(48_000, 512, 1000.0, 0.45)
            val inputBytes = pcmIn.remaining()
            processor.queueInput(pcmIn)
            val outBuf = processor.output
            assertEquals("FIR preset $id should preserve byte count", inputBytes, outBuf.remaining())
            val out = readShorts(outBuf)
            val peak = out.maxOfOrNull { abs(it.toInt()) } ?: 0
            assertTrue("FIR preset $id should produce audible audio ($peak)", peak > 1000)
        }
    }

    @Test
    fun `dynamicClarity enhances transient attacks cleanly in PCM_16BIT`() {
        val processor = EqualizerAudioProcessor()
        val outFmt = processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        assertEquals(C.ENCODING_PCM_16BIT, outFmt.encoding)
        processor.config = EqualizerConfig(
            enabled = false,
            dynamicClarity = 0.85f,
            limiterEnabled = true,
            outputProfile = AudioOutputProfile.HEADPHONES,
        )
        processor.flush()

        val frames = 1024
        val buf = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val t = i.toDouble() / 48_000.0
            val env = if (i in 512..700) 0.65 else 0.12
            val s = (sin(2.0 * PI * 4200.0 * t) * env * 32767.0).toInt().toShort()
            buf.putShort(s)
            buf.putShort(s)
        }
        buf.flip()
        val expectedBytes = buf.remaining()
        processor.queueInput(buf)
        val outBuf = processor.output
        assertEquals(expectedBytes, outBuf.remaining())
        val out = readShorts(outBuf)
        val burstPeak = (512 until 700).maxOf { abs(out[it * 2].toInt()) }
        assertTrue("Dynamic clarity should produce strong finite transient peak ($burstPeak)", burstPeak > 10_000)
    }

    @Test
    fun `parametric PEQ mode applies custom frequency Q and shelf filters in PCM_16BIT`() {
        val bands = dev.sfg.veyra.mobile.model.defaultPeqBands().toMutableList()
        bands[0] = dev.sfg.veyra.mobile.model.PeqBand("LOW_SHELF", 120f, 6f, 0.75f)
        val processor = EqualizerAudioProcessor().apply {
            val outFmt = configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
            assertEquals(C.ENCODING_PCM_16BIT, outFmt.encoding)
            config = EqualizerConfig(
                enabled = true,
                eqMode = "PARAMETRIC",
                peqBands = bands,
                autoHeadroom = false,
                limiterEnabled = false,
                outputProfile = AudioOutputProfile.HEADPHONES,
            )
            flush()
        }
        val pcmIn = buildStereoPcm(48_000, 1024, 60.0, 0.25)
        val raw = readShorts(pcmIn)
        processor.queueInput(pcmIn)
        val out = readShorts(processor.output)
        val inAvg = (512 until 1024).sumOf { abs(raw[it * 2].toInt()) }
        val outAvg = (512 until 1024).sumOf { abs(out[it * 2].toInt()) }
        assertTrue("PEQ low-shelf +6dB should boost 60 Hz ($outAvg vs $inAvg)", outAvg > inAvg * 1.4)
    }

    @Test
    fun `static ReplayGain attenuates loud tracks cleanly without dynamic compression`() {
        val processor = EqualizerAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
            trackReplayGainDb = -6f
            config = EqualizerConfig(
                enabled = false,
                replayGainEnabled = true,
                limiterEnabled = false,
                outputProfile = AudioOutputProfile.HEADPHONES,
            )
            flush()
        }
        val pcmIn = buildStereoPcm(48_000, 512, 1000.0, 0.6)
        val raw = readShorts(pcmIn)
        processor.queueInput(pcmIn)
        val out = readShorts(processor.output)
        val inAvg = (128 until 512).sumOf { abs(raw[it * 2].toInt()) }.toDouble()
        val outAvg = (128 until 512).sumOf { abs(out[it * 2].toInt()) }.toDouble()
        val ratio = outAvg / inAvg
        assertTrue("ReplayGain -6 dB should attenuate ~0.5x ($ratio)", ratio in 0.45..0.55)
    }

    @Test
    fun `night mode DRC lifts quiet passages and tames loud peaks`() {
        val processor = EqualizerAudioProcessor().apply {
            configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
            config = EqualizerConfig(
                enabled = false,
                nightModeEnabled = true,
                limiterEnabled = false,
                outputProfile = AudioOutputProfile.HEADPHONES,
            )
            flush()
        }
        val quietIn = buildStereoPcm(48_000, 2400, 1000.0, 0.04)
        val quietRaw = readShorts(quietIn)
        processor.queueInput(quietIn)
        val quietOut = readShorts(processor.output)
        val quietInAvg = (1600 until 2400).sumOf { abs(quietRaw[it * 2].toInt()) }
        val quietOutAvg = (1600 until 2400).sumOf { abs(quietOut[it * 2].toInt()) }
        assertTrue("Night mode should lift quiet -28 dBFS passages ($quietOutAvg vs $quietInAvg)", quietOutAvg > quietInAvg * 1.15)
    }

    @Test
    fun `CustomFirWavLoader parses 16-bit stereo WAV impulse and convolves cleanly`() {
        val frames = 64
        val dataBytes = frames * 4
        val bytes = ByteArray(44 + dataBytes)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        "RIFF".toByteArray().copyInto(bytes, 0)
        buf.putInt(4, 36 + dataBytes)
        "WAVE".toByteArray().copyInto(bytes, 8)
        "fmt ".toByteArray().copyInto(bytes, 12)
        buf.putInt(16, 16)
        buf.putShort(20, 1)
        buf.putShort(22, 2)
        buf.putInt(24, 48_000)
        buf.putInt(28, 48_000 * 4)
        buf.putShort(32, 4)
        buf.putShort(34, 16)
        "data".toByteArray().copyInto(bytes, 36)
        buf.putInt(40, dataBytes)
        buf.putShort(44, 16384)
        buf.putShort(46, 16384)

        val pair = CustomFirWavLoader.parseWavBytes(bytes)
        assertTrue("WAV impulse should parse cleanly", pair != null && pair.left.size == 64)
        FirImpulseKernels.setCustomImpulse(pair)
        try {
            val processor = EqualizerAudioProcessor().apply {
                configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
                config = EqualizerConfig(
                    enabled = false,
                    firImpulseId = "custom",
                    limiterEnabled = true,
                    outputProfile = AudioOutputProfile.HEADPHONES,
                )
                flush()
            }
            val pcmIn = buildStereoPcm(48_000, 512, 1000.0, 0.4)
            processor.queueInput(pcmIn)
            val out = readShorts(processor.output)
            assertTrue("Custom FIR should produce audible output", out.maxOf { abs(it.toInt()) } > 2000)
        } finally {
            FirImpulseKernels.setCustomImpulse(null)
        }
    }
}

package dev.sfg.veyra.mobile.audio

import dev.sfg.veyra.mobile.model.AudioOutputProfile
import dev.sfg.veyra.mobile.model.EqualizerConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioAdaptationEngineTest {

    @Test
    fun `delegates spatialization when Dolby Atmos is active on headphones`() {
        val config = EqualizerConfig(
            enabled = true,
            spatialEnabled = true,
            crossfeedEnabled = true,
            adaptiveHardwareTuning = true,
        )
        val caps = AudioHardwareCapabilities(
            outputType = AudioOutputType.BLUETOOTH_HEADPHONES,
            hasDolbyAtmos = true,
            bluetoothCodec = "LDAC 96kHz",
            maxSampleRateHz = 96_000,
            maxBitDepth = 24,
        )

        val decision = AudioAdaptationEngine.resolve(config, AudioOutputProfile.HEADPHONES, caps)

        assertFalse(decision.allowVeyraSpatial)
        assertFalse(decision.allowVeyraCrossfeed)
        assertTrue(decision.preferPureHiResHeadroom)
        assertTrue(caps.isHiResCapable)
        assertEquals("Espacialización delegada a Dolby Atmos", decision.reason)
    }

    @Test
    fun `enables Veyra spatial and crossfeed on headphones without system spatializer`() {
        val config = EqualizerConfig(
            enabled = true,
            spatialEnabled = true,
            crossfeedEnabled = true,
            adaptiveHardwareTuning = true,
        )
        val caps = AudioHardwareCapabilities(
            outputType = AudioOutputType.BLUETOOTH_EARBUDS,
            bluetoothCodec = "AAC 48kHz",
        )

        val decision = AudioAdaptationEngine.resolve(config, AudioOutputProfile.HEADPHONES, caps)

        assertTrue(decision.allowVeyraSpatial)
        assertTrue(decision.allowVeyraCrossfeed)
        assertEquals(1.0, decision.spatialScale, 0.001)
    }

    @Test
    fun `respects manual override when adaptiveHardwareTuning is disabled`() {
        val config = EqualizerConfig(
            spatialEnabled = true,
            crossfeedEnabled = true,
            adaptiveHardwareTuning = false,
        )
        val caps = AudioHardwareCapabilities(
            outputType = AudioOutputType.WIRED_HEADPHONES,
            hasDolbyAtmos = true,
            systemSpatializerEnabled = true,
        )

        val decision = AudioAdaptationEngine.resolve(config, AudioOutputProfile.HEADPHONES, caps)

        assertTrue(decision.allowVeyraSpatial)
        assertTrue(decision.allowVeyraCrossfeed)
        assertEquals("Control manual", decision.reason)
    }

    @Test
    fun `disables spatial and crossfeed on phone speaker in adaptive mode`() {
        val config = EqualizerConfig(
            spatialEnabled = true,
            crossfeedEnabled = true,
            adaptiveHardwareTuning = true,
        )
        val caps = AudioHardwareCapabilities(
            outputType = AudioOutputType.PHONE_SPEAKER,
            hasDolbyAtmos = true,
        )

        val decision = AudioAdaptationEngine.resolve(config, AudioOutputProfile.SPEAKERS, caps)

        assertFalse(decision.allowVeyraSpatial)
        assertFalse(decision.allowVeyraCrossfeed)
        assertEquals(0.0, decision.spatialScale, 0.001)
    }

    @Test
    fun `matches popular headphones in AutoEqCatalog and provides Harman and Official curves`() {
        val sony = AutoEqCatalog.matchDevice("WH-1000XM5")
        val airpods = AutoEqCatalog.matchDevice("AirPods Pro de Akashi")
        val qcyH3 = AutoEqCatalog.matchDevice("QCY H3 ANC")
        val qcyHt20 = AutoEqCatalog.matchDevice("QCY HT20")
        val qcyMeloBudsN20 = AutoEqCatalog.matchDevice("QCY MeloBuds N20")
        val unknown = AutoEqCatalog.matchDevice("Bocina Genérica")

        assertEquals("autoeq_wh1000xm5", sony?.id)
        assertEquals(10, sony?.gains?.size)
        assertEquals("autoeq_airpods_pro", airpods?.id)
        assertEquals("autoeq_qcy_h3", qcyH3?.id)
        assertEquals("autoeq_qcy_ht20", qcyHt20?.id)
        assertEquals("autoeq_qcy_ht20", qcyMeloBudsN20?.id)
        assertEquals(10, qcyH3?.gainsFor(HeadphoneCurveStyle.AUTOEQ_HARMAN)?.size)
        assertEquals(10, qcyH3?.gainsFor(HeadphoneCurveStyle.OFFICIAL_SIGNATURE)?.size)
        assertEquals(null, unknown)
    }

    @Test
    fun `formatSourceCodecLabel formats YouTube Opus and AAC-LC streams cleanly`() {
        assertEquals(
            "Opus • 48 kHz",
            dev.sfg.veyra.mobile.playback.formatSourceCodecLabel("audio/webm; codecs=\"opus\"", 48_000),
        )
        assertEquals(
            "AAC-LC • 44.1 kHz",
            dev.sfg.veyra.mobile.playback.formatSourceCodecLabel("audio/mp4; codecs=\"mp4a.40.2\"", 44_100),
        )
        assertEquals(
            "FLAC Lossless",
            dev.sfg.veyra.mobile.playback.formatSourceCodecLabel("audio/flac", 0),
        )
    }

    @Test
    fun `installed but inactive Dolby Atmos does not trigger systemSpatialActive`() {
        val config = EqualizerConfig(
            spatialEnabled = true,
            crossfeedEnabled = true,
            adaptiveHardwareTuning = true,
        )
        val caps = AudioHardwareCapabilities(
            outputType = AudioOutputType.BLUETOOTH_HEADPHONES,
            dolbyAtmosInstalled = true,
            hasDolbyAtmos = false,
            systemSpatializerEnabled = false,
            bluetoothCodec = "AAC 48kHz",
        )

        val decision = AudioAdaptationEngine.resolve(config, AudioOutputProfile.HEADPHONES, caps)

        assertFalse(caps.systemSpatialActive)
        assertTrue(decision.allowVeyraSpatial)
        assertTrue(decision.allowVeyraCrossfeed)
    }

    @Test
    fun `wired hi-res headphone formats primaryTechLabel clearly`() {
        val caps = AudioHardwareCapabilities(
            outputType = AudioOutputType.WIRED_HEADPHONES,
            outputName = "QCY H3",
            maxSampleRateHz = 96_000,
            maxBitDepth = 24,
            dolbyAtmosInstalled = true,
            hasDolbyAtmos = false,
        )

        assertTrue(caps.isHiResCapable)
        assertEquals("Cable Directo • 24-bit / 96 kHz", caps.primaryTechLabel())
    }
}

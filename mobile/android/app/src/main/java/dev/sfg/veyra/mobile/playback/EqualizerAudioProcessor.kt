package dev.sfg.veyra.mobile.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import dev.sfg.veyra.mobile.audio.AudioAdaptationEngine
import dev.sfg.veyra.mobile.audio.AudioHardwareCapabilities
import dev.sfg.veyra.mobile.model.AudioOutputProfile
import dev.sfg.veyra.mobile.model.EQ_BANDS
import dev.sfg.veyra.mobile.model.EqualizerConfig
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

/** Physical route classification used when [AudioOutputProfile.AUTO] is active. */
enum class AudioRouteKind {
    HEADPHONES,
    EXTERNAL_SPEAKER,
    INTERNAL_SPEAKER,
}

/**
 * Veyra Pro DSP processor:
 * - Analog-matched Orfanidis-style 10-band parametric EQ + low-shelf bass boost
 * - Real BS2B binaural crossfeed (interaural delay + 700 Hz low-pass) for headphones
 * - Clean Mid/Side 3D Spatial stage preserving centered sub-bass + subtle early reflections
 * - Lookahead peak limiter (~3.2 ms) replacing hard/soft clipping
 * - 64-bit internal processing with TPDF dither to 16-bit PCM output
 */
@UnstableApi
class EqualizerAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var config: EqualizerConfig = EqualizerConfig()
        set(value) {
            field = value
            updateCoefficients()
        }

    @Volatile
    var activeRouteKind: AudioRouteKind = AudioRouteKind.INTERNAL_SPEAKER

    @Volatile
    var activeHardwareCapabilities: AudioHardwareCapabilities = AudioHardwareCapabilities()

    @Volatile
    var trackReplayGainDb: Float = 0f

    @Volatile
    var systemVolumeFraction: Float = 0.5f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            if (field != clamped) {
                field = clamped
                if (config.loudnessContour) updateCoefficients()
            }
        }

    private var channelCount = 0
    private var sampleRate = 0

    // State [x[n-1], x[n-2], y[n-1], y[n-2]]
    private var eqState = Array(0) { Array(10) { DoubleArray(4) } }
    private var bassState = Array(0) { DoubleArray(4) }
    private var loudnessLowState = Array(0) { DoubleArray(4) }
    private var loudnessHighState = Array(0) { DoubleArray(4) }

    // Coeffs [b0/a0, b1/a0, b2/a0, a1/a0, a2/a0]
    private val eqCoeffs = Array(10) { DoubleArray(5) }
    private val bassCoeffs = DoubleArray(5)
    private val loudnessLowCoeffs = DoubleArray(5)
    private val loudnessHighCoeffs = DoubleArray(5)

    // BS2B interaural delay + 1-pole low-pass (~280 us, ~700 Hz)
    private var bs2bDelayL = DoubleArray(1)
    private var bs2bDelayR = DoubleArray(1)
    private var bs2bDelaySize = 1
    private var bs2bDelayIndex = 0
    private var bs2bLpL = 0.0
    private var bs2bLpR = 0.0
    private var bs2bLpAlpha = 0.08

    // 3D Spatial side high-pass (~220 Hz) + stereo early-reflection & all-pass decorrelation
    private var spatialSideHpPrevIn = 0.0
    private var spatialSideHpPrevOut = 0.0
    private var spatialHpAlpha = 0.96
    private var reflBufferL = DoubleArray(1)
    private var reflBufferR = DoubleArray(1)
    private var reflSizeL = 1
    private var reflSizeR = 1
    private var reflIdxL = 0
    private var reflIdxR = 0
    private var apPrevInL = 0.0
    private var apPrevOutL = 0.0
    private var apPrevInR = 0.0
    private var apPrevOutR = 0.0

    // Lookahead peak limiter ring buffer (~3.2 ms) + bit-exact bypass ring
    private var limRingL = DoubleArray(1)
    private var limRingR = DoubleArray(1)
    private var limRawL = ShortArray(1)
    private var limRawR = ShortArray(1)
    private var limRingSize = 1
    private var limRingIdx = 0
    private var limGain = 1.0
    private var limPeakHold = 0.0
    private var limHoldSamples = 0
    private var limAttackCoeff = 0.03
    private var limReleaseCoeff = 0.0005
    private var limOutL = 0.0
    private var limOutR = 0.0

    private var ditherSeed = 0x5DEECE66DL
    private var cachedConfig: EqualizerConfig? = null
    private var cachedVolumeBucket = -1

    // Sub-Bass Harmonic Exciter (~95 Hz 1-pole low-pass sidechain)
    private var exciterLpL = 0.0
    private var exciterLpR = 0.0
    private var exciterAlpha = 0.012

    // VacuumTube-inspired 2x oversampled asymmetric warmth + 12 Hz DC blocker
    private var tubePrevRawL = 0.0
    private var tubePrevRawR = 0.0
    private var tubePrevInL = 0.0
    private var tubePrevOutL = 0.0
    private var tubePrevInR = 0.0
    private var tubePrevOutR = 0.0
    private var tubeDcAlpha = 0.9985

    // Dynamic transient clarity enhancer (>1850 Hz envelope follower)
    private var clarPrevInL = 0.0
    private var clarPrevOutL = 0.0
    private var clarPrevInR = 0.0
    private var clarPrevOutR = 0.0
    private var clarHpAlpha = 0.80
    private var clarFastEnv = 0.0
    private var clarSlowEnv = 0.0
    private var clarFastCoeff = 0.01
    private var clarSlowCoeff = 0.0005

    // Up to 512-tap Stereo Convolver FIR ring buffers
    private val firHistL = DoubleArray(FirImpulseKernels.MAX_TAP_COUNT)
    private val firHistR = DoubleArray(FirImpulseKernels.MAX_TAP_COUNT)
    private var firIdx = 0

    // Smart Night Mode DRC envelope
    private var nightEnv = 0.0
    private var nightAttackCoeff = 0.002
    private var nightReleaseCoeff = 0.00012

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        channelCount = inputAudioFormat.channelCount
        sampleRate = inputAudioFormat.sampleRate

        eqState = Array(channelCount) { Array(10) { DoubleArray(4) } }
        bassState = Array(channelCount) { DoubleArray(4) }
        loudnessLowState = Array(channelCount) { DoubleArray(4) }
        loudnessHighState = Array(channelCount) { DoubleArray(4) }

        initDspBuffers(sampleRate)
        cachedConfig = null
        updateCoefficients()

        return inputAudioFormat
    }

    override fun isActive(): Boolean = sampleRate != 0

    override fun onFlush() {
        super.onFlush()
        for (ch in eqState.indices) {
            for (band in eqState[ch].indices) eqState[ch][band].fill(0.0)
        }
        for (ch in bassState.indices) bassState[ch].fill(0.0)
        for (ch in loudnessLowState.indices) loudnessLowState[ch].fill(0.0)
        for (ch in loudnessHighState.indices) loudnessHighState[ch].fill(0.0)
        bs2bDelayL.fill(0.0)
        bs2bDelayR.fill(0.0)
        bs2bLpL = 0.0
        bs2bLpR = 0.0
        bs2bDelayIndex = 0
        spatialSideHpPrevIn = 0.0
        spatialSideHpPrevOut = 0.0
        reflBufferL.fill(0.0)
        reflBufferR.fill(0.0)
        reflIdxL = 0
        reflIdxR = 0
        apPrevInL = 0.0
        apPrevOutL = 0.0
        apPrevInR = 0.0
        apPrevOutR = 0.0
        limRingL.fill(0.0)
        limRingR.fill(0.0)
        limRawL.fill(0)
        limRawR.fill(0)
        limRingIdx = 0
        limGain = 1.0
        limPeakHold = 0.0
        limHoldSamples = 0
        limOutL = 0.0
        limOutR = 0.0
        exciterLpL = 0.0
        exciterLpR = 0.0
        tubePrevRawL = 0.0
        tubePrevRawR = 0.0
        tubePrevInL = 0.0
        tubePrevOutL = 0.0
        tubePrevInR = 0.0
        tubePrevOutR = 0.0
        clarPrevInL = 0.0
        clarPrevOutL = 0.0
        clarPrevInR = 0.0
        clarPrevOutR = 0.0
        clarFastEnv = 0.0
        clarSlowEnv = 0.0
        firHistL.fill(0.0)
        firHistR.fill(0.0)
        firIdx = 0
        nightEnv = 0.0
    }

    private fun initDspBuffers(sr: Int) {
        bs2bDelaySize = max(2, (sr * 0.00028).roundToInt()).coerceAtMost(64)
        bs2bDelayL = DoubleArray(bs2bDelaySize)
        bs2bDelayR = DoubleArray(bs2bDelaySize)
        bs2bDelayIndex = 0
        bs2bLpL = 0.0
        bs2bLpR = 0.0
        bs2bLpAlpha = (1.0 - exp(-2.0 * PI * 700.0 / sr)).coerceIn(0.01, 0.5)
        exciterAlpha = (1.0 - exp(-2.0 * PI * 95.0 / sr)).coerceIn(0.002, 0.08)
        tubeDcAlpha = exp(-2.0 * PI * 12.0 / sr).coerceIn(0.95, 0.9995)
        val clarRc = 1.0 / (2.0 * PI * 1850.0)
        val clarDt = 1.0 / sr
        clarHpAlpha = (clarRc / (clarRc + clarDt)).coerceIn(0.4, 0.96)
        clarFastCoeff = (1.0 - exp(-1.0 / max(1.0, sr * 0.0035))).coerceIn(0.001, 0.25)
        clarSlowCoeff = (1.0 - exp(-1.0 / max(1.0, sr * 0.065))).coerceIn(0.0001, 0.05)
        clarPrevInL = 0.0; clarPrevOutL = 0.0
        clarPrevInR = 0.0; clarPrevOutR = 0.0
        clarFastEnv = 0.0; clarSlowEnv = 0.0
        tubePrevRawL = 0.0; tubePrevRawR = 0.0
        firHistL.fill(0.0)
        firHistR.fill(0.0)
        firIdx = 0
        nightEnv = 0.0
        nightAttackCoeff = (1.0 - exp(-1.0 / max(1.0, sr * 0.012))).coerceIn(0.0005, 0.1)
        nightReleaseCoeff = (1.0 - exp(-1.0 / max(1.0, sr * 0.180))).coerceIn(0.00005, 0.02)

        val hpCutoff = 220.0
        val rc = 1.0 / (2.0 * PI * hpCutoff)
        val dt = 1.0 / sr
        spatialHpAlpha = rc / (rc + dt)
        spatialSideHpPrevIn = 0.0
        spatialSideHpPrevOut = 0.0

        reflSizeL = max(16, (sr * 0.009).roundToInt()).coerceAtMost(1024)
        reflSizeR = max(16, (sr * 0.014).roundToInt()).coerceAtMost(1024)
        reflBufferL = DoubleArray(reflSizeL)
        reflBufferR = DoubleArray(reflSizeR)
        reflIdxL = 0
        reflIdxR = 0

        limRingSize = max(16, (sr * 0.0032).roundToInt()).coerceAtMost(384)
        limRingL = DoubleArray(limRingSize)
        limRingR = DoubleArray(limRingSize)
        limRawL = ShortArray(limRingSize)
        limRawR = ShortArray(limRingSize)
        limRingIdx = 0
        limGain = 1.0
        limPeakHold = 0.0
        limHoldSamples = 0
        limAttackCoeff = 1.0 - exp(-1.0 / max(1.0, sr * 0.0006))
        limReleaseCoeff = 1.0 - exp(-1.0 / max(1.0, sr * 0.090))
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val frames = inputBuffer.remaining() / (2 * channelCount)
        if (frames == 0) return
        if (sampleRate > 0 && channelCount > 0) {
            LiveAudioSpectrumMeter.tapPcm16(inputBuffer, channelCount, sampleRate)
        }

        val cnf = config
        val effectiveProfile = resolveEffectiveProfile(cnf.outputProfile)
        if (effectiveProfile == AudioOutputProfile.PURE) {
            copyPassThrough(inputBuffer)
            return
        }

        val eqEnabled = cnf.enabled
        val useLoudness = cnf.loudnessContour
        val adaptation = AudioAdaptationEngine.resolve(cnf, effectiveProfile, activeHardwareCapabilities)
        val useSpatial = adaptation.allowVeyraSpatial && channelCount == 2 && cnf.clampedSpatialWidth > 0.01f
        val useCrossfeed = adaptation.allowVeyraCrossfeed && channelCount == 2
        val exciterAmount = cnf.clampedSubBassExciter.toDouble()
        val useExciter = exciterAmount > 0.01 && channelCount == 2
        val bal = cnf.clampedBalance.toDouble()
        val useBalance = abs(bal) > 0.01 && channelCount == 2
        val useMonoFold = cnf.monoFold && channelCount == 2
        val tubeAmount = cnf.clampedTubeWarmth.toDouble()
        val useTubeWarmth = tubeAmount > 0.01 && channelCount == 2
        val clarityAmount = cnf.clampedDynamicClarity.toDouble()
        val useDynamicClarity = clarityAmount > 0.01 && channelCount == 2
        val firKernel = if (channelCount == 2) FirImpulseKernels.resolve(cnf.firImpulseId) else null
        val useFir = firKernel != null
        val useReplayGain = cnf.replayGainEnabled && abs(trackReplayGainDb) > 0.05f
        val useNightMode = cnf.nightModeEnabled && channelCount == 2
        val useLimiter = cnf.limiterEnabled
        val shapingActive = eqEnabled || useLoudness || useSpatial || useCrossfeed ||
            useExciter || useBalance || useMonoFold || useTubeWarmth || useDynamicClarity ||
            useFir || useReplayGain || useNightMode

        if ((!shapingActive && !useLimiter) || channelCount == 0) {
            copyPassThrough(inputBuffer)
            return
        }

        val output = replaceOutputBuffer(inputBuffer.remaining())
        val isParametric = cnf.eqMode == "PARAMETRIC"
        val gains = if (isParametric) cnf.clampedPeqBands.map { it.clampedGainDb } else cnf.clampedGains
        val maxPositiveBoost = max(
            if (eqEnabled) gains.maxOrNull()?.coerceAtLeast(0f)?.toDouble() ?: 0.0 else 0.0,
            if (eqEnabled) cnf.clampedBassBoost.toDouble() * 10.0 else 0.0,
        ) + (if (useLoudness) 1.0 else 0.0)
        val autoHeadroomDb = if (cnf.autoHeadroom && maxPositiveBoost > 0.25) {
            -(maxPositiveBoost * 0.65).coerceAtMost(9.0)
        } else 0.0
        val basePreampDb = if (eqEnabled) cnf.clampedPreampDb.toDouble() else 0.0
        val preampLevel = 10.0.pow((basePreampDb + autoHeadroomDb).coerceIn(-12.0, 6.0) / 20.0)
        val replayGainLinear = if (useReplayGain) {
            10.0.pow(trackReplayGainDb.coerceIn(-12f, 6f).toDouble() / 20.0)
        } else 1.0
        val hasBassBoost = eqEnabled && cnf.clampedBassBoost > 0.01f
        val activeBands = BooleanArray(10) { i -> eqEnabled && abs(gains[i]) > 0.05f }
        val spatialDepth = if (useSpatial) {
            cnf.clampedSpatialWidth.toDouble() * adaptation.spatialScale
        } else 0.0
        val (_, crossfeedFeedF) = cnf.effectiveCrossfeedParams()
        val crossfeedFeed = crossfeedFeedF.toDouble()
        val crossfeedDirect = 1.0 - crossfeedFeed * 0.5

        if (channelCount == 2) {
            for (frame in 0 until frames) {
                val rawShortL = inputBuffer.short
                val rawShortR = inputBuffer.short
                var left = rawShortL.toDouble() / 32768.0
                var right = rawShortR.toDouble() / 32768.0

                if (useReplayGain) {
                    left *= replayGainLinear
                    right *= replayGainLinear
                }

                if (eqEnabled || useLoudness) {
                    left = processChannel(0, left, preampLevel, activeBands, hasBassBoost, useLoudness)
                    right = processChannel(1, right, preampLevel, activeBands, hasBassBoost, useLoudness)
                }

                if (spatialDepth > 0.0) {
                    val mid = 0.5 * (left + right)
                    val side = 0.5 * (left - right)
                    // Keep low bass centered while widening mid/high ambience.
                    val sideHigh = spatialHpAlpha * (spatialSideHpPrevOut + side - spatialSideHpPrevIn)
                    spatialSideHpPrevIn = side
                    spatialSideHpPrevOut = sideHigh
                    val sideLow = side - sideHigh
                    val widenedSide = sideLow + sideHigh * (1.0 + 0.42 * spatialDepth)

                    val tapL = reflBufferL[reflIdxL]
                    val tapR = reflBufferR[reflIdxR]
                    reflBufferL[reflIdxL] = sideHigh * 0.45
                    reflBufferR[reflIdxR] = -sideHigh * 0.45
                    reflIdxL = (reflIdxL + 1) % reflSizeL
                    reflIdxR = (reflIdxR + 1) % reflSizeR

                    // All-pass decorrelator softens comb coloration in dry vocals.
                    val apCoeff = 0.42
                    val apL = -apCoeff * tapL + apPrevInL + apCoeff * apPrevOutL
                    apPrevInL = tapL
                    apPrevOutL = apL
                    val apR = apCoeff * tapR + apPrevInR - apCoeff * apPrevOutR
                    apPrevInR = tapR
                    apPrevOutR = apR

                    val reflMix = 0.065 * spatialDepth
                    left = mid + widenedSide + apL * reflMix
                    right = mid - widenedSide + apR * reflMix
                }

                if (useCrossfeed) {
                    val delayedR = bs2bDelayR[bs2bDelayIndex]
                    val delayedL = bs2bDelayL[bs2bDelayIndex]
                    bs2bDelayL[bs2bDelayIndex] = left
                    bs2bDelayR[bs2bDelayIndex] = right
                    bs2bDelayIndex = (bs2bDelayIndex + 1) % bs2bDelaySize

                    bs2bLpL += bs2bLpAlpha * (delayedL - bs2bLpL)
                    bs2bLpR += bs2bLpAlpha * (delayedR - bs2bLpR)

                    val outL = left * crossfeedDirect + bs2bLpR * crossfeedFeed
                    val outR = right * crossfeedDirect + bs2bLpL * crossfeedFeed
                    left = outL
                    right = outR
                }

                if (useExciter) {
                    exciterLpL += exciterAlpha * (left - exciterLpL)
                    exciterLpR += exciterAlpha * (right - exciterLpR)
                    // Soft 2nd/3rd order bass harmonics for small speakers & earbuds.
                    val harmL = kotlin.math.tanh(exciterLpL * 2.2) - exciterLpL
                    val harmR = kotlin.math.tanh(exciterLpR * 2.2) - exciterLpR
                    val mix = exciterAmount * 0.28
                    left += harmL * mix
                    right += harmR * mix
                }

                if (useDynamicClarity) {
                    val highL = clarHpAlpha * (clarPrevOutL + left - clarPrevInL)
                    clarPrevInL = left
                    clarPrevOutL = highL
                    val highR = clarHpAlpha * (clarPrevOutR + right - clarPrevInR)
                    clarPrevInR = right
                    clarPrevOutR = highR
                    val hfMag = 0.5 * (abs(highL) + abs(highR))
                    clarFastEnv += clarFastCoeff * (hfMag - clarFastEnv)
                    clarSlowEnv += clarSlowCoeff * (hfMag - clarSlowEnv)
                    val transientBoost = ((clarFastEnv - clarSlowEnv) / (clarSlowEnv + 0.025))
                        .coerceIn(0.0, 0.45) * clarityAmount * 0.85
                    left += highL * transientBoost
                    right += highR * transientBoost
                }

                if (useTubeWarmth) {
                    val drive = 1.0 + tubeAmount * 1.8
                    val driveNorm = kotlin.math.tanh(drive)
                    val quadWeight = 0.14 * tubeAmount
                    // 2x oversampled midpoint + current sample shaper reduces harmonic aliasing.
                    val midL = 0.5 * (tubePrevRawL + left)
                    val midR = 0.5 * (tubePrevRawR + right)
                    tubePrevRawL = left
                    tubePrevRawR = right
                    val shapedMidL = kotlin.math.tanh(midL * drive + quadWeight * midL * midL) / driveNorm
                    val shapedCurL = kotlin.math.tanh(left * drive + quadWeight * left * left) / driveNorm
                    val antiAliasedL = 0.5 * (shapedMidL + shapedCurL)
                    val cleanL = antiAliasedL - tubePrevInL + tubeDcAlpha * tubePrevOutL
                    tubePrevInL = antiAliasedL
                    tubePrevOutL = cleanL

                    val shapedMidR = kotlin.math.tanh(midR * drive + quadWeight * midR * midR) / driveNorm
                    val shapedCurR = kotlin.math.tanh(right * drive + quadWeight * right * right) / driveNorm
                    val antiAliasedR = 0.5 * (shapedMidR + shapedCurR)
                    val cleanR = antiAliasedR - tubePrevInR + tubeDcAlpha * tubePrevOutR
                    tubePrevInR = antiAliasedR
                    tubePrevOutR = cleanR

                    val mix = tubeAmount * 0.55
                    left += (cleanL - left) * mix
                    right += (cleanR - right) * mix
                }

                if (firKernel != null) {
                    firHistL[firIdx] = left
                    firHistR[firIdx] = right
                    val kL = firKernel.left
                    val kR = firKernel.right
                    val tapCount = min(kL.size, FirImpulseKernels.MAX_TAP_COUNT)
                    var sumL = 0.0
                    var sumR = 0.0
                    for (k in 0 until tapCount) {
                        val ringPos = (firIdx - k) and FirImpulseKernels.MAX_TAP_MASK
                        sumL += kL[k] * firHistL[ringPos]
                        sumR += kR[k] * firHistR[ringPos]
                    }
                    firIdx = (firIdx + 1) and FirImpulseKernels.MAX_TAP_MASK
                    left = sumL
                    right = sumR
                }

                if (useNightMode) {
                    val peak = max(abs(left), abs(right))
                    val coeff = if (peak > nightEnv) nightAttackCoeff else nightReleaseCoeff
                    nightEnv += coeff * (peak - nightEnv)
                    val nightGain = computeNightModeGain(nightEnv)
                    left *= nightGain
                    right *= nightGain
                }

                if (useMonoFold) {
                    val mono = 0.5 * (left + right)
                    left = mono
                    right = mono
                }

                if (useBalance) {
                    val gainL = min(1.0, 1.0 - bal)
                    val gainR = min(1.0, 1.0 + bal)
                    left *= gainL
                    right *= gainR
                }

                if (useLimiter) {
                    val slot = limRingIdx
                    val outRawL = limRawL[slot]
                    val outRawR = limRawR[slot]
                    limRawL[slot] = rawShortL
                    limRawR[slot] = rawShortR
                    applyLookaheadLimiter(left, right)
                    if (!shapingActive && limGain >= 0.99999) {
                        // Bit-transparent below limiter ceiling when shaping stages are off.
                        output.putShort(outRawL)
                        output.putShort(outRawR)
                    } else {
                        output.putShort(quantizeWithTpdf(limOutL))
                        output.putShort(quantizeWithTpdf(limOutR))
                    }
                } else {
                    output.putShort(quantizeWithTpdf(left))
                    output.putShort(quantizeWithTpdf(right))
                }
            }
        } else {
            for (frame in 0 until frames) {
                for (channel in 0 until channelCount) {
                    val rawShort = inputBuffer.short
                    val raw = (rawShort.toDouble() / 32768.0) * replayGainLinear
                    val processed = if (eqEnabled || useLoudness) {
                        processChannel(channel, raw, preampLevel, activeBands, hasBassBoost, useLoudness)
                    } else raw
                    val limited = if (useLimiter) softLimitMono(processed) else processed
                    if (!shapingActive && abs(processed) <= LIMITER_CEILING) {
                        output.putShort(rawShort)
                    } else {
                        output.putShort(quantizeWithTpdf(limited))
                    }
                }
            }
        }

        inputBuffer.position(inputBuffer.limit())
        output.flip()
    }

    private fun copyPassThrough(inputBuffer: ByteBuffer) {
        val output = replaceOutputBuffer(inputBuffer.remaining())
        output.put(inputBuffer)
        output.flip()
    }

    private fun resolveEffectiveProfile(profile: AudioOutputProfile): AudioOutputProfile = when (profile) {
        AudioOutputProfile.HEADPHONES -> AudioOutputProfile.HEADPHONES
        AudioOutputProfile.SPEAKERS -> AudioOutputProfile.SPEAKERS
        AudioOutputProfile.PURE -> AudioOutputProfile.PURE
        AudioOutputProfile.AUTO -> when (activeRouteKind) {
            AudioRouteKind.HEADPHONES -> AudioOutputProfile.HEADPHONES
            AudioRouteKind.EXTERNAL_SPEAKER, AudioRouteKind.INTERNAL_SPEAKER -> AudioOutputProfile.SPEAKERS
        }
    }

    private fun applyLookaheadLimiter(inL: Double, inR: Double) {
        val outL = limRingL[limRingIdx]
        val outR = limRingR[limRingIdx]
        limRingL[limRingIdx] = inL
        limRingR[limRingIdx] = inR
        limRingIdx = (limRingIdx + 1) % limRingSize

        val inPeak = max(abs(inL), abs(inR))
        if (inPeak >= limPeakHold) {
            limPeakHold = inPeak
            limHoldSamples = limRingSize
        } else if (limHoldSamples > 0) {
            limHoldSamples--
        } else {
            limPeakHold += limReleaseCoeff * (inPeak - limPeakHold)
        }

        val targetGain = if (limPeakHold > LIMITER_CEILING) LIMITER_CEILING / limPeakHold else 1.0
        val coeff = if (targetGain < limGain) limAttackCoeff else limReleaseCoeff
        limGain += coeff * (targetGain - limGain)

        val outPeak = max(abs(outL), abs(outR))
        if (outPeak * limGain > LIMITER_CEILING) {
            limGain = LIMITER_CEILING / outPeak
        }

        limOutL = (outL * limGain).coerceIn(-1.0, 1.0)
        limOutR = (outR * limGain).coerceIn(-1.0, 1.0)
    }

    private fun softLimitMono(sample: Double): Double {
        val absVal = abs(sample)
        if (absVal <= LIMITER_CEILING) return sample
        val excess = absVal - LIMITER_CEILING
        val headroom = 1.0 - LIMITER_CEILING
        val limited = LIMITER_CEILING + headroom * kotlin.math.tanh(excess / headroom)
        return if (sample >= 0.0) limited else -limited
    }

    private fun quantizeWithTpdf(sample: Double): Short {
        val dither = (nextUniform01() + nextUniform01() - 1.0) / 32768.0
        val scaled = ((sample + dither).coerceIn(-1.0, 1.0) * 32767.0).roundToInt()
        return scaled.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }

    private fun nextUniform01(): Double {
        var x = ditherSeed
        x = x xor (x ushr 12)
        x = x xor (x shl 25)
        x = x xor (x ushr 27)
        ditherSeed = x
        val positive = (x ushr 11) and 0x1FFFFFL
        return positive.toDouble() / 2097152.0
    }

    private fun processChannel(
        channel: Int,
        input: Double,
        preampLevel: Double,
        activeBands: BooleanArray,
        hasBassBoost: Boolean,
        useLoudness: Boolean,
    ): Double {
        var sample = input * preampLevel
        for (band in 0 until 10) {
            if (activeBands[band]) {
                sample = biquad(eqCoeffs[band], eqState[channel][band], sample)
            }
        }
        if (hasBassBoost) {
            sample = biquad(bassCoeffs, bassState[channel], sample)
        }
        if (useLoudness) {
            sample = biquad(loudnessLowCoeffs, loudnessLowState[channel], sample)
            sample = biquad(loudnessHighCoeffs, loudnessHighState[channel], sample)
        }
        return sample
    }

    private fun biquad(coefficients: DoubleArray, state: DoubleArray, input: Double): Double {
        val output = coefficients[0] * input + coefficients[1] * state[0] + coefficients[2] * state[1] -
            coefficients[3] * state[2] - coefficients[4] * state[3]
        state[1] = state[0]
        state[0] = input
        state[3] = state[2]
        state[2] = output
        return output
    }

    private fun updateCoefficients() {
        if (sampleRate == 0) return
        val currentConfig = config
        val volBucket = (systemVolumeFraction * 20f).roundToInt()
        if (cachedConfig == currentConfig && cachedVolumeBucket == volBucket) return
        cachedConfig = currentConfig
        cachedVolumeBucket = volBucket

        if (currentConfig.eqMode == "PARAMETRIC") {
            val bands = currentConfig.clampedPeqBands
            for (i in 0 until 10) {
                val band = bands[i]
                val freq = band.clampedFrequencyHz.toDouble()
                val gainDb = band.clampedGainDb.toDouble()
                val q = band.clampedQ.toDouble()
                when (band.filterType) {
                    "LOW_SHELF" -> updateLowShelf(eqCoeffs[i], freq, gainDb, q)
                    "HIGH_SHELF" -> updateHighShelf(eqCoeffs[i], freq, gainDb, q)
                    else -> updateParametricPeakingEq(eqCoeffs[i], freq, gainDb, q)
                }
            }
        } else {
            val gains = currentConfig.clampedGains
            for (i in 0 until 10) {
                val gainDb = gains[i].toDouble()
                val freq = EQ_BANDS[i].frequencyHz.toDouble()
                updateOrfanidisMatchedPeakingEq(eqCoeffs[i], freq, gainDb)
            }
        }

        val (cfCutoffHz, _) = currentConfig.effectiveCrossfeedParams()
        bs2bLpAlpha = (1.0 - exp(-2.0 * PI * cfCutoffHz.toDouble() / sampleRate)).coerceIn(0.01, 0.5)

        val bassGainDb = currentConfig.clampedBassBoost.toDouble() * 10.0
        updateLowShelf(bassCoeffs, 80.0, bassGainDb)

        // Fletcher-Munson equal-loudness scale: stronger at low listening volume, flat at high volume.
        val loudnessScale = if (currentConfig.loudnessContour) {
            val vol = systemVolumeFraction.toDouble()
            when {
                vol <= 0.35 -> 1.0
                vol >= 0.85 -> 0.0
                else -> (0.85 - vol) / 0.50
            }
        } else 0.0
        updateLowShelf(loudnessLowCoeffs, 65.0, 3.8 * loudnessScale)
        updateHighShelf(loudnessHighCoeffs, 9500.0, 2.4 * loudnessScale)
    }

    /**
     * Analog-matched 1-octave peaking filter avoiding high-frequency bandwidth cramping
     * near Nyquist (important for 8 kHz and 16 kHz bands at 44.1/48 kHz).
     */
    private fun updateOrfanidisMatchedPeakingEq(coeffs: DoubleArray, freq: Double, gainDb: Double) {
        if (abs(gainDb) < 0.05) {
            coeffs[0] = 1.0; coeffs[1] = 0.0; coeffs[2] = 0.0; coeffs[3] = 0.0; coeffs[4] = 0.0
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq.coerceIn(20.0, sampleRate * 0.45) / sampleRate
        val sinW0 = sin(w0).coerceAtLeast(1e-6)
        val cosW0 = cos(w0)
        // Exact octave prewarping prevents narrow bell compression above 8 kHz.
        val alpha = sinW0 * sinh((ln(2.0) / 2.0) * 1.0 * (w0 / sinW0))

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a

        coeffs[0] = b0 / a0
        coeffs[1] = b1 / a0
        coeffs[2] = b2 / a0
        coeffs[3] = a1 / a0
        coeffs[4] = a2 / a0
    }

    private fun updateParametricPeakingEq(coeffs: DoubleArray, freq: Double, gainDb: Double, q: Double) {
        if (abs(gainDb) < 0.05) {
            coeffs[0] = 1.0; coeffs[1] = 0.0; coeffs[2] = 0.0; coeffs[3] = 0.0; coeffs[4] = 0.0
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq.coerceIn(20.0, sampleRate * 0.45) / sampleRate
        val sinW0 = sin(w0).coerceAtLeast(1e-6)
        val cosW0 = cos(w0)
        val alpha = sinW0 / (2.0 * q.coerceIn(0.25, 12.0))

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a

        coeffs[0] = b0 / a0
        coeffs[1] = b1 / a0
        coeffs[2] = b2 / a0
        coeffs[3] = a1 / a0
        coeffs[4] = a2 / a0
    }

    // Lifts quiet dialogue/details (-45..-18 dBFS) with noise gate (-52 dBFS) and tames peaks > -9 dBFS.
    private fun computeNightModeGain(env: Double): Double {
        if (env <= 0.0025) return 1.0
        if (env < 0.125) {
            val gateBlend = ((env - 0.0025) / 0.0031).coerceIn(0.0, 1.0)
            val lift = (0.125 / env).pow(0.28).coerceAtMost(2.0)
            return 1.0 + (lift - 1.0) * gateBlend
        }
        if (env > 0.355) {
            return (env / 0.355).pow(-2.0 / 3.0).coerceIn(0.35, 1.0)
        }
        return 1.0
    }

    private fun updateLowShelf(coeffs: DoubleArray, freq: Double, gainDb: Double, q: Double = 0.7071) {
        if (abs(gainDb) < 0.05) {
            coeffs[0] = 1.0; coeffs[1] = 0.0; coeffs[2] = 0.0; coeffs[3] = 0.0; coeffs[4] = 0.0
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq.coerceIn(20.0, sampleRate * 0.45) / sampleRate
        val alpha = sin(w0) / (2.0 * q.coerceIn(0.25, 4.0))
        val cosW0 = cos(w0)
        val sqrtA = sqrt(a)

        val b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + 2.0 * sqrtA * alpha)
        val b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - 2.0 * sqrtA * alpha)
        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + 2.0 * sqrtA * alpha
        val a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
        val a2 = (a + 1.0) + (a - 1.0) * cosW0 - 2.0 * sqrtA * alpha

        coeffs[0] = b0 / a0
        coeffs[1] = b1 / a0
        coeffs[2] = b2 / a0
        coeffs[3] = a1 / a0
        coeffs[4] = a2 / a0
    }

    private fun updateHighShelf(coeffs: DoubleArray, freq: Double, gainDb: Double, q: Double = 0.7071) {
        if (abs(gainDb) < 0.05) {
            coeffs[0] = 1.0; coeffs[1] = 0.0; coeffs[2] = 0.0; coeffs[3] = 0.0; coeffs[4] = 0.0
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq.coerceIn(20.0, sampleRate * 0.45) / sampleRate
        val alpha = sin(w0) / (2.0 * q.coerceIn(0.25, 4.0))
        val cosW0 = cos(w0)
        val sqrtA = sqrt(a)

        val b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + 2.0 * sqrtA * alpha)
        val b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - 2.0 * sqrtA * alpha)
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + 2.0 * sqrtA * alpha
        val a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val a2 = (a + 1.0) - (a - 1.0) * cosW0 - 2.0 * sqrtA * alpha

        coeffs[0] = b0 / a0
        coeffs[1] = b1 / a0
        coeffs[2] = b2 / a0
        coeffs[3] = a1 / a0
        coeffs[4] = a2 / a0
    }

    companion object {
        private const val LIMITER_CEILING = 0.912 // ~ -0.8 dBFS
    }
}

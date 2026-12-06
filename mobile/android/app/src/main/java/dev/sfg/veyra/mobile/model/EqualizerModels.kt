/*
 * Copyright (C) 2026 SFG545
 *
 * This file is part of Veyra Music.
 *
 * Veyra Music es un fork de Orchard (https://github.com/SFG5453/Orchard),
 * mantenido únicamente para consumo personal y sin afiliación con el
 * proyecto original.
 *
 * Veyra Music is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Affero General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option) any
 * later version.
 *
 * Veyra Music is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR
 * A PARTICULAR PURPOSE. See the GNU Affero General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with Veyra Music. If not, see <https://www.gnu.org/licenses/>.
 */

package dev.sfg.veyra.mobile.model

import kotlin.math.max
import kotlin.math.min

/** Frequency band definition for the 10-band equalizer. */
data class EqualizerBand(
    val index: Int,
    val frequencyHz: Int,
    val label: String,
)

/** Frecuencias centrales estándar de 10 octavas ISO equivalentes a Veyra Music de escritorio. */
val EQ_BANDS: List<EqualizerBand> = listOf(
    EqualizerBand(0, 31, "31"),
    EqualizerBand(1, 62, "62"),
    EqualizerBand(2, 125, "125"),
    EqualizerBand(3, 250, "250"),
    EqualizerBand(4, 500, "500"),
    EqualizerBand(5, 1000, "1k"),
    EqualizerBand(6, 2000, "2k"),
    EqualizerBand(7, 4000, "4k"),
    EqualizerBand(8, 8000, "8k"),
    EqualizerBand(9, 16000, "16k"),
)

/** Equalizer preset with 10 band gains in dB (-12 dB to +12 dB). */
data class EqualizerPreset(
    val id: String,
    val label: String,
    val gains: List<Float>,
)

val EQ_PRESETS: List<EqualizerPreset> = listOf(
    EqualizerPreset("flat", "Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    EqualizerPreset("bass_boost", "Bass Boost", listOf(6f, 5f, 4f, 2f, 0f, -1f, -1f, 0f, 1f, 2f)),
    EqualizerPreset("electronic", "Electronic", listOf(5f, 4f, 1f, 0f, -2f, 1f, 2f, 3f, 4f, 4f)),
    EqualizerPreset("rock", "Rock", listOf(4f, 3f, 2f, 0f, -1f, 1f, 3f, 4f, 4f, 3f)),
    EqualizerPreset("vocal", "Vocal", listOf(-3f, -2f, -1f, 0f, 2f, 4f, 5f, 3f, 1f, 0f)),
    EqualizerPreset("acoustic", "Acoustic", listOf(2f, 2f, 1f, 0f, 2f, 3f, 3f, 2f, 2f, 1f)),
    EqualizerPreset("bright", "Bright", listOf(-2f, -1f, 0f, 0f, 1f, 2f, 3f, 4f, 5f, 5f)),
    EqualizerPreset("hiphop", "Hip-Hop", listOf(5f, 4f, 2f, 1f, -1f, -1f, 1f, 2f, 3f, 3f)),
    EqualizerPreset("pop", "Pop", listOf(-1f, 1f, 3f, 4f, 3f, 1f, -1f, 1f, 3f, 4f)),
    EqualizerPreset("classical", "Classical", listOf(4f, 3f, 2f, 1f, -1f, -1f, 0f, 2f, 3f, 4f)),
    EqualizerPreset("rnb", "R&B", listOf(5f, 6f, 3f, 1f, -1f, 0f, 2f, 2f, 3f, 4f)),
)

/** Perfil acústico según el dispositivo de salida o preferencia del oyente. */
enum class AudioOutputProfile {
    AUTO,
    HEADPHONES,
    SPEAKERS,
    PURE,
}

/** Single parametric EQ band with configurable filter type, frequency, gain and Q. */
data class PeqBand(
    val filterType: String = "PEAKING",
    val frequencyHz: Float,
    val gainDb: Float = 0f,
    val q: Float = 1.0f,
) {
    val clampedFrequencyHz: Float get() = frequencyHz.coerceIn(20f, 20_000f)
    val clampedGainDb: Float get() = gainDb.coerceIn(EqualizerConfig.MIN_GAIN_DB, EqualizerConfig.MAX_GAIN_DB)
    val clampedQ: Float get() = q.coerceIn(0.25f, 12.0f)
}

fun defaultPeqBands(): List<PeqBand> = EQ_BANDS.map { band ->
    PeqBand(filterType = "PEAKING", frequencyHz = band.frequencyHz.toFloat(), gainDb = 0f, q = 1.0f)
}

/** Complete configuration for the 10-band equalizer and Veyra Pro DSP. */
data class EqualizerConfig(
    val enabled: Boolean = false,
    val presetId: String = "flat",
    val gains: List<Float> = List(10) { 0f },
    val eqMode: String = "GRAPHIC",
    val peqBands: List<PeqBand> = defaultPeqBands(),
    val preampDb: Float = 0f,
    val bassBoost: Float = 0f,
    val limiterEnabled: Boolean = true,
    val crossfeedEnabled: Boolean = false,
    val crossfeedPreset: String = "BS2B",
    val crossfeedCutoffHz: Float = 700f,
    val crossfeedLevel: Float = 0.24f,
    val spatialEnabled: Boolean = false,
    val spatialWidth: Float = 0.45f,
    val outputProfile: AudioOutputProfile = AudioOutputProfile.AUTO,
    val autoHeadroom: Boolean = true,
    val loudnessContour: Boolean = false,
    val adaptiveHardwareTuning: Boolean = true,
    val balance: Float = 0f,
    val monoFold: Boolean = false,
    val subBassExciter: Float = 0f,
    val autoEqModelMatch: Boolean = true,
    val headphoneProfileId: String = "",
    val headphoneCurveStyle: String = "HARMAN",
    val tubeWarmth: Float = 0f,
    val firImpulseId: String = "off",
    val customFirName: String = "",
    val dynamicClarity: Float = 0f,
    val replayGainEnabled: Boolean = false,
    val nightModeEnabled: Boolean = false,
) {
    /** Clamped band gains within -12 dB to +12 dB. */
    val clampedGains: List<Float>
        get() = (0 until 10).map { index ->
            val gain = gains.getOrNull(index) ?: 0f
            max(-12f, min(12f, gain))
        }

    /** Clamped preamp gain within -12 dB to +6 dB. */
    val clampedPreampDb: Float
        get() = max(-12f, min(6f, preampDb))

    /** Clamped bass boost between 0.0 (off) and 1.0 (max). */
    val clampedBassBoost: Float
        get() = max(0f, min(1f, bassBoost))

    /** Clamped 3D spatial width between 0.0 and 1.0. */
    val clampedSpatialWidth: Float
        get() = max(0f, min(1f, spatialWidth))

    /** Clamped stereo balance between -1.0 (left) and +1.0 (right). */
    val clampedBalance: Float
        get() = max(-1f, min(1f, balance))

    /** Clamped sub-bass harmonic exciter amount between 0.0 and 1.0. */
    val clampedSubBassExciter: Float
        get() = max(0f, min(1f, subBassExciter))

    /** Clamped asymmetric tube warmth amount between 0.0 and 1.0. */
    val clampedTubeWarmth: Float
        get() = max(0f, min(1f, tubeWarmth))

    /** Clamped dynamic transient clarity amount between 0.0 and 1.0. */
    val clampedDynamicClarity: Float
        get() = max(0f, min(1f, dynamicClarity))

    /** Clamped crossfeed low-pass cutoff (500–900 Hz). */
    val clampedCrossfeedCutoffHz: Float
        get() = crossfeedCutoffHz.coerceIn(500f, 900f)

    /** Clamped crossfeed inter-channel bleed level (0.05–0.45). */
    val clampedCrossfeedLevel: Float
        get() = crossfeedLevel.coerceIn(0.05f, 0.45f)

    /** Resolved (cutoffHz, feedLevel) for active Crossfeed Pro preset. */
    fun effectiveCrossfeedParams(): Pair<Float, Float> = when (crossfeedPreset) {
        "CHU_MOY" -> 700f to 0.30f
        "MEIER" -> 650f to 0.20f
        "CUSTOM" -> clampedCrossfeedCutoffHz to clampedCrossfeedLevel
        else -> 700f to 0.24f
    }

    /** Normalized 10-band PEQ list. */
    val clampedPeqBands: List<PeqBand>
        get() = (0 until 10).map { i ->
            peqBands.getOrNull(i) ?: PeqBand("PEAKING", EQ_BANDS[i].frequencyHz.toFloat(), 0f, 1.0f)
        }

    companion object {
        const val MIN_GAIN_DB = -12f
        const val MAX_GAIN_DB = 12f
        const val MIN_PREAMP_DB = -12f
        const val MAX_PREAMP_DB = 6f
    }
}

/*
 * Copyright (C) 2026 SFG545 / AKASHI DEV
 *
 * This file is part of Veyra Music.
 *
 * Veyra Music is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Affero General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option) any
 * later version.
 */

package dev.sfg.veyra.mobile.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Paired 128-tap stereo FIR impulse response kernels (unity-normalized). */
data class FirImpulsePair(
    val id: String,
    val left: DoubleArray,
    val right: DoubleArray,
)

/**
 * Curated JamesDSP-inspired 128-tap FIR convolution kernels for linear phase clarity,
 * high-frequency smoothness, transient focus, mastering stage depth, and stereo micro-ambience.
 */
object FirImpulseKernels {
    const val TAP_COUNT = 128
    const val TAP_MASK = TAP_COUNT - 1
    const val MAX_TAP_COUNT = 512
    const val MAX_TAP_MASK = MAX_TAP_COUNT - 1

    val FIR_PRESETS: List<Pair<String, String>> = listOf(
        "off" to "Off",
        "studio_clarity" to "Claridad Fase",
        "mastering_stage" to "Mastering Pro",
        "velvet_stage" to "Terciopelo",
        "punch_transient" to "Impacto",
        "concert_air" to "Aire Acústico",
    )

    @Volatile
    private var customKernel: FirImpulsePair? = null

    fun setCustomImpulse(pair: FirImpulsePair?) {
        customKernel = pair
    }

    fun hasCustomImpulse(): Boolean = customKernel != null

    private val studioClarity: FirImpulsePair by lazy { buildStudioClarity() }
    private val masteringStage: FirImpulsePair by lazy { buildMasteringStage() }
    private val velvetStage: FirImpulsePair by lazy { buildVelvetStage() }
    private val punchTransient: FirImpulsePair by lazy { buildPunchTransient() }
    private val concertAir: FirImpulsePair by lazy { buildConcertAir() }

    fun resolve(id: String): FirImpulsePair? = when (id) {
        "studio_clarity" -> studioClarity
        "mastering_stage" -> masteringStage
        "velvet_stage" -> velvetStage
        "punch_transient" -> punchTransient
        "concert_air" -> concertAir
        "custom" -> customKernel
        else -> null
    }

    /** Symmetric linear-phase windowed-sinc presence & transient alignment kernel. */
    private fun buildStudioClarity(): FirImpulsePair {
        val k = DoubleArray(TAP_COUNT)
        val center = (TAP_COUNT - 1) / 2.0
        val fc = 0.44
        for (i in 0 until TAP_COUNT) {
            val n = i - center
            val sinc = if (kotlin.math.abs(n) < 1e-6) 2.0 * fc else sin(2.0 * PI * fc * n) / (PI * n)
            val hann = 0.5 - 0.5 * cos(2.0 * PI * i / (TAP_COUNT - 1))
            k[i] = sinc * hann
        }
        k[TAP_COUNT / 2] += 0.28
        normalizeUnity(k)
        return FirImpulsePair("studio_clarity", k, k)
    }

    /** 128-tap Blackman-Harris wideband linear-phase mastering kernel with subtle stereo micro-depth. */
    private fun buildMasteringStage(): FirImpulsePair {
        val kL = DoubleArray(TAP_COUNT)
        val kR = DoubleArray(TAP_COUNT)
        val center = (TAP_COUNT - 1) / 2.0
        val fc = 0.46
        val nMax = (TAP_COUNT - 1).toDouble()
        for (i in 0 until TAP_COUNT) {
            val n = i - center
            val sinc = if (kotlin.math.abs(n) < 1e-6) 2.0 * fc else sin(2.0 * PI * fc * n) / (PI * n)
            // 4-term Blackman-Harris window for ultra-low sidelobe ripple
            val p = 2.0 * PI * i / nMax
            val bh = 0.35875 - 0.48829 * cos(p) + 0.14128 * cos(2.0 * p) - 0.01168 * cos(3.0 * p)
            val base = sinc * bh
            kL[i] = base
            kR[i] = base
        }
        kL[TAP_COUNT / 2] += 0.32
        kR[TAP_COUNT / 2] += 0.32
        val depthTaps = intArrayOf(76, 88, 102, 116)
        for ((idx, tap) in depthTaps.withIndex()) {
            val amp = 0.014 * (1.0 - idx * 0.15)
            kL[tap] += if (idx % 2 == 0) amp else -amp * 0.7
            kR[tap - 1] += if (idx % 2 == 0) -amp * 0.7 else amp
        }
        normalizeUnity(kL)
        normalizeUnity(kR)
        return FirImpulsePair("mastering_stage", kL, kR)
    }

    /** Blackman-windowed analog silkiness taming sibilant compressed streams. */
    private fun buildVelvetStage(): FirImpulsePair {
        val k = DoubleArray(TAP_COUNT)
        val center = (TAP_COUNT - 1) / 2.0
        val fc = 0.36
        for (i in 0 until TAP_COUNT) {
            val n = i - center
            val sinc = if (kotlin.math.abs(n) < 1e-6) 2.0 * fc else sin(2.0 * PI * fc * n) / (PI * n)
            val w = 0.42 - 0.5 * cos(2.0 * PI * i / (TAP_COUNT - 1)) +
                0.08 * cos(4.0 * PI * i / (TAP_COUNT - 1))
            k[i] = sinc * w
        }
        k[TAP_COUNT / 2] += 0.14
        normalizeUnity(k)
        return FirImpulsePair("velvet_stage", k, k)
    }

    /** Minimum-phase low-mid transient focus impulse. */
    private fun buildPunchTransient(): FirImpulsePair {
        val k = DoubleArray(TAP_COUNT)
        k[0] = 0.88
        k[1] = 0.14
        k[2] = 0.05
        k[3] = -0.04
        k[4] = -0.03
        k[5] = -0.02
        for (i in 6 until 28) {
            k[i] = 0.012 * cos((i - 6) * 0.42) * (1.0 - (i - 6) / 22.0)
        }
        normalizeUnity(k)
        return FirImpulsePair("punch_transient", k, k)
    }

    /** Acoustic air impulse with subtle L/R decorrelated micro-reflections across taps 24..112. */
    private fun buildConcertAir(): FirImpulsePair {
        val kL = DoubleArray(TAP_COUNT)
        val kR = DoubleArray(TAP_COUNT)
        kL[0] = 0.90
        kR[0] = 0.90
        kL[1] = 0.04
        kR[1] = 0.04
        val reflTaps = intArrayOf(24, 36, 48, 62, 76, 92, 104, 112)
        for ((idx, tap) in reflTaps.withIndex()) {
            val amp = 0.024 * (1.0 - idx * 0.10)
            kL[tap] = if (idx % 2 == 0) amp else -amp * 0.75
            kR[tap - 1] = if (idx % 2 == 0) -amp * 0.75 else amp
        }
        normalizeUnity(kL)
        normalizeUnity(kR)
        return FirImpulsePair("concert_air", kL, kR)
    }

    private fun normalizeUnity(kernel: DoubleArray) {
        var sum = 0.0
        for (v in kernel) sum += v
        if (kotlin.math.abs(sum) > 1e-6) {
            for (i in kernel.indices) kernel[i] /= sum
        }
    }
}

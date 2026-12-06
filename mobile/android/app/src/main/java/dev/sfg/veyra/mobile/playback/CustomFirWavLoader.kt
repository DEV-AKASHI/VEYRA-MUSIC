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

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure Kotlin RIFF/WAVE (.wav / .irs) impulse response parser and local persistence helper.
 * Supports 16/24/32-bit PCM and 32-bit IEEE Float mono/stereo impulses up to 512 taps.
 */
object CustomFirWavLoader {
    private const val STORAGE_FILE = "veyra_custom_fir.json"
    private const val MAX_BYTES = 2 * 1024 * 1024

    data class ImportedImpulse(
        val name: String,
        val pair: FirImpulsePair,
    )

    fun parseWavBytes(bytes: ByteArray, maxTaps: Int = FirImpulseKernels.MAX_TAP_COUNT): FirImpulsePair? {
        if (bytes.size < 44) return null
        if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'I'.code.toByte() ||
            bytes[2] != 'F'.code.toByte() || bytes[3] != 'F'.code.toByte()
        ) return null
        if (bytes[8] != 'W'.code.toByte() || bytes[9] != 'A'.code.toByte() ||
            bytes[10] != 'V'.code.toByte() || bytes[11] != 'E'.code.toByte()
        ) return null

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var audioFormat = 0
        var channels = 0
        var bitsPerSample = 0
        var dataOffset = -1
        var dataSize = 0

        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(pos + 4)
            if (chunkSize < 0) return null
            val payloadStart = pos + 8
            if (payloadStart > bytes.size) break
            val safeSize = min(chunkSize, bytes.size - payloadStart)
            when (chunkId) {
                "fmt " -> if (safeSize >= 16) {
                    audioFormat = buf.getShort(payloadStart).toInt() and 0xFFFF
                    channels = buf.getShort(payloadStart + 2).toInt() and 0xFFFF
                    bitsPerSample = buf.getShort(payloadStart + 14).toInt() and 0xFFFF
                    // WAVE_FORMAT_EXTENSIBLE: inspect SubFormat GUID first two bytes.
                    if (audioFormat == 0xFFFE && safeSize >= 26) {
                        audioFormat = buf.getShort(payloadStart + 24).toInt() and 0xFFFF
                    }
                }
                "data" -> {
                    dataOffset = payloadStart
                    dataSize = safeSize
                }
            }
            pos = payloadStart + chunkSize + (chunkSize and 1)
        }

        if (dataOffset < 0 || dataSize <= 0 || channels !in 1..2) return null
        if (audioFormat != 1 && audioFormat != 3) return null
        val bytesPerSample = bitsPerSample / 8
        if (bytesPerSample !in setOf(2, 3, 4)) return null

        val frameSize = bytesPerSample * channels
        val totalFrames = dataSize / frameSize
        if (totalFrames <= 0) return null

        val targetTaps = min(totalFrames, maxTaps.coerceIn(16, FirImpulseKernels.MAX_TAP_COUNT))
        val left = DoubleArray(targetTaps)
        val right = DoubleArray(targetTaps)

        for (frame in 0 until targetTaps) {
            val base = dataOffset + frame * frameSize
            val sL = readSample(bytes, buf, base, audioFormat, bitsPerSample)
            val sR = if (channels == 2) {
                readSample(bytes, buf, base + bytesPerSample, audioFormat, bitsPerSample)
            } else sL
            left[frame] = sL
            right[frame] = sR
        }

        normalizeEnergy(left)
        normalizeEnergy(right)
        return FirImpulsePair("custom", left, right)
    }

    fun importFromUri(context: Context, uri: Uri): ImportedImpulse? {
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = stream.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_BYTES) break
                    out.write(chunk, 0, read)
                }
                out.toByteArray()
            } ?: return null

            val pair = parseWavBytes(bytes) ?: return null
            val displayName = resolveDisplayName(context, uri)
            persistCustomImpulse(context, displayName, pair)
            FirImpulseKernels.setCustomImpulse(pair)
            ImportedImpulse(displayName, pair)
        }.getOrNull()
    }

    fun loadPersisted(context: Context): String? {
        return runCatching {
            val file = File(context.filesDir, STORAGE_FILE)
            if (!file.exists()) return null
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val name = obj.optString("name", "Custom IR")
            val lArr = obj.optJSONArray("left") ?: return null
            val rArr = obj.optJSONArray("right") ?: return null
            if (lArr.length() <= 0 || lArr.length() != rArr.length()) return null
            val count = min(lArr.length(), FirImpulseKernels.MAX_TAP_COUNT)
            val left = DoubleArray(count) { i -> lArr.optDouble(i, 0.0) }
            val right = DoubleArray(count) { i -> rArr.optDouble(i, 0.0) }
            FirImpulseKernels.setCustomImpulse(FirImpulsePair("custom", left, right))
            name
        }.getOrNull()
    }

    private fun persistCustomImpulse(context: Context, name: String, pair: FirImpulsePair) {
        val obj = JSONObject()
            .put("name", name)
            .put("left", JSONArray().apply { pair.left.forEach { put(it) } })
            .put("right", JSONArray().apply { pair.right.forEach { put(it) } })
        File(context.filesDir, STORAGE_FILE).writeText(obj.toString(), Charsets.UTF_8)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = c.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "Custom IR" } ?: "Custom IR"
    }

    private fun readSample(bytes: ByteArray, buf: ByteBuffer, offset: Int, format: Int, bits: Int): Double {
        return when {
            format == 3 && bits == 32 -> buf.getFloat(offset).toDouble().coerceIn(-1.0, 1.0)
            format == 1 && bits == 16 -> buf.getShort(offset).toDouble() / 32768.0
            format == 1 && bits == 24 -> {
                val b0 = bytes[offset].toInt() and 0xFF
                val b1 = bytes[offset + 1].toInt() and 0xFF
                val b2 = bytes[offset + 2].toInt()
                val raw = (b2 shl 16) or (b1 shl 8) or b0
                raw.toDouble() / 8388608.0
            }
            format == 1 && bits == 32 -> buf.getInt(offset).toDouble() / 2147483648.0
            else -> 0.0
        }
    }

    // Unity-energy normalization prevents sudden loudness jumps or clipping on imported IRs.
    private fun normalizeEnergy(kernel: DoubleArray) {
        var energy = 0.0
        var sum = 0.0
        for (v in kernel) {
            energy += v * v
            sum += v
        }
        val norm = max(sqrt(energy), abs(sum))
        if (norm > 1e-6) {
            for (i in kernel.indices) kernel[i] /= norm
        } else if (kernel.isNotEmpty()) {
            kernel[0] = 1.0
        }
    }
}

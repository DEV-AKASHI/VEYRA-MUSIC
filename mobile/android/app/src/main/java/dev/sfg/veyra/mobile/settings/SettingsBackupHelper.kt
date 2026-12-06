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

package dev.sfg.veyra.mobile.settings

import android.content.Context
import android.net.Uri
import dev.sfg.veyra.mobile.model.AudioQuality
import dev.sfg.veyra.mobile.model.AudioOutputProfile
import dev.sfg.veyra.mobile.model.EqualizerConfig
import dev.sfg.veyra.mobile.model.MobilePlayerMode
import dev.sfg.veyra.mobile.model.OrchardSettings
import org.json.JSONArray
import org.json.JSONObject

/**
 * Exports and restores user preferences and EQ presets as a portable JSON file.
 */
object SettingsBackupHelper {
    fun exportToUri(context: Context, uri: Uri, settings: OrchardSettings): Boolean {
        return runCatching {
            val eq = settings.equalizerConfig
            val root = JSONObject()
                .put("version", 1)
                .put("playerMode", settings.playerMode.name)
                .put("auraSyncEnabled", settings.auraSyncEnabled)
                .put("animatedArtwork", settings.animatedArtwork)
                .put("animatedBackground", settings.animatedBackground)
                .put("frostedGlass", settings.frostedGlass)
                .put("audioQuality", settings.audioQuality.name)
                .put("crossfadeEnabled", settings.crossfadeEnabled)
                .put("crossfadeSeconds", settings.crossfadeSeconds)
                .put("smartCrossfade", settings.smartCrossfade)
                .put("volumeNormalizationEnabled", settings.volumeNormalizationEnabled)
                .put("autoplayEnabled", settings.autoplayEnabled)
                .put("autoEqByOutputEnabled", settings.autoEqByOutputEnabled)
                .put("doubleTapSeekEnabled", settings.doubleTapSeekEnabled)
                .put(
                    "equalizer",
                    JSONObject()
                        .put("enabled", eq.enabled)
                        .put("presetId", eq.presetId)
                        .put("preampDb", eq.preampDb.toDouble())
                        .put("bassBoost", eq.bassBoost.toDouble())
                        .put("limiterEnabled", eq.limiterEnabled)
                        .put("crossfeedEnabled", eq.crossfeedEnabled)
                        .put("spatialEnabled", eq.spatialEnabled)
                        .put("spatialWidth", eq.spatialWidth.toDouble())
                        .put("outputProfile", eq.outputProfile.name)
                        .put("autoHeadroom", eq.autoHeadroom)
                        .put("loudnessContour", eq.loudnessContour)
                        .put("adaptiveHardwareTuning", eq.adaptiveHardwareTuning)
                        .put("balance", eq.balance.toDouble())
                        .put("monoFold", eq.monoFold)
                        .put("subBassExciter", eq.subBassExciter.toDouble())
                        .put("autoEqModelMatch", eq.autoEqModelMatch)
                        .put("headphoneProfileId", eq.headphoneProfileId)
                        .put("headphoneCurveStyle", eq.headphoneCurveStyle)
                        .put("tubeWarmth", eq.tubeWarmth.toDouble())
                        .put("firImpulseId", eq.firImpulseId)
                        .put("customFirName", eq.customFirName)
                        .put("dynamicClarity", eq.dynamicClarity.toDouble())
                        .put("eqMode", eq.eqMode)
                        .put("crossfeedPreset", eq.crossfeedPreset)
                        .put("crossfeedCutoffHz", eq.crossfeedCutoffHz.toDouble())
                        .put("crossfeedLevel", eq.crossfeedLevel.toDouble())
                        .put("replayGainEnabled", eq.replayGainEnabled)
                        .put("nightModeEnabled", eq.nightModeEnabled)
                        .put("gains", JSONArray(eq.gains)),
                )
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(root.toString(2).toByteArray(Charsets.UTF_8))
            }
            true
        }.getOrDefault(false)
    }

    fun importFromUri(context: Context, uri: Uri, current: OrchardSettings): OrchardSettings? {
        return runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: return null
            val root = JSONObject(raw)
            val eqObj = root.optJSONObject("equalizer")
            val gainsArr = eqObj?.optJSONArray("gains")
            val gains = if (gainsArr != null && gainsArr.length() == 10) {
                List(10) { i -> gainsArr.optDouble(i, 0.0).toFloat() }
            } else {
                current.equalizerConfig.gains
            }
            val eq = EqualizerConfig(
                enabled = eqObj?.optBoolean("enabled", current.equalizerConfig.enabled) ?: current.equalizerConfig.enabled,
                presetId = eqObj?.optString("presetId", current.equalizerConfig.presetId) ?: current.equalizerConfig.presetId,
                gains = gains,
                preampDb = eqObj?.optDouble("preampDb", current.equalizerConfig.preampDb.toDouble())?.toFloat()
                    ?: current.equalizerConfig.preampDb,
                bassBoost = eqObj?.optDouble("bassBoost", current.equalizerConfig.bassBoost.toDouble())?.toFloat()
                    ?: current.equalizerConfig.bassBoost,
                limiterEnabled = eqObj?.optBoolean("limiterEnabled", current.equalizerConfig.limiterEnabled)
                    ?: current.equalizerConfig.limiterEnabled,
                crossfeedEnabled = eqObj?.optBoolean("crossfeedEnabled", current.equalizerConfig.crossfeedEnabled)
                    ?: current.equalizerConfig.crossfeedEnabled,
                spatialEnabled = eqObj?.optBoolean("spatialEnabled", current.equalizerConfig.spatialEnabled)
                    ?: current.equalizerConfig.spatialEnabled,
                spatialWidth = eqObj?.optDouble("spatialWidth", current.equalizerConfig.spatialWidth.toDouble())?.toFloat()
                    ?: current.equalizerConfig.spatialWidth,
                outputProfile = runCatching {
                    AudioOutputProfile.valueOf(eqObj?.optString("outputProfile", current.equalizerConfig.outputProfile.name).orEmpty())
                }.getOrDefault(current.equalizerConfig.outputProfile),
                autoHeadroom = eqObj?.optBoolean("autoHeadroom", current.equalizerConfig.autoHeadroom)
                    ?: current.equalizerConfig.autoHeadroom,
                loudnessContour = eqObj?.optBoolean("loudnessContour", current.equalizerConfig.loudnessContour)
                    ?: current.equalizerConfig.loudnessContour,
                adaptiveHardwareTuning = eqObj?.optBoolean(
                    "adaptiveHardwareTuning",
                    current.equalizerConfig.adaptiveHardwareTuning,
                ) ?: current.equalizerConfig.adaptiveHardwareTuning,
                balance = eqObj?.optDouble("balance", current.equalizerConfig.balance.toDouble())?.toFloat()
                    ?: current.equalizerConfig.balance,
                monoFold = eqObj?.optBoolean("monoFold", current.equalizerConfig.monoFold)
                    ?: current.equalizerConfig.monoFold,
                subBassExciter = eqObj?.optDouble("subBassExciter", current.equalizerConfig.subBassExciter.toDouble())?.toFloat()
                    ?: current.equalizerConfig.subBassExciter,
                autoEqModelMatch = eqObj?.optBoolean("autoEqModelMatch", current.equalizerConfig.autoEqModelMatch)
                    ?: current.equalizerConfig.autoEqModelMatch,
                headphoneProfileId = eqObj?.optString("headphoneProfileId", current.equalizerConfig.headphoneProfileId)
                    ?: current.equalizerConfig.headphoneProfileId,
                headphoneCurveStyle = eqObj?.optString("headphoneCurveStyle", current.equalizerConfig.headphoneCurveStyle)
                    ?: current.equalizerConfig.headphoneCurveStyle,
                tubeWarmth = eqObj?.optDouble("tubeWarmth", current.equalizerConfig.tubeWarmth.toDouble())?.toFloat()
                    ?: current.equalizerConfig.tubeWarmth,
                firImpulseId = eqObj?.optString("firImpulseId", current.equalizerConfig.firImpulseId)
                    ?: current.equalizerConfig.firImpulseId,
                customFirName = eqObj?.optString("customFirName", current.equalizerConfig.customFirName)
                    ?: current.equalizerConfig.customFirName,
                dynamicClarity = eqObj?.optDouble("dynamicClarity", current.equalizerConfig.dynamicClarity.toDouble())?.toFloat()
                    ?: current.equalizerConfig.dynamicClarity,
                eqMode = eqObj?.optString("eqMode", current.equalizerConfig.eqMode)
                    ?: current.equalizerConfig.eqMode,
                crossfeedPreset = eqObj?.optString("crossfeedPreset", current.equalizerConfig.crossfeedPreset)
                    ?: current.equalizerConfig.crossfeedPreset,
                crossfeedCutoffHz = eqObj?.optDouble("crossfeedCutoffHz", current.equalizerConfig.crossfeedCutoffHz.toDouble())?.toFloat()
                    ?: current.equalizerConfig.crossfeedCutoffHz,
                crossfeedLevel = eqObj?.optDouble("crossfeedLevel", current.equalizerConfig.crossfeedLevel.toDouble())?.toFloat()
                    ?: current.equalizerConfig.crossfeedLevel,
                replayGainEnabled = eqObj?.optBoolean("replayGainEnabled", current.equalizerConfig.replayGainEnabled)
                    ?: current.equalizerConfig.replayGainEnabled,
                nightModeEnabled = eqObj?.optBoolean("nightModeEnabled", current.equalizerConfig.nightModeEnabled)
                    ?: current.equalizerConfig.nightModeEnabled,
            )
            current.copy(
                playerMode = runCatching {
                    MobilePlayerMode.valueOf(root.optString("playerMode", current.playerMode.name))
                }.getOrDefault(current.playerMode),
                auraSyncEnabled = root.optBoolean("auraSyncEnabled", current.auraSyncEnabled),
                animatedArtwork = root.optBoolean("animatedArtwork", current.animatedArtwork),
                animatedBackground = root.optBoolean("animatedBackground", current.animatedBackground),
                frostedGlass = root.optBoolean("frostedGlass", current.frostedGlass),
                audioQuality = runCatching {
                    AudioQuality.valueOf(root.optString("audioQuality", current.audioQuality.name))
                }.getOrDefault(current.audioQuality),
                crossfadeEnabled = root.optBoolean("crossfadeEnabled", current.crossfadeEnabled),
                crossfadeSeconds = root.optInt("crossfadeSeconds", current.crossfadeSeconds),
                smartCrossfade = root.optBoolean("smartCrossfade", current.smartCrossfade),
                volumeNormalizationEnabled = root.optBoolean("volumeNormalizationEnabled", current.volumeNormalizationEnabled),
                autoplayEnabled = root.optBoolean("autoplayEnabled", current.autoplayEnabled),
                autoEqByOutputEnabled = root.optBoolean("autoEqByOutputEnabled", current.autoEqByOutputEnabled),
                doubleTapSeekEnabled = root.optBoolean("doubleTapSeekEnabled", current.doubleTapSeekEnabled),
                equalizerConfig = eq,
            )
        }.getOrNull()
    }
}

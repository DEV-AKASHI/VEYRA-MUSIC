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

package dev.sfg.veyra.mobile.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.sfg.veyra.mobile.model.AudioQuality
import dev.sfg.veyra.mobile.model.AudioOutputProfile
import dev.sfg.veyra.mobile.model.EqualizerConfig
import dev.sfg.veyra.mobile.model.OrchardSettings
import dev.sfg.veyra.mobile.model.BuiltInHomeSection
import dev.sfg.veyra.mobile.model.HomeSectionConfig
import dev.sfg.veyra.mobile.model.MobilePlayerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray

private val Context.orchardDataStore: DataStore<Preferences> by preferencesDataStore(name = "orchard_settings")

/** Transactional settings and bounded search history backed by DataStore. */
class SettingsRepository(context: Context, private val scope: CoroutineScope) {
    private val store = context.applicationContext.orchardDataStore
    val settings: StateFlow<OrchardSettings> = store.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { values ->
            OrchardSettings(
                animatedArtwork = values[ANIMATED_ARTWORK] ?: true,
                downloadAnimatedArtwork = values[DOWNLOAD_ANIMATED_ARTWORK] ?: false,
                autoDownloadOnPlay = values[AUTO_DOWNLOAD_ON_PLAY] ?: false,
                audioQuality = runCatching { AudioQuality.valueOf(values[AUDIO_QUALITY].orEmpty()) }
                    .getOrDefault(AudioQuality.HIGH),
                useSystemColors = values[SYSTEM_COLORS] ?: false,
                animatedBackground = values[ANIMATED_BACKGROUND] ?: false,
                frostedGlass = values[FROSTED_GLASS] ?: false,
                auraSyncEnabled = values[AURA_SYNC_ENABLED] ?: false,
                crossfadeEnabled = values[CROSSFADE_ENABLED] ?: false,
                crossfadeSeconds = values[CROSSFADE_SECONDS] ?: OrchardSettings.DEFAULT_CROSSFADE_SECONDS,
                smartCrossfade = values[SMART_CROSSFADE] ?: false,
                bestMixSupabaseSync = values[BEST_MIX_SUPABASE_SYNC] ?: false,
                cacheSizeMb = values[CACHE_SIZE_MB] ?: OrchardSettings.DEFAULT_CACHE_SIZE_MB,
                onboardingCompleted = values[ONBOARDING_COMPLETED] ?: false,
                discordPresenceEnabled = values[DISCORD_PRESENCE_ENABLED] ?: true,
                discordAnimatedArtwork = values[DISCORD_ANIMATED_ARTWORK] ?: true,
                showBitrate = values[SHOW_BITRATE] ?: false,
                spotifySpdc = values[SPOTIFY_SPDC] ?: "",
                fanartApiKey = values[FANART_API_KEY] ?: "",
                spotifyCanvasEnabled = values[SPOTIFY_CANVAS_ENABLED] ?: true,
                volumeNormalizationEnabled = values[VOLUME_NORMALIZATION_ENABLED] ?: false,
                autoplayEnabled = values[AUTOPLAY_ENABLED] ?: true,
                equalizerConfig = EqualizerConfig(
                    enabled = values[EQUALIZER_ENABLED] ?: false,
                    presetId = values[EQUALIZER_PRESET] ?: "flat",
                    gains = decodeFloatList(values[EQUALIZER_GAINS].orEmpty(), 10),
                    eqMode = values[EQUALIZER_MODE] ?: "GRAPHIC",
                    peqBands = decodePeqBands(values[EQUALIZER_PEQ_BANDS].orEmpty()),
                    preampDb = values[EQUALIZER_PREAMP] ?: 0f,
                    bassBoost = values[EQUALIZER_BASS_BOOST] ?: 0f,
                    limiterEnabled = values[EQUALIZER_LIMITER] ?: true,
                    crossfeedEnabled = values[EQUALIZER_CROSSFEED] ?: false,
                    crossfeedPreset = values[EQUALIZER_CROSSFEED_PRESET] ?: "BS2B",
                    crossfeedCutoffHz = values[EQUALIZER_CROSSFEED_CUTOFF] ?: 700f,
                    crossfeedLevel = values[EQUALIZER_CROSSFEED_LEVEL] ?: 0.24f,
                    spatialEnabled = values[EQUALIZER_SPATIAL] ?: false,
                    spatialWidth = values[EQUALIZER_SPATIAL_WIDTH] ?: 0.45f,
                    outputProfile = runCatching {
                        AudioOutputProfile.valueOf(values[EQUALIZER_OUTPUT_PROFILE].orEmpty())
                    }.getOrDefault(AudioOutputProfile.AUTO),
                    autoHeadroom = values[EQUALIZER_AUTO_HEADROOM] ?: true,
                    loudnessContour = values[EQUALIZER_LOUDNESS_CONTOUR] ?: false,
                    adaptiveHardwareTuning = values[EQUALIZER_ADAPTIVE_HARDWARE] ?: true,
                    balance = values[EQUALIZER_BALANCE] ?: 0f,
                    monoFold = values[EQUALIZER_MONO_FOLD] ?: false,
                    subBassExciter = values[EQUALIZER_SUB_BASS_EXCITER] ?: 0f,
                    autoEqModelMatch = values[EQUALIZER_AUTO_EQ_MODEL] ?: true,
                    headphoneProfileId = values[EQUALIZER_HEADPHONE_PROFILE_ID].orEmpty(),
                    headphoneCurveStyle = values[EQUALIZER_HEADPHONE_CURVE_STYLE] ?: "HARMAN",
                    tubeWarmth = values[EQUALIZER_TUBE_WARMTH] ?: 0f,
                    firImpulseId = values[EQUALIZER_FIR_IMPULSE_ID] ?: "off",
                    customFirName = values[EQUALIZER_CUSTOM_FIR_NAME].orEmpty(),
                    dynamicClarity = values[EQUALIZER_DYNAMIC_CLARITY] ?: 0f,
                    replayGainEnabled = values[EQUALIZER_REPLAY_GAIN] ?: false,
                    nightModeEnabled = values[EQUALIZER_NIGHT_MODE] ?: false,
                ),
                playerGesturesEnabled = values[PLAYER_GESTURES_ENABLED] ?: true,
                homeLayoutOnline = decodeHomeLayout(values[HOME_LAYOUT_ONLINE], true),
                homeLayoutOffline = decodeHomeLayout(values[HOME_LAYOUT_OFFLINE], false),
                customDeviceName = values[CUSTOM_DEVICE_NAME] ?: "",
                betaChannelEnabled = values[BETA_CHANNEL_ENABLED] ?: false,
                playerMode = runCatching { MobilePlayerMode.valueOf(values[PLAYER_MODE].orEmpty()) }
                    .getOrDefault(MobilePlayerMode.GROVE),
                autoEqByOutputEnabled = values[AUTO_EQ_BY_OUTPUT] ?: false,
                eqProfilesByRoute = decodeStringMap(values[EQ_PROFILES_BY_ROUTE].orEmpty()),
                doubleTapSeekEnabled = values[DOUBLE_TAP_SEEK_ENABLED] ?: true,
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, OrchardSettings())

    val searchHistory: StateFlow<List<String>> = store.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { decodeHistory(it[SEARCH_HISTORY].orEmpty()) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun updateSettings(value: OrchardSettings) {
        scope.launch {
            store.edit {
                it[ANIMATED_ARTWORK] = value.animatedArtwork
                it[DOWNLOAD_ANIMATED_ARTWORK] = value.downloadAnimatedArtwork
                it[AUTO_DOWNLOAD_ON_PLAY] = value.autoDownloadOnPlay
                it[AUDIO_QUALITY] = value.audioQuality.name
                it[SYSTEM_COLORS] = value.useSystemColors
                it[ANIMATED_BACKGROUND] = value.animatedBackground
                it[FROSTED_GLASS] = value.frostedGlass
                it[AURA_SYNC_ENABLED] = value.auraSyncEnabled
                it[CROSSFADE_ENABLED] = value.crossfadeEnabled
                it[CROSSFADE_SECONDS] = value.crossfadeSeconds
                it[SMART_CROSSFADE] = value.smartCrossfade
                it[BEST_MIX_SUPABASE_SYNC] = value.bestMixSupabaseSync
                it[CACHE_SIZE_MB] = value.cacheSizeMb
                it[ONBOARDING_COMPLETED] = value.onboardingCompleted
                it[DISCORD_PRESENCE_ENABLED] = value.discordPresenceEnabled
                it[DISCORD_ANIMATED_ARTWORK] = value.discordAnimatedArtwork
                it[SHOW_BITRATE] = value.showBitrate
                it[SPOTIFY_SPDC] = value.spotifySpdc
                it[FANART_API_KEY] = value.fanartApiKey
                it[SPOTIFY_CANVAS_ENABLED] = value.spotifyCanvasEnabled
                it[VOLUME_NORMALIZATION_ENABLED] = value.volumeNormalizationEnabled
                it[AUTOPLAY_ENABLED] = value.autoplayEnabled
                it[EQUALIZER_ENABLED] = value.equalizerConfig.enabled
                it[EQUALIZER_PRESET] = value.equalizerConfig.presetId
                it[EQUALIZER_GAINS] = value.equalizerConfig.gains.joinToString(",")
                it[EQUALIZER_MODE] = value.equalizerConfig.eqMode
                it[EQUALIZER_PEQ_BANDS] = encodePeqBands(value.equalizerConfig.clampedPeqBands)
                it[EQUALIZER_PREAMP] = value.equalizerConfig.preampDb
                it[EQUALIZER_BASS_BOOST] = value.equalizerConfig.bassBoost
                it[EQUALIZER_LIMITER] = value.equalizerConfig.limiterEnabled
                it[EQUALIZER_CROSSFEED] = value.equalizerConfig.crossfeedEnabled
                it[EQUALIZER_CROSSFEED_PRESET] = value.equalizerConfig.crossfeedPreset
                it[EQUALIZER_CROSSFEED_CUTOFF] = value.equalizerConfig.crossfeedCutoffHz
                it[EQUALIZER_CROSSFEED_LEVEL] = value.equalizerConfig.crossfeedLevel
                it[EQUALIZER_SPATIAL] = value.equalizerConfig.spatialEnabled
                it[EQUALIZER_SPATIAL_WIDTH] = value.equalizerConfig.spatialWidth
                it[EQUALIZER_OUTPUT_PROFILE] = value.equalizerConfig.outputProfile.name
                it[EQUALIZER_AUTO_HEADROOM] = value.equalizerConfig.autoHeadroom
                it[EQUALIZER_LOUDNESS_CONTOUR] = value.equalizerConfig.loudnessContour
                it[EQUALIZER_ADAPTIVE_HARDWARE] = value.equalizerConfig.adaptiveHardwareTuning
                it[EQUALIZER_BALANCE] = value.equalizerConfig.balance
                it[EQUALIZER_MONO_FOLD] = value.equalizerConfig.monoFold
                it[EQUALIZER_SUB_BASS_EXCITER] = value.equalizerConfig.subBassExciter
                it[EQUALIZER_AUTO_EQ_MODEL] = value.equalizerConfig.autoEqModelMatch
                it[EQUALIZER_HEADPHONE_PROFILE_ID] = value.equalizerConfig.headphoneProfileId
                it[EQUALIZER_HEADPHONE_CURVE_STYLE] = value.equalizerConfig.headphoneCurveStyle
                it[EQUALIZER_TUBE_WARMTH] = value.equalizerConfig.tubeWarmth
                it[EQUALIZER_FIR_IMPULSE_ID] = value.equalizerConfig.firImpulseId
                it[EQUALIZER_CUSTOM_FIR_NAME] = value.equalizerConfig.customFirName
                it[EQUALIZER_DYNAMIC_CLARITY] = value.equalizerConfig.dynamicClarity
                it[EQUALIZER_REPLAY_GAIN] = value.equalizerConfig.replayGainEnabled
                it[EQUALIZER_NIGHT_MODE] = value.equalizerConfig.nightModeEnabled
                it[PLAYER_GESTURES_ENABLED] = value.playerGesturesEnabled
                it[HOME_LAYOUT_ONLINE] = encodeHomeLayout(value.homeLayoutOnline)
                it[HOME_LAYOUT_OFFLINE] = encodeHomeLayout(value.homeLayoutOffline)
                it[CUSTOM_DEVICE_NAME] = value.customDeviceName
                it[BETA_CHANNEL_ENABLED] = value.betaChannelEnabled
                it[PLAYER_MODE] = value.playerMode.name
                it[AUTO_EQ_BY_OUTPUT] = value.autoEqByOutputEnabled
                it[EQ_PROFILES_BY_ROUTE] = encodeStringMap(value.eqProfilesByRoute)
                it[DOUBLE_TAP_SEEK_ENABLED] = value.doubleTapSeekEnabled
            }
        }
    }

    fun recordSearch(query: String) {
        val normalized = query.trim()
        if (normalized.isEmpty()) return
        scope.launch {
            store.edit { values ->
                val next = listOf(normalized) + decodeHistory(values[SEARCH_HISTORY].orEmpty())
                    .filterNot { it.equals(normalized, ignoreCase = true) }
                    .take(9)
                values[SEARCH_HISTORY] = JSONArray(next).toString()
            }
        }
    }

    fun clearSearchHistory() {
        scope.launch { store.edit { it.remove(SEARCH_HISTORY) } }
    }

    fun removeSearchHistoryItem(query: String) {
        val normalized = query.trim()
        if (normalized.isEmpty()) return
        scope.launch {
            store.edit { values ->
                val next = decodeSearchHistory(values[SEARCH_HISTORY].orEmpty())
                    .filterNot { it.equals(normalized, ignoreCase = true) }
                values[SEARCH_HISTORY] = JSONArray(next).toString()
            }
        }
    }

    private fun decodeHistory(value: String): List<String> = decodeSearchHistory(value)

    private fun decodeFloatList(value: String, expectedSize: Int): List<Float> {
        if (value.isBlank()) return List(expectedSize) { 0f }
        val parts = value.split(",")
        return List(expectedSize) { i -> parts.getOrNull(i)?.toFloatOrNull() ?: 0f }
    }

    private fun decodePeqBands(value: String): List<dev.sfg.veyra.mobile.model.PeqBand> {
        val defaults = dev.sfg.veyra.mobile.model.defaultPeqBands()
        if (value.isBlank()) return defaults
        return runCatching {
            val arr = JSONArray(value)
            List(10) { i ->
                val obj = arr.optJSONObject(i) ?: return@List defaults[i]
                dev.sfg.veyra.mobile.model.PeqBand(
                    filterType = obj.optString("t", "PEAKING"),
                    frequencyHz = obj.optDouble("f", defaults[i].frequencyHz.toDouble()).toFloat(),
                    gainDb = obj.optDouble("g", 0.0).toFloat(),
                    q = obj.optDouble("q", 1.0).toFloat(),
                )
            }
        }.getOrDefault(defaults)
    }

    private fun encodePeqBands(bands: List<dev.sfg.veyra.mobile.model.PeqBand>): String {
        val arr = JSONArray()
        bands.take(10).forEach { b ->
            arr.put(
                org.json.JSONObject()
                    .put("t", b.filterType)
                    .put("f", b.clampedFrequencyHz.toDouble())
                    .put("g", b.clampedGainDb.toDouble())
                    .put("q", b.clampedQ.toDouble()),
            )
        }
        return arr.toString()
    }

    private fun decodeHomeLayout(value: String?, online: Boolean): List<HomeSectionConfig> {
        if (value.isNullOrBlank()) {
            return if (online) OrchardSettings().homeLayoutOnline else OrchardSettings().homeLayoutOffline
        }
        return runCatching {
            val arr = JSONArray(value)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val sectionStr = obj.optString("section")
                    val enabled = obj.optBoolean("enabled", true)
                    runCatching { BuiltInHomeSection.valueOf(sectionStr) }.getOrNull()?.let { section ->
                        add(HomeSectionConfig(section, enabled))
                    }
                }
            }
        }.getOrDefault(if (online) OrchardSettings().homeLayoutOnline else OrchardSettings().homeLayoutOffline)
    }

    private fun encodeHomeLayout(layout: List<HomeSectionConfig>): String {
        val arr = JSONArray()
        layout.forEach { config ->
            val obj = org.json.JSONObject()
            obj.put("section", config.section.name)
            obj.put("enabled", config.enabled)
            arr.put(obj)
        }
        return arr.toString()
    }


    private fun decodeStringMap(value: String): Map<String, String> {
        if (value.isBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(value)
            buildMap {
                obj.keys().forEach { key -> put(key, obj.optString(key)) }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeStringMap(map: Map<String, String>): String {
        val obj = org.json.JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private companion object {
        val ANIMATED_ARTWORK = booleanPreferencesKey("animated_artwork")
        val DOWNLOAD_ANIMATED_ARTWORK = booleanPreferencesKey("download_animated_artwork")
        val AUTO_DOWNLOAD_ON_PLAY = booleanPreferencesKey("auto_download_on_play")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val SYSTEM_COLORS = booleanPreferencesKey("system_colors")
        val ANIMATED_BACKGROUND = booleanPreferencesKey("animated_background")
        val FROSTED_GLASS = booleanPreferencesKey("frosted_glass")
        val AURA_SYNC_ENABLED = booleanPreferencesKey("aura_sync_enabled")
        val CROSSFADE_ENABLED = booleanPreferencesKey("crossfade_enabled")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val SMART_CROSSFADE = booleanPreferencesKey("smart_crossfade")
        val BEST_MIX_SUPABASE_SYNC = booleanPreferencesKey("best_mix_supabase_sync")
        val CACHE_SIZE_MB = intPreferencesKey("cache_size_mb")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DISCORD_PRESENCE_ENABLED = booleanPreferencesKey("discord_presence_enabled")
        val DISCORD_ANIMATED_ARTWORK = booleanPreferencesKey("discord_animated_artwork")
        val SHOW_BITRATE = booleanPreferencesKey("show_bitrate")
        val SPOTIFY_SPDC = stringPreferencesKey("spotify_spdc")
        val FANART_API_KEY = stringPreferencesKey("fanart_api_key")
        val SPOTIFY_CANVAS_ENABLED = booleanPreferencesKey("spotify_canvas_enabled")
        val VOLUME_NORMALIZATION_ENABLED = booleanPreferencesKey("volume_normalization_enabled")
        val AUTOPLAY_ENABLED = booleanPreferencesKey("autoplay_enabled")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
        val EQUALIZER_ENABLED = booleanPreferencesKey("equalizer_enabled")
        val EQUALIZER_PRESET = stringPreferencesKey("equalizer_preset")
        val EQUALIZER_GAINS = stringPreferencesKey("equalizer_gains")
        val EQUALIZER_PREAMP = floatPreferencesKey("equalizer_preamp")
        val EQUALIZER_BASS_BOOST = floatPreferencesKey("equalizer_bass_boost")
        val EQUALIZER_LIMITER = booleanPreferencesKey("equalizer_limiter")
        val EQUALIZER_CROSSFEED = booleanPreferencesKey("equalizer_crossfeed")
        val EQUALIZER_SPATIAL = booleanPreferencesKey("equalizer_spatial")
        val EQUALIZER_SPATIAL_WIDTH = floatPreferencesKey("equalizer_spatial_width")
        val EQUALIZER_OUTPUT_PROFILE = stringPreferencesKey("equalizer_output_profile")
        val PLAYER_GESTURES_ENABLED = booleanPreferencesKey("player_gestures_enabled")
        val HOME_LAYOUT_ONLINE = stringPreferencesKey("home_layout_online")
        val HOME_LAYOUT_OFFLINE = stringPreferencesKey("home_layout_offline")
        val CUSTOM_DEVICE_NAME = stringPreferencesKey("custom_device_name")
        val BETA_CHANNEL_ENABLED = booleanPreferencesKey("beta_channel_enabled")
        val PLAYER_MODE = stringPreferencesKey("player_mode")
        val AUTO_EQ_BY_OUTPUT = booleanPreferencesKey("auto_eq_by_output")
        val EQ_PROFILES_BY_ROUTE = stringPreferencesKey("eq_profiles_by_route")
        val DOUBLE_TAP_SEEK_ENABLED = booleanPreferencesKey("double_tap_seek_enabled")
        val EQUALIZER_AUTO_HEADROOM = booleanPreferencesKey("equalizer_auto_headroom")
        val EQUALIZER_LOUDNESS_CONTOUR = booleanPreferencesKey("equalizer_loudness_contour")
        val EQUALIZER_ADAPTIVE_HARDWARE = booleanPreferencesKey("equalizer_adaptive_hardware")
        val EQUALIZER_BALANCE = floatPreferencesKey("equalizer_balance")
        val EQUALIZER_MONO_FOLD = booleanPreferencesKey("equalizer_mono_fold")
        val EQUALIZER_SUB_BASS_EXCITER = floatPreferencesKey("equalizer_sub_bass_exciter")
        val EQUALIZER_AUTO_EQ_MODEL = booleanPreferencesKey("equalizer_auto_eq_model")
        val EQUALIZER_HEADPHONE_PROFILE_ID = stringPreferencesKey("equalizer_headphone_profile_id")
        val EQUALIZER_HEADPHONE_CURVE_STYLE = stringPreferencesKey("equalizer_headphone_curve_style")
        val EQUALIZER_TUBE_WARMTH = floatPreferencesKey("equalizer_tube_warmth")
        val EQUALIZER_FIR_IMPULSE_ID = stringPreferencesKey("equalizer_fir_impulse_id")
        val EQUALIZER_DYNAMIC_CLARITY = floatPreferencesKey("equalizer_dynamic_clarity")
        val EQUALIZER_MODE = stringPreferencesKey("equalizer_mode")
        val EQUALIZER_PEQ_BANDS = stringPreferencesKey("equalizer_peq_bands")
        val EQUALIZER_CROSSFEED_PRESET = stringPreferencesKey("equalizer_crossfeed_preset")
        val EQUALIZER_CROSSFEED_CUTOFF = floatPreferencesKey("equalizer_crossfeed_cutoff")
        val EQUALIZER_CROSSFEED_LEVEL = floatPreferencesKey("equalizer_crossfeed_level")
        val EQUALIZER_CUSTOM_FIR_NAME = stringPreferencesKey("equalizer_custom_fir_name")
        val EQUALIZER_REPLAY_GAIN = booleanPreferencesKey("equalizer_replay_gain")
        val EQUALIZER_NIGHT_MODE = booleanPreferencesKey("equalizer_night_mode")
    }
}

internal fun decodeSearchHistory(value: String): List<String> = runCatching {
    val values = JSONArray(value)
    buildList {
        for (index in 0 until values.length()) values.optString(index).takeIf(String::isNotBlank)?.let(::add)
    }
}.getOrDefault(emptyList())

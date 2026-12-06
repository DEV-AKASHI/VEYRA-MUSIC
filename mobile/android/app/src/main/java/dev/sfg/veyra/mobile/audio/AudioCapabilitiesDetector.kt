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

package dev.sfg.veyra.mobile.audio

import android.Manifest
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothCodecConfig
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.Spatializer
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.sfg.veyra.mobile.model.AudioOutputProfile
import dev.sfg.veyra.mobile.model.EqualizerConfig
import java.util.concurrent.Executors

/** Parsed A2DP Bluetooth codec details from the active headset. */
data class BluetoothCodecInfo(
    val label: String = "",
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
)

/**
 * Snapshot of the phone's and active output device's audio capabilities.
 */
data class AudioHardwareCapabilities(
    val outputType: AudioOutputType = AudioOutputType.PHONE_SPEAKER,
    val outputName: String = "",
    val hasDolbyAtmos: Boolean = false,
    val dolbyAtmosInstalled: Boolean = false,
    val oemAudioEngine: String = "",
    val systemSpatializerAvailable: Boolean = false,
    val systemSpatializerEnabled: Boolean = false,
    val headTrackingAvailable: Boolean = false,
    val immersiveLevel: String = "",
    val bluetoothCodec: String = "",
    val isLeAudio: Boolean = false,
    val maxSampleRateHz: Int = 48_000,
    val maxBitDepth: Int = 16,
    val supportsAtmosFormats: Boolean = false,
    val supportsFloatPcm: Boolean = false,
) {
    /** True when the OS or OEM already spatializes audio (active Dolby Atmos or Android Spatializer). */
    val systemSpatialActive: Boolean
        get() = systemSpatializerEnabled || (hasDolbyAtmos && outputType != AudioOutputType.PHONE_SPEAKER)

    /** True when the output chain supports >48 kHz, >16-bit PCM, USB-DAC, or lossless/Hi-Res BT. */
    val isHiResCapable: Boolean
        get() = maxSampleRateHz > 48_000 ||
            maxBitDepth >= 24 ||
            outputType == AudioOutputType.USB ||
            bluetoothCodec.contains("LDAC", ignoreCase = true) ||
            bluetoothCodec.contains("aptX HD", ignoreCase = true) ||
            bluetoothCodec.contains("aptX Adaptive", ignoreCase = true) ||
            bluetoothCodec.contains("aptX Lossless", ignoreCase = true) ||
            bluetoothCodec.contains("LHDC", ignoreCase = true) ||
            bluetoothCodec.contains("Hi-Res", ignoreCase = true)

    /** Compact technology badge for UI display. */
    fun primaryTechLabel(): String {
        val parts = mutableListOf<String>()
        if (bluetoothCodec.isNotBlank()) {
            parts += bluetoothCodec
        } else if (isLeAudio) {
            parts += "LE Audio"
        } else if (outputType == AudioOutputType.USB) {
            parts += "USB-DAC"
        } else if (outputType == AudioOutputType.WIRED_HEADPHONES) {
            parts += "Cable Directo"
        }
        if (maxSampleRateHz > 48_000 || maxBitDepth >= 24) {
            val khz = if (maxSampleRateHz % 1000 == 0) "${maxSampleRateHz / 1000} kHz" else "${maxSampleRateHz / 1000.0} kHz"
            parts += "${maxBitDepth}-bit / $khz"
        }
        if (hasDolbyAtmos) {
            parts += "Dolby Atmos"
        } else if (systemSpatializerEnabled) {
            parts += if (headTrackingAvailable) "Spatial + Head Tracking" else "Spatializer"
        } else if (oemAudioEngine.isNotBlank() && oemAudioEngine != "Dolby Atmos") {
            parts += oemAudioEngine
        }
        return parts.distinct().joinToString(" • ")
    }
}

/**
 * Pure decision result describing how Veyra Pro DSP adapts to [AudioHardwareCapabilities].
 */
data class AudioAdaptationDecision(
    val allowVeyraSpatial: Boolean,
    val allowVeyraCrossfeed: Boolean,
    val spatialScale: Double,
    val preferPureHiResHeadroom: Boolean,
    val reason: String,
)

/**
 * Resolves safe, non-overlapping DSP rules so Veyra Pro enhances rather than fights hardware.
 */
object AudioAdaptationEngine {
    fun resolve(
        config: EqualizerConfig,
        effectiveProfile: AudioOutputProfile,
        capabilities: AudioHardwareCapabilities,
    ): AudioAdaptationDecision {
        if (effectiveProfile == AudioOutputProfile.PURE) {
            return AudioAdaptationDecision(
                allowVeyraSpatial = false,
                allowVeyraCrossfeed = false,
                spatialScale = 0.0,
                preferPureHiResHeadroom = true,
                reason = "Bit-Direct Puro activo",
            )
        }

        if (!config.adaptiveHardwareTuning) {
            val isHeadphones = effectiveProfile == AudioOutputProfile.HEADPHONES
            return AudioAdaptationDecision(
                allowVeyraSpatial = config.spatialEnabled,
                allowVeyraCrossfeed = config.crossfeedEnabled && isHeadphones,
                spatialScale = if (effectiveProfile == AudioOutputProfile.SPEAKERS) 0.45 else 1.0,
                preferPureHiResHeadroom = false,
                reason = "Control manual",
            )
        }

        // Prevent stacking Veyra 3D/BS2B on top of active Dolby Atmos or Android Spatializer.
        if (capabilities.systemSpatialActive) {
            return AudioAdaptationDecision(
                allowVeyraSpatial = false,
                allowVeyraCrossfeed = false,
                spatialScale = 0.0,
                preferPureHiResHeadroom = capabilities.isHiResCapable,
                reason = if (capabilities.hasDolbyAtmos) {
                    "Espacialización delegada a Dolby Atmos"
                } else {
                    "Espacialización delegada al Spatializer del sistema"
                },
            )
        }

        if (effectiveProfile == AudioOutputProfile.SPEAKERS) {
            val isPhoneSpeaker = capabilities.outputType == AudioOutputType.PHONE_SPEAKER ||
                capabilities.outputType == AudioOutputType.EARPIECE
            return AudioAdaptationDecision(
                allowVeyraSpatial = config.spatialEnabled && !isPhoneSpeaker,
                allowVeyraCrossfeed = false,
                spatialScale = if (isPhoneSpeaker) 0.0 else 0.45,
                preferPureHiResHeadroom = false,
                reason = if (isPhoneSpeaker) {
                    "Bocina del teléfono: protección de claridad vocal"
                } else {
                    "Altavoz externo: escena balanceada"
                },
            )
        }

        val isHiRes = capabilities.isHiResCapable
        return AudioAdaptationDecision(
            allowVeyraSpatial = config.spatialEnabled,
            allowVeyraCrossfeed = config.crossfeedEnabled,
            spatialScale = if (isHiRes) 0.85 else 1.0,
            preferPureHiResHeadroom = isHiRes,
            reason = when {
                capabilities.bluetoothCodec.isNotBlank() ->
                    "Optimizado para ${capabilities.bluetoothCodec}"
                capabilities.outputType == AudioOutputType.USB ->
                    "Ruta limpia para USB-DAC"
                capabilities.outputType == AudioOutputType.WIRED_HEADPHONES && isHiRes ->
                    "Ruta Hi-Res por cable"
                else ->
                    "Veyra Pro optimizado para audífonos"
            },
        )
    }
}

/**
 * Detects Dolby Atmos / OEM audio effects, Android Spatializer, Bluetooth codecs, and DAC specs.
 */
object AudioCapabilitiesDetector {

    private const val DOLBY_DAX_UUID = "9d4921da-8225-4f29-aefa-39537a04bcaa"
    const val ACTION_A2DP_CODEC_CONFIG_CHANGED = "android.bluetooth.a2dp.profile.action.CODEC_CONFIG_CHANGED"
    const val ACTION_A2DP_ACTIVE_DEVICE_CHANGED = "android.bluetooth.a2dp.profile.action.ACTIVE_DEVICE_CHANGED"

    private val mediaAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }

    fun detect(
        context: Context,
        audioManager: AudioManager,
        bluetoothCodecOverride: BluetoothCodecInfo = BluetoothCodecInfo(),
    ): AudioHardwareCapabilities {
        val output = audioManager.currentOutput(context)
        val activeDevice = selectRoutedOutputDevice(audioManager)

        val (dolbyInstalled, oemEngine) = detectSystemAudioEffects(context)
        val spatialInfo = detectSpatializer(audioManager)
        val deviceSpecs = extractDeviceSpecs(activeDevice)

        val btSampleRate = if (output.type.isBluetooth) bluetoothCodecOverride.sampleRateHz else 0
        val btBitDepth = if (output.type.isBluetooth) bluetoothCodecOverride.bitDepth else 0

        val maxSampleRate = maxOf(deviceSpecs.maxSampleRateHz, btSampleRate).coerceAtLeast(44_100)
        val maxBits = maxOf(deviceSpecs.maxBitDepth, btBitDepth).coerceAtLeast(16)
        val atmosFormats = deviceSpecs.supportsAtmosFormats
        val dolbyActive = (dolbyInstalled && spatialInfo.activeOnRoute) || atmosFormats

        val isLeAudio = activeDevice?.let {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    it.type == AudioDeviceInfo.TYPE_BLE_BROADCAST)
        } == true

        val resolvedBtCodec = when {
            !output.type.isBluetooth -> ""
            bluetoothCodecOverride.label.isNotBlank() -> bluetoothCodecOverride.label
            isLeAudio -> "LE Audio"
            maxSampleRate >= 88_200 -> "Hi-Res BT (${maxSampleRate / 1000}kHz)"
            else -> "Bluetooth A2DP"
        }

        return AudioHardwareCapabilities(
            outputType = output.type,
            outputName = output.name,
            hasDolbyAtmos = dolbyActive,
            dolbyAtmosInstalled = dolbyInstalled,
            oemAudioEngine = oemEngine,
            systemSpatializerAvailable = spatialInfo.available,
            systemSpatializerEnabled = spatialInfo.activeOnRoute,
            headTrackingAvailable = spatialInfo.headTracking,
            immersiveLevel = spatialInfo.levelLabel,
            bluetoothCodec = resolvedBtCodec,
            isLeAudio = isLeAudio,
            maxSampleRateHz = maxSampleRate,
            maxBitDepth = maxBits,
            supportsAtmosFormats = atmosFormats,
            supportsFloatPcm = deviceSpecs.supportsFloatPcm,
        )
    }

    private data class DeviceSpecs(
        val maxSampleRateHz: Int = 48_000,
        val maxBitDepth: Int = 16,
        val supportsAtmosFormats: Boolean = false,
        val supportsFloatPcm: Boolean = false,
    )

    private fun extractDeviceSpecs(device: AudioDeviceInfo?): DeviceSpecs {
        if (device == null) return DeviceSpecs()
        var maxRate = device.sampleRates.maxOrNull()?.takeIf { it > 0 } ?: 48_000
        var maxBits = device.encodings.maxOfOrNull(::encodingToBitDepth) ?: 16
        var atmos = device.encodings.any(::isAtmosEncoding)
        var floatPcm = device.encodings.any { it == AudioFormat.ENCODING_PCM_FLOAT }

        // API 31+ exposes accurate AudioProfiles for USB-C DACs and wired/HDMI hi-res sinks.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                for (profile in device.audioProfiles) {
                    val profileRate = profile.sampleRates.maxOrNull() ?: 0
                    if (profileRate > maxRate) maxRate = profileRate
                    val bits = encodingToBitDepth(profile.format)
                    if (bits > maxBits) maxBits = bits
                    if (isAtmosEncoding(profile.format)) atmos = true
                    if (profile.format == AudioFormat.ENCODING_PCM_FLOAT) floatPcm = true
                }
            }
        }
        return DeviceSpecs(
            maxSampleRateHz = maxRate,
            maxBitDepth = maxBits,
            supportsAtmosFormats = atmos,
            supportsFloatPcm = floatPcm,
        )
    }

    /** Uses exact API 33+ routing query when available, falling back to route priority. */
    fun selectRoutedOutputDevice(audioManager: AudioManager): AudioDeviceInfo? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val routed = runCatching {
                audioManager.getAudioDevicesForAttributes(mediaAttributes)
            }.getOrNull()
            if (!routed.isNullOrEmpty()) return routed.first()
        }
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return selectPrimaryOutputDevice(devices)
    }

    /** Queries genuine installed Dolby / OEM audio effects without matching generic AAC/Spatializer HALs. */
    private fun detectSystemAudioEffects(context: Context): Pair<Boolean, String> {
        val hasDolbySystemFeature = runCatching {
            context.packageManager.systemAvailableFeatures.any {
                it.name?.contains("dolby", ignoreCase = true) == true
            }
        }.getOrDefault(false)
        val descriptors = runCatching { AudioEffect.queryEffects() }.getOrNull().orEmpty()
        var hasDolby = hasDolbySystemFeature
        var oemEngine = if (hasDolbySystemFeature) "Dolby Atmos" else ""
        for (descriptor in descriptors) {
            val uuidStr = descriptor.uuid?.toString()?.lowercase().orEmpty()
            val name = descriptor.name.orEmpty()
            val impl = descriptor.implementor.orEmpty()
            val combined = "$name $impl".lowercase()

            if (uuidStr == DOLBY_DAX_UUID ||
                name.contains("dolby", ignoreCase = true) ||
                impl.contains("dolby", ignoreCase = true)
            ) {
                hasDolby = true
                oemEngine = "Dolby Atmos"
            } else if (oemEngine.isBlank()) {
                when {
                    impl.contains("qualcomm", ignoreCase = true) && name.contains("spatial", ignoreCase = true) ->
                        oemEngine = "Qualcomm Spatial Audio"
                    combined.contains("dts") -> oemEngine = "DTS:X"
                    combined.contains("dirac") -> oemEngine = "Dirac Audio"
                    combined.contains("soundalive") -> oemEngine = "SoundAlive"
                    combined.contains("harman") -> oemEngine = "Harman/Kardon"
                    combined.contains("sony") && combined.contains("spatial") -> oemEngine = "360 Reality Audio"
                }
            }
        }
        return hasDolby to oemEngine
    }

    private data class SpatializerSnapshot(
        val available: Boolean = false,
        val activeOnRoute: Boolean = false,
        val headTracking: Boolean = false,
        val levelLabel: String = "",
    )

    private fun detectSpatializer(audioManager: AudioManager): SpatializerSnapshot {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return SpatializerSnapshot()
        return runCatching {
            val sp = audioManager.spatializer
            val level = when (sp.immersiveAudioLevel) {
                Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_MULTICHANNEL -> "Multicanal"
                Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE -> ""
                else -> "Espacial"
            }
            val stereoFormat = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(48_000)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build()
            val stereoSpatialized = sp.isEnabled && sp.isAvailable && runCatching {
                sp.canBeSpatialized(mediaAttributes, stereoFormat)
            }.getOrDefault(false)
            SpatializerSnapshot(
                available = sp.isAvailable,
                activeOnRoute = stereoSpatialized,
                headTracking = sp.isHeadTrackerAvailable,
                levelLabel = level,
            )
        }.getOrDefault(SpatializerSnapshot())
    }

    private fun selectPrimaryOutputDevice(devices: Array<AudioDeviceInfo>): AudioDeviceInfo? {
        return devices.maxByOrNull { dev ->
            when (dev.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> 100
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> 95
                AudioDeviceInfo.TYPE_HEARING_AID -> 90
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> 80
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> 75
                AudioDeviceInfo.TYPE_HDMI,
                AudioDeviceInfo.TYPE_HDMI_ARC -> 60
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> 10
                AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> 5
                else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_BROADCAST)
                ) 100 else 15
            }
        }
    }

    private fun encodingToBitDepth(encoding: Int): Int = when (encoding) {
        AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
        AudioFormat.ENCODING_PCM_16BIT -> 16
        else -> 16
    }

    private fun isAtmosEncoding(encoding: Int): Boolean =
        encoding == AudioFormat.ENCODING_E_AC3_JOC ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && encoding == AudioFormat.ENCODING_AC4)

    /** Extracts A2DP codec info from `CODEC_CONFIG_CHANGED` broadcast intents safely. */
    fun parseCodecStatusIntent(intent: Intent): BluetoothCodecInfo? = runCatching {
        @Suppress("DEPRECATION")
        val status: Any = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra("android.bluetooth.extra.CODEC_STATUS", Any::class.java)
        } else {
            intent.getParcelableExtra("android.bluetooth.extra.CODEC_STATUS")
        } ?: return@runCatching null
        val getCodecConfig = status.javaClass.getMethod("getCodecConfig")
        val config = getCodecConfig.invoke(status) as? BluetoothCodecConfig ?: return@runCatching null
        parseBluetoothCodecConfig(config)
    }.getOrNull()

    /** Resolves active A2DP Bluetooth codec details when `BLUETOOTH_CONNECT` is granted. */
    fun queryBluetoothCodec(
        context: Context,
        routedAddress: String? = null,
        onCodecResolved: (BluetoothCodecInfo) -> Unit,
    ): () -> Unit {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            onCodecResolved(BluetoothCodecInfo())
            return {}
        }
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter = btManager?.adapter ?: run {
            onCodecResolved(BluetoothCodecInfo())
            return {}
        }
        if (!adapter.isEnabled) {
            onCodecResolved(BluetoothCodecInfo())
            return {}
        }

        var proxyRef: BluetoothA2dp? = null
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                val a2dp = proxy as? BluetoothA2dp ?: return
                proxyRef = a2dp
                val codecInfo = runCatching {
                    val connected = a2dp.connectedDevices
                    val activeDevice = connected.firstOrNull {
                        !routedAddress.isNullOrBlank() && it.address.equals(routedAddress, ignoreCase = true)
                    } ?: connected.firstOrNull() ?: return@runCatching BluetoothCodecInfo()
                    val getCodecStatus = BluetoothA2dp::class.java.getMethod("getCodecStatus", BluetoothDevice::class.java)
                    val status = getCodecStatus.invoke(a2dp, activeDevice) ?: return@runCatching BluetoothCodecInfo()
                    val getCodecConfig = status.javaClass.getMethod("getCodecConfig")
                    val config = getCodecConfig.invoke(status) as? BluetoothCodecConfig ?: return@runCatching BluetoothCodecInfo()
                    parseBluetoothCodecConfig(config)
                }.getOrDefault(BluetoothCodecInfo())
                onCodecResolved(codecInfo)
            }

            override fun onServiceDisconnected(profile: Int) {
                proxyRef = null
            }
        }

        val bound = runCatching { adapter.getProfileProxy(context, listener, BluetoothProfile.A2DP) }
            .getOrDefault(false)
        if (!bound) onCodecResolved(BluetoothCodecInfo())

        return {
            proxyRef?.let { runCatching { adapter.closeProfileProxy(BluetoothProfile.A2DP, it) } }
            proxyRef = null
        }
    }

    @Suppress("DEPRECATION")
    private fun parseBluetoothCodecConfig(config: BluetoothCodecConfig): BluetoothCodecInfo {
        val rawStr = config.toString()
        val base = when (config.codecType) {
            BluetoothCodecConfig.SOURCE_CODEC_TYPE_LDAC -> "LDAC"
            BluetoothCodecConfig.SOURCE_CODEC_TYPE_APTX_HD -> "aptX HD"
            BluetoothCodecConfig.SOURCE_CODEC_TYPE_APTX -> "aptX"
            BluetoothCodecConfig.SOURCE_CODEC_TYPE_AAC -> "AAC"
            BluetoothCodecConfig.SOURCE_CODEC_TYPE_SBC -> "SBC"
            else -> when {
                rawStr.contains("LHDC", ignoreCase = true) -> "LHDC"
                rawStr.contains("APTX_ADAPTIVE", ignoreCase = true) -> "aptX Adaptive"
                rawStr.contains("APTX_LOSSLESS", ignoreCase = true) -> "aptX Lossless"
                rawStr.contains("LC3", ignoreCase = true) -> "LC3"
                rawStr.contains("SSC", ignoreCase = true) -> "Samsung Seamless"
                else -> "BT Audio"
            }
        }
        val (rateHz, rateSuffix) = when (config.sampleRate) {
            BluetoothCodecConfig.SAMPLE_RATE_192000 -> 192_000 to " 192kHz"
            BluetoothCodecConfig.SAMPLE_RATE_176400 -> 176_400 to " 176.4kHz"
            BluetoothCodecConfig.SAMPLE_RATE_96000 -> 96_000 to " 96kHz"
            BluetoothCodecConfig.SAMPLE_RATE_88200 -> 88_200 to " 88.2kHz"
            BluetoothCodecConfig.SAMPLE_RATE_48000 -> 48_000 to " 48kHz"
            BluetoothCodecConfig.SAMPLE_RATE_44100 -> 44_100 to " 44.1kHz"
            else -> 0 to ""
        }
        val bitDepth = when (config.bitsPerSample) {
            BluetoothCodecConfig.BITS_PER_SAMPLE_32 -> 32
            BluetoothCodecConfig.BITS_PER_SAMPLE_24 -> 24
            BluetoothCodecConfig.BITS_PER_SAMPLE_16 -> 16
            else -> 0
        }
        return BluetoothCodecInfo(
            label = "$base$rateSuffix",
            sampleRateHz = rateHz,
            bitDepth = bitDepth,
        )
    }
}

/**
 * Observes live [AudioHardwareCapabilities] for Compose UI surfaces.
 */
@Composable
fun rememberAudioHardwareCapabilities(): State<AudioHardwareCapabilities> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(AudioHardwareCapabilities()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(context, lifecycleOwner) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val handler = Handler(Looper.getMainLooper())
        var latestCodec = BluetoothCodecInfo()
        var closeBtProxy: () -> Unit = {}

        fun refresh(queryBt: Boolean = false) {
            if (queryBt) {
                closeBtProxy()
                val routedAddr = runCatching {
                    AudioCapabilitiesDetector.selectRoutedOutputDevice(audioManager)?.address
                }.getOrNull()
                closeBtProxy = AudioCapabilitiesDetector.queryBluetoothCodec(context, routedAddr) { codec ->
                    if (codec.label.isNotBlank() || latestCodec.label.isBlank()) {
                        latestCodec = codec
                    }
                    state.value = AudioCapabilitiesDetector.detect(context, audioManager, latestCodec)
                }
            }
            state.value = AudioCapabilitiesDetector.detect(context, audioManager, latestCodec)
        }

        refresh(queryBt = true)

        val delayedRefreshRunnable = Runnable { refresh(queryBt = true) }

        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                refresh(queryBt = true)
                handler.removeCallbacks(delayedRefreshRunnable)
                handler.postDelayed(delayedRefreshRunnable, 500L)
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                latestCodec = BluetoothCodecInfo()
                refresh(queryBt = true)
            }
        }
        audioManager.registerAudioDeviceCallback(deviceCallback, handler)

        val btCodecReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    AudioCapabilitiesDetector.ACTION_A2DP_CODEC_CONFIG_CHANGED -> {
                        val parsed = AudioCapabilitiesDetector.parseCodecStatusIntent(intent)
                        if (parsed != null && parsed.label.isNotBlank()) {
                            latestCodec = parsed
                            state.value = AudioCapabilitiesDetector.detect(context, audioManager, latestCodec)
                        } else {
                            refresh(queryBt = true)
                        }
                    }
                    AudioCapabilitiesDetector.ACTION_A2DP_ACTIVE_DEVICE_CHANGED -> {
                        latestCodec = BluetoothCodecInfo()
                        refresh(queryBt = true)
                        handler.removeCallbacks(delayedRefreshRunnable)
                        handler.postDelayed(delayedRefreshRunnable, 500L)
                    }
                }
            }
        }
        val btFilter = IntentFilter().apply {
            addAction(AudioCapabilitiesDetector.ACTION_A2DP_CODEC_CONFIG_CHANGED)
            addAction(AudioCapabilitiesDetector.ACTION_A2DP_ACTIVE_DEVICE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(context, btCodecReceiver, btFilter, ContextCompat.RECEIVER_EXPORTED)
        }

        var spatialListener: Spatializer.OnSpatializerStateChangedListener? = null
        val spatialExecutor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Executors.newSingleThreadExecutor().also { exec ->
                val listener = object : Spatializer.OnSpatializerStateChangedListener {
                    override fun onSpatializerEnabledChanged(spat: Spatializer, enabled: Boolean) {
                        handler.post { refresh(queryBt = false) }
                    }

                    override fun onSpatializerAvailableChanged(spat: Spatializer, available: Boolean) {
                        handler.post { refresh(queryBt = false) }
                    }
                }
                spatialListener = listener
                runCatching { audioManager.spatializer.addOnSpatializerStateChangedListener(exec, listener) }
            }
        } else null

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh(queryBt = true)
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            handler.removeCallbacks(delayedRefreshRunnable)
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
            runCatching { context.unregisterReceiver(btCodecReceiver) }
            closeBtProxy()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                spatialListener?.let { listener ->
                    runCatching { audioManager.spatializer.removeOnSpatializerStateChangedListener(listener) }
                }
            }
            spatialExecutor?.shutdownNow()
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    return state
}

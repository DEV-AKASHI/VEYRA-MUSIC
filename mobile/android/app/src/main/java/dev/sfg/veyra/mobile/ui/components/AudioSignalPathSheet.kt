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

package dev.sfg.veyra.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sfg.veyra.mobile.audio.AudioAdaptationEngine
import dev.sfg.veyra.mobile.audio.AudioOutput
import dev.sfg.veyra.mobile.audio.rememberAudioHardwareCapabilities
import dev.sfg.veyra.mobile.model.AudioOutputProfile
import dev.sfg.veyra.mobile.model.OrchardSettings
import dev.sfg.veyra.mobile.ui.theme.CanopyColors
import dev.sfg.veyra.mobile.ui.theme.VeyraCyber

/**
 * Interactive Signal Path inspector showing Source -> Veyra DSP -> Physical Output.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSignalPathSheet(
    open: Boolean,
    onDismiss: () -> Unit,
    sourceFormat: String,
    bitrateKbps: Int,
    output: AudioOutput,
    settings: OrchardSettings,
) {
    if (!open) return
    val isCyberpunk = LocalCyberpunkTheme.current
    val capabilities = rememberAudioHardwareCapabilities().value
    val effectiveProfile = when (settings.equalizerConfig.outputProfile) {
        AudioOutputProfile.AUTO -> if (output.isHeadphoneLike) AudioOutputProfile.HEADPHONES else AudioOutputProfile.SPEAKERS
        else -> settings.equalizerConfig.outputProfile
    }
    val adaptation = AudioAdaptationEngine.resolve(settings.equalizerConfig, effectiveProfile, capabilities)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isCyberpunk) VeyraCyber.surface else Color(0xFF16132E),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Ruta de Señal (Audio Path)",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = CanopyColors.Text,
                )
                StatusPillBadge(
                    label = when {
                        capabilities.isHiResCapable && capabilities.hasDolbyAtmos -> "HI-RES • ATMOS"
                        capabilities.isHiResCapable -> "HI-RES"
                        capabilities.hasDolbyAtmos -> "DOLBY ATMOS"
                        bitrateKbps > 320 || sourceFormat.contains("FLAC", true) -> "LOSSLESS"
                        else -> "HI-FI"
                    },
                    status = StatusPillTone.ACTIVE,
                    size = StatusPillSize.SM,
                )
            }
            Spacer(Modifier.height(16.dp))

            val sourceDesc = buildString {
                append(sourceFormat.ifBlank { "Stream AAC/Opus" })
                if (bitrateKbps > 0) append(" • $bitrateKbps kbps")
            }
            SignalStageNode(
                icon = Icons.Rounded.MusicNote,
                title = "1. Fuente de Audio",
                detail = sourceDesc,
                active = true,
                isCyberpunk = isCyberpunk,
            )

            SignalConnector(isCyberpunk)

            val eq = settings.equalizerConfig
            val dspParts = buildList {
                if (effectiveProfile == AudioOutputProfile.PURE) {
                    add("Bit-Direct Puro (Bypass DSP)")
                } else {
                    if (eq.enabled) {
                        add(if (eq.eqMode == "PARAMETRIC") "PEQ Pro 10B" else "Orfanidis EQ 10B (${eq.presetId})")
                    }
                    if (eq.replayGainEnabled) add("ReplayGain (-14 LUFS)")
                    if (adaptation.allowVeyraSpatial && eq.clampedSpatialWidth > 0.01f) {
                        add("Espacial 3D (${(eq.clampedSpatialWidth * 100).toInt()}%)")
                    } else if (eq.spatialEnabled && capabilities.systemSpatialActive) {
                        add("Espacial 3D en pausa (delegado al sistema)")
                    }
                    if (adaptation.allowVeyraCrossfeed) {
                        add("Crossfeed Pro (${eq.crossfeedPreset})")
                    }
                    if (eq.nightModeEnabled) add("Modo Nocturno DRC")
                    if (eq.limiterEnabled) add("Lookahead Limiter")
                    if (eq.clampedSubBassExciter > 0.01f) {
                        add("Sub-Bass Exciter (${(eq.clampedSubBassExciter * 100).toInt()}%)")
                    }
                    if (eq.clampedTubeWarmth > 0.01f) {
                        add("Tube Warmth 2x (${(eq.clampedTubeWarmth * 100).toInt()}%)")
                    }
                    if (eq.clampedDynamicClarity > 0.01f) {
                        add("Claridad Dinámica (${(eq.clampedDynamicClarity * 100).toInt()}%)")
                    }
                    if (eq.firImpulseId != "off" && eq.firImpulseId.isNotBlank()) {
                        val firName = if (eq.firImpulseId == "custom") {
                            eq.customFirName.ifBlank { "Custom IR" }
                        } else {
                            dev.sfg.veyra.mobile.playback.FirImpulseKernels.FIR_PRESETS
                                .firstOrNull { it.first == eq.firImpulseId }?.second ?: eq.firImpulseId
                        }
                        add("Convolver FIR ($firName)")
                    }
                    if (eq.monoFold) add("Mono")
                    if (kotlin.math.abs(eq.clampedBalance) > 0.01f) {
                        val b = (eq.clampedBalance * 100).toInt()
                        add(if (b < 0) "Balance L ${-b}%" else "Balance R $b%")
                    }
                    if (eq.enabled || eq.replayGainEnabled || eq.nightModeEnabled ||
                        adaptation.allowVeyraSpatial || adaptation.allowVeyraCrossfeed ||
                        eq.clampedSubBassExciter > 0.01f || eq.clampedTubeWarmth > 0.01f ||
                        eq.clampedDynamicClarity > 0.01f || eq.firImpulseId != "off"
                    ) {
                        add("64-bit Float + TPDF Dither")
                    }
                    if (settings.volumeNormalizationEnabled) add("Normalización")
                    if (settings.crossfadeEnabled && settings.smartCrossfade) add("Smart Crossfade WSOLA")
                }
            }
            SignalStageNode(
                icon = Icons.Rounded.Tune,
                title = "2. Procesamiento DSP Veyra (${effectiveProfile.name})",
                detail = buildString {
                    append(if (dspParts.isEmpty()) "Bit-Direct (Sin procesamiento adicional)" else dspParts.joinToString(" • "))
                    if (eq.adaptiveHardwareTuning) append("\n${adaptation.reason}")
                },
                active = dspParts.isNotEmpty(),
                isCyberpunk = isCyberpunk,
            )

            SignalConnector(isCyberpunk)

            val techLabel = capabilities.primaryTechLabel()
            SignalStageNode(
                icon = Icons.Rounded.Headphones,
                title = "3. Salida Física y Tecnología",
                detail = buildString {
                    append("${output.name} (${output.type.name.replace('_', ' ')})")
                    if (techLabel.isNotBlank()) append("\n$techLabel")
                    if (capabilities.dolbyAtmosInstalled && !capabilities.hasDolbyAtmos) {
                        append("\nDolby Atmos del teléfono: inactivo")
                    }
                    if (capabilities.immersiveLevel.isNotBlank()) append(" • ${capabilities.immersiveLevel}")
                },
                active = true,
                isCyberpunk = isCyberpunk,
            )
        }
    }
}

@Composable
private fun SignalStageNode(
    icon: ImageVector,
    title: String,
    detail: String,
    active: Boolean,
    isCyberpunk: Boolean,
) {
    val shape = if (isCyberpunk) VeyraCyber.shape else RoundedCornerShape(14.dp)
    val accent = if (isCyberpunk) VeyraCyber.cyan else Color(0xFF38BDF8)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isCyberpunk) VeyraCyber.surfaceAlt else Color.White.copy(alpha = 0.08f))
            .border(
                BorderStroke(
                    if (isCyberpunk) VeyraCyber.borderWidth else 1.dp,
                    if (active) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f),
                ),
                shape,
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(if (isCyberpunk) VeyraCyber.shape else CircleShape)
                .background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = CanopyColors.Text)
            Spacer(Modifier.height(2.dp))
            Text(detail, style = MaterialTheme.typography.bodySmall, color = CanopyColors.Muted)
        }
    }
}

@Composable
private fun rememberSystemSpatializerLabel(): String {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) return ""
    val context = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember(context) {
        val am = context.getSystemService(android.content.Context.AUDIO_SERVICE) as? android.media.AudioManager
        val sp = am?.spatializer
        if (sp != null && sp.isEnabled && sp.isAvailable) "Spatializer activo" else ""
    }
}

@Composable
private fun SignalConnector(isCyberpunk: Boolean) {
    Box(
        modifier = Modifier
            .padding(start = 32.dp)
            .width(2.dp)
            .height(14.dp)
            .background(if (isCyberpunk) VeyraCyber.acidYellow else Color(0xFF8B5CF6).copy(alpha = 0.65f)),
    )
}

/**
 * Ultra-compact single-line micro-capsule announcing detected audio tech & DSP adaptation.
 */
@Composable
fun AudioHardwareNoticePill(
    visible: Boolean,
    message: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible && message.isNotBlank(),
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { -it / 2 },
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { -it / 2 },
        modifier = modifier,
    ) {
        val isCyberpunk = LocalCyberpunkTheme.current
        val shape = if (isCyberpunk) VeyraCyber.shape else RoundedCornerShape(999.dp)
        val accent = if (isCyberpunk) VeyraCyber.cyan else Color(0xFF38BDF8)
        androidx.compose.material3.Surface(
            onClick = onClick,
            shape = shape,
            color = if (isCyberpunk) VeyraCyber.surface.copy(alpha = 0.94f) else Color(0xD9100E24),
            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
            shadowElevation = 4.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = androidx.compose.ui.unit.TextUnit(10.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                    ),
                    color = CanopyColors.Text.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}

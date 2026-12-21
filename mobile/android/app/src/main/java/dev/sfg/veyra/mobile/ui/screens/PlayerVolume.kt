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

package dev.sfg.veyra.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.sfg.veyra.connect.R
import dev.sfg.veyra.mobile.audio.rememberSystemVolume
import dev.sfg.veyra.mobile.ui.components.LocalCyberpunkTheme
import dev.sfg.veyra.mobile.ui.theme.VeyraCyber
import dev.sfg.veyra.mobile.ui.theme.VeyraSize
import dev.sfg.veyra.mobile.ui.tv.tvFocusable
import kotlin.math.roundToInt

/** Thickness of the volume track line. */
private val TRACK_HEIGHT = 5.dp

/**
 * Deslizador interactivo de volumen del dispositivo, enlazado en tiempo real con el volumen
 * de medios del sistema Android, o que controla el volumen de un dispositivo Veyra Connect
 * remoto cuando el destino es reproducción remota.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceVolumeSlider(
    enabled: Boolean,
    isRemote: Boolean = false,
    remoteVolume: Float = 1f,
    onRemoteVolumeChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isCyberpunk = LocalCyberpunkTheme.current
    val isTv = dev.sfg.veyra.mobile.ui.tv.LocalIsTv.current
    val systemVolume = rememberSystemVolume()
    val sliderInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isSliderFocused by sliderInteractionSource.collectIsFocusedAsState()
    var draggingVolume by remember { mutableStateOf<Float?>(null) }
    val displayVolume = draggingVolume ?: if (isRemote) remoteVolume else systemVolume.volume.toFloat()
    val tint = if (isCyberpunk) {
        VeyraCyber.cyan.copy(alpha = if (enabled) 0.90f else 0.30f)
    } else {
        Color.White.copy(alpha = if (enabled) 0.70f else 0.25f)
    }
    val minVal = if (isRemote) 0f else systemVolume.minVolume.toFloat()
    val maxVal = if (isRemote) 1f else systemVolume.maxVolume.toFloat()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(VeyraSize.touchTarget)
                .clip(CircleShape)
                .then(
                    if (isTv) {
                        Modifier.tvFocusable(
                            shape = CircleShape,
                            scale = 1.12f,
                            enabled = enabled,
                            onClick = {
                                if (isRemote) onRemoteVolumeChange(0f) else systemVolume.mute()
                            },
                        )
                    } else {
                        Modifier.clickable(enabled = enabled) {
                            if (isRemote) onRemoteVolumeChange(0f) else systemVolume.mute()
                        }
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeMute,
                contentDescription = stringResource(R.string.playerx_mute_cd),
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Slider(
            value = displayVolume.coerceIn(minVal, maxVal),
            onValueChange = { next ->
                draggingVolume = next
                if (isRemote) {
                    onRemoteVolumeChange(next.coerceIn(0f, 1f))
                } else {
                    systemVolume.setVolume(next.roundToInt())
                }
            },
            onValueChangeFinished = {
                draggingVolume = null
            },
            valueRange = minVal..maxVal,
            enabled = enabled,
            interactionSource = sliderInteractionSource,
            thumb = {
                if (isTv && isSliderFocused) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.dp, dev.sfg.veyra.mobile.ui.theme.CanopyColors.SecondaryAccent, CircleShape),
                    )
                } else {
                    Box(Modifier.size(0.dp))
                }
            },
            track = { sliderState ->
                val rangeSpan = (sliderState.valueRange.endInclusive - sliderState.valueRange.start).coerceAtLeast(1f)
                val fraction = ((sliderState.value - sliderState.valueRange.start) / rangeSpan).coerceIn(0f, 1f)
                // Canal empotrado neumórfico con degradado interior
                val grooveShape = if (isCyberpunk) VeyraCyber.shape else RoundedCornerShape(percent = 50)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(grooveShape)
                        .background(if (isCyberpunk) VeyraCyber.ink else Color(0xFF090D18))
                        .border(
                            if (isCyberpunk) 1.5.dp else 1.dp,
                            if (isCyberpunk) {
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(VeyraCyber.cyan.copy(alpha = 0.55f), VeyraCyber.cyan.copy(alpha = 0.55f)),
                                )
                            } else {
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.75f), Color.White.copy(alpha = 0.08f)),
                                )
                            },
                            grooveShape,
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (fraction > 0.001f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .fillMaxHeight()
                                .clip(grooveShape)
                                .background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        if (isCyberpunk) {
                                            listOf(
                                                VeyraCyber.cyan.copy(alpha = if (enabled) 0.95f else 0.40f),
                                                VeyraCyber.cyan.copy(alpha = if (enabled) 1.0f else 0.45f),
                                            )
                                        } else {
                                            listOf(
                                                Color(0xFF1E6CEB).copy(alpha = if (enabled) 0.90f else 0.40f),
                                                Color(0xFF38BDF8).copy(alpha = if (enabled) 1.0f else 0.45f),
                                            )
                                        },
                                    ),
                                ),
                        )
                    }
                }
            },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White.copy(alpha = 0.85f),
                inactiveTrackColor = Color.White.copy(alpha = 0.20f),
            ),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .height(24.dp)
                .then(
                    if (isTv && isSliderFocused) {
                        Modifier.border(
                            1.5.dp,
                            dev.sfg.veyra.mobile.ui.theme.CanopyColors.SecondaryAccent,
                            RoundedCornerShape(8.dp),
                        )
                    } else {
                        Modifier
                    }
                )
                .onPreviewKeyEvent { keyEvent ->
                    if (!isTv || !enabled || keyEvent.nativeKeyEvent.action != android.view.KeyEvent.ACTION_DOWN) {
                        return@onPreviewKeyEvent false
                    }
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (isRemote) onRemoteVolumeChange((remoteVolume - 0.08f).coerceAtLeast(0f))
                            else systemVolume.setVolume((systemVolume.volume - 1).coerceAtLeast(systemVolume.minVolume))
                            true
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (isRemote) onRemoteVolumeChange((remoteVolume + 0.08f).coerceAtMost(1f))
                            else systemVolume.setVolume((systemVolume.volume + 1).coerceAtMost(systemVolume.maxVolume))
                            true
                        }
                        else -> false
                    }
                },
        )
        Box(
            modifier = Modifier
                .size(VeyraSize.touchTarget)
                .clip(CircleShape)
                .then(
                    if (isTv) {
                        Modifier.tvFocusable(
                            shape = CircleShape,
                            scale = 1.12f,
                            enabled = enabled,
                            onClick = {
                                if (isRemote) onRemoteVolumeChange((remoteVolume + 0.1f).coerceAtMost(1f))
                                else systemVolume.stepUp()
                            },
                        )
                    } else {
                        Modifier.clickable(enabled = enabled) {
                            if (isRemote) onRemoteVolumeChange((remoteVolume + 0.1f).coerceAtMost(1f))
                            else systemVolume.stepUp()
                        }
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = stringResource(R.string.playerx_volume_up_cd),
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

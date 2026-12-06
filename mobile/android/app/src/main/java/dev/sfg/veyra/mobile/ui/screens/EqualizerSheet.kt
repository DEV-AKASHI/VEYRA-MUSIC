package dev.sfg.veyra.mobile.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sfg.veyra.connect.R
import dev.sfg.veyra.mobile.model.AudioOutputProfile
import dev.sfg.veyra.mobile.model.EQ_BANDS
import dev.sfg.veyra.mobile.model.EQ_PRESETS
import dev.sfg.veyra.mobile.model.EqualizerConfig
import dev.sfg.veyra.mobile.model.OrchardSettings
import dev.sfg.veyra.mobile.ui.scroll.orchardVerticalScroll as verticalScroll
import dev.sfg.veyra.mobile.ui.theme.CanopyColors
import dev.sfg.veyra.mobile.ui.theme.LocalAccent
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
private fun presetLabel(presetId: String): String {
    val resId = when (presetId) {
        "flat" -> R.string.eq_preset_flat
        "bass_boost" -> R.string.eq_preset_bass_boost
        "electronic" -> R.string.eq_preset_electronic
        "rock" -> R.string.eq_preset_rock
        "vocal" -> R.string.eq_preset_vocal
        "acoustic" -> R.string.eq_preset_acoustic
        "bright" -> R.string.eq_preset_bright
        "hiphop" -> R.string.eq_preset_hiphop
        "pop" -> R.string.eq_preset_pop
        "classical" -> R.string.eq_preset_classical
        "rnb" -> R.string.eq_preset_rnb
        else -> null
    }
    return if (resId != null) stringResource(resId) else (EQ_PRESETS.find { it.id == presetId }?.label ?: stringResource(R.string.eq_custom))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EqualizerRow(settings: OrchardSettings, onSettings: (OrchardSettings) -> Unit) {
    var showSheet by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showSheet = true
            }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(Modifier.weight(1f).padding(end = 14.dp)) {
            Text(
                stringResource(R.string.eq_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = CanopyColors.Text,
            )
            Text(
                if (settings.equalizerConfig.enabled) {
                    stringResource(R.string.eq_enabled_format, presetLabel(settings.equalizerConfig.presetId))
                } else {
                    stringResource(R.string.eq_disabled)
                },
                color = CanopyColors.Muted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        dev.sfg.veyra.mobile.ui.components.NeumorphicSwitch(
            checked = settings.equalizerConfig.enabled,
            onCheckedChange = { 
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSettings(settings.copy(
                    equalizerConfig = settings.equalizerConfig.copy(enabled = it)
                )) 
            },
        )
    }

    if (showSheet) {
        EqualizerModalSheet(
            open = showSheet,
            onDismiss = { showSheet = false },
            config = settings.equalizerConfig,
            onConfigChange = { newConfig ->
                onSettings(settings.copy(equalizerConfig = newConfig))
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerModalSheet(
    open: Boolean,
    onDismiss: () -> Unit,
    config: EqualizerConfig,
    onConfigChange: (EqualizerConfig) -> Unit,
) {
    if (!open) return
    val isCyberpunk = dev.sfg.veyra.mobile.ui.components.LocalCyberpunkTheme.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isCyberpunk) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.surface else Color(0xFF131B2B),
        shape = if (isCyberpunk) RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        EqualizerContent(
            config = config,
            onConfigChange = onConfigChange,
        )
    }
}

/** Monitor visual de la curva de respuesta paramétrica de 10 bandas de Veyra Music. */
@Composable
private fun EqualizerResponseMonitor(
    config: EqualizerConfig,
    modifier: Modifier = Modifier,
) {
    val isCyberpunk = dev.sfg.veyra.mobile.ui.components.LocalCyberpunkTheme.current
    val monitorShape = if (isCyberpunk) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else RoundedCornerShape(16.dp)
    val cardBrush = remember(isCyberpunk) {
        if (isCyberpunk) {
            Brush.verticalGradient(listOf(dev.sfg.veyra.mobile.ui.theme.VeyraCyber.canvas, dev.sfg.veyra.mobile.ui.theme.VeyraCyber.ink))
        } else {
            Brush.verticalGradient(listOf(Color(0xFF0F1624), Color(0xFF090D15)))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(monitorShape)
            .background(cardBrush, monitorShape)
            .border(
                BorderStroke(
                    if (isCyberpunk) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.borderWidth else 1.dp,
                    if (isCyberpunk) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.cyan.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f),
                ),
                monitorShape,
            )
            .padding(top = 10.dp, bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF38BDF8))
                )
                Text(
                    text = "PARAMETRIC EQ MONITOR",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = Color(0xFF94A3B8),
                    letterSpacing = 1.sp,
                )
            }
            Text(
                text = "${if (config.preampDb > 0) "+" else ""}${config.preampDb.roundToInt()} dB PREAMP",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = Color(0xFF38BDF8),
                letterSpacing = 0.8.sp,
            )
        }

        val eqPath = remember { Path() }
        val eqFillPath = remember { Path() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .padding(horizontal = 12.dp)
        ) {
            val w = size.width
            val h = size.height
            val padX = 14.dp.toPx()
            val padY = 8.dp.toPx()
            val availW = w - 2 * padX
            val availH = h - 2 * padY
            val baselineY = padY + availH * 0.5f

            // Líneas guía horizontales
            drawLine(
                color = Color.White.copy(alpha = 0.12f),
                start = Offset(padX, baselineY),
                end = Offset(w - padX, baselineY),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = Color.White.copy(alpha = 0.04f),
                start = Offset(padX, baselineY - availH * 0.45f),
                end = Offset(w - padX, baselineY - availH * 0.45f),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = Color.White.copy(alpha = 0.04f),
                start = Offset(padX, baselineY + availH * 0.45f),
                end = Offset(w - padX, baselineY + availH * 0.45f),
                strokeWidth = 1.dp.toPx()
            )

            // Puntos de las 10 bandas
            val activeGains = if (config.eqMode == "PARAMETRIC") {
                config.clampedPeqBands.map { it.clampedGainDb }
            } else {
                config.clampedGains
            }
            val points = (0 until 10).map { i ->
                val x = padX + i * (availW / 9f)
                val gain = (activeGains.getOrElse(i) { 0f } + config.clampedPreampDb * 0.35f).coerceIn(-12f, 12f)
                val y = baselineY - (gain / 12f) * (availH * 0.45f)
                Offset(x, y)
            }

            // Líneas verticales de frecuencia
            for (pt in points) {
                drawLine(
                    color = Color.White.copy(alpha = 0.04f),
                    start = Offset(pt.x, padY),
                    end = Offset(pt.x, h - padY),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Spline cúbico continuo
            eqPath.reset()
            eqFillPath.reset()
            eqPath.moveTo(points[0].x, points[0].y)
            eqFillPath.moveTo(points[0].x, baselineY)
            eqFillPath.lineTo(points[0].x, points[0].y)

            for (i in 0 until points.size - 1) {
                val p0 = points.getOrElse(i - 1) { points[i] }
                val p1 = points[i]
                val p2 = points[i + 1]
                val p3 = points.getOrElse(i + 2) { p2 }

                val cp1x = p1.x + (p2.x - p0.x) / 6f
                val cp1y = p1.y + (p2.y - p0.y) / 6f
                val cp2x = p2.x - (p3.x - p1.x) / 6f
                val cp2y = p2.y - (p3.y - p1.y) / 6f

                eqPath.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
                eqFillPath.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
            }
            eqFillPath.lineTo(points.last().x, baselineY)
            eqFillPath.close()

            // Relleno degradado bajo la curva
            drawPath(
                path = eqFillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.28f),
                        Color(0xFF1E6CEB).copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    startY = padY,
                    endY = baselineY
                )
            )

            // Trazo de la curva de respuesta
            drawPath(
                path = eqPath,
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF1E6CEB), Color(0xFF38BDF8))
                ),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Nodos luminosos en cada frecuencia
            for (pt in points) {
                drawCircle(Color(0xFF38BDF8).copy(alpha = 0.35f), radius = 4.5.dp.toPx(), center = pt)
                drawCircle(Color(0xFF38BDF8), radius = 2.8.dp.toPx(), center = pt)
                drawCircle(Color.White, radius = 1.4.dp.toPx(), center = pt)
            }
        }

        // Etiquetas de frecuencias
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EQ_BANDS.forEach { band ->
                Text(
                    text = band.label,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF64748B),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EqualizerContent(config: EqualizerConfig, onConfigChange: (EqualizerConfig) -> Unit) {
    val haptics = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            stringResource(R.string.eq_sheet_title),
            style = MaterialTheme.typography.headlineMedium,
            color = CanopyColors.Text,
            modifier = Modifier.padding(bottom = 14.dp)
        )

        // Visualizador paramétrico
        EqualizerResponseMonitor(config = config)

        Spacer(Modifier.height(16.dp))

        // Perfil acústico y Espacial 3D
        VeyraProDspControls(config = config, onConfigChange = onConfigChange)

        Spacer(Modifier.height(16.dp))

        // Carrusel horizontal de preajustes con píldoras neumórficas
        Text(
            text = "PRESETS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            ),
            color = CanopyColors.Muted,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(EQ_PRESETS.size) { index ->
                val preset = EQ_PRESETS[index]
                val isSelected = config.presetId == preset.id
                val isCyberEq = dev.sfg.veyra.mobile.ui.components.LocalCyberpunkTheme.current
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onConfigChange(
                            config.copy(
                                presetId = preset.id,
                                gains = preset.gains
                            )
                        )
                    },
                    shape = if (isCyberEq) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else CircleShape,
                    color = if (isCyberEq) {
                        if (isSelected) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.acidYellow else dev.sfg.veyra.mobile.ui.theme.VeyraCyber.surface
                    } else {
                        if (isSelected) Color(0xFF7C3AED).copy(alpha = 0.36f) else Color.White.copy(alpha = 0.08f)
                    },
                    border = BorderStroke(
                        if (isCyberEq) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.borderWidth else 1.dp,
                        if (isCyberEq) {
                            if (isSelected) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.ink else dev.sfg.veyra.mobile.ui.theme.VeyraCyber.cyan.copy(alpha = 0.55f)
                        } else {
                            if (isSelected) Color(0xFF38BDF8).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.18f)
                        },
                    ),
                    modifier = Modifier.height(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text(
                            text = presetLabel(preset.id),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isCyberEq) {
                                if (isSelected) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.ink else dev.sfg.veyra.mobile.ui.theme.VeyraCyber.text
                            } else {
                                if (isSelected) Color.White else Color(0xFF94A3B8)
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Preamp Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.eq_preamp, config.preampDb.roundToInt()), color = CanopyColors.Text)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            ) {
                Text(
                    text = "${if (config.preampDb > 0) "+" else ""}${config.preampDb.roundToInt()} dB",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (config.preampDb != 0f) Color(0xFF38BDF8) else CanopyColors.Muted,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = config.preampDb,
            onValueChange = { 
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfigChange(config.copy(preampDb = it, presetId = "custom"))
            },
            valueRange = EqualizerConfig.MIN_PREAMP_DB..EqualizerConfig.MAX_PREAMP_DB,
            colors = SliderDefaults.colors(
                thumbColor = LocalAccent.current,
                activeTrackColor = LocalAccent.current,
                inactiveTrackColor = CanopyColors.Canvas
            )
        )

        Spacer(Modifier.height(12.dp))
        
        // Bass Boost Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.eq_bass_boost, (config.bassBoost * 100).roundToInt()), color = CanopyColors.Text)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            ) {
                Text(
                    text = "${(config.bassBoost * 100).roundToInt()}%",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (config.bassBoost > 0) Color(0xFF38BDF8) else CanopyColors.Muted,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = config.bassBoost,
            onValueChange = { 
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfigChange(config.copy(bassBoost = it, presetId = "custom"))
            },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = LocalAccent.current,
                activeTrackColor = LocalAccent.current,
                inactiveTrackColor = CanopyColors.Canvas
            )
        )

        Spacer(Modifier.height(20.dp))

        val isCyberMode = dev.sfg.veyra.mobile.ui.components.LocalCyberpunkTheme.current
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (config.eqMode == "PARAMETRIC") "PEQ PRO (PARAMÉTRICO)" else "10-BAND GRAPHIC EQ",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                ),
                color = CanopyColors.Muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("GRAPHIC" to "Gráfico 10B", "PARAMETRIC" to "PEQ Pro").forEach { (modeKey, modeLabel) ->
                    val selected = config.eqMode == modeKey
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onConfigChange(config.copy(enabled = true, eqMode = modeKey))
                        },
                        shape = if (isCyberMode) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else CircleShape,
                        color = if (selected) LocalAccent.current.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, if (selected) LocalAccent.current else Color.White.copy(alpha = 0.16f)),
                    ) {
                        Text(
                            text = modeLabel,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else CanopyColors.Muted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        if (config.eqMode == "PARAMETRIC") {
            ParametricEqEditor(config = config, onConfigChange = onConfigChange)
        } else {
            // 10 Band EQ Sliders
            EQ_BANDS.forEachIndexed { index, band ->
                val gain = config.clampedGains.getOrNull(index) ?: 0f
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                ) {
                    Text(
                        text = band.label,
                        color = CanopyColors.Text,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        modifier = Modifier.width(42.dp),
                        textAlign = TextAlign.End
                    )
                    Spacer(Modifier.width(12.dp))
                    Slider(
                        value = gain,
                        onValueChange = { newGain ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val newGains = config.gains.toMutableList()
                            if (newGains.size < 10) {
                                newGains.addAll(List(10 - newGains.size) { 0f })
                            }
                            newGains[index] = newGain
                            onConfigChange(config.copy(gains = newGains, presetId = "custom"))
                        },
                        valueRange = EqualizerConfig.MIN_GAIN_DB..EqualizerConfig.MAX_GAIN_DB,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = LocalAccent.current,
                            activeTrackColor = LocalAccent.current,
                            inactiveTrackColor = CanopyColors.Canvas
                        )
                    )
                    Spacer(Modifier.width(12.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.width(54.dp)
                    ) {
                        Text(
                            text = "${if (gain > 0) "+" else ""}${gain.roundToInt()} dB",
                            color = when {
                                gain > 0 -> Color(0xFF38BDF8)
                                gain < 0 -> Color(0xFF94A3B8)
                                else -> CanopyColors.Muted
                            },
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun VeyraProDspControls(
    config: EqualizerConfig,
    onConfigChange: (EqualizerConfig) -> Unit,
) {
    val isCyber = dev.sfg.veyra.mobile.ui.components.LocalCyberpunkTheme.current
    val haptics = LocalHapticFeedback.current
    val shape = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else RoundedCornerShape(16.dp)
    val surfaceColor = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.surface else Color.White.copy(alpha = 0.06f)
    val borderColor = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.cyan.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surfaceColor, shape)
            .border(BorderStroke(if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.borderWidth else 1.dp, borderColor), shape)
            .padding(14.dp),
    ) {
        Text(
            text = stringResource(R.string.dsp_profile_title).uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.9.sp,
            ),
            color = CanopyColors.Muted,
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val profiles = listOf(
                AudioOutputProfile.AUTO to stringResource(R.string.dsp_profile_auto),
                AudioOutputProfile.HEADPHONES to stringResource(R.string.dsp_profile_headphones),
                AudioOutputProfile.SPEAKERS to stringResource(R.string.dsp_profile_speakers),
                AudioOutputProfile.PURE to stringResource(R.string.dsp_profile_pure),
            )
            profiles.forEach { (profile, label) ->
                val selected = config.outputProfile == profile
                val chipShape = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else CircleShape
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onConfigChange(config.copy(outputProfile = profile))
                    },
                    shape = chipShape,
                    color = if (isCyber) {
                        if (selected) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.acidYellow else dev.sfg.veyra.mobile.ui.theme.VeyraCyber.canvas
                    } else {
                        if (selected) Color(0xFF7C3AED).copy(alpha = 0.36f) else Color.White.copy(alpha = 0.08f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (selected) LocalAccent.current else Color.White.copy(alpha = 0.16f),
                    ),
                    modifier = Modifier.weight(1f).height(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isCyber && selected) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.ink else if (selected) Color.White else CanopyColors.Muted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = stringResource(R.string.dsp_spatial_3d),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = CanopyColors.Text,
                )
                Text(
                    text = stringResource(R.string.dsp_spatial_3d_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = CanopyColors.Muted,
                )
            }
            dev.sfg.veyra.mobile.ui.components.NeumorphicSwitch(
                checked = config.spatialEnabled,
                onCheckedChange = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onConfigChange(config.copy(spatialEnabled = it))
                },
            )
        }

        if (config.spatialEnabled) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.dsp_spatial_width, (config.clampedSpatialWidth * 100).roundToInt()),
                style = MaterialTheme.typography.labelMedium,
                color = CanopyColors.Text,
            )
            Slider(
                value = config.clampedSpatialWidth,
                onValueChange = { onConfigChange(config.copy(spatialWidth = it)) },
                valueRange = 0.1f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = LocalAccent.current,
                    activeTrackColor = LocalAccent.current,
                    inactiveTrackColor = CanopyColors.Canvas,
                ),
            )
        }

        Spacer(Modifier.height(14.dp))
        DspSwitchRow(
            title = stringResource(R.string.dsp_auto_headroom),
            description = stringResource(R.string.dsp_auto_headroom_desc),
            checked = config.autoHeadroom,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfigChange(config.copy(autoHeadroom = it))
            },
        )
        Spacer(Modifier.height(14.dp))
        DspSwitchRow(
            title = "Adaptación inteligente por hardware",
            description = "Evita duplicar Dolby Atmos / Spatializer y ajusta el DSP según LDAC, aptX o USB-DAC",
            checked = config.adaptiveHardwareTuning,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfigChange(config.copy(adaptiveHardwareTuning = it))
            },
        )
        Spacer(Modifier.height(14.dp))
        DspSwitchRow(
            title = "AutoEQ por modelo de audífono",
            description = "Aplica curva Harman u Oficial automáticamente al detectar QCY, Sony, Apple, Samsung, Nothing, Bose, etc.",
            checked = config.autoEqModelMatch,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfigChange(config.copy(autoEqModelMatch = it))
            },
        )
        Spacer(Modifier.height(10.dp))
        var showHeadphonePicker by remember { mutableStateOf(false) }
        val activeHp = remember(config.headphoneProfileId, config.presetId) {
            dev.sfg.veyra.mobile.audio.AutoEqCatalog.findById(config.headphoneProfileId)
                ?: dev.sfg.veyra.mobile.audio.AutoEqCatalog.findById(config.presetId)
        }
        val activeStyle = if (config.headphoneCurveStyle == "OFFICIAL") {
            dev.sfg.veyra.mobile.audio.HeadphoneCurveStyle.OFFICIAL_SIGNATURE
        } else {
            dev.sfg.veyra.mobile.audio.HeadphoneCurveStyle.AUTOEQ_HARMAN
        }
        OutlinedButton(
            onClick = { showHeadphonePicker = true },
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, LocalAccent.current.copy(alpha = 0.45f)),
            shape = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else RoundedCornerShape(12.dp),
        ) {
            Text(
                text = if (config.headphoneProfileId.isNotBlank() && activeHp != null) {
                    "Audífonos: ${activeHp.displayName} (Manual)"
                } else if (activeHp != null) {
                    "Audífonos: ${activeHp.displayName} (Auto)"
                } else {
                    "Elegir perfil oficial / AutoEQ (${dev.sfg.veyra.mobile.audio.AutoEqCatalog.profiles.size} modelos)"
                },
                style = MaterialTheme.typography.labelMedium,
                color = CanopyColors.Text,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val styles = listOf(
                "HARMAN" to "AutoEQ Harman",
                "OFFICIAL" to "Firma Oficial",
            )
            styles.forEach { (key, label) ->
                val selected = config.headphoneCurveStyle == key
                val styleEnum = if (key == "OFFICIAL") {
                    dev.sfg.veyra.mobile.audio.HeadphoneCurveStyle.OFFICIAL_SIGNATURE
                } else {
                    dev.sfg.veyra.mobile.audio.HeadphoneCurveStyle.AUTOEQ_HARMAN
                }
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val updated = if (activeHp != null) {
                            config.copy(
                                enabled = true,
                                headphoneCurveStyle = key,
                                presetId = activeHp.id,
                                gains = activeHp.gainsFor(styleEnum),
                            )
                        } else {
                            config.copy(headphoneCurveStyle = key)
                        }
                        onConfigChange(updated)
                    },
                    shape = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else CircleShape,
                    color = if (selected) LocalAccent.current.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, if (selected) LocalAccent.current else Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.weight(1f).height(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else CanopyColors.Muted,
                        )
                    }
                }
            }
        }
        if (showHeadphonePicker) {
            HeadphoneProfilePickerDialog(
                selectedProfileId = config.headphoneProfileId,
                curveStyle = activeStyle,
                onSelect = { chosen ->
                    showHeadphonePicker = false
                    if (chosen == null) {
                        onConfigChange(config.copy(headphoneProfileId = "", autoEqModelMatch = true))
                    } else {
                        onConfigChange(
                            config.copy(
                                enabled = true,
                                headphoneProfileId = chosen.id,
                                presetId = chosen.id,
                                gains = chosen.gainsFor(activeStyle),
                            ),
                        )
                    }
                },
                onDismiss = { showHeadphonePicker = false },
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = "Calidez de Bulbos (Tube Warmth): ${(config.clampedTubeWarmth * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = CanopyColors.Text,
        )
        Slider(
            value = config.clampedTubeWarmth,
            onValueChange = { onConfigChange(config.copy(tubeWarmth = it)) },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = LocalAccent.current,
                activeTrackColor = LocalAccent.current,
                inactiveTrackColor = CanopyColors.Canvas,
            ),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Claridad Dinámica (Detalle Transiente): ${(config.clampedDynamicClarity * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = CanopyColors.Text,
        )
        Slider(
            value = config.clampedDynamicClarity,
            onValueChange = { onConfigChange(config.copy(dynamicClarity = it)) },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = LocalAccent.current,
                activeTrackColor = LocalAccent.current,
                inactiveTrackColor = CanopyColors.Canvas,
            ),
        )
        Spacer(Modifier.height(10.dp))
        val context = LocalContext.current
        var irImportStatus by remember { mutableStateOf("") }
        val irLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val imported = dev.sfg.veyra.mobile.playback.CustomFirWavLoader.importFromUri(context, uri)
                if (imported != null) {
                    irImportStatus = "Cargado: ${imported.name} (${imported.pair.left.size} taps)"
                    onConfigChange(config.copy(firImpulseId = "custom", customFirName = imported.name))
                } else {
                    irImportStatus = "Formato no soportado (usa WAV/IRS PCM 16/24/32 o Float)"
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Convolver FIR (Impulso Acústico)",
                style = MaterialTheme.typography.labelMedium,
                color = CanopyColors.Text,
            )
            Surface(
                onClick = { irLauncher.launch(arrayOf("audio/wav", "audio/x-wav", "application/octet-stream", "*/*")) },
                shape = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else CircleShape,
                color = LocalAccent.current.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, LocalAccent.current.copy(alpha = 0.55f)),
            ) {
                Text(
                    text = "Importar .wav / .irs",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        if (irImportStatus.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(text = irImportStatus, fontSize = 10.sp, color = Color(0xFF38BDF8))
        }
        Spacer(Modifier.height(6.dp))
        val firOptions = remember(config.customFirName) {
            buildList {
                addAll(dev.sfg.veyra.mobile.playback.FirImpulseKernels.FIR_PRESETS)
                if (config.customFirName.isNotBlank() || dev.sfg.veyra.mobile.playback.FirImpulseKernels.hasCustomImpulse()) {
                    add("custom" to (config.customFirName.ifBlank { "Custom IR" }))
                }
            }
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(firOptions) { (firId, label) ->
                val selected = config.firImpulseId == firId
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onConfigChange(config.copy(firImpulseId = firId))
                    },
                    shape = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else CircleShape,
                    color = if (selected) LocalAccent.current.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, if (selected) LocalAccent.current else Color.White.copy(alpha = 0.14f)),
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else CanopyColors.Muted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        DspSwitchRow(
            title = "Crossfeed Pro (Binaural Audífonos)",
            description = "Reduce la fatiga en audífonos mezclando graves entre canales (BS2B, Chu Moy, Jan Meier o Custom)",
            checked = config.crossfeedEnabled,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfigChange(config.copy(crossfeedEnabled = it))
            },
        )
        if (config.crossfeedEnabled) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("BS2B" to "BS2B", "CHU_MOY" to "Chu Moy", "MEIER" to "Jan Meier", "CUSTOM" to "Custom").forEach { (key, label) ->
                    val selected = config.crossfeedPreset == key
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onConfigChange(config.copy(crossfeedPreset = key))
                        },
                        shape = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else CircleShape,
                        color = if (selected) LocalAccent.current.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, if (selected) LocalAccent.current else Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.weight(1f).height(30.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else CanopyColors.Muted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            if (config.crossfeedPreset == "CUSTOM") {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Corte Crossfeed: ${config.clampedCrossfeedCutoffHz.roundToInt()} Hz",
                    style = MaterialTheme.typography.labelSmall,
                    color = CanopyColors.Text,
                )
                Slider(
                    value = config.clampedCrossfeedCutoffHz,
                    onValueChange = { onConfigChange(config.copy(crossfeedCutoffHz = it)) },
                    valueRange = 500f..900f,
                    colors = SliderDefaults.colors(
                        thumbColor = LocalAccent.current,
                        activeTrackColor = LocalAccent.current,
                        inactiveTrackColor = CanopyColors.Canvas,
                    ),
                )
                Text(
                    text = "Nivel de mezcla: ${(config.clampedCrossfeedLevel * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = CanopyColors.Text,
                )
                Slider(
                    value = config.clampedCrossfeedLevel,
                    onValueChange = { onConfigChange(config.copy(crossfeedLevel = it)) },
                    valueRange = 0.05f..0.45f,
                    colors = SliderDefaults.colors(
                        thumbColor = LocalAccent.current,
                        activeTrackColor = LocalAccent.current,
                        inactiveTrackColor = CanopyColors.Canvas,
                    ),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        DspSwitchRow(
            title = "ReplayGain (-14 LUFS sin compresión)",
            description = "Nivela cada canción con ganancia estática EBU R128 sin aplastar el rango dinámico",
            checked = config.replayGainEnabled,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfigChange(config.copy(replayGainEnabled = it))
            },
        )
        Spacer(Modifier.height(12.dp))
        DspSwitchRow(
            title = "Modo Nocturno (DRC Inteligente)",
            description = "Eleva pasajes suaves y controla picos fuertes sin subir el ruido de fondo",
            checked = config.nightModeEnabled,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfigChange(config.copy(nightModeEnabled = it))
            },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Excitador armónico Sub-Bass: ${(config.clampedSubBassExciter * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = CanopyColors.Text,
        )
        Slider(
            value = config.clampedSubBassExciter,
            onValueChange = { onConfigChange(config.copy(subBassExciter = it)) },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = LocalAccent.current,
                activeTrackColor = LocalAccent.current,
                inactiveTrackColor = CanopyColors.Canvas,
            ),
        )
        Spacer(Modifier.height(10.dp))
        val balancePct = (config.clampedBalance * 100).roundToInt()
        Text(
            text = when {
                balancePct < -2 -> "Balance L/R: ${-balancePct}% Izquierda"
                balancePct > 2 -> "Balance L/R: $balancePct% Derecha"
                else -> "Balance L/R: Centrado"
            },
            style = MaterialTheme.typography.labelMedium,
            color = CanopyColors.Text,
        )
        Slider(
            value = config.clampedBalance,
            onValueChange = { onConfigChange(config.copy(balance = if (kotlin.math.abs(it) < 0.04f) 0f else it)) },
            valueRange = -1f..1f,
            colors = SliderDefaults.colors(
                thumbColor = LocalAccent.current,
                activeTrackColor = LocalAccent.current,
                inactiveTrackColor = CanopyColors.Canvas,
            ),
        )
        Spacer(Modifier.height(10.dp))
        DspSwitchRow(
            title = "Modo Mono limpio",
            description = "Suma L+R con ganancia compensada para usar un solo auricular",
            checked = config.monoFold,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfigChange(config.copy(monoFold = it))
            },
        )
        Spacer(Modifier.height(12.dp))
        DspSwitchRow(
            title = stringResource(R.string.dsp_loudness_contour),
            description = stringResource(R.string.dsp_loudness_contour_desc),
            checked = config.loudnessContour,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfigChange(config.copy(loudnessContour = it))
            },
        )
    }
}

@Composable
private fun ParametricEqEditor(
    config: EqualizerConfig,
    onConfigChange: (EqualizerConfig) -> Unit,
) {
    val isCyber = dev.sfg.veyra.mobile.ui.components.LocalCyberpunkTheme.current
    val haptics = LocalHapticFeedback.current
    var selectedIdx by remember { mutableIntStateOf(0) }
    val bands = config.clampedPeqBands
    val band = bands[selectedIdx.coerceIn(0, 9)]

    fun updateBand(updated: dev.sfg.veyra.mobile.model.PeqBand) {
        val next = bands.toMutableList()
        next[selectedIdx] = updated
        onConfigChange(config.copy(enabled = true, eqMode = "PARAMETRIC", peqBands = next, presetId = "custom"))
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
    ) {
        items(10) { i ->
            val b = bands[i]
            val selected = i == selectedIdx
            val active = kotlin.math.abs(b.clampedGainDb) > 0.05f
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedIdx = i
                },
                shape = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else RoundedCornerShape(10.dp),
                color = if (selected) LocalAccent.current.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.06f),
                border = BorderStroke(
                    1.dp,
                    if (selected) LocalAccent.current else if (active) Color(0xFF38BDF8).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.14f),
                ),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "B${i + 1}",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.White else CanopyColors.Text,
                    )
                    Text(
                        text = if (b.clampedFrequencyHz >= 1000f) "${String.format(java.util.Locale.US, "%.1f", b.clampedFrequencyHz / 1000f)}k" else "${b.clampedFrequencyHz.roundToInt()}",
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        color = CanopyColors.Muted,
                    )
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf("PEAKING" to "Peaking", "LOW_SHELF" to "Low Shelf", "HIGH_SHELF" to "High Shelf").forEach { (typeKey, label) ->
            val selected = band.filterType == typeKey
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    updateBand(band.copy(filterType = typeKey))
                },
                shape = if (isCyber) dev.sfg.veyra.mobile.ui.theme.VeyraCyber.shape else CircleShape,
                color = if (selected) LocalAccent.current.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f),
                border = BorderStroke(1.dp, if (selected) LocalAccent.current else Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.weight(1f).height(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else CanopyColors.Muted,
                    )
                }
            }
        }
    }

    // Logarithmic frequency slider: 20 Hz .. 20000 Hz
    val logMin = ln(20.0)
    val logMax = ln(20000.0)
    val freqNorm = ((ln(band.clampedFrequencyHz.toDouble()) - logMin) / (logMax - logMin)).toFloat().coerceIn(0f, 1f)
    Text(
        text = "Frecuencia: ${band.clampedFrequencyHz.roundToInt()} Hz",
        style = MaterialTheme.typography.labelMedium,
        color = CanopyColors.Text,
    )
    Slider(
        value = freqNorm,
        onValueChange = { t ->
            val hz = kotlin.math.exp(logMin + t.toDouble() * (logMax - logMin)).toFloat().coerceIn(20f, 20000f)
            updateBand(band.copy(frequencyHz = hz))
        },
        valueRange = 0f..1f,
        colors = SliderDefaults.colors(
            thumbColor = LocalAccent.current,
            activeTrackColor = LocalAccent.current,
            inactiveTrackColor = CanopyColors.Canvas,
        ),
    )

    Text(
        text = "Ganancia: ${if (band.clampedGainDb > 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", band.clampedGainDb)} dB",
        style = MaterialTheme.typography.labelMedium,
        color = CanopyColors.Text,
    )
    Slider(
        value = band.clampedGainDb,
        onValueChange = { updateBand(band.copy(gainDb = it)) },
        valueRange = EqualizerConfig.MIN_GAIN_DB..EqualizerConfig.MAX_GAIN_DB,
        colors = SliderDefaults.colors(
            thumbColor = LocalAccent.current,
            activeTrackColor = LocalAccent.current,
            inactiveTrackColor = CanopyColors.Canvas,
        ),
    )

    Text(
        text = "Factor Q (Ancho): ${String.format(java.util.Locale.US, "%.2f", band.clampedQ)}",
        style = MaterialTheme.typography.labelMedium,
        color = CanopyColors.Text,
    )
    Slider(
        value = band.clampedQ,
        onValueChange = { updateBand(band.copy(q = it)) },
        valueRange = 0.25f..12.0f,
        colors = SliderDefaults.colors(
            thumbColor = LocalAccent.current,
            activeTrackColor = LocalAccent.current,
            inactiveTrackColor = CanopyColors.Canvas,
        ),
    )
}

@Composable
private fun DspSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = CanopyColors.Text,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = CanopyColors.Muted,
            )
        }
        dev.sfg.veyra.mobile.ui.components.NeumorphicSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun HeadphoneProfilePickerDialog(
    selectedProfileId: String,
    curveStyle: dev.sfg.veyra.mobile.audio.HeadphoneCurveStyle,
    onSelect: (dev.sfg.veyra.mobile.audio.AutoEqProfile?) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) dev.sfg.veyra.mobile.audio.AutoEqCatalog.profiles
        else dev.sfg.veyra.mobile.audio.AutoEqCatalog.profiles.filter {
            it.displayName.lowercase().contains(q) || it.brand.lowercase().contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF16132E),
        title = {
            Text(
                text = if (curveStyle == dev.sfg.veyra.mobile.audio.HeadphoneCurveStyle.OFFICIAL_SIGNATURE) {
                    "Perfiles Oficiales por Modelo"
                } else {
                    "Perfiles AutoEQ Harman"
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = CanopyColors.Text,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar QCY, Sony, AirPods, Bose...", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    item {
                        val isAuto = selectedProfileId.isBlank()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isAuto) LocalAccent.current.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { onSelect(null) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Automático (detectar al conectar)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = CanopyColors.Text,
                                )
                                Text(
                                    text = "Cambia al instante según Bluetooth/USB conectado",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CanopyColors.Muted,
                                )
                            }
                        }
                    }
                    items(filtered, key = { it.id }) { profile ->
                        val selected = selectedProfileId == profile.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) LocalAccent.current.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { onSelect(profile) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = CanopyColors.Text,
                                )
                                Text(
                                    text = profile.brand,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CanopyColors.Muted,
                                )
                            }
                            if (selected) {
                                Text("Activo", style = MaterialTheme.typography.labelSmall, color = LocalAccent.current)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = LocalAccent.current)
            }
        },
    )
}

/*
 * Copyright (C) 2026 SFG545 / AKASHI DEV
 *
 * This file is part of Veyra Music.
 */

package dev.sfg.veyra.mobile.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sfg.veyra.connect.R
import dev.sfg.veyra.mobile.model.Track
import dev.sfg.veyra.mobile.recap.RecapArchetype
import dev.sfg.veyra.mobile.recap.RecapEdition
import dev.sfg.veyra.mobile.recap.RecapPeriod
import dev.sfg.veyra.mobile.recap.RecapShareExporter
import dev.sfg.veyra.mobile.recap.RecapStoryRow
import dev.sfg.veyra.mobile.recap.RecapStorySlideData
import dev.sfg.veyra.mobile.recap.VeyraRecapSummary
import dev.sfg.veyra.mobile.recap.getRecapEdition
import dev.sfg.veyra.mobile.ui.components.ArtworkTile
import dev.sfg.veyra.mobile.ui.components.LocalCyberpunkTheme
import dev.sfg.veyra.mobile.ui.components.OrchardChromeHeight
import dev.sfg.veyra.mobile.ui.components.StatusPillBadge
import dev.sfg.veyra.mobile.ui.components.StatusPillSize
import dev.sfg.veyra.mobile.ui.components.StatusPillTone
import dev.sfg.veyra.mobile.ui.theme.CanopyColors
import dev.sfg.veyra.mobile.ui.theme.VeyraCyber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun VeyraRecapScreen(
    summary: VeyraRecapSummary,
    period: RecapPeriod,
    edition: RecapEdition = getRecapEdition(),
    busy: Boolean,
    autoStartStories: Boolean = false,
    onConsumeAutoStart: () -> Unit = {},
    onBack: () -> Unit,
    onSelectPeriod: (RecapPeriod) -> Unit,
    onImportYouTubeMusic: () -> Unit,
    onImportTakeout: (Uri) -> Unit,
    onSavePlaylist: () -> Unit,
    onPlayTracks: (List<Track>, Int, String) -> Unit,
) {
    val context = LocalContext.current
    val isCyber = LocalCyberpunkTheme.current
    val editionAccent = Color(edition.accentSecondaryHex)
    val accent = if (isCyber) Color(edition.cyberAccentHex) else editionAccent
    val cardShape = if (isCyber) VeyraCyber.shape else RoundedCornerShape(18.dp)
    val cardColor = if (isCyber) VeyraCyber.surface else Color.White.copy(alpha = 0.08f)
    val cardBorder = if (isCyber) BorderStroke(VeyraCyber.borderWidth, accent) else BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))

    var showStories by remember { mutableStateOf(false) }

    val takeoutLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportTakeout(uri)
    }

    val yearStr = edition.year.toString()
    val periodTitle = when (period) {
        RecapPeriod.WEEK -> stringResource(R.string.recap_period_week)
        RecapPeriod.MONTH -> stringResource(R.string.recap_period_month)
        RecapPeriod.YEAR -> yearStr
        RecapPeriod.ALL -> stringResource(R.string.recap_period_all)
    }

    val slides = remember(summary, edition) { buildRecapSlides(summary, edition) }

    LaunchedEffect(autoStartStories, slides.size) {
        if (autoStartStories && slides.isNotEmpty()) {
            showStories = true
            onConsumeAutoStart()
        }
    }

    if (showStories && slides.isNotEmpty()) {
        val topTrackId = summary.topSongs.firstOrNull()?.videoId
            ?: summary.playlistTracks.firstOrNull()?.id.orEmpty()
        VeyraRecapStoriesDialog(
            slides = slides,
            periodLabel = periodTitle,
            edition = edition,
            isCyberpunk = isCyber,
            accent = accent,
            soundtrackTrackId = topTrackId,
            onPlayTrack = { trackId ->
                val tracks = summary.playlistTracks
                val idx = tracks.indexOfFirst { it.id == trackId }.coerceAtLeast(0)
                if (tracks.isNotEmpty()) onPlayTracks(tracks, idx, "Veyra Recap")
            },
            onDismiss = { showStories = false },
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = OrchardChromeHeight + 28.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.artist_back_cd),
                        tint = CanopyColors.Text,
                    )
                }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        text = stringResource(R.string.veyra_recap_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = CanopyColors.Text,
                    )
                    Text(
                        text = "${edition.year} · ${edition.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CanopyColors.Muted,
                    )
                }
                StatusPillBadge(
                    label = if (isCyber) "VEYRA // ${edition.year}" else "RECAP ${edition.year}",
                    status = StatusPillTone.ACTIVE,
                    size = StatusPillSize.SM,
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val periods = listOf(
                    RecapPeriod.WEEK to context.getString(R.string.recap_period_week),
                    RecapPeriod.MONTH to context.getString(R.string.recap_period_month),
                    RecapPeriod.YEAR to yearStr,
                    RecapPeriod.ALL to context.getString(R.string.recap_period_all),
                )
                itemsIndexed(periods) { _, (p, label) ->
                    val selected = p == period
                    Surface(
                        onClick = { onSelectPeriod(p) },
                        shape = if (isCyber) VeyraCyber.shape else CircleShape,
                        color = if (isCyber) {
                            if (selected) Color(edition.cyberHighlightHex) else VeyraCyber.surface
                        } else {
                            if (selected) Color(edition.accentPrimaryHex).copy(alpha = 0.34f) else Color.White.copy(alpha = 0.08f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) accent else Color.White.copy(alpha = 0.16f),
                        ),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isCyber && selected) VeyraCyber.ink else Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (summary.hasData) {
                    Button(
                        onClick = { showStories = true },
                        shape = if (isCyber) VeyraCyber.shape else CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCyber) Color(edition.cyberHighlightHex) else Color(edition.accentPrimaryHex),
                            contentColor = if (isCyber) VeyraCyber.ink else Color.White,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ver Recap (${slides.size})", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onSavePlaylist,
                        shape = if (isCyber) VeyraCyber.shape else CircleShape,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.recap_save_playlist), color = CanopyColors.Text, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onImportYouTubeMusic,
                    enabled = !busy,
                    shape = if (isCyber) VeyraCyber.shape else CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                    } else {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.recap_import_ytm), color = CanopyColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { takeoutLauncher.launch(arrayOf("application/json", "*/*")) },
                    enabled = !busy,
                    shape = if (isCyber) VeyraCyber.shape else CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.recap_import_takeout), color = CanopyColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (!summary.hasData) {
            item {
                Surface(
                    color = cardColor,
                    border = cardBorder,
                    shape = cardShape,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Column(Modifier.padding(22.dp)) {
                        Text(
                            text = stringResource(R.string.recap_empty_personal_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = CanopyColors.Text,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.recap_empty_personal_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CanopyColors.Muted,
                        )
                    }
                }
            }
            return@LazyColumn
        }

        item {
            Surface(
                color = cardColor,
                border = cardBorder,
                shape = cardShape,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${summary.totalMinutes} min",
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = accent,
                    )
                    Text(
                        text = stringResource(
                            R.string.recap_summary_counts,
                            summary.totalPlays,
                            summary.uniqueTracks,
                            summary.uniqueArtists,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CanopyColors.Text,
                    )
                    Text(
                        text = "${summary.soundDna.personalityTitle} — ${summary.soundDna.personalitySummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CanopyColors.Muted,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        if (summary.topGenres.isNotEmpty()) {
            item {
                Surface(
                    color = cardColor,
                    border = cardBorder,
                    shape = cardShape,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Tus géneros favoritos",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = CanopyColors.Text,
                        )
                        summary.topGenres.forEach { g ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(g.name, color = CanopyColors.Text, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text("${g.percent}%", color = accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth((g.percent / 100f).coerceIn(0.05f, 1f))
                                            .clip(CircleShape)
                                            .background(Color(edition.accentPrimaryHex)),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        if (summary.topSongs.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.recap_top_songs),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = CanopyColors.Text,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
            itemsIndexed(summary.topSongs) { index, song ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayTracks(summary.playlistTracks, index, "Veyra Recap") }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "%02d".format(index + 1),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = accent,
                        modifier = Modifier.width(30.dp),
                    )
                    ArtworkTile(
                        url = song.artworkUrl,
                        description = song.title,
                        modifier = Modifier.size(44.dp),
                        radius = if (isCyber) 4 else 10,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = CanopyColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = CanopyColors.Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${song.playCount}×",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = CanopyColors.Muted,
                    )
                }
            }
        }

        if (summary.topArtists.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.recap_top_artists),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = CanopyColors.Text,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
            itemsIndexed(summary.topArtists) { index, artist ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "%02d".format(index + 1),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = accent,
                        modifier = Modifier.width(30.dp),
                    )
                    ArtworkTile(
                        url = artist.artworkUrl,
                        description = artist.name,
                        modifier = Modifier.size(44.dp),
                        radius = if (isCyber) 4 else 999,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = CanopyColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${(artist.listenedMs / 60_000L).coerceAtLeast(1)} min",
                            style = MaterialTheme.typography.bodySmall,
                            color = CanopyColors.Muted,
                        )
                    }
                    Text(
                        text = "${artist.playCount}×",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = CanopyColors.Muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun VeyraRecapStoriesDialog(
    slides: List<RecapStorySlideData>,
    periodLabel: String,
    edition: RecapEdition,
    isCyberpunk: Boolean,
    accent: Color,
    soundtrackTrackId: String,
    onPlayTrack: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var index by remember { mutableIntStateOf(0) }
    var replayEpoch by remember { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var paused by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }

    val slide = slides[index.coerceIn(0, slides.lastIndex)]
    val countAnim = remember { Animatable(0f) }
    val barFillAnim = remember { Animatable(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "storyPulse")
    val orbitDrift by infiniteTransition.animateFloat(
        initialValue = -14f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orbitDrift",
    )
    val vinylFloatDeg by infiniteTransition.animateFloat(
        initialValue = -9f,
        targetValue = -3f,
        animationSpec = infiniteRepeatable(tween(3400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "vinylFloat",
    )
    val eqBarPhase by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "eqPulse",
    )
    val particleTick by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(12_000, easing = LinearEasing), RepeatMode.Restart),
        label = "particles",
    )

    val kenBurnsScale by animateFloatAsState(
        targetValue = if (slide.id == "top-song" || slide.id == "top-artist") 1.07f else 1f,
        animationSpec = tween(5500, easing = FastOutSlowInEasing),
        label = "kenBurns",
    )

    // Start the #1 most-played song once when Stories open so it plays continuously to the last slide.
    LaunchedEffect(Unit) {
        val trackToPlay = soundtrackTrackId.ifBlank {
            slides.firstOrNull { it.previewTrackId.isNotBlank() }?.previewTrackId.orEmpty()
        }
        if (trackToPlay.isNotBlank()) onPlayTrack(trackToPlay)
    }

    LaunchedEffect(index, replayEpoch) {
        progress = 0f
        barFillAnim.snapTo(0f)
        if (slide.genres.isNotEmpty() || slide.rows.isNotEmpty()) {
            barFillAnim.animateTo(1f, animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing))
        }
        if (slide.targetCount > 0) {
            countAnim.snapTo(0f)
            countAnim.animateTo(
                targetValue = slide.targetCount.toFloat(),
                animationSpec = tween(durationMillis = 880, easing = FastOutSlowInEasing),
            )
        }
    }

    LaunchedEffect(index, replayEpoch, paused, exporting) {
        while (true) {
            delay(80L)
            if (!paused && !exporting) {
                progress += 0.0115f
                if (progress >= 1f) {
                    if (index < slides.lastIndex) {
                        index += 1
                    } else {
                        progress = 1f
                        paused = true
                    }
                    break
                }
            }
        }
    }

    val editionPrimary = Color(edition.accentPrimaryHex)
    val editionTint = Color(edition.surfaceTintHex)
    val numberFormatter = remember { NumberFormat.getIntegerInstance(Locale("es", "MX")) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF206080F))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = if (isCyberpunk) VeyraCyber.shape else RoundedCornerShape(28.dp),
                color = Color.Transparent,
                border = BorderStroke(if (isCyberpunk) 1.5.dp else 1.dp, if (isCyberpunk) accent else Color.White.copy(alpha = 0.24f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(9f / 16f)
                    .clip(if (isCyberpunk) VeyraCyber.shape else RoundedCornerShape(28.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (isCyberpunk) {
                                Brush.verticalGradient(listOf(Color(0xFF05070D), Color(0xFF0B1224)))
                            } else {
                                Brush.verticalGradient(listOf(editionTint, Color(0xFF08090E), Color(0xFF060912)))
                            },
                        )
                        .pointerInput(slides.size) {
                            detectTapGestures(
                                onPress = {
                                    paused = true
                                    tryAwaitRelease()
                                    paused = false
                                },
                                onTap = { offset ->
                                    if (offset.x < size.width * 0.30f) {
                                        if (index > 0) index -= 1 else {
                                            progress = 0f
                                            replayEpoch += 1
                                        }
                                    } else {
                                        if (index < slides.lastIndex) index += 1 else onDismiss()
                                    }
                                },
                            )
                        }
                        .padding(18.dp),
                ) {
                    if (slide.artworkUrl.isNotBlank()) {
                        ArtworkTile(
                            url = slide.artworkUrl,
                            description = "",
                            modifier = Modifier
                                .matchParentSize()
                                .alpha(0.18f)
                                .blur(34.dp)
                                .graphicsLayer {
                                    scaleX = 1.2f
                                    scaleY = 1.2f
                                },
                            radius = 0,
                        )
                    }

                    // Floating ambient particles
                    StoryParticlesLayer(
                        tick = particleTick,
                        tint = if (isCyberpunk) accent else editionAccentOrPrimary(edition),
                        modifier = Modifier.matchParentSize(),
                    )

                    // Concentric editorial rings in top-right corner
                    Box(
                        modifier = Modifier
                            .size(260.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = (82 + orbitDrift).dp, y = (-34 + orbitDrift * 0.4f).dp)
                            .border(
                                width = 1.dp,
                                color = if (isCyberpunk) accent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.22f),
                                shape = if (isCyberpunk) RoundedCornerShape(6.dp) else CircleShape,
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .size(200.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = (52 + orbitDrift).dp, y = (-4 + orbitDrift * 0.4f).dp)
                            .border(
                                width = 1.dp,
                                color = if (isCyberpunk) accent.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.12f),
                                shape = if (isCyberpunk) RoundedCornerShape(6.dp) else CircleShape,
                            ),
                    )

                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                slides.forEachIndexed { i, _ ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.22f)),
                                    ) {
                                        val frac = when {
                                            i < index -> 1f
                                            i == index -> progress.coerceIn(0f, 1f)
                                            else -> 0f
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(frac)
                                                .background(if (isCyberpunk) accent else Color.White),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "VEYRA MUSIC · ${edition.year}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                    ),
                                    color = Color.White.copy(alpha = 0.78f),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            paused = false
                                            replayEpoch += 1
                                        },
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = "Repetir",
                                            tint = Color.White,
                                            modifier = Modifier.padding(6.dp).size(16.dp),
                                        )
                                    }
                                    Surface(
                                        onClick = { paused = !paused },
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                    ) {
                                        Icon(
                                            if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = if (paused) "Reanudar" else "Pausar",
                                            tint = Color.White,
                                            modifier = Modifier.padding(6.dp).size(16.dp),
                                        )
                                    }
                                    Surface(
                                        onClick = onDismiss,
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Cerrar",
                                            tint = Color.White,
                                            modifier = Modifier.padding(6.dp).size(16.dp),
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = slide to replayEpoch,
                            transitionSpec = {
                                (fadeIn(tween(280)) + slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it / 12 } + scaleIn(tween(340), initialScale = 0.96f))
                                    .togetherWith(fadeOut(tween(160)))
                            },
                            modifier = Modifier.weight(1f),
                            label = "storyChapter",
                        ) { (active, _) ->
                            val kicker = "${"%02d".format(index + 1)} / ${"%02d".format(slides.size)} — ${active.chapterLabel.uppercase()}"
                            Column(
                                modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text(
                                    text = kicker,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.4.sp,
                                    ),
                                    color = accent,
                                )
                                Spacer(Modifier.height(6.dp))

                                when (active.id) {
                                    "welcome" -> {
                                        if (active.artworkUrl.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterHorizontally)
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(214.dp)
                                                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(192.dp)
                                                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                                                )
                                                ArtworkTile(
                                                    url = active.artworkUrl,
                                                    description = active.headline,
                                                    modifier = Modifier
                                                        .size(168.dp)
                                                        .graphicsLayer { rotationZ = vinylFloatDeg },
                                                    radius = if (isCyberpunk) 6 else 999,
                                                )
                                            }
                                            Spacer(Modifier.height(8.dp))
                                        }
                                        Text(
                                            text = active.headline,
                                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp),
                                            color = Color.White,
                                        )
                                        Text(
                                            text = active.highlight,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (isCyberpunk) Color(edition.cyberHighlightHex) else accent,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(active.detail, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.88f))
                                    }

                                    "minutes" -> {
                                        Text(
                                            text = active.headline,
                                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                                            color = Color.White,
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = numberFormatter.format(countAnim.value.roundToInt()),
                                            style = MaterialTheme.typography.displayLarge.copy(
                                                fontSize = 58.sp,
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = (-2).sp,
                                                fontFamily = if (isCyberpunk) FontFamily.Monospace else FontFamily.SansSerif,
                                            ),
                                            color = if (isCyberpunk) Color(edition.cyberHighlightHex) else accent,
                                        )
                                        Text(
                                            text = "MINUTOS ESCUCHADOS",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                                            color = Color.White.copy(alpha = 0.72f),
                                        )
                                        Spacer(Modifier.height(14.dp))
                                        WaveformRibbonGraphic(
                                            phase = eqBarPhase,
                                            color = accent,
                                            modifier = Modifier.fillMaxWidth().height(42.dp),
                                        )
                                        Spacer(Modifier.height(14.dp))
                                        if (active.ribbonStats.isNotEmpty()) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                active.ribbonStats.forEach { (k, v) ->
                                                    Surface(
                                                        color = Color.White.copy(alpha = 0.06f),
                                                        shape = if (isCyberpunk) VeyraCyber.shape else RoundedCornerShape(14.dp),
                                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                                        modifier = Modifier.weight(1f),
                                                    ) {
                                                        Column(Modifier.padding(10.dp)) {
                                                            Text(k, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                                                            Text(v, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    "personality" -> {
                                        InteractivePersonaCharacter(
                                            archetype = active.archetype,
                                            edition = edition,
                                            accent = accent,
                                            phase = eqBarPhase,
                                            modifier = Modifier.align(Alignment.CenterHorizontally),
                                        )
                                        Text(
                                            text = "TOCA AL PERSONAJE",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                                            color = accent.copy(alpha = 0.85f),
                                            modifier = Modifier.align(Alignment.CenterHorizontally),
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = active.headline,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                            color = Color.White,
                                        )
                                        Text(
                                            text = active.highlight,
                                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (isCyberpunk) Color(edition.cyberHighlightHex) else accent,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(active.detail, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
                                        if (active.dnaCells.isNotEmpty()) {
                                            Spacer(Modifier.height(10.dp))
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                active.dnaCells.forEach { (lbl, valStr) ->
                                                    Surface(
                                                        color = Color.White.copy(alpha = 0.05f),
                                                        shape = if (isCyberpunk) VeyraCyber.shape else RoundedCornerShape(12.dp),
                                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                                        modifier = Modifier.weight(1f),
                                                    ) {
                                                        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Text(lbl, color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp)
                                                            Text(valStr, color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    else -> {
                                        if (active.artworkUrl.isNotBlank() && active.secondaryArtworkUrl.isNotBlank()) {
                                            Row(
                                                modifier = Modifier.align(Alignment.CenterHorizontally),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                ArtworkTile(
                                                    url = active.artworkUrl,
                                                    description = active.headline,
                                                    modifier = Modifier.size(104.dp),
                                                    radius = if (isCyberpunk) 4 else 16,
                                                )
                                                ArtworkTile(
                                                    url = active.secondaryArtworkUrl,
                                                    description = active.headline,
                                                    modifier = Modifier
                                                        .offset(x = (-16).dp)
                                                        .size(104.dp)
                                                        .border(2.dp, accent, CircleShape),
                                                    radius = 999,
                                                )
                                            }
                                        } else if (active.artworkUrl.isNotBlank()) {
                                            val artSize = if (active.id == "top-artist") 116.dp else 162.dp
                                            ArtworkTile(
                                                url = active.artworkUrl,
                                                description = active.headline,
                                                modifier = Modifier
                                                    .then(if (active.id == "top-artist") Modifier.align(Alignment.CenterHorizontally) else Modifier)
                                                    .size(artSize)
                                                    .graphicsLayer {
                                                        scaleX = kenBurnsScale
                                                        scaleY = kenBurnsScale
                                                    },
                                                radius = if (active.roundArtwork) 999 else if (isCyberpunk) 4 else 16,
                                            )
                                        }

                                        if (active.showEqualizer && !paused) {
                                            Spacer(Modifier.height(8.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.Bottom,
                                                modifier = Modifier.height(18.dp),
                                            ) {
                                                listOf(0.45f, 0.95f, 0.62f, 1.0f, 0.7f, 0.88f, 0.52f).forEachIndexed { bIdx, mult ->
                                                    val h = (5f + 13f * ((eqBarPhase * mult + bIdx * 0.14f) % 1f)).dp
                                                    Box(
                                                        modifier = Modifier
                                                            .width(3.dp)
                                                            .height(h)
                                                            .clip(CircleShape)
                                                            .background(accent),
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = active.headline,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
                                            color = Color.White,
                                        )

                                        if (active.highlight.isNotBlank()) {
                                            Text(
                                                text = active.highlight,
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    fontWeight = FontWeight.Black,
                                                    fontFamily = if (isCyberpunk) FontFamily.Monospace else FontFamily.SansSerif,
                                                ),
                                                color = if (isCyberpunk) Color(edition.cyberHighlightHex) else if (active.id == "poster") Color.White else accent,
                                            )
                                        }

                                        if (active.detail.isNotBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(active.detail, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.88f))
                                        }

                                        if (active.genres.isNotEmpty()) {
                                            Spacer(Modifier.height(10.dp))
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                active.genres.take(5).forEach { g ->
                                                    val pctAnimated = (g.percent * barFillAnim.value).roundToInt()
                                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                            Text(g.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                                            Text("$pctAnimated%", color = accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                                        }
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(9.dp)
                                                                .clip(RoundedCornerShape(3.dp))
                                                                .background(Color.White.copy(alpha = 0.14f)),
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxHeight()
                                                                    .fillMaxWidth(((g.percent * barFillAnim.value) / 100f).coerceIn(0.03f, 1f))
                                                                    .background(
                                                                        if (isCyberpunk) Brush.horizontalGradient(listOf(accent, accent))
                                                                        else Brush.horizontalGradient(listOf(editionPrimary, accent)),
                                                                    ),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else if (active.rows.isNotEmpty()) {
                                            Spacer(Modifier.height(8.dp))
                                            val startNum = if (active.id == "top-artist") 2 else 1
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                active.rows.take(5).forEachIndexed { rIdx, row ->
                                                    Box(modifier = Modifier.fillMaxWidth()) {
                                                        if (row.fraction > 0f) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .matchParentSize()
                                                                    .padding(vertical = 2.dp),
                                                            ) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .fillMaxHeight()
                                                                        .fillMaxWidth((row.fraction * barFillAnim.value).coerceIn(0.05f, 1f))
                                                                        .background(editionPrimary.copy(alpha = 0.22f)),
                                                                )
                                                            }
                                                        }
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp, horizontal = 4.dp),
                                                        ) {
                                                            Text(
                                                                text = "0${rIdx + startNum}",
                                                                fontFamily = FontFamily.Monospace,
                                                                fontWeight = FontWeight.Bold,
                                                                color = accent,
                                                            )
                                                            if (row.artworkUrl.isNotBlank()) {
                                                                ArtworkTile(
                                                                    url = row.artworkUrl,
                                                                    description = row.primary,
                                                                    modifier = Modifier.size(if (active.id == "top-artist") 28.dp else 36.dp),
                                                                    radius = if (row.round) 999 else 4,
                                                                )
                                                            }
                                                            Column(Modifier.weight(1f)) {
                                                                Text(row.primary, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                if (row.secondary.isNotBlank()) {
                                                                    Text(row.secondary, color = Color.White.copy(alpha = 0.74f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                }
                                                            }
                                                        }
                                                    }
                                                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f), thickness = 0.5.dp)
                                                }
                                            }
                                        } else if (active.posterStats.isNotEmpty()) {
                                            Spacer(Modifier.height(10.dp))
                                            HorizontalDivider(color = Color.White.copy(alpha = 0.28f), thickness = 0.8.dp)
                                            Column {
                                                active.posterStats.chunked(2).forEach { pair ->
                                                    Row(Modifier.fillMaxWidth()) {
                                                        pair.forEach { (label, value) ->
                                                            Column(Modifier.weight(1f).padding(vertical = 8.dp, horizontal = 4.dp)) {
                                                                Text(
                                                                    text = label.uppercase(),
                                                                    color = accent,
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontFamily = FontFamily.Monospace,
                                                                )
                                                                Text(
                                                                    text = value,
                                                                    color = Color.White,
                                                                    fontSize = 13.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    maxLines = 2,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                )
                                                            }
                                                        }
                                                    }
                                                    HorizontalDivider(color = Color.White.copy(alpha = 0.18f), thickness = 0.6.dp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    if (exporting) return@Button
                                    exporting = true
                                    scope.launch {
                                        val file = RecapShareExporter.renderStoryPngFile(context, slide, periodLabel, isCyberpunk, edition)
                                        RecapShareExporter.shareToWhatsAppOrChooser(context, file, context.getString(R.string.recap_share_title))
                                        exporting = false
                                    }
                                },
                                shape = if (isCyberpunk) VeyraCyber.shape else CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("WhatsApp / Redes", fontSize = 12.sp, maxLines = 1)
                            }
                            IconButton(
                                onClick = {
                                    if (exporting) return@IconButton
                                    exporting = true
                                    scope.launch {
                                        val file = RecapShareExporter.renderStoryPngFile(context, slide, periodLabel, isCyberpunk, edition)
                                        RecapShareExporter.shareToChooser(context, file, context.getString(R.string.recap_share_title))
                                        exporting = false
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.recap_share_title), tint = Color.White)
                            }
                            IconButton(
                                onClick = {
                                    if (exporting) return@IconButton
                                    exporting = true
                                    scope.launch {
                                        val file = RecapShareExporter.renderStoryPngFile(context, slide, periodLabel, isCyberpunk, edition)
                                        val saved = RecapShareExporter.saveToGallery(context, file)
                                        Toast.makeText(
                                            context,
                                            context.getString(if (saved) R.string.recap_saved_gallery else R.string.recap_save_failed),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        exporting = false
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.recap_save_png), tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun editionAccentOrPrimary(edition: RecapEdition): Color = Color(edition.accentSecondaryHex)

@Composable
private fun StoryParticlesLayer(
    tick: Float,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val seeds = remember {
        List(16) { idx ->
            Triple(((idx * 37) % 100) / 100f, ((idx * 61) % 100) / 100f, 1.5f + (idx % 3) * 1.1f)
        }
    }
    Canvas(modifier = modifier) {
        seeds.forEachIndexed { idx, (sx, sy, rad) ->
            val driftY = (sy - tick * (0.4f + (idx % 3) * 0.25f)).let { if (it < 0f) it + 1f else it }
            val driftX = sx + 0.03f * sin((tick * 6.28f + idx).toDouble()).toFloat()
            drawCircle(
                color = tint.copy(alpha = 0.28f),
                radius = rad.dp.toPx(),
                center = Offset(driftX * size.width, driftY * size.height),
            )
        }
    }
}

@Composable
private fun WaveformRibbonGraphic(
    phase: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val heights = remember { listOf(0.28f, 0.55f, 0.38f, 0.85f, 0.48f, 0.98f, 0.62f, 0.90f, 0.44f, 0.78f, 0.52f, 0.95f, 0.60f, 0.72f, 0.40f, 0.65f, 0.34f, 0.50f) }
    Canvas(modifier = modifier) {
        val barCount = heights.size
        val step = size.width / barCount
        val barWidth = (step * 0.48f).coerceAtLeast(3f)
        val centerY = size.height / 2f
        heights.forEachIndexed { idx, base ->
            val mod = 0.68f + 0.32f * abs(sin((phase * 3.14f + idx * 0.55f).toDouble()).toFloat())
            val barH = size.height * base * mod
            drawLine(
                color = color,
                start = Offset(idx * step + step / 2f, centerY - barH / 2f),
                end = Offset(idx * step + step / 2f, centerY + barH / 2f),
                strokeWidth = barWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun InteractivePersonaCharacter(
    archetype: RecapArchetype,
    edition: RecapEdition,
    accent: Color,
    phase: Float,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val bounceAnim = remember { Animatable(1f) }
    val pulseAnim = remember { Animatable(0f) }
    val primaryColor = Color(edition.accentPrimaryHex)

    Box(
        modifier = modifier
            .size(168.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    bounceAnim.snapTo(0.84f)
                    bounceAnim.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
                }
                scope.launch {
                    pulseAnim.snapTo(0f)
                    pulseAnim.animateTo(1f, tween(580, easing = FastOutSlowInEasing))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = bounceAnim.value
                    scaleY = bounceAnim.value
                },
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension * 0.42f
            val eyeShiftX = (phase - 0.6f) * 6f

            if (pulseAnim.value in 0.01f..0.99f) {
                drawCircle(
                    color = accent.copy(alpha = (1f - pulseAnim.value) * 0.8f),
                    radius = r * (1f + pulseAnim.value * 0.48f),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }

            when (archetype) {
                RecapArchetype.HIGH_TEMPO -> {
                    val hex = Path().apply {
                        for (i in 0 until 6) {
                            val a = Math.toRadians((i * 60 - 90).toDouble())
                            val px = cx + r * kotlin.math.cos(a).toFloat()
                            val py = cy + r * kotlin.math.sin(a).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(hex, color = primaryColor.copy(alpha = 0.25f))
                    drawPath(hex, color = accent, style = Stroke(width = 2.5.dp.toPx()))
                    drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(cx - 16.dp.toPx(), cy - 4.dp.toPx()))
                    drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(cx + 16.dp.toPx(), cy - 4.dp.toPx()))
                    drawCircle(Color(0xFF070A12), radius = 3.5.dp.toPx(), center = Offset(cx - 16.dp.toPx() + eyeShiftX, cy - 4.dp.toPx()))
                    drawCircle(Color(0xFF070A12), radius = 3.5.dp.toPx(), center = Offset(cx + 16.dp.toPx() + eyeShiftX, cy - 4.dp.toPx()))
                    val bolt = Path().apply {
                        moveTo(cx - 18.dp.toPx(), cy + 20.dp.toPx())
                        lineTo(cx - 4.dp.toPx(), cy + 12.dp.toPx())
                        lineTo(cx + 6.dp.toPx(), cy + 24.dp.toPx())
                        lineTo(cx + 18.dp.toPx(), cy + 14.dp.toPx())
                    }
                    drawPath(bolt, color = accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }

                RecapArchetype.EXPLORER -> {
                    drawCircle(
                        color = accent.copy(alpha = 0.45f),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))),
                    )
                    drawCircle(color = Color(0xFF0C1224), radius = r * 0.72f, center = Offset(cx, cy))
                    drawCircle(color = primaryColor, radius = r * 0.72f, center = Offset(cx, cy), style = Stroke(width = 2.5.dp.toPx()))
                    rotate(degrees = (phase - 0.5f) * 32f, pivot = Offset(cx, cy)) {
                        val needle = Path().apply {
                            moveTo(cx, cy - r * 0.68f)
                            lineTo(cx + 6.dp.toPx(), cy)
                            lineTo(cx, cy + 10.dp.toPx())
                            lineTo(cx - 6.dp.toPx(), cy)
                            close()
                        }
                        drawPath(needle, color = accent)
                    }
                    drawCircle(Color.White, radius = 6.5.dp.toPx(), center = Offset(cx - 12.dp.toPx(), cy - 2.dp.toPx()))
                    drawCircle(Color.White, radius = 6.5.dp.toPx(), center = Offset(cx + 12.dp.toPx(), cy - 2.dp.toPx()))
                    drawCircle(Color(0xFF070A12), radius = 3.dp.toPx(), center = Offset(cx - 12.dp.toPx() + eyeShiftX, cy - 2.dp.toPx()))
                    drawCircle(Color(0xFF070A12), radius = 3.dp.toPx(), center = Offset(cx + 12.dp.toPx() + eyeShiftX, cy - 2.dp.toPx()))
                }

                RecapArchetype.AUDIOPHILE -> {
                    drawCircle(color = Color(0xFF0B0E18), radius = r, center = Offset(cx, cy))
                    drawCircle(color = Color.White.copy(alpha = 0.24f), radius = r, center = Offset(cx, cy), style = Stroke(width = 2.dp.toPx()))
                    drawCircle(color = Color.White.copy(alpha = 0.14f), radius = r * 0.76f, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
                    drawCircle(color = primaryColor, radius = r * 0.48f, center = Offset(cx, cy))
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(cx - 10.dp.toPx(), cy - 2.dp.toPx()))
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(cx + 10.dp.toPx(), cy - 2.dp.toPx()))
                    drawCircle(color = Color(0xFF070A12), radius = 2.8.dp.toPx(), center = Offset(cx - 10.dp.toPx() + eyeShiftX, cy - 2.dp.toPx()))
                    drawCircle(color = Color(0xFF070A12), radius = 2.8.dp.toPx(), center = Offset(cx + 10.dp.toPx() + eyeShiftX, cy - 2.dp.toPx()))
                    drawLine(accent, Offset(cx + r * 0.85f, cy - r * 0.8f), Offset(cx + r * 0.45f, cy + 4.dp.toPx()), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                }

                RecapArchetype.NIGHT_OWL, RecapArchetype.QUIET -> {
                    drawCircle(color = primaryColor.copy(alpha = 0.20f), radius = r, center = Offset(cx, cy))
                    drawCircle(color = accent.copy(alpha = 0.5f), radius = r, center = Offset(cx, cy), style = Stroke(width = 1.8.dp.toPx()))
                    val owl = Path().apply {
                        moveTo(cx - r * 0.62f, cy - r * 0.42f)
                        lineTo(cx - r * 0.34f, cy - r * 0.66f)
                        lineTo(cx - r * 0.2f, cy - r * 0.46f)
                        quadraticTo(cx, cy - r * 0.56f, cx + r * 0.2f, cy - r * 0.46f)
                        lineTo(cx + r * 0.34f, cy - r * 0.66f)
                        lineTo(cx + r * 0.62f, cy - r * 0.42f)
                        quadraticTo(cx + r * 0.72f, cy + r * 0.2f, cx + r * 0.52f, cy + r * 0.62f)
                        quadraticTo(cx, cy + r * 0.88f, cx - r * 0.52f, cy + r * 0.62f)
                        quadraticTo(cx - r * 0.72f, cy + r * 0.2f, cx - r * 0.62f, cy - r * 0.42f)
                        close()
                    }
                    drawPath(owl, color = Color(0xFF0D1328))
                    drawPath(owl, color = accent, style = Stroke(width = 2.dp.toPx()))
                    drawCircle(Color.White.copy(alpha = 0.14f), radius = 15.dp.toPx(), center = Offset(cx - 16.dp.toPx(), cy - 2.dp.toPx()))
                    drawCircle(Color.White.copy(alpha = 0.14f), radius = 15.dp.toPx(), center = Offset(cx + 16.dp.toPx(), cy - 2.dp.toPx()))
                    drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(cx - 16.dp.toPx(), cy - 2.dp.toPx()))
                    drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(cx + 16.dp.toPx(), cy - 2.dp.toPx()))
                    drawCircle(Color(0xFF070A12), radius = 3.8.dp.toPx(), center = Offset(cx - 16.dp.toPx() + eyeShiftX, cy - 2.dp.toPx()))
                    drawCircle(Color(0xFF070A12), radius = 3.8.dp.toPx(), center = Offset(cx + 16.dp.toPx() + eyeShiftX, cy - 2.dp.toPx()))
                    val beak = Path().apply {
                        moveTo(cx, cy + 8.dp.toPx())
                        lineTo(cx + 6.dp.toPx(), cy + 16.dp.toPx())
                        lineTo(cx, cy + 23.dp.toPx())
                        lineTo(cx - 6.dp.toPx(), cy + 16.dp.toPx())
                        close()
                    }
                    drawPath(beak, color = accent)
                }
            }
        }
    }
}

private fun buildRecapSlides(summary: VeyraRecapSummary, edition: RecapEdition): List<RecapStorySlideData> {
    if (!summary.hasData) return emptyList()
    val year = edition.year
    val topSong = summary.topSongs.firstOrNull()
    val topArtist = summary.topArtists.firstOrNull()
    val maxSongPlays = summary.topSongs.maxOfOrNull { it.playCount }?.coerceAtLeast(1) ?: 1
    return buildList {
        add(
            RecapStorySlideData(
                id = "welcome",
                chapterLabel = "Apertura",
                headline = "Tu $year sonó así",
                highlight = edition.name,
                detail = "${summary.uniqueTracks} canciones y ${summary.uniqueArtists} artistas te acompañaron este año en Veyra Music.",
                artworkUrl = topSong?.artworkUrl.orEmpty(),
                previewTrackId = summary.playlistTracks.firstOrNull()?.id.orEmpty(),
            ),
        )
        add(
            RecapStorySlideData(
                id = "minutes",
                chapterLabel = "Minutos",
                headline = "Tu tiempo con música",
                highlight = "${summary.totalMinutes} min",
                targetCount = summary.totalMinutes,
                ribbonStats = listOf(
                    "Racha récord" to "${summary.longestStreakDays} días",
                    "Hora pico" to summary.peakHourLabel,
                ),
                artworkUrl = topSong?.artworkUrl.orEmpty(),
                previewTrackId = summary.playlistTracks.firstOrNull()?.id.orEmpty(),
            ),
        )
        topSong?.let { top ->
            val songMins = (top.listenedMs / 60_000L).coerceAtLeast(1)
            add(
                RecapStorySlideData(
                    id = "top-song",
                    chapterLabel = "Canción #1",
                    headline = "Tu canción más escuchada",
                    highlight = top.title,
                    detail = "${top.artist} · ${top.playCount} reproducciones ($songMins min)",
                    artworkUrl = top.artworkUrl,
                    showEqualizer = true,
                    previewTrackId = top.videoId,
                ),
            )
        }
        if (summary.topSongs.size > 1) {
            add(
                RecapStorySlideData(
                    id = "top-five-songs",
                    chapterLabel = "Top 5 Canciones",
                    headline = "Tu Top 5 de canciones",
                    highlight = "",
                    rows = summary.topSongs.take(5).map {
                        RecapStoryRow(
                            primary = it.title,
                            secondary = "${it.artist} · ${it.playCount}×",
                            artworkUrl = it.artworkUrl,
                            round = false,
                            fraction = it.playCount.toFloat() / maxSongPlays.toFloat(),
                        )
                    },
                    previewTrackId = summary.playlistTracks.getOrNull(1)?.id ?: summary.playlistTracks.firstOrNull()?.id.orEmpty(),
                ),
            )
        }
        topArtist?.let { artist ->
            val artistMins = (artist.listenedMs / 60_000L).coerceAtLeast(1)
            add(
                RecapStorySlideData(
                    id = "top-artist",
                    chapterLabel = "Artista #1",
                    headline = "Tu artista más escuchado",
                    highlight = artist.name,
                    detail = "${artist.playCount} reproducciones · $artistMins min juntos",
                    artworkUrl = artist.artworkUrl,
                    roundArtwork = true,
                    showEqualizer = true,
                    rows = summary.topArtists.drop(1).take(4).map {
                        RecapStoryRow(it.name, "${it.playCount} reproducciones", it.artworkUrl, round = true)
                    },
                    previewTrackId = summary.playlistTracks.firstOrNull {
                        it.artist.contains(artist.name, ignoreCase = true)
                    }?.id ?: summary.playlistTracks.firstOrNull()?.id.orEmpty(),
                ),
            )
        }
        if (summary.topGenres.isNotEmpty()) {
            add(
                RecapStorySlideData(
                    id = "top-genres",
                    chapterLabel = "Géneros",
                    headline = "Tus géneros favoritos",
                    highlight = summary.topGenres.first().name,
                    genres = summary.topGenres.take(5),
                    previewTrackId = summary.playlistTracks.getOrNull(2)?.id ?: summary.playlistTracks.firstOrNull()?.id.orEmpty(),
                ),
            )
        }
        add(
            RecapStorySlideData(
                id = "personality",
                chapterLabel = "Qué dice de ti",
                headline = "¿Qué dice tu música de ti?",
                highlight = summary.soundDna.personalityTitle,
                detail = summary.soundDna.personalitySummary,
                archetype = summary.soundDna.archetype,
                dnaCells = listOfNotNull(
                    summary.soundDna.averageBpm.takeIf { it > 0 }?.let { "Pulso medio" to "$it BPM" },
                    summary.soundDna.dominantKey.takeIf { it.isNotBlank() }?.let { "Tonalidad" to it },
                    "Hora pico" to summary.peakHourLabel.substringBefore(" "),
                ),
                artworkUrl = summary.topAlbums.firstOrNull()?.artworkUrl ?: topSong?.artworkUrl.orEmpty(),
                previewTrackId = summary.playlistTracks.firstOrNull()?.id.orEmpty(),
            ),
        )
        add(
            RecapStorySlideData(
                id = "poster",
                chapterLabel = "Póster Final",
                headline = "Mi Veyra Recap $year",
                highlight = "${summary.totalMinutes} minutos",
                artworkUrl = topSong?.artworkUrl.orEmpty(),
                secondaryArtworkUrl = topArtist?.artworkUrl.orEmpty(),
                posterStats = listOf(
                    "Canción #1" to (topSong?.let { "${it.title} — ${it.artist}" } ?: "—"),
                    "Artista #1" to (topArtist?.name ?: "—"),
                    "Género #1" to (summary.topGenres.firstOrNull()?.name ?: summary.soundDna.personalityTitle),
                    "Tu perfil" to summary.soundDna.personalityTitle,
                ),
                previewTrackId = summary.playlistTracks.firstOrNull()?.id.orEmpty(),
            ),
        )
    }
}

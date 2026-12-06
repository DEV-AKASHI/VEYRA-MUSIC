/*
 * Copyright (C) 2026 SFG545 / AKASHI DEV
 *
 * This file is part of Veyra Music.
 */

package dev.sfg.veyra.mobile.recap

import dev.sfg.veyra.mobile.model.CatalogItem
import dev.sfg.veyra.mobile.model.CatalogSection
import dev.sfg.veyra.mobile.model.Track
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

enum class RecapPeriod {
    WEEK,
    MONTH,
    YEAR,
    ALL,
}

data class ListeningEvent(
    val id: String,
    val videoId: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String = "",
    val durationMs: Long = 0L,
    val listenedMs: Long = 0L,
    val bpm: Double = 0.0,
    val musicalKey: String = "",
    val genre: String = "",
    val source: String = "veyra",
    val playedAtMs: Long = System.currentTimeMillis(),
)

data class RecapSongStat(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    val durationMs: Long,
    val bpm: Double,
    val musicalKey: String,
    val playCount: Int,
    val listenedMs: Long,
) {
    fun toTrack(): Track = Track(
        id = videoId,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        durationMs = durationMs,
    )
}

data class RecapArtistStat(
    val name: String,
    val artworkUrl: String,
    val playCount: Int,
    val listenedMs: Long,
)

data class RecapAlbumStat(
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val playCount: Int,
    val listenedMs: Long,
)

data class RecapGenreStat(
    val name: String,
    val count: Int,
    val percent: Int = 0,
)

data class RecapEdition(
    val year: Int,
    val code: String,
    val name: String,
    val accentPrimaryHex: Long,
    val accentSecondaryHex: Long,
    val accentTertiaryHex: Long,
    val surfaceTintHex: Long,
    val cyberAccentHex: Long,
    val cyberHighlightHex: Long,
)

data class RecapSeasonState(
    val isSeasonActive: Boolean,
    val isVisible: Boolean,
    val isPreview: Boolean,
    val recapYear: Int,
    val edition: RecapEdition,
    val summary: VeyraRecapSummary,
)

data class RecapPeakDay(
    val dateKey: String,
    val plays: Int,
    val minutes: Int,
)

enum class RecapArchetype {
    QUIET,
    NIGHT_OWL,
    HIGH_TEMPO,
    EXPLORER,
    AUDIOPHILE,
}

data class RecapSoundDna(
    val averageBpm: Int = 0,
    val dominantKey: String = "",
    val archetype: RecapArchetype = RecapArchetype.QUIET,
    val personalityTitle: String = "En Pausa",
    val personalitySummary: String = "Aún estamos recolectando tus primeras sesiones de escucha.",
)

data class VeyraRecapSummary(
    val period: RecapPeriod,
    val hasData: Boolean,
    val totalPlays: Int,
    val totalListenedMs: Long,
    val totalMinutes: Int,
    val uniqueTracks: Int,
    val uniqueArtists: Int,
    val activeDays: Int,
    val longestStreakDays: Int,
    val peakDay: RecapPeakDay?,
    val peakHour: Int,
    val peakHourLabel: String,
    val topSongs: List<RecapSongStat>,
    val topArtists: List<RecapArtistStat>,
    val topAlbums: List<RecapAlbumStat>,
    val topGenres: List<RecapGenreStat>,
    val soundDna: RecapSoundDna,
    val playlistTracks: List<Track>,
)

const val MINIMUM_LISTEN_MS = 30_000L
const val MAX_STORED_LISTENING_EVENTS = 10_000
const val RECAP_FIRST_RELEASE_YEAR = 2027
const val RECAP_SEASON_MIN_PLAYS = 5
const val RECAP_SEASON_MIN_MINUTES = 10

private val RECAP_EDITIONS = listOf(
    RecapEdition(2027, "AURORA_PULSE", "Aurora Pulse", 0xFF7C3AED, 0xFF38BDF8, 0xFF2DD4BF, 0xFF111630, 0xFF00F0FF, 0xFFE9FF32),
    RecapEdition(2028, "CRIMSON_ECLIPSE", "Crimson Eclipse", 0xFFE11D48, 0xFFF97316, 0xFFA855F7, 0xFF1F1020, 0xFFFF2A6D, 0xFFFFE600),
    RecapEdition(2029, "EMERALD_ECHO", "Emerald Echo", 0xFF10B981, 0xFF06B6D4, 0xFF6366F1, 0xFF0C1F1D, 0xFF00FFA3, 0xFF38BDF8),
    RecapEdition(2030, "SOLAR_PRISM", "Solar Prism", 0xFFF59E0B, 0xFFEC4899, 0xFF60A5FA, 0xFF1E162B, 0xFFFFB800, 0xFF00F0FF),
)

fun getRecapEdition(year: Int = RECAP_FIRST_RELEASE_YEAR): RecapEdition {
    val safeYear = year.coerceAtLeast(RECAP_FIRST_RELEASE_YEAR)
    val template = RECAP_EDITIONS[(safeYear - RECAP_FIRST_RELEASE_YEAR) % RECAP_EDITIONS.size]
    return template.copy(year = safeYear)
}

fun resolveActiveRecapYear(
    nowMs: Long = System.currentTimeMillis(),
    firstReleaseYear: Int = RECAP_FIRST_RELEASE_YEAR,
): Int? {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val day = cal.get(Calendar.DAY_OF_MONTH)
    return when {
        month == Calendar.DECEMBER && day >= 2 && year >= firstReleaseYear -> year
        month == Calendar.JANUARY && day <= 5 && (year - 1) >= firstReleaseYear -> year - 1
        else -> null
    }
}

fun getNextRecapReleaseYear(
    nowMs: Long = System.currentTimeMillis(),
    firstReleaseYear: Int = RECAP_FIRST_RELEASE_YEAR,
): Int {
    resolveActiveRecapYear(nowMs, firstReleaseYear)?.let { return it }
    val year = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.YEAR)
    return if (year < firstReleaseYear) firstReleaseYear else year
}

fun shouldCountListen(durationMs: Long, listenedMs: Long): Boolean {
    if (listenedMs >= MINIMUM_LISTEN_MS) return true
    return durationMs >= 10_000L && listenedMs >= durationMs / 2L
}

private fun cleanText(value: String?): String = value.orEmpty().trim().replace(Regex("\\s+"), " ")

private fun primaryArtist(artist: String): String {
    val raw = cleanText(artist)
    if (raw.isEmpty()) return ""
    return cleanText(raw.split(Regex("\\s*(?:,|&|•|feat\\.?|ft\\.?)\\s*", RegexOption.IGNORE_CASE)).firstOrNull())
}

fun normalizeListeningEvent(raw: ListeningEvent): ListeningEvent? {
    val videoId = cleanText(raw.videoId)
    val title = cleanText(raw.title)
    if (videoId.isEmpty() || title.isEmpty()) return null
    val ts = if (raw.playedAtMs > 0L) raw.playedAtMs else System.currentTimeMillis()
    val id = cleanText(raw.id).ifEmpty { "veyra:$videoId:$ts" }
    return raw.copy(
        id = id,
        videoId = videoId,
        title = title,
        artist = cleanText(raw.artist),
        album = cleanText(raw.album),
        artworkUrl = cleanText(raw.artworkUrl),
        durationMs = raw.durationMs.coerceAtLeast(0L),
        listenedMs = raw.listenedMs.coerceAtLeast(0L),
        bpm = if (raw.bpm > 0.0) raw.bpm else 0.0,
        musicalKey = cleanText(raw.musicalKey),
        genre = cleanText(raw.genre),
        source = cleanText(raw.source).ifEmpty { "veyra" },
        playedAtMs = ts,
    )
}

fun mergeListeningEvents(existing: List<ListeningEvent>, incoming: List<ListeningEvent>): List<ListeningEvent> {
    val byId = LinkedHashMap<String, ListeningEvent>()
    (existing + incoming).forEach { raw ->
        val clean = normalizeListeningEvent(raw) ?: return@forEach
        val prev = byId[clean.id]
        if (prev == null) {
            byId[clean.id] = clean
        } else {
            byId[clean.id] = prev.copy(
                artist = prev.artist.ifEmpty { clean.artist },
                album = prev.album.ifEmpty { clean.album },
                artworkUrl = prev.artworkUrl.ifEmpty { clean.artworkUrl },
                durationMs = max(prev.durationMs, clean.durationMs),
                listenedMs = max(prev.listenedMs, clean.listenedMs),
                bpm = if (prev.bpm > 0.0) prev.bpm else clean.bpm,
                musicalKey = prev.musicalKey.ifEmpty { clean.musicalKey },
                genre = prev.genre.ifEmpty { clean.genre },
            )
        }
    }
    return byId.values.sortedByDescending { it.playedAtMs }.take(MAX_STORED_LISTENING_EVENTS)
}

private fun periodBoundsMs(period: RecapPeriod, nowMs: Long, targetYear: Int? = null): Pair<Long, Long> {
    if (targetYear != null && targetYear >= 2000 && period == RecapPeriod.YEAR) {
        val start = Calendar.getInstance().apply {
            set(Calendar.YEAR, targetYear)
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = Calendar.getInstance().apply {
            set(Calendar.YEAR, targetYear + 1)
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis - 1L
        return start to minOf(nowMs + 60_000L, end)
    }
    val start = when (period) {
        RecapPeriod.WEEK -> nowMs - 7L * 86_400_000L
        RecapPeriod.MONTH -> nowMs - 30L * 86_400_000L
        RecapPeriod.YEAR -> Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        RecapPeriod.ALL -> 0L
    }
    return start to (nowMs + 60_000L)
}

private fun longestStreakDays(dayKeys: Set<String>): Int {
    if (dayKeys.isEmpty()) return 0
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    val dates = dayKeys.sorted().mapNotNull { runCatching { fmt.parse(it)?.time }.getOrNull() }
    if (dates.isEmpty()) return 0
    var best = 1
    var current = 1
    for (i in 1 until dates.size) {
        val diff = ((dates[i] - dates[i - 1]) / 86_400_000L).toInt()
        if (diff == 1) {
            current += 1
            if (current > best) best = current
        } else if (diff > 1) {
            current = 1
        }
    }
    return best
}

fun aggregateRecap(
    events: List<ListeningEvent>,
    period: RecapPeriod = RecapPeriod.YEAR,
    nowMs: Long = System.currentTimeMillis(),
    targetYear: Int? = null,
): VeyraRecapSummary {
    val (since, until) = periodBoundsMs(period, nowMs, targetYear)
    val scoped = events.mapNotNull(::normalizeListeningEvent)
        .filter { it.playedAtMs in since..until }

    if (scoped.isEmpty()) {
        return VeyraRecapSummary(
            period = period,
            hasData = false,
            totalPlays = 0,
            totalListenedMs = 0L,
            totalMinutes = 0,
            uniqueTracks = 0,
            uniqueArtists = 0,
            activeDays = 0,
            longestStreakDays = 0,
            peakDay = null,
            peakHour = 0,
            peakHourLabel = "--:00",
            topSongs = emptyList(),
            topArtists = emptyList(),
            topAlbums = emptyList(),
            topGenres = emptyList(),
            soundDna = RecapSoundDna(),
            playlistTracks = emptyList(),
        )
    }

    var totalListenedMs = 0L
    var bpmSum = 0.0
    var bpmCount = 0
    val hours = IntArray(24)
    val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance()

    data class SongAcc(
        val videoId: String,
        val title: String,
        var artist: String,
        var album: String,
        var artworkUrl: String,
        var durationMs: Long,
        var bpm: Double,
        var musicalKey: String,
        var plays: Int = 0,
        var ms: Long = 0L,
    )
    data class ArtistAcc(val name: String, var artworkUrl: String, var plays: Int = 0, var ms: Long = 0L)
    data class AlbumAcc(val title: String, val artist: String, var artworkUrl: String, var plays: Int = 0, var ms: Long = 0L)
    data class DayAcc(val dateKey: String, var plays: Int = 0, var ms: Long = 0L)

    val songs = LinkedHashMap<String, SongAcc>()
    val artists = LinkedHashMap<String, ArtistAcc>()
    val albums = LinkedHashMap<String, AlbumAcc>()
    val genres = LinkedHashMap<String, Pair<String, Int>>()
    val keys = LinkedHashMap<String, Int>()
    val days = LinkedHashMap<String, DayAcc>()

    scoped.forEach { ev ->
        val ms = if (ev.listenedMs > 0L) ev.listenedMs else if (ev.durationMs > 0L) minOf(ev.durationMs, 180_000L) else 180_000L
        totalListenedMs += ms
        cal.timeInMillis = ev.playedAtMs
        hours[cal.get(Calendar.HOUR_OF_DAY)]++
        val dayKey = dayFormat.format(cal.time)
        val day = days.getOrPut(dayKey) { DayAcc(dayKey) }
        day.plays += 1
        day.ms += ms

        val s = songs.getOrPut(ev.videoId) {
            SongAcc(ev.videoId, ev.title, ev.artist, ev.album, ev.artworkUrl, ev.durationMs, ev.bpm, ev.musicalKey)
        }
        s.plays += 1
        s.ms += ms
        if (s.artworkUrl.isEmpty() && ev.artworkUrl.isNotEmpty()) s.artworkUrl = ev.artworkUrl
        if (s.bpm <= 0.0 && ev.bpm > 0.0) s.bpm = ev.bpm
        if (s.musicalKey.isEmpty() && ev.musicalKey.isNotEmpty()) s.musicalKey = ev.musicalKey

        val artistName = primaryArtist(ev.artist)
        if (artistName.isNotEmpty()) {
            val a = artists.getOrPut(artistName.lowercase(Locale.US)) { ArtistAcc(artistName, ev.artworkUrl) }
            a.plays += 1
            a.ms += ms
            if (a.artworkUrl.isEmpty() && ev.artworkUrl.isNotEmpty()) a.artworkUrl = ev.artworkUrl
        }

        if (ev.album.isNotEmpty()) {
            val key = "${ev.album.lowercase(Locale.US)}::${artistName.lowercase(Locale.US)}"
            val al = albums.getOrPut(key) { AlbumAcc(ev.album, artistName.ifEmpty { ev.artist }, ev.artworkUrl) }
            al.plays += 1
            al.ms += ms
            if (al.artworkUrl.isEmpty() && ev.artworkUrl.isNotEmpty()) al.artworkUrl = ev.artworkUrl
        }

        if (ev.genre.isNotEmpty()) {
            val gk = ev.genre.lowercase(Locale.US)
            val prev = genres[gk]
            genres[gk] = (prev?.first ?: ev.genre) to ((prev?.second ?: 0) + 1)
        }
        if (ev.bpm > 0.0) {
            bpmSum += ev.bpm
            bpmCount += 1
        }
        if (ev.musicalKey.isNotEmpty()) {
            keys[ev.musicalKey] = (keys[ev.musicalKey] ?: 0) + 1
        }
    }

    val topSongsAll = songs.values
        .sortedWith(compareByDescending<SongAcc> { it.plays }.thenByDescending { it.ms })
        .take(25)
        .map { RecapSongStat(it.videoId, it.title, it.artist, it.album, it.artworkUrl, it.durationMs, it.bpm, it.musicalKey, it.plays, it.ms) }

    val topArtists = artists.values
        .sortedWith(compareByDescending<ArtistAcc> { it.plays }.thenByDescending { it.ms })
        .take(10)
        .map { RecapArtistStat(it.name, it.artworkUrl, it.plays, it.ms) }

    val topAlbums = albums.values
        .sortedWith(compareByDescending<AlbumAcc> { it.plays }.thenByDescending { it.ms })
        .take(6)
        .map { RecapAlbumStat(it.title, it.artist, it.artworkUrl, it.plays, it.ms) }

    val totalGenreTags = genres.values.sumOf { it.second }
    val topGenres = genres.values
        .sortedByDescending { it.second }
        .take(5)
        .map { (name, count) ->
            val pct = if (totalGenreTags > 0) ((count * 100.0) / totalGenreTags).roundToInt().coerceAtLeast(1) else 0
            RecapGenreStat(name, count, pct)
        }

    var peakHour = 0
    for (h in 1..23) if (hours[h] > hours[peakHour]) peakHour = h
    val peakHourLabel = "%02d:00 - %02d:00".format(peakHour, (peakHour + 1) % 24)

    val peakDay = days.values
        .sortedWith(compareByDescending<DayAcc> { it.plays }.thenByDescending { it.ms })
        .firstOrNull()
        ?.let { RecapPeakDay(it.dateKey, it.plays, (it.ms / 60_000L).toInt().coerceAtLeast(1)) }

    val avgBpm = if (bpmCount > 0) (bpmSum / bpmCount).roundToInt() else 0
    val domKey = keys.entries.maxByOrNull { it.value }?.key.orEmpty()
    val archetype = when {
        peakHour >= 22 || peakHour <= 4 -> RecapArchetype.NIGHT_OWL
        avgBpm >= 122 -> RecapArchetype.HIGH_TEMPO
        artists.size >= max(8, (scoped.size * 0.45).roundToInt()) -> RecapArchetype.EXPLORER
        else -> RecapArchetype.AUDIOPHILE
    }
    val (personalityTitle, personalitySummary) = buildPersonalityCopy(
        archetype = archetype,
        peakHourLabel = peakHourLabel,
        averageBpm = avgBpm,
        dominantKey = domKey,
        topGenre = topGenres.firstOrNull()?.name.orEmpty(),
    )

    return VeyraRecapSummary(
        period = period,
        hasData = true,
        totalPlays = scoped.size,
        totalListenedMs = totalListenedMs,
        totalMinutes = (totalListenedMs / 60_000L).toInt().coerceAtLeast(1),
        uniqueTracks = songs.size,
        uniqueArtists = artists.size,
        activeDays = days.size,
        longestStreakDays = longestStreakDays(days.keys),
        peakDay = peakDay,
        peakHour = peakHour,
        peakHourLabel = peakHourLabel,
        topSongs = topSongsAll.take(10),
        topArtists = topArtists,
        topAlbums = topAlbums,
        topGenres = topGenres,
        soundDna = RecapSoundDna(avgBpm, domKey, archetype, personalityTitle, personalitySummary),
        playlistTracks = topSongsAll.map(RecapSongStat::toTrack),
    )
}

private fun buildPersonalityCopy(
    archetype: RecapArchetype,
    peakHourLabel: String,
    averageBpm: Int,
    dominantKey: String,
    topGenre: String,
): Pair<String, String> {
    val genreHint = if (topGenre.isNotEmpty()) " con fuerte inclinación hacia $topGenre" else ""
    val bpmHint = if (averageBpm > 0) " a $averageBpm BPM de pulso medio" else ""
    val keyHint = if (dominantKey.isNotEmpty()) " y preferencia por tonalidad $dominantKey" else ""
    return when (archetype) {
        RecapArchetype.NIGHT_OWL ->
            "Ritual de Madrugada" to "Tu oído cobra vida cuando baja el ruido ($peakHourLabel)$genreHint$bpmHint$keyHint."
        RecapArchetype.HIGH_TEMPO ->
            "Pulso Eléctrico" to "Prefieres energía directa y ritmo constante$bpmHint$genreHint, marcando tu mejor hora en $peakHourLabel."
        RecapArchetype.EXPLORER ->
            "Explorador Incansable" to "Siempre saltas entre nuevas escenas y voces distintas$genreHint, sin quedarte quieto en una sola ruta ($peakHourLabel)."
        RecapArchetype.AUDIOPHILE ->
            "Melómano Fiel" to "Vuelves a tus discos esenciales con atención al detalle$genreHint$bpmHint$keyHint."
        RecapArchetype.QUIET ->
            "En Pausa" to "Aún estamos recolectando tus primeras sesiones de escucha."
    }
}

fun getRecapSeasonState(
    events: List<ListeningEvent>,
    nowMs: Long = System.currentTimeMillis(),
    previewEnabled: Boolean = false,
    firstReleaseYear: Int = RECAP_FIRST_RELEASE_YEAR,
): RecapSeasonState {
    val activeYear = resolveActiveRecapYear(nowMs, firstReleaseYear)
    val recapYear = activeYear ?: getNextRecapReleaseYear(nowMs, firstReleaseYear)
    val nowCalYear = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.YEAR)
    val scoped = aggregateRecap(
        events = events,
        period = RecapPeriod.YEAR,
        nowMs = nowMs,
        targetYear = activeYear ?: if (previewEnabled) nowCalYear else recapYear,
    )
    val finalSummary = if (previewEnabled && !scoped.hasData) aggregateRecap(events, RecapPeriod.ALL, nowMs) else scoped
    val hasMinActivity = finalSummary.totalPlays >= RECAP_SEASON_MIN_PLAYS || finalSummary.totalMinutes >= RECAP_SEASON_MIN_MINUTES
    val seasonActive = activeYear != null && hasMinActivity
    val visible = seasonActive || previewEnabled
    return RecapSeasonState(
        isSeasonActive = seasonActive,
        isVisible = visible,
        isPreview = previewEnabled && !seasonActive,
        recapYear = recapYear,
        edition = getRecapEdition(recapYear),
        summary = finalSummary,
    )
}

private fun estimateSectionOffsetMs(sectionTitle: String, index: Int): Long {
    val s = sectionTitle.lowercase(Locale.US)
    val day = 86_400_000L
    return when {
        "today" in s || "hoy" in s -> index * 180_000L
        "yesterday" in s || "ayer" in s -> day + index * 180_000L
        "this week" in s || "esta semana" in s -> 3L * day + index * 180_000L
        "last week" in s || "semana pasada" in s -> 9L * day + index * 180_000L
        "this month" in s || "este mes" in s -> 16L * day + index * 180_000L
        "last month" in s || "mes pasado" in s -> 40L * day + index * 180_000L
        else -> (45L + index * 2L) * day
    }
}

fun historySectionsToListeningEvents(sections: List<CatalogSection>, nowMs: Long = System.currentTimeMillis()): List<ListeningEvent> =
    buildList {
        sections.forEachIndexed { secIdx, section ->
            section.items.forEachIndexed { itemIdx, item ->
                val track = (item as? CatalogItem.Song)?.track ?: return@forEachIndexed
                if (track.id.isBlank() || track.title.isBlank()) return@forEachIndexed
                val playedAt = (nowMs - estimateSectionOffsetMs(section.title, itemIdx) - secIdx * 60_000L).coerceAtLeast(1L)
                val durMs = if (track.durationMs > 0L) track.durationMs else 180_000L
                add(
                    ListeningEvent(
                        id = "ytm:$secIdx:$itemIdx:${track.id}",
                        videoId = track.id,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        artworkUrl = track.artworkUrl,
                        durationMs = durMs,
                        listenedMs = durMs,
                        source = "ytmusic_history",
                        playedAtMs = playedAt,
                    ),
                )
            }
        }
    }

fun parseGoogleTakeoutHistory(rawJson: String): List<ListeningEvent> = runCatching {
    val entries = JSONArray(rawJson)
    buildList {
        for (i in 0 until entries.length()) {
            val entry = entries.optJSONObject(i) ?: continue
            val header = cleanText(entry.optString("header"))
            val titleUrl = cleanText(entry.optString("titleUrl"))
            val isMusic = header.contains("YouTube Music", ignoreCase = true) ||
                titleUrl.contains("music.youtube.com", ignoreCase = true)
            if (!isMusic) continue

            val videoId = Regex("[?&]v=([^&]+)").find(titleUrl)?.groupValues?.getOrNull(1).orEmpty().trim()
            if (videoId.isBlank()) continue
            val rawTitle = cleanText(entry.optString("title"))
            val title = rawTitle.replace(Regex("^(?:Watched|Escuchaste|Viste)\\s+", RegexOption.IGNORE_CASE), "")
            if (title.isBlank()) continue

            val subs = entry.optJSONArray("subtitles")
            val artist = cleanText(subs?.optJSONObject(0)?.optString("name"))
                .replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "")
            val playedAt = parseIsoTimestampMs(entry.optString("time", ""))
            if (playedAt <= 0L) continue

            add(
                ListeningEvent(
                    id = "takeout:$videoId:$playedAt",
                    videoId = videoId,
                    title = title,
                    artist = artist,
                    artworkUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                    durationMs = 180_000L,
                    listenedMs = 180_000L,
                    source = "takeout",
                    playedAtMs = playedAt,
                ),
            )
        }
    }
}.getOrDefault(emptyList())

internal fun parseIsoTimestampMs(raw: String): Long {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return 0L
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSX",
        "yyyy-MM-dd'T'HH:mm:ssX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )
    for (pattern in patterns) {
        val parsed = runCatching {
            SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(trimmed)?.time
        }.getOrNull()
        if (parsed != null && parsed > 0L) return parsed
    }
    return 0L
}

internal fun formatIsoTimestampMs(ms: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(ms)
}

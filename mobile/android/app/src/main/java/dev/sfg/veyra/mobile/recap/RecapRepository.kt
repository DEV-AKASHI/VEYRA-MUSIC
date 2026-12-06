/*
 * Copyright (C) 2026 SFG545 / AKASHI DEV
 *
 * This file is part of Veyra Music.
 */

package dev.sfg.veyra.mobile.recap

import android.content.Context
import dev.sfg.veyra.mobile.artwork.ArtistImageRepository
import dev.sfg.veyra.mobile.auth.SupabaseSyncService
import dev.sfg.veyra.mobile.model.CatalogSection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Almacena y sincroniza el historial de escucha personal para el Recap de Veyra.
 */
class RecapRepository(
    context: Context,
    private val scope: CoroutineScope,
    private val supabase: SupabaseSyncService = SupabaseSyncService(context),
) {
    private val prefs = context.applicationContext.getSharedPreferences("veyra_recap_prefs", Context.MODE_PRIVATE)
    private val storeFile = File(context.applicationContext.filesDir, "veyra_recap_events.json")
    private val mutableEvents = MutableStateFlow(loadLocalEvents())
    private val mutableArtistPhotos = MutableStateFlow(loadJsonMap(PREF_ARTIST_PHOTOS))
    private val mutableArtistGenres = MutableStateFlow(loadJsonMap(PREF_ARTIST_GENRES))
    private val mutablePreviewEnabled = MutableStateFlow(false)
    private val mutableDismissedYear = MutableStateFlow(prefs.getInt(PREF_DISMISSED_YEAR, 0))

    init {
        // Clear any leftover test preview toggle so Recap stays hidden until Dec 2, 2027+.
        if (prefs.contains(PREF_PREVIEW_ENABLED)) {
            prefs.edit().remove(PREF_PREVIEW_ENABLED).apply()
        }
    }

    val events: StateFlow<List<ListeningEvent>> = mutableEvents.asStateFlow()
    val artistPhotos: StateFlow<Map<String, String>> = mutableArtistPhotos.asStateFlow()
    val artistGenres: StateFlow<Map<String, String>> = mutableArtistGenres.asStateFlow()
    val previewEnabled: StateFlow<Boolean> = mutablePreviewEnabled.asStateFlow()
    val dismissedYear: StateFlow<Int> = mutableDismissedYear.asStateFlow()

    @Volatile
    private var enriching = false

    fun summary(period: RecapPeriod): VeyraRecapSummary = aggregateRecap(mutableEvents.value, period)

    fun setPreviewEnabled(enabled: Boolean) {
        mutablePreviewEnabled.value = enabled
        prefs.edit().putBoolean(PREF_PREVIEW_ENABLED, enabled).apply()
        if (enabled) {
            mutableDismissedYear.value = 0
            prefs.edit().remove(PREF_DISMISSED_YEAR).apply()
        }
    }

    fun dismissBannerForYear(year: Int) {
        mutableDismissedYear.value = year
        prefs.edit().putInt(PREF_DISMISSED_YEAR, year).apply()
    }

    fun cachedGenreForArtist(artist: String): String {
        val key = artist.trim().lowercase(Locale.US)
        if (key.isEmpty()) return ""
        return mutableArtistGenres.value[key].orEmpty()
    }

    fun recordListen(event: ListeningEvent) {
        val fallbackGenre = if (event.genre.isBlank()) cachedGenreForArtist(event.artist) else event.genre
        val clean = normalizeListeningEvent(event.copy(genre = fallbackGenre)) ?: return
        val merged = mergeListeningEvents(mutableEvents.value, listOf(clean))
        mutableEvents.value = merged
        scope.launch(Dispatchers.IO) {
            saveLocalEvents(merged)
            if (supabase.isAuthenticated()) {
                supabase.upsertListeningEvents(listOf(clean))
            }
        }
    }

    suspend fun importYouTubeMusicHistory(sections: List<CatalogSection>): Int {
        val imported = historySectionsToListeningEvents(sections)
        if (imported.isEmpty()) return 0
        return mergeAndSync(imported)
    }

    suspend fun importGoogleTakeout(rawJson: String): Int {
        val imported = parseGoogleTakeoutHistory(rawJson)
        if (imported.isEmpty()) return 0
        return mergeAndSync(imported)
    }

    suspend fun syncWithSupabase(): Boolean = withContext(Dispatchers.IO) {
        if (!supabase.isAuthenticated()) return@withContext false
        val remote = supabase.fetchListeningEvents()
        val local = mutableEvents.value
        val merged = mergeListeningEvents(local, remote)
        mutableEvents.value = merged
        saveLocalEvents(merged)
        val remoteIds = remote.mapTo(HashSet()) { it.id }
        val toUpload = merged.filterNot { it.id in remoteIds }
        if (toUpload.isNotEmpty()) {
            supabase.upsertListeningEvents(toUpload)
        }
        true
    }

    /** Resuelve retratos de artistas y géneros faltantes para las historias 9:16. */
    suspend fun enrichMetadata(
        artistImages: ArtistImageRepository,
        http: OkHttpClient,
    ) = withContext(Dispatchers.IO) {
        if (enriching) return@withContext
        val currentSummary = aggregateRecap(mutableEvents.value, RecapPeriod.ALL)
        val topArtists = currentSummary.topArtists.take(6)
        if (topArtists.isEmpty()) return@withContext

        enriching = true
        try {
            val nextPhotos = LinkedHashMap(mutableArtistPhotos.value)
            val nextGenres = LinkedHashMap(mutableArtistGenres.value)
            var eventsChanged = false
            var currentEvents = mutableEvents.value

            for (artist in topArtists) {
                val key = artist.name.trim().lowercase(Locale.US)
                if (key.isEmpty()) continue

                if (nextPhotos[key].isNullOrBlank()) {
                    val portrait = runCatching { artistImages.images(artist.name)?.portraitUrl }.getOrNull().orEmpty()
                    if (portrait.isNotBlank()) {
                        nextPhotos[key] = portrait
                        mutableArtistPhotos.value = HashMap(nextPhotos)
                        saveJsonMap(PREF_ARTIST_PHOTOS, nextPhotos)
                    }
                }

                val resolvedGenre = nextGenres[key].orEmpty().ifBlank {
                    lookupItunesGenre(http, artist.name).also { found ->
                        if (found.isNotBlank()) {
                            nextGenres[key] = found
                            mutableArtistGenres.value = HashMap(nextGenres)
                            saveJsonMap(PREF_ARTIST_GENRES, nextGenres)
                        }
                    }
                }

                if (resolvedGenre.isNotBlank()) {
                    currentEvents = currentEvents.map { ev ->
                        if (ev.genre.isBlank() && ev.artist.contains(artist.name, ignoreCase = true)) {
                            eventsChanged = true
                            ev.copy(genre = resolvedGenre)
                        } else ev
                    }
                }
            }

            if (eventsChanged) {
                val normalized = mergeListeningEvents(emptyList(), currentEvents)
                mutableEvents.value = normalized
                saveLocalEvents(normalized)
            }
        } finally {
            enriching = false
        }
    }

    private fun lookupItunesGenre(http: OkHttpClient, artistName: String): String = runCatching {
        val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("term", artistName)
            .addQueryParameter("entity", "album")
            .addQueryParameter("limit", "3")
            .build()
        val req = Request.Builder().url(url).header("User-Agent", "Veyra-Music/1.0").build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use ""
            val results = JSONObject(resp.body.string()).optJSONArray("results") ?: return@use ""
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val genre = item.optString("primaryGenreName").trim()
                if (genre.isNotBlank()) return@use genre
            }
            ""
        }
    }.getOrDefault("")

    private suspend fun mergeAndSync(incoming: List<ListeningEvent>): Int = withContext(Dispatchers.IO) {
        val beforeIds = mutableEvents.value.mapTo(HashSet()) { it.id }
        val merged = mergeListeningEvents(mutableEvents.value, incoming)
        val addedCount = merged.count { it.id !in beforeIds }
        mutableEvents.value = merged
        saveLocalEvents(merged)
        if (supabase.isAuthenticated()) {
            val newOnes = merged.filter { it.id !in beforeIds }
            if (newOnes.isNotEmpty()) supabase.upsertListeningEvents(newOnes)
        }
        addedCount
    }

    private fun loadJsonMap(key: String): Map<String, String> = runCatching {
        val obj = JSONObject(prefs.getString(key, "{}") ?: "{}")
        buildMap {
            obj.keys().forEach { k ->
                val v = obj.optString(k)
                if (v.isNotBlank()) put(k, v)
            }
        }
    }.getOrDefault(emptyMap())

    private fun saveJsonMap(key: String, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(key, obj.toString()).apply()
    }

    private fun loadLocalEvents(): List<ListeningEvent> = runCatching {
        if (!storeFile.exists()) return emptyList()
        val arr = JSONArray(storeFile.readText(Charsets.UTF_8))
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                normalizeListeningEvent(
                    ListeningEvent(
                        id = obj.optString("id"),
                        videoId = obj.optString("videoId"),
                        title = obj.optString("title"),
                        artist = obj.optString("artist"),
                        album = obj.optString("album"),
                        artworkUrl = obj.optString("artworkUrl"),
                        durationMs = obj.optLong("durationMs", 0L),
                        listenedMs = obj.optLong("listenedMs", 0L),
                        bpm = obj.optDouble("bpm", 0.0),
                        musicalKey = obj.optString("musicalKey"),
                        genre = obj.optString("genre"),
                        source = obj.optString("source", "veyra"),
                        playedAtMs = obj.optLong("playedAtMs", 0L),
                    ),
                )?.let(::add)
            }
        }.sortedByDescending { it.playedAtMs }
    }.getOrDefault(emptyList())

    private fun saveLocalEvents(list: List<ListeningEvent>) {
        runCatching {
            val arr = JSONArray()
            list.take(MAX_STORED_LISTENING_EVENTS).forEach { ev ->
                arr.put(
                    JSONObject()
                        .put("id", ev.id)
                        .put("videoId", ev.videoId)
                        .put("title", ev.title)
                        .put("artist", ev.artist)
                        .put("album", ev.album)
                        .put("artworkUrl", ev.artworkUrl)
                        .put("durationMs", ev.durationMs)
                        .put("listenedMs", ev.listenedMs)
                        .put("bpm", ev.bpm)
                        .put("musicalKey", ev.musicalKey)
                        .put("genre", ev.genre)
                        .put("source", ev.source)
                        .put("playedAtMs", ev.playedAtMs),
                )
            }
            val tmp = File(storeFile.parentFile, "${storeFile.name}.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            tmp.renameTo(storeFile)
        }
    }

    private companion object {
        const val PREF_ARTIST_PHOTOS = "artist_photos"
        const val PREF_ARTIST_GENRES = "artist_genres"
        const val PREF_PREVIEW_ENABLED = "preview_enabled"
        const val PREF_DISMISSED_YEAR = "dismissed_year"
    }
}

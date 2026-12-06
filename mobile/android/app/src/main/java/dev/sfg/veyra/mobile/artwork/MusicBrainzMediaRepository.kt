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
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
 * PARTICULAR PURPOSE. See the GNU Affero General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with Veyra Music. If not, see <https://www.gnu.org/licenses/>.
 */

package dev.sfg.veyra.mobile.artwork

import android.util.Log
import dev.sfg.veyra.mobile.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.concurrent.TimeUnit

data class FanartArtistMedia(
    val mbid: String = "",
    val portraitUrl: String = "",
    val wideUrl: String = "",
    val logoUrl: String = "",
)

/**
 * Integración con MusicBrainz, Cover Art Archive y Fanart.tv.
 *
 * MusicBrainz resuelve MBIDs universales de artistas y álbumes; Cover Art Archive aporta portadas
 * HD sin clave; y Fanart.tv añade retratos, fondos 1080p y logos cuando hay API key configurada.
 */
class MusicBrainzMediaRepository(http: OkHttpClient) {
    private val client = http.newBuilder()
        .callTimeout(4_000, TimeUnit.MILLISECONDS)
        .connectTimeout(2_500, TimeUnit.MILLISECONDS)
        .readTimeout(3_000, TimeUnit.MILLISECONDS)
        .build()

    private val mbMutex = Mutex()
    private var lastMbRequestMs = 0L

    private val artistMbidCache = lruMap<String, String?>(64)
    private val releaseCoverCache = lruMap<String, String?>(96)
    private val fanartArtistCache = lruMap<String, FanartArtistMedia?>(48)

    suspend fun resolveArtistMbid(artistName: String): String? = withContext(Dispatchers.IO) {
        val cleaned = cleanQuery(artistName)
        val key = normalize(cleaned)
        if (key.isBlank()) return@withContext null
        synchronized(artistMbidCache) { if (artistMbidCache.containsKey(key)) return@withContext artistMbidCache[key] }

        val resolved = runCatching {
            val url = "$MB_API/artist".toHttpUrl().newBuilder()
                .addQueryParameter("query", "artist:\"${luceneEscape(cleaned)}\"")
                .addQueryParameter("limit", "3")
                .addQueryParameter("fmt", "json")
                .build()
            val payload = mbRequestJson(url) ?: return@runCatching null
            val candidates = payload.optJSONArray("artists") ?: return@runCatching null
            var matchId: String? = null
            for (i in 0 until candidates.length()) {
                val obj = candidates.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val name = obj.optString("name").trim()
                if (id.isNotBlank() && looseMatch(name, cleaned)) {
                    matchId = id
                    break
                }
            }
            matchId
        }.onFailure { Log.w(TAG, "MusicBrainz artist lookup failed for $cleaned", it) }.getOrNull()

        synchronized(artistMbidCache) { artistMbidCache[key] = resolved }
        resolved
    }

    suspend fun resolveCoverArtwork(track: Track, fanartApiKey: String = ""): TrackArtwork? =
        withContext(Dispatchers.IO) {
            val artist = cleanQuery(track.artist)
            val release = cleanQuery(track.album.ifBlank { track.title })
            if (artist.isBlank() || release.isBlank()) return@withContext null

            val cacheKey = "${normalize(artist)}::${normalize(release)}::${fanartApiKey.trim()}"
            synchronized(releaseCoverCache) {
                if (releaseCoverCache.containsKey(cacheKey)) {
                    val cached = releaseCoverCache[cacheKey]
                    return@withContext cached?.takeIf(String::isNotBlank)?.let {
                        TrackArtwork(trackId = track.id, staticUrl = it)
                    }
                }
            }

            val coverUrl = runCatching {
                val rgUrl = "$MB_API/release-group".toHttpUrl().newBuilder()
                    .addQueryParameter("query", "release:\"${luceneEscape(release)}\" AND artist:\"${luceneEscape(artist)}\"")
                    .addQueryParameter("limit", "4")
                    .addQueryParameter("fmt", "json")
                    .build()
                val rgPayload = mbRequestJson(rgUrl) ?: return@runCatching null
                val groups = rgPayload.optJSONArray("release-groups") ?: return@runCatching null
                val mbid = findMatchingReleaseGroupMbid(groups, release, artist) ?: return@runCatching null

                val caaUrl = "$CAA_API/release-group/$mbid".toHttpUrl()
                val caaCover = requestJson(caaUrl)?.let(::pickCoverArtArchiveImage).orEmpty()
                if (caaCover.isNotBlank()) return@runCatching caaCover

                val key = fanartApiKey.trim()
                if (key.isBlank()) return@runCatching null
                val fanartUrl = "$FANART_API/albums/$mbid".toHttpUrl().newBuilder()
                    .addQueryParameter("api_key", key)
                    .build()
                requestJson(fanartUrl)?.let { pickFanartAlbumCover(it, mbid) }
            }.onFailure { Log.w(TAG, "Cover resolution failed for $artist - $release", it) }.getOrNull()

            synchronized(releaseCoverCache) { releaseCoverCache[cacheKey] = coverUrl }
            coverUrl?.takeIf(String::isNotBlank)?.let { TrackArtwork(trackId = track.id, staticUrl = it) }
        }

    suspend fun resolveFanartArtistImages(artistName: String, fanartApiKey: String): FanartArtistMedia? =
        withContext(Dispatchers.IO) {
            val key = fanartApiKey.trim()
            val cleaned = cleanQuery(artistName)
            if (key.isBlank() || cleaned.isBlank()) return@withContext null

            val mbid = resolveArtistMbid(cleaned) ?: return@withContext null
            val cacheKey = "$mbid::$key"
            synchronized(fanartArtistCache) {
                if (fanartArtistCache.containsKey(cacheKey)) return@withContext fanartArtistCache[cacheKey]
            }

            val media = runCatching {
                val url = "$FANART_API/$mbid".toHttpUrl().newBuilder()
                    .addQueryParameter("api_key", key)
                    .build()
                val payload = requestJson(url) ?: return@runCatching null
                val portrait = payload.firstImageUrl("artistthumb")
                val wide = payload.firstImageUrl("artistbackground").ifBlank { payload.firstImageUrl("musicbanner") }
                val logo = payload.firstImageUrl("hdmusiclogo").ifBlank { payload.firstImageUrl("musiclogo") }
                if (portrait.isBlank() && wide.isBlank() && logo.isBlank()) null
                else FanartArtistMedia(mbid = mbid, portraitUrl = portrait, wideUrl = wide, logoUrl = logo)
            }.onFailure { Log.w(TAG, "Fanart.tv lookup failed for $mbid", it) }.getOrNull()

            synchronized(fanartArtistCache) { fanartArtistCache[cacheKey] = media }
            media
        }

    private suspend fun mbRequestJson(url: okhttp3.HttpUrl): JSONObject? {
        mbMutex.withLock {
            val now = System.currentTimeMillis()
            val wait = (lastMbRequestMs + MB_MIN_INTERVAL_MS) - now
            if (wait > 0) kotlinx.coroutines.delay(wait)
            lastMbRequestMs = System.currentTimeMillis()
        }
        return requestJson(url)
    }

    private fun requestJson(url: okhttp3.HttpUrl): JSONObject? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@use null
            val text = res.body.string().ifBlank { return@use null }
            JSONObject(text)
        }
    }

    private fun findMatchingReleaseGroupMbid(groups: JSONArray, release: String, artist: String): String? {
        for (i in 0 until groups.length()) {
            val obj = groups.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val title = obj.optString("title").trim()
            if (id.isBlank() || !looseMatch(title, release)) continue
            val credits = obj.optJSONArray("artist-credit") ?: continue
            for (c in 0 until credits.length()) {
                val credit = credits.optJSONObject(c) ?: continue
                val creditName = credit.optString("name")
                    .ifBlank { credit.optJSONObject("artist")?.optString("name").orEmpty() }
                if (looseMatch(creditName, artist)) return id
            }
        }
        return null
    }

    private fun pickCoverArtArchiveImage(root: JSONObject): String {
        val images = root.optJSONArray("images") ?: return ""
        var fallback: JSONObject? = null
        var selected: JSONObject? = null
        for (i in 0 until images.length()) {
            val obj = images.optJSONObject(i) ?: continue
            if (fallback == null) fallback = obj
            if (obj.optBoolean("front", false)) {
                selected = obj
                break
            }
        }
        val chosen = selected ?: fallback ?: return ""
        val thumbs = chosen.optJSONObject("thumbnails")
        return thumbs?.optString("1200")?.ifBlank { thumbs.optString("large") }.orEmpty()
            .ifBlank { chosen.optString("image").trim() }
    }

    private fun pickFanartAlbumCover(root: JSONObject, mbid: String): String {
        val entry = root.optJSONObject("albums")?.optJSONObject(mbid) ?: return ""
        return entry.firstImageUrl("albumcover").ifBlank { entry.firstImageUrl("cdart") }
    }

    private fun JSONObject.firstImageUrl(arrayKey: String): String =
        optJSONArray(arrayKey)?.optJSONObject(0)?.optString("url").orEmpty().trim()

    internal fun cleanQuery(value: String): String =
        NOISE_REGEX.replace(TOPIC_REGEX.replace(value, ""), "").replace(SPACES_REGEX, " ").trim()

    private fun luceneEscape(value: String): String =
        LUCENE_SPECIAL.replace(value) { "\\${it.value}" }

    private fun looseMatch(left: String, right: String): Boolean {
        val a = normalize(left)
        val b = normalize(right)
        return a.isNotBlank() && b.isNotBlank() && (a == b || a.contains(b) || b.contains(a))
    }

    private fun normalize(value: String): String {
        val nfkd = Normalizer.normalize(cleanQuery(value), Normalizer.Form.NFKD)
        val stripped = DIACRITICS_REGEX.replace(nfkd, "").lowercase()
            .replace("&", " and ")
        return NON_ALNUM_REGEX.replace(stripped, " ").trim().replace(SPACES_REGEX, " ")
    }

    private fun <K, V> lruMap(maxSize: Int): MutableMap<K, V> =
        object : LinkedHashMap<K, V>(maxSize, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > maxSize
        }

    private companion object {
        const val TAG = "MusicBrainzMedia"
        const val USER_AGENT = "VeyraMusicAndroid/1.0 (https://github.com/SCARLXRD-1/VEYRA-MUSIC)"
        const val MB_API = "https://musicbrainz.org/ws/2"
        const val CAA_API = "https://coverartarchive.org"
        const val FANART_API = "https://webservice.fanart.tv/v3/music"
        const val MB_MIN_INTERVAL_MS = 1100L

        val TOPIC_REGEX = Regex("\\s*-\\s*topic$", RegexOption.IGNORE_CASE)
        val NOISE_REGEX = Regex(
            "\\s*[\\(\\[]\\s*(?:official\\s*(?:music\\s*)?(?:video|audio)|lyrics?|lyric\\s*video|visualizer|hd|4k|explicit)\\s*[\\)\\]]",
            RegexOption.IGNORE_CASE,
        )
        val LUCENE_SPECIAL = Regex("([+\\-&|!(){}\\[\\]^\"~*?:\\\\/])")
        val DIACRITICS_REGEX = Regex("\\p{Mn}+")
        val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")
        val SPACES_REGEX = Regex("\\s+")
    }
}

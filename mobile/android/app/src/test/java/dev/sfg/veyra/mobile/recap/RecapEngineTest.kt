package dev.sfg.veyra.mobile.recap

import dev.sfg.veyra.mobile.model.CatalogItem
import dev.sfg.veyra.mobile.model.CatalogSection
import dev.sfg.veyra.mobile.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecapEngineTest {

    @Test
    fun `shouldCountListen enforces 30s minimum or half of track`() {
        assertFalse(shouldCountListen(200_000L, 29_000L))
        assertTrue(shouldCountListen(200_000L, 30_000L))
        assertTrue(shouldCountListen(24_000L, 12_000L))
        assertFalse(shouldCountListen(8_000L, 6_000L))
    }

    @Test
    fun `aggregateRecap computes top songs, artists, streak, and sound DNA`() {
        val now = 1_784_156_400_000L // mid-2026 UTC
        val day = 86_400_000L
        val events = listOf(
            ListeningEvent("1", "vid-a", "Midnight Run", "Neon", "Nightfall", listenedMs = 180_000L, bpm = 128.0, musicalKey = "Am", playedAtMs = now - 2 * day),
            ListeningEvent("2", "vid-a", "Midnight Run", "Neon", "Nightfall", listenedMs = 190_000L, bpm = 128.0, musicalKey = "Am", playedAtMs = now - day),
            ListeningEvent("3", "vid-b", "Skyline", "Aurora", "Pulse", listenedMs = 150_000L, bpm = 120.0, musicalKey = "C", playedAtMs = now),
            ListeningEvent("4", "vid-c", "Last Month Track", "Older", "Archive", listenedMs = 180_000L, bpm = 96.0, playedAtMs = now - 45 * day),
        )

        val week = aggregateRecap(events, RecapPeriod.WEEK, now)
        assertTrue(week.hasData)
        assertEquals(3, week.totalPlays)
        assertEquals(3, week.longestStreakDays)
        assertEquals("vid-a", week.topSongs.first().videoId)
        assertEquals(2, week.topSongs.first().playCount)
        assertEquals("Neon", week.topArtists.first().name)
        assertEquals(125, week.soundDna.averageBpm)
        assertEquals("Am", week.soundDna.dominantKey)
        assertEquals(2, week.playlistTracks.size)

        val all = aggregateRecap(events, RecapPeriod.ALL, now)
        assertEquals(4, all.totalPlays)
    }

    @Test
    fun `historySectionsToListeningEvents and parseGoogleTakeoutHistory extract music plays cleanly`() {
        val now = 1_784_156_400_000L
        val sections = listOf(
            CatalogSection("h1", "Hoy", listOf(CatalogItem.Song(Track("t1", "Song 1", "Artist A", durationMs = 200_000L)))),
            CatalogSection("h2", "Ayer", listOf(CatalogItem.Song(Track("t2", "Song 2", "Artist B", durationMs = 180_000L)))),
        )
        val fromYtm = historySectionsToListeningEvents(sections, now)
        assertEquals(2, fromYtm.size)
        assertTrue(fromYtm[0].playedAtMs > fromYtm[1].playedAtMs)

        val takeoutJson = """[
          {"header":"YouTube Music","title":"Watched Starlight","titleUrl":"https://music.youtube.com/watch?v=abc999","subtitles":[{"name":"Band X - Topic"}],"time":"2026-05-01T20:00:00.000Z"},
          {"header":"YouTube","title":"Watched Tutorial","titleUrl":"https://www.youtube.com/watch?v=vid111","time":"2026-05-01T21:00:00.000Z"}
        ]"""
        val fromTakeout = parseGoogleTakeoutHistory(takeoutJson)
        assertEquals(1, fromTakeout.size)
        assertEquals("abc999", fromTakeout.single().videoId)
        assertEquals("Starlight", fromTakeout.single().title)
        assertEquals("Band X", fromTakeout.single().artist)
    }

    @Test
    fun `seasonal policy activates Dec 2 2027 through Jan 5 and rotates edition styles yearly`() {
        fun localMs(year: Int, month: Int, day: Int): Long = java.util.Calendar.getInstance().apply {
            set(year, month, day, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals(null, resolveActiveRecapYear(localMs(2026, java.util.Calendar.DECEMBER, 3)))
        assertEquals(null, resolveActiveRecapYear(localMs(2027, java.util.Calendar.DECEMBER, 1)))
        assertEquals(2027, resolveActiveRecapYear(localMs(2027, java.util.Calendar.DECEMBER, 2)))
        assertEquals(2027, resolveActiveRecapYear(localMs(2028, java.util.Calendar.JANUARY, 4)))
        assertEquals(null, resolveActiveRecapYear(localMs(2028, java.util.Calendar.JANUARY, 6)))

        val ed27 = getRecapEdition(2027)
        val ed28 = getRecapEdition(2028)
        assertTrue(ed27.code != ed28.code)
        assertTrue(ed27.accentPrimaryHex != ed28.accentPrimaryHex)

        val dec2 = localMs(2027, java.util.Calendar.DECEMBER, 2)
        val enough = (1..5).map { idx ->
            ListeningEvent(
                id = "ev-$idx",
                videoId = "vid-$idx",
                title = "Track $idx",
                artist = "Artist ${idx % 2}",
                genre = if (idx <= 3) "Electronic" else "Indie",
                durationMs = 180_000L,
                listenedMs = 180_000L,
                playedAtMs = dec2 - idx * 60_000L,
            )
        }
        val state = getRecapSeasonState(enough, dec2)
        assertTrue(state.isSeasonActive)
        assertTrue(state.isVisible)
        assertEquals(2027, state.recapYear)
        assertEquals("Electronic", state.summary.topGenres.first().name)
        assertEquals(60, state.summary.topGenres.first().percent)
        assertTrue(state.summary.soundDna.personalityTitle.isNotBlank())
        assertTrue(state.summary.soundDna.personalitySummary.isNotBlank())
    }
}

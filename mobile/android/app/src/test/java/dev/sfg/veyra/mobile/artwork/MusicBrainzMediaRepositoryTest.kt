package dev.sfg.veyra.mobile.artwork

import dev.sfg.veyra.mobile.model.Track
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicBrainzMediaRepositoryTest {

    private fun jsonClient(handler: (String) -> Pair<Int, String>): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                val (code, body) = handler(url)
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

    @Test
    fun `resolveCoverArtwork maps MusicBrainz release group to Cover Art Archive 1200px URL`() = runBlocking {
        val client = jsonClient { url ->
            when {
                url.contains("musicbrainz.org/ws/2/release-group") -> 200 to """
                    {
                      "release-groups": [
                        {
                          "id": "rg-123",
                          "title": "Currents",
                          "first-release-date": "2015-07-17",
                          "artist-credit": [{ "name": "Tame Impala" }]
                        }
                      ]
                    }
                """.trimIndent()
                url.contains("coverartarchive.org/release-group/rg-123") -> 200 to """
                    {
                      "images": [
                        {
                          "front": true,
                          "image": "https://coverartarchive.org/release-group/rg-123/orig.jpg",
                          "thumbnails": { "1200": "https://coverartarchive.org/release-group/rg-123/1200.jpg" }
                        }
                      ]
                    }
                """.trimIndent()
                else -> 404 to ""
            }
        }
        val repo = MusicBrainzMediaRepository(client)
        val artwork = repo.resolveCoverArtwork(
            Track(
                id = "t1",
                title = "Let It Happen (Official Audio)",
                artist = "Tame Impala - Topic",
                album = "Currents",
            )
        )

        assertEquals("t1", artwork?.trackId)
        assertEquals("https://coverartarchive.org/release-group/rg-123/1200.jpg", artwork?.staticUrl)
    }

    @Test
    fun `resolveFanartArtistImages requires non-blank API key and parses media URLs`() = runBlocking {
        val client = jsonClient { url ->
            when {
                url.contains("musicbrainz.org/ws/2/artist") -> 200 to """
                    { "artists": [{ "id": "art-42", "name": "Tame Impala" }] }
                """.trimIndent()
                url.contains("webservice.fanart.tv/v3/music/art-42") -> 200 to """
                    {
                      "artistthumb": [{ "url": "https://fanart.tv/thumb.jpg" }],
                      "artistbackground": [{ "url": "https://fanart.tv/bg.jpg" }],
                      "hdmusiclogo": [{ "url": "https://fanart.tv/logo.png" }]
                    }
                """.trimIndent()
                else -> 404 to ""
            }
        }
        val repo = MusicBrainzMediaRepository(client)

        assertNull(repo.resolveFanartArtistImages("Tame Impala", ""))
        val media = repo.resolveFanartArtistImages("Tame Impala", "test-key")
        assertEquals("art-42", media?.mbid)
        assertEquals("https://fanart.tv/thumb.jpg", media?.portraitUrl)
        assertEquals("https://fanart.tv/bg.jpg", media?.wideUrl)
        assertEquals("https://fanart.tv/logo.png", media?.logoUrl)
    }
}

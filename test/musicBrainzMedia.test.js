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

import test from 'node:test';
import assert from 'node:assert/strict';
import {
  cleanMediaLookupQuery,
  lookupArtistMbid,
  lookupFanartArtistImages,
  lookupReleaseGroupCover
} from '../src/app/browse/musicBrainzMedia.js';

function stubResponse(payload, ok = true) {
  return {
    ok,
    status: ok ? 200 : 404,
    async json() {
      return payload;
    }
  };
}

test('cleanMediaLookupQuery strips YouTube topic and official tags', () => {
  assert.equal(cleanMediaLookupQuery('Daft Punk - Topic'), 'Daft Punk');
  assert.equal(cleanMediaLookupQuery('Midnight City (Official Video)'), 'Midnight City');
  assert.equal(cleanMediaLookupQuery('Instant Crush [Lyrics]'), 'Instant Crush');
});

test('lookupArtistMbid resolves matching artist ID', async () => {
  const fetcher = async (url) => {
    assert.match(String(url), /musicbrainz\.org\/ws\/2\/artist/);
    return stubResponse({
      artists: [
        { id: '056e4f3e-d505-4dad-8ec1-d04f521cbb56', name: 'Daft Punk', country: 'FR' }
      ]
    });
  };

  const artist = await lookupArtistMbid('Daft Punk - Topic', { fetcher, useRateLimit: false });
  assert.deepEqual(artist, {
    mbid: '056e4f3e-d505-4dad-8ec1-d04f521cbb56',
    name: 'Daft Punk',
    country: 'FR',
    disambiguation: ''
  });
});

test('lookupReleaseGroupCover resolves Cover Art Archive front cover and year', async () => {
  const fetcher = async (url) => {
    const raw = String(url);
    if (raw.includes('musicbrainz.org/ws/2/release-group')) {
      return stubResponse({
        'release-groups': [
          {
            id: 'rg-ram-1234',
            title: 'Random Access Memories',
            'first-release-date': '2013-05-17',
            'artist-credit': [{ name: 'Daft Punk' }]
          }
        ]
      });
    }
    if (raw.includes('coverartarchive.org/release-group/rg-ram-1234')) {
      return stubResponse({
        images: [
          {
            front: true,
            image: 'https://coverartarchive.org/release-group/rg-ram-1234/orig.jpg',
            thumbnails: { '1200': 'https://coverartarchive.org/release-group/rg-ram-1234/1200.jpg' }
          }
        ]
      });
    }
    return stubResponse(null, false);
  };

  const cover = await lookupReleaseGroupCover(
    { artist: 'Daft Punk', album: 'Random Access Memories' },
    { fetcher, useRateLimit: false }
  );
  assert.deepEqual(cover, {
    mbid: 'rg-ram-1234',
    title: 'Random Access Memories',
    artist: 'Daft Punk',
    staticUrl: 'https://coverartarchive.org/release-group/rg-ram-1234/1200.jpg',
    releaseDate: '2013-05-17',
    year: '2013'
  });
});

test('lookupFanartArtistImages skips without key and parses assets with key', async () => {
  const skipped = await lookupFanartArtistImages('mbid-1', '', {
    fetcher: async () => {
      throw new Error('Should not fetch when API key is blank');
    }
  });
  assert.equal(skipped, null);

  const fanart = await lookupFanartArtistImages('mbid-1', 'demo-key', {
    fetcher: async (url) => {
      assert.match(String(url), /webservice\.fanart\.tv\/v3\/music\/mbid-1\?api_key=demo-key/);
      return stubResponse({
        artistthumb: [{ url: 'https://assets.fanart.tv/thumb.jpg' }],
        artistbackground: [{ url: 'https://assets.fanart.tv/bg.jpg' }],
        hdmusiclogo: [{ url: 'https://assets.fanart.tv/logo.png' }]
      });
    }
  });

  assert.deepEqual(fanart, {
    portraitUrl: 'https://assets.fanart.tv/thumb.jpg',
    wideUrl: 'https://assets.fanart.tv/bg.jpg',
    logoUrl: 'https://assets.fanart.tv/logo.png'
  });
});

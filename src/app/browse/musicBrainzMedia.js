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

const MB_API = 'https://musicbrainz.org/ws/2';
const CAA_API = 'https://coverartarchive.org';
const FANART_API = 'https://webservice.fanart.tv/v3/music';
const MB_MIN_INTERVAL_MS = 1100;

const artistCache = new Map();
const coverCache = new Map();
const fanartArtistCache = new Map();
const fanartAlbumCache = new Map();

let mbRateChain = Promise.resolve();
let lastMbRequestAt = 0;

function scheduleMbRequest(fn) {
  const run = async () => {
    const waitMs = Math.max(0, lastMbRequestAt + MB_MIN_INTERVAL_MS - Date.now());
    if (waitMs > 0) await new Promise((resolve) => setTimeout(resolve, waitMs));
    lastMbRequestAt = Date.now();
    return fn();
  };
  const next = mbRateChain.catch(() => {}).then(run);
  mbRateChain = next.catch(() => {});
  return next;
}

export function cleanMediaLookupQuery(value = '') {
  return String(value || '')
    .replace(/\s*-\s*topic$/i, '')
    .replace(/\s*[\(\[]\s*(?:official\s*(?:music\s*)?(?:video|audio)|lyrics?|lyric\s*video|visualizer|hd|4k|explicit)\s*[\)\]]/gi, '')
    .replace(/\s+/g, ' ')
    .trim();
}

function normalizeText(value = '') {
  return cleanMediaLookupQuery(value)
    .normalize('NFKD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .replace(/&/g, ' and ')
    .replace(/[^a-z0-9]+/g, ' ')
    .trim();
}

function looseTextMatch(left = '', right = '') {
  const a = normalizeText(left);
  const b = normalizeText(right);
  if (!a || !b) return false;
  return a === b || a.includes(b) || b.includes(a);
}

function luceneEscape(value = '') {
  return cleanMediaLookupQuery(value).replace(/([+\-&|!(){}[\]^"~*?:\\/])/g, '\\$1');
}

function pickBestCoverImage(payload = {}) {
  const images = Array.isArray(payload.images) ? payload.images : [];
  const front = images.find((img) => img?.front) || images[0];
  if (!front) return '';
  return front.thumbnails?.['1200'] || front.thumbnails?.large || front.image || '';
}

function pickYear(dateText = '') {
  return String(dateText || '').match(/\b(19|20)\d{2}\b/)?.[0] || '';
}

async function fetchJson(url, fetcher, headers = {}) {
  const response = await fetcher(url, {
    headers: {
      Accept: 'application/json',
      ...headers
    }
  });
  if (!response?.ok) return null;
  return response.json().catch(() => null);
}

export async function lookupArtistMbid(artistName, { fetcher = fetch, useRateLimit = fetcher === fetch } = {}) {
  const cleaned = cleanMediaLookupQuery(artistName);
  if (!cleaned) return null;

  const key = normalizeText(cleaned);
  if (!key) return null;
  if (artistCache.has(key)) return artistCache.get(key);

  const query = `artist:"${luceneEscape(cleaned)}"`;
  const url = `${MB_API}/artist?query=${encodeURIComponent(query)}&limit=3&fmt=json`;

  try {
    const run = () => fetchJson(url, fetcher);
    const payload = useRateLimit ? await scheduleMbRequest(run) : await run();
    const candidates = Array.isArray(payload?.artists) ? payload.artists : [];
    const match = candidates.find((item) => item?.id && looseTextMatch(item.name, cleaned)) || candidates[0];
    if (!match?.id || !looseTextMatch(match.name, cleaned)) {
      artistCache.set(key, null);
      return null;
    }

    const result = {
      mbid: match.id,
      name: match.name || cleaned,
      country: match.country || '',
      disambiguation: match.disambiguation || ''
    };
    artistCache.set(key, result);
    return result;
  } catch {
    return null;
  }
}

export async function lookupReleaseGroupCover(
  { artist = '', album = '', title = '' } = {},
  { fetcher = fetch, useRateLimit = fetcher === fetch } = {}
) {
  const cleanArtist = cleanMediaLookupQuery(artist);
  const cleanRelease = cleanMediaLookupQuery(album || title);
  if (!cleanArtist || !cleanRelease) return null;

  const cacheKey = `${normalizeText(cleanArtist)}::${normalizeText(cleanRelease)}`;
  if (coverCache.has(cacheKey)) return coverCache.get(cacheKey);

  const query = `release:"${luceneEscape(cleanRelease)}" AND artist:"${luceneEscape(cleanArtist)}"`;
  const mbUrl = `${MB_API}/release-group?query=${encodeURIComponent(query)}&limit=4&fmt=json`;

  try {
    const runMb = () => fetchJson(mbUrl, fetcher);
    const mbPayload = useRateLimit ? await scheduleMbRequest(runMb) : await runMb();
    const groups = Array.isArray(mbPayload?.['release-groups']) ? mbPayload['release-groups'] : [];
    const match = groups.find((group) => {
      if (!group?.id || !looseTextMatch(group.title, cleanRelease)) return false;
      const creditNames = (group['artist-credit'] || []).map((credit) => credit?.name || credit?.artist?.name || '');
      return creditNames.some((credit) => looseTextMatch(credit, cleanArtist));
    });

    if (!match?.id) {
      coverCache.set(cacheKey, null);
      return null;
    }

    const releaseDate = String(match['first-release-date'] || '').trim();
    const year = pickYear(releaseDate);
    const caaPayload = await fetchJson(`${CAA_API}/release-group/${encodeURIComponent(match.id)}`, fetcher);
    const staticUrl = pickBestCoverImage(caaPayload);

    const result = {
      mbid: match.id,
      title: match.title || cleanRelease,
      artist: cleanArtist,
      staticUrl,
      releaseDate,
      year
    };
    coverCache.set(cacheKey, result);
    return result;
  } catch {
    return null;
  }
}

export async function lookupFanartArtistImages(mbid, apiKey, { fetcher = fetch } = {}) {
  const id = String(mbid || '').trim();
  const key = String(apiKey || '').trim();
  if (!id || !key) return null;

  const cacheKey = `${id}::${key}`;
  if (fanartArtistCache.has(cacheKey)) return fanartArtistCache.get(cacheKey);

  try {
    const url = `${FANART_API}/${encodeURIComponent(id)}?api_key=${encodeURIComponent(key)}`;
    const payload = await fetchJson(url, fetcher);
    if (!payload) return null;

    const portraitUrl = payload.artistthumb?.[0]?.url || '';
    const wideUrl = payload.artistbackground?.[0]?.url || payload.musicbanner?.[0]?.url || '';
    const logoUrl = payload.hdmusiclogo?.[0]?.url || payload.musiclogo?.[0]?.url || '';
    const result = (portraitUrl || wideUrl || logoUrl)
      ? { portraitUrl, wideUrl, logoUrl }
      : null;

    fanartArtistCache.set(cacheKey, result);
    return result;
  } catch {
    return null;
  }
}

export async function lookupFanartAlbumCover(releaseGroupMbid, apiKey, { fetcher = fetch } = {}) {
  const id = String(releaseGroupMbid || '').trim();
  const key = String(apiKey || '').trim();
  if (!id || !key) return '';

  const cacheKey = `${id}::${key}`;
  if (fanartAlbumCache.has(cacheKey)) return fanartAlbumCache.get(cacheKey);

  try {
    const url = `${FANART_API}/albums/${encodeURIComponent(id)}?api_key=${encodeURIComponent(key)}`;
    const payload = await fetchJson(url, fetcher);
    const entry = payload?.albums?.[id];
    const coverUrl = entry?.albumcover?.[0]?.url || entry?.cdart?.[0]?.url || '';
    fanartAlbumCache.set(cacheKey, coverUrl);
    return coverUrl;
  } catch {
    return '';
  }
}

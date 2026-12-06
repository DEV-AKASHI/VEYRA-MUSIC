/*
 * Copyright (C) 2026 SFG545 / AKASHI DEV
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

export const RECAP_PERIODS = ['week', 'month', 'year', 'all'];
export const MINIMUM_LISTEN_MS = 30_000;
export const MAX_STORED_LISTENING_EVENTS = 10_000;
export const RECAP_FIRST_RELEASE_YEAR = 2027;
export const RECAP_SEASON_MIN_PLAYS = 5;
export const RECAP_SEASON_MIN_MINUTES = 10;

const RECAP_EDITIONS = [
  {
    code: 'AURORA_PULSE',
    name: 'Aurora Pulse',
    accentPrimary: '#7C3AED',
    accentSecondary: '#38BDF8',
    accentTertiary: '#2DD4BF',
    surfaceTint: '#111630',
    cyberAccent: '#00F0FF',
    cyberHighlight: '#E9FF32'
  },
  {
    code: 'CRIMSON_ECLIPSE',
    name: 'Crimson Eclipse',
    accentPrimary: '#E11D48',
    accentSecondary: '#F97316',
    accentTertiary: '#A855F7',
    surfaceTint: '#1F1020',
    cyberAccent: '#FF2A6D',
    cyberHighlight: '#FFE600'
  },
  {
    code: 'EMERALD_ECHO',
    name: 'Emerald Echo',
    accentPrimary: '#10B981',
    accentSecondary: '#06B6D4',
    accentTertiary: '#6366F1',
    surfaceTint: '#0C1F1D',
    cyberAccent: '#00FFA3',
    cyberHighlight: '#38BDF8'
  },
  {
    code: 'SOLAR_PRISM',
    name: 'Solar Prism',
    accentPrimary: '#F59E0B',
    accentSecondary: '#EC4899',
    accentTertiary: '#60A5FA',
    surfaceTint: '#1E162B',
    cyberAccent: '#FFB800',
    cyberHighlight: '#00F0FF'
  }
];

export function getRecapEdition(year = RECAP_FIRST_RELEASE_YEAR) {
  const safeYear = Math.max(RECAP_FIRST_RELEASE_YEAR, Math.round(Number(year) || RECAP_FIRST_RELEASE_YEAR));
  const idx = (safeYear - RECAP_FIRST_RELEASE_YEAR) % RECAP_EDITIONS.length;
  return { year: safeYear, ...RECAP_EDITIONS[idx] };
}

export function resolveActiveRecapYear(nowMs = Date.now(), firstReleaseYear = RECAP_FIRST_RELEASE_YEAR) {
  const d = new Date(nowMs);
  const year = d.getFullYear();
  const month = d.getMonth(); // 0 = Jan, 11 = Dec
  const day = d.getDate();
  if (month === 11 && day >= 2 && year >= firstReleaseYear) {
    return year;
  }
  if (month === 0 && day <= 5 && (year - 1) >= firstReleaseYear) {
    return year - 1;
  }
  return null;
}

export function getNextRecapReleaseYear(nowMs = Date.now(), firstReleaseYear = RECAP_FIRST_RELEASE_YEAR) {
  const active = resolveActiveRecapYear(nowMs, firstReleaseYear);
  if (active !== null) return active;
  const d = new Date(nowMs);
  const year = d.getFullYear();
  if (year < firstReleaseYear) return firstReleaseYear;
  return year;
}

function cleanText(value) {
  return String(value || '').trim().replace(/\s+/g, ' ');
}

function primaryArtistName(artist) {
  const raw = cleanText(artist);
  if (!raw) return '';
  return cleanText(raw.split(/\s*(?:,|&|•|feat\.?|ft\.?)\s*/i)[0]);
}

function normalizePlayTime(playedAt, fallback = Date.now()) {
  if (typeof playedAt === 'number' && Number.isFinite(playedAt) && playedAt > 0) return Math.round(playedAt);
  const parsed = Date.parse(String(playedAt || ''));
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
}

export function shouldCountListen(durationMs, listenedMs) {
  const listened = Math.max(0, Number(listenedMs) || 0);
  const duration = Math.max(0, Number(durationMs) || 0);
  if (listened >= MINIMUM_LISTEN_MS) return true;
  return duration >= 10_000 && listened >= duration * 0.5;
}

export function normalizeListeningEvent(raw = {}) {
  const videoId = cleanText(raw.videoId || raw.id);
  const title = cleanText(raw.title);
  if (!videoId || !title) return null;
  const playedAt = normalizePlayTime(raw.playedAt);
  const id = cleanText(raw.id) || `veyra:${videoId}:${playedAt}`;
  return {
    id,
    videoId,
    title,
    artist: cleanText(raw.artist),
    album: cleanText(raw.album),
    artworkUrl: cleanText(raw.artworkUrl),
    durationMs: Math.max(0, Math.round(Number(raw.durationMs) || 0)),
    listenedMs: Math.max(0, Math.round(Number(raw.listenedMs) || 0)),
    bpm: Number(raw.bpm) > 0 ? Number(raw.bpm) : 0,
    musicalKey: cleanText(raw.musicalKey),
    genre: cleanText(raw.genre),
    source: cleanText(raw.source) || 'veyra',
    playedAt
  };
}

export function mergeListeningEvents(existing = [], incoming = []) {
  const byId = new Map();
  for (const item of [...existing, ...incoming]) {
    const clean = normalizeListeningEvent(item);
    if (!clean) continue;
    const prev = byId.get(clean.id);
    if (!prev) {
      byId.set(clean.id, clean);
      continue;
    }
    byId.set(clean.id, {
      ...prev,
      artist: prev.artist || clean.artist,
      album: prev.album || clean.album,
      artworkUrl: prev.artworkUrl || clean.artworkUrl,
      durationMs: Math.max(prev.durationMs, clean.durationMs),
      listenedMs: Math.max(prev.listenedMs, clean.listenedMs),
      bpm: prev.bpm || clean.bpm,
      musicalKey: prev.musicalKey || clean.musicalKey,
      genre: prev.genre || clean.genre
    });
  }
  return Array.from(byId.values())
    .sort((a, b) => b.playedAt - a.playedAt)
    .slice(0, MAX_STORED_LISTENING_EVENTS);
}

function periodBoundsMs(period, nowMs, targetYear = null) {
  if (Number.isFinite(targetYear) && targetYear >= 2000 && period === 'year') {
    return {
      since: new Date(targetYear, 0, 1).getTime(),
      until: Math.min(nowMs + 60_000, new Date(targetYear + 1, 0, 1).getTime() - 1)
    };
  }
  if (period === 'week') return { since: nowMs - 7 * 24 * 60 * 60 * 1000, until: nowMs + 60_000 };
  if (period === 'month') return { since: nowMs - 30 * 24 * 60 * 60 * 1000, until: nowMs + 60_000 };
  if (period === 'year') {
    const d = new Date(nowMs);
    return { since: new Date(d.getFullYear(), 0, 1).getTime(), until: nowMs + 60_000 };
  }
  return { since: 0, until: nowMs + 60_000 };
}

function dateKeyLocal(ms) {
  const d = new Date(ms);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

function computeLongestStreakDays(dateKeys) {
  if (!dateKeys.length) return 0;
  const sorted = [...dateKeys].sort();
  let best = 1;
  let current = 1;
  for (let i = 1; i < sorted.length; i++) {
    const prevMs = Date.parse(`${sorted[i - 1]}T00:00:00Z`);
    const curMs = Date.parse(`${sorted[i]}T00:00:00Z`);
    const diffDays = Math.round((curMs - prevMs) / 86_400_000);
    if (diffDays === 1) {
      current += 1;
      if (current > best) best = current;
    } else if (diffDays > 1) {
      current = 1;
    }
  }
  return best;
}

function deriveArchetype({ averageBpm, peakHour, uniqueArtists, totalPlays }) {
  if (!totalPlays) return 'quiet';
  if (peakHour >= 22 || peakHour <= 4) return 'night_owl';
  if (averageBpm >= 122) return 'high_tempo';
  if (uniqueArtists >= Math.max(8, Math.round(totalPlays * 0.45))) return 'explorer';
  return 'audiophile';
}

function buildPersonalityCopy({ archetype, peakHourLabel, averageBpm, dominantKey, topGenre }) {
  const genreHint = topGenre ? ` con fuerte inclinación hacia ${topGenre}` : '';
  const bpmHint = averageBpm ? ` a ${averageBpm} BPM de pulso medio` : '';
  const keyHint = dominantKey ? ` y preferencia por tonalidad ${dominantKey}` : '';

  switch (archetype) {
    case 'night_owl':
      return {
        title: 'Ritual de Madrugada',
        summary: `Tu oído cobra vida cuando baja el ruido (${peakHourLabel})${genreHint}${bpmHint}${keyHint}.`
      };
    case 'high_tempo':
      return {
        title: 'Pulso Eléctrico',
        summary: `Prefieres energía directa y ritmo constante${bpmHint}${genreHint}, marcando tu mejor hora en ${peakHourLabel}.`
      };
    case 'explorer':
      return {
        title: 'Explorador Incansable',
        summary: `Siempre saltas entre nuevas escenas y voces distintas${genreHint}, sin quedarte quieto en una sola ruta (${peakHourLabel}).`
      };
    case 'audiophile':
      return {
        title: 'Melómano Fiel',
        summary: `Vuelves a tus discos esenciales con atención al detalle${genreHint}${bpmHint}${keyHint}.`
      };
    default:
      return {
        title: 'En Pausa',
        summary: 'Aún estamos recolectando tus primeras sesiones de escucha.'
      };
  }
}

export function aggregateRecap(events = [], period = 'year', nowMs = Date.now(), options = {}) {
  const safePeriod = RECAP_PERIODS.includes(period) ? period : 'year';
  const targetYear = Number.isFinite(options?.targetYear) ? Number(options.targetYear) : null;
  const { since, until } = periodBoundsMs(safePeriod, nowMs, targetYear);
  const scoped = events
    .map(normalizeListeningEvent)
    .filter((ev) => ev && ev.playedAt >= since && ev.playedAt <= until);

  if (!scoped.length) {
    return {
      period: safePeriod,
      hasData: false,
      totalPlays: 0,
      totalListenedMs: 0,
      totalMinutes: 0,
      uniqueTracks: 0,
      uniqueArtists: 0,
      activeDays: 0,
      longestStreakDays: 0,
      peakDay: null,
      peakHour: 0,
      peakHourLabel: '--:00',
      topSongs: [],
      topArtists: [],
      topAlbums: [],
      topGenres: [],
      soundDna: {
        averageBpm: 0,
        dominantKey: '',
        archetype: 'quiet',
        personalityTitle: 'En Pausa',
        personalitySummary: 'Aún estamos recolectando tus primeras sesiones de escucha.'
      },
      playlistTracks: []
    };
  }

  let totalListenedMs = 0;
  let bpmSum = 0;
  let bpmCount = 0;
  const songsMap = new Map();
  const artistsMap = new Map();
  const albumsMap = new Map();
  const genresMap = new Map();
  const keysMap = new Map();
  const daysMap = new Map();
  const hours = new Array(24).fill(0);

  for (const ev of scoped) {
    const ms = Math.max(ev.listenedMs, ev.durationMs > 0 ? Math.min(ev.durationMs, 180_000) : 180_000);
    totalListenedMs += ms;

    const d = new Date(ev.playedAt);
    hours[d.getHours()] += 1;
    const dayKey = dateKeyLocal(ev.playedAt);
    const dayEntry = daysMap.get(dayKey) || { dateKey: dayKey, plays: 0, listenedMs: 0 };
    dayEntry.plays += 1;
    dayEntry.listenedMs += ms;
    daysMap.set(dayKey, dayEntry);

    const songEntry = songsMap.get(ev.videoId) || {
      id: ev.videoId,
      videoId: ev.videoId,
      title: ev.title,
      artist: ev.artist,
      album: ev.album,
      artworkUrl: ev.artworkUrl,
      durationMs: ev.durationMs,
      bpm: ev.bpm,
      musicalKey: ev.musicalKey,
      genre: ev.genre,
      playCount: 0,
      listenedMs: 0
    };
    songEntry.playCount += 1;
    songEntry.listenedMs += ms;
    if (!songEntry.artworkUrl && ev.artworkUrl) songEntry.artworkUrl = ev.artworkUrl;
    if (!songEntry.bpm && ev.bpm) songEntry.bpm = ev.bpm;
    if (!songEntry.musicalKey && ev.musicalKey) songEntry.musicalKey = ev.musicalKey;
    songsMap.set(ev.videoId, songEntry);

    const artistName = primaryArtistName(ev.artist);
    if (artistName) {
      const artistKey = artistName.toLowerCase();
      const artistEntry = artistsMap.get(artistKey) || {
        name: artistName,
        artworkUrl: ev.artworkUrl,
        playCount: 0,
        listenedMs: 0
      };
      artistEntry.playCount += 1;
      artistEntry.listenedMs += ms;
      if (!artistEntry.artworkUrl && ev.artworkUrl) artistEntry.artworkUrl = ev.artworkUrl;
      artistsMap.set(artistKey, artistEntry);
    }

    if (ev.album) {
      const albumKey = `${ev.album.toLowerCase()}::${(artistName || '').toLowerCase()}`;
      const albumEntry = albumsMap.get(albumKey) || {
        title: ev.album,
        artist: artistName || ev.artist,
        artworkUrl: ev.artworkUrl,
        playCount: 0,
        listenedMs: 0
      };
      albumEntry.playCount += 1;
      albumEntry.listenedMs += ms;
      if (!albumEntry.artworkUrl && ev.artworkUrl) albumEntry.artworkUrl = ev.artworkUrl;
      albumsMap.set(albumKey, albumEntry);
    }

    if (ev.genre) {
      const gKey = ev.genre.toLowerCase();
      const gEntry = genresMap.get(gKey) || { name: ev.genre, count: 0 };
      gEntry.count += 1;
      genresMap.set(gKey, gEntry);
    }

    if (ev.bpm > 0) {
      bpmSum += ev.bpm;
      bpmCount += 1;
    }
    if (ev.musicalKey) {
      keysMap.set(ev.musicalKey, (keysMap.get(ev.musicalKey) || 0) + 1);
    }
  }

  const byScoreDesc = (a, b) => (b.playCount - a.playCount) || (b.listenedMs - a.listenedMs);
  const topSongs = Array.from(songsMap.values()).sort(byScoreDesc).slice(0, 25);
  const topArtists = Array.from(artistsMap.values()).sort(byScoreDesc).slice(0, 10);
  const topAlbums = Array.from(albumsMap.values()).sort(byScoreDesc).slice(0, 6);
  const totalGenreTags = Array.from(genresMap.values()).reduce((sum, item) => sum + item.count, 0);
  const topGenres = Array.from(genresMap.values())
    .sort((a, b) => b.count - a.count)
    .slice(0, 5)
    .map((item) => ({
      ...item,
      percent: totalGenreTags > 0 ? Math.max(1, Math.round((item.count / totalGenreTags) * 100)) : 0
    }));
  const dominantKey = Array.from(keysMap.entries()).sort((a, b) => b[1] - a[1])[0]?.[0] || '';
  const averageBpm = bpmCount ? Math.round(bpmSum / bpmCount) : 0;

  let peakHour = 0;
  for (let h = 1; h < 24; h++) {
    if (hours[h] > hours[peakHour]) peakHour = h;
  }
  const nextHour = (peakHour + 1) % 24;
  const peakHourLabel = `${String(peakHour).padStart(2, '0')}:00 - ${String(nextHour).padStart(2, '0')}:00`;

  const dayList = Array.from(daysMap.values());
  const peakDayRaw = dayList.slice().sort((a, b) => (b.plays - a.plays) || (b.listenedMs - a.listenedMs))[0] || null;
  const peakDay = peakDayRaw
    ? { dateKey: peakDayRaw.dateKey, plays: peakDayRaw.plays, minutes: Math.max(1, Math.round(peakDayRaw.listenedMs / 60_000)) }
    : null;
  const archetype = deriveArchetype({
    averageBpm,
    peakHour,
    uniqueArtists: artistsMap.size,
    totalPlays: scoped.length
  });
  const personality = buildPersonalityCopy({
    archetype,
    peakHourLabel,
    averageBpm,
    dominantKey,
    topGenre: topGenres[0]?.name || ''
  });

  return {
    period: safePeriod,
    hasData: true,
    totalPlays: scoped.length,
    totalListenedMs,
    totalMinutes: Math.max(1, Math.round(totalListenedMs / 60_000)),
    uniqueTracks: songsMap.size,
    uniqueArtists: artistsMap.size,
    activeDays: dayList.length,
    longestStreakDays: computeLongestStreakDays(dayList.map((d) => d.dateKey)),
    peakDay,
    peakHour,
    peakHourLabel,
    topSongs: topSongs.slice(0, 10),
    topArtists,
    topAlbums,
    topGenres,
    soundDna: {
      averageBpm,
      dominantKey,
      archetype,
      personalityTitle: personality.title,
      personalitySummary: personality.summary
    },
    playlistTracks: topSongs.map((song) => ({
      id: song.videoId,
      title: song.title,
      artist: song.artist,
      album: song.album,
      artworkUrl: song.artworkUrl,
      durationSeconds: Math.round((song.durationMs || 0) / 1000)
    }))
  };
}

export function getRecapSeasonState(events = [], nowMs = Date.now(), { previewEnabled = false, firstReleaseYear = RECAP_FIRST_RELEASE_YEAR } = {}) {
  const activeYear = resolveActiveRecapYear(nowMs, firstReleaseYear);
  const recapYear = activeYear ?? getNextRecapReleaseYear(nowMs, firstReleaseYear);
  const scopedSummary = aggregateRecap(events, 'year', nowMs, {
    targetYear: activeYear ?? (previewEnabled ? new Date(nowMs).getFullYear() : recapYear)
  });
  const fallbackAll = previewEnabled && !scopedSummary.hasData ? aggregateRecap(events, 'all', nowMs) : scopedSummary;
  const hasMinimumActivity = fallbackAll.totalPlays >= RECAP_SEASON_MIN_PLAYS || fallbackAll.totalMinutes >= RECAP_SEASON_MIN_MINUTES;
  const isSeasonActive = activeYear !== null && hasMinimumActivity;
  const isVisible = isSeasonActive || Boolean(previewEnabled);
  return {
    isSeasonActive,
    isVisible,
    isPreview: Boolean(previewEnabled) && !isSeasonActive,
    recapYear,
    edition: getRecapEdition(recapYear),
    summary: fallbackAll
  };
}

function estimateSectionOffsetMs(sectionTitle = '', index = 0) {
  const s = cleanText(sectionTitle).toLowerCase();
  const day = 86_400_000;
  if (/today|hoy/.test(s)) return index * 180_000;
  if (/yesterday|ayer/.test(s)) return day + index * 180_000;
  if (/this week|esta semana/.test(s)) return 3 * day + index * 180_000;
  if (/last week|semana pasada/.test(s)) return 9 * day + index * 180_000;
  if (/this month|este mes/.test(s)) return 16 * day + index * 180_000;
  if (/last month|mes pasado/.test(s)) return 40 * day + index * 180_000;
  return (45 + index * 2) * day;
}

export function historyFeedToListeningEvents(feed, nowMs = Date.now()) {
  const sections = Array.isArray(feed?.sections) ? feed.sections : [];
  const events = [];
  sections.forEach((section, secIdx) => {
    const items = Array.isArray(section?.items) ? section.items : [];
    items.forEach((item, itemIdx) => {
      const videoId = cleanText(item?.id || item?.videoId);
      const title = cleanText(item?.title);
      if (!videoId || !title) return;
      const offset = estimateSectionOffsetMs(section.title, itemIdx);
      const playedAt = Math.max(1, nowMs - offset - secIdx * 60_000);
      const durationMs = Math.max(0, Math.round((Number(item.durationSeconds || item.duration) || 180) * 1000));
      events.push({
        id: `ytm:${secIdx}:${itemIdx}:${videoId}`,
        videoId,
        title,
        artist: cleanText(item.artist || item.subtitle),
        album: cleanText(item.album),
        artworkUrl: cleanText(item.artworkUrl),
        durationMs,
        listenedMs: durationMs || 180_000,
        source: 'ytmusic_history',
        playedAt
      });
    });
  });
  return events;
}

export function parseGoogleTakeoutHistory(rawInput) {
  let entries = [];
  if (Array.isArray(rawInput)) {
    entries = rawInput;
  } else if (typeof rawInput === 'string') {
    const parsed = JSON.parse(rawInput);
    if (Array.isArray(parsed)) entries = parsed;
  }
  const events = [];
  for (const entry of entries) {
    if (!entry || typeof entry !== 'object') continue;
    const header = cleanText(entry.header);
    const titleUrl = cleanText(entry.titleUrl);
    const isMusic = /youtube music/i.test(header) || /music\.youtube\.com/i.test(titleUrl);
    if (!isMusic) continue;

    let videoId = '';
    try {
      const url = new URL(titleUrl);
      videoId = cleanText(url.searchParams.get('v'));
    } catch {
      const match = titleUrl.match(/[?&]v=([^&]+)/);
      videoId = cleanText(match?.[1]);
    }
    if (!videoId) continue;

    const rawTitle = cleanText(entry.title);
    const title = rawTitle.replace(/^(?:Watched|Escuchaste|Viste)\s+/i, '');
    if (!title) continue;

    const rawArtist = cleanText(entry.subtitles?.[0]?.name).replace(/\s*-\s*Topic$/i, '');
    const playedAt = normalizePlayTime(entry.time, 0);
    if (!playedAt) continue;

    events.push({
      id: `takeout:${videoId}:${playedAt}`,
      videoId,
      title,
      artist: rawArtist,
      album: '',
      artworkUrl: `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg`,
      durationMs: 180_000,
      listenedMs: 180_000,
      source: 'takeout',
      playedAt
    });
  }
  return events;
}

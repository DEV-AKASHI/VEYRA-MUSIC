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

import { computed, ref } from 'vue';
import {
  aggregateRecap,
  getRecapEdition,
  getRecapSeasonState,
  historyFeedToListeningEvents,
  mergeListeningEvents,
  parseGoogleTakeoutHistory,
  RECAP_FIRST_RELEASE_YEAR,
  RECAP_PERIODS,
  shouldCountListen
} from '../../../shared/recapEngine.js';
import { supabaseClient } from '../../services/supabaseClient.js';

const RECAP_STORAGE_KEY = 'veyra:recap-events';
const RECAP_PREVIEW_KEY = 'veyra:recap-preview';
const RECAP_DISMISSED_YEAR_KEY = 'veyra:recap-dismissed-year';
const RECAP_ARTIST_PHOTOS_KEY = 'veyra:recap-artist-photos';
const RECAP_ARTIST_GENRES_KEY = 'veyra:recap-artist-genres';

function readJsonMap(key) {
  if (typeof window === 'undefined' || !window.localStorage) return {};
  try {
    const parsed = JSON.parse(window.localStorage.getItem(key) || '{}');
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {};
  } catch {
    return {};
  }
}

function writeJsonValue(key, value) {
  if (typeof window === 'undefined' || !window.localStorage) return;
  try {
    window.localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // Ignore storage quota restrictions.
  }
}

function readStoredEvents() {
  if (typeof window === 'undefined' || !window.localStorage) return [];
  try {
    const raw = window.localStorage.getItem(RECAP_STORAGE_KEY) || '[]';
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? mergeListeningEvents([], parsed) : [];
  } catch {
    return [];
  }
}

function writeStoredEvents(events) {
  if (typeof window === 'undefined' || !window.localStorage) return;
  try {
    window.localStorage.setItem(RECAP_STORAGE_KEY, JSON.stringify(events));
  } catch {
    // Storage quota errors should never disrupt playback.
  }
}

function cleanText(value) {
  return String(value || '').trim().replace(/\s+/g, ' ');
}

export function installVeyraRecapActions(ctx) {
  let activeSession = null;
  let lastProgressFlushAt = 0;
  let enrichingMetadata = false;

  if (typeof window !== 'undefined') {
    try {
      window.localStorage?.removeItem(RECAP_PREVIEW_KEY);
    } catch {
      // Ignore storage access errors.
    }
  }
  const initialDismissed = typeof window !== 'undefined'
    ? Number(window.localStorage?.getItem(RECAP_DISMISSED_YEAR_KEY) || 0) || 0
    : 0;

  ctx.recapPeriod = ref('year');
  ctx.recapEvents = ref(readStoredEvents());
  ctx.recapImporting = ref(false);
  ctx.recapStatusMessage = ref('');
  ctx.recapPreviewEnabled = ref(false);
  ctx.recapDismissedYear = ref(initialDismissed);
  ctx.recapArtistPhotos = ref(readJsonMap(RECAP_ARTIST_PHOTOS_KEY));
  ctx.recapArtistGenres = ref(readJsonMap(RECAP_ARTIST_GENRES_KEY));
  ctx.supabaseKeepAliveAt = ref(supabaseClient.getLastKeepAliveAt());
  ctx.recapPeriods = RECAP_PERIODS;

  ctx.recapSeason = computed(() => getRecapSeasonState(ctx.recapEvents.value, Date.now(), {
    previewEnabled: ctx.recapPreviewEnabled.value,
    firstReleaseYear: RECAP_FIRST_RELEASE_YEAR
  }));

  ctx.recapSummary = computed(() => {
    const season = ctx.recapSeason.value;
    const raw = aggregateRecap(ctx.recapEvents.value, ctx.recapPeriod.value, Date.now(), {
      targetYear: ctx.recapPeriod.value === 'year' && season?.isSeasonActive ? season.recapYear : null
    });
    const finalSummary = (ctx.recapPreviewEnabled.value && ctx.recapPeriod.value === 'year' && !raw.hasData)
      ? aggregateRecap(ctx.recapEvents.value, 'all')
      : raw;
    const photos = ctx.recapArtistPhotos.value || {};
    return {
      ...finalSummary,
      topArtists: finalSummary.topArtists.map((artist) => ({
        ...artist,
        artworkUrl: photos[artist.name.toLowerCase()] || artist.artworkUrl
      }))
    };
  });

  ctx.recapEdition = computed(() => ctx.recapSeason.value?.edition || getRecapEdition(RECAP_FIRST_RELEASE_YEAR));
  ctx.recapVisible = computed(() => Boolean(ctx.recapSeason.value?.isVisible));
  ctx.recapBannerVisible = computed(() => {
    if (!ctx.recapVisible.value || !ctx.recapSummary.value?.hasData) return false;
    return Number(ctx.recapDismissedYear.value) !== Number(ctx.recapEdition.value?.year);
  });

  function persistEvents(nextEvents) {
    ctx.recapEvents.value = nextEvents;
    writeStoredEvents(nextEvents);
  }

  function applyGenreToEvents(artistKey, genre) {
    if (!artistKey || !genre) return;
    let changed = false;
    const next = ctx.recapEvents.value.map((ev) => {
      if (!ev.genre && cleanText(ev.artist).toLowerCase().includes(artistKey)) {
        changed = true;
        return { ...ev, genre };
      }
      return ev;
    });
    if (changed) persistEvents(next);
  }

  ctx.enrichRecapMetadata = async function enrichRecapMetadata() {
    if (enrichingMetadata || !ctx.socket.value?.connected) return;
    const artists = ctx.recapSummary.value?.topArtists?.slice(0, 6) || [];
    if (!artists.length) return;
    enrichingMetadata = true;
    try {
      const nextPhotos = { ...ctx.recapArtistPhotos.value };
      const nextGenres = { ...ctx.recapArtistGenres.value };
      for (const artist of artists) {
        const key = cleanText(artist.name).toLowerCase();
        if (!key) continue;
        if (!nextPhotos[key]) {
          try {
            const searchRes = await ctx.emitWithReply('music:search', { query: artist.name, filter: 'artists' });
            const thumb = cleanText(searchRes?.sections?.flatMap((s) => s.items || []).find((i) => i?.artworkUrl)?.artworkUrl);
            if (thumb) {
              nextPhotos[key] = thumb;
              ctx.recapArtistPhotos.value = { ...nextPhotos };
              writeJsonValue(RECAP_ARTIST_PHOTOS_KEY, nextPhotos);
            }
          } catch {
            // Keep existing song cover fallback silently.
          }
        }
        if (!nextGenres[key]) {
          const sampleAlbum = ctx.recapEvents.value.find((e) => cleanText(e.artist).toLowerCase().includes(key) && e.album)?.album || '';
          try {
            const res = await ctx.emitWithReply('music:itunes-artist-genre', {
              artist: artist.name,
              album: sampleAlbum || artist.name,
              country: 'US'
            });
            const genre = cleanText(res?.genre);
            if (genre) {
              nextGenres[key] = genre;
              ctx.recapArtistGenres.value = { ...nextGenres };
              writeJsonValue(RECAP_ARTIST_GENRES_KEY, nextGenres);
              applyGenreToEvents(key, genre);
            }
          } catch {
            // Optional metadata lookup.
          }
        } else {
          applyGenreToEvents(key, nextGenres[key]);
        }
      }
    } finally {
      enrichingMetadata = false;
    }
  };

  ctx.setRecapPreviewEnabled = function setRecapPreviewEnabled(enabled) {
    const val = Boolean(enabled);
    ctx.recapPreviewEnabled.value = val;
    if (typeof window !== 'undefined' && window.localStorage) {
      window.localStorage.setItem(RECAP_PREVIEW_KEY, val ? '1' : '0');
    }
    if (val) {
      ctx.recapDismissedYear.value = 0;
      if (typeof window !== 'undefined' && window.localStorage) {
        window.localStorage.removeItem(RECAP_DISMISSED_YEAR_KEY);
      }
      void ctx.enrichRecapMetadata();
    }
  };

  ctx.dismissRecapBanner = function dismissRecapBanner() {
    const y = Number(ctx.recapEdition.value?.year || RECAP_FIRST_RELEASE_YEAR);
    ctx.recapDismissedYear.value = y;
    if (typeof window !== 'undefined' && window.localStorage) {
      window.localStorage.setItem(RECAP_DISMISSED_YEAR_KEY, String(y));
    }
  };

  function recordOrUpdateSession(session) {
    if (!session) return;
    const merged = mergeListeningEvents(ctx.recapEvents.value, [
      {
        id: session.eventId,
        videoId: session.videoId,
        title: session.title,
        artist: session.artist,
        album: session.album,
        artworkUrl: session.artworkUrl,
        durationMs: session.durationMs,
        listenedMs: session.listenedMs,
        bpm: session.bpm,
        musicalKey: session.musicalKey,
        genre: session.genre,
        source: 'veyra',
        playedAt: session.startedAt
      }
    ]);
    persistEvents(merged);
  }

  ctx.recapAutoStartStories = ref(false);

  ctx.openVeyraRecap = function openVeyraRecap({ startStories = false } = {}) {
    ctx.recapAutoStartStories.value = Boolean(startStories);
    ctx.navigateToView('recap');
    void ctx.syncRecapCloud?.();
    void ctx.enrichRecapMetadata?.();
  };

  ctx.sendSupabaseKeepAliveNow = async function sendSupabaseKeepAliveNow() {
    const ok = await supabaseClient.keepAlive(true);
    if (ok) {
      ctx.supabaseKeepAliveAt.value = supabaseClient.getLastKeepAliveAt() || Date.now();
    }
    return ok;
  };

  ctx.startVeyraRecapTrack = function startVeyraRecapTrack() {
    const track = ctx.activeTrack.value;
    const videoId = cleanText(track?.youtubeVideoId || track?.id);
    const title = cleanText(track?.title);
    if (!ctx.isPlaying.value || ctx.activeTrackIsLive?.value || !videoId || !title) return;

    const position = Math.max(0, Number(ctx.currentTime.value) || 0);
    const sameTrack = activeSession?.videoId === videoId;
    const isRepeat = sameTrack && position < 2 && activeSession.lastPosition > 5;
    if (sameTrack && !isRepeat) {
      activeSession.lastPosition = position;
      activeSession.lastTickAt = Date.now();
      return;
    }

    if (activeSession?.recorded) {
      recordOrUpdateSession(activeSession);
      if (supabaseClient.isAuthenticated()) {
        const finished = ctx.recapEvents.value.find((e) => e.id === activeSession.eventId);
        if (finished) void supabaseClient.upsertListeningEvents([finished]);
      }
    }

    const startedAt = Date.now();
    const artistVal = track.artist || track.artists?.[0]?.name || ctx.activeArtist?.value || '';
    const analysis = ctx.smartCrossfadeAnalysisCache?.get?.(track.id) || {};
    const artistName = cleanText(typeof artistVal === 'string' ? artistVal : artistVal?.name);
    const cachedGenre = ctx.recapArtistGenres.value?.[artistName.toLowerCase()] || '';
    activeSession = {
      eventId: `veyra:${videoId}:${startedAt}`,
      videoId,
      title,
      artist: artistName,
      album: cleanText(track.album || track.subtitle),
      artworkUrl: cleanText(track.artworkUrl),
      durationMs: Math.max(0, Math.round((Number(ctx.duration.value || track.durationSeconds) || 0) * 1000)),
      listenedMs: 0,
      bpm: Number(analysis.bpm || track.bpm || 0) || 0,
      musicalKey: cleanText(analysis.musicalKey || analysis.key || track.musicalKey || ''),
      genre: cleanText(track.genre || cachedGenre || ''),
      startedAt,
      lastPosition: position,
      lastTickAt: startedAt,
      recorded: false
    };
  };

  ctx.reportVeyraRecapProgress = function reportVeyraRecapProgress() {
    if (!ctx.isPlaying.value) return;
    if (!activeSession) ctx.startVeyraRecapTrack();
    if (!activeSession) return;

    const now = Date.now();
    const position = Math.max(0, Number(ctx.currentTime.value) || 0);
    const posDeltaMs = (position - activeSession.lastPosition) * 1000;
    const wallDeltaMs = Math.max(0, now - activeSession.lastTickAt);
    if (posDeltaMs > 0 && posDeltaMs <= wallDeltaMs + 2500) {
      activeSession.listenedMs += Math.min(posDeltaMs, wallDeltaMs);
    }
    activeSession.lastPosition = position;
    activeSession.lastTickAt = now;
    const durMs = Math.round((Number(ctx.duration.value) || 0) * 1000);
    if (durMs > activeSession.durationMs) activeSession.durationMs = durMs;

    if (!shouldCountListen(activeSession.durationMs, activeSession.listenedMs)) return;

    const firstRecord = !activeSession.recorded;
    if (firstRecord || now - lastProgressFlushAt >= 15_000) {
      activeSession.recorded = true;
      lastProgressFlushAt = now;
      recordOrUpdateSession(activeSession);
      if (firstRecord && supabaseClient.isAuthenticated()) {
        const latest = ctx.recapEvents.value.find((e) => e.id === activeSession.eventId);
        if (latest) void supabaseClient.upsertListeningEvents([latest]);
      }
    }
  };

  ctx.syncRecapCloud = async function syncRecapCloud() {
    if (!supabaseClient.isAuthenticated()) return false;
    try {
      const remote = await supabaseClient.fetchListeningEvents();
      const merged = mergeListeningEvents(ctx.recapEvents.value, remote);
      persistEvents(merged);
      const remoteIds = new Set(remote.map((ev) => ev.id));
      const toUpload = merged.filter((ev) => !remoteIds.has(ev.id));
      if (toUpload.length) await supabaseClient.upsertListeningEvents(toUpload);
      return true;
    } catch {
      return false;
    }
  };

  ctx.importYouTubeMusicHistory = async function importYouTubeMusicHistory() {
    if (!ctx.authState.value?.signedIn || !ctx.socket.value?.connected) {
      ctx.recapStatusMessage.value = 'Inicia sesión en YouTube Music para importar tu historial.';
      return 0;
    }
    ctx.recapImporting.value = true;
    ctx.recapStatusMessage.value = '';
    try {
      const feed = await ctx.emitWithReply('music:history:feed');
      const incoming = historyFeedToListeningEvents(feed);
      const before = new Set(ctx.recapEvents.value.map((e) => e.id));
      const merged = mergeListeningEvents(ctx.recapEvents.value, incoming);
      const added = merged.filter((e) => !before.has(e.id));
      persistEvents(merged);
      if (added.length && supabaseClient.isAuthenticated()) {
        await supabaseClient.upsertListeningEvents(added);
      }
      ctx.recapStatusMessage.value = added.length
        ? `Importadas ${added.length} escuchas desde YouTube Music.`
        : 'Tu historial reciente de YouTube Music ya estaba sincronizado.';
      return added.length;
    } catch (error) {
      ctx.recapStatusMessage.value = error?.message || 'No se pudo leer el historial de YouTube Music.';
      return 0;
    } finally {
      ctx.recapImporting.value = false;
    }
  };

  ctx.importGoogleTakeoutHistoryText = async function importGoogleTakeoutHistoryText(rawText) {
    ctx.recapImporting.value = true;
    ctx.recapStatusMessage.value = '';
    try {
      const incoming = parseGoogleTakeoutHistory(rawText);
      const before = new Set(ctx.recapEvents.value.map((e) => e.id));
      const merged = mergeListeningEvents(ctx.recapEvents.value, incoming);
      const added = merged.filter((e) => !before.has(e.id));
      persistEvents(merged);
      if (added.length && supabaseClient.isAuthenticated()) {
        for (let i = 0; i < added.length; i += 500) {
          await supabaseClient.upsertListeningEvents(added.slice(i, i + 500));
        }
      }
      ctx.recapStatusMessage.value = added.length
        ? `Importadas ${added.length} reproducciones de Google Takeout.`
        : 'No se encontraron nuevas reproducciones de YouTube Music en el archivo.';
      return added.length;
    } catch (error) {
      ctx.recapStatusMessage.value = error?.message || 'El archivo JSON de Takeout no es válido.';
      return 0;
    } finally {
      ctx.recapImporting.value = false;
    }
  };

  ctx.saveRecapPlaylist = async function saveRecapPlaylist() {
    const summary = ctx.recapSummary.value;
    if (!summary?.playlistTracks?.length) return false;
    if (!ctx.authState.value?.signedIn || !ctx.socket.value?.connected) {
      ctx.recapStatusMessage.value = 'Inicia sesión en YouTube Music para guardar la playlist.';
      return false;
    }
    const year = new Date().getFullYear();
    const periodLabel = summary.period === 'week'
      ? 'Semana'
      : summary.period === 'month'
        ? 'Mes'
        : summary.period === 'all'
          ? 'Histórico'
          : String(year);
    const title = `Veyra Recap • ${periodLabel}`;
    const videoIds = summary.playlistTracks.map((t) => t.id).filter(Boolean);
    if (!videoIds.length) return false;
    try {
      const created = await ctx.emitWithReply('music:playlist:create', { title, videoIds });
      await ctx.refreshLibraryAfterMutation?.(created?.id || '');
      ctx.recapStatusMessage.value = `Playlist "${title}" guardada en tu biblioteca.`;
      return true;
    } catch (error) {
      ctx.recapStatusMessage.value = error?.message || 'No se pudo guardar la playlist.';
      return false;
    }
  };
}

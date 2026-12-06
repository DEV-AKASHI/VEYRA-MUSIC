/*
 * Copyright (C) 2026 SFG545 / AKASHI DEV
 *
 * This file is part of Veyra Music.
 */

import assert from 'node:assert/strict';
import test from 'node:test';
import {
  aggregateRecap,
  getRecapEdition,
  getRecapSeasonState,
  historyFeedToListeningEvents,
  mergeListeningEvents,
  parseGoogleTakeoutHistory,
  resolveActiveRecapYear,
  shouldCountListen
} from '../shared/recapEngine.js';

test('shouldCountListen enforces >= 30s or >= 50% threshold', () => {
  assert.equal(shouldCountListen(200_000, 29_000), false);
  assert.equal(shouldCountListen(200_000, 30_000), true);
  assert.equal(shouldCountListen(24_000, 12_000), true);
  assert.equal(shouldCountListen(8_000, 6_000), false);
});

test('mergeListeningEvents deduplicates by id and keeps longest listenedMs', () => {
  const merged = mergeListeningEvents(
    [{ id: 'ev-1', videoId: 'v1', title: 'Track A', artist: 'Artist 1', listenedMs: 32_000, playedAt: 1_000 }],
    [
      { id: 'ev-1', videoId: 'v1', title: 'Track A', artist: 'Artist 1', album: 'Album X', listenedMs: 140_000, playedAt: 1_000 },
      { id: 'ev-2', videoId: 'v2', title: 'Track B', artist: 'Artist 2', listenedMs: 90_000, playedAt: 2_000 }
    ]
  );

  assert.equal(merged.length, 2);
  assert.equal(merged[0].id, 'ev-2');
  assert.equal(merged[1].listenedMs, 140_000);
  assert.equal(merged[1].album, 'Album X');
});

test('aggregateRecap computes period metrics, top songs/artists, streaks, and sound DNA', () => {
  const now = new Date(2026, 6, 15, 23, 0, 0).getTime();
  const day = 86_400_000;
  const events = [
    { id: '1', videoId: 'a', title: 'Midnight Drive', artist: 'Neon Echo', album: 'City Lights', durationMs: 200_000, listenedMs: 180_000, bpm: 128, musicalKey: 'Am', playedAt: now - 2 * day },
    { id: '2', videoId: 'a', title: 'Midnight Drive', artist: 'Neon Echo', album: 'City Lights', durationMs: 200_000, listenedMs: 190_000, bpm: 128, musicalKey: 'Am', playedAt: now - 1 * day },
    { id: '3', videoId: 'b', title: 'Aurora Pulse', artist: 'Sky Flare', album: 'Horizon', durationMs: 180_000, listenedMs: 160_000, bpm: 120, musicalKey: 'C', playedAt: now },
    { id: '4', videoId: 'c', title: 'Old Classic', artist: 'Archive', durationMs: 210_000, listenedMs: 180_000, bpm: 96, playedAt: now - 45 * day }
  ];

  const weekSummary = aggregateRecap(events, 'week', now);
  assert.equal(weekSummary.hasData, true);
  assert.equal(weekSummary.totalPlays, 3);
  assert.equal(weekSummary.longestStreakDays, 3);
  assert.equal(weekSummary.topSongs[0].videoId, 'a');
  assert.equal(weekSummary.topSongs[0].playCount, 2);
  assert.equal(weekSummary.topArtists[0].name, 'Neon Echo');
  assert.equal(weekSummary.soundDna.averageBpm, 125);
  assert.equal(weekSummary.soundDna.dominantKey, 'Am');
  assert.equal(weekSummary.soundDna.archetype, 'night_owl');
  assert.equal(weekSummary.playlistTracks.length, 2);

  const yearSummary = aggregateRecap(events, 'year', now);
  assert.equal(yearSummary.totalPlays, 4);
});

test('historyFeedToListeningEvents maps FEmusic_history shelves into deterministic events', () => {
  const now = Date.UTC(2026, 6, 15, 12, 0, 0);
  const events = historyFeedToListeningEvents({
    sections: [
      { title: 'Today', items: [{ id: 'trk-1', title: 'Song One', artist: 'Band', durationSeconds: 210 }] },
      { title: 'Yesterday', items: [{ id: 'trk-2', title: 'Song Two', artist: 'Solo', durationSeconds: 185 }] }
    ]
  }, now);

  assert.equal(events.length, 2);
  assert.equal(events[0].source, 'ytmusic_history');
  assert.ok(events[0].playedAt > events[1].playedAt);
});

test('parseGoogleTakeoutHistory extracts YouTube Music plays cleanly and ignores regular YouTube', () => {
  const raw = JSON.stringify([
    {
      header: 'YouTube Music',
      title: 'Watched Neon Pulse',
      titleUrl: 'https://music.youtube.com/watch?v=ytm123',
      subtitles: [{ name: 'Synths - Topic' }],
      time: '2026-04-12T18:30:00.000Z'
    },
    {
      header: 'YouTube',
      title: 'Watched Random Vlog',
      titleUrl: 'https://www.youtube.com/watch?v=vlog999',
      time: '2026-04-12T19:00:00.000Z'
    }
  ]);

  const events = parseGoogleTakeoutHistory(raw);
  assert.equal(events.length, 1);
  assert.equal(events[0].videoId, 'ytm123');
  assert.equal(events[0].title, 'Neon Pulse');
  assert.equal(events[0].artist, 'Synths');
  assert.equal(events[0].source, 'takeout');
});

test('seasonal policy unlocks on Dec 2 starting in 2027 through Jan 5 and rotates editions annually', () => {
  assert.equal(resolveActiveRecapYear(new Date(2026, 11, 3, 10, 0, 0).getTime()), null);
  assert.equal(resolveActiveRecapYear(new Date(2027, 11, 1, 23, 59, 0).getTime()), null);
  assert.equal(resolveActiveRecapYear(new Date(2027, 11, 2, 8, 0, 0).getTime()), 2027);
  assert.equal(resolveActiveRecapYear(new Date(2028, 0, 3, 12, 0, 0).getTime()), 2027);
  assert.equal(resolveActiveRecapYear(new Date(2028, 0, 6, 8, 0, 0).getTime()), null);

  const ed2027 = getRecapEdition(2027);
  const ed2028 = getRecapEdition(2028);
  assert.equal(ed2027.year, 2027);
  assert.notEqual(ed2027.code, ed2028.code);
  assert.notEqual(ed2027.accentPrimary, ed2028.accentPrimary);

  const dec2_2027 = new Date(2027, 11, 2, 18, 0, 0).getTime();
  const fewEvents = [
    { id: '1', videoId: 'v1', title: 'S1', artist: 'A1', genre: 'Synthwave', durationMs: 120_000, listenedMs: 60_000, playedAt: dec2_2027 - 10_000 }
  ];
  assert.equal(getRecapSeasonState(fewEvents, dec2_2027).isSeasonActive, false);

  const enoughEvents = [1, 2, 3, 4, 5].map((n) => ({
    id: `ev-${n}`,
    videoId: `v-${n}`,
    title: `Track ${n}`,
    artist: `Artist ${n % 2}`,
    genre: n <= 3 ? 'Electronic' : 'Rock',
    durationMs: 180_000,
    listenedMs: 180_000,
    playedAt: dec2_2027 - n * 60_000
  }));

  const season = getRecapSeasonState(enoughEvents, dec2_2027);
  assert.equal(season.isSeasonActive, true);
  assert.equal(season.isVisible, true);
  assert.equal(season.recapYear, 2027);
  assert.equal(season.summary.topGenres[0].name, 'Electronic');
  assert.equal(season.summary.topGenres[0].percent, 60);
  assert.ok(season.summary.soundDna.personalityTitle.length > 0);
  assert.ok(season.summary.soundDna.personalitySummary.length > 0);
});

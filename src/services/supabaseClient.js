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

import { AUDIO_ANALYSIS_VERSION } from '../../shared/audioAnalysis.js';

const STORAGE_KEYS = {
  SUPABASE_URL: 'veyra_supabase_url',
  SUPABASE_ANON_KEY: 'veyra_supabase_anon_key',
  AUTH_SESSION: 'veyra_supabase_session',
  LAST_PING: 'veyra_supabase_last_ping'
};

const LEGACY_STORAGE_KEYS = {
  SUPABASE_URL: 'orchard_supabase_url',
  SUPABASE_ANON_KEY: 'orchard_supabase_anon_key',
  AUTH_SESSION: 'orchard_supabase_session',
  LAST_PING: 'orchard_supabase_last_ping'
};

const OFFICIAL_SUPABASE_URL = 'https://furkfhzvvgxlyxukqomm.supabase.co';
const OFFICIAL_SUPABASE_KEY = 'sb_publishable_EhOKOAExG8w5rcZIYhaCdw_JcI3Y00f';

const DEFAULT_URL = import.meta.env?.VITE_SUPABASE_URL || '';
const DEFAULT_ANON_KEY = import.meta.env?.VITE_SUPABASE_ANON_KEY || '';
const KEEP_ALIVE_INTERVAL_MS = 24 * 60 * 60 * 1000;

function getStorage(key) {
  try {
    if (typeof localStorage !== 'undefined') {
      return localStorage.getItem(key);
    }
  } catch {}
  return null;
}

function setStorage(key, val) {
  try {
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem(key, val);
    }
  } catch {}
}

function removeStorage(key) {
  try {
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(key);
    }
  } catch {}
}

class SupabaseClient {
  constructor() {
    this.listeners = new Set();
    this.session = this._loadStoredSession();
    this._keepAliveTimer = null;
  }

  _loadStoredSession() {
    try {
      const raw = getStorage(STORAGE_KEYS.AUTH_SESSION)
        || getStorage(LEGACY_STORAGE_KEYS.AUTH_SESSION);
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  }

  getUrl() {
    const raw = getStorage(STORAGE_KEYS.SUPABASE_URL)
      || getStorage(LEGACY_STORAGE_KEYS.SUPABASE_URL);
    if (!raw || raw.includes('hhosnulqxwjbqqjkxuqv')) {
      return DEFAULT_URL;
    }
    return String(raw || '').trim().replace(/\/rest\/v1\/?$/, '').replace(/\/+$/, '');
  }

  getAnonKey() {
    const rawUrl = getStorage(STORAGE_KEYS.SUPABASE_URL)
      || getStorage(LEGACY_STORAGE_KEYS.SUPABASE_URL);
    if (!rawUrl || rawUrl.includes('hhosnulqxwjbqqjkxuqv')) {
      return DEFAULT_ANON_KEY;
    }
    return getStorage(STORAGE_KEYS.SUPABASE_ANON_KEY)
      || getStorage(LEGACY_STORAGE_KEYS.SUPABASE_ANON_KEY)
      || DEFAULT_ANON_KEY;
  }

  setConfig({ url, anonKey }) {
    if (url !== undefined) {
      if (url) {
        const cleanUrl = url.trim().replace(/\/rest\/v1\/?$/, '').replace(/\/+$/, '');
        setStorage(STORAGE_KEYS.SUPABASE_URL, cleanUrl);
        setStorage(LEGACY_STORAGE_KEYS.SUPABASE_URL, cleanUrl);
      } else {
        removeStorage(STORAGE_KEYS.SUPABASE_URL);
        removeStorage(LEGACY_STORAGE_KEYS.SUPABASE_URL);
      }
    }
    if (anonKey !== undefined) {
      if (anonKey) {
        setStorage(STORAGE_KEYS.SUPABASE_ANON_KEY, anonKey.trim());
        setStorage(LEGACY_STORAGE_KEYS.SUPABASE_ANON_KEY, anonKey.trim());
      } else {
        removeStorage(STORAGE_KEYS.SUPABASE_ANON_KEY);
        removeStorage(LEGACY_STORAGE_KEYS.SUPABASE_ANON_KEY);
      }
    }
    this._notify();
  }

  isConfigured() {
    return Boolean(this.getUrl() && this.getAnonKey());
  }

  getSession() {
    return this.session;
  }

  getUser() {
    return this.session?.user || null;
  }

  isAuthenticated() {
    return Boolean(this.session?.access_token);
  }

  _getAuthHeaders() {
    const key = this.getAnonKey();
    const token = this.session?.access_token || key;
    return {
      'apikey': key,
      'Authorization': `Bearer ${token}`,
      'Content-Type': 'application/json'
    };
  }

  onAuthStateChange(callback) {
    this.listeners.add(callback);
    return () => this.listeners.delete(callback);
  }

  _notify() {
    for (const listener of this.listeners) {
      try {
        listener({ session: this.session, user: this.getUser(), configured: this.isConfigured() });
      } catch (err) {
        console.error('Supabase listener error:', err);
      }
    }
  }

  _setSession(session) {
    this.session = session;
    if (session) {
      const json = JSON.stringify(session);
      setStorage(STORAGE_KEYS.AUTH_SESSION, json);
      setStorage(LEGACY_STORAGE_KEYS.AUTH_SESSION, json);
    } else {
      removeStorage(STORAGE_KEYS.AUTH_SESSION);
      removeStorage(LEGACY_STORAGE_KEYS.AUTH_SESSION);
    }
    this._notify();
  }

  async signUp(email, password) {
    if (!this.isConfigured()) throw new Error('Supabase is not configured with URL and Anon Key');
    const url = `${this.getUrl()}/auth/v1/signup`;
    const res = await fetch(url, {
      method: 'POST',
      headers: this._getAuthHeaders(),
      body: JSON.stringify({ email, password })
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.msg || data.error_description || data.message || 'Sign up failed');
    if (data.access_token) {
      this._setSession(data);
    }
    return data;
  }

  async signInWithPassword(email, password) {
    if (!this.isConfigured()) throw new Error('Supabase is not configured with URL and Anon Key');
    const url = `${this.getUrl()}/auth/v1/token?grant_type=password`;
    const res = await fetch(url, {
      method: 'POST',
      headers: this._getAuthHeaders(),
      body: JSON.stringify({ email, password })
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.msg || data.error_description || data.message || 'Sign in failed');
    this._setSession(data);
    return data;
  }

  async signOut() {
    if (this.session?.access_token) {
      try {
        await fetch(`${this.getUrl()}/auth/v1/logout`, {
          method: 'POST',
          headers: this._getAuthHeaders()
        });
      } catch {
        // Ignore network errors during sign out
      }
    }
    this._setSession(null);
  }

  /**
   * Fetches analysis data for a batch of video IDs.
   * @param {string[]} videoIds
   * @returns {Promise<Array<object>>}
   */
  async fetchTrackAnalysis(videoIds) {
    if (!this.isConfigured() || !Array.isArray(videoIds) || videoIds.length === 0) {
      return [];
    }
    const cleanIds = videoIds.filter(Boolean);
    if (cleanIds.length === 0) return [];

    // PostgREST `in` filter syntax: video_id=in.(id1,id2,id3)
    const encodedList = `(${cleanIds.map(id => `"${id}"`).join(',')})`;
    const url = `${this.getUrl()}/rest/v1/track_analysis?video_id=in.${encodedList}&select=*`;

    const res = await fetch(url, {
      method: 'GET',
      headers: this._getAuthHeaders()
    });

    if (!res.ok) {
      const err = await res.text();
      console.warn('Failed to fetch track analysis from Supabase:', err);
      return [];
    }

    return await res.json();
  }

  /**
   * Upserts track analysis records to Supabase.
   * @param {Array<object>} records
   * @returns {Promise<boolean>}
   */
  async upsertTrackAnalysis(records) {
    if (!this.isConfigured() || !this.isAuthenticated() || !Array.isArray(records) || records.length === 0) {
      return false;
    }

    const payload = records.map(r => ({
      video_id: r.videoId || r.video_id,
      duration: Number(r.duration) || 0.0,
      bpm: Number(r.bpm) || 0.0,
      musical_key: String(r.musical_key || r.key || ''),
      key_confidence: Number(r.key_confidence || r.keyConfidence) || 0.0,
      beat_confidence: Number(r.beat_confidence || r.beatConfidence) || 0.0,
      analysis_version: Number(r.analysis_version || r.analysisVersion) || AUDIO_ANALYSIS_VERSION,
      analysis_data: r.analysis_data || r.features || r,
      analyzed_by: this.getUser()?.id || null
    })).filter(p => p.video_id && p.bpm > 0);

    if (payload.length === 0) return false;

    const url = `${this.getUrl()}/rest/v1/track_analysis`;
    const headers = {
      ...this._getAuthHeaders(),
      'Prefer': 'resolution=merge-duplicates,return=minimal'
    };

    const res = await fetch(url, {
      method: 'POST',
      headers,
      body: JSON.stringify(payload)
    });

    if (!res.ok) {
      const err = await res.text();
      console.warn('Failed to upsert track analysis to Supabase:', err);
      return false;
    }

    return true;
  }

  /**
   * Pings Supabase to prevent project pausing on free tier (every 4 days).
   * @param {boolean} force If true, pings immediately regardless of last ping time.
   * @returns {Promise<boolean>} True if ping was sent successfully, false otherwise.
   */
  async keepAlive(force = false) {
    let lastPing = 0;
    try {
      lastPing = Number(getStorage(STORAGE_KEYS.LAST_PING)
        || getStorage(LEGACY_STORAGE_KEYS.LAST_PING)
        || 0);
    } catch {
      lastPing = 0;
    }

    const now = Date.now();
    if (!force && lastPing > 0 && (now - lastPing) < KEEP_ALIVE_INTERVAL_MS) {
      return false;
    }

    const targetUrl = this.getUrl() || OFFICIAL_SUPABASE_URL;
    const targetKey = this.getAnonKey() || OFFICIAL_SUPABASE_KEY;

    try {
      const headers = {
        'apikey': targetKey,
        'Authorization': `Bearer ${this.session?.access_token || targetKey}`,
        'Content-Type': 'application/json'
      };
      // Prefer server-side heartbeat RPC; fall back cleanly to track_analysis read on older DBs.
      let res = await fetch(`${targetUrl}/rest/v1/rpc/keep_alive`, { method: 'POST', headers, body: '{}' });
      if (!res.ok) {
        res = await fetch(`${targetUrl}/rest/v1/track_analysis?select=video_id&limit=1`, { method: 'GET', headers });
      }

      if (res.ok) {
        setStorage(STORAGE_KEYS.LAST_PING, String(now));
        setStorage(LEGACY_STORAGE_KEYS.LAST_PING, String(now));
        return true;
      }
      return false;
    } catch (err) {
      console.warn('Supabase keep-alive signal error:', err);
      return false;
    }
  }

  getLastKeepAliveAt() {
    return Number(getStorage(STORAGE_KEYS.LAST_PING) || getStorage(LEGACY_STORAGE_KEYS.LAST_PING) || 0) || 0;
  }

  async fetchListeningEvents(limit = 5000) {
    if (!this.isAuthenticated()) return [];
    const targetUrl = this.getUrl();
    const targetKey = this.getAnonKey();
    const userId = this.session?.user?.id;
    if (!targetUrl || !targetKey || !userId) return [];

    await this.ensureValidSession();
    const safeLimit = Math.max(1, Math.min(10000, Number(limit) || 5000));
    const url = `${targetUrl}/rest/v1/listening_events?user_id=eq.${encodeURIComponent(userId)}&order=played_at.desc&limit=${safeLimit}`;
    const res = await fetch(url, {
      method: 'GET',
      headers: {
        'apikey': targetKey,
        'Authorization': `Bearer ${this.session.access_token}`
      }
    });
    if (!res.ok) return [];
    const rows = await res.json().catch(() => []);
    if (!Array.isArray(rows)) return [];
    return rows.map((row) => ({
      id: row.id,
      videoId: row.video_id,
      title: row.title,
      artist: row.artist || '',
      album: row.album || '',
      artworkUrl: row.artwork_url || '',
      durationMs: Number(row.duration_ms) || 0,
      listenedMs: Number(row.listened_ms) || 0,
      bpm: Number(row.bpm) || 0,
      musicalKey: row.musical_key || '',
      genre: row.genre || '',
      source: row.source || 'veyra',
      playedAt: Date.parse(row.played_at) || Date.now()
    }));
  }

  async upsertListeningEvents(events = []) {
    if (!this.isAuthenticated() || !Array.isArray(events) || !events.length) return false;
    const targetUrl = this.getUrl();
    const targetKey = this.getAnonKey();
    const userId = this.session?.user?.id;
    if (!targetUrl || !targetKey || !userId) return false;

    await this.ensureValidSession();
    const payload = events.slice(0, 500).map((ev) => ({
      id: String(ev.id),
      user_id: userId,
      video_id: String(ev.videoId || ''),
      title: String(ev.title || ''),
      artist: String(ev.artist || ''),
      album: String(ev.album || ''),
      artwork_url: String(ev.artworkUrl || ''),
      duration_ms: Math.max(0, Math.round(Number(ev.durationMs) || 0)),
      listened_ms: Math.max(0, Math.round(Number(ev.listenedMs) || 0)),
      bpm: Number(ev.bpm) || 0,
      musical_key: String(ev.musicalKey || ''),
      genre: String(ev.genre || ''),
      source: String(ev.source || 'veyra'),
      played_at: new Date(Number(ev.playedAt) || Date.now()).toISOString()
    }));

    const url = `${targetUrl}/rest/v1/listening_events?on_conflict=user_id,id`;
    const res = await fetch(url, {
      method: 'POST',
      headers: {
        'apikey': targetKey,
        'Authorization': `Bearer ${this.session.access_token}`,
        'Content-Type': 'application/json',
        'Prefer': 'resolution=merge-duplicates'
      },
      body: JSON.stringify(payload)
    });
    return res.ok;
  }

  /**
   * Starts periodic keep-alive checks in background (runs on startup + every 24h).
   */
  startKeepAliveScheduler() {
    void this.keepAlive();
    if (typeof window !== 'undefined' && !this._keepAliveTimer) {
      this._keepAliveTimer = setInterval(() => {
        void this.keepAlive();
      }, 60 * 60 * 1000);
    }
  }
}

export const supabaseClient = new SupabaseClient();
export const keepAliveSupabase = (force) => supabaseClient.keepAlive(force);


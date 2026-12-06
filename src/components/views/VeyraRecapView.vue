<!--
 * Copyright (C) 2026 SFG545 / AKASHI DEV
 *
 * This file is part of Veyra Music.
 *
 * Veyra Music es un fork de Orchard (https://github.com/SFG5453/Orchard),
 * mantenido únicamente para consumo personal y sin afiliación con el
 * proyecto original.
-->

<script>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { gsap } from 'gsap';
import { copyRecapCardToClipboard, downloadRecapCardPng } from '../../app/social/recapShareCard.js';

export default {
  name: 'VeyraRecapView',
  props: { app: { type: Object, required: true } },
  setup(props) {
    const takeoutInput = ref(null);
    const storyCardRef = ref(null);
    const storyBodyRef = ref(null);
    const storyParticlesRef = ref(null);
    const storiesOpen = ref(false);
    const storyIndex = ref(0);
    const storyPaused = ref(false);
    const storyProgress = ref(0);
    const replayEpoch = ref(0);
    const shareFeedback = ref('');
    const animatedMetric = ref(0);
    let storyTimer = 0;
    let countRaf = 0;
    let activeGsapTl = null;
    let particleRaf = 0;

    const summary = computed(() => props.app.recapSummary.value);
    const period = computed(() => props.app.recapPeriod.value);
    const edition = computed(() => props.app.recapEdition?.value || {
      year: 2027,
      code: 'AURORA_PULSE',
      name: 'Aurora Pulse',
      accentPrimary: '#7C3AED',
      accentSecondary: '#38BDF8',
      accentTertiary: '#2DD4BF'
    });

    const periodLabels = computed(() => ({
      week: 'Semana',
      month: 'Mes',
      year: String(edition.value.year || 2027),
      all: 'Histórico'
    }));

    const slides = computed(() => {
      const s = summary.value;
      const year = edition.value.year || 2027;
      if (!s?.hasData) return [];

      const topSong = s.topSongs?.[0] || null;
      const topArtist = s.topArtists?.[0] || null;
      const maxSongPlays = Math.max(1, ...(s.topSongs || []).map((item) => item.playCount || 1));

      const list = [
        {
          id: 'welcome',
          chapterLabel: 'Apertura',
          headline: `Tu ${year} sonó así`,
          highlight: edition.value.name,
          detail: `${s.uniqueTracks} canciones y ${s.uniqueArtists} artistas te acompañaron este año en Veyra Music.`,
          artworkUrl: topSong?.artworkUrl || '',
          roundArtwork: true,
          track: s.playlistTracks?.[0] || null
        },
        {
          id: 'minutes',
          chapterLabel: 'Minutos',
          headline: 'Tu tiempo con música',
          targetCount: s.totalMinutes,
          highlight: `${s.totalMinutes} min`,
          ribbonStats: [
            { label: 'Racha récord', value: `${s.longestStreakDays} días` },
            { label: 'Hora pico', value: s.peakHourLabel }
          ],
          artworkUrl: topSong?.artworkUrl || '',
          track: s.playlistTracks?.[0] || null
        }
      ];

      if (topSong) {
        const songMins = Math.max(1, Math.round(topSong.listenedMs / 60_000));
        list.push({
          id: 'top-song',
          chapterLabel: 'Canción #1',
          headline: 'Tu canción más escuchada',
          highlight: topSong.title,
          detail: `${topSong.artist} · ${topSong.playCount} reproducciones (${songMins} min)`,
          artworkUrl: topSong.artworkUrl,
          track: s.playlistTracks?.[0] || null,
          showEqualizer: true
        });
      }

      if (s.topSongs.length > 1) {
        list.push({
          id: 'top-five-songs',
          chapterLabel: 'Top 5 Canciones',
          headline: 'Tu Top 5 de canciones',
          highlight: '',
          rows: s.topSongs.slice(0, 5).map((song) => ({
            primary: song.title,
            secondary: `${song.artist} · ${song.playCount}×`,
            artworkUrl: song.artworkUrl,
            round: false,
            pct: Math.round(((song.playCount || 1) / maxSongPlays) * 100)
          })),
          artworkUrl: '',
          track: s.playlistTracks?.[1] || s.playlistTracks?.[0] || null
        });
      }

      if (topArtist) {
        const artistMins = Math.max(1, Math.round(topArtist.listenedMs / 60_000));
        list.push({
          id: 'top-artist',
          chapterLabel: 'Artista #1',
          headline: 'Tu artista más escuchado',
          highlight: topArtist.name,
          detail: `${topArtist.playCount} reproducciones · ${artistMins} min juntos`,
          artworkUrl: topArtist.artworkUrl,
          roundArtwork: true,
          rows: s.topArtists.slice(1, 5).map((a) => ({
            primary: a.name,
            secondary: `${a.playCount} reproducciones`,
            artworkUrl: a.artworkUrl,
            round: true
          })),
          track: s.playlistTracks.find((t) => t.artist.toLowerCase().includes(topArtist.name.toLowerCase())) || s.playlistTracks?.[0] || null,
          showEqualizer: true
        });
      }

      if (Array.isArray(s.topGenres) && s.topGenres.length) {
        list.push({
          id: 'top-genres',
          chapterLabel: 'Géneros',
          headline: 'Tus géneros favoritos',
          highlight: s.topGenres[0].name,
          genres: s.topGenres.slice(0, 5),
          artworkUrl: '',
          track: s.playlistTracks?.[2] || s.playlistTracks?.[0] || null
        });
      }

      list.push({
        id: 'personality',
        chapterLabel: 'Qué dice de ti',
        headline: '¿Qué dice tu música de ti?',
        highlight: s.soundDna?.personalityTitle || 'Melómano Fiel',
        detail: s.soundDna?.personalitySummary || '',
        archetype: s.soundDna?.archetype || 'audiophile',
        dnaCells: [
          s.soundDna?.averageBpm ? { label: 'Pulso medio', value: `${s.soundDna.averageBpm} BPM` } : null,
          s.soundDna?.dominantKey ? { label: 'Tonalidad', value: s.soundDna.dominantKey } : null,
          { label: 'Hora pico', value: String(s.peakHourLabel || '').split(' ')[0] || '22:00' }
        ].filter(Boolean),
        artworkUrl: s.topAlbums?.[0]?.artworkUrl || topSong?.artworkUrl || '',
        track: s.playlistTracks?.[0] || null
      });

      list.push({
        id: 'poster',
        chapterLabel: 'Póster Final',
        headline: `Mi Veyra Recap ${year}`,
        highlight: `${s.totalMinutes} minutos`,
        artworkUrl: topSong?.artworkUrl || '',
        secondaryArtworkUrl: topArtist?.artworkUrl || '',
        posterStats: [
          { label: 'Canción #1', value: topSong ? `${topSong.title} — ${topSong.artist}` : '—' },
          { label: 'Artista #1', value: topArtist?.name || '—' },
          { label: 'Género #1', value: s.topGenres?.[0]?.name || s.soundDna?.personalityTitle || 'Variado' },
          { label: 'Tu perfil', value: s.soundDna?.personalityTitle || 'Melómano Fiel' }
        ],
        track: s.playlistTracks?.[0] || null
      });

      return list;
    });

    const activeSlide = computed(() => slides.value[storyIndex.value] || null);
    const activeKicker = computed(() => {
      if (!activeSlide.value) return '';
      return `${String(storyIndex.value + 1).padStart(2, '0')} / ${String(slides.value.length).padStart(2, '0')} — ${activeSlide.value.chapterLabel}`;
    });

    function runChapterGsap() {
      if (activeGsapTl) {
        activeGsapTl.kill();
        activeGsapTl = null;
      }
      if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return;
      nextTick(() => {
        const body = storyBodyRef.value;
        if (!body) return;
        const tl = gsap.timeline({ defaults: { ease: 'power3.out', clearProps: 'transform,opacity,clipPath' } });
        const art = body.querySelector('.veyra-story-art');
        const dual = body.querySelectorAll('.veyra-story-dual-art img');
        const char = body.querySelector('.veyra-story-char');
        const heading = body.querySelector('h2');
        const hi = body.querySelector('.veyra-story-highlight');
        const detail = body.querySelector('.veyra-story-detail');
        const rows = body.querySelectorAll('.veyra-story-rows li');
        const fills = body.querySelectorAll('.veyra-story-genres__bar > div');
        const cells = body.querySelectorAll('.veyra-story-poster-cell');

        if (activeSlide.value?.id === 'welcome' && art) {
          tl.from(art, { scale: 0.78, rotation: -24, opacity: 0, duration: 0.7, ease: 'back.out(1.4)' }, 0);
        } else if (char) {
          tl.from(char, { scale: 0.68, rotation: -8, opacity: 0, duration: 0.62, ease: 'back.out(1.45)' }, 0);
        } else if (dual.length) {
          tl.from(dual, { x: (i) => (i === 0 ? -24 : 24), opacity: 0, scale: 0.9, duration: 0.5, stagger: 0.08 }, 0);
        } else if (art) {
          tl.from(art, { clipPath: 'inset(0 0 100% 0)', scale: 1.06, opacity: 0, duration: 0.56 }, 0);
        }

        if (heading) tl.from(heading, { y: 18, opacity: 0, duration: 0.44 }, 0.12);
        if (hi) tl.from(hi, { y: 20, opacity: 0, scale: 0.96, duration: 0.48 }, 0.22);
        if (detail) tl.from(detail, { y: 14, opacity: 0, duration: 0.4 }, 0.32);
        if (rows.length) tl.from(rows, { x: -16, opacity: 0, stagger: 0.07, duration: 0.38 }, 0.22);
        if (fills.length) tl.from(fills, { scaleX: 0, transformOrigin: 'left', stagger: 0.08, duration: 0.62 }, 0.24);
        if (cells.length) tl.from(cells, { y: 14, opacity: 0, stagger: 0.07, duration: 0.38 }, 0.32);
        activeGsapTl = tl;
      });
    }

    function startCountAnimation(target) {
      if (countRaf) cancelAnimationFrame(countRaf);
      const goal = Math.max(0, Number(target) || 0);
      if (!goal || window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) {
        animatedMetric.value = goal;
        return;
      }
      const started = performance.now();
      const duration = 820;
      const tick = (now) => {
        const t = Math.min(1, (now - started) / duration);
        const eased = 1 - Math.pow(1 - t, 3);
        animatedMetric.value = Math.round(goal * eased);
        if (t < 1) countRaf = requestAnimationFrame(tick);
      };
      animatedMetric.value = 0;
      countRaf = requestAnimationFrame(tick);
    }

    function startParticles() {
      if (particleRaf) cancelAnimationFrame(particleRaf);
      if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return;
      nextTick(() => {
        const canvas = storyParticlesRef.value;
        if (!canvas) return;
        const ctx = canvas.getContext('2d');
        const dots = Array.from({ length: 18 }, () => ({
          x: Math.random(),
          y: Math.random(),
          r: 1 + Math.random() * 2,
          vx: (Math.random() - 0.5) * 0.0006,
          vy: -0.0005 - Math.random() * 0.001,
          a: 0.16 + Math.random() * 0.36
        }));
        const draw = () => {
          if (!storiesOpen.value) return;
          const w = canvas.clientWidth || 380;
          const h = canvas.clientHeight || 680;
          if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
          ctx.clearRect(0, 0, w, h);
          ctx.fillStyle = edition.value.accentSecondary || '#38BDF8';
          for (const d of dots) {
            d.x = (d.x + d.vx + 1) % 1;
            d.y = (d.y + d.vy + 1) % 1;
            ctx.globalAlpha = d.a;
            ctx.beginPath();
            ctx.arc(d.x * w, d.y * h, d.r, 0, Math.PI * 2);
            ctx.fill();
          }
          particleRaf = requestAnimationFrame(draw);
        };
        particleRaf = requestAnimationFrame(draw);
      });
    }

    function clearTimers() {
      if (storyTimer) {
        window.clearInterval(storyTimer);
        storyTimer = 0;
      }
      if (countRaf) {
        cancelAnimationFrame(countRaf);
        countRaf = 0;
      }
      if (particleRaf) {
        cancelAnimationFrame(particleRaf);
        particleRaf = 0;
      }
      if (activeGsapTl) {
        activeGsapTl.kill();
        activeGsapTl = null;
      }
    }

    function playRecapSoundtrack() {
      const topTrack = summary.value.playlistTracks?.[0] || slides.value[0]?.track;
      if (topTrack && typeof props.app.playTrack === 'function') {
        void props.app.playTrack(topTrack, { queue: summary.value.playlistTracks, sourceTitle: 'Veyra Recap' });
      }
    }

    function startStoryLoop() {
      if (storyTimer) window.clearInterval(storyTimer);
      storyProgress.value = 0;
      storyTimer = window.setInterval(() => {
        if (!storiesOpen.value || storyPaused.value) return;
        storyProgress.value += 1.25;
        if (storyProgress.value >= 100) {
          if (storyIndex.value < slides.value.length - 1) {
            storyIndex.value += 1;
            storyProgress.value = 0;
          } else {
            storyPaused.value = true;
            storyProgress.value = 100;
          }
        }
      }, 100);
    }

    function openStories() {
      if (!slides.value.length) return;
      storyIndex.value = 0;
      storyPaused.value = false;
      storiesOpen.value = true;
      shareFeedback.value = '';
      // Keep the #1 most-listened song playing continuously across all 8 chapters.
      playRecapSoundtrack();
      startStoryLoop();
      startParticles();
      runChapterGsap();
    }

    function closeStories() {
      storiesOpen.value = false;
      clearTimers();
    }

    function replayChapter() {
      storyProgress.value = 0;
      storyPaused.value = false;
      replayEpoch.value += 1;
      if (activeSlide.value?.targetCount) startCountAnimation(activeSlide.value.targetCount);
      runChapterGsap();
    }

    function nextSlide() {
      if (storyIndex.value < slides.value.length - 1) {
        storyIndex.value += 1;
        storyProgress.value = 0;
        storyPaused.value = false;
      } else {
        closeStories();
      }
    }

    function prevSlide() {
      if (storyIndex.value > 0) {
        storyIndex.value -= 1;
        storyProgress.value = 0;
        storyPaused.value = false;
      } else {
        replayChapter();
      }
    }

    function onStoryPointerMove(event) {
      const card = storyCardRef.value;
      if (!card || window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return;
      const rect = card.getBoundingClientRect();
      const nx = ((event.clientX - rect.left) / rect.width) * 2 - 1;
      const ny = ((event.clientY - rect.top) / rect.height) * 2 - 1;
      const eyes = card.querySelector('.js-char-eye');
      if (eyes) gsap.to(eyes, { x: nx * 5, y: ny * 4, duration: 0.25, overwrite: 'auto' });
      const needle = card.querySelector('.js-char-needle');
      if (needle) {
        const angle = (Math.atan2(ny, nx) * 180) / Math.PI + 90;
        gsap.to(needle, { rotation: angle, duration: 0.35, overwrite: 'auto' });
      }
      if (activeSlide.value?.id === 'poster') {
        card.style.transform = `perspective(900px) rotateX(${(-ny * 4).toFixed(2)}deg) rotateY(${(nx * 5).toFixed(2)}deg)`;
      } else {
        card.style.transform = '';
      }
    }

    function onStoryPointerLeave() {
      const card = storyCardRef.value;
      if (!card) return;
      card.style.transform = '';
      const eyes = card.querySelector('.js-char-eye');
      if (eyes) gsap.to(eyes, { x: 0, y: 0, duration: 0.35 });
    }

    function bounceCharacter(event) {
      event.stopPropagation();
      const el = event.currentTarget;
      const ring = el.querySelector('.veyra-story-char-ring');
      gsap.fromTo(el, { scale: 0.88 }, { scale: 1, duration: 0.5, ease: 'elastic.out(1.2, 0.45)' });
      if (ring) gsap.fromTo(ring, { scale: 0.8, opacity: 0.9 }, { scale: 1.55, opacity: 0, duration: 0.62, ease: 'power2.out' });
    }

    function handleKeydown(event) {
      if (!storiesOpen.value) return;
      if (event.key === 'ArrowRight') nextSlide();
      else if (event.key === 'ArrowLeft') prevSlide();
      else if (event.key === 'r' || event.key === 'R') replayChapter();
      else if (event.key === 'Escape') closeStories();
      else if (event.key === ' ') {
        event.preventDefault();
        storyPaused.value = !storyPaused.value;
      }
    }

    async function handleTakeoutUpload(event) {
      const file = event.target.files?.[0];
      if (!file) return;
      try {
        const text = await file.text();
        await props.app.importGoogleTakeoutHistoryText(text);
        void props.app.enrichRecapMetadata?.();
      } finally {
        event.target.value = '';
      }
    }

    async function downloadCurrentCard() {
      if (!activeSlide.value) return;
      const isCyber = document.body?.classList?.contains('theme-cyberpunk');
      await downloadRecapCardPng(activeSlide.value, {
        cyberpunk: Boolean(isCyber),
        periodLabel: periodLabels.value[period.value] || String(edition.value.year),
        edition: edition.value
      });
      shareFeedback.value = 'Tarjeta 9:16 guardada en PNG.';
    }

    async function copyCurrentCard() {
      if (!activeSlide.value) return;
      const isCyber = document.body?.classList?.contains('theme-cyberpunk');
      const ok = await copyRecapCardToClipboard(activeSlide.value, {
        cyberpunk: Boolean(isCyber),
        periodLabel: periodLabels.value[period.value] || String(edition.value.year),
        edition: edition.value
      });
      shareFeedback.value = ok ? 'Imagen copiada al portapapeles para pegar en redes.' : 'Usa Guardar PNG en este equipo.';
    }

    watch(activeSlide, (slide) => {
      if (!storiesOpen.value) return;
      if (slide?.targetCount) startCountAnimation(slide.targetCount);
      runChapterGsap();
    });

    watch(slides, (next) => {
      if (!next.length && storiesOpen.value) closeStories();
    });

    onMounted(() => {
      window.addEventListener('keydown', handleKeydown);
      void props.app.enrichRecapMetadata?.();
      if (props.app.recapAutoStartStories?.value && slides.value.length) {
        props.app.recapAutoStartStories.value = false;
        openStories();
      }
    });

    onBeforeUnmount(() => {
      window.removeEventListener('keydown', handleKeydown);
      clearTimers();
    });

    return {
      ...props.app,
      takeoutInput,
      storyCardRef,
      storyBodyRef,
      storyParticlesRef,
      summary,
      period,
      edition,
      periodLabels,
      storiesOpen,
      slides,
      storyIndex,
      storyPaused,
      storyProgress,
      replayEpoch,
      activeSlide,
      activeKicker,
      animatedMetric,
      shareFeedback,
      openStories,
      closeStories,
      replayChapter,
      nextSlide,
      prevSlide,
      onStoryPointerMove,
      onStoryPointerLeave,
      bounceCharacter,
      handleTakeoutUpload,
      downloadCurrentCard,
      copyCurrentCard
    };
  }
};
</script>

<template>
  <div
    class="veyra-recap"
    :style="{
      '--recap-accent': edition.accentPrimary,
      '--recap-secondary': edition.accentSecondary,
      '--recap-tertiary': edition.accentTertiary
    }"
  >
    <div class="veyra-recap__bar">
      <div class="veyra-recap__periods" role="tablist" aria-label="Periodo del Recap">
        <button
          v-for="p in recapPeriods"
          :key="p"
          type="button"
          class="veyra-recap__period-btn"
          :class="{ 'is-active': period === p }"
          @click="recapPeriod.value = p"
        >
          {{ periodLabels[p] }}
        </button>
      </div>

      <div class="veyra-recap__actions">
        <button v-if="summary.hasData" type="button" class="veyra-recap__cta" @click="openStories">
          <q-icon name="auto_awesome" />
          <span>Ver Recap ({{ slides.length }} historias)</span>
        </button>
        <button v-if="summary.hasData" type="button" class="settings-button" @click="saveRecapPlaylist">
          <q-icon name="playlist_add" />
          <span>Guardar playlist</span>
        </button>
        <button type="button" class="settings-button" :disabled="recapImporting" @click="importYouTubeMusicHistory">
          <q-icon name="history" />
          <span>Importar de YT Music</span>
        </button>
        <button type="button" class="settings-button" :disabled="recapImporting" @click="takeoutInput?.click()">
          <q-icon name="upload_file" />
          <span>Takeout (.json)</span>
        </button>
        <input ref="takeoutInput" type="file" accept="application/json,.json" hidden @change="handleTakeoutUpload" />
      </div>
    </div>

    <p v-if="recapStatusMessage" class="veyra-recap__status">{{ recapStatusMessage }}</p>

    <div v-if="!summary.hasData" class="veyra-recap__empty">
      <q-icon name="graphic_eq" size="42px" />
      <h2>Recolección silenciosa activa</h2>
      <p>
        Cada canción que escuches al menos 30 segundos se guarda para tu Veyra Recap de diciembre.
        También puedes importar historial reciente de YouTube Music o un archivo <code>watch-history.json</code> de Google Takeout.
      </p>
    </div>

    <template v-else>
      <section class="veyra-recap__overview">
        <article class="veyra-recap__lead">
          <span class="veyra-recap__edition-tag">EDICIÓN {{ edition.year }} · {{ edition.name.toUpperCase() }}</span>
          <span class="veyra-recap__metric">{{ summary.totalMinutes }} min</span>
          <span class="veyra-recap__sub">{{ summary.totalPlays }} reproducciones · {{ summary.uniqueTracks }} canciones · {{ summary.uniqueArtists }} artistas</span>
        </article>
        <article class="veyra-recap__dna">
          <strong>{{ summary.soundDna.personalityTitle }}</strong>
          <span>{{ summary.soundDna.personalitySummary }}</span>
          <span class="veyra-recap__dna-stats">
            Racha máxima: {{ summary.longestStreakDays }} días · Hora pico: {{ summary.peakHourLabel }}
            <template v-if="summary.soundDna.averageBpm"> · {{ summary.soundDna.averageBpm }} BPM</template>
          </span>
        </article>
      </section>

      <section v-if="summary.topGenres && summary.topGenres.length" class="veyra-recap__panel">
        <h3>Tus géneros favoritos</h3>
        <div class="veyra-recap__genres">
          <div v-for="g in summary.topGenres" :key="g.name" class="veyra-recap__genre-row">
            <div class="veyra-recap__genre-head">
              <strong>{{ g.name }}</strong>
              <span>{{ g.percent }}%</span>
            </div>
            <div class="veyra-recap__genre-track">
              <div class="veyra-recap__genre-fill" :style="{ width: `${Math.min(100, g.percent)}%` }" />
            </div>
          </div>
        </div>
      </section>

      <div class="veyra-recap__columns">
        <section class="veyra-recap__panel">
          <h3>Top canciones</h3>
          <ul class="veyra-recap__list">
            <li
              v-for="(song, idx) in summary.topSongs"
              :key="song.videoId"
              class="veyra-recap__row"
              @click="playTrack({ id: song.videoId, title: song.title, artist: song.artist, album: song.album, artworkUrl: song.artworkUrl, durationSeconds: Math.round(song.durationMs / 1000) }, { queue: summary.playlistTracks, sourceTitle: 'Veyra Recap' })"
            >
              <span class="veyra-recap__rank">{{ String(idx + 1).padStart(2, '0') }}</span>
              <img v-if="song.artworkUrl" :src="song.artworkUrl" :alt="song.title" class="veyra-recap__cover" />
              <div class="veyra-recap__meta">
                <strong>{{ song.title }}</strong>
                <span>{{ song.artist }}</span>
              </div>
              <span class="veyra-recap__count">{{ song.playCount }}×</span>
            </li>
          </ul>
        </section>

        <section class="veyra-recap__panel">
          <h3>Top artistas</h3>
          <ul class="veyra-recap__list">
            <li v-for="(artist, idx) in summary.topArtists" :key="artist.name" class="veyra-recap__row">
              <span class="veyra-recap__rank">{{ String(idx + 1).padStart(2, '0') }}</span>
              <img v-if="artist.artworkUrl" :src="artist.artworkUrl" :alt="artist.name" class="veyra-recap__cover veyra-recap__cover--round" />
              <div class="veyra-recap__meta">
                <strong>{{ artist.name }}</strong>
                <span>{{ Math.max(1, Math.round(artist.listenedMs / 60000)) }} min escuchados</span>
              </div>
              <span class="veyra-recap__count">{{ artist.playCount }}×</span>
            </li>
          </ul>
        </section>
      </div>
    </template>

    <div v-if="storiesOpen && activeSlide" class="veyra-story-backdrop" @click.self="closeStories">
      <div
        ref="storyCardRef"
        class="veyra-story-card"
        :data-slide="activeSlide.id"
        @pointermove="onStoryPointerMove"
        @pointerleave="onStoryPointerLeave"
        @mousedown="storyPaused = true"
        @mouseup="storyPaused = false"
      >
        <canvas ref="storyParticlesRef" class="veyra-story-particles" />
        <img v-if="activeSlide.artworkUrl" :src="activeSlide.artworkUrl" alt="" class="veyra-story-backdrop-art" />
        <div class="veyra-story-orbit" aria-hidden="true" />

        <div>
          <div class="veyra-story-progress">
            <div v-for="(s, idx) in slides" :key="s.id" class="veyra-story-progress__track">
              <div
                class="veyra-story-progress__fill"
                :style="{ width: idx < storyIndex ? '100%' : idx === storyIndex ? `${storyProgress}%` : '0%' }"
              />
            </div>
          </div>

          <div class="veyra-story-header">
            <span>VEYRA MUSIC · {{ edition.year }}</span>
            <div class="veyra-story-header-actions">
              <button type="button" class="veyra-story-mini-btn" title="Repetir capítulo" @click="replayChapter">↻ Repetir</button>
              <button type="button" class="veyra-story-mini-btn" @click="storyPaused = !storyPaused">{{ storyPaused ? 'Reanudar' : 'Pausar' }}</button>
              <button type="button" class="veyra-story-close" @click="closeStories"><q-icon name="close" /></button>
            </div>
          </div>
        </div>

        <div ref="storyBodyRef" :key="`${activeSlide.id}-${replayEpoch}`" class="veyra-story-body" :data-slide="activeSlide.id">
          <div class="veyra-story-tap veyra-story-tap--left" @click="prevSlide" />
          <div class="veyra-story-tap veyra-story-tap--right" @click="nextSlide" />

          <span class="veyra-story-kicker">{{ activeKicker }}</span>

          <div v-if="activeSlide.id === 'personality'" class="veyra-story-char" title="Toca al personaje" @click="bounceCharacter">
            <div class="veyra-story-char-ring" />
            <svg v-if="activeSlide.archetype === 'high_tempo'" viewBox="0 0 180 180">
              <polygon points="90,14 156,52 156,128 90,166 24,128 24,52" :fill="edition.accentPrimary" fill-opacity="0.24" :stroke="edition.accentSecondary" stroke-width="2.5" />
              <g class="js-char-eye">
                <rect x="62" y="76" width="16" height="26" rx="8" fill="#fff" />
                <rect x="102" y="76" width="16" height="26" rx="8" fill="#fff" />
                <circle cx="70" cy="89" r="4" fill="#070a12" />
                <circle cx="110" cy="89" r="4" fill="#070a12" />
              </g>
              <path d="M68 118 L84 110 L94 122 L112 112" fill="none" :stroke="edition.accentSecondary" stroke-width="3.5" stroke-linecap="round" />
            </svg>
            <svg v-else-if="activeSlide.archetype === 'explorer'" viewBox="0 0 180 180">
              <circle cx="90" cy="90" r="72" fill="none" :stroke="edition.accentSecondary" stroke-opacity="0.4" stroke-width="2" stroke-dasharray="7 6" />
              <circle cx="90" cy="90" r="52" fill="#0c1224" :stroke="edition.accentPrimary" stroke-width="2.5" />
              <g class="js-char-needle" style="transform-origin:90px 90px">
                <polygon points="90,26 98,90 90,104 82,90" :fill="edition.accentSecondary" />
              </g>
              <g class="js-char-eye">
                <circle cx="76" cy="86" r="8" fill="#fff" /><circle cx="104" cy="86" r="8" fill="#fff" />
                <circle cx="76" cy="86" r="3.5" fill="#070a12" /><circle cx="104" cy="86" r="3.5" fill="#070a12" />
              </g>
            </svg>
            <svg v-else-if="activeSlide.archetype === 'audiophile'" viewBox="0 0 180 180">
              <circle cx="90" cy="90" r="74" fill="#0b0e18" stroke="rgba(255,255,255,0.28)" stroke-width="2" />
              <circle cx="90" cy="90" r="34" :fill="edition.accentPrimary" :stroke="edition.accentSecondary" stroke-width="2" />
              <g class="js-char-eye">
                <circle cx="78" cy="88" r="6.5" fill="#fff" /><circle cx="102" cy="88" r="6.5" fill="#fff" />
                <circle cx="78" cy="88" r="3" fill="#070a12" /><circle cx="102" cy="88" r="3" fill="#070a12" />
              </g>
            </svg>
            <svg v-else viewBox="0 0 180 180">
              <circle cx="90" cy="90" r="74" :fill="edition.accentPrimary" fill-opacity="0.18" :stroke="edition.accentSecondary" stroke-opacity="0.55" stroke-width="2" />
              <path d="M44 58 L64 42 L74 56 Q90 48 106 56 L116 42 L136 58 Q144 98 130 132 Q90 154 50 132 Q36 98 44 58Z" fill="#0d1328" :stroke="edition.accentSecondary" stroke-width="2.2" />
              <g class="js-char-eye">
                <circle cx="71" cy="88" r="9.5" fill="#fff" /><circle cx="109" cy="88" r="9.5" fill="#fff" />
                <circle cx="71" cy="88" r="4.5" fill="#070a12" /><circle cx="109" cy="88" r="4.5" fill="#070a12" />
              </g>
              <polygon points="90,99 98,108 90,117 82,108" :fill="edition.accentSecondary" />
            </svg>
          </div>
          <div v-else-if="activeSlide.artworkUrl && activeSlide.secondaryArtworkUrl" class="veyra-story-dual-art">
            <img :src="activeSlide.artworkUrl" :alt="activeSlide.headline" class="veyra-story-art veyra-story-art--sm" />
            <img :src="activeSlide.secondaryArtworkUrl" :alt="activeSlide.headline" class="veyra-story-art veyra-story-art--sm veyra-story-art--round veyra-story-art--overlap" />
          </div>
          <img
            v-else-if="activeSlide.artworkUrl && activeSlide.id !== 'minutes'"
            :src="activeSlide.artworkUrl"
            :alt="activeSlide.headline"
            class="veyra-story-art"
            :class="{
              'veyra-story-art--round': activeSlide.roundArtwork,
              'veyra-story-art--welcome': activeSlide.id === 'welcome',
              'veyra-story-art--kenburns': activeSlide.id === 'top-song' || activeSlide.id === 'top-artist'
            }"
          />

          <div v-if="activeSlide.showEqualizer && !storyPaused" class="veyra-story-eq" aria-hidden="true">
            <span v-for="bar in 6" :key="bar" :style="{ animationDelay: `${bar * 85}ms` }" />
          </div>

          <h2>{{ activeSlide.headline }}</h2>
          <p v-if="activeSlide.id === 'minutes'" class="veyra-story-highlight">{{ animatedMetric.toLocaleString('es-MX') }} min</p>
          <p v-else-if="activeSlide.highlight" class="veyra-story-highlight">{{ activeSlide.highlight }}</p>
          <p v-if="activeSlide.detail" class="veyra-story-detail">{{ activeSlide.detail }}</p>

          <div v-if="activeSlide.id === 'minutes'" class="veyra-story-wave" aria-hidden="true" />
          <div v-if="activeSlide.ribbonStats && activeSlide.ribbonStats.length" class="veyra-story-ribbon">
            <div v-for="st in activeSlide.ribbonStats" :key="st.label">
              <small>{{ st.label }}</small>
              <strong>{{ st.value }}</strong>
            </div>
          </div>

          <div v-if="activeSlide.dnaCells && activeSlide.dnaCells.length" class="veyra-story-dna-grid">
            <div v-for="c in activeSlide.dnaCells" :key="c.label">
              <small>{{ c.label }}</small>
              <strong>{{ c.value }}</strong>
            </div>
          </div>

          <ul v-if="activeSlide.genres && activeSlide.genres.length" class="veyra-story-genres">
            <li v-for="(g, i) in activeSlide.genres" :key="g.name" :style="{ animationDelay: `${i * 75}ms` }">
              <div class="veyra-story-genres__top">
                <strong>{{ g.name }}</strong>
                <span>{{ g.percent }}%</span>
              </div>
              <div class="veyra-story-genres__bar">
                <div :style="{ width: `${Math.min(100, g.percent)}%` }" />
              </div>
            </li>
          </ul>

          <ul v-if="activeSlide.rows && activeSlide.rows.length" class="veyra-story-rows">
            <li v-for="(r, i) in activeSlide.rows" :key="i" :style="{ animationDelay: `${i * 65}ms` }">
              <div v-if="r.pct" class="veyra-story-row-bar" :style="{ width: `${r.pct}%` }" />
              <span>0{{ i + (activeSlide.id === 'top-artist' ? 2 : 1) }}</span>
              <img
                v-if="r.artworkUrl"
                :src="r.artworkUrl"
                :alt="r.primary"
                class="veyra-story-row-thumb"
                :class="{ 'is-round': r.round }"
              />
              <div>
                <strong>{{ r.primary }}</strong>
                <small>{{ r.secondary }}</small>
              </div>
            </li>
          </ul>

          <div v-if="activeSlide.posterStats && activeSlide.posterStats.length" class="veyra-story-poster-hairline">
            <div v-for="(st, i) in activeSlide.posterStats" :key="st.label" class="veyra-story-poster-cell" :style="{ animationDelay: `${i * 70}ms` }">
              <small>{{ st.label }}</small>
              <strong>{{ st.value }}</strong>
            </div>
          </div>
        </div>

        <div class="veyra-story-footer">
          <button type="button" class="veyra-recap__cta" @click="downloadCurrentCard">
            <q-icon name="download" />
            <span>Guardar PNG 9:16</span>
          </button>
          <button type="button" class="settings-button" @click="copyCurrentCard">
            <q-icon name="content_copy" />
            <span>Copiar imagen</span>
          </button>
        </div>
        <p v-if="shareFeedback" class="veyra-story-feedback">{{ shareFeedback }}</p>
      </div>
    </div>
  </div>
</template>

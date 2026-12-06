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

import { createAudioBufferFromFirPair, resolveBuiltInFirImpulse } from './firImpulses.js';

export const AUDIO_ENGINE_STORAGE_KEY = 'veyra:audio-engine';
export const LEGACY_AUDIO_ENGINE_STORAGE_KEY = 'orchard:audio-engine';

export const EQ_BANDS = [
  { frequency: 31, label: '31' },
  { frequency: 62, label: '62' },
  { frequency: 125, label: '125' },
  { frequency: 250, label: '250' },
  { frequency: 500, label: '500' },
  { frequency: 1000, label: '1k' },
  { frequency: 2000, label: '2k' },
  { frequency: 4000, label: '4k' },
  { frequency: 8000, label: '8k' },
  { frequency: 16000, label: '16k' }
];

export const EQ_PRESETS = {
  flat: { label: 'Flat', gains: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0] },
  bass: { label: 'Bass boost', gains: [6, 5, 4, 2, 0, -1, -1, 0, 1, 2] },
  electronic: { label: 'Electronic', gains: [5, 4, 1, 0, -2, 1, 2, 3, 4, 4] },
  rock: { label: 'Rock', gains: [4, 3, 2, 0, -1, 1, 3, 4, 4, 3] },
  vocal: { label: 'Vocal', gains: [-3, -2, -1, 0, 2, 4, 5, 3, 1, 0] },
  acoustic: { label: 'Acoustic', gains: [2, 2, 1, 0, 2, 3, 3, 2, 2, 1] },
  bright: { label: 'Bright', gains: [-2, -1, 0, 0, 1, 2, 3, 4, 5, 5] }
};

export function defaultPeqBands() {
  return EQ_BANDS.map(({ frequency }) => ({
    filterType: 'peaking',
    frequencyHz: frequency,
    gainDb: 0,
    q: 1.0
  }));
}

export const DEFAULT_AUDIO_ENGINE_CONFIG = {
  enabled: true,
  autoEqEnabled: false,
  eqEnabled: false,
  eqMode: 'graphic',
  peqBands: defaultPeqBands(),
  autoHeadroom: true,
  loudnessContour: false,
  limiterEnabled: true,
  crossfeedEnabled: false,
  crossfeedPreset: 'bs2b',
  crossfeedCutoffHz: 700,
  crossfeedLevel: 0.24,
  spatialEnabled: false,
  spatialWidth: 0.45,
  bassBoost: 0,
  gains: [...EQ_PRESETS.flat.gains],
  preampDb: 0,
  outputGainDb: 0,
  q: 1.1,
  balance: 0,
  outputDeviceId: 'default',
  headphoneProfileId: '',
  headphoneCurveStyle: 'HARMAN',
  autoEqModelMatch: true,
  tubeWarmth: 0,
  subBassExciter: 0,
  dynamicClarity: 0,
  firImpulseId: 'off',
  customFirName: '',
  nightModeEnabled: false,
  replayGainEnabled: false,
  monoFold: false
};

export function effectiveCrossfeedParams(cfg = {}) {
  const preset = String(cfg.crossfeedPreset || 'bs2b').toLowerCase();
  if (preset === 'chu_moy') return { cutoffHz: 700, level: 0.3 };
  if (preset === 'meier') return { cutoffHz: 650, level: 0.2 };
  if (preset === 'custom') {
    return {
      cutoffHz: clamp(cfg.crossfeedCutoffHz, 500, 900, 700),
      level: clamp(cfg.crossfeedLevel, 0.05, 0.45, 0.24)
    };
  }
  return { cutoffHz: 700, level: 0.24 };
}

function clamp(value, min, max, fallback = 0) {
  const number = Number(value);
  return Number.isFinite(number) ? Math.max(min, Math.min(max, number)) : fallback;
}

export function dbToGain(value) {
  return 10 ** (clamp(value, -60, 24) / 20);
}

/** Computes clean negative headroom (dB) from active positive EQ/bass/loudness boosts. */
export function computeAutoHeadroomDb({
  eqActive = false,
  gains = [],
  bassBoost = 0,
  loudnessContour = false,
  autoHeadroom = true
} = {}) {
  if (!autoHeadroom) return 0;
  const maxBand = eqActive ? Math.max(0, ...gains.map((g) => Number(g) || 0)) : 0;
  const bassDb = eqActive ? clamp(bassBoost, 0, 1) * 10 : 0;
  const loudnessDb = loudnessContour ? 3.5 : 0;
  const peakBoost = Math.max(maxBand, bassDb) + loudnessDb;
  if (peakBoost <= 0.25) return 0;
  return -Math.min(9, peakBoost * 0.65);
}

export function normalizeAudioEngineConfig(value = {}) {
  const autoEqEnabled = typeof value.autoEqEnabled === 'boolean'
    ? value.autoEqEnabled
    : DEFAULT_AUDIO_ENGINE_CONFIG.autoEqEnabled;
  const eqMode = value.eqMode === 'parametric' ? 'parametric' : 'graphic';
  const crossfeedPreset = ['bs2b', 'chu_moy', 'meier', 'custom'].includes(value.crossfeedPreset)
    ? value.crossfeedPreset
    : 'bs2b';
  const peqBands = EQ_BANDS.map((band, index) => {
    const raw = value.peqBands?.[index] || {};
    const filterType = ['peaking', 'lowshelf', 'highshelf'].includes(raw.filterType)
      ? raw.filterType
      : 'peaking';
    return {
      filterType,
      frequencyHz: clamp(raw.frequencyHz, 20, 20000, band.frequency),
      gainDb: clamp(raw.gainDb, -12, 12, 0),
      q: clamp(raw.q, 0.25, 12, 1.0)
    };
  });
  return {
    enabled: typeof value.enabled === 'boolean' ? value.enabled : DEFAULT_AUDIO_ENGINE_CONFIG.enabled,
    autoEqEnabled,
    eqEnabled: autoEqEnabled
      ? false
      : (typeof value.eqEnabled === 'boolean' ? value.eqEnabled : DEFAULT_AUDIO_ENGINE_CONFIG.eqEnabled),
    eqMode,
    peqBands,
    autoHeadroom: typeof value.autoHeadroom === 'boolean' ? value.autoHeadroom : DEFAULT_AUDIO_ENGINE_CONFIG.autoHeadroom,
    loudnessContour: typeof value.loudnessContour === 'boolean' ? value.loudnessContour : DEFAULT_AUDIO_ENGINE_CONFIG.loudnessContour,
    limiterEnabled: typeof value.limiterEnabled === 'boolean' ? value.limiterEnabled : DEFAULT_AUDIO_ENGINE_CONFIG.limiterEnabled,
    crossfeedEnabled: typeof value.crossfeedEnabled === 'boolean' ? value.crossfeedEnabled : DEFAULT_AUDIO_ENGINE_CONFIG.crossfeedEnabled,
    crossfeedPreset,
    crossfeedCutoffHz: clamp(value.crossfeedCutoffHz, 500, 900, 700),
    crossfeedLevel: clamp(value.crossfeedLevel, 0.05, 0.45, 0.24),
    spatialEnabled: typeof value.spatialEnabled === 'boolean' ? value.spatialEnabled : DEFAULT_AUDIO_ENGINE_CONFIG.spatialEnabled,
    spatialWidth: clamp(value.spatialWidth, 0, 1, DEFAULT_AUDIO_ENGINE_CONFIG.spatialWidth),
    bassBoost: clamp(value.bassBoost, 0, 1, DEFAULT_AUDIO_ENGINE_CONFIG.bassBoost),
    gains: EQ_BANDS.map((_, index) => clamp(value.gains?.[index], -12, 12)),
    preampDb: clamp(value.preampDb, -12, 6),
    outputGainDb: clamp(value.outputGainDb, -24, 6),
    q: clamp(value.q, 0.4, 2.4, DEFAULT_AUDIO_ENGINE_CONFIG.q),
    balance: clamp(value.balance, -1, 1),
    outputDeviceId: String(value.outputDeviceId || 'default'),
    headphoneProfileId: String(value.headphoneProfileId || ''),
    headphoneCurveStyle: value.headphoneCurveStyle === 'OFFICIAL' ? 'OFFICIAL' : 'HARMAN',
    autoEqModelMatch: typeof value.autoEqModelMatch === 'boolean' ? value.autoEqModelMatch : true,
    tubeWarmth: clamp(value.tubeWarmth, 0, 1, 0),
    subBassExciter: clamp(value.subBassExciter, 0, 1, 0),
    dynamicClarity: clamp(value.dynamicClarity, 0, 1, 0),
    firImpulseId: String(value.firImpulseId || 'off'),
    customFirName: String(value.customFirName || ''),
    nightModeEnabled: Boolean(value.nightModeEnabled),
    replayGainEnabled: Boolean(value.replayGainEnabled),
    monoFold: Boolean(value.monoFold)
  };
}

export function readAudioEngineState() {
  const fallback = { config: normalizeAudioEngineConfig(), trackGains: {} };
  if (typeof window === 'undefined' || !window.localStorage) return fallback;

  try {
    const stored = JSON.parse(
      window.localStorage.getItem(AUDIO_ENGINE_STORAGE_KEY)
      || window.localStorage.getItem(LEGACY_AUDIO_ENGINE_STORAGE_KEY)
      || '{}'
    );
    return {
      config: normalizeAudioEngineConfig(stored.config),
      trackGains: stored.trackGains && typeof stored.trackGains === 'object' ? stored.trackGains : {}
    };
  } catch {
    return fallback;
  }
}

function buildSafetyLimiter(audioContext) {
  if (typeof audioContext.createDynamicsCompressor !== 'function') return null;
  const limiter = audioContext.createDynamicsCompressor();
  limiter.threshold.value = -1.5;
  limiter.knee.value = 4;
  limiter.ratio.value = 12;
  limiter.attack.value = 0.002;
  limiter.release.value = 0.08;
  return limiter;
}

function buildSpatialCrossfeedStage(audioContext, entryNode, exitNode) {
  const canStereoRoute = typeof audioContext.createChannelSplitter === 'function'
    && typeof audioContext.createChannelMerger === 'function'
    && typeof audioContext.createDelay === 'function';
  if (!canStereoRoute) {
    entryNode.connect(exitNode);
    return null;
  }

  // Clean bypass + BS2B crossfeed + high-passed Mid/Side 3D width stage.
  const bypassGain = audioContext.createGain();
  const wetMixGain = audioContext.createGain();
  const splitter = audioContext.createChannelSplitter(2);
  const merger = audioContext.createChannelMerger(2);

  // Mid = 0.5*(L+R), Side = 0.5*(L-R) with high-pass > 220 Hz to keep bass centered.
  const midGainL = audioContext.createGain();
  const midGainR = audioContext.createGain();
  midGainL.gain.value = 0.5;
  midGainR.gain.value = 0.5;

  const sideGainL = audioContext.createGain();
  const sideGainR = audioContext.createGain();
  sideGainL.gain.value = 0.5;
  sideGainR.gain.value = -0.5;

  const sideHighPass = audioContext.createBiquadFilter();
  sideHighPass.type = 'highpass';
  sideHighPass.frequency.value = 220;
  sideHighPass.Q.value = 0.707;

  const sideScale = audioContext.createGain();
  const sideToR = audioContext.createGain();
  sideToR.gain.value = -1;

  // BS2B crossfeed taps (~280 us delay + 700 Hz 1st-order low-pass).
  const crossDelayL = audioContext.createDelay(0.01);
  const crossDelayR = audioContext.createDelay(0.01);
  crossDelayL.delayTime.value = 0.00028;
  crossDelayR.delayTime.value = 0.00028;

  const crossLpL = audioContext.createBiquadFilter();
  const crossLpR = audioContext.createBiquadFilter();
  crossLpL.type = 'lowpass';
  crossLpR.type = 'lowpass';
  crossLpL.frequency.value = 700;
  crossLpR.frequency.value = 700;

  const crossMainGain = audioContext.createGain();
  const crossBleedGain = audioContext.createGain();

  const outL = audioContext.createGain();
  const outR = audioContext.createGain();

  entryNode.connect(bypassGain);
  bypassGain.connect(exitNode);

  entryNode.connect(wetMixGain);
  wetMixGain.connect(splitter);

  splitter.connect(midGainL, 0);
  splitter.connect(midGainR, 1);
  midGainL.connect(outL);
  midGainR.connect(outL);
  midGainL.connect(outR);
  midGainR.connect(outR);

  splitter.connect(sideGainL, 0);
  splitter.connect(sideGainR, 1);
  sideGainL.connect(sideHighPass);
  sideGainR.connect(sideHighPass);
  sideHighPass.connect(sideScale);
  sideScale.connect(outL);
  sideScale.connect(sideToR);
  sideToR.connect(outR);

  splitter.connect(crossDelayL, 0);
  splitter.connect(crossDelayR, 1);
  crossDelayL.connect(crossLpL);
  crossDelayR.connect(crossLpR);
  crossLpL.connect(crossBleedGain);
  crossLpR.connect(crossBleedGain);

  const crossBleedToL = audioContext.createGain();
  const crossBleedToR = audioContext.createGain();
  crossLpR.connect(crossBleedToL);
  crossLpL.connect(crossBleedToR);
  crossBleedToL.connect(outL);
  crossBleedToR.connect(outR);

  outL.connect(crossMainGain);
  outR.connect(crossMainGain);
  outL.connect(merger, 0, 0);
  outR.connect(merger, 0, 1);
  merger.connect(exitNode);

  return {
    bypassGain,
    wetMixGain,
    sideScale,
    crossLpL,
    crossLpR,
    crossBleedToL,
    crossBleedToR
  };
}

function makeTubeCurve() {
  const n = 2048;
  const curve = new Float32Array(n);
  const drive = 2.4;
  const norm = Math.tanh(drive);
  for (let i = 0; i < n; i += 1) {
    const x = (i * 2) / (n - 1) - 1;
    curve[i] = Math.tanh(x * drive + 0.14 * x * x) / norm;
  }
  return curve;
}

function makeExciterCurve() {
  const n = 1024;
  const curve = new Float32Array(n);
  for (let i = 0; i < n; i += 1) {
    const x = (i * 2) / (n - 1) - 1;
    curve[i] = Math.tanh(x * 2.2) - x;
  }
  return curve;
}

function buildProDspStage(audioContext, entryNode, exitNode) {
  const canWaveShape = typeof audioContext.createWaveShaper === 'function';
  const canConvolve = typeof audioContext.createConvolver === 'function';
  const canCompress = typeof audioContext.createDynamicsCompressor === 'function';

  let cursor = entryNode;
  let exciterWet = null;
  let clarityFilter = null;
  let tubeDry = null;
  let tubeWet = null;
  let firDry = null;
  let firWet = null;
  let convolver = null;
  let nightDry = null;
  let nightWet = null;

  // Sub-Bass Harmonic Exciter (95 Hz LP -> harmonic saturation)
  if (canWaveShape) {
    const exciterSum = audioContext.createGain();
    const exciterLp = audioContext.createBiquadFilter();
    exciterLp.type = 'lowpass';
    exciterLp.frequency.value = 95;
    const exciterShaper = audioContext.createWaveShaper();
    exciterShaper.curve = makeExciterCurve();
    exciterShaper.oversample = '2x';
    exciterWet = audioContext.createGain();
    exciterWet.gain.value = 0;
    cursor.connect(exciterSum);
    cursor.connect(exciterLp);
    exciterLp.connect(exciterShaper);
    exciterShaper.connect(exciterWet);
    exciterWet.connect(exciterSum);
    cursor = exciterSum;
  }

  // Dynamic Clarity presence lift (> 2.2 kHz)
  clarityFilter = audioContext.createBiquadFilter();
  clarityFilter.type = 'highshelf';
  clarityFilter.frequency.value = 2200;
  clarityFilter.gain.value = 0;
  cursor.connect(clarityFilter);
  cursor = clarityFilter;

  // 2x Oversampled Tube Warmth + 12 Hz DC blocker
  if (canWaveShape) {
    const tubeSum = audioContext.createGain();
    tubeDry = audioContext.createGain();
    tubeWet = audioContext.createGain();
    tubeDry.gain.value = 1;
    tubeWet.gain.value = 0;
    const tubeShaper = audioContext.createWaveShaper();
    tubeShaper.curve = makeTubeCurve();
    tubeShaper.oversample = '2x';
    const dcBlocker = audioContext.createBiquadFilter();
    dcBlocker.type = 'highpass';
    dcBlocker.frequency.value = 12;
    cursor.connect(tubeDry);
    tubeDry.connect(tubeSum);
    cursor.connect(tubeShaper);
    tubeShaper.connect(dcBlocker);
    dcBlocker.connect(tubeWet);
    tubeWet.connect(tubeSum);
    cursor = tubeSum;
  }

  // Convolver FIR (128-tap built-in + custom .wav/.irs up to 512 taps)
  if (canConvolve) {
    const firSum = audioContext.createGain();
    firDry = audioContext.createGain();
    firWet = audioContext.createGain();
    firDry.gain.value = 1;
    firWet.gain.value = 0;
    convolver = audioContext.createConvolver();
    convolver.normalize = false;
    cursor.connect(firDry);
    firDry.connect(firSum);
    cursor.connect(convolver);
    convolver.connect(firWet);
    firWet.connect(firSum);
    cursor = firSum;
  }

  // Night Mode DRC (gentle upward/downward late-night leveling)
  if (canCompress) {
    const nightSum = audioContext.createGain();
    nightDry = audioContext.createGain();
    nightWet = audioContext.createGain();
    nightDry.gain.value = 1;
    nightWet.gain.value = 0;
    const nightComp = audioContext.createDynamicsCompressor();
    nightComp.threshold.value = -28;
    nightComp.knee.value = 26;
    nightComp.ratio.value = 3.2;
    nightComp.attack.value = 0.012;
    nightComp.release.value = 0.18;
    const nightMakeup = audioContext.createGain();
    nightMakeup.gain.value = dbToGain(3.2);
    cursor.connect(nightDry);
    nightDry.connect(nightSum);
    cursor.connect(nightComp);
    nightComp.connect(nightMakeup);
    nightMakeup.connect(nightWet);
    nightWet.connect(nightSum);
    cursor = nightSum;
  }

  cursor.connect(exitNode);
  return {
    exciterWet,
    clarityFilter,
    tubeDry,
    tubeWet,
    firDry,
    firWet,
    convolver,
    activeFirKey: '',
    nightDry,
    nightWet
  };
}

export function createAudioEngine(initialConfig = {}) {
  let config = normalizeAudioEngineConfig(initialConfig);
  let autoEqGains = EQ_BANDS.map(() => 0);
  let customFirPair = null;
  let customFirVersion = 0;
  let context = null;
  const processors = new Set();
  const pendingTrackGains = new WeakMap();
  const pendingReplayGains = new WeakMap();

  function applyProcessor(processor) {
    const now = processor.context.currentTime;
    const useEq = config.enabled && (config.eqEnabled || config.autoEqEnabled);
    const useLoudness = config.enabled && config.loudnessContour;
    const useBass = useEq && config.bassBoost > 0.01;
    const isParametric = !config.autoEqEnabled && config.eqMode === 'parametric';
    const gains = config.autoEqEnabled
      ? autoEqGains
      : (isParametric ? config.peqBands.map((b) => b.gainDb) : config.gains);
    const autoHeadroomDb = computeAutoHeadroomDb({
      eqActive: useEq,
      gains,
      bassBoost: config.bassBoost,
      loudnessContour: useLoudness,
      autoHeadroom: config.autoHeadroom
    });
    const basePreampDb = config.enabled && config.eqEnabled ? config.preampDb : 0;
    const effectivePreampDb = clamp(basePreampDb + autoHeadroomDb, -12, 6);

    processor.dryGain.gain.setTargetAtTime(useEq ? 0 : 1, now, 0.012);
    processor.wetGain.gain.setTargetAtTime(useEq ? 1 : 0, now, 0.012);
    processor.preamp.gain.setTargetAtTime(dbToGain(effectivePreampDb), now, 0.012);
    processor.balance.pan.setTargetAtTime(config.enabled ? config.balance : 0, now, 0.012);
    processor.filters.forEach((filter, index) => {
      if (isParametric) {
        const band = config.peqBands[index];
        filter.type = band.filterType;
        if (typeof filter.frequency.setTargetAtTime === 'function') {
          filter.frequency.setTargetAtTime(band.frequencyHz, now, 0.012);
        } else {
          filter.frequency.value = band.frequencyHz;
        }
        filter.gain.setTargetAtTime(useEq ? band.gainDb : 0, now, 0.012);
        filter.Q.setTargetAtTime(band.q, now, 0.012);
      } else {
        filter.type = 'peaking';
        const freq = EQ_BANDS[index].frequency;
        if (typeof filter.frequency.setTargetAtTime === 'function') {
          filter.frequency.setTargetAtTime(freq, now, 0.012);
        } else {
          filter.frequency.value = freq;
        }
        filter.gain.setTargetAtTime(useEq ? gains[index] : 0, now, config.autoEqEnabled ? 0.35 : 0.012);
        filter.Q.setTargetAtTime(config.autoEqEnabled ? DEFAULT_AUDIO_ENGINE_CONFIG.q : config.q, now, 0.012);
      }
    });
    processor.bassShelf.gain.setTargetAtTime(useBass ? config.bassBoost * 10 : 0, now, 0.02);
    processor.loudnessLow.gain.setTargetAtTime(useLoudness ? 3.5 : 0, now, 0.02);
    processor.loudnessHigh.gain.setTargetAtTime(useLoudness ? 2.2 : 0, now, 0.02);

    if (processor.spatialStage) {
      const useSpatial = config.enabled && config.spatialEnabled && config.spatialWidth > 0.01;
      const useCrossfeed = config.enabled && config.crossfeedEnabled;
      const active = useSpatial || useCrossfeed;
      const cf = effectiveCrossfeedParams(config);
      processor.spatialStage.bypassGain.gain.setTargetAtTime(active ? 0 : 1, now, 0.015);
      processor.spatialStage.wetMixGain.gain.setTargetAtTime(active ? 1 : 0, now, 0.015);
      processor.spatialStage.sideScale.gain.setTargetAtTime(
        useSpatial ? 1 + 0.45 * config.spatialWidth : 1,
        now,
        0.02
      );
      if (processor.spatialStage.crossLpL && processor.spatialStage.crossLpR) {
        processor.spatialStage.crossLpL.frequency.setTargetAtTime(cf.cutoffHz, now, 0.02);
        processor.spatialStage.crossLpR.frequency.setTargetAtTime(cf.cutoffHz, now, 0.02);
      }
      processor.spatialStage.crossBleedToL.gain.setTargetAtTime(useCrossfeed ? cf.level : 0, now, 0.02);
      processor.spatialStage.crossBleedToR.gain.setTargetAtTime(useCrossfeed ? cf.level : 0, now, 0.02);
    }

    if (processor.proStage) {
      const ps = processor.proStage;
      const exciterAmt = config.enabled ? config.subBassExciter : 0;
      if (ps.exciterWet) ps.exciterWet.gain.setTargetAtTime(exciterAmt * 0.28, now, 0.02);
      if (ps.clarityFilter) {
        ps.clarityFilter.gain.setTargetAtTime(config.enabled ? config.dynamicClarity * 4.5 : 0, now, 0.02);
      }
      if (ps.tubeDry && ps.tubeWet) {
        const mix = config.enabled ? config.tubeWarmth * 0.55 : 0;
        ps.tubeDry.gain.setTargetAtTime(1 - mix, now, 0.02);
        ps.tubeWet.gain.setTargetAtTime(mix, now, 0.02);
      }
      if (ps.convolver && ps.firDry && ps.firWet) {
        const firId = config.enabled ? config.firImpulseId : 'off';
        const firPair = firId === 'custom' ? customFirPair : resolveBuiltInFirImpulse(firId);
        const firKey = firPair ? `${firId}:${firId === 'custom' ? customFirVersion : 'built-in'}` : 'off';
        if (firPair && ps.activeFirKey !== firKey) {
          const buf = createAudioBufferFromFirPair(processor.context, firPair);
          if (buf) {
            ps.convolver.buffer = buf;
            ps.activeFirKey = firKey;
          }
        }
        const firActive = Boolean(firPair && ps.convolver.buffer);
        ps.firDry.gain.setTargetAtTime(firActive ? 0 : 1, now, 0.02);
        ps.firWet.gain.setTargetAtTime(firActive ? 1 : 0, now, 0.02);
      }
      if (ps.nightDry && ps.nightWet) {
        const nightOn = config.enabled && config.nightModeEnabled;
        ps.nightDry.gain.setTargetAtTime(nightOn ? 0 : 1, now, 0.025);
        ps.nightWet.gain.setTargetAtTime(nightOn ? 1 : 0, now, 0.025);
      }
    }

    if (processor.monoNode && 'channelCount' in processor.monoNode) {
      const monoOn = config.enabled && config.monoFold;
      try {
        processor.monoNode.channelCount = monoOn ? 1 : 2;
        processor.monoNode.channelCountMode = monoOn ? 'explicit' : 'max';
      } catch {
        // Ignore mock nodes with read-only channel metadata.
      }
    }

    if (processor.safetyLimiter) {
      const limitActive = config.enabled && config.limiterEnabled;
      processor.safetyLimiter.threshold.setTargetAtTime(limitActive ? -1.5 : 0, now, 0.01);
      processor.safetyLimiter.ratio.setTargetAtTime(limitActive ? 12 : 1, now, 0.01);
    }

    const replayDb = config.enabled && config.replayGainEnabled
      ? clamp(processor.replayGainDb, -12, 6)
      : 0;
    const trackDb = (config.enabled ? processor.trackGainDb : 0) + replayDb;
    processor.trackGain.gain.setTargetAtTime(dbToGain(trackDb), now, 0.012);
    // Output gain is deliberately independent of the engine bypass. It is the
    // global safety trim, so users can tame an overly hot system output without
    // enabling EQ or maintaining a separate adjustment for every track.
    processor.output.gain.setTargetAtTime(dbToGain(config.outputGainDb), now, 0.012);
  }

  function createProcessor({ context: audioContext, source, element }) {
    context = audioContext;
    const input = audioContext.createGain();
    const dryGain = audioContext.createGain();
    const wetGain = audioContext.createGain();
    const preamp = audioContext.createGain();
    const eqSum = audioContext.createGain();
    const loudnessLow = audioContext.createBiquadFilter();
    loudnessLow.type = 'lowshelf';
    loudnessLow.frequency.value = 65;
    const loudnessHigh = audioContext.createBiquadFilter();
    loudnessHigh.type = 'highshelf';
    loudnessHigh.frequency.value = 9500;
    const monoNode = audioContext.createGain();
    const balance = audioContext.createStereoPanner();
    const trackGain = audioContext.createGain();
    const safetyLimiter = buildSafetyLimiter(audioContext);
    const output = audioContext.createGain();
    const filters = EQ_BANDS.map(({ frequency }) => {
      const filter = audioContext.createBiquadFilter();
      filter.type = 'peaking';
      filter.frequency.value = frequency;
      return filter;
    });
    const bassShelf = audioContext.createBiquadFilter();
    bassShelf.type = 'lowshelf';
    bassShelf.frequency.value = 80;

    source.connect(input);
    input.connect(dryGain);
    dryGain.connect(eqSum);

    input.connect(preamp);
    let previous = preamp;
    filters.forEach((filter) => {
      previous.connect(filter);
      previous = filter;
    });
    previous.connect(bassShelf);
    bassShelf.connect(wetGain);
    wetGain.connect(eqSum);

    eqSum.connect(loudnessLow);
    loudnessLow.connect(loudnessHigh);
    const proStageEntry = audioContext.createGain();
    const spatialStage = buildSpatialCrossfeedStage(audioContext, loudnessHigh, proStageEntry);
    const proStage = buildProDspStage(audioContext, proStageEntry, monoNode);
    monoNode.connect(balance);
    balance.connect(trackGain);
    if (safetyLimiter) {
      trackGain.connect(safetyLimiter);
      safetyLimiter.connect(output);
    } else {
      trackGain.connect(output);
    }

    const processor = {
      context: audioContext,
      element,
      filters,
      bassShelf,
      loudnessLow,
      loudnessHigh,
      spatialStage,
      proStage,
      monoNode,
      safetyLimiter,
      dryGain,
      wetGain,
      preamp,
      balance,
      trackGain,
      output,
      trackGainDb: pendingTrackGains.get(element) || 0,
      replayGainDb: pendingReplayGains.get(element) || 0
    };
    processors.add(processor);
    applyProcessor(processor);
    if (config.outputDeviceId !== 'default' && typeof audioContext.setSinkId === 'function') {
      audioContext.setSinkId(config.outputDeviceId).catch(() => {});
    }
    return processor;
  }

  function update(nextConfig) {
    config = normalizeAudioEngineConfig(nextConfig);
    processors.forEach(applyProcessor);
  }

  function setTrackGain(element, value) {
    if (!element) return;
    const gainDb = clamp(value, -12, 12);
    pendingTrackGains.set(element, gainDb);
    for (const processor of processors) {
      if (processor.element !== element) continue;
      processor.trackGainDb = gainDb;
      applyProcessor(processor);
    }
  }

  function setReplayGain(element, value) {
    if (!element) return;
    const gainDb = clamp(value, -12, 6);
    pendingReplayGains.set(element, gainDb);
    for (const processor of processors) {
      if (processor.element !== element) continue;
      processor.replayGainDb = gainDb;
      applyProcessor(processor);
    }
  }

  function setCustomFirImpulse(pair) {
    customFirPair = pair || null;
    customFirVersion += 1;
    processors.forEach(applyProcessor);
  }

  function setAutoEqGains(values = []) {
    autoEqGains = EQ_BANDS.map((_, index) => clamp(values[index], -3, 3));
    processors.forEach(applyProcessor);
  }

  async function setOutputDevice(deviceId = 'default') {
    if (!context || typeof context.setSinkId !== 'function') return false;
    await context.setSinkId(deviceId === 'default' ? '' : deviceId);
    return true;
  }

  return {
    createProcessor,
    setAutoEqGains,
    setCustomFirImpulse,
    setOutputDevice,
    setReplayGain,
    setTrackGain,
    update
  };
}

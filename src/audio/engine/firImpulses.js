/*
 * Copyright (C) 2026 SFG545 / AKASHI DEV
 *
 * This file is part of Veyra Music.
 *
 * Veyra Music is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Affero General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option) any
 * later version.
 */

export const FIR_TAP_COUNT = 128;
export const FIR_MAX_TAPS = 512;
export const CUSTOM_FIR_STORAGE_KEY = 'veyra:custom-fir';

export const FIR_PRESETS = [
  { id: 'off', label: 'Off' },
  { id: 'studio_clarity', label: 'Claridad Fase' },
  { id: 'mastering_stage', label: 'Mastering Pro' },
  { id: 'velvet_stage', label: 'Terciopelo' },
  { id: 'punch_transient', label: 'Impacto' },
  { id: 'concert_air', label: 'Aire Acústico' }
];

function normalizeUnity(kernel) {
  let sum = 0;
  for (let i = 0; i < kernel.length; i += 1) sum += kernel[i];
  if (Math.abs(sum) > 1e-6) {
    for (let i = 0; i < kernel.length; i += 1) kernel[i] /= sum;
  }
}

function normalizeEnergy(kernel) {
  let energy = 0;
  let sum = 0;
  for (let i = 0; i < kernel.length; i += 1) {
    energy += kernel[i] * kernel[i];
    sum += kernel[i];
  }
  const norm = Math.max(Math.sqrt(energy), Math.abs(sum));
  if (norm > 1e-6) {
    for (let i = 0; i < kernel.length; i += 1) kernel[i] /= norm;
  } else if (kernel.length > 0) {
    kernel[0] = 1;
  }
}

function buildStudioClarity() {
  const k = new Float32Array(FIR_TAP_COUNT);
  const center = (FIR_TAP_COUNT - 1) / 2;
  const fc = 0.44;
  for (let i = 0; i < FIR_TAP_COUNT; i += 1) {
    const n = i - center;
    const sinc = Math.abs(n) < 1e-6 ? 2 * fc : Math.sin(2 * Math.PI * fc * n) / (Math.PI * n);
    const hann = 0.5 - 0.5 * Math.cos((2 * Math.PI * i) / (FIR_TAP_COUNT - 1));
    k[i] = sinc * hann;
  }
  k[FIR_TAP_COUNT / 2] += 0.28;
  normalizeUnity(k);
  return { id: 'studio_clarity', left: k, right: k };
}

function buildMasteringStage() {
  const kL = new Float32Array(FIR_TAP_COUNT);
  const kR = new Float32Array(FIR_TAP_COUNT);
  const center = (FIR_TAP_COUNT - 1) / 2;
  const fc = 0.46;
  const nMax = FIR_TAP_COUNT - 1;
  for (let i = 0; i < FIR_TAP_COUNT; i += 1) {
    const n = i - center;
    const sinc = Math.abs(n) < 1e-6 ? 2 * fc : Math.sin(2 * Math.PI * fc * n) / (Math.PI * n);
    const p = (2 * Math.PI * i) / nMax;
    const bh = 0.35875 - 0.48829 * Math.cos(p) + 0.14128 * Math.cos(2 * p) - 0.01168 * Math.cos(3 * p);
    kL[i] = sinc * bh;
    kR[i] = sinc * bh;
  }
  kL[FIR_TAP_COUNT / 2] += 0.32;
  kR[FIR_TAP_COUNT / 2] += 0.32;
  [76, 88, 102, 116].forEach((tap, idx) => {
    const amp = 0.014 * (1 - idx * 0.15);
    kL[tap] += idx % 2 === 0 ? amp : -amp * 0.7;
    kR[tap - 1] += idx % 2 === 0 ? -amp * 0.7 : amp;
  });
  normalizeUnity(kL);
  normalizeUnity(kR);
  return { id: 'mastering_stage', left: kL, right: kR };
}

function buildVelvetStage() {
  const k = new Float32Array(FIR_TAP_COUNT);
  const center = (FIR_TAP_COUNT - 1) / 2;
  const fc = 0.36;
  for (let i = 0; i < FIR_TAP_COUNT; i += 1) {
    const n = i - center;
    const sinc = Math.abs(n) < 1e-6 ? 2 * fc : Math.sin(2 * Math.PI * fc * n) / (Math.PI * n);
    const w = 0.42 - 0.5 * Math.cos((2 * Math.PI * i) / (FIR_TAP_COUNT - 1)) +
      0.08 * Math.cos((4 * Math.PI * i) / (FIR_TAP_COUNT - 1));
    k[i] = sinc * w;
  }
  k[FIR_TAP_COUNT / 2] += 0.14;
  normalizeUnity(k);
  return { id: 'velvet_stage', left: k, right: k };
}

function buildPunchTransient() {
  const k = new Float32Array(FIR_TAP_COUNT);
  k[0] = 0.88;
  k[1] = 0.14;
  k[2] = 0.05;
  k[3] = -0.04;
  k[4] = -0.03;
  k[5] = -0.02;
  for (let i = 6; i < 28; i += 1) {
    k[i] = 0.012 * Math.cos((i - 6) * 0.42) * (1 - (i - 6) / 22);
  }
  normalizeUnity(k);
  return { id: 'punch_transient', left: k, right: k };
}

function buildConcertAir() {
  const kL = new Float32Array(FIR_TAP_COUNT);
  const kR = new Float32Array(FIR_TAP_COUNT);
  kL[0] = 0.9;
  kR[0] = 0.9;
  kL[1] = 0.04;
  kR[1] = 0.04;
  [24, 36, 48, 62, 76, 92, 104, 112].forEach((tap, idx) => {
    const amp = 0.024 * (1 - idx * 0.1);
    kL[tap] = idx % 2 === 0 ? amp : -amp * 0.75;
    kR[tap - 1] = idx % 2 === 0 ? -amp * 0.75 : amp;
  });
  normalizeUnity(kL);
  normalizeUnity(kR);
  return { id: 'concert_air', left: kL, right: kR };
}

const builtInCache = new Map();

export function resolveBuiltInFirImpulse(id) {
  if (!id || id === 'off') return null;
  if (builtInCache.has(id)) return builtInCache.get(id);
  let pair = null;
  if (id === 'studio_clarity') pair = buildStudioClarity();
  else if (id === 'mastering_stage') pair = buildMasteringStage();
  else if (id === 'velvet_stage') pair = buildVelvetStage();
  else if (id === 'punch_transient') pair = buildPunchTransient();
  else if (id === 'concert_air') pair = buildConcertAir();
  if (pair) builtInCache.set(id, pair);
  return pair;
}

// Pure RIFF/WAVE (.wav / .irs) PCM 16/24/32-bit and IEEE Float 32-bit parser.
export function parseWavImpulseBytes(arrayBuffer, maxTaps = FIR_MAX_TAPS) {
  if (!arrayBuffer || arrayBuffer.byteLength < 44) return null;
  const view = new DataView(arrayBuffer);
  const bytes = new Uint8Array(arrayBuffer);
  const ascii = (offset, len) => String.fromCharCode(...bytes.subarray(offset, offset + len));
  if (ascii(0, 4) !== 'RIFF' || ascii(8, 4) !== 'WAVE') return null;

  let pos = 12;
  let audioFormat = 0;
  let channels = 0;
  let bitsPerSample = 0;
  let sampleRate = 48000;
  let dataOffset = -1;
  let dataSize = 0;

  while (pos + 8 <= bytes.length) {
    const id = ascii(pos, 4);
    const size = view.getUint32(pos + 4, true);
    const start = pos + 8;
    if (start > bytes.length) break;
    const safeSize = Math.min(size, bytes.length - start);
    if (id === 'fmt ' && safeSize >= 16) {
      audioFormat = view.getUint16(start, true);
      channels = view.getUint16(start + 2, true);
      sampleRate = view.getUint32(start + 4, true) || 48000;
      bitsPerSample = view.getUint16(start + 14, true);
      if (audioFormat === 0xfffe && safeSize >= 26) {
        audioFormat = view.getUint16(start + 24, true);
      }
    } else if (id === 'data') {
      dataOffset = start;
      dataSize = safeSize;
    }
    pos = start + size + (size & 1);
  }

  if (dataOffset < 0 || dataSize <= 0 || channels < 1 || channels > 2) return null;
  if (audioFormat !== 1 && audioFormat !== 3) return null;
  const bytesPerSample = bitsPerSample / 8;
  if (![2, 3, 4].includes(bytesPerSample)) return null;

  const frameSize = bytesPerSample * channels;
  const totalFrames = Math.floor(dataSize / frameSize);
  if (totalFrames <= 0) return null;

  const targetTaps = Math.min(totalFrames, Math.max(16, Math.min(FIR_MAX_TAPS, maxTaps)));
  const left = new Float32Array(targetTaps);
  const right = new Float32Array(targetTaps);

  const readSample = (offset) => {
    if (audioFormat === 3 && bitsPerSample === 32) {
      return Math.max(-1, Math.min(1, view.getFloat32(offset, true)));
    }
    if (audioFormat === 1 && bitsPerSample === 16) {
      return view.getInt16(offset, true) / 32768;
    }
    if (audioFormat === 1 && bitsPerSample === 24) {
      const b0 = bytes[offset];
      const b1 = bytes[offset + 1];
      const b2 = (bytes[offset + 2] << 24) >> 24;
      return ((b2 << 16) | (b1 << 8) | b0) / 8388608;
    }
    if (audioFormat === 1 && bitsPerSample === 32) {
      return view.getInt32(offset, true) / 2147483648;
    }
    return 0;
  };

  for (let i = 0; i < targetTaps; i += 1) {
    const base = dataOffset + i * frameSize;
    const sL = readSample(base);
    const sR = channels === 2 ? readSample(base + bytesPerSample) : sL;
    left[i] = sL;
    right[i] = sR;
  }

  normalizeEnergy(left);
  normalizeEnergy(right);
  return { id: 'custom', left, right, sampleRate };
}

export function createAudioBufferFromFirPair(audioContext, pair) {
  if (!pair || typeof audioContext?.createBuffer !== 'function') return null;
  const len = Math.max(1, pair.left?.length || 0);
  const sr = pair.sampleRate || audioContext.sampleRate || 48000;
  const buffer = audioContext.createBuffer(2, len, sr);
  buffer.getChannelData(0).set(pair.left);
  buffer.getChannelData(1).set(pair.right || pair.left);
  return buffer;
}

export function saveCustomFirToStorage(name, pair) {
  try {
    if (!pair?.left?.length) return;
    window.localStorage.setItem(CUSTOM_FIR_STORAGE_KEY, JSON.stringify({
      name: String(name || 'Custom IR'),
      sampleRate: pair.sampleRate || 48000,
      left: Array.from(pair.left),
      right: Array.from(pair.right || pair.left)
    }));
  } catch {
    // Ignore storage quota issues.
  }
}

export function loadCustomFirFromStorage() {
  try {
    const raw = window.localStorage.getItem(CUSTOM_FIR_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed?.left) || !parsed.left.length) return null;
    return {
      name: String(parsed.name || 'Custom IR'),
      pair: {
        id: 'custom',
        sampleRate: Number(parsed.sampleRate) || 48000,
        left: Float32Array.from(parsed.left),
        right: Float32Array.from(Array.isArray(parsed.right) ? parsed.right : parsed.left)
      }
    };
  } catch {
    return null;
  }
}

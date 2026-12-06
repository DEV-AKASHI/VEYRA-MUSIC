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
 */

import assert from 'node:assert/strict';
import test from 'node:test';
import {
  computeAutoHeadroomDb,
  createAudioEngine,
  dbToGain,
  defaultPeqBands,
  effectiveCrossfeedParams,
  normalizeAudioEngineConfig
} from '../src/audio/engine/audioEngine.js';
import {
  HEADPHONE_PROFILES,
  headphoneProfileGains,
  matchHeadphoneDevice
} from '../src/audio/engine/headphoneProfiles.js';
import {
  parseWavImpulseBytes,
  resolveBuiltInFirImpulse
} from '../src/audio/engine/firImpulses.js';

function audioParam(initial = 0) {
  return {
    value: initial,
    targets: [],
    setTargetAtTime(value, time, constant) {
      this.value = value;
      this.targets.push({ value, time, constant });
    }
  };
}

function audioNode(properties = {}) {
  return {
    connections: [],
    connect(target) { this.connections.push(target); },
    ...properties
  };
}

function fakeAudioContext() {
  return {
    currentTime: 12,
    createGain: () => audioNode({ gain: audioParam(1) }),
    createStereoPanner: () => audioNode({ pan: audioParam(0) }),
    createBiquadFilter: () => audioNode({
      frequency: audioParam(0),
      gain: audioParam(0),
      Q: audioParam(1),
      type: ''
    })
  };
}

test('normalizes global output gain with a safe default and bounded range', () => {
  assert.equal(normalizeAudioEngineConfig().outputGainDb, 0);
  assert.equal(normalizeAudioEngineConfig({ outputGainDb: -80 }).outputGainDb, -24);
  assert.equal(normalizeAudioEngineConfig({ outputGainDb: 20 }).outputGainDb, 6);
});

test('global output gain remains active while the rest of the engine is bypassed', () => {
  const engine = createAudioEngine({ enabled: false, outputGainDb: -6 });
  const processor = engine.createProcessor({
    context: fakeAudioContext(),
    source: audioNode(),
    element: {}
  });

  assert.ok(Math.abs(processor.output.gain.value - dbToGain(-6)) < 1e-12);
  engine.update({ enabled: false, outputGainDb: -12 });
  assert.ok(Math.abs(processor.output.gain.value - dbToGain(-12)) < 1e-12);
});

test('auto headroom reduces preamp cleanly when positive eq boosts or loudness are enabled', () => {
  assert.equal(computeAutoHeadroomDb({ eqActive: false, loudnessContour: false }), 0);
  const eqBoost = computeAutoHeadroomDb({
    eqActive: true,
    gains: [8, 0, 0, 0, 0, 0, 0, 0, 0, 0],
    bassBoost: 0,
    loudnessContour: false,
    autoHeadroom: true
  });
  assert.ok(eqBoost < -4 && eqBoost >= -9);
  const disabled = computeAutoHeadroomDb({
    eqActive: true,
    gains: [8, 0, 0, 0, 0, 0, 0, 0, 0, 0],
    autoHeadroom: false
  });
  assert.equal(disabled, 0);
});

test('loudness contour and bass boost shape shelves safely within preamp headroom', () => {
  const engine = createAudioEngine({
    enabled: true,
    eqEnabled: true,
    bassBoost: 0.6,
    loudnessContour: true,
    autoHeadroom: true
  });
  const processor = engine.createProcessor({
    context: fakeAudioContext(),
    source: audioNode(),
    element: {}
  });

  assert.equal(processor.bassShelf.gain.value, 6);
  assert.equal(processor.loudnessLow.gain.value, 3.5);
  assert.equal(processor.loudnessHigh.gain.value, 2.2);
  assert.ok(processor.preamp.gain.value < 1);
});

test('parametric PEQ mode applies custom filter types, frequencies, gains, and Q', () => {
  const peqBands = defaultPeqBands();
  peqBands[0] = { filterType: 'lowshelf', frequencyHz: 85, gainDb: 4.5, q: 0.8 };
  peqBands[9] = { filterType: 'highshelf', frequencyHz: 12000, gainDb: -3, q: 1.4 };
  const engine = createAudioEngine({
    enabled: true,
    eqEnabled: true,
    eqMode: 'parametric',
    peqBands
  });
  const processor = engine.createProcessor({
    context: fakeAudioContext(),
    source: audioNode(),
    element: {}
  });

  assert.equal(processor.filters[0].type, 'lowshelf');
  assert.equal(processor.filters[0].frequency.value, 85);
  assert.equal(processor.filters[0].gain.value, 4.5);
  assert.equal(processor.filters[0].Q.value, 0.8);
  assert.equal(processor.filters[9].type, 'highshelf');
  assert.equal(processor.filters[9].frequency.value, 12000);
  assert.equal(processor.filters[9].gain.value, -3);
});

test('static ReplayGain applies per-deck gain only when replayGainEnabled is active', () => {
  const element = {};
  const engine = createAudioEngine({ enabled: true, replayGainEnabled: true });
  engine.setReplayGain(element, -6);
  const processor = engine.createProcessor({
    context: fakeAudioContext(),
    source: audioNode(),
    element
  });

  assert.ok(Math.abs(processor.trackGain.gain.value - dbToGain(-6)) < 1e-12);
  engine.update({ enabled: true, replayGainEnabled: false });
  assert.ok(Math.abs(processor.trackGain.gain.value - 1) < 1e-12);
});

test('Crossfeed Pro presets resolve expected cutoffs and feed levels', () => {
  assert.deepEqual(effectiveCrossfeedParams({ crossfeedPreset: 'bs2b' }), { cutoffHz: 700, level: 0.24 });
  assert.deepEqual(effectiveCrossfeedParams({ crossfeedPreset: 'chu_moy' }), { cutoffHz: 700, level: 0.3 });
  assert.deepEqual(effectiveCrossfeedParams({ crossfeedPreset: 'meier' }), { cutoffHz: 650, level: 0.2 });
  assert.deepEqual(
    effectiveCrossfeedParams({ crossfeedPreset: 'custom', crossfeedCutoffHz: 820, crossfeedLevel: 0.35 }),
    { cutoffHz: 820, level: 0.35 }
  );
});

test('Desktop AutoEQ catalog matches headphone devices and provides Harman and Official curves', () => {
  assert.equal(HEADPHONE_PROFILES.length, 32);
  const qcy = matchHeadphoneDevice('QCY MeloBuds N20 Stereo');
  assert.equal(qcy?.id, 'autoeq_qcy_ht20');
  assert.equal(headphoneProfileGains(qcy, 'HARMAN').length, 10);
  assert.equal(headphoneProfileGains(qcy, 'OFFICIAL').length, 10);
});

test('Desktop FIR impulses build 128-tap kernels and parse valid 16-bit WAV impulses', () => {
  const builtIn = resolveBuiltInFirImpulse('mastering_stage');
  assert.equal(builtIn.left.length, 128);
  assert.equal(builtIn.right.length, 128);

  const frames = 32;
  const dataBytes = frames * 4;
  const buf = new ArrayBuffer(44 + dataBytes);
  const view = new DataView(buf);
  const writeStr = (off, str) => { for (let i = 0; i < str.length; i += 1) view.setUint8(off + i, str.charCodeAt(i)); };
  writeStr(0, 'RIFF');
  view.setUint32(4, 36 + dataBytes, true);
  writeStr(8, 'WAVE');
  writeStr(12, 'fmt ');
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, 2, true);
  view.setUint32(24, 48000, true);
  view.setUint32(28, 48000 * 4, true);
  view.setUint16(32, 4, true);
  view.setUint16(34, 16, true);
  writeStr(36, 'data');
  view.setUint32(40, dataBytes, true);
  view.setInt16(44, 16384, true);
  view.setInt16(46, 16384, true);

  const parsed = parseWavImpulseBytes(buf);
  assert.equal(parsed?.id, 'custom');
  assert.equal(parsed?.left.length, 32);
  assert.ok(parsed.left[0] > 0.5);
});

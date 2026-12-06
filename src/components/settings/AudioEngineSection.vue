<!--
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
-->

<script>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import NeumorphicKnob from '../controls/NeumorphicKnob.vue';
import { HEADPHONE_PROFILES } from '../../audio/engine/headphoneProfiles.js';
import { FIR_PRESETS } from '../../audio/engine/firImpulses.js';

export default {
  name: 'AudioEngineSection',
  components: {
    NeumorphicKnob
  },
  props: { app: { type: Object, required: true } },
  setup(props) {
    const spectrum = ref(Array.from({ length: 32 }, () => 0));
    const profileInput = ref(null);
    const firInput = ref(null);
    const selectedPeqIndex = ref(0);
    let animationFrame = 0;

    const autoEqStatus = computed(() => {
      const profile = props.app.audioEngineAutoProfile.value || props.app.audioEngineAutoProfile;
      const parts = [
        profile?.learned ? 'Using learned profile' : 'Learning this track',
        `${profile?.profileCount || 0} saved profile${profile?.profileCount === 1 ? '' : 's'}`
      ];
      if (profile?.tempo) parts.push(`${Math.round(profile.tempo)} BPM`);
      return parts.join(' · ');
    });

    const responsePath = computed(() => {
      const config = props.app.audioEngineConfig.value || props.app.audioEngineConfig;
      const autoGains = props.app.audioEngineAutoGains.value || props.app.audioEngineAutoGains;
      const gains = config?.autoEqEnabled
        ? autoGains
        : (config?.eqMode === 'parametric'
          ? (config?.peqBands || []).map((b) => Number(b.gainDb) || 0)
          : (config?.gains || []));
      const points = gains.map((gain, index) => {
        const x = 8 + (index * 284) / Math.max(1, gains.length - 1);
        const y = Math.max(8, Math.min(112, 60 - Number(gain || 0) * 4));
        return `${x},${y}`;
      });
      return points.length ? `M ${points.join(' L ')}` : 'M 8,60 L 292,60';
    });

    const activePeqBand = computed(() => {
      const config = props.app.audioEngineConfig.value || props.app.audioEngineConfig;
      return config?.peqBands?.[selectedPeqIndex.value] || {
        filterType: 'peaking',
        frequencyHz: 1000,
        gainDb: 0,
        q: 1.0
      };
    });

    function setEqMode(mode) {
      const config = props.app.audioEngineConfig.value;
      if (!config) return;
      props.app.audioEngineConfig.value = {
        ...config,
        enabled: true,
        eqEnabled: true,
        autoEqEnabled: false,
        eqMode: mode === 'parametric' ? 'parametric' : 'graphic'
      };
    }

    function updatePeqBand(patch) {
      const config = props.app.audioEngineConfig.value;
      if (!config?.peqBands) return;
      const next = config.peqBands.map((band, idx) =>
        idx === selectedPeqIndex.value ? { ...band, ...patch } : band
      );
      props.app.audioEngineConfig.value = {
        ...config,
        enabled: true,
        eqEnabled: true,
        autoEqEnabled: false,
        eqMode: 'parametric',
        peqBands: next
      };
    }

    const firOptions = computed(() => {
      const config = props.app.audioEngineConfig.value || props.app.audioEngineConfig;
      const list = [...FIR_PRESETS];
      if (config?.customFirName || config?.firImpulseId === 'custom') {
        list.push({ id: 'custom', label: config.customFirName || 'Custom IR' });
      }
      return list;
    });

    function updateSpectrum() {
      const next = props.app.audioSpectrum?.(32) || [];
      spectrum.value = spectrum.value.map((value, index) => Math.max(next[index] || 0, value * 0.78));
      animationFrame = window.requestAnimationFrame(updateSpectrum);
    }

    async function importProfile(event) {
      try {
        await props.app.importAudioEngineProfile(event.target.files?.[0]);
      } catch (error) {
        props.app.audioEngineMessage.value = error.message || 'Could not import that audio profile.';
      } finally {
        event.target.value = '';
      }
    }

    async function importFir(event) {
      try {
        await props.app.importCustomFirImpulse?.(event.target.files?.[0]);
      } catch (error) {
        props.app.audioEngineMessage.value = error.message || 'No se pudo importar el impulso FIR.';
      } finally {
        event.target.value = '';
      }
    }

    onMounted(() => {
      updateSpectrum();
      props.app.loadAudioOutputDevices?.();
    });
    onBeforeUnmount(() => window.cancelAnimationFrame(animationFrame));

    return {
      ...props.app,
      spectrum,
      profileInput,
      firInput,
      selectedPeqIndex,
      activePeqBand,
      headphoneProfiles: HEADPHONE_PROFILES,
      firOptions,
      responsePath,
      autoEqStatus,
      setEqMode,
      updatePeqBand,
      importProfile,
      importFir
    };
  }
};
</script>

<template>
  <section id="settings-audio-engine" class="settings-section audio-engine" aria-labelledby="settings-audio-engine-title">
    <div class="settings-section__heading audio-engine__heading">
      <div>
        <h2 id="settings-audio-engine-title">{{ $t('ui.settingsExtras.audioEngine') }}</h2>
        <p>{{ $t('ui.settingsExtras.audioEngineDescription') }}</p>
      </div>
      <q-toggle v-model="audioEngineConfig.enabled" color="primary" :aria-label="$t('ui.settingsExtras.audioEngine')" />
    </div>

    <div class="audio-engine__monitor" :class="{ 'audio-engine__monitor--bypassed': !audioEngineConfig.enabled }">
      <div class="audio-engine__spectrum" aria-hidden="true">
        <i v-for="(level, index) in spectrum" :key="index" :style="{ height: `${Math.max(3, level * 100)}%` }"></i>
      </div>
      <svg class="audio-engine__response" viewBox="0 0 300 120" preserveAspectRatio="none" :aria-label="$t('ui.settingsExtras.equalizerCurve')">
        <line x1="0" y1="60" x2="300" y2="60" />
        <path :d="responsePath" />
      </svg>
      <span>{{ audioEngineConfig.enabled ? (audioEngineConfig.autoEqEnabled ? $t('ui.settingsExtras.autoEqActive') : audioEngineConfig.eqEnabled ? $t('ui.settingsExtras.manualEqActive') : $t('ui.settingsExtras.direct')) : $t('ui.settingsExtras.bypassed') }}</span>
    </div>

    <div class="settings-row">
      <div class="settings-row__copy">
        <label for="settings-engine-auto-eq">{{ $t('ui.settingsExtras.automaticEq') }}</label>
        <p>{{ $t('ui.settingsExtras.autoEqDescription') }}</p>
      </div>
      <q-toggle
        id="settings-engine-auto-eq"
        :model-value="audioEngineConfig.autoEqEnabled"
        :disable="!audioEngineConfig.enabled"
        color="primary"
        @update:model-value="setAutoEqEnabled"
      />
    </div>
    <p v-if="audioEngineConfig.autoEqEnabled" class="audio-engine__auto-status">
      {{ autoEqStatus }}
    </p>

    <div class="settings-row">
      <div class="settings-row__copy">
        <label for="settings-engine-eq">{{ $t('ui.settingsExtras.manualEq') }}</label>
        <p>{{ $t('ui.settingsExtras.manualEqDescription') }}</p>
      </div>
      <q-toggle
        id="settings-engine-eq"
        :model-value="audioEngineConfig.eqEnabled"
        :disable="!audioEngineConfig.enabled"
        color="primary"
        @update:model-value="setManualEqEnabled"
      />
    </div>

    <div class="audio-engine__presets" :class="{ 'audio-engine__disabled': !audioEngineConfig.enabled || !audioEngineConfig.eqEnabled }">
      <button
        type="button"
        class="settings-option"
        :class="{ 'settings-option--active': audioEngineConfig.eqMode !== 'parametric' }"
        :disabled="!audioEngineConfig.enabled || !audioEngineConfig.eqEnabled"
        @click="setEqMode('graphic')"
      >Gráfico 10B</button>
      <button
        type="button"
        class="settings-option"
        :class="{ 'settings-option--active': audioEngineConfig.eqMode === 'parametric' }"
        :disabled="!audioEngineConfig.enabled || !audioEngineConfig.eqEnabled"
        @click="setEqMode('parametric')"
      >PEQ Pro (Paramétrico)</button>
      <button
        v-for="preset in audioEnginePresets"
        :key="preset.value"
        type="button"
        class="settings-option"
        :class="{ 'settings-option--active': audioEngineConfig.eqMode !== 'parametric' && audioEngineActivePreset === preset.value }"
        :aria-pressed="audioEngineConfig.eqMode !== 'parametric' && audioEngineActivePreset === preset.value"
        :disabled="!audioEngineConfig.enabled || !audioEngineConfig.eqEnabled"
        @click="applyAudioEnginePreset(preset.value)"
      >{{ $t(`settings.ui.optionLabels.eqPresets.${preset.value}`) }}</button>
    </div>

    <div
      v-if="audioEngineConfig.eqMode === 'parametric'"
      class="audio-engine__peq"
      :class="{ 'audio-engine__disabled': !audioEngineConfig.enabled || !audioEngineConfig.eqEnabled }"
      style="display: flex; flex-direction: column; gap: 10px; padding: 12px; border-radius: 12px; background: rgba(255,255,255,0.03); border: 1px solid rgba(255,255,255,0.08);"
    >
      <div style="display: flex; flex-wrap: wrap; gap: 6px;">
        <button
          v-for="(band, index) in audioEngineConfig.peqBands"
          :key="index"
          type="button"
          class="settings-option"
          :class="{ 'settings-option--active': selectedPeqIndex === index }"
          :disabled="!audioEngineConfig.enabled || !audioEngineConfig.eqEnabled"
          @click="selectedPeqIndex = index"
        >B{{ index + 1 }} · {{ band.frequencyHz >= 1000 ? `${(band.frequencyHz / 1000).toFixed(1)}k` : Math.round(band.frequencyHz) }}</button>
      </div>
      <div style="display: flex; gap: 6px; flex-wrap: wrap;">
        <button
          v-for="opt in [{ id: 'peaking', label: 'Peaking' }, { id: 'lowshelf', label: 'Low Shelf' }, { id: 'highshelf', label: 'High Shelf' }]"
          :key="opt.id"
          type="button"
          class="settings-option"
          :class="{ 'settings-option--active': activePeqBand.filterType === opt.id }"
          :disabled="!audioEngineConfig.enabled || !audioEngineConfig.eqEnabled"
          @click="updatePeqBand({ filterType: opt.id })"
        >{{ opt.label }}</button>
      </div>
      <div class="settings-row settings-row--slider">
        <div class="settings-row__copy"><label>Frecuencia</label></div>
        <div class="settings-slider">
          <q-slider
            :model-value="activePeqBand.frequencyHz"
            :min="20"
            :max="20000"
            :step="10"
            :disable="!audioEngineConfig.enabled || !audioEngineConfig.eqEnabled"
            color="primary"
            @update:model-value="(val) => updatePeqBand({ frequencyHz: Number(val) })"
          />
          <output>{{ Math.round(activePeqBand.frequencyHz) }} Hz</output>
        </div>
      </div>
      <div class="settings-row settings-row--slider">
        <div class="settings-row__copy"><label>Ganancia</label></div>
        <div class="settings-slider">
          <q-slider
            :model-value="activePeqBand.gainDb"
            :min="-12"
            :max="12"
            :step="0.5"
            :disable="!audioEngineConfig.enabled || !audioEngineConfig.eqEnabled"
            color="primary"
            @update:model-value="(val) => updatePeqBand({ gainDb: Number(val) })"
          />
          <output>{{ Number(activePeqBand.gainDb).toFixed(1) }} dB</output>
        </div>
      </div>
      <div class="settings-row settings-row--slider">
        <div class="settings-row__copy"><label>Factor Q</label></div>
        <div class="settings-slider">
          <q-slider
            :model-value="activePeqBand.q"
            :min="0.25"
            :max="12"
            :step="0.05"
            :disable="!audioEngineConfig.enabled || !audioEngineConfig.eqEnabled"
            color="primary"
            @update:model-value="(val) => updatePeqBand({ q: Number(val) })"
          />
          <output>{{ Number(activePeqBand.q).toFixed(2) }}</output>
        </div>
      </div>
    </div>

    <div v-else class="audio-engine__equalizer" :class="{ 'audio-engine__disabled': !audioEngineConfig.enabled || !audioEngineConfig.eqEnabled }">
      <label v-for="(band, index) in audioEngineBands" :key="band.frequency" class="audio-engine__band">
        <output>{{ Number(audioEngineConfig.gains[index]).toFixed(1) }}</output>
        <input
          v-model.number="audioEngineConfig.gains[index]"
          type="range"
          min="-12"
          max="12"
          step="0.5"
          :disabled="!audioEngineConfig.enabled || !audioEngineConfig.eqEnabled"
          :aria-label="$t('ui.settingsExtras.hertzGain', { frequency: band.frequency })"
        />
        <span>{{ band.label }}</span>
      </label>
    </div>

    <div class="audio-engine__control-grid" style="display: flex; justify-content: space-around; align-items: flex-start; padding: 16px 8px;">
      <div class="audio-engine__control-item">
        <NeumorphicKnob
          v-model="audioEngineConfig.preampDb"
          :min="-12"
          :max="6"
          :step="0.5"
          :default-value="0"
          :label="$t('ui.settingsExtras.preamp')"
          unit="dB"
          :size="50"
          :disabled="!audioEngineConfig.enabled || !audioEngineConfig.eqEnabled"
        />
      </div>
      <div class="audio-engine__control-item">
        <NeumorphicKnob
          v-model="audioEngineConfig.q"
          :min="0.4"
          :max="2.4"
          :step="0.1"
          :default-value="1.4"
          :label="$t('ui.settingsExtras.bandWidth')"
          unit="Q"
          :size="50"
          :disabled="!audioEngineConfig.enabled"
        />
      </div>
      <div class="audio-engine__control-item">
        <NeumorphicKnob
          v-model="audioEngineConfig.balance"
          :min="-1"
          :max="1"
          :step="0.05"
          :default-value="0"
          :label="$t('ui.settingsExtras.balance')"
          unit="Pan"
          :size="50"
          :disabled="!audioEngineConfig.enabled"
        />
      </div>
    </div>

    <div class="settings-row">
      <div class="settings-row__copy">
        <label for="settings-engine-leveling">{{ $t('ui.settingsExtras.dynamicLeveling') }}</label>
        <p>{{ $t('ui.settingsExtras.dynamicLevelingDescription') }}</p>
      </div>
      <q-toggle id="settings-engine-leveling" v-model="volumeNormalizationEnabled" color="primary" />
    </div>

    <div class="settings-row" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-engine-headroom">{{ $t('ui.settingsExtras.autoHeadroom') }}</label>
        <p>{{ $t('ui.settingsExtras.autoHeadroomDescription') }}</p>
      </div>
      <q-toggle id="settings-engine-headroom" v-model="audioEngineConfig.autoHeadroom" :disable="!audioEngineConfig.enabled" color="primary" />
    </div>

    <div class="settings-row" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-engine-loudness">{{ $t('ui.settingsExtras.loudnessContour') }}</label>
        <p>{{ $t('ui.settingsExtras.loudnessContourDescription') }}</p>
      </div>
      <q-toggle id="settings-engine-loudness" v-model="audioEngineConfig.loudnessContour" :disable="!audioEngineConfig.enabled" color="primary" />
    </div>

    <div class="settings-row" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-engine-limiter">{{ $t('ui.settingsExtras.safetyLimiter') }}</label>
        <p>{{ $t('ui.settingsExtras.safetyLimiterDescription') }}</p>
      </div>
      <q-toggle id="settings-engine-limiter" v-model="audioEngineConfig.limiterEnabled" :disable="!audioEngineConfig.enabled" color="primary" />
    </div>

    <div class="settings-row" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-engine-crossfeed">{{ $t('ui.settingsExtras.bs2bCrossfeed') }}</label>
        <p>{{ $t('ui.settingsExtras.bs2bCrossfeedDescription') }}</p>
      </div>
      <q-toggle id="settings-engine-crossfeed" v-model="audioEngineConfig.crossfeedEnabled" :disable="!audioEngineConfig.enabled" color="primary" />
    </div>

    <div v-if="audioEngineConfig.crossfeedEnabled" class="audio-engine__presets" :class="{ 'audio-engine__disabled': !audioEngineConfig.enabled }">
      <button
        v-for="cf in [{ id: 'bs2b', label: 'BS2B' }, { id: 'chu_moy', label: 'Chu Moy' }, { id: 'meier', label: 'Jan Meier' }, { id: 'custom', label: 'Custom' }]"
        :key="cf.id"
        type="button"
        class="settings-option"
        :class="{ 'settings-option--active': audioEngineConfig.crossfeedPreset === cf.id }"
        :disabled="!audioEngineConfig.enabled"
        @click="audioEngineConfig.crossfeedPreset = cf.id"
      >{{ cf.label }}</button>
    </div>

    <div v-if="audioEngineConfig.crossfeedEnabled && audioEngineConfig.crossfeedPreset === 'custom'" class="settings-row settings-row--slider" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy"><label>Corte Crossfeed</label></div>
      <div class="settings-slider">
        <q-slider v-model="audioEngineConfig.crossfeedCutoffHz" :min="500" :max="900" :step="10" :disable="!audioEngineConfig.enabled" color="primary" />
        <output>{{ Math.round(audioEngineConfig.crossfeedCutoffHz) }} Hz</output>
      </div>
    </div>

    <div v-if="audioEngineConfig.crossfeedEnabled && audioEngineConfig.crossfeedPreset === 'custom'" class="settings-row settings-row--slider" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy"><label>Nivel Crossfeed</label></div>
      <div class="settings-slider">
        <q-slider v-model="audioEngineConfig.crossfeedLevel" :min="0.05" :max="0.45" :step="0.01" :disable="!audioEngineConfig.enabled" color="primary" />
        <output>{{ Math.round(Number(audioEngineConfig.crossfeedLevel) * 100) }}%</output>
      </div>
    </div>

    <div class="settings-row" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-engine-replaygain">ReplayGain (-14 LUFS sin compresión)</label>
        <p>Ajusta la ganancia estática de cada pista usando metadatos EBU R128 sin aplastar el rango dinámico.</p>
      </div>
      <q-toggle id="settings-engine-replaygain" v-model="audioEngineConfig.replayGainEnabled" :disable="!audioEngineConfig.enabled" color="primary" />
    </div>

    <div class="settings-row" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-engine-nightmode">Modo Nocturno (DRC Inteligente)</label>
        <p>Eleva pasajes suaves y controla picos fuertes para escuchar de noche a bajo volumen.</p>
      </div>
      <q-toggle id="settings-engine-nightmode" v-model="audioEngineConfig.nightModeEnabled" :disable="!audioEngineConfig.enabled" color="primary" />
    </div>

    <div class="settings-row" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-engine-mono">Modo Mono limpio</label>
        <p>Suma L+R con ganancia compensada para usar un solo auricular o altavoz mono.</p>
      </div>
      <q-toggle id="settings-engine-mono" v-model="audioEngineConfig.monoFold" :disable="!audioEngineConfig.enabled" color="primary" />
    </div>

    <div class="settings-row audio-engine__output-row" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-headphone-profile">AutoEQ por modelo de audífono ({{ headphoneProfiles.length }} modelos)</label>
        <p>Aplica curvas Harman u Oficiales para QCY, Sony, Apple, Samsung, Nothing, Bose, Sennheiser y más.</p>
      </div>
      <div style="display: flex; gap: 8px; align-items: center; flex-wrap: wrap;">
        <select
          id="settings-headphone-profile"
          class="audio-engine__select"
          :value="audioEngineConfig.headphoneProfileId"
          :disabled="!audioEngineConfig.enabled"
          @change="(e) => applyHeadphoneProfile(e.target.value, audioEngineConfig.headphoneCurveStyle)"
        >
          <option value="">Automático (detectar salida)</option>
          <option v-for="hp in headphoneProfiles" :key="hp.id" :value="hp.id">{{ hp.displayName }}</option>
        </select>
        <button
          type="button"
          class="settings-option"
          :class="{ 'settings-option--active': audioEngineConfig.headphoneCurveStyle !== 'OFFICIAL' }"
          :disabled="!audioEngineConfig.enabled"
          @click="applyHeadphoneProfile(audioEngineConfig.headphoneProfileId, 'HARMAN')"
        >Harman</button>
        <button
          type="button"
          class="settings-option"
          :class="{ 'settings-option--active': audioEngineConfig.headphoneCurveStyle === 'OFFICIAL' }"
          :disabled="!audioEngineConfig.enabled"
          @click="applyHeadphoneProfile(audioEngineConfig.headphoneProfileId, 'OFFICIAL')"
        >Oficial</button>
      </div>
    </div>

    <div class="settings-row" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label>Convolver FIR (Impulso Acústico)</label>
        <p>Fase lineal de estudio, Mastering Pro o importa tu propio archivo .wav / .irs.</p>
      </div>
      <button type="button" class="settings-button" :disabled="!audioEngineConfig.enabled" @click="firInput?.click()">
        <q-icon name="upload" />Importar .wav / .irs
      </button>
      <input ref="firInput" class="audio-engine__file" type="file" accept=".wav,.irs,audio/wav" @change="importFir" />
    </div>

    <div class="audio-engine__presets" :class="{ 'audio-engine__disabled': !audioEngineConfig.enabled }">
      <button
        v-for="fir in firOptions"
        :key="fir.id"
        type="button"
        class="settings-option"
        :class="{ 'settings-option--active': audioEngineConfig.firImpulseId === fir.id }"
        :disabled="!audioEngineConfig.enabled"
        @click="audioEngineConfig.firImpulseId = fir.id"
      >{{ fir.label }}</button>
    </div>

    <div class="settings-row settings-row--slider" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy"><label>Calidez de Bulbos (Tube Warmth 2x)</label></div>
      <div class="settings-slider">
        <q-slider v-model="audioEngineConfig.tubeWarmth" :min="0" :max="1" :step="0.05" :disable="!audioEngineConfig.enabled" color="primary" />
        <output>{{ Math.round(Number(audioEngineConfig.tubeWarmth) * 100) }}%</output>
      </div>
    </div>

    <div class="settings-row settings-row--slider" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy"><label>Claridad Dinámica</label></div>
      <div class="settings-slider">
        <q-slider v-model="audioEngineConfig.dynamicClarity" :min="0" :max="1" :step="0.05" :disable="!audioEngineConfig.enabled" color="primary" />
        <output>{{ Math.round(Number(audioEngineConfig.dynamicClarity) * 100) }}%</output>
      </div>
    </div>

    <div class="settings-row settings-row--slider" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy"><label>Excitador Armónico Sub-Bass</label></div>
      <div class="settings-slider">
        <q-slider v-model="audioEngineConfig.subBassExciter" :min="0" :max="1" :step="0.05" :disable="!audioEngineConfig.enabled" color="primary" />
        <output>{{ Math.round(Number(audioEngineConfig.subBassExciter) * 100) }}%</output>
      </div>
    </div>

    <div class="settings-row" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-engine-spatial">{{ $t('ui.settingsExtras.spatialStage') }}</label>
        <p>{{ $t('ui.settingsExtras.spatialStageDescription') }}</p>
      </div>
      <q-toggle id="settings-engine-spatial" v-model="audioEngineConfig.spatialEnabled" :disable="!audioEngineConfig.enabled" color="primary" />
    </div>

    <div v-if="audioEngineConfig.spatialEnabled" class="settings-row settings-row--slider" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-spatial-width">{{ $t('ui.settingsExtras.spatialWidth') }}</label>
      </div>
      <div class="settings-slider">
        <q-slider
          id="settings-spatial-width"
          v-model="audioEngineConfig.spatialWidth"
          :min="0.1"
          :max="1"
          :step="0.05"
          :disable="!audioEngineConfig.enabled"
          color="primary"
        />
        <output>{{ Math.round(Number(audioEngineConfig.spatialWidth) * 100) }}%</output>
      </div>
    </div>

    <div class="settings-row settings-row--slider" :class="{ 'settings-row--disabled': !audioEngineConfig.enabled || (!audioEngineConfig.eqEnabled && !audioEngineConfig.autoEqEnabled) }">
      <div class="settings-row__copy">
        <label for="settings-bass-boost">{{ $t('ui.settingsExtras.bassBoost') }}</label>
      </div>
      <div class="settings-slider">
        <q-slider
          id="settings-bass-boost"
          v-model="audioEngineConfig.bassBoost"
          :min="0"
          :max="1"
          :step="0.05"
          :disable="!audioEngineConfig.enabled || (!audioEngineConfig.eqEnabled && !audioEngineConfig.autoEqEnabled)"
          color="primary"
        />
        <output>{{ Math.round(Number(audioEngineConfig.bassBoost) * 100) }}%</output>
      </div>
    </div>

    <div class="settings-row settings-row--slider">
      <div class="settings-row__copy">
        <label for="settings-output-gain">{{ $t('ui.settingsExtras.globalGain') }}</label>
        <p>{{ $t('ui.settingsExtras.globalGainDescription') }}</p>
      </div>
      <div class="settings-slider">
        <q-slider
          id="settings-output-gain"
          v-model="audioEngineConfig.outputGainDb"
          :min="-24"
          :max="6"
          :step="0.5"
          color="primary"
        />
        <output>{{ Number(audioEngineConfig.outputGainDb).toFixed(1) }} dB</output>
      </div>
    </div>

    <div class="settings-row settings-row--slider" :class="{ 'settings-row--disabled': !activeTrack || !audioEngineConfig.enabled }">
      <div class="settings-row__copy">
        <label for="settings-track-gain">{{ $t('ui.settingsExtras.trackGain') }}</label>
        <p>{{ activeTrack ? $t('ui.settingsExtras.rememberedFor', { title: activeTrack.title }) : $t('ui.settingsExtras.playToSetGain') }}</p>
      </div>
      <div class="settings-slider">
        <q-slider
          id="settings-track-gain"
          :model-value="activeTrackGainDb"
          :min="-12"
          :max="12"
          :step="0.5"
          :disable="!activeTrack || !audioEngineConfig.enabled"
          color="primary"
          @update:model-value="setActiveTrackGain"
        />
        <output>{{ Number(activeTrackGainDb).toFixed(1) }} dB</output>
      </div>
    </div>

    <div class="settings-row audio-engine__output-row">
      <div class="settings-row__copy">
        <label for="settings-audio-output">{{ $t('ui.settingsExtras.outputDevice') }}</label>
        <p>{{ $t('ui.settingsExtras.outputDeviceDescription') }}</p>
      </div>
      <select id="settings-audio-output" v-model="audioEngineConfig.outputDeviceId" class="audio-engine__select" :disabled="audioOutputLoading">
        <option v-for="device in audioOutputDevices" :key="device.deviceId" :value="device.deviceId">{{ device.deviceId === 'default' ? $t('ui.settingsExtras.systemDefault') : device.label }}</option>
      </select>
    </div>

    <div class="audio-engine__actions">
      <button type="button" class="settings-button" @click="exportAudioEngineProfile"><q-icon name="download" />{{ $t('ui.settingsExtras.exportProfile') }}</button>
      <button type="button" class="settings-button" @click="profileInput?.click()"><q-icon name="upload" />{{ $t('ui.settingsExtras.importProfile') }}</button>
      <button type="button" class="settings-link-button settings-link-button--danger" @click="resetAudioEngine"><q-icon name="restart_alt" />{{ $t('ui.settingsExtras.resetEngine') }}</button>
      <input ref="profileInput" class="audio-engine__file" type="file" accept="application/json,.json" @change="importProfile" />
      <p v-if="audioEngineMessage" class="audio-engine__message" aria-live="polite">{{ audioEngineMessage }}</p>
    </div>
  </section>
</template>

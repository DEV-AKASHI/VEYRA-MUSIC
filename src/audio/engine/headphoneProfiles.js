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

// 32 curated AutoEQ Harman + Official Signature headphone/IEM profiles (matching Android AutoEqCatalog).
// Bands correspond to EQ_FREQUENCIES: [32, 64, 125, 250, 500, 1k, 2k, 4k, 8k, 16k] Hz.
export const HEADPHONE_PROFILES = [
  // QCY
  {
    id: 'autoeq_qcy_h3',
    brand: 'QCY',
    displayName: 'QCY H3 / H3 Pro ANC',
    matchTokens: ['qcy h3', 'qcy-h3', 'h3 anc', 'h3 pro'],
    gains: [-1.5, -2.5, -2.0, -0.5, 1.0, 1.5, 2.5, 2.0, 1.0, 1.5],
    officialGains: [1.5, 1.0, -0.5, 0.0, 0.5, 1.0, 2.0, 2.5, 2.0, 1.5]
  },
  {
    id: 'autoeq_qcy_ht20',
    brand: 'QCY',
    displayName: 'QCY HT20 / MeloBuds N20',
    matchTokens: ['melobuds n20', 'qcy ht20', 'qcy-ht20', 'ht20'],
    gains: [-0.5, -1.5, -1.5, -0.5, 1.0, 1.5, 2.0, 1.5, 0.5, 1.5],
    officialGains: [2.0, 1.5, 0.0, -0.5, 0.5, 1.5, 2.0, 2.0, 1.5, 1.5]
  },
  {
    id: 'autoeq_qcy_melobuds',
    brand: 'QCY',
    displayName: 'QCY MeloBuds Pro / HT05 / HT07',
    matchTokens: ['melobuds pro', 'melobuds', 'qcy ht05', 'qcy-ht05', 'qcy ht07', 'qcy-ht07', 'qcy t13'],
    gains: [0.0, -1.5, -2.0, -1.0, 1.0, 1.5, 2.0, 1.5, 0.5, 1.5],
    officialGains: [2.0, 1.0, -0.5, 0.0, 1.0, 1.5, 2.0, 2.0, 1.0, 1.5]
  },
  // Sony
  {
    id: 'autoeq_wh1000xm5',
    brand: 'Sony',
    displayName: 'Sony WH-1000XM5',
    matchTokens: ['wh-1000xm5', 'wh1000xm5'],
    gains: [-1.5, -3.0, -4.0, -2.5, 1.0, 2.0, 3.5, 2.5, 1.5, 2.0],
    officialGains: [1.5, 0.5, -1.5, -1.0, 1.0, 1.5, 2.5, 2.0, 1.5, 2.0]
  },
  {
    id: 'autoeq_wh1000xm4',
    brand: 'Sony',
    displayName: 'Sony WH-1000XM4',
    matchTokens: ['wh-1000xm4', 'wh1000xm4'],
    gains: [-2.0, -4.0, -4.5, -2.5, 1.5, 2.5, 3.5, 2.5, 1.5, 2.5],
    officialGains: [1.5, 0.0, -2.0, -1.0, 1.0, 2.0, 2.5, 2.0, 1.5, 2.0]
  },
  {
    id: 'autoeq_wf1000xm5',
    brand: 'Sony',
    displayName: 'Sony WF-1000XM5',
    matchTokens: ['wf-1000xm5', 'wf1000xm5'],
    gains: [0.5, -1.0, -1.5, -1.0, 0.5, 1.5, 2.5, 3.0, 2.0, 1.5],
    officialGains: [2.0, 1.0, -0.5, 0.0, 0.5, 1.5, 2.0, 2.5, 2.0, 1.5]
  },
  {
    id: 'autoeq_sony_ult',
    brand: 'Sony',
    displayName: 'Sony ULT WEAR',
    matchTokens: ['ult wear', 'wh-ult900n'],
    gains: [-3.5, -4.5, -3.5, -1.5, 1.0, 2.0, 3.0, 2.5, 1.5, 2.0],
    officialGains: [3.0, 2.0, -1.0, -0.5, 0.5, 1.5, 2.0, 2.0, 1.5, 1.5]
  },
  {
    id: 'autoeq_sony_linkbuds_s',
    brand: 'Sony',
    displayName: 'Sony LinkBuds S',
    matchTokens: ['linkbuds s', 'wf-ls900n'],
    gains: [0.5, -1.0, -1.5, -0.5, 0.5, 1.5, 2.0, 2.0, 1.5, 1.5],
    officialGains: [2.0, 1.0, -0.5, 0.0, 0.5, 1.5, 2.0, 2.0, 1.5, 1.5]
  },
  // Apple
  {
    id: 'autoeq_airpods_pro',
    brand: 'Apple',
    displayName: 'Apple AirPods Pro 1 / 2',
    matchTokens: ['airpods pro'],
    gains: [2.0, 1.0, -0.5, -1.0, 0.5, 1.0, 0.5, 1.5, 2.0, 2.5],
    officialGains: [2.5, 1.5, 0.5, 0.0, 0.5, 1.0, 1.0, 1.5, 2.0, 2.0]
  },
  {
    id: 'autoeq_airpods_max',
    brand: 'Apple',
    displayName: 'Apple AirPods Max',
    matchTokens: ['airpods max'],
    gains: [1.5, 0.5, -0.5, -0.5, 0.5, 1.5, 3.0, 2.0, 1.0, 2.0],
    officialGains: [2.0, 1.5, 0.5, 0.0, 0.5, 1.5, 2.0, 1.5, 1.5, 2.0]
  },
  {
    id: 'autoeq_airpods_34',
    brand: 'Apple',
    displayName: 'Apple AirPods 3 / 4',
    matchTokens: ['airpods 4', 'airpods 3', 'airpods'],
    gains: [3.5, 2.0, -0.5, -1.5, 0.0, 1.0, 1.5, 1.5, 1.0, 1.5],
    officialGains: [3.0, 2.0, 0.5, -0.5, 0.5, 1.0, 1.5, 1.5, 1.5, 1.5]
  },
  {
    id: 'autoeq_earpods',
    brand: 'Apple',
    displayName: 'Apple EarPods (USB-C / 3.5mm)',
    matchTokens: ['earpods'],
    gains: [4.5, 2.5, 0.0, -1.0, 0.0, 0.5, 1.0, 1.5, 2.0, 2.5],
    officialGains: [3.5, 2.5, 0.5, 0.0, 0.5, 1.0, 1.5, 1.5, 1.5, 2.0]
  },
  // Samsung
  {
    id: 'autoeq_galaxy_buds3_pro',
    brand: 'Samsung',
    displayName: 'Samsung Galaxy Buds3 Pro',
    matchTokens: ['buds3 pro', 'galaxy buds3'],
    gains: [0.5, -0.5, -1.5, -1.0, 0.5, 1.5, 1.0, 0.0, -1.0, 1.0],
    officialGains: [2.0, 1.5, 0.0, -0.5, 0.5, 1.5, 1.5, 1.5, 1.0, 1.5]
  },
  {
    id: 'autoeq_galaxy_buds_pro',
    brand: 'Samsung',
    displayName: 'Samsung Galaxy Buds2 Pro / Pro',
    matchTokens: ['galaxy buds2 pro', 'galaxy buds pro', 'buds2 pro'],
    gains: [1.0, 0.0, -1.5, -1.0, 0.5, 1.5, 1.5, 0.5, -1.5, 1.0],
    officialGains: [2.0, 1.5, 0.0, -0.5, 0.5, 1.5, 1.5, 1.0, 0.5, 1.5]
  },
  {
    id: 'autoeq_galaxy_buds_fe',
    brand: 'Samsung',
    displayName: 'Samsung Galaxy Buds FE',
    matchTokens: ['buds fe', 'galaxy buds fe'],
    gains: [1.0, -0.5, -1.5, -0.5, 0.5, 1.0, 1.5, 1.0, 0.5, 1.5],
    officialGains: [2.5, 1.5, 0.0, 0.0, 0.5, 1.0, 1.5, 1.5, 1.0, 1.5]
  },
  // Nothing / CMF
  {
    id: 'autoeq_nothing_ear',
    brand: 'Nothing',
    displayName: 'Nothing Ear / Ear (a) / Ear (2)',
    matchTokens: ['nothing ear', 'ear (2)', 'ear (a)'],
    gains: [0.5, -1.5, -2.0, -1.0, 1.0, 1.5, 2.0, 1.0, -1.0, 1.5],
    officialGains: [2.5, 1.5, -0.5, -0.5, 0.5, 1.5, 2.0, 2.0, 1.0, 1.5]
  },
  {
    id: 'autoeq_cmf_buds',
    brand: 'Nothing',
    displayName: 'CMF Buds / Buds Pro 2',
    matchTokens: ['cmf buds', 'buds pro 2'],
    gains: [-1.5, -2.5, -2.0, -1.0, 1.0, 1.5, 2.0, 1.5, 0.5, 1.5],
    officialGains: [2.5, 1.5, -0.5, 0.0, 0.5, 1.5, 2.0, 2.0, 1.5, 1.5]
  },
  // Sennheiser
  {
    id: 'autoeq_momentum4',
    brand: 'Sennheiser',
    displayName: 'Sennheiser Momentum 4',
    matchTokens: ['momentum 4', 'm4ae'],
    gains: [-1.5, -2.5, -2.0, -1.0, 1.0, 1.5, 2.0, 2.0, 1.0, 1.5],
    officialGains: [1.5, 0.5, -1.0, -0.5, 0.5, 1.5, 2.0, 1.5, 1.5, 1.5]
  },
  {
    id: 'autoeq_hd600',
    brand: 'Sennheiser',
    displayName: 'Sennheiser HD 600 / HD 650',
    matchTokens: ['hd 600', 'hd600', 'hd 650', 'hd650'],
    gains: [5.0, 3.5, 1.0, -1.0, -0.5, 0.0, 0.5, 1.0, 1.5, 2.0],
    officialGains: [3.0, 2.0, 0.5, -0.5, 0.0, 0.5, 1.0, 1.0, 1.5, 1.5]
  },
  {
    id: 'autoeq_ie200',
    brand: 'Sennheiser',
    displayName: 'Sennheiser IE 200',
    matchTokens: ['ie 200', 'ie200'],
    gains: [2.0, 1.0, 0.0, -0.5, 0.5, 1.0, 1.0, 0.5, -1.0, 1.0],
    officialGains: [2.5, 1.5, 0.5, 0.0, 0.5, 1.0, 1.5, 1.0, 0.5, 1.0]
  },
  // Bose
  {
    id: 'autoeq_bose_qc',
    brand: 'Bose',
    displayName: 'Bose QuietComfort / QC Ultra',
    matchTokens: ['bose qc', 'quietcomfort', 'qc ultra'],
    gains: [-1.0, -2.0, -2.5, -1.0, 1.0, 2.0, 2.5, 1.5, 1.0, 2.0],
    officialGains: [2.0, 1.0, -1.0, -0.5, 0.5, 1.5, 2.0, 1.5, 1.5, 2.0]
  },
  // Soundcore
  {
    id: 'autoeq_soundcore',
    brand: 'Soundcore',
    displayName: 'Soundcore Space Q45 / Liberty 4 / Q30',
    matchTokens: ['soundcore', 'space q45', 'liberty 4', 'life q30', 'life q35'],
    gains: [-1.5, -3.0, -2.5, -1.0, 1.0, 2.0, 2.5, 1.5, 0.0, 1.5],
    officialGains: [2.0, 1.0, -1.0, -0.5, 0.5, 1.5, 2.0, 1.5, 1.0, 1.5]
  },
  // JBL
  {
    id: 'autoeq_jbl',
    brand: 'JBL',
    displayName: 'JBL Tour One M2 / Tune 770NC / Live',
    matchTokens: ['jbl tour', 'jbl tune', 'jbl live', 'tune 770'],
    gains: [0.5, -1.0, -1.5, -0.5, 0.5, 1.0, 1.5, 1.5, 1.0, 1.5],
    officialGains: [2.5, 1.5, 0.0, 0.0, 0.5, 1.0, 1.5, 2.0, 1.5, 1.5]
  },
  // Studio / Wired
  {
    id: 'autoeq_m50x',
    brand: 'Audio-Technica',
    displayName: 'Audio-Technica ATH-M50x / M40x',
    matchTokens: ['m50x', 'm40x', 'ath-m50'],
    gains: [1.5, -0.5, -1.5, -1.0, 1.5, 2.0, 1.5, 1.0, -1.0, 1.5],
    officialGains: [2.0, 1.0, -0.5, -0.5, 1.0, 1.5, 1.5, 1.0, 0.5, 1.5]
  },
  {
    id: 'autoeq_dt770',
    brand: 'Beyerdynamic',
    displayName: 'Beyerdynamic DT 770 / DT 990 Pro',
    matchTokens: ['dt 770', 'dt770', 'dt 990', 'dt990'],
    gains: [3.0, 1.5, -1.0, 0.0, 1.5, 1.5, 0.5, -2.5, -3.5, 0.5],
    officialGains: [2.5, 1.5, 0.0, 0.0, 1.0, 1.5, 1.0, -1.0, -1.5, 0.5]
  },
  // IEMs
  {
    id: 'autoeq_moondrop',
    brand: 'Moondrop',
    displayName: 'Moondrop Chu II / Aria 2',
    matchTokens: ['moondrop', 'chu ii', 'aria'],
    gains: [2.0, 1.0, 0.0, -0.5, 0.0, 0.5, 0.5, -0.5, 0.0, 1.0],
    officialGains: [2.5, 1.5, 0.5, 0.0, 0.0, 0.5, 1.0, 0.5, 0.5, 1.0]
  },
  {
    id: 'autoeq_truthear',
    brand: 'Truthear',
    displayName: 'Truthear Zero:RED / Hexa',
    matchTokens: ['truthear', 'hexa', 'zero:red'],
    gains: [1.0, 0.5, -0.5, -0.5, 0.5, 0.5, 0.0, -0.5, 0.0, 1.0],
    officialGains: [2.0, 1.0, 0.0, 0.0, 0.5, 0.5, 0.5, 0.5, 0.5, 1.0]
  },
  {
    id: 'autoeq_kz_iem',
    brand: 'KZ',
    displayName: 'KZ ZS10 Pro X / ZSN Pro',
    matchTokens: ['kz ', 'zsn', 'zs10'],
    gains: [0.5, -1.0, -1.5, -0.5, 1.5, 1.5, 0.5, -1.5, -2.0, 1.0],
    officialGains: [2.0, 1.0, -0.5, 0.0, 1.0, 1.5, 1.0, -0.5, -0.5, 1.0]
  },
  // Xiaomi / Huawei / Edifier / Beats
  {
    id: 'autoeq_redmi_xiaomi',
    brand: 'Xiaomi',
    displayName: 'Xiaomi / Redmi Buds 5 Pro',
    matchTokens: ['redmi buds', 'xiaomi buds'],
    gains: [1.0, -1.0, -2.0, -1.0, 1.0, 2.0, 2.5, 1.5, 0.5, 1.5],
    officialGains: [2.5, 1.5, -0.5, 0.0, 0.5, 1.5, 2.0, 2.0, 1.0, 1.5]
  },
  {
    id: 'autoeq_huawei_freebuds',
    brand: 'Huawei',
    displayName: 'Huawei FreeBuds Pro 3',
    matchTokens: ['freebuds pro', 'freebuds'],
    gains: [0.5, -1.0, -1.5, -0.5, 0.5, 1.5, 2.0, 1.5, 1.0, 1.5],
    officialGains: [2.0, 1.0, -0.5, 0.0, 0.5, 1.5, 2.0, 1.5, 1.5, 1.5]
  },
  {
    id: 'autoeq_edifier',
    brand: 'Edifier',
    displayName: 'Edifier WH950NB / W820NB Plus',
    matchTokens: ['edifier', 'wh950nb', 'w820nb'],
    gains: [-1.0, -2.0, -1.5, -0.5, 1.0, 1.5, 2.0, 1.5, 1.0, 1.5],
    officialGains: [1.5, 0.5, -0.5, 0.0, 0.5, 1.5, 2.0, 1.5, 1.5, 1.5]
  },
  {
    id: 'autoeq_beats_studio',
    brand: 'Beats',
    displayName: 'Beats Studio Pro / Fit Pro',
    matchTokens: ['beats studio', 'studio pro', 'fit pro'],
    gains: [-1.5, -2.5, -2.0, -1.0, 1.0, 2.0, 2.5, 2.0, 1.5, 2.0],
    officialGains: [2.5, 1.5, -0.5, -0.5, 0.5, 1.5, 2.0, 2.0, 1.5, 1.5]
  }
];

export function findHeadphoneProfileById(id) {
  if (!id) return null;
  return HEADPHONE_PROFILES.find((p) => p.id === id) || null;
}

export function matchHeadphoneDevice(label) {
  const normalized = String(label || '').trim().toLowerCase();
  if (!normalized) return null;
  return HEADPHONE_PROFILES.find((profile) =>
    profile.matchTokens.some((token) => normalized.includes(token))
  ) || null;
}

export function headphoneProfileGains(profile, style = 'HARMAN') {
  if (!profile) return null;
  return style === 'OFFICIAL' ? [...profile.officialGains] : [...profile.gains];
}

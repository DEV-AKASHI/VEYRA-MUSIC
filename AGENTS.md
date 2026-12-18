# AGENTS.md — Veyra Music

Instrucciones para agentes de IA que trabajen en este repositorio.
**Sello:** AKASHI DEV  
**Lee este archivo completo antes de tocar código.**

---

## 1. Identidad del Proyecto

**Veyra Music** es un reproductor y cliente de música multiplataforma de grado profesional para *power-users*, desarrollado bajo el sello personal de **AKASHI DEV** a partir del fork de Orchard.

Cuenta con capacidades avanzadas de audio, metadatos y conectividad: Smart Crossfade (planificación WSOLA y detección de beats con Earmark/Rust), Best Mix armónico, **Motor Acústico Veyra Pro** (DSP de 64 bits con **PEQ Pro paramétrico completo** + EQ gráfico Orfanidis 10B, catálogo **AutoEQ Harman + Firma Oficial** de 32 modelos manual/automático, **Convolver FIR** con 5 presets de 128 taps + importador `.wav`/`.irs` hasta 512 taps, **Tube Warmth 2x** con filtro DC 12 Hz, **Claridad Dinámica**, **Sub-Bass Harmonic Exciter**, **Crossfeed Pro** `BS2B`/`Chu Moy`/`Jan Meier`/`Custom`, **ReplayGain `-14 LUFS`** estático, **Modo Nocturno DRC**, Mono Fold, Balance L/R, limitador *lookahead* y Espacial 3D), **Recap oficial de YouTube Music** (`FEmusic_listening_review`, oculto hasta el 2 de diciembre de 2027), letras sincronizadas (**LRCLIB** + **am-lyrics** + YouTube), enriquecimiento de carátulas y artistas (**MusicBrainz**, **Cover Art Archive**, **Fanart.tv**, **TheAudioDB** y **Spotify Canvas**), *scrobbling* (**Last.fm** y **ListenBrainz**), sesiones sincronizadas (*Listening Parties*), cliente nativo Android y sincronización en la nube con **Supabase** (con keep-alive cada 24 horas).

- **Nombre oficial:** Veyra Music
- **Desarrollador / Sello:** AKASHI DEV
- **Repositorio oficial:** `https://github.com/DEV-AKASHI/VEYRA-MUSIC` *(migrado desde `SCARLXRD-1/VEYRA-MUSIC`)*
- **Filosofía:** Rendimiento extremo, fidelidad de audio impecable y una estética propia curada al gusto de **AKASHI DEV** (superficies vítreas limpias, acentos luminosos de alto contraste y carácter técnico).

### Licencia y preservación de código

- El proyecto mantiene licencia **AGPL-3.0-or-later**.
- Las cabeceras de licencia existentes en los archivos `.js` se mantienen íntegras. Se pueden incorporar menciones de copyright adicionales de Veyra Music / AKASHI DEV sin alterar las referencias legales originales.

---

## 2. Sistema de Diseño: Estilos Visuales AKASHI DEV

Toda interfaz de Veyra Music (Desktop, Web y Android) se rige por la línea estética curada por **AKASHI DEV**, evitando plantillas genéricas y sin reintroducir temas heredados obsoletos (**Grove**, **Canopy** o tarjetas opacas de **Obsidian Slate**).

### 2.1 Identidades Visuales Activas

1. **Liquid Aurora (Principal — `isLiquidAurora` / Desktop Glass):**
   - **Estética:** Cristal líquido translúcido, reflejos especulares superiores sutiles, contraste nítido sobre fondos ambientales reales extraídos de la carátula y malla luminosa **Aurora** (Violet `#7C3AED` / Azul Eléctrico `#2563EB` / Sky Flare `#38BDF8`).
   - **Superficies:** Paneles translúcidos (`rgba` / `Color.White` con alpha bajo y `backdrop-filter: blur`), bordes *hairline* luminosos y jerarquía clara sin cajas pesadas ni sombras opacas.
2. **Cyberpunk (Secundaria — `isCyberpunk`):**
   - **Estética:** Neo-Brutalismo técnico de alto contraste adaptado al estilo **AKASHI DEV**.
   - **Geometría y acentos:** Cortes firmes (`6.dp`), bordes sólidos de `2.dp` (`VeyraCyber.cyan`), acentos `acidYellow` / `cyan`, etiquetas técnicas tabulares (`[LIVE // DSP]`, `[YT MUSIC // RECAP]`) y fondo `#070A12` con proyección ambiental real de la carátula (sin cuadrículas decorativas).
3. **Aura Sync RGB:**
   - Iluminación RGB perimetral continua (sin rotación geométrica de rectángulos) sincronizada al estado de reproducción y configurable desde Ajustes.

### 2.2 Pilares de Composición e Interacción

1. **Fondo Ambiental Dinámico:** Proyección suave de la carátula activa con tonos adaptativos para garantizar legibilidad de texto y controles en todo momento.
2. **Controles Táctiles y Reactivos:** Físicas elásticas (*spring*), micro-bordes luminosos, indicadores de estado (`StatusPillBadge`) con punto activo y *scrubbers* con onda sinusoidal viva en reproducción.
3. **Consistencia Multiplataforma:** Mismos flujos, rutas y conceptos visuales entre Desktop y Android, adaptados ergonómicamente a escritorio, teléfono, tablet, plegables y Android TV.

---

## 3. Reglas de Oro de Ingeniería

1. **Estabilidad primero:** No romper la compatibilidad de almacenamiento persistente (`orchard:*` / `veyra:*` en almacenamiento local y rutas de `userData`).
2. **No introducir dependencias innecesarias:** Mantener el stack ligero y de alto rendimiento.
3. **Seguridad y secretos:** Nunca colocar API keys o credenciales literales en código rastreado por Git; usar `.env`, `local.properties` o variables de entorno.
4. **Respeto a motores críticos:** Preservar la compatibilidad de `TransitionFilter` (PCM 16-bit), Smart Crossfade, WSOLA y Earmark al trabajar en el pipeline de audio.
5. **Verificación continua:** Toda modificación debe verificar que `npm test`, `npm run test:native`, `npx vite build` y en cambios móviles `mobile/android/gradlew -p mobile/android testDebugUnitTest assembleDebug` pasen en verde.
6. **Estilo de código limpio:** ESM puro (`type: "module"`), Vue 3.5, 2 espacios, punto y coma, CSS plano en `src/styles/`.

### Invariantes Técnicas Críticas (NO romper)

- **Android Media3 PCM 16-bit estricto:** `TransitionFilter.kt` y `SonicAudioProcessor` solo aceptan `C.ENCODING_PCM_16BIT`. **NUNCA** cambiar `EqualizerAudioProcessor.onConfigure` a `C.ENCODING_PCM_FLOAT` ni activar `DefaultAudioSink.Builder.setEnableFloatOutput(true)` (provoca `UnhandledAudioFormatException` en dispositivo).
- **Android 16 (`targetSdk = 36`) Hardware & Códecs (`AudioCapabilitiesDetector.kt`):**
  - **NO** llamar por reflexión a `BluetoothA2dp.getActiveDevice()` (bloqueado por `hiddenapi`). Emparejar `a2dp.connectedDevices` con `AudioDeviceInfo.address` y escuchar `CODEC_CONFIG_CHANGED`.
  - **NO** incluir el UUID AOSP `ec7178ec-e5e1-4432-a3f4-4657e6795210` (helper AAC) como Dolby Atmos; validar `CHANNEL_OUT_STEREO` en `Spatializer.canBeSpatialized`.
- **Desktop CSP estricta y Mocks (`audioEngine.js` / `audioEngineSchemas.js`):**
  - Mantener `z.config({ jitless: true })` en `audioEngineSchemas.js` (el renderer bloquea `Function()`/`eval()`).
  - Todo nodo Web Audio opcional (`createWaveShaper`, `createConvolver`, `createDynamicsCompressor`, `createChannelSplitter`, `createChannelMerger`, `createDelay`, `createBuffer`) debe usar *feature-detection* para no romper `fakeAudioContext()` en `test/audioEngine.test.js`.
  - Todos los defaults DSP nuevos deben ser planos/inactivos para preservar `wsolaProcessingCompatible()` en `src/audio/crossfade/wsolaCrossfade.js`.
- **Veyra Recap (Estacional / Oculto):** La vista editorial de 8 capítulos ya está implementada en Desktop y Android, pero permanece **oculta hasta el 2 de diciembre de 2027**. No reintroducir toggles de preview ni mencionarlo en changelogs públicos. `veyra-recap-design-preview.html` se conserva solo en local (ignorado en `.gitignore`) para iterar diseños.
- **Formato obligatorio de `MobileChangelog.kt`:** `UpdateDialogParserTest.kt` exige exactamente **4 secciones** (`Novedades`/`Added`: 6 ítems, `Cambios`/`Changed`: 3 ítems, `Correcciones`/`Fixed`: 2 ítems, `Mantenimiento`/`Maintenance`: 2 ítems). Verificar siempre `./gradlew testDebugUnitTest` tras editar el changelog.
- **Política actual de Releases y Web:** Por ahora **solo se publica la versión móvil Android** usando tags `vX.Y.Z-mobile` (que activan `mobile_only = true` en `.github/workflows/release.yml` y omiten Desktop). Al publicarse el APK, sincronizar `website/index.html`, `website/app.js` y `website/latest-android.json` con la versión y el SHA-256 oficial del release.
- **Keep-Alive 24h de Supabase:** `.github/workflows/supabase-keepalive.yml` corre diario (`0 12 * * *`) usando los secretos `SUPABASE_URL` y `SUPABASE_ANON_KEY`, además del ping cada 24h desde Android (`SupabaseSyncService.kt`) y Desktop (`src/services/supabaseClient.js`).

### Skills prioritarias de interfaz

- **`impeccable`:** se usa primero para cualquier trabajo de UI/UX (diseño, rediseño, auditoría, pulido, responsividad, accesibilidad o animación) en web, escritorio o móvil.
- **`design-taste-frontend`:** se usa además en sitios web y superficies de marketing/presentación. Complementa a Impeccable y respeta los estilos **AKASHI DEV** definidos aquí.
- **Móvil Android (`mobile/`):** aplicar además `compose-animations`, `compose-component-design`, `compose-performance`, `mobile-android-design` y `microinteractions`.

---

## 4. Mapa de Arquitectura

```text
src/                  Renderer Vue 3 — estado, UI y CSS plano
  main.js             Entry renderer. Registra Quasar + paleta de marca
  App.vue             Root -> createVeyraApp()
  app/core/           Composition root (createVeyraApp.js, navigationActions.js)
  app/appearance/     Temas, color de artwork, fondos animados y portadas
  app/browse/         Catálogo YT Music, Recap oficial, MusicBrainz/CoverArt/Fanart
  app/playback/       Playback, queue, Smart Crossfade, caché de canciones
  app/platform/       Connect (LAN), red, system media, updates
  app/social/         Last.fm, listening parties, compartir
  audio/crossfade/    Motor de crossfade (WSOLA, planificador, workers)
  audio/engine/       AudioEngine Web Audio, PEQ Pro, firImpulses.js, headphoneProfiles.js (32 modelos)
  components/         chrome/ views/ player/ settings/ dialogs/ controls/
  styles/             CSS planos (importados desde src/styles.css)
electron/             Proceso main: preload sandboxed, InnerTube, Playback (loudnessDb), Connect, SQLite
mobile/               Cliente Android nativo (Kotlin/Jetpack Compose + C++/JNI + Earmark + CustomFirWavLoader)
website/              Portal oficial de descargas (index.html, app.js, latest-android.json)
workers/              Cloudflare Workers: song-links, listening-party, support, etc.
shared/               Módulos compartidos: audioAnalysis, trackAnalysis, recapEngine, ipcChannels
supabase/             schema.sql de cuentas y sincronización en la nube
```

---

## 5. Toolchain, Comandos y Migración de Máquina

| Comando | Acción |
| --- | --- |
| `npm run dev` | Compila addons nativos + servidor Vite + Electron |
| `npm run build` | Compila módulos nativos + bundle de producción Vite |
| `npm test` | Suite de pruebas completa (`node:test`) |
| `npm run test:native` | Pruebas de audio, crossfade y colas |
| `npx vite build` | Verifica el bundle de producción del renderer |
| `mobile/android/gradlew -p mobile/android testDebugUnitTest assembleDebug` | Pruebas unitarias Android y compilación del APK debug |

### Notas para mover el proyecto a otra máquina

- **Estado en Git (`origin/main`):** Último release móvil publicado **`v1.0.5-mobile`** (`versionCode = 6`, `website/` sincronizado). Remoto actual: `https://github.com/DEV-AKASHI/VEYRA-MUSIC.git` (si `origin` aún apunta a `SCARLXRD-1/VEYRA-MUSIC.git`, puedes actualizarlo con `git remote set-url origin https://github.com/DEV-AKASHI/VEYRA-MUSIC.git`).
- **Requisitos del entorno:** Node.js 24/26, Rust (`cargo` + `cargo-ndk` con targets `aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`), JDK 17 y Android SDK + NDK `28.2.13676358` + CMake `3.22.1`.
- **Archivos locales fuera de Git a conservar al mover la carpeta:**
  - `.env` (claves locales si aplica).
  - `mobile/android/local.properties` (`sdk.dir` apuntando al Android SDK de la nueva máquina + `fanart.api.key` si se usa).
  - `mobile/android/keystore/` (si firmas releases localmente).
  - `veyra-recap-design-preview.html` (maqueta local de diseño de Recap, ignorada en `.gitignore`).
  - `.agents/` (skills y reglas locales de IA, ignoradas en `.gitignore`).

---

## 6. Áreas Activas de Evolución

- **Identidad Visual AKASHI DEV (Desktop & Mobile):** Refinamiento continuo de **Liquid Aurora**, **Cyberpunk** y **Aura Sync RGB**, manteniendo coherencia visual entre pantallas, modales, reproductor y widgets sin rescatar estilos heredados anteriores.
- **Audio de Alta Precisión:** Mejoras continuas en el **Motor Acústico Veyra Pro**, Smart Crossfade WSOLA y perfiles adaptativos por dispositivo de salida.
- **Metadatos, Arte e Idioma (`es-MX` / `en`):** Enriquecimiento automático con MusicBrainz, Cover Art Archive, Fanart.tv y LRCLIB, más cobertura bilingüe completa.
- **Persistencia & Cloud Sync:** Sincronización opcional con Supabase (`track_analysis` y biblioteca) y caché local.

---

## 7. Checklist de Verificación antes de Entregar

```bash
npm test                       # Verificar que todas las pruebas de Desktop pasen en verde
git status                     # Revisar que solo se hayan modificado los archivos previstos
```

*(Criterio clave: Toda mejora visual o funcional debe elevar la experiencia bajo el sello **AKASHI DEV** preservando la máxima fluidez, seguridad y estabilidad).*

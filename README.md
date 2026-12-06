<div align="center">
  <img src="public/veyra-logo.png" alt="Logotipo de Veyra Music" width="130" height="130">

  # Veyra Music

  ### Fork Personal de Orchard por AKASHI DEV
  *Diseño, identidad visual y experiencia de audio adaptados al gusto personal de AKASHI DEV*

  *Smart Crossfade • Best Mix Armónico • Motor Acústico Veyra Pro • Veyra Connect LAN • Cliente Android • Listening Parties*

  <p align="center">
    <a href="https://github.com/SCARLXRD-1/VEYRA-MUSIC/releases"><img src="https://img.shields.io/github/v/release/SCARLXRD-1/VEYRA-MUSIC?style=for-the-badge&color=1E6CEB&label=Versi%C3%B3n" alt="Última versión"></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/Licencia-AGPL--3.0--or--later-blue.svg?style=for-the-badge&color=0B0F19" alt="Licencia"></a>
    <a href="https://github.com/SCARLXRD-1/VEYRA-MUSIC"><img src="https://img.shields.io/badge/Plataformas-Windows%20%7C%20Linux%20%7C%20macOS%20%7C%20Android-informational?style=for-the-badge&color=38BDF8" alt="Plataformas"></a>
    <img src="https://img.shields.io/badge/Tests-653%20Aprobadas-2ea44f?style=for-the-badge" alt="Pruebas">
  </p>

  <p align="center">
    <a href="#-estilos-visuales-akashi-dev"><b>Estilos Liquid Aurora & Cyberpunk</b></a> •
    <a href="#-características-principales"><b>Características</b></a> •
    <a href="#-veyra-mobile-para-android"><b>App Móvil Android</b></a> •
    <a href="#-compilación-desde-el-código-fuente"><b>Compilación</b></a> •
    <a href="#-reconocimiento-open-source-y-fork"><b>Créditos y Licencia</b></a>
  </p>
</div>

---

## 📖 Visión General

> [!IMPORTANT]
> **Veyra Music** es un **fork independiente de [Orchard](https://github.com/SFG5453/Orchard)** (creado por **SFG5453**), mantenido bajo el sello de **AKASHI DEV** únicamente para consumo personal y sin afiliación con el proyecto original.
>
> Las modificaciones realizadas sobre el software original corresponden a **mejoras visuales, estéticas, controles de audio y diseño UI/UX adaptados al gusto personal de AKASHI DEV** (interfaces **Liquid Aurora**, **Cyberpunk** y **Aura Sync RGB**, **Motor Acústico Veyra Pro**, traducción completa al español y enriquecimiento automático de metadatos/portadas), preservando intacta la ingeniería base del proyecto original.

Combina una arquitectura en **Vue 3** y **Electron** con un motor de audio nativo en **Rust (Earmark)** y algoritmos de machine learning. Ofrece transiciones automáticas con *beat-matching* estilo DJ, procesamiento acústico de alta precisión, sincronización local mediante **Veyra Connect**, sesiones colaborativas entre pares (*Listening Parties*) y una aplicación nativa para Android en **Jetpack Compose**.

> [!NOTE]
> Veyra Music se conecta de forma segura a YouTube Music mediante solicitudes InnerTube respaldadas por sesión de navegador. Es un desarrollo independiente bajo el sello **AKASHI DEV** y no está afiliado ni respaldado por Google ni YouTube.

---

## 🎨 Estilos Visuales AKASHI DEV

Veyra Music refleja una identidad visual curada al estilo **AKASHI DEV**, con dos propuestas completas en móvil y una experiencia limpia de cristal y alto contraste en escritorio:

### ✨ 1. Liquid Aurora (Interfaz Principal)
*Cristal líquido translúcido, profundidad atmosférica y fluidez orgánica.*
* **Superficies Vítreas y Reflejos Especulares:** Paneles translúcidos con micro-reflejos superiores, desenfoque suave y color ambiental reactivo extraído de cada portada.
* **Malla Luminosa Aurora & Onda Viva:** Acentos violeta/azul eléctrico/sky flare acompañados de barra de progreso con onda sinusoidal animada en reproducción.
* **Reproductor Circular y Dock Unificado:** Controles fluidos con respuesta háptica elástica y acceso rápido al **Audio Deck**.

### ⚡ 2. Cyberpunk (Interfaz Secundaria)
*Estética técnica de alto contraste inspirada en consolas digitales y neo-brutalismo pulido.*
* **Geometría Firme y Bordes de Neón Limpios:** Esquinas cortadas (`6.dp`), marcos `2.dp` en cian eléctrico (`VeyraCyber.cyan`) y acentos `acidYellow`.
* **Telemetría y Badges Técnicos:** Indicadores tabulares en vivo (`[LIVE // DSP]`, `[YT MUSIC // RECAP]`, `[ÁLBUM]`) sobre fondo profundo `#070A12` con reflejo ambiental de la carátula.

### 🌈 3. Aura Sync RGB
* **Iluminación Perimetral Reactiva:** Borde RGB continuo alrededor de la pantalla que fluye y pulsa al ritmo de la música (configurable desde *Ajustes ➔ Apariencia*).

---

## ⚡ Características Principales

| **Smart AutoMix & Best Mix** | **Motor Acústico Veyra Pro** | **Metadatos, Letras y Arte HD** |
| :--- | :--- | :--- |
| Transiciones sincronizadas al compás con WSOLA en Rust y ordenación armónica por Camelot y BPM. | Procesamiento interno de 64 bits con *dithering* TPDF, EQ Orfanidis de 10 bandas, limitador *lookahead*, **BS2B Crossfeed**, **Espacial 3D** y perfiles (`Auto / Audífonos / Bocinas / Puro`). | Letras sincronizadas (**LRCLIB** + **am-lyrics** + YouTube), carátulas y años de álbum (**MusicBrainz + Cover Art Archive**), y retratos/logos/fondos HD (**Fanart.tv + TheAudioDB + Spotify Canvas**). |

| **Veyra Connect LAN** | **Recap Oficial & Radar** | **Integraciones Sociales** |
| :--- | :--- | :--- |
| Transferencia de reproducción y control remoto encriptado entre PC y Android en la misma red local. | Acceso directo al **Recap oficial de YouTube Music**, radar de estrenos de artistas seguidos y descargas sin conexión. | **Discord Rich Presence** con artwork animado y **scrobbling** preciso en **Last.fm** y **ListenBrainz** (Android). |

---

## 📱 Veyra Mobile para Android

La aplicación móvil nativa (`mobile/android`) traslada la experiencia completa a tu teléfono, tablet, plegable y Android TV:

* **Arquitectura:** Desarrollada en Kotlin con **Jetpack Compose** y librerías nativas en C++/Rust (**Earmark**) para análisis de audio local y DSP.
* **Cambio Instantáneo de Estilo:** Alterna entre **Liquid Aurora** y **Cyberpunk** y activa **Aura Sync RGB** desde *Ajustes*.
* **Audio Adaptativo por Salida:** Detecta automáticamente audífonos, bocinas Bluetooth, auto o altavoz interno para optimizar el perfil acústico y el *Spatializer* de Android 13+.
* **Idioma Español Integrado:** Traducción completa al español (`es-MX`) e inglés (`en`).

---

## 📥 Descargas y Plataformas

| Plataforma | Formatos de Paquete | Arquitecturas |
| :--- | :--- | :--- |
| **Linux** | Debian (`.deb`), RPM (`.rpm`), Flatpak (`.flatpak`), Arch Linux (`.pkg.tar.zst`), AppImage / portable | x64, arm64 |
| **Windows** | Instalador NSIS (`.exe`), archivo portable (`.zip`) | x64, arm64 |
| **macOS** | Paquetes / archivos de aplicación (`.zip`) | Apple Silicon (arm64), Intel (x64) |
| **Android** | Paquete APK compilado (`.apk`) | arm64-v8a, x86_64 |

Accede a la sección de [Releases de GitHub](https://github.com/SCARLXRD-1/VEYRA-MUSIC/releases) para descargar las versiones publicadas.

---

## 🛠️ Compilación desde el Código Fuente

### Requisitos del Sistema
* **Node.js:** Versión v22.x o v24.x LTS y **npm**
* **Rust:** Toolchain estable (`rustc` y `cargo`)
* **Compilador C/C++:** `gcc` / `clang` y herramientas de desarrollo para addons nativos
* **Android SDK & NDK** *(si compilas el APK móvil)*: NDK 28+ y CMake 3.22+

### Instalación, Pruebas y Compilación
```bash
# 1. Instalar dependencias y compilar addons nativos
npm ci
npm run build:native

# 2. Desarrollo o build de producción (Escritorio)
npm run dev
npm run build

# 3. Suite de pruebas de Escritorio (653 pruebas)
npm test

# 4. Compilar y probar Android
cd mobile/android
./gradlew testDebugUnitTest assembleDebug
```

---

## 📁 Arquitectura del Repositorio

```text
VEYRA-MUSIC/
├── src/                         Renderer Vue 3 y Quasar (Vistas, Apariencia, Audio, Ajustes)
├── electron/                    Proceso principal de Electron (Preload, InnerTube, Bridge, Connect)
├── native-audio-rust/           Motor acústico y planificador en Rust (DSP, Earmark, N-API)
├── mobile/android/              Cliente nativo Android (Kotlin + Jetpack Compose + JNI)
├── veyra-packages/              Empaquetador multiplataforma para Linux y Windows
├── workers/                     Cloudflare Workers (Listening Parties, Song Links, Support)
└── test/                        Suite de pruebas automatizadas (node:test)
```

---

## 🤝 Reconocimiento Open Source y Fork

* **Naturaleza del Proyecto:** Veyra Music es un **fork independiente de [Orchard](https://github.com/SFG5453/Orchard)**, software de código abierto desarrollado originalmente por [SFG5453](https://github.com/SFG5453).
* **Propósito y Alcance:** Mantenido para **consumo y uso personal por AKASHI DEV**, sin afiliación oficial con el proyecto original. Las modificaciones reflejan las preferencias visuales, de audio y de experiencia de usuario de **AKASHI DEV**.
* **Reconocimiento al Creador Original:** Todo el mérito de la arquitectura base, motor de audio y capacidades centrales corresponde a SFG5453: 👉 **[github.com/SFG5453/Orchard](https://github.com/SFG5453/Orchard)**.
* **Licencia:** Distribuido bajo **GNU Affero General Public License v3.0 or later** ([AGPL-3.0-or-later](LICENSE)). Consulta también [LICENSE-NOTICE.txt](LICENSE-NOTICE.txt).
* **Metadatos, Arte y Modelos:** Detección de BPM cortesía de [GetSongBPM](https://getsongbpm.com); modelos de compás basados en [Beat This!](https://github.com/CPJKU/beat_this); metadatos y arte por **MusicBrainz**, **Cover Art Archive**, **Fanart.tv**, **TheAudioDB** y letras por **LRCLIB**.

---

<div align="center">
  <sub>Desarrollado bajo el sello de <b>AKASHI DEV</b> • Veyra Music</sub>
</div>

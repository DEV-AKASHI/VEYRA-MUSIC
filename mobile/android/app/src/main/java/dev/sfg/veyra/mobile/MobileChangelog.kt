/*
 * Copyright (C) 2026 AKASHI DEV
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
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR
 * A PARTICULAR PURPOSE. See the GNU Affero General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with Veyra Music. If not, see <https://www.gnu.org/licenses/>.
 */

package dev.sfg.veyra.mobile

import dev.sfg.veyra.connect.BuildConfig
import dev.sfg.veyra.mobile.i18n.AppLocale

/** Changelog incluido y notas de la versión actual de Veyra Music Mobile (Español / Inglés). */
object MobileChangelog {
    const val CURRENT_VERSION = BuildConfig.VERSION_NAME
    const val CURRENT_CODENAME = BuildConfig.CODENAME

    val RELEASE_NOTES_ES =
        """
        ### Novedades (Exclusivo Android Móvil)
        - **Ecualizador Paramétrico Completo (PEQ Pro)**: Alterna entre el modo Gráfico de 10 bandas y control paramétrico total por banda (`Peaking`, `Low Shelf`, `High Shelf`, frecuencia de `20 Hz` a `20 kHz`, ganancia y factor `Q`).
        - **Perfiles AutoEQ Harman + Firma Oficial (32 modelos)**: Catálogo ampliado (QCY, Sony, Apple, Samsung, Nothing/CMF, Sennheiser, Bose, JBL, Soundcore, Audio-Technica, Beyerdynamic, Moondrop, Truthear, KZ y más) con aplicación automática al conectar audífonos o selección manual.
        - **Convolver FIR + Importador `.wav` / `.irs`**: 5 perfiles acústicos de estudio integrados más soporte para importar impulsos propios (PCM 16/24/32-bit y Float hasta 512 taps).
        - **ReplayGain (`-14 LUFS` sin compresión)**: Nivela el volumen entre canciones con ganancia estática EBU R128 sin aplastar el rango dinámico.
        - **Modo Nocturno (DRC Inteligente)**: Eleva pasajes suaves y controla picos fuertes sin levantar el ruido de fondo.
        - **Crossfeed Pro Personalizable**: Elige entre `BS2B`, `Chu Moy`, `Jan Meier` o modo `Custom` (`500–900 Hz` y nivel de mezcla).

        ### Mejoras
        - **Motor Acústico Veyra Pro**: *Tube Warmth* 2x sobremuestreado con filtro DC, *Claridad Dinámica* de transientes, *Excitador Armónico Sub-Bass*, Balance L/R y Modo Mono limpio.
        - **Detección real de hardware y Ruta de Señal**: Identificación precisa de códecs Bluetooth/USB, formato real de fuente y eliminación de falsos positivos de Dolby Atmos en equipos sin ese hardware.
        - **Respaldo completo y estabilidad en la nube**: Todos los nuevos parámetros DSP se incluyen al exportar/importar ajustes.

        ### Nota
        - Esta actualización aplica por ahora únicamente a la versión móvil (Android); escritorio y otras plataformas recibirán su actualización más adelante.
        """
            .trimIndent()

    val RELEASE_NOTES_EN =
        """
        ### Added (Android Mobile Exclusive)
        - **Full Parametric Equalizer (PEQ Pro)**: Switch between 10-band Graphic EQ and full per-band parametric control (`Peaking`, `Low Shelf`, `High Shelf`, `20 Hz`–`20 kHz` frequency, gain, and `Q` factor).
        - **AutoEQ Harman + Official Signature Profiles (32 models)**: Expanded catalog (QCY, Sony, Apple, Samsung, Nothing/CMF, Sennheiser, Bose, JBL, Soundcore, Audio-Technica, Beyerdynamic, Moondrop, Truthear, KZ, and more) with automatic detection on connect or manual selection.
        - **FIR Convolver + `.wav` / `.irs` Importer**: 5 built-in studio impulse profiles plus custom impulse import (16/24/32-bit PCM and Float up to 512 taps).
        - **ReplayGain (`-14 LUFS` Static Leveling)**: Matches track loudness using EBU R128 static gain without dynamic range compression.
        - **Night Mode (Smart DRC)**: Lifts quiet passages and gently tames loud peaks without boosting the noise floor.
        - **Customizable Crossfeed Pro**: Choose between `BS2B`, `Chu Moy`, `Jan Meier`, or `Custom` (`500–900 Hz` cutoff and feed level).

        ### Improved
        - **Veyra Pro Acoustic Engine**: 2x oversampled *Tube Warmth* with DC blocker, *Dynamic Clarity* transient enhancer, *Sub-Bass Harmonic Exciter*, L/R Balance, and clean Mono Fold.
        - **Accurate Hardware & Signal Path Detection**: Real Bluetooth/USB codec reporting, decoded source format readout, and elimination of false Dolby Atmos detection on unsupported devices.
        - **Full Backup & Cloud Stability**: All new DSP settings are included in JSON backup export/import.

        ### Note
        - This release currently targets Android mobile only; desktop and other platforms will follow in a later release.
        """
            .trimIndent()

    /** Retorna las notas de versión según el idioma seleccionado por el usuario. */
    fun getReleaseNotes(isSpanish: Boolean): String =
        if (isSpanish) RELEASE_NOTES_ES else RELEASE_NOTES_EN

    val CURRENT_RELEASE_NOTES: String
        get() = getReleaseNotes(AppLocale.isSpanish())
}

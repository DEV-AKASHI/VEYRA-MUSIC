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
        ### Novedades
        - **Recuperación inteligente de reproducción y salto automático**: Reintentos con *backoff* exponencial y avance automático acotado al siguiente tema cuando una pista es irrecuperable, evitando que la cola se detenga en seco.
        - **Protección anti-cierre en segundo plano**: Manejo seguro de `onRenderProcessGone()` en los motores internos de firma y PO Token para que Android no cierre la app al reproducir con la pantalla apagada.
        - **Reanudación automática al volver la conexión**: Si la música se detiene por una caída momentánea de Wi-Fi o datos móviles, el servicio retoma la reproducción automáticamente en cuanto regresa la red.
        - **Autoplay continuo en segundo plano**: Respaldo de Autoplay directo en el servicio de reproducción y reintento en la última pista para que la música siga sonando aunque el sistema cierre la interfaz.
        - **Aislamiento de errores de precarga**: Si la siguiente canción falla al resolverse durante la precarga, el error queda aislado y nunca interrumpe la canción que estás escuchando.
        - **Caché anti-corrupción y resolución *single-flight***: Invalidación automática de fragmentos parciales al rotar de cliente tras un error, bloqueo *single-flight* por pista y respeto de la expiración real (`?expire=`) de cada stream.

        ### Cambios
        - **Crossfade y relevo de decks más confiables**: Validación de `STATE_READY` antes de completar el relevo, preservación de atributos de audio espacial y salida limpia si falla la pista entrante sin quedar pausado al final.
        - **Rotación de clientes ante cortes de transporte**: Ante cortes TCP o EOF inesperados de la CDN, el resolvedor marca el cliente fallido y rota automáticamente a un perfil alternativo válido.
        - **Continuidad ante comandos externos y Recents**: Mejor comportamiento al deslizar la app desde Recents durante una recuperación o recarga de Autoplay, y manejo más seguro de botones multimedia Bluetooth.

        ### Correcciones
        - **Cortes abruptos y pausas sin pasar a la siguiente canción**: Corregidos los escenarios donde ExoPlayer quedaba detenido en `STATE_IDLE`, el crossfade pausaba en EOF o un comando Bluetooth `MEDIA_STOP` cancelaba la sesión activa.
        - **Presupuesto de reintentos y recarga de Autoplay**: Limpieza automática de reintentos al estabilizarse la reproducción y reactivación inmediata de Media3 cuando llegan nuevas pistas de Autoplay tras finalizar la última canción.

        ### Mantenimiento
        - **Guardado atómico del índice de descargas**: Escritura segura con `Files.move(..., REPLACE_EXISTING)` para proteger la integridad de `downloads.json`.
        - **Estabilidad general del servicio de reproducción**: Limpieza de temporizadores pendientes, validación de errores previos al relevo entre reproductores y verificación integral con pruebas unitarias.
        """
            .trimIndent()

    val RELEASE_NOTES_EN =
        """
        ### Added
        - **Smart Playback Recovery & Auto-Skip**: Exponential backoff retries and bounded automatic advance to the next track when a stream is unrecoverable, preventing the queue from halting silently.
        - **Background Process Crash Protection**: Safe `onRenderProcessGone()` handling in the internal signature and PO Token WebViews so Android does not kill the app process during screen-off playback.
        - **Automatic Resume on Network Return**: If playback stalls due to a brief Wi-Fi or cellular drop, the playback service automatically resumes once connectivity returns.
        - **Background Autoplay Continuity**: Service-level Autoplay fallback and last-track retry ensure music keeps playing even if Android destroys the UI activity in the background.
        - **Preload Error Isolation**: Failures while preloading the upcoming track are isolated so they never interrupt or kill the currently playing song.
        - **Corruption-Free Cache & Single-Flight Resolution**: Automatic partial-cache eviction on client rotation, per-track single-flight locking, and real CDN `?expire=` enforcement.

        ### Changed
        - **More Reliable Crossfade Handoffs**: Verifies `STATE_READY` before switching decks, preserves spatial audio attributes across handoffs, and cleanly exits if the incoming track fails instead of pausing at EOF.
        - **Transport-Error Client Rotation**: Unexpected mid-stream CDN drops or EOF errors now blacklist the failing client and rotate cleanly to an attested fallback profile.
        - **Resilient Recents & Bluetooth Handling**: Preserves active recovery/Autoplay sessions when swiped from Recents and handles transient Bluetooth media stop events safely.

        ### Fixed
        - **Abrupt Cutoffs & Stuck Queue Progression**: Resolved edge cases where ExoPlayer stayed stranded in `STATE_IDLE`, crossfade paused at EOF, or Bluetooth `MEDIA_STOP` unloaded active playback.
        - **Retry Budget & Late Autoplay Resume**: Resets retry counters once playback stabilizes and immediately resumes Media3 when late Autoplay tracks arrive after `STATE_ENDED`.

        ### Maintenance
        - **Atomic Download Index Writes**: Switched to `Files.move(..., REPLACE_EXISTING)` to safeguard `downloads.json` integrity across updates.
        - **Playback Service Hardening**: Proper pending-retry cleanup, pre-handoff error detection, and full unit-test verification.
        """
            .trimIndent()

    /** Retorna las notas de versión según el idioma seleccionado por el usuario. */
    fun getReleaseNotes(isSpanish: Boolean): String =
        if (isSpanish) RELEASE_NOTES_ES else RELEASE_NOTES_EN

    val CURRENT_RELEASE_NOTES: String
        get() = getReleaseNotes(AppLocale.isSpanish())
}

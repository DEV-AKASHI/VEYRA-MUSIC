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

import { lookupArtistMbid, lookupFanartArtistImages } from './musicBrainzMedia.js';

export async function fetchArtistArtFromAudioDB(ctx, artistName) {
  if (!artistName) return;

  try {
    const fanartKey = String(ctx.fanartApiKey?.value || import.meta.env?.VITE_FANART_API_KEY || '').trim();
    const audioDbPromise = (async () => {
      const url = `https://www.theaudiodb.com/api/v1/json/2/search.php?s=${encodeURIComponent(artistName)}`;
      const response = await fetch(url);
      if (!response.ok) return null;
      const data = await response.json().catch(() => null);
      return data?.artists?.[0] || null;
    })();

    const fanartPromise = fanartKey
      ? lookupArtistMbid(artistName).then((mb) => (mb?.mbid ? lookupFanartArtistImages(mb.mbid, fanartKey) : null))
      : Promise.resolve(null);

    const [artist, fanart] = await Promise.all([audioDbPromise, fanartPromise]);
    const audioDbWide = artist?.strArtistFanart || artist?.strArtistFanart2 || artist?.strArtistFanart3 || artist?.strArtistBanner || '';
    const audioDbPortrait = artist?.strArtistThumb || artist?.strArtistCutout || '';

    const heroArtwork = fanart?.wideUrl || audioDbWide;
    const profileArtwork = fanart?.portraitUrl || audioDbPortrait || heroArtwork;

    if (!profileArtwork && !heroArtwork) return;
    if (ctx.browseDetail.value && ctx.browseDetail.value.title === artistName) {
      ctx.browseDetail.value = {
        ...ctx.browseDetail.value,
        customProfileArtwork: ctx.browseDetail.value.customProfileArtwork || profileArtwork,
        customHeroArtwork: ctx.browseDetail.value.customHeroArtwork || heroArtwork
      };
    }
  } catch (error) {
    console.warn(`Failed to fetch high-res artwork for ${artistName}:`, error);
  }
}

/*
 * Copyright (C) 2026 SFG545 / AKASHI DEV
 *
 * This file is part of Veyra Music.
 */

function loadImageBitmap(url) {
  if (!url || typeof Image === 'undefined') return Promise.resolve(null);
  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => resolve(img);
    img.onerror = () => resolve(null);
    img.src = url;
  });
}

function drawRoundedRect(ctx, x, y, w, h, r) {
  const radius = Math.min(r, w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + radius, y);
  ctx.arcTo(x + w, y, x + w, y + h, radius);
  ctx.arcTo(x + w, y + h, x, y + h, radius);
  ctx.arcTo(x, y + h, x, y, radius);
  ctx.arcTo(x, y, x + w, y, radius);
  ctx.closePath();
}

function wrapText(ctx, text, x, y, maxWidth, lineHeight, maxLines = 3) {
  const words = String(text || '').split(/\s+/).filter(Boolean);
  let line = '';
  let curY = y;
  let lines = 0;
  for (let i = 0; i < words.length; i++) {
    const candidate = line ? `${line} ${words[i]}` : words[i];
    if (ctx.measureText(candidate).width > maxWidth && line) {
      lines += 1;
      if (lines >= maxLines) {
        ctx.fillText(`${line.slice(0, Math.max(1, line.length - 1))}…`, x, curY);
        return curY + lineHeight;
      }
      ctx.fillText(line, x, curY);
      line = words[i];
      curY += lineHeight;
    } else {
      line = candidate;
    }
  }
  if (line) {
    ctx.fillText(line, x, curY);
    curY += lineHeight;
  }
  return curY;
}

function drawClippedCover(ctx, cover, x, y, size, radius, borderColor, borderWidth = 2) {
  if (!cover) return;
  ctx.save();
  drawRoundedRect(ctx, x, y, size, size, radius);
  ctx.clip();
  ctx.drawImage(cover, x, y, size, size);
  ctx.restore();
  ctx.lineWidth = borderWidth;
  ctx.strokeStyle = borderColor;
  drawRoundedRect(ctx, x, y, size, size, radius);
  ctx.stroke();
}

export async function renderRecapStoryBlob(slide, { cyberpunk = false, periodLabel = '', edition = null } = {}) {
  const width = 1080;
  const height = 1920;
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext('2d');

  const accentPrimary = edition?.accentPrimary || '#7C3AED';
  const accentSecondary = edition?.accentSecondary || '#38BDF8';
  const cyberAccent = edition?.cyberAccent || '#00F0FF';
  const cyberHighlight = edition?.cyberHighlight || '#E9FF32';

  if (cyberpunk) {
    ctx.fillStyle = '#070A12';
    ctx.fillRect(0, 0, width, height);
    const glow = ctx.createRadialGradient(220, 300, 40, 220, 300, 820);
    glow.addColorStop(0, 'rgba(0, 240, 255, 0.24)');
    glow.addColorStop(1, 'rgba(7, 10, 18, 0)');
    ctx.fillStyle = glow;
    ctx.fillRect(0, 0, width, height);
  } else {
    const bg = ctx.createLinearGradient(0, 0, width, height);
    bg.addColorStop(0, '#070A14');
    bg.addColorStop(0.5, edition?.surfaceTint || '#111630');
    bg.addColorStop(1, '#060911');
    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, width, height);

    const auroraA = ctx.createRadialGradient(200, 320, 40, 200, 320, 700);
    auroraA.addColorStop(0, `${accentPrimary}66`);
    auroraA.addColorStop(1, 'rgba(124, 58, 237, 0)');
    ctx.fillStyle = auroraA;
    ctx.fillRect(0, 0, width, height);

    const auroraB = ctx.createRadialGradient(880, 1480, 40, 880, 1480, 680);
    auroraB.addColorStop(0, `${accentSecondary}55`);
    auroraB.addColorStop(1, 'rgba(56, 189, 248, 0)');
    ctx.fillStyle = auroraB;
    ctx.fillRect(0, 0, width, height);
  }

  // Header brand badge (clean product brand only)
  ctx.fillStyle = cyberpunk ? cyberAccent : '#CBD5E1';
  ctx.font = '700 30px Inter, system-ui, sans-serif';
  ctx.fillText(`VEYRA RECAP  •  ${String(periodLabel || edition?.year || '').toUpperCase()}`, 88, 128);

  const cardX = 72;
  const cardY = 200;
  const cardW = width - 144;
  const cardH = 1480;
  drawRoundedRect(ctx, cardX, cardY, cardW, cardH, cyberpunk ? 18 : 42);
  ctx.fillStyle = cyberpunk ? '#0E1526' : 'rgba(255, 255, 255, 0.08)';
  ctx.fill();
  ctx.lineWidth = cyberpunk ? 5 : 2;
  ctx.strokeStyle = cyberpunk ? cyberAccent : 'rgba(255, 255, 255, 0.22)';
  ctx.stroke();

  let cursorY = 300;
  const coverPrimary = slide.artworkUrl ? await loadImageBitmap(slide.artworkUrl) : null;
  const coverSecondary = slide.secondaryArtworkUrl ? await loadImageBitmap(slide.secondaryArtworkUrl) : null;

  if (coverPrimary && coverSecondary) {
    // Dual showcase (song + artist portrait) on final poster
    const size = 340;
    const gap = 36;
    const startX = (width - (size * 2 + gap)) / 2;
    drawClippedCover(
      ctx,
      coverPrimary,
      startX,
      270,
      size,
      cyberpunk ? 12 : 30,
      cyberpunk ? cyberHighlight : 'rgba(255, 255, 255, 0.28)',
      cyberpunk ? 4 : 2
    );
    drawClippedCover(
      ctx,
      coverSecondary,
      startX + size + gap,
      270,
      size,
      size / 2,
      cyberpunk ? cyberAccent : accentSecondary,
      cyberpunk ? 4 : 3
    );
    cursorY = 270 + size + 96;
  } else if (coverPrimary) {
    const size = 480;
    const imgX = (width - size) / 2;
    const imgY = 270;
    const radius = slide.roundArtwork ? size / 2 : (cyberpunk ? 12 : 34);
    drawClippedCover(
      ctx,
      coverPrimary,
      imgX,
      imgY,
      size,
      radius,
      cyberpunk ? cyberHighlight : 'rgba(255, 255, 255, 0.26)',
      cyberpunk ? 4 : 2
    );
    cursorY = imgY + size + 96;
  }

  // Headline
  ctx.fillStyle = '#FFFFFF';
  ctx.font = '800 62px Inter, system-ui, sans-serif';
  cursorY = wrapText(ctx, slide.headline || '', 136, cursorY, cardW - 128, 74, 2);

  if (slide.highlight) {
    cursorY += 16;
    ctx.fillStyle = cyberpunk ? cyberHighlight : accentSecondary;
    ctx.font = '800 84px Inter, system-ui, sans-serif';
    cursorY = wrapText(ctx, slide.highlight, 136, cursorY, cardW - 128, 94, 2);
  }

  // Genre bars
  if (Array.isArray(slide.genres) && slide.genres.length) {
    cursorY += 36;
    for (const g of slide.genres.slice(0, 5)) {
      ctx.fillStyle = '#FFFFFF';
      ctx.font = '700 36px Inter, system-ui, sans-serif';
      ctx.fillText(g.name, 136, cursorY);
      ctx.fillStyle = cyberpunk ? cyberHighlight : accentSecondary;
      ctx.font = '700 34px monospace';
      ctx.fillText(`${g.percent}%`, cardW - 40, cursorY);

      const barY = cursorY + 20;
      const barW = cardW - 128;
      drawRoundedRect(ctx, 136, barY, barW, 18, 9);
      ctx.fillStyle = 'rgba(255, 255, 255, 0.14)';
      ctx.fill();

      const fillW = Math.max(24, Math.round((barW * Math.min(100, g.percent)) / 100));
      drawRoundedRect(ctx, 136, barY, fillW, 18, 9);
      ctx.fillStyle = cyberpunk ? cyberAccent : accentPrimary;
      ctx.fill();
      cursorY += 106;
    }
  } else if (Array.isArray(slide.rows) && slide.rows.length) {
    cursorY += 28;
    const thumbs = await Promise.all(slide.rows.slice(0, 5).map((r) => loadImageBitmap(r.artworkUrl)));
    slide.rows.slice(0, 5).forEach((row, idx) => {
      const rowY = cursorY + idx * 124;
      ctx.fillStyle = cyberpunk ? cyberAccent : '#A78BFA';
      ctx.font = '800 34px monospace';
      ctx.fillText(`0${idx + 1}`, 136, rowY + 46);

      const thumb = thumbs[idx];
      if (thumb) {
        drawClippedCover(
          ctx,
          thumb,
          208,
          rowY - 8,
          84,
          row.round ? 42 : 14,
          'rgba(255, 255, 255, 0.24)',
          1.5
        );
      }

      const textX = thumb ? 316 : 214;
      ctx.fillStyle = '#FFFFFF';
      ctx.font = '700 36px Inter, system-ui, sans-serif';
      wrapText(ctx, row.primary, textX, rowY + 30, cardW - (textX - cardX) - 48, 42, 1);

      if (row.secondary) {
        ctx.fillStyle = '#94A3B8';
        ctx.font = '500 28px Inter, system-ui, sans-serif';
        wrapText(ctx, row.secondary, textX, rowY + 68, cardW - (textX - cardX) - 48, 34, 1);
      }
    });
  } else if (Array.isArray(slide.posterStats) && slide.posterStats.length) {
    cursorY += 36;
    slide.posterStats.slice(0, 4).forEach((stat, idx) => {
      const boxY = cursorY + idx * 138;
      drawRoundedRect(ctx, 136, boxY, cardW - 128, 114, cyberpunk ? 12 : 22);
      ctx.fillStyle = 'rgba(255, 255, 255, 0.06)';
      ctx.fill();
      ctx.fillStyle = '#94A3B8';
      ctx.font = '700 26px Inter, system-ui, sans-serif';
      ctx.fillText(String(stat.label || '').toUpperCase(), 168, boxY + 42);
      ctx.fillStyle = '#FFFFFF';
      ctx.font = '800 40px Inter, system-ui, sans-serif';
      wrapText(ctx, stat.value, 168, boxY + 90, cardW - 196, 44, 1);
    });
  } else if (slide.detail) {
    cursorY += 18;
    ctx.fillStyle = '#E2E8F0';
    ctx.font = '500 38px Inter, system-ui, sans-serif';
    wrapText(ctx, slide.detail, 136, cursorY, cardW - 128, 54, 6);
  }

  // Footer signature (product-only branding)
  ctx.fillStyle = cyberpunk ? cyberAccent : '#CBD5E1';
  ctx.font = '700 30px monospace';
  ctx.fillText(`VEYRA MUSIC  ·  ${String(periodLabel || edition?.year || '2027')}`, 88, height - 110);

  return new Promise((resolve) => canvas.toBlob(resolve, 'image/png'));
}

export async function downloadRecapCardPng(slide, options = {}) {
  const blob = await renderRecapStoryBlob(slide, options);
  if (!blob) return false;
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `veyra-recap-${slide.id || 'story'}.png`;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
  return true;
}

export async function copyRecapCardToClipboard(slide, options = {}) {
  const blob = await renderRecapStoryBlob(slide, options);
  if (!blob || !navigator.clipboard?.write || typeof ClipboardItem === 'undefined') return false;
  await navigator.clipboard.write([new ClipboardItem({ 'image/png': blob })]);
  return true;
}

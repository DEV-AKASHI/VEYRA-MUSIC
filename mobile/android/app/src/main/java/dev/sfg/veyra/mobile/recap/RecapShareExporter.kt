/*
 * Copyright (C) 2026 SFG545 / AKASHI DEV
 *
 * This file is part of Veyra Music.
 */

package dev.sfg.veyra.mobile.recap

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL

data class RecapStoryRow(
    val primary: String,
    val secondary: String = "",
    val artworkUrl: String = "",
    val round: Boolean = false,
    val fraction: Float = 0f,
)

data class RecapStorySlideData(
    val id: String,
    val chapterLabel: String = "",
    val headline: String,
    val highlight: String,
    val detail: String = "",
    val artworkUrl: String = "",
    val secondaryArtworkUrl: String = "",
    val roundArtwork: Boolean = false,
    val showEqualizer: Boolean = false,
    val targetCount: Int = 0,
    val archetype: RecapArchetype = RecapArchetype.AUDIOPHILE,
    val ribbonStats: List<Pair<String, String>> = emptyList(),
    val dnaCells: List<Pair<String, String>> = emptyList(),
    val rows: List<RecapStoryRow> = emptyList(),
    val genres: List<RecapGenreStat> = emptyList(),
    val posterStats: List<Pair<String, String>> = emptyList(),
    val previewTrackId: String = "",
)

/** Genera tarjetas PNG 9:16 (1080x1920) para WhatsApp, Stories y galería. */
object RecapShareExporter {

    suspend fun renderStoryPngFile(
        context: Context,
        slide: RecapStorySlideData,
        periodLabel: String,
        cyberpunk: Boolean,
        edition: RecapEdition = getRecapEdition(),
    ): File = withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val accentPrimary = edition.accentPrimaryHex.toInt()
        val accentSecondary = edition.accentSecondaryHex.toInt()
        val cyberAccent = edition.cyberAccentHex.toInt()
        val cyberHighlight = edition.cyberHighlightHex.toInt()

        drawBackground(canvas, width, height, cyberpunk, edition)

        val primaryArt = slide.artworkUrl.takeIf { it.isNotBlank() }?.let(::fetchBitmap)
        val secondaryArt = slide.secondaryArtworkUrl.takeIf { it.isNotBlank() }?.let(::fetchBitmap)

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (cyberpunk) cyberAccent else Color.parseColor("#CBD5E1")
            textSize = 30f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("VEYRA RECAP  •  ${periodLabel.uppercase()}", 84f, 124f, labelPaint)

        val cardRect = RectF(68f, 188f, width - 68f, height - 210f)
        val cardRadius = if (cyberpunk) 18f else 44f
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (cyberpunk) Color.parseColor("#0E1526") else Color.argb(26, 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, fillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (cyberpunk) 5f else 2f
            color = if (cyberpunk) cyberAccent else Color.argb(56, 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, borderPaint)

        var yCursor = 270f
        if (primaryArt != null && secondaryArt != null) {
            val coverSize = 330f
            val gap = 36f
            val startX = (width - (coverSize * 2f + gap)) / 2f
            val dstA = RectF(startX, yCursor, startX + coverSize, yCursor + coverSize)
            val dstB = RectF(startX + coverSize + gap, yCursor, startX + coverSize * 2f + gap, yCursor + coverSize)
            drawFramedBitmap(canvas, primaryArt, dstA, if (cyberpunk) 12f else 30f, if (cyberpunk) cyberHighlight else Color.argb(72, 255, 255, 255), cyberpunk)
            drawFramedBitmap(canvas, secondaryArt, dstB, coverSize / 2f, if (cyberpunk) cyberAccent else accentSecondary, cyberpunk)
            primaryArt.recycle()
            secondaryArt.recycle()
            yCursor += coverSize + 72f
        } else if (primaryArt != null) {
            val coverSize = 480f
            val left = (width - coverSize) / 2f
            val dst = RectF(left, yCursor, left + coverSize, yCursor + coverSize)
            val rad = if (slide.roundArtwork) coverSize / 2f else if (cyberpunk) 12f else 36f
            drawFramedBitmap(canvas, primaryArt, dst, rad, if (cyberpunk) cyberHighlight else Color.argb(70, 255, 255, 255), cyberpunk)
            primaryArt.recycle()
            secondaryArt?.recycle()
            yCursor += coverSize + 72f
        } else {
            secondaryArt?.recycle()
        }

        val textWidth = (width - 256)
        val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 60f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        yCursor = drawMultiline(canvas, slide.headline, headPaint, 128f, yCursor, textWidth) + 18f

        if (slide.highlight.isNotBlank()) {
            val hiPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (cyberpunk) cyberHighlight else accentSecondary
                textSize = 78f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            yCursor = drawMultiline(canvas, slide.highlight, hiPaint, 128f, yCursor, textWidth) + 22f
        }

        when {
            slide.genres.isNotEmpty() -> {
                val labelP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 34f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val pctP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (cyberpunk) cyberHighlight else accentSecondary
                    textSize = 32f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                }
                val barBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, 255, 255, 255) }
                val barFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (cyberpunk) cyberAccent else accentPrimary }
                slide.genres.take(5).forEach { g ->
                    canvas.drawText(g.name, 128f, yCursor + 34f, labelP)
                    canvas.drawText("${g.percent}%", width - 220f, yCursor + 34f, pctP)
                    val track = RectF(128f, yCursor + 52f, width - 128f, yCursor + 70f)
                    canvas.drawRoundRect(track, 9f, 9f, barBg)
                    val frac = (g.percent.coerceIn(1, 100) / 100f)
                    val fillRight = 128f + ((width - 256f) * frac).coerceAtLeast(24f)
                    canvas.drawRoundRect(RectF(128f, yCursor + 52f, fillRight, yCursor + 70f), 9f, 9f, barFill)
                    yCursor += 110f
                }
            }

            slide.rows.isNotEmpty() -> {
                val rankPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (cyberpunk) cyberAccent else accentSecondary
                    textSize = 32f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                }
                val rowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 34f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#94A3B8")
                    textSize = 26f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
                slide.rows.take(5).forEachIndexed { idx, row ->
                    val thumb = row.artworkUrl.takeIf { it.isNotBlank() }?.let(::fetchBitmap)
                    canvas.drawText("0${idx + 1}", 128f, yCursor + 48f, rankPaint)
                    if (thumb != null) {
                        val tRect = RectF(196f, yCursor, 280f, yCursor + 84f)
                        drawRoundedBitmap(canvas, thumb, tRect, if (row.round) 42f else 14f)
                        thumb.recycle()
                    }
                    val textX = if (thumb != null) 304f else 206f
                    val availW = (width - textX - 110f).toInt()
                    val endTitle = drawMultiline(canvas, row.primary, rowPaint, textX, yCursor + 6f, availW)
                    if (row.secondary.isNotBlank()) {
                        drawMultiline(canvas, row.secondary, subPaint, textX, endTitle + 2f, availW)
                    }
                    yCursor += 116f
                }
            }

            slide.posterStats.isNotEmpty() -> {
                val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(18, 255, 255, 255) }
                val capPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (cyberpunk) cyberAccent else accentSecondary
                    textSize = 24f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                }
                val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 36f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                slide.posterStats.take(4).forEach { (label, value) ->
                    val r = RectF(128f, yCursor, width - 128f, yCursor + 112f)
                    canvas.drawRoundRect(r, if (cyberpunk) 10f else 22f, if (cyberpunk) 10f else 22f, boxFill)
                    canvas.drawText(label.uppercase(), 158f, yCursor + 40f, capPaint)
                    drawMultiline(canvas, value, valPaint, 158f, yCursor + 52f, width - 316)
                    yCursor += 132f
                }
            }

            slide.detail.isNotBlank() -> {
                val detailPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#E2E8F0")
                    textSize = 38f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
                drawMultiline(canvas, slide.detail, detailPaint, 128f, yCursor, textWidth)
            }
        }

        // Clean product-only brand signature
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (cyberpunk) cyberAccent else Color.parseColor("#CBD5E1")
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("VEYRA MUSIC  ·  $periodLabel", 84f, height - 104f, footerPaint)

        val outFile = File(context.cacheDir, "veyra_recap_${slide.id}.png")
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        bitmap.recycle()
        outFile
    }

    private fun drawFramedBitmap(
        canvas: Canvas,
        src: Bitmap,
        dst: RectF,
        radius: Float,
        borderColor: Int,
        cyberpunk: Boolean,
    ) {
        drawRoundedBitmap(canvas, src, dst, radius)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (cyberpunk) 4f else 2f
            color = borderColor
        }
        canvas.drawRoundRect(dst, radius, radius, border)
    }

    fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.provider", file)

    fun shareToWhatsAppOrChooser(context: Context, file: File, chooserTitle: String) {
        val uri = uriForFile(context, file)
        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.grantUriPermission("com.whatsapp", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { context.startActivity(waIntent) }
            .onFailure { shareToChooser(context, file, chooserTitle) }
    }

    fun shareToChooser(context: Context, file: File, chooserTitle: String) {
        val uri = uriForFile(context, file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle)
        val targets = context.packageManager.queryIntentActivities(sendIntent, PackageManager.MATCH_DEFAULT_ONLY)
        targets.forEach { info ->
            context.grantUriPermission(
                info.activityInfo.packageName,
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        context.startActivity(chooser)
    }

    suspend fun saveToGallery(context: Context, file: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "veyra-recap-${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Veyra Music")
                }
            }
            val resolver = context.contentResolver
            val targetUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
            resolver.openOutputStream(targetUri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: return@runCatching false
            true
        }.getOrDefault(false)
    }

    private fun drawBackground(canvas: Canvas, width: Int, height: Int, cyberpunk: Boolean, edition: RecapEdition) {
        if (cyberpunk) {
            canvas.drawColor(Color.parseColor("#070A12"))
            val cyberColor = edition.cyberAccentHex.toInt()
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    220f, 300f, 780f,
                    intArrayOf(Color.argb(66, Color.red(cyberColor), Color.green(cyberColor), Color.blue(cyberColor)), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)
        } else {
            val pColor = edition.accentPrimaryHex.toInt()
            val sColor = edition.accentSecondaryHex.toInt()
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(
                        Color.parseColor("#070A14"),
                        edition.surfaceTintHex.toInt(),
                        Color.parseColor("#060911"),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            val auroraA = Paint().apply {
                shader = RadialGradient(
                    220f, 340f, 700f,
                    intArrayOf(Color.argb(96, Color.red(pColor), Color.green(pColor), Color.blue(pColor)), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), auroraA)

            val auroraB = Paint().apply {
                shader = RadialGradient(
                    880f, 1460f, 680f,
                    intArrayOf(Color.argb(78, Color.red(sColor), Color.green(sColor), Color.blue(sColor)), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), auroraB)
        }
    }

    private fun fetchBitmap(url: String): Bitmap? = runCatching {
        val conn = URL(url).openConnection().apply {
            connectTimeout = 5000
            readTimeout = 6000
        }
        conn.getInputStream().use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    private fun drawRoundedBitmap(canvas: Canvas, src: Bitmap, dst: RectF, radius: Float) {
        val out = Bitmap.createBitmap(dst.width().toInt().coerceAtLeast(1), dst.height().toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF(0f, 0f, dst.width(), dst.height())
        c.drawRoundRect(rect, radius, radius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        c.drawBitmap(src, Rect(0, 0, src.width, src.height), rect, paint)
        canvas.drawBitmap(out, dst.left, dst.top, null)
        out.recycle()
    }

    private fun drawMultiline(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        widthPx: Int,
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.08f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }
}

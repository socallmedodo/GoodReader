package com.goodreader.app.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

data class QuoteHighlightStroke(
    val color: Int,
    val width: Float,
    val points: List<Pair<Float, Float>>,
)

/** Renders the editable 9:16 quote card and any freehand highlight marks. */
fun renderQuoteStory(
    rawQuote: String,
    source: String,
    backgroundColor: Int = 0xFFF1EBDD.toInt(),
    fontStyle: String = "serif",
    fontSize: Float = 57f,
    strokes: List<QuoteHighlightStroke> = emptyList(),
): Bitmap {
    val width = 1080
    val height = 1920
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(backgroundColor)

    val brightness = (
        android.graphics.Color.red(backgroundColor) * 0.299f +
            android.graphics.Color.green(backgroundColor) * 0.587f +
            android.graphics.Color.blue(backgroundColor) * 0.114f
        ) / 255f
    val ink = if (brightness < 0.48f) android.graphics.Color.rgb(247, 244, 235)
        else android.graphics.Color.rgb(24, 39, 31)
    val muted = if (brightness < 0.48f) android.graphics.Color.rgb(205, 198, 180)
        else android.graphics.Color.rgb(112, 108, 94)
    val accent = android.graphics.Color.rgb(166, 126, 83)
    val panel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (brightness < 0.48f) 0x22FFFFFF else 0x20FFFFFF
    }
    canvas.drawRoundRect(RectF(72f, 90f, 1008f, 1830f), 38f, 38f, panel)

    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 3f }
    canvas.drawLine(140f, 210f, 330f, 210f, line)

    val brand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = 31f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    canvas.drawText("GOODREADER  /  QUOTE", 140f, 270f, brand)

    val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        textSize = 170f
        typeface = Typeface.SERIF
    }
    canvas.drawText("“", 132f, 540f, mark)

    val quote = rawQuote.trim().take(620)
    val family = when (fontStyle.lowercase()) {
        "sans" -> "sans-serif"
        "mono" -> "monospace"
        "naskh" -> "serif"
        else -> "serif"
    }
    val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = fontSize.coerceIn(42f, 76f)
        typeface = Typeface.create(family, Typeface.NORMAL)
    }
    val layout = StaticLayout.Builder.obtain(quote, 0, quote.length, quotePaint, 780)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setLineSpacing(16f, 1.08f)
        .setIncludePad(false)
        .setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY)
        .build()
    val quoteTop = ((height - layout.height) / 2f - 10f).coerceIn(560f, 1080f)
    canvas.save()
    canvas.translate(150f, quoteTop)
    layout.draw(canvas)
    canvas.restore()

    canvas.drawLine(450f, 1420f, 630f, 1420f, line)
    val sourcePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted
        textSize = 34f
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(source.trim().take(72), width / 2f, 1505f, sourcePaint)

    val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = 25f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("A GOOD BOOK LEAVES A TRACE", width / 2f, 1705f, footer)

    strokes.forEach { stroke ->
        if (stroke.points.size >= 2) {
            val path = Path()
            path.moveTo(stroke.points.first().first * width, stroke.points.first().second * height)
            stroke.points.drop(1).forEach { point -> path.lineTo(point.first * width, point.second * height) }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = stroke.color
                alpha = 175
                style = Paint.Style.STROKE
                strokeWidth = (stroke.width * width).coerceAtLeast(10f)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(path, paint)
        }
    }

    return bitmap
}

fun shareQuoteStory(context: Context, bitmap: Bitmap) {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "GoodReader-quote-\${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/GoodReader")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Could not create the quote image.")
    try {
        context.contentResolver.openOutputStream(uri)?.use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "Could not write the quote image." }
        } ?: error("Could not open the quote image.")
        if (Build.VERSION.SDK_INT >= 29) {
            context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        }
    } catch (error: Exception) {
        context.contentResolver.delete(uri, null, null)
        throw error
    }
    val instagram = Intent("com.instagram.share.ADD_TO_STORY").apply {
        setPackage("com.instagram.android")
        setDataAndType(uri, "image/png")
        putExtra("interactive_asset_uri", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(instagram)
    } catch (_: Exception) {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share quote image"))
    }
}

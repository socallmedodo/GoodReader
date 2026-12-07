package com.goodreader.app.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.MediaStore
import android.os.Environment
import androidx.core.content.ContextCompat
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File

/** Creates a restrained editorial 9:16 quote card for sharing. */
fun renderQuoteStory(rawQuote: String, source: String): Bitmap {
    val width = 1080
    val height = 1920
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.rgb(241, 235, 221))
    val ink = android.graphics.Color.rgb(24, 39, 31)
    val muted = android.graphics.Color.rgb(112, 108, 94)
    val accent = android.graphics.Color.rgb(166, 126, 83)
    val panel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(249, 246, 238) }
    canvas.drawRoundRect(RectF(72f, 90f, 1008f, 1830f), 38f, 38f, panel)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 3f }
    canvas.drawLine(140f, 210f, 330f, 210f, line)
    val brand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink; textSize = 31f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); letterSpacingCompat()
    }
    canvas.drawText("GOODREADER  /  QUOTE", 140f, 270f, brand)
    val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; textSize = 170f; typeface = Typeface.SERIF }
    canvas.drawText("“", 132f, 540f, mark)
    val quote = rawQuote.trim().take(560)
    val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink; textSize = 57f; typeface = Typeface.create("serif", Typeface.NORMAL)
    }
    val layout = StaticLayout.Builder.obtain(quote, 0, quote.length, quotePaint, 780)
        .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(16f, 1.08f).setIncludePad(false).build()
    val quoteTop = ((height - layout.height) / 2f - 10f).coerceAtLeast(560f)
    canvas.save()
    canvas.translate(150f, quoteTop)
    layout.draw(canvas)
    canvas.restore()
    canvas.drawLine(450f, 1420f, 630f, 1420f, line)
    val sourcePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted; textSize = 34f; typeface = Typeface.create("sans-serif", Typeface.NORMAL); textAlign = Paint.Align.CENTER
    }
    canvas.drawText(source.take(64), width / 2f, 1505f, sourcePaint)
    val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink; textSize = 25f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); textAlign = Paint.Align.CENTER
    }
    canvas.drawText("A GOOD BOOK LEAVES A TRACE", width / 2f, 1705f, footer)
    return bitmap
}

private fun Paint.letterSpacingCompat() { /* Keeps this renderer compatible with older Android releases. */ }

fun shareQuoteStory(context: Context, bitmap: Bitmap) {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "GoodReader-quote-${System.currentTimeMillis()}.png")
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

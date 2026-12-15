package com.fonayyr.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import android.provider.MediaStore

fun loadBitmap(ctx: Context, uri: Uri, maxSide: Int = 2048): Bitmap {
    val source = ImageDecoder.createSource(ctx.contentResolver, uri)
    return ImageDecoder.decodeBitmap(source) { dec, info, _ ->
        dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val m = maxOf(info.size.width, info.size.height)
        if (m > maxSide) {
            val s = maxSide.toFloat() / m
            dec.setTargetSize(
                (info.size.width * s).toInt().coerceAtLeast(1),
                (info.size.height * s).toInt().coerceAtLeast(1)
            )
        }
    }
}

fun composite(cut: Bitmap, color: Int?, bg: Bitmap?): Bitmap {
    if (color == null && bg == null) return cut
    val w = cut.width
    val h = cut.height
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    if (bg != null) {
        val scale = maxOf(w.toFloat() / bg.width, h.toFloat() / bg.height)
        val sw = (w / scale).toInt().coerceAtMost(bg.width)
        val sh = (h / scale).toInt().coerceAtMost(bg.height)
        val l = (bg.width - sw) / 2
        val t = (bg.height - sh) / 2
        c.drawBitmap(bg, Rect(l, t, l + sw, t + sh), Rect(0, 0, w, h), null)
    } else if (color != null) {
        c.drawColor(color)
    }
    c.drawBitmap(cut, 0f, 0f, null)
    return out
}

fun saveToGallery(ctx: Context, bmp: Bitmap): Boolean {
    val v = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "fon_ayyr_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FonAyyr")
    }
    val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return false
    ctx.contentResolver.openOutputStream(uri)?.use {
        bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
    } ?: return false
    return true
}

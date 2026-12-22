package com.austinauyeung.nyuma.c9.cursor.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.austinauyeung.nyuma.c9.core.logs.Logger
import java.io.File
import java.io.InputStream

/**
 * PonyDroidOS: ready-made pointers. Each folder holds PNGs and a skins.txt, one skin per line:
 * id|name|group|made by|x|y|hand x|hand y|flags   (x and y = the click point; no hand: leave both empty)
 * Pictures are id.png and id_hand.png. Flags: pixel = never smoothed, accent = its colour follows the accent.
 * Folders: the app's own assets, the ROM's, the Kyocera files imported in Kisekae, and Android/data/<package>/files/pointers for the user's own.
 */
object PointerSkins {
    /** One pointer. */
    class Skin(val id: String, val name: String, val from: String, val by: String, val x: Float, val y: Float,
        val hx: Float?, val hy: Float?, val pixel: Boolean, val accent: Boolean, val open: (String) -> InputStream)
    /** A picture and the point in it that clicks. */
    class Picture(val image: ImageBitmap, val x: Float, val y: Float)
    /** The pictures of a pointer: the arrow, and the hand if it has one. */
    class Loaded(val arrow: Picture, val hand: Picture?, val pixel: Boolean)

    /** All pointers there are. */
    fun all(c: Context): List<Skin> {
        val out = ArrayList<Skin>()
        val places = ArrayList<(String) -> InputStream>()
        places += { n -> c.assets.open("pointers/$n") }
        for (d in listOf(File("/system/media/ponydroidos/pointers"), File("/data/ponystock/pointers"), c.getExternalFilesDir("pointers"))) if (d != null) places += { n -> File(d, n).inputStream() }
        for (open in places) {
            val lines = try { open("skins.txt").bufferedReader().use { it.readLines() } } catch (e: Exception) { continue }
            for (l in lines) {
                val f = l.split('|').map { it.trim() }
                if (l.trim().startsWith("#") || f.size < 9 || !f[0].matches(Regex("[A-Za-z0-9_.-]+")) || f[0] == "." || f[0] == ".." || out.any { it.id == f[0] }) continue
                out += Skin(f[0], f[1], f[2], f[3], f[4].toFloatOrNull() ?: 0f, f[5].toFloatOrNull() ?: 0f,
                    f[6].toFloatOrNull(), f[7].toFloatOrNull(), "pixel" in f[8], "accent" in f[8], open)
            }
        }
        return out
    }

    fun find(c: Context, id: String) = if (id.isEmpty()) null else all(c).firstOrNull { it.id == id }

    /** null when a picture is missing or broken: the drawn pointer steps in. */
    fun load(c: Context, s: Skin): Loaded? = try {
        val arrow = Picture(bitmap(c, s, "").asImageBitmap(), s.x, s.y)
        val hand = if (s.hx != null && s.hy != null) try {
            Picture(bitmap(c, s, "_hand").asImageBitmap(), s.hx, s.hy)
        } catch (e: Exception) {
            Logger.e("Pointer skin ${s.id} hand image can't be read", e)
            null
        } else null
        Loaded(arrow, hand, s.pixel)
    } catch (e: Exception) { Logger.e("Pointer skin ${s.id} can't be read", e); null }

    fun preview(c: Context, s: Skin, px: Int): Drawable? = try {
        val b = bitmap(c, s, ""); val k = minOf(px.toFloat() / b.width, px.toFloat() / b.height)
        val o = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val w = (b.width * k).toInt(); val h = (b.height * k).toInt(); val x = (px - w) / 2; val y = (px - h) / 2
        Canvas(o).drawBitmap(b, null, Rect(x, y, x + w, y + h), Paint().apply { isFilterBitmap = !s.pixel })
        BitmapDrawable(c.resources, o)
    } catch (e: Exception) { null }

    private fun bitmap(c: Context, s: Skin, part: String): Bitmap {
        val o = BitmapFactory.Options().apply { inMutable = true; inScaled = false }
        val b = s.open("${s.id}$part.png").use { BitmapFactory.decodeStream(it, null, o) } ?: throw IllegalStateException("not a picture")
        if (s.accent) tint(b, accent(c))
        return b
    }

    private fun accent(c: Context): Int {
        val v = TypedValue(); val t = ContextThemeWrapper(c, android.R.style.Theme_DeviceDefault)
        if (!t.theme.resolveAttribute(android.R.attr.colorAccent, v, true)) return Color.WHITE
        return if (v.resourceId != 0) t.getColor(v.resourceId) else v.data
    }

    /** Coloured pixels take the accent, greys stay grey. */
    private fun tint(b: Bitmap, accent: Int) {
        val p = IntArray(b.width * b.height); b.getPixels(p, 0, b.width, 0, 0, b.width, b.height)
        val hsv = FloatArray(3); val top = 0.9f
        for (i in p.indices) {
            if (Color.alpha(p[i]) == 0) continue
            Color.colorToHSV(p[i], hsv)
            val t = minOf(1f, hsv[1] / 0.75f); val k = minOf(1f, hsv[2] / top); val g = hsv[2] * 255
            fun ch(a: Int) = (g * (1 - t) + a * k * t).toInt().coerceIn(0, 255)
            p[i] = Color.argb(Color.alpha(p[i]), ch(Color.red(accent)), ch(Color.green(accent)), ch(Color.blue(accent)))
        }
        b.setPixels(p, 0, b.width, 0, 0, b.width, b.height)
    }
}

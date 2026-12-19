package com.mb.tvlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import java.io.File

/**
 * The pictures a profile can wear: a set of simple drawn icons (people, a car, an animal paw, a rocket, a game controller ...),
 * the first letter of the name, or the user's own photo. Everything is drawn in code, so there are no image files and no brand logos.
 * An avatar is stored as text: "" = letter, "i:car" = a drawn icon, "f:<path>" = the user's own picture.
 */
object Avatars {
    val ICONS = listOf(
        "boy" to "Boy", "girl" to "Girl", "man" to "Man", "woman" to "Woman", "family" to "Family", "car" to "Car",
        "paw" to "Pet", "star" to "Star", "heart" to "Heart", "rocket" to "Rocket", "game" to "Games", "music" to "Music", "crown" to "Crown"
    )

    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val soft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3FFFFFF.toInt() }
    private val cut = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Draws icon [key] inside a circle at (cx, cy) with radius r. [bg] is the circle colour (used for small cut-outs). */
    fun drawIcon(cv: Canvas, key: String, cx: Float, cy: Float, r: Float, bg: Int) {
        cut.color = bg
        cv.save(); cv.translate(cx, cy); cv.scale(r * 0.82f, r * 0.82f)   // from here the icon lives in a -1..1 square
        val clip = Path().apply { addCircle(0f, 0f, 1.22f, Path.Direction.CW) }
        cv.clipPath(clip)
        when (key) {
            "boy" -> person(cv, 0f, 1f)
            "girl" -> { cv.drawCircle(-0.5f, -0.02f, 0.17f, soft); cv.drawCircle(0.5f, -0.02f, 0.17f, soft); cv.drawCircle(0f, -0.3f, 0.4f, soft); person(cv, 0f, 1f) }
            "man" -> { person(cv, 0f, 1.12f); val t = Path().apply { moveTo(-0.14f, 0.3f); lineTo(0.14f, 0.3f); lineTo(0f, 0.62f); close() }; cv.drawPath(t, cut) }
            "woman" -> { cv.drawRoundRect(RectF(-0.46f, -0.62f, 0.46f, 0.5f), 0.4f, 0.4f, soft); person(cv, 0f, 1f) }
            "family" -> { person(cv, -0.5f, 0.72f); person(cv, 0.5f, 0.72f); person(cv, 0f, 0.56f, low = 0.25f) }
            "car" -> car(cv)
            "paw" -> { cv.drawOval(RectF(-0.4f, 0.0f, 0.4f, 0.6f), white); for (p in listOf(-0.55f to -0.15f, -0.2f to -0.45f, 0.2f to -0.45f, 0.55f to -0.15f)) cv.drawCircle(p.first, p.second, 0.17f, white) }
            "star" -> star(cv)
            "heart" -> { cv.drawCircle(-0.33f, -0.2f, 0.4f, white); cv.drawCircle(0.33f, -0.2f, 0.4f, white); cv.drawPath(Path().apply { moveTo(-0.7f, 0.05f); lineTo(0.7f, 0.05f); lineTo(0f, 0.8f); close() }, white) }
            "rocket" -> rocket(cv)
            "game" -> { cv.drawRoundRect(RectF(-0.85f, -0.35f, 0.85f, 0.4f), 0.35f, 0.35f, white); cv.drawRect(-0.55f, -0.08f, -0.15f, 0.04f, cut); cv.drawRect(-0.41f, -0.22f, -0.29f, 0.18f, cut); cv.drawCircle(0.28f, 0.02f, 0.08f, cut); cv.drawCircle(0.52f, -0.1f, 0.08f, cut) }
            "music" -> { cv.drawCircle(-0.3f, 0.45f, 0.24f, white); cv.drawRect(-0.1f, -0.6f, 0.0f, 0.45f, white); cv.drawPath(Path().apply { moveTo(0f, -0.6f); quadTo(0.55f, -0.45f, 0.4f, 0.05f); quadTo(0.3f, -0.3f, 0f, -0.28f); close() }, white) }
            "photo" -> { cv.drawRoundRect(RectF(-0.85f, -0.4f, 0.85f, 0.65f), 0.16f, 0.16f, white); cv.drawRoundRect(RectF(-0.35f, -0.62f, 0.25f, -0.35f), 0.08f, 0.08f, white); cv.drawCircle(0f, 0.12f, 0.36f, cut); cv.drawCircle(0f, 0.12f, 0.26f, white); cv.drawCircle(0f, 0.12f, 0.12f, cut) }
            "crown" -> cv.drawPath(Path().apply { moveTo(-0.75f, 0.5f); lineTo(-0.75f, -0.3f); lineTo(-0.3f, 0.05f); lineTo(0f, -0.5f); lineTo(0.3f, 0.05f); lineTo(0.75f, -0.3f); lineTo(0.75f, 0.5f); close() }, white)
        }
        cv.restore()
    }

    private fun person(cv: Canvas, x: Float, s: Float, low: Float = 0f) {
        cv.save(); cv.translate(x, low); cv.scale(s * 0.9f, s * 0.9f)
        cv.drawCircle(0f, -0.3f, 0.3f, white)
        cv.drawOval(RectF(-0.58f, 0.12f, 0.58f, 1.4f), white)
        cv.restore()
    }

    private fun car(cv: Canvas) {
        cv.drawRoundRect(RectF(-0.85f, -0.02f, 0.85f, 0.5f), 0.14f, 0.14f, white)
        cv.drawPath(Path().apply { moveTo(-0.5f, 0f); lineTo(-0.32f, -0.45f); lineTo(0.32f, -0.45f); lineTo(0.55f, 0f); close() }, white)
        cv.drawPath(Path().apply { moveTo(-0.38f, -0.04f); lineTo(-0.26f, -0.35f); lineTo(-0.03f, -0.35f); lineTo(-0.03f, -0.04f); close() }, cut)
        cv.drawPath(Path().apply { moveTo(0.05f, -0.04f); lineTo(0.05f, -0.35f); lineTo(0.27f, -0.35f); lineTo(0.43f, -0.04f); close() }, cut)
        for (x in listOf(-0.45f, 0.45f)) { cv.drawCircle(x, 0.52f, 0.22f, cut); cv.drawCircle(x, 0.52f, 0.17f, white); cv.drawCircle(x, 0.52f, 0.07f, cut) }
    }

    private fun star(cv: Canvas) {
        val p = Path()
        for (i in 0 until 10) {
            val ang = Math.toRadians((-90 + i * 36).toDouble()); val rad = if (i % 2 == 0) 0.9f else 0.38f
            val x = (Math.cos(ang) * rad).toFloat(); val y = (Math.sin(ang) * rad).toFloat() + 0.05f
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close(); cv.drawPath(p, white)
    }

    private fun rocket(cv: Canvas) {
        cv.save(); cv.rotate(35f)
        cv.drawPath(Path().apply { moveTo(0f, -0.95f); quadTo(0.45f, -0.4f, 0.32f, 0.5f); lineTo(-0.32f, 0.5f); quadTo(-0.45f, -0.4f, 0f, -0.95f); close() }, white)
        cv.drawPath(Path().apply { moveTo(0.3f, 0.1f); lineTo(0.62f, 0.62f); lineTo(0.28f, 0.5f); close() }, soft)
        cv.drawPath(Path().apply { moveTo(-0.3f, 0.1f); lineTo(-0.62f, 0.62f); lineTo(-0.28f, 0.5f); close() }, soft)
        cv.drawCircle(0f, -0.3f, 0.14f, cut)
        cv.drawPath(Path().apply { moveTo(-0.16f, 0.55f); lineTo(0.16f, 0.55f); lineTo(0f, 0.95f); close() }, soft)
        cv.restore()
    }

    // ---- the user's own picture ----
    private fun dir(c: Context) = File(c.filesDir, "avatars").apply { mkdirs() }

    /** Reads the picture the user chose, crops it to a square, shrinks it, and saves it for profile [id]. Returns the avatar text, or null. */
    fun saveFromUri(c: Context, id: Int, uri: Uri): String? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1; while (opts.outWidth / sample > 1024 || opts.outHeight / sample > 1024) sample *= 2
        val bmp = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        val side = minOf(bmp.width, bmp.height)
        val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
        val out = Bitmap.createScaledBitmap(square, 256, 256, true)
        val f = File(dir(c), "p$id-${System.currentTimeMillis()}.png")
        f.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        dir(c).listFiles()?.filter { it.name.startsWith("p$id-") && it != f }?.forEach { it.delete() }   // keep only the newest
        "f:" + f.absolutePath
    }.getOrNull()

    fun deleteFor(c: Context, id: Int) { dir(c).listFiles()?.filter { it.name.startsWith("p$id-") }?.forEach { it.delete() } }

    private val cache = HashMap<String, Bitmap?>()
    fun photo(path: String): Bitmap? = cache.getOrPut(path) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
}

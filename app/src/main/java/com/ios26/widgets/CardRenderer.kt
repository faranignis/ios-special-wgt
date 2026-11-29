package com.ios26.widgets

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.BatteryManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.format.DateFormat
import java.io.File
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Menggambar tiap kartu sebagai bitmap, memakai aset PNG dari paket widget iOS 26.
 * Koordinat kerja: tinggi 440 satuan, lebar 440 (kecil) atau 940 (lebar) — sama dengan aset asli.
 */
object CardRenderer {
    private const val H = 440f
    private val RED = Color.parseColor("#FF3B30")
    private val GREEN = Color.parseColor("#34C759")
    private val ORANGE = Color.parseColor("#FF9F0A")

    private class Theme(val dark: Boolean) {
        val bg = if (dark) Color.parseColor("#1C1C1E") else Color.WHITE
        val fg = if (dark) Color.WHITE else Color.BLACK
        val sub = if (dark) Color.parseColor("#99EBEBF5") else Color.parseColor("#993C3C43")
        val pill = if (dark) Color.parseColor("#2C2C2E") else Color.parseColor("#F2F2F7")
    }

    private val cache = HashMap<String, Bitmap?>()

    private fun asset(ctx: Context, path: String): Bitmap? {
        synchronized(cache) {
            if (cache.containsKey(path)) return cache[path]
            val b = try {
                ctx.assets.open("Widgets/$path").use { BitmapFactory.decodeStream(it) }
            } catch (e: Exception) { null }
            cache[path] = b
            return b
        }
    }

    fun render(ctx: Context, card: Card, wide: Boolean, weather: WeatherData?, outH: Int = 400): Bitmap {
        val baseW = if (wide) 940f else 440f
        val outW = (outH * baseW / H).toInt()
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(outW / baseW, outH / H)
        val dark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val t = Theme(dark)
        val w = baseW

        when (card) {
            Card.NOTES -> drawNotes(ctx, c, t, wide)
            Card.PHOTOS -> drawPhoto(ctx, c, t, wide)
            else -> {
                drawBg(ctx, c, t.bg, wide)
                when (card) {
                    Card.CLOCK -> drawClock(ctx, c, t, wide)
                    Card.CALENDAR -> drawCalendar(c, t, wide, w)
                    Card.WEATHER -> drawWeather(ctx, c, t, wide, weather)
                    Card.BATTERY -> drawBattery(ctx, c, t, wide)
                    Card.GOOGLE -> drawGoogle(ctx, c, t, wide, w)
                    Card.MUSIC -> drawMusic(ctx, c, t, wide)
                    else -> {}
                }
            }
        }
        // tepi kaca tipis ala iOS 26
        asset(ctx, if (wide) "icon_border_wide.png" else "icon_border.png")?.let {
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            p.alpha = if (dark) 70 else 110
            c.drawBitmap(it, null, RectF(0f, 0f, w, H), p)
        }
        return bmp
    }

    // ---------- helper gambar ----------

    private fun bmpPaint(tint: Int? = null, alpha: Int = 255): Paint {
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (tint != null) p.colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN)
        p.alpha = alpha
        return p
    }

    private fun drawBg(ctx: Context, c: Canvas, color: Int, wide: Boolean) {
        val b = asset(ctx, if (wide) "bg_wide.png" else "bg_sq.png") ?: return
        c.drawBitmap(b, null, RectF(0f, 0f, if (wide) 940f else 440f, H), bmpPaint(color))
    }

    /** Gambar bitmap muat dalam kotak maxW x maxH berpusat di (cx, cy). */
    private fun fit(c: Canvas, b: Bitmap?, cx: Float, cy: Float, maxW: Float, maxH: Float, tint: Int? = null) {
        if (b == null) return
        val s = min(maxW / b.width, maxH / b.height)
        val w = b.width * s
        val h = b.height * s
        c.drawBitmap(b, null, RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2), bmpPaint(tint))
    }

    private fun text(
        c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int,
        bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT, light: Boolean = false
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.textSize = size
        p.color = color
        p.textAlign = align
        p.typeface = when {
            bold -> Typeface.create("sans-serif-medium", Typeface.BOLD)
            light -> Typeface.create("sans-serif-light", Typeface.NORMAL)
            else -> Typeface.create("sans-serif", Typeface.NORMAL)
        }
        c.drawText(s, x, y, p)
    }

    private fun upperFirst(s: String) = s.replaceFirstChar { it.titlecase(Locale.getDefault()) }

    // ---------- JAM ----------

    private fun drawClock(ctx: Context, c: Canvas, t: Theme, wide: Boolean) {
        val cx = 220f
        val cy = 220f
        // mode terang: wajah gelap; mode gelap: wajah terang
        val face = asset(ctx, if (t.dark) "Clock/clock_bg1_0.png" else "Clock/clock_bg1_1.png")
        face?.let { c.drawBitmap(it, null, RectF(30f, 30f, 410f, 410f), bmpPaint()) }
        val handColor = if (t.dark) Color.parseColor("#1C1C1E") else Color.WHITE
        val now = Calendar.getInstance()
        val h = now.get(Calendar.HOUR) + now.get(Calendar.MINUTE) / 60f
        val m = now.get(Calendar.MINUTE).toFloat()
        hand(c, cx, cy, h / 12f * 360f, 100f, 15f, handColor)
        hand(c, cx, cy, m / 60f * 360f, 150f, 10f, handColor)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        dot.color = ORANGE
        c.drawCircle(cx, cy, 11f, dot)

        if (wide) {
            val timeFmt = if (DateFormat.is24HourFormat(ctx)) "HH:mm" else "h:mm"
            val ts = DateFormat.format(timeFmt, now).toString()
            text(c, ts, 480f, 240f, 150f, t.fg, bold = true)
            val d = DateFormat.format("EEEE", now).toString()
            val dt = DateFormat.format("d MMMM", now).toString()
            text(c, upperFirst(d), 486f, 300f, 42f, RED, bold = true)
            text(c, dt, 486f, 350f, 40f, t.sub)
        }
    }

    private fun hand(c: Canvas, cx: Float, cy: Float, deg: Float, len: Float, width: Float, color: Int) {
        val rad = Math.toRadians((deg - 90).toDouble())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = color
        p.strokeWidth = width
        p.strokeCap = Paint.Cap.ROUND
        c.drawLine(cx, cy, cx + (cos(rad) * len).toFloat(), cy + (sin(rad) * len).toFloat(), p)
    }

    // ---------- KALENDER ----------

    private fun drawCalendar(c: Canvas, t: Theme, wide: Boolean, w: Float) {
        val now = Calendar.getInstance()
        val dayName = DateFormat.format("EEEE", now).toString().uppercase(Locale.getDefault())
        val day = now.get(Calendar.DAY_OF_MONTH).toString()
        val month = DateFormat.format("MMMM yyyy", now).toString()
        text(c, dayName, 44f, 92f, 40f, RED, bold = true)
        text(c, day, 40f, 300f, 220f, t.fg, light = true)
        text(c, upperFirst(month), 44f, 392f, 36f, t.sub)

        if (wide) {
            // kisi bulan mini
            val cal = Calendar.getInstance()
            cal.set(Calendar.DAY_OF_MONTH, 1)
            val firstDow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Senin = 0
            val dim = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val heads = arrayOf("S", "S", "R", "K", "J", "S", "M")
            val x0 = 430f
            val dx = 68f
            val y0 = 92f
            val dy = 58f
            for (i in 0 until 7) text(c, heads[i], x0 + i * dx, y0, 30f, t.sub, bold = true, align = Paint.Align.CENTER)
            val today = now.get(Calendar.DAY_OF_MONTH)
            for (d in 1..dim) {
                val idx = firstDow + d - 1
                val col = idx % 7
                val row = idx / 7
                val px = x0 + col * dx
                val py = y0 + 62f + row * dy
                if (d == today) {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG)
                    p.color = RED
                    c.drawCircle(px, py - 11f, 26f, p)
                    text(c, d.toString(), px, py, 32f, Color.WHITE, bold = true, align = Paint.Align.CENTER)
                } else {
                    text(c, d.toString(), px, py, 32f, t.fg, align = Paint.Align.CENTER)
                }
            }
        }
    }

    // ---------- CUACA ----------

    private fun drawWeather(ctx: Context, c: Canvas, t: Theme, wide: Boolean, wd: WeatherData?) {
        if (wd == null) {
            text(c, "Cuaca", 44f, 92f, 40f, t.fg, bold = true)
            text(c, "Memuat…", 44f, 220f, 56f, t.sub)
            text(c, "Periksa koneksi internet", 44f, 280f, 30f, t.sub)
            return
        }
        text(c, wd.city, 44f, 88f, 38f, t.fg, bold = true)
        text(c, "${wd.temp}°", 40f, 250f, 150f, t.fg, light = true)
        fit(c, asset(ctx, WeatherRepo.iconAsset(wd.code, wd.isDay)), 340f, 130f, 130f, 130f)
        text(c, WeatherRepo.describe(wd.code), 44f, 340f, 36f, t.fg, bold = true)
        text(c, "T:${wd.hi}°  R:${wd.lo}°", 44f, 388f, 34f, t.sub)

        if (wide) {
            val x0 = 500f
            val dx = 86f
            for ((i, hp) in wd.hours.withIndex()) {
                val x = x0 + i * dx
                text(c, hp.label, x, 110f, 30f, t.sub, align = Paint.Align.CENTER)
                fit(c, asset(ctx, WeatherRepo.iconAsset(hp.code, hp.isDay)), x, 200f, 64f, 64f)
                text(c, "${hp.temp}°", x, 300f, 36f, t.fg, bold = true, align = Paint.Align.CENTER)
            }
        }
    }

    // ---------- BATERAI ----------

    private fun drawBattery(ctx: Context, c: Canvas, t: Theme, wide: Boolean) {
        val i = ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (scale > 0) level * 100 / scale else 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val cx = if (wide) 250f else 220f
        val cy = 220f
        val r = 150f
        val track = Paint(Paint.ANTI_ALIAS_FLAG)
        track.style = Paint.Style.STROKE
        track.strokeWidth = 30f
        track.color = t.pill
        c.drawCircle(cx, cy, r, track)
        val arc = Paint(Paint.ANTI_ALIAS_FLAG)
        arc.style = Paint.Style.STROKE
        arc.strokeWidth = 30f
        arc.strokeCap = Paint.Cap.ROUND
        arc.color = if (pct <= 20 && !charging) RED else GREEN
        c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 360f * pct / 100f, false, arc)
        fit(c, asset(ctx, "Batteries/iphone.png"), cx, cy - 62f, 40f, 66f, t.fg)
        text(c, "$pct%", cx, cy + 40f, 78f, t.fg, bold = true, align = Paint.Align.CENTER)
        if (charging) fit(c, asset(ctx, "Batteries/flash.png"), cx, cy + 90f, 34f, 40f, GREEN)

        if (wide) {
            text(c, "Baterai", 480f, 160f, 50f, t.fg, bold = true)
            text(c, if (charging) "Sedang mengisi daya" else "Tidak mengisi daya", 480f, 220f, 36f, if (charging) GREEN else t.sub)
            val temp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
            if (temp > 0f) text(c, "Suhu ${"%.1f".format(Locale.US, temp)}°C", 480f, 275f, 34f, t.sub)
        }
    }

    // ---------- CATATAN ----------

    private fun drawNotes(ctx: Context, c: Canvas, t: Theme, wide: Boolean) {
        val name = if (wide) "Notes/Wide/notes_" else "Notes/notes_"
        val bg = asset(ctx, name + (if (t.dark) "1" else "0") + ".png")
        val w = if (wide) 940f else 440f
        if (bg != null) c.drawBitmap(bg, null, RectF(0f, 0f, w, H), bmpPaint())
        else drawBg(ctx, c, t.bg, wide)
        text(c, "Catatan", 36f, 70f, 40f, Color.parseColor("#1C1C1E"), bold = true)
        val note = Prefs.note(ctx).ifBlank { "Ketuk untuk menulis catatan…" }
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.textSize = 38f
        tp.color = if (Prefs.note(ctx).isBlank()) t.sub else t.fg
        val layout = StaticLayout.Builder.obtain(note, 0, note.length, tp, (w - 72f).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(if (wide) 5 else 7)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        c.save()
        c.translate(36f, 140f)
        layout.draw(c)
        c.restore()
    }

    // ---------- FOTO ----------

    private fun drawPhoto(ctx: Context, c: Canvas, t: Theme, wide: Boolean) {
        val w = if (wide) 940f else 440f
        val mask = asset(ctx, if (wide) "bg_wide.png" else "bg_sq.png")
        val layer = c.saveLayer(0f, 0f, w, H, null)
        val file = File(ctx.filesDir, "photo.jpg")
        val photo = if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        if (photo != null) {
            // center-crop
            val s = maxOf(w / photo.width, H / photo.height)
            val pw = photo.width * s
            val ph = photo.height * s
            c.drawBitmap(photo, null, RectF((w - pw) / 2, (H - ph) / 2, (w + pw) / 2, (H + ph) / 2), bmpPaint())
            photo.recycle()
        } else {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = LinearGradient(0f, 0f, w, H, Color.parseColor("#5E5CE6"), Color.parseColor("#FF2D55"), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, H, p)
            text(c, "Foto", w / 2, 220f, 64f, Color.WHITE, bold = true, align = Paint.Align.CENTER)
            text(c, "Pilih foto di aplikasi", w / 2, 280f, 32f, Color.parseColor("#CCFFFFFF"), align = Paint.Align.CENTER)
        }
        if (mask != null) {
            val mp = Paint(Paint.ANTI_ALIAS_FLAG)
            mp.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            c.drawBitmap(mask, null, RectF(0f, 0f, w, H), mp)
        }
        c.restoreToCount(layer)
    }

    // ---------- GOOGLE ----------

    private fun drawGoogle(ctx: Context, c: Canvas, t: Theme, wide: Boolean, w: Float) {
        val pill = Paint(Paint.ANTI_ALIAS_FLAG)
        pill.color = t.pill
        if (!wide) {
            fit(c, asset(ctx, "Google/google_icon.png"), 220f, 140f, 120f, 120f)
            c.drawRoundRect(RectF(40f, 262f, 400f, 366f), 52f, 52f, pill)
            text(c, "Telusuri", 80f, 330f, 40f, t.sub)
        } else {
            fit(c, asset(ctx, "Google/google_icon.png"), 110f, 120f, 100f, 100f)
            text(c, "Google", 190f, 138f, 56f, t.fg, bold = true)
            c.drawRoundRect(RectF(40f, 230f, w - 40f, 360f), 65f, 65f, pill)
            text(c, "Telusuri atau ketik URL", 90f, 312f, 40f, t.sub)
            fit(c, asset(ctx, "Google/Wide/voice_search.png"), w - 190f, 295f, 56f, 56f, t.sub)
            fit(c, asset(ctx, "Google/Wide/lens.png"), w - 105f, 295f, 56f, 56f)
        }
    }

    // ---------- MUSIK ----------

    private fun drawMusic(ctx: Context, c: Canvas, t: Theme, wide: Boolean) {
        val art = asset(ctx, "Music/music_album.png")
        if (!wide) {
            fit(c, art, 220f, 150f, 200f, 200f)
            text(c, "Musik", 44f, 380f, 44f, t.fg, bold = true)
            fit(c, asset(ctx, "Music/play.png"), 372f, 362f, 44f, 44f, t.fg)
        } else {
            fit(c, art, 220f, 220f, 340f, 340f)
            text(c, "Musik", 440f, 200f, 64f, t.fg, bold = true)
            text(c, "Ketuk untuk membuka pemutar", 440f, 260f, 34f, t.sub)
            fit(c, asset(ctx, "Music/play.png"), 840f, 220f, 70f, 70f, t.fg)
        }
    }
}
